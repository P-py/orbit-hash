package dev.orbithash.physics

import kotlin.math.sqrt

/**
 * Cálculo direto da aceleração gravitacional com amortecimento (*softening*): a etapa distribuída
 * entre os workers em cada tick.
 *
 * Para cada corpo-alvo `i`:
 *
 * ```
 * a_i = G · Σ_{j ≠ i} m_j · (r_j − r_i) / (|r_j − r_i|² + ε²)^(3/2)
 * ```
 *
 * O termo ε evita acelerações infinitas quando dois corpos quase se tocam. Com ε = 0 e dois corpos
 * na mesma posição o resultado é `NaN`; os cenários com ε = 0 (figura-oito) não têm corpos
 * sobrepostos.
 *
 * **Determinismo**: para cada alvo, a soma percorre sempre `j = 0 .. n−1`, pulando `j == i`, e
 * multiplica por `G` só no fim. Como cada alvo é calculado de forma independente, dividir os alvos
 * em partições (um worker por partição) produz um resultado **bit a bit idêntico** ao do cálculo
 * completo, qualquer que seja a divisão.
 *
 * **Complexidade**: O(n · t), com n corpos e t alvos; o universo inteiro custa O(n²). O laço interno
 * não aloca objetos.
 */
object GravityKernel {
    /**
     * Calcula a aceleração dos corpos de índice [targets] considerando todos os corpos de [bodies].
     *
     * @param bodies posições e massas de todos os corpos.
     * @param targets índices (em [bodies]) dos corpos cuja aceleração será calculada.
     * @param params constante gravitacional e amortecimento.
     * @param out destino das acelerações: a posição `k` recebe a aceleração de `targets[k]`.
     * @throws IllegalArgumentException se [out] tiver menos posições que [targets].
     */
    fun accelerations(
        bodies: BodyArrays,
        targets: IntArray,
        params: PhysicsParams,
        out: VectorArrays,
    ) {
        require(out.size >= targets.size) {
            "O destino tem ${out.size} posições, mas há ${targets.size} alvos"
        }
        val xs = bodies.xs
        val ys = bodies.ys
        val masses = bodies.masses
        val n = bodies.size
        val softeningSquared = params.softening * params.softening
        for (k in targets.indices) {
            val i = targets[k]
            val xi = xs[i]
            val yi = ys[i]
            var ax = 0.0
            var ay = 0.0
            for (j in 0 until n) {
                if (j == i) continue
                val dx = xs[j] - xi
                val dy = ys[j] - yi
                val distanceSquared = dx * dx + dy * dy + softeningSquared
                val scale = masses[j] / (distanceSquared * sqrt(distanceSquared))
                ax += scale * dx
                ay += scale * dy
            }
            out.xs[k] = params.g * ax
            out.ys[k] = params.g * ay
        }
    }
}
