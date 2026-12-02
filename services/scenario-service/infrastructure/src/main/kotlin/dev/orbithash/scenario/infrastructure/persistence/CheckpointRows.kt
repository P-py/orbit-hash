package dev.orbithash.scenario.infrastructure.persistence

import org.springframework.data.annotation.Id
import org.springframework.data.jdbc.repository.query.Query
import org.springframework.data.relational.core.mapping.Table
import org.springframework.data.repository.CrudRepository

/** Linha da tabela `checkpoint`; `created_at` fica com o padrão do banco. */
@Table("checkpoint")
internal data class CheckpointRow(
    @Id val id: Long?,
    val universeId: String,
    val scenarioId: String,
    val tick: Long,
    val simTime: Double,
    val bodyCount: Int,
    val payload: ByteArray,
)

/** Repositório Spring Data JDBC da tabela `checkpoint`. */
internal interface CheckpointRows : CrudRepository<CheckpointRow, Long> {
    /** Checkpoint de maior `id` do universo. */
    @Query("select * from checkpoint where universe_id = :universeId order by id desc limit 1")
    fun findLatest(universeId: String): CheckpointRow?

    /** Identificadores dos checkpoints do universo. */
    @Query("select id from checkpoint where universe_id = :universeId")
    fun findIds(universeId: String): List<Long>
}
