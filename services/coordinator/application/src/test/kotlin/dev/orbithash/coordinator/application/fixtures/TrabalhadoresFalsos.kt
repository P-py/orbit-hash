package dev.orbithash.coordinator.application.fixtures

import dev.orbithash.coordinator.application.port.ForceComputationPort
import dev.orbithash.coordinator.application.port.ForceRequest
import dev.orbithash.coordinator.application.port.ForceResult
import dev.orbithash.coordinator.application.port.WorkerFailure
import dev.orbithash.coordinator.application.port.WorkerForces
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.physics.GravityKernel
import dev.orbithash.physics.VectorArrays

/**
 * Workers falsos que calculam com o [GravityKernel] real, como os workers de verdade.
 *
 * Os workers em [falhando] respondem com falha; com [omitirResultados], respondem sem acelerações.
 */
class TrabalhadoresFalsos : ForceComputationPort {
    val pedidos = mutableListOf<ForceRequest>()
    val falhando = mutableMapOf<WorkerId, String>()
    var omitirResultados = false

    override suspend fun compute(request: ForceRequest): ForceResult {
        pedidos += request
        val sucessos = mutableListOf<WorkerForces>()
        val falhas = mutableListOf<WorkerFailure>()
        request.plan.byWorker.forEach { (worker, alvos) ->
            val motivo = falhando[worker]
            when {
                motivo != null -> falhas += WorkerFailure(worker, motivo)
                omitirResultados -> sucessos += WorkerForces(worker, IntArray(0), VectorArrays.zeros(0), 0)
                else -> sucessos += calcular(worker, alvos, request)
            }
        }
        return ForceResult(sucessos, falhas)
    }

    private fun calcular(
        worker: WorkerId,
        alvos: IntArray,
        request: ForceRequest,
    ): WorkerForces {
        val saida = VectorArrays.zeros(alvos.size)
        GravityKernel.accelerations(request.bodies, alvos, request.params, saida)
        return WorkerForces(worker, alvos, saida, NANOS_DE_CALCULO)
    }

    companion object {
        /** Tempo de cálculo informado por todo worker falso: 2 ms. */
        const val NANOS_DE_CALCULO = 2_000_000L
    }
}
