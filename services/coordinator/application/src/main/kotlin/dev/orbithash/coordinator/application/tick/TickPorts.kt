package dev.orbithash.coordinator.application.tick

import dev.orbithash.coordinator.application.port.CheckpointPort
import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.application.port.ForceComputationPort
import dev.orbithash.coordinator.application.port.StatePublisherPort

/** Portas de saída usadas pelo [RunTickUseCase]. */
data class TickPorts(
    val forces: ForceComputationPort,
    val states: StatePublisherPort,
    val events: EventPublisherPort,
    val checkpoints: CheckpointPort,
)
