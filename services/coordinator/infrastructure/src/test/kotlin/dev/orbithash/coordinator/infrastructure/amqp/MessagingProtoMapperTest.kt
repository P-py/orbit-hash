package dev.orbithash.coordinator.infrastructure.amqp

import dev.orbithash.contracts.v1.DomainEvent
import dev.orbithash.coordinator.application.port.StateFrame
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerDeparture
import dev.orbithash.coordinator.domain.cluster.WorkerMember
import dev.orbithash.coordinator.domain.cluster.WorkerStatus
import dev.orbithash.coordinator.domain.command.CommandOutcome
import dev.orbithash.coordinator.domain.command.UserCommand
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.coordinator.domain.ring.RebalanceStats
import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import kotlin.test.Test
import kotlin.test.assertEquals

class MessagingProtoMapperTest {
    @Test
    fun `deve montar o quadro com um elemento por corpo em cada array quando o estado é difundido`() {
        val snapshot =
            UniverseSnapshot(
                UniverseId("principal"),
                ScenarioId("sistema-solar"),
                tick = 12,
                simTime = 0.024,
                params = PhysicsParams(39.47, 0.002, 0.001),
                escapeRadius = 60.0,
                bodies =
                    listOf(
                        Body(
                            BodyId("sun"),
                            BodyKind.STAR,
                            "Sol",
                            1.0,
                            0.08,
                            Vector2.ZERO,
                            Vector2(0.0, -1e-6),
                            "cenario",
                        ),
                        Body(
                            BodyId("earth"),
                            BodyKind.PLANET,
                            "Terra",
                            3e-6,
                            0.03,
                            Vector2(1.0, 0.0),
                            Vector2(0.0, 6.28),
                            "cenario",
                        ),
                    ),
                lastCommandSeq = 0,
            )

        val quadro = MessagingProtoMapper.toProto(StateFrame(snapshot, RunState.RUNNING, 1_000, intArrayOf(0, 1)))

        assertEquals(12, quadro.tick)
        assertEquals(1_000, quadro.publishedAtMs)
        assertEquals("RUNNING", quadro.state.name)
        assertEquals(listOf("sun", "earth"), quadro.bodyIdsList)
        assertEquals(listOf("STAR", "PLANET"), quadro.kindsList.map { it.name })
        assertEquals(listOf(0.0, 1.0), quadro.xsList)
        assertEquals(listOf(-1e-6, 6.28), quadro.vysList)
        assertEquals(listOf(0.08, 0.03), quadro.radiiList)
        assertEquals(listOf(0, 1), quadro.ownerColorList)
        assertEquals(60.0, quadro.params.escapeRadius)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("eventos")
    fun `deve usar a routing key e o payload do tipo quando converte um evento`(
        chave: String,
        evento: CoordinatorEvent,
        payload: DomainEvent.PayloadCase,
    ) {
        val (routingKey, mensagem) = MessagingProtoMapper.toProto(evento, "evt-1", occurredAtMillis = 99)

        assertEquals(chave, routingKey)
        assertEquals(payload, mensagem.payloadCase)
        assertEquals("evt-1", mensagem.eventId)
        assertEquals(7, mensagem.tick)
        assertEquals(99, mensagem.occurredAtMs)
    }

    @Test
    fun `deve informar aceito, motivo e resumo quando converte comandos aplicados e recusados`() {
        val comando = UserCommand.RemoveBody("c1", "Ana", BodyId("x"))

        val aplicado =
            converter(CoordinatorEvent.CommandApplied(1, CommandOutcome.Applied(5, comando, "Ana removeu x")))
        val recusado =
            converter(CoordinatorEvent.CommandApplied(1, CommandOutcome.Rejected(6, comando, "o corpo x não existe")))

        assertEquals(true, aplicado.commandApplied.accepted)
        assertEquals("Ana removeu x", aplicado.commandApplied.summary)
        assertEquals(5, aplicado.commandApplied.seq)
        assertEquals(false, recusado.commandApplied.accepted)
        assertEquals("o corpo x não existe", recusado.commandApplied.reason)
        assertEquals("Ana", recusado.commandApplied.issuedBy)
    }

    @Test
    fun `deve trocar ticks perdidos desconhecidos por zero quando o universo é restaurado`() {
        val mensagem = converter(CoordinatorEvent.UniverseRestored(300, lostTicks = null))

        assertEquals(300, mensagem.restored.restoredTick)
        assertEquals(0, mensagem.restored.lostTicks)
    }

    private fun converter(evento: CoordinatorEvent) = MessagingProtoMapper.toProto(evento, "e", 0).second

    companion object {
        private val membro =
            WorkerMember(WorkerId("w1"), WorkerAddress("10.0.0.1", 9095), "inc", 0, 0, WorkerStatus.ALIVE, 0, 0)

        @JvmStatic
        fun eventos(): List<Arguments> =
            listOf(
                Arguments.of(
                    "universe.command-applied",
                    CoordinatorEvent.CommandApplied(
                        7,
                        CommandOutcome.Applied(1, UserCommand.RemoveBody("c", "A", BodyId("x")), "s"),
                    ),
                    DomainEvent.PayloadCase.COMMAND_APPLIED,
                ),
                Arguments.of(
                    "cluster.worker-joined",
                    CoordinatorEvent.WorkerJoined(7, membro),
                    DomainEvent.PayloadCase.WORKER_JOINED,
                ),
                Arguments.of(
                    "cluster.worker-left",
                    CoordinatorEvent.WorkerLeft(7, WorkerDeparture(membro, "queda")),
                    DomainEvent.PayloadCase.WORKER_LEFT,
                ),
                Arguments.of(
                    "cluster.rebalanced",
                    CoordinatorEvent.RingRebalanced(7, RebalanceStats(10, 40, 30), "saída de w1"),
                    DomainEvent.PayloadCase.REBALANCED,
                ),
                Arguments.of(
                    "universe.scenario-loaded",
                    CoordinatorEvent.ScenarioLoaded(7, ScenarioId("figura-oito"), 3),
                    DomainEvent.PayloadCase.SCENARIO_LOADED,
                ),
                Arguments.of(
                    "universe.restored",
                    CoordinatorEvent.UniverseRestored(7, 40),
                    DomainEvent.PayloadCase.RESTORED,
                ),
            )
    }
}
