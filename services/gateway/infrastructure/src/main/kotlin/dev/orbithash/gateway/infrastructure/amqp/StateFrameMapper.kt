package dev.orbithash.gateway.infrastructure.amqp

import dev.orbithash.contracts.v1.StateFrame
import dev.orbithash.gateway.application.FrameData

/** Tradução do quadro protobuf para o quadro da aplicação (camada anticorrupção). */
internal object StateFrameMapper {
    /** Quadro protobuf como [FrameData]. */
    fun toFrame(frame: StateFrame): FrameData =
        FrameData(
            tick = frame.tick,
            simTime = frame.simTime,
            state = frame.state.name,
            g = frame.params.g,
            ids = frame.bodyIdsList,
            kinds = frame.kindsValueList.toIntArray(),
            xs = frame.xsList.toDoubleArray(),
            ys = frame.ysList.toDoubleArray(),
            vxs = frame.vxsList.toDoubleArray(),
            vys = frame.vysList.toDoubleArray(),
            radii = frame.radiiList.toDoubleArray(),
            masses = frame.massesList.toDoubleArray(),
            owners = frame.ownerColorList.toIntArray(),
        )
}
