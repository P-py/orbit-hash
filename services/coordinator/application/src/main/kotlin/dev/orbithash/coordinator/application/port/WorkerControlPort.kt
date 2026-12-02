package dev.orbithash.coordinator.application.port

import dev.orbithash.coordinator.domain.cluster.WorkerMember

/** Injeção de falhas nos workers, para a demonstração. */
interface WorkerControlPort {
    /** Define o atraso aplicado pelo worker antes de cada cálculo. */
    suspend fun setArtificialDelay(
        member: WorkerMember,
        delayMs: Int,
    )

    /** Pede que o worker encerre o processo logo depois de responder. */
    suspend fun crash(member: WorkerMember)
}
