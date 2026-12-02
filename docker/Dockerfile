# syntax=docker/dockerfile:1.7

# Estágio 1: compila todos os serviços de uma vez; o BuildKit reaproveita este estágio em todos os alvos.
FROM eclipse-temurin:25-jdk AS builder
WORKDIR /workspace
# O DNS do Docker Desktop no WSL falha de vez em quando sob a carga de downloads do Gradle. A JVM guarda
# a primeira resolução de cada repositório pelo build todo e não guarda as falhas; o Gradle tenta de novo
# cada download várias vezes.
ENV JAVA_TOOL_OPTIONS="-Dsun.net.inetaddr.ttl=-1 -Dsun.net.inetaddr.negative.ttl=0"
COPY gradlew gradle.properties settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
COPY build-logic ./build-logic
COPY libs ./libs
COPY services ./services
# Os testes rodam em scripts/test (antes de cada commit); aqui só empacotamos.
RUN --mount=type=cache,target=/root/.gradle \
    chmod +x gradlew && ./gradlew --no-daemon bootJar \
      -Dorg.gradle.internal.repository.max.retries=10 -Dorg.gradle.internal.repository.initial.backoff=1000

# Interface web (React + Vite): compilada aqui e copiada para a imagem do gateway. O cache do npm e as
# novas tentativas de download seguem o mesmo motivo do JAVA_TOOL_OPTIONS acima (DNS instável no WSL).
FROM node:24-bookworm-slim AS web
WORKDIR /web
COPY web/package.json web/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm \
    npm ci --no-audit --no-fund --fetch-retries=5 --fetch-retry-mintimeout=2000
COPY web ./
RUN npm run build

# Imagem de execução (só JRE), compartilhada pelos alvos abaixo.
FROM eclipse-temurin:25-jre AS runtime
RUN groupadd --system orbithash && useradd --system --gid orbithash orbithash
WORKDIR /app
USER orbithash
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

# Um alvo por serviço: cada um copia apenas o seu app.jar do estágio builder.
FROM runtime AS coordinator
COPY --from=builder /workspace/services/coordinator/infrastructure/build/libs/app.jar /app/app.jar
EXPOSE 9090

FROM runtime AS worker
COPY --from=builder /workspace/services/worker/infrastructure/build/libs/app.jar /app/app.jar
EXPOSE 9095

FROM runtime AS scenario-service
COPY --from=builder /workspace/services/scenario-service/infrastructure/build/libs/app.jar /app/app.jar
EXPOSE 9091

FROM runtime AS event-detector
COPY --from=builder /workspace/services/event-detector/infrastructure/build/libs/app.jar /app/app.jar

FROM runtime AS gateway
COPY --from=builder /workspace/services/gateway/infrastructure/build/libs/app.jar /app/app.jar
COPY --from=web /web/dist /app/static
ENV ORBITHASH_WEB_LOCATION=file:/app/static/
EXPOSE 8080
