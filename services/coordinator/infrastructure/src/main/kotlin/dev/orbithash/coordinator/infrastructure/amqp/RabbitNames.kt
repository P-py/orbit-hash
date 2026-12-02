package dev.orbithash.coordinator.infrastructure.amqp

/** Nomes da topologia do RabbitMQ usados pelo coordenador (`docs/04` §6). */
internal object RabbitNames {
    const val STATE_EXCHANGE = "orbithash.state"
    const val EVENTS_EXCHANGE = "orbithash.events"
}
