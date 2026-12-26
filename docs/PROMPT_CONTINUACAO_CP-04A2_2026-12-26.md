# Prompt de continuação — CP-04a2 (cliente HTTP do app + `DeepSeekCoachLivreEngine` com loop nativo, non-streaming primeiro) — 26/12/2026

Use este texto como prompt inicial da próxima sessão no OpenCode.

---

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose, Hilt,
Room, proxy Ktor), no repositório `/home/rafaellima/Projects/meucoach`, branch `dev`. Continue o
plano do Coach Livre com DeepSeek **uma fatia por sessão**; você não é o auditor. Não atravesse
gate. Nesta sessão execute **somente CP-04a2 — cliente HTTP do app (`HttpURLConnection` +
`org.json`/builders manuais) e `DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` com
loop de function calling nativo, non-streaming primeiro** — sem mudar default/roteamento/UI e sem
tocar proxy, contrato compartilhado, domínio, schema, motor determinístico, `SPORTS_SCIENCE.md`,
`install.sh` ou dependência nova.

**Estado inicial a reconfirmar (não assuma):** rode `git rev-parse HEAD`, `git status --short` e
`git log --oneline -5`. O HEAD esperado é o commit que concluiu CP-04a1
(`feat(coach): extrai CoachLivreAnswerEngine e proveniência real no Done (CP-04a1)`), branch `dev`,
árvore limpa. Se houver WIP alheio novo, preserve-o e não o commite junto. CP-04a1 já está
commitado/enviado: `CoachLivreAnswerEngine` (`modelId`, `warmUp`, `cancel`,
`answer(CoachLivreTurnRequest): Flow<CoachLivreEvent>`) em `app/coach/litert`, `CoachLivreEvent.Done`
com `provenance: CoachProvenance` real, `CoachLivreEngine` local implementando a interface sem
mudar comportamento e emitindo `CoachProvenance(TRANSPORT_LOCAL, modelId)`, `CoachLivreChatController`
persistindo `event.provenance` (sem derivação fixa), `CoachViewModel` injetando
`CoachLivreAnswerEngine?` e `CoachModule.provideCoachLivreEngine` entregando o engine local como
`CoachLivreAnswerEngine` `@Singleton`. Canônicos atuais: **4.708 `@Test`** (`app` 2.364; proxy 116).
O redeploy Dokploy exige **Docker Context Path = `.`** (contexto na raiz do repo;
`docs/RUNBOOK.md` §9.1) — deploy/smoke da rota continuam pré-condição do CP-08, nada disso é
CP-04a2. Gate CP-01 já decidido pelo usuário 0 em 26/12/2026 (“pode avançar com os achados
atuais”): alvo **B — function calling nativo em loop único**, `deepseek-flash` **non-thinking
explícito**, schema completo das 15 tools **sem `strict`** (`additionalProperties:false`), digest e
contexto 32k calibrável. O protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2 runs
+ rubrica cega n=40) **não** foi executado e segue pendente para o CP-08; não declare os gates §9.2
completos verdes.

**Premissas que continuam valendo:** default do Coach Livre continua **LOCAL** até o flip nomeado
pós-CP-08 + aceite (P0-2); o app **não** deve passar a usar a nuvem no caminho real nesta fatia
(sem roteamento/preferência/consentimento); `DEEPSEEK_API_KEY` nunca no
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
   (P0-1..P0-4) e o item **8. CP-04a2 — Cliente + engine DeepSeek (loop, non-streaming primeiro)**.
3. `docs/adr/0099-coach-livre-deepseek-cloud.md` — §2.2 (rota NDJSON, passback exato, denylist,
   `finish_reason`, timeouts), §2.3 (interface de engine, `DeepSeekCoachLivreEngine`, loop nativo,
   buffer do turno final P0-1, `trace` D-11, `factsTruncated`, proveniência real), §2.4
   (DP-05/06/07/11/13/14), §2.6 e §7 CP-04a2.
4. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — P0-1 (buffer pós-guarda, fallback
   só pré-delta), P1-6 (divisão CP-04a1/a2/b), P1-7 (interface/proveniência), P1-8 (`finish_reason`
   oficiais, `usage` no último chunk, denylist), tabela CP-C-13 (sem dep nova: `HttpURLConnection`
   + `org.json`/manual no app; `core:data` tem referência) e §5; e
   `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` §5.1/§5.2/§5.4/§5.5/§5.10 e CP-04a.
