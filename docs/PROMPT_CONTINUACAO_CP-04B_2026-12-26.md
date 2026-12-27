# Prompt de continuação — CP-04b (streaming NDJSON no app + buffer do turno final) — 26/12/2026

Use este texto como prompt inicial da próxima sessão no OpenCode.

---

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose, Hilt,
Room, proxy Ktor), no repositório `/home/rafaellima/Projects/meucoach`, branch `dev`. Continue o
plano do Coach Livre com DeepSeek **uma fatia por sessão**; você não é o auditor. Não atravesse
gate. Nesta sessão execute **somente CP-04b — streaming NDJSON incremental no cliente/engine do
app + buffer do turno final atrás da costura do CP-07 (deltas só pós-buffer; texto de rodada de
tool nunca vira `TextDelta`; cancelamento sem persistir parcial; retry sem novo `YOU`)** — sem
mudar default/roteamento/UI/DI e sem tocar proxy, contrato compartilhado, domínio, schema, motor
determinístico, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug` ou dependência nova.

**Estado inicial a reconfirmar (não assuma):** rode `git rev-parse HEAD`, `git status --short` e
`git log --oneline -5`. O HEAD esperado é o commit que concluiu CP-04a2
(`feat(coach): adiciona cliente HTTP e engine DeepSeek com loop nativo (CP-04a2)`), branch `dev`,
árvore limpa (o prompt desta sessão pode estar não rastreado — preserve-o sem commitar). Se houver
WIP alheio novo, preserve-o e não o commite junto. CP-04a2 já está commitado/enviado: no app,
`app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekLivreClient.kt` e
`DeepSeekCoachLivreEngine.kt` atrás de `CoachLivreAnswerEngine` (`app/coach/litert`), com
`CoachLivreResultRenderer` extraído do engine local sem mudar comportamento; loop nativo
non-streaming-para-fora com tetos 8 chamadas/4 rodadas + resposta final/60 s, validação
`CoachToolArguments`, passback `CloudMessage`/`CloudPassback` verbatim, `trace` D-11,
`factsTruncated`, seam `CoachLivreFinalTurnGate` pass-through (buffer P0-1: `Generating` → um
`TextDelta` final → `Done` com `CoachProvenance(TRANSPORT_PROXY, model do done)`), erros mapeados
para `CoachLivreErrorKind` existente; testes `DeepSeekLivreClientTest` (11),
`DeepSeekCoachLivreEngineTest` (25) e `DeepSeekLivreWiringTest` (2); `CoachModule` continua
entregando o engine local e o default segue LOCAL. Canônicos atuais: **4.746 `@Test`** (`app`
2.402; `core:domain` 1.736; `core:data` 387; `core:model` 75; `core:coach-contract` 30; proxy 116;
goldens 207 inalterados). O redeploy Dokploy exige **Docker Context Path = `.`** (contexto na raiz
do repo; `docs/RUNBOOK.md` §9.1) — deploy/smoke da rota continuam pré-condição do CP-08, nada disso
é CP-04b. Gate CP-01 já decidido pelo usuário 0 em 26/12/2026 (“pode avançar com os achados
atuais”): alvo **B — function calling nativo em loop único**, `deepseek-flash` **non-thinking
explícito**, schema completo das 15 tools **sem `strict`** (`additionalProperties:false`), digest e
contexto 32k calibrável. O protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2 runs
+ rubrica cega n=40) **não** foi executado e segue pendente para o CP-08; não declare os gates §9.2
completos verdes.

**Premissas que continuam valendo:** default do Coach Livre continua **LOCAL** até o flip nomeado
pós-CP-08 + aceite (P0-2); o app **não** deve passar a usar a nuvem no caminho real nesta fatia
(sem roteamento/preferência/consentimento/UI); `DEEPSEEK_API_KEY` nunca no
app/APK/`BuildConfig`/`install.sh`/repo/log/prompt (o app só conhece
`COACH_PROXY_URL`/`COACH_PROXY_TOKEN` via `BuildConfig` existente); o motor determinístico continua
a única autoridade de treino/plano/carga; as 15 tools continuam read-only; `reasoning_content`
nunca é exibido/persistido/logado; sem schema Room novo; sem dependência nova; sem dado
real/segredo; sem chamada paga à DeepSeek em teste/CI (usar cliente fake e servidor HTTP falso
local/loopback); commits só com pedido explícito do usuário 0.

**Leituras obrigatórias antes de editar (nesta ordem):**

1. `AGENTS.md` — regras vigentes (camadas puras, motor determinístico como única autoridade,
   read-only, sem `fallbackToDestructiveMigration`, sem dado real no repo/CI, Definition of Done,
   Context7 antes de API nova de biblioteca).
2. `docs/PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — premissas não negociáveis
   (P0-1..P0-4) e o item **9. CP-04b — Streaming NDJSON + buffer**; destaque para **P0-1**
   (buffer do turno final até aprovação, fallback só antes do primeiro delta visível; TTFT
   redefinido como tempo até o primeiro texto final pós-guarda).
