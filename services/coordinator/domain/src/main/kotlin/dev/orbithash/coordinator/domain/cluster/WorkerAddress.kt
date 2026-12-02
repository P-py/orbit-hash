package dev.orbithash.coordinator.domain.cluster

/**
 * Endereço gRPC em que um worker atende o cálculo de forças.
 *
 * @throws IllegalArgumentException se o host estiver em branco ou a porta fora de `1..65535`.
 */
data class WorkerAddress(
    val host: String,
    val port: Int,
) {
    init {
        require(host.isNotBlank()) { "O host do worker não pode ficar em branco" }
        require(port in VALID_PORTS) { "Porta inválida para o worker: $port" }
    }

    /** Forma `host:porta`, usada na interface e nos logs. */
    override fun toString(): String = "$host:$port"

    private companion object {
        val VALID_PORTS = 1..65_535
    }
}
