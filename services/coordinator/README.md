# coordinator

Fonte da verdade do universo. Roda o laço de ticks, mantém o anel de hash consistente e o registro de workers, detecta falhas, ordena os comandos dos usuários e salva checkpoints.

| | |
|-|-|
| Porta | gRPC `9090` (`WorkerRegistry` para os workers, `UniverseControl` para os gateways) |
| Consome | `orbithash.commands.coordinator` (comandos dos usuários) |
| Publica | `orbithash.state` (quadros de estado, até 20/s) e `orbithash.events` (eventos do universo e do cluster, métricas) |
| Chama | workers (`ForceCalculator`) e scenario-service (`ScenarioCatalog`, `CheckpointStore`) |

Ao subir, restaura o checkpoint mais recente ou carrega o cenário padrão, e só então passa a consumir comandos.

## Configuração

| Variável | Padrão | Descrição |
|----------|--------|-----------|
| `RABBITMQ_HOST`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD` | `localhost`, `orbithash`, `orbithash` | Conexão AMQP |
| `ORBITHASH_SCENARIO_ADDRESS` | `localhost:9091` | Endereço gRPC do scenario-service |
| `SPRING_GRPC_SERVER_PORT` | `9090` | Porta do servidor gRPC |

Os parâmetros da simulação (ticks por segundo, prazo de cálculo, intervalo de checkpoint, nós virtuais por worker, limite de corpos) ficam em `orbithash.coordinator` no [`application.yml`](infrastructure/src/main/resources/application.yml).

## Módulos

- `domain`: `Universe`, `HashRing`, `WorkerRegistry`, `FailureDetector`, `CommandSequencer`.
- `application`: casos de uso (`RunTickUseCase`, `LoadScenarioUseCase`, `RegisterWorkerUseCase`…) e portas.
- `infrastructure`: Spring Boot, servidores e clientes gRPC, AMQP e o `TickLoop`.

```bash
./gradlew :services:coordinator:infrastructure:bootRun   # precisa do RabbitMQ e do scenario-service
./gradlew :services:coordinator:domain:check :services:coordinator:application:check :services:coordinator:infrastructure:check
```

Veja [docs/dominio-e-algoritmos.md](../../docs/dominio-e-algoritmos.md) para os algoritmos.
