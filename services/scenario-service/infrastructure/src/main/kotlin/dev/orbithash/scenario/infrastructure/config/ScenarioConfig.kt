package dev.orbithash.scenario.infrastructure.config

import dev.orbithash.scenario.application.BuildScenarioUseCase
import dev.orbithash.scenario.application.ListScenariosUseCase
import dev.orbithash.scenario.domain.ScenarioCatalog
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Montagem do catálogo e dos casos de uso. */
@Configuration
internal class ScenarioConfig {
    /** Catálogo com todos os cenários implementados. */
    @Bean
    fun scenarioCatalog(): ScenarioCatalog = ScenarioCatalog.default()

    /** Caso de uso de listagem. */
    @Bean
    fun listScenariosUseCase(catalog: ScenarioCatalog) = ListScenariosUseCase(catalog)

    /** Caso de uso de geração. */
    @Bean
    fun buildScenarioUseCase(catalog: ScenarioCatalog) = BuildScenarioUseCase(catalog)
}
