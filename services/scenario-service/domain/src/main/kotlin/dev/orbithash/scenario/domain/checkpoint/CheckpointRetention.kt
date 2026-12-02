package dev.orbithash.scenario.domain.checkpoint

/**
 * Política de retenção de checkpoints: cada universo guarda só os [keep] mais recentes.
 *
 * "Mais recente" é o de maior identificador, não o de maior tick: carregar um cenário volta o tick a
 * zero, e o checkpoint do cenário novo precisa vencer os do cenário anterior.
 */
class CheckpointRetention(
    val keep: Int = DEFAULT_KEEP,
) {
    init {
        require(keep > 0) { "A retenção deve guardar ao menos um checkpoint" }
    }

    /** Identificadores que passaram do limite e devem ser apagados, entre os checkpoints de um universo. */
    fun expired(ids: Collection<Long>): List<Long> = ids.sortedDescending().drop(keep)

    /** Valores padrão. */
    companion object {
        /** Checkpoints guardados por universo. */
        const val DEFAULT_KEEP = 20
    }
}
