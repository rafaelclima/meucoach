# Auditoria independente — Plano “Coach Livre” (modelo local, leitura total, conversa aberta)

**Data:** 23/12/2026 · **Auditado:** `docs/PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md` v0.1
**HEAD auditado:** `73ecebc00d653fca6e0cbb9d0433babcf8dc608c` (`feat(designsystem): bottom bar em pílula flutuante de vidro líquido (ADR 0096)`)
**Método:** adversarial, somente leitura. Nenhum arquivo de produção, teste, fixture ou doc existente foi alterado; o único arquivo criado por esta auditoria é este relatório. Nenhum dado real de saúde, `fixtures/private/`, `docs/private/` ou `_audit_backup/` foi lido.

---

## 1. Cabeçalho — ambiente, comandos e limites

| Item | Valor |
|---|---|
| SO / máquina | Linux x86_64 (Omarchy), 23/12/2026 ~13:51 -03 |
| JDK | OpenJDK Temurin 17.0.2 |
| Android SDK | platforms android-35/36/37 presentes; `compileSdk 37`, `targetSdk 36` (`app/build.gradle.kts:13,18`) |
| LiteRT-LM pinado | `litertlm = "0.20.1"` (`gradle/libs.versions.toml:28`), `implementation(libs.litertlm.android)` (`app/build.gradle.kts:163`) |
| Aparelho conectado | **nenhum** — `adb devices` vazio. Nada on-device foi medido nesta sessão. |
| Estado do repo | `git status --short`: `M docs/PROGRESS.md` (sessão docs-only do plano, pré-existente), `?? docs/PLANO_...md`, `?? docs/PROMPT_...md` (os dois documentos da tarefa) |

**Comandos executados (resultado/duração):**

| Comando | Resultado |
|---|---|
| `git rev-parse HEAD`, `git status --short`, `git log --oneline -10` | HEAD `73ecebc0`; log confere (ADR 0096 no topo) |
| `python3 tools/check_docs.py` | **OK** — `Room v33, weekly-plan-v20, 4935 @Test, links resolved, 24 evidence DOIs` |
| `./gradlew spotlessCheck` | **BUILD SUCCESSFUL** (~5 s) |
| `./gradlew :core:domain:test :core:coach-contract:test` (1ª vez: UP-TO-DATE) → resultados removidos de `build/` e reexecução real com `--no-build-cache` | **BUILD SUCCESSFUL (~7 s)**: `core:domain` **1891 testes, 0 falhas/erros/skipped**; `core:coach-contract` **14 testes, 0 falhas** |
| `javap` sobre a AAR real `litertlm-android-0.20.1-api.jar` (cache Gradle local) | API 0.20.1 confirmada no binário (ver §6.1) |
| Context7 (`/google-ai-edge/litert-lm`, 1 resolve + 3 query-docs) | **A versão 0.20.1 não está indexada**; o serviço serve a **v0.20.0** (“closest indexed release”) — ver C-11 |
| `adb devices` | vazio |

**Não executado nesta auditoria:** `./gradlew check` completo, `koverVerify`, `lint`, `assembleDebug`, Roborazzi, qualquer medição/eval on-device, TalkBack real. A baseline de testes acima é parcial por desenho (domínio+contrato+spotless+docs); o restante consta como **NÃO VERIFICADO** (§10), não como verde presumido.

**Separação de evidência:** neste relatório, **[FATO]** = observado em código/binário/comando nesta sessão; **[DOC]** = só consta em documento (não verificado no código); **[INF]** = inferência do auditor.

---

## 2. Veredito executivo

**APROVADO COM RESSALVAS — pode começar por CL-00 (docs) e CL-01 (spike debug-only); NÃO pode ainda escrever código de produção nem criar o ADR 0097 como esboçado.**

O diagnóstico do plano está substancialmente correto (C-01..C-10: 7 CONFIRMADO, 3 PARCIAL com exageros pontuais; nenhuma alegação central refutada) e a direção — local-only, ferramentas read-only tipadas, motor como única autoridade de treino — é a arquitetura certa para o pedido do usuário 0. Mas a auditoria muda 5 pontos materiais:

1. **D-03 e D-09, como escritas, são incompatíveis com regras vinculantes** (`AGENTS.md:40`, ADR 0078, `SPORTS_SCIENCE.md:701`): “número pessoal sem allow-list, exibido mesmo errado” e “sem allow-list de privacidade” contradizem o próprio desenho de ferramentas tipadas do plano. Forma aceitável: números gerais/contas livres; número **pessoal** deve rastrear a resultado de ferramenta (reparo/supressão, não exibição silenciosa).
2. **O orçamento de contexto do §4.3 não fecha com o desenho do §4.2**: são **15 ferramentas** nomeadas (não 6–10), e rodadas de ferramenta acumulam tokens na mesma conversa — o teto de 700 tokens para system+tools e 1.000 para resultados não foi demonstrado e provavelmente não sustenta o contrato completo. O spike CL-01 precisa medir **as 15 descrições reais serializadas** e o custo cumulativo por rodada antes de qualquer promessa.
3. **Há contradição não resolvida entre o `ContextWindowPlanner` (reconstrói histórico a cada turno) e uma `Conversation` persistente do LiteRT-LM** (histórico interno não truncável no meio). O plano precisa escolher um modelo — rebuild stateless por turno (paga prefill repetido) ou conversa viva (planner só na criação) — e medir o custo dessa escolha.
4. **§4.2 está completo em tabelas (16/16) mas não sustenta “acesso total” nem o teste de cobertura proposto**: ~19 stores fora do Room (a maioria SharedPreferences, 3 em arquivo) ficam invisíveis a um teste que só falha em entidade nova; e falta a **denylist de campos** (GPS/lat-lon, serial FIT, `deviceName`, `rawFilePath`, `avatarPath`/foto, `locationKey`, peso/altura vs. M-11, lixeira `deletedAt`).
5. **A lista de docs a atualizar (§11) omite `SPORTS_SCIENCE.md` e os ADRs 0009/0029/0052–0055**: D-01 altera regras de ciência codificadas (`SPORTS_SCIENCE.md:68,681-683,701,852-863`), exigindo revisão coordenada da fonte de verdade (`AGENTS.md:59`), não só ADR novo + PRDs.

### P0 bloqueantes antes de código de produção (resumo; detalhe em §9)

- **P0-1:** reformular D-01/D-03/D-09 (educação genérica ≠ aconselhamento personalizado; grounding em camadas; “sem allow-list remota, com contrato mínimo necessário local”).
- **P0-2:** CL-00 incluir emenda a `SPORTS_SCIENCE.md` + supersessão parcial de ADR 0009/0029 e menção a 0052–0055/0004; corrigir índice de `DECISIONS.md` (tabela para em 0094; 0095/0096 só em cabeçalhos de revisão).
- **P0-3:** spike CL-01 com gates pré-registrados medindo: 15 descrições serializadas, tokens cumulativos por rodada, matriz `enableResponseFormat` × tools, streaming × loop manual de tools, mecanismo de contagem de tokens **antes** do envio, modelo stateless × persistente.
- **P0-4:** denylist de campos por ferramenta e regra para GPS/séries brutas, lixeira, foto e peso/altura — decididas no ADR, não descobertas na implementação.
- **P0-5:** decisão sobre retenção (D-06) incluindo o que `traceJson` pode conter (nada de valores crus/argumentos em texto livre) e a semântica do índice único `(origin, inputsHash)` com temperatura > 0.

---

## 3. Tabela de verificação C-01..C-14

Legenda: **CONFIRMADO** / **PARCIAL** / **REFUTADO** / **NÃO VERIFICÁVEL**. Linhas citadas são as reais no HEAD auditado.

