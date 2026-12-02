package dev.orbithash.kernel.id

/**
 * Identificador de um worker do cluster.
 *
 * Forma `"worker-<hostname>"`. É a base das posições do worker no anel de hash
 * (`"<id>#<k>"`), então dois workers nunca podem ter o mesmo identificador.
 *
 * O texto não pode ficar em branco: um campo de protobuf ausente chega como `""`, e essa validação
 * faz o erro de conversão aparecer na borda, e não longe dela.
 *
 * @property value texto do identificador, nunca em branco.
 * @throws IllegalArgumentException se [value] estiver em branco.
 */
@JvmInline
value class WorkerId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) { "O identificador do worker não pode ficar em branco" }
    }

    /** Retorna só o [value], para que logs e mensagens mostrem o identificador sem decoração. */
    override fun toString(): String = value
}
