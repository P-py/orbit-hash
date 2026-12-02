package dev.orbithash.coordinator.application.tick

import dev.orbithash.coordinator.application.port.WorkerForces
import dev.orbithash.physics.VectorArrays

/** Junta as acelerações devolvidas pelos workers e sabe quais corpos ainda estão sem resultado. */
internal class AccelerationBuffer(
    size: Int,
) {
    val accelerations: VectorArrays = VectorArrays.zeros(size)
    private val filled = BooleanArray(size)

    /** Copia as acelerações de uma partição para as posições dos corpos correspondentes. */
    fun merge(forces: WorkerForces) {
        require(forces.accelerations.size == forces.targets.size) {
            "O worker ${forces.workerId} devolveu ${forces.accelerations.size} acelerações para ${forces.targets.size} corpos"
        }
        forces.targets.forEachIndexed { k, index ->
            accelerations.xs[index] = forces.accelerations.xs[k]
            accelerations.ys[index] = forces.accelerations.ys[k]
            filled[index] = true
        }
    }

    /** Índices ainda sem aceleração. */
    fun missing(): IntArray = filled.indices.filter { !filled[it] }.toIntArray()

    /** Indica se todos os corpos já têm aceleração. */
    fun isComplete(): Boolean = filled.all { it }
}
