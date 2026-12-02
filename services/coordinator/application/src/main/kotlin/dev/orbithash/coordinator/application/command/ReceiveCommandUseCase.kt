package dev.orbithash.coordinator.application.command

import dev.orbithash.coordinator.domain.command.CommandSequencer
import dev.orbithash.coordinator.domain.command.UserCommand

/**
 * Recebe um comando da fila: guarda a confirmação e entrega o comando ao sequenciador, que lhe dá o `seq`.
 *
 * A confirmação é guardada **antes** de oferecer o comando: o laço de ticks pode drenar e aplicar o
 * comando logo depois da oferta, e precisa encontrar a confirmação para chamá-la.
 */
class ReceiveCommandUseCase(
    private val sequencer: CommandSequencer,
    private val receipts: CommandReceipts,
) {
    /**
     * Guarda a confirmação e oferece o comando ao sequenciador.
     *
     * @param ack confirma a entrega ao broker; chamado pelo tick que aplicar o comando.
     * @return o `seq` atribuído.
     */
    fun execute(
        command: UserCommand,
        ack: () -> Unit,
    ): Long {
        receipts.register(command.commandId, ack)
        return sequencer.offer(command)
    }
}
