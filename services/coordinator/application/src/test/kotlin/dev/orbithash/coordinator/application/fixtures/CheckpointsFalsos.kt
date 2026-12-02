package dev.orbithash.coordinator.application.fixtures

import dev.orbithash.coordinator.application.port.CheckpointPort
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.UniverseId

/** Armazenamento de checkpoints em memória; com [falhar], o pedido de gravação lança exceção. */
class CheckpointsFalsos(
    var ultimo: UniverseSnapshot? = null,
) : CheckpointPort {
    val ticksSalvos = mutableListOf<Long>()
    var falhar = false

    override fun save(snapshot: UniverseSnapshot) {
        check(!falhar) { "banco indisponível" }
        ticksSalvos += snapshot.tick
        ultimo = snapshot
    }

    override suspend fun loadLatest(universeId: UniverseId): UniverseSnapshot? =
        ultimo?.takeIf {
            it.universeId ==
                universeId
        }
}
