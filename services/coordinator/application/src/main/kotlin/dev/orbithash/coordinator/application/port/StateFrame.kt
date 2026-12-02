package dev.orbithash.coordinator.application.port

import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot

/**
 * Quadro de estado difundido aos consumidores.
 *
 * @property ownerColors cor do worker dono de cada corpo, na ordem de `snapshot.bodies`; `-1` quando
 *   não há worker no anel.
 */
class StateFrame(
    val snapshot: UniverseSnapshot,
    val state: RunState,
    val publishedAtMillis: Long,
    val ownerColors: IntArray,
)
