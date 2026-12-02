package dev.orbithash.detector.infrastructure.amqp

import dev.orbithash.detector.application.PhysicalEventPublisherPort
import dev.orbithash.detector.domain.PhysicalEvent
import dev.orbithash.kernel.time.TimeSource
import org.slf4j.LoggerFactory
import org.springframework.amqp.AmqpException
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageDeliveryMode
import org.springframework.amqp.core.MessageProperties
import org.springframework.amqp.rabbit.core.RabbitTemplate
import java.util.UUID

/**
 * Publica os eventos físicos no exchange `orbithash.events`, um `DomainEvent` por evento.
 *
 * Os eventos são descartáveis (entrega não persistente): se o RabbitMQ falhar, a falha vai uma vez
 * para o log e a análise continua.
 */
internal class AmqpPhysicalEventPublisher(
    private val template: RabbitTemplate,
    private val time: TimeSource,
) : PhysicalEventPublisherPort {
    private val log = LoggerFactory.getLogger(javaClass)
    private var failing = false

    override fun publish(
        tick: Long,
        events: List<PhysicalEvent>,
    ) {
        try {
            events.forEach { send(tick, it) }
            if (failing) log.info("Publicação no RabbitMQ restabelecida")
            failing = false
        } catch (e: AmqpException) {
            if (!failing) log.warn("Falha ao publicar eventos no RabbitMQ: {}", e.message)
            failing = true
        }
    }

    private fun send(
        tick: Long,
        event: PhysicalEvent,
    ) {
        val eventId = UUID.randomUUID().toString()
        val (routingKey, message) = DetectorProtoMapper.toProto(event, tick, eventId, time.nowMillis())
        val properties =
            MessageProperties().apply {
                contentType = CONTENT_TYPE
                type = "orbithash.v1.DomainEvent"
                deliveryMode = MessageDeliveryMode.NON_PERSISTENT
                messageId = eventId
            }
        template.send(RabbitNames.EVENTS_EXCHANGE, routingKey, Message(message.toByteArray(), properties))
    }

    private companion object {
        const val CONTENT_TYPE = "application/x-protobuf"
    }
}
