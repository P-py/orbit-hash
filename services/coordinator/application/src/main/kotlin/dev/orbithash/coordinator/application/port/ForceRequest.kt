package dev.orbithash.coordinator.application.port

import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.ring.PartitionPlan
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.PhysicsParams

/**
 * Pedido de cálculo de forças de um tick.
 *
 * @property bodies posições e massas de **todos** os corpos; cada worker calcula só a sua partição.
 * @property addresses endereço gRPC de cada worker do plano.
 */
class ForceRequest(
    val tick: Long,
    val plan: PartitionPlan,
    val bodies: BodyArrays,
    val params: PhysicsParams,
    val addresses: Map<WorkerId, WorkerAddress>,
)
