package dev.orbithash.coordinator.domain.cluster

import dev.orbithash.coordinator.domain.ring.HashRing
import dev.orbithash.kernel.id.WorkerId
import java.util.concurrent.atomic.AtomicReference

/**
 * Registro dos workers do cluster com detector de falhas, dono do anel de hash atual.
 *
 * Detecta falhas de dois jeitos:
 * - **por tempo** ([sweep]): sem heartbeat há mais de [deadAfterMillis], o worker é declarado morto.
 *   Cobre quedas entre ticks ou com a simulação pausada;
 * - **por falha de chamada** ([markDead]): o caso de uso do tick avisa quando `ComputeForces` falha ou
 *   estoura o prazo. É a detecção rápida, no próprio tick.
 *
 * O tempo sempre chega como parâmetro (`now`), para os testes controlarem o relógio.
 *
 * É seguro para várias threads: o servidor gRPC registra e recebe heartbeats enquanto o laço de ticks
 * lê o anel. O estado (membros + anel) é imutável e trocado atomicamente por *compare-and-set*.
 */
class WorkerRegistry(
    private val deadAfterMillis: Long = DEFAULT_DEAD_AFTER_MILLIS,
    virtualNodesPerWorker: Int = HashRing.DEFAULT_VIRTUAL_NODES,
) {
    private val state = AtomicReference(ClusterState(emptyMap(), HashRing.empty(virtualNodesPerWorker)))

    /** Anel atual. */
    fun ring(): HashRing = state.get().ring

    /** Workers vivos, na ordem da cor. */
    fun members(): List<WorkerMember> =
        state
            .get()
            .members.values
            .sortedBy { it.colorIndex }

    /** Worker com o identificador dado, se estiver registrado. */
    fun member(id: WorkerId): WorkerMember? = state.get().members[id]

    /**
     * Registra um worker e o coloca no anel.
     *
     * Se o mesmo `id` já existir com outra [incarnation], o worker reiniciou: o registro antigo é
     * substituído, mantendo a cor. A cor de um worker novo é o menor índice livre de 0 a 7.
     */
    fun register(
        id: WorkerId,
        address: WorkerAddress,
        incarnation: String,
        now: Long,
    ): Registration =
        update { current ->
            val previous = current.members[id]
            val member =
                WorkerMember(
                    id = id,
                    address = address,
                    incarnation = incarnation,
                    registeredAt = now,
                    lastHeartbeatAt = now,
                    status = WorkerStatus.ALIVE,
                    artificialDelayMs = previous?.artificialDelayMs ?: 0,
                    colorIndex = previous?.colorIndex ?: freeColor(current.members.values),
                )
            val next = ClusterState(current.members + (id to member), current.ring.withWorker(id))
            next to Registration(member, joinedRing = previous == null)
        }

    /**
     * Registra um sinal de vida.
     *
     * @return `false` se o worker não está registrado ou a [incarnation] é outra; nesse caso ele deve
     *   se registrar de novo.
     */
    fun heartbeat(
        id: WorkerId,
        incarnation: String,
        now: Long,
    ): Boolean =
        update { current ->
            val member = current.members[id]
            if (member == null || member.incarnation != incarnation) {
                current to false
            } else {
                current.copy(members = current.members + (id to member.copy(lastHeartbeatAt = now))) to true
            }
        }

    /** Declara mortos os workers sem heartbeat há mais de [deadAfterMillis] e os remove. */
    fun sweep(now: Long): List<WorkerDeparture> =
        update { current ->
            val expired = current.members.values.filter { now - it.lastHeartbeatAt > deadAfterMillis }
            current.without(expired.map { it.id }) to expired.map { departure(it, HEARTBEAT_EXPIRED) }
        }

    /**
     * Remove imediatamente um worker cuja chamada falhou.
     *
     * @return a saída, ou `null` se o worker já não estava registrado.
     */
    fun markDead(
        id: WorkerId,
        reason: String,
    ): WorkerDeparture? = remove(id, reason) { true }

    /**
     * Remove um worker que está se desligando de forma limpa.
     *
     * @return a saída, ou `null` se o worker não estava registrado com essa [incarnation].
     */
    fun deregister(
        id: WorkerId,
        incarnation: String,
    ): WorkerDeparture? = remove(id, SHUTDOWN) { it.incarnation == incarnation }

    /**
     * Guarda o atraso artificial informado ao worker, para exibição.
     *
     * @return `false` se o worker não está registrado.
     */
    fun setArtificialDelay(
        id: WorkerId,
        delayMs: Int,
    ): Boolean =
        update { current ->
            val member = current.members[id] ?: return@update current to false
            current.copy(members = current.members + (id to member.copy(artificialDelayMs = delayMs))) to true
        }

    private fun remove(
        id: WorkerId,
        reason: String,
        condition: (WorkerMember) -> Boolean,
    ): WorkerDeparture? =
        update { current ->
            val member = current.members[id]?.takeIf(condition) ?: return@update current to null
            current.without(listOf(id)) to departure(member, reason)
        }

    private inline fun <R> update(transform: (ClusterState) -> Pair<ClusterState, R>): R {
        while (true) {
            val current = state.get()
            val (next, result) = transform(current)
            if (next === current || state.compareAndSet(current, next)) return result
        }
    }

    private fun departure(
        member: WorkerMember,
        reason: String,
    ) = WorkerDeparture(member.copy(status = WorkerStatus.DEAD), reason)

    private fun freeColor(members: Collection<WorkerMember>): Int {
        val used = members.map { it.colorIndex }.toSet()
        return (0 until COLOR_COUNT).firstOrNull { it !in used } ?: (members.size % COLOR_COUNT)
    }

    private data class ClusterState(
        val members: Map<WorkerId, WorkerMember>,
        val ring: HashRing,
    ) {
        fun without(ids: List<WorkerId>): ClusterState =
            if (ids.isEmpty()) {
                this
            } else {
                ClusterState(
                    members - ids.toSet(),
                    ids.fold(ring) { r, id -> r.withoutWorker(id) },
                )
            }
    }

    companion object {
        /** Prazo sem heartbeat após o qual o worker é declarado morto. */
        const val DEFAULT_DEAD_AFTER_MILLIS = 3_000L

        /** Motivo de saída quando os heartbeats param de chegar. */
        const val HEARTBEAT_EXPIRED = "heartbeat expirado"

        /** Motivo de saída no desligamento limpo. */
        const val SHUTDOWN = "desligamento"

        /** Quantidade de cores da paleta dos workers na interface. */
        private const val COLOR_COUNT = 8
    }
}
