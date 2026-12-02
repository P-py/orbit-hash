package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import kotlin.math.PI
import kotlin.random.Random

/**
 * Duas galáxias de disco em rota de colisão.
 *
 * Cada disco tem um buraco negro central (massa 1000) e metade das N estrelas (massa 0,01) entre os raios
 * 1 e 10, em órbita circular em torno do buraco negro, somada à velocidade do disco. Os discos partem de
 * (−30, −8) e (30, 8) com velocidades (1,5; 0) e (−1,5; 0): passam um pelo outro deslocados, e as forças de
 * maré arrancam braços de estrelas. Com N ímpar, o primeiro disco leva a estrela a mais.
 */
class GalaxyCollisionGenerator : ScenarioGenerator {
    override val summary =
        ScenarioSummary(
            id = ScenarioId("colisao-de-galaxias"),
            name = "Colisão de galáxias",
            description = "Duas galáxias de disco, cada uma com um buraco negro central, se cruzando",
            defaultBodyCount = 1_000,
            acceptsBodyCount = true,
        )

    override val defaultSeed = 11L

    override fun generate(
        bodyCount: Int,
        seed: Long,
    ): GeneratedScenario {
        val random = Random(seed)
        val first = (bodyCount + 1) / 2
        val bodies =
            disc("a", Vector2(-OFFSET_X, -OFFSET_Y), Vector2(SPEED, 0.0), first, random) +
                disc("b", Vector2(OFFSET_X, OFFSET_Y), Vector2(-SPEED, 0.0), bodyCount - first, random)
        return GeneratedScenario(summary.id, PARAMS, ESCAPE_RADIUS, bodies)
    }

    private fun disc(
        letter: String,
        center: Vector2,
        velocity: Vector2,
        stars: Int,
        random: Random,
    ): List<Body> {
        val hole =
            Body(
                BodyId("buraco-negro-$letter"),
                BodyKind.BLACK_HOLE,
                "Buraco negro ${letter.uppercase()}",
                HOLE_MASS,
                HOLE_RADIUS,
                center,
                velocity,
                CREATOR,
            )
        val members =
            List(stars) { i ->
                val distance = random.nextDouble(INNER_RADIUS, OUTER_RADIUS)
                val angle = random.nextDouble(0.0, 2 * PI)
                Body(
                    BodyId("estrela-$letter-%04d".format(i)),
                    BodyKind.STAR,
                    "Estrela ${letter.uppercase()}-$i",
                    STAR_MASS,
                    STAR_RADIUS,
                    center + Orbits.position(distance, angle),
                    velocity + Orbits.circularVelocity(PARAMS, HOLE_MASS, distance, angle),
                    CREATOR,
                )
            }
        return listOf(hole) + members
    }

    private companion object {
        val PARAMS = PhysicsParams(g = 1.0, dt = 0.01, softening = 0.5)
        const val ESCAPE_RADIUS = 200.0
        const val CREATOR = "cenario"
        const val HOLE_MASS = 1_000.0
        const val HOLE_RADIUS = 0.6
        const val STAR_MASS = 0.01
        const val STAR_RADIUS = 0.08
        const val INNER_RADIUS = 1.0
        const val OUTER_RADIUS = 10.0
        const val OFFSET_X = 30.0
        const val OFFSET_Y = 8.0
        const val SPEED = 1.5
    }
}
