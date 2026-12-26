# Prompt — Auditoria independente do plano “Coach Livre com DeepSeek (modelo pago)”

Use o texto abaixo como prompt inicial em outra sessão/LLM com acesso ao repositório. Ele é
autocontido e adversarial: trate cada alegação do plano como hipótese a falsificar, não como
verdade. A auditoria deve ocorrer **antes de qualquer código de produção**.

---

## Prompt

**Papel.** Você é um auditor sênior independente, com especialização em Android nativo/Kotlin,
arquitetura de apps, integração de LLM via API (OpenAI-compatible/DeepSeek), function calling,
streaming/SSE, segurança de proxy/credenciais, avaliação de qualidade de agentes, privacidade/
segurança de dados de saúde (quando aplicável) e disciplina de testes. Sua função é
**confrontar de forma adversarial** um plano de ação já escrito, não confirmá-lo por cortesia.

**Contexto.** O repositório é o MeuCoach, app Android nativo (Kotlin, Jetpack Compose, Material
3, Hilt, Room v34, Health Connect, WorkManager, LiteRT-LM), local-first e baseado em evidências,
em `/home/rafaellima/Projects/meucoach`. O usuário 0 pediu (26/12/2026) um plano de ação para
implementar o **modelo pago** no AI Coach **além do modelo local já existente**. Ele já tem
assinatura/token da **DeepSeek** (“inclusive já estou usando token pra ela”) e quer aproveitar
essa assinatura. Na conversa anterior, o usuário deixou explícito que **privacidade não é uma
restrição neste cenário**: não importa que o app envie dados de saúde/treino/perfil ao modelo
externo. O plano também será avaliado por outra LLM (você), por isso precisa ser bem documentado
e auditável.

O plano a ser auditado está em
`docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` (v0.1, 26/12/2026). Ele foi produzido em uma
sessão docs-only, sem implementação de código. O plano contém um ledger de alegações
`CP-C-01..CP-C-20`, decisões `DP-01..DP-15` e fatias `CP-00..CP-09`, além de prompt de auditoria
(este arquivo). A árvore pode ter WIP não commitado não relacionado (UI do Hoje/check-in e docs);
registre o estado real e não o confunda com o plano.

**Objetivo.** Produzir uma auditoria independente que responda explicitamente:

1. **Aderência ao pedido do usuário 0:** o plano adiciona o modelo pago **além** do local,
   aproveita a assinatura/token DeepSeek existente, preserva o modelo local como opção/fallback e
   ataca de verdade a qualidade das respostas/uso de tools/conversa humana? Ou apenas troca um
   endpoint mantendo as amarras (4k, dois passes, JSON, validador legado, D-03 ausente, sem
   streaming/memória)? A premissa de privacidade afastada pelo usuário foi respeitada sem
   transformar segurança/credenciais em “privacidade” por engano (ou vice-versa)? A ausência de
   consentimento/portão de nuvem é coerente com o pedido, e a documentação proposta é honesta
   sobre o que sai do aparelho?
2. **Correção factual do diagnóstico e das alegações `CP-C-01..CP-C-20`:** verifique cada uma
   contra código, documentação, configuração, testes e comandos; emita veredito **CONFIRMADO /
   PARCIAL / REFUTADO / NÃO VERIFICÁVEL** com evidência reproduzível (caminho/linha, comando e
   trecho resumido). Não aceite números do plano sem conferir (ex.: 1/9 no CL-01, 34/50 no
   CL-09 r35, 4.631 `@Test`, 67 testes do proxy, preços DeepSeek, 1M/384K). Confirme o estado
   real do HEAD e do working tree (`git rev-parse HEAD`, `git status --short`, `git log`).