5. `docs/PROGRESS.md` (topo e sessões CP-04a1/CP-03/CP-02/CP-01), `docs/ROADMAP.md`,
   `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` §8, `docs/TESTING.md` (contagem canônica atual
   **4.708 `@Test`**; proxy 116) e `docs/RUNBOOK.md` §9.1 (não alterar deploy nesta fatia).
6. Código e testes afetados:
   - `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreAnswerEngine.kt`,
     `CoachLivreEngine.kt` (eventos/`Done`/`CoachLivreErrorKind`/renderização digest e
     `PlannerWindowNormalization`/`FactsDigest`/`PlanDigest`/`HealthDigest` como referência —
     o caminho local não muda de comportamento);
   - `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreBackend.kt` e
     `LiteRtCoachLivreBackend.kt` (referência de backend/sessão; sem mudar backend);
   - `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachLivreChatController.kt` e
     `CoachViewModel.kt` (já dependem de `CoachLivreAnswerEngine`; não acoplar a DeepSeek);
   - `app/src/main/kotlin/com/meucoach/app/di/CoachModule.kt` (hoje fornece o engine local como
     `CoachLivreAnswerEngine` `@Singleton`; **não trocar o motor ativo** nesta fatia);
   - `core/coach-contract/src/main/kotlin/com/meucoach/core/coach/contract/CoachLivreCloudProtocol.kt`
     (`CoachLivreCloudEvent` `text_delta|tool_calls|done|error`, `CoachLivreCloudToolCall`,
     `CoachLivreCloudUsage`, `CoachLivreCloudFinishReason`, `CoachLivreCloudErrorCode`),
     `CoachLivrePrompts.kt` (`CLOUD_SYSTEM`/`CLOUD_VERSION`) e `CoachLivreTools.kt`
     (`cloudToolsJson()` das 15 tools);
   - `core/domain/src/main/kotlin/com/meucoach/core/domain/coach/chat/CloudContextPlanner.kt`
     (`CloudContextBudget`/`CloudContextPlan`), `CloudMessages.kt` (`CloudMessage`,
     `CloudMessageJson`, `CloudPassback`), `CloudFacts.kt` (`CloudFact`/`CloudGroundingFacts`),
     `CoachToolArguments.kt`, `CoachToolCall`, `CoachToolLoopPolicy.kt`, `CoachTracePolicy.kt`,
     `CoachProvenance.kt`, `CoachDataGateway`/`GatewayMeta`/`GatewayResult`;
   - `core/data/src/main/kotlin/com/meucoach/core/data/coach/CoachApi.kt` (`HttpCoachApi` como
     referência de `HttpURLConnection`/timeout/erro sem corpo/`X-Coach-Token`; não reutilizar o
     contrato legado `{kind}`);
   - `infra/coach-proxy/src/main/kotlin/com/meucoach/proxy/LivreChatRequest.kt`,
     `LivreChatRoute.kt` e `LivreUpstream.kt` (referência somente leitura do contrato real
     `POST /api/v1/coach/livre/chat`: request `{ "messages": [...] }`, headers
     `Content-Type: application/json`/`X-Coach-Token`, resposta NDJSON, códigos de erro);
   - `app/build.gradle.kts` (`BuildConfig.COACH_PROXY_URL`/`COACH_PROXY_TOKEN` existentes — nunca
     `DEEPSEEK_API_KEY`) e padrões de teste com servidor HTTP falso local em
     `core/data/src/test/kotlin/com/meucoach/core/data/coach/CoachApiTest.kt`.

**Contexto já entregue (CP-01 + CP-02 + CP-03 + CP-04a1):**

- `core:coach-contract` tem `CLOUD_SYSTEM`/`CLOUD_VERSION`, `cloudToolsJson()` das 15 tools
  (`additionalProperties:false`, sem `strict`), fingerprint `9122b301…` e
  `CoachLivreCloudProtocol` NDJSON fechado (`text_delta|tool_calls|done|error`; `done` com
  `finish_reason`/`model`/`usage`; `error` com code tipado).
- `core:domain/coach/chat` tem `CloudContextPlanner`/`CloudContextBudget` (snapshot sem nome só no
  fim, histórico cortado do mais antigo, resumo contexto-nunca-fato, pergunta nunca cortada),
  `CloudMessage`/`CloudMessageJson`/`CloudPassback` (assistant `tool_calls` verbatim → um `tool`
  por id em ordem, `arguments` byte-a-byte), `CloudFact`/`CloudGroundingFacts` (para o guardião
  CP-07) e `CoachToolArguments`/`CoachToolLoopPolicy` (8 chamadas/4 rodadas/60 s)/`CoachTracePolicy`
  (D-11) existentes.
