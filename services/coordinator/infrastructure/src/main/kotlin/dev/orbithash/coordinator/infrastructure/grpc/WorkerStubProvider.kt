package dev.orbithash.coordinator.infrastructure.grpc

import dev.orbithash.contracts.v1.ForceCalculatorGrpcKt
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.kernel.id.WorkerId

/** Fornece o stub gRPC de cada worker; separado do pool de canais para os testes não abrirem conexões. */
internal interface WorkerStubProvider {
    /** Stub do worker no endereço informado (o canal é recriado se o endereço mudou). */
    fun stubFor(
        workerId: WorkerId,
        address: WorkerAddress,
    ): ForceCalculatorGrpcKt.ForceCalculatorCoroutineStub

    /** Fecha os canais dos workers que não estão em [workerIds]. */
    fun retainOnly(workerIds: Set<WorkerId>)
}
