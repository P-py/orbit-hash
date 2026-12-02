#!/usr/bin/env bash
# Gera um .zip com o código-fonte versionado do commit atual (HEAD).
#
# Só entram arquivos versionados: saídas de build, dependências baixadas e alterações ainda não
# commitadas ficam de fora.
#
# Uso: scripts/package-source.sh [arquivo.zip]   (padrão: orbithash-<commit>.zip)
#
# Exemplos:
#   scripts/package-source.sh
#   scripts/package-source.sh /tmp/orbithash.zip
set -euo pipefail
cd "$(dirname "$0")/.."

output="${1:-orbithash-$(git rev-parse --short HEAD).zip}"
git archive --format=zip --prefix=orbithash/ -o "$output" HEAD
echo "Gerado: $output"
