package dev.orbithash.scenario.application.benchmark

/**
 * Resultado de uma execução de benchmark.
 *
 * @property avgComputeMs média, entre os ticks, do maior tempo de cálculo entre os workers.
 * @property createdAtMillis instante da execução; 0 quando quem enviou não informou.
 */
data class BenchmarkRun(
    val id: String,
    val label: String,
    val workers: Int,
    val bodies: Int,
    val ticks: Int,
    val avgTickMs: Double,
    val p95TickMs: Double,
    val avgComputeMs: Double,
    val avgOverheadMs: Double,
    val createdAtMillis: Long,
)
