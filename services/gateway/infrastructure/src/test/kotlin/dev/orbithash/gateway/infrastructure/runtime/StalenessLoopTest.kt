package dev.orbithash.gateway.infrastructure.runtime

import dev.orbithash.gateway.application.StalenessMonitor
import dev.orbithash.gateway.infrastructure.web.SessionHub
import dev.orbithash.kernel.time.FixedTimeSource
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds

class StalenessLoopTest {
    private val relogio = FixedTimeSource()
    private val monitor = StalenessMonitor(relogio)
    private val hub = mockk<SessionHub>(relaxed = true)
    private val laco = StalenessLoop(monitor, hub, 500.milliseconds)

    @Test
    fun `deve difundir só as mudanças da situação do coordenador`() {
        laco.checkOnce()
        relogio.advanceBy(2_500)
        laco.checkOnce()
        laco.checkOnce()
        monitor.frameReceived()
        laco.checkOnce()

        verify(exactly = 1) { hub.broadcast("""{"type":"coordinator","available":false}""") }
        verify(exactly = 1) { hub.broadcast("""{"type":"coordinator","available":true}""") }
    }
}
