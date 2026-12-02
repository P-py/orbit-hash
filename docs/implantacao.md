# Compilação e implantação

## Pré-requisitos

| Requisito | Observação |
|-----------|------------|
| Docker com Docker Compose v2 | No Windows, use o Docker Desktop com o backend **WSL 2** |
| Git | Para clonar o repositório |
| JDK 25 (opcional) | Só para rodar o Gradle fora do Docker. Sem ele, `scripts/test` usa um contêiner |
| Node.js 24 (opcional) | Só para desenvolver a interface (`npm run dev`) ou rodar `npm run check` fora do Docker. Sem ele, `scripts/test` usa um contêiner |
| 8 GB de RAM livres para o Docker | Veja [Memória](#memória) |

**Só o Docker é obrigatório.** Toda a compilação acontece dentro dos estágios `builder` (serviços) e `web` (interface) do Dockerfile.

## Comandos

| Objetivo | Linux / macOS / Git Bash | Windows PowerShell |
|----------|--------------------------|--------------------|
| Compilar e subir tudo (2 workers) | `scripts/up.sh` | `scripts\up.ps1` |
| Subir com N workers | `scripts/up.sh 4` | `scripts\up.ps1 4` |
| Escalar workers com tudo rodando | `scripts/scale-workers.sh 3` | `scripts\scale-workers.ps1 3` |
| Rodar testes, ktlint e cobertura | `scripts/test.sh` | `scripts\test.ps1` |
| Parar (mantém os dados) | `scripts/down.sh` | `scripts\down.ps1` |
| Parar e apagar os dados | `scripts/down.sh --reset` | `scripts\down.ps1 -Reset` |
| Gerar um zip do código-fonte versionado | `scripts/package-source.sh` | `scripts\package-source.ps1` |

Todos os scripts têm um cabeçalho com propósito e uso e podem ser chamados de qualquer pasta. O `test` roda o Gradle (`./gradlew check koverHtmlReport`) com o JDK 25 local ou, sem ele, no contêiner `eclipse-temurin:25-jdk`; em seguida roda `npm run check` em `web/` com o Node 24 local ou no contêiner `node:24-bookworm-slim`.

Endereços depois de subir:

| Serviço | URL |
|---------|-----|
| Interface (gateway 1) | http://localhost:8080 |
| Interface (gateway 2) | http://localhost:8081 |
| Painel do RabbitMQ | http://localhost:15672 (usuário `orbithash`, senha `orbithash`) |

## Imagens e Compose

[`docker/Dockerfile`](../docker/Dockerfile) é um único Dockerfile multi-stage:

- `builder` compila **todos** os serviços de uma vez (`./gradlew bootJar`); o BuildKit reaproveita esse estágio para todos os alvos.
- `web` compila a interface com Node 24; o resultado vai para `/app/static` da imagem do gateway.
- Um alvo por serviço (`coordinator`, `worker`, `scenario-service`, `event-detector`, `gateway`), cada um com o próprio `app.jar` sobre `eclipse-temurin:25-jre`, rodando com usuário sem privilégios.

[`docker-compose.yml`](../docker-compose.yml) sobe RabbitMQ (com painel), PostgreSQL (volume `pgdata`), scenario-service, coordenador, workers (escaláveis), event-detector e dois gateways (`:8080` e `:8081`). Cada serviço tem limite de memória e espera as dependências ficarem saudáveis. Nenhum serviço reinicia sozinho, para que quedas de workers e do coordenador possam ser observadas.

## Memória

Medido com `docker stats --no-stream` com 4 workers, num processador de 4 núcleos (02/12/2026):

| Contêiner | Sistema Solar (159 corpos) | Colisão de galáxias (1002 corpos) | Limite no Compose |
|-----------|---------------------------|-----------------------------------|-------------------|
| coordinator | 234 MiB | 251 MiB | 512 MiB |
| gateway-1 e gateway-2 | 242 e 211 MiB | 259 e 216 MiB | 384 MiB cada |
| scenario-service | 227 MiB | 229 MiB | 384 MiB |
| event-detector | 149 MiB | 156 MiB | 384 MiB |
| 4 workers | 146 a 152 MiB cada | 148 a 159 MiB cada | 384 MiB cada |
| RabbitMQ | 111 MiB | 140 MiB | 384 MiB |
| PostgreSQL | 57 MiB | 59 MiB | 256 MiB |
| **Total dos contêineres** | **1,8 GiB** | **1,9 GiB** | |

Some a isso a memória do próprio Docker (no Windows, a VM do WSL 2 costuma usar mais 1 a 2 GB). Com 8 GB reservados para o Docker há folga.

No Windows, o limite de memória do WSL 2 fica em `%UserProfile%\.wslconfig`:

```ini
[wsl2]
memory=8GB
processors=8
swap=4GB
```

Depois rode `wsl --shutdown` e reabra o Docker Desktop.

Com 4 núcleos físicos, o ganho de distribuir o cálculo estabiliza perto de 4 workers: o coordenador, os gateways e o RabbitMQ também usam CPU.

## Execução sem Docker

Para depurar um serviço na IDE, suba só a infraestrutura e rode os serviços pelo Gradle:

```bash
docker compose up -d postgres rabbitmq          # só a infraestrutura
./gradlew :services:scenario-service:infrastructure:bootRun
./gradlew :services:coordinator:infrastructure:bootRun
ORBITHASH_WORKER_ID=worker-a ORBITHASH_WORKER_ADVERTISED_HOST=localhost SPRING_GRPC_SERVER_PORT=9095 \
  ./gradlew :services:worker:infrastructure:bootRun
ORBITHASH_WORKER_ID=worker-b ORBITHASH_WORKER_ADVERTISED_HOST=localhost SPRING_GRPC_SERVER_PORT=9096 \
  ./gradlew :services:worker:infrastructure:bootRun
ORBITHASH_GATEWAY_ID=gateway-1 ./gradlew :services:gateway:infrastructure:bootRun
```

Para isso o PostgreSQL precisa publicar a porta 5432 e o RabbitMQ a porta 5672 no host: crie um `docker-compose.override.yml` local, fora do Git.

### Interface com recarga instantânea

Com o Compose no ar, a interface pode ser desenvolvida fora da imagem do gateway:

```bash
cd web
npm ci                                         # uma vez, ou quando o package-lock.json mudar
npm run dev                                    # http://localhost:5173, repassa /api e /ws ao gateway
ORBITHASH_GATEWAY=localhost:8081 npm run dev   # usa o gateway 2
npm run check                                  # tipos, lint e testes com cobertura
```

Para atualizar a versão servida pelos gateways (`:8080` e `:8081`), recompile a imagem: `docker compose up -d --build gateway-1 gateway-2`.

## Variáveis de ambiente

| Variável | Serviço | Padrão | Descrição |
|----------|---------|--------|-----------|
| `RABBITMQ_HOST`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD` | coordinator, event-detector, gateways | `localhost`, `orbithash`, `orbithash` | Conexão AMQP |
| `ORBITHASH_SCENARIO_ADDRESS` | coordinator, gateways | `localhost:9091` | Endereço gRPC do scenario-service |
| `ORBITHASH_COORDINATOR_ADDRESS` | worker, gateways | `localhost:9090` | Endereço gRPC do coordenador |
| `ORBITHASH_WORKER_ADVERTISED_HOST` | worker | IP do contêiner | Host anunciado no registro |
| `ORBITHASH_WORKER_ID` | worker | `worker-<hostname>` | Identificador do worker; necessário ao rodar vários workers na mesma máquina sem Docker |
| `ORBITHASH_GATEWAY_ID` | gateway | `gateway-local` | Identificador (dá nome às filas exclusivas do gateway) |
| `ORBITHASH_WEB_LOCATION` | gateway | `classpath:/static/` | Pasta da interface compilada (`file:/app/static/` na imagem) |
| `SPRING_DATASOURCE_*` | scenario-service | `localhost` | Conexão JDBC |
| `SPRING_GRPC_SERVER_PORT` | serviços gRPC | 9090 / 9091 / 9095 | Porta do servidor gRPC |
| `ORBITHASH_GATEWAY` | `npm run dev` (web) | `localhost:8080` | Gateway que recebe `/api` e `/ws` no servidor de desenvolvimento |

## Problemas comuns

| Sintoma | Causa provável | Solução |
|---------|----------------|---------|
| `/usr/bin/env: 'bash\r': No such file or directory` ou `gradlew: not found` no build | Arquivos com fim de linha CRLF (Windows) | O `.gitattributes` força LF. Em clones antigos: `git add --renormalize . && git commit` |
| Workers não aparecem no painel | Coordenador ainda subindo | Os workers tentam de novo sozinhos; veja `docker compose logs -f worker` |
| `port is already allocated` | Porta 8080, 8081 ou 15672 em uso | Feche o programa que usa a porta ou mude o mapeamento no Compose |
| Primeiro build muito lento | Download das dependências | Só na primeira vez; o cache do BuildKit acelera os seguintes |
| Contêineres encerrados com código 137 | Pouca memória para o Docker | Aumente o limite (no Windows, o `.wslconfig`) |
| Universo parado com "sem workers" | Nenhum worker vivo (`WAITING_FOR_WORKERS`) | `scripts/scale-workers.sh 2` |
| Falhas de DNS durante o build no WSL | Resolução de nomes instável do WSL | Rode o build de novo; o Dockerfile já repete downloads e desliga o cache negativo de DNS da JVM |
