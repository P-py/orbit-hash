package dev.orbithash.coordinator.infrastructure.config

import dev.orbithash.contracts.v1.CheckpointStoreGrpcKt
import dev.orbithash.contracts.v1.ScenarioCatalogGrpcKt
import dev.orbithash.coordinator.application.CoordinatorSettings
import dev.orbithash.coordinator.application.command.CommandReceipts
import dev.orbithash.coordinator.application.command.ReceiveCommandUseCase
import dev.orbithash.coordinator.application.control.ClusterViewQuery
import dev.orbithash.coordinator.application.control.ControlUniverseUseCase
import dev.orbithash.coordinator.application.control.InjectFaultUseCase
import dev.orbithash.coordinator.application.control.LoadScenarioUseCase
import dev.orbithash.coordinator.application.control.RestoreUniverseUseCase
import dev.orbithash.coordinator.application.membership.DeregisterWorkerUseCase
import dev.orbithash.coordinator.application.membership.HeartbeatUseCase
import dev.orbithash.coordinator.application.membership.RegisterWorkerUseCase
import dev.orbithash.coordinator.application.membership.SweepDeadWorkersUseCase
import dev.orbithash.coordinator.application.metrics.MetricsAccumulator
import dev.orbithash.coordinator.application.metrics.PublishTelemetryUseCase
import dev.orbithash.coordinator.application.port.CheckpointPort
import dev.orbithash.coordinator.application.port.EventPublisherPort
import dev.orbithash.coordinator.application.port.ScenarioPort
import dev.orbithash.coordinator.application.port.StatePublisherPort
import dev.orbithash.coordinator.application.tick.RunTickUseCase
import dev.orbithash.coordinator.application.tick.TickPorts
import dev.orbithash.coordinator.application.universe.UniverseRuntime
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.coordinator.domain.command.CommandSequencer
import dev.orbithash.coordinator.infrastructure.amqp.AmqpEventPublisher
import dev.orbithash.coordinator.infrastructure.amqp.AmqpPublisher
import dev.orbithash.coordinator.infrastructure.amqp.AmqpStatePublisher
import dev.orbithash.coordinator.infrastructure.amqp.CommandListener
import dev.orbithash.coordinator.infrastructure.amqp.RabbitNames
import dev.orbithash.coordinator.infrastructure.grpc.GrpcCheckpointAdapter
import dev.orbithash.coordinator.infrastructure.grpc.GrpcForceComputationAdapter
import dev.orbithash.coordinator.infrastructure.grpc.GrpcScenarioAdapter
import dev.orbithash.coordinator.infrastructure.grpc.GrpcWorkerControlAdapter
import dev.orbithash.coordinator.infrastructure.grpc.UniverseControlGrpcService
import dev.orbithash.coordinator.infrastructure.grpc.WorkerChannelPool
import dev.orbithash.coordinator.infrastructure.grpc.WorkerRegistryGrpcService
import dev.orbithash.coordinator.infrastructure.runtime.SweepLoop
import dev.orbithash.coordinator.infrastructure.runtime.TelemetryLoop
import dev.orbithash.coordinator.infrastructure.runtime.TickLoop
import dev.orbithash.kernel.time.SystemTimeSource
import dev.orbithash.kernel.time.TimeSource
import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.Declarables
import org.springframework.amqp.core.DirectExchange
import org.springframework.amqp.core.FanoutExchange
import org.springframework.amqp.core.Queue
import org.springframework.amqp.core.TopicExchange
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.grpc.client.GrpcChannelFactory
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.toKotlinDuration

/** Montagem do coordenador: domínio, casos de uso, adaptadores, servidores gRPC e laços. */
@Configuration
@EnableConfigurationProperties(CoordinatorProperties::class)
internal class CoordinatorConfig {
    /** Relógio do sistema. */
    @Bean
    fun timeSource(): TimeSource = SystemTimeSource

    /** Configuração dos casos de uso. */
    @Bean
    fun settings(properties: CoordinatorProperties): CoordinatorSettings = properties.toSettings()

    /** Registro de workers com o anel de hash. */
    @Bean
    fun workerRegistry(properties: CoordinatorProperties) =
        WorkerRegistry(properties.workerDeadAfter.toMillis(), properties.virtualNodesPerWorker)

