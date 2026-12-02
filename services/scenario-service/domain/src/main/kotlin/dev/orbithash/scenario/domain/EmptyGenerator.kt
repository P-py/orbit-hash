package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.ScenarioId

/**
 * Universo vazio, nas unidades do Sistema Solar ([SolarUnits]), para o usuário montar o próprio sistema:
 * criar uma estrela e depois planetas em volta dela.
 */
class EmptyGenerator : ScenarioGenerator {
    override val summary =
        ScenarioSummary(
            id = ScenarioId("vazio"),
            name = "Vazio",
            description = "Nenhum corpo; crie estrelas e planetas com as ferramentas (unidades do Sistema Solar)",
            defaultBodyCount = 0,
            acceptsBodyCount = false,
        )

    override val defaultSeed = 0L

    override fun generate(
        bodyCount: Int,
        seed: Long,
    ): GeneratedScenario = GeneratedScenario(summary.id, SolarUnits.PARAMS, SolarUnits.ESCAPE_RADIUS, emptyList())
}
