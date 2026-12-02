package dev.orbithash.scenario.infrastructure.grpc

import dev.orbithash.contracts.v1.ListScenariosResponse
import dev.orbithash.contracts.v1.UniverseSnapshot
import dev.orbithash.contracts.v1.body
import dev.orbithash.contracts.v1.listScenariosResponse
import dev.orbithash.contracts.v1.physicsParams
import dev.orbithash.contracts.v1.scenarioSummary
import dev.orbithash.contracts.v1.universeSnapshot
import dev.orbithash.contracts.v1.vec2
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import dev.orbithash.scenario.domain.GeneratedScenario
import dev.orbithash.scenario.domain.ScenarioSummary
import dev.orbithash.contracts.v1.Body as ProtoBody
import dev.orbithash.contracts.v1.BodyKind as ProtoBodyKind
import dev.orbithash.contracts.v1.PhysicsParams as ProtoPhysicsParams
import dev.orbithash.contracts.v1.Vec2 as ProtoVec2

/** Tradução entre o domínio do catálogo e as mensagens protobuf (camada anticorrupção). */
internal object ScenarioProtoMapper {
    /** Cenário gerado como estado inicial do universo (tick 0, sem identificador de universo). */
    fun toProto(scenario: GeneratedScenario): UniverseSnapshot =
        universeSnapshot {
            scenarioId = scenario.scenarioId.value
            params = toProto(scenario.params, scenario.escapeRadius)
            bodies += scenario.bodies.map(::toProto)
        }

    /** Lista de cenários. */
    fun toProto(summaries: List<ScenarioSummary>): ListScenariosResponse =
        listScenariosResponse {
            scenarios +=
                summaries.map {
                    scenarioSummary {
                        id = it.id.value
                        name = it.name
                        description = it.description
                        defaultBodyCount = it.defaultBodyCount
                        acceptsBodyCount = it.acceptsBodyCount
                    }
                }
        }

    /** Corpo do domínio em protobuf. */
    fun toProto(body: Body): ProtoBody =
        body {
            id = body.id.value
            kind = ProtoBodyKind.valueOf(body.kind.name)
            name = body.name
            mass = body.mass
            radius = body.radius
            position = toProto(body.position)
            velocity = toProto(body.velocity)
            createdBy = body.createdBy
        }

    /** Corpo protobuf no domínio. */
    fun toDomain(body: ProtoBody): Body =
        Body(
            id = BodyId(body.id),
            kind = BodyKind.valueOf(body.kind.name),
            name = body.name,
            mass = body.mass,
            radius = body.radius,
            position = toDomain(body.position),
            velocity = toDomain(body.velocity),
            createdBy = body.createdBy,
        )

    /** Parâmetros físicos e raio de escape em protobuf. */
    fun toProto(
        params: PhysicsParams,
        escapeRadius: Double,
    ): ProtoPhysicsParams =
        physicsParams {
            g = params.g
            dt = params.dt
            softening = params.softening
            this.escapeRadius = escapeRadius
        }

    /** Parâmetros físicos protobuf no domínio (o raio de escape é lido à parte). */
    fun toDomain(params: ProtoPhysicsParams): PhysicsParams = PhysicsParams(params.g, params.dt, params.softening)

    private fun toProto(vector: Vector2): ProtoVec2 =
        vec2 {
            x = vector.x
            y = vector.y
        }

    private fun toDomain(vector: ProtoVec2): Vector2 = Vector2(vector.x, vector.y)
}
