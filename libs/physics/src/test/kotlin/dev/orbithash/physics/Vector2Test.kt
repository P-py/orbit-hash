package dev.orbithash.physics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Vector2Test {
    private val a = Vector2(3.0, 4.0)
    private val b = Vector2(1.0, -2.0)

    @Test
    fun `deve somar e subtrair componente a componente quando operados com outro vetor`() {
        val soma = a + b
        val diferenca = a - b

        assertEquals(Vector2(4.0, 2.0), soma)
        assertEquals(Vector2(2.0, 6.0), diferenca)
    }

    @Test
    fun `deve escalar as componentes quando multiplicado ou dividido por um número`() {
        val dobro = a * 2.0
        val metade = a / 2.0
        val oposto = -a

        assertEquals(Vector2(6.0, 8.0), dobro)
        assertEquals(Vector2(1.5, 2.0), metade)
        assertEquals(Vector2(-3.0, -4.0), oposto)
    }

    @Test
    fun `deve calcular comprimento e produto escalar exatos quando os valores são inteiros`() {
        val comprimento = a.length()
        val quadrado = a.lengthSquared()
        val escalar = a.dot(b)

        assertEquals(5.0, comprimento)
        assertEquals(25.0, quadrado)
        assertEquals(-5.0, escalar)
    }

    @Test
    fun `deve devolver vetor unitário de mesma direção quando normalizado`() {
        val unitario = a.normalized()

        assertEquals(Vector2(0.6, 0.8), unitario)
    }

    @Test
    fun `deve lançar exceção quando o vetor nulo é normalizado`() {
        val erro = assertFailsWith<IllegalArgumentException> { Vector2.ZERO.normalized() }

        assertEquals("O vetor nulo não pode ser normalizado", erro.message)
    }

    @Test
    fun `deve indicar se é finito quando alguma componente é NaN ou infinita`() {
        val finito = a.isFinite()
        val comNaN = Vector2(Double.NaN, 0.0).isFinite()
        val comInfinito = Vector2(0.0, Double.NEGATIVE_INFINITY).isFinite()

        assertTrue(finito)
        assertFalse(comNaN)
        assertFalse(comInfinito)
    }
}
