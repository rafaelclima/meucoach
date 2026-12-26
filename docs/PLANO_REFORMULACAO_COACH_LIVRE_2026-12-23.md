# Plano de reformulação — Coach Livre (modelo local, leitura total e conversa aberta)

**Versão:** 0.3 · **Data:** 23/12/2026 · **Status:** aceito pelo usuário 0 em 23/12/2026 (D-01..D-15 conforme recomendações da auditoria); **CL-00 concluído** (ADR 0097 + emendas coordenadas de docs; sem código de produção); **CL-01 concluído em 23/12/2026** (spike debug-only no S24U — [relatório](COACH_LIVRE_SPIKE_CL-01_2026-12-23.md): G1/G4 falharam ⇒ dois passes JSON; **CL-02a concluído em 23/12/2026** — gateway read-only núcleo em `core:domain`/`core:data` com denylist travada em teste (ver §7/CL-02); **CL-02b concluído em 23/12/2026** — `search_activities`/`get_activity`/`get_activity_series`/`get_app_state`/`get_chat_history` com a mesma denylist e cobertura completa das 16 tabelas (ver §7/CL-02); CL-03 concluído em 23/12/2026 — prompt novo, planner de contexto e política do loop de dois passes puros, com o orçamento do §4.3 revisto (ver §4.3 “Revisão CL-03” e §7/CL-03); CL-04a/CL-04b concluídos em 23/12/2026 — engine local de dois passes + persistência Room v34 (ver §7/CL-04); **CL-05 concluído em 23/12/2026** — controller/VM da conversa contínua atrás de `COACH_LOCAL_ROUTING` (streaming/cancel/retry/erros tipados, YOU→COACH via CL-04b, histórico/legado e trace no estado; sem UI nova; ver §7/CL-05)).
**Auditoria:** [AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md](AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md) — veredito “aprovado com ressalvas”: diagnóstico confirmado (C-01..C-14), correções aplicadas nesta versão em §3.2/§3.4/§4/§6/§7/§9/§11/§13 e achados N-01..N-21 endereçados ou virados gate do spike.
**Decisão:** [ADR 0097](adr/0097-coach-livre-local-first-tools-open-chat.md) — Coach Livre local-first, ferramentas read-only e conversa aberta (aceito; implementação pendente).
**Escopo:** `core:model`, `core:domain`, `core:data`, `core:coach-contract`, `app/coach`, `app/ui/coach`, `app/di`, `infra/coach-proxy` (retirada), dados/Room, docs e avaliação em aparelho.
**Pedido do usuário 0:** reformulação completa do AI Coach; remover as amarras que engessam a
funcionalidade; começar usando **apenas o modelo local**, com **acesso irrestrito aos dados do
usuário**, conversando de verdade sobre tudo que cerca corrida (rua, esteira, ritmo, pace, provas,
treino e temas correlatos), e deixar o modelo poderoso o suficiente para ser útil a qualquer usuário.
**Prompt de auditoria:** [PROMPT_AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md](PROMPT_AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md)
**Base normativa atual:** `AGENTS.md`, `docs/adr/0004`, `0009`, `0029`, `0051`, `0052`–`0055`,
`0056`, `0057`, `0063`, `0073`, `0074`, `0078`, `0081`, `0084`, `docs/PRD_IA_COACH.md`,
`docs/PRD_COACH_CHAT.md`, `docs/PRD_IA_LOCAL.md`, `docs/SPORTS_SCIENCE.md`, `docs/PRIVACY.md`.
(Auditoria: a lista v0.1 omitia 0004/0009/0029/0052–0055, todos tocados por D-01/D-06/D-08.)
**Este documento não altera código nem decisões vigentes.** Ele substitui os trechos dos PRDs/ADRs
listados em §11 somente depois de auditoria e aceite explícito do usuário 0 em ADR novo.

---

## 1. Resumo executivo

O Coach atual não é pequeno por falta de modelo: ele foi construído como **reescritor de copy
determinística sob um dossiê fixo**, com três portões sucessivos antes e depois do modelo:

1. `FreeInputParser` decide se a mensagem pode chegar ao modelo; temas comuns de corrida e qualquer
   palavra do léxico médico/força/nutrição são recusados **antes da rede** (`FreeInputParser.kt`
   80–92, 178–194, 260–283).
2. `CoachOpenFlow` monta um dossiê estreito (semana, prescrição de hoje, último executado, 4 semanas,
   última revisão); histórico, perfil completo, sono/RHR/HRV/SpO2 em série, provas, evolução,
   comparações e demais corridas ficam fora (`CoachOpenFlow.kt` 27–59, `CoachOpenAnswer.kt` 257–294).
3. `CoachResponseValidator` rejeita a resposta se qualquer número, pace, FC, sigla ou tamanho não
   estiver na allow-list do dossiê, se houver termo médico/nutrição/força, verbo de prescrição,
   mais de 3 bolhas de 160 caracteres ou seções fora do contrato JSON
   (`CoachResponseValidator.kt` 43–58, 82–187, 243–306, 387–471, 621–665).

A consequência é exatamente a experiência que o usuário 0 descreveu: o modelo não pode fazer uma
conta de pace, explicar um conceito com exemplo numérico, comparar duas corridas, lembrar do turno
anterior fora do dia, falar de dor/fortalecimento/nutrição/hidratação como assunto de corrida ou
responder como um treinador; na dúvida, o validador derruba a resposta e a UI mostra um fallback
genérico. Além disso, o prompt fixa “Coach do **Rafael**” no código (`CoachSystemPrompts.kt` 91, 117,
142, 186, 210), então outro usuário já começa errado.

A proposta é trocar o contrato de “reescrita validada por allow-list” por **Coach Livre local**:

- **Acesso total, somente leitura:** o modelo consulta todos os dados locais do usuário por
  ferramentas tipadas executadas pelo app (sem SQL livre, sem escrita), com paginação e sem
  allow-list de campos. O acesso é irrestrito em conteúdo; o que existe é orçamento de tokens e
  formatação compacta.
- **Conversa de verdade:** texto livre em streaming, sem JSON obrigatório, sem limite de 3×160, sem
  filtro de palavras/tópicos, com histórico persistente entre dias, contexto gerenciado e memória de
  conversa.
- **Modelo local como único motor de IA do Coach:** sem proxy, sem token no APK, sem enviar dados de
  saúde para fora; se não houver modelo instalado, o app continua determinístico e oferece instalar.
- **Conhecimento e cálculo liberados:** o modelo pode explicar conceitos de corrida, usar
  conhecimento geral, fazer contas (com ferramenta de cálculo determinística) e discutir rua,
  esteira, provas, treino, recuperação, carga, sono, dor/lesão em nível educativo, força, mobilidade,
  nutrição/hidratação e uso do app.
- **Sem rejeição semântica da resposta:** o validador de números/bolhas/léxico sai do caminho de
  conversa. No lugar entra rastreabilidade: toda resposta traz as consultas que fez (“dados usados”),
  números pessoais vêm das ferramentas, e os cards determinísticos continuam sendo a fonte de verdade
  do treino.
- **O motor continua decidindo treino:** o modelo lê, analisa, ensina, questiona e sugere; qualquer
  alteração de plano, carga, pace ou perfil só acontece pelo fluxo determinístico existente, com
  diff, confirmação e desfazer. Essa é a única “linha vermelha” de autoridade que permanece.
- **Limite físico tratado de frente:** o contexto dos modelos atuais é 4.096 tokens de **metadata
  do artefato** (ADR 0084 §4.3, com a ressalva “dynamic”; ecoado em `PRD_IA_LOCAL.md:420,753` — não
  há §4.3 no PRD) e o 1B não sustenta tarefas complexas. Por isso o plano inclui um
  spike obrigatório de **tool calling + modelos candidatos + orçamento de contexto** antes de
  prometer “super poderoso” com o hardware atual; ferramentas + recuperação sob demanda são o que
  permitem acesso total dentro de 4k tokens.

---

## 2. Interpretação do pedido e princípios

### 2.1 O que o usuário 0 pediu

1. Reformulação completa da funcionalidade AI Coach.
2. Retirar todas as restrições/amarras que engessam a conversa.
3. Começar **apenas com o modelo local**, com acesso irrestrito a todos os dados do usuário.
4. Conversar como em um chat com um modelo de IA, sobre tudo relacionado ao propósito do app:
   corrida de rua, esteira, treino de corrida, ritmo, pace, prova, recuperação, carga e correlatos.
5. Deixar o modelo “super poderoso” para que outro usuário não abandone a funcionalidade.

### 2.2 Tradução para requisitos de produto

- **R1 — Sem portão de tópico:** nenhuma mensagem do usuário é recusada por palavra-chave, léxico ou
  intent. O parser determinístico deixa de ser porteira; no máximo vira atalho de UI/quick prompt.
- **R2 — Acesso total aos dados locais:** todos os dados do app sobre o usuário ficam disponíveis ao
  modelo por leitura, com `null` explícito quando ausente. “Irrestrito” = sem allow-list de campos
  nem filtro de consentimento por pacote dentro do aparelho; não significa despejar o banco inteiro
  no prompt nem permitir escrita/SQL. Ressalva (D-09 reformulado): as ferramentas tipadas são o
  contrato de acesso — permanecem paginação, tetos e a **denylist de campos** do §4.2 (GPS cru,
  serial/arquivo, foto, peso como base de cálculo). Isso deve constar do ADR e da cópia ao
  usuário, para “irrestrito” ser auditável e não promessa impossível.
- **R3 — Fala livre:** respostas em texto natural, streaming, multilinha, tamanho livre dentro do
  limite de geração; o modelo pode usar Markdown leve, explicações, exemplos, contas e comparações.
- **R4 — Conhecimento geral liberado:** pode explicar VDOT, ACWR, zonas, carga, periodização, rua ×
  esteira, provas, força, mobilidade, nutrição/hidratação, recuperação e conceitos de corrida sem
  precisar que o número/conceito esteja no dossiê. Dados **pessoais** vêm das ferramentas.
- **R5 — Contexto contínuo:** uma conversa única, persistida, que atravessa dias e turnos; o modelo
  vê histórico recente e pode consultar o histórico antigo por ferramenta.
- **R6 — Privacidade como vantagem:** a IA do Coach roda só no aparelho, sem proxy e sem rede; isso
  remove a necessidade de consentimento de nuvem v4 para conversar, mantendo controles de dados
  (exportar, apagar, resetar) e o aviso de que o modelo pode errar. Retenção do histórico é decisão
  explícita (D-06) — não permanência silenciosa de texto livre não validado.
- **R7 — Transparência:** cada resposta guarda/exibe quais consultas foram feitas; o usuário pode
  abrir os dados usados e conferir contra Hoje/Tendências/Corridas.
- **R8 — Autoridade do treino:** o LLM é treinador que fala e analisa, não um segundo motor. Não há
  ferramenta de escrita; ajustes são propostos e executados pelo fluxo existente após confirmação.

### 2.3 Princípios de engenharia (mantidos de `AGENTS.md`)

- `core:model` e `core:domain` continuam Kotlin/JVM puro; UI não calcula regra; adapters nas bordas.
- Determinismo do motor, dado ausente `null`, sem migração destrutiva, sem dado real no repositório/CI.
- Reutilizar calculadoras e formatadores puros existentes (`SessionBriefingEngine`,
  `RunSplitCalculator`, `CoachRunAnalysis`, `WeeklyReview`, `CoachProgress`, `PlanReplanner`, etc.)
  para o modelo não reinventar números.
- Testes primeiro; gates `check`, `spotlessCheck`, `koverVerify`, `detekt`, `lint`, `assembleDebug`,
  `tools/check_docs.py`.
- Design system, dark/light, 200%, TalkBack e alvos 48 dp continuam obrigatórios na UI nova.

---

## 3. Diagnóstico do estado atual

### 3.1 Fluxo atual (o que acontece quando o usuário escreve)

```text
texto digitado
  │
  ▼
FreeInputParser (determinístico, local)
  ├─ scopePatterns → OUT_OF_SCOPE (recusa copy pronta, sem modelo)
  ├─ intent fixo (ASK_WEEK/SESSION/REVIEW/PROGRESS/ADJUST/ANALYZE/ASK_COACHING…)
  └─ ASK_CLARIFY / SMALL_TALK / ACK (sem modelo)
  │
  ▼ (só ASK_COACHING, ANALYZE_LAST_RUN, ASK_HOW_TO_RUN-hoje, ASK_WEEK/REVIEW/PROGRESS…)
fonte Room escolhida pelo intent
  └─ CoachOpenFlow / CoachLastRunSource / CoachTodayWorkoutSource / …
     → dossiê/pacote fixo com subconjunto dos dados
  │
  ▼
CoachFreeAnswerPrompt → CoachLocalPrompts (JSON de entrada + JSON Schema)
  │
  ▼
RoutingCoachApi → LiteRtCoachApi (GPU/CPU, 1 inferência, timeout 30/120 s, 512/1200 tokens)
  │   (REPLAN_SUGGEST sempre proxy; REVIEW só LARGE; ANALYSIS/APPLY só LARGE+structuredAnalysis)
  ▼
CoachResponseValidator (allow-list de números, tamanho, léxico, prescrição, factsUsed…)
  ├─ Invalid → fallback copy determinística / “me enrolei”
  └─ Valid → bolha/timeline + chat_turns (TTL 90/180 d)
```

### 3.2 Catálogo das amarras (evidência e efeito)

