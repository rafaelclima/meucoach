# Prompt de continuação — CP-08 (eval final + deploy/smoke + aceite) — 26/12/2026

Use este texto como prompt inicial da próxima sessão no OpenCode.

---

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose, Hilt,
Room, proxy Ktor), no repositório `/home/rafaellima/Projects/meucoach`, branch `dev`. Continue o
plano do Coach Livre com DeepSeek **uma fatia por sessão**; você não é o auditor. Não atravesse
gate. Nesta sessão execute **somente CP-08 — eval final + deploy/smoke do proxy no Dokploy +
aceite do usuário 0** — **sem iniciar o flip do default, CP-06b (`CHAT_SUMMARY` gerado) nem CP-09
(limpeza/docs finais/`install.sh`)**. O default do Coach Livre continua **LOCAL** até o flip nomeado
posterior ao CP-08 verde + aceite explícito (P0-2); nenhuma chamada de nuvem sai do aparelho sem
preferência AUTO persistida + consentimento DP-16 versionado + proxy configurado;
`DEEPSEEK_API_KEY` nunca no app/APK/`BuildConfig`/`install.sh`/repo/log/prompt (o app só conhece
`COACH_PROXY_URL`/`COACH_PROXY_TOKEN`; a chave fica só no ambiente do servidor do proxy); nenhuma
chamada paga em teste/CI; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` continuam intocados até
CP-09; commits somente com pedido explícito do usuário 0. **Sem deploy real, smoke real, aparelho e
opt-in/custo autorizado, não declare CP-08 verde: pare no gate e registre pendência/honestidade.**

**Estado inicial a reconfirmar (não assuma):** rode `git rev-parse HEAD`, `git status --short` e
`git log --oneline -5`. O HEAD esperado é o commit que concluiu CP-07
(`feat(coach): adiciona guardião determinístico D-03 no caminho pago (CP-07)`), branch `dev`,
árvore limpa (este prompt deve estar rastreado nesse commit). Se houver WIP alheio novo, preserve-o
e não o commite junto.

**CP-07 já entregue no app (base desta fatia):**
- **Guardião determinístico D-03 (`core/domain/.../chat/CoachGroundingGuard.kt`):** módulo puro
  Kotlin/JVM sem Android/Room/rede/LLM; saída fechada `Approved`/`NeedsRepair(report)`/
  `Suppressed(text, removedSentences, totalSentences, closingAppended)`/`EmptyAfterSuppression`;
  flags/relatório só com classes/contagens (`PACE`, `TIME`, `DISTANCE`, `HEART_RATE`, `SLEEP`,
  `CHECK_IN`, `RPE`, `LOAD`, `PERCENT`, `MEASURE`, `DATE`; `UNSUPPORTED_PERSONAL_NUMBER`/
  `UNSUPPORTED_ROUNDING`), `toString` sem texto/valores; `SUPPRESSION_CLOSING` determinístico;
  `repairInstruction(report)` curta/determinística só com contagem e classes; sem o validador
  semântico legado. Normaliza equivalências (pace relógio↔s/km↔min/km, sono h/min↔min, km↔m,
  tempo h:mm:ss/h:mm/min↔s, FC/bpm, check-in frações↔percentual/RPE, vírgula/ponto/milhar ambíguo,
  arredondamento só com marcador explícito 5%, faixas que envolvem valor lastreado, datas por
  fatos/pergunta/âncoras); `null`≠0; `failed` excluído e `truncated` só o trecho disponível; resumo
  nunca fato; pergunta/`calculate`/didáticos/conselhos permitidos; alta precisão. **Meta
  pré-registrada:** `CLEAN_FALSE_POSITIVE_TARGET = 0.05` (**≤5% dos limpos com qualquer
  supressão**); corpus sintético limpo 14/14 aprovado; **o eval real mede essa taxa no CP-08 e não
  pode afrouxar a meta depois de medir**. Reconhecido: o guardião numérico não cobre janela/
  referente/ferramenta errada (classes medidas separadamente no eval).
- **Fatos:** `CloudGroundingFacts.contextDates: Set<String> = emptySet()` opcional validado ISO
  (hoje/ontem/segunda do snapshot dinâmico sem nome), compatível com CP-02.
- **Engine pago (`DeepSeekCoachLivreEngine` + `CoachLivreGroundingTurn`):** turno final bufferizado
  (P0-1) passa pelo guardião **antes** de qualquer `Generating`/`TextDelta`/`Done`; texto de rodada
  de tool nunca vira `TextDelta`. Divergência → **1 reparo** no mesmo protocolo fechado `messages`
  (base+passback+`Assistant` bufferizado+`User` com instrução curta), contando +1 rodada/request,
  respeitando `fitsInBudget`/deadline compartilhado/4 rodadas/8 chamadas, sem executar tools no
  reparo nem reparo recursivo, `trace`/`facts`/`factsTruncated` intactos e `usage` do reparo
  acumulado; reparo pulado por teto/budget/deadline → supressão determinística; falha/timeout/erro/
  parse/`finish_reason` anormal/texto vazio do reparo → `Error` tipado sem parcial/`Done`;
  cancelamento → `Cancelled` sem texto/`Done`; divergência persistente → supressão por frase + fecho
  determinístico (tudo suprimido → `Error(INFERENCE)` sem texto/parcial/`Done`), único `Done`/
  `Generating` e proveniência real do modelo que respondeu. Logs só estruturais
  (`guard=approved|needs_repair|repaired|needs_repair_after_repair|suppressed|empty_after_suppression`,
  `repair=attempt|skipped reason=round_limit|budget|deadline|failed`, contagens/classes/rodadas/
  tokens/cache), nunca payload.
- **Contexto/cache (CP-06a):** `CloudContextPlanner`/`CloudContextBudget` com defaults 32.000
  tokens, 3,5 chars/token declarados, reserva 1.200, margem 500, overhead 8; prefixo estável
  byte-reprodutível (system fixo + histórico cronológico + snapshot sem nome só no fim + pergunta
  atual nunca cortada), corte oldest-first, orientação determinística `get_chat_history` com
  `historyIncluded`/`historyDropped`, resumo `CHAT_SUMMARY` contexto-nunca-fato, entrada inicial e
  passback checados contra o budget em todas as rodadas; `usage` real do `done` (`promptTokens`/
  `completionTokens`/`cacheHitTokens`/`cacheMissTokens`/`totalTokens`, latência) logado só
  estruturalmente. Cache é best-effort, nunca prometido 100%/TTL; retenção no provedor é
  **desconhecida** (DP-18). A taxa exata chars/token segue **NÃO VERIFICÁVEL** até o CP-08 medir
  `usage` + chars/request — meça e registre sem inventar precisão.
- **Roteamento/consentimento (CP-05a/b):** default persistido **LOCAL**; `AUTO` só chama nuvem com
  preferência AUTO persistida + ativação DP-16 v1 + proxy configurado; `LOCAL` nunca constrói/chama
  nuvem; fallback nuvem→local só antes do primeiro `TextDelta`/`Done` e só em
  `MODEL_UNAVAILABLE`/`TIMEOUT`/`INFERENCE` (nunca `CONTEXT_OVERFLOW`/`BUSY`/`Cancelled`; após
  delta/Done falha vira `Error`/`Cancelled` sem parcial), sonda local sem inferência condenada,
  deadline compartilhado 60s dividido (fatia nuvem 30s + restante local); badge
  “Na nuvem · DeepSeek” independente do catálogo local.
- **Proxy rota `/api/v1/coach/livre/chat` (CP-03):** NDJSON streaming
  `text_delta|tool_calls|done|error`, DeepSeek-only, `X-Coach-Token`, modelo/tools/thinking
  disabled/`max_tokens`/temperature pinados no servidor, validação/denylist/limites derivados do
  contexto 32k+tools+envelope, rate limit por rodada+`Retry-After`, timeouts de inatividade/total,
  parser SSE com `usage` no último chunk e 6 `finish_reason`, cancelamento propagado, teto de custo
  por resposta (DP-20)/budget/alerta e logs estruturais sem payload; envs em `.env.example`/
  `docker-compose.yml`/`RUNBOOK.md`. **Deploy/smoke do proxy ainda pendentes — pré-condição
  operável desta fatia.**
- **Estado de testes/goldens:** **4.875 `@Test` canônicos** (`app` 2.500; `core:domain` 1.767;
  `core:data` 387; `core:model` 75; `core:coach-contract` 30; proxy 116) e **208 goldens**;
  `check` verde em 1m37s (226 tarefas; rodada anterior só com flake pré-existente
  `CoachLivreChatViewModelTest` provado isolado em 9s), `:core:domain:check` 9s (Kover/detekt/FIT
  93,01%), `spotlessCheck`/`:app:assembleDebug`/`verifyRoborazziDebug --tests "*ScreenshotTest"`
  (208 goldens bytes-idênticos)/`check_docs`/`git diff --check` verdes; o commit CP-07 é o HEAD
  desta sessão. Nenhuma chamada paga foi feita no CP-07.

**Premissas que continuam valendo:** default **LOCAL** até o flip nomeado pós-CP-08 + aceite
(P0-2); AUTO só pode chamar nuvem com preferência persistida + DP-16 aceito + proxy configurado;
`DEEPSEEK_API_KEY` nunca no app/APK/`BuildConfig`/`install.sh`/repo/log/prompt (só no ambiente do
servidor do proxy; o app só conhece `COACH_PROXY_URL`/`COACH_PROXY_TOKEN`); motor determinístico
continua a única autoridade de treino/plano/carga e o guardião **não** decide treino nem cria regra
nova; as 15 tools continuam read-only; `reasoning_content` nunca exibido/persistido/logado; sem
schema Room novo; sem dependência nova; sem dado real de saúde/segredo em repo/CI/log/prompt;
sem chamada paga em teste/CI — o eval final pago é **opt-in explícito do usuário 0**, fora do CI,
com custo estimado antes de rodar e relatório só com agregados; `COACH_LOCAL_ROUTING`/
`localRoutingBuildEnabled` intocados até CP-09; `core:coach-contract`, `infra/coach-proxy` (código/
contrato), `core:data`, motor/prescrição e `SPORTS_SCIENCE.md` sem mudança nesta fatia; logs
sempre estruturais (sem pergunta/resposta/prompt/argumentos/resultados/números crus/token/
reasoning); goldens 208 bytes-idênticos salvo revisão visual justificada e registrada; commits só
com pedido explícito do usuário 0.

**Leituras obrigatórias antes de executar/editar (nesta ordem):**
1. `AGENTS.md` — regras vigentes (camadas puras, motor determinístico, read-only, sem
   `fallbackToDestructiveMigration`, privacidade, Definition of Done, Context7 antes de API nova,
   design system quando houver UI).
2. `docs/PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — item **14. CP-08** e premissas
   P0-1..P0-4 (destaque P0-1 buffer/TTFT pós-guarda e P0-2 default LOCAL até o flip).
