package dev.orbithash.gateway.infrastructure.amqp

import com.google.protobuf.InvalidProtocolBufferException
import dev.orbithash.contracts.v1.DomainEvent
import dev.orbithash.gateway.infrastructure.web.SessionHub
import org.springframework.amqp.AmqpRejectAndDontRequeueException
import org.springframework.amqp.core.Message
import org.springframework.amqp.rabbit.annotation.RabbitListener

/**
 * Recebe todos os eventos (binding `#`) na fila exclusiva deste gateway e os repassa aos navegadores.
 *
 * A fila guarda no máximo 500 eventos: um gateway atrasado perde os mais antigos, não trava o broker.
 */
internal class DomainEventListener(
    private val hub: SessionHub,
    private val mapper: EventJsonMapper,
) {
    /**
     * Converte o evento e o difunde para os navegadores conectados.
     *
     * @throws AmqpRejectAndDontRequeueException se a mensagem não for um `DomainEvent` válido.
     */
    @RabbitListener(queues = ["#{eventQueue.name}"])
    fun onEvent(message: Message) {
        val event =
            try {
                DomainEvent.parseFrom(message.body)
            } catch (e: InvalidProtocolBufferException) {
                throw AmqpRejectAndDontRequeueException("Evento inválido", e)
            }
        if (hub.size() == 0) return
        mapper.toJson(message.messageProperties.receivedRoutingKey.orEmpty(), event)?.let(hub::broadcast)
    }
}
