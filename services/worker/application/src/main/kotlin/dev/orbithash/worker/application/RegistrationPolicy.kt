package dev.orbithash.worker.application

import kotlin.math.min

/**
 * Decide quando o worker se registra e quando envia heartbeats.
 *
 * - O primeiro registro é imediato. Se falhar (coordenador ainda subindo, por exemplo), as tentativas
 *   seguem com espera crescente: 0,5 s, 1 s, 2 s, 4 s e no máximo 5 s.
 * - Registrado, o worker envia heartbeats no intervalo informado pelo coordenador.
 * - Heartbeat com `known = false` (o coordenador reiniciou ou declarou o worker morto) leva a um novo
 *   registro imediato.
 * - Heartbeat que falha (coordenador fora do ar) não muda nada: o worker continua tentando no mesmo
 *   intervalo, e o coordenador, ao voltar, responde `known = false`.
 *
 * Não é segura para várias threads: deve ser usada por um único laço.
 */
class RegistrationPolicy(
    private val initialBackoffMillis: Long = DEFAULT_INITIAL_BACKOFF_MILLIS,
    private val maxBackoffMillis: Long = DEFAULT_MAX_BACKOFF_MILLIS,
) {
    private var failedRegistrations = 0
    private var heartbeatIntervalMillis = DEFAULT_HEARTBEAT_INTERVAL_MILLIS

    /** Indica se o worker está registrado no coordenador. */
    var isRegistered: Boolean = false
        private set

    /** Próximo passo do laço. */
    fun next(): RegistrationStep =
        if (isRegistered) {
            RegistrationStep(RegistrationAction.HEARTBEAT, heartbeatIntervalMillis)
        } else {
            RegistrationStep(RegistrationAction.REGISTER, backoff())
        }

    /**
     * O coordenador aceitou o registro.
     *
     * @param heartbeatIntervalMillis intervalo pedido; valores não positivos mantêm o anterior.
     */
    fun onRegistered(heartbeatIntervalMillis: Long) {
        isRegistered = true
        failedRegistrations = 0
        if (heartbeatIntervalMillis > 0) this.heartbeatIntervalMillis = heartbeatIntervalMillis
    }

    /**
     * Resposta de um heartbeat; `known = false` exige registrar de novo.
     *
     * @return `true` quando o worker acaba de ser excluído do cluster (estava registrado e o coordenador
     *   não o conhece mais).
     */
    fun onHeartbeat(known: Boolean): Boolean {
        val dropped = isRegistered && !known
        if (!known) isRegistered = false
        return dropped
    }

    /** A chamada falhou (rede, prazo ou coordenador fora do ar). */
    fun onFailure() {
        if (!isRegistered) failedRegistrations += 1
    }

    private fun backoff(): Long {
        if (failedRegistrations == 0) return 0
        val exponential = initialBackoffMillis shl min(failedRegistrations - 1, MAX_SHIFT)
        return min(exponential, maxBackoffMillis)
    }

    /** Valores padrão. */
    companion object {
        const val DEFAULT_INITIAL_BACKOFF_MILLIS = 500L
        const val DEFAULT_MAX_BACKOFF_MILLIS = 5_000L
        const val DEFAULT_HEARTBEAT_INTERVAL_MILLIS = 1_000L

        /** Evita estouro do deslocamento depois de muitas falhas; o teto já foi atingido bem antes. */
        private const val MAX_SHIFT = 20
    }
}
