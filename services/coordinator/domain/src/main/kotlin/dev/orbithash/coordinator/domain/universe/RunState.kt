package dev.orbithash.coordinator.domain.universe

/** Situação do laço de ticks em relação ao universo. */
enum class RunState {
    RUNNING,
    PAUSED,

    /** Nenhum worker no anel: o universo não avança até um worker se registrar. */
    WAITING_FOR_WORKERS,

    /** Benchmark em andamento: ticks sem espera e sem difusão de estado. */
    BENCHMARKING,
}
