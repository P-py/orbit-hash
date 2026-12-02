package dev.orbithash.coordinator.application.command

import dev.orbithash.coordinator.domain.command.CommandSequencer
import dev.orbithash.coordinator.domain.command.UserCommand
import dev.orbithash.kernel.id.BodyId
import kotlin.test.Test
import kotlin.test.assertEquals

class ReceiveCommandUseCaseTest {
    private val sequenciador = CommandSequencer()
    private val recibos = CommandReceipts()
    private val caso = ReceiveCommandUseCase(sequenciador, recibos)
    private val confirmados = mutableListOf<String>()

    @Test
    fun `deve dar seq crescente e guardar a confirmação sem chamá-la quando recebe comandos`() {
        val seqs = listOf("c1", "c2").map { id -> caso.execute(remover(id)) { confirmados += id } }

        assertEquals(listOf(1L, 2L), seqs)
        assertEquals(listOf("c1", "c2"), sequenciador.drain().map { it.command.commandId })
        assertEquals(2, recibos.size)
        assertEquals(emptyList(), confirmados)
    }

    @Test
    fun `deve chamar cada confirmação uma única vez quando os comandos são confirmados`() {
        caso.execute(remover("c1")) { confirmados += "c1" }
        caso.execute(remover("c2")) { confirmados += "c2" }

        recibos.confirm(listOf("c2", "c1", "c1", "desconhecido"))

        assertEquals(listOf("c2", "c1"), confirmados)
        assertEquals(0, recibos.size)
    }

    private fun remover(id: String) = UserCommand.RemoveBody(id, "Ana", BodyId("u-1"))
}
