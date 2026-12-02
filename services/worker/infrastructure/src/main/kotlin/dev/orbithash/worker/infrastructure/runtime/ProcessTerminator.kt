package dev.orbithash.worker.infrastructure.runtime

/** Encerra o processo do worker; separado para os testes não derrubarem a JVM. */
internal fun interface ProcessTerminator {
    /** Agenda o encerramento abrupto do processo depois de [delayMillis]. */
    fun haltAfter(delayMillis: Long)
}
