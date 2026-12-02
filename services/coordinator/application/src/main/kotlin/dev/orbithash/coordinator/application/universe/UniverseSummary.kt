package dev.orbithash.coordinator.application.universe

import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.coordinator.domain.universe.Universe
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId

/** Resumo do universo para consultas de status, legível sem esperar o tick em andamento. */
data class UniverseSummary(
    val universeId: UniverseId,
    val scenarioId: ScenarioId,
    val tick: Long,
    val simTime: Double,
    val bodyCount: Int,
    val state: RunState,
) {
    companion object {
        /** Resumo do estado atual de [universe]. */
        fun of(universe: Universe): UniverseSummary =
            UniverseSummary(
                universe.universeId,
                universe.scenarioId,
                universe.tick,
                universe.simTime,
                universe.size,
                universe.runState,
            )
    }
}