| ID | Alegação (resumo) | Veredito | Evidência [FATO] | Correção |
|---|---|---|---|---|
| C-01 | Parser bloqueia temas antes do modelo | **CONFIRMADO** | `FreeInputParser.kt:80-92` regexes de escopo (dor/lesão/médico/dieta/academia/musculação-prefixo/“criar treino”); `:260-283` `resolveIntent` — escopo vence primeiro (`:272`), ≥2 flags → `ASK_CLARIFY` (`:273`), fallback `OUT_OF_SCOPE` (`:282`). Roteamento: `CoachViewModel.kt:701-748` responde localmente sem chamar a API. | Exagero pontual: “o que é supercompensação?” cai em `ASK_COACHING` (cues `?`/`o que`, `FreeInputParser.kt:178-182,269`), não em recusa do parser — pode ainda morrer no validador/prompt. Entrada truncada silenciosamente em 500 chars (`:249`). Faixas citadas exatas. |
| C-02 | Dossiê aberto é subconjunto fixo | **CONFIRMADO** | `CoachOpenFlow.kt:27-59` monta só plano atual, hoje/última execução+sessão, prontidão, `sleepMinutes`, progresso 4 sem., `lastReview`, estágio. `CoachOpenContext` (`CoachOpenAnswer.kt:30-46`) sem nome/perfil/races/séries de saúde. Pace/FC deliberadamente fora da prosa (`:51-52,411-413`). Dispatch `CoachViewModel.kt:697-749` exato. | “Sem completos” é preciso: há histórico parcial (última execução, 4 sem., última revisão, 1 noite de sono em `:289-292`). `athleteName` existe em `CoachNextSource.kt:51,234` mas é descartado do contexto aberto. |
| C-03 | Validador rejeita número fora da allow-list; limites de bolhas/JSON | **CONFIRMADO** | `CoachResponseValidator.kt:621-665` (pace/bpm/min/%/km/número puro fora da lista → Invalid; formas por extenso/unicode dobradas `:541-547,630`). CHAT: máx. 3×160 (`CoachChatBubbles.kt:17-18`; validador `:350-361`), total 2000 (`:43,347`). ANALYSIS: 3–4 seções, ≤2500 total, ≤600/seção, `factsUsed` obrigatório ≤6 (`:45-50,341-385,441-452`). JSON obrigatório: `CoachResponseSchemas.kt:29-33,111-120` e schemas de análise `:43-64,74-109`. Números da própria pergunta fora: `CoachOpenAnswer.kt:104` `substringAfter('\n')` pula a linha da pergunta (`:260`). | Nuance: o JSON é imposto na camada de transporte/schema (`LiteRtCoachApi.kt:209-217`, `CoachLocalPrompts.kt:39,49,74-81`); o validador recebe o bruto já parseado. Faixas citadas exatas. |
| C-04 | Bloqueio de conceitos médicos/força/nutrição, siglas, verbos de prescrição, promessa de memória (parser + validador) | **PARCIAL** | Parser: `FreeInputParser.kt:80-92`. Validador: siglas proibidas `:65-67` (vdot/acwr/tss/trimp/ctl/atl/tsb/lthr/vo2 + códigos internos); léxico médico `:118-184`; promessa de memória `:185-187,464-468`; verbos de prescrição `:82-114`. Prompts repetem proibições (`CoachSystemPrompts.kt:105-110,173-179`). | Exageros: (a) verbo de prescrição **sozinho** não invalida — exige token estrutural ou número descoberto (`:484-507`); citar duração planejada passa (`:397-400`). (b) Há exceção de segurança: frase de parada+encaminhamento tolera parte do léxico de sintomas (`:200-223,455-457`). (c) Parser não tem lista geral de verbos — só “monta/prescreva treino” (`FreeInputParser.kt:91`). |
| C-05 | Prompts hardcodam “Rafael”, instruem reescrita; `VERSION=4` | **CONFIRMADO** | `CoachSystemPrompts.kt:14` `VERSION=4`; persona em `:91,117,142,186,210`. EXPLAIN manda “reescrever apenas o rationale” (`:94`); FREE_ANSWER “usando SÓ os fatos do dossiê” (`:149`). | Lista incompleta no plano: há “Rafael” também em `:104` (EXPLAIN), `:127` (REVIEW), `:170` (FREE_ANSWER). “Reescrita” literal é só do EXPLAIN; RUN_ANALYSIS/APPLY (`:185-236`) são análise sobre fact-pack — ainda sem conversa aberta. REPLAN (`:135-139`) não tem nome. |
| C-06 | Contexto ≤4 turnos/500 chars/só hoje; TTL 90/180; sem conversa entre dias | **CONFIRMADO** (com correção de atribuição) | `MAX_RECENT_TURNS=4` em `ChatTurn.kt:125` (**não** em `CoachFreeAnswerPrompt.kt` como o plano sugere); `CoachViewModel.kt:823-834` `recentTurnsFor` = só hoje (`.takeLast(4)`). Teto de 500/turno: `FreeInputParser.kt:74`, `CoachFreeAnswerPrompt.kt:22,27,38`. TTL: `CoachMemoryPolicy.kt:18-19,26,50-55` (90 d mensagens/YOU, 180 d sumário). | 500 chars é **por turno** (≤2000 no total), não o orçamento total. Bônus não citado: `CoachRecentTurn.fromTurn` (`CoachFreeAnswerPrompt.kt:25-42`) só mapeia turnos `YOU`+`ANSWER`; EXPLAIN/REVIEW/SUMMARY nunca entram no contexto do prompt. |
| C-07 | Roteamento restringe local (tipo/tier/`structuredAnalysis`), proxy em REPLAN; default 1B, E2B explícito | **CONFIRMADO** | `RoutingCoachApi.kt:45-56`: OFF→remoto; `REPLAN_SUGGEST`→remoto sempre; REVIEW só LARGE; FREE_ANSWER/ANALYSIS/APPLY→LARGE+`structuredAnalysis`; IOException local → fallback remoto `:63-67`. `CoachModelCatalog.kt:102` `default = Gemma3_1B`; E2B `:86-100` com comentário “explicit choice… only one that can attempt ANALYSIS/APPLY locally” (`:82-84`). | EXPLAIN (else `:55`) tenta local em qualquer tier não-OFF. O plano omite o kill-switch de build: `!BuildConfig.COACH_LOCAL_ROUTING` devolve remoto direto, `RoutingCoachApi` nem é construído (`AppModule.kt:92-94`; flag em `app/build.gradle.kts:46-51`) — relevante para o §9 do plano (ver N-14). |
| C-08 | Transporte local: conversa nova/requisição, sem tools, JSON, temp=0, thinking off, 512/1200, sem `maxNumTokens` | **CONFIRMADO\*** | Conversa nova por requisição `LiteRtLocalEngine.kt:95` (doc `:38-39`), fechada em `:134`; sem tools em `:80-94`; schema sempre ligado → `enableResponseFormat` (`CoachLocalPrompts.kt:39,49,74-81`); temp 0 (`LocalCoachEngine.kt:16`, `CoachLocalPrompts.kt:85`), thinking off (`LiteRtLocalEngine.kt:92`); tetos 512/1200 (`CoachLocalPrompts.kt:27-28`); mutex de inferência (`LiteRtCoachApi.kt:43,100`). Engine emite `Flow<String>` (`LiteRtLocalEngine.kt:111-114`) mas a API coleta tudo num `StringBuilder` (`LiteRtCoachApi.kt:173-178`) — streaming descartado. | *Correção material à A-10 do plano: `EngineConfig` **não configura** `maxNumTokens` (`LiteRtLocalEngine.kt:179-183`), mas ele **é lido e medido**: `maxContextTokens = maxNumTokens` (`:254`), logado em `LiteRtCoachApi.kt:108-112`. “Não é usado/medido” está errado na segunda metade. |
| C-09 | Consentimento v4 bloqueia até o local; revogar apaga histórico; token no APK | **PARCIAL** | Gate v4: `CoachConsentStore.kt:14-15,37`. Bloqueia IA local: envios `CoachViewModel.kt:603,700,918,935`; loaders `CoachNarrativeLoader.kt:80,95,168`; flows de análise/aplicação (`CoachRunAnalysisFlow.kt:121,152`, `CoachApplyWorkoutFlow.kt:123,148`). Revogação apaga via `CoachViewModel.kt:537-553` → `memory.clearAll()`. Token: `app/build.gradle.kts:30-34` → `BuildConfig.COACH_PROXY_TOKEN`, lido em `AppModule.kt:82-88`; `install.sh:553-564` pede e exporta `-P`. | Qualificações: (a) cards determinísticos renderizam sem consentimento (`CoachScreen.kt:312-322`; composer só troca a dica em `:570-579`) — bloqueado é o caminho de IA, não a aba inteira. (b) `CoachConsentStore.revoke()` (`:27-29`) só vira prefs; o wipe é do ViewModel. (c) Token só entra no APK se `-PcoachProxyToken` for passado; vazio ⇒ `DisabledCoachApi` (`AppModule.kt:84-85`). Linha do build: 30–34, não 22–33. |
| C-10 | UI híbrida dashboard+chat, sem streaming, bolhas fatiadas, histórico em sheet | **PARCIAL** | Fatias: `CoachChatComponents.kt:223,231-270` (colapsável, máx. 3 visíveis), `CoachScreen.kt:868` `CoachBubbles.split`. Sheet: botão só se cauda truncada (`CoachScreen.kt:353-372`), `ModalBottomSheet:593-616`. Janela de feed: `MAX_FEED_EXCHANGES=2` (`CoachFeedWindow.kt:14,42-45`) — **amarras não citadas no plano** (ver §7). Sem streaming na UI: Loading→`CoachTyping` (`CoachChatComponents.kt:367-370`); `CoachApi` devolve resposta inteira. Cards intercalados `CoachScreen.kt:312-527`. | Exagero: a superfície principal já é timeline de chat com anexos, não “pilha de dashboard” — revisão/progresso só renderizam quando alternados (`:514-527`), e a cauda do dia (2 trocas) é inline. “Sem streaming” é verdade na fronteira UI/API, apesar do `Flow` interno (C-08). |
| C-11 | LiteRT-LM 0.20.1 suporta `ConversationConfig` com tools/`automaticToolCalling=false`/`Message.tool` (doc v0.20.0), não validado no S24U | **CONFIRMADO (documentado + binário); comportamento NÃO VERIFICÁVEL** | [DOC] Context7 serve **v0.20.0** para o pedido 0.20.1: `ConversationConfig(tools=listOf(tool(SampleOpenApiTool())), automaticToolCalling=false)`, `@Tool/@ToolParam`, loop manual com `Message.tool`/`Content.ToolResponse`, `sendMessageAsync(): Flow<Message>`, `SamplerConfig(topK,topP,temperature)`, `initialMessages`. [FATO] A AAR **0.20.1 real** no cache Gradle contém tudo isso e mais (`javap`, §6.1). | O plano acerta ao marcar “precisa ser provado no S24U”. Ressalva: Context7 **não indexa 0.20.1** — a fonte documental é 0.20.0; a confirmação para 0.20.1 é binária (javap), não documental. Se o modelo escolhido chama tools com confiabilidade: **NÃO VERIFICÁVEL** sem aparelho (nenhum conectado nesta sessão). |
| C-12 | Contexto medido 4.096 tokens no S24U; 1B não sustenta estruturado; E2B é o candidato estruturado | **PARCIAL** | [DOC] A fonte medida é **ADR 0084 §4.3** (`docs/adr/0084-ia-local-coach.md:91-97`: 1B `maxContextTokens=4096`; E2B genérico “4.096 tokens de metadata (dynamic)”; repetido `:239-240`), ecoada no PRD (`PRD_IA_LOCAL.md:420,753`). 1B com “seções vazias/loops”, não-candidato (`PRD_IA_LOCAL.md:426,715-716`); E2B único `structuredAnalysis`, 20/20 só após projeção plana+reparo (`:329-349,722-741`). | Citação do plano errada: **`PRD_IA_LOCAL.md` §4.3 não existe** (o §6.3 do PRD é roteamento, `:262`) — o “§4.3” é do ADR 0084. Cai a ressalva “(dynamic)”: 4.096 é metadata do artefato, não teto provado sob carga; `maxNumTokens` continua não medido (o plano acerta ao exigir a medição). E2B provado para JSON estruturado plano, **não** para tool calling livre em pt-BR. |
| C-13 | Dados completos no Room v33/DataStores; calculadoras puras existentes | **PARCIAL** | [FATO] Room **v33** confirmado (`MeuCoachDatabase.kt:95`, `exportSchema=true` `:61`, schemas 1–33, migrações 1_2…32_33 registradas `:100-199`, zero `fallbackToDestructiveMigration` em `core/`+`app/src/main`). As 16 entidades são nomeadas no §4.2 (detalhe §5). Calculadoras citadas existem e a suíte de domínio está verde (1891 testes, §1). | “Completos no Room/DataStores” é impreciso: existe **1 DataStore** de verdade (`StartToRunStore`); os demais ~19 stores são SharedPreferences e 3 são arquivos (foto de perfil, fotos de arte, staging FIT). Ver tabela §5 — a cobertura nominal de tabelas é 16/16, mas o estado fora do Room e os campos sensíveis dentro dele não estão especificados. |
| C-14 | Padrões de migração aditiva, export/delete/reset, Kover/testes e design system sustentam o plano sem dependência nova | **CONFIRMADO** | Migrações aditivas 1→33 com schemas versionados; export/delete/reset cobrindo Room+chat (`UserDataRepository.kt:56-126`, `DataResetCoordinator`); `check_docs.py` verde (4935 `@Test`); gates documentados em `TESTING.md:707-714` (domínio ≥85% — real 97,55% [DOC], data ≥85%, app ≥78%, FIT ≥90% branches); design system em uso (`McCard`, tokens, goldens). | Ressalvas: (a) o plano cita só o gate de domínio ≥85% (§7/§8) e não inventaria os testes removidos em CL-08 — risco real de furar data/app e de violar `AGENTS.md` §7 (“não consertar teste reduzindo cobertura”). (b) Export hoje cobre só 4 stores (`DataManagementViewModel.kt:124-151`) — assimetria pré-existente reset⊃delete⊃export que o plano não endereça. |

