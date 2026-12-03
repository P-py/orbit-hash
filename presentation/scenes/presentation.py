"""Cenas da apresentação do OrbitHash, uma classe por tema, na ordem em que são apresentadas.

Cada cena é um `Slide` do Manim Slides (via `OrbitSlide`): `next_slide()` marca onde a apresentação para e espera a
próxima tecla. Renderize com `render.sh` (ou `render.ps1`), que gera um HTML navegável.
"""

from __future__ import annotations

import math
import random

from common import (
    AMQP,
    DANGER,
    GRPC,
    MUTED,
    OK,
    OrbitSlide,
    PLANET,
    STAR,
    TEXT,
    WORKER_COLORS,
    box,
    caption,
    heading,
    label,
    link,
    side_note,
)
from manim import (
    DOWN,
    LEFT,
    ORIGIN,
    RIGHT,
    TAU,
    UP,
    Circle,
    Create,
    CurvedArrow,
    DashedLine,
    Dot,
    FadeIn,
    FadeOut,
    LaggedStart,
    Line,
    MathTex,
    Rectangle,
    Square,
    SurroundingRectangle,
    Transform,
    VGroup,
    Write,
    linear,
)

SEED = 7
"""Semente das posições aleatórias, para que cada renderização desenhe o mesmo quadro."""


def ring_point(radius: float, angle: float) -> list[float]:
    """Ponto de um círculo centrado na origem, com o ângulo em voltas: 0 no topo, crescendo no sentido horário."""
    theta = math.pi / 2 - 2 * math.pi * angle
    return [radius * math.cos(theta), radius * math.sin(theta), 0.0]


def owner(angle: float, nodes: list[tuple[float, int]]) -> int:
    """Worker dono de uma posição do anel: o do primeiro nó virtual a partir dela, no sentido horário."""
    ahead = [node for node in nodes if node[0] >= angle]
    return min(ahead)[1] if ahead else min(nodes)[1]


class Opening(OrbitSlide):
    """Abertura: o nome, a ideia do projeto e o problema dos N corpos."""

    def construct(self) -> None:
        title = label("OrbitHash", 72, weight="BOLD")
        subtitle = label("Universo gravitacional distribuído", 32, MUTED).next_to(title, DOWN)
        sun = Dot(ORIGIN, radius=0.18, color=STAR)
        orbits = VGroup(*(Circle(radius=r, color=MUTED, stroke_width=1, stroke_opacity=0.4) for r in (1.2, 1.9, 2.6)))
        planets = VGroup(
            *(
                Dot(ring_point(r, phase), radius=0.08, color=WORKER_COLORS[i % 2])
                for i, (r, phase) in enumerate([(1.2, 0.1), (1.9, 0.45), (2.6, 0.8)])
            )
        )
        system = VGroup(orbits, sun, planets).shift(DOWN * 0.6)
        self.play(FadeIn(system), Write(VGroup(title, subtitle).to_edge(UP, buff=0.6)))
        self.play(*(planet.animate.rotate(math.pi / (i + 1), about_point=sun.get_center()) for i, planet in enumerate(planets)), run_time=3, rate_func=linear)
        self.next_slide()

        names = side_note(
            [
                "Orbit: simulação de N corpos em tempo real,",
                "com vários usuários no mesmo universo.",
                "Hash: hash consistente divide o cálculo entre",
                "workers; hash espacial acha as colisões.",
            ],
            26,
        ).next_to(subtitle, DOWN, buff=0.6)
        self.play(FadeOut(system), FadeIn(names))
        self.next_slide()

        self.play(FadeOut(names), FadeOut(title), FadeOut(subtitle))
        header = heading("O problema dos N corpos", "cada corpo atrai todos os outros")
        rng = random.Random(SEED)
        points = [[rng.uniform(-3.2, 3.2), rng.uniform(-2.2, 1.4), 0.0] for _ in range(10)]
        bodies = VGroup(*(Dot(p, radius=0.09, color=PLANET) for p in points))
        pairs = VGroup(*(Line(points[i], points[j], color=MUTED, stroke_width=1.5, stroke_opacity=0.5) for i in range(10) for j in range(i + 1, 10)))
        formula = MathTex(
            r"\vec a_i = \sum_{j \ne i} \frac{G\, m_j\, (\vec r_j - \vec r_i)}{\left(|\vec r_j - \vec r_i|^2 + \varepsilon^2\right)^{3/2}}",
            color=TEXT,
        ).scale(0.8).to_edge(RIGHT, buff=0.5).shift(UP * 0.4)
        count = label("10 corpos → 45 pares por passo", 26, AMQP).next_to(formula, DOWN, buff=0.5)
        VGroup(bodies, pairs).to_edge(LEFT, buff=0.6).shift(DOWN * 0.3)
        self.play(Write(header), FadeIn(bodies))
        self.play(LaggedStart(*(Create(line) for line in pairs), lag_ratio=0.03), run_time=2)
        self.play(Write(formula), FadeIn(count))
        self.next_slide()

        scaling = MathTex(r"\frac{N(N-1)}{2}\ \text{pares:}\quad 1000 \to 499\,500", color=TEXT).scale(0.7)
        scaling.next_to(formula, DOWN, buff=0.5).align_to(formula, RIGHT)
        split = caption("Ideia: dividir os corpos entre vários workers e calcular em paralelo", 26, OK)
        self.play(FadeOut(count), FadeIn(scaling))
        self.play(
            *(dot.animate.set_color(WORKER_COLORS[i % 3]) for i, dot in enumerate(bodies)),
            pairs.animate.set_stroke(opacity=0.15),
            FadeIn(split),
        )
        self.next_slide()


