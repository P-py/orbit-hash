package dev.orbithash.coordinator.infrastructure.amqp

import dev.orbithash.contracts.v1.Vec2
import dev.orbithash.coordinator.domain.command.UserCommand
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.Vector2
import dev.orbithash.contracts.v1.BodyKind as ProtoBodyKind
import dev.orbithash.contracts.v1.UserCommand as ProtoUserCommand

/**
 * Tradução da mensagem `UserCommand` da fila para o comando do domínio.
 *
 * Só recusa o que não tem como virar comando (sem conteúdo, sem id, tipo de corpo inexistente, corpo-alvo
 * vazio). Os limites (massa, impulso, quantidade de corpos) ficam com o domínio, que transforma um comando
 * fora deles num resultado `Rejected` visível no feed.
 */
internal object CommandProtoMapper {
    /**
     * Converte a mensagem da fila no comando do domínio.
     *
     * @throws InvalidCommandException se a mensagem não puder virar um comando.
     */
    fun toDomain(message: ProtoUserCommand): UserCommand {
        val commandId = message.commandId.ifBlank { throw InvalidCommandException("comando sem command_id") }
        val issuedBy = message.issuedBy.ifBlank { throw InvalidCommandException("comando $commandId sem apelido") }
        return when (message.payloadCase) {
            ProtoUserCommand.PayloadCase.SPAWN ->
                with(message.spawn) {
                    UserCommand.SpawnBody(
                        commandId,
                        issuedBy,
                        kindOf(kind, commandId),
                        mass,
                        vector(position),
                        vector(velocity),
                        name.ifBlank { null },
                    )
                }
            ProtoUserCommand.PayloadCase.IMPULSE ->
                UserCommand.ApplyImpulse(
                    commandId,
                    issuedBy,
                    bodyId(message.impulse.bodyId, commandId),
                    vector(message.impulse.deltaV),
                )
            ProtoUserCommand.PayloadCase.REMOVE ->
                UserCommand.RemoveBody(commandId, issuedBy, bodyId(message.remove.bodyId, commandId))
            else -> throw InvalidCommandException("comando $commandId sem conteúdo")
        }
    }

    private fun kindOf(
        kind: ProtoBodyKind,
        commandId: String,
    ): BodyKind =
        BodyKind.entries.firstOrNull { it.name == kind.name }
            ?: throw InvalidCommandException("comando $commandId com tipo de corpo inválido: $kind")

    private fun bodyId(
        value: String,
        commandId: String,
    ): BodyId =
        if (value.isBlank()) throw InvalidCommandException("comando $commandId sem corpo-alvo") else BodyId(value)

    private fun vector(value: Vec2) = Vector2(value.x, value.y)
}

/** Mensagem da fila de comandos que não pode virar um comando do domínio. */
internal class InvalidCommandException(
    override val message: String,
) : RuntimeException(message)