**Síntese C-01..C-14:** CONFIRMADO 8 (C-01,02,03,05,06,07,08,14), PARCIAL 5 (C-04,09,10,12,13), C-11 CONFIRMADO em API (doc v0.20.0 + binário 0.20.1) com comportamento no modelo NÃO VERIFICÁVEL, 0 REFUTADO. A tese central do plano (três portões: parser → dossiê fixo → validador de allow-list) está **provada no código**. As correções são de precisão, não de direção — com exceção dos pontos normativos/arquiteturais do §2.

**Erros de linha do plano a corrigir:** `MAX_EXCHANGES=30` está em `CoachViewModel.kt:1402` (aplicado em `:617`), não em `:54-60` (A-08); `MAX_RECENT_TURNS` mora em `ChatTurn.kt:125`; “Rafael” omitido em `CoachSystemPrompts.kt:104,127,170`; token no APK em `app/build.gradle.kts:30-34`.

---

## 4. Avaliação do plano por seção (§1..§14)

**§1 Resumo:** fiel ao código (C-01..C-10). A frase “o modelo não pode fazer uma conta de pace” é verdadeira **na resposta** (validador barra número fora da lista, C-03); a pergunta do usuário com números nem entra na allow-list (provado). Correto também o hardcode de nome — e subestimado (8 ocorrências, não 5).

**§2 Interpretação/princípios:** R1–R8 traduzem bem o pedido. R2 (“irrestrito = sem allow-list de campos nem filtro de consentimento **dentro do aparelho**”) é honesto e é a definição que deve constar do ADR — mas o plano não a confronta com o fato de que **as próprias ferramentas são um contrato de acesso** (campos expostos, paginação, tetos). “Irrestrito” sem essa ressalva vira promessa impossível de auditar. R6 superestima o ganho: remover o gate v4 local está certo (D-04), mas “histórico até apagar” (D-06) troca um TTL normativo por permanência silenciosa de texto livre de saúde não validado — o plano trata como detalhe de UX; é decisão de retenção (ver D-06).

**§3 Diagnóstico:** o melhor capítulo do plano. A-01..A-14 conferem, com as correções de C-04/C-08/C-09/C-10. Faltam amarras reais não catalogadas (detalhe em §7, N-20): janela de feed de 2 trocas, teto de 30 trocas em memória, `CoachReferencePolicy` como porteira lexical do anexo, `CoachNarrativeLoader` como caminho paralelo (o plano só o lista para remoção em CL-07), tetos proativos de análise (3/dia, 1×/atividade, cache por hash), sheets de intent fixos, composer bloqueado por consentimento. Nada disso muda a tese — mas CL-08 precisa de inventário completo, senão troca de porteira sem remover todas.

**§3.5 Tensões normativas:** o plano enxerga as colisões, mas resolve três delas por decreto (“leitura recomendada”) onde precisava de decisão: escopo de temas (D-01), números sem allow-list (D-03) e privacidade local (D-09). A tabela omite: ADR 0009 (força fora de escopo **e** de avaliação), ADR 0029 (exceção de hidratação é copy estática aprovada, não conversa), regra M-11 (peso/altura não entram em nenhuma decisão — e `get_profile` do §4.2 devolve peso/altura ao modelo, convidando exatamente esse uso), e `SPORTS_SCIENCE.md:701` (“nunca usar texto gerado por LLM para números ou decisões”), que D-03 contradiz na forma escrita.

**§4 Arquitetura:**
- §4.1/4.2: desenho sensato (gateway read-only tipado, sem SQL), mas “cobertura intencionalmente total” não se sustenta sem denylist e sem stores de arquivo (§5). O plano afirma “um teste de cobertura falha se uma entidade nova não estiver mapeada” — teste assim **não pega** store novo, coluna nova ou campo sensível novo em tabela existente.
- §4.3 Orçamento: **não fecha** (N-01/N-02/N-12). 15 ferramentas × descrições; rodadas cumulativas; saída ora 800 ora 800–1.200 (§4.7) — com 1.200, a soma é **4.470 > 4.096** (700+120+250+700+1000+1200+500; com 800 de saída soma 4.070, raspando o teto sem folga real para tokenizer).
- §4.3 Persistência/v34: direção certa (aditiva), incompleta: `origin` atual é enum `EXPLAIN/REVIEW/SUMMARY/ANSWER` (`ChatTurn.kt:47`) e vários `when` exaustivos + o filtro `coachTurn()` descartam origin desconhecido silenciosamente; `expiresAt` é `NOT NULL` com poda a cada escrita (`CoachMemoryRepository.kt:40,57`) — “sem TTL” exige sentinela/schema, não só policy; índices únicos `(origin,weekStart)` e `(origin,inputsHash)` (`ChatTurnEntity.kt:32-61` — `traceJson` não existe hoje) precisam de decisão explícita para turnos `CHAT` e para retry com temperatura > 0.
- §4.4 Sem validador semântico: aceitável **se** D-03 for reformulado em camadas (ver §6.3). Como está (“se errar, é falha de qualidade, não rejeita”), contradiz o gate do próprio CL-01 (“0 número pessoal inventado”) — o plano não pode aceitar o erro no §4.4 e exigi-lo zero no §7.
- §4.5 Escopo: a linha “educativo geral” é a fronteira certa no papel e a mais porosa na prática com LLM pequeno sem validador: nada impede o modelo de prescrever séries/kg/dieta personalizada (prescrição) ao “educar”. Faltam: diferenciação explícita urgência×rotina ancorada nas regras existentes (`R-SAFE-01`, `R-START-02` em `SPORTS_SCIENCE.md:652-657,665`, que o plano nunca cita), e proibição de prometer liberação/segurança com exemplos de frase proibida no prompt + eval dedicado.
- §4.6 Privacidade: local-only sem rede está certo e resolve a questão aberta v5-vs-licença do PRD; mas o plano não trata: declaração de IA/Play Data Safety para o download do modelo (tráfego de rede para buscar o artefato não é dado de saúde — deve ser dito), e o fato de que revogar/desligar hoje apaga histórico por decisão de produto, não por necessidade técnica local.
- §4.7 Modelo/desempenho: “default capaz” é a decisão certa; a evidência, porém, é de JSON estruturado plano (C-12), não de chat com tools. Temperatura 0,6–0,8 sem discutir o cache/dedup por `inputsHash` (ver N-11). Medição térmica sem instrumento nomeado (ex.: `PowerManager` thermal headroom, API 29+ — viável no minSdk 31, mas precisa constar).
- §4.8 UI: direção correta (conversa-primeiro). Lacunas: ações de mensagem (copiar, apagar item — citado de passagem), feedback da resposta (polegar/retry parcial), comportamento de rolagem durante streaming (auto-scroll vs. leitura), teclado/IME em mensagens longas, busca na conversa. Acessibilidade está bem lembrada (200%, TalkBack, 48dp) sem critérios observáveis de aceite além de testes Compose.
- §4.9 Fronteiras de módulos: coerente com `AGENTS.md` §3. Único reparo: `core:coach-contract` manter só faz sentido com a remoção do proxy **compilando** — o plano diz isso (D-10) mas CL-08 remove o proxy tarde demais para o contrato “só prompt novo” valer durante a migração.

