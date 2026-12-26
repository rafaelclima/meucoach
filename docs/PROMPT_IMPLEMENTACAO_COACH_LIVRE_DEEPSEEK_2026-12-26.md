# Prompt — Implementar o Coach Livre com DeepSeek (a partir do plano e da auditoria)

Use o texto abaixo como prompt inicial na sessão de implementação. Ele incorpora as correções
P0/P1 da auditoria independente — onde o prompt e o plano divergirem, vale o prompt (e a auditoria).

---

## Prompt

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose,
Hilt, Room, proxy Ktor) executando, **uma fatia por sessão**, o plano de adicionar o modelo
pago DeepSeek ao AI Coach **além** do modelo local existente. Você não é o auditor: sua tarefa
é implementar com TDD, gates verificáveis e paradas obrigatórias nos pontos de aceite do
usuário 0. Não atravesse um gate por conta própria.

**Repositório:** `/home/rafaellima/Projects/meucoach` (branch `dev`).

**Leituras obrigatórias antes de qualquer edição** (nesta ordem):

1. `AGENTS.md` — regras vigentes (arquitetura pura em `core:model`/`core:domain`/
   `core:coach-contract`, motor determinístico como única autoridade, read-only, sem
   `fallbackToDestructiveMigration`, sem dado real no repo/CI, Definition of Done).
