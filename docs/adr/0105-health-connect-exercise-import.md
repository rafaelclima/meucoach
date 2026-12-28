# ADR 0105 — Importação de corridas do Health Connect (ExerciseSession)

**Status:** Aceito pelo usuário 0 em 28/12/2026 — fatia B do ADR 0104 implementada; validação no aparelho pendente (com o usuário 0).
**Data:** 2026-12-28
**Escopo:** `core:data` (`health`: source/mapper/sync service; `ActivityRepository` + DAOs — guard de identidade), `app` (manifest, DI, tela Saúde/VM), testes nos três módulos afetados. Sem schema Room, sem dependência nova (Health Connect client 1.1.0 já é `api` de `core:data`), sem tocar `ImportService`/parsers/`ActivityDeduplicator`.
**Relacionados:** ADR 0104 §2.2 (desenho registrado), ADR 0103 (seed consome as atividades importadas), ADR 0050 (volume forte), ADR 0085 (modalidade), ADR 0005 (Health Connect), FR-007.

---

## 1. Contexto

O Health Connect já alimenta sono/RHR/HRV/SpO₂ (`HealthConnectDailySource` + `HealthSyncService`), mas as **corridas** gravadas por outros apps (Zepp etc.) não eram lidas: o migrante precisava exportar arquivos do relógio (mitigado pelo ZIP do ADR 0104). Evidências conferidas no AAR 1.1.0 e na documentação oficial (Context7):

- `ExerciseSessionRecord` 1.1.0 tem `exerciseType` (56 running, **57 running treadmill**, 79 walking), `laps` com distância (`ExerciseLap.length`) e `segments` **sem** distância; `Metadata.id` + `dataOrigin` identificam escritor/sessão. Rota (`exerciseRouteResult`) existe mas fica fora (sem consentimento extra nem lat/lon).
- Sem `PERMISSION_READ_HEALTH_DATA_HISTORY` (declarada no manifest à parte e pedida em runtime), registros **de terceiros** além de ~30 dias da concessão geram erro de leitura — não lista truncada. Com ela, o histórico completo é legível.
- `HealthConnectClient` é interface na 1.1.0, mas o padrão do projeto é interface própria (`HealthDailySource`) com implementação fina sobre `getOrCreate` — testes fakeiam a nossa interface (não existe teste do adapter Android hoje, e `connect-testing` está desalinhado da 1.1.0).

## 2. Decisão

### 2.1 Adapter + mapper puros em `core:data/health`

- `HealthExerciseSource` (interface irmã de `HealthDailySource`): `status()`, `grantedPermissions()`, `requiredPermissions` (conjunto **próprio** de exercício — nunca somado ao conjunto diário, que alimenta o fluxo all-or-nothing de sono/vitais), `historyPermission`, e `read(from, to, zone): List<HealthExerciseCandidate>`.
- O adapter Android lê sessões na janela (paginando como o diário), e por sessão faz **um** `aggregate` (distância total + FC média/máx + calorias) com `dataOriginFilter` = origem da sessão — distância/FC de dois escritores da mesma corrida nunca somam — mais as amostras de FC da janela filtradas pela mesma origem (para laps e avg/max consistentes).
- `HealthConnectExerciseMapper` (puro, testável sem device): filtra `exerciseType ∈ {56, 57}` (todo o resto — walking, other, força — é `Skipped(NON_RUNNING)`, nem chega ao repositório); duração `end−start > 0`; sessão futura (`start > now`) é `Skipped(FUTURE)`.
- **Distância é obrigatória:** fonte = agregado da mesma origem, com fallback para a soma dos `laps.length` quando todos os laps têm comprimento. Sem nenhuma evidência de distância > 0 → `Skipped(NO_DISTANCE)` — nunca gravar `distanceM = 0` carimbando ausência como medição (regra 7 do AGENTS.md; ademais um 0 quebraria o dedup semântico contra o FIT da mesma corrida e dobraria carga/volume). **Limitação aceita na fatia B:** sessões tempo-só (sem `DistanceRecord` nem laps) não entram até o modelo de distância ausente (`null`) existir; exportar FIT continua o caminho completo.
- FC média/máx só com amostras válidas (30–250) recortadas à sessão; inválida é descartada, nunca derruba o sync. `averagePace` derivado quando `distanceM > 0` (o motor de carga lê o pace do resumo direto, não o preguiçoso). Laps reais quando a soma confere com o total; sem laps válidos, lista vazia (sem lap sintético). `samples` vazios na fatia B (série de FC vira avg/max; detalhe/calibração toleram).
- Modalidade via `deriveModality` existente: tipo 57 → `TREADMILL`/`PARSER`; tipo 56 → `UNKNOWN`/`null` (sem rota na fatia B, nunca inferir `OUTDOOR` de título/tipo). `sourceId = "${packageName}:${metadata.id}"` (fallback estável `package:start:end` quando o id vem vazio). Título/notes/dispositivo da sessão são descartados (denylist de privacidade já existente no Coach).