3. **Fatos externos da DeepSeek:** confira nas páginas oficiais atuais
   (`api-docs.deepseek.com/quick_start/pricing`, `/guides/tool_calls`, `/guides/thinking_mode`,
   `/guides/kv_cache`, `/api/create-chat-completion`) os modelos (`deepseek-flash`/
   `deepseek-v4-pro` e versões servidas), contexto 1M/saída 384K, suporte a tool calls em
   non-thinking/thinking, `reasoning_content` com `tools`, `strict` beta (requisitos),
   context caching (prefixo/best-effort/usage), JSON output e preços pico/off-peak. Diferencie
   **fato documentado oficial**, **fato observado no código** e **inferência**. Datas e aliases
   podem mudar: registre a data/hora da verificação. Se não houver rede/ferramenta, declare
   **NÃO VERIFICÁVEL** em vez de inventar.
4. **Viabilidade técnica da arquitetura:** avalie a proposta de rota nova
   `/api/v1/coach/livre/chat` no proxy Ktor existente (auth `X-Coach-Token`, rate limit/teto de
   corpo, modelo pinado no servidor, tools canônicas do `core:coach-contract`, thinking disabled,
   streaming SSE/NDJSON, montagem de `tool_calls` fragmentadas, `usage` com cache hit,
   cancelamento, erros tipados, budget/custo, logs sem payload) e o `DeepSeekCoachLivreEngine` no
   app (HTTP sem dependência nova, loop nativo de function calling, validação
   `CoachToolArguments` como autoridade, execução read-only no `CoachDataGateway`, eventos/
   streaming/cancelamento/deadline, proveniência, fallback AUTO→local→cards). Aponte riscos de
   implementação, incompatibilidades de API, problemas de streaming/parsing/cancelamento,
   limites de corpo/contexto, retry/duplicidade e qualquer simplificação/alternativa melhor.
5. **Decisões `DP-01..DP-15`:** veredito individual (**ACEITAR / AJUSTAR / REJEITAR** +
   justificativa). Verifique se as recomendações são coerentes com o pedido (nuvem default +
   local fallback/opção), com `AGENTS.md` e com a realidade técnica: default `deepseek-flash` ×
   Pro; non-thinking default × thinking; function calling nativo × dois passes; schema JSON
   completo vs `strict` beta; contexto ~32k/cache vs 1M; guardião D-03 (reparo/supressão) vs só
   prompt; autoridade/escrita read-only; fallback; supersessão do local-only/soak D-05/D-13;
   persistência sem schema; rollout/gates; custo/telemetria. Aponte decisões faltantes ou
   incoerentes (ex.: consentimento/ativação, retenção no provedor, escolha do usuário, score de
   custo, tratamento de `CHAT_SUMMARY`, privacidade vs logs, limites de escopo).
6. **Coerência normativa:** confronte o plano com `AGENTS.md`, ADRs 0097, 0073, 0051, 0084,
   0078, 0074, 0052–0055, 0056/0057/0063, 0004/0009/0029 e correlatos, `docs/PRIVACY.md`,
   `docs/SPORTS_SCIENCE.md`, PRDs (`PRD_IA_COACH`, `PRD_COACH_CHAT`, `PRD_IA_LOCAL`),
   `ARCHITECTURE.md`, `DECISIONS.md`, `TESTING.md`, `PROGRESS.md`, `ROADMAP.md`. O plano propõe
   um ADR 0099 e supersessões por seção; isso é suficiente? Há contradição não resolvida entre
   “privacidade não é restrição” (usuário 0) e regras antigas/`SPORTS_SCIENCE`/
   `PRIVACY`/prompt? A remoção do validador semântico legado + guardião D-03 preserva a regra de
   “nenhum número pessoal sem lastro”? A autoridade do motor determinístico e a proibição de
   escrita estão realmente preservadas? O plano mantém “apenas educação genérica” sem
   diagnóstico/prescrição personalizada? Falta atualizar algum documento/teste/copy/Data Safety?