3. `docs/adr/0099-coach-livre-deepseek-cloud.md` — §2.2 (rota NDJSON, streaming, passback exato,
   denylist, `finish_reason`, timeouts de inatividade/total), §2.3 (interface de engine,
   `DeepSeekCoachLivreEngine`, loop nativo, buffer do turno final P0-1, `trace` D-11,
   `factsTruncated`, proveniência real), §2.4 (DP-05/06/07/09/11/13/14), §2.6 e §7 CP-04a2/CP-04b.
4. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — P0-1 (buffer pós-guarda, fallback
   só pré-delta, TTFT redefinido), P1-6 (divisão CP-04a1/a2/b), P1-8 (`finish_reason` oficiais,
   `usage` no último chunk, denylist), tabela CP-C-13 (sem dep nova: `HttpURLConnection` +
   `org.json`/manual no app) e §5; e `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md`
   §5.1/§5.2/§5.4/§5.7/§5.10 e CP-04b.
5. `docs/PROGRESS.md` (topo e sessões CP-04a2/CP-04a1/CP-03/CP-02), `docs/ROADMAP.md`,
   `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` §8, `docs/TESTING.md` (contagem canônica atual
   **4.746 `@Test`**; proxy 116; goldens 207) e `docs/RUNBOOK.md` §9.1 (não alterar deploy nesta
   fatia).
6. Código e testes afetados:
   - `app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekLivreClient.kt`
     (`CoachLivreCloudClient`/`CoachLivreCloudRoundResult`/`DeepSeekLivreFailure`,
     `DeepSeekLivreClient.send/cancel`, parser NDJSON estrito, timeouts/deadline/cancelamento) e
     `DeepSeekCoachLivreEngine.kt` (`CoachLivreFinalTurnGate`, loop, tetos, buffer atual com um
     único `TextDelta`, logs estruturais);
   - `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreAnswerEngine.kt`,
     `CoachLivreEngine.kt` (eventos/`Done`/`CoachLivreErrorKind`; comportamento local não muda),
     `CoachLivreResultRenderer.kt` (digests/renderização compartilhada);
   - `app/src/test/kotlin/com/meucoach/app/coach/cloud/DeepSeekLivreClientTest.kt`,
     `DeepSeekCoachLivreEngineTest.kt` e `DeepSeekLivreWiringTest.kt`;
   - `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachLivreChatController.kt` e
     `CoachViewModel.kt` (já dependem de `CoachLivreAnswerEngine`; consumir deltas pós-buffer,
     cancelar/erro sem persistir parcial, retry sem novo `YOU`; não acoplar a DeepSeek/HTTP);
     `app/src/test/kotlin/com/meucoach/app/ui/coach/CoachLivreChatViewModelTest.kt` e
     `CoachLivreScreenTest.kt` como referência/regressão (sem mudar UI/goldens nesta fatia);
   - `app/src/main/kotlin/com/meucoach/app/di/CoachModule.kt` (continua fornecendo o engine local
     como `CoachLivreAnswerEngine`; **não trocar o motor ativo** nesta fatia);
   - `core/coach-contract/src/main/kotlin/com/meucoach/core/coach/contract/CoachLivreCloudProtocol.kt`
     (`CoachLivreCloudEvent` `text_delta|tool_calls|done|error`, `CoachLivreCloudToolCall`,
     `CoachLivreCloudUsage`, `CoachLivreCloudFinishReason`, `CoachLivreCloudErrorCode` — somente
     leitura; não alterar contrato compartilhado);
   - `core/domain/src/main/kotlin/com/meucoach/core/domain/coach/chat/CloudContextPlanner.kt`,
     `CloudMessages.kt` (`CloudMessage`/`CloudMessageJson`/`CloudPassback`), `CloudFacts.kt`
     (`CloudFact`/`CloudGroundingFacts`), `CoachToolArguments.kt`, `CoachToolCall.kt`,
     `CoachToolLoopPolicy.kt`, `CoachTracePolicy.kt`, `CoachProvenance.kt`;
   - `infra/coach-proxy/src/main/kotlin/com/meucoach/proxy/LivreChatRoute.kt` e
     `LivreUpstream.kt` (referência somente leitura do streaming NDJSON real: proxy já descarta
     `reasoning_content`, emite `text_delta` incremental, `tool_calls` completo no fim, `done` com
     `finish_reason`/`model`/`usage` no último chunk, `error` tipado no meio; **não alterar o
     proxy**).

