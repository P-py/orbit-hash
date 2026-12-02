package dev.orbithash.physics

import kotlin.math.sqrt

/**
 * Grandezas de diagnóstico do universo: energias, momento linear e centro de massa.
 *
 * Servem para verificar a qualidade da integração (energia e momento devem se conservar) e para
 * os detectores de eventos (escape é medido em relação ao centro de massa). A energia potencial
 * usa o mesmo amortecimento ε do [GravityKernel], senão a energia total não se conservaria.
 */
object Diagnostics {
    /** Fator ½ da energia cinética. */
    private const val HALF = 0.5

    /**
     * Energia cinética total: `Σ ½ · mᵢ · |vᵢ|²`. Complexidade O(n).
     *
     * @param bodies massas dos corpos (as posições não são usadas).
     * @param velocities velocidades, na mesma ordem dos corpos.
     * @throws IllegalArgumentException se os tamanhos forem diferentes.
     */
    fun kineticEnergy(
        bodies: BodyArrays,
        velocities: VectorArrays,
    ): Double {
        requireSameSize(bodies, velocities)
        var energy = 0.0
        for (i in 0 until bodies.size) {
            val vx = velocities.xs[i]
            val vy = velocities.ys[i]
            energy += HALF * bodies.masses[i] * (vx * vx + vy * vy)
        }
        return energy
    }

    /**
     * Energia potencial gravitacional com amortecimento: `−Σ_{i<j} G · mᵢ · mⱼ / √(rᵢⱼ² + ε²)`.
     * Complexidade O(n²).
     *
     * @param bodies posições e massas.
     * @param params constante gravitacional e amortecimento ε.
     */
    fun potentialEnergy(
        bodies: BodyArrays,
        params: PhysicsParams,
    ): Double {
        val softeningSquared = params.softening * params.softening
        var sum = 0.0
        for (i in 0 until bodies.size) {
            for (j in i + 1 until bodies.size) {
                val dx = bodies.xs[j] - bodies.xs[i]
                val dy = bodies.ys[j] - bodies.ys[i]
                sum += bodies.masses[i] * bodies.masses[j] / sqrt(dx * dx + dy * dy + softeningSquared)
            }
        }
        return -params.g * sum
    }

    /**
     * Momento linear total: `Σ mᵢ · vᵢ`. Complexidade O(n).
     *
     * @param bodies massas dos corpos.
     * @param velocities velocidades, na mesma ordem dos corpos.
     * @throws IllegalArgumentException se os tamanhos forem diferentes.
     */
    fun totalMomentum(
        bodies: BodyArrays,
        velocities: VectorArrays,
    ): Vector2 {
        requireSameSize(bodies, velocities)
        var px = 0.0
        var py = 0.0
        for (i in 0 until bodies.size) {
            px += bodies.masses[i] * velocities.xs[i]
            py += bodies.masses[i] * velocities.ys[i]
        }
        return Vector2(px, py)
    }

    /**
     * Centro de massa: `Σ mᵢ · rᵢ / Σ mᵢ`. Complexidade O(n).
     *
     * @param bodies posições e massas.
     * @throws IllegalArgumentException se não houver corpos.
     */
    fun centerOfMass(bodies: BodyArrays): Vector2 {
        require(bodies.size > 0) { "O centro de massa de um universo vazio não existe" }
        var totalMass = 0.0
        var mx = 0.0
        var my = 0.0
        for (i in 0 until bodies.size) {
            totalMass += bodies.masses[i]
            mx += bodies.masses[i] * bodies.xs[i]
            my += bodies.masses[i] * bodies.ys[i]
        }
        return Vector2(mx / totalMass, my / totalMass)
    }

    private fun requireSameSize(
        bodies: BodyArrays,
        velocities: VectorArrays,
    ) {
        require(bodies.size == velocities.size) {
            "Corpos (${bodies.size}) e velocidades (${velocities.size}) devem ter o mesmo tamanho"
        }
    }
}
