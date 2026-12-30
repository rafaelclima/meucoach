# ARCHITECTURE.md — MeuCoach

**Versão:** 1.37 · **Data:** 26/12/2026 · **CP-02 concluído (contrato puro da nuvem):** após o gate go/no-go do CP-01 com o smoke parcial (alvo B nativo, `deepseek-flash` non-thinking explícito, schema completo sem `strict`, digest, contexto 32k calibrável), `core:coach-contract` ganha `CoachLivrePrompts.CLOUD_SYSTEM`/`CLOUD_VERSION`, `CoachLivreTools.cloudToolsJson()` (JSON Schema completo das 15 tools, `additionalProperties:false`, sem `strict`) e `CoachLivreCloudProtocol` NDJSON fechado (`text_delta|tool_calls|done|error`, usage/finish_reason/error code tipados, sem `reasoning_content`); `core:domain/coach/chat` ganha `CloudContextPlanner`/`CloudContextBudget` calibráveis (snapshot dinâmico sem nome só no fim, histórico cortado oldest-first, resumo contexto-nunca-fato, pergunta nunca cortada), `CloudMessage`/`CloudMessageJson`/`CloudPassback` (assistant `tool_calls` verbatim, um `tool` por chamada, `arguments` byte-a-byte) e `CloudFact`/`CloudGroundingFacts` (formato de fatos do guardião CP-07: só resultado bem-sucedido das 15 tools read-only fundamenta). +25 `@Test` canônicos (4.656); gates de contrato/domínio (Kover/detekt/FIT 93,01%), spotless, proxy 67 testes e `check spotlessCheck :app:assembleDebug` verdes; sem rota de proxy, produção, schema, motor, `SPORTS_SCIENCE` ou dependência nova; **CP-03 (rota `/api/v1/coach/livre/chat`) não iniciado**. **Versão anterior:** 1.36 · **Data:** 26/12/2026 · **Coach Livre (ADR 0097/ADR 0099):** modo local entregue em CL-00..CL-09 — 15 ferramentas read-only tipadas (paginação/tetos + denylist de GPS/lat-lon, serial FIT/`deviceName`/`rawFilePath`, foto/path, peso/altura como base de cálculo, lixeira e snapshots internos), conversa contínua/streaming sem JSON/bolhas/validador semântico, grounding em camadas D-03 (números pessoais só de resultados de ferramentas, com reparo/supressão; gerais/contas livres), retenção local até apagar com opt-in explícito (legado TTL 90/180), Room v34 aditiva (`traceJson`, origins `CHAT`/`CHAT_SUMMARY`), UI chat-first e sem escrita pelo modelo. **ADR 0099 aceito em 26/12/2026 (CP-00a; CP-00b docs concluído):** modo nuvem opcional com a DeepSeek via proxy existente ao lado do local — rota nova `/api/v1/coach/livre/chat` DeepSeek-only em NDJSON (a implementar no CP-03), modelo/tools/thinking disabled/`max_tokens` pinados no servidor, `reasoning_content` nunca exibido/persistido/logado, denylist explícita, interface `CoachLivreAnswerEngine` com proveniência real no `Done`, `CloudContextPlanner` calibrável, guardião D-03 com buffer do turno final (P0-1), fallback só pré-primeiro-delta, preferência default LOCAL até o flip nomeado pós-CP-08 + aceite (P0-2), consentimento DP-16, waiver single-tenant DP-17, retenção no provedor desconhecida DP-18, ameaça/rotação do `COACH_PROXY_TOKEN` DP-19 e teto de custo por resposta DP-20; sem schema novo e sem mudar motor/prescrição/hash/`SPORTS_SCIENCE.md`. O soak D-05/D-13 foi formalmente cessado em 26/12/2026 e `infra/coach-proxy` permanece produção; o legado (`HttpCoachApi`/DTOs/`COACH_LOCAL_ROUTING`) só sai com inventário e fatia próprios (CP-09 ou posterior). Implementação da nuvem pendente a partir do CP-03-pre/CP-01; motor/prescrição/hash/schema atuais intactos. **Versão anterior:** 1.34 · **Data:** 22/12/2026 · ADR 0095 implementado: evento de prova aceita distância customizada de 1 a 42,2 km em `RaceDistance` (value class sobre metros) com classe canônica conservadora (`RaceDistanceClass`) para taper/corte/micro-dose/recuperação/horizonte/`PEAK`/`RACE_PACE`, enquanto projeção, previsão VDOT e auto-conclusão usam os metros exatos; rótulos numéricos (`21,1 km`, `42,2 km`); Room **v33** (`MIGRATION_32_33`, `race_events.distance` → `distanceMeters REAL` com backfill) e export aditivo. Nenhum motor/prescrição/hash/fingerprint muda para as distâncias canônicas. **Versão anterior:** 1.33 · **Data:** 20/12/2026 · T-44/ADR 0093 implementado (P1-4): problema recente de corrida relatado (`recentRunningProblem`, perfil opcional nullable, schema **v32** aditivo `MIGRATION_31_32` com export/reset) como contexto/copy da prescrição diária planejada (`R-SAFE-04`/`EV-LINDMAN-2025`, `LIMITED`) — sem mudar dose/pace/FC/zonas/qualidade/confiança/hash/fingerprint, sem gate e sem valor bruto no Coach; `null`/`false` reproduzem o comportamento atual. Nova evidência no catálogo/§13 com metadados Crossref; motores `weekly-plan-v20`/`daily-prescription-v14` intactos. **Versão anterior:** 1.32 · **Data:** 20/12/2026 · T-42/ADR 0092 implementado (P1-2): alternativa opcional de baixo impacto — oferta por dia no Hoje (`LowImpactWalkStore`) e transformação determinística no `DailyPrescriptionEngine` (bloco `WALK` só com RPE, marcador `lowImpact` no JSON da estrutura, hash diário com o sinal), execução marcada em `session_executions.lowImpact` (schema **v31** aditivo, `MIGRATION_30_31`, export/reset), projeção de volume separando os minutos (`VolumeReference.lowImpactMinutes`) com todos os chamadores de produção passando as execuções, e revisão semanal nomeando a caminhada fora do volume de corrida; bump `daily-prescription-v14` (semanal `weekly-plan-v20` e `PlanningFingerprint` intactos); nova `R-PLAN-16` no catálogo. Motor atual grava `weekly-plan-v20`; Room v31. **Versão anterior:** 1.31 · **Data:** 20/12/2026 · T-40/ADR 0091 implementado (P0-3b): `R-START-02` implementada — avaliador puro `PainTolerance` (`CLEAR`/`REDUCED`/`REST`) como entrada ortogonal à prontidão (campos opcionais nullable do check-in diário; `soreness` só no Hooper, M-7), lido por `QualityGate` (`PAIN_TOLERANCE`), `DailyPrescriptionEngine`, `VolumeProgression`/`WeeklyPlanGenerator` (bloqueia crescimento só sobre base demonstrada) e `StartToRunCoordinator` (repetir sem graduar); schema **v30** aditivo (`MIGRATION_29_30`) com export/reset; bumps `daily-prescription-v13`/`weekly-plan-v20`; hash diário com nível + valores nullable e canonical do replan com o gatilho recente; `PlanningFingerprint` (`planning-v1`) inalterado; Coach sem valor bruto novo. Motor atual grava `weekly-plan-v20`; Room v30. **Versão anterior:** 1.30 · **Data:** 20/12/2026 · T-39/ADR 0091 aceito (P0-3a, somente docs): `R-START-02` especificada, nada implementado; motor `weekly-plan-v19`; Room v29. **Versão anterior:** 1.29 · **Data:** 20/12/2026 · T-38/ADR 0090 (P0-2): ponte pós-Começo 25→30→35→40→45 implementada no gerador padrão — `graduatedOn` persistido no `StartToRunStore` (DataStore) na formatura, derivação determinística pela segunda `nextOrSame`, propagação Hoje/preview → `WeeklyPlanInput` e `ReplanContextBuilder` → `ReplanInput` (canonical/hash do replan, sem mudar `PlanningFingerprint.VERSION`), só para `BEGINNER` recém-formado em `NO_HISTORY`; `R-PLAN-14` fora do `ExplanationCatalog` ativo (Fase B sem emissor); motor `weekly-plan-v19`; Room v29 inalterado. `R-START-02` segue para T-39/T-40. **Versão anterior:** 1.28 · **Data:** 20/12/2026 · T-37/ADR 0090 (P0-1): dose inicial para `NO_HISTORY` sem peso implementada no gerador — tetos por experiência (110/160/200 min/semana, `min` com a disponibilidade), `fitToVolume` com pisos preservados e acelerações/estrutura em 25 min, "semana mínima" declarada acima do teto, nova `R-PLAN-15`; motor `weekly-plan-v18`; Room v29 inalterado. A ponte pós-Começo e a limpeza de `R-PLAN-14` seguem para a T-38 e `R-START-02` para T-39/T-40. **Versão anterior:** 1.27 · **Data:** 20/12/2026 · T-36/ADR 0090 (docs-only): registra que a ponte pós-Começo (25→30→35→40→45, derivada de `graduatedOn` na T-38) e a limpeza de `R-PLAN-14` são faseamento deliberado do ADR 0087 (não bug), com a política de dose inicial sem peso em T-37/T-38 e `R-START-02` em T-39/T-40; Room v29 e motor `weekly-plan-v17` inalterados. **Versão anterior:** 1.26 · **Data:** 19/12/2026 · T-28/F-05: sono ausente hoje = `null` sem herdar ontem e leituras de prontidão/revisão ignoram duração fora de 180–840 min (`R-DATA-02`); Room v29 (`MIGRATION_28_29`) limpa `daily_metrics.sleepDurationMin` legado implausível sem `fallbackToDestructiveMigration`; motor `weekly-plan-v17` inalterado. **Versão anterior:** 1.25 · **Data:** 19/12/2026 · T-26/F-02: motor `weekly-plan-v17` (composição da semana da prova: sem `LONG` na semana civil/corte, micro-dose preferencial 7–10/10–14 com fallback nomeado, véspera só shakeout `EASY` ≤20 min, guarda no `PlanReplanner`; ADR 0088). **Versão anterior:** 1.24 · **Data:** 19/12/2026 · T-25/F-01: motor `weekly-plan-v16` (taper descarta dias opcionais de volume quando os pisos excedem o alvo, ADR 0066 §7). **Versão anterior:** 1.23 · **Data:** 17/12/2026 · Reconciliação T-11: versões de schema/motor alinhadas ao código (Room v28, `weekly-plan-v15`) e checagem automática em CI (`tools/check_docs.py`). **Versão anterior:** 1.22 · **Data:** 10/12/2026 · **Reconciliação:** ADR 0084/L5 final — IA local no aparelho: `core:coach-contract` (prompts/schemas/VERSION) compartilhado pelo proxy e pelo app, projeção local plana com `factUsed` único e `CoachLocalAnalysisAdapter` recolocando as `sections` canônicas, escolha explícita entre Gemma 3 1B e Gemma 4 E2B (com apagar por modelo), `RoutingCoachApi` (`local → proxy → determinístico`) com `structuredAnalysis` no LARGE, procedência `CoachProvenance` persistida em `chat_turns` e exibida nos cards, LiteRT-LM com fallback GPU→CPU, `CoachModelStore` com download retomável/checksum, Room v28 (`transport`/`model` em `chat_turns` desde a v27) e harness de eval on-device (30 cenários + recorte estruturado de 20). A reconciliação anterior (ADR 0078) — Coach com leitura ampliada e fala livre — e as anteriores (ADR 0072/0071/0070) seguem vigentes.

## 1. Restrições e forças

