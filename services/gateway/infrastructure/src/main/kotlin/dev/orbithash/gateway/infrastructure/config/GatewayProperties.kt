package dev.orbithash.gateway.infrastructure.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Configuração `orbithash.gateway`.
 *
 * @property id identificador do gateway; também dá nome às filas exclusivas dele no RabbitMQ.
 */
@ConfigurationProperties("orbithash.gateway")
internal data class GatewayProperties(
    val id: String = "gateway-local",
)
