package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.application.fixtures.ControleFalso
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.kernel.id.WorkerId
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InjectFaultUseCaseTest {
    private val registro = WorkerRegistry()
    private val controle = ControleFalso()
    private val caso = InjectFaultUseCase(registro, controle)
    private val w1 = WorkerId("w1")

    @Test
    fun `deve recusar sem chamar o worker quando ele não está no cluster`() =
        runTest {
            val resultado = caso.execute(WorkerId("fantasma"), Fault.Crash)

            assertEquals(FaultResult(false, "o worker fantasma não está no cluster"), resultado)
            assertTrue(controle.quedas.isEmpty())
        }

    @Test
    fun `deve aplicar o atraso no worker e guardá-lo no registro quando o worker existe`() =
        runTest {
            registrar()

            val resultado = caso.execute(w1, Fault.Delay(800))

            assertEquals(FaultResult(true, "atraso de 800 ms aplicado em w1"), resultado)
            assertEquals(listOf(w1 to 800), controle.atrasos)
            assertEquals(800, registro.member(w1)?.artificialDelayMs)
        }

    @Test
    fun `deve recusar sem chamar o worker quando o atraso está fora do intervalo`() =
        runTest {
            registrar()

            val resultado = caso.execute(w1, Fault.Delay(3_001))

            assertEquals(false, resultado.applied)
            assertTrue(controle.atrasos.isEmpty())
        }

    @Test
    fun `deve pedir a queda quando o worker existe`() =
        runTest {
            registrar()

            val resultado = caso.execute(w1, Fault.Crash)

            assertEquals(FaultResult(true, "queda solicitada para w1"), resultado)
            assertEquals(listOf(w1), controle.quedas)
        }

    @Test
    fun `deve relatar a falha sem lançar exceção quando a chamada ao worker falha`() =
        runTest {
            registrar()
            controle.falhar = true

            val resultado = caso.execute(w1, Fault.Delay(100))

            assertEquals(FaultResult(false, "falha ao comandar o worker: UNAVAILABLE"), resultado)
            assertEquals(0, registro.member(w1)?.artificialDelayMs)
        }

    private fun registrar() = registro.register(w1, WorkerAddress("10.0.0.3", 9095), "inc", now = 0)
}
