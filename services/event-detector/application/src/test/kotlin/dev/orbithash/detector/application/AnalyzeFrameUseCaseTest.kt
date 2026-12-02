package dev.orbithash.detector.application

import dev.orbithash.detector.domain.FrameData
import dev.orbithash.detector.domain.PhysicalEvent
import dev.orbithash.kernel.id.BodyId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnalyzeFrameUseCaseTest {
    private val publicados = mutableListOf<Pair<Long, List<PhysicalEvent>>>()
    private val casoDeUso =
        AnalyzeFrameUseCase(
            PhysicalEventPublisherPort { tick, eventos ->
                publicados +=
                    tick to eventos
            },
        )

    @Test
    fun `deve publicar colisão e escape do quadro e ignorar um quadro repetido do mesmo tick`() {
        val eventos = casoDeUso.execute(quadro(10))

        assertEquals(
            setOf(PhysicalEvent.Collision::class, PhysicalEvent.Escape::class),
            eventos.map { it::class }.toSet(),
        )
        assertEquals(listOf(10L to eventos), publicados)
        assertTrue(casoDeUso.execute(quadro(10)).isEmpty())
        assertTrue(casoDeUso.execute(quadro(11)).isEmpty())
        assertEquals(1, publicados.size)
    }

    @Test
    fun `deve zerar os detectores quando o tick volta atrás`() {
        casoDeUso.execute(quadro(500))

        val antes = publicados.single().second
        val depois = casoDeUso.execute(quadro(0))

        assertEquals(3, antes.size)
        assertEquals(antes, depois)
        assertEquals(listOf(500L, 0L), publicados.map { it.first })
    }

    private fun quadro(tick: Long) =
        FrameData(
            tick,
            tick * 0.01,
            1.0,
            50.0,
            listOf(BodyId("sol"), BodyId("a"), BodyId("b")),
            doubleArrayOf(0.0, 80.0, 80.05),
            doubleArrayOf(0.0, 0.0, 0.0),
            doubleArrayOf(0.0, 3.0, 3.0),
            doubleArrayOf(0.0, 0.0, 0.0),
            doubleArrayOf(1.0, 1e-6, 1e-6),
            doubleArrayOf(0.1, 0.1, 0.1),
        )
}
