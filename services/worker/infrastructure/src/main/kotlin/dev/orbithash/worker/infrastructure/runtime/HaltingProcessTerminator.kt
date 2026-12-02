package dev.orbithash.worker.infrastructure.runtime

/**
 * Encerra o processo com `Runtime.halt`, sem executar os ganchos de desligamento.
 *
 * É de propósito: uma queda injetada deve parecer uma queda real. Um desligamento limpo avisaria o
 * coordenador (`Deregister`) e a demonstração da detecção de falhas perderia o sentido.
 */
internal class HaltingProcessTerminator : ProcessTerminator {
    override fun haltAfter(delayMillis: Long) {
        Thread {
            Thread.sleep(delayMillis)
            Runtime.getRuntime().halt(CRASH_EXIT_CODE)
        }.apply { isDaemon = true }.start()
    }

    private companion object {
        const val CRASH_EXIT_CODE = 137
    }
}
