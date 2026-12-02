package dev.orbithash.detector.domain

import dev.orbithash.kernel.id.BodyId
import kotlin.math.sqrt

/**
 * Detecta corpos que escaparam do sistema.
 *
 * Em relação ao centro de massa de todos os corpos, um corpo escapou quando está além do raio de escape
 * e tem energia específica positiva: `v²/2 − G·M_total/r > 0`. Cada corpo é reportado uma única vez.
 */
class EscapeDetector {
    private val reported = HashSet<BodyId>()

    /** Corpos que escaparam neste quadro e ainda não tinham sido reportados. */
    fun detect(frame: FrameData): List<PhysicalEvent.Escape> {
        reported.retainAll(frame.ids.toSet())
        val totalMass = frame.masses.sum()
        if (frame.size < 2 || totalMass <= 0.0) return emptyList()
        val cx = weighted(frame, frame.xs) / totalMass
        val cy = weighted(frame, frame.ys) / totalMass
        val cvx = weighted(frame, frame.vxs) / totalMass
        val cvy = weighted(frame, frame.vys) / totalMass
        val radius = if (frame.escapeRadius > 0.0) frame.escapeRadius else DEFAULT_ESCAPE_RADIUS
        val escapes = ArrayList<PhysicalEvent.Escape>()
        for (i in 0 until frame.size) {
            val dx = frame.xs[i] - cx
            val dy = frame.ys[i] - cy
            val distance = sqrt(dx * dx + dy * dy)
            if (distance <= radius || frame.ids[i] in reported) continue
            val dvx = frame.vxs[i] - cvx
            val dvy = frame.vys[i] - cvy
            val energy = (dvx * dvx + dvy * dvy) / 2 - frame.g * totalMass / distance
            if (energy <= 0.0) continue
            reported += frame.ids[i]
            escapes += PhysicalEvent.Escape(frame.ids[i], energy)
        }
        return escapes
    }

    /** Esquece os corpos reportados (universo novo). */
    fun reset() = reported.clear()

    private fun weighted(
        frame: FrameData,
        values: DoubleArray,
    ): Double {
        var sum = 0.0
        for (i in 0 until frame.size) sum += frame.masses[i] * values[i]
        return sum
    }

    /** Valores padrão. */
    companion object {
        /** Raio de escape usado quando o cenário não informa um. */
        const val DEFAULT_ESCAPE_RADIUS = 50.0
    }
}
