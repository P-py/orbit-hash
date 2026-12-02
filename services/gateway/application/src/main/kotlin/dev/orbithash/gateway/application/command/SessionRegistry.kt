package dev.orbithash.gateway.application.command

import java.util.concurrent.ConcurrentHashMap

/** Apelido de cada sessão WebSocket deste gateway, definido pela mensagem `hello`. */
class SessionRegistry {
    private val nicknames = ConcurrentHashMap<String, String>()

    /** Define (ou troca) o apelido da sessão. */
    fun identify(
        sessionId: String,
        nickname: String,
    ) {
        nicknames[sessionId] = nickname
    }

    /** Apelido da sessão, ou `null` se ela ainda não mandou `hello`. */
    fun nicknameOf(sessionId: String): String? = nicknames[sessionId]

    /** Esquece a sessão encerrada. */
    fun forget(sessionId: String) {
        nicknames.remove(sessionId)
    }
}
