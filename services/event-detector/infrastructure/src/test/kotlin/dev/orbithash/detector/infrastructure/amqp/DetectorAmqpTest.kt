package dev.orbithash.detector.infrastructure.amqp

import dev.orbithash.contracts.v1.DomainEvent
import dev.orbithash.contracts.v1.physicsParams
import dev.orbithash.contracts.v1.stateFrame
import dev.orbithash.detector.application.AnalyzeFrameUseCase
import dev.orbithash.detector.domain.FrameData
import dev.orbithash.detector.domain.PhysicalEvent
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.time.FixedTimeSource
import dev.orbithash.physics.Vector2
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.springframework.amqp.AmqpConnectException
import org.springframework.amqp.AmqpRejectAndDontRequeueException
import org.springframework.amqp.core.Message
import org.springframework.amqp.rabbit.core.RabbitTemplate
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DetectorAmqpTest {
    private val quadro =
        stateFrame {
            tick = 42
            simTime = 0.084
            params =
                physicsParams {
                    g = 39.47
                    escapeRadius = 60.0
                }
            bodyIds += listOf("sun", "earth")
            xs += listOf(0.0, 1.0)
            ys += listOf(0.0, -0.5)
            vxs += listOf(0.0, 0.1)
            vys += listOf(0.0, 6.28)
            masses += listOf(1.0, 3e-6)
            radii += listOf(0.08, 0.03)
        }

    @Test
    fun `deve converter o quadro com G, raio de escape e arrays na mesma ordem`() {
        val dados = DetectorProtoMapper.toFrame(quadro)

        assertEquals(42, dados.tick)
        assertEquals(39.47, dados.g)
        assertEquals(60.0, dados.escapeRadius)
        assertEquals(listOf(BodyId("sun"), BodyId("earth")), dados.ids)
        assertContentEquals(doubleArrayOf(0.0, -0.5), dados.ys)
        assertContentEquals(doubleArrayOf(0.0, 6.28), dados.vys)
        assertContentEquals(doubleArrayOf(0.08, 0.03), dados.radii)
    }

    @Test
    fun `deve montar o envelope com a routing key e o conteúdo de cada evento`() {
        val (colisao, msgColisao) =
            DetectorProtoMapper.toProto(
                PhysicalEvent.Collision(BodyId("a"), BodyId("b"), Vector2(1.0, 2.0), 3.5),
                7,
                "e1",
                99,
            )
        val (escape, msgEscape) = DetectorProtoMapper.toProto(PhysicalEvent.Escape(BodyId("c"), 0.4), 7, "e2", 99)
        val (orbita, msgOrbita) =
            DetectorProtoMapper.toProto(
                PhysicalEvent.OrbitCompleted(BodyId("d"), 3, 0.24),
                7,
                "e3",
                99,
            )

        assertEquals(listOf("universe.collision", "universe.escape", "universe.orbit"), listOf(colisao, escape, orbita))
        assertEquals("e1", msgColisao.eventId)
        assertEquals(7, msgColisao.tick)
        assertEquals(99, msgColisao.occurredAtMs)
        assertEquals(2.0, msgColisao.collision.position.y)
        assertEquals(3.5, msgColisao.collision.relativeSpeed)
        assertEquals(0.4, msgEscape.escaped.specificEnergy)
        assertEquals(3, msgOrbita.orbit.orbitNumber)
        assertEquals(0.24, msgOrbita.orbit.period)
    }

    @Test
    fun `deve analisar o quadro recebido e rejeitar sem reenfileirar mensagens inválidas ou inconsistentes`() {
        val analisar = mockk<AnalyzeFrameUseCase>(relaxed = true)
        val recebido = slot<FrameData>()
        every { analisar.execute(capture(recebido)) } returns emptyList()
        val listener = StateFrameListener(analisar)

        listener.onFrame(quadro.toByteArray())

        assertEquals(42, recebido.captured.tick)
        assertFailsWith<AmqpRejectAndDontRequeueException> { listener.onFrame(byteArrayOf(0x0A, 0x7F)) }
        assertFailsWith<AmqpRejectAndDontRequeueException> {
            listener.onFrame(
                quadro
                    .toBuilder()
                    .addXs(9.0)
                    .build()
                    .toByteArray(),
            )
        }
    }

    @Test
    fun `deve publicar cada evento no exchange de eventos e seguir quando o RabbitMQ falha`() {
        val template = mockk<RabbitTemplate>()
        val enviadas = mutableListOf<Pair<String, Message>>()
        every { template.send("orbithash.events", any(), any<Message>()) } answers
            { enviadas += secondArg<String>() to thirdArg<Message>() }
        val publicador = AmqpPhysicalEventPublisher(template, FixedTimeSource(5))

        publicador.publish(
            8,
            listOf(PhysicalEvent.Escape(BodyId("c"), 0.4), PhysicalEvent.OrbitCompleted(BodyId("d"), 1, 2.0)),
        )
        every { template.send(any(), any(), any<Message>()) } throws
            AmqpConnectException(RuntimeException("fora"))
        publicador.publish(9, listOf(PhysicalEvent.Escape(BodyId("e"), 0.1)))

        assertEquals(listOf("universe.escape", "universe.orbit"), enviadas.map { it.first })
        val evento = DomainEvent.parseFrom(enviadas.first().second.body)
        assertEquals(
            enviadas
                .first()
                .second.messageProperties.messageId,
            evento.eventId,
        )
        assertEquals(5, evento.occurredAtMs)
        verify(exactly = 3) { template.send(any(), any(), any<Message>()) }
    }
}
