package dev.orbithash.coordinator.domain.universe

import dev.orbithash.coordinator.domain.command.CommandOutcome
import dev.orbithash.coordinator.domain.command.SequencedCommand
import dev.orbithash.coordinator.domain.command.UserCommand
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.LeapfrogIntegrator
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import dev.orbithash.physics.VectorArrays

/**
 * Agregado raiz do contexto de simulação: o universo que o coordenador mantém como fonte da verdade.
 *
 * Um tick segue o leapfrog KDK, com a etapa de forças distribuída entre os workers:
 * 1. [apply] dos comandos drenados do sequenciador, em ordem de `seq`;
 * 2. [halfKickAndDrift] (meio *kick* e *drift*);
 * 3. cálculo distribuído das acelerações nas posições de [arrays];
 * 4. [finalKick], que completa o passo e avança o tick.
 *
 * Se o passo 3 não puder ser concluído (nenhum worker respondeu), [abortStep] desfaz o passo 2 e o
 * universo fica exatamente como antes. Depois de criado ou restaurado, o universo precisa das
 * acelerações iniciais ([primeAccelerations]) antes do primeiro passo.
 *
 * O movimento fica em arrays primitivos (SoA), usados direto pelo integrador e pelo kernel; os
 * metadados (id, tipo, nome, raio, autor) ficam numa lista paralela. Um corpo criado por comando
 * começa com aceleração zero, até o fim do primeiro tick em que participa do cálculo.
 *
 * Não é seguro para várias threads: deve ser usado por um único dono por vez (o laço de ticks).
 */
