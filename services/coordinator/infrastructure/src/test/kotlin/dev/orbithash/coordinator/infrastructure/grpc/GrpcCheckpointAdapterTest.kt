package dev.orbithash.coordinator.infrastructure.grpc

import dev.orbithash.contracts.v1.CheckpointStoreGrpcKt
import dev.orbithash.contracts.v1.loadLatestResponse
import dev.orbithash.contracts.v1.saveCheckpointResponse
import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.physics.PhysicsParams
import io.grpc.Status
import io.grpc.StatusException
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import dev.orbithash.contracts.v1.UniverseSnapshot as ProtoUniverseSnapshot

@OptIn(ExperimentalCoroutinesApi::class)
class GrpcCheckpointAdapterTest {
    private val stub = mockk<CheckpointStoreGrpcKt.CheckpointStoreCoroutineStub>()
    private val eventos = mockk<EventPublisherPort>(relaxed = true)
    private val principal = UniverseId("principal")

    init {
        every { stub.withDeadlineAfter(any(), any()) } returns stub
    }

    @Test
    fun `deve gravar em segundo plano e descartar os intermediários enquanto uma gravação está em andamento`() =
        runTest {
            val gravados = mutableListOf<Long>()
            val liberar = CompletableDeferred<Unit>()
            coEvery { stub.save(any(), any()) } coAnswers {
                val tick = firstArg<ProtoUniverseSnapshot>().tick
                gravados += tick
                if (tick == 100L) liberar.await()
                saveCheckpointResponse { checkpointId = tick / 100 }
            }
            val adaptador = GrpcCheckpointAdapter(stub, eventos, backgroundScope)

            adaptador.save(snapshot(100))
            runCurrent()
            adaptador.save(snapshot(200))
            adaptador.save(snapshot(300))
            liberar.complete(Unit)
            runCurrent()

            assertEquals(listOf(100L, 300L), gravados)
            verify { eventos.publish(CoordinatorEvent.CheckpointSaved(100, 1)) }
            verify { eventos.publish(CoordinatorEvent.CheckpointSaved(300, 3)) }
            verify(exactly = 2) { eventos.publish(any()) }
        }

    @Test
    fun `deve seguir gravando sem publicar evento quando uma gravação falha`() =
        runTest {
            coEvery { stub.save(match { it.tick == 100L }, any()) } throws StatusException(Status.UNAVAILABLE)
            coEvery { stub.save(match { it.tick == 200L }, any()) } returns saveCheckpointResponse { checkpointId = 9 }
            val adaptador = GrpcCheckpointAdapter(stub, eventos, backgroundScope)

            adaptador.save(snapshot(100))
            runCurrent()
            adaptador.save(snapshot(200))
            runCurrent()

            verify(exactly = 1) { eventos.publish(any()) }
            verify { eventos.publish(CoordinatorEvent.CheckpointSaved(200, 9)) }
        }

    @Test
    fun `deve devolver o checkpoint mais recente ou nada quando o universo não tem checkpoint`() =
        runTest {
            coEvery { stub.loadLatest(match { it.universeId == "principal" }, any()) } returns
                loadLatestResponse {
                    found = true
                    snapshot = CoordinatorProtoMapper.toProto(snapshot(400))
                }
            coEvery { stub.loadLatest(match { it.universeId == "outro" }, any()) } returns
                loadLatestResponse { found = false }
            val adaptador = GrpcCheckpointAdapter(stub, eventos, backgroundScope)

            assertEquals(snapshot(400), adaptador.loadLatest(principal))
            assertNull(adaptador.loadLatest(UniverseId("outro")))
            adaptador.close()
        }

    private fun snapshot(tick: Long) =
        UniverseSnapshot(
            principal,
            ScenarioId("vazio"),
            tick,
            tick * 0.002,
            PhysicsParams(1.0, 0.01, 0.1),
            50.0,
            emptyList(),
            tick / 10,
        )
}
