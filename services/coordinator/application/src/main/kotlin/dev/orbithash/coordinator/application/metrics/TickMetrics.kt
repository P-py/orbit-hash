package dev.orbithash.coordinator.application.metrics

import dev.orbithash.kernel.id.WorkerId

/**
 * Métricas agregadas de uma janela (normalmente 1 s).
 *
 * @property avgOverheadMillis média de `duração do tick − maior tempo de cálculo entre os workers`:
 *   o custo de coordenar (rede, serialização, barreira).
 * @property computeMillisByWorker tempo médio de cálculo de cada worker na janela.
 * @property commands comandos processados na janela.
 */
data class TickMetrics(
    val ticksPerSecond: Double,
    val avgTickMillis: Double,
    val avgOverheadMillis: Double,
    val computeMillisByWorker: Map<WorkerId, Double>,
    val bodies: Int,
    val workers: Int,
    val commands: Int,
)
