package dev.orbithash.physics

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SpatialHashGridTest {
    @Test
    fun `deve gerar exatamente um par quando dois corpos se sobrepõem`() {
        val tamanho = SpatialHashGrid.cellSizeFor(doubleArrayOf(1.0, 1.0))
        val grade = SpatialHashGrid.build(doubleArrayOf(0.5, 1.2), doubleArrayOf(0.5, 0.9), tamanho)

        val pares = grade.candidatePairs()

        assertEquals(listOf(IndexPair(0, 1)), pares)
    }

    @ParameterizedTest(name = "({0}, {1}) e ({2}, {3})")
    @CsvSource(
        "-0.1, 0.0, 0.1, 0.0",
        "-0.05, -0.05, 0.05, 0.05",
        "-2.1, -3.9, -1.9, -4.1",
        "3.9, -0.1, 4.1, 0.1",
    )
    fun `deve encontrar o par quando os corpos ficam em células vizinhas`(
        x1: Double,
        y1: Double,
        x2: Double,
        y2: Double,
    ) {
        val grade = SpatialHashGrid.build(doubleArrayOf(x1, x2), doubleArrayOf(y1, y2), cellSize = 2.0)

        val pares = grade.candidatePairs()

        assertEquals(listOf(IndexPair(0, 1)), pares)
    }

    @Test
    fun `deve ignorar os corpos quando estão a duas células ou mais de distância`() {
        val grade =
            SpatialHashGrid.build(
                xs = doubleArrayOf(0.5, 4.5, 0.5, -3.5, 8.5),
                ys = doubleArrayOf(0.5, 0.5, -3.5, 4.5, 8.5),
                cellSize = 2.0,
            )

        val pares = grade.candidatePairs()

        assertTrue(pares.isEmpty(), "pares inesperados: $pares")
    }

    @Test
    fun `deve listar cada par uma única vez quando vários corpos dividem a mesma célula`() {
        val grade =
            SpatialHashGrid.build(
                xs = doubleArrayOf(0.1, 0.2, 0.3, 2.5),
                ys = doubleArrayOf(0.1, 0.2, 0.3, 0.5),
                cellSize = 2.0,
            )

        val pares = grade.candidatePairs()

        val esperados =
            setOf(IndexPair(0, 1), IndexPair(0, 2), IndexPair(0, 3), IndexPair(1, 2), IndexPair(1, 3), IndexPair(2, 3))
        assertEquals(esperados.size, pares.size)
        assertEquals(esperados, pares.toSet())
    }

    @Test
    fun `deve usar o dobro do maior raio com mínimo de um milionésimo quando calcula o lado da célula`() {
        val normal = SpatialHashGrid.cellSizeFor(doubleArrayOf(0.1, 0.3, 0.2))
        val vazio = SpatialHashGrid.cellSizeFor(DoubleArray(0))
        val minusculo = SpatialHashGrid.cellSizeFor(doubleArrayOf(1e-9))

        assertEquals(0.6, normal)
        assertEquals(1e-6, vazio)
        assertEquals(1e-6, minusculo)
    }

    @Test
    fun `deve manter a coluna intacta quando a linha da célula é negativa`() {
        val chave = SpatialHashGrid.cellKey(1, -1)
        val colunaNegativa = SpatialHashGrid.cellKey(-1, 0)

        assertEquals(0x1_FFFF_FFFFL, chave)
        assertEquals(-0x1_0000_0000L, colunaNegativa)
        assertTrue(SpatialHashGrid.cellKey(0, -1) != SpatialHashGrid.cellKey(-1, -1))
    }

    @Test
    fun `deve rejeitar a construção quando o lado da célula ou os arrays são inválidos`() {
        assertFailsWith<IllegalArgumentException> { SpatialHashGrid.build(DoubleArray(1), DoubleArray(1), 0.0) }
        assertFailsWith<IllegalArgumentException> { SpatialHashGrid.build(DoubleArray(1), DoubleArray(1), Double.NaN) }
        assertFailsWith<IllegalArgumentException> { SpatialHashGrid.build(DoubleArray(2), DoubleArray(1), 1.0) }
    }

    @Test
    fun `deve rejeitar o par quando o primeiro índice não é menor que o segundo`() {
        assertFailsWith<IllegalArgumentException> { IndexPair(2, 2) }
        assertFailsWith<IllegalArgumentException> { IndexPair(3, 1) }
        assertFailsWith<IllegalArgumentException> { IndexPair(-1, 1) }
    }
}
