package dev.orbithash.scenario.domain

/**
 * Gerador procedural de um cenário.
 *
 * Todo gerador é determinístico: a mesma semente produz exatamente o mesmo universo, porque toda a
 * aleatoriedade vem de `kotlin.random.Random(seed)`.
 */
interface ScenarioGenerator {
    val summary: ScenarioSummary

    /** Semente usada quando o pedido não informa uma. */
    val defaultSeed: Long

    /**
     * Gera o universo inicial.
     *
     * @param bodyCount quantidade de corpos já resolvida (o padrão do cenário, se o pedido não informou);
     *   ignorada pelos cenários de composição fixa.
     */
    fun generate(
        bodyCount: Int,
        seed: Long,
    ): GeneratedScenario
}
