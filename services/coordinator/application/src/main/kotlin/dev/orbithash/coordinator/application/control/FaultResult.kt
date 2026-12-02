package dev.orbithash.coordinator.application.control

/**
 * Resultado de uma injeção de falha.
 *
 * @property message texto exibido na interface.
 */
data class FaultResult(
    val applied: Boolean,
    val message: String,
)
