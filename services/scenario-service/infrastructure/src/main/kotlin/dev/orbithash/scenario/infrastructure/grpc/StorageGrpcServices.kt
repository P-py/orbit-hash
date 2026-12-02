package dev.orbithash.scenario.infrastructure.grpc

import com.google.protobuf.Empty
import com.google.protobuf.InvalidProtocolBufferException
import dev.orbithash.contracts.v1.BenchmarkRun
import dev.orbithash.contracts.v1.BenchmarkStoreGrpcKt
import dev.orbithash.contracts.v1.CheckpointStoreGrpcKt
import dev.orbithash.contracts.v1.ListBenchmarksResponse
import dev.orbithash.contracts.v1.LoadLatestRequest
import dev.orbithash.contracts.v1.LoadLatestResponse
import dev.orbithash.contracts.v1.SaveCheckpointResponse
import dev.orbithash.contracts.v1.UniverseSnapshot
import dev.orbithash.contracts.v1.benchmarkRun
import dev.orbithash.contracts.v1.listBenchmarksResponse
import dev.orbithash.contracts.v1.loadLatestResponse
import dev.orbithash.contracts.v1.saveCheckpointResponse
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.scenario.application.benchmark.ListBenchmarksUseCase
import dev.orbithash.scenario.application.benchmark.SaveBenchmarkUseCase
import dev.orbithash.scenario.application.checkpoint.Checkpoint
import dev.orbithash.scenario.application.checkpoint.LoadLatestCheckpointUseCase
import dev.orbithash.scenario.application.checkpoint.SaveCheckpointUseCase
import io.grpc.Status
import io.grpc.StatusException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service
import dev.orbithash.scenario.application.benchmark.BenchmarkRun as StoredBenchmarkRun

/**
 * Servidor gRPC dos checkpoints. O estado do universo é guardado como o `UniverseSnapshot` serializado,
 * e as chamadas ao banco rodam fora das threads do gRPC.
 */
@Service
internal class CheckpointStoreGrpcService(
    private val saveCheckpoint: SaveCheckpointUseCase,
    private val loadLatestCheckpoint: LoadLatestCheckpointUseCase,
) : CheckpointStoreGrpcKt.CheckpointStoreCoroutineImplBase() {
    /** @throws StatusException com `INVALID_ARGUMENT` se o universo ou o cenário vierem vazios. */
    override suspend fun save(request: UniverseSnapshot): SaveCheckpointResponse {
        requireText(request.universeId, "Universo não informado")
        requireText(request.scenarioId, "Cenário não informado")
        val checkpoint =
            Checkpoint(
                UniverseId(request.universeId),
                ScenarioId(request.scenarioId),
                request.tick,
                request.simTime,
                request.bodiesCount,
                request.toByteArray(),
            )
        val id = withContext(Dispatchers.IO) { saveCheckpoint.execute(checkpoint) }
        return saveCheckpointResponse { checkpointId = id }
    }

    /**
     * @throws StatusException com `INVALID_ARGUMENT` se o universo vier vazio, ou `DATA_LOSS` se o checkpoint
     *   gravado não for um `UniverseSnapshot` válido.
     */
    override suspend fun loadLatest(request: LoadLatestRequest): LoadLatestResponse {
        requireText(request.universeId, "Universo não informado")
        val checkpoint =
            withContext(Dispatchers.IO) { loadLatestCheckpoint.execute(UniverseId(request.universeId)) }
                ?: return loadLatestResponse { found = false }
        val stored =
            try {
                UniverseSnapshot.parseFrom(checkpoint.payload)
            } catch (e: InvalidProtocolBufferException) {
                throw StatusException(Status.DATA_LOSS.withDescription("Checkpoint corrompido").withCause(e))
            }
        return loadLatestResponse {
            found = true
            snapshot = stored
        }
    }
}

/** Servidor gRPC dos resultados de benchmark. */
@Service
internal class BenchmarkStoreGrpcService(
    private val saveBenchmark: SaveBenchmarkUseCase,
    private val listBenchmarks: ListBenchmarksUseCase,
) : BenchmarkStoreGrpcKt.BenchmarkStoreCoroutineImplBase() {
    /** @throws StatusException com `INVALID_ARGUMENT` se o identificador vier vazio. */
    override suspend fun save(request: BenchmarkRun): Empty {
        requireText(request.benchmarkId, "Benchmark sem identificador")
        val run =
            StoredBenchmarkRun(
                id = request.benchmarkId,
                label = request.label,
                workers = request.workers,
                bodies = request.bodies,
                ticks = request.ticks,
                avgTickMs = request.avgTickMs,
                p95TickMs = request.p95TickMs,
                avgComputeMs = request.avgComputeMs,
                avgOverheadMs = request.avgOverheadMs,
                createdAtMillis = request.createdAtMs,
            )
        withContext(Dispatchers.IO) { saveBenchmark.execute(run) }
        return Empty.getDefaultInstance()
    }

    override suspend fun list(request: Empty): ListBenchmarksResponse {
        val runs = withContext(Dispatchers.IO) { listBenchmarks.execute() }
        return listBenchmarksResponse {
            this.runs +=
                runs.map {
                    benchmarkRun {
                        benchmarkId = it.id
                        label = it.label
                        workers = it.workers
                        bodies = it.bodies
                        ticks = it.ticks
                        avgTickMs = it.avgTickMs
                        p95TickMs = it.p95TickMs
                        avgComputeMs = it.avgComputeMs
                        avgOverheadMs = it.avgOverheadMs
                        createdAtMs = it.createdAtMillis
                    }
                }
        }
    }
}

private fun requireText(
    value: String,
    message: String,
) {
    if (value.isBlank()) throw StatusException(Status.INVALID_ARGUMENT.withDescription(message))
}