**Contexto já entregue (CP-01 + CP-02 + CP-03 + CP-04a1 + CP-04a2):**

- `core:coach-contract` tem `CLOUD_SYSTEM`/`CLOUD_VERSION`, `cloudToolsJson()` das 15 tools
  (`additionalProperties:false`, sem `strict`), fingerprint `9122b301…` e
  `CoachLivreCloudProtocol` NDJSON fechado (`text_delta|tool_calls|done|error`; `done` com
  `finish_reason`/`model`/`usage`; `error` com code tipado; sem `reasoning_content`).
- `core:domain/coach/chat` tem `CloudContextPlanner`/`CloudContextBudget`, `CloudMessage`/
  `CloudMessageJson`/`CloudPassback`, `CloudFact`/`CloudGroundingFacts`,
  `CoachToolArguments`/`CoachToolLoopPolicy` (8 chamadas/4 rodadas/60 s) e `CoachTracePolicy`
  (D-11).
- O proxy já tem `/api/v1/coach/livre/chat` (CP-03, commitado/enviado): rota DeepSeek-only, auth
  `X-Coach-Token`, streaming NDJSON incremental, validação estrita/denylist/limites, servidor
  pinando `model`/tools/`thinking:disabled`/`max_tokens`/`temperature`/`stream_options.include_usage`,
  timeouts e erros tipados; descarta `reasoning_content`.
- CP-04a2 entregou `DeepSeekLivreClient` (lê NDJSON linha a linha, mas devolve só o resultado
  estruturado no fim) e `DeepSeekCoachLivreEngine` (loop nativo non-streaming para fora, validação,
  passback, tetos, trace, `factsTruncated`, seam `CoachLivreFinalTurnGate` pass-through e um único
  `TextDelta` final); testes novos (38) verdes; cliente/engine fora de DI/controller/UI; default
  LOCAL.

**Tarefa desta sessão — somente CP-04b (streaming NDJSON + buffer no app):**

