package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.gateway.infrastructure.config.GatewayProperties
import dev.orbithash.gateway.infrastructure.grpc.CoordinatorClient
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** API REST de consulta do gateway (`docs/04` §7.1); só traduz e delega. */
@RestController
@RequestMapping("/api")
internal class ApiController(
    private val coordinator: CoordinatorClient,
    private val hub: SessionHub,
    private val properties: GatewayProperties,
) {
    /** Situação do universo. */
    @GetMapping("/universe/status")
    fun status(): UniverseStatusResponse = UniverseStatusResponse.of(coordinator.status())

    /** Workers e anel de hash. */
    @GetMapping("/cluster")
    fun cluster(): ClusterResponse = ClusterResponse.of(coordinator.clusterView())

    /** Identificação deste gateway. */
    @GetMapping("/gateway")
    fun gateway(): GatewayResponse = GatewayResponse(properties.id, hub.size())
}
