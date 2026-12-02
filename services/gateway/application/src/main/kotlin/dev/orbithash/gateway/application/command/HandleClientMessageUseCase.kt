package dev.orbithash.gateway.application.command

import dev.orbithash.kernel.time.TimeSource
import java.util.UUID

/**
 * Trata as mensagens que os navegadores mandam ao gateway.
 *
 * `hello` define o apelido da sessão. Um comando passa, nesta ordem, por: apelido definido, limite de
 * taxa e validação; só então é publicado na fila de comandos. O limite vem antes da validação para que
 * comandos inválidos também gastem fichas.
 */
class HandleClientMessageUseCase(
    private val gatewayId: String,
    private val publisher: CommandPublisherPort,
    private val time: TimeSource,
    private val sessions: SessionRegistry = SessionRegistry(),
    private val limiter: RateLimiter = RateLimiter(time),
    private val newCommandId: () -> String = { UUID.randomUUID().toString() },
) {
    /** Trata [message], recebida da sessão [sessionId]. */
    fun execute(
        sessionId: String,
        message: ClientMessage,
    ): MessageReply =
        when (message) {
            is ClientMessage.Hello -> hello(sessionId, message.nickname.trim())
            is ClientCommand -> command(sessionId, message)
        }

    /** Esquece o apelido e o limite de taxa da sessão encerrada. */
    fun close(sessionId: String) {
        sessions.forget(sessionId)
        limiter.forget(sessionId)
    }

    private fun hello(
        sessionId: String,
        nickname: String,
    ): MessageReply {
        val problem = CommandValidator.validateNickname(nickname)
        if (problem != null) return MessageReply.Error(problem)
        sessions.identify(sessionId, nickname)
        return MessageReply.Ok
    }

    private fun command(
        sessionId: String,
        command: ClientCommand,
    ): MessageReply {
        val nickname = sessions.nicknameOf(sessionId) ?: return MessageReply.Error(NO_NICKNAME)
        if (!limiter.tryAcquire(sessionId)) return MessageReply.Error(SLOW_DOWN)
        val problem = CommandValidator.validate(command)
        if (problem != null) return MessageReply.Error("Comando rejeitado: $problem")
        val queued = QueuedCommand(newCommandId(), nickname, gatewayId, time.nowMillis(), command)
        return if (publisher.publish(queued)) MessageReply.Ok else MessageReply.Error(QUEUE_UNAVAILABLE)
    }

    private companion object {
        const val NO_NICKNAME = "Escolha um apelido antes de enviar comandos"
        const val SLOW_DOWN = "devagar 🙂"
        const val QUEUE_UNAVAILABLE = "A fila de comandos está indisponível; tente de novo em instantes"
    }
}
