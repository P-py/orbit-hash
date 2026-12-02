package dev.orbithash.worker.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.WorkerRegistryGrpcKt
import dev.orbithash.contracts.v1.heartbeatResponse
import dev.orbithash.contracts.v1.registerWorkerResponse
import dev.orbithash.worker.infrastructure.runtime.WorkerIdentity
import io.grpc.Status
import io.grpc.StatusException
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegistrationClientTest {
    private val stub = mockk<WorkerRegistryGrpcKt.WorkerRegistryCoroutineStub>()
    private val identidade = WorkerIdentity("worker-abc", "inc-1", "10.0.0.5", 9095)
    private var excluido = 0
    private val cliente = RegistrationClient(stub, identidade, onDropped = { excluido += 1 })

    init {
        every { stub.withDeadlineAfter(any(), any()) } returns stub
    }

    @Test
    fun `deve registrar com a identidade do worker quando dá o primeiro passo`() =
        runTest {
            coEvery { stub.register(any(), any()) } returns
                registerWorkerResponse {
                    accepted = true
                    heartbeatIntervalMs = 1_000
                }

            cliente.step()

            assertTrue(cliente.isRegistered)
            coVerify {
                stub.register(match { it.workerId == "worker-abc" && it.host == "10.0.0.5" && it.port == 9095 }, any())
            }
        }

    @Test
    fun `deve avisar a exclusão e voltar a registrar quando o heartbeat responde desconhecido`() =
        runTest {
            coEvery { stub.register(any(), any()) } returns registerWorkerResponse { accepted = true }
            coEvery { stub.heartbeat(any(), any()) } returns heartbeatResponse { known = false }
            cliente.step()

            cliente.step()

            assertFalse(cliente.isRegistered)
            assertEquals(1, excluido)
        }

    @Test
    fun `deve continuar sem registro e sem lançar exceção quando o coordenador está fora do ar`() =
        runTest {
            coEvery { stub.register(any(), any()) } throws StatusException(Status.UNAVAILABLE)

            cliente.step()

            assertFalse(cliente.isRegistered)
        }

    @Test
    fun `deve avisar a saída só quando está registrado`() =
        runTest {
            coEvery { stub.deregister(any(), any()) } returns Empty.getDefaultInstance()
            coEvery { stub.register(any(), any()) } returns registerWorkerResponse { accepted = true }
            cliente.deregister()
            coVerify(exactly = 0) { stub.deregister(any(), any()) }

            cliente.step()
            cliente.deregister()

            coVerify(exactly = 1) { stub.deregister(match { it.incarnation == "inc-1" }, any()) }
        }
}
