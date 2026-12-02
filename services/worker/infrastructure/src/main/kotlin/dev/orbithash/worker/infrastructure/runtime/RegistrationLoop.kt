package dev.orbithash.worker.infrastructure.runtime

import dev.orbithash.worker.infrastructure.grpc.RegistrationClient
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.springframework.context.SmartLifecycle

/**
 * Laço de pertencimento do worker: registra, envia heartbeats e, no desligamento limpo, avisa a saída.
 *
 * Começa depois do servidor gRPC (fase de ciclo de vida maior), para o coordenador já poder chamar o
 * worker quando o registro for aceito.
 */
internal class RegistrationLoop(
    private val client: RegistrationClient,
) : SmartLifecycle {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineName("registro-worker"))

    @Volatile
    private var loop: Job? = null

    override fun start() {
        loop =
            scope.launch {
                while (isActive) client.step()
            }
    }

    override fun stop(callback: Runnable) {
        scope
            .launch {
                loop?.cancelAndJoin()
                withTimeoutOrNull(DEREGISTER_TIMEOUT_MILLIS) { client.deregister() }
            }.invokeOnCompletion {
                scope.cancel()
                callback.run()
            }
    }

    override fun stop() = stop {}

    override fun isRunning(): Boolean = loop?.isActive == true

    override fun getPhase(): Int = Int.MAX_VALUE - 1

    private companion object {
        const val DEREGISTER_TIMEOUT_MILLIS = 2_000L
    }
}