- **Android nativo**, uso pessoal primeiro, mas com arquitetura multi-usuário preparada.
- **Local-first**: o app é útil sem rede e sem conta.
- **Dados de saúde**: sensíveis, alto custo de erro, exigem proveniência e explicabilidade.
- **Um desenvolvedor** (com agente), sem prazo, priorizando método e qualidade.
- **Backend futuro** em VPS com Dokploy (IONOS/EUA), sem dependência no MVP.
- **Design premium** com gráficos densos, mas legível e acessível.

## 2. Visão de sistema

```mermaid
flowchart LR
    subgraph Android
        UI[Compose UI\nHoje · Corridas · Coach · Tendências · Saúde]
        VM[ViewModels / State]
        UC[Use cases]
        DOM[core:domain\nzonas · carga · prontidão · prescrição · evidência]
        TIME[TimeProvider\nfuso do perfil]
        REPO[Repositórios]
        ROOM[(Room v37 / SQLite)]
        HC[Health Connect]
        IMP[Import\nFIT · TCX · GPX · CSV]
        FS[Arquivos originais]
    end

    ZEPP[Zepp / Amazfit] -->|export manual| IMP
    HC -->|sono · RHR · HRV · SpO2| REPO
    IMP -->|parse + normalize| DOM
    DOM --> REPO
    REPO --> ROOM
    REPO --> FS
    TIME --> VM
    REPO --> UC --> VM --> UI
    UC --> DOM

    subgraph Fase 2
        API[Ktor API]
        PG[(PostgreSQL)]
        REPO -.->|sync opt-in| API --> PG
    end
```

## 3. Princípios arquiteturais

1. **O domínio não conhece Android.** `core:model` e `core:domain` são Kotlin/JVM puro. Isso permite testes rápidos, reuso no backend e evolução sem framework.
2. **A UI não calcula.** ViewModels expõem estado; regras ficam em use cases/domain.
3. **Toda entrada é um adapter.** FIT, TCX, GPX, CSV, Health Connect e futuramente Zepp implementam a mesma porta e produzem o modelo canônico.
4. **Proveniência é parte do dado.** `source`, `sourceId`, `importedAt`, `parserVersion`, `rawFileSha256`.
5. **Idempotência.** Importar o mesmo arquivo duas vezes não duplica atividade.
6. **Determinismo.** Mesmo perfil + mesmos dados + mesma versão do motor ⇒ mesma recomendação. Nada de aleatoriedade ou LLM no caminho crítico.
7. **Degradação graciosa.** Sem HRV, sem GPS, sem potência, sem sono: o app continua e declara a confiança.
8. **Offline é o caminho feliz.** Sync é uma camada opcional, com fila e resolução de conflito.
9. **Tempo é uma dependência, não um detalhe.** Dia, semana e fuso vêm do `TimeProvider`/`Clock` injetado; regra de negócio não chama `now()` (`ADR 0022`).
10. **Uma decisão por dia.** O plano é a intenção da semana; a prescrição diária persistida é a autoridade do dia; a execução registra o que aconteceu (`ADR 0023`, `ADR 0024`).

## 4. Módulos

### 4.1 Módulos reais

| Módulo | Tipo | Responsabilidade | Pode depender de |
|---|---|---|---|
| `:app` | Android app | Entry point, navegação, DI, tema raiz, ViewModels, casos de uso e telas | todos |
| `:core:model` | Kotlin JVM | Tipos e unidades (pace, distância, FC, atividade, zona, execução) | nada |
| `:core:domain` | Kotlin JVM | Parsers, zonas, carga, prontidão, prescrição, plano, evidência, regras | `:core:model`, `:core:coach-contract` |
| `:core:coach-contract` | Kotlin JVM | Prompts canônicos e JSON Schemas do Coach, `VERSION` e fingerprint | nada |
| `:core:data` | Android library | Room, repositórios, import, Health Connect, WorkManager, época de dados | `:core:model`, `:core:domain` |
| `:core:designsystem` | Android library | Tokens, tema, componentes, gráficos | Compose |

O grafo é validado por `./gradlew -q projects` e por `settings.gradle.kts`. **Não existem** `:core:testing` nem módulos `:feature:*` hoje.

### 4.2 Módulos planejados (não criados)

| Módulo | Quando | Gatilho |
|---|---|---|
| `:core:testing` | Quando houver mais de um consumidor de fixtures/fakes | duplicação real de harness |
| `:feature:today`, `:feature:activity`, `:feature:trends`, `:feature:health`, `:feature:profile` | Fase 2 ou antes se o `:app` passar de ~8 min de build | build > 8 min, mais de 2 desenvolvedores ou isolamento necessário |

**Regra de dependência:** features, quando existirem, nunca dependem umas das outras; compartilham `core`. `domain` não importa `android.*`, Room, Compose ou Hilt. Extrair módulo não é pré-requisito do MVP: o `:app` monolítico é aceitável enquanto o gargalo for ausência de casos de uso, não de módulos.

## 5. Fluxo de importação

```mermaid
sequenceDiagram
    participant U as Usuário
    participant P as File picker / Share
    participant I as ImportCoordinator / ImportWorker
    participant A as Adapter (FIT/TCX/GPX)
    participant D as Dedup
    participant R as Repository
    participant E as Engine

    U->>P: seleciona arquivo(s)
    P->>I: Uri(s) + metadados
    I->>I: staging privado + SHA-256
    I->>A: bytes
    A->>A: parse + validação
    A-->>I: ImportedActivity + warnings
    I->>D: chave de deduplicação
    D-->>I: nova / duplicada / substituir
    I->>R: salva atividade + samples + origem
    R-->>U: "3 atividades importadas · 1 substituída (FIT > GPX)"
    R->>E: carga e prontidão recalculadas sob demanda
    E-->>U: card do Hoje atualizado
```

### 5.1 Parsers

| Formato | Implementação | Campos canônicos | Observações |
|---|---|---|---|
| **FIT** | Parser próprio, subconjunto do protocolo FIT | file_id, record, lap, session, event, device_info, developer fields | Fonte canônica; valida CRC; lê little/big endian e timestamps comprimidos |
| **TCX** | XML DOM (`javax.xml`) | Activity, Lap, Trackpoint, HR, cadência, posição, altitude, velocidade, potência por extensão | Cadência de corrida normalizada; lap inferido quando ausente |
| **GPX** | XML DOM | trkpt, ele, time, extensões `hr`, `cad`, `speed`, `power` | Sem laps nem esporte explícito; usar como último recurso |
| **CSV diário** | Parser de cabeçalho validado | sono, RHR, HRV, SpO2 | Implementado em `DailyMetricsCsvParser`; template do app |
| **Health Connect** | `androidx.health.connect` | SleepSession, RestingHeartRate, HRV rMSSD, SpO2 | Implementado read-only com `HealthConnectDailySource`; `ExerciseSession` **não** é lido (FR-007, ciclo 2); sync incremental via `HealthSyncService`, agregação em `HealthMetricsAggregator` |

O parser FIT é o componente de maior risco. Estratégia: implementar o subconjunto usado pelo Amazfit Balance, validar contra os arquivos reais e contra o `fitdecode` (Python) em testes de referência. Fixtures reais são sanitizadas antes de entrar no repo.

**Status (29/10/2026):** FIT implementado em `core:domain/src/main/kotlin/com/meucoach/core/domain/parser/fit/` (`FitParser`, `FitReader`, `FitCursor`, `FitCrc`). Cobre headers de 12/14 bytes, little/big endian, CRC, compressed timestamps, tipos base, developer fields e os fallbacks de início/duração/distância. A suíte usa 4 FIT reais sanitizados em `fixtures/fit/` e mantém 93,01% de branches no pacote; a task `verifyParserBranchCoverage` bloqueia o build abaixo de 90%.

TCX e GPX foram implementados em `core/domain/.../parser/tcx/` e `.../parser/gpx/`, com `SecureXml` compartilhado. TCX cobre laps, trackpoints, FC, cadência, posição, altitude, velocidade e potência por extensão, infere um lap quando ausente e cai para distância por GPS/integração de velocidade. GPX cobre GPX 1.0/1.1, extensões `hr`/`cad`/`speed`/`power` e mantém elevação ausente como `null`. As fixtures reais são 4 FIT + 3 TCX sanitizados; GPX é sintético para não expor nomes/coordenadas.

### 5.2 Deduplicação

- Chave primária: `sha256(bytes)` para o arquivo.
- Chave de atividade: `startTimeUtc` (tolerância de ±1 s) + `sport` + `durationSec` (tolerância de ±2 s) + `distanceM` (tolerância de ±1%, mínimo 1 m). Desde o ADR 0085 (F2), `RUNNING` e `TREADMILL` são esportes compatíveis no casamento — nas duas camadas (janela temporal sem filtro de sport + comparador) — para um arquivo com perda do marcador de esteira não duplicar a sessão; os parsers derivam `modality`/`modalitySource` na importação e TCX/GPX declaram `movingTimeSec = null` (parserVersion 1.1.0).
- Implementação atual: `ActivityDeduplicator` em `core/domain/.../importer/`; a chave exata `keyOf` fica disponível para diagnóstico.
- `ActivityRepository` aplica dedup exata por SHA-256 e dedup por chave de atividade no fluxo real de importação.
- A dedup por chave de atividade anexa `alternates`; `ActivitySummary.sources` expõe todos os formatos que contribuíram.
- Se a mesma atividade vier em FIT + TCX + GPX, manter **FIT** (maior riqueza) e anexar os demais como `alternates`.
- Se um arquivo já importado for reprocessado com parser mais novo, permitir `reparse` sem perder IDs de referência.
- Arquivo cuja atividade está na lixeira retorna `ImportResult.TrashConflict` e job `TRASH_CONFLICT`; a restauração é uma decisão explícita na tela Dados (`ADR 0025`).

## 6. Motor de domínio

O motor é uma biblioteca pura, sem I/O, com entradas e saídas explícitas. O fluxo real do dia é:

```text
Perfil + objetivos + disponibilidade
        ↓
WeeklyPlanGenerator(weekStart, today) ──► WeeklyPlan + PlannedSession (intenção)
        ↓
DailyPrescriptionEngine(plano, sessão, prontidão, carga, calor, perfil)
        ↓
DailyPrescription (autoridade do dia, versionada)
        ↓
Hoje (um card) ──► CompleteSession ──► SessionExecution + completionEvidence
```

### 6.1 Componentes

