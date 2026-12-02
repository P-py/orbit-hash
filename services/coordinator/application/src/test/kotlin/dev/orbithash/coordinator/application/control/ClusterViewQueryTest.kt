package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.application.metrics.MetricsAccumulator
import dev.orbithash.coordinator.application.metrics.TickSample
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.cluster.WorkerStatus
import dev.orbithash.coordinator.domain.ring.HashRing
import dev.orbithash.kernel.id.WorkerId
import kotlin.test.Test
import kotlin.test.assertEquals

class ClusterViewQueryTest {
    private val registro = WorkerRegistry()
    private val w1 = WorkerId("w1")

    @Test
    fun `deve montar a visão do cluster com as métricas do último tick quando consultada`() {
        registrar()
        val metricas = MetricsAccumulator()
        metricas.record(TickSample(12.0, mapOf(w1 to 7.5), mapOf(w1 to 159), bodies = 159, commands = 0), now = 0)

        val visao = ClusterViewQuery(registro, metricas).execute()

        assertEquals(
            listOf(WorkerView(w1, WorkerAddress("10.0.0.3", 9095), WorkerStatus.ALIVE, 159, 7.5, 0, 0)),
            visao.workers,
        )
        assertEquals(HashRing.DEFAULT_VIRTUAL_NODES, visao.ring.size)
        assertEquals(HashRing.DEFAULT_VIRTUAL_NODES, visao.virtualNodesPerWorker)
    }

    private fun registrar() = registro.register(w1, WorkerAddress("10.0.0.3", 9095), "inc", now = 0)
}
