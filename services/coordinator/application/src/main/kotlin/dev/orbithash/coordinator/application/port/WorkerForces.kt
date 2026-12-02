package dev.orbithash.coordinator.application.port

import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.physics.VectorArrays

/**
 * Acelerações calculadas por um worker.
 *
 * @property accelerations na mesma ordem de [targets].
 * @property computeNanos tempo de cálculo puro, sem o atraso artificial nem a rede.
 */
class WorkerForces(
    val workerId: WorkerId,
    val targets: IntArray,
    val accelerations: VectorArrays,
    val computeNanos: Long,
)
