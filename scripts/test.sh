#!/usr/bin/env bash
# Roda a verificação completa do OrbitHash: no backend, compilação, ktlint, testes e cobertura mínima
# (Kover); na interface (web/), tipos, ESLint, testes e cobertura mínima (Vitest).
#
# Uso: scripts/test.sh
#   Se o `java` do PATH for o JDK 25, roda ./gradlew localmente (mais rápido).
#   Senão, roda o Gradle dentro do contêiner eclipse-temurin:25-jdk, com o usuário atual
#   (para os arquivos de build/ não ficarem com dono root) e o ~/.gradle-docker como cache.
#   O cache é separado do ~/.gradle porque o daemon do Gradle do host trava o ~/.gradle, e o
#   processo do contêiner (em outra rede) não consegue negociar essa trava com ele.
#   Do mesmo jeito, a interface usa o Node 24 do PATH ou o contêiner node:24-bookworm-slim, com o
#   ~/.npm-docker como cache. As dependências só são reinstaladas quando o package-lock.json muda.
#
# Exemplos:
#   scripts/test.sh
#   JAVA_HOME=~/.sdkman/candidates/java/25.0.5.1+2-tem PATH="$JAVA_HOME/bin:$PATH" scripts/test.sh
set -euo pipefail
cd "$(dirname "$0")/.."

readonly image="eclipse-temurin:25-jdk"
readonly node_image="node:24-bookworm-slim"
readonly tasks=(check koverHtmlReport)

if command -v java >/dev/null 2>&1 && java -version 2>&1 | head -n1 | grep -q 'version "25'; then
  ./gradlew "${tasks[@]}"
else
  echo "JDK 25 não encontrado no PATH; rodando o Gradle no contêiner $image." >&2
  mkdir -p "$HOME/.gradle-docker"
  docker run --rm \
    --user "$(id -u):$(id -g)" \
    -e GRADLE_USER_HOME=/gradle-home \
    -e HOME=/tmp \
    -v "$PWD:/workspace" \
    -v "$HOME/.gradle-docker:/gradle-home" \
    -w /workspace \
    "$image" ./gradlew --no-daemon "${tasks[@]}"
fi

# npm grava node_modules/.package-lock.json a cada instalação: mais novo que o lockfile = nada mudou.
readonly web_check='{ [ node_modules/.package-lock.json -nt package-lock.json ] || npm ci --no-audit --no-fund; } && npm run check'

if command -v node >/dev/null 2>&1 && node --version | grep -q '^v24\.'; then
  (cd web && sh -c "$web_check")
else
  echo "Node 24 não encontrado no PATH; rodando as verificações da interface no contêiner $node_image." >&2
  mkdir -p "$HOME/.npm-docker"
  docker run --rm \
    --user "$(id -u):$(id -g)" \
    -e HOME=/tmp \
    -e npm_config_cache=/npm-cache \
    -v "$PWD/web:/web" \
    -v "$HOME/.npm-docker:/npm-cache" \
    -w /web \
    "$node_image" sh -c "$web_check"
fi

echo "Relatório de cobertura: build/reports/kover/html/index.html"
echo "Cobertura da interface: web/coverage/index.html"
