package dev.orbithash.coordinator.infrastructure.amqp

import com.rabbitmq.client.AlreadyClosedException
import com.rabbitmq.client.Channel
import com.rabbitmq.client.ShutdownSignalException
import dev.orbithash.contracts.v1.BodyKind
import dev.orbithash.contracts.v1.applyImpulse
import dev.orbithash.contracts.v1.removeBody
import dev.orbithash.contracts.v1.spawnBody
import dev.orbithash.contracts.v1.userCommand
import dev.orbithash.contracts.v1.vec2
import dev.orbithash.coordinator.application.command.CommandReceipts
import dev.orbithash.coordinator.application.command.ReceiveCommandUseCase
import dev.orbithash.coordinator.domain.command.CommandSequencer
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.Vector2
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageProperties
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import dev.orbithash.coordinator.domain.command.UserCommand as DomainCommand
import dev.orbithash.physics.BodyKind as DomainBodyKind

class CommandListenerTest {
    private val sequenciador = CommandSequencer()
    private val recibos = CommandReceipts()
    private val listener = CommandListener(ReceiveCommandUseCase(sequenciador, recibos))
    private val canal = mockk<Channel>(relaxed = true)
    private val remover =
        userCommand {
            commandId = "cmd-1"
            issuedBy = "Ana"
            remove = removeBody { bodyId = "u-17" }
        }

    @Test
    fun `deve oferecer ao sequenciador sem ack e só confirmar quando o comando é aplicado`() {
        listener.onCommand(mensagem(remover.toByteArray(), tag = 7), canal)

        val pendentes = sequenciador.drain()
        verify(exactly = 0) { canal.basicAck(any(), any()) }
        recibos.confirm(pendentes.map { it.command.commandId })

        assertEquals(listOf(1L), pendentes.map { it.seq })
        assertEquals(DomainCommand.RemoveBody("cmd-1", "Ana", BodyId("u-17")), pendentes.single().command)
        verify(exactly = 1) { canal.basicAck(7, false) }
        verify(exactly = 0) { canal.basicReject(any(), any()) }
    }

    @Test
    fun `deve rejeitar sem reenfileirar quando a mensagem não é protobuf`() {
        listener.onCommand(mensagem(byteArrayOf(0x0A, 0x7F), tag = 3), canal)

        verify { canal.basicReject(3, false) }
        assertTrue(sequenciador.drain().isEmpty())
    }

    @Test
    fun `deve rejeitar sem reenfileirar quando o comando não tem conteúdo`() {
        val vazio =
            userCommand {
                commandId = "cmd-2"
                issuedBy = "Ana"
            }

        listener.onCommand(mensagem(vazio.toByteArray(), tag = 4), canal)

        verify { canal.basicReject(4, false) }
        assertEquals(0, recibos.size)
    }

    @Test
    fun `deve seguir sem lançar exceção quando o ack falha porque o canal caiu`() {
        every { canal.basicAck(1, false) } throws IOException("canal fechado")
        every { canal.basicAck(2, false) } throws
            AlreadyClosedException(ShutdownSignalException(false, false, null, null))
        listener.onCommand(mensagem(remover.toByteArray(), tag = 1), canal)
        listener.onCommand(
            mensagem(
                remover
                    .toBuilder()
                    .setCommandId("cmd-2")
                    .build()
                    .toByteArray(),
                tag = 2,
            ),
            canal,
        )

        recibos.confirm(listOf("cmd-1", "cmd-2"))

        verify { canal.basicAck(1, false) }
        verify { canal.basicAck(2, false) }
    }

    @Test
    fun `deve converter criação e impulso para o domínio quando os campos estão completos`() {
        val criar =
            userCommand {
                commandId = "c1"
                issuedBy = "Ana"
                spawn =
                    spawnBody {
                        kind = BodyKind.BLACK_HOLE
                        mass = 5.0
                        position =
                            vec2 {
                                x = 1.0
                                y = 2.0
                            }
                        velocity =
                            vec2 {
                                x = 3.0
                                y = 4.0
                            }
                    }
            }
        val empurrar =
            userCommand {
                commandId = "c2"
                issuedBy = "Bia"
                impulse =
                    applyImpulse {
                        bodyId = "ast-0042"
                        deltaV =
                            vec2 {
                                x = 0.3
                                y = -0.1
                            }
                    }
            }

        val criado = CommandProtoMapper.toDomain(criar) as DomainCommand.SpawnBody
        val empurrado = CommandProtoMapper.toDomain(empurrar)

        assertEquals(DomainBodyKind.BLACK_HOLE, criado.kind)
        assertEquals(5.0, criado.mass)
        assertEquals(Vector2(1.0, 2.0), criado.position)
        assertEquals(Vector2(3.0, 4.0), criado.velocity)
        assertNull(criado.name)
        assertEquals(DomainCommand.ApplyImpulse("c2", "Bia", BodyId("ast-0042"), Vector2(0.3, -0.1)), empurrado)
    }

    @Test
    fun `deve recusar a conversão quando falta id, apelido, tipo de corpo ou corpo-alvo`() {
        val invalidos =
            listOf(
                remover.toBuilder().setCommandId("").build(),
                remover.toBuilder().setIssuedBy(" ").build(),
                remover.toBuilder().setRemove(removeBody { bodyId = "" }).build(),
                userCommand {
                    commandId = "c3"
                    issuedBy = "Ana"
                    spawn =
                        spawnBody {
                            kind = BodyKind.BODY_KIND_UNSPECIFIED
                            mass = 1.0
                        }
                },
            )

        invalidos.forEach { assertFailsWith<InvalidCommandException> { CommandProtoMapper.toDomain(it) } }
    }

    private fun mensagem(
        corpo: ByteArray,
        tag: Long,
    ) = Message(corpo, MessageProperties().apply { deliveryTag = tag })
}
