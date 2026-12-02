package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.gateway.infrastructure.config.GatewayProperties
import dev.orbithash.gateway.infrastructure.grpc.CoordinatorClient
import dev.orbithash.gateway.infrastructure.grpc.ScenarioClient
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** API REST do gateway (`docs/04` §7.1): consulta e controle do universo; só traduz e delega. */
@RestController
@RequestMapping("/api")
internal class ApiController(
    private val coordinator: CoordinatorClient,
    private val scenarios: ScenarioClient,
    private val hub: SessionHub,
    private val properties: GatewayProperties,
) {
    /** Situação do universo. */
    @GetMapping("/universe/status")
    fun status(): UniverseStatusResponse = UniverseStatusResponse.of(coordinator.status())

    /** Cenários disponíveis. */
    @GetMapping("/scenarios")
    fun scenarios(): List<ScenarioResponse> = scenarios.list().map(ScenarioResponse::of)

    /** Troca o universo, para todos os usuários, pelo estado inicial do cenário pedido. */
    @PostMapping("/universe/scenario")
    fun loadScenario(
        @RequestBody request: LoadScenarioBody,
    ): UniverseStatusResponse =
        UniverseStatusResponse.of(
            coordinator.loadScenario(request.scenarioId, request.bodyCount ?: 0, request.seed ?: 0L),
        )

    /** Pausa o universo. */
    @PostMapping("/universe/pause")
    fun pause(): UniverseStatusResponse = UniverseStatusResponse.of(coordinator.pause())

    /** Retoma o universo. */
    @PostMapping("/universe/resume")
    fun resume(): UniverseStatusResponse = UniverseStatusResponse.of(coordinator.resume())

    /** Workers e anel de hash. */
    @GetMapping("/cluster")
    fun cluster(): ClusterResponse = ClusterResponse.of(coordinator.clusterView())

    /**
     * Deixa um worker lento: atraso artificial antes de cada cálculo.
     *
     * @throws InvalidRequestException se `delayMs` faltar ou estiver fora de 0 a 3000.
     */
    @PostMapping("/chaos/workers/{workerId}/delay")
    fun delayWorker(
        @PathVariable workerId: String,
        @RequestBody request: DelayBody,
    ): FaultResponse {
        val delayMs = request.delayMs
        if (delayMs == null || delayMs !in VALID_DELAY) {
            throw InvalidRequestException("O atraso deve ir de 0 a 3000 ms")
        }
        return FaultResponse.of(coordinator.setWorkerDelay(workerId, delayMs))
    }

    /** Derruba um worker; os corpos dele passam para os demais. */
    @PostMapping("/chaos/workers/{workerId}/crash")
    fun crashWorker(
        @PathVariable workerId: String,
    ): FaultResponse = FaultResponse.of(coordinator.crashWorker(workerId))

    /** Identificação deste gateway. */
    @GetMapping("/gateway")
    fun gateway(): GatewayResponse = GatewayResponse(properties.id, hub.size())

    private companion object {
        val VALID_DELAY = 0..3_000
    }
}
