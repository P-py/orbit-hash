package dev.orbithash.kernel.time

import kotlin.test.Test
import kotlin.test.assertEquals

class TimeSourceTest {
    @Test
    fun `deve permitir implementar a porta com uma lambda`() {
        val source = TimeSource { 42L }

        val now = source.nowMillis()

        assertEquals(42L, now)
    }

    @Test
    fun `deve derivar os nanossegundos dos milissegundos quando o relógio não define os seus`() {
        val clock = FixedTimeSource(initialMillis = 7)

        clock.advanceBy(3)

        assertEquals(10_000_000L, clock.nanoTime())
    }

    @Test
    fun `deve medir em milissegundos monotônicos pelo relógio de nanossegundos quando o relógio de parede salta`() {
        val source =
            object : TimeSource {
                override fun nowMillis(): Long = 1_000

                override fun nanoTime(): Long = 7_500_000_000
            }

        val monotonic = source.monotonicMillis()

        assertEquals(7_500L, monotonic)
    }
}
