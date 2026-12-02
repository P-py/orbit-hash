package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Sistema Solar em unidades astronômicas, anos e massas solares (`G = 4π²`).
 *
 * O Sol, os 8 planetas em órbitas circulares e 150 asteroides no cinturão entre 2,2 e 3,2 UA. Os
 * ângulos iniciais vêm da semente. A velocidade circular é `√(G·M/r)`, perpendicular ao raio, no
 * sentido anti-horário; a velocidade do Sol é ajustada para o momento total ser zero, o que mantém
 * o sistema parado no centro da tela. Os raios são didáticos, muito maiores que os reais, para os
 * corpos ficarem visíveis.
 */
class SolarSystemGenerator : ScenarioGenerator {
    override val summary =
        ScenarioSummary(
            id = ScenarioId("sistema-solar"),
            name = "Sistema Solar",
            description = "O Sol, os 8 planetas e 150 asteroides do cinturão principal",
            defaultBodyCount = 1 + PLANETS.size + ASTEROIDS,
            acceptsBodyCount = false,
        )

    override val defaultSeed = 2026L

    override fun generate(
        bodyCount: Int,
        seed: Long,
    ): GeneratedScenario {
        val random = Random(seed)
        val planets =
            PLANETS.map {
                orbiting(
                    it.id,
                    it.name,
                    BodyKind.PLANET,
                    it.mass,
                    it.radius,
                    it.semiMajorAxis,
                    random,
                )
            }
        val asteroids =
            List(ASTEROIDS) { i ->
                val distance = random.nextDouble(BELT_INNER, BELT_OUTER)
                orbiting(
                    "ast-%04d".format(i),
                    "Asteroide $i",
                    BodyKind.ASTEROID,
                    ASTEROID_MASS,
                    ASTEROID_RADIUS,
                    distance,
                    random,
                )
            }
        val orbiters = planets + asteroids
        val momentum = orbiters.fold(Vector2.ZERO) { sum, body -> sum + body.velocity * body.mass }
        val sun =
            Body(BodyId("sun"), BodyKind.STAR, "Sol", SUN_MASS, SUN_RADIUS, Vector2.ZERO, -momentum / SUN_MASS, CREATOR)
        return GeneratedScenario(summary.id, PARAMS, ESCAPE_RADIUS, listOf(sun) + orbiters)
    }

    private fun orbiting(
        id: String,
        name: String,
        kind: BodyKind,
        mass: Double,
        radius: Double,
        distance: Double,
        random: Random,
    ): Body {
        val angle = random.nextDouble(0.0, 2 * PI)
        val speed = sqrt(PARAMS.g * SUN_MASS / distance)
        val position = Vector2(cos(angle), sin(angle)) * distance
        val velocity = Vector2(-sin(angle), cos(angle)) * speed
        return Body(BodyId(id), kind, name, mass, radius, position, velocity, CREATOR)
    }

    private class Planet(
        val id: String,
        val name: String,
        val semiMajorAxis: Double,
        val mass: Double,
        val radius: Double,
    )

    private companion object {
        val PARAMS = PhysicsParams(g = 4 * PI * PI, dt = 0.002, softening = 0.001)
        const val ESCAPE_RADIUS = 60.0
        const val CREATOR = "cenario"
        const val SUN_MASS = 1.0
        const val SUN_RADIUS = 0.08
        const val ASTEROIDS = 150
        const val ASTEROID_MASS = 1e-10
        const val ASTEROID_RADIUS = 0.006
        const val BELT_INNER = 2.2
        const val BELT_OUTER = 3.2

        /** Semieixo (UA), massa (massas solares) e raio didático de cada planeta, conforme `docs/03` §7. */
        val PLANETS =
            listOf(
                Planet("mercury", "Mercúrio", 0.387, 1.66e-7, 0.02),
                Planet("venus", "Vênus", 0.723, 2.45e-6, 0.03),
                Planet("earth", "Terra", 1.000, 3.00e-6, 0.03),
                Planet("mars", "Marte", 1.524, 3.23e-7, 0.025),
                Planet("jupiter", "Júpiter", 5.203, 9.55e-4, 0.06),
                Planet("saturn", "Saturno", 9.537, 2.86e-4, 0.055),
                Planet("uranus", "Urano", 19.19, 4.37e-5, 0.045),
                Planet("neptune", "Netuno", 30.07, 5.15e-5, 0.045),
            )
    }
}