- O proxy já tem `/api/v1/coach/livre/chat` (CP-03, commitado/enviado): rota DeepSeek-only, auth
  `X-Coach-Token`, streaming NDJSON, validação estrita/denylist/limites, servidor pinando
  `model`/tools/`thinking:disabled`/`max_tokens`/`temperature`/`stream_options.include_usage`,
  timeouts e erros tipados. O app ainda **não** tem cliente HTTP nem engine DeepSeek.
- CP-04a1 entregou a interface `CoachLivreAnswerEngine` e a proveniência real no `Done`; o
  controller persiste `event.provenance`; o único caminho ativo continua LOCAL.

**Tarefa desta sessão — somente CP-04a2 (cliente + engine DeepSeek, loop nativo non-streaming primeiro):**

1. **Cliente HTTP do app (`DeepSeekLivreClient`)** no módulo `app`, em pacote da camada de engine
   (ex.: `app/coach/litert/` ou `app/coach/cloud/`, sem acoplar UI/LiteRT):
   - usar `HttpURLConnection` + `org.json`/builders manuais (sem Ktor/retrofit/dependência nova;
     confirmar APIs novas com Context7 se houver dúvida; `BuildConfig.COACH_PROXY_URL`/`TOKEN`
     passados ao construtor, nunca hardcoded; vazio = indisponível sem tentar rede);
   - `POST {baseUrl}/api/v1/coach/livre/chat` com `Content-Type: application/json` e
     `X-Coach-Token`; corpo exatamente `{"messages": [...]}` via `CloudMessageJson.encode(...)`
     (nunca enviar `model`/`tools`/`thinking`/extensões; o proxy pinа tudo);
   - ler a resposta NDJSON linha a linha (`BufferedReader.readLine()`, sem parser SSE), parseando
     cada linha no contrato fechado `CoachLivreCloudEvent` (`text_delta` acumulável, `tool_calls`
     completo com `id`/`name`/`arguments` verbatim, `done` com `finish_reason`/`model`/`usage`,
     `error` com code tipado), tolerando linhas vazias/quebradas em chunks sem nunca logar payload;
   - timeouts de conexão/leitura por requisição + deadline total do turno (receber `remainingMs`
     do engine/`CoachToolLoopPolicy`); cancelamento cooperativo fecha a conexão/stream e aborta a
     leitura; erro HTTP (401/429/413/400/502/503/504 etc.), timeout, IO, linha malformada ou
     evento `error` viram **falha tipada** sem expor corpo/cabeçalho/token/prompt/argumentos;
     nunca retry agressivo/silencioso; nunca logar pergunta/resposta/mensagens/tool args/results;
   - **non-streaming primeiro:** no CP-04a2 o cliente/engine **não emite `TextDelta` incremental
     ao usuário**; coleta o texto final completo por rodada (soma dos `text_delta` da rodada) e
     retorna o resultado estruturado (texto montado, tool calls completas, `done` metadata ou
     erro tipado). O stream NDJSON wire continua sendo consumido linha a linha para suportar o
     proxy atual e preparar CP-04b sem refazer o contrato; a emissão progressiva de UI é CP-04b.
