package dev.orbithash.coordinator.application.port

import dev.orbithash.coordinator.domain.event.CoordinatorEvent

/** Publicação dos eventos de domínio do coordenador. */
fun interface EventPublisherPort {
    /** Publica um evento; deve retornar rápido, sem esperar os consumidores. */
    fun publish(event: CoordinatorEvent)
}
