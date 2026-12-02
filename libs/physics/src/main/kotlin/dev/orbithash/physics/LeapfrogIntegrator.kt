package dev.orbithash.physics

/**
 * Integrador leapfrog no esquema KDK (*kick-drift-kick*), que avança o universo no tempo.
 *
 * Um tick completo, com a aceleração `a(t)` conhecida do tick anterior, é:
 *
 * 1. [halfKick]: `v(t + dt/2) = v(t) + a(t) · dt/2`;
 * 2. [drift]: `x(t + dt) = x(t) + v(t + dt/2) · dt`;
 * 3. `a(t + dt)` = [GravityKernel] nas novas posições (a etapa distribuída entre os workers);
 * 4. [halfKick]: `v(t + dt) = v(t + dt/2) + a(t + dt) · dt/2`.
 *
 * O coordenador executa os passos 1, 2 e 4 e distribui o 3; por isso o integrador expõe as
 * operações separadas, e não um "passo completo".
 *
 * O leapfrog é **simplético**: a energia total oscila em torno do valor inicial, mas não deriva,
 * o que mantém órbitas estáveis por muito tempo (um Euler explícito faria os planetas espiralarem
 * para fora). Também é reversível no tempo e conserva o momento linear até o erro de arredondamento.
 *
 * As operações alteram os arrays no próprio lugar, sem alocar. Complexidade O(n) cada.
 */
object LeapfrogIntegrator {
    /** Fração do passo de tempo aplicada em cada meio *kick*. */
    private const val HALF = 0.5

    /**
     * Meio *kick*: soma `a · dt/2` a cada velocidade.
     *
     * @param velocities velocidades, atualizadas no próprio lugar.
     * @param accelerations acelerações, na mesma ordem das velocidades.
     * @param dt passo de tempo completo do tick.
     * @throws IllegalArgumentException se os tamanhos forem diferentes.
     */
    fun halfKick(
        velocities: VectorArrays,
        accelerations: VectorArrays,
        dt: Double,
    ) {
        require(velocities.size == accelerations.size) {
            "Velocidades (${velocities.size}) e acelerações (${accelerations.size}) devem ter o mesmo tamanho"
        }
        val halfDt = dt * HALF
        for (i in 0 until velocities.size) {
            velocities.xs[i] += accelerations.xs[i] * halfDt
            velocities.ys[i] += accelerations.ys[i] * halfDt
        }
    }

    /**
     * *Drift*: move cada corpo com a velocidade de meio passo, `x += v · dt`.
     *
     * @param bodies posições, atualizadas no próprio lugar (as massas não mudam).
     * @param velocities velocidades de meio passo, na mesma ordem dos corpos.
     * @param dt passo de tempo completo do tick.
     * @throws IllegalArgumentException se os tamanhos forem diferentes.
     */
    fun drift(
        bodies: BodyArrays,
        velocities: VectorArrays,
        dt: Double,
    ) {
        require(bodies.size == velocities.size) {
            "Corpos (${bodies.size}) e velocidades (${velocities.size}) devem ter o mesmo tamanho"
        }
        for (i in 0 until bodies.size) {
            bodies.xs[i] += velocities.xs[i] * dt
            bodies.ys[i] += velocities.ys[i] * dt
        }
    }
}