class Architecture(OrbitSlide):
    """Arquitetura: os serviços e por onde passa cada tipo de mensagem."""

    def construct(self) -> None:
        header = heading("Arquitetura", "gRPC no caminho síncrono, RabbitMQ na difusão e nos comandos")
        browsers = box("Navegadores", TEXT, 2.6).move_to([-5.7, 1.3, 0])
        gateways = box("gateway ×2", WORKER_COLORS[0], 2.2).move_to([-5.7, -0.6, 0])
        broker = box("RabbitMQ", AMQP, 2.2).move_to([-2.07, -0.6, 0])
        coordinator = box("coordinator", WORKER_COLORS[4], 2.4).move_to([1.56, -0.6, 0])
        workers = box("worker ×N", WORKER_COLORS[2], 2.2).move_to([5.7, -0.6, 0])
        scenario = box("scenario-service", WORKER_COLORS[5], 3.0).move_to([1.56, 1.3, 0])
        database = box("PostgreSQL", MUTED, 2.2).move_to([5.7, 1.3, 0])
        detector = box("event-detector", WORKER_COLORS[3], 2.8).move_to([-2.07, -2.4, 0])
        nodes = VGroup(browsers, gateways, broker, coordinator, workers, scenario, database, detector)
        self.play(Write(header), LaggedStart(*(FadeIn(n) for n in nodes), lag_ratio=0.1))
        self.next_slide()

        commands = VGroup(
            link(browsers, gateways, TEXT, "WebSocket", both_ways=True),
            link(gateways, broker, AMQP, "comandos"),
            link(broker, coordinator, AMQP, "fila única"),
        )
        note = caption("1. Os comandos dos usuários entram numa fila única: todos veem a mesma ordem", 24)
        self.play(LaggedStart(*(Create(c) for c in commands), lag_ratio=0.4), FadeIn(note))
        self.next_slide()

        compute = link(coordinator, workers, GRPC, "ComputeForces")
        storage = VGroup(link(coordinator, scenario, GRPC, "cenários, checkpoints"), link(scenario, database, MUTED))
        note2 = caption("2. O tick: o coordenador chama os workers em paralelo por gRPC, com prazo", 24)
        self.play(Create(compute), Create(storage), Transform(note, note2))
        self.next_slide()

        fanout = VGroup(
            CurvedArrow(coordinator.get_bottom() + LEFT * 0.4, broker.get_bottom() + RIGHT * 0.5, angle=-TAU / 5, color=AMQP, stroke_width=4, tip_length=0.2),
            CurvedArrow(broker.get_bottom() + LEFT * 0.5, gateways.get_bottom() + RIGHT * 0.4, angle=-TAU / 5, color=AMQP, stroke_width=4, tip_length=0.2),
            link(broker, detector, AMQP, "estado"),
        )
        note3 = caption("3. O estado é difundido (fanout) para os gateways e o detector de eventos", 24)
        self.play(Create(fanout), Transform(note, note3))
        self.play(*(n.animate.scale(1.06) for n in (gateways, detector)), rate_func=lambda t: math.sin(math.pi * t))
        self.next_slide()


