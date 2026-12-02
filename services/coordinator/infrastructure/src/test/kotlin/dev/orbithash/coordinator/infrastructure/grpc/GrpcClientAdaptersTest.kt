package dev.orbithash.coordinator.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.ForceCalculatorGrpcKt
import dev.orbithash.contracts.v1.ScenarioCatalogGrpcKt
import dev.orbithash.contracts.v1.body
import dev.orbithash.contracts.v1.physicsParams
import dev.orbithash.contracts.v1.universeSnapshot
import dev.orbithash.contracts.v1.vec2
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerMember
import dev.orbithash.coordinator.domain.cluster.WorkerStatus
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.kernel.id.WorkerId
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import dev.orbithash.contracts.v1.BodyKind as ProtoBodyKind

class GrpcClientAdaptersTest {
    @Test
    fun `deve pedir o cenário e devolvê-lo com o universo do coordenador quando o scenario-service responde`() =
        runTest {
            val stub = mockk<ScenarioCatalogGrpcKt.ScenarioCatalogCoroutineStub>()
            every { stub.withDeadlineAfter(any(), any()) } returns stub
            coEvery { stub.buildScenario(any(), any()) } returns
                universeSnapshot {
                    scenarioId = "figura-oito"
                    params =
                        physicsParams {
                            g = 1.0
                            dt = 0.001
                            escapeRadius = 50.0
                        }
                    bodies +=
                        body {
                            id = "estrela-a"
                            kind = ProtoBodyKind.STAR
                            name = "Estrela A"
                            mass = 1.0
                            radius = 0.05
                            position = vec2 { x = -0.97 }
                            velocity = vec2 { y = 0.4 }
                            createdBy = "cenario"
                        }
                }

            val snapshot = GrpcScenarioAdapter(stub, UniverseId("principal")).build(ScenarioId("figura-oito"), 0, 0)

            assertEquals(UniverseId("principal"), snapshot.universeId)
            assertEquals(1, snapshot.bodies.size)
            assertEquals(50.0, snapshot.escapeRadius)
            coVerify { stub.buildScenario(match { it.scenarioId == "figura-oito" }, any()) }
        }

    @Test
    fun `deve enviar atraso e queda ao worker certo quando a falha é injetada`() =
        runTest {
            val stub = mockk<ForceCalculatorGrpcKt.ForceCalculatorCoroutineStub>()
            every { stub.withDeadlineAfter(any(), any()) } returns stub
            coEvery { stub.setArtificialDelay(any(), any()) } returns Empty.getDefaultInstance()
            coEvery { stub.crash(any(), any()) } returns Empty.getDefaultInstance()
            val provedor = mockk<WorkerStubProvider>()
            val membro =
                WorkerMember(WorkerId("w1"), WorkerAddress("10.0.0.1", 9095), "inc", 0, 0, WorkerStatus.ALIVE, 0, 0)
            every { provedor.stubFor(membro.id, membro.address) } returns stub
            val adaptador = GrpcWorkerControlAdapter(provedor)

            adaptador.setArtificialDelay(membro, 800)
            adaptador.crash(membro)

            coVerify { stub.setArtificialDelay(match { it.delayMs == 800 }, any()) }
            coVerify { stub.crash(any(), any()) }
        }
}
