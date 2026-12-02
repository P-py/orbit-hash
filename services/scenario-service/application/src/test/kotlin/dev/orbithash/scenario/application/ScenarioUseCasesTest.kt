package dev.orbithash.scenario.application

import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.scenario.domain.BuildResult
import dev.orbithash.scenario.domain.ScenarioCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ScenarioUseCasesTest {
    private val catalogo = ScenarioCatalog.default()

    @Test
    fun `deve listar os cenários do catálogo quando consultado`() {
        val cenarios = ListScenariosUseCase(catalogo).execute()

        assertEquals(catalogo.list(), cenarios)
    }

    @Test
    fun `deve gerar o cenário pedido quando ele existe`() {
        val resultado = BuildScenarioUseCase(catalogo).execute(ScenarioId("figura-oito"), 0, 0)

        assertEquals(3, assertIs<BuildResult.Built>(resultado).scenario.bodies.size)
    }
}
