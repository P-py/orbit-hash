package dev.orbithash.scenario.domain

import dev.orbithash.physics.Body
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Contas de órbita compartilhadas pelos geradores. */
internal object Orbits {
    /** Ponto a [distance] da origem, no ângulo [angle] (radianos). */
    fun position(
        distance: Double,
        angle: Double,
    ): Vector2 = Vector2(cos(angle), sin(angle)) * distance

    /** Direção unitária do movimento anti-horário de um ponto no ângulo [angle]. */
    fun tangent(angle: Double): Vector2 = Vector2(-sin(angle), cos(angle))

    /**
     * Velocidade de órbita circular anti-horária em torno de uma massa [centralMass] na origem, com a força
     * amortecida da simulação: `v² = G·M·r² / (r² + ε²)^(3/2)`. Sem amortecimento, vale `√(G·M/r)`.
     */
    fun circularVelocity(
        params: PhysicsParams,
        centralMass: Double,
        distance: Double,
        angle: Double,
    ): Vector2 {
        val softened = (distance * distance + params.softening * params.softening).pow(1.5)
        val speed = sqrt(params.g * centralMass * distance * distance / softened)
        return tangent(angle) * speed
    }

    /** Momento linear total. */
    fun momentum(bodies: List<Body>): Vector2 =
        bodies.fold(Vector2.ZERO) { sum, body -> sum + body.velocity * body.mass }
}
