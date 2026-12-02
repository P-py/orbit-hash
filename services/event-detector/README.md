# event-detector

Observa o fluxo de estado do universo e publica eventos físicos: colisões (com hash espacial), corpos que escaparam do sistema e órbitas completadas.

| | |
|-|-|
| Consome | `orbithash.state.event-detector` (fila exclusiva, guarda só os 5 quadros mais recentes) |
| Publica | `orbithash.events` com as routing keys `universe.collision`, `universe.escape` e `universe.orbit` |

Analisa os quadros de estado (até 20 por segundo), não cada tick. Um mesmo par de corpos só gera outra colisão depois de 60 ticks, cada corpo escapa uma única vez, e as órbitas são contadas em volta do corpo mais massivo. Quando o tick volta (cenário novo ou restaurado), os detectores recomeçam.

## Configuração

| Variável | Padrão | Descrição |
|----------|--------|-----------|
| `RABBITMQ_HOST`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD` | `localhost`, `orbithash`, `orbithash` | Conexão AMQP |

## Módulos

- `domain`: `CollisionDetector`, `EscapeDetector`, `OrbitTracker`.
- `application`: `AnalyzeFrameUseCase`.
- `infrastructure`: Spring Boot, consumidor e publicação AMQP.

```bash
./gradlew :services:event-detector:infrastructure:bootRun   # precisa do RabbitMQ
```
