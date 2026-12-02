package dev.orbithash.gateway.infrastructure.amqp

import dev.orbithash.contracts.v1.BodyKind
import dev.orbithash.contracts.v1.UserCommand
import dev.orbithash.gateway.application.command.ClientCommand
import dev.orbithash.gateway.application.command.QueuedCommand
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.springframework.amqp.AmqpConnectException
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageDeliveryMode
import org.springframework.amqp.rabbit.core.RabbitTemplate
import java.net.ConnectException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AmqpCommandPublisherTest {
    private val template = mockk<RabbitTemplate>(relaxed = true)
    private val publicador = AmqpCommandPublisher(template)

    @Test
    fun `deve publicar o comando persistente com message_id e tipo quando o broker aceita`() {
        val mensagem = slot<Message>()
        every { template.send("orbithash.commands", "command", capture(mensagem)) } returns Unit

        val aceito = publicador.publish(comando(ClientCommand.Remove("u-17")))

        assertTrue(aceito)
        val propriedades = mensagem.captured.messageProperties
        assertEquals(MessageDeliveryMode.PERSISTENT, propriedades.deliveryMode)
        assertEquals("cmd-1", propriedades.messageId)
        assertEquals("orbithash.v1.UserCommand", propriedades.type)
        assertEquals("application/x-protobuf", propriedades.contentType)
        assertEquals("u-17", UserCommand.parseFrom(mensagem.captured.body).remove.bodyId)
    }

    @Test
    fun `deve devolver falso sem lançar exceção quando o broker está fora do ar`() {
        every { template.send(any<String>(), any<String>(), any<Message>()) } throws
            AmqpConnectException(ConnectException("conexão recusada"))

        val aceito = publicador.publish(comando(ClientCommand.Remove("u-17")))

        assertFalse(aceito)
        verify(exactly = 1) { template.send(any<String>(), any<String>(), any<Message>()) }
    }

    @Test
    fun `deve preencher cabeçalho e payload de cada tipo quando converte o comando para protobuf`() {
        val criar = CommandProtoMapper.toProto(comando(ClientCommand.Spawn("BLACK_HOLE", 5.0, 1.0, 2.0, 3.0, 4.0)))
        val empurrar = CommandProtoMapper.toProto(comando(ClientCommand.Impulse("ast-0042", 0.3, -0.1)))

        assertEquals("cmd-1", criar.commandId)
        assertEquals("Ana", criar.issuedBy)
        assertEquals("gateway-1", criar.gatewayId)
        assertEquals(1_700_000_000_000, criar.issuedAtMs)
        assertEquals(BodyKind.BLACK_HOLE, criar.spawn.kind)
        assertEquals(5.0, criar.spawn.mass)
        assertEquals(
            listOf(1.0, 2.0, 3.0, 4.0),
            with(criar.spawn) { listOf(position.x, position.y, velocity.x, velocity.y) },
        )
        assertEquals(UserCommand.PayloadCase.IMPULSE, empurrar.payloadCase)
        assertEquals("ast-0042", empurrar.impulse.bodyId)
        assertEquals(0.3 to -0.1, empurrar.impulse.deltaV.x to empurrar.impulse.deltaV.y)
    }

    private fun comando(conteudo: ClientCommand) =
        QueuedCommand("cmd-1", "Ana", "gateway-1", 1_700_000_000_000, conteudo)
}
