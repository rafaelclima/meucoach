# ROADMAP.md — MeuCoach

**Versão:** 1.174 · **Data:** 28/12/2026 · **Mudança:** Auditoria Corridas/Detalhe — Fases 4 e 5 implementadas localmente (ADRs 0106–0109 Aceitos, Room v36): PRD-04 vínculo histórico same-day com preview/undo e cross-day fora de escopo; PRD-08 RPE/nota record-only + preservação do RPE manual em `MANUAL → ACTIVITY`; PER-07 foto viva em WorkManager/FGS com progresso/retomada/cancelamento real; PRV-03 foto/arte preservada na lixeira até o expurgo definitivo; PRD-13 rota com marcas de km/sentido/elevação e card Story/Arte curto com mini-prévia/atalho; PRD-14 busca/filtro compacto no histórico; PRD-05 próximo do plano na leitura; PER-05 crop por transformação visual sem re-decode; ARQ-07 formatadores em `ui/common` com wrappers; ARQ-01/06 `ActivityDetailViewModel` 567 linhas sem `LargeClass` no baseline. Verificação: core:data focado, 1.268 testes app focados (1 assert antigo de RPE atualizado), detekt/spotless/assembleDebug e Roborazzi de Corridas/Detalhe verdes; `check_docs` só pendente do `TESTING.md` do WIP de Hoje. Pendências: ADRs 0106–0109 aceitos em 28/12/2026, validação em aparelho (FGS/MediaCodec/notificação/TalkBack/200%), UIX-15/UIX-13, PER-06 progresso isolado, PER-08 LazyColumn Studio, PER-02 emissão progressiva, PER-09 invariantes, PER-11 paginação/LIMIT e seções do `StoryStudioSheet`. **Versão anterior:** 1.173 · **Data:** 27/12/2026 · **Mudança:** CP-08 bloqueado no gate de opt-in/custo — usuário 0 confirmou produção no Dokploy rodando o commit CP-07 (`feat(coach): adiciona guardião determinístico D-03 no caminho pago (CP-07)`) e conectou o S24U; checagens externas sem segredo (`GET /health` 200, `GET /health?probe=true` 200 com `deepseek configured reachable=false`, `POST /api/v1/coach/livre/chat` sem token 401 NDJSON); usuário 0 deixou os testes para o uso contínuo (“deixe que os testes eu vou fazendo ao longo do uso”), sem opt-in/teto de gasto nesta sessão; nenhuma chamada paga, smoke real, eval, rubrica ou validação no aparelho executada; gates §9.2 **NÃO AVALIADOS**, CP-08 **não verde**, default **LOCAL**, sem flip/CP-06b/CP-09; docs atualizados, sem código/schema/dependência/proxy; nada commitado. **Versão anterior:** 1.172 · **Data:** 26/12/2026 · **Mudança:** CP-07 concluído localmente — guardião determinístico D-03 puro (`CoachGroundingGuard`): saída fechada `Approved`/`NeedsRepair`/`Suppressed`/`EmptyAfterSuppression` + flags/relatório só de classes/contagens, `toString` sem texto/valores, `SUPPRESSION_CLOSING` determinístico e `repairInstruction` curta; equivalências pace relógio↔s/km↔min/km, sono h/min↔min, km↔m, tempo h:mm:ss/h:mm/min↔s, FC/bpm, check-in frações↔percentual/RPE, vírgula/ponto/milhar ambíguo, arredondamento só explícito (5%) e faixas lastreadas, datas por fatos/pergunta/`contextDates` (hoje/ontem/segunda do snapshot), `null`≠0, `failed` excluído/`truncated` só trecho disponível, resumo nunca fato, pergunta/`calculate`/didáticos/conselhos permitidos, alta precisão sem o validador semântico legado; meta de falsos positivos pré-registrada ≤5% dos limpos com supressão (corpus sintético limpo 14/14 aprovado; eval real no CP-08; não afrouxar depois); `CloudGroundingFacts.contextDates` opcional ISO compatível; `CoachLivreGroundingTurn` integra ao `DeepSeekCoachLivreEngine` antes de qualquer `Generating`/`TextDelta`/`Done` (buffer P0-1) com 1 reparo no protocolo fechado `messages` (base+passback+assistant anterior+instrução), +1 rodada/request, tetos de budget/deadline compartilhado/4 rodadas/8 chamadas, sem tools no reparo nem reparo recursivo, `trace`/`facts`/`factsTruncated` intactos e `usage` acumulado; divergência persistente → supressão por frase + fecho (todo suprimido → `Error(INFERENCE)` sem parcial/`Done`), único `Done`/`Generating`, logs só estruturais sem payload; +32 `@Test` canônicos (**4.875**; `core:domain` 1.745→1.767, `app` 2.490→2.500; demais inalterados); TDD vermelho 2s/23s, focado verde 1m53s, domínio 20s, `:core:domain:check` 9s (Kover/detekt/FIT 93,01%), `spotlessCheck` 6s, `:app:assembleDebug` 25s, `check` 1m37s (226 tarefas) após flake pré-existente `CoachLivreChatViewModelTest` provado isolado em 9s, `verifyRoborazziDebug --tests "*ScreenshotTest"` 1m24s com 208 goldens bytes-idênticos e `check_docs` OK; sem proxy/contrato/`core:data`/schema/motor/`SPORTS_SCIENCE`/`install.sh`/UI/dependência/debug, sem chamada de nuvem, default LOCAL; nada commitado; próximo é CP-08. **Versão anterior:** 1.171 · **Data:** 26/12/2026 · **Mudança:** CP-06a concluído localmente — contexto/cache no caminho pago: `CloudContextBudget`/`CloudContextPlanner` com calibração declarada 3,5 chars/token vs smoke CP-01 (A 65,27%/B 80,20% de cache hit; taxa exata NÃO VERIFICÁVEL sem `usage`/chars por request no CP-08; defaults 32k/1.200/500/8 validados/configuráveis), prefixo estável byte-reprodutível com snapshot sem nome só no fim, corte oldest-first, pergunta nunca cortada/overflow honesto, resumo contexto-nunca-fato e orientação determinística `get_chat_history` com contagens quando `historyDropped>0`, `estimateRequestPromptTokens`/`fitsInBudget` puros para o loop; `DeepSeekCoachLivreEngine` reconstrói cada rodada como plano base + passback verbatim, aplica o budget em todas as rodadas, mantém `factsTruncated` e loga `usage` real (`promptTokens`/`completionTokens`/`cacheHitTokens`/`cacheMissTokens`/`totalTokens`/latência) só estruturalmente como evidência de cache por `prompt_cache_hit_tokens`/`miss` medidos, sem payload; +16 `@Test` (**4.843**; `core:domain` 1.736→1.745, `app` 2.483→2.490), goldens 208 inalterados; TDD vermelho 2s, focado verde 11s (flake alheio `CoachLivreChatViewModelTest` provado isolado em 1m04s), `detekt`/`spotlessCheck` 5s/`:app:assembleDebug` 11s/`check` 3m21s (226 tarefas) e `check_docs` OK; sem proxy/contrato/`core:data`/schema/motor/`SPORTS_SCIENCE`/`install.sh`/UI/dependência/debug, sem chamada de nuvem; nada commitado; próximo é CP-07. **Versão anterior:** 1.170 · **Data:** 26/12/2026 · **Mudança:** CP-05b concluído localmente — UI “Motor do Coach” em Dados e serviços com `Automático (DeepSeek quando disponível)` × `Preferir no aparelho` (default persistido LOCAL), consentimento/ativação DP-16 versionado (`SharedPreferencesCoachLivreCloudConsentStore`, prefs `meucoach_coach_livre_cloud_consent`, v1, default desligado; `CoachLivreCloudConsentActivation` no `CoachModule`), texto honesto de envio (DeepSeek via proxy, retenção desconhecida, modo local sem envio), fallback/erro tipado/sem proxy, revogação volta a LOCAL; badge `Na nuvem · DeepSeek` via `CoachExternalModelLabels` independente do catálogo local; copy neutra do Coach/Dados/Perfil; `COACH_LOCAL_ROUTING` intocada; +34 `@Test` (**4.827**; `app` 2.449→2.483) e 208 goldens (9 regravados + 1 novo, revisão visual); focado/verify Screenshot 1m28s, `check` final 2m17s e 1m53s (flake alheio `MetricsImportViewModelTest` provado isolado em 11s), `spotlessCheck` 6s, `:app:assembleDebug` 21s, `detekt`/`check_docs` verdes; sem proxy/contrato/domínio/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência/debug, sem chamada de nuvem; nada commitado; próximo é CP-06a. **Versão anterior:** 1.169 · **Data:** 26/12/2026 · **Mudança:** CP-05a concluído localmente — roteamento AUTO/LOCAL sem UI com default LOCAL: `CoachLivreRoutingStore`/`SharedPreferencesCoachLivreRoutingStore` versionado (`meucoach_coach_livre_routing`, `routingPreferenceVersion=1`/`routingPreference` `local`/`auto`, default LOCAL, ausência/versão divergente/valor desconhecido/tipo corrompido → LOCAL, sem Room/schema novo, sem dado sensível); `CoachLivreLocalAvailability`/`CoachModelLocalAvailabilityProbe` (`AVAILABLE`/`MODEL_ABSENT`/`DISABLED`/`UNKNOWN`, lê `CoachLocalSettings` + `CoachModelStore.installed()` sem sessão/warmUp/inferência/rede, falha de leitura → `UNKNOWN`) e `CoachLivreCloudActivation` (`Disabled` até CP-05b/DP-16); `RoutingCoachLivreEngine` atrás de `CoachLivreAnswerEngine` (LOCAL nunca constrói/chama nuvem; AUTO só com preferência persistida + ativação + proxy configurado, senão local; fallback nuvem→local só antes do primeiro `TextDelta`/Done e só em `MODEL_UNAVAILABLE`/`TIMEOUT`/`INFERENCE`, nunca em `CONTEXT_OVERFLOW`/`BUSY`/`Cancelled`; após delta/Done falha vira `Error`/`Cancelled` sem trocar de motor nem parcial de outro; sonda não `AVAILABLE` = erro tipado honesto sem inferência condenada; deadline compartilhado 60s com fatia nuvem nomeada `CLOUD_ATTEMPT_SLICE_MS=30_000ms` e restante para o local, testado com relógio fake; cancelamento repassa `cancel()` ao motor ativo e interrompe fallback; `Done` com proveniência real; logs estruturais sem payload); `CoachModule` fornece o roteador como `CoachLivreAnswerEngine` com engine nuvem lazy, controller/ViewModel/UI só na interface; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados até CP-09 (só estado de UI de `CoachOfflineViewModel`, não governam o novo roteamento); +35 `@Test` canônicos (**4.793**; `app` 2.414→2.449), TDD vermelho 2s, focado (`--rerun-tasks`) 1m16s, `spotlessApply` 6s, `spotlessCheck`/`:app:assembleDebug` 23s, `check` 2m51s (226 tarefas) e `check_docs` OK; sem proxy/contrato/domínio/schema/motor/UI/`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e goldens 207 inalterados; nada commitado; próximo é CP-05b (UI da preferência + consentimento DP-16). **Versão anterior:** 1.168 · **Data:** 26/12/2026 · **Mudança:** CP-04b concluído localmente — streaming NDJSON incremental no app + buffer do turno final: `CoachLivreCloudClient.send(..., onEvent)`/`DeepSeekLivreClient` entregam cada `text_delta|tool_calls|done|error` validado em ordem linha a linha em `Dispatchers.IO` (`HttpURLConnection`+`org.json`, sem dep nova, `BufferedReader.readLine()`; linhas vazias/`\r\n`/TCP fatiado sem perder caractere; `reasoning_content`/campo desconhecido/linha malformada/`done` ausente = `PROTOCOL` sem evento/log/texto; timeouts/deadline/cancelamento cooperativo/erros HTTP/IO/parse sem corpo/token/prompt/args; `done` com usage/model/finish_reason); `DeepSeekCoachLivreEngine` acumula `text_delta` do turno final em memória sem emitir `Generating`/`TextDelta`/`Done`, chama `CoachLivreFinalTurnGate` com texto completo + `CloudGroundingFacts` no `stop` e só após aprovação emite `Generating` → `TextDelta`s determinísticos em fronteira de palavra (limite 12 chars, surrogate-safe) → um `Done` único (proveniência `proxy` + model real do `done`, trace D-11, `factsTruncated`); texto de rodada de tool nunca vira `TextDelta` visível (só `assistant.content` do passback verbatim); `error` NDJSON/HTTP/timeout/IO/parse/finish_reason anormal/cancelamento no meio do streaming final ou de tool vira `Error`/`Cancelled` sem `TextDelta`/`Done`/parcial; seam suprimindo para vazio vira erro tipado; controller/ViewModel sem mudança de produção com regressão (deltas pós-buffer no `partialText`, cancel/erro sem persistir `COACH`/trace, `Done` persistido uma vez com proveniência, retry sem novo `YOU`); engine/cliente continuam fora do DI/controller/UI (default LOCAL preservado; wiring tests); +12 `@Test` canônicos (**4.758**; `app` 2.402→2.414), focado (`--rerun-tasks`) 1m16s, TDD vermelho 5s, `:app:detekt`/`spotlessCheck`/`:app:assembleDebug` verdes (8s na rodada final), `check` final 3m02s verde (duas rodadas anteriores com flaky alheio sob carga provado isolado: `TodayViewModelPersistTest` 14s, `DataManagementViewModelTest` 10s/par 1m27s), `check_docs` OK; sem proxy/contrato/domínio/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e goldens 207 inalterados; nada commitado; próximo é CP-05a (roteamento AUTO/LOCAL com default LOCAL). **Versão anterior:** 1.167 · **Data:** 26/12/2026 · **Mudança:** CP-04a2 concluído localmente — cliente HTTP do app `DeepSeekLivreClient` (`HttpURLConnection` + `org.json`, sem dependência nova: request canônico `{"messages":[...]}`, headers `Content-Type`/`X-Coach-Token`, leitura NDJSON estrita com `text_delta`/`tool_calls` verbatim/`done` com `usage`/`model`/`finish_reason`/`error` tipado, timeouts por request + deadline, cancelamento fechando stream, erros HTTP/IO/timeout/parse sem corpo/token/prompt em exceção ou log) e `DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` com loop nativo de function calling em rodadas únicas (`CloudContextPlanner`; validação `CoachToolArguments` como autoridade; inválidos/desconhecidos contam no limite e recebem erro estruturado só com campos/ferramenta; gateway read-only em ordem determinística com `CloudPassback` verbatim; tetos 8 chamadas/4 rodadas+resposta final/60 s compartilhado incluindo HTTP; `CoachTracePolicy` D-11; `factsTruncated` por página ou teto inicial declarado de 3.500 chars; seam `CoachLivreFinalTurnGate` pass-through com buffer P0-1 e um único `TextDelta` final; `Done.provenance` = `proxy` + `model` real do `done`; erros mapeados para `CoachLivreErrorKind` existente sem estender enum); `CoachLivreResultRenderer` extraído do engine local sem mudança de comportamento; engine/cliente NÃO ligados ao DI/controller/ViewModel/UI (default LOCAL preservado; wiring test garante); +38 `@Test` canônicos (**4.746**; `app` 2.364→2.402), focado (`--rerun-tasks`) 1m15s, `check` 3m19s, `spotlessCheck`, `:app:assembleDebug`, `check_docs` e `git diff --check` verdes; sem proxy/contrato/domínio/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e goldens 207 inalterados; nada commitado; próximo é CP-04b (streaming NDJSON + buffer, default LOCAL). **Versão anterior:** 1.166 · **Data:** 26/12/2026 · **Mudança:** CP-04a1 concluído localmente — interface `CoachLivreAnswerEngine` extraída em `app/coach/litert` (`modelId`, `warmUp`, `cancel`, `answer`) com `CoachLivreEvent.Done` carregando `CoachProvenance` real (não nula) do motor que respondeu; `CoachLivreEngine` local implementa a interface sem mudar comportamento (mesma máquina de dois passes) e emite `CoachProvenance(TRANSPORT_LOCAL, modelId)`; `CoachLivreChatController` recebe a interface e persiste `event.provenance` (removida a derivação fixa `TRANSPORT_LOCAL`+`engine.modelId`), `CoachViewModel` injeta `CoachLivreAnswerEngine?` e `CoachModule.provideCoachLivreEngine` fornece o engine local como `CoachLivreAnswerEngine` `@Singleton`; +3 `@Test` canônicos (**4.708**; `app` 2.361→2.364), suíte existente verde sem retoques de assert, `check` (2m19s), `spotlessCheck`, `:app:assembleDebug`, `check_docs` e `git diff --check` verdes; sem proxy/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e goldens 207 inalterados; nada commitado; próximo é CP-04a2. **Versão anterior:** 1.165 · **Data:** 26/12/2026 · **Mudança:** CP-03 concluído localmente — rota `POST /api/v1/coach/livre/chat` em `infra/coach-proxy` com streaming NDJSON, DeepSeek-only, auth `X-Coach-Token`, validação estrita/denylist/limites derivados do contexto 32k+tools+envelope, corpo upstream pinado pelo servidor, timeouts de inatividade/total, rate limit por rodada+`Retry-After`, parser SSE/usage/finish_reason, cancelamento propagado, teto DP-20/budget/logs estruturais sem payload e envs documentadas; corrigido `}` excedente no `done` do `CoachLivreCloudProtocol` com assert no teste existente; +49 `@Test` no proxy (67→116; canônicos **4.705**); proxy 116 verdes, `:core:coach-contract:check`, `spotlessCheck`, `check_docs` e `git diff --check` verdes; sem app/schema/motor/`SPORTS_SCIENCE`/dependência, sem chamada paga; deploy/smoke seguem CP-08; próximo é CP-04a1; nada commitado. **Versão anterior:** 1.164 · **Data:** 26/12/2026 · **Mudança:** CP-02 concluído (contrato puro da nuvem) após gate CP-01 go do usuário 0 (“pode avançar com os achados atuais”; alvo B nativo, `deepseek-flash` non-thinking explícito, schema completo sem `strict`, digest, contexto 32k calibrável) — `core:coach-contract`: `CoachLivrePrompts.CLOUD_SYSTEM`/`CLOUD_VERSION`, `CoachLivreTools.cloudToolsJson()` com JSON Schema completo das 15 tools (`additionalProperties:false`, sem strict), fingerprint recalculado (`9122b301…`) e `CoachLivreCloudProtocol` NDJSON fechado (`text_delta|tool_calls|done|error`, usage/finish_reason/error code); `core:domain/coach/chat`: `CloudContextPlanner`/`CloudContextBudget` calibráveis (snapshot sem nome só no fim, histórico oldest-first, resumo contexto-nunca-fato, pergunta nunca cortada), `CloudMessage`/`CloudMessageJson`/`CloudPassback` (tool_calls verbatim, um tool por chamada, `arguments` byte-a-byte) e `CloudFact`/`CloudGroundingFacts` para o guardião CP-07; +25 `@Test` canônicos (**4.656**; contract 21→30, domain 1.720→1.736); checks contract/domain (Kover/detekt/FIT 93,01%), spotless, proxy 67 testes e `check spotlessCheck :app:assembleDebug` verdes; sem tocar rota/produção/schema/motor/`SPORTS_SCIENCE`/dependência e sem chamada paga; **CP-03 não iniciado**; nada commitado. **Versão anterior:** 1.163 · **Data:** 26/12/2026 · **Mudança:** CP-01 (gate) — smoke pago opt-in executado com autorização do usuário 0 (teto US$ 0,30; “só o básico”, `DEEPSEEK_API_KEY` exportada no ambiente): 4 cenários sintéticos `S1,N2,N7,N10` × braços A+B, 1 run, 8 execuções, 0 erros, custo real **US$ 0,007620312**, BUILD SUCCESSFUL em 1m43s; A 3 clean/1 failed (1 falha crítica `invented_personal`), B 4 clean/0 crítica; tool calling 3/3 e 0 inválidas/desconhecidas/escrita nos dois; cache hit real 65,27% (A)/80,20% (B); latência p50/p95 A 3.327/5.441 ms e B 2.862/4.211 ms; TTFT A 2.078/2.783 ms e B 1.676/2.999 ms (pré-guarda); protocolo completo (62 cenários + âncora ≥2 runs + rubrica n=40) **não** executado — gates §9.2 completos **NÃO AVALIADOS**, nenhum default promovido, gate do usuário 0 aberto e CP-02 bloqueado; agregados em `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` §6.1; nada commitado. **Versão anterior:** 1.162 · **Data:** 26/12/2026 · **Mudança:** CP-01 (harness + pré-registro; medição paga completa NÃO VERIFICÁVEL) — harness HTTP debug-only/opt-in do spike DeepSeek em `app/src/debug`/`app/src/testDebug` (sem produção): corpus sintético 62 cenários (50 CL-09 + 12 novos), braços A dois passes JSON pelo `CoachLivreEngine` real vs B function calling nativo em loop único, ambos `deepseek-flash` non-thinking explícito; métricas/gates §9.2/rubrica cega/repetições pré-registrados em `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md`; estimativa offline ≈US$ 0,40 típico/≈US$ 4,30 teto; 21 testes offline passam + 1 driver opt-in pula; `check spotlessCheck assembleDebug` verdes; nenhuma chamada paga (`DEEPSEEK_API_KEY` ausente, sem opt-in), nenhum gate promovido, próximo é go/no-go do usuário 0 (CP-02 bloqueado); antecedente CP-03-pre (checksums dos BOMs kotlinx 1.8.0, 67 testes do proxy verdes localmente; job `proxy` do CI verde para `b7ce5186` no run `51999429538`). **Versão anterior:** 1.161 · **Data:** 26/12/2026 · **Mudança:** CP-03-pre concluído localmente — proxy verde: `infra/coach-proxy/gradle/verification-metadata.xml` ganha os checksums ausentes de `kotlinx-coroutines-bom:1.8.0` e `kotlinx-serialization-bom:1.8.0` gerados pelo Gradle e conferidos contra o Maven Central; `./gradlew -p infra/coach-proxy test --no-parallel` verde com 67 testes; sem `.kt`, sem mudança de comportamento do proxy e sem dependência nova; job `proxy` do CI existe, mas o estado para a árvore corrigida é NÃO VERIFICÁVEL até commit/push; próximo é CP-01 (spike DeepSeek debug-only/opt-in, go/no-go). **Versão anterior:** 1.160 · **Data:** 26/12/2026 · **Mudança:** CP-00b concluído — auditoria do plano recebida, ADR 0099 aceito em 26/12/2026 (CP-00a), emendas coordenadas de docs executadas (sem `.kt`): Coach Livre ganha modo nuvem DeepSeek via proxy existente ao lado do local (implementação pendente; próximo é CP-03-pre → CP-01); soak D-05/D-13 formalmente cessado em 26/12/2026 (≤2 dias, critério (i)–(v) não cumprido; proxy permanece produção); modo local entregue em CL-00..CL-09. **Versão anterior:** 1.159 · **Data:** 26/12/2026 · **Mudança:** plano Coach Livre com DeepSeek (modelo pago) ao lado do modelo local (docs-only, para auditoria independente; plano em `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` e prompt em `docs/PROMPT_AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md`; sem código/schema/motor). **Versão anterior:** 1.158 · **Data:** 26/12/2026 · **Mudança:** destaque do check-in no Hoje (revisão 26/12/2026) — pill “Check-in pendente” no cabeçalho da prontidão, bloco `accentSoft` com título “Falta o check-in de hoje”, copy de consequência (“Responda 4 perguntas para ajustar o treino.”) e `McSecondaryButton` de largura total “Fazer check-in”; mesmo bloco no estado sem dados (“Sem dados” + `readiness-check-in`); `McDivider` separa dos links neutros; “Iniciar” segue a única CTA primária em lima; sem mudança de regra, schema ou motor; 3 goldens de prontidão pendente regravados (207 no total). **Versão anterior:** 1.157 · **Data:** 25/12/2026 · **Mudança:** ADR 0098 emendado (§6.1, revisão independente) — Comparar períodos: A cronológico como base × B recente como comparado, janela observável nas taxas semanais (suprimidas com <14 dias em janela parcial/de estreia), hero sem percentual bruto com mês parcial, cobertura de distância rotulada sem delta, piso de 3 corridas no domínio valendo para tabelas e gráficos (FC em pontos/linha; economia com azul/ciano próprios), janela de 24 meses com mês fora dela nomeado, resumo determinístico no topo, mês único sem auto-comparação e seletor empilhado em fonte grande; 3 goldens novos (207 no total). **Versão anterior:** 1.156 · **Data:** 25/12/2026 · **Mudança:** Coach Livre — sono em horas e minutos: `get_health` formata sono como `6h47`/`7h`/`45 min` em vez de minutos totais; prompt do falante ganha regra “horas e minutos, nunca minutos totais”, fingerprint recalculado e teto `SPEAKER_SYSTEM_MAX` 680→700; sem schema, motor ou UI. **Versão anterior:** 1.155 · **Data:** 25/12/2026 · **Mudança:** Coach Livre — check-in acessível: `get_health` em digest rotulado por dia (campos de check-in explícitos, mais recentes primeiro), gateway paginando do mais recente, descrição/prompt citando check-in e consulta determinística a `get_health` em perguntas de check-in/saúde sem chamada do planner (datas citadas, dia relativo ou últimos 7 dias); fingerprint do contrato Livre recalculado; sem schema, motor ou UI. **Versão anterior:** 1.154 · **Data:** 25/12/2026 · **Mudança:** ADR 0098 — Comparar períodos: rota secundária de Tendências com comparação A×B de dois meses do calendário, volume/FC média/ritmo/economia por modalidade, gráficos de evolução mensal e economia, deltas neutros, ausência como `—`/lacuna e piso de 3 corridas; domínio puro, sem schema/motor/LLM. **Versão anterior:** 1.153 · **Data:** 25/12/2026 · **Mudança:** bottom bar compacta (revisão do ADR 0096 §6) — pílula com 56 dp de conteúdo mínimo (era 72), padding vertical do item 6/6 dp (era 8/12), respiro inferior mantido em 12 dp (o ajuste a 8 dp encostou no handle de gestos do S24U e voltou a 12 dp em 25/12/2026); cápsula 48×30 dp, ícone 20 dp, margens laterais 12 dp, largura máxima 480 dp, labels, alvos ≥48 dp e `LocalBottomBarClearance` preservados; `TourTabMap` espelhado; a revisão plena de acessibilidade (200%, TalkBack, validação manual) fica em segundo plano para reavaliação futura a pedido do usuário 0; goldens `bottom-bar-*`, `tour-components-*` e `tutorial-3-*` revisados. **Versão anterior:** 1.152 · **Data:** 23/12/2026 · **Mudança:** ADR 0097 aceito (docs-only; CL-00 concluído) — Coach Livre local-first com ferramentas read-only, conversa aberta/streaming, grounding em camadas, retenção local com opt-in, Room v34 aditiva planejada, retirada de proxy/token após soak e default capaz condicionado ao spike CL-01; implementação pendente (próximo: CL-01). **Versão anterior:** 1.151 · **Data:** 22/12/2026 · **Mudança:** ADR 0096 — bottom bar em pílula flutuante de vidro líquido (Haze 2.2.0, blur/refração/rim), conteúdo das abas rolando atrás com `LocalBottomBarClearance`, labels e seleção lima preservados; `TourTabMap` espelhado; vidro restrito à bottom bar. **Versão anterior:** 1.150 · **Data:** 22/12/2026 · **Mudança:** hierarquia do check-in no Hoje — atalho “Fazer check-in →” no card de prontidão (dados parciais sem check-in) e no sheet de explicação; card pendente sobe para depois do treino e o concluído “Revisar” permanece no rodapé do histórico; sem mudança de regra, schema ou motor. **Versão anterior:** 1.149 · **Data:** 22/12/2026 · **Mudança:** revisão visual dos 3 prints (modal de prova com Salvar primário/Cancelar neutro, data com calendário e rolagem; Hoje com uma única CTA primária preenchida, oferta de menor impacto rebaixada e aviso inline; plano da semana com intervalo de datas, cabeçalho sem quebra em 200%, 7 dias com descanso discreto, datas pt-BR e links diferenciados) — sem mudança de regra, schema ou motor. **Versão anterior:** 1.148 · **Data:** 22/12/2026 · **Mudança:** ADR 0095 — evento de prova aceita distância customizada de 1 a 42,2 km em metros exatos, com rótulos numéricos (`21,1 km`, `42,2 km`), campo numérico com atalhos e regras pela classe canônica conservadora; Room v33 (`race_events.distanceMeters`). **Versão anterior:** 1.147 · **Data:** 19/12/2026 · **Mudança:** T-28/F-05 — nota de que o schema v29 foi consumido pela migração de limpeza de sono legado (`daily_metrics.sleepDurationMin` fora de 180–840 min → `NULL`), então a Fase B do Começo usa o próximo schema livre (v30). **Versão anterior:** 1.146 · **Data:** 17/12/2026 · **Mudança:** T-11 — item do eval de 30 cenários marcado como concluído (F1d/F2d) com a validação no aparelho permanecendo aberta em item próprio; demais `[ ]` auditados um a um e mantidos por serem pendências reais. **Versão anterior:** 1.145 · **Data:** 16/12/2026 · **Mudança:** UX-HOJE-21 — override de esteira vira switch contextual “Correr na esteira hoje” no card “Treino de hoje”, com explicação e consequência; card de clima permanece só contexto.

> Sem prazo. O critério é qualidade e confiança, não velocidade. Cada fase termina com build verde, testes e documentação atualizada.

## Visão de fases

| Fase | Objetivo | Status |
|---|---|---|
| **0 — Fundação** | Repositório, build, CI, design system, modelo, domínio inicial, import e detalhe de atividade | **Concluída em 30/10/2026** |
| **1 — Coach** | Perfil, calibração, carga, prontidão, prescrição, Hoje, Tendências, Health Connect | **Em andamento — ciclos 1–4, D3–D6 e ADR 0070 concluídos; P1-12 (4 semanas de uso real) e validação em aparelho pendentes** |
| **2 — Nuvem e extensões** | Backend Ktor/Postgres, sync, Dokploy, widgets, mapas, release | Planejada; o proxy mínimo do Coach já existe como infraestrutura da IA, mas backend/sync seguem futuros |
| **3 — Experimental** | Social, conector Zepp, explicações com LLM, Story e Wear OS | **Parcial — Story/LLM entregues; Zepp/social/Wear e backend completo planejados** (ver §Fase 3) |

---

## Fase 0 — Fundação

### P0-01 · Documentação e decisões

**Status:** concluído em 27/10/2026

- [x] Produto, arquitetura, dados, ciência, design, testes, roadmap, runbook.
- [x] ADRs iniciais.
- [x] Tokens DTCG.
- [x] Avaliação inicial do usuário 0 com dados reais.

**Aceite:** documentação revisável, decisões rastreáveis, nenhum dado real no repo.

### P0-02 · Bootstrap do repositório

**Status:** concluído em 28/10/2026

- [x] Stack validada em projeto limpo (AGP 9.4.1, Gradle 9.8.2, Kotlin 2.4.21, Room, Hilt, KSP).
- [x] Version catalog, wrapper, `.gitignore`, `.editorconfig`.
- [x] Módulos `:app`, `:core:model`, `:core:domain`, `:core:designsystem`.
- [x] `spotless`, lint Android, Kover.
- [x] CI GitHub Actions.
- [x] Makefile.

**Aceite:** `./gradlew check assembleDebug` verde em clone limpo; CI configurado.

### P0-03 · Design system base

**Status:** concluído em 28/10/2026

- [x] Tokens em Kotlin (dark/light), tipografia Geist/Inter, shapes.
- [x] Componentes: `McCard`, `McPrimaryButton`, `McSecondaryButton`, `McStat`, `McConfidenceBadge`, `McGauge`, `McSectionHeader`, `McPill`, `McEmptyState`.
- [x] Previews dark/light da tela Hoje.
- [x] Tela Hoje de demonstração com dados estáticos.
- [x] Navegação inferior e shell do app.
- [x] Instalação e verificação visual em emulador API 35.

**Aceite:** app instala e mostra Hoje premium em dark/light; componentes sem hex solto.

### P0-04 · Modelo e domínio inicial

**Status:** concluído em 28/10/2026

- [x] `Pace`, `Distance`, `ActivitySummary`, `AthleteProfile`, enums.
- [x] Zonas de FC por LTHR + testes de limite.
- [x] Zonas de pace por limiar + testes.
- [x] TRIMP, rTSS, sRPE, CTL/ATL/TSB, ACWR + testes.
- [x] Prontidão v1 com pesos renormalizados, confiança e flags + testes.
- [x] Cobertura `core:domain` ≥ 85% de linhas (atual: 99,88%).

**Aceite:** cálculos conferem com casos à mão; nenhuma exceção inesperada; Kover verde.

### P0-05 · Parser FIT

**Status:** concluído em 28/10/2026

- [x] Decodificador do subconjunto FIT (file_id, record, lap, session, event, device_info, developer fields).
- [x] CRC, endianness, compressed timestamps.
- [x] Normalização de cadência (strides/min → passos/min).
- [x] Testes com as 4 fixtures FIT sanitizadas dos arquivos reais.
- [x] Comparação local com `fitdecode`.
- [x] Testes de erro (truncado, CRC, definição inválida).
- [x] Gate de cobertura de branches ≥ 90% para o pacote do parser.

**Aceite:** resumo e samples dos 4 FIT batem com a referência; parser não quebra com lixo. Os 3 TCX antigos ficam para o P0-06.

### P0-06 · Parser TCX e GPX

**Status:** concluído em 29/10/2026

- [x] TCX com laps, trackpoints, FC, cadência, posição (usar os 3 TCX antigos em `~/Documents/Rafa/`).
- [x] GPX com extensões comuns e fallback sem elevação.
- [x] Testes de XML malformado, namespaces, encoding.
- [x] Dedup entre formatos.

**Aceite:** FIT > TCX > GPX; mesma atividade não duplica; os 4 FIT e os 3 TCX reais abrem sem erro. Os 3 TCX foram sanitizados para `fixtures/tcx/`; GPX real não entrou no repo, e as extensões são cobertas por fixtures sintéticas.

### P0-07 · Persistência (Room)

**Status:** concluído em 30/10/2026

- [x] `core:data` com entidades `Activity`, `Lap`, `SampleBlob`, `ImportJob`.
- [x] DAOs + repositório.
- [x] Migração 1→2 de teste.
- [x] Blob comprimido com round-trip.
- [x] Backup desativado; export/delete básico.

**Aceite:** importar, listar, abrir e apagar atividade sem perder consistência. Entregue com Room v2, migração testada, `SampleBlobCodec` (`gzip-columnar-v1`), `ActivityRepository`, export JSON básico e 26 testes em `core:data`.

**Exclusão por atividade (UI):** concluída em 03/11/2026 — menu `Mais opções` no detalhe, confirmação e soft delete; lista, Hoje e Tendências reagem via Flow.

### P0-08 · Importação — CONCLUÍDO

- [x] File picker (SAF) + share intent.
- [x] Fila persistente (`WorkManager` 2.12.0, `HiltWorkerFactory`).
- [x] Progresso, erro, dedup, substituição `FIT > TCX > GPX`, alternates, restauração.
- [x] Tela `ActivitiesScreen`, `sourcesLabel` (`FIT · TCX · GPX`), histórico de import.
- [x] Oferta reativa ao importar: corrida do dia com sessão pendente abre overlay para vincular ao treino; se o dia já foi concluído, aviso de que fica como treino livre; `MANUAL` pode ser corrigido pela corrida real (08/11/2026).
- [x] Testes de `ViewModel`, `Staging`, `Coordinator`, `ShareIntentReader`.

**Aceite verificado:** `./gradlew check :app:assembleDebug spotlessCheck` — 214 testes, 0 falhas; `core:domain` 98,91% / 86,12% branches; `core:data` 44 testes; share + picker funcionando.

**Aceite:** arrastar/selecionar 3 formatos da mesma corrida → 1 atividade, mensagem clara.

### P0-09 · Detalhe da atividade — CONCLUÍDO

- [x] Hero (distância, tempo, pace).
- [x] Gráfico pace × FC × tempo.
- [x] Splits, cadência, potência, elevação.
- [x] Rota (polyline estática offline).
- [x] "O que aprendemos" com `R-ACT-01`/`R-ACT-02`, evidência e confiança.
- [x] Zonas de FC por LTHR (dependem da calibração do P1-02).

**Aceite verificado:** `RealFixturesDetailTest` importa e abre os 7 treinos reais sanitizados sem erro; TCX confere distância, duração e cadência com o README; suíte verde.

### P0-10 · Harness de testes

**Status:** concluído em 30/10/2026

- [x] Fixtures sanitizadas + scripts (`tools/sanitize_fit.py`, 4 FIT; `tools/sanitize_tcx.py`, 3 TCX) e GPX sintético.
- [x] Golden scenarios iniciais (`G-LOAD-01`, `G-READY-01`…`04`).
- [x] Robolectric + Compose UI e Roborazzi (dark/light do detalhe).
- [x] CI com relatórios e artefatos.
- [x] `docs/PROGRESS.md` atualizado.

**Aceite:** suíte roda em < 2 min local; CI bloqueia regressão.

---

## Fase 1 — Coach

### P1-01 · Onboarding e perfil

**Status:** concluído em 30/10/2026

- [x] Formulário em 3 passos: dados pessoais, objetivo/disponibilidade e rotina.
- [x] Persistência local em Room v4 e edição preservando calibração.
- [x] Gate de primeiro uso e tela de resumo do perfil.
- [x] Validação por passo, mensagens em pt-BR e testes de ViewModel/UI.
- [x] Dias preferidos de longão/forte (ADR 0082, Opção A A1/A4a): seção opcional com chips dia+min, validação `DAY_PREFERENCES`, resumo “Longão/Treino forte preferido” e `R-PLAN-12` em `usedData`; salvar com mudança avalia a semana vigente uma vez (`explicit = true`).

**Aceite:** perfil completo é salvo e reaberto; ausência de dados não bloqueia o app depois do onboarding.

### P1-01B · Janela de planejamento e lembretes (ADR 0070)

**Status:** concluído em 27/11/2026; validação no aparelho pendente.

- [x] Horário habitual de treino opcional no perfil/onboarding (schema v23, legado `NULL`).
- [x] Check-in 30 min e treino 15 min antes do horário habitual; 18h/07h sem o campo.
- [x] Prévia da próxima semana persistida na primeira abertura de domingo, sem contar como histórico antes de começar.
- [x] Aviso local de domingo às 18h somente quando a prévia existe.
- [x] Treino forte futuro marcado como “Condicionado ao check-in”; confirmação no dia.
- [x] Primeira semana parcial explicada e bloco “Próxima semana” na revisão semanal.
- [x] Goldens `today-next-week-dark` e atualizações de onboarding/perfil/revisão.

**Aceite:** quem corre às 4h encontra o plano da semana antes do treino e o check-in/lembrete no horário certo; a prévia nunca parece um contrato e não entra em adesão/volume antes da segunda.

### P1-02 · Calibração

**Status:** concluído em 30/10/2026; ampliado em 03/11/2026; Tier B estima e chega à tela em 11/11/2026 (ADR 0035, fatias 1–2); validado em dados reais no mesmo dia

- [x] Tier A/B/C por performance recente e treinos com FC+pace.
- [x] VDOT, pace de limiar e LTHR com fórmulas documentadas.
- [x] Tela de entrada/resultado, confiança e avisos.
- [x] Salvamento no perfil e resumo de calibração.
- [x] Zonas de FC no detalhe da atividade após calibrar.
- [x] LTHR manual no perfil, com validação contra FC de repouso e máxima vista.
- [x] “Usar esta corrida para calibrar” apenas em esforço elegível, com formulário preenchido e confirmação explícita.
- [x] Tier B (BUG-06/FR-006, fatia 1): sem prova recente, pace de limiar pelo melhor esforço sustentado de 20–35 min com FC, VDOT derivado a 88% e LTHR na janela 25–35 min, confiança média, avisos e confirmação explícita (`ADR 0035`).
- [x] Tier B fatia 2: `CalibrationViewModel` alimenta `trainingEfforts` com os treinos do contador, a tela oferece “Estimar pelos meus treinos” (≥ 3 esforços), mostra a estimativa com copy honesta, sem IDs técnicos, e mantém goldens dark/light e de Tier B.
- [x] Validação em dados reais (11/11/2026): estimativa de VDOT 30,6 e pace 6:18/km contra 29,63 e 6:28/km do VDOT de prova (5k ~31 min), ~3% acima; a calibração salva (27,09) era conservadora.

**Aceite:** performance recente gera VDOT/LTHR/pace; ausência de dados não inventa valores; perfil mantém a calibração; a estimativa por treinos só chega ao perfil após confirmação explícita e ficou dentro da tolerância da prova no usuário 0.

### P1-03 · Motor de carga

**Status:** concluído em 30/10/2026; viés do PMC corrigido em 11/11/2026

- [x] Integração com atividades importadas e perfil calibrado.
- [x] TRIMP/rTSS sem soma no mesmo dia; CTL/ATL/TSB.
- [x] ACWR e monotonia como flags, com dias sem carga explícitos.
- [x] Tela Tendências com PMC em Canvas.
- [x] Golden `G-LOAD-02` do motor de 28 dias.
- [x] Burn-in de 180 dias das EMAs do PMC (BUG-03): histórico anterior à janela de 42 dias alimenta CTL/ATL; sem histórico, a série continua começando em zero; cobertura e `lastActivityAt` não usam o aquecimento.

**Aceite:** série de carga bate com o golden; ausência de dados não gera ACWR falso; a UI não trata ACWR como meta; carga constante converge para o valor real em vez de 63% dele.

### P1-04 · Prontidão

**Status:** concluído em 30/10/2026; z-score de HRV corrigido em 11/11/2026 (validação instrumentada do Health Connect pendente)

- [x] Check-in diário de 15 s (sono, fadiga, dor, estresse + doença/lesão).
- [x] Persistência por data e prontidão real na tela Hoje.
- [x] CSV diário (sono, RHR, HRV, SpO2) com importação no perfil.
- [x] Health Connect read-only (sono, RHR, HRV, SpO2) com permissões e sync de 30 dias.
- [x] Diagnóstico básico de fontes, base local e confiança na tela Hoje.
- [x] Histórico de prontidão dos últimos 14 dias em Tendências.
- [x] HRV em espaço logarítmico (BUG-04): média e desvio de `ln(RMSSD)`; `HrvMetrics.zScore` é a única fonte do score, e a prescrição sobe para `daily-prescription-v3`.

### P1-05 · Prescrição

**Status:** em andamento — recomendação diária concluída em 30/10/2026; progressão de volume concluída em 12/11/2026 (ADR 0038)

- [x] Guardrails: doença/vermelho, sono curto/âmbar, ACWR > 1,5.
- [x] Fácil Z2 com pace E e FC Z2 quando calibrado; RPE sem calibração.
- [x] Recomendação na tela Hoje com regra/evidência/confiança.
- [x] Plano semanal conservador por disponibilidade, com até 2 qualidades (a segunda só com progressão).
- [x] Plano persistido por semana (Room v7), sem reescrever com check-ins.
- [x] Taper por prova-alvo e qualidade nomeada por experiência.
- [x] Progressão por dose de qualidade, com disponibilidade como teto (ADR 0010).
- [x] Blocos/periodização por nível e plano de prova (FR-012, [ADR 0043](adr/0043-periodization-by-level.md), concluído em 15/11/2026).
- [x] Deload a cada 4ª semana consecutiva de plano (−25% no volume, intensidade mantida).
- [x] Progressão de volume a partir do realizado (FR-004/N-07, ADR 0038): base é o maior volume concluído com evidência nas últimas 4 semanas, +6% somente com semana anterior ≥ 80%, prontidão verde e ACWR conhecido; disponibilidade continua teto; sem histórico, volume pela agenda com aviso; `R-PLAN-01` passa a ser emitida.
- [x] Calor e esteira (autorreporte +3% subordinado a FC/RPE; qualidade na esteira por velocidade/inclinação).
- [x] Prescrição única do dia persistida e versionada; plano como intenção (C1-03, ADR 0023).
- [x] Rampa de entrada do cold-start (ADR 0053, 19/11/2026): intermediário/avançado com VDOT recente com proveniência (≤56d) mantém 1 qualidade ≤30min sem 8 dias de carga (`R-COLD-01`); verde + check-in + sono ≥6h, sem recovery/taper/race; iniciante bloqueado, sem progressão, confiança LOW; sugestão de nível na calibração.
- [x] Exibir no plano o limite de 2 treinos fortes por semana (13/11/2026): o card do plano no Hoje mostra “Dois treinos fortes é o máximo desta semana.” quando a semana atinge o teto; abaixo do teto, nada aparece (o rationale já explica o motivo).

**Aceite parcial:** cenário vermelho/doente nunca gera qualidade; dia verde calibrado gera fácil com alvos; sem calibração não inventa pace.

### P1-06 · Tela Hoje

**Status:** em andamento — dados reais concluídos em 30/10/2026

- [x] Prontidão, treino recomendado e plano semanal reais.
- [x] Carga (CTL/ATL/TSB), km por dia e última atividade do banco.
- [x] Ações de concluir/pular sessão com motivo persistido.
- [x] Notificações locais de check-in e treino com deep link.
- [x] Iniciar (prévia de cronômetro) e trocar treino (com guardrails); sessão guiada persistente constava no ciclo 3 e foi proposta para o ciclo 2, ainda sem aprovação (`docs/archive/PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md` v0.2).
- [x] Histórico de conclusão do plano em Tendências (8 semanas, sem streak).
- [x] Cards compactos: prontidão em duas linhas por sinal e plano sem pill de tipo redundante.
- [x] Plano em uma linha por sessão, rationale recolhível e carga vazia sem zeros.
- [x] Um card principal; plano como contexto com selo “Ajustado hoje” e sem CTA de conclusão próprio (C1-03).
- [x] Conclusão com evidência (corrida vinculada ou “fiz sem registro”) e vínculo 1:1; descanso/doença encerram o dia (C1-04).
- [x] Treino concluído: selo “Concluído”, resumo do que foi feito, plano como contexto e ações escondidas; “feito sem registro” explicado no card e no plano (08/11/2026).
- [x] Sem streak: dias sem check-in não geram punição nem cobrança (princípio "sem culpa").
- [x] PRD UI/UX Hoje (30/11/2026): 20 achados; P0-01 corrigido (dia/título/duração em colunas fixas, status em linha própria, goldens 100%/200%), P0-02 corrigido (`McCompactPill` de uma linha para a zona acima das métricas, `McStatusLabel` junto ao título; goldens 360 dp/200%), P0-03 corrigido (número + unidade na mesma linha de base, delta neutro de uma linha abaixo com seta, descrição acessível; goldens 360 dp/200% dark/light), P0-04 corrigido (gráfico de carga com leitura, unidade em km, valores diretos, zero como slot vazio, “Hoje” marcador separado do dado, semana zerada com estado claro e descrição acessível; goldens do gráfico em 360 dp/200% e semana vazia) e P0-05 corrigido (D1 A+B: CTA acima da rationale, Iniciar primária + Trocar secundária, Como executar/Já corri terciárias com o mesmo sheet/diálogo, POR QUÊ tocável sem entrada duplicada; goldens do Hoje regravados), P0-06 corrigido (bottom bar 72 dp + safe area) e P1-07 a P1-15 corrigidos (supressão em overflow com confirmação, versões só no sheet, glossário, política de links, resumo com divisor, métricas com unidade, matriz de cor, título real primeiro com “No lugar de …” sem duplicar o “Planejado”, uma entrada de explicação por contexto com “Replanejar semana” descrito) e P2-16 corrigido (check-in concluído em inset neutro + ícone de sucesso, alvo único “Revisar”) e P2-17 verificado como **não reproduzido** (5 ícones outlined, render único, labels mantidos; regressão travada) e P2-18 com durações tabulares no plano (`PlanDurationTextStyle`; 7 goldens regravados) e P2-19 verificado como **não reproduzido** (jargão ausente; `TodayMicrocopyTest` trava; sem mudança de produção) e P2-20 com a barra do POR QUÊ intrínseca (`TodayWhyBarTest`; 6 goldens regravados). **PRD do Hoje completa e validada no aparelho: 20/20 (tudo ok, 30/11/2026).** Próximo ciclo de produto a priorizar com o usuário 0.
- [x] “Ajustar dias” da semana vigente (ADR 0082, Opção A A3/A4b): ação no card vigente + CTA no “Por que este plano?”, sheet “Dias desta semana” com dia + tempo livre, prévia honesta, validação imediata e `replanDayPreferences`; temporário (não grava o perfil), com diff/aceite/undo pelo replan versionado.
- [x] Sheet “Dias desta semana” com rodapé fixo (UX-DIAS-01, 08/12/2026): “Ver sugestão” e “Cancelar” sempre visíveis fora da área rolável, aviso “A semana já está assim.” no rodapé e introdução com o escopo semanal/disponibilidade; copy alinhada ao build validado no S24.
- [x] Antecipar treino para hoje (ADR 0086, 13/12/2026): F0–F3 concluídas — `SessionMove`/`R-PLAN-13` aceita hoje quando a origem é futura, o tempo é o mesmo e hoje é descanso/sem treino treinável (a linha `REST` é substituída); prontidão vermelha/doença, prova, recuperação, espaçamento e volume são validados; gravação transacional com revisão `SESSION_ANTICIPATED`, aceite no app, prescrição recomputada, `cancelAnticipation` e undo genérico protegido; UI “Mudar de dia” lista Hoje, copy de antecipação e “Cancelar antecipação” no card do plano/mensagem; goldens `move-session` regravados. **Validação no S24U pendente.**
- [x] Chips com dia + tempo livre e motivo visível nos dias bloqueados, com o confronto longão × forte impedido nos dois sentidos já na seleção (UX-DIAS-02, 08/12/2026): “é hoje”, “já passou”, “dia do longão”, “ao lado do longão”, “dia do forte”, “ao lado do forte” e “máx. 2 dias” no próprio chip; validação do replanner mantida como rede de segurança. Fatia 4 concluída em 08/12/2026 (UX-DIAS-04): ação “Mudar o padrão →” no sheet fecha e abre `profile/edit/days` no passo de objetivo + dias (`initialStep = 1`, `goToStep` após o load; título “Objetivo e dias” em edição). Fatia 3 concluída em 08/12/2026 (UX-DIAS-03): respiro de 12 dp antes dos títulos, check de seleção (não só cor), títulos com `heading`, erro em 14 sp com `liveRegion` educada, prévia em delta (“+ sábado” / “sem sexta-feira”), cópia revista (“Escolha até 2 dias”, “o treino forte”, “Nada é aplicado antes de você confirmar.”) e golden 200%.
- [x] Continuidade dos fluxos explícitos de replanejamento no Hoje (UX-REPLAN-01, 15/12/2026): “Mudar de dia”, “Ajustar dias” e “Replanejar semana” mantêm o sheet aberto em seleção → “Gerando sugestão…” → “Sugestão pronta” (revisão no mesmo sheet, sem supressão automática, com “Escolher outro dia” preservando a seleção), erro inline com seleção preservada, aceite com snackbar visível e recuperação por snackbar “Sugestão pronta. · Ver” se o sheet for fechado durante a avaliação; `explicitResultId` no `ReplanUiState` correlaciona o resultado ao pedido explícito e a nota de antecipação deixa de afirmar que hoje não muda; testes `TodayReplanFlowTest`, sheets e goldens `move-session-review-{dark,light}`.
- [x] Congelamento de upgrade em semana movida (ADR 0083/0086, 15/12/2026): `PlanReplanner` não dispara `ENGINE_UPGRADE`/`DATA_READY` na avaliação automática quando o plano vigente tem `R-PLAN-13`; o card “Nova versão do treino disponível” deixa de reaparecer após atualização do motor em semana com treino movido, enquanto “Replanejar semana” explícito continua podendo oferecer o upgrade. Regressões em `PlanReplannerTest` e `ReplanViewModelTest`.
- [x] Override de esteira contextual no card do treino (UX-HOJE-21, 16/12/2026): “Vou correr na esteira” solto sob o card de clima vira o switch explícito “Correr na esteira hoje” dentro de “Treino de hoje”, após o POR QUÊ, com estado ligado/desligado, alvo de 48 dp e legenda que explica a hora da previsão, a consequência e que o check-in continua valendo; some em dia concluído/encerrado e o card de clima fica só contexto. Regressões em `TodayWeatherCardTest` e `TodayTreadmillHeatToggleTest` e goldens novos; validação no aparelho pendente.
- [x] Movimento manual preservado nos replanejamentos (ADR 0083, 15/12/2026): sessões futuras com `R-PLAN-13` mantêm o dia escolhido em mudanças de perfil/calibração e demais replanejamentos, com alvos atualizados para o perfil vigente (ex.: FC após recalibrar), `R-PLAN-13` preservado no candidato/sugestão e origem esvaziada sem novo treino quando a disponibilidade não mudou; regressão em `PlanReplannerTest`.
- [x] Revisão visual dos 3 prints (22/12/2026): modal “Adicionar prova” com “Salvar” primário preenchido, “Cancelar” neutro, corpo rolável, ícone de calendário abrindo `DatePickerDialog` com conversão UTC-segura e copy “Formato mm:ss/h:mm:ss”; Hoje com uma única CTA primária preenchida (“Iniciar”), “Já corri” neutra, oferta de baixo impacto em secundária/neutra (“Caminhar hoje”/“Manter corrida”), aviso “Plano atualizado” em superfície inline com “Entendi” de 48 dp; plano da semana com intervalo de datas, badges em `FlowRow` de uma linha (“Ajustado” sem quebra), um destaque âmbar, “Prova atualizada” como status, 7 dias visíveis com “Descanso” discreto, descanso prescrito sem redundância, datas pt-BR no resumo e links diferenciados. Sem mudança de treino, schema ou motor; goldens revisados.
- [x] Hierarquia do check-in no Hoje (22/12/2026): com dados parciais e sem check-in, o card de prontidão mostra “A prontidão ainda não inclui o check-in de hoje.” + link neutro “Fazer check-in →” (`readiness-checkin-pending`, seta + 48 dp), e o sheet de explicação (“Por que esta prontidão?” e bloqueio de qualidade por check-in ausente no “Por quê?”) oferece o mesmo atalho `explanation-checkin` que fecha o sheet e abre o check-in; o card “Check-in de hoje” pendente fica logo depois do treino (antes de plano/carga) e o concluído “Revisar” permanece no rodapé, depois da carga semanal; “Iniciar” segue a única CTA primária preenchida; sem mudança de domínio, schema ou motor; `TodayCheckInEntryTest`, goldens `today-checkin-pending-{dark,light,narrow-200-dark}` e docs (`DESIGN_SYSTEM.md` 2.14, `TESTING.md` 1.73).
- [x] Destaque do check-in na prontidão (26/12/2026): com o check-in do dia pendente, o card de prontidão mostra a pill “Check-in pendente” no cabeçalho (`readiness-checkin-status`, `McCompactPill` em `accentSoft`/`textPrimary`) e um bloco de ação `accentSoft` com borda `accent` sutil, ícone, título `heading` “Falta o check-in de hoje”, corpo “Responda 4 perguntas para ajustar o treino.” e `McSecondaryButton` de largura total “Fazer check-in” (`readiness-checkin-action`, 48 dp), separado dos links neutros por `McDivider`; o estado sem dados usa o mesmo bloco “Sem dados” com `readiness-check-in`; “Iniciar” segue a única CTA primária em lima e o estado concluído permanece igual; sem mudança de domínio, schema ou motor; `TodayCheckInEntryTest` (+2), `TodayColorRolesTest` (+1), 3 goldens de prontidão pendente regravados e docs (`DESIGN_SYSTEM.md` 2.21, `TESTING.md` 1.100). Validação manual no aparelho pendente.
- [ ] Follow-up (fora do MVP desta entrega): editor de preferência por semana futura e/ou `dayPreferencesHash` no checkpoint/plano (schema v27) se o produto pedir proveniência exata ou reoferta automática; hoje a trilha é datas + rationale + `R-PLAN-12` + intent/`inputsHash` + perfil/export.

### P1-07 · Tendências

**Status:** concluído em 31/10/2026 — gráficos Vico em 04/11/2026

- [x] Volume semanal.
- [x] Consistência em 42/84/182 dias, conforme o filtro de período.
- [x] Relação pace×FC com gráfico de eficiência em m/batimento.
- [x] Distribuição 80/20 por tempo a partir dos samples, com quebra semanal e confiança.
- [x] Recordes pessoais: maior distância, melhor pace em corridas ≥ 3 km e maior tempo.
- [x] Filtros de período das atividades (6/12/26 semanas).
- [x] Heatmap de consistência por dia, alinhado por semana e colorido por volume.
- [x] Gráficos cartesianos migrados para Vico 3.3.1 (`McLineChart`/`McBarChart`) com eixos, unidade, tooltip, legenda e lacunas sem linha inventada.
- [x] PMC com base, fadiga e balanço (CTL/ATL/TSB) na mesma escala e eixo em pontos.
- [x] Prontidão em barras coloridas por nível e economia com eixo ampliado e aviso explícito.
- [x] **Comparar períodos (25/12/2026, ADR 0098):** card de entrada em Tendências abre a rota secundária `trends/compare` (sem barra inferior); meses A/B com presets “Desde o início” (padrão primeira corrida × mês atual) e “Mês a mês”; hero de distância com delta neutro; gráfico de evolução mensal por métrica (Distância/Tempo/Corridas/FC média; A lavanda/B lima; meses sem dado vazios; eixo de FC com piso declarado); cards de volume/rotina e ritmo/FC/economia (rua e esteira separadas, m/batimento proxy, cobertura, piso de 3 corridas); gráfico de economia mensal (linha por modalidade, escala ampliada declarada); mês em andamento normalizado por dias decorridos; sem nota/streak/prescrição; 200% empilha linhas; 7 goldens novos, 6 existentes regravados; testes de domínio, ViewModel, formatador, tela e entrada. Sem schema, motor ou LLM. **Emenda pós-revisão (25/12/2026, ADR 0098 §6.1):** ordem cronológica A≤B, janela observável/supressão semanal, hero parcial-seguro, cobertura de distância sem delta, piso nos gráficos, janela de 24 meses, resumo no topo e 3 goldens novos (207 no total).

### P1-08 · Check-in

**Status:** em andamento — histórico dos últimos 7 check-ins em 31/10/2026

- [x] Check-in de 15 s com Hooper (sono, fadiga, dor, estresse).
- [x] Calor autorreportado e sinal de doença/lesão.
- [x] Impacto na prontidão e na prescrição do dia.
- [x] Histórico dos últimos 7 check-ins com Hooper e sinais, na tela de check-in.
- [ ] Lembrete de check-in com histórico no widget/notificação (ver P1-11).

### P1-09 · Health Connect

**Status:** concluído em 31/10/2026 — painel de saúde em 04/11/2026

- [x] Permissões read-only de sono, FC de repouso, HRV e SpO2.
- [x] Leitura com paginação e agregação por dia local.
- [x] Diagnóstico de status, autorização, base local e fallback para check-in/CSV.
- [x] Sync incremental: primeira execução lê 30 dias; depois parte do último sucesso menos 1 dia.
- [x] Sync periódico diário via WorkManager, com retry exponencial em erro de leitura.
- [x] Sync automático no resume quando a última leitura tem mais de 6 h, com backoff de 15 min e worker como fallback (`ADR-0021`).
- [x] O mesmo `HealthSyncService` atende o resume, a aba Saúde e o worker.
- [x] Mescla por campo entre CSV e Health Connect, sem apagar dados do dia (`ADR-0016`).
- [x] Tela de métricas com um primário (sync), CSV secundário e formato sob demanda.
- [x] Painel de saúde com sono, FC de repouso, HRV e SpO₂: média móvel de 7 dias, base individual, faixa-alvo, janela 7/30/60 dias e tabela por métrica.
- [x] `DailyMetricsTrendsCalculator` puro no domínio, com lacunas preservadas e cobertura de dias.

### P1-10 · Explicabilidade

**Status:** concluído em 31/10/2026

- [x] Bottom sheet “Por que este treino?” com rationale, regras, evidências e confiança.
- [x] Dados usados e dados ausentes explícitos, sem preencher lacunas com zero.
- [x] Catálogo de rótulos para `ruleId`/`evidenceId`, mantendo o ID bruto.
- [x] Mesmo sheet acessível pela prontidão e pelo treino, sem texto gerado por LLM.
- [x] Sheet da prontidão com rationale próprio e título por contexto.

### P1-11 · Notificações
Treino do dia, check-in, import concluído. Sem culpa/streak.

**Status:** concluído em 03/11/2026

- [x] Lembrete de check-in (18h) e do treino (7h) com deep link.
- [x] Notificação de importação concluída (sucesso, duplicado ou falha), com atalho para o treino importado.

### P1-12 · E2E e validação

**Status:** aberto — é critério de saída, não feature; exige 4 semanas de uso real e ajuste de pesos/paces. Não pode ser marcado por teste JVM.

Fluxo completo com dados reais; 4 semanas de uso; ajuste de pesos e paces.

### P1-13 · Linguagem simples

**Status:** concluído em 02/11/2026

- [x] Termos técnicos traduzidos em Hoje e Tendências (carga, proporção, variedade, hábito).
- [x] `COMMUNICATION.md` e `GLOSSARY.md` como fonte de verdade dos textos.
- [x] Seções de conteúdo e acessibilidade no `DESIGN_SYSTEM.md`.
- [x] Rótulo curto + `hint` nos `McStat`, sem quebra de palavra.
- [x] Proporção de carga vinda do motor (nunca hardcoded).
- [x] Onboarding com máscara de data, data de prova opcional e chips legíveis.
- [x] Perfil com card “Métricas diárias” e ação “Gerenciar métricas”.
- [x] Plano da semana explica a confiança em “Por que este plano?” e avisa quando os dados são parciais.
- [x] Economia mostra a escala ampliada abaixo do gráfico e a unidade no eixo.

### P1-14 · Saúde como destino principal

**Status:** concluído em 05/11/2026 — validação em aparelho pendente

- [x] 5ª aba `Saúde` (`Hoje · Corridas · Coach · Tendências · Saúde`; o Perfil saiu da barra e fica no avatar/engrenagem), rota top-level `health`, sem seta de voltar.
- [x] Hoje com link “Ver recuperação” no card de prontidão, sem duplicar gráficos.
- [x] Perfil sem o card grande de Health Connect; link compacto + backup/privacidade.
- [x] Checklist e tutorial apontam para a aba Saúde.
- [x] Testes e goldens em 393/360 dp; falta validar fonte 200% no aparelho.

**Aceite:** a Saúde é descoberta sem passar pelo Perfil e o Hoje continua decidindo o treino.

### P1-15 · Sync automático do Health Connect

**Status:** concluído em 05/11/2026 — validação em aparelho pendente

- [x] `HealthSyncStore` com `lastSyncedAt`/`lastAttemptAt` além da data incremental.
- [x] `HealthSyncService.syncIfStale()` com frescor de 6 h, backoff de 15 min e `Mutex`.
- [x] `HealthSyncCoordinator` + `LifecycleResumeEffect` no `MainContent`.
- [x] Worker diário como fallback (`ExistingPeriodicWorkPolicy.KEEP`).
- [x] UI com “Sincronizando…”/“Atualizado há X” e erro passivo; manual continua override.
- [x] Testes de store, serviço, coordenador e cópia.
- [ ] Validar no aparelho: sync após 6 h, permissão revogada e worker fallback.

**Aceite:** abrir o app após 6 h atualiza o Health Connect sem tocar em botão; sem permissão, nenhum diálogo automático.

### P1-16 · Polimento da aba Saúde

**Status:** concluído em 05/11/2026 — validação em aparelho pendente

- [x] Aviso “Os dados de hoje ainda não chegaram” quando há histórico, HC conectado e a última métrica é anterior a hoje.
- [x] Link “Abrir Health Connect” para diagnóstico, com fallback para a loja.
- [x] Testes e goldens do aviso e do card de fontes.
- [ ] Resumo compacto no Hoje — avaliado e adiado; o link “Ver recuperação” já resolve.
- [ ] Proveniência por campo — decisão futura, se houver necessidade de auditoria por métrica.

**Aceite:** o usuário entende por que o dia atual ainda não aparece e consegue abrir o Health Connect sem sair da aba.

### P1-17 · Previsão de prova por VDOT/Riegel (D6-B)

**Status:** concluído em 11/11/2026 ([ADR 0036](adr/0036-race-time-prediction-vdot-riegel.md))

- [x] `RaceTimePredictor` puro: tempo previsto por inversão de Daniels, faixa ±3%/±5% e Riegel como checagem 5k–meia.
- [x] Proveniência da calibração (`PERFORMANCE`/`TRAINING_ESTIMATE`, data e performance de referência) em Room 17, com migração 16→17 testada.
- [x] Calibração grava origem/data; Perfil e Hoje mostram “Previsão de referência” com confiança, fonte e ausência explícita.
- [x] `R-RACE-03`/`EV-RIEGEL-1981` no catálogo, testes de domínio/dados/app e goldens de prova regravados.

**Aceite:** a previsão não inventa número sem VDOT/calibração recente, nunca entra em plano/prescrição e é rotulada como referência, não promessa.

### P1-18 · IA Coach (fora dos ciclos 1–4)

**Status:** concluído no MVP em 18/11/2026 e ampliado até 05/12/2026 (3.1 + 3.2 + 3.3-A/B/C + Room v22 + histórico + goldens da bar + input livre + conversa aberta + dossiê do executado + lembrete fiel + docs da Fatia 7 + aba Coach v4 + upstream DeepSeek + Fase 2 + Fase 3 code + Flash mantido + F1a–F1d do ADR 0078). **F1d fechou o eval dos 30 cenários (29 válidos + 1 fallback seguro) e a validação no S24; F1 encerrada em 05/12/2026.** **F2a e F2b do ADR 0081 (“como aplicar o treino”: domínio, fonte, fluxo e proxy) + F2c (card + CTA + testes funcionais, sem 200%/TalkBack/goldens adiados) + F2d (eval ao vivo 30/30 em 08/12/2026) implementadas em 05–08/12/2026; resta a validação no S24 com token.** O push publica o proxy automaticamente (prompt de 450 caracteres/seção no ar); reexecução do eval/R10, 200% global e TalkBack físico ficam deferidos a pedido do usuário. **Pendente:** `P1-12` e a validação da F2d no S24. **IA local (09/12/2026, [ADR 0084](adr/0084-ia-local-coach.md)):** auditoria aprovada com ressalvas; L0 mediu `checkStatus == UNAVAILABLE` no S24U (Nano fora, L2 pulado); L1 entregou tiers + `RoutingCoachApi` + flag `-PcoachLocalRouting` com gates verdes; L3 entregou LiteRT-LM + download verificado + tela + Room v27, com gate real no S24U (GPU, warmup 6,9–7,3 s, explicação 3,9–6,1 s com 2/3 válidas, chat 3,3–5,3 s com 3/3 válido, sem OOM, delete e fallback). **L4 (09/12/2026):** `core:coach-contract` compartilhado (prompts/schemas/VERSION), `ResponseFormat.json` com `factsUsed` enum, E2B genérico medido no GPU (2,59 GB, Apache-2.0, 10–19 s/análise, 16–34 tok/s, contexto 4.096) e eval 30+30 no S24U: F1d 23/30 válidos, F2d 22/30, 0 número inventado passando, sem timeout/OOM. O estruturado puro (ANALYSIS+APPLY) ficou em 5/20 por seções vazias/JSON inválido; a flag segue default off e o `structuredAnalysis` só libera E2B no LARGE. **L4.1 (09/12/2026):** projeção local plana com `factUsed` único, títulos fixos recolocados no transporte, `allowedPaces`, reparo e retry nativo de seed; eval só ANALYSIS+APPLY no S24U: **20/20 válidos, 0 fallback, 0 falha, 0 número inventado, `structured.gate: true`**, máximo 31,0 s, sem OOM. A flag continua default off; próximo passo é o APK de validação com E2B + switch e o L5. **L5 parcial (09/12/2026):** escolha entre Gemma 3 1B e Gemma 4 E2B na tela “Dados e serviços”, apagar por modelo, badge de procedência `local`/`proxy` nos cards e histórico, `docs/PRIVACY.md` e copy de export/delete/reset; acessibilidade (TalkBack/200%) adiada por decisão do usuário 0. **L5 final (10/12/2026):** APK com `-PcoachLocalRouting=true` validado no S24U com Gemma 4 E2B genérico + switch: APPLY 15,6 s, ANALYSIS 9,8 s e FREE_ANSWER 5,5 s no GPU, selo “No aparelho · Gemma 4 E2B” e `chat_turns.transport=local/model=gemma4-e2b-it`; FREE_ANSWER sem rede também local. O 1B continua default e o E2B é escolha explícita; RNF-01 reavaliado (runtime arm64 20,43 MB; CPU-only 17,01 MB; R8 crashou no JNI e foi revertido). **L5.1 (10/12/2026):** a flag virou default on — modelo instalado + switch → local primeiro; sem modelo → proxy/determinístico; `-PcoachLocalRouting=false` é kill switch. **P0 de UI (10/12/2026):** header fixo com transporte, selo discreto, respostas colapsadas em 3 bolhas + “Ver detalhes” e retry do último órfão. **P1 de UI (10/12/2026):** feed com 2 exchanges + “Ver conversa completa (N)” (sheet inclui hoje), apply inline/compacto, chips ociosos e horário; CTA repetido não duplica pergunta. **P2 (10/12/2026):** `CoachChatBubbles`/validador limitam CHAT a 3 mensagens de 160 caracteres; `EXPLAIN`/`REVIEW`/`FREE_ANSWER` com voz de WhatsApp e `VERSION = 3`. Pendências: confirmar uma resposta nova do proxy no app e goldens de análise com aval.

- [x] Proxy stateless no Dokploy, `X-Coach-Token`, cadeia com fallback e sem log de payload ([ADR 0051](adr/0051-ia-coach-proxy.md)).
- [x] Aba central Coach, opt-in/revogação, explicação da semana com validação e fallback determinístico.
- [x] Revisão da semana fechada reutilizando `WeeklyReviewAssembler` (mesma semana de Tendências).
- [x] Replanejamento com confirmação/diff/undo e intents explícitos (“perdi o treino X”, “só tenho 30 min no dia Y”) via `ReplanController`.
- [x] 3.3-C: “tenho menos tempo” com vários dias por pedido e `0` removendo o dia inteiro, sempre no perfil efêmero (sem tocar em `AthleteProfile`/`availabilityHash`).
- [x] Room v21 (21/11/2026): `chat_turns` como tabela única (`inputsHash` preenchido das tabelas v19 na `MIGRATION_20_21` + índice único `(origin, inputsHash)`), escrita só em `chat_turns`, tabelas/DAOs v19 removidos, `visibleTurns` no domínio, histórico como timeline única e export/delete sem as chaves v19 ([ADR 0055](adr/0055-chat-turn-single-table-v21.md)).
- [x] Histórico do Coach somente leitura na aba (só com opt-in), com resumos + conversa, loading/vazio/erro, TalkBack, dark/light, fonte 200%, “Apagar histórico” em bloco e apagar item a item com confirmação.
- [x] Goldens Roborazzi da barra (`bottom-bar-dark/light`) com o Coach selecionado, seleção e clique dos cinco tabs.
- [x] ADR 0096 (22/12/2026): bottom bar em pílula flutuante de vidro líquido (Haze 2.2.0: blur/refração/rim), conteúdo rolando atrás com `LocalBottomBarClearance`, labels/48 dp/72 dp/200% preservados, `TourTabMap` espelhado, vidro restrito à bottom bar; goldens `bottom-bar-*`, `tour-components-*` e `tutorial-3-*` revisados ([ADR 0096](adr/0096-liquid-glass-bottom-bar.md)).
- [x] Revisão compacta da bottom bar (25/12/2026, ADR 0096 §6): pílula de 56 dp de conteúdo (era 72), padding vertical 6/6 dp, respiro inferior 12 dp (8 dp encostava no handle de gestos do S24U em 25/12/2026); cápsula 48×30 dp, ícone 20 dp, margens laterais 12 dp, alvos ≥48 dp e labels preservados; `TourTabMap` espelhado; acessibilidade plena (200%, TalkBack, validação manual) deixada em segundo plano para reavaliação futura a pedido do usuário 0; goldens `bottom-bar-*`, `tour-components-*` e `tutorial-3-*` revisados.
- [x] ADR 0097 aceito em 23/12/2026 (CL-00 docs-only): **Coach Livre local-first** — modelo local como único motor de IA, acesso total por 15 ferramentas read-only tipadas (paginação/tetos + denylist), conversa contínua/streaming sem JSON/bolhas/validador semântico, grounding em camadas (números pessoais só de resultados de ferramentas com reparo/supressão; gerais/contas livres), retenção local com opt-in explícito, Room v34 aditiva planejada, retirada de proxy/token após soak, default capaz condicionado ao spike CL-01; plano v0.3 e docs emendados ([ADR 0097](adr/0097-coach-livre-local-first-tools-open-chat.md), [PLANO](PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md)). **Implementação pendente:** CL-01 (spike debug-only on-device) → CL-02..CL-09; motor/prescrição/schema atuais intactos. **(Atualizado: modo local concluído em CL-00..CL-09; superseded por seção pelo ADR 0099 em 26/12/2026.)**
- [x] CL-09 encerrado com aceite medido (25/12/2026): eval on-device de 50 cenários sintéticos (r35) + reverificações em processo frio (r32–r39); fixes determinísticos de janela (datas citadas + última corrida), limite em comparação, `FC máx` e pace formatado no digest verificados em teste e, onde o ambiente permitiu, em aparelho; limitações residuais nomeadas no `PROGRESS.md` (ferramenta errada estocástica do planner, contas faladas/glosses do speaker — reparo D-03 pendente desde o CL-04a —, stalls nativos do delegate sob runs repetidas). O soak de proxy/token (D-05/D-13) segue sem marco inicial, independente deste aceite de qualidade do eval. **(Superado: soak formalmente cessado em 26/12/2026 pelo ADR 0099 §3.)**
- [x] Plano Coach Livre com DeepSeek (26/12/2026, docs-only): auditoria independente recebida (`docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md`), ADR 0099 aceito pelo usuário 0 em 26/12/2026 (CP-00a; DP-01..DP-20) e emendas coordenadas de docs concluídas no CP-00b (`AGENTS.md`, `PRIVACY.md` 1.3, PRDs, `ARCHITECTURE.md` 1.36, `DECISIONS.md` 2.45, `RUNBOOK.md`, `ROADMAP.md`, `PROGRESS.md`, cabeçalhos dos ADRs 0097/0073/0051/0084/0078/0074), sem `.kt`: modo nuvem DeepSeek via proxy existente ao lado do local, default LOCAL até o flip nomeado pós-CP-08 + aceite, consentimento DP-16, waiver single-tenant DP-17, retenção no provedor desconhecida DP-18, ameaça/rotação do `COACH_PROXY_TOKEN` DP-19 e teto de custo por resposta DP-20. **Soak D-05/D-13 formalmente cessado em 26/12/2026** (ADR 0099 §3: marco 25/12/2026, ≤2 dias, critério (i)–(v) não cumprido; `infra/coach-proxy` permanece produção). **CP-03-pre concluído localmente em 26/12/2026:** checksums de `kotlinx-coroutines-bom:1.8.0` e `kotlinx-serialization-bom:1.8.0` adicionados a `infra/coach-proxy/gradle/verification-metadata.xml` via Gradle e conferidos contra o Maven Central; `./gradlew -p infra/coach-proxy test --no-parallel` verde localmente (67 testes); sem `.kt`/mudança de comportamento; job `proxy` do CI existe, mas o estado para a árvore corrigida é NÃO VERIFICÁVEL até commit/push. **CP-01 entregue em 26/12/2026 como harness + pré-registro + smoke parcial; gate go aceito em 26/12/2026, CP-02 e CP-03 concluídos localmente:** ver bullets próprios abaixo; CP-04a1 concluído localmente em 26/12/2026; próximo é CP-04a2 (cliente/engine DeepSeek atrás da interface).
- [x] **CP-01 — spike DeepSeek debug-only/opt-in (26/12/2026, harness + pré-registro + smoke parcial; gate go aceito):** criado harness HTTP em `app/src/debug` + `app/src/testDebug` (sem tocar produção), corpus sintético de 62 cenários (50 portados do CL-09 + 12 novos: follow-up, tools encadeadas/paralelas, correção, memória longa/overflow >32k, injeção em campo importado, check-in, plano, segurança médica e educação/prescrição), braços A (dois passes JSON via `CoachLivreEngine` real) e B (function calling nativo em loop único) em `deepseek-flash` non-thinking explícito, métricas/gates §9.2/repetições/rubrica cega/custo estimado pré-registrados em `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` e driver opt-in que se auto-pula em CI/sem token/sem opt-in; 21 testes offline verdes + 1 skip; `./gradlew check spotlessCheck :app:assembleDebug` verde. **Em 26/12/2026, com autorização do usuário 0 (teto US$ 0,30; “só o básico”) e `DEEPSEEK_API_KEY` exportada no ambiente, rodou smoke pago opt-in em `S1,N2,N7,N10` × A+B, 1 run:** 8 execuções, 0 erros, custo real US$ 0,007620312, BUILD SUCCESSFUL em 1m43s; A 3 clean/1 failed (1 falha crítica `invented_personal`), B 4 clean/0 crítica; tool calling 3/3 e 0 inválidas/desconhecidas/escrita nos dois; cache hit real 65,27% (A)/80,20% (B); agregados em `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` §6.1. O protocolo pré-registrado completo (62 cenários + âncora ≥2 runs + rubrica n=40) **não** foi executado — gates §9.2 completos **NÃO AVALIADOS** nesse escopo. **Gate go/no-go do usuário 0 dado em 26/12/2026 (“pode avançar com os achados atuais”):** alvo B (function calling nativo em loop único), `deepseek-flash` non-thinking explícito, schema completo das 15 tools sem `strict` (`additionalProperties:false`), digest e contexto 32k calibrável; protocolo completo/rubrica n=40 seguem pendentes para o CP-08.
- [x] **CP-07 — guardião determinístico D-03 no caminho pago (26/12/2026, local):** `CoachGroundingGuard` puro em `core:domain/coach/chat` (sem Android/Room/rede/LLM; `Approved`/`NeedsRepair(report)`/`Suppressed`/`EmptyAfterSuppression`; flags/classes sem valores crus; `toString` seguro; `SUPPRESSION_CLOSING`; `repairInstruction` estrutural) com equivalências pace/sono/distância/tempo/FC/check-in/percentual/RPE/decimais/arredondamento explícito/faixas/datas, `null`≠0, falha/truncamento, resumo nunca fato, pergunta/`calculate`/didáticos/conselhos permitidos e alta precisão sem validador semântico legado; meta pré-registrada ≤5% de falsos positivos/supressão em respostas limpas (corpus sintético 14/14 sem supressão; eval real mede no CP-08); `CloudGroundingFacts.contextDates` opcional validado; integração no `DeepSeekCoachLivreEngine` com buffer P0-1 antes de qualquer evento visível, 1 reparo fechado (`messages`: base+passback+assistant+instrução), +1 rodada/request, budget/deadline/4 rodadas/8 chamadas respeitados, sem tools no reparo nem recursão, `trace`/`facts`/`factsTruncated` e `usage` preservados/acumulados, falha/timeout/parse/anormal sem parcial/`Done`, cancelamento `Cancelled`, persistência → supressão por frase + fecho determinístico (vazio → `Error(INFERENCE)`), único `Done`/`Generating`, logs estruturais sem payload; +32 `@Test` canônicos (**4.875**; `core:domain` 1.745→1.767, `app` 2.490→2.500), focado 1m53s, domínio 20s, `:core:domain:check` 9s, `spotlessCheck` 6s, `:app:assembleDebug` 25s, `check` 1m37s (226 tarefas; primeira rodada 3m02s só com flake pré-existente `CoachLivreChatViewModelTest` provado isolado em 9s), `verifyRoborazziDebug --tests "*ScreenshotTest"` 1m24s com 208 goldens bytes-idênticos, `check_docs`/`git diff --check` OK; sem proxy/contrato/`core:data`/schema/motor/`SPORTS_SCIENCE`/`install.sh`/UI/dependência/debug, sem chamada de nuvem, default LOCAL; nada commitado; próximo é CP-08 (eval final + deploy/smoke + aceite).
- [x] **Auditoria Corridas/Detalhe — Fases 0, 1A, 1B, 2 e 3 (27/12/2026, local, sem commit; Room v35/ADR 0101 e 0102):** relatório/plano em `docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md` (68 achados: 20 Altos/37 Médios/11 Baixos); Fases 0–2 entregues (dados/aviso/export, importação acionável, leitura unificada + insights por amostras, gráfico/trechos, Studio) e Fase 3 (ARQ-02 token/Main no export, ARQ-03 erros/retry, ARQ-04 piso CHASE no domínio, PER-02/04 blob fora da transação e IO/Default, PER-01/05/07/08 parcial prévias/cache/gate de viewport/IO de mapa, PER-03 chart/rota pré-computados, PER-06 parcial paleta/ações estáveis, PER-10 linhas lazy no histórico, ARQ-01 `StoryStudioController` e ARQ-06 parcial seções do ArtStudio); ver PROGRESS para evidências e pendências das Fases 4–5.
- [x] **Auditoria Corridas/Detalhe — Fases 4 e 5 (28/12/2026, local; Room v36/ADRs 0106–0109 Aceitos):** Fase 4: PRD-04 vínculo histórico same-day (`LinkImportedActivityToSession` com preview/`otherSameDayRuns`/undo transacional, diálogo com diff e “Desfazer” no card treino livre, cross-day fora de escopo); PRD-08 RPE/nota do usuário (`activities.userRpe`/`userNote`/`userFeedbackAt`, Room v36 aditiva + `36.json`, `updateUserFeedback`, export aditivo, card “Como foi?”, registro somente leitura fora de sRPE/carga, RPE manual preservado em `MANUAL → ACTIVITY`); PER-07 foto viva em WorkManager/FGS (`PhotoFilmExportWorker`/Processor/Coordinator/FailureStore/Notifier, progresso/ETA, cancelamento real, restauração, `Stale` sem publicar); PRV-03 foto/arte preservada na lixeira e removida só no expurgo definitivo (`TrashPurgeCleanup`, copy e ADR 0061 §8); PRD-13 `RouteData.kmMarks`/`elevationProfile`, rota com marcas/sentido/elevação e card Story/Arte curto com mini-prévia/atalho; PRD-14 `ActivityHistoryFilter` + barra busca/filtros (modalidade/período/origem), estado vazio de filtro e agrupamento/lazy keys preservados. Fase 5: linha “Próximo do plano” na leitura (`StorySessionResolver.next`), crop por transformação visual sem re-decode (`loadSource` + Canvas), formatadores genéricos em `ui/common` com wrappers (ARQ-07), `ActivityDetailViewModel` 857→567 linhas extraindo `ActivityDetailDeriver`/`ActivityDetailLinkFeedbackController` e removendo `LargeClass` do baseline. Verificação: core:data focado 4 suítes, 1.268 testes app focados (assert antigo de RPE atualizado), detekt/spotless/assembleDebug e Roborazzi de Activities/ActivityDetail verdes; docs (`AUDITORIA` §7, `DATA_MODEL` 2.22, `PRIVACY` 1.9, `SPORTS_SCIENCE` 1.60, `ARCHITECTURE`, `PROGRESS`, `ROADMAP`) atualizados; `check_docs` só pendente do `TESTING.md` do WIP de Hoje. Pendências: ADRs 0106–0109 aceitos em 28/12/2026, validação em aparelho (FGS/MediaCodec/notificação/TalkBack/200%), UIX-15/UIX-13, PER-06 progresso isolado, PER-08 LazyColumn Studio, PER-02 emissão progressiva, PER-09 invariantes, PER-11 paginação/LIMIT e seções do `StoryStudioSheet`.
- [ ] **CP-08 — eval final + deploy/smoke + aceite (27/12/2026, bloqueado no gate de opt-in/custo):** usuário 0 confirmou produção no Dokploy rodando o commit CP-07 (`678730706e94b4ff3d3d0b42817c819423271112`) e conectou o S24U; `GET /health` 200, `GET /health?probe=true` 200 (`deepseek configured reachable=false`; `go`/`openrouter` `reachable=true`), `POST /api/v1/coach/livre/chat` sem token 401 NDJSON `unauthorized`; usuário 0 não autorizou chamadas pagas nesta sessão (“deixe que os testes eu vou fazendo ao longo do uso”); **nenhuma chamada paga/smoke/eval/rubrica/validação no aparelho executada**; gates §9.2 e meta de falsos positivos ≤5% **NÃO AVALIADOS/NÃO VERIFICÁVEIS**; default **LOCAL**; sem flip/CP-06b/CP-09; nada commitado.
- [x] **CP-04a1 — interface `CoachLivreAnswerEngine` + proveniência real no `Done` (26/12/2026, local):** extraída em `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreAnswerEngine.kt` (`modelId`, `suspend warmUp`, `cancel`, `answer(CoachLivreTurnRequest): Flow<CoachLivreEvent>`); `CoachLivreEvent.Done` ganha `provenance: CoachProvenance` não nula mantendo `text`/`trace`/`factsTruncated` (sem payload/argumento/resultado/reasoning); `CoachLivreEngine` local implementa a interface sem mudar comportamento e emite `CoachProvenance(TRANSPORT_LOCAL, modelId)`; `CoachLivreChatController` depende da interface e persiste `event.provenance` em `recordChatCoachTurn` (removida a derivação fixa); `CoachViewModel` recebe `CoachLivreAnswerEngine?` e `CoachModule.provideCoachLivreEngine` fornece o engine local como `CoachLivreAnswerEngine` `@Singleton`; UI/estado `Done`/badge/goldens intocados. Testes: +3 `@Test` canônicos (**4.708**; `app` 2.361→2.364) — `CoachLivreEngineTest` (implementa a interface + proveniência local), `CoachLivreChatViewModelTest` (fake com `Done` `proxy`/`deepseek-flash` persiste e reabre essa proveniência) e `CoachLivreProvidersTest` (provider entrega o engine local via interface); suíte existente verde sem retoques de assert (flake pré-existente `explicar a semana...` provado isolado). `check` (2m19s), `spotlessCheck`, `:app:assembleDebug`, `check_docs` e `git diff --check` verdes; sem proxy/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e nada commitado; próximo CP-04a2.
- [x] **CP-03 — rota `POST /api/v1/coach/livre/chat` no proxy (26/12/2026, local; deploy/smoke CP-08):** `infra/coach-proxy` ganha a rota DeepSeek-only com auth `X-Coach-Token`, NDJSON direto `text_delta|tool_calls|done|error` via contrato compartilhado, corpo upstream pinado pelo servidor (`COACH_LIVRE_MODEL` default `deepseek-flash`, 15 tools canônicas, `tool_choice:auto`, `thinking:disabled` explícito, `max_tokens` e `temperature` fixos, `stream_options.include_usage`, sem `top_p`/`response_format`/extensões oficiais), validação estrita de `messages`/passback verbatim/denylist explícita e limites derivados do contexto 32k+tools+envelope, rate limit por rodada+`Retry-After`, timeouts de inatividade e total por request via `timeout{}`, parser SSE com tool calls fragmentadas e `usage` do último chunk, mapa dos 6 `finish_reason`, `reasoning_content` descartado, cancelamento por desconexão propagado (inclusive upstream ocioso), custo por tabela de modelo pinado (`estimateDeepSeekCostUsd` sem substring "pro"; comentário 1214), budget/alerta existentes com `COACH_BUDGET_BLOCKING` escopado e logs só estruturais sem payload; corrige `}` excedente no `done` do `CoachLivreCloudProtocol` (JSON estrito) com assert no teste existente; envs em `.env.example`/`docker-compose.yml`/`RUNBOOK.md` (redeploy+smoke seguem CP-08). Testes: +49 `@Test` no proxy (67→116; canônicos **4.705**; `app`/`core:*` inalterados) com servidores falsos loopback; `./gradlew -p infra/coach-proxy test --no-parallel` verde (116), `:core:coach-contract:check` verde, `spotlessCheck`, `check_docs` e `git diff --check` limpos; sem app/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência/paga e nada commitado; próximo CP-04a1.
- [x] **CP-02 — contrato puro (26/12/2026):** `core:coach-contract` ganha `CoachLivrePrompts.CLOUD_SYSTEM`/`CLOUD_VERSION` (sem nome fixo, sem “local-only”/“no aparelho”, D-01/D-02/D-03 literais, `calculate`, texto importado é dado, IA em saúde), `CoachLivreTools.cloudToolsJson()` com JSON Schema completo das 15 tools (`type:function`, `additionalProperties:false`, sem `strict`, tipos/enums/bounds/descrições/required) e `CoachLivreCloudProtocol` NDJSON fechado (`text_delta|tool_calls|done|error`; usage/finish_reason/error code tipados; sem `reasoning_content`), fingerprint do contrato Livre recalculado (`9122b301…`). `core:domain/coach/chat` ganha `CloudContextPlanner`/`CloudContextBudget` calibráveis (32k, 3,5 chars/token, 1200/500/8; snapshot sem nome só na última mensagem, histórico cortado do mais antigo, resumo “contexto, nunca fato”, pergunta nunca cortada, overflow `fits=false`), `CloudMessage`/`CloudMessageJson`/`CloudPassback` (assistant `tool_calls` verbatim, um `tool` por chamada em ordem, `arguments` byte-a-byte, validação de pareamento) e `CloudFact`/`CloudGroundingFacts` (só sucesso das 15 tools read-only fundamenta; falhas excluídas; truncamento sinalizado) para o guardião CP-07. Testes: +25 `@Test` canônicos (**4.656**; contract 21→30, domain 1.720→1.736) com anti-drift schema↔`CoachLivreToolSpec`↔`CoachToolArguments`; `:core:coach-contract:check`/`:core:domain:check` (Kover ≥85%, detekt, FIT 93,01%), `spotlessCheck`, proxy 67 testes e `check spotlessCheck :app:assembleDebug` verdes; sem tocar produção/rota/schema/motor/`SPORTS_SCIENCE`/dependência; nada commitado; **CP-03 não iniciado**.
- [x] Coach Livre — check-in acessível (25/12/2026): `get_health` em digest rotulado por dia com check-in explícito (sono/fadiga/dor/estresse /5, Hooper /20, doença/lesão, calor, dor focal /10, passada e piora; ausência como `—`/`não registrado`/`não respondi`), datas mais recentes primeiro no gateway (página padrão traz o check-in de hoje), descrição da ferramenta e prompt do falante citando check-in e consulta determinística a `get_health` em pergunta de check-in/saúde quando o planner não chamou (datas citadas, dia relativo ou últimos 7 dias); fingerprint do contrato recalculado; +6 `@Test` (`app` 2.349); sem schema, motor ou UI.
- [x] Auditoria de utilidade no aparelho: parser estrito, legado JSON oculto, histórico sem duplicação, explicação compacta, “Desativar” neutro e lixeira discreta.
- [x] F3-bolhas (20/11/2026): `CoachBubbles` puro (≤140, palavra inteira, pergunta final), explicação/revisão em bolhas, “Ver números” para review/progresso, observações sempre no anexo, fallback sem duplicação, header “motor no comando”, chips com end-padding, histórico sem “Conversa” duplicada e composer de uma linha. 131 testes do Coach + gates verdes.
- [x] Coach v2 estilo WhatsApp (20/11/2026): feed sem os três cartões grandes, anexo compacto do dia, travas só quando existem, replan via quick replies (card removido), explicação recolhida em 3 bolhas + “Ver detalhes”, retrovisor sob demanda (revisão/evolução no feed, histórico em sheet) e sem avatares repetidos. 133 testes do Coach verdes.
- [x] Coach v3 (20/11/2026, validada no aparelho via adb): ecos deduplicados, chip “Retrovisor” rolando até o prompt, fade suavizado e acentos da IA após redeploy. Spec registrada no histórico do Git (handoff Coach v3).
- [x] Coach v4 — abertura mínima e IA sob demanda (01/12/2026): abertura determinística com nome + check-in + plano do dia, anexo compacto (título + duração + motivo + CTA), `explain`/`review` só ao pedir, zero chamadas de IA no primeiro paint, remoção das linhas de sistema de check-in/treino/importação, status honesto no header e varredura de “15 s”/“motor”/“tudo certo”; testes de abertura, anexo e zero chamadas verdes. Próxima fase: DeepSeek + thread do dia.
- [x] Upstream DeepSeek (01/12/2026): cadeia DeepSeek → Go → OpenRouter, `deepseek-flash` com thinking desligado por padrão, política por kind (`ASK_COACHING` promovível por env), telemetria de tokens/custo, alerta mensal não bloqueante, `/health` com upstreams e ADR 0073; 7 testes novos do proxy verdes ([ADR 0073](adr/0073-deepseek-coach-upstream.md)).
- [x] Fase 2 — conversa do dia + contexto (01/12/2026, ADR 0074): thread de hoje (`YOU`+`ANSWER`, ascendente) + "Conversas anteriores" por dia + `recentTurns` (4 do dia) no DeepSeek/OpenRouter + consentimento v3 + `SMALL_TALK`/`ACK` locais e follow-up ("e amanhã?"); teste dos 3 turnos + reabertura verdes.
- [x] Fase 3 code — travas sob demanda + chips ≤3 (01/12/2026): `shouldShowGuards` (só dia ajustado/bloqueado), `Por quê?`/`Ajustar`/`Olhar pra trás` com sheets (`CoachChipsSheetsTest`: heading, ≥48 dp, claro + 200%), sem eco-órfão, sem repetir Hoje/Tendências no corpo.
- [x] Flash mantido (01/12/2026, preliminar 3/30): `deepseek-flash` + thinking off para tudo incl. `ASK_COACHING`; turno 1 parcial tratado como prompt (motivo em 1 frase + fecha com pergunta, `OpenRouterBodyTest`); custo é desempate.
- [x] Redeploy + validação no aparelho (01/12/2026, usuário 0): proxy com prompt apertado no ar; roteiro Por quê?/Ajustar/Olhar pra trás ok (dark/light, 200%, TalkBack, sem repetição).
- [x] Eval de 30 cenários (Fase 0/2) concluído — F1d 29 válidos + 1 fallback seguro e F2d 30/30 (ver status da fase Coach acima).
- [ ] Validação da Fase 2 no aparelho com token (teste dos 3 turnos + reabertura) — segue no roteiro manual com P1-12.
- [ ] Validação visual do card Ready/histórico real no build com token; depois, pós-MVP (input livre, memória em prompt, “quero mais tempo”).
- [x] ADR 0056 proposto (21/11/2026): input livre digitado com parser determinístico local, validador estendido, `You` persistido em `chat_turns` v22 futura e `System` efêmero ([ADR 0056](adr/0056-coach-free-input.md)).
- [x] ADR 0056 fatia 2 (21/11/2026): `FreeInputParser` puro em `core:domain` (7 intents, slots dia/minutos, escopo antes de slot, `ASK_CLARIFY` em ambíguo/sem-número, 20 testes verdes, `check` + `spotlessCheck` verdes).
- [x] ADR 0056 fatia 3 (21/11/2026): `validateFreeAnswer` no `CoachResponseValidator` (distância fora do plano, prescrição nova, léxico médico/escopo, promessa de memória; legado intacto, 16 testes verdes, `check` + `spotlessCheck` verdes).
- [x] ADR 0056 fatia 4 (21/11/2026): proxy `free-answer` (`SYSTEM_FREE_ANSWER`, contrato `intent + slots`, sem texto digitado, 19 testes verdes) + contrato no app (`CoachKind.FREE_ANSWER`, `CoachFreeAnswerPrompt`, `HttpCoachApi`, 9 testes verdes); exige redeploy no Dokploy (regra virou "manter os nomes").
- [x] ADR 0056 fatia 5 (21/11/2026): repository v22 (`ChatTurn.You`, `recordYouTurn`, `origin` nullable, `MIGRATION_21_22`, schema `22.json`, export/delete com `YOU`, cadeia 1→22, 10+13+9+19 testes verdes, `check` + `spotlessCheck` verdes).
- [x] ADR 0056 fatia 6 (21/11/2026): UI do input livre (`Origin.ANSWER`, `FreeAnswerUiState` + `sendFreeText` na VM, composer 48 dp com TalkBack, bolhas/fallback/retry no rodapé, `YOU`/`ANSWER` no histórico, 54+60+12+11 testes verdes, `check` + `spotlessCheck` verdes).
- [x] ADR 0056 fatia 7 (21/11/2026): **encerrado no aparelho** — composer/eco, determinísticas, `free-answer ok` (`ASK_WEEK`/`ASK_REVIEW`), ajuste abrindo menos-tempo (sem confirmar), offline com fallback, DB v22 íntegro (`YOU`/`ANSWER` com TTL 90 d), histórico com pergunta+resposta, dedo confirmou chips/retry (sem duplicados) e apagou o turno-lixo; revogar dispensado pelo usuário 0.
- [x] Voz única na fonte (21/11/2026): títulos do motor já nascem em fala de corredor + reparo dos guardados (`SessionTitleUpgrades`, `retitleLegacySessions` só em `PLANNED`, gatilho na abertura do Hoje), `CoachSpeechLabels` revertido, prompts do proxy com "manter os nomes", goldens + screenshots regravados (`check` + `spotlessCheck` + `verifyRoborazzi` verdes); exige redeploy + novo APK, confirmar "rodagem" no aparelho.
- [x] ADR 0057 (22/11/2026): respostas de sessão no Coach (`ASK_SESSION`/`ASK_HOW_TO_RUN` com precedência ajuste > sessão e `como` > `o quê`, `CoachSessionAnswer` puro com futuro planejado e sinais só hoje, VM local-first para passado/descanso/fora/dia feito + `free-answer` com sessão `PLANNED`; parser 27 + builder 6 + VM 60 testes, `check` + `spotlessCheck` + `koverVerify` + detekt verdes, sem proxy/schema/motor; [ADR 0057](adr/0057-coach-session-answers.md)).
- [x] ADR 0063 (24/11/2026): conversa aberta com fatos fechados — `ASK_COACHING`, pergunta sanitizada no `free-answer`, dossiê do motor + `allowedCounts`, consentimento v2 e validador como porteira; proxy novo pendente de redeploy ([ADR 0063](adr/0063-coach-open-answers.md)).
- [x] ADR 0064 (24/11/2026): lembrete das 07:00 segue `GetTodayDecision` e a notificação ativa é reescrita/cancelada com o dia (`TodayPrescriptionSync` + `WorkoutReminderSync`), sem divergir do Hoje ([ADR 0064](adr/0064-workout-reminder-day-authority.md)).
- [x] Correção do `free-answer` (24/11/2026): MiMo e GLM em paralelo (primeiro 2xx vence), 18 s por tentativa e 20 s de orçamento total (abaixo dos 25 s do app); `CoachViewModel` usa o `TimeProvider` do perfil em vez de UTC. Diagnóstico no aparelho + testes; **redeploy do proxy pendente** ([ADR 0051](adr/0051-ia-coach-proxy.md)).
- [x] Dossiê de avaliação (25/11/2026): `CoachExecution` com duração/distância/RPE/evidência e comparação determinística; `todayPrescription`/`todayExecution` no Coach; pace/FC seguem no cartão e fora da prosa. Testes de domínio, ViewModel e fonte ([ADR 0063](adr/0063-coach-open-answers.md)).
- [x] Correção pós-aparelho do dossiê (25/11/2026): em dia de descanso, “avalie meu treino” usa a última sessão `DONE`/`CLOSED` (semana atual/anterior) e o dossiê autoriza todo número que imprime (“4 semanas”/“28 dias”); o dia executado mostra a prescrição que ajustou o plano (`<prescrito> · ajustado do plano: <original>`), o motivo e compara com a prescrição; fallback do `free-answer` não promete card. Logs/prints do aparelho reproduzidos; testes de domínio, ViewModel e fonte ([ADR 0063](adr/0063-coach-open-answers.md) §6/§7).
- [x] Fatia 7 da documentação (26/11/2026): `PRODUCT.md` v1.3 com Coach/Story/Arte, `PRD_IA_COACH.md` com timeouts reais (decisão 8) e escopo médico fail-closed (decisão 21), `TESTING.md` com flakes/contagens e `DECISIONS.md`/`ARCHITECTURE.md` com a barra e as versões atuais. Nenhuma feature nova.
- [x] F1a do ADR 0078 (04/12/2026): domínio da análise da última corrida (`CoachFactPack`, `RunSplitCalculator`, `CoachRunAnalysis`, pack, `ANALYZE_LAST_RUN` e validador ANALYSIS), sem schema/motor/ciência; testes de domínio verdes.
- [x] F1b do ADR 0078 (04/12/2026): fonte Room read-only, `mode`/`facts`/`sections`/`factsUsed`, `SYSTEM_RUN_ANALYSIS` no proxy e `CoachRunAnalysisFlow` com cache/fallback.
- [x] F1c do ADR 0078 (05/12/2026): consentimento v4, card determinístico + oferta de corrida nova, `CoachNewRunStore`/toggle e goldens dark/light/200%.
- [x] F1d do ADR 0078 (05/12/2026): eval dos 30 cenários (29 válidos + 1 fallback seguro; checagem de números/fatos/plano), validação no S24, `dayOffset` de hoje/ontem e correção do falso positivo de “frequência cardíaca”. **F1 encerrada**; reexecução do eval, 200% global e TalkBack deferidos a pedido do usuário.
- [x] IA local L1/L3 (09/12/2026, [ADR 0084](adr/0084-ia-local-coach.md)): tiers `OFF/NANO/SMALL/LARGE` + `RoutingCoachApi` (`local → proxy → determinístico`, REPLAN sempre remoto), `LiteRtCoachApi` (GPU→CPU, `ResponseFormat.json`, mesmo validador, timeout 30/120 s), `CoachModelStore` + download WorkManager (Wi-Fi, `Range`, SHA-256, espaço ×1,5, foreground, apagar), tela Dados → Coach offline, Room v27 (`transport`/`model` em `chat_turns`) e flag `-PcoachLocalRouting` default on desde a L5.1 (`false` é kill switch).
- [x] IA local L4 (09/12/2026, [ADR 0084](adr/0084-ia-local-coach.md)): `core:coach-contract` (prompts/schemas/VERSION) usado pelo proxy e pelo app; schema local com `factsUsed` enum + `sections` 3–4; E2B genérico (Apache-2.0) medido no S24U; eval 30+30 com `CoachApi` injetado (F1d 23/30, F2d 22/30, 0 número inventado, sem timeout/OOM); `structuredAnalysis` só libera E2B no LARGE; flag default on desde a L5.1. Qualidade estruturada tratada no L4.1.
- [x] IA local L4.1 (09/12/2026, [ADR 0084](adr/0084-ia-local-coach.md)): projeção local plana (`factUsed` único + 3 campos fixos, `CoachLocalAnalysisAdapter` recoloca `sections`/`factsUsed`), prompt com exemplo/`allowedPaces`, reparo de campo vazio/JSON/pace e retry nativo de seed; `VERSION` 2. Eval só ANALYSIS+APPLY no S24U: **20/20 válidos, 0 fallback, 0 falha, 0 número inventado, `structured.gate: true`**; máximo 31,0 s; sem OOM. Flag default on desde a L5.1; APK de validação e decisão de default/download do E2B fechados no L5 final (10/12/2026).
- [x] IA local L5 parcial (09/12/2026, [ADR 0084](adr/0084-ia-local-coach.md)): escolha entre Gemma 3 1B e Gemma 4 E2B (tamanho, licença, capacidade, status), apagar por modelo, Perfil → “Dados e serviços”, badge de procedência `local`/`proxy` nos cards e histórico (`CoachProvenance` → `chat_turns.transport/model`), `docs/PRIVACY.md` e copy de export/delete/reset. Acessibilidade (TalkBack/200%) adiada por decisão do usuário 0; flag default on desde a L5.1.
- [x] IA local L5 final (10/12/2026, [ADR 0084](adr/0084-ia-local-coach.md)): APK com `-PcoachLocalRouting=true` validado no S24U com Gemma 4 E2B genérico + switch (APPLY 15,6 s, ANALYSIS 9,8 s, FREE_ANSWER 5,5 s no GPU; selo “No aparelho · Gemma 4 E2B”; `chat_turns.transport=local/model=gemma4-e2b-it`; FREE_ANSWER com Wi-Fi/dados off em 10,1 s). `CoachModelCatalogTest` fixa o 1B como default e o E2B como escolha explícita. RNF-01 reavaliado: runtime arm64 20,43 MB, CPU-only 17,01 MB, R8 reduziu o APK mas crashou no JNI do LiteRT e foi revertido. **L5.1:** flag default on (modelo + switch → local; `-PcoachLocalRouting=false` é kill switch); acessibilidade adiada.
- [x] F2a do ADR 0081 (05/12/2026): domínio de “como aplicar o treino” (`CoachAnswerMode.APPLY`, `CoachApplyWorkoutPackBuilder`, `CoachApplyReference`, parser de aplicar/executar, `validateWithFacts(mode)` e `decimals` no pack), sem schema/motor/ciência/dependência; 23 testes novos e suíte de domínio verde.
- [x] F2b do ADR 0081 (05/12/2026): `CoachTodayWorkoutSource`/`RoomCoachTodayWorkoutSource` com briefing e referência do mesmo tipo em 28 dias; `CoachApplyWorkoutFlow`/coordinator com card determinístico, cache, fallback e revogação; `SYSTEM_APPLY_WORKOUT` no proxy; roteamento hoje × futuro × descanso; `decimals` no payload. Sem schema/motor/ciência/dependência.
- [x] F2c do ADR 0081 (05/12/2026): `CoachApplyWorkoutCard` (alvos, estrutura, referência, dados usados, ações, loading/fallback/erro), CTA proativo “Como aplicar” no card do próximo treino e `requestApplyWorkout` no ViewModel; 16 testes funcionais novos (labels/card/tela/CTA) com `spotlessCheck`, `detekt` e `assembleDebug` verdes. Sem 200%/TalkBack/goldens (adiados por decisão do usuário 0), sem schema/motor/ciência/dependência.
- [x] F2d parte 1 do ADR 0081 (05/12/2026): `CoachF2dEvalTest` escrito (A01–A10 + G01–G20, opt-in por token, pula sem token). **F2d parte 2 fechada em 08/12/2026: eval ao vivo 30/30, 0 fallbacks** (correção pack-aware no validador — verbo/token que ecoa o pacote citado não é treino novo; troca real e número descoberto continuam morrendo; CHAT intacto). Resta a validação no S24 com token.
- [x] P1 de UI do Coach (10/12/2026): `CoachFeedWindow` (2 exchanges, pares e pin do apply), “Ver conversa completa (N)” com sheet por dia incluindo hoje, apply inline/compacto (corpo visível; plano/detalhes sob demanda), chips só ociosos, horário `HH:mm` e dedupe do CTA repetido. Testes de tela/VM e validação no S24U; sem motor/schema/roteamento.
- [x] P2 de conteúdo do Coach (10/12/2026): `CoachChatBubbles` no domínio (3 mensagens, 160 caracteres, título incluído), validador CHAT rejeita excesso e mantém APPLY/ANALYSIS em 600/seção, prompts de WhatsApp em `VERSION 3`, seções da análise sob “Ver detalhes” e resposta livre com título. Proxy compila o mesmo contrato; redeploy e goldens ficam pendentes de aval.

**Aceite:** a IA não decide; lê e analisa fatos read-only com `factsUsed` (ADR 0078), qualquer falha cai no determinístico; memória é local, opcional, expira e nunca decide carga, pace ou plano.

### P1-19 · Visão de ciclo e prova (gap 7)

**Status:** concluído em 27/11/2026 ([ADR 0072](adr/0072-cycle-and-race-overview.md)); validação visual no aparelho pendente.

- [x] `CycleOverviewCalculator` puro: 6 semanas ou até a prova, fase por semana, marcos de preparação/redução/prova e direção de volume.
- [x] Descarga confirmada pelo `R-PLAN-04` do plano atual/prévia; futura apenas como cenário condicional com “se” e confiança baixa; sem histórico, sem data.
- [x] Minutos/dias fortes só da semana atual e da prévia persistida; nenhuma sessão, pace ou duração futura inventada.
- [x] `MacroPlan` aditivo (`preparationStart`/`horizonWeeks`) e `MesoPhaseLabels` compartilhado; sem bump de `macro-plan-v2`.
- [x] Sheet “Caminho até a prova” no Hoje (card do plano) e no Perfil/Prova (card da prova), sem aba nova e sem duplicar a prévia.
- [x] Aviso de prova alterada depois do plano; o plano da semana continua autoridade e o “Ajustar” existente resolve.
- [x] Evento de prova com distância customizada (ADR 0095, 22/12/2026): campo numérico em km com atalhos `5/10/21,1/42,2`, aceita 7 km/15 km/decimais até 42,2 km, rótulos numéricos em todo o app, regras pela classe canônica conservadora, Room v33 e testes de domínio/dados/UI.
- [x] Revisão semanal com intervalo de datas no bloco da próxima semana.
- [x] Testes de domínio, ViewModel, UI, acessibilidade e goldens; gate de vocabulário do ciclo.

**Aceite:** o usuário com prova em 6/8/12 semanas vê quando começa a redução, se há descarga no horizonte e como o volume se move; semanas futuras não contam como histórico nem viram segunda prescrição.

### P1-20 · Boas-vindas e primeiro uso

**Status:** BV-01 a BV-11 implementados; correções pós-aparelho de 03/12/2026 aplicadas (máscara de horário, retorno ao tutorial e Disponibilidade). Validação relevante de boas-vindas concluída; import/permissões, TalkBack e virada de dia seguem como itens gerais fora do escopo estrito. Fonte de execução: [`GUIA_IMPLEMENTACAO_BOAS_VINDAS.md`](GUIA_IMPLEMENTACAO_BOAS_VINDAS.md).

- [x] Mapear onboarding do perfil, tutorial, checklist, dicas, Coach, permissões e testes atuais.
- [x] Registrar divergências de fonte de verdade, checklist recorrente, privacidade, ativação e descoberta de recursos.
- [x] Fazer o tutorial consumir somente a decisão/plano real do caminho de Hoje; não gerar nem persistir plano. (BV-01: `TutorialViewModel` somente leitura e reativo à semana armazenada + prescrição persistida + prova do dia + `HealthSyncGate`, resolvido via `TodayDecisionResolver`; sem `WeeklyPlanGenerator`/`saveWeek` no tutorial, sem regra/schema/dependência nova; 4 testes novos/reescritos em `TutorialViewModelTest`; `check`, `spotlessCheck`, `detekt`, `koverVerify`, `assembleDebug` e `verifyRoborazziDebug --tests "*Tutorial*"` verdes; validação em aparelho pendente.)
- [x] Corrigir estados vazios/erro e oferecer próxima ação direta sem disponibilidade. (BV-04: título/corpo por estado em loading/erro/vazio/prova; CTA "Escolher dias" no vazio com navegação ao Perfil; `isCompetitionDay` na VM; 7 strings centralizadas; testes + 4 goldens novos; validação em aparelho pendente.)
- [x] Definir checklist de ativação estável, Health Connect opcional, replay no Perfil e métricas de sucesso local. (BV-02 fatia 1: seed só em perfil novo, marcos fixos com `total = 2`, HC opcional sem bloquear, conclusão/dispensa estáveis, replay "Rever passos iniciais" na Ajuda. BV-02 fatia 2/BV-07: `firstActionAt`/`firstActionType` só no sucesso real — check-in salvo, `ImportResult.Imported` e HC autorizado completo —, sem contar CTA, duplicata, falha, cancelamento ou permissão parcial; replay 2/2 corrigido com flag explícita. Correção pós-aparelho (03/12/2026): `reopenChecklist()` também marca o checklist como iniciado, permitindo replay em perfil antigo sem seed; regressão coberta. Validação em aparelho pendente.)
- [x] Corrigir a abertura do Coach sobre o check-in. (BV-06: sem check-in, a abertura explica que ele ajuda a ajustar o treino e que o treino forte pode ficar mais leve; não diz mais que o check-in libera todo treino. Teste de regressão; validação em aparelho pendente.)
- [x] Explicar o produto e o que é opcional antes de pedir dados pessoais. (BV-05: bloco de promessa no passo 1 apenas para perfil novo, com "começar sem relógio/Health Connect/IA" e "nome e nascimento obrigatórios; o resto é opcional"; rótulos explícitos nos campos; sem carrossel novo, sem mudar validação/modelo nem tornar nascimento opcional. Goldens dark/light revisados; validação em aparelho pendente.)
- [x] Criar guia progressivo para recursos, Coach determinístico/IA opcional e privacidade. (BV-08: "Guia do MeuCoach" em Perfil → Ajuda, com 8 capítulos curtos e links para Hoje, Coach, Corridas, Saúde, Calibração, Tendências, Perfil e Dados; Story/Arte explicado sem antecipar antes de existir uma corrida; 31 strings centralizadas, testes e goldens dark/light; validação em aparelho pendente.)
- [x] Versionar o tutorial sem transformar conteúdo novo em tela bloqueante. (BV-09: `isIntroDone()` segue como único gate; `isIntroUpdateAvailable()` compara a versão vista com a atual (v3); v1/v2 concluídas continuam vistas e ganham apenas "Versão nova do tutorial disponível." em Perfil → Ajuda; "Rever tutorial" abre as 3 cenas completas; flag recarregado no resume; testes de store, ViewModels e UI; sem drift nos goldens; validação em aparelho pendente.)
- [x] Ligar a dica "Prontidão atualizada" ao check-in salvo, independente do checklist. (BV-10: `FirstRunTipStore` ganhou pendente/devida; `CheckInViewModel` arma só depois do save real; a dica aparece com checklist concluído/dispensado e persiste até ação/dismiss; `hasCheckedInToday` e `TimeProvider` removidos do checklist; testes de store, check-in, checklist e Hoje; sem drift nos goldens; validação em aparelho pendente.)
- [x] Remover durações fixas não medidas e alinhar a copy de primeiro uso ao vocabulário. (BV-11: cena 3 sem "30 segundos"/"1 min"/"2 min"; metadados "Prontidão", "Histórico" e "Opcional"; `TutorialCopyTest` de regressão; goldens `tutorial-3-dark/light` revisados; `COMMUNICATION.md` §6.16 e `PRODUCT.md` §6.1 reconciliados; validação em aparelho pendente.)
- [x] Corrigir achados do teste de aparelho no onboarding/tutorial. (Pós-aparelho: máscara `HH:mm` no horário habitual, ações do tutorial voltam ao mesmo passo em vez de fechar a intro, e `SummaryRow` da Disponibilidade ganhou gap/alinhamento à direita; testes e goldens de Perfil revisados. Backup real restaurado.)
- [ ] Validar os itens gerais fora do escopo de boas-vindas: import picker/share, HC autorizar/negar, virada de dia real, TalkBack, export/reset.

**Aceite:** uma pessoa nova entende o que o app faz e como o Coach decide; consegue
começar sem Health Connect/IA/calibração; vê estados honestos; o tutorial não altera
treino; o checklist não reaparece por virar o dia; e as promessas de privacidade
correspondem ao consentimento atual.

### P1-21 · Histórico de Corridas compacto

**Status:** concluído em 03/12/2026; validado no aparelho em 04/12/2026.

- [x] Agrupar a lista por mês local (`ActivityMonthSection` puro), com contagem e distância total; sem regra de treino, schema ou dependência.
- [x] Mês mais recente aberto por padrão; meses anteriores recolhidos, com cabeçalho de 48 dp, `heading` e `stateDescription`.
- [x] Trocar o card completo por linha compacta (data/hora + distância/tempo/ritmo); FC, cadência e fontes ficam no detalhe.
- [x] Teto de 10 corridas no mês aberto com “Ver mais N corridas”; estado preservado.
- [x] Imports resumidos: falhas/pendências visíveis, concluídos atrás de “Ver”.
- [x] Testes de agrupamento/fuso, formatadores, UI, 200% e goldens dark/light; `check` e `verifyRoborazziDebug` focados.

**Aceite:** com dezenas de corridas, a primeira tela mostra o mês mais recente e os anteriores como resumos de uma linha; abrir uma corrida continua a um toque e nenhum dado, regra ou fonte muda.

### P1-22 · Corridas: diário de instrumento

**Status:** concluído e validado no S24 em 04/12/2026; copy do topo aprovada após o teste.

- [x] Cada mês vira um `McCard` recolhível com resumo e linhas compactas; mês atual + anterior abrem quando o atual tem menos de 3 corridas, mantendo o teto de 10.
- [x] Linha com bloco de data (dia + dia da semana), distância/tempo e ritmo tabular; descrição TalkBack única; 200% empilha.
- [x] Imports concluídos em linha neutra de 48 dp; falhas/pendências seguem em card.
- [x] Topo explicando origem, formatos e privacidade, com CTA “Importar” de 48 dp.
- [x] Testes de formatadores/UI/200% e goldens dark/light; suíte completa, `check` e gate visual verdes.
- [x] Validar no aparelho (S24 Ultra) e revisar os goldens com o usuário 0.

**Aceite:** a aba mostra o histórico no primeiro scroll, a hierarquia é mês > números > imports e nenhuma regra/dado muda.

---

## Ciclo 1 — Correções críticas (concluído em 06/11/2026)

**Status:** concluído — C1-01 a C1-06 implementados e documentados.
**Plano técnico:** [`docs/archive/PLANO_TECNICO_CICLO_1.md`](archive/PLANO_TECNICO_CICLO_1.md) · **ADRs:** 0022–0026.

| Ordem | ID | Iniciativa | Depende de | Gate | Status |
|---|---|---|---|---|---|
| 1 | **C1-01** | Tempo determinístico e virada de dia/semana | — | Clock fixo 23:59/00:01, segunda-feira, fuso e DST | Concluído |
| 2 | **C1-02** | Cobertura de carga, ACWR desconhecido e gate de qualidade | C1-01 | Sem dado/sem frescor ⇒ sem qualidade e explicação | Concluído |
| 3 | **C1-03** | Plano como intenção + prescrição única do dia (N-01/N-02) | C1-01, C1-02 | Um card; prescrição versionada; plano no meio da semana sem passado | Concluído |
| 4 | **C1-04** | Conclusão com evidência e vínculo atividade ↔ sessão | C1-03 | Impossível `DONE` sem evidência; migração testada | Concluído |
| 5 | **C1-05** | Lixeira de 7 dias, reset efetivo e época de dados | C1-01 | Reset sem ressurreição; expurgo por clock | Concluído |
| 6 | **C1-06** | Verdade documental, ADRs e regressões finais | C1-01..C1-05 | Docs = código; suíte e goldens verdes | Concluído |

**Entregas:** C1-01 (tempo), C1-02 (carga/qualidade), C1-03 (prescrição única + N-01/N-02), C1-04 (conclusão com evidência e vínculo), C1-05 (lixeira/reset) e C1-06 (documentação reconciliada com o schema v12 e as regras de evidência) implementados em 06/11/2026.

**Pendências herdadas do ciclo (não bloqueiam o fechamento):**

- Revisão humana das tolerâncias de vínculo e da copy de `LEGACY_UNVERIFIED`.
- Validação dos limiares do ADR 0026 (8 dias/28, frescor de 14 dias, critérios de iniciante) com dados reais.
- Na conclusão do ciclo 1, `GUIDED` persistente, N-03 e N-05 ficaram para ciclos posteriores; `GUIDED` foi depois proposto para o ciclo 2 (ainda não aprovado). N-03 foi concluído em 12/11/2026; N-05 permanece pendência separada.

### Ciclo 2 — proposta auditada; R-01, R-02 e R-03 implementados (08/11/2026)

**Plano:** [`docs/archive/PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md`](archive/PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md) v0.7. A auditoria técnica foi incorporada; decisões do replanejamento foram registradas. R-01 foi implementado em `core:domain`, R-02 em `core:data` (schema v13) e R-03 no app/UI. O [ADR 0028](adr/0028-versioned-plan-replanning.md) foi extraído e aceito; o ADR 0027 segue proposto e a sessão guiada (G) não foi iniciada.

| Etapa proposta | Escopo | Gate antes de implementar | Estado |
|---|---|---|---|
| **R — Replanejamento** | R-01: `PlanReplanner` puro; preservar sessões feitas e validar a semana mesclada. R-02: migração `12→13`, snapshots versionados e `applyReplan` transacional. R-03: casos de uso, sugestão por dia, invalidação por versão/hash, selo e diff | Testes primeiro em `core:domain`; R-03 depende dos gates do plano | **R-01 concluído em 08/11/2026** (28 testes); **R-02 concluído em 08/11/2026** (migração/revisões/export-reset); **R-03 concluído em 08/11/2026** (Evaluate/ApplyReplan, sugestão/recusa/supressão, versão e diff, goldens) |
| **G — Sessão guiada** | Player persistente, cues temporais, TTS opcional e evidência `GUIDED`; RPE sem carga sRPE nesta etapa | Fechar tipo de FGS/distribuição e comportamento diante de doença durante execução; validar em aparelho | Proposto |

FR-011 (revisão semanal com métricas e observações) foi concluído em 11/11/2026 (consolidação determinística no domínio e card em Tendências, ADR 0034); replanejamento é relacionado, mas não o substitui. FR-010 foi concluído em 11/11/2026 e passa a ser a base da revisão semanal. N-03 foi concluído em 12/11/2026; N-05 permanece pendência separada. R foi concluído antes de G; a migração `13→14` da sessão guiada continua isolada. A3/A4/A7 continuam bloqueando G-03.

**Regras adotadas no ciclo 1:**

- Cada entrega termina com gate próprio; a próxima só começa com o gate anterior verde.
- Nenhuma superfície nova além de execução/evidência (parte da correção).
- Sem refatoração abrangente, sem novos módulos e sem mudança de stack.
- Toda regra nova cita `ruleId`, `evidenceId` e confiança.
- Dados reais nunca entram no diff.

### Ciclo 2 — motor do coach (SPORTS_SCIENCE v1.1 + ADR 0041 + ADR 0042) — concluído em 15/11/2026

**Status:** concluído — fatias 1, 2, 3, 4a e 4b implementadas, com gates verdes
(`:app:testDebugUnitTest` 881, `:core:domain:test` 741, `spotlessCheck`,
`:core:domain:koverVerify`, schema v17 sem migração, sem dependência nova).
**Docs:** `SPORTS_SCIENCE.md` v1.1→v1.3, ADRs 0041/0042 implementados,
`DECISIONS.md` r1.28–r1.31. Não confundir com o “Ciclo 2 — proposta auditada”
acima (replanejamento R-01..R-03 e sessão guiada G, outro trabalho).

| Fatia | Escopo | Estado |
|---|---|---|
| **1 — gate de carga v2** | `R-LOAD-03` como permissão: monotonia <2,0 e sem spike de strain (`TrainingLoadEngine.strain`, `permitsQuality`); ACWR alto vira flag soft | Concluída em 15/11/2026 (`LoadGateV2Test`, 6 casos; `daily-prescription-v5`/`weekly-plan-v5` mantidos) |
| **2 — taper + recovery** | Taper com 1 micro-dose ≤25 min (`R-PLAN-05/10` v2); recovery 3/5/10/16d por severidade (`R-RACE-04` v2, primeira semana pós-recovery sem progressão) | Concluída em 15/11/2026 (`TaperRecoveryV2Test`; `RecoveryWindow` 30/45 e 30/60) |
| **3 — mesociclo** | [ADR 0041](adr/0041-mesocycle-persistence.md): `MesoPhase` (BASE/BUILD/PEAK/TAPER/RECOVERY) + descarga por `recentWeeks` reais; `weekly-plan-v6`, `PEAK` estável, mudança de fase invalida via STALE | Concluída em 15/11/2026 (`MesoCycleTest`; `R-PLAN-04 v2`) |
| **4a — graduação (domínio)** | [ADR 0042](adr/0042-level-graduation-engine.md) parcial: `LevelGraduationEngine` puro (`level-graduation-v1`), `R-LVL-01/02` no catálogo, golden `G-LVL-01` (6 semanas sintéticas → `SuggestUpgrade BEGINNER→INTERMEDIATE`), confiança máxima `MEDIUM`, sem auto-aplicar nem downgrade | Concluída em 15/11/2026 (15 testes novos em `core:domain`) |
| **4b — graduação (aceite)** | Card “Pronto para subir de nível?” no Perfil (aceitar/recusar/suprimir estilo T4, recusa por `profile.id + engineVersion + inputsHash`, aceite persiste `experience` + reavalia por `EvaluateReplan` sem aplicar sozinho, `DONE`/`CLOSED`/prescrição intactos) | Concluída em 15/11/2026 (23 testes novos no app; `LevelGraduationContextBuilder` + `EvaluateLevelGraduation`) |

**Pendências herdadas do ciclo (não bloqueiam o fechamento):**

- Validar o card 4b com os dados do usuário 0 (6 semanas reais → sugestão só com base completa); sem `fixtures/private/`, valeu só a validação sintética (`G-LVL-01`).
- Relação taper × deload continua no backlog; periodização por nível (FR-012) concluída pelo ADR 0043 em 15/11/2026.

### Ciclo 4 — Treino real (PRD v1.1 + ADRs 0044–0050) — concluído em 18/11/2026

**Status:** concluído — S0 a S17.1, C4-01 a C4-61 (65 tasks, incluindo C4-61 de copy). **Docs:** [`docs/archive/PRD_TREINO_REAL.md`](archive/PRD_TREINO_REAL.md) v1.1, ADRs 0044–0050 implementados, checklist em [`docs/archive/CICLO_4_TREINO_REAL.md`](archive/CICLO_4_TREINO_REAL.md).
**Gates de fechamento:** 2.310 testes (1099 domain / 963 app / 208 data / 40 model), 0 falhas; `check -x :app:testDebugUnitTest`, `assembleDebug`, `koverVerify` e `spotlessCheck` verdes; app verde com `--rerun-tasks --no-parallel` (flakes conhecidos abaixo).

| Entrega | Estado |
|---|---|
| Oportunidade estrutural + `QualityGate` no dia + reavaliação antes do `DONE` (C4-01..C4-08, C4-29, C4-50..C4-52; `G-PER-03`, `R-PER-03`, `R-PRESC-02`) | Concluída em S7/S8/S11 |
| Longão com piso/título honesto + `fitToVolume` (`G-PER-04`, `R-PLAN-03 v2`) | Concluída em S2 |
| Catálogo/periodização, estrutura executável, rotação, PEAK dinâmico, precedência FC×pace (`G-PER-05`, `G-PER-06`, `R-PER-01/02/04`) | Concluída em S6/S12/S15 |
| ACWR 1,5 confiável em 28 dias + copy "em calibração" (`G-LOAD-03`, `R-LOAD-03 v3`) | Concluída em S3/S14 |
| Prontidão sem inversão + sono plausível (`G-READY-05`, `G-DATA-02`, `R-READY-06`, `R-DATA-02`) | Concluída em S4/S14 |
| Volume real/treino extra + review "planejada/mantida/rebaixada" (`G-VOL-02`, `R-PLAN-01 v2`, `R-LVL-03`) | Concluída em S5/S13 |
| Schema v18, `PlanUpgrade`, triggers `DATA_READY`/`ENGINE_UPGRADE`, versões `weekly-plan-v7`/`daily-v6` (`G-UPGRADE-01`) | Concluída em S9/S10/S16 |
| Suíte completa + smoke PEAK no aparelho (C4-54/C4-55) + fechamento docs (C4-56) | Concluída em S16/S17 |

**Smoke no aparelho (C4-55, 18/11/2026):** perfil sintético intermediário, 5K a 14 dias, ter/qui/sáb/dom → plano PEAK com `Pace de prova 5K` na terça + gate `SUBJECTIVE_MISSING` sem check-in e trava âmbar (`LOW_READINESS`, sono objetivo curto da noite passada) com 4/2/2/2 e 5/1/1/1; restore EASY→QUALITY coberto por testes (inviável sem fabricar dado de saúde); review com extra e noite de 36 min cobertos por `G-VOL-02`/`G-DATA-02` + testes (semana fechada exige relógio; sono exige escrita no store real); restauração hash-verificada 16/16.

**Pendências herdadas (não bloqueiam o fechamento):** link de disponibilidade no título "Corrida mais longa" (C4-51, observado); passagem de `phase`/`raceWeek` pela produção (o plano não persiste a fase); flakes conhecidos `TutorialSystemBackTest` e `MetricsImportViewModelTest` (ver `TESTING.md`).

### Ciclo 3 — C3-01A/B, C3-02, C3-03/04, C3-05, C3-06 e C3-G2 implementados; C3-G1 detalhado (11/11/2026)

**Documentos:** [`docs/archive/PRD_ADAPTACAO_E_BRIEFING_v0.2.md`](archive/PRD_ADAPTACAO_E_BRIEFING_v0.2.md),
[`docs/archive/RELATORIO_ALTERACOES_PRD_CICLO_3_v0.2.md`](archive/RELATORIO_ALTERACOES_PRD_CICLO_3_v0.2.md),
[`PLANO_TECNICO_CICLO_3_C3-06.md`](archive/PLANO_TECNICO_CICLO_3_C3-06.md),
[ADR 0029](adr/0029-f4-hydration-nutrition-copy.md),
[ADR 0030](adr/0030-race-event-and-weekly-taper.md),
[ADR 0031](adr/0031-profile-planning-fingerprint.md) e
[ADR 0032](adr/0032-race-autocompletion-and-target-projection.md).

| Gate | Escopo | Estado |
|---|---|---|
| **C3-G0** | Fingerprint/proveniência, contexto temporal, compare-and-apply e projeção canônica de objetivo; proposta de evento | **Decisões aprovadas**; detalhes técnicos/migração pendentes |
| **C3-01A** | `QUALITY → EASY` para iniciante, status-aware e sem reescrever histórico | **Implementado em 10/11/2026**; testes de domínio/app verdes |
| **C3-01B** | Fingerprint/T4, migração e aceite atômico | **Implementado em 10/11/2026**; schema 14, T4 e compare-and-apply testados |
| **C3-02** | Avaliação ao salvar Perfil/Calibração e UI da sugestão | **Implementado em 10/11/2026**; card no Perfil e resultado consumido uma vez |
| **C3-03/04** | Briefing genérico a partir da prescrição e sheet acessível no Hoje | **Implementado em 10/11/2026**; fidelidade, determinismo, RPE sem calibração, downgrade, `DONE`/`CLOSED` sem briefing, goldens e estados de UI testados |
| **C3-G1** | Contrato Room/migração, `TodayDecision`, vínculo com atividade, taper por data, adesão e testes do evento | **Desenho técnico concluído em 10/11/2026** em [`PLANO_TECNICO_CICLO_3_EVENTO.md`](archive/PLANO_TECNICO_CICLO_3_EVENTO.md); nenhum código/migração implementado |
| **C3-05** | Implementação do evento de prova e taper 2A, sem `WorkoutType.RACE` | **Concluído em 10/11/2026:** modelo/domínio, `TodayDecision`, Room 15, repositório, taper/cutoff, adesão, troca, `GetTodayDecision`, notificação e UI de Perfil/Hoje/Plano com goldens |
| **C3-G2** | Revisão de fontes/copy de F4 | **Concluído e implementado em 10/11/2026:** ADR 0029 aceito (fontes ACSM 2007/NATA 2017/Thomas 2016 revisadas; `EV-NATA-2017` corrige a citação do PRD), copy aprovada em `COMMUNICATION.md` §6.10 e seções de hidratação/alimentação no sheet de briefing com testes de regressão e goldens |
| **C3-06** | Auto-conclusão da prova e referência da meta (pace/faixa/passagens) | **Concluído em 11/11/2026:** ADR 0032, regra 90–110% com uma única candidata, `completionSource`/Room 16, undo com recusa persistida, referência aritmética no Perfil/Hoje, testes de domínio/dados/app/UI e goldens de prova atualizados |
| **C3-07** | Recuperação pós-prova (FR-207) | **Concluído em 12/11/2026:** ADR 0037, janela 2/3/5/10 dias por distância, sessões fáceis com teto, sem qualidade/longão, `R-RACE-04` LIMITED, sugestão de revisão `RACE_COMPLETED` com recusa lembrada por semana+evento, Hoje/Plano/Perfil; sem migração |

Fora do escopo implementável: limite de longão por fração da distância (FR-206).
A recuperação pós-prova (FR-207) foi concluída em 12/11/2026 pelo ADR 0037.
D6-B foi implementado pelo ADR 0036 em 11/11/2026.
N-03 foi concluído em 12/11/2026 para a qualidade no taper; o PRD v0.2 definiu a direção de evento/taper que a implementação C3-05/C3-06 seguiu. A relação taper × deload continua no backlog; a periodização (FR-012) foi concluída pelo [ADR 0043](adr/0043-periodization-by-level.md) em 15/11/2026.

### FR-010 — Comparação planejado × executado (concluído em 11/11/2026)

**Status:** concluído — calculadora pura em `core:domain/feedback`, caso de uso no
app e card no detalhe da atividade. Compara a corrida com a prescrição do dia só
quando ela é a evidência do treino; tolerâncias de 10% (duração/distância) e 1
ponto de RPE; treino livre não inventa alvo; dado ausente aparece como ausente.
Sem migração nem dependência nova. ADR 0033, `R-FEEDBACK-01`, 3 goldens novos.
Interpretação de “próximo passo” e comparação por splits seguem pendentes.

### FR-011 — Revisão semanal concluída em 11/11/2026

**Status:** concluído — `WeeklyReviewCalculator` puro em `core:domain/review`
consolida adesão, volume planejado × executado, intensidade medida, prontidão e
sono da última semana fechada, em até 3 observações determinísticas com
regra/evidência/confiança. Estados `AVAILABLE`, `EMPTY_NO_PLAN` e `EMPTY_NO_DATA`;
dado ausente continua ausente. O card “Revisão da semana” em Tendências mostra
adesão, volume, zonas, prontidão, sono e observações, com confiança, estados vazios
e goldens dark/light/estreito. Sem LLM, sem migração e sem dependência nova.
`R-REVIEW-01`, ADR 0034, 35 testes de domínio + 16 de app.

**Fora desta entrega:** “prévia da próxima semana” só quando existir plano futuro
persistido; interpretação de “próximo passo”, monotonia/ACWR por semana e
comparação por splits seguem pendentes.

### N-03 — Semana de prova e recuperação (backlog do ciclo 2)

**Status:** recuperação pós-prova concluída em 12/11/2026 ([ADR 0037](adr/0037-post-race-recovery.md)); qualidade no taper concluída em 12/11/2026; periodização (FR-012) concluída em 15/11/2026 ([ADR 0043](adr/0043-periodization-by-level.md)). A relação taper × deload continua no backlog.

- [x] Adicionar recuperação pós-prova (1–2 semanas conforme distância, sem qualidade) — implementada como janela determinística 2/3/5/10 dias com sessões curtas e sem longão.
- [x] Reduzir também a duração/intensidade da qualidade no taper, não só fácil/longão — implementado em 12/11/2026: o fator de taper já alcança a qualidade; o texto agora deriva aquecimento/bloco/desaquecimento da duração real, os intervalos escalam de 3 a 5 repetições e a sessão explica a redução sem jargão. `weekly-plan-v4`, sem migração.
- [ ] Rever a relação entre taper e deload.
- [ ] Depende de decisão de objetivo/prova (D7) e de periodização; exige ADR próprio.

### FR-013 — Carga subjetiva (sRPE): concluído (13/11/2026)

Decisões D1–D9 **aprovadas pelo usuário 0** em 13/11/2026
([`docs/archive/PLANO_FR013_SRPE_CARGA_SUBJETIVA.md`](archive/PLANO_FR013_SRPE_CARGA_SUBJETIVA.md));
[ADR 0039](adr/0039-load-from-subjective-srpe.md) registra a decisão.

**Fatia 1 — motor (concluída):** `LoadMetric.SRPE` como 3º nível
(`TRIMP > rTSS > SRPE`, uma métrica por dia), `LoadExecution(date, durationMin, rpe)`
na entrada do `TrainingLoadEngine`, fonte dual de frescor (importação OU execução
com RPE, teto 14 dias), `subjectiveDaysInWindow`/`objectiveDataState` no snapshot,
trava objetiva no volume +6% e na qualidade (D5), regra `R-LOAD-04` no catálogo,
`daily-prescription-v5`/`weekly-plan-v5`, schema v17 sem migração. TDD em
`core:domain`.

**Fatia 2 — coleção e wiring (concluída):** campo de RPE opcional no fechamento
com corrida vinculada ("Como foi o esforço?"), persistido em
`session_executions.rpe` (sem migração); `TrainingSignalSource` único alimenta
Hoje, Tendências, tutorial e replanejamento com a mesma série (execuções manuais
viram sRPE, RPE recente aquece a fonte); testes de app e de repositório.

**Fatia 3 — UI/copy (concluída):** nota "Hoje: carga estimada pelo esforço que
você sentiu" no card de carga quando o dia é `SRPE`; RPE registrado aparece no
detalhe da atividade mesmo sem alvo de esforço (comparação e treino livre);
sheet "Por que este treino?" declara "Esforço percebido (RPE)" nos dados usados,
"FC ou ritmo para medir a carga objetivamente" nos ausentes e cita `R-LOAD-04`.
Sem migração.

### N-06 — Esteira: modalidade declarada, inclinação e calibração modal (backlog, aguardando auditoria)

**Status:** registrado em 11/12/2026 a partir de `docs/archive/AUDITORIA_ESTEIRA.md`; auditoria independente concluída no mesmo dia (APROVADO COM RESSALVAS, correções na v0.2) e **ADR 0085 aceito em 11/12/2026** (`docs/adr/0085-treadmill-modality.md`). **F1–F4 implementadas em 11/12/2026** e verificadas no S24U em 13/12/2026 (modalidade/rota, card, recordes por modalidade, comparação e IA local); F5 (`ExerciseSession` do Health Connect) segue no ciclo 2, junto de N-05/FR-007.

- A auditoria mapeou: sem campo de inclinação no modelo e sem NGP no motor (doc §6.2 promete), dica de qualidade ambígua (5–10% e 1% na mesma frase), sem declaração/correção de modalidade pós-import, dedup quebrando com sport divergente entre formatos e equivalência esteira≡rua implícita em calibração/PRs/prova.
- Fatias propostas na auditoria: F0 decisão de ciência (regra de equivalência em `SPORTS_SCIENCE.md`), F1 modelo com proveniência/inclinação, F2 parsers+dedup, F3 UI de declaração/correção, F4 domínio (carga/calibração/comparação/PRs), F5 `ExerciseSession` do Health Connect (junto de N-05/FR-007).
- Pré-requisitos: ~~veredito da auditoria independente~~ concluído em 11/12/2026 (APROVADO COM RESSALVAS, correções na v0.2). As respostas do usuário 0 a Q1..Q6 já foram registradas em 11/12/2026 (§10 da auditoria): calibração separada por modalidade (Q3c), prova em esteira só com confirmação (Q4b), tradução manual de velocidade de cinto pelo atleta (Q5) e fricção nº 1 = não diferenciar rua × esteira nem saber o efeito disso no motor (Q6).

### N-05 — Backfill do Health Connect (backlog de integração)

**Status:** registrado em 06/11/2026; fora do ciclo 1.

- A primeira sincronização continua lendo 30 dias.
- Avaliar backfill de histórico anterior quando `ExerciseSession` e importação de exercícios entrarem (ciclo 2), após validar o comportamento do Zepp no aparelho.
- Não prometer histórico “desde sempre” antes de medir o que o Health Connect realmente entrega.

---

### REF-01 — Refatorar a dívida estrutural do ADR 0043 (backlog de manutenção)

**Status:** aberto em 16/11/2026. Sem código novo, sem mudança de comportamento
esperada. Registrado quando o `check` da base sincronizada revelou 7 achados do
Detekt que o ADR 0043 deixou fora do baseline do `core:domain` — entraram no
baseline para destravar o gate, com rastreio aqui (política em `TESTING.md` §11.2).

- `WeeklyPlanGenerator` passou do limite de classe (`LargeClass`): separar o
  cálculo de volume/fase das decisões de montagem do plano.
- `WeeklyPlanGenerator.volumeWeekBlock` tem 6 `return`; `MesoCycle.resolve` tem 9
  (`ReturnCount`, limite 4). Reduzir com `when`/early-exit estruturado ou funções
  puras por ramo.
- `MesoCycle.resolve` também acumula `break`/`continue` no mesmo laço.
- Três `ComplexCondition` (limite 4): `MacroPlanResolver` (race × horizonte ×
  semana da prova) e duas no `WeeklyPlanGenerator` (fase macro × `experience`;
  intenção macro × qualidade × permissão de carga).

**Critério de pronto:** remover as 7 entradas de
`core/domain/config/detekt/baseline.xml` mantendo `MacroPlanTest`,
`MacroWiringTest`, `MesoCycleTest` e `WeeklyPlanGeneratorTest` verdes e os
goldens de plano idênticos. Se a refatoração mudar alguma regra, primeiro
`SPORTS_SCIENCE.md` + ADR — refatorar estrutura não é justificativa para alterar
prescrição.

## Fase 2 — Nuvem e extensões

- P2-01 Backend Ktor + Postgres + Flyway.
- P2-02 Auth + sync delta + conflitos.
- P2-03 Docker Compose local + Dokploy (TLS, backup, healthcheck).
- P2-04 Widgets (Glance).
- P2-05 Mapa interativo (MapLibre/OSM) se necessário.
- P2-06 Release APK assinado + GitHub Releases.
- P2-07 Open-Meteo (clima) como contexto ambiental (ADR 0079; plano em
  `docs/archive/PLANO_P2_07_CLIMA.md`; **A1+A2 em 04/12/2026, A3–A8 em 05/12/2026**):
  - **P2-07a:** catálogo de cidades/coordenadas, `weather_snapshots` (Room v24),
    cliente Open-Meteo, repositório cache-first (TTL 3/6/24 h), opt-in em
    Dados/privacidade, card do Hoje (loading/available/stale/unavailable,
    fonte/hora e TalkBack), pré-preenchimento do check-in (só `HOT`, cache
    ≤ 6 h, valor salvo/override vencem) e export dos snapshots concluídos no
    código; falta a validação interativa no aparelho. Motor
    `daily-prescription-v10` (B1+B2: `HeatSignal`/`HeatPolicy` e hash pela
    classe).
  - **P2-07b:** B1–B6 implementadas (05/12/2026). B3 persiste a proveniência em
    `daily_prescriptions` (v25); B4 lê o forecast no Hoje/refresh com
    precedência do autorreporte, cita fonte/hora e oferece override de esteira
    por data no card do treino (switch “Correr na esteira hoje”, UX-HOJE-21,
    16/12/2026); B5/B6 fecham testes/docs/gates. Sem
    carga/prontidão/volume/qualidade; falta a validação interativa no aparelho.
  - **P2-07c:** calibração histórica com Open-Meteo Historical e fato read-only
    no Coach; sem fator automático sem evidência.
- P2-08 Macrobenchmark e baseline profiles.

## Fase 3 — Experimental

A fase **não** é um bloco único: Story e LLM já têm fatias entregues; Zepp, social, Wear OS e o backend completo seguem planejados. O status é por subfeature.

| ID | Subfeature | Status | Evidência |
|---|---|---|---|
| P3-01 | Conector Zepp não oficial (riscos e termos) | Planejado | Nenhum código; export manual/Health Connect cobrem o MVP. |
| P3-02 | Social (opt-in, privacidade) | Planejado | Nenhum código; fora do MVP. |
| P3-03 | LLM apenas para reescrever explicações determinísticas, com validação | **Entregue no MVP** | Aba Coach (ADRs 0051–0057, 0063), validador/fallback e proxy; pendente redeploy + aparelho. |
| P3-04 | Wear OS / companion | Planejado | Nenhum código; `minSdk 31` no telefone. |
| P3-05 | Story de treino ao ar livre (vídeo com animação do percurso; câmera aérea e replay 3D) | **Entregue; validação física pendente** | Renderer/Studio/MapLibre, replay 3D ao vivo (ADR 0077) e goldens; checklist de aparelho aberto. |
| P3-06 | Arte PNG da rota (4:5/1:1/9:16) | **Entregue; validação física pendente** | ADRs 0058/0060/0062 e goldens; checklist de aparelho aberto. |
| P3-07 | Arte com foto no Story Studio | **Entregue; validação física pendente** | ADR 0061 e goldens; memória/aparelho no checklist. |
| P3-08..P3-11 | Ajustes pós-aparelho, crash do nudge, prévia fixa e traçados | **Entregues; re-teste pendente** | Itens abaixo e `PROGRESS.md`; sem promessa de validação física. |

> “Entregue” significa código, testes e goldens no repositório; **não** significa validação no aparelho do usuário 0. O checklist físico continua aberto na Fatia 8/GEN-05.

### P3-05 · Story de treino ao ar livre (protótipo)

**Proposta de evolução:** `docs/archive/STORY_V2.md` — “O Veredito”. Fases A (área segura, câmera, film look, 30 fps e capa), B (veredito por km, rota por zona) e câmera v2 (zoom por card + pitch/yaw) concluídas em 03/11/2026; fase C (áudio/morph) pendente.

**Story V3 — Sprint A fechado; Sprint B iniciado em 13/11/2026:** plano em
`docs/archive/STORY_V3_PLANO_DE_ACAO.md` e decisão em `docs/adr/0040-story-v3-recipe-and-map.md`.
Concluído: D0.1 (ADR 0040), D0.2 (correção do ADR 0015), D0.3 (banners de
decisão), VIS-01 (safe area de Reels 13/22/5,5, card 62–78%, atribuição no
canto inferior esquerdo), ENC-01 (BT.709/SDR/limited, H.264 High/4.1 condicional e 16 Mbps
VBR), VIS-02 parcial (`tnum` e fim da legenda), DOM-01 (modelo puro em
`core:domain/story`) e DOM-02..DOM-07 (catálogo de métricas, receita/presets,
timeline por esforço, seleção de cards, codec/store e render spec). O renderer
já consome o spec: card com 1–3 slots, encerramento com 3 essenciais + até 2
extras, selo do km mais rápido só quando a receita pede e barra com todos os
kms. O Story Studio (UI-01..UI-04/UI-08), a prévia de 3 frames (VIS-06),
VIS-05/ENC-07 (pôster 4:5, três arquivos no MediaStore e share separado) e
MAP-01..MAP-03 (MapLibre 13.7.1 OpenGL + `pixelForLatLng` na produção) e
MAP-04/MAP-05 em código (estilo autoral + 3 keyframes 30°/42°/35°) e
DEV-01 (smoke escuro + claro no S24 Ultra) estão prontos, além de MAP-06/ENC-04
fatia 2 (`manifest.json` por variante, stage dos bookends em JPEG 95, reuso
sem re-download) e ENC-05/ENC-08 fatia 1 (receita como fonte única do estilo,
reciclagem de bitmaps no worker; medição no aparelho pendente). Próximo:
medição de memória no aparelho (ENC-08) e DEV-07/QA-06.

**Status:** protótipo validado em 02/11/2026 (`resposta 8`) — desempenho bom no aparelho real. `ADR-0015` implementado em 03/11/2026 e validado no S24 Ultra em 13/11/2026: frame final de 3 s + `BoundingBox` + mapa vetorial (`OpenFreeMap`/OSM + `MapLibre`) em 1080p, com projeção nativa `pixelForLatLng` a partir do Sprint B.

- [x] Planejador de rota, splits por km e timeline de 30 s.
- [x] Renderer 9:16 com rota, progresso e card por km (pace + até 2 extras por km; calorias por km removidas).
- [x] Exportação MP4 720×1280/24 fps via MediaCodec, sem EGL nem dependência nova.
- [x] Galeria no Android 10+ e compartilhamento via `ACTION_SEND`/FileProvider.
- [x] Preview do vídeo antes de exportar.
- [x] Validação de desempenho e qualidade em aparelho real (`resposta 8`).
- [x] Exportar em 1080×1920 (8 Mbps); validar tempo de export no aparelho.
- [x] Mapa vetorial (`OpenFreeMap`/OSM + `MapLibre`) como background estático no vídeo (`ADR-0015`).
- [x] Frame final (3 s) com as três essenciais (`distância`, `ritmo médio`, `tempo total`), até 2 extras e branding `MeuCoach` (`ADR-0015`, entrega 1; `ADR-0040` §2.1).
- [x] `BoundingBox` geográfico no `StoryPlan` para o mapa (`ADR-0015`).
- [x] Validar mapa, alinhamento e exportação em aparelho real (`ADR-0015`; S24 Ultra, 13/11/2026).
- [x] Story v2 — Fase A: área segura do Instagram, câmera com zoom/rotação, film look, 30 fps e capa PNG (`docs/archive/STORY_V2.md`).
- [x] Story v2 — Fase B: rota colorida por zona e veredito do coach por km.
- [x] Story v2 — câmera v2: flyover com follow do corredor, zoom por card, rotação pela direção da rota e pitch/yaw via homografia no mapa e na rota (`docs/archive/STORY_V2.md` §12).
- [x] Logo `MeuCoach` no rodapé do story (asset recortado em `core:designsystem`, prévia e vídeo).
- [ ] Refinar a logo com prompt estruturado (`resposta 3`).
- [x] Story V3 — D0.1: ADR 0040 com receita, métricas, mapa, safe area e encode.
- [x] Story V3 — D0.2: ADR 0015 corrigido (bloqueio legal do Google, `pixelForLatLng`, satélite fora e MapLibre 13.7.1 OpenGL pendente do Sprint B).
- [x] Story V3 — D0.3: banners de decisão na análise V3 e no STORY_V2.
- [x] Story V3 — VIS-01: safe area de Reels 13/22/5,5, card 62–78% e atribuição colada no canto inferior esquerdo, fora da safe area por decisão do produto.
- [x] Story V3 — ENC-01: BT.709/SDR/limited, H.264 High/4.1 condicional e 16 Mbps VBR.
- [x] Story V3 — VIS-02 parcial: números tabulares (`tnum`) e remoção da legenda do card.
- [x] Story V3 — DOM-01: modelo puro do story em `core:domain/story`.
- [x] Story V3 — DOM-02: `StoryEssential`/`StoryExtra`/`StoryMetricCatalog` com disponibilidade, motivo e formatação; sem calorias/km.
- [x] Story V3 — DOM-03: `StoryRecipe` + presets; essenciais fixas, extras ≤2, duração/mapa/qualidade no domínio.
- [x] Story V3 — DOM-04: timeline por esforço com auto/15/30/45/60, bônus do km rápido/FC, clamp 1,2–3,0 s e encerramento de 3,0 s.
- [x] Story V3 — DOM-05: seleção de até 8 cards (primeiro/último/mais rápido/mais lento) e barra com todos os kms.
- [x] Story V3 — DOM-06: `StoryRecipeStore`/`StoryRecipeCodec` em `meucoach_story`, JSON v1 e reset.
- [x] Story V3 — DOM-07: `StoryRenderSpec`/`ResolvedMetric` a partir de atividade + data + receita.
- [x] Story V3 — VIS-02..VIS-04 (parcial): card com 1–3 slots, encerramento 3+2, selo condicionado à receita e barra de 10 km.
- [x] Story V3 — UI-01..UI-04/UI-08: Story Studio modal com receita, presets, extras com motivo, duração, mapa, “salvar como padrão” e geração a partir da receita; card só abre o Studio.
- [x] Story V3 — VIS-06: prévia de 3 frames (abertura/km/final) em 540×960, um bitmap por vez.
- [x] Story V3 — VIS-05: pôster 4:5 em 1080×1350 com rota como arte, três essenciais, data e marca; PNG e `null` sem rota.
- [x] Story V3 — ENC-07: vídeo em `Movies/MeuCoach`, capa 9:16 e pôster 4:5 em `Pictures/MeuCoach`; share individual dos três arquivos. Falha do pôster não invalida o vídeo.
- [x] Story V3 — VIS-09/ENC-03: copy antiga "pronta para o feed" removida e nomes com data/distância.
- [x] Story V3 — QA-02: goldens do pôster em 5k dark/light e 10k dark, além dos goldens do Studio.
- [x] Story V3 — DEV-06/QA-04: MP4 validado no S24 Ultra (1080×1920, 30 fps, BT.709/tv/limited, sem áudio/GPS); gates verdes.
- [x] Story V3 — MAP-01: MapLibre `org.maplibre.gl:android-sdk-opengl:13.7.1` no version catalog e no build; AAR 15,9 MB, `minSdk 23`, `arm64-v8a`/`x86_64`; sem Vulkan obrigatório.
- [x] Story V3 — MAP-02: `StoryMapSnapshot` com bitmap + `pixelForLatLng` da rota e início/fim; worker recebe os pixels exatos no PNG + sidecar `.route`; `StoryFrameRenderer` escala os pixels do snapshot.
- [x] Story V3 — MAP-03: `StoryMapProjection` só fallback/teste; nenhum uso no caminho real do vídeo; teste de regressão garante que o renderer segue os pixels do snapshot.
- [x] Story V3 — MAP-04: estilo autoral `MeuCoach Dark`/`Light` em código (grafite, água azul-petróleo, parques dessaturados, POIs/transporte/vias menores ocultos); smoke no aparelho pendente.
- [x] Story V3 — MAP-05: 3 keyframes em código (abertura 30°, follow 42°, final 35°, um snapshot com pixels nativos por keyframe, troca nos cards); smoke no aparelho pendente.
- [x] Story V3 — DEV-01: snapshots escuro e claro validados no S24 Ultra (MAP-04/MAP-05, 3 pitches, `pixelForLatLng`); card final compacto com respiro após feedback do usuário 0.
- [x] Story V3 — DEV-02: rota alinhada às ruas no S24 Ultra; paridade port × SDK medida em 360 pontos (máx. 0,000244 px, média 6,95e-6/3,65e-6 px) — muito abaixo da meta de 2 px.
- [~] Story V3 — QA-05/DEV-07: pôster 1080×1350 e share sheet validados no S24 Ultra; faltam grid do Instagram/upload real e mid-range 4 GB.
- [x] Story V3 — MAP-08: satélite fora do fluxo (`SATELLITE` segue `@Deprecated`, ordinal 1; decode antigo não quebra; render cai no dark).
- [x] Story V3 — UI-06/UI-07: a11y do Studio (headings, 48 dp, seleção anunciada, contraste) + revisão de copy.
- [x] Story V3 — VIS-07: renderer em `render/` (header/card/final/route/backdrop, arquivos <300 linhas); goldens passando sem mudança visual.
- [x] Story V3 — ENC-06: progresso/ETA multi-snapshot (0–10% mapa, 10–100% encode); ETA estável; cancelar apaga parcial.
- [x] Story V3 — QA-03/VIS-08: worker/coordinator cobertos e goldens restantes (light Essencial, 1 extra card/final, selo de km mais rápido).
- [x] Story V3 — MAP-07: low-RAM (`isLowRamDevice` → 1,25×, 2 keyframes) com teste unitário; validação em 4 GB fica para o aparelho.
- [x] Story V3 — ENC-02: parâmetro de 60 fps preparado (fps/bitrate por perfil comandam o encode); sem expor a opção "Suave" (depende de aparelho).
- [x] Story V3 — MAP-09: seam Protomaps (`StoryTileSource` documentada, OpenFreeMap ligado via Hilt, sem trocar a fonte).
- [~] Story V3 — DOM-09 (Sprint 3, fatia 1): `StoryRecordDetector` determinístico com testes; wiring (spec/badge/golden) pendente.
- [~] Story V3 — ENC-05/ENC-08: fatia 1 concluída em 14/11/2026 (receita como fonte única do estilo do mapa; reciclagem de bitmaps no worker/view model/exporter, pico estimado ~96–116 MB); falta medir pico e tempo no S24 Ultra e no mid-range 4 GB.
- [x] Story V3 — LIVE-3D (04/12/2026): `StoryCameraMode.CHASE` + `StoryReplayActivity` foreground com MapView em texture mode capturado frame a frame, câmera de perseguição pura (`StoryChaseCamera`), prédios extrudados, rota projetada pela `MapView.projection`, composição pelo mesmo `StoryFrameRenderer` e encode Surface. Codec de receita v3, cache de estilo v2, guarda low-RAM, progresso/cancelamento e capa/pôster. `AERIAL` continua no Worker. S24 validado pelo contrato da Activity (MP4/capa/pôster); revisão do fluxo tocando o Studio pendente.
- [x] Story — avatar corredor com sprite profissional (06/12/2026, pedido do usuário 0 a partir de referência runcut): GIF do ChatGPT convertido para `assets/story/runner_sheet.png` (tira 576×144, fundo removido, crop comum); `StoryRunnerSprites` (loader + ciclo determinístico + fallback) fiado no exporter offline (vídeo + capa), no replay CHASE e no preview do Studio; corpo sempre ereto em todos os modos (rotação pela direção revertida após o MP4 real mostrar o corpo "deitado" na rota). **Sprite direcional (mesma data):** arte nova do usuário 0 em 3 pranchas Gemini montadas em tira 576×576 de 4 linhas (costas/frente/perfil-dir/perfil-esq, perfil espelhado); `rowFor(bearing)` escolhe a linha pelo heading em espaço de tela — nunca gira a arte — e o CHASE mantém `bearingDeg = null` (câmera voa atrás). **Validado no aparelho em 07/12/2026.** **Sprite feminino (07/12/2026):** `runner_sheet_female.png` (mesmo pipeline, pares do perfil que se tocavam cortados em mínimos de densidade + limpeza de fragmentos); `assetPathFor(sex)` — só `FEMALE` troca a arte, resto/`null` mantém a atual; fiado no exporter offline (vídeo + capa), no replay CHASE e no preview do Studio via `sex` no estado da tela. **Validado no aparelho em 08/12/2026 (troca por sexo OK, sem regressão no masculino).**

**Descrição da feature (proposta inicial):**

Em cada treino ao ar livre realizado (com dados de GPS — GPX, TCX, FIT com posição), o usuário poderá importar o arquivo GPS e o app criará um vídeo curto, no formato de stories do Instagram (vertical, 9:16, curto), com uma animação mostrando o percurso feito pelo usuário no mapa. A cada km percorrido, a animação pausará automaticamente por aproximadamente 2 segundos e mostrará detalhes por km (pace, FC média, elevação, etc.), depois segue até o próximo km.

**O que ainda precisa ser definido com o usuário (planejamento maior):**

Antes de implementar qualquer linha de código ou decidir arquitetura, faremos uma sessão de planejamento com o Rafael para responder perguntas como:

1. **Formato e destino do vídeo:** o vídeo será exportado para a galeria do dispositivo, compartilhado diretamente no Instagram (via `ACTION_SEND`), salvo como rascunho no app, ou todos? Qual a duração máxima ideal (15s, 30s, 60s)?
2. **Fonte dos dados GPS:** a feature usará apenas arquivos importados (GPX, TCX, FIT), ou também poderá usar os dados já salvos no banco (Room) das atividades importadas anteriormente? Se usar do banco, como lidar com dados sem posição (corridas de esteira)?
3. **Design do vídeo:** quais detalhes devem aparecer no card de pausa por km? Pace, FC, elevação, cadência, calorias, ou apenas alguns? Há preferência por cores, fonte, posição do mapa no frame, legenda, ou overlay de texto?
4. **Renderização:** a animação será feita com Canvas Android (como os gráficos atuais), com uma biblioteca de vídeo (MediaCodec, FFmpeg, ou uma dependência externa), ou com um componente Compose que exporta frames? Há restrição de tamanho da dependência (AGENTS.md regra 8)?
5. **Performance e privacidade:** o vídeo nunca deve conter dados de localização real (regras de privacidade do projeto). A sanitização das posições já existe nos parsers, mas como tratar a rota no vídeo — mostrar o traçado real (mesmo sanitizado) ou uma versão estilizada/abstrata? O usuário quer que o vídeo seja totalmente offline?
6. **Quando acionar:** a tela de criação do vídeo apareceria automaticamente após importar uma atividade com GPS, como uma ação manual no detalhe da atividade (`P0-09`), ou em uma aba separada (ex.: "Stories" no shell)?
7. **Integração com o motor determinístico:** a feature não altera carga, prontidão ou prescrição; é apenas visualização/exportação. Confirmamos que nunca usará LLM para decidir o percurso, apenas para reescrever textos do overlay, se aplicável?

**Status atual:** proposta aceita para planejamento — **respostas consolidadas em 31/10/2026** (`ADR 0012`); **evolução aceita em 02/11/2026** (`ADR 0015` — mapa real `OSM` + `MapLibre`, frame final 3 s, logo `MeuCoach`); implementação condicionada a build verde e validação visual (`Roborazzi`).

**Decisões consolidadas (baseado nas respostas do usuário 0):**

- **Fonte de dados:** importação direta de arquivo GPS (`GPX`, `TCX`, `FIT`) no momento; futuro: treino iniciado pelo app com localização salva no banco.
- **Acionamento:** manual, no detalhe da atividade (`P0-09`), apenas quando há posição.
- **Design do vídeo:** card de pausa por km com `pace` + `FC média` + `kcal`; cores do design system (`lima` para destaque, `coral` para fisiologia); fonte grande; overlay elegante.
- **Duração:** padrão 30 segundos (compatível com stories); exportação para galeria + `ACTION_SEND` direto.
- **Renderização:** `Canvas` + `MediaCodec` (nativo Android SDK) com `Bitmap` de mapa estático (`ADR-0015`); nenhuma dependência externa grande hoje. `MapLibre` (`org.maplibre.gl:android-sdk`) entra no APK quando o mapa for implementado (`~3–5 MB`, `BSD-2-Clause`, justificado pela regra 8). Se a qualidade não atender ao objetivo de "postar com vontade", `ADR` futuro (`0016`) avaliará ajustes.
- **Rota:** mapa real (`OSM` via `MapLibre`) como background estático no vídeo (`ADR-0015`); traçado da rota animado por cima (`Canvas` + `PathMeasure`); local de partida marcado com emoji (`🏃`). A região é precisa porque usa o `bounding box` das coordenadas GPS do treino. Quando implementado, não será totalmente offline na exportação (exige rede para tiles `tile.openstreetmap.org`), mas não enviará dados pessoais para servidores.
- **Frame final:** novo segmento (`FINAL`, 3 s) após o percurso, com dados do treino (`distância`, `tempo`, `pace médio`, `FC média`, `kcal`) e branding `MeuCoach` (`nome` centralizado + logo opcional, já disponível como asset) (`ADR-0015`).
- **Integridade:** apenas visual/exportação; motor determinístico (`core:domain`) não afetado; LLM não decide percurso.
- **Privacidade:** posições nunca enviadas para servidores (o `bounding box` é calculado localmente; quando o mapa existir, só tiles `OSM` de uma região aproximada serão baixados, sem identificação). Sanitização já existente nos parsers (`P0-05`/`P0-06`) aplicada.

**Perguntas respondidas pelo usuário:**

1. Formato/destino: galeria + share direto (Instagram, etc.).
2. Fonte GPS: importação direta (futuro: treino pelo app).
3. Design: pace + FC + kcal.
4. Renderização: precisa de qualidade alta para motivar a postar → `Canvas` + `MediaCodec` escolhido.
5. Privacidade/rota: traçado real sanitizado, offline, design premium para chamar atenção.
6. Quando acionar: manual no detalhe (`P0-09`).
7. Integração: confirma apenas visual/export.

**Próximos passos antes de implementar:**
1. Validar se `Canvas` + `MediaCodec` atende à qualidade desejada com um protótipo simples (sem impacto no `core:domain`).
2. Se o protótipo não atender, criar ADR `0013` para avaliar dependência externa.
3. Definir testes de UI (`Roborazzi`) para o card de pausa e animação.
4. Adicionar ao `docs/PRODUCT.md` se for confirmado para a Fase 3.

### P3-06 · Arte PNG da rota (card transparente 4:5/1:1)

**Status:** concluída em 22/11/2026 (F2–F8 implementadas; spike de alpha e validação básica no aparelho feitos; ajustes finos de layout ficam para a spec visual final). Remediação da auditoria UI/UX em 23/11/2026 (P0–P2) e ADR 0060 (9:16 + layout + prévia fixa) implementados em 23/11/2026; validação no aparelho pendente.

Documentos: [`PRD_ARTE_PNG_ROTA.md`](archive/PRD_ARTE_PNG_ROTA.md), [`ADR 0058`](adr/0058-art-png-route.md) e [`AUDITORIA_ARTE_PNG_UI_UX.md`](archive/AUDITORIA_ARTE_PNG_UI_UX.md).

- [x] F1 — bugfix `localDate` no plano do Studio + regressão (22/11/2026).
- [ ] F0 — spikes: **alpha no Instagram: validado 22/11/2026, alpha preservado**; fontes (`hasGlyph`/`tnum`/700 medidos em Robolectric; no aparelho pendente) e preview 540/debounce (F5); spec visual 4:5/1:1 pendente.
- [x] F2 — domínio `ArtRecipe`/`ArtFormat`/`ArtFont`/`ArtColor` (22/11/2026).
- [x] F3 — 4 fontes novas + tokens/`McColors` + NOTICE + testes de glifo (22/11/2026).
- [x] F4 — `StoryArtRenderer` + goldens 4:5/1:1 + alpha por pixel (22/11/2026; posições finais aguardam a spec visual do F0).
- [x] F5 — aba Arte PNG no Studio + prévia + a11y (22/11/2026; export dos CTAs na F6, persistência na F7).
- [x] F6 — `GalleryImagePublisher` + salvar/compartilhar + reuso (22/11/2026; validação no aparelho pendente).
- [x] F7 — `ArtRecipeCodec` + `ArtRecipeStore` integrados + polimento (22/11/2026).
- [x] F8 — docs/DoD (22/11/2026; validação básica no aparelho pelo usuário 0).
- [x] P3-06.1 — remediação da auditoria UI/UX (23/11/2026): C1/C2/race do
  export, copy pôster × arte, spinner no CTA, contraste via casca, swatches
  a11y, 360 dp/200%, limite de extras, prévia/scroll, erro amigável + cache;
  goldens dark/light/200%. Validação no aparelho pendente.
- [x] P3-06.2 — ADR 0060: 9:16 transparente aditivo (1080×1920), layout
  comum (distância ~10% menor, ritmo/tempo à direita, extras abaixo, sem
  rodapé) e prévia fixa com controles rolando; goldens 4:5/1:1/9:16 e
  200% (23/11/2026; gates verdes, validação no aparelho pendente).

### P3-07 · Arte com foto (Story Studio)

**Status:** F0–F8 concluídas em 24/11/2026. Validação física/memória no aparelho pendente com o usuário 0.

Documentos: [`PRD_ARTE_FOTO_EDITOR.md`](archive/PRD_ARTE_FOTO_EDITOR.md) v0.3, [`ADR 0061`](adr/0061-art-photo-studio.md), [`ADR 0058`](adr/0058-art-png-route.md) e [`ADR 0060`](adr/0060-art-png-9x16-layout.md).

- [x] F0 — PRD v0.3 + ADR 0061 + spec de layout/ownership/crop/scrim/9:16 (23/11/2026).
- [x] F1 — domínio: `ArtPhotoCrop.resolve`, `ArtLayoutSpec`, `ArtPlanFingerprint`, validações e key com fingerprint (23/11/2026; 1.311 testes de domínio, Kover 96,77% de linhas, `assembleDebug`/`spotlessCheck`/detekt verdes).
- [x] F2 — codec de estilo v2 + migração v1→v2 + `ArtRecipeStore` style-only + fallback por campo (23/11/2026; codec/store e `*Art*` verdes; `:app:koverVerify` com 1.345 testes e 0 falhas após reexecução do flake conhecido).
- [x] F3 — foto: `ArtPhotoCodec` v1, importer EXIF/3072/q90 atômico, store por atividade, loader 540/1080 por região e órfãos (23/11/2026; 1.397 testes do app, 0 falhas, Kover 81,44%; `androidx.exifinterface` 1.4.2).
- [x] F4 — renderer: `ArtLayoutEngine` medido, templates TOP/CENTER/BOTTOM, `textScalePercent` 80–130, offsets/clamp por bloco, safe area 9:16 Photo, scrim 58%, JPG q92 e goldens (23/11/2026; transparente do ADR 0060 intacto, 1.423 testes do app, Kover 81,67%).
- [x] F5 — UI Studio: toggle, cards, crop acessível, copy por modo, estados e 200%/360 dp (24/11/2026; ViewModel + UI + `effectiveOffset` + photo warnings + goldens `art-studio-tab-photo-*`; export PHOTO stub neutro, JPG real em F6).
- [x] F6 — export/share: `publishJpg`, `artPhoto`, key com fingerprint, reuso/URI e cache PNG+JPG (24/11/2026; JPG q92 1080, `Stale` pré-publicação, salvar sempre novo, poda PNG+JPG em 8; 1.481 testes do app, Kover 79,38%, goldens intactos).
- [x] F7 — ciclo de vida: reset (`DataResetCoordinator` + `clear()` + `invalidate()`), deleteActivity (foto + invalidação best-effort), órfãos no startup (`ArtPhotoStartupSweeper`), toggle/remover/reset com privacidade (24/11/2026; 1.492 testes do app, 0 falhas; goldens intactos).
- [x] F8 — docs/DoD e validação (24/11/2026; gates isolados verdes, DoD §9 conferido, aparelho como checklist do usuário 0).

### P3-08 · Ajustes pós-aparelho da Arte com foto

**Status:** concluída em 24/11/2026 (pedidos do usuário 0 após teste no celular; validação dos novos valores no aparelho pendente).

- [x] Segmento Vídeo|Arte esconde ao rolar e volta no topo (AnimatedVisibility, scroll hoistado, reset na troca de aba).
- [x] Rota Topo/Base menor em 4:5 e 9:16 (`MAX_ROUTE_SIDE` = 640; 1:1 inalterada).
- [x] Margem inferior maior no transparente (`BOTTOM_MARGIN` = 150; 9:16 Photo mantém 340).
- [x] Posicionamento livre: clamp do nudge na região livre (`NUDGE_MARGIN` = 32), templates na safe area.
- [x] Snackbar de confirmação/erro no Salvar JPG/PNG (inline existia abaixo da dobra).

### P3-09 · Crash da prévia + alcance do nudge (aparelho)

**Status:** concluída em 24/11/2026 (2 quedas pegas via adb no S24 Ultra; re-teste do gesto no aparelho pendente).

- [x] Crash `Canvas: trying to use a recycled bitmap` corrigido (prévia não recicla bitmap em exibição; GC recolhe).
- [x] `ArtOffset` até ±1 com clamp box-aware (extras/ritmo alcançam a borda direita; on-screen garantido).

### P3-10 · Prévia fixa na aba Vídeo (paridade com a Arte)

**Status:** concluída em 24/11/2026 (pedido do usuário 0; validação no aparelho pendente).

- [x] Prévia do vídeo fixa no topo, controles rolando abaixo (mesmo modelo da arte; imagem adaptativa 120–300 dp).

### P3-11 · Quatro traçados da rota no Studio

**Status:** concluída em 24/11/2026 (pedido do usuário 0; validação visual no aparelho pendente).

- [x] `StoryRouteStroke` (`SOLID`, `NEON`, `DASHED`, `DOTTED`) em `StoryRecipe`/`ArtRecipe`, compartilhado por vídeo, capa, pôster, arte transparente e foto (ADR 0062).
- [x] Renderers: casca + base com o mesmo padrão; neon só no trecho percorrido do vídeo; fase contínua nos runs de zona; pôster sem halo contínuo no tracejado.
- [x] UI: card “Traçado” na aba Vídeo e seção “Estilo do traçado” na Arte, com TalkBack e 48 dp.
- [x] Persistência: `StoryRecipeCodec` v2 e `ArtRecipeCodec` v3 tolerantes; `SOLID` em receitas antigas.
- [x] Goldens: `art-png-4x5-{neon,dashed,dotted}.png`, `art-photo-4x5-dashed.png`, `story-map-dashed-dark.png`, `story-studio-route-strokes-dark.png`; `story-studio-*`/`story-frame-*` sem mapa regravados com a base `textTertiary` (prévia/offline legível).

### P3-12 · Arte sem GPS, modelo Empilhado e scrim opcional

**Status:** implementada em 01/12/2026 (ADR 0075; validação no aparelho pendente).

- [x] Domínio: `StoryPlanCalculator.calculateWithoutRoute` (resumo sem rota/splits), `ArtTemplate.STACK`, `ArtScrimMode`/`ArtRecipe.scrim`, offset de marca e constantes do modelo; codec v5 tolerante.
- [x] Layout/renderer: coluna compacta, marca logo após a rota e móvel (`ArtBlock.BRAND`), `CENTER`, ícone `directions_run` sem GPS, scrims condicionais; goldens `art-png-4x5-stack`, `art-png-1x1-stack`, `art-png-9x16-stack`, `art-png-4x5-no-gps`, `art-png-4x5-stack-no-gps`, `art-photo-4x5-stack-noscrim`.
- [x] VM/UI: `artPlan` separado do plano do vídeo; CTAs habilitados sem GPS com legenda; controle “Com scrim / Sem scrim”; preview/a11y e test tags; goldens de estúdio.
- [x] Testes: domínio/layout/renderer/codec/VM/UI; `:core:domain:test` e `:app:testDebugUnitTest` verdes.

### P3-13 · Share direto como figurinha no Instagram Stories

**Status:** implementado em 01/12/2026 (ADR 0076; botão oculto até configurar um Facebook App ID; validação no aparelho pendente).

- [x] Contrato `com.instagram.share.ADD_TO_STORY` com `interactive_asset_uri`, cores `#08090B`, `source_application` via `BuildConfig.INSTAGRAM_APP_ID` e FileProvider `cache/art/`.
- [x] `BuildConfig.INSTAGRAM_APP_ID` por `-PinstagramAppId`/`INSTAGRAM_APP_ID`; `<queries>` do pacote; botão só com App ID + Instagram instalado + fundo transparente.
- [x] Fluxo `ArtShareTarget.INSTAGRAM` no VM/UI, abertura única e fallback no chooser; “Tentar novamente” preserva o alvo.
- [x] Testes do intent, configuração e UI; FileProvider fica como gate de aparelho por instabilidade do Robolectric.

