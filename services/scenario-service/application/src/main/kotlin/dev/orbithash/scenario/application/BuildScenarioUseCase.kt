package dev.orbithash.scenario.application

import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.scenario.domain.BuildResult
import dev.orbithash.scenario.domain.ScenarioCatalog

/** Gera o universo inicial de um cenário. */
class BuildScenarioUseCase(
    private val catalog: ScenarioCatalog,
) {
    /**
     * Gera o cenário.
     *
     * @param bodyCount 0 = padrão do cenário.
     * @param seed 0 = semente padrão do cenário.
     */
    fun execute(
        scenarioId: ScenarioId,
        bodyCount: Int,
        seed: Long,
    ): BuildResult = catalog.build(scenarioId, bodyCount, seed)
}
