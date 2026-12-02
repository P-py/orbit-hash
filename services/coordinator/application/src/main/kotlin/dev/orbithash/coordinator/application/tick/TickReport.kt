package dev.orbithash.coordinator.application.tick

import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.kernel.id.WorkerId

/** O que aconteceu numa execução do laço de ticks. */
sealed interface TickReport {
    /** Ainda não há universo carregado. */
    data object NoUniverse : TickReport

    /** O universo não está rodando (pausado, sem workers ou em benchmark); nada foi calculado. */
    data class Idle(
        val state: RunState,
    ) : TickReport

    /**
     * O passo não pôde ser concluído e foi desfeito; o tick não avançou.
     *
     * @property state situação depois da tentativa ([RunState.WAITING_FOR_WORKERS] se não sobrou worker).
     */
    data class Aborted(
        val state: RunState,
        val reason: String,
    ) : TickReport

    /**
     * O universo avançou um tick.
     *
     * @property checkpointFailure motivo da falha ao pedir o checkpoint deste tick, se houve; o tick não
     *   é interrompido por ela.
     */
    data class Advanced(
        val tick: Long,
        val durationMillis: Double,
        val computeMillisByWorker: Map<WorkerId, Double>,
        val checkpointFailure: String?,
    ) : TickReport
}