2. **`DeepSeekCoachLivreEngine` implementando `CoachLivreAnswerEngine`** (sem substituir o engine
   ativo do app/DI/default; construção/injeção direta ou provider não vinculado ao controller):
   - `modelId` estável (ex.: `"deepseek-flash"` ou id pinado do servidor, sem segredo); `warmUp`
     no-op seguro; `cancel()` cooperativo; `answer(request)` em `Flow<CoachLivreEvent>`;
   - uma inferência por vez (`Mutex` → `Error(BUSY)` concorrente), `Preparing` no início,
     eventos estruturais só com nome de ferramenta/contagem/`truncated`/rodada (nunca argumentos,
     resultados, payload ou reasoning);
   - montar contexto inicial com `CloudContextPlanner.plan(conversation, snapshot, question)`
     (`CLOUD_SYSTEM`/`cloudToolsJson()` defaults, nome fora do snapshot); se `!fits` →
     `Error(CONTEXT_OVERFLOW)` sem chamada de rede;
   - **loop nativo em rodadas únicas** (sem planner separado): enviar mensagens (`CloudMessage`)
     via `DeepSeekLivreClient`; se `finish_reason = tool_calls`, o assistant com `tool_calls`
     **verbatim** (`CloudMessage.Assistant(content = textoDaRodadaOuNull, toolCalls = calls)`)
     entra no histórico e cada chamada é processada em ordem determinística:
     - validar cada `CoachLivreCloudToolCall` com `CoachToolArguments.validate(name, argumentsMap)`
       (parse do `argumentsJson` string; `CoachToolArguments` é a autoridade final); inválida,
       JSON inválido ou ferramenta desconhecida **não executa**, gera conteúdo de erro
       estruturado nomeando só campos/ferramenta (nunca valores), é respondida com uma
       `CloudMessage.Tool(toolCallId, content)` própria e **conta no limite** de chamadas/rodadas;
     - chamadas válidas executam em `CoachDataGateway` read-only (nunca escrita), emitem
       `ToolStarted`/`ToolFinished` estruturais, acumulam `CoachTracePolicy.entry(call, meta)` em
       `trace` D-11 (sem query/valor cru) e `factsTruncated` quando `meta.truncated` ou corte de
       fatos; resultados renderizados em formato compacto (reutilizar digest/FactsDigest/
       renderização existente sem alterar o comportamento do engine local — se extrair helper
       compartilhado no app, manter testes locais verdes);
     - **todas** as tool calls da rodada recebem resposta, na ordem, com `tool_call_id` exato
       (`CloudPassback.pairToolResults`/validação); anexar assistant + tools ao histórico usando
       `CloudMessageJson` (passback byte-a-byte de `arguments`), respeitar
       `CoachToolLoopPolicy` (8 chamadas/4 rodadas/60 s ou política medida; deadline total
       compartilhado entre rodadas e inclui tempo HTTP; cancelamento não faz fallback/retry);
     - resposta final (`finish_reason = stop`): **turno final bufferizado atrás da costura que
       CP-07 ocupará (P0-1 já vale aqui)** — o texto completo da rodada final só é emitido
       (`Generating` → um `TextDelta` com o texto final, ou deltas locais rápidos pós-buffer)
       depois de completo e passando por um ponto/seam nomeado onde o `CoachGroundingGuard` será
       plugado no CP-07; **nunca** emitir texto de rodadas de tool nem `TextDelta` antes do fim
       da resposta final; sem guardião implementado nesta fatia (não criar lógica D-03 ainda);
       `Done(text, trace, factsTruncated, CoachProvenance(CoachProvenance.TRANSPORT_PROXY, modelRetornadoDoDone))`
       usando o `model` real retornado no evento `done` (não hardcode se o proxy devolver outro);
     - `finish_reason` não normal (`length`/`content_filter`/`insufficient_system_resource`/
       `aborted`) e `error` NDJSON/HTTP/timeout/IO/parse inválido viram `CoachLivreEvent.Error`
       tipado mapeado para `CoachLivreErrorKind`; estender o enum só se necessário, com testes de
       UI/copy/labels correspondentes (não quebrar os estados existentes do local); cancelamento
       pelo usuário emite `Cancelled` sem `Done`/parcial.
3. **Testes (TDD vermelho→verde quando possível; fakes/servidor HTTP falso local/loopback, dados
   sintéticos, sem rede externa nem API paga):**
   - cliente: request JSON canônico só com `messages` (sem `model`/`tools`/`thinking`), método/rota/
     headers `Content-Type`/`X-Coach-Token`, leitura NDJSON de texto/tool_calls/done/error
     (incl. tool calls múltiplas e linhas fragmentadas/vazias), `arguments` preservado verbatim,
     `usage`/`model`/`finish_reason`, timeout/IO/HTTP 401/429/413/5xx sem vazar corpo/cabeçalho/
     token em exceção/log, cancelamento fechando conexão/stream, config vazia sem rede;
   - engine (com fake de cliente e/ou servidor falso + `FakeGateway`/gateway fake): resposta sem
     tool; uma tool; tools encadeadas; múltiplas/paralelas executadas em ordem e todas respondidas
     (`tool_call_id`s pareados, `assistant.tool_calls` verbatim → um `tool` por chamada); argumento
     inválido/ferramenta desconhecida/JSON inválido não executa, devolve erro estruturado só com
     campos e conta no limite; correção na rodada seguinte; tetos 8 chamadas/4 rodadas/deadline/
     cancelamento (sem fallback, sem `Done` parcial); página truncada/corte de fatos sinalizados em
     `factsTruncated`; `trace` D-11 só com tool+count+bucket (sem query/ID/valor/texto de busca);
     `Done.provenance` usa `TRANSPORT_PROXY` + `model` retornado no `done`; texto final bufferizado
     (nenhum `TextDelta` antes do fim da resposta final; texto de rodada de tool nunca vira
     `TextDelta`); `Error` tipado para finish_reason/HTTP/parse/timeout; `CONTEXT_OVERFLOW` sem
     rede; `BUSY` concorrente; `warmUp`/`cancel`; nenhum payload/token/argumento/resultado em log
     ou string de erro;
   - manter todos os testes existentes verdes (local/CP-04a1/controller/UI/screenshots) sem
     retoques de assert; se um flake pré-existente falhar sob carga, prove isolado e registre sem
     afrouxar gate.