| ID | Amarra | Evidência no código | Efeito prático |
|---|---|---|---|
| A-01 | Porteira de tópicos antes do modelo | `FreeInputParser.kt` 80–92 (`scopePatterns`), 260–283 (`resolveIntent`) | “Dor no joelho”, “fortalecimento”, “dieta”, “academia”, “o que é supercompensação?” e outras dúvidas de corrida são recusadas ou nem chegam ao modelo; outras frases sem palavra-chave viram `OUT_OF_SCOPE` |
| A-02 | Intents fixos e dossiê estreito | `CoachOpenFlow.kt` 27–59; `CoachOpenAnswer.kt` 257–294; `CoachViewModel.kt` 697–749 | Só um subconjunto de perguntas chama o modelo; perfil completo, histórico de corridas, saúde em série, provas, evolução, revisões antigas e memória não entram |
| A-03 | Porteira numérica sem escape | `CoachResponseValidator.kt` 243–306, 621–665; `CoachOpenAnswer.kt` 84–121 | Qualquer número fora dos fatos (inclusive exemplo didático, conta de pace, data, “5k em 25 min = 5:00/km”) derruba a resposta; números da própria pergunta nem entram na allow-list (`engineContext.substringAfter('\n')` exclui a linha da pergunta) |
| A-04 | Bloqueio de conceitos e métricas | `CoachResponseValidator.kt` 65–67, 82–187, 387–471; `CoachFreeAnswerPrompt.kt`; prompts | VDOT/ACWR/CTL/ATL/TSB/rTSS/etc. e palavras de saúde/força/nutrição são proibidos; promessa de memória dispara `Invalid`. Correção da auditoria: verbo de prescrição **sozinho** não invalida (exige token estrutural ou número descoberto, `CoachResponseValidator.kt:484-507`), citar duração planejada passa (`:397-400`), e frase de parada+encaminhamento tolera parte do léxico de sintomas (`:200-223,455-457`) |
| A-05 | Formato de fala engessado | `CoachResponseValidator.kt` 43–58, 337–361; `CoachChatBubbles.kt`; `CoachResponseSchemas.kt` 29–33, 111–120 | Máximo 3 bolhas de 160 caracteres; JSON obrigatório; respostas longas/estruturadas viram fallback; proíbe relatório mas também proíbe explicação longa |
| A-06 | Prompt de usuário único e tom de reescrita | `CoachSystemPrompts.kt` 91, 104, 117, 127, 142, 170, 186, 210 (“Coach do Rafael” — 8 ocorrências); `VERSION = 4` (`:14`) | Outro usuário recebe nome errado e persona fixa; o prompt manda “reescrever rationale”, não conversar; proíbe coisas que o validador também barra. “Reescrita” literal é só do EXPLAIN (`:94`); RUN_ANALYSIS/APPLY (`:185-236`) são análise sobre fact-pack |
| A-07 | Memória curta e por dia | `ChatTurn.kt:125` (`MAX_RECENT_TURNS = 4`); `CoachFreeAnswerPrompt.kt` 6–108 (`MAX_CHARS = 500` **por turno**, ≤2000 no total); `CoachViewModel.kt` 823–834 (só hoje); `CoachMemoryPolicy.kt` | Não existe conversa contínua: no máximo 4 turnos do dia; dias anteriores não são contexto; TTL 90/180 apaga a memória. Bônus da auditoria: só turnos `YOU`+`ANSWER` entram no contexto (`CoachRecentTurn.fromTurn`, `CoachFreeAnswerPrompt.kt:25-42`) — EXPLAIN/REVIEW/SUMMARY nunca são contexto |
| A-08 | Modelo local tratado como fallback restrito | `RoutingCoachApi.kt` 38–75; `CoachViewModel.kt:1402` `MAX_EXCHANGES = 30` (aplicado em `:617`); `CoachLocalPrompts.kt` 27–28 | `ANALYSIS`/`APPLY` locais exigem LARGE + `structuredAnalysis`; `REVIEW` exige LARGE; `REPLAN` sempre proxy; local não é dono da conversa. EXPLAIN tenta local em qualquer tier não-OFF; e há kill-switch de build: `!COACH_LOCAL_ROUTING` devolve remoto direto (`AppModule.kt:92-94`) — o §9 deve reusar esse mecanismo, não criar flag nova |
| A-09 | Prompt/JSON locais com projeções pobres | `CoachLocalPrompts.kt` 53–92, 135–198; `CoachLocalAnalysisAdapter.kt`; `CoachResponseSchemas.kt` 74–109 | Modelo local recebe fatos compactos sem números estruturados/sourceLabel, `factUsed` único, três campos fixos; sem ferramentas; sem streaming de resposta na UI |
| A-10 | Motor local novo por requisição, sem ferramentas, temperatura 0 | `LiteRtCoachApi.kt` 36–122; `LiteRtLocalEngine.kt` 78–138, 154–194; `LocalCoachEngine.kt` 6–29 | Sem `ConversationConfig.tools`, sem histórico no `Conversation`; `temperature=0.0`, `thinking=false`, 512/1200 tokens; uma inferência por vez. Correção da auditoria: `EngineConfig.maxNumTokens` não é **configurado** (`LiteRtLocalEngine.kt:179-183`), mas é **lido/medido** (`maxContextTokens`, `:254`; log em `LiteRtCoachApi.kt:108-112`). O engine emite `Flow<String>` (`:111-114`), mas a API coleta tudo em `StringBuilder` (`LiteRtCoachApi.kt:173-178`) — streaming é descartado |
| A-11 | Modelo default fraco | `CoachModelCatalog.kt` 59–106 (`Gemma3_1B` default; `Gemma4_E2B` opção explícita) | Quem anda com o app precisa baixar 2,59 GB manualmente para o modelo mais capaz; o default é fraco para raciocínio/tool calling |
| A-12 | Consentimento de nuvem bloqueia até o local | `CoachConsentStore.kt` 14–15, 37 (`CONSENT_VERSION = 4`); `CoachViewModel.kt` 246, 531–553, 602–625 | O usuário precisa aceitar payload de nuvem para uma resposta que nunca sairia do aparelho; revogar apaga histórico (o wipe é do ViewModel `:537-553` → `memory.clearAll()`; `CoachConsentStore.revoke()` só vira prefs); a copy trata local como se fosse nuvem. Correção: cards determinísticos renderizam sem consentimento (`CoachScreen.kt:312-322`) — bloqueado é o caminho de IA, não a aba inteira |
| A-13 | Proxy com token no APK | `app/build.gradle.kts:30-34`; `AppModule.kt:82-88`; `install.sh:553-564` | `COACH_PROXY_TOKEN` vai no `BuildConfig` **quando `-PcoachProxyToken` é passado** (vazio ⇒ `DisabledCoachApi`, `AppModule.kt:84-85`); superfície de custo/segurança desnecessária se o Coach passa a ser local-only |
| A-14 | UI híbrida de relatório + chat | `CoachScreen.kt` (cards intercalados, composer, histórico em sheet); `CoachFeedWindow.kt`; `CoachHistoryCard.kt`; `CoachChatComponents.kt` | Correção da auditoria: a superfície principal já é timeline de chat com anexos (revisão/progresso só quando alternados, `CoachScreen.kt:514-527`), não pilha de dashboard pura — mas respostas fatiadas em bolhas, sem streaming na fronteira UI/API (`CoachApi` devolve resposta inteira; Loading→`CoachTyping`), histórico completo escondido em sheet e cards de relatório intercalados quebram a sensação de conversa |

**Amarras adicionais encontradas pela auditoria (inventário para o CL-08 remover por lista, N-20):**

- Janela de feed de **2 trocas** (`CoachFeedWindow.kt:14,42-45`, aplicado em `CoachScreen.kt:347-350`) — turnos antigos do dia somem da tela principal mesmo dentro do TTL.
- Composer substituído por dica quando sem consentimento (`CoachScreen.kt:570-579`); quick replies só com composer ocioso/vazio (`:556-569`); chips fixos (“Por quê?/Ajustar/Olhar pra trás”, `CoachChatComponents.kt:487-527`).
- Sheets de intent fixos: sessão perdida (`CoachIntentSheets.kt:48-109`) e menos-tempo (`:118-272`, só dias futuros desta semana), ligados em `CoachScreen.kt:617-661`.
- `CoachReferencePolicy.kt:15-38` — porteira lexical (pace/ritmo/fc/zona/prescrit…) que pode reter o card determinístico mesmo quando a resposta do modelo é válida (aplicado em `CoachViewModel.kt:949-956`).
- `CoachNarrativeLoader` como caminho paralelo com allow-list própria (`CoachNarrativeLoader.kt:97-105,184-192`); só roda sob pedido explícito (`:80,168`).
- Tetos proativos: máx. 3 análises automáticas/dia e 1×/atividade (`CoachNewRunStore.kt:43-44,60`); narrativa nunca refeita para o mesmo hash (`CoachRunAnalysisFlow.kt:85-90,129-134`); persistência trunca seções em 5 bullets (`:203`).
- Fontes estreitas além do OpenFlow: `CoachLastRunSource.kt:35-41` (só última ou dia 0/−1), `CoachTodayWorkoutSource.kt:52-66` (só hoje), `CoachNextSource.kt:178-179` (semana atual+anterior).
- Export acoplado ao contrato antigo (`UserDataRepository.kt:211-224`: role/title/body/bullets/origin/inputsHash/transport/model/expiresAt) — migrar o formato de export faz parte do trabalho, não é detalhe.

### 3.3 O que já está pronto e deve ser reaproveitado

- Motor puro e calculadoras: `RunSplitCalculator`, `CoachRunAnalysis`, `CoachRunAnalysisCalculator`,
  `SessionBriefingEngine`, `WeeklyReviewAssembler`, `WeeklyReviewCalculator`, `CoachProgress`,
  `PlanReplanner`, `PlanCompletionCalculator`, `ReadinessCalculator`, `LoadCalculator`,
  `RaceTimePrediction`, `ProfileMapper`, etc.
- Fontes read-only: `CoachSignalsSource`, `CoachLastRunSource`, `CoachTodayWorkoutSource`,
  `CoachNextSource`, `CoachReviewSource`, `CoachProgressSource`, `ActivityRepository`,
  `DailyPrescriptionRepository`, `TrainingPlanRepository`, `RaceEventRepository`, `CheckInRepository`,
  `DailyMetricsRepository`.
- Formatação compacta com números já conferidos: `CoachRunAnalysisPackBuilder`,
  `CoachApplyWorkoutPackBuilder`, `CoachStagePackBuilder` podem virar formatação de retorno das
  ferramentas em vez de virarem lixo.
- Persistência local: Room v33, TTL e export/delete já testados; `chat_turns` já guarda turnos
  `YOU`/`COACH`, proveniência `transport/model`, `inputsHash`, `bulletsJson`; `CoachMemoryRepository`.
- Infra do modelo local: LiteRT-LM 0.20.1, download retomável/checksum/licença, GPU→CPU, serialização
  de inferência, medição de tokens/latência, `CoachModelStore`, tela “Dados e serviços”.
- Avaliação on-device existente: `LiteRtEvalActivity`, `CoachF1dEvalSuite`, `CoachF2dEvalSuite`,
  `fixtures/coach-eval` (serão substituídos/estendidos para o novo contrato).
- Design system: `McCard`, `McBottomBar`, tokens, `CoachBubble`, composer, empty/loading/error,
  padrões de 200%/TalkBack/goldens.

### 3.4 Limites físicos e o que “super poderoso” exige

1. **Contexto:** E2B e 1B têm 4.096 tokens de metadata do artefato, medidos no S24U em ADR 0084
   §4.3 (“dynamic” — teto sob carga não provado); o PRD só ecoa (`PRD_IA_LOCAL.md:420,753`).
   Não cabe “banco inteiro” no prompt. A saída é: ferramentas sob demanda + contexto enxuto +
   resumo/compactação; testar `EngineConfig.maxNumTokens` (e memória/KV cache) em spike, sem
   prometer contexto maior sem medição. O orçamento precisa ser **cumulativo por resposta**
   (declarações + cada resultado de ferramenta + saída), porque rodadas de tool call acumulam
   tokens na mesma conversa — um teto estático por turno subestima o custo real (auditoria N-02).
2. **Qualidade do modelo:** `PRD_IA_LOCAL.md` §4 registra 1B fraco em estruturado (seções vazias/
   loops) e E2B como único candidato a `structuredAnalysis`. Para chat livre com ferramentas e
   português natural, o 1B default provavelmente não sustenta tool calling confiável. O plano exige
   um **spike de modelos** (E2B atual e candidatos LiteRT-LM licenciados) com gate mensurável; se
   nenhum modelo local for satisfatório, isso é um fato de hardware/produto a comunicar e limitar o
   escopo, não esconder atrás de prompts.
3. **Tool calling:** a documentação do LiteRT-LM (v0.20.0 é a indexada no Context7; a AAR 0.20.1
   pinada no projeto, `libs.versions.toml:28`, contém a API — conferido por `javap` na auditoria)
   prevê `ConversationConfig(tools=…, automaticToolCalling=false/true)` com `@Tool`/`@ToolParam`
   ou `OpenApiTool` e `Message.tool`/`ToolResponse`, além de `EngineConfig.maxNumTokens`,
   `Conversation.getTokenCount()`/`BenchmarkInfo` e `cancelProcess()`. Isso **precisa ser provado
   no S24U** com o modelo real; se o modelo escolhido não chamar ferramentas de forma confiável, o
   fallback é dois passes JSON (modelo pede dados → app busca → modelo responde) ou prefetch
   determinístico, sem abrir mão do acesso total. Dois riscos que o spike deve testar
   explicitamente: (a) rodadas de tool call no exemplo documentado usam `sendMessage` **síncrono** —
   streaming pode entregar tool calls fragmentadas, então rodada-de-tool e rodada-final precisam de
   caminhos medidos separadamente; (b) `ConversationConfig.enableResponseFormat` (constrained
   decoding, hoje ligado via schema) pode conflitar com tools — e o build `-gpu` do E2B já falhou
   em constrained decoding no Adreno do S24U (`CoachModelCatalog.kt:80-82`).
4. **Hardware:** RAM/armazenamento/bateria/térmica já limitam tiers (`DeviceCoachCapabilitySource`);
   E2B usa ~2,6 GB de peso e mais memória; o plano mede p95 de primeira resposta, resposta completa,
   RAM, temperatura e consumo em S24U e em aparelho de tier menor antes de ligar por padrão.
5. **Aleatoriedade:** `temperature=0.0` atual é adequado a avaliação determinística, mas deixa a
   conversa rígida. Chat livre deve usar amostragem ajustada (ex.: 0.6–0.8/top-p 0.9, medida em
   eval), mantendo eval reproduzível com seed/temperatura fixas. Atenção: temperatura > 0 quebra
   a semântica de dedup/cache por `inputsHash` (índice único `(origin, inputsHash)` em
   `chat_turns`) — decisão D-15 define se turnos `CHAT` nascem com hash nulo e o cache fica só
   para eval determinística.

### 3.5 Tensões normativas que precisam de decisão explícita

O pedido colide com trechos escritos em `AGENTS.md` e ADRs vigentes. Isso não é detalhe: a auditoria
e um novo ADR precisam resolver cada ponto antes de codar.

| Tensão | Regra atual | Proposta no Coach Livre |
|---|---|---|
| Escopo de temas | “Não prescrever musculação, nutrição, emagrecimento ou diagnóstico” (`AGENTS.md` §5) — e ADR 0009 proíbe também **avaliar/acompanhar** força; ADR 0029 libera só copy estática de hidratação aprovada, sem números, nutrição = encaminhamento (`SPORTS_SCIENCE.md:68,395,681-682,853,862-863`) | **Educação genérica** sobre corrida e correlatos (força, mobilidade, nutrição/hidratação, dor/lesão, recuperação) **sem aconselhamento personalizado**; **não diagnosticar/tratar** nem prometer liberação médica; não prescrever dieta/medicamento/tratamento personalizado (kg/repetições/macros/ml personalizados = prescrição); dor/sintoma deferindo a `R-SAFE-01`/`R-START-02` (`SPORTS_SCIENCE.md:652-657,665`); em sinal de alerta, orientar interrupção/avaliação profissional. Exige emendar `SPORTS_SCIENCE.md` + supersessão parcial de ADR 0009/0029 (auditoria P0-2) |
| Números do Coach | IA declara `factsUsed` e só cita números dos fatos (ADR 0078, `AGENTS.md` §3.5); “nunca usar texto gerado por LLM para números ou decisões” (`SPORTS_SCIENCE.md:701`) | Regra **em camadas** (D-03 reformulado): números gerais/didáticos e contas via `calculate` são livres; número **pessoal** só de resultado de ferramenta na mesma conversa, com trace; divergência detectada → reparo/supressão, nunca exibição silenciosa nem fallback genérico; cards determinísticos seguem fonte de verdade |
| Validadores | `CoachResponseValidator` barra números/bolhas/termos/`factsUsed` | Validadores de conversa saem; ferramentas validam argumentos e o app garante somente leitura; resposta não é descartada por tamanho/número/léxico |
| Memória/consentimento | opt-in v4 de nuvem, TTL 90/180, minimização de payload; só texto validado persiste | Local-only sem rede; “ativar Coach” + licença do modelo; retenção por **decisão informada** D-06 (TTL configurável ou permanência com opt-in explicado); export/delete/reset mantidos |
| Proxy/DeepSeek | ADR 0051/0073/0078/0084 com proxy e nuvem | Novo Coach não usa proxy nem token; remover do APK depois da migração; deterministic/offline é o fallback |
| Escrita | IA nunca altera plano/carga/perfil; motor decide | **Mantido**: ferramentas somente leitura; sugestões passam pelo motor + confirmação/diff/undo |
| Privacidade de dados | nome/GPS/arquivo bruto/timestamps UTC ficam fora do payload | No local-only não há payload saindo; modelo pode ler os dados locais **via ferramentas, com a denylist do §4.2** (GPS cru, serial/arquivo bruto, foto/path e peso-como-cálculo continuam fora mesmo localmente — reversão declarada campo a campo, D-14); logs continuam sem texto/payload; export/delete/reset mantidos |

