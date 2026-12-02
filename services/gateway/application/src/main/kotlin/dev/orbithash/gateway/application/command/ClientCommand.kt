package dev.orbithash.gateway.application.command

/** Comando de um usuário sobre o universo; depois de validado, segue para a fila de comandos. */
sealed interface ClientCommand : ClientMessage {
    /**
     * Cria um corpo.
     *
     * @property kind nome do tipo no contrato (`PLANET`, `STAR`, …), ainda não validado.
     */
    data class Spawn(
        val kind: String,
        val mass: Double,
        val x: Double,
        val y: Double,
        val vx: Double,
        val vy: Double,
    ) : ClientCommand

    /** Soma (`dvx`, `dvy`) à velocidade do corpo [bodyId]. */
    data class Impulse(
        val bodyId: String,
        val dvx: Double,
        val dvy: Double,
    ) : ClientCommand

    /** Remove o corpo [bodyId]. */
    data class Remove(
        val bodyId: String,
    ) : ClientCommand
}
