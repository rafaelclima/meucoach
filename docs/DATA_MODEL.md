# DATA_MODEL.md — MeuCoach

**Versão:** 2.22 · **Data:** 28/12/2026 · ADRs 0106/0107 (PRD-04/PRD-08) implementados: schema **v36** aditivo — `activities.userRpe` (`INTEGER` nullable, 1–10), `activities.userNote` (`TEXT` nullable, trim, máximo 200 chars) e `activities.userFeedbackAt` (`INTEGER` epoch ms nullable, só com RPE ou nota), com `MIGRATION_35_36` apenas `ALTER TABLE ... ADD COLUMN` (sem reconstrução, sem backfill, legado `NULL`, sem `fallbackToDestructiveMigration`); `StoredActivity`/`ActivityRepository.updateUserFeedback` validam e preservam o resto da linha, e o export JSON ganha `userRpe`/`userNote`/`userFeedbackAt`/`userFeedbackProvenance` (`USER` ou `null`). RPE/nota da atividade é registro somente leitura do atleta, **não** entra em sRPE/carga (ADR 0039 intocado; sRPE segue só em `session_executions.rpe`), a comparação usa fallback `execution?.rpe ?: activity.userRpe` e a correção `MANUAL → ACTIVITY` preserva o RPE manual. Vínculo histórico explícito same-day (`date <= today`, qualquer semana existente do plano; ADR 0106) usa `LinkImportedActivityToSession` + undo transacional no repositório, sem schema nem regra de UI. Motores/prescrição/hash/regra fisiológica intactos. **Versão anterior:** 2.21 · **Data:** 27/12/2026 · ADR 0101 (Fase 1B — DAD-02/DAD-11/PRV-02) implementado: schema **v35** aditivo — `activities.hasDistance`/`laps.hasDistance`/`activity_alternates.hasDistance` (`INTEGER NOT NULL DEFAULT 1`, backfill de linhas legadas com `distanceM <= 0.0` para `0`; o antigo `0.0` era o sentinela de ausência dos parsers) e `activities.importWarnings TEXT` (array JSON de avisos do parser em pt-BR, legado `NULL`); `MIGRATION_34_35` testada em cadeia e dedicada, sem `fallbackToDestructiveMigration`. Distância ausente passa a ser `null` no modelo canônico (`ImportedActivity.distanceM`/`ActivityLap.distanceM: Double?`) e flag explícita no read model (`ActivitySummary.hasDistance`; placeholder `0.0` não é medição); gateway do Coach expõe `distanceM: Double?`; export JSON redige `sourceId`/`sourceFileSha256`/`deviceName`/`rawFilePath`/`fileName`/`sha256` para `null` (chaves preservadas), exporta `distanceM: null` + `hasDistance=false` quando ausente e inclui `importWarnings`. Motores/prescrição/hash/regra fisiológica intactos. **Versão anterior:** 2.20 · **Data:** 22/12/2026 · ADR 0095 implementado: schema **v33** — `race_events.distance` (TEXT enum) substituído por `distanceMeters REAL NOT NULL` com backfill dos quatro nomes legados (5.000 / 10.000 / 21.097,5 / 42.195 m) e recriação de índices/FK (`MIGRATION_32_33`, testada em cadeia 1→33 e dedicada 32→33; sem `fallbackToDestructiveMigration`); eventos customizados de 1 a 42,2 km preservam metros exatos e o export adiciona `distanceMeters` (mantendo `distance` derivado). Regras de treino seguem `RaceDistanceClass` (arredondamento conservador). Motores `weekly-plan-v20`/`daily-prescription-v14` intactos. **Versão anterior:** 2.19 · **Data:** 20/12/2026 · T-44/ADR 0093 implementado (P1-4): schema **v32** aditivo — coluna `recentRunningProblem` nullable em `athlete_profile` (migração `MIGRATION_31_32`, sem backfill: legado `NULL` = não respondido; cadeia 1→32 e dedicada 31→32 testadas; sem `fallbackToDestructiveMigration`); export inclui o campo com `null` explícito e o reset apaga a linha do perfil pelo caminho existente. O campo é contexto/copy da prescrição diária (`R-SAFE-04`), fora de fingerprint/hash/decisão numérica; peso/altura seguem só descritivos, sem `BodyMeasurement`/`WeightRecord` (T-45 não antecipada). Motores atuais `weekly-plan-v20`/`daily-prescription-v14` intactos. **Versão anterior:** 2.18 · **Data:** 20/12/2026 · T-42/ADR 0092 implementado (P1-2): schema **v31** aditivo — coluna `lowImpact INTEGER NOT NULL DEFAULT 0` em `session_executions` (migração `MIGRATION_30_31`, sem backfill: legado é corrida, nunca caminhada retroativa; cadeia 1→31 e dedicada 30→31 testadas; sem `fallbackToDestructiveMigration`); export inclui o campo por execução e o reset apaga as linhas pelo caminho existente. O marcador `lowImpact` da estrutura prescrita do dia também viaja no `structureJson` JSON existente (sem coluna). Motor atual grava `weekly-plan-v20`; prescrição diária `daily-prescription-v14`. **Versão anterior:** 2.17 · **Data:** 20/12/2026 · T-41/P1-1 (somente docs/ADR): ADR 0087 mantido sem diferenciação por IMC (M-11 reafirmado pelo usuário 0 em 20/12/2026) — `weightKg`/`heightCm` seguem opcionais e apenas descritivos, fora de prescrição/calibração/fingerprint/hash e de qualquer decisão (dose, roteamento, pace, FC, zonas, calor); `BodyMeasurement`/`WeightRecord` seguem **planejados** (tabela não existe) e qualquer uso em decisão exigiria ADR novo/emenda aceita com tarefa separada (T-41b, condicional) — T-45 não antecipada. Schema **v30** e motor `weekly-plan-v20` inalterados; nenhuma coluna/migração/tabela nova. **Versão anterior:** 2.16 · **Data:** 20/12/2026 · T-40/ADR 0091 implementado (P0-3b): schema **v30 implementado** — três colunas nullable aditivas em `daily_check_ins` (`painLevel0to10`, `gaitAltered`, `painWorseNextDay`) para `R-START-02`, `MIGRATION_29_30` sem backfill (legado `NULL`) e sem `fallbackToDestructiveMigration`, cadeia 1→30 e dedicada 29→30 testadas; export com `null` explícito e reset pelo caminho existente. Motor atual grava `weekly-plan-v20`. **Versão anterior:** 2.15 · **Data:** 20/12/2026 · T-39/ADR 0091 aceito (P0-3a, somente docs): schema v30 especificado, não implementado; schema vigente v29. Motor atual `weekly-plan-v19`. **Versão anterior:** 2.14 · **Data:** 20/12/2026 · T-38/ADR 0090 (P0-2): ponte pós-Começo derivada de `graduatedOn` (DataStore do `StartToRunStore`, chave `graduatedOn` ISO `yyyy-MM-dd`, gravada só na formatura; export local inclui o campo nullable); motor atual `weekly-plan-v19`; schema v29 sem mudança (nenhuma coluna/migração; v30 reservado para a T-40). **Versão anterior:** 2.13 · **Data:** 20/12/2026 · T-37/ADR 0090 (P0-1): dose inicial para `NO_HISTORY` sem peso (`R-PLAN-15`, tetos 110/160/200 min/semana por experiência via `fitToVolume`); motor atual `weekly-plan-v18`; schema v29 sem mudança (nenhuma coluna/migração). `weightKg`/`heightCm` seguem opcionais e apenas descritivos; `BodyMeasurement`/`WeightRecord` continuam **planejados** (tabela não existe). **Versão anterior:** 2.12 · **Data:** 20/12/2026 · T-36/ADR 0090 (docs-only): `weightKg`/`heightCm` são opcionais e apenas descritivos; `BodyMeasurement`/`WeightRecord` continuam **planejados** (tabela não existe) e não há histórico de peso no app; schema v29 e motor `weekly-plan-v17` inalterados. **Versão anterior:** 2.11 · **Data:** 19/12/2026 · T-28/F-05: schema v29 (`MIGRATION_28_29`) limpa `daily_metrics.sleepDurationMin` legado fora de 180–840 min para `NULL`, sem mudança de schema lógico; sono ausente hoje = ausente e leituras de prontidão/revisão aplicam a faixa; motor atual segue `weekly-plan-v17`. **Versão anterior:** 2.10 · **Data:** 19/12/2026 · T-26/F-02: motor atual `weekly-plan-v17` (composição da semana da prova, ADR 0088); sem mudança de schema. **Versão anterior:** 2.9 · **Data:** 19/12/2026 · T-25/F-01: motor atual `weekly-plan-v16` (taper sem inversão, ADR 0066 §7); sem mudança de schema. **Versão anterior:** 2.8 · **Data:** 17/12/2026 · T-11: diagrama ER sem as tabelas removidas na v21 (memória em `chat_turns`) e motor atual `weekly-plan-v15`; checagem automática em CI (`tools/check_docs.py`). **Versão anterior:** 2.7 · **Data:** 11/12/2026 · ADR 0085 F1: `modality`/`modalitySource`/`inclinePercent` em `activities` (schema v28, backfill só do declarado; resto `UNKNOWN`), modalidade em alternates/execuções, export aditivo. L3/ADR 0084: `transport`/`model` nullable em `chat_turns` (schema v27; legado `NULL` = proveniência desconhecida), export aditivo; a migração 26→27 é aditiva e testada. Mantém `dayPreferencesJson` (v26, ADR 0082), a proveniência do calor (v25, ADR 0080), o forecast/opt-in do clima e a distinção entre persistido e derivado.