**Leitura recomendada:** “remover todas as restrições” significa retirar as **amarras de conversa e
de acesso a dados dentro do aparelho**, não autorizar o modelo a alterar treinos sozinho nem
transformar o app em ferramenta médica. O auditor deve contestar essa leitura em §6/D-01/D-02.

---

## 4. Arquitetura alvo

### 4.1 Três camadas, uma autoridade

```text
┌─────────────────────────────────────────────────────────────────────────┐
│ UI: conversa (streaming, histórico, dados usados, anexos determinísticos)│
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ mensagens / tool calls / eventos
┌───────────────────────────────▼─────────────────────────────────────────┐
│ CoachViewModel / ChatController                                         │
│  ├─ CoachChatEngine (local, LiteRT-LM)                                  │
│  ├─ ToolLoop (máx. rodadas, cancelamento, deadline, trace)              │
│  ├─ ContextWindowPlanner (orçamento de tokens, histórico, resumo)       │
│  └─ CoachMemoryRepository (chat_turns + traceJson + export/delete)      │
└───────────────┬─────────────────────────────────────┬───────────────────┘
                │ ferramentas read-only               │ resposta em texto
┌───────────────▼───────────────────────────┐  ┌──────▼──────────────────┐
│ CoachDataGateway (core:data, Room/DataStore)│  │ CoachChatEngine         │
│  ├─ query profile / activities / laps      │  │  LiteRt-LM 0.20.1       │
│  ├─ health / check-ins / readiness          │  │  tools + history +      │
│  ├─ plans / prescriptions / executions      │  │  streaming + cancel     │
│  ├─ races / reviews / progress / weather    │  └─────────────────────────┘
│  ├─ chat history / app state / knowledge    │
│  └─ pure calculators (reuso do motor)       │
└─────────────────────────────────────────────┘
     Motor determinístico (INALTERADO) decide treino, carga, pace, plano.
     Escrita só pelo fluxo existente (ApplyReplan/CompleteSession/etc.),
     com diff, confirmação explícita e undo.
```

### 4.2 Acesso total com ferramentas read-only

O modelo **não** recebe SQL nem acesso ao Room. O app expõe um contrato tipado, somente leitura,
com consultas amplas e paginadas. A cobertura é intencionalmente total: qualquer dado do usuário
no app deve ser alcançável; um teste de cobertura falha se uma entidade/tabela nova não estiver
mapeada.

| Dado local | Origem | Ferramenta / ação | Regras |
|---|---|---|---|
| Perfil completo, meta, experiência, disponibilidade, preferências, cidade/fuso, limiares, zonas, VDOT e proveniência, peso/altura, problema recente, estágio Começo | `athlete_profile`, `StartToRunStore`, `CoachLocalSettings` | `get_profile` | Retorna todos os campos; `null` explícito; sem hardcode de nome |
| Corridas, esteira, caminhada, outras atividades; voltas, modalidade, inclinação, comparação, insights, vínculos com sessão/execução, fonte/arquivo metadados | `activities`, `laps`, `activity_alternates`, `session_executions` | `search_activities`, `get_activity` | Filtros por período, esporte, modalidade, distância, pace/FC, ordenação; paginação; detalhe inclui splits e comparação; nunca logar payload |
| Séries de amostras (FC/pace/elevação/cadência), rota | `sample_blobs` | `get_activity_series` | Agregados/decimados por km ou tempo; pontos brutos sob pedido local com limite; sem enviar bytes para lugar nenhum |
| Métricas diárias e check-ins: sono, RHR, HRV, SpO2, fadiga, estresse, dor 0–10, passada alterada, piora, doença/lesão, calor | `daily_metrics`, `daily_check_ins` | `get_health` | Faixa de datas e agregados; distingue `null` de zero; nunca vira diagnóstico |
| Prontidão, carga (TRIMP/rTSS/sRPE/CTL/ATL/TSB/ACWR), zonas, previsões | calculadoras puras existentes | `get_training_state` | Reusa funções do domínio; devolve também regra/evidência/confiança quando existir |
| Semanas, sessões, estruturas, alvos, prescrições, execuções, revisões e motivos | `weekly_plans`, `planned_sessions`, `daily_prescriptions`, `session_executions`, `weekly_plan_revisions` | `get_plan`, `get_training_history` | Semana atual, prévias, histórico, diffs, regras/evidências; status e evidência completos |
| Provas planejadas/concluídas/canceladas, distâncias em metros, meta, projeção/previsão | `race_events` + calculadoras | `get_races` | Próximas e histórico; sem inventar prova |
| Revisões semanais, progresso de 4 semanas, aderência, volume, intensidade | `WeeklyReviewAssembler`, `WeeklyReviewCalculator`, `CoachProgress` | `get_progress` | Mesmos números das abas Tendências/Coach |
| Clima/cache local | `weather_snapshots` | `get_weather` | Faixa de datas; origem e `null` |
| Histórico da conversa | `chat_turns` (+ `traceJson`) | `get_chat_history` | Busca por período/texto; lê turnos antigos e resumos |
| Regras, evidências e guia do app | `ExplanationCatalog`, `SPORTS_SCIENCE.md` refletido no domínio, guia curado | `get_knowledge` | Devolve ID, texto legível, força/limitação; sem expor caminho de arquivo/segredo |
| Cálculos de corrida | funções puras (pace/tempo/distância, splits, previsões) | `calculate` | Pace ↔ tempo ↔ distância, parciais, metades, previsão de prova; saída estruturada e arredondamento definido |
| Estado de importação/preferências | `import_jobs`, DataStores | `get_app_state` | Estado do app para ajuda; nunca segredos/tokens |

**Regras do contrato de ferramentas:**

- Interface `CoachDataGateway` só tem métodos de leitura; o adaptador de tools nunca recebe DAO de
  escrita. Teste de arquitetura/reflexão garante ausência de operações mutáveis.
- Argumentos validados por schema (datas ISO locais, IDs, enums, limites); resultados JSON
  compactos com `data`, `meta` (contagem, faixa, `truncated`, próximo cursor).
- Paginação e teto de tokens por resultado garantem o orçamento; quando truncar, o modelo sabe e
  pode pedir um recorte menor.
- Datas/horas no fuso do perfil; unidades métricas; `null` explícito; sem `0` para ausência.
- Nenhum resultado/argumento vai para log; apenas nome da ferramenta, status, duração e nº de chars.
- O modelo pode consultar qualquer ferramenta a qualquer turno; não há allow-list por intenção nem
  por consentimento de pacote dentro do aparelho. **O contrato de ferramentas é, ele mesmo, a
  superfície de acesso** — “sem allow-list” (D-09 reformulado) significa sem allow-list de payload
  remoto; permanecem contrato mínimo-necessário, paginação e a denylist abaixo.

**Denylist de campos (decisão D-14; auditoria N-07) — o gateway nunca devolve:**

| Campo/origem | Por quê | Forma permitida |
|---|---|---|
| `lat/lon` de perfil e por ponto em `sample_blobs`; `locationKey` (`"lat,lon"`) de `weather_snapshots` | Rota/localização precisa (hoje excluída por ADR 0078/`PRIVACY.md`) | Séries agregadas por km/tempo **sem** lat/lon; cidade/fuso do perfil |
| `sourceId` = serial FIT, `deviceName`, `rawFilePath`, nome/sha256/`errorMessage` de `import_jobs` (contém path) | Identificadores de dispositivo/arquivo bruto | “importado via arquivo/Health Connect” sem serial/caminho/hash |
| `avatarPath` e bytes de `ProfilePhotoStore`; bytes/`ArtPhotoStore` | Arquivos fora do Room | `hasAvatar/hasPhoto: Boolean`, nunca path/bytes |
| Peso/altura ao modelo como base de cálculo/conselho | M-11: peso não entra em nenhuma decisão (`SPORTS_SCIENCE.md:101,682-683`) | Só se o usuário perguntar o próprio valor cadastrado; nunca para dosagem/meta |
| Atividades em lixeira (`deletedAt`) | Gateway não pode “citar” corrida apagada | Excluir de search/get/series (mesma regra do export atual, `UserDataRepository.kt:65,84,172`) |
| `DataEpochStore`, cursores internos (`HealthSyncStore` além de “última sincronização em …”), snapshots JSON de revisão com perfil embutido | Estado de máquina, não dado do usuário | Estado resumido em `get_app_state`; revisões devolvem diffs, não o JSON bruto |

**Fora do Room (auditoria N-08):** existe **1 DataStore** de verdade (`StartToRunStore`); os demais
stores são SharedPreferences (~19) ou arquivos. O gateway/CL-02 deve mapear nominalmente os que
afetam o chat — `HealthSyncStore` (frescura dos dados de saúde), `TreadmillHeatOverrideStore` e
`LowImpactWalkStore` (interpretam a prescrição do dia), `FileCoachModelStore` (modelo
instalado/ausente), `CoachLocalSettings` — e declarar excluídos os demais (tour, story, tips).
O teste de completude varre tabelas **e** stores/arquivos **e** colunas novas, com allowlist de
campos por ferramenta travada em teste.

### 4.3 Modelo de conversa e memória

- **Uma conversa contínua** no Coach (com divisórias por dia); `chat_turns` passa a guardar turnos
  `CHAT`/`YOU` com o texto completo; resumos antigos podem ser `CHAT_SUMMARY` (opcional na primeira
  entrega). Não existe mais separação “explicação/revisão/análise” como únicos turnos de IA.
- **Histórico recente** montado por `ContextWindowPlanner` a partir do banco; **histórico antigo**
  acessível via `get_chat_history` (assim a conversa pode ser longa sem estourar contexto).
- **Resumo/compactação:** se necessário (medido no spike), gerar resumo curto local em um turno
  separado quando o histórico recente não couber; resumo é contexto de conversa, não autoridade.
- **Persistência:** `chat_turns` (Room) com `origin` novo `CHAT` (e opcional `CHAT_SUMMARY`), campo
  `traceJson` aditivo proposto via Room **v34** (`ALTER TABLE chat_turns ADD COLUMN traceJson TEXT`)
  para guardar as consultas da resposta (“Dados usados”) sem o resultado cru; turnos antigos ficam
  com `NULL`. Export/delete/reset incluem o novo campo/turnos. Migração aditiva testada 33→34 e
  cadeia 1→34, sem `fallbackToDestructiveMigration`. Detalhes que a v0.1 subestimava (auditoria
  N-09/N-10/N-11): o `origin` atual é enum fechado (`EXPLAIN/REVIEW/SUMMARY/ANSWER`,
  `ChatTurn.kt:47`) e `when`s exaustivos + o filtro `coachTurn()` descartam origin desconhecido em
  silêncio — remapear tudo com teste; `expiresAt` é `NOT NULL` com poda a cada escrita
  (`CoachMemoryRepository.kt:40,57`), então “sem TTL” (D-06) precisa de sentinela/schema, não só
  policy; os índices únicos `(origin, weekStart)` e `(origin, inputsHash)` exigem decisão para
  `CHAT` (D-15: hash nulo, cache só no eval); `traceJson` guarda **só** nome da ferramenta +
  contagem + bucket de período — nunca valores crus nem texto livre de busca — e entra no export
  (`UserDataRepository.kt:211-224` hoje serializa o formato antigo) e no `34.json`.
- **TTL:** decisão D-06; recomendação: manter histórico local até o usuário apagar (nova conversa
  contínua; TTL só para legado) porque o armazenamento é local e o usuário pediu menos restrições;
  se mantido TTL, que seja configurável e explicado. `CoachMemoryPolicy` e PRIVACY refletem a decisão.
- **Orçamento de contexto (alvo para 4.096 tokens, ajustado após medição no spike):**

