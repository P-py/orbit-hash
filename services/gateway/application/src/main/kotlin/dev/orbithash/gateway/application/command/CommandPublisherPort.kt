package dev.orbithash.gateway.application.command

/** Saída dos comandos validados para a fila de comandos. */
fun interface CommandPublisherPort {
    /**
     * Publica o comando na fila de comandos.
     *
     * @return `true` se o broker aceitou a mensagem; `false` se ela não pôde ser publicada.
     */
    fun publish(command: QueuedCommand): Boolean
}
