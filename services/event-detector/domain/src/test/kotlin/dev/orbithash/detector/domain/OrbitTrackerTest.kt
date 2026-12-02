package dev.orbithash.detector.domain

import dev.orbithash.kernel.id.BodyId
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OrbitTrackerTest {
    private val tracker = OrbitTracker()
    private val periodo = 2 * PI

    @ParameterizedTest(name = "sentido {0}")
    @ValueSource(ints = [1, -1])
    fun `deve gerar um evento por volta com o período analítico quando a órbita é amostrada em 40 quadros`(
        sentido: Int,
    ) {
        val eventos =
            (0..121).flatMap { k ->
                val angulo = sentido * 2 * PI * k / 40 + 0.3
                val tempo = periodo * k / 40
                tracker.observe(
                    quadro(
                        k.toLong(),
                        tempo,
                        listOf(Corpo("sol", 0.0, 0.0, massa = 1.0), Corpo("terra", cos(angulo), sin(angulo))),
                    ),
                )
            }

        assertEquals(listOf(1, 2, 3), eventos.map { it.orbitNumber })
        assertTrue(eventos.all { it.bodyId == BodyId("terra") })
        eventos.forEach { assertEquals(periodo, it.period, periodo * 0.05) }
    }

    @Test
    fun `não deve acompanhar corpos com 1 por cento ou mais da massa da referência`() {
        val eventos =
            (0..45).flatMap { k ->
                val angulo = 2 * PI * k / 40
                tracker.observe(
                    quadro(
                        k.toLong(),
                        k.toDouble(),
                        listOf(Corpo("a", 0.0, 0.0, massa = 1.0), Corpo("b", cos(angulo), sin(angulo), massa = 0.01)),
                    ),
                )
            }

        assertTrue(eventos.isEmpty())
    }

    @Test
    fun `deve recomeçar a contagem quando a referência muda ou o universo fica vazio`() {
        fun volta(
            k: Int,
            referencia: String,
        ): List<PhysicalEvent.OrbitCompleted> {
            val angulo = 2 * PI * k / 40
            return tracker.observe(
                quadro(
                    k.toLong(),
                    k.toDouble(),
                    listOf(Corpo(referencia, 0.0, 0.0, massa = 1.0), Corpo("lua", cos(angulo), sin(angulo))),
                ),
            )
        }

        val antes = (0..30).flatMap { volta(it, "sol") }
        val depois = (31..60).flatMap { volta(it, "outro-sol") }
        tracker.observe(quadro(61, 61.0, emptyList()))
        val aposVazio = (62..92).flatMap { volta(it, "outro-sol") }

        assertTrue(antes.isEmpty())
        assertTrue(depois.isEmpty())
        assertTrue(aposVazio.isEmpty())
    }
}
