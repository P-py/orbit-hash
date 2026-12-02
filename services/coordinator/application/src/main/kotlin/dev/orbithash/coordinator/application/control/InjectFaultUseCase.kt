package dev.orbithash.coordinator.application.control

import dev.orbithash.coordinator.application.port.WorkerControlPort
import dev.orbithash.coordinator.domain.cluster.WorkerMember
import dev.orbithash.coordinator.domain.cluster.WorkerRegistry
import dev.orbithash.kernel.id.WorkerId
import kotlin.coroutines.cancellation.CancellationException

/**
 * Injeta falhas (lentidão ou queda) nos workers, para demonstrar o problema do worker lento e a
 * tolerância a falhas.
 *
 * Um atraso abaixo do prazo de `ComputeForces` só deixa o universo mais lento; acima dele, o worker
 * passa a ser tratado como falho: lento demais é indistinguível de morto.
 */
class InjectFaultUseCase(
    private val registry: WorkerRegistry,
    private val control: WorkerControlPort,
) {
    /** Aplica [fault] em [workerId]; nunca lança exceção por falha do worker, só relata. */
    suspend fun execute(
        workerId: WorkerId,
        fault: Fault,
    ): FaultResult {
        val member = registry.member(workerId) ?: return FaultResult(false, "o worker $workerId não está no cluster")
        return when (fault) {
            is Fault.Delay -> delay(member, fault.millis)
            Fault.Crash -> attempt("queda solicitada para $workerId") { control.crash(member) }
        }
    }

    private suspend fun delay(
        member: WorkerMember,
        millis: Int,
    ): FaultResult {
        if (millis !in VALID_DELAY) return FaultResult(false, "atraso fora do intervalo de 0 a 3000 ms: $millis")
        return attempt("atraso de $millis ms aplicado em ${member.id}") {
            control.setArtificialDelay(member, millis)
            registry.setArtificialDelay(member.id, millis)
        }
    }

    private suspend fun attempt(
        successMessage: String,
        action: suspend () -> Unit,
    ): FaultResult =
        try {
            action()
            FaultResult(true, successMessage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FaultResult(false, "falha ao comandar o worker: ${e.message ?: e::class.simpleName}")
        }

    private companion object {
        val VALID_DELAY = 0..3_000
    }
}
