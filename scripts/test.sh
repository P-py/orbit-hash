#!/usr/bin/env bash
# Roda a verificação completa do OrbitHash: compilação, ktlint, testes e cobertura mínima (Kover).
#
# Uso: scripts/test.sh
#   Se o `java` do PATH for o JDK 25, roda ./gradlew localmente (mais rápido).
#   Senão, roda o Gradle dentro do contêiner eclipse-temurin:25-jdk, com o usuário atual
#   (para os arquivos de build/ não ficarem com dono root) e o ~/.gradle-docker como cache.
#   O cache é separado do ~/.gradle porque o daemon do Gradle do host trava o ~/.gradle, e o
#   processo do contêiner (em outra rede) não consegue negociar essa trava com ele.
#
# Exemplos:
#   scripts/test.sh
#   JAVA_HOME=~/.sdkman/candidates/java/25.0.5.1+2-tem PATH="$JAVA_HOME/bin:$PATH" scripts/test.sh
set -euo pipefail
cd "$(dirname "$0")/.."

readonly image="eclipse-temurin:25-jdk"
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

echo "Relatório de cobertura: build/reports/kover/html/index.html"