---

## Backlog de apresentação (Fase 3)

Itens levantados na verificação visual de 03/11/2026. Não bloqueiam o MVP e ficam para a próxima sessão de UI.

| ID | Item | Status |
|---|---|---|
| U-01 | Consistência de termos: “HRV” vs “variabilidade”, “SpO2” vs “SpO₂” e rótulo de fuso (“Fortaleza”) quando a cidade é “Natal”. | Concluído em 13/11/2026 |
| U-02 | Check-in em uma linha: “Check-in feito hoje” com resumo curto, sem repetir “Você pode revisar”. | Concluído em 13/11/2026 |
| U-03 | Contextualizar a confiança do plano (“Plano · confiança baixa”) para não competir visualmente com a confiança da prontidão. | Concluído em 13/11/2026 |
| U-04 | Revisar Tendências e o detalhe da atividade com uma corrida importada (cards, gráficos, splits e zonas). | Pendente — depende de uma importação real |
| U-05 | Perfil → Saúde e dados: explicar o Health Connect, mostrar o estado real da conexão e separar backup de importação de métricas. | Concluído em 03/11/2026 |
| U-06 | Prontidão sem nome de cor: títulos **Alta/Moderada/Baixa** no gauge e no histórico. | Concluído em 04/11/2026 |
| U-07 | Voltar para Hoje depois de Tendências (inclusive entrando pelo card) sem reabrir a aba anterior. | Concluído em 04/11/2026 |
| U-08 | Foto do cabeçalho da Hoje abre o Perfil. | Concluído em 04/11/2026 |
| U-09 | Explicar a carga de treino (Base, Fadiga, Balanço, Carga, Aumento e Variedade) e corrigir o TRIMP para minutos. | Concluído em 04/11/2026 |
| U-10 | Tutorial Fase A: back nativo, progresso acessível, CTA estável, layout ancorado, strings e permissão de notificação contextual. | Concluído em 05/11/2026 |
| U-11 | Tutorial Fase B: 3 cenas com plano/prontidão reais, primeiro passo dinâmico e checklist “Complete seu setup” no Hoje. | Concluído em 05/11/2026 |
| U-12 | Tutorial Fase C: primeira vitória, dicas contextuais únicas, medição local exportável e versionamento do tutorial. | Concluído em 05/11/2026 |
| U-13 | Aplicar o padrão de `DESIGN_SYSTEM.md` §7.3 a todos os campos de data/duração: unificar a máscara de data, migrar tempo alvo do onboarding e data/tempo da Calibração. | Concluído em 11/11/2026 |
| U-14 | Meta de prova sem data: explicar no Perfil e no plano que não há redução de volume antes da prova, sem usar “taper”. | Concluído em 12/11/2026 |

