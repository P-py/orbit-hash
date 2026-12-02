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
}
