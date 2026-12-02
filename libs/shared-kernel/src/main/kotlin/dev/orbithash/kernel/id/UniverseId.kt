package dev.orbithash.kernel.id

/**
 * Identificador de um universo simulado.
 *
 * Agrupa os checkpoints de um mesmo universo no scenario-service (padrão: `"principal"`).
 *
 * O texto não pode ficar em branco: um campo de protobuf ausente chega como `""`, e essa validação
 * faz o erro de conversão aparecer na borda, e não longe dela.
 *
 * @property value texto do identificador, nunca em branco.
 * @throws IllegalArgumentException se [value] estiver em branco.
 */
@JvmInline
value class UniverseId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) { "O identificador do universo não pode ficar em branco" }
    }

    /** Retorna só o [value], para que logs e mensagens mostrem o identificador sem decoração. */
    override fun toString(): String = value
}