| Componente | Entrada | Saída |
|---|---|---|
| `CalibrationCalculator` | prova/TT, treinos, perfil | VDOT, LTHR, paces, confiança (Tier A/B/C) |
| `HeartRateZoneCalculator` / `PaceZoneCalculator` | LTHR, pace de limiar | 5 zonas de FC, 5 de pace, 3 zonas polarizadas |
| `TrainingLoadEngine` | atividades + frescor da fonte | TRIMP, rTSS, CTL, ATL, TSB, ACWR, monotonia, `LoadCoverage`/`LoadDataState` |
| `ReadinessCalculator` | sono, HRV, RHR, check-in, carga | score, nível, confiança, contribuintes |
| `WeeklyPlanGenerator` | perfil, disponibilidade, prontidão, carga, `today`, semanas anteriores, prova, janela de recuperação | semana conservadora (até 2 qualidades, longão, taper, deload, recuperação pós-prova) com volume +6% sobre o concluído; taper por média/fallback (D3), rampa do longão (D4), adjacência entre semanas (D5) e strides `EASY` do iniciante no taper (D6) |
| `VolumeProgression` | semanas anteriores, teto de disponibilidade, prontidão/carga/ACWR | alvo de minutos, base e motivo de manutenção (ADR 0038) |
| `CycleOverviewCalculator` | prova, `today`, experiência, plano atual, prévia, referências reais e recuperação | projeção somente leitura de 6 semanas ou até a prova, marcos, direção de volume e descarga confirmada/condicional (ADR 0072) |
| `TaperBaselineResolver` | semanas elegíveis antes do taper, maior semana forte recente | baseline da média de 3 semanas, fallback nomeado ou `NO_HISTORY` (ADR 0066) |
| `LongRunReferenceResolver` | semanas anteriores, nível e encerramentos | último longão normal real/planejado para limitar o iniciante a +10 min/semana (ADR 0067) |
| `RecoveryWindow` | prova concluída (`distância`/`data`) e data consultada | janela ativa, teto de duração, bloqueio de qualidade/longão |
| `PlanReplanner` | plano versionado, perfil, prontidão, carga, `today`, datas não treináveis, recuperação | `Suggest` (futuro mesclado) ou `NoChange`, sem tocar hoje/passado/protegidas; **emenda ADR 0086:** o intent explícito `SessionMove` pode ter hoje como destino e entra no candidato, mas `applyReplan`/`undoReplan` genéricos continuam protegendo hoje até F1 criar o caminho próprio |
| `DailyPrescriptionEngine` + `PrescriptionPolicy` | plano, sessão, prontidão, carga, calor, perfil, recuperação, rampa cold-start | `KEEP`/`REDUCE`/`DOWNGRADE`/`REST`/`NO_PLAN`, alvos, rationale |
| `QualityGate` | sessão, prontidão, carga, perfil, rampa cold-start (`R-COLD-01`) | mantém 1 qualidade ≤30min p/ intermediário com VDOT recente, sem 8 dias; iniciante bloqueado |
| `PlanCompletionCalculator` | plano, sessões, execuções | adesão, execução comprovada, pendências |
| `SessionMatcher` | sessão planejada, atividades | sugestões de vínculo (nunca automático) |
| `SessionCompletionRules` | sessão, data, prescrição | bloqueios de conclusão e encerramento |
| `WorkoutRecommender` | perfil, prontidão, carga | fallback conservador de `NO_PLAN` |
| `ExplanationCatalog` | `ruleId`/`evidenceId` | rótulo legível, preservando o ID bruto |
| `ActivityInsightsCalculator` | laps da atividade | insights com `ruleId`, evidência, confiança e tom |

`PrescriptionEngine`/`PlanEngine` foram nomes de planejamento; o código real usa os componentes acima. O catálogo canônico de regras e evidências é `docs/SPORTS_SCIENCE.md` §13, espelhado em `ExplanationCatalog.kt`; não há tabela de evidências no Room.

**Aba Coach (read-only, Blocos A/B):** `CoachSignalsSource` observa check-ins, métricas, atividades, última importação e execuções em uma única emissão (`PersistedTrainingSignals`). `RoomCoachGuardsSource`, `RoomCoachProgressSource` e `RoomCoachReviewSource` compartilham essa leitura e observam perfil, semanas persistidas e provas; cada emissão monta F4 uma vez pelo `WeeklyReviewAssembler`. `RoomCoachPlanSource` observa `observeWeekRecord` (conteúdo + `inputsHash` + `version`, leitura transacional) para a explicação ser invalidada após replanejamento. Nenhuma fonte escreve prescrição, plano ou perfil, e a regra continua no motor determinístico.

**Leitura ampliada (ADR 0078):** o Coach passa a montar `CoachFactPack`s somente leitura (atividade completa, plano, prescrição, execução, prontidão, progresso, prova, guia e regras) e o modelo pede o que precisa; o app executa a consulta no Room e nunca expõe SQL. A resposta declara `factsUsed`; o validador só libera números desses pacotes e permite pace/FC verificados (alvo × executado). O card determinístico é a fonte da verdade e a narrativa da IA é a leitura; falha de IA cai no card. A F1 é a análise da última corrida; o transporte de perguntas abertas é dois passes JSON (F4), com tool calling adiado para depois do eval. Sem schema, motor ou ciência na F1.

**IA local (ADR 0084, L1/L3/L4/L4.1):** o transporte é uma propriedade de `CoachApi`, não um `UpstreamProvider` do proxy. `DeviceCoachCapabilitySource` combina RAM/ABI/storage lidos do sistema com `CoachModelStore.installed()` e o switch do usuário; `CoachTierPolicy` devolve `OFF`/`NANO`/`SMALL_MODEL`/`LARGE_MODEL` e `structuredAnalysis` (hoje só o E2B, único que passou o eval estruturado). `RoutingCoachApi` roteia `local → proxy → determinístico` (REPLAN sempre remoto; REVIEW no LARGE; ANALYSIS/APPLY no LARGE **e** com `structuredAnalysis`) e converte falha local em `IOException` para o fallback. `LiteRtCoachApi` usa o mesmo `CoachResponseValidator` do proxy; na análise local o modelo preenche uma projeção plana (`factUsed` único, `title`, `body` e três campos fixos) e `CoachLocalAnalysisAdapter` recoloca as `sections` canônicas antes de `HttpCoachApi.parse` — schema canônico, parser e validador não mudam. `LiteRtLocalEngine` inicializa GPU com fallback CPU, desliga thinking e serializa uma inferência por vez; a análise plana não usa parada antecipada porque o cancelamento nativo corria com a conversa seguinte no S24U. Os prompts/schemas vêm de `core:coach-contract` (o proxy standalone compila a mesma pasta) e `VERSION` entra no `inputsHash`. O modelo é download explícito (`CoachModelStore` + `WorkManager`, `Range`, SHA-256, Wi-Fi, `filesDir`, apagável), nunca asset do APK. A tela **Dados e serviços → Coach offline** deixa o usuário escolher entre **Gemma 3 1B** (leve, conversa/explicação/revisão) e **Gemma 4 E2B** (também análise estruturada/APPLY), com tamanho, licença e aviso de custo; o store persiste a seleção, apaga só o modelo escolhido e o reset remove todos. `RoutingCoachApi` carimba `CoachProvenance` (`local`/`proxy`, com o id do modelo local), o validador propaga e `CoachMemoryRepository` grava `transport`/`model` em `chat_turns`; os cards e o histórico mostram “No aparelho · <modelo>” ou “Na nuvem”. A flag `-PcoachLocalRouting` foi validada no APK de 10/12/2026 (E2B + switch) e virou default on na L5.1: com modelo instalado e switch ligado, o local é tentado primeiro; sem modelo, o fluxo segue para o proxy/determinístico. `-PcoachLocalRouting=false` permanece como kill switch de build. O 1B continua o default baixável e o E2B é escolha explícita. O harness de eval (`src/debug`, `LiteRtEvalActivity`) injeta o `CoachApi` local nos mesmos 30 cenários dos testes JVM e registra o recorte estruturado de 20; logs permitidos: transporte, modelo, backend, latência, chars, validade e métricas — nunca prompt ou texto.

**Chat curto (P1/P2, 10/12/2026):** o feed principal mantém a abertura do dia, o plano e as últimas 3 exchanges; o sheet “Conversa completa” lê `chat_turns` agrupado por dia, incluindo hoje, sem apagar turnos. “Como aplicar” renderiza anexo inline sob a pergunta que o pediu e só persiste a narrativa validada; o card determinístico não entra de novo no histórico. `CoachChatBubbles` (domínio) separa e limita o chat a 3 mensagens de 160 caracteres (título + corpo); `CoachResponseValidator` rejeita CHAT acima disso e mantém `APPLY`/`ANALYSIS` com 3–4 seções de até 600 caracteres, abertas sob demanda na UI. Os prompts canônicos de EXPLAIN/REVIEW/FREE_ANSWER subiram para `VERSION = 3` com voz de WhatsApp; o proxy compila a mesma pasta e o push para `dev` publica (`/health` ok em 10/12/2026).

**Visão de ciclo (ADR 0072):** `CycleOverviewCalculator` é puro e roda na leitura. Ele resolve a fase de cada semana com `MacroPlanResolver.resolve(race, weekStart)`, copia minutos/dias fortes apenas do plano atual e da prévia persistida e usa `MesoCycle.resolve` somente para responder uma descarga condicional. Não gera `WeeklyPlan`, não cria `DailyPrescription`, não grava e não alimenta adesão/volume/mesociclo/carga. `MacroPlan` expõe `preparationStart`/`horizonWeeks` de forma aditiva. O `TodayViewModel` calcula no mesmo combine do plano e da prévia; o `ProfileViewModel` usa o mesmo calculator. A UI é um `ModalBottomSheet` aberto pelo `PlanWeekCard` e pelo `RaceEventCard`, sem aba nova.

### 6.2 Versionamento do motor

- `engineVersion` semântica (ex.: `1.0.0`) e `inputsHash` determinístico por decisão.
- A `DailyPrescription` persiste `engineVersion`, `inputsHash`, `ruleIds`/`evidenceIds` e confiança; a versão anterior permanece com `supersedesId`.
- Mudou regra? Nova versão do motor e nova linha. Não há `rulesVersion`/`evidenceVersion` como colunas separadas.
- Esquema real das versões (ADR 0048 §2.4): `weekly-plan-v22`, `daily-prescription-v14`, `macro-plan-v2`, `planning-v1` (fingerprint). O `DailyPrescriptionInput` recebe `HeatSignal` (ADR 0080); só a classe `NONE`/`HOT` entra no hash, então fonte/valores do forecast são proveniência. Recebe também o sinal ortogonal de dor focal (`PainTolerance` + os três valores nullable do check-in, ADR 0091/T-40), que entra no hash diário (nível + valores canônicos) sem tocar a prontidão. Recebe ainda a escolha explícita de caminhada de baixo impacto do dia (`lowImpactWalk`, ADR 0092/T-42, derivada da store por data na borda), que entra no hash e só transforma uma sessão fácil/longa já prescrita — nunca plano, fingerprint ou prontidão. O perfil traz ainda `recentRunningProblem` (ADR 0093/T-44, schema v32), contexto copy-only da prescrição diária planejada (`R-SAFE-04`): fora de fingerprint/hash, sem gate nem números, sem valor bruto no Coach. A visão de ciclo (ADR 0072) é somente leitura e **não** bumpa motor; as versões seguem as dos ADRs 0066–0069/0071/0087/0088. O `WeeklyPlan` persiste `engineVersion` (`weekly_plans.generatorVersion`, schema v18, C4-46); o mecanismo de upgrade compara qualquer versão armazenada com o alvo. O default da coluna continua `'weekly-plan-v6'` para o legado da migração; o motor grava a versão atual em toda linha nova. A `R-PLAN-12` lê `profile.dayPreferences` (schema v26) só como ordem de preferência na seleção de dias, sem mudar dose ou guardrails; sem preferência, a projeção é idêntica e o upgrade é `Skipped`. A Fase A do Começo (`weekly-plan-v15`/`daily-prescription-v12`) não cria schema novo: o estágio/semana/triagem vivem em DataStore e o `startToRunWeek` viaja no JSON da estrutura.

### 6.3 Tempo, prescrição e evidência

- **Tempo:** `TimeProvider` (em `:app/time`) expõe `today`, `zoneId`, `now()`, `currentWeekStart()` e `refresh()`. `SystemTimeProvider` usa o relógio do sistema; `ProfileTimeProvider` usa o fuso IANA do perfil e cai para o fuso do sistema antes do onboarding. Hilt fornece um único `Clock`. `MainActivity.onResume()` e a meia-noite disparam `refresh()`; trocar o fuso reagenda lembretes. ViewModels e telas não chamam `LocalDate.now()`/`System.currentTimeMillis()` (`ADR 0022`).
- **Decisão do dia:** `GetTodayDecision` resolve primeiro um `RaceEvent` na data; se existir, devolve `Competition` sem chamar a prescrição. Sem evento, `GetTodayPrescription` lê a última versão de `daily_prescriptions` e só persiste quando `inputsHash`/`engineVersion` mudam. Editar o check-in cria uma nova linha com `supersedesId`; a anterior continua auditável. `TodayViewModel` não recalcula a decisão (`ADR 0023`/`0030`).
- **Conclusão:** `CompleteSession` valida data, estado e prescrição; no MVP `DONE` exige `completionEvidence` `ACTIVITY` ou `MANUAL`. O valor `GUIDED` existe no modelo, mas o caminho é recusado até a sessão guiada (etapa G/ADR 0027) ser aprovada. `SessionExecution` guarda a execução; índices únicos garantem 1:1 entre atividade e sessão. Descanso/doença encerram a sessão como `CLOSED` com motivo. `LEGACY_UNVERIFIED` preserva o histórico antigo sem promovê-lo a verdade (`ADR 0024`).
- **Datas locais:** atividades persistem instante UTC + `zoneId` + `localDate`; a data local de planejamento vem do fuso do perfil. Treino que cruza meia-noite pertence ao dia de início.

