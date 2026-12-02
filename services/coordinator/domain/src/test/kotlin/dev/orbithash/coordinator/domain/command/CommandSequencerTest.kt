package dev.orbithash.coordinator.domain.command

import dev.orbithash.kernel.id.BodyId
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CommandSequencerTest {
    private val sequenciador = CommandSequencer()

    @Test
    fun `deve devolver todos em ordem estrita e sem buracos quando 8 threads oferecem 1000 comandos`() {
        val largada = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(8)
        repeat(8) { t ->
            pool.execute {
                largada.await()
                repeat(125) { i -> sequenciador.offer(remocao("t$t-$i")) }
            }
        }

        largada.countDown()
        pool.shutdown()
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS))
        val drenados = sequenciador.drain()

        assertEquals((1L..1_000L).toList(), drenados.map { it.seq })
        assertEquals(1_000, drenados.map { it.command.commandId }.toSet().size)
        assertTrue(sequenciador.drain().isEmpty())
    }

    @Test
    fun `deve manter a ordem entre drenagens quando comandos chegam enquanto o laço drena`() {
        val drenados = Collections.synchronizedList(mutableListOf<Long>())
        val produtores = Executors.newFixedThreadPool(4)
        val terminou = AtomicBoolean(false)
        repeat(4) { t -> produtores.execute { repeat(250) { i -> sequenciador.offer(remocao("t$t-$i")) } } }
        produtores.shutdown()

        val consumidor =
            Thread {
                while (!terminou.get()) drenados += sequenciador.drain().map { it.seq }
                drenados += sequenciador.drain().map { it.seq }
            }
        consumidor.start()
        assertTrue(produtores.awaitTermination(30, TimeUnit.SECONDS))
        terminou.set(true)
        consumidor.join()

        assertEquals((1L..1_000L).toList(), drenados.toList())
    }

    @Test
    fun `deve continuar do seq seguinte quando restaurado após um checkpoint`() {
        sequenciador.restore(41)

        val seq = sequenciador.offer(remocao("c1"))

        assertEquals(42, seq)
        assertEquals(42, sequenciador.lastSequence)
    }

    @Test
    fun `deve rejeitar a restauração quando o seq é negativo`() {
        assertFailsWith<IllegalArgumentException> { sequenciador.restore(-1) }
    }

    private fun remocao(id: String) = UserCommand.RemoveBody(id, "Ana", BodyId("asteroide-1"))
}
