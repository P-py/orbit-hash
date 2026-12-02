package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.domain.ring.RingPoint

/** Visão completa do cluster para a interface: workers e anel de hash. */
data class ClusterView(
    val workers: List<WorkerView>,
    val ring: List<RingPoint>,
    val virtualNodesPerWorker: Int,
)
