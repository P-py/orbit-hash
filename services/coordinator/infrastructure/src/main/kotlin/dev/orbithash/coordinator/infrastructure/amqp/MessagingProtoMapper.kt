package dev.orbithash.coordinator.infrastructure.amqp

import dev.orbithash.contracts.v1.DomainEvent
import dev.orbithash.contracts.v1.StateFrame
import dev.orbithash.contracts.v1.checkpointSaved
import dev.orbithash.contracts.v1.commandApplied
import dev.orbithash.contracts.v1.domainEvent
import dev.orbithash.contracts.v1.ringRebalanced
import dev.orbithash.contracts.v1.scenarioLoaded
import dev.orbithash.contracts.v1.stateFrame
import dev.orbithash.contracts.v1.tickMetrics
import dev.orbithash.contracts.v1.universeRestored
import dev.orbithash.contracts.v1.workerJoined
import dev.orbithash.contracts.v1.workerLeft
import dev.orbithash.coordinator.application.control.ClusterView
import dev.orbithash.coordinator.application.metrics.TickMetrics
import dev.orbithash.coordinator.domain.command.CommandOutcome
import dev.orbithash.coordinator.domain.event.CoordinatorEvent
import dev.orbithash.coordinator.infrastructure.grpc.CoordinatorProtoMapper
import dev.orbithash.contracts.v1.BodyKind as ProtoBodyKind
import dev.orbithash.coordinator.application.port.StateFrame as DomainFrame

/** Tradução dos quadros de estado e dos eventos para as mensagens protobuf trafegadas no RabbitMQ. */
internal object MessagingProtoMapper {
    /** Quadro de estado no formato "estrutura de arrays". */
    fun toProto(frame: DomainFrame): StateFrame {
        val snapshot = frame.snapshot
        val bodies = snapshot.bodies
        return stateFrame {
            universeId = snapshot.universeId.value
            tick = snapshot.tick
            simTime = snapshot.simTime
            publishedAtMs = frame.publishedAtMillis
            state = CoordinatorProtoMapper.toProto(frame.state)
            params = CoordinatorProtoMapper.toProto(snapshot.params, snapshot.escapeRadius)
            bodyIds += bodies.map { it.id.value }
            kinds += bodies.map { ProtoBodyKind.valueOf(it.kind.name) }
            xs += bodies.map { it.position.x }
            ys += bodies.map { it.position.y }
            vxs += bodies.map { it.velocity.x }
            vys += bodies.map { it.velocity.y }
            masses += bodies.map { it.mass }
            radii += bodies.map { it.radius }
            ownerColor += frame.ownerColors.asList()
        }
    }

    /**
     * Evento de domínio com a routing key do exchange de eventos (`docs/04` §6).
     *
     * @return par (routing key, mensagem).
     */
    fun toProto(
        event: CoordinatorEvent,
        eventId: String,
        occurredAtMillis: Long,
    ): Pair<String, DomainEvent> {
        val (key, builder) = payload(event)
        val message =
            builder
                .setEventId(eventId)
                .setTick(event.tick)
                .setOccurredAtMs(occurredAtMillis)
                .build()
        return key to message
    }

    /** Métricas de uma janela, com a routing key `metrics.tick`. */
    fun toProto(
        metrics: TickMetrics,
        tick: Long,
        eventId: String,
        occurredAtMillis: Long,
    ): Pair<String, DomainEvent> {
        val payload =
            tickMetrics {
                ticksPerSecond = metrics.ticksPerSecond
                avgTickMs = metrics.avgTickMillis
                avgOverheadMs = metrics.avgOverheadMillis
                computeMsByWorker.putAll(metrics.computeMillisByWorker.mapKeys { it.key.value })
                bodies = metrics.bodies
                workers = metrics.workers
                commandsLastSecond = metrics.commands
            }
        return "metrics.tick" to envelope(eventId, tick, occurredAtMillis).setMetrics(payload).build()
    }

    /** Visão do cluster, com a routing key `cluster.view`. */
    fun toProto(
        view: ClusterView,
        tick: Long,
        eventId: String,
        occurredAtMillis: Long,
    ): Pair<String, DomainEvent> =
        "cluster.view" to
            envelope(eventId, tick, occurredAtMillis).setClusterView(CoordinatorProtoMapper.toProto(view)).build()

    private fun envelope(
        eventId: String,
        tick: Long,
        occurredAtMillis: Long,
    ) = DomainEvent
        .newBuilder()
        .setEventId(eventId)
        .setTick(tick)
        .setOccurredAtMs(occurredAtMillis)

    private fun payload(event: CoordinatorEvent): Pair<String, DomainEvent.Builder> {
        val builder = domainEvent {}.toBuilder()
        return when (event) {
            is CoordinatorEvent.CommandApplied ->
                "universe.command-applied" to
                    builder.setCommandApplied(commandApplied(event.outcome))
            is CoordinatorEvent.WorkerJoined ->
                "cluster.worker-joined" to
                    builder.setWorkerJoined(
                        workerJoined {
                            workerId = event.member.id.value
                            address = event.member.address.toString()
                        },
                    )
            is CoordinatorEvent.WorkerLeft ->
                "cluster.worker-left" to
                    builder.setWorkerLeft(
                        workerLeft {
                            workerId = event.departure.member.id.value
                            reason = event.departure.reason
                        },
                    )
            is CoordinatorEvent.RingRebalanced ->
                "cluster.rebalanced" to
                    builder.setRebalanced(
                        ringRebalanced {
                            moved = event.stats.moved
                            total = event.stats.total
                            movedIfModulo = event.stats.movedIfModulo
                            cause = event.cause
                        },
                    )
            is CoordinatorEvent.ScenarioLoaded ->
                "universe.scenario-loaded" to
                    builder.setScenarioLoaded(
                        scenarioLoaded {
                            scenarioId = event.scenarioId.value
                            bodyCount = event.bodyCount
                        },
                    )
            is CoordinatorEvent.UniverseRestored ->
                "universe.restored" to
                    builder.setRestored(
                        universeRestored {
                            restoredTick = event.tick
                            lostTicks = event.lostTicks ?: 0
                        },
                    )
            is CoordinatorEvent.CheckpointSaved ->
                "universe.checkpoint-saved" to
                    builder.setCheckpointSaved(checkpointSaved { checkpointId = event.checkpointId })
        }
    }

    private fun commandApplied(outcome: CommandOutcome) =
        commandApplied {
            seq = outcome.seq
            commandId = outcome.command.commandId
            issuedBy = outcome.command.issuedBy
            when (outcome) {
                is CommandOutcome.Applied -> {
                    accepted = true
                    summary = outcome.summary
                }
                is CommandOutcome.Rejected -> {
                    accepted = false
                    reason = outcome.reason
                    summary = "Comando de ${outcome.command.issuedBy} recusado: ${outcome.reason}"
                }
            }
        }
}
