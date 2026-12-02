package dev.orbithash.coordinator.application.fixtures

import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.GravityKernel
import dev.orbithash.physics.LeapfrogIntegrator
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import dev.orbithash.physics.VectorArrays
import kotlin.random.Random

/** Parâmetros físicos dos cenários de teste. */
val PARAMETROS = PhysicsParams(g = 1.0, dt = 0.01, softening = 0.1)

/** Universo aleatório, mas reproduzível, com [quantidade] corpos. */
fun cenarioAleatorio(
    quantidade: Int,
    semente: Int = 42,
): UniverseSnapshot {
    val random = Random(semente)
    val corpos =
        List(quantidade) { i ->
            Body(
                id = BodyId("corpo-$i"),
                kind = BodyKind.ASTEROID,
                name = "Corpo $i",
                mass = random.nextDouble(0.1, 1.0),
                radius = 0.05,
                position = Vector2(random.nextDouble(-10.0, 10.0), random.nextDouble(-10.0, 10.0)),
                velocity = Vector2(random.nextDouble(-0.5, 0.5), random.nextDouble(-0.5, 0.5)),
                createdBy = "cenario",
            )
        }
    return UniverseSnapshot(UniverseId("principal"), ScenarioId("teste"), 0, 0.0, PARAMETROS, 50.0, corpos, 0)
}

/** Posições e velocidades de referência, calculadas localmente com a física pura. */
class Referencia(
    val bodies: BodyArrays,
    val velocities: VectorArrays,
)

/** Simula [ticks] passos KDK de [snapshot] num só processo, sem coordenador nem workers. */
fun simularLocalmente(
    snapshot: UniverseSnapshot,
    ticks: Int,
): Referencia {
    val corpos = snapshot.bodies
    val bodies = BodyArrays.of(corpos)
    val velocities =
        VectorArrays(
            DoubleArray(corpos.size) { corpos[it].velocity.x },
            DoubleArray(corpos.size) { corpos[it].velocity.y },
        )
    val todos = IntArray(corpos.size) { it }
    val accelerations = VectorArrays.zeros(corpos.size)
    GravityKernel.accelerations(bodies, todos, snapshot.params, accelerations)
    repeat(ticks) {
        LeapfrogIntegrator.halfKick(velocities, accelerations, snapshot.params.dt)
        LeapfrogIntegrator.drift(bodies, velocities, snapshot.params.dt)
        GravityKernel.accelerations(bodies, todos, snapshot.params, accelerations)
        LeapfrogIntegrator.halfKick(velocities, accelerations, snapshot.params.dt)
    }
    return Referencia(bodies, velocities)
}
