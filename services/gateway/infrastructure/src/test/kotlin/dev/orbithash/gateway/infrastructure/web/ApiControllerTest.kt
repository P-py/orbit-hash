package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.contracts.v1.RunState
import dev.orbithash.contracts.v1.WorkerStatus
import dev.orbithash.contracts.v1.clusterView
import dev.orbithash.contracts.v1.injectFaultResponse
import dev.orbithash.contracts.v1.ringPoint
import dev.orbithash.contracts.v1.scenarioSummary
import dev.orbithash.contracts.v1.universeStatus
import dev.orbithash.contracts.v1.workerView
import dev.orbithash.gateway.infrastructure.config.GatewayProperties
import dev.orbithash.gateway.infrastructure.grpc.CoordinatorClient
import dev.orbithash.gateway.infrastructure.grpc.ScenarioClient
import io.grpc.Status
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.http.HttpInputMessage
import org.springframework.http.HttpStatus
import org.springframework.http.converter.HttpMessageNotReadableException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ApiControllerTest {
    private val coordenador = mockk<CoordinatorClient>()
    private val catalogo = mockk<ScenarioClient>()
    private val controlador = ApiController(coordenador, catalogo, SessionHub(), GatewayProperties("gateway-2"))
    private val pausado =
        universeStatus {
            scenarioId = "vazio"
            state = RunState.PAUSED
        }

    @Test
    fun `deve listar os cenários do catálogo em JSON`() {
        every { catalogo.list() } returns
            listOf(
                scenarioSummary {
                    id = "vazio"
                    name = "Vazio"
                    description = "Nenhum corpo"
                },
            )

        val resposta = controlador.scenarios()

        assertEquals(listOf(ScenarioResponse("vazio", "Vazio", "Nenhum corpo", 0, false)), resposta)
    }

    @Test
    fun `deve carregar o cenário com os padrões quando quantidade e semente não vêm no pedido`() {
        every { coordenador.loadScenario("vazio", 0, 0L) } returns pausado
        every { coordenador.loadScenario("nuvem", 500, 42L) } returns pausado

        val padrao = controlador.loadScenario(LoadScenarioBody("vazio"))
        controlador.loadScenario(LoadScenarioBody("nuvem", bodyCount = 500, seed = 42))

        assertEquals("vazio", padrao.scenarioId)
        verify { coordenador.loadScenario("nuvem", 500, 42L) }
    }

    @Test
    fun `deve devolver a nova situação quando pausa e retoma o universo`() {
        every { coordenador.pause() } returns pausado
        every { coordenador.resume() } returns universeStatus { state = RunState.RUNNING }

        assertEquals("PAUSED", controlador.pause().state)
        assertEquals("RUNNING", controlador.resume().state)
    }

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
            ErrorResponse("servico-indisponivel", "O serviço não respondeu (UNAVAILABLE)"),
            indisponivel.body,
        )
        assertEquals(HttpStatus.NOT_FOUND, inexistente.statusCode)
        assertEquals(ErrorResponse("nao-encontrado", "Cenário inexistente: x"), inexistente.body)
    }

    @Test
    fun `deve responder 400 em JSON quando o corpo do pedido é inválido`() {
        val erro = HttpMessageNotReadableException("sem scenarioId", mockk<HttpInputMessage>())

        val resposta = ApiExceptionHandler().onUnreadableBody(erro)

        assertEquals(HttpStatus.BAD_REQUEST, resposta.statusCode)
        assertEquals("pedido-invalido", resposta.body?.error)
    }

    @Test
    fun `deve repassar o atraso ao coordenador e devolver se ele foi aplicado`() {
        every { coordenador.setWorkerDelay("w1", 800) } returns
            injectFaultResponse {
                applied = true
                message = "atraso de 800 ms aplicado em w1"
            }

        val resposta = controlador.delayWorker("w1", DelayBody(800))

        assertEquals(FaultResponse(true, "atraso de 800 ms aplicado em w1"), resposta)
    }

    @Test
    fun `deve recusar o atraso sem chamar o coordenador quando ele falta ou passa de 3000 ms`() {
        val semAtraso = assertFailsWith<InvalidRequestException> { controlador.delayWorker("w1", DelayBody()) }
        assertFailsWith<InvalidRequestException> { controlador.delayWorker("w1", DelayBody(3_001)) }

        assertEquals(
            ErrorResponse("pedido-invalido", "O atraso deve ir de 0 a 3000 ms"),
            ApiExceptionHandler().onInvalidRequest(semAtraso).body,
        )
        verify(exactly = 0) { coordenador.setWorkerDelay(any(), any()) }
    }

    @Test
    fun `deve devolver aplicado falso com a mensagem quando o worker a derrubar não existe`() {
        every { coordenador.crashWorker("w9") } returns
            injectFaultResponse {
                applied = false
                message = "o worker w9 não está no cluster"
            }

        assertEquals(FaultResponse(false, "o worker w9 não está no cluster"), controlador.crashWorker("w9"))
    }
}
