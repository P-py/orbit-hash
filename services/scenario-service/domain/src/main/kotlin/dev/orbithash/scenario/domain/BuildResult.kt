package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.ScenarioId

/** Resultado de um pedido de geração de cenário. */
sealed interface BuildResult {
    /** Cenário gerado. */
    data class Built(
        val scenario: GeneratedScenario,
    ) : BuildResult

    /** Não existe cenário com esse identificador. */
    data class ScenarioNotFound(
        val scenarioId: ScenarioId,
    ) : BuildResult
}
