# Prompt de continuação — CP-07 (guardião determinístico D-03 no caminho pago) — 26/12/2026

Use este texto como prompt inicial da próxima sessão no OpenCode.

---

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose, Hilt,
Room, proxy Ktor), no repositório `/home/rafaellima/Projects/meucoach`, branch `dev`. Continue o
plano do Coach Livre com DeepSeek **uma fatia por sessão**; você não é o auditor. Não atravesse
gate. Nesta sessão execute **somente CP-07 — guardião determinístico D-03 puro + integração no
engine pago com buffer do turno final** — sem iniciar CP-06b (`CHAT_SUMMARY` gerado), CP-08
(eval/deploy/smoke/aceite/flip) nem CP-09 (limpeza/docs finais/`install.sh`). O default do Coach
Livre continua **LOCAL** até o flip nomeado pós-CP-08 + aceite (P0-2); nenhuma chamada de nuvem sai
do aparelho sem preferência AUTO persistida + consentimento DP-16 versionado + proxy configurado;
`DEEPSEEK_API_KEY` nunca no app/APK/BuildConfig/repo/log/prompt; nenhuma chamada paga em teste/CI;
`COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` continuam intocados até CP-09 (não são
kill-switch do novo roteamento); commits somente com pedido explícito do usuário 0.

**Estado inicial a reconfirmar (não assuma):** rode `git rev-parse HEAD`, `git status --short` e
`git log --oneline -5`. O HEAD esperado é o commit que concluiu CP-06a
(`feat(coach): calibra contexto e prova de cache no caminho pago (CP-06a)`), branch `dev`, árvore
limpa (este prompt deve estar rastreado nesse commit). Se houver WIP alheio novo, preserve-o e não
o commite junto.

**CP-06a já entregue no app (base desta fatia):**
- **Contexto/cache (`core/domain/.../chat/CloudContextPlanner.kt`):**
  `CloudContextBudget` com defaults 32.000 tokens/3,5 chars/token/1.200 reserva/500 margem/8
  overhead, validado e configurável; KDoc registra a taxa declarada vs smoke CP-01 (A 65,27%/B
  80,20% de cache hit; calibração exata **NÃO VERIFICÁVEL** sem `usage`/chars por request no
  CP-08). `CloudContextPlanner` com prefixo estável byte-reprodutível (system fixo + histórico
  cronológico + snapshot sem nome só no fim + pergunta atual nunca cortada), corte oldest-first,
  `fits=false` em overflow, resumo `CHAT_SUMMARY` como `Resumo (contexto, nunca fato): …`,
  orientação determinística `get_chat_history` com `historyIncluded`/`historyDropped` quando há
  corte, e auxiliares puros `estimateRequestPromptTokens`/`fitsInBudget`.
- **Engine pago (`app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekCoachLivreEngine.kt`):**
  cada rodada reconstrói as mensagens como plano base + passback verbatim; budget aplicado em
  todas as rodadas; overflow inicial/de passback vira `Error(CONTEXT_OVERFLOW)` sem rede;
  `factsTruncated` e corte de fatos sinalizados; `usage` real do `done`
  (`promptTokens`/`completionTokens`/`cacheHitTokens`/`cacheMissTokens`/`totalTokens`/latência)
  logado só estruturalmente; cliente/contrato/domínio puros preservados.
- **Buffer P0-1 já pronto para o guardião:** a costura nomeada `CoachLivreFinalTurnGate`
  (`gate(text: String, grounding: CloudGroundingFacts): String`, pass-through hoje) fica em
  `DeepSeekCoachLivreEngine.kt` e é chamada **antes** de qualquer `Generating`/`TextDelta`/`Done`;
  o turno final é acumulado em memória até `done`, passado ao gate com texto completo +
  `CloudGroundingFacts(question, facts)`, e só depois aprovado emite `Generating` → deltas
  determinísticos (12 chars, fronteira de palavra, surrogate-safe) → um único `Done`
  (proveniência `proxy` + `model` real, trace D-11, `factsTruncated`). Gate devolvendo vazio hoje
  vira `Error(INFERENCE)` sem `TextDelta`/`Done`; cancelamento/timeout/erro/parse/finish_reason
  anormal não emitem parcial.