### 2.2 Persistência: importer próprio + guard de identidade

- `HealthConnectExerciseSyncService` espelha `HealthSyncService`: sem perfil → `skipped` sem ler; epoch capturado antes da leitura e rechecada sob `DataWriteMutex` antes de cada escrita; falta de permissão não marca watermark; sucesso marca watermark **próprio** (`HealthSyncStore`, chave nova — nunca reusar a do diário). Agrupamento por balde mensal no primeiro sync para não estourar rate limit, teto de sessões por sync, e watermark avançando por balde concluído.
- Cada sessão salva via `ActivityRepository.saveImportedActivity(imported)` com `sha256 = null` (a assinatura já aceita; sem `ImportJob` — job é entidade de arquivo e viraria ruído não-acionável em Corridas).
- **Guard de identidade `(source, sourceId)`** dentro de `saveImportedActivity` (escopado a `HEALTH_CONNECT`, antes do dedup semântico) + duas queries novas nos DAOs (sem schema/índice novo; coluna `sourceId` já existe): canônica encontrada → `Duplicate` (ou `ConflictingTrash` se na lixeira); alternate encontrada → `Duplicate`/`ConflictingTrash` do pai. O guard de `recordAlternate` é estendido para `(source, sourceId)` quando o sha é nulo, impedindo empilhar alternates a cada re-sync. Sem isso, o caminho `sha = null` ressuscitaria item da lixeira e duplicaria alternates a cada sync.
- Limitação documentada do guard: sessão atualizada pelo escritor (mesmo `metadata.id`, distância nova) retorna `Duplicate` sem enriquecer — mesma semântica de reimportar arquivo de sha idêntico.

### 2.3 Janela, permissões e gatilhos

- Manifest: `READ_EXERCISE`, `READ_DISTANCE`, `READ_HEART_RATE` (das sessões/agregados) e `READ_HEALTH_DATA_HISTORY` (declarar ≠ pedir).
- Conjunto de exercício **separado** do diário: `READ_EXERCISE + READ_DISTANCE + READ_HEART_RATE`. A permissão de histórico é pedida **sozinha**, sob demanda, num botão próprio (“Importar histórico completo”) visível só com exercício concedido e histórico não concedido — negar mantém o comportamento de 30 dias, sem erro nem loop de retry.
- Primeira janela: **30 dias** sem a permissão de histórico; **365 dias em baldes mensais** com ela. Incrementais: último watermark −1 dia (overlap seguro, o guard resolve). Histórico revogada no meio: o próximo sync volta ao clamp de 30 dias silenciosamente.
- Toggle **opt-in próprio** na tela Saúde (default desligado, persistido no `HealthSyncStore`): só com toggle ligado + permissões concedidas o botão “Sincronizar corridas agora” roda. Sync automático no resume fica para fatia futura (o `HealthSyncCoordinator` diário não é tocado nesta fatia).

## 3. Alternativas consideradas

| Alternativa | Por que não |
|---|---|
| Sessão sem distância grava `distanceM = 0` (precedente FIT/GPX) | Um 0 carimba ausência como medição (regra 7) e escapa do dedup semântico contra o FIT da mesma corrida — dobrando carga/volume. Pular+contar é honesto e revisável quando existir distância `null` no modelo. |
| Sintetizar `sourceFileSha256 = sha("hc:pkg:id")` para reusar o caminho de arquivo | Mente sobre a coluna (vai para export/auditoria), mistura identidade com conteúdo e polui `ImportJob`. O guard `(source, sourceId)` é explícito e menor. |
| Somar exercício ao `requiredPermissions` diário | Quebraria o fluxo all-or-nothing de sono/vitais (tela Saúde, Profile, tutorial tratam o conjunto como “conectado”). Conjunto separado com fluxo próprio. |
| Pedir histórico junto com exercício na primeira concessão | Acopla um consentimento amplo a um estreito; o desenho em dois botões mantém o mínimo viável (30d) sem atrito e o histórico como decisão separada e reversível. |
| Ler samples de FC/distância brutos por sessão | Séries completas custam páginas/rate limit e não são necessárias ao modelo da fatia B (avg/max + laps bastam para carga/volume/detalhe básico); samples ficam como evolução futura. |
| Passar pelo `ImportService` com bytes sintéticos | Contrato é arquivo (sha/job/detecção FIT-TCX-GPX); forçar geraria jobs não-acionáveis em Corridas e acoplaria o sync a WorkManager desnecessariamente. |

