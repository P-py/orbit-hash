package dev.orbithash.detector.domain

import dev.orbithash.kernel.id.BodyId
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EscapeDetectorTest {
    private val detector = EscapeDetector()
    private val estrela = Corpo("estrela", 0.0, 0.0, massa = 1.0)

    @Test
    fun `deve reportar uma única vez o corpo com velocidade de escape além do raio`() {
        val escape = sqrt(2.0 / 60.0)
        val eventos =
            (0..30).flatMap { passo ->
                val r = 40.0 + passo
                detector.detect(
                    quadro(passo.toLong(), 0.0, listOf(estrela, Corpo("cometa", r, 0.0, vx = escape * 1.5))),
                )
            }

        val evento = eventos.single()
        assertEquals(BodyId("cometa"), evento.bodyId)
        assertTrue(evento.specificEnergy > 0)
    }

    @Test
    fun `nunca deve reportar um corpo em órbita circular, mesmo além do raio`() {
        val circular = sqrt(1.0 / 60.0)

        val eventos =
            (0..20).flatMap {
                detector.detect(quadro(it.toLong(), 0.0, listOf(estrela, Corpo("planeta", 60.0, 0.0, vy = circular))))
            }

        assertTrue(eventos.isEmpty())
    }

    @Test
    fun `deve usar o raio de 50 quando o cenário não informa e reportar de novo depois de reiniciado`() {
        val rapido = listOf(estrela, Corpo("sonda", 55.0, 0.0, vx = 2.0))

        assertEquals(1, detector.detect(quadro(1, 0.0, rapido, raioDeEscape = 0.0)).size)
        assertTrue(detector.detect(quadro(2, 0.0, rapido, raioDeEscape = 0.0)).isEmpty())
        detector.reset()
        assertEquals(1, detector.detect(quadro(3, 0.0, rapido, raioDeEscape = 0.0)).size)
        assertTrue(detector.detect(quadro(4, 0.0, listOf(estrela))).isEmpty())
    }
}