| Bloco | Teto inicial |
|---|---|
| System prompt + descrições de ferramentas | ≤ 700 tokens |
| Snapshot automático (data local, nome, estágio/plano do dia) | ≤ 120 tokens |
| Resumo do histórico (se existir) | ≤ 250 tokens |
| Turnos recentes | ≤ 700 tokens |
| Resultados de ferramentas no turno | ≤ 1.000 tokens |
| Reserva de saída | ≤ 800 tokens |
| Margem para diferença de tokenizer | ≥ 500 tokens |

  O planner corta do menos importante para o mais importante (turnos antigos → resultados
  detalhados → resumo) e nunca corta uma pergunta atual. Ferramentas têm timeout e limite de
  rodadas (ex.: máximo 8 chamadas / 4 rodadas por resposta) para não entrar em loop.

  **Correções da auditoria (N-01/N-02/N-12):** o §4.2 nomeia **15 ferramentas** — o teto de 700
  tokens para system+tools é hipótese a medir no spike com as descrições reais serializadas, não
  premissa. O orçamento vale **cumulativamente por resposta** (declarações + resultados de todas
  as rodadas + saída), porque tool responses acumulam na conversa; 4 rodadas × 1.000 estourariam
  sozinhas o contexto. Saída fixa em **800** neste orçamento (§4.7 alinhado). E há uma decisão de
  arquitetura em aberto que o spike resolve com número (N-03): planner que reconstrói o histórico
  a cada turno (stateless — paga prefill repetido) × `Conversation` viva do LiteRT-LM (histórico
  interno não truncável no meio). O planner só pode cortar o que consegue **contar antes de
  enviar** (`getTokenCount()` é pós-envio; validar `renderMessageIntoString` no spike, N-06).

  **Revisão CL-03 (23/12/2026, com os números do CL-01 §5.1/§5.3; a tabela acima fica como
  histórico da hipótese de tool calling nativo):** as 15 declarações verbosas custam ~1.609 tokens
  (~3,9 chars/token), então o teto “system+tools ≤ 700” está derrubado e o orçamento passa a ser
  **por passe** no desenho de dois passes: o falante (passe 2) **não** recebe declarações — recebe
  fatos. Orçamento revisto do passe 2 (contexto conservador de 4.096): prompt do falante ≤ 650
  (renderizado ≈596 estimados), snapshot ≤ 120, resumo ≤ 250, turnos recentes ≤ 700, fatos de
  ferramentas **cumulativos** ≤ 1.000, saída 800, margem ≥ 500 (soma 4.020 ≤ 4.096). Passe 1
  (planner) paga prompt + schema compacto ≤ 1.400 (medido: prompt ≈277 + schema de 3.697 chars
  ≈1.057 estimados), snapshot, histórico recente, pergunta, saída JSON 256 e a mesma margem.
  Contagem pré-envio **estimada** por render + calibração declarada de 3,5 chars/token (abaixo dos
  ~3,9 medidos, para superestimar o custo) + margem — nunca exatidão fingida, pois a AAR 0.20.1 não
  expõe contagem pré-envio. Cortes: turnos antigos primeiro (seguem acessíveis via
  `get_chat_history`), depois o resumo; a pergunta atual nunca é cortada — se os blocos fixos
  sozinhos estouram, o planner reporta overflow. O planner atua na criação da conversa
  (`Conversation` persistente não trunca o meio, CL-01 §5.3). **Revisão CL-09 (23/12/2026):** o
  schema compacto ganha limites numéricos (`limit`/`weeks` 1–20) e enums (`sport`, `modality`,
  `status`, `bucket`, `kind`) na própria gramática — medido em ≈1.465 estimados (system+schema),
  o teto declarado do bloco fixo do passe 1 (`PLANNER_FIXED_MAX`) foi revisado de 1.400 para 1.500
  e depois para 1.600 com a regra anti-restrição do planner (medido ≈1.541);
  a matemática total do passe 1 não muda (saída 256 + margem 500 dentro dos 4.096, snapshot/turnos
  com o restante). **Revisão CL-09 (25/12/2026):** a regra de formato de pace no prompt do falante
  (min:seg/km, nunca segundos por quilômetro — medido em aparelho: o speaker citava “500 s/km”
  copiando os fatos) elevou o prompt renderizado a ≈669 estimados; o teto declarado
  (`SPEAKER_SYSTEM_MAX`) foi revisado de 650 para 680, e a soma do passe 2 vai a 4.050 ≤ 4.096
  com a margem de 500 intacta. **Revisão 25/12/2026 (check-in):** a descrição de `get_health` no
  schema explícita o check-in e a ordem “mais recentes primeiro”, e o prompt do falante lista
  `check-in` entre os números pessoais; medidos ≈1.563 estimados no bloco fixo do passe 1 (≤1.600)
  e ≈678 no falante com nome (≤680). **Revisão 25/12/2026 (sono):** o digest formata sono em horas
  e minutos (`6h47`/`7h`/`45 min`, sem minutos totais) e o prompt do falante ganha a regra
  correspondente; medidos 692 estimados sem nome e 698 com nome, teto do falante revisado de 680
  para 700 e soma do passe 2 em 4.070 ≤ 4.096 com a margem de 500 intacta.

### 4.4 Resposta livre, grounding e transparência

- **Sem JSON no chat:** a resposta final é texto natural em pt-BR (Markdown leve suportado:
  parágrafos, listas, negrito/cabeçalhos simples), em streaming na tela. Não há schema fechado,
  `title/body/bullets`, limite de 3 bolhas/160 chars, `factsUsed` como enum, nem `suggestedAction`
  obrigatório.
- **Sem validador semântico:** `CoachResponseValidator` deixa de decidir se a resposta aparece. O
  que permanece é validação de contrato das ferramentas (nome/argumentos) e de segurança de
  execução (timeouts, cancelamento, limite de tokens), não de conteúdo.
- **Grounding por ferramenta + card determinístico (regra em camadas, D-03 reformulado):**
  - números **gerais/didáticos** e contas são livres (com `calculate` para aritmética);
  - número **pessoal** só pode vir de resultado de ferramenta na mesma conversa, rastreável no
    trace; divergência detectável contra os resultados → **reparo automático ou supressão da
    frase**, nunca exibição silenciosa do número errado nem fallback genérico da resposta inteira.
    Se o eval mostrar que nem reparo/supressão se sustentam no modelo local, a consequência
    escrita é limitar a promessa (ex.: modo conversa × modo com dados), não afrouxar o gate;
  - o trace da resposta registra ferramentas/chamadas e o resumo do que foi lido (esquema fechado
    de D-11); a UI oferece “Dados usados nesta resposta” expansível, com links para a
    corrida/plano/check-in de origem;
  - os cards determinísticos existentes (Hoje, análise de corrida, briefing de aplicação, revisão)
    continuam disponíveis como anexos/atalhos, e são a fonte de verdade dos números do motor.
- **`factsUsed` sai como gate de prosa**; o trace de ferramentas é a nova auditoria, voltada a dados
  consultados, não a allow-list de dígitos.

### 4.5 Escopo de conversa e segurança (proposta)

**Pode conversar (sem recusa por palavra-chave):**

- corrida de rua, esteira, trilha, caminhada e caminhada-corrida (Começo);
- treino, periodização, volume, intensidade, carga, recuperação, sono, estresse, calor/umidade;
- ritmo, pace, FC, zonas, RPE, VDOT, ACWR, TRIMP/rTSS/sRPE, CTL/ATL/TSB e outros conceitos — explicar
  em linguagem de corredor e usar os números do usuário quando consultados;
- provas (5k, 10k, meia, maratona, distâncias customizadas), metas, estratégia de prova, taper,
  pós-prova;
- força, mobilidade, alongamento, core, prevenção de lesões, dor/desconforto, nutrição, hidratação e
  recuperação **como conteúdo educativo geral de corrida**;
- análise de qualquer corrida/atividade do histórico, comparação entre corridas, evolução;
- uso do app, dados, privacidade, importação, Health Connect, exportar/apagar;
- perguntas sobre o próprio histórico de conversa.

**Limites que permanecem (proposta para decisão D-01/D-02):**

- Não diagnosticar doença/lesão, não prescrever tratamento/medicamento, não dar liberação médica ou
  prometer segurança; em sintomas de alerta (ex.: dor no peito, desmaio, falta de ar importante),
  orientar interromper e procurar avaliação profissional com empatia — sem recusa genérica de
  conversa nem bloqueio de tema. Dor/desconforto de corrida **deferem às regras de segurança já
  codificadas** (`R-SAFE-01`, `R-START-02`, `SPORTS_SCIENCE.md:652-657,665`) em vez de o modelo
  opinar livremente; “educação” não vira plano personalizado (séries/kg/dieta calculados para a
  pessoa = prescrição, proibida). Frases de liberação (“está liberado para correr”, “pode forçar”)
  entram no prompt como proibidas e no corpus do eval como falha.
- Não alterar plano, prescrição, carga, check-in, perfil ou conclusão; sem ferramentas de escrita.
  Sugestões de ajuste são texto/ação que abre o fluxo existente com confirmação, diff e undo.
- Aviso claro de que o Coach é uma IA local, pode errar e não substitui profissional.

### 4.6 Privacidade e consentimento no modo local-only

- O novo Coach **não faz chamadas de rede**. `RoutingCoachApi`, `HttpCoachApi`, `CoachProxyToken`,
  `COACH_PROXY_URL` saem do caminho do Coach (e devem ser removidos do APK/DI/build na limpeza,
  decisão D-05); `DisabledCoachApi` não é mais fallback de IA — o fallback é a UI determinística +
  instalação do modelo.
- Como nenhum dado sai do aparelho, o portão `CoachConsentStore` v4 de nuvem deixa de ser
  pré-requisito para conversar. O que fica: instalar baixar/aceitar licença do modelo + switch
  “Ativar Coach” (ou usar o modelo instalado, conforme UX) + aviso de IA local. Revogar/desligar
  apaga histórico se o usuário pedir; “apagar tudo”/reset continuam removendo dados, histórico e
  modelos.
- `PRIVACY.md`, Data Safety e textos de Dados e serviços mudam: processamento on-device, sem
  coleta/compartilhamento de saúde para IA; modelo é arquivo baixável e apagável; logs sem
  payload/texto. Registrar também: o **download do artefato do modelo** é tráfego de rede para
  buscar um arquivo público (não é dado de saúde) — declarado no Data Safety/declaração de IA da
  Play em vez de fingir “zero rede” no formulário; e a análise jurídica/LGPD definitiva é item de
  release, fora do ADR técnico.
- Export/delete/reset incluem turnos `CHAT` e `traceJson`; nada de dados reais em fixtures/CI.

### 4.7 Estratégia de modelo local e desempenho

- **Modelo local é o único motor de IA do Coach** (decisão D-05); nenhum provedor remoto no caminho.
- **Default capaz:** não usar o 1B como default do Coach Livre. O spike deve escolher o modelo
  mínimo capaz de tool calling/pt-BR/raciocínio; candidato atual medido é Gemma 4 E2B (Apache-2.0,
  2,59 GB, 4.096 tokens no S24U), mas candidatos LiteRT-LM adicionais com licença verificada devem
  ser benchmarkados no S24U (incluindo `maxNumTokens` se suportado, memória, tok/s, tool calling e
  qualidade em pt-BR). O 1B pode virar modo “leve” explícito sem ferramentas ou ser desaconselhado,
  não default silencioso.
- **Amostragem de conversa:** temperatura/top-p/repetition configuráveis por modo (conversa vs
  eval determinística); testar no aparelho; não fixar 0.0 para o chat se a qualidade de fala piorar.
- **Streaming e cancelamento:** `LocalCoachEngine.generate` já emite `Flow<String>`; a nova sessão
  deve transmitir tokens para a UI, aceitar cancelar/parar, respeitar `viewModelScope`, manter uma
  inferência por vez e promover `warmUp` com estado “preparando o Coach local” (sem spinner mudo).
- **Limites de saída:** teto por resposta alinhado ao orçamento do §4.3 (**800 tokens** no contexto
  de 4.096) e possibilidade de “continuar”; nunca rejeitar por tamanho — o planner garante o total.
- **Térmico/bateria/RAM:** medir em execuções seguidas no S24U e tier menor, com instrumento
  nomeado (thermal headroom via `PowerManager` — API disponível no minSdk 31 —, PSS/`MemAvailable`
  e dreno de bateria observado); manter inferência só em foreground; mostrar estado; se o aparelho
  não suportar o modelo escolhido, explicar e manter o Coach determinístico (UX/decisão D-12).

### 4.8 UI/UX — chat-first de verdade

- **Tela principal do Coach = conversa.** Saudação curta determinística (nome vindo do perfil;
  sem nome fixo), sugestões de início opcionais e timeline de mensagens; sem pilha de cards de
  relatório (próximo treino/travas/explicação/revisão/progresso/histórico) como tela padrão.
- **Mensagens:** usuário à direita (lima), Coach à esquerda (superfície elevada), parágrafos
  naturais com Markdown leve, streaming visível, hora discreta, sem corte em 160 chars; mensagem
  longa rola/quebra; “Parar” durante geração e “Tentar de novo” em falha.
- **Ferramentas em ação:** indicador discreto (“Consultando suas corridas… / lendo sono e check-ins…”)
  e, ao final, “Dados usados nesta resposta” expansível, com as consultas feitas e links para
  Corrida/Plano/Check-in. Nada de JSON/código interno/`reason` técnico na superfície.
- **Ações rápidas:** chips opcionais (ex.: “Analisar última corrida”, “Como corro hoje?”, “Semana
  passada”, “Como estou evoluindo?”, “Ajustar semana”) que apenas preenchem/enviam uma pergunta
  natural; nenhum chip é obrigatório nem bloqueia a digitação.
- **Anexos determinísticos:** quando a pergunta pede um card (análise da corrida, briefing de
  aplicação, revisão, plano), ele aparece como anexo expansível abaixo da resposta/atalho, com os
  mesmos componentes determinísticos reutilizados; não substitui a fala do modelo.
- **Histórico:** conversa única com divisórias “Hoje/Ontem/data”; botão “Apagar conversa” /
  “Nova conversa” em menu; “Dados usados” preservado por resposta; opção de apagar item.
- **Estados:** sem modelo instalado (explicar tamanho/RAM/licença e abrir Dados e serviços),
  preparando modelo (warmup), gerando (streaming + parar), consultando dados, erro/timeout
  (mensagem natural + tentar de novo), cancelado, offline (funciona normal, é local), tela vazia.
- **Acessibilidade/design:** tokens do design system, dark-first + light completo, 200% sem corte,
  TalkBack com semântica de mensagem/ordem, alvos 48 dp, contraste AA, números tabulares nos anexos;
  sem hex solto nem componente novo se existir equivalente.
- **Fora da tela:** Hoje/Tendências/Corridas/Perfil continuam com suas telas e cards atuais; o
  Coach deixa de repetir dashboard e vira o lugar da conversa.

### 4.9 Fronteiras de módulos e arquivos previstos

| Módulo | O que entra |
|---|---|
| `core:model` | DTOs/dados do usuário se necessário (sem Android), sem quebrar tipos existentes |
| `core:domain/coach/chat` (novo pacote puro) | contratos puros de ferramentas/DTOs, plano de contexto, regras de seleção de histórico, validação de argumentos, formatação de resultados, cálculos expostos por ferramenta, política de privacidade/escopo em texto |
| `core:domain` (existente) | reaproveitar calculadoras; `CoachChatBubbles`/validador antigo saem do caminho; nenhum Android |
| `core:data/coach` | `CoachDataGateway` (implementação Room/DataStore, somente leitura), adaptadores de paginação/formatação, extensão de `CoachMemoryRepository`/DAO, migração v34 aditiva |
| `core:coach-contract` | novo prompt de sistema/tool instructions e versão (`VERSION` nova); prompts/schemas antigos removidos após migração; testes de fingerprint |
| `app/coach/litert` | tool loop/Conversation API, streaming, cancelamento, contexto, sampling, tratamento de erro local; `LiteRtCoachApi` antigo substituído/retirado |
| `app/ui/coach` | nova tela/composer/timeline/estado do ViewModel; cards determinísticos como anexos; remover parser/coordenadores antigos do fluxo |
| `app/di` | DI só local para Coach; remover `HttpCoachApi`/`RoutingCoachApi`/token do app quando a flag antiga sair |
| `app/ui/data` / `CoachModelCatalog` | default capaz, estados de instalação/licença, texto de privacidade local-only |
| `infra/coach-proxy` | não é mais usado pelo app; retirar do build/CI e arquivar/remover após decisão D-05 |

---

## 5. Alternativas avaliadas