2. `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — plano v0.1 (diagnóstico, §4 fatos
   DeepSeek, §5 arquitetura, DP-01..DP-15, fatias CP-00..CP-09, gates §9).
3. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — **correções vinculantes**:
   P0-1 a P0-4, tabela CP-C, vereditos DP (3 ACEITAR, 1 ACEITAR condicionado, 11 AJUSTAR),
   redivisão de fatias na §5 e correções mínimas na §7. Em divergência plano × auditoria, siga
   a auditoria e registre a divergência no `PROGRESS.md`.
4. `docs/adr/0097-coach-livre-local-first-tools-open-chat.md` (D-01..D-15, soak D-05/D-13),
   `docs/adr/0073-deepseek-coach-upstream.md`, `docs/adr/0051-ia-coach-proxy.md`,
   `docs/adr/0084-ia-local-coach.md`, `docs/adr/0078-coach-read-only-data-and-open-voice.md`,
   `docs/adr/0074-coach-day-context-consent-v3.md`.
5. `docs/COACH_LIVRE_SPIKE_CL-01_2026-12-23.md` (por que dois passes no local),
   `docs/PRIVACY.md`, `docs/SPORTS_SCIENCE.md` (limites D-01/D-02 — **não mudam**),
   `docs/PROGRESS.md` (topo; atenção: soak iniciado em 25/12/2026) e `docs/ROADMAP.md`.
6. Código: `infra/coach-proxy/src/main/kotlin/com/meucoach/proxy/Main.kt` inteiro,
   `core/coach-contract/.../CoachLivreTools.kt` e `CoachLivrePrompts.kt`,
   `core/domain/.../coach/chat/*` (`CoachToolArguments`, `ContextWindowPlanner`,
   `CoachToolLoopPolicy`), `app/.../litert/CoachLivreEngine.kt`,
   `app/.../ui/coach/CoachLivreChatController.kt` (proveniência fixa na linha 367) e
   `CoachProvenanceBadge.kt`, `app/.../di/CoachModule.kt`, `app/build.gradle.kts`,
   `install.sh`, `infra/coach-proxy/.env.example` e `docker-compose.yml`.

**Estado inicial a reconfirmar (não assuma o da auditoria):** rode `git rev-parse HEAD`,
`git status --short`, `git log --oneline -10`. Na auditoria (26/12/2026) o HEAD era
`8bc1824d` com WIP alheio não commitado na UI do Hoje/check-in e em docs
(`TodayScreen.kt`, testes/goldens do Hoje, `DESIGN_SYSTEM.md`, `PROGRESS.md`, `ROADMAP.md`,
`TESTING.md`). **Preserve esse WIP**: não o reverta, não o commite junto, não o use como base
de contagens; se a fatia precisar de árvore limpa, use worktree isolada no padrão do projeto
e registre no `PROGRESS.md`. Conte `@Test` pelo método canônico de `tools/check_docs.py`
(`app/src/test` + `core/*/src/test` + `infra/coach-proxy/src/test`; na auditoria: 4.631
canônicos, 207 PNGs de golden, 67 do proxy) — nunca por `grep` ingênuo em todo o repo.

**Premissas não negociáveis (da auditoria, já decididas — não rediscuta, implemente):**

- **P0-1 Streaming × guardião:** o texto do turno final é **bufferizado** e só é emitido
  (`TextDelta`) **depois** que o `CoachGroundingGuard` aprovar. Delta visível seguido de
  supressão está proibido (viola D-03). Fallback de motor **só antes do primeiro delta
  visível**; depois dele, falha vira erro tipado. Redefina TTFT como tempo até o primeiro
  texto final pós-guarda.
- **P0-2 Default seguro até o gate final:** de CP-05 até CP-08, a preferência default é
  **LOCAL** (nuvem desligada). O flip para `AUTO`/DeepSeek é entrega nomeada **posterior ao
  CP-08 + aceite do usuário 0** — nunca efeito colateral de CP-05.
- **P0-3 Proxy verde primeiro:** o build do proxy falha neste HEAD
  (`kotlinx-serialization-bom:1.8.0` ausente em
  `infra/coach-proxy/gradle/verification-metadata.xml`). Antes de CP-03, corrija o metadata
  e prove `./gradlew -p infra/coach-proxy test` verde localmente; registre o estado do job
  `proxy` do CI (`.github/workflows/ci.yml` — ele **existe**; a afirmação contrária do plano
  §11 está refutada).
- **P0-4 ADR antes de código de produção:** ADR 0099 deve (a) cessar formalmente o soak
  D-05/D-13 **iniciado em 25/12/2026** (data e contagens conhecidas, sem inventar `Done`);
  (b) registrar o escopo da waiver de privacidade do usuário 0 (uso pessoal/single-tenant —
  distribuição futura redecide); (c) decidir a **ativação/consentimento de primeira
  utilização** da nuvem (novo DP); (d) registrar retenção no provedor como **desconhecida**;
  (e) registrar o modelo de ameaça do `COACH_PROXY_TOKEN` no APK (segredo compartilhado
  extraível; chave DeepSeek só no servidor).
- Motor determinístico continua a única autoridade de treino/plano/carga; **zero escrita**
  pelo modelo (só as 15 tools read-only existentes, validadas por `CoachToolArguments` como
  autoridade final); limites D-01/D-02 literais (educação genérica, sem diagnóstico/
  tratamento/liberação/prescrição personalizada).
- Modelo inicial `deepseek-flash` pinado **no servidor**; **non-thinking explícito**
  (`thinking: {"type":"disabled"}` sempre — o default oficial é thinking ligado/`high`);
  `max_tokens` sempre explícito; sem `top_p` junto de `temperature` em flash (oficial: fixo
  1,0/ignorado em non-thinking); nunca exibir/persistir/logar `reasoning_content`.
- Chave DeepSeek **nunca** no APK/`build.gradle`/`install.sh`/repo; o app só conhece
  `COACH_PROXY_URL`/`COACH_PROXY_TOKEN` existentes. Denylist do proxy deve rejeitar
  explicitamente as extensões oficiais `deepseek_web_search`, `deepseek_read_url`,
  `user_id`, `safety_check`, `title` e qualquer campo/tool fora do contrato.
- Sem schema Room novo (v34 basta: `chat_turns` já tem `traceJson`, `CHAT`/`CHAT_SUMMARY`,
  `transport`/`model`); sem dependência nova sem justificativa + Context7 antes de API nova
  (Ktor streaming, CIO); sem dado real de saúde em repo/CI/log/prompt de teste; logs sempre
  sem payload (só estrutural: tokens, cache hit/miss, latência, status, contagens).

**Ordem de execução — uma fatia por sessão, pare em cada gate:**

1. **CP-00a — ADR 0099 (só docs).** Criar `docs/adr/0099-coach-livre-deepseek-cloud.md`:
   DP-01..DP-15 com os vereditos da auditoria + decisões novas (ativação/consentimento,
   escopo da waiver, retenção no provedor, ameaça/rotação do token, teto de custo por
   resposta no proxy); supersessão **por seção** do ADR 0097 (§2.1, §2.2/D-05/D-13 com
   cessação do soak em curso, D-04, D-10, D-13/`COACH_LOCAL_ROUTING`) e relação com
   0073/0051/0084/0078/0074. `SPORTS_SCIENCE.md` não muda. **Gate: aceite explícito do
   usuário 0 (pergunte com a ferramenta de decisão) — sem aceite, pare aqui.**
2. **CP-00b — Emendas coordenadas (só docs).** `AGENTS.md` (§3.5/§3.6/§4/§5/§12),
   `PRIVACY.md` (modo nuvem + retenção desconhecida + escolha local; sanear os trechos
   “a implementar” já stale), `PRD_IA_COACH.md`, `PRD_COACH_CHAT.md`, `PRD_IA_LOCAL.md`,
   `ARCHITECTURE.md`, `DECISIONS.md`, `ROADMAP.md`, `PROGRESS.md`, `RUNBOOK.md`,
   `TESTING.md` se preciso. Editar com precisão, sem reescrever docs inteiros;
   `python3 tools/check_docs.py` verde. Nenhum `.kt` tocado até aqui.
3. **CP-03-pre — Proxy verde.** Corrigir `verification-metadata.xml` (checksum do bom 1.8.0,
   gerado e revisado — não inventar hash), `./gradlew -p infra/coach-proxy test` verde.
   Fatia pequena e isolada, sem mudar comportamento do proxy.
4. **CP-01 — Spike DeepSeek (debug-only/opt-in, sem tocar produção).** Portar **cenários e
   scorer** do CL-09 (`LiteRtCl09EvalActivity` — o harness LiteRT em si não é reutilizável)
   para um harness HTTP novo, dados 100% sintéticos, token só por env na máquina/aparelho,
   **nunca no CI**. Braços mínimos: A dois passes JSON vs B function calling nativo, ambos
   `deepseek-flash` non-thinking; Pro/thinking-low/strict/contexto só em subset se o
   orçamento do spike permitir (strict exige redesenhar tools opcionais — se não redesenhar,
   declarar fora do spike). Métricas: tool choice/args válidos, % limpos, `ungroundedNumbers`
   brutos **por classe** (incl. janela/referente — o guardião não pega essas), rodadas e
   tokens **por rodada incluindo as definições das tools**, cache hit real, custo/resposta
   com multiplicador de rodadas, p50/p95 total e TTFT. **Repetições:** ≥2 runs no subset
   âncora para variância; rubrica cega com rater(es), n, ordem aleatorizada e regra de empate
   pré-registrados. Gates do plano §9.2 sem afrouxar depois dos números. Saída:
   `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-...md`. **Gate: go/no-go do usuário 0 sobre
   nativo vs dois passes e modelo — sem go, pare.**
5. **CP-02 — Contrato puro.** `core:coach-contract`: prompt de nuvem (sem “local-only”, sem
   nome fixo; nome no prompt só se CP-00a decidir — default da auditoria: nome via tool,
   não no snapshot), `cloudToolsJson()` com JSON Schema completo das 15 tools
   (`additionalProperties:false` já aqui), teste anti-drift nome/campo/required/enum/bound ↔
   `CoachLivreToolSpec` ↔ `CoachToolArguments`. `core:domain`: `CloudContextPlanner`
   (orçamento calibrável, snapshot dinâmico **só no fim**, pergunta atual nunca cortada,
   resumo contexto-nunca-fato), **esquema exato de mensagens de passback** (assistant com
   `tool_calls` verbatim → um `tool` por chamada, `arguments` preservado byte-a-byte),
   **protocolo proxy↔app decidido aqui** (recomendação da auditoria: **NDJSON**, uma linha
   JSON por evento — `text_delta|tool_calls|done|error`), formato de fatos que o guardião
   consumirá (decisão de P0-1). Gates: `:core:coach-contract:test`, `:core:domain:test`,
   Kover domínio ≥85%, spotless/detekt.
6. **CP-03 — Proxy `/api/v1/coach/livre/chat`.** Implementar streaming NDJSON direto
   (non-streaming só se justificar debug; não construir o app duas vezes). Auth existente,
   modelo/tools/thinking/`max_tokens` pinados no servidor a partir do contrato compartilhado,
   validação estrita de `messages` (papéis, limites por mensagem e total calculados do teto
   de contexto de CP-01 — o default atual de 256KB não é premissa), rate limit contando
   **cada rodada** (reavaliar default da rota; tratar `Retry-After`), timeouts separados de
   **inatividade** e **total** compatíveis com o deadline do app (8 chamadas/4 rodadas/60s
   ou política medida no spike, com a conta fechando), parser de chunks com `usage` **no
   último chunk**, mapa completo de `finish_reason` oficiais
   (`stop|tool_calls|length|content_filter|insufficient_system_resource|aborted` → erro
   tipado), cancelamento por desconexão propagado ao upstream, teto de custo por resposta,
   log/budget estruturais via `estimateDeepSeekCostUsd` existente (preço por modelo pinado,
   não por substring “pro”). Envs novas em `.env.example`/`docker-compose.yml`/`RUNBOOK.md`.
   Testes com servidor HTTP falso (`./gradlew -p infra/coach-proxy test` verde, inclusive
   no job `proxy` do CI — rode-o ou registre a pendência explicitamente).
7. **CP-04a1 — Interface (sem mudar comportamento).** Extrair `CoachLivreAnswerEngine`
   (eventos atuais + `Done` **carregando proveniência** do motor que respondeu — hoje o
   `Done` não a tem e o controller a deriva fixa de `engine.modelId`), local implementando-a,
   controller/ViewModel/DI dependendo da interface. Suíte existente verde sem retoques de assert.
8. **CP-04a2 — Cliente + engine DeepSeek (loop, non-streaming primeiro).** `HttpURLConnection`
   + `org.json`/builders manuais no app (sem dep nova), cancelamento fechando o stream,
   loop nativo com validação `CoachToolArguments` (inválida → erro estruturado ao modelo,
   conta no limite; paralelas executadas em ordem, todas respondidas), trace D-11,
   `factsTruncated`, erros tipados mapeados para `CoachLivreErrorKind` (estender só se
   necessário, com testes de UI). Guardão ainda **não** ligado: turno final bufferizado
   atrás da costura que CP-07 ocupará (P0-1 já vale aqui).
9. **CP-04b — Streaming NDJSON + buffer.** Deltas só do turno final **pós-buffer**;
   texto de rodadas de tool nunca vira `TextDelta` visível; cancelamento sem persistir
   parcial; retry sem novo `YOU`. Testes com fixtures de fragmentos (texto e tool call
   fatiados, `reasoning_content` ignorado, erro no meio, `done` com usage).
10. **CP-05a — Roteamento sem UI.** Router AUTO/LOCAL com **default LOCAL** até o flip,
    store da preferência nomeado (chave/default/migração), sonda de disponibilidade local
    sem disparar inferência condenada, divisão explícita do deadline nuvem→local no
    fallback (só pré-delta, P0-1), proveniência real (`proxy`+modelo retornado vs `local`)
    persistida uma vez. Disposicionar `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled`.
11. **CP-05b — UI da preferência.** Opção “Motor do Coach” na tela Dados/serviços (onde já
    há o modelo local), texto honesto de envio de dados na nuvem, badge “Na nuvem ·
    DeepSeek”/modelo externo sem depender do catálogo local. Goldens só com revisão visual
    registrada; dark/light, 200%, TalkBack.
12. **CP-06a — Contexto/cache.** Integrar o `CloudContextPlanner` calibrado com dados do
    spike (taxa chars/token declarada vs `usage` real); prefixo estável com snapshot só no
    fim; prova de cache por `prompt_cache_hit_tokens` medido, não só por comparação de string.
13. **CP-07 — Guardião D-03.** Módulo puro: equivalências de formato (pace relógio↔segundos,
    sono `6h47`↔minutos, vírgula/decimal, arredondamentos), didáticos e `calculate`
    permitidos, pergunta permitida, `null`≠0. Ação: reparo (1 tentativa, prompt e tetos de
    custo/deadline nomeados) → supressão de frase (texto determinístico de fecho definido;
    vazio → erro tipado/fallback nomeado). Meta de falsos positivos pré-registrada sobre as
    respostas limpas do corpus; log só com contagens.
14. **CP-08 — Eval final + deploy + aceite.** Pré-condição operável: redeploy do proxy no
    Dokploy com as envs novas + smoke (`/health?probe=true` + 1 pergunta sintética real),
    com dono e rollback registrados — sem isso o eval mede fallback, não DeepSeek. Rodar
    corpus × repetições pré-registradas no S24U/proxy real (opt-in, nunca CI), injeção de
    falhas enumerada (rota morta, 429, avião, timeout), gates §9.2 corrigidos
    (TTFT pós-guarda; fallback contado separando “local respondeu” de “erro tipado honesto”).
    Saída: `docs/COACH_LIVRE_DEEPSEEK_EVAL_2026-...md` só com agregados. **Gate: aceite
    explícito do usuário 0.**
15. **Flip do default (só após CP-08 verde + aceite):** preferência default vira AUTO;
    instalar no aparelho do usuário 0 e validar o caminho único (streaming, badge,
    fallback em avião, trocar para LOCAL nas configurações). Rollback = preferência LOCAL
    ou remover token/URL do build ou desabilitar a rota no servidor — sem downgrade de schema.
16. **CP-06b (condicional, depois de CP-08):** só se o eval/uso mostrar necessidade —
    `CHAT_SUMMARY` gerado com gatilho, custo e modo de falha nomeados, via
    `recordChatSummary` existente, sempre contexto-nunca-fato. Sem evidência de ganho:
    registrar adiamento e seguir com `get_chat_history`.
17. **CP-09 — Fechamento.** ADR 0099 como implementado, docs finais, `install.sh`/RUNBOOK
    com o texto novo do token (vazio = sem nuvem; presente = DeepSeek habilitado; nunca
    pedir chave DeepSeek no APK), nenhuma remoção de legado/`COACH_LOCAL_ROUTING` sem
    inventário e fatia próprios. Gates completos do repo.

**Gates por fatia (registre comando, duração e resultado no `PROGRESS.md`):** fatias de
contrato/domínio — `:core:coach-contract:test :core:domain:test`, spotless, detekt,
Kover ≥85% no domínio; fatias de proxy — `./gradlew -p infra/coach-proxy test`;
fatias de app — testes focados da fatia + `./gradlew check spotlessCheck koverVerify
:app:assembleDebug` ao fechar CP-05/CP-08/CP-09; todas — `python3 tools/check_docs.py` e
`git diff --check` quando docs forem tocados. Rode o wrapper `./gradlew` **sempre a partir
da raiz**, nunca `-p` fora o build standalone do proxy. Se um gate completo falhar só por
WIP alheio pré-existente, prove com teste isolado/worktree e registre — não corrija assert,
não reduza cobertura, não afrouxe gate depois de ver o resultado.

**Higiene e conduta:**

- Nunca leia/imprima segredos: ao verificar configuração, mostre só nomes/booleanos. Nada de
  `fixtures/private/`, `docs/private/`, `_audit_backup/`, `.env` real ou keystore em comando,
  log, commit ou relatório. Chamadas pagas à DeepSeek **só** no spike/eval opt-in com o
  token do usuário 0, fora do CI, com custo estimado antes de rodar.
- Números em resposta ao usuário: só de `usage`/medição real ou de teste executado; se não
  mediu, diga **NÃO VERIFICÁVEL** em vez de estimar por cima. Separe fato de código, fato
  oficial externo (com URL e data da consulta) e inferência.
- Sem hex solto em tela (tokens do design system), sem componente novo sem checar o design
  system, alvos de 48dp, TalkBack e 200% nas telas tocadas.
- Commits Conventional (`feat:`/`fix:`/`test:`/`docs:`/`chore:`) **somente quando o usuário 0
  pedir**; ao fim de cada fatia, atualize `docs/PROGRESS.md` (e `ROADMAP.md` quando o estado
  da fatia mudar) com objetivo, entregue, verificação com comandos/resultados e próximo passo
  exato — sem colar dados de saúde nem valores de token.
- Dúvida de produto (ativação, default, modelo, thresholds): **pergunte ao usuário 0 com a
  ferramenta de decisão** e registre a resposta; não decida sozinho o que o ADR 0099/CP-00a
  deixou como decisão.

**Primeira sessão (comece aqui):** reconfirme o estado do repo, leia os itens 1–3 acima na
íntegra, e execute **somente CP-00a** (rascunho do ADR 0099 com DP-01..DP-15 auditados +
decisões novas + cessação do soak). Ao final, apresente o rascunho, liste o que falta decidir
e **pare para o aceite do usuário 0** — nenhum `.kt`, nenhum doc de emenda, nenhuma chamada
de API nesta primeira sessão.

---