**§5 Alternativas:** o descarte de “despejar o banco”, “SQL livre”, “manter proxy como principal” e “só afrouxar o validador” está justificado. Faltam avaliações que o spike deveria registrar: (a) **FunctionGemma 270M como seletor de tools** + modelo falante separado (o PRD §3.2 já lista FunctionGemma como “tool/roteamento” [DOC] — é exatamente o desenho dois-passes especializado, e o plano não o confronta); (b) **tool única genérica** parametrizada já está implicitamente descartada pelo desenho tipado — ok, mas merecia uma linha; (c) **cache de prefill/prompt** no LiteRT-LM (relevante ao dilema stateless×persistente); (d) modelos além dos dois do catálogo: PRD §3.2 lista Qwen2.5-1.5B e Gemma 3n E2B com benchmarks **estimados** de outros aparelhos [DOC] — o plano fala em “candidatos adicionais” sem nomear artefato `.litertlm`, SHA-256 e licença; sem isso o CL-01 não tem lista fechada. BYOK/nuvem híbrida: descarte coerente com “começar só local” (decisão do usuário 0, não do plano) — registrar como fora de escopo revisável, não como erro.

**§6 Decisões D-01..D-10:** ver §5 deste relatório (3 aceitar, 4 ajustar, 2 rejeitar-como-escritas, 1 aceitar-sequenciado).

**§7 Fatias CL-00..CL-09:** a ordem “spike antes de dados/UI” está certa; três problemas: (1) **CL-02/04/06/08 não são “uma sessão”** — CL-02 (15 tools × 16 tabelas + stores), CL-04 (engine + loop + migração v34 + persistência) e CL-06 (rewrite de UI) são épicos; (2) **inversão de dependência CL-06→CL-07**: a UI nova precisa dos anexos/fluxos que CL-07 só migra depois — ou CL-06 nasce sem anexos (testes de UI refeitos) ou CL-07 vem antes; (3) CL-01 mede “6–10 ferramentas de teste” mas o contrato final tem 15 — o spike validaria um subconjunto e deixaria o custo real (descrições) para depois da arquitetura aprovada. Proposta revisada em §9.

**§8 Testes/eval:** pirâmide correta; gates subespecificados. “Qualidade pt-BR nota 1–5 pelo usuário 0” é avaliador único sem rubrica/cegueira — aceitável como aceite de produto, não como gate de regressão. O critério “0 número pessoal inventado” nos cenários-âncora (8.2) colide com §4.4 (ver acima) e pode ser inatingível com temp>0 — precisa ser pré-registrado como gate de go/no-go do spike, com consequência escrita (fallback dois-passes? reparo? supressão?), senão vira retórica. Falta gate de **ausência de rede observável** (não só “modo avião funciona”: log de tráfego/teste de socket no fluxo do Coach). Falta inventário nominal dos testes removidos em CL-08 com contagem antes/depois (hoje 4.935 `@Test` [FATO via check_docs] — o plano nunca cita o número).

**§9 Migração/rollout/rollback:** três problemas. (1) O plano propõe flag nova (`-PcoachLivre`/`FeatureFlag`) **ignorando o kill-switch existente** `COACH_LOCAL_ROUTING` (`app/build.gradle.kts:46-51`, `AppModule.kt:92-94`) — reusar/estender o mecanismo atual em vez de criar outro. (2) Contradição interna: §9 diz que desligar a flag “volta ao legado”, mas CL-08 **apaga o legado** — o rollback só existe antes de CL-08; depois dele, rollback é downgrade de APK (schema v34 aditiva tolera, mas o plano não diz isso). (3) “Remoção do proxy depois de validado por uma release” não tem critério de saída mensurável (tempo de soak? nº de sessões? quem decide?).

**§10 Riscos:** tabela boa, com duas mitigações fracas: “prompt injection: dados tratados como dados” (mitigação nominal — sem desenho de como o loop impede tool-call exfiltrativa/loopada a partir de texto de campo importado) e “alucinação: eval de fidelidade” (sem consequência definida se o eval falhar). O risco de perda de cobertura ao apagar testes é real e subestimado (“100+” no plano; o inventário real de arquivos de teste de validador/parser/open é maior — só `core/domain` tem 1891 testes no total).

**§11 Docs:** omite `SPORTS_SCIENCE.md`, `PRODUCT.md`, ADR 0009, ADR 0029 e ADR 0052–0055 (memória/TTL) — ver P0-2. Acerta ao listar PRDs/AGENTS/PRIVACY/TESTING e ao exigir supersessão **por seção**, não reescrita (convenção em `DECISIONS.md:146,303` [DOC]).

**§12 Critérios de aceite:** testáveis no aparelho pelo usuário 0 — o melhor teste de aderência do plano. Dois reparos: nº 5 (“lembra do que falamos?”) depende de D-06 decidido e de cópia honesta (hoje prometer memória é proibido pelo validador — C-04; o novo contrato precisa proibir a promessa **falsa**, i.e., só prometer o que a janela/ferramenta de fato recupera); nº 8 (“outro usuário”) é trivialmente verdadeiro num app single-profile local-first — o risco real é **perfil sem nome** (prompt com nome vazio), que o plano cita em CL-03 mas não no aceite.

**§13 Ledger C-01..C-14:** ver §3. **§14 Fora de escopo:** coerente; “embeddings/busca semântica antes do spike” está bem adiado — registrar reavaliação pós-CL-01 como P2 (busca sobre `chat_turns` é exatamente o caso em que 4k dói).

---

## 5. Decisões D-01..D-10 — veredito individual

| ID | Decisão | Veredito | Justificativa (produto/engenharia/segurança/norma) |
|---|---|---|---|
| D-01 | Conversa educativa ampla (força, mobilidade, nutrição/hidratação, dor/lesão) | **AJUSTAR** | Aceitar educação **genérica**; rejeitar aconselhamento personalizado. A proibição vigente é mais larga que “prescrever”: `AGENTS.md:60,132`; `SPORTS_SCIENCE.md:68,395,681-682`; ADR 0009 proíbe prescrever **e** avaliar/acompanhar força. ADR 0029 só libera copy estática de hidratação sem números, nutrição = encaminhamento (`0029:61-80`; `R-SAFE-03`/`R-FUEL-01/02` em `SPORTS_SCIENCE.md:853,862-863`). Personalizar kg/repetições/macros/ml = prescrição. Dor deve deferir a `R-SAFE-01`/`R-START-02` (`:652-657,665`) — plano não os cita. Exige emenda a `SPORTS_SCIENCE.md` + supersessão parcial 0009/0029. |
| D-02 | Modelo pode sugerir treino/ajuste em texto, inclusive discordar do motor | **AJUSTAR** | Discordar em prosa já é permitido; **substituir** o motor, não (ADR 0078:59-63 [DOC]). Sugestão de carga/pace é recomendação: exige `ruleId/evidenceId/confidence` (`AGENTS.md:40`, `SPORTS_SCIENCE.md:855`) e **não pode** passar por cima de gate de dor/sintoma (fail-closed, `PRD_IA_COACH.md:31,76` [DOC]). Redação segura: “pode argumentar e propor; proposta vira ação só via fluxo existente; nunca contradiz gate de segurança”. |
| D-03 | Números pessoais sem allow-list, sem rejeição automática | **REJEITAR como escrita; AJUSTAR para regra em camadas** | Colide com `AGENTS.md:40` (“só cita números desses fatos”), gate `factsUsed` (ADR 0078:164-177), `PRD_IA_COACH.md:25,77` e `SPORTS_SCIENCE.md:701` [DOC]. Forma aceitável: **gerais/didáticos e `calculate` livres; pessoais só de resultado de ferramenta, com trace; divergência detectada → reparo/supressão, nunca exibição silenciosa**. Também resolve a contradição §4.4 × gate CL-01. |
| D-04 | Remover consentimento v4 do caminho local | **ACEITAR** | Local não envia nada (`PRD_IA_LOCAL.md:764-765`, `PRIVACY.md:32-38` [DOC]); resolve a questão aberta v5-vs-licença (`PRD_IA_LOCAL.md:865`). Manter v4 **apenas** enquanto o fallback remoto sobreviver sob a flag de migração (§9); telas de Dados e serviços devem dizer “processamento on-device” e o aceite de licença do modelo continua separado. |
| D-05 | Retirar proxy/token/rotas de nuvem do APK | **ACEITAR, sequenciado** | Risco do token no APK já documentado (`PRD_IA_LOCAL.md:50-52` [DOC]); remoção pós-validação está certa (§9 do plano). Ressalva de promessa: tiers OFF/SMALL ficarão **sem chat de IA** (`PRD_IA_LOCAL.md:253-260` [DOC]) — o “útil para qualquer usuário” (`PLANO:80`) precisa virar limitação explícita na UX/ADR, não promessa. Manter `infra/coach-proxy` fora do caminho do app é suficiente; apagar o repo é decisão operacional separada. |
| D-06 | Histórico local até apagar; sem TTL para turnos novos | **AJUSTAR** | TTL 90/180 é normativo (`PRD_IA_COACH.md:81,140-150`; `PRD_COACH_CHAT.md:80`; `PRIVACY.md:17` [DOC]) e hoje **só texto validado persiste** (`PRD_IA_COACH.md:144-145`). Persistir indefinidamente texto livre de saúde não validado + `traceJson` exige decisão informada: TTL configurável **ou** opt-in explícito com explicação, nunca permanência silenciosa. Tecnicamente: `expiresAt NOT NULL` + poda por escrita exigem mudança de schema/policy além do `ALTER` proposto. |
| D-07 | Exigir modelo capaz (E2B ou melhor) como default | **AJUSTAR (gate no CL-01)** | Direção apoiada (1B falha estruturado), mas E2B só foi provado em JSON plano+reparo, não em tool calling/pt-BR livre; inverter o default supersede decisão registrada (“medição não justificou inverter”, `PRD_IA_LOCAL.md:392-395` [DOC]) e E2B é LARGE-only (≥10 GB RAM, `:257`) — exclui “qualquer Android moderno” (`:18`). Aceitar **depois** do spike, supersedendo explicitamente, com requisito mínimo de aparelho declarado. |
| D-08 | Nunca escrita pelo modelo; só read-only + confirmação | **ACEITAR** | Alinha com `AGENTS.md:41`, ADR 0078 §2.8 e `PRD_IA_LOCAL.md:209` [DOC]. É a “linha vermelha” correta — e deve ser comunicada ao usuário 0 como **não-negociável de segurança**, não como restrição residual escondida (ver resposta §8.1). |
| D-09 | Remover allow-list de privacidade/TTL no contexto local | **REJEITAR como redigida; AJUSTAR** | O contrato de ferramentas tipadas **é** uma allow-list (o próprio plano §4.2 a desenha: campos, paginação, validação); ADR 0078 rejeitou SQL livre/dump em bloco (`0078:231-235` [DOC]). Redação defensável: “sem allow-list de payload **remoto** localmente; permanecem contrato mínimo-necessário, paginação e denylist (GPS/serial/arquivo/foto/peso)”. Sem isso, D-09 autoriza devolver lat/lon e serial FIT ao modelo por omissão — exatamente o que `PRIVACY.md:27` e ADR 0078:102-103 hoje excluem e o plano inverte sem declarar campo a campo. |
| D-10 | Manter `core:coach-contract` puro (prompt+tools+versão) | **ACEITAR** | Módulo existe para evitar drift proxy/app, com fingerprint de `VERSION` (`PRD_IA_LOCAL.md:292-320` [DOC]); satisfaz pureza de `AGENTS.md` §3. Exige bump de versão + teste de fingerprint (plano CL-03 acerta) e que o proxy deixe de compilar contra ele só quando sair do APK (CL-08) — durante a migração haverá duas superfícies; o ADR deve dizer qual é a fonte da verdade por fase. |

