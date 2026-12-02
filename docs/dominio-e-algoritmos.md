# Domínio e algoritmos

Regras de domínio e algoritmos do OrbitHash: física, hash consistente, pertencimento ao cluster, ordenação dos comandos, o laço de ticks, a detecção de eventos e os cenários. Cada seção termina com o que os testes unitários verificam.

---

## 1. Física (`libs/physics`)

### 1.1 Tipos básicos

| Tipo | Definição | Observações |
|------|-----------|-------------|
| `Vector2(x: Double, y: Double)` | `data class` imutável | Operadores `plus`, `minus`, `times(Double)`, `div(Double)`, `unaryMinus`; `length()`, `lengthSquared()`, `normalized()`, `dot()`, `isFinite()` |
| `BodyKind` | `enum`: `STAR`, `PLANET`, `MOON`, `ASTEROID`, `BLACK_HOLE` | |
| `Body` | `id: BodyId`, `kind`, `name`, `mass`, `radius`, `position`, `velocity`, `createdBy` | Invariantes: `mass > 0`, `radius > 0`, posição e velocidade finitas (`require`) |
| `PhysicsParams` | `g: Double`, `dt: Double`, `softening: Double` | Invariantes: `g > 0`, `dt > 0`, `softening >= 0` |

Para desempenho, o cálculo de forças trabalha com **arrays primitivos** (`DoubleArray`) e não com listas de `Body`:

```kotlin
/** Visão "estrutura de arrays" (SoA) do universo usada no cálculo de forças. */
class BodyArrays(val xs: DoubleArray, val ys: DoubleArray, val masses: DoubleArray)
```

### 1.2 Gravidade com amortecimento (*softening*)

Aceleração sobre o corpo *i*:

$$\vec a_i = \sum_{j \ne i} G\, m_j \frac{\vec r_j - \vec r_i}{\left(|\vec r_j - \vec r_i|^2 + \varepsilon^2\right)^{3/2}}$$

O termo ε (*softening*) evita acelerações infinitas quando dois corpos se aproximam demais.

```kotlin
object GravityKernel {
    /**
     * Calcula a aceleração dos corpos de índice [targets] considerando todos os corpos de [bodies].
     * O resultado é escrito em [out] (`VectorArrays(xs, ys)`) na mesma ordem de [targets] (decisão [D17](decisoes.md)).
     */
    fun accelerations(bodies: BodyArrays, targets: IntArray, params: PhysicsParams, out: VectorArrays)
}
```

Requisitos de implementação:
- Laço interno sem alocação de objetos (sem `Vector2` no laço quente).
- A ordem de soma para um dado corpo *i* deve ser sempre `j = 0 .. n-1`, pulando `j == i`. Isso garante que **calcular particionado dá resultado bit a bit idêntico** a calcular tudo de uma vez.

### 1.3 Integrador leapfrog KDK (kick-drift-kick)

Por tick, com `a(t)` conhecida do tick anterior:

1. `v(t + dt/2) = v(t) + a(t) · dt/2` (meio *kick*)
2. `x(t + dt) = x(t) + v(t + dt/2) · dt` (*drift*)
3. `a(t + dt) = F(x(t + dt))` ← **esta é a etapa distribuída entre os workers**
4. `v(t + dt) = v(t + dt/2) + a(t + dt) · dt/2` (meio *kick*)

As acelerações do passo 3 ficam guardadas no `Universe` para o próximo tick. Ao carregar um cenário ou checkpoint, as acelerações iniciais são calculadas uma vez (também de forma distribuída) antes do primeiro tick.

O leapfrog é **simplético**: a energia oscila, mas não deriva. Isso é essencial para órbitas estáveis por muito tempo.

### 1.4 Grandezas de diagnóstico

- Energia cinética: Σ ½ mᵢ vᵢ²
- Energia potencial (com softening): −Σ_{i<j} G mᵢ mⱼ / √(rᵢⱼ² + ε²)
- Momento linear total: Σ mᵢ vᵢ
- Centro de massa: Σ mᵢ rᵢ / Σ mᵢ

### 1.5 Hash espacial (`SpatialHashGrid`)

Grade uniforme com células de lado `cellSize`. A chave da célula é um `Long`:

```kotlin
fun cellKey(cx: Int, cy: Int): Long = (cx.toLong() shl 32) or (cy.toLong() and 0xFFFF_FFFFL)
// cx = floor(x / cellSize).toInt(), cy = floor(y / cellSize).toInt()
```

- `SpatialHashGrid.build(xs, ys, cellSize)`: cria a grade (imutável) inserindo o índice de cada corpo na célula correspondente (decisão [D19](decisoes.md)).
- `candidatePairs()`: para cada corpo, examina a própria célula e as 8 vizinhas, gerando pares `(i, j)` com `i < j`, sem repetir pares.
- O chamador usa `cellSize = 2 × maior raio` (mínimo `1e-6`), o que garante que dois corpos em contato estejam em células iguais ou vizinhas.

### 1.6 Testes — física

| Teste | Critério |
|-------|----------|
| Operações de `Vector2` | Resultados exatos em casos simples; `normalized()` de vetor nulo lança `IllegalArgumentException` |
| Invariantes de `Body` e `PhysicsParams` | Massa ≤ 0, raio ≤ 0 ou valores `NaN`/infinitos lançam `IllegalArgumentException` |
| Dois corpos de massas iguais | Acelerações com módulos iguais e sentidos opostos (tolerância `1e-12`) |
| Valor da aceleração | Bate com a fórmula analítica para 2 corpos com softening (tolerância `1e-12`) |
| **Particionado = completo** | Para 200 corpos aleatórios (semente fixa), calcular em 1 partição ou em 4 partições disjuntas dá resultado **idêntico** (`assertContentEquals`) |
| Conservação de momento | 50 corpos, 1.000 passos: variação relativa do momento total < `1e-8` |
| Conservação de energia | Órbita circular de 2 corpos (G = 1, M = 1, m = 1e-6, r = 1), `dt = T/1000`, 10 períodos: deriva relativa de energia < `1e-4` e raio dentro de ±1% |
| Figura-oito | Após um período (T ≈ 6,32591398), as posições voltam às iniciais com erro < `1e-2` |
| Hash espacial: encontra contato | Dois corpos sobrepostos geram exatamente 1 par |
| Hash espacial: fronteira | Corpos sobrepostos em células vizinhas (inclusive coordenadas negativas) são encontrados |
| Hash espacial: sem falsos pares distantes | Corpos a mais de 2 células de distância nunca formam par candidato |

---

## 2. Hash consistente (`HashRing`, contexto Simulação)

### 2.1 Função de hash

`hash64(texto)`: **FNV-1a 64 bits** sobre os bytes UTF-8, seguido do **finalizador `fmix64` do MurmurHash3** para melhorar o efeito avalanche:

```kotlin
fun fnv1a64(bytes: ByteArray): Long {
    var h = -0x340d631b7bdddcdbL          // 0xcbf29ce484222325 (offset basis)
    for (b in bytes) { h = h xor (b.toLong() and 0xff); h *= 0x100000001b3L }  // FNV prime
    return h
}
fun fmix64(k0: Long): Long {
    var k = k0
    k = k xor (k ushr 33); k *= -0xae502812aa7333L        // 0xff51afd7ed558ccd
    k = k xor (k ushr 33); k *= -0x3b314601e57a13adL      // 0xc4ceb9fe1a85ec53
    k = k xor (k ushr 33); return k
}
fun hash64(text: String): Long = fmix64(fnv1a64(text.encodeToByteArray()))
```

Fica em `libs/shared-kernel` (`dev.orbithash.kernel.hashing`).

### 2.2 Anel

- Cada worker ocupa `V = 128` nós virtuais nas posições `hash64("$workerId#$k")`, com `k = 0 .. V-1`.
- O anel é um `LongArray` ordenado (comparação **com sinal**, de forma consistente) e um array paralelo com o `WorkerId` de cada posição.
- Dono de um corpo: primeiro nó virtual com posição `>= hash64(bodyId)`. Se não houver, volta ao índice 0. A busca é binária (`binarySearch`).
- O anel é **imutável**: `withWorker(id)` e `withoutWorker(id)` retornam um anel novo.
- Ângulo de um ponto para a interface: `(posição.toULong().toDouble() / 2^64)`, no intervalo `[0, 1)`.

