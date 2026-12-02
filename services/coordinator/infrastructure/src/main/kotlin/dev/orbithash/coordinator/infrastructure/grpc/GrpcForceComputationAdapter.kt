package dev.orbithash.coordinator.infrastructure.grpc

import dev.orbithash.coordinator.application.port.ForceComputationPort
import dev.orbithash.coordinator.application.port.ForceRequest
import dev.orbithash.coordinator.application.port.ForceResult
import dev.orbithash.coordinator.application.port.WorkerFailure
import dev.orbithash.coordinator.application.port.WorkerForces
import dev.orbithash.kernel.id.WorkerId
import io.grpc.StatusException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.Duration
import java.util.concurrent.TimeUnit

/**
 * Chama `ComputeForces` em todos os workers do plano ao mesmo tempo e espera todos: a barreira do tick.
 *
 * Cada chamada tem prazo próprio; um worker que não responde a tempo, ou responde com erro, vira uma
 * falha com o código gRPC no motivo, e o caso de uso do tick recalcula a partição dele.
 */
internal class GrpcForceComputationAdapter(
    private val stubs: WorkerStubProvider,
    private val deadline: Duration,
) : ForceComputationPort {
    override suspend fun compute(request: ForceRequest): ForceResult {
        stubs.retainOnly(request.addresses.keys)
        val outcomes =
            coroutineScope {
                request.plan.byWorker
                    .map { (worker, targets) -> async { call(request, worker, targets) } }
                    .awaitAll()
            }
        return ForceResult(
            outcomes.filterIsInstance<Outcome.Success>().map { it.forces },
            outcomes.filterIsInstance<Outcome.Failure>().map { it.failure },
        )
    }

    private suspend fun call(
        request: ForceRequest,
        worker: WorkerId,
        targets: IntArray,
    ): Outcome {
        val address = request.addresses[worker] ?: return failure(worker, "endereço do worker desconhecido")
        return try {
            val response =
                stubs
                    .stubFor(worker, address)
                    .withDeadlineAfter(deadline.toMillis(), TimeUnit.MILLISECONDS)
                    .computeForces(CoordinatorProtoMapper.toComputeRequest(request, targets))
            Outcome.Success(CoordinatorProtoMapper.toWorkerForces(worker, response))
        } catch (e: StatusException) {
            failure(worker, "falha em ComputeForces: ${e.status.code}")
        } catch (e: IllegalArgumentException) {
            failure(worker, e.message ?: "resposta inválida")
        }
    }

    private fun failure(
        worker: WorkerId,
        reason: String,
    ) = Outcome.Failure(WorkerFailure(worker, reason))

    private sealed interface Outcome {
        class Success(
            val forces: WorkerForces,
        ) : Outcome

        class Failure(
            val failure: WorkerFailure,
        ) : Outcome
    }
}
