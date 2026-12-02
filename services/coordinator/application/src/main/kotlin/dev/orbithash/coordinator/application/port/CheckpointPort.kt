package dev.orbithash.coordinator.application.port

import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.UniverseId

/** Armazenamento de checkpoints do universo. */
interface CheckpointPort {
    /**
     * Pede a gravação de um checkpoint.
     *
     * Deve retornar sem esperar a gravação, que o adaptador faz em segundo plano: o tick não pode
     * ficar bloqueado pelo banco.
     */
    fun save(snapshot: UniverseSnapshot)

    /** Checkpoint mais recente do universo, ou `null` se não houver. */
    suspend fun loadLatest(universeId: UniverseId): UniverseSnapshot?
}
