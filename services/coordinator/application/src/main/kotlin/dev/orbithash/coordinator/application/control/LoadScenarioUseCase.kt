package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.application.CoordinatorSettings
import dev.orbithash.coordinator.application.port.CheckpointPort
import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.application.port.ScenarioPort
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.command.CommandSequencer
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.coordinator.domain.universe.Universe
import dev.orbithash.kernel.id.ScenarioId

/**
 * Substitui o universo por um cenário gerado pelo scenario-service.
 *
 * O universo novo começa no tick 0, com o identificador configurado no coordenador, e continua a
 * numeração dos comandos (o `seq` nunca volta atrás, mesmo trocando de cenário). Um checkpoint é pedido
 * na hora: sem ele, um reinício antes do próximo checkpoint periódico voltaria ao cenário anterior.
 */
class LoadScenarioUseCase(
    private val runtime: UniverseRuntime,
    private val scenarios: ScenarioPort,
    private val sequencer: CommandSequencer,
    private val events: EventPublisherPort,
    private val registry: WorkerRegistry,
    private val checkpoints: CheckpointPort,
    private val settings: CoordinatorSettings = CoordinatorSettings(),
) {
    /**
     * Gera e carrega o cenário.
     *
     * @param bodyCount 0 = quantidade padrão do cenário.
     * @param seed 0 = semente padrão do cenário.
     */
    suspend fun execute(
        scenarioId: ScenarioId,
        bodyCount: Int = 0,
        seed: Long = 0,
    ): UniverseStatus {
        val generated = scenarios.build(scenarioId, bodyCount, seed)
        val initial =
            generated.copy(
                universeId = settings.universeId,
                tick = 0,
                simTime = 0.0,
                lastCommandSeq = sequencer.lastSequence,
            )
        val universe = Universe.fromSnapshot(initial, settings.maxBodies)
        val checkpoint = universe.snapshot()
        runtime.replace(universe)
        events.publish(CoordinatorEvent.ScenarioLoaded(universe.tick, generated.scenarioId, universe.size))
        checkpoints.save(checkpoint)
        return UniverseStatus.of(checkNotNull(runtime.summary()), registry.ring().workers.size)
    }
}