4. **Invariância de produto/segurança:** o engine DeepSeek **não** vira default nem é injetado no
   `CoachViewModel`/controller/UI nesta fatia; `CoachModule` continua entregando o engine local
   como `CoachLivreAnswerEngine`; nenhuma chamada de nuvem no app real e nenhum consentimento/
   preferência/roteamento novos (CP-05); nenhum `DEEPSEEK_API_KEY` em app/APK/`BuildConfig`/
   `install.sh`/repo/log/prompt; nenhum payload em log (só estrutura: tool, contagem, truncamento,
   rodada, latência, chars, status, tokens/usage se aplicável, nunca pergunta/resposta/args/
   resultado/reasoning/headers/token); sem schema Room, sem dependência nova, sem mudar
   `infra/coach-proxy`, `core:coach-contract`, `core:domain/coach/chat/Cloud*`, motor/prescrição,
   `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug` (harness CP-01).
5. **Documentação/gates:** atualizar `docs/PROGRESS.md` (sessão CP-04a2, comandos/durações/
   resultados reais), `docs/TESTING.md` (nova contagem canônica de `@Test` a partir do baseline
   **4.708**; o contador de `tools/check_docs.py` inclui `app/src/test`) e `docs/ROADMAP.md`/ADR
   0099 se o estado mudar; rodar `python3 tools/check_docs.py` e `git diff --check`; rodar os testes
   focados da fatia + `./gradlew spotlessCheck --no-parallel` + `./gradlew :app:assembleDebug
   --no-parallel` e `./gradlew check --no-parallel` se o ambiente permitir (não rodar dois Gradle
   em paralelo; se um teste alheio flaky falhar sob carga, provar isolado e registrar sem afrouxar
   gate). `spotlessApply` antes da rodada final se necessário. Nada commitado sem pedido explícito.

**Não fazer nesta sessão:**

- Não implementar CP-04b (streaming visível/UI incremental, `TextDelta` progressivo), CP-05
  (roteamento AUTO/LOCAL, preferência, consentimento DP-16, UI/badge de escolha), CP-06a/06b
  (calibração de contexto/cache/`CHAT_SUMMARY`), CP-07 (guardião D-03/reparo/supressão) nem CP-08
  (eval/deploy/smoke). Não alterar `infra/coach-proxy`, `core:coach-contract`, `core:domain/coach/
  chat/Cloud*`, `install.sh`, `app/src/debug`/`testDebug` ou dependências.
- Não trocar o default para nuvem nem conectar o engine DeepSeek ao caminho real do
  `CoachViewModel`/`CoachLivreChatController`; não colocar `DEEPSEEK_API_KEY` no
  app/APK/`BuildConfig`/`install.sh`/repo/log/prompt; não remover `infra/coach-proxy`, legado ou
  `COACH_LOCAL_ROUTING`; não tocar `core:data`/schema Room v34/motor determinístico/prescrição/
  `SPORTS_SCIENCE.md`.
- Não usar dados reais de saúde, não ler/imprimir `.env` real/segredos/`fixtures/private/`/
  `docs/private/`, não chamar API paga/DeepSeek em CI ou teste; não logar payload/token/
  `reasoning_content`; não reintroduzir validador semântico/allow-list legados.
- Não atravessar o gate CP-04a2/CP-04b: pare ao final desta fatia sem iniciar CP-04b.

**Ao final, apresente:** o que mudou (arquivos e contrato do cliente/engine/loop/buffer),
comandos e resultados reais (duração inclusa), o que ficou pendente e o **próximo passo exato:
CP-04b** — streaming NDJSON + buffer no app (deltas só do turno final pós-buffer/guardião;
texto de rodada de tool nunca vira `TextDelta`; cancelamento sem persistir parcial; retry sem novo
`YOU`; fixtures de fragmentos de texto/tool call, `reasoning_content` ignorado, erro no meio,
`done` com usage), mantendo default LOCAL e sem iniciar CP-05 — e **pare** sem iniciar a próxima
fatia.
