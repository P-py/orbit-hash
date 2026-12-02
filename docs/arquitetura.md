# Arquitetura

O nome junta as duas ideias centrais do projeto:

- **Orbit**: o sistema é um simulador gravitacional de N corpos (estrelas, planetas, asteroides, buracos negros) em que os usuários criam e empurram corpos e observam órbitas se formarem.
- **Hash**: duas técnicas de hashing são peças centrais da solução:
  1. **Hash consistente** (*consistent hashing*): decide qual processo (worker) calcula a gravidade de cada corpo. Quando um worker entra ou sai, só uma pequena fração dos corpos troca de dono.
  2. **Hash espacial** (*spatial hashing*): divide o espaço em células para detectar colisões sem comparar todos os pares de corpos.

O "Hash" do nome se refere a essas duas técnicas, e não a criptografia.

## Resumo

O OrbitHash simula a gravitação entre centenas ou milhares de corpos celestes em tempo real. O cálculo de cada passo da simulação (um *tick*) é **dividido entre vários processos workers**. Um **coordenador** é a fonte da verdade do universo: ele distribui o trabalho, espera todos os workers responderem (barreira de sincronização), integra o movimento e difunde o novo estado.

Vários usuários, em navegadores diferentes e conectados a **gateways diferentes**, interagem com **o mesmo universo** ao mesmo tempo. Eles criam planetas, lançam asteroides com o mouse e colocam buracos negros. Os comandos chegam ao coordenador por uma **fila de mensagens** que garante uma ordem única para todos.

O projeto foi desenhado para **tornar visíveis conceitos de sistemas distribuídos**. Cada corpo pode ser colorido pelo worker que o calcula. Um worker pode ser derrubado ao vivo, e seus corpos são redistribuídos. Um worker pode ser atrasado de propósito, e o universo inteiro fica mais lento. O coordenador pode ser derrubado e voltar do último checkpoint.

## Módulos da solução

A solução tem **5 serviços de aplicação** (um deles escalável horizontalmente), **2 serviços de infraestrutura** e **3 bibliotecas compartilhadas**. Na configuração padrão do Docker Compose rodam: 2 gateways + 1 coordenador + N workers (padrão 2) + 1 scenario-service + 1 event-detector + PostgreSQL + RabbitMQ.

### Serviços de aplicação

| Módulo | Responsabilidade | Comunicação |
|--------|------------------|-------------|
| **coordinator** | Fonte da verdade do universo. Laço de ticks, anel de hash consistente, registro de workers, detector de falhas, ordenação dos comandos e checkpoints. | gRPC (servidor: controle e registro de workers; cliente: workers e scenario-service), AMQP (consome comandos; publica estado e eventos) |
| **worker** (×N) | Calcula a aceleração gravitacional da fatia de corpos que o anel lhe atribui. Sem estado entre ticks. Suporta injeção de falhas (atraso artificial e queda). | gRPC (servidor: cálculo; cliente: registro e heartbeat no coordenador) |
| **scenario-service** | Catálogo de cenários gerados proceduralmente (Sistema Solar, galáxias em colisão, figura-oito etc.), armazenamento de checkpoints no PostgreSQL. | gRPC (servidor), PostgreSQL |
| **event-detector** | Observa o fluxo de estados e detecta fenômenos: colisões (via hash espacial), corpos escapando do sistema e órbitas completadas. Publica eventos. | AMQP (consome estado; publica eventos) |
| **gateway** (×2) | Serve a interface web, mantém as conexões WebSocket dos usuários, publica os comandos na fila, repassa estado e eventos aos navegadores e expõe uma API REST de controle. | HTTP/WebSocket (navegador), AMQP, gRPC (cliente do coordenador e do scenario-service) |

### Serviços de infraestrutura

| Módulo | Papel |
|--------|-------|
| **RabbitMQ** | Broker AMQP: fila de comandos, difusão (fanout) do estado, tópico de eventos, fila de mensagens mortas. O painel de administração fica na porta 15672. |
| **PostgreSQL** | Persistência do scenario-service: checkpoints do universo. |

