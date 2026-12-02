package dev.orbithash.coordinator.application.membership

import dev.orbithash.coordinator.application.CoordinatorSettings
import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.kernel.time.TimeSource

/**
 * Registra um worker no cluster e publica a entrada quando ele é novo no anel.
 *
 * O rebalanceamento (quantos corpos mudaram de dono) é publicado pelo laço de ticks no tick seguinte,
 * porque depende da lista de corpos do universo.
 */
class RegisterWorkerUseCase(
    private val registry: WorkerRegistry,
    private val events: EventPublisherPort,
    private val runtime: UniverseRuntime,
    private val time: TimeSource,
    private val settings: CoordinatorSettings = CoordinatorSettings(),
) {
    /** Registra o worker e informa o intervalo de heartbeat. */
    fun execute(
        id: WorkerId,
        address: WorkerAddress,
        incarnation: String,
    ): RegistrationResult {
        val registration = registry.register(id, address, incarnation, time.monotonicMillis())
        if (registration.joinedRing) {
            events.publish(CoordinatorEvent.WorkerJoined(runtime.currentTick(), registration.member))
        }
        return RegistrationResult(accepted = true, heartbeatIntervalMillis = settings.heartbeatIntervalMillis)
    }
}