7. **Completude do plano:** verifique se falta algo em:
   - arquitetura (interface de engine, router, DI/Hilt, ViewModel/controller, UI/badge/settings,
     `CoachOfflineViewModel`/model store, install/runbook);
   - dados (Room v34, `chat_turns`, `traceJson`, `CHAT_SUMMARY`, export/delete/reset, sem
     schema novo, persistência de proveniência);
   - ferramentas (schema JSON completo vs compacto local, tipos/enums/bounds/required,
     descrições, validação, erros de argumento, tool calls paralelas, `calculate`, paginação,
     `factsTruncated`, denylist/escopo);
   - contexto/memória (prefixo estável/cache, orçamento, corte, snapshot dinâmico, resumo
     contexto-nunca-fato, `get_chat_history`, tokens reais);
   - stream/cancelamento/erros/fallback/retry/BUSY/offline;
   - proxy/segurança (chave só no servidor, auth, rate/body, model pinado, sem server tools/web
     search, erros sem vazar corpo, timeouts, log sem payload, budget/custo, deploy/runbook);
   - avaliação (corpus 50 cenários suficiente? adições; gates mensuráveis/consequências;
     naturalidade cega; custo/latência; dados sintéticos; sem eval no CI);
   - riscos/omissões (modelo alias/versão, custo runaway, rate limit/outage, injeção de prompt,
     vazamento de chave, thinking/reasoning_content, falsos positivos do guardião D-03,
     regressão do local/testes/cobertura, WIP da árvore, etc.).
8. **Fatias `CP-00..CP-09`:** avalie granularidade, ordem, dependências e critérios de saída.
   Cada fatia cabe em uma sessão? A ordem auditoria/ADR → spike → contrato → proxy → engine →
   roteamento → memória → grounding → eval → docs é a melhor? Alguma fatia está grande demais
   (ex.: CP-03b/CP-04a/CP-05/CP-07) e precisa dividir? Falta alguma fatia (ex.: rollout feature
   flag, remoção/limpeza de legado, atualização de CI para o proxy, migração de conversa
   existente)? O default só muda depois de CP-08 + aceite? O rollback é realmente operacional
   sem downgrade de schema?
9. **Testes e avaliação:** avalie a estratégia de testes (contrato/domínio/app/proxy/UI/goldens),
   os gates pré-registrados (100% chamadas válidas, ≥90% limpos/45/50, 0 falha crítica, 0
   número sem lastro pós-CP-07, latência p95 <15s/TTFT<3s, custo/budget, fallback 100%, rubrica
   ≥4,0/preferência ≥70%), se são mensuráveis e honestos, se as consequências de falha são
   realistas, se falta medir algo (tokens/cache hit, taxa de tool calls/rodadas, supressões do
   guardião, falsos positivos, variância entre execuções, p95 em rede real) e se há risco de
   “consertar” gate reduzindo cobertura/afrouxando assert. Verifique se o plano cumpre
   `AGENTS.md` (TDD, gates, Kover, sem dependência injustificada, sem dados reais no CI, sem
   `fallbackToDestructiveMigration`).
10. **Alternativas e trade-offs:** confronte a tabela §6. Alguma alternativa foi descartada sem
    justificativa? Falta avaliar (ex.: streaming proxy→app por NDJSON vs SSE, Responses API/
    Anthropic API da DeepSeek, `strict` beta, thinking low only for “hard” requests, usar
    `deepseek-v4-pro` como roteamento por complexidade, fallback Go/OpenRouter, cache local de
    respostas, resumo gerado localmente vs nuvem, manter o contrato de dois passes por custo,
    guardião D-03 baseado em outro mecanismo, enviar tools do app vs canônicas no proxy)?
    Recomende mudanças concretas.

**Regras de conduta.**

- Não altere código de produção, testes, fixtures, o plano auditado, ADRs, prompts ou outros
  documentos existentes. O único arquivo que você pode criar é o relatório final em
  `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md`; se o ambiente não permitir escrita,
  devolva o relatório completo no chat.
- Nunca leia, copie, cole ou exponha dados reais de saúde, segredos, tokens, chaves de API,
  conteúdo de `fixtures/private/`, `docs/private/`, `_audit_backup/`, `.env` reais, keystores ou
  variáveis de ambiente sensíveis. Se precisar verificar presença de configuração, mostre só
  nomes/booleanos, nunca valores. Não execute chamadas pagas à DeepSeek nem imprima chaves.
