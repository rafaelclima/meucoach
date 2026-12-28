# ADR 0101 — Distância ausente explícita, avisos do parser persistidos e export redigido

**Status:** **Aceito em 27/12/2026 pelo usuário 0** (Fase 1B da auditoria
`docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md`, itens DAD-02, DAD-11 e PRV-02).
**Data:** 2026-12-27
**Escopo:** modelo canônico de importação, parsers FIT/TCX/GPX, domínio de
deduplicação/calibração/insights/comparação/story/tendências/prova/Coach gateway,
Room v35 aditiva, export JSON, docs. Sem regra de treino nova; sem dados de saúde reais.
**Relacionado:** `AGENTS.md` §3.5/§3.6/§3.7/§4; ADR 0025 (export/delete);
ADR 0033 (comparação planejado × executado); ADR 0085 (modalidade);
ADR 0097/0099 (gateway read-only do Coach); `docs/DATA_MODEL.md` e `docs/PRIVACY.md` 1.7.

---

## 1. Contexto

A auditoria de 27/12/2026 encontrou três violações de honestidade/privacidade:

- **DAD-02:** os parsers gravavam `0.0` quando o arquivo não trazia distância
  (esteira sem distância, GPX sem posição/velocidade, TCX sem `DistanceMeters`/
  posição) e o app exibia “0,00 km” como medição. Isso viola “dado ausente é
  `null`, nunca `0`” (`AGENTS.md` §3.7).
- **DAD-11:** avisos do parser FIT eram contados na notificação como
  `"${it.code}: ${it.message}"` (inglês técnico) e nunca persistidos/legíveis depois.
- **PRV-02:** o export JSON levava `sourceId` (serial FIT), `deviceName`,
  `rawFilePath`, `sourceFileSha256`, nome original e hash de jobs sem aviso nem
  redação, apesar de `PRIVACY.md` não descrever esses identificadores.

## 2. Decisão

### 2.1 Distância ausente é `null` no modelo canônico (DAD-02)

- `ImportedActivity.distanceM: Double?` e `ActivityLap.distanceM: Double?`;
  validação aceita `null` ou valor finito `>= 0.0`. KDoc: missing stays null;
  zero is measured.
- Parsers: FIT usa sessão/records (campo 9 / record campo 5) e voltas (campo 9)
  somente quando finito e `> 0`, senão `null`; GPX deriva de pontos/samples só
  quando `> 0`, senão `null`; TCX usa `DistanceMeters` por volta quando `> 0`,
  senão deriva de posições/samples só quando `> 0`, e a atividade cai em `null`
  se nenhuma fonte confiável existir. Laps também ficam `null`.
- **Read model:** para limitar o raio de explosão e não colidir com o WIP de
  Hoje/Tendências, `ActivitySummary` mantém `distance: Distance` e ganha a flag
  explícita `hasDistance: Boolean = true` (opção “flag de presença” prevista na
  auditoria). Quando `hasDistance == false`, `distance` é apenas o placeholder
  zero (`Distance(0.0)`) e nenhum consumidor pode exibi-lo/somá-lo como medição;
  filtros e regras usam `hasDistance`. O invariante é validado no modelo.
- **Persistência (Room v35, aditiva):** `activities.hasDistance`,
  `laps.hasDistance`, `activity_alternates.hasDistance` (`INTEGER NOT NULL
  DEFAULT 1`). Backfill somente para explicitar o antigo sentinela:
  linhas legadas com `distanceM <= 0.0` viram `hasDistance = 0`; as demais
  ficam `1`. `distanceM` continua `REAL NOT NULL` no banco (placeholder `0.0`
  quando `hasDistance = 0`), sem reconstruir tabela e sem
  `fallbackToDestructiveMigration`.
- **Mapeamento:** `toModel` devolve `null` quando `!hasDistance`; `toEntity`
  grava `distanceM = distance ?: 0.0` e `hasDistance = distance != null`;
  alternates idem. Export JSON deriva o mesmo contrato (§2.3).
- **Consulta/relatórios:** `ActivitySummaryDto`, `ActivityLapDto` e
  `ActivityAlternateDto` do gateway do Coach passam a expor `distanceM: Double?`
  (`null` sem medição); `get_activity` continua declarando `missingFacts`
  `DISTANCE`. `CoachRunInput`/`CoachRunAnalysis` aceitam distância ausente sem
  inventar `0.0`.
- **Domínio honesto (sem regra nova):**
  - `ActivityDeduplicator`: distância só é comparada quando ambas conhecidas;
    dois arquivos sem distância permanecem compatíveis, mas um sem distância
    nunca casa com um medido.
  - `CalibrationCandidateDetector`: sem distância não há candidato/performance
    válida (`null` não passa na faixa mínima).
  - `ActivityInsightsCalculator`: se qualquer volta tiver distância `null`
    (todas ou lista mista), a divisão em metades cai para o eixo de tempo usando
    todas as voltas e o pace declarado das voltas; nunca trata `null` como 0 km.
    Sem pace utilizável, não há insight.
  - `SessionComparison`: `actualDistanceM: Double?` é `null` quando
    `!activity.hasDistance`; percentual/veredito de distância só existem com
    distância conhecida; treino livre mantém `null`.
  - Story/Arte (`StoryPlanCalculator`, `StoryRenderSpec`, `StoryRecipe`,
    `StoryRecordDetector`): `calculateWithoutRoute` retorna `null` sem distância;
    plano com rota continua usando a distância da própria rota; duração AUTO
    aceita `null` com fallback seguro; `0,00 km` nunca é inventado.
  - Tendências/períodos/registros/match/prova: `hasDistance` é usado para
    volume/recordes/longest; atividade sem distância continua contando como
    corrida/duração, mas não contribui com km nem confirma distância de
    treino/prova. `RaceAutoCompletionRule` ganha rejeição `DISTANCE_MISSING`.
  - `CompleteSession`/`RepairLegacyCompletion`/`ReplaceManualCompletion` usam
    `hasDistance` antes de gravar `distanceM` na execução.

