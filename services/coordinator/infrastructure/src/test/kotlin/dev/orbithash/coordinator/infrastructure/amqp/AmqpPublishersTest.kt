package dev.orbithash.coordinator.infrastructure.amqp

import dev.orbithash.contracts.v1.DomainEvent
import dev.orbithash.contracts.v1.StateFrame
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.time.FixedTimeSource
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

class AmqpPublishersTest {
    private val template = mockk<RabbitTemplate>(relaxed = true)
    private val publicador = AmqpPublisher(template)

    @Test
    fun `deve publicar o evento no exchange de eventos com a routing key e as propriedades do contrato`() {
        val mensagem = slot<Message>()
        every { template.send(any<String>(), any<String>(), capture(mensagem)) } returns Unit

        AmqpEventPublisher(
            publicador,
            FixedTimeSource(5_000),
        ).publish(CoordinatorEvent.ScenarioLoaded(3, ScenarioId("figura-oito"), 3))

        verify { template.send("orbithash.events", "universe.scenario-loaded", any()) }
        val propriedades = mensagem.captured.messageProperties
        assertEquals("application/x-protobuf", propriedades.contentType)
        assertEquals("orbithash.v1.DomainEvent", propriedades.type)
        assertEquals(MessageDeliveryMode.NON_PERSISTENT, propriedades.deliveryMode)
        val evento = DomainEvent.parseFrom(mensagem.captured.body)
        assertEquals(propriedades.messageId, evento.eventId)
        assertEquals(5_000, evento.occurredAtMs)
    }

    @Test
    fun `deve publicar o quadro no exchange fanout de estado`() {
        val mensagem = slot<Message>()
        every { template.send(any<String>(), any<String>(), capture(mensagem)) } returns Unit

        publicador.publish(RabbitNames.STATE_EXCHANGE, "", StateFrame.newBuilder().setTick(9).build())

        verify { template.send("orbithash.state", "", any()) }
        assertEquals(9, StateFrame.parseFrom(mensagem.captured.body).tick)
    }

    @Test
    fun `deve engolir a falha sem lançar exceção quando o broker está fora do ar`() {
        every { template.send(any<String>(), any<String>(), any<Message>()) } throws
            AmqpConnectException(ConnectException("recusado"))

        publicador.publish(RabbitNames.STATE_EXCHANGE, "", StateFrame.getDefaultInstance())
        publicador.publish(RabbitNames.STATE_EXCHANGE, "", StateFrame.getDefaultInstance())

        verify(exactly = 2) { template.send(any<String>(), any<String>(), any<Message>()) }
    }
}
