package dev.orbithash.gateway.infrastructure.amqp

import dev.orbithash.contracts.v1.WorkerStatus
import dev.orbithash.contracts.v1.benchmarkProgress
import dev.orbithash.contracts.v1.clusterView
import dev.orbithash.contracts.v1.commandApplied
import dev.orbithash.contracts.v1.domainEvent
import dev.orbithash.contracts.v1.ringPoint
import dev.orbithash.contracts.v1.tickMetrics
import dev.orbithash.contracts.v1.workerLeft
import dev.orbithash.contracts.v1.workerView
import dev.orbithash.gateway.infrastructure.web.SessionHub
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.amqp.AmqpRejectAndDontRequeueException
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageProperties
import tools.jackson.databind.json.JsonMapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DomainEventListenerTest {
    private val json = JsonMapper()
    private val mapeador = EventJsonMapper(json)
    private val hub = mockk<SessionHub>(relaxed = true)
    private val listener = DomainEventListener(hub, mapeador)
    private val comandoAplicado =
        domainEvent {
            tick = 1240
            commandApplied =
                commandApplied {
                    seq = 7
                    commandId = "cmd-1"
                    issuedBy = "Ana"
                    accepted = true
                    summary = "Ana criou um planeta"
                }
        }

    @Test
    fun `deve gerar o JSON de evento com chave, tick e dados quando o comando foi aplicado`() {
        val texto = mapeador.toJson("universe.command-applied", comandoAplicado)

        assertEquals(
            """{"type":"event","key":"universe.command-applied","tick":1240,"data":{"seq":7,"commandId":"cmd-1",""" +
                """"issuedBy":"Ana","accepted":true,"reason":"","summary":"Ana criou um planeta"}}""",
            texto,
        )
    }

    @Test
    fun `deve incluir o motivo quando um worker sai do anel`() {
        val evento =
            domainEvent {
                workerLeft =
                    workerLeft {
                        workerId = "worker-a1b2"
                        reason = "heartbeat expirado"
                    }
            }

        val texto = mapeador.toJson("cluster.worker-left", evento)

        assertEquals(
            """{"type":"event","key":"cluster.worker-left","tick":0,""" +
                """"data":{"workerId":"worker-a1b2","reason":"heartbeat expirado"}}""",
            texto,
        )
    }

    @Test
    fun `deve gerar a mensagem de cluster com workers e anel quando chega a visão do cluster`() {
        val evento =
            domainEvent {
                clusterView =
                    clusterView {
                        workers +=
                            workerView {
                                workerId = "w1"
                                status = WorkerStatus.ALIVE
                                colorIndex = 2
                            }
                        ring +=
                            ringPoint {
                                workerId = "w1"
                                angle = 0.25
                            }
                        virtualNodesPerWorker = 128
                    }
            }

        val mensagem = json.readTree(mapeador.toJson("cluster.view", evento))

        assertEquals("cluster", mensagem["type"].stringValue())
        assertEquals("w1", mensagem["workers"][0]["workerId"].stringValue())
        assertEquals(2, mensagem["workers"][0]["colorIndex"].intValue())
        assertEquals(0.25, mensagem["ring"][0]["angle"].doubleValue())
        assertEquals(128, mensagem["virtualNodesPerWorker"].intValue())
    }

    @Test
    fun `deve gerar a mensagem de métricas só com os campos do contrato quando chegam as métricas`() {
        val evento =
            domainEvent {
                metrics =
                    tickMetrics {
                        ticksPerSecond = 28.7
                        avgTickMs = 12.1
                        avgOverheadMs = 3.4
                        computeMsByWorker["worker-a1"] = 7.9
                        bodies = 159
                    }
            }

        val texto = mapeador.toJson("metrics.tick", evento)

        assertEquals(
            "{\"type\":\"metrics\",\"ticksPerSecond\":28.7,\"avgTickMs\":12.1,\"avgOverheadMs\":3.4," +
                "\"computeMsByWorker\":{\"worker-a1\":7.9}}",
            texto,
        )
    }

    @Test
    fun `deve ignorar o evento quando o tipo ainda não é repassado aos navegadores`() {
        assertNull(
            mapeador.toJson(
                "benchmark.progress",
                domainEvent {
                    benchmarkProgress =
                        benchmarkProgress { doneTicks = 3 }
                },
            ),
        )
    }

    @Test
    fun `deve difundir o evento com a routing key recebida quando há navegadores conectados`() {
        every { hub.size() } returns 1

        listener.onEvent(mensagem(comandoAplicado.toByteArray(), "universe.command-applied"))

        verify { hub.broadcast(match { it.contains("\"key\":\"universe.command-applied\"") }) }
    }

    @Test
    fun `deve descartar o evento sem converter quando ninguém está conectado`() {
        every { hub.size() } returns 0

        listener.onEvent(mensagem(comandoAplicado.toByteArray(), "universe.command-applied"))

        verify(exactly = 0) { hub.broadcast(any()) }
    }

    @Test
    fun `deve rejeitar sem reenfileirar quando a mensagem não é um evento protobuf`() {
        assertFailsWith<AmqpRejectAndDontRequeueException> {
            listener.onEvent(mensagem(byteArrayOf(0x0A, 0x7F), "universe.command-applied"))
        }
    }

    private fun mensagem(
        corpo: ByteArray,
        chave: String,
    ) = Message(corpo, MessageProperties().apply { receivedRoutingKey = chave })
}