1. **Streaming NDJSON incremental no cliente (`CoachLivreCloudClient`/`DeepSeekLivreClient`):**
   - manter `HttpURLConnection` + `org.json`/builders manuais (sem Ktor/retrofit/dependência
     nova; confirmar APIs novas com Context7 só se houver dúvida), request canônico exatamente
     `{"messages":[...]}` via `CloudMessageJson.encode` (nunca `model`/`tools`/`thinking`/
     extensões), rota/headers `Content-Type`/`X-Coach-Token`, `BuildConfig` passado ao construtor,
     vazio = indisponível sem rede;
   - consumir o NDJSON **incrementalmente** linha a linha em `Dispatchers.IO`
     (`BufferedReader.readLine()`, sem parser SSE), expondo os eventos/resultados a cada
     `text_delta`/`tool_calls`/`done`/`error` (callback/`Flow`/interface — desenho seu, mantendo o
     contrato fechado `CoachLivreCloudEvent` e sem ampliar o protocolo compartilhado); tolerar
     linhas vazias e linhas/fragmentos chegando em chunks TCP sem perder caractere; `arguments`
     preservado verbatim; `usage`/`model`/`finish_reason` do `done`; linha malformada, campo/tipo
     fora do contrato, `done` ausente ou `reasoning_content`/campo desconhecido nunca viram
     evento de texto: falha tipada (sem ecoar conteúdo) ou descarte seguro documentado, nunca
     `TextDelta`/`Done`/log/persistência;
   - manter timeouts de conexão/leitura por requisição + deadline total do turno (`remainingMs`
     do engine/`CoachToolLoopPolicy`), cancelamento cooperativo fechando conexão/stream e
     abortando a leitura (sem esperar leitura bloqueada); erros HTTP (401/429/413/400/502/503/504
     etc.), timeout, IO, parse inválido ou evento `error` viram falha tipada sem expor
     corpo/cabeçalho/token/prompt/argumentos; sem retry agressivo/silencioso; nunca logar
     pergunta/resposta/mensagens/tool args/results/reasoning/token;
   - preservar o comportamento/cobertura de CP-04a2 (request canônico, NDJSON, timeout/IO/HTTP,
     cancelamento, config vazia) adaptando os testes ao contrato de streaming sem reduzir asserts.
2. **Engine com streaming bufferizado (P0-1 já vale aqui; guardião continua só como seam):**
   - manter `DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` (`modelId` estável,
     `warmUp` no-op seguro, `cancel()` cooperativo, `answer(request)` em `Flow`, `Mutex` →
     `Error(BUSY)`, `Preparing`, eventos estruturais só com ferramenta/contagem/`truncated`/
     rodada), `CoachModule`/DI/controller/UI sem trocar o motor ativo; cliente/engine continuam
     sem ser o default nem injetados no `CoachViewModel`/`CoachLivreChatController`;
   - montar contexto inicial com `CloudContextPlanner.plan(...)`; `!fits` →
     `Error(CONTEXT_OVERFLOW)` sem rede; loop nativo e regras de CP-04a2 preservados (validação
     `CoachToolArguments`, inválidos/desconhecidos/JSON inválido sem execução com erro estruturado
     só com campos/ferramenta contando no limite, gateway read-only em ordem, `CloudPassback`
     verbatim, tetos 8 chamadas/4 rodadas + resposta final/deadline compartilhado incluindo HTTP,
     `trace` D-11, `factsTruncated`, `Done.provenance` = `TRANSPORT_PROXY` + `model` real do
     `done`, `finish_reason` anormais/falhas tipadas mapeados para `CoachLivreErrorKind` existente
     sem estender enum);
   - **buffer do turno final:** enquanto o NDJSON do turno final chega em `text_delta`, acumular
     o texto completo em memória sem emitir `Generating`/`TextDelta` nem `Done`; quando
     `finish_reason = stop` chegar completo, chamar o seam nomeado `CoachLivreFinalTurnGate` com o
     texto completo e `CloudGroundingFacts(question, facts)` (pass-through nesta fatia; **não**
     implementar D-03 ainda, CP-07 pluga o `CoachGroundingGuard` depois); só depois da aprovação do
     seam emitir `Generating` → `TextDelta`s rápidos locais pós-buffer (dividindo o texto final
     aprovado, determinístico) → um único `Done(text = texto completo, trace, factsTruncated,
     provenance)`; nenhum `TextDelta` antes do fim da resposta final ou de rodada de tool;
     `Done` não duplicado; se o seam suprimir para vazio, erro tipado (preparar o contrato sem
     lógica D-03);
   - **texto de rodada de tool nunca vira `TextDelta` visível:** continua podendo compor o
     `assistant.content` do passback verbatim, mas nunca é emitido como resposta; apenas o turno
     final `stop` emite `TextDelta` pós-buffer;
   - **erro no meio do streaming:** se `error` NDJSON/HTTP/timeout/IO/parse inválido chegar depois
     de alguns `text_delta` finais, emitir `Error` tipado sem `Done`, sem `TextDelta` parcial
     (nada foi emitido pois está bufferizado) e sem persistir parcial; erro em rodada de tool
     idem; `finish_reason` não normal (`length`/`content_filter`/`insufficient_system_resource`/
     `aborted`) vira erro tipado; cancelamento pelo usuário em qualquer fase emite `Cancelled` sem
     `Done`/parcial e sem fallback/retry;
   - **retry sem novo `YOU` e persistência:** garantir por testes que cancelamento/erro não
     persistem parcial (controller continua descartando `partialText`/sem `COACH`), que retry
     reexecuta sem persistir novo `YOU` e que `Done` persiste uma vez com trace/proveniência
     (controller já usa `event.provenance`; se só precisar de testes de regressão com engine fake
     em streaming, não alterar UI/goldens; se um ajuste mínimo no controller for inevitável,
     justificar e manter todos os testes existentes verdes sem retoques de assert).
