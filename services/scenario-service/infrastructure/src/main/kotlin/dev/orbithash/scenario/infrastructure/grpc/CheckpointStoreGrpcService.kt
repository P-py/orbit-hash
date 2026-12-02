package dev.orbithash.scenario.infrastructure.grpc

import com.google.protobuf.InvalidProtocolBufferException
import dev.orbithash.contracts.v1.CheckpointStoreGrpcKt
import dev.orbithash.contracts.v1.LoadLatestRequest
import dev.orbithash.contracts.v1.LoadLatestResponse
import dev.orbithash.contracts.v1.SaveCheckpointResponse
import dev.orbithash.contracts.v1.UniverseSnapshot
import dev.orbithash.contracts.v1.loadLatestResponse
import dev.orbithash.contracts.v1.saveCheckpointResponse
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.scenario.application.checkpoint.Checkpoint
import dev.orbithash.scenario.application.checkpoint.LoadLatestCheckpointUseCase
import dev.orbithash.scenario.application.checkpoint.SaveCheckpointUseCase
import io.grpc.Status
import io.grpc.StatusException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service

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

private fun requireText(
    value: String,
    message: String,
) {
    if (value.isBlank()) throw StatusException(Status.INVALID_ARGUMENT.withDescription(message))
}
