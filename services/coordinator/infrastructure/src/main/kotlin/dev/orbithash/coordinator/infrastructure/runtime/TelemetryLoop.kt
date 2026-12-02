package dev.orbithash.coordinator.infrastructure.runtime

import dev.orbithash.coordinator.application.metrics.PublishTelemetryUseCase
import kotlinx.coroutines.CancellationException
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

/** Publica periodicamente as métricas e a visão do cluster; uma falha numa rodada não para o laço. */
internal class TelemetryLoop(
    private val telemetry: PublishTelemetryUseCase,
    private val interval: Duration,
) : SmartLifecycle {
    private val log = LoggerFactory.getLogger(javaClass)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineName("telemetria"))

    @Volatile
    private var job: Job? = null

    override fun start() {
        job =
            scope.launch {
                while (isActive) {
                    delay(interval)
                    try {
                        telemetry.execute()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        log.warn("Falha ao publicar a telemetria do cluster", e)
                    }
                }
            }
    }

    override fun stop() {
        scope.cancel()
    }

    override fun isRunning(): Boolean = job?.isActive == true
}
