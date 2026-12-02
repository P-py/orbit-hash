package dev.orbithash.coordinator.infrastructure.runtime

import dev.orbithash.coordinator.application.control.RestoreUniverseUseCase
import dev.orbithash.coordinator.application.tick.RunTickUseCase
import dev.orbithash.coordinator.application.tick.TickReport
import dev.orbithash.coordinator.application.universe.UniverseRuntime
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
import kotlin.time.TimeSource as KotlinTimeSource

/**
 * Laço de ticks do coordenador, numa única corrotina: o único dono do universo durante os ticks.
 *
 * Ao iniciar, prepara o universo (checkpoint ou cenário padrão), tentando de novo enquanto o
 * scenario-service não responde, e só então chama [onUniverseReady] (que liga o consumo de comandos).
 * Depois executa ticks no ritmo alvo; se um tick demorar mais que o período (worker lento), o próximo
 * começa logo em seguida.
 */
internal class TickLoop(
    private val runTick: RunTickUseCase,
    private val restore: RestoreUniverseUseCase,
    private val runtime: UniverseRuntime,
    private val period: Duration,
    private val onUniverseReady: () -> Unit,
) : SmartLifecycle {
    private val log = LoggerFactory.getLogger(javaClass)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineName("laco-de-ticks"))
    private var lastReportType: Class<*>? = null

    @Volatile
    private var job: Job? = null

    override fun start() {
        job =
            scope.launch {
                prepareUniverse()
                onUniverseReady()
                while (isActive) {
                    val started = KotlinTimeSource.Monotonic.markNow()
                    tickSafely()
                    delay(period - started.elapsedNow())
                }
            }
    }

    override fun stop() {
        scope.cancel()
    }

    override fun isRunning(): Boolean = job?.isActive == true

    private suspend fun prepareUniverse() {
        var attempt = 0
        while (true) {
            try {
                val status = restore.execute()
                log.info(
                    "Universo pronto: cenário {} com {} corpos no tick {}",
                    status.scenarioId,
                    status.bodyCount,
                    status.tick,
                )
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                attempt += 1
                log.warn("Não foi possível preparar o universo (tentativa {}): {}", attempt, e.message)
                delay(RETRY_DELAY_MILLIS)
            }
        }
    }

    private suspend fun tickSafely() {
        try {
            report(runTick.execute())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.error("Erro inesperado no tick; o passo foi desfeito", e)
            runtime.withUniverse { it.abortStep() }
        }
    }

    private fun report(report: TickReport) {
        val changed = report.javaClass != lastReportType
        lastReportType = report.javaClass
        when (report) {
            is TickReport.Aborted -> if (changed) log.warn("Tick desfeito ({}): {}", report.state, report.reason)
            is TickReport.Idle -> if (changed) log.info("Universo parado: {}", report.state)
            is TickReport.Advanced -> {
                if (changed) log.info("Universo avançando (tick {})", report.tick)
                report.checkpointFailure?.let {
                    log.warn(
                        "Falha ao pedir o checkpoint do tick {}: {}",
                        report.tick,
                        it,
                    )
                }
                log.debug("Tick {} em {} ms", report.tick, report.durationMillis)
            }
            TickReport.NoUniverse -> Unit
        }
    }

    private companion object {
        const val RETRY_DELAY_MILLIS = 2_000L
    }
}