## 1. Convenções

- **Unidades internas:** SI. Distância em metros, duração em segundos, pace em s/km, FC em bpm, massa em kg, altura em cm, potência em watts, temperatura em °C.
- **Tempo:** persistir UTC (`Instant`) + `zoneId` + `localDate` derivada para agregações diárias. No Room, `Instant` vira `INTEGER` (epoch ms) e `LocalDate` vira `TEXT` ISO; as tabelas usam o tipo lógico.
- **IDs:** UUID v7 gerados no cliente (ordenáveis por tempo), exceto entidades derivadas que usam chave natural (`localDate`, `activityId + lapIndex`).
- **Dinheiro/medidas:** `Double` para métricas fisiológicas; `Long` para contadores; nunca `Float` em persistência.
- **Nulos:** ausência de dado é `null`, nunca `0`. `0` é um valor medido.
- **Proveniência:** toda entidade importada tem `source`, `sourceId`, `importedAt`, `parserVersion`.
- **Soft delete:** `deletedAt` apenas em atividades; a lixeira dura 7 dias (`ADR 0025`). Métricas, check-ins e planos não têm soft delete. A foto/arte privada da atividade (`files/art_photo/`, fora do Room) permanece guardada durante a lixeira e só é removida no expurgo definitivo/reset (`ADR 0109`).
- **Persistido × derivado:** o Room guarda perfil, atividades/laps/samples, jobs, check-in, métricas diárias, planos/sessões, prescrições, execuções, eventos de prova, a memória opcional do Coach e o cache de clima (`weather_snapshots`). Prontidão, carga, recomendações e histórico são **calculados em memória** a partir desses dados e não têm tabela própria.
- **Versionamento:** `schemaVersion` em `Room`; `engineVersion` em prescrições; `evidenceVersion`/IDs no registro de evidências textuais (não persistido em tabela).

## 2. Diagrama

```mermaid
erDiagram
    ATHLETE_PROFILE ||--o{ ACTIVITY : has
    ATHLETE_PROFILE ||--o{ DAILY_METRICS : has
    ATHLETE_PROFILE ||--o{ CHECK_IN : has
    ATHLETE_PROFILE ||--o{ WEEKLY_PLAN : follows
    ACTIVITY ||--o{ LAP : contains
    ACTIVITY ||--o{ SAMPLE_BLOB : has
    ACTIVITY ||--o{ ACTIVITY_ALTERNATE : has
    WEEKLY_PLAN ||--o{ PLANNED_SESSION : contains
    PLANNED_SESSION ||--o| ACTIVITY : completed_by
    PLANNED_SESSION ||--o| SESSION_EXECUTION : proved_by
    DAILY_PRESCRIPTION }o--o| PLANNED_SESSION : adjusts
    DAILY_PRESCRIPTION }o--o| DAILY_PRESCRIPTION : supersedes
    IMPORT_JOB ||--o{ ACTIVITY : imports
    CHAT_TURNS {
        string id PK
        string role
        string origin
        string inputsHash
        long createdAt
        long expiresAt
    }
```

> A memória do Coach vive em `chat_turns` (v21, ADR 0055, que unificou as antigas tabelas de mensagens/resumos removidas nesta versão); é opcional, sem FK com treino, e fica fora do agregado de planejamento.

> O feedback do usuário na corrida (`userRpe`/`userNote`/`userFeedbackAt`) vive na própria `ACTIVITY` (v36, ADR 0107); não cria tabela nem FK e não é carga.

> `READINESS`, `RECOMMENDATION`, `EVIDENCE` e `SESSION_FEEDBACK` aparecem em versões antigas do diagrama, mas **não são tabelas**: prontidão/carga são calculadas por data e as evidências vivem em `docs/SPORTS_SCIENCE.md` + `ExplanationCatalog.kt`.

## 3. Entidades principais

### 3.1 `AthleteProfile` (singleton local; multi-perfil na Fase 2)

| Campo | Tipo | Notas |
|---|---|---|
| `id` | UUID | |
| `name` | String? | nome exibido no onboarding/avatar |
| `avatarPath` | String? | cópia local em `filesDir/profile` |
| `birthDate` | LocalDate | idade derivada |
| `sex` | enum | `FEMALE`, `MALE`, `OTHER`, `UNSPECIFIED` |
| `heightCm` | Double? | opcional, apenas descritivo; não entra em prescrição/calibração nem em qualquer decisão (ADR 0090; ADR 0087 M-11 reafirmado na T-41) |
| `weightKg` | Double? | atual, opcional e apenas descritivo; não entra em prescrição/calibração nem em qualquer decisão (ADR 0090; ADR 0087 M-11 reafirmado na T-41). Histórico em `BodyMeasurement` é **planejado** — a tabela não existe |
| `restingHr` | Int? | informado ou derivado |
| `maxHrObserved` | Int? | **observado**, nunca 220-idade |
| `lthr` | Int? | limiar de FC |
| `thresholdPaceSecPerKm` | Int? | pace de limiar |
| `vdot` | Double? | Daniels |
| `experience` | enum | `BEGINNER`, `INTERMEDIATE`, `ADVANCED` |
| `treadmillAccess` | Boolean | alternativa de qualidade por velocidade/inclinação |
| `recentRunningProblem` | Boolean? | **Implementado (ADR 0093/T-44, schema v32):** problema/lesão de corrida relatado nos últimos 3 meses (`NULL` = não respondido, nunca “não”); só contexto/copy de cautela na prescrição diária (`R-SAFE-04`), nunca gate nem entrada de fingerprint/hash |
| `weeklyAvailability` | JSON | dias + minutos por dia |
| `dayPreferences` | JSON (`dayPreferencesJson`, nullable) | preferência soft de dias (longão + até 2 fortes); `NULL` = app escolhe (A1, ADR 0082) |
| `preferredTrainingTimeMinutes` | Int? | horário habitual local em minutos desde a meia-noite; `NULL` mantém 07h/18h nos lembretes (ADR 0070) |
| `goal` | JSON | tipo, prova, data, distância, tempo alvo |
| `timezone` | String | IANA |
| `city` / `lat` / `lon` | String? / Double? / Double? | catálogo fixo de cidades (centroide com 2 casas); clima e horário |
| `units` | enum | `METRIC` (padrão) |
| `createdAt` / `updatedAt` | Instant | |

