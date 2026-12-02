package dev.orbithash.gateway.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.ScenarioCatalogGrpc
import dev.orbithash.contracts.v1.ScenarioSummary
import java.util.concurrent.TimeUnit

/** Consulta ao catálogo de cenários do scenario-service, com prazo. */
internal class ScenarioClient(
    private val stub: ScenarioCatalogGrpc.ScenarioCatalogBlockingStub,
) {
    /** Cenários disponíveis, na ordem do catálogo. */
    fun list(): List<ScenarioSummary> =
        stub
            .withDeadlineAfter(CALL_DEADLINE_MILLIS, TimeUnit.MILLISECONDS)
            .listScenarios(Empty.getDefaultInstance())
            .scenariosList

    private companion object {
        const val CALL_DEADLINE_MILLIS = 3_000L
    }
}
