package dev.orbithash.worker.infrastructure.grpc

import dev.orbithash.contracts.v1.computeForcesRequest
import dev.orbithash.contracts.v1.physicsParams
import dev.orbithash.physics.PhysicsParams
import dev.orbithash.physics.VectorArrays
import dev.orbithash.worker.application.ForceOutput
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class WorkerProtoMapperTest {
    private val pedido =
        computeForcesRequest {
            tick = 7
            params =
                physicsParams {
                    g = 39.47
                    dt = 0.002
                    softening = 0.001
                    escapeRadius = 60.0
                }
            xs += listOf(1.0, 2.0)
            ys += listOf(-1.0, -2.0)
            masses += listOf(0.5, 0.25)
            targetIndices += listOf(1)
        }

    @Test
    fun `deve preservar arrays, alvos e parâmetros quando converte o pedido em tarefa`() {
        val tarefa = WorkerProtoMapper.toTask(pedido)

        assertContentEquals(doubleArrayOf(1.0, 2.0), tarefa.bodies.xs)
        assertContentEquals(doubleArrayOf(-1.0, -2.0), tarefa.bodies.ys)
        assertContentEquals(doubleArrayOf(0.5, 0.25), tarefa.bodies.masses)
        assertContentEquals(intArrayOf(1), tarefa.targets)
        assertEquals(PhysicsParams(39.47, 0.002, 0.001), tarefa.params)
    }

    @Test
    fun `deve repetir tick e alvos do pedido quando monta a resposta`() {
        val saida = ForceOutput(VectorArrays(doubleArrayOf(0.125), doubleArrayOf(-0.5)), computeNanos = 1_234)

        val resposta = WorkerProtoMapper.toResponse(pedido, "worker-x", saida)

        assertEquals(7, resposta.tick)
        assertEquals("worker-x", resposta.workerId)
        assertEquals(listOf(1), resposta.targetIndicesList)
        assertEquals(listOf(0.125), resposta.axList)
        assertEquals(listOf(-0.5), resposta.ayList)
        assertEquals(1_234, resposta.computeNanos)
    }
}
