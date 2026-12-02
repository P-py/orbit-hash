package dev.orbithash.gateway.infrastructure

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Aplicação Spring Boot do gateway, a borda HTTP e WebSocket dos navegadores.
 *
 * Serve a interface web, publica os comandos dos usuários na fila e repassa estado e eventos aos navegadores.
 */
@SpringBootApplication
internal class GatewayApplication

/**
 * Ponto de entrada do processo: inicia o contexto Spring de [GatewayApplication].
 *
 * @param args argumentos de linha de comando repassados ao Spring Boot.
 */
fun main(args: Array<String>) {
    runApplication<GatewayApplication>(*args)
}
