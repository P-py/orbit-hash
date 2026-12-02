package dev.orbithash.coordinator.infrastructure.grpc

import dev.orbithash.contracts.v1.computeForcesResponse
import dev.orbithash.coordinator.application.control.ClusterView
import dev.orbithash.coordinator.application.control.UniverseStatus
import dev.orbithash.coordinator.application.control.WorkerView
import dev.orbithash.coordinator.application.port.ForceRequest
import dev.orbithash.coordinator.domain.cluster.WorkerAddress
import dev.orbithash.coordinator.domain.cluster.WorkerStatus
import dev.orbithash.coordinator.domain.ring.PartitionPlan
import dev.orbithash.coordinator.domain.ring.RingPoint
import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CoordinatorProtoMapperTest {
    private val snapshot =
        UniverseSnapshot(
            universeId = UniverseId("principal"),
            scenarioId = ScenarioId("sistema-solar"),
            tick = 300,
            simTime = 0.6,
            params = PhysicsParams(39.47, 0.002, 0.001),
            escapeRadius = 60.0,
            bodies =
                listOf(
                    Body(
                        BodyId("sun"),
                        BodyKind.STAR,
                        "Sol",
                        1.0,
                        0.08,
                        Vector2(0.0, 0.0),
                        Vector2(-1e-6, 2e-6),
                        "cenario",
                    ),
                    Body(
                        BodyId("u-7"),
                        BodyKind.BLACK_HOLE,
                        "Abismo",
                        5.0,
                        0.05,
                        Vector2(3.5, -1.25),
                        Vector2(0.0, 0.5),
                        "Ana",
                    ),
                ),
            lastCommandSeq = 41,
        )

    @Test
    fun `deve preservar todo o estado quando o universo vai para protobuf e volta`() {
        val volta = CoordinatorProtoMapper.toDomain(CoordinatorProtoMapper.toProto(snapshot), UniverseId("outro"))

        assertEquals(snapshot, volta)
    }

    @Test
    fun `deve usar o universo do coordenador quando a mensagem vem sem identificador`() {
        val semId =
            CoordinatorProtoMapper
                .toProto(snapshot)
                .toBuilder()
                .clearUniverseId()
                .build()

        val dominio = CoordinatorProtoMapper.toDomain(semId, UniverseId("principal"))

        assertEquals(UniverseId("principal"), dominio.universeId)
    }

    @Test
    fun `deve enviar todos os corpos e só os índices da partição quando monta o pedido de um worker`() {
        val pedido =
            ForceRequest(
                tick = 9,
                plan = PartitionPlan(emptyMap()),
                bodies =
                    BodyArrays(
                        doubleArrayOf(1.0, 2.0, 3.0),
                        doubleArrayOf(4.0, 5.0, 6.0),
                        doubleArrayOf(0.1, 0.2, 0.3),
                    ),
                params = PhysicsParams(1.0, 0.01, 0.1),
                addresses = emptyMap(),
            )

        val proto = CoordinatorProtoMapper.toComputeRequest(pedido, intArrayOf(2, 0))

        assertEquals(9, proto.tick)
        assertEquals(listOf(1.0, 2.0, 3.0), proto.xsList)
        assertEquals(listOf(0.1, 0.2, 0.3), proto.massesList)
        assertEquals(listOf(2, 0), proto.targetIndicesList)
        assertEquals(0.1, proto.params.softening)
    }

    @Test
    fun `deve converter a resposta do worker e recusar quando faltam acelerações`() {
        val resposta =
            computeForcesResponse {
                targetIndices += listOf(2, 0)
                ax += listOf(0.5, -0.5)
                ay += listOf(1.0, -1.0)
                computeNanos = 1_500_000
            }

        val forcas = CoordinatorProtoMapper.toWorkerForces(WorkerId("w1"), resposta)

        assertContentEquals(intArrayOf(2, 0), forcas.targets)
        assertContentEquals(doubleArrayOf(0.5, -0.5), forcas.accelerations.xs)
        assertEquals(1_500_000, forcas.computeNanos)
        assertFailsWith<IllegalArgumentException> {
            CoordinatorProtoMapper.toWorkerForces(WorkerId("w1"), resposta.toBuilder().clearAx().build())
        }
    }

    @Test
    fun `deve converter status e visão do cluster com todos os campos`() {
        val status =
            UniverseStatus(UniverseId("principal"), ScenarioId("figura-oito"), 12, 0.012, 3, RunState.PAUSED, 2)
        val visao =
            ClusterView(
                workers =
                    listOf(
                        WorkerView(
                            WorkerId("w1"),
                            WorkerAddress("10.0.0.2", 9095),
                            WorkerStatus.ALIVE,
                            80,
                            7.5,
                            800,
                            3,
                        ),
                    ),
                ring = listOf(RingPoint(WorkerId("w1"), 0.25)),
                virtualNodesPerWorker = 128,
            )

        val statusProto = CoordinatorProtoMapper.toProto(status)
        val visaoProto = CoordinatorProtoMapper.toProto(visao)

        assertEquals("PAUSED", statusProto.state.name)
        assertEquals(2, statusProto.activeWorkers)
        assertEquals(0.012, statusProto.simTime)
        val worker = visaoProto.workersList.single()
        assertEquals("10.0.0.2:9095", worker.address)
        assertEquals(800, worker.artificialDelayMs)
        assertEquals(3, worker.colorIndex)
        assertEquals("ALIVE", worker.status.name)
        assertEquals(0.25, visaoProto.ringList.single().angle)
        assertEquals(128, visaoProto.virtualNodesPerWorker)
    }
}
