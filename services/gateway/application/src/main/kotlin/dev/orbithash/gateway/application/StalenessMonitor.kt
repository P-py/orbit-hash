package dev.orbithash.gateway.application

import dev.orbithash.kernel.time.TimeSource
import java.util.concurrent.atomic.AtomicLong

/**
 * Percebe a queda do coordenador pela falta de quadros de estado.
 *
 * O coordenador publica quadros até com o universo pausado ou sem workers (decisão D29), então mais de
 * [staleAfterMillis] sem quadro significa coordenador indisponível. A contagem começa na criação do
 * monitor, para que um gateway que sobe sem coordenador também perceba. Usa o relógio monotônico.
 */
class StalenessMonitor(
    private val time: TimeSource,
    private val staleAfterMillis: Long = DEFAULT_STALE_AFTER_MILLIS,
) {
    private val lastFrameAt = AtomicLong(time.monotonicMillis())

    /** Situação informada pela última chamada de [check] que mudou algo. */
    @Volatile
    var available: Boolean = true
        private set

    /** Registra a chegada de um quadro. */
    fun frameReceived() {
        lastFrameAt.set(time.monotonicMillis())
    }

    /** Reavalia a situação e a devolve só quando ela mudou; senão devolve `null`. */
    @Synchronized
    fun check(): Boolean? {
        val current = time.monotonicMillis() - lastFrameAt.get() <= staleAfterMillis
        if (current == available) return null
        available = current
        return current
    }

    /** Valores padrão. */
    companion object {
        /** Tempo sem quadros até o coordenador ser dado como indisponível. */
        const val DEFAULT_STALE_AFTER_MILLIS = 2_000L
    }
}