### Bibliotecas compartilhadas

| Biblioteca | Conteúdo |
|------------|----------|
| **contracts** | Arquivos `.proto` (gRPC e mensagens AMQP) e o código gerado. |
| **physics** | Núcleo da física em Kotlin puro: vetores, corpos, gravidade com amortecimento, integrador leapfrog, energia e momento, grade de hash espacial. |
| **shared-kernel** | Tipos de domínio compartilhados (identificadores, tick, relógio abstrato) e utilitários de hashing. |

## Diagrama geral

```mermaid
flowchart LR
    subgraph Navegadores
        B1[Usuário A]
        B2[Usuário B]
    end

    subgraph Borda
        G1[gateway-1 :8080]
        G2[gateway-2 :8081]
    end

    subgraph Núcleo
        C[coordinator<br/>gRPC :9090]
        W1[worker #1<br/>gRPC :9095]
        W2[worker #2<br/>gRPC :9095]
        WN[worker #N]
        S[scenario-service<br/>gRPC :9091]
        E[event-detector]
    end

    subgraph Infra
        MQ[(RabbitMQ<br/>:5672 / :15672)]
        PG[(PostgreSQL<br/>:5432)]
    end

    B1 <-- WebSocket + REST --> G1
    B2 <-- WebSocket + REST --> G2

    G1 -- "AMQP: comandos" --> MQ
    G2 -- "AMQP: comandos" --> MQ
    MQ -- "AMQP: comandos (fila única)" --> C
    C -- "AMQP: estado (fanout)" --> MQ
    C -- "AMQP: eventos (topic)" --> MQ
    MQ -- "estado + eventos" --> G1
    MQ -- "estado + eventos" --> G2
    MQ -- "estado" --> E
    E -- "AMQP: eventos" --> MQ

    G1 -- "gRPC: controle" --> C
    G2 -- "gRPC: controle" --> C
    G1 -- "gRPC: cenários" --> S

    C -- "gRPC: ComputeForces (barreira)" --> W1
    C -- "gRPC" --> W2
    C -- "gRPC" --> WN
    W1 -- "gRPC: Register/Heartbeat" --> C
    W2 -- "gRPC" --> C
    WN -- "gRPC" --> C

    C -- "gRPC: cenários, checkpoints" --> S
    S --> PG
```

## Por que gRPC aqui e mensageria ali

| Caminho | Tecnologia | Motivo |
|---------|-----------|--------|
| Coordenador → workers (`ComputeForces`) | **gRPC unário** com prazo (*deadline*) | Caminho síncrono e sensível à latência. O coordenador precisa da resposta de todos para fechar o tick. Contrato forte e serialização binária eficiente. |
| Workers → coordenador (`Register`, `Heartbeat`) | **gRPC** | Pertencimento ao cluster exige resposta imediata (aceito ou não, intervalo de heartbeat). |
| Gateway → coordenador (pausar, cenário, falhas) | **gRPC** | Comandos de controle com resposta (status do universo). |
| Coordenador → scenario-service | **gRPC** | Consultas e gravações com resposta (cenário gerado, checkpoint salvo). |
| Navegador → coordenador (criar corpo, empurrar) | **AMQP** (fila única) | Desacoplamento temporal: os comandos esperam se o coordenador estiver fora. A fila única impõe **uma ordem total** aos comandos de todos os gateways. |
| Coordenador → gateways e event-detector (estado) | **AMQP fanout** | Um produtor, vários consumidores independentes. Filas de tamanho limitado descartam quadros antigos (backpressure). |
| Eventos (colisão, worker caiu…) | **AMQP topic** | Publicação e assinatura por categoria (`universe.*`, `cluster.*`, `metrics.*`). |

## Contextos delimitados (DDD)

