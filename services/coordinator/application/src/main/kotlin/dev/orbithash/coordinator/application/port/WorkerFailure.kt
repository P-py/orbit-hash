package dev.orbithash.coordinator.application.port

import dev.orbithash.kernel.id.WorkerId

/**
 * Worker que não devolveu sua partição.
 *
 * @property reason motivo exibido na interface, como `"falha em ComputeForces: DEADLINE_EXCEEDED"`.
 */
data class WorkerFailure(
    val workerId: WorkerId,
    val reason: String,
)
