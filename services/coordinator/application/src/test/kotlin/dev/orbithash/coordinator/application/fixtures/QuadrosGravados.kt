package dev.orbithash.coordinator.application.fixtures

import dev.orbithash.coordinator.application.port.StateFrame
import dev.orbithash.coordinator.application.port.StatePublisherPort

/** Guarda os quadros de estado publicados. */
class QuadrosGravados : StatePublisherPort {
    val quadros = mutableListOf<StateFrame>()

    override fun publish(frame: StateFrame) {
        quadros += frame
    }
}
