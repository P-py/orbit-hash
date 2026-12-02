package dev.orbithash.scenario.domain.checkpoint

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CheckpointRetentionTest {
    @Test
    fun `deve apagar só os mais antigos quando passa de 20 checkpoints`() {
        val ids = (1L..23L).shuffled()

        assertEquals(listOf(3L, 2L, 1L), CheckpointRetention().expired(ids))
    }

    @Test
    fun `não deve apagar nada quando há no máximo o limite`() {
        assertEquals(emptyList(), CheckpointRetention().expired((1L..20L).toList()))
        assertEquals(emptyList(), CheckpointRetention(keep = 3).expired(emptyList()))
    }

    @Test
    fun `deve comparar pelo identificador e recusar limite menor que um`() {
        assertEquals(listOf(5L), CheckpointRetention(keep = 2).expired(listOf(5L, 40L, 7L)))
        assertFailsWith<IllegalArgumentException> { CheckpointRetention(keep = 0) }
    }
}
