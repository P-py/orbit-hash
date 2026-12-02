package dev.orbithash.gateway.application.command

import kotlin.math.hypot

/**
 * Validação dos comandos e do apelido antes de publicar na fila.
 *
 * Repete os limites que o domínio do coordenador aplica (`docs/03` §3) para recusar na hora, sem
 * gastar uma viagem pela fila. O coordenador continua validando: ele é a palavra final.
 */
object CommandValidator {
    /** Maior massa aceita ao criar um corpo. */
    const val MAX_SPAWN_MASS = 1e6

    /** Maior módulo de impulso (variação de velocidade) aceito. */
    const val MAX_IMPULSE = 50.0

    /** Maior identificador de corpo aceito; os reais têm bem menos que isso. */
    const val MAX_BODY_ID_LENGTH = 64

    private val KINDS = setOf("STAR", "PLANET", "MOON", "ASTEROID", "BLACK_HOLE")
    private val NICKNAME = Regex("[\\p{L}\\p{N} _-]{1,24}")

    /**
     * Confere tipo, massa, números finitos, impulso e corpo-alvo do comando.
     *
     * @return o motivo da recusa, em português, ou `null` se o comando é válido.
     */
    fun validate(command: ClientCommand): String? =
        when (command) {
            is ClientCommand.Spawn -> validateSpawn(command)
            is ClientCommand.Impulse -> validateBodyId(command.bodyId) ?: validateImpulse(command)
            is ClientCommand.Remove -> validateBodyId(command.bodyId)
        }

    /**
     * Confere se o apelido tem de 1 a 24 letras, números, espaços, `_` ou `-`.
     *
     * @return a mensagem de recusa, pronta para o usuário, ou `null` se o apelido é válido.
     */
    fun validateNickname(nickname: String): String? =
        if (nickname.isNotBlank() && NICKNAME.matches(nickname)) {
            null
        } else {
            "Apelido inválido: use de 1 a 24 letras, números, espaços, _ ou -"
        }

    private fun validateSpawn(spawn: ClientCommand.Spawn): String? =
        when {
            spawn.kind !in KINDS -> "tipo de corpo desconhecido: ${spawn.kind.take(MAX_BODY_ID_LENGTH)}"
            !spawn.mass.isFinite() || spawn.mass <= 0.0 || spawn.mass > MAX_SPAWN_MASS -> "massa fora do intervalo"
            !allFinite(spawn.x, spawn.y) -> "posição inválida"
            !allFinite(spawn.vx, spawn.vy) -> "velocidade inválida"
            else -> null
        }

    private fun validateImpulse(impulse: ClientCommand.Impulse): String? =
        when {
            !allFinite(impulse.dvx, impulse.dvy) -> "impulso inválido"
            hypot(impulse.dvx, impulse.dvy) > MAX_IMPULSE -> "impulso acima do limite de ${MAX_IMPULSE.toInt()}"
            else -> null
        }

    private fun validateBodyId(bodyId: String): String? =
        when {
            bodyId.isBlank() -> "corpo-alvo vazio"
            bodyId.length > MAX_BODY_ID_LENGTH -> "identificador de corpo longo demais"
            else -> null
        }

    private fun allFinite(vararg values: Double) = values.all { it.isFinite() }
}