### 2.3 Plano de partições e rebalanceamento

```kotlin
data class PartitionPlan(val byWorker: Map<WorkerId, IntArray>)   // índices dos corpos no tick atual
fun HashRing.plan(bodyIds: List<BodyId>): PartitionPlan
fun rebalanceStats(before: HashRing, after: HashRing, bodyIds: List<BodyId>): RebalanceStats
data class RebalanceStats(val moved: Int, val total: Int, val movedIfModulo: Int)
```

`movedIfModulo` calcula quantos corpos mudariam de dono se a atribuição fosse `workersOrdenados[hash64(bodyId).mod(N)]`. É a comparação didática mostrada na interface.

### 2.4 Testes — hash consistente

| Teste | Critério |
|-------|----------|
| `hash64` determinístico | Mesmo texto → mesmo valor; vetores conhecidos (calcule e fixe 3 valores no teste) |
| Todos os corpos têm dono | Plano cobre todos os índices exatamente uma vez |
| Anel vazio | `plan` lança `IllegalStateException` com mensagem clara |
| Balanceamento | 4 workers, 10.000 corpos: cada worker recebe entre 15% e 35% |
| Adição mínima | De 4 para 5 workers: fração movida ≤ 30% **e** todos os corpos movidos vão para o worker novo |
| Remoção mínima | Remover 1 de 4 workers: só os corpos do removido mudam de dono |
| Módulo é pior | De 4 para 5 workers: `movedIfModulo > moved` |
| Ângulos | Todos os ângulos dos nós virtuais em `[0, 1)` |

---

## 3. Pertencimento ao cluster (`WorkerRegistry` + `FailureDetector`)

- `WorkerMember(id, address(host, port), incarnation, registeredAt, lastHeartbeatAt, status, artificialDelayMs)`.
- `status`: `ALIVE` ou `DEAD`. Um worker `DEAD` é removido do anel e do registro após a publicação do evento.
- **Registro**: `register(id, address, incarnation, now)`. Se já existir o mesmo `id` com outra `incarnation`, o registro antigo é substituído (o worker reiniciou).
- **Heartbeat**: `heartbeat(id, incarnation, now)` retorna `known = false` se o worker não está registrado ou a `incarnation` é diferente. Nesse caso o worker deve se registrar de novo.
- **Detecção por tempo**: `sweep(now)` marca como `DEAD` quem está sem heartbeat há mais de `deadAfter = 3000 ms`.
- **Detecção por falha de chamada**: `markDead(id, reason)` é chamado pelo caso de uso do tick quando `ComputeForces` falha ou estoura o prazo.
- O tempo vem de uma porta `TimeSource` (`fun nowMillis(): Long`) para os testes controlarem o relógio.

### Testes

| Teste | Critério |
|-------|----------|
| Registro novo | Aparece como `ALIVE` e entra no anel |
| Re-registro com outra incarnation | Substitui o anterior sem duplicar |
| Heartbeat de desconhecido | Retorna `known = false` |
| Expiração | Com o relógio falso avançado 3001 ms sem heartbeat, `sweep` marca `DEAD` |
| Heartbeat renova | Heartbeat em t = 2500 ms impede a expiração em t = 3500 ms |
| `markDead` | Remove imediatamente e retorna o motivo |

---

## 4. Ordenação dos comandos (`CommandSequencer`)

- `offer(command: UserCommand): Long` atribui `seq = contador.incrementAndGet()` e armazena. É thread-safe.
- `drain(): List<SequencedCommand>` retorna e remove todos os pendentes **em ordem crescente de `seq`**.
- `restore(lastSeq: Long)` ajusta o contador após um checkpoint.
- Comandos (`sealed interface UserCommand`):
  - `SpawnBody(kind, mass, position, velocity, name?)`: cria um corpo com `id = "u-$seq"`. Rejeita se o universo já tiver `maxBodies` (padrão 3.000 no modo interativo).
  - `ApplyImpulse(bodyId, deltaV)`: soma `deltaV` à velocidade. Se o corpo não existe, o comando é **rejeitado sem erro fatal** (gera o evento `command-applied` com `accepted = false` e o motivo).
  - `RemoveBody(bodyId)`.