    /** Sequenciador dos comandos dos usuários. */
    @Bean
    fun commandSequencer() = CommandSequencer()

    /** Dono do universo em execução. */
    @Bean
    fun universeRuntime() = UniverseRuntime()

    /** Métricas dos ticks. */
    @Bean
    fun metricsAccumulator() = MetricsAccumulator()

    /** Canais gRPC dos workers. */
    @Bean
    fun workerChannelPool() = WorkerChannelPool()

    /** Cliente do scenario-service. */
    @Bean
    fun scenarioPort(
        channels: GrpcChannelFactory,
        settings: CoordinatorSettings,
    ): ScenarioPort =
        GrpcScenarioAdapter(
            ScenarioCatalogGrpcKt.ScenarioCatalogCoroutineStub(channels.createChannel(SCENARIO_CHANNEL)),
            settings.universeId,
        )

    /** Checkpoints no scenario-service, gravados em segundo plano. */
    @Bean
    fun checkpointPort(
        channels: GrpcChannelFactory,
        events: EventPublisherPort,
    ) = GrpcCheckpointAdapter(
        CheckpointStoreGrpcKt.CheckpointStoreCoroutineStub(channels.createChannel(SCENARIO_CHANNEL)),
        events,
    )

    /** Envio de mensagens ao RabbitMQ. */
    @Bean
    fun amqpPublisher(template: RabbitTemplate) = AmqpPublisher(template)

    /** Difusão dos quadros de estado. */
    @Bean
    fun statePublisher(publisher: AmqpPublisher): StatePublisherPort = AmqpStatePublisher(publisher)

    /** Publicação dos eventos de domínio e da telemetria do cluster ([EventPublisherPort] e `TelemetryPort`). */
    @Bean
    fun eventPublisher(
        publisher: AmqpPublisher,
        time: TimeSource,
    ) = AmqpEventPublisher(publisher, time)

    /** Exchanges que o coordenador publica. */
    @Bean
    fun rabbitTopology() =
        Declarables(
            FanoutExchange(RabbitNames.STATE_EXCHANGE, true, false),
            TopicExchange(RabbitNames.EVENTS_EXCHANGE, true, false),
        )

    /** Exchange e fila de comandos, com a fila de mensagens mortas (ver [RabbitNames]). */
    @Bean
    fun commandTopology(): Declarables {
        val commands = DirectExchange(RabbitNames.COMMANDS_EXCHANGE, true, false)
        val queue = Queue(RabbitNames.COMMANDS_QUEUE, true, false, false, RabbitNames.COMMANDS_QUEUE_ARGUMENTS)
        val deadLetters = FanoutExchange(RabbitNames.DEAD_LETTER_EXCHANGE, true, false)
        val deadLetterQueue = Queue(RabbitNames.DEAD_LETTER_QUEUE, true)
        return Declarables(
            commands,
            queue,
            BindingBuilder.bind(queue).to(commands).with(RabbitNames.COMMAND_ROUTING_KEY),
            deadLetters,
            deadLetterQueue,
            BindingBuilder.bind(deadLetterQueue).to(deadLetters),
        )
    }

    /** Confirmações dos comandos recebidos e ainda não aplicados. */
    @Bean
    fun commandReceipts() = CommandReceipts()

    /** Consumidor da fila de comandos. */
    @Bean
    fun commandListener(
        sequencer: CommandSequencer,
        receipts: CommandReceipts,
    ) = CommandListener(ReceiveCommandUseCase(sequencer, receipts))

    /** Caso de uso do tick com o cálculo distribuído via gRPC. */
    @Bean
    fun runTickUseCase(
        runtime: UniverseRuntime,
        sequencer: CommandSequencer,
        registry: WorkerRegistry,
        pool: WorkerChannelPool,
        states: StatePublisherPort,
        events: EventPublisherPort,
        checkpoints: CheckpointPort,
        metrics: MetricsAccumulator,
        receipts: CommandReceipts,
        time: TimeSource,
        properties: CoordinatorProperties,
    ): RunTickUseCase {
        val forces = GrpcForceComputationAdapter(pool, properties.computeDeadline)
        return RunTickUseCase(
            runtime,
            sequencer,
            registry,
            TickPorts(forces, states, events, checkpoints),
            metrics,
            time,
            properties.toSettings(),
            receipts,
        )
    }

