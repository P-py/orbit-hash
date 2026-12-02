package dev.orbithash.kernel.time

/**
 * Relógio real da máquina, usado pelos serviços em execução.
 *
 * É a única implementação de [TimeSource] que lê o relógio do sistema. Não tem teste unitário de
 * propósito: qualquer teste dependeria do relógio da máquina, o que as regras do projeto proíbem.
 * Nos testes, use [FixedTimeSource].
 */
object SystemTimeSource : TimeSource {
    /** Retorna `System.currentTimeMillis()`. */
    override fun nowMillis(): Long = System.currentTimeMillis()

    /** Retorna `System.nanoTime()`, que é monotônico (não volta no tempo se o relógio do sistema for ajustado). */
    override fun nanoTime(): Long = System.nanoTime()
}
