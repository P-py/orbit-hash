package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.application.CoordinatorSettings
import dev.orbithash.coordinator.application.fixtures.CenariosFalsos
import dev.orbithash.coordinator.application.fixtures.CheckpointsFalsos
import dev.orbithash.coordinator.application.fixtures.EventosGravados
import dev.orbithash.coordinator.application.fixtures.cenarioAleatorio
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.command.CommandSequencer
import dev.orbithash.coordinator.domain.command.UserCommand
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.kernel.id.WorkerId
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class UniverseControlUseCasesTest {
    private val runtime = UniverseRuntime()
    private val cenarios = CenariosFalsos()
    private val sequenciador = CommandSequencer()
    private val eventos = EventosGravados()
    private val registro = WorkerRegistry()
    private val checkpoints = CheckpointsFalsos()
    private val carregar = LoadScenarioUseCase(runtime, cenarios, sequenciador, eventos, registro, checkpoints)
    private val restaurar = RestoreUniverseUseCase(runtime, checkpoints, sequenciador, eventos, registro, carregar)
    private val controle = ControlUniverseUseCase(runtime, registro)

    @Test
    fun `deve carregar o cenário no tick zero com o id do coordenador e continuar o seq quando um cenário é pedido`() =
        runTest {
            registro.register(WorkerId("w1"), WorkerAddress("h", 9095), "inc", now = 0)
            repeat(4) { sequenciador.offer(UserCommand.RemoveBody("c$it", "Ana", BodyId("x"))) }

            val status = carregar.execute(ScenarioId("figura-oito"), bodyCount = 3, seed = 9)

            assertEquals(Triple(ScenarioId("figura-oito"), 3, 9L), cenarios.pedidos.single())
            assertEquals(
                UniverseStatus(UniverseId("principal"), ScenarioId("figura-oito"), 0, 0.0, 3, RunState.RUNNING, 1),
                status,
            )
            assertEquals(4, runtime.withUniverse { it.lastCommandSeq })
            assertEquals(CoordinatorEvent.ScenarioLoaded(0, ScenarioId("figura-oito"), 3), eventos.eventos.single())
            assertEquals(listOf(0L), checkpoints.ticksSalvos)
            assertEquals(ScenarioId("figura-oito"), checkpoints.ultimo?.scenarioId)
            assertEquals(4, checkpoints.ultimo?.lastCommandSeq)
        }

    @Test
    fun `deve retomar do checkpoint e continuar a sequência de comandos quando há checkpoint salvo`() =
        runTest {
            checkpoints.ultimo = cenarioAleatorio(4).copy(tick = 300, lastCommandSeq = 41)

            val status = restaurar.execute()

            assertEquals(300, status.tick)
            assertEquals(42, sequenciador.offer(UserCommand.RemoveBody("c", "Ana", BodyId("x"))))
            assertEquals(CoordinatorEvent.UniverseRestored(300, lostTicks = null), eventos.eventos.single())
            assertEquals(true, runtime.withUniverse { it.needsInitialAccelerations })
        }

    @Test
    fun `deve carregar o cenário padrão quando não há checkpoint`() =
        runTest {
            val status = restaurar.execute()

            assertEquals(CoordinatorSettings().defaultScenario, cenarios.pedidos.single().first)
            assertEquals(5, status.bodyCount)
            assertEquals(CoordinatorEvent.ScenarioLoaded::class, eventos.eventos.single()::class)
            assertEquals(listOf(0L), checkpoints.ticksSalvos)
        }

    @Test
    fun `deve pausar, retomar e informar o status quando há universo carregado`() =
        runTest {
            carregar.execute(ScenarioId("sistema-solar"))

            val pausado = controle.pause()
            val retomado = controle.resume()

            assertEquals(RunState.PAUSED, pausado?.state)
            assertEquals(RunState.RUNNING, retomado?.state)
            assertEquals(retomado, controle.status())
        }

    @Test
    fun `deve devolver nada quando não há universo carregado`() =
        runTest {
            assertNull(controle.pause())
            assertNull(controle.resume())
            assertNull(controle.status())
        }

    @Test
    fun `deve rejeitar a configuração quando os limites não são positivos`() {
        assertFailsWith<IllegalArgumentException> { CoordinatorSettings(maxStateFramesPerSecond = 0) }
        assertFailsWith<IllegalArgumentException> { CoordinatorSettings(checkpointEveryTicks = 0) }
        assertFailsWith<IllegalArgumentException> { CoordinatorSettings(maxComputeAttempts = 0) }
    }
}
