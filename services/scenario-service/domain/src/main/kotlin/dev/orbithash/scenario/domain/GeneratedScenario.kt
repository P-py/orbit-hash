package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.physics.Body
import dev.orbithash.physics.PhysicsParams

/**
 * Universo inicial produzido por um gerador de cenário.
 *
 * @property escapeRadius distância ao centro de massa além da qual um corpo pode ser considerado em escape.
 */
data class GeneratedScenario(
    val scenarioId: ScenarioId,
    val params: PhysicsParams,
    val escapeRadius: Double,
    val bodies: List<Body>,
)
