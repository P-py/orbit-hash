package dev.orbithash.coordinator.infrastructure.grpc

import dev.orbithash.contracts.v1.ScenarioCatalogGrpcKt
import dev.orbithash.contracts.v1.buildScenarioRequest
import dev.orbithash.coordinator.application.port.ScenarioPort
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import java.util.concurrent.TimeUnit

/** Pede ao scenario-service o universo inicial de um cenário. */
internal class GrpcScenarioAdapter(
    private val stub: ScenarioCatalogGrpcKt.ScenarioCatalogCoroutineStub,
    private val universeId: UniverseId,
) : ScenarioPort {
    override suspend fun build(
        scenarioId: ScenarioId,
        bodyCount: Int,
        seed: Long,
    ): UniverseSnapshot {
        val snapshot =
            stub.withDeadlineAfter(CALL_DEADLINE_MILLIS, TimeUnit.MILLISECONDS).buildScenario(
                buildScenarioRequest {
                    this.scenarioId = scenarioId.value
                    this.bodyCount = bodyCount
                    this.seed = seed
                },
            )
        return CoordinatorProtoMapper.toDomain(snapshot, universeId)
    }

    private companion object {
        const val CALL_DEADLINE_MILLIS = 10_000L
    }
}
