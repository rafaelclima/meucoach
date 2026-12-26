# Prompt de continuação — CP-03 (proxy `/api/v1/coach/livre/chat`) — 26/12/2026

Use este texto como prompt inicial da próxima sessão no OpenCode.

---

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose, Hilt,
Room, proxy Ktor), no repositório `/home/rafaellima/Projects/meucoach`, branch `dev`. Continue o
plano do Coach Livre com DeepSeek **uma fatia por sessão**; você não é o auditor. Não atravesse
gate. Nesta sessão execute **somente CP-03 — rota `POST /api/v1/coach/livre/chat` no proxy
`infra/coach-proxy`**, sem tocar o app/produção, schema, motor, `SPORTS_SCIENCE.md` ou dependência
nova injustificada.

**Estado inicial a reconfirmar (não assuma):** rode `git rev-parse HEAD`, `git status --short` e
`git log --oneline -5`. O HEAD esperado é o commit que concluiu CP-01 (gate + smoke parcial) e
CP-02 (contrato puro) — branch `dev`, árvore limpa. Se houver WIP alheio novo, preserve-o e não o
commite junto. Gate CP-01 já decidido pelo usuário 0 em 26/12/2026 ("pode avançar com os achados
atuais"): alvo **B — function calling nativo em loop único**, `deepseek-flash` **non-thinking
explícito**, schema completo das 15 tools **sem `strict`** (`additionalProperties:false`), digest e
contexto 32k calibrável. O protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2
runs + rubrica cega n=40) **não** foi executado e segue pendente para o CP-08; não declare os
gates §9.2 completos verdes.

**Leituras obrigatórias antes de editar (nesta ordem):**

1. `AGENTS.md` — regras vigentes (camadas puras, motor determinístico como única autoridade,
   read-only, sem `fallbackToDestructiveMigration`, sem dado real no repo/CI, Definition of Done;
   Context7 antes de API nova de biblioteca, inclusive Ktor streaming/CIO).
