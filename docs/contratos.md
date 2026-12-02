# Contratos

Todos os contratos entre serviços ficam em [`libs/contracts/src/main/proto/orbithash/v1/`](../libs/contracts/src/main/proto/orbithash/v1/). O **mesmo** conjunto de arquivos `.proto` define as APIs gRPC e o formato das mensagens AMQP (serializadas em protobuf binário). Os arquivos `.proto` são a referência: este documento resume o que cada um define e descreve o que não está neles (topologia do RabbitMQ e API do gateway).

Regras gerais:
- `syntax = "proto3"`, `package orbithash.v1`, `option java_multiple_files = true`, `option java_package = "dev.orbithash.contracts.v1"`.
- Campos novos só podem ser **acrescentados** com números novos. Números e nomes removidos ficam `reserved` (por exemplo, os do modo benchmark, decisão [D70](decisoes.md)).
- Enums começam com `*_UNSPECIFIED = 0`.
- Comentários dos `.proto` em português.

## 1. [`common.proto`](../libs/contracts/src/main/proto/orbithash/v1/common.proto)

Tipos compartilhados: `Vec2`, `BodyKind` (estrela, planeta, lua, asteroide, buraco negro), `Body`, `PhysicsParams` (G, dt, amortecimento, raio de escape), `UniverseSnapshot` (estado completo, usado em checkpoints e na geração de cenários), `RunState` (`RUNNING`, `PAUSED`, `WAITING_FOR_WORKERS`), `WorkerStatus`, `WorkerView`, `RingPoint` e `ClusterView` (workers e anel de hash para a interface).

## 2. [`worker.proto`](../libs/contracts/src/main/proto/orbithash/v1/worker.proto): serviço dos workers

| Serviço | Rpc | Uso |
|---------|-----|-----|
| `ForceCalculator` | `ComputeForces` | O coordenador envia as posições e massas de todos os corpos e os índices da fatia do worker; recebe as acelerações dessa fatia, na mesma ordem, e o tempo de cálculo. |
| | `SetArtificialDelay` | Atraso artificial (0 a 3000 ms) antes de cada cálculo (injeção de falha). |
| | `Crash` | Encerra o processo do worker depois de responder (injeção de falha). |

## 3. [`coordinator.proto`](../libs/contracts/src/main/proto/orbithash/v1/coordinator.proto): serviços do coordenador

| Serviço | Rpc | Uso |
|---------|-----|-----|
| `WorkerRegistry` | `Register` | Um worker se registra (ou se registra de novo depois de reiniciar, com outra *incarnation*) e entra no anel. |
| | `Heartbeat` | Sinal periódico de vida; a resposta diz se o coordenador ainda conhece o worker. |
| | `Deregister` | Saída voluntária no desligamento limpo. |
| `UniverseControl` | `LoadScenario` | Substitui o universo por um cenário gerado pelo scenario-service. |
| | `Pause`, `Resume`, `GetStatus` | Controle e situação do laço de ticks (`UniverseStatus`). |
| | `GetClusterView` | Workers e anel de hash. |
| | `InjectFault` | Atraso ou queda de um worker. |

## 4. [`scenario.proto`](../libs/contracts/src/main/proto/orbithash/v1/scenario.proto): serviços do scenario-service

| Serviço | Rpc | Uso |
|---------|-----|-----|
| `ScenarioCatalog` | `ListScenarios` | Cenários disponíveis (`ScenarioSummary`). |
| | `BuildScenario` | Gera o universo inicial de um cenário; determinístico para a mesma semente. |
| `CheckpointStore` | `Save` | Grava um `UniverseSnapshot` e devolve o id do checkpoint. |
| | `LoadLatest` | Checkpoint mais recente de um universo, se houver. |

## 5. [`messages.proto`](../libs/contracts/src/main/proto/orbithash/v1/messages.proto): mensagens do RabbitMQ

