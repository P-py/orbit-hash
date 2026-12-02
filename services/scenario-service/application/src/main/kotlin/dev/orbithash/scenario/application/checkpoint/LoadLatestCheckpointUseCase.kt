package dev.orbithash.scenario.application.checkpoint

import dev.orbithash.kernel.id.UniverseId

/** Busca o checkpoint mais recente de um universo. */
class LoadLatestCheckpointUseCase(
    private val repository: CheckpointRepository,
) {
    /** Checkpoint mais recente, ou `null` se o universo ainda não tem nenhum. */
    fun execute(universeId: UniverseId): Checkpoint? = repository.findLatest(universeId)
}
