package dev.orbithash.gateway.infrastructure.config

import dev.orbithash.contracts.v1.UniverseControlGrpc
import dev.orbithash.gateway.infrastructure.amqp.StateFrameListener
import dev.orbithash.gateway.infrastructure.grpc.CoordinatorClient
import dev.orbithash.gateway.infrastructure.web.GatewayWebSocketHandler
import dev.orbithash.gateway.infrastructure.web.SessionHub
import org.springframework.amqp.core.Binding
import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.Declarables
import org.springframework.amqp.core.FanoutExchange
import org.springframework.amqp.core.Queue
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.grpc.client.GrpcChannelFactory
import org.springframework.web.socket.config.annotation.EnableWebSocket
import org.springframework.web.socket.config.annotation.WebSocketConfigurer
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean

/** Montagem do gateway: fila de estado, WebSocket, REST e cliente gRPC do coordenador. */
@Configuration
@EnableWebSocket
@EnableConfigurationProperties(GatewayProperties::class)
internal class GatewayConfig(
    private val properties: GatewayProperties,
) : WebSocketConfigurer {
    /** Sessões WebSocket abertas. */
    @Bean
    fun sessionHub() = SessionHub()

    /** Tratamento das conexões em `/ws`. */
    @Bean
    fun gatewayWebSocketHandler(hub: SessionHub) = GatewayWebSocketHandler(hub, properties.id)

    override fun registerWebSocketHandlers(registry: WebSocketHandlerRegistry) {
        registry.addHandler(gatewayWebSocketHandler(sessionHub()), "/ws").setAllowedOriginPatterns("*")
    }

    /** Limita as mensagens recebidas dos navegadores a 4 KB (`docs/08` §4.6). */
    @Bean
    fun webSocketContainer() =
        ServletServerContainerFactoryBean().apply {
            setMaxTextMessageBufferSize(MAX_INCOMING_MESSAGE_BYTES)
            setMaxBinaryMessageBufferSize(MAX_INCOMING_MESSAGE_BYTES)
        }

    /** Fila exclusiva deste gateway: some quando ele desconecta e guarda só os 3 quadros mais recentes. */
    @Bean
    fun stateQueue(): Queue =
        Queue(
            "$STATE_EXCHANGE.${properties.id}",
            false,
            true,
            true,
            mapOf("x-max-length" to STATE_QUEUE_MAX_LENGTH, "x-overflow" to "drop-head"),
        )

    /** Exchange de estado, fila deste gateway e a ligação entre eles. */
    @Bean
    fun stateTopology(stateQueue: Queue): Declarables {
        val exchange = FanoutExchange(STATE_EXCHANGE, true, false)
        val binding: Binding = BindingBuilder.bind(stateQueue).to(exchange)
        return Declarables(exchange, stateQueue, binding)
    }

    /** Consumidor dos quadros de estado. */
    @Bean
    fun stateFrameListener(hub: SessionHub) = StateFrameListener(hub)

    /** Cliente gRPC de controle do coordenador. */
    @Bean
    fun coordinatorClient(channels: GrpcChannelFactory) =
        CoordinatorClient(UniverseControlGrpc.newBlockingStub(channels.createChannel(COORDINATOR_CHANNEL)))

    private companion object {
        const val STATE_EXCHANGE = "orbithash.state"
        const val STATE_QUEUE_MAX_LENGTH = 3
        const val MAX_INCOMING_MESSAGE_BYTES = 4 * 1024

        /** Canal configurado em `spring.grpc.client.channel.coordinator`. */
        const val COORDINATOR_CHANNEL = "coordinator"
    }
}
