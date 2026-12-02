package dev.orbithash.coordinator.application.metrics

import dev.orbithash.coordinator.application.control.ClusterView
import dev.orbithash.coordinator.application.control.ClusterViewQuery
import dev.orbithash.coordinator.application.port.TelemetryPort
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.kernel.time.TimeSource

/**
 * Publica a telemetria do painel do cluster: as métricas a cada janela fechada (1 por segundo) e a
 * visão do cluster quando ela muda ou a cada [viewRefreshMillis].
 *
 * "Mudar" ignora o tempo de cálculo do último tick, que varia a todo tick e já chega pelas métricas;
 * entrada e saída de workers, atraso injetado e corpos atribuídos contam. Executado periodicamente pela
 * infraestrutura (a cada 250 ms), sempre pelo mesmo laço; os intervalos usam o relógio monotônico.
 */
class PublishTelemetryUseCase(
    private val metrics: MetricsAccumulator,
    private val clusterView: ClusterViewQuery,
    private val telemetry: TelemetryPort,
    private val runtime: UniverseRuntime,
    private val time: TimeSource,
    private val viewRefreshMillis: Long = DEFAULT_VIEW_REFRESH_MILLIS,
) {
    private var lastSignature: ClusterView? = null
    private var lastViewAt: Long? = null

    /** Publica o que estiver pendente. */
    fun execute() {
        val now = time.monotonicMillis()
        val tick = runtime.currentTick()
        metrics.closeWindowIfElapsed(now)?.let { telemetry.publishMetrics(tick, it) }
        val view = clusterView.execute()
        val signature = view.copy(workers = view.workers.map { it.copy(lastComputeMillis = 0.0) })
        val last = lastViewAt
        if (signature == lastSignature && last != null && now - last < viewRefreshMillis) return
        telemetry.publishClusterView(tick, view)
        lastSignature = signature
        lastViewAt = now
    }

    private companion object {
        const val DEFAULT_VIEW_REFRESH_MILLIS = 5_000L
    }
}
