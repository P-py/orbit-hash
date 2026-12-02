package dev.orbithash.coordinator.domain.universe

import dev.orbithash.coordinator.domain.command.CommandOutcome
import dev.orbithash.coordinator.domain.command.SequencedCommand
import dev.orbithash.coordinator.domain.command.UserCommand
import dev.orbithash.coordinator.domain.fixtures.PARAMETROS
import dev.orbithash.coordinator.domain.fixtures.umCorpo
import dev.orbithash.coordinator.domain.fixtures.umSnapshot
import dev.orbithash.coordinator.domain.fixtures.umUniverso
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.LeapfrogIntegrator
import dev.orbithash.physics.Vector2
import dev.orbithash.physics.VectorArrays
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class UniverseTest {
    private val sol = umCorpo("sun", mass = 10.0)
    private val terra = umCorpo("earth", position = Vector2(1.0, 0.0), velocity = Vector2(0.0, 3.0))

    @Test
    fun `deve criar o corpo com id da sequência e raio do tipo quando o comando de criação é válido`() {
        val universo = umUniverso(listOf(sol))

        val resultado = universo.apply(listOf(SequencedCommand(7, criar(BodyKind.ASTEROID))))

        val criado = universo.snapshot().bodies.last()
        assertEquals(CommandOutcome.Applied(7, criar(BodyKind.ASTEROID), "Ana criou um asteroide"), resultado.single())
        assertEquals(BodyId("u-7"), criado.id)
        assertEquals(Universe.spawnRadius(BodyKind.ASTEROID), criado.radius)
        assertEquals("Ana", criado.createdBy)
        assertEquals(7, universo.lastCommandSeq)
    }

    @Test
    fun `deve recusar a criação quando o universo já tem o máximo de corpos`() {
        val universo = umUniverso(listOf(sol, terra), maxBodies = 2)

        val resultado = universo.apply(listOf(SequencedCommand(1, criar(BodyKind.PLANET))))

        assertIs<CommandOutcome.Rejected>(resultado.single())
        assertEquals(2, universo.size)
    }

    @ParameterizedTest(name = "massa = {0}")
    @ValueSource(doubles = [0.0, -1.0, 2e6, Double.NaN])
    fun `deve recusar a criação quando a massa está fora do intervalo`(massa: Double) {
        val universo = umUniverso(listOf(sol))

        val resultado = universo.apply(listOf(SequencedCommand(1, criar(BodyKind.PLANET).copy(mass = massa))))

        assertIs<CommandOutcome.Rejected>(resultado.single())
        assertEquals(1, universo.size)
    }

    @Test
    fun `deve recusar a criação quando a posição não é finita`() {
        val universo = umUniverso(listOf(sol))

        val resultado =
            universo.apply(
                listOf(SequencedCommand(1, criar(BodyKind.PLANET).copy(position = Vector2(Double.NaN, 0.0)))),
            )

        assertIs<CommandOutcome.Rejected>(resultado.single())
    }

    @Test
    fun `deve recusar com motivo quando o impulso é para um corpo inexistente`() {
        val universo = umUniverso(listOf(sol))

        val resultado = universo.apply(listOf(SequencedCommand(3, impulso("asteroide-42", Vector2(1.0, 0.0)))))

        val recusado = assertIs<CommandOutcome.Rejected>(resultado.single())
        assertEquals("o corpo asteroide-42 não existe", recusado.reason)
        assertEquals(3, universo.lastCommandSeq)
    }

    @Test
    fun `deve somar o impulso à velocidade quando o corpo existe`() {
        val universo = umUniverso(listOf(sol, terra))

        universo.apply(listOf(SequencedCommand(1, impulso("earth", Vector2(0.5, -1.0)))))

        assertEquals(Vector2(0.5, 2.0), universo.snapshot().bodies[1].velocity)
    }

    @Test
    fun `deve recusar o impulso quando ele passa do limite`() {
        val universo = umUniverso(listOf(sol, terra))

        val resultado = universo.apply(listOf(SequencedCommand(1, impulso("earth", Vector2(40.0, 40.0)))))

        assertIs<CommandOutcome.Rejected>(resultado.single())
        assertEquals(Vector2(0.0, 3.0), universo.snapshot().bodies[1].velocity)
    }

    @Test
    fun `deve remover o corpo e manter os índices dos demais coerentes quando o comando de remoção é aplicado`() {
        val lua = umCorpo("moon", position = Vector2(2.0, 0.0))
        val universo = umUniverso(listOf(sol, terra, lua))

        val resultados =
            universo.apply(
                listOf(
                    SequencedCommand(1, UserCommand.RemoveBody("c1", "Ana", BodyId("earth"))),
                    SequencedCommand(2, impulso("moon", Vector2(0.0, 1.0))),
                    SequencedCommand(3, UserCommand.RemoveBody("c3", "Ana", BodyId("earth"))),
                ),
            )

        assertEquals(listOf(BodyId("sun"), BodyId("moon")), universo.bodyIds())
        assertEquals(Vector2(0.0, 1.0), universo.snapshot().bodies[1].velocity)
        assertIs<CommandOutcome.Applied>(resultados[0])
        assertIs<CommandOutcome.Rejected>(resultados[2])
    }

    @Test
    fun `deve avançar exatamente como o leapfrog quando um passo completo é executado`() {
        val universo = umUniverso(listOf(sol, terra))
        val iniciais = VectorArrays(doubleArrayOf(0.1, -1.0), doubleArrayOf(0.0, 0.2))
        val novas = VectorArrays(doubleArrayOf(0.2, -0.9), doubleArrayOf(0.1, 0.1))
        universo.primeAccelerations(iniciais)
        val esperado = universo.arrays()
        val velocidades = VectorArrays(doubleArrayOf(0.0, 0.0), doubleArrayOf(0.0, 3.0))
        LeapfrogIntegrator.halfKick(velocidades, iniciais, PARAMETROS.dt)
        LeapfrogIntegrator.drift(esperado, velocidades, PARAMETROS.dt)
        LeapfrogIntegrator.halfKick(velocidades, novas, PARAMETROS.dt)

        universo.halfKickAndDrift()
        universo.finalKick(novas)

        assertContentEquals(esperado.xs, universo.arrays().xs)
        assertContentEquals(esperado.ys, universo.arrays().ys)
        assertEquals(Vector2(velocidades.xs[1], velocidades.ys[1]), universo.snapshot().bodies[1].velocity)
        assertEquals(1, universo.tick)
        assertEquals(PARAMETROS.dt, universo.simTime)
    }

    @Test
    fun `deve voltar exatamente ao estado anterior quando o passo é desfeito`() {
        val universo = umUniverso(listOf(sol, terra))
        universo.primeAccelerations(VectorArrays(doubleArrayOf(1.0, -1.0), doubleArrayOf(1.0, -1.0)))
        val antes = universo.snapshot()

        universo.halfKickAndDrift()
        universo.abortStep()

        assertEquals(antes, universo.snapshot())
        assertEquals(0, universo.tick)
    }

    @Test
    fun `deve exigir as acelerações iniciais e um passo em andamento quando os métodos são chamados fora de ordem`() {
        val universo = umUniverso(listOf(sol, terra))

        assertTrue(universo.needsInitialAccelerations)
        assertFailsWith<IllegalStateException> { universo.halfKickAndDrift() }
        assertFailsWith<IllegalStateException> { universo.finalKick(VectorArrays.zeros(2)) }
        universo.primeAccelerations(VectorArrays.zeros(2))
        assertFalse(universo.needsInitialAccelerations)
        universo.halfKickAndDrift()
        assertFailsWith<IllegalStateException> { universo.apply(emptyList()) }
        assertFailsWith<IllegalArgumentException> { universo.finalKick(VectorArrays.zeros(3)) }
    }

    @Test
    fun `deve mudar de situação só nas transições válidas quando pausado, retomado ou sem workers`() {
        val universo = umUniverso(listOf(sol))

        universo.waitForWorkers()
        val esperando = universo.runState
        universo.resume()
        val continuaEsperando = universo.runState
        universo.workersAvailable()
        val rodando = universo.runState
        universo.pause()
        universo.workersAvailable()
        val pausado = universo.runState
        universo.resume()

        assertEquals(RunState.WAITING_FOR_WORKERS, esperando)
        assertEquals(RunState.WAITING_FOR_WORKERS, continuaEsperando)
        assertEquals(RunState.RUNNING, rodando)
        assertEquals(RunState.PAUSED, pausado)
        assertEquals(RunState.RUNNING, universo.runState)
    }

    @Test
    fun `deve preservar tick, corpos e último seq quando restaurado de um snapshot`() {
        val snapshot = umSnapshot(listOf(sol, terra), tick = 300, lastCommandSeq = 41)

        val restaurado = Universe.fromSnapshot(snapshot)

        assertEquals(snapshot, restaurado.snapshot())
        assertTrue(restaurado.needsInitialAccelerations)
    }

    @Test
    fun `deve rejeitar o snapshot quando há corpos com o mesmo identificador`() {
        assertFailsWith<IllegalArgumentException> { umUniverso(listOf(sol, sol)) }
    }

    @Test
    fun `deve recusar a criação quando o identificador gerado já existe`() {
        val universo = umUniverso(listOf(umCorpo("u-5")))

        val resultado = universo.apply(listOf(SequencedCommand(5, criar(BodyKind.MOON))))

        assertIs<CommandOutcome.Rejected>(resultado.single())
    }

    @Test
    fun `deve entregar uma cópia quando os arrays são pedidos`() {
        val universo = umUniverso(listOf(sol, terra))

        universo.arrays().xs[1] = 99.0

        assertEquals(1.0, universo.arrays().xs[1])
    }

    private fun criar(kind: BodyKind) =
        UserCommand.SpawnBody("c-spawn", "Ana", kind, 0.001, Vector2(3.0, 0.0), Vector2(0.0, 0.5), null)

    private fun impulso(
        id: String,
        deltaV: Vector2,
    ) = UserCommand.ApplyImpulse("c-imp", "Ana", BodyId(id), deltaV)
}
