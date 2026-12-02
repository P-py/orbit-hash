package dev.orbithash.coordinator.application.membership

import dev.orbithash.coordinator.application.fixtures.EventosGravados
import dev.orbithash.coordinator.application.fixtures.RelogioDeParedeInstavel
import dev.orbithash.coordinator.application.fixtures.cenarioAleatorio
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.coordinator.domain.universe.Universe
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.kernel.time.FixedTimeSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MembershipUseCasesTest {
    private val relogio = FixedTimeSource()
    private val registro = WorkerRegistry()
    private val eventos = EventosGravados()
    private val runtime = UniverseRuntime()
    private val registrar = RegisterWorkerUseCase(registro, eventos, runtime, relogio)
    private val heartbeat = HeartbeatUseCase(registro, relogio)
    private val descadastrar = DeregisterWorkerUseCase(registro, eventos, runtime)
    private val varrer = SweepDeadWorkersUseCase(registro, eventos, runtime, relogio)
    private val w1 = WorkerId("w1")
    private val endereco = WorkerAddress("10.0.0.7", 9095)

    @Test
    fun `deve publicar a entrada com o tick atual só na primeira vez quando o worker se registra`() =
        runTest {
            runtime.replace(Universe.fromSnapshot(cenarioAleatorio(3).copy(tick = 37)))

            val primeiro = registrar.execute(w1, endereco, "inc-a")
            registrar.execute(w1, endereco, "inc-b")

            assertEquals(RegistrationResult(accepted = true, heartbeatIntervalMillis = 1_000), primeiro)
            val entrada = eventos.doTipo<CoordinatorEvent.WorkerJoined>().single()
            assertEquals(37, entrada.tick)
            assertEquals(w1, entrada.member.id)
        }

    @Test
    fun `deve renovar o prazo quando o heartbeat é de um worker conhecido`() {
        registrar.execute(w1, endereco, "inc-a")
        relogio.advanceBy(2_500)

        val conhecido = heartbeat.execute(w1, "inc-a")
        val desconhecido = heartbeat.execute(WorkerId("w9"), "inc-a")
        relogio.advanceBy(1_000)

        assertTrue(conhecido)
        assertFalse(desconhecido)
        assertTrue(varrer.execute().isEmpty())
    }

    @Test
    fun `deve publicar a saída por desligamento quando o worker se descadastra`() {
        registrar.execute(w1, endereco, "inc-a")

        val desconhecido = descadastrar.execute(WorkerId("w9"), "inc-a")
        val removido = descadastrar.execute(w1, "inc-a")

        assertFalse(desconhecido)
        assertTrue(removido)
        assertEquals(
            "desligamento",
            eventos
                .doTipo<CoordinatorEvent.WorkerLeft>()
                .single()
                .departure.reason,
        )
    }

    @Test
    fun `deve manter o worker vivo quando o relógio de parede salta para frente`() {
        val relogioQueSalta = RelogioDeParedeInstavel()
        RegisterWorkerUseCase(registro, eventos, runtime, relogioQueSalta).execute(w1, endereco, "inc-a")
        relogioQueSalta.avancar(millis = 500, saltoDaParede = 20_000)

        val removidos = SweepDeadWorkersUseCase(registro, eventos, runtime, relogioQueSalta).execute()

        assertTrue(removidos.isEmpty())
    }

    @Test
    fun `deve publicar a saída por heartbeat expirado quando a varredura acha um worker sem sinal`() {
        registrar.execute(w1, endereco, "inc-a")
        relogio.advanceBy(3_001)

        val removidos = varrer.execute()

        assertEquals(listOf(w1), removidos.map { it.member.id })
        assertEquals(
            "heartbeat expirado",
            eventos
                .doTipo<CoordinatorEvent.WorkerLeft>()
                .single()
                .departure.reason,
        )
        assertTrue(registro.ring().isEmpty())
    }
}
