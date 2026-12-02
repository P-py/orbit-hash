package dev.orbithash.scenario.application.benchmark

/** Armazenamento dos resultados de benchmark. */
interface BenchmarkRepository {
    /** Grava um resultado novo. */
    fun insert(run: BenchmarkRun)

    /** Todos os resultados, do mais antigo para o mais novo. */
    fun findAll(): List<BenchmarkRun>
}