### Ciclo 5 — Conteúdo: vocabulário, voz e texto do motor (ADR 0071)

**Status:** decisão tomada em 27/11/2026; F1 (gate) concluída em 27/11/2026,
F2–F9 concluídas; Ciclo 5 encerrado.

A auditoria completa de UX Writing (`docs/archive/AUDITORIA_UX_WRITING_2026-11.md`)
encontrou 39 linhas críticas e 80 de melhoria em todo texto visível. O jargão não
nasce na UI — nasce no motor: `rationale`, `detail` e `unlockHint` são produced
pelo motor e exibidos no card do dia e no sheet “Por que este treino?”. Por
isso, cada fatia toca `core:domain` **e** a UI correspondente.

**Fora do escopo desta fase:** títulos de sessão **não** são renomeados. `Longão`,
`Fartlek`, `Pace de prova`, `Subidas`, `Intervalado`, `Rodagem` e `dose pequena`
foram aprovados pelo usuário 0 em 21/11/2026 e ficam (`DECISIONS.md`
§Decisões de produto). O registro coloquial do Coach **também** fica: a gíria é
desejada, e o produto inteiro fala do mesmo jeito, sem camada de tradução.

- [x] **F1 · Gate automatizado.** `forbiddenVocabulary` em 5 goldens de plano
  (`per-horizon` verificado em todos os blocos — general/peak/conservative/
  noRace —, não só `noRace`) e testes de catálogo (`ExplanationCatalog`,
  `QualityGate`, `SessionLibrary`, `SessionBriefingEngine`,
  `StoryVerdictCalculator`, `RacePace`, `WorkoutRecommender`) e de UI
  (`strings.xml`, `ReadinessLabels`, `ProfileLabels`, `CoachNextLabels`,
  `RacePredictionBlock`, `WeeklyReviewFormat`, labels do Coach), com baseline
  explícito de 91 + 39 violações. Prova: remover uma linha do baseline quebra
  o teste com a origem, o termo e o trecho.
