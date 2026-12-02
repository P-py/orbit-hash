package dev.orbithash.coordinator.domain.universe

import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.physics.Body
import dev.orbithash.physics.PhysicsParams

/**
 * Estado completo e imutável do universo, usado em checkpoints, na geração de cenários e nos quadros
 * de estado.
 *
 * @property escapeRadius distância ao centro de massa além da qual um corpo pode ser considerado em
 *   escape (vem do cenário).
 * @property lastCommandSeq `seq` do último comando aplicado; ao restaurar, o sequenciador continua dele.
 */
data class UniverseSnapshot(
    val universeId: UniverseId,
    val scenarioId: ScenarioId,
    val tick: Long,
    val simTime: Double,
    val params: PhysicsParams,
    val escapeRadius: Double,
    val bodies: List<Body>,
    val lastCommandSeq: Long,
)
