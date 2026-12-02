package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.ScenarioId

/**
 * A nuvem protoplanetária com semente fixa, para que execuções com números diferentes de workers
 * calculem exatamente o mesmo universo e possam ser comparadas.
 *
 * A semente pedida é ignorada, e a quantidade de corpos fica entre [MIN_BODIES] e [MAX_BODIES].
 */
class BenchmarkGenerator : ScenarioGenerator {
    override val summary =
        ScenarioSummary(
            id = ScenarioId("benchmark"),
            name = "Benchmark",
            description = "A nuvem protoplanetária com semente fixa, para medir o desempenho do cluster",
            defaultBodyCount = 2_000,
            acceptsBodyCount = true,
        )

    override val defaultSeed = SEED

    override fun generate(
        bodyCount: Int,
        seed: Long,
    ): GeneratedScenario =
        ProtoplanetaryCloudGenerator.cloud(summary.id, bodyCount.coerceIn(MIN_BODIES, MAX_BODIES), SEED)

    /** Limites do benchmark. */
    companion object {
        /** Semente usada em toda execução. */
        const val SEED = 42L

        /** Menor quantidade de corpos aceita. */
        const val MIN_BODIES = 500

        /** Maior quantidade de corpos aceita. */
        const val MAX_BODIES = 10_000
    }
}
