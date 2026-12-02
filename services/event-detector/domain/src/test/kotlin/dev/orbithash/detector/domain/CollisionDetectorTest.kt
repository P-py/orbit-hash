package dev.orbithash.detector.domain

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.Vector2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CollisionDetectorTest {
    private val detector = CollisionDetector()

    @Test
    fun `deve gerar exatamente um evento quando dois corpos se aproximam e ficam em contato no cooldown`() {
        val eventos =
            (0L..40L).flatMap { tick ->
                val x = 1.0 - tick * 0.05
                detector.detect(
                    quadro(
                        tick,
                        tick * 0.01,
                        listOf(Corpo("b", x, 0.0, vx = -5.0, raio = 0.1), Corpo("a", -x, 0.0, vx = 5.0, raio = 0.1)),
                    ),
                )
            }

        val colisao = eventos.single()
        assertEquals(BodyId("a"), colisao.bodyA)
        assertEquals(BodyId("b"), colisao.bodyB)
        assertEquals(10.0, colisao.relativeSpeed, 1e-12)
        assertEquals(Vector2(0.0, 0.0), colisao.position)
    }

    @Test
    fun `deve reportar o mesmo par de novo só depois de 60 ticks em contato`() {
        val juntos = listOf(Corpo("a", 0.0, 0.0, raio = 0.1), Corpo("b", 0.05, 0.0, raio = 0.1))

        val porTick = (0L..130L).map { detector.detect(quadro(it, 0.0, juntos)).size }

        assertEquals(listOf(0L, 60L, 120L), porTick.withIndex().filter { it.value == 1 }.map { it.index.toLong() })
    }

    @Test
    fun `não deve gerar evento para corpos próximos que não se tocam nem com menos de dois corpos`() {
        val vizinhos = listOf(Corpo("a", 0.0, 0.0, raio = 0.1), Corpo("b", 0.2, 0.0, raio = 0.1), Corpo("c", 5.0, 5.0))

        assertTrue(detector.detect(quadro(1, 0.0, vizinhos)).isEmpty())
        assertTrue(detector.detect(quadro(2, 0.0, vizinhos.take(1))).isEmpty())
    }

    @Test
    fun `deve esquecer os pares reportados quando é reiniciado`() {
        val juntos = listOf(Corpo("a", 0.0, 0.0, raio = 0.1), Corpo("b", 0.05, 0.0, raio = 0.1))
        detector.detect(quadro(5, 0.0, juntos))

        detector.reset()

        assertEquals(1, detector.detect(quadro(6, 0.0, juntos)).size)
    }
}
