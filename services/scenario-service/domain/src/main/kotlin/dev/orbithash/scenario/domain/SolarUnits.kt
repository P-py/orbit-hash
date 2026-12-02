package dev.orbithash.scenario.domain

import dev.orbithash.physics.PhysicsParams
import kotlin.math.PI

/**
 * Unidades astronômicas, anos e massas solares (`G = 4π²`), compartilhadas pelos cenários que usam a
 * escala do Sistema Solar.
 */
internal object SolarUnits {
    /** Passo de 0,002 ano (~17 horas) e suavização de 0,001 UA. */
    val PARAMS = PhysicsParams(g = 4 * PI * PI, dt = 0.002, softening = 0.001)

    /** Distância (UA) além da qual um corpo pode ser considerado em escape: o dobro da órbita de Netuno. */
    const val ESCAPE_RADIUS = 60.0
}
