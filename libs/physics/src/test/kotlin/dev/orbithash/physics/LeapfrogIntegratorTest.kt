package dev.orbithash.physics

import dev.orbithash.physics.fixtures.Simulacao
import dev.orbithash.physics.fixtures.SistemaDeTeste
import dev.orbithash.physics.fixtures.sistemaAleatorio
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LeapfrogIntegratorTest {
    @Test
    fun `deve somar meia aceleração vezes dt à velocidade quando aplica meio kick`() {
        val velocidades = VectorArrays(doubleArrayOf(1.0, -1.0), doubleArrayOf(2.0, 0.0))
        val aceleracoes = VectorArrays(doubleArrayOf(2.0, 4.0), doubleArrayOf(4.0, -8.0))

        LeapfrogIntegrator.halfKick(velocidades, aceleracoes, dt = 0.5)

        assertContentEquals(doubleArrayOf(1.5, 0.0), velocidades.xs)
        assertContentEquals(doubleArrayOf(3.0, -2.0), velocidades.ys)
    }

    @Test
    fun `deve mover as posições por velocidade vezes dt sem mudar as massas quando aplica drift`() {
        val corpos = BodyArrays(doubleArrayOf(0.0, 1.0), doubleArrayOf(0.0, 1.0), doubleArrayOf(2.0, 3.0))
        val velocidades = VectorArrays(doubleArrayOf(1.5, -2.0), doubleArrayOf(3.0, 0.0))

        LeapfrogIntegrator.drift(corpos, velocidades, dt = 0.5)

        assertContentEquals(doubleArrayOf(0.75, 0.0), corpos.xs)
        assertContentEquals(doubleArrayOf(1.5, 1.0), corpos.ys)
        assertContentEquals(doubleArrayOf(2.0, 3.0), corpos.masses)
    }

    @Test
    fun `deve rejeitar arrays quando os tamanhos diferem`() {
        val corpos = BodyArrays(DoubleArray(2), DoubleArray(2), DoubleArray(2))

        assertFailsWith<IllegalArgumentException> {
            LeapfrogIntegrator.halfKick(VectorArrays.zeros(2), VectorArrays.zeros(3), dt = 0.1)
        }
        assertFailsWith<IllegalArgumentException> {
            LeapfrogIntegrator.drift(corpos, VectorArrays.zeros(1), dt = 0.1)
        }
    }

    @Test
    fun `deve conservar o momento total quando 50 corpos evoluem por 1000 passos`() {
        val sistema = sistemaAleatorio(quantidade = 50, semente = 2026)
        val simulacao = Simulacao(sistema, PhysicsParams(g = 1.0, dt = 0.001, softening = 0.1))
        val inicial = Diagnostics.totalMomentum(sistema.bodies, sistema.velocities)

        repeat(1_000) { simulacao.passo() }

        val final = Diagnostics.totalMomentum(sistema.bodies, sistema.velocities)
        assertTrue(inicial.length() > 0.0)
        val variacaoRelativa = (final - inicial).length() / inicial.length()
        assertTrue(variacaoRelativa < 1e-8, "variação relativa do momento: $variacaoRelativa")
    }

    @Test
    fun `deve conservar a energia e o raio quando um planeta faz 10 voltas em órbita circular`() {
        val massaTotal = MASSA_ESTRELA + MASSA_PLANETA
        val velocidadeRelativa = sqrt(massaTotal / RAIO)
        val periodo = 2 * PI * sqrt(RAIO * RAIO * RAIO / massaTotal)
        val sistema =
            SistemaDeTeste(
                bodies =
                    BodyArrays(
                        xs = doubleArrayOf(-MASSA_PLANETA / massaTotal * RAIO, MASSA_ESTRELA / massaTotal * RAIO),
                        ys = doubleArrayOf(0.0, 0.0),
                        masses = doubleArrayOf(MASSA_ESTRELA, MASSA_PLANETA),
                    ),
                velocities =
                    VectorArrays(
                        xs = doubleArrayOf(0.0, 0.0),
                        ys =
                            doubleArrayOf(
                                -MASSA_PLANETA / massaTotal * velocidadeRelativa,
                                MASSA_ESTRELA / massaTotal * velocidadeRelativa,
                            ),
                    ),
            )
        val params = PhysicsParams(g = 1.0, dt = periodo / PASSOS_POR_VOLTA, softening = 0.0)
        val simulacao = Simulacao(sistema, params)
        val energiaInicial = energiaTotal(sistema, params)

        var maiorDerivaDeEnergia = 0.0
        var maiorDesvioDoRaio = 0.0
        repeat(PASSOS_POR_VOLTA * 10) {
            simulacao.passo()
            maiorDerivaDeEnergia =
                max(maiorDerivaDeEnergia, abs((energiaTotal(sistema, params) - energiaInicial) / energiaInicial))
            val raio = hypot(sistema.bodies.xs[1] - sistema.bodies.xs[0], sistema.bodies.ys[1] - sistema.bodies.ys[0])
            maiorDesvioDoRaio = max(maiorDesvioDoRaio, abs(raio - RAIO) / RAIO)
        }

        assertTrue(maiorDerivaDeEnergia < 1e-4, "deriva relativa de energia: $maiorDerivaDeEnergia")
        assertTrue(maiorDesvioDoRaio < 0.01, "desvio relativo do raio: $maiorDesvioDoRaio")
    }

    @Test
    fun `deve voltar às posições iniciais quando a figura-oito completa um período`() {
        val vx3 = -0.93240737
        val vy3 = -0.86473146
        val sistema =
            SistemaDeTeste(
                bodies =
                    BodyArrays(
                        xs = doubleArrayOf(-0.97000436, 0.97000436, 0.0),
                        ys = doubleArrayOf(0.24308753, -0.24308753, 0.0),
                        masses = doubleArrayOf(1.0, 1.0, 1.0),
                    ),
                velocities =
                    VectorArrays(
                        doubleArrayOf(-vx3 / 2, -vx3 / 2, vx3),
                        doubleArrayOf(-vy3 / 2, -vy3 / 2, vy3),
                    ),
            )
        val inicialX = sistema.bodies.xs.copyOf()
        val inicialY = sistema.bodies.ys.copyOf()
        val simulacao =
            Simulacao(sistema, PhysicsParams(g = 1.0, dt = PERIODO_FIGURA_OITO / PASSOS_FIGURA_OITO, softening = 0.0))

        repeat(PASSOS_FIGURA_OITO) { simulacao.passo() }

        val maiorErro =
            (0 until 3).maxOf {
                hypot(
                    sistema.bodies.xs[it] - inicialX[it],
                    sistema.bodies.ys[it] - inicialY[it],
                )
            }
        assertTrue(maiorErro < 1e-2, "maior erro de posição após um período: $maiorErro")
    }

    private fun energiaTotal(
        sistema: SistemaDeTeste,
        params: PhysicsParams,
    ): Double =
        Diagnostics.kineticEnergy(sistema.bodies, sistema.velocities) +
            Diagnostics.potentialEnergy(sistema.bodies, params)

    private companion object {
        const val MASSA_ESTRELA = 1.0
        const val MASSA_PLANETA = 1e-6
        const val RAIO = 1.0
        const val PASSOS_POR_VOLTA = 1_000

        /** Período da órbita em figura-oito de Chenciner e Montgomery, com G = 1 e massas iguais a 1. */
        const val PERIODO_FIGURA_OITO = 6.32591398
        const val PASSOS_FIGURA_OITO = 6_326
    }
}
