package dev.orbithash.coordinator.application.membership

import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.kernel.time.TimeSource

/** Recebe o sinal de vida de um worker. */
class HeartbeatUseCase(
    private val registry: WorkerRegistry,
    private val time: TimeSource,
) {
    /**
     * Renova o prazo do worker.
     *
     * @return `false` se o coordenador não conhece o worker; ele deve se registrar de novo.
     */
    fun execute(
        id: WorkerId,
        incarnation: String,
    ): Boolean = registry.heartbeat(id, incarnation, time.monotonicMillis())
}
