package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.ScenarioId

/**
 * Descrição de um cenário para a interface.
 *
 * @property acceptsBodyCount indica se o cenário aceita escolher a quantidade de corpos.
 */
data class ScenarioSummary(
    val id: ScenarioId,
    val name: String,
    val description: String,
    val defaultBodyCount: Int,
    val acceptsBodyCount: Boolean,
)
