# Interface web

A interface é um projeto **React + TypeScript + Vite** com componentes **Mantine** (tema escuro), na pasta `web/` da raiz (decisão [D51](decisoes.md)). O Dockerfile compila a interface num estágio Node e copia o resultado para `/app/static` da imagem do gateway, que a serve como recurso estático (`ORBITHASH_WEB_LOCATION`). Para desenvolver, `npm run dev` em `web/` abre http://localhost:5173 com recarga instantânea e repassa `/api` e `/ws` ao gateway do Compose (ver [implantação](implantacao.md#execução-sem-docker)).

O desenho do universo fica em **Canvas 2D** e fora do React: quadros (~20 Hz) e animação (60 Hz) mexem num estado vivo comum (`state/live.ts`), e o React só exibe resumos dele 5 vezes por segundo (barra superior, cartão do corpo). Assim o React não deixa a animação mais lenta.

## Objetivos

1. Deixar **visível** o que acontece no cluster: quem calcula o quê, quanto tempo cada um leva, o que acontece numa falha.
2. Ser **divertida** de usar: qualquer pessoa cria um planeta arrastando o mouse.
3. Rodar bem em máquinas modestas, com GPU integrada: Canvas 2D, sem WebGL, até cerca de 3.000 corpos a 30 quadros por segundo.

## Layout

```
┌───────────────────────────────────────────────────────────────────────────────────────┐
│ ◧ OrbitHash ● gateway-1  rodando  tick 12.345  t = 24,69 anos  ritmo 0,9 anos/s  159 corpos  👥 3  Apelido [Ana] ◨ │
├──────────────┬────────────────────────────────────────────────────┬───────────────────┤
│ UNIVERSO     │      [↖ 🪐 ☀ ☄ ● ✋ 🔍 ?]  ← barra de ferramentas     │ ˅ MÉTRICAS        │
│ [Sist. Solar]│ ┌──────────────┐                                    │ ticks/s, tick,    │
│ descrição    │ │ earth PLANETA│ ← cartão do corpo selecionado      │ overhead; gráfico │
│ [Carregar]   │ │ massa, órbita│                                    │ ˅ CLUSTER         │
│ [Reiniciar]  │ │ [Seguir][Rem]│                                    │ anel de hash      │
│ [Pausar]     │ └──────────────┘        CANVAS DO UNIVERSO          │ cartões: barra,   │
│              │                                                    │ [Lento][Derrubar] │
│ FERRAMENTA   │                                                    │ EVENTOS           │
│ Planeta      │                                                    │ [Todos|Comandos|  │
│ Massa [===]  │ 1 UA                                               │  Cluster|Universo]│
│ ajuda        │ ├──┤                                               │ [ ] só os meus    │
│ EXIBIÇÃO     │ [+][−][⛶][◎] ← zoom, enquadrar, seguir              │ 12:01 ✋ #7 Ana … │
│ [x] Cor/work.│                       Roda: zoom · … · ?: ajuda     │                   │
│ [x] Rastros  │                                                    │                   │
└──────────────┴────────────────────────────────────────────────────┴───────────────────┘
```

Os painéis laterais recolhem pelos botões dos cantos da barra superior ou pelas teclas `[` e `]`. No painel direito, Métricas e Cluster são seções recolhíveis (o estado fica nas preferências) com rolagem própria; o feed de eventos ocupa o restante.

## Arquivos

