package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerStatus
import dev.orbithash.kernel.id.WorkerId

/**
 * Cartão de um worker no painel do cluster.
 *
 * @property assignedBodies corpos atribuídos no último tick.
 * @property lastComputeMillis tempo de cálculo no último tick.
 */
data class WorkerView(
    val workerId: WorkerId,
    val address: WorkerAddress,
    val status: WorkerStatus,
    val assignedBodies: Int,
    val lastComputeMillis: Double,
    val artificialDelayMs: Int,
    val colorIndex: Int,
)
