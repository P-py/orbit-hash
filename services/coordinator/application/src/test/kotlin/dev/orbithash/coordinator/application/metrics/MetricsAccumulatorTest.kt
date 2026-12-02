package dev.orbithash.coordinator.application.metrics

import dev.orbithash.kernel.id.WorkerId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MetricsAccumulatorTest {
    private val acumulador = MetricsAccumulator(windowMillis = 1_000)
    private val w1 = WorkerId("w1")
    private val w2 = WorkerId("w2")

    @Test
    fun `deve resumir ticks por segundo, médias e overhead quando a janela de um segundo termina`() {
        acumulador.record(amostra(duracao = 10.0, calculo = mapOf(w1 to 6.0, w2 to 8.0), comandos = 1), now = 0)
        acumulador.record(amostra(duracao = 20.0, calculo = mapOf(w1 to 10.0, w2 to 12.0), comandos = 0), now = 500)
        acumulador.record(amostra(duracao = 30.0, calculo = mapOf(w1 to 20.0, w2 to 14.0), comandos = 2), now = 900)

        val metricas = assertNotNull(acumulador.closeWindowIfElapsed(now = 1_000))

        assertEquals(3.0, metricas.ticksPerSecond)
        assertEquals(20.0, metricas.avgTickMillis)
        assertEquals(((10.0 - 8.0) + (20.0 - 12.0) + (30.0 - 20.0)) / 3, metricas.avgOverheadMillis)
        assertEquals(mapOf(w1 to 12.0, w2 to 34.0 / 3), metricas.computeMillisByWorker)
        assertEquals(3, metricas.commands)
        assertEquals(2, metricas.workers)
        assertEquals(100, metricas.bodies)
    }

    @Test
    fun `deve devolver nada quando a janela ainda não terminou ou nunca começou`() {
        val semTicks = acumulador.closeWindowIfElapsed(now = 5_000)
        acumulador.record(amostra(duracao = 10.0), now = 0)

        val cedo = acumulador.closeWindowIfElapsed(now = 999)

        assertNull(semTicks)
        assertNull(cedo)
    }

    @Test
    fun `deve começar uma janela nova vazia quando a anterior é fechada`() {
        acumulador.record(amostra(duracao = 10.0, comandos = 5), now = 0)
        acumulador.closeWindowIfElapsed(now = 1_000)

        val vazia = assertNotNull(acumulador.closeWindowIfElapsed(now = 2_000))

        assertEquals(0.0, vazia.ticksPerSecond)
        assertEquals(0.0, vazia.avgTickMillis)
        assertEquals(0, vazia.commands)
        assertEquals(emptyMap(), vazia.computeMillisByWorker)
    }

    @Test
    fun `deve guardar corpos atribuídos e último cálculo de cada worker quando registra um tick`() {
        acumulador.record(amostra(duracao = 10.0, calculo = mapOf(w1 to 4.0)), now = 0)

        val porWorker = acumulador.latestWorkerStats()

        assertEquals(mapOf(w1 to WorkerStats(60, 4.0), w2 to WorkerStats(40, 0.0)), porWorker)
    }

    private fun amostra(
        duracao: Double,
        calculo: Map<WorkerId, Double> = emptyMap(),
        comandos: Int = 0,
    ) = TickSample(duracao, calculo, mapOf(w1 to 60, w2 to 40), bodies = 100, commands = comandos)
}
