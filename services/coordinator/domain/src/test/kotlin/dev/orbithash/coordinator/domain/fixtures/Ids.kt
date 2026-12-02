package dev.orbithash.coordinator.domain.fixtures

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.WorkerId

/** Identificadores de workers a partir dos nomes. */
fun workers(vararg nomes: String): List<WorkerId> = nomes.map(::WorkerId)

/** [quantidade] identificadores de corpos (`body-0`, `body-1`, …). */
fun bodyIds(quantidade: Int): List<BodyId> = List(quantidade) { BodyId("body-$it") }
