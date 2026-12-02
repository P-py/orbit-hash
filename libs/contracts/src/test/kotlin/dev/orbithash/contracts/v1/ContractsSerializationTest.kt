package dev.orbithash.contracts.v1

import kotlin.test.Test
import kotlin.test.assertEquals

class ContractsSerializationTest {
    @Test
    fun `deve reconstruir o mesmo comando quando ele vai para bytes e volta`() {
        // dado
        val command =
            userCommand {
                commandId = "3f6c1a0e-0000-4000-8000-000000000001"
                issuedBy = "Ana"
                gatewayId = "gateway-1"
                issuedAtMs = 1_764_633_600_000L
                spawn =
                    spawnBody {
                        kind = BodyKind.PLANET
                        mass = 0.001
                        position =
                            vec2 {
                                x = 3.2
                                y = -1.0
                            }
                        velocity =
                            vec2 {
                                x = 0.0
                                y = 0.55
                            }
                        name = "Planeta da Ana"
                    }
            }

        // quando
        val decoded = UserCommand.parseFrom(command.toByteArray())

        // então
        assertEquals(command, decoded)
        assertEquals(UserCommand.PayloadCase.SPAWN, decoded.payloadCase)
        assertEquals(BodyKind.PLANET, decoded.spawn.kind)
    }

    @Test
    fun `deve reconstruir o evento quando o payload é definido em outro arquivo proto`() {
        // dado
        val event =
            domainEvent {
                eventId = "evento-42"
                tick = 1_200L
                occurredAtMs = 1_764_633_600_000L
                benchmarkFinished =
                    benchmarkRun {
                        benchmarkId = "bench-1"
                        label = "4 workers"
                        workers = 4
                        bodies = 3_000
                        ticks = 100
                        avgTickMs = 41.5
                        p95TickMs = 48.25
                        avgComputeMs = 35.0
                        avgOverheadMs = 6.5
                        createdAtMs = 1_764_633_600_000L
                    }
            }

        // quando
        val decoded = DomainEvent.parseFrom(event.toByteArray())

        // então
        assertEquals(event, decoded)
        assertEquals(DomainEvent.PayloadCase.BENCHMARK_FINISHED, decoded.payloadCase)
        assertEquals(3_000, decoded.benchmarkFinished.bodies)
    }
}
