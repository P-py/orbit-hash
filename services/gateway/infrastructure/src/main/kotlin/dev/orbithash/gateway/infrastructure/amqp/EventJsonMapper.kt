package dev.orbithash.gateway.infrastructure.amqp

import dev.orbithash.contracts.v1.DomainEvent
import dev.orbithash.contracts.v1.DomainEvent.PayloadCase
import dev.orbithash.gateway.infrastructure.web.ClusterResponse
import tools.jackson.databind.json.JsonMapper

/**
 * Converte os eventos do exchange `orbithash.events` nas mensagens JSON dos navegadores (`docs/04` §7.2).
 *
 * `cluster.view` vira `{"type":"cluster",…}`, `metrics.tick` vira `{"type":"metrics",…}` e os demais
 * eventos de domínio viram `{"type":"event","key":…,"tick":…,"data":{…}}`. Os eventos de benchmark ainda
 * não são repassados (fase 10): para eles o resultado é `null`.
 */
internal class EventJsonMapper(
    private val json: JsonMapper,
) {
    /**
     * Converte um evento recebido com a [routingKey] dada.
     *
     * @return o JSON para os navegadores, ou `null` se o evento não é repassado.
     */
    fun toJson(
        routingKey: String,
        event: DomainEvent,
    ): String? {
        val message =
            when (event.payloadCase) {
                PayloadCase.CLUSTER_VIEW -> cluster(event)
                PayloadCase.METRICS -> metrics(event)
                else -> {
                    val data = data(event) ?: return null
                    linkedMapOf("type" to "event", "key" to routingKey, "tick" to event.tick, "data" to data)
                }
            }
        return json.writeValueAsString(message)
    }

    private fun cluster(event: DomainEvent): Map<String, Any> {
        val view = ClusterResponse.of(event.clusterView)
        return linkedMapOf(
            "type" to "cluster",
            "workers" to view.workers,
            "ring" to view.ring,
            "virtualNodesPerWorker" to view.virtualNodesPerWorker,
        )
    }

    private fun metrics(event: DomainEvent): Map<String, Any> =
        with(event.metrics) {
            linkedMapOf(
                "type" to "metrics",
                "ticksPerSecond" to ticksPerSecond,
                "avgTickMs" to avgTickMs,
                "avgOverheadMs" to avgOverheadMs,
                "computeMsByWorker" to computeMsByWorkerMap,
            )
        }

    private fun data(event: DomainEvent): Map<String, Any>? =
        when (event.payloadCase) {
            PayloadCase.COMMAND_APPLIED ->
                with(event.commandApplied) {
                    linkedMapOf(
                        "seq" to seq,
                        "commandId" to commandId,
                        "issuedBy" to issuedBy,
                        "accepted" to accepted,
                        "reason" to reason,
                        "summary" to summary,
                    )
                }
            PayloadCase.COLLISION ->
                with(event.collision) {
                    linkedMapOf(
                        "bodyA" to bodyA,
                        "bodyB" to bodyB,
                        "x" to position.x,
                        "y" to position.y,
                        "relativeSpeed" to relativeSpeed,
                    )
                }
            PayloadCase.ESCAPED ->
                linkedMapOf("bodyId" to event.escaped.bodyId, "specificEnergy" to event.escaped.specificEnergy)
            PayloadCase.ORBIT ->
                with(event.orbit) { linkedMapOf("bodyId" to bodyId, "orbitNumber" to orbitNumber, "period" to period) }
            PayloadCase.RESTORED ->
                linkedMapOf("restoredTick" to event.restored.restoredTick, "lostTicks" to event.restored.lostTicks)
            PayloadCase.CHECKPOINT_SAVED -> linkedMapOf("checkpointId" to event.checkpointSaved.checkpointId)
            PayloadCase.SCENARIO_LOADED ->
                linkedMapOf(
                    "scenarioId" to event.scenarioLoaded.scenarioId,
                    "bodyCount" to event.scenarioLoaded.bodyCount,
                )
            PayloadCase.WORKER_JOINED ->
                linkedMapOf("workerId" to event.workerJoined.workerId, "address" to event.workerJoined.address)
            PayloadCase.WORKER_LEFT ->
                linkedMapOf("workerId" to event.workerLeft.workerId, "reason" to event.workerLeft.reason)
            PayloadCase.REBALANCED ->
                with(event.rebalanced) {
                    linkedMapOf("moved" to moved, "total" to total, "movedIfModulo" to movedIfModulo, "cause" to cause)
                }
            else -> null
        }
}
