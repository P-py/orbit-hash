#!/usr/bin/env bash
# Compila as imagens e sobe o OrbitHash.
#
# Uso: scripts/up.sh [numero_de_workers]   (padrão: 2)
#
# Exemplo:
#   scripts/up.sh 4
set -euo pipefail
cd "$(dirname "$0")/.."
git config core.hooksPath scripts/git-hooks 2>/dev/null || true

workers="${1:-2}"
docker compose up -d --build --scale worker="$workers"

echo
echo "OrbitHash no ar com $workers workers:"
echo "  Interface (gateway 1): http://localhost:8080"
echo "  Interface (gateway 2): http://localhost:8081"
echo "  RabbitMQ:              http://localhost:15672  (orbithash / orbithash)"
