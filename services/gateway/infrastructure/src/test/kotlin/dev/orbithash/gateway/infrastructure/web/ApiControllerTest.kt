package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.contracts.v1.RunState
import dev.orbithash.contracts.v1.WorkerStatus
import dev.orbithash.contracts.v1.clusterView
import dev.orbithash.contracts.v1.ringPoint
import dev.orbithash.contracts.v1.universeStatus
import dev.orbithash.contracts.v1.workerView
import dev.orbithash.gateway.infrastructure.config.GatewayProperties
import dev.orbithash.gateway.infrastructure.grpc.CoordinatorClient
import io.grpc.Status
import io.mockk.every
import io.mockk.mockk
import org.springframework.http.HttpStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class ApiControllerTest {
    private val coordenador = mockk<CoordinatorClient>()
    private val controlador = ApiController(coordenador, SessionHub(), GatewayProperties("gateway-2"))

    @Test
    fun `deve devolver a situação do universo em JSON quando o coordenador responde`() {
        every { coordenador.status() } returns
            universeStatus {
                universeId = "principal"
                scenarioId = "sistema-solar"
                tick = 120
                simTime = 0.24
                bodyCount = 159
                state = RunState.RUNNING
                activeWorkers = 2
            }

        val resposta = controlador.status()

        assertEquals(UniverseStatusResponse("principal", "sistema-solar", 120, 0.24, 159, "RUNNING", 2), resposta)
    }

    @Test
    fun `deve devolver workers e anel quando consulta o cluster`() {
        every { coordenador.clusterView() } returns
            clusterView {
                workers +=
                    workerView {
                        workerId = "w1"
                        address = "10.0.0.2:9095"
                        status = WorkerStatus.ALIVE
                        assignedBodies = 80
                        lastComputeMs = 1.5
                        colorIndex = 1
                    }
                ring +=
                    ringPoint {
                        workerId = "w1"
                        angle = 0.5
                    }
                virtualNodesPerWorker = 128
            }

        val resposta = controlador.cluster()

        assertEquals(WorkerResponse("w1", "10.0.0.2:9095", "ALIVE", 80, 1.5, 0, 1), resposta.workers.single())
        assertEquals(listOf(RingPointResponse("w1", 0.5)), resposta.ring)
        assertEquals(128, resposta.virtualNodesPerWorker)
    }

    @Test
    fun `deve informar o id do gateway e as sessões abertas`() {
        assertEquals(GatewayResponse("gateway-2", 0), controlador.gateway())
    }

    @Test
    fun `deve responder 503 em JSON quando o coordenador está fora do ar e 404 quando algo não existe`() {
        val tratador = ApiExceptionHandler()

        val indisponivel = tratador.onGrpcError(Status.UNAVAILABLE.asRuntimeException())
        val inexistente =
            tratador.onGrpcError(
                Status.NOT_FOUND.withDescription("Cenário inexistente: x").asRuntimeException(),
            )

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, indisponivel.statusCode)
        assertEquals(
            ErrorResponse("servico-indisponivel", "O coordenador não respondeu (UNAVAILABLE)"),
            indisponivel.body,
        )
        assertEquals(HttpStatus.NOT_FOUND, inexistente.statusCode)
        assertEquals(ErrorResponse("nao-encontrado", "Cenário inexistente: x"), inexistente.body)
    }
}
