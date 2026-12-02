package dev.orbithash.physics

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.fixtures.umCorpo
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BodyTest {
    @Test
    fun `deve guardar os atributos quando todos são válidos`() {
        val corpo = umCorpo(id = "earth", mass = 3e-6, position = Vector2(1.0, 0.0), velocity = Vector2(0.0, 6.28))

        assertEquals(BodyId("earth"), corpo.id)
        assertEquals(3e-6, corpo.mass)
        assertEquals(Vector2(1.0, 0.0), corpo.position)
    }

    @ParameterizedTest(name = "massa = {0}")
    @ValueSource(doubles = [0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY])
    fun `deve rejeitar o corpo quando a massa não é positiva e finita`(massa: Double) {
        assertFailsWith<IllegalArgumentException> { umCorpo(mass = massa) }
    }

    @ParameterizedTest(name = "raio = {0}")
    @ValueSource(doubles = [0.0, -0.5, Double.NaN, Double.POSITIVE_INFINITY])
    fun `deve rejeitar o corpo quando o raio não é positivo e finito`(raio: Double) {
        assertFailsWith<IllegalArgumentException> { umCorpo().copy(radius = raio) }
    }

    @ParameterizedTest(name = "componente = {0}")
    @ValueSource(doubles = [Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY])
    fun `deve rejeitar o corpo quando posição ou velocidade não são finitas`(componente: Double) {
        assertFailsWith<IllegalArgumentException> { umCorpo(position = Vector2(componente, 0.0)) }
        assertFailsWith<IllegalArgumentException> { umCorpo(velocity = Vector2(0.0, componente)) }
    }
}
