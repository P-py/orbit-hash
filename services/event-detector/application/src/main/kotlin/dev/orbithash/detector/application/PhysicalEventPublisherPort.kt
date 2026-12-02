package dev.orbithash.detector.application

import dev.orbithash.detector.domain.PhysicalEvent

/** Publicação dos eventos físicos para os demais serviços. */
fun interface PhysicalEventPublisherPort {
    /** Publica os eventos percebidos no quadro do [tick], na ordem recebida. */
    fun publish(
        tick: Long,
        events: List<PhysicalEvent>,
    )
}
