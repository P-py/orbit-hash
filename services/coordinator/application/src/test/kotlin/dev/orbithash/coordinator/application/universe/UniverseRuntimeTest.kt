package dev.orbithash.coordinator.application.universe

import dev.orbithash.coordinator.application.fixtures.cenarioAleatorio
import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.coordinator.domain.universe.Universe
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class UniverseRuntimeTest {
    private val runtime = UniverseRuntime()

    @Test
    fun `deve não executar nada e não ter resumo quando nenhum universo foi carregado`() =
        runTest {
            val resultado = runtime.withUniverse { it.size }

            assertNull(resultado)
            assertNull(runtime.summary())
        }

    @Test
    fun `deve atualizar o resumo quando o universo é substituído e quando é alterado`() =
        runTest {
            runtime.replace(Universe.fromSnapshot(cenarioAleatorio(7)))
            val carregado = runtime.summary()

            runtime.withUniverse { it.pause() }

            assertEquals(7, carregado?.bodyCount)
            assertEquals(RunState.RUNNING, carregado?.state)
            assertEquals(RunState.PAUSED, runtime.summary()?.state)
        }

    @Test
    fun `deve atualizar o resumo mesmo quando o bloco lança exceção`() =
        runTest {
            runtime.replace(Universe.fromSnapshot(cenarioAleatorio(3)))

            assertFailsWith<IllegalStateException> {
                runtime.withUniverse {
                    it.pause()
                    error("falha no meio do uso")
                }
            }

            assertEquals(RunState.PAUSED, runtime.summary()?.state)
        }
}
