package dev.orbithash.physics

/**
 * Par de índices de corpos, sempre com o menor primeiro, para que cada par apareça uma única vez.
 *
 * @property first índice do primeiro corpo; zero ou positivo.
 * @property second índice do segundo corpo; maior que [first].
 * @throws IllegalArgumentException se `first < 0` ou `first >= second`.
 */
data class IndexPair(
    val first: Int,
    val second: Int,
) {
    init {
        require(first in 0 until second) { "Par inválido: ($first, $second); exige 0 <= first < second" }
    }
}
