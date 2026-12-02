package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.Vector2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ScenarioCatalogTest {
    private val catalogo = ScenarioCatalog.default()
    private val sistemaSolar = ScenarioId("sistema-solar")

    @Test
    fun `deve gerar o mesmo universo quando a semente se repete`() {
        val primeiro = gerar(sistemaSolar, seed = 7)

        val segundo = gerar(sistemaSolar, seed = 7)

        assertEquals(primeiro, segundo)
    }

    @Test
    fun `deve gerar posições diferentes quando a semente muda`() {
        val primeiro = gerar(sistemaSolar, seed = 7)

        val segundo = gerar(sistemaSolar, seed = 8)

        assertNotEquals(primeiro.bodies.map { it.position }, segundo.bodies.map { it.position })
    }

    @Test
    fun `deve ter o Sol, 8 planetas e 150 asteroides com momento total nulo quando gera o Sistema Solar`() {
        val cenario = gerar(sistemaSolar, seed = 0)

        val momento = cenario.bodies.fold(Vector2.ZERO) { soma, corpo -> soma + corpo.velocity * corpo.mass }
        assertEquals(159, cenario.bodies.size)
        assertEquals(BodyId("sun"), cenario.bodies.first().id)
        assertEquals(8, cenario.bodies.count { it.kind == BodyKind.PLANET })
        assertEquals(150, cenario.bodies.count { it.kind == BodyKind.ASTEROID })
        assertTrue(momento.length() < 1e-12, "momento total: $momento")
        assertEquals(4 * Math.PI * Math.PI, cenario.params.g)
    }

    @Test
    fun `deve colocar os planetas na distância e na velocidade circular da tabela quando gera o Sistema Solar`() {
        val terra = gerar(sistemaSolar, seed = 0).bodies.single { it.id == BodyId("earth") }

        assertEquals(1.0, terra.position.length(), 1e-12)
        assertEquals(2 * Math.PI, terra.velocity.length(), 1e-12)
        assertEquals(0.0, terra.position.dot(terra.velocity), 1e-12)
        val cinturao = gerar(sistemaSolar, seed = 0).bodies.filter { it.kind == BodyKind.ASTEROID }
        assertTrue(cinturao.all { it.position.length() in 2.2..3.2 })
    }

    @Test
    fun `deve usar exatamente as condições iniciais da tabela quando gera a figura-oito`() {
        val cenario = gerar(ScenarioId("figura-oito"), seed = 0)

        val (a, b, c) = cenario.bodies
        assertEquals(Vector2(-0.97000436, 0.24308753), a.position)
        assertEquals(Vector2(0.97000436, -0.24308753), b.position)
        assertEquals(Vector2.ZERO, c.position)
        assertEquals(Vector2(-0.93240737, -0.86473146), c.velocity)
        assertEquals(-c.velocity / 2.0, a.velocity)
        assertEquals(a.velocity, b.velocity)
        assertEquals(0.0, cenario.params.softening)
    }

    @Test
    fun `deve informar que o cenário não existe quando o id é desconhecido`() {
        val resultado = catalogo.build(ScenarioId("buraco-de-minhoca"), 0, 0)

        assertEquals(BuildResult.ScenarioNotFound(ScenarioId("buraco-de-minhoca")), resultado)
    }

    @Test
    fun `deve gerar um universo sem corpos nas unidades do Sistema Solar quando o cenário é vazio`() {
        val vazio = gerar(ScenarioId("vazio"), seed = 0)

        assertTrue(vazio.bodies.isEmpty())
        assertEquals(gerar(sistemaSolar, seed = 0).params, vazio.params)
        assertEquals(60.0, vazio.escapeRadius)
    }

    @Test
    fun `deve listar os cenários na ordem de cadastro`() {
        val ids = catalogo.list().map { it.id.value }

        assertEquals(
            listOf(
                "sistema-solar",
                "estrelas-binarias",
                "figura-oito",
                "colisao-de-galaxias",
                "nuvem-protoplanetaria",
                "vazio",
                "benchmark",
            ),
            ids,
        )
    }

    @Test
    fun `deve rejeitar o catálogo quando dois geradores têm o mesmo id`() {
        assertFailsWith<IllegalArgumentException> {
            ScenarioCatalog(
                listOf(FigureEightGenerator(), FigureEightGenerator()),
            )
        }
    }

    private fun gerar(
        id: ScenarioId,
        seed: Long,
    ): GeneratedScenario = assertIs<BuildResult.Built>(catalogo.build(id, 0, seed)).scenario
}