### 6.4 Replanejamento da semana (ADR 0028)

- **Fluxo:** `ReplanContextBuilder` lê o `StoredWeeklyPlan` (versão/hashes, proveniência/checkpoint), perfil, prontidão, carga, até doze semanas anteriores (janela histórica do ADR 0041; o taper usa até 3 elegíveis, ADR 0066), bloco e check-ins de doença; captura o baseline de disponibilidade e o checkpoint de perfil quando desconhecidos, usando um snapshot coerente de instante + fuso. `EvaluateReplan` delega ao `PlanReplanner` puro e devolve `Suggestion` (candidato + diff), `NoChange` ou `Unavailable`; `NoChange` persiste somente o checkpoint avaliado.
- **Proteções:** só sessões `date > today` e `PLANNED` entram no diff/substituição. Sessões de hoje/passadas e futuras `DONE`/`CLOSED` são copiadas; a prescrição do dia não é recalculada pelo aceite.
- **Aceite:** `ApplyReplan` relê o estado, exige `expectedVersion`, recalcula o `inputsHash` e chama `TrainingPlanRepository.applyReplan` com validação dentro da transação. A mesma transação relê o perfil persistido, recalcula o fingerprint/contexto temporal e retorna `Stale` se algo divergiu; conflito protegido produz `Rejected`.
- **UI compartilhada (IA Coach 3.3-A):** `ReplanController` (em `app/replan`) é a máquina de aceite de Hoje, Perfil e Coach — avalia, aceita, recusa/suprime e desfaz; `ReplanViewModel` é só a fachada de Hoje/Perfil. Cada tela tem sua instância (escopo do ViewModel), mas o `ReplanSuggestionStore` é compartilhado. A aba Coach oferece ações rápidas T3, bottom sheet com diff/selo e “Desfazer” após aplicar.
- **Intent explícito (IA Coach 3.3-B):** “Perdi um treino” lista só as sessões elegíveis pelo próprio T1 (`PlanReplanner.eligibleMissedSessions`) e “Tenho menos tempo” oferece os dias futuros com os minutos persistidos. `ReplanIntent` viaja no `ReplanInput`, entra no `inputsHash` e volta na `ReplanSuggestion`; `ApplyReplan` reconstrói o mesmo input com `suggestion.intent`, então mudar o dia/minutos entre avaliar e aceitar vira `Stale`. A disponibilidade temporária (`TemporaryAvailability`) só reduz um dia futuro e é usada **apenas** no perfil efetivo passado ao gerador/validação: `AthleteProfile` e `weeklyPlans.availabilityHash` continuam intactos (PRD decisão 28). Um pedido explícito enfileirado durante avaliação automática preserva o intent via `ReplanRequestQueue`.
- **Preferência de dias (ADR 0082):** `ReplanIntent.dayPreferences` (`null` = usa o perfil; vazio = "o app escolhe nesta semana") viaja no `ReplanInput`, entra no `canonical`/`inputsHash` (o `canonical` do input também inclui `profile.dayPreferences.canonical()`, então mudar o perfil invalida sugestões antigas) e é aplicado no perfil efêmero via `withDayPreferences` só durante a avaliação — perfil persistido e `availabilityHash` intactos. A causa é `DAY_PREFERENCE_CHANGED` (`activeTrigger → USER_REQUEST`, label "dias preferidos", headline/body próprios e rationale "desta semana, nos mesmos limites, sem repor carga"); o teto da revisão recusa candidato que cresceria (`preferenceRequested`, "vale para a próxima") e o `PLANNED` de hoje conta no espaçamento do `PlanReplanner`/`PlanUpgrade`. O entrypoint é `ReplanController.replanDayPreferences(prefs)` (fachada no `ReplanViewModel`); no Hoje, a ação "Ajustar dias" + CTA no "Por que este plano?" abrem o `WeekDayPreferenceSheet` ("Dias desta semana", com dia+min+sessão atual, prévia honesta e validação imediata), que nunca grava o perfil — diff/aceite/undo continuam no `ReplanCard`. Salvar o perfil com preferência alterada avalia `explicit = true` via `ProfilePlanEvaluationStore`; sem mudança, `explicit = false`.
- **Undo (IA Coach 3.3-A):** `undoReplan(weekStart, today, expectedVersion)` restaura somente o futuro `PLANNED` do snapshot da última revisão, preserva hoje/passado/`DONE`/`CLOSED` e grava uma revisão nova com `trigger = UNDO` (ADR 0028); conflito protegido aborta sem escrever. Revisões de sistema (`ENGINE_UPGRADE`/`DATA_READY`) não são oferecidas para undo.
- **Antecipação para hoje (ADR 0086):** o `SessionMove` com `toDate = today` é a exceção explícita à proteção de hoje. `SessionAnticipationWriter` aplica em transação (atualiza/cria a linha de hoje, remove a origem futura, recalcula agregados), grava a revisão `SESSION_ANTICIPATED` com o descanso anterior e a origem e expõe `undoSessionAnticipation` antes da conclusão. `ApplyReplan` roteia esse intent para o writer; `ReplanController` aceita hoje, expõe `cancelAnticipation` e mantém `loadCanUndo` falso para a revisão de antecipação, impedindo o undo genérico de reescrever hoje. A UI lista Hoje no sheet, usa a copy de antecipação e expõe “Cancelar antecipação” no card do plano/mensagem.
- **Congelamento de upgrade em semana movida (ADR 0083/0086, 15/12/2026):** `PlanReplanner` trata `R-PLAN-13` no plano vigente como congelamento também da avaliação automática: sem pedido explícito (`trigger != USER_REQUEST` e intent vazio), `engineUpgradeTriggered` e `dataReadyTriggered` não disparam. Assim `ReplanController.refresh()`/Hoje/Perfil/Coach não exibem a sugestão automática de `ENGINE_UPGRADE` depois de uma atualização de motor em uma semana com treino movido (o caminho de abertura já era congelado por `UpgradeWeekOnOpening`/`openingUpgradeDue`). Um `Replanejar semana` explícito continua avaliando o upgrade; desvios independentes (ex.: sessões perdidas/disponibilidade) seguem podendo sugerir revisão sem incluir a causa de upgrade congelado.
- **Movimento manual preservado em replanejamentos (ADR 0083, 15/12/2026):** o `PlanReplanner` preserva sessões futuras `PLANNED` com `R-PLAN-13` fora do caminho `SessionMove`, recalculando seus alvos com o perfil efetivo via `PrescriptionPolicy.targets` (calibração/LTHR/ritmo atualizam FC, ritmo e distância sem perder o dia escolhido). A data de destino é excluída da geração e continua permitida fora da rotina em `availabilityFailure`; com disponibilidade inalterada, dias futuros de disponibilidade sem sessão no plano vigente (origem esvaziada de um movimento) não são repovoados pelo gerador. `R-PLAN-13` permanece no `candidate.ruleIds` e em `suggestion.ruleIds` (inclusive junto de `R-PLAN-09` em T4), então o contrato de auditoria, o diff e o aceite seguem o mesmo caminho versionado.
- **Continuidade dos fluxos explícitos no Hoje (UX-REPLAN-01, 15/12/2026):** `ReplanUiState.explicitResultId` avança somente quando um pedido explícito (`replanSessionMove`, `replanDayPreferences`, `replanNow`) conclui com sugestão, `NoChange`/`Unavailable` ou recusa de pré-check; avaliações automáticas não alteram o id. O `TodayScreen` mantém `TodayReplanFlow` (tipo, origem, id-base, fase) e o sheet aberto em `ReplanFlowStep` (`Choosing`, `Loading`, `Review`, `Failed`): `MoveSessionSheet` e `WeekDayPreferenceSheet` alternam picker/loading/revisão no mesmo `ModalBottomSheet`, e `ReplanRequestSheet` cobre “Replanejar semana” e a reabertura de uma sugestão. `ReplanSuggestionCard` aceita `onSuppress = null` para esconder a supressão automática nos fluxos explícitos; o aceite continua no `ReplanController`, fecha o sheet e confirma com snackbar. Recusas de pré-check/avaliação são exibidas no sheet (mensagem consumida do estado compartilhado e preservada no fluxo) em vez de um card abaixo do plano.
- **Explicabilidade:** a revisão reutiliza as regras/evidências emitidas pelo gerador; `ReplanDiff` e a copy são apresentação, não regra fisiológica.
- **Upgrade de motor e dados (ADR 0048, Ciclo 4):** o `PlanReplanner` detecta semana com `engineVersion` defasada (`ReplanTrigger.ENGINE_UPGRADE`) ou nascida com `R-DATA-01` e dados já completos (`ReplanTrigger.DATA_READY`); só esses dois abrem a exceção de um slot estrutural de qualidade (`allowStructuralQualitySlot`, ADR 0044 §2.6). Prontidão sozinha nunca dispara revisão. `UpgradeWeekOnOpening` avalia na abertura e auto-aplica **só** os dois triggers de sistema (`ENGINE_UPGRADE` via `applyUpgrade` com bump de `generatorVersion`, `DATA_READY` via `applyReplan`); o resto continua com o usuário no cartão de replanejamento. O `TodayViewModel` só chama com o gate assentado, preserva história e mostra o banner (“Plano atualizado…”) via `completionMessage`.

### 6.5 Ciclo 3 — C3-01A/B, C3-02, C3-03/04, C3-05, C3-06 e C3-G2 implementados

- **Guarda de iniciante (C3-01A):** a prescrição do dia rebaixa `QUALITY → EASY`
  apenas para sessão de hoje `PLANNED` e perfil `BEGINNER`; `DONE`/`CLOSED`
  preservam prescrição, execução e histórico (`R-PRESC-04`).
- **Fingerprint de planejamento (ADR 0031, C3-01B):** fingerprint
  `planning-v1`/canônico dos inputs que alteram plano/alvos; proveniência
  (`generatedFrom*`) e checkpoint (`lastEvaluated*`) separados; `temporalContextHash`
  para o fuso que define `today`/semana; T4 `PROFILE_CHANGED`; aceite revalida o
  fingerprint dentro da transação Room. Migração `13→14`, export/reset e
  `saveWeek` preservam os campos.
- **Perfil e plano (C3-02):** salvar onboarding/perfil e calibração chamam
  `EvaluateReplan`; o resultado é transportado por `ProfilePlanEvaluationStore` e
  exibido no Perfil (sugestão com ações, `NoChange` ou limite). O Hoje continua
  avaliando e mostrando a sugestão.
- **Evento de prova (ADR 0030, C3-05):** `RaceEvent` é separado de
  `WorkoutType`/`PlannedSession`; Room 15 tem `race_events` com `activeKey` único,
  `activityId` único/FK `SET NULL` e migração sem backfill. `GetTodayDecision` lê o
  evento do dia antes de qualquer prescrição e devolve `Training(DailyPrescription)`
  ou `Competition(RaceEvent)`; no ramo de competição nenhuma prescrição é
  calculada/persistida e o Hoje não renderiza treino, briefing, iniciar/trocar/concluir.
  A distância é um valor exato em metros de 1 a 42,2 km (ADR 0095); regras de treino usam a classe canônica conservadora e projeção/previsão usam os metros exatos. `WeeklyPlanInput`/`ReplanInput` recebem `race` e `eventDates`, o taper/cutoff é
  calculado por data da sessão, a adesão exclui datas de evento e
  `CompleteSession`/`SessionSwapper` recusam o dia da prova. A notificação lê o
  evento do dia, usa copy de prova e `meucoach://today`; o Hoje revalida a decisão
  ao abrir. Perfil concentra criar/editar/concluir/cancelar/não compareceu; plano
  marca o dia como evento e oculta sessão legada sobreposta.
