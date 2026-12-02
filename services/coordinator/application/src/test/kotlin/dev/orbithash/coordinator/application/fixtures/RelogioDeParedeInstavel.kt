package dev.orbithash.coordinator.application.fixtures

import dev.orbithash.kernel.time.TimeSource

/**
 * Relógio de teste em que o relógio de parede pode saltar enquanto o monotônico segue normalmente,
 * como acontece quando o sistema (ex.: WSL 2) ressincroniza a hora.
 */
class RelogioDeParedeInstavel : TimeSource {
    private var parede = 1_000_000L
    private var monotonico = 0L

    override fun nowMillis(): Long = parede

    override fun nanoTime(): Long = monotonico * NANOS_POR_MILLI

    /** Avança os dois relógios e aplica um salto só no de parede. */
    fun avancar(
        millis: Long,
        saltoDaParede: Long = 0,
    ) {
        monotonico += millis
        parede += millis + saltoDaParede
    }

    private companion object {
        const val NANOS_POR_MILLI = 1_000_000L
    }
}