- **Formato de fatos já decidido (CP-02):** `CloudFact(tool, content, failed, truncated)` e
  `CloudGroundingFacts(question, facts)` em `core/domain/.../chat/CloudFacts.kt`; `usableFacts`
  exclui chamadas `failed`; `usableText()` só de fatos utilizáveis; `CloudFact` só aceita as 15
  tools read-only; resumo/`CHAT_SUMMARY` nunca vira fato de grounding; `null` ≠ 0.
- **Estado de testes/goldens:** **4.843 `@Test` canônicos** (`app` 2.490; `core:domain` 1.745;
  `core:data` 387; `core:model` 75; `core:coach-contract` 30; proxy 116) e **208 goldens**; `check`
  final verde em 3m21s (226 tarefas), `spotlessCheck`/`:app:assembleDebug`/`check_docs` verdes;
  o commit CP-06a é o HEAD desta sessão.

**Premissas que continuam valendo:** default **LOCAL** até o flip nomeado pós-CP-08 + aceite
(P0-2); AUTO só pode chamar nuvem com preferência persistida + DP-16 aceito + proxy configurado;
`DEEPSEEK_API_KEY` nunca no app/APK/BuildConfig/`install.sh`/repo/log/prompt (o app só conhece
`COACH_PROXY_URL`/`COACH_PROXY_TOKEN`); motor determinístico continua única autoridade de
treino/plano/carga e o guardião **não** decide treino nem cria regra nova; as 15 tools continuam
read-only; `reasoning_content` nunca exibido/persistido/logado; sem schema Room novo; sem
dependência nova; sem dado real/segredo; sem chamada paga à DeepSeek em teste/CI (fakes/servidor
HTTP falso local/loopback); `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados até CP-09;
`core:coach-contract`, `core:data`, motor/prescrição e `SPORTS_SCIENCE.md` sem mudança nesta
fatia; UI/goldens (208) devem permanecer bytes-idênticos; logs sempre estruturais (sem
pergunta/resposta/prompt/argumentos/resultados/números crus/token/reasoning); commits só com
pedido explícito do usuário 0.

**Leituras obrigatórias antes de editar (nesta ordem):**
1. `AGENTS.md` — regras vigentes (camadas puras, motor determinístico como única autoridade,
   15 tools read-only, sem `fallbackToDestructiveMigration`, privacidade, Definition of Done,
   Context7 antes de API nova de biblioteca, design system quando houver UI).
2. `docs/PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — item **13. CP-07** e
   premissas P0-1..P0-4 (destaque P0-1 buffer/guardião e P0-2 default LOCAL).
3. `docs/adr/0099-coach-livre-deepseek-cloud.md` — §2.3 (buffer × guardião D-03, `CoachLivreFinalTurnGate`,
   reparo 1 tentativa/tetos nomeados, supressão por frase/fecho, `trace` preservado), DP-09,
   §2.5/DP-16, DP-08/CP-06a e §7 CP-07.
4. `docs/adr/0097-coach-livre-local-first-tools-open-chat.md` — §2.5 (D-03 em camadas: gerais/
   didáticos/contas livres; pessoais só de resultado de ferramenta na mesma conversa; divergência
   → reparo/supressão, nunca exibição silenciosa nem rejeição da resposta inteira) e D-01/D-02.
5. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — P0-1 (streaming × guardião
   incompatível se exibido antes; buffer já pronto), P1-2/P1-3 (deadline/rodadas/custo do reparo),
   P1-7/P1-12 (proveniência/nome), P1-9/CP-06a (cache por `usage`), e a orientação do CP-07:
   prompt/tetos do reparo, texto de supressão nomeado, meta numérica pré-registrada de falsos
   positivos em respostas limpas (ex.: ≤5% dos limpos com supressão, a registrar antes do eval),
   sem reintroduzir o validador semântico legado.
