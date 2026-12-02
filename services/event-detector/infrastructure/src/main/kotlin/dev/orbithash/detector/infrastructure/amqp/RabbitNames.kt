package dev.orbithash.detector.infrastructure.amqp

/**
 * Nomes e argumentos da topologia do RabbitMQ usados pelo event-detector (`docs/04` §6).
 *
 * A fila de estado é exclusiva e some quando o detector desconecta: o RabbitMQ 4 recusa filas não
 * duráveis e não exclusivas (decisão D66). Ela guarda só os 5 quadros mais recentes.
 */
internal object RabbitNames {
    const val STATE_EXCHANGE = "orbithash.state"
    const val EVENTS_EXCHANGE = "orbithash.events"
    const val STATE_QUEUE = "orbithash.state.event-detector"

    /** Até 5 quadros; quando cheia, descarta o mais antigo. */
    val STATE_QUEUE_ARGUMENTS: Map<String, Any> = mapOf("x-max-length" to 5, "x-overflow" to "drop-head")
}
