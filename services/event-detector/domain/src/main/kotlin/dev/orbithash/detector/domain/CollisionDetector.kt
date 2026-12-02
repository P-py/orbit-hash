package dev.orbithash.detector.domain

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.SpatialHashGrid
import dev.orbithash.physics.Vector2
import kotlin.math.sqrt

/**
 * Detecta corpos se tocando.
 *
 * Os pares candidatos vêm do [SpatialHashGrid] (células de 2 × o maior raio), e a colisão se confirma
 * com `dist² < (rᵢ + rⱼ)²`. Um par já reportado só é reportado de novo depois de [cooldownTicks] ticks,
 * mesmo que continue em contato.
 */
class CollisionDetector(
    private val cooldownTicks: Long = DEFAULT_COOLDOWN_TICKS,
) {
    private val reportedAt = HashMap<Pair<BodyId, BodyId>, Long>()

    /** Colisões do quadro que não estão em cooldown. */
    fun detect(frame: FrameData): List<PhysicalEvent.Collision> {
        reportedAt.values.removeIf { frame.tick - it >= cooldownTicks }
        if (frame.size < 2) return emptyList()
        val grid = SpatialHashGrid.build(frame.xs, frame.ys, SpatialHashGrid.cellSizeFor(frame.radii))
        return grid.candidatePairs().mapNotNull { (i, j) -> collision(frame, i, j) }
    }

    /** Esquece os pares reportados (universo novo). */
    fun reset() = reportedAt.clear()

    private fun collision(
        frame: FrameData,
        i: Int,
        j: Int,
    ): PhysicalEvent.Collision? {
        val dx = frame.xs[j] - frame.xs[i]
        val dy = frame.ys[j] - frame.ys[i]
        val reach = frame.radii[i] + frame.radii[j]
        if (dx * dx + dy * dy >= reach * reach) return null
        val (a, b) = listOf(frame.ids[i], frame.ids[j]).sortedBy { it.value }
        if ((a to b) in reportedAt) return null
        reportedAt[a to b] = frame.tick
        val dvx = frame.vxs[j] - frame.vxs[i]
        val dvy = frame.vys[j] - frame.vys[i]
        val middle = Vector2((frame.xs[i] + frame.xs[j]) / 2, (frame.ys[i] + frame.ys[j]) / 2)
        return PhysicalEvent.Collision(a, b, middle, sqrt(dvx * dvx + dvy * dvy))
    }

    /** Valores padrão. */
    companion object {
        /** Ticks até um mesmo par poder ser reportado de novo. */
        const val DEFAULT_COOLDOWN_TICKS = 60L
    }
}
