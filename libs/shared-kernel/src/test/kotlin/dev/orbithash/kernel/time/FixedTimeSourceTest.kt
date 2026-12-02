package dev.orbithash.kernel.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FixedTimeSourceTest {
    @Test
    fun `deve começar em zero quando nenhum instante inicial é informado`() {
        val clock = FixedTimeSource()

        val now = clock.nowMillis()

        assertEquals(0L, now)
    }

    @Test
    fun `deve permanecer no instante inicial quando o relógio não é avançado`() {
        val clock = FixedTimeSource(initialMillis = 1_000L)

        val first = clock.nowMillis()
        val second = clock.nowMillis()

        assertEquals(1_000L, first)
        assertEquals(1_000L, second)
    }

    @Test
    fun `deve acumular os avanços quando advanceBy é chamado várias vezes`() {
        val clock = FixedTimeSource(initialMillis = 500L)

        clock.advanceBy(2_500L)
        clock.advanceBy(0L)
        clock.advanceBy(1L)

        assertEquals(3_001L, clock.nowMillis())
    }

    @Test
    fun `deve rejeitar avanço negativo sem alterar o instante`() {
        val clock = FixedTimeSource(initialMillis = 100L)

        val error = assertFailsWith<IllegalArgumentException> { clock.advanceBy(-1L) }

        assertEquals("O relógio não pode voltar no tempo: avanço de -1 ms", error.message)
        assertEquals(100L, clock.nowMillis())
    }
}
