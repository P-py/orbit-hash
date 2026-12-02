package dev.orbithash.worker.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.ComputeForcesRequest
import dev.orbithash.contracts.v1.ComputeForcesResponse
import dev.orbithash.contracts.v1.ForceCalculatorGrpcKt
import dev.orbithash.contracts.v1.SetArtificialDelayRequest
import dev.orbithash.worker.application.ChaosSettings
import dev.orbithash.worker.application.ComputeForcesUseCase
import dev.orbithash.worker.infrastructure.runtime.ProcessTerminator
import dev.orbithash.worker.infrastructure.runtime.WorkerIdentity
import io.grpc.Status
import io.grpc.StatusException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory

/**
 * Servidor gRPC do cálculo de forças.
 *
 * O cálculo é pesado em CPU e roda em `Dispatchers.Default`, fora das threads de I/O do gRPC.
 */
internal class ForceCalculatorGrpcService(
    private val computeForces: ComputeForcesUseCase,
    private val chaos: ChaosSettings,
    private val identity: WorkerIdentity,
    private val terminator: ProcessTerminator,
) : ForceCalculatorGrpcKt.ForceCalculatorCoroutineImplBase() {
    private val log = LoggerFactory.getLogger(javaClass)

    override suspend fun computeForces(request: ComputeForcesRequest): ComputeForcesResponse {
        val task =
            try {
                WorkerProtoMapper.toTask(request)
            } catch (e: IllegalArgumentException) {
                throw StatusException(Status.INVALID_ARGUMENT.withDescription(e.message))
            }
        val output = withContext(Dispatchers.Default) { computeForces.execute(task) }
        return WorkerProtoMapper.toResponse(request, identity.workerId, output)
    }

    /**
     * Define o atraso artificial aplicado antes de cada cálculo (injeção de lentidão).
     *
     * @throws StatusException com `INVALID_ARGUMENT` se o atraso estiver fora de `0..3000` ms.
     */
    override suspend fun setArtificialDelay(request: SetArtificialDelayRequest): Empty {
        try {
            chaos.setDelay(request.delayMs)
        } catch (e: IllegalArgumentException) {
            throw StatusException(Status.INVALID_ARGUMENT.withDescription(e.message))
        }
        log.info("Atraso artificial definido em {} ms", request.delayMs)
        return Empty.getDefaultInstance()
    }

    /** Responde e encerra o processo logo depois, sem desligamento limpo. */
    override suspend fun crash(request: Empty): Empty {
        log.warn("Queda injetada: o worker {} vai encerrar em {} ms", identity.workerId, CRASH_DELAY_MILLIS)
        terminator.haltAfter(CRASH_DELAY_MILLIS)
        return Empty.getDefaultInstance()
    }

    private companion object {
        const val CRASH_DELAY_MILLIS = 100L
    }
}
