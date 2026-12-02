package dev.orbithash.contracts.v1

import kotlin.test.Test
import kotlin.test.assertEquals

class ContractsSerializationTest {
    @Test
    fun `deve reconstruir o mesmo comando quando ele vai para bytes e volta`() {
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

        val decoded = UserCommand.parseFrom(command.toByteArray())

        assertEquals(command, decoded)
        assertEquals(UserCommand.PayloadCase.SPAWN, decoded.payloadCase)
        assertEquals(BodyKind.PLANET, decoded.spawn.kind)
    }

    @Test
    fun `deve reconstruir o evento quando o payload é definido em outro arquivo proto`() {
        val event =
            domainEvent {
                eventId = "evento-42"
                tick = 1_200L
                occurredAtMs = 1_764_633_600_000L
                clusterView =
                    clusterView {
                        workers +=
                            workerView {
                                workerId = "worker-a"
                                assignedBodies = 3_000
                            }
                    }
            }

        val decoded = DomainEvent.parseFrom(event.toByteArray())

        assertEquals(event, decoded)
        assertEquals(DomainEvent.PayloadCase.CLUSTER_VIEW, decoded.payloadCase)
        assertEquals(
            3_000,
            decoded.clusterView.workersList
                .single()
                .assignedBodies,
        )
    }
}
