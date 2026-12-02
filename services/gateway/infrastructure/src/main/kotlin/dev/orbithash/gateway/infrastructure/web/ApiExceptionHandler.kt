package dev.orbithash.gateway.infrastructure.web

import io.grpc.Status
import io.grpc.StatusRuntimeException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/** Traduz os erros das chamadas gRPC em respostas JSON com o status HTTP adequado. */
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
                        ErrorResponse("servico-indisponivel", "O coordenador não respondeu ($code)")
            }
        return ResponseEntity.status(response.first).body(response.second)
    }

    private fun describe(e: StatusRuntimeException) = e.status.description ?: e.status.code.name
}
