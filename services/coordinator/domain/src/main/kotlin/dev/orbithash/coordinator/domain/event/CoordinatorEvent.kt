package dev.orbithash.coordinator.domain.event

import dev.orbithash.coordinator.domain.cluster.WorkerDeparture
import dev.orbithash.coordinator.domain.cluster.WorkerMember
import dev.orbithash.coordinator.domain.command.CommandOutcome
import dev.orbithash.coordinator.domain.ring.RebalanceStats
import dev.orbithash.kernel.id.ScenarioId

/**
 * Evento de domínio publicado pelo coordenador.
 *
 * @property tick tick do universo em que o evento aconteceu.
 */
sealed interface CoordinatorEvent {
    val tick: Long

    /** Um comando de usuário foi aplicado ou recusado. */
    data class CommandApplied(
        override val tick: Long,
        val outcome: CommandOutcome,
    ) : CoordinatorEvent

    /** Um worker entrou no anel. */
    data class WorkerJoined(
        override val tick: Long,
        val member: WorkerMember,
    ) : CoordinatorEvent

    /** Um worker saiu do anel. */
    data class WorkerLeft(
        override val tick: Long,
        val departure: WorkerDeparture,
    ) : CoordinatorEvent

    /**
     * O anel mudou e parte dos corpos trocou de dono.
     *
     * @property cause texto curto, como `"saída de worker-a1"`.
     */
    data class RingRebalanced(
        override val tick: Long,
        val stats: RebalanceStats,
        val cause: String,
    ) : CoordinatorEvent

    /** Um cenário novo substituiu o universo. */
    data class ScenarioLoaded(
        override val tick: Long,
        val scenarioId: ScenarioId,
        val bodyCount: Int,
    ) : CoordinatorEvent

    /**
     * O universo foi restaurado de um checkpoint.
     *
     * @property lostTicks ticks perdidos desde o checkpoint, ou `null` quando o coordenador não tem como
     *   saber (após uma queda, ele não conhece o último tick que chegou a calcular).
     */
    data class UniverseRestored(
        override val tick: Long,
        val lostTicks: Long?,
    ) : CoordinatorEvent

    /** Um checkpoint do universo foi gravado no scenario-service com o identificador [checkpointId]. */
    data class CheckpointSaved(
        override val tick: Long,
        val checkpointId: Long,
    ) : CoordinatorEvent
}