3. **Testes (TDD vermelho→verde quando possível; fakes/servidor HTTP falso local/loopback, dados
   sintéticos, sem rede externa nem API paga; fixtures sintéticas de fragmentos):**
   - cliente: streaming incremental com `text_delta` múltiplos entregues antes do `done`
     (ex.: servidor escreve/descarrega cada linha e o cliente observa o texto parcial em ordem),
     linha JSON de texto/tool call **fatiada em chunks TCP sem newline** até fechar, linhas
     vazias/`\r\n`, `tool_calls` múltiplas com `arguments` verbatim, `done` com `usage`/`model`/
     `finish_reason`, `error` no meio após texto (falha tipada, sem texto emitido ao engine),
     `reasoning_content`/campo desconhecido nunca vira `TextDelta`/`Done`/log, linha malformada/
     `done` ausente = `PROTOCOL`, HTTP 400/401/413/429/502/503/504/timeout/IO/cancelamento/config
     vazia como em CP-04a2 (sem corpo/token/prompt/args em erro/log), cancelamento fechando o
     stream no meio do texto;
   - engine (fake cliente streaming e/ou servidor falso + gateway fake): resposta final com
     múltiplos `text_delta` só emite `Generating` e `TextDelta`s **depois** do `done`/gate
     (nenhum texto/`Generating` durante o streaming do wire; texto concatenado idêntico ao `Done`;
     `Done` uma vez); texto de rodada de tool nunca vira `TextDelta`; uma tool, tools encadeadas,
     paralelas em ordem e todas respondidas, inválidos/desconhecidos/JSON inválido contam no
     limite e corrigem na rodada seguinte; tetos 8 chamadas/4 rodadas/deadline/cancelamento sem
     `Done` parcial; erro NDJSON no meio do turno final → `Error` tipado sem `TextDelta`/`Done`;
     `error` no meio de rodada de tool idem; `finish_reason` anormais e falhas HTTP/timeout/parse
     mapeados; `factsTruncated`; `trace` D-11 sem valores/queries; `Done.provenance` com
     `TRANSPORT_PROXY` + `model` retornado no `done`; seam recebe texto completo + grounding facts
     e roda antes de qualquer emissão; `CONTEXT_OVERFLOW` sem rede; `BUSY`; `warmUp`/`cancel`;
     logs só estruturais sem payload/token/args/results/reasoning; integração com servidor HTTP
     falso em streaming;
   - controller/ViewModel (regressão, sem UI nova): cancelamento/erro durante streaming não
     persistem `COACH` parcial nem `trace`; `Done` persiste uma vez com proveniência do evento;
     retry reusa a pergunta sem novo `YOU`; `partialText` recebe os deltas pós-buffer e some em
     cancel/erro; sem mudar goldens (207) nem telas;
   - manter todos os testes existentes verdes (local/CP-04a1/CP-04a2/controller/UI/screenshots)
     sem retoques de assert; se um flake pré-existente falhar sob carga, prove isolado e registre
     sem afrouxar gate.