```mermaid
flowchart TB
    subgraph Simulação["Contexto: Simulação (coordinator)"]
        U[Agregado Universe]
        HR[HashRing]
        WR[WorkerRegistry + FailureDetector]
        CS[CommandSequencer]
    end
    subgraph Cálculo["Contexto: Cálculo (worker)"]
        FC[ForceCalculation]
    end
    subgraph Catálogo["Contexto: Catálogo e Persistência (scenario-service)"]
        SC[Scenario + geradores]
        CP[Checkpoint]
    end
    subgraph Observação["Contexto: Observação (event-detector)"]
        CD[CollisionDetector]
        ED[EscapeDetector]
        OT[OrbitTracker]
    end
    subgraph Interação["Contexto: Interação (gateway)"]
        SR[SessionRegistry]
        RL[RateLimiter]
        CV[CommandValidator]
    end
    Física[[Kernel compartilhado: physics + shared-kernel]]
    Simulação --> Física
    Cálculo --> Física
    Catálogo --> Física
    Observação --> Física
```

- **Linguagem ubíqua** (usar estes termos no código, em inglês, e nos comentários, em português):
  `Universe` (universo), `Body` (corpo), `Tick` (passo), `Worker`, `HashRing` (anel), `VirtualNode` (nó virtual), `Partition` (partição), `Checkpoint`, `Scenario` (cenário), `UserCommand` (comando de usuário), `Rebalance` (rebalanceamento), `Straggler` (worker lento), `Barrier` (barreira).
- **Kernel compartilhado** (`libs/physics`, `libs/shared-kernel`): código de domínio puro reutilizado por todos os contextos. Não pode depender de Spring, gRPC nem AMQP.
- **Camada anticorrupção**: a tradução entre mensagens protobuf e objetos de domínio fica **sempre** na camada de infraestrutura (classes `*Mapper`). O domínio nunca enxerga tipos gerados pelo protobuf.

## Camadas e regra de dependência (arquitetura hexagonal)

```
infrastructure  ──►  application  ──►  domain  ──►  libs/physics, libs/shared-kernel
     │                     │
     └── Spring, gRPC,     └── casos de uso e portas (interfaces)
         AMQP, JDBC            sem Spring (só kotlinx-coroutines)
```

| Camada | Pode depender de | Não pode depender de | Conteúdo |
|--------|------------------|----------------------|----------|
| `domain` | `libs/physics`, `libs/shared-kernel`, stdlib do Kotlin | Spring, gRPC, protobuf, AMQP, JDBC, coroutines | Entidades, objetos de valor, agregados, serviços de domínio, eventos de domínio, erros selados |
| `application` | `domain`, `kotlinx-coroutines-core` | Spring, gRPC, protobuf, AMQP, JDBC | Casos de uso (`*UseCase`), portas de saída (`*Port`), DTOs de aplicação |
| `infrastructure` | tudo acima + Spring Boot, gRPC, AMQP, JDBC, `libs/contracts` | — | Adaptadores (servidores e clientes gRPC, listeners e publishers AMQP, repositórios JDBC), mappers, configuração, classe `main` |

A regra é imposta **pela estrutura dos módulos Gradle**: os módulos `domain` e `application` usam o convention plugin `orbithash.kotlin-library`, que não coloca Spring no classpath. Uma importação proibida não compila.

## Fluxos principais

### Fluxo 1 — Tick da simulação

```mermaid
sequenceDiagram
    autonumber
    participant L as TickLoop (coordinator infra)
    participant UC as RunTickUseCase
    participant U as Universe (domínio)
    participant R as HashRing
    participant P as ForceComputationPort
    participant W as Workers (gRPC)
    participant PUB as StatePublisherPort

    L->>UC: execute()
    UC->>U: applyCommands(fila drenada, em ordem)
    UC->>U: halfKickAndDrift()  (v += a·dt/2; x += v·dt)
    UC->>R: plan(bodyIds) → Map<WorkerId, List<índice>>
    UC->>P: compute(plan, posições, massas, params)
    P->>W: ComputeForces em paralelo (prazo 1 s)
    W-->>P: acelerações + tempo de cálculo
    alt algum worker falhou
        P-->>UC: PartialResult(falhas)
        UC->>R: remove(workers falhos) → Rebalance
        UC->>P: recompute(partições órfãs)  (até 2 tentativas)
    end
    UC->>U: finalKick(acelerações)  (v += a·dt/2)
    UC->>PUB: publicar estado (limitado a 20 Hz), métricas e eventos
    UC-->>L: TickReport(duração, cálculo por worker, overhead)
```