- **Auto-conclusão e referência da meta (ADR 0032, C3-06; modalidade ADR 0085):**
  `RaceAutoCompletionRule` é pura (mesma data local, `RUNNING`/`TREADMILL`, não
  vinculada, `PLANNED`, 90–110%, uma única candidata, recusa anterior);
  candidata `OUTDOOR` completa sozinha e candidata de esteira ou `UNKNOWN`
  vira apenas oferta (`RequiresConfirmation`), nunca auto-conclusão.
  `AutoCompleteRaceFromActivity` só coleta estado e chama a transação existente com
  `completionSource = AUTO_IMPORT`; aceitar a oferta no Hoje conclui pelo fluxo
  explícito (`USER`) e recusar grava a mesma recusa do undo. `StagedImportProcessor` executa a regra após
  `Imported`/`Duplicate` e antes do prompt de treino. Room 16 adiciona
  `completionSource` nullable e a migração `15→16` não reescreve o histórico;
  `reopenAutoCompleted` volta a `PLANNED` e o `RaceAutoCompletionStore` grava a
  recusa. `RaceTargetProjection`/`RaceTargetProjector` são puros, não persistidos e
  consumidos apenas pelo card de prova do Perfil/Hoje; não entram em prescrição,
  plano, briefing ou troca.
- **Briefing (C3-03/04):** `SessionBriefingEngine` puro em `core:domain/briefing`
  deriva o briefing só da `DailyPrescription` persistida. `SessionBriefing` copia
  título, tipo, duração, alvos, rationale, confiança e IDs; não há cálculo de alvo,
  blocos/intervalos, persistência de texto ou leitura do perfil atual. `DONE`/`CLOSED`
  não recebem briefing retrospectivo. O Hoje expõe o CTA “Como correr hoje” e um sheet
  com seções Foco → Alvo → Por que hoje → Como correr → Se estiver difícil, sem
  `R-`/`EV-` na superfície comum.
- **Comparação planejado × executado (FR-010):** `SessionComparisonCalculator` é
  puro e compara a corrida com a `DailyPrescription` do dia (fallback para a sessão
  da semana) apenas quando a atividade é a evidência do treino. Devolve direção e
  tolerância por métrica, com dado ausente como ausente; treino livre não recebe
  alvo. `GetSessionComparison` só coleta estado e o detalhe só renderiza (ADR 0033).
- **Revisão semanal (FR-011):** `WeeklyReviewCalculator` puro em
  `core:domain/review` consolida adesão, volume planejado × executado, intensidade
  medida, prontidão, sono e check-ins de uma semana segunda–domingo. Recebe apenas
  entradas já calculadas, devolve no máximo 3 observações determinísticas com
  regra/evidência/confiança e estados `AVAILABLE`/`EMPTY_NO_PLAN`/`EMPTY_NO_DATA`.
  Nada é persistido. O `TrendsViewModel` alimenta a calculadora com a última semana
  fechada e o card em Tendências só renderiza o que existe (ADR 0034).
- **Comparação de períodos (ADR 0098, emenda §6.1):** `PeriodComparisonCalculator` puro em
  `core:domain/trends` agrega dois meses do calendário (A base mais antiga × B comparado
  recente) a partir de `ActivitySummary` e fuso do perfil: volume, FC média, ritmo e
  m/batimento por modalidade (`R-MOD-01`), mês em andamento clipado em `today`, taxas
  por semana pela janela observável (`exposureDays`/`startedOn`, suprimidas com <14 dias
  em janela parcial/de estreia), ausência como `null`, cobertura de distância exposta e
  deltas neutros com o piso de 3 corridas no domínio (`*Comparable`), válido para tabelas
  e pontos dos gráficos. Nada é persistido; `PeriodComparisonViewModel` só combina
  fluxos, ordena A≤B e chama o domínio (janela de trajetória de até 24 meses, com o mês
  fora dela sinalizado); a rota secundária `trends/compare` em `:app` só
  seleciona meses e renderiza cards/gráficos com tokens existentes. Sem motor,
  schema, rede ou LLM.
- **Nutrição (F4):** copy educativa estática aprovada pelo ADR 0029 e exibida no
  sheet de briefing. O conteúdo não sai do motor, não altera prescrição/confiança e
  o ramo de prova continua sem dicas (FR-404).

### 6.6 Ciclo 4 — gate de dados, upgrade e triggers (C4-44..C4-48, ADR 0048)

- **Gate de dados (C4-44):** `HealthSyncCoordinator` expõe `HealthSyncGate`
  (`Idle`/`Syncing`/`Ready`/`Failed`; o nome do ADR, `HealthSyncState`, já
  descrevia o estado detalhado da UI). O `TodayViewModel` só gera o plano com
  gate assentado ou timeout de 3 s; gate aberto mostra “Sincronizando seus
  dados…”, gate falho gera com `dataIncomplete = true` (nota no rationale +
  `R-DATA-01`/`EV-IMPELLIZZERI-2020`) e o `DATA_READY` reavalia quando os dados
  chegam. O gate nunca espera o check-in: ausência de check-in é estado válido.
- **Schema v18 (C4-45):** `MIGRATION_17_18` aditiva (9 `ALTER TABLE`): `weekly_plans.generatorVersion` (default `'weekly-plan-v6'` para o legado; o motor atual grava `weekly-plan-v22`), `planned_sessions.(structureJson|qualityKind|planDecisionCode|planDecisionDetail)` e `daily_prescriptions.(structureJson|qualityBlockReason|decisionDetail|unlockHint)`, todos os demais NULL. Sem `fallbackToDestructiveMigration`; round-trip testado.
- **Versão do plano (C4-46):** `WeeklyPlan.engineVersion` (default `ENGINE_VERSION`); `saveWeek` escreve a versão do domínio (autoridade do conteúdo) e `StoredWeeklyPlan.generatorVersion` expõe a armazenada para o upgrade comparar.
- **`PlanUpgrade` idempotente (C4-47):** merge puro no domínio (preserva hoje/passado/`DONE`/`CLOSED`, troca só o futuro `PLANNED`, 1 slot estrutural, sem volume/long extra/2ª qualidade; golden `G-UPGRADE-01`) + `TrainingPlanRepository.applyUpgrade` transacional com revisão `ENGINE_UPGRADE`, `createdOn`/`inputsHash`/fingerprints preservados.
- **Triggers + abertura (C4-48):** ver o último bullet do §6.4.

### 6.7 Fase A do Começo (ADR 0087, sem migração Room)

- **Estado em DataStore:** `StartToRunStore` (`androidx.datastore:datastore-preferences`) guarda `stage`, `week`, `weekStartedOn`, resultado/data/versão da triagem, `graduated` e `graduatedOn` (chave `graduatedOn`, ISO `yyyy-MM-dd`, ADR 0090/T-38). Default `STANDARD`; `start()` limpa a data ao iniciar nova fase, `stopStart()` (opt-out) não é formatura (`graduated=false`/`graduatedOn=null`), `reset()` limpa tudo e o export local inclui `graduatedOn` nullable. Não há coluna do Começo no Room; a dor focal (ADR 0091/T-40) mora no check-in diário (schema v30).
- **Entrada:** onboarding pergunta funcional (“corre 20 min seguidos conversando?”), oferece opt-in explícito e, quando ativo, a triagem PAR-Q+ adaptada de 4 perguntas. Positivo é informativo (aviso + recomendação de avaliação), nunca bloqueia; a resposta persiste com data/versão.
- **Plano:** `StartToRunLadder` (12 semanas, semana 0 opcional) + `StartToRunWeekGenerator` geram 3 sessões walk-run, 15–35 min, sem qualidade/longão/strides e sem pace/FC. `WorkoutStructure` carrega `startToRunWeek` e blocos `WALK`/recovery `WALK` no JSON existente; `WeeklyPlanInput.startToRunWeek` desvia do catálogo padrão. A escada avança só por adesão (`DONE`/manual), nunca por minutos de volume; `StartToRunCoordinator` move a semana no início da semana civil e gradua na 12ª com ≥2/3.
- **Dia:** sessões do Começo mantêm alvo RPE e estrutura; sem plano, o fallback é walk-run (nunca corrida contínua). Calor **self-report `HOT`** troca corrida por caminhada e mantém o tempo total; previsão isolada só pré-preenche. Calibração/TT fica bloqueada até a formatura.
- **Guards:** `PlanReplanner` recusa regenerar uma semana do Começo pelo fluxo padrão (e permite a transição explícita de opt-in); `PlanUpgrade` não cruza o estágio; `CycleOverview` mostra uma leitura própria sem prova/macro; `weekly-plan-v22`, o estágio, `graduatedOn`/semana da ponte e o gatilho recente de dor (`recentPainToleranceTriggered`, ADR 0091/T-40) no canonical do replanner entram no hash. A regressão do usuário 0 permanece sem mudança.
- **Ponte pós-Começo (T-38/ADR 0090, `R-PLAN-03 v3`):** `PostStartBridgePolicy` deriva a semana da ponte só de `graduatedOn` + `weekStart` (âncora na segunda `nextOrSame`; base 25 na semana civil da formatura no meio da semana; 30/35/40/45 nas semanas 1..4) e o gerador padrão a aplica como piso/limite do longão só para `BEGINNER` recém-formado em `NO_HISTORY` em semana não especial, com o teto inicial da T-37 por cima, agenda como teto rígido e copy honesta; com referência forte utilizável vale a referência normal, legado `graduated=true` sem data não aplica ponte e após a semana 4 volta o +10 normal (longões da ponte contam como referência planejada). `graduatedOn` viaja `StartToRunStore` → `TodayViewModel`/`TodayPreviewGenerator` → `WeeklyPlanInput` e `ReplanContextBuilder` → `ReplanInput`, sem mudar `PlanningFingerprint.VERSION`.
- **Fora da Fase A:** `GUIDED`, FGS, TTS, `runningSec`, projeção GUIDED, `ExerciseSession`/GPS/BLE e `R-PLAN-14` (fora do `ExplanationCatalog` ativo desde a T-38 enquanto não houver emissor; Fase B documentada); a guarda de unidade elapsed × `runningSec` fica especificada para a Fase B (auditoria A-01). Dor/tolerância (`R-START-02`, ADR 0091) está **implementada** desde a T-40 (schema v30): avaliador puro ortogonal à prontidão sobre os campos opcionais do check-in diário, lido por `QualityGate`/`DailyPrescriptionEngine`/`VolumeProgression`/`StartToRunCoordinator` (repetir sem graduar), sem antecipar o `painScale`/`GUIDED` da Fase B.

### 6.8 Coach Começo (ADR 0087)

- **Contexto de estágio:** `CoachStageSource` lê o `StartToRunStore` e projeta `CoachStageContext` (estágio, semana, formado) — nunca as respostas da triagem. O contexto entra em `CoachNextContext`, `CoachProgressContext`, `CoachTodayWorkoutData`, `CoachLastRunData`, `CoachPrompt`, `CoachReviewPrompt` e `CoachFreeAnswerPrompt`.
- **Contrato versionado:** `CoachSystemPrompts.VERSION = 4`; o apêndice `START_TO_RUN_APPENDIX` é anexado por `explain/review/freeAnswer/runAnalysis/applyWorkout` quando o payload carrega `trainingStage = START_TO_RUN`. Ele sobrepõe a instrução de citar longão/qualidade e proíbe pace/FC/calibração/80-20 como expectativa da fase.
- **Fatos estruturados:** `CoachStagePackBuilder` produz um `TRAINING_STAGE` fact (Começo, semana, 15–35 min, 3×/semana, 2/3, formatura 25 min/12 semanas) com números na allow-list; “como aplicar” e análise de corrida o incluem junto do pacote principal.
- **Superfícies locais:** `CoachGuards` esconde carga/calibração/monotonia/estiramento no Começo (só mantém disponibilidade ausente); `CoachNextLabels` fala “Caminhada por calor”/“Começo, sem plano”; `CoachProgressAnswer` e o card de evolução escondem 80/20/VDOT e falam de sessões/tempo; a análise de corrida usa “tempo total” e omite pace/FC quando o estágio é Começo ou `movingTimeSec == null`; a referência de apply é suprimida.
- **Sem schema novo:** o estágio continua em DataStore; nenhuma coluna Room, nenhum `GUIDED` ou `runningSec` nesta fatia.

