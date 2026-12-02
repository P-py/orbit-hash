package dev.orbithash.coordinator.infrastructure.amqp

import com.google.protobuf.InvalidProtocolBufferException
import com.rabbitmq.client.Channel
import com.rabbitmq.client.ShutdownSignalException
import dev.orbithash.coordinator.application.command.ReceiveCommandUseCase
import dev.orbithash.coordinator.domain.command.UserCommand
import org.slf4j.LoggerFactory
import org.springframework.amqp.core.Message
import org.springframework.amqp.rabbit.annotation.RabbitListener
import java.io.IOException
import dev.orbithash.contracts.v1.UserCommand as ProtoUserCommand

/**
 * Consome a fila `orbithash.commands.coordinator` com *ack* manual (prefetch 50).
 *
 * Um comando válido vai para o sequenciador **sem** *ack*: a confirmação é feita pelo laço de ticks
 * depois de aplicá-lo (`docs/04` §6). Uma mensagem que não vira comando é rejeitada sem reenfileirar e
 * cai na fila de mensagens mortas (`orbithash.dead-letters`).
 */
internal class CommandListener(
    private val receive: ReceiveCommandUseCase,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** Trata uma mensagem da fila de comandos. */
    @RabbitListener(id = LISTENER_ID, queues = [RabbitNames.COMMANDS_QUEUE], ackMode = "MANUAL", autoStartup = "false")
    fun onCommand(
        message: Message,
        channel: Channel,
    ) {
        val tag = message.messageProperties.deliveryTag
        val command =
            try {
                CommandProtoMapper.toDomain(ProtoUserCommand.parseFrom(message.body))
            } catch (e: InvalidProtocolBufferException) {
                return reject(channel, tag, "não é um UserCommand: ${e.message}")
            } catch (e: InvalidCommandException) {
                return reject(channel, tag, e.message)
            }
        receive.execute(command) { ack(channel, tag, command) }
    }

    private fun reject(
        channel: Channel,
        tag: Long,
        reason: String,
    ) {
        log.warn("Comando inválido enviado para a fila de mensagens mortas: {}", reason)
        channel.basicReject(tag, false)
    }

    private fun ack(
        channel: Channel,
        tag: Long,
        command: UserCommand,
    ) {
        try {
            channel.basicAck(tag, false)
        } catch (e: IOException) {
            log.warn("Falha no ack do comando {}; o RabbitMQ pode entregá-lo de novo: {}", command.commandId, e.message)
        } catch (e: ShutdownSignalException) {
            log.warn("Canal fechado antes do ack do comando {}; o RabbitMQ vai entregá-lo de novo", command.commandId)
        }
    }

    /** Identificação do consumidor no registro do Spring AMQP. */
    companion object {
        /**
         * Id do contêiner do consumidor. Ele não parte sozinho: o laço de ticks o liga depois de preparar o
         * universo, para que os comandos que esperaram na fila recebam `seq` depois do último checkpoint.
         */
        const val LISTENER_ID = "comandos"
    }
}
