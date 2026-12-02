package dev.orbithash.gateway.application.command

import dev.orbithash.kernel.time.FixedTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HandleClientMessageUseCaseTest {
    private val relogio = FixedTimeSource(initialMillis = 1_700_000_000_000)
    private val publicados = mutableListOf<QueuedCommand>()
    private var filaDisponivel = true
    private var proximoId = 0
    private val caso =
        HandleClientMessageUseCase(
            gatewayId = "gateway-1",
            publisher = { comando -> filaDisponivel.also { if (it) publicados += comando } },
            time = relogio,
            newCommandId = { "cmd-${++proximoId}" },
        )
    private val criarPlaneta = ClientCommand.Spawn("PLANET", 0.001, 3.2, -1.0, 0.0, 0.55)

    @Test
    fun `deve publicar o comando com apelido, gateway e instante quando a sessão já mandou hello`() {
        caso.execute("s1", ClientMessage.Hello("  Ana "))

        val resposta = caso.execute("s1", criarPlaneta)

        assertEquals(MessageReply.Ok, resposta)
        assertEquals(
            listOf(QueuedCommand("cmd-1", "Ana", "gateway-1", 1_700_000_000_000, criarPlaneta)),
            publicados,
        )
    }

    @Test
    fun `deve recusar o comando sem publicar quando a sessão ainda não tem apelido`() {
        val resposta = caso.execute("s1", criarPlaneta)

        assertEquals(MessageReply.Error("Escolha um apelido antes de enviar comandos"), resposta)
        assertTrue(publicados.isEmpty())
    }

    @Test
    fun `deve recusar o hello e manter a sessão sem apelido quando o apelido é inválido`() {
        val resposta = caso.execute("s1", ClientMessage.Hello("<b>Ana</b>"))
        val depois = caso.execute("s1", criarPlaneta)

        assertEquals(
            MessageReply.Error("Apelido inválido: use de 1 a 24 letras, números, espaços, _ ou -"),
            resposta,
        )
        assertEquals(MessageReply.Error("Escolha um apelido antes de enviar comandos"), depois)
    }

    @Test
    fun `deve pedir calma na 5ª mensagem quando a sessão manda uma rajada de comandos`() {
        caso.execute("s1", ClientMessage.Hello("Ana"))

        val respostas = List(5) { caso.execute("s1", ClientCommand.Remove("u-$it")) }

        assertEquals(List(4) { MessageReply.Ok } + MessageReply.Error("devagar 🙂"), respostas)
        assertEquals(4, publicados.size)
    }

    @Test
    fun `deve recusar com o motivo e gastar a ficha quando o comando é inválido`() {
        caso.execute("s1", ClientMessage.Hello("Ana"))

        val respostas = List(5) { caso.execute("s1", ClientCommand.Impulse("", 0.1, 0.1)) }

        assertEquals(
            List(4) { MessageReply.Error("Comando rejeitado: corpo-alvo vazio") } + MessageReply.Error("devagar 🙂"),
            respostas,
        )
        assertTrue(publicados.isEmpty())
    }

    @Test
    fun `deve avisar o usuário quando a fila de comandos não aceita a mensagem`() {
        caso.execute("s1", ClientMessage.Hello("Ana"))
        filaDisponivel = false

        val resposta = caso.execute("s1", criarPlaneta)

        assertEquals(
            MessageReply.Error("A fila de comandos está indisponível; tente de novo em instantes"),
            resposta,
        )
    }

    @Test
    fun `deve esquecer o apelido e o limite quando a sessão é encerrada`() {
        caso.execute("s1", ClientMessage.Hello("Ana"))
        repeat(4) { caso.execute("s1", criarPlaneta) }

        caso.close("s1")
        val semApelido = caso.execute("s1", criarPlaneta)
        caso.execute("s1", ClientMessage.Hello("Ana"))
        val comBaldeNovo = caso.execute("s1", criarPlaneta)

        assertEquals(MessageReply.Error("Escolha um apelido antes de enviar comandos"), semApelido)
        assertEquals(MessageReply.Ok, comBaldeNovo)
    }
}
