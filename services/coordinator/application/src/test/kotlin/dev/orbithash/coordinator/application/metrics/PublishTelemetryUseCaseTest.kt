package dev.orbithash.coordinator.application.metrics

import dev.orbithash.coordinator.application.control.ClusterView
import dev.orbithash.coordinator.application.control.ClusterViewQuery
import dev.orbithash.coordinator.application.port.TelemetryPort
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.kernel.time.FixedTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals

class PublishTelemetryUseCaseTest {
    private val relogio = FixedTimeSource(0)
    private val registro = WorkerRegistry()
    private val metricas = MetricsAccumulator()
    private val publicados = TelemetriaGravada()
    private val caso =
        PublishTelemetryUseCase(metricas, ClusterViewQuery(registro, metricas), publicados, UniverseRuntime(), relogio)
    private val w1 = WorkerId("w1")

    @Test
    fun `deve publicar as métricas uma vez por janela fechada`() {
        metricas.record(amostra(computeMillis = 7.0), now = 0)

        relogio.advanceBy(500)
        caso.execute()
        relogio.advanceBy(500)
        caso.execute()
        caso.execute()

        assertEquals(1, publicados.metricas.size)
        assertEquals(1.0, publicados.metricas.single().ticksPerSecond, 1e-9)
    }

    @Test
    fun `deve publicar a visão na primeira execução e depois só quando o cluster muda`() {
        caso.execute()
        relogio.advanceBy(250)
        caso.execute()

        registro.register(w1, WorkerAddress("10.0.0.3", 9095), "inc", now = relogio.monotonicMillis())
        relogio.advanceBy(250)
        caso.execute()

        assertEquals(listOf(0, 1), publicados.visoes.map { it.workers.size })
    }

    @Test
    fun `deve ignorar a variação do tempo de cálculo e republicar a visão a cada 5 s`() {
        registro.register(w1, WorkerAddress("10.0.0.3", 9095), "inc", now = 0)
        metricas.record(amostra(computeMillis = 7.0), now = 0)
        caso.execute()

        metricas.record(amostra(computeMillis = 9.0), now = 100)
        relogio.advanceBy(4_999)
        caso.execute()
        relogio.advanceBy(1)
        caso.execute()

        assertEquals(listOf(7.0, 9.0), publicados.visoes.map { it.workers.single().lastComputeMillis })
    }

    private fun amostra(computeMillis: Double) =
        TickSample(10.0, mapOf(w1 to computeMillis), mapOf(w1 to 3), bodies = 3, commands = 0)

    private class TelemetriaGravada : TelemetryPort {
        val metricas = mutableListOf<TickMetrics>()
        val visoes = mutableListOf<ClusterView>()

        override fun publishMetrics(
            tick: Long,
            metrics: TickMetrics,
        ) {
            metricas += metrics
        }

        override fun publishClusterView(
            tick: Long,
            view: ClusterView,
        ) {
            visoes += view
        }
    }
}