- [x] **F2 · Motor — rationale do plano semanal.** `WeeklyPlanGenerator`: enum de
  fase com mapper explícito (`Base`/`Construção`/`Pico`/`Semana de prova`/
  `Recuperação`), “taper”, “ACWR”, “monotonia”, “strides”, “bloco”,
  “mesociclo”, “Qualidade planejada/movida” e “micro-dose” em fala de
  corredor. `ENGINE_VERSION` `v10`; goldens de plano regravados;
  `forbiddenTitles` por cenário preservados; `Longão` inalterado.
- [x] **F3 · Motor — gate de qualidade e catálogo de regras.** `QualityGate`
  (`detail`/`unlockHint` em fala de corredor: carga dos últimos 7 dias,
  variedade, carga concentrada, índice de aptidão/FC no limite, treino forte)
  e `ExplanationCatalog` (16 títulos de regra + 2 de evidência).
  `daily-prescription-v8`; goldens do dia regravados; 19 linhas do baseline
  removidas; `Longão`/`dose pequena` inalterados.
- [x] **F4 · Motor — títulos, blurbs, briefing e estrutura.** `SessionLibrary`
  (6 blurbs em fala de corredor, títulos aprovados mantidos),
  `SessionBriefingEngine` (`Siga o ritmo da etapa`, `o ritmo é só referência`,
  `session-briefing-v2`), `WorkoutStructure` (`ritmo atual de 5 km/10 km/meia/
  maratona`), zona no briefing (`Intensidade` + `Fácil (Z2)` /
  `Moderado a forte (Z3–Z4)` / `Forte (Z5)`) e `WorkoutRecommender`
  (`treino forte de hoje`). `weekly-plan-v11` + `daily-prescription-v9`;
  fixture `plan-upgrade` regenerado (`Rodagem de …`); 18 linhas do baseline
  removidas; `Longão`/`dose pequena`/`Pace de prova` inalterados.
