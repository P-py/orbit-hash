package dev.orbithash.coordinator.infrastructure.amqp

import dev.orbithash.contracts.v1.DomainEvent
import dev.orbithash.coordinator.application.control.ClusterView
import dev.orbithash.coordinator.application.metrics.TickMetrics
import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.application.port.TelemetryPort
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.kernel.time.TimeSource
import org.slf4j.LoggerFactory
import java.util.UUID

/**
 * Publica os eventos de domínio e a telemetria do cluster no exchange topic `orbithash.events`, com a
 * routing key de cada tipo.
 *
 * Também registra no log, em nível INFO, os eventos de ciclo de vida do cluster e do universo.
 */
internal class AmqpEventPublisher(
    private val publisher: AmqpPublisher,
    private val time: TimeSource,
) : EventPublisherPort,
    TelemetryPort {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun publish(event: CoordinatorEvent) {
        logLifecycle(event)
        send { MessagingProtoMapper.toProto(event, it, time.nowMillis()) }
    }

    override fun publishMetrics(
        tick: Long,
        metrics: TickMetrics,
    ) = send { MessagingProtoMapper.toProto(metrics, tick, it, time.nowMillis()) }

    override fun publishClusterView(
        tick: Long,
        view: ClusterView,
    ) = send { MessagingProtoMapper.toProto(view, tick, it, time.nowMillis()) }

    private fun send(build: (eventId: String) -> Pair<String, DomainEvent>) {
        val eventId = UUID.randomUUID().toString()
        val (routingKey, message) = build(eventId)
        publisher.publish(RabbitNames.EVENTS_EXCHANGE, routingKey, message, eventId)
    }

    private fun logLifecycle(event: CoordinatorEvent) {
        when (event) {
            is CoordinatorEvent.WorkerJoined ->
                log.info(
                    "Worker {} entrou no anel ({})",
                    event.member.id,
                    event.member.address,
                )
            is CoordinatorEvent.WorkerLeft ->
                log.info(
                    "Worker {} saiu do anel: {}",
                    event.departure.member.id,
                    event.departure.reason,
                )
            is CoordinatorEvent.RingRebalanced ->
                log.info(
                    "Anel rebalanceado ({}): {} de {} corpos mudaram de dono (com módulo seriam {})",
                    event.cause,
                    event.stats.moved,
                    event.stats.total,
                    event.stats.movedIfModulo,
                )
            is CoordinatorEvent.ScenarioLoaded ->
                log.info(
                    "Cenário {} carregado com {} corpos",
                    event.scenarioId,
                    event.bodyCount,
                )
            is CoordinatorEvent.UniverseRestored -> log.info("Universo restaurado do tick {}", event.tick)
            is CoordinatorEvent.CheckpointSaved ->
                log.debug(
                    "Checkpoint {} do tick {} gravado",
                    event.checkpointId,
                    event.tick,
                )
            is CoordinatorEvent.CommandApplied -> Unit
        }
    }
}