6. `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` §5.7 (guardião D-03 detalhado), §8 CP-07 e
   §9.2 (gate de grounding pós-CP-07; classes de janela/referente não cobertas pelo guardião
   numérico), `docs/PROGRESS.md` (topo CP-06a/CP-05b e sessões), `docs/TESTING.md` (**4.843
   `@Test`**, 208 goldens), `docs/ROADMAP.md`, `docs/PRIVACY.md` (só se copy/estado mudar),
   `docs/RUNBOOK.md` §9.1 (não alterar deploy nesta fatia).
7. Código/testes afetados:
   - `core/domain/src/main/kotlin/com/meucoach/core/domain/coach/chat/CloudFacts.kt`,
     `CloudContextPlanner.kt`, `CoachChat.kt`, `CoachToolLoopPolicy.kt` (leitura;
     `CloudGroundingFacts`/`CloudFact` são a entrada do guardião);
   - `app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekCoachLivreEngine.kt`
     (`CoachLivreFinalTurnGate`, `emitFinalAnswer`, `runLoop`, `sendRound`, `processToolRound`,
     `run.facts`, `run.trace`, `factsTruncated`, deadline/rodadas/caps);
   - `app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekLivreClient.kt`
     (`CoachLivreCloudClient`/eventos NDJSON/`usage`/cancelamento — provável reuso para o reparo,
     sem alterar contrato do proxy);
   - `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreResultRenderer.kt` (formato dos
     fatos renderizados que o guardião precisa normalizar), `CoachLivreEngine.kt` local apenas
     leitura (não mudar caminho local nesta fatia);
   - `app/src/main/kotlin/com/meucoach/app/coach/RoutingCoachLivreEngine.kt` (fallback pré-delta;
     conferir que erro/vazio do guardião não vira exibição parcial nem fallback condenado);
   - `infra/coach-proxy` **somente leitura** para confirmar que o reparo usa o mesmo protocolo
     fechado (`messages`), sem rota/limite/campo novo; não alterar o proxy nesta fatia;
   - testes: `core/domain/src/test/.../CloudFactsTest.kt`, novo `CoachGroundingGuardTest.kt` (ou
     equivalente em `core:domain/.../chat/`), `CloudContextPlannerTest.kt`,
     `app/src/test/.../cloud/DeepSeekCoachLivreEngineTest.kt`, `DeepSeekLivreClientTest.kt`,
     `DeepSeekLivreWiringTest.kt`, `RoutingCoachLivreEngineTest.kt`,
     `CoachLivreChatViewModelTest.kt`, `CoachLivreProvidersTest.kt` (regressão; sem mock novo de
     nuvem no controller/ViewModel).

**Tarefa desta sessão — somente CP-07 (guardião D-03 determinístico):**

