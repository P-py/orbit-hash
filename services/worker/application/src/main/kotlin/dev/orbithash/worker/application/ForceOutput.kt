package dev.orbithash.worker.application

import dev.orbithash.physics.VectorArrays

/**
 * Acelerações calculadas para uma fatia.
 *
 * @property accelerations na mesma ordem dos alvos da tarefa.
 * @property computeNanos tempo de cálculo puro, sem o atraso artificial.
 */
class ForceOutput(
    val accelerations: VectorArrays,
    val computeNanos: Long,
)
