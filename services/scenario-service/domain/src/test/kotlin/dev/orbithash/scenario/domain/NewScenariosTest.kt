package dev.orbithash.scenario.domain

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.Vector2
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class NewScenariosTest {
    private val catalogo = ScenarioCatalog.default()

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["estrelas-binarias", "colisao-de-galaxias", "nuvem-protoplanetaria"])
    fun `deve repetir o universo com a mesma semente e mudar com outra`(id: String) {
        val primeiro = gerar(id, semente = 5)

        assertEquals(primeiro, gerar(id, semente = 5))
        assertNotEquals(primeiro.bodies.map { it.position }, gerar(id, semente = 6).bodies.map { it.position })
    }

    @Test
    fun `deve ter duas estrelas em órbita mútua e seis planetas com momento total nulo nas binárias`() {
        val cenario = gerar("estrelas-binarias", semente = 0)

        val (a, b) = cenario.bodies
        val planetas = cenario.bodies.drop(2)
        assertEquals(listOf(BodyId("estrela-a"), BodyId("estrela-b")), listOf(a.id, b.id))
        assertEquals(1.0, (a.position - b.position).length(), 1e-12)
        assertEquals(sqrt(0.5), a.velocity.length(), 1e-4)
        assertEquals(
            listOf(3.0, 3.5, 4.0, 4.5, 5.0, 5.5),
            planetas.map { it.position.length() }.map {
                Math.round(
                    it * 10,
                ) /
                    10.0
            },
        )
        assertTrue(planetas.all { it.kind == BodyKind.PLANET })
        assertEquals(sqrt(2 * 9 / Math.pow(9 + 1e-4, 1.5)), planetas.first().velocity.length(), 1e-12)
        assertTrue(momento(cenario.bodies).length() < 1e-12)
        assertEquals(1.0, cenario.params.g)
        assertEquals(0.01, cenario.params.softening)
    }

    @ParameterizedTest(name = "N = {0}")
    @ValueSource(ints = [1, 7, 1_000])
    fun `deve dividir as N estrelas entre dois discos de raio 1 a 10 em volta dos buracos negros`(n: Int) {
        val cenario = assertIs<BuildResult.Built>(catalogo.build(ScenarioId("colisao-de-galaxias"), n, 0)).scenario

        val buracos = cenario.bodies.filter { it.kind == BodyKind.BLACK_HOLE }
        val estrelas = cenario.bodies.filter { it.kind == BodyKind.STAR }
        assertEquals(n, estrelas.size)
        assertEquals(listOf(Vector2(-30.0, -8.0), Vector2(30.0, 8.0)), buracos.map { it.position })
        assertEquals(listOf(Vector2(1.5, 0.0), Vector2(-1.5, 0.0)), buracos.map { it.velocity })
        assertEquals((n + 1) / 2, estrelas.count { it.id.value.startsWith("estrela-a-") })
        estrelas.forEach {
            val buraco = if (it.id.value.startsWith("estrela-a-")) buracos[0] else buracos[1]
            assertTrue((it.position - buraco.position).length() in 1.0..10.0, "${it.id} fora do disco")
        }
        assertEquals(200.0, cenario.escapeRadius)
    }

    @Test
    fun `deve dar às estrelas da galáxia a velocidade circular amortecida somada à do disco`() {
        val cenario = gerar("colisao-de-galaxias", semente = 0)

        val buraco = cenario.bodies.first()
        val estrela = cenario.bodies[1]
        val relativa = estrela.velocity - buraco.velocity
        val r = (estrela.position - buraco.position).length()
        val esperada = sqrt(1_000 * r * r / Math.pow(r * r + 0.25, 1.5))
        assertEquals(esperada, relativa.length(), 1e-9)
        assertEquals(0.0, relativa.dot(estrela.position - buraco.position), 1e-9)
    }

    @ParameterizedTest(name = "N = {0}")
    @ValueSource(ints = [1, 800, 3_000])
    fun `deve pôr N corpos entre os raios 5 e 40 com velocidade circular de ruído até 5 por cento na nuvem`(n: Int) {
        val cenario = assertIs<BuildResult.Built>(catalogo.build(ScenarioId("nuvem-protoplanetaria"), n, 0)).scenario

        val corpos = cenario.bodies.drop(1)
        assertEquals(BodyId("estrela"), cenario.bodies.first().id)
        assertEquals(n, corpos.size)
        corpos.forEach {
            val r = it.position.length()
            val circular = sqrt(1_000 * r * r / Math.pow(r * r + 0.0025, 1.5))
            assertTrue(r in 5.0..40.0, "${it.id} a $r")
            assertTrue(it.velocity.length() / circular in 0.95..1.05, "${it.id} com ruído demais")
        }
        assertTrue(momento(cenario.bodies).length() < 1e-9)
    }

    @Test
    fun `deve usar a quantidade padrão de cada cenário quando o pedido não informa`() {
        assertEquals(8, gerar("estrelas-binarias", semente = 0).bodies.size)
        assertEquals(1_002, gerar("colisao-de-galaxias", semente = 0).bodies.size)
        assertEquals(801, gerar("nuvem-protoplanetaria", semente = 0).bodies.size)
        assertEquals(2_001, gerar("benchmark", semente = 0).bodies.size)
    }

    @Test
    fun `deve ignorar a semente pedida e limitar N entre 500 e 10000 no benchmark`() {
        val benchmark = ScenarioId("benchmark")

        val padrao = assertIs<BuildResult.Built>(catalogo.build(benchmark, 600, 0)).scenario
        val outraSemente = assertIs<BuildResult.Built>(catalogo.build(benchmark, 600, 99)).scenario
        val pequeno = assertIs<BuildResult.Built>(catalogo.build(benchmark, 10, 0)).scenario
        val grande = assertIs<BuildResult.Built>(catalogo.build(benchmark, 20_000, 0)).scenario
        val nuvem = assertIs<BuildResult.Built>(catalogo.build(ScenarioId("nuvem-protoplanetaria"), 600, 42)).scenario

        assertEquals(padrao, outraSemente)
        assertEquals(benchmark, padrao.scenarioId)
        assertEquals(nuvem.bodies, padrao.bodies)
        assertEquals(nuvem.params, padrao.params)
        assertEquals(501, pequeno.bodies.size)
        assertEquals(10_001, grande.bodies.size)
    }

    private fun gerar(
        id: String,
        semente: Long,
    ): GeneratedScenario = assertIs<BuildResult.Built>(catalogo.build(ScenarioId(id), 0, semente)).scenario

    private fun momento(corpos: List<Body>) =
        corpos.fold(Vector2.ZERO) { soma, corpo ->
            soma +
                corpo.velocity * corpo.mass
        }
}
