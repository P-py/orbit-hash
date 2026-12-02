package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.application.CoordinatorSettings
import dev.orbithash.coordinator.application.port.CheckpointPort
import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.command.CommandSequencer
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.coordinator.domain.universe.Universe

/**
 * Prepara o universo na inicialização do coordenador: retoma do checkpoint mais recente ou, se não
 * houver, carrega o cenário padrão.
 *
 * Ao restaurar, o sequenciador continua do último `seq` salvo, para que os comandos que esperaram na
 * fila durante a queda recebam números maiores.
 */
class RestoreUniverseUseCase(
    private val runtime: UniverseRuntime,
    private val checkpoints: CheckpointPort,
    private val sequencer: CommandSequencer,
    private val events: EventPublisherPort,
    private val registry: WorkerRegistry,
    private val loadScenario: LoadScenarioUseCase,
    private val settings: CoordinatorSettings = CoordinatorSettings(),
) {
    /** Restaura ou carrega o universo e devolve a situação resultante. */
    suspend fun execute(): UniverseStatus {
        val checkpoint =
            checkpoints.loadLatest(settings.universeId) ?: return loadScenario.execute(settings.defaultScenario)
        sequencer.restore(checkpoint.lastCommandSeq)
        runtime.replace(Universe.fromSnapshot(checkpoint, settings.maxBodies))
        events.publish(CoordinatorEvent.UniverseRestored(checkpoint.tick, lostTicks = null))
        return UniverseStatus.of(checkNotNull(runtime.summary()), registry.ring().workers.size)
    }
}
