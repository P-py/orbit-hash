package dev.orbithash.coordinator.application

import dev.orbithash.coordinator.domain.universe.Universe
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId

/**
 * Configuração dos casos de uso do coordenador. Os padrões são os de `orbithash.coordinator` no
 * `application.yml`.
 *
 * @property universeId universo mantido pelo coordenador (agrupa os checkpoints).
 * @property defaultScenario cenário carregado quando não há checkpoint.
 * @property maxComputeAttempts tentativas de calcular as forças de um tick, contando os recálculos.
 * @property heartbeatIntervalMillis intervalo de heartbeat informado aos workers no registro.
 * @property maxBodies máximo de corpos no modo interativo.
 */
data class CoordinatorSettings(
    val universeId: UniverseId = UniverseId("principal"),
    val defaultScenario: ScenarioId = ScenarioId("sistema-solar"),
    val maxStateFramesPerSecond: Int = 20,
    val checkpointEveryTicks: Long = 100,
    val maxComputeAttempts: Int = 3,
    val heartbeatIntervalMillis: Long = 1_000,
    val maxBodies: Int = Universe.DEFAULT_MAX_BODIES,
) {
    init {
        require(maxStateFramesPerSecond > 0) { "O limite de quadros por segundo deve ser positivo" }
        require(checkpointEveryTicks > 0) { "O intervalo de checkpoints deve ser positivo" }
        require(maxComputeAttempts > 0) { "É preciso ao menos uma tentativa de cálculo" }
    }
}
