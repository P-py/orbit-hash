# OrbitHash

**Universo gravitacional distribuído e interativo.** Vários usuários manipulam o mesmo universo de N corpos em tempo real enquanto o cálculo da gravidade é dividido entre vários processos por meio de **hash consistente**.

![Interface do OrbitHash com o Sistema Solar, o anel de hash e o feed de eventos](docs/assets/interface.png)

O OrbitHash foi feito para tornar visíveis os conceitos de sistemas distribuídos: cada corpo pode ser colorido pelo worker que o calcula, workers podem ser atrasados ou derrubados ao vivo, e o coordenador volta do último checkpoint depois de uma queda.

## Funcionalidades

- **Simulação de N corpos** em 2D, com gravidade direta, integrador leapfrog e amortecimento, em sete cenários (Sistema Solar, estrelas binárias, figura-oito, colisão de galáxias e outros).
- **Cálculo distribuído**: um coordenador divide os corpos entre workers com um anel de hash consistente de 128 nós virtuais por worker, e cada tick espera todos (barreira).
- **Interação em tempo real**: crie planetas, estrelas, asteroides e buracos negros com um gesto de estilingue (com prévia da órbita), empurre e remova corpos. Todos os usuários veem o mesmo universo, em qualquer um dos dois gateways.
- **Tolerância a falhas**: detector de falhas por heartbeat e prazo, rebalanceamento mínimo do anel, checkpoints no PostgreSQL e comandos que esperam na fila enquanto o coordenador está fora do ar.
- **Injeção de falhas pela interface**: deixe um worker lento ou derrube-o e veja o efeito no gráfico de ticks por segundo.
- **Detecção de eventos**: colisões (com hash espacial), escapes e órbitas completadas aparecem no feed.

![Colisão de galáxias com cerca de mil corpos coloridos por worker](docs/assets/colisao-de-galaxias.png)

## Arquitetura

```mermaid
flowchart LR
    B[Navegadores] -- WebSocket --> G[gateway ×2]
    G -- "AMQP: comandos" --> MQ[(RabbitMQ)]
    MQ -- comandos --> C[coordinator]
    C -- "gRPC: ComputeForces" --> W[worker ×N]
    C -- "AMQP: estado e eventos" --> MQ
    MQ -- estado --> D[event-detector]
    D -- "AMQP: eventos" --> MQ
    MQ -- "estado e eventos" --> G
    C -- "gRPC: cenários e checkpoints" --> S[scenario-service]
    G -- "gRPC: controle" --> C
    S --- P[(PostgreSQL)]
```

| Serviço | Papel |
|---------|-------|
| **coordinator** | Fonte da verdade do universo: laço de ticks, anel de hash, registro de workers, detector de falhas, ordenação dos comandos e checkpoints |
| **worker** (×N) | Calcula a gravidade da fatia de corpos que o anel lhe atribui |
| **scenario-service** | Gera os cenários e guarda os checkpoints no PostgreSQL |
| **event-detector** | Detecta colisões, escapes e órbitas a partir do fluxo de estado |
| **gateway** (×2) | Serve a interface, mantém os WebSockets, publica os comandos e expõe a API REST |

O caminho síncrono e sensível à latência (coordenador → workers) usa **gRPC**; a difusão do estado, os comandos dos usuários e os eventos usam **RabbitMQ**. Os detalhes estão em [docs/arquitetura.md](docs/arquitetura.md).

**Stack**: Kotlin 2.4 · Java 25 · Spring Boot 4.2 · gRPC · Protocol Buffers · RabbitMQ 4 · PostgreSQL 18 · React + TypeScript + Vite + Mantine · Docker Compose.

## Início rápido

Pré-requisito: **Docker** com Docker Compose v2 (no Windows, Docker Desktop com WSL 2) e cerca de 8 GB de RAM livres para ele.

```bash
git clone https://github.com/P-py/orbit-hash.git && cd orbit-hash
scripts/up.sh            # Windows: scripts\up.ps1
```

Depois abra **http://localhost:8080** (o segundo gateway fica em http://localhost:8081). O primeiro build baixa as dependências e leva alguns minutos.

| Comando | O que faz |
|---------|-----------|
| `scripts/up.sh 4` | Sobe com 4 workers |
| `scripts/scale-workers.sh 3` | Muda a quantidade de workers com tudo rodando |
| `scripts/down.sh` | Para tudo, mantendo os checkpoints (`--reset` apaga os dados) |
| `scripts/test.sh` | Roda testes, ktlint e cobertura |

Cada script tem uma versão `.ps1` para o PowerShell. O painel do RabbitMQ fica em http://localhost:15672 (usuário e senha `orbithash`).

## Uso

Escolha uma ferramenta na barra do topo (ou pelos atalhos `V`, `P`, `E`, `A`, `B` e `G`), pressione o mouse no universo e arraste para dar velocidade ao corpo novo. O painel do cluster mostra o anel de hash e os workers, com os botões **Lento** e **Derrubar**. A tecla `?` abre a ajuda.

O [guia de uso](docs/guia-de-uso.md) descreve todas as ações, os cenários e o que observar em cada experimento.

## Estrutura do repositório

```
libs/          bibliotecas compartilhadas: contracts (.proto), physics, shared-kernel
services/      coordinator, worker, scenario-service, event-detector, gateway
web/           interface React
docker/        Dockerfile multi-stage
scripts/       subir, parar, escalar, testar e empacotar
presentation/  apresentação animada (Manim)
docs/          documentação
```

Cada serviço segue DDD com arquitetura hexagonal (`domain`, `application`, `infrastructure`). Veja [docs/estrutura-e-build.md](docs/estrutura-e-build.md).

## Desenvolvimento

```bash
scripts/test.sh          # Gradle (check + Kover) e interface (tipos, lint e Vitest)
```

O projeto tem só testes unitários de lógica, com cobertura mínima de 75% das linhas. Sem JDK 25 ou Node 24 instalados, o script usa contêineres. Para desenvolver a interface com recarga instantânea, rode `npm run dev` em `web/` com o Compose no ar ([detalhes](docs/implantacao.md#execução-sem-docker)).

## Documentação

| Documento | Conteúdo |
|-----------|----------|
| [Guia de uso](docs/guia-de-uso.md) | Interface, cenários e experimentos |
| [Arquitetura](docs/arquitetura.md) | Módulos, fluxos, DDD e conceitos de sistemas distribuídos |
| [Domínio e algoritmos](docs/dominio-e-algoritmos.md) | Física, hash consistente, detector de falhas e eventos |
| [Contratos](docs/contratos.md) | gRPC, mensagens, RabbitMQ, REST e WebSocket |
| [Interface web](docs/interface-web.md) | Comportamento da interface |
| [Compilação e implantação](docs/implantacao.md) | Scripts, Docker, variáveis de ambiente e problemas comuns |
| [Estrutura e build](docs/estrutura-e-build.md) | Módulos Gradle e convention plugins |
| [Dependências](docs/dependencias.md) | Bibliotecas e versões |
| [Registro de decisões](docs/decisoes.md) | Decisões de projeto e alternativas |

## Contribuindo

Contribuições são bem-vindas. Leia o [CONTRIBUTING.md](CONTRIBUTING.md) para preparar o ambiente e conhecer as convenções de código, testes e commits.

## Licença

Distribuído sob a licença MIT. Veja [LICENSE](LICENSE).