class ConsistentHashing(OrbitSlide):
    """Hash consistente: anel com nós virtuais e rebalanceamento mínimo, comparado com hash % N."""

    RING_RADIUS = 2.4
    BODY_COUNT = 48

    def construct(self) -> None:
        header = heading("Hash consistente", "cada worker ocupa vários pontos (nós virtuais) de um anel")
        rng = random.Random(SEED)
        angles = sorted(rng.random() for _ in range(self.BODY_COUNT))
        nodes2 = [(rng.random(), w) for w in (0, 1) for _ in range(5)]
        nodes3 = nodes2 + [(rng.random(), 2) for _ in range(5)]
        ring = Circle(radius=self.RING_RADIUS, color=MUTED, stroke_width=2).shift(LEFT * 2.5 + DOWN * 0.4)
        center = ring.get_center()

        def node_dots(nodes: list[tuple[float, int]]) -> VGroup:
            return VGroup(*(Square(0.18, color=WORKER_COLORS[w], fill_opacity=1).move_to(center + ring_point(self.RING_RADIUS, a)) for a, w in nodes))

        def body_dots(nodes: list[tuple[float, int]]) -> VGroup:
            return VGroup(*(Dot(center + ring_point(self.RING_RADIUS - 0.35, a), radius=0.06, color=WORKER_COLORS[owner(a, nodes)]) for a in angles))

        squares = node_dots(nodes2)
        dots = body_dots(nodes2)
        legend = side_note(
            [
                "■ nó virtual de um worker",
                "● corpo: hash do id → posição no anel",
                "Dono: o próximo nó no sentido horário",
            ],
            22,
        ).to_edge(RIGHT, buff=0.6).shift(UP * 0.6)
        self.play(Write(header), Create(ring))
        self.play(FadeIn(squares), FadeIn(legend))
        self.play(LaggedStart(*(FadeIn(d) for d in dots), lag_ratio=0.02))
        self.next_slide()

        after = body_dots(nodes3)
        moved = sum(1 for a in angles if owner(a, nodes2) != owner(a, nodes3))
        joined = label("Entra um terceiro worker", 26, WORKER_COLORS[2]).next_to(legend, DOWN, buff=0.6, aligned_edge=LEFT)
        result = label(f"Mudaram de dono: {moved} de {self.BODY_COUNT} ({100 * moved // self.BODY_COUNT}%)", 26, OK).next_to(joined, DOWN, buff=0.3, aligned_edge=LEFT)
        self.play(FadeIn(joined), FadeIn(node_dots(nodes3[len(nodes2):])))
        self.play(Transform(dots, after), run_time=1.5)
        self.play(FadeIn(result))
        self.next_slide()

        modulo_moved = sum(1 for i in range(self.BODY_COUNT) if i % 2 != i % 3)
        modulo = label(f"Com hash % N: {modulo_moved} de {self.BODY_COUNT} ({100 * modulo_moved // self.BODY_COUNT}%)", 26, DANGER).next_to(result, DOWN, buff=0.3, aligned_edge=LEFT)
        formula = label("consistente ≈ 1/N  ·  módulo ≈ 1 − 1/N", 24).next_to(modulo, DOWN, buff=0.4, aligned_edge=LEFT)
        self.play(FadeIn(modulo), Write(formula))
        self.next_slide()


