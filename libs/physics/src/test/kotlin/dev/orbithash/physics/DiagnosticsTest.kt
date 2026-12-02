package dev.orbithash.physics

import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DiagnosticsTest {
    private val corpos = BodyArrays(doubleArrayOf(0.0, 3.0), doubleArrayOf(0.0, 4.0), doubleArrayOf(2.0, 1.0))
    private val velocidades = VectorArrays(doubleArrayOf(1.0, 0.0), doubleArrayOf(0.0, 3.0))

    @Test
    fun `deve somar meio de massa vezes velocidade ao quadrado quando calcula a energia cinética`() {
        val energia = Diagnostics.kineticEnergy(corpos, velocidades)

        assertEquals(0.5 * 2.0 * 1.0 + 0.5 * 1.0 * 9.0, energia, TOLERANCIA)
    }

    @Test
    fun `deve coincidir com a fórmula do par quando calcula a energia potencial sem amortecimento`() {
        val energia = Diagnostics.potentialEnergy(corpos, PhysicsParams(g = 1.5, dt = 0.01, softening = 0.0))

        assertEquals(-1.5 * 2.0 * 1.0 / 5.0, energia, TOLERANCIA)
    }

    @Test
    fun `deve somar todos os pares uma única vez quando há amortecimento`() {
        val tres = BodyArrays(doubleArrayOf(0.0, 3.0, 0.0), doubleArrayOf(0.0, 0.0, 4.0), doubleArrayOf(1.0, 2.0, 3.0))
        val epsilonQuadrado = 0.25

        val energia = Diagnostics.potentialEnergy(tres, PhysicsParams(g = 1.0, dt = 0.01, softening = 0.5))

        val esperado =
            -(
                1.0 * 2.0 / sqrt(9.0 + epsilonQuadrado) + 1.0 * 3.0 / sqrt(16.0 + epsilonQuadrado) +
                    2.0 * 3.0 / sqrt(25.0 + epsilonQuadrado)
            )
        assertEquals(esperado, energia, TOLERANCIA)
    }

    @Test
    fun `deve somar massa vezes velocidade quando calcula o momento total`() {
        val momento = Diagnostics.totalMomentum(corpos, velocidades)

        assertEquals(Vector2(2.0, 3.0), momento)
    }

    @Test
    fun `deve ponderar as posições pelas massas quando calcula o centro de massa`() {
        val centro =
            Diagnostics.centerOfMass(
                BodyArrays(doubleArrayOf(0.0, 4.0), doubleArrayOf(2.0, 2.0), doubleArrayOf(1.0, 3.0)),
            )

        assertEquals(Vector2(3.0, 2.0), centro)
    }

    @Test
    fun `deve rejeitar o cálculo quando não há corpos ou os tamanhos diferem`() {
        assertFailsWith<IllegalArgumentException> {
            Diagnostics.centerOfMass(BodyArrays(DoubleArray(0), DoubleArray(0), DoubleArray(0)))
        }
        assertFailsWith<IllegalArgumentException> { Diagnostics.kineticEnergy(corpos, VectorArrays.zeros(1)) }
        assertFailsWith<IllegalArgumentException> { Diagnostics.totalMomentum(corpos, VectorArrays.zeros(3)) }
    }

    private companion object {
        const val TOLERANCIA = 1e-12
    }
}
