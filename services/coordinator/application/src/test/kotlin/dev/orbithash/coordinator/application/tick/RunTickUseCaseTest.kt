package dev.orbithash.coordinator.application.tick

import dev.orbithash.coordinator.application.command.CommandReceipts
import dev.orbithash.coordinator.application.command.ReceiveCommandUseCase
import dev.orbithash.coordinator.application.fixtures.CheckpointsFalsos
import dev.orbithash.coordinator.application.fixtures.EventosGravados
import dev.orbithash.coordinator.application.fixtures.QuadrosGravados
import dev.orbithash.coordinator.application.fixtures.RelogioDeParedeInstavel
import dev.orbithash.coordinator.application.fixtures.TrabalhadoresFalsos
import dev.orbithash.coordinator.application.fixtures.cenarioAleatorio
import dev.orbithash.coordinator.application.fixtures.simularLocalmente
import dev.orbithash.coordinator.application.metrics.MetricsAccumulator
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.command.CommandOutcome
import dev.orbithash.coordinator.domain.command.CommandSequencer
import dev.orbithash.coordinator.domain.command.UserCommand
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.coordinator.domain.universe.Universe
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.kernel.time.FixedTimeSource
import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.Vector2
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RunTickUseCaseTest {
    private val relogio = FixedTimeSource()
    private val runtime = UniverseRuntime()
    private val sequenciador = CommandSequencer()
    private val registro = WorkerRegistry()
    private val trabalhadores = TrabalhadoresFalsos()
    private val eventos = EventosGravados()
    private val quadros = QuadrosGravados()
    private val checkpoints = CheckpointsFalsos()
    private val metricas = MetricsAccumulator()
    private val recibos = CommandReceipts()
    private val caso =
        RunTickUseCase(
            runtime,
            sequenciador,
            registro,
            TickPorts(trabalhadores, quadros, eventos, checkpoints),
            metricas,
            relogio,
            receipts = recibos,
        )

    private val w1 = WorkerId("w1")
    private val w2 = WorkerId("w2")

    @Test
    fun `deve chegar exatamente às mesmas posições da simulação local quando 2 workers dividem o cálculo`() =
        runTest {
            val cenario = cenarioAleatorio(30)
            carregar(cenario)
            registrar("w1", "w2")

            repeat(20) { caso.execute() }

            val referencia = simularLocalmente(cenario, 20)
            assertIgualAReferencia(referencia.bodies, referencia.velocities.xs, referencia.velocities.ys)
            assertEquals(
                setOf(w1, w2),
                trabalhadores.pedidos
                    .last()
                    .plan.workers,
            )
            assertEquals(20, estado().tick)
        }

    @Test
    fun `deve recalcular as partições órfãs e publicar saída e rebalanceamento quando um worker falha`() =
        runTest {
            val cenario = cenarioAleatorio(30)
            carregar(cenario)
            registrar("w1", "w2")
            trabalhadores.falhando[w2] = "falha em ComputeForces: UNAVAILABLE"

            repeat(5) { caso.execute() }

            val referencia = simularLocalmente(cenario, 5)
            assertIgualAReferencia(referencia.bodies, referencia.velocities.xs, referencia.velocities.ys)
            assertNull(registro.member(w2))
            val saida = eventos.doTipo<CoordinatorEvent.WorkerLeft>().single()
            assertEquals("falha em ComputeForces: UNAVAILABLE", saida.departure.reason)
            val rebalanceamento = eventos.doTipo<CoordinatorEvent.RingRebalanced>().single()
            assertEquals("saída de w2", rebalanceamento.cause)
            assertEquals(30, rebalanceamento.stats.total)
        }

    @Test
    fun `deve esperar workers sem avançar o tick nem mover os corpos quando todos falham`() =
        runTest {
            carregar(cenarioAleatorio(10))
            registrar("w1", "w2")
            caso.execute()
            val antes = estado()
            trabalhadores.falhando[w1] = "queda"
            trabalhadores.falhando[w2] = "queda"

            val relatorio = caso.execute()

            assertEquals(TickReport.Aborted(RunState.WAITING_FOR_WORKERS, "nenhum worker disponível"), relatorio)
            assertEquals(antes, estado())
            assertEquals(RunState.WAITING_FOR_WORKERS, runtime.summary()?.state)
        }

    @Test
    fun `deve incluir o corpo criado no cálculo de forças do mesmo tick quando o comando chega antes do tick`() =
        runTest {
            carregar(cenarioAleatorio(10))
            registrar("w1", "w2")
            caso.execute()
            sequenciador.offer(
                UserCommand.SpawnBody("c1", "Ana", BodyKind.PLANET, 0.01, Vector2(1.0, 1.0), Vector2.ZERO, null),
            )

            caso.execute()

            val pedido = trabalhadores.pedidos.last()
            assertEquals(11, pedido.bodies.size)
            assertTrue(pedido.plan.workers.any { 10 in pedido.plan.indicesOf(it) })
            val aplicado =
                assertIs<CommandOutcome.Applied>(eventos.doTipo<CoordinatorEvent.CommandApplied>().single().outcome)
            assertEquals("Ana criou um planeta", aplicado.summary)
        }

    @Test
    fun `deve confirmar o comando à fila só no tick que o aplica, depois de publicar o resultado`() =
        runTest {
            carregar(cenarioAleatorio(10))
            val confirmacoes = mutableListOf<Int>()
            val receber = ReceiveCommandUseCase(sequenciador, recibos)
            receber.execute(UserCommand.RemoveBody("c1", "Ana", BodyId("inexistente"))) {
                confirmacoes += eventos.doTipo<CoordinatorEvent.CommandApplied>().size
            }

            caso.execute()
            val semWorkers = confirmacoes.toList()
            registrar("w1")
            caso.execute()

            assertEquals(emptyList(), semWorkers)
            assertEquals(listOf(1), confirmacoes)
            assertIs<CommandOutcome.Rejected>(eventos.doTipo<CoordinatorEvent.CommandApplied>().single().outcome)
        }

    @Test
    fun `deve avançar o tempo sem chamar os workers e publicar quadro vazio quando o universo não tem corpos`() =
        runTest {
            carregar(cenarioAleatorio(0))
            registrar("w1")

            val relatorios = List(3) { caso.execute() }

            assertEquals(3, assertIs<TickReport.Advanced>(relatorios.last()).tick)
            assertTrue(trabalhadores.pedidos.isEmpty())
            val quadro = quadros.quadros.single()
            assertTrue(quadro.snapshot.bodies.isEmpty())
        }

    @Test
    fun `deve calcular o primeiro corpo criado quando o universo começa vazio`() =
        runTest {
            carregar(cenarioAleatorio(0))
            registrar("w1")
            caso.execute()
            sequenciador.offer(
                UserCommand.SpawnBody("c1", "Ana", BodyKind.STAR, 1.0, Vector2.ZERO, Vector2.ZERO, null),
            )

            val relatorio = caso.execute()

            assertIs<TickReport.Advanced>(relatorio)
            assertEquals(listOf("u-1"), estado().bodies.map { it.id.value })
            val pedido = trabalhadores.pedidos.last()
            assertEquals(1, pedido.bodies.size)
        }

    @Test
    fun `deve publicar no máximo 20 quadros por segundo quando os ticks rodam a 60 por segundo`() =
        runTest {
            carregar(cenarioAleatorio(5))
            registrar("w1")

            repeat(60) {
                caso.execute()
                relogio.advanceBy(17)
            }

            assertTrue(quadros.quadros.size in 19..20, "quadros publicados em ~1 s: ${quadros.quadros.size}")
        }

    @Test
    fun `deve pedir checkpoint nos ticks múltiplos de 100 quando o universo avança`() =
        runTest {
            carregar(cenarioAleatorio(3))
            registrar("w1")

            repeat(200) { caso.execute() }

            assertEquals(listOf(100L, 200L), checkpoints.ticksSalvos)
        }

    @Test
    fun `deve continuar avançando e relatar a falha quando o pedido de checkpoint falha`() =
        runTest {
            carregar(cenarioAleatorio(3))
            registrar("w1")
            checkpoints.falhar = true

            val relatorios = List(101) { caso.execute() }

            val doTick100 = assertIs<TickReport.Advanced>(relatorios[99])
            assertEquals(100, doTick100.tick)
            assertEquals("banco indisponível", doTick100.checkpointFailure)
            assertEquals(101, assertIs<TickReport.Advanced>(relatorios[100]).tick)
        }

    @Test
    fun `deve ficar parado sem chamar os workers mas continuar publicando quadros quando pausado`() =
        runTest {
            carregar(cenarioAleatorio(5))
            registrar("w1")
            runtime.withUniverse { it.pause() }

            val relatorio = caso.execute()

            assertEquals(TickReport.Idle(RunState.PAUSED), relatorio)
            assertTrue(trabalhadores.pedidos.isEmpty())
            assertEquals(RunState.PAUSED, quadros.quadros.single().state)
        }

    @Test
    fun `deve informar que não há universo quando nada foi carregado`() =
        runTest {
            assertEquals(TickReport.NoUniverse, caso.execute())
        }

    @Test
    fun `deve esperar sem workers e voltar a rodar quando um worker se registra`() =
        runTest {
            carregar(cenarioAleatorio(5))

            val semWorkers = caso.execute()
            registrar("w1")
            val comWorker = caso.execute()

            assertEquals(TickReport.Idle(RunState.WAITING_FOR_WORKERS), semWorkers)
            assertIs<TickReport.Advanced>(comWorker)
        }

    @Test
    fun `deve publicar o rebalanceamento no tick seguinte quando um worker entra entre ticks`() =
        runTest {
            carregar(cenarioAleatorio(200))
            registrar("w1")
            caso.execute()

            registrar("w2")
            caso.execute()

            val rebalanceamento = eventos.doTipo<CoordinatorEvent.RingRebalanced>().single()
            assertEquals("entrada de w2", rebalanceamento.cause)
            assertTrue(rebalanceamento.stats.moved in 1 until 200)
        }

    @Test
    fun `deve desfazer o passo e continuar rodando quando as tentativas de cálculo se esgotam`() =
        runTest {
            carregar(cenarioAleatorio(5))
            registrar("w1")
            trabalhadores.omitirResultados = true

            val relatorio = caso.execute()

            assertEquals(TickReport.Aborted(RunState.RUNNING, "as tentativas de cálculo se esgotaram"), relatorio)
            assertEquals(3, trabalhadores.pedidos.size)
            assertEquals(0, estado().tick)
        }

    @Test
    fun `deve registrar métricas e colorir os corpos pelo dono quando o tick avança`() =
        runTest {
            carregar(cenarioAleatorio(40))
            registrar("w1", "w2")

            caso.execute()

            val porWorker = metricas.latestWorkerStats()
            assertEquals(40, porWorker.values.sumOf { it.assignedBodies })
            assertTrue(porWorker.values.all { it.lastComputeMillis == 2.0 })
            val cores = quadros.quadros.single().ownerColors
            assertEquals(setOf(0, 1), cores.toSet())
            val plano = registro.ring().plan(estado().bodies.map { it.id })
            plano.indicesOf(w1).forEach { assertEquals(registro.member(w1)?.colorIndex, cores[it]) }
        }

    @Test
    fun `deve continuar publicando quadros quando o relógio de parede volta no tempo`() =
        runTest {
            val relogioQueSalta = RelogioDeParedeInstavel()
            val casoComSalto =
                RunTickUseCase(
                    runtime,
                    sequenciador,
                    registro,
                    TickPorts(trabalhadores, quadros, eventos, checkpoints),
                    metricas,
                    relogioQueSalta,
                )
            carregar(cenarioAleatorio(5))
            registrar("w1")

            repeat(40) {
                casoComSalto.execute()
                relogioQueSalta.avancar(millis = 34, saltoDaParede = if (it == 10) -20_000 else 0)
            }

            assertTrue(quadros.quadros.size >= 19, "quadros publicados em ~1,4 s: ${quadros.quadros.size}")
        }

    private suspend fun carregar(snapshot: UniverseSnapshot) = runtime.replace(Universe.fromSnapshot(snapshot))

    private fun registrar(vararg nomes: String) =
        nomes.forEach { registro.register(WorkerId(it), WorkerAddress("10.0.0.1", 9095), "inc", relogio.nowMillis()) }

    private suspend fun estado(): UniverseSnapshot = assertNotNull(runtime.withUniverse { it.snapshot() })

    private suspend fun assertIgualAReferencia(
        posicoes: BodyArrays,
        vxs: DoubleArray,
        vys: DoubleArray,
    ) {
        val corpos = estado().bodies
        assertContentEquals(posicoes.xs, corpos.map { it.position.x }.toDoubleArray())
        assertContentEquals(posicoes.ys, corpos.map { it.position.y }.toDoubleArray())
        assertContentEquals(vxs, corpos.map { it.velocity.x }.toDoubleArray())
        assertContentEquals(vys, corpos.map { it.velocity.y }.toDoubleArray())
    }
}