- [x] **F5 · Motor — prova, level e story.** `RacePace` (nota do `RACE_PACE`:
  `ritmo`, `treino forte`, `índice de aptidão`, `teste de 30 min`), `LevelGraduationEngine`
  (`Carga …`, `Variedade …`, `Calibração por prova/treinos recentes`, `... confirmado por
  uma corrida`), `InitialExperienceSuggester` (sem sigla) e `StoryVerdictCalculator`
  (`Ritmo acima/abaixo do planejado`, `Longão mais forte/leve que o planejado`,
  `Treino forte ...`, `Corrida leve bem feita`, `corrida leve/treino forte de X min`).
  `weekly-plan-v12`; domínio zera (29 linhas do baseline removidas, 0 + 39 na UI);
  `Longão`/`Pace de prova` inalterados.
- [x] **F6 · UI — Coach.** Voz sem nome interno: `CoachFallbackLabels`
  (`ritmo é o app que prescreve`, `direto/só com o que tá/não conferi no app`),
  saudação única `Oi! Bora ver o que importa?` (`CoachOpeningLabels` +
  `CoachScreen`), `tudo certo` (`CoachScreen`), `resumo do seu plano`
  (`CoachViewModel`), `vindas do app` (`CoachHistoryCard`), `Consultando seu
  plano…` (`CoachNextCard`), `Boa! Treino concluído.` (`CoachDoneLabels`),
  `Volume: N min planejados · N min feitos` (`CoachReviewCard`),
  `O treino forte volta…` + `Leve conservador` + `Prontidão alta…`
  (`CoachNextLabels`), `Índice de aptidão…` + `O ideal é 80%` + `prontidão
  baixa` (`CoachProgressLabels`). 32 linhas do baseline da UI removidas
  (7 F7 restantes); **gíria do Coach intacta**; `[OK]` mantidos.
