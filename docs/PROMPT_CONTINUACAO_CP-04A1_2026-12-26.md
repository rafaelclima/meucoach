# Prompt de continuação — CP-04a1 (interface `CoachLivreAnswerEngine` + proveniência real no `Done`) — 26/12/2026

Use este texto como prompt inicial da próxima sessão no OpenCode.

---

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose, Hilt,
Room, proxy Ktor), no repositório `/home/rafaellima/Projects/meucoach`, branch `dev`. Continue o
plano do Coach Livre com DeepSeek **uma fatia por sessão**; você não é o auditor. Não atravesse
gate. Nesta sessão execute **somente CP-04a1 — interface `CoachLivreAnswerEngine` (eventos atuais +
`Done` com proveniência real do motor que respondeu), sem mudar comportamento** — sem tocar proxy,
schema, motor determinístico, `SPORTS_SCIENCE.md`, `install.sh` ou dependência nova.

**Estado inicial a reconfirmar (não assuma):** rode `git rev-parse HEAD`, `git status --short` e
`git log --oneline -5`. O HEAD esperado é o commit que concluiu CP-03 (`feat(proxy): adiciona rota
do Coach Livre com DeepSeek (CP-03)`, referência local `f4ef1794`), branch `dev`, árvore limpa. Se
houver WIP alheio novo, preserve-o e não o commite junto. CP-03 já está commitado/enviado:
`infra/coach-proxy` com `POST /api/v1/coach/livre/chat` (streaming NDJSON, DeepSeek-only, 116
testes do proxy verdes; canônicos 4.705). O redeploy Dokploy exige **Docker Context Path = `.`**
(contexto na raiz do repo; `docs/RUNBOOK.md` §9.1) — deploy/smoke da rota continuam pré-condição
do CP-08, nada disso é CP-04a1. Gate CP-01 já decidido pelo usuário 0 em 26/12/2026 (“pode avançar
com os achados atuais”): alvo **B — function calling nativo em loop único**, `deepseek-flash`
**non-thinking explícito**, schema completo das 15 tools **sem `strict`**
(`additionalProperties:false`), digest e contexto 32k calibrável. O protocolo completo
pré-registrado do CP-01 (62 cenários + âncora ≥2 runs + rubrica cega n=40) **não** foi executado e
segue pendente para o CP-08; não declare os gates §9.2 completos verdes.

**Premissas que continuam valendo:** default do Coach Livre continua **LOCAL** até o flip nomeado
pós-CP-08 + aceite (P0-2); o app não chama a nuvem nesta fatia; `DEEPSEEK_API_KEY` nunca no
app/APK/`BuildConfig`/`install.sh`/repo/log/prompt; o motor determinístico continua a única
autoridade de treino/plano/carga; as 15 tools continuam read-only; sem schema Room novo; sem
dependência nova; sem dado real/segredo; commits só com pedido explícito do usuário 0.

**Leituras obrigatórias antes de editar (nesta ordem):**

1. `AGENTS.md` — regras vigentes (camadas puras, motor determinístico como única autoridade,
   read-only, sem `fallbackToDestructiveMigration`, sem dado real no repo/CI, Definition of Done,
   Context7 antes de API nova de biblioteca).
