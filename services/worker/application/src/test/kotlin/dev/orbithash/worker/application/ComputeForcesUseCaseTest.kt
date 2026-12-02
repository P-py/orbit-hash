package dev.orbithash.worker.application

import dev.orbithash.kernel.time.TimeSource
import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.GravityKernel
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.VectorArrays
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(ExperimentalCoroutinesApi::class)
class ComputeForcesUseCaseTest {
    private val corpos =
        BodyArrays(doubleArrayOf(0.0, 3.0, -1.0), doubleArrayOf(0.0, 4.0, 2.0), doubleArrayOf(2.0, 1.0, 0.5))
    private val parametros = PhysicsParams(g = 1.0, dt = 0.01, softening = 0.1)
    private val chaos = ChaosSettings()

    @Test
    fun `deve devolver exatamente o resultado do kernel quando calcula uma fatia`() =
        runTest {
            val caso = ComputeForcesUseCase(chaos, TimeSource { testScheduler.currentTime })
            val esperado = VectorArrays.zeros(2)
            GravityKernel.accelerations(corpos, intArrayOf(2, 0), parametros, esperado)

            val saida = caso.execute(ForceTask(corpos, intArrayOf(2, 0), parametros))

            assertContentEquals(esperado.xs, saida.accelerations.xs)
            assertContentEquals(esperado.ys, saida.accelerations.ys)
        }

    @Test
    fun `deve esperar o atraso artificial sem contá-lo no tempo de cálculo quando há atraso`() =
        runTest {
            val caso = ComputeForcesUseCase(chaos, TimeSource { testScheduler.currentTime })
            chaos.setDelay(800)

            val saida = caso.execute(ForceTask(corpos, intArrayOf(0, 1, 2), parametros))

            assertEquals(800, testScheduler.currentTime)
            assertEquals(0, saida.computeNanos)
        }

    @Test
    fun `deve rejeitar o atraso quando está fora de 0 a 3000 ms`() {
        chaos.setDelay(3_000)

        assertFailsWith<IllegalArgumentException> { chaos.setDelay(3_001) }
        assertFailsWith<IllegalArgumentException> { chaos.setDelay(-1) }
        assertEquals(3_000, chaos.delayMillis)
    }

    @Test
    fun `deve ficar sem atraso quando as falhas injetadas são zeradas`() {
        chaos.setDelay(3_000)

        chaos.reset()

        assertEquals(0, chaos.delayMillis)
    }
}
