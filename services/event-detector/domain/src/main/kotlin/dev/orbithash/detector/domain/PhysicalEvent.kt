package dev.orbithash.detector.domain

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.Vector2

/** Acontecimento físico percebido pelo detector num quadro. */
sealed interface PhysicalEvent {
    /** Dois corpos se tocando; [position] é o ponto médio entre eles. */
    data class Collision(
        val bodyA: BodyId,
        val bodyB: BodyId,
        val position: Vector2,
        val relativeSpeed: Double,
    ) : PhysicalEvent

    /** Um corpo além do raio de escape com energia específica positiva: não volta mais. */
    data class Escape(
        val bodyId: BodyId,
        val specificEnergy: Double,
    ) : PhysicalEvent

    /** Um corpo completou mais uma volta em torno do corpo mais massivo, em [period] de tempo simulado. */
    data class OrbitCompleted(
        val bodyId: BodyId,
        val orbitNumber: Int,
        val period: Double,
    ) : PhysicalEvent
}
