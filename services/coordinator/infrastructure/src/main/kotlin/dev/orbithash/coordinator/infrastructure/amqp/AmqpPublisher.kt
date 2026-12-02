package dev.orbithash.coordinator.infrastructure.amqp

import com.google.protobuf.MessageLite
import org.slf4j.LoggerFactory
import org.springframework.amqp.AmqpException
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageDeliveryMode
import org.springframework.amqp.core.MessageProperties
import org.springframework.amqp.rabbit.core.RabbitTemplate
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Envio de mensagens protobuf ao RabbitMQ sem nunca lançar exceção.
 *
 * Os publicadores são chamados de dentro do tick. Se o broker cair, uma exceção escaparia com um passo
 * em andamento e travaria o universo; por isso a falha só é registrada no log, uma vez por queda (e de
 * novo quando o envio volta a funcionar), sem inundar o log a cada tick.
 *
 * Os envios são serializados e, com o cache de canais limitado a 1 (`spring.rabbitmq.cache.channel.size`),
 * saem todos pelo mesmo canal. O RabbitMQ só garante a ordem dentro de um canal; com vários canais no
 * cache, o `RabbitTemplate` alterna entre eles e eventos seguidos (como os `command-applied` de seq 6 e 7)
 * chegavam trocados aos gateways.
 */
internal class AmqpPublisher(
    private val template: RabbitTemplate,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val failing = AtomicBoolean(false)

    /**
     * Publica [message] no [exchange].
     *
     * @param messageId identificador da mensagem (`event_id`), quando houver.
     */
    @Synchronized
    fun publish(
        exchange: String,
        routingKey: String,
        message: MessageLite,
        messageId: String? = null,
    ) {
        val properties =
            MessageProperties().apply {
                contentType = CONTENT_TYPE
                type = message.javaClass.simpleName.let { "orbithash.v1.$it" }
                deliveryMode = MessageDeliveryMode.NON_PERSISTENT
                if (messageId != null) this.messageId = messageId
            }
        try {
            template.send(exchange, routingKey, Message(message.toByteArray(), properties))
            if (failing.compareAndSet(true, false)) log.info("Publicação no RabbitMQ restabelecida")
        } catch (e: AmqpException) {
            if (failing.compareAndSet(
                    false,
                    true,
                )
            ) {
                log.warn("Falha ao publicar no RabbitMQ ({}): {}", exchange, e.message)
            }
        }
    }

    private companion object {
        const val CONTENT_TYPE = "application/x-protobuf"
    }
}