4. **Invariância de produto/segurança:** o engine DeepSeek **não** vira default nem é injetado no
   `CoachViewModel`/`CoachLivreChatController`/UI nesta fatia; `CoachModule` continua entregando o
   engine local como `CoachLivreAnswerEngine`; nenhuma chamada de nuvem no app real e nenhum
   consentimento/preferência/roteamento novos (CP-05); nenhum `DEEPSEEK_API_KEY` em app/APK/
   `BuildConfig`/`install.sh`/repo/log/prompt; nenhum payload em log (só estrutura: tool,
   contagem, truncamento, rodada, latência, chars, status, tokens/usage se aplicável; nunca
   pergunta/resposta/args/resultado/reasoning/headers/token); sem schema Room, sem dependência
   nova, sem mudar `infra/coach-proxy`, `core:coach-contract`, `core:domain/coach/chat/Cloud*`,
   motor/prescrição, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug`; sem UI/goldens
   novos nem alterados.
5. **Documentação/gates:** atualizar `docs/PROGRESS.md` (sessão CP-04b, comandos/durações/
   resultados reais), `docs/TESTING.md` (nova contagem canônica de `@Test` a partir do baseline
   **4.746**; o contador de `tools/check_docs.py` inclui `app/src/test`), `docs/ROADMAP.md` e ADR
   0099 se o estado mudar; rodar `python3 tools/check_docs.py` e `git diff --check`; rodar os
   testes focados da fatia + `./gradlew spotlessCheck --no-parallel` + `./gradlew
   :app:assembleDebug --no-parallel` e `./gradlew check --no-parallel` se o ambiente permitir (não
   rodar dois Gradle em paralelo; se um teste alheio flaky falhar sob carga, provar isolado e
   registrar sem afrouxar gate). `spotlessApply` antes da rodada final se necessário. Nada
   commitado sem pedido explícito.

**Não fazer nesta sessão:**

- Não implementar CP-05a/CP-05b (roteamento AUTO/LOCAL, preferência, consentimento DP-16, UI/
  badge de escolha), CP-06a/06b (calibração de contexto/cache/`CHAT_SUMMARY`), CP-07 (guardião
  D-03/reparo/supressão) nem CP-08 (eval/deploy/smoke). Não alterar `infra/coach-proxy`,
  `core:coach-contract`, `core:domain/coach/chat/Cloud*`, `install.sh`, `app/src/debug`/
  `testDebug` ou dependências.
- Não trocar o default para nuvem nem conectar o engine DeepSeek ao caminho real do
  `CoachViewModel`/`CoachLivreChatController`; não colocar `DEEPSEEK_API_KEY` no
  app/APK/`BuildConfig`/`install.sh`/repo/log/prompt; não remover `infra/coach-proxy`, legado ou
  `COACH_LOCAL_ROUTING`; não tocar `core:data`/schema Room v34/motor determinístico/prescrição/
  `SPORTS_SCIENCE.md`; não alterar goldens/UI.
- Não usar dados reais de saúde, não ler/imprimir `.env` real/segredos/`fixtures/private/`/
  `docs/private/`, não chamar API paga/DeepSeek em CI ou teste; não logar payload/token/
  `reasoning_content`; não reintroduzir validador semântico/allow-list legados.
- Não atravessar o gate CP-04b/CP-05: pare ao final desta fatia sem iniciar CP-05a.

**Ao final, apresente:** o que mudou (arquivos e contrato de streaming cliente/engine/buffer/
cancelamento/erro/retry), comandos e resultados reais (duração inclusa), o que ficou pendente e o
**próximo passo exato: CP-05a** — roteamento AUTO/LOCAL com **default LOCAL** até o flip nomeado
pós-CP-08 + aceite (P0-2), store de preferência nomeado sem schema Room novo, sonda de
disponibilidade local sem disparar inferência condenada, divisão explícita do deadline nuvem→local
no fallback (só antes do primeiro delta visível, P0-1), proveniência real persistida uma vez
(`proxy` + modelo retornado vs `local`) e disposição de `COACH_LOCAL_ROUTING`/
`localRoutingBuildEnabled` conforme ADR 0099 §4 — sem iniciar CP-05b/UI e **pare** sem iniciar a
próxima fatia.