### 6.9 Coach Livre — modo local entregue (ADR 0097) e modo nuvem via DeepSeek (ADR 0099, a implementar)

O [ADR 0097](adr/0097-coach-livre-local-first-tools-open-chat.md) (aceito em 23/12/2026) definiu o
Coach Livre local-first, implementado em CL-01..CL-09: leitura dos dados locais por **15 ferramentas
read-only tipadas** (`CoachDataGateway`, paginação/tetos e denylist de GPS/lat-lon, serial
FIT/`deviceName`/`rawFilePath`, foto/path, peso/altura como base de cálculo, lixeira e snapshots
internos), conversa contínua/streaming sem JSON/bolhas/validador semântico, grounding em camadas
D-03 (números pessoais só de resultados de ferramentas; gerais/contas livres; guardião com
reparo/supressão é o CP-07 no caminho pago e segue pendente no local), Room **v34** aditiva
(`traceJson` D-11, origins `CHAT`/`CHAT_SUMMARY`, proveniência `transport`/`model`), retenção local
até apagar com opt-in explícito (D-06) e UI chat-first. O motor determinístico continua autoridade
de treino/plano/carga e não existe ferramenta de escrita; ajustes reais só pelo fluxo existente
com confirmação/diff/undo. O modo LOCAL não faz chamada de rede.

O [ADR 0099](adr/0099-coach-livre-deepseek-cloud.md) (aceito em 26/12/2026; CP-00b docs concluído;
implementação a partir de CP-03-pre/CP-01) acrescenta o **modo nuvem opcional** com a DeepSeek
via proxy existente **ao lado** do local, sem schema novo e sem mudar motor/ciência/`SPORTS_SCIENCE.md`:

- **Proxy e rota (planejada, CP-03):** `POST /api/v1/coach/livre/chat` em `infra/coach-proxy`,
  autenticada pelo `X-Coach-Token` existente (`COACH_PROXY_TOKEN`, mínimo 32 chars, comparação em
  tempo constante). Rota **DeepSeek-only** (sem fallback Go/OpenRouter), stateless; `DEEPSEEK_API_KEY`
  fica só no servidor e nunca no APK/`BuildConfig`/`install.sh`/log; o app só conhece
  `COACH_PROXY_URL`/`COACH_PROXY_TOKEN`. O servidor fixa `model` (`COACH_LIVRE_MODEL`, default
  `deepseek-flash` — V4.1-Flash-1214), as **15 tools canônicas** de `core:coach-contract`
  (compilado pelo proxy), `tool_choice: "auto"`, `thinking: {"type":"disabled"}` **sempre
  explícito**, `max_tokens` **sempre explícito**, `stream: true` +
  `stream_options.include_usage`, `temperature` fixa e **nunca `top_p` junto de `temperature`** em
  flash non-thinking. Denylist explícita rejeita `deepseek_web_search`, `deepseek_read_url`,
  `user_id`, `safety_check`, `title` e qualquer tool/campo fora do contrato. `reasoning_content`
  nunca é exibido/persistido/encaminhado/logado. Rate limit conta cada rodada; timeouts de
  **inatividade** e **total** são separados; cancelamento do cliente propaga ao upstream; teto de
  custo por resposta DP-20; logs apenas estruturais via `estimateDeepSeekCostUsd` com preço por
  modelo pinado; `finish_reason` oficiais (`stop|tool_calls|length|content_filter|insufficient_system_resource|aborted`)
  mapeados para erro tipado e `usage` lido no último chunk.
- **Contrato app↔proxy (CP-02 concluído; rota em CP-03):** NDJSON, uma linha JSON por evento
  (`text_delta|tool_calls|done|error`; `CoachLivreCloudProtocol` com `usage` incluindo cache hit/miss
  e `finish_reason`/erro tipados; sem `reasoning_content`), lido com `BufferedReader.readLine()` no app
  (sem parser SSE); `done` carrega `finish_reason`, `model` e `usage` (incluindo
  `prompt_cache_hit_tokens`/`prompt_cache_miss_tokens`). Passback exato (`CloudMessage`/
  `CloudPassback`): mensagens apenas `system|user|assistant|tool`; o histórico reenvia `assistant` com
  `tool_calls` **verbatim** (id/nome/`arguments` byte-a-byte) seguido de um `tool` por `tool_call_id`;
  o cliente não envia `model`/`tools`/`thinking`/extensões. O contrato puro já entrega ainda o prompt
  de nuvem (`CLOUD_SYSTEM`, sem nome fixo/local-only), `cloudToolsJson()` completo
  (`additionalProperties:false`, sem `strict`), `CloudContextPlanner` calibrável com snapshot sem
  nome só no fim e `CloudFact`/`CloudGroundingFacts` para o guardião CP-07 (só sucesso das 15 tools
  read-only fundamenta; falhas/truncamento sinalizados).
- **App (CP-04/CP-05/CP-06/CP-07):** interface `CoachLivreAnswerEngine` (eventos atuais +
  `cancel`/`warmUp`/`modelId` e `Done` com a `CoachProvenance` real do motor que respondeu), local
  implementando-a sem mudar comportamento; `DeepSeekCoachLivreEngine` com loop de function calling
  nativo em chamada única (`HttpURLConnection` + `org.json`/builders manuais, sem dependência nova),
  validação `CoachToolArguments` como autoridade final, chamadas paralelas executadas em ordem
  determinística e todas respondidas, `traceJson` D-11, `factsTruncated`, erros tipados.
  `CloudContextPlanner` puro e calibrável (taxa chars/token declarada e ajustada contra `usage`,
  proposta inicial ~32k; snapshot dinâmico só no fim, **sem nome** — nome só via `get_profile`;
  pergunta atual nunca cortada; corte oldest-first; prefixo estável; `CHAT_SUMMARY` contexto-nunca-fato
  e CP-06b condicional só depois do CP-08). `CoachGroundingGuard` puro D-03 (CP-07) com **buffer do
  turno final** (P0-1): texto final só vira `TextDelta` depois da aprovação; texto de rodadas de
  tool nunca é delta visível; delta visível seguido de supressão é proibido; fallback de motor só
  **antes do primeiro delta visível**, depois é erro tipado; TTFT = tempo até o primeiro texto final
  pós-guardião; normaliza equivalências (pace relógio↔segundos, sono `6h47`↔minutos, vírgula/decimal,
  arredondamentos), permite didáticos/`calculate`/números da pergunta, trata `null`≠0; divergência
  → 1 reparo nomeado → supressão por frase com fecho determinístico (vazio → erro tipado/fallback);
  log só com contagens; não pega janela/referente/ferramenta errada (medidos à parte). Roteamento
  `RoutingCoachLivreEngine` AUTO/LOCAL por preferência local versionada (store nomeado, sem schema
  novo; **default LOCAL** de CP-05 até o flip nomeado pós-CP-08 + aceite, P0-2), sonda de
  disponibilidade local sem inferência condenada, divisão explícita do deadline nuvem→local no
  fallback só pré-delta, proveniência real persistida uma vez (`proxy`+modelo retornado vs `local`),
  badge “Na nuvem · DeepSeek”/“No aparelho · Gemma 4 E2B” sem depender do catálogo local,
  `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` não governa o novo roteamento (intocada até CP-09,
  limpeza só com inventário/fatia próprios). Rollback: preferência LOCAL, token/URL vazio ou
  rota/budget desligados no servidor — sem downgrade de schema.
- **Consentimento/privacidade/custo:** modo LOCAL sem rede e sem consentimento v4; modo nuvem exige
  opt-in explícito, versionado e in-app na primeira utilização (DP-16) — recusar mantém LOCAL,
  revogar bloqueia novas chamadas e volta a LOCAL; envio = conversa, pergunta, snapshot sem nome e
  resultados das 15 tools read-only (denylist do gateway permanece escopo de engenharia); retenção
  no provedor **desconhecida** (DP-18); waiver do usuário 0 single-tenant (DP-17; distribuição
  futura reabre revisão legal/PRIVACY/Data Safety e autenticação real); `COACH_PROXY_TOKEN` é
  segredo compartilhado extraível (DP-19; rotação = env no Dokploy + rebuild/reinstalar com token
  novo ou vazio = sem nuvem); teto de custo por resposta no proxy (DP-20) + budget mensal/alerta
  80/100% com bloqueio opcional escopado. Export/delete/reset removem só a cópia local. O soak
  D-05/D-13 foi formalmente cessado em 26/12/2026 e `infra/coach-proxy` permanece produção; o
  legado (`HttpCoachApi`/DTOs/`COACH_LOCAL_ROUTING`) continua compilando até limpeza com
  inventário e fatia próprios (CP-09 ou posterior).


## 7. Persistência