### 2.2 Avisos do parser persistidos em pt-BR (DAD-11)

- `ImportService` mapeia cada `FitWarningCode` de forma exaustiva para uma frase
  curta em pt-BR, sem código técnico, serial, nome de dispositivo ou caminho
  (ex.: `MISSING_FILE_ID` → “O arquivo não trouxe a identificação do relógio.”;
  `MULTIPLE_SESSIONS` → “O arquivo tinha mais de uma sessão; só a primeira foi
  importada.”; `UNKNOWN_SPORT` → “O esporte não foi informado; a atividade ficou
  como Atividade.”). GPX/TCX continuam sem avisos de parser.
- `ImportResult.Imported.warnings` recebe essas strings.
- `activities.importWarnings TEXT` (v35, nullable) guarda um array JSON em
  pt-BR, com limite de 20 avisos e 300 caracteres cada, deduplicado; legado fica
  `NULL` (sem avisos registrados). `StoredActivity.importWarnings` decodifica com
  fallback seguro (JSON ausente/corrompido → lista vazia). `saveImportedActivity`
  aceita `warnings: List<String> = emptyList()` e atualiza o valor em
  substituição; `ImportService` passa `parsed.warnings` em `Saved`/`Replaced`
  (e no caminho de `Restored` quando aplicável). O bloco visual “Sobre este
  arquivo” no detalhe é entrega do agente de UI seguinte.

### 2.3 Export JSON redigido (PRV-02)

- Identificadores de dispositivo/arquivo saem do export como `null` explícito,
  preservando as chaves para forma estável:
  - atividade: `sourceId`, `sourceFileSha256`, `deviceName`, `rawFilePath`;
  - alternate: `sourceId`, `sourceFileSha256`, `rawFilePath`;
  - job de importação: `fileName`, `sha256`.
- `distanceM` é exportado como `null` quando `hasDistance == false` (atividade,
  laps e alternates), junto com o campo aditivo `hasDistance` booleano.
- `importWarnings` entra como array JSON aditivo em cada atividade (vazio quando
  não há avisos).
- `PRIVACY.md` 1.7 e `DATA_MODEL.md` documentam o conteúdo redigido; a copy de
  `DataManagementScreen` informa que o backup não inclui serial/nome do relógio,
  caminho interno, nome original nem hash.

## 3. Alternativas consideradas

| Alternativa | Decisão |
|---|---|
| Trocar `ActivitySummary.distance: Distance` por `Distance?` | Rejeitada nesta fatia: atinge Hoje/Tendências/UI em WIP e amplia o risco sem ganho de honestidade; a flag `hasDistance` + modelo canônico nullable cobre o contrato e é a opção prevista na auditoria. |
| Manter `0.0` e documentar | Rejeitada: viola `AGENTS.md` §3.7 e perpetua “0,00 km” como medição. |
| Coluna `distanceM` nullable no Room | Rejeitada: exigiria reconstrução das tabelas; placeholder `0.0` + `hasDistance` é aditivo, reversível e validado por schema/migração. |
| Só documentar os identificadores no export | Rejeitada: backup compartilhado não deve carregar serial/nome do relógio/caminho/hash sem necessidade; redação preserva o shape e mantém utilidade do backup. |
| Esconder avisos/omitir coluna | Rejeitada: avisos explicam dados degradados e precisam sobreviver à notificação transitória. |

## 4. Consequências

- **Schema:** Room **v35** (`MIGRATION_34_35`), schema
  `core/data/schemas/com.meucoach.core.data.db.MeuCoachDatabase/35.json`;
  migrações testadas na cadeia e dedicada 34→35. Sem destructive migration.
- **APIs novas/alteradas:** `ImportedActivity.distanceM: Double?`,
  `ActivityLap.distanceM: Double?`, `ActivitySummary.hasDistance`,
  `StoredActivity.importWarnings`, `saveImportedActivity(..., warnings)`,
  `SessionComparison.actualDistanceM: Double?`,
  `ActivitySummaryDto/ActivityLapDto/ActivityAlternateDto.distanceM: Double?`,
  `CoachRunInput/CoachRunAnalysis` com distância nullable,
  `RaceAutoCompletionRejection.DISTANCE_MISSING`.
- **UI (próximo agente):** exibir `—`/“sem distância no arquivo” quando
  `hasDistance=false`; bloco “Sobre este arquivo” com `importWarnings`; notificação
  de importação usando os avisos em pt-BR; ajustar formatação de laps/hero/Story
  para `distanceM`/`actualDistanceM` nulos.
- **Dados/privacidade:** export JSON não leva identificadores de dispositivo/
  arquivo/hash; `importWarnings` é local e sanitizado; nenhum log/prompt recebe
  payload, caminho ou serial.
- **Ciência:** nenhuma regra fisiológica nova; ausência de distância reduz
  cobertura/confiança e nunca vira zero.
