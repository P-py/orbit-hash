#!/usr/bin/env bash
# Para o OrbitHash. Os dados (volumes) são mantidos, a menos que se passe --reset.
#
# Uso: scripts/down.sh [--reset]
#
# Exemplos:
#   scripts/down.sh
#   scripts/down.sh --reset
set -euo pipefail
cd "$(dirname "$0")/.."

if [[ "${1:-}" == "--reset" ]]; then
  docker compose down --volumes
else
  docker compose down
fi
