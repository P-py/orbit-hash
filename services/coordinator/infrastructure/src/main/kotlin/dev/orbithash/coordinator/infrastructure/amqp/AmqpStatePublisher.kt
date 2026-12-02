package dev.orbithash.coordinator.infrastructure.amqp

import dev.orbithash.coordinator.application.port.StateFrame
import dev.orbithash.coordinator.application.port.StatePublisherPort

/** Difunde os quadros de estado no exchange fanout `orbithash.state`: cada consumidor tem a sua fila. */
internal class AmqpStatePublisher(
    private val publisher: AmqpPublisher,
) : StatePublisherPort {
    override fun publish(frame: StateFrame) =
        publisher.publish(RabbitNames.STATE_EXCHANGE, "", MessagingProtoMapper.toProto(frame))
}
