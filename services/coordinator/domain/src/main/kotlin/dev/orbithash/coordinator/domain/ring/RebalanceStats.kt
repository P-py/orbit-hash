package dev.orbithash.coordinator.domain.ring

import dev.orbithash.kernel.hashing.hash64
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.WorkerId

/**
 * Quantos corpos mudaram de dono numa mudança do anel, comparado com o que aconteceria com `hash % N`.
 *
 * É a comparação didática mostrada na interface: com hash consistente, [moved] fica perto de 1/N de
 * [total]; com módulo, [movedIfModulo] fica perto de todos.
 *
 * @property movedIfModulo corpos que mudariam de dono se cada um fosse de
 *   `workersOrdenados[hash64(bodyId) mod N]`.
 */
data class RebalanceStats(
    val moved: Int,
    val total: Int,
    val movedIfModulo: Int,
) {
    companion object {
        /**
         * Compara os donos dos corpos antes e depois de uma mudança no anel.
         *
         * Se um dos anéis estiver vazio, todos os corpos contam como movidos nos dois critérios.
         */
        fun between(
            before: HashRing,
            after: HashRing,
            bodyIds: List<BodyId>,
        ): RebalanceStats {
            if (before.isEmpty() || after.isEmpty()) return RebalanceStats(bodyIds.size, bodyIds.size, bodyIds.size)
            val modulo = ModuloAssignment(before.workers) to ModuloAssignment(after.workers)
            return RebalanceStats(
                moved = bodyIds.count { before.ownerOf(it) != after.ownerOf(it) },
                total = bodyIds.size,
                movedIfModulo = bodyIds.count { modulo.first.ownerOf(it) != modulo.second.ownerOf(it) },
            )
        }
    }

    private class ModuloAssignment(
        workers: Set<WorkerId>,
    ) {
        private val sorted = workers.sortedBy { it.value }

        fun ownerOf(bodyId: BodyId): WorkerId = sorted[hash64(bodyId.value).mod(sorted.size)]
    }
}
