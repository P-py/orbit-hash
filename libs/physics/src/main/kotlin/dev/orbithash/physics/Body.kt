package dev.orbithash.physics

import dev.orbithash.kernel.id.BodyId

/**
 * Corpo celeste com todos os seus atributos.
 *
 * É a forma usada fora do laço quente: geração de cenários, checkpoints, comandos dos usuários.
 * Para o cálculo de forças, os corpos são convertidos em [BodyArrays].
 *
 * @property id identificador estável, usado pelo anel de hash consistente.
 * @property kind tipo do corpo (só afeta a exibição).
 * @property name nome exibido na interface.
 * @property mass massa, em unidades do cenário; positiva e finita.
 * @property radius raio didático, usado em colisões e no desenho; positivo e finito.
 * @property position posição; finita.
 * @property velocity velocidade; finita.
 * @property createdBy apelido do usuário que criou o corpo, ou `"cenario"`.
 * @throws IllegalArgumentException se alguma invariante for violada.
 */
data class Body(
    val id: BodyId,
    val kind: BodyKind,
    val name: String,
    val mass: Double,
    val radius: Double,
    val position: Vector2,
    val velocity: Vector2,
    val createdBy: String,
) {
    init {
        require(mass > 0.0 && mass.isFinite()) { "A massa do corpo $id deve ser positiva e finita: $mass" }
        require(radius > 0.0 && radius.isFinite()) { "O raio do corpo $id deve ser positivo e finito: $radius" }
        require(position.isFinite()) { "A posição do corpo $id deve ser finita: $position" }
        require(velocity.isFinite()) { "A velocidade do corpo $id deve ser finita: $velocity" }
    }
}
