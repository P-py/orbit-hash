package dev.orbithash.coordinator.infrastructure.amqp

/**
 * Nomes e argumentos da topologia do RabbitMQ usados pelo coordenador (`docs/04` §6).
 *
 * A fila de comandos também é declarada pelos gateways, com os mesmos argumentos; argumentos diferentes
 * fariam o RabbitMQ recusar a segunda declaração.
 */
internal object RabbitNames {
    const val STATE_EXCHANGE = "orbithash.state"
    const val EVENTS_EXCHANGE = "orbithash.events"
    const val COMMANDS_EXCHANGE = "orbithash.commands"
    const val COMMANDS_QUEUE = "orbithash.commands.coordinator"
    const val COMMAND_ROUTING_KEY = "command"
    const val DEAD_LETTER_EXCHANGE = "orbithash.dlx"
    const val DEAD_LETTER_QUEUE = "orbithash.dead-letters"

    /** Argumentos da fila de comandos: até 10 000 mensagens, recusa as novas quando cheia, rejeitadas vão para a DLX. */
    val COMMANDS_QUEUE_ARGUMENTS: Map<String, Any> =
        mapOf(
            "x-max-length" to 10_000,
            "x-overflow" to "reject-publish",
            "x-dead-letter-exchange" to DEAD_LETTER_EXCHANGE,
        )
}
