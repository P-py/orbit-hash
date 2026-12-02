package dev.orbithash.coordinator.domain.ring

import dev.orbithash.coordinator.domain.fixtures.bodyIds
import dev.orbithash.coordinator.domain.fixtures.workers
import dev.orbithash.kernel.id.WorkerId
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class HashRingTest {
    private val quatro = HashRing.of(workers("w1", "w2", "w3", "w4"))
    private val corpos = bodyIds(10_000)

    @Test
    fun `deve atribuir cada corpo a exatamente um worker quando o plano é montado`() {
        val plano = quatro.plan(corpos)

        val todos = plano.workers.flatMap { plano.indicesOf(it).toList() }
        assertEquals(corpos.size, todos.size)
        assertEquals((0 until corpos.size).toSet(), todos.toSet())
    }

    @Test
    fun `deve lançar exceção com mensagem clara quando o anel está vazio`() {
        val erro = assertFailsWith<IllegalStateException> { HashRing.empty().plan(corpos) }

        assertTrue(erro.message.orEmpty().contains("vazio"), erro.message)
    }

    @Test
    fun `deve dar a cada worker entre 15 e 35 por cento quando há 4 workers e 10 mil corpos`() {
        val tamanhos = quatro.plan(corpos).sizes()

        assertEquals(4, tamanhos.size)
        tamanhos.forEach { (worker, quantidade) ->
            val fracao = quantidade.toDouble() / corpos.size
            assertTrue(fracao in 0.15..0.35, "$worker recebeu ${"%.3f".format(fracao)}")
        }
    }

    @Test
    fun `deve mover poucos corpos e só para o novo worker quando o quinto worker entra`() {
        val novo = WorkerId("w5")
        val cinco = quatro.withWorker(novo)

        val movidos = corpos.filter { quatro.ownerOf(it) != cinco.ownerOf(it) }

        assertTrue(movidos.size <= 0.30 * corpos.size, "movidos: ${movidos.size}")
        assertTrue(movidos.all { cinco.ownerOf(it) == novo })
    }

    @Test
    fun `deve mover apenas os corpos do worker removido quando um worker sai`() {
        val removido = WorkerId("w3")
        val tres = quatro.withoutWorker(removido)

        val movidos = corpos.filter { quatro.ownerOf(it) != tres.ownerOf(it) }

        assertEquals(corpos.filter { quatro.ownerOf(it) == removido }, movidos)
    }

    @Test
    fun `deve mover muito mais corpos com módulo do que com hash consistente quando o quinto worker entra`() {
        val estatisticas = RebalanceStats.between(quatro, quatro.withWorker(WorkerId("w5")), corpos)

        assertEquals(corpos.size, estatisticas.total)
        assertTrue(estatisticas.movedIfModulo > estatisticas.moved, "$estatisticas")
    }

    @Test
    fun `deve manter todos os ângulos entre zero e um quando os nós virtuais são desenhados`() {
        val pontos = quatro.points()

        assertEquals(4 * HashRing.DEFAULT_VIRTUAL_NODES, pontos.size)
        assertTrue(pontos.all { it.angle >= 0.0 && it.angle < 1.0 })
        assertEquals(0.0, HashRing.angleOf(0L))
        assertTrue(HashRing.angleOf(-1L) < 1.0)
    }

    @Test
    fun `deve montar o mesmo anel quando os workers entram em outra ordem`() {
        val outraOrdem = HashRing.of(workers("w4", "w2", "w1", "w3"))

        assertEquals(quatro.points(), outraOrdem.points())
    }

    @Test
    fun `deve planejar só os índices pedidos quando recebe uma lista de índices`() {
        val plano = quatro.plan(corpos, intArrayOf(5, 17, 9_999))

        val pedidos = plano.workers.flatMap { plano.indicesOf(it).toList() }.sorted()
        assertEquals(listOf(5, 17, 9_999), pedidos)
        assertContentEquals(IntArray(0), plano.indicesOf(WorkerId("inexistente")))
    }

    @Test
    fun `deve devolver o próprio anel quando a mudança não altera os workers`() {
        assertSame(quatro, quatro.withWorker(WorkerId("w1")))
        assertSame(quatro, quatro.withoutWorker(WorkerId("w9")))
    }

    @Test
    fun `deve contar todos como movidos quando um dos anéis está vazio`() {
        val estatisticas = RebalanceStats.between(HashRing.empty(), quatro, corpos.take(10))

        assertEquals(RebalanceStats(moved = 10, total = 10, movedIfModulo = 10), estatisticas)
    }

    @Test
    fun `deve rejeitar o anel quando o número de nós virtuais não é positivo`() {
        assertFailsWith<IllegalArgumentException> { HashRing.of(workers("w1"), virtualNodesPerWorker = 0) }
    }
}