class TickBarrier(OrbitSlide):
    """O tick como barreira: o passo só termina quando o último worker responde."""

    def construct(self) -> None:
        header = heading("O tick é uma barreira", "leapfrog: meio kick e drift, forças em paralelo, kick final")
        steps = VGroup(
            box("½ kick + drift", WORKER_COLORS[4], 2.6, 0.8, 22),
            box("ComputeForces ×N", GRPC, 3.3, 0.8, 22),
            box("barreira", AMQP, 2.0, 0.8, 22),
            box("kick final", WORKER_COLORS[4], 2.2, 0.8, 22),
        ).arrange(RIGHT, buff=0.5).shift(UP * 1.4)
        arrows = VGroup(*(link(steps[i], steps[i + 1], MUTED) for i in range(3)))
        self.play(Write(header), LaggedStart(*(FadeIn(s) for s in steps), lag_ratio=0.2), Create(arrows))
        self.next_slide()

        axis = Line([-5.5, -2.6, 0], [5.5, -2.6, 0], color=MUTED)
        scale = 3.0

        def bars(times: list[float]) -> VGroup:
            rows = VGroup()
            for i, t in enumerate(times):
                bar = Rectangle(width=max(t * scale, 0.05), height=0.35, color=WORKER_COLORS[i], fill_opacity=0.8)
                bar.move_to([-5.5 + t * scale / 2, -0.4 - i * 0.6, 0])
                rows.add(bar)
            return rows

        names = VGroup(*(label(f"worker {i + 1}", 20, WORKER_COLORS[i]).move_to([-6.3, -0.4 - i * 0.6, 0]) for i in range(3)))
        normal = bars([0.9, 1.0, 0.8])
        barrier = DashedLine([-5.5 + 1.0 * scale, 0.0, 0], [-5.5 + 1.0 * scale, -2.6, 0], color=AMQP)
        tick = label("duração do tick = o mais lento", 24, AMQP).next_to(barrier, UP, buff=0.1)
        self.play(Create(axis), FadeIn(names), *(Create(b) for b in normal))
        self.play(Create(barrier), FadeIn(tick))
        self.next_slide()

        slow = bars([0.9, 2.6, 0.8])
        moved_barrier = DashedLine([-5.5 + 2.6 * scale, 0.0, 0], [-5.5 + 2.6 * scale, -2.6, 0], color=DANGER)
        warning = caption("Um worker lento deixa o universo inteiro lento", 26, DANGER)
        self.play(Transform(normal, slow), Transform(barrier, moved_barrier), tick.animate.next_to(moved_barrier, UP, buff=0.1), FadeIn(warning))
        self.next_slide()

        deadline = DashedLine([-5.5 + 2.5 * scale, 0.0, 0], [-5.5 + 2.5 * scale, -2.6, 0], color=TEXT)
        deadline_text = label("prazo 2,5 s", 20).next_to(deadline, DOWN, buff=0.15)
        removed = caption("Passou do prazo: sai do anel e o tick é refeito com os outros", 26, OK)
        self.play(Create(deadline), FadeIn(deadline_text))
        self.play(normal[1].animate.set_opacity(0.2), Transform(warning, removed))
        self.next_slide()


