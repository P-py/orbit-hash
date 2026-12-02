package dev.orbithash.worker.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.ComputeForcesRequest
import dev.orbithash.contracts.v1.computeForcesRequest
import dev.orbithash.contracts.v1.physicsParams
import dev.orbithash.contracts.v1.setArtificialDelayRequest
import dev.orbithash.kernel.time.FixedTimeSource
import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.GravityKernel
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.VectorArrays
import dev.orbithash.worker.application.ChaosSettings
import dev.orbithash.worker.application.ComputeForcesUseCase
import dev.orbithash.worker.infrastructure.runtime.ProcessTerminator
import dev.orbithash.worker.infrastructure.runtime.WorkerIdentity
import io.grpc.Status
import io.grpc.StatusException
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ForceCalculatorGrpcServiceTest {
    private val chaos = ChaosSettings()
    private val terminador = mockk<ProcessTerminator>(relaxed = true)
    private val identidade = WorkerIdentity("worker-abc", "inc-1", "10.0.0.5", 9095)
    private val servico =
        ForceCalculatorGrpcService(ComputeForcesUseCase(chaos, FixedTimeSource()), chaos, identidade, terminador)

    @Test
    fun `deve responder com as acelerações do kernel na ordem dos alvos quando recebe um pedido`() =
        runTest {
            val pedido = pedido(alvos = listOf(2, 0))

            val resposta = servico.computeForces(pedido)

            val esperado = VectorArrays.zeros(2)
            GravityKernel.accelerations(
                BodyArrays(
                    pedido.xsList.toDoubleArray(),
                    pedido.ysList.toDoubleArray(),
                    pedido.massesList.toDoubleArray(),
                ),
                intArrayOf(2, 0),
                PhysicsParams(1.0, 0.01, 0.1),
                esperado,
            )
            assertEquals(42, resposta.tick)
            assertEquals("worker-abc", resposta.workerId)
            assertEquals(listOf(2, 0), resposta.targetIndicesList)
            assertEquals(esperado.xs.toList(), resposta.axList)
            assertEquals(esperado.ys.toList(), resposta.ayList)
        }

    @Test
    fun `deve responder INVALID_ARGUMENT quando os arrays do pedido têm tamanhos diferentes`() =
        runTest {
            val pedido = pedido(alvos = listOf(0)).toBuilder().addXs(9.0).build()

            val erro = assertFailsWith<StatusException> { servico.computeForces(pedido) }

            assertEquals(Status.Code.INVALID_ARGUMENT, erro.status.code)
        }

    @Test
    fun `deve guardar o atraso quando ele é válido e recusar quando está fora do intervalo`() =
        runTest {
            servico.setArtificialDelay(setArtificialDelayRequest { delayMs = 800 })

            val erro =
                assertFailsWith<StatusException> {
                    servico.setArtificialDelay(
                        setArtificialDelayRequest {
                            delayMs =
                                5_000
                        },
                    )
                }

            assertEquals(800, chaos.delayMillis)
            assertEquals(Status.Code.INVALID_ARGUMENT, erro.status.code)
        }

    @Test
    fun `deve responder e agendar o encerramento do processo quando recebe a queda`() =
        runTest {
            val resposta = servico.crash(Empty.getDefaultInstance())

            assertEquals(Empty.getDefaultInstance(), resposta)
            verify(exactly = 1) { terminador.haltAfter(100) }
        }

    private fun pedido(alvos: List<Int>): ComputeForcesRequest =
        computeForcesRequest {
            tick = 42
            params =
                physicsParams {
                    g = 1.0
                    dt = 0.01
                    softening = 0.1
                }
            xs += listOf(0.0, 3.0, -1.0)
            ys += listOf(0.0, 4.0, 2.0)
            masses += listOf(2.0, 1.0, 0.5)
            targetIndices += alvos
        }
}
