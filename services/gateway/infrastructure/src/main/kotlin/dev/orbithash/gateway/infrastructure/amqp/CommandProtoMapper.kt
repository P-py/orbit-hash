package dev.orbithash.gateway.infrastructure.amqp

import dev.orbithash.contracts.v1.BodyKind
import dev.orbithash.contracts.v1.UserCommand
import dev.orbithash.contracts.v1.applyImpulse
import dev.orbithash.contracts.v1.removeBody
import dev.orbithash.contracts.v1.spawnBody
import dev.orbithash.contracts.v1.userCommand
import dev.orbithash.contracts.v1.vec2
import dev.orbithash.gateway.application.command.ClientCommand
import dev.orbithash.gateway.application.command.QueuedCommand

/** Tradução do comando validado para a mensagem `UserCommand` da fila. */
internal object CommandProtoMapper {
    /**
     * Monta a mensagem protobuf com o cabeçalho e o conteúdo do comando.
     *
     * @throws IllegalArgumentException se o tipo de corpo não existir no contrato (o validador impede).
     */
    fun toProto(queued: QueuedCommand): UserCommand =
        userCommand {
            commandId = queued.commandId
            issuedBy = queued.issuedBy
            gatewayId = queued.gatewayId
            issuedAtMs = queued.issuedAtMillis
            when (val command = queued.command) {
                is ClientCommand.Spawn ->
                    spawn =
                        spawnBody {
                            kind = BodyKind.valueOf(command.kind)
                            mass = command.mass
                            position = vec2(command.x, command.y)
                            velocity = vec2(command.vx, command.vy)
                        }
                is ClientCommand.Impulse ->
                    impulse =
                        applyImpulse {
                            bodyId = command.bodyId
                            deltaV = vec2(command.dvx, command.dvy)
                        }
                is ClientCommand.Remove -> remove = removeBody { bodyId = command.bodyId }
            }
        }

    private fun vec2(
        x: Double,
        y: Double,
    ) = vec2 {
        this.x = x
        this.y = y
    }
}
