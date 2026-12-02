package dev.orbithash.coordinator.application.tick

import dev.orbithash.coordinator.application.CoordinatorSettings
import dev.orbithash.coordinator.application.command.CommandReceipts
import dev.orbithash.coordinator.application.metrics.MetricsAccumulator
import dev.orbithash.coordinator.application.metrics.TickSample
import dev.orbithash.coordinator.application.port.ForceRequest
import dev.orbithash.coordinator.application.port.StateFrame
import dev.orbithash.coordinator.application.port.WorkerFailure
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.command.CommandSequencer
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.coordinator.domain.ring.HashRing
import dev.orbithash.coordinator.domain.ring.RebalanceStats
import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.coordinator.domain.universe.Universe
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.kernel.time.TimeSource
import dev.orbithash.physics.VectorArrays

/**
 * Executa um tick da simulação: o coração do coordenador.
 *
 * Passos de um tick com o universo rodando:
 * 1. aplica os comandos drenados do sequenciador, em ordem de `seq` (antes do *drift*, para que um
 *    corpo criado no tick T já participe do cálculo de forças do tick T), publica os resultados e só
 *    então confirma os comandos à fila ([CommandReceipts]);
 * 2. meio *kick* e *drift*;
 * 3. divide os corpos pelo anel de hash e pede as acelerações aos workers em paralelo (**barreira**:
 *    só continua quando todos responderam ou falharam);
 * 4. se algum worker falhou: declara-o morto, publica a saída e o rebalanceamento, e recalcula **só**
 *    os corpos que ficaram sem resultado com os workers restantes, em até
 *    [CoordinatorSettings.maxComputeAttempts] tentativas;
 * 5. meio *kick* final, métricas, quadro de estado (limitado por segundo) e checkpoint periódico.
 *
 * Se não sobrar worker, ou as tentativas acabarem, o passo é desfeito e o universo fica exatamente
 * como estava antes do tick, exceto pelos comandos já aplicados (eles já receberam `seq` e não podem ser
 * reaplicados). Mudanças no anel feitas fora do tick (entrada de worker, heartbeat
 * expirado) são detectadas no início do tick seguinte, que publica o rebalanceamento.
 *
 * Intervalos (duração do tick, limite de quadros, janela de métricas) usam o relógio monotônico
 * ([TimeSource.monotonicMillis]); o relógio de parede só carimba a data de publicação dos quadros.
 *
 * Deve ser chamado por um único laço (não é reentrante).
 */
