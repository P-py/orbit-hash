package dev.orbithash.scenario.application

import dev.orbithash.scenario.domain.ScenarioCatalog
import dev.orbithash.scenario.domain.ScenarioSummary

/** Lista os cenários disponíveis. */
class ListScenariosUseCase(
    private val catalog: ScenarioCatalog,
) {
    /** Cenários na ordem do catálogo. */
    fun execute(): List<ScenarioSummary> = catalog.list()
}