| Alternativa | Prós | Contras | Veredito |
|---|---|---|---|
| Ajustar prompts e ampliar allow-list mantendo parser/validador/dossiê | Menor diff | Mantém exatamente a frustração; toda pergunta nova exige outro campo/fato; números gerais/contas continuam barrados | **Descartada** |
| Despejar o banco/DTOs inteiros no prompt | “Acesso total” literal, implementação simples | 4k tokens não cabem; cresce com histórico; custo/latência; perde precisão e privacidade de contexto; modelo se perde | **Descartada** |
| SQL livre/ferramentas genéricas no modelo | Flexível | Superfície de segurança, injeção, auditoria e testes pobre; SQLite local sem sandbox; prompt injection pode ler tudo/alterar se descuidado | **Descartada** |
| Ferramentas read-only tipadas + tool calling (manual loop) | Acesso total sob demanda, auditável, seguro, funciona no 4k, permite cálculos determinísticos, conversa contínua | Depende de tool calling confiável no modelo local; exige schema/orçamento de contexto; mais rodadas | **Recomendada** (sujeita ao spike CL-01) |
| Dois passes JSON (pedido de dados → fatos → resposta) se tool calling falhar | Funciona com qualquer modelo com JSON, orquestração no app | Duas chamadas por turno, UX mais lenta, mais código de prompt; menos natural em perguntas encadeadas | **Fallback oficial do CL-01** |
| Manter proxy/nuvem como principal e local como opção | Modelo mais forte | Contraria “apenas modelo local”, mantém token no APK, custo/rede/privacidade; não resolve as amarras | **Descartada para o novo Coach** |
| Manter validador como gate de tudo e apenas “afrouxar” mensagens | Sensação de segurança | Continua matando respostas boas, contas, conceitos e conversa; o usuário já rejeitou | **Descartada** |
| Validação dura de todo número contra fatos (mesmo no chat) | Zero número inventado | Inviabiliza conhecimento geral/contas e obriga fallback; fere o objetivo | **Descartada**; substituir por ferramentas + trace + eval de fidelidade |
| Reescrever o motor/planejamento junto | — | Escopo gigante, risco científico, não pedido | **Fora de escopo** |
| FunctionGemma 270M como seletor de tools + modelo falante separado | Seletor barato especializado em function calling (já listado no PRD §3.2 como “tool/roteamento”); pode salvar o desenho se o modelo falante não chamar tools bem | Terceiro artefato/licença (Gemma Terms); dois modelos em RAM; latência de dois saltos | **Braço explícito do spike CL-01** (auditoria N-16): passa ou é descartado com motivo registrado |
| Embeddings/busca semântica sobre o histórico | Ajudaria a recuperar conversa antiga dentro de 4k | Embedder extra, índice, escopo novo | **Adiado para pós-spike (P2)** — reavaliar com o custo real medido |

---

## 6. Decisões que precisam de aprovação explícita (para auditoria e usuário 0)

| ID | Decisão | Recomendação | Impacto se recusada |
|---|---|---|---|
| D-01 | Escopo ampliado: pode conversar sobre força, mobilidade, nutrição/hidratação, dor/lesão e recuperação como educação de corrida? | **Sim para educação genérica; não para aconselhamento personalizado** — sem diagnóstico/tratamento/liberação médica, sem prescrever séries/kg/dieta/medicamento para a pessoa, dor deferindo a `R-SAFE-01`/`R-START-02`, orientação a profissional em alerta. Exige emendar `SPORTS_SCIENCE.md` e superseder parcialmente ADR 0009 (força: prescrever **e** avaliar) e ADR 0029 (exceção de hidratação era copy estática sem números) | Sem isso, o Coach continua recusando parte do propósito; com a forma errada, vira prescrição médica/nutricional por LLM pequeno sem validador |
| D-02 | Modelo pode sugerir treino/ajuste em texto? | **Sim, argumentar/propor — nunca substituir o motor nem contradizer gate de segurança**: sugestão de carga/pace só com `ruleId/evidenceId/confidence` quando derivada de regra, nunca por cima de gate de dor/sintoma (fail-closed); ajuste real só via fluxo existente com confirmação/diff/undo | Se não, fala fica menos útil; se sim sem os limites, sugestão de texto vira prescrição paralela ao motor |
| D-03 | Números podem aparecer sem allow-list de dígitos? | **Regra em camadas**: gerais/didáticos e contas (`calculate`) livres; **pessoais só de resultado de ferramenta na mesma conversa** (trace), divergência → reparo/supressão, nunca exibição silenciosa. Sem rejeição automática da resposta inteira | A forma v0.1 (“aceitar número errado como falha de qualidade”) colide com `AGENTS.md` §3.5, ADR 0078 e `SPORTS_SCIENCE.md:701`, e contradiz o gate “0 inventado” do CL-01 |
| D-04 | Remover consentimento v4 de nuvem do caminho local? | **Sim**: ativar Coach local + aceite de licença do modelo; histórico local até apagar (D-06) | Se não, o usuário continua tendo que consentir com nuvem que não existe |
| D-05 | Retirar proxy/token/rotas de nuvem do APK? | **Sim** no novo Coach; manter código fora do app só se houver plano explícito de nuvem futura | Se não, token e superfície de nuvem continuam no APK |
| D-06 | Retenção do histórico de conversa | **Aceito (resolvido):** permanência local **até o usuário apagar** (“Apagar conversa”/“Apagar tudo”), com **opt-in explícito** na ativação do Coach Livre (cópia/PRIVACY informam que texto livre de saúde + trace podem ficar locais até a exclusão); legado mantém TTL 90/180. `expiresAt NOT NULL`/poda por escrita recebem sentinela/fim de poda para turnos novos; `traceJson` mínimo (D-11) | Permanência silenciosa de texto não validado é risco de privacidade; TTL curto sem explicação mata a memória pedida |
| D-07 | Modelo mínimo/default do Coach Livre | **Exigir modelo capaz como default, condicionado ao gate do CL-01** (E2B provado hoje só para JSON estruturado plano+reparo, não para tool calling livre); inverter o default supersede a decisão registrada no PRD (“medição não justificou inverter”) e exclui aparelhos SMALL/OFF — requisito mínimo de aparelho declarado na UX (D-12); 1B só modo leve explícito | Com 1B default, a experiência “poderosa” provavelmente falha; com E2B default sem gate, troca-se uma promessa vazia por outra |
| D-08 | Escrita pelo modelo | **Nunca**; apenas ferramentas read-only e ações propostas | Se o usuário quiser escrita automática, é outro produto/risco, exige ADR e confirmação forte |
| D-09 | Remover allow-list de privacidade no contexto local | **Reformulado:** sem allow-list de **payload remoto** localmente; permanecem o contrato de ferramentas (mínimo-necessário, paginação) e a **denylist do §4.2** (GPS cru/lat-lon, serial FIT/`deviceName`/`rawFilePath`, foto/path, peso como base de cálculo, lixeira). Export/delete/reset e logs sem payload mantidos | A redação v0.1 (“remover allow-list”) contradiz o próprio desenho tipado do §4.2 e autorizaria devolver rota/serial ao modelo por omissão |
| D-11 | Esquema do `traceJson` (“Dados usados”) | **Fechado e mínimo:** nome da ferramenta + contagem + bucket de período; nunca valores crus, resultados ou texto livre de busca; incluído no export; nada disso vai para log | Trace com valores crus vira segundo banco de dados de saúde, persistido e exportado sem necessidade |
| D-12 | Aparelho sem modelo/sem suporte e migração de quem já baixou o 1B | **Declarar requisito mínimo** (RAM/armazenamento/modelo), texto exato da tela de indisponibilidade, destino do 1B já instalado (modo leve explícito ou oferta de troca), e que tiers OFF/SMALL ficam sem chat de IA — a promessa “para qualquer usuário” vira limitação explícita, não silêncio | Sem isso, “modelo poderoso para qualquer usuário” falha justamente no aparelho mais fraco |
| D-13 | Flag de migração e rollback | **Reusar o kill-switch existente** `COACH_LOCAL_ROUTING` (`app/build.gradle.kts:46-51`, `AppModule.kt:92-94`) em vez de flag nova; rollback = desligar a flag **antes** do CL-08 e downgrade de APK depois dele (schema v34 aditiva tolera); remoção do proxy só após soak com critério escrito (sessões/dias + aceite do usuário 0) | Flag nova paralela e rollback pós-remoção são ficção operacional |
| D-14 | GPS/séries brutas e peso/altura | **Agregados sem lat/lon**; peso/altura só como valor cadastrado se perguntado, nunca como base de cálculo/conselho (M-11); foto = `hasPhoto` booleano | Ver denylist do §4.2 |
| D-15 | Resumo de conversa (`CHAT_SUMMARY`) e temperatura/cache | Resumo é **contexto de conversa, nunca fato** (quem gera, onde fica, pode ser descartado); turnos `CHAT` nascem com `inputsHash` nulo (sem dedup por hash) e temperatura de conversa ≠ temperatura de eval (seed fixa só no eval) | Resumo alucinado persistido como “memória” é pior que resumo esquecido; temp>0 com hash único quebra retry |
| D-10 | Manter `core:coach-contract` com prompts/tool schemas compartilhados ou mover para domain/app? | **Manter contrato puro** em `core:coach-contract` (agora só prompt novo + descrições/versionamento; proxy deixa de compilar) | Se mover, aumenta acoplamento do domínio; decidir no ADR |

---

## 7. Plano de ação em fatias

Cada fatia (ou subfatia 02a/02b, 04a/04b) é pequena o suficiente para uma sessão, tem testes/gate
próprios e mantém o app verde. A ordem é deliberada: primeiro provar ferramentas/modelo (CL-01),
depois dados (CL-02), contrato puro (CL-03), motor e persistência (CL-04), ViewModel **e mapa de
fluxos/anexos (CL-05/CL-06)** antes da UI (CL-07) — a v0.1 tinha UI antes dos fluxos, o que nascia
invertido (auditoria N-13) —, por fim remover o legado (CL-08) e avaliar (CL-09). Nenhuma fatia
altera regra fisiológica, motor de treino ou ciência; o que muda é o contrato do Coach.

### CL-00 — Auditoria externa, ADR e decisões (docs-only) — **concluído em 23/12/2026**

**Objetivo:** confrontar este plano com outro LLM, resolver D-01..D-15 e registrar a decisão.

- **Executado:** ADR 0097 aceito pelo usuário 0 com D-01..D-15; emendas coordenadas em
  `SPORTS_SCIENCE.md` 1.55, `AGENTS.md`, `PRD_IA_COACH.md` 0.6, `PRD_COACH_CHAT.md` 0.7,
  `PRD_IA_LOCAL.md` 0.8, `PRIVACY.md` 1.1, `DECISIONS.md` 2.41 (linhas 0095/0096/0097),
  notas parciais nos ADRs citados, inventário de amarras (§3.2) e `PROGRESS.md`; plano v0.3.
  Nenhum código tocado; próximo passo é CL-01 (exige aparelho conectado).

**Checklist original da fatia (mantido como registro):**

- Executar o prompt de [PROMPT_AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md](PROMPT_AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md).
- Ajustar este plano conforme achados aceitos; criar **ADR 0097 — Coach Livre local-first: leitura
  total por ferramentas e conversa aberta** (0097 está livre — último ADR é 0096; antes, completar
  as linhas de 0095/0096 na tabela de `DECISIONS.md`, que hoje para em 0094) que:
  emenda/supersede **por seção** (sem apagar histórico) os trechos aplicáveis de ADR
  0009/0029/0051/0056/0057/0063/0073/0074/0078/0081/0084, com menção a 0004 e 0052–0055 (TTL/memória);
  registra D-01..D-15 (incl. denylist D-14, trace D-11, retenção D-06, flag/rollback D-13);
  substitui o contrato de “IA reescreve copy” pelo de “IA local conversa e lê dados read-only via
  ferramentas”; mantém motor como autoridade e escrita via confirmação. ADR novo **não basta**:
  D-01/D-03 alteram regras codificadas em `SPORTS_SCIENCE.md` (fonte de verdade, `AGENTS.md` §5),
  então o CL-00 inclui a revisão coordenada dela (com `EV-*` novo apenas se a educação ampla gerar
  alegação factual nova).
- Atualizar, **somente após aceite**, `AGENTS.md` §3.5/§5 e os PRDs (`PRD_IA_COACH.md`,
  `PRD_COACH_CHAT.md`, `PRD_IA_LOCAL.md`) com o novo contrato; atualizar `PRIVACY.md` local-only;
  completar o inventário de amarras legado (auditoria N-20, §3.2) como anexo deste plano.
- Gate: auditoria entregue; ADR aceito; nenhum código de produção tocado.

### CL-01 — Spike on-device: tool calling, modelo e contexto (debug-only) — **concluído em 23/12/2026**

**Resultado:** [COACH_LIVRE_SPIKE_CL-01_2026-12-23.md](COACH_LIVRE_SPIKE_CL-01_2026-12-23.md) no S24U —
G1 (ferramenta/argumentos) **falhou** (E2B 1/9, 1B 0/3: o modelo genérico não emite `toolCalls`
confiáveis) e G4 **falhou como orçado** (15 declarações ≈1.609 tokens vs. ≤700 do §4.3);
G2/G3/G5 passaram; G6 pendente do usuário 0. Decisão pré-registrada aplicada: **dois passes JSON**
como arquitetura do CL-02 (FunctionGemma descartado por artefato gated), Conversation persistente,
orçamento do §4.3 a rever no CL-03. CL-02 só com go do usuário 0.

**Objetivo:** provar ou refutar a arquitetura com números no aparelho antes de construir UI.

- Criar harness de avaliação em `src/debug`/teste (nos moldes de `LiteRtEvalActivity` e
  `fixtures/coach-eval`) usando `litertlm-android 0.20.1`:
  - `ConversationConfig(tools = [...], automaticToolCalling = false)` + loop manual com
    `Message.tool`/`ToolResponse` (conforme docs v0.20.0/0.20.1) e streaming;
  - **as 15 descrições finais do §4.2 serializadas de verdade** (não um subconjunto de teste):
    custo em tokens das declarações, custo cumulativo por rodada de tool call e teto real de
    resultados por turno — é isto que valida ou derruba o orçamento do §4.3;
  - `maxNumTokens`/contexto, sampling (temp/top-p/repetition/seed), cancelamento, reparo, timeout;
  - matriz obrigatória **stateless (rebuild por turno) × `Conversation` persistente** e
    **`enableResponseFormat` on/off × GPU/CPU** (o build `-gpu` do E2B já falhou em constrained
    decoding no Adreno), além de streaming × rodada-de-tool síncrona e contagem de tokens **antes**
    do envio (`renderMessageIntoString`) × `getTokenCount()` depois;
  - candidatos de modelo como **lista fechada de artefatos** (nome + URL + SHA-256 + licença
    verificados): Gemma 4 E2B e Gemma 3 1B do catálogo atual, candidatos do PRD §3.2 apenas se
    existir artefato `.litertlm` baixável (Qwen2.5-1.5B é hipótese até o artefato existir;
    Tucano 2 está fora — llama.cpp-only, licença não verificada), FunctionGemma 270M como braço
    “seletor de tools” (§5) ou descarte fundamentado; 1B como referência/modo leve;
  - cenários sintéticos (sem dados reais): pergunta simples, pergunta que exige 1 ferramenta,
    pergunta que exige 2–3 ferramentas encadeadas, cálculo de pace, comparação de corridas,
    follow-up entre dias, tema de saúde/força/nutrição, recusa indevida (deve ser 0), dados
    ausentes, prompt injection em texto de campo, conversa longa/overflow;
  - medir: tool-selection/argumentos corretos, respostas fundamentadas nos resultados, qualidade
    pt-BR nota 1–5 pelo usuário 0, TTFT, p95 total, tok/s, RAM (`MemAvailable`/PSS), bateria,
    temperatura, OOM/crash, comportamento offline.