```
web/
├── package.json, package-lock.json   versões exatas
├── vite.config.ts                    proxy de desenvolvimento e configuração do Vitest
├── tsconfig.json, eslint.config.js, postcss.config.js
├── index.html
└── src/
    ├── main.tsx, App.tsx, theme.ts   inicialização, layout (AppShell) e tema escuro
    ├── contract/messages.ts          tipos das mensagens WebSocket e REST (contratos, §7)
    ├── lib/                          lógica pura, com testes Vitest (cobertura mínima de 75%)
    │   ├── camera.ts                 mundo <-> tela, zoom, enquadrar, barra de escala
    │   ├── frames.ts                 dois últimos quadros e interpolação
    │   ├── orbit.ts                  corpo dominante, órbita kepleriana, prévia do estilingue
    │   ├── trails.ts                 rastros
    │   ├── slingshot.ts              ferramentas, massa, velocidade do estilingue, comandos
    │   ├── picking.ts                corpo sob o ponteiro
    │   ├── body-info.ts              cartão do corpo e unidades
    │   ├── events.ts                 texto e filtro do feed
    │   ├── cluster.ts, ring.ts       cartões e saídas de workers, barras de tempo, trechos do anel
    │   ├── metrics.ts                série de 60 s, média de 5 s e geometria do gráfico
    │   ├── shortcuts.ts              atalhos de teclado
    │   ├── search.ts, sim-rate.ts, format.ts, api.ts, reconnect.ts, universe.ts, palette.ts
    ├── canvas/draw.ts                desenho no Canvas 2D (corpos, rastros, órbitas, seta, escala)
    ├── services/                     WebSocket com reconexão e sessão (mensagens -> estado)
    ├── state/                        estado vivo (fora do React) e store da interface (Zustand)
    └── components/                   barra superior, painéis, barra de ferramentas, cartão, busca, ajuda, cluster, anel, gráfico
```

## Comportamentos

### Canvas do universo
- Desenha com `requestAnimationFrame`, sempre a partir do **último quadro recebido** (nunca enfileira quadros).
- **Interpolação**: guarda os dois últimos quadros e interpola linearmente as posições pelo tempo de chegada, o que suaviza o movimento quando os quadros chegam a 20 Hz e a tela roda a 60 Hz. (Conceito: latência e suavização no cliente.)
- Raio na tela: `max(raioMínimoPorTipo, raio × escala)`. Mínimos: estrela 6 px, buraco negro 7 px (preto com anel brilhante), planeta 3 px, asteroide 1,5 px.
- **Cor por worker** ligada: o preenchimento usa `WORKER_COLORS[owner]`. Desligada: usa a cor do tipo de corpo.
- **Rastros**: cada corpo guarda as últimas 100 posições, cerca de 5 s com quadros a 20 Hz (só para até 500 corpos; acima disso os rastros são desligados automaticamente). O rastro esmaece do mais antigo para o mais recente; acima de 200 corpos, desenha um ponto a cada dois.
- **Grade do hash espacial** (opcional, desligada por padrão): contorna só as células ocupadas da grade do detector de colisões (lado = 2 × o maior raio do quadro), em cinza claro, e em laranja as que têm candidatos a colisão (outro corpo na mesma célula ou numa vizinha). Usa o quadro recebido, sem interpolar, e fica por cima dos corpos, que com o raio mínimo na tela cobririam as células. As células só ficam legíveis com bastante zoom; com a cor por worker ligada, o laranja se confunde com os corpos do worker laranja.
- Câmera: começa enquadrando todos os corpos; roda do mouse = zoom no ponteiro; botão direito ou do meio arrastando = deslocar; tecla `F` = reenquadrar.
- **Controles de câmera** no canto inferior esquerdo: aproximar, afastar (também `+` e `−`), enquadrar e **seguir o corpo selecionado** (também `C`). Seguir mantém o corpo no centro da tela; mover a câmera com o mouse, desmarcar ou selecionar outro corpo para de seguir.
- **Barra de escala** acima dos controles: o maior comprimento 1, 2 ou 5 × 10ⁿ que cabe em 140 px, com a unidade do cenário.
- **Dica ao passar o mouse** sobre um corpo: id, tipo e massa.
- **Busca** (`Ctrl+K` ou `/`, ou o botão da lupa): procura corpos pelo id (exato, depois prefixo, depois "contém"; até 30 resultados); escolher um seleciona o corpo e centraliza a câmera nele.