2. `docs/PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — premissas não negociáveis
   (P0-1..P0-4, `deepseek-flash`, `thinking:{"type":"disabled"}` explícito, `max_tokens`
   explícito, sem `top_p` junto de `temperature` em flash, denylist explícita, sem schema novo) e
   o item **6. CP-03**.
3. `docs/adr/0099-coach-livre-deepseek-cloud.md` — §2.2 (rota, servidor manda, NDJSON, passback,
   timeouts/rate/body, custo/observabilidade), DP-03/04/05/06/07/15/19/20 e §7 CP-03.
4. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — P0-3, P1-1, P1-2, P1-4, P1-8,
   P1-11, correções de CP-03a/b; e `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` §5/§9.2.
5. `docs/PROGRESS.md` (topo e sessões CP-01/CP-02), `docs/ROADMAP.md`,
   `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` (smoke parcial, custo real, tokens/cache),
   `docs/RUNBOOK.md` (deploy/envs), `.env.example`/`docker-compose.yml` do proxy,
   `infra/coach-proxy/src/main/kotlin/com/meucoach/proxy/Main.kt` inteiro, `RequestLimits.kt`,
   testes atuais do proxy, `core/coach-contract/src/main/kotlin/...` (em especial
   `CoachLivreCloudProtocol.kt`, `CoachLivreTools.kt`, `CoachLivrePrompts.kt`,
   `CoachLivreToolSpec.kt`) e `core/domain/coach/chat/CloudMessages.kt`,
   `CloudContextPlanner.kt`, `CloudFacts.kt` (referência do formato de mensagens/fatos; o proxy
   standalone compila **somente** `core/coach-contract/src/main/kotlin`).

**Contexto já entregue (CP-01 + CP-02):**
- `infra/coach-proxy` está verde localmente (`./gradlew -p infra/coach-proxy test --no-parallel`,
  67 testes) e recompila `core/coach-contract` via `kotlin.srcDir`.
- `core:coach-contract` já tem `CoachLivrePrompts.CLOUD_SYSTEM`/`CLOUD_VERSION`,
  `CoachLivreTools.cloudToolsJson()` (15 tools, `additionalProperties:false`, sem `strict`),
  fingerprint `9122b301…`, e `CoachLivreCloudProtocol.kt` com o NDJSON fechado
  (`CoachLivreCloudEvent`: `text_delta|tool_calls|done|error`, `CoachLivreCloudUsage`,
  `CoachLivreCloudFinishReason` com os 6 oficiais, `CoachLivreCloudErrorCode`,
  `CoachLivreCloudToolCall` e `toNdjsonLine()` de uma linha JSON sem quebra crua). Reuse esse
  protocolo na saída da rota.
- `core:domain` já tem `CloudContextPlanner`/`CloudContextBudget` (32k, 3,5 chars/token, reserva
  1200, margem 500), `CloudMessage`/`CloudMessageJson`/`CloudPassback` (mensagens
  `system|user|assistant|tool`, assistant `tool_calls` verbatim, um `tool` por `tool_call_id`,
  `arguments` byte-a-byte) e `CloudFact`/`CloudGroundingFacts` (guardião CP-07).
- CP-01 smoke parcial real: 4 cenários sintéticos × A+B, custo real US$ 0,007620312, tool calling
  3/3 e 0 inválida/desconhecida/escrita nos dois, B 4 clean/0 falha crítica, cache hit real
  65,27% (A)/80,20% (B), p95 total/TTFT dentro das metas no subset; **não** é o gate completo.
- `DEEPSEEK_API_KEY` nunca no app/APK/`BuildConfig`/`install.sh`/repo/log/prompt; só no servidor
  do proxy. O app só conhece `COACH_PROXY_URL`/`COACH_PROXY_TOKEN` (`X-Coach-Token`, comparação
  em tempo constante, mínimo 32 chars).

**Tarefa desta sessão — somente CP-03 (proxy `POST /api/v1/coach/livre/chat`, streaming NDJSON):**

Implementar em `infra/coach-proxy` a rota nova DeepSeek-only, sem mexer nas rotas legadas nem no
app:
- Rota autenticada pelo `X-Coach-Token` existente; `DeepSeek-only` (sem fallback Go/OpenRouter na
  mesma rota); `DEEPSEEK_API_KEY` só do ambiente do servidor; auth/limites/erros tipados sem
  vazar corpo upstream, headers, payload ou chave.
- O servidor fixa o corpo upstream: `model` = `COACH_LIVRE_MODEL` (default `deepseek-flash`;
  preço por tabela de modelo pinado, nunca substring "pro"; corrigir comentário stale
  “V4.1-Flash-1017” para 1214), `tools` = as 15 tools canônicas de
  `CoachLivreTools.cloudToolsJson()`, `tool_choice:"auto"`, `thinking:{"type":"disabled"}`
  **sempre explícito**, `max_tokens` **sempre explícito** (default configurável compatível com o
  smoke; teto por resposta DP-20), `temperature` fixa configurável (proposta 0.6) e **nunca
  `top_p`** em flash non-thinking, `stream:true` + `stream_options.include_usage:true`, sem
  `response_format`/prompt JSON legado nem extensões oficiais (`deepseek_web_search`,
  `deepseek_read_url`, `user_id`, `safety_check`, `title`).
- Validação estrita do request do app: somente `messages` (e nada de `model`/`tools`/`thinking`/
  extensões/campos fora do contrato); papéis apenas `system|user|assistant|tool`; assistant com
  `tool_calls` verbatim (id/nome/`arguments` string, `content` nulo/`""` permitido quando só há
  tool calls) seguido de um `tool` por `tool_call_id`; rejeitar `deepseek_web_search`,
  `deepseek_read_url`, `user_id`, `safety_check`, `title`, tool/campo/role desconhecido,
  tamanho/limites de mensagens e de corpo **calculados do teto de contexto candidato (~32k) +
  definições das tools + envelope**, não do default legado de 256 KB; denylist explícita e erros
  tipados (`CoachLivreCloudErrorCode`/status adequado).
- Rate limit contando **cada rodada** (default da rota revisto; tratar `Retry-After`/429),
  timeouts separados de **inatividade** e **total** por request (Ktor CIO `timeout{}` por
  request, não o `requestTimeoutMillis` global de 15 s; compatíveis com o deadline do app:
  8 chamadas/4 rodadas/60 s ou política medida no CP-01), cancelamento por desconexão do cliente
  propagado ao upstream, sem retry agressivo.
- Parser SSE do upstream: acumular `delta.content`, `delta.tool_calls` fragmentadas
  (index/id/nome/arguments), `finish_reason` e `usage` do **último chunk** (com
  `prompt_cache_hit_tokens`/`prompt_cache_miss_tokens`); ignorar/descartar `reasoning_content`
  (nunca exibir/encaminhar/persistir/logar); mapear todos os `finish_reason` oficiais
  (`stop|tool_calls|length|content_filter|insufficient_system_resource|aborted`) para
  `done`/erro tipado; malformed/erro/timeout viram `error` tipado sem corpo bruto.
- Resposta ao app em NDJSON direto, uma linha JSON por evento, reutilizando
  `CoachLivreCloudEvent` (`text_delta|tool_calls|done|error`): `text_delta` do texto final,
  `tool_calls` completo quando o modelo pedir tools, `done` com `finish_reason`, `model` e
  `usage` (incluindo cache hit/miss), `error` com código tipado. `Content-Type` NDJSON; sem SSE.
- Custo/observabilidade DP-20: teto duro por resposta (caps de entrada/contexto, `max_tokens`,
  rodadas/rate; rejeição tipada quando exceder), custo por rodada com preço de pico + cache hit
  real via `estimateDeepSeekCostUsd` (tabela pinada), budget mensal/alerta existentes
  (`COACH_BUDGET_BLOCKING` avaliado/escopado na rota se cabível), logs **só estruturais**
  (`kind=livre model status elapsedMs promptTokens completionTokens cacheHitTokens
  estimatedCostUsd` etc.), nunca payload, pergunta, resposta, mensagens, argumentos, resultados,
  reasoning, headers ou token; `/health?probe=true` continua sem segredo.
- Envs novas documentadas em `infra/coach-proxy/.env.example`, `docker-compose.yml` e
  `docs/RUNBOOK.md` (somente nomes/descrições, sem valores secretos; deixar claro o que ainda é
  deploy/CP-08). Não alterar o comportamento das rotas legadas.
- Testes (`infra/coach-proxy/src/test`) com servidor HTTP falso/servidor upstream falso (Ktor
  test/mock ou loopback, sem rede externa): autenticação; rate limit por rodada + `Retry-After`;
  validação de request/limites/denylist (incluindo `deepseek_web_search`/`deepseek_read_url`/
  `user_id`/`safety_check`/`title`, `model`/`tools`/`thinking` enviados pelo cliente, papéis
  inválidos, tool calls sem par); corpo upstream com `model`/tools canônicas/`tool_choice`/
  `thinking disabled`/`max_tokens`/`temperature`/sem `top_p`/`stream_options`/sem
  `response_format`; parser de chunks fragmentados de texto e múltiplas tool calls; `usage` no
  último chunk; todos os `finish_reason`; erro upstream/parse/timeout sem vazar corpo/token;
  cancelamento/desconexão propagado; teto de custo/tokens por resposta; custo/cache/budget; logs
  sem payload; health/rotas legadas intactos. Atualizar a contagem canônica de `@Test` em
  `docs/TESTING.md` (baseline atual **4.656**; o contador de `tools/check_docs.py` inclui
  `infra/coach-proxy/src/test`) e registrar comandos/duração/resultados reais no
  `docs/PROGRESS.md`.
- Gates: `./gradlew -p infra/coach-proxy test --no-parallel` verde (rodar da raiz), compilação do
  contrato compartilhado, `spotlessCheck`/`spotlessApply` se aplicável, `python3 tools/check_docs.py`
  e `git diff --check` verdes; se tocar docs, atualizar `PROGRESS.md` (e `ROADMAP.md`/ADR 0099 se
  o estado mudar). Use TDD vermelho→verde quando possível; nunca afrouxar assert/gate depois do
  resultado.

**Não fazer nesta sessão:**
- Não tocar `app/`/`core:data`/Room/schema/motor/prescrição/`SPORTS_SCIENCE.md`, `install.sh`,
  UI/engine DeepSeek (CP-04a1/a2/b), `CloudContextPlanner`/`CloudFact` (CP-02 já entregue),
  nem iniciar CP-04/CP-05/CP-06/CP-07/CP-08/CP-09.
- Não mudar default para nuvem (default LOCAL até flip nomeado pós-CP-08 + aceite, P0-2), não
  construir streaming/guardian no app, não colocar `DEEPSEEK_API_KEY` no cliente/APK/repo;
  não remover `infra/coach-proxy`, legado ou `COACH_LOCAL_ROUTING`.
- Não chamar API paga/DeepSeek em CI nem em teste; usar somente servidor falso/sintético.
- Não commitar sem pedido explícito do usuário 0; não ler/imprimir segredos, `.env` real,
  `fixtures/private/`, `docs/private/` ou dados reais de saúde.

**Higiene e relato:** números só de medição/comando real (se não mediu, diga **NÃO VERIFICÁVEL**);
logs sem payload; `check_docs`/`git diff --check` verdes ao final; registrar comandos/resultados no
`PROGRESS.md`. Ao final, apresente o que mudou, o que ficou pendente e o próximo passo exato
(CP-04a1 — interface `CoachLivreAnswerEngine` com proveniência real no `Done`, sem mudar
comportamento), e **pare** sem iniciar a próxima fatia. Nenhum dado real no diff.
