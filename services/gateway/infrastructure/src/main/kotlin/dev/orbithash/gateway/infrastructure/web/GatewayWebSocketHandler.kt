package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.gateway.application.StalenessMonitor
import dev.orbithash.gateway.application.command.HandleClientMessageUseCase
import dev.orbithash.gateway.application.command.MessageReply
import dev.orbithash.gateway.infrastructure.runtime.StalenessLoop
import org.slf4j.LoggerFactory
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.handler.TextWebSocketHandler
import tools.jackson.databind.json.JsonMapper

/**
 * Conexões WebSocket dos navegadores em `/ws`: registra a sessão, envia a saudação (e o aviso de
 * coordenador indisponível, se for o caso) e trata as mensagens recebidas. Uma mensagem recusada vira
 * `{"type":"error","message":…}` só para quem a enviou.
 */
internal class GatewayWebSocketHandler(
    private val hub: SessionHub,
    private val gatewayId: String,
    private val parser: ClientMessageParser,
    private val messages: HandleClientMessageUseCase,
    private val json: JsonMapper,
    private val monitor: StalenessMonitor,
) : TextWebSocketHandler() {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun afterConnectionEstablished(session: WebSocketSession) {
        hub.add(session)
        hub.send(session.id, "{\"type\":\"welcome\",\"gatewayId\":\"$gatewayId\",\"sessionId\":\"${session.id}\"}")
        if (!monitor.available) hub.send(session.id, StalenessLoop.message(false))
        log.info("Navegador conectado (sessão {}); {} sessões abertas", session.id, hub.size())
    }

    override fun handleTextMessage(
        session: WebSocketSession,
        message: TextMessage,
    ) {
        val reply =
            try {
                messages.execute(session.id, parser.parse(message.payload))
            } catch (e: InvalidClientMessageException) {
                MessageReply.Error("Mensagem inválida: ${e.message}")
            }
        if (reply is MessageReply.Error) {
            hub.send(session.id, json.writeValueAsString(linkedMapOf("type" to "error", "message" to reply.message)))
        }
    }

    override fun afterConnectionClosed(
        session: WebSocketSession,
        status: CloseStatus,
    ) {
        hub.remove(session.id)
        messages.close(session.id)
        log.info("Navegador desconectado (sessão {}); {} sessões abertas", session.id, hub.size())
    }
}
