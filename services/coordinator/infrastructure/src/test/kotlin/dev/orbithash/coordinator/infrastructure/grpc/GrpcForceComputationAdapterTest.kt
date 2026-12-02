package dev.orbithash.coordinator.infrastructure.grpc

import dev.orbithash.contracts.v1.ForceCalculatorGrpcKt
import dev.orbithash.contracts.v1.computeForcesResponse
import dev.orbithash.coordinator.application.port.ForceRequest
import dev.orbithash.coordinator.application.port.WorkerFailure
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.ring.PartitionPlan
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.PhysicsParams
import io.grpc.Status
import io.grpc.StatusException
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

class GrpcForceComputationAdapterTest {
    private val w1 = WorkerId("w1")
    private val w2 = WorkerId("w2")
    private val w3 = WorkerId("w3")
    private val provedor = mockk<WorkerStubProvider>(relaxed = true)
    private val stub1 = stub()
    private val stub2 = stub()
    private val adaptador = GrpcForceComputationAdapter(provedor, Duration.ofMillis(2_500))

    @Test
    fun `deve juntar sucessos e falhas de todos os workers quando um deles estoura o prazo`() =
        runTest {
            every { provedor.stubFor(w1, any()) } returns stub1
            every { provedor.stubFor(w2, any()) } returns stub2
            coEvery { stub1.computeForces(any(), any()) } returns
                computeForcesResponse {
                    targetIndices += listOf(0, 2)
                    ax += listOf(1.0, 2.0)
                    ay += listOf(3.0, 4.0)
                    computeNanos = 7
                }
            coEvery { stub2.computeForces(any(), any()) } throws StatusException(Status.DEADLINE_EXCEEDED)

            val resultado = adaptador.compute(pedido(w1 to intArrayOf(0, 2), w2 to intArrayOf(1)))

            assertEquals(listOf(w1), resultado.successes.map { it.workerId })
            assertEquals(listOf(WorkerFailure(w2, "falha em ComputeForces: DEADLINE_EXCEEDED")), resultado.failures)
        }

    @Test
    fun `deve falhar sem chamar a rede quando o endereço do worker é desconhecido`() =
        runTest {
            val resultado = adaptador.compute(pedido(w3 to intArrayOf(0)))

            assertEquals(listOf(WorkerFailure(w3, "endereço do worker desconhecido")), resultado.failures)
            verify(exactly = 0) { provedor.stubFor(w3, any()) }
        }

    @Test
    fun `deve fechar os canais dos workers que saíram quando calcula um tick`() =
        runTest {
            adaptador.compute(pedido())

            verify { provedor.retainOnly(setOf(w1, w2)) }
        }

    private fun stub(): ForceCalculatorGrpcKt.ForceCalculatorCoroutineStub =
        mockk<ForceCalculatorGrpcKt.ForceCalculatorCoroutineStub>().also {
            every { it.withDeadlineAfter(any(), any()) } returns it
        }

    private fun pedido(vararg particoes: Pair<WorkerId, IntArray>) =
        ForceRequest(
            tick = 1,
            plan = PartitionPlan(particoes.toMap()),
            bodies = BodyArrays(DoubleArray(3), DoubleArray(3), DoubleArray(3) { 1.0 }),
            params = PhysicsParams(1.0, 0.01, 0.1),
            addresses = mapOf(w1 to WorkerAddress("10.0.0.1", 9095), w2 to WorkerAddress("10.0.0.2", 9095)),
        )
}