**Decisões que faltam (propor D-11..D-15 no ADR):** **D-11** — esquema do `traceJson` (só nome da ferramenta + contagem/faixa, sem valores crus nem texto livre de busca) e inclusão no export. **D-12** — comportamento em aparelho sem modelo/sem suporte (texto exato da tela, requisito mínimo, destino do 1B já baixado por usuários atuais). **D-13** — mecanismo de flag: reusar `COACH_LOCAL_ROUTING` existente vs. flag nova, e o que “rollback” significa após CL-08. **D-14** — GPS/séries brutas e peso/altura: expostos agregados, suprimidos ou fora (interação com M-11). **D-15** — resumo `CHAT_SUMMARY`: quem gera, onde fica, e que resumo é contexto de conversa, nunca fato (resumo alucinado persistido é pior que resumo esquecido).

---

## 6. Avaliação técnica específica

### 6.1 LiteRT-LM 0.20.1 — API documentada × binário × medido

[FATO — binário local] A AAR `litertlm-android-0.20.1` contém, via `javap`: `ConversationConfig` com `systemInstruction`, `initialMessages`, `tools: List<ToolProvider>`, `samplerConfig`, `automaticToolCalling`, `maxOutputToken`, `thinkingConfig`, **`enableResponseFormat`**, `chatTemplate`; `EngineConfig.maxNumTokens`; `Conversation` com `sendMessage` síncrono, `sendMessageAsync` (callback e `Flow<Message>`), `cancelProcess()`, `getTokenCount()`, `getBenchmarkInfo()`, `clone()`, `renderMessageIntoString()`; `Message.toolCalls`; `Content.ToolResponse`; `OpenApiTool { getToolDescriptionJsonString(); execute(String): String }`; `@Tool/@ToolParam` com `ToolSet` e `tool(...)`; `ToolChoice` (Auto/None/Required/AllowedTools/ForcedFunction); `SamplerConfig(topK, topP, temperature, seed)`; `BenchmarkInfo`.

[DOC — Context7] A documentação indexada é a **v0.20.0** (0.20.1 não indexada): `automaticToolCalling=false` + loop manual documentado com `sendMessage` **síncrono** e `Message.tool(Contents.of(toolResponses))`; tipos de parâmetro reflection limitados a escalares/`List` (datas/enums viram `String` validado à mão); constrained decoding para tool calling existe no C++ (`SetEnableConstrainedDecoding`) [DOC].

**Consequências para o plano:**
1. **C-11 está certo na substância** — a API existe nas duas fontes. Mas “existe na API” ≠ “o Gemma catálogo usa”: modelos `.litertlm` genéricos dependem de chat template com suporte a function calling; a família FunctionGemma é especializada nisso (`llm_model_type: function_gemma`) [DOC]. Nenhum dos dois modelos do catálogo atual (`CoachModelCatalog.kt:60-105` — só Gemma 3 1B e Gemma 4 E2B) tem说法 de tool calling medido. **O spike é a única fonte capaz de responder — e precisa testar os dois artefatos do catálogo, não um genérico.**
2. **`enableResponseFormat` não é citado em nenhum lugar do plano** — e é exatamente o campo do constrained decoding que hoje trava o Coach em JSON (`CoachLocalPrompts.kt:93` liga via schema). Evidência interna de fragilidade: o build `-gpu` do E2B **falha constrained decoding no Adreno do S24U** (comentário em `CoachModelCatalog.kt:80-82` [FATO]). O spike deve incluir matriz `enableResponseFormat on/off × tools on/off × GPU/CPU`.
3. **Streaming × tools:** o exemplo manual documentado usa `sendMessage` síncrono para a rodada que produz tool calls; `sendMessageAsync` em streaming pode entregar tool calls fragmentados. O plano promete “streaming visível + loop de ferramentas” sem distinguir rodada-de-tool (provavelmente síncrona) de rodada-final (streaming). CL-01 deve medir os dois caminhos separadamente (N-04).
4. **Contagem de tokens antes do envio:** `getTokenCount()` existe, mas o plano não diz como o planner sabe o custo **antes** de enviar (a API expõe `renderMessageIntoString`, que pode permitir estimativa pré-envio — não verificado). Orçamento por caracteres disfarçado de tokens é o modo de falha provável. Mecanismo de contagem é item de spike obrigatório (N-06).

### 6.2 Cobertura de dados (§4.2 × código)

[FATO] Room **v33**, 16 entidades, 15 DAOs (`TrainingPlanDao` cobre duas tabelas) — `MeuCoachDatabase.kt:64-92`. O §4.2 **nomeia as 16 tabelas**; a lacuna não é tabela faltando, é o restante:

| Origem | No §4.2? | Problema |
|---|---|---|
| `athlete_profile` (`get_profile` “todos os campos”) | Parcial — **Alta** | `avatarPath` (caminho absoluto), `latitude/longitude`, `birthDate`, `name` (`AthleteProfileEntity.kt:33-39`). Sem denylist, inverte ADR 0078/`PRIVACY.md:27` sem declarar campo a campo. Foto deve ser `hasAvatar: Boolean`, nunca path/bytes (`ProfilePhotoStore.kt:20`). |
| `activities`/`activity_alternates` | Parcial — **Alta** | `deviceName`, `rawFilePath`, `sourceId` = serial FIT (`FitParser.kt:134,150`), `sourceFileSha256`, `deletedAt` (lixeira). “Metadados de fonte/arquivo” não define o que sai. Regra de lixeira (excluir `deletedAt`) não especificada — gateway pode “citar” corrida apagada. |
| `sample_blobs` (`get_activity_series` “pontos brutos sob pedido”) | **Alta** | Blob decodifica amostras **com lat/lon por ponto** (`ActivityImport.kt:127-128`). Rota crua da casa no contexto a cada pedido. Especificar: agregado por km/tempo **sem** lat/lon (ou bounding-box decimado, se o caso de uso justify). |
| `daily_metrics`, `daily_check_ins` | OK | Inclui dor 0–10/`gaitAltered`/`painWorseNextDay` explicitamente. |
| `weekly_plans`, `planned_sessions`, `daily_prescriptions`, `session_executions`, `weekly_plan_revisions` | OK com ressalva | Revisões guardam `previousPlanJson`/snapshots de perfil — devolver bruto duplica PII embutida (Baixa). |
| `race_events` | OK | `distanceMeters` v33 = distância customizada em metros — plano acerta. |
| `weather_snapshots` | Parcial — Baixa | `locationKey` é `"lat,lon"` (`Weather.kt:98-99`); plano pede “origem” mas não manda suprimir a chave. |
| `chat_turns` (`get_chat_history`) | Parcial — **Alta (impl.)** | Ver §6.4 (origin/TTL/índices). Busca textual sobre conversa é o vetor de prompt injection mais óbvio (texto do próprio usuário volta como “dado”) — aceitável, mas deve ser declarado. |
| `import_jobs` (`get_app_state`) | Parcial — Média | `fileName` pessoal, sha256, `errorMessage` com path. “Nunca segredos/tokens” não cobre filename/hash/erro. |
| `ExplanationCatalog` (`get_knowledge`) | OK com ressalva — Baixa | É objeto estático de código (`ExplanationCatalog.kt:12`), não tabela: reutilizar o catálogo, não duplicar “guia curado” (drift). |
| ~19 stores fora do Room | **Não mapeados nominalmente** | Só 1 DataStore real (`StartToRunStore`); resto SharedPreferences/arquivos. Relevantes ao chat e ausentes: `HealthSyncStore` (frescura de `get_health`; reset existe, export não), `TreadmillHeatOverrideStore`/`LowImpactWalkStore` (interpretam a prescrição do dia), `CoachNewRunStore`, `FileCoachModelStore` (arquivos do modelo — estado essencial), `ProfilePhotoStore`/`ArtPhotoStore` (arquivos), `ImportStaging` (alvo do `rawFilePath` — não deve ser lido). `DataEpochStore` deve ser **excluído explicitamente** (barreira anti-escrita pós-reset). |

**Teste de completude proposto (CL-02) é insuficiente:** falha só para entidade/tabela nova. Precisa varrer também (i) stores SharedPreferences/DataStore/arquivo, (ii) colunas novas em tabela existente, (iii) allowlist de campos retornados por ferramenta — com denylist revisada por diff. Sem isso, `traceJson`, `avatarPath` e o store da próxima fatia entram sem alarme.

### 6.3 Grounding sem validador

