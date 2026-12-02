# Estrutura do repositório e build

## 1. Árvore de diretórios

```
orbithash/
├── .editorconfig                 # formatação e regras do ktlint
├── .gitattributes                # fim de linha LF (o gradlew também roda dentro de contêineres Linux)
├── .gitignore
├── CONTRIBUTING.md               # como contribuir: ambiente, commits, estilo e testes
├── LICENSE
├── README.md
├── settings.gradle.kts
├── build.gradle.kts              # só aplica a agregação de cobertura
├── gradle.properties
├── gradlew / gradlew.bat
├── gradle/
│   ├── libs.versions.toml        # fonte única de versões
│   └── wrapper/
├── build-logic/                  # convention plugins (included build)
│   └── src/main/kotlin/
│       ├── dev/orbithash/build/Catalog.kt
│       ├── orbithash.kotlin-base.gradle.kts
│       ├── orbithash.kotlin-library.gradle.kts
│       ├── orbithash.spring-service.gradle.kts
│       ├── orbithash.grpc-contracts.gradle.kts
│       └── orbithash.coverage-aggregation.gradle.kts
├── libs/
│   ├── shared-kernel/            # dev.orbithash.kernel   (ids, TimeSource, hashing)
│   ├── physics/                  # dev.orbithash.physics  (Vector2, GravityKernel, Leapfrog, SpatialHashGrid)
│   └── contracts/                # dev.orbithash.contracts.v1 (+ src/main/proto/orbithash/v1/*.proto)
├── services/
│   ├── coordinator/
│   │   ├── domain/               # Universe, HashRing, WorkerRegistry, FailureDetector, CommandSequencer
│   │   ├── application/          # RunTickUseCase, RegisterWorkerUseCase, LoadScenarioUseCase, portas
│   │   └── infrastructure/       # Spring Boot: gRPC (servidor e clientes), AMQP, TickLoop, configuração
│   ├── worker/
│   │   ├── application/          # ComputeForcesUseCase, ChaosSettings, RegistrationLoop
│   │   └── infrastructure/       # Spring Boot: servidor gRPC ForceCalculator, cliente WorkerRegistry
│   ├── scenario-service/
│   │   ├── domain/               # ScenarioCatalog, geradores de cenário, retenção de checkpoints
│   │   ├── application/          # casos de uso e portas de repositório
│   │   └── infrastructure/       # Spring Boot: gRPC, Spring Data JDBC, Flyway
│   ├── event-detector/
│   │   ├── domain/               # CollisionDetector, EscapeDetector, OrbitTracker
│   │   ├── application/          # AnalyzeFrameUseCase
│   │   └── infrastructure/       # Spring Boot: listener e publisher AMQP
│   └── gateway/
│       ├── application/          # RateLimiter, CommandValidator, FrameEncoder, StalenessMonitor
│       └── infrastructure/       # Spring Boot: WebSocket, REST, AMQP, clientes gRPC; serve a interface
├── web/                          # interface: React + TypeScript + Vite + Mantine, fora do Gradle
├── docker/
│   └── Dockerfile                # multi-stage: builder Gradle, estágio web (Node) e um alvo por serviço
├── docker-compose.yml
├── scripts/
│   ├── up.sh / up.ps1            # build das imagens e subida de tudo
│   ├── down.sh / down.ps1        # para tudo (com --reset, apaga os volumes)
│   ├── scale-workers.sh / .ps1   # muda a quantidade de workers sem recriar os demais serviços
│   ├── test.sh / test.ps1        # testes e cobertura (Gradle e interface), local ou em contêineres
│   ├── package-source.sh / .ps1  # zip do código-fonte versionado (git archive)
│   └── git-hooks/
│       └── commit-msg            # valida o formato das mensagens de commit
├── presentation/                 # apresentação animada (Manim + Manim Slides), renderizada em Docker
└── docs/                         # esta documentação
```

## 2. Módulos Gradle

