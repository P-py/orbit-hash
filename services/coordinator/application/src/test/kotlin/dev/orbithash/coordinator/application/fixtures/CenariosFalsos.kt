package dev.orbithash.coordinator.application.fixtures

import dev.orbithash.coordinator.application.port.ScenarioPort
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId

/** Gerador de cenários falso: devolve um universo aleatório com o tamanho pedido (5 por padrão). */
class CenariosFalsos : ScenarioPort {
    val pedidos = mutableListOf<Triple<ScenarioId, Int, Long>>()

    override suspend fun build(
        scenarioId: ScenarioId,
        bodyCount: Int,
        seed: Long,
    ): UniverseSnapshot {
        pedidos += Triple(scenarioId, bodyCount, seed)
        val quantidade = if (bodyCount == 0) QUANTIDADE_PADRAO else bodyCount
        return cenarioAleatorio(quantidade).copy(universeId = UniverseId("gerado"), scenarioId = scenarioId, tick = 77)
    }

    private companion object {
        const val QUANTIDADE_PADRAO = 5
    }
}
