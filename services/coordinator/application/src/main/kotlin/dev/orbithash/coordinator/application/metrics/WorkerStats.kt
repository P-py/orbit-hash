package dev.orbithash.coordinator.application.metrics

/** Situação de um worker no último tick, para o painel do cluster. */
data class WorkerStats(
    val assignedBodies: Int,
    val lastComputeMillis: Double,
)
