# worker

Calcula as acelerações gravitacionais da fatia de corpos que o anel de hash do coordenador lhe atribui. Não guarda estado entre ticks e pode ser escalado horizontalmente.

| | |
|-|-|
| Porta | gRPC `9095` (`ForceCalculator`: `ComputeForces`, `SetArtificialDelay`, `Crash`) |
| Chama | coordenador (`WorkerRegistry`: registro, heartbeat a cada segundo e saída voluntária) |

O atraso artificial e a queda servem para injetar falhas pela interface.

## Configuração

| Variável | Padrão | Descrição |
|----------|--------|-----------|
| `ORBITHASH_COORDINATOR_ADDRESS` | `localhost:9090` | Endereço gRPC do coordenador |
| `ORBITHASH_WORKER_ID` | `worker-<hostname>` | Identificador; obrigatório ao rodar vários workers na mesma máquina |
| `ORBITHASH_WORKER_ADVERTISED_HOST` | IP da máquina | Host que o coordenador usa para chamar o worker |
| `SPRING_GRPC_SERVER_PORT` | `9095` | Porta do servidor gRPC |

## Módulos

- `application`: `ComputeForcesUseCase` (usa o `GravityKernel` de `libs/physics`), `ChaosSettings` e `RegistrationLoop`.
- `infrastructure`: Spring Boot, servidor gRPC e cliente do registro.

```bash
ORBITHASH_WORKER_ID=worker-a ORBITHASH_WORKER_ADVERTISED_HOST=localhost \
  ./gradlew :services:worker:infrastructure:bootRun
```

Com Docker Compose: `scripts/scale-workers.sh 3`.
