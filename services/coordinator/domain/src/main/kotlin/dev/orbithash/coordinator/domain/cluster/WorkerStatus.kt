package dev.orbithash.coordinator.domain.cluster

/**
 * Situação de um worker no cluster.
 *
 * Um worker [DEAD] sai do anel e do registro na mesma operação; o status só aparece no
 * [WorkerDeparture] que descreve a saída.
 */
enum class WorkerStatus {
    ALIVE,
    DEAD,
}
