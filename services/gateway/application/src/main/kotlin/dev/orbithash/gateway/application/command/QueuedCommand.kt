package dev.orbithash.gateway.application.command

/**
 * Comando validado, pronto para a fila de comandos (`UserCommand` em `docs/04`).
 *
 * @property commandId UUID gerado no gateway; também vira o `message_id` da mensagem.
 * @property issuedBy apelido do usuário.
 */
data class QueuedCommand(
    val commandId: String,
    val issuedBy: String,
    val gatewayId: String,
    val issuedAtMillis: Long,
    val command: ClientCommand,
)