    /** Carga de cenários. */
    @Bean
    fun loadScenarioUseCase(
        runtime: UniverseRuntime,
        scenarios: ScenarioPort,
        sequencer: CommandSequencer,
        events: EventPublisherPort,
        registry: WorkerRegistry,
        checkpoints: CheckpointPort,
        settings: CoordinatorSettings,
    ) = LoadScenarioUseCase(runtime, scenarios, sequencer, events, registry, checkpoints, settings)

    /** Preparação do universo na inicialização. */
    @Bean
    fun restoreUniverseUseCase(
        runtime: UniverseRuntime,
        checkpoints: CheckpointPort,
        sequencer: CommandSequencer,
        events: EventPublisherPort,
        registry: WorkerRegistry,
        loadScenario: LoadScenarioUseCase,
        settings: CoordinatorSettings,
    ) = RestoreUniverseUseCase(runtime, checkpoints, sequencer, events, registry, loadScenario, settings)

    /** Servidor gRPC de pertencimento dos workers. */
    @Bean
    fun workerRegistryGrpcService(
        registry: WorkerRegistry,
        events: EventPublisherPort,
        runtime: UniverseRuntime,
        time: TimeSource,
        settings: CoordinatorSettings,
    ) = WorkerRegistryGrpcService(
        RegisterWorkerUseCase(registry, events, runtime, time, settings),
        HeartbeatUseCase(registry, time),
        DeregisterWorkerUseCase(registry, events, runtime),
    )

    /** Servidor gRPC de controle do universo. */
    @Bean
    fun universeControlGrpcService(
        runtime: UniverseRuntime,
        registry: WorkerRegistry,
        loadScenario: LoadScenarioUseCase,
        pool: WorkerChannelPool,
        metrics: MetricsAccumulator,
    ) = UniverseControlGrpcService(
        ControlUniverseUseCase(runtime, registry),
        loadScenario,
        InjectFaultUseCase(registry, GrpcWorkerControlAdapter(pool)),
        ClusterViewQuery(registry, metrics),
    )

    /** Laço de ticks; liga o consumo de comandos quando o universo está pronto. */
    @Bean
    fun tickLoop(
        runTick: RunTickUseCase,
        restore: RestoreUniverseUseCase,
        runtime: UniverseRuntime,
        listeners: RabbitListenerEndpointRegistry,
        properties: CoordinatorProperties,
    ) = TickLoop(
        runTick,
        restore,
        runtime,
        (MILLIS_PER_SECOND / properties.targetTicksPerSecond).milliseconds,
    ) { listeners.getListenerContainer(CommandListener.LISTENER_ID)?.start() }

    /** Varredura de workers sem heartbeat. */
    @Bean
    fun sweepLoop(
        registry: WorkerRegistry,
        events: EventPublisherPort,
        runtime: UniverseRuntime,
        time: TimeSource,
        properties: CoordinatorProperties,
    ) = SweepLoop(SweepDeadWorkersUseCase(registry, events, runtime, time), properties.sweepInterval.toKotlinDuration())

    /** Publicação periódica das métricas e da visão do cluster. */
    @Bean
    fun telemetryLoop(
        registry: WorkerRegistry,
        metrics: MetricsAccumulator,
        publisher: AmqpEventPublisher,
        runtime: UniverseRuntime,
        time: TimeSource,
    ) = TelemetryLoop(
        PublishTelemetryUseCase(metrics, ClusterViewQuery(registry, metrics), publisher, runtime, time),
        TELEMETRY_INTERVAL,
    )

    private companion object {
        /** Intervalo das rodadas de telemetria: a visão do cluster chega à interface em até 250 ms. */
        val TELEMETRY_INTERVAL = 250.milliseconds

        /** Canal configurado em `spring.grpc.client.channel.scenario`. */
        const val SCENARIO_CHANNEL = "scenario"
        const val MILLIS_PER_SECOND = 1_000
    }
}
