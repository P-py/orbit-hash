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
 * Estrela jovem (massa 1000) cercada por um anel de N corpos pequenos (massa 0,001) entre os raios 5 e 40.
 *
 * Cada corpo parte da velocidade circular com um ruído de até ±5% no módulo, o que faz as órbitas se
 * cruzarem. A velocidade da estrela é ajustada para o momento total ser zero.
 */
class ProtoplanetaryCloudGenerator : ScenarioGenerator {
    override val summary =
        ScenarioSummary(
            id = ScenarioId("nuvem-protoplanetaria"),
            name = "Nuvem protoplanetária",
            description = "Uma estrela jovem cercada por um anel de corpos pequenos",
            defaultBodyCount = 800,
            acceptsBodyCount = true,
        )

    override val defaultSeed = 3L

    override fun generate(
        bodyCount: Int,
        seed: Long,
    ): GeneratedScenario = cloud(summary.id, bodyCount, seed)

    /** Geração compartilhada com o cenário de benchmark. */
    internal companion object {
        private val PARAMS = PhysicsParams(g = 1.0, dt = 0.005, softening = 0.05)
        private const val ESCAPE_RADIUS = 120.0
        private const val CREATOR = "cenario"
        private const val STAR_MASS = 1_000.0
        private const val STAR_RADIUS = 1.0
        private const val BODY_MASS = 0.001
        private const val BODY_RADIUS = 0.1
        private const val INNER_RADIUS = 5.0
        private const val OUTER_RADIUS = 40.0
        private const val NOISE = 0.05

        /** Gera a nuvem com [count] corpos em volta da estrela, identificada como [scenarioId]. */
        fun cloud(
            scenarioId: ScenarioId,
            count: Int,
            seed: Long,
        ): GeneratedScenario {
            val random = Random(seed)
            val bodies =
                List(count) { i ->
                    val distance = random.nextDouble(INNER_RADIUS, OUTER_RADIUS)
                    val angle = random.nextDouble(0.0, 2 * PI)
                    val noise = 1 + random.nextDouble(-NOISE, NOISE)
                    Body(
                        BodyId("corpo-%05d".format(i)),
                        BodyKind.ASTEROID,
                        "Corpo $i",
                        BODY_MASS,
                        BODY_RADIUS,
                        Orbits.position(distance, angle),
                        Orbits.circularVelocity(PARAMS, STAR_MASS, distance, angle) * noise,
                        CREATOR,
                    )
                }
            val star =
                Body(
                    BodyId("estrela"),
                    BodyKind.STAR,
                    "Estrela",
                    STAR_MASS,
                    STAR_RADIUS,
                    Vector2.ZERO,
                    -Orbits.momentum(bodies) / STAR_MASS,
                    CREATOR,
                )
            return GeneratedScenario(scenarioId, PARAMS, ESCAPE_RADIUS, listOf(star) + bodies)
        }
    }
}