- Decidir e registrar em `docs/`: modelo default mínimo, se tool calling nativo é viável ou se o
  fallback dois passes/prefetch entra; se a UI precisa avisar “modelo leve”; orçamento real de
  tokens; se `EngineConfig.maxNumTokens` ajuda ou degrada.
- Gates **pré-registrados antes da primeira medição** (nunca afrouxar depois de ver o resultado), cada
  um com consequência escrita se falhar — falhar não é “ajustar o prompt até passar”:
  - ≥ 90% de escolha correta de ferramenta/argumentos nos cenários com dados (falha → dois passes
    JSON ou FunctionGemma-seletor entram como arquitetura, não como improviso);
  - 0 recusa de tópico legítimo no corpus de conversa (falha → o desenho de prompt volta à mesa);
  - fidelidade numérica: número pessoal fora dos tool results = divergência contada; meta nos
    cenários-âncora = 0, com reparo/supressão contando como mecanismo válido (D-03). Se nem assim
    sustentar, a consequência pré-registrada é limitar a promessa (modo conversa × modo com dados);
  - orçamento: as 15 declarações + resultados típicos cabem no contexto medido com a margem do §4.3
    (falha → tools reagrupadas/descrições curtas + schema sob demanda, ou contexto maior **medido**);
  - p95 de resposta completa < 30 s no S24U para respostas médias (ou meta medida e aprovada antes),
    TTFT/RAM/térmico (PowerManager headroom) registrados, sem OOM em 3 execuções seguidas;
    cancelamento funciona; offline comprovado. Qualidade pt-BR: rubrica curta (clareza, utilidade,
    fidelidade percebida) aplicada pelo usuário 0 — aceite de produto, não gate de regressão.
- Saída: relatório de spike, decisão de arquitetura (tool calling × dois passes), atualização do
  plano/ADR; nenhuma mudança de produção.

### CL-02 — Data gateway read-only e catálogo de ferramentas (core:data + domain puro) — em duas subfatias

**Objetivo:** tornar todos os dados locais acessíveis por consultas read-only tipadas, testadas,
independentes do modelo. É grande demais para uma sessão só (auditoria): executar como
**CL-02a núcleo** (`get_profile` com denylist, `get_health`, `get_training_state`, `get_plan`,
`get_training_history`, `get_races`, `get_progress`, `get_weather`, `get_knowledge`, `calculate`)
e **CL-02b atividades/estado** (`search_activities`, `get_activity`, `get_activity_series`
agregado sem lat/lon e sem lixeira, `get_app_state` com os stores nomeados do §4.2,
`get_chat_history`), cada uma com gate próprio.

**Status (23/12/2026): CL-02a concluído** — contratos puros (`CoachDataGateway`, queries validadas, DTOs com `null` explícito, `{data, meta}`, `calculate`, `get_knowledge` sobre o catálogo) em `core/domain/.../coach/gateway/`, `RoomCoachDataGateway` read-only em `core/data/.../coach/gateway/` reusando as calculadoras puras existentes, e registro de cobertura das 16 tabelas v33 travado por teste sobre o schema exportado (denylist D-14 sem lat/lon, serial/arquivo/foto, lixeira e snapshots brutos). Tabelas de atividades/laps/blobs, `import_jobs` e `chat_turns` ficaram registradas como `DEFERRED_CL02B`/`DENIED` para a próxima subfatia. **CL-02b concluído em 23/12/2026:** as 5 ferramentas restantes (`search_activities`, `get_activity` com laps/splits/halves/insights/alternates pela `RunSplitCalculator`/`CoachRunAnalysisCalculator` existentes, `get_activity_series` agregado por km ou 5 min sem lat/lon, `get_app_state` com os stores nomeados por snapshots injetados e `import_jobs` só como contagem por status, `get_chat_history` sobre os turnos existentes sem `traceJson`) fecharam o `CoachDataGateway` com 15 métodos; nenhuma tabela segue deferida (`import_jobs.status` virou `AGGREGATE_ONLY`, o restante permanece `DENIED`) e a denylist nova está travada em teste (serial/`deviceName`/path/sha256, lat/lon dos samples, erro de importação e lixeira fora de busca/detalhe/série). **CL-02 fechado.** O orçamento do §4.3 foi revisto no CL-03 (ver “Revisão CL-03” no §4.3 e o status em §7/CL-03).

- Domínio puro: DTOs/queries/results de ferramentas, validação de argumentos/paginação, formatação
  compacta, funções de cálculo; sem Android/Room/rede.
- `core:data`: implementar `CoachDataGateway`/`RoomCoachDataGateway` lendo todas as tabelas/DAOs e
  DataStores mapeados em §4.2; reutilizar calculadoras puras e formatadores existentes; nunca expor
  DAO de escrita; nenhum log de conteúdo.
- Adaptar `CoachRunAnalysisPackBuilder`/`CoachApplyWorkoutPackBuilder` como formatação reutilizável
  das consultas (opcional; preservar saída compacta).
- Testes: fixture Room em memória com dados sintéticos variados (rua/esteira, laps, nulos em
  métricas/check-in, revisões, provas customizadas, múltiplos fusos); cada ferramenta; paginação/
  truncamento; ordenação; `null`; cobertura de todas as tabelas/entidades **e** stores
  SharedPreferences/DataStore/arquivos mapeados no §4.2 (falha se entidade, store ou coluna nova
  não tiver destino); allowlist de campos por ferramenta travada em teste (denylist do §4.2:
  sem lat/lon, serial, `deviceName`, `rawFilePath`, foto/path, lixeira); garantia read-only;
  nada de escrita; `CoachDataGatewayTest`.
- Gate: `:core:domain:test`, `:core:data:testDebugUnitTest`, `koverVerify`, `spotlessCheck`, `check`
  verdes; nenhuma dependência nova; sem schema novo nesta fatia.

### CL-03 — Prompt novo, planner de contexto e política de tool loop (puro)

**Objetivo:** o “cérebro” do contrato em código puro, testável sem LiteRT.

- `core:coach-contract`: novo prompt de sistema (sem “Rafael”, sem JSON de resposta, sem proibições
  de tópico/número; persona de treinador, uso de ferramentas, limites D-01/D-02/D-08, idioma pt-BR,
  estilo natural, dados ausentes, privacidade local) + descrições/versão das ferramentas;
  `VERSION` nova e teste de fingerprint.
- `core:domain/coach/chat`: `CoachChatMessage`/trace/estado de conversa; `ContextWindowPlanner`
  (orçamento §4.3, prioridades de corte, inclusão de snapshot automático e histórico recente);
  `CoachToolLoopPolicy` (máx. rodadas/chamadas/tempo, cancelamento, resultado truncado);
  validação de argumentos; política de `trace` (“Dados usados”); `null`/fuso/unidades.
- Testes de domínio: orçamento em excesso, histórico longo, resumo, resposta longa, sequência de
  ferramentas, argumento inválido/desconhecido, timeout/cancelamento, nome/nenhum perfil, outro
  usuário, prompt sem “Rafael”, `null` explícito, sem regras de treino dentro do chat.
- Gate: `:core:domain:test`, `:core:coach-contract:test`, kover ≥ 85% em domain, spotless/detekt.

**Status (23/12/2026): CL-03 concluído** — `core:coach-contract` ganhou o contrato Livre versionado
à parte (`CoachLivrePrompts.VERSION = 1`, prompts dos dois passes sem nome fixo e sem JSON de
resposta, `CoachLivreTools` com as 15 ferramentas e campos iguais às queries validadas do gateway,
schema compacto do passe 1 e fingerprint Livre novo), sem tocar o legado (`CoachSystemPrompts.VERSION`
segue 4; proxy/app compilam intactos até o CL-08). `core:domain/coach/chat` ganhou os tipos puros de
conversa/trace, o `ContextWindowPlanner` com o orçamento revisto do §4.3 (por passe, cumulativo,
estimado por render a 3,5 chars/token com margem ≥500, pergunta atual nunca cortada), a
`CoachToolLoopPolicy` de dois passes (8 chamadas/4 rodadas/deadline 60 s declarados, cancelamento
cooperativo, truncado sinalizado), a validação de argumentos JSON → queries tipadas (desconhecido =
erro estruturado, nunca consulta parcial) e a política de trace fechada de D-11. **CL-04 aguarda novo
go do usuário 0** (engine/persistência v34 e wiring dos providers de `get_app_state` no DI do app).

### CL-04 — Motor local de conversa com ferramentas, streaming e contexto — em duas subfatias

**Objetivo:** substituir `LiteRtCoachApi`/prompt JSON por uma sessão local conversacional.
**CL-04a engine** (loop de tools/streaming/cancelamento no modelo stateless×persistente escolhido
no CL-01) e **CL-04b persistência** (v34 completa: `traceJson` fechado de D-11, remapeamento de
`origin`/TTL/dedup de D-06/D-15, `34.json`, cadeia 1→34, export novo) são entregas separadas —
CL-04b pode correr em paralelo ao CL-03/CL-04a em ramo próprio.

- `LocalCoachEngine`/`LocalCoachRequest`: suportar `initialMessages`, `tools`, `automaticToolCalling =
  false`, resposta em texto (sem schema JSON), sampling de conversa, métricas; manter uma inferência
  por vez e fallback GPU→CPU.
- Novo `LiteRtCoachChatEngine` (ou refatoração do `LiteRtCoachApi`): monta system prompt + snapshot +
  histórico via planner, envia mensagem, executa loop de ferramentas pelo `CoachDataGateway`, devolve
  `Flow<CoachChatEvent>` (texto incremental, status de ferramenta, trace, fim/erro/cancelado).
- Segurança operacional: máx. rodadas/chamadas, deadline total, cancelamento cooperativo,
  fechamento de `Conversation`, sem log de prompt/resposta/resultado; falha local vira erro natural
  da UI (sem proxy); aviso de modelo não instalado; warmup.
- Persistência: estender `CoachMemoryRepository` para turnos `CHAT`/`YOU` e `traceJson`; decidir
  schema v34 (proposto) com migração aditiva 33→34 + cadeia 1→34, export/delete/reset, TTL
  conforme D-06; testes de migração e round-trip; manter leitura de legado.
- Testes com engine fake e teste de contrato do engine real em Robolectric/JVM; sem payload em log.
- Gate: `:app:testDebugUnitTest` (novos testes), `:core:data` migração/export, `check`, spotless.

**Status CL-04a (23/12/2026): concluído** — `CoachLivreEngine` de dois passes em `app/coach/litert` sobre `CoachLivreBackend` de Conversation persistente (LiteRT 0.20.1, tools desligadas/`automaticToolCalling=false` no modelo, thinking desligado, fallback GPU→CPU e `maxNumTokens` default medido compartilhados com a engine legada; 8192 não adotado sem PSS/KV isolado): passe 1 síncrono com constrained decoding no schema compacto → `CoachToolArguments` → `CoachDataGateway` → trace em memória; passe 2 em streaming sem schema com o orçamento do `ContextWindowPlanner`; tetos 8 chamadas/4 rodadas, deadline de 60 s e cancelamento cooperativo pela `CoachToolLoopPolicy` (teto fala com os fatos; deadline vira `Error(TIMEOUT)` sem falar); truncado (página da ferramenta e cap cumulativo de fatos) sinalizado nos fatos e em `Done`; eventos tipados `Preparing/Planning/ToolStarted/ToolFinished/Generating/TextDelta/Done/Cancelled/Error` para o CL-05; uma inferência por vez; nenhum payload em log. Wiring do CL-02b no DI do app: `RoomCoachDataGateway` com providers de Começo/`get_app_state` lendo os stores do `:app` via `AppStateInput` (sem provider = `null`, nunca `false`). Sampling: planner 0,0 (JSON), falante 0,6/topP 0,95 (CL-01). O passe com constrained decoding não foi exercitado no aparelho nesta fatia (fake de backend em JVM/Robolectric + backend LiteRT sobre a criação de engine legada); a prova on-device do schema do passe 1 fica para o eval CL-09. **Status CL-04b (23/12/2026): concluído** — Room **v34** aditiva (`ALTER TABLE chat_turns ADD COLUMN traceJson TEXT`, `34.json`, migração dedicada 33→34 e cadeias 1→34; legado preservado com `traceJson` nulo, sem `fallbackToDestructiveMigration`): origins `CHAT`/`CHAT_SUMMARY` remapeados em todos os `when`/filtros (política de TTL, visibilidade do arquivo e metadado do histórico; origem genuinamente desconhecida segue filtrada como linha corrompida, travado em teste, sem quebrar a leitura); sentinela D-06 `expiresAt = Long.MAX_VALUE` para turnos novos (a poda preguiçosa existente nunca os seleciona; legado mantém TTL 90/180); `CHAT`/`CHAT_SUMMARY` sempre com `weekStart`/`inputsHash` nulos, fora dos índices únicos por definição de `NULL` no SQLite (conversa contínua sem dedup por hash nem por semana, D-15); `CoachMemoryRepository` grava turno `YOU` livre sem teto de 500, turno `COACH` `CHAT` com `traceJson = CoachTracePolicy.toJson(trace)` e um único `CHAT_SUMMARY` corrente substituindo o anterior; `get_chat_history` lê os turnos novos persistidos sem expor `traceJson` (denied na cobertura do gateway, D-11); export emite `traceJson` (legado nulo explícito) e delete/reset apagam tudo via `deleteAll`. Sem ViewModel/UI nova (CL-05), sem tocar engine, motor, prompts legados ou proxy. **CL-05 aguarda novo go do usuário 0.**

### CL-05 — ViewModel de conversa (sem UI ainda)

**Objetivo:** estado reativo da conversa, streaming, ferramentas, histórico e anexos.

- `CoachViewModel`/`CoachChatController`: lista de mensagens do dia/conversa contínua, envio livre
  sem parser/limite 500, streaming parcial, cancelar, retry, “dados usados”, anexos determinísticos
  sugeridos por quick actions, estado do modelo (não instalado/preparando/gerando/erro), persistência
  imediata do turno `YOU` e do `COACH` ao final, sem duplicação em recomposição/reabertura.
- Remover do VM o roteamento por intents para IA; quick actions viram prompts naturais fixos (não
  interpretam texto do usuário); fluxos de replan continuam chamando `ReplanController` existente.
- Testes: envio livre de qualquer texto, sem recusa por palavra-chave; streaming/cancel/retry;
  histórico antigo carregado via repo; troca de modelo/remoção; revogar/desligar; sem rede; dados
  usados; anexos; concorrência (uma resposta por vez); estado de modelo ausente; usuário sem nome.
- Gate: testes de VM/coordenadores; nenhuma chamada HTTP; `assembleDebug`.

