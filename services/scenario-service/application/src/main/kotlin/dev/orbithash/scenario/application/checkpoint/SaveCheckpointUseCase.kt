package dev.orbithash.scenario.application.checkpoint

import dev.orbithash.scenario.domain.checkpoint.CheckpointRetention

/** Grava um checkpoint e apaga os que passaram do limite de retenção do universo. */
class SaveCheckpointUseCase(
    private val repository: CheckpointRepository,
    private val retention: CheckpointRetention = CheckpointRetention(),
) {
    /** Grava o checkpoint e devolve o identificador dado a ele. */
    fun execute(checkpoint: Checkpoint): Long {
        val id = repository.save(checkpoint)
        val expired = retention.expired(repository.findIds(checkpoint.universeId))
        if (expired.isNotEmpty()) repository.deleteByIds(expired)
        return id
    }
}
