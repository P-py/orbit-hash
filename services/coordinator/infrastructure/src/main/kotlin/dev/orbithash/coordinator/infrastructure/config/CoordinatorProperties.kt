package dev.orbithash.coordinator.infrastructure.config

import dev.orbithash.coordinator.application.CoordinatorSettings
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * Configuração `orbithash.coordinator` (padrões em `docs/07` §5).
 *
 * @property computeDeadline prazo de cada chamada `ComputeForces`; acima dele o worker é tratado como falho.
 * @property workerDeadAfter tempo sem heartbeat até o worker ser declarado morto.
 * @property sweepInterval período da varredura de workers sem heartbeat.
 */
@ConfigurationProperties("orbithash.coordinator")
internal data class CoordinatorProperties(
    val universeId: String = "principal",
    val defaultScenario: String = "sistema-solar",
    val targetTicksPerSecond: Int = 30,
    val maxStateFramesPerSecond: Int = 20,
    val checkpointEveryTicks: Long = 100,
    val computeDeadline: Duration = Duration.ofMillis(2_500),
    val maxComputeAttempts: Int = 3,
    val workerDeadAfter: Duration = Duration.ofMillis(3_000),
    val heartbeatInterval: Duration = Duration.ofMillis(1_000),
    val sweepInterval: Duration = Duration.ofMillis(500),
    val virtualNodesPerWorker: Int = 128,
    val maxBodies: Int = 3_000,
) {
    /** Configuração dos casos de uso. */
    fun toSettings(): CoordinatorSettings =
        CoordinatorSettings(
            universeId = UniverseId(universeId),
            defaultScenario = ScenarioId(defaultScenario),
            maxStateFramesPerSecond = maxStateFramesPerSecond,
            checkpointEveryTicks = checkpointEveryTicks,
            maxComputeAttempts = maxComputeAttempts,
            heartbeatIntervalMillis = heartbeatInterval.toMillis(),
            maxBodies = maxBodies,
        )
}
