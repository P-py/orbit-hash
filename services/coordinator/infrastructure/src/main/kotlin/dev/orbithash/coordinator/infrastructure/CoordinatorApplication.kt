package dev.orbithash.coordinator.infrastructure

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Aplicação Spring Boot do coordenador, a fonte da verdade do universo.
 *
 * Executa o laço de ticks, mantém o anel de hash e o registro de workers e ordena os comandos dos usuários.
 */
@SpringBootApplication
internal class CoordinatorApplication

/**
 * Ponto de entrada do processo: inicia o contexto Spring de [CoordinatorApplication].
 *
 * @param args argumentos de linha de comando repassados ao Spring Boot.
 */
fun main(args: Array<String>) {
    runApplication<CoordinatorApplication>(*args)
}
