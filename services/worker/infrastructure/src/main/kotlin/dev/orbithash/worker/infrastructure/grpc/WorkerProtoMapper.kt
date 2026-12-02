package dev.orbithash.worker.infrastructure.grpc

import dev.orbithash.contracts.v1.ComputeForcesRequest
import dev.orbithash.contracts.v1.ComputeForcesResponse
import dev.orbithash.contracts.v1.computeForcesResponse
import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.worker.application.ForceOutput
import dev.orbithash.worker.application.ForceTask

/** Tradução entre as mensagens de cálculo e as tarefas do worker (camada anticorrupção). */
internal object WorkerProtoMapper {
    /** Pedido do coordenador como tarefa de cálculo. */
    fun toTask(request: ComputeForcesRequest): ForceTask =
        ForceTask(
            bodies =
                BodyArrays(
                    request.xsList.toDoubleArray(),
                    request.ysList.toDoubleArray(),
                    request.massesList.toDoubleArray(),
                ),
            targets = request.targetIndicesList.toIntArray(),
            params = PhysicsParams(request.params.g, request.params.dt, request.params.softening),
        )

    /** Resultado do cálculo como resposta ao coordenador. */
    fun toResponse(
        request: ComputeForcesRequest,
        workerId: String,
        output: ForceOutput,
    ): ComputeForcesResponse =
        computeForcesResponse {
            tick = request.tick
            this.workerId = workerId
            targetIndices += request.targetIndicesList
            ax += output.accelerations.xs.asList()
            ay += output.accelerations.ys.asList()
            computeNanos = output.computeNanos
        }
}
