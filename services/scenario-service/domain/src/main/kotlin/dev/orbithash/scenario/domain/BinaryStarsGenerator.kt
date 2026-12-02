package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Duas estrelas iguais em órbita circular mútua e seis planetas circumbinários.
 *
 * As estrelas (massa 1, separação 1) giram em torno do centro de massa com `v = √(G·m / 2d)`. Os planetas
 * ficam de 3 a 5,5 em órbita circular em torno da massa total das estrelas. A semente sorteia a
 * orientação do par e os ângulos dos planetas; a velocidade das estrelas é corrigida para o momento total
 * ser zero.
 */
class BinaryStarsGenerator : ScenarioGenerator {
    override val summary =
        ScenarioSummary(
            id = ScenarioId("estrelas-binarias"),
            name = "Estrelas binárias",
            description = "Duas estrelas em órbita mútua e seis planetas girando em volta do par",
            defaultBodyCount = 2 + PLANET_DISTANCES.size,
            acceptsBodyCount = false,
        )

    override val defaultSeed = 7L

    override fun generate(
        bodyCount: Int,
        seed: Long,
    ): GeneratedScenario {
        val random = Random(seed)
        val phase = random.nextDouble(0.0, 2 * PI)
        val starSpeed = sqrt(PARAMS.g * STAR_MASS / (2 * SEPARATION))
        val planets =
            PLANET_DISTANCES.mapIndexed { i, distance ->
                val angle = random.nextDouble(0.0, 2 * PI)
                Body(
                    BodyId("planeta-${i + 1}"),
                    BodyKind.PLANET,
                    "Planeta ${i + 1}",
                    PLANET_MASS,
                    PLANET_RADIUS,
                    Orbits.position(distance, angle),
                    Orbits.circularVelocity(PARAMS, 2 * STAR_MASS, distance, angle),
                    CREATOR,
                )
            }
        val drift = Orbits.momentum(planets) / (2 * STAR_MASS)
        val stars =
            listOf("a" to phase, "b" to phase + PI).map { (letter, angle) ->
                Body(
                    BodyId("estrela-$letter"),
                    BodyKind.STAR,
                    "Estrela ${letter.uppercase()}",
                    STAR_MASS,
                    STAR_RADIUS,
                    Orbits.position(SEPARATION / 2, angle),
                    Orbits.tangent(angle) * starSpeed - drift,
                    CREATOR,
                )
            }
        return GeneratedScenario(summary.id, PARAMS, ESCAPE_RADIUS, stars + planets)
    }

    private companion object {
        val PARAMS = PhysicsParams(g = 1.0, dt = 0.002, softening = 0.01)
        const val ESCAPE_RADIUS = 50.0
        const val CREATOR = "cenario"
        const val STAR_MASS = 1.0
        const val STAR_RADIUS = 0.1
        const val SEPARATION = 1.0
        const val PLANET_MASS = 1e-5
        const val PLANET_RADIUS = 0.04
        val PLANET_DISTANCES = listOf(3.0, 3.5, 4.0, 4.5, 5.0, 5.5)
    }
}
