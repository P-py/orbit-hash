# Dependências e versões

> A fonte única de versões do build é [`gradle/libs.versions.toml`](../gradle/libs.versions.toml). Nenhum arquivo `build.gradle.kts` pode conter número de versão. A única exceção é a interface web: as versões dela ficam em `web/package.json` (versões exatas) e `web/package-lock.json` (seção 2.7).

## 1. Plataforma e ferramentas

| Recurso | Versão | Papel |
|---------|--------|-------|
| Java (Eclipse Temurin) | **25** (LTS) | Runtime de todos os serviços (imagens `eclipse-temurin:25-jdk` no build e `eclipse-temurin:25-jre` na execução) |
| Kotlin | **2.4.21** | Linguagem de todos os serviços e bibliotecas |
| Gradle (wrapper) | **9.9.2** | Build multi-módulo com convention plugins e catálogo de versões |
| Spring Boot | **4.2.0** | Framework dos serviços (lançado em 19/11/2026). Desde a 4.1 inclui autoconfiguração de gRPC (`spring-boot-starter-grpc-server` / `-client`) |
| Docker Engine + Docker Compose v2 | Docker Desktop recente (WSL 2 no Windows) | Execução e deploy local |
| Git | 2.40 ou mais recente | Controle de versão (fluxo com rebase) |
| Navegador | Chrome, Edge ou Firefox atual | Interface web |
| Node.js (com npm) | **24** (LTS) | Build e testes da interface web (imagem `node:24-bookworm-slim` no Dockerfile e no `scripts/test.sh` quando não há Node 24 local) |

## 2. Bibliotecas

### 2.1 Comunicação

| Biblioteca | Versão | Uso |
|------------|--------|-----|
| gRPC Java (`io.grpc:grpc-bom`) | **1.84.1** | Runtime gRPC (Netty, stubs, protobuf) |
| gRPC Kotlin (`io.grpc:grpc-kotlin-stub`, `protoc-gen-grpc-kotlin`) | **1.5.0** | Stubs com corrotinas (`suspend` e `Flow`) |
| Protocol Buffers (`com.google.protobuf:protobuf-bom`, `protoc`) | **4.36.2** | Serialização e geração de código (Java + Kotlin DSL) |
| Spring Boot gRPC (`spring-boot-starter-grpc-server` / `-client`) | gerenciada pelo Spring Boot 4.2.0 | Servidor gRPC autoconfigurado (registra beans `BindableService`) e fábrica de canais |
| Spring AMQP para RabbitMQ (`spring-boot-starter-rabbitmq`) | gerenciada pelo Spring Boot 4.2.0 | Cliente RabbitMQ (AMQP 0-9-1), `RabbitTemplate`, `@RabbitListener`, `Declarables` |
| Spring WebMVC + WebSocket (`spring-boot-starter-webmvc`, `spring-boot-starter-websocket`) | gerenciadas pelo Spring Boot 4.2.0 | REST e WebSocket do gateway |
| Jackson 3 + módulo Kotlin (`tools.jackson.module:jackson-module-kotlin`) | gerenciada pelo Spring Boot 4.2.0 | JSON do gateway |

### 2.2 Persistência

| Biblioteca | Versão | Uso |
|------------|--------|-----|
| Spring Data JDBC (`spring-boot-starter-data-jdbc`) | gerenciada pelo Spring Boot 4.2.0 | Repositórios do scenario-service |
| Flyway (`spring-boot-starter-flyway` + `flyway-database-postgresql`) | gerenciada pelo Spring Boot 4.2.0 | Migrações do esquema |
| Driver PostgreSQL (`org.postgresql:postgresql`) | gerenciada pelo Spring Boot 4.2.0 | JDBC |

### 2.3 Linguagem e concorrência

| Biblioteca | Versão | Uso |
|------------|--------|-----|
| kotlinx-coroutines-core | gerenciada pelo Spring Boot 4.2.0 | Laço de ticks, barreira (`async`/`awaitAll`), clientes gRPC |
| kotlin-reflect | igual ao Kotlin | Exigida pelo Spring com Kotlin |

### 2.4 Qualidade e testes

