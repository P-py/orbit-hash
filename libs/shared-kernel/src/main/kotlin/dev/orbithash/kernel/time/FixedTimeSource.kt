package dev.orbithash.kernel.time

import java.util.concurrent.atomic.AtomicLong

/**
 * Relógio parado que só avança quando o chamador pede, feito para os testes que dependem de tempo.
 *
 * Substitui o relógio real em testes que dependem de tempo, como a expiração de heartbeats, a
 * reposição de fichas do limitador de taxa e o limite de quadros por segundo. Com ele, avançar
 * 3 segundos é instantâneo e determinístico, sem `sleep`.
 *
 * O estado é mutável por natureza (o relógio avança), mas fica encapsulado num [AtomicLong]:
 * a classe é segura para uso por várias threads, como nos testes de concorrência.
 *
 * @param initialMillis instante inicial do relógio, em milissegundos (padrão: 0).
 */
class FixedTimeSource(
    initialMillis: Long = 0L,
) : TimeSource {
    private val current = AtomicLong(initialMillis)

    /** Retorna o instante atual do relógio, que só muda com [advanceBy]. */
    override fun nowMillis(): Long = current.get()

    /**
     * Avança o relógio.
     *
     * @param millis quantos milissegundos avançar; zero é permitido e não muda o instante.
     * @throws IllegalArgumentException se [millis] for negativo, porque o tempo não volta.
     */
    fun advanceBy(millis: Long) {
        require(millis >= 0) { "O relógio não pode voltar no tempo: avanço de $millis ms" }
        current.addAndGet(millis)
    }
}