1. **`CoachGroundingGuard` puro no domínio (`core/domain/.../chat/`):**
   - módulo puro (sem Android/Room/rede/LLM), determinístico, testável isolado, com entrada
     `CloudGroundingFacts` (pergunta atual + fatos das tools desta resposta; `usableFacts` exclui
     `failed`, `truncated` sinalizado; resumo nunca é fato) + texto final candidato e saída
     tipada fechada (ex.: `Approved`/`Repaired`/`Suppressed`/`NeedsRepair` ou equivalente) com
     flags/contagens estruturais, sem números/texto crus em `toString`/log.
   - **Normalização de equivalências:** pace relógio ↔ segundos por km (`5:00/km` ↔ `300 s/km`,
     `8:20/km` ↔ `500 s/km`), sono em horas/minutos ↔ minutos (`6h47` ↔ `407 min`, `7h` ↔
     `420 min`, `45 min`), distância `km` ↔ `m` (`5 km` ↔ `5000 m`), tempo `h:mm`/`min` ↔ `s`,
     FC/bpm, `%`/10, RPE/check-in, decimais com vírgula/ponto, arredondamentos/faixas
     explicitamente aceitos; datas/horas ambíguas com cuidado (não transformar `null` em `0`).
   - **Permitidos:** números da **pergunta atual**; conhecimento geral, exemplos didáticos e
     contas gerais; resultados de `calculate`; valores presentes apenas em fatos utilizáveis das
     tools desta resposta; ausência honesta (“não está registrado”, “não foi encontrado”).
     **Proibido:** número **pessoal** em contexto de métrica/unidade (pace, tempo, distância, FC,
     sono, check-in, carga, datas de corrida/plano etc.) sem lastro nos fatos utilizáveis,
     pergunta, `calculate` ou marcador didático claramente não-pessoal; algarismos/dígitos
     inventados, arredondamento não suportado, valores de fato `failed`/`truncated` fora do
     trecho disponível, e qualquer número do resumo `CHAT_SUMMARY` como fonte pessoal.
   - **Conservador e de alta precisão:** não reintroduzir o validador semântico legado (não
     barrar tópico/palavra/tamanho; não rejeitar a resposta inteira por causa de uma frase);
     falso positivo em resposta limpa deve ser baixo; definir e registrar **meta numérica
     pré-registrada** de falsos positivos/supressão em respostas limpas antes do eval (ex.: ≤5%
     dos limpos com supressão, com testes sintéticos limpos) e documentar que o eval real mede no
     CP-08; não afrouxar a meta depois de medir.
   - **Ação em camadas:** violação detectável → relatório/feedback estruturado mínimo para o
     reparo (sem expor valores de terceiros; o texto é do próprio usuário; apenas campos/classes
     ou instrução curta definida e testada) → após 1 tentativa de reparo, se persistir, suprimir
     **por frase/trecho divergente** (não a resposta inteira se restar conteúdo útil), com
     **texto determinístico de fecho** nomeado e testado; se o texto suprimido ficar vazio →
     erro tipado/fallback nomeado (definir exatamente, sem exibir vazio em silêncio). `trace`/
     “Dados usados” continuam preservados.
   - `null` ≠ 0: ausência de dado/valor não vira zero nem número inventado; fato ausente/falho não
     financia número pessoal; formalizar em testes.

2. **Integrar o guardião no engine pago com buffer P0-1 e reparo de 1 tentativa:**
   - plugar o guardião na costura `CoachLivreFinalTurnGate`/`emitFinalAnswer` do
     `DeepSeekCoachLivreEngine` **antes** de qualquer `Generating`/`TextDelta`/`Done`; texto final
     continua bufferizado em memória até aprovação final; texto de rodada de tool nunca vira
     `TextDelta`; nenhum delta parcial exibido antes de guarda.
   - **Reparo:** no máximo **1 tentativa** nomeada e testada, usando o mesmo protocolo fechado do
     proxy (`messages` apenas; sem campo/rota nova), com prompt/feedback estruturado curto
     definido no código/domínio, respeitando tetos nomeados de custo/rodadas/tokens/contexto e o
     **deadline total compartilhado** (`CoachToolLoopPolicy.TOTAL_DEADLINE_MS` e budget
     `CloudContextBudget`/`fitsInBudget`); decidir e documentar como o reparo conta em
     `requestIndex`/`rounds`, se pode usar tools read-only (mesmas 15/limites/trace) e como
     `trace`/`facts`/`factsTruncated`/`usage` são preservados ou acumulados; nunca exceder 4
     rodadas/8 chamadas/60s do total nem criar loop/reparo recursivo; falha/timeout/erro/parse/
     `finish_reason` anormal do reparo não vira parcial nem `Done` com texto divergente;
     cancelamento vira `Cancelled` sem texto/`Done`.
   - **Supressão/fecho:** se a segunda validação ainda tiver divergência, aplicar supressão por
     frase com fecho determinístico (ou `Error` tipado/fallback nomeado se vazio), preservando
     `trace` e proveniência real quando houver `Done`; único `Done` por resposta; nunca exibir
     a frase divergente silenciosamente nem parcial; em sucesso aplicar `Generating` →
     `TextDelta`s determinísticos → `Done` uma vez.
   - **Logs:** apenas estruturais com contagens/tipos (`approved`/`repair_attempt`/`repaired`/
     `suppressed`/contagens de frases/números, latência/rodadas/tokens/cache); nunca texto,
     pergunta, resposta, números crus, argumentos, resultados ou `reasoning_content`. Reusar logs
     estruturais de `usage` do CP-06a.
   - **Invariância do caminho local:** `CoachLivreEngine` local, controller/ViewModel/UI e
     roteamento default LOCAL continuam sem mudança de comportamento; nenhuma nuvem sem DP-16.
   - Se precisar ajustar `CloudGroundingFacts`/`CloudFact` para contemplar classe/origem/truncamento
     sem quebrar contrato compartilhado, faça mudança mínima no domínio puro com testes de
     compatibilidade/anti-drift; **não** alterar `core:coach-contract`/proxy/schema nesta fatia
     salvo necessidade estritamente justificada e registrada (não há requisito novo de rota).

