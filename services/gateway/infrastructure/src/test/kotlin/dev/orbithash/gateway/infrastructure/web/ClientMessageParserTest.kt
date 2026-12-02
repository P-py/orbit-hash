package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.gateway.application.command.ClientCommand
import dev.orbithash.gateway.application.command.ClientMessage
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import tools.jackson.databind.json.JsonMapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ClientMessageParserTest {
    private val parser = ClientMessageParser(JsonMapper())

    @Test
    fun `deve converter as quatro mensagens do contrato quando o JSON está no formato esperado`() {
        val mensagens =
            listOf(
                """{"type":"hello","nickname":"Ana"}""",
                """{"type":"spawn","kind":"PLANET","mass":0.001,"x":3.2,"y":-1.0,"vx":0,"vy":0.55}""",
                """{"type":"impulse","bodyId":"ast-0042","dvx":0.3,"dvy":-0.1}""",
                """{"type":"remove","bodyId":"u-17"}""",
            ).map(parser::parse)

        assertEquals(
            listOf(
                ClientMessage.Hello("Ana"),
                ClientCommand.Spawn("PLANET", 0.001, 3.2, -1.0, 0.0, 0.55),
                ClientCommand.Impulse("ast-0042", 0.3, -0.1),
                ClientCommand.Remove("u-17"),
            ),
            mensagens,
        )
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("mensagensInvalidas")
    fun `deve recusar com o motivo quando a mensagem foge do contrato`(
        json: String,
        motivo: String,
    ) {
        val erro = assertFailsWith<InvalidClientMessageException> { parser.parse(json) }

        assertEquals(motivo, erro.message)
    }

    companion object {
        @JvmStatic
        fun mensagensInvalidas() =
            listOf(
                Arguments.of("{\"type\":", "JSON malformado"),
                Arguments.of("[1, 2]", "era esperado um objeto JSON"),
                Arguments.of("{}", "o campo type deve ser um texto"),
                Arguments.of("""{"type":"teleport"}""", "tipo desconhecido: teleport"),
                Arguments.of("""{"type":"hello","nickname":7}""", "o campo nickname deve ser um texto"),
                Arguments.of(
                    """{"type":"spawn","kind":"PLANET","mass":"muita","x":0,"y":0,"vx":0,"vy":0}""",
                    "o campo mass deve ser um número",
                ),
                Arguments.of("""{"type":"impulse","bodyId":"a","dvx":1}""", "o campo dvy deve ser um número"),
                Arguments.of("""{"type":"remove"}""", "o campo bodyId deve ser um texto"),
            )
    }
}
