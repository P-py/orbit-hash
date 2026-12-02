package dev.orbithash.coordinator.application.command

import java.util.concurrent.ConcurrentHashMap

/**
 * Confirmações pendentes dos comandos recebidos da fila, chamadas só depois que o comando é aplicado.
 *
 * É o que dá a semântica de `docs/04` §6: o *ack* acontece depois da aplicação. Se o coordenador cair
 * antes, o RabbitMQ entrega o comando de novo; se cair depois do *ack* e antes do próximo checkpoint,
 * o comando se perde.
 */
class CommandReceipts {
    private val pending = ConcurrentHashMap<String, () -> Unit>()

    /** Quantidade de comandos recebidos e ainda não confirmados. */
    val size: Int get() = pending.size

    /**
     * Guarda a confirmação do comando [commandId].
     *
     * @param ack confirma a entrega ao broker; não deve lançar exceção (falhas ficam no log do adaptador).
     */
    fun register(
        commandId: String,
        ack: () -> Unit,
    ) {
        pending[commandId] = ack
    }

    /** Confirma os comandos já aplicados (aceitos ou recusados pelo domínio). */
    fun confirm(commandIds: List<String>) {
        commandIds.forEach { pending.remove(it)?.invoke() }
    }
}