### 3.2 `Activity`

| Campo | Tipo | Notas |
|---|---|---|
| `id` | UUID | |
| `source` | enum | `FIT`, `TCX`, `GPX`, `HEALTH_CONNECT`, `MANUAL` |
| `sourceId` | String? | file_id/serial ou record ID |
| `sourceFileSha256` | String? | dedup |
| `sport` | enum | `RUNNING`, `TREADMILL`, `WALKING`, `OTHER` |
| `subSport` | String? | `street`, `treadmill`, `trail` |
| `modality` | enum | `OUTDOOR`, `TREADMILL`, `UNKNOWN` (ADR 0085; `UNKNOWN` = não afirmado) |
| `modalitySource` | enum? | `PARSER`, `USER`; `null` quando `UNKNOWN` sem declaração |
| `inclinePercent` | Double? | inclinação média declarada (%) da esteira; `null` = desconhecida, nunca 0 |
| `startTimeUtc` | Instant | |
| `zoneId` | String | |
| `localDate` | LocalDate | derivada do fuso do perfil na importação |
| `durationSec` | Int | elapsed |
| `movingTimeSec` | Int? | |
| `distanceM` | Double | placeholder `0.0` quando `hasDistance=false`; nunca exibir como medição (o modelo canônico usa `null`, ADR 0101) |
| `hasDistance` | Boolean | v35; `false` = arquivo sem distância (nunca `0.0` como medição); legado `distanceM <= 0.0` fez backfill para `false` |
| `importWarnings` | String? | v35; array JSON de avisos do parser em pt-BR (até 20 × 300 chars, sem serial/caminho/código técnico); `NULL` legado = sem avisos |
| `userRpe` | Int? | v36 (ADR 0107/PRD-08); RPE declarado pelo usuário, 1–10 quando presente; `NULL` = sem registro; registro somente leitura, não entra em sRPE/carga (ADR 0039) |
| `userNote` | String? | v36 (ADR 0107/PRD-08); nota curta do usuário, `trim`, máximo 200 caracteres, vazia → `NULL`; texto livre local, nunca enviado a LLM/rede |
| `userFeedbackAt` | Instant? | v36 (ADR 0107/PRD-08); epoch ms do registro; presente somente quando há `userRpe` ou `userNote` |
| `avgPaceSecPerKm` | Double? | derivado |
| `bestPaceSecPerKm` | Double? | |
| `avgHr` / `maxHr` | Int? | |
| `avgCadenceSpm` / `maxCadenceSpm` | Int? | normalizado para passos/min |
| `avgPowerW` / `maxPowerW` | Int? | quando disponível |
| `avgStepLengthM` | Double? | quando disponível |
| `elevationGainM` / `lossM` | Double? | |
| `calories` | Int? | |
| `trainingEffectAerobic` / `Anaerobic` | Double? | do Zepp, apenas referência |
| `trainingLoadPeak` | Double? | do Zepp, apenas referência |
| `deviceName` | String? | proveniência do dispositivo |
| `rawFilePath` | String? | arquivo original |
| `parserVersion` | String | |
| `importedAt` | Instant | |
| `deletedAt` | Instant? | soft delete |

**Índices:** `startTimeUtc`, `(sport, startTimeUtc)`, `sourceFileSha256` (unique quando não nulo).

### 3.2.1 `ActivityAlternate`

| Campo | Tipo |
|---|---|
| `id` | UUID (PK) |
| `activityId` | UUID (FK, cascade) |
| `source` | enum (`FIT`, `TCX`, `GPX`, `HEALTH_CONNECT`, `MANUAL`) |
| `sourceId` / `sourceFileSha256` | String? |
| `rawFilePath` | String? |
| `parserVersion` | String |
| `importedAt` | Long |
| `sampleCount` / `durationSec` | Int |
| `distanceM` | Double |
| `hasDistance` | Boolean (v35; `false` = `distanceM` é placeholder `0.0`; backfill `distanceM <= 0.0`) |

Guarda os formatos que descrevem uma atividade já canônica. `sourceFileSha256` é único quando presente; a atividade principal é escolhida por riqueza (FIT > TCX > GPX) e os demais viram alternates.

### 3.3 `Lap`

| Campo | Tipo |
|---|---|
| `activityId` | UUID (FK) |
| `lapIndex` | Int |
| `startTimeUtc` | Instant? |
| `durationSec` | Int |
| `distanceM` | Double |
| `hasDistance` | Boolean (v35; `false` = `distanceM` é placeholder `0.0`; backfill `distanceM <= 0.0`) |
| `avgHr` / `maxHr` | Int? |
| `avgPaceSecPerKm` | Double? |
| `avgCadenceSpm` | Int? |
| `avgPowerW` | Int? |
| `elevationGainM` | Double? |

Chave: `(activityId, lapIndex)`.

### 3.4 `SampleBlob` — séries temporais

Séries de 1 Hz podem gerar milhões de pontos. Estratégia:

- **Blob comprimido** por atividade (`gzip-columnar-v1`), com cabeçalho de versão, contagem e máscara de colunas.
- Colunas: `tOffsetSec`, `lat`, `lon`, `altitudeM`, `speedMps`, `hr`, `cadenceSpm`, `powerW`, `stepLengthM` e `developerFields`.
- Cada coluna opcional tem flags de presença por amostra; ausência continua `null`, nunca vira `0`.
- `SampleBlob(activityId, version, encoding, bytes, sampleCount, startTimeUtc)`.
- Timestamps não são duplicados no blob: `startTimeUtc + tOffsetSec` reconstrói o instante de cada sample.
- Limites de segurança do codec: 5 milhões de samples e 128 MB de payload descomprimido.
- **Série downsampled** (10 s) para gráficos rápidos ainda não está implementada; o detalhe do P0-09 decodifica a série sob demanda até existir uma `SampleSeries`.
- Teste de round-trip obrigatório; corrupção, versão desconhecida ou encoding inválido ⇒ atividade permanece, samples são descartados e a abertura retorna `sampleWarning`.

### 3.5 `DailyMetrics`

| Campo | Tipo | Fonte |
|---|---|---|
| `date` | LocalDate | PK |
| `sleepDurationMin` | Int? | Health Connect/CSV |
| `restingHeartRate` | Double? | Health Connect/CSV |
| `hrvRmssdMs` | Double? | Health Connect/CSV |
| `spo2Avg` | Double? | Health Connect/CSV |
| `source` | enum | `HEALTH_CONNECT`, `CSV`, `MANUAL` |
| `createdAt` / `updatedAt` | Long (epoch ms) | escrita local |

Campos planejados (eficiência do sono, estágios, passos, estresse) ainda não
foram implementados; ausentes ficam `null`, nunca `0`. Um dia pode reunir
campos de mais de uma fonte: a mescla por campo segue o `ADR-0016`, e `source`
guarda a fonte dominante (`MANUAL` > `HEALTH_CONNECT` > `CSV`). O sono pertence
à data local de acordar; duração fora de 180–840 min é lida como ausente
(`ADR 0049` §11/`R-DATA-02`) e a migração `28→29` anula o legado fora da faixa.

### 3.6 `CheckIn`

