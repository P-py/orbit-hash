# Como contribuir

Obrigado pelo interesse no OrbitHash! Este guia reúne o que é preciso para preparar o ambiente, escrever código no padrão do projeto e enviar mudanças.

## Ambiente

- **Docker** com Docker Compose v2 é o único requisito para compilar, testar e rodar tudo.
- **JDK 25** e **Node.js 24** são opcionais: sem eles, `scripts/test.sh` roda o Gradle e o `npm` em contêineres.
- Detalhes em [docs/implantacao.md](docs/implantacao.md); estrutura do código em [docs/estrutura-e-build.md](docs/estrutura-e-build.md).

Depois de clonar, configure o repositório:

```bash
git config pull.rebase true
git config rebase.autoStash true
git config rebase.autoSquash true
git config merge.ff only
git config core.hooksPath scripts/git-hooks   # valida as mensagens de commit
```

## Antes de enviar

```bash
./gradlew ktlintFormat     # formata o código Kotlin
scripts/test.sh            # compilação, ktlint, testes e cobertura (Gradle e interface)
```

Uma mudança está pronta quando:

- [ ] compila sem avisos e `scripts/test.sh` passa (cobertura de pelo menos 75% das linhas);
- [ ] o código novo tem testes unitários e KDoc/TSDoc em português;
- [ ] nenhuma versão de biblioteca foi escrita fora de `gradle/libs.versions.toml` (ou de `web/package.json`, na interface);
- [ ] os commits seguem o formato abaixo;
- [ ] a documentação afetada em `docs/` foi atualizada, e decisões de projeto novas foram registradas em [docs/decisoes.md](docs/decisoes.md).

## Fluxo no Git

- A `main` tem histórico **linear** e cada commit passa em `./gradlew check`. Não há commits de merge.
- Contribuições chegam por *pull request* e são integradas com rebase. Nomes de branches em inglês: `<tipo>/<escopo>-<descricao-curta>` (ex.: `fix/worker-reregister`).
- Commits **atômicos**: uma mudança lógica por commit, com o código e os testes juntos. Ajustes em commits ainda não publicados entram com `git commit --fixup` e *autosquash*; commits já publicados na `main` não são reescritos.
- Nunca versione `build/`, `.gradle/`, `.venv/`, `node_modules/`, segredos ou vídeos renderizados.

## Mensagens de commit

