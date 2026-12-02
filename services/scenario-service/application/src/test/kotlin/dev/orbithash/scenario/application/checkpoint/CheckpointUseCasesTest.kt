package dev.orbithash.scenario.application.checkpoint

import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.scenario.domain.checkpoint.CheckpointRetention
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CheckpointUseCasesTest {
    private val repositorio = InMemoryCheckpoints()
    private val principal = UniverseId("principal")

    @Test
    fun `deve guardar só os mais recentes de cada universo quando grava além do limite`() {
        val salvar = SaveCheckpointUseCase(repositorio, CheckpointRetention(keep = 2))

        (1L..4L).forEach { salvar.execute(checkpoint(principal, tick = it * 100)) }
        salvar.execute(checkpoint(UniverseId("outro"), tick = 7))

        assertEquals(listOf(100L * 3, 100L * 4), repositorio.ticksOf(principal))
        assertEquals(listOf(7L), repositorio.ticksOf(UniverseId("outro")))
    }

    @Test
    fun `deve carregar o último gravado mesmo com tick menor quando um cenário foi recarregado`() {
        val salvar = SaveCheckpointUseCase(repositorio)
        salvar.execute(checkpoint(principal, tick = 900))
        val id = salvar.execute(checkpoint(principal, tick = 0, payload = byteArrayOf(9)))

        val ultimo = LoadLatestCheckpointUseCase(repositorio).execute(principal)

        assertEquals(2L, id)
        assertEquals(0L, ultimo?.tick)
        assertContentEquals(byteArrayOf(9), ultimo?.payload)
    }

    @Test
    fun `deve devolver nada quando o universo não tem checkpoint`() {
        assertNull(LoadLatestCheckpointUseCase(repositorio).execute(principal))
    }

    private fun checkpoint(
        universo: UniverseId,
        tick: Long,
        payload: ByteArray = byteArrayOf(1, 2),
    ) = Checkpoint(universo, ScenarioId("sistema-solar"), tick, tick * 0.002, 159, payload)

    private class InMemoryCheckpoints : CheckpointRepository {
        private val rows = sortedMapOf<Long, Checkpoint>()
        private var nextId = 1L

        override fun save(checkpoint: Checkpoint): Long = nextId++.also { rows[it] = checkpoint }

        override fun findLatest(universeId: UniverseId) = rows.values.lastOrNull { it.universeId == universeId }

        override fun findIds(universeId: UniverseId) = rows.filterValues { it.universeId == universeId }.keys.toList()

        override fun deleteByIds(ids: List<Long>) = ids.forEach { rows.remove(it) }

        fun ticksOf(universeId: UniverseId) = rows.values.filter { it.universeId == universeId }.map { it.tick }
    }
}