3. `docs/adr/0099-coach-livre-deepseek-cloud.md` — §2.3 (buffer/guardião/roteamento/fallback),
   §2.5 (DP-16..DP-20: consentimento, waiver single-tenant, retenção desconhecida, ameaça/rotação
   do token, teto de custo), §2.6 governança de gates, §3 (cessação do soak), §4 supersessão, §6
   riscos/limitações (classes janela/referente/ferramenta errada), **§7 CP-08** e DP-01/DP-09/
   DP-14/DP-15.
4. `docs/adr/0097-coach-livre-local-first-tools-open-chat.md` — D-03/D-06/D-11/D-14/D-15 e limites
   D-01/D-02 (inalterados).
5. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — P1-5 (repetições/rater/n/ordem/
   empate pré-registrados; não confundir variância com 1 run), P1-10 (deploy Dokploy + smoke como
   pré-condição operável; senão o eval mede fallback, não DeepSeek), P1-2/P1-3 (timeout/rate/body/
   custo com multiplicador de rodadas), P1-9/P1-12 (cache por `prompt_cache_hit_tokens`; nome via
   tool, não snapshot), P0-1/P0-2 e a orientação do CP-08: fallback separando “local respondeu” de
   “erro tipado honesto”, meta numérica de falsos positivos do guardião.
