package dev.orbithash.coordinator.application.metrics

import dev.orbithash.kernel.id.WorkerId

/**
 * Acumula as medidas dos ticks numa janela de tempo e as resume em [TickMetrics].
 *
 * O laço de ticks registra cada tick com [record]; quem publica as métricas chama [closeWindowIfElapsed]
 * periodicamente. Também guarda a situação de cada worker no último tick ([latestWorkerStats]) para o
 * painel do cluster. É seguro para várias threads.
 */
class MetricsAccumulator(
    private val windowMillis: Long = DEFAULT_WINDOW_MILLIS,
) {
    private val lock = Any()
    private var windowStart: Long? = null
    private var ticks = 0
    private var totalTickMillis = 0.0
    private var totalOverheadMillis = 0.0
    private var commands = 0
    private var bodies = 0
    private val computeTotals = HashMap<WorkerId, Double>()
    private val computeCounts = HashMap<WorkerId, Int>()
    private var latest: Map<WorkerId, WorkerStats> = emptyMap()

    /** Registra um tick que terminou em [now]. */
    fun record(
        sample: TickSample,
        now: Long,
    ) = synchronized(lock) {
        if (windowStart == null) windowStart = now
        ticks += 1
        totalTickMillis += sample.durationMillis
        totalOverheadMillis += sample.durationMillis - (sample.computeMillisByWorker.values.maxOrNull() ?: 0.0)
        commands += sample.commands
        bodies = sample.bodies
        sample.computeMillisByWorker.forEach { (worker, millis) ->
            computeTotals.merge(worker, millis, Double::plus)
            computeCounts.merge(worker, 1, Int::plus)
        }
        latest =
            sample.assignedByWorker.mapValues { (worker, assigned) ->
                WorkerStats(assigned, sample.computeMillisByWorker[worker] ?: 0.0)
            }
    }

    /**
     * Fecha a janela se ela já durou [windowMillis] e começa outra.
     *
     * @return as métricas da janela fechada, ou `null` se ela ainda não terminou (ou nunca começou).
     */
    fun closeWindowIfElapsed(now: Long): TickMetrics? =
        synchronized(lock) {
            val start = windowStart ?: return null
            val elapsed = now - start
            if (elapsed < windowMillis) return null
            val metrics =
                TickMetrics(
                    ticksPerSecond = ticks * MILLIS_PER_SECOND / elapsed,
                    avgTickMillis = average(totalTickMillis, ticks),
                    avgOverheadMillis = average(totalOverheadMillis, ticks),
                    computeMillisByWorker =
                        computeTotals.mapValues { (worker, total) ->
                            total /
                                computeCounts.getValue(worker)
                        },
                    bodies = bodies,
                    workers = latest.size,
                    commands = commands,
                )
            reset(now)
            metrics
        }

    /** Corpos atribuídos e último tempo de cálculo de cada worker do último tick. */
    fun latestWorkerStats(): Map<WorkerId, WorkerStats> = synchronized(lock) { latest }

    private fun reset(now: Long) {
        windowStart = now
        ticks = 0
        totalTickMillis = 0.0
        totalOverheadMillis = 0.0
        commands = 0
        computeTotals.clear()
        computeCounts.clear()
    }

    private fun average(
        total: Double,
        count: Int,
    ) = if (count == 0) 0.0 else total / count

    companion object {
        /** Duração padrão da janela de métricas. */
        const val DEFAULT_WINDOW_MILLIS = 1_000L
        private const val MILLIS_PER_SECOND = 1_000.0
    }
}
