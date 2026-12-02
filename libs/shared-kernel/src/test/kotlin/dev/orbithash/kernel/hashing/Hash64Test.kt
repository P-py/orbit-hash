package dev.orbithash.kernel.hashing

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class Hash64Test {
    @ParameterizedTest(name = "fnv1a64(\"{0}\") = 0x{1}")
    @CsvSource(
        "'', cbf29ce484222325",
        "a, af63dc4c8601ec8c",
        "foobar, 85944171f73967e8",
    )
    fun `deve reproduzir os vetores publicados do FNV-1a quando aplicado a textos de referência`(
        text: String,
        expectedHex: String,
    ) {
        val hash = fnv1a64(text.encodeToByteArray())

        assertEquals(expectedHex.toULong(radix = 16).toLong(), hash)
    }

    @ParameterizedTest(name = "hash64(\"{0}\") = {1}")
    @CsvSource(
        "sun, -5377911042244539138",
        "worker-a1#0, -7708165664042131431",
        "órbita, -3797717517131981648",
    )
    fun `deve reproduzir os valores calculados por uma implementação independente quando o texto é conhecido`(
        text: String,
        expected: Long,
    ) {
        val hash = hash64(text)

        assertEquals(expected, hash)
    }

    @Test
    fun `deve devolver sempre o mesmo valor quando o texto se repete`() {
        val first = hash64("asteroide-0042")

        val second = hash64(String("asteroide-0042".toCharArray()))

        assertEquals(first, second)
    }

    @Test
    fun `deve mudar muitos bits quando os textos diferem em um único caractere`() {
        val a = hash64("worker-a1#0")

        val b = hash64("worker-a1#1")

        assertNotEquals(a, b)
        assertTrue(java.lang.Long.bitCount(a xor b) >= MIN_DIFFERENT_BITS)
    }

    @Test
    fun `deve manter zero quando fmix64 recebe zero`() {
        val mixed = fmix64(0L)

        assertEquals(0L, mixed)
    }

    private companion object {
        /** Com bom efeito avalanche, cerca de 32 dos 64 bits mudam; 16 é uma margem folgada. */
        const val MIN_DIFFERENT_BITS = 16
    }
}
