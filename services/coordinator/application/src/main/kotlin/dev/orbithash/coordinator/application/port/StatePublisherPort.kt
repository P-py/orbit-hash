package dev.orbithash.coordinator.application.port

/** Difusão do estado do universo aos gateways e ao event-detector. */
fun interface StatePublisherPort {
    /** Publica um quadro; deve retornar rápido, sem esperar os consumidores. */
    fun publish(frame: StateFrame)
}
