package dev.orbithash.physics

/**
 * Parâmetros físicos de um universo.
 *
 * @property g constante gravitacional, nas unidades do cenário (ex.: `4π²` em UA, anos e massas
 *   solares); positiva e finita.
 * @property dt passo de tempo de um tick; positivo e finito.
 * @property softening amortecimento ε da gravidade (*softening*). Somado ao quadrado da distância,
 *   evita acelerações infinitas quando dois corpos se aproximam demais; zero ou positivo, finito.
 * @throws IllegalArgumentException se alguma invariante for violada.
 */
data class PhysicsParams(
    val g: Double,
    val dt: Double,
    val softening: Double,
) {
    init {
        require(g > 0.0 && g.isFinite()) { "A constante gravitacional deve ser positiva e finita: $g" }
        require(dt > 0.0 && dt.isFinite()) { "O passo de tempo deve ser positivo e finito: $dt" }
        require(softening >= 0.0 && softening.isFinite()) {
            "O amortecimento deve ser zero ou positivo e finito: $softening"
        }
    }
}
