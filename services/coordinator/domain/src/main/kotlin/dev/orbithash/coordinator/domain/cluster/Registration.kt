package dev.orbithash.coordinator.domain.cluster

/**
 * Resultado de um registro.
 *
 * @property joinedRing `true` se o worker não estava no anel e entrou agora; `false` se era um
 *   novo registro de um worker já presente (reinício rápido ou repetição da chamada).
 */
data class Registration(
    val member: WorkerMember,
    val joinedRing: Boolean,
)
