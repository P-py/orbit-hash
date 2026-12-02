package dev.orbithash.worker.infrastructure.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Configuração `orbithash.worker`.
 *
 * @property advertisedHost endereço anunciado ao coordenador; vazio = IP do contêiner.
 */
@ConfigurationProperties("orbithash.worker")
internal data class WorkerProperties(
    val advertisedHost: String? = null,
)
