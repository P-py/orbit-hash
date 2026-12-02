package dev.orbithash.physics

import kotlin.math.sqrt

/**
 * Vetor bidimensional imutável, em unidades do cenário.
 *
 * Usado na API do domínio (posição e velocidade de um [Body], momento, centro de massa). O laço
 * quente do cálculo de forças não usa [Vector2], para não alocar objetos: ele trabalha direto com
 * [BodyArrays] e [VectorArrays].
 *
 * @property x componente horizontal.
 * @property y componente vertical.
 */
data class Vector2(
    val x: Double,
    val y: Double,
) {
    /** Soma componente a componente. */
    operator fun plus(other: Vector2): Vector2 = Vector2(x + other.x, y + other.y)

    /** Diferença componente a componente. */
    operator fun minus(other: Vector2): Vector2 = Vector2(x - other.x, y - other.y)

    /** Multiplicação por escalar. */
    operator fun times(scalar: Double): Vector2 = Vector2(x * scalar, y * scalar)

    /** Divisão por escalar; dividir por zero produz componentes infinitas ou `NaN`, como em `Double`. */
    operator fun div(scalar: Double): Vector2 = Vector2(x / scalar, y / scalar)

    /** Vetor oposto. */
    operator fun unaryMinus(): Vector2 = Vector2(-x, -y)

    /** Quadrado do comprimento; evita a raiz quadrada quando só é preciso comparar distâncias. */
    fun lengthSquared(): Double = x * x + y * y

    /** Comprimento (norma euclidiana). */
    fun length(): Double = sqrt(lengthSquared())

    /**
     * Vetor de mesma direção e comprimento 1.
     *
     * @throws IllegalArgumentException se o vetor for nulo, que não tem direção.
     */
    fun normalized(): Vector2 {
        val length = length()
        require(length > 0.0) { "O vetor nulo não pode ser normalizado" }
        return this / length
    }

    /** Produto escalar. */
    fun dot(other: Vector2): Double = x * other.x + y * other.y

    /** Indica se as duas componentes são finitas (nem `NaN`, nem infinitas). */
    fun isFinite(): Boolean = x.isFinite() && y.isFinite()

    /** Constantes de [Vector2]. */
    companion object {
        /** Vetor nulo. */
        val ZERO: Vector2 = Vector2(0.0, 0.0)
    }
}
