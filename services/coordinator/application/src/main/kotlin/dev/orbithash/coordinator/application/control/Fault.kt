package dev.orbithash.coordinator.application.control

/** Falha injetada num worker pela interface. */
sealed interface Fault {
    /** Atraso artificial antes de cada cálculo, de 0 a 3000 ms. */
    data class Delay(
        val millis: Int,
    ) : Fault

    /** Queda do processo do worker. */
    data object Crash : Fault
}
