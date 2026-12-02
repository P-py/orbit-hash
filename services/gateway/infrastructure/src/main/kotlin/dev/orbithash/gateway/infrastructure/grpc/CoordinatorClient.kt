package dev.orbithash.gateway.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.ClusterView
import dev.orbithash.contracts.v1.InjectFaultResponse
import dev.orbithash.contracts.v1.UniverseControlGrpc
import dev.orbithash.contracts.v1.UniverseStatus
import dev.orbithash.contracts.v1.injectFaultRequest
import dev.orbithash.contracts.v1.loadScenarioRequest
import java.util.concurrent.TimeUnit

/**
 * Chamadas de controle ao coordenador, com prazo.
 *
 * Usa o stub bloqueante: as rotas REST rodam nas threads do servidor web, sem corrotinas.
 */
internal class CoordinatorClient(
    private val stub: UniverseControlGrpc.UniverseControlBlockingStub,
) {
    /** Situação do universo. */
    fun status(): UniverseStatus = withDeadline().getStatus(Empty.getDefaultInstance())

    /** Visão do cluster. */
    fun clusterView(): ClusterView = withDeadline().getClusterView(Empty.getDefaultInstance())

    /**
     * Troca o universo pelo estado inicial de um cenário.
     *
     * @param bodyCount 0 = padrão do cenário.
     * @param seed 0 = semente padrão do cenário.
     */
    fun loadScenario(
        scenarioId: String,
        bodyCount: Int,
        seed: Long,
    ): UniverseStatus =
        withDeadline().loadScenario(
            loadScenarioRequest {
                this.scenarioId = scenarioId
                this.bodyCount = bodyCount
                this.seed = seed
            },
        )

    /** Pausa o universo. */
    fun pause(): UniverseStatus = withDeadline().pause(Empty.getDefaultInstance())

    /** Retoma o universo pausado. */
    fun resume(): UniverseStatus = withDeadline().resume(Empty.getDefaultInstance())

    /** Define o atraso artificial de um worker (0 a 3000 ms). */
    fun setWorkerDelay(
        workerId: String,
        delayMs: Int,
    ): InjectFaultResponse =
        withDeadline().injectFault(
            injectFaultRequest {
                this.workerId = workerId
                this.delayMs = delayMs
            },
        )

    /** Derruba um worker. */
    fun crashWorker(workerId: String): InjectFaultResponse =
        withDeadline().injectFault(
            injectFaultRequest {
                this.workerId = workerId
                crash = true
            },
        )

    private fun withDeadline() = stub.withDeadlineAfter(CALL_DEADLINE_MILLIS, TimeUnit.MILLISECONDS)

    private companion object {
        /** Maior que o prazo de um tick, porque o coordenador pode estar esperando um worker lento. */
        const val CALL_DEADLINE_MILLIS = 5_000L
    }
}
