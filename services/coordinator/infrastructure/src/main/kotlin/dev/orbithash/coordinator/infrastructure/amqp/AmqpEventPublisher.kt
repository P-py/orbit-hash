package dev.orbithash.coordinator.infrastructure.amqp

import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.kernel.time.TimeSource
import org.slf4j.LoggerFactory
import java.util.UUID

/**
 * Publica os eventos de domínio no exchange topic `orbithash.events`, com a routing key de cada tipo.
 *
 * Também registra no log, em nível INFO, os eventos de ciclo de vida do cluster e do universo.
 */
internal class AmqpEventPublisher(
    private val publisher: AmqpPublisher,
    private val time: TimeSource,
) : EventPublisherPort {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun publish(event: CoordinatorEvent) {
        logLifecycle(event)
        val eventId = UUID.randomUUID().toString()
        val (routingKey, message) = MessagingProtoMapper.toProto(event, eventId, time.nowMillis())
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
            is CoordinatorEvent.CommandApplied -> Unit
        }
    }
}
