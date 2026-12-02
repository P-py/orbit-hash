package dev.orbithash.coordinator.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.deregisterRequest
import dev.orbithash.contracts.v1.heartbeatRequest
import dev.orbithash.contracts.v1.injectFaultRequest
import dev.orbithash.contracts.v1.loadScenarioRequest
import dev.orbithash.contracts.v1.registerWorkerRequest
import dev.orbithash.contracts.v1.runBenchmarkRequest
import dev.orbithash.coordinator.application.control.ClusterViewQuery
import dev.orbithash.coordinator.application.control.ControlUniverseUseCase
import dev.orbithash.coordinator.application.control.InjectFaultUseCase
import dev.orbithash.coordinator.application.control.LoadScenarioUseCase
import dev.orbithash.coordinator.application.membership.DeregisterWorkerUseCase
import dev.orbithash.coordinator.application.membership.HeartbeatUseCase
import dev.orbithash.coordinator.application.membership.RegisterWorkerUseCase
import dev.orbithash.coordinator.application.metrics.MetricsAccumulator
import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.application.port.ScenarioPort
import dev.orbithash.coordinator.application.port.WorkerControlPort
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.command.CommandSequencer
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.kernel.time.FixedTimeSource
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import io.grpc.Status
import io.grpc.StatusException
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoordinatorGrpcServicesTest {
    private val relogio = FixedTimeSource()
    private val registro = WorkerRegistry()
    private val runtime = UniverseRuntime()
    private val eventos = EventPublisherPort { }
    private val cenarios =
        ScenarioPort { id, _, _ ->
            UniverseSnapshot(
                UniverseId("principal"),
                id,
                0,
                0.0,
                PhysicsParams(1.0, 0.01, 0.1),
                50.0,
                listOf(Body(BodyId("a"), BodyKind.STAR, "A", 1.0, 0.1, Vector2.ZERO, Vector2.ZERO, "cenario")),
                0,
            )
        }
    private val registroGrpc =
        WorkerRegistryGrpcService(
            RegisterWorkerUseCase(registro, eventos, runtime, relogio),
            HeartbeatUseCase(registro, relogio),
            DeregisterWorkerUseCase(registro, eventos, runtime),
        )
    private val controleGrpc =
        UniverseControlGrpcService(
            ControlUniverseUseCase(runtime, registro),
            LoadScenarioUseCase(runtime, cenarios, CommandSequencer(), eventos, registro, mockk(relaxed = true)),
            InjectFaultUseCase(registro, mockk<WorkerControlPort>(relaxed = true)),
            ClusterViewQuery(registro, MetricsAccumulator()),
        )

    @Test
    fun `deve aceitar o registro, os heartbeats e a saída quando o worker segue o protocolo`() =
        runTest {
            val registrado = registroGrpc.register(registrar(porta = 9095))
            val conhecido =
                registroGrpc.heartbeat(
                    heartbeatRequest {
                        workerId = "worker-1"
                        incarnation = "inc"
                    },
                )
            registroGrpc.deregister(
                deregisterRequest {
                    workerId = "worker-1"
                    incarnation = "inc"
                },
            )
            val depoisDeSair =
                registroGrpc.heartbeat(
                    heartbeatRequest {
                        workerId = "worker-1"
                        incarnation = "inc"
                    },
                )

            assertTrue(registrado.accepted)
            assertEquals(1_000, registrado.heartbeatIntervalMs)
            assertTrue(conhecido.known)
            assertFalse(depoisDeSair.known)
        }

    @Test
    fun `deve responder INVALID_ARGUMENT quando o registro traz porta inválida`() =
        runTest {
            val erro = assertFailsWith<StatusException> { registroGrpc.register(registrar(porta = 0)) }

            assertEquals(Status.Code.INVALID_ARGUMENT, erro.status.code)
        }

    @Test
    fun `deve responder UNAVAILABLE quando o universo ainda não foi carregado`() =
        runTest {
            val erro = assertFailsWith<StatusException> { controleGrpc.getStatus(Empty.getDefaultInstance()) }

            assertEquals(Status.Code.UNAVAILABLE, erro.status.code)
        }

    @Test
    fun `deve carregar o cenário, pausar e retomar quando recebe os comandos de controle`() =
        runTest {
            val carregado = controleGrpc.loadScenario(loadScenarioRequest { scenarioId = "figura-oito" })
            val pausado = controleGrpc.pause(Empty.getDefaultInstance())
            val retomado = controleGrpc.resume(Empty.getDefaultInstance())

            assertEquals("figura-oito", carregado.scenarioId)
            assertEquals(1, carregado.bodyCount)
            assertEquals("PAUSED", pausado.state.name)
            assertEquals("RUNNING", retomado.state.name)
        }

    @Test
    fun `deve recusar falha em worker inexistente e falha sem tipo quando injetada`() =
        runTest {
            val inexistente =
                controleGrpc.injectFault(
                    injectFaultRequest {
                        workerId = "fantasma"
                        crash = true
                    },
                )
            val semTipo =
                assertFailsWith<StatusException> {
                    controleGrpc.injectFault(
                        injectFaultRequest {
                            workerId =
                                "w1"
                        },
                    )
                }

            assertFalse(inexistente.applied)
            assertEquals(Status.Code.INVALID_ARGUMENT, semTipo.status.code)
        }

    @Test
    fun `deve mostrar o worker registrado na visão do cluster e recusar benchmark até a fase de benchmark`() =
        runTest {
            registroGrpc.register(registrar(porta = 9095))

            val visao = controleGrpc.getClusterView(Empty.getDefaultInstance())
            val benchmark = controleGrpc.runBenchmark(runBenchmarkRequest { bodyCount = 100 })

            assertEquals(listOf("worker-1"), visao.workersList.map { it.workerId })
            assertFalse(benchmark.accepted)
        }

    private fun registrar(porta: Int) =
        registerWorkerRequest {
            workerId = "worker-1"
            host = "10.0.0.4"
            port = porta
            incarnation = "inc"
        }
}
