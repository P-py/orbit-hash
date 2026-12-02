package dev.orbithash.detector.domain

import dev.orbithash.kernel.id.BodyId

/**
 * Quadro de estado observado pelo detector, em "estrutura de arrays": o índice `i` é o mesmo corpo em
 * todos os arrays.
 *
 * @property escapeRadius distância ao centro de massa além da qual um corpo pode ter escapado; o
 *   [EscapeDetector] usa 50 quando o valor não é positivo.
 */
class FrameData(
    val tick: Long,
    val simTime: Double,
    val g: Double,
    val escapeRadius: Double,
    val ids: List<BodyId>,
    val xs: DoubleArray,
    val ys: DoubleArray,
    val vxs: DoubleArray,
    val vys: DoubleArray,
    val masses: DoubleArray,
    val radii: DoubleArray,
) {
    init {
        val size = ids.size
        require(listOf(xs.size, ys.size, vxs.size, vys.size, masses.size, radii.size).all { it == size }) {
            "Todos os arrays do quadro devem ter $size elementos"
        }
    }

    /** Quantidade de corpos. */
    val size: Int get() = ids.size
}
