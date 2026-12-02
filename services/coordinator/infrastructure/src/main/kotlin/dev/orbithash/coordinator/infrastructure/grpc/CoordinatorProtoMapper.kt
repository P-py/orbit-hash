package dev.orbithash.coordinator.infrastructure.grpc

import dev.orbithash.contracts.v1.ComputeForcesRequest
import dev.orbithash.contracts.v1.ComputeForcesResponse
import dev.orbithash.contracts.v1.body
import dev.orbithash.contracts.v1.clusterView
import dev.orbithash.contracts.v1.computeForcesRequest
import dev.orbithash.contracts.v1.physicsParams
import dev.orbithash.contracts.v1.ringPoint
import dev.orbithash.contracts.v1.universeSnapshot
import dev.orbithash.contracts.v1.universeStatus
import dev.orbithash.contracts.v1.vec2
import dev.orbithash.contracts.v1.workerView
import dev.orbithash.coordinator.application.control.ClusterView
import dev.orbithash.coordinator.application.control.UniverseStatus
import dev.orbithash.coordinator.application.port.ForceRequest
import dev.orbithash.coordinator.application.port.WorkerForces
import dev.orbithash.coordinator.domain.cluster.WorkerStatus
import dev.orbithash.coordinator.domain.universe.RunState
import dev.orbithash.coordinator.domain.universe.UniverseSnapshot
import dev.orbithash.kernel.id.BodyId
import dev.orbithash.kernel.id.ScenarioId
import dev.orbithash.kernel.id.UniverseId
import dev.orbithash.kernel.id.WorkerId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.Vector2
import dev.orbithash.physics.VectorArrays
import dev.orbithash.contracts.v1.Body as ProtoBody
import dev.orbithash.contracts.v1.BodyKind as ProtoBodyKind
import dev.orbithash.contracts.v1.ClusterView as ProtoClusterView
import dev.orbithash.contracts.v1.PhysicsParams as ProtoPhysicsParams
import dev.orbithash.contracts.v1.RunState as ProtoRunState
import dev.orbithash.contracts.v1.UniverseSnapshot as ProtoUniverseSnapshot
import dev.orbithash.contracts.v1.UniverseStatus as ProtoUniverseStatus
import dev.orbithash.contracts.v1.Vec2 as ProtoVec2
import dev.orbithash.contracts.v1.WorkerStatus as ProtoWorkerStatus

/** Tradução entre o domínio do coordenador e as mensagens protobuf (camada anticorrupção). */
internal object CoordinatorProtoMapper {
    /**
     * Estado do universo vindo do scenario-service ou de um checkpoint.
     *
     * @param defaultUniverseId usado quando a mensagem não traz identificador (cenário recém-gerado).
     */
    fun toDomain(
        snapshot: ProtoUniverseSnapshot,
        defaultUniverseId: UniverseId,
    ): UniverseSnapshot =
        UniverseSnapshot(
            universeId = if (snapshot.universeId.isBlank()) defaultUniverseId else UniverseId(snapshot.universeId),
            scenarioId = ScenarioId(snapshot.scenarioId),
            tick = snapshot.tick,
            simTime = snapshot.simTime,
            params = toDomain(snapshot.params),
            escapeRadius = snapshot.params.escapeRadius,
            bodies = snapshot.bodiesList.map(::toDomain),
            lastCommandSeq = snapshot.lastCommandSeq,
        )

    /** Estado do universo para checkpoints. */
    fun toProto(snapshot: UniverseSnapshot): ProtoUniverseSnapshot =
        universeSnapshot {
            universeId = snapshot.universeId.value
            scenarioId = snapshot.scenarioId.value
            tick = snapshot.tick
            simTime = snapshot.simTime
            params = toProto(snapshot.params, snapshot.escapeRadius)
            bodies += snapshot.bodies.map(::toProto)
            lastCommandSeq = snapshot.lastCommandSeq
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
            position = Vector2(body.position.x, body.position.y),
            velocity = Vector2(body.velocity.x, body.velocity.y),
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

    /** Pedido de cálculo para um worker: todos os corpos e só os índices da partição dele. */
    fun toComputeRequest(
        request: ForceRequest,
        targets: IntArray,
    ): ComputeForcesRequest =
        computeForcesRequest {
            tick = request.tick
            params = toProto(request.params, escapeRadius = 0.0)
            xs += request.bodies.xs.asList()
            ys += request.bodies.ys.asList()
            masses += request.bodies.masses.asList()
            targetIndices += targets.asList()
        }

    /**
     * Resposta de um worker.
     *
     * @throws IllegalArgumentException se a quantidade de acelerações não bater com a de alvos.
     */
    fun toWorkerForces(
        workerId: WorkerId,
        response: ComputeForcesResponse,
    ): WorkerForces =
        WorkerForces(
            workerId = workerId,
            targets = response.targetIndicesList.toIntArray(),
            accelerations = VectorArrays(response.axList.toDoubleArray(), response.ayList.toDoubleArray()),
            computeNanos = response.computeNanos,
        ).also {
            require(it.accelerations.size == it.targets.size) {
                "Resposta inválida de $workerId: ${it.accelerations.size} acelerações para ${it.targets.size} corpos"
            }
        }

    /** Situação do universo. */
    fun toProto(status: UniverseStatus): ProtoUniverseStatus =
        universeStatus {
            universeId = status.universeId.value
            scenarioId = status.scenarioId.value
            tick = status.tick
            simTime = status.simTime
            bodyCount = status.bodyCount
            state = toProto(status.state)
            activeWorkers = status.activeWorkers
        }

    /** Visão do cluster. */
    fun toProto(view: ClusterView): ProtoClusterView =
        clusterView {
            workers +=
                view.workers.map {
                    workerView {
                        workerId = it.workerId.value
                        address = it.address.toString()
                        status =
                            if (it.status == WorkerStatus.ALIVE) ProtoWorkerStatus.ALIVE else ProtoWorkerStatus.DEAD
                        assignedBodies = it.assignedBodies
                        lastComputeMs = it.lastComputeMillis
                        artificialDelayMs = it.artificialDelayMs
                        colorIndex = it.colorIndex
                    }
                }
            ring +=
                view.ring.map {
                    ringPoint {
                        workerId = it.workerId.value
                        angle = it.angle
                    }
                }
            virtualNodesPerWorker = view.virtualNodesPerWorker
        }

    /** Situação do laço de ticks. */
    fun toProto(state: RunState): ProtoRunState = ProtoRunState.valueOf(state.name)

    private fun toDomain(params: ProtoPhysicsParams): PhysicsParams =
        PhysicsParams(params.g, params.dt, params.softening)

    private fun toProto(vector: Vector2): ProtoVec2 =
        vec2 {
            x = vector.x
            y = vector.y
        }
}
