package dev.orbithash.coordinator.application.universe

import dev.orbithash.coordinator.domain.universe.Universe
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicReference

/**
 * Dono do universo em execução: garante que só um caso de uso o altere por vez.
 *
 * O [Universe] não é seguro para várias threads, mas é usado pelo laço de ticks e por comandos de
 * controle vindos do gRPC (pausar, retomar, carregar cenário). Todos passam por um `Mutex` de
 * corrotinas: o laço segura a trava durante o tick inteiro, e um comando de controle espera o tick
 * em andamento terminar (no pior caso, o prazo de um worker lento).
 *
 * Consultas de status não esperam: leem o [summary], atualizado ao fim de cada uso do universo.
 */
class UniverseRuntime {
    private val mutex = Mutex()
    private var universe: Universe? = null
    private val latest = AtomicReference<UniverseSummary?>(null)

    /** Resumo mais recente, ou `null` se ainda não há universo carregado. */
    fun summary(): UniverseSummary? = latest.get()

    /** Tick mais recente, sem esperar o tick em andamento; 0 se ainda não há universo. */
    fun currentTick(): Long = latest.get()?.tick ?: 0

    /**
     * Executa [block] com acesso exclusivo ao universo.
     *
     * @return o resultado de [block], ou `null` se ainda não há universo carregado.
     */
    suspend fun <T> withUniverse(block: suspend (Universe) -> T): T? =
        mutex.withLock {
            val current = universe ?: return@withLock null
            try {
                block(current)
            } finally {
                latest.set(UniverseSummary.of(current))
            }
        }

    /** Substitui o universo (cenário carregado ou checkpoint restaurado), esperando o tick em andamento. */
    suspend fun replace(next: Universe) {
        mutex.withLock {
            universe = next
            latest.set(UniverseSummary.of(next))
        }
    }
}
