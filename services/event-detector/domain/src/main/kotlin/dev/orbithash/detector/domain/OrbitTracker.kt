package dev.orbithash.detector.domain

import dev.orbithash.kernel.id.BodyId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sign

/**
 * Conta as voltas de cada corpo em torno do corpo mais massivo (a referência).
 *
 * Só acompanha corpos com massa abaixo de [massRatio] da referência. A cada quadro, soma a variação do
 * ângulo em torno da referência, desembrulhando os saltos de ±π do `atan2`; a cada 2π acumulados emite
 * uma volta e subtrai 2π. O instante da volta é interpolado entre os dois quadros, e o período é o
 * tempo simulado desde a volta anterior (ou desde o primeiro quadro do corpo). Se a referência mudar,
 * as contagens recomeçam.
 */
class OrbitTracker(
    private val massRatio: Double = DEFAULT_MASS_RATIO,
) {
    private var reference: BodyId? = null
    private val tracks = HashMap<BodyId, Track>()

    /** Voltas completadas neste quadro. */
    fun observe(frame: FrameData): List<PhysicalEvent.OrbitCompleted> {
        if (frame.size == 0) {
            reset()
            return emptyList()
        }
        val center = frame.masses.indices.maxBy { frame.masses[it] }
        if (frame.ids[center] != reference) {
            reset()
            reference = frame.ids[center]
        }
        tracks.keys.retainAll(frame.ids.toSet())
        val limit = frame.masses[center] * massRatio
        val orbits = ArrayList<PhysicalEvent.OrbitCompleted>()
        for (i in 0 until frame.size) {
            if (i == center || frame.masses[i] >= limit) continue
            val angle = atan2(frame.ys[i] - frame.ys[center], frame.xs[i] - frame.xs[center])
            val track = tracks[frame.ids[i]]
            if (track == null) {
                tracks[frame.ids[i]] = Track(angle, frame.simTime)
            } else {
                track.advance(angle, frame.simTime)?.let {
                    orbits +=
                        PhysicalEvent.OrbitCompleted(frame.ids[i], track.orbits, it)
                }
            }
        }
        return orbits
    }

    /** Esquece referência e contagens (universo novo). */
    fun reset() {
        reference = null
        tracks.clear()
    }

    private class Track(
        var lastAngle: Double,
        var lastTime: Double,
    ) {
        var accumulated = 0.0
        var orbits = 0
        var startedAt = lastTime

        /** Soma o novo ângulo e devolve o período, se completou uma volta. */
        fun advance(
            angle: Double,
            time: Double,
        ): Double? {
            var delta = angle - lastAngle
            if (delta > PI) delta -= FULL_TURN
            if (delta < -PI) delta += FULL_TURN
            val previousTime = lastTime
            accumulated += delta
            lastAngle = angle
            lastTime = time
            if (abs(accumulated) < FULL_TURN) return null
            val excess = abs(accumulated) - FULL_TURN
            val crossedAt = time - (time - previousTime) * (excess / abs(delta))
            accumulated -= sign(accumulated) * FULL_TURN
            orbits += 1
            val period = crossedAt - startedAt
            startedAt = crossedAt
            return period
        }
    }

    /** Valores padrão. */
    companion object {
        /** Só corpos com menos de 1% da massa da referência são acompanhados. */
        const val DEFAULT_MASS_RATIO = 0.01

        private const val FULL_TURN = 2 * PI
    }
}
