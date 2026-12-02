package dev.orbithash.gateway.infrastructure.amqp

import dev.orbithash.gateway.application.command.CommandPublisherPort
import dev.orbithash.gateway.application.command.QueuedCommand
import org.slf4j.LoggerFactory
import org.springframework.amqp.AmqpException
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageDeliveryMode
import org.springframework.amqp.core.MessageProperties
import org.springframework.amqp.rabbit.core.RabbitTemplate

/**
 * Publica os comandos no exchange `orbithash.commands` como mensagens persistentes, para que esperem na
 * fila se o coordenador estiver fora do ar.
 *
 * Os envios são serializados e, com o cache de canais limitado a 1 (`spring.rabbitmq.cache.channel.size`),
 * saem pelo mesmo canal: o RabbitMQ só garante a ordem dentro de um canal, e dois comandos seguidos do
 * mesmo usuário não podem trocar de lugar na fila.
 */
internal class AmqpCommandPublisher(
    private val template: RabbitTemplate,
) : CommandPublisherPort {
    private val log = LoggerFactory.getLogger(javaClass)

    @Synchronized
    override fun publish(command: QueuedCommand): Boolean {
        val properties =
            MessageProperties().apply {
                contentType = CONTENT_TYPE
                type = MESSAGE_TYPE
                deliveryMode = MessageDeliveryMode.PERSISTENT
                messageId = command.commandId
            }
        val body = CommandProtoMapper.toProto(command).toByteArray()
        return try {
            template.send(RabbitNames.COMMANDS_EXCHANGE, RabbitNames.COMMAND_ROUTING_KEY, Message(body, properties))
            true
        } catch (e: AmqpException) {
            log.warn("Falha ao publicar o comando {} de {}: {}", command.commandId, command.issuedBy, e.message)
            false
        }
    }

    private companion object {
        const val CONTENT_TYPE = "application/x-protobuf"
        const val MESSAGE_TYPE = "orbithash.v1.UserCommand"
    }
}