| Campo | Tipo | Escala |
|---|---|---|
| `date` | LocalDate | PK |
| `sleepQuality` | Int | 1–5 |
| `fatigue` | Int | 1–5 |
| `soreness` | Int | 1–5 |
| `stress` | Int | 1–5 |
| `illnessOrInjury` | Boolean | sinal de alerta |
| `heatLevel` | enum | `NONE`, `HOT` (autorreporte; o clima previsto usa `WeatherHeat` separado e não é persistido no check-in) |
| `painLevel0to10` | Int? | **Implementado (ADR 0091/T-40, schema v30):** dor em um ponto específico 0–10; `NULL` = não respondido, nunca 0 |
| `gaitAltered` | Boolean? | **Implementado (ADR 0091/T-40, schema v30):** passada alterada por causa da dor; `NULL` = não respondido |
| `painWorseNextDay` | Boolean? | **Implementado (ADR 0091/T-40, schema v30):** dor piorou no dia seguinte ao último treino; `NULL` = não respondido |
| `createdAt` / `updatedAt` | Long (epoch ms) | escrita local |

O check-in alimenta o **Hooper index** e o modelo de prontidão mesmo sem wearable. `sleepHours`, `mood` e `notes` aparecem em versões antigas do documento, mas **não são persistidos**; sono em horas vem de `DailyMetrics`/Health Connect.

**Dor/tolerância (`R-START-02`, ADR 0091, implementado na T-40):** os três campos acima estão no schema v30 (aditivo, defaults `NULL`, migração 29→30 sem `fallbackToDestructiveMigration` e sem backfill — legado é não respondido; cadeia 1→30 e dedicada 29→30 testadas). São opcionais e fora do Hooper/score de prontidão: `soreness` segue só no componente subjetivo e `soreness=5` isolado não dispara a regra. O export inclui os três campos nullable por check-in (null explícito) e o reset apaga as linhas de `daily_check_ins` (`deleteAllData` + época), sem store novo.

### 3.7 `Readiness` — **derivado, sem tabela**

| Campo | Tipo |
|---|---|
| `score` | Int 0–100 |
| `level` | `GREEN`, `AMBER`, `RED` |
| `confidence` | `HIGH`, `MEDIUM`, `LOW` |
| `components` | `Map<ReadinessComponent, Int>` (subjetivo, sono, HRV, RHR) |
| `missing` | `Set<ReadinessComponent>` |
| `flags` | `Set<ReadinessFlag>` (`ILLNESS_OR_INJURY`, `SHORT_SLEEP`, `RESTING_HEART_RATE_ELEVATED`, `NO_QUALITY`, `INSUFFICIENT_DATA`) |

`ReadinessResult` é calculado em memória a partir de `daily_check_ins` + `daily_metrics` e do histórico de carga. O histórico de 14 dias é reconstruído por data (`ReadinessHistoryCalculator`); não existe entidade `Readiness`, `Recommendation` nem `RecommendationRule` no Room. A decisão auditável do dia fica em `daily_prescriptions` (§3.8.3).

### 3.8 `WeeklyPlan` / `PlannedSession`

`WeeklyPlan`: `weekStart` (PK), `createdAt`, `createdOn` (data de criação usada para cortar a adesão), `confidence`, `rationale`, `weeklyMinutes`, `longRunMinutes`, `qualityCount`, `ruleIdsJson`, `evidenceIdsJson`, `version` (começa em 1), `revisionReason`, `revisedAt`, `inputsHash`, `availabilityHash`, `generatedFromFingerprintVersion`, `generatedFromFingerprint`, `generatedFromProfileSnapshotJson`, `lastEvaluatedFingerprintVersion`, `lastEvaluatedFingerprint`, `temporalContextHash` e `generatorVersion` (schema v18, default de coluna `'weekly-plan-v6'` para o legado; o motor atual grava `weekly-plan-v23`; C4-46/C4-53/ADR 0065/ADR 0066–0069/ADR 0088/ADR 0090). `createdAt`/`createdOn` são da primeira gravação e não mudam em re-save; `revisedAt` marca a última revisão aceita (FR-413/C4-60). Não há `startDate`/`endDate`/`goalType`/`status` na tabela; o objetivo vem do perfil. `inputsHash`/`availabilityHash`/campos de fingerprint nulos significam histórico desconhecido (planos migrados de v12/v13), nunca hash inventado. `generatedFrom*` é proveniência; `lastEvaluated*` é o checkpoint de avaliação e pode avançar em `NoChange` sem incrementar versão (ADR 0031). O snapshot JSON usa apenas a allowlist (experiência, pace de limiar, LTHR, esteira e objetivo suportado). Disponibilidade temporária e `ReplanIntent` da IA Coach 3.3-B **não** têm coluna: vivem só no input da avaliação e são revalidados no aceite; `availabilityHash` continua sendo o baseline do perfil.

`PlannedSession`: `id`, `weekStart`, `date`, `type` (`EASY`, `LONG`, `QUALITY`, `REST`), `title`, `durationMin`, `targets` (JSON: zona, pace, FC, distância e RPE), `status` (`PLANNED`, `DONE`, `CLOSED`), `skipReason`, `completedAt`, `completionEvidence` (`ACTIVITY`, `GUIDED`, `MANUAL`, `LEGACY_UNVERIFIED`), `executionId?`, `activityId?`, `closureReason?` (`REST_PRESCRIBED`, `ILLNESS_OR_INJURY`, `USER_SKIPPED`, `MISSED`, `PLAN_REPLACED`), `closedAt?`, `rationale`, IDs de regra/evidência, `structureJson?` (codec versionado `WorkoutStructureJson`, C4-14), `qualityKind?` (`FARTLEK`, `INTERVALS`, `TEMPO`, `HILLS`, `STRIDES_ONLY`, `RACE_PACE`; só em `QUALITY`), `planDecisionCode?`/`planDecisionDetail?` (`PlanDecisionReason` + detalhe; C4-45). No domínio, `structure?` carrega o `WorkoutStructure` executável (aquecimento, blocos, recuperações e volta à calma; C4-14); as quatro colunas chegam no schema v18 (C4-45) e linhas antigas/export antigo decodificam como `null`.

Uma semana futura pode ser persistida no domingo como prévia (ADR 0070). Nesse caso `createdOn` é a data real da geração (domingo), anterior ao `weekStart`; a semana só entra em adesão/volume/mesociclo quando começa, e `createdOn <= weekStart` é lido como “criada a tempo” — não como semana nascida no meio.

O catálogo de sessões é `SessionLibrary` (domínio puro): `qualityTemplates(phase, level, distance)` e `easyTemplates(phase, level, includeIntroFartlek)` devolvem `SessionTemplate` com `qualityKind`, IDs de regra/evidência e `structure` canônica. Em qualidade, `structure` é obrigatória; `INTRO_FARTLEK` e os strides de dia fácil são `EASY`, com `qualityKind=null` e estrutura própria (C4-15). O gerador consome `qualityRotation` e preenche `qualityKind`/`structure` no plano em memória (C4-17); a projeção legada `templates(...)` foi removida. As colunas `structureJson`/`qualityKind`/`planDecisionCode`/`planDecisionDetail` e o round-trip chegam com o schema v18 (C4-45); o export `PlanJson` desses campos fica para C4-50.

Regras do `ADR 0024`:

- `DONE` só existe com evidência; o modelo rejeita a construção sem ela.
- `CLOSED` só existe com motivo; descanso, doença e plano substituído não contam como falha de adesão.
- Uma atividade e uma sessão são 1:1: índices únicos em `planned_sessions.activityId` e `session_executions.activityId`/`plannedSessionId`.
- Atividade na lixeira suspende a evidência (`LEGACY_UNVERIFIED`); restaurar devolve `ACTIVITY`; expurgar remove o vínculo e mantém o histórico não verificado.
- Vínculo histórico pelo mesmo dia local (`date <= today`, qualquer semana existente do plano) é ação explícita de `LinkImportedActivityToSession` (ADR 0106), com preview, confirmação e undo transacional; cross-day fica fora de escopo e o plano/versão/revisões não mudam.

### 3.8.1 `WeeklyPlanRevision`

