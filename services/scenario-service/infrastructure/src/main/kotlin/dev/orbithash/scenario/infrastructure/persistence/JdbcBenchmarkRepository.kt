package dev.orbithash.scenario.infrastructure.persistence

import dev.orbithash.scenario.application.benchmark.BenchmarkRepository
import dev.orbithash.scenario.application.benchmark.BenchmarkRun
import org.springframework.stereotype.Component
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** Resultados de benchmark no PostgreSQL, pela tabela `benchmark_run`; rótulo vazio vira `null`. */
@Component
internal class JdbcBenchmarkRepository(
    private val rows: BenchmarkRows,
) : BenchmarkRepository {
    override fun insert(run: BenchmarkRun) =
        rows.insert(
            id = run.id,
            label = run.label.ifBlank { null },
            workers = run.workers,
            bodies = run.bodies,
            ticks = run.ticks,
            avgTickMs = run.avgTickMs,
            p95TickMs = run.p95TickMs,
            avgComputeMs = run.avgComputeMs,
            avgOverheadMs = run.avgOverheadMs,
            createdAt = OffsetDateTime.ofInstant(Instant.ofEpochMilli(run.createdAtMillis), ZoneOffset.UTC),
        )

    override fun findAll(): List<BenchmarkRun> =
        rows.findAllOldestFirst().map {
            BenchmarkRun(
                id = it.id,
                label = it.label.orEmpty(),
                workers = it.workers,
                bodies = it.bodies,
                ticks = it.ticks,
                avgTickMs = it.avgTickMs,
                p95TickMs = it.p95TickMs,
                avgComputeMs = it.avgComputeMs,
                avgOverheadMs = it.avgOverheadMs,
                createdAtMillis = it.createdAt.toInstant().toEpochMilli(),
            )
        }
}