| Caminho Gradle | Plugin de convenção | Depende de |
|----------------|---------------------|------------|
| `:libs:shared-kernel` | `orbithash.kotlin-library` | — |
| `:libs:physics` | `orbithash.kotlin-library` | `shared-kernel` (api) |
| `:libs:contracts` | `orbithash.grpc-contracts` | BOMs de gRPC e Protobuf |
| `:services:coordinator:domain` | `orbithash.kotlin-library` | `physics`, `shared-kernel` (api) |
| `:services:coordinator:application` | `orbithash.kotlin-library` | `coordinator:domain` (api), coroutines |
| `:services:coordinator:infrastructure` | `orbithash.spring-service` | `coordinator:application`, `contracts`, starters gRPC server e client, RabbitMQ |
| `:services:worker:application` | `orbithash.kotlin-library` | `physics`, `shared-kernel`, coroutines |
| `:services:worker:infrastructure` | `orbithash.spring-service` | `worker:application`, `contracts`, starters gRPC server e client |
| `:services:scenario-service:domain` | `orbithash.kotlin-library` | `physics`, `shared-kernel` |
| `:services:scenario-service:application` | `orbithash.kotlin-library` | `scenario-service:domain` |
| `:services:scenario-service:infrastructure` | `orbithash.spring-service` | `scenario-service:application`, `contracts`, gRPC server, Data JDBC, Flyway, PostgreSQL |
| `:services:event-detector:domain` | `orbithash.kotlin-library` | `physics`, `shared-kernel` |
| `:services:event-detector:application` | `orbithash.kotlin-library` | `event-detector:domain` |
| `:services:event-detector:infrastructure` | `orbithash.spring-service` | `event-detector:application`, `contracts`, RabbitMQ |
| `:services:gateway:application` | `orbithash.kotlin-library` | `shared-kernel` |
| `:services:gateway:infrastructure` | `orbithash.spring-service` | `gateway:application`, `contracts`, Web MVC, WebSocket, RabbitMQ, gRPC client, Jackson Kotlin |

O worker e o gateway não têm módulo `domain` próprio: a regra de negócio do worker é o `GravityKernel` (em `libs/physics`), e a do gateway é de aplicação (validação, limitação de taxa, codificação). **DDD não exige camadas vazias.**

**Pacotes base**: `dev.orbithash.kernel`, `dev.orbithash.physics`, `dev.orbithash.contracts.v1`, `dev.orbithash.coordinator.{domain|application|infrastructure}`, `dev.orbithash.worker.*`, `dev.orbithash.scenario.*`, `dev.orbithash.detector.*`, `dev.orbithash.gateway.*`.

## 3. Convention plugins (`build-logic/`)

Cada módulo aplica um único plugin de convenção e declara só as próprias dependências, sem números de versão:

| Plugin | O que configura |
|--------|-----------------|
| `orbithash.kotlin-base` | Kotlin JVM com toolchain 25, avisos como erros (`-Werror`), ktlint, Kover, JUnit 5 + MockK + `kotlin-test`, nome de artefato único por módulo e saída de testes resumida. |
| `orbithash.kotlin-library` | Módulos `domain` e `application`: Kotlin puro, **sem Spring** no classpath. |
| `orbithash.spring-service` | Módulos `infrastructure`: Spring Boot, plugin Kotlin Spring, BOMs e `bootJar` com nome fixo (`app.jar`) para o Dockerfile. |
| `orbithash.grpc-contracts` | `libs/contracts`: geração de código Java e Kotlin (stubs gRPC com corrotinas) a partir dos `.proto`; o código gerado fica fora do ktlint e do `-Werror`. |
| `orbithash.coverage-aggregation` | Projeto raiz: relatório agregado do Kover e verificação de **75% de linhas no mínimo** em `./gradlew check`. |

`Catalog.kt` dá acesso ao catálogo `libs` dentro dos convention plugins. Exemplo de módulo:

```kotlin
// services/coordinator/infrastructure/build.gradle.kts
plugins { id("orbithash.spring-service") }

dependencies {
    implementation(project(":services:coordinator:application"))
    implementation(project(":libs:contracts"))
    implementation(libs.spring.boot.starter.grpc.server)
    implementation(libs.spring.boot.starter.grpc.client)
    implementation(libs.spring.boot.starter.rabbitmq)
}
```

## 4. Configuração dos serviços

Cada serviço tem um `application.yml` em `services/<serviço>/infrastructure/src/main/resources/`. Endereços, credenciais e identificadores vêm de variáveis de ambiente com padrões para execução local (ver [implantação](implantacao.md#variáveis-de-ambiente)); valores ajustáveis do domínio ficam em classes `@ConfigurationProperties`.
