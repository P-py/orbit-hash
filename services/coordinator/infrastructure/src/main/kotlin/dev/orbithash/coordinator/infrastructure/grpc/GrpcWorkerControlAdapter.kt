package dev.orbithash.coordinator.infrastructure.grpc

import com.google.protobuf.Empty
import dev.orbithash.contracts.v1.setArtificialDelayRequest
import dev.orbithash.coordinator.application.port.WorkerControlPort
import dev.orbithash.coordinator.domain.cluster.WorkerMember
import java.util.concurrent.TimeUnit

/** Envia ao worker os comandos de injeção de falha (atraso e queda). */
internal class GrpcWorkerControlAdapter(
    private val stubs: WorkerStubProvider,
) : WorkerControlPort {
    override suspend fun setArtificialDelay(
        member: WorkerMember,
        delayMs: Int,
    ) {
        stub(member).setArtificialDelay(setArtificialDelayRequest { this.delayMs = delayMs })
    }

    override suspend fun crash(member: WorkerMember) {
        stub(member).crash(Empty.getDefaultInstance())
    }

    private fun stub(member: WorkerMember) =
        stubs.stubFor(member.id, member.address).withDeadlineAfter(CALL_DEADLINE_MILLIS, TimeUnit.MILLISECONDS)

    private companion object {
        const val CALL_DEADLINE_MILLIS = 2_000L
    }
}
