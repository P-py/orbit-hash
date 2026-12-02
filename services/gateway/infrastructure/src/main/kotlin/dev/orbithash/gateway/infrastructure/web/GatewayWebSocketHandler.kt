package dev.orbithash.gateway.infrastructure.web

import org.slf4j.LoggerFactory
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.handler.TextWebSocketHandler

/** Conexões WebSocket dos navegadores em `/ws`: registra a sessão e envia a saudação. */
internal class GatewayWebSocketHandler(
    private val hub: SessionHub,
    private val gatewayId: String,
) : TextWebSocketHandler() {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun afterConnectionEstablished(session: WebSocketSession) {
        hub.add(session)
        hub.send(session.id, "{\"type\":\"welcome\",\"gatewayId\":\"$gatewayId\",\"sessionId\":\"${session.id}\"}")
        log.info("Navegador conectado (sessão {}); {} sessões abertas", session.id, hub.size())
    }

    override fun afterConnectionClosed(
        session: WebSocketSession,
        status: CloseStatus,
    ) {
        hub.remove(session.id)
        log.info("Navegador desconectado (sessão {}); {} sessões abertas", session.id, hub.size())
    }
}
