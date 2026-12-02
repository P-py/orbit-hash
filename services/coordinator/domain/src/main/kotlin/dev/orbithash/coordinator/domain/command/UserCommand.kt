package dev.orbithash.coordinator.domain.command

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.Vector2

/**
 * Comando de um usuário sobre o universo, recebido pela fila única de comandos.
 *
 * Os limites (massa, impulso, quantidade de corpos) são validados pelo agregado `Universe` ao aplicar:
 * um comando inválido vira um resultado rejeitado, e não uma exceção.
 *
 * @property commandId UUID gerado no gateway.
 * @property issuedBy apelido do usuário.
 */
sealed interface UserCommand {
    val commandId: String
    val issuedBy: String

    /**
     * Cria um corpo, que recebe o identificador `u-<seq>`.
     *
     * @property name nome exibido; se ausente, o identificador é usado.
     */
    data class SpawnBody(
        override val commandId: String,
        override val issuedBy: String,
        val kind: BodyKind,
        val mass: Double,
        val position: Vector2,
        val velocity: Vector2,
        val name: String?,
    ) : UserCommand

    /** Soma [deltaV] à velocidade de um corpo existente. */
    data class ApplyImpulse(
        override val commandId: String,
        override val issuedBy: String,
        val bodyId: BodyId,
        val deltaV: Vector2,
    ) : UserCommand

    /** Remove um corpo. */
    data class RemoveBody(
        override val commandId: String,
        override val issuedBy: String,
        val bodyId: BodyId,
    ) : UserCommand
}
