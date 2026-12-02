package dev.orbithash.coordinator.infrastructure.grpc

import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.kernel.id.WorkerId
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class WorkerChannelPoolTest {
    private val pool = WorkerChannelPool()
    private val w1 = WorkerId("w1")

    @AfterTest
    fun fechar() = pool.destroy()

    @Test
    fun `deve reaproveitar o canal quando o endereço do worker não muda`() {
        val primeiro = pool.stubFor(w1, WorkerAddress("10.0.0.1", 9095)).channel

        val segundo = pool.stubFor(w1, WorkerAddress("10.0.0.1", 9095)).channel

        assertSame(primeiro, segundo)
        assertEquals(1, pool.size())
    }

    @Test
    fun `deve abrir outro canal quando o worker volta com outro endereço`() {
        val antigo = pool.stubFor(w1, WorkerAddress("10.0.0.1", 9095)).channel

        val novo = pool.stubFor(w1, WorkerAddress("10.0.0.9", 9095)).channel

        assertNotSame(antigo, novo)
        assertEquals(1, pool.size())
    }

    @Test
    fun `deve fechar só os canais dos workers que saíram quando recebe os vivos`() {
        pool.stubFor(w1, WorkerAddress("10.0.0.1", 9095))
        pool.stubFor(WorkerId("w2"), WorkerAddress("10.0.0.2", 9095))

        pool.retainOnly(setOf(w1))

        assertEquals(1, pool.size())
    }
}
