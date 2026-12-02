package dev.orbithash.worker.application

import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.PhysicsParams

/**
 * Fatia de cálculo recebida do coordenador.
 *
 * @property bodies posições e massas de todos os corpos do universo.
 * @property targets índices dos corpos sob responsabilidade deste worker.
 */
class ForceTask(
    val bodies: BodyArrays,
    val targets: IntArray,
    val params: PhysicsParams,
)
