package dev.orbithash.detector.domain

import dev.orbithash.kernel.id.BodyId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FrameDataTest {
    @Test
    fun `deve recusar quadro com arrays de tamanhos diferentes`() {
        assertFailsWith<IllegalArgumentException> {
            FrameData(
                1,
                0.0,
                1.0,
                50.0,
                listOf(BodyId("a")),
                DoubleArray(1),
                DoubleArray(2),
                DoubleArray(1),
                DoubleArray(1),
                DoubleArray(1),
                DoubleArray(1),
            )
        }
        assertEquals(2, quadro(1, 0.0, listOf(Corpo("a", 0.0, 0.0), Corpo("b", 1.0, 0.0))).size)
    }
}
