package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.application.metrics.MetricsAccumulator
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry

/** Monta a visão do cluster com os dados do registro e as métricas do último tick. */
class ClusterViewQuery(
    private val registry: WorkerRegistry,
    private val metrics: MetricsAccumulator,
) {
    /** Visão atual; não espera o tick em andamento. */
    fun execute(): ClusterView {
        val stats = metrics.latestWorkerStats()
        val ring = registry.ring()
        val workers =
            registry.members().map { member ->
                WorkerView(
                    workerId = member.id,
                    address = member.address,
                    status = member.status,
                    assignedBodies = stats[member.id]?.assignedBodies ?: 0,
                    lastComputeMillis = stats[member.id]?.lastComputeMillis ?: 0.0,
                    artificialDelayMs = member.artificialDelayMs,
                    colorIndex = member.colorIndex,
                )
            }
        return ClusterView(workers, ring.points(), ring.virtualNodesPerWorker)
    }
}
