package dev.orbithash.kernel.time

import kotlin.test.Test
import kotlin.test.assertEquals

class TimeSourceTest {
    @Test
    fun `deve permitir implementar a porta com uma lambda`() {
        // dado
        val source = TimeSource { 42L }

        // quando
        val now = source.nowMillis()

        // então
        assertEquals(42L, now)
    }
}
