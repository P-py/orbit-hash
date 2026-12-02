package dev.orbithash.physics

import dev.orbithash.physics.fixtures.sistemaAleatorio
import kotlin.math.pow
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GravityKernelTest {
    @Test
    fun `deve produzir acelerações opostas e de mesmo módulo quando as duas massas são iguais`() {
        val bodies = BodyArrays(doubleArrayOf(-1.3, 2.2), doubleArrayOf(0.4, -0.9), doubleArrayOf(1.0, 1.0))
        val out = VectorArrays.zeros(2)

        GravityKernel.accelerations(bodies, intArrayOf(0, 1), PhysicsParams(1.0, 0.01, 0.1), out)

        assertEquals(-out.xs[0], out.xs[1], TOLERANCIA)
        assertEquals(-out.ys[0], out.ys[1], TOLERANCIA)
        assertEquals(Vector2(out.xs[0], out.ys[0]).length(), Vector2(out.xs[1], out.ys[1]).length(), TOLERANCIA)
    }

    @Test
    fun `deve coincidir com a fórmula analítica quando há dois corpos com amortecimento`() {
        val g = 1.5
        val epsilon = 0.5
        val bodies = BodyArrays(doubleArrayOf(0.0, 3.0), doubleArrayOf(0.0, 4.0), doubleArrayOf(2.0, 3.0))
        val out = VectorArrays.zeros(2)
        val denominador = (3.0.pow(2) + 4.0.pow(2) + epsilon.pow(2)).pow(1.5)

        GravityKernel.accelerations(bodies, intArrayOf(0, 1), PhysicsParams(g, 0.01, epsilon), out)

        assertEquals(g * 3.0 * 3.0 / denominador, out.xs[0], TOLERANCIA)
        assertEquals(g * 3.0 * 4.0 / denominador, out.ys[0], TOLERANCIA)
        assertEquals(g * 2.0 * -3.0 / denominador, out.xs[1], TOLERANCIA)
        assertEquals(g * 2.0 * -4.0 / denominador, out.ys[1], TOLERANCIA)
    }

    @Test
    fun `deve produzir resultado idêntico quando o cálculo é dividido em partições disjuntas`() {
        val bodies = sistemaAleatorio(quantidade = 200, semente = 42).bodies
        val params = PhysicsParams(1.0, 0.01, 0.05)
        val completo = VectorArrays.zeros(200)
        GravityKernel.accelerations(bodies, IntArray(200) { it }, params, completo)
        val embaralhados = (0 until 200).shuffled(Random(7))
        val particoes =
            listOf(0 until 13, 13 until 70, 70 until 160, 160 until 200).map { faixa ->
                faixa.map { embaralhados[it] }.toIntArray()
            }

        val combinado = VectorArrays.zeros(200)
        for (alvos in particoes) {
            val parcial = VectorArrays.zeros(alvos.size)
            GravityKernel.accelerations(bodies, alvos, params, parcial)
            alvos.forEachIndexed { k, i ->
                combinado.xs[i] = parcial.xs[k]
                combinado.ys[i] = parcial.ys[k]
            }
        }

        assertContentEquals(completo.xs, combinado.xs)
        assertContentEquals(completo.ys, combinado.ys)
    }

    @Test
    fun `deve devolver aceleração nula quando o corpo está sozinho no universo`() {
        val bodies = BodyArrays(doubleArrayOf(5.0), doubleArrayOf(5.0), doubleArrayOf(10.0))
        val out = VectorArrays(doubleArrayOf(9.0), doubleArrayOf(9.0))

        GravityKernel.accelerations(bodies, intArrayOf(0), PhysicsParams(1.0, 0.01, 0.0), out)

        assertContentEquals(doubleArrayOf(0.0), out.xs)
        assertContentEquals(doubleArrayOf(0.0), out.ys)
    }

    @Test
    fun `deve rejeitar o destino quando ele tem menos posições que os alvos`() {
        val bodies = BodyArrays(doubleArrayOf(0.0, 1.0), doubleArrayOf(0.0, 1.0), doubleArrayOf(1.0, 1.0))

        assertFailsWith<IllegalArgumentException> {
            GravityKernel.accelerations(bodies, intArrayOf(0, 1), PhysicsParams(1.0, 0.01, 0.0), VectorArrays.zeros(1))
        }
    }

    private companion object {
        const val TOLERANCIA = 1e-12
    }
}
