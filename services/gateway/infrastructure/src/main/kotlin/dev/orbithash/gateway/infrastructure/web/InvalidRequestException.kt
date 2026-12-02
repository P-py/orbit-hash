package dev.orbithash.gateway.infrastructure.web

/** Pedido REST com um valor fora das regras do contrato; vira 400 `pedido-invalido` com a mensagem. */
internal class InvalidRequestException(
    message: String,
) : RuntimeException(message)
