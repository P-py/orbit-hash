package dev.orbithash.coordinator.application.port

/** Resultado de uma rodada de cálculo: partições calculadas e workers que falharam. */
class ForceResult(
    val successes: List<WorkerForces>,
    val failures: List<WorkerFailure>,
)
