package dev.orbithash.coordinator.domain.command

/** Resultado da aplicação de um comando ao universo. */
sealed interface CommandOutcome {
    val seq: Long
    val command: UserCommand

    /**
     * Comando aplicado.
     *
     * @property summary texto curto para o feed de eventos, como `"Ana criou um planeta"`.
     */
    data class Applied(
        override val seq: Long,
        override val command: UserCommand,
        val summary: String,
    ) : CommandOutcome

    /**
     * Comando recusado pelas regras do domínio; o universo não muda.
     *
     * @property reason motivo exibido ao usuário.
     */
    data class Rejected(
        override val seq: Long,
        override val command: UserCommand,
        val reason: String,
    ) : CommandOutcome
}
