package dev.orbithash.kernel.id

/**
 * Identificador de um corpo celeste no universo.
 *
 * É a chave que o anel de hash consistente usa para decidir qual worker calcula o corpo, por isso
 * precisa ser estável durante toda a vida do corpo. Corpos de cenário usam nomes como `"sun"`;
 * corpos criados por usuários usam `"u-<seq>"`.
 *
 * O texto não pode ficar em branco: um campo de protobuf ausente chega como `""`, e essa validação
 * faz o erro de conversão aparecer na borda, e não longe dela.
 *
 * @property value texto do identificador, nunca em branco.
 * @throws IllegalArgumentException se [value] estiver em branco.
 */
@JvmInline
value class BodyId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) { "O identificador do corpo não pode ficar em branco" }
    }

    /** Retorna só o [value], para que logs e mensagens mostrem o identificador sem decoração. */
    override fun toString(): String = value
}
