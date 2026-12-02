package dev.orbithash.coordinator.infrastructure.runtime

import dev.orbithash.coordinator.application.membership.SweepDeadWorkersUseCase
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import org.springframework.context.SmartLifecycle
import kotlin.time.Duration

/** Varre periodicamente os workers sem heartbeat (detecção lenta de falhas). */
internal class SweepLoop(
    private val sweep: SweepDeadWorkersUseCase,
    private val interval: Duration,
) : SmartLifecycle {
    private val log = LoggerFactory.getLogger(javaClass)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineName("varredura-de-workers"))

    @Volatile
    private var job: Job? = null

    override fun start() {
        job =
            scope.launch {
                while (isActive) {
                    delay(interval)
                    sweep.execute().forEach { log.info("Worker {} declarado morto: {}", it.member.id, it.reason) }
                }
            }
    }

    override fun stop() {
        scope.cancel()
    }

    override fun isRunning(): Boolean = job?.isActive == true
}
