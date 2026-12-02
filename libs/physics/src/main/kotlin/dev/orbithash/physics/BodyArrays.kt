package dev.orbithash.physics

/**
 * Visão "estrutura de arrays" (SoA) das posições e massas dos corpos, usada no cálculo de forças.
 *
 * O índice `i` corresponde ao `i`-ésimo corpo do universo nos três arrays. Arrays primitivos evitam
 * alocar um objeto por corpo e deixam o laço quente do [GravityKernel] rápido e previsível.
 *
 * Os arrays são mutáveis de propósito: o [LeapfrogIntegrator] atualiza as posições no próprio lugar.
 * Quem os compartilha entre threads deve garantir que só um escreve por vez.
 *
 * @property xs posições x.
 * @property ys posições y.
 * @property masses massas.
 * @throws IllegalArgumentException se os três arrays não tiverem o mesmo tamanho.
 */
class BodyArrays(
    val xs: DoubleArray,
    val ys: DoubleArray,
    val masses: DoubleArray,
) {
    init {
        require(ys.size == xs.size && masses.size == xs.size) {
            "Os arrays de corpos devem ter o mesmo tamanho: xs=${xs.size}, ys=${ys.size}, masses=${masses.size}"
        }
    }

    /** Quantidade de corpos. */
    val size: Int get() = xs.size

    /** Fábricas de [BodyArrays]. */
    companion object {
        /**
         * Extrai posições e massas de uma lista de corpos, mantendo a ordem.
         *
         * @param bodies corpos do universo.
         * @return arrays novos, independentes da lista.
         */
        fun of(bodies: List<Body>): BodyArrays =
            BodyArrays(
                xs = DoubleArray(bodies.size) { bodies[it].position.x },
                ys = DoubleArray(bodies.size) { bodies[it].position.y },
                masses = DoubleArray(bodies.size) { bodies[it].mass },
            )
    }
}