class Universe private constructor(
    val universeId: UniverseId,
    val scenarioId: ScenarioId,
    val params: PhysicsParams,
    val escapeRadius: Double,
    private val maxBodies: Int,
    initial: UniverseSnapshot,
) {
    var tick: Long = initial.tick
        private set

    /** Tempo simulado, em unidades do cenário. */
    var simTime: Double = initial.simTime
        private set

    /** `seq` do último comando aplicado. */
    var lastCommandSeq: Long = initial.lastCommandSeq
        private set

    var runState: RunState = RunState.RUNNING
        private set

    /** Indica se as acelerações iniciais ainda precisam ser calculadas antes do primeiro passo. */
    var needsInitialAccelerations: Boolean = true
        private set

    private val meta = ArrayList<BodyMeta>()
    private val indexById = HashMap<BodyId, Int>()
    private var positions = BodyArrays(DoubleArray(0), DoubleArray(0), DoubleArray(0))
    private var velocities = VectorArrays.zeros(0)
    private var accelerations = VectorArrays.zeros(0)
    private var backup: MotionBackup? = null

    init {
        val bodies = initial.bodies
        require(
            bodies.map { it.id }.toSet().size == bodies.size,
        ) { "O universo não pode ter corpos com o mesmo identificador" }
        bodies.forEachIndexed { index, body ->
            indexById[body.id] = index
            meta += BodyMeta(body.id, body.kind, body.name, body.radius, body.createdBy)
        }
        positions =
            BodyArrays(
                DoubleArray(bodies.size) { bodies[it].position.x },
                DoubleArray(bodies.size) { bodies[it].position.y },
                DoubleArray(bodies.size) { bodies[it].mass },
            )
        velocities =
            VectorArrays(
                DoubleArray(bodies.size) { bodies[it].velocity.x },
                DoubleArray(bodies.size) { bodies[it].velocity.y },
            )
        accelerations = VectorArrays.zeros(bodies.size)
    }

    val size: Int get() = meta.size

    /** Identificadores na ordem atual (a mesma dos índices usados no cálculo de forças). */
    fun bodyIds(): List<BodyId> = meta.map { it.id }

    /** Cópia das posições e massas atuais, para enviar aos workers. */
    fun arrays(): BodyArrays = BodyArrays(positions.xs.copyOf(), positions.ys.copyOf(), positions.masses.copyOf())

    /**
     * Aplica comandos em ordem, validando cada um.
     *
     * @return um resultado por comando, na mesma ordem.
     * @throws IllegalStateException se houver um passo em andamento.
     */
    fun apply(commands: List<SequencedCommand>): List<CommandOutcome> {
        check(backup == null) { STEP_IN_PROGRESS }
        val outcomes = commands.map(::applyOne)
        commands.maxOfOrNull { it.seq }?.let { lastCommandSeq = maxOf(lastCommandSeq, it) }
        return outcomes
    }

    /**
     * Guarda as acelerações calculadas para as posições atuais, sem avançar o tempo.
     *
     * @throws IllegalArgumentException se o tamanho não bater com a quantidade de corpos.
     * @throws IllegalStateException se houver um passo em andamento.
     */
    fun primeAccelerations(computed: VectorArrays) {
        check(backup == null) { STEP_IN_PROGRESS }
        requireSize(computed)
        accelerations = copyOf(computed)
        needsInitialAccelerations = false
    }

    /**
     * Primeira metade do passo: `v += a·dt/2` e `x += v·dt`. Guarda o estado anterior para [abortStep].
     *
     * @throws IllegalStateException sem acelerações iniciais ou com outro passo em andamento.
     */
    fun halfKickAndDrift() {
        check(!needsInitialAccelerations) { "As acelerações iniciais ainda não foram calculadas" }
        check(backup == null) { STEP_IN_PROGRESS }
        backup = MotionBackup.of(positions, velocities)
        LeapfrogIntegrator.halfKick(velocities, accelerations, params.dt)
        LeapfrogIntegrator.drift(positions, velocities, params.dt)
    }

    /**
     * Segunda metade do passo: `v += a·dt/2` com as novas acelerações, que ficam guardadas para o
     * próximo tick. Avança [tick] e [simTime].
     *
     * @throws IllegalStateException se não houver passo em andamento.
     * @throws IllegalArgumentException se o tamanho não bater com a quantidade de corpos.
     */
    fun finalKick(computed: VectorArrays) {
        check(backup != null) { "Não há passo em andamento para completar" }
        requireSize(computed)
        LeapfrogIntegrator.halfKick(velocities, computed, params.dt)
        accelerations = copyOf(computed)
        backup = null
        tick += 1
        simTime += params.dt
    }

    /** Desfaz o passo em andamento, se houver: posições e velocidades voltam ao que eram antes dele. */
    fun abortStep() {
        backup?.restoreInto(positions, velocities)
        backup = null
    }

    /** Pausa o laço de ticks. */
    fun pause() {
        runState = RunState.PAUSED
    }

    /** Retoma um universo pausado. */
    fun resume() {
        if (runState == RunState.PAUSED) runState = RunState.RUNNING
    }

    /** Marca que não há workers para calcular; só tem efeito se o universo estiver rodando. */
    fun waitForWorkers() {
        if (runState == RunState.RUNNING) runState = RunState.WAITING_FOR_WORKERS
    }

    /** Volta a rodar quando há workers de novo; só tem efeito se o universo estiver esperando. */
    fun workersAvailable() {
        if (runState == RunState.WAITING_FOR_WORKERS) runState = RunState.RUNNING
    }

    /** Estado completo e imutável, para checkpoints e quadros de estado. */
    fun snapshot(): UniverseSnapshot =
        UniverseSnapshot(
            universeId = universeId,
            scenarioId = scenarioId,
            tick = tick,
            simTime = simTime,
            params = params,
            escapeRadius = escapeRadius,
            bodies = meta.indices.map(::bodyAt),
            lastCommandSeq = lastCommandSeq,
        )

    private fun applyOne(sequenced: SequencedCommand): CommandOutcome =
        when (val command = sequenced.command) {
            is UserCommand.SpawnBody -> spawn(sequenced.seq, command)
            is UserCommand.ApplyImpulse -> impulse(sequenced.seq, command)
            is UserCommand.RemoveBody -> remove(sequenced.seq, command)
        }

    private fun spawn(
        seq: Long,
        command: UserCommand.SpawnBody,
    ): CommandOutcome {
        val reason =
            when {
                size >= maxBodies -> "o universo já tem o máximo de $maxBodies corpos"
                command.mass !in VALID_SPAWN_MASS -> "massa fora do intervalo (0, 1e6]: ${command.mass}"
                !command.position.isFinite() || !command.velocity.isFinite() -> "posição e velocidade devem ser finitas"
                else -> null
            }
        if (reason != null) return CommandOutcome.Rejected(seq, command, reason)
        val id = BodyId("$SPAWN_PREFIX$seq")
        if (id in indexById) return CommandOutcome.Rejected(seq, command, "já existe um corpo com o identificador $id")
        val body =
            Body(
                id = id,
                kind = command.kind,
                name = command.name?.takeIf { it.isNotBlank() } ?: id.value,
                mass = command.mass,
                radius = spawnRadius(command.kind),
                position = command.position,
                velocity = command.velocity,
                createdBy = command.issuedBy,
            )
        add(body)
        return CommandOutcome.Applied(seq, command, "${command.issuedBy} criou ${article(command.kind)}")
    }

    private fun impulse(
        seq: Long,
        command: UserCommand.ApplyImpulse,
    ): CommandOutcome {
        val index = indexById[command.bodyId] ?: return CommandOutcome.Rejected(seq, command, missing(command.bodyId))
        val deltaV = command.deltaV
        if (!deltaV.isFinite() || deltaV.length() > MAX_IMPULSE) {
            return CommandOutcome.Rejected(seq, command, "impulso acima do limite de $MAX_IMPULSE: ${deltaV.length()}")
        }
        velocities.xs[index] += deltaV.x
        velocities.ys[index] += deltaV.y
        return CommandOutcome.Applied(seq, command, "${command.issuedBy} empurrou ${meta[index].name}")
    }

    private fun remove(
        seq: Long,
        command: UserCommand.RemoveBody,
    ): CommandOutcome {
        val index = indexById[command.bodyId] ?: return CommandOutcome.Rejected(seq, command, missing(command.bodyId))
        val name = meta[index].name
        removeAt(index)
        return CommandOutcome.Applied(seq, command, "${command.issuedBy} removeu $name")
    }

    private fun add(body: Body) {
        indexById[body.id] = meta.size
        meta += BodyMeta(body.id, body.kind, body.name, body.radius, body.createdBy)
        positions =
            BodyArrays(
                positions.xs + body.position.x,
                positions.ys + body.position.y,
                positions.masses + body.mass,
            )
        velocities = VectorArrays(velocities.xs + body.velocity.x, velocities.ys + body.velocity.y)
        accelerations = VectorArrays(accelerations.xs + 0.0, accelerations.ys + 0.0)
    }

    private fun removeAt(index: Int) {
        meta.removeAt(index)
        indexById.clear()
        meta.forEachIndexed { i, m -> indexById[m.id] = i }
        positions =
            BodyArrays(positions.xs.without(index), positions.ys.without(index), positions.masses.without(index))
        velocities = VectorArrays(velocities.xs.without(index), velocities.ys.without(index))
        accelerations = VectorArrays(accelerations.xs.without(index), accelerations.ys.without(index))
    }

    private fun bodyAt(index: Int): Body {
        val m = meta[index]
        return Body(
            id = m.id,
            kind = m.kind,
            name = m.name,
            mass = positions.masses[index],
            radius = m.radius,
            position = Vector2(positions.xs[index], positions.ys[index]),
            velocity = Vector2(velocities.xs[index], velocities.ys[index]),
            createdBy = m.createdBy,
        )
    }

    private fun requireSize(vectors: VectorArrays) {
        require(vectors.size == size) { "Esperadas $size acelerações, recebidas ${vectors.size}" }
    }

    private fun missing(id: BodyId) = "o corpo $id não existe"

    private class BodyMeta(
        val id: BodyId,
        val kind: BodyKind,
        val name: String,
        val radius: Double,
        val createdBy: String,
    )

    private class MotionBackup(
        val xs: DoubleArray,
        val ys: DoubleArray,
        val vxs: DoubleArray,
        val vys: DoubleArray,
    ) {
        fun restoreInto(
            positions: BodyArrays,
            velocities: VectorArrays,
        ) {
            xs.copyInto(positions.xs)
            ys.copyInto(positions.ys)
            vxs.copyInto(velocities.xs)
            vys.copyInto(velocities.ys)
        }

        companion object {
            fun of(
                positions: BodyArrays,
                velocities: VectorArrays,
            ) = MotionBackup(
                positions.xs.copyOf(),
                positions.ys.copyOf(),
                velocities.xs.copyOf(),
                velocities.ys.copyOf(),
            )
        }
    }

    companion object {
        /** Máximo de corpos no modo interativo. */
        const val DEFAULT_MAX_BODIES = 3_000

        /** Maior massa aceita num corpo criado por usuário. */
        const val MAX_SPAWN_MASS = 1e6

        /** Maior módulo de impulso (variação de velocidade) aceito num comando. */
        const val MAX_IMPULSE = 50.0

        private const val SPAWN_PREFIX = "u-"
        private const val STEP_IN_PROGRESS =
            "Há um passo em andamento: complete-o com finalKick ou desfaça com abortStep"
        private val VALID_SPAWN_MASS = Double.MIN_VALUE..MAX_SPAWN_MASS

        /**
         * Cria o universo a partir de um estado completo (cenário gerado ou checkpoint).
         *
         * As acelerações iniciais ficam pendentes ([needsInitialAccelerations]) e o universo começa rodando.
         *
         * @throws IllegalArgumentException se houver corpos com o mesmo identificador.
         */
        fun fromSnapshot(
            snapshot: UniverseSnapshot,
            maxBodies: Int = DEFAULT_MAX_BODIES,
        ): Universe =
            Universe(
                snapshot.universeId,
                snapshot.scenarioId,
                snapshot.params,
                snapshot.escapeRadius,
                maxBodies,
                snapshot,
            )

        /**
         * Raio didático de um corpo criado por usuário, igual aos do cenário do Sistema Solar, já que o
         * comando não informa raio.
         */
        fun spawnRadius(kind: BodyKind): Double =
            when (kind) {
                BodyKind.STAR -> 0.08
                BodyKind.PLANET -> 0.03
                BodyKind.MOON -> 0.015
                BodyKind.ASTEROID -> 0.006
                BodyKind.BLACK_HOLE -> 0.05
            }

        private fun article(kind: BodyKind): String =
            when (kind) {
                BodyKind.STAR -> "uma estrela"
                BodyKind.PLANET -> "um planeta"
                BodyKind.MOON -> "uma lua"
                BodyKind.ASTEROID -> "um asteroide"
                BodyKind.BLACK_HOLE -> "um buraco negro"
            }

        private fun copyOf(vectors: VectorArrays) = VectorArrays(vectors.xs.copyOf(), vectors.ys.copyOf())

        private fun DoubleArray.without(index: Int): DoubleArray =
            DoubleArray(size - 1) { if (it < index) this[it] else this[it + 1] }
    }
}
