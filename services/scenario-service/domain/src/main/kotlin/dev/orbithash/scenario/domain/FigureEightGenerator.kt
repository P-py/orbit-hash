package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2

/**
 * Órbita em figura-oito de três corpos de massa igual (solução de Chenciner e Montgomery, 2000).
 *
 * Composição fixa e sem aleatoriedade: os três corpos percorrem a mesma curva em forma de "8".
 * Com `ε = 0` a órbita é periódica (T ≈ 6,3259); com amortecimento ela se desfaz.
 */
class FigureEightGenerator : ScenarioGenerator {
    override val summary =
        ScenarioSummary(
            id = ScenarioId("figura-oito"),
            name = "Figura-oito (3 corpos)",
            description = "Três estrelas iguais percorrendo a mesma órbita em forma de oito",
            defaultBodyCount = 3,
            acceptsBodyCount = false,
        )

    override val defaultSeed = 1L

    override fun generate(
        bodyCount: Int,
        seed: Long,
    ): GeneratedScenario {
        val r1 = Vector2(-0.97000436, 0.24308753)
        val v3 = Vector2(-0.93240737, -0.86473146)
        val v12 = -v3 / 2.0
        val bodies =
            listOf(
                star("estrela-a", "Estrela A", r1, v12),
                star("estrela-b", "Estrela B", -r1, v12),
                star("estrela-c", "Estrela C", Vector2.ZERO, v3),
            )
        return GeneratedScenario(summary.id, PARAMS, ESCAPE_RADIUS, bodies)
    }

    private fun star(
        id: String,
        name: String,
        position: Vector2,
        velocity: Vector2,
    ) = Body(BodyId(id), BodyKind.STAR, name, MASS, RADIUS, position, velocity, "cenario")

    private companion object {
        val PARAMS = PhysicsParams(g = 1.0, dt = 0.001, softening = 0.0)
        const val ESCAPE_RADIUS = 50.0
        const val MASS = 1.0
        const val RADIUS = 0.05
    }
}
