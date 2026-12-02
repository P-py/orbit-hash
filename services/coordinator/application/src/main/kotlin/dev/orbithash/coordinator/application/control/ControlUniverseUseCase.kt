package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry

/**
 * Pausa, retoma e consulta o universo.
 *
 * Pausar e retomar esperam o tick em andamento terminar; consultar o status não espera.
 * Todas as operações devolvem `null` se ainda não há universo carregado.
 */
class ControlUniverseUseCase(
    private val runtime: UniverseRuntime,
    private val registry: WorkerRegistry,
) {
    /** Pausa o laço de ticks. */
    suspend fun pause(): UniverseStatus? = runtime.withUniverse { it.pause() }?.let { status() }

    /** Retoma um universo pausado. */
    suspend fun resume(): UniverseStatus? = runtime.withUniverse { it.resume() }?.let { status() }

    /** Situação atual do universo. */
    fun status(): UniverseStatus? = runtime.summary()?.let { UniverseStatus.of(it, registry.ring().workers.size) }
}
