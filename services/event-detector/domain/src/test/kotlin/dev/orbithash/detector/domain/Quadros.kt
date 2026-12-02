package dev.orbithash.detector.domain

import dev.orbithash.kernel.id.BodyId

/** Corpo de um quadro de teste. */
data class Corpo(
    val id: String,
    val x: Double,
    val y: Double,
    val vx: Double = 0.0,
    val vy: Double = 0.0,
    val massa: Double = 1e-6,
    val raio: Double = 0.01,
)

/** Monta um quadro com G = 1 a partir de uma lista de corpos. */
fun quadro(
    tick: Long,
    tempo: Double,
    corpos: List<Corpo>,
    raioDeEscape: Double = 50.0,
) = FrameData(
    tick,
    tempo,
    1.0,
    raioDeEscape,
    corpos.map { BodyId(it.id) },
    corpos.map { it.x }.toDoubleArray(),
    corpos.map { it.y }.toDoubleArray(),
    corpos.map { it.vx }.toDoubleArray(),
    corpos.map { it.vy }.toDoubleArray(),
    corpos.map { it.massa }.toDoubleArray(),
    corpos.map { it.raio }.toDoubleArray(),
)