class Failures(OrbitSlide):
    """Falhas: detector por heartbeat, rebalanceamento e checkpoints do coordenador."""

    def construct(self) -> None:
        header = heading("Falhas", "heartbeat a cada 1 s; sem sinal por 3 s, o worker sai do anel")
        coordinator = box("coordinator", WORKER_COLORS[4], 2.6).move_to([3.5, 0.6, 0])
        workers = VGroup(*(box(f"worker {i + 1}", WORKER_COLORS[i], 2.2, 0.7, 22).move_to([-3.5, 1.6 - i * 1.0, 0]) for i in range(3)))
        self.play(Write(header), FadeIn(coordinator), FadeIn(workers))
        for _ in range(2):
            beats = [Dot(w.get_right(), radius=0.07, color=OK) for w in workers]
            self.play(*(b.animate.move_to(coordinator.get_left()) for b in beats), run_time=0.8)
            self.remove(*beats)
        self.next_slide()

        cross = Line(workers[1].get_corner(UP + LEFT), workers[1].get_corner(DOWN + RIGHT), color=DANGER, stroke_width=6)
        self.play(Create(cross), workers[1].animate.set_opacity(0.3))
        for _ in range(2):
            beats = [Dot(workers[i].get_right(), radius=0.07, color=OK) for i in (0, 2)]
            self.play(*(b.animate.move_to(coordinator.get_left()) for b in beats), run_time=0.8)
            self.remove(*beats)
        gone = caption("worker 2 saiu: só os corpos dele mudam de dono, e a simulação continua", 24, OK)
        self.play(FadeIn(gone))
        self.next_slide()

        self.play(*(FadeOut(m) for m in (coordinator, workers, cross, gone)))
        sub = heading("Queda do coordenador", "checkpoint a cada 100 ticks no PostgreSQL")
        self.play(Transform(header, sub))
        line = Line([-5.5, 0, 0], [5.5, 0, 0], color=MUTED)
        marks = VGroup(*(Line([-5.5 + t * 0.03, -0.15, 0], [-5.5 + t * 0.03, 0.15, 0], color=OK) for t in (100, 200, 300)))
        labels_ = VGroup(*(label(f"checkpoint {t}", 18, OK).next_to(m, DOWN) for t, m in zip((100, 200, 300), marks)))
        crash = Dot([-5.5 + 337 * 0.03, 0, 0], radius=0.12, color=DANGER)
        crash_text = label("queda no tick 337", 22, DANGER).next_to(crash, UP)
        self.play(Create(line), LaggedStart(*(Create(m) for m in marks), lag_ratio=0.3), FadeIn(labels_))
        self.play(FadeIn(crash), FadeIn(crash_text))
        self.next_slide()

        back = DashedLine(crash.get_center() + UP * 1.0, marks[2].get_center() + UP * 1.0, color=TEXT)
        restored = label("restaurado do tick 300", 24).next_to(back, UP)
        queue = VGroup(*(Square(0.35, color=AMQP, fill_opacity=0.7) for _ in range(3))).arrange(RIGHT, buff=0.1).move_to([0, -2.0, 0])
        queue_text = label("comandos esperam na fila e são aplicados depois", 24, AMQP).next_to(queue, DOWN)
        self.play(Create(back), FadeIn(restored))
        self.play(FadeIn(queue), FadeIn(queue_text))
        self.next_slide()


class CommandOrder(OrbitSlide):
    """Ordem dos comandos: um sequenciador único dá a mesma ordem para todos."""

    def construct(self) -> None:
        header = heading("Ordem total dos comandos", "dois usuários, dois gateways, uma fila e um sequenciador")
        ana = box("Ana · gateway 1", WORKER_COLORS[0], 3.0, 0.8, 22).move_to([-4.9, 1.0, 0])
        bruno = box("Bruno · gateway 2", WORKER_COLORS[1], 3.0, 0.8, 22).move_to([-4.9, -1.4, 0])
        queue = Rectangle(width=5.0, height=0.8, color=AMQP).move_to([0.5, -0.2, 0])
        queue_text = label("fila única", 20, AMQP).next_to(queue, UP, buff=0.1)
        sequencer = box("sequenciador", WORKER_COLORS[4], 2.4, 0.8, 22).move_to([5.3, -0.2, 0])
        arrows = VGroup(link(ana, queue, AMQP), link(bruno, queue, AMQP), link(queue, sequencer, AMQP))
        self.play(Write(header), FadeIn(VGroup(ana, bruno, queue, queue_text, sequencer)), Create(arrows))
        self.next_slide()

        messages = [("empurra →", WORKER_COLORS[0], ana), ("empurra ↑", WORKER_COLORS[1], bruno), ("cria planeta", WORKER_COLORS[0], ana)]
        chips = VGroup()
        for i, (text, color, source) in enumerate(messages):
            chip = VGroup(Rectangle(width=1.5, height=0.5, color=color, fill_opacity=0.5), label(text, 18))
            chip[1].move_to(chip[0])
            chip.move_to(source.get_right() + RIGHT * 0.9)
            self.play(FadeIn(chip), run_time=0.3)
            self.play(chip.animate.move_to(queue.get_center() + RIGHT * (1.6 - 1.6 * i)), run_time=0.6)
            chips.add(chip)
        self.next_slide()

        results = VGroup()
        for i, chip in enumerate(chips):
            seq = label(f"seq {i + 1}", 20, OK)
            self.play(chip.animate.move_to(sequencer.get_bottom() + DOWN * (0.6 + 0.65 * i) + LEFT * 0.4), run_time=0.6)
            seq.next_to(chip, RIGHT, buff=0.2)
            self.play(FadeIn(seq), run_time=0.3)
            results.add(seq)
        note = caption("Todos aplicam e veem os comandos na mesma ordem (seq), em qualquer gateway", 24, OK)
        self.play(FadeIn(note))
        self.next_slide()