## 4. Critérios de aceite (TDD)

1. **Mapper puro:** running completo (distância mesma origem contida, FC recortada/válida, pace derivado, `sourceId`, laps reais); treadmill(57) → modalidade `TREADMILL/PARSER`; tipos 79/0 → skip; sem distância (agregado e laps) → skip `NO_DISTANCE`; origem errada/fora da janela ignorada; FC inválida descartada sem derrubar; duração ≤0 e sessão futura → skip.
2. **Sync service (Room in-memory + fonte fake):** sem perfil não lê nem escreve; epoch rotaciona na leitura → nada persiste; sem permissão → `missingPermissions` sem watermark; primeira janela 30d vs 365d conforme histórico concedido; re-sync idempotente (dentro da tolerância vira `Duplicate`, contadores coerentes).
3. **Guard no repositório:** re-save HC mesmo `sourceId` → `Duplicate` com o mesmo id e **zero alternates novos**; HC na lixeira → `ConflictingTrash` sem ressuscitar; FIT posterior substitui HC preservando-o como alternate único; HC `distanceM=0`×FIT não funde (trava da limitação — sequer chega ao repositório via mapper, mas o comportamento está travado por teste do deduplicator/repositório existente).
4. **Regressões:** suítes existentes de `ActivityRepository`, dedup, sync diário e importer verdes sem afrouxar asserts (o guard é escopado a `HEALTH_CONNECT`).

## 5. Consequências e limites

- **Positivas:** o migrante cujo relógio escreve no Health Connect ganha backfill de 30d (ou 365d com histórico) sem exportar arquivo nenhum; as sessões entram como volume demonstrado (seed ADR 0103) e carga objetiva quando têm FC/pace — e o Coach Livre continua sem acesso a origem/identificadores (denylist existente).
- **Limites aceitos:** sessões sem distância puladas; sessões do mesmo treino por escritores divergentes podem duplicar se escaparem da tolerância semântica (±1s/±2s/±1% — não alargada nesta fatia); `OTHER_WORKOUT` de escritores preguiçosos não entra (não inferimos esporte de título); sem rota/samples na fatia B (detalhe da corrida HC é resumo+ laps); deleção no HC não propaga (item na lixeira local fica `ConflictingTrash` no re-sync; purga definitiva + re-sync reimporta, mesma semântica do sha); background read (`READ_HEALTH_DATA_IN_BACKGROUND`) é decisão separada — sync da fatia B é manual/foreground; publicação em loja exigirá a declaração de uso de dados de saúde já aplicável ao app (revisar na release).
- **Emenda de aparelho (28/12/2026, validação com o usuário 0):** o sync real importou 8 sessões HC do Zepp e **nenhuma** fundiu com o TCX/FIT da mesma corrida — mesmo segundo de início e duração (Δ≤54s), mas a distância HC vem **arredondada para baixo ao km cheio** (4.899 m → 4.000 m; 5.747 → 5.000) e sem FC (o Zepp não publica `HeartRateRecord` agregado). Decisão: pares envolvendo `HEALTH_CONNECT` no `ActivityDeduplicator` aceitam duração ±120s e distância por ±1% **ou** pela janela do km cheio (`hc ≤ arquivo < hc + 1.000 m`, qualquer orientação); início ±1s continua sendo a âncora de identidade e pares arquivo×arquivo seguem estritos. Limpeza das duplicatas já criadas: apagar as HC na UI (lixeira) — o guard de identidade impede ressurreição no re-sync; purga + re-sync funde como alternate pela nova regra.
- **Re-sync de aparelho (28/12/2026, completeness check):** com as duplicatas na lixeira e o watermark limpo, um re-sync de 365 dias (a) **não ressuscitou** nenhuma (guard → `ConflictingTrash`), (b) fundiu **12 sessões HC como alternates** das TCX correspondentes pela regra do km cheio, (c) recuperou **8 corridas HC reais de outubro** nunca importadas por arquivo, e (d) importou um **fragmento de auto-detect de 4s/7m** três minutos antes de um treino real. Correção: o mapper rejeita sessões <60s como `INVALID_DURATION` (abaixo de 1 min nem `StrongRun` seriam; fragmentos de auto-detect não são corridas). As 8 duplicatas + o fragmento foram removidos do banco de aparelho por soft-delete assistido (mesmas duas escritas do `deleteActivity` do app, com backup prévio), totalizando 37 visíveis (29 originais + 8 HC legítimas) e 9 na lixeira.
- **Fora:** sync automático no resume/worker, samples temporais, rota, calorias como sinal de carga (só persistidas quando presentes), e qualquer mudança de gates do motor.