- Limites validados no domínio: massa em `(0, 1e6]`; `|deltaV| ≤ 50` (unidades do cenário); posições finitas.

### Testes

| Teste | Critério |
|-------|----------|
| Ordem | 1.000 comandos oferecidos por 8 threads concorrentes: `drain` devolve 1.000 itens com `seq` estritamente crescente e sem buracos |
| Restauração | Após `restore(41)`, o próximo `seq` é 42 |
| Comando inválido | Impulso em corpo inexistente gera resultado `Rejected` com motivo |
| Limite de corpos | `SpawnBody` além do máximo é rejeitado |

---

## 5. Agregado `Universe` e caso de uso do tick

### 5.1 `Universe` (domínio do coordinator)

Estado: `universeId`, `scenarioId`, `tick: Long`, `simTime: Double`, `params`, lista ordenada de `Body`, acelerações atuais (`DoubleArray` ax/ay), `lastCommandSeq`, `runState` (`RUNNING`, `PAUSED`, `WAITING_FOR_WORKERS`).

Operações (todas validam invariantes e retornam `DomainEvent`s quando aplicável):
- `apply(commands: List<SequencedCommand>): List<CommandOutcome>`
- `halfKickAndDrift()`
- `arrays(): BodyArrays` (posições após o *drift*)
- `finalKick(ax, ay)`: aplica o segundo meio *kick*, guarda as acelerações, faz `tick++` e `simTime += dt`
- `snapshot(): UniverseSnapshot` e `Universe.restore(snapshot)`

### 5.2 `RunTickUseCase` (application do coordinator)

Pseudocódigo:

```
suspend fun execute(): TickReport {
    if (universe.runState != RUNNING) return TickReport.idle(...)
    val outcomes = universe.apply(sequencer.drain())          // publica command-applied
    universe.halfKickAndDrift()
    var ring = cluster.ring()
    if (ring.isEmpty()) { universe.runState = WAITING_FOR_WORKERS; return ... }
    var plan = ring.plan(universe.bodyIds())
    val result = AccelerationBuffer(universe.size)
    repeat(MAX_ATTEMPTS = 3) {
        val partial = forcePort.compute(plan, universe.arrays(), universe.params, deadline)
        result.merge(partial.successes)
        if (partial.failures.isEmpty()) break
        partial.failures.forEach { cluster.markDead(it.workerId, it.reason) }   // publica worker-left + rebalanced
        ring = cluster.ring()
        if (ring.isEmpty()) { suspende; return ... }
        plan = ring.plan(somente os índices ainda sem resultado)
    }
    check(result.isComplete())
    universe.finalKick(result.ax, result.ay)
    metrics.record(...)
    if (deveDifundir) statePort.publish(frame)                   // no máximo 20 Hz
    if (universe.tick % 100 == 0L) checkpointPort.save(universe.snapshot())   // assíncrono, sem bloquear o tick
    return report
}
```

> **Ajuste na implementação (decisão [D22](decisoes.md))**: o anel é verificado **antes** de `halfKickAndDrift()`; se todos os workers falharem no meio do passo (ou as tentativas se esgotarem), `universe.abortStep()` desfaz o *meio kick* e o *drift*, e o tick não avança.

### 5.3 Prazos e workers lentos

- Prazo de `ComputeForces`: `2500 ms` (configurável em `orbithash.coordinator.compute-deadline`).
- Atraso artificial permitido na interface: `0 .. 3000 ms`. **Ponto didático**: com atraso abaixo do prazo, o worker é só lento e segura o universo inteiro. Acima do prazo, ele passa a ser tratado como **falho**. "Lento demais é indistinguível de morto." O worker removido volta ao cluster no heartbeat seguinte (`known = false`) já sem atraso (decisão D57); sem isso, ele cairia de novo a cada tick.

### 5.4 Testes — coordinator

Todos com portas falsas (MockK `coEvery` ou implementações em memória):

