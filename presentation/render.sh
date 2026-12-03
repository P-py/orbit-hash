#!/usr/bin/env bash
# Renderiza a apresentação no Docker e gera um HTML navegável pelo teclado, sem dependências externas.
#
# Uso: presentation/render.sh [qualidade]   (l = 480p, m = 720p, h = 1080p; padrão: m)
#
# Exemplos:
#   presentation/render.sh
#   presentation/render.sh h
#
# Resultado: presentation/dist/orbithash.html (abra no navegador; setas avançam e voltam).
set -euo pipefail
cd "$(dirname "$0")"

quality="${1:-m}"
scenes=(Opening Architecture ConsistentHashing TickBarrier Failures CommandOrder SpatialHash Closing)
image=orbithash/presentation:local

docker build -q -t "$image" . > /dev/null
run() {
  docker run --rm --user "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD:/work" -w /work "$image" "$@"
}
run manim-slides render "-q$quality" scenes/presentation.py "${scenes[@]}"
mkdir -p dist
run manim-slides convert --to html --one-file --offline "${scenes[@]}" dist/orbithash.html
echo "Gerado: presentation/dist/orbithash.html"
