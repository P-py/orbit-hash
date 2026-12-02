#!/usr/bin/env bash
# Muda a quantidade de workers com o OrbitHash rodando, sem recriar os demais contêineres.
#
# Uso: scripts/scale-workers.sh numero_de_workers
#
# Exemplo:
#   scripts/scale-workers.sh 3
set -euo pipefail
cd "$(dirname "$0")/.."

if [[ $# -ne 1 || ! "$1" =~ ^[0-9]+$ ]]; then
  echo "Uso: scripts/scale-workers.sh numero_de_workers" >&2
  exit 1
fi

docker compose up -d --no-recreate --scale worker="$1" worker
echo "Workers em execução: $1"
