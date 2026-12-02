package dev.orbithash.coordinator.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.ClusterView
import dev.orbithash.contracts.v1.InjectFaultRequest
import dev.orbithash.contracts.v1.InjectFaultResponse
import dev.orbithash.contracts.v1.LoadScenarioRequest
import dev.orbithash.contracts.v1.RunBenchmarkRequest
import dev.orbithash.contracts.v1.RunBenchmarkResponse
import dev.orbithash.contracts.v1.UniverseControlGrpcKt
import dev.orbithash.contracts.v1.UniverseStatus
import dev.orbithash.contracts.v1.injectFaultResponse
import dev.orbithash.contracts.v1.runBenchmarkResponse
import dev.orbithash.coordinator.application.control.ClusterViewQuery
import dev.orbithash.coordinator.application.control.ControlUniverseUseCase
import dev.orbithash.coordinator.application.control.Fault
import dev.orbithash.coordinator.application.control.InjectFaultUseCase
import dev.orbithash.coordinator.application.control.LoadScenarioUseCase
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.WorkerId
import io.grpc.Status
import io.grpc.StatusException
import org.slf4j.LoggerFactory
import dev.orbithash.coordinator.application.control.UniverseStatus as DomainStatus

/** Servidor gRPC de controle do universo, usado pelos gateways. */
internal class UniverseControlGrpcService(
    private val control: ControlUniverseUseCase,
    private val loadScenario: LoadScenarioUseCase,
    private val injectFault: InjectFaultUseCase,
    private val clusterView: ClusterViewQuery,
) : UniverseControlGrpcKt.UniverseControlCoroutineImplBase() {
    private val log = LoggerFactory.getLogger(javaClass)

    /** Repassa o erro do scenario-service (ex.: `NOT_FOUND` para cenário inexistente). */
    override suspend fun loadScenario(request: LoadScenarioRequest): UniverseStatus {
        if (request.scenarioId.isBlank()) {
            throw StatusException(
                Status.INVALID_ARGUMENT.withDescription("Cenário não informado"),
            )
        }
        return CoordinatorProtoMapper.toProto(
            loadScenario.execute(ScenarioId(request.scenarioId), request.bodyCount, request.seed),
        )
    }

    override suspend fun pause(request: Empty): UniverseStatus = respond(control.pause())

    override suspend fun resume(request: Empty): UniverseStatus = respond(control.resume())

    override suspend fun getStatus(request: Empty): UniverseStatus = respond(control.status())

    override suspend fun getClusterView(request: Empty): ClusterView =
        CoordinatorProtoMapper.toProto(clusterView.execute())

    override suspend fun injectFault(request: InjectFaultRequest): InjectFaultResponse {
        val fault =
            when (request.faultCase) {
                InjectFaultRequest.FaultCase.DELAY_MS -> Fault.Delay(request.delayMs)
                InjectFaultRequest.FaultCase.CRASH -> Fault.Crash
                else -> throw StatusException(Status.INVALID_ARGUMENT.withDescription("Falha não informada"))
            }
        val workerId =
            request.workerId.takeIf { it.isNotBlank() }
                ?: throw StatusException(Status.INVALID_ARGUMENT.withDescription("Worker não informado"))
        val result = injectFault.execute(WorkerId(workerId), fault)
        log.info("Falha {} em {}: {}", fault, workerId, result.message)
        return injectFaultResponse {
            applied = result.applied
            message = result.message
        }
    }

    /** O modo benchmark entra numa fase posterior; até lá, os pedidos são recusados. */
    override suspend fun runBenchmark(request: RunBenchmarkRequest): RunBenchmarkResponse =
        runBenchmarkResponse {
            accepted =
                false
        }

    private fun respond(status: DomainStatus?): UniverseStatus =
        status?.let(CoordinatorProtoMapper::toProto)
            ?: throw StatusException(Status.UNAVAILABLE.withDescription("O universo ainda não foi carregado"))
}
