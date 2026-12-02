package dev.orbithash.gateway.infrastructure.web

import org.slf4j.LoggerFactory
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Sessões WebSocket abertas neste gateway e o envio dos quadros a todas elas.
 *
 * Cada sessão é envolvida num decorador que permite envios concorrentes e, se o navegador ficar para
 * trás, descarta os quadros mais antigos do buffer: o que importa é sempre o quadro mais recente.
 */
internal class SessionHub(
    private val sendTimeLimitMillis: Int = DEFAULT_SEND_TIME_LIMIT_MILLIS,
    private val bufferSizeLimitBytes: Int = DEFAULT_BUFFER_SIZE_LIMIT_BYTES,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val sessions = ConcurrentHashMap<String, WebSocketSession>()

    /** Quantidade de sessões abertas. */
    fun size(): Int = sessions.size

    /** Passa a enviar quadros para [session]. */
    fun add(session: WebSocketSession) {
        sessions[session.id] =
            ConcurrentWebSocketSessionDecorator(
                session,
                sendTimeLimitMillis,
                bufferSizeLimitBytes,
                ConcurrentWebSocketSessionDecorator.OverflowStrategy.DROP,
            )
    }

    /** Para de enviar quadros para a sessão [sessionId]. */
    fun remove(sessionId: String) {
        sessions.remove(sessionId)
    }

    /** Envia uma mensagem só para a sessão [sessionId]. */
    fun send(
        sessionId: String,
        text: String,
    ) {
        sessions[sessionId]?.let { send(it, TextMessage(text)) }
    }

    /** Envia [text] a todas as sessões abertas; sessões com falha são descartadas. */
    fun broadcast(text: String) {
        val message = TextMessage(text)
        sessions.values.forEach { send(it, message) }
    }

    private fun send(
        session: WebSocketSession,
        message: TextMessage,
    ) {
        if (!session.isOpen) {
            sessions.remove(session.id)
            return
        }
        try {
            session.sendMessage(message)
        } catch (e: IOException) {
            log.debug("Falha ao enviar para a sessão {}: {}", session.id, e.message)
            sessions.remove(session.id)
        } catch (e: IllegalStateException) {
            log.debug("Sessão {} descartada: {}", session.id, e.message)
            sessions.remove(session.id)
        }
    }

    private companion object {
        const val DEFAULT_SEND_TIME_LIMIT_MILLIS = 2_000
        const val DEFAULT_BUFFER_SIZE_LIMIT_BYTES = 512 * 1024
    }
}
