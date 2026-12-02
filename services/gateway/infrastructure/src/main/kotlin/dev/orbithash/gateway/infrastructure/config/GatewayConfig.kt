package dev.orbithash.gateway.infrastructure.config

import dev.orbithash.contracts.v1.ScenarioCatalogGrpc
import dev.orbithash.contracts.v1.UniverseControlGrpc
import dev.orbithash.gateway.application.StalenessMonitor
import dev.orbithash.gateway.application.command.CommandPublisherPort
import dev.orbithash.gateway.application.command.HandleClientMessageUseCase
import dev.orbithash.gateway.infrastructure.amqp.AmqpCommandPublisher
import dev.orbithash.gateway.infrastructure.amqp.DomainEventListener
import dev.orbithash.gateway.infrastructure.amqp.EventJsonMapper
import dev.orbithash.gateway.infrastructure.amqp.RabbitNames
import dev.orbithash.gateway.infrastructure.amqp.StateFrameListener
import dev.orbithash.gateway.infrastructure.grpc.CoordinatorClient
import dev.orbithash.gateway.infrastructure.grpc.ScenarioClient
import dev.orbithash.gateway.infrastructure.runtime.StalenessLoop
import dev.orbithash.gateway.infrastructure.web.ClientMessageParser
import dev.orbithash.gateway.infrastructure.web.GatewayWebSocketHandler
import dev.orbithash.gateway.infrastructure.web.SessionHub
import dev.orbithash.kernel.time.SystemTimeSource
import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.Declarables
import org.springframework.amqp.core.DirectExchange
import org.springframework.amqp.core.FanoutExchange
import org.springframework.amqp.core.Queue
import org.springframework.amqp.core.TopicExchange
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.grpc.client.GrpcChannelFactory
import tools.jackson.databind.json.JsonMapper
import kotlin.time.Duration.Companion.milliseconds

/** Montagem do gateway: filas e exchanges, comandos, eventos e clientes gRPC do coordenador e do catálogo. */
@Configuration
@EnableConfigurationProperties(GatewayProperties::class)
internal class GatewayConfig(
    private val properties: GatewayProperties,
) {
    /** Sessões WebSocket abertas. */
    @Bean
    fun sessionHub() = SessionHub()

    /** Percepção da queda do coordenador pela falta de quadros. */
    @Bean
    fun stalenessMonitor() = StalenessMonitor(SystemTimeSource)

    /** Aviso aos navegadores quando o coordenador para de publicar ou volta. */
    @Bean
    fun stalenessLoop(
        monitor: StalenessMonitor,
        hub: SessionHub,
    ) = StalenessLoop(monitor, hub, STALENESS_CHECK_INTERVAL)

    /** Tratamento das conexões em `/ws`. */
    @Bean
    fun gatewayWebSocketHandler(
        hub: SessionHub,
        messages: HandleClientMessageUseCase,
        json: JsonMapper,
        monitor: StalenessMonitor,
    ) = GatewayWebSocketHandler(hub, properties.id, ClientMessageParser(json), messages, json, monitor)

    /** Validação, limite de taxa e publicação dos comandos dos navegadores. */
    @Bean
    fun handleClientMessageUseCase(publisher: CommandPublisherPort) =
        HandleClientMessageUseCase(properties.id, publisher, SystemTimeSource)

    /** Saída dos comandos para a fila. */
    @Bean
    fun commandPublisher(template: RabbitTemplate): CommandPublisherPort = AmqpCommandPublisher(template)

    /** Fila exclusiva deste gateway: some quando ele desconecta e guarda só os 3 quadros mais recentes. */
    @Bean
    fun stateQueue(): Queue =
        Queue(
            "${RabbitNames.STATE_EXCHANGE}.${properties.id}",
            false,
            true,
            true,
            mapOf("x-max-length" to STATE_QUEUE_MAX_LENGTH, "x-overflow" to "drop-head"),
        )

    /** Exchange de estado, fila deste gateway e a ligação entre eles. */
    @Bean
    fun stateTopology(stateQueue: Queue): Declarables {
        val exchange = FanoutExchange(RabbitNames.STATE_EXCHANGE, true, false)
        return Declarables(exchange, stateQueue, BindingBuilder.bind(stateQueue).to(exchange))
    }

    /** Fila exclusiva de eventos deste gateway, com os 500 mais recentes. */
    @Bean
    fun eventQueue(): Queue =
        Queue(
            "${RabbitNames.EVENTS_EXCHANGE}.${properties.id}",
            false,
            true,
            true,
            mapOf("x-max-length" to EVENT_QUEUE_MAX_LENGTH),
        )

    /** Exchange de eventos e a ligação `#` (todos os eventos) com a fila deste gateway. */
    @Bean
    fun eventTopology(eventQueue: Queue): Declarables {
        val exchange = TopicExchange(RabbitNames.EVENTS_EXCHANGE, true, false)
        return Declarables(exchange, eventQueue, BindingBuilder.bind(eventQueue).to(exchange).with("#"))
    }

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

    /** Consumidor dos quadros de estado. */
    @Bean
    fun stateFrameListener(
        hub: SessionHub,
        monitor: StalenessMonitor,
    ) = StateFrameListener(hub, monitor)

    /** Consumidor dos eventos de domínio. */
    @Bean
    fun domainEventListener(
        hub: SessionHub,
        json: JsonMapper,
    ) = DomainEventListener(hub, EventJsonMapper(json))

    /** Cliente gRPC de controle do coordenador. */
    @Bean
    fun coordinatorClient(channels: GrpcChannelFactory) =
        CoordinatorClient(UniverseControlGrpc.newBlockingStub(channels.createChannel(COORDINATOR_CHANNEL)))

    /** Cliente gRPC do catálogo de cenários. */
    @Bean
    fun scenarioClient(channels: GrpcChannelFactory) =
        ScenarioClient(ScenarioCatalogGrpc.newBlockingStub(channels.createChannel(SCENARIO_CHANNEL)))

    private companion object {
        const val STATE_QUEUE_MAX_LENGTH = 3
        const val EVENT_QUEUE_MAX_LENGTH = 500

        /** Com 2 s de limite, o aviso chega aos navegadores entre 2 e 2,5 s depois do último quadro. */
        val STALENESS_CHECK_INTERVAL = 500.milliseconds

        /** Canal configurado em `spring.grpc.client.channel.coordinator`. */
        const val COORDINATOR_CHANNEL = "coordinator"

        /** Canal configurado em `spring.grpc.client.channel.scenario`. */
        const val SCENARIO_CHANNEL = "scenario"
    }
}
