package dev.orbithash.detector.infrastructure

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Aplicação Spring Boot do event-detector, que observa o fluxo de estados.
 *
 * Detecta colisões, escapes e órbitas completadas e publica os eventos correspondentes.
 */
@SpringBootApplication
internal class EventDetectorApplication

/**
 * Ponto de entrada do processo: inicia o contexto Spring de [EventDetectorApplication].
 *
 * @param args argumentos de linha de comando repassados ao Spring Boot.
 */
fun main(args: Array<String>) {
    runApplication<EventDetectorApplication>(*args)
}