### Fluxo 2 — Comando do usuário

```mermaid
sequenceDiagram
    participant N as Navegador
    participant G as gateway
    participant MQ as RabbitMQ
    participant C as coordinator
    N->>G: WS {"type":"spawn", ...}
    G->>G: valida + RateLimiter (1 comando a cada 250 ms por sessão)
    G->>MQ: publish orbithash.commands (protobuf UserCommand)
    MQ->>C: entrega (fila orbithash.commands.coordinator)
    C->>C: CommandSequencer: armazena com seq crescente
    Note over C: no início do próximo tick os comandos são aplicados em ordem de seq
    C->>MQ: evento universe.command-applied (seq, tick, autor)
    MQ->>G: evento
    G->>N: WS {"type":"event", ...}
```

### Fluxo 3 — Falha de worker

1. Um worker cai (via `InjectFault(crash)` ou `docker compose kill`).
2. **Detecção rápida**: no tick seguinte, a chamada `ComputeForces` falha (conexão recusada ou prazo estourado). O `ForceComputationPort` devolve as partições órfãs.
3. **Detecção lenta** (se o worker cair entre ticks ou com a simulação pausada): sem heartbeat por 3 s, o `FailureDetector` o declara morto.
4. O `HashRing` remove os 128 nós virtuais do worker. Só os corpos dele trocam de dono.
5. O coordenador publica `cluster.worker-left` e `cluster.rebalanced` (com corpos movidos, total e quanto teria mudado com `hash % N`).
6. As partições órfãs são recalculadas no mesmo tick pelos workers restantes.
7. Se não sobrar nenhum worker, o universo entra em `WAITING_FOR_WORKERS` e para de avançar.

### Fluxo 4 — Queda e recuperação do coordenador

1. `docker compose kill coordinator`.
2. Os gateways percebem a falta de quadros de estado por mais de 2 s e mostram "coordenador indisponível". Comandos continuam sendo aceitos e se acumulam na fila durável.
3. `docker compose start coordinator`: ele chama `CheckpointStore.LoadLatest` e retoma do último tick salvo (no máximo 100 ticks perdidos).
4. Os workers recebem `known=false` no heartbeat e se registram de novo; o anel é reconstruído.
5. O coordenador publica `universe.restored` (tick restaurado, ticks perdidos) e consome os comandos acumulados na fila.

## Concorrência no coordenador

- O laço de ticks roda numa **única corrotina** (`TickLoop`). O agregado `Universe` **só é alterado por ela**, então não precisa de travas.
- O listener AMQP de comandos roda em outra thread e só **enfileira** no `CommandSequencer`, uma estrutura thread-safe (`ConcurrentLinkedQueue` envolta por um contador atômico). O laço drena a fila no início de cada tick.
- As chamadas gRPC aos workers são feitas em paralelo com `coroutineScope { async { } }` e `awaitAll()`. Isso é a barreira.
- O `WorkerRegistry` é alterado pelo servidor gRPC (registro e heartbeat) e lido pelo laço. Ele usa estrutura imutável trocada atomicamente (`AtomicReference<Map<...>>`).

## Funcionamento

