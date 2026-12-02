package dev.orbithash.coordinator.domain.ring

import dev.orbithash.kernel.id.WorkerId

/**
 * Nó virtual do anel, como a interface o desenha.
 *
 * @property angle posição no anel normalizada em `[0, 1)`.
 */
data class RingPoint(
    val workerId: WorkerId,
    val angle: Double,
)
