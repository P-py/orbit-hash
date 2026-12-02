package dev.orbithash.scenario.infrastructure

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Aplicação Spring Boot do scenario-service, o catálogo de cenários e o armazenamento de checkpoints.
 *
 * Gera os cenários sob demanda e persiste os checkpoints no PostgreSQL.
 */
@SpringBootApplication
internal class ScenarioServiceApplication

/** Ponto de entrada do processo: inicia o contexto Spring de [ScenarioServiceApplication]. */
fun main(args: Array<String>) {
    runApplication<ScenarioServiceApplication>(*args)
}
