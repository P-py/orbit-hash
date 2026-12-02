package dev.orbithash.worker.infrastructure.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Configuração `orbithash.worker`.
 *
 * @property id identificador do worker; vazio = `worker-<hostname>`. Necessário ao rodar vários workers
 *   na mesma máquina sem Docker, onde todos teriam o mesmo hostname.
 * @property advertisedHost endereço anunciado ao coordenador; vazio = IP do contêiner.
 */
@ConfigurationProperties("orbithash.worker")
internal data class WorkerProperties(
    val id: String? = null,
    val advertisedHost: String? = null,
)