Tabela **append-only** (`weekly_plan_revisions`) que audita cada revisão aceita do plano da semana ([ADR 0028](adr/0028-versioned-plan-replanning.md)):

| Campo | Tipo | Notas |
|---|---|---|
| `id` | String | PK determinística `weekStart-v{toVersion}` |
| `weekStart` | String | FK → `weekly_plans.weekStart` com `CASCADE` |
| `fromVersion` / `toVersion` | Int | versões anterior e resultante |
| `fromInputsHash` / `toInputsHash` | String? / String | hashes de inputs antes e depois |
| `fromAvailabilityHash` / `toAvailabilityHash` | String? / String | baseline de disponibilidade antes e depois |
| `fromFingerprintVersion` / `fromFingerprint` | String? | proveniência substituída; `NULL` em legado |
| `fromProfileSnapshotJson` / `fromTemporalContextHash` | String? | snapshot/contexto anteriores |
| `toFingerprintVersion` / `toFingerprint` | String? | proveniência gravada pelo aceite |
| `toProfileSnapshotJson` / `toTemporalContextHash` | String? | snapshot/contexto do candidato aceito |
| `generatorVersion` | String | versão das regras do `WeeklyPlanGenerator` |
| `previousPlanJson` | JSON | metadados da versão substituída (sem sessões) |
| `replacedSessionsJson` | JSON | snapshot das sessões futuras `PLANNED` removidas |
| `trigger` | enum | `MISSED_SESSIONS`, `AVAILABILITY_CHANGED`, `USER_REQUEST`, `PROFILE_CHANGED`, `RACE_COMPLETED`, `DATA_READY`, `ENGINE_UPGRADE` (os dois últimos auto-aplicados na abertura, C4-48) e `UNDO` (revisão nova que restaura o snapshot da revisão anterior, IA Coach 3.3-A) |
| `reason` | String | rationale da revisão |
| `ruleIdsJson` / `evidenceIdsJson` | JSON | regras/evidências emitidas pelo gerador |
| `confidence` | enum | confiança da revisão |
| `createdAt` | Long | epoch ms |

O aceite é transacional: valida `expectedVersion`/baseline, insere o snapshot, apaga somente sessões futuras `PLANNED`, insere as candidatas sem `REPLACE` e incrementa a versão. Sessões de hoje/passadas e futuras `DONE`/`CLOSED` nunca são tocadas; qualquer conflito aborta a transação inteira. O **undo** (IA Coach 3.3-A) segue o mesmo desenho: exige a versão atual, confere que a última revisão é a que será desfeita, restaura do `replacedSessionsJson` apenas o futuro `PLANNED` e grava uma revisão nova com `trigger = UNDO` (o histórico nunca é reescrito).

### 3.8.2 `SessionExecution`

| Campo | Tipo | Notas |
|---|---|---|
| `id` | UUID | PK |
| `plannedSessionId` | String? | 1:1 com a sessão |
| `activityId` | String? | 1:1 com a atividade; nulo em `MANUAL`/`GUIDED` |
| `startedAt` / `endedAt` | Instant? | nulos em `MANUAL` |
| `pausesJson` | JSON | pausas da execução guiada; vazio neste ciclo |
| `durationSec` | Int | positivo |
| `distanceM` | Double? | nulo em `MANUAL` |
| `rpe` | Int? | obrigatório em `MANUAL` (1–10); opcional em `ACTIVITY`/`GUIDED` (única fonte de sRPE/carga, ADR 0039); a correção `MANUAL → ACTIVITY` preserva o RPE manual do registro substituído (ADR 0107) |
| `source` | enum | `ACTIVITY`, `GUIDED`, `MANUAL` |
| `createdAt` | Instant | |
| `lowImpact` | Boolean | **Implementado (ADR 0092/T-42, schema v31):** execução de caminhada de baixo impacto aceita no dia (default `0`); conclui a sessão para adesão sem entrar em `StrongRun`/`strongMinutes`. A correção `MANUAL → ACTIVITY` preserva o marcador da execução manual |

`MANUAL` é uma declaração explícita de execução, não uma atividade: não cria
volume, carga, zonas, distância ou pace. `GUIDED` tem contrato definido, mas
nenhuma execução nova é produzida até a sessão guiada persistente do ciclo 3.

### 3.8.3 `DailyPrescription`

| Campo | Tipo | Notas |
|---|---|---|
| `id` | UUID | PK |
| `date` | LocalDate | dia local da decisão |
| `plannedSessionId` / `plannedType` / `plannedTitle` / `plannedDurationMin` | | intenção de origem |
| `prescribedType` / `title` / `prescribedDurationMin` | | decisão efetiva do dia |
| `targetsJson` | JSON | zona, pace, FC, distância e RPE |
| `adjustment` | enum | `KEEP`, `REDUCE`, `DOWNGRADE`, `REST`, `NO_PLAN` |
| `rationale` | String | explicação em pt-BR |
| `ruleIdsJson` / `evidenceIdsJson` | JSON | auditoria |
| `confidence` | enum | `HIGH`, `MEDIUM`, `LOW` |
| `engineVersion` / `inputsHash` | String | determinismo |
| `structureJson?` | JSON | estrutura prescrita (v18, C4-45; domínio ainda não carrega — fica `null`) |
| `qualityBlockReason?` / `decisionDetail?` / `unlockHint?` | String | motivo do dia, detalhe legível e dica de desbloqueio (v18, C4-45) |
| `heatSource?` | enum | `SELF_REPORT`/`FORECAST` do ajuste aplicado (v25, ADR 0080); `NULL` sem ajuste/legado |
| `heatValidAtEpochSec?` / `heatFetchedAtEpochSec?` | Long | hora prevista/coleta do snapshot aplicado (v25) |
| `heatTemperatureC?` / `heatDewPointC?` | Double | valores do snapshot aplicado (v25); ausente nunca vira `0` |
| `supersedesId` | UUID? | versão anterior; nada é sobrescrito |
| `createdAt` | Long | epoch ms |

A versão vigente é a última linha da data (`createdAt DESC, rowid DESC`). O
repositório grava em transação e ignora uma decisão idêntica (mesma data,
`inputsHash` e `engineVersion`); **não existe índice único composto** no schema —
a proteção contra duplicata é lógica, dentro da transação. Editar o check-in
acrescenta uma versão com `supersedesId` (`ADR 0023`). Na P2-07b B1–B4 a
prescrição grava `daily-prescription-v10`; o hash inclui só a classe
(`NONE`/`HOT`). A proveniência aplicada (`heatSource`, horários, temperatura e
ponto de orvalho) entra na v25 (ADR 0080), só quando há ajuste `HOT`; linha
legada ou parcial decodifica como sem ajuste, sem backfill.

### 3.8.4 `RaceEvent` (v15; `completionSource` em v16; `distanceMeters` em v33)

Evento de prova separado de `PlannedSession`/`WorkoutType` (`ADR 0030`/`ADR 0032`).

| Campo | Tipo | Notas |
|---|---|---|
| `id` | UUID | PK |
| `distanceMeters` | Double | metros exatos de 1.000 a 42.200 (ADR 0095); canônicos 5.000 / 10.000 / 21.097,5 / 42.195; coluna REAL desde a v33 (antes `distance` TEXT enum) |
| `targetDate` | LocalDate | data local no fuso do perfil |
| `targetTimeSec` | Int? | meta declarada; gera referência aritmética, nunca prescrição |
| `status` | enum | `PLANNED`, `COMPLETED`, `CANCELLED`, `NO_SHOW` |
| `activityId` | UUID? | FK `SET NULL`; único; só em `COMPLETED` |
| `completionSource` | enum? | `USER` ou `AUTO_IMPORT` (v16); `NULL` = explícita anterior/legado |
| `activeKey` | String? | `"ACTIVE"` só em `PLANNED`; índice único |
| `createdAt` / `updatedAt` / `resolvedAt` | Long? | epoch ms; `resolvedAt` só fora de `PLANNED` |

