"""Paleta, tipografia e peças visuais compartilhadas pelas cenas da apresentação."""

from __future__ import annotations

from manim import (
    DOWN,
    LEFT,
    RIGHT,
    UP,
    Arrow,
    DoubleArrow,
    RoundedRectangle,
    Text,
    VGroup,
    VMobject,
    config,
)
from manim_slides import Slide

BACKGROUND = "#0B1020"
"""Fundo da interface web do OrbitHash."""

WORKER_COLORS = ["#4E79A7", "#F28E2B", "#59A14F", "#E15759", "#B07AA1", "#76B7B2", "#EDC948", "#FF9DA7"]
"""Cores dos workers, as mesmas da interface (`web/src/lib/palette.ts`)."""

STAR = "#FFD166"
PLANET = "#8EC5FF"
TEXT = "#E6EDF3"
MUTED = "#8B949E"
GRPC = "#76B7B2"
AMQP = "#F28E2B"
DANGER = "#E15759"
OK = "#59A14F"

config.background_color = BACKGROUND


def label(text: str, size: int = 28, color: str = TEXT, weight: str = "NORMAL") -> Text:
    """Texto no estilo da apresentação."""
    return Text(text, font_size=size, color=color, weight=weight)


def heading(text: str, subtitle: str | None = None) -> VGroup:
    """Título no topo do quadro, com subtítulo opcional logo abaixo."""
    group = VGroup(label(text, 40, weight="BOLD"))
    if subtitle:
        group.add(label(subtitle, 24, MUTED))
    group.arrange(DOWN, buff=0.15).to_edge(UP, buff=0.4)
    return group


def box(text: str, color: str = TEXT, width: float = 2.6, height: float = 0.9, size: int = 24) -> VGroup:
    """Caixa arredondada com texto centralizado, usada nos diagramas."""
    frame = RoundedRectangle(corner_radius=0.15, width=width, height=height, color=color, stroke_width=3)
    frame.set_fill(color, opacity=0.12)
    return VGroup(frame, label(text, size, TEXT).move_to(frame))


def link(start: VMobject, end: VMobject, color: str, text: str | None = None, size: int = 16, both_ways: bool = False) -> VGroup:
    """Seta da borda de uma peça até a borda da outra, com um rótulo opcional.

    A seta sai pelos lados quando as peças estão mais afastadas na horizontal, e por cima ou por baixo
    no caso contrário. O rótulo fica acima de setas horizontais e à direita das verticais.
    """
    dx, dy, _ = end.get_center() - start.get_center()
    horizontal = abs(dx) >= abs(dy)
    if horizontal:
        points = (start.get_right(), end.get_left()) if dx > 0 else (start.get_left(), end.get_right())
    else:
        points = (start.get_top(), end.get_bottom()) if dy > 0 else (start.get_bottom(), end.get_top())
    kind = DoubleArrow if both_ways else Arrow
    arrow = kind(*points, color=color, buff=0.08, stroke_width=4, tip_length=0.2, max_tip_length_to_length_ratio=0.3)
    group = VGroup(arrow)
    if text:
        tag = label(text, size, color)
        tag.next_to(arrow.get_center(), UP if horizontal else RIGHT, buff=0.1)
        group.add(tag)
    return group


def caption(text: str, size: int = 26, color: str = TEXT) -> Text:
    """Legenda no rodapé do quadro."""
    return label(text, size, color).to_edge(DOWN, buff=0.45)


def side_note(lines: list[str], size: int = 22) -> VGroup:
    """Bloco de linhas curtas alinhadas à esquerda, para explicações ao lado de um diagrama."""
    group = VGroup(*(label(line, size) for line in lines))
    return group.arrange(DOWN, aligned_edge=LEFT, buff=0.18)


class OrbitSlide(Slide):
    """Base das cenas da apresentação.

    As animações reversas (usadas só ao voltar um slide) ficam desligadas: o Manim Slides 5.7 trava ao
    gerá-las em paralelo dentro do contêiner, e voltar mostra o quadro final do slide anterior.
    """

    skip_reversing = True
