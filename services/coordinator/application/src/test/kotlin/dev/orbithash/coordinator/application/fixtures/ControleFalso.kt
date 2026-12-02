package dev.orbithash.coordinator.application.fixtures

import dev.orbithash.coordinator.application.port.WorkerControlPort
import dev.orbithash.coordinator.domain.cluster.WorkerMember
import dev.orbithash.kernel.id.WorkerId

/** Controle de workers falso: guarda os comandos e, com [falhar], lança exceção como uma chamada gRPC. */
class ControleFalso : WorkerControlPort {
    val atrasos = mutableListOf<Pair<WorkerId, Int>>()
    val quedas = mutableListOf<WorkerId>()
    var falhar = false

    override suspend fun setArtificialDelay(
        member: WorkerMember,
        delayMs: Int,
    ) {
        check(!falhar) { "UNAVAILABLE" }
        atrasos += member.id to delayMs
    }

    override suspend fun crash(member: WorkerMember) {
        check(!falhar) { "UNAVAILABLE" }
        quedas += member.id
    }
}