A regra de auto-conclusão é do domínio (`RaceAutoCompletionRule`), não da tabela.
`completionSource` audita a inferência; `reopenAutoCompleted` volta a `PLANNED` e
limpa o vínculo. A corrida vinculada continua uma `Activity` normal.

### 3.9 RPE e carga subjetiva (ADR 0039)

O RPE vive em `session_executions.rpe` (1–10, nullable; obrigatório em
`MANUAL` — ADR 0024) e alimenta a série de carga como **sRPE** (`RPE × min`,
Foster): terceiro nível de carga (`TRIMP > rTSS > SRPE`), usado apenas quando
não há FC/pace objetivos no dia, declarado em `LoadSnapshot.subjectiveDaysInWindow`
e governado por `R-LOAD-04` — subjetivo **conserva, nunca libera aumento**. A
coleção acontece no fechamento: o diálogo "Concluir treino" oferece RPE
opcional ao vincular uma corrida ("se o arquivo não contém a informação…") e
grava na mesma coluna, sem migração; o `TrainingSignalSource` traduz as
execuções em `LoadExecution` e aquece o frescor da fonte. A tabela
`SessionFeedback` (`activityId`, `rpe`, `feeling`, `notes`, `createdAt`) segue
**planejada, não implementada**; se o fluxo atual de execuções continuar
suficiente, pode não existir nunca.

**RPE/nota da corrida importada (ADR 0107, schema v36):** `activities.userRpe`
(1–10), `activities.userNote` (≤ 200 chars) e `activities.userFeedbackAt` são
registro do usuário (proveniência `USER` + data), somente leitura: **não**
alimentam sRPE/carga nem o motor — a série subjetiva continua vindo apenas de
`session_executions.rpe` (`R-LOAD-01`/`R-LOAD-04`, ADR 0039). A comparação de
leitura usa `execution?.rpe ?: activity.userRpe` sem criar carga, e a correção
`MANUAL → ACTIVITY` preserva o RPE manual. O export JSON inclui os três campos
e `userFeedbackProvenance` (`USER`/`null`); nada sai do aparelho fora do export
explícito, e nunca vão ao Coach Livre/LLM/rede. Nenhuma regra fisiológica nova.

### 3.10 Evidências e regras

- `Evidence` e `Rule` são **catálogo documental**, não tabela: a fonte canônica
  é `docs/SPORTS_SCIENCE.md` §13 (IDs, citação, força e aplicação), espelhada em
  `ExplanationCatalog.kt` para rótulos legíveis.
- A `DailyPrescription` guarda apenas `ruleIdsJson`/`evidenceIdsJson` da decisão;
  não há snapshot de evidência em tabela nem diretório `resources/evidence.json`.
- `RecommendationRule` e `Recommendation` também não existem no Room; a decisão
  auditável é a prescrição diária versionada.

### 3.11 `ImportJob`

`id`, `fileName`, `sha256`, `mime`, `sizeBytes`, `status` (`QUEUED`, `PARSING`, `DONE`, `FAILED`, `DUPLICATE`, `TRASH_CONFLICT`), `parserVersion`, `activityId`, `errorCode`, `errorMessage`, `createdAt`, `finishedAt`.

O job nasce em `PARSING` (uma única escrita) e só o pipeline o move para um estado terminal; `ImportJobGuard` fecha como `FAILED` qualquer erro inesperado depois da criação e a leitura da lista fecha `QUEUED`/`PARSING` com mais de 1 h (processo morto). `QUEUED` permanece no enum para linhas antigas.

### 3.12 Memória do Coach (v22, ADR 0056)

Tabela única, sem FK com treino e sem relação com o motor:

`chat_turns`: `id` (`message-{id}`/`summary-{semana}`/`you-{uuid}`, PK),
`role` (`COACH`/`YOU`), `title`, `body`, `bulletsJson`, `origin`
(`EXPLAIN`/`REVIEW`/`SUMMARY`; `NULL` em `YOU`, que não participa do dedupe),
`weekStart` (só em `SUMMARY`), `createdAt`, `expiresAt` (TTL por origem calculado
na escrita), `inputsHash` (contexto do motor; `NULL` só em linha legada sem par
na v19 e sempre em `YOU`), `transport` e `model` (proveniência da resposta local;
`NULL` em linha remota/legada — schema v27, ADR 0084 D13). Índice `createdAt`,
índice `expiresAt` e índices únicos `(origin, weekStart)` — um resumo por semana —
e `(origin, inputsHash)` — o mesmo contexto não duplica a conversa (`NULL` nunca
conflita).

Regras: só texto aprovado pelo `CoachResponseValidator` é gravado (`YOU` leva o
texto sanitizado do parser, sem cruzar o proxy); revogar o
opt-in apaga a tabela; export/delete a incluem (turno `YOU` leva `origin`
nulo); expiração preguiçosa por `expiresAt` (90 dias explicação/revisão e
`YOU`, 180 resumos) em toda escrita. A memória
é contexto de copy, **nunca** fonte de carga, pace, FC, volume ou plano. O proxy
continua stateless. Não há import de backup no produto (só export): exports
antigos com `coachMessages`/`coachSummaries` seguem legíveis fora do app, mas o
app não os lê de volta.

### 3.13 `WeatherSnapshot` (v24, ADR 0079)

Tabela `weather_snapshots`: cache de previsão horária por cidade. Não é saúde,
não é carga e não tem FK com treino.

| Campo | Tipo | Notas |
|---|---|---|
| `id` | Long | PK autoincremento |
| `locationKey` | String | `lat,lon` com 2 casas; mesma chave da requisição |
| `validAtEpochSec` | Long | hora prevista, UTC |
| `fetchedAtEpochSec` | Long | hora da coleta, UTC |
| `temperatureC` / `dewPointC` / `apparentTemperatureC` | Double? | ausente = `null` |
| `relativeHumidityPct` / `precipitationProbabilityPct` | Double? | 0–100; ausente = `null` |
| `weatherCode` | Int? | WMO; ausente = `null` |
| `windSpeedKph` | Double? | ausente = `null` |
| `source` | String | `OPEN_METEO` |
| `timezone` | String | IANA usada na coleta |

Índices: único `(locationKey, validAtEpochSec)` e `fetchedAtEpochSec`. A escrita
usa `REPLACE` para atualizar a mesma hora sem duplicar; a proveniência aplicada
da P2-07b será separada para não reescrever uma decisão passada. Sem backfill:
a tabela nasce vazia. `OpenMeteoClient` busca 48 h com o centroide de 2 casas e
o fuso IANA do perfil; `WeatherRepository` é cache-first e não chama a rede com
opt-in desligado. O cache é fresco por 3 h, ainda pré-preenche o check-in até
6 h e serve de contexto visual até 24 h; acima disso fica indisponível e uma
falha de rede usa o cache válido. O pré-preenchimento lê só o cache, só liga
“Está muito calor?” quando a hora escolhida é `HOT` e só sem check-in salvo;
o valor salvo e o override do usuário vencem, e a legenda cita hora e fonte. O
opt-in é uma preferência local
(`meucoach_weather`, default off) e desligá-lo apaga as linhas; retenção de
90 dias no startup/reset; reset limpa preferência e cache; export/delete
incluem os snapshots. No export, cada snapshot sai como `locationKey`,
`validAt`/`fetchedAt` em ISO, valores numéricos ou `null`, `source` e
`timezone`; não há dados de saúde nessa tabela.
`WeatherHeat` (`NONE`/`HOT`/`UNKNOWN`) é derivado em memória; o check-in continua
com `HeatLevel` `NONE`/`HOT` e o motor não é alimentado por esta tabela na
P2-07a.

