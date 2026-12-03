# Apresentação

Slides animados com [Manim Community](https://www.manim.community/) e [Manim Slides](https://manim-slides.eertmans.be/) que explicam os conceitos por trás do OrbitHash. Servem de apoio a uma demonstração ao vivo do sistema.

| Cena | Assunto |
|------|---------|
| `Opening` | O projeto e o problema dos N corpos |
| `Architecture` | Serviços, gRPC e RabbitMQ: comandos, tick e difusão do estado |
| `ConsistentHashing` | Anel com nós virtuais e quantos corpos mudam de dono, comparado com `hash % N` |
| `TickBarrier` | O tick como barreira, o worker mais lento e o prazo de cálculo |
| `Failures` | Heartbeat, saída do anel, checkpoints e restauração do coordenador |
| `CommandOrder` | Ordem total dos comandos com uma fila e um sequenciador |
| `SpatialHash` | Hash espacial para colisões, escapes e órbitas |
| `Closing` | Resumo dos conceitos |

## Renderizar

Só é preciso o Docker. A imagem ([`Dockerfile`](Dockerfile)) parte da oficial do Manim, que já traz LaTeX e FFmpeg.

```bash
presentation/render.sh        # 720p; use "l" (480p) para testar ou "h" (1080p) para apresentar
presentation\render.ps1       # Windows PowerShell
```

O resultado é `presentation/dist/orbithash.html`, um arquivo único com os vídeos embutidos que funciona sem internet. Abra no navegador: as setas avançam e voltam, e `F` deixa em tela cheia. Os vídeos intermediários ficam em `media/` e `slides/`; nada disso é versionado.

Para editar as cenas sem Docker, instale as versões de [`requirements.txt`](requirements.txt) (Python 3.11, FFmpeg e LaTeX) e rode `manim-slides render -ql scenes/presentation.py Opening` seguido de `manim-slides Opening`.

## Organização

- [`scenes/common.py`](scenes/common.py): paleta (as mesmas cores de workers da interface) e peças reutilizáveis.
- [`scenes/presentation.py`](scenes/presentation.py): uma classe `Slide` por cena; `next_slide()` marca as pausas.