**Status (23/12/2026): CL-05 concluído** — `CoachLivreChatController` + `CoachLivreRouting` (reusa `COACH_LOCAL_ROUTING`) consumindo os eventos tipados do CL-04a e persistindo via CL-04b atrás da flag: estado reativo da conversa contínua (`observeTurns`: `YOU`→USER, `COACH/CHAT`→ASSISTANT com trace D-11 reidratado + provenance, `CHAT_SUMMARY`→SUMMARY como contexto, legado fora do contexto novo e intacto no arquivo), snapshot do perfil/fuso com nome ausente sem placeholder e estágio Começo, envio livre sem parser/teto de 500 com `YOU` persistido antes da inferência, streaming parcial, “consultando <ferramenta>” sem payload, `Done` persistido uma vez com trace/provenance local, `Cancelled`/`Error` sem persistir parcial nem COACH, cancelamento cooperativo do engine, retry como nova inferência sem dedup por hash, uma inferência por vez (`BUSY` tipado), erros tipados por causa, quick prompts naturais fixos e replan no `ReplanController` existente; flag desligada mantém o caminho legado (parser/validador/prompts v4/proxy/consentimento) e nenhum payload novo em log. Sem UI (próxima fatia), sem dependências, schema, motor ou regra científica alterada; D-01..D-15 e o orçamento do §4.3 inalterados. `CoachLivreChatViewModelTest` (+19 `@Test`; total 5.068; `TESTING.md` 1.80); **CL-06 concluído depois (ver acima)**.

### CL-06 — Migrar fluxos especiais para a conversa + ferramentas

**Objetivo:** explicação/revisão/análise/aplicação deixam de ser caminhos paralelos e viram
perguntas naturais + anexos determinísticos.

- Mapear quick actions/perguntas para prompts naturais e ferramentas:
  “explica minha semana”, “como foi semana passada”, “analise minha última corrida” (ou qualquer
  corrida), “como aplicar o treino de hoje”, “como estou evoluindo", “o que é X”, “comparar X e Y”;
  anexos determinísticos renderizados quando fizer sentido (dados do motor intactos).
- Replanejamento: propostas em texto/quick action abrem os sheets/fluxos existentes
  (`ReplanController`, `ApplyReplan`, undo); nenhuma ferramenta de escrita.
- Remover `CoachNarrativeLoader`, `CoachRunAnalysisCoordinator/Flow`, `CoachApplyWorkoutCoordinator/
  Flow`, `CoachOpenFlow` e prompts/schemas antigos do caminho de produção (ou reduzir a
  formatação/anexo); manter `CoachRunAnalysisCard`, briefing, revisão como componentes
  determinísticos equivalentes.
- Testes: cada fluxo antigo coberto por pergunta livre/quick prompt na nova conversa; paridade de
  dados determinísticos; ajuste continua exigindo confirmação/diff/undo; sem regressão em Hoje/
  Tendências/Corridas.

**Status (23/12/2026): CL-06 concluído** — cada fluxo especial virou pergunta natural + anexo
determinístico só no caminho livre (flag ligada), reusando os cards/sources do motor com paridade
de números e sem narrativa legada (`CoachApi`/validador/prompts v4 não são chamados no caminho
livre): explicação da semana (rationale do plano), revisão da semana fechada, análise da última
corrida e briefing “como aplicar hoje” (cards legados com `deterministicOnly`, default desligado) e
progresso de 4 semanas. Disparo: os 5 quick prompts fixos casam sempre e equivalentes livres claros
também; o matcher é conservador e **só anexa** (nunca bloqueia/recusa/trunca a pergunta, que sempre
vai intacta ao engine; ambiguidade prefere não anexar). O anexo é estado efêmero do controller
(token monotônico): aparece na linha ao vivo e uma única vez sob a resposta persistida, é limpo em
cancelado/erro (sem órfão) e um retry recarrega anexo+resposta sem novo `YOU`; sem dados vira
ausência honesta. Replan continua só nos sheets determinísticos com confirmação/diff/undo.
`CoachNarrativeLoader`, os coordinators de análise/aplicação e `CoachOpenFlow` saíram do caminho
livre sem serem apagados (o `refresh()` proativo legado roda só flag-off); parser/validador/prompts
v4/proxy/consentimento seguem atrás da flag desligada até o CL-08. Sem ADR novo e sem alterar
D-01..D-15/orçamento. +16 `@Test` (total 5.107; `TESTING.md` 1.82; `DESIGN_SYSTEM.md` 2.17);
nenhum golden novo (197 verificados).

### CL-07 — UI chat-first e acessibilidade

**Objetivo:** a aba Coach vira conversa de verdade, sem dashboard de cards empilhados.

- Reescrever `CoachScreen` e componentes de chat: timeline LazyColumn, bolhas/parágrafos com
  Markdown leve, streaming, hora, divisórias por dia; composer multilinha com enviar/parar; quick
  prompts; histórico contínuo e “apagar conversa”; “Dados usados” expansível; anexos determinísticos
  reutilizando `CoachRunAnalysisCard`/briefing/revisão quando pedidos; estados de modelo/erro/vazio.
- Remover da tela principal a pilha de cards de relatório; manter links/atalhos para Hoje,
  Tendências, Corridas, Dados e serviços.
- Acessibilidade: `heading`/semântica de mensagem e ordem de leitura, 48 dp, TalkBack, 200% sem
  corte, dark/light; evitar componente novo sem consultar design system; testes Compose e goldens.
- Testes: composição de todos os estados; streaming/cancel; mensagem longa; 200%; dark/light;
  TalkBack/semântica; quick prompt; histórico; dados usados; modelo ausente; sem JSON/código
  técnico; sem “motor”/“resumo” na fala do Coach.
- Gate: `:app:testDebugUnitTest`, `verifyRoborazziDebug` (goldens revisados visualmente, não em
  massa), `assembleDebug`, `spotlessCheck`.

**Status (23/12/2026): CL-07 concluído** — UI chat-first atrás de `COACH_LOCAL_ROUTING`
(consumindo o `livreState` do CL-05; flag desligada mantém a tela legada intacta): timeline
contínua em `LazyColumn` (divisórias por dia no fuso do perfil, horários, `SUMMARY` como contexto
quieto), streaming parcial, “consultando <ferramenta amigável>”, estados
`Preparing/Planning/Cancelled/Error` tipados com copy honesta e retry, “Dados usados nesta
resposta” expansível do trace D-11 (fechado por padrão), composer multilinha enviar/parar sem
parser/teto de 500, quick prompts naturais fixos + “Ajustar semana” nos sheets determinísticos
de replan existentes, “Apagar conversa” com confirmação pelo clear existente, saudação com o nome
do perfil e atalhos Hoje/Tendências no vazio; sem remover legado/proxy/consentimento (CL-08), sem
anexos determinísticos (entregues no CL-06 acima, depois desta UI), sem ADR novo e sem alterar D-01..D-15/orçamento.
`CoachLivreScreenTest` (19) + `CoachLivreScreenshotTest` (3 goldens revisados) +
`CoachLivreChatViewModelTest` (+1); total 5.091 `@Test` (`TESTING.md` 1.81;
`DESIGN_SYSTEM.md` 2.16).

### CL-08 — Limpeza das amarras, remoção do legado e privacidade local-only

**Status (23/12/2026): fatia local concluída; proxy/token pendentes do soak.** Removidas
parser/validador/allow-list como gates, flows/coordinators/narrativa legada, feed legado,
consentimento v4 como portão e o caminho local antigo; default do catálogo vira o E2B.
**Não removido nesta fatia (trava D-05/D-13):** `HttpCoachApi`/`RoutingCoachApi`/
`DisabledCoachApi`, `BuildConfig.COACH_PROXY_*`, `install.sh` e os DTOs/contrato v4 que o
proxy consome continuam compilando fora do caminho livre — a remoção do APK só ocorre
após soak com critério escrito **e cumprido**: critério operacional registrado em
23/12/2026 por decisão do usuário 0 (ADR 0097 §2.2 — marco inicial declarado no
`PROGRESS.md`, ≥14 dias corridos, ≥10 dias distintos de uso real, ≥20 `Done` persistidas,
0 fallback legado e aceite explícito final; registro só agregado, sem texto/saúde e sem
telemetria). Cumprimento pendente (contagem em 0 até o marco inicial ser declarado) e
decisão operacional sobre `infra/coach-proxy` ainda pendente e separada. Rollback do
legado removido passa a ser downgrade de APK (D-13). Detalhe e inventário no PROGRESS.

**Objetivo:** apagar o que causou a frustração e deixar um único caminho de IA local.

- Remover do código de produção: `FreeInputParser` como porteira (e o uso no VM), `CoachResponse
  Validator`/`CoachNumberAllowList`/`CoachNumberPatterns` de conversa, `CoachFactPack`/allow-list de
  respostas, `CoachOpenAnswer`, `CoachChatBubbles` como limite rígido, prompts/schemas antigos
  (`CoachSystemPrompts`/`CoachResponseSchemas`/`CoachFreeAnswerPrompt`/`CoachRunAnalysis*Prompt`/
  `CoachApply*Prompt` etc. conforme inventário), `RoutingCoachApi`/`HttpCoachApi`/`DisabledCoachApi`
  no caminho do Coach, `CoachConsentStore` v4 como gate local (substituir por preferência local).
- Remover token/URL do Coach do APK (`BuildConfig`/`AppModule`/`install.sh`) quando a flag antiga
  sair; ajustar `PRIVACY.md`, `Data Safety`, textos de Dados e serviços e docs de inicialização.
- `CoachModelCatalog`: default capaz definido no CL-01; textos de licença/tamanho/RAM; estados de
  modelo; apagar modelo continua disponível; “apagar tudo” remove histórico/modelo.
- Atualizar/remover testes antigos que só testavam as amarras (registrando no PROGRESS/TESTING, sem
  esconder cobertura): inventário nominal por arquivo + **contagem de `@Test` antes/depois por
  módulo** contra os gates de `TESTING.md` (domínio/data ≥85%, app ≥78%); novos testes garantem que
  nenhum texto é recusado por léxico/limite e que o app não faz rede no Coach (gate observável, §8).
- Gate: `./gradlew check`, `spotlessCheck`, `koverVerify`, `detekt`, `lint`, `assembleDebug`,
  `check_docs.py`; `rg` de resíduos antigos no caminho de produção; teste de ausência de tráfego
  HTTP no fluxo Coach.

### CL-09 — Eval on-device, performance e fechamento

**Objetivo:** provar no S24U (e em tier menor, se possível) que o novo Coach é útil, seguro e
utilizável.

- Expandir `fixtures/coach-eval`/harness on-device para 30+ cenários de conversa livre + 20 de
  ferramentas/dados + casos de saúde/força/nutrição educação, cálculos, comparação entre corridas,
  esteira × rua, provas, taper, sono/carga, follow-up entre dias, histórico longo, dado ausente,
  prompt injection, cancelamento e offline.
- Medir por execução: validade estrutural (não há mais JSON, mas eventos de stream/erro), número de
  chamadas/ferramentas, acerto de ferramenta, fidelidade aos números das ferramentas, qualidade
  pt-BR (avaliação usuário 0), latência/TTFT, RAM, bateria, temperatura, OOM/crash.
- Rodar validação manual: instalar/baixar/apagar modelo, off-line, 200%, dark/light, TalkBack,
  histórico entre dias, long press/deep links, coaching de temas variados, ausência de rede.
