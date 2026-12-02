package dev.orbithash.gateway.application

import java.math.BigDecimal
import java.math.MathContext

/**
 * Converte um quadro de estado no JSON compacto enviado aos navegadores (`docs/04` §7.2):
 *
 * ```
 * {"type":"state","tick":…,"simTime":…,"state":"RUNNING","g":…,"ids":[…],"kinds":[…],
 *  "x":[…],"y":[…],"vx":[…],"vy":[…],"r":[…],"m":[…],"owner":[…]}
 * ```
 *
 * Posições, velocidades e raios vão com 5 dígitos significativos, o que reduz bastante o tamanho do quadro sem
 * diferença visível na tela; massas e tempo vão com a precisão completa. O JSON é montado à mão, sem
 * biblioteca, porque o formato é fixo e o quadro é enviado muitas vezes por segundo.
 */
object FrameEncoder {
    private val SIGNIFICANT = MathContext(5)

    /** JSON do quadro. */
    fun encode(frame: FrameData): String =
        buildString(frame.ids.size * BYTES_PER_BODY) {
            append("{\"type\":\"state\",\"tick\":").append(frame.tick)
            append(",\"simTime\":").append(frame.simTime)
            append(",\"state\":").appendString(frame.state)
            append(",\"g\":").append(frame.g)
            append(",\"ids\":[")
            frame.ids.forEachIndexed { i, id ->
                if (i > 0) append(',')
                appendString(id)
            }
            append("],\"kinds\":").appendInts(frame.kinds)
            append(",\"x\":").appendRounded(frame.xs)
            append(",\"y\":").appendRounded(frame.ys)
            append(",\"vx\":").appendRounded(frame.vxs)
            append(",\"vy\":").appendRounded(frame.vys)
            append(",\"r\":").appendRounded(frame.radii)
            append(",\"m\":[").append(frame.masses.joinToString(",")).append(']')
            append(",\"owner\":").appendInts(frame.owners)
            append('}')
        }

    /** Valor com 5 dígitos significativos, sem zeros à direita (`1.6600E-7` vira `1.66E-7`). */
    fun significant(value: Double): String = BigDecimal(value).round(SIGNIFICANT).stripTrailingZeros().toString()

    private fun StringBuilder.appendRounded(values: DoubleArray): StringBuilder {
        append('[')
        values.forEachIndexed { i, value ->
            if (i > 0) append(',')
            append(significant(value))
        }
        return append(']')
    }

    private fun StringBuilder.appendInts(values: IntArray): StringBuilder =
        append('[').append(values.joinToString(",")).append(']')

    private fun StringBuilder.appendString(text: String): StringBuilder {
        append('"')
        for (c in text) {
            when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c < ' ' -> append("\\u%04x".format(c.code))
                else -> append(c)
            }
        }
        return append('"')
    }

    /** Estimativa de bytes por corpo, só para dimensionar o texto de saída. */
    private const val BYTES_PER_BODY = 72
}
