package dev.orbithash.coordinator.application.membership

import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.kernel.id.WorkerId

/** Retira do cluster um worker que está se desligando de forma limpa. */
class DeregisterWorkerUseCase(
    private val registry: WorkerRegistry,
    private val events: EventPublisherPort,
    private val runtime: UniverseRuntime,
) {
    /**
     * Remove o worker do anel e publica a saída por desligamento.
     *
     * @return `false` se o worker não estava registrado com essa incarnation.
     */
    fun execute(
        id: WorkerId,
        incarnation: String,
    ): Boolean {
        val departure = registry.deregister(id, incarnation) ?: return false
        events.publish(CoordinatorEvent.WorkerLeft(runtime.currentTick(), departure))
        return true
    }
}