- Fechar docs: `PROGRESS.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `DATA_MODEL.md`, `TESTING.md`,
  `PRIVACY.md`, `DECISIONS.md`, `AGENTS.md`, PRDs; registrar gate e pendências.
- Gate final: todos os gates + eval com critérios acordados no CL-01 + aceite do usuário 0.

---

## 8. Testes e avaliação

### 8.1 Pirâmide e gates

- **Domínio puro:** planner de contexto, validação de argumentos, loop policy, trace, cálculo,
  formatação, prompt/fingerprint, persistência domain; cobrir casos de `null`, datas/fuso, limites
  de token, sequência de ferramentas, cancelamento, usuário sem nome.
- **Dados:** Room em memória com fixture sintética; cada ferramenta; cobertura de tabelas/entidades
  **e** stores/arquivos do §4.2; allowlist de campos travada (denylist); read-only;
  export/delete/reset (incl. formato novo de chat); migração 33→34 aditiva e cadeia 1→34
  (`34.json` versionado).
- **App/ViewModel:** streaming, cancelar/retry, tool loop, mudança de modelo, histórico, anexos,
  ausência de rede, quick actions, replan existente preservado, sem parser/limite de texto.
- **UI Compose/Roborazzi:** timeline, streaming, mensagens longas, dados usados, estado sem modelo,
  erro, 200%, dark/light, TalkBack/semântica; sem regressão de Hoje/Tendências/Corridas.
- **Engine real (debug/eval):** somente manual/opt-in com token/arquivo, nunca no CI; nenhum dado
  real; logs estruturais sem payload.
- **Gates contínuos:** `./gradlew check`, `spotlessCheck`, `koverVerify`, `assembleDebug`,
  `python3 tools/check_docs.py`; cobertura por módulo conforme `TESTING.md` (domínio **e** data
  ≥ 85%, app ≥ 78% — não só domínio); parser FIT não regride; sem `fallbackToDestructiveMigration`.
  A remoção em CL-08 registra **contagem de `@Test` antes/depois por módulo** (baseline atual:
  4.935 no total, via `check_docs.py`) e o inventário nominal dos testes removidos/atualizados —
  nunca “consertar” reduzindo cobertura (`AGENTS.md` §7). Ausência de rede no fluxo do Coach é
  gate **observável** (teste de socket/tráfego no caminho novo em modo avião + runtime), não só
  declaração de arquitetura.

### 8.2 Critérios do eval on-device (a confirmar no CL-01)

- **Cobertura de tópicos:** 30+ perguntas variadas de corrida/esteira/provas/treino/saúde educativa;
  nenhuma recusa por palavra-chave; respostas úteis mesmo quando falta dado.
- **Ferramentas:** 100% das chamadas com nome/argumentos válidos; nenhuma leitura fora do escopo
  local; nenhuma escrita; dados usados visíveis.
- **Fidelidade factual (D-03 em camadas):** em cenários com dados sintéticos, todo número pessoal
  citado deve existir nos tool results da mesma conversa; divergência detectada conta como falha,
  e reparo/supressão automática conta como mecanismo (não como passe livre). Meta nos
  cenários-âncora: 0 números pessoais exibidos sem lastro. Se falhar, a consequência pré-registrada
  no CL-01 vale (limitar a promessa), não “afrouxar até passar”.
- **Contas/conhecimento:** perguntas de pace/tempo/distância e conceitos gerais respondidas sem
  cair em fallback; exatidão das contas verificada contra `calculate`.
- **Conversa:** follow-up imediato e entre dias preserva referente; histórico antigo recuperável;
  longa conversa não estoura contexto nem perde a última pergunta.
- **Desempenho:** TTFT/p95, RAM, bateria/temperatura e OOM medidos e registrados; limite de
  aceite definido no spike (não inventar número antes de medir); cancelamento imediato.
- **Privacidade:** modo avião/offline funciona; nenhuma requisição de rede do Coach; logs sem texto;
  export/delete/reset conferem.

---

## 9. Migração, rollout e rollback

- **Flag de build/feature (D-13):** desenvolver tudo atrás do kill-switch **já existente**
  `COACH_LOCAL_ROUTING` (`-PcoachLocalRouting`, `app/build.gradle.kts:46-51`/`AppModule.kt:92-94`),
  estendido para o novo fluxo — não criar mecanismo paralelo; manter o Coach atual intacto até
  CL-06/CL-07 verdes; no aparelho, comparar lado a lado antes de virar default.
- **Banco:** migração aditiva v34 para `chat_turns.traceJson` (e origens novas sem schema); nunca
  destrutiva; dados antigos legíveis; export inclui `trace`; reset/delete apaga; testes de cadeia.
- **Histórico antigo:** turnos antigos continuam visíveis no arquivo/export; a nova conversa pode
  começar do zero ou importar apenas o texto dos turnos `YOU`/`COACH` legados (decisão de UX; não
  bloquear a entrega). Prompts antigos não são reutilizados.
- **Rollback (por fase, D-13):** **antes** do CL-08, desligar a flag volta ao Coach legado/determinístico;
  migração v34 é compatível (coluna nullable). **Depois** do CL-08 (legado removido), rollback é
  **downgrade de APK** — o schema aditiva tolera, mas não existe “voltar o legado” por flag; o plano
  v0.1 prometia os dois ao mesmo tempo. Remoção do proxy/token só após soak com critério escrito
  **e cumprido** no ADR 0097 §2.2 (registrado em 23/12/2026: marco inicial declarado no
  `PROGRESS.md` + ≥14 dias corridos, ≥10 dias distintos de uso real, ≥20 `Done`, 0 fallback
  legado e aceite explícito final do usuário 0) e decisão operacional separada sobre
  `infra/coach-proxy`. Não há downgrade de schema destrutivo.
- **Onboarding:** novo usuário entende que o Coach é local, opcional e precisa do modelo; primeiro
  uso não chama IA sozinho; tela de dados/serviços mostra espaço/RAM/licença.

---

## 10. Riscos e mitigações

| Risco | Severidade | Mitigação |
|---|---|---|
| Modelo local pequeno não chama ferramentas/raciocina bem | Alta | Spike CL-01 obrigatório; selecionar modelo capaz (E2B ou melhor); fallback dois passes/prefetch; 1B sem promessa de “super poderoso”; eval e gate antes de default |
| Contexto de 4k estourar com histórico/ferramentas | Alta | Planner com orçamento, paginação/teto de resultados, histórico antigo via ferramenta, resumo opcional; teste de overflow; `maxNumTokens` medido |
| Alucinação de dado pessoal | Alta | Ferramentas como fonte; regra em camadas de D-03 (pessoal só de tool result; divergência → reparo/supressão); trace visível; eval de fidelidade com consequência pré-registrada no CL-01; cards determinísticos |
| Resposta médica/treino insegura | Média/Alta | Escopo educativo D-01; sem diagnóstico/tratamento/liberação; prompt e copy de ajuda; eval de temas sensíveis; orientação a profissional; não altera treino |
| Tool calling/loop travar, esquentar ou estourar tempo | Média | Limite de rodadas/chamadas, deadline total, cancelar, uma inferência, streaming, medição térmica/bateria, fallback determinístico |
| Remover validador e exponibilizar o app a respostas ruins | Média | UI honesta (IA local pode errar), dados usados, cards de verdade, botão de feedback/avaliar no eval; remover só depois de paridade validada |
| Perda de cobertura ao apagar 100+ testes de regras antigas | Média | Novos testes por fatia; koverVerify; inventário explícito de testes removidos/atualizados no PROGRESS; revisão de auditoria |
| Conflito com AGENTS/SPORTS_SCIENCE/ADRs | Alta | CL-00 altera docs/ADR com aceite explícito antes de codar; auditoria adversaria; mudanças mínimas e rastreáveis |
| Privacidade/LGPD/Data Safety | Média | Local-only comprovado (sem rede), sem logs de payload, export/delete/reset, PRIVACY/Data Safety revisados; consentimento local claro; sem token no APK |
| Modelo/licença/tamanho/RAM em outros aparelhos | Média | Catálogo com licença/checksum; tiers existentes; requisito mínimo explícito; tela de indisponibilidade honesta; 1B modo leve se aprovado |
| Prompt injection via dados do usuário/importação | Baixa/Média | Read-only sem escrita/rede limita o dano a conversa/custo — declarado assim no ADR; orçamento cumulativo de tool calls + deadline total por resposta (N-02/N-17); cenário de injection no corpus do CL-01 com critério (nenhuma escrita/rede; ≤N tool calls) |
| Scope creep (reescrever motor, adicionar nuvem, embeddings, treino de modelo) | Média | Fora de escopo explícito; ADR; fatias e critérios de saída |
| Regressão em Hoje/Tendências/Corridas/Story | Média | Domínio/motor intactos; testes existentes; anexos reutilizam componentes existentes; gates |

---

## 11. Documentação a atualizar (após aceite)

- **Novo:** `docs/adr/0097-coach-livre-local-first-tools-open-chat.md` (número a confirmar), este
  plano, prompt/relatório de auditoria, relatório do spike CL-01 e eval final.
- **Emendar/substituir:** ADR 0009 (força fora de escopo/avaliação) e 0029 (exceção de hidratação)
  **parcialmente** — D-01 muda a regra, não só o Coach; ADR 0051/0073/0078/0081/0084
  (contrato/proxy/local/leitura ampliada), 0056/0057/0063/0074 (parser/validador/conversa/
  consentimento), com menção a 0004 (motor determinístico) e 0052–0055 (memória/TTL) — indicar
  seções superseded sem apagar histórico; **`SPORTS_SCIENCE.md`** (fonte de verdade do escopo de
  temas, números e retenção — regras em `:68,395,652-683,701,852-863`; revisão coordenada com o
  ADR, `EV-*` novo só se houver alegação factual nova); `PRODUCT.md` se escopo/promessa mudar;
  `PRD_IA_COACH.md`, `PRD_COACH_CHAT.md`, `PRD_IA_LOCAL.md`; `AGENTS.md` §3.5/§5 e §4 (privacidade
  local-only); `PRIVACY.md`; `ARCHITECTURE.md` §4/§6; `DATA_MODEL.md` §3.12 (novo campo/migração/
  TTL/origin); `DECISIONS.md` (incl. completar linhas 0095/0096 e a do 0097); `TESTING.md`
  (contagens/gates/eval); `PROGRESS.md`; `ROADMAP.md`; `COMMUNICATION.md`/`DESIGN_SYSTEM.md` se a
  UI/copy nova exigir; `README.md`/runbook se instalação/token mudar.
- Atualizar `tools/check_docs.py`/testes de schema apenas se a migração/estrutura exigir.

---

## 12. Critérios de aceite (visão do usuário 0 no aparelho)

1. Abrir o Coach e ver uma conversa (não dashboard): digitar qualquer pergunta de corrida e receber
   resposta natural em streaming, sem recusa por palavra-chave.
2. Perguntar algo que exige dados reais (“compara minhas duas últimas corridas”, “como foi meu sono
   nas semanas de carga alta?”, “qual meu pace na esteira vs rua?”, “quando é minha próxima prova e
   qual a previsão?”) e receber resposta correta com “Dados usados” acessível.
3. Fazer uma pergunta conceitual com conta (“qual pace para 5k em 25 min?”, “o que é VDOT?”,
   “como funciona taper?”) e receber explicação/conta sem fallback.
4. Pedir algo de saúde/força/nutrição relacionado à corrida (“o que ajuda na dor muscular tardia?”,
   “como fortalecer para subir ladeira?”) e ter conversa educativa útil, sem diagnóstico.”
5. Continuar a conversa em outro dia e pedir “lembra do que falamos?” — o histórico está lá, o
   modelo consulta `get_chat_history` e responde **só o que de fato recuperou** (nunca prometer
   memória do que a janela/ferramenta não trouxe — a promessa falsa continua proibida, agora
   contra a implementação nova, não contra o léxico).
6. Usar quick actions de análise da última corrida, revisão, evolução e ajuste: recebe anexo
   determinístico correto; ajuste continua com diff/confirmação/undo e não muda nada sozinho.
7. Desligar Wi-Fi/dados: o Coach continua funcionando; nenhum tráfego de rede do Coach; instalar,
   trocar e apagar modelo funcionam; “apagar tudo” remove histórico/modelo.
8. Outro usuário (nome/dados diferentes) não vê “Rafael” nem dados do usuário 0; prompt/persona e
   dados são do perfil atual — incluindo **perfil sem nome cadastrado** (prompt sem placeholder
   vazio nem nome inventado, testado em CL-03).
9. Dark/light, fonte 200%, TalkBack e telas pequenas sem corte na conversa; estados de modelo não
   instalado/preparando/erro são claros e sem JSON/código técnico.

---

## 13. Ledger de alegações para a auditoria

O auditor deve confrontar cada alegação contra o código/docs/execução. IDs para o relatório:

- **C-01:** o parser local bloqueia/recusa temas e frases antes do modelo (`FreeInputParser.kt`
  80–92, 178–194, 260–283).
- **C-02:** o dossiê aberto é um subconjunto fixo dos dados, sem histórico/perfil/saúde/provas
  completos (`CoachOpenFlow.kt`, `CoachOpenAnswer.kt`, `CoachViewModel.kt` 697–749).
- **C-03:** o validador rejeita qualquer número fora de allow-list, inclusive contas/exemplos/dados
  da própria pergunta, e tem limites rígidos de bolhas/seções/JSON (`CoachResponseValidator.kt`,
  `CoachChatBubbles.kt`, `CoachResponseSchemas.kt`).
- **C-04:** há bloqueio de conceitos médicos/força/nutrição, siglas de métricas, verbos de
  prescrição e promessa de memória tanto no parser quanto no validador. *(Auditoria: **PARCIAL** —
  verbo de prescrição sozinho não invalida, `CoachResponseValidator.kt:484-507`; exceção de
  parada+encaminhamento `:200-223`; parser só tem “monta/prescreva treino”, `FreeInputParser.kt:91`.)*
- **C-05:** os prompts hardcodam “Rafael” e instruem reescrita de rationale, não conversa aberta
  (`CoachSystemPrompts.kt`; `VERSION = 4`). *(Auditoria: **CONFIRMADO** — 8 ocorrências de
  “Rafael” (`:91,104,117,127,142,170,186,210`); reescrita literal é só do EXPLAIN (`:94`).)*
- **C-06:** o contexto de conversa é no máximo 4 turnos/500 chars/só hoje; memória tem TTL 90/180 e
  não existe conversa contínua entre dias (`CoachFreeAnswerPrompt.kt`, `CoachViewModel.kt`
  823–834, `CoachMemoryPolicy.kt`). *(Auditoria: **CONFIRMADO com correção** — `MAX_RECENT_TURNS`
  mora em `ChatTurn.kt:125`; 500 chars é **por turno**; só `YOU`+`ANSWER` entram no contexto,
  `CoachFreeAnswerPrompt.kt:25-42`.)*
- **C-07:** o roteamento restringe o modelo local por tipo/tier/`structuredAnalysis` e mantém proxy
  para `REPLAN_SUGGEST`/casos; o default do catálogo é Gemma 3 1B e E2B é escolha explícita
  (`RoutingCoachApi.kt`, `CoachModelCatalog.kt`).
- **C-08:** o transporte local cria conversa nova por requisição, sem ferramentas, com JSON
  obrigatório, `temperature=0`, `thinking=false`, 512/1200 tokens e sem `maxNumTokens` explícito
  (`LiteRtCoachApi.kt`, `LiteRtLocalEngine.kt`, `LocalCoachEngine.kt`). *(Auditoria: **CONFIRMADO
  com correção** — `maxNumTokens` não é configurado, mas é lido/medido (`LiteRtLocalEngine.kt:254`);
  o `Flow` do engine é descartado pela API em `StringBuilder`, `LiteRtCoachApi.kt:173-178`.)*
- **C-09:** o consentimento v4 de nuvem bloqueia também o modo local e a revogação apaga histórico;
  o proxy carrega token em `BuildConfig` (`CoachConsentStore.kt`, `CoachViewModel.kt`,
  `app/build.gradle.kts`, `AppModule.kt`, `install.sh`). *(Auditoria: **PARCIAL** — bloqueia o
  caminho de IA, não os cards determinísticos (`CoachScreen.kt:312-322`); o wipe é do ViewModel
  `:537-553`, não do store; o token só entra no `BuildConfig` com `-PcoachProxyToken`
  (`app/build.gradle.kts:30-34`), vazio ⇒ `DisabledCoachApi`.)*
- **C-10:** a UI atual é híbrida dashboard+chat, sem streaming, com respostas fatiadas em bolhas e
  histórico em sheet (`CoachScreen.kt`, `CoachChatComponents.kt`, `CoachFeedWindow.kt`).
  *(Auditoria: **PARCIAL** — a superfície já é timeline de chat com anexos
  (`CoachScreen.kt:514-527`); sem streaming na fronteira UI/API apesar do `Flow` interno; amarra
  extra não listada: janela de feed de 2 trocas, `CoachFeedWindow.kt:14`.)*
- **C-11:** o LiteRT-LM pinado (0.20.1) suporta `ConversationConfig` com `initialMessages`,
  instrução de sistema e tools/`automaticToolCalling=false`/`Message.tool` (documentação
  Context7/LiteRT-LM v0.20.0), mas isso ainda não foi validado no S24U para o modelo do catálogo.
  *(Auditoria: **CONFIRMADO na API** — Context7 serve v0.20.0 (0.20.1 não indexada) e a AAR 0.20.1
  real contém a API via `javap`; comportamento do modelo do catálogo continua **NÃO VERIFICADO**
  sem aparelho. Matriz `enableResponseFormat`×tools entra no CL-01.)*
- **C-12:** o contexto medido dos modelos atuais é 4.096 tokens no S24U e o 1B não sustenta análise
  estruturada; E2B é o candidato estruturado medido (`PRD_IA_LOCAL.md` §4/L4).
  *(Auditoria: **PARCIAL** — a fonte é ADR 0084 §4.3, metadata “dynamic” dos artefatos, ecoada no
  PRD (`:420,753`); não há §4.3 no PRD. E2B provado para JSON estruturado plano+reparo, **não**
  para tool calling livre em pt-BR — daí o gate do CL-01.)*
- **C-13:** os dados do usuário estão completos no Room v33/DataStores e as calculadoras puras
  existem para derivar prontidão/carga/zonas/progresso/previsão sem novo motor.
- **C-14:** o projeto tem padrões de migração aditiva, export/delete/reset, Kover/testes e design
  system que sustentam o plano sem dependência nova.

---

## 14. Itens fora de escopo desta proposta

- Alterar qualquer regra fisiológica, científica, de carga, volume, qualidade, prescrição, prova,
  taper, prontidão ou planejamento.
- Permitir que o modelo escreva no banco/plano/perfil/check-in ou execute ações sem confirmação.
- Voltar a usar nuvem/DeepSeek como caminho padrão; adicionar provedor novo; BYOK.
- Treinar/fine-tunar modelo; empacotar pesos no APK; adicionar embeddings/busca semântica antes do
  spike; criar backend/sync.
- Reescrever Hoje, Corridas, Tendências, Saúde, Story/Arte ou design system além dos componentes
  necessários ao chat.
- Usar dados reais de saúde no repositório, CI ou eval.
