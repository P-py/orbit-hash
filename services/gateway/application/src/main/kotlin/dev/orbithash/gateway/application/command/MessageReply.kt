package dev.orbithash.gateway.application.command

/** Resposta do gateway a uma mensagem do navegador. */
sealed interface MessageReply {
    /** Mensagem aceita; nada a responder ao navegador. */
    data object Ok : MessageReply

    /**
     * Mensagem recusada; vira `{"type":"error"}` para o navegador.
     *
     * @property message texto em português para o usuário.
     */
    data class Error(
        val message: String,
    ) : MessageReply
}
