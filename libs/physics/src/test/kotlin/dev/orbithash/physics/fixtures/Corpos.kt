package dev.orbithash.physics.fixtures

import dev.orbithash.kernel.id.BodyId
import dev.orbithash.physics.Body
import dev.orbithash.physics.BodyArrays
import dev.orbithash.physics.BodyKind
import dev.orbithash.physics.Vector2
import dev.orbithash.physics.VectorArrays
import kotlin.random.Random

/** Raio padrão dos corpos de teste; não afeta a gravidade. */
private const val RAIO_PADRAO = 0.1

/** Metade do lado do quadrado onde os corpos aleatórios são espalhados. */
private const val MEIO_LADO = 10.0

/** Faixa de massas dos corpos aleatórios. */
private const val MASSA_MINIMA = 0.1
private const val MASSA_MAXIMA = 1.0

/** Maior componente de velocidade dos corpos aleatórios. */
private const val VELOCIDADE_MAXIMA = 1.0

/**
 * Cria um planeta válido para testes, com os atributos que não importam já preenchidos.
 *
 * @param id identificador do corpo.
 * @param mass massa.
 * @param position posição.
 * @param velocity velocidade.
 */
fun umCorpo(
    id: String = "corpo-1",
    mass: Double = 1.0,
    position: Vector2 = Vector2.ZERO,
    velocity: Vector2 = Vector2.ZERO,
): Body = Body(BodyId(id), BodyKind.PLANET, "Corpo $id", mass, RAIO_PADRAO, position, velocity, "teste")

/**
 * Sistema de corpos em formato de arrays, pronto para o kernel e o integrador.
 *
 * @property bodies posições e massas.
 * @property velocities velocidades.
 */
class SistemaDeTeste(
    val bodies: BodyArrays,
    val velocities: VectorArrays,
)

/**
 * Gera um sistema aleatório, mas reproduzível, com momento total diferente de zero.
 *
 * @param quantidade número de corpos.
 * @param semente semente do gerador; a mesma semente gera o mesmo sistema.
 */
fun sistemaAleatorio(
    quantidade: Int,
    semente: Int,
): SistemaDeTeste {
    val random = Random(semente)
    return SistemaDeTeste(
        bodies =
            BodyArrays(
                xs = DoubleArray(quantidade) { random.nextDouble(-MEIO_LADO, MEIO_LADO) },
                ys = DoubleArray(quantidade) { random.nextDouble(-MEIO_LADO, MEIO_LADO) },
                masses = DoubleArray(quantidade) { random.nextDouble(MASSA_MINIMA, MASSA_MAXIMA) },
            ),
        velocities =
            VectorArrays(
                xs = DoubleArray(quantidade) { random.nextDouble(-VELOCIDADE_MAXIMA, VELOCIDADE_MAXIMA) },
                ys = DoubleArray(quantidade) { random.nextDouble(-VELOCIDADE_MAXIMA, VELOCIDADE_MAXIMA) },
            ),
    )
}
