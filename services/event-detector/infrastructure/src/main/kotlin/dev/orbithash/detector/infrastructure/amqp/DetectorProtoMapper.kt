package dev.orbithash.detector.infrastructure.amqp

import dev.orbithash.contracts.v1.DomainEvent
import dev.orbithash.contracts.v1.StateFrame
import dev.orbithash.contracts.v1.bodyEscaped
import dev.orbithash.contracts.v1.collisionDetected
import dev.orbithash.contracts.v1.orbitCompleted
import dev.orbithash.contracts.v1.vec2
import dev.orbithash.detector.domain.FrameData
import dev.orbithash.detector.domain.PhysicalEvent
import dev.orbithash.kernel.id.BodyId

/** Tradução entre as mensagens protobuf e o domínio do detector (camada anticorrupção). */
internal object DetectorProtoMapper {
    /**
     * Quadro de estado no domínio.
     *
     * @throws IllegalArgumentException se um id vier vazio ou os arrays tiverem tamanhos diferentes.
     */
    fun toFrame(frame: StateFrame): FrameData =
        FrameData(
            tick = frame.tick,
            simTime = frame.simTime,
            g = frame.params.g,
            escapeRadius = frame.params.escapeRadius,
            ids = frame.bodyIdsList.map(::BodyId),
            xs = frame.xsList.toDoubleArray(),
            ys = frame.ysList.toDoubleArray(),
            vxs = frame.vxsList.toDoubleArray(),
            vys = frame.vysList.toDoubleArray(),
            masses = frame.massesList.toDoubleArray(),
            radii = frame.radiiList.toDoubleArray(),
        )

    /** Evento físico no envelope `DomainEvent`, com a routing key de `docs/04` §6. */
    fun toProto(
        event: PhysicalEvent,
        tick: Long,
        eventId: String,
        occurredAtMillis: Long,
    ): Pair<String, DomainEvent> {
        val builder =
            DomainEvent
                .newBuilder()
                .setEventId(eventId)
                .setTick(tick)
                .setOccurredAtMs(occurredAtMillis)
        return when (event) {
            is PhysicalEvent.Collision ->
                "universe.collision" to
                    builder.setCollision(
                        collisionDetected {
                            bodyA = event.bodyA.value
                            bodyB = event.bodyB.value
                            position =
                                vec2 {
                                    x = event.position.x
                                    y = event.position.y
                                }
                            relativeSpeed = event.relativeSpeed
                        },
                    )
            is PhysicalEvent.Escape ->
                "universe.escape" to
                    builder.setEscaped(
                        bodyEscaped {
                            bodyId = event.bodyId.value
                            specificEnergy = event.specificEnergy
                        },
                    )
            is PhysicalEvent.OrbitCompleted ->
                "universe.orbit" to
                    builder.setOrbit(
                        orbitCompleted {
                            bodyId = event.bodyId.value
                            orbitNumber = event.orbitNumber
                            period = event.period
                        },
                    )
        }.let { (key, message) -> key to message.build() }
    }
}
