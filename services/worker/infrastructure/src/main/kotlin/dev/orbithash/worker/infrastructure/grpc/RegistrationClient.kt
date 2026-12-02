package dev.orbithash.worker.infrastructure.grpc

import dev.orbithash.contracts.v1.WorkerRegistryGrpcKt
import dev.orbithash.contracts.v1.deregisterRequest
import dev.orbithash.contracts.v1.heartbeatRequest
import dev.orbithash.contracts.v1.registerWorkerRequest
import dev.orbithash.worker.application.RegistrationAction
import dev.orbithash.worker.application.RegistrationPolicy
import dev.orbithash.worker.infrastructure.runtime.WorkerIdentity
import io.grpc.StatusException
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory
import java.util.concurrent.TimeUnit

/**
 * Executa os passos de registro e heartbeat decididos pela [RegistrationPolicy].
 *
 * @property onDropped chamado quando o coordenador deixa de conhecer o worker, antes do novo registro.
 */
internal class RegistrationClient(
    private val stub: WorkerRegistryGrpcKt.WorkerRegistryCoroutineStub,
    private val identity: WorkerIdentity,
    private val policy: RegistrationPolicy = RegistrationPolicy(),
    private val onDropped: () -> Unit = {},
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** Indica se o worker está registrado. */
    val isRegistered: Boolean get() = policy.isRegistered

    /** Espera e executa o próximo passo; falhas de rede só alimentam a política. */
    suspend fun step() {
        val next = policy.next()
        delay(next.delayMillis)
        try {
            when (next.action) {
                RegistrationAction.REGISTER -> register()
                RegistrationAction.HEARTBEAT -> heartbeat()
            }
        } catch (e: StatusException) {
            policy.onFailure()
            log.warn("Falha ao falar com o coordenador ({}): {}", next.action, e.status.code)
        }
    }

    /** Avisa o coordenador de um desligamento limpo, se o worker estiver registrado. */
    suspend fun deregister() {
        if (!policy.isRegistered) return
        try {
            withDeadline().deregister(
                deregisterRequest {
                    workerId = identity.workerId
                    incarnation = identity.incarnation
                },
            )
            log.info("Worker {} saiu do cluster", identity.workerId)
        } catch (e: StatusException) {
            log.warn("Não foi possível avisar a saída ao coordenador: {}", e.status.code)
        }
    }

    private suspend fun register() {
        val response =
            withDeadline().register(
                registerWorkerRequest {
                    workerId = identity.workerId
                    host = identity.advertisedHost
                    port = identity.port
                    incarnation = identity.incarnation
                    cpuCores = Runtime.getRuntime().availableProcessors()
                },
            )
        if (response.accepted) {
            policy.onRegistered(response.heartbeatIntervalMs.toLong())
            log.info("Worker {} registrado em {}:{}", identity.workerId, identity.advertisedHost, identity.port)
        } else {
            policy.onFailure()
        }
    }

    private suspend fun heartbeat() {
        val response =
            withDeadline().heartbeat(
                heartbeatRequest {
                    workerId = identity.workerId
                    incarnation = identity.incarnation
                },
            )
        if (policy.onHeartbeat(response.known)) onDropped()
        if (!response.known) log.warn("O coordenador não conhece o worker {}; registrando de novo", identity.workerId)
    }

    private fun withDeadline() = stub.withDeadlineAfter(CALL_DEADLINE_MILLIS, TimeUnit.MILLISECONDS)

    private companion object {
        const val CALL_DEADLINE_MILLIS = 2_000L
    }
}