- **Não confie em documentação como prova.** `ARCHITECTURE.md`, `PRIVACY.md`, `PROGRESS.md`,
  `ROADMAP.md`, PRDs, ADRs, este prompt e o próprio plano podem ter drift. Valide cada alegação
  contra código, build, testes, relatórios e comandos; quando algo só existir em documento,
  marque “documentado, não verificado no código”.
- Cite evidência reproduzível: caminho/linha, comando e trecho resumido da saída, commit/HEAD.
  Separe **fato observado no repo**, **fato externo oficial (DeepSeek)** e **inferência**.
- Se não tiver ferramentas de filesystem/shell/rede, declare isso no início e limite o relatório
  à consistência interna do texto; **não** finja ter verificado código, build, testes ou docs
  externas.
- Se algo não for verificável no ambiente (aparelho S24U, rede/chave DeepSeek real, qualidade
  percebida, deploy do proxy, status de produção, retenção do provedor, LGPD/Data Safety),
  marque **NÃO VERIFICÁVEL** e diga o que seria necessário para verificar. Não especule nem
  invente números.
- Seja criterioso e adversarial. Se o plano estiver correto em um ponto, confirme com evidência.
  Se estiver errado, refute com evidência e proponha a correção. Não elogie nem critique por
  estilo.
- Leia `AGENTS.md` antes de qualquer coisa. Respeite idioma (relatório em pt-BR; identificadores
  de código em inglês) e regras de privacidade. O usuário 0 afastou a privacidade como
  restrição **para o envio de dados ao modelo externo**, mas você ainda não deve expor segredos
  nem dados reais em relatório/log/comando.
- Ao rodar builds/testes, use apenas verificações/leitura; evite comandos destrutivos ou
  alteração de configuração/dados. Registre duração, resultado, falhas/flakes. Não commite nada.
  Não rode eval com token/chave real nem chamadas pagas; para o proxy, use testes existentes/
  servidor falso.

**Leituras obrigatórias iniciais.**

- `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` (plano auditado — leia inteiro).
- `AGENTS.md`, `README.md`.
- `docs/adr/0097-coach-livre-local-first-tools-open-chat.md`,
  `docs/adr/0073-deepseek-coach-upstream.md`, `docs/adr/0051-ia-coach-proxy.md`,
  `docs/adr/0084-ia-local-coach.md`, `docs/adr/0078-coach-read-only-data-and-open-voice.md`,
  `docs/adr/0074-coach-day-context-consent-v3.md` e correlatos conforme necessidade.
- `docs/PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md`,
  `docs/COACH_LIVRE_SPIKE_CL-01_2026-12-23.md`,
  `docs/AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md` (precedente de auditoria/estilo).
- `docs/PRD_IA_COACH.md`, `docs/PRD_COACH_CHAT.md`, `docs/PRD_IA_LOCAL.md`,
  `docs/PRIVACY.md`, `docs/SPORTS_SCIENCE.md` (§7, §8, §9, §13, §14, regras de segurança),
  `docs/ARCHITECTURE.md`, `docs/DECISIONS.md`, `docs/TESTING.md`, `docs/PROGRESS.md`
  (topo/sessões relevantes), `docs/ROADMAP.md`, `docs/RUNBOOK.md`.