| Teste | Critério |
|-------|----------|
| Tick feliz | 2 workers falsos que calculam com o `GravityKernel` real: posições finais iguais às de uma simulação local de referência |
| Falha de 1 worker | Partições órfãs recalculadas pelo outro; resultado igual ao de referência; `markDead` chamado; evento `rebalanced` publicado |
| Todos falham | Estado vira `WAITING_FOR_WORKERS`; tick não avança |
| Comandos aplicados antes do *drift* | Corpo criado no tick T aparece já no cálculo de forças do tick T |
| Difusão limitada | Com ticks a 60 Hz e relógio falso, no máximo 20 quadros publicados por segundo |
| Checkpoint | `save` chamado nos ticks 100, 200…; falha no `save` não interrompe o tick (só registra no log) |
| Pausado | Com `PAUSED`, o tick não chama `forcePort` |

---

## 6. Event-detector (contexto Observação)

Entrada: cada `StateFrame` (posições, velocidades, massas, raios, ids).

| Detector | Regra | Evento |
|----------|-------|--------|
| `CollisionDetector` | Pares candidatos do `SpatialHashGrid`; colisão se `dist² < (rᵢ + rⱼ)²`. Um par só é reportado de novo após 60 ticks (*cooldown*). | `universe.collision` (ids, posição média, velocidade relativa) |
| `EscapeDetector` | Em relação ao centro de massa do sistema: energia específica `v²/2 − G·M_total/r > 0` **e** `r > escapeRadius` (vem do cenário; padrão 50 unidades). Reporta uma vez por corpo. | `universe.escape` |
| `OrbitTracker` | Corpo de referência = o mais massivo. Para cada corpo com massa < 1% da referência, acumula a variação de ângulo (`atan2`, desembrulhando saltos de ±π). A cada volta de ±2π acumulada, emite evento e subtrai 2π. | `universe.orbit` (id, número da volta, período em tempo simulado) |

Os detectores são **classes de domínio puras**, alimentadas com arrays. O estado entre quadros (*cooldowns*, ângulos acumulados) fica dentro do detector.

### Testes

- Colisão: dois corpos se aproximando geram exatamente 1 evento, sem repetir dentro do cooldown.
- Escape: corpo com velocidade acima da de escape, além do raio, gera evento uma única vez; corpo em órbita circular nunca gera.
- Órbita: corpo em órbita circular amostrada em 40 quadros por volta gera 1 evento por volta, com período medido dentro de ±5% do analítico.

---

## 7. Cenários (contexto Catálogo, scenario-service)

Todos os geradores são **determinísticos** (mesma semente → mesmo universo) e usam `kotlin.random.Random(seed)`.

| id | Nome | Unidades / parâmetros | Composição |
|----|------|------------------------|------------|
| `sistema-solar` | Sistema Solar | UA, anos, massas solares; `G = 4π²`; `dt = 0.002`; `ε = 0.001`; `escapeRadius = 60` | Sol (m = 1, raio didático 0,08) + 8 planetas em órbitas circulares (tabela abaixo) + 150 asteroides entre 2,2 e 3,2 UA (m = 1e-10, raio 0,006). Ângulos iniciais sorteados pela semente. Velocidade do Sol ajustada para momento total zero. |
| `estrelas-binarias` | Estrelas binárias | `G = 1`, `dt = 0.002`, `ε = 0.01` | 2 estrelas (m = 1, separação 1, órbita circular mútua) + 6 planetas circumbinários em r = 3 … 5,5 |
| `vazio` | Vazio | iguais ao `sistema-solar` (`G = 4π²`, `dt = 0.002`, `ε = 0.001`, `escapeRadius = 60`) | Nenhum corpo; o usuário cria estrelas e planetas com as ferramentas. |
| `figura-oito` | Figura-oito (3 corpos) | `G = 1`, `dt = 0.001`, `ε = 0` | Três corpos de massa 1. r₁ = (−0,97000436, 0,24308753), r₂ = −r₁, r₃ = (0, 0); v₃ = (−0,93240737, −0,86473146), v₁ = v₂ = −v₃/2 |
| `colisao-de-galaxias` | Colisão de galáxias | `G = 1`, `dt = 0.01`, `ε = 0.5`, `escapeRadius = 200` | 2 discos com buraco negro central (m = 1000) e N/2 estrelas (m = 0,01) em r ∈ [1, 10] com velocidade circular; discos em (−30, −8) e (30, 8) com velocidades (1,5; 0) e (−1,5; 0). N padrão = 1000. |
| `nuvem-protoplanetaria` | Nuvem protoplanetária | `G = 1`, `dt = 0.005`, `ε = 0.05` | Estrela central (m = 1000) + N corpos (m = 0,001) num anel r ∈ [5, 40], velocidade circular com ruído de ±5%. N padrão = 800. |
| `benchmark` | Benchmark (cenário de carga) | igual à nuvem | Igual à `nuvem-protoplanetaria` com N informado (500 a 10.000) e semente fixa 42 |

