package dev.orbithash.coordinator.domain.ring

import dev.orbithash.kernel.id.WorkerId

/**
 * Divisão dos corpos de um tick entre os workers.
 *
 * @property byWorker índices dos corpos (posições na lista do universo) que cada worker deve calcular.
 */
class PartitionPlan(
    val byWorker: Map<WorkerId, IntArray>,
) {
    /** Workers que receberam ao menos um corpo. */
    val workers: Set<WorkerId> get() = byWorker.keys

    /** Índices atribuídos a [worker], ou um array vazio. */
    fun indicesOf(worker: WorkerId): IntArray = byWorker[worker] ?: IntArray(0)

    /** Quantidade de corpos de cada worker. */
    fun sizes(): Map<WorkerId, Int> = byWorker.mapValues { it.value.size }
}
