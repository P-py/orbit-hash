package dev.orbithash.scenario.application.benchmark

import dev.orbithash.kernel.time.FixedTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals

class BenchmarkUseCasesTest {
    private val gravados = mutableListOf<BenchmarkRun>()
    private val repositorio =
        object : BenchmarkRepository {
            override fun insert(run: BenchmarkRun) {
                gravados += run
            }

            override fun findAll() = gravados.toList()
        }
    private val salvar = SaveBenchmarkUseCase(repositorio, FixedTimeSource(5_000))

    @Test
    fun `deve carimbar a data de gravação só quando ela não veio`() {
        salvar.execute(execucao("a", criadoEm = 0))
        salvar.execute(execucao("b", criadoEm = 1_234))

        assertEquals(listOf(5_000L, 1_234L), ListBenchmarksUseCase(repositorio).execute().map { it.createdAtMillis })
    }

    private fun execucao(
        id: String,
        criadoEm: Long,
    ) = BenchmarkRun(id, "N=2000", 2, 2_000, 50, 120.0, 150.0, 100.0, 20.0, criadoEm)
}
