package dev.orbithash.coordinator.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.DeregisterRequest
import dev.orbithash.contracts.v1.HeartbeatRequest
import dev.orbithash.contracts.v1.HeartbeatResponse
import dev.orbithash.contracts.v1.RegisterWorkerRequest
import dev.orbithash.contracts.v1.RegisterWorkerResponse
import dev.orbithash.contracts.v1.WorkerRegistryGrpcKt
import dev.orbithash.contracts.v1.heartbeatResponse
import dev.orbithash.contracts.v1.registerWorkerResponse
import dev.orbithash.coordinator.application.membership.DeregisterWorkerUseCase
import dev.orbithash.coordinator.application.membership.HeartbeatUseCase
import dev.orbithash.coordinator.application.membership.RegisterWorkerUseCase
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.kernel.id.WorkerId
import io.grpc.Status
import io.grpc.StatusException
import org.slf4j.LoggerFactory

/** Servidor gRPC de pertencimento dos workers; traduz e delega aos casos de uso. */
internal class WorkerRegistryGrpcService(
    private val register: RegisterWorkerUseCase,
    private val heartbeat: HeartbeatUseCase,
    private val deregister: DeregisterWorkerUseCase,
) : WorkerRegistryGrpcKt.WorkerRegistryCoroutineImplBase() {
    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * Registra o worker no anel.
     *
     * @throws StatusException com `INVALID_ARGUMENT` se id, host ou porta forem inválidos.
     */
    override suspend fun register(request: RegisterWorkerRequest): RegisterWorkerResponse {
        val (id, address) =
            validated { WorkerId(request.workerId) to WorkerAddress(request.host, request.port) }
        val result = register.execute(id, address, request.incarnation)
        log.info("Worker {} registrado em {}", id, address)
        return registerWorkerResponse {
            accepted = result.accepted
            heartbeatIntervalMs = result.heartbeatIntervalMillis.toInt()
        }
    }

    override suspend fun heartbeat(request: HeartbeatRequest): HeartbeatResponse {
        val id = validated { WorkerId(request.workerId) }
        return heartbeatResponse { known = heartbeat.execute(id, request.incarnation) }
    }

    override suspend fun deregister(request: DeregisterRequest): Empty {
        val id = validated { WorkerId(request.workerId) }
        deregister.execute(id, request.incarnation)
        return Empty.getDefaultInstance()
    }

    private inline fun <T> validated(block: () -> T): T =
        try {
            block()
        } catch (e: IllegalArgumentException) {
            throw StatusException(Status.INVALID_ARGUMENT.withDescription(e.message))
        }
}