- `UserCommand`: comando de um usuário (`SpawnBody`, `ApplyImpulse` ou `RemoveBody`), com id, apelido, gateway e instante. Publicado pelos gateways na fila única de comandos.
- `StateFrame`: quadro de estado em formato "estrutura de arrays" (ids, tipos, posições, velocidades, massas, raios e cor do dono), com tick, tempo simulado, situação e `PhysicsParams`. Todos os arrays têm o mesmo tamanho.
- `DomainEvent`: envelope de todos os eventos (`event_id`, `tick`, `occurred_at_ms` e um `oneof` com o conteúdo): `CommandApplied`, `CollisionDetected`, `BodyEscaped`, `OrbitCompleted`, `UniverseRestored`, `CheckpointSaved`, `ScenarioLoaded`, `WorkerJoined`, `WorkerLeft`, `RingRebalanced`, `ClusterView` e `TickMetrics`.

## 6. Topologia do RabbitMQ

Declarada por código (beans `Declarables` do Spring AMQP) em **quem consome**. O coordenador também declara os exchanges que publica. Os gateways também declaram `orbithash.commands`, `orbithash.commands.coordinator` e a DLX, com os mesmos argumentos, para que um comando enviado antes de o coordenador subir pela primeira vez espere na fila em vez de ser descartado. Declarações são idempotentes, desde que os argumentos sejam idênticos.

| Nome | Tipo | Durável | Argumentos | Produtor | Consumidor |
|------|------|---------|------------|----------|------------|
| `orbithash.commands` | exchange `direct` | sim | — | gateways (routing key `command`) | — |
| `orbithash.commands.coordinator` | fila | sim | `x-max-length=10000`, `x-overflow=reject-publish`, `x-dead-letter-exchange=orbithash.dlx` | — | coordenador (prefetch 50, ack manual) |
| `orbithash.state` | exchange `fanout` | sim | — | coordenador | — |
| `orbithash.state.<gatewayId>` | fila | não, exclusiva, auto-delete | `x-max-length=3`, `x-overflow=drop-head` | — | cada gateway |
| `orbithash.state.event-detector` | fila | não, exclusiva, auto-delete | `x-max-length=5`, `x-overflow=drop-head` | — | event-detector (um consumidor) |
| `orbithash.events` | exchange `topic` | sim | — | coordenador, event-detector | — |
| `orbithash.events.<gatewayId>` | fila | não, exclusiva, auto-delete | `x-max-length=500` | — | gateway (binding `#`) |
| `orbithash.dlx` | exchange `fanout` | sim | — | RabbitMQ | — |
| `orbithash.dead-letters` | fila | sim | — | — | ninguém (inspeção pelo painel) |

### Routing keys de `orbithash.events`

| Routing key | Payload (`DomainEvent.payload`) | Publicado por |
|-------------|----------------------------------|---------------|
| `universe.command-applied` | `CommandApplied` | coordenador |
| `universe.scenario-loaded` | `ScenarioLoaded` | coordenador |
| `universe.restored` | `UniverseRestored` | coordenador |
| `universe.checkpoint-saved` | `CheckpointSaved` | coordenador |
| `universe.collision` | `CollisionDetected` | event-detector |
| `universe.escape` | `BodyEscaped` | event-detector |
| `universe.orbit` | `OrbitCompleted` | event-detector |
| `cluster.worker-joined` | `WorkerJoined` | coordenador |
| `cluster.worker-left` | `WorkerLeft` | coordenador |
| `cluster.rebalanced` | `RingRebalanced` | coordenador |
| `cluster.view` | `ClusterView` | coordenador (quando muda e a cada 5 s) |
| `metrics.tick` | `TickMetrics` | coordenador (1 vez por segundo) |

### Propriedades das mensagens

- `content_type = application/x-protobuf`
- `type = <nome completo da mensagem>` (ex.: `orbithash.v1.UserCommand`)
- `message_id = command_id` ou `event_id`
- Comandos: `delivery_mode = 2` (persistente). Estado e eventos: `delivery_mode = 1`.
- Mensagem que não puder ser desserializada: rejeitada **sem reenfileirar** (`requeue = false`) → vai para `orbithash.dead-letters`.

