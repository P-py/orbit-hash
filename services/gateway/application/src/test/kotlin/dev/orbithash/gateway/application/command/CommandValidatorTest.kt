package dev.orbithash.gateway.application.command

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CommandValidatorTest {
    @ParameterizedTest(name = "{0}")
    @MethodSource("comandosValidos")
    fun `deve aceitar o comando quando todos os campos estão dentro dos limites`(comando: ClientCommand) {
        assertNull(CommandValidator.validate(comando))
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("comandosInvalidos")
    fun `deve recusar o comando com o motivo quando algum campo está fora dos limites`(
        comando: ClientCommand,
        motivo: String,
    ) {
        assertEquals(motivo, CommandValidator.validate(comando))
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = ["Ana", "a", "Zé_da-Silva 2", "李", "abcdefghijklmnopqrstuvwx"])
    fun `deve aceitar o apelido quando tem de 1 a 24 letras, números, espaços, _ ou -`(apelido: String) {
        assertNull(CommandValidator.validateNickname(apelido))
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = ["", "   ", "abcdefghijklmnopqrstuvwxy", "<script>", "Ana!", "a\nb"])
    fun `deve recusar o apelido quando está vazio, é longo demais ou tem símbolos`(apelido: String) {
        assertNotNull(CommandValidator.validateNickname(apelido))
    }

    companion object {
        @JvmStatic
        fun comandosValidos() =
            listOf(
                ClientCommand.Spawn("PLANET", 0.001, 3.2, -1.0, 0.0, 0.55),
                ClientCommand.Spawn("BLACK_HOLE", 1e6, 0.0, 0.0, 0.0, 0.0),
                ClientCommand.Spawn("STAR", 1.0, -1e9, 1e9, -10.0, 10.0),
                ClientCommand.Impulse("ast-0042", 0.3, -0.1),
                ClientCommand.Impulse("ast-0042", 30.0, 40.0),
                ClientCommand.Remove("u-17"),
            )

        @JvmStatic
        fun comandosInvalidos() =
            listOf(
                Arguments.of(
                    ClientCommand.Spawn("COMET", 1.0, 0.0, 0.0, 0.0, 0.0),
                    "tipo de corpo desconhecido: COMET",
                ),
                Arguments.of(ClientCommand.Spawn("", 1.0, 0.0, 0.0, 0.0, 0.0), "tipo de corpo desconhecido: "),
                Arguments.of(ClientCommand.Spawn("PLANET", 0.0, 0.0, 0.0, 0.0, 0.0), "massa fora do intervalo"),
                Arguments.of(ClientCommand.Spawn("PLANET", -1.0, 0.0, 0.0, 0.0, 0.0), "massa fora do intervalo"),
                Arguments.of(ClientCommand.Spawn("PLANET", 1.000001e6, 0.0, 0.0, 0.0, 0.0), "massa fora do intervalo"),
                Arguments.of(ClientCommand.Spawn("PLANET", Double.NaN, 0.0, 0.0, 0.0, 0.0), "massa fora do intervalo"),
                Arguments.of(ClientCommand.Spawn("PLANET", 1.0, Double.NaN, 0.0, 0.0, 0.0), "posição inválida"),
                Arguments.of(
                    ClientCommand.Spawn("PLANET", 1.0, 0.0, Double.POSITIVE_INFINITY, 0.0, 0.0),
                    "posição inválida",
                ),
                Arguments.of(ClientCommand.Spawn("PLANET", 1.0, 0.0, 0.0, 0.0, Double.NaN), "velocidade inválida"),
                Arguments.of(ClientCommand.Impulse("", 0.1, 0.1), "corpo-alvo vazio"),
                Arguments.of(ClientCommand.Impulse("  ", 0.1, 0.1), "corpo-alvo vazio"),
                Arguments.of(ClientCommand.Impulse("ast-1", Double.NaN, 0.1), "impulso inválido"),
                Arguments.of(ClientCommand.Impulse("ast-1", 30.0, 40.1), "impulso acima do limite de 50"),
                Arguments.of(ClientCommand.Remove(""), "corpo-alvo vazio"),
                Arguments.of(ClientCommand.Remove("x".repeat(65)), "identificador de corpo longo demais"),
            )
    }
}