- Código principal:
  - `core/coach-contract/src/main/kotlin/.../CoachLivrePrompts.kt`, `CoachLivreTools.kt`,
    `CoachSystemPrompts.kt`;
  - `core/domain/src/main/kotlin/.../coach/chat/*` (`ContextWindowPlanner.kt`,
    `CoachToolArguments.kt`, `CoachToolLoopPolicy.kt`, `CoachTracePolicy.kt`, `CoachChat.kt`),
    `coach/gateway/CoachGatewayContracts.kt`, `CoachCalculator.kt`, `CoachProvenance.kt`,
    `ChatTurn.kt`, `CoachMemoryPolicy.kt`;
  - `core/data/src/main/kotlin/.../coach/*` (`CoachMemoryRepository.kt`,
    `gateway/RoomCoachDataGateway.kt`, legado `CoachApi.kt`/`RoutingCoachApi.kt`),
    `core/data/.../db/MeuCoachDatabase.kt`, migrações v34;
  - `app/src/main/kotlin/com/meucoach/app/coach/litert/*` (`CoachLivreEngine.kt`,
    `LiteRtCoachLivreBackend.kt`, `CoachLivreBackend.kt`, `PlannerWindowNormalization.kt`,
    `FactsDigest.kt`, `PlanDigest.kt`, `HealthDigest.kt`, `LiteRtLocalEngine.kt`),
    `app/src/main/kotlin/com/meucoach/app/ui/coach/*` (`CoachLivreChatController.kt`,
    `CoachViewModel.kt`, `CoachLivreScreen.kt`, `CoachProvenanceBadge.kt`, `CoachLivreLabels.kt`),
    `app/src/main/kotlin/com/meucoach/app/di/CoachModule.kt`,
    `app/src/main/kotlin/com/meucoach/app/ui/data/coach/CoachOfflineViewModel.kt`,
    `app/build.gradle.kts`, `install.sh`;
  - `infra/coach-proxy/src/main/kotlin/com/meucoach/proxy/Main.kt`,
    `infra/coach-proxy/build.gradle.kts`, `.env.example`, `docker-compose.yml`;
  - `app/src/debug/kotlin/com/meucoach/app/coach/probe/LiteRtCl09EvalActivity.kt` (harness/scorer
    sintético), `app/src/test/kotlin/com/meucoach/app/coach/litert/CoachLivreEngineTest.kt`,
    `app/src/test/kotlin/com/meucoach/app/ui/coach/CoachLivreChatViewModelTest.kt`,
    `core/coach-contract/src/test/.../CoachLivreContractTest.kt`,
    `infra/coach-proxy/src/test/.../*`.

**Verificações mínimas obrigatórias.**

1. **Estado do repositório:** `git rev-parse HEAD`, `git status --short`, `git log --oneline -10`.
   Registre HEAD, branch, arquivos novos/não rastreados relevantes (plano/prompt) e o WIP
   alheio; não o altere.
2. **`CP-C-01..CP-C-20`:** confira cada alegação diretamente no código/docs; para cada uma
   produza veredito + evidência (arquivo/linha/comando). Confira os números: 1/9 e 0/3 (CL-01),
   34/50/5/10/1 (CL-09 r35), 4.096/700/1.000 (orçamento), 8/4/60s (loop), 4.631 `@Test`/207
   goldens/67 proxy (ou contagem atual), 15 ferramentas, D-03 ausente, `CHAT_SUMMARY` sem
   escritor de produção, proveniência local fixa, rota legada `response_format=json_object`.
3. **DeepSeek oficial:** consulte as URLs oficiais citadas (com data/hora) e compare com §4 do
   plano (modelos/versões, 1M/384K, tools non-thinking/thinking, `reasoning_content` com
   tools, `strict` beta, caching/usage, preços pico/off-peak, JSON output). Se não houver rede,
   marque NÃO VERIFICÁVEL. Não chame a API paga.
4. **Proxy/segurança:** leia `Main.kt` inteiro relevante e `.env.example`/compose; verifique o
   que já existe vs o que a rota nova exigiria; avalie auth/rate/body/budget/logs/erros/
   streaming/cancelamento; não exponha valores de env/chave. Rode
   `./gradlew -p infra/coach-proxy test` se possível (registre duração/resultado) e
   `python3 tools/check_docs.py`.
5. **App/contrato:** verifique a viabilidade de extrair a interface de engine substituindo o
   tipo concreto no controller/ViewModel/DI; confirme que o local pode permanecer intocado; leia
   `ContextWindowPlanner`/`CoachToolLoopPolicy`/`CoachToolArguments`/`CoachLivreTools` e avalie
   os novos contratos propostos; confira se há dependência nova ou API Android/Compose afetada.
6. **Testes/gates:** rode as verificações leves/seguras que couberem (no mínimo `spotlessCheck`
   se útil, `python3 tools/check_docs.py`, contagem de `@Test`; evite full build se o ambiente
   não comportar, registre). Avalie os gates propostos contra `AGENTS.md`/`TESTING.md` e a
   realidade do baseline.
