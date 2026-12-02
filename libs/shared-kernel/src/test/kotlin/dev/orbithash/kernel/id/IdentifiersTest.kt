package dev.orbithash.kernel.id

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class IdentifiersTest {
    @ParameterizedTest(name = "{0}")
    @MethodSource("construtores")
    fun `deve rejeitar o identificador quando o texto está em branco`(
        tipo: String,
        criar: (String) -> Any,
    ) {
        listOf("", "   ", "\t").forEach { texto ->
            assertFailsWith<IllegalArgumentException>("$tipo aceitou \"$texto\"") { criar(texto) }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("construtores")
    fun `deve exibir apenas o valor quando convertido em texto`(
        tipo: String,
        criar: (String) -> Any,
    ) {
        val id = criar("worker-a1")

        val texto = id.toString()

        assertEquals("worker-a1", texto, tipo)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("construtores")
    fun `deve comparar pelo valor quando dois identificadores são criados separadamente`(
        tipo: String,
        criar: (String) -> Any,
    ) {
        val a = criar("sun")
        val b = criar("sun")
        val c = criar("earth")

        assertEquals(a, b, tipo)
        assertEquals(a.hashCode(), b.hashCode(), tipo)
        assertNotEquals(a, c, tipo)
    }

    companion object {
        @JvmStatic
        fun construtores(): List<Arguments> =
            listOf(
                Arguments.of("BodyId", { v: String -> BodyId(v) }),
                Arguments.of("WorkerId", { v: String -> WorkerId(v) }),
                Arguments.of("UniverseId", { v: String -> UniverseId(v) }),
                Arguments.of("ScenarioId", { v: String -> ScenarioId(v) }),
            )
    }
}
