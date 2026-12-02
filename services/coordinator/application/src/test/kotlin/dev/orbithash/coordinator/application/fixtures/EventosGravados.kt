package dev.orbithash.coordinator.application.fixtures

import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.domain.event.CoordinatorEvent

/** Guarda os eventos publicados. */
class EventosGravados : EventPublisherPort {
    val eventos = mutableListOf<CoordinatorEvent>()

    override fun publish(event: CoordinatorEvent) {
        eventos += event
    }

    /** Eventos de um tipo. */
    inline fun <reified T : CoordinatorEvent> doTipo(): List<T> = eventos.filterIsInstance<T>()
}