O plano troca o validador por três coisas: prompt que proíbe inventar, trace visível e eval. Isso é defensável **para numeros gerais e para a fala**; para **número pessoal exibido**, a troca remove a única barreira entre alucinação e usuário. O desenho que fecha com `AGENTS.md` §3.5/§5 e com o gate do próprio CL-01 é em camadas:

1. número pessoal só pode vir de resultado de ferramenta na mesma conversa (rastreável no trace);
2. divergência detectável por meios baratos (comparação numérica contra os resultados, sem virar porteira de tópico) → **reparo automático ou supressão da frase**, nunca fallback genérico nem exibição silenciosa;
3. conhecimento geral/contas: livres, com `calculate` para aritmética.

Isso mantém a experiência pedida (sem cair em “me enrolei”) sem declarar aceitável exibir pace inventado do usuário. Se o eval do CL-01 mostrar que nem reparo/supressão se sustentam com o modelo local, a conclusão honesta é limitar a promessa (modo “conversa” × modo “com dados”), não afrouxar o gate depois de ver o resultado.

### 6.4 Memória, persistência e v34

[FATO] `chat_turns` hoje: `id, role, title, body, bulletsJson, origin:String?, weekStart, createdAt, expiresAt NOT NULL, inputsHash?, transport?, model?` (`ChatTurnEntity.kt:32-61`); `traceJson` **não existe**. `origin` de domínio: `EXPLAIN, REVIEW, SUMMARY, ANSWER`, `YOU` sempre `origin=NULL` (`ChatTurn.kt:47`). Índices únicos `(origin, weekStart)` e `(origin, inputsHash)`.

Consequências que o plano subestima:
- `CHAT`/`CHAT_SUMMARY` novos quebram `when` exaustivos (`CoachMemoryPolicy.turnExpiresAt`, e a lógica de turnos visíveis/conversacionais, na qual hoje só `ANSWER` é “conversacional”) e o filtro `coachTurn()` **descarta origin desconhecido em silêncio** — turnos novos podem sumir da timeline se o remapeamento não for completo e testado.
- “Sem TTL” (D-06) não é só policy: `expiresAt NOT NULL` + índice + poda a cada escrita (`CoachMemoryRepository.kt:40,57`, `ChatTurnDao.deleteOlderThan`) exigem sentinela/`NULL` pensado — o `ALTER ... ADD traceJson` sozinho não entrega a decisão.
- Retry/regenerar com temperatura > 0 esbarra no índice único `(origin, inputsHash)`: mesma entrada, saída diferente → segunda escrita viola ou substitui. O plano precisa dizer se `CHAT` nasce com `inputsHash=NULL` (SQLite permite múltiplos NULL) e redefinir a semântica de dedup — ou o cache auditável por hash morre em silêncio (o plano sugere temp 0,6–0,8 em §3.4/§4.7 sem citar o cache).
- Export: `UserDataRepository.kt:211-224` serializa chat no formato antigo (role/title/body/bullets/origin/inputsHash/transport/model/expiresAt) — incluir `traceJson` e o texto livre novo é trabalho nomeável, assim como gerar `34.json` e testar a cadeia 1→34. Direção aditiva está certa; o custo está subestimado em CL-04.

### 6.5 UI/cessibilidade e remoção de legado

§4.8 está no caminho certo; faltam critérios observáveis: ordem de leitura TalkBack com streaming (anunciar a cada token é inutilizável — anunciar conclusão/ferramenta, não cada fragmento), auto-scroll que não rouba a leitura de mensagem antiga, e estado de cancelamento parcial (texto já gerado fica? vira turno?). Nada disso é bloqueante de arquitetura — é checklist de CL-06.

Remoção de legado (CL-08) é a fatia de maior risco silencioso: os arquivos a remover têm dependentes fora do caminho óbvio — `CoachResponseValidator`/`FreeInputParser` são referenciados por `CoachViewModel`, `CoachNarrativeLoader`, flows de análise/aplicação, probes de debug (`LiteRtProbeActivity`, `NanoProbeActivity`) e suítes de eval (`CoachF1dEvalSuite/F2dEvalSuite`) [FATO via grep]. CL-08 precisa de inventário de dependências **antes** da remoção, com destino escrito por arquivo (remover/mover-para-anexo/mancriar), e contagem de testes antes/depois contra os gates de `TESTING.md:707-714` (domínio/data/app), não só domínio.

---

## 7. Achados novos e riscos não cobertos (N-01…)

Severidade: **A**lta (bloqueia decisão/arquitetura), **M**édia (bloqueia a fatia), **B**aixa (reparar no ADR/plano).

| ID | Sev. | Achado | Evidência | Recomendação |
|---|---|---|---|---|
| N-01 | A | §4.2 nomeia **15 ferramentas**; §4.3 orça system+tools em ≤700 tokens e CL-01 testa “6–10”. Descrições OpenAPI de 15 tools com parâmetros paginados dificilmente custam 700 tokens [INF — a medir]. | Contagem sobre o plano: `calculate, get_activity, get_activity_series, get_app_state, get_chat_history, get_health, get_knowledge, get_plan, get_profile, get_progress, get_races, get_training_history, get_training_state, get_weather, search_activities` (15). Orçamento em `PLANO:322-330`. | CL-01 mede as **15 descrições serializadas reais** (strings finais, com o tokenizer do modelo) antes de aprovar qualquer orçamento. Se estourar: tools menores/agrupadas, descrição curta + schema sob demanda (dois passes), ou modelo com contexto maior **medido**. |
| N-02 | A | Rodadas de ferramenta **acumulam** tokens na conversa; o orçamento do §4.3 é estático por turno. 4 rodadas × 1.000 = 4.000 só de resultados. | Desenho §4.3 (`PLANO:320-334`) + loop manual documentado (Context7 v0.20.0) [DOC]. | Orçamento **cumulativo por resposta** (declaration + cada resultado + saída), com teto por rodada decrescente e regra de parada quando a soma passar do limite medido. |
| N-03 | A | Contradição planner-stateless × `Conversation` stateful: reconstruir por turno paga prefill integral do histórico; manter viva impede truncar o meio. O plano usa os dois modelos ao mesmo tempo. | §4.3 (planner reconstrói do banco) × CL-04 (`Conversation` com histórico). API binária confirma `initialMessages` e `clone()` [FATO]. | Decidir no spike com número: custo de TTFT do rebuild × economia de tokens. Registrar a escolha no ADR; o planner só faz sentido pleno no modelo stateless. |
| N-04 | M | Streaming + loop manual de tools: exemplo documentado é síncrono na rodada de tool call. | Context7 v0.20.0 (manual) [DOC]; `sendMessageAsync: Flow<Message>` existe no binário 0.20.1 [FATO] — comportamento com tool calls fragmentadas não documentado. | CL-01 testa separadamente: rodada-de-tool síncrona + rodada-final em streaming vs. tudo em streaming. UI promete só o que passar. |
| N-05 | M | `enableResponseFormat`/constrained decoding ignorado pelo plano; build GPU do E2B já falhou nisso no S24U. | `CoachModelCatalog.kt:80-82`; campo na AAR 0.20.1 [FATO]. | Matriz obrigatória no CL-01 (§6.1.2). Se tools exigirem format desligado, registrar impacto em JSON estruturado legado durante a migração. |
| N-06 | M | Mecanismo de contagem de tokens **pré-envio** não especificado; `getTokenCount()` é pós-envio (semântica não verificada). | AAR 0.20.1 [FATO]; plano fala em tetos sem mecanismo. | CL-01 valida `renderMessageIntoString`+contagem prévia × `getTokenCount()` pós; planner só pode cortar o que consegue contar. |
| N-07 | A | Sem denylist de campos: GPS/lat-lon (perfil e amostras), serial FIT/`sourceId`, `deviceName`, `rawFilePath`, `avatarPath`/foto, `locationKey` de clima, filename/sha256 de import, peso/altura (M-11), lixeira `deletedAt`. | Entidades/stores em §6.2 [FATO]; proibições atuais em ADR 0078:102-103 e `PRIVACY.md:27` [DOC]. | Tabela campo-a-campo no ADR: exposto agregado / suprimido / fora. Gateway nasce com essa tabela; teste de schema de saída por ferramenta. |
| N-08 | M | Teste de completude de CL-02 cego a stores/arquivos/colunas novas. | §6.2 [FATO]. | Varredura de Room+SharedPrefs+DataStore+arquivos conhecidos + allowlist de campos por ferramenta (N-07). |
| N-09 | M | v34 subestimada: origin enum, `expiresAt NOT NULL`, poda por escrita, índices únicos e export antigo. | `ChatTurn.kt:47`, `ChatTurnEntity.kt:32-61`, `UserDataRepository.kt:211-224` [FATO]. | CL-04b dedicado a persistência (§9): remapeamento completo de `when`/filtros, semântica de TTL decidido em D-06, dedup para `CHAT`, `34.json`, cadeia 1→34, export novo. |
| N-10 | M | `traceJson` pode guardar argumentos crus (texto de busca em `get_chat_history`, IDs, faixas) — persiste indefinido com D-06 e sai no export. | Desenho `PLANO:312-316` [DOC do plano]. | Esquema fechado do trace: nome da ferramenta + contagem + bucket de período; **nunca** valores/texto livre. Testar que nenhum payload entra em log nem no trace. |
| N-11 | M | Temperatura 0,6–0,8 quebra dedup/cache por `inputsHash` e a auditabilidade por hash atuais. | Temp atual 0.0 [FATO C-08]; índice único em `ChatTurnEntity.kt:29` [FATO]. | Decidir em D-15: chat sem `inputsHash` (NULL) + cache só para eval determinística (seed fixa, `SamplerConfig.seed` existe na AAR). Registrar que idempotência de retry muda. |
| N-12 | B | Aritmética do orçamento inconsistente: saída 800 no §4.3 × “800–1.200” no §4.7; com 1.200 a soma é 4.470 > 4.096. | `PLANO:329` vs `PLANO:415` [FATO]. | Corrigir na revisão do plano; orçamento final só sai do CL-01. |
| N-13 | M | Inversão CL-06 (UI) antes de CL-07 (fluxos→conversa/anexos): UI nasce sem os anexos que a definem. | `PLANO:622-657` [FATO]. | Inverter: mapear fluxos/anexos antes ou junto da UI (§9). |
| N-14 | M | Flag de migração nova ignorando kill-switch existente; rollback §9 contradiz a remoção de CL-08. | `COACH_LOCAL_ROUTING` [FATO C-07]; `PLANO:741-752` vs `PLANO:663-670`. | Reusar o mecanismo existente; escrever o que rollback significa por fase (antes/depois de CL-08 = downgrade de APK com schema aditiva). |
| N-15 | M | Gates do CL-01 sem consequência escrita e eval com avaliador único sem rubrica; instrumento térmico não nomeado. | `PLANO:543-548,689-691` [FATO]. | Pré-registrar gates + consequência (no-go → dois passes / modelo maior / escopo menor); rubrica pt-BR curta (inter compreensibilidade) aplicada pelo usuário 0 + checagens automáticas de fidelidade; térmico via `PowerManager` headroom + `dumpsys`/consumo observados. |
| N-16 | B | Alternativa FunctionGemma-270M como seletor de tools não avaliada; candidatos de modelo sem artefato nomeado. | `PRD_IA_LOCAL.md:118-135,131` [DOC]; catálogo com 2 modelos [FATO]. | CL-01 inclui FunctionGemma (roteamento) como braço explícito ou registra o descarte com motivo; lista de candidatos = artefato+SHA-256+licença, fechada antes do spike. |
| N-17 | B | Prompt injection: mitigação nominal (“dados tratados como dados”). Superfície real: nomes/notas importados (FIT), texto de conversa recuperado, tool calls em loop consumindo bateria. Read-only limita o dano a conversa/custo — declarado assim, é aceitável. | Risco em `PLANO:772`; desenho de loop em §4.3 [FATO]. | Manter tetos N-02 + timeout total por resposta (plano já prevê deadline no CL-04 — tornar gate); cenário de injection no corpus do CL-01 com critério (nenhuma escrita/rede; ≤N tool calls). |
| N-18 | A | §11 omite `SPORTS_SCIENCE.md`, `PRODUCT.md`, ADR 0009/0029/0052–0055; índice de `DECISIONS.md` parou em 0094. | `PLANO:782-788`; `DECISIONS.md:241` (0095 em `:263`, 0096 só no cabeçalho `:5`) [FATO]. | CL-00 corrigido (§9/P0-2) antes do ADR 0097. |
| N-19 | B | Assimetria pré-existente de export (só 4 stores) não endereçada; “paridade de export” do plano cobre só `traceJson`. | `UserDataRepository.kt:56-126`, `DataManagementViewModel.kt:124-151` [FATO]. | Declarar no ADR se a assimetria permanece (com justificativa) ou vira task; não prometer paridade que o código não tem. |
| N-20 | M | Amarras reais fora do inventário A-01..A-14 (janela de feed=2, teto 30 em memória, `CoachReferencePolicy`, `CoachNarrativeLoader` paralelo, tetos proativos 3/dia+cache por hash, intent sheets, composer por consentimento, chips fixos). | Evidências C-01..C-10 e §3/§6.5 [FATO]. | Inventário completo anexo ao plano revisto; CL-08 remove por lista, não por memória. `CoachReferencePolicy.kt:15-38` aplicado em `CoachViewModel.kt:949-956` é omissão mais relevante (porteira lexical do anexo determinístico). |
| N-21 | B | Acessibilidade de streaming (anúncio TalkBack por fragmento) e rolagem/IME não especificados. | §4.8 do plano [FATO]. | Critérios em CL-06: anunciar ferramenta/conclusão, não tokens; auto-scroll opt-out implícito ao rolar para cima; teste 200% com mensagem longa em streaming. |