Formato: [Conventional Commits](https://www.conventionalcommits.org/) com [gitmoji](https://gitmoji.dev/) escrito como código.

```
<gitmoji> <tipo>(<escopo>): <descrição>

[corpo opcional: o porquê da mudança, linhas de até 100 caracteres]

[rodapé opcional: BREAKING CHANGE: ...]
```

- O gitmoji é o **código entre dois-pontos** (`:sparkles:`), nunca o emoji Unicode.
- Descrição, corpo e rodapé em **inglês**; a descrição no imperativo, em minúsculas, sem ponto final e com até 72 caracteres depois do gitmoji.
- `!` depois do escopo indica quebra de compatibilidade e exige o rodapé `BREAKING CHANGE:`.
- Sem trailers de atribuição automática (como `Co-Authored-By` ou "Generated with ...").

| Gitmoji | Código | Tipo | Quando usar |
|---------|--------|------|-------------|
| 🎉 | `:tada:` | `chore` | Commit inicial |
| ✨ | `:sparkles:` | `feat` | Nova funcionalidade |
| 💄 | `:lipstick:` | `feat` / `style` | Interface web e estilos |
| 🗃️ | `:card_file_box:` | `feat` / `fix` | Migrações e mudanças de banco |
| 🥅 | `:goal_net:` | `feat` / `fix` | Tratamento de erros |
| 🔊 | `:loud_sound:` | `feat` / `chore` | Logs |
| 🐛 | `:bug:` | `fix` | Correção de bug |
| 🚑️ | `:ambulance:` | `fix` | Correção crítica urgente |
| 📝 | `:memo:` | `docs` | Documentação |
| 🎨 | `:art:` | `style` | Formatação ou estrutura sem mudar comportamento |
| ♻️ | `:recycle:` | `refactor` | Refatoração |
| 🚚 | `:truck:` | `refactor` | Mover ou renomear arquivos |
| 🏗️ | `:building_construction:` | `refactor` | Mudança arquitetural |
| 🏷️ | `:label:` | `refactor` | Tipos |
| 🔥 | `:fire:` | `refactor` / `chore` | Remoção de código ou arquivos |
| ⚡️ | `:zap:` | `perf` | Desempenho |
| ✅ | `:white_check_mark:` | `test` | Adicionar ou atualizar testes |
| 🧪 | `:test_tube:` | `test` | Teste que falha de propósito (TDD) |
| 📦️ | `:package:` | `build` | Build e empacotamento |
| 🔨 | `:hammer:` | `build` | Scripts de desenvolvimento |
| ➕ | `:heavy_plus_sign:` | `build` | Adicionar dependência |
| ➖ | `:heavy_minus_sign:` | `build` | Remover dependência |
| ⬆️ | `:arrow_up:` | `build` | Atualizar dependência |
| ⬇️ | `:arrow_down:` | `build` | Rebaixar dependência |
| 🧱 | `:bricks:` | `build` / `chore` | Infraestrutura (Dockerfile, Compose) |
| 🔧 | `:wrench:` | `chore` | Arquivos de configuração |
| 🙈 | `:see_no_evil:` | `chore` | `.gitignore` |
| 👷 | `:construction_worker:` | `ci` | Integração contínua |
| 🔖 | `:bookmark:` | `chore` | Versão ou tag |
| 💥 | `:boom:` | `feat` / `refactor` | Quebra de compatibilidade (com `!`) |
| ⏪️ | `:rewind:` | `revert` | Reverter mudança |

Escopos: `repo`, `build`, `kernel`, `physics`, `contracts`, `coordinator`, `worker`, `scenario`, `detector`, `gateway`, `web`, `docker`, `scripts`, `docs`, `presentation`.

```
:sparkles: feat(coordinator): add consistent hash ring with virtual nodes
:bug: fix(worker): re-register when the heartbeat returns known=false
:lipstick: feat(web): draw the hash ring in the cluster panel
:boom: feat(contracts)!: rename StateFrame owner_color field

BREAKING CHANGE: old gateways no longer color bodies by worker.
```

## Idioma

| Artefato | Idioma |
|----------|--------|
| Documentação, KDoc, TSDoc, comentários e `.proto` | Português |
| Nomes de testes, logs, mensagens de erro e textos da interface | Português |
| Identificadores (classes, funções, pacotes, campos protobuf, rotas) | Inglês |
| Mensagens de commit e nomes de branches | Inglês |

Use acentuação correta e arquivos em UTF-8.

## Código Kotlin

1. Siga as Kotlin Coding Conventions; o ktlint (`ktlint_official`) faz o build falhar com violações.
2. **Zero avisos** de compilação (`-Werror`), exceto no código gerado de `libs/contracts`.
3. Imutabilidade por padrão (`val`, `data class`, coleções somente leitura); mutabilidade só encapsulada em agregados ou laços quentes.
4. Sem `!!` e sem tipos de plataforma Java vazando para o domínio.
5. Identificadores como *value classes* (`BodyId`, `WorkerId`, `UniverseId`, `ScenarioId`).
6. Falhas esperadas como tipos selados com `when` exaustivo; exceções só para erros de programação e invariantes (`require`, `check`).
7. Funções curtas e com uma responsabilidade; mais de 4 parâmetros viram uma `data class`.
8. Sem números mágicos: constantes nomeadas ou propriedades de configuração.
9. Visibilidade mínima: nos módulos `infrastructure`, o padrão é `internal`.
10. Um tipo público de nível superior por arquivo, com o nome do tipo.

## Arquitetura

O projeto segue DDD com arquitetura hexagonal ([docs/arquitetura.md](docs/arquitetura.md)):

1. `domain` e `application` **não** importam Spring, gRPC, protobuf, AMQP nem JDBC.
2. Agregados protegem as próprias invariantes; nada de setters públicos.
3. Portas de saída são interfaces em `application`; os adaptadores ficam em `infrastructure`.
4. Conversão entre protobuf e domínio só em classes `*Mapper` de `infrastructure`, como funções puras.
5. Adaptadores são finos: recebem, convertem, delegam ao caso de uso e convertem de volta.
6. Injeção de dependência por construtor.

## Concorrência, tempo e logs

- Concorrência estruturada: sem `GlobalScope`; componentes de longa duração têm o próprio `CoroutineScope` com `SupervisorJob`, cancelado no desligamento. Sem `runBlocking` fora de `main` e de testes.
- Cálculo em `Dispatchers.Default`; I/O bloqueante em `Dispatchers.IO`.
- O domínio não lê o relógio diretamente: use a porta `TimeSource`. Aleatoriedade só com `Random(seed)` injetado.
- Logs com SLF4J, em português e parametrizados. `INFO` para ciclo de vida; nunca um log por tick em `INFO`.
- Entradas externas (WebSocket, REST, AMQP) são validadas na borda; credenciais só por variáveis de ambiente.

## Interface web

- Projeto em `web/`, fora do Gradle: React + TypeScript (`strict`) + Vite + Mantine. `npm run check` roda tipos, lint (`--max-warnings 0`) e testes com cobertura.
- Versões exatas em `web/package.json`, com o `package-lock.json` versionado.
- Sem `any` e sem `var`. Lógica pura em `src/lib/` (sem React nem DOM); componentes em `src/components/`.
- O estado que muda a cada quadro fica fora do React (`src/state/live.ts`).

## Documentação de código

1. Toda classe, interface, objeto e função `public` ou `internal` tem KDoc em português (TSDoc na interface). A primeira frase é um resumo; depois vêm detalhes, invariantes e o porquê das decisões.
2. `@throws` sempre que a função lança uma exceção esperada. `@param`, `@property` e `@return` só quando acrescentam algo ao nome e ao tipo.
3. Comentários `//` só para o que o código não deixa claro (o porquê, uma restrição externa, um efeito não óbvio).
4. Classes que implementam algoritmos explicam o algoritmo e a complexidade no KDoc.
5. Sem comentários separadores (`// ----------`) e sem comentários que só rotulam o código (`// dado`, `// quando`).
6. `.proto`: comentário em cada `service`, `rpc`, `message` e campo não óbvio. Scripts: cabeçalho com propósito, uso e exemplo.

## Testes

- **Somente testes unitários de lógica** (JUnit 5 + MockK; Vitest na interface). Adaptadores podem ser testados chamando seus métodos diretamente, com dependências substituídas por MockK.
- **Não** use `@SpringBootTest`, *slices* do Spring, Testcontainers, broker ou banco embutido, servidor gRPC *in-process* nem rede real.
- Sem `Thread.sleep` nem relógio real: use `TimeSource` falso e `runTest`. Aleatoriedade sempre com semente fixa.
- Nomes em português, com crases, no padrão `deve <resultado> quando <condição>`. Preparação, ação e verificação separadas por linhas em branco.
- Um comportamento por teste; casos parecidos com `@ParameterizedTest`. `Double` sempre comparado com tolerância explícita.
- Cobertura mínima de **75% das linhas** no relatório agregado do Kover e em `web/src/lib`. Não acrescente exclusões nem testes sem asserções para atingir a meta.

```kotlin
class HashRingTest {
    @Test
    fun `deve mover apenas os corpos do worker removido`() {
        val ring = HashRing.of(workers("w1", "w2", "w3", "w4"))
        val bodies = bodyIds(count = 10_000)
        val before = ring.plan(bodies)

        val after = ring.withoutWorker(WorkerId("w3")).plan(bodies)

        assertEquals(before.indicesOf(WorkerId("w3")).toSet(), movedIndices(before, after))
    }
}
```

## Build

- Gradle com Kotlin DSL, multi-módulo, com convention plugins em `build-logic/`. Configuração repetida vai para um convention plugin.
- Versões só em `gradle/libs.versions.toml`; BOMs gerenciam as bibliotecas sem `version.ref`.
- `./gradlew check` executa compilação, ktlint, testes e a verificação de cobertura.