- [x] **F7 · UI — Tendências, Perfil, Previsão, Atividades, Level.** `LevelGraduationViewModel`
  (`Carga…`, `Variedade acima de 2,0…`, `não está baixa`, `confirmados por uma
  corrida`, `recente válida`), `LevelGraduationCard` (títulos legíveis + `Ver
  fontes e detalhes técnicos` colapsado), `RacePredictionBlock` (`ritmo do
  plano`, `forma recente`, `meta dentro da sua previsão atual`, `Sem calibração
  recente`), `RaceEventCard` (ritmo, `0 a 59`), `TodayScreen` (`INTENSIDADE` +
  `Fácil`, pill `últimos 7 d vs. 4 semanas`, `42/7 dias`, `recuperação (base −
  fadiga)`, check-in com fadiga/estresse, muros reduzidos), `TodayExplanation`
  (`1 a 10`, `não foi medida`, `acima/abaixo da sua média`, confiança em 2
  blocos), `TrendsScreen` + `WeeklyReviewFormat` (`confirmadas por corrida`,
  `não contam para aumentar o volume`, `Treino forte: N planejado(s), N
  ajustado(s) para fácil`), Perfil (`Meta/Data da prova`, `Coach`, tutorial),
  Atividades (`Corridas`, `trechos por km`, `passos/min`), mapa/relevo sem
  marca, onboarding/tutorial em fala de corredor, `strings.xml` com siglas por
  extenso. 21 goldens Roborazzi regravados; baseline da UI zerada; `[OK]` mantidos.
