package dev.orbithash.coordinator.domain.command

/**
 * Comando com o número de sequência que define sua posição na ordem total.
 *
 * @property seq número de sequência, estritamente crescente e sem buracos.
 */
data class SequencedCommand(
    val seq: Long,
    val command: UserCommand,
)
