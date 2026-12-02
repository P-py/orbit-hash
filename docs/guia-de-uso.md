# Guia de uso

## Primeiros passos

1. Clone o repositório e entre na pasta:
   ```bash
   git clone <url-do-repositorio> orbithash && cd orbithash
   ```
2. Suba tudo (a primeira vez leva alguns minutos, por causa do download das dependências):
   ```bash
   scripts/up.sh          # Windows: scripts\up.ps1
   ```
3. Abra **http://localhost:8080**. O universo começa no **Sistema Solar**, com os corpos coloridos pelo worker que os calcula.
4. Escolha um apelido no canto superior direito. Ele identifica os seus comandos no feed de eventos.

O segundo gateway fica em **http://localhost:8081** e mostra o mesmo universo.

## Interface

| Ação | Como fazer |
|------|------------|
| Ver um corpo | Ferramenta **Selecionar** (`V`): clique no corpo. O cartão mostra massa, velocidade, worker dono e a órbita prevista; `Esc` fecha |
| Criar um corpo | Ferramenta **Planeta** (`P`), **Estrela** (`E`), **Asteroide** (`A`) ou **Buraco negro** (`B`): pressione o mouse onde o corpo deve nascer, **arraste** para definir a velocidade e solte. Durante o arraste aparece a órbita que ele teria |
| Ajustar a massa | Slider de massa no painel esquerdo |
| Empurrar um corpo | Ferramenta **Empurrar** (`G`): clique no corpo e arraste na direção do empurrão |
| Remover um corpo | Selecione e use o botão **Remover** do cartão ou a tecla `Delete` |
| Seguir um corpo com a câmera | Selecione e use **Seguir** ou a tecla `C` |
| Buscar um corpo pelo nome | `Ctrl K` |
| Zoom | Roda do mouse ou botões `+`/`−` no canto inferior esquerdo |
| Mover a câmera | Arraste com o botão direito ou do meio |
| Reenquadrar | Tecla `F` |
| Trocar de cenário | Painel **Universo** → escolha → **Carregar** (afeta todos os usuários) |
| Recomeçar o cenário atual | **Reiniciar** |
| Pausar e retomar | **Pausar** / **Retomar** |
| Opções de exibição | **Cor por worker** (senão, cor por tipo), **Rastros** e **Grade do hash espacial** |
| Deixar um worker lento | Painel **Cluster** → cartão do worker → **Lento** → atraso em ms → **Aplicar** |
| Derrubar um worker | Cartão do worker → **Derrubar** |
| Filtrar o feed | Painel **Eventos**: Todos, Comandos, Cluster ou Universo, e "só os meus comandos" |
| Ajuda e atalhos | Tecla `?` |

Dica: para colocar um planeta em órbita do Sol, arraste **perpendicularmente** à linha que liga o ponto ao Sol, com uma seta curta, e confira a prévia antes de soltar.

## Cenários

| Cenário | O que mostra |
|---------|--------------|
| Sistema Solar | Sol, 8 planetas e 150 asteroides do cinturão principal, em UA e anos |
| Estrelas binárias | Duas estrelas em órbita mútua, com planetas |
| Figura-oito | Três corpos iguais numa órbita periódica em forma de oito |
| Colisão de galáxias | Dois discos de estrelas com buracos negros centrais se cruzando (cerca de 1000 corpos) |
| Nuvem protoplanetária | Centenas de corpos em volta de uma estrela, com muitas colisões |
| Vazio | Universo sem corpos, para montar o próprio sistema |
| Benchmark | Cenário de carga com 2000 corpos e semente fixa |

## O que observar

| Na tela | Conceito |
|---------|----------|
| Corpos coloridos pelo worker e o anel de hash no painel do cluster | Particionamento com hash consistente e nós virtuais |
| `scripts/scale-workers.sh 3`: só uma parte dos corpos muda de cor, e o feed compara com `hash % N` | Rebalanceamento mínimo |
| **Lento** num worker: o universo inteiro desacelera | Barreira de sincronização e o worker mais lento |
| **Derrubar** um worker: os corpos dele vão para os outros e a simulação continua | Detecção de falhas e tolerância a falhas |
| `docker compose kill coordinator` e depois `docker compose start coordinator`: aviso de coordenador indisponível e retomada do último checkpoint | Checkpoint e recuperação |
| Comandos enviados com o coordenador fora do ar são aplicados quando ele volta | Desacoplamento temporal via mensageria |
| Os dois gateways mostram o mesmo universo e os mesmos eventos | Difusão (fanout) e ordenação total dos comandos |
| Colisões, escapes e órbitas no feed; células laranja na grade | Detecção de eventos com hash espacial |

O painel do RabbitMQ (http://localhost:15672) mostra os exchanges, as filas de cada gateway e do event-detector e a fila de mensagens mortas.

## Encerrar

```bash
scripts/down.sh            # mantém os checkpoints
scripts/down.sh --reset    # apaga também o banco
```
