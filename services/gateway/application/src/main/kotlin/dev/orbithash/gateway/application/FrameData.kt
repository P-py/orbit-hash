package dev.orbithash.gateway.application

/**
 * Quadro de estado recebido do coordenador, em formato "estrutura de arrays", já fora do protobuf.
 *
 * O índice `i` corresponde ao mesmo corpo em todos os arrays.
 *
 * @property g constante gravitacional do cenário; a interface usa para estimar a velocidade circular.
 * @property kinds número do tipo de corpo no contrato (1 = estrela, 2 = planeta, 3 = lua, 4 = asteroide,
 *   5 = buraco negro).
 * @property owners cor do worker dono de cada corpo; `-1` quando não há worker.
 */
class FrameData(
    val tick: Long,
    val simTime: Double,
    val state: String,
    val g: Double,
    val ids: List<String>,
    val kinds: IntArray,
    val xs: DoubleArray,
    val ys: DoubleArray,
    val vxs: DoubleArray,
    val vys: DoubleArray,
    val radii: DoubleArray,
    val masses: DoubleArray,
    val owners: IntArray,
) {
    init {
        val size = ids.size
        require(
            listOf(kinds.size, xs.size, ys.size, vxs.size, vys.size, radii.size, masses.size, owners.size).all {
                it ==
                    size
            },
        ) {
            "Todos os arrays do quadro devem ter $size elementos"
        }
    }
}
