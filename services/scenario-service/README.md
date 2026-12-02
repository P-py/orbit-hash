# scenario-service

Catálogo de cenários gerados proceduralmente e armazenamento dos checkpoints do universo no PostgreSQL.

| | |
|-|-|
| Porta | gRPC `9091` (`ScenarioCatalog`, `CheckpointStore`) |
| Banco | PostgreSQL, com migrações Flyway em [`db/migration`](infrastructure/src/main/resources/db/migration) |

Cenários: `sistema-solar`, `estrelas-binarias`, `figura-oito`, `colisao-de-galaxias`, `nuvem-protoplanetaria`, `vazio` e `benchmark` (carga com semente fixa). A geração é determinística para a mesma semente. São guardados os 20 checkpoints mais recentes de cada universo.

## Configuração

| Variável | Padrão | Descrição |
|----------|--------|-----------|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/orbithash` | Banco |
| `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | `orbithash`, `orbithash` | Credenciais |
| `SPRING_GRPC_SERVER_PORT` | `9091` | Porta do servidor gRPC |

## Módulos

- `domain`: `ScenarioCatalog`, os geradores de cenário e a retenção de checkpoints.
- `application`: casos de uso e portas de repositório.
- `infrastructure`: Spring Boot, gRPC, Spring Data JDBC e Flyway.

```bash
./gradlew :services:scenario-service:infrastructure:bootRun   # precisa do PostgreSQL
```