- **Room/SQLite** como fonte de verdade local; versão atual **37** (`MeuCoachDatabase.VERSION`).
- `:core:data` implementa `MeuCoachDatabase` v37 com `ActivityEntity`, `LapEntity`, `SampleBlobEntity`, `ImportJobEntity`, `ActivityAlternateEntity`, `AthleteProfileEntity`, `DailyCheckInEntity`, `DailyMetricsEntity`, `WeeklyPlanEntity`, `PlannedSessionEntity`, `WeeklyPlanRevisionEntity`, `DailyPrescriptionEntity`, `SessionExecutionEntity`, `RaceEventEntity`, `ChatTurnEntity` e `WeatherSnapshotEntity`.
- DAOs separados e repositórios como fronteiras: `ActivityRepository`, `ProfileRepository`, `CheckInRepository`, `DailyMetricsRepository`, `TrainingPlanRepository`, `DailyPrescriptionRepository`, `SessionExecutionRepository`, `RaceEventRepository`, `CoachMemoryRepository` e `UserDataRepository`.
- **Memória do Coach (v22, ADR 0056):** `CoachViewModel` grava somente texto validado e apenas com opt-in; `CoachMemoryRepository` escreve só em `chat_turns` (`COACH` via `recordMessage`/`recordSummary`, `YOU` via `recordYouTurn`) com TTL preguiçoso por `expiresAt` (90 dias para explicação/revisão e turnos `YOU`, 180 para resumos), deduplica `(origin, inputsHash)` e apaga tudo na revogação (em escopo de aplicação). `YOU` nunca entra em prompt (só `intent + slots`). A memória nunca decide carga, pace ou plano; export/delete a incluem. O schema v27 adiciona `transport`/`model` nullable para a proveniência do L3; o L5 passou a preenchê-los em `recordMessage`/`recordSummary` a partir de `CoachProvenance` e a UI mostra “No aparelho”/“Na nuvem”; linhas remotas/legadas sem proveniência ficam `NULL`.
- **Clima (v24, ADR 0079):** `OpenMeteoClient` busca 48 h em `api.open-meteo.com` com o centroide de 2 casas e o fuso IANA, `User-Agent` versionado, timeout de 10 s e sem retry agressivo; HTTP/JSON/arrays inválidos viram um resultado selado indisponível, sem logar coordenadas ou corpo. `WeatherRepository` é cache-first sobre `weather_snapshots`: opt-in desligado retorna `Disabled` sem rede; cache fresco (≤3 h) evita a requisição; pré-preenchimento usa até 6 h; contexto visual usa até 24 h, sempre rotulado; falha de rede usa cache válido ou `Unavailable`. O opt-in explícito fica em `WeatherOptInStore` (`SharedPreferences`, default off); desligar apaga o cache e “apagar tudo” limpa a preferência e a tabela. A hora escolhida é a mais próxima do horário habitual (ou a atual, se ele passou há mais de 60 min), com tolerância de 90 min. `clear()` no opt-out/reset e expurgo de 90 dias no startup/reset; escrita em `Dispatchers.IO`. A tabela nasce vazia, usa `REPLACE` por `(locationKey, validAtEpochSec)` e não é lida pelo motor na P2-07a. Sem rede no caminho crítico; qualquer falha cai no autorreporte. O check-in lê apenas `cached()` (nunca dispara rede), aceita idade ≤6 h e só pré-marca “Está muito calor?” quando a hora escolhida classifica `HOT`; a legenda nomeia a hora/fonte, um toque no switch ou o save vence a previsão, e o override é lembrado por data para uma recomposição não reaplicar. O export JSON inclui `weatherSnapshots` com `validAt`/`fetchedAt` em ISO, fonte/fuso e campos ausentes como `null`; a tabela não guarda dado de saúde e o reset a apaga.
- **Calor previsto (v25, ADR 0080):** `TodayWeatherState` compartilha um único fluxo cache-first (`StateFlow`) entre o card e o motor; só a hora escolhida com idade ≤6 h vira `HeatSignal`, e cache visual (>6 h) fica só como contexto. `TodayViewModel` e `RefreshTodayPrescription` aplicam `HeatPolicy` (check-in salvo vence, inclusive `NONE`; sem check-in a previsão `HOT` preenche; `UNKNOWN` vira ausência); o refresh em background usa só `cached()` e nunca chama a rede. A proveniência aplicada (`heatSource`, horários, temperatura e ponto de orvalho) é gravada em `daily_prescriptions` e exportada como `null` quando ausente. O switch “Correr na esteira hoje” no card do treino é uma preferência por data (`TreadmillHeatOverrideStore`) que suprime apenas o ajuste outdoor da previsão; o autorreporte continua a autoridade. Nada entra em carga, prontidão, volume, plano ou payload do Coach.
- `SampleBlobCodec` `gzip-columnar-v1` para séries temporais; samples decodificados sob demanda (não há série downsampled persistida).
- UUID v7 gerado no cliente para IDs ordenáveis.
- Importação por `ImportCoordinator`/`ImportService` + fila `WorkManager` (`ImportWorker`, `@HiltWorker`); arquivos passam por `ImportStaging` e são copiados para storage privado antes do processamento.
- Atividade, laps e blob são gravados na mesma transação; a lista usa `ActivitySummary` e o detalhe abre `StoredActivity`.
- Exclusão padrão é lógica (`deletedAt`); a lixeira dura 7 dias (`TrashPolicy`), o expurgo roda por clock + `TrashPurgeWorker` e remove linha, filhos, jobs, arquivo bruto e foto/arte (`TrashPurgeCleanup`/`ArtPhotoStore`, ADR 0109). A foto/arte permanece guardada enquanto a atividade está na lixeira e volta ao restaurar; “Apagar definitivamente” na tela Dados usa o mesmo cleanup. Export JSON não inclui foto/arte.
- O export JSON padrão **exclui** atividades na lixeira (e execuções ligadas a elas); `includeTrash = true` é opt-in.
- “Apagar tudo” usa transação + `DataEpochStore` + `DataWriteMutex`: gira a época, cancela importação/saúde/lembretes/story/foto viva/expurgo/download do modelo, limpa banco, staging, avatar, cache, preferências (inclusive falhas de export e notificação/canal da foto viva) e o modelo do Coach offline; Health Connect externo não é tocado (`ADR 0025`, `ADR 0108`).
- Arquivos originais em storage privado do app, referenciados por hash; o arquivo temporário de staging é limpo após o processamento.
- `SharedPreferences`/DataStore apenas para preferências e marcas d'água (tema, unidades, onboarding, tutorial, `firstRun`, `HealthSyncStore`, `DataEpochStore`). O opt-in/estágio/semana/triagem do Começo usa DataStore Preferences (`meucoach_start_to_run`), sem Room v30 na Fase A.
- Migrações exportadas em `core/data/schemas/` e testadas com `MigrationTestHelper` em Robolectric: `1→2` (`deletedAt`), `2→3` (`activity_alternates`), `3→4` (`athlete_profile`), `4→5` (`daily_check_ins`), `5→6` (`daily_metrics`), `6→7` (`weekly_plans`/`planned_sessions`), `7→8` (status/motivo), `8→9` (calor/esteira), `9→10` (nome/avatar), `10→11` (`daily_prescriptions`, `createdOn`, `targetsJson`), `11→12` (`session_executions` + evidência/vínculo/encerramento, com backfill `DONE → LEGACY_UNVERIFIED` e `SKIPPED → CLOSED/USER_SKIPPED`), `12→13` (`version`/hashes do plano + `weekly_plan_revisions`, com hashes legados desconhecidos), `13→14` (fingerprint/checkpoint/proveniência do plano + contexto temporal, com todos os campos novos `NULL` no legado), `14→15` (`race_events` vazia, com `activeKey` único, FK `SET NULL` para `activities` e nenhum backfill de `TrainingGoal`), `15→16` (`completionSource` nullable em `race_events`, com o histórico preservado e `NULL` lido como conclusão explícita anterior), `16→17` (proveniência de calibração em `athlete_profile`: `vdotSource`/`vdotCalibratedAt`/`vdotReferenceDistanceM`/`vdotReferenceDurationSec`, ADR 0036), `17→18` (C4-45: `generatorVersion` com default `'weekly-plan-v6'` em `weekly_plans`; `structureJson`/`qualityKind`/`planDecisionCode`/`planDecisionDetail` em `planned_sessions`; `structureJson`/`qualityBlockReason`/`decisionDetail`/`unlockHint` em `daily_prescriptions`; nada reescrito, desconhecido vira `null`) e `18→19` (ADR 0052: `coach_messages`/`coach_summaries` vazias, sem reescrever treino), `19→20` (ADR 0054: `chat_turns` + backfill com TTL por `expiresAt`, tabelas v19 intactas), `20→21` (ADR 0055: `inputsHash` em `chat_turns` preenchido das tabelas v19, índice único `(origin, inputsHash)`, `coach_messages`/`coach_summaries` removidas), `21→22` (ADR 0056: `origin` nullable em `chat_turns` para o turno `YOU`, schema `22.json`; nenhum treino reescrito), `22→23` (ADR 0070: `preferredTrainingTimeMinutes` nullable em `athlete_profile`; legado `NULL` mantém 07h/18h), `23→24` (ADR 0079: `weather_snapshots` vazia com índices único `(locationKey, validAtEpochSec)` e `fetchedAtEpochSec`; nenhum dado histórico inventado) e `24→25` (ADR 0080: cinco colunas nullable de proveniência do calor em `daily_prescriptions`; nenhuma linha reescrita e legado `NULL`), `25→26` (ADR 0082: `dayPreferencesJson` nullable em `athlete_profile`; legado `NULL` = app escolhe) `26→27` (ADR 0084/L3: `transport`/`model` nullable em `chat_turns`; nenhuma linha reescrita e legado `NULL` = proveniência desconhecida), `27→28` (ADR 0085 F1: `modality`/`modalitySource`/`inclinePercent` em `activities`, `modality`/`modalitySource` em `activity_alternates`, `modality` em `session_executions`; backfill só do que sport/subSport já afirma — `TREADMILL` ou token de esteira → `TREADMILL/PARSER`, `RUNNING`+street/track/trail → `OUTDOOR/PARSER`, resto `UNKNOWN`) e `28→29` (T-28/F-05: `daily_metrics.sleepDurationMin` fora de 180–840 min vira `NULL` — ausente, nunca noite curta; plausíveis e demais métricas intactos, sem mudança de schema lógico) e `29→30` (T-40/ADR 0091: três colunas nullable aditivas em `daily_check_ins` para a dor focal de `R-START-02`, sem backfill — legado `NULL` = não respondido — e sem `fallbackToDestructiveMigration`), `30→31` (T-42/ADR 0092: `lowImpact` em `session_executions`, sem backfill) e `31→32` (T-44/ADR 0093: `recentRunningProblem` nullable em `athlete_profile`, sem backfill — legado `NULL` = não respondido) e `32→33` (ADR 0095: `race_events.distance` TEXT vira `distanceMeters REAL NOT NULL` com backfill de 5000/10000/21097.5/42195 e recriação de índices/FK, preservando os eventos) e `33→34` (ADR 0097/CL-04b: `chat_turns.traceJson TEXT` aditiva nullable para o trace D-11 do Coach Livre; origens `CHAT`/`CHAT_SUMMARY` são strings sem mudança de schema e a retenção D-06 usa a sentinela em `expiresAt`; legado fica `NULL`, sem `fallbackToDestructiveMigration`), `34→35` (ADR 0101: `hasDistance INTEGER NOT NULL DEFAULT 1` em `activities`/`laps`/`activity_alternates`, backfill de `distanceM <= 0.0` para `0`, e `activities.importWarnings TEXT`; sem reconstrução) e `35→36` (ADR 0107: `activities.userRpe`/`userNote`/`userFeedbackAt` nullable, sem backfill — legado `NULL` = sem registro — e sem `fallbackToDestructiveMigration`).
- **Janela semanal (ADR 0070):** `TodayViewModel` persiste a semana seguinte na primeira abertura de domingo (`TodayPreviewGenerator`), sem contá-la como histórico antes de começar; `createdOn <= weekStart` passa a valer como semana inteira em `MesoCycle`/`VolumeProgression`/`TaperBaseline`. `ReminderScheduler` deriva check-in (30 min antes) e treino (15 min antes) de `preferredTrainingTimeMinutes`; sem o campo, mantém 18h/07h. `ReminderWorker` semanal notifica a prévia no domingo às 18h somente se ela já existe. O Hoje marca qualidade futura como condicionada ao check-in e a revisão semanal mostra a próxima semana.
- Backup Android desativado para o banco de saúde; exportação JSON explícita pelo usuário. Restauração de backup não faz parte do MVP (D10); não há round-trip prometido pelo export.

## 8. Health Connect

- `HealthConnectClient` com permissões mínimas: sono, RHR, HRV, SpO2.
- Leitura read-only com paginação; a primeira sincronização cobre 30 dias e as seguintes partem do último sucesso menos 1 dia.
- `HealthSyncService` compartilha a mesma lógica entre o resume do app, a aba Saúde e o `HealthSyncWorker`; o worker roda diariamente via WorkManager como fallback.
- `HealthSyncCoordinator` dispara um sync no resume quando a última leitura bem-sucedida tem mais de 6 h; falta de permissão não abre diálogo e erro de leitura tem backoff de 15 min (`ADR-0021`).
- **Gate de dados (ADR 0048 §2.1, C4-44):** todo ramo terminal do resume/manual estabiliza `HealthSyncGate` (`Ready` = dados assentados, `Failed` = indisponível/permissão/erro/timeout). O plano só nasce com gate assentado (ou timeout de 3 s com `dataIncomplete` explícito); o Hoje mostra “Sincronizando seus dados…” enquanto o gate está aberto.
- O último sync bem-sucedido e a última tentativa ficam em `SharedPreferences` (não são dados de saúde); falhas de permissão/leitura não avançam a marca d'água.
- `Mutex` no serviço impede leitura concorrente entre resume, botão manual e worker.
- **Nunca** tratar ausência como recuperação ruim.
- Aba Saúde com diagnóstico de status, autorização, última leitura, aviso de dados do dia e link direto para o Health Connect.
- Se o Zepp não gravar um tipo, o app mostra "sem dados" e usa fallback (check-in/CSV).
- Em Android < 14, Health Connect pode exigir o app oficial instalado; o app detecta disponibilidade.
- Permissões declaradas no manifest; app usa `ACTION_SHOW_PERMISSIONS_RATIONALE` para a política.

