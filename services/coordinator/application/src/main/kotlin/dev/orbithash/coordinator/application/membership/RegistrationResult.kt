package dev.orbithash.coordinator.application.membership

/** Resposta ao registro de um worker. */
data class RegistrationResult(
    val accepted: Boolean,
    val heartbeatIntervalMillis: Long,
)
