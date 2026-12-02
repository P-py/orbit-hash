package dev.orbithash.scenario.application.checkpoint

import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId

/**
 * Checkpoint do universo como o catálogo o guarda: alguns dados para consulta e o estado completo em
 * [payload], que o catálogo não interpreta (é o `UniverseSnapshot` do coordenador já serializado).
 */
class Checkpoint(
    val universeId: UniverseId,
    val scenarioId: ScenarioId,
    val tick: Long,
    val simTime: Double,
    val bodyCount: Int,
    val payload: ByteArray,
)
