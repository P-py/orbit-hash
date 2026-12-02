package dev.orbithash.gateway.infrastructure.config

import dev.orbithash.gateway.infrastructure.web.GatewayWebSocketHandler
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.socket.config.annotation.EnableWebSocket
import org.springframework.web.socket.config.annotation.WebSocketConfigurer
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean

/** Registro do WebSocket `/ws` e limite de tamanho das mensagens recebidas. */
@Configuration
@EnableWebSocket
internal class WebSocketConfig(
    private val handler: GatewayWebSocketHandler,
) : WebSocketConfigurer {
    override fun registerWebSocketHandlers(registry: WebSocketHandlerRegistry) {
        registry.addHandler(handler, "/ws").setAllowedOriginPatterns("*")
    }

    /** Limita as mensagens recebidas dos navegadores a 4 KB (`docs/08` §4.6). */
    @Bean
    fun webSocketContainer() =
        ServletServerContainerFactoryBean().apply {
            setMaxTextMessageBufferSize(MAX_INCOMING_MESSAGE_BYTES)
            setMaxBinaryMessageBufferSize(MAX_INCOMING_MESSAGE_BYTES)
        }

    private companion object {
        const val MAX_INCOMING_MESSAGE_BYTES = 4 * 1024
    }
}
