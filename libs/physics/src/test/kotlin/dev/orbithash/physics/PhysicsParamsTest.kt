package dev.orbithash.physics

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PhysicsParamsTest {
    @Test
    fun `deve aceitar amortecimento zero quando os demais parâmetros são válidos`() {
        val params = PhysicsParams(g = 1.0, dt = 0.001, softening = 0.0)

        assertEquals(0.0, params.softening)
    }

    @ParameterizedTest(name = "g = {0}")
    @ValueSource(doubles = [0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY])
    fun `deve rejeitar os parâmetros quando G não é positivo e finito`(g: Double) {
        assertFailsWith<IllegalArgumentException> { PhysicsParams(g = g, dt = 0.01, softening = 0.1) }
    }

    @ParameterizedTest(name = "dt = {0}")
    @ValueSource(doubles = [0.0, -0.01, Double.NaN, Double.POSITIVE_INFINITY])
    fun `deve rejeitar os parâmetros quando o passo de tempo não é positivo e finito`(dt: Double) {
        assertFailsWith<IllegalArgumentException> { PhysicsParams(g = 1.0, dt = dt, softening = 0.1) }
    }

    @ParameterizedTest(name = "softening = {0}")
    @ValueSource(doubles = [-0.1, Double.NaN, Double.POSITIVE_INFINITY])
    fun `deve rejeitar os parâmetros quando o amortecimento é negativo ou não finito`(softening: Double) {
        assertFailsWith<IllegalArgumentException> { PhysicsParams(g = 1.0, dt = 0.01, softening = softening) }
    }
}
