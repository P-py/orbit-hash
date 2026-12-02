package dev.orbithash.coordinator.application.port

import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.ScenarioId

/** Geração de cenários pelo scenario-service. */
fun interface ScenarioPort {
    /**
     * Gera o universo inicial de um cenário.
     *
     * @param bodyCount 0 = quantidade padrão do cenário.
     * @param seed 0 = semente padrão do cenário.
     */
    suspend fun build(
        scenarioId: ScenarioId,
        bodyCount: Int,
        seed: Long,
    ): UniverseSnapshot
}
