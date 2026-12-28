# ADR 0099 — Coach Livre com backend DeepSeek (nuvem) ao lado do modelo local

**Status:** **Aceito em 26/12/2026 pelo usuário 0 (CP-00a, docs-only).** O rascunho foi aceito
explicitamente na sessão de 26/12/2026; nenhum código de produção ou chamada de API foi alterado
no CP-00a. **CP-00b (emendas coordenadas de docs) concluído em 26/12/2026**, sem `.kt`.
**CP-03-pre (proxy verde) concluído localmente em 26/12/2026:** checksums de
`kotlinx-coroutines-bom:1.8.0` e `kotlinx-serialization-bom:1.8.0` adicionados a
`infra/coach-proxy/gradle/verification-metadata.xml` via
`--write-verification-metadata sha256` e conferidos contra o Maven Central;
`./gradlew -p infra/coach-proxy test --no-parallel` verde localmente (67 testes), sem `.kt`
nem mudança de comportamento do proxy; job `proxy` do CI existe, mas o estado para a árvore
corrigida é **NÃO VERIFICÁVEL** até commit/push (mudança local não commitada).
**CP-01 (gate) concluído em 26/12/2026 com smoke opt-in parcial (4 cenários × A+B; custo real
US$ 0,007620312; B 4 clean/0 falha crítica × A 3 clean/1 falha crítica; protocolo completo/rubrica
n=40 pendentes) e gate go/no-go aceito pelo usuário 0 em 26/12/2026 (“pode avançar com os achados
atuais”): alvo B nativo em loop único, `deepseek-flash` non-thinking explícito, schema completo das
15 tools sem `strict`, digest, contexto 32k calibrável. **CP-02 (contrato puro) concluído em
26/12/2026:** `CLOUD_SYSTEM`/`CLOUD_VERSION`, `cloudToolsJson()`, `CloudContextPlanner`/calibrável,
`CloudMessage`/`CloudPassback`, protocolo NDJSON fechado e `CloudFact`/`CloudGroundingFacts`; +25
`@Test` canônicos (4.656); gates de contrato/domínio, proxy 67 testes e `check spotlessCheck
:app:assembleDebug` verdes, sem rota/schema/motor/`SPORTS_SCIENCE`/dependência. **CP-03 (rota
`POST /api/v1/coach/livre/chat`) implementado localmente em 26/12/2026** no proxy: streaming
NDJSON, DeepSeek-only, auth/limites/denylist, corpo upstream pinado pelo servidor, timeouts de
inatividade/total, parser SSE/usage/finish_reason, cancelamento propagado, teto DP-20/budget/logs
estruturais e envs/documentação; corrigido `}` excedente no `done` do `CoachLivreCloudProtocol`
com assert no teste existente; +49 `@Test` no proxy (67→116; canônicos **4.705**), proxy 116
verdes, `:core:coach-contract:check`, `spotlessCheck`, `check_docs` e `git diff --check` verdes;
sem app/schema/motor/`SPORTS_SCIENCE`/dependência e sem chamada paga; deploy Dokploy + smoke da
rota continuam pendentes (pré-condição do CP-08). **CP-04a1 (interface `CoachLivreAnswerEngine`
com proveniência real no `Done`) concluído em 26/12/2026:** `CoachLivreAnswerEngine` (`modelId`,
`warmUp`, `cancel`, `answer`) extraído, `CoachLivreEvent.Done` ganha `provenance: CoachProvenance`
não nula, `CoachLivreEngine` local implementa a interface sem mudar comportamento e emite
`CoachProvenance(TRANSPORT_LOCAL, modelId)`, controller persiste `event.provenance` (sem derivação
fixa), ViewModel/DI dependem da interface; +3 `@Test` canônicos (4.708), `check`/`spotlessCheck`/
`:app:assembleDebug`/`check_docs`/`git diff --check` verdes, suíte existente verde sem retoques de
assert; sem proxy/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência e sem chamada de nuvem;
nada commitado. **CP-04a2 (cliente HTTP do app + `DeepSeekCoachLivreEngine` com loop nativo,
non-streaming primeiro) concluído localmente em 26/12/2026:** `DeepSeekLivreClient`
(`HttpURLConnection` + `org.json`, sem dependência nova: request canônico só `messages`, leitura
NDJSON estrita, timeouts/deadline/cancelamento e falhas tipadas sem corpo/token/prompt),
`DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` (contexto `CloudContextPlanner`,
validação `CoachToolArguments`, passback verbatim/`CloudPassback`, gateway read-only em ordem,
tetos 8 chamadas/4 rodadas+resposta final/deadline compartilhado incluindo HTTP, trace D-11,
`factsTruncated`, `CoachLivreFinalTurnGate` nomeado como seam do guardião CP-07 com buffer e um
`TextDelta` final, `Done.provenance` = `proxy` + `model` do `done`, erros mapeados para
`CoachLivreErrorKind` sem estender o enum), `CoachLivreResultRenderer` extraído do engine local
sem mudança de comportamento; engine/cliente **não** ligados ao DI/controller/ViewModel/UI
(default LOCAL preservado); +38 `@Test` canônicos (**4.746**, `app` 2.364→2.402), focado
(`--rerun-tasks`) verde em 1m15s, `:app:detekt` 2s, `spotlessCheck` 5s, `:app:assembleDebug` 19s,
`check` 3m19s (226 tarefas; lint/Kover/FIT 93,01% verdes) e `check_docs` OK; sem
proxy/contrato/domínio/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência e sem chamada de
nuvem; nada commitado. **CP-04b (streaming NDJSON incremental no cliente + buffer do turno final
na engine) concluído localmente em 26/12/2026:** `CoachLivreCloudClient.send(..., onEvent)` expõe
cada `text_delta|tool_calls|done|error` validado em ordem no `DeepSeekLivreClient`
(`HttpURLConnection`+`org.json`, `BufferedReader.readLine()` em `Dispatchers.IO`, linhas
vazias/`\r\n`/TCP fatiado; `reasoning_content`/campo desconhecido/linha malformada/`done` ausente =
`PROTOCOL` sem evento/log/texto; timeouts/deadline/cancelamento cooperativo/erros HTTP/IO/parse sem
corpo/token/prompt/args); `DeepSeekCoachLivreEngine` acumula deltas do turno final em memória sem
emitir nada, chama `CoachLivreFinalTurnGate` com texto completo + `CloudGroundingFacts` no `stop` e
só então emite `Generating` → `TextDelta`s determinísticos (limite 12 chars em fronteira de palavra,
surrogate-safe) → um `Done` único (proveniência `proxy` + `model` do `done`, trace D-11,
`factsTruncated`); texto de rodada de tool nunca vira `TextDelta`; `error`/timeout/parse/finish_reason
anormal/cancelamento no meio do streaming vira `Error`/`Cancelled` sem `TextDelta`/`Done`/parcial;
seam suprimindo para vazio vira erro tipado; controller/ViewModel sem mudança de produção com
regressão de deltas pós-buffer/cancel/erro/retry/`Done` único com proveniência; engine/cliente
continuam fora do DI/controller/UI (default LOCAL preservado; wiring tests); +12 `@Test` canônicos
(**4.758**, `app` 2.402→2.414), focado (`--rerun-tasks`) 1m16s, `:app:detekt`/`spotlessCheck`/
`:app:assembleDebug` verdes, `check` final 3m02s verde (duas rodadas anteriores com flaky alheio sob
carga provado isolado sem afrouxar assert), `check_docs` OK; sem proxy/contrato/domínio/schema/motor/
`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e goldens 207 inalterados; nada
commitado. **CP-05a (roteamento AUTO/LOCAL sem UI com default LOCAL) concluído localmente em
26/12/2026:** `CoachLivreRoutingStore`/`SharedPreferencesCoachLivreRoutingStore` versionado
(`meucoach_coach_livre_routing`, versão 1 + preferência `local`/`auto`, default LOCAL; ausência,
valor sem versão, versão divergente, valor desconhecido ou tipo corrompido → LOCAL; sem Room/schema
novo, sem dado sensível); `CoachLivreLocalAvailability`/`CoachModelLocalAvailabilityProbe`
(`AVAILABLE`/`MODEL_ABSENT`/`DISABLED`/`UNKNOWN`, lê `CoachLocalSettings` + `CoachModelStore`
sem sessão/warmUp/inferência/rede, falha de leitura → `UNKNOWN`) e seam `CoachLivreCloudActivation`
(`Disabled` até CP-05b/DP-16); `RoutingCoachLivreEngine` atrás de `CoachLivreAnswerEngine` (LOCAL
nunca constrói/chama a nuvem; AUTO só com preferência AUTO persistida + ativação + proxy
configurado, senão local; fallback nuvem→local só antes do primeiro `TextDelta`/Done e só em
`MODEL_UNAVAILABLE`/`TIMEOUT`/`INFERENCE`, nunca em `CONTEXT_OVERFLOW`/`BUSY`/`Cancelled`; após
delta/Done falha vira `Error`/`Cancelled` sem trocar de motor nem emitir parcial de outro; sonda não
`AVAILABLE` = erro tipado honesto sem inferência local condenada; deadline compartilhado de 60s
dividido em fatia nuvem nomeada `CLOUD_ATTEMPT_SLICE_MS = TOTAL_DEADLINE_MS/2 = 30_000 ms` e
restante para o local, testado com relógio fake; cancelamento repassa `cancel()` ao motor ativo e
interrompe fallback; `Done` intacto com proveniência real; logs estruturais sem payload);
`CoachModule` fornece o roteador como `CoachLivreAnswerEngine` com engine nuvem lazy;
`COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados até CP-09 (só estado de UI de
`CoachOfflineViewModel`, não governam o novo roteamento); +35 `@Test` canônicos (**4.793**, `app`
2.414→2.449), focado (`--rerun-tasks`) 1m16s, `:app:detekt`/`spotlessCheck`/`:app:assembleDebug`
verdes, `check` 2m51s (226 tarefas), `check_docs` OK; sem proxy/contrato/domínio/schema/motor/UI/
`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e goldens 207 inalterados; nada
commitado. **CP-05b (UI “Motor do Coach”, consentimento/ativação DP-16 versionado e badge nuvem)
concluído localmente em 26/12/2026:** `CoachLivreCloudConsent`/`CoachLivreCloudConsentStore`/
`SharedPreferencesCoachLivreCloudConsentStore` (`meucoach_coach_livre_cloud_consent`,
`consentVersion`/`acceptedConsentVersion`/`activated` v1, texto completo com envio à DeepSeek via
proxy/retenção desconhecida/modo local sem envio/conversa até apagar/recusa mantém
LOCAL/revogação bloqueia/aviso separado do v4 e da licença local; default desligado; ausência,
versão divergente, texto divergente ou tipo corrompido → desligado; `toString` sem dados; sem Room),
`CoachLivreCloudConsentActivation` plugado em `CoachModule` no lugar de `Disabled` e
`CoachLivreCloudConfig` (só booleano proxy configurado); `CoachOfflineViewModel`/`CoachOfflineScreen`
com estado reativo/ações (`selectRouting`/`acceptCloudConsent`/`declineCloudConsent`/`revokeCloudConsent`):
default persistido LOCAL, AUTO sem aceite só abre diálogo sem gravar, aceitar grava versão atual +
AUTO, recusar mantém, revogar volta a LOCAL/bloqueia, sem proxy explica estado honesto, fallback/
erro tipado/determinísticos explicados, 48 dp/200%/dark-light/TalkBack; `CoachProvenanceBadge` ganha
`CoachExternalModelLabels` (`deepseek-flash`→“Na nuvem · DeepSeek”, `deepseek-v4-pro`→“Na nuvem ·
DeepSeek V4 Pro”, desconhecido/sem modelo → “Na nuvem”) independente de `CoachModelCatalog`; copy
do Coach neutra (`Conversa livre`, `PREPARING`, `EMPTY_HINT`, ajuda dois modos) e entradas de
Dados/Perfil sem prometer só aparelho; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados
(ajuste mínimo de copy do ramo false registrado); +34 `@Test` canônicos (**4.827**, `app`
2.449→2.483; `core:domain` 1.736, `core:data` 387, `core:model` 75, `core:coach-contract` 30,
proxy 116 inalterados); goldens 207→208 (9 regravados após revisão visual + novo
`coach-offline-cloud-200-dark`; demais bytes-idênticos); `verifyRoborazziDebug --tests
"*ScreenshotTest"` 1m28s, `check` final 2m17s e 1m53s (226 tarefas; rodada anterior falhou só em flake
alheio `MetricsImportViewModelTest`, provado isolado em 11s), `spotlessCheck` 6s,
`:app:assembleDebug` 21s, `:app:detekt` e `check_docs` verdes; sem proxy/contrato/domínio/schema/
motor/`SPORTS_SCIENCE`/`install.sh`/dependência/debug, sem chamada de nuvem; nada commitado.
**CP-06a (contexto/cache no caminho pago) concluído localmente em 26/12/2026:**
`CloudContextBudget`/`CloudContextPlanner` mantêm defaults 32.000 tokens/3,5 chars/token/1.200
reserva/500 margem/8 overhead validados e configuráveis, com KDoc registrando a taxa declarada 3,5
vs evidência agregada do smoke CP-01 (A prompt 21.965/completion 1.410, cache hit 14.336/miss
7.629 = 65,27%; B prompt 27.453/completion 1.492, cache hit 22.016/miss 5.437 = 80,20%; tools
7.280 chars hoje/7.286 no spike ≈2.082 tokens/rodada) e declarando a calibração exata **NÃO
VERIFICÁVEL** sem `usage`/chars por request medidos no CP-08 (sem inventar precisão/flag/env
nova); planejador com snapshot sem nome só no fim, prefixo estável byte-reprodutível (system fixo
+ histórico cronológico + pergunta final), corte oldest-first, pergunta nunca cortada, resumo
`CHAT_SUMMARY` contexto-nunca-fato e orientação determinística `get_chat_history` com
`historyIncluded`/`historyDropped` quando há corte; auxiliares puros `estimateRequestPromptTokens`/
`fitsInBudget` para o loop; `DeepSeekCoachLivreEngine` reconstrói cada rodada como plano base +
passback verbatim, aplica o budget calibrado em todas as rodadas (overflow inicial/de passback →
`Error(CONTEXT_OVERFLOW)` sem rede nem fallback condenado), preserva `factsTruncated` e loga
`usage` real (`promptTokens`/`completionTokens`/`cacheHitTokens`/`cacheMissTokens`/`totalTokens`/
latência) só estruturalmente como prova de cache por `prompt_cache_hit_tokens`/`miss` medidos,
nunca por comparação de string e sem payload; +16 `@Test` canônicos (**4.843**, `core:domain`
1.736→1.745, `app` 2.483→2.490; `core:data` 387, `core:model` 75, `core:coach-contract` 30, proxy
116 inalterados), goldens 208 inalterados; TDD vermelho 2s, focado verde 11s (flake alheio
`CoachLivreChatViewModelTest` provado isolado em 1m04s), `:app:detekt`/`core:domain:detekt`
verdes, `spotlessCheck` 5s, `:app:assembleDebug` 11s, `check` 3m21s (226 tarefas) e `check_docs`
OK; sem proxy/contrato/`core:data`/schema/motor/UI/`SPORTS_SCIENCE`/`install.sh`/dependência/debug,
sem chamada de nuvem; nada commitado.
**CP-07 (guardião determinístico D-03 no caminho pago) concluído localmente em 26/12/2026:**
`CoachGroundingGuard` puro em `core:domain/coach/chat` (sem Android/Room/rede/LLM; saída fechada
`Approved`/`NeedsRepair(report)`/`Suppressed`/`EmptyAfterSuppression`, flags/relatório só com
classes/contagens e `toString` sem texto/valores crus, `SUPPRESSION_CLOSING` determinístico e
`repairInstruction` curta só com contagem/classes): equivalências pace relógio↔s/km↔min/km, sono
h/min↔min, km↔m, tempo h:mm:ss/h:mm/min↔s, FC/bpm, check-in frações↔percentual/RPE, vírgula/ponto/
milhar ambíguo, arredondamento aceito só com marcador explícito (janela 5%) e faixas que envolvem
valor lastreado, datas por fatos/pergunta/âncoras (`contextDates` no `CloudGroundingFacts`, opcional
ISO compatível), `null`≠0, `failed` excluído e `truncated` só o trecho disponível, resumo nunca
fato, números da pergunta/`calculate`/didáticos/conselhos/contas livres, alta precisão sem o
validador semântico legado; meta de falsos positivos **pré-registrada** `CLEAN_FALSE_POSITIVE_TARGET
= 0.05` (≤5% dos limpos com qualquer supressão; corpus sintético limpo 14/14 aprovado; eval real
mede no CP-08; não afrouxar depois). `CoachLivreGroundingTurn` integra ao `DeepSeekCoachLivreEngine`
antes de qualquer `Generating`/`TextDelta`/`Done` mantendo o buffer P0-1; **1 reparo** no mesmo
protocolo fechado `messages` (base+passback+assistant bufferizado+instrução curta), contando +1
rodada (`registerRound`)/+1 `requestIndex`, respeitando `fitsInBudget`/deadline compartilhado/
4 rodadas/8 chamadas, sem executar tools no reparo nem reparo recursivo, com `trace`/`facts`/
`factsTruncated` intactos e `usage` do reparo acumulado; falha/timeout/erro/parse/`finish_reason`
anormal/texto vazio do reparo → `Error` tipado sem parcial/`Done`; cancelamento → `Cancelled` sem
texto/`Done`; divergência persistente → supressão por frase + fecho determinístico (todo suprimido →
`Error(INFERENCE)` sem texto/parcial/`Done`), único `Done`/`Generating` e proveniência real do
modelo que respondeu; logs só estruturais (`guard=approved|needs_repair|repaired|
needs_repair_after_repair|suppressed|empty_after_suppression`, `repair=attempt|skipped reason=
round_limit|budget|deadline|failed`, contagens/classes/rodadas/tokens/cache) sem payload. +32
`@Test` canônicos (**4.875**; `core:domain` 1.745→1.767, `app` 2.490→2.500; `core:data` 387,
`core:model` 75, `core:coach-contract` 30, proxy 116 inalterados); goldens 208 bytes-idênticos
(`verifyRoborazziDebug --tests "*ScreenshotTest"` 1m24s); TDD vermelho 2s/23s, focado verde 1m53s,
domínio 20s, `:core:domain:check` 9s (Kover/detekt/FIT 93,01%), `spotlessCheck` 6s, `:app:assembleDebug`
25s, `check` 1m37s (226 tarefas) após flake pré-existente `CoachLivreChatViewModelTest` provado
isolado em 9s, `check_docs`/`git diff --check` OK; sem proxy/contrato/`core:data`/schema/motor/
`SPORTS_SCIENCE`/`install.sh`/UI/`app/src/debug`/`testDebug`/dependência, sem chamada de nuvem e
default LOCAL preservado; nada commitado.
**CP-08 (eval final + deploy/smoke + aceite) bloqueado no gate de opt-in/custo em 27/12/2026:**
usuário 0 confirmou que produção no Dokploy roda o commit CP-07
(`678730706e94b4ff3d3d0b42817c819423271112`, `feat(coach): adiciona guardião determinístico D-03 no
caminho pago (CP-07)`) e conectou o S24U; checagens externas sem segredo em 27/12/2026:
`GET /health` 200 (`ok upstreams=deepseek,go,openrouter`), `GET /health?probe=true` 200
(`deepseek configured reachable=false`; `go`/`openrouter` `reachable=true`) e
`POST /api/v1/coach/livre/chat` sem token 401 NDJSON
`{"type":"error","code":"unauthorized"}` (rota publicada + auth antes do upstream; legado
`/api/v1/coach/explain` também 401). Usuário 0 respondeu à decisão de teto de custo: “deixe que os
testes eu vou fazendo ao longo do uso” — **sem opt-in explícito/teto de gasto nesta sessão**;
nenhuma chamada paga, smoke real autenticado, eval end-to-end app/proxy, injeção de falhas,
rubrica cega, preferência vs local ou validação de UI no aparelho foi executada; gates §9.2 e a
meta de falsos positivos ≤5% seguem **NÃO AVALIADOS/NÃO VERIFICÁVEIS**; default continua
**LOCAL**; sem flip/CP-06b/CP-09.
**Próxima fatia:** CP-08 permanece aberto (smoke real autenticado + eval + validação no S24U +
aceite explícito do usuário 0; sem opt-in/teto de custo não há medição); sem flip antes de CP-08
verde + aceite.
**Data:** 2026-12-26
**Escopo:** `core:coach-contract`, `core:domain/coach/chat`, `core:data/coach` (integração),
`app/coach`, `app/ui/coach`, `app/ui/data`, `app/di`, `infra/coach-proxy`, testes/goldens e docs.
Mantém sem mudança o motor determinístico, as regras fisiológicas, `SPORTS_SCIENCE.md` e o schema
Room v34.
**Relacionados:** ADR 0097 (Coach Livre local-first; superseded por seção), ADR 0098 (Comparar
períodos), ADR 0073 (DeepSeek upstream), ADR 0051 (proxy stateless), ADR 0084 (IA local), ADR 0078
(leitura ampliada/fala livre), ADR 0074 (contexto do dia/consentimento v3), ADR 0052–0055
(retenção), ADR 0009/0029 (força/nutrição; limites D-01/D-02).
**Plano:** [PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md](../PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md)
(v0.1) · **Auditoria:** [AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md](../AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md)
(independente, 26/12/2026) · **Prompt de implementação:**
[PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md](../PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md)
**Baseline reconfirmado em 26/12/2026:** `git rev-parse HEAD` = `8bc1824deecb4d679921568d2d6bedd16b5e2a2e`,
branch `dev`; WIP alheio preservado (`TodayScreen.kt`, testes/goldens do Hoje, `PROGRESS.md`,
`ROADMAP.md`, `TESTING.md`, `DESIGN_SYSTEM.md`); `python3 tools/check_docs.py` OK (Room v34,
weekly-plan-v20, 4.631 `@Test` canônicos, 24 evidências DOI); nenhuma chamada paga foi feita.

---

## 1. Contexto

O usuário 0 já tem assinatura/token da **DeepSeek** e pediu para aproveitá-la no AI Coach **além**
do modelo local existente. Na conversa de 26/12/2026, declarou que, neste cenário, **privacidade
não é restrição** para enviar dados de treino/saúde/perfil ao modelo externo — premissa que este
ADR registra com escopo delimitado (DP-17), sem dispensar segurança, autoridade do motor, tools
read-only, segredos fora do APK nem a obrigação de declarar honestamente o que sai do aparelho.

O caminho local já entregue (CL-00..CL-09) tem limites medidos: dois passes JSON, contexto 4.096
tokens, `CoachLivreEngine` de 2B, tool calling nativo local falhou no CL-01 (E2B 1/9), residuals de
planner/speaker no eval CL-09, **sem guardião D-03 em código**, `CHAT_SUMMARY` sem escritor de
produção, `Done` sem proveniência (o controller grava `local` fixo em `CoachLivreChatController.kt`).
A auditoria independente aprovou a direção do plano v0.1 com ressaltivas e quatro bloqueios P0:

- **P0-1:** streaming do turno final antes do guardião D-03 exibiria a divergência antes de
  reparar/suprimir. O turno final precisa ser bufferizado até aprovação; fallback só antes do
  primeiro delta visível; TTFT redefinido.
- **P0-2:** o default não pode virar nuvem em CP-05 antes do gate CP-08; até lá a preferência
  default é LOCAL e o flip é entrega nomeada posterior ao CP-08 + aceite.
- **P0-3:** o build do proxy está quebrado neste HEAD
  (`kotlinx-serialization-bom:1.8.0` ausente de `infra/coach-proxy/gradle/verification-metadata.xml`);
  `./gradlew -p infra/coach-proxy test` falha antes dos testes. O job `proxy` do CI **existe**
  (`.github/workflows/ci.yml`) — a alegação contrária do plano §11 está refutada.
- **P0-4:** o soak D-05/D-13 já **começou** em 25/12/2026 (marco inicial declarado, mínimo
  08/01/2027), não “0/14 dias”; este ADR precisa encerrá-lo formalmente com data e contagens
  conhecidas, registrar o escopo da waiver, decidir ativação/consentimento de nuvem, registrar
  retenção no provedor como desconhecida e o modelo de ameaça do `COACH_PROXY_TOKEN`.

A auditoria também corrigiu: contrato de passback de `tool_calls` (P1-1), aritmética de
timeout/rate/body (P1-2), custo com multiplicador de rodadas e definições das tools (P1-3), CI do
proxy (P1-4), repetições/rater do eval (P1-5), divisão de fatias (P1-6), proveniência/preferência/
sonda de fallback (P1-7), fatos oficiais omitidos — `finish_reason` completos, `usage` no último
chunk, `max_tokens` explícito, `top_p` em flash, denylist explícita de extensões oficiais,
Responses/Anthropic API (P1-8), semântica de cache (P1-9), deploy Dokploy como passo operável
(P1-10), modelo de ameaça do token (P1-11) e nome no snapshot (P1-12). Este ADR incorpora essas
correções; em caso de divergência, vale a auditoria e a decisão registrada aqui.

**Contagens/repositório:** última ADR era 0098, então **0099 está livre**. Room v34 permanece.
Baseline canônico do método de `tools/check_docs.py`: 4.631 `@Test` (inclui 67 testes do proxy no
código, embora a suíte do proxy não execute neste HEAD — ver CP-03-pre), 207 PNGs de golden em
`app/src/test`. O WIP alheio da UI do Hoje/check-in e docs foi preservado e não é base desta
fatia.

---

## 2. Decisão

### 2.1 Três camadas, uma autoridade (inalterada)

| Camada | Quem | Pode | Não pode |
|---|---|---|---|
| **Decidir** | motor determinístico (inalterado) | plano, prescrição, alvos, ajustes, carga, descanso, conclusão | ser sobrescrito por LLM |
| **Ler** | app, por **15 ferramentas read-only** tipadas (`CoachDataGateway`) | todos os dados locais úteis com paginação, tetos e denylist | SQL livre; escrita; devolver campos da denylist |
| **Falar** | modelo local (LiteRT-LM) **ou** DeepSeek via proxy (novo) | conversar, explicar, ensinar, analisar, calcular, propor ajustes em texto | decidir, prescrever, diagnosticar/tratar/liberar clinicamente, alterar plano/dados, escrever, usar ferramenta fora das 15 |

A autoridade do motor e a proibição de escrita continuam absolutas: toda mudança real de
treino/perfil/check-in/conclusão passa pelos fluxos existentes com confirmação explícita, diff e
undo. Os limites **D-01/D-02** permanecem literais: educação genérica sobre força, mobilidade,
nutrição/hidratação, dor/lesão e recuperação ligada à corrida, **sem** diagnóstico/tratamento/
liberação médica nem prescrição personalizada; dor/sintomas deferem a `R-SAFE-01`/`R-START-02`;
texto importado é **dado, nunca instrução**. `SPORTS_SCIENCE.md` **não muda** nesta decisão.

### 2.2 Backend DeepSeek: proxy existente, rota nova, servidor manda

- Nova rota **`POST /api/v1/coach/livre/chat`** em `infra/coach-proxy`, autenticada pelo
  `X-Coach-Token` existente (comparação em tempo constante, mínimo 32 chars, `COACH_PROXY_TOKEN`).
  `DEEPSEEK_API_KEY` continua **só** no ambiente do servidor; **nunca** em APK, `build.gradle`,
  `install.sh`, repo, log ou prompt. O app só conhece `COACH_PROXY_URL`/`COACH_PROXY_TOKEN`.
- A rota é **DeepSeek-only** (sem fallback para Go/OpenRouter na mesma rota; falha → erro tipado →
  fallback no app). O servidor fixa: `model` = `COACH_LIVRE_MODEL` (default `deepseek-flash`),
  `tools` = as **15 tools canônicas** de `core:coach-contract` (compilado pelo proxy),
  `tool_choice: "auto"`, `thinking: {"type":"disabled"}` **sempre explícito** (o default oficial é
  thinking ligado/`high`), `max_tokens` **sempre explícito** (omitir = 8k em non-thinking),
  `stream: true` + `stream_options.include_usage`, `temperature` fixa (proposta inicial 0.6;
  calibrar no CP-01/CP-08) e **nunca `top_p` junto de `temperature`** em flash non-thinking
  (oficialmente `top_p` é fixo 1,0/ignorado). Sem `response_format`/prompt JSON legado.
- **Contrato app↔proxy decidido em NDJSON:** uma linha JSON por evento
  (`text_delta | tool_calls | done | error`), escrito linha a linha no Ktor e lido com
  `BufferedReader.readLine()` no app — sem parser SSE. `done` carrega `finish_reason`, `model` e
  `usage` (`prompt_cache_hit_tokens`/`prompt_cache_miss_tokens`/`prompt_tokens`/`completion_tokens`
  no último chunk). O proxy **jamais** encaminha `reasoning_content`, prompt, argumentos/resultados,
  cabeçalhos de auth, erros brutos do upstream ou chaves.
- **Passback exato (CP-02 fecha o esquema):** mensagens apenas `system|user|assistant|tool`; o
  histórico reenvia `assistant` com `tool_calls` **verbatim** (id/nome/`arguments` string
  byte-a-byte; `content` nulo/`""` quando só há tool calls) seguido de **um `tool` por
  `tool_call_id`**. O cliente **não** envia `model`, `tools`, `thinking`, extensões nem campos
  fora do contrato. **Denylist explícita** rejeita `deepseek_web_search`, `deepseek_read_url`,
  `user_id`, `safety_check`, `title` e qualquer tool/campo fora do contrato, além de papéis/tamanhos
  inválidos. `finish_reason` oficiais mapeados: `stop`/`tool_calls` normais;
  `length|content_filter|insufficient_system_resource|aborted` → erro tipado.
- **Tempos/limites:** timeouts separados de **inatividade** e **total** por rota (Ktor CIO com
  `timeout{}` por request; o `requestTimeoutMillis` global de 15s não serve), compatíveis com o
  deadline do app (`CoachToolLoopPolicy`: 8 chamadas/4 rodadas/60s, ou política medida no CP-01).
  Rate limit conta **cada rodada** (default da rota revisto, tratar `Retry-After`/429). Teto de
  corpo e de mensagens calculado do teto de contexto calibrado no CP-01 (não usar 256 KB como
  premissa). Cancelamento por desconexão do cliente cancela o upstream; sem retry agressivo.
- **Custo/observabilidade:** `estimateDeepSeekCostUsd` com preços de pico conservadores,
  resolvidos por **tabela de modelo pinado** (não por `contains("pro")`; corrigir comentário stale
  “V4.1-Flash-1017” para o oficial 1214), cache hit descontado, `CoachBudgetTracker` mensal
  existente (alerta 80/100%; `COACH_BUDGET_BLOCKING` opt-in, avaliar escopo na rota), teto por
  resposta DP-20. Logs só estruturais (`kind=livre model status elapsedMs promptTokens
  completionTokens cacheHitTokens estimatedCostUsd` etc.); **nunca** payload, pergunta, resposta,
  mensagens, argumentos, resultados, reasoning, headers ou token. Sem analytics externo.

### 2.3 App: interface de engine, loop nativo, guardião com buffer e roteamento seguro

- Extrair `CoachLivreAnswerEngine` (interface) do `CoachLivreEngine` local: eventos atuais,
  `cancel`, `warmUp`, `modelId` e **`Done` carregando a `CoachProvenance` real** do motor que
  respondeu. O local a implementa sem mudar comportamento; controller/ViewModel/DI dependem da
  interface. **Sem persistir tools/resultados/reasoning/prompt**; Room v34 continua com
  `chat_turns`, `traceJson` D-11 e `transport`/`model`; `YOU`/`COACH/CHAT` finais persistidos uma
  vez, cancelamento/erro não persiste parcial; retry não cria novo `YOU`.
- **`DeepSeekCoachLivreEngine`** atrás da interface: loop de function calling nativo em chamada
  única (sem planner separado), `HttpURLConnection` + `org.json`/builders manuais no app
  (**sem dependência nova**; confirmar APIs com Context7 antes de qualquer API nova, inclusive
  Ktor streaming/CIO no proxy). Cada `tool_call` é validada por `CoachToolArguments` (autoridade
  final); inválida/desconhecida não executa e devolve erro estruturado ao modelo, contando no
  limite; chamadas paralelas são executadas em ordem determinística e **todas** recebem resposta;
  nunca há ferramenta de escrita; `traceJson` D-11 (ferramenta + contagem + bucket), `factsTruncated`,
  erros tipados mapeados para `CoachLivreErrorKind` (estender só se necessário, com testes de UI).
- **Buffer × guardião D-03 (P0-1, obrigatório):** o texto do **turno final** é **bufferizado** e
  só emitido como `TextDelta` **depois** que o `CoachGroundingGuard` (puro, CP-07) aprovar; texto
  de rodadas de tool nunca vira `TextDelta` visível; delta visível seguido de supressão é
  **proibido**; fallback de motor só **antes do primeiro delta visível** — depois dele, falha vira
  erro tipado. TTFT passa a significar tempo até o primeiro texto final pós-guarda. O guardião
  normaliza equivalências (pace relógio↔segundos, sono `6h47`↔minutos, vírgula/decimal,
  arredondamentos), permite didáticos/`calculate`/números da pergunta, trata `null`≠0; em
  divergência tenta **1 reparo** (prompt e tetos de custo/deadline nomeados no CP-07) e depois
  suprime a frase com texto determinístico de fecho (vazio → erro tipado/fallback nomeado); loga
  só contagens; meta de falsos positivos pré-registrada sobre respostas limpas. Reconhecido:
  o guardião numérico **não** pega janela/referente/ferramenta errada — essas classes são medidas
  separadamente no CP-01/CP-08.
- **Contexto/cache:** `CloudContextPlanner` (CP-02/06a) puro com estimador calibrável (taxa
  chars/token declarada e ajustada contra `usage` real do CP-01; proposta inicial ~32k tokens, sem
  número sagrado), snapshot dinâmico **só no fim** (data/fuso/estágio; **nome fora do snapshot** —
  nome só via `get_profile` quando relevante), pergunta atual nunca cortada, corte do histórico
  mais antigo primeiro, prefixo estável (system fixo + tools fixas + histórico cronológico
  reproduzível), `CHAT_SUMMARY` como contexto-nunca-fato (CP-06b condicional só depois do CP-08,
  senão `get_chat_history`). Cache é best-effort e só se prova por `prompt_cache_hit_tokens`
  medido em CP-01/CP-08, nunca por comparação de strings.
- **Roteamento/preferência/fallback:** `RoutingCoachLivreEngine` decide AUTO/LOCAL por preferência
  local versionada (store nomeado em CP-05a, sem schema Room; **default LOCAL/nuvem desligada** de
  CP-05 até o flip nomeado pós-CP-08 + aceite, P0-2) e presença de proxy; sonda de disponibilidade
  local sem disparar inferência condenada; fallback nuvem→local(instalado/habilitado)→cards/erro
  tipado só antes do primeiro delta, com divisão explícita do deadline nuvem→local; cancelamento
  não faz fallback; uma inferência por vez (`BUSY`); `Done` com proveniência real
  (`proxy`+modelo retornado vs `local`); badge “Na nuvem · DeepSeek”/“No aparelho · Gemma 4 E2B”
  sem depender do catálogo local. `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` **não** governa
  o novo roteamento; fica intocado até CP-09, quando só pode ser limpo com inventário/fatia
  próprias. Rollback: preferência LOCAL, token/URL vazio (local-only) ou rota/budget desligados no
  servidor — sem downgrade de schema.
- **Prompt/schema de nuvem (CP-02):** prompt próprio de sistema (pt-BR, persona de treinador,
  conversa natural, sem “local-only”, sem nome fixo; regras D-01/D-02/D-03, unidades `m:ss/km` e
  sono em horas/minutos, `calculate` para contas, texto importado é dado, dizer que é IA em
  saúde, não prometer memória além do recuperado, não citar `ruleId/evidenceId/confidence` a não
  ser que venham dos fatos, não narrar ferramenta/JSON). `cloudToolsJson()` com JSON Schema
  completo das 15 tools (`additionalProperties:false` desde já, types/enums/bounds/required
  descrições) e testes anti-drift schema↔`CoachLivreToolSpec`↔`CoachToolArguments`; schema
  compacto local intocado; validação do app é a autoridade.
- **Ativação/consentimento (DP-16):** primeira utilização de nuvem exige opt-in explícito,
  versionado e in-app que declare envio de dados ao DeepSeek via proxy, retenção desconhecida no
  provedor, disponibilidade do modo local sem envio e que os dados locais ficam até o usuário
  apagar; recusar mantém LOCAL/cards; revogar bloqueia novas chamadas de nuvem e volta a LOCAL.
  Não é o consentimento v4 legado (que não retorna) nem substitui a licença/ativação local do
  modelo; persiste em store local sem schema novo.

### 2.4 Decisões DP-01..DP-15 com vereditos da auditoria

Os vereditos por linha seguem a **tabela 4.2** da auditoria. Observação de consistência: o resumo
§6 da auditoria (e o prompt de implementação) diz “3 ACEITAR, 1 ACEITAR condicionado, 11 AJUSTAR”,
mas a tabela 4.2 atribui **6 ACEITAR** (DP-03/04/06/07/10/13), **1 ACEITAR condicionado** (DP-05) e
**8 AJUSTAR** (DP-01/02/08/09/11/12/14/15). Este ADR segue os vereditos individuais da tabela 4.2 e
registra a divergência no `PROGRESS.md`.

| ID | Veredito | Decisão registrada no ADR 0099 |
|---|---|---|
| DP-01 | **AJUSTAR** | DeepSeek como motor padrão do modo AUTO **somente após** o flip nomeado posterior ao CP-08 verde + aceite explícito. De CP-05 até o flip, a preferência default é **LOCAL (nuvem desligada)**. Local continua opção/fallback; cards determinísticos sempre; ativação/consentimento em DP-16; escopo da waiver em DP-17. |
| DP-02 | **AJUSTAR** | Enviar conversa (`YOU`/`COACH`), snapshot dinâmico **sem nome** (data/fuso/estágio; nome só via `get_profile` quando chamado), pergunta e resultados das 15 tools read-only. Denylist do gateway mantida (sem GPS/lat-lon, serial FIT/`deviceName`/`rawFilePath`, foto/path, peso/altura como base de cálculo, lixeira, snapshots internos). Retenção no provedor **desconhecida** (DP-18); waiver single-tenant (DP-17); UI/PRIVACY declaram envio e escolha local. |
| DP-03 | **ACEITAR** (com modelo de ameaça) | Proxy existente como única fronteira de rede/segredo; rota nova; `DEEPSEEK_API_KEY` só no servidor; app usa `X-Coach-Token` (`COACH_PROXY_URL`/`TOKEN`); modelo/tools/thinking/`max_tokens` pinados no servidor. `COACH_LIVRE_MODEL` é env nova a implementar (não existia). Modelo de ameaça/rotação do token compartilhado extraível em DP-19. |
| DP-04 | **ACEITAR** | Default `deepseek-flash` (DeepSeek-V4.1-Flash-1214 em 26/12/2026); `deepseek-v4-pro` (V4-Pro-0813) só por env do proxy após eval; registrar o `model` retornado na proveniência; preço por tabela de modelo pinado, nunca por substring do nome; corrigir comentário stale 1017 no CP-03. |
| DP-05 | **ACEITAR condicionado a CP-01** | Function calling nativo em loop único é o alvo, condicionado ao gate ≥90% do spike com repetição. Dois passes JSON ficam como braço A do spike/alternativa pré-registrada se o gate falhar, não como plano padrão. Passback exato de mensagens fechado em CP-02 (assistant `tool_calls` verbatim → um `tool` por id, `arguments` byte-a-byte); tools canônicas no contrato/proxy. `strict` beta só se redesenhar as tools opcionais; senão fica declarado fora do spike. |
| DP-06 | **ACEITAR** | Produção **non-thinking explícito** (`thinking:{"type":"disabled"}` sempre; default oficial é thinking ligado/`high`). Thinking só como braço de spike com passback integral de `reasoning_content` (inclusive turnos sem tool call) ou fica fora; `reasoning_content` nunca exibido/persistido/logado. `max_tokens` sempre explícito; sem `top_p` junto de `temperature` em flash. |
| DP-07 | **ACEITAR** | JSON Schema completo das 15 tools em `core:coach-contract` (types, enums, bounds, required, descrições, `additionalProperties:false` já no schema não-strict); validação `CoachToolArguments` como autoridade final; chamada inválida/desconhecida → erro estruturado ao modelo sem execução, contando no limite; testes anti-drift schema↔spec↔validação; schema compacto local intocado; não depender do beta `strict`. |
| DP-08 | **AJUSTAR** | Orçamento de contexto **calibrável** no CP-01: taxa chars/token declarada e ajustada contra `usage` real; proposta inicial ~32k estimados, justificada por custo/foco/cache, não pela capacidade de 1M. Snapshot dinâmico só no fim; prefixo estável/tools fixas/histórico reproduzível; cache best-effort provado por `prompt_cache_hit_tokens` medido em CP-01/CP-08, não por comparação de string; pergunta atual nunca cortada; corte oldest-first; `CHAT_SUMMARY` contexto-nunca-fato, CP-06b só depois do CP-08 e condicional (gatilho/custo/falha nomeados), senão `get_chat_history`. Sem schema novo. **CP-06a:** taxa declarada 3,5 mantida (exata NÃO VERIFICÁVEL sem `usage`/chars por request; medir no CP-08), budget validado e aplicado em todas as rodadas do loop, snapshot sem nome só no fim, orientação `get_chat_history`, logs de `usage`/cache estruturais sem payload. |
| DP-09 | **AJUSTAR** | Guardião D-03 determinístico pós-resposta (CP-07) **com buffer do turno final até aprovação** (P0-1), reparo de 1 tentativa com prompt e tetos de custo/deadline nomeados, supressão por frase com fecho determinístico e vazio → erro tipado/fallback nomeado. Normaliza equivalências e `null`≠0; permite didáticos/`calculate`/pergunta; não é o validador semântico legado. Meta de falsos positivos pré-registrada sobre respostas limpas; log só com contagens. Formato de fatos/streaming decididos em CP-02/CP-04b. **CP-07:** guardião puro `CoachGroundingGuard` com equivalências/faixas/arredondamento explícito/`null`≠0/`contextDates`, meta ≤5% pré-registrada, 1 reparo fechado (`messages`) contando rodada/request dentro do budget/deadline/4 rodadas, sem tools no reparo, supressão por frase + fecho determinístico (vazio → erro tipado), logs só de contagens/classes. |
| DP-10 | **ACEITAR** | Autoridade do motor determinístico, 15 tools read-only e proibição de escrita **inalteradas**: nenhuma ferramenta de escrita; ajustes reais só pelo fluxo existente com confirmação/diff/undo; D-01/D-02 literais no prompt e no eval (educação genérica, sem diagnóstico/tratamento/liberação/prescrição personalizada); texto importado é dado. |
| DP-11 | **AJUSTAR** | Fallback nuvem→local (se instalado/habilitado, com sonda sem inferência condenada)→cards/erro tipado **só antes do primeiro `TextDelta` visível**; depois do primeiro delta, falha vira erro tipado (sem troca de motor no meio). Deadline compartilhado com divisão explícita nuvem→local; cancelamento não faz fallback; uma resposta por vez (`BUSY`); retry manual sem novo `YOU`; contagem de fallback separa “local respondeu” de “erro tipado honesto”. Preferência default LOCAL até o flip. |
| DP-12 | **AJUSTAR** | Superseder por seção o ADR 0097 (§2.1, §2.2/D-05/D-13, D-04, D-10, D-13/`COACH_LOCAL_ROUTING`) e emendar docs coordenados no CP-00b. O soak D-05/D-13 iniciado em 25/12/2026 é **formalmente cessado** em 26/12/2026 com data e contagens conhecidas (§3), sem fingir cumprimento. Proxy/token/DTOs legados deixam de ser retirados; `infra/coach-proxy` permanece como produção. D-04 v4 não retorna: consentimento de nuvem é DP-16; D-10 proxy continua compilando o contrato compartilhado; saneamento de headers stale de PRIVACY/ARCHITECTURE no CP-00b. `SPORTS_SCIENCE.md` não muda. |
| DP-13 | **ACEITAR** | Sem schema novo: Room v34; persistir só `YOU`/`COACH` finais (`CHAT`) + `traceJson` D-11 + proveniência (`transport`/`model`); nunca persistir tools/resultados/reasoning/prompt. Export/delete/reset continuam cobrindo tudo localmente; retenção local D-06 inalterada (conversa nova até o usuário apagar); retenção no provedor é desconhecida (DP-18). |
| DP-14 | **AJUSTAR** | Rollout com gates pré-registrados e **default seguro LOCAL** de CP-05 até o flip nomeado pós-CP-08 verde + aceite explícito; CP-00a aceite → CP-00b docs → CP-03-pre proxy verde → CP-01 spike go/no-go → CP-02 → CP-03 → CP-04a1/a2/b → CP-05a/b → CP-06a → CP-07 → CP-08 eval + deploy/smoke + aceite → flip → CP-06b condicional → CP-09. Eval com ≥2 repetições no subset âncora, rater(es)/n/ordem aleatorizada/regra de empate pré-registrados; deploy Dokploy+smoke é pré-condição do CP-08; falha de gate bloqueia default; não afrouxar gate depois do resultado. |
| DP-15 | **AJUSTAR** | Reusar `CoachBudgetTracker`/alertas e `estimateDeepSeekCostUsd` com preço por modelo pinado; **teto por resposta no proxy** (DP-20) e avaliar `COACH_BUDGET_BLOCKING=true` escopado na rota. Projeção de custo medida com multiplicador de rodadas e definições das tools (tokens/rodada incluem tools; medir rodadas/resposta em CP-01; o número de ~US$ 1/mês de 1 rodada não é base). Logs só estruturais sem payload; sem analytics. |

### 2.5 Decisões novas DP-16..DP-20 (auditoria P0-4/P1-10/P1-11/DP-15)

| ID | Decisão proposta |
|---|---|
| **DP-16 — Ativação/consentimento de nuvem** | Nenhuma chamada sai do aparelho no modo nuvem antes de **opt-in explícito, versionado e in-app** na primeira utilização da nuvem (após o flip/default AUTO ou escolha manual). A copy declara: o que sai (conversa/pergunta/resposta, snapshot sem nome, resultados das ferramentas read-only: treino, saúde/check-in, sono, plano, provas, progresso etc.), que o destino é a DeepSeek via proxy, que a retenção no provedor é desconhecida, que o modo local não envia nada e que a conversa local fica até o usuário apagar. Recusar/ignorar mantém **LOCAL** e cards determinísticos; revogar nas configurações volta a LOCAL e bloqueia novas chamadas de nuvem. É independente da licença/ativação do modelo local e **não** é o consentimento v4 legado (que não retorna ao caminho). Persistido em store local sem schema novo; texto/versão ficam em CP-05b/CP-09 com revisão/a11y. CP-01 (spike) é debug-only opt-in com token do próprio usuário 0, fora do fluxo de produção, não substitui este consentimento. Implementado no CP-05b: `CoachLivreCloudConsent`/`SharedPreferencesCoachLivreCloudConsentStore` (`meucoach_coach_livre_cloud_consent`, versão do store/texto v1, default desligado) + `CoachLivreCloudConsentActivation` no `CoachModule` + UI “Motor do Coach” em Dados e serviços (default LOCAL). |
| **DP-17 — Escopo da waiver** | A premissa declarada pelo usuário 0 em 26/12/2026 cobre **uso pessoal/single-tenant** deste build no aparelho/token dele: dados de treino/saúde/conversa podem ir à DeepSeek pelo proxy. **Não** é política geral de privacidade nem cobre distribuição a terceiros, loja/Play Data Safety ou outros usuários. Antes de qualquer distribuição, a decisão é reaberta com revisão legal/PRIVACY/Data Safety, consentimento próprio, e autenticação real que não dependa do token compartilhado do APK. O contrato read-only/denylist do gateway continua como escopo de engenharia (e não como promessa de privacidade do modo nuvem). |
| **DP-18 — Retenção no provedor** | Registrada como **desconhecida / não verificável** nas páginas oficiais consultadas em 26/12/2026: não afirmar retenção zero nem TTL no provedor. O proxy é stateless (não guarda conversa/payload); a cópia local em Room fica até o usuário apagar; export/delete/reset removem apenas a cópia local. A cópia eventualmente retida/processada pela DeepSeek está fora do controle do app. Isso fica declarado no consentimento (DP-16) e em `PRIVACY.md` no CP-00b; qualquer publicação passa por revisão legal. |
| **DP-19 — Modelo de ameaça e rotação do token** | `COACH_PROXY_TOKEN` é um **segredo compartilhado de portador** embutido em `BuildConfig` do APK e extraível por quem descompilar — risco aceito apenas no uso single-tenant pessoal. Mitigações: `DEEPSEEK_API_KEY` só no servidor (rotação exclusivamente server-side); `COACH_PROXY_TOKEN` mínimo 32 chars e comparação em tempo constante; token nunca logado; limites de corpo/contexto/rodadas/rate e teto de custo por resposta (DP-20) + budget/alertas (e bloqueio opcional escopado); TLS pelo Dokploy; proxy stateless com rotas mínimas; rota desligável no servidor. Rotação = trocar env no Dokploy + rebuild/reinstalar o app com o token novo (ou vazio = sem nuvem); autorização inválida → 401 tipado → fallback local/erro. Distribuição pública exigirá autenticação por usuário/backend (fora de escopo). |
| **DP-20 — Teto de custo por resposta no proxy** | O proxy impõe caps duros por request/rodada derivados da calibração do CP-01: teto de tokens de entrada/contexto estimado (rejeitar com erro tipado 413/400 quando exceder), teto de bytes do corpo calculado do cap + envelope + definições das tools (não o default de 256 KB como premissa), `max_tokens` de saída sempre explícito, rate limit contado por rodada (default revisto, com `Retry-After`), e o app limita a resposta a 8 chamadas/4 rodadas/60s (ou política medida). Custo por rodada com preço de pico pinado + cache hit; pior caso por resposta = rodadas máximas × (cap de entrada + cap de saída) registrado. Budget mensal existente (alerta 80/100%) e bloqueio opcional escopado na rota. Os defaults numéricos exatos ficam em envs do proxy definidos no CP-03 a partir dos números do CP-01 — nenhum valor é inventado neste rascunho. |

### 2.6 Governança de gates

- TDD vermelho→verde quando possível; bug corrigido ganha teste de regressão; **nunca** consertar
  gate reduzindo cobertura, removendo assert ou afrouxando critério depois de ver o resultado;
  gate que falha bloqueia default e é registrado com classes.
- Nenhum dado real de saúde no repo/CI/log/prompt de teste; fixtures públicas sanitizadas/sintéticas;
  chamadas pagas à DeepSeek só no spike/eval opt-in com token do usuário 0, fora do CI, com custo
  estimado antes de rodar; relatórios só com agregados.
- Sem dependência nova sem justificativa; Context7 antes de API nova (Ktor streaming/CIO, etc.) e
  confirmar versões em fonte oficial; sem `fallbackToDestructiveMigration`; sem schema novo;
  sem hex solto/componente novo fora do design system; 48 dp/TalkBack/200%/dark-light nas telas
  tocadas; goldens só regravados com revisão visual registrada.
- Logs sempre estruturais (tokens, cache hit/miss, latência, status, contagens), nunca payload;
  segredos nunca lidos/impressos/commitados.

---

## 3. Cessação formal do soak D-05/D-13

O soak de retirada de proxy/token do ADR 0097 (D-05/D-13) **começou** em 25/12/2026: o marco inicial
foi declarado no `PROGRESS.md` (commit `78ccdf80`), com a build pós-CL-08 `40205ba2` instalada como
caminho único no S24U e mínimo previsto para 08/01/2027.

**Por este ADR, o soak é formalmente cessado em 26/12/2026.** Contagens conhecidas até a cessação:

| Item | Estado conhecido |
|---|---|
| Marco inicial | 25/12/2026 (`78ccdf80`; build `40205ba2` instalada como caminho único) |
| Dias corridos | 25 e 26/12/2026 → **≤2 dias** (mínimo de 14 nunca alcançado) |
| Dias-calendário distintos de uso real | **≤2** (não há telemetria; não auditado) |
| Respostas `Done` persistidas | **não mensurável de forma confiável** — as conversas foram zeradas no aparelho em 25/12/2026 a pedido do usuário 0; nenhum número é afirmado/inventado |
| Fallbacks legados | não auditados; não se declara zero |
| Critério (i)–(v) | **não cumprido** — a cessação encerra o critério, não o declara cumprido |

**Efeitos da cessação:**

1. A remoção de proxy/token/DTOs legados do APK **deixa de ser critério/gate**; o critério de soak
   para retirada de proxy/token não existe mais.
2. `infra/coach-proxy` permanece como parte de produção (rota nova do modelo pago) e não é removido.
3. O legado (`HttpCoachApi`/DTOs/`COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled`) continua
   compilando até limpeza com inventário e fatia próprios (CP-09 ou posterior), sem remoção
   automática nesta entrega.
4. Os demais controles do ADR 0097 permanecem: autoridade do motor, leitura read-only, D-01/D-02,
   D-03 (agora com guardião e buffer no caminho pago), D-06 (retenção local até apagar), D-11
   (`traceJson` mínimo), D-14 (denylist), D-15 (`CHAT_SUMMARY` contexto-nunca-fato), export/delete/
   reset e ausência de backup.
5. O registro da cessação entra no `PROGRESS.md` e em `ROADMAP.md` no CP-00b; nenhum dado de saúde
   ou texto de conversa é usado nas contagens.

---

## 4. Supersessão por seção do ADR 0097 e relação com os ADRs anteriores

Método: supersessão/emenda **por seção**, preservando o histórico (precedente das emendas parciais
0009/0029 pelo 0097). O que não é listado abaixo permanece vigente.

| ADR 0097 / relacionado | O que este ADR decide |
|---|---|
| §2.1 (Três camadas) | A camada **Falar** passa a admitir o modelo local (LiteRT-LM) **ou** a DeepSeek via proxy; **Decidir** (motor) e **Ler** (15 tools read-only) ficam inalteradas. |
| §2.2 (Modelo local como único motor) e D-05/D-13 (soak) | Superseded: local continua no aparelho como opção/fallback, e a nuvem pode ser motor em AUTO após o flip + consentimento. O soak D-05/D-13 em curso foi formalmente cessado (data e contagens na §3); proxy/token não são retirados; `infra/coach-proxy` vira produção. Modo LOCAL continua sem rede. |
| D-04 (consentimento) | Consentimento v4 de nuvem do legado **não retorna**; ativação local + licença do modelo continuam para o modo local; a nuvem exige o novo consentimento de ativação DP-16. |
| D-10 (`core:coach-contract`) | O contrato continua puro e compartilhado; o proxy **continua compilando** `core:coach-contract` para a rota nova (tools/prompt/schema canônicos), em vez de deixar de compilar ao sair do app. |
| D-13 / `COACH_LOCAL_ROUTING` / `localRoutingBuildEnabled` | A flag de build não governa o novo roteamento (hoje só alimenta estado de UI em `CoachOfflineViewModel`); fica intocada até CP-09, quando sua remoção/limpeza só ocorre com inventário e fatia próprios. A preferência AUTO/LOCAL é persistida em store local nomeado no CP-05a (`SharedPreferencesCoachLivreRoutingStore` versionado, default **LOCAL** até o flip pós-CP-08); o roteador `RoutingCoachLivreEngine` usa preferência + sonda local + ativação DP-16 + presença de proxy, nunca a flag de build (disposição confirmada no CP-05a, UI/goldens intactos). |
| D-07 (default local) | O default do modelo **local** continua Gemma 4 E2B (condicionado ao gate local); o default do modelo **de nuvem** é `deepseek-flash`, pinado no servidor, independente do catálogo local. |
| D-01/D-02/D-03/D-06/D-08/D-09/D-11/D-12/D-14/D-15 | Mantidos. D-03 ganha implementação no caminho pago (guardião + buffer, CP-07); D-06 (retenção local até apagar, opt-in) inalterado; D-15 continua; D-11/D-14 inalterados; D-09 (sem allow-list local) mantido com o contrato read-only/denylist. |
| ADR 0073 (DeepSeek upstream) | DeepSeek é **reativado** como upstream de uma rota nova do Coach Livre (não ressuscita o contrato legado `{kind}`/JSON/validador). Preços/versões atualizados pela tabela oficial de 26/12/2026 (`deepseek-flash` V4.1-Flash-1214; `deepseek-v4-pro` V4-Pro-0813); comentário stale 1017 corrigido no CP-03. |
| ADR 0051 (proxy stateless) | Proxy stateless, `X-Coach-Token`, auth/limites/TLS e rotação de env mantidos; nova rota DeepSeek-only adicionada; opt-in v4 do legado substituído por DP-16; a retenção no provedor, antes “risco aceito no MVP”, fica registrada como **desconhecida** (DP-18); modelo de ameaça do token em DP-19. |
| ADR 0084 (IA local) | O local deixa de ser único (D1/D2 revistos): volta a ser opção/fallback, com infraestrutura, download, licença, checksums, proveniência e tier mantidos. O roteamento novo é preferência de runtime (AUTO/LOCAL) + sonda local, sem depender só da flag de build. |
| ADR 0078/0074 (leitura ampliada/contexto do dia) | Já superseded pelo 0097; nada é reaberto além da menção. Fact packs/allow-list/validador semântico/consent v4 legados não retornam ao caminho novo. |
| ADR 0052–0055 (retenção) | Retenção local inalterada: conversa nova fica local até o usuário apagar; o que muda é a cópia que pode existir no provedor, desconhecida (DP-18). Sem schema novo. |
| `SPORTS_SCIENCE.md` | **Não muda**: sem regra fisiológica/evidência nova; autoridade do motor e limites D-01/D-02 permanecem. |
| Docs coordenados (CP-00b) | `AGENTS.md` §3.5/§3.6/§4/§5/§12; `PRIVACY.md` (modo nuvem, retenção desconhecida, escolha local, saneamento de “a implementar” stale); `PRD_IA_COACH.md`, `PRD_COACH_CHAT.md`, `PRD_IA_LOCAL.md`, `ARCHITECTURE.md` (inclui headers stale), `DECISIONS.md`, `ROADMAP.md`, `PROGRESS.md`, `RUNBOOK.md`, `TESTING.md` se necessário; cabeçalhos/status dos ADRs 0097/0073/0051/0084/0078/0074. `python3 tools/check_docs.py` verde. |

---

## 5. Alternativas avaliadas (registro curto)

| Alternativa | Por que não (nesta decisão) |
|---|---|
| Responses API / Anthropic API oficiais da DeepSeek | Existem hoje para os modelos [26/12/2026], mas o proxy já herda Chat Completions; mudar de API duplicaria cliente/parser e não traz ganho medido. Reavaliar depois com eval, registrado na auditoria (P1-8). |
| `strict` beta da DeepSeek como dependência | `/beta`, exige todas as propriedades required + `additionalProperties:false`; as 15 tools têm parâmetros opcionais e exigiriam redesenho. O app já valida; fica opcional/fora do spike se não houver redesenho. |
| Thinking ligado em produção desde já | Custo/latência maiores, `temperature` inócuo e passback obrigatório de `reasoning_content` (inclusive entre turnos) sob pena de 400; persistir raciocínio é proibido no desenho. Fica para spike/fatia própria. |
| DeepSeek direto do app/BYOK com chave no APK | Chave extraível/abusável; quebra o modelo de proxy/segredo; duplicaria budget/timeout/limites. |
| Reusar rotas legadas `/api/v1/coach/{kind}` com JSON/prompt v4/validador | Reintroduz JSON obrigatório, validador semântico, dossiê e amarras que o Coach Livre removeu; sem tools/streaming. |
| Só modelo local (status quo) | Limitações medidas de tool calling/contexto/velocidade/naturalidade; local segue como opção/fallback, não como único motor. |
| Dois passes JSON sobre DeepSeek | Fica como braço A do spike/alternativa pré-registrada se o function calling nativo falhar; perde encadeamento com resultado visto pelo modelo. |
| Enviar banco/SQL/1M de histórico sempre | Custo/latência/foco e superfície de segurança; tools tipadas e contexto calibrado cobrem o necessário; 1M é capacidade, não orçamento. |
| Validador semântico legado como gate | Mata contas/conceitos/conversa; já rejeitado; substituído por tools + trace + guardião numérico D-03 com buffer. |

---

## 6. Consequências, riscos e limitações

- **Positivas:** conversa pt-BR mais natural/encadeada; function calling nativo; memória/contexto
  maior e cache-aware; grounding D-03 efetivo sem exibir divergência; local preservado como
  opção/fallback offline; custo observável com teto por resposta; procedência real persistida;
  sem schema novo nem perda de export/delete/reset.
- **Trade-offs/limitações:** retenção no provedor **desconhecida** (DP-18); token compartilhado
  extraível (DP-19); guardião numérico não detecta janela/referente/ferramenta errada (medidos à
  parte); custo cresce com rodadas (multiplicador medido no CP-01); qualidade e latência reais só
  serão conhecidas no spike/eval; depende de deploy/smoke do proxy e de rede; modo local continua
  lento/limitado em 2B; default só muda após CP-08 + aceite.
- **Riscos mitigados:** injeção via dado importado (texto é dado, tools read-only, validação,
  tetos); loop/custo descontrolado (caps/rodadas/deadline/teto por resposta/budget); vazamento de
  segredo (chave só no servidor, token com rotação/limites); divergência numérica exibida (buffer +
  guardião); proxy quebrado/fora do CI (CP-03-pre + gate de testes); eval medindo fallback por falta
  de deploy (pré-condição Dokploy+smoke no CP-08).

---

## 7. Rollout, fatias e gates

Ordem revisada (uma fatia por sessão; parar em cada gate):

| Fatia | Conteúdo/gate |
|---|---|
| **CP-00a** | Este ADR (docs-only). **Gate: aceite explícito do usuário 0; sem aceite, para aqui.** Sem `.kt`, sem emendas de docs, sem API. |
| **CP-00b** | Emendas coordenadas de docs (§4) + `python3 tools/check_docs.py` verde + `git diff --check`. Nenhum `.kt`. |
| **CP-03-pre** | Corrigir `infra/coach-proxy/gradle/verification-metadata.xml` (checksum do `kotlinx-serialization-bom:1.8.0` gerado/revisado, não inventado) e provar `./gradlew -p infra/coach-proxy test` verde localmente; registrar o estado do job `proxy` do CI (que existe). Sem mudar comportamento do proxy. |
| **CP-01** | Spike debug-only/opt-in com token por env na máquina/aparelho, **nunca no CI**, dados sintéticos. Portar cenários/scorer do CL-09 (não o harness LiteRT); braços mínimos A (dois passes JSON) × B (function calling nativo) em `deepseek-flash` non-thinking; Pro/thinking-low/strict/contexto só em subset se o orçamento permitir (strict fora se não redesenhar tools opcionais). ≥2 repetições no subset âncora; métricas incluem rodadas/tokens por rodada **com as definições das tools**, tool choice/args válidos, % limpos, `ungroundedNumbers` por classe (incl. janela/referente), cache hit real, custo/resposta com multiplicador, p50/p95 total e TTFT. Rubrica cega com rater(es)/n/ordem aleatorizada/regra de empate pré-registrados. Saída `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-...md` (agregados). **Gate: go/no-go do usuário 0 sobre nativo vs dois passes e modelo; sem go, para aqui.** |
| **CP-02** | Contrato puro: prompt de nuvem (sem “local-only”, sem nome fixo; nome via tool, não no snapshot), `cloudToolsJson()` com JSON Schema completo das 15 tools (`additionalProperties:false`) + teste anti-drift com `CoachLivreToolSpec`/`CoachToolArguments`; `CloudContextPlanner` calibrável (snapshot só no fim, pergunta nunca cortada, resumo contexto-nunca-fato); esquema exato de passback (assistant `tool_calls` verbatim → um `tool` por id, `arguments` byte-a-byte); protocolo NDJSON fechado; formato de fatos que o guardião consumirá (decisão P0-1); estimador/taxa declarada. Gates: `:core:coach-contract:test`, `:core:domain:test`, Kover domínio ≥85%, spotless/detekt. |
| **CP-03** | Proxy rota `/api/v1/coach/livre/chat` com streaming NDJSON direto (sem construir app duas vezes; non-streaming só se justificado para debug), auth existente, modelo/tools/thinking/`max_tokens` pinados no servidor via contrato compartilhado, validação estrita de mensagens/limites/denylist explícita, rate limit por rodada + `Retry-After`, timeouts separados inatividade/total, parser de chunks com `usage` no último chunk, mapa completo de `finish_reason`, cancelamento propagado, teto de custo por resposta (DP-20), logs/budget estruturais com preço por modelo pinado; envs novas em `.env.example`/`docker-compose.yml`/`RUNBOOK.md`; testes com servidor HTTP falso e gate `./gradlew -p infra/coach-proxy test` verde (inclusive no job `proxy` do CI, ou pendência registrada explicitamente). |
| **CP-04a1** | Interface `CoachLivreAnswerEngine` (eventos atuais + `Done` com proveniência real), local implementando-a, controller/ViewModel/DI dependendo da interface; suíte existente verde sem retoques de assert. |
| **CP-04a2** | Cliente `HttpURLConnection`+`org.json` (sem dep nova) + engine DeepSeek (loop nativo, validação `CoachToolArguments`, inválida→erro estruturado contando no limite, paralelas em ordem todas respondidas, trace D-11, `factsTruncated`, erros tipados mapeados, buffer do turno final atrás da costura do CP-07). |
| **CP-04b** | Streaming NDJSON + buffer: deltas só do turno final pós-buffer; texto de rodadas de tool nunca vira `TextDelta`; cancelamento sem persistir parcial; retry sem novo `YOU`; fixtures de fragmentos (texto/tool call fatiados, `reasoning_content` ignorado, erro no meio, `done` com usage). |
| **CP-05a** | Roteamento AUTO/LOCAL com **default LOCAL** até o flip; store de preferência nomeado (chave/default/migração, sem Room novo); sonda de disponibilidade local sem inferência condenada; divisão explícita do deadline nuvem→local no fallback (só pré-delta); proveniência real persistida uma vez; disposição de `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` conforme §4. |
| **CP-05b** | UI da preferência em Dados/serviços (“Motor do Coach”), texto honesto de envio de dados na nuvem + consentimento DP-16, badge “Na nuvem · DeepSeek”/modelo externo independente do catálogo local; goldens só com revisão visual registrada; dark/light, 200%, TalkBack. |
| **CP-06a** | Contexto/cache: integrar `CloudContextPlanner` calibrado com dados do spike (taxa chars/token declarada vs `usage` real); prefixo estável com snapshot só no fim; prova de cache por `prompt_cache_hit_tokens` medido, não por comparação de string. |
| **CP-07** | Guardião D-03 puro: equivalências de formato (pace relógio↔segundos, sono `6h47`↔minutos, vírgula/decimal, arredondamentos), didáticos/`calculate`/pergunta permitidos, `null`≠0; reparo 1 tentativa (prompt/tetos nomeados) → supressão de frase com fecho determinístico (vazio → erro tipado/fallback nomeado); meta de falsos positivos pré-registrada sobre respostas limpas; log só com contagens. **Concluído localmente em 26/12/2026:** `CoachGroundingGuard` puro + `CoachLivreGroundingTurn` atrás da costura bufferizada P0-1; equivalências pace/sono/distância/tempo/FC/check-in/percentual/RPE/datas, faixas, arredondamento explícito 5%, `null`≠0, falha/truncamento, resumo nunca fato; meta pré-registrada ≤5% de falsos positivos/supressão em limpos (corpus sintético 14/14 sem supressão; eval real no CP-08); reparo 1 tentativa no protocolo fechado `messages` contando +1 rodada/request dentro de budget/deadline/4 rodadas/8 chamadas, sem tools no reparo nem recursão, `trace`/`facts`/`factsTruncated`/`usage` preservados, falhas/timeouts sem parcial; supressão por frase + fecho determinístico (vazio → `Error(INFERENCE)`); logs estruturais só com contagens/classes; +32 `@Test` canônicos (**4.875**). |
| **CP-08** | Eval final + deploy + aceite: pré-condição operável de redeploy do proxy no Dokploy com envs novas + smoke (`/health?probe=true` + 1 pergunta sintética real), dono e rollback registrados; corpus × repetições pré-registradas no S24U/proxy real (opt-in, nunca CI), injeção de falhas enumerada (rota morta, 429, avião, timeout); gates §9.2 corrigidos: TTFT pós-guarda, fallback separando “local respondeu” de “erro tipado honesto”, tool calls 100% válidas/0 escrita, ≥90% limpos/0 falha crítica, 0 número sem lastro nos âncoras pós-guardião, p50/p95/TTFT, custo dentro do budget com multiplicador de rodadas, rubrica cega ≥4,0/preferência ≥70% vs local; relatório `docs/COACH_LIVRE_DEEPSEEK_EVAL_2026-...md` só agregados. **Gate: aceite explícito do usuário 0.** **Bloqueado em 27/12/2026 no gate de opt-in/custo:** produção confirmada pelo usuário 0 no Dokploy no commit CP-07 (`6787307`), S24U conectado, health/probe/401 da rota checados sem segredo; usuário 0 deixou os testes para o uso contínuo (“deixe que os testes eu vou fazendo ao longo do uso”); nenhuma chamada paga/smoke/eval/rubrica/validação no aparelho; gates §9.2 **NÃO AVALIADOS**; default **LOCAL**. |
| **Flip do default** | **Somente após CP-08 verde + aceite:** preferência default vira AUTO; instalar no aparelho do usuário 0 e validar caminho único (streaming, badge, fallback em avião, trocar para LOCAL nas configurações). Rollback = preferência LOCAL ou remover token/URL do build ou desabilitar rota no servidor, sem downgrade de schema. |
| **CP-06b** | Condicional, somente depois do CP-08: `CHAT_SUMMARY` gerado com gatilho/custo/modo de falha nomeados via `recordChatSummary` existente, sempre contexto-nunca-fato; sem evidência de ganho, registrar adiamento e seguir com `get_chat_history`. |
| **CP-09** | Fechamento: ADR 0099 como implementado, docs finais, `install.sh`/RUNBOOK com o texto novo do token (vazio = sem nuvem; presente = DeepSeek habilitado; nunca pedir chave DeepSeek no APK), limpeza de legado/`COACH_LOCAL_ROUTING` só com inventário e fatia próprios, gates completos (`check`, `spotlessCheck`, `koverVerify`, `:app:assembleDebug`, `check_docs.py`, `git diff --check`) e validação manual no aparelho. |

---

## 8. Critérios de aceite deste ADR (CP-00a)

1. Este rascunho é aceito **explicitamente** pelo usuário 0 com as decisões DP-01..DP-15 ajustadas
   + DP-16..DP-20 e a cessação formal do soak (§3). Sem aceite, nenhuma fatia além de CP-00a/CP-01
   debug-only autorizada segue; CP-00b só depois do aceite.
2. Nenhum `.kt`, doc de emenda, schema, motor, dependência ou chamada de API foi tocado no CP-00a;
   WIP alheio preservado; `python3 tools/check_docs.py` e `git diff --check` verdes.
3. Após o aceite: CP-00b emenda docs coordenados (incluindo o registro desta cessação em
   `PROGRESS.md`/`ROADMAP.md` e a divergência de contagem de vereditos) e roda `check_docs`; depois
   CP-03-pre deixa o proxy verde antes de CP-03; CP-01 spike é o próximo gate de produto.

---

## 9. Referências

- `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` (v0.1; §4 fatos oficiais, §5 arquitetura,
  §7 DP-01..DP-15, §8 fatias, §9/§9.2 gates, §11 riscos, §14 ledger CP-C-01..CP-C-20).
- `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` (P0-1..P0-4, P1-1..P1-12, P2, tabela
  CP-C, vereditos DP, divisão de fatias, correções §7).
- `docs/adr/0097-coach-livre-local-first-tools-open-chat.md` (D-01..D-15, soak D-05/D-13,
  §2.2/§2.7/§6).
- `docs/adr/0073-deepseek-coach-upstream.md`, `docs/adr/0051-ia-coach-proxy.md`,
  `docs/adr/0084-ia-local-coach.md`, `docs/adr/0078-coach-read-only-data-and-open-voice.md`,
  `docs/adr/0074-coach-day-context-consent-v3.md`.
- `docs/PRIVACY.md`, `docs/ARCHITECTURE.md`, `docs/RUNBOOK.md`, `docs/PROGRESS.md`,
  `docs/ROADMAP.md`, `docs/TESTING.md`; `docs/SPORTS_SCIENCE.md` §7/§9/§13/§14 (inalterado).
- `AGENTS.md` §3–§9/§12 (regras de arquitetura, privacidade, ciência, testes e estilo).
- Fatos oficiais DeepSeek consultados em 26/12/2026: `api-docs.deepseek.com` (pricing, tool_calls,
  thinking_mode, kv_cache, json_mode, create-chat-completion); versões/preços sujeitos a mudança
  — revalidar em CP-01/CP-08.
