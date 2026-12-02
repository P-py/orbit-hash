package dev.orbithash.scenario.infrastructure.persistence

import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.scenario.application.benchmark.BenchmarkRun
import dev.orbithash.scenario.application.checkpoint.Checkpoint
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JdbcRepositoriesTest {
    private val checkpointRows = mockk<CheckpointRows>(relaxUnitFun = true)
    private val checkpoints = JdbcCheckpointRepository(checkpointRows)
    private val benchmarkRows = mockk<BenchmarkRows>()
    private val benchmarks = JdbcBenchmarkRepository(benchmarkRows)

    @Test
    fun `deve gravar o checkpoint sem id e devolver o id dado pelo banco`() {
        val gravada = slot<CheckpointRow>()
        every { checkpointRows.save(capture(gravada)) } answers { gravada.captured.copy(id = 42) }

        val id = checkpoints.save(Checkpoint(UniverseId("u"), ScenarioId("vazio"), 100, 0.2, 0, byteArrayOf(7)))

        assertEquals(42L, id)
        assertNull(gravada.captured.id)
        assertEquals("u", gravada.captured.universeId)
        assertEquals("vazio", gravada.captured.scenarioId)
    }

    @Test
    fun `deve converter a linha mais recente e repassar ids e exclusões ao banco`() {
        every { checkpointRows.findLatest("u") } returns CheckpointRow(3, "u", "vazio", 200, 0.4, 2, byteArrayOf(1, 2))
        every { checkpointRows.findLatest("x") } returns null
        every { checkpointRows.findIds("u") } returns listOf(1L, 3L)

        val ultimo = checkpoints.findLatest(UniverseId("u"))
        checkpoints.deleteByIds(listOf(1L))

        assertEquals(200L, ultimo?.tick)
        assertEquals(ScenarioId("vazio"), ultimo?.scenarioId)
        assertContentEquals(byteArrayOf(1, 2), ultimo?.payload)
        assertNull(checkpoints.findLatest(UniverseId("x")))
        assertEquals(listOf(1L, 3L), checkpoints.findIds(UniverseId("u")))
        verify { checkpointRows.deleteAllById(listOf(1L)) }
    }

    @Test
    fun `deve gravar o benchmark com a data em UTC e rótulo vazio como nulo e ler de volta`() {
        val quando = OffsetDateTime.of(2026, 12, 2, 12, 0, 0, 0, ZoneOffset.UTC)
        every {
            benchmarkRows.insert("b1", null, 2, 2_000, 50, 120.0, 150.0, 100.0, 20.0, quando)
        } just runs
        every { benchmarkRows.findAllOldestFirst() } returns
            listOf(BenchmarkRow("b1", null, 2, 2_000, 50, 120.0, 150.0, 100.0, 20.0, quando))
        val execucao =
            BenchmarkRun("b1", " ", 2, 2_000, 50, 120.0, 150.0, 100.0, 20.0, quando.toInstant().toEpochMilli())

        benchmarks.insert(execucao)

        assertEquals(listOf(execucao.copy(label = "")), benchmarks.findAll())
    }
}
