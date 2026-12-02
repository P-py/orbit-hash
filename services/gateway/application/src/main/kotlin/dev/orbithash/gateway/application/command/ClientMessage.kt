package dev.orbithash.gateway.application.command

/** Mensagem recebida de um navegador pelo WebSocket, já convertida do JSON. */
sealed interface ClientMessage {
    /** Apresentação do usuário: define o apelido usado nos comandos seguintes da sessão. */
    data class Hello(
        val nickname: String,
    ) : ClientMessage
}
