package dev.orbithash.scenario.infrastructure.persistence

import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.scenario.application.checkpoint.Checkpoint
import dev.orbithash.scenario.application.checkpoint.CheckpointRepository
import org.springframework.stereotype.Component

/** Checkpoints no PostgreSQL, pela tabela `checkpoint`. */
@Component
internal class JdbcCheckpointRepository(
    private val rows: CheckpointRows,
) : CheckpointRepository {
    override fun save(checkpoint: Checkpoint): Long =
        checkNotNull(rows.save(toRow(checkpoint)).id) { "O banco não devolveu o id do checkpoint" }

    override fun findLatest(universeId: UniverseId): Checkpoint? = rows.findLatest(universeId.value)?.let(::toDomain)

    override fun findIds(universeId: UniverseId): List<Long> = rows.findIds(universeId.value)

    override fun deleteByIds(ids: List<Long>) = rows.deleteAllById(ids)

    private fun toRow(checkpoint: Checkpoint) =
        CheckpointRow(
            id = null,
            universeId = checkpoint.universeId.value,
            scenarioId = checkpoint.scenarioId.value,
            tick = checkpoint.tick,
            simTime = checkpoint.simTime,
            bodyCount = checkpoint.bodyCount,
            payload = checkpoint.payload,
        )

    private fun toDomain(row: CheckpointRow) =
        Checkpoint(
            UniverseId(row.universeId),
            ScenarioId(row.scenarioId),
            row.tick,
            row.simTime,
            row.bodyCount,
            row.payload,
        )
}