### Ferramentas
- **Barra de ferramentas** flutuante no topo do canvas, com ícones, dica e atalho de cada ferramenta: `V` Selecionar, `P` Planeta, `E` Estrela, `A` Asteroide, `B` Buraco negro, `G` Empurrar. O painel esquerdo mostra a ferramenta atual, o slider de massa e a ajuda dela.
- **Selecionar** (ferramenta padrão): clicar num corpo abre o cartão de informações e desenha a órbita prevista (ver "Corpo selecionado"); clicar no vazio ou apertar Esc fecha.
- **Criar (planeta, estrela, asteroide, buraco negro)**: pressionar o botão do mouse define a posição; arrastar define o vetor velocidade (seta desenhada durante o arraste, como um estilingue); soltar envia `spawn`. A escala da velocidade é proporcional à velocidade circular típica do cenário (`√(G·M/r)` em relação ao corpo mais massivo), para que um arraste curto gere órbitas plausíveis.
- **Prévia do estilingue**: durante o arraste, a órbita que o corpo teria se fosse solto naquele momento aparece tracejada na cor do tipo, com um rótulo ("em torno de sun · e = 0,02 · período 1,0 anos", "escapa de sun", "sem corpo dominante"). Usa o mesmo cálculo da órbita prevista do corpo selecionado.
- **Empurrar**: clicar num corpo e arrastar envia `impulse`.
- O slider de massa tem faixas por tipo (planeta: 1e-6 a 1e-2 da massa da estrela principal; estrela: 0,1 a 1; buraco negro: 1 a 10).
- Comandos rejeitados pelo limitador de taxa mostram um aviso discreto ("devagar 🙂"); avisos e erros aparecem empilhados na parte de baixo da tela.
- **Ajuda** (`?` ou o botão do fim da barra): gestos do mouse, ferramentas e tabela de atalhos.

### Universo (cenário, reinício e pausa)
- Lista de cenários (`GET /api/scenarios`) com a descrição do escolhido; **Carregar** troca o universo pelo cenário escolhido e **Reiniciar** recarrega o cenário atual do zero (`POST /api/universe/scenario`). Os dois afetam todos os usuários e pedem confirmação numa janela própria.
- **Pausar/Retomar** (`POST /api/universe/pause|resume`), habilitado só com o universo rodando ou pausado. Pausado, os quadros continuam chegando com o tick parado, e os comandos esperam a retomada.
- Ao trocar de universo (o tick do quadro volta), a câmera reenquadra, os rastros e a seleção são limpos e as unidades do cartão seguem o novo cenário. Universo vazio: câmera padrão (100 px por unidade, centro na origem).
- No universo sem corpos não há velocidade circular de referência: no estilingue, 100 px de seta valem 100 px de tela por unidade de tempo.

### Corpo selecionado
- **Remover**: botão "Remover" no cartão ou tecla Delete enviam `remove`. **Seguir**: botão no cartão ou tecla `C`.
- Anel em volta do corpo e rastro em destaque.
- **Cartão** no canto do canvas, atualizado a cada quadro: tipo, massa (absoluta e relativa à estrela principal), raio, posição, velocidade, cor do worker dono, corpo dominante, distância e elementos da órbita (excentricidade, semieixo maior, período, menor e maior distância) ou "trajetória de escape". Unidades: UA, anos e M☉ no Sistema Solar; nos demais cenários, as do próprio cenário.
- **Órbita prevista**: linha tracejada da órbita kepleriana de dois corpos (órbita osculante) em torno do **corpo dominante**, com um ponto na menor distância. Corpo dominante: entre os corpos mais massivos, do mais próximo ao mais distante, o primeiro ao qual o corpo está preso (energia negativa) e dentro da esfera de Hill dele; senão, a estrela principal. Sem corpo mais massivo (ex.: figura-oito), não há órbita prevista e o cartão explica por quê.

### Painel do cluster
- Dados: `cluster` pelo WebSocket (quando muda e a cada 5 s) e `GET /api/cluster` ao conectar, para não esperar a primeira difusão.
- **Anel de hash**: coroa com os trechos de cada worker na cor dele (cada nó virtual é dono do trecho desde o nó anterior) e os 128 × N nós marcados por pontos; no centro, o número de workers. Quando chega `cluster.rebalanced`, o anel pisca e mostra por 8 s "24% dos corpos mudaram de dono (com hash % N seriam 75%)".
- **Cartão de worker**: cor, id curto (sem o prefixo `worker-`, até 8 caracteres), endereço, corpos atribuídos, barra de tempo, atraso artificial atual, botões **"Lento"** (slider de 0 a 3000 ms, passo de 100 ms, com uma marca no prazo de 2,5 s, e botão Aplicar) e **"Derrubar"** (pede confirmação).
- **Barra de tempo**: cálculo médio do último segundo (de `metrics`) **mais o atraso injetado**, que é o que o tick espera do worker (o tempo de cálculo informado não inclui o atraso). A barra do maior fica vermelha quando há mais de um worker.
- Worker que sai: o cartão fica cinza por 3 s com o motivo e depois some; se ele voltar ao anel antes disso, o cartão cinza some na hora. Motivos traduzidos: `DEADLINE_EXCEEDED` → "prazo de cálculo estourado", `UNAVAILABLE` → "sem conexão".
- Worker removido por prazo estourado volta ao cluster sem atraso (decisão D57).

