package dev.orbithash.scenario.infrastructure.config

import dev.orbithash.scenario.application.BuildScenarioUseCase
import dev.orbithash.scenario.application.ListScenariosUseCase
import dev.orbithash.scenario.application.checkpoint.CheckpointRepository
import dev.orbithash.scenario.application.checkpoint.LoadLatestCheckpointUseCase
import dev.orbithash.scenario.application.checkpoint.SaveCheckpointUseCase
import dev.orbithash.scenario.domain.ScenarioCatalog
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Montagem do catálogo, dos checkpoints e dos casos de uso. */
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

    /** Gravação de checkpoint com a retenção padrão (20 por universo). */
    @Bean
    fun saveCheckpointUseCase(repository: CheckpointRepository) = SaveCheckpointUseCase(repository)

    /** Busca do checkpoint mais recente. */
    @Bean
    fun loadLatestCheckpointUseCase(repository: CheckpointRepository) = LoadLatestCheckpointUseCase(repository)
}
