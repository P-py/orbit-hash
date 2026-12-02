package dev.orbithash.physics.fixtures

import dev.orbithash.physics.GravityKernel
import dev.orbithash.physics.LeapfrogIntegrator
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.VectorArrays

/**
 * Simulação local completa (sem distribuição), que compõe kernel e integrador num tick KDK.
 *
 * As acelerações iniciais são calculadas na criação, como o coordenador faz ao carregar um cenário.
 *
 * @property sistema corpos e velocidades, alterados a cada [passo].
 * @property params parâmetros físicos.
 */
class Simulacao(
    val sistema: SistemaDeTeste,
    val params: PhysicsParams,
) {
    private val todos = IntArray(sistema.bodies.size) { it }
    private val accelerations = VectorArrays.zeros(sistema.bodies.size)

    init {
        GravityKernel.accelerations(sistema.bodies, todos, params, accelerations)
    }

    /** Avança um tick: meio *kick*, *drift*, novas acelerações e meio *kick*. */
    fun passo() {
        LeapfrogIntegrator.halfKick(sistema.velocities, accelerations, params.dt)
        LeapfrogIntegrator.drift(sistema.bodies, sistema.velocities, params.dt)
        GravityKernel.accelerations(sistema.bodies, todos, params, accelerations)
        LeapfrogIntegrator.halfKick(sistema.velocities, accelerations, params.dt)
    }
}
