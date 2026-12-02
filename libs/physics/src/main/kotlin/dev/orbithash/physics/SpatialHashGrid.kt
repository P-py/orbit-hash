package dev.orbithash.physics

import kotlin.math.floor
import kotlin.math.max

/**
 * Grade uniforme de hash espacial, usada para achar pares de corpos que podem estar se tocando
 * sem comparar todos os pares.
 *
 * O plano é dividido em células quadradas de lado [cellSize]. Cada corpo entra na célula
 * `(⌊x / cellSize⌋, ⌊y / cellSize⌋)`, identificada por uma chave `Long` ([cellKey]). Os candidatos
 * a colisão de um corpo são apenas os corpos da própria célula e das 8 vizinhas.
 *
 * Com `cellSize = 2 × maior raio` ([cellSizeFor]), dois corpos em contato estão a menos de
 * `cellSize` um do outro em cada eixo, logo em células iguais ou vizinhas: nenhum contato é
 * perdido. O chamador ainda confirma a colisão com a distância real (`dist² < (rᵢ + rⱼ)²`).
 *
 * **Complexidade**: [build] é O(n); [candidatePairs] é O(n + k), com k pares candidatos. Com os
 * corpos espalhados, k é proporcional a n, contra os n·(n−1)/2 pares da força bruta.
 *
 * A instância é imutável: para um novo quadro, construa outra com [build].
 */
class SpatialHashGrid private constructor(
    val cellSize: Double,
    private val cellXs: IntArray,
    private val cellYs: IntArray,
    private val cells: Map<Long, IntArray>,
) {
    val size: Int get() = cellXs.size

    /**
     * Lista os pares de corpos que estão na mesma célula ou em células vizinhas.
     *
     * Cada par aparece uma única vez, como [IndexPair] com o menor índice primeiro.
     *
     * @return pares candidatos, em ordem crescente do primeiro índice.
     */
    fun candidatePairs(): List<IndexPair> {
        val pairs = ArrayList<IndexPair>()
        for (i in 0 until size) {
            for (dx in NEIGHBOR_OFFSETS) {
                for (dy in NEIGHBOR_OFFSETS) {
                    val bucket = cells[cellKey(cellXs[i] + dx, cellYs[i] + dy)] ?: continue
                    for (j in bucket) {
                        if (j > i) pairs += IndexPair(i, j)
                    }
                }
            }
        }
        return pairs
    }

    companion object {
        /** Deslocamentos que cobrem a própria célula e as 8 vizinhas. */
        private val NEIGHBOR_OFFSETS = -1..1

        private const val MIN_CELL_SIZE = 1e-6

        private const val DIAMETER_FACTOR = 2.0

        private const val HIGH_BITS_SHIFT = 32

        private const val LOW_32_BITS_MASK = 0xFFFF_FFFFL

        /**
         * Chave única da célula `(cx, cy)`: `cx` nos 32 bits altos e `cy` nos 32 bits baixos.
         *
         * A máscara em `cy` impede que o sinal de um `cy` negativo invada os bits de `cx`.
         */
        fun cellKey(
            cx: Int,
            cy: Int,
        ): Long = (cx.toLong() shl HIGH_BITS_SHIFT) or (cy.toLong() and LOW_32_BITS_MASK)

        /** Lado de célula recomendado: 2 × maior raio, com mínimo de `1e-6`. */
        fun cellSizeFor(radii: DoubleArray): Double = max(DIAMETER_FACTOR * (radii.maxOrNull() ?: 0.0), MIN_CELL_SIZE)

        /**
         * Indexa os corpos nas células da grade.
         *
         * @param cellSize lado das células; positivo e finito (veja [cellSizeFor]).
         * @throws IllegalArgumentException se [cellSize] for inválido ou os arrays tiverem tamanhos diferentes.
         */
        fun build(
            xs: DoubleArray,
            ys: DoubleArray,
            cellSize: Double,
        ): SpatialHashGrid {
            require(cellSize > 0.0 && cellSize.isFinite()) { "O lado da célula deve ser positivo e finito: $cellSize" }
            require(xs.size == ys.size) { "Os arrays de posição devem ter o mesmo tamanho: ${xs.size} e ${ys.size}" }
            val cellXs = IntArray(xs.size) { floor(xs[it] / cellSize).toInt() }
            val cellYs = IntArray(ys.size) { floor(ys[it] / cellSize).toInt() }
            val buckets = HashMap<Long, MutableList<Int>>()
            for (i in xs.indices) {
                buckets.getOrPut(cellKey(cellXs[i], cellYs[i])) { mutableListOf() }.add(i)
            }
            return SpatialHashGrid(cellSize, cellXs, cellYs, buckets.mapValues { it.value.toIntArray() })
        }
    }
}
