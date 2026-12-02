package dev.orbithash.physics

/**
 * Lista de vetores 2D em formato "estrutura de arrays", usada para velocidades e acelerações.
 *
 * Agrupa os dois componentes num só parâmetro (as regras do projeto limitam funções a 4
 * parâmetros) sem perder o desempenho de arrays primitivos. O índice `i` representa o mesmo
 * vetor em [xs] e [ys]. Os arrays são mutáveis: o [GravityKernel] escreve as acelerações e o
 * [LeapfrogIntegrator] atualiza as velocidades no próprio lugar.
 *
 * @property xs componentes x.
 * @property ys componentes y.
 * @throws IllegalArgumentException se os dois arrays não tiverem o mesmo tamanho.
 */
class VectorArrays(
    val xs: DoubleArray,
    val ys: DoubleArray,
) {
    init {
        require(ys.size == xs.size) { "Os arrays de vetores devem ter o mesmo tamanho: xs=${xs.size}, ys=${ys.size}" }
    }

    /** Quantidade de vetores. */
    val size: Int get() = xs.size

    /** Fábricas de [VectorArrays]. */
    companion object {
        /**
         * Cria [size] vetores nulos.
         *
         * @param size quantidade de vetores; zero ou positiva.
         */
        fun zeros(size: Int): VectorArrays = VectorArrays(DoubleArray(size), DoubleArray(size))
    }
}