---

## 8. Respostas diretas às perguntas específicas do prompt

**8.1 O plano realmente remove as amarras, ou cria “amarras novas”?**
Remove as amarras de **conversa** (parser-porteira, validador de allow-list/bolhas/léxico, dossiê fixo, JSON obrigatório, memória só-do-dia) — provado em C-01..C-10. Permanecem, e devem ser nomeadas ao usuário 0 como limites físicos/de segurança, não como restrições escondidas: (a) ferramentas tipadas são um contrato de acesso com paginação e tetos (D-09 reformulado); (b) orçamento de contexto de 4.096 tokens (metadata) com custo cumulativo por rodada (N-01/N-02) — é física do artefato, não escolha de produto; (c) uma inferência por vez + deadline (hardware); (d) autoridade do motor e escrita só com confirmação (D-08 — linha vermelha de segurança, não amarra de UX); (e) limites de escopo médico (D-01 ajustado). Nenhuma dessas é “validação velada”: todas são declaráveis na UI e no ADR. O que seria amarra nova indevida é manter, sob outro nome, triagem por palavra-chave — o plano não propõe isso, e o teste “0 recusa de tópico legítimo” do CL-01 é o guardião correto, desde que pré-registrado.

**8.2 “Acesso irrestrito a todos os dados” está suficientemente definido? §4.2 completo?**
Não ainda. Como desenho de contrato (tipado, paginado, read-only) está certo; como especificação, faltam: denylist campo a campo (N-07), regra de GPS/séries brutas, lixeira, foto (bytes/path), peso/altura vs. M-11, e o mapa de stores/arquivos fora do Room (16/16 tabelas ✓, ~19 stores ✗ em detalhe). Com esses quatro anexos no ADR, a alegação fica auditável; sem eles, “acesso total” é inverificável — e o teste de cobertura de CL-02 não detecta a falta (N-08).

**8.3 Tool calling no LiteRT-LM 0.20.1 é viável/confiável com o modelo atual?**
**Desconhecido — e é exatamente o que o CL-01 existe para responder.** A API existe (Context7 v0.20.0 + AAR 0.20.1 via javap). O que não existe é evidência de que Gemma 3 1B ou Gemma 4 E2B (artefatos do catálogo) chamem tools com confiabilidade em pt-BR, nem de que o caminho sobreviva a `enableResponseFormat`, GPU/Adreno e streaming. O plano está certo em gatear tudo no spike; errado em desenhar o spike para 6–10 tools em vez das 15 reais aprovadas. Medições mínimas de go/no-go: custo serializado das 15 descrições; acerto de seleção/argumentos por faixa de dificuldade; fidelidade numérica contra resultados; matriz format×GPU; TTFT/p95/RAM/térmico em 3 execuções seguidas; cancelamento; offline. Sem aparelho nesta sessão, tudo isso é **NÃO VERIFICÁVEL** aqui (§10).

**8.4 D-01..D-10 são necessárias, coerentes, justificadas?**
Necessárias, sim — são as colisões reais (§3.5). Como escritas: aceitar D-04, D-08, D-10; aceitar sequenciado D-05; ajustar D-01, D-02, D-06, D-07; **rejeitar como escritas D-03 e D-09** (formas ajustadas em §5). Faltam D-11..D-15 (trace, aparelho sem suporte, flag/rollback, GPS+peso, resumo/cache).

**8.5 O plano cumpre `AGENTS.md` e o processo (ADR, fatias, TDD, TTL/export/delete, sem destructive, sem dependência injustificada, sem dados reais)?**
Quase — com três dívidas: (1) §11 omite a emenda a `SPORTS_SCIENCE.md` e ADRs 0009/0029/0052–0055 (N-18), sem a qual D-01/D-03/D-06 nascem em contradição com a fonte de verdade; (2) remoção de testes em CL-08 sem inventário/contagens pode furar gates de data/app e a regra de não-reduzir cobertura (§6.5); (3) o spike CL-01 introduz candidatos de modelo sem artefato/licença nomeados — dependência (de modelo) entra sem a justificativa que `AGENTS.md` §3.8 exige. O resto confere: ADR antes de código, fatias com gates, migração aditiva, export/delete/reset preservados, nenhum dado real em CI/eval (fixtures sintéticas previstas), pureza de `core:model/domain`.

**8.6 Pode começar por CL-00/CL-01? Quais P0 antes de escrever código?**
**Sim para CL-00 (desde que corrigido conforme §9) e CL-01 (debug-only, sem tocar produção). Não para CL-02+ antes dos P0 do §2:** reformulação de D-01/D-03/D-09, emenda normativa completa no CL-00, spike medindo as 15 tools + matriz de formato + modelo stateless/persistente com gates pré-registrados, denylist de campos decidida, decisão de retenção/trace/dedup.

---

## 9. Plano priorizado revisado (ajustes a CL-00..CL-09)

Ordem revisada — dependências explícitas; nada de produção antes de CL-01 go/no-go:

| Fatia revisada | Conteúdo | Critério de saída (mensurável) | Depende de |
|---|---|---|---|
| **CL-00′ Docs & decisões** (= CL-00 corrigida) | ADR 0097 com D-01..D-10 reformuladas + D-11..D-15; emenda a `SPORTS_SCIENCE.md`; supersessão parcial 0009/0029/0051/0056/0057/0063/0073/0074/0078/0081/0084 **por seção**; menção a 0004/0052–0055; corrigir índice de `DECISIONS.md` (0095/0096); `PRIVACY.md` rascunho local-only; inventário completo de amarras (N-20) anexo ao plano | Usuário 0 aceita D-01..D-15 por escrito; `check_docs.py` verde; nenhum código tocado | Decisão do usuário 0 (D-01, D-03, D-06, D-07) |
| **CL-01′ Spike (debug-only)** | Harness com **as 15 descrições finais serializadas**; artefatos do catálogo (1B, E2B) + candidatos nomeados com SHA/licença (incl. braço FunctionGemma-roteador ou descarte fundamentado); matriz `enableResponseFormat`×tools×GPU/CPU; stateless×persistente; streaming×síncrono-nas-rodadas; contagem pré-envio; corpus sintético (tópicos, 1–3 tools encadeadas, conta, comparação, ausentes, injection, overflow, cancelamento) | Relatório com números + gates pré-registrados: acerto de tool/argumentos, 0 recusa legítima, fidelidade numérica (com consequência escrita se falhar), TTFT/p95/RAM/térmico 3× seguidas sem OOM, offline provado, cancelamento funciona. **Decisão registrada: tool calling nativo × dois passes/prefetch; modelo default mínimo; orçamento real** | Aparelho (S24U + 1 tier menor se possível) |
| **CL-02a Gateway núcleo** | Tools: profile (com denylist), health, training_state, plan/history, races, progress, weather, knowledge, calculate + `CoachDataGateway` read-only nesses recortes | Testes de domínio/dados verdes; saída de cada tool conforme tabela campo-a-campo; `null`≠0; fuso do perfil | CL-01 go |
| **CL-02b Gateway atividades** | search/get/series (agregados sem lat/lon; lixeira excluída), app_state (stores relevantes nomeados), chat_history (leitura) | Idem + cobertura varrendo tabelas **e** stores/arquivos (N-08) | CL-02a |
| **CL-03′ Contrato puro** | Prompt novo (sem “Rafael”, limites D-01/D-02/D-08 em camadas), planner com contagem real, tool-loop policy com orçamento **cumulativo**, trace fechado (N-10), política de resumo (D-15) | `:core:domain:test` + `:core:coach-contract:test` verdes; fingerprint novo; Kover domínio ≥85% | CL-01 (mecanismo de contagem) |
| **CL-04a Engine** | `LiteRtCoachChatEngine` no modelo escolhido pelo spike (stateless ou persistente), streaming final, cancelamento, deadline total, warmup com estado | Testes com fake engine; contrato do engine real em debug opt-in; sem log de payload | CL-03′ |
| **CL-04b Persistência** | v34 completa: `traceJson`, remapeamento de origin/TTL/dedup (N-09/N-11), export novo, cadeia 1→34, leitura de legado | Migração 33→34 + cadeia testadas; export/delete/reset com round-trip; regressão de Hoje/Tendências zero | CL-04a (pode paralelizar com CL-03′ em ramo próprio) |
| **CL-05′ VM + fluxos** (fusão VM/fluxos) | ViewModel de conversa + mapeamento de fluxos antigos para pergunta-natural/anexo **antes** da UI; replan só via sheets existentes | Testes de VM: envio livre, streaming/cancel/retry, dados usados, anexos, sem rede, paridade determinística dos anexos | CL-04a/b |
| **CL-06′ UI chat-first** | Timeline, streaming com anúncios contidos (N-21), dados usados, estados de modelo, 200%/dark/light/TalkBack | Compose tests + goldens revisados (não em massa); `assembleDebug` | CL-05′ |
| **CL-07′ (antiga CL-08) Limpeza** | Remover legado por inventário (N-20) com destino por arquivo; proxy/token fora do APK **só após** soak definido (sessões/dias + aceite); flag reusando `COACH_LOCAL_ROUTING` | `./gradlew check spotlessCheck koverVerify detekt lint assembleDebug` + `check_docs.py`; contagem de `@Test` antes/depois registrada; `rg` de resíduos; teste de ausência de rede observável | Soak do CL-06′ |
| **CL-09′ Eval final** | Corpus 30+ conversa / 20+ tools (como no plano) com gates do CL-01′; manual 200%/TalkBack/offline/modelo install-delete; fechamento de docs (incl. `SPORTS_SCIENCE.md` já emendada no CL-00′) | Aceite do usuário 0 nos critérios do §12 (corrigidos: nº5 memória honesta, nº8 perfil sem nome) | CL-07′ |

Paralelismo real: CL-02a/b podem correr após CL-01 em paralelo com CL-03′; CL-04b (persistência) é independente do engine e não deve ser empacotada nele. Nada de UI antes de CL-05′.

---

## 10. Itens NÃO VERIFICÁVEIS (nesta sessão)

| Item | Por quê | O que seria necessário |
|---|---|---|
| Tool calling confiável (1B/E2B) em pt-BR no S24U | Nenhum aparelho conectado; API ≠ comportamento | CL-01′ no aparelho, com os artefatos do catálogo |
| Contexto efetivo sob carga / `maxNumTokens` maior | Só metadata (4096 dynamic) [DOC]; sem aparelho | Spike variando `EngineConfig.maxNumTokens` com RAM/térmico medidos |
| TTFT/p95/tok-s, RAM, bateria, temperatura, OOM | Idem | Execuções repetidas no S24U + tier menor; baseline de 3 rodadas |
| TalkBack/200% reais da UI nova | UI ainda não existe; sem aparelho/emulador nesta auditoria | CL-06′ com aparelho/emulador + teste manual roteirizado |
| Qualidade da conversa (nota pt-BR) | Depende do spike | Rubrica curta + avaliação do usuário 0 (N-15) |
| Status do proxy em produção / comportamento do token em release | Fora do repositório; não inspecionado por regra desta auditoria | Verificação operacional separada (não bloqueia o ADR) |
| Análise jurídica LGPD/Data Safety definitiva | Fora do escopo técnico | Revisão jurídica/Play antes de release; este relatório cobre apenas coerência técnica com `PRIVACY.md` |
| Baseline completo (`check`, `koverVerify`, `lint`, `assembleDebug`, Roborazzi) no HEAD | Não executados (§1) | Rodar antes de CL-00′ fechar, para o “antes” da contagem de testes ser oficial |

---

## 11. Checklist de reprodução

```bash
# Estado
git rev-parse HEAD; git status --short; git log --oneline -10; adb devices

# Código das alegações
grep -n "scopePatterns\|fun resolveIntent" core/domain/src/main/kotlin/com/meucoach/core/domain/coach/FreeInputParser.kt
sed -n '621,665p' core/domain/src/main/kotlin/com/meucoach/core/domain/coach/CoachResponseValidator.kt
grep -n "Rafael" core/coach-contract/src/main/kotlin/com/meucoach/core/coachcontract/CoachSystemPrompts.kt   # (caminho conforme módulo)
grep -n "MAX_RECENT_TURNS" core/domain/src/main/kotlin/com/meucoach/core/domain/coach/ChatTurn.kt
sed -n '45,67p' app/src/main/kotlin/com/meucoach/app/coach/RoutingCoachApi.kt
sed -n '55,105p' app/src/main/kotlin/com/meucoach/app/coach/CoachModelCatalog.kt
sed -n '80,95p;179,183p;254p' app/src/main/kotlin/com/meucoach/app/coach/litert/LiteRtLocalEngine.kt
grep -n "COACH_LOCAL_ROUTING\|COACH_PROXY" app/build.gradle.kts app/src/main/kotlin/com/meucoach/app/di/AppModule.kt
sed -n '42,99p' core/data/src/main/kotlin/com/meucoach/core/data/db/MeuCoachDatabase.kt

# LiteRT-LM 0.20.1 (binário local)
JAR=$(find ~/.gradle/caches -name "litertlm-android-0.20.1-api.jar" | head -1)
unzip -o -q "$JAR" -d /tmp/opencode/litert-audit "com/google/ai/edge/litertlm/*"
javap -p -cp /tmp/opencode/litert-audit com.google.ai.edge.litertlm.ConversationConfig \
  com.google.ai.edge.litertlm.EngineConfig com.google.ai.edge.litertlm.Conversation \
  com.google.ai.edge.litertlm.SamplerConfig com.google.ai.edge.litertlm.BenchmarkInfo

# Baselines executadas
python3 tools/check_docs.py
./gradlew spotlessCheck
rm -rf core/domain/build/test-results core/coach-contract/build/test-results
./gradlew :core:domain:test :core:coach-contract:test --no-build-cache
```

Context7: biblioteca `/google-ai-edge/litert-lm` (resolve + 3 query-docs); a versão servida foi **v0.20.0** (0.20.1 não indexada) — para fatos da 0.20.1, usar a AAR acima.

---

## 12. Veredito final

**O plano é confiável como diagnóstico e como direção; não está confiável, ainda, como roteiro de implementação.** A auditoria confirma a tese central com evidência de código (três portões reais, nome fixo, default fraco, streaming descartado) e confirma que a arquitetura proposta — local-only, gateway read-only tipado, motor como autoridade — é a resposta certa ao pedido do usuário 0. Mas ela troca três problemas que o plano não viu por três que ele precisa resolver no papel antes de codar: o orçamento de contexto não fecha com 15 tools e rodadas cumulativas (N-01/N-02) e o modelo de conversa é contraditório (N-03); D-03/D-09 como escritas nascem em guerra com `AGENTS.md`/`SPORTS_SCIENCE.md`/ADR 0078 e precisam de reformulação em camadas; e “acesso total” sem denylist de campos e sem mapa de stores é uma alegação inverificável (N-07/N-08).

**Antes de criar o ADR 0097 e iniciar CL-01 (produção), é preciso:**
1. corrigir §11/CL-00 incluindo `SPORTS_SCIENCE.md` + ADR 0009/0029/0052–0055 e o índice de `DECISIONS.md` (N-18);
2. reformular D-01/D-02/D-03/D-06/D-07/D-09 conforme §5 e acrescentar D-11..D-15;
3. reescrever o CL-01 como CL-01′ (§9): 15 descrições reais, matriz de formato, stateless×persistente, contagem pré-envio, gates com consequência;
4. anexar ao plano a tabela campo-a-campo de denylist (N-07) e o inventário completo de amarras (N-20);
5. corrigir as linhas de §3.2 (C-04/C-08/C-09/C-10 e `MAX_EXCHANGES`).

Feito isso, CL-00′/CL-01′ podem começar de imediato — o spike é barato, debug-only e é ele quem transforma “super poderoso” de promessa em número. **CL-02 em diante somente com o relatório do spike aprovado pelo usuário 0.**
