package dev.orbithash.coordinator.domain.command

/**
 * Sequenciador que impõe uma ordem total aos comandos de todos os usuários e gateways.
 *
 * O listener da fila chama [offer] em sua própria thread; o laço de ticks chama [drain] no início de
 * cada tick e aplica os comandos em ordem de `seq`. Todos os usuários veem o mesmo resultado porque
 * existe uma única ordem.
 *
 * Numerar e enfileirar acontecem sob a mesma trava. Com um contador atômico e uma fila sem trava,
 * um comando poderia receber `seq` 5, ser ultrapassado pelo 6 e só entrar na fila depois que o 6 já
 * tivesse sido drenado e aplicado. Com a trava, a fila está sempre em ordem de `seq`. O volume de
 * comandos é baixo (limitado por usuário no gateway), então a disputa pela trava é desprezível.
 */
class CommandSequencer(
    initialSeq: Long = 0,
) {
    private val lock = Any()
    private var lastSeq = initialSeq
    private val pending = ArrayList<SequencedCommand>()

    /** Último número de sequência atribuído. */
    val lastSequence: Long get() = synchronized(lock) { lastSeq }

    /**
     * Numera e guarda um comando.
     *
     * @return o `seq` atribuído.
     */
    fun offer(command: UserCommand): Long =
        synchronized(lock) {
            lastSeq += 1
            pending += SequencedCommand(lastSeq, command)
            lastSeq
        }

    /** Retira e devolve todos os comandos pendentes, em ordem crescente de `seq`. */
    fun drain(): List<SequencedCommand> =
        synchronized(lock) {
            val drained = pending.toList()
            pending.clear()
            drained
        }

    /**
     * Ajusta o contador depois de restaurar um checkpoint, para que o próximo comando receba `lastSeq + 1`.
     *
     * Deve ser chamado antes de aceitar comandos.
     *
     * @throws IllegalArgumentException se [lastSeq] for negativo.
     */
    fun restore(lastSeq: Long) {
        require(lastSeq >= 0) { "O último seq não pode ser negativo: $lastSeq" }
        synchronized(lock) { this.lastSeq = lastSeq }
    }
}
