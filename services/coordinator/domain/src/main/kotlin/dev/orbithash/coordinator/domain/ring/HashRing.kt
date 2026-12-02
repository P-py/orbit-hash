package dev.orbithash.coordinator.domain.ring

import dev.orbithash.kernel.hashing.hash64
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.WorkerId

/**
 * Anel de hash consistente que decide qual worker calcula cada corpo celeste.
 *
 * Cada worker ocupa [virtualNodesPerWorker] posições (nós virtuais) no anel, calculadas com [hash64]
 * sobre `"$workerId#$k"`. O dono de um corpo é o primeiro nó virtual com posição maior ou igual a
 * `hash64(bodyId)`; se não houver, o anel dá a volta e o dono é o primeiro nó. Com isso, quando um worker
 * entra ou sai, só cerca de 1/N dos corpos muda de dono, ao contrário da atribuição por módulo
 * (`hash % N`), que remaneja quase todos. Os nós virtuais espalham cada worker pelo anel e equilibram a
 * carga.
 *
 * As posições são comparadas como `Long` com sinal, sempre do mesmo jeito. Empates (raríssimos) são
 * desfeitos pelo identificador do worker, para que o anel seja o mesmo em qualquer ordem de entrada.
 *
 * A instância é imutável: [withWorker] e [withoutWorker] devolvem um anel novo.
 * Complexidade: montar o anel custa O(N·V·log(N·V)); achar o dono de um corpo, O(log(N·V)).
 */
class HashRing private constructor(
    val virtualNodesPerWorker: Int,
    val workers: Set<WorkerId>,
    private val positions: LongArray,
    private val owners: Array<WorkerId>,
) {
    /** Indica se o anel não tem nenhum worker. */
    fun isEmpty(): Boolean = workers.isEmpty()

    /** Devolve um anel com [id] incluído (o próprio anel, se ele já estiver). */
    fun withWorker(id: WorkerId): HashRing = if (id in workers) this else of(workers + id, virtualNodesPerWorker)

    /** Devolve um anel sem [id] (o próprio anel, se ele não estiver). */
    fun withoutWorker(id: WorkerId): HashRing = if (id in workers) of(workers - id, virtualNodesPerWorker) else this

    /**
     * Worker dono de um corpo.
     *
     * @throws IllegalStateException se o anel estiver vazio.
     */
    fun ownerOf(bodyId: BodyId): WorkerId {
        check(!isEmpty()) { EMPTY_RING_MESSAGE }
        val index = lowerBound(hash64(bodyId.value))
        return owners[if (index == positions.size) 0 else index]
    }

    /**
     * Distribui todos os corpos entre os workers do anel.
     *
     * @param bodyIds identificadores na ordem atual do universo.
     * @return plano com os índices (posições em [bodyIds]) de cada worker.
     * @throws IllegalStateException se o anel estiver vazio.
     */
    fun plan(bodyIds: List<BodyId>): PartitionPlan = plan(bodyIds, IntArray(bodyIds.size) { it })

    /**
     * Distribui apenas os corpos de [indices], como no recálculo das partições órfãs de um worker que falhou.
     *
     * @throws IllegalStateException se o anel estiver vazio.
     */
    fun plan(
        bodyIds: List<BodyId>,
        indices: IntArray,
    ): PartitionPlan {
        check(!isEmpty()) { EMPTY_RING_MESSAGE }
        val groups = LinkedHashMap<WorkerId, MutableList<Int>>()
        for (index in indices) {
            groups.getOrPut(ownerOf(bodyIds[index])) { mutableListOf() }.add(index)
        }
        return PartitionPlan(groups.mapValues { it.value.toIntArray() })
    }

    /** Nós virtuais com o ângulo normalizado em `[0, 1)`, na ordem do anel, para desenhar na interface. */
    fun points(): List<RingPoint> = positions.indices.map { RingPoint(owners[it], angleOf(positions[it])) }

    private fun lowerBound(value: Long): Int {
        var low = 0
        var high = positions.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (positions[mid] < value) low = mid + 1 else high = mid
        }
        return low
    }

    companion object {
        /** Quantidade padrão de nós virtuais por worker. */
        const val DEFAULT_VIRTUAL_NODES = 128

        private const val EMPTY_RING_MESSAGE = "O anel de hash está vazio: não há worker para calcular os corpos"

        /** Os 53 bits altos cabem exatamente num `Double`, o que garante ângulos em `[0, 1)`. */
        private const val MANTISSA_SHIFT = 11
        private const val TWO_POW_MINUS_53 = 1.0 / (1L shl 53)

        /** Anel sem workers. */
        fun empty(virtualNodesPerWorker: Int = DEFAULT_VIRTUAL_NODES): HashRing = of(emptySet(), virtualNodesPerWorker)

        /**
         * Monta o anel com os [workers] informados.
         *
         * @throws IllegalArgumentException se [virtualNodesPerWorker] não for positivo.
         */
        fun of(
            workers: Collection<WorkerId>,
            virtualNodesPerWorker: Int = DEFAULT_VIRTUAL_NODES,
        ): HashRing {
            require(
                virtualNodesPerWorker > 0,
            ) { "Cada worker precisa de ao menos um nó virtual: $virtualNodesPerWorker" }
            val nodes =
                workers
                    .flatMap { worker ->
                        (0 until virtualNodesPerWorker).map { k ->
                            hash64("${worker.value}#$k") to
                                worker
                        }
                    }.sortedWith(compareBy({ it.first }, { it.second.value }))
            return HashRing(
                virtualNodesPerWorker = virtualNodesPerWorker,
                workers = workers.toSet(),
                positions = LongArray(nodes.size) { nodes[it].first },
                owners = Array(nodes.size) { nodes[it].second },
            )
        }

        /** Converte uma posição do anel (`Long` lido como sem sinal) num ângulo em `[0, 1)`. */
        fun angleOf(position: Long): Double = (position ushr MANTISSA_SHIFT).toDouble() * TWO_POW_MINUS_53
    }
}
