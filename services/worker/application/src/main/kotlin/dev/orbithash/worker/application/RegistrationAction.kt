package dev.orbithash.worker.application

/** Próxima chamada do worker ao coordenador. */
enum class RegistrationAction {
    REGISTER,
    HEARTBEAT,
}
