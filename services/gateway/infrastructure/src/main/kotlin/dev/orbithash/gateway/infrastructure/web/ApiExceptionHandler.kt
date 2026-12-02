package dev.orbithash.gateway.infrastructure.web

import io.grpc.Status
import io.grpc.StatusRuntimeException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/** Traduz os erros dos pedidos e das chamadas gRPC em respostas JSON com o status HTTP adequado. */
@RestControllerAdvice
internal class ApiExceptionHandler {
    /**
     * Erro de uma chamada ao coordenador ou ao scenario-service.
     *
     * Pedido inválido e recurso inexistente trazem a descrição em português gerada pelos nossos serviços;
     * nos demais casos (rede, prazo), a descrição vem da biblioteca gRPC e é trocada por uma mensagem própria.
     */
    @ExceptionHandler(StatusRuntimeException::class)
    fun onGrpcError(e: StatusRuntimeException): ResponseEntity<ErrorResponse> {
        val code = e.status.code
        val response =
            when (code) {
                Status.Code.INVALID_ARGUMENT -> HttpStatus.BAD_REQUEST to ErrorResponse("pedido-invalido", describe(e))
                Status.Code.NOT_FOUND -> HttpStatus.NOT_FOUND to ErrorResponse("nao-encontrado", describe(e))
                else ->
                    HttpStatus.SERVICE_UNAVAILABLE to
                        ErrorResponse("servico-indisponivel", "O serviço não respondeu ($code)")
            }
        return ResponseEntity.status(response.first).body(response.second)
    }

    /** Corpo JSON ausente, malformado ou sem um campo obrigatório. */
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun onUnreadableBody(e: HttpMessageNotReadableException): ResponseEntity<ErrorResponse> =
        ResponseEntity
            .badRequest()
            .body(ErrorResponse("pedido-invalido", "Corpo do pedido inválido ou incompleto"))

    /** Valor fora das regras do contrato, como um atraso maior que 3000 ms. */
    @ExceptionHandler(InvalidRequestException::class)
    fun onInvalidRequest(e: InvalidRequestException): ResponseEntity<ErrorResponse> =
        ResponseEntity.badRequest().body(ErrorResponse("pedido-invalido", e.message.orEmpty()))

    private fun describe(e: StatusRuntimeException) = e.status.description ?: e.status.code.name
}