## 4. Deduplicação e merge

1. Hash do arquivo igual ⇒ duplicata exata; ignorar.
2. Chave de atividade (start ±1 s, sport, duração ±2 s, distância ±1%) ⇒ mesma sessão.
3. Preferência de formato: **FIT > TCX > GPX > Health Connect**.
4. Se o novo formato for mais rico, substituir os agregados e manter o arquivo anterior como `alternate`.
5. Nunca apagar feedback do usuário ao substituir.

## 5. Timezone e dia local

- Atividades: `startTimeUtc` + `zoneId` vigente do perfil no momento da importação + `localDate` derivada.
- Métricas diárias: `localDate` no fuso do perfil.
- Treinos que cruzam meia-noite pertencem ao dia de início.
- Export do Zepp usa UTC nos arquivos e hora local no nome; **ignorar o nome** e usar o timestamp interno.

## 6. Mapeamento Health Connect

| Health Connect | Destino | Estado |
|---|---|---|
| `SleepSessionRecord` (`start..end`; `stages` ignorados — limitação T-29/ADR 0049 §13) | `DailyMetrics` (sono) | Implementado |
| `RestingHeartRateRecord` | `DailyMetrics.restingHeartRate` | Implementado |
| `HeartRateVariabilityRmssdRecord` | `DailyMetrics.hrvRmssdMs` | Implementado |
| `OxygenSaturationRecord` | `DailyMetrics.spo2Avg` | Implementado |
| `ExerciseSessionRecord` | `Activity` (se não houver arquivo melhor) | **Planejado** (FR-007, ciclo 2) |
| `StepsRecord` | `DailyMetrics.steps` | Planejado (campo não existe no schema) |
| `WeightRecord` | `BodyMeasurement` | **Planejado** — tabela não existe; sem implementação (decisão T-41 em 20/12/2026 mantém o ADR 0087/M-11: nenhum uso de peso/IMC/BSA em decisão; qualquer uso futuro exigiria ADR novo/emenda aceita, consentimento, migração testada e tarefa separada T-45/T-41b — não antecipado) |

Regras: ler apenas o intervalo desde `lastSync`; deduplicar por `metadata.id`/`dataOrigin` para diagnóstico. Se o mesmo dia vier de CSV e Health Connect, os campos são mesclados: Health Connect tem precedência sobre CSV e o CSV só preenche lacunas (`ADR-0016`). `ExerciseSession` e as tabelas de passos/peso **não** existem hoje; `BodyMeasurement`/`WeightRecord`/`BodyFatRecord` são apenas planejados, e o peso/altura atuais do perfil são descritivos (não há histórico nem uso em decisão de treino — ADR 0090; ADR 0087 M-11 reafirmado na T-41).

## 7. Migrações

- Room com `exportSchema = true`, schemas em `core/data/schemas/`.
- Estado atual: banco **v36** (`36.json`); migrações 1→2 até 35→36 testadas em Robolectric.
- `7→8` grava status/motivo da sessão; `8→9` adiciona calor no check-in e acesso a esteira; `9→10` adiciona nome e avatar do perfil.
- `10→11` cria `daily_prescriptions` e adiciona `createdOn`/`targetsJson`.
- `11→12` cria `session_executions`, adiciona as colunas de evidência/vínculo/encerramento e faz backfill explícito: `DONE → LEGACY_UNVERIFIED`; `SKIPPED → CLOSED/USER_SKIPPED`. Status, `completedAt`, planos e sessões são preservados.
- `12→13` adiciona `version` (default 1), `revisionReason`, `revisedAt`, `inputsHash` e `availabilityHash` a `weekly_plans` e cria `weekly_plan_revisions` com FK `CASCADE`. Planos e sessões existentes são preservados campo a campo; hashes legados ficam `NULL` (desconhecidos) e o baseline de disponibilidade é capturado só depois, de forma explícita.
- `13→14` adiciona proveniência (`generatedFromFingerprintVersion`, `generatedFromFingerprint`, `generatedFromProfileSnapshotJson`), checkpoint (`lastEvaluatedFingerprintVersion`, `lastEvaluatedFingerprint`) e `temporalContextHash` a `weekly_plans`, além dos pares anterior/novo de fingerprint/snapshot/contexto em `weekly_plan_revisions`. Planos, sessões e revisões existentes são preservados; todos os campos novos ficam `NULL` no legado, sem revisão falsa.
- `14→15` cria `race_events` vazia, com `activeKey` único, FK `SET NULL` e nenhum backfill de `TrainingGoal`.
- `15→16` adiciona `completionSource` nullable a `race_events`; nenhum evento é reescrito e `NULL` é lido como conclusão explícita anterior.
- `16→17` adiciona proveniência de calibração a `athlete_profile` (`vdotSource`, `vdotCalibratedAt`, `vdotReferenceDistanceM`, `vdotReferenceDurationSec`; ADR 0036): VDOT legado tem fonte/data desconhecidas e não gera previsão até recalibrar.
- `17→18` (C4-45, ADR 0048 §2.3) adiciona `generatorVersion` (`NOT NULL DEFAULT 'weekly-plan-v6'`, valor de legado; o motor atual grava `weekly-plan-v23`) a `weekly_plans`, `structureJson`/`qualityKind`/`planDecisionCode`/`planDecisionDetail` a `planned_sessions` e `structureJson`/`qualityBlockReason`/`decisionDetail`/`unlockHint` a `daily_prescriptions`. Nenhuma linha é reescrita; desconhecido decodifica como `null`, nunca parcial.
- `18→19` (ADR 0052) cria `coach_messages` (índice `createdAt` + único `kind`/`inputsHash`) e `coach_summaries` (PK `weekStart`), ambas vazias. Nenhuma tabela existente é reescrita; o histórico de treino é preservado campo a campo.
- `19→20` (ADR 0054) cria `chat_turns` + índices e faz backfill (mensagens com TTL 90 d, resumos 180 d; linhas corrompidas de fora); tabelas v19 intactas.
- `20→21` (ADR 0055) adiciona `inputsHash` em `chat_turns` (preenchido das tabelas v19), cria o índice único `(origin, inputsHash)` e remove `coach_messages`/`coach_summaries`. Sem backfill de linhas; dado sem par mantém `NULL`.
- `21→22` (ADR 0056) reconstrói `chat_turns` para `origin` nullable (turno `YOU`), preserva linhas e recria os índices; schema `22.json`.
- `22→23` (ADR 0070) adiciona `preferredTrainingTimeMinutes` nullable a `athlete_profile`; o legado permanece `NULL` e os lembretes continuam em 07h/18h.
- `23→24` (ADR 0079) cria `weather_snapshots` vazia com os índices único `(locationKey, validAtEpochSec)` e `fetchedAtEpochSec`; nenhum dado histórico é inventado e nenhuma tabela existente é reescrita.
- `24→25` (ADR 0080) adiciona `heatSource`, `heatValidAtEpochSec`, `heatFetchedAtEpochSec`, `heatTemperatureC` e `heatDewPointC` nullable a `daily_prescriptions`; nenhuma linha é reescrita e o legado fica sem proveniência.
- `25→26` (ADR 0082/A1) adiciona `dayPreferencesJson` nullable a `athlete_profile`; o legado permanece `NULL` (app escolhe) e o `ProfileMapper` sanitiza a preferência para os dias presentes em `weeklyAvailability`. Formato: `{"longRunDay":"SATURDAY","qualityDays":["TUESDAY","THURSDAY"]}`; encode retorna `NULL` quando vazio e decode é tolerante (null/JSON inválido/dia desconhecido → vazio).
- `26→27` (ADR 0084/L3) adiciona `transport` e `model` nullable a `chat_turns`; nenhuma linha é reescrita e o legado permanece `NULL` (proveniência desconhecida). O export inclui os dois campos; turnos remotos e `YOU` também ficam `NULL`.
- `27→28` (ADR 0085 F1) adiciona `modality`/`modalitySource`/`inclinePercent` a `activities`, `modality`/`modalitySource` a `activity_alternates` (sem backfill: a tabela não tem sport) e `modality` a `session_executions`, com defaults `UNKNOWN`/`null`; o backfill de `activities` só afirma o que `sport`/`subSport` já gravados declaram (esteira/token → `TREADMILL/PARSER`; `RUNNING`+street/track/trail → `OUTDOOR/PARSER`; resto `UNKNOWN`). O export inclui os campos novos em atividades, alternates e execuções.
- `28→29` (T-28/F-05, ADR 0049 §11) limpa somente dados: `daily_metrics.sleepDurationMin` fora de 180–840 min vira `NULL` (ausente, nunca noite curta); durações plausíveis e as demais métricas ficam intactas. Sem mudança de schema lógico e sem `fallbackToDestructiveMigration`.
- `29→30` (T-40, ADR 0091) adiciona três colunas nullable a `daily_check_ins` (`painLevel0to10`, `gaitAltered`, `painWorseNextDay`) para `R-START-02`; sem backfill (legado `NULL` = não respondido, nunca 0/`false`) e sem reescrever valores existentes; sem `fallbackToDestructiveMigration`.
- `30→31` (T-42, ADR 0092) adiciona `lowImpact INTEGER NOT NULL DEFAULT 0` a `session_executions` para a alternativa opcional de baixo impacto (`R-PLAN-16`); sem backfill (legado `0` = execução de corrida) e sem tocar nenhuma outra tabela; sem `fallbackToDestructiveMigration`.
- `31→32` (T-44, ADR 0093) adiciona `recentRunningProblem` nullable a `athlete_profile` para o problema recente de corrida relatado (`R-SAFE-04`); sem backfill (legado `NULL` = não respondido, nunca “não”) e sem tocar nenhuma outra tabela; sem `fallbackToDestructiveMigration`.
- `32→33` (ADR 0095) recria `race_events` trocando `distance` TEXT pelo `distanceMeters REAL NOT NULL`, fazendo backfill `FIVE_K→5000`, `TEN_K→10000`, `HALF_MARATHON→21097.5`, `MARATHON→42195`, preservando todas as colunas, a FK `SET NULL` e os três índices; sem `fallbackToDestructiveMigration`.
- `33→34` (ADR 0097/CL-04b) adiciona `traceJson TEXT` nullable a `chat_turns`; legado permanece `NULL` e o formato `CHAT`/`CHAT_SUMMARY` não exige reconstrução; sem `fallbackToDestructiveMigration`.
- `34→35` (ADR 0101, DAD-02/DAD-11) adiciona `hasDistance INTEGER NOT NULL DEFAULT 1` a `activities`, `laps` e `activity_alternates`, `importWarnings TEXT` a `activities`, e faz backfill **somente** de presença: `hasDistance = 0` onde `distanceM <= 0.0` (o antigo sentinela de ausência dos parsers); demais linhas ficam `1`; `distanceM` continua `REAL NOT NULL` (placeholder `0.0` quando `hasDistance=0`) e nenhum valor é perdido; `importWarnings` legado fica `NULL`; sem reconstrução de tabela e sem `fallbackToDestructiveMigration`. O export deriva `distanceM: null` de `hasDistance=0` e expõe `hasDistance` + `importWarnings` (array).
- `35→36` (ADR 0107/PRD-08) adiciona `userRpe INTEGER`, `userNote TEXT` e `userFeedbackAt INTEGER` nullable a `activities`, apenas com `ALTER TABLE ... ADD COLUMN`; sem reconstrução, sem backfill (legado `NULL` = sem feedback) e sem `fallbackToDestructiveMigration`. O export adiciona `userRpe`/`userNote`/`userFeedbackAt`/`userFeedbackProvenance` por atividade.
- Migrações explícitas testadas com `MigrationTestHelper` em Robolectric; os schemas são assets de teste.
- Nunca `fallbackToDestructiveMigration` em produção.
- Ao mudar o modelo de samples, versionar o `encoding` do blob e manter leitura da versão anterior por pelo menos uma release.