### Semântica de entrega dos comandos

O coordenador faz *ack* de um comando **depois de aplicá-lo** ao estado em memória. Se o coordenador cair depois do *ack* e antes do próximo checkpoint, o comando se perde (no máximo 100 ticks de trabalho). Essa troca entre "pelo menos uma vez" e "no máximo uma vez" é **intencional**: um checkpoint a cada comando custaria mais do que os poucos comandos que podem se perder numa queda.

---

## 7. API do gateway

### 7.1 REST (`/api`)

| Método e rota | Corpo | Resposta | Chamada interna |
|---------------|-------|----------|-----------------|
| `GET /api/scenarios` | — | `[{id, name, description, defaultBodyCount, acceptsBodyCount}]` | `ScenarioCatalog.ListScenarios` |
| `POST /api/universe/scenario` | `{scenarioId, bodyCount?, seed?}` | `UniverseStatus` em JSON | `UniverseControl.LoadScenario` |
| `POST /api/universe/pause` | — | `UniverseStatus` | `UniverseControl.Pause` |
| `POST /api/universe/resume` | — | `UniverseStatus` | `UniverseControl.Resume` |
| `GET /api/universe/status` | — | `UniverseStatus` | `UniverseControl.GetStatus` |
| `GET /api/cluster` | — | `ClusterView` em JSON | `UniverseControl.GetClusterView` |
| `POST /api/chaos/workers/{workerId}/delay` | `{delayMs}` (0..3000) | `{applied, message}` | `UniverseControl.InjectFault` |
| `POST /api/chaos/workers/{workerId}/crash` | — | `{applied, message}` | `UniverseControl.InjectFault` |
| `GET /api/gateway` | — | `{gatewayId, connectedSessions}` | local |

Erros: JSON `{"error": "<código>", "message": "<texto em português>"}` com status HTTP adequado (400 validação, 404 não encontrado, 409 conflito, 503 serviço gRPC indisponível).

### 7.2 WebSocket (`/ws`)

Mensagens JSON, uma por quadro de texto. Campo `type` obrigatório.

**Navegador → gateway**

```json
{"type":"hello","nickname":"Ana"}
{"type":"spawn","kind":"PLANET","mass":0.001,"x":3.2,"y":-1.0,"vx":0.0,"vy":0.55}
{"type":"impulse","bodyId":"ast-0042","dvx":0.3,"dvy":-0.1}
{"type":"remove","bodyId":"u-17"}
```

**Gateway → navegador**

```json
{"type":"welcome","gatewayId":"gateway-1","sessionId":"…"}
{"type":"state","tick":1234,"simTime":2.468,"state":"RUNNING","g":39.478,
 "ids":["sun","earth",...],"kinds":[1,2,...],
 "x":[...],"y":[...],"vx":[...],"vy":[...],"r":[...],"m":[...],"owner":[0,1,...]}
{"type":"event","key":"cluster.worker-left","tick":1240,"data":{"workerId":"worker-a1b2","reason":"..."}}
{"type":"cluster","workers":[...],"ring":[{"workerId":"...","angle":0.1234}, ...]}
{"type":"metrics","ticksPerSecond":28.7,"avgTickMs":12.1,"avgOverheadMs":3.4,"computeMsByWorker":{"worker-a1b2":7.9}}
{"type":"coordinator","available":false}
{"type":"error","message":"Comando rejeitado: massa fora do intervalo"}
```

O campo `g` (constante gravitacional do cenário) permite à interface estimar a velocidade circular √(G·M/r) ao criar corpos com o estilingue.

Os campos `vx` e `vy` (velocidades) permitem à interface mostrar a velocidade de um corpo selecionado e prever a órbita dele.

Arredondamento no JSON de estado: posições, velocidades e raios com 5 casas significativas (reduz o tamanho do quadro). O gateway envia a cada navegador **apenas o quadro mais recente** (se o envio anterior ainda não terminou, o quadro novo substitui o pendente).