class RunTickUseCase(
    private val runtime: UniverseRuntime,
    private val sequencer: CommandSequencer,
    private val registry: WorkerRegistry,
    private val ports: TickPorts,
    private val metrics: MetricsAccumulator,
    private val time: TimeSource,
    private val settings: CoordinatorSettings = CoordinatorSettings(),
    private val receipts: CommandReceipts = CommandReceipts(),
) {
    private var lastRing: HashRing? = null
    private var lastFrameAt: Long? = null

    /** Executa um tick. */
    suspend fun execute(): TickReport = runtime.withUniverse { tick(it) } ?: TickReport.NoUniverse

    private suspend fun tick(universe: Universe): TickReport {
        val startedAt = time.monotonicMillis()
        publishRingChange(universe)
        if (registry.ring().isEmpty()) universe.waitForWorkers() else universe.workersAvailable()
        if (universe.runState != RunState.RUNNING) {
            publishFrameIfDue(universe, startedAt)
            return TickReport.Idle(universe.runState)
        }
        val outcomes = universe.apply(sequencer.drain())
        outcomes.forEach { ports.events.publish(CoordinatorEvent.CommandApplied(universe.tick, it)) }
        receipts.confirm(outcomes.map { it.command.commandId })
        if (universe.needsInitialAccelerations) {
            val initial = computeAccelerations(universe) ?: return abort(universe)
            universe.primeAccelerations(initial.accelerations)
        }
        universe.halfKickAndDrift()
        val computation = computeAccelerations(universe) ?: return abort(universe)
        universe.finalKick(computation.accelerations)
        return finish(universe, computation, startedAt, outcomes.size)
    }

    private fun finish(
        universe: Universe,
        computation: Computation,
        startedAt: Long,
        commands: Int,
    ): TickReport.Advanced {
        val finishedAt = time.monotonicMillis()
        val duration = (finishedAt - startedAt).toDouble()
        val computeMillis = computation.computeNanos.mapValues { it.value / NANOS_PER_MILLI }
        metrics.record(TickSample(duration, computeMillis, computation.assigned, universe.size, commands), finishedAt)
        publishFrameIfDue(universe, finishedAt)
        return TickReport.Advanced(universe.tick, duration, computeMillis, checkpointIfDue(universe))
    }

    private suspend fun computeAccelerations(universe: Universe): Computation? {
        val ids = universe.bodyIds()
        val bodies = universe.arrays()
        val buffer = AccelerationBuffer(ids.size)
        val computeNanos = HashMap<WorkerId, Long>()
        var assigned: Map<WorkerId, Int>? = null
        var attempts = 0
        while (!buffer.isComplete()) {
            val ring = registry.ring()
            if (ring.isEmpty() || attempts == settings.maxComputeAttempts) return null
            attempts += 1
            val plan = ring.plan(ids, buffer.missing())
            if (assigned == null) assigned = plan.sizes()
            val addresses = registry.members().associate { it.id to it.address }
            val result = ports.forces.compute(ForceRequest(universe.tick, plan, bodies, universe.params, addresses))
            result.successes.forEach {
                buffer.merge(it)
                computeNanos.merge(it.workerId, it.computeNanos, Long::plus)
            }
            result.failures.forEach { handleFailure(universe, it) }
        }
        return Computation(buffer.accelerations, computeNanos, assigned.orEmpty())
    }

    private fun handleFailure(
        universe: Universe,
        failure: WorkerFailure,
    ) {
        val before = registry.ring()
        val departure = registry.markDead(failure.workerId, failure.reason) ?: return
        ports.events.publish(CoordinatorEvent.WorkerLeft(universe.tick, departure))
        publishRebalance(universe, before, registry.ring(), "saída de ${failure.workerId}")
    }

    private fun abort(universe: Universe): TickReport.Aborted {
        universe.abortStep()
        val noWorkers = registry.ring().isEmpty()
        if (noWorkers) universe.waitForWorkers()
        val reason = if (noWorkers) "nenhum worker disponível" else "as tentativas de cálculo se esgotaram"
        return TickReport.Aborted(universe.runState, reason)
    }

    private fun publishRingChange(universe: Universe) {
        val current = registry.ring()
        val previous = lastRing
        lastRing = current
        if (previous == null || previous.workers == current.workers) return
        val joined = (current.workers - previous.workers).map { "entrada de $it" }
        val left = (previous.workers - current.workers).map { "saída de $it" }
        publishRebalance(universe, previous, current, (joined + left).joinToString(", "))
    }

    private fun publishRebalance(
        universe: Universe,
        before: HashRing,
        after: HashRing,
        cause: String,
    ) {
        lastRing = after
        val stats = RebalanceStats.between(before, after, universe.bodyIds())
        ports.events.publish(CoordinatorEvent.RingRebalanced(universe.tick, stats, cause))
    }

    private fun publishFrameIfDue(
        universe: Universe,
        now: Long,
    ) {
        val last = lastFrameAt
        if (last != null && now - last < MILLIS_PER_SECOND / settings.maxStateFramesPerSecond) return
        lastFrameAt = now
        ports.states.publish(
            StateFrame(universe.snapshot(), universe.runState, time.nowMillis(), ownerColors(universe)),
        )
    }

    private fun ownerColors(universe: Universe): IntArray {
        val colors = IntArray(universe.size) { NO_OWNER }
        val ring = registry.ring()
        if (ring.isEmpty()) return colors
        val colorByWorker = registry.members().associate { it.id to it.colorIndex }
        ring.plan(universe.bodyIds()).byWorker.forEach { (worker, indices) ->
            val color = colorByWorker[worker] ?: NO_OWNER
            indices.forEach { colors[it] = color }
        }
        return colors
    }

    private fun checkpointIfDue(universe: Universe): String? {
        if (universe.tick % settings.checkpointEveryTicks != 0L) return null
        return runCatching { ports.checkpoints.save(universe.snapshot()) }
            .exceptionOrNull()
            ?.let { it.message ?: it::class.simpleName ?: "erro desconhecido" }
    }

    private class Computation(
        val accelerations: VectorArrays,
        val computeNanos: Map<WorkerId, Long>,
        val assigned: Map<WorkerId, Int>,
    )

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000.0
        const val MILLIS_PER_SECOND = 1_000L

        /** Cor usada quando nenhum worker é dono do corpo (anel vazio). */
        const val NO_OWNER = -1
    }
}