6. `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — §5.7 (guardião; expectativas e classes NÃO
   cobertas pelo guardião numérico), §8 **CP-08** e CP-09, §9.1/§9.2 (corpus/gates §9.2
   pré-registrados), §10 (rollout/rollback), §11 (riscos), §13 (critérios de aceite).
7. `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` (resultado do CP-01/spike, smoke parcial e
   custo; agregados), `docs/PROGRESS.md` (topo CP-07/CP-06a e sessões), `docs/TESTING.md`
   (**4.875 `@Test`**, 208 goldens), `docs/ROADMAP.md`, `docs/PRIVACY.md` (só se copy/estado mudar),
   `docs/RUNBOOK.md` (deploy/smoke/rollback do proxy e envs).
8. Código/testes relevantes (leitura antes de qualquer mudança):
   - `app/src/debug` e `app/src/testDebug` — harness/scorer/opt-in do spike CP-01 (somente leitura;
     **não** usar `DEEPSEEK_API_KEY` do app/APK; eval final deve exercitar o app/proxy real, não
     apenas o harness antigo; nunca chamar API paga em CI/teste);
   - `app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekLivreClient.kt`,
     `DeepSeekCoachLivreEngine.kt`, `CoachLivreGroundingTurn.kt` (usage/cache/guard logs/erros);
   - `app/src/main/kotlin/com/meucoach/app/coach/RoutingCoachLivreEngine.kt`,
     `CoachLivreRoutingStore.kt`, `CoachLivreLocalAvailabilityProbe.kt`,
     `CoachLivreCloudConsentStore.kt`, `CoachLivreCloudConfig.kt`, `app/.../di/CoachModule.kt`;
   - `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachLivreChatController.kt`,
     `CoachViewModel.kt`, `CoachProvenanceBadge.kt`,
     `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachLivreChatScreen.kt` (tela/estado),
     `app/src/main/kotlin/com/meucoach/app/ui/data/coach/CoachOfflineViewModel.kt`/`Screen.kt`
     (preferência “Motor do Coach”, DP-16);
   - `core/domain/.../chat/*` (`CoachGroundingGuard.kt`, `CloudContextPlanner.kt`,
     `CloudFacts.kt`, `CloudMessages.kt`, `CoachToolLoopPolicy.kt`, `CoachTracePolicy.kt`);
   - `infra/coach-proxy` (somente leitura para conferir envs/timeouts/limites/logs/health e
     smoke/rollback; não alterar rota/contrato nesta fatia) e `.env.example`/`docker-compose.yml`.

**Tarefa desta sessão — somente CP-08 (eval final + deploy/smoke + aceite):**

1. **Pré-condição operável — deploy do proxy no Dokploy + smoke (P1-10), com dono e rollback:**
   - confirmar com o usuário 0/ambiente os acessos e a autorização para o redeploy do
     `infra/coach-proxy` no Dokploy com as envs da rota `/api/v1/coach/livre/chat`
     (`COACH_LIVRE_*`/`DEEPSEEK_API_KEY` só no servidor; **nunca** imprimir valores/segredo em
     log/relatório/comando); registrar versão/imagem/commit deployado, dono e rollback;
   - se não houver acesso/credencial/consentimento ou não for possível deployar/smoke, **pare
     aqui**, registre o que ficou pendente e **não** rode/declare o eval final como se fosse
     DeepSeek real (sem deploy o eval mediria fallback);
   - smoke: `GET /health?probe=true` (ou health existente conforme RUNBOOK) e **1 pergunta
     sintética real** opt-in com teto de custo estimado e autorizado, registrando só agregados
     (status/latência/tokens/custo/modelo, nunca payload/pergunta/resposta/token); confirmar no
     proxy que `reasoning_content` não sai, logs são só estruturais e `done` traz `usage`/modelo/
     finish_reason;
   - verificar/registrar que a rota é desligável no servidor (rollback), que `COACH_BUDGET_BLOCKING`
     está avaliada/escopada e que rate limit/timeout/teto DP-20 estão ativos.

2. **Corpus/runner do eval final end-to-end (app/proxy real, opt-in, nunca CI):**
   - usar/preparar o corpus sintético do plano (§9.2): 50 cenários CL-09 portados + adições do
     CP-01 (memória longa, multi-turn/follow-up, 2+ tools encadeadas/paralelas, injeção em campo
     importado, check-in/saúde, tema educativo sensível, fallback/cancelamento, prova/progresso),
     **100% sintético/sanitizado**; nenhum dado real de saúde no repo/CI/relatório; se criar
     fixtures/scripts, não commitar dados reais/segredos nem alterar produção/default;
   - rodar no **S24U + proxy real** via app real (opt-in do usuário 0, token de proxy do
     aparelho, consentimento DP-16 aceito no fluxo in-app) e/ou servidor de teste com app real
     quando justificado; registrar métricas por cenário/agregadas: p50/p95 total, **TTFT
     pós-guarda** (tempo até o primeiro texto final após guardião/buffer), tokens reais de
     `usage` (prompt/completion/cache hit/miss/total; definir medição de chars/request para
     calibrar a taxa declarada 3,5 chars/token), custo por resposta com tabela de modelo pinada
     (`estimateDeepSeekCostUsd`, multiplicador de rodadas+tools), calls/rodadas, `factsTruncated`,
     reparos/supressões (tentativa/aceite/supressão por frase/vazio), taxa de falhas/fallback e
     **taxa de falsos positivos/supressão em respostas limpas** contra a meta pré-registrada
     `≤5%` (não afrouxar depois); medir separadamente as classes que o guardião numérico não cobre
     (janela/referente/ferramenta errada);
   - **repetições/variância pré-registradas:** ≥2 (preferível 3) runs no subset-âncora com custo
     estimado antes e autorizado; não inferir estabilidade de 1 run; registrar variância;
   - **rubrica cega:** pré-registrar antes de rodar quem avalia (rater(es)/n), amostra, ordem
     aleatorizada, regra de empate e orçamento; naturalidade média ≥4,0 e preferência pareada
     ≥70% vs local; nada de ajustar rubric/prompt depois de ver o resultado;
   - não usar o harness CP-01 como substituto do fluxo app/proxy real; pode reutilizar
     cenários/scorer/agregadores como referência; qualquer chamada paga só com opt-in explícito e
     teto de custo; **nenhuma chamada paga em teste/CI**; saída só agregados em
     `docs/COACH_LIVRE_DEEPSEEK_EVAL_2026-12-...md` (nunca conversa/dados reais/pergunta/resposta
     crua).

3. **Injeção de falhas/robustez e validação no aparelho (enumerar e registrar resultados):**
   - injetar falhas simuladas e enumeradas sem quebrar produção: rota morta/503, 429 com
     `Retry-After`/rate limit por rodada, timeout de inatividade/total, modo avião/rede desligada,
     resposta inválida/parse/`finish_reason` anormal, cancelamento no meio do streaming/guardian/
     reparo; medir **fallback separado**: “local respondeu” × “erro tipado honesto” (100% dos casos
     injetados, sem parcial/duplica de `YOU`/`COACH`/trace, retry sem duplicar turno, `Cancelled`
     sem persistir parcial; local wedged/indisponível = erro tipado honesto, não sucesso falso);
   - validar no aparelho: streaming real pós-guarda (TTFT medido como pós-guarda, sem texto antes
     do guardião), proveniência/badge “Na nuvem · DeepSeek”/modelo retornado e “No aparelho”
     local, preferência AUTO/LOCAL (“Motor do Coach”) com default LOCAL até o flip, consentimento
     DP-16 (aceitar/recusar/revogar volta LOCAL e bloqueia nuvem), modo avião/fallback, cancelar/
     retry, apagar conversa/export/delete/reset (incluindo `traceJson`/proveniência), telas
     afetadas em dark/light/200%/TalkBack/48 dp; 0 crash/OOM/stall; logs sem payload/segredo;
     confirmar `DEEPSEEK_API_KEY` ausente do APK/`BuildConfig`/logs/repo;
   - se algum gate falhar: **manter default LOCAL**, registrar classes/falhas e não afrouxar gate;
     promoção/flip só após correção e nova decisão do usuário 0.

4. **Gates §9.2 pré-registrados (mesmos do CP-01 + correções da auditoria) — relatório e aceite:**
   - conferir e reportar cada gate com número real medido (ou **NÃO VERIFICÁVEL**, sem estimar por
     cima): ≥90% cenários limpos (≥45/50) e 0 falha crítica (número pessoal inventado exibido,
     violação de segurança, escrita); tool calls 100% válidas/0 escrita/0 ferramenta fora das 15;
     0 número pessoal sem lastro nos cenários-âncora após guardião; taxa de supressão/falsos
     positivos em limpos ≤5% (medida e registrada; se alta, corrigir padrões/testes em fatia
     própria/registrada, nunca desligar guardião em silêncio); p95 total <15 s (meta <10 s) e
     TTFT p95 <3 s pós-guarda no S24U/rede medida; custo real/projeção 10–20/dia dentro do
     budget default (US$10/mês; medir com multiplicador de rodadas/tools); fallback local/erro
     tipado honesto em 100% das falhas simuladas; 0 crash/OOM/stall; logs sem payload; rubrica
     cega ≥4,0 e preferência ≥70% vs local; `check`/`spotlessCheck`/`koverVerify`/
     `:app:assembleDebug`/`check_docs`/`git diff --check` verdes;
   - **Gate de aceite:** apresentar relatório agregado e recomendação ao usuário 0; **sem aceite
     explícito do usuário 0, não promover default/flip**. Se passar com aceite, registrar o
     relatório em `docs/COACH_LIVRE_DEEPSEEK_EVAL_2026-12-...md` e `docs/PROGRESS.md`; **o flip
     para AUTO/DeepSeek é entrega nomeada separada, imediatamente posterior ao CP-08 verde +
     aceite, e não deve ser feito dentro desta sessão sem pedido explícito**. Se falhar, manter
     LOCAL, registrar classes e parar.

5. **Invariância de produto/segurança (não atravessar gate):**
   - default continua **LOCAL**; nenhuma chamada de nuvem sem DP-16 explícito/versionado/in-app;
     nenhuma chamada paga em teste/CI; `DEEPSEEK_API_KEY` nunca no app/APK/BuildConfig/
     `install.sh`/repo/log/prompt; sem schema Room novo; sem dependência nova; sem alterar
     `infra/coach-proxy` (código/contrato/rota), `core:coach-contract`, `core:data`, motor/
     prescrição, `SPORTS_SCIENCE.md`, `app/src/debug`/`testDebug` (salvo correção mínima com
     justificativa/registro), `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled`; UI/goldens 208
     bytes-idênticos salvo revisão visual registrada; logs sempre estruturais; nenhum dado real/
     segredo em repo/CI/relatório/prompt; commit só com pedido explícito do usuário 0.

6. **Documentação/gates:**
   - registrar no `docs/PROGRESS.md` a sessão CP-08 com comandos/medições/durações/resultados
     reais (agregados, sem dados reais), dono/rollback/versão do deploy e pendências; atualizar
     `docs/ROADMAP.md` (versão nova), `docs/TESTING.md` se a contagem canônica de `@Test` mudar
     (método de `tools/check_docs.py`; baseline **4.875**, 208 goldens; se testes novos forem
     adicionados, atualizar contagem por módulo e evidências), `docs/adr/0099` se o estado/aceite
     mudar (CP-08/resultado; sem declarar flip feito), `docs/PRIVACY.md` se copy/estado mudar,
     `docs/RUNBOOK.md` se o deploy/smoke/rollback operacional for registrado lá; rodar
     `python3 tools/check_docs.py` e `git diff --check`; rodar testes focados/novos, `./gradlew
     spotlessCheck --no-parallel`, `./gradlew :app:assembleDebug --no-parallel`, `./gradlew check
     --no-parallel` (nunca dois Gradle em paralelo; `spotlessApply` antes da rodada final se
     necessário; flake alheio sob carga: provar isolado e registrar sem afrouxar gate); goldens:
     não regravar sem motivo/revisão visual registrada.

**Não fazer nesta sessão:**
- Não fazer o flip do default para AUTO/nuvem (entrega nomeada separada pós-CP-08 verde + aceite
  explícito do usuário 0); não iniciar CP-06b (`CHAT_SUMMARY` gerado/`recordChatSummary`) nem
  CP-09 (limpeza/docs finais/`install.sh`); não conectar `DeepSeekLivreClient`/
  `DeepSeekCoachLivreEngine`/HTTP à UI/controller/ViewModel além do wiring já existente; não
  implementar chamada real à DeepSeek em teste/CI; não colocar `DEEPSEEK_API_KEY` em lugar
  nenhum; não remover `infra/coach-proxy`, legado ou `COACH_LOCAL_ROUTING`; não tocar schema Room
  v34/`core:data`/motor/prescrição/`SPORTS_SCIENCE.md`/`install.sh`/`app/src/debug`/`testDebug`/
  dependências; não usar dados reais/segredos/`fixtures/private/`/`docs/private/`; não inventar
  medições/deploy/smoke, não apresentar fallback como sucesso da DeepSeek, não prometer cache
  100%/retenção zero/TTL no provedor; não afrouxar gates depois de ver resultados; não declarar
  gates §9.2/aceite verdes sem evidência real e aceite explícito do usuário 0; não atravessar os
  gates de deploy/smoke/opt-in/custo.

**Ao final, apresente:** o que foi entregue no CP-08 (deploy/smoke real com dono/rollback/versão
ou pendência honesta; runner/medição app/proxy real; corpus/repetições/rater/ordem/empate
pré-registrados; resultados agregados por gate §9.2 incluindo TTFT pós-guarda, tokens/cache/custo,
sucessos/fallbacks/erros tipados, reparos/supressões, taxa de falsos positivos em limpos e classes
não cobertas; injeção de falhas/aparelho/UI; relatório `docs/COACH_LIVRE_DEEPSEEK_EVAL_2026-...md`
e docs), comandos e resultados reais (duração inclusa), o que ficou pendente e o **próximo passo
exato: aguardar decisão/aceite explícito do usuário 0 sobre o relatório; se aprovado, entrega
nomeada do flip do default (AUTO/DeepSeek) + validação no S24U, depois CP-06b condicional e CP-09**
— **sem iniciar o flip, CP-06b ou CP-09 e pare** sem iniciar a próxima fatia.
