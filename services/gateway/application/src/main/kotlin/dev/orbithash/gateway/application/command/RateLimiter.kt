package dev.orbithash.gateway.application.command

import dev.orbithash.kernel.time.TimeSource
import java.util.concurrent.ConcurrentHashMap

/**
 * Limite de comandos por sessão, com um balde de fichas: cada comando gasta uma ficha, o balde
 * guarda no máximo [capacity] e ganha uma a cada [refillMillis].
 *
 * Permite rajadas curtas (arrastar várias vezes seguidas) sem deixar um navegador inundar a fila.
 * Usa o relógio monotônico, que não salta quando o WSL ressincroniza a hora.
 */
class RateLimiter(
    private val time: TimeSource,
    private val capacity: Int = DEFAULT_CAPACITY,
    private val refillMillis: Long = DEFAULT_REFILL_MILLIS,
) {
    private val buckets = ConcurrentHashMap<String, Bucket>()

    init {
        require(capacity > 0) { "A capacidade do balde deve ser positiva: $capacity" }
        require(refillMillis > 0) { "O intervalo de reposição deve ser positivo: $refillMillis" }
    }

    /** Gasta uma ficha da sessão [sessionId], se houver; devolve `false` quando o balde está vazio. */
    fun tryAcquire(sessionId: String): Boolean {
        val now = time.monotonicMillis()
        val bucket = buckets.computeIfAbsent(sessionId) { Bucket(capacity, now) }
        return synchronized(bucket) {
            bucket.refill(now)
            if (bucket.tokens == 0) {
                false
            } else {
                bucket.tokens -= 1
                true
            }
        }
    }

    /** Descarta o balde da sessão encerrada. */
    fun forget(sessionId: String) {
        buckets.remove(sessionId)
    }

    private inner class Bucket(
        var tokens: Int,
        var lastRefillAt: Long,
    ) {
        fun refill(now: Long) {
            val earned = (now - lastRefillAt) / refillMillis
            if (earned <= 0) return
            if (tokens + earned >= capacity) {
                tokens = capacity
                lastRefillAt = now
            } else {
                tokens += earned.toInt()
                lastRefillAt += earned * refillMillis
            }
        }
    }

    private companion object {
        const val DEFAULT_CAPACITY = 4
        const val DEFAULT_REFILL_MILLIS = 250L
    }
}
