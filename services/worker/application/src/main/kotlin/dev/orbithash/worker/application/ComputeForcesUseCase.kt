package dev.orbithash.worker.application

import dev.orbithash.kernel.time.TimeSource
import dev.orbithash.physics.GravityKernel
import dev.orbithash.physics.VectorArrays
import kotlinx.coroutines.delay

/**
 * Calcula as acelerações da fatia do worker com o [GravityKernel]: a regra de negócio do worker.
 *
 * Se houver atraso artificial ([ChaosSettings]), ele é aplicado antes do cálculo, com `delay` (sem
 * bloquear a thread); o tempo informado ao coordenador mede só o cálculo, para a interface mostrar a
 * diferença entre "calcular" e "esperar".
 */
class ComputeForcesUseCase(
    private val chaos: ChaosSettings,
    private val time: TimeSource,
) {
    /** Calcula as acelerações dos alvos de [task]. */
    suspend fun execute(task: ForceTask): ForceOutput {
        val artificialDelay = chaos.delayMillis
        if (artificialDelay > 0) delay(artificialDelay.toLong())
        val start = time.nanoTime()
        val accelerations = VectorArrays.zeros(task.targets.size)
        GravityKernel.accelerations(task.bodies, task.targets, task.params, accelerations)
        return ForceOutput(accelerations, time.nanoTime() - start)
    }
}
