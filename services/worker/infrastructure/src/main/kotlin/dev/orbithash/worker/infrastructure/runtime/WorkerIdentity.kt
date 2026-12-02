package dev.orbithash.worker.infrastructure.runtime

import java.net.InetAddress
import java.util.UUID

/**
 * Identidade do processo do worker no cluster.
 *
 * @property workerId `worker-<hostname>`; no Docker, o hostname é o id do contêiner.
 * @property incarnation UUID novo a cada inicialização, para o coordenador distinguir um reinício.
 * @property advertisedHost endereço que o coordenador usa para chamar o worker.
 */
internal data class WorkerIdentity(
    val workerId: String,
    val incarnation: String,
    val advertisedHost: String,
    val port: Int,
) {
    companion object {
        /**
         * Identidade da máquina atual.
         *
         * @param workerId sobrescreve o identificador (por padrão, `worker-<hostname>`).
         * @param advertisedHost sobrescreve o endereço anunciado (por padrão, o IP do contêiner).
         */
        fun detect(
            workerId: String?,
            advertisedHost: String?,
            port: Int,
        ): WorkerIdentity {
            val local = InetAddress.getLocalHost()
            return WorkerIdentity(
                workerId = workerId?.takeIf { it.isNotBlank() } ?: "worker-${local.hostName}",
                incarnation = UUID.randomUUID().toString(),
                advertisedHost = advertisedHost?.takeIf { it.isNotBlank() } ?: local.hostAddress,
                port = port,
            )
        }
    }
}