class SpatialHash(OrbitSlide):
    """Hash espacial: pares candidatos em vez de todos os pares, e os eventos detectados."""

    def construct(self) -> None:
        header = heading("Hash espacial", "células de lado 2 × o maior raio; só vizinhos viram candidatos")
        rng = random.Random(SEED + 1)
        cell = 0.6
        origin = [-6.0, -3.0, 0]
        points = [[rng.uniform(0.2, 6.8), rng.uniform(0.2, 4.6), 0.0] for _ in range(22)]
        points += [[2.05, 2.0, 0], [2.3, 2.15, 0], [4.9, 1.1, 0], [5.15, 0.9, 0]]
        dots = VGroup(*(Dot([origin[0] + x, origin[1] + y, 0], radius=0.07, color=PLANET) for x, y, _ in points))
        all_pairs = len(points) * (len(points) - 1) // 2
        self.play(Write(header), FadeIn(dots))
        self.next_slide()

        cells: dict[tuple[int, int], list[int]] = {}
        for i, (x, y, _) in enumerate(points):
            cells.setdefault((int(x // cell), int(y // cell)), []).append(i)

        def near(a: tuple[int, int], b: tuple[int, int]) -> bool:
            return abs(a[0] - b[0]) <= 1 and abs(a[1] - b[1]) <= 1

        keys = list(cells)
        candidates = sum(
            len(cells[a]) * len(cells[b]) if a != b else len(cells[a]) * (len(cells[a]) - 1) // 2
            for i, a in enumerate(keys)
            for b in keys[i:]
            if near(a, b)
        )
        hot = {k for k in keys if len(cells[k]) > 1 or any(near(k, o) and o != k for o in keys)}
        squares = VGroup(
            *(
                Square(cell, color=AMQP if k in hot else MUTED, stroke_width=2, fill_opacity=0.25 if k in hot else 0.05).move_to(
                    [origin[0] + (k[0] + 0.5) * cell, origin[1] + (k[1] + 0.5) * cell, 0]
                )
                for k in keys
            )
        )
        counts = side_note([f"Todos os pares: {all_pairs}", f"Candidatos: {candidates}", "O(N) em vez de O(N²)"], 26)
        events = side_note(["Colisão: distância < r₁ + r₂", "Escape: v²/2 − GM/r > 0", "Órbita: ângulo acumulado = 2π"], 24)
        VGroup(counts, events).arrange(DOWN, aligned_edge=LEFT, buff=0.6).to_edge(RIGHT, buff=0.4)
        counts[1].set_color(AMQP)
        counts[2].set_color(OK)
        self.play(FadeIn(squares), FadeIn(counts))
        self.next_slide()

        self.play(FadeIn(events))
        pair = VGroup(dots[-4], dots[-3])
        self.play(Create(SurroundingRectangle(pair, color=DANGER)), pair.animate.set_color(DANGER))
        self.next_slide()


class Closing(OrbitSlide):
    """Encerramento: os conceitos de sistemas distribuídos que aparecem na tela."""

    def construct(self) -> None:
        header = heading("O que o OrbitHash mostra")
        concepts = side_note(
            [
                "Particionamento com hash consistente e nós virtuais",
                "Barreira de sincronização e o worker mais lento",
                "Detecção de falhas por heartbeat e prazo",
                "Checkpoint e recuperação do coordenador",
                "Desacoplamento temporal com mensageria",
                "Ordem total com uma fila e um sequenciador",
                "Difusão com controle de vazão (só o quadro mais recente)",
                "Vizinhança local com hash espacial",
            ],
            26,
        ).next_to(header, DOWN, buff=0.6)
        for i, line in enumerate(concepts):
            line.set_color(WORKER_COLORS[i % len(WORKER_COLORS)])
        self.play(Write(header))
        self.play(LaggedStart(*(FadeIn(c, shift=RIGHT * 0.3) for c in concepts), lag_ratio=0.15), run_time=3)
        self.next_slide()

        thanks = VGroup(label("Obrigado!", 56, weight="BOLD"), label("github.com/P-py/orbit-hash", 26, MUTED)).arrange(DOWN)
        self.play(FadeOut(concepts), FadeOut(header), FadeIn(thanks))
        self.next_slide()
