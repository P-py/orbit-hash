package dev.orbithash.gateway.application

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FrameEncoderTest {
    @Test
    fun `deve gerar exatamente os campos e a ordem do contrato quando codifica um quadro pequeno`() {
        val quadro =
            FrameData(
                tick = 1234,
                simTime = 2.468,
                state = "RUNNING",
                g = 39.47841760435743,
                ids = listOf("sun", "earth"),
                kinds = intArrayOf(1, 2),
                xs = doubleArrayOf(0.0, 0.98765432),
                ys = doubleArrayOf(-1.0e-7, 12345.678),
                vxs = doubleArrayOf(0.0, -1.2345678),
                vys = doubleArrayOf(0.0, 6.2831853),
                radii = doubleArrayOf(0.08, 0.03),
                masses = doubleArrayOf(1.0, 3.0e-6),
                owners = intArrayOf(0, 1),
            )

        val json = FrameEncoder.encode(quadro)

        assertEquals(
            "{\"type\":\"state\",\"tick\":1234,\"simTime\":2.468,\"state\":\"RUNNING\",\"g\":39.47841760435743," +
                "\"ids\":[\"sun\",\"earth\"]," +
                "\"kinds\":[1,2],\"x\":[0,0.98765],\"y\":[-1E-7,12346],\"vx\":[0,-1.2346],\"vy\":[0,6.2832]," +
                "\"r\":[0.08,0.03],\"m\":[1.0,3.0E-6],\"owner\":[0,1]}",
            json,
        )
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "3.14159265, 3.1416",
        "-0.0001234567, -0.00012346",
        "1.66E-7, 1.66E-7",
        "30.07, 30.07",
        "0.0, 0",
        "123456789.0, 1.2346E+8",
    )
    fun `deve manter 5 dígitos significativos sem zeros à direita quando arredonda`(
        valor: Double,
        esperado: String,
    ) {
        assertEquals(esperado, FrameEncoder.significant(valor))
    }

    @Test
    fun `deve escapar aspas, barras e caracteres de controle quando um id os contém`() {
        val quadro =
            FrameData(
                1,
                0.0,
                "PAUSED",
                1.0,
                listOf("a\"b\\c\n"),
                intArrayOf(4),
                DoubleArray(1),
                DoubleArray(1),
                DoubleArray(1),
                DoubleArray(1),
                DoubleArray(1),
                DoubleArray(1),
                IntArray(1),
            )

        val json = FrameEncoder.encode(quadro)

        assertEquals(true, json.contains("\"ids\":[\"a\\\"b\\\\c\\u000a\"]"), json)
    }

    @Test
    fun `deve rejeitar o quadro quando os arrays têm tamanhos diferentes`() {
        assertFailsWith<IllegalArgumentException> {
            FrameData(
                1,
                0.0,
                "RUNNING",
                1.0,
                listOf("a", "b"),
                IntArray(2),
                DoubleArray(2),
                DoubleArray(2),
                DoubleArray(2),
                DoubleArray(2),
                DoubleArray(1),
                DoubleArray(2),
                IntArray(2),
            )
        }
    }
}