3. **Testes (TDD vermelho→verde quando possível; fakes/servidor HTTP falso local/loopback; sem
   dados reais nem chamada paga):**
   - **domínio (`CoachGroundingGuardTest` + regressões):** equivalências de pace/tempo/distância/
     FC/sono/check-in/percentuais/decimais/arredondamentos; números da pergunta; didáticos e contas
     gerais; `calculate`; invenção sem tool; tool vazia/falha/desconhecida; fato truncado;
     `null`≠0; resumo nunca financia número pessoal; texto longo/múltiplos números; frase limpa
     com número não-pessoal; falso positivo em resposta limpa; ação `Approved`/reparo/supressão
     por frase/fecho determinístico/vazio → erro tipado; `toString`/logs sem valores crus.
   - **engine (`DeepSeekCoachLivreEngineTest`):** guardião aprovado emite `Generating`/deltas/
     `Done` únicos com proveniência real; divergência chama reparo no máximo 1 vez dentro de
     deadline/budget/rodadas, passback/protocolo fechados, `usage` estrutural preservado;
     reparo corrigido → só resposta corrigida é emitida, sem `Done` duplicado; divergência
     persistente → supressão por frase/fecho determinístico sem frase divergente, `trace`
     preservado; texto todo suprimido → erro/fallback tipado sem `TextDelta`/`Done` vazio;
     reparo com timeout/erro/cancelamento sem parcial; gate continua antes de qualquer texto
     (buffer P0-1); tool round não vira `TextDelta`; resumo não vira fato; overflow/contexto sem
     rede; logs só contagens/tipos sem payload; regressões de CP-06a (prefixo/passback/budget/
     `factsTruncated`/usage/cancel/timeout) verdes sem retoque de assert.
   - **client/wiring/controller:** regressão de `DeepSeekLivreClientTest` (NDJSON/usage/cache/
     cancelamento/erros sem vazar payload), `DeepSeekLivreWiringTest` (controller/ViewModel sem
     DeepSeek/HTTP/`CoachApi`; `DEEPSEEK_API_KEY` ausente do BuildConfig; default LOCAL + DP-16 sem
     consentimento nunca chama nuvem), `RoutingCoachLivreEngineTest` (fallback só pré-delta;
     guardião/erro não exibe parcial), `CoachLivreChatViewModelTest`/`CoachLivreProvidersTest`
     (persistência/trace/proveniência sem regressão).
   - **contagens:** atualizar a contagem canônica de `@Test` a partir de **4.843** pelo método de
     `tools/check_docs.py`; atualizar `docs/TESTING.md` com a nova contagem e evidência da fatia;
     sem retoques de assert em testes existentes sem justificativa.

