package dev.orbithash.coordinator.infrastructure.grpc

import dev.orbithash.contracts.v1.ForceCalculatorGrpcKt
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.kernel.id.WorkerId
import io.grpc.ManagedChannel
import io.grpc.ManagedChannelBuilder
import org.springframework.beans.factory.DisposableBean
import java.util.concurrent.ConcurrentHashMap

/**
 * Um canal gRPC por worker, criado na primeira chamada e fechado quando o worker sai.
 *
 * Os endereços só são conhecidos em tempo de execução (cada worker se registra com o IP do contêiner),
 * por isso os canais não vêm da configuração do Spring.
 */
internal class WorkerChannelPool(
    private val maxInboundMessageBytes: Int = DEFAULT_MAX_INBOUND_BYTES,
) : WorkerStubProvider,
    DisposableBean {
    private val channels = ConcurrentHashMap<WorkerId, Pair<WorkerAddress, ManagedChannel>>()

    override fun stubFor(
        workerId: WorkerId,
        address: WorkerAddress,
    ): ForceCalculatorGrpcKt.ForceCalculatorCoroutineStub {
        val (_, channel) =
            checkNotNull(
                channels.compute(workerId) { _, current ->
                    if (current != null && current.first == address) {
                        current
                    } else {
                        current?.second?.shutdownNow()
                        address to open(address)
                    }
                },
            )
        return ForceCalculatorGrpcKt.ForceCalculatorCoroutineStub(channel)
    }

    override fun retainOnly(workerIds: Set<WorkerId>) {
        channels.keys.filter { it !in workerIds }.forEach { id -> channels.remove(id)?.second?.shutdownNow() }
    }

    /** Quantidade de canais abertos. */
    fun size(): Int = channels.size

    override fun destroy() = retainOnly(emptySet())

    private fun open(address: WorkerAddress): ManagedChannel =
        ManagedChannelBuilder
            .forAddress(address.host, address.port)
            .usePlaintext()
            .maxInboundMessageSize(maxInboundMessageBytes)
            .build()

    private companion object {
        /** Quadros com muitos corpos passam de 4 MB (o padrão do gRPC); 32 MB dá folga. */
        const val DEFAULT_MAX_INBOUND_BYTES = 32 * 1024 * 1024
    }
}
