package dev.orbithash.coordinator.application.port

/**
 * Cálculo distribuído das acelerações: a etapa do tick feita pelos workers.
 *
 * O adaptador chama, em paralelo e com prazo, cada worker do plano, e só retorna quando todos
 * responderam ou falharam (a barreira). Cada worker do plano aparece exatamente uma vez em
 * [ForceResult.successes] ou em [ForceResult.failures].
 */
fun interface ForceComputationPort {
    /** Calcula as acelerações dos corpos de cada partição de [request]. */
    suspend fun compute(request: ForceRequest): ForceResult
}
