package dev.orbithash.detector.application

import dev.orbithash.detector.domain.CollisionDetector
import dev.orbithash.detector.domain.EscapeDetector
import dev.orbithash.detector.domain.FrameData
import dev.orbithash.detector.domain.OrbitTracker
import dev.orbithash.detector.domain.PhysicalEvent

/**
 * Passa cada quadro pelos três detectores e publica os eventos encontrados.
 *
 * Um quadro com o mesmo tick do anterior (universo pausado ou sem workers) é ignorado. Um tick menor
 * que o anterior indica universo novo (cenário carregado ou restaurado de um checkpoint) e zera o estado
 * dos detectores. Não é reentrante: deve ser chamado por um único consumidor, na ordem dos quadros.
 */
class AnalyzeFrameUseCase(
    private val publisher: PhysicalEventPublisherPort,
    private val collisions: CollisionDetector = CollisionDetector(),
    private val escapes: EscapeDetector = EscapeDetector(),
    private val orbits: OrbitTracker = OrbitTracker(),
) {
    private var lastTick: Long? = null

    /** Analisa o quadro e devolve os eventos publicados. */
    fun execute(frame: FrameData): List<PhysicalEvent> {
        val previous = lastTick
        if (previous == frame.tick) return emptyList()
        if (previous != null && frame.tick < previous) {
            collisions.reset()
            escapes.reset()
            orbits.reset()
        }
        lastTick = frame.tick
        val events = collisions.detect(frame) + escapes.detect(frame) + orbits.observe(frame)
        if (events.isNotEmpty()) publisher.publish(frame.tick, events)
        return events
    }
}