1. **Inicialização.** O coordenador carrega o último checkpoint do scenario-service ou, se não houver, o cenário padrão (Sistema Solar). Os workers sobem e se registram no coordenador via gRPC, depois enviam heartbeats a cada segundo.
2. **Distribuição.** Cada worker ocupa 128 posições (nós virtuais) num anel de hash. Cada corpo é atribuído ao primeiro nó virtual no sentido horário a partir do hash do seu identificador.
3. **Tick.** Em cada passo, o coordenador aplica os comandos pendentes na ordem em que chegaram da fila, faz a primeira metade do passo do integrador, envia a cada worker (gRPC, em paralelo) as posições de todos os corpos e a lista dos corpos sob responsabilidade dele, espera todas as respostas (barreira) e completa o passo do integrador.
4. **Falhas.** Se um worker não responde dentro do prazo ou para de enviar heartbeats, ele sai do anel. Só os corpos dele mudam de dono, e o tick é refeito com os workers restantes.
5. **Difusão.** O coordenador publica o estado (até 20 vezes por segundo) num exchange *fanout*. Cada gateway e o event-detector têm sua própria fila e recebem uma cópia. As filas de estado guardam só os quadros mais recentes e descartam os antigos.
6. **Interação.** O navegador envia comandos ao gateway por WebSocket. O gateway valida, limita a taxa por usuário e publica na fila de comandos. Mesmo que o coordenador esteja fora do ar, os comandos esperam na fila.
7. **Eventos.** O event-detector e o coordenador publicam eventos (colisão, escape, worker entrou ou saiu, rebalanceamento, checkpoint) num exchange de tópicos. Os gateways repassam os eventos à interface.
8. **Persistência.** A cada 100 ticks o coordenador salva um checkpoint. Se o coordenador cair, ao voltar ele retoma do último checkpoint.

## Conceitos de sistemas distribuídos demonstrados

| O que se vê na tela | Conceito |
|---------------------|----------|
| Corpos coloridos pelo worker que os calcula; anel de hash desenhado | Particionamento de dados com hash consistente e nós virtuais |
| Ao adicionar um worker, só cerca de 1/N dos corpos muda de cor; a tela mostra quanto mudaria com `hash % N` | Rebalanceamento mínimo vs. hash por módulo |
| Um worker atrasado de propósito deixa o universo inteiro lento | Barreira de sincronização e o problema do processo mais lento (*straggler*) |
| Derrubar um worker: os corpos dele são redistribuídos e a simulação continua | Detecção de falhas (heartbeat e prazo das chamadas), tolerância a falhas |
| Derrubar o coordenador: o universo pausa e volta do último checkpoint | Checkpoint e recuperação; ponto único de falha |
| Comandos enviados com o coordenador fora do ar são aplicados quando ele volta | Desacoplamento temporal via mensageria |
| Dois usuários empurram o mesmo asteroide ao mesmo tempo: todos veem o mesmo resultado | Ordenação total de eventos com fila única (sequenciador) |
| Dois navegadores em gateways diferentes veem o mesmo universo | Difusão via fanout; replicação de leitura |
| O quadro exibido é sempre o mais recente; quadros velhos são descartados | Controle de vazão (backpressure) com filas de tamanho limitado |
| Gráfico de ticks por segundo ao escalar os workers; com poucos corpos, distribuir piora | Speedup, Lei de Amdahl, granularidade e custo de comunicação |
| Hash espacial para colisões | Algoritmo de vizinhança local, O(N) em vez de O(N²) |

## Escopo e limitações

### Dentro do escopo
- Simulação 2D com gravidade direta O(N²), integrador leapfrog (KDK) e amortecimento (*softening*).
- 5 serviços Kotlin/Spring Boot, gRPC e RabbitMQ, PostgreSQL, Docker Compose.
- Interface web em React + TypeScript + Vite, com o universo desenhado em Canvas 2D.
- Injeção de falhas pela interface (atraso e queda de worker).
- Detecção de colisões, escapes e órbitas completadas.
- Testes unitários de lógica com cobertura mínima de 75%.

### Fora do escopo
- Autenticação de usuários (o usuário só escolhe um apelido).
- 3D, algoritmo Barnes-Hut, fusão física de corpos em colisões.
- Alta disponibilidade do coordenador (eleição de líder).
- Testes de integração, ponta a ponta e com Testcontainers: a política de testes do projeto é só de testes unitários de lógica (ver [CONTRIBUTING.md](../CONTRIBUTING.md)).
- Implantação em Kubernetes ou nuvem.

As decisões de projeto e as alternativas consideradas estão em [decisoes.md](decisoes.md).
