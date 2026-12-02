package dev.orbithash.scenario.infrastructure

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Aplicação Spring Boot do scenario-service, o catálogo de cenários e o armazenamento de checkpoints e benchmarks.
 *
 * Gera os cenários sob demanda e persiste checkpoints e resultados de benchmark no PostgreSQL.
 */
@SpringBootApplication
internal class ScenarioServiceApplication

/**
 * Ponto de entrada do processo: inicia o contexto Spring de [ScenarioServiceApplication].
 *
 * @param args argumentos de linha de comando repassados ao Spring Boot.
 */
fun main(args: Array<String>) {
    runApplication<ScenarioServiceApplication>(*args)
}
