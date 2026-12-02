package dev.orbithash.worker.infrastructure

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Aplicação Spring Boot do worker, que calcula as forças gravitacionais da sua fatia de corpos.
 *
 * Atende o coordenador por gRPC e se registra nele com heartbeats periódicos.
 */
@SpringBootApplication
internal class WorkerApplication

/**
 * Ponto de entrada do processo: inicia o contexto Spring de [WorkerApplication].
 *
 * @param args argumentos de linha de comando repassados ao Spring Boot.
 */
fun main(args: Array<String>) {
    runApplication<WorkerApplication>(*args)
}