| Biblioteca / plugin | Versão | Uso |
|---------------------|--------|-----|
| JUnit Jupiter + JUnit Platform Launcher | gerenciadas pelo Spring Boot 4.2.0 | Motor de testes |
| kotlin-test-junit5 | igual ao Kotlin | Asserções idiomáticas (`assertEquals`, `assertFailsWith`) |
| MockK | **1.14.12** | Dublês de teste (inclusive `coEvery` para funções `suspend`) |
| kotlinx-coroutines-test | gerenciada pelo Spring Boot 4.2.0 | `runTest` e tempo virtual |
| Kover (`org.jetbrains.kotlinx.kover`) | **0.9.9** | Cobertura de código e verificação do mínimo de 75% |
| ktlint Gradle (`org.jlleitschuh.gradle.ktlint`) | **14.2.0** | Estilo e formatação (padrão oficial do Kotlin) |

> **detekt foi deixado de fora de propósito**: a linha 2.x, a única compatível com Kotlin 2.4, ainda está em versão alfa. Se uma versão estável for lançada, pode ser acrescentada como melhoria.

### 2.5 Plugins de build

| Plugin | Versão |
|--------|--------|
| `org.jetbrains.kotlin.jvm` e `org.jetbrains.kotlin.plugin.spring` | 2.4.21 (igual ao Kotlin) |
| `org.springframework.boot` | 4.2.0 |
| `com.google.protobuf` | **0.10.0** |
| `org.jetbrains.kotlinx.kover` | 0.9.9 |
| `org.jlleitschuh.gradle.ktlint` | 14.2.0 |

### 2.6 Infraestrutura (imagens Docker)

| Imagem | Tag | Uso |
|--------|-----|-----|
| `postgres` | `18-alpine` | Banco do scenario-service |
| `rabbitmq` | `4-management-alpine` | Broker AMQP com painel de administração |
| `eclipse-temurin` | `25-jdk` (build) / `25-jre` (execução) | Base dos contêineres dos serviços |
| `node` | `24-bookworm-slim` | Estágio de build da interface web (resultado copiado para a imagem do gateway) |

### 2.7 Interface web (`web/package.json`)

Versões exatas (sem `^` nem `~`); o `package-lock.json` versionado fixa as dependências transitivas e o `npm ci` o respeita.

| Pacote | Versão | Uso |
|--------|--------|-----|
| `react`, `react-dom` | 19.3.1 | Componentes da interface |
| `@mantine/core`, `hooks`, `modals`, `notifications`, `spotlight` | 9.8.3 | Componentes prontos (layout, formulários, janelas de confirmação, avisos, busca) e tema escuro |
| `@tabler/icons-react` | 3.55.0 | Ícones |
| `zustand` | 5.1.0 | Estado da interface, com preferências guardadas no `localStorage` |
| `typescript` | 6.0.3 | Tipagem estrita |
| `vite` | 8.4.1 | Servidor de desenvolvimento e build de produção |
| `@vitejs/plugin-react` | 6.3.1 | JSX e recarga instantânea no Vite |
| `vitest`, `@vitest/coverage-v8` | 5.1.2 | Testes unitários de `src/lib` e cobertura |
| `eslint` | 10.16.0 | Lint |
| `@eslint/js` | 10.0.1 | Regras recomendadas de JavaScript |
| `typescript-eslint` | 8.74.0 | Regras de TypeScript |
| `eslint-plugin-react-hooks` | 7.1.1 | Regras dos hooks do React |
| `eslint-plugin-react-refresh` | 0.5.8 | Garante que arquivos de componente só exportam componentes |
| `globals` | 17.15.0 | Globais do navegador para o ESLint |
| `postcss`, `postcss-preset-mantine` | 8.5.34, 1.18.0 | CSS do Mantine |
| `@types/react`, `@types/react-dom`, `@types/node` | 19.3.3, 19.3.0, 24.19.4 | Tipos |

## 3. Catálogo de versões

As versões do build ficam em [`gradle/libs.versions.toml`](../gradle/libs.versions.toml). Bibliotecas **sem** `version.ref` têm a versão gerenciada pelos BOMs (`spring-boot-bom`, `grpc-bom`, `protobuf-bom`), importados como `platform(...)` pelos convention plugins. Nenhum `build.gradle.kts` declara número de versão.

## 4. Verificação de compatibilidade

Ao atualizar versões:

1. `./gradlew --version` deve mostrar o Gradle do wrapper e a JVM 25.
2. `./gradlew check` deve passar.
3. `./gradlew :libs:contracts:dependencies --configuration runtimeClasspath` deve mostrar **uma única** versão de `io.grpc:*` e de `com.google.protobuf:*`. Como os BOMs do Spring Boot gerenciam Kotlin, gRPC e Protobuf, o catálogo deve declarar as mesmas versões que eles.

Os ajustes de versão já feitos estão em [decisoes.md](decisoes.md#ajustes-de-versão).
