package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.contracts.v1.ClusterView
import dev.orbithash.contracts.v1.InjectFaultResponse
import dev.orbithash.contracts.v1.ScenarioSummary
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

/** Cenário do catálogo em JSON. */
internal data class ScenarioResponse(
    val id: String,
    val name: String,
    val description: String,
    val defaultBodyCount: Int,
    val acceptsBodyCount: Boolean,
) {
    companion object {
        /** Conversão da mensagem gRPC. */
        fun of(summary: ScenarioSummary) =
            ScenarioResponse(
                summary.id,
                summary.name,
                summary.description,
                summary.defaultBodyCount,
                summary.acceptsBodyCount,
            )
    }
}

/**
 * Pedido de carga de cenário em JSON.
 *
 * @property bodyCount ausente = padrão do cenário.
 * @property seed ausente = semente padrão do cenário.
 */
internal data class LoadScenarioBody(
    val scenarioId: String,
    val bodyCount: Int? = null,
    val seed: Long? = null,
)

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

/** Pedido de atraso artificial em JSON; `delayMs` nulo é recusado pelo controlador. */
internal data class DelayBody(
    val delayMs: Int? = null,
)

/**
 * Resultado de uma injeção de falha em JSON.
 *
 * @property message texto em português para a interface, também quando nada foi aplicado.
 */
internal data class FaultResponse(
    val applied: Boolean,
    val message: String,
) {
    companion object {
        /** Conversão da mensagem gRPC. */
        fun of(response: InjectFaultResponse) = FaultResponse(response.applied, response.message)
    }
}
