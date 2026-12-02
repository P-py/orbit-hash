package dev.orbithash.gateway.infrastructure.amqp

import dev.orbithash.contracts.v1.BodyKind
import dev.orbithash.contracts.v1.RunState
import dev.orbithash.contracts.v1.physicsParams
import dev.orbithash.contracts.v1.stateFrame
import dev.orbithash.gateway.application.StalenessMonitor
import dev.orbithash.gateway.infrastructure.web.SessionHub
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.amqp.AmqpRejectAndDontRequeueException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StateFrameListenerTest {
    private val monitor = mockk<StalenessMonitor>(relaxed = true)

    private val quadro =
        stateFrame {
            tick = 42
            simTime = 0.084
            state = RunState.RUNNING
            params = physicsParams { g = 39.47 }
            bodyIds += listOf("sun", "earth")
            kinds += listOf(BodyKind.STAR, BodyKind.PLANET)
            xs += listOf(0.0, 1.0)
            ys += listOf(0.0, -0.5)
            vxs += listOf(0.0, 0.1)
            vys += listOf(0.0, 6.28)
            masses += listOf(1.0, 3e-6)
            radii += listOf(0.08, 0.03)
            ownerColor += listOf(0, 1)
        }

    @Test
    fun `deve preservar arrays, tipos e donos quando converte o quadro protobuf`() {
        val dados = StateFrameMapper.toFrame(quadro)

        assertEquals(42, dados.tick)
        assertEquals("RUNNING", dados.state)
        assertEquals(39.47, dados.g)
        assertEquals(listOf("sun", "earth"), dados.ids)
        assertContentEquals(intArrayOf(1, 2), dados.kinds)
        assertContentEquals(doubleArrayOf(0.0, -0.5), dados.ys)
        assertContentEquals(doubleArrayOf(0.0, 0.1), dados.vxs)
        assertContentEquals(doubleArrayOf(0.0, 6.28), dados.vys)
        assertContentEquals(doubleArrayOf(0.08, 0.03), dados.radii)
        assertContentEquals(intArrayOf(0, 1), dados.owners)
    }

    @Test
    fun `deve difundir o quadro em JSON quando há navegadores conectados`() {
        val hub = mockk<SessionHub>(relaxed = true)
        every { hub.size() } returns 2

        StateFrameListener(hub, monitor).onFrame(quadro.toByteArray())

        verify {
            hub.broadcast(
                match {
                    it.startsWith("{\"type\":\"state\",\"tick\":42,") &&
                        it.contains("\"owner\":[0,1]")
                },
            )
        }
    }

    @Test
    fun `deve pular a codificação quando não há navegadores conectados`() {
        val hub = mockk<SessionHub>(relaxed = true)
        every { hub.size() } returns 0

        StateFrameListener(hub, monitor).onFrame(quadro.toByteArray())

        verify(exactly = 0) { hub.broadcast(any()) }
    }

    @Test
    fun `deve rejeitar sem reenfileirar quando a mensagem não é um quadro válido`() {
        assertFailsWith<AmqpRejectAndDontRequeueException> {
            StateFrameListener(mockk(relaxed = true), monitor).onFrame(byteArrayOf(0x0A, 0x7F))
        }
    }
}
