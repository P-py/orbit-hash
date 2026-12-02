package dev.orbithash.gateway.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.ClusterView
import dev.orbithash.contracts.v1.UniverseControlGrpc
import dev.orbithash.contracts.v1.UniverseStatus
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

    private fun withDeadline() = stub.withDeadlineAfter(CALL_DEADLINE_MILLIS, TimeUnit.MILLISECONDS)

    private companion object {
        /** Maior que o prazo de um tick, porque o coordenador pode estar esperando um worker lento. */
        const val CALL_DEADLINE_MILLIS = 5_000L
    }
}
