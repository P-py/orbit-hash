package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.application.universe.UniverseSummary
import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId

/** Situação do universo devolvida aos gateways. */
data class UniverseStatus(
    val universeId: UniverseId,
    val scenarioId: ScenarioId,
    val tick: Long,
    val simTime: Double,
    val bodyCount: Int,
    val state: RunState,
    val activeWorkers: Int,
) {
    companion object {
        /** Junta o resumo do universo com a quantidade de workers no anel. */
        fun of(
            summary: UniverseSummary,
            activeWorkers: Int,
        ): UniverseStatus =
            UniverseStatus(
                summary.universeId,
                summary.scenarioId,
                summary.tick,
                summary.simTime,
                summary.bodyCount,
                summary.state,
                activeWorkers,
            )
    }
}