4. **Invariância de produto/segurança (não atravessar gate):**
   - default continua **LOCAL**; nenhuma chamada de nuvem sem DP-16 explícito/versionado/in-app;
     nenhuma chamada paga em teste/CI; `DEEPSEEK_API_KEY` nunca no app/APK/BuildConfig/
     `install.sh`/repo/log/prompt; sem schema Room novo; sem dependência nova; sem alterar
     `infra/coach-proxy`, `core:coach-contract`, `core:data`, motor/prescrição, `SPORTS_SCIENCE.md`,
     `install.sh`, `app/src/debug`/`testDebug`, UI/goldens (**208 goldens bytes-idênticos**; se
     alguma UI/copy mudar por necessidade justificada, seguir revisão visual registrada e
     atualizar docs); `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados até CP-09;
     logs apenas estruturais; commit só com pedido explícito do usuário 0.

5. **Documentação/gates:** atualizar `docs/PROGRESS.md` (sessão CP-07 com comandos/durações/
   resultados reais e meta de falsos positivos pré-registrada), `docs/TESTING.md` (nova contagem
   canônica e evidências do guardião/reparo/supressão), `docs/ROADMAP.md` (versão nova),
   `docs/adr/0099-coach-livre-deepseek-cloud.md` se o estado mudar (DP-09/CP-07), `docs/PRIVACY.md`
   se copy/estado de supressão mudar; rodar `python3 tools/check_docs.py` e `git diff --check`;
   rodar testes focados da fatia, `./gradlew spotlessCheck --no-parallel`,
   `./gradlew :app:assembleDebug --no-parallel`, `./gradlew check --no-parallel` (nunca dois
   Gradle em paralelo; `spotlessApply` antes da rodada final se necessário; se flake alheio falhar
   sob carga, provar isolado e registrar sem afrouxar gate). Goldens: não regravar sem
   motivo/revisão visual registrada. Nada commitado nem enviado sem pedido explícito.

**Não fazer nesta sessão:**
- Não iniciar CP-06b (`CHAT_SUMMARY` gerado/`recordChatSummary`), CP-08 (eval/deploy/smoke/
  aceite/flip) nem CP-09 (limpeza/docs finais/`install.sh`); não trocar o default para AUTO/nuvem;
  não conectar `DeepSeekLivreClient`/`DeepSeekCoachLivreEngine`/HTTP à UI/controller/ViewModel;
  não implementar chamada real à DeepSeek em teste/CI; não colocar `DEEPSEEK_API_KEY` em lugar
  nenhum; não remover `infra/coach-proxy`, legado ou `COACH_LOCAL_ROUTING`; não tocar schema Room
  v34/`core:data`/motor/prescrição/`SPORTS_SCIENCE.md`/`install.sh`/`app/src/debug`/`testDebug`/
  dependências; não usar dados reais/segredos/`fixtures/private/`/`docs/private/`; não prometer
  cache 100%/retenção zero/TTL no provedor; não reintroduzir validador semântico legado nem
  desligar o guardião em silêncio; não declarar gates §9.2 completos verdes (o protocolo completo
  do CP-01 e a rubrica cega n=40 seguem para CP-08).

**Ao final, apresente:** o que mudou (módulo puro `CoachGroundingGuard`, normalização/regras de
grounding, reparo 1 tentativa com tetos nomeados, supressão por frase/fecho determinístico,
integração no `DeepSeekCoachLivreEngine`/buffer P0-1, logs estruturais, testes), comandos e
resultados reais (duração inclusa), meta de falsos positivos pré-registrada e o que ficou pendente
e o **próximo passo exato: CP-08** — eval final + deploy/smoke + aceite (sem flip antes de CP-08
verde + aceite explícito do usuário 0) — **sem iniciar CP-08 e pare** sem iniciar a próxima
fatia.
