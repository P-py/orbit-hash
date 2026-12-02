package dev.orbithash.coordinator.domain.fixtures

import dev.orbithash.coordinator.domain.universe.Universe
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2

/** Parâmetros físicos usados nos testes do coordenador. */
val PARAMETROS = PhysicsParams(g = 1.0, dt = 0.01, softening = 0.1)

/** Corpo de cenário válido para testes. */
fun umCorpo(
    id: String,
    position: Vector2 = Vector2.ZERO,
    velocity: Vector2 = Vector2.ZERO,
    mass: Double = 1.0,
): Body = Body(BodyId(id), BodyKind.PLANET, id, mass, 0.05, position, velocity, "cenario")

/** Estado completo de um universo de teste com os corpos dados. */
fun umSnapshot(
    bodies: List<Body>,
    tick: Long = 0,
    lastCommandSeq: Long = 0,
): UniverseSnapshot =
    UniverseSnapshot(
        UniverseId("principal"),
        ScenarioId("teste"),
        tick,
        tick * PARAMETROS.dt,
        PARAMETROS,
        50.0,
        bodies,
        lastCommandSeq,
    )

/** Universo de teste com os corpos dados. */
fun umUniverso(
    bodies: List<Body>,
    maxBodies: Int = Universe.DEFAULT_MAX_BODIES,
): Universe = Universe.fromSnapshot(umSnapshot(bodies), maxBodies)
