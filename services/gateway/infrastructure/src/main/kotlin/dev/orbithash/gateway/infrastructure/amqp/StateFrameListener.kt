package dev.orbithash.gateway.infrastructure.amqp

import com.google.protobuf.InvalidProtocolBufferException
import dev.orbithash.contracts.v1.StateFrame
import dev.orbithash.gateway.application.FrameEncoder
import dev.orbithash.gateway.application.StalenessMonitor
import dev.orbithash.gateway.infrastructure.web.SessionHub
import org.springframework.amqp.AmqpRejectAndDontRequeueException
import org.springframework.amqp.rabbit.annotation.RabbitListener

/**
 * Recebe os quadros de estado da fila exclusiva deste gateway e os repassa aos navegadores.
 *
 * A fila guarda no máximo 3 quadros e descarta os mais antigos (`drop-head`): se o gateway atrasar,
 * ele pula direto para os quadros recentes. Cada quadro também avisa o [StalenessMonitor] de que o
 * coordenador está vivo.
 */
internal class StateFrameListener(
    private val hub: SessionHub,
    private val monitor: StalenessMonitor,
) {
    /**
     * Converte o quadro em JSON e o difunde para os navegadores conectados.
     *
     * @throws AmqpRejectAndDontRequeueException se a mensagem não for um `StateFrame` válido.
     */
    @RabbitListener(queues = ["#{stateQueue.name}"])
    fun onFrame(body: ByteArray) {
        val frame =
            try {
                StateFrame.parseFrom(body)
            } catch (e: InvalidProtocolBufferException) {
                throw AmqpRejectAndDontRequeueException("Quadro de estado inválido", e)
            }
        monitor.frameReceived()
        if (hub.size() > 0) hub.broadcast(FrameEncoder.encode(StateFrameMapper.toFrame(frame)))
    }
}
