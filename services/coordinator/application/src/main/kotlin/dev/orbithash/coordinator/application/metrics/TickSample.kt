package dev.orbithash.coordinator.application.metrics

import dev.orbithash.kernel.id.WorkerId

/**
 * Medidas de um tick completo.
 *
 * @property computeMillisByWorker tempo de cálculo puro de cada worker no tick.
 * @property assignedByWorker corpos atribuídos a cada worker no plano do tick.
 * @property commands comandos de usuário aplicados ou recusados no tick.
 */
data class TickSample(
    val durationMillis: Double,
    val computeMillisByWorker: Map<WorkerId, Double>,
    val assignedByWorker: Map<WorkerId, Int>,
    val bodies: Int,
    val commands: Int,
)