### Métricas
- Ticks por segundo (média das amostras dos últimos 5 s: com ticks lentos, cada janela de 1 s pega um ou dois ticks), duração média do tick e overhead (tick − maior tempo de cálculo) do último segundo. Com um worker lento, o overhead inclui o atraso injetado, que não entra no tempo de cálculo.
- Gráfico de linha dos últimos 60 s de ticks por segundo, em SVG, com marcadores verticais na entrada (verde) e na saída (vermelho) de workers; a borda direita é a amostra mais recente.

### Eventos
- Mensagens curtas em português, com ícone por categoria: 💥 colisão, 🚀 escape, 🔁 órbita, ➕ worker entrou, ➖ worker saiu, ⚖️ rebalanceamento, ♻️ restaurado ("restaurado do tick N"), ✋ comando de usuário.
- Eventos de órbita e de colisão podem ser muitos (a colisão de galáxias gera ~100 de cada por segundo): os que chegam no mesmo segundo de relógio viram uma linha só, que sobe para o topo ("🔁 12 órbitas completadas", "💥 5 colisões"). Um evento sozinho mantém o texto individual ("🔁 mercury completou a órbita 9").
- **Filtro**: Todos, Comandos (`universe.command-applied`), Cluster (`cluster.*`) ou Universo (os demais), e "só os meus comandos" (`issuedBy` igual ao apelido).

### Exibição
- **Cor por worker** (padrão ligada): corpos, rastros e órbita prevista na cor do worker dono; desligada, na cor do tipo.
- **Rastros**.
- **Grade do hash espacial** (ver "Canvas do universo").

### Barra superior e preferências
- Conexão (gateway), situação do universo, tick, tempo simulado com a unidade do cenário, **ritmo** (tempo simulado por segundo de relógio, medido nos últimos 5 s), corpos, **último checkpoint** ("💾 tick N", de `universe.checkpoint-saved` ou da restauração; os checkpoints não entram no feed, decisão D63), **pessoas conectadas** ao gateway (`GET /api/gateway` a cada 5 s) e apelido.
- Preferências guardadas no navegador (`localStorage`, chave `orbithash.ui`): apelido, ferramenta, slider de massa, cor por worker, rastros, grade do hash espacial, painéis e seções abertos e filtro do feed.

### Coordenador indisponível
- Ao receber `{"type":"coordinator","available":false}`: sobreposição semitransparente "Coordenador indisponível — comandos ficam na fila", mantendo o último quadro visível, e a situação na barra superior vira "coordenador indisponível". A sobreposição não bloqueia o mouse: os comandos continuam sendo enviados e esperam na fila.
- O gateway avisa entre 2 e 2,5 s depois do último quadro (`StalenessMonitor` com limite de 2 s, consultado a cada 500 ms), e manda `available: true` quando os quadros voltam. Uma sessão aberta com o coordenador fora recebe o aviso logo depois da saudação.

### Gateway indisponível
- Se o WebSocket cair, mostra "Reconectando…" e tenta de novo no mesmo gateway. Para usar o outro gateway, abra `:8080` ou `:8081`.

## Paleta (`lib/palette.ts`)

```ts
export const WORKER_COLORS = [
  '#4E79A7', '#F28E2B', '#59A14F', '#E15759',
  '#B07AA1', '#76B7B2', '#EDC948', '#FF9DA7',
];
export const KIND_COLORS = {
  STAR: '#FFD166', PLANET: '#8EC5FF', MOON: '#C9D1D9',
  ASTEROID: '#9C8F80', BLACK_HOLE: '#111111',
};
// Fundo do canvas: #0B1020 (azul-noite). Texto: #E6EDF3.
```

## Acessibilidade e idioma

- Todos os textos da interface em português.
- Cores dos workers acompanhadas do id do worker (não depender só da cor).
- Tamanho mínimo de fonte 13 px; contraste adequado sobre o fundo escuro.
