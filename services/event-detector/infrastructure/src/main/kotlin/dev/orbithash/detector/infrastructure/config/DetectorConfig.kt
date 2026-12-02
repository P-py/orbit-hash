package dev.orbithash.detector.infrastructure.config

import dev.orbithash.detector.application.AnalyzeFrameUseCase
import dev.orbithash.detector.infrastructure.amqp.AmqpPhysicalEventPublisher
import dev.orbithash.detector.infrastructure.amqp.RabbitNames
import dev.orbithash.detector.infrastructure.amqp.StateFrameListener
import dev.orbithash.kernel.time.SystemTimeSource
import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.Declarables
import org.springframework.amqp.core.FanoutExchange
import org.springframework.amqp.core.Queue
import org.springframework.amqp.core.TopicExchange
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Montagem do event-detector: topologia do RabbitMQ, detectores, consumidor e publicação. */
@Configuration
internal class DetectorConfig {
    /** Exchanges, a fila exclusiva de estado do detector e a ligação ao exchange de estado. */
    @Bean
    fun detectorTopology(): Declarables {
        val state = FanoutExchange(RabbitNames.STATE_EXCHANGE, true, false)
        val queue = Queue(RabbitNames.STATE_QUEUE, false, true, true, RabbitNames.STATE_QUEUE_ARGUMENTS)
        return Declarables(
            state,
            TopicExchange(RabbitNames.EVENTS_EXCHANGE, true, false),
            queue,
            BindingBuilder.bind(queue).to(state),
        )
    }

    /** Detectores com o estado entre quadros, publicando no RabbitMQ. */
    @Bean
    fun analyzeFrameUseCase(template: RabbitTemplate) =
        AnalyzeFrameUseCase(AmqpPhysicalEventPublisher(template, SystemTimeSource))

    /** Consumidor dos quadros de estado. */
    @Bean
    fun stateFrameListener(analyze: AnalyzeFrameUseCase) = StateFrameListener(analyze)
}
