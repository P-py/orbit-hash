package dev.orbithash.gateway.infrastructure.web

import dev.orbithash.gateway.application.StalenessMonitor
import dev.orbithash.gateway.application.command.ClientCommand
import dev.orbithash.gateway.application.command.ClientMessage
import dev.orbithash.gateway.application.command.HandleClientMessageUseCase
import dev.orbithash.gateway.application.command.MessageReply
import dev.orbithash.kernel.time.FixedTimeSource
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import tools.jackson.databind.json.JsonMapper
import kotlin.test.Test

class GatewayWebSocketHandlerTest {
    private val hub = mockk<SessionHub>(relaxed = true)
    private val casoDeUso = mockk<HandleClientMessageUseCase>(relaxed = true)
    private val json = JsonMapper()
    private val relogio = FixedTimeSource()
    private val monitor = StalenessMonitor(relogio)
    private val handler = GatewayWebSocketHandler(hub, "gateway-1", ClientMessageParser(json), casoDeUso, json, monitor)
    private val sessao = mockk<WebSocketSession> { every { id } returns "s1" }

    @Test
    fun `deve repassar a mensagem convertida e não responder nada quando o comando é aceito`() {
        every { casoDeUso.execute("s1", any()) } returns MessageReply.Ok

        handler.handleMessage(sessao, TextMessage("""{"type":"remove","bodyId":"u-17"}"""))

        verify { casoDeUso.execute("s1", ClientCommand.Remove("u-17")) }
        verify(exactly = 0) { hub.send(any(), any()) }
    }

    @Test
    fun `deve responder só à sessão de origem com o erro em JSON quando o comando é recusado`() {
        every { casoDeUso.execute("s1", ClientMessage.Hello("Ana")) } returns MessageReply.Error("devagar 🙂")

        handler.handleMessage(sessao, TextMessage("""{"type":"hello","nickname":"Ana"}"""))

        verify { hub.send("s1", """{"type":"error","message":"devagar 🙂"}""") }
    }

    @Test
    fun `deve responder com erro sem chamar o caso de uso quando o JSON não segue o contrato`() {
        handler.handleMessage(sessao, TextMessage("""{"type":"teleport"}"""))

        verify { hub.send("s1", """{"type":"error","message":"Mensagem inválida: tipo desconhecido: teleport"}""") }
        verify(exactly = 0) { casoDeUso.execute(any(), any()) }
    }

    @Test
    fun `deve saudar a sessão nova e avisar só se o coordenador estiver indisponível`() {
        handler.afterConnectionEstablished(sessao)
        relogio.advanceBy(2_100)
        monitor.check()
        handler.afterConnectionEstablished(sessao)

        verify(exactly = 2) { hub.send("s1", """{"type":"welcome","gatewayId":"gateway-1","sessionId":"s1"}""") }
        verify(exactly = 1) { hub.send("s1", """{"type":"coordinator","available":false}""") }
    }

    @Test
    fun `deve esquecer o apelido e o limite da sessão quando a conexão fecha`() {
        handler.afterConnectionClosed(sessao, CloseStatus.NORMAL)

        verify { hub.remove("s1") }
        verify { casoDeUso.close("s1") }
    }
}
