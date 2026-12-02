package dev.orbithash.worker.application

import java.util.concurrent.atomic.AtomicInteger

/**
 * Falhas injetadas no worker pela interface, para demonstrar o problema do worker lento.
 *
 * O atraso é aplicado antes de cada cálculo e não entra no tempo de cálculo informado. É seguro para
 * várias threads.
 *
 * Um worker que o coordenador declarou morto volta ao cluster sem atraso ([reset]): com um atraso acima
 * do prazo de cálculo, ele cairia de novo a cada tick, travando o universo a cada poucos segundos.
 */
class ChaosSettings {
    private val delay = AtomicInteger(0)

    /** Atraso atual antes de cada cálculo. */
    val delayMillis: Int get() = delay.get()

    /**
     * Define o atraso.
     *
     * @throws IllegalArgumentException se estiver fora de `0..3000` ms.
     */
    fun setDelay(millis: Int) {
        require(millis in VALID_DELAY) { "Atraso fora do intervalo de 0 a 3000 ms: $millis" }
        delay.set(millis)
    }

    /** Zera as falhas injetadas; chamado quando o worker precisa se registrar de novo. */
    fun reset() = delay.set(0)

    private companion object {
        val VALID_DELAY = 0..3_000
    }
}
