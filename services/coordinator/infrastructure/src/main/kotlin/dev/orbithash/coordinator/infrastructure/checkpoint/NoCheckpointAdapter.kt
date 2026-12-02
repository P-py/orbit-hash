package dev.orbithash.coordinator.infrastructure.checkpoint

import dev.orbithash.coordinator.application.port.CheckpointPort
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.UniverseId

/**
 * Armazenamento de checkpoints vazio, usado enquanto o scenario-service não guarda checkpoints.
 *
 * Não grava nada e nunca encontra checkpoint, então o coordenador sempre começa do cenário padrão.
 */
internal class NoCheckpointAdapter : CheckpointPort {
    override fun save(snapshot: UniverseSnapshot) = Unit

    override suspend fun loadLatest(universeId: UniverseId): UniverseSnapshot? = null
}
