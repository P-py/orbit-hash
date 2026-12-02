package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.gateway.application.command.ClientCommand
import dev.orbithash.gateway.application.command.ClientMessage
import tools.jackson.core.JacksonException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/**
 * Converte o JSON recebido pelo WebSocket (`hello`, `spawn`, `impulse`, `remove`; `docs/04` §7.2) numa
 * [ClientMessage].
 *
 * Só confere o formato (campos presentes e com o tipo certo); os limites ficam com o `CommandValidator`.
 */
internal class ClientMessageParser(
    private val json: JsonMapper,
) {
    /**
     * Converte o texto recebido numa mensagem do navegador.
     *
     * @throws InvalidClientMessageException se o JSON for malformado, de tipo desconhecido ou faltar campo.
     */
    fun parse(text: String): ClientMessage {
        val node =
            try {
                json.readTree(text)
            } catch (e: JacksonException) {
                throw InvalidClientMessageException("JSON malformado", e)
            }
        if (node == null || !node.isObject) throw InvalidClientMessageException("era esperado um objeto JSON")
        return when (val type = node.text("type")) {
            "hello" -> ClientMessage.Hello(node.text("nickname"))
            "spawn" ->
                ClientCommand.Spawn(
                    node.text("kind"),
                    node.number("mass"),
                    node.number("x"),
                    node.number("y"),
                    node.number("vx"),
                    node.number("vy"),
                )
            "impulse" -> ClientCommand.Impulse(node.text("bodyId"), node.number("dvx"), node.number("dvy"))
            "remove" -> ClientCommand.Remove(node.text("bodyId"))
            else -> throw InvalidClientMessageException("tipo desconhecido: ${type.take(MAX_ECHOED_TYPE_LENGTH)}")
        }
    }

    private fun JsonNode.text(field: String): String {
        val value = get(field)
        if (value == null || !value.isString) throw InvalidClientMessageException("o campo $field deve ser um texto")
        return value.stringValue()
    }

    private fun JsonNode.number(field: String): Double {
        val value = get(field)
        if (value == null || !value.isNumber) throw InvalidClientMessageException("o campo $field deve ser um número")
        return value.doubleValue()
    }

    private companion object {
        const val MAX_ECHOED_TYPE_LENGTH = 32
    }
}

/** Mensagem do navegador fora do formato do contrato; [message] diz o motivo, em português. */
internal class InvalidClientMessageException(
    override val message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
