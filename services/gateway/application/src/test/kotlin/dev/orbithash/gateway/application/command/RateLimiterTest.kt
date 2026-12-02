package dev.orbithash.gateway.application.command

import dev.orbithash.kernel.time.FixedTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RateLimiterTest {
    private val relogio = FixedTimeSource()
    private val limitador = RateLimiter(relogio)

    @Test
    fun `deve deixar passar uma rajada de 4 e bloquear a 5ª quando os comandos chegam juntos`() {
        val resultados = List(5) { limitador.tryAcquire("s1") }

        assertEquals(listOf(true, true, true, true, false), resultados)
    }

    @Test
    fun `deve liberar mais um comando quando passam 250 ms depois de esvaziar o balde`() {
        repeat(4) { limitador.tryAcquire("s1") }

        relogio.advanceBy(249)
        val antes = limitador.tryAcquire("s1")
        relogio.advanceBy(1)
        val depois = limitador.tryAcquire("s1")
        val seguinte = limitador.tryAcquire("s1")

        assertFalse(antes)
        assertTrue(depois)
        assertFalse(seguinte)
    }

    @Test
    fun `deve guardar no máximo 4 fichas quando a sessão fica muito tempo parada`() {
        limitador.tryAcquire("s1")
        relogio.advanceBy(60_000)

        val resultados = List(5) { limitador.tryAcquire("s1") }

        assertEquals(listOf(true, true, true, true, false), resultados)
    }

    @Test
    fun `deve manter o resto do intervalo quando a reposição acontece no meio do caminho`() {
        repeat(4) { limitador.tryAcquire("s1") }
        relogio.advanceBy(400)
        limitador.tryAcquire("s1")

        relogio.advanceBy(100)

        assertTrue(limitador.tryAcquire("s1"))
    }

    @Test
    fun `deve contar cada sessão separadamente e recomeçar quando a sessão é esquecida`() {
        repeat(4) { limitador.tryAcquire("s1") }

        val outraSessao = limitador.tryAcquire("s2")
        limitador.forget("s1")
        val depoisDeEsquecer = limitador.tryAcquire("s1")

        assertTrue(outraSessao)
        assertTrue(depoisDeEsquecer)
    }

    @Test
    fun `deve recusar a configuração quando capacidade ou intervalo não são positivos`() {
        assertFailsWith<IllegalArgumentException> { RateLimiter(relogio, capacity = 0) }
        assertFailsWith<IllegalArgumentException> { RateLimiter(relogio, refillMillis = 0) }
    }
}
