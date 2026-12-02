package dev.orbithash.physics

import dev.orbithash.physics.fixtures.umCorpo
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ArraysTest {
    @Test
    fun `deve extrair posições e massas na ordem quando criado a partir de corpos`() {
        val corpos =
            listOf(
                umCorpo(id = "a", mass = 2.0, position = Vector2(1.0, 2.0)),
                umCorpo(id = "b", mass = 3.0, position = Vector2(-4.0, 5.0)),
            )

        val arrays = BodyArrays.of(corpos)

        assertEquals(2, arrays.size)
        assertContentEquals(doubleArrayOf(1.0, -4.0), arrays.xs)
        assertContentEquals(doubleArrayOf(2.0, 5.0), arrays.ys)
        assertContentEquals(doubleArrayOf(2.0, 3.0), arrays.masses)
    }

    @Test
    fun `deve rejeitar arrays de corpos quando os tamanhos diferem`() {
        assertFailsWith<IllegalArgumentException> {
            BodyArrays(DoubleArray(3), DoubleArray(3), DoubleArray(2))
        }
    }

    @Test
    fun `deve criar vetores nulos quando pedidos por quantidade`() {
        val vetores = VectorArrays.zeros(4)

        assertEquals(4, vetores.size)
        assertContentEquals(DoubleArray(4), vetores.xs)
        assertContentEquals(DoubleArray(4), vetores.ys)
    }

    @Test
    fun `deve rejeitar arrays de vetores quando os tamanhos diferem`() {
        assertFailsWith<IllegalArgumentException> { VectorArrays(DoubleArray(1), DoubleArray(2)) }
    }
}
