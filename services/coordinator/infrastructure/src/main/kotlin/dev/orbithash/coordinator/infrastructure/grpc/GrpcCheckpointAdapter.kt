package dev.orbithash.coordinator.infrastructure.grpc

import dev.orbithash.contracts.v1.CheckpointStoreGrpcKt
import dev.orbithash.contracts.v1.loadLatestRequest
import dev.orbithash.coordinator.application.port.CheckpointPort
import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.UniverseId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import java.util.concurrent.TimeUnit

/**
 * Checkpoints guardados no scenario-service.
 *
 * [save] só entrega o snapshot a uma corrotina de gravação e volta na hora. Se uma gravação ainda está em
 * andamento, fica na espera apenas o snapshot mais novo: os intermediários são descartados, e o último
 * pedido é sempre o último gravado. Cada gravação concluída publica `universe.checkpoint-saved`; uma
 * falha só vai para o log, e o próximo checkpoint tenta de novo.
 */
internal class GrpcCheckpointAdapter(
    private val stub: CheckpointStoreGrpcKt.CheckpointStoreCoroutineStub,
    private val events: EventPublisherPort,
    private val scope: CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineName("checkpoints")),
) : CheckpointPort,
    AutoCloseable {
    private val log = LoggerFactory.getLogger(javaClass)
    private val pending = Channel<UniverseSnapshot>(Channel.CONFLATED)

    init {
        scope.launch {
            for (snapshot in pending) write(snapshot)
        }
    }

    override fun save(snapshot: UniverseSnapshot) {
        pending.trySend(snapshot)
    }

    override suspend fun loadLatest(universeId: UniverseId): UniverseSnapshot? {
        val response =
            stub
                .withDeadlineAfter(CALL_DEADLINE_MILLIS, TimeUnit.MILLISECONDS)
                .loadLatest(loadLatestRequest { this.universeId = universeId.value })
        return if (response.found) CoordinatorProtoMapper.toDomain(response.snapshot, universeId) else null
    }

    /** Para a gravação em segundo plano; um snapshot ainda na espera é descartado. */
    override fun close() {
        pending.close()
        scope.cancel()
    }

    private suspend fun write(snapshot: UniverseSnapshot) {
        try {
            val response =
                stub
                    .withDeadlineAfter(CALL_DEADLINE_MILLIS, TimeUnit.MILLISECONDS)
                    .save(CoordinatorProtoMapper.toProto(snapshot))
            events.publish(CoordinatorEvent.CheckpointSaved(snapshot.tick, response.checkpointId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.warn("Falha ao gravar o checkpoint do tick {}: {}", snapshot.tick, e.message)
        }
    }

    private companion object {
        const val CALL_DEADLINE_MILLIS = 10_000L
    }
}