- [x] **F8 · UI — bugs literais e muros de texto.** `DataManagementScreen`
  (plural `1 dia`/`N dias`, `dados brutos de cada corrida`, parágrafo de
  exclusão em ~30 palavras + `O Health Connect não é alterado.` separado,
  `sem rastreamento de uso`), `DataManagementViewModel` (resumo de exclusão
  com plural real — mesmo bug, mesma fatia), `TodayViewModel` + `CheckInScreen`
  (`Recuperação N/20` com escala explicada), `HealthMetricsContent` (vazio em
  2 blocos), `CheckInScreen` (`Dor muscular`), `DailyMetricsCsvParser`
  (sempre pt-BR: `Valores inválidos.` em vez do `it.message` em inglês).
  2 goldens regravados; `[OK]` e F9 intactos.
- [x] **F9 · Fechar o gate.** Baseline removido (`content-vocabulary-baseline.txt`
  apagados no domínio e na UI); `VocabularyGate`/`UiVocabularyGate` sem
  baseline, falhando em qualquer violação; lista negra cheia ativa no `check`.

Decisões: `docs/adr/0071-content-vocabulary-and-voice.md`. Vocabulário
canônico: `docs/GLOSSARY.md`. Lista de trabalho com arquivo e linha:
`docs/archive/AUDITORIA_UX_WRITING_2026-11.md`.

