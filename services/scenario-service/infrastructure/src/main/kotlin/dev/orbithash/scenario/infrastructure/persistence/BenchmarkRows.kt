package dev.orbithash.scenario.infrastructure.persistence

import org.springframework.data.annotation.Id
import org.springframework.data.jdbc.repository.query.Modifying
import org.springframework.data.jdbc.repository.query.Query
import org.springframework.data.relational.core.mapping.Table
import org.springframework.data.repository.Repository
import java.time.OffsetDateTime

/** Linha da tabela `benchmark_run`. */
@Table("benchmark_run")
internal data class BenchmarkRow(
    @Id val id: String,
    val label: String?,
    val workers: Int,
    val bodies: Int,
    val ticks: Int,
    val avgTickMs: Double,
    val p95TickMs: Double,
    val avgComputeMs: Double,
    val avgOverheadMs: Double,
    val createdAt: OffsetDateTime,
)

/**
 * Repositório Spring Data JDBC da tabela `benchmark_run`.
 *
 * A gravação é um `insert` explícito: com o identificador já preenchido, o `save` do Spring Data
 * trataria a linha como existente e faria um `update`.
 */
internal interface BenchmarkRows : Repository<BenchmarkRow, String> {
    /** Insere uma linha nova. */
    @Modifying
    @Query(
        """
        insert into benchmark_run
            (id, label, workers, bodies, ticks, avg_tick_ms, p95_tick_ms, avg_compute_ms, avg_overhead_ms, created_at)
        values
            (:id, :label, :workers, :bodies, :ticks, :avgTickMs, :p95TickMs, :avgComputeMs, :avgOverheadMs, :createdAt)
        """,
    )
    fun insert(
        id: String,
        label: String?,
        workers: Int,
        bodies: Int,
        ticks: Int,
        avgTickMs: Double,
        p95TickMs: Double,
        avgComputeMs: Double,
        avgOverheadMs: Double,
        createdAt: OffsetDateTime,
    )

    /** Todas as linhas, da mais antiga para a mais nova. */
    @Query("select * from benchmark_run order by created_at, id")
    fun findAllOldestFirst(): List<BenchmarkRow>
}
