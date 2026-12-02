package dev.orbithash.gateway.infrastructure.runtime

import dev.orbithash.gateway.application.StalenessMonitor
import dev.orbithash.gateway.infrastructure.web.SessionHub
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

/**
 * Consulta o [StalenessMonitor] periodicamente e avisa todos os navegadores quando o coordenador fica
 * indisponível ou volta: `{"type":"coordinator","available":false|true}`.
 */
internal class StalenessLoop(
    private val monitor: StalenessMonitor,
    private val hub: SessionHub,
    private val interval: Duration,
) : SmartLifecycle {
    private val log = LoggerFactory.getLogger(javaClass)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineName("coordenador-vivo"))

    @Volatile
    private var job: Job? = null

    override fun start() {
        job =
            scope.launch {
                while (isActive) {
                    delay(interval)
                    checkOnce()
                }
            }
    }

    override fun stop() {
        scope.cancel()
    }

    override fun isRunning(): Boolean = job?.isActive == true

    /** Uma rodada: difunde a situação nova, se mudou. */
    fun checkOnce() {
        val available = monitor.check() ?: return
        if (available) log.info("Quadros do coordenador voltaram") else log.warn("Coordenador sem publicar quadros")
        hub.broadcast(message(available))
    }

    /** Mensagens da situação do coordenador. */
    companion object {
        /** JSON enviado aos navegadores. */
        fun message(available: Boolean) = "{\"type\":\"coordinator\",\"available\":$available}"
    }
}
