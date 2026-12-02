package dev.orbithash.scenario.infrastructure.grpc

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import kotlin.test.Test
import kotlin.test.assertEquals

class ScenarioProtoMapperTest {
    @Test
    fun `deve preservar todos os campos quando um corpo vai para protobuf e volta`() {
        val corpo =
            Body(
                BodyId("u-17"),
                BodyKind.BLACK_HOLE,
                "Abismo",
                5.5,
                0.05,
                Vector2(1.5, -2.25),
                Vector2(-0.125, 3.0),
                "Ana",
            )

        val volta = ScenarioProtoMapper.toDomain(ScenarioProtoMapper.toProto(corpo))

        assertEquals(corpo, volta)
    }

    @Test
    fun `deve preservar os parâmetros físicos e o raio de escape quando vão para protobuf e voltam`() {
        val parametros = PhysicsParams(g = 39.47, dt = 0.002, softening = 0.001)

        val proto = ScenarioProtoMapper.toProto(parametros, escapeRadius = 60.0)

        assertEquals(parametros, ScenarioProtoMapper.toDomain(proto))
        assertEquals(60.0, proto.escapeRadius)
    }
}
