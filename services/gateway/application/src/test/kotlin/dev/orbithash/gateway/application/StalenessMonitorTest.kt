package dev.orbithash.gateway.application

import dev.orbithash.kernel.time.FixedTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StalenessMonitorTest {
    private val relogio = FixedTimeSource(10_000)
    private val monitor = StalenessMonitor(relogio)

    @Test
    fun `deve continuar disponível com 1,9 s sem quadro e ficar indisponível com 2,1 s`() {
        monitor.frameReceived()

        relogio.advanceBy(1_900)
        assertNull(monitor.check())
        assertTrue(monitor.available)

        relogio.advanceBy(200)
        assertEquals(false, monitor.check())
        assertFalse(monitor.available)
    }

    @Test
    fun `deve avisar cada mudança uma vez só e voltar a disponível quando chega um quadro`() {
        relogio.advanceBy(2_100)

        assertEquals(false, monitor.check())
        assertNull(monitor.check())

        monitor.frameReceived()
        assertEquals(true, monitor.check())
        assertNull(monitor.check())
    }
}
