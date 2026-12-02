package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.contracts.v1.ClusterView
import dev.orbithash.contracts.v1.UniverseStatus

/** Situação do universo em JSON. */
internal data class UniverseStatusResponse(
    val universeId: String,
    val scenarioId: String,
    val tick: Long,
    val simTime: Double,
    val bodyCount: Int,
    val state: String,
    val activeWorkers: Int,
) {
    companion object {
        /** Conversão da mensagem gRPC. */
        fun of(status: UniverseStatus) =
            UniverseStatusResponse(
                status.universeId,
                status.scenarioId,
                status.tick,
                status.simTime,
                status.bodyCount,
                status.state.name,
                status.activeWorkers,
            )
    }
}

/** Cartão de um worker em JSON. */
internal data class WorkerResponse(
    val workerId: String,
    val address: String,
    val status: String,
    val assignedBodies: Int,
    val lastComputeMs: Double,
    val artificialDelayMs: Int,
    val colorIndex: Int,
)

/** Nó virtual do anel em JSON. */
internal data class RingPointResponse(
    val workerId: String,
    val angle: Double,
)

/** Visão do cluster em JSON. */
internal data class ClusterResponse(
    val workers: List<WorkerResponse>,
    val ring: List<RingPointResponse>,
    val virtualNodesPerWorker: Int,
) {
    companion object {
        /** Conversão da mensagem gRPC. */
        fun of(view: ClusterView) =
            ClusterResponse(
                workers =
                    view.workersList.map {
                        WorkerResponse(
                            it.workerId,
                            it.address,
                            it.status.name,
                            it.assignedBodies,
                            it.lastComputeMs,
                            it.artificialDelayMs,
                            it.colorIndex,
                        )
                    },
                ring = view.ringList.map { RingPointResponse(it.workerId, it.angle) },
                virtualNodesPerWorker = view.virtualNodesPerWorker,
            )
    }
}

/** Identificação do gateway em JSON. */
internal data class GatewayResponse(
    val gatewayId: String,
    val connectedSessions: Int,
)

/**
 * Erro em JSON.
 *
 * @property error código curto e estável, para o JavaScript decidir o que fazer.
 * @property message texto em português para o usuário.
 */
internal data class ErrorResponse(
    val error: String,
    val message: String,
)
