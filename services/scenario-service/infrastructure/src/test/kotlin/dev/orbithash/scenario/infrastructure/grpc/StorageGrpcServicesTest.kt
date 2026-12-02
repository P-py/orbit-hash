package dev.orbithash.scenario.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.benchmarkRun
import dev.orbithash.contracts.v1.loadLatestRequest
import dev.orbithash.contracts.v1.universeSnapshot
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.kernel.time.FixedTimeSource
import dev.orbithash.scenario.application.benchmark.BenchmarkRepository
import dev.orbithash.scenario.application.benchmark.BenchmarkRun
import dev.orbithash.scenario.application.benchmark.ListBenchmarksUseCase
import dev.orbithash.scenario.application.benchmark.SaveBenchmarkUseCase
import dev.orbithash.scenario.application.checkpoint.Checkpoint
import dev.orbithash.scenario.application.checkpoint.CheckpointRepository
import dev.orbithash.scenario.application.checkpoint.LoadLatestCheckpointUseCase
import dev.orbithash.scenario.application.checkpoint.SaveCheckpointUseCase
import io.grpc.Status
import io.grpc.StatusException
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StorageGrpcServicesTest {
    private val checkpoints = mockk<CheckpointRepository>(relaxUnitFun = true)
    private val checkpointStore =
        CheckpointStoreGrpcService(SaveCheckpointUseCase(checkpoints), LoadLatestCheckpointUseCase(checkpoints))
    private val gravados = mutableListOf<BenchmarkRun>()
    private val benchmarks =
        object : BenchmarkRepository {
            override fun insert(run: BenchmarkRun) {
                gravados += run
            }

            override fun findAll() = gravados.toList()
        }
    private val benchmarkStore =
        BenchmarkStoreGrpcService(
            SaveBenchmarkUseCase(benchmarks, FixedTimeSource(9)),
            ListBenchmarksUseCase(benchmarks),
        )

    private val snapshot =
        universeSnapshot {
            universeId = "principal"
            scenarioId = "sistema-solar"
            tick = 300
            simTime = 0.6
            lastCommandSeq = 12
        }

    @Test
    fun `deve gravar o snapshot serializado com os dados de consulta e devolver o id`() =
        runTest {
            val gravado = slot<Checkpoint>()
            every { checkpoints.save(capture(gravado)) } returns 5
            every { checkpoints.findIds(UniverseId("principal")) } returns listOf(5L)

            val resposta = checkpointStore.save(snapshot)

            assertEquals(5L, resposta.checkpointId)
            assertEquals(ScenarioId("sistema-solar"), gravado.captured.scenarioId)
            assertEquals(300L, gravado.captured.tick)
            assertEquals(
                snapshot,
                dev.orbithash.contracts.v1.UniverseSnapshot
                    .parseFrom(gravado.captured.payload),
            )
        }

    @Test
    fun `deve devolver o snapshot gravado e found falso quando não há checkpoint`() =
        runTest {
            val guardado =
                Checkpoint(UniverseId("principal"), ScenarioId("sistema-solar"), 300, 0.6, 0, snapshot.toByteArray())
            every { checkpoints.findLatest(UniverseId("principal")) } returns guardado
            every { checkpoints.findLatest(UniverseId("novo")) } returns null

            val achado = checkpointStore.loadLatest(loadLatestRequest { universeId = "principal" })
            val vazio = checkpointStore.loadLatest(loadLatestRequest { universeId = "novo" })

            assertTrue(achado.found)
            assertEquals(12L, achado.snapshot.lastCommandSeq)
            assertFalse(vazio.found)
        }

    @Test
    fun `deve recusar pedidos sem universo e checkpoint corrompido`() =
        runTest {
            every { checkpoints.findLatest(UniverseId("ruim")) } returns
                Checkpoint(UniverseId("ruim"), ScenarioId("vazio"), 0, 0.0, 0, byteArrayOf(-1, -1, -1))

            val semUniverso =
                assertFailsWith<StatusException> {
                    checkpointStore.save(
                        snapshot.toBuilder().clearUniverseId().build(),
                    )
                }
            val semCenario =
                assertFailsWith<StatusException> {
                    checkpointStore.save(
                        snapshot.toBuilder().clearScenarioId().build(),
                    )
                }
            val corrompido =
                assertFailsWith<StatusException> {
                    checkpointStore.loadLatest(
                        loadLatestRequest {
                            universeId =
                                "ruim"
                        },
                    )
                }

            assertEquals(Status.Code.INVALID_ARGUMENT, semUniverso.status.code)
            assertEquals(Status.Code.INVALID_ARGUMENT, semCenario.status.code)
            assertEquals(Status.Code.DATA_LOSS, corrompido.status.code)
        }

    @Test
    fun `deve gravar e listar benchmarks e recusar benchmark sem id`() =
        runTest {
            benchmarkStore.save(
                benchmarkRun {
                    benchmarkId = "b1"
                    label = "N=2000"
                    workers = 2
                    bodies = 2_000
                    ticks = 50
                    avgTickMs = 120.0
                    p95TickMs = 150.0
                    avgComputeMs = 100.0
                    avgOverheadMs = 20.0
                },
            )

            val lista = benchmarkStore.list(Empty.getDefaultInstance())
            val erro = assertFailsWith<StatusException> { benchmarkStore.save(benchmarkRun { label = "x" }) }

            assertEquals(listOf("b1"), lista.runsList.map { it.benchmarkId })
            assertEquals(9L, lista.runsList.single().createdAtMs)
            assertEquals(20.0, lista.runsList.single().avgOverheadMs)
            assertEquals(Status.Code.INVALID_ARGUMENT, erro.status.code)
        }
}
