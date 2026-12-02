package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.ScenarioId

/**
 * Catálogo dos cenários disponíveis.
 *
 * Resolve os padrões do pedido: quantidade de corpos 0 vira o padrão do cenário, semente 0 vira a
 * semente padrão do gerador.
 */
class ScenarioCatalog(
    generators: List<ScenarioGenerator>,
) {
    private val byId = generators.associateBy { it.summary.id }

    init {
        require(byId.size == generators.size) { "Há geradores com o mesmo identificador de cenário" }
    }

    /** Cenários disponíveis, na ordem de cadastro. */
    fun list(): List<ScenarioSummary> = byId.values.map { it.summary }

    /** Gera o cenário pedido, ou informa que ele não existe. */
    fun build(
        scenarioId: ScenarioId,
        bodyCount: Int,
        seed: Long,
    ): BuildResult {
        val generator = byId[scenarioId] ?: return BuildResult.ScenarioNotFound(scenarioId)
        val count = if (bodyCount > 0) bodyCount else generator.summary.defaultBodyCount
        val effectiveSeed = if (seed != 0L) seed else generator.defaultSeed
        return BuildResult.Built(generator.generate(count, effectiveSeed))
    }

    /** Catálogo padrão. */
    companion object {
        /** Catálogo com todos os cenários implementados. */
        fun default(): ScenarioCatalog =
            ScenarioCatalog(
                listOf(
                    SolarSystemGenerator(),
                    BinaryStarsGenerator(),
                    FigureEightGenerator(),
                    GalaxyCollisionGenerator(),
                    ProtoplanetaryCloudGenerator(),
                    EmptyGenerator(),
                    BenchmarkGenerator(),
                ),
            )
    }
}
