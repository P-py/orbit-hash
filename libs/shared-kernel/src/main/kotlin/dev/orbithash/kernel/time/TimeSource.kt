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

    /**
     * Instante de um relógio monotônico, em nanossegundos, para medir durações curtas (como o tempo de
     * cálculo de um worker). Só a diferença entre duas leituras tem significado.
     *
     * O padrão deriva de [nowMillis], o que basta para relógios de teste.
     */
    fun nanoTime(): Long = nowMillis() * NANOS_PER_MILLI

    /**
     * Milissegundos de um relógio monotônico, derivados de [nanoTime].
     *
     * Use para medir intervalos e prazos (duração de tick, limite de quadros, prazo de heartbeat). O
     * relógio de parede ([nowMillis]) pode dar saltos para trás ou para frente quando o sistema
     * sincroniza a hora (comum no WSL 2), o que quebraria essas contas; ele só serve para carimbar datas.
     */
    fun monotonicMillis(): Long = nanoTime() / NANOS_PER_MILLI

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