## 8. Qualidade de dados

Cada métrica derivada carrega `confidence`:

- **HIGH:** medida direta + fonte confiável + cobertura ≥ 80% do período.
- **MEDIUM:** estimada ou cobertura 40–80%.
- **LOW:** inferida, esparsa ou conflitante.

Exibir a confiança no UI, não esconder. Uma prontidão "LOW" não deve gerar mudança agressiva de plano.

## 9. Exportação

O usuário pode exportar hoje:

- JSON completo (perfil, atividades, laps, métricas, check-ins, planos, prescrições e execuções).
- **Privacidade/forma (ADR 0101/PRV-02):** identificadores de dispositivo/arquivo/hash são
  redigidos para `null` explícito mantendo as chaves — na atividade `sourceId`,
  `sourceFileSha256`, `deviceName`, `rawFilePath`; no alternate `sourceId`,
  `sourceFileSha256`, `rawFilePath`; no job `fileName` e `sha256`. Distância ausente sai
  como `distanceM: null` com `hasDistance: false` (atividade, laps e alternates) em vez do
  placeholder `0.0`; `importWarnings` sai como array JSON aditivo em cada atividade
  (vazio quando não há avisos).
- **Feedback do usuário (ADR 0107):** cada atividade exporta `userRpe` (1–10) ou `null`,
  `userNote` (texto livre, trim ≤ 200) ou `null`, `userFeedbackAt` (ISO UTC) ou `null` e
  `userFeedbackProvenance` (`"USER"` quando há RPE ou nota, `null` caso contrário). É dado
  local registrado por ação explícita; só sai no export JSON compartilhado pelo usuário e
  nunca vai a LLM/rede.

Planejado (não implementado): arquivos originais FIT/TCX/GPX, CSV de métricas diárias e ZIP com `manifest.json` (versão do schema, data, contagens, hashes).

Estado atual: `UserDataRepository.exportJson()` (schemaVersion 36) exporta perfil, check-ins, métricas diárias, planos/sessões (com evidência, encerramento e versão), revisões append-only do plano, prescrições diárias, execuções, atividades (com `hasDistance`, `distanceM` nullable, `importWarnings` e `userRpe`/`userNote`/`userFeedbackAt`/`userFeedbackProvenance`; identificadores redigidos — §9 acima), laps (com `hasDistance` e `distanceM` nullable), contagem de samples, jobs de importação (sem `fileName`/`sha256`), eventos de prova (com `distanceMeters` e `distance` derivado), mensagens/resumos do Coach (com `transport`/`model` quando conhecidos), o objeto local `firstRun` e — desde a T-08 (17/12/2026) — o bloco aditivo opcional `localState` montado pelo chamador no app: fase Começo (`stage`/`week`/`weekStartedOn`/`triage*`/`graduated`/`graduatedOn` nullable do `StartToRunStore`; `graduatedOn` é o marco local ISO da formatura que ancora a ponte pós-Começo, sem coluna Room), consentimento do Coach (versão/estado), opt-in de clima habilitado e progresso do tutorial. Exports sem o parâmetro mantêm o shape legado (sem a chave); o bloco não contém segredos e export continua **não** sendo restore (decisão D10). O perfil exporta `dayPreferences` (objeto decodificado ou `null` quando vazio). A lixeira fica fora por padrão e só entra com `includeTrash = true`; execuções ligadas a atividades na lixeira também ficam fora. Export ZIP, arquivos originais e séries completas ficam para a Fase 1.

Excluir tudo remove banco (incluindo `coach_*`), arquivos, blobs, staging, cache, avatar e preferências de dados; a época de dados é o único metadado preservado, sem recibo de exclusão (`ADR 0025`).
