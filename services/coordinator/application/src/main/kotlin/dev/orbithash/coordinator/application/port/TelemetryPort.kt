package dev.orbithash.coordinator.application.port

import dev.orbithash.coordinator.application.control.ClusterView
import dev.orbithash.coordinator.application.metrics.TickMetrics

/** Publicação da telemetria do cluster para o painel da interface: métricas dos ticks e visão do cluster. */
interface TelemetryPort {
    /** Publica as métricas de uma janela; [tick] é o tick do universo no fechamento da janela. */
    fun publishMetrics(
        tick: Long,
        metrics: TickMetrics,
    )

    /** Publica a visão do cluster. */
    fun publishClusterView(
        tick: Long,
        view: ClusterView,
    )
}