**Fora de escopo desta fase:** nenhuma regra fisiológica, limiar, alvo, volume
ou critério de qualidade muda. Nenhuma migração de schema: o texto já
persistido mantém a redação antiga (ADR 0071 §2.7).

## Fase Começo — Fase A (ADR 0087, 14/12/2026)

- [x] **A1 · Entrada:** pergunta funcional, opt-in em DataStore, triagem PAR-Q+ adaptada de 4 perguntas (informativa, sem bloqueio) e persistência com data/versão.
- [x] **A2 · Plano:** `StartToRunLadder` + `StartToRunWeekGenerator`, `BlockKind.WALK`/recovery WALK, fit 15–35 min, mínimo 15 só no Começo, sem qualidade/longão/strides.
- [x] **A3 · Dia/conclusão:** card/briefing sem pace/FC, RPE com âncoras e 48 dp, gate de calibração, calor self-report→caminhada, copy de “tempo total” no detalhe e modo sem relógio.
- [x] **A4 · Guards:** `PlanReplanner`/`PlanUpgrade`/`CycleOverview`, `NO_PLAN` walk-run, `weekly-plan-v15`, regressão do usuário 0.
- [x] **A5 · Ciência/docs:** `SPORTS_SCIENCE` §3/§13/§14, `PRODUCT`, `ARCHITECTURE`, `TESTING`, `DECISIONS` (0087 aceito).
- [x] **A6 · Distribuição/piloto:** protocolo de 4 semanas, critérios de parada, APK em Google Drive com keystore estável fora do repo.
- [x] **A7 · Coach Começo:** contexto de estágio (DataStore), fato `TRAINING_STAGE`, prompts versionados (v4), guards/progresso/revisão/apply/análise sem longão/qualidade/calibração/pace/FC, “tempo total” para elapsed e testes.
- [ ] **Piloto de 4 semanas:** ≥8/12 sessões, sem lesão que interrompa, entende o plano e quer continuar; decisão de Fase B só depois.

**Fora da Fase A:** `GUIDED`/FGS/TTS/`runningSec`/Room v30 (o v29 foi consumido pela limpeza de sono legado da T-28)/projeção GUIDED, `ExerciseSession`/GPS/BLE, OAuth/backend por app e a guarda elapsed × `runningSec` (Fase B, auditoria A-01).

## Backlog técnico

| ID | Item | Quando |
|---|---|---|
| T-01 | Convention plugins Gradle | quando houver > 6 módulos |
| T-02 | Detekt + baseline — **concluído em 13/11/2026**: bloqueante em `check` nos 5 módulos, `config/detekt/detekt.yml` compartilhado, `maxIssues: 0`, baseline por módulo e gate restrito a fontes de produção | Fase 1 |
| T-03 | Kover para Android modules — **concluído em 13/11/2026**: `core:data` gate em 85% linhas (medido 85,15%) e `:app` em 78% (medido 78,44%); política de subir, nunca baixar | Fase 1 |
| T-04 | Property-based tests (Kotest) | Fase 1 |
| T-05 | Fuzz leve do parser FIT — **concluído em 13/11/2026**: `FitParserFuzzTest` determinístico sobre os 4 fixtures reais + lixo aleatório, contrato de superfície de erro controlada, sem dependência externa | Fase 0/1 |
| T-06 | Export JSON e "apagar todos os dados" na UI — **concluído em 03/11/2026**; ZIP descartado (os arquivos brutos não ficam guardados); o reset também zera a marca d'água do Health Connect | Fase 1 |
| T-07 | Migração para MapLibre | Fase 2 |
| T-08 | i18n (pt-BR base, en futuro) | Fase 2 |
| T-09 | Fuso e cidade em lista fixa do Brasil: avaliar campo livre ou lista completa | Fase 2 |
| T-10 | Gate de goldens estável: `CartesianChartModel` síncrono no Vico e `ChartRenderTest` com asserção de pixels; sem flake em 5 execuções sob carga | **Concluído em 12/11/2026** |
| T-11 | Importação resiliente (BUG-11): job terminal garantido, retry limitado a falhas transitórias, reconciliação de jobs interrompidos e notificação de falha sem job | **Concluído em 12/11/2026** |

## Critérios de saída do MVP

A capacidade está entregue; a aceitação final depende de **dois critérios separados**, ambos abertos: P1-12 e a validação em aparelho. Nenhum deles é substituível por teste JVM e nenhum é declarado concluído por este documento.

- [x] Importa FIT/TCX/GPX e deduplica.
- [x] Abre detalhe com gráficos e splits.
- [x] Calcula carga e prontidão com confiança.
- [x] Prescreve a semana e o treino do dia com rationale.
- [x] Funciona offline e sem conta (exceto tiles do mapa do story, opt-in).
- [x] Exporta e apaga todos os dados (T-06; lixeira de 7 dias e reset com época).
- [x] Testes verdes, cobertura ≥ 85% no domínio (97,56% de linhas).
- [x] Nenhum dado real no repositório (fixtures sanitizadas/sintéticas).
- [ ] **P1-12:** validação E2E com 4 semanas de uso real, ajuste de pesos e paces.
- [ ] **Validação em aparelho:** checklist GEN-05/Fatia 8 com o usuário 0 — revogação em voo, retry de exchange antigo, pergunta médica, E14/E18, Story `PreparingMap`/prévia, fonte 200%, TalkBack do segmento e `McTextButton`; registrar aparelho, data, cenário e resultado.
