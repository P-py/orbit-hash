package dev.orbithash.physics

/**
 * Tipo de corpo celeste.
 *
 * Não altera a física (só a massa e o raio importam); serve para a interface escolher cor e tamanho
 * mínimo de desenho e para os textos dos eventos.
 */
enum class BodyKind {
    STAR,
    PLANET,
    MOON,
    ASTEROID,
    BLACK_HOLE,
}
