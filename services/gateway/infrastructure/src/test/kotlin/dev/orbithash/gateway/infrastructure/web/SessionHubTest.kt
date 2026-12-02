package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.gateway.application.StalenessMonitor
import dev.orbithash.kernel.time.FixedTimeSource
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import tools.jackson.databind.json.JsonMapper
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionHubTest {
    private val hub = SessionHub()

    @Test
    fun `deve enviar o quadro a todas as sessões abertas quando difunde`() {
        val a = sessao("a")
        val b = sessao("b")
        hub.add(a)
        hub.add(b)

        hub.broadcast("{\"type\":\"state\"}")

        verify { a.sendMessage(TextMessage("{\"type\":\"state\"}")) }
        verify { b.sendMessage(TextMessage("{\"type\":\"state\"}")) }
        assertEquals(2, hub.size())
    }

    @Test
    fun `deve descartar a sessão quando ela está fechada ou o envio falha`() {
        val fechada = sessao("fechada", aberta = false)
        val comFalha = sessao("falha")
        every { comFalha.sendMessage(any()) } throws IOException("conexão perdida")
        hub.add(fechada)
        hub.add(comFalha)

        hub.broadcast("x")

        assertEquals(0, hub.size())
    }

    @Test
    fun `deve saudar o navegador e registrá-lo quando a conexão abre e removê-lo quando fecha`() {
        val sessao = sessao("s1")
        val json = JsonMapper()
        val handler =
            GatewayWebSocketHandler(
                hub,
                "gateway-1",
                ClientMessageParser(json),
                mockk(relaxed = true),
                json,
                StalenessMonitor(FixedTimeSource()),
            )

        handler.afterConnectionEstablished(sessao)
        val conectadas = hub.size()
        handler.afterConnectionClosed(sessao, CloseStatus.NORMAL)

        verify {
            sessao.sendMessage(
                TextMessage("{\"type\":\"welcome\",\"gatewayId\":\"gateway-1\",\"sessionId\":\"s1\"}"),
            )
        }
        assertEquals(1, conectadas)
        assertEquals(0, hub.size())
    }

    private fun sessao(
        id: String,
        aberta: Boolean = true,
    ): WebSocketSession =
        mockk(relaxed = true) {
            every { this@mockk.id } returns id
            every { isOpen } returns aberta
        }
}