7. **Completude/omissões:** procure o que o plano não menciona e deveria (ex.: detalhes de
   deploy/CI do proxy; configuração de `install.sh`/token; consentimento/ativação/onboarding;
   UI de escolha e badge; mudanças em `CoachViewModel`/`CoachLivreChatController`/DI; tratamento
   de erro/cancelamento/fallback; privacidade do `traceJson`/export/Data Safety; retenção
   DeepSeek; limites de request/response; prompt injection; guardião D-03 e falsos positivos;
   custo/tokens/cache; observabilidade sem payload; modelo alias/versão; WIP do repo; rollback;
   remoção/limpeza de legado; contagem de testes/cobertura).

**Perguntas específicas que o relatório deve responder explicitamente:**

- O plano realmente entrega “modelo pago além do local” com o token DeepSeek já existente, ou
  há contradição (ex.: proxy legado incompatível, chave no lugar errado, default que ainda não
  funciona sem nova rota, fallback inexistente)? Liste os bloqueios P0/P1/P2.
- Function calling nativo em loop único é a escolha certa frente a dois passes? Alguma
  condição do CP-01 deveria mudar o desenho antes de escrever produção? O gate ≥90%/45/50 e
  os demais são mensuráveis e justos?
- A rota `/api/v1/coach/livre/chat` e o contrato de streaming proposto são seguros/viáveis no
  Ktor/pin atual? Falta algum detalhe de protocolo (tool_call_id, mensagens `tool`, usage,
  reasoning_content, finish_reason, cancelamento, erro, limite de corpo)? O proxy deve enviar
  tools ou o app deve enviar? O modelo pode ser pinado no servidor?
- Thinking disabled é a melhor decisão inicial? O que muda se a DeepSeek mudar o default/alias
  ou se quisermos thinking depois? O plano trata `reasoning_content` corretamente?
- Contexto ~32k/cache é suficiente/seguro? O desenho de prefixo estável/snapshot dinâmico é
  implementável com `chat_turns` v34 sem schema novo? Falta decisão sobre `CHAT_SUMMARY`?
- O guardião D-03 proposto é determinístico, testável e sem falsos positivos inaceitáveis? A
  regra de reparo/supressão respeita “nunca exibir em silêncio” e “não rejeitar a resposta
  inteira”? Há alternativa melhor?
- As decisões DP-01..DP-15 cobrem produto, segurança, dados, custo, rollout e documentação?
  Alguma deve ser rejeitada/ajustada? Falta decisão explícita (ex.: consentimento/ativação,
  disclosure de nuvem, retenção/provider-side, opt-in de thinking, Orçamento, CI do proxy)?
- As fatias CP-00..CP-09 são pequenas/verificáveis/ordenadas? O que deve virar spike/gate
  antes de código? O que pode ser removido/adiado sem perda? Falta atualizar `AGENTS.md`,
  ADR 0097/0073, `PRIVACY`, PRDs, `DECISIONS`, `TESTING`, `PROGRESS`, `ROADMAP`, `RUNBOOK`,
  `install.sh`, compose/env?
- O plano é auditável (ledger verificável, alegações sem número inventado, separação
  fato/inferência, critérios de falha escritos)? Aponte qualquer alegação não verificável ou
  incorreta.

**Estrutura esperada do relatório** (em pt-BR, objetivo, sem elogios):

1. Cabeçalho: data, HEAD/estado do repo, métodos/ferramentas usados, o que foi/não foi
   executado, separação de evidência.
2. Veredito executivo e bloqueios P0/P1/P2 antes de código de produção.
3. Tabela `CP-C-01..CP-C-20` (alegação resumida, veredito, evidência [FATO/DOC/EXT/INF],
   correção).
4. Avaliação por seção do plano (§1..§15) e veredito de `DP-01..DP-15` (tabela).
5. Avaliação das fatias `CP-00..CP-09`, testes/gates e omissões.
6. Respostas explícitas às perguntas acima.
7. Correções concretas recomendadas (mínimas, sem reescrever o plano inteiro) e itens que
   devem bloquear avanço.
8. Limitações da auditoria / itens NÃO VERIFICÁVEIS.
