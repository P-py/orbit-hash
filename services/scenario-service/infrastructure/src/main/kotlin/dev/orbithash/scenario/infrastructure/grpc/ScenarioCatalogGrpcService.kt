package dev.orbithash.scenario.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.BuildScenarioRequest
import dev.orbithash.contracts.v1.ListScenariosResponse
import dev.orbithash.contracts.v1.ScenarioCatalogGrpcKt
import dev.orbithash.contracts.v1.UniverseSnapshot
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.scenario.application.BuildScenarioUseCase
import dev.orbithash.scenario.application.ListScenariosUseCase
import dev.orbithash.scenario.domain.BuildResult
import io.grpc.Status
import io.grpc.StatusException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/** Servidor gRPC do catálogo de cenários; só traduz e delega aos casos de uso. */
@Service
internal class ScenarioCatalogGrpcService(
    private val listScenarios: ListScenariosUseCase,
    private val buildScenario: BuildScenarioUseCase,
) : ScenarioCatalogGrpcKt.ScenarioCatalogCoroutineImplBase() {
    private val log = LoggerFactory.getLogger(javaClass)

    override suspend fun listScenarios(request: Empty): ListScenariosResponse =
        ScenarioProtoMapper.toProto(listScenarios.execute())

    /**
     * Gera o estado inicial do cenário pedido.
     *
     * @throws StatusException com `NOT_FOUND` se o cenário não existir, ou `INVALID_ARGUMENT` se o id vier vazio.
     */
    override suspend fun buildScenario(request: BuildScenarioRequest): UniverseSnapshot {
        if (request.scenarioId.isBlank()) {
            throw StatusException(
                Status.INVALID_ARGUMENT.withDescription("Cenário não informado"),
            )
        }
        return when (
            val result =
                buildScenario.execute(
                    ScenarioId(request.scenarioId),
                    request.bodyCount,
                    request.seed,
                )
        ) {
            is BuildResult.Built -> {
                log.info("Cenário {} gerado com {} corpos", result.scenario.scenarioId, result.scenario.bodies.size)
                ScenarioProtoMapper.toProto(result.scenario)
            }
            is BuildResult.ScenarioNotFound ->
                throw StatusException(Status.NOT_FOUND.withDescription("Cenário inexistente: ${result.scenarioId}"))
        }
    }
}
