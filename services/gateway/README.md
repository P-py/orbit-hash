# gateway

Porta de entrada dos navegadores. Serve a interface web, mantém as conexões WebSocket, valida e publica os comandos dos usuários, repassa estado e eventos e expõe uma API REST de controle. O Docker Compose sobe dois gateways (`:8080` e `:8081`).

| | |
|-|-|
| Porta | HTTP `8080` (interface, `/ws` e `/api`) |
| Consome | filas exclusivas `orbithash.state.<id>` (só os 3 quadros mais recentes) e `orbithash.events.<id>` |
| Publica | `orbithash.commands` (comandos dos usuários) |
| Chama | coordenador (`UniverseControl`) e scenario-service (`ScenarioCatalog`) |

Cada navegador recebe só o quadro mais recente; comandos passam por validação e limite de taxa por sessão. Quando o coordenador para de publicar por mais de 2 s, o gateway avisa os navegadores.

## API REST

`GET /api/universe/status`, `GET /api/scenarios`, `POST /api/universe/scenario`, `POST /api/universe/pause`, `POST /api/universe/resume`, `GET /api/cluster`, `POST /api/chaos/workers/{id}/delay`, `POST /api/chaos/workers/{id}/crash` e `GET /api/gateway`. Os formatos estão em [docs/contratos.md](../../docs/contratos.md#7-api-do-gateway).

## Configuração

| Variável | Padrão | Descrição |
|----------|--------|-----------|
| `ORBITHASH_GATEWAY_ID` | `gateway-local` | Identificador; dá nome às filas exclusivas |
| `RABBITMQ_HOST`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD` | `localhost`, `orbithash`, `orbithash` | Conexão AMQP |
| `ORBITHASH_COORDINATOR_ADDRESS` | `localhost:9090` | Endereço gRPC do coordenador |
| `ORBITHASH_SCENARIO_ADDRESS` | `localhost:9091` | Endereço gRPC do scenario-service |
| `ORBITHASH_WEB_LOCATION` | `classpath:/static/` | Pasta da interface compilada |

## Módulos

- `application`: `RateLimiter`, `CommandValidator`, `FrameEncoder`, `StalenessMonitor`.
- `infrastructure`: Spring Boot, WebSocket, REST, AMQP e clientes gRPC.
