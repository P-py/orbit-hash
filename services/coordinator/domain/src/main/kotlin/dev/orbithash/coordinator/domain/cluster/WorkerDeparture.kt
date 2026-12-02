package dev.orbithash.coordinator.domain.cluster

/**
 * Saída de um worker do cluster.
 *
 * @property member estado do worker no momento da saída, com status [WorkerStatus.DEAD].
 * @property reason motivo exibido na interface, como `"heartbeat expirado"` ou `"desligamento"`.
 */
data class WorkerDeparture(
    val member: WorkerMember,
    val reason: String,
)
