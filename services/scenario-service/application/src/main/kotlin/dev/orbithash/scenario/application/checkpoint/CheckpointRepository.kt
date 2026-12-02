package dev.orbithash.scenario.application.checkpoint

import dev.orbithash.kernel.id.UniverseId

/** Armazenamento dos checkpoints. */
interface CheckpointRepository {
    /** Grava o checkpoint e devolve o identificador dado a ele, sempre maior que os anteriores. */
    fun save(checkpoint: Checkpoint): Long

    /** Checkpoint de maior identificador do universo, ou `null` se não houver nenhum. */
    fun findLatest(universeId: UniverseId): Checkpoint?

    /** Identificadores de todos os checkpoints do universo. */
    fun findIds(universeId: UniverseId): List<Long>

    /** Apaga os checkpoints indicados. */
    fun deleteByIds(ids: List<Long>)
}
