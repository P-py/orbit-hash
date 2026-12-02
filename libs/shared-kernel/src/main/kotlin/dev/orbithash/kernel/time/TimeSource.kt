package dev.orbithash.kernel.time

/**
 * Porta que fornece o instante atual, em milissegundos.
 *
 * O domínio e os casos de uso nunca chamam `System.currentTimeMillis()` diretamente: recebem um
 * [TimeSource] por injeção. Assim, os testes controlam o relógio (detector de falhas, limitador de
 * taxa, métricas, limite de difusão) sem depender do relógio da máquina nem de esperas reais.
 *
 * É uma `fun interface` para permitir implementações curtas com lambda, como `TimeSource { 0L }`.
 *
 * @see FixedTimeSource
 */
fun interface TimeSource {
    /**
     * Retorna o instante atual.
     *
     * @return milissegundos desde a época Unix ou, em relógios de teste, desde uma origem arbitrária.
     */
    fun nowMillis(): Long
}
