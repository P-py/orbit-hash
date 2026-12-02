package dev.orbithash.coordinator.domain.cluster

import dev.orbithash.kernel.id.WorkerId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorkerRegistryTest {
    private val registro = WorkerRegistry()
    private val w1 = WorkerId("worker-1")
    private val endereco = WorkerAddress("10.0.0.5", 9095)

    @Test
    fun `deve aparecer como vivo e entrar no anel quando o worker se registra`() {
        val resultado = registro.register(w1, endereco, "inc-a", now = 0)

        assertTrue(resultado.joinedRing)
        assertEquals(WorkerStatus.ALIVE, registro.member(w1)?.status)
        assertEquals(setOf(w1), registro.ring().workers)
    }

    @Test
    fun `deve substituir o registro sem duplicar quando o worker volta com outra incarnation`() {
        registro.register(w1, endereco, "inc-a", now = 0)

        val resultado = registro.register(w1, WorkerAddress("10.0.0.9", 9095), "inc-b", now = 100)

        assertFalse(resultado.joinedRing)
        assertEquals(1, registro.members().size)
        assertEquals("inc-b", registro.member(w1)?.incarnation)
        assertEquals("10.0.0.9:9095", registro.member(w1)?.address.toString())
    }

    @Test
    fun `deve responder desconhecido quando o heartbeat vem de worker não registrado ou de outra incarnation`() {
        registro.register(w1, endereco, "inc-a", now = 0)

        val desconhecido = registro.heartbeat(WorkerId("worker-9"), "inc-a", now = 10)
        val outraIncarnation = registro.heartbeat(w1, "inc-velha", now = 10)

        assertFalse(desconhecido)
        assertFalse(outraIncarnation)
    }

    @Test
    fun `deve declarar morto quando passam 3001 ms sem heartbeat`() {
        registro.register(w1, endereco, "inc-a", now = 0)

        val saidas = registro.sweep(now = 3_001)

        assertEquals(listOf(w1), saidas.map { it.member.id })
        assertEquals(WorkerStatus.DEAD, saidas.single().member.status)
        assertEquals(WorkerRegistry.HEARTBEAT_EXPIRED, saidas.single().reason)
        assertTrue(registro.ring().isEmpty())
    }

    @Test
    fun `deve impedir a expiração quando o heartbeat chega antes do prazo`() {
        registro.register(w1, endereco, "inc-a", now = 0)
        registro.heartbeat(w1, "inc-a", now = 2_500)

        val saidas = registro.sweep(now = 3_500)

        assertTrue(saidas.isEmpty())
        assertEquals(setOf(w1), registro.ring().workers)
    }

    @Test
    fun `deve remover imediatamente e devolver o motivo quando o worker é marcado como morto`() {
        registro.register(w1, endereco, "inc-a", now = 0)

        val saida = registro.markDead(w1, "falha em ComputeForces: DEADLINE_EXCEEDED")

        assertEquals("falha em ComputeForces: DEADLINE_EXCEEDED", saida?.reason)
        assertNull(registro.member(w1))
        assertTrue(registro.ring().isEmpty())
        assertNull(registro.markDead(w1, "de novo"))
    }

    @Test
    fun `deve sair com motivo de desligamento quando o worker se descadastra com a incarnation certa`() {
        registro.register(w1, endereco, "inc-a", now = 0)

        val errada = registro.deregister(w1, "inc-velha")
        val certa = registro.deregister(w1, "inc-a")

        assertNull(errada)
        assertEquals(WorkerRegistry.SHUTDOWN, certa?.reason)
        assertTrue(registro.members().isEmpty())
    }

    @Test
    fun `deve dar a menor cor livre e mantê-la quando workers entram e saem`() {
        val ids = (1..3).map { WorkerId("w$it") }
        ids.forEach { registro.register(it, endereco, "inc", now = 0) }
        registro.markDead(ids[1], "queda")

        registro.register(WorkerId("w4"), endereco, "inc", now = 0)

        assertEquals(listOf(0, 1, 2), registro.members().map { it.colorIndex })
        assertEquals(WorkerId("w4"), registro.members()[1].id)
    }

    @Test
    fun `deve guardar o atraso artificial quando o worker existe`() {
        registro.register(w1, endereco, "inc-a", now = 0)

        val guardado = registro.setArtificialDelay(w1, 800)
        val inexistente = registro.setArtificialDelay(WorkerId("worker-9"), 800)

        assertTrue(guardado)
        assertFalse(inexistente)
        assertEquals(800, registro.member(w1)?.artificialDelayMs)
    }

    @Test
    fun `deve registrar todos sem perder nenhum quando várias threads registram ao mesmo tempo`() {
        val threads = 8
        val porThread = 5
        val largada = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(threads)

        repeat(threads) { t ->
            pool.execute {
                largada.await()
                repeat(porThread) { i -> registro.register(WorkerId("w-$t-$i"), endereco, "inc", now = 0) }
            }
        }
        largada.countDown()
        pool.shutdown()

        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS))
        assertEquals(threads * porThread, registro.members().size)
        assertEquals(threads * porThread, registro.ring().workers.size)
    }

    @Test
    fun `deve rejeitar endereço quando o host está em branco ou a porta é inválida`() {
        listOf({ WorkerAddress(" ", 9095) }, { WorkerAddress("host", 0) }, { WorkerAddress("host", 70_000) })
            .forEach { criar -> assertFailsWith<IllegalArgumentException> { criar() } }
    }
}
