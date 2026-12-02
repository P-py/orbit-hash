package dev.orbithash.kernel.hashing

/** Base de deslocamento (*offset basis*) do FNV-1a de 64 bits: `0xcbf29ce484222325`. */
private const val FNV_OFFSET_BASIS = -0x340d631b7bdddcdbL

/** Primo do FNV de 64 bits: `0x100000001b3`. */
private const val FNV_PRIME = 0x100000001b3L

/** Máscara que converte um `Byte` com sinal no valor sem sinal `0..255`. */
private const val BYTE_MASK = 0xffL

/** Deslocamento usado em cada rodada do finalizador `fmix64`. */
private const val FMIX_SHIFT = 33

/** Primeira constante multiplicativa do `fmix64`: `0xff51afd7ed558ccd`. */
private const val FMIX_C1 = -0xae502812aa7333L

/** Segunda constante multiplicativa do `fmix64`: `0xc4ceb9fe1a85ec53`. */
private const val FMIX_C2 = -0x3b314601e57a13adL

/**
 * Calcula o FNV-1a de 64 bits de uma sequência de bytes.
 *
 * Para cada byte: `h = (h xor byte) * FNV_PRIME`, partindo da base de deslocamento. É rápido e
 * determinístico em qualquer JVM, mas sozinho espalha mal entradas parecidas (como `"w1#0"` e
 * `"w1#1"`); por isso [hash64] aplica [fmix64] em seguida. Complexidade O(n) no número de bytes.
 *
 * @param bytes dados de entrada.
 * @return hash de 64 bits, interpretado como `Long` com sinal.
 */
fun fnv1a64(bytes: ByteArray): Long {
    var h = FNV_OFFSET_BASIS
    for (b in bytes) {
        h = h xor (b.toLong() and BYTE_MASK)
        h *= FNV_PRIME
    }
    return h
}

/**
 * Finalizador `fmix64` do MurmurHash3, que melhora o efeito avalanche de um hash de 64 bits.
 *
 * Três rodadas de `xor` com deslocamento intercaladas com duas multiplicações. Depois dele, mudar um
 * único bit da entrada muda, em média, metade dos bits da saída. É uma bijeção: valores diferentes
 * nunca colidem.
 *
 * @param k0 valor a misturar.
 * @return valor misturado.
 */
fun fmix64(k0: Long): Long {
    var k = k0
    k = k xor (k ushr FMIX_SHIFT)
    k *= FMIX_C1
    k = k xor (k ushr FMIX_SHIFT)
    k *= FMIX_C2
    k = k xor (k ushr FMIX_SHIFT)
    return k
}

/**
 * Hash de 64 bits de um texto, usado para posicionar corpos e nós virtuais no anel de hash.
 *
 * Aplica [fnv1a64] sobre os bytes UTF-8 do texto e depois [fmix64]. O resultado é o mesmo em
 * todos os processos e execuções, o que permite que coordenador e interface concordem sobre a
 * posição de cada ponto no anel. Complexidade O(n) no tamanho do texto.
 *
 * @param text texto de entrada, como `"sun"` ou `"worker-a1#7"`.
 * @return hash de 64 bits com sinal.
 */
fun hash64(text: String): Long = fmix64(fnv1a64(text.encodeToByteArray()))