## 9. Backend (Fase 2)

- **Ktor** (Kotlin/JVM) reutilizando `core:model` e `core:domain`.
- **PostgreSQL 17+** com migrações Flyway; sem TimescaleDB no MVP.
- Auth: e-mail + senha com Argon2id, JWT curto + refresh token rotativo; passkeys depois.
- Sync: delta por `updatedAt`, IDs UUID gerados no cliente, atividades imutáveis, conflitos de plano por `last-write-wins` com versão.
- Armazenamento de arquivos: S3-compatible (MinIO local, provedor na VPS).
- Deploy: Docker Compose + Dokploy; TLS via Traefik; backup diário do Postgres.
- **Sem backend no MVP**: o app não depende dele para funcionar.

## 10. Build e CI

- Monorepo Gradle, version catalog, wrapper 9.8.2.
- JDK 17 (AGP exige mínimo 17; Gradle 9.8 suporta até 27).
- `compileSdk 37`, `targetSdk 36`, `minSdk 31` (Android 12+).
- Convenções: Spotless (ktlint) e Detekt bloqueante nos 6 módulos (T-02, desde 13/11/2026; dívida pré-existente no baseline por módulo, REF-01 aberto).
- Kover aplicado a `core:domain` (linhas/branches/instruções) e gate próprio de branches do parser FIT (`verifyParserBranchCoverage`, ≥ 90%).
- CI: `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` + parser golden tests; lint sem erros.
- Testes de UI/screenshot rodam em JVM com Robolectric/Roborazzi; não há `androidTest` nem emulador no CI hoje.
- Releases: APK assinado em GitHub Releases (Fase 2).

## 11. Segurança e privacidade

- Sem SQLCipher/biometria no MVP (decisão do usuário; complexidade desnecessária).
- Banco excluído de backup automático; export/delete explícitos.
- HTTPS obrigatório no sync; certificate pinning não no MVP.
- Tokens no Android Keystore quando o backend existir.
- Sem SDK de analytics/ads.
- Dados de saúde reais nunca no git.
- IA local: modelo em `filesDir/coach/models/<id>/`, fora do backup, com apagar por
  modelo; a resposta local não sai do aparelho; `CoachProvenance` registra
  `local`/`proxy` e a UI mostra o selo. Coach Livre nuvem (ADR 0099, a implementar): envia
  à DeepSeek via proxy stateless, após consentimento DP-16, apenas conversa/snapshot sem
  nome/resultados das 15 tools read-only; chave DeepSeek só no servidor; `COACH_PROXY_TOKEN`
  extraível (single-tenant, DP-19); retenção no provedor desconhecida (DP-18); logs sem
  payload. `docs/PRIVACY.md` é a fonte de privacidade e Data Safety.

## 12. Performance e confiabilidade

- Import de arquivo ≤ 5 MB em < 2 s em device médio (meta; ainda não medida em instrumentado).
- Samples decodificados sob demanda; o detalhe desenha direto da série decodificada. A série downsampled persistida é planejada, não implementada.
- Listas com `LazyColumn` + chaves estáveis.
- Carga e prontidão são derivadas sob demanda a partir do banco; não há worker nem cache persistido por dia (WorkManager cobre importação, lembretes, Health Connect, export aéreo do story, export da foto viva em segundo plano com FGS `dataSync`/notificação própria — ADR 0108 — e expurgo; o replay 3D é foreground por exigir a superfície do MapView — ADR 0077). O export da foto viva é local (sem rede): o worker reconstrói plano/receita/foto via `StoryPlanLoader`/`ArtPhotoStore` e descarta o vídeo como `Stale` se a foto/receita mudou no check de publicação; o controller mapeia `WorkInfo`/`PhotoFilmExportFailureStore` para a UI e cancela o trabalho real em cancelar/editar.
- Sem trabalho de rede no caminho crítico.
- Testes de regressão de performance com Macrobenchmark na Fase 2.

## 13. Modos de falha

| Falha | Comportamento |
|---|---|
| FIT corrompido | Erro claro; a importação falha sem criar atividade; o arquivo pode ser reimportado |
| TCX sem laps | Infere 1 lap; a importação marca confiança baixa |
| GPS ausente | Atividade válida para pace/FC; mapa indisponível |
| Health Connect indisponível | Fallback para check-in/CSV; aviso não bloqueante |
| Sono não sincroniza | Prontidão com confiança parcial; nunca "ruim" |
| Sem dados de HRV | Peso 0 no modelo; confiança menor |
| Blob de samples corrompido | Atividade permanece; samples descartados com aviso |
| App morto durante import | Job persistente; retoma ou marca como falho |
| Carga desconhecida/desatualizada | Qualidade bloqueada; confiança reduzida; texto “dados insuficientes/desatualizados” (`R-DATA-01`) |
| Sessão concluída sem atividade | Diálogo exige vínculo ou “fiz sem registro”; `DONE` sem evidência é rejeitado |
| Reset com worker em voo | Época de dados invalida a leitura/importação; nada é recriado |
| Nuvem DeepSeek/proxy indisponível no Coach Livre (a implementar) | Fallback local antes do primeiro delta visível; depois do primeiro delta, erro tipado; cancelamento não faz fallback; sem persistir parcial |

## 14. Decisões relacionadas

- [ADR-0001](adr/0001-monorepo.md) — monorepo
- [ADR-0002](adr/0002-local-first.md) — local-first
- [ADR-0003](adr/0003-fit-canonical.md) — FIT canônico
- [ADR-0004](adr/0004-deterministic-engine.md) — motor determinístico
- [ADR-0005](adr/0005-health-connect.md) — Health Connect + fallback
- [ADR-0006](adr/0006-no-sqlcipher.md) — sem SQLCipher/biometria no MVP
- [ADR-0007](adr/0007-compose-design-tokens.md) — Compose + tokens de marca
- [ADR-0008](adr/0008-backend-dokploy.md) — Ktor + Postgres + Dokploy
- [ADR-0009](adr/0009-strength-out-of-scope.md) — musculação fora do escopo
- [ADR-0010](adr/0010-availability-hard-cap-progression.md) — disponibilidade como teto
- [ADR-0011](adr/0011-deload-block-anchor.md) — deload ancorado em semanas de plano
- [ADR-0012](adr/0012-story-video.md) — story de treino (Canvas + MediaCodec)
- [ADR-0013](adr/0013-manual-session-swap.md) — troca manual de sessões
- [ADR-0014](adr/0014-incremental-health-sync.md) — sync incremental do Health Connect
- [ADR-0015](adr/0015-story-video-map.md) — mapa real no story (OSM + MapLibre)
- [ADR-0016](adr/0016-daily-metrics-merge.md) — mescla de métricas por campo
- [ADR-0018](adr/0018-story-export-background.md) — story em segundo plano
- [ADR 0101](adr/0101-distancia-ausente-avisos-importacao-export-redigido.md) — distância ausente explícita, avisos do parser persistidos e export redigido
- [ADR 0102](adr/0102-leitura-da-corrida-e-insights-por-amostras.md) — leitura unificada da corrida e insights por amostras
- [ADR 0106](adr/0106-vincular-corrida-importada-a-treino-do-plano.md) — vínculo histórico same-day de corrida importada a treino do plano (preview/undo)
- [ADR 0107](adr/0107-rpe-nota-corrida-importada.md) — RPE/nota do usuário em corrida importada (registro somente leitura) e preservação do RPE manual
- [ADR 0108](adr/0108-export-foto-viva-em-segundo-plano.md) — export da foto viva em segundo plano (WorkManager/FGS)
- [ADR 0109](adr/0109-foto-arte-na-lixeira-ate-expurgo.md) — foto/arte permanece na lixeira até o expurgo definitivo
- [ADR-0019](adr/0019-story-camera-projection.md) — câmera 3D no story
- [ADR-0020](adr/0020-health-top-level-destination.md) — Saúde como destino principal
- [ADR-0021](adr/0021-health-sync-on-resume.md) — sync automático no resume
- [ADR-0022](adr/0022-deterministic-time-and-week.md) — tempo determinístico, fuso e virada de dia/semana
- [ADR-0023](adr/0023-weekly-plan-vs-daily-prescription.md) — plano como intenção e prescrição diária como autoridade
- [ADR-0024](adr/0024-completion-evidence.md) — conclusão com evidência e estados próprios
- [ADR-0025](adr/0025-deletion-retention-reset.md) — lixeira de 7 dias, reset imediato e época de dados
- [ADR-0026](adr/0026-load-coverage-quality-eligibility.md) — cobertura de carga, ACWR desconhecido e elegibilidade de qualidade
- [ADR-0028](adr/0028-versioned-plan-replanning.md) — replanejamento versionado e sugerido da semana
- [ADR-0030](adr/0030-race-event-and-weekly-taper.md) — evento de prova, autoridade diária e taper
- [ADR-0031](adr/0031-profile-planning-fingerprint.md) — fingerprint de planejamento e aceite atômico
- [ADR-0032](adr/0032-race-autocompletion-and-target-projection.md) — auto-conclusão da prova e projeção da meta
- [ADR-0033](adr/0033-planned-vs-executed-comparison.md) — comparação planejado × executado
- [ADR-0034](adr/0034-weekly-review-consolidation.md) — revisão semanal determinística
- [ADR-0035](adr/0035-tier-b-calibration-estimates.md) — estimativas Tier B da calibração
- [ADR-0036](adr/0036-race-time-prediction-vdot-riegel.md) — previsão de prova por VDOT/Riegel
- [ADR-0037](adr/0037-post-race-recovery.md) — recuperação pós-prova e janela por distância
- [ADR-0038](adr/0038-volume-progression-from-completed.md) — progressão de volume a partir do concluído
- [ADR 0051](adr/0051-ia-coach-proxy.md) — proxy stateless do IA Coach
- [ADR 0052](adr/0052-ia-coach-memory-schema-v19.md) — memória local do IA Coach, schema v19 e TTL
- [ADR 0063](adr/0063-coach-open-answers.md) — conversa aberta do Coach com fatos fechados
- [ADR 0064](adr/0064-workout-reminder-day-authority.md) — lembrete fiel à prescrição do dia
- [ADR 0065](adr/0065-quality-target-by-kind.md) — alvo da qualidade por `QualityKind`
- [ADR 0066](adr/0066-taper-three-week-average.md) — taper pela média de 3 semanas
- [ADR 0067](adr/0067-beginner-long-run-ramp.md) — rampa do longão do iniciante
- [ADR 0068](adr/0068-quality-long-run-adjacency-across-weeks.md) — adjacência qualidade × longão entre semanas
- [ADR 0069](adr/0069-beginner-taper-strides.md) — strides `EASY` no taper do iniciante
- [ADR 0070](adr/0070-weekly-planning-window-and-reminders.md) — janela de planejamento semanal, prévia da próxima semana e lembretes ancorados no treino
- [ADR 0071](adr/0071-content-vocabulary-and-voice.md) — vocabulário, voz e estados padronizados no texto de usuário (docs-only)
- [ADR 0077](adr/0077-live-3d-replay.md) — replay 3D ao vivo (MapView texture mode + câmera de perseguição)

> Não existe ADR-0017; a numeração 0016 → 0018 é intencional e preservada. O ADR 0027 (sessão guiada) segue proposto e fora do MVP; `GUIDED` não é contrato desta fase. O índice completo está em `DECISIONS.md`.

## 15. Perguntas abertas

- Widgets: Glance na Fase 2; quais métricas expor?
- Sync: conflito de plano quando o usuário edita offline em dois dispositivos.
- Export Zepp: mapear o schema real quando o pacote chegar.
