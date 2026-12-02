package dev.orbithash.coordinator.application.membership

import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerDeparture
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.kernel.time.TimeSource

/**
 * Detecção lenta de falhas: remove os workers sem heartbeat dentro do prazo.
 *
 * Executado periodicamente (a cada 500 ms) pela infraestrutura. Cobre quedas entre ticks ou com a
 * simulação pausada, quando nenhuma chamada de cálculo falharia. O prazo é medido no relógio monotônico:
 * um salto do relógio de parede não pode declarar morto um worker vivo.
 */
class SweepDeadWorkersUseCase(
    private val registry: WorkerRegistry,
    private val events: EventPublisherPort,
    private val runtime: UniverseRuntime,
    private val time: TimeSource,
) {
    /**
     * Remove os workers sem heartbeat dentro do prazo e publica a saída de cada um.
     *
     * @return os workers removidos nesta varredura.
     */
    fun execute(): List<WorkerDeparture> {
        val departures = registry.sweep(time.monotonicMillis())
        departures.forEach { events.publish(CoordinatorEvent.WorkerLeft(runtime.currentTick(), it)) }
        return departures
    }
}
