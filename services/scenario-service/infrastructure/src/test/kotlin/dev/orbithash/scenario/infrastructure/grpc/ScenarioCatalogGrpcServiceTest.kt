package dev.orbithash.scenario.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.buildScenarioRequest
import dev.orbithash.scenario.application.BuildScenarioUseCase
import dev.orbithash.scenario.application.ListScenariosUseCase
import dev.orbithash.scenario.domain.ScenarioCatalog
import io.grpc.Status
import io.grpc.StatusException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ScenarioCatalogGrpcServiceTest {
    private val catalogo = ScenarioCatalog.default()
    private val servico = ScenarioCatalogGrpcService(ListScenariosUseCase(catalogo), BuildScenarioUseCase(catalogo))

    @Test
    fun `deve listar os cenários com nome e quantidade padrão quando consultado`() =
        runTest {
            val resposta = servico.listScenarios(Empty.getDefaultInstance())

            assertEquals(7, resposta.scenariosCount)
            assertEquals("sistema-solar", resposta.scenariosList.first().id)
            assertEquals(159, resposta.scenariosList.first().defaultBodyCount)
        }

    @Test
    fun `deve devolver o universo inicial no tick zero quando o cenário existe`() =
        runTest {
            val snapshot = servico.buildScenario(buildScenarioRequest { scenarioId = "sistema-solar" })

            assertEquals(159, snapshot.bodiesCount)
            assertEquals(0, snapshot.tick)
            assertEquals(60.0, snapshot.params.escapeRadius)
            assertEquals("sun", snapshot.bodiesList.first().id)
        }

    @Test
    fun `deve responder NOT_FOUND quando o cenário não existe`() =
        runTest {
            val erro =
                assertFailsWith<StatusException> {
                    servico.buildScenario(
                        buildScenarioRequest {
                            scenarioId =
                                "nada"
                        },
                    )
                }

            assertEquals(Status.Code.NOT_FOUND, erro.status.code)
        }

    @Test
    fun `deve responder INVALID_ARGUMENT quando o cenário não é informado`() =
        runTest {
            val erro = assertFailsWith<StatusException> { servico.buildScenario(buildScenarioRequest {}) }

            assertEquals(Status.Code.INVALID_ARGUMENT, erro.status.code)
        }
}