Planetas do `sistema-solar` (semieixo em UA; massa em massas solares; raio didático):

| Planeta | a | m | raio |
|---------|---|---|------|
| Mercúrio | 0,387 | 1,66e-7 | 0,02 |
| Vênus | 0,723 | 2,45e-6 | 0,03 |
| Terra | 1,000 | 3,00e-6 | 0,03 |
| Marte | 1,524 | 3,23e-7 | 0,025 |
| Júpiter | 5,203 | 9,55e-4 | 0,06 |
| Saturno | 9,537 | 2,86e-4 | 0,055 |
| Urano | 19,19 | 4,37e-5 | 0,045 |
| Netuno | 30,07 | 5,15e-5 | 0,045 |

Velocidade circular: `v = √(G·M/r)`, perpendicular ao vetor posição, sentido anti-horário. Com amortecimento, os geradores usam a velocidade circular da força amortecida, `v² = G·M·r² / (r² + ε²)^(3/2)` (decisão D64).

Detalhes dos cenários que a tabela não fixa (decisão D64):

- `estrelas-binarias`: estrelas com raio 0,1 e velocidade `√(G·m / 2d) ≈ 0,707`; planetas com massa 1e-5 e raio 0,04; a semente sorteia a orientação do par e os ângulos; a velocidade das estrelas é corrigida para o momento total ser zero; `escapeRadius = 50`.
- `colisao-de-galaxias`: N é o número de estrelas (N + 2 corpos); com N ímpar, o primeiro disco leva a estrela a mais. Buracos negros com raio 0,6 e estrelas com raio 0,08.
- `nuvem-protoplanetaria`: estrela com raio 1; corpos do tipo asteroide com raio 0,1; velocidade da estrela ajustada para momento total zero; `escapeRadius = 120`.
- `benchmark`: N padrão 2000, limitado a 500 .. 10.000; a semente pedida é ignorada.

> Os raios são **didáticos** (muito maiores que os reais) para os corpos ficarem visíveis e as colisões acontecerem. Isso está documentado e é intencional.

### Testes

- Mesma semente → snapshots idênticos; sementes diferentes → posições diferentes.
- `sistema-solar`: momento total ≈ 0 (< `1e-12`); 9 + 150 corpos.
- `figura-oito`: valores iniciais exatos da tabela.
- `vazio`: nenhum corpo, com os parâmetros do `sistema-solar`.
- `colisao-de-galaxias` e `nuvem` respeitam o N pedido e os limites de raio.
- `estrelas-binarias`: separação 1, momento total ≈ 0; `benchmark`: semente fixa e N limitado.
- Cenário inexistente → erro de domínio `ScenarioNotFound`.

---

## 8. Gateway (contexto Interação)

| Componente | Regra | Testes |
|------------|-------|--------|
| `RateLimiter` | Balde de fichas por sessão: capacidade 4, reposição de 1 ficha a cada 250 ms, com relógio injetado | Rajada de 4 passa, a 5ª é bloqueada; após 250 ms passa mais uma |
| `CommandValidator` | Valida tipo, massa, corpo-alvo não vazio, números finitos, apelido com 1 a 24 caracteres `[\p{L}\p{N} _-]` | Casos válidos e inválidos (parametrizados) |
| `FrameEncoder` | Converte `StateFrame` (protobuf) em JSON compacto ([contratos](contratos.md), §7.2) | Campos e ordem corretos para um quadro pequeno conhecido |
| `StalenessMonitor` | Se não chega quadro há mais de 2 s, publica `coordinatorAvailable = false` para os navegadores | Relógio falso: 1,9 s → disponível; 2,1 s → indisponível |