2. `docs/PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — premissas não negociáveis
   (P0-1..P0-4) e o item **7. CP-04a1 — Interface (sem mudar comportamento)**.
3. `docs/adr/0099-coach-livre-deepseek-cloud.md` — §2.3 (interface de engine, loop nativo,
   buffer P0-1, proveniência real no `Done`), §2.4 (DP-01/05/06/11/13/14), §2.6 e §7 CP-04a1.
4. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — P0-1, P1-6, P1-7 (interface/
   proveniência/preferência subespecificadas) e a divisão CP-04a1/CP-04a2/CP-04b; e
   `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` §5.1/§5.4/§5.9.
5. `docs/PROGRESS.md` (topo e sessões CP-03/CP-02/CP-01), `docs/ROADMAP.md`,
   `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` §8, `docs/TESTING.md` (contagem canônica
   atual **4.705 `@Test`**; proxy 116) e `docs/RUNBOOK.md` §9.1 (não alterar deploy nesta fatia).
6. Código e testes afetados:
   - `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreEngine.kt` (eventos
     `CoachLivreEvent`, `Done`, `modelId`, `warmUp`, `cancel`, `answer`, emissão do `Done`);
   - `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreBackend.kt` e
     `LiteRtCoachLivreBackend.kt` (referência, sem mudar backend nesta fatia);
   - `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachLivreChatController.kt` (linha ~367:
     hoje grava `CoachProvenance(TRANSPORT_LOCAL, engine.modelId)` fixo);
   - `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachViewModel.kt` (construtor/injeção
     `livreEngine: CoachLivreEngine?` e criação do controller);
   - `app/src/main/kotlin/com/meucoach/app/di/CoachModule.kt` (`provideCoachLivreEngine`);
   - `core/domain/src/main/kotlin/com/meucoach/core/domain/coach/CoachProvenance.kt`
     (`TRANSPORT_LOCAL`/`TRANSPORT_PROXY`, `model`);
   - testes `CoachLivreEngineTest`, `CoachLivreChatViewModelTest`, `CoachLivreProvidersTest`,
     `CoachLivreScreenTest`/`CoachLivreScreenshotTest` e demais referências a `CoachLivreEngine`.

**Contexto já entregue (CP-01 + CP-02 + CP-03):**

- O caminho conversacional local (`CoachLivreEngine`, dois passes JSON) é o único usado pelo app.
  `CoachLivreEvent.Done` hoje é `Done(text, trace, factsTruncated)` e **não** carrega proveniência;
  `CoachLivreChatController.onDone` deriva `CoachProvenance(TRANSPORT_LOCAL, engine.modelId)` fixo.
  `CoachLivreChatController` exige o tipo concreto `CoachLivreEngine`; `CoachViewModel` injeta
  `CoachLivreEngine?`; `CoachModule.provideCoachLivreEngine` retorna `CoachLivreEngine`.
- `core:coach-contract` já tem `CLOUD_SYSTEM`/`CLOUD_VERSION`, `cloudToolsJson()` das 15 tools
  (`additionalProperties:false`, sem `strict`), fingerprint `9122b301…`, `CoachLivreCloudProtocol`
  NDJSON fechado (`text_delta|tool_calls|done|error`, com o bugfix do `}` excedente no `done`).
- `core:domain/coach/chat` já tem `CloudContextPlanner`/`CloudContextBudget`, `CloudMessage`/
  `CloudMessageJson`/`CloudPassback` e `CloudFact`/`CloudGroundingFacts` (CP-02), mas nada disso
  deve ser ligado ao app nesta fatia (é CP-04a2/b/06a/07).
- O proxy já tem a rota `/api/v1/coach/livre/chat` (CP-03, commitada/enviada), mas **não** existe
  cliente/engine DeepSeek no app. CP-04a1 não cria cliente HTTP, não chama a nuvem, não muda o
  roteamento nem a UI.

**Tarefa desta sessão — somente CP-04a1 (interface + proveniência real no `Done`):**

1. **Extrair `CoachLivreAnswerEngine`** (em `app/src/main/kotlin/com/meucoach/app/coach/litert/`
   ou pacote equivalente junto do engine local, para diff mínimo) com a superfície atual usada
   pelo controller/ViewModel:
   - `val modelId: String`;
   - `suspend fun warmUp()`;
   - `fun cancel()`;
   - `fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent>`.
   Os eventos continuam `CoachLivreEvent` (`Preparing`, `Planning`, `ToolStarted`, `ToolFinished`,
   `Generating`, `TextDelta`, `Done`, `Cancelled`, `Error`), **mas `CoachLivreEvent.Done` passa a
   carregar a proveniência real do motor que respondeu** (ex.: `val provenance: CoachProvenance`,
   não nulo, usando o tipo puro de `core:domain`), mantendo `text`, `trace` e `factsTruncated`.
   Não reintroduzir campos de payload, argumentos, resultados ou reasoning nos eventos (D-11/D-03).
2. **`CoachLivreEngine` local implementa `CoachLivreAnswerEngine` sem mudar comportamento:**
   mesma máquina de dois passes, mesmos tetos/rodadas/deadline/cancelamento/BUSY/erros tipados,
   mesmos eventos e texto; ao emitir `Done`, preencher a proveniência real
   `CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, modelId)`. `warmUp`, `cancel`, `modelId` e
   `answer` mantêm o comportamento atual. Sem backend novo, sem rede.
3. **Controller/ViewModel/DI dependem da interface:**
   - `CoachLivreChatController` recebe `CoachLivreAnswerEngine` (não o concreto) e em `onDone`
     persiste/usa a proveniência de `event.provenance` em `recordChatCoachTurn(...)`, removendo a
     derivação fixa `CoachProvenance(TRANSPORT_LOCAL, engine.modelId)`; o estado `Done` da UI e o
     badge continuam com o mesmo comportamento visual para respostas locais (podem permanecer os
     campos atuais; a proveniência já vem persistida na mensagem). Não alterar UI/goldens sem
     necessidade; se tocar, justificar e revisar visualmente.
   - `CoachViewModel` injeta/recebe `CoachLivreAnswerEngine?` (mantendo o teste que constrói sem
     engine → `livreActive=false`), e `CoachModule` fornece o engine local como
     `CoachLivreAnswerEngine` (provider/bind Hilt; verificar que a injeção continua resolvendo
     uma única instância e que `CoachLivreProvidersTest`/construção de testes seguem verdes).
   - O controller não deve conhecer LiteRT/DeepSeek; a interface vive na camada de engine do app
     e só usa tipos de `coach.litert` atuais + `CoachProvenance` puro de `core:domain`.
4. **Invariância de comportamento:** para o caminho local, respostas, trace, `factsTruncated`,
   erros, cancelamento, retry sem novo `YOU`, persistência única de `COACH/CHAT` e proveniência
   `local` + `modelId` continuam idênticos. A suíte existente deve ficar verde **sem retoques de
   assert** (ajustes de compilação/construção permitidos; não reduzir cobertura, não trocar
   asserções por equivalentes mais fracos). Default continua LOCAL; nenhuma chamada de nuvem.
5. **Testes (TDD vermelho→verde quando possível):**
   - provar que `CoachLivreEngine` implementa `CoachLivreAnswerEngine` e que `Done.provenance` é
     `CoachProvenance(TRANSPORT_LOCAL, backend.modelId)` (ex.: `CoachLivreEngineTest` ou novo teste
     de interface);
   - provar no controller (com fake de `CoachLivreAnswerEngine`, sem rede/DeepSeek, dados
     sintéticos) que a proveniência persistida vem de `Done.provenance` e não é derivada fixa do
     engine — ex.: fake emite `Done` com `CoachProvenance(TRANSPORT_PROXY, "deepseek-flash")` e o
     turno persistido guarda exatamente essa proveniência (contrato do CP-04a2);
   - provar injeção/DI pelo tipo `CoachLivreAnswerEngine` e que o provider entrega o engine local;
   - manter os testes existentes de `CoachLivreEngineTest`, `CoachLivreChatViewModelTest`,
     `CoachLivreProvidersTest`, `CoachLivreScreenTest`/screenshot verdes sem mudar asserts.
6. **Documentação/gates:** atualizar `docs/PROGRESS.md` (sessão CP-04a1, comandos/durações/resultados
   reais), `docs/TESTING.md` (nova contagem canônica de `@Test` a partir do baseline **4.705**;
   o contador de `tools/check_docs.py` inclui `app/src/test`) e `docs/ROADMAP.md`/ADR 0099 se o
   estado mudar; rodar `python3 tools/check_docs.py` e `git diff --check`. Rodar os testes focados
   da fatia + `./gradlew spotlessCheck --no-parallel` + `./gradlew :app:assembleDebug --no-parallel`
   (e `./gradlew check --no-parallel` se o ambiente permitir; se um teste alheio flaky falhar sob
   carga, provar isolado e registrar sem afrouxar gate). `spotlessApply` antes da rodada final se
   necessário. Nada commitado sem pedido explícito.

**Não fazer nesta sessão:**

- Não implementar `DeepSeekCoachLivreEngine`, cliente HTTP/NDJSON, parser SSE, loop de tools
  remoto, streaming no app, guardião D-03, `RoutingCoachLivreEngine`, preferência AUTO/LOCAL,
  UI de escolha, `CloudContextPlanner` no app ou qualquer integração com o proxy (CP-04a2, CP-04b,
  CP-05, CP-06, CP-07). Não alterar `infra/coach-proxy`, `core/coach-contract`,
  `core:domain/coach/chat/Cloud*` nem `install.sh`.
- Não mudar default para nuvem (default LOCAL até o flip nomeado pós-CP-08 + aceite, P0-2), não
  colocar `DEEPSEEK_API_KEY` no app/APK/`BuildConfig`/`install.sh`/repo/log, não remover
  `infra/coach-proxy`, legado ou `COACH_LOCAL_ROUTING` (limpeza só com inventário/fatia próprios).
- Não tocar `core:data`, schema Room v34, motor determinístico/prescrição, `SPORTS_SCIENCE.md`,
  `app/src/debug`/`testDebug` (harness do CP-01), nem adicionar dependência.
- Não usar dados reais de saúde, não ler/imprimir `.env` real/segredos/`fixtures/private/`/
  `docs/private/`, não chamar API paga/DeepSeek em CI ou teste; usar fakes/servidores falsos.
- Não atravessar o gate CP-04a1/CP-04a2: pare ao final desta fatia sem iniciar CP-04a2.

**Ao final, apresente:** o que mudou (arquivos e contrato da interface/proveniência), comandos e
resultados reais (duração inclusa), o que ficou pendente e o **próximo passo exato: CP-04a2** —
cliente HTTP do app (`HttpURLConnection` + `org.json`/builders manuais, sem dependência nova) e
`DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` com loop de function calling nativo
(non-streaming primeiro, validação `CoachToolArguments`, `trace` D-11, erros tipados mapeados),
mantendo default LOCAL e sem iniciar CP-04b/CP-05 — e **pare** sem iniciar a próxima fatia.
