package dev.orbithash.worker.application

/**
 * Próximo passo do laço de pertencimento.
 *
 * @property delayMillis espera antes de executar a ação.
 */
data class RegistrationStep(
    val action: RegistrationAction,
    val delayMillis: Long,
)
