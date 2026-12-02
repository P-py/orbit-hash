package dev.orbithash.scenario.application.benchmark

import dev.orbithash.kernel.time.TimeSource

/** Grava o resultado de um benchmark, carimbando a data de gravação quando ela não veio. */
class SaveBenchmarkUseCase(
    private val repository: BenchmarkRepository,
    private val time: TimeSource,
) {
    /** Grava o resultado. */
    fun execute(run: BenchmarkRun) {
        repository.insert(if (run.createdAtMillis > 0) run else run.copy(createdAtMillis = time.nowMillis()))
    }
}

/** Lista os resultados de benchmark gravados. */
class ListBenchmarksUseCase(
    private val repository: BenchmarkRepository,
) {
    /** Resultados do mais antigo para o mais novo. */
    fun execute(): List<BenchmarkRun> = repository.findAll()
}
