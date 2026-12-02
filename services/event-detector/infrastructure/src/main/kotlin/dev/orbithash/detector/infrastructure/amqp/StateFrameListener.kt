package dev.orbithash.detector.infrastructure.amqp

import com.google.protobuf.InvalidProtocolBufferException
import dev.orbithash.contracts.v1.StateFrame
import dev.orbithash.detector.application.AnalyzeFrameUseCase
import org.springframework.amqp.AmqpRejectAndDontRequeueException
import org.springframework.amqp.rabbit.annotation.RabbitListener

/** Recebe os quadros de estado, um de cada vez e em ordem, e os passa aos detectores. */
internal class StateFrameListener(
    private val analyze: AnalyzeFrameUseCase,
) {
    /**
     * Analisa o quadro.
     *
     * @throws AmqpRejectAndDontRequeueException se a mensagem não for um `StateFrame` válido.
     */
    @RabbitListener(queues = [RabbitNames.STATE_QUEUE], concurrency = "1")
    fun onFrame(body: ByteArray) {
        val frame =
            try {
                DetectorProtoMapper.toFrame(StateFrame.parseFrom(body))
            } catch (e: InvalidProtocolBufferException) {
                throw AmqpRejectAndDontRequeueException("Quadro de estado inválido", e)
            } catch (e: IllegalArgumentException) {
                throw AmqpRejectAndDontRequeueException("Quadro de estado inconsistente: ${e.message}", e)
            }
        analyze.execute(frame)
    }
}
