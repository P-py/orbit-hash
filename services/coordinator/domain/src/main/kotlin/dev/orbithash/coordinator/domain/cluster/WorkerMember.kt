package dev.orbithash.coordinator.domain.cluster

import dev.orbithash.kernel.id.WorkerId

/**
 * Worker registrado no cluster.
 *
 * @property incarnation UUID gerado a cada inicialização do processo do worker; muda quando ele reinicia.
 * @property registeredAt instante do registro, em milissegundos.
 * @property lastHeartbeatAt instante do último sinal de vida, em milissegundos.
 * @property artificialDelayMs atraso injetado na interface (0 a 3000 ms), só para exibição.
 * @property colorIndex cor estável do worker na interface (0 a 7).
 */
data class WorkerMember(
    val id: WorkerId,
    val address: WorkerAddress,
    val incarnation: String,
    val registeredAt: Long,
    val lastHeartbeatAt: Long,
    val status: WorkerStatus,
    val artificialDelayMs: Int,
    val colorIndex: Int,
)
