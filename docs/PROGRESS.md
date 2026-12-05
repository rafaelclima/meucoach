# PROGRESS.md — Diário de progresso

**Atualizado:** 05/12/2026 (P2-07a A7 concluída: pré-preenchimento do calor no check-in; próximas: A8 e F1d)

## Sessão 2026-12-05 — P2-07a A7: pré-preenchimento do calor no check-in

**Objetivo:** pré-marcar “Está muito calor?” com a previsão de até 6 h apenas quando não há check-in salvo, sem rede no check-in e sem tocar no motor.

### Concluído

- **Fonte:** `HeatHint`/`HeatHintSource` e `WeatherHeatHintSource` em `app/.../ui/checkin/CheckInHeatHint.kt`. A fonte lê só `WeatherRepository.cached()` (nunca chama a rede), usa `canPrefill` (idade ≤ 6 h e hora escolhida presente) e devolve o nível, a hora-alvo no fuso do perfil e a fonte. Opt-in desligado, sem perfil, cache vazio/velho ou erro viram `null`; o ViewModel também protege o caminho com `try/catch` (relança `CancellationException`), então o check-in nunca fica preso esperando clima.
- **ViewModel:** `CheckInViewModel` recebe `HeatHintSource`; só aplica `WeatherHeat.HOT`, só quando `existing == null` e só se o usuário ainda não mexeu no calor naquele dia. O override é lembrado por `LocalDate` e `update` limpa a legenda no primeiro toque; o save também limpa a legenda. Valor salvo de hoje vence a previsão e não há redução de confiança por ausência de clima.
- **UI:** a legenda “Calor pré-preenchido pela previsão de 18h (Open-Meteo). Ajuste se necessário.” aparece abaixo do switch, com a hora e a fonte reais; sem preenchimento, nada muda. Golden `checkin-heat-prefill-dark.png` cobre o estado com switch ligado e a legenda quebrando em duas linhas.
- **Testes:** `CheckInViewModelTest` (+8: HOT sem check-in salvo, valor salvo vence, override/recomposição, NONE, UNKNOWN, indisponível, falha da fonte e save do HOT pré-preenchido), `WeatherHeatHintSourceTest` (7: HOT com hora/fonte, NONE, UNKNOWN, cache >6 h, opt-in off sem API, sem perfil e sem cache), `CheckInScreenTest` (+2: legenda visível/ausente) e `CheckInScreenshotTest` +1. `TimeDrivenStateTest` ganhou uma fonte sem clima.
- **Gates:** app 2.041, domínio 1.529, data 287, model 52; `:app:assembleDebug`, `check`, `spotlessCheck`, `koverVerify` e `verifyRoborazziDebug --tests '*CheckInScreenshotTest'` verdes. Sem dependência, schema, migração, motor, ciência ou dado real; `daily-prescription-v9` e `PrescriptionPolicy` intactos.

### Pendente

- **A8:** export dos snapshots no JSON, validação no aparelho e fechamento dos docs da P2-07a.
- **P2-07b/c:** `HeatSignal` automático e calibração histórica continuam fora desta fatia.
- **F1d:** eval dos 30 cenários e validação do Coach no S24 seguem na frente paralela.

### Próximo

1. A8: export dos snapshots e validação no aparelho.
2. P2-07b/c somente depois da P2-07a validada.


## Sessão 2026-12-05 — P2-07a A6: card do clima no Hoje

**Objetivo:** mostrar a previsão no Hoje sem número inventado, separando cidade e clima, com opt-in reativo e estados explícitos de cache.

### Concluído

- **Estado:** `TodayUiState` passou a separar `cityLabel` de `weather: TodayWeatherUi?`. O clima tem `Loading`, `Unavailable` e `Forecast` (hora-alvo, temperatura, sensação, hora da coleta e `stale`), com `headline`, linha de fonte e descrição de TalkBack. Opt-in desligado é `null`: nenhum card e nenhuma chamada de rede.
- **Fluxo:** `TodayWeatherState` observa perfil, opt-in e virada do dia; lê `cached()` primeiro (cache fresco não bate na rede), mostra cache antigo na hora e chama `refresh()` em seguida. Sem cidade/coordenadas resolve para `null` sem request; a mudança do switch em Dados reage sem reabrir a tela; a virada do dia recalcula a janela do treino.
- **UI:** card compacto `INSET` logo abaixo da saudação, com overline `CLIMA`, “Previsão 18h · 31 °C · sensação 35 °C” e “Open-Meteo · coleta 15:20”; após 3 h a caption ganha “pode estar desatualizada”. A cidade continua na linha da data, agora sem sol fixo nem temperatura falsa. TalkBack lê hora, temperatura, sensação e fonte em uma frase; em 200% data/cidade empilham e o card quebra em linhas, sem corte.
- **Testes:** `TodayWeatherUiTest` (11: opt-in off, indisponível, fuso, arredondamento, sensação sem temperatura, hora ausente, timezone inválida, stale/RECENT e TalkBack), `TodayWeatherCardTest` (7: estados, atribuição, TalkBack, off e 200%), `TodayViewModelPersistTest` (+5: off sem request, previsão fresca, toggle reativo, falha vira `Unavailable` e cidade sem coordenadas) e `TodayScreenshotTest` com os goldens `today-weather-{dark,light,stale-dark,narrow-200-dark}`; os demais goldens do Hoje não driftaram.
- **Gates:** app 2.023, domínio 1.529, data 287, model 52; `:app:assembleDebug`, `check`, `spotlessCheck` e `koverVerify` verdes; `verifyRoborazziDebug --tests '*TodayScreenshotTest'` verde. Sem dependência, schema, migração, motor, ciência ou dado real.
- **Nota:** um arquivo não rastreado `coach-token.md` bloqueou o `spotlessMiscCheck` na primeira passagem; ele não entrou no diff e já não estava presente na segunda passagem. Nenhum arquivo de token foi incluído na fatia.

### Pendente

- **A7:** pré-preenchimento do check-in com previsão ≤6 h, legenda e override; **A8:** export dos snapshots e validação no aparelho.
- **P2-07b/c:** `HeatSignal` automático e calibração histórica continuam fora desta fatia.

### Próximo

1. A7: pré-preenchimento do calor do check-in com idade ≤6 h.
2. A8: export/device e, só então, P2-07b.

## Sessão 2026-12-05 — P2-07a A5: opt-in do clima em Dados e privacidade

**Objetivo:** expor o opt-in explícito do clima (default off) sem card do Hoje nem pré-preenchimento, ligando o repositório ao consentimento real e apagando o cache ao desligar/reset.

### Concluído

- **Preferência:** `WeatherOptInStore` (`SharedPreferences` `meucoach_weather`, default off) implementa `WeatherSettings` e expõe `enabled` como `StateFlow`; o valor vale no processo e persiste entre aberturas. O `DataResetCoordinator` limpa a preferência no “apagar tudo”.
- **ViewModel:** `DataManagementViewModel` combina lixeira, perfil e opt-in; `setWeatherEnabled` liga/desliga, recusa ligar sem cidade/coordenadas e, ao desligar, chama `WeatherRepository.clear()` em `Dispatchers.IO`; ligar não faz chamada de rede (o primeiro refresh é A6). Falha na limpeza vira mensagem sem reativar o consentimento.
- **UI:** card “Clima local (Open-Meteo)” em Dados e privacidade com copy do plano, switch default off, CTA “Escolha sua cidade” (abre a edição do perfil) quando falta cidade, cidade atual, atribuição “Dados do tempo por Open-Meteo.com (CC BY 4.0)” com link para a licença e link para o guia “Dados e privacidade”; switch com content description para TalkBack; o guia de dados ganhou a frase do clima.
- **Testes:** `WeatherOptInStoreTest` (default, persistência e reset), `DataManagementViewModelTest` (off por default, ligar sem fetch, desligar apaga cache, recusa sem cidade), `DataManagementScreenTest` (toggle, CTA, atribuição e TalkBack), `DataResetCoordinatorTest` (reset limpa a preferência) e goldens `data-management-{dark,light}` regravados. A suíte completa do app segue verde.
- **Gates:** `:core:model:test` 52, `:core:data:testDebugUnitTest` 287, `:app:testDebugUnitTest` 1.996, `:app:assembleDebug`, `spotlessCheck`, `check` e `koverVerify` verdes no worktree isolado. `DataManagementScreenshotTest` e `GuideScreenshotTest` verdes no `verifyRoborazziDebug`; o gate completo ainda falha em testes alheios à fatia: `TodayLoadScreenshotTest` (2 goldens) e `TodayLoadChartScreenshotTest` (4) falham também em worktree limpo do `origin/dev` `f04f18f`; `StoryStudioScreenshotTest` falhou uma vez na suíte paralela e passou isolado.
- Sem dependência nova, schema, migração, motor ou ciência; `daily-prescription-v9` intacto.

### Pendente

- **A6:** card do Hoje com estados/atribuição; **A7:** pré-preenchimento do check-in; **A8:** export dos snapshots e validação no aparelho.
- **P2-07b/c:** `HeatSignal` automático e calibração histórica continuam fora desta fatia.

### Próximo

1. A6: card do Hoje sem número falso e com fonte/hora.
2. A7: pré-preenchimento do check-in com idade ≤6 h.
3. A8: export/device e, só então, P2-07b.

## Sessão 2026-12-05 — Coach F1c: consentimento v4, card, oferta e toggle (ADR 0078)

**Objetivo:** fechar a UI da análise da última corrida — consentimento v4, card determinístico com narrativa opcional, oferta de corrida nova, análise automática com limites e integração na thread — sem schema, motor, ciência ou dependência nova.

### Concluído

- **Consentimento v4:** `CoachConsentStore.CONSENT_VERSION = 4`; grant v3 não cobre o payload ampliado e exige novo aceite. Convite e sheet “Como funciona” listam corridas (pace, FC, parciais), plano, prescrições, check-in, sono, RHR, HRV, SpO2, provas e guia; nome, mapa, GPS e arquivo original continuam fora. O `DataResetCoordinator` apaga também as preferências de análise nova.
- **Card:** `CoachRunAnalysisCard` mostra o determinístico antes da rede: resumo executado, três seções (IA quando validada; fallback determinístico quando não), parciais, comparação com a prescrição, `missing` explícito e “Dados usados” expansível. Estados loading/ready/fallback/erro; ações “Ver corrida”, “Como correr hoje” e “Ajustar a semana” só quando o `suggestedAction` permite. Layout empilha em 200%, headings e `isTraversalGroup` para TalkBack.
- **Oferta:** `CoachRunAnalysisOfferCard` para a corrida mais recente sem análise salva. O CTA abre o card determinístico até sem IA; a narrativa só é chamada com consentimento v4.
- **Store/toggle:** `CoachNewRunStore` guarda `lastSeenActivityId`, `lastAnalyzedActivityId`, o toggle (padrão ligado nesta fase) e o contador diário. Máx. 1 por atividade, 3 tentativas automáticas por dia; sem worker e sem IA no primeiro paint sem corrida nova. O toggle vive no sheet “Como funciona” e ligá-lo analisa a oferta pendente.
- **Thread/ViewModel:** `CoachRunAnalysisFlow` passou a publicar primeiro o determinístico e depois a narrativa; o `CoachViewModel` mantém um único `runAnalysis`, serializa chamadas com `Mutex`, reaproveita cache/dedupe e marca a atividade como analisada só quando a narrativa válida chega. O cartão aparece uma vez; resposta persistida do mesmo `inputsHash` é escondida por hash. Revogar limpa card, oferta, thread e cache e bloqueia a chamada em voo.
- **Testes:** `CoachConsentStoreTest` (v3→v4), `CoachNewRunStoreTest` (toggle, IDs, teto diário e reset), `CoachRunAnalysisCardTest` (dados, seções, dados usados, ações, loading, fallback, erro, 200% e oferta), `CoachRunAnalysisLabelsTest` (alvo × executado, corrida livre, ausência), `CoachScreenTest` (oferta, card na thread sem duplicata e toggle) e `CoachViewModelTest` (auto, oferta, grant, toggle, limite, dedupe, retry, revogação e corrida já analisada). Goldens `coach-run-analysis-{dark,light,200-dark}.png`.
- **Gates:** `:core:domain:test` 1.529, `:app:testDebugUnitTest` 1.988, `:app:assembleDebug`, `spotlessApply`/`spotlessKotlinCheck`, `check -x spotlessMiscCheck`, `koverVerify`, `verifyRoborazziDebug` e `-p infra/coach-proxy test` 44 verdes, executados em worktree isolado a partir do commit da F1c; sem dado real no diff.
- Sem schema, migração, motor, ciência ou dependência nova. O fixture de `OnboardingValidatorTest` (“keeps legacy coordinates…”) foi corrigido no commit de clima `f04f18f6`; a suíte do app ficou 100% verde nesta execução.

### Pendente

- **F1d:** eval dos 30 cenários e validação no S24 com token, incluindo toggle ligado/desligado, falha de rede, revogação e esteira sem GPS.
- **Decisão de fatia:** o parser reconhece “corrida de hoje/ontem” (`dayOffset`), mas a fonte ainda carrega a última corrida; honrar o dia explícito fica para a F1d/F4 se continuar no produto.

### Próximo

1. Pedir autorização e implementar a F1d (eval/aparelho).
2. P2-07a A5–A8 no trabalho paralelo, sem tocar nos arquivos do Coach.

## Sessão 2026-12-05 — P2-07a A3+A4: cliente Open-Meteo e repositório cache-first

**Objetivo:** implementar o adaptador HTTP e o cache de clima sem UI e sem tocar no motor determinístico.

### Concluído

- **Chave canônica:** `weatherCoordinateText`/`weatherLocationKey` em `core:model` com 2 casas e `Locale.ROOT`; `-0.00` normalizado; a mesma string vai na query e no cache.
- **A3:** `WeatherApi`/`WeatherRequest`/`WeatherFetchResult` e `OpenMeteoClient` com GET de `latitude`/`longitude` (2 casas), `hourly` completo, `timezone` IANA, `forecast_hours=48`, `timeformat=unixtime`, celsius/kmh/mm; `User-Agent: MeuCoach/<versionName>` (o DI usa `BuildConfig.VERSION_NAME`); timeout de 10 s; `HttpURLConnection` + `org.json`; epoch UTC preservado e fuso do perfil aplicado na seleção; campos ausentes/inválidos viram `null`; 4xx/5xx, JSON inválido, arrays vazios e falha de IO viram `Unavailable`, sem logar coordenadas ou corpo.
- **A4:** `WeatherSettings` (`isEnabled`) injetável; `WeatherRepository` cache-first; opt-in off → `Disabled` sem rede; sem cidade/coordenadas → `Unavailable` sem rede; chave `lat,lon` de 2 casas; TTL de 3 h (cache fresco não bate na rede); pré-preenchimento até 6 h; contexto visual até 24 h; falha de rede usa cache válido ou `Unavailable`; janela de 48 h e `nearestTo` com tolerância de 90 min; alvo no horário habitual, hora atual sem horário ou após 60 min; `clear()` e `pruneOld()` (90 dias); trabalho em `Dispatchers.IO`. O DI mantém `WeatherSettings { false }` até a A5; o startup expurga o cache e “apagar tudo” remove `weather_snapshots`.
- **Testes:** `OpenMeteoClientTest` (query/UA/timeouts, parse/fuso, campos ausentes, HTTP 4xx/5xx, JSON inválido, arrays vazios, IO), `WeatherRepositoryTest` (opt-in, coordenadas, cache hit/miss/TTL/stale, fallback, cidade/fuso, `REPLACE`, alvo, prune, clear e thread), `WeatherTest` (locationKey) e `UserDataRepositoryTest` (reset apaga o cache). Fixture sintética em `core/data/src/test/resources/weather/`, sem dados reais.
- **Dívida A1+A2:** o fixture `OnboardingValidatorTest` “keeps legacy coordinates…” agora tem `name`, eliminando a única falha da suíte do app.
- **Gates:** `:core:model:test` 52, `:core:data:testDebugUnitTest` 287, `:app:testDebugUnitTest` 1.957, `:app:assembleDebug`, `spotlessCheck`, `check` e `koverVerify` verdes. A validação do app foi feita em worktree isolado a partir de `02043975` porque o diretório principal recebeu, durante a sessão, alterações não commitadas de outra frente (F1c); nenhum arquivo do Coach entrou no diff.
- Sem dependência nova, schema, migração, motor ou ciência; `daily-prescription-v9` intacto.

### Pendente

- **A5:** opt-in real no Perfil/Dados implementando `WeatherSettings` e `clear()` ao desligar.
- **A6:** card do Hoje usando `cached()`/`refresh()` com estados e atribuição; **A7:** pré-preenchimento do check-in com idade ≤6 h; **A8:** export dos snapshots no JSON e validação no aparelho.
- **P2-07b/c:** `HeatSignal` automático e calibração histórica continuam fora desta fatia.

### Próximo

1. A5: opt-in e privacidade no Perfil/Dados.
2. A6/A7: card do Hoje e pré-preenchimento, sem alterar o motor.
3. A8: export/device e, só então, P2-07b.

## Sessão 2026-12-04 — Coach F1b: dados, contrato, proxy e ViewModel (ADR 0078)

**Objetivo:** ligar a análise da última corrida de ponta a ponta no app — fonte Room somente leitura, contrato HTTP com `mode`/`facts`/`sections`/`factsUsed`, prompt de análise no proxy e orquestração no ViewModel — sem UI/card, sem consentimento v4, sem schema, motor, ciência ou dependência nova.

### Concluído

- **Fonte:** `CoachLastRunSource`/`RoomCoachLastRunSource` leem `CoachSignalsSource` + `ActivityRepository` + plano/prescrição + `GetSessionComparison` + `CoachNextSource` + `TimeProvider`; escolhem a corrida/esteira mais recente, ignoram a lixeira, preferem a vinculada à sessão no mesmo dia e caem na mais recente; corrida de outra semana busca a semana correspondente; sem sessão = corrida livre; sem corrida = `null`. `CoachLastRunData.toRunInput()` leva laps/samples só para o cálculo on-device; o pacote não carrega nome, device, arquivo, GPS nem timestamps UTC.
- **Prompt/API:** `CoachFreeAnswerPrompt` ganhou `mode` (default CHAT) e `facts` (default vazio); ANALYSIS exige ≥1 pacote. `HttpCoachApi.payload` envia `mode` e `facts` (id, kind, text, numbers, sensitivity, sourceLabel) mantendo `allowed*`; `parse` aceita `sections`/`factsUsed` e o formato antigo `title/body/bullets`, e rejeita seções/fatos malformados com `IOException` (fallback).
- **Proxy:** `SYSTEM_RUN_ANALYSIS` é escolhido quando `kind=free-answer` e `mode=ANALYSIS`; exige responder só dos pacotes citados em `factsUsed`, separa ALVO × EXECUTADO, permite pace/FC/distância/duração/RPE/parciais dos fatos, impõe `title/body/sections/factsUsed/suggestedAction`, 3 seções, 2.500 caracteres, `ADJUST_WEEK` só com confirmação e mantém as proibições de diagnóstico/nutrição/musculação/código interno. `buildOpenRouterBody`/`buildDeepSeekBody` usam o prompt efetivo.
- **ViewModel:** `CoachRunAnalysisFlow` concentra a fatia; o ramo `ANALYZE_LAST_RUN` deixou a ponte e agora carrega a corrida, calcula `CoachRunAnalysis`, monta o pacote, chama `free-answer` com `mode=ANALYSIS`, valida com `validateWithFacts` e só publica/persiste `ANSWER` válido. Sem corrida → resposta determinística com CTA de importação; falha/inválido → fallback determinístico efêmero (não persiste). Cache em memória `run|{activityId}|{prescriptionId}|{engineVersion}|{promptVersion}`, `inputsHash` estável e dedupe por `(origin, inputsHash)`; `recentTurns` do dia seguem no payload; revogar limpa a thread e o cache e bloqueia a chamada em voo.
- **Testes:** `RoomCoachLastRunSourceTest` (8: última, lixeira, vínculo, corrida livre, semana anterior, sem corrida, esteira/outros esportes e pacote sem device/GPS/arquivo); `CoachApiTest` (+6: payload, sections/factsUsed, envelope, legado, inválidos); `CoachFreeAnswerPromptTest` (3); `CoachViewModelTest` (+7: intenção, sem corrida, cache, fallback inválido/rede, revogação em voo, recentTurns); `RunAnalysisPromptTest` (6). Domínio 1.529, app 1.940 (sem a classe paralela), data 256, model 51, proxy 44; 0 falhas na suíte executada.
- **Gates:** `:core:domain:test`, `:app:assembleDebug`, `spotlessKotlinCheck`, `spotlessMiscCheck` e proxy tests verdes; `check -x spotlessMiscCheck` e depois `check` completo (com o subconjunto de app) verdes, incluindo detekt, lint e `koverVerify` de domain/data/app. A suíte `:app:testDebugUnitTest` completa tem 1 falha alheia ao diff em `OnboardingValidatorTest` ("keeps legacy coordinates…"), do trabalho paralelo de clima já commitado (`ab80596`); os 1.956 demais testes do app passam. A execução com um init script temporário excluindo só essa classe (fora do repo) ficou verde em 1.940 testes.
- Sem dependência nova, schema, migração, motor, ciência ou dado real. O consentimento continua v3; v4, card, oferta, toggle e análise automática ficam para F1c.

### Pendente

- **F1c:** `CoachConsentStore` v4 + copy, `CoachRunAnalysisCard`, oferta de corrida nova, `CoachNewRunStore` e toggle de análise automática, testes/goldens/200%/TalkBack.
- **F1d:** eval de 30 cenários e validação no S24 com token.
- **Decisão de fatia:** o parser já reconhece “corrida de hoje/ontem” com `dayOffset`, mas a fonte F1b carrega a última corrida; honrar o dia explícito fica para a F1c/F4, se for mantido no produto.
- **Suíte completa:** a falha de `OnboardingValidatorTest` do clima precisa ser corrigida no trabalho paralelo para o `:app:testDebugUnitTest` ficar 100% verde.

### Próximo

1. Pedir autorização e implementar a F1c (UI/consentimento v4).
2. F1d (eval/aparelho).
3. P2-07a A3/A4 em paralelo, sem tocar nos arquivos do Coach.

## Sessão 2026-12-04 — P2-07a A1+A2: catálogo de cidades e cache de clima (schema v24)

**Objetivo:** começar a P2-07a pelos dados: coordenadas de cidade no perfil e a tabela de cache de clima, sem rede e sem tocar no motor.

### Concluído

- **`CityCatalog`** (`core:model`): 19 cidades com centroides de 2 casas, nomes únicos, `Coordinates` validado e `AthleteProfile.weatherCoordinates()` com fallback por nome para perfis legados. `AVAILABLE_CITIES` no app passa a derivar do catálogo.
- **Onboarding:** `OnboardingForm.toProfile` preenche `latitude`/`longitude` pela cidade selecionada, limpa quando a cidade é removida e preserva coordenadas de cidade legada desconhecida quando o nome não muda. Nenhum campo visual novo.
- **Modelo de clima:** `WeatherSnapshot`/`WeatherForecast`/`WeatherHeat`/`WeatherSource`; classificação `HOT` por T > 26 °C **ou** ponto de orvalho > 20 °C usando o dado disponível, `UNKNOWN` só quando nenhum limiar é atingido e falta um valor; ausentes ficam `null`.
- **Room v24:** `weather_snapshots` com `WeatherSnapshotEntity`, DAO (range/get/replace/prune/deleteAll), mapper de domínio e índices único `(locationKey, validAtEpochSec)` + `fetchedAtEpochSec`; schema `24.json` exportado.
- **Migração 23→24:** cria a tabela vazia, sem backfill e sem reescrever dados; teste de migração e teste de DAO cobrem REPLACE por cidade/hora, filtro, prune e clear.
- **Docs:** `DATA_MODEL.md` v2.0 (schema v24, `weather_snapshots`, `HeatLevel` NONE/HOT), `ARCHITECTURE.md` (Room v24, entidade e migração), `TESTING.md` (cadeia 1→24 e testes novos) e handoff da próxima fatia em `docs/HANDOFF_P2_07_CLIMA.md`.
- **Testes/build:** `:core:model:test` verde; `:core:data:testDebugUnitTest --tests 'com.meucoach.core.data.db.*' --tests 'com.meucoach.core.data.weather.*'` verde; `:app:assembleDebug` verde. `spotlessApply` formatou os arquivos desta fatia; mapper de domínio coberto por round-trip.
- Sem dados reais, sem dependência nova e sem alteração de motor/prescrição.

### Pendente

- **A3/A4:** cliente Open-Meteo, parser, repositório/cache, TTL e opt-in.
- **A5–A7:** toggle no Perfil/Dados, card do Hoje e pré-preenchimento do check-in.
- **Validação no `:app`:** os testes de onboarding/UI não puderam ser executados porque o trabalho paralelo do Coach F1b deixou `CoachViewModelTest` sem o parâmetro `lastRun`; o `spotlessCheck` global também está bloqueado por arquivos do Coach em edição. Nenhum desses arquivos foi tocado por esta fatia.

### Próximo

1. A3: `WeatherApi`/`OpenMeteoClient` com fixture sintética e timeout.
2. A4: `WeatherRepository` com TTL 3 h, stale 6 h, opt-out e expurgo.
3. A5–A7: opt-in, card do Hoje e pré-preenchimento; rodar os testes do `:app` quando o F1b estabilizar.

## Sessão 2026-12-04 — P2-07: clima como contexto ambiental (ADR 0079, docs-only)

**Objetivo:** documentar se o clima da cidade deve entrar no motor e planejar a
implementação em fatias antes de tocar em código.

### Concluído

- **ADR 0079** (`docs/adr/0079-weather-context.md`): clima é contexto ambiental, não métrica de carga; não entra em TRIMP/CTL/ATL/ACWR, prontidão ou plano semanal. A P2-07a usa Open-Meteo com opt-in para pré-preencher o calor do check-in e mantém o motor em `daily-prescription-v9`; a P2-07b documenta o `HeatSignal` automático com fonte/proveniência e a P2-07c a calibração histórica.
- **Plano** (`docs/PLANO_P2_07_CLIMA.md`): decisões fechadas, contrato do Open-Meteo, `weather_snapshots` (schema v24), catálogo de cidades/coordenadas, janela do treino, threshold `T > 26 °C || ponto de orvalho > 20 °C`, estados de UI, privacidade, testes e fatias A1–A8/B1–B6/C1–C5.
- **Decisões do usuário:** opt-in explícito default off; autorreporte vence a previsão; pré-preencher em vez de automatizar na primeira fatia; Room com snapshots; Open-Meteo (free não comercial, CC BY 4.0) como provedor.
- **Ciência:** `EV-MANTZIOS-2022` e `EV-ACSM-2023` adicionados ao catálogo; `R-PLAN-07` continua `LIMITED`; WBGT fica fora do v1.
- **Docs:** `PRODUCT.md` v1.6 com clima como contexto da Fase 2, `PRD_COACH_CORRIDA.md` FR-017/BL-031 reconciliados com P2-07a, `ROADMAP.md` P2-07 dividido em a/b/c, `DECISIONS.md` revisão 2.10 e linha do ADR 0079.
- Nenhum código, schema, motor, regra científica aplicada ou dependência alterados; nenhum dado real no diff. `spotlessMiscCheck` verde; os demais gates não foram executados porque a sessão é docs-only. A sessão paralela do Coach F1a segue registrada abaixo.

### Pendente

- **P2-07a:** catálogo de cidades/coordenadas, modelo/DAO/migração v24, cliente Open-Meteo, repositório/cache, opt-in no Perfil/Dados, card no Hoje e pré-preenchimento do check-in.
- **P2-07b:** `HeatSignal` automático, `daily-prescription-v10`, precedência, proveniência, hash por classe, override de esteira.
- **P2-07c:** Open-Meteo Historical, calibração descritiva e fato read-only no Coach.
- Validação no aparelho do usuário 0: opt-in off/on, offline, pré-preenchimento, override, troca de cidade e virada de dia.

### Próximo

1. A1: `CityCatalog` + coordenadas no onboarding + fallback legado.
2. A2: `weather_snapshots` e migração 23→24.
3. A3/A4: cliente Open-Meteo + repositório/cache.
4. A5–A7: opt-in, card do Hoje e pré-preenchimento do check-in.
5. A8: docs/gates e validação no aparelho; só então P2-07b.

## Sessão 2026-12-04 — Coach F1a: domínio da análise da última corrida (ADR 0078)

**Objetivo:** implementar a metade pura da F1 — pacotes de fatos, splits, análise determinística, parser e validador — sem Android/Room/Hilt/rede/UI, sem schema, motor ou ciência.

### Concluído

- **Pacotes de fatos:** `CoachAnswerMode`, `CoachFactKind`, `CoachFactSensitivity`, `CoachFactNumbers` (minutos, %, km, contagens, paces em s/km e FC em bpm), `CoachFactPack` com ID estável e `CoachSection`; `fromText` extrai todo número impresso e `toAllowList` alimenta o validador.
- **Splits:** `RunSplitCalculator` puro usa laps quando cobrem ≥98% da distância, senão integra samples por velocidade (esteira, sem GPS) ou haversine; escala para a distância gravada quando o desvio é ≤25%; a última parcial é marcada; FC/elevação só quando existem; sem dados → lista vazia + `SPLITS`.
- **Análise:** `CoachRunInput` + `CoachRunAnalysisCalculator` produzem `CoachRunAnalysis`/`CoachRunHalves` com duração, distância, pace médio/melhor (parciais completas), FC média/máx, cadência, elevação, parciais, metades/variação, comparação, insights (reuso de `ActivityInsightsCalculator`), prontidão/check-in, próximo treino e `missing`; `wentWell`/`watch`/`applyNext` são fallback determinístico, sem regra nova.
- **Pacote da corrida:** `CoachRunAnalysisPackBuilder` gera texto compacto com `EXECUTADO` × `ALVO`, parciais, metades, comparação, prontidão, check-in, próximo treino e dados ausentes; sem data com dígitos, GPS, nome, arquivo ou samples; todo número entra em `CoachFactNumbers`.
- **Parser:** `ANALYZE_LAST_RUN` reconhece "analisa/avalia/como foi + última corrida/último treino/atividade" e "analisa a corrida de hoje/ontem" (com `dayOffset`); não confunde com `ASK_SESSION`/`ASK_REVIEW`; comparação de duas corridas ou dia específico → `ASK_CLARIFY`; "avalia meu treino" mantém o caminho aberto existente.
- **Validador:** `CoachNumberAllowList.paces/heartRates`; `CoachAnswerMode.ANALYSIS` com 3–4 seções, 600 chars/seção, 2.500 no total e `factsUsed` obrigatório com número pessoal; IDs desconhecidos inválidos; `validateWithFacts` monta o allow-list só dos pacotes citados; ação sugerida restrita a `NONE`/`ADJUST_WEEK`/`MISSED_SESSION`/`LESS_TIME`; médico, prescrição estrutural, código interno e memória seguem barrados; CHAT mantém o comportamento.
- **Ponte de compilação:** `CoachViewModel.route` ganhou o ramo `ANALYZE_LAST_RUN` apontando para o dossiê aberto existente até a F1b; nenhuma UI/card ou chamada de análise foi implementada.
- **Testes:** 5 arquivos de domínio novos + extensões em `FreeInputParserTest` e no validador; domínio 1.526, app 1.940, data 246, model 41 (3.753 no total), 0 falhas. Inclui splits por laps/samples/esteira/GPS, parcial final, ausência de FC/elevação, metades/deriva, corrida livre, pack sem data/GPS, invariante "todo número impresso está no allow-list", parser e os casos ANALYSIS do validador.
- **Gates:** `:core:domain:test`, `spotlessCheck`, `check` (3m04s; inclui detekt, lint e `koverVerify`) e `:app:assembleDebug` verdes. O primeiro `check` caiu em um crash interno do lint em `NavigationTest.kt` (FIR, alheio ao diff); `:app:lintDebug` e o `check` seguinte passaram. Na última passagem, o `spotlessMiscCheck` acusou apenas o `docs/adr/0079-weather-context.md` não rastreado (trabalho paralelo, não tocado); `spotlessKotlinCheck`, `check -x spotlessMiscCheck`, `koverVerify` e `assembleDebug` verdes.
- Sem dependência nova, schema, migração, motor, ciência ou dado real.

### Pendente

- **F1b:** `CoachLastRunSource`/`RoomCoachLastRunSource`, extensão de `CoachFreeAnswerPrompt`/`HttpCoachApi.parse` para `mode`/`facts`/`sections`/`factsUsed`, `SYSTEM_RUN_ANALYSIS` no proxy, `answerLastRunAnalysis` + cache/fallback no ViewModel e remoção da ponte.
- **F1c:** card determinístico, oferta de corrida nova, consentimento v4 e toggle de análise automática.
- **F1d:** eval de 30 cenários e validação no S24 com token.

### Próximo

1. Pedir autorização e implementar a F1b (dados + contrato + proxy + ViewModel).
2. F1c (UI/consentimento v4) e F1d (eval/aparelho).

## Sessão 2026-12-04 — Coach: leitura ampliada e fala livre (ADR 0078, docs-only)

**Objetivo:** registrar a nova camada do Coach — leitura local read-only, fala ampliada com números verificados, consentimento v4 e análise da última corrida como primeira fatia — sem implementar código nesta sessão.

### Concluído

- **ADR 0078** (`docs/adr/0078-coach-read-only-data-and-open-voice.md`): três camadas (motor decide, app lê, IA fala), `CoachFactPack` read-only, validação por `factsUsed`, pace/FC verificados, consentimento v4, postura ativa (oferta após corrida + análise automática opcional) e proibição de ferramentas de escrita.
- **Decisão 4 fechada:** dois passes JSON na F4; tool calling nativo só é reavaliado depois do eval da F4. A F1 usa um pacote único e não depende do transporte.
- **Plano técnico** (`docs/PLANO_COACH_LEITURA_AMPLIADA.md`): fluxo da F1, tipos de domínio, fonte Room read-only, extensão do prompt/API/validador, card `CoachRunAnalysisCard`, consentimento v4, testes, gates, ordem F1a–F1d e critérios de aceite.
- **Regras do projeto:** `AGENTS.md` §3.5/§3.6 e §4 atualizados (a IA pode ler/analisar via API read-only; nunca decide carga, pace ou plano; nome/GPS/arquivo bruto continuam fora).
- **Índice:** `DECISIONS.md` com a revisão 2.09 e a linha do ADR 0078.
- Nenhum código, schema, motor, ciência ou dependência alterados; nenhum dado real no diff. Gates de build não foram executados porque a sessão é docs-only.

### Pendente

- Implementar a F1 em fatias: F1a domínio (pacotes, splits, análise, validador), F1b dados/proxy (fonte Room, payload, parser, prompt), F1c UI/consentimento v4 (card, oferta, toggle), F1d eval/aparelho.
- Copy e teste do consentimento v4; análise automática com limites (1/atividade, 3/dia).
- Eval de 30 cenários e validação no S24 com token.

### Próximo

1. F1a: `CoachFactPack`/`CoachFactNumbers`, `RunSplitCalculator`, `CoachRunAnalysis` e `ANALYZE_LAST_RUN` com testes de domínio.
2. F1b: `CoachLastRunSource` + payload/parser + `SYSTEM_RUN_ANALYSIS`.
3. F1c: `CoachRunAnalysisCard` + consentimento v4 + oferta ativa.
4. F1d: eval e aparelho; atualizar `PROGRESS.md` e o plano com os resultados.

## Sessão 2026-12-04 — Story: replay 3D ao vivo (ADR 0077)

**Objetivo:** entregar o visual de replay 3D de mercado no Story Studio — câmera de perseguição contínua, prédios com volume e rota alinhada — sem trocar a stack e mantendo o modo aéreo existente.

### Concluído

- **Receita:** `StoryCameraMode` (`AERIAL`/`CHASE`) em `StoryRecipe`; codec v3 (v1/v2 → `AERIAL`), seletor “Câmera” no card de vídeo do Studio, desabilitado em low-RAM com explicação. Presets preservam a escolha.
- **Câmera pura:** `StoryRouteGeometry` (distância geodésica, ponto/bearing por corda de 50 m, look-ahead) e `StoryChaseCamera` (overview → chase 50°/15,8 → pullback, intro 2,4 s, outro 2,0 s, push-in discreto nos cards e bearing com janela temporal de 0,45 s); interpolação pelo caminho mais curto.
- **Ritmo:** piso de 45 s no replay 3D (60 s a partir de 10 km); 15/30 s desabilitados no Studio e receitas antigas elevadas ao piso, para o mapa não parecer acelerado demais.
- **Renderer ao vivo:** `StoryReplayActivity` foreground com `MapView` em texture mode 9:16; `MapViewReplayHost` aplica a câmera, espera o frame apresentado e captura a `TextureView`; a rota é projetada pela `MapView.projection` (mesma câmera), com prévia da rota em um `View` sobre o mapa.
- **Composição:** `StoryFrameRenderer.renderLive` reutiliza header/cards/final/attribution/route painter; `StoryReplayExporter` faz producer/consumer (canal de 1 frame) com o encoder Surface existente, gera capa 9:16 e póster 4:5 e publica no MediaStore. Progresso/cancelamento reais; sair do app cancela com mensagem.
- **Mapa:** estilo autoral mantém `building-3d` (fill-extrusion), remove sprites/ícones/patterns que aparecem como placeholder quando o sprite falta; `STYLE_VERSION` do cache sobe para 2; `StoryMapStyleLoader` compartilha estilo entre snapshot e replay (antes o renderer tinha a lógica duplicada).
- **Fluxo:** `generateStory` com `CHASE` não chama o Worker; expõe um `StoryReplayRequest` de uso único, a tela abre a Activity e adota o resultado no mesmo card `Done`/`Error`. `AERIAL` segue idêntico.
- **Testes:** `StoryChaseCameraTest` (geometria, bearing 350→10°, overview/chase/pullback, continuidade, rota inválida e progresso por vértice), `StoryRecipeCodecTest` (v3 + legados), `OpenFreeMapStyleTest` (prédios, ícones/patterns), `StoryStudioContentTest` (seleção/TalkBack), `ActivityDetailViewModelTest` (CHASE não enfileira Worker, Done/cancelado/erro) e `StoryRouteSourceTest`/`StoryRoutePainterTest` (pixels com progresso geográfico e máquina de estados do avatar).
- **Validação no emulador:** MP4 1080×1920/30 fps, capa/pôster publicados, rota desenhada e câmera em movimento; prédios extrudados apresentam artefato de cor no SwiftShader (renderer de software).
- **Validação no S24 Ultra (04/12/2026):** replay real da corrida de 01/12 (4,78 km) disparado pelo contrato da Activity com a receita `CHASE`; MP4 de 15 s 1080p30, capa 9:16 e pôster 4:5 gerados sem erro. Prédios extrudados corretos (o artefato era só o SwiftShader do emulador), rota lima sobre a rua, avatar e card KM 2 no lugar. A rota de ida e volta aparece como duas linhas paralelas quando o GPS volta pela mesma rua — comportamento dos dados, não regressão; os arquivos de teste foram apagados da galeria e o APK final (Activity não exportada) foi reinstalado.
- Nenhum dado real no diff; nenhuma dependência nova.

### Correção pós-validação — avatar sincronizado com a rota

- **Sintoma:** no replay 3D o pin do avatar andava fora do trajeto desenhado. A posição vinha de `PathMeasure.length * progress`; sob câmera inclinada, o comprimento em pixels não é proporcional à distância geográfica (a base da tela estica e o horizonte comprime), então o avatar atrasava ou adiantava em relação ao corredor e à rota.
- **Correção:** cada pixel projetado passou a carregar seu progresso geográfico (`StoryRouteGeometry.progressAt`), preservado pelo Douglas–Peucker. `StoryRouteSource.prefixAt` desenha o trecho percorrido e posiciona o avatar no ponto real de progresso; `StoryMapSnapshot.routeProgress`/`StoryLiveFrame.routeProgress` levam o dado até o renderer. Os ticks de km usam a mesma interpolação. O caminho aéreo continua no `PathMeasure` quando não há progresso.
- **Testes de regressão:** `StoryRouteSourceTest` prova que uma rota com espaçamento de tela desigual posiciona o marco por distância (x=100 no meio, não x=500) e valida limites/contrato do array; `StoryRoutePainterTest` garante que o marcador devolvido pelo painter é o ponto geográfico do frame; `StoryChaseCameraTest` cobre `progressAt` dos vértices.

### Correção pós-validação — linhas atravessando a tela

- **Sintoma:** em alguns frames apareciam linhas de rota atravessando a tela, fora das ruas. Eram segmentos que ligavam vértices de trechos não visíveis (atrás da câmera/fora do horizonte) aos trechos visíveis.
- **Correção:** `StoryVisibleRegion` testa cada vértice contra o quadrilátero de `VisibleRegion` da MapLibre (em Mercator); `MapViewReplayHost` corta a rota em contornos visíveis e marca quebras. `StoryRouteSource`/`StoryRoutePainter` e a prévia da Activity usam `moveTo` nas quebras, então nenhum `Path` liga trechos escondidos. Se o progresso cair num trecho escondido, o avatar não é desenhado. Os pontos de início/fim também saem do modo chase, onde podiam virar pontos soltos.
- **Testes de regressão:** `StoryVisibleRegionTest` cobre quadrilátero reto e rotacionado; `StoryRouteSourceTest` cobre quebra, trecho escondido sem marcador e contrato do array; o caminho aéreo sem progresso continua no `PathMeasure`.

### Pendente

- **Revisão visual do usuário 0:** abrir o Studio no S24 e gerar pelo botão “Gerar vídeo” (o caminho por contrato da Activity já foi validado; falta o toque na UI e a conferência do resultado/card Done).
- **Memória/performance:** medir pico do MapView + encoder no S24 e em mid-range 4 GB (o modo 3D é bloqueado em low-RAM).
- **Prévia do Studio:** a prévia de 3 frames continua aérea; o replay 3D só aparece na tela de geração (avaliar um frame estático de perseguição em fatia futura).
- **Ida e volta:** avaliar um merge/snap dos trechos que retornam pela mesma rua para reduzir a linha dupla em corridas out-and-back.
- Atualizar goldens se a prévia/Studio mudar; os atuais não driftaram.

### Próximo

1. Abrir o Studio no S24 e concluir a revisão visual do fluxo completo.
2. Medir memória/tempo em aparelho real e no mid-range 4 GB.
3. Avaliar controles de replay (pause/velocidade) apenas se virarem um player, não no export.

## Sessão 2026-12-04 — Corridas: diário de instrumento

**Objetivo:** subir o nível da aba Corridas sem perder a densidade: meses como capítulos em cartão, linha com bloco de data e números primeiro, imports rebaixados ao rodapé e topo mais curto.

### Concluído

- **Capítulos mensais:** cada mês vira um `McCard` recolhível (superfície, raio 28, cabeçalho de 20sp + resumo `N corridas · X km`), com as corridas dentro e divisores entre elas. O mês corrente continua abrindo por padrão; quando ele tem menos de 3 corridas, o mês anterior também abre para a tela não nascer vazia. O teto de 10 corridas e o estado salvo permanecem.
- **Linha de leitura:** bloco de data (`surface/inset`, dia em 18sp tabular + dia da semana em 11sp), distância em 18sp, mês/hora/duração em 12sp e ritmo em 18sp com o label `RITMO`; esportes diferentes de corrida prefixam a modalidade. Em `fontScale >= 1.5` a linha empilha o ritmo em vez de cortar.
- **TalkBack:** a linha esconde os fragmentos visuais e expõe uma frase única com data, distância, duração e ritmo; o `testTag` é preservado no mesmo nó.
- **Imports:** concluídos viram uma linha neutra de 48 dp (“N imports concluídos”) com `stateDescription` e chevron; falhas/pendências continuam em cards visíveis. O “Ver” em lima saiu.
- **Topo:** uma linha (“FIT, TCX ou GPX · só no aparelho.”) e CTA “Importar” de 48 dp; o lima volta a ter um único papel de ação na tela.
- **Formatadores:** `formatDayOfMonth`, `formatWeekdayShort`, `formatMonthShort`, `formatTimeOfDay`, `activitySecondaryLabel` e `activityPaceValue`, com testes.
- **Testes:** `ActivitiesScreenTest` cobre mês recente rico (3+ corridas), mês recente escasso abrindo o anterior, expandir/recolher, teto de 10, 200%, frase de acessibilidade e imports; `ActivityFormattersTest` cobre as peças da linha; `ActivitiesScreenshotTest` cobre dark/light/200%.
- **Goldens:** `activities-dark`, `activities-light` e `activities-narrow-200-dark` regravados e revisados.
- **Gates:** `:app:testDebugUnitTest --no-parallel` verde (1.909 testes, 1m57s na reexecução), `check` verde (7s; inclui `spotlessCheck`, lint e `koverVerify`), `verifyRoborazziDebug --tests "*ActivitiesScreenshotTest"` verde e `assembleDebug` verde. A primeira execução do `check` caiu no flake conhecido de `TodayViewModelPersistTest`; verde isolado e na suíte completa reexecutada.

### Ajuste pós-validação — copy do topo

- **Sintoma:** o subtítulo curto “FIT, TCX ou GPX · só no aparelho.” não dizia de onde vinha o arquivo nem o que estava sendo importado; o usuário 0 apontou que o texto ficava solto.
- **Correção:** “Importe a corrida exportada pelo seu relógio ou app (FIT, TCX ou GPX). Tudo é lido no aparelho, sem enviar dados para a nuvem.” — origem, formatos e privacidade em um parágrafo curto.
- **Goldens:** `activities-dark`, `activities-light` e `activities-narrow-200-dark` regravados; em 200% o texto quebra em mais linhas sem corte.

### Pendente

- Nenhum passo pendente desta fatia.

### Próximo

1. Seguir para o próximo item do roadmap.

## Sessão 2026-12-03 — Corridas: histórico mensal compacto

**Objetivo:** encurtar a aba Corridas trocando o feed de cards completos por um diário agrupado por mês, com linhas compactas e imports resumidos.

### Concluído

- **Agrupamento de apresentação:** `ActivityMonthSection`/`activityMonthSections` puramente por `YearMonth` no fuso da data exibida; conta e soma das distâncias canônicas, sem regra de treino, schema, migração ou dependência nova.
- **Meses recolhíveis:** o mês mais recente abre por padrão; os anteriores ficam recolhidos com resumo (`N corridas · X km`). Cabeçalho de 48 dp com `heading`, `stateDescription` (“Expandido”/“Recolhido”) e estado salvo em `rememberSaveable`.
- **Linhas compactas:** cada corrida vira uma linha com data/hora + distância/tempo/ritmo e chevron; FC, cadência e fontes continuam no detalhe. O mês aberto mostra até 10 corridas e revela o restante em “Ver mais N corridas”.
- **Imports:** os cards de import deixam de empilhar no fim. Falhas/pendências continuam visíveis; os concluídos viram um resumo (“N imports concluídos”) atrás de “Ver”.
- **Topo:** removidos o overline e o `McSectionHeader("Corridas")` duplicados; a lista começa direto no mês.
- **Testes:** `ActivityMonthSectionsTest` (agrupamento, fuso, ordem, totais e anos), `ActivityFormattersTest` (mês, linha compacta e contagem), `ActivitiesScreenTest` (mês recente aberto, expandir/recolher, teto de 10, 200% e imports) e `ActivitiesScreenshotTest` (dark/light/200%).
- **Goldens:** `activities-dark`, `activities-light` e `activities-narrow-200-dark` gerados e revisados; o `-200` substitui o card completo antigo.
- **Gates:** `check` + `spotlessCheck` verdes (2m27s; a primeira passagem teve 2 timeouts já conhecidos, `MetricsImportViewModelTest` e `TodayViewModelPersistTest`, ambos verdes isolados e na repetição) e `verifyRoborazziDebug --tests "*Activities*"` verde.
- **Aparelho (04/12/2026):** validação do usuário 0 concluída; comportamento aprovado no aparelho.
- Nenhum dado real no diff; commit/push desta fatia em 04/12/2026.

### Pendente

- Revisão visual dos três PNGs pelo usuário 0 (a tela real já foi validada no aparelho).

### Próximo

1. Nenhum passo pendente desta fatia; a aba Corridas está validada no aparelho.
2. Seguir para o próximo item do roadmap.

## Sessão 2026-12-03 — P1-20: horário com máscara, retorno ao tutorial e Disponibilidade

**Objetivo:** corrigir três achados do teste de onboarding/tutorial no aparelho e restaurar o backup real depois da validação.

### Concluído

- **Horário habitual:** novo `TimeMask`/`TimeVisualTransformation` (`HHmm` cru, `HH:mm` na tela). Digitar `0400` mostra `04:00`; o formulário continua guardando 4 dígitos e `parseTrainingTime` não mudou. `fromProfile` normaliza o valor salvo para dígitos. Teste de UI cobre a digitação e o valor interno.
- **Retorno ao tutorial:** as ações de check-in, importação e Health Connect não marcam mais a intro como vista nem fecham o tutorial. A intro só fecha em "Ver meu treino", "Pular/Depois" ou back. O overlay aparece apenas na rota Hoje; ao voltar da ação, reaparece no mesmo passo (`step` no `TutorialUiState`). Validado no S24: check-in salvo voltou ao passo 3 com "Feito" e CTA "Importar uma corrida".
- **Disponibilidade:** `SummaryRow` agora reserva o valor com peso, alinhamento à direita e gap de 16 dp; o rótulo não colide mais e o valor quebra alinhado. Goldens `profile-dark/light`, `profile-health-*` e `profile-race-*` regravados após revisão visual; onboarding/tutorial sem drift.
- **Testes:** `TimeMaskTest`, `OnboardingScreenTest` (máscara), `TutorialViewModelTest` (passo), `NavigationTest` (overlay só no Hoje), `OnboardingValidatorTest` ajustado. Gates completos verdes.
- **Aparelho/backup:** APK com as correções instalada por cima do perfil de teste; bugs reproduzidos e corrigidos. No fechamento, o app foi **desinstalado e reinstalado do zero** com a APK final e o backup real foi restaurado novamente via `run-as` (perfil Rafael, 18 corridas, check-ins, planos, histórico do Coach e saúde com 30 dias). Fonte do sistema restaurada para 1.0 e modo noturno `yes`. O backup permanece em `~/meucoach-backups/` para conferência.
- Nenhum dado real no diff.

### Pendente

- Importação via picker/share, negação do Health Connect, virada de dia real, TalkBack (pulado) e export/reset — itens gerais, fora do escopo estrito de boas-vindas.

### Próximo

1. Fechar a P1-20 com a validação relevante concluída.
2. Tratar os itens gerais em uma frente separada quando desejado.

## Sessão 2026-12-03 — P1-20: validação parcial em aparelho (S24 Ultra)

**Objetivo:** validar no aparelho físico o lote BV-08/BV-09/BV-10/BV-11 sem instalação limpa, com dados sintéticos já existentes.

### Validado

- **BV-09:** com `introVersion` 2, a linha "Versão nova do tutorial disponível." apareceu em Perfil → Ajuda. "Rever tutorial" abriu as 3 cenas completas; ao concluir, a versão 3 foi gravada e a linha desapareceu no retorno ao Perfil.
- **BV-11:** a cena 3 exibiu "Comece com um check-in rápido.", metadados "Prontidão/Histórico/Opcional" (ou "Feito/Conectado" quando concluídos) e nenhuma duração fixa.
- **BV-08:** "Abrir guia" abriu os capítulos; "Abrir Hoje" navegou para a tela real; back a partir do Guia voltou ao Perfil preservando o scroll.
- **BV-10:** a dica "Prontidão atualizada" apareceu no Hoje depois de um check-in salvo, com o checklist já concluído (sem o card). "Agora não" removeu a dica e gravou `first-win-checkin=true` sem pendente, preservando `first-import`.
- **BV-02 (replay):** "Rever passos iniciais" não abria o checklist em um perfil antigo sem `checklistStarted`. Bug encontrado no aparelho e corrigido: `reopenChecklist()` agora também marca o checklist como iniciado; o replay 2/2 apareceu e permaneceu visível até "Agora não". Nova APK instalada por cima, preservando os dados.
- Dark/light alternaram corretamente (sistema restaurado para dark). Fonte 200% empilhou os cards do Hoje/Perfil e o Guia sem corte; a barra inferior quebra "Corridas"/"Tendências" em duas linhas no meio da palavra, comportamento já coberto/aceito pelo `BottomBarScreenshotTest`.
- Para testar a BV-10, a preferência `first-win-checkin` foi removida por `run-as` (build debug) e o check-in existente foi re-salvo com os mesmos valores; nenhum dado real entrou no repo.

### Não validado

- Instalação limpa e onboarding com teclado real.
- Import via picker e share; Health Connect autorizar/negar.
- Virada de dia real, TalkBack, export/reset.
- Fontes: escala restaurada para 1.0 e modo noturno para "yes" ao final.

## Sessão 2026-12-03 — P1-20 BV-10: dica de primeiro check-in ligada ao sucesso

**Objetivo:** desacoplar "Prontidão atualizada" do card do checklist e ligá-la ao check-in realmente salvo, persistindo a entrega até a ação ou o dismiss.

### Concluído

- Confirmado que o tutorial já é reativo desde BV-01 (`TutorialViewModel` observa perfil, sinais, semana armazenada, prescrição persistida, provas e `HealthSyncGate`); nenhuma mudança de estado do tutorial nesta fatia.
- `FirstRunTipStore`: `markPending`/`isPending`/`isDue`; a dica só fica devida depois de um sucesso e `markShown` limpa o pendente. Dica já consumida não é rearmada; `reset()` limpa pendente e entregue.
- `CheckInViewModel`: injeta o store e arma `CHECK_IN` somente depois de `repository.save`; formulário incompleto/cancelado não arma. Métricas e dica continuam best effort.
- `FirstRunChecklistViewModel`: removido o estado diário `hasCheckedInToday`/`TimeProvider`; `showCheckInTip` vem de `tips.isDue` e não depende de `shouldShow`, conclusão ou dismiss. `refresh()` relê a dica no resume.
- `TodayScreen`: mostra a dica quando `showCheckInTip`, inclusive com checklist concluído/dispensado. A dica continua inline, única na tela e com dismiss persistido; nenhum modal novo. Strings centralizadas em `strings.xml`.
- **Testes:** `FirstRunTipStoreTest` (pendente/devida, consumo, reset), `CheckInViewModelTest` (salvo arma; incompleto não), `FirstRunChecklistViewModelTest` (dica sobrevive à conclusão do checklist; refresh relê) e `TodayPlanTest` (dica visível sem o card do checklist). `TimeDrivenStateTest` atualizado para a nova dependência.
- **Goldens:** `TodayScreenshotTest` verificado com `--rerun-tasks` sem drift; nenhum PNG regravado.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify`, `:app:assembleDebug` e `verifyRoborazziDebug --tests "*TodayScreenshotTest"` verdes.
- Nenhum dado real no diff; lote pronto para commit/push.

### Pendente

- Validação em aparelho (check-in real, checklist concluído/dispensado, retorno ao Hoje, fonte 200%, TalkBack).
- Validação física do restante da P1-20; implementação de BV-01 a BV-11 concluída.

### Próximo

1. Instalar e validar a jornada completa de primeiro uso no aparelho.
2. Revisar a matriz de goldens e os flows de permissão quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-09: versionamento do tutorial sem bloqueio

**Objetivo:** fazer a versão do tutorial governar apenas uma oferta não bloqueante em Perfil → Ajuda, sem reabrir a tela de primeira execução para quem já concluiu ou pulou.

### Concluído

- `TutorialStore`: `isIntroDone()` continua sendo o único gate bloqueante; `isIntroUpdateAvailable()` só retorna verdadeiro para intro concluída com versão vista anterior à atual. `CURRENT_INTRO_VERSION` subiu para 3 (conteúdo mudou em BV-04 a BV-11); `markIntroDone()`/`markSkipped()` gravam a versão atual e `reset()` volta ao estado inicial.
- Preferências legadas: v1 (chave ausente ou 1) e v2 concluídas continuam vistas, sem overlay; apenas ganham a oferta não bloqueante. Intro não concluída nunca mostra "versão nova".
- Perfil → Ajuda: linha "Versão nova do tutorial disponível." (`profile-tutorial-update`) no card do tutorial quando há versão anterior; "Rever tutorial" continua abrindo as 3 cenas completas. O flag é recarregado no resume (`refreshTutorial()`), então a linha some depois do replay.
- Sem modal, badge bloqueante, nova rota ou mudança de treino/dados. Nenhuma regra esportiva, schema ou dependência alterada.
- **Testes:** `TutorialStoreTest` (v1/v2 legadas, intro não vista, versão atual, reset), `TutorialViewModelTest` (intro antiga continua vista sem gravar a versão atual; replay grava), novo `ProfileViewModelTest` (oferta aparece e some após refresh) e `ProfileScreenTest` (linha + "Rever tutorial" abre o replay completo).
- **Goldens:** `ProfileScreenshotTest` verificado com `--rerun-tasks` sem drift; os goldens padrão usam o estado sem atualização, então nenhum PNG foi regravado.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify`, `:app:assembleDebug` e `verifyRoborazziDebug --tests "*ProfileScreenshotTest"` verdes.
- Nenhum dado real no diff; sem commit/push nesta sessão.

### Pendente

- Validação em aparelho (instalação limpa, replay completo, retorno ao Perfil e fonte 200%).
- BV-10 (dica de primeiro check-in) e o restante da validação física da P1-20.

### Próximo

1. BV-10: ligar "Prontidão atualizada" ao sucesso do check-in e persistir entrega/dismiss independentemente do checklist.
2. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-11: durações e cópias não medidas

**Objetivo:** remover do primeiro uso as estimativas fixas que o app não mede ("30 segundos", "1 min" e "2 min"), sem prometer tempo e sem mudar fluxo, regra ou schema.

### Concluído

- Cena 3 do tutorial: título "Comece com um check-in rápido." e corpo "Ele ajuda a ajustar o treino de hoje. Importar uma corrida e conectar o Health Connect deixam o coach mais preciso." — sem cronômetro e alinhado à copy do check-in da BV-06.
- Metadados das ações deixaram de ser duração: check-in "Prontidão", importar "Histórico" e Health Connect "Opcional"; os estados concluídos ("Feito"/"Conectado") continuam iguais.
- Nenhuma string nova fora de `strings.xml`; nenhum fluxo, regra esportiva, schema ou dependência alterado.
- Copy reconciliada: `COMMUNICATION.md` §6.16 registra o antes/depois e a proibição; `PRODUCT.md` §6.1 deixa explícito que a UI não promete duração; `GLOSSARY.md` não exigiu termo novo (a copy usa "check-in", "prontidão" e "opcional" no registro já adotado) e `ContentVocabularyUiTest` segue verde.
- **Testes:** `TutorialCopyTest` (2 novos) falhou no HEAD antigo (`30 segundos`/`30 s`) e passou depois; `TutorialScreenTest` atualizado no título da cena 3; `TutorialScreenshotTest` sem drift fora da cena 3.
- **Goldens:** `tutorial-3-dark` e `tutorial-3-light` regravados após revisão visual (metadados curtos, sem corte/sobreposição); os outros 8 goldens do tutorial sem drift.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes; `verifyRoborazziDebug --tests "*TutorialScreenshotTest"` verde com `--rerun-tasks` após a regravação.
- Nenhum dado real no diff; sem commit/push nesta sessão.

### Pendente

- Validação em aparelho (instalação limpa, teclado real, fonte 200%, TalkBack, dark/light, replay).
- BV-09 (versionamento do tutorial), BV-10 (dica de primeiro check-in) e o restante da validação física da P1-20.

### Próximo

1. BV-09: separar "já concluiu/pulou" de "versão vista", oferta não bloqueante na Ajuda e preferências legadas.
2. BV-10: ligar a dica "Prontidão atualizada" ao sucesso do check-in, independente do checklist.
3. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-08: Guia do MeuCoach na Ajuda

**Objetivo:** oferecer um guia opcional, curto e rolável em Perfil → Ajuda, com capítulos sobre as áreas reais e links para elas — sem nova aba, sem tocar em treino/dados e sem depender da IA.

### Concluído

- `ProfileScreen`: novo card "Guia do MeuCoach" na Ajuda, com "Abrir guia" (`profile-show-guide`); "Rever tutorial" e "Rever passos iniciais" continuam no mesmo agrupamento.
- Nova rota `profile/guide` (`GuideScreen`/`GuideContent`): 8 capítulos curtos — Como o Coach decide (com "Abrir Hoje" e "Abrir Coach"), Corridas, Saúde, Calibração, Tendências, Provas e lembretes, Dados e privacidade e Story e Arte. Cada capítulo tem um link para a tela real; Calibração abre a calibração, Dados abre o gerenciamento e Provas volta ao Perfil. Nenhuma ação altera treino, perfil ou dados.
- Copy alinhada ao guia §6: semana como intenção × decisão do dia; IA opcional que não escolhe carga/ritmo/sessão; Health Connect lê sono/FC/HRV/SpO₂ e não importa corridas nesta versão; calibração opcional com esforço percebido como fallback; Story/Arte visual e sem mudar treino; exportação não é restauração. 31 strings centralizadas em `strings.xml`, sem "pace"/"motor"/"MVP".
- **Testes:** `GuideScreenTest` (capítulos + 9 links + back + 200%), `GuideScreenshotTest` (2 goldens novos) e `ProfileScreenTest` (entrada "Abrir guia"); o teste de lembretes passou a rolar até a copy, porque o novo card empurrou o bloco para baixo.
- **Goldens:** `guide-dark` e `guide-light` revisados visualmente (dark/light, sem corte/sobreposição); `profile-*` e `onboarding-*` sem drift.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes; `verifyRoborazziDebug` focado em onboarding + guide verde com `--rerun-tasks`.
- Nenhum dado real no diff.

### Pendente

- Validação em aparelho (navegação do guia, TalkBack, fonte 200%, dark/light).
- BV-09–BV-11 (P2) e o restante da validação física.

### Próximo

1. Fechar P1-20 com a validação em aparelho.
2. Fatiar BV-09/BV-10/BV-11 (P2) conforme prioridade.

## Sessão 2026-12-03 — P1-20 BV-05: promessa antes do formulário e campos claros

**Objetivo:** explicar o valor e o que é opcional antes de pedir nome e nascimento, sem criar um novo carrossel, mudar validação/modelo ou tornar o nascimento opcional.

### Concluído

- No passo 1 de um perfil novo, um bloco `IntroPromise` (card `INSET`, `onboarding-promise`) aparece antes do cabeçalho: "Seu treino, com um porquê.", o resumo de que a semana usa a rotina e o treino do dia usa o que for registrado, "Você pode começar sem relógio, Health Connect ou IA." e "Nome e nascimento são obrigatórios; o resto é opcional." O bloco não aparece em "EDITAR PERFIL".
- Rótulos explícitos: "Seu nome (obrigatório)", "Data de nascimento (obrigatório)", "Sexo (opcional)", "Altura (opcional)" e "Peso (opcional)"; foto já era rotulada como opcional. A descrição do passo mantém "Esses dados ficam no seu aparelho…" (BV-03).
- 9 strings novas centralizadas em `strings.xml`; nenhuma regra esportiva, validação, schema ou dependência alterada. Nascimento segue obrigatório (decisão de modelo fora desta fatia, sem data fictícia).
- **Testes:** 4 novos/ajustados em `OnboardingScreenTest` — promessa e "começar sem…", rótulos obrigatório/opcional, ausência do bloco ao editar e rolagem até os campos; `PrivacyPromiseTest` passou a rolar até a linha de privacidade. `OnboardingValidatorTest`/`ViewModelTest` intactos.
- **Goldens:** `onboarding-dark` e `onboarding-light` regravados após revisão visual (bloco e rótulos novos, sem corte/sobreposição no topo; formulário segue rolável). `onboarding-goal-dark` e `onboarding-routine-dark` sem drift.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes; `verifyRoborazziDebug --tests "*OnboardingScreenshotTest"` verde com `--rerun-tasks`.
- Nenhum dado real no diff.

### Pendente

- Validação em aparelho (instalação limpa, teclado real, fonte 200%, TalkBack).
- BV-08 (Guia do MeuCoach na Ajuda), BV-09–BV-11 (P2) e o restante da validação física.

### Próximo

1. Seguir para BV-08 em fatia separada.
2. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-06: abertura do Coach sobre o check-in

**Objetivo:** a abertura não afirma mais que o check-in "libera o treino"; explica o ajuste e a possibilidade de o treino forte ficar mais leve, sem transformar o check-in em condição absoluta para correr.

### Concluído

- `CoachOpeningLabels.opening()`: a frase sem check-in virou "Falta seu check-in de hoje. Ele ajuda a ajustar o treino; sem ele, o treino forte pode ficar mais leve." (118 caracteres com "Bom dia, Rafael."), alinhada a `R-READY-06`/`SPORTS_SCIENCE.md` §7.3 e à copy proposta no guia §8.
- Removida a promessa de que o check-in "libera o treino"; o texto não bloqueia corrida fácil nem diz que a decisão inteira depende dele.
- **Testes:** `CoachOpeningLabelsTest` cobre "ajustar o treino", "treino forte pode ficar mais leve", ausência de "libera o treino" e de título de sessão; `CoachScreenTest` e `CoachNextLabelsTest` seguem verdes sem alteração.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes. `:app:verifyRoborazziDebug` mantém apenas os 4 flakes narrow-200 já conhecidos, todos verdes isolados; nenhum golden foi tocado.
- Nenhum dado real no diff.

### Pendente

- Validação em aparelho.
- BV-05 (formulário antes da promessa), BV-08 (Guia do MeuCoach na Ajuda), BV-09–BV-11 (P2).

### Próximo

1. Commit/push do lote BV-06 (feito nesta continuação).
2. Seguir para BV-05 ou BV-08 em fatia separada.
3. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-02 (fatia 2) / BV-07: primeira ação só no sucesso real

**Objetivo:** `firstActionAt`/`firstActionType` passam a registrar o primeiro marco concluído de verdade — check-in salvo, corrida importada ou Health Connect autorizado — cobrindo tutorial, checklist e entradas normais, sem analytics/remoto.

### Concluído

- `TutorialScreen`/`TutorialViewModel`: removida a gravação no clique dos três CTAs; tocar, abrir seletor/tela ou cancelar não conta mais.
- `CheckInViewModel.save()`: grava `CHECK_IN` somente depois de `repository.save(...)`; formulário incompleto (no-op) não grava. Cobre tutorial, checklist, Hoje e qualquer outra entrada que use a tela de check-in.
- `StagedImportProcessor`: grava `IMPORT` apenas em `ImportResult.Imported`; duplicata, falha e `Skipped` não contam. Picker e share intent passam pelo mesmo processor, então os dois caminhos estão cobertos.
- `HealthConnectViewModel`: grava `HEALTH` na transição real de "não autorizado" para "autorizado completo" durante um `refresh()` (resultado do diálogo ou resume); abrir a tela com permissões já completas e autorização parcial não contam.
- `FirstRunMetricsStore`: mantido idempotente (primeira ação nunca é sobrescrita), exportado em `firstRun` e limpo pelo reset existente; nenhuma chamada de rede.
- Correção exposta pelo gate completo: o replay "Rever passos iniciais" de um checklist 2/2 era concluído de novo na hora e não aparecia. `TutorialStore` ganhou a flag explícita `checklistReopened` (limpa ao concluir/dispensar), e o ViewModel só suprime a conclusão automática quando o replay já começa completo; replay com marco pendente ainda conclui no novo sucesso. O teste antigo passava isolado por ver a emissão intermediária antes da auto-conclusão.
- **Testes:** `FirstRunMetricsStoreTest` (timestamp além do tipo), `CheckInViewModelTest` (salvo grava; incompleto não; 9/9), `StagedImportProcessorTest` (importado grava; falha e duplicata não; 6/6), `HealthConnectViewModelTest` (completo grava; abrir já autorizado e permissão parcial não; 9/9), `TimeDrivenStateTest` atualizado para a nova dependência, `TutorialStoreTest` (flag de replay; 9/9) e `FirstRunChecklistViewModelTest` (replay estável + marco pendente; 10/10).
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes. `:app:verifyRoborazziDebug` falhou apenas nos 4 flakes narrow-200 já conhecidos (`TodayLoadChartScreenshotTest` dark/light e `TodayLoadScreenshotTest` dark/light), todos verdes isolados; nenhum golden foi tocado ou regravado.
- Nenhum dado real no diff; sem commit/push nesta sessão.

### Pendente

- Validação em aparelho: instalação limpa, check-in real, import via picker/share, autorizar/negar Health Connect, replay e virada de dia.
- Demais fatias do guia: BV-05 (formulário antes da promessa), BV-06 (copy do check-in no Coach) e BV-08 (Guia do MeuCoach na Ajuda).

### Próximo

1. Commit/push do lote BV-02 fatias 1–2 / BV-07, quando solicitado.
2. Seguir para BV-05, BV-06 ou BV-08 em fatia separada.
3. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-02 (fatia 1): checklist como ativação única estável

**Objetivo:** o checklist deixa de ressuscitar à meia-noite e de exigir Health Connect; só existe para perfil recém-criado. Métricas de sucesso real (BV-07) ficam para a próxima fatia.

### Concluído

- `TutorialStore`: `startChecklist`/`isChecklistStarted`, `markChecklistCompleted`/`isChecklistCompleted`, `reopenChecklist` (dispensa de 7 dias inalterada; tudo sob o mesmo `reset()`).
- `OnboardingViewModel.save()`: perfil novo (`existingProfile == null`) semeia; edição nunca.
- `FirstRunChecklistViewModel`: `shouldShow = started && !completed && !dismissed`; marcos fixos (check-in alguma vez via `observeAll` + atividade) com `total = 2`; HC informa sem bloquear; `refresh()` relê flags no resume (pós-replay); `hasCheckedInToday` vivo só para a dica (ajuste no `TodayScreen`).
- Card: "X de 2", barra de 2, linha "Fazer check-in" (marco), linha Saúde com selo "Opcional" (`checklist_health_optional`).
- Replay: `ProfileViewModel.reopenChecklist()` + "Rever passos iniciais" (`profile-show-checklist`) na Ajuda → aba Hoje.
- Resíduo BV-03: "Nada sai deste aparelho sem você." → "…sem uma ação sua." no card de dados.
- **Testes:** store (start/completion/reopen), seed fresh/edit, VM (gating, check-in de ontem conta sem ser hoje, HC não bloqueia, dismiss/reopen/completion estáveis em nova instância, `refresh` pós-reopen), card ("1 de 2", "Opcional", oculta sem seed/completo), replay, `TodayPlanTest`/`TodayScreenshotTest` semeados. Goldens `today-checklist-dark` e `profile-health-dark/light` regravados após revisão visual.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify`, `:app:assembleDebug` e goldens do lote verdes.
- Nenhum dado real no diff; sem commit/push ainda nesta sessão.

### Pendente (fatia 2)

- BV-07: `firstActionAt`/`firstActionType` no sucesso real (check-in salvo, corrida importada, HC autorizado), cobrindo tutorial/checklist/entradas normais; cancelamento/erro não conta.
- Validação em aparelho (instalação limpa, virada de dia, negar HC, replay).

### Próximo

1. Commit/push do lote BV-02 fatia 1, ou emendar a fatia 2 (métricas de sucesso).
2. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-04: estados honestos da cena 1 com próxima ação

**Objetivo:** a cena "Sua semana está pronta." não afirma mais semana pronta em loading/erro/vazio/prova; o vazio oferece "Escolher dias" com navegação direta. Sem checklist, guia ou redesign.

### Concluído

- Título/corpo da cena 1 por estado real: montando (sem claim de pronto), erro (reusa título/corpo do erro), vazio (guia §8 + CTA), prova ("Hoje é dia de prova." + decisão do dia), pronto (inalterado).
- CTA "Escolher dias" no visual vazio (`tutorial-open-profile`, `McSecondaryButton` 56 dp) → novo `onOpenProfile` (marca visto + dispensa + navega ao Perfil; no replay via Perfil, volta à origem). Fiação nos dois pontos do `MainContent`.
- `TutorialUiState.isCompetitionDay` (VM: evento hoje + semana armazenada); 7 strings novas centralizadas em `strings.xml`.
- **Testes:** 2 existentes ajustados sem afrouxar (loading/erro agora afirmam título + fallback, `assertCountEquals(2)`), 2 novos (vazio com CTA; prova sem "semana pronta" e sem "PRÓXIMO TREINO"); VM com flag de prova; 4 goldens novos (`tutorial-empty/race-dark/light`) após revisão visual (só o conteúdo honesto, sem corte/sobreposição). Ready não derivou.
- **Gates:** tutorial/today/firstrun/content verdes; `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify`, `:app:assembleDebug` e `verifyRoborazzi --tests "*Tutorial*"` verdes.
- Nenhum dado real no diff; sem commit/push ainda nesta sessão.

### Próximo

1. Commit/push do lote BV-04, ou seguir para BV-02 (checklist).
2. Validação em aparelho quando o usuário liberar (instalação limpa + replay).

## Sessão 2026-12-03 — P1-20 BV-03: promessa de privacidade honesta sobre a IA opcional

**Objetivo:** fechar o outro P0 do guia — nenhuma superfície promete mais que "nada sai do aparelho", sem mexer em consentimento, payload, checklist ou redesign.

### Concluído

- Copy corrigida em 3 pontos, no vocabulário do `CoachHowItWorksSheet`/consentimento v3 e sem prometer anonimização, retenção ou região:
  - `tutorial_scene_1_trust` → "O plano é calculado no aparelho. A IA do Coach é opcional e recebe só pergunta e resumo, sem nome nem mapa."
  - Onboarding passo 0 → "Esses dados ficam no seu aparelho e ajustam seu treino." (nome/nascimento nunca entram no payload — verificado em `CoachFreeAnswerPrompt`: só intent/slots, pergunta sanitizada, `engineContext` e ≤4 `recentTurns`, sem nome, GPS ou timestamps).
  - Profile vazio → "…Os dados do perfil ficam no aparelho."
- **Testes (`PrivacyPromiseTest`, 4/4):** sweep de `strings.xml` (ausência de "Nada é enviado"/"Nada sai do aparelho" + presença do escopo honesto) + render dos 3 conteúdos. Detalhe: o trust vive em `LazyColumn` e só compõe após scroll — o teste rola até o texto (padrão do `OnboardingScreenTest`).
- **Goldens:** `tutorial-dark/light` e `onboarding-dark/light` regravados após revisão visual dos diffs (só a copy nova, sem corte/sobreposição); `verifyRoborazzi` do lote verde.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes.
- Fora da fatia (declarado como próximo): link "Como usamos seus dados", guia progressivo e revisão de `COMMUNICATION.md`/`GLOSSARY.md`.
- Nenhum dado real no diff; sem commit/push ainda nesta sessão (aguardando pedido).

### Próximo

1. Commit/push do lote BV-01 + BV-03, ou seguir para BV-02 (checklist) / BV-04 (estados vazios com CTA).

## Sessão 2026-12-03 — P1-20 BV-01: tutorial consome a decisão do Hoje, sem gerar nem persistir

**Objetivo:** primeira fatia do guia — eliminar a segunda autoridade de plano/prescrição do tutorial (BV-01). Sem checklist, redesign ou consentimento.

### Concluído

- `TutorialViewModel` reescrito como somente leitura e reativo: combina perfil + `TrainingSignalSource.observeSignals()` + `observeWeek` (armazenada) + `observeLatest` da prescrição + `observeAll` de provas + `HealthSyncGate`; resolve com `TodayDecisionResolver` puro e passa `decision` + `prescription` ao `todayState()`, o mesmo que o Hoje persiste. Removidos `WeeklyPlanGenerator.generate()` e `saveWeek()` do tutorial; nenhuma gravação de plano, prescrição, sessão ou perfil a partir do tutorial.
- Comportamento honesto: gate aberto (`Idle`/`Syncing`) + nada armazenado → `isLoading`; gate assentado + sem semana → vazio honesto (prontidão vem dos sinais, nenhuma sessão inventada); semana sem decisão ainda → `isLoading` com a semana visível; `Competition` → semana visível sem prévia de treino (`workoutPreview` nulo).
- Sem injetar ViewModel em outro (só repositórios, `TrainingSignalSource` e `HealthSyncCoordinator` via Hilt), sem duplicar o gerador, sem mudar regra esportiva, schema ou dependência. `@Suppress("LongParameterList")` segue o precedente de `ProfileViewModel`/`ActivityDetailViewModel`. O `combine` de 6 fluxos não resolveu o overload neste setup; aninhado em `combine` de 5 + `.combine(gate)`, mesmo padrão do `TodayViewModel`. Nenhum arquivo de produção do Hoje foi alterado.
- **Testes (`TutorialViewModelTest`, 8/8):** reescrito o que assumia escrita; novos — não gera nem persiste semana; mostra a semana armazenada e a prescrição persistida (mesmos títulos, sem segunda semana); dia de prova sem prévia de treino; gate aberto + nada armazenado segue em `isLoading`. `TutorialScreenTest`/`Screenshot`/`Store`/`SystemBack` intactos (a UI não mudou).
- **Gates:** `:app:testDebugUnitTest` (tutorial + today + firstrun) verde, incluindo passagem completa com `--rerun-tasks` sem falhas; `check` verde; `spotlessCheck` verde; `:app:detekt` verde; `:app:koverVerify` + `:app:assembleDebug` verdes; `verifyRoborazziDebug --tests "*Tutorial*"` verde.
- **Ressalvas honestas:** um `check` intermediário falhou sem log aproveitável e não reproduziu (verde antes e depois, incluindo a passagem completa com `--rerun-tasks`); o `verifyRoborazziDebug` completo esbarra em 3 flakes preexistentes e alheios à fatia (`TodayLoadChartScreenshotTest`/`TodayLoadScreenshotTest` narrow-200 e `TodayViewModelPersistTest` — "upgrades a stale stored week"), todos verdes isolados, mesmo padrão das sessões anteriores. Nenhum dado real no diff; sem commit (a pedido).

### Pendente

- BV-02/BV-03 e seguintes do guia (checklist, privacidade/consentimento, estados vazios com CTA, guia progressivo), em fatias.
- Validação em aparelho (instalação limpa, negar/aceitar Health Connect, replay do tutorial) — não feita.
- Atualizar o `Estado` do `GUIA_IMPLEMENTACAO_BOAS_VINDAS.md` (ainda diz "não iniciada").

### Próximo

1. `./install.sh` e validar a fatia BV-01 no aparelho.
2. Fatiar BV-02 (checklist) ou BV-03 (privacidade), conforme o usuário priorizar.

## Sessão 2026-12-03 — Auditoria de Boas-vindas e primeiro uso

**Objetivo:** inspecionar a experiência atual de primeira abertura após as evoluções
do app e preparar um guia preciso para implementação futura.

### Concluído (docs-only)

- Mapeado o caminho real: gate de perfil → formulário de 3 passos → tutorial de
  3 cenas → Hoje/checklist → dicas contextuais; também Coach, Saúde, Ajuda e
  permissões relacionadas.
- Criado `docs/GUIA_IMPLEMENTACAO_BOAS_VINDAS.md` com inventário de código/testes,
  achados priorizados, experiência-alvo, copy orientadora, fases técnicas, testes
  de regressão, matriz das funcionalidades pós-tutorial original e Definition of
  Done.
- Registrados como riscos/ajustes prioritários: tutorial gera/persiste plano fora
  da autoridade do Hoje; checklist pode reaparecer com a virada do dia e trata
  Health Connect como condição para 3/3; texto de privacidade não contempla IA
  opcional; primeira ação mede toque no CTA em vez de conclusão.
- Marcado `docs/TUTORIAL_V2.md` como histórico e ligado ao guia vigente.
- Roadmap recebeu P1-20 em estado “auditoria/documentação concluídas; implementação
  pendente”; README ganhou link para o guia.
- Working tree estava limpo antes da documentação. Nenhum código, dado de saúde,
  plano, regra ou teste foi alterado nesta sessão.

### Pendente

- Implementação começa por BV-01–BV-03 do guia, em fatias independentes e com
  testes de regressão. Nenhuma validação física foi feita nesta sessão.

### Próximo

1. Confirmar/priorizar a sequência P1-20 com o usuário.
2. Corrigir a fonte de verdade do tutorial antes de polimento visual.

## Sessão 2026-12-02 — Merge: mover tudo + header que colapsa + foto viva 2c

**Objetivo:** juntar numa árvore só o preview animado da foto viva (outro agente, commit
4ce3bbc) com o pill "Tudo" e o cabeçalho que colapsa (worktree isolada), deixando tudo
pronto para instalar e validar no aparelho de uma vez.

**Concluído (não instalado — usuário instala):**
- Merge via patch 3-way da worktree sobre o `dev` (4ce3bbc): aplicou limpo nos 8 arquivos
  (regiões diferentes — FilmPreview × ArtPositionCard/chrome), sem commit, sem conflito.
- Feature 1 — pill **"Tudo"** (`art-block-all`) em "Posição dos blocos": flag de UI
  `artMoveAllBlocks` (domínio `ArtBlock` intacto); com "Tudo" ativo as setas movem os 5
  blocos juntos em passos de 2%, cada um com seu clamp; subtítulo + TalkBack atualizados.
- Feature 2 — **chrome colapsa ao rolar** (`chromeVisible`, antes só o segmento): título +
  fechar + segmento saem juntos nas duas abas ao rolar pra cima, preview fixo fica com a
  tela cheia; voltar ao topo restaura. Dismiss continua por drag/scrim/back do sheet.
- Detalhe do merge: `Spacer(96.dp)` no fim do scroll da arte (sem ele o snackbar cobre o
  retry quando o chrome colapsa) + 2 retries de teste migrados para ação semântica.
- **Testes:** VM (select-all/single, move 1 × move 5) + UI (pill, desseleção, nudge tudo,
  header some/volta nas duas abas) verdes; `:app:testDebugUnitTest` (suites das telas) +
  `assembleDebug` + `spotlessCheck` + `:app:detekt` verdes.
- **Goldens:** 9 `*story-studio*`/`art-studio-*` regravados (pill Tudo + subtítulo + 1º frame
  com header em animação) e `verifyRoborazziDebug` verde; inclui o novo
  `art-studio-tab-photo-film-dark` do 2c. Revisão visual dos PNGs pendente do usuário 0.

**Pendente:**
- Usuário 0 revisar os 9 PNGs regravados + validar no aparelho: pill Tudo (mover os 5),
  header que some/volta (Vídeo e Arte, 200%, TalkBack), preview da foto viva (play/scrub),
  gerar foto viva + regressão do vídeo com mapa.
- `resetArtRecipe()` não zera `artMoveAllBlocks` — alinhar se o esperado for reset total.

**Próximo:**
1. `./install.sh` e validar o lote no aparelho.
2. Commit/push só com pedido explícito.

## Sessão 2026-12-02 — Foto viva 2c: preview animado no Studio

**Objetivo:** ver a animação antes de gerar — play/pause + scrub + tempo no card da foto viva.

**Concluído (não instalado — usuário instala):**
- `FilmPreview` no card: preview 9:16 do frame real (`PhotoStoryFrameRenderer` a 540×960, foto via `onLoadPhoto`, pin com avatar), play/pause 48 dp, Slider com tempo `mm:ss/total`, `contentDescription` com KM + tempo para TalkBack, reset ao trocar receita/foto/plano.
- **Testes:** 3 novos (frame pronto + tempo inicial, play/pausa com avanço via relógio de teste, scrub via `SetProgress` absoluto). Aprendizados: `SetProgress` usa valor absoluto na faixa (não fração); `mainClock.advanceTimeBy` em vez de `waitUntil` para loops com delay; `assertExists` (não `assertIsDisplayed`) para imagem do preview.
- Golden novo `art-studio-tab-photo-film-dark.png` revisado (preview t=0 + HUD + controles).
- **Gates:** `:app:testDebugUnitTest` (story + detail), `:core:domain:test`, `verifyRoborazziDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:app:assembleDebug`, `:app:detekt` verdes.

**Pendente:**
- Validação no aparelho: preview (play/scrub/tempo) + gerar a foto viva + regressão do vídeo com mapa.
- Commit/push só com pedido explícito.

**Próximo:**
1. Instalar e validar 2c no aparelho.
2. Commit/push só com pedido explícito.

## Sessão 2026-12-02 — Foto viva 2b: export MP4 + fiação no Studio

**Objetivo:** exportar a foto viva (foto + rota animada + HUD + pin) como MP4 9:16 pelo mesmo loop MediaCodec do story com mapa, sem Worker (foreground, offline, sem tiles) e com CTA no Studio.

**Concluído (não instalado — usuário instala):**
- `StoryMp4Encoder` extraído verbatim do `CanvasStoryVideoExporter` (mesmo codec/YUV/muxer); mapa delega — comportamento idêntico, goldens intactos.
- `PhotoStoryExporter`/`CanvasPhotoStoryExporter` (foreground `Dispatchers.Default`, reuse por chave, stale check, cancel silencioso, capa PNG do frame final, prune `cache/films`, `publishVideo` no `GalleryImagePublisher`); `StoryFileNames.photoFilm/photoFilmCover`.
- VM: `PhotoFilmExportUiState` + `PhotoFilmExportController` e `ArtExportController` extraídos (LargeClass/complexidade de volta ao verde, sem mudar API pública); foto viva: compartilhar/salvar/retry/cancelar/consumir + progresso 1 pp.
- UI: card “Foto viva” na aba Arte (modo foto, `photo-film-*`, progresso/cancel/erro/retry, sem GPS → `photo-film-no-gps`, sem foto → `photo-film-no-photo`), share `video/mp4`.
- **Testes:** 8 VM (share/save/progresso/sem GPS/sem foto/erro+retry/stale/cancel/delete) + 7 UI (share/save/progresso+cancel/erro+retry/done/sem GPS/sem foto). Peguei 1 hang real no caminho (assert de estado transitório com fake sem gate) e corrigi o teste.
- **Gates:** `:app:testDebugUnitTest` (story + detail, 637 testes), `verifyRoborazziDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:app:assembleDebug`, `:app:detekt` verdes.

**Pendente:**
- ~~Validação no aparelho~~ **validado pelo usuário 0 em 02/12: vídeo correto, ~5 s para gerar** (regressão do vídeo preto corrigida via `renderInto` + teste). Falta: gerar um story com mapa (regressão do refactor do encoder).
- Fatia 2c (opcional): preview animado com play/scrub no Studio.
- Commit/push só com pedido explícito.

**Próximo:**
1. Instalar e validar 2b no aparelho (foto viva + regressão do vídeo com mapa).
2. 2c ou commit, conforme o usuário pedir.

## Sessão 2026-12-02 — Foto viva 2a: timeline + frame renderer (sem export ainda)

**Objetivo:** um frame da foto viva = arte estática de hoje + rota se desenhando + pin do avatar + HUD mínimo; frame final = arte + pin (sem card novo, sem HUD).

**Concluído (não instalado — usuário instala):**
- Domínio: `PhotoStoryTimeline` (1 s/km, 5–15 s + hold de 2 s, `progressAt`, `currentKmAt`) + testes.
- App: `PhotoStoryFrameRenderer` (foto 9:16 full-bleed + composição estática via helpers compartilhados + rota parcial FINE/SÓLIDA/etc. + pin + pill `KM k · mm:ss` ancorada ao slot da rota, some no final); pin extraído para `StoryAvatarPin` (vídeo delega, pixels intactos); helpers estáticos extraídos para `StoryArtDraw` (`StoryArtRenderer` só delega — goldens confirmam zero drift).
- **Testes:** `PhotoStoryTimelineTest`, `PhotoStoryFrameRendererTest` (nulo sem foto/sem rota, rota cresce, hold estável, sem avatar, FINE≠SOLID) + 3 goldens novos revisados (`photo-story-mid/final/fine.png`).
- **Gates:** `:core:domain:test`, `:app:testDebugUnitTest` (story + detail), `verifyRoborazziDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:app:assembleDebug`, `:app:detekt` verdes.
- Calibragem Fino pós-uso-real: voltas em área soldavam numa faixa única — virou hairline de verdade (vídeo 5/2.5, arte 6/3, pôster 5/3); teste trava `line ≤ 3`; golden `photo-story-fine.png` regravado e revisado.

**Pendente:**
- Fatia 2b: export MP4 (reuso do MediaCodec/WorkManager com fundo foto, sem mapa/tiles — offline) + cover.
- Fatia 2c: Studio (foto obrigatória, plano com GPS, formato 9:16, preview com play, extras 0..2 já existentes).
- Commit/push só com pedido explícito.

**Próximo:**
1. Fatia 2b (export) ou validação dos goldens no aparelho.
2. Commit/push só com pedido explícito.

## Sessão 2026-12-02 — Foto viva: traço Fino (Strava) + `elapsedSecAt` no domínio

**Objetivo:** preparar a foto viva (foto + rota animada, HUD só km atual + tempo, frame final = arte estática de hoje + pin do avatar) sem mudar pixels existentes.

**Decisões do usuário 0:** frame final sem card de encerramento novo (só o pin; o resto é a arte como hoje); `FINE` disponível em todos os outputs, não só na foto.

**Concluído (não instalado — usuário instala):**
- `StoryRouteStroke.FINE` (fino contínuo, sem dash/phase); `storyStrokeWidths(stroke, surface)` como única fonte de larguras (existentes intactos: vídeo 19/10/11, arte 30/14, pôster 20/12; fino ~metade com casca mínima); `StoryElapsedCalculator.elapsedSecAt` puro (splits + interpolação, fallback proporcional).
- Fiação: `StoryRoutePainter`/`StoryArtRenderer`/`StoryPosterRenderer` via tabela; labels “Fino” + hint; codecs sem bump (nome + fallback `SOLID`).
- **Testes:** `StoryStrokeWidthsTest` + `StoryElapsedCalculatorTest` novos; distinctness dos 5 estilos nos 3 renderers; round-trip `FINE` nos 2 codecs; `StoryRecipeTest` com 5 estilos. `story-studio-route-strokes-dark.png` regravado (só pill novo, revisado).
- **Gates:** `:core:domain:test` (story), `:app:testDebugUnitTest` (story + activitydetail), `verifyRoborazziDebug` (Art + StoryStudio), `spotlessCheck`, `:core:domain:koverVerify`, `:app:assembleDebug`, `:app:detekt` verdes.
- **Docs:** ADR 0062 com §2.1/§2.4/§2.6/§4 atualizados + §7 (adendo FINE/elapsed).

**Pendente:**
- Fatia 2: HUD mínimo + composição foto viva (fundo foto 9:16 + rota animada + pin) e export em vídeo via WorkManager; Studio (foto obrigatória, picker com Fino, extras 0..2, preview com play).
- Usuário instala e valida o Fino sobre fotos claras vs Sólido.
- Commit/push só com pedido explícito.

**Próximo:**
1. Especificar a composição da foto viva (reuso `StoryFrameRenderer` + `ArtPhotoLoader`, sem mapa/tiles).
2. Commit/push só com pedido explícito.

## Sessão 2026-12-02 — Fix: Studio indisponível em corrida sem GPS (4,10 km)

**Objetivo:** liberar o Story Studio/arte para corridas já cadastradas sem rota GPS.

**Diagnóstico (aparelho do usuário 0):** corrida `01a20fcf` (24/11, 4.100 m, 1.692 s, pace 413 s/km) com `sample_blobs` mask `0b1110001` (offset/speed/FC/cadência, sem lat/lon). `StoryPlanCalculator.calculateWithoutRoute` gera `artPlan` válido, mas `ActivityDetailScreen` só mostrava o `StoryCard` dentro do `if (samples.any lat/lon)`, junto ao mapa — sem GPS, sem card, sem como abrir o Studio.

**Concluído (não instalado — usuário instala):**
- `ActivityDetailScreen`: `ActivityRouteCard` segue route-gated; `StoryCard` aparece com `hasGps || artPlan != null`. Sem GPS vira `“Arte do treino”` + copy da arte + botão `“Arte Studio”` (mesmo `testTag story-studio-open`).
- `StoryStudioSheet`: sem `plan` e com `artPlan`, abre direto na aba `ART` (vídeo segue desabilitado com `“Esta atividade não tem rota GPS...”`).
- **Testes:** `ActivityDetailScreenTest` novo (2): card de arte sem GPS com `artPlan` (título/copy/CTA) e ausência do card sem GPS e sem `artPlan`. `activitydetail.*` + `spotlessCheck` + `assembleDebug` verdes.
- DB do aparelho inspecionado via `run-as` (somente leitura): 15 atividades ativas; 4,10 km confirmada sem coluna GPS.

**Pendente:**
- Usuário instala (`./install.sh` com/sem token) e valida na corrida de 4,10 km: card `“Arte do treino”`, Studio abrindo na arte, Compartilhar/Salvar PNG + ícone `directions_run` na cor do traçado, fundo transparente.
- Se a corrida tiver distância/tempo insuficientes, o card continua oculto (`artPlan == null`) — comportamento esperado.

**Próximo:**
1. Validação no aparelho do fluxo sem GPS.
2. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Arte sem GPS, modelo Empilhado, scrim opcional e Instagram Story

**Objetivo:** atender às referências do Strava em três frentes: arte sem GPS
com ícone de corrida, modelo empilhado compacto com marca móvel e métricas
diretas na foto; por fim, o share como figurinha no Instagram Stories
(ADR 0075/0076).

### Concluído

- **ADR 0075:** plano resumido sem rota (`StoryPlanCalculator.calculateWithoutRoute`),
  `artPlan` separado do plano do vídeo, `ArtTemplate.STACK`, `ArtScrimMode`
  (`ON`/`OFF`), `ArtBlock.BRAND`/`brandOffset` e constantes do modelo;
  vídeo/capa/pôster continuam route-gated.
- **Layout (`ArtLayoutEngine`):** `CENTER`; no `STACK`, coluna compacta de
  distância/ritmo/tempo/extras, rota/ícone logo abaixo (máx. 360) e marca
  imediatamente depois (gaps 6/12/20/20), sem espalhar até a base; a marca
  ficou móvel em todos os modelos, sem remoção; offsets e escala 80–130
  preservados; não sobreposição/clipping cobertos nos 3 formatos e 3 escalas.
- **Renderer (`StoryArtRenderer`):** remove o `null` sem rota e desenha o
  ícone `directions_run` (Material, Apache 2.0) na cor do traçado;
  `ArtTextAlign.CENTER`; scrim só com `ArtScrimMode.ON`.
- **Codec v5:** `scrim` e offset da marca persistidos; v1–v4 migram para os defaults;
  desconhecido cai em `ON` sem apagar o restante.
- **VM/UI:** `StoryStudioUiState.artPlan`; CTAs habilitados sem GPS com
  legenda “Sem rota GPS: a arte usa o ícone de corrida...”; preview e a11y
  descrevem “sem rota” e “métricas sem scrim”; toggle “Com scrim / Sem
  scrim” no modo Foto (só quando há foto); modelos Topo/Centro/Base/Empilhado.
- **Share Instagram (ADR 0076):** `InstagramStoryShare` com
  `com.instagram.share.ADD_TO_STORY`, `interactive_asset_uri`,
  `source_application` via `BuildConfig.INSTAGRAM_APP_ID`, cores `#08090B`,
  FileProvider `cache/art/`; botão só no transparente com App ID + Instagram
  instalado; `ArtShareTarget.INSTAGRAM` no VM, abertura única e fallback no
  chooser. `INSTAGRAM_APP_ID=... ./install.sh` habilita o build.
- **Testes:** domínio do plano resumido/codec/layout/renderer, VM sem GPS e
  alvo Instagram, intent/configuração, UI (Empilhado, scrim, sem GPS,
  descrições e botão IG). Goldens novos: `art-png-4x5-stack`,
  `art-png-1x1-stack`, `art-png-9x16-stack`, `art-png-4x5-no-gps`,
  `art-png-4x5-stack-no-gps`, `art-photo-4x5-stack-noscrim`,
  `art-studio-tab-stack-dark`, `art-studio-tab-photo-scrim-dark`.
- **Gates:** `check`, `spotlessCheck`, `koverVerify` e `assembleDebug`
  verdes; `verifyRoborazziDebug --tests "*Art*" --tests "*StoryStudio*"`
  verde.

### Pendente

- **Aparelho (usuário 0):** esteira/sem GPS no card, `Empilhado` em
  4:5/1:1/9:16 e 80/100/130%, scrim `OFF` em foto clara e dark/light/200%.
- **Instagram:** configurar um Facebook App ID para o botão direto; sem ele
  o botão fica oculto e o chooser genérico continua. Validar o FileProvider
  e o intent no S24; o Robolectric não é gate confiável para o FileProvider.
- **FileProvider:** conferir no aparelho que o PNG em `cache/art/` continua
  vivo no momento do toque e que o Instagram aceita o sticker.

### Próximo

1. Validação no aparelho dos quatro fluxos acima.
2. Se houver App ID, testar “Instagram Story”; senão manter o chooser.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Eval Flash full (30/30 coarse)

**Objetivo:** completar os 27 cenários restantes no aparelho com o usuário 0 e
consolidar Flash vs Pro/thinking para `ASK_COACHING`.

### Concluído (reporte coarse do usuário 0, sem dado real no diff)

- **Lotes:** locais 8/8 (10,11,20,21,22,26,27,29), conceitos 4/4 (18,19,23,28),
  dossiê 6/6 (12,13,14,15,24,25), replan 3/3 (16,17,30), aberturas 6/6 (01–06);
  somados a 07 parcial pré-prompt + 08–09 ok = 30/30 com 07 como único parcial.
- **Arquivo:** `results-flash-baseline.md` com 30 linhas + agregado (97% respondeu,
  100% treinador/recusa/sem-número por reporte; p95 pendente) e decisão Flash
  mantido confirmada pós-redeploy.
- **Efeito:** eval dado como completo em nível coarse; latências finas seguem
  pendentes sem bloquear. Motor decide, IA só reescreve; sem schema/dependência;
  sem nome/GPS; `recentTurns` só do dia.

### Pendente

- Anotar latências finas p95 (se quiser fechar o número). `P1-12` (4 semanas de uso real).
  Full `check`/`koverVerify` no fecho (s Pulado a pedido).

### Próximo

1. `P1-12` em background ou fechar docs finais.
2. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Redeploy + validação no aparelho (usuário 0)

**Objetivo:** marcar como concluídos o redeploy do proxy (prompt apertado) e a
validação no aparelho (turno 1 + chips/sheets), reportados pelo usuário 0.

### Concluído (reportado pelo usuário 0, sem dado real no diff)

- **Redeploy:** proxy no Dokploy com o `SYSTEM_FREE_ANSWER` apertado.
- **Validação:** turno 1 + roteiro Por quê? → Ajustar → Olhar pra trás ok no
  aparelho (dark/light, 200%, TalkBack, sem repetição Hoje/Tendências, por
  reporte do usuário 0; latências p95 detalhadas pendentes de anotação no eval).
- **Efeito:** Fase 3 code dada como validada no aparelho; pendente só o eval
  full (27/30), `P1-12` e o fecho `check`/`koverVerify`.

### Pendente

- Completar 27/30 do eval para confirmar o Flash. `P1-12` (4 semanas de uso real).
  Full `check`/`koverVerify` no fecho.

### Próximo

1. Eval full fatiado (sem pressa) ou fecho `check`/`koverVerify`.
2. `P1-12` em background.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Docs Fase 3 (PRD + ROADMAP)

**Objetivo:** fechar a Fase 3 code nos docs (PRD v0.4 + ROADMAP P1-18) sem mudar
código, schema, payload ou dependência.

### Concluído (commit b31d918 + push)

- **PRD:** `PRD_COACH_CHAT.md` v0.4 (travas sob demanda, chips ≤3 + sheets,
  Flash mantido + prompt turno 1, pendências de aparelho/eval explicitadas).
- **ROADMAP:** P1-18 com status ampliado (Fase 3 code + Flash mantido) e itens
  marcados (travas/chips/sheets + Flash preliminar 3/30); pendente redeploy,
  eval full e validação no aparelho.
- **Gates da fatia:** docs-only; `spotlessCheck` verde (sem código alterado).

### Pendente (atualizado: redeploy + validação concluídos acima)

- Redeploy do proxy no Dokploy (manual) + revalidar turno 1 no aparelho.
- Roteiro no aparelho (usuário 0): Por quê? → Ajustar → Olhar pra trás; dark/light,
  200%, TalkBack, sem repetição Hoje/Tendências. Anotar latências p95.
- Completar 27/30 do eval para confirmar o Flash. `P1-12`. Full `check`/`koverVerify` no fecho.

### Próximo

1. Validar sheets + turno 1 no aparelho com o usuário 0.
2. Partir para P1-12 quando o usuário 0 liberar.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Polish Fase 3 (sheets acessíveis)

**Objetivo:** fechar a Fase 3 code com sheets usáveis por TalkBack em dark/light e
200%: heading, alvo ≥48 dp, sem número do Hoje/Tendências no corpo.

### Concluído (commit f5282f7 + push)

- **Sheets:** `CoachAdjustSheet`/`CoachLookBackSheet` com título `heading()` +
  `coach-adjust-title`/`coach-lookback-title`; `Fechar` com `heightIn(min=48.dp)`
  (opções `McSecondaryButton` já têm 56 dp). Sem mudar fluxo, payload ou schema.
- **Sem repetição:** sheets só têm texto estático + ações; review/progresso seguem
  com números atrás de "Ver números" (cobertos por `CoachScreenTest` existente).
- **Testes:** `CoachChipsSheetsTest` novo (4 testes): 3 opções com click + ≥48 dp e
  callbacks; lookback com 3 opções + fechar ≥48 dp; claro + 200% nos dois sheets.
  `ui.coach.*`, `:core:domain:test`, proxy `test`, `assembleDebug`,
  `spotlessCheck`, `:app:detekt`, `:app:lintDebug` verdes.
- **Docs:** este `PROGRESS` + `TESTING.md`.

### Pendente

- Redeploy do proxy no Dokploy (manual) + revalidar turno 1 no aparelho.
- Roteiro no aparelho (usuário 0): Por quê? → Ajustar → Olhar pra trás; dark/light,
  200%, TalkBack, sem repetição Hoje/Tendências. Anotar latências p95.
- Completar 27/30 do eval para confirmar o Flash. `P1-12`. Full `check`/`koverVerify` no fecho.

### Próximo

1. Validar sheets + turno 1 no aparelho com o usuário 0.
2. Fechar docs/ADR se necessário ou partir para P1-12.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Flash mantido + prompt do turno 1 (fatia 1+2)

**Objetivo:** registrar a decisão do usuário 0 (manter `deepseek-flash`) e apertar
o prompt do `free-answer` para o turno 1 parcial (verboso, sem pergunta final).

### Concluído (commit febbb90 + push)

- **Decisão Flash:** `results-flash-baseline.md` com `[x] Flash mantido` (preliminar,
  3/30: turno 1 parcial por verbosidade/prompt, 2–3 ok; custo é desempate). Full 30
  segue pendente para confirmar, sem bloquear a Fase 3. Sem trocar modelo/thinking.
- **Prompt turno 1:** `SYSTEM_FREE_ANSWER` agora exige motivo em 1 frase + o que
  fazer hoje em 1 frase para "por que...", detalhe do como só se perguntarem
  "como", e fechar sempre com pergunta mesmo com cartão de referência. Sem mudar
  contrato, payload, schema ou dependência.
- **Testes:** `OpenRouterBodyTest` novo (porquê antes do como + fecha com pergunta);
  proxy `test` verde.
- **Gates da fatia:** proxy `test` verde. App inalterado nesta fatia.

### Pendente

- Redeploy do proxy no Dokploy (manual) + revalidar turno 1 no aparelho.
- Roteiro no aparelho: Por quê? → Ajustar → Olhar pra trás; dark/light, 200%,
  TalkBack, sem repetição Hoje/Tendências.
- Completar 27/30 do eval para confirmar o Flash. `P1-12`. Full `check`/`koverVerify` no fecho.

### Próximo

1. Validar turno 1 + chips/sheets no aparelho com o usuário 0.
2. Polish Fase 3 (TalkBack/48dp/dark-light/200% nos sheets) ou fechar docs.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Fase 3 (fatia 2: chips ≤3)

**Objetivo:** feed padrão com no máximo 3 chips (Por quê?/Ajustar/Olhar pra trás);
composer como ação principal; revisão/evolução/histórico e opções de ajuste
atrás de sheets, sem eco-órfão.

### Concluído (commit 6a18f32)

- **Chips:** `CoachQuickReplies` com 3 chips (`coach-quick-explain`="Por quê?",
  `coach-quick-adjust`="Ajustar", `coach-quick-lookback`="Olhar pra trás");
  `lookBackAvailable = review||progress||history`. Sem scroll horizontal longo.
- **Sheets:** `CoachChipsSheets.kt` novo — `CoachAdjustSheet`
  (`coach-adjust-missed/less-time/generic`, eco igual ao chip antigo, nada muda
  sem confirmar) e `CoachLookBackSheet` (`coach-lookback-review/progress/history`;
  review/progress revelam o card inline + bring-into-view, histórico abre o
  sheet existente). Tocar o chip não emite eco; só a escolha interna emite.
- **Testes:** `CoachScreenTest` migrado (review/progress via lookback, adjust via
  sheet, ≤3 chips, sem tags antigas, lookback sem bolha-pergunta + abre os dois
  cards) + `CoachHistoryTest` via lookback. `ui.coach.*`, `:core:domain:test`,
  proxy `test`, `assembleDebug`, `spotlessCheck`, `:app:detekt`, `:app:lintDebug`
  verdes. Sem schema, sem dependência, sem nome/GPS no payload,
  `recentTurns` só do dia. Sem "15 s"/"motor" na UI do Coach.
- **Docs:** este `PROGRESS` + `TESTING.md` (Fase 3 chips).

- **Chips:** `CoachQuickReplies` com 3 chips (`coach-quick-explain`="Por quê?",
  `coach-quick-adjust`="Ajustar", `coach-quick-lookback`="Olhar pra trás");
  `lookBackAvailable = review||progress||history`. Sem scroll horizontal longo.
- **Sheets:** `CoachChipsSheets.kt` novo — `CoachAdjustSheet`
  (`coach-adjust-missed/less-time/generic`, eco igual ao chip antigo, nada muda
  sem confirmar) e `CoachLookBackSheet` (`coach-lookback-review/progress/history`;
  review/progress revelam o card inline + bring-into-view, histórico abre o
  sheet existente). Tocar o chip não emite eco; só a escolha interna emite.
- **Testes:** `CoachScreenTest` migrado (review/progress via lookback, adjust via
  sheet, ≤3 chips, sem tags antigas, lookback sem bolha-pergunta + abre os dois
  cards) + `CoachHistoryTest` via lookback. `ui.coach.*`, `:core:domain:test`,
  proxy `test`, `assembleDebug`, `spotlessCheck`, `:app:detekt`, `:app:lintDebug`
  verdes. Sem schema, sem dependência, sem nome/GPS no payload,
  `recentTurns` só do dia. Sem "15 s"/"motor" na UI do Coach.
- **Docs:** este `PROGRESS` + `TESTING.md` (Fase 3 chips).

### Pendente

- Roteiro no aparelho (usuário 0): Por quê? → Ajustar → Olhar pra trás;
  checar dark/light, 200%, TalkBack, sem repetição Hoje/Tendências.
- Preencher `results-flash-baseline.md` (27/30 restantes) e decidir Flash vs
  Pro/thinking para `ASK_COACHING` (custo é desempate).
- Fase 3 restante: revisão/evolução/histórico sob demanda final (goldens
  dark/light/200%), sem repetição Hoje/Tendências.
- `P1-12` (4 semanas de uso real). Full `check`/`koverVerify` no fecho.

### Próximo

1. Validar chips + sheets no aparelho com o usuário 0.
2. Completar eval Flash ou fatiar revisão/evolução sob demanda final.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Validação Fase 2 + eval Flash + Fase 3 (travas)

**Objetivo:** deixar a Fase 2 validável no aparelho (build c9ca676 já instalado),
scaffoldar o eval de 30 cenários (Flash baseline) e iniciar a Fase 3 com uma
fatia pequena: travas só quando explicam o ajuste do dia.

### Concluído (não commitado — aguardando pedido do usuário 0)

- **Pré-validação:** working tree limpo em c9ca676; APK instalado em
  01/12 15:07 (1 min após o commit) = build Fase 2; proxy `/health` =
  `ok upstreams=deepseek,go,openrouter` (DeepSeek primeiro, com `recentTurns`).
  Sem necessidade de redeploy nem reinstall antes do teste.
- **Eval scaffold:** `fixtures/coach-eval/` com `README.md` (como rodar manual,
  barra §5.3, decisão Flash vs Pro), `scenarios.json` (30 cenários sintéticos,
  sem dado real) e `results-flash-baseline.md` (tabela + agregado). Baseline:
  `deepseek-flash` + thinking off. Run manual pendente com o usuário 0.
- **Fase 3 (fatia 1):** `shouldShowGuards(next, guards)` puro na tela —
  `Ready` não-vazio só aparece com `next Ready` + `motiveLine != null`
  (dia ajustado/bloqueado); semana mantida ou dia desconhecido não ocupa o
  feed. `Loading`/`Error` continuam visíveis (transientes). Testes: guardas
  com dia ajustado (2 atualizados) + dia mantido/sem dia (2 novos).
- **Gates da fatia:** `CoachScreenTest`, `ui.coach.*`, proxy `test`,
  `:core:domain:test`, `assembleDebug`, `spotlessCheck`, `:app:detekt`,
  `:app:lintDebug` verdes. Sem schema, sem dependência, sem nome/GPS no
  payload, `recentTurns` só do dia. Grep confirma sem "15 s"/"motor" na UI.

### Pendente

- Roteiro no aparelho (usuário 0, build atual): "por que hoje é fácil?" →
  "e amanhã?" → "valeu" + reabertura; checar sem "15 s"/"motor", dark/light,
  200%, TalkBack. Anotar latências para o eval.
- Preencher `results-flash-baseline.md` e decidir Flash vs Pro/thinking para
  `ASK_COACHING` (custo é desempate).
- Fase 3 restante: chips ≤3 (Por quê?/Ajustar/Olhar pra trás), revisão/evolução/
  histórico sob demanda, sem repetição Hoje/Tendências + goldens.
- `P1-12` (4 semanas de uso real). Full `check`/`koverVerify` no fecho.

### Próximo

1. Teste dos 3 turnos no aparelho + preencher eval Flash. **(01/12 15:36–15:41,
   com o usuário 0 digitando, eu analisando por screenshot): turno 1 parcial
   (fatos do dossiê ok, ~4 s, mas 4+ bolhas longas, foco no "como" em vez do
   "porquê", sem pergunta final); turno 2 passou (follow-up no contexto, 2
   bolhas curtas, fecha com pergunta); turno 3 passou (ACK local instantâneo).
   Reabertura com kill + relaunch: thread dos 3 turnos intacta. Falta: resto
   dos 30 cenários + decisão Flash vs Pro.**
2. Fatiar chips ≤3.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Fase 2: conversa do dia + contexto do dia (2a + 2b + parser)

**Objetivo:** thread de hoje persistida e reidratada, histórico por dia, contexto do dia no prompt com consentimento v3 e porteira que não medicaliza "valeu".

### Concluído

- **Thread do dia (2a):** `ChatTurns.todayTurns/groupByDay/recentOfDay` puros (só `YOU`+`ANSWER` do dia, ascendente; dias recentes primeiro); `CoachViewModel.todayTurns` via `combine(consented, observeTurns, today, zoneId)` no fuso do perfil; abertura continua efêmera; `_exchanges` só em voo com `filterPersistedThread` sem duplicar; feed vira cabeçalho + anexo + timeline antes dos cards; "Conversas anteriores" agrupa por dia, exclui hoje, leitura + apagar, sem prometer memória do modelo.
- **Contexto + consentimento v3 (2b):** `CONSENT_VERSION = 3` com copy explícita (pergunta atual + últimas do dia + resumo treino/prontidão; sem nome/mapa); `CoachRecentTurn`/`CoachFreeAnswerPrompt.recentTurns` (máx. 4, só dia, ≤500 chars); `HttpCoachApi` envia `recentTurns`; proxy insere como `user`/`assistant` no DeepSeek/OpenRouter mantendo `{title, body, bullets[]}`; revogar apaga e bloqueia; TTL/export preservados.
- **Parser conversacional:** `SMALL_TALK` (bom dia/oi) e `ACK` (valeu/obrigado/ok) locais sem rede; "não entendi" → clarify; recusa médica só para tema médico/nutrição/plano novo; follow-up curto ("e amanhã?") → `ASK_SESSION` com o dia.
- **Testes:** parser (small talk/ack/clarify/follow-up), `todayTurns`/agrupamento/recent, `recentTurns` no payload (só dia, ≤4), proxy com histórico, VM (thread, reopen, recent, small talk, 3 turnos), tela (timeline, sem duplicata, histórico por dia) e consentimento v2→v3. ADR 0074 criado; `PRD_COACH_CHAT` v0.3, `PRD_IA_COACH` v0.4 e este handoff atualizados.
- **Gates:** `:core:domain:test`, `:core:data` coach, proxy `test`, `:app:testDebugUnitTest` (Coach), `assembleDebug`, `spotlessCheck`, `:app:detekt`, `:app:lintDebug` verdes; `koverVerify`/`check` completos no fecho.

### Pendente

- Reinstalar o APK com `./install.sh` (token) e validar no aparelho o teste dos 3 turnos + reabertura (conversa de hoje intacta, sem "15 s"/"motor", dark/light, 200%, TalkBack).
- Rodar o eval de 30 cenários da Fase 0/2 e decidir Flash vs Pro/thinking para `ASK_COACHING`.
- Fase 3 (hierarquia/chips) e `P1-12` (4 semanas de uso real).

### Próximo

1. Validar a Fase 2 no aparelho com o usuário 0.
2. Eval de qualidade + decisão de modelo.
3. Fase 3 (hierarquia/chips).

## Sessão 2026-12-01 — Fase 0: upstream DeepSeek no proxy

**Objetivo:** colocar o DeepSeek como upstream preferencial do Coach, com política de modelo/thinking por kind, telemetria de tokens/custo e alerta de orçamento, sem mudar o app.

### Concluído

- **Cadeia:** DeepSeek → Go → OpenRouter; cada alvo só entra com chave. `DEEPSEEK_API_KEY` é a chave preferencial; `DEEPSEEK_URL` default `https://api.deepseek.com/chat/completions` e `DEEPSEEK_MODELS` default `deepseek-flash`.
- **Corpo DeepSeek:** OpenAI-compatible com `response_format=json_object` e `thinking` explícito; thinking **desligado** por padrão e `reasoning_effort` quando habilitado. Sem headers de OpenRouter/Go no alvo DeepSeek.
- **Política por kind (`DeepSeekPolicy`):** rotina usa o modelo rotineiro com thinking off; `ASK_COACHING` pode ser promovido por `DEEPSEEK_OPEN_MODEL`/`DEEPSEEK_OPEN_THINKING` sem mudar código. A decisão final é do eval, não do preço.
- **Telemetria:** log de `upstream`, `model`, `status`, `thinking`, latência, `promptTokens`, `completionTokens` e `cacheHitTokens`, sem payload. Custo estimado por chamada e alerta mensal não bloqueante (`COACH_MONTHLY_BUDGET_USD`, default 10).
- **Operação:** `/health` mostra os upstreams configurados; startup loga a cadeia e a política (sem chaves). `docker-compose.yml`/`.env.example` atualizados; ADR 0073 criado.
- **Correção pós-aparelho (12:02):** o primeiro explain no DeepSeek voltou 200 (`877` prompt / `148` completion / `2,4 s`), mas o validador rejeitou com “número fora do contexto: 2” porque a allow-list do explain não cobria números impressos no próprio rationale (“Faltam 2 semanas”, “127 min”, “3/3”). `CoachPromptBuilder.allowedMinutes/Counts/Percents` agora derivam também do rationale; `answerWeek` usa as mesmas listas (fim do mismatch em ASK_WEEK). O fallback da explicação passou a mostrar 2 bolhas + “Ver detalhes” em vez do rationale inteiro.
- **Correção de resposta de sessão (12:22):** “qual a dica para o treino de hoje?” caía em “Quis falar de ritmo e me passei” quando o modelo citava pace. Agora uma resposta de sessão inválida usa a **dica determinística do motor** (`fallbackCopy` + referência), não o fallback genérico; o histórico grava como `ANSWER` com hash de fallback.
- **Testes:** body DeepSeek, thinking, cadeia, política, usage/custo, budget e integração com servidor HTTP falso; regressão de allow-list no `CoachPromptBuilderTest` e de fallback recolhido no `CoachScreenTest`. Suíte do proxy e suíte completa do app verdes.

### Gates

- `./gradlew -p infra/coach-proxy test` verde.
- Após a correção de allow-list/fallback: `:app:testDebugUnitTest --no-parallel`, `:app:assembleDebug`, `:app:lintDebug`, `:app:koverVerify`, `check -x :app:testDebugUnitTest`, `spotlessCheck` e `:app:detekt` verdes.
- Sem chave/payload/dado de saúde em log ou repo.

### Pendente

- Redeploy do proxy no Dokploy com `DEEPSEEK_API_KEY` (a chave já foi cadastrada pelo usuário 0).
- Verificar `/health` (`ok upstreams=deepseek,...`) e o primeiro log `coach upstream=deepseek model=deepseek-flash ... (served)` ao pedir uma explicação no Coach.
- Rodar o eval de 30 cenários da Fase 0; decidir `ASK_COACHING` Flash vs Pro/thinking.
- Validar a abertura v4 no aparelho.

### Próximo

1. Redeploy + smoke test do proxy.
2. Eval de qualidade.
3. Fase 2 (conversa do dia + histórico por dia + consentimento v3).

## Sessão 2026-12-01 — Coach v4: abertura mínima e IA sob demanda

**Objetivo:** tirar a aba Coach do modo relatório: abertura determinística (nome + check-in + plano do dia), IA só sob demanda, sem chamadas automáticas de explain/review e sem repetir Hoje/Tendências no primeiro paint.

### Concluído

- **Abertura determinística (`CoachOpeningLabels`):** saudação com nome (quando o perfil tem), estado do check-in e estado do dia (treino, descanso, prova ou concluído). Nenhuma chamada de IA no primeiro paint. O nome é local e não vai ao proxy.
- **Anexo compacto (`CoachNextCard`/`CoachNextLabels`):** título + duração + motivo (só quando o dia foi ajustado/bloqueado) + um CTA. Prontidão, score, planejado e original ficam no Hoje; o Coach deixa de repetir o card do Hoje.
- **CTA coerente:** check-in só em dia de treino; descanso, prova e dia concluído usam o link de navegação, sem pedir check-in sem motivo.
- **`CoachNarrativeLoader` novo:** explicação e revisão sob demanda, com request/retry separados, fallback determinístico e gravação validada em `chat_turns`. O `CoachViewModel` só delega; a classe deixou de crescer e o detekt voltou a passar.
- **Zero IA automática:** `api.explain` e `api.review` saíram do `init`; explicação só no chip/ação, revisão só ao abrir “Semana passada”. `grant()` não dispara chamada.
- **Feed sem system turns:** as linhas de check-in/treino/importação saíram do primeiro paint; o estado do dia vive na abertura/anexo.
- **Header honesto:** “IA ligada” só quando há consentimento **e** API configurada; caso contrário, “plano no aparelho”. O antigo “tudo certo” saiu.
- **Copy:** “15 s” saiu do Coach, do Hoje e do lembrete; “motor” saiu do sheet “Como funciona” e da referência determinística (“Referência do treino”); convite de IA ficou curto.
- **Testes:** zero chamadas de `explain`/`review` na abertura, estados de abertura (com/sem nome, check-in feito/pendente, treino/descanso/prova/concluído), anexo compacto, ausência de “15 s”/“motor”/“tudo certo” e ausência dos system turns.
- **Docs:** `PRD_COACH_CHAT` v4, `PRD_IA_COACH` v0.3, `ROADMAP`, `TESTING` e este `PROGRESS`.

### Gates

- `:app:testDebugUnitTest` verde com `--no-parallel` (suíte completa; Coach, conteúdo, Hoje e reminders inclusos). O `TodayViewModelPersistTest` (flake conhecido de ordem) e o `ArtStudioContentTest` (timeout uma vez na execução paralela) passaram isolados.
- `:app:assembleDebug`, `:app:lintDebug`, `:app:koverVerify`, `:core:domain:test`, `check -x :app:testDebugUnitTest`, `spotlessCheck`, `:app:detekt` verdes.
- Sem migração, proxy, dependência nova ou dado real no diff.

### Pendente

- Validar no aparelho a abertura e o anexo em dark/light, 200% e TalkBack.
- Fase 0 do plano (DeepSeek + eval), Fase 2 (conversa do dia, histórico por dia, contexto/consentimento v3) e Fase 3 (hierarquia/chips).

### Próximo

1. Validar a v4 no aparelho.
2. Iniciar a Fase 0 do plano `2026-12-01-coach-v2-deepseek.md` (upstream DeepSeek, política de modelo, telemetria e eval de 30 cenários).

## Sessão 2026-11-30 — Correção visual: linha "Meta × previsão" e confiança

**Objetivo:** corrigir a colisão entre rótulo e valor na linha "Meta × previsão" e devolver hierarquia à confiança no bloco de previsão do card de prova, sem mudar dados, regras ou copy.

### Concluído

- **Reprodução no aparelho (384 dp) e em teste:** `RaceEventSectionTest` novo falhou no HEAD — o valor longo ocupava toda a largura restante e encostava no rótulo ("Meta × previsãometa 4% mais rápida ·"), deixando "alinhada/ambiciosa" sozinho na segunda linha.
- **Fix (`RacePredictionBlock.kt`):** `Row` com `spacedBy(12.dp)` + valor com `weight(1f)` e `TextAlign.End`; o gap mínimo de 12 dp impede a colisão e a quebra fica alinhada à direita. A confiança saiu do caption solto e virou `McConfidenceBadge` (12 dp antes, 4 dp para a fonte), como nas outras telas.
- **Testes:** `RaceEventSectionTest` (+1 teste de bounds: valor ≥ rótulo + 11 dp; badge presente); `TodayRaceTest`, `ProfileScreenTest` e `ContentVocabularyUiTest` verdes.
- **Goldens:** `profile-race-{dark,light}` e `today-race-{dark,light}` regravados e revisados (linha sem colisão, valor à direita, badge com ponto); `today-race-narrow-dark` intacto (bloco fora do viewport).
- **Docs:** este PROGRESS; `TESTING.md` com o teste e os goldens.

### Gates

- `:app:testDebugUnitTest --tests RaceEventSectionTest`, `TodayRaceTest`, `ProfileScreenTest`, `ContentVocabularyUiTest` verdes.
- `:app:verifyRoborazziDebug` dos 5 goldens afetados verde; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- `./gradlew check` completo verde (216 tasks), incluindo `:core:domain:koverVerify`, `lint` e `detekt`.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho a linha e o badge.
- Nits da revisão visual que não entraram nesta fatia: inset dos links textuais e cor/ação de "Cancelar prova".

### Próximo

1. Validar no aparelho.
2. Decidir sobre os nits de hierarquia restantes.

## Sessão 2026-11-30 — UI/UX do Hoje: validação no aparelho (P1 + P2)

**Objetivo:** confirmar no aparelho as fatias pendentes de validação.

### Concluído

- **Usuário 0 validou no aparelho em 30/11/2026: tudo ok.** Cobrem-se as pendências de validação das P1 (09–15) e do lote P2 (16–20); P0-01 a P0-06 e P1-08 já estavam liberadas.
- Nenhuma regressão reportada; nenhuma mudança de código nesta sessão (só docs).
- **PRD do Hoje encerrada: 20/20 implementado e validado.**

### Próximo

1. Priorizar o próximo ciclo de produto com o usuário 0.

## Sessão 2026-11-30 — UI/UX do Hoje: P2-20 barra do POR QUÊ (UX-HOJE-20)

**Objetivo:** fazer a barra lima acompanhar a altura do bloco (sem parecer cortada), sem mudar dados, regras, ciência ou copy.

### Concluído

- **Reprodução no HEAD `85290ca`:** `TodayWhyBarTest` novo (2 testes) falhou 2/2 no HEAD — `Box(3.dp × 42.dp)` fixa terminava no meio do texto com rationale de 2+ linhas. O defeito não estava corrigido.
- **Fix (`NextWorkoutCard` em `TodayScreen.kt`):** `Row` com `height(IntrinsicSize.Min)` + barra com `fillMaxHeight()` (lima preservada, §0.4) + `testTag("today-why-bar")`; rótulo em `textSecondary` intacto.
- **Testes:** `TodayWhyBarTest` verde (barra == bloco com rationale de 1 e 2+ linhas); `TodayPlanTest`, `TodayWorkoutActionsTest`, Hoje/navegação/conteúdo e vocabulário verdes.
- **Goldens:** 6 regravados após revisão visual dos diffs (só a barra acompanhando o bloco): `today-dark/light`, `today-workout-header-narrow-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`.
- **Docs:** PRD §UX-HOJE-20 + §0.3/§8 (v0.19, **PRD completa 20/20**), `ROADMAP.md` v1.105, `TESTING.md` (novo teste + goldens).

### Gates

- `TodayWhyBarTest`, suites Hoje/navegação/conteúdo e vocabulário verdes.
- `:app:recordRoborazziDebug` + `verifyRoborazziDebug --tests TodayScreenshotTest` verdes após regravar; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: barra em rationale de 4 linhas, 200%, TalkBack, tema claro.
- Validação das P1/P2 no aparelho com o usuário 0 (P0 + P1-08 já liberadas).

### Próximo

1. Validar o lote P2 (16–20) no aparelho antes de acumular mudanças.
2. Próximo ciclo de produto a priorizar com o usuário 0 (PRD do Hoje fechada).

## Sessão 2026-11-30 — UI/UX do Hoje: P2-19 microcopy sem jargão (UX-HOJE-19)

**Objetivo:** confirmar que o jargão interno sumiu da aba Hoje ("motor", "Ajustado de", "Confiança média na sugestão", "Não sugerir hoje", "Check-in feito hoje") e travar por teste, sem mudar dados, regras ou copy.

### Concluído

- **Reprodução no HEAD `95672ee` (§1.1):** grep em `app/src/main` + `core` + `res` retorna zero ocorrências das 5 cópias (os 4 "Ajustado de" em `McColors.kt` são comentários de hex). Cada item já havia caído em P1-07 (D6), P1-09 ou P2-16. O defeito **não reproduz**; nada forçado.
- **Trava nova:** `TodayMicrocopyTest` (2 testes, verdes no HEAD sem mudança de produção): sweep com sugestão + sessão DONE ajustada + check-in feito — canônicos presentes, jargão ausente; badge com dono sem caption órfã. Cobertura prévia intacta (`TodayGlossaryTest`, `ReplanCopyTest`, `TodayReplanTest`, `TodayCheckInDoneTest`).
- **Goldens:** nenhum drift — sem mudança de produção (`TodayScreenshotTest` + `BottomBarScreenshotTest` verdes).
- **Docs:** PRD §UX-HOJE-19 + §0.3/§8 (v0.18, próximo e último: UX-HOJE-20), `ROADMAP.md` v1.104, `TESTING.md` (novo teste).

### Gates

- `TodayMicrocopyTest`, Hoje/replan/conteúdo e vocabulário verdes.
- Screenshots Hoje + bar verdes sem regravar; `spotlessCheck` (com `spotlessApply` de import), `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff. Nenhum arquivo de produção alterado nesta fatia (só teste + docs).

### Pendente

- Validar no aparelho: leitura das cópias, 200%, TalkBack, tema claro.
- UX-HOJE-20 (barra do POR QUÊ, P2) é o próximo e último item.

### Próximo

1. `UX-HOJE-20` (barra acompanha a altura do bloco ou vira marcador menor).
2. Validar P2-19 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P2-18 números tabulares (UX-HOJE-18)

**Objetivo:** dar figuras tabulares às durações do plano (coluna alinha verticalmente), sem mudar dados, regras, ciência ou copy.

### Concluído

- **Reprodução no HEAD `95672ee`:** `TodayTabularFiguresTest` novo (4 testes) falhou no HEAD (`UNRESOLVED_REFERENCE PlanDurationTextStyle`). Verificado por inspeção: `metric`-família, `McStat`, `WorkoutMetric`, deltas e display já têm `tnum`; só as durações em `caption` faltavam.
- **Fix (`TodayScreen.kt`, só Hoje):** `internal PlanDurationTextStyle` (caption + tnum) nas durações das linhas do plano (incl. "Era … · N min"), prévia, troca e total "N dias, M min". `caption` global intacto; `titleSmall`/`bodyMedium` avulsos fora do corte (sem comparação vertical).
- **Testes:** `TodayTabularFiguresTest` verde; `TodayPlanTest`, `TodayLoadMetricsTest`, Hoje/navegação e vocabulário verdes.
- **Goldens:** 7 regravados após revisão visual dos diffs (só dígitos tabulares, sem colisão/corte; 200% sem nova quebra): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-next-week-dark`, `today-workout-header-narrow-dark/light`.
- **Docs:** PRD §UX-HOJE-18 + §0.3/§8 (v0.17, próximo: UX-HOJE-19), `ROADMAP.md` v1.103, `TESTING.md` (novo teste + goldens).

### Gates

- `TodayTabularFiguresTest`, `TodayPlanTest`, suites Hoje/navegação e vocabulário verdes.
- `:app:recordRoborazziDebug` + `verifyRoborazziDebug --tests TodayScreenshotTest` verdes após regravar; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: alinhamento das durações, 200%, tema claro.
- UX-HOJE-19 (microcopy com jargão, P2) é o próximo item.

### Próximo

1. `UX-HOJE-19` (glossário final: "Check-in de hoje" já feito na P2-16; "Era…", motor→plano já feitos — verificar o que resta).
2. Validar P2-18 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P2-17 ícones da bottom bar (UX-HOJE-17)

**Objetivo:** verificar a consistência dos ícones da bottom bar (fill/stroke, pesos, Saúde) e travar por teste, sem mudar dados, regras ou copy.

### Concluído

- **Reprodução no HEAD `95672ee` (§1.1):** `BottomBarIconsTest` novo (3 testes) passou 3/3 no HEAD sem mudança de produção — o defeito **não reproduz**: os 5 destinos já usam a família outlined, o render é único (`size(20.dp)`, mesma tinta por estado) e cada tab mantém seu label. Nada forçado.
- **Decisões:** Saúde mantém `MonitorHeart` + label "Saúde" (reconhecimento via label; TalkBack por `Role.Tab`); seleção segue pill lima + `onAccent`; render uniforme 20 dp (grade 24 dp é de desenho, `DESIGN_SYSTEM.md` §6; óptica verificada nos goldens).
- **Testes:** `BottomBarIconsTest` verde (outlined nos 5, labels visíveis, rotas únicas); `BottomBarScreenshotTest` e vocabulário verdes.
- **Goldens:** nenhum drift — `verifyRoborazziDebug --tests BottomBarScreenshotTest` verde sem regravar (revisão visual dark: peso parelho, 5 labels, pill de seleção).
- **Docs:** PRD §UX-HOJE-17 + §0.3/§8 (v0.16, próximo: UX-HOJE-18), `ROADMAP.md` v1.102, `TESTING.md` (novo teste).

### Gates

- `BottomBarIconsTest`, `BottomBarScreenshotTest`, suites de navegação e vocabulário verdes.
- `:app:verifyRoborazziDebug --tests BottomBarScreenshotTest` verde sem regravar; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: reconhecimento do ícone de Saúde com o usuário 0, 200%, TalkBack, tema claro.
- UX-HOJE-18 (números tabulares, P2) é o próximo item.

### Próximo

1. `UX-HOJE-18` (tabular figures em métricas/durações/deltas).
2. Validar P2-17 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P2-16 check-in concluído sem accent (UX-HOJE-16)

**Objetivo:** tirar o preenchimento oliva/borda lima do card concluído (superfície inset neutra + ícone de sucesso) e dar um único alvo de toque ("Revisar"), sem mudar dados, check-in real, regras, ciência ou copy que mude comportamento.

### Concluído

- **Reprodução no HEAD `c371edb`:** `TodayCheckInDoneTest` novo (4 testes) falhou 4/4 no HEAD — título `"Check-in feito hoje"`, sem `checkin-done-icon`, sem tags de estado. O defeito não estava corrigido.
- **Concluído (`CheckInCard` em `TodayScreen.kt`):** variante `INSET` + `Icons.Outlined.CheckCircle` (`success`, 20 dp, decorativo) ao lado do título único `"Check-in de hoje"`; corpo `"Sono, fadiga, dor e estresse registrados."` intacto; pendente mantém `ACCENT`. Card sem `onClick`; único alvo é `checkin-action` (`"Revisar"`/`"Fazer"`, seta + `textSecondary` + 48 dp, política P1-10 intacta). Tags `checkin-card-done`/`pending` travam o estado.
- **Testes:** `TodayCheckInDoneTest` verde (4 testes); `TodayColorRolesTest` (scroll atualizado para o título novo), `TodayLinksPolicyTest`, `TodayPlanTest`, suites Hoje/replan e vocabulário verdes.
- **Goldens:** nenhum drift — `verifyRoborazziDebug --tests TodayScreenshotTest` verde sem regravar (card fora do viewport dos goldens atuais); `checkin-dark/light` intactos.
- **Docs:** PRD §UX-HOJE-16 + §0.3/§8 (v0.15, próximo: UX-HOJE-17), `ROADMAP.md` v1.101, `TESTING.md` (novo teste).

### Gates

- `TodayCheckInDoneTest`, `TodayColorRolesTest`, `TodayLinksPolicyTest`, `TodayPlanTest`, suites Hoje/replan e vocabulário verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest` verde sem regravar; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: ícone `success` no inset, 200%, TalkBack no título + "Revisar", tema claro.
- UX-HOJE-17 (ícones da bottom bar, P2) é o próximo item.

### Próximo

1. `UX-HOJE-17` (ícones fill/stroke da bottom bar).
2. Validar P2-16 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P1-15 entradas de explicação e ajuste (UX-HOJE-15)

**Objetivo:** uma entrada de explicação por contexto (com navegação testada por sheet) e o fluxo de ajuste com gerar × aplicar separados por descrição clara, sem mudar dados, prescrição, regras, ciência ou copy de treino.

### Concluído

- **Inventário (uma por contexto, confirmado no código):** prontidão → “Por que esta prontidão?”; treino → POR QUÊ; plano → “Por que este plano?”; ciclo → “Ver caminho até a prova”; carga → “Ver tendências”; recuperação → “Ver recuperação” (navegação). “Como executar” (modo de fazer) e “Ver mais/menos” (expande) não são explicação; “Ver o que mudou” é condicional e responde “o que mudou” — mantida com justificativa.
- **Não reproduzem (§1.1):** “Ver explicação” (P0-05), “Replanejar minha semana” e “Ajustado de …” (P1-09). Nada forçado.
- **Reproduziu e corrigiu:** “Replanejar semana” sem descrição — caption `plan-replan-note` “Gera uma sugestão; aplicar é opcional.” (`TodayScreen.kt`, `PlanWeekCard`); “Ajustar a semana” (aplica) e “Trocar” (só sessão) intactos.
- **Testes:** `TodayReplanTest` (nota + clique gera o pedido; falhou no HEAD `cb0c0b7` sem a tag) e `TodayPlanTest` (sheet da prontidão a partir da própria entrada); demais navegações já cobertas; Hoje/Coach/replan e vocabulário verdes.
- **Goldens:** regravados após revisão visual (só a caption + deslocamento; 200% em 2 linhas sem corte): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-next-week-dark`. Demais intactos.
- **Docs:** PRD §UX-HOJE-15 + §0.3/§8 (v0.14, próximo: UX-HOJE-16), `ROADMAP.md` v1.100, `TESTING.md` (novos testes + goldens).

### Gates

- `TodayReplanTest`, `TodayPlanTest`, suites do Hoje/Coach/replan e vocabulário verdes (`:app:testDebugUnitTest` completo: 1704 testes, 0 falhas).
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest --tests ReplanScreenshotTest` verde após regravar; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: nota do “Replanejar semana”, fluxos gerar → aplicar, 200%, TalkBack, tema claro.
- UX-HOJE-16 (check-in concluído com superfície accent, P2) é o próximo item.

### Próximo

1. `UX-HOJE-16` (estado concluído do check-in sem variante accent).
2. Validar P1-15 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P1-14 “Planejado” antes do treino real (UX-HOJE-14)

**Objetivo:** mostrar o título do treino real primeiro, com o planejado como contexto secundário (“No lugar de …”) abaixo do título/badge e sem duplicar o “Planejado” na prévia do POR QUÊ, sem mudar dados, prescrição, regras, ciência ou copy de treino.

### Concluído

- **Reprodução no HEAD `da0c152`:** provisório `TodayPlannedContextReproTest` (TDD) falhou 2/2 no HEAD — `planned-intent` (`Planejado: Tempo · 40 min`) acima do título e 2 nós com “Planejado:” no card (`planned-intent` + prévia do POR QUÊ). O defeito não estava corrigido. Provisório removido após virar testes definitivos no `TodayPlanTest`.
- **Hierarquia:** bloco `planned-intent` saiu de antes do título; card agora: título → badge `Ajustado` → `No lugar de [treino] · [duração]` (caption, mesma tag) → zona → métricas. Badge continua, sem substituir o título.
- **Sem duplicação:** prévia do POR QUÊ usa `rationalePreview` (pura, `internal`, só apresentação): omite a primeira frase `Planejado: X (N min). ` quando ajustado; frase única, formato desconhecido ou sem ajuste voltam íntegros. Rationale integral + `planComparison` continuam no sheet; domínio intacto.
- **Testes:** `TodayPlanTest` atualizado (ordem/copy `No lugar de Tempo · 40 min`, zero “Planejado:” no card, 4 casos da função pura); `TodayWorkoutHeaderTest`/`TodayReplanTest`/`TodayLinksPolicyTest`/`TodayGlossaryTest`/`ReplanCopyTest`/`TodayPlanVersionAuditTest`, Hoje/Coach/replan e vocabulário verdes.
- **Goldens:** regravados após revisão visual contra o layout novo (título primeiro, contexto secundário, POR QUÊ sem repetição; 200% quebra o contexto em 2 linhas em fronteira de palavra, sem colisão/corte): `today-workout-header-narrow-dark/light` e `today-workout-header-narrow-200-dark`. `replan-*`, `today-plan-*` e demais intactos.
- **Docs:** PRD §UX-HOJE-14 + §0.3/§8 (v0.13, próximo: UX-HOJE-15), `ROADMAP.md` v1.99, `TESTING.md` (novos testes + goldens).

### Gates

- `TodayPlanTest`, `TodayReplanTest`, suites do Hoje/Coach/replan e vocabulário verdes (`:app:testDebugUnitTest` completo: 1702 testes, 0 falhas).
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest --tests ReplanScreenshotTest` verde após regravar; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: ordem título → “Ajustado” → contexto, 200%, TalkBack, tema claro.
- UX-HOJE-15 (“Excesso de entradas de explicação e ajuste”) é o próximo P1.

### Próximo

1. `UX-HOJE-15` (uma entrada de explicação/ajuste por contexto).
2. Validar P1-14 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P1-13 papéis de cor sobrecarregados (UX-HOJE-13)

**Objetivo:** aplicar a matriz de cor (lima só ação/seleção; warning só atenção; fase com texto neutro) sem mudar dados, prescrição, regras, ciência ou copy de treino.

### Concluído

- **Reprodução no HEAD `ecee73c`:** provisório `LoadBalanceColorReproTest` (TDD) falhou no HEAD (`UNRESOLVED_REFERENCE`); cinco usos decorativos de `accentText` confirmados por inspeção (POR QUÊ, pills `Prévia`/prova, ícone de corrida, `checkin-action` lima + seta — lacuna da P1-10) e TSB sempre `warning`. **Não reproduzem** (§1.1): delta neutro, zona com label, links na política, seleção em lima, statuses. Provisório removido após virar teste definitivo.
- **Matriz:** POR QUÊ em `textSecondary` (barra lima preservada, §0.4); pills `Prévia`/prova com texto `textPrimary` sobre `accentSoft`; ícone de corrida em `textSecondary`; `checkin-action` em `textSecondary` com seta; TSB via `loadBalanceColor(tsb)` (`warning` só se negativo).
- **Mantidos:** barra lima do "Hoje" (foco/seleção + label), TSB negativo em `warning` (atenção legítima), `CheckInCardVariant.ACCENT` (UX-HOJE-16, P2 aberta).
- **Testes:** `TodayColorRolesTest` novo e verde (6 testes); Hoje/Coach/replan, `TodayLinksPolicyTest` e vocabulário verdes.
- **Goldens:** regravados após revisão contra a matriz (só cor de texto/ícone): `today-dark/light`, `today-narrow-dark`, `today-next-week-dark`, `today-workout-header-narrow-dark/light`. `replan-*`, `today-plan-*` e demais intactos.
- **Docs:** PRD §UX-HOJE-13 + §0.3/§8 (v0.12, próximo: UX-HOJE-14), `DESIGN_SYSTEM.md` v2.3 (§3.5 pills de fase), `ROADMAP.md` v1.98, `TESTING.md` (novo teste + goldens).

### Gates

- `TodayColorRolesTest`, `TodayPlanTest`, `TodayReplanTest`, suites do Hoje/Coach/replan e vocabulário verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest --tests ReplanScreenshotTest` verde após regravar; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: matriz de cor, 200%, TalkBack, tema claro.
- UX-HOJE-14 (“Planejado” antes do treino real) é o próximo P1.

### Próximo

1. `UX-HOJE-14` (título real primeiro, planejado como contexto).
2. Validar P1-13 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P1-12 métricas sem unidade e hints (UX-HOJE-12)

**Objetivo:** dar unidade explícita às métricas Base/Fadiga/Balanço, encurtar os hints sem quebrar a unidade e equilibrar as colunas com divisores, sem mudar dados, prescrição, regras, ciência ou copy de treino.

### Concluído

- **Reprodução no HEAD `13e3f4c`:** teste provisório `TodayLoadMetricsReproTest` (2 testes) falhou 2/2 no HEAD — sem unidade (`load-metric-base-unit` inexistente) e hints longos (`média 42 d` inexistente). O defeito não estava corrigido. Provisório removido após virar teste definitivo. `tnum` **não reproduzido** (§1.1): `McTextStyles.metric`/`overline` já tabulares; só regressão.
- **Métricas (`WeeklyLoadCard`):** `unitBelowValue="carga"` em linha própria por coluna (lado a lado espremia valor + unidade a 200% — golden intermediário desalinhou o `-7`; linha própria mantém baseline comum), hints `média 42\u00A0d`/`média 7\u00A0d` (NBSP U+00A0, sem quebrar “42 d”) e `base − fadiga`, divisores `VerticalDivider` em `Row(IntrinsicSize.Min)` com `load-metrics`.
- **Design system (`McStat`, default intacto):** `labelMaxLines`/`hintMaxLines` (default `MAX`) + `unitBelowValue` (caption, 1 linha); 30+ chamadas inalteradas.
- **Testes:** `TodayLoadMetricsTest` novo e verde (5 testes: unidade, hints com NBSP, 2 divisores, 200%, `tnum`); `TodayPlanTest`/`TodayReplanTest`/`TodayLinksPolicyTest`/`TodayGlossaryTest`/`ReplanCopyTest`/`TodayPlanVersionAuditTest`, Hoje/Coach/replan e vocabulário verdes.
- **Goldens:** regravados após revisão visual (só métricas, baselines alinhados, sem colisão/corte): `today-plan-dark/light`, `today-plan-adjusted-dark`. `today-plan-adjusted-narrow-200-dark` (fora do viewport), `today-next-week-dark`, `replan-*` e demais intactos.
- **Docs:** PRD §UX-HOJE-12 + §0.3/§8 (v0.11, próximo: UX-HOJE-13), `DESIGN_SYSTEM.md` v2.2 (`McStat` + bloco de carga), `ROADMAP.md` v1.97, `TESTING.md` (novo teste + goldens).

### Gates

- `TodayLoadMetricsTest`, `TodayPlanTest`, `TodayReplanTest`, suites do Hoje/Coach/replan e vocabulário verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest --tests ReplanScreenshotTest` verde após regravar; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: métricas com unidade, hints a 200%, TalkBack, tema claro.
- UX-HOJE-13 (papéis de cor sobrecarregados) é o próximo P1.

### Próximo

1. `UX-HOJE-13` (matriz de uso de cor).
2. Validar P1-12 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P1-11 truncamento e resumo sem separação (UX-HOJE-11)

**Objetivo:** separar o resumo com `McDivider` + overline “RESUMO DA SEMANA” e nunca cortar no meio de palavra — texto completo quando cabe, senão preview truncado em fim de frase por função testada — com “Ver mais”/“Ver menos” expandindo sem perder o contexto, sem mudar dados, prescrição, regras, ciência ou copy de treino.

### Concluído

- **Reprodução no HEAD `e4fd601`:** teste provisório `TodayRationaleReproTest` (2 testes) falhou 2/2 no HEAD — sem divisor/rótulo/`testTag` e `maxLines=2` + `Ellipsis` cortando mid-word. O defeito não estava corrigido. Provisório removido após virar testes definitivos.
- **Truncamento (`PlanRationale.kt`, novo):** `truncatePlanRationalePreview(rationale, maxLength=120)` — curto íntegro; acima do orçamento, último fim de frase (`.`, `!`, `?`, `…`) a partir da metade, senão última fronteira de palavra; sem reticências no meio de token (a continuação é o botão “Ver mais”).
- **Hoje (`PlanWeekCard`):** `McDivider(plan-rationale-divider)` + overline “RESUMO DA SEMANA” (`plan-rationale-label`) + `Text(plan-rationale)` com preview colapsado ou texto completo expandido, sem `Ellipsis` de layout; toggle `plan-rationale-toggle` intacto (sem seta, `textSecondary`, 48 dp — padrão UX-HOJE-10); `remember(plan.rationale)` preserva o contexto. Mesmo padrão no ramo vazio.
- **Testes:** `PlanRationaleTruncateTest` (8 testes) + `TodayPlanRationaleTest` (4 testes: divisória + rótulo, preview em fronteira, expandir sem perder contexto + colapsar, curto sem toggle) novos e verdes; `TodayGlossaryTest > engine upgrade…` ganhou scroll até o corpo (o plano cresceu com a divisória; o nó existia, só estava fora do viewport). `TodayPlanTest`/`TodayReplanTest`/`TodayLinksPolicyTest`/`TodayGlossaryTest`/`ReplanCopyTest`/`TodayPlanVersionAuditTest`, Hoje/Coach/replan e vocabulário verdes.
- **Goldens:** regravados após revisão visual (só divisor + rótulo; rationale curto por inteiro; 200% em palavra completa): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-next-week-dark` (só o plano acima). `replan-*`, `today-dark/light`, `today-narrow-*`, `today-race-*`, `today-briefing-*`, `today-load-*`, `today-workout-header-*` e `today-cycle-summary-dark` intactos.
- **Docs:** PRD §UX-HOJE-11 + §0.3/§8 (v0.10, próximo: UX-HOJE-12), `DESIGN_SYSTEM.md` v2.1 (§11 blueprint do resumo), `ROADMAP.md` v1.96, `TESTING.md` (novos testes + goldens).

### Gates

- `TodayPlanRationaleTest`, `PlanRationaleTruncateTest`, `TodayPlanTest`, `TodayReplanTest`, `TodayLinksPolicyTest`, suites do Hoje/Coach/replan e vocabulário verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest --tests ReplanScreenshotTest` verde após regravar; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: resumo com divisor + rótulo, “Ver mais/menos”, 200%, TalkBack, tema claro.
- UX-HOJE-12 (métricas sem unidade e hints) é o próximo P1.

### Próximo

1. `UX-HOJE-12` (unidade explícita + hints sem quebrar).
2. Validar P1-11 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P1-10 links com setas, alinhamentos e pesos (UX-HOJE-10)

**Objetivo:** política única de links na aba Hoje (navegação com seta + `textSecondary`, ação sem seta, 48 dp, alinhamento por tipo de card), sem mudar dados, prescrição, regras, ciência ou copy de treino.

### Concluído

- **Reprodução no HEAD `67752ce`:** `TodayLinksPolicyReproTest` (provisório) falhou no HEAD — `complete-today` com 40 dp (`expected >= 48.dp`). O defeito não estava corrigido. Removido após virar `TodayLinksPolicyTest` definitivo.
- **Política:** `McTextButton` com KDoc UX-HOJE-10 + `testTag("mc-link-arrow")` na seta (sem mudar default visual global); `DESIGN_SYSTEM.md` v2.0 (§7.1).
- **Hoje/replan/ciclo/prova (44 sites + 2 no bloco comum):** navegação com seta + `textSecondary` (`Ver corrida` 2×, `Por que este plano?`, `Ver o que mudou` 2×, `Ver caminho até a prova`, `Ver tendências` 2×, `Ver recuperação`, `Por que esta prontidão?`, `Fazer check-in`, `Revisar`, `Como executar`, `Ver passagens por km`); ação afirmativa em lima sem seta (`Já corri`, `Pular`, `Replanejar semana`, `Agora não`, `Desfazer`, etc.); dispensa neutra em `textSecondary` sem seta (`Entendi`, `Fechar`, `Cancelar`, `Voltar`, `Ver mais/menos`, `Ver fontes`); 48 dp em todos; rodapé único à direita, múltiplo à esquerda, pares em `SpaceBetween`, por-linha à direita.
- **Não reproduzidos (§1.1):** `Ver explicação` (removido na P0-05) e `Replanejar minha semana` como texto (virou `Replanejar semana` na P1-09).
- **Testes:** `TodayLinksPolicyTest` novo e verde (6 testes: seta/navegação, 48 dp, alinhamento, AA); `TodayPlanTest`/`TodayReplanTest`/`TodayGlossaryTest`/`ReplanCopyTest`/`TodayPlanVersionAuditTest`, Hoje/Coach/replan e vocabulário verdes.
- **Goldens:** regravados após revisão visual (seta + cinza + 48 dp, sem colisão/corte): 16 do `TodayScreenshotTest`, `today-cycle-summary-dark`, `profile-race-dark/light`. `replan-dark/light` intactos. 200% mantém o wrap pré-existente de `Por que esta prontidão?` (seta oculta em 2 linhas), pendente do grid da UX-HOJE-12.
- **Docs:** PRD §UX-HOJE-10 (v0.9, próximo: UX-HOJE-11), `DESIGN_SYSTEM.md` v2.0 (§7.1), `ROADMAP.md`, `TESTING.md`.

### Gates

- `TodayLinksPolicyTest`, `TodayPlanTest`, `TodayReplanTest`, suites do Hoje/Coach/replan e vocabulário verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest --tests ReplanScreenshotTest` verde após regravar; ciclo (`CycleOverviewScreenshotTest`) e perfil (`ProfileScreenshotTest`, só bloco comum de prova) verdes após regravar.
- `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: links com seta anunciados pelo TalkBack, 48 dp de toque, 200%, tema claro.
- UX-HOJE-11 (truncamento/resumo) é o próximo P1.

### Próximo

1. `UX-HOJE-11` (resumo sem “sema…” + `McDivider` + “Ver mais/menos”).
2. Validar P1-10 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P1-09 terminologia e validação P1-08 liberada

**Objetivo:** aplicar o glossário único da UX-HOJE-09 (status “Ajustado”/“Feito”, sublinha “Era …”, ações da semana, link do ciclo, copy do replan sem “motor”) e registrar a validação no aparelho da P1-08, liberada pelo usuário 0. Sem mudar dados, prescrição, regras, ciência ou copy de treino.

### Concluído

- **Validação P1-08 liberada:** o usuário 0 validou no aparelho em 30/11/2026 (scroll sem versões, sheets de detalhes, 200%, TalkBack com voz, tema claro) e liberou a fatia.
- **Reprodução no HEAD `54bd479` + P1-08:** `TodayGlossaryTest` (4 testes) e `ReplanCopyTest` (2 testes), novos, falharam 6/6 antes da correção. O defeito não estava corrigido.
- **Motor → plano:** “O motor do plano evoluiu” → “O plano foi atualizado” (`ReplanUi.body`); “nova versão do motor” → “nova versão do plano” (`ReplanUi` + `PlanReplanner.label()`/`rationale()`); “Nova versão do motor do plano disponível.” → “Nova versão do plano disponível.” (motivo de revisão, texto livre sem gate de versão). “Referência do motor”/“O motor decide o treino” mantidos ([OK] F6).
- **Glossário:** “Feito · ajustado” → “Feito” (sublinha “Era …” preserva o ajuste); “Ajustado hoje” → “Ajustado” (pill + status); “Ajustado de X” → “Era X”; “Replanejar minha semana” → “Replanejar semana”; “Ver caminho” → “Ver caminho até a prova” (desvio justificado: espelha o sheet “Caminho até a prova”); “Ajustar a semana”/“Trocar” mantidos (P1-07). “Hoje é fácil” (título de prescrição do domínio) fora de escopo sem bump/ADR.
- **Testes:** `TodayGlossaryTest` + `ReplanCopyTest` novos e verdes; `TodayPlanTest`/`TodayReplanTest`/`ApplyReplanTest`/`PlanReplannerTest` atualizados; Hoje/Coach/replan/perfil/conteúdo/application + `:core:domain:test` verdes; vocabulário verde.
- **Goldens:** regravados após revisão (só copy): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-workout-header-narrow-{dark,light,200-dark}`, `today-next-week-dark`, `today-cycle-summary-dark`. `replan-dark/light` intactos (verify passou com os bytes da P1-08).
- **Docs:** PRD §UX-HOJE-09 + §0.3/§8 (v0.8, próximo: UX-HOJE-10), `ROADMAP.md` v1.94, `TESTING.md` (novos testes + goldens).

### Gates

- `TodayGlossaryTest`, `ReplanCopyTest`, `TodayPlanTest`, `TodayReplanTest`, `PlanReplannerTest`, `ApplyReplanTest` e suites do Hoje/Coach/replan/perfil/conteúdo/application verdes.
- `:app:verifyRoborazziDebug` (Hoje + replan + ciclo + perfil) verde após regravar; `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff. Copies do domínio alteradas são texto livre de motivo de revisão (sem gate de versão; refusal usa versão/hash).

### Pendente

- Validar a copy da P1-09 no aparelho (200%, TalkBack com voz, tema claro).
- UX-HOJE-10 (links com setas, alinhamentos e pesos) é o próximo P1.

### Próximo

1. `UX-HOJE-10` (auditoria de `McTextButton`: seta, alinhamento, peso).
2. Validar P1-09 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P1-08 versões expostas e auditoria no sheet

**Objetivo:** tirar `v1`/`v1 → v2` do scroll principal (D5 A + C, decisão do usuário 0) e levar a auditoria (versão + rule IDs/evidence IDs) para o sheet, sem tocar em dados, prescrição, regras, ciência ou copy que mude o treino.

### Concluído

- **D5 fechada com o usuário 0:** **A + C** — remover os pills do scroll; auditoria no sheet. B (“Plano atual” no scroll) descartado como rótulo principal; “Plano atual · versão X” e “Nova versão” vivem só no sheet.
- **Reprodução no HEAD `54bd479`:** o teste novo `TodayPlanVersionAuditTest` (3 testes) falhou 3/3 no HEAD — `plan-version` (`v2`) no header, `replan-version` (`v1 → v2`) no card e título “Plano v1 → v2” no sheet. O defeito não estava corrigido.
- **Scroll:** pill `v${planVersion}` removido do `PlanWeekCard`; pill `vFrom → vTo` removido do `ReplanSuggestionCard` (o Coach reutiliza o card no sheet de sugestão, então herda a correção); import `McPill` removido do `ReplanCard.kt`.
- **Auditoria no sheet:** `ReplanChangesSheet` com título “Nova versão” (`replan-changes-title`) + “Versão X → Y” (`replan-changes-version`, caption `textTertiary`); `ExplanationSheet` do plano com `planVersion` opcional e “Plano atual · versão X” (`plan-details-version`) dentro de “Ver fontes e detalhes técnicos”, junto às regras/evidências. Nenhum número como título/pill principal.
- **Testes:** `TodayPlanVersionAuditTest` novo (scroll sem versões; sheet do plano com versão + `R-`/`EV-`; revisão com “Nova versão” + “Versão 1 → 2”); `TodayReplanTest` atualizado (sem badge, “Nova versão” no diff) e `CoachScreenTest` atualizado (sheet sem selo, headline preservada). Suites do Hoje/Coach/replan/conteúdo/nível/perfil verdes.
- **Goldens:** regravados após revisão visual (só o pill interno sumiu; o deslocamento do diff é o header mais baixo): `replan-dark/light`, `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-workout-header-narrow-{dark,light}` e `today-next-week-dark`. Demais goldens estáveis.
- **Docs:** PRD §UX-HOJE-08 + D5 + §0.3/§8 (próximo: UX-HOJE-09), `ROADMAP.md` v1.93, `TESTING.md` (novo teste + goldens).

### Gates

- `TodayPlanVersionAuditTest`, `TodayPlanTest`, `TodayReplanTest`, `CoachScreenTest` e suites do Hoje/Coach/replan/conteúdo/nível/perfil verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest --tests ReplanScreenshotTest` verde após regravar.
- `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- ~~Validar no aparelho quando houver sugestão ativa: scroll sem versões, sheet “Por que este plano?” (versão + IDs no toggle), sheet “O QUE MUDOU” (“Nova versão” + “Versão X → Y”), 200%, TalkBack com voz, tema claro.~~ **Validado no aparelho e liberado pelo usuário 0 em 30/11/2026** (scroll sem versões, sheets de detalhes, 200%, TalkBack com voz, tema claro).
- UX-HOJE-09 (terminologia inconsistente) é o próximo P1.

### Próximo

1. `UX-HOJE-09` (glossário único).
2. Validar P1-08 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P1-07 card de ajuste e confiança órfã

**Objetivo:** uma primária + “Agora não” visíveis, supressão em overflow com confirmação (D6 C + A, decisão do usuário 0) e `McConfidenceBadge` com dono, no `ReplanSuggestionCard` e no `LevelGraduationCard`, sem tocar em dados, prescrição, ciência ou copy que mude o treino.

### Concluído

- **D6 fechada com o usuário 0:** **C + A** — “Não mostrar este ajuste hoje” (escopo explícito) em overflow “Mais opções” com diálogo de confirmação; remover (B) descartado porque o adiamento é um uso legítimo.
- **Reprodução no HEAD `7589e72`:** os 3 testes novos falharam no HEAD — “Não sugerir hoje” + caption órfã no card, sem overflow nem diálogo. O defeito não estava corrigido.
- **Cards:** `IconButton` “Mais opções” (48 dp) + `DropdownMenu` + `AlertDialog` (“some pelo resto do dia; o plano/nível atual continua valendo”) com “Não mostrar hoje” + “Voltar”; `McConfidenceBadge` com `owner` (“Ajuste · …”, “Nível · …”) junto ao título; `confidenceLabel`/`levelConfidenceLabel` removidas.
- **Testes:** 2 novos em `TodayReplanTest` (overflow + confirmação, cancelamento sem efeito) + 1 em `LevelGraduationCardTest`; fluxos antigos atualizados para o novo caminho; `LevelGraduationProfileTest` rolando até o aceite (card cresceu). Suites do Hoje/nível/replan/Coach e vocabulário verdes.
- **Goldens:** `replan-dark/light` regravados após revisão (mudança intencional). `today-*`, `bottom-bar-*` e demais estáveis.
- **Docs:** PRD §UX-HOJE-07 + D6 + §0.3/§8 (próximo: UX-HOJE-08), `ROADMAP.md` v1.92, `TESTING.md` (novos testes + goldens).

### Gates

- `TodayReplanTest`, `LevelGraduationCardTest`, `LevelGraduationProfileTest`, `ReplanScreenshotTest`, suites do Coach e gates de vocabulário verdes.
- `:app:verifyRoborazziDebug --tests ReplanScreenshotTest` e `--tests TodayScreenshotTest` verdes.
- `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho quando houver sugestão ativa: overflow, diálogo e badge nos dois cards, 200%, TalkBack com voz, tema claro. Em 30/11/2026 o motor não tinha sugestão ativa (sem “AJUSTE DA SEMANA” no Hoje; Perfil em “PRÓXIMO NÍVEL”/Stay), então o fluxo novo não era exercitável sem fabricar estado — fora de escopo; bancada cobre (goldens + UI). Sweep de regressão no aparelho ok: Perfil a 200% sem sobreposição, paridade light, fonte/tema revertidos, app devolvido ao Hoje.
- UX-HOJE-08 (versões v1/v2, D5 = A + C) é o próximo P1 e depende de decisão do usuário 0.

### Próximo

1. `UX-HOJE-08` (versões expostas) — depende de validar D5 (“Plano atual” + sheet de detalhes) com o usuário 0.
2. Validar P1-07 no aparelho antes de acumular mudanças.

## Sessão 2026-11-30 — UI/UX do Hoje: P0-06 bottom bar sem folga da gesture bar

**Objetivo:** dar 72 dp + safe area, folga de 12 dp até o pill de gesto e labels em até 2 linhas a 200%, sem tocar em dados, prescrição, ciência, header do treino, gráfico ou copy.

### Concluído

- **Reprodução no HEAD `7589e72`:** o teste novo `bottom bar meets 72dp minimum before insets` falhou no HEAD (`Actual height is 68.0.dp, expected at least 72.0.dp`); o componente usava `heightIn(min = 68.dp)`. O defeito não estava corrigido.
- **`McBottomBar`:** `heightIn(min = 68.dp)` → `72 dp` na `Row` e nos itens; `navigationBarsPadding()` mantido (gesture nav e 3-button nav via inset do sistema); padding dos itens de `6 dp` vertical para `top 8 dp / bottom 12 dp` (12 dp de folga além do inset); fundo com tokens + `HorizontalDivider` (`borderSubtle`) como separação; `maxLines = 2` e `Role.Tab` intactos; sem hex solto, sem dynamic color, sem dependência nova.
- **Testes:** `BottomBarScreenshotTest` com `bottom bar meets 72dp minimum before insets` (72 dp + alvos ≥48 dp e largura ≥48 dp), `labels stay visible with two lines at 200 percent` (“Tendências” visível em 2 linhas) e os existentes (cresce ≥80 dp em 200%, seleção `Role.Tab` + clique).
- **Goldens:** regravados após revisão (mudança intencional de altura/respiro): `bottom-bar-dark`, `bottom-bar-light`, `bottom-bar-narrow-200-dark` (200% quebra em 2 linhas sem sumir). Suíte completa: só os 3 da bar driftaram; `TodayScreenshotTest` verde (telas não embutem a bar).
- **Docs:** PRD §UX-HOJE-06 + §0.3/§8 (P0-01 a P0-06; próximo: validar no aparelho), `DESIGN_SYSTEM.md` v1.9 (§5/§7), `ROADMAP.md` v1.91, `TESTING.md` (novos testes + goldens).

### Gates

- `:app:testDebugUnitTest` para `TodayPlanTest`, `TodayScreenshotTest`, `TodayWorkoutHeaderTest`, `TodayLoadHeaderTest` verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest` e `--tests BottomBarScreenshotTest` (após regravar) verdes.
- `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest > blocks swapping a session into a race date`, `TutorialSystemBackTest` (flake de ordem) e `TodayLoadChartScreenshotTest narrow-200` (`Unable to find the image of the target root component` na suíte cheia, passa isolado). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- 3-button nav e TalkBack com voz: cobertos por `navigationBarsPadding()` + `Role.Tab` em teste; confirmação manual no aparelho fica a critério do usuário 0.
- P0-01 a P0-06 validados em bancada e no aparelho (usuário 0 confirmou em 30/11/2026: gesture nav, dark/light, 200%, troca de tabs).

### Próximo

1. Validar P0-01 a P0-06 no aparelho com o usuário 0.
2. Priorizar a fatia P1 (consistência) com o usuário 0.

## Sessão 2026-11-30 — UI/UX do Hoje: P0-05 hierarquia de ações do treino

**Objetivo:** dar uma primária (“Iniciar”), “Trocar” secundária, “Como executar” terciária e “Já corri” com confirmação (D1 A+B), com CTA acima da rationale e POR QUÊ fundido, sem tocar em dados, prescrição, ciência, header do card, gráfico ou conteúdo do briefing/sheet.

### Concluído

- **D1 fechada com o usuário 0:** **A + B** — sem “Concluir treino” no card; conclusão principal via Iniciar → “Encerrar treino” → `CompleteSessionDialog`, com “Já corri” terciária que abre o mesmo diálogo com confirmação por evidência.
- **Reprodução no HEAD `5992970`:** `TodayWorkoutActionsTest` (novo, 9 testes) falhou em 6/9 no HEAD — “Concluir treino” + “Ver explicação” soltos, “Como correr hoje” full-width e CTA abaixo da rationale. O defeito não estava corrigido.
- **`NextWorkoutCard` (`TodayScreen.kt`):** `Row today-workout-actions` (Trocar + Iniciar com tag `today-start-cta`) acima da rationale; linha terciária (`SpaceBetween`) com “Como executar” (mesma tag `today-briefing-cta`, mesmo sheet) + “Já corri” (tag `complete-today`); POR QUÊ virou `Row today-why-open` clicável (`role=Button`) sem `McTextButton` solto. Em `DONE`/`CLOSED` sem ações; `canTrain=false`/`canComplete=false` desabilitam Iniciar/Já corri; briefing ausente esconde “Como executar”; `completionMessage` + “Entendi”, “Ver corrida” e “Corrigir registro” intactos.
- **Testes:** `TodayWorkoutActionsTest` verde (9/9); `TodayPlanTest`/`TodayBriefingTest` atualizados para “Já corri”/“Como executar”/`today-why-open`; `TodayLoadHeaderTest.setLoadState` agora rola até “Ver tendências” (card encurtado mudava o ponto de scroll em 200%).
- **Goldens:** regravados após revisão (mudança intencional): `today-dark/light`, `today-narrow-dark`, `today-next-week-dark`, `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-workout-header-narrow-{dark,light,200-dark}`. `today-race-*`, `today-briefing-*`, `today-load-*` e `today-narrow-200-dark` estáveis.
- **Docs:** PRD §UX-HOJE-05 + D1 + §0.3/§8 (próximo: UX-HOJE-06), `DESIGN_SYSTEM.md` v1.8 (§11 blueprint), `ROADMAP.md` v1.90, `TESTING.md` (novo teste + goldens).

### Gates

- `:app:testDebugUnitTest` para `TodayPlanTest`, `TodayScreenshotTest`, `TodayWorkoutHeaderTest`, `TodayLoadHeaderTest`, `TodayLoadDeltaCopyTest`, `TodayLoadChartTest`, `TodayBriefingTest`, `TodayExplanationBlockTest` e `TodayWorkoutActionsTest` verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest` verde; `TodayLoadChartScreenshotTest` passa isolado (flake de ordem em suíte cheia, como `TutorialSystemBackTest`).
- `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Preexistentes seguem fora desta fatia: `TodayViewModelPersistTest > blocks swapping a session into a race date` e `TutorialSystemBackTest` (flake de ordem). `check`/`koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: 360 dp, 200%, TalkBack (POR QUÊ/Já corri anunciados, estado desabilitado), tema claro.
- Em 200%, labels “DISTÂNCIA”/“INTENSIDADE” e dia “Dom” ainda quebram; ficam para `UX-HOJE-12`/revisão do grid.

### Próximo

1. `UX-HOJE-06` (bottom bar: 72 dp + safe area, folga da gesture bar, labels ≤2 linhas em 200%).
2. Validar P0-01 a P0-05 no aparelho antes de acumular mudanças.

## Sessão 2026-11-29 — UI/UX do Hoje: P0-04 gráfico da carga

**Objetivo:** dar escala, unidade, zero legível e marcador de “hoje” ao gráfico de carga da semana, sem tocar no header (número + delta), em dados, prescrição, ciência ou copy que mude o treino.

### Concluído

- **Reprodução no HEAD `74fddc2`:** os 5 testes novos de `TodayLoadChartTest` falharam no HEAD — o gráfico não tinha `today-load-chart`, nem `contentDescription`, dias zerados viravam traços de 2 dp com `surfaceInset` e hoje zerado virava traço lima (parecia aba selecionada). O golden `today-plan-dark` antigo registrava a fileira de traços. O defeito não estava corrigido.
- **Decisão de componente:** `McBarChart` (Vico) não coube — com dias vazios como `null` o domínio de x encurta e os labels das pontas (Seg/Dom) desaparecem; com `0.0` a semana toda zerada renderiza eixos sem barras e sem estado vazio. O gráfico custom foi mantido e cumpre o mesmo contrato; `McCharts.kt` não mudou; nenhuma dependência nova.
- **`WeeklyLoadChart` (antes `WeeklyLoadBars`):** uma pergunta (“como a carga se distribui na semana?”); linha de leitura “Carga por dia da semana, em km.”; labels diretos de valor com `tnum` (máximo em `textPrimary`); eixo base 1 dp `borderSubtle`; slot vazio para dia sem carga; hoje vira label “Hoje” em `textPrimary` — marcador separado do dado, nada de barra de 2 dp. Semana toda zerada (janela móvel com dado, semana sem corrida) mostra a moldura da semana + “Sem corridas nesta semana.”, sem duplicar o estado vazio do card.
- **200%:** o primeiro golden capturou os labels de dia quebrando e cortando (“Se/g”, “Hoj/e”) e `TextAutoSize` não engajou sob Robolectric. Corrigido com cap determinístico de tamanho visual (~14 sp para dias, ~15 sp para valores) e linha de altura calculada por `fontScale`; a área de barra encolhe conforme a fonte em vez de cortar contra o card.
- **Acessibilidade:** um único `contentDescription` no gráfico (`mergeDescendants`): “Carga por dia da semana, em km. Seg: sem corrida. Ter: 4,2 km. … hoje (Sex): sem corrida. …”.
- **Testes:** `TodayLoadChartTest` (5 testes: descrição com valores + unidade, hoje zerado sem barra com zero pixels lima, dias zerados como espaço reservado, hoje com carga destacado e descrito, semana zerada com estado claro) e `TodayLoadChartScreenshotTest` (4 goldens). Suites do Hoje (`TodayPlanTest`, `TodayScreenshotTest`, `TodayWorkoutHeaderTest`, `TodayLoadHeaderTest`, `TodayLoadDeltaCopyTest`, `TodayLoadScreenshotTest`) verdes.
- **Goldens:** novos `today-load-chart-narrow-200-{dark,light}` (hoje zerado, 360 dp/200%) e `today-load-chart-empty-{dark,light}` (semana toda zerada); atualizados `today-plan-dark`, `today-plan-light` e `today-plan-adjusted-dark` após revisão visual. Os demais goldens do Hoje e os de carga (header) ficaram estáveis.
- **Docs:** PRD §UX-HOJE-04 e §8, `DESIGN_SYSTEM.md` (§8.1 regra 13 + §8.2 linha/nota do gráfico), `ROADMAP.md` (v1.89) e `TESTING.md` atualizados.

### Gates

- `:app:testDebugUnitTest` para as suites do Hoje + `TodayLoadChartTest` verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest` verde; `verifyRoborazziDebug` completo confirmou zero drift de golden.
- `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- As falhas preexistentes seguem fora desta fatia: `TodayViewModelPersistTest > blocks swapping a session into a race date` (`NoSuchElementException` em `WeeklyPlanGenerator.selectTaperStridesDay`) e `TutorialSystemBackTest` (flake de ordem). `check` e `koverVerify` não fecham por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: TalkBack no gráfico (descrição com valores diários), 360 dp, 200% e tema claro.
- Em 200%, os labels das métricas (“DISTÂNCIA”, “INTENSIDADE”) e o dia “Dom” do plano ainda quebram; seguem para `UX-HOJE-12`/revisão do grid.

### Próximo

1. `UX-HOJE-05` (hierarquia de ações do treino) — depende de validar D1 (“Concluir treino”) com o usuário 0.
2. Validar P0-01 a P0-04 no aparelho antes de acumular mudanças de layout.

## Sessão 2026-11-29 — UI/UX do Hoje: P0-03 cabeçalho da carga

**Objetivo:** corrigir a hierarquia do header de carga em 360 dp/200%, fazer o número voltar a ser o herói e transformar o delta em uma linha neutra, sem tocar em dados, prescrição, ciência, gráfico ou copy que mude o treino.

### Concluído

- **Reprodução no build de `dev` (`836a15c`):** o golden novo `today-load-header-narrow-200-dark` mostrava o `McPill` amber “Aumento 1,42× · últimos 7 d vs. 4 semanas” em quatro linhas, maior que o número e cortando o card; `TodayLoadHeaderTest` falhou no HEAD porque o chip de delta ainda não existia. O defeito não estava corrigido.
- **D4 confirmada pelo usuário 0:** opção **C — neutra + seta**. O delta é dado, não veredito; o `acwrColor` (success/warning/danger) foi removido do Hoje.
- **Header da carga:** `WeeklyLoadHeader` em `Column`; número (`metric`) e “km” em `alignByBaseline`; delta em `McCompactPill` de uma linha abaixo, com `softWrap=false`/ellipsis. A copy visível é “1,42× vs. 4 sem”; a descrição acessível carrega “Carga dos últimos 7 dias: 1,42 vezes a média das 4 semanas anteriores.” A seta (`TrendingUp`/`TrendingDown`/`TrendingFlat`) indica a direção. “Carga em calibração” também vira chip compacto e neutro, com descrição de 28 dias insuficientes.
- **Design system:** `McCompactPill` ganhou `leadingIcon` e `textStyle` opcionais; o delta usa `tnum` e o default de `McPill`/`McCompactPill` não mudou. Nenhuma tela fora do Hoje usa `McCompactPill`.
- **Testes:** `TodayLoadHeaderTest` cobre 360 dp/200%, linha de base do número/unidade, ausência de sobreposição, delta abaixo e de uma linha, altura ≤36 dp, direções/descrições, calibração e delta longo. `TodayLoadDeltaCopyTest` cobre formatação/arredondamento. `TodayPlanTest` foi atualizado para a copy e a descrição novas.
- **Goldens:** novos `today-load-header-narrow-200-dark/light`; atualizados `today-plan-dark`, `today-plan-light`, `today-plan-adjusted-dark` e `today-next-week-dark` após revisão visual. `today-dark/light`, `today-narrow-*`, `today-briefing-*` e os goldens de prova permaneceram estáveis.
- **Docs:** PRD §UX-HOJE-03 e D4, `DESIGN_SYSTEM.md`, `ROADMAP.md` e `TESTING.md` atualizados.

### Gates

- `TodayPlanTest`, `TodayScreenshotTest`, `TodayWorkoutHeaderTest`, `TodayLoadHeaderTest` e `TodayLoadDeltaCopyTest` verdes.
- `:app:verifyRoborazziDebug` para `TodayScreenshotTest` e `TodayLoadScreenshotTest` verde.
- `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- As falhas preexistentes seguem fora desta fatia: `TodayViewModelPersistTest > blocks swapping a session into a race date` (`NoSuchElementException` em `WeeklyPlanGenerator.selectTaperStridesDay`) e `TutorialSystemBackTest` (flake de ordem). `koverVerify` não fecha por causa delas.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: 360 dp, 200%, TalkBack (descrição longa do delta) e tema claro.
- O gráfico (`WeeklyLoadBars`) e `UX-HOJE-04` ficaram intocados; o próximo P0 é o eixo/escala/zero do gráfico.
- Em 200%, os labels das métricas ainda quebram (“DISTÂNCIA”, “INTENSIDADE”) e o dia “Dom” do plano quebra na coluna de 48 dp; seguem para `UX-HOJE-12`/revisão do grid.

### Próximo

1. `UX-HOJE-04` (gráfico de carga) — não depende de decisões abertas.
2. Validar P0-01/P0-02/P0-03 no aparelho antes de acumular mudanças.

## Sessão 2026-11-29 — UI/UX do Hoje: P0-02 pill de zona

**Objetivo:** eliminar a elipse do pill de zona no header do treino, separar status de zona e fechar a pendência de 200% do status da P0-01, sem tocar em dados, prescrição, ciência ou copy que mude o treino.

### Concluído

- **Reprodução no build de `dev`:** o golden `today-narrow-200-dark` mostrava o pill de zona comprimido na borda do card; o teste novo `TodayWorkoutHeaderTest` falhou no HEAD porque `today-zone-chip` ainda não existia. O defeito não estava corrigido.
- **Design system:** `McCompactPill` (uma linha, `softWrap=false`, ellipsis, 28 dp a 100% e 33 dp a 200%, `contentDescription` opcional) e `McStatusLabel` (ponto + label, sem cápsula). O default de `McPill` ficou intacto.
- **Card do treino:** status (“Ajustado hoje”, “Concluído”, “Encerrado”) logo abaixo do título; zona em chip compacto acima das métricas. A cor do chip segue a zona (Z1–Z5), mas o rótulo continua sendo a fonte de verdade. `contentDescription` legível: “Zona 2, leve”.
- **Plano da semana:** o status das linhas passou de `McPill` para `McStatusLabel`, fechando a pendência de 200% (“Feito · verificado” em uma linha). O grid da P0-01 (dia/título/duração) não regrediu.
- **Testes:** `TodayWorkoutHeaderTest` cobre uma linha (`lineCount`/`maxLines`/`softWrap`), altura ≤36 dp em 200%, `contentDescription` e a ordem título → status → zona. `TodayPlanTest` segue verde; `TodayBriefingTest` passou a rolar até o selo encerrado.
- **Goldens:** novos `today-workout-header-narrow-{dark,light}.png` (360 dp) e `today-workout-header-narrow-200-dark.png` (360 dp/200%); atualizados `today-{dark,light}`, `today-narrow-{dark,200-dark}`, `today-next-week-dark`, `today-plan-{dark,light}` e `today-plan-adjusted-{dark,narrow-200-dark}`. Revisão visual dark/light/200% feita.

### Gates

- `TodayPlanTest`, `TodayScreenshotTest` e `TodayWorkoutHeaderTest` verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest` verde.
- `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- Pacote `com.meucoach.app.ui.today.*`: 182 testes, apenas a falha preexistente de `TodayViewModelPersistTest` (a mesma reproduzida em `3df8d3d`).
- `koverVerify` não fecha porque depende da suíte completa e esbarra nas duas falhas preexistentes: `TodayViewModelPersistTest > blocks swapping a session into a race date` e `TutorialSystemBackTest` (flake de ordem já documentado). Nenhuma delas é regressão desta fatia.
- Sem dependência nova, sem migração, sem dado real no diff.

### Pendente

- Validar no aparelho: status/zona em 360 dp, 200%, TalkBack (“Zona 2, leve”) e tema claro.
- Em 200%, labels das métricas do card ainda quebram (“DISTÂNCIA”, “INTENSIDADE”) e o dia “Dom” do plano quebra na coluna de 48 dp; são anteriores a esta fatia e ficam para `UX-HOJE-12`/revisão do grid.
- O `v1` do header do plano continua quebrando em 200%; fica para `UX-HOJE-08`.

### Próximo

1. `UX-HOJE-03` (header da carga: número herói e delta de uma linha) ou `UX-HOJE-05` (hierarquia de ações do treino).
2. Validar P0-01/P0-02 no aparelho antes de seguir.

## Sessão 2026-11-29 — UI/UX do Hoje: PRD e P0-01 (grid do plano)

**Objetivo:** registrar a auditoria visual da aba Hoje em uma PRD acionável e corrigir o primeiro P0, sem tocar em dados, regras ou copy de prescrição.

### Concluído

- **PRD `docs/PRD_HOJE_UI_UX_2026-11.md`:** 20 achados (`UX-HOJE-01..20`), 6 P0, 9 P1 e 5 P2, com evidência, requisito, aceite, arquivos prováveis, riscos, gates, decisões abertas e o que não fazer. A fonte visual são três capturas locais de 29/11/2026; nenhum dado real foi copiado para o repo.
- **P0-01 — grid do plano da semana:** `PlanWeekCard` passou a usar dia (48 dp) + título (peso 1, 8 dp de folga, ellipsis) + duração (`widthIn(min = 56.dp)`, à direita); status em linha própria, sem empurrar a duração; sublinha/notas/Pular no mesmo bloco. Test tags novas para título e duração.
- **Testes:** `TodayPlanTest > plan rows keep durations aligned regardless of status width` falha antes e passa depois; cobre três linhas com status de larguras diferentes. `TodayPlanTest`, `TodayScreenshotTest` e `verifyRoborazziDebug` verdes.
- **Goldens novos:** `today-plan-adjusted-dark.png` e `today-plan-adjusted-narrow-200-dark.png` (título longo + status de larguras diferentes; a duração permanece intacta e o título ellipsiza); `today-plan-dark`/`light` estáveis.
- **Docs:** `PROGRESS.md` e `ROADMAP.md` atualizados; a PRD marca P0-01 como implementado e mantém os demais abertos.

### Gates

- `TodayPlanTest` + `TodayScreenshotTest` verdes.
- `:app:verifyRoborazziDebug --tests TodayScreenshotTest` verde.
- `spotlessCheck`, `:app:assembleDebug` e `:app:lintDebug` verdes.
- `./gradlew check` falhou por **duas falhas preexistentes, não relacionadas a esta fatia**:
  - `TodayViewModelPersistTest > blocks swapping a session into a race date` — `NoSuchElementException` em `WeeklyPlanGenerator.selectTaperStridesDay`; reproduzido em worktree limpo de `3df8d3d`.
  - `TutorialSystemBackTest` falhou na suíte completa, mas passou isolado (flake de ordem).
- Nenhum dado real no diff; sem dependência nova; sem migração.

### Pendente

- Validar no aparelho com o usuário 0: plano com status em 360 dp e 200%, rolagem e TalkBack.
- O golden de 200% mostrava o pill de status ainda muito grande e “Feito · verificado” em duas linhas; resolvido na sessão P0-02 com `McStatusLabel`.
- O `v1` do header quebra em 200%; fica para `UX-HOJE-08`.

### Próximo

1. `UX-HOJE-02` (pill de zona) — concluído na sessão seguinte; depois `UX-HOJE-03` ou `UX-HOJE-05`.
2. Validar a P0-01 no aparelho antes de acumular mudanças de layout.

## Sessão 2026-11-27 — Gap 7: visão de ciclo e prova (ADR 0072)

**Objetivo:** dar ao usuário com prova em 6/8/12 semanas uma leitura honesta do
caminho até a prova — fases, redução, descarga, volume e marcos — sem criar um
plano multi-semana persistido, uma segunda prescrição ou números futuros
inventados. Nenhuma regra fisiológica, `ruleId`, `evidenceId` ou schema mudou;
`weekly-plan-v12`/`daily-prescription-v9`/`macro-plan-v2` permanecem.

### Concluído

- **Domínio (`CycleOverviewCalculator`, novo `core:domain/cycle`):** projeção
  pura de 6 semanas ou até a prova, fase por semana via `MacroPlanResolver`,
  marcos de preparação específica/redução/prova, direção de volume, limite de
  treinos fortes e descarga. Minutos e dias fortes só vêm do plano atual e da
  prévia persistida; semanas futuras nunca carregam sessão, pace ou duração.
- **Descarga:** `CONFIRMED` quando `R-PLAN-04` está no plano atual/prévia;
  futura apenas como `CONDITIONAL` (simulação local de `MesoCycle` com “se
  completar N semanas de carga”), confiança `LOW` e sem data quando não há
  histórico. A simulação não é persistida nem alimenta adesão/volume/meso/carga.
- **`MacroPlan` aditivo:** `preparationStart` e `horizonWeeks` para o marco de
  início da preparação específica; `inputsHash` e fases existentes intactos.
- **Vocabulário:** `MesoPhaseLabels` centraliza os 5 rótulos canônicos e o
  `WeeklyPlanGenerator` passa a usá-lo; texto idêntico, sem bump.
- **App/Hoje:** `TodayUiState.cycleOverview`/`cycleOverviewError`; cálculo no
  mesmo combine do plano e da prévia, sem escrita; aviso de prova alterada
  depois do plano (fase da semana atual fica “a confirmar” e o “Ajustar”
  existente resolve).
- **Perfil/Prova:** `ProfileUiState.cycleOverview` com o mesmo calculator e o
  mesmo sheet, sem duplicar dados.
- **UI:** resumo no `PlanWeekCard` (“fase · prova em N semanas · Ver caminho”),
  sheet “Caminho até a prova” com marcos, semana atual/prévia/futuras,
  descarga confirmada/condicional, rodapé de intenção e TalkBack; layout em
  coluna/`FlowRow` para 200%, sem hex solto e sem aba nova.
- **Revisão semanal:** bloco “Próxima semana” ganhou o intervalo de datas; a
  prévia de domingo continua sendo a única fonte da linha “Próxima” do caminho.
- **Testes/goldens:** `CycleOverviewCalculatorTest` (17 casos), `CycleDeload`
  coberto no calculator, `FutureWeekIsolationTest` (volume/meso/taper não mudam
  com prévia futura), `MacroPreparationStartTest`, `CycleOverviewFormatTest`,
  `CycleOverviewSheetTest` (loading/empty/failed/ready/TalkBack),
  `CycleOverviewTodayTest`, `RaceEventSectionTest`, `TodayViewModelPersistTest`
  (sem nova versão) e gate de vocabulário do ciclo. Goldens novos
  `cycle-overview-{dark,light}`, `cycle-overview-narrow-200-dark`,
  `cycle-overview-no-race-dark`, `today-cycle-summary-dark`; revisão e briefing
  regravados.
- **Correção de golden preexistente:** `today-briefing-{dark,light}` estavam
  defasados em relação à copy da F4 (`Intensidade`, `ritmo`); regravados para o
  texto canônico atual, sem mudança de código.

### Gates

- Suíte: **3.340 testes** (1433 domain / 1621 app / 245 data / 41 model), 0
  falhas/erros/skip; `:app:testDebugUnitTest --rerun-tasks --no-parallel` verde
  após um flake conhecido (`TodayViewModelPersistTest`, documentado).
- `./gradlew check --no-parallel` verde (detekt, Kover, spotless, lint, parser
  FIT 93,01%); `:core:domain:detekt`/`:app:detekt` verdes.
- `./gradlew :app:verifyRoborazziDebug` verde (goldens do ciclo, revisão e
  briefing); nenhum dado real no diff; sem dependência nova.

### Decisões e observações

- O plano atual continua autoridade; o ciclo é leitura. Não há fase/deload
  persistidos: a fase é re-derivada da prova + semana, e a descarga confirmada
  vem de `R-PLAN-04`.
- “Semana de prova” continua sendo o rótulo canônico de `TAPER` (ADR 0071); a
  direção de volume e o marco “Redução para a prova” evitam ler várias semanas
  como se fossem a prova.
- O Coach não ganhou resposta nova; se um dia citar o ciclo, deve usar o mesmo
  `CycleOverview` como fato fechado.

### Pendente

- Validar no aparelho com o usuário 0: sheet em 360 dp/200%, rolagem, TalkBack,
  prova a 6/8/12 semanas, descarga confirmada/condicional e prova alterada.
- Avaliar um link “Ver caminho” na revisão de Tendências (hoje só o intervalo
  de datas) e a citação do ciclo no Coach, ambos com o mesmo calculator.
- P1-12 (4 semanas de uso real) e a validação dos goldens no CI continuam
  critérios separados.

### Próximo

1. Validar o sheet no aparelho e ajustar apenas copy/layout se necessário.
2. Retomar F7–F9 do ADR 0071 (UI restante e fechamento do gate).
3. P1-12 após a validação.

## Sessão 2026-11-27 — Ciclo 5, F9: fechar o gate (sem baseline)

**Objetivo:** remover o baseline de jargão e deixar o gate sem baseline
conforme a linha F9 da auditoria (`docs/AUDITORIA_UX_WRITING_2026-11.md`).
Nenhuma mudança de copy, regra fisiológica, limiar, volume, alvo, critério
de qualidade, `ruleId`/`evidenceId` ou schema (Room v23 intacto; sem
`engineVersion`).

### Concluído

- **Decisão (manter trava vazia vs. remover):** removidos os dois
  `content-vocabulary-baseline.txt` (já zerados desde F7/F8, só cabeçalhos)
  + `VocabularyGate`/`UiVocabularyGate` simplificados para falhar em qualquer
  violação, sem `loadBaseline`/`checkNotNull`. Mesma assinatura
  `assertClean(texts, scopePrefix)` — só a mensagem usa o escopo.
- **Goldens (`fixtures/golden/**`):** `forbiddenVocabulary` continua
  espelhando `ForbiddenVocabulary.DISPLAYS` nos 5 goldens de plano
  (`per-horizon`, `per-opportunity`, `per-quality`, `plan-upgrade`, `vol-02`,
  29 termos); drift check em `GoldenVocabulary.kt` intacto — nenhum ajuste.
- **Testes de string literal:** já atualizados nas fatias donas; só
  conferidos aqui — `CalibrationScreenTest`, `LevelGraduationCardTest`,
  `WeeklyReviewFormatTest` e snapshots do Hoje/briefing passam sem reescrever
  copy.
- **F1–F8 confirmadas:** auditoria sem `pendente` fora de F9 (só a legenda
  cita o fluxo `pendente → corrigido → verificado`).

### Gates

- `:core:domain:test` + `:app:testDebugUnitTest --tests "*content*"` verdes;
  `spotlessApply` sem diff extra; `check` + `verifyRoborazziDebug` verdes;
  nenhum dado real no diff; sem dependência nova.

### Por que nenhum bump (ADR 0071 §2.7)

- F9 é só mecânica de gate + verificação; nenhum `rationale`/`title`/
  `decisionDetail` persistido muda.

### Pendente

- Nada do Ciclo 5 — F9 encerra o ciclo. **Nota de coordenação:** sem commit
  e sem push nesta sessão (outro agente ativo no repo; dev está 1 commit à
  frente de `origin/dev` desde F8).

## Sessão 2026-11-27 — Ciclo 5, F8: bugs literais e muros de texto

**Objetivo:** corrigir literais quebrados e muros de texto conforme as linhas F8
da auditoria (`docs/AUDITORIA_UX_WRITING_2026-11.md`). Nenhuma regra
fisiológica, limiar, volume, alvo, critério de qualidade ou `ruleId`/`evidenceId`
muda; schema Room v23 intacto; sem texto persistido novo (labels e mensagens
transitórias, sem `engineVersion`).

### Concluído

- **Lixeira (`DataManagementScreen` + ViewModel, sem bump):** `Expira em N
  dia(s).` → plural real (`1 dia`/`N dias`); resumo de exclusão do ViewModel
  com o mesmo bug (`1 corrida(s)…`) → plural real (`1 corrida, 0 check-ins, 0
  dias…, 0 planos`) — mesmo conceito, mesma fatia; `o blob comprimido…` →
  `os dados brutos de cada corrida…`; parágrafo de exclusão de 47 para ~27
  palavras + `O Health Connect não é alterado.` em linha separada; `sem
  analytics` → `sem rastreamento de uso`.
- **Hooper com rótulo (`TodayViewModel` + `CheckInScreen`, sem bump):** valor
  `12/20` → `Recuperação 12/20` no sinal do Hoje (dica `menor é melhor`
  mantida — o par valor+dica cobre as duas sugestões da auditoria sem
  duplicar) e no histórico do check-in, onde o caption virou `menor é melhor`
  (antes `Recuperação`, que duplicaria o valor).
- **Saúde vazia (`HealthMetricsContent`, sem bump):** vazio em 2 blocos
  (ação + consequência em 2 frases).
- **Check-in (`CheckInScreen`, sem bump):** `Dor N` → `Dor muscular N`
  (igual ao título do formulário).
- **CSV (`DailyMetricsCsvParser`, sem bump — texto de erro transitório):**
  `it.message ?: "Valores inválidos."` → sempre `"Valores inválidos."` (o
  passthrough vazava inglês do `require`/`NumberFormatException`); `Data
  inválida.` já era pt-BR. Testes do parser só checam linhas — verdes.
- **Testes/goldens:** `DataManagementViewModelTest` (plural),
  `TodayViewModelTest` (`Recuperação 7/20`), `CheckInScreenTest` (caption
  `menor é melhor` ×2); 2 PNGs regravados (`data-management-dark/light`) e
  `verifyRoborazziDebug` verde.
- **Intactos (fora da fatia):** `quality-restored-note` (`a qualidade foi
  liberada`, sem linha na auditoria), `Referência do motor`/`O motor decide
  o treino` ([OK]), `ActivityMetricUi(spm)` do detalhe (outro componente).

### Gates

- `:core:domain:test` + `:app:testDebugUnitTest` verdes; `check` +
  `spotlessCheck` + `verifyRoborazziDebug` verdes; nenhum dado real no diff;
  sem dependência nova.

### Por que nenhum bump (ADR 0071 §2.7)

- Todas as strings F8 são labels/mensagens de leitura ou erros transitórios;
  nenhum `rationale`/`title`/`decisionDetail` persistido muda.

### Pendente (F9, fora desta fatia)

- F9 fechar o gate: baselines já zerados (só restam os cabeçalhos); remover os
  arquivos de baseline + o gate ou mantê-los vazios como trava, com `check`
  verde e a lista negra cheia ativa. **Nota de coordenação:** commit local
  desta sessão feito sem push (outro agente ativo no repo).

## Sessão 2026-11-27 — Ciclo 5, F7: Tendências, Perfil, Previsão, Atividades, Level

**Objetivo:** corrigir o restante das telas conforme as linhas F7 da auditoria
(`docs/AUDITORIA_UX_WRITING_2026-11.md`): jargão (`CTL`, `Monotonia`, `pace` em
prosa, `Riegel`, `splits`, `spm`, `tiles`, `Mapzen`, `BUILD`), “vermelho”,
concordância (`Volume:`, `Boa!`, `rebaixada`, `planejada`) e muros de texto.
`[OK]` mantidos (seção “Como ler a carga”, check-in, calibração, Health
Connect, zonas/comparação, onboarding/tutorial já certos, revisão da semana).
Nenhuma regra fisiológica, limiar, volume, alvo, critério de qualidade ou
`ruleId`/`evidenceId` muda; schema Room v23 intacto; sem texto persistido novo
(labels de leitura, sem `engineVersion`).

### Concluído

- **Level (`LevelGraduationViewModel` + `LevelGraduationCard`, sem bump):**
  `CTL estável…` → `Carga das últimas 4 semanas estável ou subindo`;
  `Monotonia…` → `Variedade acima de 2,0 nas últimas 4 semanas` (texto literal
  da auditoria F7); `fora do vermelho` → `não está baixa`; `…com evidência` →
  `…confirmados por uma corrida`; `Prova recente com evidência` → `Prova
  recente confirmada por uma corrida`; `Calibração de limiar válida` →
  `Calibração recente válida`. Card: “Por quê?” agora mostra só títulos
  legíveis; IDs (`R-/EV-`) foram para `Ver fontes e detalhes técnicos`
  colapsado (novo toggle, 48 dp). `Longão…` mantido.
- **Previsão (`RacePredictionBlock` + `RaceEventCard`, sem bump):** `O pace do
  plano…` → `O ritmo do plano…`; `checagem de Riegel` → `sua forma recente,
  não só a meta`; `meta alinhada` → `meta dentro da sua previsão atual`;
  `Sem origem de calibração confiável.` → `Sem calibração recente.`;
  `…em pace, faixa ou previsão` → `…em ritmo, faixa ou previsão`;
  `(0–59)…(0–59)` → `minutos e segundos (0 a 59)` no erro de horas.
- **Hoje (`TodayScreen` + `TodayExplanation`, sem bump):** `ZONA` + `esforço` →
  `INTENSIDADE` + `Fácil` (texto literal da auditoria); pill `Aumento N× vs.
  4 sem` → `Aumento N× · últimos 7 d vs. 4 semanas`; hints `42d`/`7d`/`base −
  fadiga` → `42 dias`/`7 dias`/`recuperação (base − fadiga)`; check-in feito
  `Sono, dor e energia registrados.` → `Sono, fadiga, dor e estresse
  registrados.` (idem no `15 s para…` vizinho, mesmo conceito); muros
  reduzidos (`todayDoneNote` MANUAL e `plan-manual-note`, mantido o substring
  `sem vincular uma corrida` do teste); `Esforço percebido (RPE)` →
  `Esforço percebido (1 a 10)`; vazio sem valor neutro (`…a prontidão não foi
  medida`); FC de repouso sem sinal duplo (`${abs(delta)}… acima/abaixo da
  sua média`); nota de confiança LOW/MEDIUM em dois parágrafos (`\n\n`).
  `quality-restored-note` (`a qualidade foi liberada`) não está na auditoria
  nem no gate — intacto.
- **Tendências + revisão (`TrendsScreen` + `WeeklyReviewFormat`, sem bump,
  cobre a baseline F7):** `com evidência` → `confirmadas por corrida`
  (content-desc, linha e `adherenceDetail` compartilhado); `não liberam
  progressão` → `não contam para aumentar o volume`; `Qualidade: N
  planejada(s)… rebaixada(s)` → `Treino forte: N planejado(s)… ajustado(s)
  para fácil` (mantido `mantida(s)`).
- **Perfil/atividades/detalhe (`ProfileScreen`, `ProfileLabels`,
  `ActivitiesScreen`, `ActivityDetailScreen`, sem bump):** `Dados usados para
  individualizar…` → `Esses dados ajustam…`; `Meta`/`Data`/`Tempo alvo` →
  `Meta de tempo`/`Data da prova`/`Tempo que você quer completar`; `coach usa`
  → `Coach usa`; `tour` → `tutorial`; `$duration/semana` → `$duration por
  semana`; dica `splits` → `trechos por km`; header `ATIVIDADES` + `Suas
  corridas` → `Corridas`/`Corridas` (aba já era `Corridas`); `Cadência $it
  spm` → `passos/min`; mapa `tiles do OpenStreetMap via OpenFreeMap` → `fonte
  pública de mapas` (mantida a 2ª frase sobre coordenadas).
- **Story/onboarding/tutorial/strings (sem bump):** relevo `via Mapzen ·` →
  `Relevo do terreno: é baixado na primeira vez.`; onboarding `fase BUILD` →
  `fase de construção`; `entre 1 e 1.440.` → `entre 1 e 1.440 (24 h).`;
  `O CICLO` → `SEU DIA A DIA`; `Importa FIT…` → `Você importa FIT…`
  (`strings.xml`, onde o texto mora); health body com siglas por extenso
  (`variabilidade cardíaca (HRV)`, `oxigenação (SpO₂)`).
- **Testes:** 40+ asserts atualizados na mesma fatia (`WeeklyReviewFormatTest`,
  `TrendsScreenTest`, `LevelGraduationCardTest` com o novo toggle de fontes,
  `RaceEventSectionTest`, `TodayPlanTest`, `TodayExplanationLoadTest`,
  `ProfileLabelsTest`, `StoryStudioContentTest`, `OnboardingScreenTest`).
  `LevelGraduationViewModelTest`/`ProfileTest` usam a copy antiga do domínio
  como fixture arbitrária — intactos. `CoachSessionReference.TITLE`
  (`Referência do motor`, domínio) e `O motor decide o treino` (sheet [OK])
  não estão na auditoria — intactos.
- **Goldens:** 21 PNGs regravados (`recordRoborazziDebug`: activities,
  onboarding ×2, profile ×6, briefing ×2, today ×3, weekly-review ×3, tutorial
  ×4) e `verifyRoborazziDebug` verde. Baseline da UI: 7 linhas F7 removidas no
  mesmo commit (só encolhe). Restam 0 no domínio + 0 na UI.
- **Desvios documentados:** (1) `MeuCoachApp.kt:71` já era `Corridas` — sem
  edição. (2) `TodayScreen` “15 s…” e `adherenceDetail` não citados com
  arquivo:linha, mas mesmo conceito da fatia — corrigidos junto. (3) F7 pede
  `Variedade acima de 2,0` no ViewModel (≠ `abaixo` do domínio F5) — aplicado
  literal; semântica do rótulo segue a auditoria.

### Gates

- `:app:testDebugUnitTest` inteiro verde; 5 falhas intermediárias eram asserts
  da copy antiga na mesma fatia (prontidão maiúscula ×2, cheer `Rodagem`,
  `availabilityLabel`, `adherenceDetail`) — atualizadas.
- `./gradlew spotlessApply` (1 estouro de 120 col. quebrado) + `check` +
  `spotlessCheck` + `verifyRoborazziDebug` verdes; nenhum dado real no diff;
  sem dependência nova.

### Por que nenhum bump (ADR 0071 §2.7)

- Todas as strings F7 são labels resolvidos na leitura; nenhum
  `rationale`/`title`/`decisionDetail` persistido muda — texto novo sem versão
  nova (precedentes F4/F6).

### Pendente (F8–F9, fora desta fatia)

- F8 bugs literais e muros de texto → F9 fechar o gate (remover baselines). A
  auditoria marca F8/F9 como pendentes; F1–F7 estão `corrigido`.

## Sessão 2026-11-27 — Ciclo 5, F6: UI do Coach (voz e rótulos)

**Objetivo:** corrigir voz e rótulos do Coach conforme as linhas F6 da auditoria
(`docs/AUDITORIA_UX_WRITING_2026-11.md`): nome interno “motor” em tela, frase sem
sujeito e saudações duplicadas. **A gíria fica** (decisão do usuário 0): só o
defeito sai. Nenhuma regra fisiológica, limiar, volume, alvo, critério de
qualidade ou `ruleId`/`evidenceId` muda; schema Room v23 intacto; sem texto
persistido novo (labels de leitura, sem `engineVersion`).

### Concluído

- **Fallback (`CoachFallbackLabels`):** `só o motor prescreve` → `ritmo é o app
  que prescreve` (pace e FC, `freeAnswer` e `reason`, dando sujeito à frase);
  `direto do motor` / `só com o que tá no motor` / `não conferi no motor` →
  `… do/no app`. Gíria (`Me enrolei`, `tá`, `aqui embaixo`) intacta.
- **Abertura (`CoachOpeningLabels` + `CoachScreen`):** saudação única `Oi! Bora
  ver o que importa?` nos 3 ramos do `opening` e no `else` da tela (antes:
  `$hello Bora…` × `Oi, bora…`).
- **Comando e resumo:** `motor no comando` → `tudo certo` (`CoachScreen`);
  `Mostrando o resumo do motor.` → `Mostrando o resumo do seu plano.`
  (`CoachViewModel`, 2 ramos de fallback); `continuam vindo do motor` →
  `continuam vindo do app` (`CoachHistoryCard`); `Consultando o motor…` →
  `Consultando seu plano…` (`CoachNextCard`).
- **Aplauso e volume:** `Boa! ${done.title} feito.` → `Boa! Treino concluído.`
  (`CoachDoneLabels`, sem citar título — concordância sempre certa);
  `Volume: 2h planejados · …` → `Volume: 120 min planejados · 90 min feitos
  (75%)` com minutos crus (`CoachReviewCard`; linha some só quando algum lado
  é nulo, em vez de imprimir “— planejados”). `Referência do motor`
  (`CoachSessionReference.TITLE`, domínio) e `O motor decide o treino`
  (`CoachHowItWorksSheet`) são `[OK]` da auditoria — intactos.
- **Próximo (`CoachNextLabels`):** `A qualidade volta…` / `…qualidade voltar` →
  `O treino forte volta…` / `…treino forte voltar` (8 `unlockCopy`, cobrindo
  `actionLine` junto); `quando a base de carga fechar a calibração` → `quando
  você tiver mais semanas com carga registrada`; `Fácil conservador.` → `Leve
  conservador.`; `Prontidão $level` passa a `readinessLabelLowercase`
  (`Prontidão alta · 82/100 — sono curto`).
- **Evolução (`CoachProgressLabels`):** `Sem VDOT recente — correndo por RPE.`
  → `Sem índice de aptidão recente — você corre pelo esforço percebido.`;
  `VDOT $value (…)` → `Índice de aptidão $value (…)`; `(alvo ~80%)` → `. O
  ideal é 80%.`; `sem dia / N dias em vermelho` → `nenhum dia / N dias com
  prontidão baixa`.
- **Testes:** `ContentVocabularyUiTest` (pass-through `direto do app`),
  `CoachProgressLabelsTest` (índice de aptidão), `CoachNextLabelsTest`
  (`Prontidão alta/moderada/baixa` minúsculas), `CoachDoneLabelsTest`
  (`Boa! Treino concluído.`), `CoachScreenTest` (`Volume: 120 min…`,
  `tudo certo`, fallback `do app`, `52%… O ideal é 80%`, índice de aptidão),
  nomes de teste sem “motor”. Sem screenshot do Coach no repo — nada a
  regravar.
- **Baseline:** 32 linhas F6 removidas no mesmo commit (só encolhe). Restam 7
  na UI, todas F7 (`RacePredictionBlock` + `WeeklyReviewFormat`); domínio zerado.

### Gates

- `:app:testDebugUnitTest` (coach + content, `--rerun-tasks`) verde; 4 falhas
  intermediárias eram asserts da copy antiga na mesma fatia (prontidão
  maiúscula, cheer com título) — atualizadas.
- `./gradlew spotlessApply` (1 estouro de 120 col. quebrado) + `./gradlew check`
  verdes (detekt, Kover, `spotlessCheck`, lint, Roborazzi); nenhum dado real no
  diff; sem dependência nova.

### Por que nenhum bump (ADR 0071 §2.7)

- Labels do Coach são resolvidos na leitura a partir da prescrição/plano
  persistidos; nenhum `rationale`/`title`/`decisionDetail` novo é gravado —
  texto novo sem versão nova (precedente F4: label `Intensidade`).

### Pendente (F7–F9, fora desta fatia)

- F7 Tendências/Perfil/Previsão/Atividades/Level → F8 bugs literais → F9 fechar
  o gate (remover baseline da UI). Cada linha do baseline aponta a fatia que a
  remove.

## Sessão 2026-11-27 — Ciclo 5, F5: prova, level e story

**Objetivo:** corrigir nota do `RACE_PACE` (`RacePace`), razões do
`LevelGraduationEngine`, sugestão do `InitialExperienceSuggester`, veredito do
`StoryVerdictCalculator` e recomendação do `CalibrationCalculator` conforme as
linhas F5 da auditoria (`docs/AUDITORIA_UX_WRITING_2026-11.md`), sem mudar
nenhuma regra fisiológica, limiar, volume, alvo, critério de qualidade ou
`ruleId`/`evidenceId`; schema Room v23 intacto. `Longão`, `Pace de prova` e
trechos `[OK]` mantidos; `WeeklyPlanGenerator` (F2), `QualityGate`/
`ExplanationCatalog` (F3), `SessionLibrary`/`SessionBriefingEngine`/
`WorkoutStructure`/`WorkoutRecommender` (F4) e UI (F6–F8) intactos.

### Concluído

- **Prova (`RacePace`, coberto pelo `weekly-plan-v12`):** `O pace do PEAK usa a
  previsão atual de …` → `O ritmo do treino forte usa a sua previsão atual
  de …`; fallback `o PEAK usa o esforço …; o app não prescreve um pace não
  demonstrado` → `o treino forte vai pelo esforço …, sem inventar ritmo`;
  `sem VDOT calibrado` → `sem índice de aptidão calibrado`. `ambiciosa`/
  `referência` e `Recalibre com prova, teste de 30 min ou esforço sustentado`
  mantidos.
- **Level (`LevelGraduationEngine`, sem bump — ver abaixo):** `CTL estável ou
  crescente … com carga objetiva` → `Carga das últimas 4 semanas estável ou
  subindo, com dados de FC ou ritmo` (razão e fragmento `missing`);
  `Monotonia média …` → `Variedade média … (dias com esforço muito parecido)`
  (idem); `Calibração válida: Tier A de …` → `Calibração por prova recente
  de …`; `Tier B confirmada` → `Calibração por treinos recentes` (idem no
  fragmento `calibração por prova recente ou por treinos recentes`); `prova ou
  TT recente … ou TT de 30 min válido` → `prova ou teste de 30 min recente
  (até N dias)`; `... concluídos com evidência forte` →
  `... confirmados por uma corrida` (idem no fragmento de consistência).
  `Longão real de pelo menos 60/90 minutos concluído` mantido.
- **Sugestão inicial (`InitialExperienceSuggester`, sem bump):** `Com prova ou
  estimativa recente com VDOT, considere Intermediário para liberar …` →
  `Com prova ou estimativa recente, você já pode para intermediário e ganhar
  1 treino forte curto por semana.` (texto da auditoria, sem sigla).
- **Story (`StoryVerdictCalculator`, sem versão própria — ver abaixo):** fim
  do julgamento: `Forte demais hoje` → `Ritmo acima do planejado` (EASY/REST),
  `Longão forte demais` → `Longão mais forte que o planejado`, `Qualidade
  acima do alvo` → `Treino forte acima do alvo`; `Leve demais hoje` →
  `Ritmo abaixo do planejado`, `Longão leve demais` → `Longão mais leve que o
  planejado`, `Qualidade abaixo do alvo` → `Treino forte abaixo do alvo`;
  concordância: `Rodagem bem feita` → `Corrida leve bem feita`,
  `Qualidade completa` → `Treino forte completo`; próximos passos:
  `qualidade de X min` → `treino forte de X min` (idem sem duração),
  `X min leve` → `corrida leve de X min`. Texto morto inalcançável pelo
  `calculate` (`QUALITY` forte demais, `LONG` leve demais, `REST`) corrigido
  na mesma passada. `Longão bem feito`, `longão de X min`, `Corrida feita` e
  `Cada corrida conta.` mantidos.
- **Calibração (`CalibrationCalculator`, sem bump):** `... e seu ritmo de
  limiar.` → `... e o ritmo que você segura nesse esforço.` (linha F5 da
  auditoria; `limiar` isolado nunca foi termo do gate).
- **Testes:** `RacePaceTest`/`RacePaceIntegrationTest` (`sem inventar ritmo`),
  `StoryVerdictCalculatorTest` (`Corrida leve bem feita`, `Ritmo acima/abaixo
  do planejado`, `Treino forte completo/abaixo do alvo`, `corrida leve/treino
  forte de X min`), `WeeklyPlanGeneratorTest` (versão `v12`),
  `InitialExperienceSuggesterTest` (`intermediário`). `LevelGraduationEngineTest`
  só checa códigos `missing`, sem copy — verde sem alteração.
- **Baseline:** 29 linhas removidas no mesmo commit (só encolhe): 17 do
  `RacePace` + 5 do `StoryVerdict` (fatia F5) + 7 residuais de
  `session.rationale` vindas da nota do `RacePace` (`per-horizon` 4 +
  `per-quality` 3, baselinadas como F2). Restam 0 no domínio + 39 na UI.

### Gates

- `./gradlew :core:domain:test --rerun-tasks` verde (incluindo goldens de plano
  e gate de vocabulário, sem violações novas nem obsoletas).
- `./gradlew spotlessApply` (2 estouros de 120 col. quebrados) + `./gradlew check`
  verdes (detekt, Kover, `spotlessCheck`, lint, parser FIT 93,01%); nenhum dado
  real no diff; sem dependência nova.

### Por que só o `weekly-plan` bumpou (ADR 0071 §2.7)

- A nota do `RacePace` entra no `session.rationale` do plano semanal
  (`WeeklyPlanGenerator.qualityRationale` via `extraNote`) — texto novo no
  plano persistido exige `weekly-plan-v11` → `v12`. O histórico mantém o texto
  antigo, sem migração.
- `StoryVerdict` não tem versão própria nem persiste em Room (veredito do
  story/export) — texto novo sem bump.
- `LevelGraduationEngine.ENGINE_VERSION` (`level-graduation-v1`) mantido: só
  rótulo mudou, sem alterar decisão; o `inputsHash` canônico inclui a versão,
  então bumpar invalidaria supressões (`decline`) sem motivo. Razões são
  transitórias no card, não dado persistido.
- `InitialExperienceSuggester` (hint transitório) e recomendação do
  `CalibrationCalculator` (tela de calibração) não têm versão persistida —
  nenhum bump por essas partes.

### Pendente (F6–F9, fora desta fatia)

- F6 Coach → F7 demais telas → F8 bugs literais → F9 fechar o gate (remover
  baseline da UI). Cada linha do baseline aponta a fatia que a remove.

## Sessão 2026-11-27 — Ciclo 5, F4: títulos, blurbs, briefing e estrutura

**Objetivo:** corrigir títulos/blurbs do `SessionLibrary`, briefing do
`SessionBriefingEngine` (+ zona no briefing), `WorkoutStructure` e texto do
`WorkoutRecommender` conforme as linhas F4 da auditoria
(`docs/AUDITORIA_UX_WRITING_2026-11.md`), sem mudar nenhuma regra fisiológica,
limiar, volume, alvo, critério de qualidade ou `ruleId`/`evidenceId`; schema
Room v23 intacto. `Longão`, `dose pequena`, `Pace de prova`, `Rodagem` e demais
títulos aprovados mantidos (decisões 21/11/2026 e 27/11/2026); `WeeklyPlanGenerator`
(F2), `QualityGate`/`ExplanationCatalog` (F3), `RacePace`,
`LevelGraduationEngine`, `StoryVerdict` e UI do Coach/Tendências (F5–F7) intactos.

### Concluído

- **Motor (`SessionLibrary`, `weekly-plan-v10` → `v11`):** 6 blurbs na sugestão
  da auditoria (`pace` em prosa → `ritmo`, `fácil` como sessão → `corrida leve`,
  `bloco` → `etapa`, `especificidade` → `estilo dos 5 km`); títulos aprovados
  (`Rodagem`, `Pace de prova`, `Longão`, etc.) inalterados. `Fartlek`,
  `Pace de prova` (×4 distâncias, agora sem variável de distância no blurb),
  `Intervalado` curto, `Acelerações curtas`, `Rodagem com estímulos` e
  `Fartlek leve` no texto novo.
- **Briefing (`SessionBriefingEngine`, `session-briefing-v1` → `v2`):**
  `Use o pace do bloco: fique entre …` → `Siga o ritmo da etapa: entre …`
  (remove `pace` e `bloco`); `; o pace é referência …` → `; o ritmo é só
  referência …`. `steps()` do `racePaceSteps` limpo via `WorkoutStructure`
  (abaixo), sem linha própria.
- **Estrutura (`WorkoutStructure`, sem bump próprio — o `steps()` entra no
  rationale do plano, coberto pelo `weekly-plan-v11`):** `pace atual de 5K/10K/
  meia maratona/maratona` → `ritmo atual de 5 km/10 km/meia maratona/maratona`
  (códigos `GOAL_*`/`T`/`I`/`RPE` preservados; só a tradução do `steps()` muda).
  Verificado: nenhum caminho de UI renderiza `T`/`I`/`RPE 7`/`RPE 8` cru —
  só `steps()` traduz, via `targetPhrase`.
- **Zona no briefing (`PrescriptionTargets` + `DailyPrescriptionEngine.noPlan`
  + `SessionBriefingSheet`, `daily-prescription-v8` → `v9`):** label `Zona` →
  `Intensidade`; `Z2` → `Fácil (Z2)` (exceção aprovada da lista negra),
  `Z3–Z4` → `Moderado a forte (Z3–Z4)`, `Z5` → `Forte (Z5)`. Desvio documentado:
  a auditoria sugere `Forte (Z4–Z5)`, mas o código atual só conhece `Z5` como
  teto de intervalado; trocar o código para `Z4–Z5` seria mudança fisiológica
  (proibida) — preservado o código, adicionado só o prefixo em fala de corredor.
  `primaryNote` do briefing: `pace` → `ritmo` nos 3 ramos (`FC e esforço`,
  `ritmo do bloco`, `esforço percebido`).
- **Dia (`WorkoutRecommender`, coberto pelo `daily-prescription-v9`):**
  `… confirmar a qualidade de hoje.` → `… confirmar o treino forte de hoje.`.
- **Fixture (`plan-upgrade/input.json`, regenerado):** `Fácil de segunda/terça/
  hoje/sexta` → `Rodagem de segunda/terça/hoje/sexta` (achado do gate F1);
  `Corrida mais longa` mantida (título aprovado); `Fartlek leve` inalterado.
- **Testes:** `TargetPrecedenceTest` (zona + `Siga o ritmo da etapa`/`o ritmo é
  só referência`), `WeeklyPlanGeneratorTest` (zona + versão `v11`),
  `DailyPrescriptionEngineTest` (versão `v9`), `GetTodayPrescriptionTest`
  (versão `v9`), `TodayBriefingTest` (`ritmo do bloco`/`o ritmo é referência`),
  `BeginnerStridesTest` (`Acelerações curtas no fim da corrida leve`).
- **Baseline:** 18 linhas F4 removidas no mesmo commit (só encolhe): 7 do
  `SessionBriefingEngine` (inclui `racePaceSteps` via `targetPhrase`), 7 do
  `SessionLibrary` e 1 do `WorkoutRecommender` + 3 do `plan-upgrade`. Restam
  29 no domínio + 39 na UI.

### Gates

- `./gradlew :core:domain:test` verde (incluindo goldens de plano e gate de
  vocabulário, sem violações novas nem obsoletas).
- `./gradlew spotlessApply` + `./gradlew check` verdes (detekt, Kover,
  `spotlessCheck`, lint); nenhum dado real no diff; sem dependência nova.

### Por que dois bumps + um de briefing (ADR 0071 §2.7)

- `SessionLibrary` (blurb → `PlannedSession.rationale`) + `WorkoutStructure`
  (`steps()` → rationale do plano via `describeStructure`) + `zone`
  (`PlannedSession.targets.zone`) mudam o plano persistido → `weekly-plan-v11`.
  O histórico mantém o texto antigo, sem migração.
- `WorkoutRecommender` (→ `DailyPrescription.rationale`) + `zone`
  (`DailyPrescription.targets.zone`, inclui o `noPlan` com `Fácil (Z2)`) mudam a
  prescrição persistida → `daily-prescription-v9`.
- `howToRun` do briefing não é persistido (`SessionBriefing` deriva da
  prescrição na leitura), mas é texto exibido do motor — versão própria
  `session-briefing-v1` → `v2` para distinguir o template novo do antigo.
- Label `Zona` → `Intensidade` no `SessionBriefingSheet` é só UI (sem decisão):
  nenhum bump por essa parte — o alvo (`pace`/`FC`/`zone`) não mudou.

### Pendente (F5–F9, fora desta fatia)

- F5 prova/level/story (`RacePace`, `LevelGraduationEngine`,
  `StoryVerdictCalculator`, inclui as 7 linhas F2 restantes de
  `session.rationale` vindas da nota do `RacePace`) → F6 Coach → F7 demais telas
  → F8 bugs literais → F9 fechar o gate. Cada linha do baseline aponta a fatia
  que a remove.

## Sessão 2026-11-27 — Ciclo 5, F3: gate de qualidade e catálogo de regras

**Objetivo:** corrigir `detail`/`unlockHint` do `QualityGate` e títulos de
regra/evidência do `ExplanationCatalog` conforme as linhas F3 da auditoria
(`docs/AUDITORIA_UX_WRITING_2026-11.md`), sem mudar nenhuma regra fisiológica,
limiar, volume, alvo, critério de qualidade ou `ruleId`/`evidenceId`; schema
Room v23 intacto. `Longão`, `dose pequena` e títulos de sessão mantidos
(decisões 21/11/2026 e 27/11/2026); `WeeklyPlanGenerator` (F2 pronta),
`SessionLibrary`, `SessionBriefingEngine`, `WorkoutStructure`, `RacePace`,
`StoryVerdict` e UI ficam para F4–F7.

### Concluído

- **Motor (`QualityGate`, `daily-prescription-v7` → `v8`):** `ACWR …` →
  carga dos últimos 7 dias com `×` e faixa; `strain` → carga desta semana
  mais que o dobro da base; `monotonia … ≥ …` → semana muito repetitiva
  (variedade …) e `monotonia sem dados` → variedade sem dados para avaliar;
  `rampa de entrada … com VDOT, 1 qualidade curta` → primeira semana depois
  da prova com 1 treino forte curto, sem aumentar o volume; `prontidão
  vermelha/moderada (score N)` → `prontidão baixa/moderada (N/100)` (rótulo
  do `ReadinessLevel`, sem "vermelha"); `nível iniciante: … graduação` → `…
  vem depois de você subir de nível`; `check-in subjetivo …` → `você ainda
  não respondeu o check-in de hoje`; `semana de prova: sem qualidade
  principal` → `… sem o treino forte principal`; `… apenas a dose pequena
  estrutural` → `… só a dose pequena de sempre`; `carga objetiva
  insuficiente: N de 28 dias` → `faltam dados de carga: N de 28 dias com FC
  ou ritmo`. `unlockHint` do ACWR sem a sigla. Demais `unlockHint` (15 em 2ª
  pessoa, verbo de ação) mantidos conforme a linha [OK] da auditoria.
- **Catálogo (`ExplanationCatalog`, sem bump — ver abaixo):** 14 títulos de
  regra na sugestão da auditoria (`VDOT`/`LTHR` → índice de aptidão/FC no
  limite; `Riegel` → forma recente; `PEAK`/`qualidade` → estímulo/etapa do
  treino; `Longão … piso 45/60` → faixa 45 a 60 min mirando 25–30%; `guardrails
  verdes` → travas liberadas; `qualidade` → treino forte; `rampa de entrada`
  → entrada com 1 treino forte curto) + 2 títulos de evidência com sigla
  (`(sRPE)` removido; `Limitações do ACWR` → `Limites da carga recente`),
  ambos baselinados como F3 e agrupados na linha [OK] da auditoria.
  `Tier A/B` verificado ausente nos dois arquivos (nada a corrigir).
- **Goldens do dia:** `sleep-nights` e `readiness-checkin` regravados para o
  texto novo (`prontidão moderada (N/100)`, check-in em 2ª pessoa).
- **Testes:** `QualityGateTest` (baixa/FC ou ritmo/dobro),
  `DailyPrescriptionEngineTest` (carga dos últimos 7 dias, `decisionDetail`
  novo, versão `v8`), goldens do dia e `GetTodayPrescriptionTest`
  (versão `v8` + `muito repetitiva`).
- **Baseline:** 19 linhas F3 removidas no mesmo commit (só encolhe):
  11 do `ExplanationCatalog` (9 de regra + 2 de evidência) e 8 do
  `QualityGate` (inclui `coldStart` com 2 termos na mesma string). Restam
  47 no domínio + 39 na UI.

### Gates

- `./gradlew :core:domain:test` verde (incluindo goldens do dia e gate de
  vocabulário, sem violações novas nem obsoletas).
- `./gradlew spotlessApply` + `./gradlew check` verdes (detekt, Kover,
  `spotlessCheck`, lint); nenhum dado real no diff; sem dependência nova.

### Por que só o `daily-prescription` bumpou (ADR 0071 §2.7)

- `detail`/`unlockHint` do `QualityGate` são persistidos (`decisionDetail`/
  `unlockHint` em `daily_prescriptions`) — texto novo exige `engineVersion`
  novo (`daily-prescription-v8`); o histórico mantém o texto antigo, sem
  migração.
- Títulos do `ExplanationCatalog` **não** são persistidos (só `ruleId`/
  `evidenceId` vão para o banco; o título é resolvido na leitura) — mudar o
  rótulo não muda a decisão nem o dado guardado, então nenhum bump por essa
  parte.

### Pendente (F4–F9, fora desta fatia)

- F4 títulos/briefing (`SessionLibrary`, `SessionBriefingEngine`,
  `WorkoutStructure`, inclui `Rampa de entrada` residual no
  `DailyPrescriptionEngine.keptQuality`, fora do escopo desta fatia e não
  coberto pelo gate) → F5 prova/level/story → F6 Coach → F7 demais telas →
  F8 bugs literais → F9 fechar o gate. Cada linha do baseline aponta a fatia
  que a remove.

## Sessão 2026-11-27 — Ciclo 5, F2: rationale do plano semanal

**Objetivo:** corrigir o rationale do `WeeklyPlanGenerator` conforme as linhas
F2 da auditoria (`docs/AUDITORIA_UX_WRITING_2026-11.md`), sem mudar nenhuma
regra fisiológica, limiar, volume, alvo, critério de qualidade ou `ruleId`/
`evidenceId`; schema Room v23 intacto. `Longão` e títulos de sessão mantidos
(decisão 21/11/2026); `QualityGate`, `ExplanationCatalog`, `SessionLibrary`,
`RacePace`, `StoryVerdict` e UI ficam para F3–F7.

### Concluído

- **Motor (`WeeklyPlanGenerator`, `weekly-plan-v9` → `v10`):** mapper
  explícito de `MesoPhase` (`Base`/`Construção`/`Pico`/`Semana de prova`/
  `Recuperação`), nunca interpolando o enum; `Fase X` → `Etapa: <rótulo>`;
  `Bloco N` → `Etapa N de M para a prova`; `mesociclo` → sequência padrão;
  `Taper:`/`taper`/`janela do taper` → `Semana de prova`/`semana da prova`;
  `Qualidade movida/planejada` → `O treino forte foi/planejado`;
  `micro-dose` → `dose pequena` (incluindo `planDecision`);
  `não inflamos` → `o app não estica`; `ACWR …` → carga dos últimos 7 dias
  fora da faixa segura; `monotonia` → variedade/esforço parecido;
  `strides`/`fácil` como sessão → `Fartlek leve`/`corrida leve`;
  `Volume: base de …` → `Na semana de … você fez … Esta semana: …`;
  `Entregue` → `Esta semana:`; `Longão … Piso … Teto …` → faixa
  `entre … e … min, mirando 25–30%`.
- **Goldens:** `per-horizon` (`rationaleContains` → `Etapa: Construção`),
  `plan-upgrade/input.json` (rationale regenerado → `treino forte`);
  `forbiddenTitles` por cenário preservados; `Longão` inalterado.
- **Testes:** `WeeklyPlanGeneratorTest` (versão + 20 asserções de copy),
  `MacroWiringTest`, `SessionRolesTest`, `RaceHorizonTest`,
  `BeginnerStridesTest`, `MesoCycleTest`, `StructuralQualityTest`,
  `QualityAdjacencyGoldenTest`, `WeeklyPlanAvailabilityTest`,
  `VolumeHonestyTest`, `LongRunSizingTest`, goldens de plano e
  `TodayViewModelPersistTest` atualizados para a nova copy.
- **Baseline:** 25 linhas F2 removidas no mesmo commit (só encolhe):
  `plan.rationale` de `per-horizon` (10), `per-opportunity` (2),
  `per-quality` (9), `vol-02` (3) e `plan-upgrade` (1). Restam 7 linhas F2,
  todas de `session.rationale` vindas da nota do `RacePace` (F5): o gate
  continua acusando-as, então ficam baselinadas até a F5.

### Gates

- `./gradlew :core:domain:test` verde (incluindo goldens de plano e gate de
  vocabulário, sem violações novas nem obsoletas).
- `./gradlew spotlessApply` + `./gradlew check` verdes (detekt, Kover,
  `spotlessCheck`, lint); nenhum dado real no diff; sem dependência nova.

### Pendente (F3–F9, fora desta fatia)

- F3 gate/catálogo → F4 títulos/briefing → F5 prova/level/story (inclui as 7
  linhas F2 restantes de `session.rationale`) → F6 Coach → F7 demais telas →
  F8 bugs literais → F9 fechar o gate. Cada linha do baseline aponta a fatia
  que a remove.

## Sessão 2026-11-27 — Ciclo 5, F1: gate automatizado de vocabulário

**Objetivo:** construir o gate que trava o progresso das fatias F2–F8
(ADR 0071 §2.8), sem corrigir nenhum texto de usuário. Nenhuma regra
fisiológica, limiar, volume, alvo, critério de qualidade ou `ruleId`/
`evidenceId` muda; schema Room v23 intacto.

### Concluído

- **Fonte única** (`core/domain/.../content/ForbiddenVocabulary.kt`, público):
  28 termos da §2.1 em `TERMS`/`DISPLAYS` + “motor” (§2.4, decisão do usuário
  0) com `findViolations`/`violates` e motivo (termo + trecho). Exceções
  implementadas: “Pace de prova” liberado, “Fácil” só como nome de sessão
  (zona `Fácil (Z2)` e adjetivo liberados), bloco de auditoria fora da
  varredura, `dose pequena`/`Fartlek`/`Longão`/`Subidas`/`Intervalado`/
  `Rodagem` nunca proibidos.
- **Gate no domínio** (`ContentVocabularyTest` + `VocabularyGate` com baseline
  em `core/domain/src/test/resources/content-vocabulary-baseline.txt`):
  `ExplanationCatalog` (com acessores aditivos `allRules()`/`allEvidence()`),
  `QualityGate`, `SessionLibrary`, `SessionBriefingEngine`, `StoryVerdictCalculator`,
  `RacePaceResolver` e `WorkoutRecommender`. Tons inalcançáveis pelo
  `calculate` (`QUALITY` forte demais, `LONG` leve demais, `REST`) são texto
  morto corrigido na F5 — o gate cobre todo tom alcançável.
- **Gate nos goldens corrigido:** `forbiddenVocabulary` (29 displays) nos 5
  `expected.json` de plano; `PlanHorizonGoldenTest` agora verifica todos os
  blocos (general/peak/conservative/noRace), não só `noRace`. `forbiddenTitles`
  por cenário preservado.
- **Gate na UI** (`ContentVocabularyUiTest` + `UiVocabularyGate`, Robolectric,
  baseline em `app/src/test/resources/`): `strings.xml` (via `R.string`),
  `ReadinessLabels`, `ProfileLabels`, `CoachNextLabels`, `RacePredictionBlock`
  (renders por variante), `WeeklyReviewFormat` e labels do Coach.
- **Baseline: 91 linhas no domínio + 39 na UI** (F2: 32, F3: 19, F4: 20,
  F5: 22, F6: 33, F7: 7). O gate achou 3 violações fora da lista original,
  que ganharam linha na auditoria: `WorkoutRecommender` “qualidade de hoje”
  (F4), títulos legados “Fácil de …” preservados no `plan-upgrade` (F4) e
  `CoachNextLabels` “Fácil conservador.” (F6).
- **Prova do critério 3:** remover uma linha do baseline quebra o teste com
  origem, termo e trecho; restaurada, o build volta ao verde.

### Gates

- `./gradlew check` verde (detekt `maxIssues: 0`, Kover `core:domain` e `:app`,
  `spotlessCheck`, lint). `TodayViewModelPersistTest.upgrades a stale stored
  week on opening` estourou 30 s uma vez na suíte cheia e passou isolado e no
  rerun — flake de carga já documentado, sem relação com esta fatia.
- `./gradlew :app:testDebugUnitTest --tests "com.meucoach.app.ui.content.*"`,
  `:core:domain:test` (content + goldens de plano) e `spotlessApply` verdes;
  nenhum dado real no diff; sem dependência nova.

### Pendente (F2–F9, fora desta fatia)

- F2 rationale do plano → F3 gate/catálogo → F4 títulos/briefing →
  F5 prova/level/story → F6 Coach → F7 demais telas → F8 bugs literais →
  F9 fechar o gate (remover baselines). Cada linha do baseline aponta a fatia
  que a remove.

## Sessão 2026-11-27 — ADR 0071: vocabulário, voz e texto do motor

**Objetivo:** auditar todo o texto visível do app (UI, motor, `strings.xml`,
notificações) e decidir, **antes** de corrigir, o vocabulário canônico, a voz por
contexto e o gate que mantém a decisão. Nenhuma regra fisiológica, limiar,
alvo, volume ou critério de qualidade muda; nenhuma migração de schema.

### Concluído

- **Auditoria completa** (`docs/AUDITORIA_UX_WRITING_2026-11.md`): varredura de todo
  texto de usuário, com arquivo e linha. **39 linhas críticas** e **80 de melhoria**
  (agrupadas por arquivo), mais 31 grupos listados como já no padrão e não-tocar. O
  achado central: **o jargão
  nasce no motor, não na UI** — `rationale`, `detail` e `unlockHint` são produced
  pelo motor e exibidos no card do dia e no sheet “Por que este treino?”, então a
  camada limpa em 03/11/2026 é reintroduzida por baixo.
- **ADR 0071 aceito** (`docs/adr/0071-content-vocabulary-and-voice.md`): lista
  negra de jargão, mapa de enums → rótulos canônicos, um vocabulário por conceito,
  três registros de voz (telas / Coach / notificação), proibições de julgamento e
  de auto-comentário do motor, limites de forma (30 palavras por parágrafo),
  política de texto persistido (versionamento por `engineVersion`, sem migração) e
  especificação do gate com baseline explícito.
- **Glossário canônico** (`docs/GLOSSARY.md`): reescrito como catálogo
  termo → nome na UI → o que o usuário lê → onde aparece → regra de primeiro uso.
  Inclui o mapa de enums, os nomes de sessão, as fases e um glossário de saída
  rápida para tooltip/`contentDescription`.
- **`COMMUNICATION.md` §6.15 e §7:** registro da varredura e da voz por contexto.
- **Impacto de escopo mapeado:** os títulos dos goldens (`Rodagem`, `Longão`,
  `Fartlek`, `Pace de prova 5K`) precisam ser regravados; `rationale`,
  `plannedTitle`, `title`, `decisionDetail` e `unlockHint` são persistidos e
  mantêm a redação antiga (ADR §2.7); o schema Room (`v23`) **não** muda.

### Pendente (Ciclo 5, Roadmap)

- F1 gate → F2 rationale do plano → F3 gate/catálogo → F4 títulos/briefing →
  F5 prova/level/story → F6 Coach → F7 demais telas → F8 bugs literais →
  F9 fechar o gate. Cada fatia toca `core:domain` e a UI juntos.

### Achado técnico relevante

- O gate de jargão **existia e não pegava**: `fixtures/golden/per-horizon/expected.json`
  declara `forbiddenRationale: ["Fase PEAK", "Fase TAPER"]`, mas
  `PlanHorizonGoldenTest.kt:154-155` só o aplica ao cenário `noRace`, cuja fase é
  `BASE`/`BUILD` — “Fase BASE.” passava sem ser notado. A fatia F1 corrige a
  cobertura **antes** de mexer no texto.

## Sessão 2026-11-27 — ADR 0070: janela de planejamento e lembretes ancorados no treino

**Objetivo:** fechar o cenário do usuário que corre às 4h e dar margem de planejamento
semanal: plano da próxima semana antes da segunda, lembretes antes do treino, check-in
no horário certo e transparência entre intenção e confirmação. Nenhuma regra
fisiológica, pace, volume ou critério de qualidade novo.

### Concluído

- **Horário habitual (Gap 2):** `AthleteProfile.preferredTrainingTimeMinutes` (nullable,
  minutos desde a meia-noite), onboarding/perfil opcional, export JSON e schema v23
  (`MIGRATION_22_23`, legado `NULL`). O perfil mostra “Horário habitual” e o valor
  “Não informado” quando ausente.
- **Lembretes (Gap 1):** `ReminderTimes` deriva check-in 30 min e treino 15 min antes do
  horário habitual; sem o campo, mantém 18h/07h. `MeuCoachApplication` reagenda em toda
  edição de perfil; o check-in continua sendo do dia corrente (não há check-in noturno
  valendo para o dia seguinte nesta entrega).
- **Prévia da próxima semana (fundação):** `TodayPreviewGenerator` gera a semana seguinte
  na primeira abertura de domingo (`weekStart` = próxima segunda, `today` = domingo) e o
  `TodayViewModel` a persiste. O card “Próxima semana · Prévia” mostra dias, minutos e
  treinos fortes condicionados; a prévia não entra em adesão/volume/mesociclo antes de
  começar. `createdOn <= weekStart` passa a contar como semana inteira em `MesoCycle`,
  `VolumeProgression` e `TaperBaseline`; testes cobrem a prévia de domingo.
- **Aviso de semana pronta (Gap 3):** worker semanal de domingo às 18h lê a prévia e
  notifica “Próxima semana pronta” com dias/minutos/fortes; se a prévia não existe, não
  inventa plano nem notifica. O lembrete de treino ativo continua sendo atualizado quando
  a prescrição do dia muda; não há push a cada replanejamento.
- **Transparência (Gaps 4 e 6):** treino forte futuro no card da semana aparece como
  “Condicionado ao check-in”; o treino forte de hoje mantido pelo gate mostra “Confirmado
  pelo check-in de hoje”. A primeira semana criada no meio da semana explica “Sua primeira
  semana começa hoje; a próxima já vem completa”. A prévia da próxima semana também marca
  treino forte como condicionado.
- **Revisão semanal (Gap 5):** bloco “Próxima semana” no card de Tendências com volume
  previsto, quantidade de treinos fortes e longão, sempre descritivo e condicionado ao
  check-in; estado vazio honesto quando não há plano.
- **Testes/goldens:** novos testes de `AthleteProfile`, `OnboardingValidator`,
  `ReminderTimes`/`ReminderContent`/`ReminderScheduler`/`ReminderWorker`,
  `TodayPreviewGenerator` via `TodayViewModelPersistTest`, `TodayPlanTest`,
  `TrendsScreenTest`, `ProfileLabelsTest`, migração 22→23 e mesociclo/progressão.
  Novo golden `today-next-week-dark`; `onboarding-routine-dark`,
  `profile-health-{dark,light}` e `trends-weekly-review-{dark,light,narrow-dark}`
  regravados. `WeeklyReviewScreenshotTest` passa a incluir a próxima semana.

### Gates

- Suíte completa: **3.265 testes** (1389 domain / 1590 app / 245 data / 41 model),
  0 falhas/erros/skip.
- `./gradlew spotlessCheck`, `:app:detekt`, `:core:domain:detekt`,
  `:core:data:detekt`, `:app:lintDebug`, `koverVerify` e
  `:core:domain:verifyParserBranchCoverage` (93,01%) verdes. O `spotlessApply`
  também normalizou espaços à direita nos três documentos de auditoria
  preexistentes, sem mudança de conteúdo.
- `./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"` verde (112 goldens).
- Schema `23.json` exportado; migração 22→23 validada em Robolectric.
- Nenhum dado real no diff; sem dependência nova.

### Decisões e observações

- **Prévia é intenção, não promessa.** A revalidação automática de segunda com trigger
  próprio fica para uma evolução; hoje a segunda usa o plano persistido e o motor diário
  mantém/reduz/rebaixa a sessão. O card diz “pode mudar até segunda”.
- **Sem check-in noturno:** a manhã resolve o cenário das 4h com o dado mais próximo do
  treino; o noturno exigiria mudar a semântica de data e a leitura de sono.
- **Sem push a cada mudança:** o lembrete ativo já é atualizado e o app mostra
  versão/“Ajustado”; um segundo push seria ruído.
- **Coach:** a transparência do treino forte condicionado ficou no card da semana e na
  prévia; a explicação do Coach continua derivada do mesmo plano, sem um novo badge.
- **Sem motor novo:** `weekly-plan-v9`/`daily-prescription-v7` permanecem; o ADR 0070 é
  produto/arquitetura de planejamento e comunicação.

### Pendente

- Validar no aparelho com o usuário 0: perfil 04:00, check-in/treino antes das 4h,
  prévia no domingo, aviso das 18h e card da semana na segunda.
- Avaliar a revalidação automática da prévia na segunda (trigger próprio) e um eventual
  “plano mudou” fora do app, se o uso real pedir.
- Superfície do treino condicionado no Coach, se o texto explicativo precisar repetir o
  selo.
- Gap 7 (visão de ciclo/prova) segue guardado no prompt de handoff combinado com o
  usuário, agora com a prévia semanal como base.

### Próximo

1. Validação no aparelho do fluxo das 4h e da prévia de domingo.
2. Revisar a necessidade de confirmação automática da prévia na segunda.
3. Iniciar o gap 7 (visão de ciclo/prova) depois da validação.

## Sessão 2026-11-26 — Fatia 8 (validação manual + correção de 200%)

**Escopo:** validação no Galaxy S24 Ultra (`RQCX209N5SK`, Android 17, app aberto) e correção
dos cortes de layout em fonte 200% encontrados no aparelho. Nenhuma regra de treino,
schema, migração, dependência ou dado de saúde real no código/testes.

### Validado no aparelho

- **Coach/IA:** `explain ok` e `review ok` no logcat; proxy respondendo.
- **Escopo médico:** “Tenho arritmia posso correr” recusado localmente, sem chamada de
  rede, com orientação de check-in/avaliação e sem diagnóstico.
- **Story com GPX sintético:** importei uma corrida de 5,05 km; prévia renderizou rota e
  métricas; “Baixando o mapa do OpenStreetMap…” exibiu **Cancelar**; export gerou MP4,
  capa 9:16 e pôster 4:5. O clique em Cancelar não foi confirmado porque o export
  terminou antes da interação automatizada.
- **Limpeza:** `font_scale` restaurado para `1.0`; arquivos GPX e mídias de teste
  removidos; as 3 atividades sintéticas foram apagadas (lixeira de 7 dias).

### Achado e correção

- **200%:** cortes na barra inferior (“Corrid”, “Tendê”), na lista de corridas
  (“DISTÂN/CIA”, “28:1/2”) e no detalhe (“144/16/1”, “bpm”, “PLANEJ/ADO”, “TRECHO/
  RITM/TEMPO”). Causa: colunas fixas de 3–4 métricas e labels de uma linha.
- **Barra inferior:** labels com até 2 linhas, `TextOverflow.Ellipsis`, altura mínima de
  68 dp e crescimento conforme a fonte; ícones/seleção preservados.
- **Lista de corridas:** `ActivityStats` empilha Distância/Tempo/Ritmo quando
  `fontScale >= 1.5`.
- **Detalhe:** métricas empilhadas; trechos viram blocos “#N · distância” com
  Ritmo/Tempo/FC em linhas separadas; o comparativo planejado × executado empilha
  título/valor; layout normal intacto.
- **Hoje:** em 200%, o card de prontidão empilha medidor e sinais; “Variabilidade” e
  “FC de repouso” deixam de ser truncados e o selo de confiança não disputa a linha
  do título.
- **Testes/goldens:** `ActivitiesScreenTest`, `ActivitiesScreenshotTest`,
  `ActivityDetailScreenTest`, `ActivityDetailScreenshotTest`,
  `ActivityComparisonScreenshotTest`, `TodayPlanTest`, `TodayScreenshotTest` e
  `BottomBarScreenshotTest`; novos goldens `activities-narrow-200-dark`,
  `activity-detail-narrow-200-dark`, `activity-detail-splits-narrow-200-dark`,
  `activity-comparison-narrow-200-dark`, `today-narrow-200-dark` e
  `bottom-bar-narrow-200-dark`.

### Gates

- Suíte completa: **3.247 testes** (1387 domain / 1576 app / 244 data / 40 model),
  0 falhas/erros/skip.
- `./gradlew check -x spotlessMiscCheck :app:assembleDebug` verde (detekt, lint, Kover,
  parser FIT 93,01%).
- `./gradlew :app:verifyRoborazziDebug` dos testes de screenshot alterados verde.
- `spotlessKotlinCheck` verde; `spotlessMiscCheck` continua falhando apenas nos três
  documentos de auditoria preexistentes.
- `git diff --check` limpo.

### Pendente

- **Revalidar no aparelho amanhã** com o APK novo: barra/lista/detalhe em 200% e retorno
  a 100%; repetir o cancelamento do `PreparingMap` manualmente.
- TalkBack `Role.Tab`, alvo de 48 dp do `McTextButton`, revogação em voo/retry de
  exchange, E14/E18, redeploy do proxy e P1-12 continuam abertos.
- O turno de teste “Tenho arritmia posso correr” permanece no histórico do Coach; apagar
  individualmente quando o usuário quiser.

### Próximo

1. Instalar o APK novo com token e validar os cenários acima no aparelho.
2. Fechar a Fatia 8 e retomar P1-12.

## Sessão 2026-11-26 — Fatia 7 do PRD de correções (documentação)

**Escopo:** `DOC-01`..`DOC-10`, `GEN-01/02/03/06/07` e `NOVO-DOC-01`. Sessão **docs-only**:
nenhum código de produção/UI, schema, migração, dependência ou dado de saúde real.
Os três documentos de auditoria permaneceram intactos.

### Concluído

- **`PRODUCT.md` v1.3:** Coach, Story e Arte no escopo entregue; barra
  `Hoje · Corridas · Coach · Tendências · Saúde` com Perfil via avatar/engrenagem;
  Tier C como teste de 30 min por conta própria + inserção manual, sem player;
  `GUIDED` futuro e recusado por `CompleteSession`; métricas de desenvolvimento
  separadas das de produto não instrumentadas; notificação de **import concluído**;
  exportação JSON explícita sem restauração de backup no MVP.
- **`ROADMAP.md` v1.83:** Fase 3 por subfeature (Story/LLM entregues ×
  Zepp/social/Wear/backend planejados), P1-18 com pendências operacionais reais e
  critérios de saída com **P1-12 e validação em aparelho**, ambos desmarcados.
- **`TESTING.md` v1.22:** suíte completa real de **3.236 testes** (1387 domain /
  1565 app / 244 data / 40 model), 0 falhas; flakes de Story com sintoma, contexto
  e comando que fica verde; REF-01 explicitamente aberto (baseline com 7 entradas);
  goldens `G-TAPER-01`, `G-LONG-RUN-RAMP-01`, `G-QUALITY-ADJACENCY-01` e
  `G-BEGINNER-TAPER-01` já na tabela de cenários.
- **`DECISIONS.md` r2.05 e `ARCHITECTURE.md` v1.13:** barra real, Room v22,
  `weekly-plan-v9`/`daily-prescription-v7`, `TaperBaselineResolver` e
  `LongRunReferenceResolver`, migração 21→22 e D10 como decisão doc-only.
- **Handoffs:** `HANDOFF_POS_CHAT_TURNS`, `HANDOFF_COACH_V3` e
  `HANDOFF_IA_COACH` com estado atual, histórico preservado e pendência explícita
  de redeploy do proxy + validação no aparelho.
- **`PRD_IA_COACH.md` v0.2:** decisão 8 com timeouts reais (45/25 s no app;
  18/20 s no proxy), decisão 21 com CTA de check-in/avaliação e escopo médico
  fail-closed, memória em `chat_turns` v22 e sem promessa de resposta aberta para
  sintomas/condições cardíacas.
- **`PRD_TREINO_REAL.md`:** aceites de FR-401/FR-402/FR-403 cobertos marcados com
  teste/golden; itens de aparelho e P1-12 continuam abertos.

### Gates

- `git diff --check` limpo.
- `./gradlew spotlessMiscCheck` continua falhando **apenas** nos três documentos
  de auditoria preexistentes (`AUDITORIA_GERAL_2026-11.md`,
  `REVISAO_AUDITORIA_2026-11.md`, `PRD_CORRECOES_AUDITORIA_2026-11.md`), que não
  foram alterados; os documentos desta fatia não introduzem espaços à direita nem
  falta de newline.
- `./gradlew spotlessKotlinCheck` verde; nenhum arquivo Kotlin alterado.
- Suíte completa executada para as contagens reais:
  `./gradlew :core:model:test :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest --rerun-tasks --no-parallel`
  verde (3m16s, 3.236 testes, 0 falhas/erros/skip).
- Nenhum dos três documentos de auditoria foi alterado; nenhum dado real no diff.

### Pendente

- **Fatia 8 (manual):** validação no aparelho com o usuário 0 — revogação em voo,
  retry de exchange antigo, pergunta médica, E14/E18, Story `PreparingMap`/prévia,
  fonte 200%, TalkBack do segmento e `McTextButton`. Não executada sem aparelho.
- **Redeploy do proxy** no Dokploy com os prompts novos do `free-answer` e do
  dossiê.
- **P1-12:** 4 semanas de uso real, ajuste de pesos e paces; critério separado da
  validação em aparelho.

### Próximo

1. Fatia 8 — validação em aparelho com o usuário 0 (manual; não marcar sem executar).
2. P1-12 — 4 semanas de uso real.

## Sessão 2026-11-26 — Fatia de código D6 (strides `EASY` no taper do iniciante)

**Escopo:** implementação do ADR 0069: template `EASY` de strides no catálogo do taper,
seleção de um único dia seguro e omissão honesta. Sem UI, schema, dependência, migração
ou dado real.

### Concluído

- **Catálogo:** `easyTemplates(TAPER)` expõe o template `STRIDES` (`EASY`,
  `qualityKind = null`, estrutura) para o iniciante; intermediário/avançado continuam
  com a micro-dose `QUALITY`.
- **Seleção:** no máximo 1 sessão no taper/prova, em dia com 20–25 min, sem longão/
  qualidade no próprio dia ou no dia anterior, sem véspera/dia da prova e sem
  recuperação. Preferência pela janela 7–10 dias (5K/10K) ou 10–14 (meia/maratona),
  mais próxima do fim; semana da prova aceita a dose curta em outro dia seguro.
- **Omissão:** sem dia seguro de 20–25 min, a sessão é omitida com copy (“sem
  acelerações; nenhum treino forte foi inventado”), inclusive quando todos os slots
  ficam abaixo do mínimo executável.
- **Contratos:** `qualityCount` continua 0, nenhum `QUALITY` para iniciante e
  `R-PRESC-04` preservada. Golden `G-BEGINNER-TAPER-01` A–C; teste de catálogo.
- **Versão:** `weekly-plan-v9`; `daily-prescription-v7` permanece.

### Gates

- `./gradlew :core:domain:test` verde (1.388 testes).
- `./gradlew check -x spotlessMiscCheck`, `./gradlew spotlessKotlinCheck`,
  `./gradlew :core:domain:koverVerify` e `./gradlew :app:assembleDebug` verdes.
- `./gradlew spotlessMiscCheck` continua falhando apenas nos três documentos de
  auditoria preexistentes, que não foram alterados.
- `git diff --check` limpo; nenhuma mudança de UI/schema/migração/dependência.
- Versões atuais (`weekly-plan-v9`/`daily-prescription-v7`) refletidas em
  `ARCHITECTURE.md`, `DATA_MODEL.md`, `PRD_TREINO_REAL.md` e `TESTING.md`.

### Pendente

- Fatias 7 e 8 do PRD (documentação e validação em aparelho); nenhuma regra científica
  de D3–D6 ficou pendente.

## Sessão 2026-11-26 — Fatia de código D5 (qualidade × longão entre semanas)

**Escopo:** implementação do ADR 0068 em `selectQualityDays`/`WeeklyPlanGenerator`:
bloqueio da qualidade na segunda seguinte a um longão de domingo, movimento para outro
dia seguro ou omissão com copy. Sem UI, schema, dependência, migração ou dado real.

### Concluído

- **Bloqueio entre semanas:** a semana anterior é lida de `previousWeek`/`recentWeeks`;
  um `LONG` treinável no domingo bloqueia a segunda. Encerramento não treinável (rest,
  doença, substituição) não bloqueia; semana anterior ausente não inventa bloqueio.
- **Movimento:** se há outro dia seguro, a qualidade vai para o próximo dia e a copy
  diz “Qualidade movida de segunda para …: longão de domingo (X min) ainda pesa na
  segunda.”
- **Omissão:** sem dia seguro, zero `QUALITY` e copy “sem dia seguro” nomeando o longão
  anterior; nenhum estímulo sem estrutura.
- **Regras da mesma semana preservadas:** máximo 2 qualidades, não consecutivas, longe
  do longão; a direção inversa entre semanas não foi ampliada.
- **Golden `G-QUALITY-ADJACENCY-01`:** `QualityAdjacencyGoldenTest` A–D (movida, sem dia
  seguro, sem plano anterior, longão não treinável não bloqueia).
- **Versão:** `weekly-plan-v9`; `daily-prescription-v7` permanece.

### Gates

- `./gradlew :core:domain:test` verde (1.383 testes).
- `./gradlew spotlessKotlinCheck` verde; `git diff --check` limpo.
- Nenhuma mudança de UI/schema/migração/dependência.

### Pendente

- D6 (strides `EASY` no taper do iniciante) e golden `G-BEGINNER-TAPER-01`.
- `./gradlew check -x spotlessMiscCheck`, `koverVerify` e `assembleDebug` no fechamento
  da sessão de código.

## Sessão 2026-11-26 — Fatia de código D4 (rampa do longão do iniciante)

**Escopo:** implementação do ADR 0067 no `WeeklyPlanGenerator`: referência do último
longão normal, teto de +10 min/semana, piso/agenda e copy honesta. Sem UI, schema,
dependência, migração ou dado real.

### Concluído

- **`LongRunReferenceResolver`:** longão mais recente de semana normal na janela de 4
  semanas; duração real forte (`ACTIVITY`/`GUIDED`) vence a planejada; semanas
  deload/taper/prova/recuperação e encerramentos não treináveis ficam fora; sem
  referência, o primeiro longão é o piso.
- **Fórmula:** `alvo = min(disponibilidade, teto do nível, max(piso, min(candidato,
  último + 10)))`; o piso vence quando o +10 não o alcança; agenda abaixo do alvo fica
  no teto disponível e não promete aumento.
- **Copy:** nomeia o último longão e o limite de +10, a agenda limitando, a exceção do
  piso ou o primeiro longão; manutenção/redução nunca é chamada de aumento.
- **Golden `G-LONG-RUN-RAMP-01`:** `LongRunRampGoldenTest` A–D (45 → 55 com agenda 90;
  agenda 50; sem referência → 45; último 30 → 45 com exceção). Nenhuma sessão excede a
  agenda. `LongRunReferenceTest` cobre real × planejado, semana especial e janela.
- **Versão:** `weekly-plan-v9`; `PlanUpgrade` segue preservando passado/`DONE`/`CLOSED`.
  `daily-prescription-v7` permanece.

### Gates

- `./gradlew :core:domain:test` verde (1.379 testes).
- `./gradlew spotlessKotlinCheck` verde; `git diff --check` limpo.
- Nenhuma mudança de UI/schema/migração/dependência.

### Pendente

- D5 (adjacência entre semanas) e D6 (strides `EASY` no taper do iniciante), com os
  respectivos goldens.
- `./gradlew check -x spotlessMiscCheck`, `koverVerify` e `assembleDebug` no fechamento
  da sessão de código.

## Sessão 2026-11-26 — Fatia de código D3 (taper pela média de 3 semanas)

**Escopo:** implementação do ADR 0066 no `WeeklyPlanGenerator`: baseline própria do
taper, alvo semanal e copy auditável. Sem UI, schema, dependência, migração ou dado real.

### Concluído

- **`TaperBaselineResolver`:** média das 3 semanas elegíveis antes da primeira semana de
  taper, fallback nomeado para a maior semana forte recente e `NO_HISTORY` sem
  percentual. Elegibilidade igual à base de volume do ADR 0050 (plano desde a segunda,
  semana normal, `strongMinutes > 0`).
- **Alvo semanal:** `round(baseline × fator)`, `0,55` fora dos últimos 7 dias e `0,45`
  dentro deles, aplicado antes da distribuição; a escala por sessão só permanece em
  semana parcialmente dentro da janela (para não cortar duas vezes).
- **Copy:** distingue “média das 3 semanas”, “maior semana forte recente” e “sem
  histórico”; quando os pisos impedem a faixa, declara “Semana mínima” sem prometer o
  corte completo. A decisão de produto foi confirmada com o usuário 0 neste dia.
- **Golden `G-TAPER-01`:** `TaperGoldenTest` cobre média (alvo 66/54), fallback (140,
  alvo 77) e ausência de histórico (sem percentual, volume pela agenda). No cenário A,
  a agenda de 5 × 60 min entrega a semana mínima de 115 min (qualidade 25 + 3 fáceis 20
  + longão 30) e a copy declara o piso.
- **Versão:** `weekly-plan-v9`; `PlanUpgrade` continua preservando passado/`DONE`/
  `CLOSED` e reavaliando a semana vigente na abertura. `daily-prescription-v7`
  permanece (o motor diário só consome o plano).

### Gates

- `./gradlew :core:domain:test` verde (1.369 testes).
- `./gradlew spotlessKotlinCheck` verde; `git diff --check` limpo.
- Nenhuma mudança de UI/schema/migração/dependência.

### Pendente

- D4 (rampa do longão), D5 (adjacência entre semanas) e D6 (strides `EASY` no taper do
  iniciante), com os respectivos goldens.
- `./gradlew check -x spotlessMiscCheck`, `koverVerify` e `assembleDebug` no fechamento
  da sessão de código.

## Sessão 2026-11-26 — Fatia 0 do PRD de correções (ADRs científicos D3–D6)

**Escopo:** D3–D6 aprovadas na direção A (`docs/PRD_CORRECOES_AUDITORIA_2026-11.md` §12):
baseline do taper pela média das 3 semanas, rampa do longão do iniciante, adjacência
qualidade×longão entre semanas e strides `EASY` no taper do iniciante. Sessão
**docs-only**: nenhum código de motor, UI, schema, dependência ou migração alterado;
nenhum golden executável criado nesta fatia.

### Concluído

- **ADR 0066 (D3):** baseline do taper pela média das 3 semanas completas pré-taper,
  com elegibilidade de volume do §8.3, fallback nomeado para a maior semana forte
  recente, ausência de percentual inventado sem histórico e copy que declara a fonte.
  Golden `G-TAPER-01` definido (média −45–55%, fallback nomeado e cenário sem
  histórico).
- **ADR 0067 (D4):** longão de iniciante limitado a +10 min/semana sobre o último
  longão normal real/planejado, piso 45 e disponibilidade como teto; comportamento
  explícito para agenda abaixo do alvo, piso vencendo a rampa, ausência de referência e
  semana especial. Golden `G-LONG-RUN-RAMP-01` definido (45 → ≤55 com agenda 90,
  agenda 50, sem referência e piso 40 → 45).
- **ADR 0068 (D5):** qualidade não cai no dia seguinte a longão, inclusive o domingo da
  semana anterior; sem dia seguro, a semana fica sem qualidade e a copy explica,
  nomeando o longão. Convenção `LIMITED`, não violação científica estabelecida. Golden
  `G-QUALITY-ADJACENCY-01` definido (qualidade movida, sem dia seguro e sem plano
  anterior).
- **ADR 0069 (D6):** 1 strides `EASY` ≤25 min no taper do iniciante, com estrutura e
  sem `QUALITY`; `R-PRESC-04` preservada; sem dia seguro de 20–25 min, omissão honesta
  com copy. Golden `G-BEGINNER-TAPER-01` definido (prova em 10 dias, 1 strides `EASY`
  ≤25, zero `QUALITY`, agenda sem mínimo e semana da prova).
- **`SPORTS_SCIENCE.md` v1.14:** §8.4/§8.5/§8.6/§8.8/§8.12/§14 atualizados apenas para
  refletir D3–D6, citando os ADRs; `R-PLAN-02 v2`, `R-PLAN-03 v3` e `R-PLAN-05 v2`.
- **`DECISIONS.md` v2.00:** ADRs 0066–0069 indexados com status “aceito; implementação
  pendente”.

### Gates

- Sessão docs-only; nenhum gate de build de código aplicável.
- `git diff --check` limpo.
- `./gradlew spotlessMiscCheck` continua falhando apenas nos três documentos de
  auditoria preexistentes (`AUDITORIA_GERAL_2026-11.md`, `REVISAO_AUDITORIA_2026-11.md`,
  `PRD_CORRECOES_AUDITORIA_2026-11.md`), que não foram alterados; os ADRs e documentos
  novos/alterados não introduzem espaços à direita nem falta de newline.
- Nenhum dado de saúde real, dependência nova, schema ou migração no diff.

### Pendente

- Implementação de D3–D6 no motor e goldens executáveis (`G-TAPER-01`,
  `G-LONG-RUN-RAMP-01`, `G-QUALITY-ADJACENCY-01`, `G-BEGINNER-TAPER-01`); bump de
  `weekly-plan-v8`/`daily-prescription-v7` quando a regra entrar.
- Fatias 7 e 8 do PRD (documentação e validação em aparelho).
- Nenhuma regra científica foi marcada como concluída nesta sessão.

### Próximo

1. Abrir a fatia de código de D3–D6 com TDD/goldens, começando pelos cenários
   definidos nesta sessão e sem reabrir as decisões aprovadas.
2. Alternativamente, Fatia 7 (documentação) se a prioridade mudar; a implementação
   científica continua bloqueada até a fatia de código própria.

## Sessão 2026-11-26 — Auditoria geral auditável (docs/AUDITORIA_GERAL_2026-11.md)

**Escopo:** pedido do usuário 0 — auditoria profunda com dupla competência (engenharia +
ciência do esporte), entregue como documento auditável por outro LLM, sem enviesamento.
Nenhuma mudança de motor, CI, schema ou dependência; nenhum dado real no diff.

### Concluído

- **Documento:** `docs/AUDITORIA_GERAL_2026-11.md` — 8 seções (método/limites, sumário,
  algoritmo, níveis, ciência, Story Studio, Coach, docs, priorização, checklist do revisor)
  + Apêndice de reprodução. Cachada em 4 camadas (fato/inferência/juízo/sugestão), campo
  "Como refutar" por achado, escalas de severidade/confiança declaradas, seções de pontos
  fortes como contrabalanço, e checklist de confronto para o revisor LLM.
- **Experimentos (motor real, fixtures sintéticas):** harness temporário
  `AuditExperimentTest` (E1–E19) rodou `WeeklyPlanGenerator`, `DailyPrescriptionEngine`,
  `QualityGate`, `SessionLibrary` com perfis iniciante/intermediário/avançado. **Arquivo
  apagado após a coleta** (escrevia em `/tmp`; receita de reprodução no Apêndice A do doc).
- **Achados principais reproduzíveis:**
  - `ALG-01` — piso por sessão estoura o teto de disponibilidade (E14: 10 min planejados
    como 20; E18: qualidade 25 em slot de 20), contra `SPORTS_SCIENCE §8.3`;
  - `ALG-03` — rationale anuncia "+6%, alvo 201" e entrega 178 min (< base 190) quando
    `dropShortestEasy` larga uma sessão para caber 1 min (E16);
  - `ALG-04` — iniciante 7 dias × 40 min recebe 7 corridas sem aviso de frequência (E5);
  - `ALG-05/SEG-05` — slot < 60 min torna o critério de longão da graduação inatingível
    pelo plano, sem dica (E6/E8);
  - `SEG-01/02/03` — iniciante ≡ intermediário na BASE inicial (E1); avançado
    sub-diferenciado; iniciante sem strides/micro-dose em taper (E2/E13) vs §8.4 "Todos";
  - `ALG-02` — qualidade cai na segunda colada no longão do domingo anterior (E19);
  - gate do dia 6/6 correto (E10) e ACWR/descarga/taper aderentes ao doc — registrado
    como ponto forte.
- **Auditorias delegadas (somente leitura):** Story Studio (17 achados + lacunas doc×código),
  Coach IA (19 achados + tabela do validador over/under-rejection; `COACH-05/06/13`
  verificados pessoalmente), documentação×código (`DOC-01..10`: Tier C/GUIDED/métricas sem
  instrumentação, PRODUCT.md desatualizado, threads de handoff, gates Gradle conferidos).
- **Priorização P0–P3** e **checklist de 14 itens** para o revisor confrontar o documento.

### Gates

- Nenhum gate de build aplicável: só arquivos `docs/` alterados (este registro + o documento).
- Harness removido; `git status` sem código de produção modificado; sem dado real;
  sem dependência nova; sem migração.

### Próximo

1. Revisão do usuário 0 do `AUDITORIA_GERAL_2026-11.md` (ou de outro LLM via Seção J).
2. Escolher a fatia P0 (4 fixes XS do Coach) e/ou P1 (`ALG-01`/`ALG-03` + reconciliação do
   PRODUCT.md) conforme a priorização da Seção I.
3. Checklist único de validação no aparelho (`GEN-05`) antes de feature nova.

## Sessão 2026-11-26 — Fatia 1 do PRD de correções (P0 Coach)

**Escopo:** `COACH-13`, `COACH-05`, `COACH-06`, `NOVO-COACH-01` e `COACH-09`, aprovados na
seção 12 de `docs/PRD_CORRECOES_AUDITORIA_2026-11.md`. Testes sintéticos, sem dados reais;
nenhuma migração, dependência nova ou mudança de regra científica.

### Concluído

- **`COACH-13`:** `HttpCoachApi` não lê nem copia o corpo do upstream em erro; a exceção e o
  log carregam só o status HTTP estável (`coach upstream 400`).
- **`COACH-05`:** `revoke()` limpa `exchanges` e `freeAnswer`; `route`, `settle` e `freeAnswer`
  não respondem nem chamam a rede quando o consentimento já foi revogado.
- **`COACH-06`:** `retryFreeAnswer(exchangeId)`; o card envia o id do exchange e o retry usa a
  pergunta daquele card, sem duplicar o turno `YOU`.
- **`NOVO-COACH-01`/`COACH-09`:** parser e validador barram arritmia, palpitação, dor/aperto no
  peito, desmaio, falta de ar e condições de alerta; a recusa tem CTA de check-in/avaliação e
  não diagnostica. Perguntas educativas (fartlek, calor, respiração) continuam passando.

### Testes

- `:core:domain:test` (`FreeInputParserTest`, `CoachFreeAnswerValidatorTest`).
- `:core:data:testDebugUnitTest` (`CoachApiTest`).
- `:app:testDebugUnitTest` (`CoachViewModelTest`, `CoachScreenTest`, `CoachFallbackLabelsTest`).
- `./gradlew check -x spotlessMiscCheck` verde (testes, koverVerify, lint e detekt).
- `./gradlew spotlessKotlinCheck` verde.
- `./gradlew :app:assembleDebug` verde.
- `spotlessCheck` global falha apenas nos três documentos de auditoria preexistentes
  (untracked), que foram preservados intactos.

### Pendente

- Fatias 0, 2–8 do PRD (ADRs científicos, disponibilidade, volume, validador, UX, Story, docs
  e validação em aparelho).
- Validação manual no aparelho dos cenários de revogação em voo, retry de exchange antigo e
  recusa médica (`GEN-05`).

### Próximo

1. Fatia 2 — disponibilidade como teto em todos os caminhos (`ALG-01`, `ALG-07`,
   `NOVO-ALG-01`, `NOVO-ALG-02`).

## Sessão 2026-11-26 — Fatia 2 do PRD de correções (disponibilidade como teto)

**Escopo:** `ALG-01`, `ALG-07`, `NOVO-ALG-01`, `NOVO-ALG-02` e D1 aprovada. Sem migração,
dependência nova ou mudança de regra científica.

### Concluído

- **Dias abaixo do mínimo executável:** slots com menos de 20 min são removidos do plano em
  vez de inflar a sessão; o rationale explica a remoção. A semana sem nenhum dia executável
  devolve plano vazio com o motivo.
- **Longão:** só é selecionado em dia com pelo menos 30 min; abaixo disso o dia fica fácil.
- **Qualidade e micro-dose:** só entram em dias com slot ≥25 min; `plannedDuration` usa o
  mínimo entre disponibilidade e teto em fácil, qualidade, micro-dose e strides.
- **Strides:** sem estrutura executável, a sessão não mantém título de estímulo; vira fácil
  simples. Com 20 min a estrutura atual continua cabendo.
- **`NO_PLAN`:** 1–19 min devolve `REST` com motivo e sem alvos; 20 min vira fácil de 20;
  o teto de 60 min continua. `DailyPrescriptionEngine` não anexa RPE/Z2 a um dia de descanso.

### Testes

- Novo `WeeklyPlanAvailabilityTest`: E14, E18, taper com slot de 10, strides com 10 e matriz
  níveis × agendas 1–90 min × fases (BASE/BUILD/taper).
- `WorkoutRecommenderTest` (10/20/cap 120) e `DailyPrescriptionEngineTest` (`NO_PLAN` 10/20).
- `:core:domain:test` verde.
- `./gradlew check -x spotlessMiscCheck` verde (testes, `koverVerify`, lint e detekt).
- `./gradlew spotlessKotlinCheck` verde.

### Pendente

- Fatias 0, 3–8 do PRD (ADRs científicos, volume, validador, UX, Story, docs e aparelho).
- Validação manual no aparelho dos cenários de disponibilidade (Fatia 8).

### Próximo

1. Fatia 3 — honestidade do volume (`ALG-03` e copy de `ALG-08`).

## Sessão 2026-11-26 — Fatia 3 do PRD de correções (honestidade do volume)

**Escopo:** `ALG-03` e `ALG-08`, com D2 aprovada. Sem migração, dependência nova ou mudança
de regra científica.

### Concluído

- **`fitToVolume`:** pós-valida o total; preenche o que o arredondamento deixou abaixo do alvo
  e apara o overshoot minuto a minuto nos dias com folga sobre o piso. Nenhuma sessão inteira
  é largada; quando os pisos impedem o alvo, a semana fica acima dele e é declarada mínima.
- **Invariante:** com alvo ≥ base, o volume entregue nunca fica abaixo da base. O caso de
  arredondamento 202×201 não remove o dia de strides.
- **`volumeRationale`:** usa o volume entregue e o percentual real; não imprime “+6%” quando o
  entregue não sustenta o crescimento. `ALG-08`: a branch de disponibilidade também anexa o
  hint do ACWR quando há bloqueio ativo.
- **Copy:** `Entregue X min` e `Semana mínima` tornam explícita a diferença entre alvo e
  entrega; o hint antigo que culpava a disponibilidade por um drop de volume foi removido.

### Testes

- Novo `VolumeHonestyTest`: matriz base 120/190/200 × agendas de 3–6 dias, corte 202×201 sem
  drop, arredondamento abaixo do alvo preenchido, alvo limitado abaixo da base sem “+%” e
  disponibilidade + ACWR na mesma copy.
- Atualizados `LongRunSizingTest` e `WeeklyPlanGeneratorTest` para a nova regra (sem drop).
- `:core:domain:test` verde.
- `./gradlew check -x spotlessMiscCheck` verde (testes, `koverVerify`, lint e detekt).
- `./gradlew spotlessKotlinCheck` verde.

### Pendente

- Fatias 0, 4–8 do PRD (ADRs científicos, validador, UX, Story, docs e aparelho).
- Validação manual no aparelho (Fatia 8).

### Próximo

1. Fatia 4 — validador numérico explain/review (`COACH-10`, `U-1`, `U-3`).

## Sessão 2026-11-26 — Fatia 4 do PRD de correções (allow-list numérica)

**Escopo:** `COACH-10`, `U-1` e `U-3`. Sem migração, dependência nova ou mudança no motor de
treino.

### Concluído

- **`CoachNumberAllowList`:** minutos, percentuais, distâncias, contagens e decimais são
  categorias independentes; conjunto vazio significa “nada calculado”, nunca “sem checagem”.
- **`validate`:** usada por explain/review, rejeita duração, percentual, distância, contagem e
  decimal fora da allow-list. `null` deixou de desligar a checagem de percentual.
- **Explain:** allow-lists construídas do prompt (`CoachPromptBuilder`): minutos das sessões,
  contagens total/por tipo/por status e percentual apenas quando `adherenceRatio` existe.
- **Review:** contagens explícitas em `CoachReviewPromptBuilder.allowedCounts`; percentuais
  continuam separados e não viram contagem solta.
- **`validateFreeAnswer`:** usa a mesma allow-list; verbos de prescrição continuam barrados
  quando há número sem unidade, mesmo que o inteiro seja uma contagem permitida. Decimais sem
  unidade só passam com autorização explícita; “82,5%” não é aceito quando o fato é “82%”.
- **Copy de fallback:** distância fora do plano ganhou mensagem própria, sem “aqui embaixo”.

### Testes

- `CoachResponseValidatorTest`: 85%, 10 km, 99 sessões, “12,5 unidades”, “82,5%” e números
  tipados do plano; decimal autorizado.
- `CoachFreeAnswerValidatorTest`: decimais autorizados/não autorizados e distância fora do
  plano; regressões existentes verdes.
- `CoachViewModelTest`: explain rejeita 85% e aceita a contagem de treinos do plano.
- `:core:domain:test` e `:app:testDebugUnitTest` relevantes verdes.
- `./gradlew check -x spotlessMiscCheck` verde (testes, `koverVerify`, lint e detekt).
- `./gradlew spotlessKotlinCheck` verde.

### Pendente

- Fatias 0, 5–8 do PRD (ADRs científicos, UX, Story, docs e aparelho).
- `COACH-11`/`U-2`/`U-5` e over-rejection `V-1/V-2/V-4/V-5` ficam para as rodadas seguintes,
  conforme D12.

### Próximo

1. Fatia 5 — UX selecionada (`NOVO-LVL-01`, `ALG-05`, `SEG-05`, `SCI-01`, `COACH-15`,
   `COACH-07`, `GEN-07`).

## Sessão 2026-11-26 — Fatia 5 do PRD de correções (UX selecionada)

**Escopo:** `NOVO-LVL-01`/`ALG-05`/`SEG-05`, `SCI-01`, `COACH-15`, `COACH-07` (D9) e `GEN-07`.
Sem dependência nova ou mudança no motor de treino.

### Concluído

- **Perfil — “Próximo nível”:** `Stay` deixa de sumir; o card mostra o motivo, os critérios
  faltantes em pt-BR e, quando `MISSING_LONG_RUN`/`MISSING_LONG_RUN_90` não cabe na agenda,
  uma dica de disponibilidade. Nenhum aceite automático.
- **Hoje — prontidão sem dados:** quando `INSUFFICIENT_DATA` + `components.isEmpty()`, o gauge
  vira “Sem dados” com CTA de check-in; score/level/confiança continuam no estado e a
  explicação existente é preservada.
- **Coach — fallback honesto:** `NO_CONNECTION`/`GENERIC` não prometem mais card “aqui
  embaixo”; o retry é o próximo passo.
- **Coach — D9:** recusas e fallbacks determinísticos são persistidos como `ANSWER`
  (inclusive falha de rede), então nenhum `YOU` fica órfão. `recordMessage` substitui a cópia
  do mesmo `(origin, inputsHash)`; um retry bem-sucedido substitui o fallback.
- **Onboarding:** “os minutos são um teto, não uma meta”; o nível muda os estímulos a partir
  de BUILD e a base inicial é igual para iniciante/intermediário.

### Testes

- `LevelGraduationViewModelTest` (Stay + `MISSING_LONG_RUN` + agenda 50) e
  `LevelGraduationCardTest` (card “Próximo nível” sem botão de aceite).
- `TodayViewModelTest`/`TodayPlanTest` (sem dados + CTA).
- `CoachViewModelTest` (recusa/fallback com `ANSWER`, retry substitui, fallback sem “aqui
  embaixo”) e `CoachMemoryRepositoryTest` (substituição sem duplicar).
- `OnboardingScreenTest` (teto de minutos e nível a partir de BUILD).
- `./gradlew check -x spotlessMiscCheck` verde (testes, `koverVerify`, lint e detekt).
- `./gradlew spotlessKotlinCheck` e `:app:assembleDebug` verdes.

### Pendente

- Fatias 0, 6–8 do PRD (ADRs científicos, Story, docs e aparelho).
- Validação manual no aparelho dos novos estados (Fatia 8).

### Próximo

1. Fatia 6 — Story selecionado (`STORY-02`, `STORY-03`, `STORY-07`, `STORY-15`, `STORY-16`,
   `STORY-17`, `NOVO-STORY-01`).

## Sessão 2026-11-26 — Fatia 6 do PRD de correções (Story selecionado)

**Escopo:** `STORY-02`, `STORY-03`, `STORY-07`, `STORY-15`, `STORY-16`, `STORY-17` e
`NOVO-STORY-01`. Sem feature nova (scrubber, pôster avulso ou CTA pós-importação).

### Concluído

- **Prévia (`STORY-02`):** estados explícitos `Loading` (spinner + “Preparando prévia…”),
  `Empty` (sem GPS) e `Error` (render falhou). O mapa continua omitido na prévia.
- **`PreparingMap` (`STORY-03`):** card ganhou “Cancelar” com o mesmo `cancelStory()`; a
  janela de download deixa de ser um beco sem saída.
- **Acessibilidade (`STORY-15`):** o segmento Vídeo/Arte expõe `Role.Tab`; seleção e
  descrição continuam no `semantics`.
- **Fonte 200% (`STORY-07`/`STORY-16`):** novo golden
  `story-studio-video-narrow-200-dark` (360 dp, fonte 200%). O segmento de frames usa
  largura intrínseca e o resumo do header some nesse tamanho para não cortar “Abertura”.
- **Veredito (`NOVO-STORY-01`/D8):** `StorySessionResolver.resolve(activityId, date)` só
  ancora a sessão quando `PlannedSession.activityId` é o da atividade. Corrida livre num dia
  planejado fica sem alvo/veredito; prévia e worker usam o mesmo resolver.
- **Testes (`STORY-16`)/flakes (`STORY-17`):** testes de `StoryPreviewSurface`
  (Loading/Empty/Error), `Role.Tab`, cancelamento em `PreparingMap` e corrida livre sem
  veredito; flakes de Story documentados em `TESTING.md §10.1`.

### Testes

- `StoryStudioContentTest`, `ActivityDetailScreenTest`, `ActivityDetailViewModelTest` e
  `StoryStudioScreenshotTest` verdes.
- `:app:verifyRoborazziDebug --tests "*StoryStudioScreenshotTest"` verde, incluindo o novo
  golden de 200%.
- `./gradlew check -x spotlessMiscCheck` verde (testes, `koverVerify`, lint e detekt).
- `./gradlew spotlessKotlinCheck` e `:app:assembleDebug` verdes.

### Pendente

- Fatias 0, 7 e 8 do PRD (ADRs científicos, documentação e aparelho).
- Validação visual do 200% em aparelho; o golden cobre o layout, não o hardware.

### Próximo

1. Fatia 7 — documentação (`PRODUCT.md` v1.3, ROADMAP, TESTING, DECISIONS, handoffs e PRD IA
   Coach).

## Sessão 2026-11-25 — Alvo da qualidade por tipo + card do plano ajustado (ADR 0065)

**Escopo:** correção dos dois achados da revisão do plano do usuário 0
(3 dias × 40 min): o intervalado de 40 min prescrevia T/Z3–Z4 em vez de
I/Z5, e o card do plano mostrava “Intervalado 40 min — Feito · verificado”
mesmo quando o dia foi rebaixado para fácil de 28 min. Sem schema,
migração ou dependência nova.

### Evidência

- Plano v1 de 23–29/11: ter `INTERVALS` 40 min, sex fácil 40, dom
  “Corrida mais longa” 40; 120 min, 1 qualidade, BUILD.
- Prescrição de terça: `DOWNGRADE` para fácil 28 min por prontidão
  moderada (66); execução 28:12, 4,1 km, FC média 144.
- Alvos persistidos do intervalado: `378–389 s/km` (T) e `152–167 bpm`
  (Z3–Z4), enquanto o `structure` e a doc pedem 5 × 3 min em I.
- Print do card: “Intervalado 40 min — Feito · verificado”, apesar da
  prescrição easy/28.

### Causa

1. `PrescriptionPolicy.qualityTargets` usava a faixa T e Z3–Z4 para todo
   `QUALITY`, sem conhecer o `QualityKind`; o catálogo já distingue
   contínuo (T), intervalado (I), fartlek/subidas (RPE), strides (RPE) e
   pace de prova (previsão atual).
2. O card do plano lia apenas `WeeklyPlan.sessions`; a prescrição do dia
   só aparecia no card do Hoje/Coach. O `TodayUiState` não carregava as
   decisões da semana.

### Correção

- **Domínio:** `PrescriptionPolicy.targets` recebe `qualityKind`.
  `CONTINUOUS` mantém T/Z3–Z4; `INTERVALS` usa I e Z5 como piso (sem
  teto); `FARTLEK`/`HILLS`/`STRIDES_ONLY` usam RPE 8; `RACE_PACE` usa a
  previsão e cai em RPE 8 sem previsão; `null` preserva o alvo legado.
  Sem calibração, o alvo é RPE (7 no contínuo, 8 nos demais), sem pace/FC
  inventados. `WeeklyPlanGenerator` e `DailyPrescriptionEngine` passam o
  kind do `PlannedSession`.
- **UI:** a zona do card do Hoje vem de `targets.zone`/`targets.rpe`
  (“Forte · Z5”, “Forte · RPE 8” ou “Forte · Z3–Z4”), não mais fixa.
- **Transparência:** `TodayUiState.weekPrescriptions` +
  `DailyPrescriptionRepository.getLatestForWeek` (consulta de intervalo
  no DAO, sem schema). O card do plano mostra a prescrição do dia
  (“Hoje é fácil”, 28 min), a linha “Ajustado de Intervalado · 40 min” e
  o selo “Feito · ajustado” no lugar de “Feito · verificado”; o plano
  original continua visível.
- **Versões:** `weekly-plan-v8`/`daily-prescription-v7`; o histórico
  persistido não é reescrito. O plano atual v7 continua v1 porque o
  `PlanUpgrade` só grava quando a projeção futura muda; o próximo plano
  já nasce em v8.

### Testes

- `TargetPrecedenceTest`: contínuo T; intervalado I/Z5; fartlek, subidas
  e strides RPE 8; pace de prova sem previsão RPE 8; intervalado sem
  calibração RPE 8.
- `WeeklyPlanGeneratorTest`: cenário real do usuário 0 (5K em 20/12,
  ter/sex/dom 40) seleciona `INTERVALS` com `331–342 s/km` e FC ≥180;
  micro-dose de taper é RPE 8; versão v8.
- `DailyPrescriptionEngineTest`: versão v7.
- `DailyPrescriptionRepositoryTest`: última versão por dia na janela
  semanal.
- `TodayPlanTest`: o card mostra “Hoje é fácil” 28 min, “Ajustado de
  Intervalado · 40 min” e “Feito · ajustado”, sem “Intervalado 40 min”
  como se tivesse sido executado.

### Gates

- `./gradlew check spotlessCheck` verde (domínio **1.338** testes, data
  **243**, app **1.547**; FIT 93,01% de branches; lint/detekt/Kover
  verdes).
- `./gradlew :app:assembleDebug` verde.
- APK instalado no S24 Ultra com `adb install -r` (dados preservados) e
  o card validado no aparelho: “Hoje é fácil 28 min · Feito · ajustado ·
  Ajustado de Intervalado · 40 min”.
- Sem dado real no diff; sem schema/migração; sem dependência nova.

### Próximo

1. No próximo plano gerado (semana de 30/11, PEAK), conferir que um
   `PEAK`/`RACE_PACE` usa a previsão atual e que o card não mostra
   “ajustado” quando o dia mantém o plano.
2. Na próxima semana de BUILD com intervalado, validar no aparelho o
   alvo I/Z5 e o briefing (“Use o pace do bloco… a FC confirma a partir
   de …”).
3. Retomar P1-12/Ciclo 4 e a validação do dossiê do Coach.

## Sessão 2026-11-25 — Coach: último executado e allow-list do dossiê

**Escopo:** correção pós-aparelho do “avalie meu treino” em dia de descanso.
Sem schema, ciência, motor ou dependência nova.

### Evidência

- Print do usuário 0: quarta de descanso, depois de o Coach dizer que a terça
  fechou; “avalie meu treino” caía em “Citei um número que não confere com
  seus dados”.
- Reprodução via `adb` (25/11 09:41) no APK com a emenda §5:
  `D/Coach: free answer rejected: Resposta contém número fora do contexto: 4`.
- O `4` vinha do próprio dossiê: `CoachOpenAnswer` imprime “ÚLTIMAS 4 SEMANAS”
  e “últimos 28 dias”, mas `allowedCounts` só recebia `availableWeeks`; o
  modelo ecoava o fato e o validador barrava.

### Causa

1. O dossiê olhava só `todaySession`/`todayExecution`. Num dia de descanso não
   há sessão no plano, então a execução do dia anterior não entrava — o modelo
   não tinha o que avaliar.
2. O allow-list era menor que o texto do dossiê (janela de 4 semanas, 28 dias
   e números dos rationales).
3. O fallback do `free-answer` dizia “o que vale tá aqui embaixo”, mas esse
   fluxo só renderiza a bolha + “Tentar de novo”, sem card.

### Correção

- **Domínio:** `CoachExecution` ganhou `date`; o dossiê rotula “EXECUTADO
  HOJE” vs. “EXECUTADO NO ÚLTIMO TREINO (terça/passada)”. `CoachOpenAnswer`
  deriva os allow-lists de todos os números do próprio `engineContext`
  (mesmos padrões do validador em `CoachNumberPatterns`).
- **Fonte:** `CoachNextContext` ganhou `lastExecution`/`lastSession`/
  `lastPrescription`; `RoomCoachNextSource` olha a semana atual e a anterior,
  escolhe a última sessão `DONE`/`CLOSED` até hoje e carrega a prescrição
  daquele dia para a comparação.
- **Fluxo aberto:** usa `todayExecution ?: lastExecution`, leva a sessão e a
  prescrição executadas para a referência determinística e mantém pace/FC
  fora da prosa.
- **Fallback:** `CoachFallbackLabels.freeAnswerReasonCopy` não promete card
  inexistente e convida a repetir a pergunta.
- **Testes:** `CoachOpenAnswerTest` (rótulo do último executado e invariante
  “todo número do dossiê é citável”), `CoachSourceReactivityTest` (quarta de
  descanso com execução de terça), `CoachViewModelTest` (payload com o último
  executado e resposta que cita “4 semanas”) e `CoachFallbackLabelsTest`.

### Correção pós-print — plano × prescrição no dia executado

- **Print + banco local:** o dia executado tinha plano original de qualidade
  e prescrição fácil (`DOWNGRADE` por prontidão). A resposta usou o
  título/duração do plano original e os veredictos da prescrição ao mesmo
  tempo.
- **Causa:** o dossiê imprimia a linha do plano e os veredictos da comparação,
  mas não o título, a duração e o motivo da prescrição do dia executado.
- **Correção:** `CoachOpenContext` ganhou `executedSession` e
  `executionPrescription`; a linha da semana do dia executado mostra a
  prescrição e o plano original como nota
  (`<prescrito> · ajustado do plano: <original>`); `MOTIVO DO DIA (terça)`
  leva o rationale; a comparação vira `COMPARAÇÃO COM A PRESCRIÇÃO` quando
  existe prescrição.
- **Testes:** `CoachOpenAnswerTest` (dia ajustado com plano original +
  prescrição) e payload do ViewModel; a referência determinística já usava a
  prescrição.

### Gates

- `./gradlew check spotlessCheck` verde (1546 testes no app). Na primeira
  execução, `TodayViewModelPersistTest.upgrades a stale stored week on opening`
  estourou 30 s; passou isolado e no rerun completo — flake de carga, sem
  relação com esta fatia.
- `./gradlew :app:assembleDebug` verde.
- Sem dado real no diff; sem migração; sem dependência nova.

### Próximo

1. Reinstalar o APK e repetir “avalie meu treino” numa quarta/segunda: deve
   citar duração, distância e RPE do último treino e os veredictos da
   comparação, sem “número fora do contexto”.
2. Num dia ajustado, deve explicar o plano original × a prescrição (ex.:
   qualidade rebaixada para fácil por prontidão) e comparar a execução com a
   prescrição — não com o plano original.
3. Conferir que uma resposta que cite “últimas 4 semanas” ou “28 dias” passa.
4. Retomar P1-12/Ciclo 4.

## Sessão 2026-11-25 — Coach: dossiê de avaliação com o executado

**Escopo:** pedido do usuário 0 — passar ao modelo o que o motor pensou e o
que foi executado, para a IA avaliar o treino sem inventar número. Sem schema,
ciência, motor ou dependência nova.

### Causa

- O log do aparelho mostrou o modelo respondendo a “avalie meu treino” e o
  validador barrando `28` e depois `4`: o `CoachOpenContext` não recebia o
  executado e, com a sessão do dia já `DONE`, a prescrição usada era a do
  **próximo** treino (sexta), não a de hoje.

### Correção

- **Domínio:** `CoachExecution` (duração, distância, RPE, evidência e
  `SessionComparison`) em `CoachOpenContext`; `CoachOpenAnswer` gera
  `EXECUTADO` e `COMPARAÇÃO COM O PLANO` com veredictos qualitativos
  (`dentro/acima/abaixo do alvo`) e adiciona duração/distância/RPE/percentuais
  aos allow-lists. Pace/FC continuam fora da prosa e no cartão determinístico.
- **Fonte:** `CoachNextContext` ganhou `todayPrescription` e `todayExecution`.
  `RoomCoachNextSource` observa a prescrição de hoje independentemente do
  próximo treino e monta a execução a partir da atividade/execução vinculada
  (inclui conclusão manual sem corrida).
- **Fluxo aberto:** `answerOpenContent` usa `todayPrescription`/`todayExecution`
  e mantém a referência determinística.
- **Testes:** `CoachOpenAnswerTest` (fatos executados, allow-lists e ausência
  de pace/FC em prosa), `CoachViewModelTest` (payload com prescrição e
  executado) e `CoachSourceReactivityTest` (prescrição de hoje + execução
  vinculada mesmo com o próximo treino em outro dia).

### Gates

- `./gradlew check spotlessCheck` verde.
- `./gradlew :app:assembleDebug` verde.
- Sem dado real no diff; sem migração; sem dependência nova.

### Próximo

1. Instalar o APK novo e repetir “avalie meu treino” no aparelho: deve citar
   `28 min`, `4,1 km` e `RPE 6` sem cair em “número fora do contexto”, ou
   usar o fallback se o modelo inventar outro número.
2. Conferir que “o que é intervalado?” continua sem cartão de referência e
   que explicação/revisão seguem iguais.

## Sessão 2026-11-24 — Coach: timeout do free-answer e data local

**Escopo:** diagnóstico no S24 Ultra do fallback “Sem conexão com o Coach”
ao perguntar “avalie meu treino”. Sem schema, ciência, motor ou dependência
nova.

### Causa

- O aparelho estava online, o token era válido e o proxy respondia (`/health`
  200; curl dentro do aparelho 200 em 4,1 s).
- O log mostrava `D/Coach: free answer io: timeout` exatamente 25 s depois do
  envio: era o read timeout do app, não falta de rede.
- O `free-answer` tentava GLM primeiro com 15 s por modelo. Num prompt de
  avaliação, o GLM estourava, o MiMo respondia em ~24,9 s (no limite) e, quando
  o MiMo/DeepSeek também falhavam, a cadeia levava 30–60 s — o app já tinha
  desistido.

### Correção

- **Proxy:** no `free-answer`, `mimo-v2.6-flash` e `glm-5.3-flash` correm
  em paralelo e o primeiro 2xx vence (o perdedor é cancelado); se ambos
  falharem, DeepSeek/OpenRouter seguem sequenciais com o que restar. Cada
  tentativa tem 18 s (`COACH_FREE_ANSWER_TIMEOUT_MS`) e a cadeia total tem
  20 s (`COACH_FREE_ANSWER_BUDGET_MS`), abaixo dos 25 s do app. Tentativas
  usam `min(timeout por modelo, orçamento restante)` e os logs ganharam
  `elapsedMs`; `explain`/`review` mantêm a ordem e o timeout cheio.
- **App:** `CoachViewModel` passou a receber `TimeProvider` e usa
  `currentDate()` em vez de `LocalDate.now(Clock.systemUTC())`. Depois das 21h
  em America/Sao_Paulo o Coach não trata mais o dia seguinte como hoje.
- **Ajuste pós-log (25/11):** o Dokploy confirmou a corrida paralela (MiMo e
  GLM caindo juntos em 12 s, DeepSeek em 8 s); como o prompt de avaliação às
  vezes passa de 12 s, o teto por tentativa subiu para 18 s, mantendo o total
  em 20 s. No aparelho, “como corro hoje?” às 23:01 respondeu “Hoje já foi”
  (sessão de 24/11 `DONE`), confirmando a data local.
- **Testes:** proxy (`modelsForKind`, orçamento de 20 s, `UpstreamBudgetTest`
  com upstream local lento e `FreeAnswerRaceTest` provando que o GLM rápido
  vence o MiMo lento sem esperar o timeout) e VM (00:30 UTC = 21:30 local
  ainda resolve o treino de 24/11 e chama o `free-answer`).
  `OpenRouterBodyTest`, `UpstreamBudgetTest`, `FreeAnswerRaceTest` e
  `CoachViewModelTest` verdes.

### Gates

- `./gradlew check spotlessCheck` verde (inclui detekt, lint, Kover e parser
  FIT 93,01% de branches).
- `./gradlew :app:assembleDebug` verde.
- `./gradlew -p infra/coach-proxy test` verde.
- Sem dado real no diff; sem migração; sem dependência nova.

### Próximo

1. Redeploy do proxy no Dokploy com os novos defaults e validar no aparelho
   “avalie meu treino” (deve responder por MiMo/GLM em paralelo ou cair no
   fallback em ≤20 s, nunca no timeout de 25 s); conferir `elapsedMs` e o
   modelo servido no log.
2. Revalidar a virada de dia no Coach depois das 21h em America/Sao_Paulo.
3. Retomar a validação do `SYSTEM_FREE_ANSWER`/consentimento v2 (sessão
   anterior) e P1-12.

## Sessão 2026-11-24 — Lembrete fiel ao dia + Coach com conversa aberta

**Escopo:** 2 pedidos do usuário 0: (1) notificação não pode divergir do
treino ajustado por prontidão; (2) dar mais liberdade ao Coach sem inventar
número, treino ou diagnóstico. ADRs 0063/0064. Sem schema, ciência, motor ou
dependência nova.

### Concluído — notificação = autoridade do dia

- **Causa:** o worker das 07:00 lia `WeeklyPlan.sessions`; o Hoje altera o dia
  em `DailyPrescription`. O usuário recebeu "40 min intervalado" e o app abriu
  um treino fácil.
- **Worker:** `ReminderWorker` → `WorkoutReminderResolver` →
  `RefreshTodayPrescription`/`GetTodayDecision` com perfil, prontidão, carga,
  calor e recuperação. A notificação usa `DailyPrescription.title`,
  `prescribedDurationMin` e `rationale`; quando difere do plano, o corpo diz
  "Ajustado para hoje". Prova vence e cancela o lembrete de treino.
- **App inteiro:** `TodayPrescriptionSync` observa check-in, métricas,
  atividades, execuções, perfil, semana e provas no escopo do app e reavalia o
  dia append-only; Hoje/Coach/notificação leem a mesma decisão sem esperar uma
  tela específica. `WorkoutReminderSync` reescreve a notificação ativa em
  silêncio (`setOnlyAlertOnce` + `setSilent`) ou cancela em descanso/prova/
  `DONE`/`CLOSED`; notificação dispensada não volta.
- **Copy do check-in:** o lembrete das 18:00 não promete mais "ajustar o
  treino de amanhã" (a prontidão é do dia); agora diz que o check-in ajusta a
  leitura da prontidão. O worker de check-in também não cancela mais o
  lembrete de treino quando não há check-in pendente.
- **Testes:** `ReminderContentTest` (prescrição ajustada, REST, copy sem
  plano), `ReminderNotifierTest` (update ativo, não recria dispensada, cancel),
  `ReminderWorkerTest` (07:00 usa o dia ajustado e o worker de check-in não
  cancela o lembrete de treino), `WorkoutReminderSyncTest` (reescrita e
  cancelamento) e `TodayPrescriptionSyncTest` (check-in novo gera versão sem
  abrir o Hoje).

### Concluído — Coach: fatos fechados, conversa aberta (ADR 0063)

- **Parser:** `ASK_COACHING` para dúvidas de corrida fora das intents fixas;
  perguntas sobre pace/FC/ritmo deixam de cair em `OUT_OF_SCOPE` (a resposta
  continua sem dígitos de pace/FC); diagnóstico, nutrição, musculação e pedido
  de plano novo seguem bloqueados localmente antes da rede.
- **Payload:** `free-answer` passa a levar a pergunta sanitizada (`question`) e
  um dossiê do motor (semana, prescrição do dia, prontidão/sono/check-in,
  última semana fechada e rollup de 4 semanas). `CoachOpenAnswer` monta os
  fatos e os allow-lists de minutos, percentuais, distâncias e contagens.
- **Validador:** `allowedCounts` barra contagem sem unidade fora dos fatos
  ("9 treinos"); seguem barrados pace/bpm, número/percentual/distância fora do
  contexto, verbo de prescrição com número/estrutura, código interno, léxico
  médico e promessa de memória. Inválido → fallback falado, não persiste.
- **Referência do motor:** o cartão determinístico só acompanha respostas de
  sessão/como correr (`ASK_SESSION`/`ASK_HOW_TO_RUN`) ou respostas abertas que
  realmente citem pace/ritmo/FC/zona/esforço/treino de hoje. Definições
  genéricas ("o que é intervalado?") não carregam mais o pace/FC do dia.
- **Fallback de sessão:** quando o modelo falha, o texto determinístico de um
  dia ajustado usa o rationale da **prescrição** (`Hoje: fácil, 28 min.
  Motivo: ...`), não a estrutura do plano original; e evita "Hoje tem Hoje é
  fácil". Assim o fallback não prescreve 5 × 3 min num dia que virou fácil.
- **Consentimento v2:** a copy agora diz que a IA responde as perguntas
  digitadas e envia um resumo do treino, da prontidão e o texto; um
  consentimento antigo (só resumo) exige novo aceite. Proxy continua stateless
  e sem log de payload.
- **Proxy:** `SYSTEM_FREE_ANSWER` responde à `question` usando só o dossiê e
  proíbe número/diagnóstico/prescrição. **Redeploy do Dokploy pendente.**
- **Testes:** parser (pace/dia, dúvidas abertas, afirmação fora do tema),
  validador (`allowedCounts`), `CoachOpenAnswer`, `CoachApi`/payload,
  `CoachConsentStore` (v1→v2), VM (aberta com pergunta/fatos, contagem
  inventada cai sem gravar, falha de rede, referência condicional) e
  `CoachScreenTest` (copy). `CoachReferencePolicyTest` cobre a decisão de
  anexar ou não o cartão do motor; `CoachSessionAnswerTest` cobre o fallback
  de dia ajustado (sem a estrutura planejada) e o de dia mantido (com a
  estrutura).

### Gates

- `./gradlew check` verde (domain + data + app; inclui detekt, lint, testes e
  `koverVerify`).
- `./gradlew :core:domain:test` / `:app:testDebugUnitTest` /
  `:core:data:testDebugUnitTest` verdes.
- `./gradlew -p infra/coach-proxy test` verde.
- `./gradlew :app:assembleDebug` + `spotlessCheck` verdes.
- `TodayViewModelPersistTest` (flake conhecido sob carga) teve o timeout dos
  awaits elevado de 5 s para 10 s e a espera do upgrade para 30 s. Ele passou
  isolado e em execuções completas do `check`; em uma reexecução sob carga
  ainda estourou o timeout, sem tocar nos arquivos desta sessão.
- Sem dado real no diff; sem migração; sem dependência nova.

### Próximo

1. Redeploy do proxy no Dokploy com o `SYSTEM_FREE_ANSWER` novo e validar no
   S24 Ultra: pergunta aberta ("o que é fartlek?"), pergunta de pace/FC pelo
   cartão, contagem inventada caindo no fallback e recusa médica local.
2. Testar no aparelho o lembrete das 07:00 com treino ajustado, a atualização
   silenciosa depois do check-in e o cancelamento ao concluir/pular/descansar.
3. Revalidar consentimento v2: usuário antigo vê o convite de novo; revogar
   apaga a memória e não chama o proxy.

## Sessão 2026-11-24 — Quatro traçados da rota (P3-11, ADR 0062)

**Escopo:** pedido do usuário 0 — escolher entre estilos de traçado no
Story Studio, no vídeo, na arte transparente, na foto e no pôster. Sem
mudança de ciência, timeline, métricas, export ou permissões.

### Concluído

- **Domínio:** `StoryRouteStroke` (`SOLID`, `NEON`, `DASHED`, `DOTTED`)
  em `core:domain`; `StoryRecipe.routeStroke` e `ArtRecipe.routeStroke`
  com default `SOLID`; `ArtRecipe.toStoryRecipe()` repassa o valor.
- **Persistência:** `StoryRecipeCodec` v2 e `ArtRecipeCodec` v3,
  tolerantes; v1/v2 decodificam como `SOLID`, enum desconhecido cai em
  `SOLID` e o payload do worker continua abaixo de 2 KB.
- **Vídeo:** `StoryRoutePainter` aplica o padrão na casca, base e trecho
  percorrido; tracejado/pontilhado não deixam casca contínua; neon
  ilumina só o trecho percorrido; a fase continua entre runs de zona.
- **Arte/foto:** `StoryArtRenderer` aplica o mesmo padrão na casca e na
  linha; neon ganha halo mais largo; marcadores e início/fim intactos.
- **Prévia/offline:** sem mapa, a base da rota passou de `border` para
  `textTertiary` (alpha 220), então o estilo escolhido aparece na prévia
  fixa e no fallback offline; com mapa, a base continua `mapBaseRoute`.
- **Pôster:** `StoryPosterRenderer` mantém a composição sólida; neon
  ganha halo extra; tracejado/pontilhado desenham casca + linha com o
  mesmo `PathEffect`, sem halo contínuo.
- **UI:** card “ROTA · Traçado” na aba Vídeo e seção “ESTILO DO
  TRAÇADO” na Arte, 4 pills de 48 dp, tags `story-route-stroke-*` e
  `art-route-stroke-*`, TalkBack com estado selecionado.
- **Correção pós-teste:** o callback `onRouteStroke` não era repassado do
  `StoryStudioActions` para o `StoryStudioSheet`; os chips do vídeo
  ficavam inertes enquanto a Arte funcionava. O repasse foi corrigido e
  ganhou teste de regressão no `ActivityDetailScreenTest`.
- **Docs:** ADR 0062, `DECISIONS` (1,93), `PRD_ARTE_PNG_ROTA` (emenda),
  `DESIGN_SYSTEM`, `ROADMAP` (P3-11) e esta sessão.
- **Testes/goldens:** domínio, codecs/stores, ViewModel, UI e renderers;
  `Bitmap.sameAs` prova que os quatro estilos desenham pixels distintos.
  Novos goldens: `art-png-4x5-{neon,dashed,dotted}.png`,
  `art-photo-4x5-dashed.png`, `story-map-dashed-dark.png` e
  `story-studio-route-strokes-dark.png`; `story-studio-*` e
  `story-frame-*` sem mapa regravados com a base mais clara.

### Gates (isolados, sem combinar sob carga)

- `./gradlew :core:domain:test` verde (1.317 testes, 0 falhas).
- `./gradlew :app:testDebugUnitTest` verde (1.518 testes, 0 falhas).
- `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` verde;
  `... "*StoryStudioScreenshotTest"` e `... "*StoryFrameScreenshotTest"`
  verdes em execuções separadas.
- `./gradlew :app:assembleDebug`, `:app:detekt` e `:core:domain:detekt`
  verdes; `./gradlew spotlessApply && ./gradlew spotlessCheck` verdes.
- `./gradlew :app:koverVerify --rerun-tasks` verde (app **81,83%** de
  linhas; sem queda).
- Nenhum dado real no diff; nenhuma dependência nova; nenhuma migração.

### Próximo

1. Validar no S24 Ultra: quatro estilos no vídeo sobre mapa, na arte
   transparente, na foto e no pôster; legibilidade de tracejado/pontilhado
   e sutileza do neon após reencode do Instagram.
2. Se o neon ficar apagado no reencode, ajustar alpha/largura do halo em
   uma constante e revalidar o golden.
3. Seguir o checklist de aparelho pendente da P3-08/P3-10.

## Sessão 2026-11-24 — Prévia fixa na aba Vídeo (P3-10)

**Escopo:** pedido do usuário 0 — a prévia do vídeo segue o modelo da
prévia da arte (fixa no topo, controles rolando). Sem mudança de receita,
render, export ou comportamento.

### Concluído

- **`StoryStudioSheet`:** aba Vídeo reestruturada como a Arte —
  `StoryPreviewCard` fixo no topo + coluna de controles com
  `videoScroll` (`story-video-scroll`); `StoryVideoContent` passa a ter
  só os cards e o CTA. Altura da imagem adaptativa
  (40% da área, 120–300 dp), mesmo modelo da arte, para telas curtas e
  fonte 200%.
- **Detalhe de teste:** `StoryStudioContentTest` passa a rodar em
  `w393dp-h852dp` (viewport realista; o default minúsculo deixava a
  coluna de scroll sem altura e o gesto de retorno não andava).
- **Testes:** prévia fixa visível após scroll (espelho do teste da
  arte); segmento e suíte do vídeo intactos. Goldens
  `story-studio-*-extras-*` regravados e revisados (prévia fixa +
  início dos controles).
- **Gates (isolados, sem combinar sob carga):**
  - `./gradlew :core:domain:test` + `:app:testDebugUnitTest` verdes
    (app 1.501 testes, 0 falhas).
  - `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` verde e
    `... --tests "*StoryStudioScreenshotTest"` verde em separado.
  - `./gradlew :app:assembleDebug`, `./gradlew :app:detekt`,
    `./gradlew spotlessApply && ./gradlew spotlessCheck` verdes.
  - `./gradlew :app:koverVerify --rerun-tasks` verde (app **81,83%** de
    linhas, gate ≥78%; sem queda).
- Nenhum dado real no diff; NOTICE OFL intacto.

### Próximo

1. Validação no aparelho (S24 Ultra): prévia do vídeo fixa ao rolar,
   segmento some/volta, controles 200%/360 dp.
2. Checklists de aparelho pendentes da P3-08/P3-09.

## Sessão 2026-11-24 — Crash da prévia + alcance do nudge (P3-09)

**Escopo:** 2 achados do teste no aparelho (S24 Ultra): crash ao ajustar
os extras + extras sem alcançar a borda direita. Sem mudança de ciência,
persistência, export ou ciclo de vida.

### Concluído

- **Crash pego no aparelho via adb** (`dumpsys dropbox`, 2 quedas 08:40 e
  09:30, mesmo stack): `Canvas: trying to use a recycled bitmap` no
  `BitmapPainter` — o `produceState` da prévia reciclava o bitmap
  `Ready` em exibição na thread Default enquanto o Compose ainda o
  desenhava. Toque rápido nos nudges (para levar os extras à direita)
  reiniciava a prévia e acertava a corrida. Auditoria de todos os
  `recycle()` do app: só aquele ponto entregava bitmap ao Compose; os
  demais são locais (render, loader, importer, export) e seguros.
- **Fix:** removido o `recycle()` do bitmap em exibição (GC recolhe os
  ~1,5 MB da prévia 540); mantido o `recycle()` da foto local, consumida
  de forma síncrona pelo render. Teste de cenário (15 nudges com foto →
  prévia `Ready`, sem crash); a JVM não reproduz a corrida da GPU, então
  a prova real é no aparelho.
- **Nudge até ±1:** o teto ±0,5 travava blocos estreitos ~130 px antes da
  borda (extras precisavam de ~0,59). `ArtOffset` MIN/MAX agora ±1; o
  clamp box-aware contra a região livre continua garantindo on-screen e
  o valor persistido segue sendo o efetivo. Testes atualizados
  (`ArtLayoutTest`, fallback do codec 0.9→1.5) + teste do extras
  encostando em 1048.
- **Gates (isolados, sem combinar sob carga):**
  - `./gradlew :core:domain:test` verde (1.314 testes, 0 falhas).
  - `./gradlew :app:testDebugUnitTest` verde (1.500 testes, 0 falhas).
  - `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` verde e
    `... --tests "*StoryStudioScreenshotTest"` verde em separado.
  - `./gradlew :app:assembleDebug`, `./gradlew :app:detekt`,
    `./gradlew spotlessApply && ./gradlew spotlessCheck` verdes.
  - `./gradlew :app:koverVerify --rerun-tasks` verde (app **81,82%** de
    linhas, gate ≥78%; sem queda).
- Nenhum golden regravado (geometria inalterada); nenhum dado real no
  diff; NOTICE OFL intacto.

### Próximo

1. Reinstalar no S24 Ultra e repetir o gesto que crashava (ajuste rápido
   dos extras com foto) + levar extras/HR/data até a borda direita.
2. Seguir o checklist de aparelho pendente da P3-08.

## Sessão 2026-11-24 — Arte com foto: ajustes pós-aparelho (P3-08)

**Escopo:** 5 ajustes pedidos pelo usuário 0 após teste no celular. Sem
mudança de ciência, persistência, export ou ciclo de vida.

### Concluído

- **Segmento Vídeo|Arte esconde ao rolar:** `StoryStudioContent` hoista
  `videoScroll`/`artScroll` (reset na troca de aba, como antes), envolve o
  `StudioTabSegment` em `AnimatedVisibility` (expand/shrink + fade) visível
  só no topo (`!canScrollBackward`) e passa o scroll para o
  `ArtStudioContent`. Tag `story-tab-segment` + `story-video-scroll`.
- **Rota menor no Topo/Base (4:5 e 9:16):** `ArtLayoutSpec.MAX_ROUTE_SIDE`
  = 640 design px; o quadrado passa a `min(largura, livre, 640)`. 1:1 segue
  limitado pela altura (~370–450) e não muda. Frames congelados
  atualizados + teste do cap por formato.
- **Margem inferior maior:** `ArtLayoutSpec.BOTTOM_MARGIN` = 150 (era a
  `MARGIN` 88 embaixo); 9:16 Photo mantém 340 da UI do story. Safe area e
  testes atualizados.
- **Clamp livre para posicionar:** nudge/effectiveOffset passam a usar a
  região livre (`NUDGE_MARGIN` = 32 do canvas), não mais a safe area; os
  templates continuam dentro da safe area. Teste do clamp reescrito (bloco
  passa da antiga borda 992; rota encosta em 1048/1318).
- **Salvar JPG/PNG com confirmação:** `SnackbarHost` na aba Arte repete o
  `Done` (“JPG/PNG salvo em Pictures/MeuCoach.”), o `Error` e o `Stale`
  onde o usuário está olhando — o texto inline existia, mas ficava abaixo
  da dobra. Inline mantido (tags) + 3 testes de snackbar.
- **Testes (TDD):** spec (3), engine (frames + clamp + cap + margens),
  VM nudge intacto, UI (segmento nas 2 abas + 3 snackbars + ajustes nos
  asserts por tag). Goldens regravados e revisados: `art-png-*`,
  `art-photo-*`, `art-studio-tab-*` (foto some o segmento por scroll
  determinístico do teste de captura).
- **Detalhe de teste:** `swipeDown()` sem args começa no topo do nó — no
  root cai no chrome fixo e não rola; gesticular na coluna rolável
  (`story-video-scroll`) resolveu. Registrado no teste via loop até o
  segmento voltar (com teto).

### Gates (isolados, sem combinar sob carga)

- `./gradlew :core:domain:test` verde (1.314 testes, 0 falhas).
- `./gradlew :app:testDebugUnitTest` verde (1.498 testes, 0 falhas).
- `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` verde (goldens
  regravados) e `... --tests "*StoryStudioScreenshotTest"` verde separado.
- `./gradlew :app:assembleDebug`, `./gradlew :app:detekt`,
  `./gradlew spotlessApply && ./gradlew spotlessCheck` verdes.
- `./gradlew :app:koverVerify --rerun-tasks` verde (app **81,82%** de
  linhas, gate ≥78%; subiu de 81,44%).
- Nenhum dado real no diff; NOTICE OFL intacto.

### Próximo

1. Validação no aparelho pelo usuário 0 (S24 Ultra): segmento, rota
   Topo/Base 4:5/9:16, margens, posicionamento livre, snackbar do Salvar.
2. Ajustar os valores (640/150/32) se o aparelho pedir — é uma constante
   por item.

## Sessão 2026-11-24 — Arte com Foto F8 (docs/DoD e validação)

**Escopo:** somente a fatia F8 do PRD v0.3/ADR 0061. Sem mudança de
comportamento, renderer, UI, codecs, cache/reuso ou lifecycle. Nenhum
código de produção ou teste foi alterado; nenhum golden foi regravado.

### Concluído

- **Docs revisados e fechados:** `PROGRESS` (esta sessão), `ROADMAP`
  (P3-07 concluída, v1.72), `DECISIONS` (revisão 1.89, ADR 0061 como
  implementado). `DESIGN_SYSTEM` §4.1 já normatiza scrim 58%
  (alpha 148, raio 48, padding 36), safe area 9:16 Photo (250/340/88),
  escala 80–130% e crop acessível — conferido contra o PRD §5.3–§5.4 e
  o ADR 0061 §2.4–§2.5, sem divergência real; nenhum edit necessário.
- **DoD do PRD §9 conferido item a item** (estado abaixo). Todos os
  itens de código/teste verdes; só a validação física no aparelho fica
  como checklist explícito para o usuário 0 — nenhuma validação física
  foi simulada.
- **Gates finais rodados isolados, sem combinar sob carga** (cada
  invocação separada):
  - `./gradlew :core:domain:test` verde (1.311 testes, 0 falhas).
  - `./gradlew :app:testDebugUnitTest` verde (1.492 testes, 0 falhas).
  - `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` verde e
    `... --tests "*StoryStudioScreenshotTest"` verde em execução
    separada.
  - `./gradlew :app:assembleDebug`, `./gradlew :app:detekt` e
    `./gradlew spotlessApply && ./gradlew spotlessCheck` verdes
    (spotless sem alterações).
  - `./gradlew :app:koverVerify` verde (app 81,44% de linhas, gate
    ≥78%; sem queda nesta sessão, que não tocou em código).
- **Goldens:** nenhum golden do renderer ou da UI foi alterado ou
  regravado. Goldens da feature (intactos): `art-photo-4x5`,
  `art-photo-1x1`, `art-photo-9x16`, `art-png-4x5-center`,
  `art-png-4x5-bottom`, `art-png-4x5/1x1/9x16-default`,
  `art-png-4x5-customized`, `art-studio-tab-photo-*` (dark, light,
  9x16, narrow-200).

### DoD do PRD §9 — estado

- [x] `assembleDebug`, `check` (unit + Roborazzi isolados),
  `spotlessCheck`, `koverVerify` e lint/detekt verdes.
- [x] `verifyRoborazziDebug --tests "*Art*"` verde: transparentes do
  ADR 0060 intactos + `art-photo-4x5/1x1/9x16` + templates + 80/100/130
  + `art-studio-tab-photo-*`; `*StoryStudioScreenshotTest*` verde em
  separado.
- [x] F1–F8 concluídas; ADR 0061 aceito e implementado; `DESIGN_SYSTEM`
  com scrim/safe area (sem divergência).
- [x] PHOTO exporta JPG 1080 (`JPG_QUALITY = 92`, `writeJpg`, MIME
  `image/jpeg` via `publishJpg`) com foto + scrim + blocos; TRANSPARENT
  sem regressão (alpha 0 por pixel, `writePng` inalterado).
- [x] TOP/100/offset 0/TRANSPARENT preserva os goldens do ADR 0060;
  CENTER/BOTTOM sem sobreposição em 80/100/130 (`ArtLayoutEngineTest`:
  3 formatos × 3 templates × 80/100/130).
- [x] `Paint.hasGlyph`/`tnum` intactos nas 6 fontes; data “24 out 2026”
  inalterada.
- [x] UI: prévia fixa, 360 dp, 200%, TalkBack, crop acessível
  (setas/zoom/48 dp), aviso de contraste sobre o composto, copy
  JPG/PNG, CTA share/save por modo, 48 dp (`ArtStudioContentTest` +
  goldens `art-studio-tab-photo-*`).
- [x] Foto: EXIF 8 orientações (`ExifOrientationTest`), 1 por atividade,
  import atômico (tmp → valida → rename → apaga antiga), troca/remoção
  com confirmação, toggle Transparente mantém em espera, reset
  (`DataResetCoordinator` + `clear()` + `invalidate()`), deleteActivity
  (foto + invalidação, best-effort), órfãos no startup
  (`ArtPhotoStartupSweeper`, >24 h, nunca apaga referenciada), cache
  PNG+JPG podado em 8.
- [x] Android 12+ (API 31+): PhotoPicker sem permissão; MediaStore
  `Pictures/MeuCoach`; sem `WRITE_EXTERNAL_STORAGE` no código;
  `allowBackup="false"`.
- [x] Vídeo, capa, pôster e arte transparente sem regressão (suíte do
  app + goldens intactos).
- [ ] Validado no S24 Ultra + emulador API 31 + low-RAM — **pendente**,
  checklist abaixo para o usuário 0.
- [x] `PROGRESS`, `ROADMAP` e `DECISIONS` atualizados; `DESIGN_SYSTEM`
  conferido sem divergência; nenhum dado/foto real no diff; NOTICE OFL
  intacto (`notice_art_fonts.txt` no APK e no repo).

### Pendências de aparelho (usuário 0 — não simuladas)

- [ ] Picker real do sistema numa corrida (S24 Ultra + emulador API 31).
- [ ] Import de foto 12 MP: tempo, memória e downsample ≤3072.
- [ ] Preview 540 e export JPG 1080 no aparelho.
- [ ] Reset total limpando `files/art_photo/` + `cache/art` + exporter.
- [ ] `deleteActivity` apagando metadata + foto da atividade.
- [ ] 200% de fonte / largura 360 dp na aba Arte com foto.
- [ ] Scrim 58% sobre céu claro e safe area 9:16 Photo no Instagram.

### Próximo

1. Validação física no aparelho pelo usuário 0 (checklist acima).
2. Próxima feature fora de P3-07 a definir (P3-07 encerrada).

## Sessão 2026-11-24 — Arte com Foto F7 (limpeza e ciclo de vida)

**Escopo:** somente a fatia F7 do PRD v0.3/ADR 0061. Sem F8, sem validação
visual/memória no aparelho, sem mudanças no renderer transparente/PHOTO,
goldens, UI do Studio além do lifecycle, codecs F2/F3, migração de banco ou
dependência nova.

### Concluído

- **`ArtPhotoStore.clear()`:** apaga `files/art_photo/` sob o mutex, com
  retorno booleano para o `failedCleanups` do reset; diretório ausente é
  sucesso.
- **`DataResetCoordinator`:** injeta `ArtPhotoStore` e `ArtPngExporter`; no
  reset limpa `files/art_photo/`, `cache/art` (PNG/JPG/tmp) e o estado do
  exporter, além do `meucoach_art` já existente; cada limpeza em bloco
  `cleanup(...)` próprio com falha agregada. `meucoach_story` segue com a
  limpeza existente do reset total (decisão registrada: o “não toca em
  story” do PRD vale para o reset só-de-arte; o apagar-tudo continua
  limpando as duas receitas).
- **`deleteActivity`:** após o delete do banco retornar sucesso, remove
  metadata + foto da atividade via `ArtPhotoStore.remove(activityId)` e
  invalida o exporter; falha de arquivo é best-effort (log + varredura de
  órfãos) e nunca derruba o delete; delete com falha preserva a foto e não
  invalida.
- **Varredura no startup:** `ArtPhotoStartupSweeper` testável delegando a
  `ArtPhotoStore.sweepOrphans()` (`.tmp` + `.jpg` órfãos >24 h, nunca apaga
  referenciada); `MeuCoachApplication` chama via `applicationScope` com
  `runCatching`, sem bloquear a main.
- **Invalidação do exporter:** `ArtPngExporter.invalidate()` com default
  no-op para fakes; `CanvasArtPngExporter` limpa
  `lastKey/lastUri/lastFile` e apaga `cache/art`; chamada no reset e no
  delete; após invalidar, um Compartilhar da mesma receita regenera
  (`reused=false`, novo URI).
- **Toggle/Remover (sem refazer F5):** testes garantem Toggle Transparente
  mantém metadata+arquivo em espera, Remover apaga arquivo+metadata e volta
  a transparente, `resetArtRecipe` limpa estilo + foto atual (sem tocar em
  outra atividade), delete apaga só a foto daquela atividade e reset total
  apaga todas + cache.
- **Testes (TDD):** `DataResetCoordinatorTest` (semeia `art_photo` + metadata,
  `cache/art` com PNG/JPG/.tmp, `meucoach_art`/`meucoach_story`; após reset
  `art_photo`/`cache/art` não existem, exporter invalidado, `ArtRecipe`
  default, `StoryRecipe` default, sem `failedCleanups`; + falha agregada do
  exporter), `ArtPhotoStoreTest` (`clear()` + órfãos), `ArtPngExportTest`
  (invalidar → regenera, `cache/art` limpo),
  `ActivityDetailViewModelArtPhotoTest` (delete remove só a atividade +
  invalida; delete com falha preserva + não invalida; remover sem metadata
  órfã; reset só a atividade atual), `ArtPhotoStartupSweeperTest`. Só
  bitmaps sintéticos; nenhuma foto/dado real.

### Gates

- `./gradlew :core:domain:test` verde.
- `./gradlew :app:testDebugUnitTest` verde (1.492 testes, 0 falhas).
- `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` verde e
  `... --tests "*StoryStudioScreenshotTest"` verde em execução separada.
- `./gradlew :app:assembleDebug`, `./gradlew :app:detekt` e
  `./gradlew spotlessApply && ./gradlew spotlessCheck` verdes (baseline do
  detekt atualizado para os 2 novos parâmetros do reset).
- `./gradlew :app:koverVerify` verde (gate ≥78%).
- Goldens: nenhum golden do renderer ou da UI foi alterado/regravado.
- Flakes conhecidos não falharam nesta sessão.

### Próximo

1. **F8** — docs/DoD e validação no S24 Ultra + API 31 + low-RAM.

## Sessão 2026-11-24 — Arte com Foto F6 (export/share JPG)

**Escopo:** somente a fatia F6 do PRD v0.3/ADR 0061. Sem
`DataResetCoordinator`, `deleteActivity`, varredura de órfãos ou invalidação do
exporter (F7); sem mudanças no renderer transparente, codecs F2/F3 ou UI.

### Concluído

- **`GalleryImagePublisher`:** novo `publishJpg` (`image/jpeg`) ao lado de
  `publish` (`image/png`), com `publish(file, mime)` compartilhado:
  `Pictures/MeuCoach`, `IS_PENDING` e remoção da linha pendente em falha, sem
  permissão (API 31+).
- **`StoryFileNames.artPhoto`:** `…-arte-foto-4x5.jpg` (e 1x1/9x16), sem
  colidir com `art` transparente nem com o pôster.
- **`CanvasArtPngExporter` (PNG/JPG):** em PHOTO carrega o crop no alvo 1080 via
  `ArtPhotoLoader`, renderiza com `StoryArtRenderer.writeJpg` (q92) e recicla o
  bitmap da foto no `finally`; o renderer continua sem reciclar bitmaps. Em
  TRANSPARENTE o `writePng`/`StoryFileNames.art` permanecem inalterados.
  `ArtExportKey` normaliza `photo=null` quando `background=TRANSPARENT`, então
  foto em espera não invalida o PNG. Reuso de Compartilhar só com key igual,
  arquivo de cache existente, URI MediaStore abrindo e foto referenciada
  existente; qualquer falha regenera. O exporter recebe a receita corrente da
  VM e, se ela mudou durante o render, descarta o arquivo e retorna
  `ArtPngExport.Stale` antes de criar linha no MediaStore. Salvar ignora o
  reuso e publica nova cópia. Cache `cache/art` poda PNG+JPG em 8 arquivos,
  ignora `.tmp` e preserva o arquivo reutilizável.
- **ViewModel:** o stub PHOTO da F5 foi substituído pelo export real; a VM passa
  `currentRecipe` para a checagem pré-publicação, mantém
  `Exporting/Done/Error/Stale`, `lastArtExport`/retry e `consumeArtShare` uma
  vez, e `artSaveAsDefault` continua salvando apenas o estilo (o
  `ArtRecipeStore` normaliza foto/background).
- **Testes (TDD):** `ArtPngExportTest` ampliado (publishJpg MIME/galeria,
  limpeza de pendente em PNG/JPG, JPG 1080, reuso JPG, regeneração por
  foto/layout/escala/formato/plano, cache/URI/foto ausentes, stale antes de
  publicar, foto em espera no PNG, Salvar sempre novo, poda PNG+JPG em 8),
  `StoryFileNamesTest` com `artPhoto` e
  `ActivityDetailViewModelArtPhotoTest` com save/share/retry/stale em PHOTO e
  estilo somente. Transparente continua coberto por
  `ActivityDetailViewModelTest`.
- **Goldens:** nenhum golden do renderer ou da UI foi alterado/regravado;
  `art-photo-*`, `art-studio-tab-photo-*` e transparentes do ADR 0060
  permanecem intactos.
- **Nota de escopo:** “reset limpa cache/art” permanece na F7
  (`DataResetCoordinator` + invalidação do exporter); a F6 entrega apenas a
  poda do cache depois de publicar, conforme a ordem das fatias do PRD.

### Gates

- `./gradlew :core:domain:test` verde (1.311 testes, 0 falhas).
- `./gradlew :app:testDebugUnitTest` verde (1.481 testes, 0 falhas;
  `TodayViewModelPersistTest` e `StoryStudioContentTest.describes the preview`
  não falharam nesta sessão).
- `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` verde e
  `... --tests "*StoryStudioScreenshotTest"` verde em execução separada.
- `./gradlew :app:assembleDebug`, `./gradlew :app:detekt` e
  `./gradlew spotlessApply && ./gradlew spotlessCheck` verdes.
- `./gradlew :app:koverVerify` verde (app 79,38% de linhas, gate ≥78%).
- Nenhuma foto ou dado real no diff; só bitmaps sintéticos.

### Próximo

1. **F7** — ciclo de vida: `DataResetCoordinator` limpa `files/art_photo/`,
   `cache/art` e invalida o exporter; `deleteActivity` apaga metadata/foto;
   toggle/remover; órfãos no startup; testes de privacidade.
2. **F8** — docs/DoD e validação no S24 Ultra + API 31 + low-RAM.

## Sessão 2026-11-24 — Arte com Foto F5 (UI Studio)

**Escopo:** somente a fatia F5 do PRD v0.3/ADR 0061. Sem publishJpg/cache/reuso JPG (F6),
sem DataResetCoordinator/deleteActivity/sweep (F7) e sem mudanças no renderer transparente.

### Concluído

- **ViewModel (`ActivityDetailViewModel` + `ActivityDetailViewModelArtPhoto.kt`):**
  `selectBackground`, `selectTemplate`, `selectBlock`, `nudgeBlock` (passo 2% com
  clamp efetivo via `ArtLayoutEngine.effectiveOffset`), `setTextScale` (80–130 passo 5),
  `pickPhoto` (PhotoPicker, cancel no-op, import atômico via `ArtPhotoImporter`),
  `openCrop`/`updateCrop`/`applyCrop`/`cancelCrop`/`centerCropFocus`/`frameCrop`,
  `requestRemovePhoto`/`cancelRemovePhoto`/`removePhoto` (confirmação) e
  `resetArtRecipe` (limpa estilo + foto da atividade). Estilo (`ArtRecipeStore`) e foto
  (`ArtPhotoStore`) combinados em `artRecipe` efetiva; foto nunca salva no store de estilo.
  Snapshot carregado ao abrir; `missingPhoto` cai para transparente com aviso único, sem crash.
  Import/crop/remoção com `artPhotoBusy`/`artPhotoError`/retry, serializados pelo mutex do store.
  Zoom limitado para crop ≥540 px; avisos <1080 (suave) e <540 (forte). Toggle Transparente
  mantém a foto em espera; PHOTO sem foto fica transitório (não persiste) com CTA desabilitado.
- **Export F5 (interino):** `exportArt` em PHOTO curto-circuita para o erro neutro
  ("Não foi possível gerar a imagem da arte. Tente novamente."); o publish JPG real,
  cache/reuso e `StoryFileNames.artPhoto` ficam para F6. Labels/confirmations já condicionais
  ("Salvar JPG"/"Salvar PNG", "JPG salvo..."/"PNG salvo..."). Sem contradição bloqueante:
  a UI F5 não exige publish JPG para passar nos gates.
- **Motor:** `ArtLayoutEngine.effectiveOffset` (base vs candidato, clamp box-aware + safe area;
  offset persistido já é efetivo) e `ArtLayoutTextFactory.fromPlan` (mesmas linhas do renderer).
  `ArtContrast.photoWarning`/`photoTextWarning` sobre o composto scrim 58% (copy orienta
  trocar cor/mover bloco). `StoryMessages.ART_EXPORT_FAILED` neutro. Aba "Arte" (tag Mantida).
- **UI (`ArtStudioContent`):** toggle Transparente|Foto (48 dp, selectableGroup), card Foto
  (thumbnail via `ArtPhotoLoader` 540, Escolher/Trocar/Remover/Ajustar, vazio
  "Escolha uma foto para o fundo", confirmação "Remover a foto? A arte volta ao fundo
  transparente.", busy/error/retry, missing + quality warnings), card Posição sempre visível
  (3 templates RadioButton, 4 chips, 4 nudges "Mover distância para cima" etc. 48 dp),
  card Tamanho do texto (stepper − 100% + 80–130 passo 5, label falado), crop em tela cheia
  (prévia 540, setas 2%, zoom ±0,1, Centralizar/Enquadrar, Cancelar/Aplicar 48 dp TalkBack),
  prévia fixa com foto (loader 540 + `StoryArtRenderer`, checker só em transparente,
  contentDescription com modo/template/escala), copy "Arte: transparente (PNG) ou com sua
  foto (JPG).", "Salvar como padrão salva só o estilo; a foto fica na atividade.",
  CTAs desabilitados sem rota, em busy/export ou PHOTO sem foto; controles de receita
  desabilitados em busy/export. Picker `PickVisualMedia` sem permissão.
- **Testes (TDD):** `ActivityDetailViewModelArtPhotoTest` (13: import/troca/remove, toggle com
  espera, PHOTO sem foto transitório, estilo×foto, missingPhoto+aviso único, crop open/update/apply,
  nudge clamp efetivo, escala, export PHOTO neutro), `ArtStudioContentTest` +17 (toggle,
  cards por modo, empty/error, confirmação, nudge clamp, stepper, crop, JPG/PNG,
  contentDescription, 48 dp), `ArtLayoutEngineTest` +2 (effective clamp), `ArtContrastTest` +2
  (photo scrim). `StoryStudioContentTest.describes the preview` com `waitUntil` (flake sob carga).
- **Goldens:** transparentes do renderer intactos (`art-png-*`, `art-photo-*`). Abas regravadas
  intencionalmente (`art-studio-tab-*`, `art-studio-colors-light`, `story-studio-*-extras`)
  pelo novo chrome (toggle/cards + "Arte"). Novos `art-studio-tab-photo-*`
  (dark/light/9x16/narrow-200) com foto sintética. Revisados no record (sem foto real).

### Gates

- `./gradlew :core:domain:test` verde.
- `./gradlew :app:testDebugUnitTest` verde (1.458+ testes; flake `StoryStudioContentTest.describes
  the preview` sob carga corrigido com `waitUntil`; `TodayViewModelPersistTest` não falhou).
- `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` verde; `...StoryStudioScreenshotTest`
  verde separado (combinado sob carga flaka; gates rodados isolados).
- `./gradlew :app:assembleDebug`, `./gradlew :app:detekt`, `./gradlew spotlessApply &&
  ./gradlew spotlessCheck` verdes (`LongParameterList` suprimido na VM com split planejado;
  `LargeClass` resolvido via `ActivityDetailViewModelArtPhoto.kt`).
- `./gradlew :app:koverVerify` verde (app ~78,7% linhas, gate ≥78%).
- Nenhuma foto ou dado real no diff; só bitmaps sintéticos.

### Próximo

1. **F6** — export/share: `publishJpg`, `StoryFileNames.artPhoto`, key com fingerprint, reuso/URI
   e cache PNG+JPG.
2. **F7** — ciclo de vida: reset (`DataResetCoordinator`), deleteActivity, toggle/remover,
   órfãos no startup e invalidação do exporter.
3. **F8** — docs/DoD e validação no S24 Ultra + API 31 + low-RAM.

## Sessão 2026-11-23 — Arte com Foto F4 (layout medido, templates e scrim)

**Escopo:** somente a fatia F4 do PRD v0.3/ADR 0061. Sem UI do Studio
(F5), export/share (F6) ou reset/deleteActivity (F7).

### Concluído

- **`ArtLayoutEngine`:** mede o texto real com `Paint`/`Typeface` e devolve
  caixas, baselines e a área quadrada da rota em unidades de design (1080).
  O renderer não calcula coordenadas: usa `ArtCardLayout`/`ArtRect`, então
  preview, export e o clamp futuro compartilham a mesma origem.
- **Templates `TOP`, `CENTER` e `BOTTOM`:** TOP preserva o layout do ADR 0060
  (marca no topo, distância/ritmo/tempo, extras e rota). CENTER centraliza o
  grupo de texto na área segura com a rota compacta abaixo; BOTTOM coloca a
  rota abaixo da marca e alinha o grupo à base.
- **Escala de texto:** `textScalePercent` 80–130 multiplica tamanhos, altura de
  linha, offsets internos e a reserva medida da coluna de ritmo/tempo. Marca,
  logo, rota, marcadores e casca não escalam. O layout é recalculado inteiro.
- **Offsets:** aplicados depois do template, nunca multiplicados pela escala;
  cada bloco é clampado pela própria caixa + safe area. A rota é transladada
  como quadrado e clampada na safe area, sem distorcer.
- **Safe area:** 88 nos três formatos transparentes e em 4:5/1:1 Photo; no
  9:16 Photo, topo 250, base 340 e laterais 88. A marca do 9:16 Photo nasce
  em 250.
- **Scrim:** `ArtScrim` (preto, alpha 148, raio 48, padding 36 em design px)
  atrás da marca e de cada bloco de texto presente, só em PHOTO. A casca da
  rota continua a 70% nos dois modos.
- **`StoryArtRenderer`:** em PHOTO recebe o bitmap já recortado/orientado pelo
  `ArtPhotoLoader`, desenha full-bleed (cover), scrim, blocos e rota; bitmap
  nulo retorna `null`. `writeJpg` novo (JPEG q92, 1080 de largura); `writePng`
  transparente permanece inalterado. O renderer não recicla o bitmap recebido.
- **`ArtContrast.photoBackdrop`:** cálculo do composto “scrim sobre foto” para
  os testes; o aviso/UI de contraste continua para F5.
- **Testes:** `ArtLayoutEngineTest` (frames legados, 3 formatos × 3 templates ×
  80/100/130, offsets/clamp, safe area Photo, scrims, fonte textual) e
  `StoryArtPhotoRendererTest` (PHOTO nulo, transparente ignorando foto,
  full-bleed, scrim, 9:16, JPEG sem alpha, `writeJpg` recusando transparente).
  `ArtContrastTest` ganhou os extremos do composto.
- **Goldens:** novos `art-png-4x5-center`, `art-png-4x5-bottom`,
  `art-photo-4x5`, `art-photo-1x1` e `art-photo-9x16`, com foto sintética.
  Os goldens existentes do ADR 0060 (4:5, 1:1, 9:16, customizado e abas do
  Studio) continuam byte a byte iguais.

### Gates

- `./gradlew :app:testDebugUnitTest`: **1.423 testes, 0 falhas**.
- `./gradlew :core:domain:test`: **1.311 testes, 0 falhas**.
- `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` verde (163 testes de
  arte, transparentes intactos + novos goldens).
- `./gradlew :app:koverVerify --rerun-tasks` verde; linhas do app em
  **81,67%** (gate ≥78%, acima do 81,44% da F3).
- `./gradlew :app:assembleDebug`, `./gradlew :app:detekt`,
  `./gradlew spotlessApply && ./gradlew spotlessCheck` verdes.
- `TodayViewModelPersistTest` não falhou nesta sessão.
- Nenhuma foto ou dado real no diff; bitmaps dos goldens são sintéticos.

### Próximo

1. **F5** — UI do Studio: toggle Transparente/Foto, card da foto, picker real,
   crop acessível, cards de posição/escala, prévia composta, copy por modo,
   aviso de contraste e 200%/360 dp.
2. **F6** — export/share: `publishJpg`, `StoryFileNames.artPhoto`, key com
   fingerprint, reuso/URI e cache PNG+JPG.
3. **F7** — reset, deleteActivity, toggle/remover, órfãos no startup e
   invalidação do exporter.

## Sessão 2026-11-23 — Arte com Foto F3 (codec, import, store e loader)

**Escopo:** somente a fatia F3 do PRD v0.3/ADR 0061. Sem renderer (F4), UI
(F5), export/share (F6) ou reset/deleteActivity (F7).

### Concluído

- **`ArtPhotoCodec` v1 + modelos:** `ArtPhotoRecord`, `ArtPhotoMetadata` e
  `ArtPhotoSnapshot`; JSON com `v`, `activityId`, `background`, `photoId`,
  `focusX`, `focusY` e `zoom`. O dono é validado, foco/zoom inválidos são
  clampados/defaultados por campo, foto inválida cai para Transparente e
  `PHOTO` exige referência. Metadados corrompidos/versão futura retornam
  `null`.
- **`ArtPhotoStore`:** `files/art_photo/<photoId>.jpg` +
  `<sha256(activityId)>.json`, mutex único, leitura/escrita atômica de
  metadata, `load`/`save`/`remove`/`sweepOrphans` e normalização de
  `save` para Transparente quando o arquivo sumiu. `loadSnapshot` sinaliza a
  foto perdida para o aviso único da UI. 1 foto por atividade; foto em espera
  no modo Transparente é preservada; varredura de órfãos > 24 h nunca apaga
  foto referenciada.
- **`ArtPhotoImporter`:** URI do PhotoPicker, EXIF das 8 orientações
  (`androidx.exifinterface`), bounds + `inSampleSize` até 3072, JPEG q90,
  orientação aplicada antes de gravar, `.jpg.tmp` validado e renomeado,
  metadata `.json.tmp` renomeada, e só então a foto anterior é apagada. Falha
  de URI/decode/IO mantém a foto e o metadata antigos.
- **`ArtPhotoLoader`:** `BitmapRegionDecoder` na região derivada de
  `ArtPhotoCrop.resolve`, preview 540/export 1080, aspecto do formato,
  downscale por potência de 2; bitmap de propriedade do chamador, `null` para
  arquivo ausente/corrompido.
- **Dependência:** `androidx.exifinterface:exifinterface:1.4.2` (EXIF das 8
  orientações, AndroidX estável e sem transitivas pesadas).
- **Testes:** novos `ArtPhotoCodecTest`, `ArtPhotoStoreTest`,
  `ArtPhotoImporterTest`, `ArtPhotoLoaderTest` e `ExifOrientationTest`, com URI
  fake via `ShadowContentResolver`, 8 orientações, troca/falha atômica,
  isolamento por atividade, órfãos e decode 540/1080.

### Gates

- `./gradlew :app:testDebugUnitTest --rerun-tasks` verde: **1.397 testes,
  0 falhas**.
- `./gradlew :app:koverVerify` verde; linhas do app em **81,44%**.
- `./gradlew :core:domain:test` verde (1.311 testes).
- `./gradlew :app:assembleDebug`, `./gradlew :app:detekt` e
  `./gradlew spotlessCheck` verdes.
- Nenhuma foto ou dado real no diff; sem migração de banco.
- `DataResetCoordinator`, deleteActivity e a varredura no startup continuam
  para **F7**, conforme as fatias do PRD.

### Próximo

1. **F4** — `ArtLayoutEngine` + `StoryArtRenderer` PHOTO + scrim 58% + templates
   + `textScalePercent` + `writeJpg` + goldens; transparente sem regressão.
2. **F5** — UI do Studio (toggle, cards, picker real, crop acessível, avisos).
3. **F6/F7** — export/share e ciclo de vida/reset/órfãos no startup.

## Sessão 2026-11-23 — Arte com Foto F2 (codec de estilo v2 + store style-only)

**Escopo:** somente a fatia F2 do PRD v0.3/ADR 0061. Sem foto/import/store
(F3), renderer (F4), UI (F5) ou export (F6).

### Concluído

- **`ArtRecipeCodec` v2 (estilo):** JSON versionado com `format`, `extras`,
  `font`, `textColor`, `routeColor`, `template`, `offsets`
  (`distance`/`paceTime`/`extras`/`route` com `dx`/`dy`) e
  `textScalePercent`. `background` e `photo` não entram no estilo.
- **Migração v1→v2:** formato, extras, fonte e cores preservados; template
  `TOP`, offsets zero e escala 100. Payload v1 sem os campos novos continua
  válido.
- **Fallback por campo:** enum desconhecido volta ao default daquele campo;
  offset inválido/ausente volta a `(0,0)` só naquele bloco; escala inválida
  volta a 100 preservando template/offsets; JSON corrompido ou versão
  desconhecida volta a `ArtRecipe()`. Nada lança para a UI.
- **`ArtRecipeStore` style-only:** `save(recipe)` normaliza
  `background=TRANSPARENT` e `photo=null`; `load()` devolve só estilo;
  `reset()` continua limpando apenas `meucoach_art`.
- **Testes:** `ArtRecipeCodecTest` reescrito para v2 (round-trip completo,
  JSON documentado, migração v1, enums, offsets por bloco, escala, foto
  descartada, corrupção) e `ArtRecipeStoreTest` ampliado (estilo, normalização
  de background/foto, migração v1 e reset).

### Gates

- `./gradlew :app:testDebugUnitTest --tests "com.meucoach.app.story.ArtRecipeCodecTest" --tests "com.meucoach.app.story.ArtRecipeStoreTest"` verde.
- `./gradlew :app:testDebugUnitTest --tests "*Art*"` verde.
- `./gradlew :core:domain:test :core:domain:koverVerify` verde (1.311
  testes de domínio; linhas 96,77%; FIT 93,01%).
- `./gradlew spotlessCheck`, `./gradlew :app:detekt` e
  `./gradlew :app:assembleDebug` verdes.
- `./gradlew :app:koverVerify` verde: a suíte completa do app rodou novamente
  com 1.345 testes e 0 falhas. O flake conhecido
  `TodayViewModelPersistTest.upgrades a stale stored week on opening` apareceu
  uma vez sob carga paralela e passou na reexecução; todos os `*Art*` passaram
  nas duas rodadas.
- Sem foto real, migração de banco, dependência nova ou mudança de stack.

### Próximo

1. **F3** — `ArtPhotoCodec` v1, importer EXIF/3072/q90 atômico, store por
   atividade, loader no alvo e varredura de órfãos. É a próxima fatia e não
   depende de UI.
2. **F4** — renderer com layout medido, templates, `textScalePercent`, scrim
   58% e goldens, depois de F3.
3. **F5/F6** — UI do Studio e export/share por modo.

## Sessão 2026-11-23 — Arte com Foto F1 (domínio puro)

**Escopo:** somente a fatia F1 do PRD v0.3/ADR 0061. Nenhum código de F2–F8
(codec de estilo, foto/import/store, renderer, UI, export ou ciclo de vida).

### Concluído

- **Modelo puro em `core:domain/story`:**
  - `ArtBackgroundMode`, `ArtBlock`, `ArtTemplate`, `ArtOffset` (±0,5),
    `ArtLayout` (4 offsets explícitos + `textScalePercent` 80–130,
    `offset()`/`withOffset()`) e `ArtLayoutSpec` com as constantes de design
    1080 (margem 88, marca 84/44/56, gaps 32/56, rota 24/280, safe area
    9:16 Foto 250/340 e tamanhos 135/117/24/22/52/34; marca textual 30).
  - `ArtPhotoCrop` (foco 0..1 + zoom 1..4), `ArtCropRect` normalizado e
    `ArtPhotoRef` (UUID + dono). `resolve(format, sourceWidth, sourceHeight)`
    é puro/determinístico: maior retângulo do aspecto no source, foco
    clampado, zoom dividindo os lados; source inválido retorna `null`.
  - `ArtPlanFingerprint`/`ArtPlanFingerprints.of(plan)`: SHA-256 de data,
    distância, duração total, pace médio e pontos da rota normalizados com 5
    casas; muda com qualquer campo e é estável para o mesmo plano.
  - `ArtRecipe` ganhou `background`, `layout` e `photo` no fim, com defaults
    que preservam Transparente/Topo/100%/sem foto. `ArtExportKey` passou a
    carregar `planFingerprint`; o call site de `CanvasArtPngExporter` foi
    atualizado só para compilar.
- **Testes (TDD):** novos `ArtPhotoCropTest` (4:5/1:1/9:16, source
  landscape/portrait, foco nas bordas, zoom 1/2/4, source inválido),
  `ArtLayoutSpecTest`, `ArtLayoutTest` e `ArtPlanFingerprintTest`;
  `ArtRecipeTest` atualizado para defaults, foto transitória, layout e key.

### Gates

- `./gradlew :core:domain:test` verde (1.311 testes, 0 falhas).
- `./gradlew :core:domain:koverVerify` verde (linhas 96,77%; branches 80,62%;
  FIT 93,01%).
- `./gradlew :core:domain:detekt spotlessCheck :app:assembleDebug` verde.
- `./gradlew :app:testDebugUnitTest --tests "*Art*"` verde.
- Nenhum dado real no diff; sem migração, dependência nova ou mudança de
  stack.

### Próximo

1. **F2** — `ArtRecipeCodec` v2 (estilo) + migração v1→v2 + store style-only,
   com fallback por campo.
2. **F3** — foto: `ArtPhotoCodec` v1, importer EXIF/3072/q90 atômico, store por
   atividade, loader no alvo e varredura de órfãos. F2 e F3 podem andar em
   paralelo.
3. **F4** — renderer com layout medido, templates, `textScalePercent`, scrim
   58% e goldens. Não iniciar antes de F2/F3.

## Sessão 2026-11-23 — PRD Arte com Foto v0.3 (correções da auditoria)

**Sem código.** Revisão documental para deixar a feature pronta para o início da
implementação após a auditoria independente do PRD v0.2.

### Concluído

- **PRD v0.3:** `docs/PRD_ARTE_FOTO_EDITOR.md` reescrito com as correções —
  foto **por atividade** separada do estilo global; import atômico com EXIF e
  source ≤3072; crop por **foco + zoom** (troca de formato preserva o ponto
  focal); `textScalePercent` 80–130% com reflow medido; scrim **58%**
  com aviso calculado sobre o composto; **9:16 Photo full-bleed permitido**
  (mapa/tiles seguem proibidos); codecs separados (estilo v2 + foto v1);
  `ArtExportKey` com fingerprint do plano; cache PNG+JPG; acessibilidade do
  crop; fatias F0–F8 com codec antes da UI que salva.
- **ADR 0061:** revisado e aceito para implementação; alternativas rejeitadas
  e consequências atualizadas. A emenda ao ADR 0058/0060 registra que a
  proibição de 9:16 full-bleed opaco vale para overlay de mapa, não para a
  imagem final com foto.
- **DESIGN_SYSTEM:** padrão da scrim (58%, raio 48, padding 36 em design px),
  safe area 9:16 Photo (250/340), escala de texto, crop acessível e copy por
  modo.
- **DECISIONS/ROADMAP:** ADR 0061 marcado como aceito; P3-07 criada para a
  implementação da Arte com foto.

### Próximo

1. **F1** — domínio (`ArtPhotoCrop.resolve`, `ArtLayoutSpec`,
   `ArtPlanFingerprint`, validações) + testes.
2. **F2/F3** — codec de estilo v2 e foto/import/store em paralelo depois de F1.
3. **F4** — renderer com layout medido, scrim e goldens.

## Sessão 2026-11-23 — Arte PNG 9:16, layout e prévia fixa (ADR 0060)

**Decisão do usuário 0:** adicionar 9:16 (sem trocar 4:5/1:1), manter os
rótulos de ritmo/tempo próximos dos valores, distância na margem esquerda
com a mesma posição e bloco ritmo/tempo na margem direita, distância ~10%
menor, layout nos três formatos e **prévia fixa** com o restante rolando.

### Concluído

- **ADR 0060 + PRD v0.3/ADR 0058:** 9:16 transparente (1080×1920) é card,
  não overlay opaco; layout comum e prévia fixa documentados.
- **Domínio:** `ArtFormat.PORTRAIT_9_16` (fileTag `9x16`) + testes de
  dimensões/ordem; codec round-trip e filename `…-arte-9x16.png`.
- **Renderer:** novo bloco de topo — distância 135/117 (design units),
  `DISTÂNCIA` mais perto do número, ritmo/tempo empilhados e alinhados à
  direita, extras logo abaixo, **rodapé removido**; a rota ganha a área do
  rodapé e o 9:16 centraliza a área quadrada na altura extra. Testes de
  alpha, margens e ausência do rodapé.
- **UI:** 3º chip 9:16, badge `1080×1920`, prévia fixa compacta (até 300 dp;
  encolhe em 200%/telas curtas), header/segmento do Studio fixos e conteúdo
  de vídeo em rolagem interna. Resumo e label “Fundo transparente” ficam no
  topo da área rolável, com o checker e o aviso de contraste.
- **Testes:** `ArtStudioContentTest` cobre 9:16, prévia fixa enquanto rola
  até cores/fonte, 200% e os estados; renderer cobre 9:16 e o rodapé
  removido; export cobre mudança de formato (sem reuso indevido).
- **Goldens:** `art-png-4x5/1x1` atualizados; novo `art-png-9x16-default`;
  `art-studio-tab-*` atualizados e novo `art-studio-tab-9x16-dark`.

### Gates

- `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verde
  (1.338 testes; um timeout isolado de `TodayViewModelPersistTest` sob
  carga passou sozinho e na reexecução — flake pré-existente, não tocado).
- `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` e
  `"*StoryStudio*"` verdes.
- Nenhum dado real no diff; nenhuma migração; ADR 0058 estendido e ADR 0060
  criado.

## Sessão 2026-11-23 — Arte PNG: remediação da auditoria UI/UX (P0–P2)

**Fonte:** `docs/AUDITORIA_ARTE_PNG_UI_UX.md` (v2). Implementação dos 12
itens P0–P2 e dos itens de P3 (T1/T2/T4/T6, M5/M6); validação no aparelho
continua pendente com o usuário 0.

### Concluído

- **P0-1 (C1):** o typeface da prévia é resolvido dentro do `produceState`,
  com a receita capturada; `Ready` guarda a fonte realmente renderizada e a
  tag `art-preview-ready-<font>` prova a troca Inter→Anton no teste.
- **P0-2 (C2):** `onShareConsumed`/`consumeArtShare` fecham o evento na VM;
  voltar à aba, girar ou reabrir não reabre o share sheet. Teste com estado
  mutável cobre a reentrada.
- **P0-3 (race):** receita capturada no início do export; se mudar durante
  o render, o resultado vira `ArtExportUiState.Stale` ("Receita alterada —
  gere de novo.") e nunca abre o sheet. Fake com `CompletableDeferred`
  cobre o caminho e o caso feliz.
- **P1-4 (C3):** `updateArtRecipe` ignora toque no mesmo valor e zera
  `Done`/`Error`/`Stale` em edição real; `Exporting` fica para o completion
  decidir.
- **P1-5 (A1):** linha "Pôster automático: opaco... Arte PNG:
  transparente..." no topo da aba.
- **P1-6 (A4):** `McPrimaryButton`/`McSecondaryButton` ganham
  `loading`/`loadingTag` (spinner 18 dp com `LocalContentColor`); os CTAs
  expõem `art-share-progress`/`art-save-progress` mantendo o label.
- **P1-7 (M4):** `ArtContrast` separa `textWarning` (dois checkers) e
  `routeWarning` (casca composta sobre preto/branco). Rota preta deixa de
  passar silenciosamente no checker claro; `CASING_ON_BLACK/WHITE` derivam
  do alpha do renderer (constante agora `internal`).
- **P2-8 (M3):** `checkTint` por contraste (ciano/azul → preto; preto/cinza
  escuro → branco), borda `textSecondary` quando o swatch fica <3:1 da
  surface, `selectableGroup` + `Role.RadioButton`, label "Selecionada: X" e
  heading no título do grupo.
- **P2-9 (T3):** teste em `w360dp-h800dp` + `fontScale = 2`; pills do
  checker viraram `FlowRow`; o golden novo revelou o header espremido
  ("transpare/nte") e o título/badge agora quebram via `FlowRow`. Novo
  golden `art-studio-tab-narrow-200-dark.png`.
- **P2-10 (M2):** tile bloqueado mostra "Limite de 2 — desmarque uma para
  incluir" e TalkBack "limite de 2 atingido"; sem dado continua com o
  motivo.
- **P2-11 (A2):** badge "1080×1350"; âncora "Ver prévia"; o scroll zera na
  troca de aba (estado hoisted em `StoryStudioContent`).
- **P2-12 (A4):** `StoryMessages.ART_EXPORT_FAILED` na UI; detalhe técnico
  só no `Log.w`; cache de arte poda para 8 PNGs e preserva o reusável.
- **P3:** extras no `contentDescription` da prévia (T1); spinner no
  primeiro load (T2); heading nos grupos de cor (T4); "Recarregar prévia"
  vs "Tentar de novo" (T6); copy do switch (M5); sem caption duplicado no
  vazio (M6). A3/A4 mantidos por decisão.
- **Testes/goldens:** `ArtStudioContentTest`, VM, `ArtPngExportTest` e
  `ArtContrastTest` ampliados; `art-studio-tab-dark` regravado e novos
  `art-studio-tab-light`, `art-studio-colors-light` e
  `art-studio-tab-narrow-200-dark`.

### Gates

- `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verde
  (2m32), sem lint/detekt novos.
- `./gradlew :app:verifyRoborazziDebug --tests "*Art*"` e
  `"*StoryStudio*"` verdes.
- Nenhum dado real no diff; nenhuma migração.

### Pendente / decisões abertas

- **Aviso de texto permanente:** nenhuma das 8 cores passa 4,5:1 nos dois
  checkers; a regra da auditoria ("não depender do toggle") torna o aviso
  de texto sempre visível. Validar copy/estratégia com o usuário 0.
- **Aparelho (usuário 0):** C1/C2/P0-3, 360 dp + 200% + TalkBack e swatch
  branco no tema claro.
- **Undo do "Restaurar padrão":** segue sem snackbar (exige `SnackbarHost`
  no Activity Detail).
- **Spec visual F0/`hasGlyph` no aparelho:** já era pendente do P3-06.

## Sessão 2026-11-22 — Arte PNG F8: fechamento da feature

**Última fatia do ADR 0058**: validação no aparelho pelo usuário 0 ("o
básico foi validado. tudo ok."), gates finais e docs.

### DoD do PRD §12 — estado

- [x] `./gradlew :app:assembleDebug`, `check`, `spotlessCheck`,
  `koverVerify` e lint/detekt verdes (invocações separadas do gate
  visual — o `--tests` combinado com kover re-executa a suíte filtrada e
  derruba a cobertura do artefato).
- [x] `:app:verifyRoborazziDebug --tests "*Art*"` verde: goldens
  `art-png-4x5-default/1x1-default/4x5-customized` + `art-studio-tab-dark`.
- [x] Alpha de fundo = 0 por pixel (cantos 24×24 + maioria do canvas);
  sem rota → `null`; rota sem distorção (F4).
- [x] `Paint.hasGlyph` nas 6 fontes (strings do card + çãáéô) e `tnum`
  medido em Inter/Geist; data "24 out 2026" via `ArtDateFormatter`.
- [x] UI: TalkBack (swatches/seleção/descrição da prévia), 48 dp, estados
  loading/empty/error com "Tentar novamente", checkerboard com label,
  aviso de contraste, CTA compartilhar primário / salvar secundário,
  reuso por key (validado no aparelho: sem PNG duplicado).
- [x] Android 12+: MediaStore `Pictures/MeuCoach`, sem permissão de
  armazenamento (ADR 0059).
- [x] Vídeo, capa e pôster sem regressão (goldens + aparelho).
- [x] Persistência: `meucoach_art` sobrevive a restart; "Restaurar
  padrão" limpa o store; reset de dados limpa a preferência.
- [x] `PROGRESS`, `ROADMAP`, `DESIGN_SYSTEM` (§4.1 fontes) e
  `DECISIONS` (rev. 1.85, ADR 0058 aceito) atualizados. ADR 0058 status
  Aceito com spike de alpha registrado.
- [x] Nenhum dado real no diff; NOTICE OFL no APK/repo.

### Sobre os guardas de escopo (o que NÃO saiu)

Sem `ROUTE_CROP`, sem 9:16 na arte, sem 7ª fonte (Barlow), sem
`lime-pressed`, sem color picker livre, sem mapa/tiles — §4 do PRD é lei.

## Sessão 2026-11-22 — Arte PNG F7: codec + store (TDD)

**Penúltima fatia do PRD de Arte PNG** (ADR 0058 §2.6): a receita da arte
sobrevive a restart/update e "Restaurar padrão" limpa o próprio arquivo.

### Concluído

- **`ArtRecipeCodec`** (`app/story`): JSON versionado (`v = 1`) espelhando o
  `StoryRecipeCodec` — decodificação tolerante: enum desconhecido volta ao
  default documentado, payload corrompido/versão errada/duplicado/3 extras
  caem em `ArtRecipe()`; extras de vídeo (`MAX_HR`/`FASTEST_KM`) vindos de
  JSON são **semeados** (skipped), não fatais.
- **`ArtRecipeStore`**: SharedPreferences **`meucoach_art`** (não DataStore),
  `load/save/reset` próprios — reset não toca `meucoach_story`.
- **VM**: carrega o store no `init`; `shareArt`/`saveArtPng` gravam a
  receita quando o switch "Salvar como padrão" está ligado (mesma regra do
  vídeo); `resetArtRecipe` limpa o store e volta ao default.
- **DataResetCoordinator**: limpa `meucoach_art` como "receita de arte"
  (export/delete explícitos; sem dados residuais de preferência).
- **Testes:** `ArtRecipeCodecTest` (5: round-trip, keys/version, unknown
  enums, extra de vídeo semeado, payload corrompido), `ArtRecipeStoreTest`
  (3: default, reload, reset isolado do store do vídeo),
  `DataResetCoordinatorTest` (seed+assert da arte), VM +4 (load salvo,
  gravação com switch ligado/desligado, reset limpa o store). VM 57/57.
  `check` + `verifyRoborazziDebug` verdes.

### Pendente

- **F8:** docs finais (DESIGN_SYSTEM/PROGRESS/ROADMAP/DoD), validação no
  aparelho dos CTAs + persistência, e o gate `--tests "*Art*"` completo.

## Sessão 2026-11-22 — Arte PNG F6: export e share (TDD)

**Quinta fatia do PRD de Arte PNG** (ADR 0058 §2.7): os CTAs da aba Arte
passam a render em resolução de export (1080), publicar no MediaStore e
abrir a share sheet — sem Worker e sem permissão de armazenamento.

### Concluído

- **`GalleryImagePublisher`** (`app/story/GalleryImagePublisher.kt`):
  `ImagePublishResult(uri, savedToGallery)` + `MediaStoreGalleryImagePublisher`
  — lógica extraída do `publishImage` privado de `CanvasStoryVideoExporter`.
  O vídeo passa a usar o publisher; capa/pôster continuam falha-tolerante
  (imagem não derruba o vídeo). Sem branch `<Q` e sem
  `WRITE_EXTERNAL_STORAGE` (ADR 0059).
- **`ArtPngExporter`/`CanvasArtPngExporter`**: export síncrono no
  `Dispatchers.Default` — render 1080 via `StoryArtRenderer`, PNG no cache
  (`art/…-arte-4x5.png`) e publicação em `Pictures/MeuCoach`.
  **Reuso por `ArtExportKey(activityId, recipe, format)`** (novo tipo puro
  em `core:domain`): `Compartilhar` com receita inalterada reutiliza o
  último PNG (`reused = true`); `Salvar PNG` sempre publica nova cópia
  (intenção explícita). `ArtPngExport`: `Published`/`NoRoute`/`Failure`.
- **`StoryFileNames.art(plan, format, stamp)`** → `…-arte-4x5.png` /
  `…-arte-1x1.png`, sem colidir com `…-poster-4x5.png`.
- **VM**: `shareArt`/`saveArtPng`/`retryArtExport`; `ArtExportUiState`
  (Idle/Exporting/Done/Error) no `StoryStudioUiState`; falha volta inline
  e "Tentar novamente" re-executa o último alvo. Sem persistência da
  receita ainda (F7 grava ao Salvar/Compartilhar).
- **UI**: botões ficam "Compartilhando…"/"Salvando…" desabilitados durante
  o export; `Done` de share entrega o `Uri` para a share sheet
  (`shareMedia` com `FLAG_GRANT_READ_URI_PERMISSION`); `Done` de save
  confirma "PNG salvo em Pictures/MeuCoach."; erro inline + retry.
- **Testes:** `ArtPngExportTest` (7: publicação no MediaStore + limpeza da
  linha pendente, reuso por key, regeneração em mudança de receita, save
  sempre novo, sem rota); `StoryFileNamesTest` +1; VM +3 (share/save/
  failure+retry); `ArtStudioContentTest` +5 (busy, confirmations, share
  handoff, erro+retry). `check`, `verifyRoborazziDebug` e
  baseline do detekt (VM já estava listado por LongParameterList) verdes.

### Pendente

- **F7:** `ArtRecipeCodec` + `ArtRecipeStore` (`meucoach_art`) — switch
  "Salvar como padrão" grava ao Salvar/Compartilhar; extras de JSON
  desconhecidos caem no default.
- **F8:** docs finais (DESIGN_SYSTEM/DoD/ROADMAP) + validação no aparelho
  dos dois CTAs e do reuso.

## Sessão 2026-11-22 — Arte PNG F5: aba do Studio (TDD)

**Quarta fatia do PRD de Arte PNG** (ADR 0058 §2.8): o Studio ganha o
segmento "Vídeo | Arte PNG" e a aba completa da arte. TDD: testes de VM,
de composição e golden da aba.

### Concluído

- **Chrome compartilhado:** header/fechar agora são únicos em
  `StoryStudioContent` (o conteúdo de vídeo deixa de duplicar) + segmento
  `Vídeo | Arte PNG` (48 dp, `selected` para TalkBack). Título e linha de
  resumo trocam por aba (`ArtRecipe.summaryLine()`:
  "4:5 · Anton · texto branco · traçado lima.").
- **`StoryStudioComponents.kt`:** `StudioCardHeader`, `ExtrasCounter`,
  `StudioPill`, `SectionLabel`, `ExtraTile` (com `tagPrefix`/hint),
  `StudioSaveDefaultCard` e `uiLabel` extraídos para as duas abas.
- **`ArtStudioContent.kt`:** prévia 540 px sobre checkerboard escuro
  default + toggle claro/escuro + label "Fundo transparente"; debounce de
  ~120 ms e um render em voo (`produceState` + `Dispatchers.Default`),
  prévia anterior permanece durante re-render; estados Loading/Empty
  ("Sem rota suficiente para a arte")/Error ("Tentar novamente"); chips de
  formato (4:5/1:1); extras com `EXTRA_CHOICES` + disponibilidade (máx. 2);
  8 swatches para texto e 8 para traçado (independentes, círculo com o
  `argb` da arte, `selected` + check, labels "Cor do texto: ciano");
  fonte com nomes em Inter + preview único da família selecionada; CTAs
  `Compartilhar` (primário) e `Salvar PNG` (secundário) habilitados só
  com rota — o export real é a F6; switch "Salvar como padrão" +
  "Restaurar padrão" (persistência na F7).
- **`ArtContrast.kt`:** razão WCAG pura + aviso quando texto (4.5:1) ou
  traçado (3:1) falham no checkerboard em exibição ("confira sobre a
  foto"). Texto branco no fundo claro **avisa por design** — testado.
- **ViewModel:** `artRecipe`/`artSaveAsDefault` no `StoryStudioUiState`;
  `selectArtFormat/toggleArtExtra/selectArtTextColor/selectArtRouteColor/
  selectArtFont/setArtSaveAsDefault/resetArtRecipe`; `openStoryStudio`
  filtra extras de vídeo (MAX_HR/FASTEST_KM) e indisponíveis da receita
  de arte; `StoryStudioActions.art` agrupa os callbacks da tela.
- **Testes:** 7 no VM (defaults, seleção, limite, extras inválidos,
  reset, switch); 16 em `ArtStudioContentTest` (segmento troca de aba,
  formato, extras, swatches + TalkBack, fonte, CTAs com/sem rota, label,
  48 dp); 7 em `ArtContrastTest`; golden `art-studio-tab-dark.png`.
  Regressão: os 16 testes existentes do `StoryStudioContentTest`
  passaram sem mudança. `check` + `verifyRoborazziDebug` verdes.

### Pendente

- **F6:** `GalleryImagePublisher` + salvar/compartilhar + reuso por key
  (os CTAs já estão na UI, callbacks ainda no-op).
- **F7:** `ArtRecipeCodec` + `ArtRecipeStore` (`meucoach_art`) — o switch
  grava a partir daí.
- Spec visual final: posições do layout seguem o ADR; ajustes após
  validação no aparelho regravam os goldens.

## Sessão 2026-11-22 — F0: spike de alpha no Instagram validado (usuário 0)

**Bloqueio da F5 resolvido.** As 3 amostras transparentes do `StoryArtRenderer`
(1080 px: 4:5 branco/lima, 4:5 preto/lima e 1:1, rota sintética sem dados
reais) foram levadas ao S24 Ultra e testadas no Instagram: foto própria +
figurinha de imagem com cada amostra por cima.

### Resultado

- **Alpha preservado nas 3 amostras** — o fundo transparente sobreviveu ao
  caminho figurinha-sobre-foto, que é exatamente o caso de uso do produto.
- Decisão: **fundo transparente por construção fica**; o toggle de fallback
  "Fundo: transparente/claro/escuro" **não entra no MVP** (PRD §3/14, §11
  e ADR 0058 atualizados).
- Regressão de vídeo/pôster e glifos no aparelho: ainda a validar quando a
  F5 colocar a arte no Studio.

### Próximo

1. **F5** — aba Arte PNG no Studio (agora desbloqueada): chrome/segmento,
   estado, prévia 540 + debounce (~120 ms, um render em voo), a11y,
   spike de preview embutido na fatia.
2. Spec visual 4:5/1:1 com o usuário 0 sobre os goldens atuais antes de
   regravar posições finais.
3. Ou **F6** (`GalleryImagePublisher`) em paralelo, independente da UI.

## Sessão 2026-11-22 — Arte PNG F4: renderer transparente (TDD)

**Terceira fatia de código do PRD de Arte PNG** (ADR 0058 §2.2/§5): renderer
canvas puro, sem Compose, com layout por blocos format-aware. TDD: 12 testes
antes da implementação (9 do renderer + 3 do formatador de data).

### Concluído

- **`StoryArtRenderer.kt`** em `app/story`: recebe `ArtRecipe`, `Typeface`,
  `logoBitmap` e por chamada `plan`/`localDate`/`width`/`height` (preview
  ~540 px, export 1080). Canvas `ARGB_8888` **sem `drawColor`** — fundo
  transparente por construção; só texto, rota e marcadores são opacos.
  - 4:5 pôster-like: marca → distância → colunas ritmo/tempo → extras →
    rota quadrada → rodapé. 1:1 compacto: ritmo/tempo numa linha, sem
    tagline. Coordenadas próprias em unidades de design (1080 de base),
    nada copiado do `StoryPosterRenderer`.
  - Rota em área sempre quadrada (aspecto preservado), casca `#08090B` a
    70% + cor da receita; início na cor do texto, fim no coral; sem ticks
    de splits; extras valor-only (máx. 2), data via `ArtDateFormatter`.
  - Falha de render recicla o bitmap e repropaga; `writePng` recicla
    sempre. Reusa `storyTextPaint` (tnum) e ganhou `fittedTextSize`
    compartilhado em `StoryFrameRenderer.kt`.
- **`ArtDateFormatter.kt`**: `d MMM uuuu` pt-BR sem ponto → "24 out 2026";
  `null` → `null` (extra omitido).
- **Testes** (`StoryArtRendererTest`, `ArtDateFormatterTest`): tamanhos
  1080×1350/1080×1080; **alpha de fundo = 0** nos 4 cantos (24×24 px) e
  maioria do canvas transparente; preview 540 com cantos transparentes;
  sem rota → `null`; PNG com assinatura e dimensões; **aspecto da rota
  preservado** (bbox lime vs. spans normalizados, 5%); cores/marcadores da
  receita; colunas ritmo/tempo dentro das margens (regressão do overflow
  "30:006:0" achado no golden).
- **Goldens Roborazzi** (`ArtPngScreenshotTest` sobre checkerboard escuro):
  `art-png-4x5-default.png`, `art-png-1x1-default.png`,
  `art-png-4x5-customized.png` (Anton, rota coral, extras data+FC).
  `:app:verifyRoborazziDebug --tests "*ArtPng*"` verde.
- Suíte completa: 2.521 testes, 0 falhas; `assembleDebug`, `spotlessCheck`
  verdes.

### Pendente

- Posições finais do layout dependem da **spec visual 4:5/1:1 (F0)** e do
  spike de alpha; os goldens travam o estado atual e serão regravados se a
  spec ajustar posições.
- Próximo: **F6** (`GalleryImagePublisher` + salvar/compartilhar) pode ir
  antes da F5; **F5** (UI) exige o spike de alpha.

## Sessão 2026-11-22 — Arte PNG F3: fontes + tokens + NOTICE (TDD)

**Segunda fatia de código do PRD de Arte PNG** (ADR 0058 §2.5/§2.4): as 6
famílias do card embarcadas, `blue` no design system e NOTICE OFL. Testes
escritos antes (`ArtFontsTest` com Robolectric NATIVE).

### Concluído

- **Fontes em `core/designsystem/src/main/res/font/`:** `bebas_neue.ttf`,
  `anton.ttf`, `archivo_black.ttf` (regulares) e `oswald_500.ttf`/
  `oswald_700.ttf` (estáticos, instâncias 500/700 — sem negrito sintético,
  conforme ADR). Total +~590 KB no APK. Origem: `google/fonts` (OFL 1.1).
- **`ArtFonts.kt` em `app/story`:** `ArtFont.family` (Compose, para o preview
  do picker) e `ArtFont.typeface`/`typefaceBold` (canvas, para o renderer da
  F4). Falta de fonte falha alto (`checkNotNull`), sem fallback silencioso
  para a fonte do sistema.
- **`McColors.blue`** seguindo o token `data/blue` por tema (`#6C9CFF` escuro,
  `#2E5BCC` claro). `ArtColor.BLUE.argb` permanece o valor fixo da arte
  (`#6C9CFF`), independente de tema.
- **NOTICE:** `core/designsystem/src/main/res/raw/notice_art_fonts.txt`
  (no APK e no repositório) com as 4 licenças OFL completas e a origem dos
  arquivos.
- **`ArtFontsTest`** (5 testes, `@GraphicsMode(NATIVE)`): as 6 fontes
  carregam; glifos de "5,00 km · 31:04 · 5:58 /km" + `çãáéô` presentes em
  todas; `tnum` tabular em Inter/Geist (medição real dos dígitos); fontes
  display aceitam `tnum` sem quebrar; e as 4 display são medidas distintas
  entre si e do `Typeface.DEFAULT` (guarda contra fallback silencioso).
- `:app:assembleDebug`, `:app:testDebugUnitTest` e `spotlessCheck` verdes.
- `DESIGN_SYSTEM.md` §4.1 ganhou a lista das famílias da arte.

### Pendente / decisão aberta

- **Fonte do swatch na UI:** os swatches da arte são tema-independentes
  (`ArtColor.argb`); `McColors.blue`/`cyan` seguem o tema. Na F5 decidir se o
  círculo do swatch usa `ArtColor.argb` (fiel ao PNG) ou token do tema.
- **Spike de alpha no Instagram (F0)** continua pendente e bloqueia a F5.
- Próximo: **F4** — `StoryArtRenderer` + goldens 4:5/1:1 + alpha por pixel
  (spec visual 4:5/1:1 do F0 é pré-requisito para as posições finais; o
  renderer pode começar com o layout por blocos do ADR).

## Sessão 2026-11-22 — Arte PNG F2: domínio da receita (TDD)

**Primeira fatia de código do PRD de Arte PNG** (ADR 0058): modelo puro da
receita em `core:domain`, sem UI, sem fontes e sem codec. TDD: 14 testes
escritos antes da implementação.

### Concluído

- `ArtRecipe.kt` em `core/domain/.../story/`: `ArtFormat`
  (`PORTRAIT_4_5` 1080×1350, `SQUARE` 1080×1080, com `fileTag` para os nomes
  de arquivo `...-arte-4x5.png`/`...-arte-1x1.png`), `ArtFont` (6 famílias),
  `ArtColor` (8 swatches com os valores dos tokens como `argb`, sem
  `lime-pressed`) e `ArtRecipe`.
- `ArtRecipe`: defaults 4:5/Inter/sem extras/texto branco/traço lima;
  `require` de máx. 2 extras e sem duplicado; `toggleExtra` ignora o terceiro
  toque (no-op, não derruba a tela); `withExtras`; `toStoryRecipe()` mapeia
  os extras para `StoryRecipe(CUSTOM)` — métricas continuam sendo resolvidas
  por `StoryRenderSpecResolver.fromPlan`.
- `ArtRecipe.EXTRA_CHOICES`: os 5 extras do card (data, FC média, elevação,
  calorias, cadência) em ordem de exibição; `MAX_HR`/`FASTEST_KM` ficam
  fora (vídeo).
- `ArtRecipeTest`: 14 testes (defaults, dimensões, `fileTag`, estabilidade
  dos enums, paleta com valores, extras, limite, duplicados, toggle,
  remoção, `withExtras`, `toStoryRecipe`). `:core:domain:test` e
  `spotlessCheck` verdes.

### Pendente / decisão aberta

- O contrato da F2 valida só máx. 2/sem duplicado; a restrição aos 5 extras
  de `EXTRA_CHOICES` ficou como metadado para a UI, não como `require` no
  domínio. Se o F7 (`ArtRecipeCodec`) precisar rejeitar extras de vídeo
  (ex.: `MAX_HR` vindo de JSON antigo), aí sim vira validação de decodificação.
- F3 (fontes/tokens/`McColors`/NOTICE) e o spike de alpha no Instagram
  (F0) continuam pendentes; F5 não começa antes do spike.

## Sessão 2026-11-22 — Story: data no plano do Studio (bugfix)

**Achado da auditoria do PRD de Arte PNG:** o chip `DATE` ficava habilitado
com `stored.localDate`, mas o plano do Studio era calculado sem `localDate`;
`StoryRenderSpecResolver.fromPlan(plan, plan.localDate, ...)` recebia `null`
e a data desaparecia da prévia. O worker já copiava a data (`StoryPlanLoader`),
então pôster e preview divergiam.

### Concluído

- `ActivityDetailViewModel.calculateStoryPlan` agora aplica
  `?.copy(localDate = stored.localDate)`, alinhando preview, pôster e worker.
- Regressão: `story plan carries the activity local date` em
  `ActivityDetailViewModelTest`; `:app:testDebugUnitTest` e `spotlessCheck`
  verdes.
- Sem mudança de golden: a receita padrão não inclui `DATE`.
- **PRD v0.2** fechado com as 19 decisões de produto e **ADR 0058** criado
  (card 4:5/1:1, 6 fontes, 8 swatches, 2 extras, persistência, Android 12+,
  alpha spike e exceção de AA).
- **ADR 0059:** `minSdk` 31 (Android 12+) no app e módulos Android; story sem
  branch `<Q` e sem `WRITE_EXTERNAL_STORAGE`; `publishImage`/worker
  simplificados para MediaStore sempre.

### Próximo

1. Rodar os spikes de F0: alpha no Instagram, fontes
   (`hasGlyph`/`tnum`/700) e preview 540/debounce.
2. Fechar a spec visual 4:5/1:1 e iniciar F2 (domínio) só depois do ADR
   aceito.

## Sessão 2026-11-22 — Experimento MiMo-first refutado pelo log (TDD)

**Evidência do usuário 0:** MiMo estourou de novo no `free-answer` e o GLM
serviu em 16,4 s (15 s de timeout + 1,4 s de resposta). Placar do dia:
MiMo 1 em 4, GLM 3 em 3. Hipótese "sem pensamento = sem timeout" refutada
na prática — naquele gateway, naquele dia, o gargalo não era o modelo.

### Concluído

- **Proxy:** `DEFAULT_GO_MODELS = glm,mimo,deepseek` (estável primeiro,
  rápido como backup); teste da ordem atualizado; OpenRouter segue
  free-only.
- **Testes:** proxy 20/20, `spotlessCheck` verde.
- **Docs:** HANDOFF (default) + esta entrada.

### Próximo

1. Redeploy do proxy e seguir observando o placar no log (`(served)` por
   modelo); se o MiMo estabilizar, a troca de volta é uma linha.

## Sessão 2026-11-22 — MiMo responde; failover validado no log real

**Evidência do Dokploy (usuário 0):** na abertura da aba, MiMo estourou 2×
e o GLM serviu `review` (16,5 s) e `explain` (16,8 s); na pergunta,
`mimo-v2.6-flash status=200` com `free-answer` em 9,9 s. Nenhuma mudança
de código entre o antes e o depois — era congestionamento, e a cadeia fez
o que foi desenhada para fazer (próximo da fila assume).

### Lido no log

- Latências ainda altas (9–17 s vs. 2–4 s saudável): gateway degradado,
  mas funcional. Manter `COACH_UPSTREAM_TIMEOUT_MS=15000` (abaixar para
  8 s cortaria sucessos lentos legítimos como o de 9,9 s).
- O log novo (`served` com modelo) estreou aqui e já pagou o investimento:
  sem ele, o `review ok`/`explain ok` seguiria sem autor conhecido.

## Sessão 2026-11-22 — Quando todos os upstreams estouram (observabilidade)

**Falha real no aparelho:** "e como anda minha evolução?" com os 5 modelos
estourando 15 s (Go 3× com MiMo primeiro, OpenRouter 2× + gemma 429) —
`review`/`explain ok` 30 s antes no mesmo chain. Não é o modelo: é a
rota/gateway congestionado naquele minuto (ou throttling por rajada: 2
chamadas na abertura da aba + 1 na pergunta). Prova de que a resiliência
funcionou: `free answer io: timeout` no app e o `ANSWER` determinístico
gravado no banco (`coach-free-v1|progress|…`, "Últimas 2 semanas: 6 de 6…").

### Concluído

- **Observabilidade:** o proxy agora loga qual modelo serviu
  (`coach upstream=<label> model=<id> status=<code> (served)`) — antes só
  falha aparecia, e era impossível saber quem atendeu `review`/`explain`.
- **Docs:** esta entrada (sem mudança de comportamento; redeploy leva o
  log novo junto).

### Próximo (sem código, só Dokploy + aparelho)

1. Teste empírico: 3 min parado, UMA pergunta — se o MiMo responder, era
   throttling/rajada, não modelo nem rota.
2. Se continuar estourando: `COACH_UPSTREAM_TIMEOUT_MS=8000` (fail fast;
   resposta saudável vem em 2–4 s) e/ou enxugar a cadeia do Go para só o
   MiMo.
3. Validar no log `coach upstream=go model=mimo-v2.6-flash status=200 (served)`.

## Sessão 2026-11-22 — MiMo-V2.6-Flash primeiro na cadeia do Go (TDD)

**Pedido do usuário 0:** trocar o modelo para o MiMo-V2.6-Flash (sem
variante de pensamento) e fechar bem a resposta do OpenCode.

### Concluído

- **Verificado:** `mimo-v2.6-flash` existe no gateway Go (ID curto,
  `featured`, dentro da cota da assinatura) e no OpenRouter
  (`xiaomi/mimo-v2.6-flash`, $0,14/$0,28 por 1M, com `response_format`).
- **Proxy:** `DEFAULT_GO_MODELS` agora `mimo,glm,deepseek` (era
  `glm,deepseek`); perna OpenRouter segue free-only por política (sem
  créditos naquela conta — travado em teste). Sem mudança de contrato:
  env `COACH_GO_MODELS` continua podendo sobrescrever.
- **Testes:** proxy 19/19 (default novo + trava free-only); `spotlessCheck`
  verde. Modellista do Go é pública; nenhuma chave foi exposta.
- **Docs:** HANDOFF (env default) + esta entrada.

### Próximo

1. Redeploy do proxy no Dokploy (sem env nova obrigatória — o default já
   vale; `COACH_GO_MODELS` só se quiser outra ordem).
2. Perguntar qualquer coisa e conferir no log
   `coach upstream=go model=mimo-v2.6-flash status=200`.

## Sessão 2026-11-22 — Upstream degradado: resposta determinística em vez de silêncio (TDD)

**Falha real no aparelho:** "e como anda minha evolução?" morreu sem
resposta — log do Dokploy mostra os 5 modelos estourando 15 s (Go 2×,
OpenRouter free + super-vl, gemma 429). Proxy 200, `explain`/`review ok`
minutos antes: degradação dos upstreams, não do nosso caminho.

### Concluído

- **Domínio:** `SessionAnswer.fallback` ("Amanhã tem Rodagem · 40 min…
  Comece soltinho e feche leve") e `ProgressAnswer.fallback` ("Últimas N
  semanas…", singular certo) — só motor, zero invenção.
- **App:** `settleFreeAnswerFailure` (falha de rede/parse com fallback →
  `Ready` gravado; sem fallback → `NO_CONNECTION`/`GENERIC` de antes) e
  teto de 25 s no `free-answer` (explain/review seguem 45 s).
  `LargeClass` exigiu extrair `answerSession`/`answerProgress`/helpers
  (`AnswerCallbacks`, funções de arquivo).
- **Testes:** builder 4/4 (fallback sessão/progresso), VM 73/73 (falha de
  rede responde com o quadro e grava), `check` + `spotlessCheck` verdes.
- **Docs:** item 13 no ADR 0057 + esta entrada.

## Sessão 2026-11-22 — Evolução por pergunta (TDD)

**Pedido do usuário 0 (com razão):** "e como anda minha evolução?" caiu em
`OUT_OF_SCOPE` — a whitelist do parser não tinha intent de trajetória, mas
o dado existe (`CoachProgressSource`, o mesmo do Tendências).

### Concluído

- **Parser:** `ASK_PROGRESS` (`evolu*`, `progresso`, `melhorando`,
  `como estou/anda`; sem âncora de treino não rouba `HOW_TO`/`ASK_WEEK`;
  revisão + evolução juntas → `ASK_CLARIFY`).
- **Domínio:** `CoachProgressAnswer` puro (treinos, volume, % fácil + alvo
  80/20 estático; sem VDOT/pontuação/sono — povão no chat, técnico no
  Tendências).
- **App:** `answerProgress` (sem semana fechada → `NO_PROGRESS`
  determinístico; senão `free-answer` com o rollup; `LargeClass` exigiu
  tirar `FreeAnswerRequest`/`reviewLine`/`answerProgress` da VM).
- **Testes:** parser 37/37, builder 2/2, VM 71/71, `check` + `spotlessCheck`
  verdes. Sem proxy/schema/motor.
- **Docs:** item 12 no ADR 0057 + esta entrada.

### Próximo

1. `./install.sh` + repetir "e como anda minha evolução?" com upstream
   instável — esperar resposta determinística do quadro em ~25 s, gravada
   no histórico.
2. WHY/prontidão/método.

## Sessão 2026-11-22 — Parser cobre "dica" invertida + referência do motor (TDD)

**Pedido do usuário 0:** (1) "e pra hoje, qual a dica?" caiu em
`OUT_OF_SCOPE` enquanto "Qual a dica pra hoje?" funcionava — dia antes da
palavra não casava; (2) quer ritmo médio e FC de referência vindos do motor.

### Concluído

- **Parser:** dia relativo/nomeado vale dos dois lados de "dica";
  sem âncora segue `OUT_OF_SCOPE` (sem adivinhar). Parser 33/33.
- **Referência do motor (decisão):** ritmo/FC/Zona/RPE em cartão
  determinístico (`CoachSessionReference`, do plano/prescrição vigente)
  inline na resposta e nos bullets do `ANSWER` gravado; a LLM continua
  proibida de escrever dígito de pace/bpm — validador intacto, porque
  conjunto não pega inversão semântica e cartão determinístico, sim.
- **Testes:** referência 4/4, VM 69/69 (referência na troca e nos bullets),
  pacote coach 206/206 (cartão junto da resposta), validador 19/19.
  `check` + `spotlessCheck` verdes.
- **Docs:** item 11 no ADR 0057 + esta entrada.

### Próximo

1. `./install.sh` + repetir as duas perguntas ("e pra hoje, qual a dica?",
   "Qual a dica pra hoje?") — esperar mesma resposta, com cartão
   "Referência do motor".
2. WHY/prontidão/método.

## Sessão 2026-11-22 — Retrovisor vira chips (TDD)

**Pedido do usuário 0:** a bolha "Quer olhar pra trás?" com botões tímidos
no meio do feed incomodava — navegação disfarçada de conversa.

### Concluído

- **Tela:** seção `CoachRetroPrompt` eliminada (bolha + 3 text buttons);
  Semana passada/Evolução/Histórico viram chips no rodapé (mesmos fluxos:
  cards inline sob demanda com bring-into-view, sheet do histórico);
  echo efêmero nos dois primeiros, histórico sem echo como antes.
- **Testes:** tela/histórico atualizados (nova posição dos atalhos, sem
  bolha-pergunta, toggle via chip); `check` + `spotlessCheck` verdes.
- **Docs:** item 10 no ADR 0057 + esta entrada.

## Sessão 2026-11-22 — Voz humana, chips que falam e bolhas 160 (TDD)

**Crítica do usuário 0 (com print e banco):** "sai fácil e conversável" não
é fala de treinador; "Sono 6h49" sem o porquê confunde; "Quer olhar pra
trás?" no meio do fluxo não faz sentido; "Retrovisor" não serve para nada;
"Só 30 min" não diz nada.

### Concluído

- **Contexto (domínio):** esforço em linguagem de corrida ("comece
  soltinho… que dê para conversar… diminua e feche leve"), steer anti-jargão
  + anti-"o plano manteve" no WHAT, fechamentos variados; sono virou
  qualitativo ("Sono curto" só com `SHORT_SLEEP < 6h`) — 6h49 some e não há
  mais número sem interpretação; sem `formatMinutes`.
- **Prompt (proxy, exige redeploy):** 2ª pessoa, banidos "conversável /
  esforço contínuo / o plano manteve / nada forte no dia / dá pra conversar
  o tempo todo", sono explicado em uma frase ou nem citado, fechamento
  variado. Bolhas 140 → 160 nos 3 prompts + splitter (testes usam a
  constante; goldens validam drift no `verifyRoborazzi`).
- **Chips/retrovisor (app):** fora o chip "Retrovisor" (só rolava);
  "Só 30 min" → "Tenho menos tempo"; bloco "Quer olhar pra trás?" para o fim
  do fluxo, depois da conversa (testes de ordem atualizados).
- **Testes:** validador 19/19, builder 7/7, VM 68/68 (sono curto no
  contexto), tela 201/201, proxy 19/19 (teste novo anti-jargão).
- **Gates:** `check` (1 flake honesto de `MetricsImportViewModelTest` sob
  carga, 5/5 isolado, área intocada) + `spotlessCheck` verdes.
- **Docs:** item 9 no ADR 0057 + esta entrada.

### Próximo

1. Redeploy do proxy + `./install.sh` + repetir "Qual a dica para a corrida
   de hoje?" — esperar fala de rua, sem jargão, com fechamento variado.
2. WHY/prontidão/método.

## Sessão 2026-11-22 — Validador refinado após 2 rejeições reais no aparelho (TDD)

**Diagnóstico (usuário 0, com adb):** "Qual a dica para a corrida de hoje?"
voltou 2× sem resposta da IA — a segunda via "Tentar de novo" (sem `YOU`
duplicado, como desenhado). Log: 2× `free answer rejected: Resposta sugere
treino novo`. Transporte saudável: proxy `/health` 200, upstream respondeu,
`YOU` gravado, `explain`/`review ok` minutos antes. A LLM ecoou comando +
duração ("faça os 40 min") e a regra antiga (verbo + qualquer dígito) barrou
— falso-positivo da porteira, não falha de comunicação.

### Concluído

- **Domínio:** `hasUncoveredNumber` — verbo de prescrição só é `Invalid`
  com número fora do permitido (unidade conta: `40 min` coberto passa,
  `50 min`/bare `40`/`6 repetições` morrem) ou mudança estrutural
  (inalterada). `engineContext` do HOW_TO sem "reduza" ("diminua o ritmo")
  e com steering ("fale como quem corre junto, nunca ordene com número").
- **Testes:** validador 19/19 (3 novos: `40 min` passa, `50 min` e bare
  morrem; os 3 antigos de prescrição continuam `Invalid`), builder 6/6.
- **Gates:** `check` + `spotlessCheck` verdes. Sem proxy/schema/motor;
  nenhum texto real do aparelho no diff.
- **Docs:** item 8 no ADR 0057 + esta entrada.

### Próximo

1. `./install.sh` + repetir "Qual a dica para a corrida de hoje?" — esperar
   `free answer ok` com `ASK_HOW_TO_RUN` e bolhas citando só o planejado.
2. WHY/prontidão/método.

## Sessão 2026-11-22 — ADR 0057 item 2 (UI): Q&A adjacente no fluxo (TDD)

**Fechamento do que a avaliação no aparelho pediu:** ecos flutuantes fora,
pergunta e resposta andam juntas no fluxo, envio trava com `Loading`.

### Concluído

- **Tela:** `exchanges` renderizados inline no fim do feed (`FreeExchangeRow`:
  bolha lima + bolhas/typing/fallback com retry por troca); auto-scroll ao
  final; rodapé sem ecos e sem resposta (só typing das seções, quick replies
  e composer); quick replies emitem `echoQuestion` (efêmero); composer com
  `sendEnabled` desligado com `Loading`.
- **VM:** `echoQuestion` (trim, teto 500, ignora vazio e repetição do
  último).
- **Testes:** pacote coach 201/201 + VM 67/67. `check` + `spotlessCheck`
  verdes. Sem proxy/schema/motor.
- **Docs:** esta entrada + §5 do ADR 0057.

### Próximo

1. `./install.sh` + validar no aparelho: Q&A adjacente, sem sobreposição,
   envio travado no load, histórico com os pares.
2. WHY/prontidão/método.

## Sessão 2026-11-22 — ADR 0057 fix: "amanhã" no domingo ia para a segunda passada (TDD)

**Achado no aparelho (usuário 0):** "o que tem amanhã?" no domingo respondeu
`SESSION_PAST` ("Esse dia já passou") em vez de fora-da-semana. Causa: o slot
`DayOfWeek.MONDAY` era resolvido na semana vigente (segunda 16/11). Relativo
agora viaja com offset exato (`hoje` +0, `amanhã` +1, `ontem` −1); só dia
nomeado usa `resolveDayInWeek`. Segundo achado: "está com 99 min na semana"
lia o total planejado como executado — o `engineContext` agora declara
"min planejados".

### Concluído

- **Domínio:** `FreeInputSlots.dayOffset` (+0/+1/−1 só para relativo; nomeado
  fica nulo), `extractDay`/`namedDay` separados, `engineContext` com
  "planejados". Parser 30/30 (3 novos de offset), builder 6/6.
- **App:** `answerSession` prefere o offset (`today.plusDays`) ao
  `resolveDayInWeek`; VM 62/62 (2 novos: amanhã-no-domingo → fora da semana,
  ontem-offset → passado; helper aceita relógio).
- **Gates:** `check` (detekt, lint, kover, todos os testes), `spotlessCheck`
  verdes. Sem proxy/schema/motor.
- **Docs:** addendum no ADR 0057 + esta entrada.

## Sessão 2026-11-22 — ADR 0057 itens 2-base e 3: exchanges + determinísticas persistidas (TDD)

**Decisão de desenho (validada na avaliação do aparelho):** cada pergunta
vira um `FreeExchange` com resposta que assenta no lugar; envio trava com
`Loading` (sem rajada); todo `Ready` determinístico é gravado como `ANSWER`
com hash `coach-free-v1|local|…` (só `Fallback` segue efêmero). A tela ainda
lê o espelho `freeAnswer` — migrar o rodapé para a lista inline é a próxima
fatia de UI.

### Concluído

- **VM:** `exchanges: StateFlow<List<FreeExchange>>` (cap 30 em memória),
  `route/settle/answerLocal/recordLocalAnswer/localHash` novos,
  `freeAnswer` com `FreeAnswerRequest` (detekt), helpers de sessão viraram
  funções de arquivo (`LargeClass`).
- **Testes:** VM 66/66 (4 novos: descanso persiste `ANSWER`, clarify +
  capacidades persistem e recusa não, envio duplo com gate, retry reusa o
  exchange sem duplicar pergunta).
- **Gates:** `check`, `spotlessCheck` verdes. Sem proxy/schema/motor; tela
  intacta (comportamento visível idêntico).
- **Docs:** §5 no ADR 0057 + esta entrada.

### Próximo

1. `./install.sh` + validar no aparelho: Q&A adjacente, sem sobreposição,
   envio travado no load, histórico com os pares.
2. WHY/prontidão/método.
3. Depois de validado: avaliar remover o espelho legado `freeAnswer` da VM.

## Sessão 2026-11-22 — ADR 0057: o Coach responde a sessão (TDD)

**Objetivo:** tirar o "isso eu não faço" das perguntas de treino — "o que tem
amanhã?" e "dica de como correr amanhã" ganham contexto do motor, sem número
novo e sem prescrever o futuro.

### Concluído

- **Mapa aprovado:** 8 famílias de interação (sessão, como-correr, porquê,
  prontidão, semana, retrovisor, ajuste, método), todas grounded no motor;
  fora segue recusado (dor/número novo/plano novo/dieta/musculação).
- **Domínio:** `ASK_SESSION`/`ASK_HOW_TO_RUN` no parser (precedência: escopo >
  ajuste explícito > resto; `como` vence `o quê`; `por que` segue semana;
  ontem/hoje/amanhã/semana resolvem dia) + `CoachSessionAnswer` puro (dia
  legível, futuro sempre "Planejado", prontidão/sono só hoje, esforço em
  palavras, `allowedMinutes/Distances` da sessão). `detekt` exigiu quebrar
  `resolveIntent` e `engineContext` em helpers (sem supressão).
- **App:** `answerSession` na VM — passado, descanso, fora da semana e dia
  feito respondem local (sem rede/latência/custo); só `PLANNED`
  presente/futura vai ao `free-answer` com `contextHash = planHash|data` e
  `forbiddenCodes` do plano + sessão. Cópias de capacidade atualizadas.
- **Testes:** parser 27/27 (7 novos), builder 6/6, VM 60/60 (6 novos:
  sessão/how-to via modelo, descanso/passado/feito/sem-plano sem rede).
- **Gates:** `check` (inclui detekt, lint, kover e todos os testes),
  `spotlessCheck` e `koverVerify` verdes. Sem proxy, schema, motor ou dado
  real no diff.
- **Docs:** ADR 0057 + `DECISIONS.md` r1.72 + linha no `ROADMAP.md`.

### Próximo

1. `./install.sh` + golden questions no aparelho (sessão de amanhã, como
   correr, descanso, passado, offline, sem consentimento).
2. Fatia WHY/prontidão/método no mesmo padrão; depois quick-replies e CTA
   ("Ver como correr hoje" / "Ver plano").

## Sessão 2026-11-21 — Voz única na fonte + reparo do plano guardado (TDD)

**Objetivo:** o mesmo palavreado em todas as telas — renomear na fonte do
motor (decisão do usuário 0) e corrigir o que já estava guardado.

### Concluído

- **Motor:** `Rodagem`, `Rodagem leve`, `Rodagem com estímulos`,
  `Intervalado` (fundido), `Subidas`, `Acelerações curtas`,
  `dose pequena`; mantidos `Ritmo forte`, `Fartlek`, `Longão`,
  `Pace de prova`, `Descanso`, `Recuperação: fácil e curto` e
  `Corrida mais longa`. `unlockHint`/`detail`/`blurb` sem
  `taper`/`micro-dose`. Títulos não entram em hash/fingerprint —
  nenhum plano é invalidado.
- **Reparo do guardado (achado no aparelho):** o APK novo não bastava —
  a sessão de amanhã estava guardada com o título antigo. Novo
  `SessionTitleUpgrades` puro + `retitleLegacySessions` (só `PLANNED`,
  `DONE`/histórico intactos, idempotente) com gatilho na abertura do
  Hoje (o fluxo reemite e a segunda passada não encontra nada — sem
  loop). `updateSessions` já preservava status/evidência.
- **Revertido:** `CoachSpeechLabels` + teste (código morto no mesmo
  dia) e a regra de tradução nos 3 prompts do proxy (agora "manter os
  nomes").
- **Testes:** goldens de fixtures + READMEs atualizados, ~35 testes
  legados atualizados (`SessionTitleUpgradesTest` 2/2, retitle com
  histórico intacto e idempotente), screenshots regravados e
  verificados (9 PNGs), proxy 19/19. TDD com 1 flake honesto
  (`MetricsImportViewModelTest` com timeout sob carga; passa isolado,
  área intocada).
- **Incluído e não planejado:** 2 arquivos com mudança alheia não
  commitada na árvore (`MeuCoachApp` esconde a bottom bar com o teclado
  aberto + `imePadding` e tag no rodapé do Coach) — mantidos no commit
  por resolverem o teclado cobrindo o composer visto na validação.
- **Docs:** `COMMUNICATION.md` §3.1 e §6.14, `DECISIONS.md`,
  `ROADMAP.md` e `TESTING.md`.
- **Gates:** `./gradlew check spotlessCheck` + `verifyRoborazziDebug`
  (`BUILD SUCCESSFUL`).
- Sem migração, sem regra de treino, sem dado real no diff.
  Vocabulário aprovado palavra por palavra pelo usuário 0.

### Próximo

1. **Redeploy do proxy no Dokploy** (prompts com a regra "manter os
   nomes") + gerar/instalar APK e confirmar no aparelho: "Amanhã tem
   rodagem" (o reparo atualiza a sessão guardada na abertura do Hoje).
2. Demais itens do handoff §4 (unificar replan × quick replies, P1-12).

## Sessão 2026-11-21 — Voz do Coach: títulos do motor viram fala de corredor (TDD)

> **Superada na sessão acima (mesmo dia):** a camada de tradução virou
> código morto — o usuário 0 decidiu pelo vocabulário único na fonte.
> Mantida aqui como registro; vale o que está na sessão atual.

**Objetivo:** tirar o engessado da aba Coach ("Amanhã tem Fácil e
conversável · 40 min") sem tocar no motor nem nas outras telas.

### Concluído

- **App:** `CoachSpeechLabels` (só a aba Coach traduz; Hoje/Tendências/
  replan mantêm os nomes oficiais): Fácil* → Rodagem ("Fácil com
  surtos" → "Rodagem com estímulos"), Intervalos → Intervalado,
  Colinas → Subidas, Strides → Acelerações curtas; Ritmo forte,
  Fartlek, Longão, Pace de prova, Descanso e Recuperação passam
  direto; desconhecido nunca é inventado. Abertura usa a fala em
  minúscula ("Amanhã tem rodagem, 40 min"), headline e linha de
  plano usam título ("Amanhã · Planejado: Rodagem · 30 min").
  Travas sem jargão: taper → "Semana de prova chegando: volume menor
  de propósito", micro-dose → "dose pequena, só pra manter", monótona
  → "repetitiva".
- **Proxy:** SYSTEM_EXPLAIN/REVIEW/FREE_ANSWER com a mesma regra de
  tradução (exige redeploy no Dokploy).
- **Testes:** `CoachSpeechLabelsTest` 6/6; 5 testes legados atualizados
  à nova voz (`Hoje · Rodagem`, abertura "tem rodagem,"); proxy 19/19.
- **Gates:** `./gradlew check spotlessCheck` (`BUILD SUCCESSFUL`).
  No caminho: detekt `ReturnCount` no `translate` (lista ordenada de
  regras, padrão do validador).
- Sem motor, schema ou dado real no diff. Cópias aprovadas pelo
  usuário 0 (rodagem; taper/micro-dose/strides banidos).

### Próximo

1. **Redeploy do proxy no Dokploy** (prompts com a regra de tradução).
2. Confirmar a nova voz no aparelho após o redeploy.
3. Demais itens do handoff §4 (unificar replan × quick replies, P1-12).

## Sessão 2026-11-21 — ADR 0056 fatia 7: validação no aparelho (usuário 0)

**Objetivo:** validar o input livre no aparelho (build com token + proxy
redeployado): pergunta sobre a semana, relato, ajuste com diff/confirm/undo,
fora-escopo com fallback, revogar apaga, offline determinístico.

### Validado no aparelho (~22:08–22:17 BRT, adb, build novo com token)

- **Composer habilitado** (dica + seta lima) e envio via IME funcionam;
  eco lima da pergunta aparece no rodapé.
- **Determinísticas, sem rede:** fora-escopo ("dor no joelho") → fallback
  honesto; pergunta fora do escopo com texto colado caiu no mesmo
  fallback (parser recusou, sem crash).
- **LLM ponta a ponta:** pergunta sobre a semana → `free answer ok`
  (`ASK_WEEK`) com bolhas curtas e só números do plano; pergunta sobre a
  semana passada → `free answer ok` (`ASK_REVIEW`) citando 113%/28 min/39%
  do motor, sem culpa. Proxy redeployado confirmado (resposta específica
  por intent + validador aprovando).
- **Ajuste:** "só tenho 30 min na quinta" abriu o sheet "TENHO MENOS
  TEMPO" (roteamento ao `ReplanController` ok). Fechado sem confirmar —
  **nenhum plano/sessão foi alterado nesta sessão**.
- **Offline (modo avião):** pergunta → "Sem conexão com o Coach..." +
  "Tentar de novo", sem crash; avião desligado ao final.
- **Banco (via `run-as`, WAL incluído, cópia descartada após leitura):**
  `user_version = 22`; 12 turns — 5 `YOU` (`origin` NULL, `inputsHash`
  NULL, TTL 90 d), 2 `ANSWER` (`origin` ANSWER, `inputsHash`
  `coach-free-v1|…`, TTL 90 d), 5 legadas intactas. Nenhum texto
  digitado saiu do aparelho (só `intent + slots` no payload).
- **Histórico (sheet):** "Você · data" em lima + "Resposta do Coach ·
  data" com título/corpo/bullets e lixeira por item, sem duplicação,
  pergunta antes da resposta. Timeline validada visualmente.

### Pendente de confirmação com o dedo (toques adb não registraram)

- Toques `adb input tap` não registraram em `Explica a semana`,
  `Tentar de novo` e `Ver conversa completa` (tleda/campo/nav/sheets
  responderam normal). Lógica idêntica está coberta por testes de UI
  verdes (`performClick` por semântica), então a hipótese é quirk do
  harness, não bug — mas fica o pedido ao usuário 0, 2 min:
  1. tocar "Explica a semana" (deve ecoar + rolar);
  2. tocar "Tentar de novo" (deve responder sem duplicar a pergunta);
  3. abrir "Ver conversa completa" e **apagar o turno-lixo
     "a bpode%fazer?m"** (teste-CCS do input, sobra minha), conferindo
     que o resto permanece;
  4. dizer se testa **revogar** (apaga todo o histórico — destrutivo,
     não fiz sem confirmação).
- **Observação de voz (não bloqueante):** as respostas vieram sem a
  pergunta final de fechamento que o prompt pede. Validador não exige;
  possível polish de prompt (exige redeploy) após a confirmação.

### Confirmação do usuário 0 com o dedo (22:19)

- **1. "Explica a semana": sim, ecoou** — quirk do `adb input tap`, não bug.
- **2. "Tentar de novo": sim, respondeu** — e o banco prova o acerto fino:
  nenhum `YOU` duplicado (retry não regrava a pergunta) e nenhum
  `ANSWER` duplicado (dedupe por `(origin, inputsHash)` ignorou a
  regravação do mesmo contexto). 6 `YOU` + 2 `ANSWER` + 5 legadas.
- **3. "Ver conversa completa": abre** — turno-lixo **apagado pelo
  usuário 0 com o dedo** (confirmado no banco: 0 ocorrências, 5 `YOU` +
  2 `ANSWER` + 5 legadas). Apagar por item validado no aparelho.
- **4. Revogar: não testar** — a pedido do usuário; segue coberto por
  testes (mesmo `clearAll` validado nas v19/v21).

### Próximo

**ADR 0056 encerrado no aparelho em 21/11/2026** (revogar dispensado pelo
usuário 0; segue coberto por testes). Próxima sessão: demais itens do
handoff §4 (unificar replan × quick replies, P1-12).

## Sessão 2026-11-21 — ADR 0056 fatia 6: UI do input livre (TDD)

**Objetivo:** implementar o passo 6 do rollout do ADR 0056 (composer
habilitado, respostas por intent, bolha `YOU` no arquivo), sem mudar motor,
proxy ou schema.

### Concluído

- **Domínio:** `ChatTurn.Origin.ANSWER` (resposta livre validada; nunca
  escondida pelo `visibleTurns`, TTL 90 d via `messageTtl`) e
  `CoachMessageKind.ANSWER`.
- **ViewModel:** `FreeAnswerUiState` (`Idle/Loading/Ready/Fallback`) +
  `sendFreeText` (sem consentimento ignora; parse com o dia do relógio;
  pergunta sempre persistida como `YOU`): determinísticas sem rede
  (fora-escopo, clarificar, capacidades, relato, ajuste via replan
  existente — minutos → menos-tempo, resto → replanejamento genérico),
  semana/revisão via `free-answer` com contexto do plano/semana fechada,
  validação `validateFreeAnswer`, resposta válida gravada como `ANSWER`
  e fallback falado + `reason` técnico só no log; `retryFreeAnswer` não
  duplica a pergunta.
- **UI:** `CoachComposer` (campo + enviar 48 dp, TalkBack, IME Send; dica
  antiga mantida sem opt-in/sem plano), rodapé com typing da resposta
  livre, bolhas da resposta, fallback + tentar de novo e ecos; histórico
  mostra `YOU` (bolha lima + apagar com o mesmo diálogo) e `ANSWER` com
  etiqueta própria ("Resposta do Coach").
- **Testes:** VM 54/54 (11 novos: rota por intent, `ANSWER` gravado,
  inválido não grava, sem rede cai em fallback, sem consentimento
  ignora), tela 60/60 (5 novos: envio, acessibilidade, dica sem opt-in,
  bolhas, retry), histórico 12/12 (1 novo: `YOU` com apagar), domínio
  11/11 (1 novo: `ANSWER` visível). TDD com 2 falhas honestas no caminho
  (helper que não esperava `Idle`; picker menos-tempo sem perfil
  semeado) e 1 teste legado atualizado à nova verdade (composer com
  opt-in mostra o campo, não mais a dica).
- **Limitações conhecidas:** ajuste por texto abre os fluxos existentes
  sem pré-preencher dia/minutos (fatia 7 pode refinar no aparelho);
  atalho `5k` segue fora do validador (fatia 3).
- **Docs:** `TESTING.md` (3 linhas ADR 0056) e passo 6 do ADR marcado.
- **Gates:** `./gradlew check spotlessCheck` (`BUILD SUCCESSFUL`, inclui
  `detekt`, `lint`, `koverVerify` e `spotlessCheck`). No caminho:
  `property-naming` (const em objeto pede `SCREAMING_SNAKE`) e ordem de
  imports, corrigidos.
- Sem motor, proxy, schema ou dado real no diff.

### Pendente

1. **Redeploy do proxy no Dokploy** (fatia 4, ainda pendente).
2. ADR 0056 fatia 7 — validação no aparelho com o usuário 0 (pergunta
   sobre a semana, relato, ajuste com diff/confirm/undo, fora-escopo com
   fallback, revogar apaga, offline determinístico).
3. Demais itens do handoff §4 (unificar replan × quick replies, P1-12).

## Sessão 2026-11-21 — ADR 0056 fatia 5: repository v22 (TDD)

**Objetivo:** implementar o passo 5 do rollout do ADR 0056 (turno `YOU`
persistido, migração 21→22, export/delete), sem chamar a IA nova e sem
tocar em UI.

### Concluído

- **Domínio:** `ChatTurn.You(id, body, createdAt)` (pergunta intocável
  pelo `visibleTurns`, que continua escondendo só `Coach`); `YOU_TTL_DAYS
  = 90` + `youExpiresAt` no `CoachMemoryPolicy`.
- **DB v22:** `ChatTurnEntity.origin` nullable; `MIGRATION_21_22`
  reconstrói `chat_turns` (mesmas colunas e ordem, linhas copiadas
  verbatim, 4 índices recriados) — Coach intacto, `YOU` com `origin`
  nulo fora do dedupe; `VERSION = 22`, schema `22.json` exportado.
- **Repository:** `recordYouTurn` (trim + teto 500 via parser, em
  branco não grava, poda por `expiresAt` em toda escrita, id `you-{uuid}`,
  TTL 90 d); `toTurn` por `role` (`YOU` sem `origin` mapea, `YOU` com
  `origin` Coach continua oculto como corrupto); `deleteTurn`/`clearAll`/
  poda já agnósticos a `role`.
- **Export/delete:** turno `YOU` entra no export (`origin` nulo via
  `putNullable`) e no `deleteAllData`; UI atual não muda (histórico
  filtra só `Coach`, bolha `YOU` é fatia 6).
- **Testes:** `ChatTurnTest` 10/10, repository 13/13, export/delete 9/9,
  migração 19/19 (cadeia 1→22 atualizada + dourado 21→22: linhas
  preservadas, `YOU` com `NULL`, índice único intacto). TDD: vermelho
  (referências inexistentes) → verde; no caminho, a cadeia "→21" quebrou
  (hash de identidade v22) e foi promovida a "→22", e 1 teste dourado
  precisou do `MIGRATION_21_22` que o padrão de linha única tinha pulado.
- **Docs:** `ARCHITECTURE` (v22), `DATA_MODEL` (§3.12 + §7) e passo 5 do
  ADR 0056 marcado.
- **Gates:** `./gradlew check spotlessCheck` (`BUILD SUCCESSFUL`, inclui
  `detekt`, `lint`, `koverVerify` e `spotlessCheck`).
- Sem UI/proxy/motor/ciência tocados; sem dado real no diff.

### Pendente

1. **Redeploy do proxy no Dokploy** (fatia 4, ainda pendente).
2. ADR 0056 fatias 6–7 (UI → aparelho), uma fatia pequena por sessão.
3. Demais itens do handoff §4 (unificar replan × quick replies, P1-12).

## Sessão 2026-11-21 — ADR 0056 fatia 4: proxy `free-answer` + contrato (TDD)

**Objetivo:** implementar o passo 4 do rollout do ADR 0056 (kind
`free-answer` no proxy com system prompt de mensageiro + contrato
`intent + slots` no app), sem chamar a IA nova e sem tocar em
repository ou UI.

### Concluído

- **Proxy:** `SYSTEM_FREE_ANSWER` + ramo `"free-answer"` no
  `buildOpenRouterBody` (voz WhatsApp/140 chars/pergunta final, só
  `intent + slots + contexto`, nunca texto digitado; proíbe inventar
  número, diagnosticar, prescrever e prometer memória; mesmo schema
  `title/body/bullets`). `sessionIdFor` e cadeia/fallback intactos; sem
  log de payload.
- **Contrato no app:** `CoachKind.FREE_ANSWER`, `CoachFreeAnswerPrompt`
  puro em `core:domain` (intent + slots validados + números permitidos +
  `engineContext` determinístico; **sem campo para texto digitado**),
  `CoachApi.freeAnswer` com payload `intent/dayOfWeek/minutes/allowed*` +
  `inputsHash` em `HttpCoachApi`, `Fake`/`Disabled` atualizados. Sem
  chamador ainda (fatia 6 liga a UI).
- **Testes:** proxy 18/18 (4 novos: JSON válido, prompt próprio por
  intent, voz chat, sem diagnóstico/prescrição); `CoachApiTest` 9/9
  (round-trip local: endpoint `free-answer`, `intent`/`slots`/`hash` no
  corpo, texto digitado ausente). TDD: 2 testes do proxy falharam antes
  da implementação, como esperado.
- **Limitação conhecida:** exige redeploy manual no Dokploy para valer
  no aparelho; sem ele, o proxy atual responde `free-answer` com o
  prompt de `explain`.
- **Gates:** root `./gradlew check spotlessCheck` (`BUILD SUCCESSFUL`) +
  proxy `test --rerun-tasks` (18/18). No caminho: `MaxLineLength` em
  4 linhas do prompt novo + formatação, corrigidos.
- Sem repository/UI/migração tocados; sem motor, ciência ou dado real
  no diff.

### Pendente

1. **Redeploy do proxy no Dokploy** (manual, com a mesma env atual).
2. ADR 0056 fatias 5–7 (repository v22 → UI → aparelho), uma fatia
   pequena por sessão.
3. Demais itens do handoff §4 (unificar replan × quick replies, P1-12).

## Sessão 2026-11-21 — ADR 0056 fatia 3: validador do caminho livre (TDD)

**Objetivo:** implementar o passo 3 do rollout do ADR 0056 (o que o
`CoachResponseValidator` barra em texto livre), sem afrouxar o
`explain`/`review` e sem tocar em proxy, repository ou UI.

### Concluído

- **Domínio:** `CoachResponseValidator.validateFreeAnswer` (novo caminho,
  legado intacto): delega a base (pace, `bpm`, siglas, códigos internos,
  minutos/porcentuais inventados, teto 2000) e acrescenta distância fora
  do plano (`X km` com vírgula/ponto, tolerância 1e-6), verbo de
  prescrição + número/estrutura ("Faça 6…", "Troque…por descanso",
  "Descanse 3 dias"), léxico médico/sintoma e escopo proibido
  (dor/dores/doendo com borda total para não casar "dormir"; demais
  por prefixo para pegar plural/feminino), promessa de memória
  ("vou lembrar", "anotei") — tudo em forma normalizada (caixa/acento).
  Reformulação de descanso sem número/estrutura e copy estática de
  hidratação do ADR 0029 passam; `reason`s sem dado de treino.
- **Refatoração:** `normalizedKeywordForm` interno extraído para
  `TextNormalization.kt` e reusado pelo `FreeInputParser` (sem mudança
  de comportamento).
- **Testes:** `CoachFreeAnswerValidatorTest` com 16 casos (TDD: vermelho
  por referência inexistente → verde; 1 falha real no caminho —
  `\bmuscula\b` não casava "musculação" — corrigida com prefixo).
  Legado com sintoma continua `Valid` (prova de "sem afrouxar").
- **Limitação conhecida:** atalho `5k`/`10k` não é barrado de propósito
  (distância de prova, vocabulário padrão; barrar geraria falso positivo
  estilo `atl`/`atleta`).
- **Gates:** `./gradlew check spotlessCheck` (`BUILD SUCCESSFUL`, inclui
  `detekt`, `lint`, `koverVerify` e `spotlessCheck`). No caminho: detekt
  `MaxLineLength` e formatação, ambos corrigidos.
- Sem proxy/repository/UI/migração tocados; sem motor, ciência ou dado
  real no diff.

### Pendente

1. ADR 0056 fatias 4–7 (proxy `free-answer` → repository v22 → UI →
   aparelho), uma fatia pequena por sessão.
2. Demais itens do handoff §4 (unificar replan × quick replies, P1-12).

## Sessão 2026-11-21 — ADR 0056 fatia 2: parser de intenção em `core:domain` (TDD)

**Objetivo:** implementar o passo 2 do rollout do ADR 0056 (parser
determinístico local + slots + testes), sem tocar em validador, proxy,
repository ou UI.

### Concluído

- **Domínio:** `FreeInputIntent` (7 intents do ADR), `FreeInputSlots`
  (`dayOfWeek`/`minutes`, ausência honesta), `FreeInputParse` (`sanitized`
  com trim + colapso de espaço + teto de 500) e `FreeInputParser` puro
  (`core/domain/coach`, sem Android/rede): normalização sem acento/caixa,
  checagem de escopo antes dos slots (dor/sintoma/número novo/plano novo
  → `OUT_OF_SCOPE`), negação anula relato, 2+ intents → `ASK_CLARIFY`,
  falta de número em pedido de tempo curto → `ASK_CLARIFY`, dias relativos
  (`hoje`/`amanhã`/`ontem`) resolvidos contra o `today` injetado, minutos
  5–600.
- **Testes:** `FreeInputParserTest` com 20 casos (intents, slots, `ontem`
  resolvido, caixa/acento, escopo vencendo slot, ambíguo, em branco,
  nonsense, teto de 500). TDD: teste vermelho (referência inexistente) →
  implementação → verde.
- **Gates:** `./gradlew check spotlessCheck` (`BUILD SUCCESSFUL`, inclui
  `detekt`, `lint`, `koverVerify` e `spotlessCheck`). No caminho: detekt
  `ReturnCount` no `parse` (7 > 4) corrigido com `resolveIntent` +
  `needsClarification`/`minutesOf` + `when` final; formatação via
  `spotlessApply`.
- Sem validador/proxy/repository/UI/migração tocados; sem motor, ciência,
  copy ou dado real no diff.

### Pendente

1. ADR 0056 fatias 3–7 (validador → proxy `free-answer` → repository v22
   → UI → aparelho), uma fatia pequena por sessão.
2. Demais itens do handoff §4 (unificar replan × quick replies, P1-12).

## Sessão 2026-11-21 — ADR 0056: input livre digitado (desenho, sem código)

**Objetivo:** redigir o ADR do input livre digitado na aba Coach (pós-MVP,
handoff §4 item 1), sem alterar código.

### Concluído

- **ADR 0056 proposto** (`docs/adr/0056-coach-free-input.md`): parser
  determinístico local (7 intents: `ASK_WEEK`, `ASK_REVIEW`, `REPORT_DONE`,
  `REQUEST_ADJUST`, `ASK_CAPABILITIES`, `ASK_CLARIFY`, `OUT_OF_SCOPE`; só
  `intent + slots` vai ao proxy, nunca texto cru); validador barra número
  fora do plano, prescrição nova, diagnóstico/escopo proibido e promessa de
  memória (`reason` técnico nunca na UI); LLM nunca escreve prescrição,
  plano, carga, `ruleId`/`evidenceId` (ajuste só via `ReplanSuggestion` com
  aceite + undo); turno `You` persistido em `chat_turns` v22 futura
  (`role YOU`, `origin` nullable, TTL 90 d, opt-in, revogar apaga,
  export inclui) e `System` segue efêmero; contrato `free-answer` e rollout
  em 7 fatias.
- **DECISIONS** r1.69 + linha do ADR 0056 (e reconciliação das linhas
  ausentes 0054/0055, sem reescrever o passado).
- Sem código, sem migração, sem motor/ciência/copy tocados; sem dado real
  no diff.

### Pendente

1. Implementação fatiada do ADR 0056 (domínio → validador → proxy →
   repository v22 → UI → aparelho), uma fatia pequena por sessão.
2. Demais itens do handoff §4 (unificar replan × quick replies, P1-12).

## Sessão 2026-11-21 — v21: Coach em tabela única (TDD, ADR 0055)

**Objetivo:** fechar o epic `ChatTurn` executando o `docs/HANDOFF_POS_CHAT_TURNS.md`
§3: escrita só em `chat_turns`, `MIGRATION_20_21` removendo as tabelas v19,
export/delete sem as chaves v19 e schema `21.json`.

### Decisão de desenho (divergência justificada do handoff)

- O handoff previa v21 só com `DROP TABLE`. Ao trocar a VM para `observeTurns()`,
  as regras do arquivo ("resumo substitui o review do mesmo hash", "explicação
  corrente de fora") perderiam o `inputsHash` — regressão visível no aparelho
  (explicação corrente e review+resumo duplicados).
- Por isso a v21 adiciona `inputsHash` a `chat_turns` (nullable, ausência honesta)
  + índice único `(origin, inputsHash)`, com a `MIGRATION_20_21` preenchendo a
  coluna a partir das tabelas v19 **antes** de derrubá-las (única fonte para
  linhas legadas; sem número inventado). Registrado no ADR 0055 (alternativas e
  rollout), sem reescrever o passado.

### Concluído

- **Domínio:** `ChatTurn.Coach` ganha `inputsHash: String?`; `ChatTurns.visibleTurns`
  aplica as regras do arquivo direto nos turns (review coberto pelo resumo do mesmo
  hash some; explicação corrente e semana em revisão ficam de fora; empate mostra o
  resumo antes; hash ausente nunca esconde) com ordenação newest-first determinística.
  Vocabulário v19 removido (`CoachMemory*`, `CoachHistory.view`, `fromMemory`) com a
  mesma cobertura, agora sobre turns (`ChatTurnTest` reescrito, `CoachHistoryTest` de
  domínio removido e dobrado nos casos de `visibleTurns`).
- **Efeito colateral corrigido:** o `toTurn` da f3 não preenchia `weekStart`, então
  resumos lidos do banco perdiam a semana; a v21 preenche (com parse defensivo).
- **DB v21:** entidades/DAOs v19 apagados; `ChatTurnEntity` com `inputsHash` +
  único `(origin, inputsHash)`; `MIGRATION_20_21` (ADD COLUMN + UPDATE…SELECT das
  v19 + índice único + DROPs); `VERSION = 21`; cadeia 1→21 e schema `21.json`.
- **Repository:** `recordMessage/recordSummary` escrevem só `chat_turns` (poda por
  `expiresAt` em toda escrita, dedupe por conflito no índice único);
  `observeMessages/observeSummaries`, `deleteMessage/deleteSummary` e a poda por
  dois cutoffs saem; `visibleTurns` fica com o chamador (VM tem o estado vivo).
- **Export/delete:** sem `coachMessages`/`coachSummaries`; turn exportado leva
  `inputsHash`; `UserDataDeletion` perde as duas contagens e a nota da tela Dados
  vira "O histórico do Coach também foi apagado (N turno(s))." Não há import de
  backup no produto (só export), então exports antigos seguem como arquivo morto
  fora do app — documentado no ADR 0055 e no `DATA_MODEL`.
- **VM:** histórico via `observeTurns()` + `visibleTurns`; `deleteHistoryMessage`/
  `deleteHistorySummary` saem e `deleteHistoryTurn` apaga só o turn.
- **Testes:** repository (9), `UserDataRepository` (export/delete só turns),
  `MigrationTest` (cadeia 1→21 + dourado 20→21 com `inputsHash` exato e v19
  ausentes + round-trip/dedupe no schema 21), VM (turns com `inputsHash`,
  apagar por turn) e Dados (nota em turnos). `CoachHistoryTest` de UI intacto
  (constrói `ChatTurn.Coach` com default `null`).
- **Docs:** ADR 0055; `DECISIONS` r1.68; `ARCHITECTURE` (v21), `DATA_MODEL`
  (§3.12 + §7), `TESTING`, `ROADMAP` (P1-18) atualizados.
- **Sem** mudança de motor, ciência, copy (só a nota de exclusão, forçada pela
  remoção das chaves), contrato com o proxy, dependência ou dado real.

### Validação

- Gates finais verdes: `./gradlew check spotlessCheck` (`BUILD SUCCESSFUL`,
  inclui `detekt`, `lint`, `koverVerify` e `spotlessCheck`) + proxy `test`
  com `--rerun-tasks`. (Uma run combinada anterior falhou de forma transitória
  no `:spotlessKotlin` lendo um `.class` em `build/`; re-run isolado passou e o
  `spotlessApply` corrigiu uma violação real de linhas em branco no `when` de
  `visibleTurns`.)
- Schema `21.json` exportado e validado pelo `MigrationTestHelper` (SQL da
  migração confere com o schema gerado pelo Room).
- Push `0221a80` para `dev` (gates verdes, sem dado real no diff).

### Validação no aparelho (21/11 ~16:13, via adb, build v21)

- Banco ao vivo via `run-as` (cópia descartada após leitura): `user_version = 21`,
  só `chat_turns` (v19 fora); 5 turns, `inputsHash` preenchido em todos (zero
  `NULL`): `summary-2026-11-09` (SUMMARY, gravado hoje 15:05) e o REVIEW de 19/11
  têm o **mesmo** `inputsHash` (dedupe do re-consulta funcionando: reabrir o
  contexto não duplicou); o EXPLAIN corrente tem exatamente o hash do `explain ok`
  do logcat (fica fora do arquivo enquanto o card mostra).
- Feed íntegro: abertura, trava, explicação em 3 bolhas acentuada
  (`explain ok` + `review ok` no logcat), Retrovisor rolando até o prompt via chip.
- Histórico como timeline (resumo + 3 EXPLAINs antigos, sem duplicar explicação
  corrente nem review coberto) validado nos dados; abertura visual do sheet pelo
  adb não confirmada (toques no botão pequeno não acertaram) — **pedir ao
  usuário 0 para abrir "Histórico" e conferir/cancelar o apagar de um item**.
- Gates finais verdes: `./gradlew check spotlessCheck` (`BUILD SUCCESSFUL`,
  inclui `detekt`, `lint`, `koverVerify` e `spotlessCheck`) + proxy `test`
  com `--rerun-tasks`. (Uma run combinada anterior falhou de forma transitória
  no `:spotlessKotlin` lendo um `.class` em `build/`; re-run isolado passou e o
  `spotlessApply` corrigiu uma violação real de linhas em branco no `when` de
  `visibleTurns`.)
- Schema `21.json` exportado e validado pelo `MigrationTestHelper` (SQL da
  migração confere com o schema gerado pelo Room).

### Pendente

1. ✅ **Validado pelo usuário 0 no aparelho (21/11):** timeline do Histórico
   conferida (resumo + turns antigos, sem duplicação). Nada apagado.
2. Próxima sessão: input livre digitado — sessão-ADR (desenho + decisão, sem
   código), conforme prompt abaixo.

## Sessão 2026-11-21 — ChatTurn fatia 4: histórico como timeline (TDD)

**Objetivo:** fechar o epic (ADR 0054 passo 4): o arquivo vira continuação da conversa.

### Concluído

- **`CoachHistoryState.Ready(turns)`**: a VM mapeia via `ChatTurns.fromMemory`
  (paridade total das regras) em vez de montar `CoachHistory.view` na mão.
- **Apagar unificado**: `deleteHistoryTurn(turn)` remove as duas linhas (v19 +
  `chat_turns`); `deleteHistoryMessage/Summary` estendidos para a mesma paridade.
- **Card**: seções “Resumos/Conversa” viram lista intercalada (3 + “Ver conversa
  completa”), um diálogo de apagar genérico e tags por turn
  (`coach-history-turn/delete-turn-{id}`).
- **Testes**: `CoachHistoryTest` reescrito para turns (ordens, temas, fonte 200%,
  apagar item/resumo via turn) + VM (`turns` no lugar de messages/summaries,
  roteamento do delete unificado com as duas tabelas). Dois asserts com id fixo
  quebraram (UUID real no teste da VM) e viraram asserts por origem — teste honesto.
- **Sem** migração nova, sem dependência, sem número/treino tocado.

### Validação

- `:app:testDebugUnitTest --tests 'com.meucoach.app.ui.coach.*'` verde com
  `--rerun-tasks`; `check`, `spotlessCheck` e proxy `test` verdes.

### Validação no aparelho (21/11 ~15:09, via adb)

- Build da fatia 4 no aparelho: histórico abre sem títulos de seção (timeline
  única) e o apagar usa o diálogo genérico “Apagar este item do histórico?”;
  diálogo cancelado, nada apagado.
- Feed íntegro: abertura orientada a dados (“Boa tarde! Amanhã tem Fácil e
  conversável · 40 min…”), travas, explicação em 3 bolhas acentuada, Retrovisor
  rolando até o prompt. `explain ok` + `review ok` no logcat.
- Sem resumo gravado para este usuário ainda — intercalado resumo+turno fica para
  quando houver `recordSummary` em uso real.

### Pendente

1. `./install.sh` + conferir o histórico no aparelho (timeline intercalada, apagar item).
2. v21 (futura): remover escrita dupla e tabelas v19.

## Sessão 2026-11-21 — ChatTurn fatia 3: repository em `chat_turns` + paridade (TDD)

## Sessão 2026-11-21 — ChatTurn fatia 3: repository em `chat_turns` + paridade (TDD)

**Objetivo:** ler/escrever a timeline unificada (ADR 0054 §2.2/rollout passo 3):
escrita dupla temporária + export/delete/revogação cobrindo `chat_turns`.

### Concluído

- **Política:** `CoachMemoryPolicy.turnExpiresAt(createdAt, origin)` — 90 d para
  EXPLAIN/REVIEW, 180 d para SUMMARY (mesmo TTL das tabelas unificadas).
- **Repository:** `recordMessage/recordSummary` espelham em `chat_turns` (ids
  `message-{id}`/`summary-{semana}`, `expiresAt` por origem; resumo re-gravado
  substitui o turn; duplicata não duplica o turn); `observeTurns()` com os mesmos
  filtros de corrupção; poda por `expiresAt`; `clearAll` e `deleteTurn(id)` novos.
  Leitura antiga (`observeMessages/Summaries`) intacta — a troca é a fatia 4.
- **Paridade:** export inclui `coachTurns` (id/role/title/body/bullets/origin/
  weekStart?/createdAt/expiresAt); `deleteAllData` apaga e conta `coachTurns`
  (revogação via `clearAll` já cobria).
- **Testes:** 7 no repository (espelho, duplicata, re-gravação, ordenação +
  corrupção, poda, delete, clear) + 1 política + seed/asserts de export/delete.
  Inconsistência backfill×escrita pega em teste e alinhada (`message-{id}`).

### Validação

- `:core:data:testDebugUnitTest` e `:core:domain:test` (cheias, `--rerun-tasks`),
  `koverVerify`, `check`, `spotlessCheck` e proxy `test` verdes.

### Pendente

1. Fatia 4: `CoachHistoryState` com `List<ChatTurn>` + histórico como timeline.
2. v21 (futura): remover escrita dupla e tabelas v19.

## Sessão 2026-11-21 — ChatTurn fatia 2: entidade/DAO/`MIGRATION_19_20` (TDD)

## Sessão 2026-11-21 — ChatTurn fatia 2: entidade/DAO/`MIGRATION_19_20` (TDD)

**Objetivo:** persistência da timeline única (ADR 0054 §2.2): tabela `chat_turns`
+ backfill dourado, sem mudar leitura/escrita do app ainda.

### Concluído

- **`ChatTurnEntity`** (`chat_turns`, índices `createdAt`/`expiresAt` + único
  `(origin, weekStart)`) e **`ChatTurnDao`** (insert IGNORE, `observeAll`/`getAll`
  desc, poda por `expiresAt`, delete por id/total) — espelham o padrão v19.
- **`MIGRATION_19_20`**: cria tabela + índices e faz backfill — messages (TTL 90 d)
  e summaries (TTL 180 d), ids derivados (`message-{id}`, `summary-{weekStart}`),
  corrompidas (branco/JSON) de fora, tabelas v19 intactas para downgrade.
- **`MigrationTest` dourado**: v19 com 2 messages (1 corrompida) + 1 summary →
  `chat_turns` com 2 linhas, `expiresAt` exato, origem/`weekStart` certos, v19 intacta.
- **Fallout mecânico**: 16 testes 1→20 atualizados (migração na cadeia + versão 20 +
  nomes); demais asserts de versão usam a constante. Schema `20.json` exportado.
- **Sem** mudança de repository, UI, contrato ou dado real.

### Validação

- `:core:data:testDebugUnitTest` (cheia, `--rerun-tasks`), `check`,
  `spotlessCheck` e proxy `test` verdes.

### Pendente

1. Fatia 3: repository lendo `chat_turns` (escrita dupla temporária) + export/delete.
2. Fatia 4: `CoachHistoryState` com `List<ChatTurn>` + histórico como timeline.

## Sessão 2026-11-21 — ChatTurn fatia 1: domínio + ADR 0054 (TDD)

## Sessão 2026-11-21 — ChatTurn fatia 1: domínio + ADR 0054 (TDD)

**Objetivo:** abrir a fusão `messages+summaries → ChatTurn` (PRD_COACH_CHAT F3/pós-F4)
pela fatia sem risco: modelo puro + decisão de schema registrada, sem tocar em DB/UI.

### Concluído

- **`ChatTurn` puro** (`core/domain/coach/ChatTurn.kt`): `Coach(id, title, body, bullets,
  createdAt, origin)` com `Origin { EXPLAIN, REVIEW, SUMMARY }`; `You`/`System`
  seguem efêmeros (feed já os deriva do estado vivo).
- **`ChatTurns.fromMemory`** reutiliza `CoachHistory.view` (paridade total: resumo
  substitui review do mesmo hash, corrente/semana em revisão de fora) e intercala por
  `createdAt` desc (empate: resumo antes). IDs derivados estáveis.
- **ADR 0054** (`docs/adr/0054-chat-turn-memory-v20.md`): tabela `chat_turns` aditiva,
  `MIGRATION_19_20` com backfill + TTL por `expiresAt`, escrita dupla temporária,
  paridade de export/delete/revogação e rollout em 4 fatias.
- **Testes:** `ChatTurnTest` (5 casos); `DECISIONS.md` r1.67 (acrescentada, passado intacto).

### Validação

- `:core:domain:test` (cheia, `--rerun-tasks`) + `koverVerify`, `check`,
  `spotlessCheck` verdes. Sem migração, sem dependência, sem dado real.

### Pendente

1. Fatia 2: entidade/DAO/`MIGRATION_19_20` + backfill + `MigrationTest` dourado.
2. Fatia 3: repository em `chat_turns` + export/delete. Fatia 4: histórico como timeline.

## Sessão 2026-11-20 — F4-2b: system turns pós treino e pós import (TDD)

**Objetivo:** fechar o `PRD_COACH_CHAT` §7.2 com dois turns locais e determinísticos
(sem IA nova, sem CTA — deep-links já existem nos cards).

### Concluído

- **Treino feito:** `CoachNextContext.todaySession` (a sessão de hoje, mesmo `DONE` —
  o resolver já a ignorava para o "próximo"). `CoachDoneLabels.cheer` celebra com o
  título (“Boa! Fácil feito.”); prova/pendente/ausente → some.
- **Import de hoje:** `importedToday` via `ActivityRepository.observeLastImportedAt()` na
  zona do `TimeProvider`; `CoachImportLabels.ack` (“Recebi sua corrida. Já entrou na
  carga.”). Sem import hoje ou sem plano → some.
- **Refactor de fonte:** `RoomCoachNextSource` passou a beber do `CoachSignalsSource`
  compartilhado (Bloco B) em vez de 3 repos isolados — 6 params, detekt verde, e F1
  reage a import/execução como as outras fontes. Binding e `DataModuleTest` intactos.
- **UI:** `System` + bolha após o turn de check-in (abertura → check-in → treino →
  import → card). Tags `coach-system-done/done-cheer/import/import-ack`.
- **Testes:** `CoachDoneLabelsTest` (6) + `CoachImportLabelsTest` (4) + 3 na fonte Room
  (DONE/PLANNED de hoje, import hoje) + 3 regressões na tela. Detekt `LongParameterList`
  pego no gate e eliminado com o `coachSignals` (precedente do Bloco B), não suprimido.

### Validação

- `:app:testDebugUnitTest --tests 'com.meucoach.app.ui.coach.*' 'com.meucoach.app.coach.*'`
  verde com `--rerun-tasks`. `./gradlew check`, `spotlessCheck` e proxy `test` verdes.

### Pendente

1. `./install.sh` + conferir os turns no aparelho (treino feito / import de hoje).
2. F4 considerada encerrada após validação; próxima: a definir (observar 1 semana de uso).

## Sessão 2026-11-20 — F4-2a: system turn pós check-in (TDD)

## Sessão 2026-11-20 — F4-2a: system turn pós check-in (TDD)

**Objetivo:** primeira metade do `PRD_COACH_CHAT` §7.2: quando o check-in de hoje existe,
o feed mostra `System` (“Check-in feito ✓”) + resposta curta do coach, tudo local e
determinístico (sem IA nova).

### Concluído

- **`CoachCheckInLabels` puro:** `SYSTEM_LINE` + `ack(context)` — qualidade mantida segue
  “como planejado”; bloqueada reusa o `blockCopy` do card (mesma língua); sem prescrição,
  “a decisão sai no Hoje”. Sem check-in, véspera, prova ou sem assunto → `null` (some).
- **Fiação:** `CoachSystemLine` (linha quieta centralizada, `textTertiary`) + bolha de ack
  logo após a abertura, antes do card do dia. Aparece com ou sem opt-in (dado local).
- **Testes:** `CoachCheckInLabelsTest` (7 casos) + 2 regressões no `CoachScreenTest`
  (system turn com liberação; ausente sem check-in). `property-naming` do ktlint pego no
  gate e corrigido (`SYSTEM_LINE`).
- **Fora desta fatia (F4-2b):** system turns pós treino concluído/import (exigem sinais de
  atividade, fora do `CoachNextContext`).

### Validação

- `:app:testDebugUnitTest --tests 'com.meucoach.app.ui.coach.*'` verde com `--rerun-tasks`.
- `./gradlew check`, `spotlessCheck` e proxy `test` verdes.

### Pendente

1. `./install.sh` + conferir o system turn no aparelho (com check-in feito hoje).
2. Próxima: F4-2b — system turns pós treino/import.

## Sessão 2026-11-20 — F4-1: abertura do dia orientada a dados (TDD)

## Sessão 2026-11-20 — F4-1: abertura do dia orientada a dados (TDD)

**Objetivo:** primeira fatia do `PRD_COACH_CHAT` §7.1/F4: a bolha de abertura deixa de ser
genérica e passa a usar o `CoachNextContext` que a tela já tem.

### Concluído

- **`CoachOpeningLabels` puro** (app/ui.coach, espelha `CoachNextLabels`): `greeting(hora)` —
  Bom dia (5–11h), Boa tarde (12–18h), Boa noite (resto); `opening(context, hora)` com
  prioridade prova hoje (“boa prova!”) → prova amanhã → véspera de treino (“Amanhã tem
  {título} · {min}”, dado planejado do contexto, nunca como prescrito) → hoje sem
  check-in e sem prescrição (convite de check-in de 15 s) → genérica curta.
  Toda variante ≤140 chars (uma bolha).
- **Fiação:** `CoachScreen.openingText(next, hora)` — `Ready` usa o labels; `Empty`/
  `Onboarding`/`Error` inalterados. Sem fonte nova, sem motor, sem schema.
- **Testes:** `CoachOpeningLabelsTest` (7 casos: saudação, prova hoje/amanhã, véspera,
  check-in, genérica com prescrição, teto de 140) + 2 regressões no `CoachScreenTest`
  (abertura de prova, abertura sem check-in) + 1 teste atualizado para a copy de véspera.
- **Fora desta fatia:** system turns pós-evento (7.2), nome na saudação (contexto não
  carrega nome), prova com data distante (genérica).

### Validação

- `:app:testDebugUnitTest --tests 'com.meucoach.app.ui.coach.*'` verde com `--rerun-tasks`.
- `./gradlew check`, `spotlessCheck` e proxy `test` verdes.

### Pendente

1. `./install.sh` + conferir a abertura no aparelho (prova/véspera/check-in conforme o dia).
2. Próxima: F4-2 — system turns pós check-in/treino/import (7.2).

## Próxima sessão — F4-1 (abertura do dia orientada a dados)

Ver **`docs/PRD_COACH_CHAT.md`** §7.1/F4. Primeira fatia pequena: a bolha de abertura
deixa de ser genérica (“Oi, bora ver o que importa?”) e passa a usar o `CoachNextContext`
que já existe (prova hoje/amanhã, véspera de treino, check-in pendente, saudação por hora)
via `CoachOpeningLabels` puro + TDD. Fora desta fatia: system turns pós-evento (7.2),
nome do corredor na saudação (contexto não carrega nome) e qualquer mudança de motor/schema.

## Sessão 2026-11-20 — Coach v3: ecos, Retrovisor e fade (TDD)

**Objetivo:** executar a fatia do `docs/HANDOFF_COACH_V3.md` §4: os 3 itens de código
(dedup, Retrovisor alcançável, fade) + deixar a acentuação pronta para verificação
pós-redeploy.

### Concluído

- **Ecos sem duplicata:** `CoachScreen` ganhou `addEcho` (ignora se o último eco for
  igual); os 5 pontos de `userEchoes.add` (explicar/perdido/30min/ajustar/semana
  passada) passam por ele. O mesmo chip tocado duas vezes gera 1 bolha.
- **Retrovisor sempre alcançável:** chip “Retrovisor” (`coach-quick-retro`) no rodapé,
  logo após “Explica a semana” (espelha a ordem do feed: explicação → retrovisor →
  replan). Tocar rola até o `coach-retro-prompt` (`retroY` via `onGloballyPositioned` +
  `animateScrollTo`, mesmo padrão do `explainY`). Prompt inline mantido, sem sheet novo.
- **Fade discreto:** gradiente de `0.86f` para `0.94f` e spacer final de 32 dp para
  40 dp; o texto do último chip continua legível. Sem teste de pixel (validar no print).
- **Acentuação:** o prompt com acentos (`017a23a`) já está no código e o proxy segue
  14/14; o container do Dokploy ainda é o antigo — **redeploy pendente**, verificação
  dos acentos fica para o aparelho.
- **Spotless de quebra:** `SYSTEM_REPLAN` no proxy estourou 120 cols desde o `017a23a`;
  só requebrei a concatenação da string (conteúdo do prompt idêntico).
- **Testes:** 2 regressões novas no `CoachScreenTest` (eco único após duplo toque;
  `coach-quick-retro` deixa o prompt visível). Suíte `ui.coach.*` verde com `--rerun-tasks`.
- **Sem** migração, sem dependência nova, sem dado real, sem mudança de motor/ciência/schema.

### Validação

- `:app:testDebugUnitTest --tests 'com.meucoach.app.ui.coach.*'` (135 testes) verde com `--rerun-tasks`.
- `./gradlew check`, `spotlessCheck` e proxy `test` verdes.

### Validação no aparelho (20/11 ~22:37, via adb)

- **Acentos OK:** redeploy confirmado — a explicação regenerada às 22:37 veio acentuada
  (“Você já fez o longo de 34 min e o leve de 25 min; falta o rodado leve de domingo.”,
  “Fácil e conversável”, “decisão”, “calibração”, “então”). GLM respeitou; sem trocar modelo.
- **Dedup OK:** dois toques reais no “Explica a semana” → 1 eco “Pode explicar minha semana?”;
  `explain ok`/`review ok` no logcat a cada retry.
- **Retrovisor OK:** chip no rodapé rola o feed até o prompt com “Semana passada / Evolução /
  Histórico” visíveis (estavam abaixo da dobra — era só isso).
- **Fade OK:** “Perdi treino” legível na borda (fade só insinua rolagem).
- Screenshots em `/tmp/opencode/coach-v3/` (fora do repo; apagar ao final).

### Pendente

1. Se validada (está): F4 (roteiros diários) do `PRD_COACH_CHAT`.

## Sessão 2026-11-20 — Coach v2: conversa de verdade (replanejamento da tela)

**Objetivo:** responder ao feedback de que a aba Coach ficou confusa: menos cartões, mais conversa, retrovisor sob demanda e anexos compactos.

### Diagnóstico

- A tela abria com **três cartões grandes** (o que importa hoje, travas, ajustar a semana) antes de qualquer conversa.
- Revisão, evolução e histórico ficavam **sempre empilhados** no feed, mesmo quando o usuário só queria saber o treino do dia.
- O feed repetia avatares “C” em cada bolha e a explicação longa ocupava a tela inteira.

### Concluído

- **Feed enxuto:** header com ícone de info, divisor “Hoje”, 1 bolha de abertura e um **anexo compacto do dia** (headline, planejado, motivo, prontidão e “Ver no Hoje”).
- **Travas:** só aparecem quando existem; viram bolhas curtas (2 + “Ver mais”), sem cartão vazio nem overline.
- **Replan:** o `CoachReplanCard` saiu do feed; “Ajustar a semana”, “Perdi um treino” e “Só tenho 30 min” continuam nos quick replies e nos sheets existentes. Arquivo removido.
- **Explicação:** vira no máximo 3 bolhas (2 primeiras + pergunta final) com “Ver detalhes”; o meio e os bullets ficam no anexo. Sem paredes de texto.
- **Retrovisor sob demanda:** uma bolha “Quer olhar pra trás?” com chips “Semana passada”, “Evolução” e “Histórico”. Revisão e evolução só entram no feed quando tocadas (com bring-into-view); histórico abre em **bottom sheet** com rolagem.
- **Visual:** sem avatares repetidos no feed (o avatar fica no header, como chat direto); anexos com borda sutil; composer de uma linha; últimos 2 ecos no rodapé; 4 quick replies no rodapé (sem duplicar “Semana passada”).
- **Lapidação pós-print:** chips do rodapé encurtados + fade na borda; retrovisor virou text buttons (não compete com os chips); fallback “Tentar de novo” virou text button; trava começa com “Um cuidado:”; CTA do dia vira “Ver como correr hoje” (hoje) ou “Ver o plano” (futuro).
- **Go:** default `COACH_GO_MODELS` agora tenta `glm-5.3-flash` primeiro e `deepseek-v4.1-flash` depois; o log de 19:35 ainda mostrava o DeepSeek estourando 15 s e o OpenRouter free em 429. Proxy 14/14.
- **LLM funcionando (19:55):** device mostra `explain ok` e `review ok`; o fallback sumiu. O texto chegou sem acentos (“entao”, “sessoes”) porque o próprio system prompt estava em ASCII; prompts reescritos em pt-BR com acentuação e teste exigindo “acentuação correta”. Precisa redeploy do proxy.
- **Testes:** `CoachScreenTest`, `CoachHistoryTest` e `CoachExplanationCardTest` atualizados; novo teste de explicação longa que preserva a pergunta final e esconde o meio; 133 testes do Coach verdes.

### Validação

- `:app:testDebugUnitTest --tests 'com.meucoach.app.ui.coach.*'` (133) verde; `spotlessApply` e `check` em seguida. Sem migração, sem dependência nova, sem dado real.

### Pendente

- `./install.sh` com o token e validação visual no aparelho (dark/light, fonte 200%, chips, sheets, sem sobreposição).
- **Dokploy:** rebuild/redeploy a partir do commit novo (o push `455511c` já foi feito; o container das 18:49 ainda é o antigo, com `/zen/go`). Confirmar `upstream=go ... 200`.
- Observar 1 semana: unificar mensagens + resumos + eventos num `ChatTurn` persistido.

### Próximo passo

1. Redeploy do proxy + `COACH_GO_API_KEY`/região Global; conferir logs.
2. Instalar e validar o Coach v2 no aparelho.
3. Se validado: F4 (roteiros diários) do `PRD_COACH_CHAT`.

## Sessão 2026-11-20 — F3-bolhas (chat sem paredes de texto) + checklist do upstream

**Objetivo:** executar o checklist §3 do handoff (Dokploy + aparelho) e, só então, implementar a F3-bolhas do §4 com TDD.

### Concluído

- **Checklist Dokploy:** logs de 17:32 seguem degradados — Go `deepseek-v4.1-flash` timeout 15 s, `openrouter/free` timeout, `super-vl` timeout, `gemma` 429; `review latencyMs=45297`. Failover correto, **sem `upstream=go ... 200`** ainda.
- **Checklist aparelho:** "Tentar de novo" às 14:40 → `review ok` (IA serviu a revisão) + `explain io: timeout` → fallback falado, sem crash. Captura confirmou o problema da F3-bolhas: explicação em parede de texto + tabela "O que o motor registrou" no fluxo.
- **Splitter puro:** `CoachBubbles.split` (frases ≤140, quebra só em palavra inteira, pergunta final sozinha, whitespace normalizado) + `CoachBubblesTest` (7 casos).
- **Explicação/revisão em bolhas:** `CoachBubbleSequence` (avatar só na 1ª), título/corpo fatiados; bullets da explicação em "Ver detalhes"; revisão com números/observações em "Ver números" — a observação determinística agora aparece mesmo com `Ready` (antes sumia).
- **Progresso:** 1 bolha de adesão + agregados em "Ver números".
- **Fallback:** só a fala do `CoachFallbackLabels` + "Tentar de novo"; saíram a linha duplicada "Me enrolei aqui…" e o "Desativar IA" do feed (ação só no "Como funciona"). Sem sobreposição (Column).
- **Chrome:** header "motor no comando" (estado da IA no sheet), chips com end-padding, histórico sem "Conversa" duplicada, composer em uma linha.
- **Upstream/Go:** doc atual confirma chave pessoal em Console → Account → Personal API keys (service account do print autentica, mas não é a via recomendada para a cota Go); default do proxy corrigido para `https://opencode.ai/inference/go/openai/v1/chat/completions` (o `/zen/go` era alias não documentado). Proxy 13/13.
- **Testes:** 131 testes do Coach verdes (novos `CoachBubblesTest` + `CoachBubbleCardsTest`; `CoachScreenTest`/`CoachHistoryTest`/`CoachExplanationCardTest` atualizados).

### Validação

- `:app:testDebugUnitTest --tests 'com.meucoach.app.ui.coach.*'` (131), `assembleDebug`, `detekt`, `lintDebug`, `spotlessCheck`, proxy `test` verdes. Sem migração, sem dependência nova, sem dado real no diff.

### Pendente

- **Dokploy:** colar a chave pessoal do workspace Go em `COACH_GO_API_KEY`, confirmar **Settings › Privacy → Regions → Global** para DeepSeek V4.1 Flash e redeploy; esperar `coach upstream=go ... 200`. Se seguir lento: `COACH_UPSTREAM_TIMEOUT_MS=10000` ou `COACH_GO_MODELS=glm-5.3-flash` (ou `kimi-k3`).
- **Aparelho:** `./install.sh` com o token e validar a F3-bolhas (bolhas ≤140, "Ver números", fonte 200%, dark/light, sem sobreposição).
- Observar 1 semana: unificar card replan × quick replies; fundir `messages+summaries+eventos` num `ChatTurn` persistido.

### Próximo passo

1. Chave/região + redeploy + 10 linhas `coach upstream`.
2. Instalar e validar a F3-bolhas no aparelho.
3. Se validada: F4 (roteiros diários) do `PRD_COACH_CHAT`.

## Sessão 2026-11-20 — Handoff da retomada (Go degradado + F3-bolhas adiada)

**Objetivo:** deixar a próxima sessão começando do zero, sem depender de memória.

### Concluído

- **Evidência do Dokploy (17:26):** Go (`deepseek`) timeout, `openrouter/free` timeout, `super-vl` timeout, `gemma` 429 — failover funcionou (tentou tudo, logou tudo, fallback correto). ID do DeepSeek validado indiretamente (timeout, não 404).
- **Handoff criado:** `docs/HANDOFF_COACH_UPSTREAM_E_BOLHAS.md` — estado, evidências, checklist de retomada (§3), spec da F3-bolhas (§4) e prompt pronto (§5). Implementação da F3-bolhas **explicitamente adiada** a pedido do usuário.

### Pendente (próxima sessão, ver handoff §3)

1. Dokploy: deploy verde + 10 linhas `coach upstream`.
2. Aparelho: retry + `logcat -s Coach`.
3. Se lento: `COACH_UPSTREAM_TIMEOUT_MS=10000`, outro modelo Go, ou aceitar fallback.
4. Só então: F3-bolhas do handoff §4.

## Sessão 2026-11-20 — Go pede `x-opencode-session` (400 MissingSessionID)

**Objetivo:** fazer o Go rotear (logs do Dokploy mostravam 400 em tudo).

### Concluído

- **Causa:** Go exige `x-opencode-session` estável por conversa + UA própria; sem isso, 400 e nada roteia.
- **Fix:** proxy envia `x-opencode-session = meucoach-coach-{kind}-{inputsHash}` (só hash, sem dado) e `User-Agent: MeuCoach-Coach/1.0`; 4xx não abortam mais a cadeia (guardam o 1º erro duro e seguem; esgotou tudo, o erro duro vence o 502).
- **Testes:** proxy 12/12 (`sessionIdFor` incluso). App sem toque.

### Validação

- Proxy `test` + `spotlessCheck` verdes. Sem migração, sem dado real.

### Pendente

- Redeploy + `Tentar de novo`; esperar `coach upstream=go ... 200` no Dokploy (se 4xx persistir, o OpenRouter assume sozinho e o log mostra o erro real).

## Sessão 2026-11-20 — Upstream duplo no proxy (Go primário)

**Objetivo:** usar a assinatura OpenCode Go do usuário 0 como IA do Coach, com OpenRouter de fallback.

### Concluído

- **Proxy agnóstico a provedor:** `UpstreamTarget` + `buildChain()` puros — Go (`COACH_GO_URL`/`COACH_GO_API_KEY`/`COACH_GO_MODELS`, default DeepSeek V4.1 Flash) primeiro, OpenRouter depois; sem chave do Go, comportamento idêntico ao de antes. Headers iguais (Bearer), mesmo corpo JSON — app e validador intactos, sem mudança de contrato.
- **Escolha do modelo:** DeepSeek V4.1 Flash (maior cota do Go, $100/mês, $0,14/$0,28 por 1M; Muse Spark descartado — exige treino com os dados). Confirmar id exato via `GET /zen/go/v1/models`; 404 cai no fallback sozinho.
- **Docs:** addendum no ADR 0051 (envs, ressalvas off-label/cota/região Global/treino-com-dados), PRD e handoff atualizados.
- **Testes:** proxy 10/10 (cadeia Go-primeiro, degradações, tripwire inkling). App sem toque — mesmo contrato.

### Validação

- Proxy `test` + `spotlessCheck` verdes. Sem migração, sem dependência nova, sem dado real.

### Pendente

- **Você no Dokploy:** adicionar `COACH_GO_API_KEY` (e checar região Global p/ DeepSeek) + rebuild. Sem a env, segue só OpenRouter.
- Depois: `Tentar de novo` no aparelho + `logcat -s Coach` (`coach upstream=go model=deepseek...` no log do Dokploy).

## Sessão 2026-11-20 — Diagnóstico do 502: inkling morto + router lento

**Objetivo:** entender por que a IA parou de responder (502 em explain/review desde ~13:40).

### Concluído

- **Causa raiz (logs do Dokploy):** `openrouter/free` e `super-vl` com timeout de 15 s; `thinkingmachines/inkling-2-small:free` com **404** — ID aposentado pelo OpenRouter (confirmado na lista viva de `/api/v1/models`: 12 ids `:free`, sem inkling).
- **Fix:** cadeia vira `openrouter/free` → `super-vl` → `google/gemma-4-31b-it:free` (Gemma IT ao vivo, bom em JSON/pt-BR). `DEFAULT_MODELS` agora é `internal` + teste-tripwire (`default chain routes free first with live fallbacks`) que barra ids mortos conhecidos.
- **Comportamento validado:** proxy `/health` 200 + 401 sem token; app caiu no fallback determinístico sem crash durante o outage.

### Validação

- Proxy `test` verde (6/6), `spotlessCheck` verde. Sem mudança de contrato, schema ou app.

### Pendente

- Redeploy via push; `Tentar de novo` no aparelho. Se o router seguir lento, a cadeia cai para `super-vl` → `gemma` sozinha.
- Futuro: ler `coach model=... status=...` no Dokploy para afinar; `OPENROUTER_TIMEOUT_MS` continua ajustável por env.

## Sessão 2026-11-20 — Rota padrão da IA vira openrouter/free

**Objetivo:** colocar a rota unificada gratuita do OpenRouter como padrão do proxy.

### Concluído

- **`DEFAULT_MODELS` reordenado:** `openrouter/free` → `super-vl` → `inkling-2-small` (antes: `super-vl` primeiro). Os outros dois seguem como fallback automático; `OPENROUTER_MODELS` continua sobrescrevendo tudo.
- **Docs:** cadeia atualizada no `PRD_IA_COACH.md`.

### Validação

- Proxy `test` verde (5/5). Sem mudança de contrato, schema ou app.

### Pendente

- Redeploy automático via push; conferir `logcat -s Coach` (`explain ok` / `review ok`) no aparelho.

## Sessão 2026-11-20 — Coach chat F3 (timeline consistente)

**Objetivo:** responder à auditoria da timeline (PRD_COACH_CHAT F3 revisada): rodapé fixo com ecos-ponte, Desativar no sheet, histórico colapsado — sem reescrever fontes.

### Concluído

- **Feed + rodapé:** tela vira `header rolável + feed (weight 1f) + rodapé fixo` (ecos, typing, quick replies em linha rolável, composer). Header fixo foi descartado: em fonte 200% o cromo espremia o feed a zero (regressão real, coberta por teste).
- **Eco-ponte:** chip mostra sua mensagem no rodapé e rola até o destino (explicação/revisão via `bring-into-view`) ou abre o fluxo (pickers). Fim dos ecos órfãos no meio do feed.
- **Desativar IA:** sai do feed, vira ação destrutiva no sheet "Como funciona" (tag `coach-disable` preservada).
- **Histórico:** 1 resumo + 2 turnos + "Ver conversa completa (N)" / "Mostrar menos"; apagar bloco/item intacto.
- **Hotfix pós-aparelho:** o `Box` de medição empilhava card + ações do fallback (texto sobreposto); trocado por `Column` + regressão (`acoes do fallback ficam abaixo do cartao sem sobrepor`). Causa externa naquele dia: upstream OpenRouter 502 (proxy `/health` 200) — fallback determinístico segurou sem crash.
- **Regressão:** 3 testes novos no `CoachScreenTest` (Desativar no sheet, explica-chip com retry, sem sobreposição) + 1 de histórico longo; 118+ testes do Coach verdes; ordem replan→explicação preservada.

### Validação

- `:app:testDebugUnitTest` (coach/replan/application), `assembleDebug`, `detekt`, `lintDebug`, `spotlessCheck` verdes.
- Sem migração, sem dependência nova, sem dado real no diff.

### Pendente

- `./install.sh` + validar no aparelho: rodapé fixo ao rolar, eco-ponte rolando até o destino, sheet com Desativar, histórico colapsado, fonte 200%.
- Observar 1 semana: unificar card replan × quick replies; fundir `messages+summaries+eventos` num `ChatTurn` persistido.

### Próximo passo

1. Instalar e conferir a F3 no aparelho.
2. Se validada: F3 considerada concluída; próxima é polimento (F4 roteiros diários) ou o Bloco C do handoff.

## Sessão 2026-11-20 — Coach chat F2 (voz do treinador)

**Objetivo:** dar voz de treinador à timeline da F1: fim dos overlines burocráticos, fallback em 1ª pessoa, trava de tamanho no validador e prompts do proxy como mensageiro (PRD_COACH_CHAT F2).

### Concluído

- **Header:** "Como funciona" com `endPadding` de 44dp — não fica mais sob a engrenagem global.
- **Labels humanos:** `O que importa hoje`/`Dia de prova`, `O que pode te travar`, `Precisou mudar alguma coisa?`, `Sobre a sua semana`, `Sobre a semana passada`, `Sua evolução`, `Nossa conversa` (antes: overlines em caixa alta).
- **Fallback falado:** `CoachFallbackLabels` em 1ª pessoa ("Me enrolei aqui — tenta de novo em instantes?") e `reason` técnico nunca na UI (inclui o novo motivo "longa demais").
- **Validador:** `MAX_TOTAL_CHARS = 2000` (guarda contra completion descontrolada; brevidade 3×140 fica nos prompts). 2 testes novos, 13/13 verdes.
- **Proxy:** `SYSTEM_EXPLAIN/REVIEW` reescritos (WhatsApp, 2ª pessoa, ≤3 msgs de 140 chars, fecha com pergunta/ação, sem 3ª pessoa institucional). Contrato intacto (title/body strings, sem números novos, sem códigos). Teste novo "speak as a chat coach" verde (5/5 no proxy).
- **Regressão:** testes de tela atualizados para os novos labels/copy (43+ testes do Coach verdes); ordem replan→explicação preservada.

### Validação

- Proxy `test` (5/5), `:core:domain:test` + `koverVerify`, coach/replan/app suites, `assembleDebug`, `detekt`, `lintDebug`, `spotlessCheck` verdes.
- Sem migração, sem dependência nova, sem dado real no diff.

### Pendente

- **Redeploy do proxy no Dokploy** (rebuild; sem isso o aparelho segue com a voz antiga — o app já protege via validador/fallback).
- Validar no aparelho: header sem sobreposição, labels novos, fallback falado e respostas curtas em 2ª pessoa após o redeploy.
- F3 (timeline única: arquivo vira conversa) só após F2 validada.

### Próximo passo

1. Redeploy do proxy + `./install.sh` e conferir a voz nova no aparelho.
2. Iniciar F3 do `PRD_COACH_CHAT` (fusão `messages+summaries+eventos`).

## Sessão 2026-11-20 — Coach chat F1 (timeline de conversa)

**Objetivo:** dar a primeira cara de conversa à aba Coach (PRD_COACH_CHAT F1) sem tocar em motor, schema ou proxy: header de conversa, bolhas, quick-replies que viram mensagem sua, "digitando…", "Como funciona" e composer futuro.

### Concluído

- **PRD:** `docs/PRD_COACH_CHAT.md` v0.1 (persona, turnos, roteiros, prompts, fases F0–F4).
- **Chat chrome:** `CoachChatComponents.kt` (header com status + info, `CoachBubble`/`UserBubble`, `CoachTyping`, `CoachQuickReplies`, `CoachHowItWorksSheet`, `CoachComposerHint`). Só apresentação; nenhum número novo.
- **Timeline:** `CoachScreen` vira coluna de conversa (`coach-timeline`) com abertura ("Opa, bora ver o que importa hoje?"), cards existentes como anexos na mesma ordem (replan antes da explicação preservado), ecos seus via quick-reply (`Perdi o treino de ontem`, `Só tenho 30 min na quinta`, `Pode explicar minha semana?`, `Como foi minha semana passada?`, `Quero ajustar a semana`), typing no loading e composer desabilitado honesto.
- **Voz:** disclaimers de engenharia saem do corpo (`O motor decide…`, `A IA só reescreve…`, `Sem nota…` em Next/Explanation/Review/Progress) e vão para o sheet único "Como funciona o Coach".
- **Regressão:** 6 testes novos no `CoachScreenTest` (header + sheet, abertura, 2 echoes com callback, typing, composer). 43 testes do Coach verdes; ordem replan→explicação preservada.

### Validação

- `:app:testDebugUnitTest --tests 'com.meucoach.app.ui.coach.*'` verde (43 testes).
- `:app:assembleDebug`, `:app:detekt`, `:app:lintDebug` e `spotlessCheck` verdes.
- Sem migração, sem dependência nova, sem dado real no diff.

### Pendente

- Validar no aparelho: cara de chat em dark/light, fonte 200%, TalkBack por bolha, build com/sem token.
- F2 (voz nova: persona nos prompts + fallback falado + fim dos overlines) só após F1 validada.

### Próximo passo

1. Rodar `./install.sh` e conferir a timeline no aparelho.
2. Iniciar F2 do `PRD_COACH_CHAT` (persona + `SYSTEM_EXPLAIN/REVIEW` + validador com limite de tamanho).

## Sessão 2026-11-20 — Ver mais indevido + diff idêntico no replanejamento

**Objetivo:** corrigir dois achados validados no aparelho (SM-S928B via `adb`): (1) “Ver mais” aparecendo com o rationale cabendo em 2 linhas; (2) “Ver o que mudou” abrindo um “Muda” com título/duração idênticos antes/depois.

### Concluído

- **Causa 1:** `PlanWeekCard` mostrava o toggle por `rationale.length > 90`; o rationale vigente tinha 93 chars e cabia em 2 linhas. Troca para overflow real (`onTextLayout.hasVisualOverflow`, com estado zerado por rationale), seguindo o padrão do `CoachExplanationCard`. Constante `PLAN_RATIONALE_PREVIEW` removida.
- **Causa 2:** a revisão vigente era `PROFILE_CHANGED` com diff só no alvo (mesmo título/duração, alvo de FC alguns bpm diferente no Dom futuro). O `ReplanChangeUi.label()` mostra só título/duração (conforme `COMMUNICATION.md`), então o “Muda” parecia idêntico. Domínio mantido (ADR 0028 §3.8: mudança de alvo gera sugestão); o fix é de display.
- **Display do diff:** `ReplanChangeUi` ganhou `previousTargetLabel`/`nextTargetLabel` via `PrescriptionTargets.shortLabel()` (FC/ritmo/esforço/zona); `ReplanChangeRow` não duplica mais “X → X” (mostra o rótulo uma vez) e exibe a linha do alvo (`A → B`) quando ele muda.
- **Regressão:** `TodayPlanTest.hides the expand toggle when rationale fits in two lines`; `TodayReplanTest.shows the target change when session labels are identical` (sem seta duplicada + linha do alvo) e `formats the leading heart-rate target for the diff`.
- **Privacidade:** banco copiado via `run-as` para `/tmp` fora do repo e apagado após a leitura; nenhum dado real no diff.

### Validação

- `./gradlew :app:assembleDebug`, `:app:detekt` e `spotlessCheck` verdes.
- `:app:testDebugUnitTest` para `today.*`, `replan.*` e `CoachScreenTest` verdes.
- `check` completo: 1118 testes com 1 falha flaky fora do escopo (timeout/concorrência de `Main` em `MetricsImport`/`CoachViewModel`, passa isolado; sem código compartilhado com este diff).
- Validado no aparelho pelo usuário 0 em 20/11/2026: rationale curto sem “Ver mais”, rationale longo com expandir/recolher, e “O que mudou” com rótulo único + linha do alvo.

### Pendente

- Decidir se regra/mudança só de `ruleIds` (sem diferença visível nem de alvo) deve continuar gerando versão — hoje gera por ADR 0028 §3.8.

### Próximo passo

1. Retomar o Bloco C — F4 correto, conforme o handoff.

## Sessão 2026-11-20 — install.sh para as duas máquinas Linux

**Objetivo:** fazer o `install.sh` funcionar nas duas máquinas de desenvolvimento sem editar arquivos rastreados e sem perder dados quando a assinatura do APK muda.

### Concluído

- **JDK portátil:** `mise.toml` passou de um patch fixo (`17.0.2+8`/`17.0.21`) para `java = "17"`; cada máquina resolve o patch 17.x que tem instalado. O script usa `mise exec` quando disponível e cai para `JAVA_HOME`/`java` (17+) sem depender do caminho do SDK.
- **Keystore compartilhado:** `--export-key`, `--import-key` e `--keystore-info` copiam/conferem o debug keystore que o Gradle realmente usa. O caminho é descoberto por `:app:signingReport`, então funciona com `~/.config/.android`, `~/.android` ou `ANDROID_USER_HOME`; o SHA-256 é calculado pelo certificado exportado.
- **Instalação:** `adb` é localizado por `ADB`/PATH/`ANDROID_HOME`/`ANDROID_SDK_ROOT`/`local.properties`/`~/Android/Sdk`/`/opt/android-sdk`; múltiplos aparelhos orientam `ANDROID_SERIAL`.
- **Assinatura incompatível:** o script explica como sincronizar o keystore e só faz backup (`run-as`) + desinstalação + restauração após confirmação (`-y` automatiza). Se o app não for debugável, exige confirmação explícita de perda de dados.
- **Privacidade:** backup e exportação recusam caminhos dentro do repositório; o keystore nunca é commitado.

### Validação

- `bash -n install.sh`, `./install.sh --help` e `./install.sh --keystore-info` verdes.
- `./gradlew check` e `./gradlew spotlessCheck` verdes.
- SHA-256 do `--keystore-info` igual ao `:app:signingReport` (`24:5A:...:A5:05`).
- `--export-key`/`--import-key` de ida e volta com o mesmo fingerprint; `--export-key` dentro do repo recusado.
- Aparelho real (SM-S928B): `adb install -r` preservou os dados (assinatura local igual à instalada); `--backup`/`--restore` reais com SHA-256 idêntico de DB/prefs/files e app abrindo a frio em 838 ms.
- Nenhum dado real, token ou keystore no diff.

### Pendente

- Na outra máquina: `./install.sh --import-key <arquivo exportado>` e validar `adb install -r` preservando os dados no aparelho.

### Próximo passo

1. Sincronizar o keystore entre as duas máquinas e rodar `./install.sh` em cada uma.
2. Retomar o Bloco C — F4 correto, conforme o handoff.

## Sessão 2026-11-19 — Bloco B: reatividade de F2/F4/explicação/revisão

**Objetivo:** fazer as fontes do Coach reagirem a importação, check-in, execução, plano/replanejamento e prova, sem reabrir o app; e corrigir a explicação velha após “Ajustar a semana” (P-05/P-11).

### Concluído

- **Sinais compartilhados:** `CoachSignalsSource` (`RoomCoachSignalsSource`) observa check-ins, métricas, atividades, última importação e execuções em uma única emissão (`PersistedTrainingSignals`); `TrainingSignalSource` monta o snapshot a partir dessa leitura, sem cada source consultar o banco de novo.
- **F2:** `RoomCoachGuardsSource` combina perfil, semana persistida (`observeWeek`), provas e os sinais reativos. Importar corrida, fazer check-in, concluir/editar/apagar execução, aceitar replanejamento e criar/alterar/encerrar prova reemitem as guardas.
- **F4:** `RoomCoachProgressSource` observa as mesmas escritas, as quatro semanas fechadas e a semana corrente; cada emissão monta as 4 semanas uma única vez pelo `WeeklyReviewAssembler`, sem duplicar o cálculo no coletor.
- **Revisão:** `RoomCoachReviewSource` observa a semana fechada, a semana corrente, perfil, provas e sinais; importação, conclusão, check-in, mudança de plano e prova na semana fechada reemitem a revisão.
- **Explicação:** `RoomCoachPlanSource` passou a usar `observeWeekRecord` (conteúdo + `inputsHash` + `version`, leitura transacional); o `CoachViewModel` invalida o contexto anterior e recalcula quando o plano/versão/hash muda, mesmo com o mesmo `inputsHash`. `TrainingPlanRepository.getWeekRecord` agora lê plano+sessões em uma transação.
- **Sem escrita:** nenhuma fonte escreve prescrição, plano ou perfil; sem migração, sem dependência e sem mudança no motor/`ApplyReplan`.
- **Testes:** 2.566 no repositório (1178 domain / 1115 app / 233 data / 40 model), 0 falhas. Novos: `CoachPlanSourceTest` (4), `CoachSourceReactivityTest` (5, segunda emissão em Room in-memory), `CoachViewModelTest` de replanejamento (1) e `TrainingPlanRepositoryTest` de `observeWeekRecord` (1).
- **Docs:** `TESTING` (contagens e cobertura da reatividade), `DECISIONS` r1.66 e `ARCHITECTURE` (composição reativa do Coach), este diário e o handoff.

### Pendente

- Validar no aparelho o fluxo completo: importar corrida, check-in, concluir treino e aceitar “Ajustar a semana” conferindo F2/F4/revisão/explicação sem reabrir o app.
- Bloco C (F4 correto) e Bloco D (qualidade/performance/acessibilidade) seguem fora desta fatia; S1–S6 continuam fora.

### Próximo passo

1. Rodar `./install.sh` e validar os quatro fluxos de reatividade no aparelho.
2. Iniciar o Bloco C — F4 correto (`strongMinutes`/base real, alvo, exclusões e legado), conforme o handoff.

## Sessão 2026-11-19 — Bloco A: F1 verdadeiro

**Objetivo:** fazer o card de maior hierarquia dizer a verdade, separar o Coach local da IA e fechar o gate do detekt (P-01, P-02, P-03, P-04, P-09, P-10, P-12).

### Concluído

- **Domínio:** `CoachNextSubject` (`Training`/`Race`) e `CoachNextResolver` com precedência de prova (hoje/amanhã, antes da próxima sessão ou sem sessão restante); `CoachResponseValidator.forbiddenTokens` agora usa limite de palavra (`atl` não casa “atleta”, `ctl` não casa “controle”).
- **App/source:** `CoachNextContext` carrega sujeito (sessão ou prova), `hasPlan`/`hasProfile`, prescrição vigente, prontidão, check-in e sono; `RoomCoachNextSource` combina plano, perfil, check-in, métricas e provas (F1 reage a dados novos). Prova nunca pede prescrição.
- **Card F1:** headline usa a prescrição (título/duração prescritos; REST sem duração) e o planejado vira linha secundária; sem prescrição o treino é rotulado “Planejado:”; prova mostra “Dia de prova” sem sessão artificial; semáforo de hoje com rótulo+score+sono e sem semáforo para amanhã; check-in ausente oferece “Fazer check-in”; `unlockHint` cru e ACWR nunca são renderizados (copy por motivo).
- **Consentimento:** F1/F2/F4 e replan aparecem sempre; o opt-in controla só explicação/revisão. “Depois” mantém CTA persistente “Ativar IA”; fallback exibe copy de corredor, não o `reason` técnico.
- **Estados vazios:** `Onboarding` (sem perfil/plano) é um único card com CTAs para Perfil, Calibração e Importação; `Semana concluída` só com plano e nada pendente. Nada de “Monte seu plano” + “Nenhum bloqueio” juntos.
- **Gate:** `CoachSources` agrupa as fontes e elimina o `LongParameterList`; condição de VDOT simplificada (`ComplexCondition`). `./gradlew check` verde.
- **Testes:** 2.555 no repositório (1178 domain / 1105 app / 232 data / 40 model), 0 falhas. Novos: precedência de prova, prescrição divergente/REST, prontidão/sono, onboarding, consentimento local, fallback sem código e “atleta”.
- **Docs:** `TESTING` (contagens e cobertura dos novos testes), `DECISIONS` r1.65, este diário e o handoff. Sem migração, sem dependência e sem regra de treino nova.

### Pendente

- Validar no aparelho: build com/sem token, prova hoje/amanhã, check-in → prontidão, offline, fonte 200% e TalkBack (roteiro do Bloco D).
- Bloco B (reatividade de F2/F4/explicação/revisão), Bloco C (F4 correto) e Bloco D (qualidade) seguem conforme o handoff.

### Próximo passo

1. Rodar `./install.sh` e conferir o card F1 nos cenários de prova/check-in.
2. Iniciar o Bloco B — F2/F4 e explicação reagindo a atividades, check-ins, planos e replanejamento.

## Sessão 2026-11-19 — Auditoria pós-implementação do Coach

**Objetivo:** auditar a evolução F1–F4 contra o PRD, o código e os testes, sem alterar o produto.

### Concluído

- **Auditoria:** `docs/AUDITORIA_POS_IMPLEMENTACAO_COACH.md` com resumo executivo, matriz de conformidade F1–F4, auditoria técnica/UX/regras, análise de testes, 27 problemas priorizados, 6 sugestões e plano de ação em 3 grupos.
- **Handoff:** `docs/HANDOFF_COACH_CONSOLIDACAO.md` com baseline, decisões a confirmar, Bloco A (“F1 verdadeiro”), blocos B/C/D, não-objetivos e prompt para a próxima sessão.
- **Veredito:** PRD **não encerrado**; maturidade 2 de 4 (MVP parcial/beta interno). O motor e as fontes read-only estão corretos, mas F1 mostra o planejado em vez da prescrição, prova não tem precedência no fluxo real, F2/F4 não reagem a dados novos e F4 não calcula volume real/base/alvo.
- **Gate:** `check` vermelho no detekt (`CoachProgressLabels.kt:69` ComplexCondition; `CoachViewModel.kt:155` LongParameterList). `assembleDebug`, `spotlessCheck`, `koverVerify` e `lintDebug` verdes; 141 testes focados do Coach passam, mas parte deles codifica premissas erradas (prova com sessão artificial; legado como adesão).
- **Validação manual:** pendente (build com/sem token, prova, check-in, offline, 200%, TalkBack).

### Pendente

- Executar o **Bloco A — F1 verdadeiro** (prescrição, prova, prontidão/semáforo, consentimento local vs IA, estados vazios, fallback/validator e gate verde).
- Depois: reatividade (Bloco B), F4 correto (Bloco C) e qualidade/manual (Bloco D). S1–S6 ficam fora até a consolidação.

## Sessão 2026-11-19 — Fix: progresso reage a perfil/provas

**Achado no aparelho:** após calibrar Tier B (VDOT 30,6 gravado com proveniência e data), o card de evolução seguiu em "Sem VDOT recente". Causa no código: `RoomCoachProgressSource` só reemitia na virada do dia (`time.today`); `observeProfile`/`observeAll` nunca eram coletados. O banco estava correto — a UI nunca recarregava.

### Concluído

- **Fix:** `observeProgress` combina `today + observeProfile + observeAll(provas)` com `flatMapLatest`; perfil nulo → contexto vazio, sem exceção.
- **Teste de regressão:** `reemite quando o perfil muda` (coleta contínua, salva depois, segunda emissão com perfil).
- **Gates:** source + `ui.coach.*`, `assembleDebug`, `spotlessCheck` verdes.

### Pendente

- Reinstalar no aparelho e conferir "VDOT 31 (estimativa de treino em 19/11)".
- Apagar `/tmp/opencode/coach-check/meucoach-debug.db` (cópia diagnóstica do banco; fora do repo, mas limpar).

## Sessão 2026-11-19 — F4-2/F4-3 (síntese de 4 semanas)

**Objetivo:** fechar o PRD de evolução: card "EVOLUÇÃO · 4 SEMANAS" entre a revisão e o histórico, display-only e determinístico (sem IA nesta fatia, conforme decisão registrada).

### Concluído

- **Domínio:** `CoachProgress.summarize` + `CoachProgressSummary` puros (extra conta p/ volume, nunca p/ adesão; vazias fora das médias; sem semana com dados → tudo nulo). 3 testes.
- **App:** `CoachProgressLabels` (cobertura parcial, adesão, volume, extra, 28d fácil, prontidão, sono, VDOT só com proveniência ≤56d — 4 testes), `CoachProgressUiState` no VM (Hidden/Loading/Ready/Error, retry reinicia), `CoachProgressCard` (linha quieta sem base, fileiras + "Ver Tendências", erro com retry), fiação no topo do `CoachScreen` + `CoachRoute` (Tendências via `navigateToTab`).
- **Testes:** 101 coach (tela+VM+labels+sources), 0 falhas; domain cheio + `koverVerify`, `assembleDebug`, `spotlessCheck` verdes.

### Pendente

- PRD de evolução **encerrado** (F3/F1/F2/F4). Próximo, à escolha: validar no aparelho (build com token, conferir os 3 cards novos + revisão sem códigos) ou P1-12/ROADMAP.

## Sessão 2026-11-19 — F4-1 (source das 4 semanas)

**Objetivo:** base da síntese de evolução sem UI: últimas 4 segundas fechadas montadas pelo `WeeklyReviewAssembler` compartilhado + 28d de intensidade calculado uma vez + perfil.

### Concluído

- **TDD:** `CoachProgressSourceTest` (2 casos Room: sem perfil → vazio; plano + corrida em 09/11 → 4 revisões, última com adesão 2/1, anteriores `EMPTY_NO_DATA`).
- **App:** `RoomCoachProgressSource` (semanas fechadas nunca julgam a parcial; `PlanCompletionCalculator` com 5 semanas para contexto; intensidade 28d única; perfil junto para a linha de VDOT). Binding em `DataModule`.
- **Gates:** source tests, `assembleDebug` verdes.

### Pendente

- Próxima: F4-2 agregador puro (`CoachProgressSummary`) + testes; depois F4-3 estado/card/fiação.

## Sessão 2026-11-19 — Leak de códigos internos na revisão

**Achado no aparelho:** narrativa da revisão exibia `(INTENSITY_ABOVE_EASY_TARGET)` e `Regras aplicadas: R-REVIEW-01 e R-PLAN-06`. O validador barrava pace/FC/siglas de métrica, mas não códigos do motor — e o prompt envia `observations` + `ruleIds`, então o modelo os ecoava. Contraria a decisão 22 do `PRD_IA_COACH` (IDs só em log, UI limpa).

### Concluído

- **Domínio:** `CoachResponseValidator.validate` ganhou `forbiddenCodes: Set<String>` (match case-insensitive) + regex `SCREAMING_SNAKE` sempre ativa; motivo `Resposta contém código interno: X`. 3 testes novos (observação, ruleId upper/lower, prosa limpa passa).
- **App:** `CoachViewModel` passa `prompt.ruleIds` no explain e `observations + ruleIds` na revisão; vazamento cai em `Fallback` determinístico sem gravar memória. 2 testes (explicação e revisão com código → fallback + nada persistido).
- **Proxy:** `SYSTEM_EXPLAIN`/`SYSTEM_REVIEW` proíbem ecoar códigos internos; teste `system prompts forbid internal codes` verde.
- **Gates:** domain cheio + `koverVerify`, coach suites, proxy `test`, `assembleDebug`, `spotlessCheck` verdes.

### Pendente

- **Redeploy do proxy no Dokploy** (rebuild; sem isso só o validador do app protege — o que já basta para a UI nunca exibir códigos).
- Linhas já persistidas no aparelho com códigos expiram por TTL (90/180d); nenhuma migração.
- Próxima: F4 síntese de 4 semanas — sua escolha.

## Sessão 2026-11-19 — F2-3 (card das travas)

**Objetivo:** tornar visíveis as guardas da F2-2: `CoachGuardsCard` entre o próximo treino e o replanejo.

### Concluído

- **TDD:** 4 testes de tela (títulos/detalhes, expandir além de 4, linha quieta sem travas, erro com retry); coach suites com 87 testes, 0 falhas.
- **App:** `CoachGuardsCard` (Hidden→nada; Loading/quieta/`Ready` com máx. 4 + "Ver mais (N)"/`Error` com retry; tags próprias), fiação no topo do `CoachScreen` (next → guards → replan) + `CoachRoute` (`onGuardsRetry = retry()`).
- **Gates:** coach suites, `assembleDebug`, `spotlessCheck` verdes. Sem regra de treino, sem escrita, sem migração.

### Pendente

- F2 encerrada. Próxima: F4 síntese de 4 semanas ou validação no aparelho (build com token) — sua escolha.

## Sessão 2026-11-19 — F2-2 (source das guardas + estado no VM)

**Objetivo:** compor as travas com os sinais compartilhados (`TrainingSignalSource.snapshot`), perfil e provas, sem UI ainda.

### Concluído

- **TDD:** `CoachGuardsSourceTest` (3 casos Room: sem perfil → vazio, sem dados → calibração + sem disponibilidade, prova concluída → recuperação) + 2 testes no VM (oculta sem consentimento, pronta com consentimento); 3 + 34 testes, 0 falhas.
- **App:** `RoomCoachGuardsSource` (`today` + `observeProfile` + `observeAll` de provas → `snapshot` → `CoachGuards.resolve`; disponibilidade = `minutesByDay` não vazio), `CoachGuardsUiState` (Hidden/Loading/Ready/Error) com `retry()` reiniciando via `flatMapLatest`, binding em `DataModule`.
- **Gates:** coach suites, `assembleDebug`, `spotlessCheck` verdes.

### Pendente

- Próxima: F2-3 `CoachGuardsCard` (máx. 4 + expandir, linha quieta sem travas) + fiação no `CoachScreen`.

## Sessão 2026-11-19 — F2-1 (CoachGuards puro)

**Objetivo:** primeira fatia da F2 sem tocar em UI: resolver determinístico das travas estruturais (recuperação, prova/taper, fonte, calibração, monotonia, pico, disponibilidade). Sono/check-in do dia ficam na F1 (sem duplicar); o resolver só descreve o que o motor já calculou.

### Concluído

- **TDD:** `CoachGuardsTest` (8 casos: verde vazio, calibração com progresso X/28, base parcial instável, fonte velha, janela com teto e fim, race-week vs taper, monotonia+pico, sem disponibilidade) red → green.
- **Domínio:** `CoachGuardInputs/CoachGuard/CoachGuardKind/CoachGuards` em `core/domain/coach/`, puro. Janela ativa via `RecoveryWindow.active`; prova/taper por distância (7d race-week, 14/21d taper); calibração espelha `G-LOAD-03` (8/28 instável segue em calibração, sem exibir ACWR).
- **Gates:** `:core:domain:test` cheia + `koverVerify` + parser 93,01% + `spotlessCheck` verdes.
- **Nota de gate:** `koverVerify` após `--tests` filtrado reprova o gate do parser por coverage parcial; gate real exige a suíte cheia (comportamento pré-existente, sem relação com a mudança).

### Pendente

- Próxima: F2-2 source (`TrainingSignalSource` + plano + provas no Coach) + estado no VM; depois F2-3 `CoachGuardsCard` + fiação.

## Sessão 2026-11-19 — F1-4 (ações do card: check-in + Ver no Hoje)

**Objetivo:** fechar a F1: o card deixava o `unlockHint` como texto sem ação. Agora o desbloqueio é tocável e há ponte para o Hoje.

### Concluído

- **TDD:** 2 testes de tela (`check-in pendente oferece ação`, `leva ao Hoje`); suítes coach verdes.
- **App:** `CoachNextCard` mostra `Fazer check-in` (primário) só com `SUBJECTIVE_MISSING` + `Ver no Hoje` (secundário) em todo `Ready`; `CoachRoute(onCheckInClick, onTodayClick)` fia `CHECK_IN_ROUTE` e a aba Hoje no `MeuCoachApp` (mesmo padrão do `TrendsScreen`).
- **Gates:** `coach.*`, `assembleDebug`, `spotlessCheck` verdes. Sem regra de treino, sem prescrição escrita.

### Pendente

- Próxima: F2 guardas de carga/janela (só leitura) — sua escolha.

## Sessão 2026-11-19 — F1-3b (card do próximo treino no topo)

**Objetivo:** tornar visível o estado da F1-3a: `CoachNextCard` como primeiro card da aba (antes do replan), display-only, com copy amigável por motivo de bloqueio.

### Concluído

- **TDD:** `CoachNextLabelsTest` (6 casos: rótulo Hoje/Amanhã/dia, planejado sem decidir, prova, linhas por ajuste, bloqueio + desbloqueio, cobertura exaustiva dos 13 `QualityBlockReason` sem sigla) + 3 testes de tela (card no topo, prova, erro com retry).
- **App:** `CoachNextLabels` (dayLabel/headline/statusLine/blockCopy, `when` exaustivo: novo motivo quebra o build até ganhar copy), `CoachNextCard` (Hidden→nada; Loading/Empty/Error/Ready com tags), fiação no topo do `CoachScreen` + `CoachRoute` (`onNextRetry = retry()`).
- **Gates:** `ui.coach.*` (17+6+32 testes, 0 falhas), `coach.*`, `assembleDebug`, `spotlessCheck` verdes. Sem regra de treino, sem escrita de prescrição, sem migração.

### Pendente

- Próxima: F2 guardas de carga/janela (só leitura de `LoadDataState`/janela/prova) ou ações no card (navegar para Hoje/check-in) — sua escolha.

## Sessão 2026-11-19 — F1-3a (estado next no ViewModel)

**Objetivo:** expor a próxima sessão na aba sem escrever prescrição futura: `CoachNextUiState` (Hidden/Loading/Empty/Ready/Error) alimentado por `CoachNextSource`, com retry reaproveitado.

### Concluído

- **TDD:** 3 testes (`oculto sem consentimento`, `vazio sem sessão futura`, `pronto com a sessão vigente`); suíte do VM com 32 testes, 0 falhas.
- **App:** `CoachNextUiState` + coleta com `flatMapLatest` (revogar volta a `Hidden`; `retry()` reinicia e recupera `Error`); `CoachNextContext` ganhou `today` para o rótulo relativo. Construtor do `CoachViewModel` com `nextSource` (helper de teste centralizado; Hilt resolve via binding da F1-2).
- **Gates:** `coach.*`, `assembleDebug`, `spotlessCheck` verdes.

### Pendente

- Próxima: F1-3b `CoachNextLabels` (copy amigável por motivo) + `CoachNextCard` + fiação no topo do `CoachScreen` + testes de tela.

## Sessão 2026-11-19 — F1-2 (CoachNextSource só-leitura)

**Objetivo:** composição reativa da próxima sessão sem escrever prescrição: semana vigente + última prescrição persistida da data + evento de prova na data.

### Concluído

- **TDD:** `CoachNextSourceTest` (4 casos em Room in-memory: hoje pendente + prescrição vigente, futura sem prescrição, sem plano → null, prova na data) — 4 testes, 0 falhas.
- **App:** `CoachNextContext(session, isToday, prescription, raceEvent)` + `RoomCoachNextSource` em `app/coach/` (espelha `RoomCoachPlanSource`/`RoomCoachReviewSource`); futuro sem linha persistida sai com `prescription == null`. Binding em `DataModule.provideCoachNextSource`.
- **Gates:** `:app:testDebugUnitTest` (rerun), `assembleDebug`, `spotlessCheck` verdes.

### Pendente

- Próxima: F1-3 estado no `CoachViewModel` (consentimento + `CoachNextUiState`) + F1-4 `CoachNextCard` com semáforo/motivo e copy amigável.

## Sessão 2026-11-19 — F1-1 (CoachNextResolver puro)

**Objetivo:** primeira fatia da Fase 1 sem tocar em prescrição: pick read-only da próxima sessão (hoje `PLANNED` pendente vence, senão a futura `PLANNED` mais próxima; `DONE`/`CLOSED`/passado ignorados). Nunca calcula nem persiste prescrição — a autoridade do dia continua em `DailyPrescription`/`GetTodayDecision`.

### Concluído

- **TDD:** `CoachNextResolverTest` (4 casos: hoje vence, próxima futura, ignora histórico/passado, vazio → null) red → green.
- **Domínio:** `CoachNextResolver` + `CoachNextSession(session, isToday)` em `core/domain/coach/`, puro, sem Android/Room/Hilt.
- **Gates:** `:core:domain:test`, `koverVerify`, `spotlessCheck` verdes.

### Pendente

- Próxima: F1-2 `CoachNextSource` (observar semana + prescrição vigente só-leitura) + estado no `CoachViewModel` (sem escrever prescrição futura).

## Sessão 2026-11-19 — F3-3 (replan antes da explicação)

**Objetivo:** UX-1 do PRD: ação (“Ajustar a semana”) acima do texto longo da explicação, com os cards atuais.

### Concluído

- **TDD:** `CoachScreenTest` ganhou `replan vem antes da explicacao` (posição em `positionInRoot`, red → green).
- **UI:** bloco `CoachReplanCard` + mensagem movido para antes do `when (explanation)` no `CoachScreen`. Revisão, histórico e Desativar inalterados. Sem regra de treino, sem ADR.
- **Gates:** `coach.*`, `assembleDebug`, `spotlessCheck` verdes.

### Pendente

- Próxima: Fase 1 (F1 `CoachNextCard` + `CoachNextSource`) ou checklist determinístico no fallback (sua escolha).

## Sessão 2026-11-19 — F3-2 (fallback exibe motivo)

**Objetivo:** fatia mínima da Fase 0: o card de fallback mostrava texto fixo e ignorava o campo `reason` (motivo do validador/rede) — informação útil para diagnóstico e para o usuário entender o que houve.

### Concluído

- **TDD:** `CoachScreenTest` ganhou `fallback exibe o motivo com tag propria` (red → green).
- **UI:** ramo `Fallback` do `CoachScreen` exibe `explanation.reason` com `testTag("coach-fallback-reason")`, mantendo rationale + retry + Desativar neutro. Sem regra de treino, sem persistência, sem ADR.
- **Gates:** `coach.*`, `assembleDebug`, `spotlessCheck` verdes.

### Pendente

- Próxima fatia F3: reordenação (replan antes da explicação) ou checklist determinístico no fallback (uma por sessão).

## Sessão 2026-11-19 — PRD evolução do Coach + F3-1 (Unavailable acionável)

**Objetivo:** transformar a análise do Coach em PRD implementável e abrir a Fase 0 com uma fatia mínima verificável.

**Handoff:** `docs/PRD_EVOLUCAO_COACH.md` (F1 só exibir, F4 determinístico primeiro, copy amigável — decisões registradas no doc em 19/11/2026).

### Concluído

- **PRD:** `docs/PRD_EVOLUCAO_COACH.md` v0.1 com F1/F2/F3/F4, fases 0–2, testes e validação contra implementação (sem migração, sem dependência nova).
- **F3-1 (TDD):** `CoachExplanationState.Unavailable` trocou “Em breve…” por card `coach-empty-path` com “Monte seu plano para começar” + caminho (perfil/disponibilidade/importar/calibração). Sem navegação nova, sem regra de treino, sem ADR (só copy de UI).
- **Testes:** `CoachScreenTest` ganhou `sem plano mostra caminho acionavel...` + parâmetro `explanation` no `setContent` (default preserva demais testes); `:app:testDebugUnitTest --tests '...coach.*'`, `assembleDebug` e `spotlessCheck` verdes.

### Pendente

- Commitar `docs/PRD_EVOLUCAO_COACH.md` (untracked) junto desta fatia.
- Próxima fatia F3: fallback acionável da explicação ou reordenação da tela (uma por sessão).

## Sessão 2026-11-19 — "Ajustar a semana" travado em "único longão por semana"

**Objetivo:** entender por que o botão só mostrava a mensagem e corrigir sem afrouxar o guardrail de 1 longão/semana.

**Handoff:** `docs/adr/0028-versioned-plan-replanning.md` §12 (addendum com causa e correção).

### Achado no aparelho/banco

- Semana 11-16: ter 11-17 `LONG` 34 `DONE` + sex/dom `EASY` `PLANNED`; hoje qui 19/11.
- O replanador regenerava sex/dom com o gerador, que escolhia um novo longão (domingo) → mesclada com 2 longões → `validationFailure` rejeitava tudo (`PlanReplanner.kt:326`). Determinístico: todo toque falhava igual até domingo.
- Efeito colateral: o mesmo caminho bloqueava o upgrade automático v6→v7 na abertura (`UpgradeWeekOnOpening` → `NotNeeded`); semanas seguiam em `weekly-plan-v6`.

### Concluído

- **Domínio:** `WeeklyPlanInput.longAlreadyDone` (default `false`); gerador sem dia de longão quando `true` (dias restantes pelos próprios templates EASY/qualidade) + copy honesta no rationale; `PlanReplanner` deriva o sinal de `LONG` com status `DONE` (perdido/`CLOSED` não conta). Validador intacto: 2 longões `DONE` continuam rejeitados.
- **Testes:** regressão com o estado exato do aparelho (ter LONG DONE + sex/dom EASY, T3 explícito → sem rejeição do longão, futuro sem LONG); guardrail reescrito para dois `DONE` (continua rejeitando); gerador direto com `longAlreadyDone` (sem LONG, dias preservados).
- **Docs:** addendum §12 no ADR 0028, `DECISIONS` r1.64.

### Testes

- `:core:domain:test --rerun-tasks` verde (1152 casos, +2); `:core:data:testDebugUnitTest` verde; `:app:testDebugUnitTest --rerun-tasks --no-parallel` verde (1035, sem flakes desta vez).
- `spotlessCheck`, `:core:domain:koverVerify` (FIT 93,01%) e `:core:domain:detekt` verdes (detekt pegou 1 linha longa herdada da sessão anterior, corrigida).
- Nenhum dado real no repo; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- O guardrail de 1 longão/semana (`R-PLAN-03`) não mudou — o que mudou é que o replanador não gera mais o segundo para depois rejeitar a semana inteira.
- Com o fix, o toque no aparelho deve resultar em sugestão (conteúdo v7) ou no honesto "já está como deveria" — nunca mais só a mensagem do longão.
- O upgrade v6→v7 na abertura destrava junto na próxima abertura com gate assentado.

### Pendente

- Validar no aparelho: "Ajustar a semana" → diff ou "já está como deveria"; conferir `generatorVersion` v7 na semana após aceite/abertura.

### Próximo passo

1. Gerar o APK (`./install.sh`), abrir o app (upgrade na abertura) e tocar "Ajustar a semana".

## Sessão 2026-11-19 — Coach no aparelho não recebe LLM (explain 400, review ok)

**Objetivo:** descobrir por que a aba Coach no S928B só mostra o fallback determinístico.

**Handoff:** `docs/adr/0051-ia-coach-proxy.md` (addendum com a correção; redeploy pendente).

### Achado no aparelho

- `adb logcat -s Coach`: `explain io: coach upstream 400` uma vez após instalar; `review ok` 12 s depois. Token válido (sem 401), proxy no ar (`/health` ok), opt-in concedido.
- Causa raiz no proxy: `buildOpenRouterBody` montava o corpo por interpolação de string sem escapar o system prompt. `SYSTEM_EXPLAIN` e `SYSTEM_REPLAN` contêm `{"title":...}` literal, que quebrava o JSON → OpenRouter 400 em todo `explain`/`replan-suggest`. `SYSTEM_REVIEW` não tem aspas internas, por isso a revisão funcionava. Confirmado com parse local (explain inválido, review válido).

### Concluído

- **Proxy:** corpo OpenRouter via `buildJsonObject` (`kotlinx-serialization-json` 1.9.0), sem interpolação manual; função visível para teste (`internal`).
- **App:** `IOException` agora carrega os primeiros 200 chars do erro do provedor (`coach upstream $code: ...`), sem logar payload de saúde — próximo 4xx dirá o motivo no `logcat -s Coach`.
- **Teste de regressão:** `infra/coach-proxy/src/test/.../OpenRouterBodyTest.kt` (explain/replan/review válidos, round-trip de aspas). `:core:data:testDebugUnitTest`, `spotlessApply` e proxy `:test` verdes.

### Pendente

- **Redeploy do proxy no Dokploy** (rebuild da imagem; envs `OPENROUTER_API_KEY`/`COACH_PROXY_TOKEN` inalteradas). Sem isso o aparelho continua recebendo 400.
- Depois do redeploy: abrir a aba Coach, tocar "Tentar de novo" e conferir `explain ok hash=...` no `logcat -s Coach`.

### Próximo passo

1. Redeploy no Dokploy a partir desta revisão.
2. No aparelho: aba Coach → "Tentar de novo" → confirmar o card Ready (não o "Resumo da semana").

## Sessão 2026-11-19 — ADR 0053: rampa de entrada do cold-start

**Objetivo:** destravar a evolução de quem já corre sem afrouxar a segurança — intermediário com VDOT recente mantém 1 qualidade curta sem 8 dias de carga, com sugestão de nível na calibração.

**Handoff:** `docs/adr/0053-cold-start-ramp.md` (decisão, limites e rollout).

### Concluído

- **Domínio puro:** `ColdStartAllowance` (VDOT + proveniência ≤56d, teto 30min, `fromProfile`), `InitialExperienceSuggester` (BEGINNER + rampa válida → sugere INTERMEDIATE, sem auto-aplicar), `QualityGate` com `coldStart` opcional e `R-COLD-01`, `DailyPrescriptionInput/Hash` com rampa, rationale com nota de entrada e `ExplanationCatalog` com `R-COLD-01`.
- **Regras preservadas:** BEGINNER bloqueado, dose >30min bloqueada, calibração sem proveniência/>56d bloqueada, verde + check-in + sono ≥6h + sem recovery/taper/race continuam vencendo antes da carga; volume segue mantido, nunca +6%; confiança LOW.
- **App:** `GetTodayPrescription` + `TodayViewModel.buildPreviewPrescription` constroem via `fromProfile`; `CalibrationScreen` mostra "Nível sugerido: Intermediário" quando Tier A/B com VDOT e perfil BEGINNER.
- **Docs:** ADR 0053, `SPORTS_SCIENCE` §8.8/§14 (`R-COLD-01`), `ARCHITECTURE` §6.1, `DECISIONS` r1.63.

### Testes

- `:core:domain:test` 1150 (+20: allowance 7, suggester 4, rampa 9 sendo 2 de prescrição/hash); `:app:testDebugUnitTest` 1035 (+2 sugestão na calibração); `:core:data:testDebugUnitTest` 232; `:core:model:test` 40 = **2.457 testes, 0 falhas** (2ª passagem `--rerun-tasks --no-parallel`; 1ª caiu no flake conhecido `TodayViewModelPersistTest`, verde isolado e na reexecução).
- `:core:domain:koverVerify`, `spotlessCheck`, `:app:lintDebug` verdes; FIT 93,01%.
- Nenhum dado real no repo; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- A rampa substitui só o `loadBlock`; monotonia/strain/ACWR são pulados por ausência de baseline, como já previa "em calibração não veta".
- `inputsHash` inclui `coldStartValid/source/calibratedAt`: calibrar invalida a prescrição em nova versão, sem reescrever histórico.
- A sugestão de nível é hint, não migração de perfil; a troca participa de T4.

### Pendente

- Validar no aparelho com perfil intermediário + prova recente: qualidade curta mantida no dia verde, downgrade sem check-in/sono curto, e hint de nível na calibração.
- Pós-MVP: seed de volume auto-declarado, 2ª qualidade em cold-start, onboarding com pergunta de volume recente.

### Próximo passo

1. Você gera o APK (`./install.sh`), importa a prova recente e confere o Hoje verde com qualidade curta + calibração sugerindo Intermediário.
2. Depois retomamos P1-12 (4 semanas de uso real).

## Sessão 2026-11-19 — Script de instalação com token do Coach

**Objetivo:** ter um único comando na raiz para compilar e reinstalar o app no aparelho, perguntando o token do proxy a cada execução sem salvá-lo no repositório, e documentá-lo oficialmente.

**Handoff:** `docs/HANDOFF_IA_COACH.md` (§6 comandos).

### Concluído

- **`install.sh` na raiz:** valida aparelho via `adb`, pergunta o token com `read -rsp` (sem eco), compila `:app:assembleDebug` e instala com `adb install -r` (preserva dados).
  - Token preenchido → `ORG_GRADLE_PROJECT_coachProxyUrl`/`ORG_GRADLE_PROJECT_coachProxyToken` para habilitar a IA sem o token aparecer nos argumentos do Gradle.
  - Enter vazio → instala sem token, com fallback determinístico.
  - Usa `mise exec` quando disponível (JDK 17.0.21), encontra o `adb` por `ADB`/`ANDROID_HOME`/`ANDROID_SDK_ROOT`/`local.properties` e respeita `ANDROID_SERIAL`.
  - `--help`, mensagens em pt-BR e `</dev/null` nos comandos adb para o prompt não perder o stdin.
- **JDK:** `mise.toml` atualizado para 17.0.21 (Temurin); `:app:installDebug` voltou a funcionar sem `-XX:-UseContainerSupport` no S24.
- **Docs:** README (Quick start + Instalação no aparelho), RUNBOOK (§1.1, §3, §4.1 e §4.2), AGENTS (comandos) e handoff.

### Validação

- `bash -n install.sh` e `./install.sh --help` verdes.
- Fluxo com Enter vazio: build + `Success` no SM-S928B; app instalado sem token.
- Fluxo com token dummy: build com IA habilitada + `Success`; depois restaurado o build sem token.
- Nenhum token real usado, impresso ou commitado; nenhum código de app/teste alterado.
- `git diff --check` verde.

### Próximo passo

1. Rodar `./install.sh` com o token real e validar o card Ready/histórico no aparelho.
2. Retomar P1-12/Ciclo 4.

## Sessão 2026-11-18 — Coach: auditoria no aparelho e correções de utilidade

**Objetivo:** revisar a aba Coach no S24 do usuário 0 com dados reais, identificar problemas de formato/duplicação e reduzir o ruído da tela para torná-la mais útil no uso frequente. Nenhuma regra de treino ou chamada de IA nova.

**Handoff:** `docs/HANDOFF_IA_COACH.md` (correções da auditoria; falta validar o estado Ready com o build que tem token).

### Achados no aparelho

- **Bug de contrato/provider:** uma revisão antiga foi persistida com `title = "Coach"` e `body` igual a `{"":": "Semana ..."}`. O parser aceitava `body` como objeto e o transformava em JSON cru; o validador aprovava e a memória guardava. A tela mostrava o JSON na revisão e no resumo.
- **Duplicação:** a mesma semana aparecia na revisão, no resumo e na mensagem `REVIEW` do histórico; a explicação corrente também se repetia no histórico.
- **Densidade:** a explicação da IA ocupava quase uma tela inteira; ações úteis ficavam abaixo dela.
- **Ações destrutivas:** cada linha do histórico tinha um “Apagar” vermelho, competindo com o conteúdo.
- **“Desativar Coach”** aparecia como link lima entre os cards, com mais destaque que ações de treino.
- **Botões:** “Tenho menos tempo” quebrava em duas linhas ao lado de “Perdi um treino”.
- **Gear global** ficava sobre o texto ao rolar (sem fundo/scrim).
- **Overlay externo:** um app de fotos (não o MeuCoach) cobria parte da tela nas capturas; não é bug do app e não foi tratado como tal.

### Concluído

- **Parser estrito:** `title` e `body` precisam ser strings não vazias; `body` objeto, JSON inválido ou payload sem campos viram `IOException` e caem no determinístico, sem gravar memória. Testes cobrem body objeto, campos ausentes/vazios e JSON inválido.
- **Proxy:** os system prompts de explain/review/replan agora exigem `title`/`body` como strings e proíbem body objeto; o proxy precisa ser reimplantado no Dokploy para valer em produção.
- **Legado:** linhas antigas cujo `body` começa com `{` (payload serializado) são ignoradas na leitura do histórico; não há migração destrutiva e o TTL continua removendo.
- **Sem duplicação:** o histórico agora exclui a explicação corrente (mesmo `inputsHash`, inclusive no fallback) e o resumo da semana já mostrada na revisão; a mensagem `REVIEW` é substituída pelo resumo do mesmo payload. A lista vira arquivo do que não está na tela.
- **Utilidade/densidade:** card de explicação com overline, 5 linhas recolhidas e “Ler explicação completa” (bullets só ao expandir), aviso de que a IA só reescreve o motor; header mais curto.
- **Hierarquia:** “Desativar Coach” foi para o fim, neutro; no fallback o “Desativar” também ficou neutro; labels “Perdi treino”/“Menos tempo” não quebram; cada item do histórico usa ícone de lixeira com `contentDescription`, mantendo o “Apagar histórico” em vermelho.
- **Gear:** ganhou fundo circular com a cor do background para não misturar com o texto ao rolar.
- **Docs:** PRD, `DECISIONS` r1.62, `ROADMAP` (P1-18), `TESTING` e handoff.

### Testes

- `:core:domain:test` 1130 (+5 `CoachHistoryTest`); `:core:data:testDebugUnitTest` 232 (+3 `CoachApiTest` estritos); `:app:testDebugUnitTest` 1033 (+6, incluindo ViewModel e card de explicação); `:core:model:test` 40 = **2.435 testes, 0 falhas/erros**.
- `:app:assembleDebug`, `spotlessCheck`, `check -x :app:testDebugUnitTest` (detekt incluído), `koverVerify`, `:app:lintDebug` e o golden da bar seguem verdes.
- Nenhum dado real no repo; capturas e banco de inspeção ficaram em `/tmp/opencode` e não foram commitados.

### Decisões e observações

- O parser não “conserta” payload fora do contrato: schema inválido cai no motor, como o PRD já exigia. O fallback determinístico é melhor que exibir JSON cru.
- O histórico é **arquivo**, não espelho da tela: o que está no card atual (explicação/revisão) não se repete embaixo. Isso reduz a sensação de conteúdo duplicado sem apagar memória.
- Linhas legadas inválidas ficam ocultas até o TTL; não apagamos dado silenciosamente.
- A tela ainda precisa do build com token para validar o card Ready compacto e o histórico gerado por uma resposta real; sem token, o aparelho mostra o fallback e o histórico vazio.
- O overlay de fotos observado era de outro app; não influenciou o diagnóstico do MeuCoach.

### Pendente

- Validar no aparelho o estado `CoachExplanationState.Ready` (card recolhido/expandido) e o histórico real com o build `-PcoachProxyToken=...`.
- Reimplantar o proxy no Dokploy para os novos system prompts (title/body strings) valerem em produção.
- Se o gear ainda incomodar ao rolar, evoluir para uma top bar fixa (fora desta fatia).
- Pós-MVP: input livre, memória como contexto de copy em prompt e “quero mais tempo”.

### Próximo passo

1. Você gera o APK com o token, abre o Coach e confere o card Ready + histórico real.
2. Depois retomamos P1-12/Ciclo 4.

## Sessão 2026-11-18 — IA Coach: goldens da barra de navegação e encerramento

**Objetivo:** fechar a última pendência da feature IA Coach — a barra Hoje/Corridas/Coach/Tendências/Saúde não tinha golden próprio. Capturar dark/light com o Coach selecionado, garantir seleção/acessibilidade dos tabs e deixar o gate visual explícito.

**Handoff:** `docs/HANDOFF_IA_COACH.md` (feature encerrada; próxima prioridade volta ao P1-12/Ciclo 4).

### Concluído

- **Componente:** `McBottomBar` ganhou `testTag("bottom-bar-{route}")` por tab, permitindo testar seleção sem depender do texto; nada visual mudou. `AppDestination`/`destinations` viraram `internal` para o teste usar exatamente os destinos do app (sem duplicar labels/ícones).
- **Goldens:** `BottomBarScreenshotTest` grava `bottom-bar-dark.png`/`bottom-bar-light.png` a 393 dp com os cinco tabs e o Coach selecionado (pílula lima central), além de verificar que todos os tabs existem, o Coach está selecionado e o clique em Hoje devolve a rota.
- **Revisão visual:** dark/light conferidos; labels e ícones cabem em 393 dp, o destaque central não corta e o contraste segue os tokens.
- **Higiene de teste:** `CoachViewModelTest` passou a cancelar os `viewModelScope` e a drenar o looper antes de fechar o banco/resetar o `Dispatchers.Main`, eliminando a corrida que apareceu na suíte completa com o novo coletor do histórico (mesmo padrão do `TodayViewModelPersistTest`).
- **Escopo:** nenhuma regra de treino/ciência, schema ou chamada de IA; o drift pré-existente de `activity-comparison-*`, `checkin-*` e `health-*` não foi tocado.
- **Docs:** PRD, `DECISIONS` r1.61, `ROADMAP` (P1-18), `TESTING` e handoff.

### Testes

- `:app:testDebugUnitTest` 1027 (+3 `BottomBarScreenshotTest`); `:core:domain:test` 1125; `:core:data:testDebugUnitTest` 229; `:core:model:test` 40 = **2.421 testes, 0 falhas/erros**.
- Goldens: `./gradlew :app:recordRoborazziDebug --tests 'com.meucoach.app.ui.navigation.BottomBarScreenshotTest'` e `./gradlew :app:verifyRoborazziDebug --tests '...BottomBarScreenshotTest'` verdes.
- `:app:assembleDebug`, `spotlessCheck`, `check -x :app:testDebugUnitTest` (detekt incluído), `koverVerify` e `:app:lintDebug` verdes; sem nova entrada de baseline.
- Nenhum dado real; nenhuma migração.

### Decisões e observações

- O golden é da **barra**, isolado da tela; as telas continuam com seus goldens próprios. O teste usa os destinos reais do app para não divergir labels/ícones.
- O gate visual é explícito (`verifyRoborazziDebug`), separado do `check`; só o teste novo foi verificado para não misturar o drift conhecido de outras telas.
- O `testTag` na barra é apenas semântica de teste; TalkBack continua lendo o label de cada tab (`Role.Tab`, seleção nativa).
- A feature IA Coach está funcionalmente encerrada no MVP; o input livre e memória em prompt continuam pós-MVP.

### Pendente

- Nada da IA Coach no MVP. Pós-MVP: input livre de conversa, memória como contexto de copy em prompt e “quero mais tempo” na disponibilidade temporária.
- Prioridade do produto volta ao P1-12 (4 semanas de uso real) / Ciclo 4.

### Próximo passo

1. Retomar P1-12 / Fase 2 do produto.
2. Se a barra mudar de novo, regravar os dois goldens e revisar dark/light.

## Sessão 2026-11-18 — IA Coach 3.3-C: dia inteiro e múltiplos dias na disponibilidade temporária

**Objetivo:** fechar a pendência funcional da 3.3: “só tenho menos tempo” passa a aceitar mais de um dia por pedido e `0` remove o dia inteiro, sempre no perfil efêmero da avaliação, sem gravar em `AthleteProfile`/`weeklyPlans.availabilityHash`. Nenhuma chamada de IA nova; o motor decide.

**Handoff:** `docs/HANDOFF_IA_COACH.md` (3.3-C concluída; resta goldens da bar na §5).

### Concluído

- **Domínio:** `TemporaryAvailability` aceita `0` (dia removido) e `ReplanIntent.temporaryAvailability` virou lista, com datas duplicadas recusadas no `init`; o `canonical` ordena as entradas, então a ordem não muda o `inputsHash` (o hash de um único dia permanece igual). `PlanReplanner` valida cada dia (futuro da semana, existente na disponibilidade, apenas redução), aplica todas as entradas no perfil efêmero (0 remove a chave) e explica remoção/múltiplos dias no rationale.
- **App:** `LessTimeChange` é o contrato da UI; `ReplanController.replanLessTime` recebe uma lista, valida duplicatas, dias da semana, existência e faixa `0..current-1`, ordena e monta o intent. `LessTimeSheet` virou multi-seleção de chips + um valor de minutos aplicado aos dias escolhidos (0 remove); `requestNote` e `body` distinguem um dia, vários dias e “sem treino”.
- **Aceite:** o perfil persistido e o `availabilityHash` continuam os do perfil real; remover dia/reduzir vários dias só muda a geração e a sugestão. O undo da 3.3-A continua valendo.
- **Escopo preservado:** sem IA nova, sem schema/migração e sem regra fisiológica; “quero mais tempo” continua fora.
- **Docs:** PRD, `DECISIONS` r1.60, `ROADMAP` (P1-18), `TESTING` e handoff.

### Testes

- `:core:domain:test` 1125 (+4: remover+reduzir no mesmo pedido, canonical independente de ordem, datas duplicadas recusadas e canonical vazio legado); `:app:testDebugUnitTest` 1024 (+1 ViewModel multi-dia, +1 tela multi-seleção); `:core:data:testDebugUnitTest` 229; `:core:model:test` 40 = **2.418 testes, 0 falhas/erros**.
- Novos: domínio (4), ViewModel (1) e tela (1). O teste de validação local agora usa a faixa `0..atual-1`.
- `:app:assembleDebug`, `spotlessCheck`, `check -x :app:testDebugUnitTest` (detekt incluído), `koverVerify` e `:app:lintDebug` verdes; sem nova entrada de baseline.
- Nenhum dado real; nenhuma migração; nenhuma regra de treino/ciência alterada.

### Decisões e observações

- Um pedido usa **um valor de minutos para todos os dias selecionados**; `0` remove o dia. Tempos diferentes por dia ficam para outra fatia se virarem necessidade real.
- `0` não é gravado em `WeeklyAvailability` (a invariante exige 1..1440): o perfil efêmero simplesmente perde a chave do dia, e o gerador/prescrição tratam como indisponível.
- O `inputsHash` ordena as entradas por data; dois intents equivalentes em ordem diferente produzem a mesma sugestão/aceite.
- O motor continua conservador: a revisão só reduz, nunca repõe carga, e o aceite revalida o intent inteiro (lista) contra o estado persistido.
- O rationale de remoção/múltiplos dias é copy de auditoria; não cria `ruleId`/`evidenceId` novo.

### Pendente

- Goldens Roborazzi da bar (única pendência da §5 do handoff).
- Input livre de conversa do Coach continua fora do MVP.

### Próximo passo

1. Goldens Roborazzi da bar: regravar/revisar dark/light ao tocar a navegação.
2. Depois encerrar a feature IA Coach no roadmap e voltar ao fluxo normal do Ciclo 4/P1-12.

## Sessão 2026-11-18 — IA Coach: apagar mensagem/resumo individual no histórico

**Objetivo:** fechar a pendência da fatia anterior permitindo apagar uma mensagem ou um resumo específico da memória do Coach, com confirmação por item, sem tocar em treinos/perfil e sem editar texto. Nenhuma chamada de IA nova; a memória continua copy e o motor segue autoridade.

**Handoff:** `docs/HANDOFF_IA_COACH.md` (apagar individual concluído; restam pendências da 3.3 e goldens da bar).

### Concluído

- **Dados:** `CoachMessageDao.deleteById` e `CoachSummaryDao.deleteByWeek`; `CoachMemoryRepository.deleteMessage(id)`/`deleteSummary(weekStart)` removem só a linha pedida e retornam `false` quando ela já não existe. O restante da memória e as demais tabelas ficam intactos.
- **App:** `CoachViewModel.deleteHistoryMessage`/`deleteHistorySummary` executam em escopo de aplicação (a exclusão termina mesmo se a aba fechar), exigem opt-in e caem em `Error` com retry se a escrita falhar.
- **UI:** cada linha do histórico ganhou “Apagar” com alvo mínimo de 48 dp, `contentDescription` específico (“Apagar mensagem: …”/“Apagar resumo da semana de …”) e confirmação própria (“Apagar esta mensagem do histórico?”/“Apagar este resumo da semana?”). O “Apagar histórico” em bloco continua disponível. Sem edição.
- **Flake corrigido:** `TodayViewModelPersistTest` (“upgrades a stale stored week on opening”) esperava o plano e assertava `completionMessage`; passou a esperar também a mensagem. Nenhum assert foi reduzido, é correção de corrida do próprio teste.
- **Escopo preservado:** sem IA nova, schema v19, sem migração e sem `fallbackToDestructiveMigration`; apagar item não mexe em treino, perfil, check-in ou métrica.
- **Docs:** PRD (§3/§4/§8/§9/§10), ADR 0052, `DECISIONS` r1.59, `ROADMAP` (P1-18), `TESTING` e handoff.

### Testes

- `:core:data:testDebugUnitTest` 229 (+2: apagar mensagem preservando o resto e apagar resumo por semana); `:app:testDebugUnitTest` 1022 (+2 `CoachViewModelTest`, +2 `CoachHistoryTest`); `:core:domain:test` 1121; `:core:model:test` 40 = **2.412 testes, 0 falhas/erros**.
- Novos: repositório (2), ViewModel (2) e tela (2: confirmação/cancelamento de mensagem e de resumo).
- `:app:assembleDebug`, `spotlessCheck`, `check -x :app:testDebugUnitTest` (detekt incluído), `koverVerify` e `:app:lintDebug` verdes; sem nova entrada de baseline.
- Nenhum dado real; nenhuma regra de treino/ciência alterada.

### Decisões e observações

- Apagar item é independente: remover uma mensagem mantém resumos e vice-versa; remover o último item de uma seção leva a lista ao estado `Empty` quando as duas ficam vazias.
- A confirmação é por item e nomeia o tipo (“mensagem”/“resumo”), para não confundir com o “Apagar histórico” em bloco; o cancelamento não chama o repositório.
- A exclusão usa o mesmo repositório da memória e escopo de aplicação, então o dado termina de sair mesmo se a aba fechar; treinos/perfil não são tocados.
- O flake do `TodayViewModelPersistTest` era uma corrida entre o plano atualizado e a mensagem de conclusão; a espera agora cobre os dois estados, sem afrouxar a verificação.

### Pendente

- Pendências funcionais da 3.3 (remover dia inteiro/múltiplos dias na disponibilidade temporária).
- Goldens Roborazzi da bar; input livre de conversa continua fora do MVP.

### Próximo passo

1. Escolher **uma** pendência da §5 do handoff: remover dia inteiro/múltiplos dias **ou** goldens da bar.
2. Depois seguir para a outra, uma por sessão.

## Sessão 2026-11-18 — IA Coach: histórico do Coach na aba (decisões 17/25)

**Objetivo:** expor na aba Coach a memória já persistida (`coach_messages`/`coach_summaries`) em lista somente leitura, apenas com opt-in, e permitir apagar o histórico pelo `CoachMemoryRepository` sem tocar em treinos ou perfil. Nenhuma chamada de IA nova; a memória continua sendo copy e não decide carga, pace ou plano.

**Handoff:** `docs/HANDOFF_IA_COACH.md` (histórico concluído; apagar individual e pendências da 3.3 na §5).

### Concluído

- **Dados:** `CoachMessageDao.observeAll()`/`CoachSummaryDao.observeAll()` entregam Flow (mais recente primeiro) e `CoachMemoryRepository.observeMessages()`/`observeSummaries()` mapeiam para `CoachMemoryMessage`/`CoachMemorySummary` puros no domínio. Linha ilegível (kind/data desconhecidos) é ignorada em vez de derrubar a lista; bullets JSON inválido vira lista vazia.
- **App:** `CoachHistoryState` (`Hidden`/`Loading`/`Empty`/`Ready`/`Error`) coleta os dois Flows só com opt-in e volta a `Hidden` ao revogar; `clearHistory()` usa o `clearAll` existente em escopo de aplicação e `retryHistory()` reativa a coleta.
- **UI:** `CoachHistoryCard` somente leitura com resumos por semana e conversa, aviso explícito de que o motor decide, estados loading/vazio/erro com “Tentar de novo”, e “Apagar histórico” com confirmação que cita que treinos/perfil/check-ins não mudam. TalkBack com títulos de seção, linhas agrupadas e `contentDescription` na ação de apagar; dark/light e fonte 200% cobertos por teste.
- **Escopo preservado:** sem chamada de IA nova, schema continua v19, sem migração e sem `fallbackToDestructiveMigration`; revogar continua apagando a memória e a lista desaparece junto.
- **Docs:** PRD (§4/§8/§9/§10), ADR 0052, `DECISIONS` r1.58, `ROADMAP` (P1-18), `TESTING` e handoff.

### Testes

- `:core:data:testDebugUnitTest` 227 (+2: Flow/mapeamento newest-first e linha ilegível ignorada); `:app:testDebugUnitTest` 1018 (+4 `CoachViewModelTest`, +8 `CoachHistoryTest`); `:core:domain:test` 1121; `:core:model:test` 40 = **2.406 testes, 0 falhas/erros**.
- Novos: lista vazia/oculta sem opt-in, lista com resumos e conversa, apagar histórico preservando o plano, loading/empty/error com retry, confirmação/cancelamento do apagar, tema claro e fonte 200%, ausência de edição.
- `:app:assembleDebug`, `spotlessCheck`, `check -x :app:testDebugUnitTest` (detekt incluído), `koverVerify` e `:app:lintDebug` verdes; sem nova entrada de baseline.
- Nenhum dado real; nenhuma migração; nenhuma regra de treino/ciência alterada.

### Decisões e observações

- O histórico só é lido/observado com opt-in; `Hidden` é o estado sem consentimento e a lista some na revogação. O apagar usa exatamente o `clearAll` da memória, então treinos, perfil, check-ins e métricas ficam intactos.
- O apagar individual de mensagem/resumo ficou para a próxima fatia; esta entrega cobre a decisão 25 com “ver e apagar o histórico” em uma confirmação.
- A lista é reativa (DAO/Flow): uma explicação ou revisão validada que chega depois aparece sem reabrir a aba; o TTL preguiçoso continua na abertura e antes de cada escrita.
- Memória segue **fora do prompt** e sem autoridade: a UI chama o texto de “histórico”, não de plano, e não há edição nem número novo.
- A data das mensagens usa o fuso do aparelho; resumos usam `weekStart` (segunda-feira) e o rótulo “semana de dd/MM”.

### Pendente

- Apagar mensagem/resumo individual (DAO `deleteById` + confirmação por linha).
- Input livre de conversa (fora do MVP), pendências funcionais da 3.3 e goldens Roborazzi da bar.

### Próximo passo

1. Escolher **uma** pendência da §5 do handoff: apagar individual **ou** remover dia inteiro/múltiplos dias na disponibilidade temporária **ou** goldens da bar.
2. Depois seguir para as demais, uma por sessão.

## Sessão 2026-11-18 — IA Coach: Room v19 (memória/conversa com TTL e revogação)

**Objetivo:** dar memória local ao Coach sem transformar memória em decisão: `coach_messages`/`coach_summaries`, migração 18→19 explícita, TTL no PRD, revogação apagando `coach_*` e export/delete incluindo as tabelas.

**Handoff:** `docs/HANDOFF_IA_COACH.md` (Room v19 concluído; próximo passo na §5).

### Concluído

- **Schema v19:** `CoachMessageEntity` (`kind`, `inputsHash`, texto validado, índice único `kind + inputsHash`) e `CoachSummaryEntity` (`weekStart` como PK) com DAOs; `MeuCoachDatabase.VERSION = 19` e `MIGRATION_18_19` aditiva criando as duas tabelas vazias, sem `fallbackToDestructiveMigration`.
- **Domínio:** `CoachMemoryPolicy` puro (mensagens 90 dias, resumos 180, corte inclusivo) e `CoachMessageKind` (`EXPLAIN`/`REVIEW`).
- **Dados:** `CoachMemoryRepository` com `recordMessage`/`recordSummary`, dedupe por contexto, TTL preguiçoso na abertura e antes de cada escrita, e `clearAll`; sem worker novo.
- **App:** `CoachViewModel` grava explicação/revisão/resumo somente com opt-in, não grava fallback e revoga apagando as tabelas em `@ApplicationScope` (a exclusão termina mesmo se a aba fechar); treinos/perfil intactos.
- **Dados do usuário:** export JSON ganhou `coachMessages`/`coachSummaries`; “apagar tudo” apaga as duas e a tela Dados informa mensagens/resumos removidos. Copy de export/delete passou a citar o histórico do Coach.
- **Docs:** ADR 0052, `DECISIONS` r1.57, `DATA_MODEL` (§3.12/§7/§9), `ARCHITECTURE` (§7), PRD (§10 + adendo), `TESTING` e handoff.

### Testes

- `:core:domain:test` 1121 (+3 `CoachMemoryPolicyTest`); `:core:data:testDebugUnitTest` 225 (+6 `CoachMemoryRepositoryTest`, +1 migração 18→19); `:app:testDebugUnitTest` 1006 (+4 Coach VM, +1 Dados); `:core:model:test` 40 = **2.392 testes, 0 falhas/erros**.
- Migração 18→19 preserva plano/sessão e cria as tabelas vazias; round-trip, dedupe, um resumo por semana, TTL com boundary e export/delete verdes.
- `:app:assembleDebug`, `spotlessCheck`, `check -x :app:testDebugUnitTest` (detekt incluído), `koverVerify` e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma regra de treino/ciência alterada.

### Decisões e observações

- TTL é política de produto, não regra fisiológica: 90 dias para mensagens (ciclo corrente) e 180 para resumos (dois macrociclos), com expiração preguiçosa e sem worker.
- Só texto aprovado pelo `CoachResponseValidator` vira memória; resumo é a narrativa LLM validada da semana fechada ligada ao `inputsHash` da revisão.
- A memória ainda **não** entra em prompt; quando entrar, será contexto de copy e todo texto voltará ao validador. O motor segue autoridade.
- Revogar bloqueia chamadas imediatamente e apaga a memória em escopo de aplicação; a UI de histórico individual fica para a próxima fatia.
- `UserDataDeletion` ganhou as contagens `coachMessages`/`coachSummaries`; `removedAnything` as considera.

### Pendente

- UI para listar/apagar mensagem individual (decisão 25 já coberta por revogação/apagar tudo).
- Pendências funcionais da 3.3 (remover dia inteiro/múltiplos dias) e goldens Roborazzi da bar.

### Próximo passo

1. Escolher **uma** pendência da §5 do handoff: remover dia inteiro/múltiplos dias na disponibilidade temporária **ou** goldens da bar.
2. Depois, a UI de histórico do Coach (se a prioridade for a decisão 17 do PRD).

## Sessão 2026-11-18 — IA Coach 3.3-B: disponibilidade temporária e treino perdido específico

**Objetivo:** completar as intenções do PRD que a 3.3-A deixou fora — “só tenho 30 min no dia Y” como disponibilidade temporária efêmera e “perdi o treino X” com seleção da sessão específica — reusando `ReplanInput`/`ApplyReplan` e o `ReplanController` compartilhado, sem criar regra de treino.

**Handoff:** `docs/HANDOFF_IA_COACH.md` (próxima fatia Room v19).

### Concluído

- **Domínio:** `TemporaryAvailability` e `ReplanIntent` puros em `ReplanModels`; `ReplanInput`/`ReplanSuggestion` carregam o intent e `ReplanCause.TEMPORARY_AVAILABILITY` é só copy. `PlanReplanner` valida o intent (dia futuro da semana, existente na disponibilidade, só reduz; data elegível do T1), força a avaliação com intent não vazio, usa um perfil efêmero **somente** no gerador/validação de dias e inclui o intent no `inputsHash`. `eligibleMissedSessions` virou API pública; o treino perdido específico força T1 mesmo com 1 sessão, sem repor volume/qualidade.
- **Aceite:** `ApplyReplan` reconstrói o contexto com `suggestion.intent`; intent que deixou de valer vira `Stale`/`NoChange` com sugestão nova. `availabilityHash`, `expectedAvailabilityHash` e o baseline persistido continuam sendo os do perfil; `AthleteProfile` e `weeklyPlans.availabilityHash` não mudam ao aceitar. `ReplanRequestQueue` substituiu `queuedExplicit` e preserva o intent de um pedido explícito enfileirado.
- **App/UI:** “Perdi um treino” abre picker com data/título/duração (vazio explica); “Tenho menos tempo” abre chips dos dias futuros + minutos com validação local `1..current-1`; o sheet mostra `requestNote`, headline específica e o label do novo cause. Hoje/Perfil não mudaram.
- **Docs:** `ARCHITECTURE` §6.4, `DATA_MODEL` (intent não persistido), `DECISIONS` r1.56, `TESTING` (contagens + vazamento do `TodayViewModelPersistTest`), PRD (adendo 3.3-B) e handoff.

### Testes

- `:core:domain:test` 1118 (+6); `:core:data:testDebugUnitTest` 218; `:app:testDebugUnitTest` 1001 (+14); `:core:model:test` 40 = **2.377 testes, 0 falhas/erros** (`--rerun-tasks`; duas execuções completas verdes depois de corrigir a higiene do `TodayViewModelPersistTest`).
- Novos: domínio (6), `EvaluateReplan` (2), `ApplyReplan` (2), Coach VM (3), fila de avaliação (3), tela (5).
- Flake conhecido (`TutorialSystemBackTest`) apareceu 2× na suíte completa; a stack apontou vazamento de transação do `TodayViewModelPersistTest`, cujos `viewModelScope` não eram cancelados antes de fechar o banco. O teardown passou a cancelar os escopos e a suíte completa ficou verde com e sem `--no-parallel`.
- `:app:assembleDebug`, `spotlessCheck`, `check -x :app:testDebugUnitTest` (detekt incluído), `koverVerify` e `:app:lintDebug` verdes; sem nova entrada de baseline.
- Nenhum dado real; nenhuma migração (schema v18); sem `fallbackToDestructiveMigration`.

### Decisões e observações

- O intent entra no `inputsHash`, **não** no `availabilityHash`: o aceite detecta troca de dia/minutos sem fingir mudança de perfil.
- O perfil efêmero existe só dentro de `PlanReplanner.evaluate`; nenhum caminho grava a disponibilidade temporária no perfil ou na semana.
- Intent não vazio não gera a cause genérica `USER_REQUEST`; a copy específica (“tempo reduzido”/treino não concluído) é mais útil e auditável.
- Remover um dia inteiro, múltiplos dias por pedido e “quero mais tempo” continuam fora do escopo.
- O undo da 3.3-A continua valendo para a revisão criada pela 3.3-B; não existe “undo de intent”.
- Nenhuma regra fisiológica, de volume ou de qualidade foi alterada.

### Pendente

- Room v19 (memória/conversa), goldens Roborazzi da bar e as pendências funcionais da 3.3 (remover dia/múltiplos dias).

### Próximo passo

1. Room v19: `coach_messages`/`coach_summaries`, `MIGRATION_18_19` explícita, TTL, export/delete e revogação apagando `coach_*`.
2. Depois goldens da bar e as pendências funcionais da 3.3.

## Sessão 2026-11-18 — IA Coach 3.3-A: confirmação + diff + undo na aba Coach

**Objetivo:** levar o replanejamento para a aba Coach com confirmação explícita, diff antes/depois e undo, reusando `EvaluateReplan`/`ApplyReplan` e extraindo a máquina de aceite do `ReplanViewModel`, sem duplicar regra de treino.

**Handoff:** `docs/HANDOFF_IA_COACH.md` (próxima fatia 3.3-B).

### Concluído

- **Máquina compartilhada:** `ReplanController` extraído para `app/replan/`, com `ReplanControllerFactory`/`ReplanOperations`; `ReplanViewModel` virou fachada de Hoje/Perfil e o Coach usa a mesma máquina (`refresh`/`replanNow`/`accept`/`decline`/`suppress`/`undo`/`dismiss`). O tratamento de stale, recusa e mensagens não foi duplicado.
- **Coach:** card “AJUSTAR A SEMANA” com “Ajustar a semana”, “Perdi um treino” e “Tenho menos tempo” (T3 explícito); `ReplanSuggestionSheet` reusa o card de Hoje com diff e selo `v{n} → v{n+1}`; confirmar aplica via `ApplyReplan`; stale reavalia e nunca aplica a sugestão velha; sucesso mostra “Semana ajustada…” com “Desfazer” e “Ver o que mudou”.
- **Undo:** `TrainingPlanRepository.undoReplan(weekStart, today, expectedVersion)` transacional e append-only: exige a versão, confere que a última revisão é a atual, restaura só o futuro `PLANNED` do snapshot, preserva hoje/passado/`DONE`/`CLOSED`, grava v+1 com trigger `UNDO` e recalcula `weeklyMinutes`/`longRunMinutes`/`qualityCount`; conflito protegido aborta sem escrever. `UndoReplan` mapeia `Applied/Stale/Rejected`; `ReplanChangesSheet` ganhou “Desfazer ajuste”.
- **Guardrail:** undo não é oferecido para revisões de sistema (`ENGINE_UPGRADE`/`DATA_READY`), que manteriam sessões velhas sob a versão nova de motor/dados sem reavaliação na abertura.
- **Docs:** `DATA_MODEL` (trigger `UNDO`), `ARCHITECTURE` §6.4 (controller/undo), `DECISIONS` r1.55, `TESTING`, PRD (adendo 3.3-A) e handoff.

### Testes

- `:core:domain:test` 1112; `:core:data:testDebugUnitTest` 218 (+5); `:app:testDebugUnitTest` 987 (+7); `:core:model:test` 40 = **2.357 testes, 0 falhas próprias** (`--rerun-tasks`). A suíte do app teve 1 falha conhecida (`TutorialSystemBackTest`, `UncaughtExceptionsBeforeTest`), verde isolada — registrada em `TESTING.md`.
- Novos: undo no repositório (5), undo no `ReplanViewModelTest` (2), Coach VM (2), tela do Coach (3).
- `:app:assembleDebug`, `spotlessCheck`, `koverVerify`, detekt (domain/data/app) e `:app:lintDebug` verdes; sem nova entrada de baseline.
- Nenhum dado real; nenhuma migração (schema v18); sem `fallbackToDestructiveMigration`.

### Decisões e observações

- Undo é **uma revisão nova** (ADR 0028), nunca rewrite nem volta do número da versão; o plano mantém `createdAt`/`createdOn` e move só `revisedAt`/`version`.
- O undo restaura `inputsHash`/`availabilityHash`/proveniência da revisão desfeita; `lastEvaluated*` e `temporalContextHash` ficam no estado atual (não houve nova avaliação).
- As três ações da 3.3-A avaliam o mesmo T3; escolher o dia/slot e a disponibilidade temporária fica para 3.3-B.
- `canUndo` deriva da última revisão + versão atual; cada tela tem sua instância de controller, mas o `ReplanSuggestionStore` (recusa/supressão) é compartilhado.
- Nenhuma regra fisiológica, de volume ou de qualidade foi alterada.

### Pendente

- 3.3-B (disponibilidade temporária/slot específico), Room v19 (memória) e goldens Roborazzi da bar.

### Próximo passo

1. 3.3-B: override efêmero de disponibilidade no `ReplanInput` + seleção de sessão específica, reusando `ReplanController`/`ApplyReplan` e validando stale no aceite.
2. Depois Room v19 e goldens da bar.

## Sessão 2026-11-18 — IA Coach 3.2: revisão da semana anterior na aba Coach

**Objetivo:** tirar do papel o MVP 3.2 do `docs/PRD_IA_COACH.md`: mostrar a semana fechada na aba Coach a partir de `WeeklyReviewCalculator` + `PlanCompletionCalculator`, com a IA apenas reescrevendo o texto e fallback determinístico.

**Handoff:** `docs/HANDOFF_IA_COACH.md` (estado da feature + próxima fatia 3.3-A).

### Concluído

- **Domínio:** `CoachReviewPromptBuilder` monta um payload minimizado (adesão, volume, qualidade, prontidão, sono, intensidade e códigos de observação) com `inputsHash` versionado (`coach-review-v1`), sem nome, GPS, timestamps exatos ou texto livre; `allowedMinutes`/`allowedPercents` delimitam o que a resposta pode citar. `CoachResponseValidator` ganhou a checagem opt-in de porcentagens (`allowedPercents`); o caminho do explain ficou inalterado.
- **Dados:** `CoachApi.review` + payload JSON aninhado para `/api/v1/coach/review`; `Http`/`Fake`/`Disabled` implementados, sem dependência nova. O proxy já tinha o system prompt `review`.
- **App:** `WeeklyReviewAssembler` extraído do `TrendsViewModel` para que Tendências e Coach reconstruam exatamente a mesma semana (sem duas verdades); `CoachReviewSource` resolve a última segunda–domingo fechada com completion de 2 semanas e intensidade de 28 dias; `CoachViewModel` ganhou `CoachReviewState` (Loading/Ready/Fallback) com cache por `inputsHash` e retry compartilhado; a tela mostra a narrativa da IA + os fatos do motor e, no fallback, mantém as observações determinísticas; a aba passou a rolar.
- **Privacidade/guardrails:** só agregados e códigos de observação viajam; revogar o opt-in bloqueia a chamada; sem perfil a revisão não aparece; número/porcentagem fora do calculado cai para o resumo do motor, nunca quebra a aba.
- **Docs:** ADR 0051 registra o proxy stateless (contrato, cadeia de fallback, sem payload em log, hardening mínimo e risco LGPD aceito); `DECISIONS` r1.54 + linha na tabela; PRD com o adendo do 3.2.

### Testes

- `:core:domain:test` 1112; `:core:data:testDebugUnitTest` 213; `:app:testDebugUnitTest` 980; `:core:model:test` 40 = **2.345 testes, 0 falhas/erros/skips** (`--rerun-tasks`).
- Novos: builder da revisão (4), validador com porcentagem (2), endpoint `review` (1), ViewModel (3), source da semana fechada (3), tela (3).
- `:app:assembleDebug`, `spotlessCheck`, `koverVerify`, detekt (domain/data/app) e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- A revisão do Coach é a mesma de Tendências por construção (`WeeklyReviewAssembler`); o Coach não redecide treino nem recalcula alvo.
- A IA continua só reescrevendo: o cartão determinístico fica sempre visível e o fallback não é tratado como erro para o atleta.
- A checagem de porcentagem é opt-in para não mudar o contrato do explain existente; a adesão é arredondada no payload (`3/4` → `75`).
- `NO_ALERTS` continua sendo uma observação explícita quando não há alerta na semana.

### Pendente

- 3.3 replanejo com confirmação + diff + undo, Room v19 (memória) e goldens Roborazzi da bar. ADR 0051 fechado nesta sessão.

### Próximo passo

1. 3.3: `PlanReplanner` + `ApplyReplan` com bottom-sheet de diff, Confirmar/Desfazer e undo real.

## Sessão 2026-11-18 — IA Coach (fora do Ciclo 4): F1 proxy + opt-in + aba Coach + F4 explicação real

**Objetivo:** tirar do papel o MVP 3.1 da `docs/VISAO_PRODUTO_IA_COACH_CORRIDA.md`: proxy OpenRouter na VPS, contrato validado, opt-in LGPD, aba Coach e explicação real com fallback determinístico, validados no S928B do usuário 0.

### Concluído

- **Questionário (33 decisões):** MVP = 3.1 + 3.2 + 3.3; IA só reescreve texto; opt-in explícito; estimativa só textual, nunca número; CI com mock, real só manual. Risco LGPD aceito e registrado.
- **PRD:** `docs/PRD_IA_COACH.md` v0.1 + adendos (fonte de verdade da feature).
- **Domínio (`core:domain/.../coach/`):** `CoachPromptBuilder` (minimizado, sem GPS/nome) + `CoachResponseValidator` (barra pace/FC/métrica inventada e duração fora do plano; total semanal + executado permitidos).
- **Dados (`core:data/.../coach/`):** `CoachApi`/`Http`/`Fake`/`Disabled`; URL/token via `-PcoachProxyUrl/-PcoachProxyToken` (vazio = desativado).
- **Proxy (`infra/coach-proxy/`, Dokploy):** stateless, `X-Coach-Token`, `/health`, sem log de payload; cadeia com fallback (só 400/401/402/422 param). Cadeia atual: `super-vl` → `openrouter/free` → `inkling-2-small` (ultra removido: 403 no free). URL: `https://meucoach-api.hojeafestaenossa.site`.
- **App:** aba central `Coach`, Perfil via avatar + engrenagem; opt-in simples com revogação; `CoachViewModel` (Loading → Ready/Fallback, cache por `inputsHash`, retry funcional); `Log.d("Coach")` para diagnóstico.
- **Aparelho:** backup em `fixtures/private/backup-2026-11-18-s928b/` (integrity ok), restore verificado, 401 sem token, cadeia via curl, explicação real na tela; 2 bugs do logcat corrigidos (retry morto, 403 abortando cadeia).

### Testes

- Novos: builder, validator, api (4), consent store (2), viewmodel (6). `assembleDebug`, testes coach e `spotlessCheck` verdes. Sem dados reais no repo.

### Pendente

- ADR 0051, Room v19, 3.2 revisão, 3.3 replanejo, goldens Roborazzi da bar.

### Próximo passo

1. 3.2 revisão da semana anterior na aba Coach (`WeeklyReviewCalculator` + validador).
2. Depois 3.3 replanejo com confirmação + diff + undo via `ApplyReplan`.

## Sessão 2026-11-18 — Ciclo 4/S17.1: smoke PEAK no aparelho + docs de fechamento (C4-55, C4-56)

**Objetivo:** validar a qualidade de PEAK com o gate do dia no aparelho e encerrar o Ciclo 4 nos docs.

### Concluído

- **C4-55 (smoke):** perfil sintético intermediário, 5K em 01/12/2026, ter/qui/sáb/dom 40 min → plano PEAK "4 treinos · 97 min" com TER `Pace de prova 5K` 25 (`RACE_PACE`), "PRÓXIMO TREINO: Qualidade a confirmar". Sem check-in, o dia rebaixa para "Qualidade a confirmar" com o rationale do `SUBJECTIVE_MISSING`; check-in 4/2/2/2 → prontidão 59 Moderada e o gate segura no `LOW_READINESS` (sono objetivo curto da noite passada); 5/1/1/1 → 68 Moderada, gate mantido. A restauração EASY→QUALITY não é alcançável esta noite sem fabricar dado de saúde (coberta por `QualityRestorationTest`, `GetTodayPrescriptionTest` e o E2E da C4-31). Review com extra e noite de 36 min fora de alcance sem relógio/escrita em dado real (cobertos por C4-43 + `G-VOL-02` e `G-DATA-02` + testes de sono). Dados reais isolados por renomeação e restaurados com 16/16 hashes, `files` idêntico e permissões do Health Connect conferidas; app reaberto no perfil real sem crash. Nada de dado real no repo.
- **C4-56 (docs):** `CICLO_4_TREINO_REAL.md` (§0/§6/§7/§10.3), `ROADMAP.md` (Ciclo 4 encerrado, v1.57), `DECISIONS.md` (r1.53) e `TESTING.md` (contagens 2.310 + flakes conhecidos).

### Testes

- `:core:domain:test` 1099; `:app:testDebugUnitTest` 963; `:core:data:test` 208; `:core:model` 40 = **2.310 testes, 0 falhas/erros/skips**.
- App verde na 2ª passagem `--rerun-tasks --no-parallel` (a 1ª caiu no flake conhecido `TutorialSystemBackTest`, verde isolado); `check -x :app:testDebugUnitTest`, `:app:assembleDebug`, `koverVerify` e `spotlessCheck` verdes.
- Flakes conhecidos registrados em `TESTING.md`: `TutorialSystemBackTest` (cascata `UncaughtExceptionsBeforeTest` com transação Room vazada) e `MetricsImportViewModelTest` (timeout de 30 s); ambos passam isolados.

### Decisões e observações

- O gate segurou a qualidade com 5/1/1/1 por causa do sono objetivo curto da noite passada: precedência sono > subjetivo funcionando como projetado; sem verde objetivo não há KEEP.
- C4-55 marcado DONE com escopo explícito: o que o aparelho não alcança sem violar privacidade/relógio fica amarrado a golden + teste, sem lacuna de cobertura.
- Nenhum dado real no diff; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Próximo passo

1. P1-12 (4 semanas de uso real) / Fase 2 — fora do Ciclo 4.

## Sessão 2026-11-17 — Ciclo 4/S17: smoke sintético no aparelho + copy da confiança (C4-55 parcial, C4-61)

**Objetivo:** validar o app no aparelho com um cenário sintético completo, sem expor dados reais, e corrigir a copy enganosa encontrada no primeiro plano.

### Concluído

- **Smoke sintético E2E:** perfil novo, plano BASE (4 sessões, longão 45, sem qualidade na primeira metade), gate do dia (strides 25 → fácil 20 por prontidão moderada), check-in sem default (5/1/1/1, “Salvar” bloqueado até responder), briefing com passos que somam 20 min, importação FIT (4,05 km/27:55/6:54/km), prova 5K com meta 30:00 e referência 6:00/km, e reavaliação automática `DATA_READY` v1→v2 com diff.
- **C4-61:** a explicação do plano de baixa confiança agora distingue falta de histórico de volume, carga incompleta e recuperação parcial; a nota do card usa o mesmo motivo e a confiança não afirma mais que não muda na semana. A nota do `DATA_READY` passou de “dados completos” para “dados disponíveis”.
- **Privacidade:** os dados reais ficaram no aparelho; as pastas foram renomeadas para o teste e restauradas com 16 hashes, contagem/tamanho de `files` e permissões do Health Connect conferidos. Nada de dado real no repo; as 60 capturas do cenário sintético (com leituras reais de Health Connect somente leitura) ficam em `/tmp/opencode/meucoach-smoke-20261117` e podem ser apagadas.

### Testes

- `:core:domain:test` 1099; `:app:testDebugUnitTest` 963 (+4); `:core:data:test` 208; `:core:model` 40 = **2.310 testes**.
- App completo verde com `--rerun-tasks --no-parallel`; `check -x :app:testDebugUnitTest`, `:app:assembleDebug`, `koverVerify` e `spotlessCheck` verdes.
- Flakes conhecidos em execuções paralelas: `MetricsImportViewModelTest` (timeout de 30 s) e `TutorialSystemBackTest` (cascata `UncaughtExceptionsBeforeTest` com vazamento de transação Room); ambos passam isolados e a suíte completa passou sem paralelismo. Nenhum é da C4-61.
- APK debug reconstruído e instalado no S24 (`adb install -r`, dados preservados).

### Decisões e observações

- O achado do smoke era de copy, não de cálculo: o primeiro plano fica `LOW` porque ainda não há histórico de volume, não porque faltam dados de recuperação. A UI agora usa os marcadores `R-PLAN-01`/`R-DATA-01` para escolher o motivo real.
- C4-55 segue aberto apenas para os cenários que o plano sintético não alcançou: qualidade em BUILD/PEAK, review com treino extra e noite de 36 min.
- Nenhum dado real no diff; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Próximo passo

1. Fechar C4-55 nos cenários restantes.
2. Fechar C4-56 com `PROGRESS`, `ROADMAP`, `DECISIONS` e `TESTING`.

## Sessão 2026-11-17 — Ciclo 4/S16: suíte completa e gates da fase (C4-54)

**Objetivo:** fechar a S16 com evidência de execução limpa da suíte inteira e dos gates da fase, sem depender de cache.

### Concluído

- **Suítes completas forçadas** (`--rerun-tasks`): `:core:model:test` 40, `:core:domain:test` 1099, `:core:data:testDebugUnitTest` 208 e `:app:testDebugUnitTest` 959 — **2.306 testes, 0 falhas, 0 erros e 0 skip**.
- **Gates da fase:** `./gradlew check :app:assembleDebug koverVerify spotlessCheck` verde; `koverVerify` reexecutado sobre os dados novos; `check` cobre detekt, lint, Kover e o gate FIT (93,01% de branches).
- **Goldens da fase verdes** na execução nova: `G-PER-03`, `G-PER-04` (inline no `LongRunSizingTest`), `G-PER-05`, `G-PER-06`, `G-LOAD-03`, `G-READY-05`, `G-DATA-02`, `G-VOL-02` e `G-UPGRADE-01`.

### Testes

- Nenhum flake nesta execução; diferente de S15.1, `TutorialSystemBackTest` e `MetricsImportViewModelTest` passaram na suíte cheia forçada.
- Nenhum `@Ignore`/`@Disabled` no código de teste.
- Nenhum código, migração ou fixture alterado.

### Decisões e observações

- A primeira passagem do `check` reutilizou cache de domain/model/app; para o aceite da C4-54, as quatro suítes foram reexecutadas com `--rerun-tasks`.
- O gate visual do Roborazzi (`verifyRoborazziDebug`) é uma invocação explícita separada e não faz parte do aceite da C4-54; o drift pré-existente em `activity-comparison-*`, `checkin-*` e `health-*` registrado em S15.1 permanece fora do escopo.
- S16 encerrada; próxima é S17/C4-55 (smoke no aparelho).

### Próximo passo

1. S17 / C4-55: smoke no aparelho com dados sintéticos + leitura real somente leitura.
2. Depois S17 / C4-56: docs de fechamento (`PROGRESS`, `ROADMAP`, `DECISIONS`, `TESTING`).

## Sessão 2026-11-17 — Ciclo 4/S16: versões de motor `weekly-plan-v7`/`daily-prescription-v6` (C4-53)

**Objetivo:** fechar o versionamento do motor — todo plano v6 da semana vigente passa pelo `PlanUpgrade`, e toda prescrição v5 é superseded por uma v6 sem reescrever o histórico.

### Concluído

- **Plano:** `WeeklyPlanGenerator.ENGINE_VERSION` = `weekly-plan-v7`; todo plano v6 vira alvo real do `PlanUpgrade` na abertura (`G-UPGRADE-01` deixa de usar versão simulada).
- **Dia:** `PrescriptionPolicy.ENGINE_VERSION` = `daily-prescription-v6`; uma prescrição v5 com o mesmo `inputsHash` gera nova linha v6 com `supersedesId`, mantendo a anterior.
- **Testes:** strings exatas das duas versões, fluxo v5→v6 da prescrição, alvos de upgrade derivados da constante e fixtures stale atualizadas para v6.
- **Docs:** `ARCHITECTURE`, `DATA_MODEL`, `SPORTS_SCIENCE`, ADRs 0047/0048 e `DECISIONS` (r1.52) com o esquema real de versões.

### Testes

- `:core:domain:test` 1099 verdes (+2); `:app:testDebugUnitTest` 959 (+1); `:core:data:test` 208; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, kover e detekt (domain/data/app) verdes; FIT 93,01%.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (duas strings exatas + prescrição v5 falhavam antes).
- O default da coluna `weekly_plans.generatorVersion` continua `'weekly-plan-v6'` (legado da migração v18); o motor grava v7 em toda linha nova.
- `session-library-v2` permanece implícito no catálogo; o contrato persistido de upgrade é `weekly-plan-v7`.
- S16 segue com C4-54 (suíte completa/goldens/Kover/detekt/spotless).

### Próximo passo

1. S16 / C4-54: rodar a suíte completa e os gates da fase; registrar flakes.
2. Depois S17 / C4-55 (smoke no aparelho) e C4-56 (docs de fechamento).

## Sessão 2026-11-17 — Ciclo 4/S15: `createdAt` estável e higiene do plano (C4-60)

**Objetivo:** fechar a FR-413 — o plano não confunde mais “criação” com “última gravação”; `createdAt`/`createdOn` ficam estáveis e só `revisedAt` muda em revisão.

### Concluído

- **`saveWeek`:** preserva `createdAt` e `createdOn` da linha existente; a primeira gravação carimba, as seguintes herdam. Conteúdo re-salvo não reescreve a data de criação.
- **Revisão:** `applyReplan`/`applyUpgrade` continuam movendo só `revisedAt` (e `version`), mantendo `createdAt`/`createdOn`.
- **Auditoria:** `StoredWeeklyPlan` ganhou `createdAt`; `PlanJson` já exportava `createdAt`/`revisedAt`.
- **Teste de repositório:** criar → re-salvar com `createdOn` diferente → revisar; `createdAt`/`createdOn` estáveis, `revisedAt` muda, metadados do `PlanJson` consistentes. O upgrade também tem assert de `createdAt`.

### Testes

- `:core:data:testDebugUnitTest` 208 verdes (+1); `:app:testDebugUnitTest` 958; `:core:domain:test` 1097; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:data:koverVerify` e `:core:data:detekt` verdes; FIT 93,01%.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (o teste falhava no `createdAt` e no `createdOn` reescritos).
- `saveWeek` não virou revisão: `version`, `revisionReason`, `revisedAt` e fingerprints continuam preservados; só os caminhos explícitos de revisão avançam `revisedAt`.
- S15 encerrada; S16 abre com C4-53 (versões de motor).

### Próximo passo

1. S16 / C4-53: `weekly-plan-v7`/`daily-v6`, TDD.
2. Depois S16 / C4-54 (suíte completa/goldens/Kover/detekt/spotless).

## Sessão 2026-11-17 — Ciclo 4/S15: copy do rationale sem contradição (C4-59)

**Objetivo:** fechar a FR-412 no rationale do plano — cada frase de progressão/volume deve corresponder ao que o gerador realmente fez, sem prometer 2ª qualidade inexistente, culpar a disponibilidade numa descarga ou inventar monotonia.

### Concluído

- **Progressão liberada:** o texto original só aparece com 2 qualidades. Com o gate aberto e 1 oportunidade, o rationale nomeia o catálogo de 1 estímulo ou a agenda sem outro dia seguro separado do longão.
- **Volume:** removida a frase genérica “O volume segue limitado pela disponibilidade”, que contradizia a descarga (−25%) e a linha de volume imediatamente anterior.
- **Monotonia:** nula deixou de ser descrita como “≥2,0”; o plano diz “não é calculável” e mantém a qualidade para o dia decidir.
- **Conclusão:** a copy passou a dizer “com evidência”; `strongCompletionRatio` não é conclusão bruta, e uma semana 4/4 `MANUAL` não é “0% de conclusão”.
- **Consistência:** o hint de volume abaixo de 80% e o detalhe da 2ª oportunidade também citam evidência.
- **Detekt:** `progressionBlockedRationale` foi dividido em `progressionBlockedByLoad` (complexidade 20).

### Testes

- `:core:domain:test` 1097 verdes (+5: slot único após progressão, catálogo de 1 estímulo, deload, monotonia nula, evidência manual); `:app:testDebugUnitTest` 958; `:core:data:test` 207; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify` e `:core:domain:detekt` verdes; FIT 93,01%.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (5 testes novos falhavam antes).
- A progressão continua sendo liberada pelo mesmo gate (`permitsProgression` + ≥80% com evidência + 4+ dias + sem taper); C4-59 só impede a copy de sugerir uma 2ª sessão que a agenda não comporta.
- Nenhuma mudança de schema/UI; o app consome o rationale persistido como antes.

### Próximo passo

1. S15 / C4-60: `createdAt` estável no `saveWeek` (FR-413), TDD.
2. Depois S16 (C4-53/C4-54).

## Sessão 2026-11-17 — Ciclo 4/S15: horizonte de 5K e pace dinâmico (C4-58)

**Objetivo:** fechar a FR-411 — prova de 5K distante não vira manutenção, o bloco específico entra no fim e o `PEAK` usa o pace da previsão atual com gap explícito da meta (ADR 0043/0047).

### Concluído

- **Horizonte:** `MacroPlanResolver` v2 usa 12 semanas para 5K quando a prova está a 9+ semanas; entrada tardia (≤8 semanas) mantém a tabela de 8 semanas com `BASE` curta + `BUILD`/`PEAK`/taper. 10K segue em 8; meia 12; maratona 16.
- **Modo geral:** prova além do horizonte não congela mais em `BASE`; o gerador passa `race = null` ao `MesoCycle` e preserva a rotação `BASE`/`BUILD` com a oportunidade estrutural de qualidade.
- **Pace dinâmico:** `RacePaceResolver` resolve o bloco `GOAL_*` a partir do `RaceTimePredictor` do dia. `PrescriptionTargets` do `PEAK` é `PACE` com a faixa prevista (sem teto de FC inventado) ou `RPE 8` sem previsão recente.
- **Meta × previsão:** gap explícito no rationale e na UI da previsão; meta >5% mais rápida é chamada de ambiciosa e nunca vira pace; dentro de 5% é referência; mais lenta não desacelera. O card de prova ganhou a linha `race-prediction-gap`.
- **Golden `G-PER-06`** (`fixtures/golden/per-horizon/`): 5K a 26 semanas no modo geral BUILD com "Intervalos"; bloco específico de 12 semanas; PEAK a 6:12/km diante da meta ambiciosa de 29:00; meta mais lenta só muda o gap; sem prova, sem PEAK/taper.
- **Docs:** `SPORTS_SCIENCE` §8.1/§8.4/§14 (`R-PER-01`, `R-PER-04`), ADR 0043 (tabela 5K e status), ADR 0047 (status + C4-58), `DECISIONS` r1.51, `ARCHITECTURE` (`macro-plan-v2`), `TESTING` + `fixtures/golden/README`.

### Testes

- `:core:domain:test` 1092 verdes (+29: `RacePaceTest` 15, `RacePaceIntegrationTest` 3, `RaceHorizonTest` 2, `PlanHorizonGoldenTest` 5, `MacroPlanTest` +4); `:core:data:test` 207; `:app:testDebugUnitTest` 958 (+1 tela do gap).
- `:app:assembleDebug`, `spotlessCheck`, kover (domain/data/app), detekt (domain/data/app) e `:app:lintDebug` verdes; FIT 93,01%.
- `verifyRoborazziDebug` verde para `ProfileScreenshotTest`/`TodayScreenshotTest` após regravar `profile-race-*` e `today-race-*`.
- `./gradlew check -x :app:testDebugUnitTest` verde; a suíte completa do app passou isolada. O `check` completo falhou no flake conhecido `TutorialSystemBackTest` (`UncaughtExceptionsBeforeTest`; "Database is closed" de um invalidation tracker Room vazado, arquivo não tocado), verde isolado e na suíte isolada.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (horizonte, general mode, pace dinâmico, golden). O `MacroPlanTest` antigo “prova além do horizonte” passou de 10 para 12 semanas (justificativa FR-411); `MacroWiringTest` idem (70 → 90 dias).
- O pace de prova é a previsão do VDOT; a meta é referência. O `withQualityCopy` reaplica o gap depois da escala de volume/taper, então o texto final nunca perde a explicação.
- O `raceTargetTimeSec` entra no `WeeklyPlanInput`/`ReplanInput` e no `inputsHash` do replanner, mas não no fingerprint de perfil (mudar só a meta no meio da semana atualiza a próxima geração; o bump de versões fica em C4-53).
- S15 segue aberta; C4-59 (copy contraditória) e C4-60 (`createdAt` estável) são as próximas.

### Próximo passo

1. S15 / C4-59: copy contraditória do rationale (FR-412), TDD.
2. Depois S15 / C4-60 e S16 (C4-53/C4-54).

## Sessão 2026-11-17 — Ciclo 4/S15: precedência FC×pace explícita (C4-57)

**Objetivo:** fechar a FR-410 no motor e na superfície — `TargetKind` decide o alvo principal (FC/RPE no fácil, pace no quality) e o briefing/sheet mostra destaque vs referência (ADR 0047 §2.8).

### Concluído

- **Domínio:** `TargetKind` (`HEART_RATE`, `PACE`, `RPE`, `MIXED`) + `PrescriptionTargets.primary` obrigatório, decidido por `PrescriptionPolicy.primaryFor` (tipo + conteúdo); fácil sem LTHR carrega RPE 4 com pace de referência; calor preserva a precedência.
- **Briefing:** `targetGuidance` por precedência ("Guie pelo esforço e pela FC…", "Use o pace do bloco; a FC confirma…", sem "Se usar…").
- **UI:** seção ALVO do briefing com ordem principal-primeiro + nota "Principal: …" (`briefing-target-primary-note`); screenshots `today-briefing-*` re-gravados e verificados.
- **Dados:** chave `primary` no JSON de alvos com fallback legado por conteúdo (sem migração de schema).
- **Docs:** `SPORTS_SCIENCE` v1.10 (`R-ZONE-01 v2` no §14; título do catálogo inalterado de propósito).
- **Testes:** `TargetPrecedenceTest` (11: 8 policy + 3 briefing), `PrescriptionJsonTargetsTest` (3: round-trip, legado, desconhecido), `TodayBriefingTest` (+2 ordem/nota).

### Testes

- `:core:domain:test` 1063 verdes (+12); `:app:testDebugUnitTest` 957 verdes (+2); `:core:data:test` 207 verdes (+3); `:core:model` 40 intacto.
- `:app:assembleDebug`, `spotlessCheck`, kover (domain/data/app), detekt (domain/data/app), `:app:lintDebug` e `verifyRoborazziDebug` (briefing) verdes.
- Nenhum dado real; nenhuma migração de schema; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (campo inexistente; copy nova). `primary` obrigatório: 53 sites atualizados explicitamente; `copy()` preserva.
- Linhas `PLANNED` antigas (sem `primary`) derivam por conteúdo no codec e viram nova versão na reavaliação (inputsHash cobre `planned.targets`, precedente C4-19).
- S15 aberta; C4-58 (horizonte 5K/base + pace dinâmico) é a próxima.

### Próximo passo

1. S15 / C4-58: horizonte 5K/base + pace dinâmico (FR-411), TDD.
2. Depois S15 (C4-59/C4-60: copy do rationale, `createdAt` estável).

## Sessão 2026-11-17 — Ciclo 4/S14: sono plausível + docs `R-DATA-02` (C4-37)

**Objetivo:** congelar o sono plausível como golden (FR-407, ADR 0049 §2.4/§6) e fechar o ADR 0049 no papel, com teste + docs.

### Concluído

- **Golden `G-DATA-02`** (`fixtures/golden/sleep-nights/`): quatro noites com check-in 4/2/2/2 e carga que passa em tudo — 36 min → suspeita/`null`, prontidão 75 verde, qualidade mantida; 6 h + cochilo 30 min → 360 min válidos, 60 âmbar, gate `LOW_READINESS`; 5h30 → 330 min `SHORT_SLEEP`, 52 âmbar, gate `SHORT_SLEEP`; fragmentada (4 h + gap 3 h) → maior bloco 240 min, 44 âmbar, gate `SHORT_SLEEP`. Scores verificados à mão e confirmados pelo teste.
- **Domínio:** `SleepNightsGoldenTest` (1: validador + agregador + prontidão + gate por caso, diagnóstico 1 suspeita/1 fragmentada).
- **Docs:** `SPORTS_SCIENCE` v1.9 (§9.3 com `R-DATA-02` + caso canônico, §14 com a linha da regra); ADR 0049 (status implementado, matriz `G-DATA-02`, §10); PRD (§12 C4-37); `DECISIONS` r1.50; `fixtures/golden/README` + `TESTING` com `G-DATA-02`.
- **ADR 0049 implementado por completo** (C4-28..C4-37, S4/S8/S11/S14). Sem colisão de IDs.

### Testes

- `:core:domain:test` 1052 verdes (+1); `spotlessCheck` verde.
- App/data/model intactos (955/204/40; gates de C4-32 seguem verdes).
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (expected ausente → `IllegalStateException`; 2 imports ajustados).
- A copy de diagnóstico ("1 noite ignorada por dados implausíveis de sono") já existia desde C4-35; C4-37 não mexe em UI.
- S14 encerrada (C4-26/C4-27/C4-32/C4-33/C4-37); S15 abre com C4-57.

### Próximo passo

1. S15 / C4-57: `TargetKind`/precedência FC×pace (FR-410), TDD.
2. Depois S15 (C4-58..C4-60: horizonte, copy, `createdAt`).

## Sessão 2026-11-17 — Ciclo 4/S14: docs `R-READY-06` e renumeração G-READY-03/05 (C4-33)

**Objetivo:** fechar o ADR 0049 no papel — `R-READY-06` com golden, copy/UI e a renumeração da matriz do check-in, sem código.

### Concluído

- **`SPORTS_SCIENCE` v1.8:** §7.3 com a regra `R-READY-06` (verde parcial sem check-in não libera; 3/3/3/3 não é default; check-in tardio restaura via `R-PRESC-02`) + caso canônico `G-READY-05`; §14 com a linha da `R-READY-06` (SAW/BUCHHEIT, LIMITED).
- **ADR 0049:** status implementado (C4-28..C4-33, C4-34..C4-36) + §10 com o registro S4/S8/S11/S14 + nota de renumeração (`G-READY-03` histórico de doença intacto; matriz é `G-READY-05`); resta C4-37.
- **PRD:** `G-READY-03` → `G-READY-05` na matriz do check-in (FR-406, §9.2, backlog C4-32, anexo C) e no DoD; C4-32/C4-33 com aceite atualizado.
- **`DECISIONS.md`:** r1.49 + linha do ADR 0049 como implementado em prontidão/check-in (sono fica para C4-37).

### Testes

- Docs apenas; `git diff --check` + `spotlessCheck` verdes; sem código alterado (gates de C4-32 seguem verdes: 1051/955/204/40).
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- `R-READY-06` não mudou (no código desde C4-04/C4-29, no catálogo desde C4-52); C4-33 só amarra regra, golden, copy e IDs.
- S14 segue aberta; C4-37 (`G-DATA-02` + docs de sono) é a próxima.

### Próximo passo

1. S14 / C4-37: golden `G-DATA-02` + docs `R-DATA-02` (36 min vs cochilo vs 5h30), TDD.
2. Depois S15 (C4-57..C4-60: alvos, horizonte, copy, `createdAt`).

## Sessão 2026-11-17 — Ciclo 4/S14: matriz do check-in + copy no "Por quê?" (C4-32)

**Objetivo:** congelar a matriz do check-in como golden (FR-406, ADR 0049 §2.1/§6) e fazer o "Por quê?" da prontidão citar `R-READY-06` com o prompt do check-in.

### Concluído

- **Golden `G-READY-05`** (`fixtures/golden/readiness-checkin/`): mesma base objetiva verde dos goldens `G-READY-01/03/04` (sono 7h30, HRV, FC de repouso) com carga sintética que passa em tudo; 4 casos — sem check-in (76 `GREEN`, `SUBJECTIVE_MISSING`, gate `R-READY-06`), 3/3/3/3 (67 `AMBER`, gate `LOW_READINESS`/`R-READY-03`), 4/2/2/2 (76 `GREEN`) e 5/1/1/1 (84 `GREEN`), os dois últimos com gate `R-PER-03`. Valores verificados à mão e confirmados pelo teste.
- **Domínio:** `ReadinessCheckinGoldenTest` (1: readiness + `QualityGate` + copy do gate por caso).
- **App:** `buildReadinessExplanation` cita `R-READY-06` e alerta "Faça o check-in de hoje para liberar o treino forte." quando o check-in falta (frase exata do gate); `TodayReadinessExplanationTest` (2).
- **Docs:** `fixtures/golden/README` + `docs/TESTING.md` (tabela de goldens) com `G-READY-05`; checklist com a colisão de IDs e a S14.2.

### Testes

- `:core:domain:test` 1051 verdes (+1); `:app:testDebugUnitTest` 955 verdes (+2); `:core:data:test` 204 verdes; `:core:model` 40 intacto.
- `:app:assembleDebug`, `spotlessCheck` (com `spotlessApply` de import order), kover (domain/data/app), detekt (domain/data/app) e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (expected ausente → `IllegalStateException`; copy sem `R-READY-06` falhava).
- **Colisão de IDs (load-bearing, precedente C4-26):** `G-READY-03` já nomeia o fixture de doença (`readiness-illness`), anterior ao PRD; o PRD/ADR 0049 reutilizaram o ID para a matriz do check-in. A matriz foi congelada como **`G-READY-05`**; o `G-READY-03` histórico fica intocado e a renumeração vai ao ADR 0049/PRD na C4-33.
- S14 segue aberta; C4-33 (docs `R-READY-06` + renumeração) é a próxima.

### Próximo passo

1. S14 / C4-33: docs `R-READY-06`, `SPORTS_SCIENCE`, ADR 0049 (incluir a renumeração G-READY-03/05), sem código.
2. Depois S14 (C4-37: golden `G-DATA-02` + docs de sono).

## Sessão 2026-11-17 — Ciclo 4/S14: docs `R-LOAD-03 v3` e renumeração G-LOAD-02/03 (C4-27)

**Objetivo:** fechar o ADR 0046 no papel — `R-LOAD-03 v3` com golden, copy/UI e a renumeração do cold-start, sem código.

### Concluído

- **`SPORTS_SCIENCE` v1.7:** §6.3 com o caso canônico `G-LOAD-03` + copy/UI de calibração, §7.2 com a ortogonalidade calibração × prontidão (dia verde pode exibir "em calibração"), §8.3 com o golden no volume mantido, §14 com o golden na linha da `R-LOAD-03`.
- **ADR 0046:** status implementado (C4-22..C4-27) + §10 com o registro S3/S14 + nota de renumeração (`G-LOAD-02` histórico do `load-engine` intocado; cold-start é `G-LOAD-03`); rollout inalterado (bump segue em C4-53).
- **PRD:** `G-LOAD-02` → `G-LOAD-03` no cold-start (FR-405, §9.2, backlog C4-26, anexo C) e `G-LOAD-02/03` no DoD.
- **`DECISIONS.md`:** r1.48 + linha do ADR 0046 como implementado.

### Testes

- Docs apenas; `git diff --check` + `spotlessCheck` verdes; sem código alterado (gates de C4-26 seguem verdes: 1050/953/204/40).
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- `R-LOAD-03 v3` não mudou (completa desde S3); C4-27 só amarra golden, copy/UI e IDs.
- A frase "8 de 28 dias" usa `baselineDays` (C4-26); registrada no ADR §10 para C4-59 não reinterpretar.
- S14 segue aberta; C4-32 (`G-READY-03` + copy) é a próxima.

### Próximo passo

1. S14 / C4-32: golden `G-READY-03` + copy (sem check-in vs 3/3/3/3 vs 4/2/2/2 vs 5/1/1/1), TDD.
2. Depois S14 (C4-33, C4-37: docs de prontidão/sono + `G-DATA-02`).

## Sessão 2026-11-17 — Ciclo 4/S14: golden do cold-start + copy "em calibração" (C4-26)

**Objetivo:** congelar o cold-start da carga como golden e mostrar "em calibração" em vez de número que parece veredito (FR-405, ADR 0046 §2.4/§2.5/§6).

### Concluído

- **Golden `G-LOAD-03`** (`fixtures/golden/load-calibration/`): 8 dias de carga rTSS + 13 de pré-história → `acwrReliable=false` com `acwr=1,6` (acima do veto, e mesmo assim `acwrHigh=false`); qualidade mantida via `QualityGate` (`R-PER-03`, verde + check-in); volume mantido com `ACWR_UNRELIABLE` (120 min, +0%); copy exata da FR-405 ("8 de 28 dias de histórico; ACWR em calibração"). Doubles com tolerância `1e-6`.
- **Domínio:** `LoadSnapshot.calibrationNote()` puro (`null` quando confiável, stale ou sem baseline objetivo).
- **App:** pill "Carga em calibração" no Hoje quando `!acwrReliable` (`TodayUiState.acwrReliable`, fiado no `TodayViewModel`); "Aumento" vira "—" + nota `load-calibration-note` em Tendências; mesma nota no "Por quê?" quando o snapshot é KNOWN mas não confiável; ajuda do "Aumento" declara a calibração.
- **Testes:** `LoadCalibrationGoldenTest` (1: engine + gate + volume + copy), `TodayPlanTest` (+1 pill), `TodayExplanationLoadTest` (+1 nota), `TrendsScreenTest` (+2 nota presente/ausente).
- **Docs:** `fixtures/golden/README` + `docs/TESTING.md` (tabela + lista) com `G-LOAD-03`; checklist com a colisão de IDs e a S14.

### Testes

- `:core:domain:test` 1050 verdes (+1); `:app:testDebugUnitTest` 953 verdes (+4); `:core:data:test` 204 verdes; `:core:model` 40 intacto.
- `:app:assembleDebug`, `spotlessCheck` (com `spotlessApply`), `:core:domain:koverVerify`, `:core:data:koverVerify`, `:app:koverVerify`, detekt (domain/data/app) e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (expected ausente → `IllegalStateException`; pill sem o campo não compilava; `BEGINNER_GUARD` travou o gate do golden até o perfil virar `INTERMEDIATE`; smart cast cross-module de `snapshot.acwr` resolvido com `takeIf`).
- **Colisão de IDs (load-bearing, decidida com o usuário):** `G-LOAD-02` já nomeava o `load-engine` de série completa (commit anterior ao PRD); o PRD/ADR 0046 reutilizaram o ID para o cold-start. O cold-start foi congelado como **`G-LOAD-03`**; o `G-LOAD-02` histórico fica intocado; a renumeração vai ao ADR 0046/PRD na C4-27. Sem código do `load-engine` alterado.
- A copy usa `baselineDays` (dias objetivos — o "8" da FR-405), não `historyDays` (15); C4-27 confere ao documentar.
- `calibrationNote()` devolve `null` com fonte stale ou baseline zerado: Hoje vazio/stale e Tendências sem histórico mantêm as copies antigas.
- `TodayUiState.acwrReliable` default `true` preserva previews e testes sem snapshot.

### Próximo passo

1. S14 / C4-27: docs `R-LOAD-03 v3`, `SPORTS_SCIENCE` §6.3/§7.2/§8.3, ADR 0046 (incluir a renumeração G-LOAD-02/03), sem código.
2. Depois S14 (C4-32, C4-33, C4-37: goldens `G-READY-03`/`G-DATA-02` + docs de prontidão/sono).

## Sessão 2026-11-17 — Ciclo 4/S13: review "planejada/mantida/rebaixada" + crédito do extra (C4-43)

**Objetivo:** levar a decisão do dia e o crédito do treino extra para o review semanal (FR-401/FR-408, ADR 0050 §7): "Qualidade: 1 planejada, 1 mantida" ou "1 planejada, 1 rebaixada (motivo)".

### Concluído

- **Domínio:** `WeeklyQuality` + `QualityWeekSummary` puros (mantida = dia manteve `QUALITY`; rebaixada = `qualityBlockReason` + detalhe; sem decisão gravada = sem linha); `WeeklyReview.quality` e `WeeklyVolume.extraMin` com a calculadora repassando.
- **App:** `WeeklyReviewFormat.qualityLine` (plural, motivo do dia, sem inventar) e `volumeExtra` ("Inclui 28 min de treino fora do plano — contou para o volume."); card com bloco `weekly-review-quality` e legenda do extra no volume.
- **Fiação:** `TrendsViewModel` com `DailyPrescriptionRepository` (última decisão de cada data de qualidade + resumos não vinculados como extra).
- **Testes:** `QualityWeekSummaryTest` (7), calculadora (+1), formato (+4), VM (+3), tela (+1).
- **Docs:** `docs/TESTING.md` (lista do review) com os novos testes.

### Testes

- `:core:domain:test` 1049 verdes (+8); `:app:testDebugUnitTest` 949 verdes (+8); `:core:data:test` verde.
- `spotlessCheck`, `:core:domain:koverVerify`, `:app:koverVerify`, detekt (domain/data/app) e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (formato sem função; 1 falha: "0 mantidas" — partes zeradas omitidas, forma do PRD §8.4).
- Detekt `CyclomaticComplexMethod`/`LongMethod` do `calculate` ressurgiu: o ID do baseline inclui a assinatura (precedente C4-44); baseline atualizado no formato vigente, sem achado novo.
- Regra 2 honrada: o VM só agrega (soma/vínculo `activityId`); a decisão é função pura do domínio. Linha do review só com decisão gravada (FR-011).
- S13 encerrada (C4-41..C4-43).

### Próximo passo

1. S14 / C4-26: golden `G-LOAD-02` + copy "em calibração", TDD.
2. Depois S14 (C4-27, C4-32, C4-33, C4-37: docs de carga/prontidão/sono + goldens `G-READY-03`/`G-DATA-02`).

## Sessão 2026-11-17 — Ciclo 4/S13: docs `R-PLAN-01 v2` e `R-LVL-03` (C4-42)

**Objetivo:** fechar o ADR 0050 no papel — regra de volume real e de graduação com treino extra documentadas, sem código.

### Concluído

- **`SPORTS_SCIENCE` v1.6:** §8.3 com o caso `G-VOL-02` + copy do crédito e `LEGACY` fora da base; §8.12 novo com `R-LVL-03` (nível controla volume/frequência/complexidade; longão real 60/90 via `StrongRun`; duração planejada não basta); §14 com `R-PLAN-01 v2` e `R-LVL-03` (texto canônico do PRD §13).
- **Docs:** ADR 0050 (status + §10 com o registro C4-38..C4-42 e a reconciliação base 142→151) e `DECISIONS.md` (r1.47 + linha do ADR 0050).

### Testes

- Docs apenas; `git diff --check` + `spotlessCheck` verdes; sem código alterado (gates de C4-41 seguem verdes: `:core:domain:test` 1041).
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- `R-PLAN-01 v2` é rótulo de docs (o código emite `R-PLAN-01`, precedente `R-PLAN-03 v2`); `ExplanationCatalog` inalterado (só IDs emitidos, C4-52).
- §13 de evidências inalterado (SEILER/PFITZINGER/DANIELS/FRIEL já registradas).
- S13 segue aberta; C4-43 (review "planejada/mantida/rebaixada") é a próxima.

### Próximo passo

1. S13 / C4-43: review "planejada/mantida/rebaixada" (copy/UI do treino extra no review), TDD.
2. Depois S14 (C4-26/C4-27/C4-32/C4-33/C4-37: UI/copy de carga, prontidão, sono + docs).

## Sessão 2026-11-17 — Ciclo 4/S13: golden `G-VOL-02` + copy do treino extra (C4-41)

**Objetivo:** congelar o crédito do treino extra como golden (ADR 0050 §2.1–§2.2, FR-408): base real, adesão só planejada e copy "treino extra contou".

### Concluído

- **Golden:** `fixtures/golden/vol-02/` (input/expected/README): 3×38 concluídas com `ACTIVITY` (114, 3/3) + extra 28 → base 142, alvo 151 (+6%), 1 oportunidade BUILD (5K a 34 dias), rationale com base/+6%/alvo/adesão e o crédito do extra.
- **Copy:** `WeeklyPlanGenerator.extraTrainingNote` deriva o extra (`strongMinutes` da referência − plano concluído forte) e a adesão (`3/3`); `LEGACY` nunca aparece (só `ACTIVITY`/`GUIDED` provam volume).
- **Testes:** `PlanVolumeGoldenTest` (2): golden do extra + `LEGACY` 33 fora da base.
- **Docs:** `fixtures/golden/README` + `docs/TESTING.md` (tabela + lista) com `G-VOL-02`; checklist com a reconciliação numérica.

### Testes

- `:core:domain:test` 1041 verdes (+2); `spotlessCheck` verde.
- Sem código de app/data alterado (gates de C4-20 seguem verdes: `:app:testDebugUnitTest` 941, `:core:data:test` 204, `:core:model` 40).
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (3 falhas: sem prova o plano vinha sem qualidade e com 150 min; com 5K virou BUILD com 151; copy ausente).
- Reconciliação: o "base 127" do rascunho era o alvo do cenário antigo (120 → 127); o correto é base 142 → alvo 151. `R-PLAN-01 v2`/`R-LVL-03` ficam para C4-42; review em C4-43.

### Próximo passo

1. S13 / C4-42: docs `R-PLAN-01 v2`, `R-LVL-03`, ADR 0050 (sem código).
2. Depois S13 / C4-43 (review "planejada/mantida/rebaixada").

## Sessão 2026-11-17 — Ciclo 4/S12: docs `R-PER-04` e evidências do catálogo (C4-21)

**Objetivo:** fechar o ADR 0047 no papel — `R-PER-01/02/04` no catálogo de regras, as 4 evidências propostas registradas e o §8.4 espelhando o catálogo real (sem código).

### Concluído

- **`SPORTS_SCIENCE`:** §8.4 reescrita para os 7 kinds + intro fartlek `EASY` + trava de iniciante (a linha "Treadmill" saiu: esteira é dica `R-PLAN-08`, não kind); §8.8 com exemplos do catálogo e swapper levando kind/estrutura; §13 com `EV-TID-2021`/`EV-INJURY-2015`/`EV-HIIT-2016`/`EV-HIIT-2024`; §14 com `R-PER-01`/`R-PER-02`/`R-PER-04`.
- **Evidências:** `INJURY-2015` com citação completa verificada (Videbæk et al., Sports Med 2015, doi confirmado, 17,8 vs 7,7/1000 h); TID/HIIT como sínteses honestas da literatura (força B/C, dose LIMITED) — nenhum paper inventado.
- **Código inalterado:** `ExplanationCatalog` cobre só IDs emitidos (C4-52); nenhum rationale emite as 4 novas (precedente `R-RACE-01`).
- **Docs:** ADR 0047 (status + §10) e `DECISIONS.md` (r1.46 + linha do ADR 0047).

### Testes

- Docs apenas; `git diff --check` + `spotlessCheck` verdes; sem código alterado (gates de C4-20 seguem verdes).
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- `R-PER-01/02` faltavam no §14 desde o ADR 0043 (apontado em C4-08); entraram junto com `R-PER-04`.
- ADR 0047 segue com pendências fora desta task: C4-53 (versões) e C4-57 (precedência FC×pace).
- S12 encerrada (C4-18..C4-21).

### Próximo passo

1. S13 / C4-41: golden `G-VOL-02` + copy do treino extra, TDD.
2. Depois S13 / C4-42 (docs `R-PLAN-01 v2`, `R-LVL-03`) e C4-43 (review).

## Sessão 2026-11-17 — Ciclo 4/S12: golden `G-PER-05` + matriz + guarda (C4-20)

**Objetivo:** congelar a semana 5K do catálogo como golden (ADR 0047 §6, FR-403/FR-404): BUILD com qualidade estruturada, PEAK específico e guarda de iniciante sem `QUALITY`.

### Concluído

- **Golden:** `fixtures/golden/per-quality/` (input/expected/README): intermediário, 5K em 34 dias, seg/qua/sex 40 + dom 90 → BUILD bloco 1 de 3, "Ritmo forte" `CONTINUOUS` 40 (qua, `QUALITY_OPPORTUNITY`, estrutura 10+20T+5), "Strides curtos" `EASY` 25 (seg, estrutura `6×20 s`), fácil 40 (sex), "Longão" 45 (dom), 150 min.
- **Testes:** `PlanQualityGoldenTest` (3): golden BUILD com matriz completa da semana (kind/`hasStructure`/estrutura que cabe + títulos proibidos que travam a rotação); PEAK (prova em 14 dias) com "Pace de prova 5K" `RACE_PACE` ≠ BUILD; iniciante com a mesma agenda com 0 `QUALITY` e strides `EASY` com estrutura.
- **Docs:** `fixtures/golden/README.md` + `docs/TESTING.md` (tabela de goldens + lista de testes) com `G-PER-05`.

### Testes

- `:core:domain:test` 1039 verdes (+3); `:core:data:test` 204; `:app:testDebugUnitTest` 941; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:app:koverVerify`, `:core:domain:koverVerify`, `:core:data:koverVerify`, `:app:detekt`, `:core:domain:detekt`, `:core:data:detekt`, `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- TDD RED→GREEN (1 falha: `expected.json` ausente; peak/guarda já passavam e travam o comportamento existente).
- Input espelha `QualityIntegrationTest.plan()` para determinismo (rotação por `weekInPhase` do macro: 34 dias → contínuo, 27 → intervalos, 14 → PEAK).
- O `expected.json` congela títulos proibidos (`Intervalos`/`Fartlek`/`Colinas`/`Pace de prova 5K`/`Corrida mais longa` ausentes) para travar a rotação da semana 1.

### Próximo passo

1. S12 / C4-21: docs `R-PER-04`, `SPORTS_SCIENCE`, evidências (sem código).
2. Depois S13 (C4-41..C4-43: crédito do treino extra, review).

## Sessão 2026-11-17 — Ciclo 4/S12: estrutura no briefing/UI (C4-19)

**Objetivo:** mostrar a estrutura executável no briefing e na UI sem prometer mais tempo do que cabe (ADR 0047 §2.1/§2.8, FR-403/FR-410).

### Concluído

- **Domínio:** `WorkoutStructure.steps()` como fonte única (plano e briefing); strides/intro `EASY` com `structure` ajustada (`withFittedEasyStructure` pós-escala); `DailyPrescription.structure` (KEEP copia/ajusta, DOWNGRADE derruba, `inputsHash` cobre kind + estrutura); `SessionBriefing.structure` + `steps`; `SessionSwapper` leva `qualityKind`/`planDecision`/`structure`.
- **Dados:** `DailyPrescriptionRepository` com round-trip da `structure` via `structureJson` (coluna v18 já existia).
- **UI:** seção "PASSO A PASSO" (`briefing-steps`, `briefing-step-N`) no sheet, com nota "sem tempo extra"; oculta sem estrutura.
- **Testes:** `WorkoutStructureBriefingTest` (2), `EasyStructureTest` (3), `DailyStructureTest` (3), `SessionSwapperTest` (+1), `DailyPrescriptionRepositoryTest` (+1), `TodayBriefingTest` (+2 tela).

### Testes

- `:core:domain:test` 1036 verdes (+9); `:app:testDebugUnitTest` 941 (+2); `:core:data:test` 204 (+1); `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:app:koverVerify`, `:core:domain:koverVerify`, `:core:data:koverVerify`, `:app:detekt`, `:core:domain:detekt`, `:core:data:detekt`, `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração nova; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- `build()` manteve 12 params para o detekt: estrutura entra via `.copy(structure = fitted...)`, sem baseline novo.
- Duração que não comporta warm-up + volta à calma derruba a forma (nulo) em vez de prometer; invariantes `totalMin == duração` no dia e no briefing.
- `inputsHash` agora cobre kind + estrutura do plano; versões antigas geram nova versão na reavaliação (auto-corretivo).

### Próximo passo

1. S12 / C4-20: golden `G-PER-05` + matriz + guarda de iniciante, TDD.
2. Depois S12 / C4-21 (docs `R-PER-04`/`SPORTS_SCIENCE`).

## Sessão 2026-11-17 — Ciclo 4/S12: strides para todos + intro fartlek (C4-18)

**Objetivo:** fechar a política do iniciante da Q-05 no gerador — strides `EASY` para todos os níveis e intro fartlek `EASY` após 4 semanas consistentes, sem qualidade estruturada nova.

### Concluído

- **Gerador:** `stridesDay` para todos os níveis em `BASE`/`BUILD`/`PEAK` (fora de longão, qualidade, micro-dose e recuperação); `introFartlekEligible` (iniciante + 4 semanas ≥80% de conclusão forte) troca "Strides curtos" por "Fácil com surtos", ainda `EASY` e sem `qualityCount`.
- **Testes:** 3 novos no `BeginnerStridesTest` (swap com 4 fortes, mantém com 3, intermediário com strides + qualidade intacta); `non beginners...` removido com justificativa (comportamento intencionalmente trocado).

### Testes

- `:core:domain:test` 1027 verdes (+2 líquidos); `:app:testDebugUnitTest` 939 (+1 valor); `:core:data:test` 203; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:app:koverVerify`, `:core:domain:koverVerify`, `:core:data:koverVerify`, `:app:detekt`, `:core:domain:detekt`, `:core:data:detekt`, `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- Consistência reusa `PROGRESSION_COMPLETION` (0,80); doença sem sinal semanal aparece como sessão perdida.
- Sessão do intro sem `structure` (duração capada em 25 vs 18 min fixos do template — `fittedTo` lançaria; C4-19 fia a exibição).
- `fitToVolume` segue dropando o strides primeiro sob pressão (trade-off pré-existente do iniciante); 13 legados atualizados sem reduzir asserts.
- Replanner mantém `NoChange` nos dois testes; o motivo vira a guarda de volume (ordem pré-existente) porque o futuro com strides é mais leve.

### Próximo passo

1. S12 / C4-19: estrutura no briefing/UI (não promete mais tempo), TDD.
2. Depois S12 / C4-20 (`G-PER-05` + matriz + guarda de iniciante).

## Sessão 2026-11-17 — Ciclo 4/S11.6: docs `R-PER-03` e `R-PRESC-02` emendada (C4-08)

**Objetivo:** fechar o ADR 0044 no papel — `R-PER-03` com texto canônico no `SPORTS_SCIENCE` e o §8.8 reconciliado com as duas camadas (plano agenda, dia confirma).

### Concluído

- **`SPORTS_SCIENCE`:** §8.8 ganha o bullet da oportunidade estrutural e reescreve o "Qualidade só em dia verde" como confirmação do dia via `QualityGate` (com a lista de gates e ACWR não confiável que não veta); §14 ganha `R-PER-03` (texto do PRD §8.1, DANIELS/SEILER, LIMITED) e a `R-PRESC-02` emendada (restauração com inputs novos antes do `DONE`).
- **ADR 0044:** status passa a implementado (C4-01..C4-08, C4-29, C4-50..C4-52; `G-PER-03`).
- **`DECISIONS.md`:** r1.45 + linha do ADR 0044 como implementado.

### Testes

- Docs apenas; `git diff --check` + `spotlessCheck` verdes; sem código alterado.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- A citação do §14 troca ADR 0043 por ADR 0044 (o ADR que define a regra; 0023 segue citado).
- `R-PER-01/02` continuam ausentes do §14 (só no ADR 0043); observação para C4-21, sem escopo novo.
- S11 encerrada (C4-06, C4-30, C4-31, C4-50, C4-51, C4-52, C4-08).

### Próximo passo

1. S12 / C4-18: strides para todos + intro fartlek do iniciante como `EASY`, TDD.
2. Depois S12 / C4-19 (estrutura no briefing/UI) e C4-20 (`G-PER-05`).

## Sessão 2026-11-17 — Ciclo 4/S11.5: catálogo de regras/evidências + teste (C4-52)

**Objetivo:** fechar a FR-412 no catálogo — todo `ruleId`/`evidenceId` emitido pelo motor existe no `ExplanationCatalog` com título e fonte.

### Concluído

- **Domínio:** `R-ACT-01` ("Ritmo constante ou final forte; queda acima de 3% indica fadiga"), `R-ACT-02` ("FC alta com ritmo estável sugere fadiga ou calor"), `R-CAL-01` ("Prova ou teste recente define VDOT e LTHR") e `EV-ABBISS-2008` ("Estratégias de pacing", Abbiss & Laursen) no catálogo, com títulos/fontes do `SPORTS_SCIENCE` §13/§14.
- **Testes:** listas do `ExplanationCatalogTest` estendidas (`R-ACT-01/02`, `R-CAL-01`, `EV-ABBISS-2008`, `EV-FOSTER-2001`) + novo teste comportamental que exercita os emissores reais (insights com 2 laps + drift; calibração Tier A e Tier C) e cobra o catálogo.

### Testes

- `:core:domain:test` 1025 verdes (+1); `:app:testDebugUnitTest` 939; `:core:data:test` 203; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck` (com `spotlessApply` de import order), `:app:koverVerify`, `:core:domain:koverVerify`, `:app:detekt`, `:core:domain:detekt`, `:core:data:detekt`, `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- Varredura de todos os literais `"R-*"`/`"EV-*"` em `core/domain` + `core/data` + `app` (fora o catálogo): 40 regras e 19 evidências; só os 4 acima faltavam. `EV-FOSTER-2001` estava no catálogo mas sem cobertura no teste.
- Extras mantidos com justificativa: `R-READY-01`/`EV-PLEWS-2013`/`EV-BUCHHEIT-2014` são emitidos pela UI (`buildReadinessExplanation`); `R-RACE-01` documenta o ADR 0032.
- `EV-TID-2021`/`EV-INJURY-2015`/`EV-HIIT-2016`/`EV-HIIT-2024` continuam fora de propósito (propostas de ciência sem emissão; C4-21).

### Próximo passo

1. S11 / C4-08: docs `R-PER-03`, `SPORTS_SCIENCE`, `DECISIONS` (sem código).
2. Depois S12 (C4-18..C4-21: strides/intro fartlek, estrutura no briefing, `G-PER-05`, docs).

## Sessão 2026-11-17 — Ciclo 4/S11.4: copy por gate + "Por quê?" + dica (C4-51)

**Objetivo:** fechar a tabela de copy da FR-412 — o card do rebaixamento diz qual gate bloqueou e o "Por quê?" mostra valor + dica de desbloqueio.

### Concluído

- **Domínio:** `QualityBlockReason.cardTitle()` (13 headlines; FR-412 exatos para os 7 da tabela); o rebaixamento de `QUALITY` usa o título do gate (recovery mantém o seu).
- **UI:** `TodayExplanationUi.qualityBlock` (título + detalhe + hint, só com os 3 juntos) + bloco "O QUE ACONTECEU" no sheet.
- **Testes:** copy (2) + títulos do rebaixamento (5) + bloco (2) + tela (1).

### Testes

- `:core:domain:test` 1024 verdes (+7); `:app:testDebugUnitTest` 939 (+3); `:core:data:test` 203; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck` (com `spotlessApply`), `:app:koverVerify`, `:core:domain:koverVerify`, `:app:detekt`, `:core:domain:detekt`, `:core:data:detekt`, `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- LONG/EASY/recomendador intactos (fora do gate de qualidade); nenhum teste legado quebrou.
- Rationale do rebaixamento já continha motivo + dica; o bloco dedicado torna a dica explícita ("Para liberar: ...").

### Próximo passo

1. S11 / C4-52: catálogo de regras/evidências + teste (todos os IDs).
2. Depois S11 / C4-08 (docs `R-PER-03`/ciência) e S12.

## Sessão 2026-11-17 — Ciclo 4/S11.3: export `PlanJson` dos campos de decisão (C4-50)

**Objetivo:** fechar a FR-412 na persistência/export — `qualityKind`/`structure`/`planDecision` da sessão e `qualityBlockReason`/`decisionDetail`/`unlockHint` da prescrição passam a sair no export JSON, com leitura que nunca reconstrói decisão parcial.

### Concluído

- **Export:** `PlanJson.sessionToJson` grava `structure` (objeto), `qualityKind`, `planDecisionCode/Detail`; `sessionsFromJson` lê com descarte de código desconhecido, detalhe sem código e kind em sessão não-`QUALITY`; `DailyPrescriptionEntity.toJson` grava `structure` + 3 campos do gate.
- **Testes:** `PlanJsonTest` (5: round-trip, kind desconhecido, detalhe sem código, kind em EASY, legado sem chaves) + export DB da decisão do plano + dia.

### Testes

- `:core:data:test` 203 verdes (+6); `:core:domain:test` 1017; `:app:testDebugUnitTest` 936; `:core:model` 40.
- `spotlessCheck`, `:core:data:koverVerify`, `:core:data:detekt` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- Semântica espelha C4-45 (desconhecido→nulo, detalhe cai com o código); `replacedSessionsJson` ganha as chaves automaticamente (mesmo `sessionsToJson`).
- Export da prescrição é write-only (sem import de JSON de volta; `toModel` com desconhecido→nulo já coberto em C4-45).
- Flake pré-existente sem relação: `upgrades a stale stored week on opening` 2× na suíte cheia (3ª sessão seguida; `completionMessage` nulo por race de `combine` sob carga) + `TutorialSystemBackTest` 1× cascata; todos verdes isolados e na suíte final limpa.

### Próximo passo

1. S11 / C4-51: copy por gate + "Por quê?" + dica (UI).
2. Depois S11 / C4-52 (catálogo de regras/evidências + teste) e C4-08 (docs `R-PER-03`/ciência).

## Sessão 2026-11-17 — Ciclo 4/S11.2: reavaliação após check-in na UI (C4-31)

**Objetivo:** fechar a FR-406/ADR 0044 §2.5 na superfície — quando o check-in restaura a qualidade planejada antes do DONE, a UI mostra "Atualizado: com o check-in, a qualidade foi liberada" (o domínio já reavaliava desde C4-05).

### Concluído

- **Domínio:** `List<DailyPrescription>.hasRestoredQuality()` puro (última KEEP QUALITY + anterior DOWNGRADE-de-QUALITY→EASY, ordem cronológica) + 7 testes.
- **VM:** `TodayViewModel` injeta `DailyPrescriptionRepository`, deriva `qualityRestored` (com guarda PLANNED; DONE/CLOSED nunca mostram) e expõe em `TodayUiState`; `todayState` intacto (flag via `.copy`); baseline só na assinatura do ctor.
- **Tela:** nota `quality-restored-note` no `NextWorkoutCard` quando restaurado e aberto.
- **Testes:** E2E real (10 corridas FIT → carga confiável; sem check-in = DOWNGRADE sem nota → check-in 4/2/2/2 = KEEP + nota, 2 versões) + wiring falso + 2 de tela.

### Testes

- `:app:testDebugUnitTest` 936 verdes (+4); `:core:domain:test` 1017 (+7); `:core:data:test` 197; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:app:koverVerify`, `:app:detekt`, `:core:domain:detekt`, `:core:data:detekt`, `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- `getVersions` só é lido quando a decisão atual já mantém QUALITY planejada (sem custo no caminho comum).
- Flake rotativo sem relação: `TutorialSystemBackTest` 1× como vítima de cascata (`UncaughtExceptionsBeforeTest`); verde isolado e na reexecução limpa da suíte.

### Próximo passo

1. S11 / C4-50: `QualityBlockReason`/`PlanDecisionReason` + export `PlanJson` (serialização testada).
2. Depois S11 / C4-51 (copy por gate + "Por quê?") e C4-52 (catálogo).

## Sessão 2026-11-17 — Ciclo 4/S11.1: check-in sem default, com pré-preenchimento (C4-30)

**Objetivo:** remover a inversão de incentivo do check-in (ADR 0049 §2.2) — sem 3/3/3/3 default, com labels 1/3/5, salvar desabilitado até completar e pré-preenchimento do último check-in ≤7 dias.

### Concluído

- **ViewModel:** `CheckInForm` com scores `Int?` + `isComplete`; `toCheckIn` exige completude; `save` recusa incompleto; `load` sugere o último check-in ≤7 dias como rascunho (confirmação explícita = salvar).
- **Tela:** `ScoreQuestion` com `midLabel` (Regular/Moderada/Moderado) + estado não respondido; texto "3 é moderado, não normal"; botão salvar desabilitado até as 4 respostas.
- **Testes:** 4 novos no ViewModel (sem default, pré-preenchimento ≤7d, sem pré-preenchimento 8+d, `save` no-op) + 2 na tela (botão desabilitado, labels do meio); `loadedState` completo; `TimeDrivenStateTest` com form completo + pré-preenchimento após virada do dia.

### Testes

- `:app:testDebugUnitTest` 932 verdes (+5 líquidos); `:core:data:test` 197; `:core:domain:test` 1010; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:app:koverVerify`, `:app:detekt`, `:core:domain:detekt`, `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- Teste `starts with neutral answers` removido com justificativa (default 3/3/3/3 removido pelo ADR; substituído por assert mais forte dos 4 nulos).
- Flakes sem relação com a task, todos verdes em reexecução: `MetricsImportViewModelTest` 30 s (flake conhecido), `TodayViewModelPersistTest.upgrades...` 1× (isolado-verde), `TutorialSystemBackTest` 3× como vítima de cascata (`UncaughtExceptionsBeforeTest`); suíte final limpa com `--rerun-tasks`.
- Pré-preenchimento copia o check-in inteiro (inclui doença/calor) como rascunho visível; o usuário confirma ao salvar.

### Próximo passo

1. S11 / C4-31: reavaliação após check-in na UI (EASY→QUALITY antes do DONE, copy "Atualizado").
2. Depois S11 / C4-50 (persistência/decisão) e C4-51/C4-52 (copy/catálogo).

## Sessão 2026-11-17 — Ciclo 4/S11: copy da oportunidade sem contradição (C4-06)

**Objetivo:** resolver o P-12 no plano — a copy de "sem progressão" passa a nomear o bloqueador real em vez de culpar o histórico, sem contradição, com `R-PER-03` citado e IDs catalogados.

### Concluído

- **Domínio:** `progressionBlockedRationale` no `WeeklyPlanGenerator` com prioridade dias → histórico → taper → carga; carga detalha STALE, calibração (`X de 28 dias`), esforço percebido, monotonia, strain, `ACWR em calibração` e `ACWR 1,60 fora da faixa 0,8–1,3`. Linha de progressão só com oportunidade estrutural + `qualityCount > 0`.
- **Regras:** plano com qualidade cita `R-PER-03`; `ExplanationCatalogTest` cobre `R-PER-03/04`, `R-RACE-04`, `R-READY-06` e evidências de taper/deload/longão.
- **Testes:** 4 novos em `WeeklyPlanGeneratorTest` (TDD RED→GREEN) + catálogo estendido.

### Testes

- `:core:domain:test` 1010 verdes (+4); `:core:data:test` 197; `:app:testDebugUnitTest` 927; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck` (com `spotlessApply`), `:core:domain:koverVerify`, `:core:domain:detekt`, `:core:data:detekt`, `:app:detekt` verdes.
- Nenhum dado real; nenhuma migração; nenhuma UI alterada; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- Prefixo "Sem progressão" mantido (testes legados `WeeklyPlanGeneratorTest`/`Cycle1RegressionTest` continuam verdes).
- Detekt `LongParameterList` resolvido derivando o estado de carga do `LoadSnapshot` dentro da função (5 params, sem baseline).
- Copy fina adicional em C4-59; docs de `R-PER-03`/ciência em C4-08.

### Próximo passo

1. S11 / C4-30: check-in sem 3/3/3/3, labels, pré-preencher.
2. Depois S11 / C4-31 (reavaliação após check-in na UI).

## Sessão 2026-11-17 — Ciclo 4/S10.3: docs do rollout de dados/upgrade (C4-49)

**Objetivo:** fechar a Fase 2 no papel — ADR 0048 com status real, arquitetura e modelo de dados reconciliados com o código das C4-44..C4-48.

### Concluído

- **ADR 0048:** status com C4-44..C4-48 implementados + rollout anotado (o que fechou, o que fica para C4-50/C4-53/C4-55).
- **ARCHITECTURE.md:** §6.2 com o esquema real de versões, §6.4 com triggers/abertura, §6.6 nova (Ciclo 4: gate, schema v18, versão do plano, `PlanUpgrade`, triggers), §7 banco v18 + migrações 16→17/17→18, §8 gate de dados.
- **DATA_MODEL.md:** `generatorVersion` no `WeeklyPlan`; `qualityKind`/`planDecisionCode`/`planDecisionDetail` na sessão; 4 colunas na prescrição; triggers completos na revisão (inclui `RACE_COMPLETED`, ausente desde C3-07); §7 banco v18 + migrações.
- **DECISIONS.md:** r1.44 + status do ADR 0048.
- Fase 2 (Fiação) concluída; próxima S11 (UI/copy).

### Testes

- Docs apenas; `spotlessCheck` verde; sem código alterado (gates de C4-48 seguem verdes: 1006/197/927/40).

### Decisões e observações

- `16→17` (proveniência de calibração, ADR 0036) estava ausente nos dois docs — documentada junto.
- `DailyPrescription.structureJson` existe no schema mas o domínio ainda não a carrega (fica `null`); export `PlanJson` é C4-50.

### Próximo passo

1. S11 / C4-06: copy/rationale da oportunidade e rebaixamento (sem contradição, IDs catalogados), TDD.
2. Depois S11 / C4-30 (check-in UI).

## Sessão 2026-11-17 — Ciclo 4/S10.2: upgrade automático na abertura (C4-48)

**Objetivo:** detectar semana defasada ou nascida incompleta e atualizá-la sozinha na abertura — com revisão auditável — sem que a prontidão do dia dispare replanejamento.

### Concluído

- **Domínio:** `ReplanTrigger`/`ReplanCause` ganham `ENGINE_UPGRADE` (versão armazenada ≠ motor) e `DATA_READY` (semana com `R-DATA-01` + dados completos); `ReplanInput` ganha `allowStructuralQualitySlot` (default falso) e `dataNowComplete` (default falso). O slot só abre acoplado ao trigger detectado, nunca no fluxo manual. Prontidão sozinha nunca dispara (teste dedicado).
- **Abertura:** `UpgradeWeekOnOpening` avalia e auto-aplica só os 2 triggers de sistema (`ENGINE_UPGRADE` via `applyUpgrade` com bump de versão, `DATA_READY` via `applyReplan`); o resto continua com o usuário. `TodayViewModel` chama com gate assentado e filtro barato, com banner “Plano atualizado…” via `completionMessage`. `ApplyReplan` aceita `ENGINE_UPGRADE` manual via `applyUpgrade`; `ReplanUi` ganhou copy dos 2 triggers.
- **Testes:** 7 no `PlanReplannerTest`, 6 no `UpgradeWeekOnOpeningTest`, 1 de roteamento no `ApplyReplanTest`, 2 de abertura no `TodayViewModelPersistTest`.

### Testes

- `:core:domain:test` 1006 verdes (+7); `:core:data:test` 197; `:app:testDebugUnitTest` 927 (+9); `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:data:koverVerify`, `:app:koverVerify`, `:core:domain:detekt`, `:core:data:detekt`, `:app:detekt` e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; nenhuma UI nova; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- `ENGINE_UPGRADE` domina `DATA_READY`; causas múltiplas preservadas no rationale.
- `R-DATA-01` também marca o fallback sem disponibilidade — nesse caso a regeneração é idêntica e dá `NoChange` (auto-corretivo, sem escrita).
- Detekt resolvido sem baseline novo (booleanos intermediários + `buildList` inline); só a assinatura do `TodayViewModel` entrou no baseline vigente (dívida pré-existente).
- Passagem de `phase`/`raceWeek` pela produção continua pendente; export `PlanJson` é C4-50.

### Próximo passo

1. S10 / C4-49: docs ADR 0048, ARCHITECTURE, DATA_MODEL (sem código).
2. Depois S11 / C4-06 (copy da oportunidade).

## Sessão 2026-11-17 — Ciclo 4/S10.1: upgrade idempotente do plano (C4-47)

**Objetivo:** dar ao plano vigente um caminho de upgrade idempotente para a nova versão do motor — regenerar só o futuro, preservar história, adicionar no máximo o slot estrutural de qualidade.

### Concluído

- **Domínio:** `PlanUpgrade` puro (`PlanUpgradeResult.Upgraded/Skipped`, `needsUpgrade`, `upgrade`): preserva hoje/passado/`DONE`/`CLOSED`, troca só o futuro `PLANNED`, permite 1 slot (futuro com 0 qualidade → 1), veta volume/long extra/2ª qualidade e valida a semana mesclada (≤2 qualidades, 1 longão, sem adjacência).
- **Golden:** `G-UPGRADE-01` em `fixtures/golden/plan-upgrade/` (v6 com terça `DONE` + sexta fácil → v7 com sexta `QUALITY FARTLEK`, volume 200 intacto) + `PlanUpgradeGoldenTest` (inclui idempotência: 2ª rodada é `Skipped`).
- **Persistência:** `TrainingPlanRepository.applyUpgrade` transacional (revisão `ENGINE_UPGRADE`, `createdOn`/`inputsHash`/fingerprints preservados, agregados recalculados); `Skipped` sem escrita para versão atual, semana passada ou regeneração recusada; conflito de insert aborta e mantém v6.

### Testes

- `:core:domain:test` 999 verdes (+7); `:core:data:test` 197 (+5); `:app:testDebugUnitTest` 918; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:data:koverVerify`, `:app:koverVerify`, `:core:domain:detekt`, `:core:data:detekt`, `:app:detekt` e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; nenhuma UI; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- Sem bump de motor: o upgrade compara qualquer versão armazenada com o alvo, então o golden usa alvo simulado `weekly-plan-v7` com o gerador ainda em v6; o bump real (C4-53) ativa o mecanismo sem código novo.
- Revisão grava trigger `ENGINE_UPGRADE` como string, sem novo enum no `PlanReplanner` — os triggers `DATA_READY`/`ENGINE_UPGRADE` na avaliação são C4-48.
- Detekt `ReturnCount`/`LongParameterList` resolvidos com `when` de retorno único e `preconditions` de 6 params, sem baseline novo.
- A fiação na abertura (quando rodar: versão defasada ou `dataIncomplete`) é C4-48.

### Próximo passo

1. S10 / C4-48: triggers `DATA_READY`/`ENGINE_UPGRADE` + fiação na abertura, TDD.
2. Depois C4-49 (docs ADR 0048, ARCHITECTURE, DATA_MODEL).

## Sessão 2026-11-17 — Ciclo 4/S10: gate de dados antes do plano (C4-44)

**Objetivo:** fechar o P-02 — nenhum plano nasce antes de o sync assentar; se assentar sem dados (ou em 3 s), nasce explícito como incompleto.

### Concluído

- **Gate:** `HealthSyncGate` (`Idle`/`Syncing`/`Ready`/`Failed`) exposto pelo `HealthSyncCoordinator`; todo ramo terminal do resume/manual estabiliza o gate (nome difere do ADR porque `HealthSyncState` já existe; semântica idêntica, ADR anotado).
- **Geração:** `TodayViewModel` só gera a semana com gate `Ready`/`Failed` (timeout de 3 s degrada para `Failed`); sem plano antes disso, com aviso “Sincronizando seus dados…” no Hoje. `Failed` gera com `WeeklyPlanInput.dataIncomplete=true` → nota no rationale + `R-DATA-01`/`EV-IMPELLIZZERI-2020`.
- **Testes:** 7 de gate no coordenador, 4 no ViewModel (sem plano com gate aberto, gera no `Ready`, nota no `Failed`, timeout com relógio virtual) e 1 de `dataIncomplete` no domínio.

### Testes

- `:core:domain:test` 992 verdes (+1); `:core:data:test` 192; `:app:testDebugUnitTest` 918 (+11); `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:data:koverVerify`, `:app:koverVerify`, `:core:domain:detekt`, `:core:data:detekt`, `:app:detekt` e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- O ID do baseline do detekt inclui KDoc dentro dos parênteses: dois KDocs adicionados quebraram supressões pré-existentes (resolvido removendo-os + baseline no formato vigente). Não documentar params inline em função com baseline.
- Hilt/Dagger não resolveu `@Provides StateFlow<HealthSyncGate>` (`MissingBinding` mesmo com factory KSP gerada); pivot para injetar o `HealthSyncCoordinator` concreto. Testes usam coordenador real + fakes.
- `UnconfinedTestDispatcher` virtualiza `delay` sem `runTest`: o teste de timeout avança `dispatcher.scheduler` manualmente.
- `TutorialViewModel` continua fora do gate (fluxo explícito de primeiro uso); reavaliação quando os dados chegam é C4-47/C4-48.

### Próximo passo

1. S10 / C4-47: `PlanUpgrade` idempotente v6→v7 + `G-UPGRADE-01`, TDD.
2. Depois C4-48 (triggers `DATA_READY`/`ENGINE_UPGRADE`).

## Sessão 2026-11-17 — Ciclo 4/S9.1: `generatorVersion` no plano (C4-46)

**Objetivo:** carregar a versão do gerador no `WeeklyPlan` do domínio e fechar o round-trip entidade↔domínio↔`PlanJson`, para o `PlanUpgrade` (C4-47) saber o que regenerar.

### Concluído

- **Domínio:** `WeeklyPlan.engineVersion` (default `WeeklyPlanGenerator.ENGINE_VERSION`, hoje v6); o gerador carimba toda semana gerada.
- **Repositório:** `toModel`/`toEntity`/`toRecord` mapeiam a versão; `saveWeek` escreve a versão do domínio (autoridade do conteúdo — troca o preserve-fallback de C4-45); `StoredWeeklyPlan.generatorVersion` expõe a versão armazenada para comparação.
- **`PlanJson`:** `planMetadataToJson` inclui `generatorVersion` (snapshots de revisão e export passam a registrar o motor).
- **Testes:** plano gerado carimba a versão; round-trip preserva o default v6; metadata do snapshot contém a versão.

### Testes

- `:core:domain:test` 991 verdes (+1); `:core:data:test` 192 (+2); `:app:testDebugUnitTest` 907; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:data:koverVerify`, `:core:domain:detekt`, `:core:data:detekt`, `:app:detekt` e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração nova; nenhuma UI; sem bump de versão (é C4-53).

### Decisões e observações

- Sem `fallbackToDestructiveMigration`; sem mudança de comportamento do gerador além do carimbo.
- O upgrade de versão da semana vigente (v6→v7) é C4-47; o bump do motor é C4-53.

### Próximo passo

1. S10 / C4-44: gate de dados (`HealthSyncState` + gate no `TodayViewModel`), TDD.
2. Depois C4-47 (`PlanUpgrade` idempotente) e C4-48 (triggers).

## Sessão 2026-11-17 — Ciclo 4/S9: schema v18 e round-trip da decisão (C4-45)

**Objetivo:** dar ao banco as colunas da decisão de qualidade (ADR 0048 §2.3), migrar 17→18 sem perda e provar o round-trip entidade↔domínio antes do `PlanUpgrade` (C4-47).

### Concluído

- **Schema:** `VERSION = 18` + `MIGRATION_17_18` (9 `ALTER TABLE` aditivos, sem reescrita): `weekly_plans.generatorVersion` (NOT NULL DEFAULT `'weekly-plan-v6'`), `planned_sessions.(structureJson|qualityKind|planDecisionCode|planDecisionDetail)` e `daily_prescriptions.(structureJson|qualityBlockReason|decisionDetail|unlockHint)`, todos NULL. `qualityKind` não estava na tabela do ADR; a coluna foi adicionada e o ADR atualizado — sem ela o kind seria descartado a cada leitura.
- **Round-trip:** `PlannedSession` ↔ entidade preserva estrutura (codec `WorkoutStructureJson`), kind e decisão; `DailyPrescription` ↔ entidade preserva motivo/detalhe/dica; `saveWeek` preserva `generatorVersion`. Leituras desconhecidas viram `null` (nunca parcial), honrando as invariantes do domínio. `updateSessions` virou read-modify-write com `@Update` (o `@Query` de 12 params estourava o `LongParameterList` do detekt); `updateSessionContent` removido.
- **Testes:** migração 17→18 com seed v17 (plano + sessão `DONE` + prescrição `DOWNGRADE`), defaults e escrita/leitura das colunas; 2 round-trips no plano (incluindo `updateSessions` com estrutura) e 1 na prescrição; 14 testes legados de migração estendidos até 18 sem reduzir asserts. `18.json` gerado e commitado.

### Testes

- `:core:data:test` 190 verdes (+4); `:core:domain:test` 990; `:app:testDebugUnitTest` 907; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:data:koverVerify`, `:core:data:detekt`, `:core:domain:detekt`, `:app:detekt` e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma UI; sem `fallbackToDestructiveMigration`.

### Decisões e observações

- `DailyPrescription.structureJson` existe como coluna mas o domínio ainda não tem o campo: fica `null` até lá, em vez de inventar payload.
- `PlanJson` (export/revisões) ainda não serializa os campos novos; isso é C4-50 (“serialização testada”).
- `generatorVersion` no domínio (`WeeklyPlan.engineVersion`) é C4-46; o bump para v7 é C4-53.

### Próximo passo

1. S9 / C4-46: `generatorVersion` no plano (round-trip com default v6 + `PlanJson` metadata), TDD.
2. Depois C4-44/C4-47 (gate de dados + `PlanUpgrade`).

## Sessão 2026-11-17 — Ciclo 4/S8.2: gate de check-in no recomendador sem plano (C4-29)

**Objetivo:** fechar a inversão do check-in no fallback sem plano — verde objetivo sem subjetivo não pode soar como “tudo certo”; o fácil sem plano passa a pedir o check-in com `R-READY-06`.

### Concluído

- **Recomendador:** `WorkoutRecommender` lê `SUBJECTIVE` ausente (mesma leitura do `QualityGate.subjectiveBlock`): sem check-in, mesmo verde e com carga confiável, o dia fica em “Fácil, sem pressa” com `R-READY-06`/`EV-SAW-2016` e rationale pedindo o check-in. A precedência do rationale segue o gate (check-in antes de sono curto).
- **Sem plano:** `DailyPrescriptionEngine.noPlan` herda o comportamento via delegação (`NO_PLAN` + `R-PRESC-03` + motivo do check-in); com check-in verde e carga elegível, continua fácil sem `R-READY-06` e sem inventar qualidade. `DONE`/`CLOSED` com plano continuam história e nunca passam pelo recomendador (cobertura pré-existente de C4-04).
- **Testes:** 3 novos no `WorkoutRecommenderTest` (sem check-in conservador + `R-READY-06`, com check-in conversável sem a regra, check-in antes de sono curto) e 2 no `DailyPrescriptionEngineTest` (noPlan sem check-in pede check-in; noPlan com check-in nunca inventa qualidade).

### Testes

- `:core:domain:test` 990 verdes (+5); `:core:data:test` 186; `:app:testDebugUnitTest` 907; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:domain:detekt`, `:app:detekt` e `:app:lintDebug` verdes.
- Nenhum dado real; nenhuma migração; nenhuma UI alterada.

### Decisões e observações

- O recomendador nunca prescreve `QUALITY`; o gate aqui é o tom do fácil, não um veto de tipo. A mudança é de copy/confiança dirigida: “Fácil, sem pressa” + “Faça o check-in para confirmar a qualidade de hoje”.
- Verificação explícita pelo componente (`SUBJECTIVE !in components`) em vez do flag, igual ao gate — flag e componente coincidem na prática (`ReadinessCalculator` adiciona o flag só sem check-in), mas o componente é a autoridade do gate.
- `phase`/`raceWeek` da produção e a persistência dos motivos ficam para C4-45..C4-50; a copy de check-in na UI (C4-30/C4-31) continua pendente.

### Próximo passo

1. S9 / C4-45: schema v18 + migração 17→18, TDD.
2. Depois C4-46 (round-trip de `generatorVersion`).

## Sessão 2026-11-17 — Ciclo 4/S8.1: reavaliação antes do DONE (C4-05)

**Objetivo:** permitir que um check-in ou uma atualização de carga, chegando antes de a sessão ser concluída, restaure a qualidade planejada que o dia havia rebaixado — como nova versão da prescrição, sem reescrever o plano nem o histórico.

### Concluído

- **Restauração:** `GetTodayPrescription` reavalia toda sessão `PLANNED` quando o `inputsHash` muda; com o `QualityGate` elegível, o `EASY` rebaixado volta a `QUALITY` em uma versão que supersede a anterior (`supersedesId`), mantendo duração, alvos e o plano intactos.
- **Hash completo:** o `inputsHash` passou a cobrir componentes/faltantes de prontidão, `qualityEligibleByReadiness` e os valores de carga que decidem o gate (estado objetivo, ACWR/confiabilidade, monotonia, strain, cobertura e dias subjetivos). Antes, um check-in com o mesmo score ou uma mudança de monotonia/strain podia devolver a versão rebaixada.
- **Histórico:** `DONE`/`CLOSED` continuam intocados; nenhum gate roda e nenhuma versão é acrescentada, mesmo com check-in verde depois. A versão anterior permanece em `getVersions`.
- **Ainda bloqueado:** um check-in novo que não libera o gate (âmbar) também gera nova versão, mas mantém o fácil e explica o motivo no rationale.
- **Testes:** 6 novos no `GetTodayPrescriptionTest` (sem check-in, restauração por check-in, restauração por carga, check-in ainda bloqueado, `DONE` e `CLOSED`) e 2 no `DailyPrescriptionEngineTest` (hash de prontidão e de carga).

### Testes

- `:core:domain:test` 985 verdes (+2); `:core:data:test` 186; `:app:testDebugUnitTest` 907 (+6); `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:domain:detekt`, `:app:detekt` e `:app:lintDebug` verdes; FIT 93,01% de branches.
- A suíte do app falhou uma vez no flake conhecido `MetricsImportViewModelTest` (timeout de 30 s, arquivo não tocado); passou isolado e na reexecução; `check -x :app:testDebugUnitTest` verde.
- Nenhum dado real; nenhuma migração; nenhuma UI alterada.

### Decisões e observações

- A reavaliação não é aumento: o plano continua sendo a intenção máxima e a qualidade restaurada já estava planejada. `PrescriptionAdjustment.KEEP` descreve a decisão final; a UI de C4-31 pode comparar versões para mostrar “Atualizado: com o check-in, a qualidade foi liberada”.
- O hash inclui os valores derivados do gate, não as séries completas de carga: o fingerprint continua determinístico e barato, mas cobre tudo que pode mudar a decisão.
- `qualityBlockReason`/`decisionDetail`/`unlockHint` continuam sem round-trip (C4-45/C4-50); os testes de reavaliação verificam tipo, rationale, regras e versões.
- A copy/UI da reavaliação tardia (C4-31), o check-in UI (C4-30) e o golden `G-READY-03` (C4-32) continuam pendentes.

### Próximo passo

1. S8 / C4-29: o recomendador sem plano passa a usar `qualityEligibleByReadiness`/`QualityGate`; sem check-in não há qualidade.
2. Depois S9 (C4-45/C4-46): schema v18, JSON e `generatorVersion`.

## Sessão 2026-11-16 — Ciclo 4/S8: gate do dia no diário (C4-04)

**Objetivo:** fazer o `DailyPrescriptionEngine` chamar o `QualityGate` puro para toda oportunidade de qualidade aberta, mantendo ou rebaixando o dia com motivo, detalhe e dica de desbloqueio, sem reescrever histórico.

### Concluído

- **Autoridade do dia:** o diário avalia `QualityGate.evaluate(...)` para a sessão `QUALITY` `PLANNED`; o plano só é mantido quando o gate é elegível, com `R-PER-03`.
- **Motivo auditável:** o rebaixamento carrega `qualityBlockReason`, `decisionDetail` e `unlockHint` no `DailyPrescription`, além da regra/evidência do gate e de `R-PRESC-02`.
- **Prontidão:** o gate ganhou `LOW_READINESS` (âmbar) depois de sono curto; a precedência do ADR 0044 §2.4 foi atualizada. Sem check-in, `SUBJECTIVE_MISSING` rebaixa mesmo com score verde.
- **Histórico:** `DONE`/`CLOSED` não passam pelo gate; a prescrição mantém o plano e o rationale diz que o dia já foi encerrado.
- **Contexto:** `phase`/`raceWeek` entraram no `DailyPrescriptionInput` e no `inputsHash`; taper aceita a micro-dose `STRIDES_ONLY` e race week bloqueia qualidade principal.
- **Catálogo:** `R-PER-03`, `R-READY-06` e `EV-HALSON-2014` entraram no `ExplanationCatalog`.

### Testes

- `:core:domain:test` 983 verdes (+8: `DailyPrescriptionEngineTest` +6, `QualityGateTest` +2); `:core:data:test` 186; `:app:testDebugUnitTest` 901; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:domain:detekt`, `:app:detekt` e `:app:lintDebug` verdes; FIT 93,01% de branches.
- `./gradlew check` falhou uma vez no flake conhecido `MetricsImportViewModelTest` (timeout de 30 s); passou isolado e na reexecução da suíte do app; `check -x :app:testDebugUnitTest` verde.
- Nenhum dado real; nenhuma migração; nenhuma UI alterada (apenas o teste de recovery passou a usar check-in).

### Decisões e observações

- O gate é a autoridade única do dia para qualidade; o diário não repete a precedência em paralelo. O caso âmbar virou `LOW_READINESS` para honrar `qualityEligibleByReadiness`/FR-406 sem confundir com doença ou vermelho.
- A carga subjetiva continua citando `R-LOAD-04` além do motivo do gate; os demais rebaixamentos citam só a regra que falhou.
- `phase`/`raceWeek` ainda não vêm da produção porque o plano não persiste a fase; a fiação será feita com o schema v18/`PlanUpgrade`. Os novos campos também ainda não são persistidos (C4-45/C4-50).
- `R-PER-03`/`R-READY-06` foram catalogados aqui para o teste de catálogo não quebrar; a copy completa e os docs de regra continuam em C4-06/C4-08/C4-52.

### Próximo passo

1. S8 / C4-05: reavaliação com check-in/carga antes do `DONE`; `EASY`→`QUALITY` em nova versão, versão anterior no histórico, `DONE`/`CLOSED` intactos.
2. Depois C4-29 (recomendador sem plano usa `qualityEligibleByReadiness`/gate).

## Sessão 2026-11-16 — Ciclo 4/S7: gates estrutural × do dia (C4-02, C4-07)

**Objetivo:** separar a elegibilidade estrutural da semana do gate do dia, para a primeira oportunidade de qualidade existir mesmo com prontidão/carga de segunda desfavoráveis, e provar o comportamento com golden e propriedades.

### Concluído

- **Gerador estrutural:** `WeeklyPlanGenerator` decide a primeira oportunidade por nível, dias, fase, race week e dia seguro; prontidão, sono, check-in e carga deixam de decidir a existência dela. A segunda continua exigindo `permitsProgression`, semana anterior ≥80%, 4+ dias e ausência de taper/race/recovery.
- **Micro-dose estrutural:** taper/race week mantém a micro-dose `STRIDES_ONLY` mesmo sem check-in/carga, desde que haja dia elegível; recovery e iniciante continuam sem qualidade.
- **Auditoria:** cada sessão de qualidade recebe `PlanDecision` (`QUALITY_OPPORTUNITY` na primeira/micro-dose; `PROGRESSION_COMPLETED` na segunda) e o rationale passa a dizer “qualidade planejada para \<dia\>; o dia confirma”.
- **Golden `G-PER-03`:** 3×40 min, intermediário, duas semanas de carga, sem check-in/carga → 1 oportunidade (fartlek de terça), fácil de sexta 40, “Corrida mais longa” de domingo 40, 120 min e nenhum “Longão”.
- **Propriedades:** `QualityPlanPropertiesTest` cobre ≤2 oportunidades, espaçamento, taper/race só micro-dose, recovery/iniciante zero, estrutura dentro da duração e determinismo.
- **Testes legados migrados:** os testes que esperavam “bloqueio na geração” agora provam “oportunidade estrutural + decisão do dia”, com a justificativa do ADR 0044 §2.1.

### Testes

- `:core:domain:test` 975 verdes (+12: `StructuralQualityTest` 7, `QualityPlanPropertiesTest` 4, `PlanGoldenTest` 1); `:core:data:test` 186; `:app:testDebugUnitTest` 901; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `./gradlew check`, `:core:domain:koverVerify`, `:core:domain:detekt`, `:app:detekt` e `:app:lintDebug` verdes; FIT 93,01% de branches.
- Nenhum dado real; nenhuma migração; nenhuma UI alterada.

### Decisões e observações

- O PRD/ADR 0044 §2.3 usa `days >= 4` para a segunda oportunidade; o texto da task dizia “5+ dias”. Seguimos o PRD/ADR (4) e registramos a divergência.
- `DailyPrescriptionEngine` já reduz por doença/vermelho/âmbar/sono/carga, então o estado intermediário é seguro; o motivo catalogado do `QualityGate` e a reavaliação entram em C4-04/C4-05/C4-29.
- `planDecision`/`structure` continuam sem persistência até C4-45; o round-trip do banco segue devolvendo `null`.
- A copy “Sem progressão até existir histórico de conclusão” ainda não distingue falta de histórico de carga fora da faixa; fica para C4-06/C4-59.

### Próximo passo

1. S8 / C4-04: `DailyPrescriptionEngine` usa `QualityGate`; mantém/rebaixa com motivo, `detail` e `unlockHint`, citando `R-PRESC-02`.
2. Depois C4-05/C4-29 (reavaliação com check-in/carga e gate de prontidão no diário/recomendador).

## Sessão 2026-11-16 — Ciclo 4/S6.3: gerador consome o catálogo (C4-17)

**Objetivo:** fiar a matriz e a rotação da `SessionLibrary` no `WeeklyPlanGenerator`, preencher `qualityKind`/`structure` dentro da duração real e tornar o `PEAK` específico da distância, sem persistência nem UI nova.

### Concluído

- **Posição da fase:** `MacroWeekIntent` e `MesoState` carregam `weekInPhase`/`phaseWeeks`; com prova dentro do horizonte a posição vem da tabela macro; sem prova, `BASE`/`BUILD` alternam em blocos de 4 semanas demonstradas. O gerador não lê relógio.
- **Rotação no gerador:** `qualityRotation` escolhe 1–2 estímulos; a segunda qualidade só entra com kind diferente e o dia ainda decide. `easyTemplates` fornece títulos/descrições dos dias fáceis.
- **Estrutura:** `WorkoutStructure.fittedTo(minutes)` encolhe repetições/blocos contínuos para caber na duração final, cresce `totalMin` quando sobra tempo e mantém a invariante de nunca prometer mais trabalho do que cabe. A estrutura é reajustada depois de volume/taper/deload.
- **Copy:** o rationale da qualidade descreve a estrutura final (aquecimento, repetições, recuperação e volta à calma); o texto de taper/descarga só aparece quando a sessão foi encurtada.
- **PEAK:** `Pace de prova 5K/10K/meia/maratona` com `RACE_PACE`; não é cópia do `BUILD`.
- **Guardas:** `BASE` sem qualidade na primeira metade (fartlek leve na segunda); `TAPER` vira micro-dose de strides com kind/estrutura; `RECOVERY` sem qualidade; iniciante sem `QUALITY`.
- **Catálogo:** `R-PER-04` entrou no `ExplanationCatalog`; a projeção legada `SessionLibrary.templates(...)` foi removida.

### Testes

- `:core:domain:test` 963 verdes (+13 líquidos: `QualityIntegrationTest` 7, `WorkoutStructureTest` +7, `SessionLibraryTest`/`QualityCatalogTest` migrados); `:core:data:test` 186; `:app:testDebugUnitTest` 901; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `./gradlew check`, `:core:domain:koverVerify`, `:core:data:koverVerify`, `:core:domain:detekt`, `:core:data:detekt`, `:app:detekt` e `:app:lintDebug` verdes; FIT 93,01% de branches.
- Na primeira execução da suíte do app, `MetricsImportViewModelTest` estourou o timeout de 30 s (arquivo não tocado); passou isolado e na reexecução.
- Nenhum dado real; nenhuma migração; nenhuma UI alterada.

### Decisões e observações

- A `BASE` da primeira metade não recebe qualidade; o rationale diz explicitamente “primeira metade da base” em vez de culpar a agenda.
- A estrutura é a fonte da copy: o plano não pode descrever um bloco que não cabe na duração final.
- A micro-dose de taper usa o template `STRIDES_ONLY` e preserva `qualityKind`/estrutura; o iniciante continua barrado por `R-PRESC-04`.
- `qualityKind`/`structure` ainda não são persistidos; o round-trip do banco continua devolvendo `null` até o schema v18 (C4-45).

### Próximo passo

1. S7 / C4-02: separar gates estrutural × do dia no gerador; primeira oportunidade sem prontidão/carga e segunda só com progressão.
2. Depois C4-07 (`G-PER-03` + propriedades) e C4-04/C4-05 (gate diário/reavaliação).

## Sessão 2026-11-16 — Ciclo 4/S6.2: rotação determinística do catálogo (C4-16)

**Objetivo:** transformar a matriz da `SessionLibrary` em uma seleção semanal determinística, sem depender do relógio, que não repete o estímulo principal em semanas seguidas e respeita a segunda metade da `BASE`.

### Concluído

- **Rotação:** `SessionLibrary.qualityRotation(phase, level, distance, weekInPhase, maxQualities, phaseWeeks)` seleciona 1–2 templates; `weekInPhase` é 0-based e vem do plano/mesociclo.
- **Kinds distintos:** a segunda qualidade só entra se houver um kind diferente da principal; um catálogo de um só kind devolve apenas a principal.
- **BASE:** o fartlek leve só fica elegível na segunda metade da fase (`weekInPhase * 2 >= phaseWeeks`); sem `phaseWeeks`, a `BASE` fica sem qualidade.
- **Papéis:** a rotação atribui `QUALITY_MAIN`/`QUALITY_SECOND`; a projeção legada `templates(...)` continua intacta até C4-17.

### Testes

- `:core:domain:test` 950 verdes (+14: `QualityRotationTest`); `:core:data:test` 186; `:app:testDebugUnitTest` 901; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:domain:detekt`, `:app:detekt` e `:app:lintDebug` verdes; FIT 93,01% de branches.
- `SessionLibrary`: 100% de linhas e 98,98% de branches.
- Nenhum dado real; nenhuma migração; nenhuma UI alterada.

### Decisões e observações

- A rotação é pura: o mesmo `weekInPhase` e catálogo produzem a mesma seleção; o relógio nunca entra.
- `phaseWeeks` é necessário para saber onde começa a segunda metade da `BASE`; sem ele, a escolha conservadora é não prescrever qualidade na base.
- O gerador ainda não consome a rotação; a fiação, o preenchimento de `qualityKind`/`structure` e o `PEAK` específico são C4-17.

### Próximo passo

1. S6 / C4-17: o gerador consome `qualityTemplates`/`easyTemplates`/`qualityRotation`, preenche `qualityKind`/`structure` e torna o `PEAK` específico.
2. Depois C4-18 (`strides` para todos + intro fartlek do iniciante) e C4-19 (estrutura no briefing).

## Sessão 2026-11-16 — Ciclo 4/S6.1: matriz do catálogo de qualidade (C4-15)

**Objetivo:** substituir o catálogo contínuo-only do intermediário por uma matriz determinística de fase × nível × distância, com `INTRO_FARTLEK` e estrutura executável nos templates de qualidade.

### Concluído

- **Catálogo:** `SessionLibrary.qualityTemplates(phase, level, distance)` expõe a matriz; `easyTemplates(phase, level, includeIntroFartlek)` expõe fácil, strides e intro fartlek. `templates(...)` mantém a projeção main/second do gerador v6 até C4-17.
- **Tipos:** `SessionRole.INTRO_FARTLEK`; `SessionTemplate.structure: WorkoutStructure?`; template de qualidade sem estrutura é rejeitado. Strides de dia fácil e intro fartlek são `EASY`, `qualityKind=null`, com estrutura.
- **Matriz:** iniciante sem qualidade estruturada em `BASE`/`BUILD`/`PEAK`; `TAPER` mantém a micro-dose. Intermediário `BUILD` ganha contínuo, intervalos 5×3, fartlek 8×(1+1) e colinas 6×45 s; avançado ganha mais volume. `BASE` expõe fartlek leve para intermediário/avançado (a segunda metade fica para C4-16). `PEAK` é específico por distância: `RACE_PACE` com alvo `GOAL_5K`/`GOAL_10K`/`GOAL_HALF`/`GOAL_MARATHON`; avançado soma um segundo estímulo (intervalos curtos no 5K; contínuo nos demais).
- **Estruturas:** formas canônicas de 25–45 min para strides, intro fartlek, contínuo, intervalos, fartlek, colinas, 5K, 10K, meia, maratona e intervalos curtos; todas respeitam `plannedSeconds <= totalMin`.

### Testes

- `:core:domain:test` 936 verdes (+17: `QualityCatalogTest`); `:core:data:test` 186; `:app:testDebugUnitTest` 901; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:domain:detekt`, `:app:detekt` e `:app:lintDebug` verdes; FIT 93,01% de branches.
- `SessionLibrary`: 100% de linhas e 98,3% de branches.
- Nenhum dado real; nenhuma migração; nenhuma UI alterada.

### Decisões e observações

- A projeção legada `templates` continua sem qualidade na `BASE` para não mudar o gerador v6 antes de C4-16/17; a matriz já expõe o fartlek leve. A segunda metade da `BASE` será filtrada na rotação.
- As formas de `PEAK` são baseadas em tempo porque `WorkoutBlock` não carrega metros; C4-17 converte a previsão atual em pace real e ajusta repetições/recuperações à duração. O alvo `GOAL_*` é um rótulo de distância, não a meta de tempo.
- O iniciante continua sem `QUALITY` estruturada; a micro-dose de strides do `TAPER` permanece `STRIDES_ONLY` no catálogo, mas o gerador já bloqueia qualidade para `BEGINNER` (`R-PRESC-04`).
- `structure` ainda não é persistida nem usada pelo gerador; a fiação é C4-17 e o schema v18/C4-45.

### Próximo passo

1. S6 / C4-16: rotação determinística por `weekInPhase` e duas qualidades com kinds diferentes; filtrar o fartlek leve da `BASE` para a segunda metade.
2. Depois C4-17: gerador usa `qualityTemplates`/`easyTemplates`, preenche `qualityKind`/`structure` e torna o `PEAK` específico.

## Sessão 2026-11-16 — Ciclo 4/S6: estrutura executável da sessão (C4-14)

**Objetivo:** introduzir o contrato puro que descreve aquecimento, blocos, recuperações e volta à calma, com a invariante de nunca prometer mais trabalho do que cabe na duração da sessão.

### Concluído

- **Domínio:** `WorkoutStructure`, `WorkoutBlock` e `BlockKind` (`WORK`, `RECOVERY`, `STRIDES`, `RACE_PACE`) em `core:domain`. A validação rejeita bloco sem duração, repetição/recovery não positivos, texto em branco, versão inválida e estrutura vazia.
- **Orçamento de tempo:** `plannedSeconds` soma aquecimento + blocos + recuperações + volta à calma; a recuperação é contada depois de **toda** repetição (inclusive a última), o que é conservador. `plannedMinutes` arredonda para cima; a estrutura não pode exceder `totalMin`.
- **Sessão planejada:** `PlannedSession.structure: WorkoutStructure? = null`; linhas legadas e prescrições sem estrutura continuam válidas. A coluna `structureJson` e o round-trip no banco ficam para o schema v18 (C4-45).
- **JSON:** `WorkoutStructureJson` versionado (`version = 1`) em `core:data`; campos opcionais são omitidos; `null`/vazio/`"null"`, JSON malformado, versão futura, `kind` desconhecido ou estrutura que não cabe decodificam como `null`, nunca como estrutura parcial.
- **Higiene:** `ComplexCondition` pré-existente em `SessionExecutionRepository` (C4-40) foi extraído para dois booleanos; `:core:data:detekt` passou a rodar verde sem aumentar o baseline.

### Testes

- `:core:domain:test` 919 verdes (+13: `WorkoutStructureTest`); `:core:data:test` 186 (+11: `WorkoutStructureJsonTest`); `:app:testDebugUnitTest` 901; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:data:koverVerify`, `:core:domain:detekt`, `:core:data:detekt` e `:app:detekt` verdes.
- Nenhum dado real, nenhuma migração e nenhuma UI alterada.

### Decisões e observações

- O codec é do tipo “tudo ou nada”: na dúvida, a estrutura vira `null`. O briefing futuro deve omitir a estrutura em vez de exibir uma sessão inventada.
- A recuperação após a última repetição entra no orçamento; se o gerador quiser usar o tempo restante para a volta à calma, deve reduzir a estrutura ou declarar `totalMin` suficiente.
- `PlannedSession.structure` ainda não é persistido; o gerador só passa a preenchê-lo em C4-17. A fiação de `PlanJson`/coluna acontece em C4-45.
- O fix do detekt foi commitado separado (`fix(data): simplify legacy repair guard for detekt (C4-40)`) para não misturar com a task.

### Próximo passo

1. S6 / C4-15: matriz `QualityKind`/`SessionTemplate` por fase, nível e distância; `SessionRole.INTRO_FARTLEK`; `SessionTemplate.structure`.
2. Depois C4-16 (rotação) e C4-17 (gerador estrutural).

## Sessão 2026-11-16 — Ciclo 4/S5.1: reparo LEGACY do mesmo dia (C4-40)

**Objetivo:** permitir que uma corrida importada no mesmo dia repare uma sessão `DONE` + `LEGACY_UNVERIFIED` sem vínculo, com confirmação explícita, sem promover o histórico migrado.

### Concluído

- **Regra pura:** `SessionCompletionRules.checkLegacyRepair(...)` exige `DONE` + `LEGACY_UNVERIFIED`, sem `activityId`/`executionId`, sessão e corrida no dia atual e confirmação explícita; sessão de outro dia é bloqueada como histórico migrado.
- **Persistência:** `TrainingPlanDao.repairLegacyEvidence` só atualiza a linha legada sem vínculo; `SessionExecutionRepository.repairLegacyWithActivity(...)` cria a execução ausente, troca a evidência para `ACTIVITY`, mantém `DONE`/`completedAt` e fecha o vínculo 1:1 na mesma transação.
- **Caso de uso:** `RepairLegacyCompletion` no `:app` revalida plano, corrida, esporte, data, confirmação e estado; `RepairLegacyCompletionRequest.confirmed` documenta a confirmação.
- **Prompt/UI:** `ImportedRunPromptUi.AlreadyDone` ganhou `repairEvidence` (`MANUAL` ou `LEGACY_UNVERIFIED`); o diálogo mostra a cópia correta, o botão “Usar esta corrida” é a confirmação e o dismiss mantém a corrida livre. `OfferImportedRun` enfileira o legado do mesmo dia.
- **Sem duplicação:** o segundo reparo é rejeitado; a atividade não pode estar vinculada a outra sessão/prova.

### Testes

- `:core:domain:test` 906 verdes (+7); `:core:data:test` 175 (+4); `:app:testDebugUnitTest` 901 (+11); `:core:model` 40.
- Novos: `SessionCompletionRulesTest` (7 casos de reparo), `SessionExecutionRepositoryTest` (+4), `RepairLegacyCompletionTest` (7), `ImportedRunPromptViewModelTest` (+2), `ImportedRunPromptDialogTest` (+1) e `OfferImportedRunTest` (+1).
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:domain:detekt`, `:app:detekt`, `:app:lintDebug`; FIT 93,01% de branches.
- Na primeira execução completa, `MetricsImportViewModelTest` estourou o timeout de 30 s (arquivo não tocado); passou isolado e na reexecução da suíte.

### Decisões e observações

- O reparo é só para o dia atual; o histórico migrado continua `LEGACY_UNVERIFIED` e somente leitura.
- Um `LEGACY` com atividade na lixeira mantém o `activityId` e não é reparável; restaurar a atividade devolve `ACTIVITY`.
- A tela Hoje ainda só oferece “Corrigir registro” para `MANUAL`; o caminho do legado é o prompt de import (ADR 0050 §7).
- O baseline do detekt foi atualizado para o `LongParameterList` pré-existente do `ImportedRunPromptViewModel` (mais um repositório); nenhum schema/migração foi alterado.

### Próximo passo

1. S6 / C4-14: `WorkoutStructure`/`WorkoutBlock` + JSON, TDD.
2. Depois C4-15..C4-17 (catálogo/rotação/gerador).

## Sessão 2026-11-16 — Ciclo 4/S5: volume real na progressão, mesociclo e graduação (C4-39)

**Objetivo:** fazer `VolumeProgression`, `MesoCycle` e `LevelGraduationEngine` consumirem a projeção de execução real, mantendo a adesão presa ao plano e o longão preso ao tempo real.

### Concluído

- **Progressão:** `VolumeProgression.decide` recebe `List<VolumeReference>`; a base é `max(strongMinutes)` das semanas usáveis (plano criado na segunda, não especial, com sessões treináveis e volume forte real). Aumento de 6% continua exigindo a semana anterior ≥80% de adesão **planejada**, lida do `WeeklyPlan`; treino extra conta volume e não infla adesão.
- **Mesociclo:** `MesoCycle.isLoadWeek` usa `strongSessions >= 1`, `createdOn == weekStart` e semana não especial; uma semana só com treino extra conta como carga e pode disparar descarga, uma semana sem plano não conta.
- **Graduação:** `LevelGraduationInput.strongRuns` e `hasLongRun` usam o `StrongRun.durationMin` real (60/90), planejado ou não; a duração planejada não substitui a corrida real. O hash de inputs inclui as corridas fortes.
- **Fiação:** `WeeklyPlanInput`/`ReplanInput` recebem `volumeReferences`; `TodayViewModel`, `TutorialViewModel`, `ReplanContextBuilder` e `LevelGraduationContextBuilder` montam a projeção com `VolumeReferenceProjection`. Sem projeção (`null`), o domínio mantém um fallback legado derivado do plano para testes/callers antigos; produção sempre passa a projeção.
- **Replanner:** o `inputsHash` inclui as referências reais; o mesociclo canônico usa as mesmas referências do gerador.

### Testes

- `:core:domain:test` 899 verdes (+12), `:app:testDebugUnitTest` 890, `:core:data:test` 171, `:core:model` 40.
- Novos: `VolumeProgressionTest` com base real, treino extra sem inflar adesão, semana sem plano/especial e volume forte zero; `MesoCycleTest` com treino extra como carga e descarga após 3 semanas; `LevelGraduationEngineTest` com longão não planejado e duração planejada que não conta.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:domain:detekt`, `:app:detekt`; FIT 93,01% de branches.
- `./gradlew check` abortou em `:app:lintAnalyzeDebugUnitTest` com falha interna do lint ao analisar `NavigationTest.kt` (resolvedor FIR; arquivo não tocado nesta task); `check -x :app:lintAnalyzeDebugUnitTest` passou e os gates de teste/módulo acima também.
- `TodayViewModelPersistTest` passa a semear corridas reais para a base de volume e a descarga; `LevelGraduationViewModelTest` semeia o longão real de 65 min; `EvaluateReplanTest` verifica a projeção no contexto.

### Decisões e observações

- `VolumeReference.strongSessions` conta todas as corridas fortes; por isso a adesão não pode usar esse numerador. O código usa `strongCompletionRatio` do plano, como o ADR 0050 §2.2 revisado.
- O fallback legado (`VolumeReferenceBuilder.fromPlans`) só existe para chamadas sem projeção (`null`); uma lista vazia significa “sem referência real” e não cai no fallback.
- A ordem de `TodayViewModel`: a projeção é montada no momento da geração do plano, com as atividades já sem lixeira.
- `G-VOL-02`, reparo `LEGACY`, copy “treino extra contou” e `R-PLAN-01 v2`/`R-LVL-03` completos ficam em C4-40..C4-43.

### Próximo passo

1. C4-40: reparo `LEGACY_UNVERIFIED` do mesmo dia, com confirmação explícita.
2. Depois C4-41..C4-43: golden `G-VOL-02`, docs e review planejada/mantida/rebaixada.

## Sessão 2026-11-16 — Ciclo 4/S5: projeção de volume real (C4-38)

**Objetivo:** dar ao motor de volume uma projeção determinística do que o atleta realmente correu, separando volume forte de adesão ao plano, sem UI nem migração.

### Concluído

- **Domínio:** `StrongRun` e `VolumeReference` puros; `VolumeReferenceBuilder` agrega `strongMinutes`/`strongSessions` das corridas fortes da semana, preenche `plannedMinutes`, `plannedSessions`, `createdOn` e `specialWeek`, e ignora corridas fora da semana.
- **Borda:** `VolumeReferenceProjection` no `:app` converte atividades RUNNING/TREADMILL importadas em `StrongRun`, marca o `plannedSessionId` quando a atividade está ligada a uma sessão, exclui `MANUAL`/curta e devolve uma referência por semana planejada em ordem determinística.
- **Sem dupla contagem:** a atividade vinculada entra uma vez, pelo tempo real; o tempo planejado da sessão não é somado.
- **Regras compartilhadas:** `SPECIAL_WEEK_RULE_IDS` unifica a lista de deload/taper/prova/recuperação usada por `VolumeProgression` e `MesoCycle`.
- **Testes:** 14 novos em `VolumeReferenceTest` e 8 em `VolumeReferenceProjectionTest`; ordem, semana especial, semana sem plano, manual/curta e vínculo cobertos.

### Testes

- `:core:domain:test` 887 verdes (+14); `:app:testDebugUnitTest` 890 (+8); `:core:data:test` 171; `:core:model` 40.
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:core:domain:detekt` e `:app:detekt` verdes; FIT 93,01% de branches.
- `VolumeReference.kt`: 100% de linhas e 97,2% de branches; nenhum dado real no diff.

### Decisões e observações

- `StrongRun` só aceita fonte importada; `ActivitySource.MANUAL` nunca é volume forte.
- `executedMinutes` e `strongMinutes` são hoje o mesmo número (ADR 0050 §2.1); a distinção fica no modelo.
- A projeção recebe as atividades já sem lixeira; atividade deletada continua fora na origem. Uma corrida < 60 s não conta.
- O builder não decide se a semana é referência; `VolumeProgression` continuará filtrando `createdOn == weekStart`, semana especial e sessões treináveis na C4-39.
- `G-VOL-02` tem uma inconsistência numérica (114 + 28 + 33 → 127) a reconciliar antes do golden (C4-41).

### Próximo passo

1. C4-39: `VolumeProgression`/`MesoCycle`/`LevelGraduation` usando `VolumeReference`/`StrongRun`, com adesão separada e longão real.
2. Depois C4-40..C4-43: reparo `LEGACY`, golden `G-VOL-02`, docs e review.

## Sessão 2026-11-16 — Ciclo 4/S4: prontidão sem inversão e sono plausível (C4-28, C4-34..C4-36)

**Objetivo:** eliminar a inversão do check-in (omitir não libera qualidade) e tratar sono implausível como ausente, sem UI de check-in nem migração.

### Concluído

- **Prontidão:** `ReadinessFlag.SUBJECTIVE_MISSING` e `ReadinessResult.qualityEligibleByReadiness` (verde + subjetivo + sem sono curto + sem doença). Sem check-in, o score pode continuar verde com dados parciais, mas a qualidade é inelegível e `NO_QUALITY` não é ligado por omissão.
- **Sono:** `SleepNightValidator` usa a janela local 18:00–12:00, agrupa blocos com gap ≤120 min, soma o sono real sem contar o gap (4h + 4h com 30 min = 8h), usa o maior bloco em noite fragmentada e trata 180–840 min como plausível.
- **Agregador:** noite suspeita vira `sleepDurationMin=null`; `HealthAggregation`, `HealthConnectReadResult` e `HealthSyncResult` carregam `suspectSleepNights`/`fragmentedSleepNights`; o estado do sync e a mensagem do Health Connect explicam sem valor bruto.
- **Readiness/review:** noite suspeita não vira `SleepMetrics` nem liga `SHORT_SLEEP`; 5h30 válido continua curto; o `WeeklyReview` não conta a noite suspeita como medida.
- **Testes:** `ReadinessEligibilityTest` (8), `SleepNightValidatorTest` (12), `SleepPlausibilityTest` (4) e 5 novos no agregador; propagação em `:core:data` e no `:app`.

### Testes

- `:core:domain:test` 873 verdes (+29); `:core:data:test` 171 (+3); `:app:testDebugUnitTest` 882 (+1).
- `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify` e `:core:domain:detekt` verdes; FIT 93,01% de branches.
- Nenhum dado real no diff; fixtures sintéticas.

### Decisões e observações

- O check-in ausente continua permitindo exibir a prontidão; o que muda é a elegibilidade. `DailyPrescriptionEngine`/`WorkoutRecommender` ainda usam o proxy antigo até C4-29.
- O gap de até 2h agrupa blocos, mas não vira sono; uma noite fragmentada com gap maior usa o maior bloco e é marcada como fragmentada.
- `SLEEP_DATA_SUSPECT` não é emitido: a noite suspeita é descartada para `null` e o diagnóstico fica no sync; não há migração de schema.
- Check-in UI (C4-30/C4-31), `G-READY-03` (C4-32), docs de prontidão (C4-33), `G-DATA-02`/docs de sono (C4-37) e a fiação do gate (C4-04/C4-29) continuam pendentes.

### Próximo passo

1. S5/C4-38: `VolumeReference` + builder, projeção determinística a partir do volume real.
2. Depois C4-39: volume/meso/graduação usando a referência real, com adesão separada.

## Sessão 2026-11-16 — Ciclo 4/S3: carga confiável e ACWR 1,5 (C4-22..C4-25)

**Objetivo:** tornar a carga confiável: pré-história como “sem dado”, janela completa de 28 dias, ACWR 1,5 em todos os caminhos e permissões de qualidade/progressão separadas.

### Concluído

- **Pré-história:** `ActivitySourceStatus.firstActivityAt` + `LoadCoverage.daysBeforeHistory`; dias antes do primeiro registro são “sem dado”, nunca descanso. O engine deriva a data do registro mais antigo quando a fonte não informa; `TrainingSignals`/`TodayViewModel` passam a data real.
- **Confiabilidade:** `LoadSnapshot.acwrReliable`, `strainReliable`, `historyDays` e `baselineDays`; a janela exige fonte fresca, 28 dias cobertos, ≥8 dias de carga objetiva e zero dia subjetivo.
- **Limite único:** `LoadSnapshot.ACWR_MAX = 1.5` em `QualityGate`, `DailyPrescriptionEngine`, `WeeklyPlanGenerator` e `WorkoutRecommender`; 1,4 e 1,5 mantêm, 1,6 rebaixa, 0,7 mantém. ACWR não confiável não veta qualidade e não é reportado como “carga subiu rápido”.
- **Permissões:** `permitsQuality` (carga objetiva + monotonia + sem strain spike confiável + sem ACWR confiável >1,5) separado de `permitsProgression` (+ ACWR confiável em 0,8–1,3). `VolumeGates.acwrReliable` e `ACWR_UNRELIABLE` explicam “em calibração”.
- **Testes:** `LoadReliabilityTest` (7) e `LoadGateV3Test` (10), além de limites no diário/gerador/recomendador/volume. O seed de `TodayViewModelPersistTest` passou a cobrir 28 dias para a progressão continuar válida.

### Testes

- `:core:domain:test` 844 verdes (+19 líquidos).
- `:core:data:test` 168; `:app:testDebugUnitTest` 881; `:app:assembleDebug`.
- `spotlessCheck`, `:core:domain:koverVerify` e `:core:domain:detekt` verdes; FIT 93,01% de branches.
- Nenhum dado real no diff.

### Decisões e observações

- `historyDays` é a janela coberta pelo histórico; `baselineDays` são os dias com carga objetiva.
- O `ACWR_UNRELIABLE` separa “sem baseline” de “fora da faixa”, para a copy de C4-26 não contradizer o estado.
- Golden `G-LOAD-02`, copy/UI (“em calibração”), versões de motor (`daily-v6`/`weekly-v7`) e schema v18 ficam para C4-26/C4-27/C4-53.
- Nenhuma migração, nenhuma alteração de UI e nenhum catálogo novo.

### Próximo passo

1. S4/C4-28: `qualityEligibleByReadiness` + `SUBJECTIVE_MISSING` sem check-in.
2. Depois C4-34..C4-36: sono/`SleepNightValidator` na mesma sessão.

## Sessão 2026-11-16 — Ciclo 4/S2: longão de verdade (C4-09..C4-13)

**Objetivo:** fazer o longão ser a sessão mais longa da semana, com piso 45/60, título honesto e `fitToVolume` ancorado no piso, sem UI nem migração.

### Concluído

- **Comparador:** maior disponibilidade → sáb/dom (2) > sexta (1) > demais; empate desempata pelo dia mais tarde. 3×40 cai no domingo.
- **Dimensionamento:** piso 45/60 (30 em deload/taper), alvo de 28% como referência, `longestOther + 5`, disponibilidade e teto 150/180 como limites. 2×40+90 → 45; 3×40 → 40 “Corrida mais longa”; 4×60 → 60; avançado sem espaço → 50 “Corrida mais longa”.
- **Título/decisão:** abaixo do piso, “Corrida mais longa” com `PlanDecision(LONG_DAY_TOO_SHORT)` e dica de agenda; em deload/taper o título é honesto sem dica de agenda.
- **`fitToVolume`:** longão ancorado no piso (nunca cresce, nunca abaixo), demais sessões escalam para o restante; drops apenas fácil (mínimo 1), qualidade/longão intactos; semana mínima declarada no rationale.
- **Replanner:** aceita a correção estrutural de um longão legado até o piso; um T4 de perfil/fuso pode refletir a nova disponibilidade que move/cria o longão, sem aumentar as demais sessões futuras. T1/T2/T3 mantêm a guarda de não compensação.
- **Docs:** `R-PLAN-03 v2` e §8.5/§8.8 no `SPORTS_SCIENCE`; ADR 0045 implementado; tabela 4×60 corrigida para domingo; `DECISIONS` r1.43.

### Testes

- `:core:domain:test` 825 verdes (816 + 9 novos de `LongRunSizingTest`).
- Testes legados atualizados com justificativa: 30→45 no iniciante; 51→47; 47→45; deload 73→84; volume 128→126; 171→167; 126→115; 75→90; 90→100; replanner 30/34→45; app 128→126.
- `:core:data:test`, `:app:testDebugUnitTest`, `:app:assembleDebug`, `spotlessCheck`, `:core:domain:koverVerify` e `:core:domain:detekt` verdes.

### Decisões e observações

- O bump `weekly-plan-v6` → `weekly-plan-v7` fica para C4-53; o JSON/schema de `planDecision` fica para C4-45/C4-46.
- O piso pode deixar o share acima de 30% em semanas pequenas; o rationale diz que o alvo é referência, não teto.
- O replanner não repõe volume: T1/T2/T3 seguem bloqueados; só a estrutura do longão (piso ou nova disponibilidade via T4) pode subir, com as demais sessões futuras iguais ou menores.
- O título “Corrida mais longa” ainda não tem link para Perfil/Disponibilidade na UI (C4-51).
- Nenhum dado real; fixtures sintéticas.

### Próximo passo

1. S3/C4-22: `firstActivityAt` e pré-história como “sem dado”.
2. Depois C4-23..C4-25: confiabilidade de ACWR/strain, 1,5 e permissões separadas.

## Sessão 2026-11-16 — Ciclo 4/S1: oportunidade de qualidade e `QualityGate` puro

**Objetivo:** criar os modelos de oportunidade e o gate de qualidade do dia, puros e testados, sem UI nem fiação.

### Concluído

- **Modelos:** `QualityKind` ganhou `FARTLEK`/`HILLS`/`RACE_PACE`; `QualityOpportunity`, `PlanDecision`/`PlanDecisionReason`, `QualityBlockReason` e `QualityEligibility`; `PlannedSession.qualityKind`/`planDecision` com default `null`; `qualityCount` documentado como oportunidades planejadas.
- **Gate:** `QualityGate.evaluate` com a precedência do ADR 0044 §2.4 (doença/vermelho, iniciante, check-in, sono, recovery/taper/race, carga, monotonia, strain, ACWR 1,5), detalhe com o valor que falhou e `unlockHint`. `phase`/`raceWeek` entram como contexto opcional; a micro-dose de taper não é bloqueada pelo taper em si. Determinístico, sem relógio.
- **Testes:** 42 novos (15 de modelos + 27 do gate), cobrindo todos os reasons, primeiro-que-falha, ACWR 1,4 vs 1,6, confiabilidade, micro-dose e invariantes dos modelos.
- **Sem fiação:** `WeeklyPlanGenerator` e `DailyPrescriptionEngine` intactos; sem UI, schema ou migração.

### Testes

- `:core:domain:test` 816 verdes (774 + 42).
- `:core:data:test` 168; `:app:testDebugUnitTest` 881; `:app:assembleDebug` verde.
- `spotlessCheck`, `:core:domain:koverVerify` e `:core:domain:detekt` verdes; FIT 93,01% de branches.
- `QualityGate` com 97,6% de branches; sem dado real no diff.

### Decisões e observações

- O gate não decide âmbar sozinho: C4-28/C4-29 deve combinar `qualityEligibleByReadiness` (ADR 0049 §2.1).
- `QualityBlockReason.NONE` não entrou no enum: elegível é `reason = null` (ADR 0044), sem duas representações do mesmo estado.
- A confiabilidade de ACWR é provisória até C4-22/C4-23; ACWR não confiável não veta qualidade.
- `R-PER-03`/`R-READY-06` são emitidos, mas catálogo/copy/docs ficam para C4-06/C4-08/C4-33/C4-52.
- Nenhuma mudança de comportamento no gerador ou na prescrição diária.

### Próximo passo

1. S2/C4-09: comparator do long day (empate 3×40 → domingo), com TDD.
2. Depois C4-10..C4-13: piso/share/availability, `fitToVolume`, golden `G-PER-04` e docs.

## Sessão 2026-11-16 — Ciclo 4: PRD, ADRs 0044–0050 e checklist de execução

**Objetivo:** transformar a auditoria do motor em PRD aprovada, ADRs e checklist de execução por sessão, sem alterar código.

### Concluído

- **PRD (`docs/PRD_TREINO_REAL.md` v1.1):** problema P-01..P-13, FR-401..FR-413, algoritmo, schema v18, goldens e 60 tasks; 12/12 decisões aprovadas pelo usuário 0; política do iniciante (strides + intro fartlek `EASY`; intervalado estruturado só após a graduação) e pace dinâmico registrados.
- **ADRs 0044–0050:** oportunidade de qualidade/autoridade do dia, longão, load gate v3/ACWR confiável, catálogo/periodização, prontidão de dados/upgrade/schema v18, prontidão/check-in/sono e volume real/treino extra. Status “Aprovado — implementação pendente”.
- **`DECISIONS.md` r1.42:** índice com os 7 ADRs e nota de revisão.
- **Checklist (`docs/CICLO_4_TREINO_REAL.md`):** estado atual, protocolo de sessão, plano S0–S17, task board C4-01..C4-60, log de sessões, gates, commits, DoD e rollback.
- **Nenhum código de produção alterado; nenhum teste executado; nenhum commit feito nesta sessão.**

### Próximo passo

1. Commitar o S0 (`docs(c4): approve PRD, ADRs 0044-0050 and execution checklist`).
2. Iniciar a S1 no checklist: C4-01 + C4-03 (modelos de oportunidade e `QualityGate` puro), com TDD.

## Sessão 2026-11-16 — Base sincronizada com `origin/dev` e `check` verde

**Objetivo:** atualizar a base local (24 commits atrás), rodar `./gradlew check` e corrigir o que o pull trouxe quebrado.

### Concluído

- **Base:** fast-forward `556914c → ad9aa6c` (ADR 0041/0042/0043 + Story V3); sem conflito, sem commit local pendente.
- **`:app:detekt`:** baseline atualizado para `LongParameterList` do `DataResetCoordinator` (novo `LevelGraduationSuggestionStore`); os dois `SwallowedException` do `LevelGraduationViewModel` viraram `Log.w` com a exceção, mantendo a mensagem amigável.
- **`:core:domain:detekt`:** 7 achados do ADR 0043 estavam fora do baseline e só não apareciam porque o build morria antes no `:app:detekt`. Entraram no baseline e a dívida foi rastreada como REF-01 no `ROADMAP`.
- **Bug de produto (corrigido):** `LevelGraduationViewModel.refresh()` liberava o guarda `evaluating` só no `finally`, depois de `present()` publicar `isLoading = false`. Quem reage a esse sinal e pede `refresh()` de novo (o Perfil ao ficar visível) tinha a chamada descartada em silêncio — o card de graduação podia não aparecer. A ordem foi invertida: solta o guarda, depois publica.
- **Ambiente:** `mise.toml` (`java = "latest"` → 27) e `.mise.toml` (`17.0.2`) conflitavam e o primeiro vencia, quebrando a toolchain 17 do Gradle. Ficou um único arquivo em 17.0.2.

### Testes

- `./gradlew check` verde: app 881, domain 774, `spotlessCheck`, `koverVerify`, lint e detekt (5 módulos).
- `:app:assembleDebug` verde.
- O teste que falhava (`a suppressed suggestion stays hidden only until the next day`) não precisou de timeout maior: subir de 5 s para 30 s não resolveu, o que isolou a causa na ordem do guarda. Com a correção ele fica determinístico.

### Próximo passo

1. Refatorar REF-01 (`WeeklyPlanGenerator`/`MesoCycle`) sem alterar prescrição.
2. Validar o card de graduação com os dados reais do usuário 0 (pendência herdada do Ciclo 2).

## Sessão 2026-11-15 — Encerramento do ADR 0043 + APK debug no aparelho

**Objetivo:** marcar o ADR como implementado, reconciliar o `ROADMAP` e entregar o APK no aparelho do usuário 0.

### Concluído

- **ADR 0043 implementado:** status final; `R-PER-01/02` emitidos e testados; `G-PER-02` verde; sem migração, sem dependência nova.
- **`ROADMAP.md`:** P1-05 com blocos/periodização concluídos; pendências do Ciclo 2 e N-03 agora registram FR-012 concluído (taper × deload segue no backlog).
- **`DECISIONS.md` r1.41.**
- **APK:** `:app:assembleDebug` verde; APK verificado (contém as strings novas) e instalado via `adb install -r` no aparelho (pacote `com.meucoach.app` atualizado, sem desinstalar — dados preservados).

### Testes

- Gates da fatia 6 seguem válidos (nenhum código mudou após eles): domain 774, app 881, `spotlessCheck`, `:core:domain:koverVerify`.

### Próximo passo

1. Validar no aparelho com leitura somente leitura (macro + biblioteca contra o estado real) ou voltar ao backlog (taper × deload, N-05).

## Sessão 2026-11-15 — ADR 0043 fatia 6: EASY pós-prova na mesma semana (TDD)

**Objetivo:** permitir só EASY curto regenerativo após a prova, sem qualidade/longão.

### Concluído

- **Gerador:** dias após a prova (antes excluídos) viram EASY de até 30 min (`POST_RACE_EASY_MAX_MIN`, teto da disponibilidade e cap de recovery intactos); longão e qualidade continuam só antes da prova; dia da prova segue sem sessão; rationale declara "Após a prova: só sessões leves e curtas".
- **Teste legado preservado na intenção:** "corte profundo na semana da prova" agora compara o volume pré-prova (a semana passa a ter carga legítima pós-prova).
- **Testes (`PostRaceEasyTest`, TDD RED→GREEN):** 3 novos — EASY curto após prova no meio da semana, sem longão após, semana inalterada com prova no domingo.
- **Docs:** ADR 0043 fatia 6, `DECISIONS.md` r1.40.

### Testes

- `:core:domain:test` verde (774 testes: 771 + 3 novos, 0 falhas).
- `:app:testDebugUnitTest` verde (881 testes, 0 falhas).
- `spotlessCheck` verde (após `spotlessApply`), `:core:domain:koverVerify` verde.
- Nenhum dado real no diff; schema v17 sem migração; sem dependência nova.

### Próximo passo

1. Encerrar o ADR 0043 (marcar implementado) + validar no aparelho com leitura somente leitura, ou voltar ao backlog (taper × deload, N-05).

## Sessão 2026-11-15 — ADR 0043 fatia 5: strides do iniciante (TDD, decisão do usuário 0)

**Objetivo:** agendar os strides do iniciante sem tocar na guarda `R-PRESC-04`.

### Concluído

- **Gerador:** iniciante em `BASE`/`BUILD`/`PEAK` ganha sessão EASY de até 25 min ("Strides curtos", blurb do template, `R-PER-02`) no dia leve mais curto com teto da disponibilidade intacto; tipo EASY de propósito — sobrevive ao dia e não conta como qualidade. Sem 2+ dias além do longão ou em dia de recuperação, não há strides. Não iniciantes intactos.
- **Testes (`BeginnerStridesTest`, TDD RED→GREEN):** 5 novos — strides em `BASE`/`BUILD`, teto em dia curto, sem espaço sem strides, não iniciantes intactos. 3 testes legados de iniciante atualizados à nova composição (95 base / 73 descarga com piso, Monday 25).
- **Docs:** ADR 0043 fatia 5, `DECISIONS.md` r1.39.

### Testes

- `:core:domain:test` verde (771 testes: 766 + 5 novos, 0 falhas).
- `:app:testDebugUnitTest` verde (881 testes, 0 falhas).
- `spotlessCheck` verde (após `spotlessApply`), `:core:domain:koverVerify` verde.
- Nenhum dado real no diff; schema v17 sem migração; sem dependência nova.

### Próximo passo

1. FR-012 restante: EASY leve pós-prova na semana da prova (aprovado §3.3, pendente de fiação) ou encerrar o ADR 0043 e voltar ao backlog (taper × deload, N-05).

## Sessão 2026-11-15 — ADR 0043 fatia 4: títulos da biblioteca + `R-PER-02` (TDD)

**Objetivo:** fiar os papéis da `SessionLibrary` na montagem das sessões sem mudar proteções de carga.

### Concluído

- **Gerador:** títulos de qualidade/longão/fácil/strides vindos dos templates (fonte única; mesmas strings, sem mudança de comportamento); `R-PER-02` (+`EV-FOSTER-2001` quando há qualidade) citado com preparação ativa; tabela macro ancorada no início da preparação (bloco `BUILD` alcançável em horizonte parcial).
- **Achado revertido (load-bearing):** suprimir qualidade na `BASE` quebrou 45 testes — a elegibilidade continua pelos guardrails; a supressão exige decisão explícita (fatia futura). Rationale sem ramo novo.
- **Testes (`SessionRolesTest`, TDD RED→GREEN):** 2 novos — qualidade com guardrails na `BASE` sem prova (contrato atual explícito), títulos da preparação vindos da biblioteca + `R-PER-02`; `MacroPlanTest` ganhou o teste de continuação da tabela.
- **Docs:** ADR 0043 fatias 1–4 (§3.3 reconciliado), `DECISIONS.md` r1.38.

### Testes

- `:core:domain:test` verde (766 testes: 763 + 3 novos, 0 falhas).
- `:app:testDebugUnitTest` verde (881 testes, 0 falhas).
- `spotlessCheck` verde (após `spotlessApply`), `:core:domain:koverVerify` verde.
- Nenhum dado real no diff; schema v17 sem migração; sem dependência nova.

### Próximo passo

1. Fatia 5 (decisão sua): agendar strides para iniciante na `BASE`/`BUILD`/`PEAK` (interage com a guarda `R-PRESC-04` do dia: strides como `QUALITY` seriam rebaixados; como `EASY` mudam a contagem) — ou suprimir qualidade na `BASE` para todos.

## Sessão 2026-11-15 — ADR 0043 fatia 3: fiação no `WeeklyPlanGenerator` (TDD)

**Objetivo:** consumir a intenção macro na semana com prova (fase + rationale + regra), sem reescrever proteções de carga.

### Decisão de autoridade (achado load-bearing)

- A tabela macro aprovada e o ramo de prova do `MesoCycle` (ADR 0041) discordavam da fase em quase todas as semanas de uma preparação (ex.: 5k a 3 semanas: meso `TAPER`, macro `PEAK`). Usuário 0 decidiu: **macro prevalece com prova dentro do horizonte**; sem prova, o meso segue; descarga continua por streak; recuperação suprema.
- Proteções por dia intactas (taper por data, cutoff, recovery, deload por streak); só fase/rationale/estabilidade mudam.
- Achado 2: `PlanReplanner`/`PlanningFingerprint` **não precisam de mudança** — `race` + `today` já estão no `inputsHash`, então qualquer mudança macro invalida como `STALE`. ADR §3.3 corrigido.

### Concluído

- **`MesoCycle.resolve` (+`phaseOverride`):** com prova no horizonte, fase macro prevalece; descarga suprimida em `PEAK`/`TAPER`; sem prova, comportamento idêntico ao anterior.
- **Gerador:** intenção da semana via `MacroPlanResolver`; rationale `Bloco X de Y` + regressiva (`Falta(m) N semanas`/`É a semana da prova`); `R-PER-01` (+`EV-ISSURIN-2010` sem duplicar) quando a preparação está ativa.
- **Testes (`MacroWiringTest`, TDD RED→GREEN):** 5 novos — autoridade macro sobre histórico, `PEAK` com volume estável e bloco, sem prova sem moldura, além do horizonte no meso (com descarga por streak), semana da prova em taper com moldura. Teste de `PEAK` legado ajustado à nova autoridade (prova a 20d, mesma intenção de estabilidade).
- **Docs:** ADR 0043 fatia 3 (§3.3 reconciliado), `DECISIONS.md` r1.37.

### Testes

- `:core:domain:test` verde (763 testes: 758 + 5 novos, 0 falhas).
- `:app:testDebugUnitTest` verde (881 testes, 0 falhas).
- `spotlessCheck` verde (após `spotlessApply`), `:core:domain:koverVerify` verde.
- Nenhum dado real no diff; schema v17 sem migração; sem dependência nova.

### Próximo passo

1. Fatia 4: papéis da `SessionLibrary` na montagem das sessões (títulos/estrutura por fase/nível, durações pela disponibilidade vigente).

## Sessão 2026-11-15 — ADR 0043 fatia 2: `SessionLibrary` pura (TDD)

**Objetivo:** implementar o catálogo de estruturas de sessão por (fase, nível) no domínio, sem fiação no gerador nem UI.

### Concluído

- **Domínio (`prescription/SessionLibrary.kt` novo):** `templates(phase, level)` — papéis (`EASY_RUN`, `LONG_RUN`, `QUALITY_MAIN/SECOND`, `STRIDES`), natureza do estímulo (`STRIDES_ONLY`, `CONTINUOUS`, `INTERVALS`) e política de duração (`EASY/LONG/QUALITY_SIZED`, `MICRO_DOSE_25`); sem pace e sem minutos inventados (fiação resolve pela disponibilidade). `BEGINNER` só recebe strides como qualidade; `BUILD` dá 2 qualidades a `INTERMEDIATE` (contínuas) e `ADVANCED` (intervaladas); `PEAK` uma específica por nível; `TAPER` só micro-dose; `RECOVERY` só fácil; `BASE` sem qualidade principal.
- **`ExplanationCatalog`:** `R-PER-02` registrado ("Sessões por fase e nível, com trava de iniciante"); teste cobre o novo ID.
- **Testes (`SessionLibraryTest`, TDD RED→GREEN):** 9 novos — trava de iniciante em todas as fases, 2 qualidades no `BUILD`, micro-dose no taper, fácil só no recovery, específica no `PEAK`, base sem qualidade principal, auditabilidade de toda estrutura e determinismo.
- **Docs:** ADR 0043 fatias 1–2, `DECISIONS.md` r1.36.

### Testes

- `:core:domain:test` verde (758 testes: 749 + 9 novos, 0 falhas).
- `:app:testDebugUnitTest` verde (881 testes, 0 falhas).
- `spotlessCheck` verde (após `spotlessApply`), `:core:domain:koverVerify` verde.
- Nenhum dado real no diff; schema v17 sem migração; sem dependência nova.

### Próximo passo

1. Fatia 3: fiação no `WeeklyPlanGenerator` (intenção da semana via `MacroPlanResolver` + estruturas via `SessionLibrary`, rationale `Bloco X de Y`, `macroHash` no fingerprint com `STALE` por sugestão).

## Sessão 2026-11-15 — ADR 0043 fatia 1: `MacroPlanResolver` puro (TDD)

**Objetivo:** implementar só a distribuição de blocos até a prova no domínio, sem fiação no gerador nem UI.

### Concluído

- **Domínio (`prescription/MacroPlan.kt` novo, `macro-plan-v1`):** `resolve(race, today)` — com prova dentro do horizonte devolve intenções da semana atual até a semana da prova (taper de `RacePlan.taperWindowDays`, `PEAK` 1/2 sem, resto BASE/BUILD com teto na BASE; início tardio posiciona pela distância restante); sem prova, além do horizonte ou passada, caminho geral vazio (`isGeneral`, sem `PEAK`/taper, gerador segue pelo ADR 0041). Emite `R-PER-01` + `EV-ISSURIN-2010`/`EV-BOSQUET-2007`/`EV-MUJIKA-2003`, confiança `MEDIUM`, `inputsHash` estável.
- **`ExplanationCatalog`:** `R-PER-01` registrado ("Blocos até a prova por distância; sem data, só plano geral"); `ExplanationCatalogTest` cobre o novo ID.
- **Testes (`MacroPlanTest`, TDD RED→GREEN):** 8 novos — `G-PER-02` (8 semanas sintéticas até 5k → `BASE×3, BUILD×2, PEAK, TAPER×2` com `blockIndex` 1,1,1,2,2,3,4,4), maratona 16 sem com taper de 3, meia 12 sem, início tardio pela distância restante, geral sem prova/além do horizonte/passada, determinismo + hash estável.
- **Docs:** ADR 0043 fatia 1, `DECISIONS.md` r1.35.

### Testes

- `:core:domain:test` verde (749 testes: 741 + 8 novos, 0 falhas).
- `:app:testDebugUnitTest` verde (881 testes, 0 falhas).
- `spotlessCheck` verde (após `spotlessApply` no arquivo novo), `:core:domain:koverVerify` verde (FIT 93,01% branches).
- Nenhum dado real no diff; schema v17 sem migração; sem dependência nova.

### Próximo passo

1. Fatia 2: biblioteca de sessões por (fase, nível) (`R-PER-02`) no domínio, sem fiação.
2. Depois: fiação no `WeeklyPlanGenerator` (intenção da semana + rationale `Bloco X de Y`) com `STALE` via fingerprint.

## Sessão 2026-11-15 — ADR 0043 aprovado pelo usuário 0

**Objetivo:** fechar o 4º ponto (trava de iniciante), sem código.

### Decidido

- Trava de iniciante em 1 qualidade mesmo em `BUILD` **confirmada/mantida** (saída continua sendo a graduação por evidência, ADR 0042). ADR 0043: **aprovado (4 de 4)**, pronto para implementação em fatias.

### Docs

- `docs/adr/0043-periodization-by-level.md`: status aprovado + trava confirmada na matriz de testes.
- `docs/DECISIONS.md` r1.33 → r1.34 (revisão + linha da tabela atualizada).

### Próximo passo

1. Fatia 1 de implementação: macro-planejador puro no domínio (`resolveMacroPlan` + testes + `G-PER-02`), sem fiação no gerador.

## Sessão 2026-11-15 — Revisão do ADR 0043 pelo usuário 0

**Objetivo:** julgar os pontos abertos do ADR proposto, sem código.

### Decidido

- Tabela de blocos por distância (§3.1) **aprovada** como proposta.
- Pós-prova na mesma semana: **EASY curto regenerativo permitido** (sem qualidade/longão); semana seguinte segue recuperação (`R-RACE-04`). ADR §1.2/§3.3/§5 atualizados.
- `R-PER-01/02` como convenção de produto (`LIMITED`, confiança máx. `MEDIUM`) **aprovados**.
- Trava de iniciante em 1 qualidade (§3.2): **recomendação de manter, aguardando confirmação** (ver sugestão no resumo).

### Docs

- `docs/adr/0043-periodization-by-level.md`: status de revisão + EASY leve registrado.
- `docs/DECISIONS.md` r1.32 → r1.33.

### Próximo passo

1. Confirmar a trava de iniciante; após os 4 pontos fechados, implementar em fatias (macro-planejador no domínio → fiação no gerador → testes/golden `G-PER-02`).

## Sessão 2026-11-15 — ADR 0043 proposto (FR-012: periodização por nível e plano de prova)

**Objetivo:** abrir o próximo passo (FR-012) com uma fatia mínima de documentação — propor o ADR sem nenhum código, mantendo o motor intacto.

### Concluído

- **`docs/adr/0043-periodization-by-level.md` (novo, proposto):** macro-planejador puro com tabela de blocos por distância (5k/10k 8 sem, meia 12, maratona 16, taper/recovery reutilizados sem duplicar regra), plano geral sem `PEAK`/taper quando sem data, biblioteca de sessões por (fase, nível) com guarda de iniciante preservada, fiação via `WeeklyPlanGenerator`/`PlanReplanner`/`PlanningFingerprint` com `STALE` por sugestão T4, `R-PER-01/02` propostos (`LIMITED`, confiança máxima `MEDIUM`), matriz de testes com golden `G-PER-02`, D7 registrada como aprovada e atendida pelo evento de prova vigente.
- **`docs/DECISIONS.md` r1.31 → r1.32:** revisão proposta + linha do ADR 0043 na tabela.
- **`docs/ROADMAP.md`:** backlog do FR-012 agora aponta o ADR 0043 proposto (edição de uma linha).

### Testes

- Nenhum código alterado; gates da sessão anterior seguem válidos (`:app:testDebugUnitTest` 881, `:core:domain:test` 741, `spotlessCheck`, `:core:domain:koverVerify`). `spotlessCheck` revalidado abaixo.

### Próximo passo

1. Revisão do usuário 0 no ADR 0043 (tabela de blocos e §3.2 por nível); só implementar após aceite, em fatias (macro-planejador no domínio → fiação no gerador → testes/golden).

## Sessão 2026-11-15 — Encerramento do Ciclo 2 (motor do coach): ROADMAP + validação real somente leitura

**Objetivo:** fechar formalmente o Ciclo 2 (fatia 1–4b) sem mudar regra, threshold ou copy — reconciliar o `ROADMAP.md` e validar o que `LevelGraduationContextBuilder` + `LevelGraduationEngine` produzem com os dados do usuário 0.

### Concluído (Parte A — reconciliação)

- **`ROADMAP.md` v1.55 → v1.56:** nova seção "Ciclo 2 — motor do coach (SPORTS_SCIENCE v1.1 + ADR 0041 + ADR 0042) — concluído em 15/11/2026" com as 5 fatias (gate de carga v2 `R-LOAD-03`; taper com micro-dose + recovery 3/5/10/16d; mesociclo ADR 0041 `weekly-plan-v6`; graduação 4a motor + `R-LVL-01/02` + `G-LVL-01`; graduação 4b card de aceite, 23 testes), gates, docs (`SPORTS_SCIENCE` v1.1→v1.3, ADRs 0041/0042, `DECISIONS` r1.28–r1.31) e a distinção do outro "Ciclo 2 — proposta auditada" (R-01..R-03/G). Edição precisa, sem reescrever o arquivo.

### Concluído (Parte B — validação com dados reais, somente leitura)

- **Acesso:** `fixtures/private/` segue ausente (gitignored, confirmado); com autorização do usuário 0, a validação usou o banco do aparelho via `adb run-as` (build debug), copiado para `/tmp` fora do repo e **apagado após o uso**. Nenhum dado real em arquivos, diffs, logs ou neste resumo — abaixo só veredito, completude e `missing[]`.
- **Método:** espelho fiel do pipeline (`ContextBuilder` + `TrainingSignalSource` + `TrainingLoadEngine` + `ReadinessCalculator` + `LevelGraduationEngine`, mesmas janelas e constantes do código) avaliado fora do repo; nenhuma regra/threshold/copy tocada.
- **Resultado: `Stay`** — `missing = [strong_weeks, long_run, ctl, long_run_90, race, monotony]` (perfil `INTERMEDIATE`, portanto com os 4 critérios do avançado).
- **Completude da entrada:** janela de 6 semanas incompleta (base de planos curta no aparelho — por si só já bloqueia, comportamento conservador esperado); esforços 20–35 min com FC suficientes; calibração Tier B válida; sem doença/lesão 14d; prontidão fora do vermelho; sem prova/TT-30 válido na janela; carga objetiva `INSUFFICIENT` (poucos dias objetivos em 28d, fonte fresca) com CTL/monotonia bloqueados por desenho.
- **Checagem cruzada:** o padrão sintético `G-LVL-01` continua verde na suíte (6 semanas sintéticas → `SuggestUpgrade BEGINNER→INTERMEDIATE`, `R-LVL-01`, `MEDIUM`) — o motor aprova quando a base existe; com a base atual do aparelho, `Stay` é o resultado correto.

### Testes

- `:app:testDebugUnitTest` verde com rerun real (881 testes, 0 falhas).
- `:core:domain:test` verde com rerun real (741 testes, 0 falhas).
- `spotlessCheck` verde, `:core:domain:koverVerify` verde (sem mudança de código — só `docs/ROADMAP.md` no diff; arquivos do story intocados).

### Pendências (achados viram pendência, não fix)

1. Base de planos curta no aparelho reduz a janela de graduação — observar se é efeito de reset/reseed ou retenção; se recorrente, avaliar teste de regressão do `ContextBuilder` com janela parcial (sem mudar regra).
2. Evidências legadas (`LEGACY_UNVERIFIED`) não contam como fortes por desenho (ADR 0024) — vale confirmar com o usuário 0 se há treinos concluídos fora do vínculo que ele esperava ver contar.
3. Carga objetiva `INSUFFICIENT` com fonte fresca — consistência esperada da assimetria D5 (sRPE conserva, nunca licencia), só registrar.

### Próximo passo (sugestão, não implementado)

1. Periodização por nível desbloqueada pelo ADR 0042 (FR-012) — candidata natural.
2. Relação taper × deload (N-03 restante).
3. N-05 (backfill do Health Connect).

## Sessão 2026-11-15 — Ciclo 2 fatia 4b: card de aceite da graduação de nível (ADR 0042 implementado)

**Objetivo:** expor a sugestão do `LevelGraduationEngine` (fatia 4a) no Perfil com aceite explícito estilo T4 — aceitar/recusar/suprimir, persistir `experience` + reavaliar por `EvaluateReplan`, recusa por `profile.id + engineVersion + inputsHash`, sem downgrade automático e sem tocar `DONE`/`CLOSED`/prescrição vigente.

### Concluído

- **Store (`level/LevelGraduationSuggestionStore.kt` novo):** espelha o `ReplanSuggestionStore` — supressão até o fim do dia local; recusa lembrada por `profile.id + engineVersion + inputsHash` (novo hash = nova proposta); `reset()` incluído no `DataResetCoordinator`.
- **Aplicação (`LevelGraduationContextBuilder` + `EvaluateLevelGraduation` novos):** monta o `LevelGraduationInput` do estado persistido — 6 semanas anteriores fechadas (a parcial atual não pune a consistência), esforços com FC do `recentEffortActivities`/`toCalibrationEfforts`, calibração Tier A (`PERFORMANCE` com data; o motor valida 56d) ou Tier B (`TRAINING_ESTIMATE` salva = confirmação explícita), prontidão do `TrainingSignalSource`, doença/lesão 14d dos check-ins, CTL/monotonia em 4 blocos de 7 dias do snapshot (nula bloqueia o avançado) com `objectiveCtl` só sob `LoadDataState.KNOWN` objetivo, última prova `COMPLETED` e TT 30 min válido (Tier B confirmada com referência 25–35 min ≤56d). `LevelGraduationEvaluator` é interface com `@Binds` (`LevelModule`), então o ViewModel é testável sem Hilt.
- **UI (`ui/level/` novo, padrão T4):** `LevelGraduationViewModel` (refresh no resume respeitando supressão/recusa, aceite guarda `profile.id != from` e `to > from` antes de persistir, publica a reavaliação no `ProfilePlanEvaluationStore` sem aplicar sozinho, erro vira mensagem pt-BR); card "Pronto para subir de nível?" com transição `De X para Y`, motivos, nota "o treino de hoje não muda", "Por quê?" com `R-LVL-01/02` + evidências via `ExplanationCatalog` (IDs só no detalhe), aceitar/recusar/suprimir em alvos ≥48 dp, título como heading para o TalkBack, loading/empty/error e dark/light. Fiação no `ProfileScreen` após o bloco do replanejamento.
- **Testes (23 novos, sintéticos):** store (supressão por dia, recusa por perfil/motor/hash, novo hash, reset); ViewModel end-to-end com Room (sugestão `BEGINNER→INTERMEDIATE` com `R-LVL-01`, aceite persiste + reavalia T4 com versão/sessões/prescrição intactas, recusa some e novo hash reexibe, supressão até o dia seguinte, `ADVANCED` sem downgrade, falha com mensagem); card (copy, IDs só no detalhe, ações, 48 dp, heading, light, loading/mensagem/vazio); Perfil (card com aceite, vazio, light).
- **Docs:** ADR 0042 implementado, `DECISIONS.md` r1.31.

### Testes

- `:app:testDebugUnitTest` verde (881 testes: 858 + 23 novos, 0 falhas).
- `:core:domain:test` verde (741 testes, 0 falhas).
- `spotlessCheck` verde, `:core:domain:koverVerify` verde.
- Nenhum dado real no diff; schema v17 sem migração; sem dependência nova.
- Arquivos `StoryStudioSheet.kt`/`StoryStudioContentTest.kt` (e goldens do story) seguem intocados — sujeira pré-existente de outro trabalho, fora desta fatia.

### Próximo passo

1. `ROADMAP.md` se necessário (Ciclo 2: próxima fatia ou encerramento).
2. Validar o card com dados do usuário 0 (6 semanas reais → sugestão aparece só com base completa).


## Sessão 2026-11-15 — Ciclo 2 fatia 4a: graduação de nível no domínio (ADR 0042 parcial)

**Objetivo:** implementar o `LevelGraduationEngine` puro e determinístico (só `core:domain` + testes), sem o card de aceite do app (fatia 4b) — `Stay(reason, missing[])` ou `SuggestUpgrade` com `ruleIds`/`evidenceIds`/confiança máxima `MEDIUM`/`inputsHash`, downgrade nunca automático.

### Concluído

- **Domínio (`prescription/LevelGraduationEngine.kt` novo, `level-graduation-v1`):** `evaluate(LevelGraduationInput)` — perfil, até 6 `recentWeeks`, esforços 20–35 min com FC (mesmos do contador Tier B, 56d), `LevelCalibration` (Tier A ≤56d ou Tier B confirmada), prontidão atual + doença/lesão 14d (check-in, flag ou `CLOSED` por `ILLNESS_OR_INJURY`), CTL estável/crescente 4 sem com carga objetiva, monotonia média 4 sem <2,0, prova/TT ≤56d ou TT 30 min válido. Semana forte = `strongCompletionRatio ≥ 0,80` (só `ACTIVITY`/`GUIDED`; `MANUAL`/`LEGACY` nunca contam); longão só `DONE` forte (`≥60`/`≥90` min); `ADVANCED` sempre `Stay`; sem histórico ou sem calibração, `Stay` com `missing[]` declarado.
- **`ExplanationCatalog`:** `R-LVL-01/02` registradas (títulos curtos); `ExplanationCatalogTest` cobre as duas.
- **Testes (`LevelGraduationEngineTest`, TDD RED→GREEN):** 3/6→`Stay`, `G-LVL-01` (6 semanas sintéticas → `SuggestUpgrade BEGINNER→INTERMEDIATE` com `R-LVL-01`/`EV-SEILER-2010`/`EV-DANIELS-2014`/`EV-FRIEL-2018`), sem calibração→`Stay`, doença recente (data e `CLOSED`)→`Stay`, prontidão `RED`→`Stay`, `MANUAL`/`LEGACY`/esforço sem FC não contam, monotonia/CTL/prova bloqueiam `ADVANCED`, TT 30 min válido libera o critério de prova, determinismo + `inputsHash` estável (inclusive com semanas reordenadas), `ADVANCED` sem downgrade.
- **Docs:** `SPORTS_SCIENCE.md` v1.3 (`R-LVL-01/02` sem o marcador proposto), ADR 0042 parcial-domínio, `DECISIONS.md` r1.30.

### Testes

- `:core:domain:test` verde (741 testes: 726 + 15 novos, 0 falhas).
- `spotlessCheck` verde (após `spotlessApply` nos 2 arquivos novos).
- `:core:domain:koverVerify` verde (gate ≥85% + FIT 93,01% branches).
- `:app:testDebugUnitTest` verde (858 testes, 0 falhas).
- Nenhum dado real no diff; schema v17 sem migração; sem dependência nova.
- Nota: `:core:domain:detekt` segue vermelho por 4 achados **pré-existentes** da tree suja (`WeeklyPlanGenerator` LargeClass/ReturnCount, `MesoCycle` resolve ReturnCount + loop) — verificados sem os arquivos desta fatia (mesmos achados); nenhum achado no `LevelGraduationEngine`.

### Próximo passo

1. Fatia 4b: card de aceite no app (aceitar/recusar/suprimir, persiste `experience` + reavalia por `EvaluateReplan` T4, recusa lembrada por `profile.id + engineVersion + inputsHash`; `DONE`/`CLOSED`/prescrição do dia intactos).
2. `ROADMAP.md` se necessário.

## Sessão 2026-11-15 — Ciclo 2 fatia 3: mesociclo por histórico real (ADR 0041)

**Objetivo:** implementar ADR 0041 sem quebrar determinismo — derivar `MesoPhase {BASE, BUILD, PEAK, TAPER, RECOVERY}` + descarga de `recentWeeks` reais (até 12 semanas), não do contador `weekNumberInBlock` (mantido como fallback 1 release); taper/recuperação prevalecem, semana de prova nunca é descarga, `PEAK` com volume estável.

### Concluído

- **Domínio (`MesoCycle` novo):** `isLoadWeek` (criada na segunda + ≥1 `DONE` forte + sem `R-PLAN-04/05/10/R-RACE-04`); `consecutiveStrongWeeks` (buraco zera a contagem) + `totalStrongWeeks` (preserva fase); `resolve` — sem prova alterna `BASE`/`BUILD` em blocos de 4, com prova `BASE` >8 sem, `BUILD` até taper+21d, `PEAK` até o taper, `TAPER`/`RECOVERY` por janela; `PEAK` nunca é descarga.
- **`WeeklyPlanGenerator` (`weekly-plan-v6`):** descarga = `streak >=3` do histórico (fallback só sem histórico, com aviso); `volumeWeekBlock` com `PEAK` estável (novo `VolumeGrowthBlock.PEAK`); rationale declara `Fase …` + `após N semanas`/`Sem histórico…`; `R-PLAN-04`/`EV-ISSURIN-2010` só sem taper (nunca dois cortes); `weekNumberInBlock` deprecated.
- **`VolumeProgression`/`PlanReplanner`:** `PEAK` bloqueia crescimento (volume estável ≤ base×1,06); `inputsHash` inclui `fase,streak,total + mesoHash` (`PlanningFingerprints.mesoHash`); mudança de fase invalida como STALE via sugestão, nunca auto-aplica.
- **Testes:** `MesoCycleTest` novo (TDD RED→GREEN: 3 cargas → descarga, buraco de 2 semeadas zera, taper/recuperação/prova prevalecem, sem histórico = `BASE`, G-PER-01 com 8 semanas e buraco, `PEAK` estável, determinismo); legados `weekNumberInBlock` atualizados para histórico + 1 teste de fallback; `TodayViewModelPersistTest` com `activityId` único por semana (evita `REPLACE` por índice único) e data fixa.
- **Docs:** `SPORTS_SCIENCE.md` v1.2 (§8.1/§8.3 + `R-PLAN-04 v2` implementado), ADR 0041 implementado, `DECISIONS.md` r1.29.

### Testes

- `:core:domain:test` verde (726 testes).
- `spotlessCheck`, `:core:domain:koverVerify` (FIT 93,01%) verdes.
- `:app:testDebugUnitTest` verde total (858 testes).
- Nenhum dado real no diff; schema v17 sem migração; `daily-prescription-v5`/`weekly-plan-v6`.

### Próximo passo

1. Fatia 4: ADR 0042 (`LevelGraduationEngine` com aceite T4).
2. `ROADMAP.md` se necessário.
3. Validar `PEAK` com 2 qualidades específicas em aparelho (fatia futura, sem mudar regra aqui).

## Sessão 2026-11-15 — Ciclo 2 fatia 2: taper com micro-dose e recovery por severidade

**Objetivo:** implementar `R-PLAN-05/10` v2 e `R-RACE-04` v2 sem quebrar determinismo — taper mantém 1 micro-dose ≤25 min dentro do corte/semana da prova; recovery 5k 3d / 10k 5d / meia 10d / maratona 16d; primeira semana pós-recovery sem progressão.

### Concluído

- **`RecoveryWindow`:** janelas 3/5/10/16, fases 30/45 (meia dias 6–10) e 30/60 (maratona dias 8–16).
- **`WeeklyPlanGenerator`:** `microDoseCandidateDays` + `microDoseDays` (1× `Strides curtos` 25 min, `R-PLAN-05/10/06`); taper limita a 2ª qualidade; `withQualityCopy` preserva o rationale da micro-dose; `volumeWeekBlock` + `isPostRecoveryWeek` (gap 1–7d após semana com `R-RACE-04`) bloqueiam crescimento sem vetar qualidade.
- **Testes:** `TaperRecoveryV2Test` novo (TDD RED→GREEN); `RecoveryWindowTest`, taper, caps por fase, pós-recovery e `RACE_COMPLETED` legados atualizados para a nova severidade.
- **App:** `TodayRecoveryTest` (10k 5d, "dia 1 de 5 · até 06/11").

### Testes

- `:core:domain:test` verde (716 testes).
- `spotlessCheck`, `:core:domain:koverVerify` (FIT 93,01%) verdes.
- `:app:testDebugUnitTest` verde total (47s); `check` total com flake paralelo conhecido, rerun verde.
- Nenhum dado real no diff; schema v17 sem migração; v5 mantida (bump para v6 na conclusão do Ciclo 2).

### Próximo passo

1. `PROGRESS.md` desta fatia (este registro) + `ROADMAP.md` se necessário.
2. Fatia 3: ADR 0041 (mesociclo por `recentWeeks`) — derivar `MesoPhase`/deload do histórico.
3. Fatia 4: ADR 0042 (`LevelGraduationEngine` com aceite T4).

## Sessão 2026-11-15 — Ciclo 2 fatia 1: gate de carga v2 (monotonia/strain como permissão)

**Objetivo:** implementar `R-LOAD-03` v2 sem quebrar determinismo — ACWR alto vira flag soft de redução no dia; permissão de qualidade/progressão passa a exigir carga objetiva + monotonia <2,0 + sem spike de strain.

### Concluído

- **Domínio:** `LoadSnapshot` ganha `strain`, `monotonyOk`, `strainSpike` e `permitsQualityAndProgression`; `TrainingLoadEngine` calcula `strain = soma7d × monotonia`.
- **`WeeklyPlanGenerator`:** `qualityAllowed` usa `permitsQuality`; ACWR alto não veta a 1ª qualidade, só bloqueia a 2ª (`progressed` exige `acwr ≤1,5`); rationale e `R-LOAD-03`/`EV-FOSTER-2001` por monotonia/strain; `VolumeGates` + `MONOTONY_HIGH`/`STRAIN_SPIKE`.
- **`DailyPrescriptionEngine`:** remove `acwrBlocked`; `QUALITY` vira `EASY` quando `!permitsQuality`, ACWR >1,5 ou monotonia/spike; confiança rebaixada sem permissão.
- **Testes:** `LoadGateV2Test` novo (6 casos, TDD); helpers com monotonia saudável; 3 testes legados de ACWR atualizados para a nova semântica.
- **Docs (sessão anterior):** `SPORTS_SCIENCE.md` v1.1 + ADR 0041/0042 propostos, sem código.

### Testes

- `:core:domain:test` 713 testes, 0 falhas.
- `spotlessCheck`, `:core:domain:koverVerify` (FIT 93,01%) verdes.
- `:app:testDebugUnitTest` verde isolado e em rerun total; no `check` paralelo houve 3 falhas `GetTodayPrescription` + 1 timeout `MetricsImportViewModelTest` — mesma assinatura do flake documentado (carga paralela), passam isolados/em rerun.
- Nenhum dado real no diff; schema v17 sem migração; `weekly-plan`/`daily-prescription` seguem v5 (bump para v6 na implementação completa do Ciclo 2).

### Próximo passo

1. Ciclo 2 fatia 2: taper com micro-dose ≤25 min + recovery 3/5/10/16d com retorno verde (`R-PLAN-05/10`, `R-RACE-04`).
2. Depois: ADR 0041 (mesociclo por `recentWeeks`) e ADR 0042 (`LevelGraduationEngine` com aceite T4).

## Correção 2026-11-15 — swap para data de prova cruzando a semana

**Causa raiz (bug real, não flake):** `TodayViewModel.swapSession` buscava
datas de prova só na semana de `firstDate`. No domingo, `tomorrow` cai na
semana seguinte, fora do intervalo — o bloqueio nunca disparava e a troca
para o dia da prova era aplicada. O fix estende a busca às duas semanas
(`minOf`/`maxOf` dos `weekStart` + 6 dias); o swap entre semanas continua
impossível (sessão não encontrada), só o bloqueio de prova passa a valer.
**Evidência:** sem o fix, o teste antigo (domingo real) e o novo teste de
domingo fixo (`2026-11-15`) falham; com o fix, os 12 do arquivo passam, junto
com `SessionSwapperTest`, detekt e spotless. Commit `359bb75` (só 2 arquivos;
ADRs 0041/0042 de outro trabalho na branch não foram tocados).

## Sessão 2026-11-15 — Story V3: MAP-08, a11y/copy, VIS-07, ENC-06, QA-03/VIS-08, MAP-07, ENC-02, MAP-09, DOM-09 fatia 1

**Objetivo:** fechar, sem aparelho, as fatias verificáveis restantes do plano
antes do Sprint 3 — satélite fora do fluxo, acessibilidade/copy do Studio,
refatoração do renderer, progresso multi-snapshot, cobertura worker/goldens,
low-RAM, 60 fps preparado, seam Protomaps e o detector de recordes (domínio).

### Concluído

- **MAP-08 (satélite fora):** `SATELLITE` segue no enum como `@Deprecated`
  (ordinal 1 preservado, decode antigo não quebra), mas saiu do fluxo:
  `OpenFreeMapStyle.customize` normaliza para o dark (URL Esri e layers de
  imagery apagados), atribuição cai no texto OSM, `summaryLine` nomeia "mapa
  escuro" e o view model migra uma receita legada salva para `MEUCOACH_DARK`
  no load. A UI nunca ofereceu o satélite (só Escuro/Claro/Terreno) e o
  `selectStoryMapStyle` já o ignorava — agora há teste para isso e para a
  migração. Nenhuma opção Esri no fluxo padrão.
- **UI-06/UI-07 (a11y + copy):** `SectionLabel` virou heading para o TalkBack,
  linha "Salvar como padrão" com `heightIn(48.dp)` e botão fechar em 48 dp
  (media 40 dp antes); chips expõem `selected`, toggle expõe on/off, prévia
  tem content description e extras indisponíveis seguem com motivo (sem cor
  como único sinal). Copy: "é baixado na primeira vez" no aviso do Terreno;
  restante do card/Studio revisado sem mudança. Testes novos de headings,
  estado selecionado/on e alvos ≥48 dp.
- **VIS-07 (renderer em `render/`):** `StoryFrameRenderer` (1024 linhas) virou
  orquestrador (149) + `StoryDrawScope`, `StoryHeaderRenderer`,
  `StoryCardRenderer`, `StoryFinalRenderer`, `StoryRouteRenderer`,
  `StoryRoutePainter`, `StoryRouteSource`, `StoryCameraFrame` e
  `StoryBackdropRenderer` — todos <300 linhas, mesma API pública. O ramo
  `blend == 0` replica o overdraw duplo original para pixel-identidade.
  Goldens do story passam sem nenhuma mudança visual (nenhum regravado).
- **ENC-06 (progresso/ETA):** o mapa ocupa 0–10% da barra (plano 0,02,
  follow 0,05, bookends 0,10, sem ETA) e o encode mapeia para 10–100%
  (`0,1 + 0,9×fração`); o mapeamento é linear, então a matemática da ETA não
  muda e o estimate segue estável. Cancelamento propaga
  `CancellationException` (vira CANCELLED, nunca `Failed`); o MP4 parcial
  continua sendo apagado pelo exporter.
- **QA-03/VIS-08:** `StoryExportWorkerTest` novo (8 testes: sem activity,
  paleta inválida, sucesso com URIs, falha definitiva no store, retry,
  desistência após a última tentativa, reset silencioso, cancelamento) e 4
  goldens novos revisados — `story-frame-light` (Essencial claro), card/final
  com 1 extra (2/4 métricas) e card com selo `KM MAIS RÁPIDO`. Matriz de
  presets × 0/1/2 extras × dark/light fechada.
- **MAP-07 (low-RAM):** `MapBackgroundRenderer.lowRam` (default `false`;
  override real lê `ActivityManager.isLowRamDevice`) com clamp de backstop no
  snapshotter; `mapWidth/Height`, bookends e `BookendKey` aceitam `lowRam`
  (1,25× = 1350×2400); o processor pula a abertura (2 keyframes: follow +
  final) e valida o manifesto no budget. View model e coordinator inalterados
  no ctor (baseline do detekt). Teste unitário com fake `lowRam = true`;
  validação em 4 GB continua aparelho.
- **ENC-02 (60 fps preparado):** `recipe.quality` agora comanda o encode
  (frame count, timestamps ns/us, `KEY_FRAME_RATE`, bitrate por perfil via
  helpers `storyFrameTime*` testáveis); a UI segue sem controle de qualidade
  (só "Padrão 1080p30" estático) — exposição só após DEV-04. Testes novos
  de timing (30/60) e dos perfis no domínio.
- **MAP-09 (seam Protomaps):** `StoryTileSource` (interface documentada:
  `name`, `styleUrl`, `customize`) + `OpenFreeMapTileSource` com `@Binds` no
  `StoryModule`; `MapLibreBackgroundRenderer` depende da interface. Fonte
  inalterada; troca futura não toca renderer nem cache.
- **DOM-09 fatia 1 (domínio):** `StoryRecordDetector` puro — ≥3 corridas,
  recorde só com superação estrita, sem dado comparável não há badge, pace
  só a partir de 3 km (espelha os recordes de Tendências). 12 testes. O wiring
  (spec/renderer/badge + golden) fica para a próxima fatia.

### Testes

- 1.770 testes, 1 falha pré-existente e 0 `@Ignore`.
  - `:app`: 857 (inclui +8 worker, +4 goldens, +3 timing/a11y, +2
    satélite/migração, +2 map-progress/cancel, +1 low-RAM, +2 tile-seam);
    `core:domain`: 705 (+12 detector, +1 perfis); `core:data`: 168;
    `core:model`: 40.
- `:app`: 79,38% de linhas (14.000/17.636, gate ≥78%); `core:domain`: 97,21%
  (5.853/6.021, gate ≥85%).
- `assembleDebug`, `spotlessCheck`, `koverVerify`, detekt, lint e
  `:app:verifyRoborazziDebug --tests "*Story*ScreenshotTest*"` verdes.
- `check` vermelho por **1 falha pré-existente, fora deste diff**:
  `TodayViewModelPersistTest.blocks swapping a session into a race date`
  (`expected EASY but was QUALITY`) **reproduz no tree limpo** (`git stash`
  em `e9f43bd` + rerun isolado falha igual). Causa provável: o teste usa
  `LocalDate.now()` e hoje (domingo) o `tomorrow` cai na semana seguinte,
  mudando o caminho do swap — precisa de fatia dedicada (injetar clock), fora
  do escopo story. `MetricsImportViewModelTest` falhou 1× na suíte cheia e
  passou isolado e no rerun (flake de carga já registrado).

### Próximo passo

1. ~~Fatia dedicada: `TodayViewModelPersistTest` com clock injetado~~ —
   resolvido em 15/11/2026: era bug real (busca de prova restrita à semana de
   `firstDate`); fix + teste de domingo fixo, commit `359bb75`.
2. DOM-09 fatia 2 — badges no spec/renderer + golden do encerramento.
3. MAP-10 (fallback sem rede) e ENC-09 (spike GPU, exige aparelho).
4. Aparelho (usuário 0): QA-05/DEV-03/04/05/07, QA-06, ENC-08 (pico real).

## Sessão 2026-11-14 — ENC-05/ENC-08 fatia 1: receita como fonte do estilo e reciclagem

**Objetivo:** primeira fatia verificável de ENC-05/ENC-08 — unificar o estilo
do mapa na receita e reciclar os bitmaps do worker — sem mudar atribuição,
card, `pixelForLatLng`, migração ou dependência.

### Concluído

- **ENC-05 (receita como fonte única):** `StoryExportProcessor` e
  `WorkManagerStoryExportCoordinator` usam `recipe.mapStyle`; a paleta só
  carrega cores. Uma paleta divergente (tema claro/escuro do sistema) não
  ressuscita outro estilo de mapa; variante e manifesto seguem a receita.
- **ENC-08 (reciclagem):** o processor recicla follow/opening/final após o
  encode (os arquivos seguem em cache para o reexport); o view model recicla
  o preview após o staging (o worker relê o JPEG do disco); o exporter
  recicla o frame 1080×1920 (~8 MB) e o avatar. O logo compartilhado nunca é
  reciclado. Estimativa de pico no worker: mapas ~88 MB + frame 8 MB + scratch
  YUV ~20 MB (só no fallback Image) → ~96–116 MB, abaixo do teto de 150 MB;
  a medição no aparelho fica pendente (sem `adb` nesta sessão).
- **Testes novos:** o processor usa o estilo da receita com paleta divergente,
  o processor recicla os 3 bitmaps após o export e o coordinator estagia com
  o estilo da receita.

### Testes

- 1.730 testes, 0 falhas e 0 `@Ignore` (+3 nesta sessão: 2
  `StoryExportProcessorTest`, 1 `StoryExportCoordinatorTest`).
  - `:app`: 831; `core:domain`: 691; `core:data`: 168; `core:model`: 40.
- `:app`: 78,58% de linhas (13.677/17.405, gate ≥78%); `core:domain`: 97,20%
  (5.830/5.998, gate ≥85%).
- `check`, `spotlessCheck`, `koverVerify`, detekt, lint e
  `:app:verifyRoborazziDebug --tests "*Story*ScreenshotTest"` verdes; nenhum
  golden regravado (o renderer não mudou).
- Sem flake nesta sessão: `check` verde de primeira.

### Próximo passo

1. ENC-08 — medir pico de memória e tempo de export no S24 Ultra (30 s).
2. Usuário 0 confirma o reexport com outro estilo (claro/escuro) sem re-download.
3. MAP-07 (low-RAM: 1,25×, 2 keyframes) se o mid-range exigir.

## Sessão 2026-11-14 — MAP-06/ENC-04 fatia 2: manifesto por variante e bookends

**Objetivo:** segunda fatia verificável de MAP-06/ENC-04 — `manifest.json` por
variante e stage dos bookends em JPEG 95 — sem mudar atribuição, card,
`pixelForLatLng`, migração ou dependência.

### Concluído

- **Variante por atividade (MAP-06):** `StoryMapVariant` com `variantHash`
  SHA-256 (estilo + keyframes + resolução + pixels da rota) em
  `cache/stories/<activityId>/<variantHash>/`. Trocar extras/duração não
  invalida o mapa; novo estilo, resolução ou importação cria outra variante.
- **`manifest.json` (MAP-06):** follow + opening/final com arquivo, largura e
  altura, estilo e versão; leitura tolerante (corrompido/versão errada/variante
  trocada retorna `null`, nunca adivinha a rota). O coordinator preserva os
  bookends da mesma variante ao reestagiar o follow.
- **Stage dos bookends (ENC-04):** o worker carrega opening/final do
  `manifest.json` sem novo download (cache hit = 0 renders) e, no miss,
  renderiza e estagia em JPEG 95 + `.route` + manifesto atualizado. O cache da
  variante é mantido para o reexport (LRU/reset reclamam); o staging plano
  legado continua sendo apagado após o export.
- **Testes novos:** `StoryMapVariantTest` (hash determinístico, sensível a
  estilo/resolução/pixels, round-trip do manifesto, corrompido/versão nulos,
  sanitização) + ampliações no `StoryExportCoordinatorTest` (staging na
  variante + manifesto, reexport com outros extras na mesma variante) e no
  `StoryExportProcessorTest` (stage dos bookends em JPEG, reuso sem
  re-render, manifesto corrompido degrada para render).
- **Refatoração:** `BookendKey` (OPENING/FINAL) elimina o `LongParameterList`
  do detekt; `renderBookend` recebe dimensões em vez de lambdas.

### Testes

- 1.727 testes, 0 falhas e 0 `@Ignore` (+10 nesta sessão: 6
  `StoryMapVariantTest`, +1 líquido no `StoryExportCoordinatorTest`, +3 no
  `StoryExportProcessorTest`).
  - `:app`: 828; `core:domain`: 691; `core:data`: 168; `core:model`: 40.
- `:app`: 78,74% de linhas (13.824/17.557, gate ≥78%); `core:domain`: 97,20%
  (5.830/5.998, gate ≥85%).
- `assembleDebug`, `spotlessCheck`, `koverVerify`, detekt, lint e
  `:app:verifyRoborazziDebug --tests "*Story*ScreenshotTest"` verdes; nenhum
  golden regravado (o renderer não mudou).
- Nota de flake (registrada, não ignorada): `MetricsImportViewModelTest`
  estourou o `withTimeout(30_000)` 1× na suíte cheia **com e sem** este diff
  (stash limpo em `58ee6a5` reproduz o mesmo timeout no `--rerun-tasks`); passa
  isolado e passa junto com `story.*`. Nenhum código compartilhado com o story
  (import CSV × cache de mapa). Hipótese mantida: contenção sob carga no
  `check` paralelo. Correção dedicada fora desta fatia.

### Próximo passo

1. ENC-05/ENC-08 — receita completa no worker + memória (pico <150 MB em 30 s).
2. Usuário 0 regenera o story no aparelho e confirma o card final com respiro.
3. MAP-07 (low-RAM: 1,25×, 2 keyframes) se o mid-range exigir.

## Sessão 2026-11-14 — MAP-06/ENC-04 fatia 1: cache em disco e staging JPEG

**Objetivo:** primeira fatia verificável de MAP-06/ENC-04 — style JSON em
disco, staging da prévia em JPEG 95 e LRU — sem mudar atribuição, card,
`pixelForLatLng`, migração ou dependência.

### Concluído

- **Style JSON em disco (MAP-06):** `StoryMapDiskCache` guarda o `liberty`
  customizado em `cache/stories/styles/style-<estilo>-v1.json`; o
  `MapLibreBackgroundRenderer` consulta memória → disco → rede e grava após
  baixar (o fallback raster OSM inline não é persistido). Reexport reaproveita
  o estilo sem novo download.
- **Estágio JPEG 95 (ENC-04):** `StoryMapSnapshotStore.write` grava JPEG 95 em
  vez de PNG 100; o sidecar `.route` segue com os `pixelForLatLng` exatos, e a
  leitura aceita o PNG legado. O coordinator estagia
  `story-map-<activityId>.jpg` (apaga o `.png` legado órfão) — a rota não
  depende dos pixels do bitmap, e sim do sidecar.
- **LRU (MAP-06):** `StoryMapDiskCache.trim` remove os mais antigos até
  `stories/` ficar abaixo de 200 MB, apagando o `.route` junto com o bitmap.
  A limpeza total no reset (`DataResetCoordinator` apaga `cache/stories`)
  continua valendo.
- **Testes novos:** `StoryMapDiskCacheTest` (round-trip do estilo, ausente,
  branco não gravado, LRU por idade, sidecar junto) e ampliações no
  `StoryMapSnapshotStoreTest` (magia JPEG FF D8 + rota exata, PNG legado com
  sidecar válido) e no `StoryExportCoordinatorTest` (`.jpg`).
- **Limites desta fatia:** sem `manifest.json` por variante
  (`<activityId>/<variantHash>/`), sem stage dos bookends e sem medição no
  aparelho — ficam para a próxima fatia (manifesto + keyframes) e ENC-05/08.

### Testes

- 1.717 testes, 0 falhas e 0 `@Ignore` (+6 nesta sessão: 5 `StoryMapDiskCacheTest`,
  +1 líquido no `StoryMapSnapshotStoreTest`).
  - `:app`: 818; `core:domain`: 691; `core:data`: 168; `core:model`: 40.
- `:app`: 78,58% de linhas (13.677/17.405, gate ≥78%); `core:domain`: 97,20%
  (5.830/5.998, gate ≥85%).
- `check`, `spotlessCheck`, `koverVerify`, detekt, lint e
  `:app:verifyRoborazziDebug --tests "*Story*ScreenshotTest"` verdes; nenhum
  golden regravado (o renderer não mudou).
- Nota de flake (registrada, não ignorada): `MetricsImportViewModelTest.reports
  a missing date column` estourou o `withTimeout(30_000)` do `awaitIdle` em 2
  execuções da suíte cheia com este diff, mas passa isolado, passa junto com
  `story.*`, passou na suíte cheia sem o diff e passou no `--rerun-tasks` final
  com o diff. Nenhum código compartilhado com o story (import CSV × cache de
  mapa). Hipótese: contenção sob carga no `check` paralelo. Correção dedicada
  (controle determinístico do dispatcher no `awaitIdle`) fica fora desta fatia.

### Próximo passo

1. MAP-06 fatia 2 — `manifest.json` por variante + stage dos bookends.
2. ENC-05/ENC-08 — receita completa no worker + memória (pico <150 MB em 30 s).
3. Usuário 0 regenera o story no aparelho e confirma o card final com respiro.

## Sessão 2026-11-14 — Smoke no S24 Ultra (escuro + claro) e respiro no card final

**Objetivo:** validar MAP-04/MAP-05 no aparelho (DEV-01) e aplicar o feedback
do usuário 0 sobre o card de encerramento com 5 métricas.

### Smoke no aparelho (SM-S928B)

- **Teste 1 — escuro:** story da corrida de 4,22 km gerado no aparelho; MP4
  1080×1920, 30 fps, H.264 High, BT.709/tv, 16 s, só trilha de vídeo; capa
  9:16 + pôster 4:5 publicados; staging `story-map-*` limpo após o export.
- **Teste 2 — claro:** mesmo fluxo com mapa `MeuCoach Light`; MP4 36,4 MB com
  as mesmas specs; sem crash nos dois.
- **Frames extraídos (abertura/meio/final, dark + light):** rota por zonas
  grudada nas ruas nos 3 pitches; abertura 30° dissolve no follow 42°; final
  35° com card 3+2; labels legíveis nos dois estilos ("Conjunto Nova
  Dimensão", "Rua Coronel Norton Chaves", "Avenida Capitão Mor Gouveia" ...);
  POIs ocultos; atribuição no canto inferior esquerdo.
- **logcat:** `libmaplibre.so` ok; só o aviso benigno conhecido do `libEGL`
  (1× por thread); nenhum `FATAL` do app (o `E fatal: runForegroundReporters`
  no período é do `com.instagram.android`, não do MeuCoach).
- **DEV-01 fechado:** snapshot escuro e claro validados no aparelho.

### Feedback do usuário 0 e correção

- Labels legíveis; sem salto na troca; escuro aprovado. Pedido: o card final
  com 5 métricas estava poluído — dar mais espaço interno, mesmo que o card
  cresça um pouco.
- **Correção (fatia pequena):** `StoryLayout.finalCardTop` (60%) dá +2% de
  altura para cima (zona do mapa, fora da safe area) só no encerramento
  compacto; o fundo continua em 78%. `StoryFrameRenderer.drawFinal` reespaçou
  as linhas (fileira 1 em 88, extras em 140, régua em 70). Km cards intactos.
- **Golden:** só `story-final-two-extras-dark.png` regravado e revisado (card
  mais alto, ar entre as fileiras, base intacta); demais goldens do story
  inalterados.

### Testes

- 1.711 testes, 0 falhas e 0 `@Ignore` (+1 `StoryLayoutTest.finalCardTop`).
- `:app`: 78,58% de linhas (gate ≥78%); `core:domain`: 97,20% (gate ≥85%).
- `check`, `spotlessCheck`, `koverVerify`, detekt verdes;
  `:app:verifyRoborazziDebug --tests "*Story*ScreenshotTest"` verde.
- Nota: `koverVerify` e `verifyRoborazziDebug --tests …` não podem ir no mesmo
  comando — o filtro `--tests` esvazia a cobertura; rodar separado.

### Próximo passo

1. Usuário 0 regenera o story no aparelho e confirma o card final com respiro.
2. **MAP-06/ENC-04** — cache de estilo/snapshots (WebP/JPEG) e manifesto.
3. QA-05 (mid-range 4 GB) e QA-06 (upload Reels/TikTok) quando fizer sentido.

## Sessão 2026-11-14 — Story V3 Sprint B: estilo autoral e 3 keyframes (MAP-04/MAP-05, código)

**Objetivo:** concluir MAP-04 (estilo `MeuCoach Dark`/`Light`) e MAP-05 (3
keyframes de câmera) sem mexer em pôster, capa, share, layout do card ou
posição da atribuição OSM.

### Concluído

- **MAP-04 — estilo autoral:** `OpenFreeMapStyle` remapeia o `liberty` para a
  paleta autoral. Dark: fundo grafite `#101418`, água azul-petróleo
  `#184A5E`/`#1E5A74`, parques `#1E3329`, labels brancas com halo escuro, vias
  principais claras. Light: fundo quente `#F2EFE8`, mesma hierarquia e
  contraste AA do liberty. Ambos ocultam POIs, transporte/rail, aerovias,
  `building-3d` e malha fina (`minor`/`street`/`link`/`service_track`);
  mantêm cidade/bairro, parques, água, avenidas, trilhas (`path`) e labels de
  rua principal. `StoryPalette` só teve o comentário atualizado (o casing
  escuro da rota vale para os dois basemaps); projeção e snapshot intactos.
- **MAP-05 — 3 keyframes:** `StoryMapScript` com `OPENING 30°`/`FOLLOW 42°`/
  `FINAL 35°` (`StoryKeyframe` + `keyframeAt` por segmento: abertura antes do
  primeiro card, final a partir do encerramento). O processor renderiza follow
  (2,25×, staged da prévia) + bookends (1,75×); bookend que falha degrada para
  o follow sem falhar o export. O renderer desenha um snapshot ativo por frame
  (dissolve radial só nos 0,6 s iniciais) e cada keyframe consome seus próprios
  `routePixels`, então a troca nos cards não desloca a rota.
- **Testes novos:** `OpenFreeMapStyleTest` (+4: dark/light, bookends, classic),
  `StoryMapScriptTest` (pitches, tamanhos, `keyframeAt`),
  `StoryExportProcessorTest` (+2: três pitches no exporter, fallback de
  bookend) e `StoryFrameRendererTest` (+2: um snapshot por keyframe, fallback
  sem bookends).

### Testes

- 1.710 testes, 0 falhas e 0 `@Ignore` (+12 nesta sessão).
- `:app`: 78,56% de linhas (gate ≥78%, era 78,44%); `core:domain`: 97,20% de
  linhas (gate ≥85%); parser FIT 93,01%.
- `check`, `spotlessCheck`, `koverVerify`, detekt verdes.
- `:app:verifyRoborazziDebug --tests "*Story*ScreenshotTest"` verde; nenhum
  golden existente regravado (os fakes usam grade sintética; o JSON do estilo
  não afeta os goldens do renderer).
- `detekt` exigiu quebrar `applyDarkPaint` em `paintDarkFill`/`paintDarkLine`/
  `roadColor` e trocar o `companion` dentro do `object` por vals diretas.

### Validação no aparelho

- **Pendente:** S24 Ultra fora do `adb` nesta sessão (`adb devices` vazio), sem
  install/story/logcat. Falta: gerar o story escuro e claro no aparelho,
  conferir labels/POIs nos 1080×1920, alinhamento da rota nos 3 pitches, 3
  snapshots sem crash/estouro e `logcat | grep -iE "maplibre|EGL|FATAL"`.
  Com isso fecha DEV-01 (claro) e o aceite de MAP-05 no aparelho.

### Decisões e observações

- O renderer amostra no máximo 2 bitmaps por frame (1 ativo + dissolve da
  abertura); os 3 snapshots coexistem transitoriamente no export (follow 2,25×
  + bookends 1,75×). O low-RAM com 2 keyframes/1,25× fica para MAP-07.
- Nenhuma migração de Room, nenhum dado real no diff, nenhuma dependência nova
  e nenhuma mudança em pôster, capa, share ou layout.

### Próximo passo

1. **Smoke no S24 Ultra** (DEV-01/MAP-05): story escuro + claro, logcat, 3
   snapshots, memória.
2. **MAP-06/ENC-04** — cache de estilo/snapshots (WebP/JPEG) e manifesto.
3. **Feedback do usuário 0** no aparelho antes de MAP-06/ENC-04.

## Sessão 2026-11-13 — Story V3 Sprint B: MapLibre 13.7.1 e projeção exata

**Objetivo:** concluir MAP-01 (MapLibre 13.7.1 OpenGL), MAP-02 (projeção
`pixelForLatLng`) e MAP-03 (aposentar o port Kotlin do caminho de produção),
sem mexer em pôster, capa, share, layout do card ou posição da atribuição OSM.

### Concluído

- **MAP-01 — MapLibre 13.7.1 OpenGL:** `org.maplibre.gl:android-sdk-opengl`
  substitui `android-sdk:12.3.1` no version catalog. AAR de 15,9 MB, `minSdk 23`,
  `arm64-v8a`/`x86_64` (e `armeabi-v7a`); `libmaplibre.so` arm64 com 11,0 MB.
  O flavor é OpenGL, sem Vulkan obrigatório. `MapLibre.getInstance`,
  `MapSnapshotter`, `CameraPosition`, `Style` e `MapSnapshot.pixelForLatLng`
  mantiveram a API usada pelo app.
- **MAP-02 — `StoryMapSnapshot`:** o `MapBackgroundRenderer` agora recebe a
  rota amostrada e devolve o bitmap + os pixels exatos de
  `MapSnapshot.pixelForLatLng`, com início/fim. O `StoryFrameRenderer` escala
  esses pixels para o frame em vez de reprojetar a geografia. O staging da
  prévia grava PNG + sidecar `.route`; o worker lê os dois e, se o sidecar
  faltar ou estiver corrompido, renderiza um snapshot novo em vez de adivinhar.
  O staging é apagado ao fim do export.
- **MAP-03 — port aposentado:** `StoryMapProjection` não é chamado no caminho
  real do vídeo; permanece como fallback documentado da prévia sem mapa e dos
  testes. `StoryFrameRendererTest` prova que mudar apenas `routePixels` muda o
  frame, e `StoryExportProcessorTest` garante que os pixels nativos do staging
  chegam ao exporter.
- **Câmera:** `StoryMapCameraCalculator.calculateForStory` passou a usar
  `StoryMapFit` internamente; a matriz de projeção em si não mudou, então os
  goldens de story continuaram idênticos.
- **ADR 0015:** addendum novo registra contrato, paridade e smoke; a decisão
  pendente de versão foi atualizada para “13.7.1 aplicado”.

### Testes

- 1.698 testes, 0 falhas e 0 `@Ignore` (+8 desta sessão: 4 do store, 1 do
  renderer e 3 do processor/staging).
- `:app`: 78,443% de linhas (gate ≥78%); `core:domain`: 97,20% (gate ≥85%);
  parser FIT: 93,01%.
- `check`, `spotlessCheck`, `koverVerify`, detekt e lint verdes.
- `:app:verifyRoborazziDebug --tests "*Story*ScreenshotTest"` verde; nenhum
  golden existente regravado. `StoryFrameScreenshotTest` e
  `StoryFrameRendererTest` também verdes.
- `:app:dependencyInsight` confirma `android-sdk-opengl:13.7.1` e dependências
  transitivas (`android-sdk-geojson`, `android-sdk-turf`, gestures) sem
  dependência nova além da troca do MapLibre.

### Validação no aparelho (S24 Ultra, SM-S928B)

- Story escuro gerado a partir da corrida real de 4,22 km; MP4 final:
  1080×1920, 30 fps, H.264, `bt709`/`tv`/`limited`, 39,7 MB. Frame extraído
  mostra labels legíveis, rota alinhada às ruas e atribuição OSM no canto
  inferior esquerdo.
- **Paridade port × SDK medida no aparelho:** 360 pontos, pitch 42° (follow) e
  32° (overview). Diferença máxima de **0,000244 px**; médias de **6,95e-6 px**
  e **3,65e-6 px**. Meta era ≤2 px.
- `logcat` sem crash nativo crítico de MapLibre/EGL; o aviso
  `libEGL: call to OpenGL ES API with no current context` apareceu uma vez por
  thread e não impediu o snapshot.
- Cache `cache/stories` sem `story-map-*.png`/`.route` depois do export.

### Decisões e observações

- O sidecar `.route` evita colocar pixels no `Data` do WorkManager e preserva a
  matriz exata do snapshot da prévia; um sidecar inválido degrada para um novo
  render, nunca para uma rota aproximada.
- `StoryFrameRenderer` ainda usa o port quando não há snapshot (prévia do Story
  Studio e testes). Isso é fallback explícito, não o fluxo do vídeo.
- Nenhuma migração de Room, nenhum dado real no diff e nenhuma mudança em
  pôster, capa, share ou layout.

### Próximo passo

1. **MAP-04** — estilo `MeuCoach Dark`/`Light` autoral e legibilidade dos labels.
2. **MAP-05** — 3 keyframes de câmera (abertura/follow/final) sobre a projeção
   já estável.
3. **DEV-01** — validar o snapshot no estilo claro depois do MAP-04.
4. **Feedback do usuário 0** no S24 Ultra antes de avançar para MAP-06/ENC-04.

## Sessão 2026-11-13 — Story V3 Sprint A: atribuição OSM no canto inferior esquerdo

**Objetivo:** atender o feedback do usuário 0 no S24 Ultra — a atribuição do
OpenStreetMap não estava em um bom lugar acima do card; ele pediu o badge
colado no canto inferior esquerdo, na borda do vídeo, mesmo fora da safe area.

### Concluído

- **Atribuição no canto:** `StoryLayout.attributionLeft` fixa o badge a 12/720
  da largura (18 px em 1080) e `attributionBaseline` a 14/1280 da altura
  (baseline a 21 px do fundo em 1920). O fundo escuro do badge continua para
  leitura sobre o mapa.
- **Decisão de produto:** a atribuição pode ficar sob a UI do Reels/TikTok.
  A regra "nunca abaixo de 78%" deixa de valer para ela; está registrada no
  ADR 0040 e no plano de ação.
- **Card de volta a 62–78%:** a tentativa intermediária de subir o card para
  58–74% foi revertida; o layout original do card foi preservado.
- **Goldens:** todos os frames do story foram regravados e revisados; o badge
  aparece no canto inferior esquerdo no card por km e no encerramento.
- **Aparelho:** novo story gerado no S24 Ultra; frame final extraído do MP4
  confirma o badge na borda inferior esquerda.

### Testes

- `StoryLayoutTest` atualizado para o canto inferior esquerdo e card 62–78%.
- `check`, `spotlessCheck`, `koverVerify`, detekt, lint e
  `:app:verifyRoborazziDebug` verdes; 1.690 testes, 0 falhas.
- `:app` 78,43% de linhas; `core:domain` 97,20%; nenhum dado real no diff.

### Próximo passo

1. **QA-06** — postar o story no Reels/TikTok e confirmar o badge no canto.
2. **Sprint B** — MapLibre 13.7.1, projeção exata, estilo autoral e 3 keyframes.

## Sessão 2026-11-13 — Story V3 Sprint A: pôster 4:5 e compartilhamento

**Objetivo:** fechar VIS-05 e ENC-07 — gerar o pôster 4:5 (1080×1350) e
permitir compartilhar vídeo, capa 9:16 e pôster sem prometer um envio múltiplo
que os apps de destino não aceitam.

### Concluído

- **VIS-05 — `StoryPosterRenderer`:** composição própria em 1080×1350, sem
  crop, com fundo em gradiente da paleta, rota como arte (sem tiles, labels ou
  rede), distância em tipografia grande, ritmo médio e tempo total na mesma
  hierarquia, data e marca pequenas. Os valores vêm do `StoryRenderSpec`
  (`StoryRenderSpecResolver.fromPlan`); o renderer não decide disponibilidade,
  não formata regra e não inventa número. Sem rota com ≥2 pontos, retorna
  `null` e o vídeo segue sem pôster.
- **Data e marca:** a data usa `plan.localDate` (quando existe) e o wordmark é
  tingido com `textPrimary`, então funciona no dark e no light sem um segundo
  asset.
- **ENC-07 — publicação:** `StoryExportResult` ganhou `posterUri`; o exporter
  grava o pôster depois da capa e publica as duas imagens em
  `Pictures/MeuCoach` (vídeo continua em `Movies/MeuCoach`). O PNG é escrito
  em `meucoach-story-<data>-<distância>km-<stamp>-poster-4x5.png`; a capa usa o
  mesmo padrão com `-capa-9x16.png`.
- **Degradação honesta:** `writePoster` é envolvido em `runCatching`; falha do
  PNG ou ausência de rota deixa `posterUri = null`, o vídeo conclui e a UI
  explica que o pôster não foi gerado. Falha da capa também não invalida o
  vídeo.
- **Worker/UI:** `StoryExportWorker.KEY_POSTER_URI` carrega apenas a URI (sem
  bitmap no `Data`); `StoryExportUiState.Done.posterUri` é preenchido no view
  model. O card "Story do treino" mostra o estado real ("Vídeo, capa 9:16 e
  pôster 4:5 salvos…"), oferece **Compartilhar vídeo**, **Pôster 4:5** e
  **Capa 9:16** separadamente e remove a copy antiga "pronta para o feed"
  (VIS-09). O envio é `ACTION_SEND` por arquivo; não há "compartilhar tudo"
  porque a maioria dos destinos escolhe um tipo por vez.
- **Nomes:** `StoryFileNames` centraliza os três nomes com data e distância,
  mantendo o prefixo `meucoach-story-`; plan sem data usa `sem-data`.

### Testes

- `StoryPosterRendererTest`: dimensões 1080×1350, bitmap ARGB, presença da cor
  de accent da paleta, PNG com assinatura válida, `null`/`false` sem rota e
  render sem data.
- `StoryPosterScreenshotTest`: goldens `story-poster-5k-dark.png`,
  `story-poster-5k-light.png` e `story-poster-10k-dark.png`, revisados.
- `StoryFileNamesTest`: data/distância nos três nomes e fallback `sem-data`.
- `StoryExportProcessorTest`: `Completed.posterUri` é repassado.
- `ActivityDetailViewModelTest`: `KEY_POSTER_URI` vira `Done.posterUri`;
  export antigo sem pôster continua sendo `Done` com `posterUri = null`.
- `ActivityDetailScreenTest`: vídeo sem pôster mostra o motivo; capa e pôster
  têm ações e callbacks separados, e a copy antiga não aparece.
- 1.690 testes, 0 falhas e 0 `@Ignore` (791 `:app`, 691 `core:domain`, 168
  `core:data`, 40 `core:model`).
- `:app`: 78,43% de linhas; `core:domain`: 97,20% de linhas; parser FIT 93,01%.
- `check`, `spotlessCheck`, `koverVerify`, detekt e lint verdes;
  `:app:verifyRoborazziDebug` dos goldens do pôster, Studio e frames verde.
- Nenhum dado real, migração ou dependência nova.

### Validação no aparelho

- Story gerado no S24 Ultra (`SM-S928B`) a partir de uma corrida real:
  - MP4: 1080×1920, 30 fps, H.264, BT.709/tv/limited, **só vídeo** (sem
    trilha de áudio), 16 s e 39,9 MB; `ffprobe` não mostra tag de localização.
  - Pôster: PNG 1080×1350 (189 KB), publicado em `Pictures/MeuCoach`.
  - Capa: PNG 1080×1920, no mesmo diretório.
- Share sheet abriu para os três arquivos: vídeo ("1 item"), pôster
  ("1 imagem", com Instagram na lista) e capa ("1 imagem"). O upload real no
  Instagram/Reels ainda não foi feito (QA-06).
- Ajuste vindo do teste: "Compartilhar vídeo" e "Compartilhar pôster 4:5"
  passaram a ocupar a largura toda, sem quebrar em duas linhas.

### Próximo passo

1. **QA-06/DEV-07** — postar o pôster no grid do Instagram e o vídeo no
   Reels/TikTok/WhatsApp; conferir safe area, nitidez e cor no app de destino.
2. **QA-05** — repetir o export em um mid-range de 4 GB.
2. **Sprint B** — MapLibre 13.7.1 OpenGL, `pixelForLatLng`, estilo autoral e 3
   keyframes.
3. **ENC-05/ENC-08** — cache/manifesto do mapa, memória e prévia com o mapa.

## Sessão 2026-11-13 — Story V3 Sprint A: Story Studio e prévia de 3 frames

**Objetivo:** transformar a receita do story em controle na tela (UI-01..UI-04,
UI-08) e dar prévia real de três frames (VIS-06), sem duplicar opções no card e
sem que a UI calcule regra de treino.

### Concluído

- **Story Studio (UI-01..UI-04, UI-08):** modal aberto pelo card “Story do
  treino”, com prévia 9:16, presets (Essencial, Performance, Fisiológico,
  Completo), extras com disponibilidade e motivo, contador 0/2, duração
  (Auto/15/30/45/60), mapa (Escuro/Claro/Terreno) e qualidade fixa 1080p30.
  - Essenciais fixas; extras ≤2; a terceira opção fica desabilitada.
  - Extra sem dado fica desabilitado com o motivo do `StoryMetricCatalog`
    (“sem FC”, “sem cadência”…), nunca vira zero.
  - “Salvar como padrão” grava a receita em `meucoach_story`; “Restaurar
    padrão” limpa a preferência e volta ao default.
  - O card do detalhe mostra só o resumo da receita e abre o Studio; as opções
    inline de mapa e o botão “Criar story” saíram.
- **Estado e fluxo:** a receita vive no `ActivityDetailUiState.storyStudio` e é
  carregada no `init`; o plano do story é resolvido no view model (a UI só
  desenha). “Gerar vídeo” fecha o Studio, baixa/renderiza o mapa e enfileira o
  worker com a receita. O estado intermediário `Preview` do card foi removido,
  porque a prévia agora é o próprio Studio.
- **VIS-06:** prévia em 540×960 com os frames Abertura, Km e Final, um bitmap
  por vez; a troca de frame re-renderiza com a receita atual. A prévia desenha
  a rota sobre o fundo do tema — o mapa escolhido entra no vídeo (nota
  explícita na tela), porque o cache de mapa ainda é Sprint B.
- **Domínio:** `StoryRecipe.toggleExtra()` mantém a ordem de seleção, alterna
  para `CUSTOM` e ignora uma terceira extra em vez de lançar.
- **Acessibilidade/copy:** chips com estado `selected` exposto ao TalkBack,
  alvos ≥44 dp (CTA 48 dp), labels de extras sem sigla crua, “Até 2 extras.
  Sem dado, a métrica fica de fora — nunca vira zero.” e nota de mapa.
- **Goldens:** `story-studio-0-extras-dark.png`,
  `story-studio-2-extras-dark.png` e `story-studio-0-extras-light.png`,
  revisados; a prévia usa o fundo do tema (dark-first).

### Testes

- 1.679 testes, 0 falhas e 0 `@Ignore` (780 `:app`, 691 `core:domain`,
  168 `core:data`, 40 `core:model`).
- `core:domain`: 97,20% de linhas (5.830/5.998) e 79,73% de branches
  (4.202/5.270); gate ≥85% de linhas; parser FIT 93,01%.
- `:app`: 78,26% de linhas; gate ≥78%.
- `:app:verifyRoborazziDebug --tests "*StoryStudioScreenshotTest"` verde; os
  três goldens novos foram revisados.
- `check`, `spotlessCheck`, `koverVerify` e detekt verdes.


### Evidências

- A receita da UI é a mesma que vai ao worker (`StoryExportCoordinator`);
  nenhum cálculo de regra foi movido para o Compose.
- Nenhuma migração de Room, nenhuma dependência nova e nenhum dado real.
- O worker continua recebendo `recipeJson` (≤ 2 KB) e o mapa staged por
  caminho; a prévia mantém no máximo um bitmap 540×960 por vez.

### Próximo passo

1. **VIS-05/ENC-07** — pôster 4:5, capa 9:16 e share dos três arquivos.
2. **ENC-05/ENC-08** — cache/manifesto do mapa no worker, memória e prévia
   com o mapa (o estilo escolhido só aparece no vídeo hoje).
3. **Sprint B** — MapLibre 13.7.1 OpenGL + `pixelForLatLng`, estilo
   `MeuCoach Dark`, 3 keyframes e cache de mapa; validar em aparelho.
4. **QA-05/QA-06** — roteiro em S24 Ultra e mid-range 4 GB + upload real.

## Sessão 2026-11-13 — Story V3 Sprint A: domínio, receita e slots

**Objetivo:** fechar o núcleo determinístico do Story V3 (DOM-02..DOM-08), corrigir
os documentos de decisão e fazer o renderer consumir uma receita de verdade:
três essenciais fixas, até duas extras, 10 km com 8 cards e 10 segmentos na
barra, sem nenhuma métrica virando `0` por ausência.

### Concluído

- **D0.2 — ADR 0015 corrigido:** o Google é **bloqueio legal** (não custo), o
  `MapSnapshot` expõe `pixelForLatLng`/`latLngForPixel` (o `MapSnapshotter` é
  que não expõe `Projection`), o app segue em **12.3.1 OpenGL** e o
  `android-sdk-opengl:13.7.1` é decisão **pendente do Sprint B** — o ADR não
  afirma que o upgrade já foi feito. Satélite fica fora do MVP; o valor do
  enum permanece só para jobs antigos. Addendum novo no fim do arquivo.
- **D0.3 — banners de decisão:** `STORY_V3_ANALISE_E_DIRECIONAMENTO.md` ganhou o
  banner completo (áudio, privacidade, OpenFreeMap/Protomaps, 3+2, 9:16
  Reels-safe + 4:5, encode e MapLibre 13.7.1 pendente); `STORY_V2.md` ganhou o
  mesmo aviso no topo, marcando áudio/privacidade/4:5/satélite/60 fps como fora
  do MVP.
- **DOM-02 — catálogo de métricas** (`core/domain/story/StoryMetrics.kt`):
  `StoryEssential` (DISTANCE, AVG_PACE, TOTAL_TIME), `StoryExtra` (7 opções),
  `StoryMetricValues`, `StoryMetricAvailability`/`StoryMetricReason` e
  `StoryMetricCatalog` com disponibilidade, rótulo, formatação e `perKm`.
  Calorias por km **não existem**: `StorySplit.calories` foi removido;
  `CALORIES_TOTAL` é só extra de resumo. Ausência fica `null` + motivo
  (“sem FC”, “sem elevação”, “sem calorias”), nunca `0`; zero medido (ex.:
  elevação 0 m) continua disponível.
- **DOM-03 — receita e presets** (`StoryRecipe.kt`): `StoryRecipe` com
  essenciais fixas, extras ≤ 2, duração, mapa e qualidade; `StoryPreset`
  (Essencial, Performance, Fisiológico, Completo, Personalizado) que só liga o
  subconjunto disponível; `StoryDuration` (AUTO/15/30/45/60; AUTO =
  `clamp(15,45, 8 + min(km,12)*2)`), `StoryMapStyle` movido para o domínio com
  ordinais legados preservados (CLASSIC 0, SATELLITE 1, TERRAIN 2,
  MEUCOACH_DARK 3, MEUCOACH_LIGHT 4) e `StoryQuality` (1080p30 padrão; 60 fps
  definido, não exposto).
- **DOM-04 — timeline por esforço** (`StoryTimeline.kt`): card base 1,8 s,
  +0,6 s no km mais rápido, +0,3 s no km de maior FC, −0,3 s no mais lento,
  clamp 1,2–3,0 s e encerramento de 3,0 s dentro da duração alvo. Sobra de
  tempo vai para o movimento da rota; quando o alvo não cabe no clamp, o
  planner remove cards interiores preservando os obrigatórios e nunca corta o
  encerramento.
- **DOM-05 — cards e barra** (`StoryCardSelector.kt` + `StoryPlanCalculator`):
  até 8 cards, sempre primeiro km, último km completo, mais rápido e mais
  lento, com preenchimento uniforme; a barra de splits usa **todos** os kms
  (10 km → 10 segmentos) e agrupa 21+ km em blocos de 2–5 km com rótulo.
  `StoryPlan` ganhou `allSplits`, `splitBar`, FC máxima, cadência e elevação
  por km; `StoryElevation` usa histerese de 1 m e mínimo de 10 amostras.
- **DOM-06 — store e codec** (`StoryRecipeCodec.kt`, `StoryRecipeStore.kt`):
  JSON v1 em `SharedPreferences` (`meucoach_story`), chaves desconhecidas
  ignoradas, extras duplicados/em excesso e JSON corrompido caem em
  `StoryRecipe()`; o payload tem teste de ≤ 2 KB; o reset de dados limpa a
  receita. O worker já recebe `recipeJson` no `Data` (sem bitmap) e repassa a
  receita ao exporter.
- **DOM-07 — render spec** (`StoryRenderSpec.kt`): `StoryRenderSpec`,
  `ResolvedMetric`, `StoryCardSpec`, `StoryMetricValuesResolver` e
  `StoryRenderSpecResolver` a partir de atividade + `localDate` + receita.
  Header com 2 slots, card com 1–3, encerramento com 3 essenciais + até 2
  extras; extras sem dado são omitidos; `DATE` formata “13 nov”.
- **VIS-02..VIS-04 (parcial/concluído):** o renderer consome o
  `StoryRenderSpec`: card com 1–3 slots, encerramento 3+2 (layout compacto
  para 4–5 métricas), selo “KM MAIS RÁPIDO” só quando a receita escolhe
  `FASTEST_KM`, barra com todos os kms e ticks com todos os splits. Dois
  goldens novos: card com 2 extras e encerramento com 5 métricas.
- **QA-01/DOM-08:** 5 novos arquivos de teste de domínio (catálogo, receita,
  timeline, seleção de cards, render spec) e 2 de app (codec, store), além de
  atualizações nos testes de plano/highlights/câmera/processor/coordinator.

### Testes

- `:core:domain:test`, `check`, `:app:assembleDebug`, `spotlessCheck` e
  `koverVerify` verdes.
- **1.642 testes**, 0 falhas e 0 `@Ignore` (747 `:app`, 687 `core:domain`,
  168 `core:data`, 40 `core:model`).
- `core:domain`: **97,20% de linhas** (5.826/5.994) e **79,72% de branches**
  (4.198/5.266); gate ≥85% de linhas; parser FIT 93,01% de branches.
  `:app`: **78,13% de linhas**; gate ≥78%.
- `:app:verifyRoborazziDebug --tests "*StoryFrameScreenshotTest"` verde; os 8
  goldens antigos do story foram regravados e 2 novos foram adicionados, todos
  revisados. **Nenhum golden fora do story foi alterado.**
- Observação: a execução de `--tests "*ScreenshotTest"` ainda acusa 7 goldens
  **não-story** desatualizados (linha de RPE em `activity-comparison-*` e
  `health-*`), um diff anterior a esta sessão e fora do escopo do Story; os
  arquivos não foram regravados.

### Evidências

- Diff sem dados reais de saúde; nenhuma migração de Room (schema v17);
  nenhuma dependência nova; nenhum áudio, satélite, máscara de privacidade,
  LLM ou 3D terrain adicionado.
- `core:domain/story` não importa `android.*`; a UI segue sem calcular regra.
- O worker agora carrega `recipeJson` (string, ≤ 2 KB) e o processador passa a
  receita ao exporter; o mapa continua staged por caminho, nunca bitmap no
  `Data`.

### Próximo passo

1. **UI-01..UI-05 + VIS-06** — Story Studio modal, chips de essenciais/extras
   com motivo, presets, duração/mapa/qualidade, prévia de 3 frames e
   “Salvar como padrão”; a prévia passa a usar a receita salva.
2. **ENC-05/ENC-08** — cache/manifesto do mapa no worker, memória da prévia e
   reciclagem de bitmaps.
3. **VIS-05/VIS-08/QA-02** — pôster 4:5, goldens de presets, 0/1/2 extras e
   dark/light.
4. **Sprint B** — MapLibre 13.7.1 OpenGL + `pixelForLatLng`, estilo
   `MeuCoach Dark`, 3 keyframes e cache de mapa; validar em aparelho.

## Sessão 2026-11-13 — Story V3 Sprint A: receita, safe area e encode

**Objetivo:** iniciar a Etapa 1 do Story V3 com os quick wins que mudam o
vídeo no aparelho antes da refatoração maior: ADR, safe area de Reels, encode
declarado, números tabulares, fim da legenda e modelo puro no domínio.

### Concluído

- **D0.1 — ADR 0040** (`docs/adr/0040-story-v3-recipe-and-map.md`): receita
  com três essenciais + até dois extras (sem calorias/km), vídeo mudo, sem
  máscara de privacidade, OpenFreeMap + estilo autoral, 9:16 Reels-safe +
  pôster 4:5 e encode BT.709/SDR/limited + H.264 High/4.1 + 16 Mbps VBR.
  Indexado em `docs/DECISIONS.md` (revisão 1.25).
- **VIS-01 — safe area de Reels** (`StoryLayout`): topo 13%, base 22% e lados
  5,5%; card em 62–78%; atribuição imediatamente acima do card (nunca abaixo
  de 78%, o plano permite “dentro do card ou acima dele”). A moldura da rota
  foi recalculada para 26–76% e o `COVERAGE_SCALE` subiu de 1,15 para 1,20
  para o quadro maior continuar sem borda preta. Goldens do story regravados.
- **ENC-01 — encode de publicação** (`StoryVideoExporter`): 16 Mbps VBR,
  BT.709/SDR/limited sempre declarados; perfil High/level 4.1 e modo VBR só
  quando o encoder do aparelho reporta suporte (senão o padrão do encoder
  segue valendo). Nome do arquivo e áudio/GPS ficam para ENC-03.
- **VIS-02 (parcial) — legibilidade**: todos os textos do story usam figuras
  tabulares (`fontFeatureSettings = "tnum"`); a legenda
  “Ritmo = tempo por km…” saiu do card; a barra de splits desceu para o novo
  rodapé e o card final foi compactado para caber em 62–78% sem colisão.
- **DOM-01 — domínio puro**: `StoryPlan`, `StoryPlanCalculator`,
  `StoryHighlightsCalculator`, `StorySplit`, `StorySegment`, `StoryZoneRun`,
  `BoundingBox`, `StoryGeoPoint`, `RouteData`/`RoutePoint`/`routeData` e o
  formatador `formatStoryDuration` vivem em `core:domain/story`; `:app` mantém
  render, mapa, encode, WorkManager e UI. Testes puros movidos junto, sem
  `android.*` no domínio.

### Testes

- `StoryLayoutTest` (6): safe area 13/22/5,5, card 62–78%, atribuição acima do
  card e nova moldura da rota (TDD: falhou antes da implementação).
- `StoryTypographyTest` (3): `tnum` em texto normal e negrito e paint
  antialiased.
- `StoryEncoderSettingsTest` (4): BT.709/SDR/limited, 16 Mbps, High/4.1 e VBR
  condicionais, com fallback sem perfil quando o encoder não suporta.
- Domínio: `StoryPlanCalculatorTest` (11), `StoryHighlightsCalculatorTest`
  (5), `RouteProjectionTest` (5) e `StoryFormattersTest` (3) movidos/novos;
  `StoryMapCameraTest` e `StoryCameraCoverageTest` atualizados à geometria
  nova.
- `check`, `:app:assembleDebug`, `spotlessCheck` e `koverVerify` verdes;
  **1.578 testes**, 0 falhas e 0 `@Ignore` (731 `:app`, 639 `core:domain`,
  168 `core:data`, 40 `core:model`).
- `core:domain`: 97,34% de linhas (5.344/5.490) e 80,68% de branches
  (3.925/4.865); gate ≥85% de linhas; parser FIT 93,01% de branches. `:app`:
  78,13% de linhas; gate ≥78%.
- `:app:verifyRoborazziDebug --tests "*StoryFrameScreenshotTest"` verde; os 8
  goldens do story foram regravados e revisados, nenhum outro golden mudou.

### Evidências

- Diff sem dados reais de saúde; nenhuma migração de Room (schema v17);
  nenhuma dependência nova; nenhum áudio, satellite, máscara de privacidade ou
  LLM adicionado.
- O único risco novo é o `COVERAGE_SCALE` 1,20: o enquadramento do mapa fica
  ~4% mais próximo para cobrir o quadro maior; validar no aparelho junto com
  o safe area.

### Próximo passo

1. **DOM-02..DOM-07** — catálogo de métricas, `StoryRecipe`/presets, timeline
   por esforço, seleção de cards, codec e `StoryRenderSpec`.
2. **VIS-02..VIS-04** — slots dinâmicos de métricas, card por km e
   encerramento com 3 essenciais + até 2 extras.
3. **UI-01..UI-05 / VIS-06 / ENC-05 / ENC-08** — Story Studio, prévia de 3
   frames e receita no worker.
4. **MapLibre 13.7.1 OpenGL + `pixelForLatLng`** no Sprint B; se quebrar,
   voltar para 12.3.1 e registrar no ADR 0015.

## Sessão 2026-11-13 — Story V3: análise e plano (sem código de produção)

- **Análise profunda:** `docs/STORY_V3_ANALISE_E_DIRECIONAMENTO.md` — auditoria
  do story atual, evidências do MapLibre (`pixelForLatLng`), termos de
  provedores, safe area de Reels e gaps de encode.
- **Plano executável:** `docs/STORY_V3_PLANO_DE_ACAO.md` — decisões, escopo do
  MVP, arquitetura, tarefas com IDs, dependências, aceite e ordem de sessão.
- **Decisões do usuário 0:** OpenFreeMap + estilo autoral agora (Protomaps
  depois); vídeo **sem áudio**; **sem máscara de privacidade**; distância,
  ritmo médio e tempo total fixos + até **2 extras**; calorias por km removidas
  e calorias totais como extra; Sprint A (controle/qualidade) primeiro.
- **Próximo passo:** `D0.1` (ADR 0040) + quick wins `VIS-01` (safe area de
  Reels) e `ENC-01` (BT.709/High/16 Mbps).

## Estado geral

- **Fase:** 1 — Coach (em andamento)
- **Build:** verde (`./gradlew check :app:assembleDebug`)
- **Testes:** 1.642 testes no total (747 em `:app`, 168 em `core:data`, 687 em `core:domain`, 40 em `core:model`), 0 falhas e 0 `@Ignore`.
- **Cobertura `core:domain`:** 97,20% de linhas (5.826/5.994), 79,72% de branches (4.198/5.266), 95,64% de instruções (40.403/42.246)
- **Parser FIT:** 93,01% de branches (572/615); gate próprio exige ≥ 90% de branches
- **Lint:** 0 erros; avisos não bloqueantes de versão, KTX, naming, ícone e dependências
- **Dados reais:** 4 FIT e 3 TCX sanitizados; GPX apenas sintético
- **Persistência:** Room 2.8.5, schema v17 (prescrição diária, execução/evidência de sessão, vínculo com atividade, revisões versionadas do plano, fingerprint/checkpoint de planejamento, evento de prova, origem da conclusão e proveniência da calibração), migrações 1→2 até 16→17 testadas.
- **Prescrição diária:** `DailyPrescriptionEngine` é a autoridade do dia (`KEEP`/`REDUCE`/`DOWNGRADE`/`REST`/`NO_PLAN`), persistida e versionada em `daily_prescriptions`; `TodayViewModel` só coleta o estado e não chama mais o recomendador. A guarda `R-PRESC-04` rebaixa `QUALITY → EASY` para perfil `BEGINNER` apenas na sessão de hoje `PLANNED`; `DONE`/`CLOSED` preservam prescrição, execução e histórico.
- **Conclusão com evidência:** `DONE` só existe com `ACTIVITY`, `GUIDED` (contrato) ou `MANUAL`; `LEGACY_UNVERIFIED` preserva o passado sem reescrevê-lo. A UI vincula corrida ou registra “fiz sem registro”, e descanso/doença encerram a sessão como `CLOSED` com motivo.
- **Vínculo 1:1:** `session_executions` e índices únicos impedem duas atividades na mesma sessão ou uma atividade em duas sessões; a lixeira suspende a evidência, restaurar devolve e expurgar remove o vínculo.
- **Plano como intenção:** a semana gerada no meio da semana começa em hoje (N-02), a adesão ignora dias anteriores à criação e as sessões carregam zona/pace/FC/distância/RPE (N-01).
- **Replanejamento (R-01/R-02/R-03):** `PlanReplanner` puro no `core:domain` regenera somente o futuro da semana, preserva hoje/passado e sessões `DONE`/`CLOSED`, valida a semana mesclada (2 qualidades, um longão, espaçamento e disponibilidade) e não repõe carga perdida. A revisão é sugestão (`Suggest`) ou `NoChange`; R-02 persiste o aceite de forma versionada e transacional em `weekly_plans` + `weekly_plan_revisions`. R-03 expõe `EvaluateReplan`/`ApplyReplan` no app, sugere por dia com aceitar/recusar/suprimir, reavalia se versão/hash mudarem, mostra selo de versão e diff “o que mudou” e mantém a prescrição de hoje e as sessões protegidas intactas. C3-01B acrescenta T4 `PROFILE_CHANGED`, fingerprint/checkpoint e compare-and-apply do perfil dentro da transação.
- **Perfil e plano (C3-02):** salvar Perfil/onboarding ou Calibração avalia T4 e publica o resultado; o Perfil mostra sugestão com aceitar/recusar/suprimir, `NoChange` ou limite seguro. O resultado é consumido uma vez; o Hoje continua avaliando e exibindo a sugestão, e o reset limpa o resultado pendente.
- **Briefing do dia (C3-03/04):** `SessionBriefingEngine` puro em `core:domain` deriva foco, alvo, rationale/confiança e orientação de “como correr”/“se estiver difícil” somente da `DailyPrescription` persistida. Nenhum número/alvo/segmento é recalculado ou inventado; sem calibração vale o RPE existente. `DONE`/`CLOSED` não geram briefing retrospectivo. O Hoje ganha o CTA “Como correr hoje” no card do treino (sessão não concluída) e um sheet acessível com as seções na ordem de leitura, sem `R-`/`EV-` na superfície comum.
- **Evento de prova (C3-G1):** desenho técnico fechado em `docs/PLANO_TECNICO_CICLO_3_EVENTO.md`, sem código/migração. Define `RaceEvent`/`RaceDistance`/`RaceStatus` em `core:model`, `TodayDecision` discriminada, Room 15 (`race_events` vazia, `activeKey` único, FK `SET NULL`), projeção `PlanningGoal` sem backfill, taper/cutoff por data com `R-PLAN-10` LIMITED, exclusão de datas de evento da adesão e ordem C3-05.
- **Evento de prova (C3-05, concluído):** `RaceEvent`, `TodayDecision`, `PlanningGoalResolver` e Room 15 completos. O app resolve `GetTodayDecision` antes de renderizar: prova no dia vence sem calcular/persistir prescrição, `Competition` suprime treino/briefing e `Training` continua igual. O gerador/replanejador recebem `race`/`eventDates`, a adesão exclui datas de evento, a troca e a conclusão de treino são bloqueadas no dia, e a notificação usa copy de prova com deep link para o Hoje. Perfil, Hoje e Plano têm card/marcador do evento, ações explícitas e goldens dark/light/estreito.
- **F4 — hidratação (C3-G2, concluído):** gate documental fechado e implementado no mesmo dia ([ADR 0029](adr/0029-f4-hydration-nutrition-copy.md)): copy educativa estática de hidratação aprovada e exibida no sheet "Como correr hoje" (sem números, produto, eletrólito ou horário), alimentação vira encaminhamento a nutricionista, `R-FUEL-01/02` e evidências aceitas nos catálogos, e `EV-NATA-2017` corrige a citação `EV-NATA-2025` do PRD. Ramo de prova continua sem dicas (FR-404).
- **Auto-conclusão da prova (C3-06, concluído):** corrida importada na mesma data, `RUNNING`/`TREADMILL`, não vinculada, evento `PLANNED` e distância entre 90% e 110% conclui a prova automaticamente; múltiplas candidatas exigem escolha explícita. `completionSource` (`USER` × `AUTO_IMPORT`) audita a origem, o undo volta a `PLANNED` e grava a recusa para o mesmo arquivo, e a corrida continua uma atividade normal (sem `SessionExecution`). Room 16 e migração 15→16 preservam o histórico.
- **Referência da meta (C3-06, concluído):** `RaceTargetProjector` puro deriva pace médio, faixa ±3% e passagens por km de `RaceEvent.distance`/`targetTimeSec`; sem meta, nada é inventado. A referência aparece só nos cards de prova do Perfil/Hoje, nunca em prescrição, plano, briefing ou troca, e é rotulada “referência da meta, não prescrição nem garantia”.
- **Recuperação pós-prova (C3-07, concluído):** `RecoveryWindow` puro deriva a janela da prova concluída (5k 2, 10k 3, meia 5, maratona 10 dias) e bloqueia qualidade/longão com sessões fáceis de até 30 min (45/60 na 2ª metade). O gerador e o replanejador recebem a janela; a prescrição do dia aplica defesa em profundidade (`QUALITY`/`LONG` → `EASY`, `EASY` → teto), `daily-prescription-v4` e `weekly-plan-v2`. Semana persistida que ainda viola a janela gera sugestão `RACE_COMPLETED` (aceitar/recusar, lembrada por semana+evento). Hoje/Plano/Perfil mostram a recuperação; `CANCELLED`/`NO_SHOW` e meta legada não iniciam janela; sem migração (`R-RACE-04`, LIMITED).
- **Fonte de fontes:** `ActivitySummary.sources` expõe todos os formatos que contribuíram (ex.: `FIT · TCX · GPX`).
- **Meta de prova sem data (BUG-08):** o objetivo de prova continua aceitando data opcional, mas sem data o app não finge que existe taper: o card de Objetivo no Perfil avisa que o volume não será reduzido e aponta o card de prova; o plano no Hoje mostra uma linha própria e “Por que este plano?” cita `R-PLAN-11` e lista “Data da prova” entre os dados ausentes. A UI não usa “taper”: fala em “redução de volume nas semanas antes da prova”.
- **Importação real:** `ImportStaging`, `StagedImportProcessor`, `ImportWorker` (`@HiltWorker`), `ImportCoordinator` e `ShareIntentReader`. WorkManager 2.12.0 com `HiltWorkerFactory` (manifest sem `WorkManagerInitializer`).
- **Importação resiliente (BUG-11):** o job é gravado já como `PARSING` em uma única escrita e `ImportJobGuard` fecha como `FAILED` qualquer erro inesperado que escape do pipeline; `ImportFailurePolicy` não retenta arquivo sumido, caminho inválido, acesso negado, erro de programa ou `ImportStagingException`, e limita `IOException` transitória a 3 tentativas. Falha sem job gera notificação própria, erro de notificação não reprocessa um import concluído, e `ActivityRepository` fecha jobs `QUEUED`/`PARSING` com mais de 1 h ao observar a lista (morte de processo).
- **UI de atividades:** `ActivitiesScreen`, `ActivitiesViewModel`, `ActivityFormatters` (`sourcesLabel`) e `ImportJobCard`.
- **Detalhe da atividade:** hero, métricas, gráfico pace × FC (Canvas), splits, rota offline e insights com `ruleId`/`evidenceId`/confiança.
- **Perfil e onboarding:** formulário em 3 passos (dados, objetivo/disponibilidade, rotina), validação, persistência e edição.
- **Calibração:** VDOT/LTHR/pace de limiar por prova ou TT ≤ 8 semanas, com tiers A/B/C e tela de resultado.
- **LTHR manual:** campo no perfil (100–230 bpm, acima da FC de repouso e abaixo da FC máxima vista) para quem já conhece o valor; o app não estima a partir de qualquer corrida.
- **Calibrar por uma corrida:** corridas de 25–35 min com FC sustentada podem pré-preencher a calibração; o botão só aparece quando o arquivo passa nos critérios e o salvamento exige confirmação explícita.
- **Tier B estima (ADR 0035, fatias 1–2):** sem prova recente, o melhor esforço sustentado de 20–35 min com FC (o mais rápido; empate → mais recente) estima o pace de limiar; VDOT é derivado assumindo o esforço como limiar (a 88%, limites 10–90) e a LTHR vem do mesmo esforço só na janela 25–35 min. Confiança média; sem candidato ou com pace implausível, Tier B continua rotulado sem números, com aviso e o teste de 30 min como recomendação. O app alimenta `trainingEfforts` com os mesmos treinos do contador e oferece “Estimar pelos meus treinos” quando há ≥ 3 esforços recentes com FC e ritmo; a estimativa só entra no perfil após salvar. Validada em 11/11/2026 com o usuário 0: 30,6 de VDOT e 6:18/km contra 29,63 e 6:28/km do VDOT de prova (5k ~31 min), ~3% acima.
- **Previsão de prova (ADR 0036, D6-B):** com VDOT calibrado, o app prevê o tempo da prova planejada por inversão da equação de Daniels, com faixa ±3% (Tier A) ou ±5% (Tier B) e Riegel apenas como checagem de faixa em 5k–meia. A proveniência (`PERFORMANCE`/`TRAINING_ESTIMATE`), a data e a performance de referência ficam no perfil (Room 17); sem VDOT, calibração vencida (>56 dias) ou origem legada, aparece “sem previsão” em vez de número. A previsão fica só nos cards de prova do Perfil/Hoje e nunca entra em plano, prescrição ou briefing.
- **Zonas:** distribuição de tempo por zona de FC no detalhe, usando o LTHR calibrado.
- **Carga:** série diária TRIMP/rTSS, CTL/ATL/TSB, ACWR, monotonia e tela de Tendências com PMC; TRIMP em minutos e card explicando Base, Fadiga, Balanço, Carga, Aumento e Variedade. ACWR só existe com fonte fresca (≤14 dias) e ≥8 dias com carga em 28; ausência vira `INSUFFICIENT`/`STALE`, nunca permissão. A CTL/ATL é alimentada com até 180 dias anteriores à janela exibida (BUG-03); sem histórico, a série começa honestamente em zero.
- **Check-in:** 4 perguntas (sono, fadiga, dor, estresse) + sinais de doença/lesão e calor autorreportado, persistidos por data, usados na prontidão/prescrição e resumidos em um histórico dos últimos 7 check-ins com Hooper.
- **CSV diário:** parser de sono/RHR/HRV/SpO2, persistência, importação pelo perfil e agregação de janelas 7/30/60 dias na prontidão.
- **Métricas diárias:** CSV e Health Connect são mesclados por campo, com precedência `MANUAL` > `Health Connect` > `CSV`; um sync não apaga mais o que só o CSV tinha (ADR 0016).
- **Health Connect:** leitura read-only de sono/RHR/HRV/SpO2, agregação por dia, permissões, sincronização incremental (primeira execução 30 dias, depois desde o último sucesso) e sync periódico diário via WorkManager.
- **Diagnóstico:** status do Health Connect, base local de métricas e confiança por componente na tela Hoje.
- **Histórico de prontidão:** últimos 14 dias em Tendências, reconstruídos com os dados disponíveis em cada data.
- **HRV em log:** o z-score usa a média e o desvio de `ln(RMSSD)` em 7 vs 60 noites; a média bruta fica só para exibição e uma baseline plana resulta em z=0. A prescrição é `daily-prescription-v3`.
- **Recomendação diária:** guardrails (doença/vermelho → descanso, sono curto/âmbar → fácil, ACWR alto → sem aumento), fácil em Z2 com pace/FC quando calibrado e RPE quando não; calor informado desacelera o pace em 3% e reduz a confiança.
- **Plano semanal:** distribuição por disponibilidade, até 2 qualidades com progressão, longão 25–30%, taper por prova e deload a cada 4ª semana; com acesso a esteira, a qualidade inclui a alternativa por velocidade/inclinação. Quando a semana atinge o teto de 2 qualidades, o card do plano no Hoje mostra “Dois treinos fortes é o máximo desta semana.” (13/11/2026); abaixo do teto, nada aparece — o rationale já explica por que há menos.
- **Plano persistido:** a semana é gerada uma vez e salva em Room v7; check-ins não a reescrevem.
- **Taper e qualidade:** redução de 45–55% nas semanas de prova; a qualidade fora do corte é encurtada com o tipo e o esforço mantidos, e o texto deriva aquecimento/bloco/desaquecimento da duração real (N-03).
- **Progressão:** com semana anterior ≥80% concluída e guardrails verdes, libera uma segunda qualidade e o volume cresce no máximo 6% sobre o maior volume concluído com evidência nas últimas 4 semanas; a disponibilidade continua teto e semana fraca mantém a dose (FR-004/N-07, ADR 0038).
- **Deload:** a 4ª semana consecutiva de plano reduz o volume em 25%, mantendo o tipo/intensidade das sessões e citando `R-PLAN-04`/`EV-ISSURIN-2010`; taper tem precedência (ADR 0011).
- **Conclusão do plano:** `PlanCompletionCalculator` resume as últimas 8 semanas (feitas, puladas e pendentes passadas) e a tela Tendências mostra a adesão semanal sem streak ou culpa.
- **Tendências de atividades:** volume semanal, consistência com heatmap, relação pace×FC com gráfico de eficiência (m/batimento), filtro de período (6/12/26 semanas) e recordes pessoais (maior distância, melhor pace ≥ 3 km e maior tempo) no `ActivityTrendsCalculator`.
- **80/20 por tempo:** `IntensityDistributionCalculator` soma tempo em Z1–Z2, Z3 e Z4–Z5 a partir dos samples, com quebra semanal, confiança por cobertura e card próprio em Tendências.
- **Ações do plano:** concluir com evidência (corrida vinculada ou registro manual) ou pular sessão com motivo, persistido por sessão; prévia de cronômetro que não substitui a evidência; trocar o conteúdo de duas sessões planejadas da semana com validação de guardrails.
- **Explicabilidade:** bottom sheet “Por que este treino?” com rationale, regras, evidências, confiança e dados usados/ausentes; o catálogo de rótulos mantém o `ruleId`/`evidenceId` bruto auditável.
- **Fuzz leve do FIT (T-05):** `FitParserFuzzTest` muta os 4 fixtures reais (truncamento, flips de bit, substituição, inserção/duplicação de blocos, zeramento) com seeds determinísticas e 200 rodadas de lixo aleatório; o parser deve responder com resultado ou `FitParseException` codificada, nunca outra exceção, e parse repetido é determinístico. Sem dependência externa.
- **Gates de build (T-02/T-03):** Detekt bloqueante em `check` nos 5 módulos (`config/detekt/detekt.yml`, `maxIssues: 0`, baseline por módulo, só fontes de produção, config ajustado para Compose e para a convenção de catch de borda); Kover com gate em `core:data` (≥ 85% linhas) e `:app` (≥ 78%), fixados no valor medido em 13/11/2026 com política de subir e nunca baixar. Justificativa da dependência (regra 8): ferramenta de build, zero impacto no APK, Apache-2.0.
- **Story de treino (P3-05, protótipo):** planejador de rota/splits/timeline, renderer Canvas 9:16 com mapa vetorial (`MapLibre` + `OpenFreeMap`, dados OSM) e frame final de 3 s (distância, tempo, ritmo médio, FC média, kcal e logo), export MP4 1080×1920 via MediaCodec, com galeria e compartilhamento; validado em aparelho real (mapa vetorial pendente de validação).
- **Mapa do story:** snapshot 1080×1920 gerado no preview e reaproveitado no vídeo, com estilo vetorial OpenFreeMap (`liberty`) filtrado em tempo de execução (POIs, transporte e aeroportos ocultos) e labels ampliados; fallback para raster OSM; câmera calculada localmente a partir do `BoundingBox`, halo de foco na rota, ticks por km, atribuição OSM no frame e permissões de localização do SDK removidas. `MapLibre` 12.3.1 (última linha OpenGL), ABIs `arm64-v8a`/`x86_64`; snapshot em 2,25× (2430×4320), vídeo 1080p a 10 Mbps e 30 fps.
- **Story v2 — Fase A:** área segura do Instagram, câmera com zoom/rotação alinhada à rota, grão/vinheta/grade de cor, 30 fps, snapshot supersampleado e capa PNG do frame final.
- **Story v2 — Fase B:** veredito determinístico por km e no encerramento (`StoryVerdictCalculator`), rota colorida por zona de FC, barra de splits e contador no card; sem plano/calibração/FC o story não inventa alvo.
- **Story em segundo plano (ADR 0018):** exportação via `WorkManager` (`StoryExportWorker`) com nome único por atividade, plano reconstruído dos repositórios e mapa da prévia reaproveitado em cache; cancelamento cooperativo no encoder (MP4 parcial apagado), progresso a cada 0,6 s com ETA suavizado, notificação de concluído/falha e estado restaurado ao reabrir a tela.
- **Perfil com nome e foto:** `AthleteProfile.name`/`avatarPath` (Room v10), nome obrigatório no onboarding, foto importada pelo seletor do Android e copiada para `filesDir/profile` (512 px); avatar no lugar do “M” na Home, no Perfil e como pin do story.
- **Story com a foto:** o pin do percurso é a foto do perfil (desenhada fora da câmera, sempre em pé, ~114 px de diâmetro em 1080p); a leitura do coach saiu da prévia e virou card privado na tela da atividade.
- **Story v2 — câmera:** flyover que segue o corredor (overview 1,18×/8° → follow 1,72×/32°), rotação de até 22° pela direção da rota, zoom extra no card e pullback no encerramento; homografia aplicada ao mapa **e** à rota, com espessura da rota compensada pela escala.
- **Backup e reset:** tela Dados exporta todo o conteúdo em JSON e apaga perfil, corridas, check-ins, métricas, planos, prescrições e execuções em uma transação, com confirmação.
- **Notificações locais:** lembrete de check-in às 18h e do treino às 7h, com deep link para Hoje/check-in e permissão no Android 13+; importação concluída (sucesso, duplicado ou falha) em canal próprio, sem som, com atalho para o treino.
- **Tela Hoje:** prontidão, treino recomendado, plano da semana, carga e atividade recente puxados do banco; sem nome/weather falsos e sem números de demonstração quando falta carga.
- **Prontidão legível sem cor:** níveis aparecem como **Alta/Moderada/Baixa** no gauge e no histórico, com a cor como reforço; a foto do cabeçalho abre o Perfil.
- **Share intent:** `ACTION_SEND`/`SEND_MULTIPLE` no manifest e no `MainActivity`; `ImportMessages` unifica o texto de fila.
- **Comunicação:** IDs de regra/evidência fora das telas comuns; fontes sob demanda em `Ver fontes e detalhes técnicos`; jargão traduzido em Hoje, Tendências, Atividade, Calibração, Check-in, Perfil e onboarding.
- **Saúde como destino principal:** a tela “Saúde e dados” virou a 5ª aba (`Hoje · Corridas · Tendências · Saúde · Perfil`), sem seta de voltar. O Hoje ganhou “Ver recuperação” no card de prontidão; o Perfil mantém só um link compacto com estado e o card de backup. Checklist e tutorial apontam para a aba (ADR-0020). A aba avisa quando os dados de hoje ainda não chegaram e oferece “Abrir Health Connect” para diagnóstico.
- **Sync automático do Health Connect:** o app sincroniza no resume quando a última leitura tem mais de 6 h, com backoff de 15 min em erro, `Mutex` contra concorrência e worker diário como fallback. `HealthSyncStore` guarda `lastSyncedAt`/`lastAttemptAt`; a UI mostra “Atualizado há X” e erro passivo; o botão manual continua sendo override (ADR-0021).
- **Tutorial de boas-vindas:** 3 cenas sobre o Hoje na primeira abertura com perfil criado: plano real da semana, como o coach lê esforço/descanso e o primeiro passo (check-in, importar corrida ou Health Connect). Revisível em Perfil → Ajuda; flag e versão em SharedPreferences (`meucoach_tutorial`), sem migração de Room. O checklist “Complete seu setup” continua no Hoje e desaparece ao concluir ou após “Agora não”.
- **Importação reativa:** ao terminar um import de corrida/esteira do próprio dia, um overlay global pergunta se a corrida deve virar o treino de hoje (vínculo `ACTIVITY`). Se o treino do dia já foi concluído, o overlay apenas avisa que a corrida fica como treino livre e não será usada pelo coach. A pendência é persistida em SharedPreferences (`meucoach_import_prompts`), sobrevive à morte do processo e é limpa no reset.
- **Treino de hoje concluído:** o card principal mostra o selo “Concluído”, o resumo do que foi feito (duração, distância, pace e RPE quando existem), mantém o planejado como contexto, esconde iniciar/trocar/concluir e oferece “Ver corrida” quando há vínculo. “Feito · sem registro” ganhou explicação no card e no plano: conta adesão, mas não entra em volume, carga ou zonas.
- **Comparação planejado × executado (FR-010):** `SessionComparisonCalculator` puro compara a corrida com a prescrição do dia (fallback para a sessão da semana) apenas quando ela é a evidência do treino. O detalhe mostra “planejado → feito” por duração, distância, pace, FC e RPE, notas factuais de diferença, confiança e “treino livre” sem alvo; dado ausente fica ausente. Nada é persistido e nenhum ID técnico aparece na tela.
- **Revisão semanal (FR-011):** `WeeklyReviewCalculator` puro consolida a última semana fechada a partir de valores já calculados: adesão com evidência, volume planejado × executado, intensidade medida, prontidão, sono e doença/lesão. Devolve no máximo 3 observações determinísticas com `ruleId`/`evidenceId`/confiança e estados `AVAILABLE`/`EMPTY_NO_PLAN`/`EMPTY_NO_DATA`; dado ausente continua ausente. O card “Revisão da semana” em Tendências mostra adesão, volume, zonas, prontidão, sono e observações, com confiança e estados vazios. Sem LLM, migração ou dependência nova.
- **Gate visual estável:** `McLineChart`/`McBarChart` usam `CartesianChartModel` manual (`LineCartesianLayerModel.build`/`ColumnCartesianLayerModel.build`) e o `CartesianChartHost` síncrono. O producer assíncrono podia renderizar eixos sem série e ser capturado pelo Roborazzi; o flake deixou de aparecer em 5 execuções completas sob carga. `mc-chart-ready` existe desde a primeira composição, e `ChartRenderTest` exige pixels da série em linha e barra.

## Sessão 2026-11-13 — U-01/U-02/U-03: consistência de termos, check-in e confiança

**Objetivo:** fechar os itens abertos da verificação visual de 03/11/2026 que
eram bug visível de texto, sem tocar em regra de treino.

### Concluído

- **U-01 — fuso honesto:** `America/Fortaleza` era rotulado só "Fortaleza",
  mas cobre Natal (e João Pessoa, Teresina). O rótulo passou a "Natal ·
  Fortaleza", então quem escolhe Natal não vê mais o nome de outra cidade em
  Perfil e onboarding. Termos padronizados em `COMMUNICATION.md`: primeira
  menção sempre `variabilidade cardíaca (HRV)` / `oxigenação (SpO₂)`; a
  descrição acessível do gráfico virou "Variabilidade cardíaca nos últimos…".
- **U-02 — check-in em uma linha:** o estado concluído mostra "Sono, dor e
  energia registrados." e o botão "Revisar" carrega a ação; a instrução
  duplicada "Você pode revisar" saiu.
- **U-03 — confiança do plano contextualizada:** `McConfidenceBadge` ganhou
  `owner` opcional; no sheet "Por que este plano?" o selo lê "Plano · confiança
  baixa", sem competir com a confiança da prontidão.

### Testes

- `LocationOptionsTest` (3): Natal presente no rótulo compartilhado, fallback
  para o id IANA e busca sem acento.
- `TodayPlanTest` (+1 e ajuste): check-in em uma linha e selo "Plano ·
  confiança baixa".
- `HealthMetricsContentTest`/`HealthMetricsScreenshotTest`: descrição acessível
  atualizada.
- `check`, `assembleDebug`, `spotlessCheck` e Kover verdes; 1.566 testes, 0
  falhas.

### Próximo passo

1. P1-12 segue no ritmo do usuário; U-04 (revisão de Tendências e detalhe com
   corrida real) encaixa nessa validação.
2. Backlog restante: T-04 (property tests), N-05 (ciclo 2) e a relação taper ×
   deload/periodização (exige ADR próprio).

## Sessão 2026-11-13 — FR-013 fatia 3: UI/copy da carga subjetiva

**Objetivo:** tornar o sRPE legível na superfície — sem jargão, sem número de
regra na tela — fechando o FR-013.

### Concluído

- **Card de carga (Hoje):** quando a métrica do dia é `SRPE`, o card mostra
  "Hoje: carga estimada pelo esforço que você sentiu." (novo
  `TodayUiState.loadMetric`, preenchido pelo snapshot). Os dias continuam
  alimentando Base/Fadiga/Balanço normalmente.
- **Detalhe da atividade:** o RPE registrado aparece na comparação mesmo quando
  o plano não tinha alvo de esforço (linha "Esforço" com "—" no planejado) e no
  resumo de treino livre ("Esforço RPE n").
- **Sheet "Por que este treino?":** `R-LOAD-04` já entrava pelo catálogo; agora
  os dados usados declaram "Esforço percebido (RPE)" e os ausentes declaram
  "FC ou ritmo para medir a carga objetivamente" quando a carga é só-subjetiva.
- **Detekt:** `buildExplanation` estourou complexidade com as condições novas;
  os blocos de dados usados/ausentes foram extraídos para funções privadas — sem
  supressão nem baseline novo.

### Testes (TDD)

- `TodayPlanTest` (+1): nota do esforço percebido aparece no card de carga.
- `ActivityComparisonFormatTest` (+2): RPE sem alvo planejado e resumo de treino
  livre com RPE.
- `TodayExplanationLoadTest` (2): explicação declara a carga subjetiva, o dado
  ausente e o título de `R-LOAD-04`; não declara quando a carga é objetiva.
- `check`, `assembleDebug`, `spotlessCheck` e Kover verdes; 1.562 testes, 0
  falhas.

### Próximo passo

1. **FR-013 fechado** nas três fatias. P1-12 segue no ritmo do usuário; a
   validação em aparelho pode conferir a nota no card, o RPE no detalhe e o
   sheet após vincular uma corrida sem FC com RPE.
2. Backlog: T-04 (property tests), U-01..U-04, N-05 e a relação taper ×
   deload/periodização (exige ADR próprio).

## Sessão 2026-11-13 — FR-013 fatia 2: coleção de RPE e wiring da carga

**Objetivo:** fechar o laço do sRPE no app — coletar o esforço percebido no
fechamento com corrida vinculada e fazer as execuções persistidas alimentarem a
série de carga em todas as telas.

### Concluído

- **Coleção (D2/D9):** o diálogo "Concluir treino" mostra "Como foi o esforço?
  (opcional)" quando uma corrida é selecionada, com chips 1–10, seleção
  desmarcável e copy sem culpa ("se não souber, deixe em branco"). O valor vai
  ao `CompleteSessionRequest.rpe` e é persistido em `session_executions.rpe`
  (coluna existente no schema v17 — **nenhuma migração**); valores fora de 1–10
  são rejeitados no caso de uso.
- **Wiring (`TrainingSignals`):** `buildLoadSnapshot` recebe as execuções e
  traduz RPE em `LoadExecution` — data do início da corrida ou do
  `plannedSessionId` (manual) — e usa o log mais recente como
  `lastSubjectiveLogAt`, aquecendo a fonte mesmo sem importação.
- **Fonte única de sinais:** novo `TrainingSignalSource` (check-in, métricas,
  atividades e execuções) usado por Hoje, Tendências, tutorial e
  replanejamento; a série de carga é a mesma em todas as telas, sem cada uma
  montar a sua. O detekt apontou o limite de parâmetros e a consolidação
  resolveu o gate sem supressão nem baseline novo.
- **Repositório:** `observeAll()` para o fluxo reativo do Hoje e `rpe` opcional
  em `recordActivityExecution`.

### Testes (TDD)

- `TrainingSignalsTest` (5): manual vira SRPE; corrida com FC mantém TRIMP e
  ignora o RPE; corrida sem métrica objetiva usa o RPE; log recente mantém a
  fonte fresca; execução sem RPE não cria carga.
- `CompleteSessionTest` (+2): RPE opcional persistido no vínculo e valor
  inválido rejeitado; `SessionExecutionRepositoryTest` (+1): RPE persistido e
  `observeAll()` o expõe; `TodayPlanTest` (+1): campo opcional envia o valor.
- Cobertura mantida nos gates: `core:domain` 97,56% de linhas, `core:data` e
  `:app` acima dos pisos; `check`, `assembleDebug` e `spotlessCheck` verdes.

### Próximo passo

1. **Fatia 3 — UI/copy:** nota "carga estimada pelo esforço que você sentiu" no
   card de carga, RPE no detalhe da atividade e `R-LOAD-04` no sheet de
   explicação. *(Concluída na sessão seguinte.)*
2. P1-12 segue no ritmo do usuário; a validação em aparelho agora pode cobrir
   "vincular corrida sem FC + registrar RPE" e conferir o card de carga.

## Sessão 2026-11-13 — FR-013 fatia 1: motor de carga com sRPE (ADR 0039)

**Objetivo:** implementar a fatia 1 do FR-013 aprovado — sRPE de Foster como
terceiro nível de carga em `core:domain`, TDD, com a trava objetiva do D5.

### Concluído

- **ADR 0039** escrito e registrado no `DECISIONS.md`: contexto, restrições,
  decisão (3 níveis, fonte dual, assimetria objetiva × subjetiva), alternativas,
  matriz de testes e riscos.
- **Motor de carga (`TrainingLoadEngine`):** `LoadMetric.SRPE`;
  `LoadExecution(date, durationMin, rpe)` como nova entrada de
  `calculate(..., executions = emptyList())`; terceiro nível em `estimate()`
  usando `srpe()` — só quando nem TRIMP nem rTSS aplicam, nunca somando
  (`R-LOAD-01`); frescor dual em `ActivitySourceStatus` (`lastSubjectiveLogAt`,
  teto de 14 dias); `LoadSnapshot.subjectiveDaysInWindow` (default 0),
  `objectiveDaysWithLoad` e `objectiveDataState`.
- **Trava objetiva (D5):** `WeeklyPlanGenerator` e `DailyPrescriptionEngine`
  usam `objectiveDataState == KNOWN` como `loadTrusted` para qualidade,
  `VolumeGates.loadKnown` e confiança; ACWR/guardrails de redução continuam
  lendo a série completa (sRPE alto reduz, nunca acelera). Novo rationale
  "carga recente vem do esforço percebido" e citação de `R-LOAD-04`
  (`EV-FOSTER-2001`) quando a carga é conhecida mas só-subjetiva.
- **Versões:** `daily-prescription-v5` e `weekly-plan-v5`; schema v17, sem
  migração; nenhuma dependência nova.
- **Docs:** `SPORTS_SCIENCE` §6.1/§8.3/tabela de regras, `DATA_MODEL` §3.9,
  `ROADMAP` 1.40, `DECISIONS` 1.22.

### Testes (TDD)

- Vermelho→verde em quatro ondas: `TrainingLoadEngineSrpeTest` (7 testes:
  3º nível, soma no dia, dia subjetivo não bloqueado por atividade sem
  métrica, fração subjetiva declarada, espelhamento sem dias subjetivos,
  frescor dual em dois cenários); `WeeklyPlanGeneratorTest` (carga
  só-subjetiva mantém 120 min sem +6%, qualidade bloqueada citando o esforço
  percebido e `R-LOAD-04`); `DailyPrescriptionEngineTest` (qualidade planejada
  com carga só-subjetiva vira fácil citando `R-LOAD-04`; dia fácil cita a
  regra); `ExplanationCatalogTest` (`R-LOAD-04` catalogada).

### Evidências

- `./gradlew check :app:assembleDebug spotlessCheck` verde (Detekt, Kover e
  fuzz inclusos); `koverVerify` verde. Nenhum dado real no diff; nenhuma
  migração.

### Próximo passo

1. **Fatia 2:** RPE opcional no fechamento com corrida vinculada + wiring de
   `SessionExecution`/executions no `buildLoadSnapshot` (`TrainingSignals.kt`).
   *(Concluída na sessão seguinte.)*
2. **Fatia 3:** UI/copy — nota no card de carga, RPE no detalhe, `R-LOAD-04`
   no sheet de explicação.
3. P1-12 segue no ritmo do usuário; validação em aparelho do novo texto de
   bloqueio acontece naturalmente no uso real.

## Sessão 2026-11-13 — FR-013: desenho da carga subjetiva (sRPE), sem código

**Objetivo:** preparar a decisão de engenharia do FR-013 antes de implementar —
o plano do ciclo 2 exige desenho próprio para integrar sRPE à entrada de carga,
e a implementação às cegas repetiria correções como BUG-08.

### Concluído

- **Documento de decisões:** [`docs/PLANO_FR013_SRPE_CARGA_SUBJETIVA.md`](PLANO_FR013_SRPE_CARGA_SUBJETIVA.md)
  com 9 decisões (D1–D9), cada uma com opções, consequência explícita e
  recomendação, prontas para a aprovação do usuário 0.
- **Diagnóstico verificado no código:** `srpe()` existe e é testada mas não é
  alimentada; o motor de carga só usa corridas importadas (`TRIMP`/`rTSS`);
  execuções manuais não entram em `LoadActivity`; frescor é só de importação;
  `session_executions.rpe` já existe no schema v17 — **nenhuma migração**.
- **Assimetria central proposta:** sRPE pode *reduzir* carga (guardrails,
  ACWR alto) e **nunca liberar aumento** — a trava de volume +6% do ADR 0038
  passa a exigir carga objetiva conhecida. Prontidão e evidência forte de
  progressão permanecem intocadas.
- **Efeitos mapeados:** R-LOAD-04 nova no catálogo, `daily-prescription-v5`,
  fonte dual de frescor (importação ou execução com RPE, teto de 14 dias),
  fração subjetiva exposta no snapshot, implementação em 3 fatias.

### Evidências

- Nenhum código mudou; nenhum teste rodou. Docs: ROADMAP (seção FR-013
  proposta) e PROGRESS atualizados. Schema v17, nenhum dado real no diff.

### Próximo passo

1. Aprovar (ou ajustar) as decisões D1–D9 de FR-013 em
   `docs/PLANO_FR013_SRPE_CARGA_SUBJETIVA.md`; com aprovação, abrir o ADR e
   implementar a fatia 1 (motor, TDD em `core:domain`).
2. Fechar P1-12 (4 semanas de uso real) e as validações manuais pendentes.
3. Backlog: T-04 (property tests), U-01..U-04, N-05 e a relação taper ×
   deload/periodização (exige ADR próprio).

## Sessão 2026-11-13 — T-02/T-03/T-05: gates de build

**Objetivo:** preparar o build para o período de uso real (P1-12) sem mudar
comportamento do app: análise estática bloqueante, gate de cobertura nos módulos
Android e robustez do parser contra entradas hostis.

### Concluído

- **Detekt (T-02):** plugin 1.23.8 aplicado nos 5 módulos, `config/detekt/detekt.yml`
  compartilhado e `maxIssues: 0`. Baselines por módulo congelam a dívida atual
  (`:app` 39, `core:domain` 36, `core:data` 13; `designsystem` e `model` sem achados).
  O gate cobre só `src/main`; config ajustado: regras de assinatura ignoram
  `@Composable`, `MagicNumber` e `MatchingDeclarationName` desligados,
  `TooGenericExceptionCaught` permite os nomes de catch da convenção de borda
  (`e`/`error`/`expected`/`_`) e `SwallowedException` segue ativa.
- **Kover nos módulos Android (T-03):** plugin aplicado em `core:data` e `:app`
  com `koverVerify` no `check`, mesmo padrão de `core:domain`. Gates fixados no
  valor medido na introdução — `core:data` ≥ 85% linhas (85,15%), `:app` ≥ 78%
  (78,44%) — com política de subir, nunca baixar.
- **Fuzz leve do FIT (T-05):** `FitParserFuzzTest` com 4 testes e sem dependência
  externa. Mutações determinísticas sobre os 4 fixtures reais sanitizados
  (150 seeds × truncamento/flips/substituição/inserção/duplicação/zeramento),
  200 rodadas de lixo aleatório, prefixos do header de 1 a 15 bytes e um teste de
  determinismo (parse duas vezes → mesma classe de resultado). Contrato verificado:
  qualquer entrada produz resultado ou `FitParseException` com código; nenhuma
  outra exceção escapa. Falhou zero rodadas — o parser passou no fuzz de primeira.

### Evidências

- `./gradlew check :app:assembleDebug` — verde com os três gates ativos
  (detekt × 5 módulos, koverVerify × 3 módulos, parser FIT 93,01% branches).
- **1.538 testes**, 0 falhas e 0 skipped (726 `:app`, 167 `core:data`,
  605 `core:domain`, 40 `core:model`); +4 testes de fuzz.
- `spotlessCheck` verde; schema permanece **v17**; nenhuma migração; nenhum dado
  real no diff. Goldens não rodados nesta sessão (nenhuma mudança de UI).

### Decisões e observações

- **Gates no valor medido, não em promessas:** 85% e 78% refletem a cobertura
  real do dia; a meta sobe conforme o código melhora e nunca cai — o gate bloqueia
  regressão, não exige testes retroativos.
- **Testes fora do detekt:** testes longos são normais e o review já os cobre;
  incluir `src/test` geraria ruído (40 dos achados iniciais eram de teste) sem
  proteger mais.
- **Fuzz determinístico, não dependência nova:** Kotest/prophecy ficariam pesados
  para o objetivo; seeds fixas garantem reprodução em qualquer máquina e no CI,
  e a mensagem de falha carrega fixture+seed para reproduzir.
- **Baseline é dívida visível, não perdão:** as 88 entradas existentes são o
  inventário do que o Detekt considera suspeito hoje; novas violações falham o
  build na hora.

### Próximo passo

1. Fechar P1-12 (4 semanas de uso real) e as validações manuais pendentes.
2. Desenho do FR-013 (RPE/sRPE) quando ~2 semanas de dados reais existirem.
3. Backlog: T-04 (property tests), U-01..U-04, N-05 e a relação taper ×
   deload/periodização (exige ADR próprio).

### Próximo passo

1. Aprovar (ou ajustar) as decisões D1–D9 de FR-013 em
   `docs/PLANO_FR013_SRPE_CARGA_SUBJETIVA.md`; com aprovação, abrir o ADR e
   implementar a fatia 1 (motor, TDD em `core:domain`).
2. Fechar P1-12 (4 semanas de uso real) e as validações manuais pendentes.
3. Backlog: T-04 (property tests), U-01..U-04, N-05 e a relação taper ×
   deload/periodização (exige ADR próprio).

## Sessão 2026-11-13 — Limite de 2 treinos fortes no plano

**Objetivo:** fechar a pendência exibida do P1-05 — a regra de no máximo 2 treinos fortes por
semana (`R-PLAN-02`) já era validada pelo gerador, pelo replanejador e pela troca, e o sheet
“Por que este plano?” sempre a citou; faltava a superfície no card do plano do Hoje.

### Concluído

- **UI:** `PlanWeekCard` mostra “Dois treinos fortes é o máximo desta semana.” quando
  `plan.qualityCount >= 2`, com testTag `plan-quality-cap-note`, no mesmo padrão das notas de
  confiança baixa e de `R-PLAN-11`. Abaixo do teto, nada aparece — o rationale da semana já
  explica por que há menos (progressão, dados ausentes ou guardrail).
- **Sem mudança de domínio:** a regra, o catálogo e o sheet já existiam; a UI só lê
  `qualityCount`, que já é exposto pelo plano (o sheet usa o mesmo campo para citar o
  histórico de conclusão). Sem migração, sem dependência nova, schema permanece v17.
- **Testes:** +2 em `TodayPlanTest` — nota visível com 2 qualidades e ausente abaixo do teto
  (TDD: ambos escritos antes do código, o primeiro falhou sem a nota).

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint e Kover).
- `./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"` — verde, 66 goldens, nenhum
  regravado (o plano dos screenshots usa `qualityCount = 1` e o estado demo não tem plano).
- 33 testes no `TodayPlanTest`, 0 falhas.

### Decisões e observações

- **Só no teto:** mostrar o limite em toda semana seria ruído; a semana com 1 treino forte
  já explica por que não liberou o segundo. O aviso existe para antecipar “por que não um
  terceiro?” — a mesma pergunta que `SessionSwapper` responde com a mesma regra.
- **Sem “Z” nem ID técnico na superfície:** a copy usa a palavra da UI (“treino forte”) e o
  `ruleId` bruto continua visível apenas no sheet de explicação e em “Ver fontes”.

### Próximo passo

1. Validar em aparelho: gerar uma semana com 2 qualidades e conferir a nota no card do plano.
2. Fechar P1-12 (4 semanas de uso real) e as validações manuais pendentes.
3. Backlog: FR-013 (RPE/sRPE), T-02/T-03/T-04, U-01..U-04, N-05 e a relação taper ×
   deload/periodização (exige ADR próprio).

## Sessão 2026-11-12 — N-03: qualidade coerente no taper e na duração

**Objetivo:** fechar a última pendência do taper (N-03) e fazer a qualidade falar a verdade: o bloco descrito precisa caber na duração real, o taper/descarga só declara redução quando ela aconteceu, e o texto não pode exigir que o usuário conheça “tempo run”, “trote” ou zonas.

### Concluído

- **Domínio:** `WeeklyPlanGenerator` deriva a descrição da qualidade de `durationMin` em vez de repetir “20 min contínuos” ou “5×3 min” em qualquer sessão. No contínuo, 10 min de aquecimento, bloco de `duração − 15 min` e 5 min de desaquecimento; nos intervalos, 3 min fortes com 2 min leves, de 3 a 5 repetições, e o restante em ritmo leve. Nenhum texto promete mais trabalho do que cabe.
- **Taper e descarga:** o fator de volume já alcançava a qualidade; agora a sessão só diz “Semana de prova: bloco mais curto, mesmo esforço” (ou “menos repetições”) quando a duração realmente caiu. Uma qualidade de 25 min, que está no piso, não finge redução. O tipo, a zona e o esforço permanecem; `R-PLAN-05`/`R-PLAN-04` entram nas regras da sessão.
- **Comunicação:** o título do treino intermediário passou de “Tempo” para “Ritmo forte”; a pill do Hoje mostra “Forte · Z3–Z4”, com o rótulo simples antes do código de zona. O texto corrido abandonou “Z3–Z4”, “trote” e “VO2max”.
- **Esteira:** a opção ficou “Na esteira, se preferir: use inclinação de 5% a 10% em esforço 8 de 10 ou 9,7–10,0 km/h com inclinação de 1%”, com a velocidade calculada como antes.
- **Docs:** `SPORTS_SCIENCE` §8.4/§8.6/§8.8, `COMMUNICATION` §6.3/§6.14, `ROADMAP` (N-03 concluído) e `DECISIONS` (revisão 1.21).
- **Versão:** `WeeklyPlanGenerator.ENGINE_VERSION` → `weekly-plan-v4`; sem migração, schema ou dependência nova.
- **Testes:** +6 no `WeeklyPlanGeneratorTest` (25 min, 45 min, intervalos por duração, taper com redução, taper no piso sem redução, esteira com copy clara); 3 testes existentes atualizados para o novo título e a nova copy.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e build).
- **1.532 testes**, 0 falhas e 0 `@Ignore` (724 `:app`, 167 `core:data`, 601 `core:domain`, 40 `core:model`).
- `core:domain`: 97,55% de linhas (4.979/5.104), 81,07% de branches (3.761/4.639), 96,23% de instruções (34.410/35.759); parser FIT 93,01% de branches.
- Schema permanece **v17**; nenhuma migração, dependência nova ou dado real no diff.
- `:app:verifyRoborazziDebug --tests "*ScreenshotTest"` — verde (66 goldens). Quatro goldens de perfil (`profile-dark`, `profile-light`, `profile-race-dark`, `profile-race-light`) estavam defasados desde o BUG-08, ainda com a palavra “taper” no card de prova; foram regravados com a copy vigente. Nenhum golden de treino ou qualidade mudou.

### Decisões e observações

- **Piso de 25 min é honesto, não um bug:** a qualidade já está no mínimo; o app mantém o esforço e não inventa uma redução que não aconteceu.
- **Bloco derivado, não nova fisiologia:** 10 min de aquecimento, 5 min de desaquecimento e 3–5 repetições são convenção de produto derivada dos exemplos de `SPORTS_SCIENCE` §8.4; a zona e o pace/FC continuam os mesmos.
- **Título mais claro:** “Ritmo forte” substitui “Tempo” sem mudar o tipo `QUALITY` nem a lógica de troca, replanejamento ou adesão.
- **Sessões antigas preservadas:** planos persistidos mantêm o texto com que foram criados; a nova copy vale para novas gerações e revisões.
- **Notificação:** o rationale continua sendo o corpo do lembrete; a nota de taper/descarga é curta e só aparece quando há redução real.

### Próximo passo

1. Validar em aparelho: gerar uma semana com qualidade, abrir o lembrete e conferir a copy de 25/45 min e de semana de prova.
2. Fechar P1-12 (4 semanas de uso real) e as validações manuais pendentes.
3. Backlog: FR-013 (RPE/sRPE), T-02/T-03/T-04, U-01..U-04, N-05 e a relação taper × deload/periodização.

## Sessão 2026-11-12 — BUG-08: meta de prova sem data fala a verdade

**Objetivo:** manter a data de prova opcional, mas parar de desligar a redução de volume em silêncio; comunicar sem jargão (“taper” não é palavra de usuário).

### Concluído

- **Domínio:** `GoalType.isRace` em `core:model` substitui a lista privada do onboarding e alimenta o gerador; `WeeklyPlanGenerator` detecta meta de prova sem data (sem evento ativo) e emite `R-PLAN-11`, com rationale próprio — sem inventar data e sem alterar volume.
- **Explicação:** `R-PLAN-11` no catálogo (“Meta de prova sem data não reduz o volume antes da prova”); “Por que este plano?” lista “Data da prova” como dado ausente.
- **Hoje:** linha curta sob o título do plano (“Sua meta é uma prova sem data: a semana não tem redução antes da prova”).
- **Perfil:** o card de Objetivo avisa que sem data o app não sabe reduzir o volume e aponta o card de prova; quando há prova planejada, a nota explica que é ela que vale para o plano. A copy trocou “taper” por “redução de volume nas semanas anteriores” também no card de prova.
- **Testes:** +11 — 3 no gerador (`WeeklyPlanGeneratorTest`), 1 no catálogo, 1 em `AthleteProfileTest`, 2 em `TodayPlanTest`, 2 em `TodayExplanationPlanTest` (novo) e 2 em `ProfileScreenTest`; goldens não mudaram.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover, Roborazzi e build).
- **1.526 testes**, 0 falhas e 0 `@Ignore` (724 `:app`, 167 `core:data`, 595 `core:domain`, 40 `core:model`).
- `core:domain`: 97,58% de linhas, 81,13% de branches, 96,25% de instruções.
- Schema **v17**, sem migração, sem dependência nova e nenhum dado real no diff.

### Decisões e observações

- **Data opcional, consequência explícita:** exigir a data bloquearia quem ainda não marcou a prova; o valor está em dizer o que acontece, não em impedir (decisão do usuário 0).
- **`R-PLAN-11` LIMITED sem evidência:** é regra de transparência de produto, como `R-PRESC-04`/`R-RACE-04`; nenhuma alegação fisiológica.
- **Sem “taper”/“deload” na UI:** `COMMUNICATION.md` §6.3 já traduzia; a varredura agora não encontra o termo em `app/src/main`.
- **Só quando o objetivo viraria taper:** com evento planejado ou data preenchida, a nota não aparece — evita alarme falso.
- **Plano persistido mantém o que foi montado:** uma semana gerada antes desta versão só ganha `R-PLAN-11` e a linha no Hoje na próxima geração (ou numa revisão aceita); o aviso do Perfil já vale na hora.

### Próximo passo

1. Validar no aparelho: criar conta com meta 10 km sem data e conferir Perfil, plano do Hoje e “Por que este plano?”.
2. Backlog: N-03 (reconciliar taper com a evidência na documentação), T-02/T-03/T-04, FR-206, U-01..U-04 e N-05.
3. P1-12 fica para depois das 4 semanas de uso real, por decisão do usuário 0.

## Sessão 2026-11-12 — BUG-11: importação nunca fica presa

**Objetivo:** garantir que todo job de importação chegue a um estado terminal e que falhas permanentes não entrem em retry infinito, sem migração.

### Concluído

- **Job em uma única escrita:** `ImportService` grava o job já como `PARSING`; a segunda escrita, que podia falhar entre o `insert` e a flag e deixar a linha em `QUEUED`, foi removida.
- **Terminalidade garantida (`ImportJobGuard`):** qualquer `Throwable` que escape do pipeline depois da criação do job é registrado como `FAILED`/`STORAGE_ERROR` com mensagem honesta e o import retorna `Failed`; `CancellationException` continua propagando e a marcação é best effort (banco indisponível ⇒ o worker ainda reporta).
- **Falha antes do job:** se nem o insert do job acontecer, o import retorna `Failed` em vez de estourar para o WorkManager; nenhuma linha fantasma fica na lista.
- **Retry com limite (`ImportFailurePolicy`):** arquivo sumido, caminho inválido, acesso negado, erro de programação e `ImportStagingException` não são retentados; `IOException` transitória tenta até 3 vezes e depois desiste.
- **Feedback sem job:** a falha que ocorre antes da criação do job gera a notificação “Não foi possível importar” com a mesma copy do `ImportResult.Failed`; erro de notificação nunca transforma um import concluído em retry.
- **Reconciliação de processo morto:** `ActivityRepository` fecha jobs `QUEUED`/`PARSING` com mais de 1 h ao observar a lista (`ImportJobDao.failInterrupted`), cobrindo o caso em que o worker nem chega a rodar de novo.
- **Testes:** 18 novos — `ImportFailurePolicyTest` (8), `ImportWorkerTest` (4), `ImportJobGuardTest` (3), mais um em `ImportServiceTest`, um em `ActivityRepositoryTest` e um em `ImportNotificationTest`.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e build).
- **1.515 testes**, 0 falhas e 0 `@Ignore` (717 `:app`, 167 `core:data`, 592 `core:domain`, 39 `core:model`).
- `core:domain`: 97,57% de linhas, 81,08% de branches e 96,24% de instruções (inalterado; nenhum arquivo do domínio foi tocado).
- Schema permanece **v17**; nenhuma migração, dependência nova ou dado real no diff.

### Decisões e observações

- **Corte de 1 h:** um parse leva segundos; um job vivo termina bem antes do corte e a escrita terminal dele vence a reconciliação, então não há corrida.
- **Reconciliar em vez de apagar:** esconder o job sumiria com a trilha de auditoria; marcá-lo `FAILED` conta a verdade e explica o próximo passo.
- **Só `QUEUED`/`PARSING` na query:** um estado não-terminal novo, adicionado no futuro, não é reescrito por engano.
- **Terminalidade no serviço, não no worker:** o worker não conhece o id do job; a guarda vive onde o job existe.

### Próximo passo

1. Validar em aparelho: matar o app durante um import e reabrir a lista (job deve aparecer como “Falhou”, sem “Lendo” eterno).
2. Fechar P1-12 (4 semanas de uso real) e as validações manuais pendentes.
3. Backlog: N-03 (qualidade no taper), BUG-08 (meta de prova sem data), T-02/T-03/T-04, FR-206, U-01..U-04 e N-05.

## Sessão 2026-11-12 — FR-004 / N-07: progressão de volume a partir do realizado

**Objetivo:** trocar o plano estático por uma progressão conservadora que parte do volume
que o atleta já concluiu, aplica a faixa de 5–8% prometida por `R-PLAN-01` e mantém a
disponibilidade como teto — sem migração, dependência nova nem saltos quando a agenda muda.

### Concluído

- **ADR 0038:** base = maior volume **concluído com evidência forte** nas últimas 4 semanas
  completas; +6% (ponto médio da faixa) só quando a base é a semana imediatamente anterior
  com ≥ 80% concluído, prontidão verde, carga conhecida e ACWR 0,8–1,3; fora disso mantém,
  nunca reduz por semana fraca. Deload, taper, prova e recuperação nunca crescem.
- **Domínio:** `VolumeProgression`/`VolumeDecision`/`VolumeGates`/`VolumeGrowthBlock` puros;
  plano criado no meio da semana, deload, taper, prova e recuperação ficam fora da base;
  a disponibilidade continua sendo teto; `strongCompletionRatio` passou a ser compartilhado
  com a progressão de qualidade (sem duplicar a conta).
- **Gerador:** escala as sessões ao alvo, usa **menos dias** quando os pisos por tipo não
  cabem no volume demonstrado, recalcula a distância dos alvos depois da escala/taper/deload
  (corrige distância defasada), emite `R-PLAN-01`/`EV-GABBETT-2016` e escreve base, alvo e
  motivo no rationale; `ENGINE_VERSION` → `weekly-plan-v3`.
- **Replanejamento:** `recentWeeks` em `WeeklyPlanInput`/`ReplanInput`, incluído no
  `inputsHash`; a regra “não repor carga” continua impedindo aumento no meio da semana.
- **App:** `TodayViewModel`, `TutorialViewModel` e `ReplanContextBuilder` leem até quatro
  semanas anteriores do repositório; `WorkoutRecommender` deixa de citar `R-PLAN-01` para
  “sem disponibilidade” e passa a citar `R-DATA-01`; catálogo corrigido.
- **Docs:** `SPORTS_SCIENCE` §8.3/§8.7/§14, `DECISIONS`, `ROADMAP` 1.34, PRD FR-004/N-07,
  `TESTING` e `README`.
- **Testes:** +13 `VolumeProgressionTest`, +11 `WeeklyPlanGeneratorTest`, +2 `PlanReplannerTest`,
  +1 `TodayViewModelPersistTest` e +1 `EvaluateReplanTest`; a fixture do
  `DailyPrescriptionEngineTest` deixou de depender do histórico de volume.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e build).
- **1.497 testes**, 0 falhas e 0 `@Ignore` (704 `:app`, 162 `core:data`, 592 `core:domain`, 39 `core:model`).
- `core:domain`: 97,57% de linhas (4.943/5.066), 81,08% de branches (3.719/4.587),
  96,24% de instruções (34.133/35.467); parser FIT 93,01% de branches.
- Schema permanece **v17**; nenhuma dependência nova; nenhum dado real no diff.
- Goldens inalterados: os estados de screenshot são estáticos e não carregam histórico.
- **Flakiness observada:** uma execução completa falhou em `MetricsImportViewModelTest`
  (`TimeoutCancellationException` de 30 s), a mesma família já registrada no D6-B; passou
  isolada e na execução seguinte, sem relação com o diff.

### Decisões e observações

- **Base é o concluído, não o planejado:** um plano de 171 min com 50% de conclusão não
  prova 171 min de capacidade. Só `ACTIVITY`/`GUIDED` contam (ADR 0024).
- **+6% em vez de faixa:** um único número determinístico no meio da faixa de 5–8% evita
  média inventada e mantém o golden estável.
- **Semana fraca mantém:** reduzir o plano inteiro por uma falha seria punição sem
  evidência; a prescrição do dia e os guardrails já reduzem a dose.
- **Menos dias quando necessário:** com base de 120 min e agenda 6×60, o plano usa 5 dias
  (~126 min) em vez de 6 sessões espremidas nos pisos. O rationale explica a escolha.
- **`R-PLAN-01` volta a significar a regra 5–8%** e passa a ser emitida; o ADR 0010 mantém
  a disponibilidade como teto, mas a parte de volume foi substituída por este ADR.
- **Distância alvo recalculada:** a escala de volume (e o taper/deload já existente)
  mudava a duração sem atualizar `targets.distanceKm`; agora o alvo acompanha a duração.

### Próximo passo

1. Validar em aparelho com os dados reais do usuário 0 (semanas reais, agenda alterada e
   semana fraca) e confirmar que o volume não salta.
2. Fechar P1-12 (4 semanas de uso real) e as validações manuais pendentes.
3. Backlog: N-03 (qualidade no taper), BUG-08 (meta de prova sem data), BUG-11 (import
   travado), T-02/T-03/T-04, FR-206, U-01..U-04 e N-05.

## Sessão 2026-11-12 — Gate visual: gráficos Vico síncronos

**Objetivo:** eliminar o flake residual do gate de goldens, em que um gráfico saía com eixos e legendas mas sem a série, trocando de gráfico entre execuções e podendo gravar um golden vazio.

### Concluído

- **Reprodução:** com o gate completo sob carga de CPU, **2 de 5** execuções falharam (`healthChartsDark`, `healthRecoveryChartsDark`). O diff confirmou eixos desenhados e a camada de linha/área ausente. Esperas de 1–4 s, avanço de frames e drenagem do main looper/clock do Robolectric não eliminaram o problema.
- **Causa:** `CartesianChartModelProducer.runTransaction` aplica o modelo fora do dispatcher de composição. O `mc-chart-ready` marcava “transação concluída”, não “série pintada”; o Roborazzi podia capturar o frame anterior.
- **Correção:** `McLineChart`/`McBarChart` montam `CartesianChartModel` manual com `LineCartesianLayerModel.build`/`ColumnCartesianLayerModel.build` e passam `model` ao `CartesianChartHost`, caminho que o Vico renderiza sincronamente. Saíram o producer, o `LaunchedEffect` e o estado `isReady`; `mc-chart-ready` existe desde a primeira composição e não há mais `mc-chart-loading`.
- **Regressão:** `ChartRenderTest` compõe linha e barra com uma cor exclusiva e exige >20 pixels dessa cor após `waitForIdle`, travando tanto um retorno ao caminho assíncrono quanto um golden silenciosamente vazio.
- **Sem mudança visual:** os 66 goldens passaram sem regravação; nenhum dado real, schema, migração ou dependência nova.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e build).
- `./gradlew :core:domain:koverVerify` — verde; parser FIT **93,01%** de branches (572/615).
- **5 execuções completas** de `:app:verifyRoborazziDebug --tests "*ScreenshotTest"` com carga de CPU — **5 verdes**, 66 goldens, nenhum regravado. Antes da correção: 2 falhas em 5.
- **1.469 testes**, 0 falhas e 0 `@Ignore` (702 `:app`, 162 `core:data`, 566 `core:domain`, 39 `core:model`).
- `core:domain`: 97,56% de linhas (4.762/4.881), 81,13% de branches (3.582/4.415), 96,23% de instruções (32.952/34.244).

### Decisões e observações

- **Modelo síncrono em vez de seam de teste:** o caminho manual é documentado pelo Vico e usado nos testes de screenshot dele. Os gráficos são pequenos e estáticos, o `remember` evita reconstrução e as animações já estavam desligadas; não foi preciso bifurcar produção e teste.
- **Tag de carregamento removida:** não existe mais estado assíncrono de modelo. Testes que esperam `mc-chart-ready` continuam válidos; a checagem de ausência de `mc-chart-loading` deixou de fazer sentido e foi removida.
- **`captureStableScreenshot` mantido:** a espera por quadros idênticos segue protegendo fontes, imagens e conteúdo assíncrono do restante da tela, não mais o Vico.

### Próximo passo

1. Validar C3-07 no aparelho (concluir prova, janela, sugestão e undo).
2. Fechar P1-12 (4 semanas de uso real) e as validações manuais pendentes.
3. Backlog: N-03 (reconciliar taper com a evidência), T-02/T-03/T-04, FR-206, U-01..U-04 e N-05.

## Sessão 2026-11-12 — C3-07: recuperação pós-prova (FR-207)

**Objetivo:** fechar o ciclo da prova — depois de concluir o evento, o app encerra os dias restantes da semana da prova e aplica uma janela de recuperação por distância, sem prescrever treino forte ou longão, sem reescrever histórico e sem migração. Decisões D1–D6 aprovadas pelo usuário 0 e registradas no [ADR 0037](adr/0037-post-race-recovery.md).

### Concluído

- **ADR 0037:** janela **2/3/5/10 dias** (5k/10k/meia/maratona), sessões curtas e fáceis, tetos de **30 min → 45/60 min**, superfícies Hoje/Plano/Perfil, `R-RACE-04` **LIMITED sem `evidenceId`** e sugestão de revisão com aceite.
- **Domínio:** `CompletedRace`/`RecoveryWindow` puros, com `dayNumber`, `isActive`, `allowsQuality`, `allowsLongRun`, `maxSessionMinutes`, `blocks`, `active`/`latest` e `intersects`; âncora em `targetDate` (nunca `resolvedAt`).
- **Gerador:** dias de recuperação não são candidatos a `QUALITY`; o longão é deslocado ou omitido; `EASY` recebe o teto e o título “Recuperação: fácil e curto”; rationale e plano citam `R-RACE-04`; `ENGINE_VERSION` → `weekly-plan-v2`.
- **Prescrição:** defesa em profundidade com `DOWNGRADE` de `QUALITY`/`LONG` e `REDUCE` de `EASY` acima do teto, sem tocar `DONE`/`CLOSED`; o hash de inputs inclui a janela ativa; `ENGINE_VERSION` → `daily-prescription-v4`.
- **Replanejador:** recebe a janela, valida a semana mesclada, não repõe carga e cria `ReplanCause`/`ReplanTrigger.RACE_COMPLETED` quando a semana persistida ainda viola a recuperação; `ReplanSuggestion.recoveryEventId` permite lembrar a recusa por semana+evento.
- **Troca:** `SessionSwapper` recusa dias de recuperação.
- **App:** `TodayViewModel` e `ReplanContextBuilder` derivam a janela dos eventos `COMPLETED`; `GetTodayPrescription`/`GetTodayDecision` transportam; Hoje mostra “Recuperação após a prova · dia N de M · até dd/mm”, o Plano ganha a pill “Recuperação” e o Perfil mostra “Recuperação até dd/mm”.
- **Copy:** `COMMUNICATION.md` §6.13; `ExplanationCatalog` com `R-RACE-04`; nenhum ID técnico na superfície comum.
- **Docs:** `SPORTS_SCIENCE` §8.10/§14 reescritos para o comportamento real, `DECISIONS` 1.18, `ROADMAP` 1.32, `PRD_COACH_CORRIDA` (BUG-05) e `PRD` v0.2.
- **Testes:** +11 `RecoveryWindowTest`, +4 `WeeklyPlanGeneratorTest` (bloqueio, fases, semana inteira, retorno ao normal), +6 `DailyPrescriptionEngineTest` (qualidade, fácil acima do teto, longão, dentro do teto, fora da janela, `DONE` intacto), +3 `PlanReplannerTest` (sugestão, semana compatível, janela encerrada), +3 `TodayRecoveryTest` (estado, ausência, linha no card) e +1 `ReplanSuggestionStoreTest`.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint e Kover).
- **1.467 testes**, 0 falhas e 0 `@Ignore` (700 `:app`, 162 `core:data`, 566 `core:domain`, 39 `core:model`).
- `core:domain`: 97,56% de linhas (4.762/4.881), 81,13% de branches (3.582/4.415), 96,23% de instruções (32.952/34.244).
- Schema permanece **v17**; nenhuma dependência nova; nenhum dado real no diff.
- `:app:verifyRoborazziDebug --tests "*ScreenshotTest"` — **verde na execução final** (66 goldens). Durante a sessão o flake de Vico apareceu em `health-recovery-dark`/`health-charts-dark`/`trends-volume-dark` em execuções diferentes, sempre com o canvas do gráfico vazio e o resto do card idêntico; esperas de 2 s e 4 s não o eliminaram, nenhum golden foi regravado e a constante voltou para 1 s. O item segue no backlog de estabilização.
- Goldens existentes não mudaram: a recuperação só aparece quando existe prova concluída e o estado de demo não tem janela.

### Decisões e observações

- **Janela mais leve que o texto anterior:** 2/3/5/10 foi escolha explícita do usuário 0; `SPORTS_SCIENCE` §8.10 deixou de prometer “mínimo 3 dias” e passou a descrever a tabela real, mantendo `LIMITED`.
- **Sem `WorkoutType.RECOVERY`:** recuperação é estado de calendário, não treino novo; o dia continua `EASY`, preservando troca, matcher, adesão e alvos.
- **Sem migração:** a janela é derivada de `status`/`targetDate`; o undo da auto-conclusão só volta o evento e a janela desaparece. `CANCELLED`/`NO_SHOW` e meta legada não geram janela.
- **Sugestão, nunca automática:** o replanejador só sugere quando a semana persistida ainda tem forte/longão ou duração acima do teto na janela; a recusa fica em SharedPreferences e não volta todo dia.
- **Fim da janela no meio da semana:** a semana termina conservadora; o app não aumenta carga no meio da semana (ADR 0028).

### Próximo passo

1. Validar em aparelho: concluir uma prova, ver a janela no Hoje/Plano/Perfil, aceitar/recusar a sugestão e testar o undo.
2. Fechar P1-12 (4 semanas de uso real) e as validações manuais pendentes.
3. Backlog: FR-206 (longão por fração), N-03 (duração da qualidade no taper), T-02/T-03/T-04, flake de Vico e U-01..U-04.

## Sessão 2026-11-11 — D6-B: previsão de prova por VDOT/Riegel

**Objetivo:** entregar a previsão de tempo de prova prometida pelo ADR 0032 (D6-B) a partir do VDOT calibrado, com faixa, confiança, proveniência e ausência explícita — sem virar prescrição, garantia ou mudança de plano. Decisões P1–P7 aprovadas pelo usuário 0 e registradas no [ADR 0036](adr/0036-race-time-prediction-vdot-riegel.md).

### Concluído

- **Modelo e dados:** `VdotSource` (`PERFORMANCE`/`TRAINING_ESTIMATE`) e proveniência no `AthleteProfile` (`vdotCalibratedAt`, distância/duração da performance de referência). Room 17 com colunas nullable; migração 16→17 testada preservando perfil legado com proveniência `NULL`; export JSON inclui os campos.
- **Domínio:** `RaceTimePredictor` puro. Prevê o tempo invertendo a equação de Daniels por busca binária monotônica; faixa ±3% (Tier A) e ±5% (Tier B); Riegel (`T^1,06`) apenas como checagem de faixa em 5k–meia a partir de performance de referência Tier A; sem VDOT, confiança baixa, calibração vencida (>56 dias) ou sem data → `Unavailable` com motivo, nunca número.
- **App:** `CalibrationViewModel.save()` grava origem/data (e a performance de referência no Tier A); Perfil e Hoje montam a previsão a partir do perfil; `RacePredictionBlock` mostra tempo, faixa, confiança, fonte e “não prescrição nem garantia”, sem IDs técnicos. O bloco só aparece em evento `PLANNED` e não toca plano, prescrição, briefing ou troca.
- **Catálogo:** `R-RACE-03` e `EV-RIEGEL-1981` registrados.
- **Testes:** +11 no `RaceTimePredictionTest` (inversão 5k/10k/meia/maratona, faixas, Riegel, limites, ausência), +1 na migração 16→17, proveniência no `CalibrationViewModelTest`, bloco de previsão no Perfil/Hoje e 5 goldens regravados (`profile-race-{dark,light}`, `today-race-{dark,light,narrow-dark}`).

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint e Kover).
- `./gradlew koverVerify` — verde; parser FIT 93,01% de branches.
- `./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"` — verde (66 testes de golden).
- **1.440 testes**, 0 falhas e 0 `@Ignore` (696 `:app`, 162 `core:data`, 543 `core:domain`, 39 `core:model`).
- `core:domain`: 97,62% de linhas (4.632/4.745), 80,94% de branches (3.426/4.233), 96,24% de instruções (32.026/33.278).
- Schema v17; nenhuma dependência nova e nenhum dado real no diff.
- **Migração real no aparelho:** o APK do D6-B foi instalado por cima da build anterior; o banco migrou para v17 e preservou 1 perfil, 6 atividades, 38 dias de métricas, 9 check-ins e 1 prova. O perfil já tinha o VDOT 30,6 salvo pela build anterior (fatia 2), sem proveniência; por isso o card de prova mostra “sem previsão” até recalibrar — exatamente a regra de legado do ADR 0036.
- **Flakiness observada:** `MetricsImportViewModelTest` estourou o timeout de 30 s numa execução completa e passou isolado; é a mesma família já registrada, sem relação com o D6-B.

### Decisões e observações

- **VDOT como método principal:** a inversão de Daniels reaproveita as fórmulas já testadas e mantém o resultado coerente com a calibração; Riegel entra só como segundo limite de faixa, sem pesos inventados.
- **Riegel limitado:** 5k–meia e referência entre 5k e meia. Maratona não é extrapolada de referência curta; a previsão de maratona usa apenas o VDOT.
- **Proveniência obrigatória:** sem origem/data, o app mostra “sem previsão” em vez de assumir confiança. Isso protege o perfil legado (VDOT antigo) até recalibrar.
- **Sem contaminação:** a previsão é um objeto de UI; testes de independência de plano/prescrição continuam valendo e nenhum motor de treino a lê.

### Próximo passo

1. Recalibrar no aparelho (salvar a estimativa ou uma prova/TT) para registrar a proveniência e ver a previsão no card da prova.
2. Manter a regressão pace×FC (ADR 0035 §4) e a validação de previsões futuras no backlog.
3. Revisar a faixa de Riegel para meia se houver dados reais suficientes; hoje é apenas checagem.

## Sessão 2026-11-11 — BUG-06: validação da estimativa Tier B em dados reais

**Objetivo:** comparar a estimativa Tier B do app com o VDOT de prova conhecido do usuário 0, usando os treinos reais já importados no aparelho, sem alterar a regra nem salvar nada no perfil.

### Resultado da comparação

| Origem | VDOT | Pace de limiar | LTHR |
|---|---|---|---|
| Estimativa Tier B (6 treinos elegíveis) | 30,6 | 6:18/km | 168 bpm |
| Referência de prova (5k ~31 min) | 29,63 | 6:28/km | — |
| Calibração salva no perfil | 27,09 | 6:56/km | 163 bpm |

- A estimativa ficou **3,3% acima do VDOT de prova** e **10 s/km mais rápida** no pace de limiar — dentro da confiança média e da confirmação explícita previstas no ADR 0035.
- A calibração salva (27,09 / 6:56) coincide com a aplicação da fórmula de performance a um treino de 34 min, não com a prova; ela é conservadora e não serve como referência de validação.
- O candidato escolhido foi um treino forte de ~32 min com FC média a ~90% da máxima, não um teste controlado. A estimativa continuou plausível, mas confirma o risco já registrado no ADR 0035 §4: o “mais rápido” pode ser um esforço acima do limiar.
- A estimativa não foi salva; o perfil permanece com a calibração anterior.

### Conclusão

- **Validação aprovada** para a tolerância de uma estimativa de confiança média: o número não é inventado, fica próximo da prova e é conservador o suficiente para não justificar uma mudança de método agora.
- O viés residual (esforço forte tratado como limiar, sem samples para detectar intervalados) continua documentado como limitação, não como bug.
- Nenhuma mudança de código, teste, schema ou dependência nesta validação.

### Próximo passo

1. D6-B (previsão VDOT/Riegel): [ADR 0036](../adr/0036-race-time-prediction-vdot-riegel.md) proposto em 11/11/2026; aguarda aprovação das decisões P1–P7 (proveniência/Room 17, uso do Riegel e faixas) antes do código.
2. Manter a regressão pace×FC como evolução futura (ADR 0035 §4).

## Sessão 2026-11-11 — BUG-06 fatia 2: estimativa Tier B chega à tela

**Objetivo:** ligar a estimativa Tier B do domínio (ADR 0035) aos treinos reais do usuário, com uma ação explícita e copy honesta na calibração — sem depender de uma prova recente e sem aplicar números sem confirmação.

### Concluído

- **Fonte única:** `recentEffortActivities` filtra FC + pace + ≤ 56 dias uma vez; `recentEffortCount` e `toCalibrationEfforts` derivam da mesma lista. `CalibrationUiState.trainingEfforts` guarda os esforços e `recentEfforts` é a contagem derivada, então o contador e a estimativa não divergem.
- **Mapeamento:** cada `ActivitySummary` vira `CalibrationPerformance` com distância, duração, data local e FC média; resumo sem distância positiva é descartado em vez de virar zero.
- **ViewModel:** `calculate()` usa a lista para `CalibrationInput.trainingEfforts` e `recentActivitiesWithHeartRateAndPace = trainingEfforts.size`; `estimateFromTraining()` calcula o Tier B com `performance = null` usando os mesmos esforços.
- **UI:** botão secundário “Estimar pelos meus treinos” aparece só com ≥ 3 esforços recentes (`CalibrationCalculator.MIN_TIER_B_EFFORTS`), com a explicação de que a estimativa usa o melhor treino sustentado de 20–35 min. O resultado Tier B estimado é rotulado “ESTIMATIVA PELOS SEUS TREINOS” e ganha a copy “Estimativa pelo seu melhor treino sustentado; confirme com um teste de 30 min.”; Tier B sem números usa “TREINOS RECENTES SEM ESTIMATIVA”. Nenhum `R-`/`EV-` na superfície.
- **Testes:** +3 no `CalibrationViewModelTest` (mapeamento + estimativa, gate honesto com 2 esforços e salvamento do Tier B no perfil), +4 no `CalibrationScreenTest` (ação só com esforços suficientes, copy sem IDs e rótulo sem números), +1 no `CalibrationFormTest` (distância zero descartada) e +2 goldens (`calibration-tier-b-dark/light`); os goldens dark/light existentes foram regravados pela copy e pelo botão novos.
- **Doc extra:** `TESTING.md` atualizado com os 66 goldens (inclui `onboarding-goal-dark`, que faltava na tabela).

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint e Kover).
- `./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"` — calibração verde; `health-recovery-dark` saiu com o gráfico Vico em branco numa execução sob carga e passou isolado, a mesma flakiness visual já registrada e sem relação com o diff.
- **1.424 testes**, 0 falhas e 0 `@Ignore` (692 `:app`, 161 `core:data`, 532 `core:domain`, 39 `core:model`).
- `core:domain`: 97,65% de linhas (4.536/4.645), 81,43% de branches (3.355/4.120), 96,31% de instruções (31.402/32.606); parser FIT 93,01% de branches.
- Nenhuma migração, dependência nova, mudança de schema ou dado real no diff. Schema permanece v16.

### Decisões e observações

- **Ação explícita em vez de estimar ao abrir:** a tela continua com “Calcular” para prova/teste; a estimativa por treinos vira um segundo botão, visível só quando o gate permite. Calcular ao abrir pareceria resultado já aplicado e misturaria os dois caminhos.
- **Botão escondido com menos de 3 esforços:** o domínio devolveria Tier C honestamente, mas oferecer uma ação que não pode estimar é pior UX; o contador segue visível e o teste de 30 min continua a recomendação.
- **Esteira incluída, caminhada não filtrada:** o app aceita esteira como modalidade e o filtro herdado (FC + pace + janela) não separa esporte; um treino de caminhada rápido pode entrar no melhor esforço. Fica registrado como limitação a revisar junto da regressão pace×FC (ADR 0035 §4).
- **Sem números sem evidência:** sem candidato de 20–35 min o Tier B permanece sem valores e com aviso; o salvamento só existe quando há pelo menos um valor estimado.

### Próximo passo

1. Validar em aparelho com os dados reais do usuário 0: comparar a estimativa Tier B com o VDOT de prova conhecido e revisar a janela 20–35 min se necessário.
2. D6-B (previsão VDOT/Riegel) exige ADR próprio antes do código.
3. Manter o flake de gráficos Vico no backlog de estabilização; nenhum assert foi reduzido.

## Sessão 2026-11-11 — BUG-06 fatia 1: Tier B estima pelo melhor esforço sustentado

**Objetivo:** dar à calibração Tier B o que o §4.2 promete — estimar pace de limiar, VDOT e LTHR a partir de treinos recentes com FC + pace, quando não há prova/TT — sem inventar número quando os dados não sustentam. Decisões D1–D7 aprovadas pelo usuário 0 e registradas no [ADR 0035](adr/0035-tier-b-calibration-estimates.md).

### Concluído

- **Domínio:** `CalibrationInput` ganhou `trainingEfforts: List<CalibrationPerformance>` (resumos; default vazio preserva o comportamento atual até o wiring do app). Com lista não vazia, o gate do Tier B deriva da própria lista (esforços com FC, ≤ 56 dias); sem lista, mantém o campo de contagem.
- **Algoritmo:** o melhor esforço sustentado — o mais rápido entre os de 20–35 min com FC; empate resolve pelo mais recente — estima o pace de limiar (pace médio do treino, direção conservadora por subestimar o limiar real). O VDOT é derivado assumindo o esforço como limiar (`VDOT = VO2(v) / 0,88`), coerente com `thresholdPaceForVdot`, com os limites 10–90. A LTHR vem da FC média do candidato apenas na janela 25–35 min (regra de LTHR intacta).
- **Honestidade:** sem candidato elegível → aviso novo `NO_SUSTAINED_EFFORT` e Tier B rotulado sem números; pace derivado fora dos limites do modelo → `EFFORT_PACE_OUT_OF_RANGE`, também sem números. Recomendação do teste de 30 min preservada.
- **Reuso:** a verificação de `MAX_HEART_RATE_INCONSISTENT` contra `maxHeartRateObserved` virou helper compartilhado entre Tier A e Tier B.
- **UI existente:** `CalibrationScreen.warningLabel` ganhou a copy das duas advertências novas (o `when` passou a exigir os ramos); nada mais mudou na tela.
- **Docs:** ADR 0035; `SPORTS_SCIENCE` §4.2 (linha do Tier B) e §4.3 (método exato, com a regressão pace×FC marcada como evolução); `R-CAL-02` passou de MODERATE para LIMITED; PRD §0.4 (BUG-06) e §FR-006; `ROADMAP` 1.28 (P1-02); `DECISIONS` 1.13.
- **Testes:** +9 em `CalibrationCalculatorTest` — estimativa pelo mais rápido (pace 300 s/km → VDOT 40,9223), gate derivado da lista, esforços sem FC fora do gate, esforços velhos → Tier C, janela 20–35 sem candidato, candidato de 22 min sem LTHR, FC inconsistente no Tier B, pace implausível sem inventar VDOT e candidato ignorando esforço velho/fora da janela. Nenhum assert existente foi reduzido.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- **1.414 testes**, 0 falhas e 0 `@Ignore` (682 `:app`, 161 `core:data`, 532 `core:domain`, 39 `core:model`).
- `core:domain`: 97,65% de linhas (4.536/4.645), 81,43% de branches (3.355/4.120), 96,31% de instruções (31.402/32.606); parser FIT 93,01% de branches.
- Nenhuma migração, dependência nova, mudança de schema ou dado real no diff. Schema permanece v16.

### Decisões e observações

- **Conservador por construção:** um treino de resumo não prova esforço máximo; subestimar o limiar gera alvos mais fáceis, nunca mais arriscados. A precisão real depende da qualidade do treino, que o resumo não mostra — daí `MEDIUM` e confirmação explícita no salvamento.
- **Regressão pace×FC deferida:** resumos de treinos heterogêneos misturam regimes fisiológicos; remover outliers sem samples seria inventar método. Fica para uma evolução com seleção de treinos por tipo (ADR 0035 §4).
- **VDOT pela via do limiar:** usar a fórmula de performance (Tier A) num treino de treino produziria VDOT sistematicamente baixo propagado a todas as zonas; assumir o esforço como limiar (0,88) é coerente com o que ele representa.
- **Força da regra:** `R-CAL-02` desceu para `LIMITED` — a evidência sustenta a aproximação por esforço sustentado, não a precisão do número.

### Próximo passo

1. Fatia 2: `CalibrationViewModel` mapeia os resumos (`recentEffortCount` já filtra FC + pace + 56 dias) para `trainingEfforts`, a tela mostra a estimativa com copy honesta e goldens da calibração.
2. Validar em aparelho com os dados reais do usuário 0 (Rafael tem treinos com FC + pace recentes; comparar a estimativa com o VDOT de prova conhecido).
3. D6-B (previsão VDOT/Riegel) e validações manuais pendentes continuam no backlog.

## Sessão 2026-11-11 — BUG-04: HRV em espaço logarítmico

**Objetivo:** corrigir a mistura de média aritmética do RMSSD com desvio-padrão do log no z-score de HRV, que deslocava 25% da prontidão e podia mudar a prescrição do dia, sem inventar dado e sem duplicar a fórmula na UI.

### Concluído

- **Domínio:** `HrvMetrics` passou a guardar `meanLog7d`/`meanLog60d` e expõe um único `zScore`; `DailyMetricsReadinessBuilder` calcula média e desvio de `ln(RMSSD)` e ignora valores não finitos. Baseline plana (SD ~1e-15) resolve para z=0 em vez de um z falso de −1.
- **Sem duplicação:** `ReadinessCalculator`, `TodayExplanation` e `TodayViewModel` usam `hrv.zScore`; a fórmula antiga `ln(rmssd7d/baseline)` foi removida dos três pontos.
- **Versionamento:** `PrescriptionPolicy.ENGINE_VERSION` subiu para `daily-prescription-v3`, forçando a reavaliação da prescrição persistida com a prontidão corrigida.
- **Fixtures:** os goldens de prontidão ganharam `meanLog7d`/`meanLog60d` explícitos; o `expected.json` não mudou.
- **Testes:** +4 (`zScore` em log no calculator, baseline enviesado no builder, valores não finitos e baseline plana). O teste de HRV constante travou o caso de borda que gerava o z falso.
- **Estabilização do gate:** `CHART_SETTLE_MILLIS` subiu de 500 ms para 1 s; o Vico podia capturar o gráfico em branco sob a suíte completa. Nenhum golden foi regravado.
- **Docs:** `SPORTS_SCIENCE` §7.4 com a fórmula explícita; `TESTING`, `ROADMAP` (P1-04), `PRD_COACH_CORRIDA` (BUG-04) e `PROGRESS` atualizados.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- `./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"` — verde (64 testes; duas execuções completas com a espera de 1 s).
- **1.405 testes**, 0 falhas e 0 `@Ignore` (682 `:app`, 161 `core:data`, 523 `core:domain`, 39 `core:model`).
- `core:domain`: 97,63% de linhas (4.491/4.600), 81,42% de branches (3.327/4.086), 96,30% de instruções (31.172/32.370); parser FIT 93,01% de branches.
- Nenhuma migração, dependência nova, mudança de schema ou dado real no diff. Schema permanece v16.

### Decisões e observações

- **Média bruta só para exibição:** o z usa os logs; manter os dois campos evita que um consumidor futuro repita a mistura.
- **Baseline plana:** a diferença entre médias de amostras de tamanhos diferentes é ruído de ponto flutuante; o guard de 1e-9 evita amplificá-la por um SD ~0 sem esconder desvios reais maiores.
- **Bump de versão:** a prescrição persistida da v2 é reavaliada como v3; nada é migrado e o histórico continua auditável.
- **Screenshot:** nenhum golden precisou mudar. Os 10 goldens de Hoje que falharam no primeiro teste eram o z falso com HRV constante, não uma mudança visual desejada.

### Próximo passo

1. BUG-06 (Tier B da calibração): melhor esforço sustentado + curva pace×FC, com confiança média e evidência.
2. Validar em aparelho o card de prontidão e o z-score com dados reais de HRV.
3. Manter as validações manuais de FR-011 e do fluxo de prova no roteiro de aparelho.

## Sessão 2026-11-11 — BUG-03: PMC com burn-in de 180 dias

**Objetivo:** corrigir o viés do PMC (CTL ~63% do valor real e TSB sempre negativo) quando existe histórico anterior à janela de 42 dias, sem inventar carga quando não há histórico e sem alterar ACWR, cobertura, prescrição ou o contrato de `TrainingLoadCalculator`.

### Concluído

- **Domínio:** `TrainingLoadEngine.calculate` ganhou `warmupDays` (padrão 180) e monta a série completa desde o início do aquecimento; `daily`, `ctlSeries` e `atlSeries` continuam com `days` pontos. O aquecimento alimenta CTL/ATL, mas fica fora de `LoadCoverage`, `missingDays`, `lastActivityAt` e dos cálculos de decisão (ACWR e monotonia seguem na janela de 7/28 dias).
- **Honestidade sem histórico:** com 42 dias de carga constante e nenhuma atividade anterior, a CTL continua convergindo de zero (63,65 em vez de 100). Com 200 dias de carga constante, converge para >99 em vez de ~63,65.
- **Sem mudar a função pura:** `TrainingLoadCalculator.ewma` continua começando em zero; o burn-in é responsabilidade do engine. O golden `G-LOAD-01` e o contrato do calculator não mudaram.
- **Testes:** +4 em `TrainingLoadEngineTest` — burn-in de histórico anterior, ausência de histórico (não inventa passado), decaimento da CTL após 42 dias sem carga e exclusão do aquecimento de cobertura/`lastActivityAt`; o teste de atividade fora da janela agora aponta para o limite do aquecimento.
- **Docs:** `SPORTS_SCIENCE.md` §6.1 registra a inicialização do PMC; `TESTING.md` cobre o burn-in; `ROADMAP` (P1-03) e `PRD_COACH_CORRIDA` marcam BUG-03 resolvido.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- `./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"` — verde (64 testes de screenshot).
- **1.401 testes**, 0 falhas e 0 `@Ignore` (682 `:app`, 161 `core:data`, 519 `core:domain`, 39 `core:model`).
- `core:domain`: 97,62% de linhas (4.477/4.586), 81,44% de branches (3.313/4.068), 96,29% de instruções (31.082/32.278); parser FIT 93,01% de branches.
- Nenhuma migração, dependência nova, mudança de schema ou dado real no diff. Schema permanece v16.

### Decisões e observações

- **Aquecimento limitado:** 180 dias (≈4,3 constantes de 42) equilibram precisão e leitura de histórico; a janela exibida e as decisões continuam em 42/28 dias. Sem histórico anterior, o zero continua sendo o começo honesto — nada é inferido.
- **Hash de replanejamento:** CTL/ATL entram no `inputsHash` do `PlanReplanner`; usuários com histórico anterior à janela podem ver uma reavaliação uma vez, sempre como sugestão com aceite, nunca aplicada automaticamente.
- **Sem UI nova:** “Base · 42 dias” continua correto; o número agora é a CTL real da janela, e o texto de ajuda não precisou mudar.
- **Flake visual:** quatro execuções completas de goldens falharam em gráficos Vico diferentes (`trends-charts-dark`, `health-charts-dark` e `health-recovery-dark`), sem relação com a carga; os mesmos testes passaram isolados e a execução completa seguinte ficou verde. O flake já documentado de Vico permanece no backlog de estabilização, sem mascarar o resultado.

### Próximo passo

1. BUG-04 (HRV em espaço logarítmico): unificar o z-score em `HrvMetrics`, remover as três duplicatas e recalcular os goldens de prontidão.
2. BUG-06 (Tier B da calibração) e os demais itens da auditoria seguem no backlog.
3. Validar o card do PMC em aparelho real com TalkBack, fonte 200% e tela estreita.

## Sessão 2026-11-11 — FR-011 fatia 2: card de revisão semanal em Tendências

**Objetivo:** levar a consolidação determinística para a superfície, cobrindo adesão, volume, zonas, prontidão, sono e observações da última semana fechada — sem recalcular no Compose, sem culpa e sem IDs técnicos.

### Concluído

- **ViewModel:** `TrendsUiState.weeklyReview`; `TrendsViewModel` recebe `CheckInRepository`/`DailyMetricsRepository`, reutiliza adesão e intensidade já calculadas e consolida a **última semana fechada** (segunda–domingo anterior), não a semana em curso. `CheckInRepository.getAll()` foi adicionado para a leitura pontual.
- **Card:** `WeeklyReviewCard` em `ui/trends`, com selo de confiança, adesão (concluídas/planejadas, evidência, sem registro, não verificadas, puladas), volume (planejado, feito e % do plano), barra de zonas por tempo, prontidão/sono e até 3 observações. Estados `AVAILABLE`, `EMPTY_NO_PLAN` e `EMPTY_NO_DATA`; sem CTA, streak ou nota.
- **Copy:** `WeeklyReviewFormat` centraliza textos, números e pluralização; nenhum `R-`/`EV-` na superfície.
- **Acessibilidade:** barra de zonas com `contentDescription`, headings por seção, fonte 200% e tela estreita de 360 dp.
- **Goldens:** `trends-weekly-review-{dark,light,narrow-dark}.png`.
- **Estabilização:** o gate de goldens virou explícito (`:app:verifyRoborazziDebug --tests "*ScreenshotTest"`) e `check` deixou de verificar imagens; `captureStableScreenshot` ganhou espera real configurável (500 ms nos gráficos) e exige oito capturas idênticas (~700 ms). `health-recovery-dark` passou a capturar a raiz, porque o recorte do card podia perder a camada do Vico. O flake deixou de derrubar o `check`.
- **Testes:** +9 `WeeklyReviewFormatTest`, +4 `TrendsScreenTest`, +3 `TrendsViewModelTest`, +1 `CheckInRepositoryTest` e 3 goldens novos.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- `./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"` — verde (63 goldens, incluindo os 3 da revisão).
- **1.397 testes**, 0 falhas e 0 `@Ignore` (682 `:app`, 161 `core:data`, 515 `core:domain`, 39 `core:model`).
- `core:domain`: 97,60% de linhas (4.468/4.578), 81,44% de branches (3.308/4.062), 96,27% de instruções (31.021/32.222); parser FIT 93,01% de branches.
- Nenhuma migração, dependência nova ou dado real no diff. Schema permanece v16.

### Decisões e observações

- **Última semana fechada:** revisar a semana em curso transformaria progresso em julgamento de adesão parcial; o Hoje já cobre o dia atual e a revisão fica retrospectiva.
- **Sem recomputar no Compose:** a ViewModel monta as entradas e o card só formata/renderiza o `WeeklyReview`.
- **Sem ACWR por semana:** o ACWR de hoje não é o da semana revisada; uma série por semana fica para uma evolução.
- **Sem culpa:** as observações não usam “falhou”, “perdeu” ou streak; singular/plural e voz descritiva estão travados por teste.
- **Escopo respeitado:** sem alteração no motor de prescrição/plano, sem nova aba, sem migração e sem LLM.

### Próximo passo

1. Validar o card em aparelho real com TalkBack, fonte 200% e 360 dp.
2. Avaliar “prévia da próxima semana” quando existir plano futuro persistido.
3. D6-B (VDOT/Riegel), FR-206/FR-207, N-03/N-05, P1-12 e validações manuais em aparelho continuam no backlog.

## Sessão 2026-11-11 — FR-011 fatia 1: revisão semanal determinística

**Objetivo:** fechar o “aprender” da semana com uma consolidação curta, determinística e auditável de adesão, volume, intensidade, prontidão e sono, sem criar uma segunda decisão de treino, sem persistência e sem LLM. A superfície em Tendências fica para a fatia 2.

### Concluído

- **Domínio:** `WeeklyReview`, `WeeklyAdherence`, `WeeklyVolume`, `WeeklyReadiness`, `WeeklySleep`, `WeeklyReviewObservation` e `WeeklyReviewCalculator` em `core:domain/review`. A calculadora recebe adesão (`PlanCompletionWeek`), volume planejado/executado, `WeeklyIntensity` + nº de sessões, prontidão e sono por data e check-ins; não lê repositório nem recalcula alvo.
- **Estados honestos:** `AVAILABLE` (há plano), `EMPTY_NO_PLAN` (há corrida/saúde, sem plano) e `EMPTY_NO_DATA` (nada a consolidar). Semana sem plano não inventa adesão; dado ausente não vira zero e ratios/percentual são `null` sem denominador.
- **Observações:** no máximo 3, em ordem determinística — segurança (doença/lesão) → sono → prontidão → adesão → volume → intensidade. Com plano e nenhum alerta, uma observação `NO_ALERTS`. Cada uma cita regra e, quando é alegação fisiológica, evidência; adesão/volume são fatos do registro persistido e ficam sem `evidenceId` (documentado no ADR 0034).
- **Convenções de produto (ADR 0034):** adesão ≥ 80% não gera observação; banda de volume 70–120%; 80/20 só é julgado com ≥ 3 sessões medidas; noite curta = < 6 h 30 (`R-READY-04`) por ≥ 3 noites; prontidão baixa = ≥ 3 dias vermelhos (`R-READY-03`).
- **Confiança por cobertura:** 3+ blocos disponíveis (adesão, intensidade, ≥ 3 dias de prontidão, ≥ 3 noites de sono) = alta; 2 = média; 0–1 = baixa. Não é julgamento de qualidade.
- **Catálogo:** `R-REVIEW-01` em `SPORTS_SCIENCE.md` §14 e `ExplanationCatalog`; `EV-WATSON-2015` entrou no catálogo de evidências. Linha malformada de `R-FEEDBACK-01`/`R-SAFE-01` na tabela do §14 foi corrigida.
- **Testes:** +35 no domínio (27 `WeeklyReviewCalculatorTest` e 8 `WeeklyReviewTest`), cobrindo semana completa/parcial, sem plano, sem dados, doença primeiro, sono/prontidão repetidos, volume, intensidade, determinismo, filtro de datas, deduplicação e invariantes dos modelos.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- **1.377 testes**, 0 falhas e 0 `@Ignore` (663 `:app`, 160 `core:data`, 515 `core:domain`, 39 `core:model`).
- `core:domain`: 97,60% de linhas (4.468/4.578), 81,44% de branches (3.308/4.062), 96,27% de instruções (31.021/32.222); pacote `review` com 98,83% de linhas e 83,56% de branches; parser FIT 93,01% de branches.
- Nenhuma migração, dependência nova, golden ou dado real no diff. Schema permanece v16.

### Decisões e observações

- **Projeção, não decisão:** a revisão não altera a semana seguinte, não repõe carga perdida e não substitui o `DailyPrescriptionEngine` (ADR 0023).
- **Sem ACWR de hoje para revisar semana passada:** o ACWR do dia não é o da semana revisada; a série por semana fica para uma evolução, em vez de rotular um número potencialmente falso.
- **Dado ausente é ausente:** seções só existem com input; a UI da fatia 2 decide como mostrar a lacuna, nunca com zero.
- **Sem texto no domínio:** a fatia 1 entrega estrutura, IDs e confiança; a copy fica na UI da fatia 2, no padrão de `ActivityComparisonFormat`.
- **Escopo respeitado:** sem alteração no motor de prescrição/plano, sem nova aba, sem migração, sem LLM e sem golden.

### Próximo passo

1. Fatia 2 do FR-011: `TrendsViewModel` alimenta `WeeklyReviewCalculator` com os dados já carregados e o card em Tendências cobre loading/empty/error, `AVAILABLE`/`EMPTY_NO_PLAN`, TalkBack, fonte 200% e goldens dark/light/estreito.
2. Só depois avaliar “prévia da próxima semana”, que exige plano futuro persistido para não inventar intenção.
3. D6-B (VDOT/Riegel), FR-206/FR-207, N-03/N-05 e validações manuais em aparelho continuam no backlog.


## Sessão 2026-11-11 — FR-010: comparação planejado × executado

**Objetivo:** fechar o “aprender” do loop mostrando, no detalhe da atividade, o alvo que o atleta recebeu no dia e o que a corrida entregou — sem criar uma segunda decisão de treino, sem migração e sem inventar alvo para treino livre.

### Concluído

- **Domínio:** `SessionComparison`/`ComparisonPlan`/`SessionComparisonCalculator` em `core:domain/feedback`. Compara duração, distância, pace, FC média e RPE; cada métrica só existe com os dois lados, com `WITHIN`/`ABOVE`/`BELOW` como direção. Tolerâncias de 10% (duração/distância) e 1 ponto de RPE. Confiança alta com ≥3 métricas comparadas, média com 2, baixa com 0–1; treino livre é sempre baixa.
- **Fonte do alvo:** `DailyPrescription` da data (o que o atleta viu), com a sessão da semana como fallback para dia vinculado sem prescrição. Prescrição `REST` não gera comparação.
- **Vínculo obrigatório:** `GetSessionComparison` só compara quando a atividade é a evidência do treino (`SessionExecution` ou `planned_session.activityId`); sem vínculo, a corrida é `FREE_RUN` e o card não inventa alvo.
- **App:** caso de uso só coleta estado; `ActivityDetailViewModel` transporta `comparison` e a UI não calcula.
- **UI:** card “Planejado × executado” após as métricas, com selo de confiança, linhas `planejado → feito` (números tabulares), notas de diferença (“Ritmo mais rápido que o alvo”, “FC média acima da faixa-alvo”), “Tudo dentro do planejado.”, estado “Sem alvos suficientes para comparar.” e “Treino livre / Sem plano vinculado a esta corrida.”.
- **Catálogo:** `R-FEEDBACK-01` (política de produto/copy) em `SPORTS_SCIENCE.md` §14 e `ExplanationCatalog`; `EV-DANIELS-2014`/`EV-FRIEL-2018` como origem das faixas. Nenhuma regra fisiológica nova.
- **Estabilização de teste:** `captureStableScreenshot` espera dois quadros idênticos antes de gravar o golden e foi aplicado a `HealthMetricsScreenshotTest` e `TrendsFullScreenshotTest`; o flake de gráficos Vico sob carga deixou de falhar a suíte, sem regravar nenhum golden existente.
- **Testes:** +13 no domínio (`SessionComparisonCalculatorTest`), +6 em `:app` (`GetSessionComparisonTest`), +7 em `ActivityComparisonFormatTest`, +2 em `ActivityDetailScreenTest` e +2 no ViewModel; 3 goldens novos.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- `./gradlew :app:verifyRoborazziDebug` — verde (60 goldens).
- **1.342 testes**, 0 falhas e 0 `@Ignore` (663 `:app`, 160 `core:data`, 480 `core:domain`, 39 `core:model`).
- `core:domain`: 97,52% de linhas (4.208/4.315), 81,27% de branches (3.059/3.764), 96,20% de instruções (29.263/30.420); parser FIT 93,01% de branches.
- Nenhuma migração, dependência nova ou dado real no diff. Schema permanece v16.

### Decisões e observações

- **Alvo prescrito, não intenção:** comparar com a sessão original puniria o atleta por uma redução/`DOWNGRADE` que o próprio app aplicou (ADR 0023).
- **Descritivo por escolha:** o card mostra direção e diferença, nunca “bom/ruim”, erro ou próximo treino; a decisão do dia seguinte continua no motor.
- **Vínculo é a chave:** uma corrida no mesmo dia do plano não vira comparação se não for a evidência do treino; é treino livre.
- **Sem persistência:** a comparação é derivada como o briefing; reset/export não mudam.
- **ADR 0033 documenta** as tolerâncias como convenção de produto (não consenso científico) e os limites (média de sessão, não splits).

### Próximo passo

1. Validar o card em aparelho real com TalkBack, fonte 200% e tela estreita (360 dp).
2. Usar a base da FR-010 para a revisão semanal (FR-011), que segue pendente.
3. Comparação por splits e “próximo passo” interpretado continuam fora até terem regra/evidência.

## Sessão 2026-11-11 — U-13: campos de data e duração no padrão da §7.3

**Objetivo:** fechar a pendência U-13 do backlog de apresentação: uma única máscara de data em `ui/common`, tempo alvo do onboarding no seletor de unidade e data/tempo da Calibração no mesmo padrão, sem tocar em domínio, schema, motor ou dependências.

### Concluído

- **Máscara única (`ui/common/DateMask.kt`):** `DateMask` reúne `digits`, `format`, `parse` (aceita `ddMMuuuu` e `dd/MM/uuuu`), `toDigits` e o mapeamento de cursor; `DateVisualTransformation` é a única transformação visual usada por onboarding, card de prova e Calibração. A implementação duplicada em `ui/onboarding/DateMask.kt` e `RaceDateVisualTransformation` em `RaceEventLabels.kt` foram removidas.
- **Campo de tempo compartilhado (`ui/common/TargetTimeField.kt`):** chips `Minutos`/`Horas`, máscara vigente (`mm:ss` × `h:mm:ss`) e segmentos com tags próprias; o card de prova passou a reutilizá-lo (mesmas tags `race-time-*`) e `targetTimeUnitFor` centraliza a unidade inicial.
- **Onboarding:** `targetTime: String` virou `TargetTimeParts` + `TargetTimeUnit`; o tempo é convertido ao trocar a unidade, `0:00` é rejeitado e a mensagem de erro informa o limite (0 a 59) da unidade escolhida. `parseDuration`/`formatDuration` locais foram removidos.
- **Calibração:** `time` virou segmentos com unidade; a data guarda dígitos crus e usa a máscara comum; `prefillForm` passou a derivar a unidade do tempo da corrida e a gravar a data em dígitos.
- **Testes:** +7 em `DateMaskTest` (formatação, dígitos, parse, `toDigits`, mapeamento de cursor, transformação e colagem com barras), +2 em `OnboardingScreenTest` (edição no meio sem reordenar e 200% em 360 dp), +2 em `CalibrationScreenTest` (digitação de tempo/data e 200% em 360 dp), +1 golden novo `onboarding-goal-dark.png`, goldens `calibration-dark/light` regravados. Nenhum assert existente foi reduzido.
- **Design system:** §7.3 atualizada (versão 1.3) com o inventário todo “Conforme” e o checklist de migração marcado; `ROADMAP` U-13 concluído.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- `./gradlew :app:verifyRoborazziDebug` — verde.
- **1.309 testes**, 0 falhas e 0 `@Ignore` (643 `:app`, 160 `core:data`, 467 `core:domain`, 39 `core:model`).
- `core:domain`: 97,62% de linhas (4.065/4.164), 81,47% de branches (2.951/3.622), 96,25% de instruções (28.451/29.558); parser FIT 93,01% de branches.
- Nenhuma migração, dependência nova ou dado real no diff. Build executado com JDK 17 via mise (`JAVA_HOME`), pois o ambiente não tem JDK 17 no caminho padrão do Gradle.

### Decisões e observações

- **Estado guarda o dado:** data continua como dígitos crus e tempo como segmentos; barras e dois-pontos existem só na camada visual. `parse` aceita valor formatado apenas para leitura de testes/legado, nunca como formato persistido.
- **Opcional ≠ zero:** tempo vazio continua `null`; `0:00` agora é inválido no onboarding, alinhado à §7.3.
- **Reuso sem mudança de comportamento:** o card de prova mantém as mesmas tags, conversão e mensagens; a extração só removeu a duplicação.
- **Escopo respeitado:** domínio, plano, prescrição, calibração (cálculo) e prova não foram alterados; nenhuma decisão científica ou de produto mudou.

### Próximo passo

1. Validar no aparelho o teclado numérico, a edição no meio, a troca de unidade e a fonte 200% em onboarding e Calibração.
2. Escolher a próxima entrega: FR-011 (revisão semanal), ADR de D6-B (VDOT/Riegel) ou estabilização da suíte/goldens sob carga.

## Sessão 2026-11-11 — C3-06: auto-conclusão da prova e referência da meta

**Objetivo:** fechar o ciclo da prova quando a corrida importada é compatível e permitir que a meta declarada gere uma referência aritmética (pace, faixa e passagens), sem contaminar o motor de treino. As decisões D1–D6 foram aprovadas pelo usuário 0 e registradas no [ADR 0032](adr/0032-race-autocompletion-and-target-projection.md).

### Concluído

- **Auto-conclusão:** `RaceAutoCompletionRule` puro no domínio (mesma data, `RUNNING`/`TREADMILL`, não vinculada, `PLANNED`, 90–110%, uma única candidata, recusa anterior) e `AutoCompleteRaceFromActivity` no app. `StagedImportProcessor` chama a auto-conclusão para `Imported`/`Duplicate` antes do prompt de treino; falha nunca derruba a importação.
- **Auditoria e undo:** `RaceCompletionSource` (`USER`/`AUTO_IMPORT`) em `RaceEvent`, Room 16 e migração `15→16` (coluna nullable; legado `NULL` = conclusão explícita anterior). `reopenAutoCompleted` volta a `PLANNED`, desvincula e limpa a origem; `RaceAutoCompletionStore` grava a recusa por `activityId` para o mesmo arquivo não reconcluir. Reset limpa a recusa.
- **Sem treino concorrente:** auto-conclusão não cria `SessionExecution`; a corrida continua em volume/carga/zonas e o evento não adiciona carga. `CompleteSession`/`SessionExecutionRepository` recusam atividade já vinculada a uma prova.
- **Referência da meta:** `RaceTargetProjection`/`RaceTargetProjector` puros; pace médio arredondado, faixa ±3% e passagens acumuladas (chegada exata), `null` sem meta. Exibida em `RaceTargetProjectionBlock` no card do Perfil e no card de prova do Hoje, com sheet “Ver passagens por km”, números tabulares e nota “não é prescrição nem garantia”.
- **Catálogo:** `R-RACE-01` (auto-conclusão, LIMITED) e `R-RACE-02` (referência aritmética, LIMITED) no catálogo; `R-RACE-03` (VDOT/Riegel) documentada como fora desta fase.
- **Testes:** +27 no domínio (projeção, regra e independência do plano), +8 em `core:data` (migração 15→16, `completionSource`, undo, vínculo cruzado e export) e +21 em `:app` (caso de uso, importação, reset, UI e goldens).

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- `./gradlew :app:verifyRoborazziDebug` — verde.
- **1.301 testes**, 0 falhas e 0 `@Ignore` (635 `:app`, 160 `core:data`, 467 `core:domain`, 39 `core:model`).
- `core:domain`: 97,62% de linhas (4.065/4.164), 81,47% de branches (2.951/3.622), 96,25% de instruções (28.451/29.558); parser FIT 93,01% de branches.
- Goldens atualizados: `profile-race-{dark,light}` e `today-race-{dark,light,narrow-dark}`; nenhum dado real, dependência nova ou LLM.

### Decisões e observações

- **Inferência conservadora:** a regra exige data local exata, esporte de corrida, vínculo único, `PLANNED` e uma única candidata na banda; qualquer ambiguidade cai no fluxo explícito já existente.
- **Undo com memória:** o `activityId` recusado não volta a auto-concluir; o fluxo explícito “Concluir prova” continua disponível.
- **Auditoria sem reescrever o passado:** a migração adiciona uma coluna nullable; conclusões anteriores ficam `NULL` e são lidas como explícitas.
- **Referência não é prescrição:** a projeção é pura, não persistida e só consumida pelos cards da prova. `RacePlan.from(event)` ignora `targetTimeSec` e há teste de independência do plano.
- **F4 preservado:** o ramo de prova continua sem briefing/F4 (FR-404); nenhuma copy de hidratação/alimentação foi alterada.

### Próximo passo

1. Validar em aparelho real o fluxo de auto-conclusão, o undo e o sheet de passagens com TalkBack, 200% e tela estreita.
2. Avaliar D6-B (previsão VDOT/Riegel) em ADR próprio, com evidência, janela de calibração e confiança explícita.
3. Manter FR-206 (longão), FR-207 (recuperação pós-prova) e a revisão de copy de F4 fora deste ciclo.

## Sessão 2026-11-10 — F4 na UI: hidratação e alimentação no briefing

**Objetivo:** implementar o conteúdo aprovado na ADR 0029 no sheet "Como correr hoje", com copy estática, testes de regressão e goldens.

### Concluído

- **`BriefingFuelContent`:** copy do F4 como constantes estáticas no app (`ui/today`), fora do motor e de `SessionBriefing`; nada deriva da prescrição nem altera confiança. `const` com textos exatamente iguais ao aprovado em `COMMUNICATION.md` §6.10.
- **Sheet:** novas seções `HIDRATAÇÃO` (Antes de correr / Durante / Depois + nota fixa de variação individual) e `ALIMENTAÇÃO` (encaminhamento a nutricionista), após "SE ESTIVER DIFÍCIL" e antes do botão Fechar; títulos com semântica de heading e reuso de `BriefingSection`. Só aparece em `Ready` (prescrição vigente, sessão não concluída); o ramo de prova não renderiza o sheet (FR-404).
- **Testes de regressão:** `BriefingFuelContentTest` trava a copy aprovada e garante ausência de dígitos, unidades (ml/kcal/macro/%), "eletrólito", `R-`/`EV-`; `TodayBriefingTest` ganhou teste de ordem (difícil < hidratação < alimentação < Fechar), exibição dos textos e nota rolagável; o teste de fonte 200% em tela estreita agora verifica a seção de alimentação.
- **Goldens:** `today-briefing-{dark,light}.png` regravados com as novas seções; nenhum outro golden mudou.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT 93,01%).
- **1.234 testes**, 0 falhas e 0 `@Ignore` (606 `:app`, 152 `core:data`, 440 `core:domain`, 36 `core:model`).

### Decisões e observações

- **Copy fora do motor:** o conteúdo educativo não entra em `core:domain` nem em `SessionBriefing`; é conteúdo de produto estático auditado pela ADR 0029, não uma decisão do coach.
- **Nota fixa sempre visível** dentro da seção de hidratação, evitando a leitura de "beba quando sentir sede" como instrução universal.

### Próximo passo

1. Coletar feedback do usuário 0 sobre a copy exibida no aparelho (validação real do F4 e do fluxo de prova já feito).

## Sessão 2026-11-10 — C3-G2: gate de fontes e copy do F4

**Objetivo:** revisar as fontes do F4 (hidratação/alimentação), aprovar copy educativa e registrar o gate na ADR 0029, sem código.

### Concluído

- **Revisão das fontes:** ACSM 2007 (Sawka), NATA (statement vigente é o de **2017**, McDermott — o PDF citado no PRD como `EV-NATA-2025` era o statement de 2000, Casa, já substituído) e Thomas 2016. Consenso: toda recomendação quantitativa exige contexto individual (suor, massa, clima, duração); nenhuma fonte sustenta conselho universal de quantidade/produto/eletrólito.
- **ADR 0029 aceito:** F4 liberado apenas como copy educativa estática (não sai do motor, não altera prescrição/confiança), com nota fixa de variação individual; alimentação vira encaminhamento a nutricionista, nunca dica; ramo de prova sem F4 na v1 (FR-404).
- **Copy aprovada** em `COMMUNICATION.md` §6.10: "Antes de correr", "Durante", "Depois" e nota fixa — sem ml, g, kcal, macros, dose, % de peso, horário, produto ou eletrólito.
- **Catálogos atualizados:** `R-FUEL-01/02` (STRONG como política de produto) e `EV-ACSM-2007`/`EV-NATA-2017`/`EV-THOMAS-2016` (tier A) em `SPORTS_SCIENCE.md` §13/§14; `R-SAFE-03` cita a única exceção.
- **Documentos coordenados:** `PRODUCT.md` §4, `AGENTS.md` §5/§12, PRD v0.2 (§4.4, §6.1, §6.2, plano de execução), `DECISIONS.md` 1.8 e `ROADMAP.md` 1.18.

### Evidências

- Gate documental: sem mudança de código; nenhum build/teste novo necessário.
- Referências verificadas por leitura integral dos PDFs em 10/11/2026 (ACSM 2007 e NATA 2000/2017); citação corrigida antes de entrar no catálogo.

### Decisões e observações

- **"2025" da NATA era o caminho de upload do PDF**, não o ano do documento; o catálogo usa `EV-NATA-2017` com o link do statement vigente.
- Thomas 2016 entra no catálogo sustentando **apenas a recusa** de prescrição alimentar; nenhuma dica deriva dela.

### Próximo passo

1. Implementar F4 (seções no sheet de briefing + teste de regressão de "nenhum número/ID nas seções F4") em ciclo futuro, após priorização com o usuário 0.
2. Validação do fluxo de prova em aparelho real (C3-05) e revisão de cópia continuam abertos.

## Sessão 2026-11-10 — C3-05 (parte 3): wiring do app, notificação e UI do evento

**Objetivo:** consumir o evento no app sem criar uma segunda decisão de treino e fechar a superfície de Perfil/Hoje/Plano.

### Concluído

- **`GetTodayDecision`:** lê o evento do dia e devolve `Competition` sem chamar `GetTodayPrescription`; sem evento, devolve `Training` com a prescrição persistida e, sem perfil/evento, `null`. `TodayViewModel` passou a consumir essa decisão e mantém `prescription`/`briefing` nulos no ramo de competição.
- **Plano no app:** `WeeklyPlanInput`/`ReplanInput` recebem `race` (evento `PLANNED`) e todas as datas de evento. Depois do primeiro evento, o fallback da meta legada deixa de planejar; nenhuma sessão é criada no dia da prova.
- **Adesão:** `TrendsViewModel` passa as datas de evento da janela de 8 semanas ao `PlanCompletionCalculator`; sessões legadas sobrepostas saem do numerador/denominador.
- **Conclusão e troca:** `CompleteSession` rejeita concluir sessão legada em data de evento; `TodayViewModel`/`SessionSwapper` recebem `raceDates` e a UI de troca não oferece a data da prova.
- **Notificação:** `ReminderWorker` lê o evento do dia, usa copy de prova (`Prova hoje: 10 km`), `DEEP_LINK_TODAY` e não repete o lembrete de treino; o Hoje revalida a decisão ao abrir.
- **Perfil:** card “Prova” com as quatro distâncias, data, meta declarada opcional, estado, criar/editar, concluir com corrida opcional, cancelar e não compareceu; histórico de eventos encerrados; nenhum pace/faixa/previsão derivado da meta.
- **Hoje:** ramo `Competition` mostra distância/data/estado/meta e ações do evento, e esconde treino, briefing, iniciar/trocar/concluir e sugestões de treino.
- **Plano da semana:** dia de evento aparece como “Prova · {distância}” e a sessão legada sobreposta é ocultada; nenhuma ação de pular é oferecida no dia.
- **Testes:** `GetTodayDecision`, ViewModel do Hoje (prova vence, geração sem sessão no dia, troca bloqueada), conclusão em data de evento, adesão com evento, notificação, UI do Perfil/Hoje, parsers de data/tempo e goldens.
- **Acessibilidade:** alvos ≥ 48 dp nos chips/ações, textos com unidade/contexto, testes em tema claro/escuro e tela estreita.
- **Padrão de entrada:** `DESIGN_SYSTEM.md` §7.3 normatiza máscara visual de data e seletor de unidade para duração; inventário e migração de onboarding/Calibração em `ROADMAP` U-13.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- `./gradlew :app:verifyRoborazziDebug` — verde.
- **1.239 testes**, 0 falhas e 0 `@Ignore` (611 `:app`, 152 `core:data`, 440 `core:domain`, 36 `core:model`).
- `core:domain`: 97,63% de linhas, 81,85% de branches, 96,21% de instruções; parser FIT 93,01% de branches.
- Goldens novos: `today-race-{dark,light,narrow-dark}.png` e `profile-race-{dark,light}.png`; Perfil dark/light e saúde atualizados pela nova seção.

### Decisões e observações

- **Uma decisão só:** a UI recebe `TodayDecision` pronto; o card de prova substitui o card de treino em vez de coexistir com ele.
- **Evento encerrado ainda vence o dia:** `CANCELLED`/`NO_SHOW` continuam `Competition`, sem recuperação automática nem liberação de treino.
- **Meta declarada:** `targetTimeSec` aparece como “meta informada” e nunca vira pace, faixa ou previsão.
- **Legado protegido:** plano antigo com sessão no dia da prova não é reescrito; a sessão é ocultada, excluída da adesão e não pode ser concluída/trocada.
- **Primeiro evento encerra a fonte legada:** depois de qualquer evento persistido, `TrainingGoal` não volta a alimentar taper/plano; não há backfill.
- **Máscara de data do card de prova:** o campo guarda `TextFieldValue` com dígitos crus e usa `VisualTransformation` para exibir `dd/mm/aaaa`; editar no meio do texto não reordena os dígitos e o cursor acompanha as barras.
- **Tempo alvo do card de prova:** o usuário escolhe `Minutos` (`mm:ss`, aceitando mais de 59 minutos) ou `Horas` (`h:mm:ss`) e digita apenas números em campos separados; a troca de unidade converte o valor atual e a validação rejeita minutos/segundos acima de 59.

### Próximo passo

1. C3-G2 (revisão de fontes/copy de F4) permanece fora deste ciclo.
2. Validar o fluxo de prova em aparelho real e revisar cópia com o usuário 0, se desejado.

## Sessão 2026-11-10 — C3-05 (parte 2): taper por data, adesão e troca

**Objetivo:** aplicar as regras aprovadas do evento no domínio, mantendo o app atual intacto até a etapa de UI.

### Concluído

- **`RacePlan`:** janela de taper 14/21 dias e cutoff de qualidade 10/14 dias por distância; semana civil da prova sem `QUALITY`; cutoff inclusivo; prova passada não bloqueia mais; fator profundo nos últimos 7 dias.
- **`WeeklyPlanGenerator`:** usa `race`/`eventDates` (fallback para a meta legada), remove sessões na data de evento e depois dela na mesma semana, não cria `QUALITY` na semana/cutoff, aplica taper por data da sessão (inclusive `QUALITY` antes do cutoff) e cita `R-PLAN-05`/`R-PLAN-10`.
- **`PlanReplanner`:** recebe `race`/`eventDates`, descarta candidatos em datas de evento, não conta sessão passada em data de evento como perdida, valida ausência de `QUALITY` no cutoff e inclui corrida/datas no `inputsHash`.
- **Adesão:** `PlanCompletionCalculator` exclui datas de evento do numerador e denominador, inclusive sessões `DONE` legadas.
- **Troca:** `SessionSwapper` rejeita qualquer troca que envolva data de evento.
- **Testes:** +6 `RacePlanTest`, +5 `WeeklyPlanGeneratorTest`, +4 `PlanReplannerTest`, +2 `PlanCompletionCalculatorTest` e +1 `SessionSwapperTest`.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- **1.200 testes**, 0 falhas e 0 `@Ignore` (573 `:app`, 152 `core:data`, 439 `core:domain`, 36 `core:model`).
- `core:domain`: 97,65% de linhas, 81,84% de branches, 96,24% de instruções; parser FIT 93,01% de branches.
- Nenhuma dependência nova, nenhum golden alterado e nenhum dado real no diff.

### Decisões e observações

- **Taper por data da sessão:** a mesma semana pode ter dias dentro e fora da janela; o fator é calculado por `targetDate - session.date`, não por `weekStart`.
- **Sem treino depois da prova na mesma semana:** recuperação pós-prova continua fora do escopo; o app não inventa sessão de recuperação nem repõe o dia.
- **Fallback legado:** `RacePlan.from(profile.goal)` preserva o comportamento atual até o app passar o evento persistido.
- **Ainda não visível:** nenhuma tela consome `race`/`eventDates`; o Hoje, a notificação e a UI de prova seguem pendentes.

### Próximo passo

1. Wiring do app: `GetTodayDecision`, `ReplanContextBuilder`/`TodayViewModel` com `RaceEventRepository`, adesão e troca cientes de eventos.
2. Notificação e UI Perfil/Hoje/Plano + goldens.

## Sessão 2026-11-10 — C3-05 (parte 1): modelo, TodayDecision e Room 15

**Objetivo:** iniciar a implementação do evento de prova pelo núcleo puro e pela persistência, mantendo o comportamento atual das telas inalterado.

### Concluído

- **`core:model`:** `RaceDistance` (4 distâncias), `RaceStatus` e `RaceEvent` com invariantes de estado, `resolvedAt`, vínculo e meta declarada. `PLANNED` continua válido no passado.
- **`core:domain`:** `TodayDecision.Training`/`Competition` e `TodayDecisionResolver` (evento vence, `CANCELLED`/`NO_SHOW` não iniciam recuperação, data divergente é rejeitada); `PlanningGoalResolver` com evento `PLANNED` tendo precedência, sem backfill e com projeção equivalente à meta legada.
- **Room 15:** entidade `RaceEventEntity`, DAO e `RaceEventRepository` com criação/edição/conclusão/cancelamento/não comparecimento, um único `PLANNED` via `activeKey`, vínculo único com atividade, bloqueio cruzado com `session_executions` e lote por data.
- **Migração `14→15`:** cria `race_events` vazia, índices e FK `SET NULL`; planos, sessões, revisões, prescrições, execuções e atividades permanecem intactos. Nenhum evento é inferido de `TrainingGoal`.
- **Export/reset:** `raceEvents` sai no JSON e entra em `UserDataDeletion`; reset remove eventos antes das atividades.
- **Testes:** +9 em `core:model`, +13 em `core:domain` e +10 em `core:data` (migração, repositório, lixeira/expurgo e export/reset).

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate FIT).
- **1.181 testes**, 0 falhas e 0 `@Ignore` (573 `:app`, 152 `core:data`, 420 `core:domain`, 36 `core:model`).
- `core:domain`: 97,69% de linhas, 81,80% de branches, 96,24% de instruções; parser FIT 93,01% de branches.
- Schema `15.json` exportado; migração `14→15` validada com atividade legada preservada e `race_events` vazia.
- Nenhuma dependência nova e nenhum dado real no diff.

### Decisões e observações

- **Sem backfill:** a migração não materializa evento a partir da meta; o fallback legado continua até o usuário criar a primeira prova.
- **Persistência antes da UI:** a tabela/repositório entram primeiro para que C3-05 possa evoluir gerador, adesão e telas sem uma segunda migração.
- **Telas inalteradas:** `TodayDecision`/`RaceEvent` ainda não são consumidos pelo Hoje; nenhum golden mudou.
- **Escopo respeitado:** taper/cutoff, replanejamento, regra de adesão, notificação e UI de prova permanecem pendentes.

### Próximo passo

1. Aplicar taper/cutoff por data e exclusão de eventos em gerador/replanejador/adesão/swapper.
2. Depois, casos de uso, notificação e UI de Perfil/Hoje/Plano com goldens.

## Sessão 2026-11-10 — C3-G1: desenho técnico do evento de prova

**Objetivo:** fechar os detalhes técnicos pendentes do ADR 0030 antes de qualquer código, sem implementar `RaceEvent`/migração ou alterar o comportamento atual.

### Concluído

- **Plano técnico:** criado `docs/PLANO_TECNICO_CICLO_3_EVENTO.md` com contrato de domínio, `TodayDecision`, schema Room 15, migração, vínculo com atividade, taper/cutoff, adesão, notificação, export/reset, matriz de testes e ordem do C3-05.
- **Decisões fechadas:** `RaceEvent` em `core:model`; `TodayDecision` em `core:domain`; nenhum backfill de `TrainingGoal`; `race_events` com `activeKey` único e `activityId` único/FK `SET NULL`; lixeira suspende e restaurar devolve o vínculo; adesão exclui datas de evento; taper por `targetDate - session.date`; cutoff 10/14 como `R-PLAN-10` LIMITED.
- **Transição de fonte:** evento `PLANNED` tem precedência sobre a meta legada; depois do primeiro evento, `TrainingGoal` não volta a planejar. `targetTimeSec` fica fora do fingerprint.
- **ADR 0030:** status atualizado para “desenho técnico C3-G1 concluído; implementação pendente” e §6 reconciliada com o plano.
- **Roadmap/arquitetura:** C3-G1 marcado como concluído (documentação) e C3-05 como próximo, aguardando execução.

### Evidências

- Nenhum arquivo de código, schema, migração, dependência ou golden foi alterado nesta sessão.
- Nenhum dado real no diff; working tree apenas documental.
- `./gradlew check :app:assembleDebug` permanece verde do commit anterior (`df4cdb6`).

### Decisões e observações

- **Sem backfill é a decisão conservadora:** `TrainingGoal` é objetivo declarado, não prova; materializar evento na migração poderia criar histórico e T4 falsos. O fallback legado cobre quem ainda não criou evento.
- **Evento no dia sempre vence:** inclusive `CANCELLED`/`NO_SHOW`; nenhum deles inicia recuperação ou libera treino automático, preservando a autoridade única.
- **Cutoff não é consenso:** `R-PLAN-10` será LIMITED e a copy não pode apresentar 10/14 como resultado direto de Bosquet/Mujika.
- **Escopo respeitado:** nenhuma linha de C3-05, F4 ou recuperação pós-prova foi implementada.

### Próximo passo

1. Executar C3-05 na ordem do plano técnico: model/domínio → Room 15 → casos de uso → gerador/replanejamento/notificação → UI/goldens.
2. Manter F4 (C3-G2) bloqueado até revisão de fontes/copy.

## Sessão 2026-11-10 — C3-03/04: briefing genérico e sheet no Hoje

**Objetivo:** transformar a prescrição persistida em um briefing determinístico e legível no Hoje, sem criar uma segunda decisão nem recalcular números com o perfil atual.

### Concluído

- **Domínio:** `SessionBriefing` imutável e `SessionBriefingEngine` puro em `core:domain/briefing`. O contrato copia título, tipo, duração, alvos, rationale, confiança e IDs da `DailyPrescription`; `briefingEngineVersion` (`session-briefing-v1`) identifica o template.
- **Fidelidade:** nenhum alvo é derivado no briefing; pace/FC/distância/zona/RPE são os persistidos. Sem calibração, o texto usa o RPE existente e não calcula pace/FC.
- **Copy genérica:** “Como correr” descreve esforço fácil/forte e repete apenas os alvos existentes; “Se estiver difícil” reduz/interrompe, não propõe treino alternativo e cita `R-SAFE-01` no contrato de auditoria.
- **Sem segmentos inventados:** a v1 não cria aquecimento, intervalos, séries, blocos ou alternativas; testes varrem a copy contra esses termos.
- **Histórico protegido:** `DONE`/`CLOSED` retornam `null`; o card continua mostrando `SessionExecution`, atividade vinculada ou motivo de encerramento persistidos. O gate status-aware do C3-01A permanece no `GetTodayPrescription`.
- **Hoje:** `TodayUiState` carrega `briefing` derivado da prescrição vigente em `todayState`. O card do treino ganha o CTA “Como correr hoje” apenas quando a sessão não está concluída; “Ver explicação” continua secundário.
- **Sheet:** reutiliza `ModalBottomSheet` e componentes/tokens do `core:designsystem` com as seções Foco → Alvo → Por que hoje → Como correr → Se estiver difícil, cabeçalho de confiança e fechar. Sem `R-`/`EV-` na superfície; estados loading, vazio e erro cobertos.
- **Acessibilidade:** headings semânticos, ordem de leitura verificada na árvore de semântica, alvos ≥ 48 dp, tema claro/escuro, tela estreita e fonte 200%.
- **Notificação:** permanece abrindo o Hoje (`meucoach://today`); ao abrir, o fluxo do Hoje revalida a prescrição vigente via `GetTodayPrescription` antes de oferecer o briefing.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate do parser FIT).
- `./gradlew :app:verifyRoborazziDebug` — verde; goldens do Hoje atualizados pelo novo CTA e novos goldens `today-briefing-dark/light`.
- **1.149 testes**, 0 falhas e 0 `@Ignore` (573 `:app`, 142 `core:data`, 407 `core:domain`, 27 `core:model`).
- `core:domain`: 97,70% de linhas, 81,74% de branches, 96,23% de instruções; parser FIT 93,01% de branches.
- Nenhuma migração, dependência nova ou dado real no diff.

### Decisões e observações

- **Briefing não decide:** é projeção read-only da prescrição; não lê perfil, clima ou carga e não pode produzir alvo diferente do persistido.
- **`R-SAFE-01` no contrato:** a seção “Se estiver difícil” usa a copy conservadora já aprovada e mantém o ID apenas na auditoria, nunca no sheet comum.
- **Sem persistência de texto:** como o PRD define, a versão do engine serve a determinismo/testes; não há reconstrução histórica.
- **Escopo respeitado:** evento de prova/F2, F4, recuperação pós-prova, segmentos estruturados, LLM e áudio continuam fora.

### Próximo passo

1. Validar o sheet em aparelho real com TalkBack, fonte 200%, claro/escuro e tela estreita (checklist manual do PRD §11.4).
2. Seguir para C3-G1/C3-05 somente após autorização e desenho técnico do evento de prova.

## Sessão 2026-11-10 — C3-02: avaliação ao salvar Perfil/Calibração

**Objetivo:** fechar o ciclo entre edição de perfil/calibração e o plano: avaliar T4 depois de toda escrita relevante e mostrar sugestão, `NoChange` ou limite seguro no Perfil, mantendo o Hoje como superfície da sugestão.

### Concluído

- **Rotas de escrita cobertas:** `OnboardingViewModel` (onboarding e edição de perfil) e `CalibrationViewModel` chamam `EvaluateReplan` após `saveProfile`. Falha na avaliação não transforma um salvamento válido em erro; onboarding sem plano apenas limpa o resultado.
- **Resultado compartilhado:** `ProfilePlanEvaluationStore` guarda em memória o resultado da avaliação disparada pelo salvamento. O `ReplanViewModel` o consome uma vez no Perfil, com validação de versão para descartar sugestão obsoleta, e cai numa avaliação automática quando não há resultado pendente.
- **Perfil:** `ProfileScreen` ganhou o card de sugestão com aceitar/recusar/suprimir, o card de `NoChange`/limite e o botão de dispensar; a mensagem é apresentada uma vez, sem repetir o mesmo aviso a cada abertura.
- **Hoje:** segue avaliando e exibindo a sugestão; o aceite no Perfil passa pelo mesmo `ApplyReplan` e revalida versão/inputs/fingerprint.
- **Reset:** `DataResetCoordinator` limpa o resultado pendente junto das preferências de replanejamento.
- **Testes:** +5 em `:app` (salvar perfil avalia e publica T4, salvar calibração avalia e publica, `refreshForProfile` mostra `NoChange` armazenado uma vez, card de sugestão no Perfil e mensagem dispensável). Nenhum assert existente foi reduzido.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate do parser FIT).
- `./gradlew :app:verifyRoborazziDebug --tests "*ProfileScreenshotTest" --tests "*ReplanScreenshotTest" --tests "*TodayScreenshotTest"` — verde; goldens de Perfil/Hoje/Replan sem alteração.
- **1.127 testes**, 0 falhas e 0 `@Ignore` (562 `:app`, 142 `core:data`, 396 `core:domain`, 27 `core:model`).
- `core:domain`: 97,77% de linhas, 81,82% de branches, 96,23% de instruções; parser FIT 93,01% de branches.
- Nenhuma migração, dependência nova ou dado real no diff.

### Decisões e observações

- **Resultado de UI não é decisão:** o store só transporta o resultado já calculado por `EvaluateReplan`; nenhuma regra de treino vive na tela.
- **Um aviso, não um nag:** `NoChange`/limite aparece após o salvamento e é consumido; aberturas seguintes não repetem a mesma mensagem. Sugestões continuam disponíveis porque o checkpoint não avança em `Suggest`.
- **Sugestão obsoleta é descartada:** se o plano já mudou de versão antes de o Perfil abrir, o resultado armazenado não é exibido; uma avaliação nova é feita.
- **Escopo respeitado:** briefing (C3-03/04), evento de prova/F2 e F4 continuam pendentes.

### Próximo passo

1. Validar a copy do card de Perfil com o usuário 0 e em aparelho real, incluindo fontes 200% e TalkBack.
2. Seguir para C3-03/C3-04 (briefing genérico e sheet) quando autorizado.



**Objetivo:** implementar o segundo item do Ciclo 3 com testes primeiro: fingerprint canônico/versionado do perfil, proveniência × checkpoint, T4 `PROFILE_CHANGED`, migração `13→14` e compare-and-apply do perfil dentro da mesma transação Room que valida a versão e grava a revisão.

### Concluído

- **Domínio (`PlanningFingerprint`):** `PlanningGoal` (somente as quatro distâncias suportadas), `PlanningProfileSnapshot` (experiência, pace de limiar, LTHR, esteira e objetivo), `PlanningFingerprint` (`planning-v1`) e `PlanningFingerprints.temporalContextHash` (`planning-context-v1`). Nome, avatar, peso, altura, sexo, cidade, coordenadas e `targetTimeSec` ficam fora; `null` é distinto de valor presente e disponibilidade continua em hash separado.
- **T4 no `PlanReplanner`:** `ReplanTrigger.PROFILE_CHANGED` e `ReplanCause` (`PROFILE_CHANGED`, `TIMEZONE_CONTEXT_CHANGED`, `MISSED_SESSIONS`, `AVAILABILITY_CHANGED`, `USER_REQUEST`). A sugestão guarda causa principal + lista completa; o rationale não atribui a mudança a um único fator quando há concorrência e cita `R-PLAN-09`.
- **Checkpoint × proveniência:** `ReplanResult.NoChange` carrega `PlanEvaluationCheckpoint`; `NoChange` e o primeiro encontro com plano legado avançam somente `lastEvaluated*`/`temporalContextHash`, sem incrementar versão nem inventar `generatedFrom*`.
- **Orquestração:** `ReplanContextBuilder` usa um único instante + fuso do perfil persistido para derivar `today`/`weekStart` e o hash temporal, sem depender do `ProfileTimeProvider` assíncrono. `EvaluateReplan` persiste o checkpoint em `NoChange`; `ApplyReplan`/`TrainingPlanRepository` releem o perfil na mesma transação e devolvem `STALE_PROFILE` se fingerprint ou contexto temporal divergirem.
- **Persistência (schema 14):** `weekly_plans` ganhou `generatedFromFingerprintVersion`, `generatedFromFingerprint`, `generatedFromProfileSnapshotJson`, `lastEvaluatedFingerprintVersion`, `lastEvaluatedFingerprint` e `temporalContextHash`; `weekly_plan_revisions` ganhou os pares anterior/novo de fingerprint, snapshot e contexto. Migração `13→14` preserva planos, sessões e revisões e deixa os campos novos `NULL` no legado. `saveWeek`, snapshots/`PlanJson`, export e reset preservam os campos.
- **Serialização e mapeamento:** `PlanningSnapshotJson` guarda só a allowlist; `ProfileMapper` centraliza o mapeamento perfil persistido ↔ domínio para a transação de T4.
- **App/UI:** `ReplanUi` entende `PROFILE_CHANGED`, fuso e múltiplas causas sem copy que atribua um único motivo. `ReplanViewModel` enfileira um pedido explícito que chegue enquanto uma avaliação automática termina, em vez de descartá-lo.
- **Testes:** +13 no domínio (fingerprint/allowlist/fuso/objetivo e T4/checkpoint/causas), +5 em `core:data` (migração `13→14`, checkpoint, preservação no `saveWeek`, `STALE_PROFILE` por perfil e por fuso) e +3 em `:app` (T4 via perfil, snapshot coerente de fuso/dia e reavaliação quando o perfil muda antes do aceite). O teste de supressão do `ReplanViewModel` cobre o enfileiramento do pedido explícito.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate do parser FIT).
- `./gradlew :app:verifyRoborazziDebug` — verde na reexecução isolada; nenhum golden foi alterado. `TrendsFullScreenshotTest`/`TrendsScreenshotTest` saíram com o gráfico Vico em branco sob carga, a mesma flakiness visual já registrada e sem relação com o diff.
- **1.122 testes**, 0 falhas e 0 `@Ignore` (557 `:app`, 142 `core:data`, 396 `core:domain`, 27 `core:model`).
- `core:domain`: 97,77% de linhas (3.806/3.893), 81,82% de branches (2.764/3.378), 96,23% de instruções (26.709/27.756).
- Parser FIT: 93,01% de branches (572/615).
- Schema `14.json` exportado; migração `13→14` coberta com plano, sessão e revisão legados preservados e campos novos `NULL`.
- Nenhuma dependência nova, dado real no diff ou migração destrutiva.

### Decisões e observações

- **Allowlist, não hash de tudo:** o fingerprint só inclui campos que alteram plano/alvos; `inputsHash` passou a usar o fingerprint + contexto temporal + disponibilidade, então mudanças de peso/cidade não invalidam uma sugestão.
- **Legado honesto:** plano v12/v13 não recebe fingerprint retroativo. O primeiro encontro grava só o checkpoint avaliado; a proveniência só nasce no aceite de uma revisão.
- **Aceite atômico:** a checagem de perfil/fuso acontece dentro do `withTransaction` de `applyReplan`, junto de versão, inputs, disponibilidade e sessões protegidas; nenhum candidato obsoleto é aplicado.
- **Escopo respeitado:** C3-02 (avaliar ao salvar Perfil/Calibração e UI dedicada), briefing (C3-03/04), evento de prova/F2 e recuperação pós-prova não foram iniciados.

### Próximo passo

1. Autorizar C3-02: avaliar após salvar Perfil/Calibração, mostrar sugestão/`NoChange`/limite no Perfil e no Hoje e validar a copy com o usuário 0.
2. Validar em aparelho o T4 completo (editar experiência/objetivo/fuso, ver sugestão, aceitar e conferir o diff) com dados locais privados.
3. Manter evento de prova, briefing e F4 fora do escopo até os gates definidos.

## Sessão 2026-11-10 — C3-01A: guarda diária de iniciante

**Objetivo:** implementar o primeiro item do Ciclo 3 com testes primeiro: `QUALITY → EASY` quando o perfil vigente é `BEGINNER` e a sessão de hoje está `PLANNED`, citando `R-PRESC-04`, sem alterar o plano persistido, sem criar sessão, sem pedir aceite e sem reescrever `DONE`/`CLOSED`.

### Concluído

- **Domínio (`DailyPrescriptionEngine`):** `DailyPrescriptionInput` passou a carregar `sessionStatus` (default derivado da sessão planejada). A guarda `beginnerGuard` só ativa com `QUALITY` + `Experience.BEGINNER` + `SessionStatus.PLANNED`; o resultado usa o caminho `DOWNGRADE` já existente, com motivo “seu nível é iniciante e o treino forte fica para depois” no `rationale`, `R-PRESC-04` + `R-PRESC-02` nas regras e evidências do plano preservadas.
- **Confiança preservada:** a guarda é política de produto e não reduz a confiança dos dados; a decisão mantém a confiança calculada por prontidão, plano, carga e calor.
- **Versionamento:** `PrescriptionPolicy.ENGINE_VERSION` subiu para `daily-prescription-v2` e `sessionStatus` entrou no `inputsHash`, para a nova decisão não ser confundida com a versão anterior.
- **Orquestração status-aware (`GetTodayPrescription`):** o caso de uso lê a sessão de hoje e passa o status ao domínio. Dia `DONE`/`CLOSED` com prescrição persistida devolve a versão persistida sem recalcular; sem versão persistida, a decisão é apenas exibida e não é gravada. O caminho `PLANNED` continua persistindo/versionando como antes.
- **Catálogo:** `R-PRESC-04` entrou no `ExplanationCatalog` com título curto, sem jargão na superfície comum.
- **Testes:** +4 no domínio (guarda com iniciante, não-iniciante mantém, `DONE` e `CLOSED` não recebem a guarda) e +6 em `:app` (guarda com plano persistido intacto, não-iniciante, `DONE` preservando a versão anterior, `CLOSED` por doença/lesão, `CLOSED` por pulo e dia concluído sem prescrição persistida não sendo gravado). O teste `TodayViewModelPersistTest` ficou determinístico com `FakeTimeProvider` na segunda-feira, corrigindo dependência da data real (terça sem disponibilidade).

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate do parser FIT).
- `./gradlew :app:verifyRoborazziDebug` — verde na repetição; nenhum golden foi alterado. `TrendsFullScreenshotTest.volumeDark` saiu com o gráfico Vico em branco uma vez sob carga, passou isolado e na suíte completa (mesma família de flakiness já registrada), sem reduzir assert.
- **1.101 testes**, 0 falhas e 0 `@Ignore` (554 `:app`, 137 `core:data`, 383 `core:domain`, 27 `core:model`).
- `core:domain`: 97,79% de linhas (3.680/3.763), 81,96% de branches (2.703/3.298), 96,11% de instruções (26.015/27.069).
- Parser FIT: 93,01% de branches (572/615).
- Nenhuma migração, dependência nova, schema alterado ou dado real no diff.

### Decisões e observações

- **Regra no domínio, status na orquestração:** a UI continua sem calcular treino; `GetTodayPrescription` escolhe o contexto e o `DailyPrescriptionEngine` aplica a guarda.
- **Histórico não é recalculado:** `DONE`/`CLOSED` com prescrição persistida retornam exatamente a versão anterior; mesmo que o perfil mude depois, não nasce uma prescrição retroativa.
- **Plano intacto:** a guarda só produz uma nova `DailyPrescription`; nenhum caminho escreve em `weekly_plans`/`planned_sessions`.
- **Flakiness pré-existente:** em uma execução completa, `MetricsImportViewModelTest`, `TutorialSystemBackTest` e `TodayViewModelPersistTest` falharam por `Dispatchers.Main` concorrente/exceção não capturada antes do teste; todos passaram isolados e na reexecução dedicada de `:app:testDebugUnitTest`, e o `check` final ficou verde. Nenhum assert foi reduzido.
- **`Spotless`:** a execução de `spotlessApply` também removeu espaços finais de `docs/AUDITORIA_TECNICA_PRD_CICLO_3.md`, arquivo não versionado que já existia e bloqueava o gate; nenhuma alteração de conteúdo.
- **Escopo respeitado:** C3-01B (fingerprint/T4/migração), briefing, evento de prova/F2 e recuperação pós-prova não foram iniciados.

### Próximo passo

1. Autorizar C3-01B (fingerprint versionado, proveniência/checkpoint, T4, migração e compare-and-apply atômico).
2. Validar em aparelho o card de hoje com perfil iniciante e uma qualidade planejada, incluindo o sheet “Por que este treino?”.
3. Manter FR-207, FR-206 e F4 fora do escopo até os gates definidos no PRD v0.2.

## Sessão 2026-11-08 — ADR 0028 extraído e aceito

**Objetivo:** formalizar a decisão do replanejamento versionado depois de R-01/R-02/R-03, sem alterar código ou comportamento.

### Concluído

- **Novo ADR:** `docs/adr/0028-versioned-plan-replanning.md` com contexto, problema, decisão (geração do futuro, proteção de hoje/passado/`DONE`/`CLOSED`, versionamento, gatilhos T1/T2/T3, sugestão, aceite transacional, `PLAN_REPLACED`), alternativas, justificativa, consequências, riscos, impactos, dependências, PRD e notas de implementação.
- **Decisões registradas:** A1/A2/A5/A6 aplicadas; `inputsHash` é auditoria da versão vigente, não guarda de obsolescência; recusa por proposta (`semana + versão + hash`) e supressão até o fim do dia; prescrição de hoje intacta.
- **`DECISIONS.md` 1.4:** ADR 0028 na tabela como “Aceito — implementado em R-01/R-02/R-03”; ADR 0027 continua proposto.
- **`ARCHITECTURE.md` 1.7:** ADR 0028 na lista e §6.4 linkado; reconciliação atualizada.
- **`ROADMAP.md` 1.8 e plano do ciclo 2 v0.7:** status e referências atualizados; 0028 extraído, 0027 pendente.
- **Copy:** par `Agora não` × `Não sugerir hoje` registrado como decisão do usuário 0.

### Evidências

- Nenhuma alteração de código, schema, dependência ou teste; apenas documentação.
- `./gradlew spotlessCheck` — verde.
- Nenhum dado real no diff.

### Decisões e observações

- **ADR 0028 aceito, não reescrito:** o conteúdo do §4 do plano foi consolidado no arquivo definitivo; o plano permanece como registro histórico e aponta para o ADR.
- **ADR 0027 segue proposto:** A3/A4/A7 continuam bloqueando G-03 e a extração do ADR da sessão guiada.
- **Sem mudança de comportamento:** a extração não altera `PlanReplanner`, schema, UI ou prescrição.

### Próximo passo

1. Fechar A3/A4/A7 com o usuário 0.
2. Iniciar G-01 (`GuidedCueEngine` puro) e G-02 (persistência) quando as decisões de G estiverem claras.
3. Manter FR-011, N-03, N-05 e P1-12 no backlog.

## Sessão 2026-11-08 — R-03: replanejamento no app/UI

**Objetivo:** implementar R-03 do ciclo 2: casos de uso `EvaluateReplan`/`ApplyReplan` sem repetir a regra do `PlanReplanner`, sugestão por dia com aceitar/recusar/suprimir, reavaliação quando versão/hash mudam, selo de versão, diff “o que mudou”, botão explícito e copy sem culpa — sem tocar na prescrição de hoje nem em sessões passadas/hoje ou futuras `DONE`/`CLOSED`.

### Concluído

- **Contexto compartilhado:** `ReplanContextBuilder` lê o plano versionado, perfil, prontidão, carga, semana anterior, posição no bloco e datas de doença do check-in; captura o baseline de disponibilidade quando ele é desconhecido, sem inferir mudança histórica. `readinessResult`/`buildLoadSnapshot` saíram da UI para `:app/application`, para o caso de uso não depender de Compose.
- **`EvaluateReplan`:** monta o `ReplanInput` e delega ao `PlanReplanner`; devolve `Suggestion` com o candidato mesclado e o diff, `NoChange` com o motivo ou `Unavailable` quando não há semana. Avaliação automática usa os gatilhos T1/T2; o pedido explícito usa T3.
- **`ApplyReplan`:** relê o estado, exige a `expectedVersion`, recalcula o `inputsHash` e chama `applyReplan` transacional com esse hash. Versão, data ou inputs diferentes devolvem `Stale` com uma avaliação nova; conflito protegido/candidato inválido devolve `Rejected`. Nenhum candidato obsoleto é aplicado.
- **Diff de apresentação:** `ReplanDiff` compara somente sessões estritamente futuras `PLANNED` (adicionada, removida ou alterada por tipo/título/duração/alvos/regras/evidências). É apresentação, não regra de treino.
- **Sugestão por dia:** `ReplanSuggestionStore` guarda em SharedPreferences a recusa daquela proposta (semana + versão + hash dos inputs) e a supressão até o fim do dia. Recusar não impede uma proposta de versão/inputs diferentes; suprimir esconde só as automáticas, e o botão explícito continua funcionando. O reset limpa a preferência.
- **`ReplanViewModel`:** avalia no resume do Hoje, oferece aceitar/recusar/suprimir, reavalia no aceite obsoleto e recarrega versão e último diff. Mensagens passivas explicam sucesso, obsolescência, `NoChange` e falha sem culpa.
- **UI do Hoje:** o card do plano ganhou selo `v{n}`, “Ver o que mudou” (quando existe revisão) e “Replanejar minha semana” (quando há futuro). A sugestão aparece como card com versão `v1 → v2`, o que muda, confiança e ações; “Ver o que mudou” abre um sheet com a revisão aceita. A prescrição de hoje não é recalculada pelo aceite.
- **Leitura da revisão:** `TrainingPlanRepository.getLatestRevision` + `PlanJson.sessionsFromJson` reconstroem as sessões substituídas do snapshot para o diff persistido, sem novo schema.
- **Testes:** +27 em `:app` — 7 de `EvaluateReplan`, 4 de `ApplyReplan` (preservação de hoje/passado/`DONE`, prescrição intacta, versão obsoleta, inputs alterados e semana removida), 6 de `ReplanViewModel` (sugestão, supressão, recusa, aceite, stale e ausência de semana), 3 de `ReplanSuggestionStore`, 3 de UI do Hoje, 2 de screenshot do card de replanejamento e 2 capturas novas do card do plano no Hoje (`today-plan-dark`, `today-plan-light`), além de `replan-dark`/`replan-light`. `TrainingPlanRepositoryTest` ganhou asserções do snapshot reconstruído. Nenhum assert foi reduzido.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate do parser FIT).
- `./gradlew :app:verifyRoborazziDebug` — verde após gravar os 4 goldens novos; os goldens existentes do Hoje não mudaram (o card do plano fica abaixo da dobra na captura principal).
- **1091 testes**, 0 falhas e 0 `@Ignore` (548 `:app`, 137 `core:data`, 379 `core:domain`, 27 `core:model`).
- `core:domain`: 97,79% de linhas (3.668/3.751), 81,91% de branches (2.690/3.284), 96,10% de instruções (25.941/26.995); sem alteração de domínio nesta entrega.
- Parser FIT: 93,01% de branches (572/615).
- Nenhuma migração, dependência nova ou dado real no diff.

### Decisões e observações

- **Sem regra nova:** o app só coleta estado e apresenta; `PlanReplanner` e os guardrails existentes continuam sendo a única autoridade.
- **Obsolescência em duas camadas:** a `expectedVersion` é checada antes da transação e o `currentInputsHash` é recalculado no aceite; o repositório repete a checagem dentro do `withTransaction`. Quando algo muda, a UI recebe uma sugestão nova em vez de aplicar a antiga.
- **`inputsHash` continua auditoria:** não é comparado com a versão vigente; o aceite usa versão + inputs recalculados + baseline de disponibilidade, como registrado no R-02.
- **Prescrição de hoje intacta:** a revisão só toca `date > today`; o teste chama `GetTodayPrescription` antes/depois e confirma o mesmo `id` e uma única versão persistida quando a confiança do plano não muda.
- **Proteção preservada de ponta a ponta:** a UI nunca mostra sessões protegidas no diff, o `PlanReplanner` as copia e o repositório aborta se o conteúdo protegido mudar.
- **Copy revisada:** “Dá para ajustar o resto da semana”, “Agora não” e “Não sugerir hoje” evitam culpa e prometem somente o futuro. O par `Agora não` × `Não sugerir hoje` foi fechado com o usuário 0 para distinguir “esta proposta” de “o resto do dia” sem o verbo ambíguo “mostrar”; o texto está em `docs/COMMUNICATION.md` §6.7.
- **Flakiness observada:** `HealthMetricsScreenshotTest.healthRecoveryChartsDark` saiu com o gráfico em branco numa execução completa de `verifyRoborazziDebug` sob carga e passou isolado; é a mesma família de flakiness visual já tratada com frames/pausa, não tem relação com R-03 e nenhum assert foi alterado. `MetricsImportViewModelTest`/`TutorialSystemBackTest` seguem como item separado de estabilização sob concorrência com lint.

### Próximo passo

1. Copy de recusa revisada com o usuário 0: `Agora não` (esta proposta) × `Não sugerir hoje` (sugestões automáticas até amanhã). Validar em aparelho real a leitura dessa diferença.
2. Validar em aparelho real o fluxo completo (sugestão automática, aceite, versão e diff) com dados locais privados.
3. Manter A3/A4/A7 pendentes; G-03 continua bloqueado. Considerar um item separado para estabilizar a suíte `:app`/goldens sob concorrência com lint.

## Sessão 2026-11-08 — R-02: persistência versionada do replanejamento (`core:data`)

**Objetivo:** implementar R-02 do ciclo 2: migração `12→13`, snapshot append-only das revisões, aceite condicional e transacional do candidato do `PlanReplanner`, captura explícita do baseline de disponibilidade e inclusão no export/reset.

### Concluído

- **Schema 13:** `weekly_plans` ganhou `version` (default 1), `revisionReason`, `revisedAt`, `inputsHash` e `availabilityHash`; nova tabela append-only `weekly_plan_revisions` com FK `CASCADE` para a semana, versões/hashes anterior e novo, versão do gerador, snapshots JSON do plano e das sessões futuras substituídas, trigger, motivo, regras/evidências, confiança e `createdAt`. Migração `12→13` preserva planos/sessões campo a campo e deixa hashes legados `NULL` (desconhecidos), sem inventar histórico.
- **Aceite transacional (`TrainingPlanRepository.applyReplan`):** valida `expectedVersion`, o baseline de disponibilidade e, quando fornecido, o `currentInputsHash` recalculado; insere o snapshot, apaga apenas sessões futuras `PLANNED`, insere candidatas com conflito `ABORT` (nunca `REPLACE`), recalcula os agregados a partir do candidato, incrementa `version` e mantém `createdOn`. Sessões de hoje/passadas e futuras `DONE`/`CLOSED` são preservadas; qualquer conflito aborta e reverte a transação.
- **Baseline de disponibilidade:** `captureAvailabilityBaseline` grava o hash apenas quando ele é desconhecido (planos migrados ou primeira versão), sem sobrescrever um baseline conhecido e sem criar revisão falsa.
- **Leitura versionada:** `StoredWeeklyPlan` + `getWeekRecord` expõem plano, versão, motivo/data da revisão e hashes para o R-03 consumir sem recalcular nada.
- **Export/reset:** o JSON ganhou `weeklyPlanRevisions` e os novos campos do plano; o reset apaga as revisões antes dos planos e reporta `planRevisions` em `UserDataDeletion`.
- **Serialização compartilhada:** `PlanJson` unifica o formato do export e dos snapshots de revisão (plano, sessões e revisão), evitando duas representações divergentes.
- **Versão do gerador:** `WeeklyPlanGenerator.ENGINE_VERSION = "weekly-plan-v1"` registrada em cada revisão.

### Evidências

- `./gradlew check :app:assembleDebug` — verde (testes, `spotlessCheck`, lint, Kover e gate do parser FIT).
- `./gradlew :app:verifyRoborazziDebug` — verde (nenhum golden de UI mudou).
- **1064 testes**, 0 falhas e 0 `@Ignore` (521 `:app`, 137 `core:data`, 379 `core:domain`, 27 `core:model`).
- `core:domain`: 97,79% de linhas (3.668/3.751), 81,91% de branches (2.690/3.284), 96,10% de instruções (25.941/26.995).
- `core:data`: +10 testes — migração `12→13` (campos novos, hashes nulos, FK/cascade) e 9 casos de `applyReplan`/baseline (aceite, versão obsoleta, inputs recalculados, disponibilidade obsoleta, nova revisão após mudança de inputs, `DONE`/`CLOSED` protegidos, rollback integral, recálculo de agregados e captura de baseline). As asserções de export/reset foram estendidas nos testes existentes de `UserDataRepository`.
- Schema `13.json` exportado em `core/data/schemas/`; nenhum dado real no diff.

### Decisões e observações

- **`inputsHash` é auditoria, não guarda de obsolescência:** ele registra os inputs que produziram a versão vigente (o `expectedInputsHash` aceito). Comparar esse valor com uma sugestão nova rejeitaria revisões legítimas sempre que a prontidão/carga mudasse; por isso o aceite usa `expectedVersion` + baseline de disponibilidade + `currentInputsHash` recalculado (opcional, para o R-03). A decisão está registrada no plano do ciclo 2 (§5.4).
- **Validação dentro da transação:** a checagem de versão/hash e a escrita acontecem no mesmo `withTransaction`; um caso de uso que lesse antes poderia aceitar um candidato obsoleto numa corrida.
- **R-02 não toca em UI nem em regra de treino:** o `ApplyReplan` app-facing (reavaliar e chamar a transação) e a sugestão por dia ficam no R-03, junto com o selo de versão/diff.
- **`saveWeek` preserva metadados de revisão** ao re-salvar a mesma semana, para não zerar versão/hashes silenciosamente; o caminho de revisão continua sendo `applyReplan`.
- **Flakiness de `:app`** observada em execuções concorrentes com lint (`MetricsImportViewModelTest`/`TutorialSystemBackTest`) não se reproduziu nesta execução única de `check`; permanece como item separado de estabilização, sem relação com o diff de R-02.

### Próximo passo

1. R-03: `EvaluateReplan`/`ApplyReplan` app-facing, sugestão por dia com aceitar/recusar e invalidação se versão/hash mudar, selo de versão + diff, goldens e copy revisada.
2. Manter A3/A4/A7 pendentes; G-03 continua bloqueado.
3. Considerar um item separado para estabilizar a suíte `:app` sob concorrência com lint.

## Sessão 2026-11-08 — R-01: replanejamento puro da semana (`core:domain`)

**Objetivo:** implementar R-01 do ciclo 2 com testes primeiro, escopo restrito a `core:domain`: `PlanReplanner` determinístico que avalia desvios, regenera apenas o futuro da semana e devolve sugestão auditável ou `NoChange`.

### Concluído

- **Contratos:** `ReplanTrigger` (T1/T2/T3), `ReplanSuggestion`, `ReplanResult` (`Suggest`/`NoChange`) e `ReplanInput` em `core/domain/replan`.
- **T1 (adesão):** conta sessões `PLANNED` passadas, a partir de `createdOn`, treináveis e fora de `nonTrainablePastDates`; não fecha sessões automaticamente (A5). O limiar é configurável, com default 2 como heurística de produto (A6), sem tratamento científico.
- **T2 (disponibilidade):** hash SHA-256 determinístico e independente da ordem do mapa; hash igual não dispara. Baseline desconhecido (`null`) nunca é inferido como mudança: o resultado é `NoChange` com o hash atual para ser persistido como referência.
- **T3 (pedido explícito):** força a avaliação mesmo sem T1/T2.
- **Geração e merge:** `WeeklyPlanGenerator` recebe `today`, gera só o futuro, e o replanejador preserva hoje/passado e sessões futuras `DONE`/`CLOSED` campo a campo. `createdOn` original é mantido (A1).
- **Validação da semana mesclada:** máximo de 2 qualidades, um único longão, espaçamento qualidade↔qualidade e qualidade↔longão, e disponibilidade dos dias futuros. Sessões concluídas contam para os limites.
- **Teto conservador:** a revisão não pode aumentar volume/duração futura nem adicionar qualidade além da intenção futura vigente; quando não há como validar, retorna `NoChange` (nada é aplicado silenciosamente).
- **`NoChange` semântico:** compara data, tipo, título, duração, alvos, regras e evidências — uma mudança só de alvos/regras já produz sugestão.
- **Auditoria:** `expectedVersion`, `expectedInputsHash`, `expectedAvailabilityHash` e `availabilityHash` na sugestão; sem `R-PLAN-09` e sem citar `R-PLAN-01`; os IDs vêm do plano efetivamente regenerado.
- **Testes:** 28 novos em `PlanReplannerTest`, cobrindo limiar 1/2, `createdOn`, REST/doença, T2 igual/diferente/desconhecido, T3, troca manual, teto de volume/qualidade, qualidade/longão já concluídos, estados protegidos, semana/futuro ausentes, disponibilidade vazia e determinismo/hashes.

### Evidências

- `./gradlew :core:domain:test --tests "*PlanReplannerTest"` — 28 testes, verde.
- `./gradlew check` — verde (inclui `spotlessCheck`, lint, Kover e gate do parser FIT).
- `core:domain`: 379 testes, 0 falhas; 97,76% de linhas, 81,91% de branches e 96,09% de instruções.
- Nenhuma migração, dependência, UI ou alteração de schema; nenhum dado real no diff.

### Decisões e observações

- **A1/A5/A6 aplicadas:** `createdOn` preservado na semana vigente, contagem sem fechamento e limiar 2 como produto. A2 descreve a persistência de R-02, ainda não implementada.
- **Conservador por desenho:** os cenários em que a regeneração aumentaria carga, moveria uma qualidade perdida para o futuro ou violaria espaçamento retornam `NoChange`; a sugestão é sempre explícita.
- **Escopo respeitado:** apenas `core:domain` foi alterado. R-02 (migração/snapshot/`ApplyReplan`), R-03 (UI/caso de uso) e toda a sessão guiada permanecem pendentes; A3/A4/A7 continuam bloqueando G-03.
- **Observação de suíte:** em execuções de `check`/build concorrentes com lint, dois testes de `:app` falharam por timeout ou exceção vazada (`MetricsImportViewModelTest` e `TutorialSystemBackTest`); ambos passam isolados e na execução dedicada de `:app`, sem relação com este diff.

### Próximo passo

1. R-02: migração `12→13`, tabela append-only de revisões, `ApplyReplan` transacional com `expectedVersion`/hashes e inclusão no export/reset.
2. R-03: caso de uso e UI da sugestão (aceitar/recusar), selo de versão e diff, com goldens.
3. Fechar A3/A4/A7 antes de iniciar G-03.

## Sessão 2026-11-08 — Auditoria técnica do plano do ciclo 2

**Objetivo:** auditar a viabilidade do plano proposto para sessão guiada e replanejamento antes de qualquer código. A feature 2 (captura automática via Health Connect) permanece fora do escopo desta proposta.

### Concluído

- **Documento revisado:** `docs/PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md` v0.3; decisões do replanejamento registradas e handoff de R-01 preparado. ADRs 0027/0028 ainda não foram extraídos nem aprovados.
- **Decisões de replanejamento confirmadas por Rafael:** manter `createdOn` na semana vigente; uma linha vigente + snapshots completos append-only para persistência; contar sessões passadas `PLANNED` elegíveis sem fechá-las automaticamente; T1 = 2 sessões elegíveis (heurística de produto, não ciência).
- **Base factual verificada no código** antes de escrever (§2 do documento): cronômetro em memória em `TodayScreen` (FR-002), rejeição de `GUIDED` em `CompleteSession`, ausência de `recordGuidedExecution`/TTS/foreground service para sessão, PK `weekStart` em `weekly_plans` sem colunas de versão, ID determinístico de sessão, `createdOn`/N-02, `srpe()` existente e não coletado, schema v12.
- **Especificação R-01 (ainda não implementada):** o plano exige validar a semana mesclada com sessões concluídas, não repor carga perdida, recalcular agregados, preservar estados protegidos e rejeitar sugestões obsoletas. Snapshots devem guardar hashes/metadados; hashes legados ficam desconhecidos. FR-011 continua pendente.
- **Proposta de sessão guiada (ainda não implementada):** cues temporais sem estrutura de intervalos; coleta de RPE sem sRPE na carga nesta entrega; pausas, reinício, TTS, notificação/FGS e reset com época têm gates documentados.
- **Plano técnico:** migrações propostas 12→13 e 13→14; as etapas são sequenciais. As 7 entregas R-01..R-03/G-01..G-04 mantêm gates, testes e documentação.
- **Checklist (§10):** 7 decisões (A1–A7), 8 verificações de código (V1–V8) e 4 verificações de documento/ciência (O1–O4). A1/A5/A6 governam R-01; A2 define a persistência de R-02. A3/A4/A7 e decisões de G seguem pendentes.

### Evidências

- Nenhuma alteração de código, schema, dependência ou teste; somente documentação.
- Nenhum dado real no diff. Documentação Android atual consultada para tipos de foreground service, TTS e permissão de notificações.

### Decisões e observações

- **Sem implementação nesta sessão:** a aprovação do escopo R-01 não aprova os ADRs 0027/0028 por inteiro. R-01 pode avançar na próxima sessão; A3/A4/A7 continuam bloqueando G-03.
- **Ordem proposta:** replanejamento primeiro, sessão guiada depois. Migrações 12→13→14 são sequenciais; o documento não propõe trabalho paralelo nelas.
- **Guardas mantidas:** sem LLM, sem GPS/BLE, sem dependência nova; replanejamento não inventa regras fisiológicas e sessão guiada não produz sRPE nesta etapa.

### Próximo passo

1. Passar `docs/PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md` v0.3 ao próximo modelo como instrução de handoff.
2. O próximo modelo implementa R-01 com testes primeiro, limitado a `core:domain`; nenhuma implementação ou teste foi feito nesta sessão.
3. Manter R-02/R-03 e G-01..G-04 sujeitos aos gates do plano; G-03 permanece bloqueada até fechar A3/A4/A7.

## Sessão 2026-11-08 — Reatividade no import e clareza do treino concluído

**Objetivo:** fazer o app guiar o usuário no momento em que ele importa uma corrida e deixar explícito, na tela Hoje, que o treino do dia já foi feito — incluindo o que significa “feito sem registro”.

### Concluído

- **Oferta reativa no import:** `ImportedRunPromptStore` (fila durável em SharedPreferences, `StateFlow` e `commit()` para sobreviver ao worker), `OfferImportedRun` (avalia corrida/esteira do dia local, plano existente, sessão `PLANNED` ou `DONE`, doença, vínculo existente) e gancho em `StagedImportProcessor` após `Imported`/`Duplicate`, sem transformar import bem-sucedido em job falho.
- **Overlay global:** `ImportedRunPromptViewModel` + `ImportedRunPromptHost` no `MainContent`, com três modos — **oferta** (“Usar como treino de hoje” / “Só salvar no app”), **aviso** (sessão já concluída com evidência forte) e **correção** (sessão `MANUAL`: “Usar esta corrida” / “Manter sem registro”). O vínculo usa `CompleteSession` com evidência `ACTIVITY`; erros aparecem no próprio diálogo; o sucesso limpa a fila. O prompt aparece independentemente da aba e também no share intent.
- **Correção do “fiz sem registro”:** `ReplaceManualCompletion` + `SessionExecutionRepository.replaceManualWithActivity` trocam um `DONE`/`MANUAL` pela corrida do mesmo dia, de forma transacional: a execução existente vira `ACTIVITY` com duração/distância reais (RPE manual descartado) e a sessão mantém data e vínculo 1:1. O card do Hoje ganhou “Corrigir registro” quando há corrida compatível; `ACTIVITY`, `GUIDED` e `LEGACY_UNVERIFIED` continuam somente aviso.
- **Card do treino de hoje:** sessão `DONE` mostra selo “Concluído”, nota de evidência, bloco “FEITO” com duração/distância/pace/RPE reais e bloco “PLANEJADO” com os alvos; botões iniciar/trocar/concluir somem e “Ver corrida” abre o detalhe. Sessão `CLOSED` mostra o motivo e também não oferece ações.
- **Explicação do “feito sem registro”:** o card do Hoje diz que o treino foi concluído sem vincular corrida e não entra em volume/carga/zonas; o plano da semana repete a explicação no dia com evidência `MANUAL`.
- **Reset:** `DataResetCoordinator` limpa a fila de ofertas junto com as demais preferências de UI.
- **Testes:** +24 em `:app` (avaliação da oferta, ViewModel/diálogo do overlay, correção de `MANUAL`, selo/resumo do Hoje, nota manual e resumo de execução no `TodayViewModel`) e +3 em `core:data` (substituição transacional, rejeição de sessão não manual e de corrida já vinculada). `TutorialViewModelTest` deixou de depender da data real (falhava aos domingos, quando a disponibilidade Mon/Wed/Sat não gera sessões) e os testes Robolectric passaram a usar `android.app.Application` (`robolectric.properties`), eliminando o vazamento de coletores do `MeuCoachApplication` entre testes.

### Evidências

- `./gradlew check :app:assembleDebug` — verde.
- `./gradlew :app:verifyRoborazziDebug` — verde; goldens de Hoje sem alteração (o estado planejado não mudou).
- **1026 testes**, 0 falhas e 0 `@Ignore` (521 `:app`, 127 `core:data`, 351 `core:domain`, 27 `core:model`).
- Nenhuma migração de Room, dependência nova ou alteração de schema.

### Decisões e observações

- **Nunca vincular sozinho:** a oferta é uma pergunta; rejeitar mantém a sessão `PLANNED` e a corrida como treino livre.
- **Convite só no dia:** corrida de outro dia, dia sem plano, dia de descanso, doença, sessão encerrada ou corrida já vinculada não geram prompt.
- **Já concluído com evidência forte vira aviso:** `ACTIVITY`, `GUIDED` e `LEGACY_UNVERIFIED` não são reescritos; a corrida importada fica como treino livre. A exceção é `MANUAL`, que pode ser corrigido com confirmação explícita.
- **Correção de “fiz sem registro”:** `ReplaceManualCompletion` + `replaceManualWithActivity` atualizam a execução no lugar e trocam a evidência para `ACTIVITY`, mantendo a data e o vínculo 1:1. O RPE manual é descartado junto com a declaração; a oferta aparece no overlay do import e no botão “Corrigir registro” do card concluído.
- **Persistência de UI, não de treino:** a fila de ofertas é preferência de interface em SharedPreferences; nenhum dado de saúde novo é persistido.
- **Flakiness tratado:** `MetricsImportViewModelTest` estourava timeout e `TutorialSystemBackTest` recebia exceção de banco de outro teste (`no such table: athlete_profile`) em execuções completas. A causa provável era o `MeuCoachApplication` real iniciando coletores de escopo de aplicação em cada teste Robolectric; os testes passaram a usar `android.app.Application` via `robolectric.properties`. Os goldens de gráficos (`HealthMetricsScreenshotTest` e `TrendsFullScreenshotTest`) ganharam mais frames e uma pausa real antes da captura, porque o Vico podia sair em branco sob carga. Nenhum assert foi reduzido.

### Próximo passo

1. Validar no aparelho o overlay após importação pelo seletor e pelo share intent, com o app aberto e após morte do processo.
2. Revisar a copy do aviso de treino já concluído e da correção de “fiz sem registro” com o usuário 0.
3. Cobrir também a correção pelo detalhe da atividade no futuro (hoje ela parte do overlay ou do card do Hoje).

## Sessão 2026-11-06 — C1-06: verdade documental, ADRs e regressões finais

**Objetivo:** impedir que a documentação descreva um app que não existe, reconciliando arquitetura, dados, testes, produto, PRD e roadmap com o schema v12 e as regras de evidência.

### Concluído

- **`ARCHITECTURE.md` 1.4:** módulos reais (5) separados dos planejados (`:core:testing`, features); fluxo `plano → prescrição → execução`; `TimeProvider`, prescrição/evidência, lixeira/época; persistência no schema v12 com as 12 entidades e migrações 1→12; export padrão sem lixeira; ADRs 0022–0026 linkados.
- **`DATA_MODEL.md` 1.3:** seção explícita de persistido × derivado; `DailyPrescription` documentada; campos reais de perfil (`name`/`avatarPath`/`treadmillAccess`) e check-in (`illnessOrInjury`/`heatLevel`); `Readiness`, `Recommendation`, `RecommendationRule`, `SessionFeedback` e `evidence.json` deixaram de ser descritos como existentes; status `TRASH_CONFLICT`; 9→10 documentada.
- **`TESTING.md` 1.4:** 46 goldens reais agrupados, ausência de instrumentados/E2E automatizado, gates reais de cobertura (só `core:domain` e parser FIT), Kotest/MockK/Turbine removidos da stack, 9 cenários de `Cycle1RegressionTest` e subseção dos testes do ciclo 1.
- **`PRODUCT.md` 1.2:** revisão registrada, escopo com conclusão por evidência e lixeira de 7 dias, correção de “4 módulos” e da nota de reconciliação.
- **`ROADMAP.md` 1.3:** ciclo 1 concluído com status por entrega, até 2 qualidades no plano, “Iniciar” como prévia (não sessão guiada persistente) e critérios de MVP separando capacidade entregue de aceitação (P1-12).
- **`PRD_COACH_CORRIDA.md`:** §0.4 “Reconciliação pós-auditoria” mapeia BUG-01/02, SEC-01/02, BUG-09, N-04 e ARCH-01/04 para as entregas; FR-001/003/009 marcados como implementados; FR-009 passa de 30 para 7 dias; FR-004/005 registram o que ainda não foi feito.
- **`DECISIONS.md` 1.2:** status de implementação dos ADRs 0022–0026; 0026 permanece “aceito parcialmente”.
- **`README.md`:** 999 testes, Room v12, módulos reais, stack de testes sem dependências inexistentes, Detekt como planejado.
- **`SPORTS_SCIENCE.md`:** §8.11 formaliza a prescrição do dia (`KEEP`/`REDUCE`/`DOWNGRADE`/`REST`/`NO_PLAN`) e a evidência de conclusão; `R-PRESC-01/02/03` entraram no catálogo de regras.
- **`PLANO_TECNICO_CICLO_1.md` 1.2:** C1-06 executado, matriz U-TIME/U-DEL atualizada para implementado, 9 cenários, checklist do ciclo fechado.
- **Correção factual:** o índice único de `daily_prescriptions` (`date + inputsHash + engineVersion`) **não existe** no schema; a deduplicação é transacional no repositório. A afirmação foi corrigida em `PROGRESS.md`, `DATA_MODEL.md`, `ARCHITECTURE.md` e no plano técnico.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` — verde.
- **999 testes**, 0 falhas e 0 `@Ignore` (497 `:app`, 124 `core:data`, 351 `core:domain`, 27 `core:model`), conferidos pelos XML de resultado.
- `core:domain`: 97,69% de linhas (3.380/3.460), 82,09% de branches (2.544/3.099), 96,04% de instruções (23.890/24.876).
- Parser FIT: 93,01% de branches (572/615); os 46 goldens de `app/src/test/screenshots/` passam.
- Lint sem erros; `spotlessCheck` verde.
- Nenhum dado real no diff; nenhuma alteração de código de produção, schema, dependência ou migração.

### Decisões e observações

- **Doc = código, não doc = intenção:** o que ainda não existe (GUIDED persistente, progressão por volume, iniciante, backfill, backup versionado) aparece como pendente, não como capacidade.
- **Histórico preservado:** `PROGRESS.md` mantém as sessões anteriores; a única correção retroativa foi factual (índice único), registrada aqui.
- **ADR 0026 segue parcial:** o gate de C1-02 está implementado; os limiares de iniciante/cobertura continuam propostos e precisam de validação com dados reais.
- **Gate documental é manual:** um teste que compare prosa a banco seria frágil; a revisão usa `MeuCoachDatabase.VERSION`, a lista de entidades do schema 12 e o grafo de módulos.
- **Sem código novo:** o C1-06 não muda comportamento; qualquer divergência restante vira tarefa, não “ajuste silencioso”.

### Próximo passo

1. Revisão humana da copy de `LEGACY_UNVERIFIED`, das tolerâncias de vínculo e dos limiares do ADR 0026.
2. **P1-12:** validação E2E com 4 semanas de uso real e ajuste de pesos/paces.
3. Ciclo seguinte: `GUIDED` persistente, N-03 (semana de prova/recuperação), N-05 (backfill Health Connect), backup versionado e progressão de volume (ADR próprio).

## Sessão 2026-11-06 — C1-04: conclusão com evidência e vínculo atividade ↔ sessão

**Objetivo:** tornar `DONE` consequência de uma execução/atividade, não de um clique, e fechar o vínculo planejado × executado com migração testada.

### Concluído

- **Modelo (`core:model`):** `CompletionEvidence` (`ACTIVITY`, `GUIDED`, `MANUAL`, `LEGACY_UNVERIFIED`), `ExecutionSource` e `SessionExecution` (início/fim, pausas, duração, distância, RPE). `MANUAL` não aceita `activityId` nem distância e exige RPE 1–10.
- **Domínio:** `SessionStatus` passou a `PLANNED`/`DONE`/`CLOSED`; `PlannedSession` ganhou evidência, `executionId`, `activityId`, `closureReason` e `closedAt`. O construtor rejeita `DONE` sem evidência e `CLOSED` sem motivo.
  - `SessionCompletionRules` bloqueia futuro, semana anterior, sessão já concluída/encerrada, descanso prescrito e doença; dia anterior da mesma semana é permitido com aviso.
  - `SessionMatcher` sugere corridas compatíveis por data local, esporte e tolerâncias explícitas (duração ±20% ou ±10 min; distância ±15% ou ±1 km). A sugestão nunca vincula sozinha.
  - `PlanCompletionCalculator` separa adesão (`done`) de execução comprovada (`verified`), conta `MANUAL` e `LEGACY_UNVERIFIED` à parte e remove descanso/doença/plano substituído do denominador.
  - A progressão do `WeeklyPlanGenerator` só considera evidência forte (`ACTIVITY`/`GUIDED`); `LEGACY_UNVERIFIED` e `MANUAL` não liberam progressão.
- **Dados:** `session_executions` (Room 12), colunas de evidência/vínculo/encerramento em `planned_sessions`, índices únicos para as regras 1:1 e `SessionExecutionRepository` transacional (`recordActivityExecution`, `recordManualExecution`, `closeSession`, consultas por sessão/atividade).
- **Migração 11→12:** cria `session_executions`, adiciona as colunas e faz backfill explícito (`DONE → LEGACY_UNVERIFIED`, `SKIPPED → CLOSED/USER_SKIPPED`), preservando status, `completedAt` e planos.
- **Caso de uso (`CompleteSession`):** valida sessão/data/prescrição, exige evidência, bloqueia `REST`/doença e encerra a sessão como `CLOSED`; `GUIDED` novo continua indisponível até o ciclo 3, sem botão falso.
- **App/UI:** “Concluir treino” abre um diálogo com sugestões de corrida e “fiz sem registro” (duração + RPE); o aviso diz que o registro manual não entra em volume, carga ou zonas. O plano mostra “Feito · verificado”, “Feito · sem registro”, “Feito · não verificado”, “Descanso prescrito”, “Doença/lesão” ou “Pulado”. Descanso/doença fecham a sessão automaticamente e desabilitam início/conclusão.
- **Tendências:** adesão e “feito com evidência” aparecem separados, com nota de que conclusões antigas não liberam progressão.
- **Lixeira (C1-05):** apagar uma atividade vinculada suspende a evidência, restaurar devolve e expurgar remove o vínculo mantendo `LEGACY_UNVERIFIED`.
- **Export/reset:** execuções entram no JSON; execuções de atividades na lixeira ficam fora do export padrão; o reset apaga a tabela e conta as execuções removidas.
- **Testes:** +11 no domínio (`SessionCompletionRulesTest`, matcher, adesão/progressão e gate de `DONE` sem evidência), +7 em `core:data` (repositório 1:1, manual, encerramento, lixeira/restauração/expurgo e migração 11→12) e +9 em `:app` (caso de uso, diálogo de evidência, vínculo, manual e status do plano).

### Evidências

- `./gradlew check` — verde (testes, Spotless, lint, Kover e parser FIT).
- `./gradlew :app:assembleDebug` — verde.
- `./gradlew :app:recordRoborazziDebug` e `:app:verifyRoborazziDebug` — verdes após regravar `trends-efficiency-dark` e `trends-readiness-dark` com a linha de execução comprovada.
- **999 testes**, 0 falhas (497 `:app`, 124 `core:data`, 351 `core:domain`, 27 `core:model`); 0 `@Ignore`.
- `core:domain`: 97,69% de linhas, 82,09% de branches, 96,04% de instruções; parser FIT 93,01% de branches.
- Schema `12.json` exportado; migração 11→12 coberta com banco v11 e backfill de `DONE`/`SKIPPED`.

### Decisões e observações

- **`DONE` não é clique:** a validação existe no modelo e no caso de uso, e o banco reforça o vínculo 1:1 com índices únicos.
- **Descanso/doença não ficam pendentes:** o dia é encerrado com motivo; a prescrição continua sendo a autoridade do dia e não é reescrita ao concluir.
- **`MANUAL` é honesto:** conta adesão com confiança baixa, mas não inventa distância, pace, FC, zonas ou carga.
- **`LEGACY_UNVERIFIED` é leitura:** o passado não é promovido a verdade; a UI explica por que não conta para progressão.
- **Doença não impede registrar a verdade:** a corrida continua registrada como treino livre; o vínculo com a sessão do dia não é automático.
- **GUÍDADO continua contrato:** nenhuma execução `GUIDED` nova é produzida neste ciclo; “Iniciar” é uma prévia e exige evidência para concluir.
- **Flaky observado:** `MetricsImportViewModelTest` estourou timeout uma vez em execução completa, passou isolado e na execução seguinte; nenhum assert foi reduzido.

### Próximo passo

1. Revisar C1-04 com o usuário 0, especialmente as tolerâncias de vínculo e a copy de `LEGACY_UNVERIFIED`.
2. Seguir para **C1-06**: verdade documental, ADRs e regressões finais.
3. Reconciliar `DATA_MODEL.md`, `ARCHITECTURE.md`, `TESTING.md`, `PRODUCT.md`, `ROADMAP.md` e `PRD` com o schema v12 e as regras de evidência.

## Sessão 2026-11-06 — C1-03: plano como intenção + prescrição única do dia (N-01/N-02)

**Objetivo:** ter uma única decisão diária, derivada da sessão planejada, persistida e auditável; o plano deixa de competir com o card do Hoje.

### Concluído

- **Domínio (`DailyPrescriptionEngine`):** contrato `DailyPrescription` com `PrescriptionAdjustment` (`KEEP`, `REDUCE`, `DOWNGRADE`, `REST`, `NO_PLAN`), `PrescriptionTargets` (pace, FC, zona, distância e RPE), `engineVersion` e `inputsHash` determinístico.
  - Doença/lesão ou prontidão vermelha → `REST`; plano `REST` → `REST`; semanas sem plano → `NO_PLAN` conservador com confiança baixa.
  - Qualidade só é mantida com carga `KNOWN`, ACWR 0,8–1,3, prontidão verde e espaçamento; caso contrário, `DOWNGRADE` para fácil reduzido.
  - Nenhuma decisão aumenta tipo, duração ou intensidade; sem calibração, pace/FC ficam `null` e o alvo vira RPE de 4 (fácil) ou 7 (forte). Calor desacelera o pace em 3% ou aumenta o RPE em 1, sem aumentar a duração.
  - Explicação sempre cita ≥ 1 regra e ≥ 1 evidência; novas regras `R-PRESC-01/02/03` entraram no catálogo.
- **Plano (`WeeklyPlanGenerator`/`PlanCompletionCalculator`):** `WeeklyPlanInput.today` sem default; sessões anteriores a hoje não entram (N-02); `WeeklyPlan.createdOn` é persistido e a adesão ignora dias anteriores à criação.
- **Sessão planejada (N-01):** `PlannedSession.targets` guarda zona/pace/FC/distância/RPE; a prescrição de um “Tempo” em dia verde usa exatamente os alvos do plano.
- **Dados:** `DailyPrescriptionEntity`, `DailyPrescriptionDao` e `DailyPrescriptionRepository` (`observeLatest`, `getVersions`, `append`); a versão vigente é a última do dia e uma edição acrescenta `supersedesId`, sem sobrescrever. A duplicata da mesma `date + inputsHash + engineVersion` é ignorada dentro da transação (não há índice único composto; correção documental do C1-06).
- **Migração 10→11:** cria `daily_prescriptions`, adiciona `weekly_plans.createdOn` (backfill legado = `weekStart`) e `planned_sessions.targetsJson`; planos, sessões e status preservados.
- **Caso de uso (`GetTodayPrescription`):** lê a última versão e só persiste quando o hash/versão mudam; ignora sessão `SKIPPED` como plano do dia.
- **UI:** `TodayViewModel` consome a prescrição persistida; o card “Treino de hoje” é o único com iniciar/concluir. O plano da semana vira contexto, ganha o selo “Ajustado hoje” quando a decisão difere da intenção e não tem mais o CTA de conclusão. A explicação mostra “planejado → hoje → por quê” e mantém regra/evidência/confiança auditáveis. Ações de iniciar/concluir ficam desabilitadas em `REST`.
- **Export/reset:** prescrições entram no JSON de backup; o reset apaga a tabela e a contagem.
- **Testes:** +20 no domínio (tabela de decisão, N-01/N-02, calor, sem calibração, dados ausentes, descanso planejado, hash e catálogo), +8 em `core:data` (repositório e migração 10→11) e +9 em `:app` (5 do caso de uso e 4 de UI). `Cycle1RegressionTest` perdeu o último `@Ignore`.

### Evidências

- `./gradlew check` — verde (testes, Spotless, lint, Kover e parser FIT).
- `./gradlew :app:assembleDebug` — verde.
- `./gradlew :app:recordRoborazziDebug` e `:app:verifyRoborazziDebug` — verdes após regravar `today-dark`, `today-light` e `today-narrow-dark` com o card único.
- **961 testes**, 0 falhas (487 `:app`, 117 `core:data`, 330 `core:domain`, 27 `core:model`).
- `core:domain`: 97,91% de linhas, 82,45% de branches, 96,54% de instruções; parser FIT 93,01% de branches.
- Schema `11.json` exportado; migração 10→11 coberta com banco v10 e status `DONE` preservado.

### Decisões e observações

- **Uma decisão por dia:** `TodayViewModel` não chama mais `WorkoutRecommender`; o recomendador continua apenas como fallback conservador de `NO_PLAN` e tem cobertura própria.
- **Versão não é reescrita:** editar o check-in gera nova linha; a anterior permanece auditável. O hash inclui perfil, prontidão, carga, calor, confiança do plano e conteúdo da sessão.
- **N-02 é conservador:** plano criado na quinta não inventa segunda–quarta; a semana pode ter menos dias e a progressão não é liberada sem histórico suficiente.
- **Alvos compartilhados:** plano e prescrição usam o mesmo `PrescriptionPolicy`, então não divergem por construção.
- **Sem migration destrutiva, sem dependência nova.**
- **Flaky observado:** `TutorialSystemBackTest` falhou uma vez em execução completa por exceção de banco de outro teste (`no such table: athlete_profile`), passou isolado e nas execuções seguintes; `MetricsImportViewModelTest` estourou timeout uma vez e passou isolado. Nenhum foi mascarado, removido ou teve assert reduzido.

### Próximo passo

1. Revisar C1-03 com o usuário 0, especialmente o `DOWNGRADE` de longão/qualidade em âmbar e o piso de 20 min.
2. Seguir para **C1-04**: conclusão com evidência e vínculo atividade ↔ sessão (migração 11→12).
3. Manter `docs/PLANO_TECNICO_CICLO_1.md` e o ADR 0023 atualizados a cada gate.

## Sessão 2026-11-06 — C1-02: cobertura de carga, ACWR desconhecido e gate de qualidade

**Objetivo:** impedir que ausência ou desatualização de dados vire permissão para treino forte ou progressão.

### Concluído

- **Domínio (`TrainingLoadEngine`):**
  - `ActivitySourceStatus` com última importação e limite de 14 dias.
  - `LoadCoverage` dos últimos 28 dias: dias com carga, dias de descanso observado e dias sem dado.
  - `LoadDataState` (`KNOWN`, `INSUFFICIENT`, `STALE`) no `LoadSnapshot`.
  - `acwr` só é exposto com fonte fresca e ≥ 8 dias com carga; dias sem atividade só são descanso com fonte fresca.
- **Plano (`WeeklyPlanGenerator`):**
  - Qualidade exige `KNOWN`, ACWR 0,8–1,3, prontidão verde e espaçamento; desconhecido, insuficiente ou velho bloqueia.
  - Rationale diferencia “faltam dados de carga”, “dados desatualizados”, ACWR alto e ACWR baixo.
  - Confiança cai um nível quando a carga não é confiável; `R-DATA-01`/`EV-IMPELLIZZERI-2020` entram no plano.
- **Recomendador (`WorkoutRecommender`):** removeu `acwr ?: 0.0`; carga desconhecida/velha mantém o dia fácil, reduz a confiança e explica a lacuna.
- **Dados:** `ActivityRepository.lastImportedAt()`/`observeLastImportedAt()` via `MAX(importedAt)`; sem migração de Room.
- **App:** Hoje e Tendências passam a frescor da fonte; card de carga mostra “dados de carga insuficientes/desatualizados”; explicação lista a lacuna; catálogo ganhou `EV-IMPELLIZZERI-2020`.
- **Testes:** os dois gates de C1-02 em `Cycle1RegressionTest` saíram de `@Ignore`; novos casos de cobertura, frescor, 7/8 dias, limites 0,79/0,8/1,3/1,31, carga constante, ausência no recomendador, repositório e UI.
- **Flaky:** o golden `health-light.png` variava 3 pixels na borda inferior entre execuções; o teste de screenshot de Saúde ganhou tolerância de 0,001% com justificativa, sem alterar a imagem.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` — verde.
- **924 testes**, 0 falhas (478 `:app`, 109 `core:data`, 310 `core:domain`, 27 `core:model`); 1 `@Ignore` de C1-03.
- `core:domain`: 98,05% de linhas, 83,35% de branches, 96,87% de instruções.
- Parser FIT: 93,01% de branches (572/615).
- Golden `G-LOAD-02` atualizado para 12 dias com carga, TRIMP + rTSS e cobertura suficiente; valores conferidos por implementação independente em Python.

### Decisões e observações

- ACWR continua sendo **flag**, nunca meta ou diagnóstico; `EV-IMPELLIZZERI-2020` documenta as limitações.
- O gate usa `dataState`, não `missingDays`; `missingDays` segue como contagem bruta para a série do PMC.
- Fonte fresca = última importação de atividade em até 14 dias; um período sem corrida planejado pode ser descanso, mas ausência de dados não é.
- A elegibilidade de iniciante (4 semanas, 80% com evidência, 3 corridas/semana, volume mínimo) continua proposta e depende de C1-04.
- Sem migração de schema e sem dependência nova.

### Próximo passo

1. Revisar C1-02 com o usuário 0, especialmente os limiares de 8 dias/14 dias.
2. Seguir para **C1-03**: plano como intenção + prescrição única do dia (N-01/N-02).
3. Manter o `@Ignore` de C1-03 até o gate correspondente.

## Sessão 2026-11-06 — C1-05: lixeira, reset efetivo e época de dados

**Objetivo:** fazer “apagar” significar apagar de verdade, com lixeira curta, expurgo determinístico, reset completo e proteção contra workers que recriam dados.

### Concluído

- **Lixeira de 7 dias:** `TrashPolicy` (domínio puro), `observeTrash`, `restoreActivity`, `purgeActivity`, `purgeTrashBefore` e `TrashedActivity`/`PurgedActivity` no repositório. O expurgo recebe `now` e calcula o corte internamente.
- **UI:** a tela Dados lista a lixeira com data, tempo restante, restaurar e “apagar definitivamente” com confirmação. O backup tem opção explícita “incluir itens da lixeira”, desmarcada por padrão.
- **Expurgo:** `TrashPurgeWorker` diário, agendado apenas com perfil; sem perfil é no-op. Remove a atividade, filhos, jobs de importação e arquivo bruto.
- **Reimportação:** um arquivo cuja atividade está na lixeira retorna `ImportResult.TrashConflict` e job `TRASH_CONFLICT`; a UI/notificação aponta para Dados e não restaura silenciosamente.
- **Export:** padrão exclui atividades com `deletedAt` e os jobs de importação ligados a elas; `includeTrash = true` é explícito.
- **Época de dados:** `DataEpochStore` em `SharedPreferences` próprio, preservado pelo reset; `DataWriteMutex` compartilha a janela crítica entre reset, importação e Health Connect.
- **Reset:** `DataResetCoordinator` rotaciona a época, cancela trabalhos de importação, saúde, lembretes, story e expurgo, limpa Room, staging, avatar, cache de story, preferências de tutorial/first-run/story, notificações e estado do Health Connect. Health Connect externo não é tocado.
- **Workers:** `HealthSyncService` não lê nem grava sem perfil e descarta a leitura se a época mudar; `ImportService`/`StagedImportProcessor` fazem o mesmo e limpam o staging. `MeuCoachApplication` só agenda trabalho quando existe perfil.
- **Testes:** política de 7 dias, 6d23h/7d/7d1h, lixeira/restauração/expurgo, export com e sem lixeira, conflito de reimportação, época, reset de banco/arquivos/preferências, sync sem perfil e época invalidada, além dos testes existentes atualizados.

### Evidências

- `./gradlew check :app:assembleDebug` — verde.
- `./gradlew :app:verifyRoborazziDebug` — verde (goldens de Dados regravados para a opção de lixeira).
- Suíte total: **909 testes**, 0 falhas (476 `:app`, 108 `core:data`, 298 `core:domain`, 27 `core:model`); 3 `@Ignore` esperados de C1-02/C1-03.
- Nenhuma migração de Room, dependência nova ou alteração de schema.

### Decisões e observações

- **Sem migration:** a coluna `deletedAt` já existia; o expurgo usa índice implícito e não exigiu schema novo.
- **Evento de evidência:** o aceite 8 do plano depende de C1-04 (`session_executions`/`completionEvidence`), que ainda não existe. A lixeira já remove a atividade de todo uso normal; o vínculo será suspenso/removido quando C1-04 entrar.
- **Epoch é a barreira durável:** o cancelamento do WorkManager é melhor esforço; importação e saúde releem a época antes de gravar.
- **Health Connect:** o reset só limpa a cópia local e a marca d’água; nenhuma API de exclusão externa é chamada.

### Próximo passo

1. Revisão humana de C1-05 e dos goldens de Dados.
2. Após aprovação, seguir para C1-02 ou C1-03 conforme prioridade.
3. Implementar o vínculo de evidência de C1-05/C1-04 quando a sessão executada existir.

## Sessão 2026-11-06 — C1-01: tempo determinístico, fuso e virada de dia/semana

**Objetivo:** consolidar uma única noção de “hoje” e “semana”, derivada do fuso do perfil, observável na virada de dia e no resume, sem `now()` nas regras de negócio ou ViewModels.

### Concluído

- **`TimeProvider`:** criado em `app/time` com `today`, `zoneId`, `now()`, `currentDate()`, `currentWeekStart()`, `atStartOfDay()`, `nextMidnight()` e `refresh()`.
- **Implementações:** `SystemTimeProvider` (relógio + sinal de meia-noite) e `ProfileTimeProvider` (fuso do perfil com fallback explícito para o fuso do sistema antes do onboarding). Hilt fornece um único `Clock` e o `TimeProvider`; o mesmo relógio é injetado nos repositórios, `HealthSyncService`, `TutorialStore` e `FirstRunMetricsStore`.
- **Virada observável:** `today` emite na meia-noite calculada por `ZonedDateTime`, na troca de fuso do perfil e em `MainActivity.onResume()` via `TimeProvider.refresh()`. A troca de fuso também reagenda os lembretes.
- **ViewModels:** `Today`, `CheckIn`, `Trends`, `ReadinessHistory`, `MetricsImport`, `HealthConnect`, `Profile`, `FirstRunChecklist`, `Tutorial`, `Calibration`, `ActivityDetail`, `Onboarding` e `DataManagement` deixaram de chamar o relógio do sistema. `TodayViewModel` passou a recriar o plano quando a semana muda; `CheckInViewModel` conserva a data capturada às 23:59 e recarrega o formulário no novo dia.
- **Telas/formatters:** `TodayScreen`, `CheckInScreen`, `HealthContent`, `ProfileDetails` e `DataManagementScreen` recebem a data do estado/provider. `OnboardingValidator`, `ProfileLabels` e `HealthConnectCopy` não têm mais defaults de data/hora.
- **Planejamento:** `WeeklyPlanInput.weekStart` não tem mais default; `ReminderScheduler`/`ReminderWorker` usam fuso e dia do perfil. Atividades importadas gravam `zoneId`/`localDate` com o fuso vigente do perfil, preservando o instante absoluto.
- **Testes novos:** `TimeProviderTest` (relógio fixo, 23:59→00:01, domingo→segunda, mês/ano, fuso e DST) e `TimeDrivenStateTest` (save às 23:59, recarga às 00:01, fuso do perfil como fonte única, virada de semana no `TodayViewModel` e consistência plano × data local). Testes existentes de ViewModels receberam `FakeTimeProvider`.

### Evidências

- `./gradlew check` — verde (testes, Spotless, lint, Kover e parser FIT).
- `./gradlew :app:assembleDebug` — verde.
- `./gradlew :app:testDebugUnitTest` — 467 testes, 0 falhas.
- Nenhuma migração de Room, dependência nova ou alteração de schema.

### Decisões e observações

- **Domínio continua puro:** o `TimeProvider` vive no `:app`; `core:domain` recebe `today`/`weekStart` explícitos. Nenhuma data default no gerador semanal.
- **Instante × data local:** atividades continuam persistidas com instante UTC + `zoneId` + `localDate`; o instante não é reinterpretado. A data local do planejamento vem do fuso do perfil.
- **Fallback documentado:** antes do onboarding, o fuso do sistema é usado; ao salvar/editar o perfil, o fluxo muda para o fuso informado.
- **Pendência fora do escopo:** `StoryVideoExporter` ainda usa `System.currentTimeMillis()` apenas no nome do arquivo de vídeo; não participa de planejamento, carga, check-in ou virada de dia.

### Próximo passo

1. Revisão humana de C1-01 e do diff.
2. Após aprovação, iniciar C1-02 (cobertura de carga e gate de qualidade).
3. Manter os `@Ignore` de C1-02/C1-03 até o gate correspondente.

## Sessão 2026-11-06 — Etapa 3: formalização arquitetural e preparação dos testes

**Objetivo:** transformar as decisões aprovadas (D2, D3, D6 e direcionamentos do MVP) em ADRs, plano técnico e estratégia de regressão, sem implementar produção.

### Concluído

- **ADRs 0022–0026:** tempo/fuso (0022), plano × prescrição (0023), evidência de conclusão (0024), exclusão/retenção (0025) e cobertura de carga/qualidade (0026). 0022–0025 **Accepted**; 0026 **Proposed** (limiares de iniciante/cobertura ainda a validar). Nenhum ADR anterior foi alterado.
- **Plano técnico:** `docs/PLANO_TECNICO_CICLO_1.md` com arquitetura alvo, modelo planejado, N-01..N-05, sequência C1-01..C1-06, matriz de testes por tipo, dependências, riscos, rastreabilidade PRD → ADR → C1 e roteiro manual.
- **Testes preparados:** `Cycle1RegressionTest` em `core:domain` com 7 cenários: 4 verdes (disponibilidade, espaçamento de qualidade, vermelho sem qualidade, adesão ignora futuro/REST) e 3 **falhas esperadas** (`@Ignore`) para C1-02/C1-03 (ACWR nulo libera qualidade, cobertura insuficiente não bloqueia, plano no meio da semana inclui passado).
- **Documentos atualizados:** `DECISIONS.md` (índice e decisões menores), `REVISAO_E_DIRECIONAMENTO_PRODUTO.md` (Anexo C de aprovação, preservando o histórico), `PRODUCT.md` (escopo aprovado, revisão 1.1), `ROADMAP.md` (Ciclo 1 planejado, N-03 e N-05 no backlog), `PROGRESS.md`.

### Evidências

- `./gradlew :core:domain:test --tests "*Cycle1RegressionTest"` — verde; 7 cenários, 4 executados, 3 ignorados (falhas esperadas), 0 falhas.
- `./gradlew check` — verde (testes, Spotless, lint e Kover; parser FIT 93,01% de branches).
- `./gradlew :app:assembleDebug` — verde.
- Nenhuma alteração de código de produção, schema, dependência, migração ou refatoração nesta etapa.

### Decisões e observações

- **D2/D3/D6 aprovadas com condições** e formalizadas; o detalhamento de implementação fica no plano, não no ADR.
- **0026 proposto:** a direção (dado ausente não libera qualidade; ACWR é flag) está aprovada, mas os limiares (8 dias/28, frescor 14 dias, 4 semanas/80%, 15–20 km/120 min) precisam de validação científica e de C1-04.
- **N-01/N-02 entram em C1-03**; **N-03** vai para o ciclo 2; **N-04** entra em C1-02; **N-05** fica no ciclo de integração Health Connect.
- **`GUIDED`** tem contrato no ADR 0024, mas a sessão guiada persistente completa continua no ciclo 3; nenhum botão falso será criado.
- **Sem teste artificial:** cenários que dependem de classes inexistentes ficaram documentados na matriz; não foram criadas estruturas de produção só para compilar testes antecipados.

### Próximo passo

1. Aguardar autorização explícita para iniciar **C1-01** (tempo determinístico).
2. Manter os `@Ignore` de C1-02/C1-03 até que cada correção entre; no commit do gate correspondente, removê-los e habilitar o teste.
3. Revisar os limiares do ADR 0026 com dados reais antes de promover o status para Accepted.

## Sessão 2026-11-05 — Ícone do app: cronômetro + M + corredor

**Objetivo:** substituir o ícone de corredor + arco por uma marca mais lúdica e reconhecível, mantendo a linguagem escura e precisa do app.

### Concluído

- **Direção aprovada:** cronômetro como moldura, M/rota dentro do mostrador e corredor sobre o topo do M. O SVG do Gemini foi preservado; a camada lima foi separada da máscara de lima do JPG para não vazar na rota, nos pontilhados brancos ou na coroa.
- **Correções de cor:** coroa inteira lima; pontilhado direito branco; rota branca sem halo; corredor com a silhueta exata do JPG.
- **Assets de design:** `design/icon/icon_meucoach_gemini-color.svg`, `meucoach-icon-color-1024.png`, `meucoach-icon-playstore-512.png`, `meucoach-icon-adaptive-foreground.svg` e `meucoach-icon-monochrome.svg`.
- **Android:** `ic_launcher_foreground` regenerado em todas as densidades com fundo transparente e escala de 65%; `ic_launcher_monochrome` separado; `ic_launcher.xml` e `ic_launcher_round.xml` passaram a apontar o monochrome para o asset correto.
- **Design system:** seção 6.1 documenta conceito, cores, arquivos, safe zone e testes do ícone.

### Evidências

- `./gradlew check spotlessCheck :app:assembleDebug :app:verifyRoborazziDebug` — verde.
- Foreground/monochrome conferidos como RGBA transparente; Play Store 512 com fundo `#08090B`.
- Preview em máscara circular, squircle e quadrado arredondado sem corte do aro.

### Decisões e observações

- **Não redesenhar o SVG aprovado:** a base branca usa as formas do SVG do Gemini; a lima vem da separação de cor do JPG. O corredor não usa recorte retangular.
- **Safe zone:** o foreground do adaptive icon é escalado a 65%; o ícone de 512 continua full-bleed.
- **Monochrome separado:** corrige o ícone temático que antes reutilizava o foreground colorido.

### Próximo passo

1. Validar no aparelho o ícone no launcher, a máscara circular e o ícone temático do Android 13+.
2. Publicar o PNG 512 na ficha da Play Store quando a ficha existir.
3. Revisar o ícone em 24/48 px no aparelho; se o corredor sumir, preparar variante óptica simplificada.

## Sessão 2026-11-05 — Clareza de confiança e escala

**Objetivo:** tirar duas informações órfãs da UI: a confiança do plano da semana e a nota do eixo de economia em Tendências.

### Concluído

- **“Por que este plano?”:** o badge solto de confiança saiu do cabeçalho do plano. O card mantém só um aviso curto quando os dados são parciais (“Dados de recuperação parciais: a semana segue conservadora.”) e ganhou o botão que abre um sheet com rationale, confiança, dados usados/ausentes, regras e evidências.
- **Confiança explicada:** o sheet diz que a confiança é capturada quando a semana é montada, fica no máximo média e não muda durante a semana; novos dados entram no plano seguinte.
- **Economia com escala clara:** a nota do eixo mudou para “Escala ampliada (X a Y m/batimento) para destacar diferenças pequenas entre corridas” e passou para logo abaixo do gráfico, antes das estatísticas. O eixo agora carrega a unidade (`m/b`) e o `contentDescription` inclui o intervalo.
- **Catálogo:** `R-PLAN-03`, `R-PLAN-04` e `R-PLAN-05` ganharam títulos legíveis, evitando IDs brutos no sheet do plano.
- **Testes:** +1 em `core:domain` (confiança baixa preservada) e +3 em `:app` (sheet do plano, aviso de dados parciais e ausência do aviso com confiança média). Total: **872 testes**.
- **Goldens:** `today-*` e `trends-efficiency-dark` regravados; `trends-readiness-dark` mudou apenas pelo deslocamento causado pela nota acima.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` — verde.
- Lint: 0 erros; 38 avisos não bloqueantes.
- Nenhuma mudança de schema, dependência ou regra de treino.

### Decisões e observações

- **Confiança não é decisão:** como no sheet do treino, a referência fica a um toque e não compete com o plano.
- **Valor histórico:** a confiança do plano continua sendo a da criação da semana; a UI agora diz isso em vez de sugerir que ela acompanha os dados de hoje.
- **Escala honesta:** o aviso continua existindo, mas agora explica o efeito (diferenças pequenas ficam visíveis) e fica junto do gráfico que ele descreve.

### Próximo passo

1. Validar o sheet do plano e a nota do eixo em aparelho, incluindo fonte 200%.
2. `P1-12`: validação E2E com 4 semanas de uso real.
3. Avaliar no futuro uma confiança de plano baseada em disponibilidade/calibração/histórico, separada da prontidão (exige ADR).

## Sessão 2026-11-05 — Saúde Fase 3: frescor e fontes

**Objetivo:** fechar a leitura de “os dados de hoje ainda não chegaram” e dar um caminho de diagnóstico para o Health Connect.

### Concluído

- **Aviso de frescor:** quando o Health Connect está conectado, existe histórico e a última métrica é anterior a hoje, a aba Saúde mostra “Os dados de hoje ainda não chegaram”, explicando que o app já tenta atualizar sozinho e que o relógio pode não ter sincronizado ainda. O card desaparece sozinho quando o dado do dia chega.
- **Abrir Health Connect:** o card de fontes ganhou o link “Abrir Health Connect”, que usa `HealthConnectClient.getHealthConnectManageDataIntent` e cai para a loja se o provedor não estiver disponível.
- **Testes:** +5 em `:app` (hint presente/ausente, link de configurações e dois goldens novos). Total: **868 testes**.
- **Goldens:** `health-today-hint-dark` e `health-sources-dark`; `health-dark/light/narrow` passaram a 760 dp para não cortar gráfico e os goldens de gráficos viraram capturas focadas/mais altas para evitar a corrida do Vico no Robolectric.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` — verde.
- Lint: 0 erros; 38 avisos não bloqueantes.
- Nenhuma dependência nova, nenhuma migração de Room.

### Decisões e observações

- **Sem resumo extra no Hoje:** o link “Ver recuperação” já resolve a ponte; um card de métricas duplicaria a prontidão e competiria com “Iniciar”.
- **Hint honesto:** ele não afirma que houve falha de sync; só diz que o dado do dia não está no Health Connect ainda.
- **Screenshot estável:** a captura do card de fontes usa o nó do card, e a de HRV usa o card da métrica, evitando gráficos parcialmente visíveis que o Vico às vezes não desenha no Robolectric.
- **Proveniência por campo:** continua como decisão futura; a `source` do dia é a dominante.

### Próximo passo

1. Validar no aparelho o hint após um dia sem sync e o link “Abrir Health Connect”.
2. `P1-12`: validação E2E com 4 semanas de uso real.
3. Avaliar proveniência por campo só se o usuário precisar auditar cada métrica.

## Sessão 2026-11-05 — Saúde na barra e sync automático (implementação)

**Objetivo:** executar as Fases 1 e 2 do plano, tirando a Saúde do Perfil e eliminando a dependência do botão manual de sync.

### Concluído

- **5ª aba Saúde:** `AppDestination.Health` (`health`) entrou na barra inferior entre Tendências e Perfil; a rota `profile/metrics-import` saiu. A tela virou `HealthScreen`/`HealthContent`, sem seta de voltar.
- **Hoje:** o card de prontidão ganhou “Ver recuperação”, que abre a aba; o CTA principal do treino continua intacto.
- **Perfil:** o card grande de Health Connect virou um resumo compacto com pill de estado, última leitura e “Abrir”; o card de backup/privacidade ficou separado.
- **Deep links:** checklist e tutorial agora navegam para a aba Saúde pelo mesmo caminho da barra, preservando estado.
- **Store:** `HealthSyncStore` ganhou `lastSyncedAt`/`lastAttemptAt` e `reset()` limpa as três chaves; a data incremental continua compatível com instalações antigas.
- **Serviço:** `HealthSyncService` ganhou `Clock`, `Mutex`, `syncIfStale()` (frescor de 6 h) e backoff de 15 min; erro grava `lastAttemptAt`, falta de permissão não grava.
- **Coordinator:** `HealthSyncCoordinator` singleton dispara o sync no `LifecycleResumeEffect` do `MainContent`, sem abrir diálogo de permissão; `HealthConnectViewModel` passou a observar o estado compartilhado.
- **Worker:** `HealthSyncWorker` continua como fallback diário; `ExistingPeriodicWorkPolicy.KEEP` preserva o ciclo.
- **UI:** “Atualizado há X” (agora/min/h/ontem/data), “Sincronizando…” no botão e erro automático como caption passiva; a explicação passou a dizer que o app sincroniza ao abrir e uma vez por dia.
- **Testes:** +11 em `core:data` (store e serviço) e +12 em `:app` (coordinator, tela sem seta, link do Hoje, erro passivo e dois goldens do card de saúde no Perfil). Total: **863 testes**.
- **Goldens:** `health-*`, `today-*` e `profile-health-dark/light` regravados; o Perfil acima da dobra não mudou.

### Evidências

- `./gradlew check` — verde (testes, spotless, lint, Kover e parser FIT).
- `./gradlew :app:assembleDebug` — verde.
- `./gradlew :app:verifyRoborazziDebug` — verde.
- Lint: 0 erros; 38 avisos não bloqueantes.
- Nenhuma dependência nova, nenhuma migração de Room; tudo em `SharedPreferences`.

### Decisões e observações

- **5 abas é o limite:** “Tendências” é o rótulo mais longo. Os goldens cobrem 393/360 dp; falta a validação em aparelho com fonte 200%.
- **Saúde não duplica o Hoje:** o painel completo mora na aba; o Hoje só linka. Isso preserva “uma decisão por tela”.
- **Frescura de 6 h:** leitura local e barata; o worker cobre quem não abre o app. O sync manual ignora o frescor de propósito.
- **Erro passivo:** falha automática não vira toast/dialog; o app tenta de novo após o backoff.
- **Limite do Health Connect:** o app só lê o que o app de origem já escreveu. Se o relógio ainda não sincronizou, não há dado novo; a UI não inventa sucesso.
- **Screenshot de gráficos:** a captura de recuperação passou a esperar os gráficos visíveis (`mc-chart-ready` + ausência de `mc-chart-loading`) e a avançar frame a frame; o FC de repouso não sai mais em branco por corrida de composição.

### Próximo passo

1. Validar no aparelho: 5 abas em fonte 200%, link do Hoje, permissão revogada e sync após 6 h.
2. Fase 3 opcional: caption “os dados de hoje ainda não chegaram”, link para abrir o Health Connect e resumo compacto no Hoje.
3. `P1-12`: validação E2E com 4 semanas de uso real.

## Sessão 2026-11-05 — Planejamento: Saúde no topo e sync automático

**Objetivo:** tirar a tela de Saúde do Perfil e reduzir a dependência do botão manual de sync.

### Decidido

- **ADR 0020:** Saúde vira a 5ª aba (`Hoje · Corridas · Tendências · Saúde · Perfil`), com rota top-level `health` e sem seta de voltar. O Hoje ganha “Ver recuperação” no card de prontidão; o Perfil mantém só link compacto + backup.
- **ADR 0021:** o app sincroniza o Health Connect no resume quando a última leitura tem mais de 6 h, com backoff de 15 min em erro e worker diário como fallback. `HealthSyncStore` passa a guardar `lastSyncedAt`/`lastAttemptAt`; o botão manual continua sendo override.
- **Plano:** `docs/HEALTH_TOP_LEVEL_PLAN.md` com fases, arquivos, testes, goldens e aceite.
- **Fora desta sessão:** nenhuma alteração de código, nenhuma migração de Room e nenhuma dependência nova.

### Próximo passo

1. Implementar Fase 1 (IA/navegação) e regravar os goldens de Hoje, Perfil e Saúde.
2. Implementar Fase 2 (coordinator, timestamps e sync no resume).
3. Validar no aparelho: 5 abas em 360 dp/fonte 200%, sync após 6 h, permissão revogada e worker fallback.

## Sessão 2026-11-05 — Tutorial Fase C: ativação mensurável

**Objetivo:** fechar o ciclo do primeiro uso com primeira vitória, dicas contextuais, medição local exportável e versionamento.

### Concluído

- **Primeira vitória:** depois do primeiro check-in, o Hoje mostra “Prontidão atualizada — o treino de hoje já considera este check-in”. Depois da primeira importação, a lista de Corridas mostra “Corrida importada — toque para ver zonas, splits, o porquê do esforço e o story para compartilhar”.
- **Dicas contextuais únicas:** `FirstRunTipCard` + `FirstRunTipStore` mostram uma dica por tela, uma única vez: Corridas vazia, Tendências sem carga, primeira importação e primeiro check-in. O dismiss é permanente por dica.
- **Medição local:** `FirstRunMetricsStore` registra início, conclusão, pulo, maior passo, primeira ação, dismiss e conclusão do checklist. Nada sai do aparelho; os dados entram no JSON de backup como `firstRun`.
- **Versionamento:** `TutorialStore` grava `introVersion = 2` sem forçar quem já viu a v1 a repetir o tour; a revisão continua em Perfil → Ajuda.
- **Export:** `UserDataRepository.exportJson(firstRun)` aceita o objeto local e o inclui no backup; `DataManagementViewModel` injeta o store.
- **Testes:** +6 em `:app` (store de métricas, store de dicas e card de dica), além dos testes de tutorial/checklist já existentes. Total: **840 testes**.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` — verde.
- `today-checklist-dark.png` regravado com o card de primeira vitória.
- Nenhuma dependência nova; nenhum dado sai do aparelho.

### Decisões e observações

- **Métrica local, não analytics:** o app não adiciona SDK nem envia eventos. O usuário vê e exporta os próprios dados.
- **Primeira vitória acoplada ao primeiro uso:** o card de check-in só aparece enquanto o checklist de setup está ativo; depois disso, o Hoje fica limpo.
- **Dica única, sem insistência:** cada dica é dismissível e não volta. Não há streak, prazo ou cobrança.
- **Versão sem retrabalho:** usuários antigos não são forçados a rever o tour; a versão fica registrada para futuras migrações de conteúdo.
- **Ajuste pós-teste no aparelho:** o CTA primário da cena 1 virou `Continuar`; `Ver meu treino de hoje` saiu dali para o usuário não pular as cenas 2 e 3 sem querer. A cena 2 perdeu o `Voltar` duplicado (o ícone do topo resolve) e o `Depois` da cena 3 virou botão secundário.
- **Screenshot de gráfico:** `McLineChart`/`McBarChart` expõem `mc-chart-ready` quando o modelo Vico foi aplicado; os testes de screenshot esperam essa tag em vez de tempo fixo.

### Próximo passo

1. Validação no aparelho real dos cards, do checklist e do export `firstRun`.
2. Teste moderado com 5 usuários para ajustar copy/ordem.
3. Fase D: experimentos de ordem/CTA e spotlight opcional no Hoje.

## Sessão 2026-11-05 — Tutorial Fase B: 3 cenas com dados reais e checklist

**Objetivo:** trocar o carrossel de 4 páginas por uma revelação personalizada, explicar o motor em uma cena e levar o usuário a uma primeira ação sem sair do produto.

### Concluído

- **Camada sobre o Hoje:** o tutorial deixou de ser um gate antes do app. `MainContent` mostra o Hoje e, na primeira execução, uma camada em tela cheia por cima; ao terminar ou pular, o usuário já está no lugar certo.
- **Cena 1 — plano real:** `TutorialViewModel` lê perfil, check-in, métricas, atividades e plano; se a semana ainda não existe, gera com o mesmo `WeeklyPlanGenerator` e salva. A cena mostra nome, objetivo, disponibilidade, 3 sessões reais e o próximo treino. Sem plano, mostra fallback honesto; com erro, oferece “Tentar de novo”.
- **Cena 2 — como o coach pensa:** loop “Você corre → Eu leio esforço e descanso → Você recebe o próximo treino”, com prontidão real e o título do treino recomendado.
- **Cena 3 — primeiro passo:** três ações (check-in 30 s, importar corrida, Health Connect). O CTA primário é dinâmico: check-in → importar → saúde → “Ver meu treino de hoje”, conforme o que já foi feito.
- **Checklist no Hoje:** `FirstRunChecklistViewModel` + `FirstRunChecklistCard` mostram 3 passos com progresso, deep links e “Agora não”. O dismiss persiste por 7 dias; o card desaparece quando os 3 passos terminam. Sem streak, prazo ou cobrança.
- **Design system:** `TutorialActionCard` e `TutorialProgress`; painel visual com rota/glow; haptic leve na troca de cena; largura máxima 640 dp.
- **Testes:** +19 em `:app` (cenas, CTAs dinâmicos, fallbacks, fonte 200%, back, ViewModel com plano real, checklist/ViewModel, store e goldens). Total: **834 testes**.
- **Goldens:** `tutorial-{dark,light}`, `tutorial-2-{dark,light}`, `tutorial-3-{dark,light}` e `today-checklist-dark`.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` — verde.
- Nenhuma dependência nova; nenhum dado real em fixtures/goldens.
- O teste de importação CSV e as capturas de gráficos Vico voltaram a ser estáveis após ajuste de espera.

### Decisões e observações

- **Dados reais, não mock:** a cena 1 usa o plano que o motor já gera. Se não há dados, o tutorial não inventa números; mostra o que falta.
- **Checklist como continuação do tutorial:** a cena 3 apresenta as ações; o card no Hoje mantém o caminho visível sem prender o usuário.
- **Dicas contextuais adiadas:** as telas vazias já têm CTAs claros; a dica contextual única entra na Fase C junto com a primeira vitória e a medição local.
- **Tutorial revisível:** a rota de Perfil → Ajuda agora executa as ações da cena 3 e volta para o fluxo normal.

### Próximo passo

1. Validar no aparelho real o overlay sobre o Hoje, o back, a fonte 200% e o checklist.
2. Fase C: mensagem de primeira vitória, dicas contextuais e medição local.
3. Teste moderado com 5 usuários para ajustar copy/ordem.

## Sessão 2026-11-05 — Tutorial Fase A: base de produto, não rascunho

**Objetivo:** corrigir os problemas de plataforma e de composição do tour de 4 telas antes de reescrever a narrativa (Fase B).

### Concluído

- **Back nativo:** `BackHandler` volta uma página; na primeira, marca o tutorial como visto e sai. O tour não reaparece na próxima abertura.
- **Progresso legível:** dots de 8 dp viraram `TutorialProgress`, uma barra segmentada em `core:designsystem` com `progressBarRangeInfo` e descrição “Passo X de 4” para TalkBack.
- **Ação estável:** o CTA primário ocupa a largura toda em todas as páginas; “Voltar” virou ícone de 48 dp no topo, eliminando o salto de layout. “Pular” passou para `textSecondary`.
- **Composição:** o visual ganhou peso próprio (`weight`) com painel, rota da marca, glow sutil e pill de contexto; o texto fica ancorado logo abaixo, sem o vazio central da versão anterior.
- **Responsivo:** conteúdo limitado a 640 dp e centralizado em tablets; o texto rola quando a fonte cresce.
- **Strings:** todo o texto do tutorial saiu do Kotlin para `strings.xml`, com `tutorial_step_a11y` para leitura por voz.
- **Permissão no contexto:** `MainActivity` não pede mais `POST_NOTIFICATIONS` no primeiro frame. Perfil → Ajuda ganhou `NotificationReminderCard`, que explica frequência e só abre o diálogo do sistema quando o usuário toca em “Ativar lembretes”; negativa mantém o caminho para as configurações.
- **Testes:** +2 no `TutorialScreenTest` (progresso e fonte 200%), +1 `TutorialSystemBackTest`, +6 goldens (páginas 2–4 dark/light) e +1 no `ProfileScreenTest` (pré-permissão). Total: **815 testes**.
- **Estabilidade de screenshots:** as capturas de gráficos Vico passaram a esperar o modelo/layout antes do `captureRoboImage`; `MetricsImportViewModelTest` voltou a esperar o primeiro estado com `message != null` via Flow, eliminando timeout intermitente.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` — verde.
- Goldens novos: `tutorial-2-dark`, `tutorial-2-light`, `tutorial-3-dark`, `tutorial-3-light`, `tutorial-4-dark`, `tutorial-4-light`; `tutorial-dark`/`tutorial-light` regravados.
- Nenhuma dependência nova; nenhum dado real em fixtures/goldens.

### Decisões e observações

- **Fase A sem reescrever a narrativa:** o conteúdo ainda é o tour de 4 telas; a Fase B troca por 3 cenas com plano real.
- **Pré-permissão em Perfil → Ajuda:** é o caminho durável; a Fase C leva o convite para o momento pós-check-in/checklist.
- **Espera explícita em screenshot:** o Vico desenha depois do primeiro layout; `waitForIdle` sozinho não garantia o frame. A espera é só de teste, não de produção.

### Próximo passo

1. Validar no aparelho real: back, fonte 200%, TalkBack e leitura do painel em dark/light.
2. Iniciar a Fase B: cena 1 com nome/objetivo/plano real, cena 2 “como o coach pensa” e cena 3 “primeiro passo”.
3. Levar o checklist “Complete seu setup” para o Hoje e as dicas contextuais.

## Sessão 2026-11-04 — Gráficos de verdade: Vico, Tendências e painel de saúde
**Objetivo:** elevar a leitura dos gráficos e transformar a tela de saúde em um painel de recuperação, sem tirar o motor determinístico do centro.

### Concluído

- **Vico 3.3.1:** adicionado `com.patrykandpatrick.vico:compose` (Apache 2.0) ao `:core:designsystem`. Nenhuma feature importa Vico diretamente; `McLineChart` e `McBarChart` encapsulam eixos, unidade, tooltip, legenda, `contentDescription`, lacunas e estado vazio.
- **Tendências redesenhada:** volume com eixos em km e destaque da semana atual; conclusão do plano em %; PMC com **CTL/ATL/TSB** na mesma escala e eixo em pontos; prontidão em barras coloridas por nível (Baixa/Moderada/Alta); economia com média de 7 dias, variação e eixo ampliado com aviso explícito; heatmap com células inativas visíveis.
- **Saúde diária (nova visão):** a tela `profile/metrics-import` virou um painel antes das fontes: hero com sono, FC de repouso, HRV e SpO₂, cobertura de dias e seleção 7/30/60 dias. Cada métrica tem gráfico de linha com média móvel de 7 dias, base individual ou faixa-alvo, resumo numérico e “Ver tabela” com os últimos 7 dias.
- **Domínio puro:** `DailyMetricsTrendsCalculator` (core:domain/health) filtra a janela, preserva lacunas, calcula média móvel de 7 dias, base do período, variação, cobertura e faixas de sono (7–9 h) e SpO₂ (95–100%). RHR e HRV usam a base individual, nunca um alvo inventado.
- **Sem zero inventado:** dia sem medição continua ausente; a linha quebra em vez de ligar dois pontos distantes. O eixo dinâmico de RHR/HRV/economia vem acompanhado da nota de escala ampliada.
- **Acessibilidade:** todo gráfico novo tem `contentDescription` com resumo e fonte; a tabela por métrica é a alternativa textual; cores de prontidão continuam acompanhadas do rótulo.
- **Testes:** 8 do calculador de tendências, 4 da visão de saúde, 5 goldens (saúde dark/light/estreito, gráficos de saúde e recuperação), 3 goldens de Tendências com dados completos e 1 teste de ViewModel para janela/trends. Total: **805 testes**.
- **Docs:** `DESIGN_SYSTEM` §7/§8/§13, `TESTING` §3/§4, `ROADMAP` P1-07/P1-09 e addendum do `ADR-0007` com Vico 3.3.1 e alternativas rejeitadas.

### Evidências

- `./gradlew check` — testes, spotless, lint e cobertura verdes.
- `./gradlew koverVerify` — `core:domain` 98,16% de linhas (2.723/2.774), 83,39% de branches (2.098/2.516), 96,88% de instruções (20.088/20.736); parser FIT 93,01% de branches.
- Goldens novos: `health-dark`, `health-light`, `health-narrow-dark`, `health-charts-dark`, `health-recovery-dark`, `trends-charts-dark`, `trends-volume-dark`, `trends-efficiency-dark`, `trends-readiness-dark`; `trends-dark`/`trends-light` regravados.
- Lint: 0 erros.

### Decisões e observações

- **Vico, não várias bibliotecas:** Vico 3.3.1 ficou como único motor cartesiano por ser mantido, multiplataforma, Apache 2.0 e já previsto no ADR-0007. Compose Charts, KoalaPlot, YCharts e MPAndroidChart foram avaliados e rejeitados (controle de eixos, manutenção ou base View).
- **Canvas continua onde a marca manda:** gauge de prontidão, barra de zonas, heatmap e sparkline não foram reescritos; uma biblioteca genérica não entrega o comportamento específico desses componentes.
- **Eixo dinâmico é transparência, não truque:** RHR/HRV/economia usam zoom no intervalo dos dados e dizem isso na tela; sono e SpO₂ mantêm faixa fixa com alvo visível.
- **Painel reusa a tela de importação:** evita uma nova rota e mantém Health Connect/CSV como fontes explícitas, mas agora abaixo do que já foi medido. O empty state ainda leva a conectar/importar.
- **Locale:** eixos e tooltips formatam números em pt-BR (vírgula decimal), alinhados ao restante do app.
- **Sem LLM:** os gráficos só descrevem dados existentes; nenhum texto de recomendação é gerado por modelo.

### Próximo passo

1. Validar no aparelho real o toque (tooltip), a legibilidade em fonte 200% e o comportamento do gráfico de 26 semanas em tela estreita.
2. Revisar Tendências e Saúde com uma importação real (4 FIT/TCX sanitizados) e conferir se a escala dos dados reais não gera eixos apertados.
3. `P1-12`: validação E2E com 4 semanas de uso real.

## Sessão 2026-11-04 — Carga de treino explicada e TRIMP em minutos
**Objetivo:** fazer o usuário entender o primeiro card de Tendências e corrigir a escala dos pontos de carga.

- **Card reescrito:** a primeira carta agora diz que a carga é medida em **pontos de esforço**, calculados pela FC ou pelo ritmo, e que a comparação é com o próprio histórico. “Acumulada/Recente” virou **Base (média diária · 42d)** e **Fadiga (média diária · 7d)**; “Balanço” mostra a conta `base − fadiga`; “Carga” e “Aumento” ganharam hints `soma · 7 dias` e `7d ÷ 28d`.
- **Ajuda sob demanda:** “Entenda cada número” abre um bottom sheet com definições curtas de Base, Fadiga, Balanço (incluindo que negativo não é erro), Carga, Aumento (faixa 0,8–1,3) e Variedade.
- **Home alinhada:** o card de carga usa os mesmos rótulos/hints e o pill de ACWR passou de “vs. mês” para “vs. 4 sem” (a janela real é de 28 dias).
- **Bug de escala no TRIMP:** `TrainingLoadCalculator.trimp` multiplicava a duração em **segundos**, embora a fórmula de Banister use **minutos**. Isso inflava a carga em 60× (ex.: 30 min ≈ 3.231 em vez de ≈ 53,8 pontos) e produzia CTL/ATL/TSB e “Aumento” fora de escala. Corrigido para minutos; rTSS já estava correto.
- **Impacto:** a carga é recalculada a partir das atividades, sem migração; ACWR/monotonia são razões e não mudam de significado. Goldens `G-LOAD-01` e `G-LOAD-02` atualizados.
- **Testes:** `TrainingLoadCalculatorTest` fixa o TRIMP de 30 min em 53,85; `TrendsScreenTest` cobre o sheet de ajuda e os novos rótulos; goldens de Hoje/Tendências regravados.
- **Docs:** `SPORTS_SCIENCE` §6.1 explicita `dur(min)` e a escala de pontos de carga.

## Sessão 2026-11-04 — Prontidão sem nome de cor, volta para Hoje e atalho de perfil
**Objetivo:** tirar o nome da cor dos títulos de prontidão, consertar a volta para Hoje e abrir o Perfil pela foto.

- **Rótulos semânticos:** o gauge da Hoje e o histórico de Tendências passam de “Verde/Âmbar/Vermelho” para **Alta/Moderada/Baixa** (`readinessLabel`). A cor continua sendo o sinal visual, mas o texto se explica sozinho; o rationale de novos planos e treinos também deixou de dizer “prontidão não está verde”, “Prontidão âmbar” e “Prontidão vermelha” (planos já persistidos mantêm o texto até a próxima geração).
- **Bug da volta para Hoje:** a barra inferior usava `restoreState` também para a tela inicial. O Navigation guarda o estado da aba que foi deixada sob o id do `popUpTo`, então, depois de abrir Tendências pelo card “Ver tendências” e tocar em Hoje, ele reabria Tendências. `navigateToTab` agora nunca restaura a tela inicial (pop sem `saveState`); as demais abas continuam preservando estado.
- **Foto abre o Perfil:** o avatar da Home ganhou alvo de 44 dp com `Role.Button`, rótulo “Abrir perfil” e navega para a aba Perfil pelo mesmo caminho da barra inferior.
- **Testes:** `NavigationTest` reproduz a sequência Tendências → Hoje (inclusive entrando pelo card e saindo por outra aba) e falha com o código antigo; `TodayPlanTest` cobre o clique no avatar; racional do plano e do treino atualizados.
- **Docs:** `SPORTS_SCIENCE` §7.2 e `DESIGN_SYSTEM` §3.4 registram Alta/Moderada/Baixa como rótulo de UI.

## Sessão 2026-11-04 — Roteiro de câmera: overview → follow
**Objetivo:** animar o pitch real sem multiplicar snapshots na memória.

- **Script:** `StoryMapScript` define overview 32° e follow 42°; a troca acontece nos primeiros **0,6 s**, escondida por um fade-in a partir da cor de fundo, com reveal radial centrado no pin. O worker renderiza o overview em 1,3× (best-effort) e o follow continua vindo do staging (2,25×).
- **Render:** o overview fica sob o fade; o follow é revelado radialmente. Depois de 0,6 s só existe o follow — sem corte, sem dupla exposição e sem “pop” de nitidez.
- **Custo:** +1 snapshot e ~1–3 s de render no worker; nenhuma mudança no staging/UI. Sem rede, o overview é omitido e o follow cobre o vídeo.
- **Validação no S24 Ultra:** frames em 0,3 s (fade/overview), 0,9 s (follow) e 8 s; sem transição visível no meio do vídeo.
- **Docs:** addendum no ADR 0019 (§4) e STORY_V2 §19. 778 testes.

## Sessão 2026-11-04 — Story com câmera 3D real (projeção MapLibre portada)
**Objetivo:** trocar o "tilt falso" por perspectiva real sem perder o alinhamento da rota.

- **Projeção pura:** `StoryMapProjection` porta a cadeia de matrizes do MapLibre (FOV, perspectiva, pitch/bearing, Mercator 512); o teste top-down prova que ela reproduz o enquadramento antigo (route square, ±2 px) e o teste inclinado garante o bbox dentro da moldura.
- **Snapshot inclinado:** `MapBackgroundRenderer` usa `tilt(38°)` + bearing; `StoryPlan.geoPoints` (até 400) alimentam a rota projetada pela mesma câmera.
- **Câmera cinematográfica 2D:** `StoryPerspective` ganhou `nativeTilt`; o warp sintético é pulado no story, mantendo zoom/pan/rotação sem dupla perspectiva.
- **Pin:** foto desenhada fora da matriz da câmera, em pé, ~114 px.
- **Validação:** paridade top-down nos testes, frame real em Clássico e Satélite no S24 Ultra com a rota sobre as ruas; ADR 0019 registra o port e os limites (tilt fixo, sem terreno 3D).
- **Testes:** `StoryMapProjectionTest` (paridade, enquadramento inclinado, bearing); 778 testes.

## Sessão 2026-11-04 — Perfil com nome/foto, pin no story e leitura do coach na atividade
**Objetivo:** personalizar o app e o vídeo, e tirar o julgamento do plano de dentro do story.

- **Nome e foto:** `AthleteProfile` ganhou `name` e `avatarPath` (Room v10, migração 9→10); onboarding pede o nome (obrigatório, até 40 caracteres) e permite importar foto via `PickVisualMedia`, copiada para `filesDir/profile/avatar.jpg` (512 px, JPEG 90). O avatar substitui o “M” na Home e aparece no Perfil.
- **Pin do story:** `StoryFrameRenderer` desenha a foto como pin circular com anel lima e ponteiro; ele é desenhado **fora** da matriz da câmera (não gira com o mapa) e com ~114 px de diâmetro em 1080p. O exportador carrega a foto do perfil e a usa também na capa.
- **Leitura do coach:** saiu da prévia do story e virou um card privado na tela da atividade (“LEITURA DO COACH”, headline/prova/frase), usando `StoryVerdictCalculator` na carga da atividade.
- **Privacidade:** a foto fica em armazenamento privado do app; apagar todos os dados também remove o arquivo.
- **Testes:** pin no golden `story-avatar-dark.png`, leitura do coach no VM, nome obrigatório no onboarding, migração 9→10 e ajustes de perfis de teste; 775 testes.
- **Verificação:** `check`, `assembleDebug`, `verifyRoborazziDebug` e validação no S24 Ultra (home “Rafael”, foto e pin no vídeo).

## Sessão 2026-11-04 — Story público: destaques objetivos, mapa Terreno e aviso
**Objetivo:** o vídeo passa a fazer sentido para quem nunca viu o plano; o mapa ganha relevo e a primeira geração é explicada.

- **Sem julgamento de plano no vídeo:** saíram “longão forte demais”, “no alvo”, “leve demais” e “amanhã: 40 min leve”. O card por km agora mostra só ritmo, FC e calorias (com selo “KM MAIS RÁPIDO” quando faz sentido) e o encerramento usa `StoryHighlightsCalculator`: “2ª METADE MAIS RÁPIDA”, “RITMO CONSTANTE”, “KM MAIS RÁPIDO” ou “CORRIDA CONCLUÍDA”, com prova objetiva (ex.: “km 3 em 6:12”).
- **Leitura do coach continua privada:** o `StoryVerdictCalculator` segue no plano e aparece no card de prévia como “Leitura do coach (só você vê)”, fora do vídeo.
- **Mapa Terreno:** `StoryMapStyle.TERRAIN` adiciona `raster-dem` + `hillshade` (tiles públicos Mapzen/AWS) ao estilo `liberty`, com atribuição “Elevation Mapzen” no frame. O estilo Clássico continua o padrão.
- **Mapa Satélite:** `StoryMapStyle.SATELLITE` usa World Imagery (Esri/Maxar) com véu escuro e as mesmas labels vetoriais por cima; atribuição “Imagery © Esri · Data © OpenStreetMap”. É o estilo recomendado para cidades planas (hillshade praticamente não aparece em Natal).
- **Aviso de primeira vez:** `StoryIntroStore` mostra um cartão explicando o download de tiles (e satélite/relevo conforme o estilo), que fica em cache e não envia coordenadas exatas; “Entendi” dispensa e persiste.
- **Botão “Criar story”:** largura total e 48 dp de altura (`McPrimaryButton` ganhou `minHeight`).
- **Testes:** `StoryHighlightsCalculatorTest` (5), `StoryIntroStoreTest`, casos de estilo no VM, `OpenFreeMapStyleTest` (hillshade) e codec da paleta; goldens do story refeitos.
- **Verificação:** `check`, `assembleDebug` e `verifyRoborazziDebug` verdes.

## Sessão 2026-11-04 — Story: progresso real, foreground e encoder na GPU
**Objetivo:** destravar a geração no aparelho (0% eterno, cancelar simbólico, 3 min de espera).

- **Progresso em 0%:** `lastProgressMs = Long.MIN_VALUE` fazia `now - lastProgressMs` estourar para negativo; `setProgress` nunca era chamado. A notificação escapava pelo caso `fraction <= 0`, o que mascarava o bug.
- **Foreground service:** `StoryExportWorker` sobe como `dataSync` antes do trabalho pesado e atualiza a notificação via `setForeground` (nunca com `notify` no mesmo id — isso substituía a notificação do FGS e o sistema derrubava o job).
- **Estado restaurado:** o `init` do `ActivityDetailViewModel` sobrescrevia o estado com `ActivityDetailUiState()` novo, apagando o `Generating/Done` restaurado do WorkManager; agora usa `update {}`. `FAILED` sem `outputData` passa a ler a mensagem persistida por `StoryExportFailureStore` (o WorkManager não persiste outputData em falha).
- **Encoder na GPU:** medição no S24 Ultra: ~190 ms/frame (fill YUV 113 ms + render 75 ms). O `MediaCodec` passou a receber o frame pelo Surface (`COLOR_FormatSurface`, EGL/GLES via `StorySurfaceEncoder`) em thread única; `fill` caiu para ~1,5 ms. Filtro de cor do mapa por frame foi removido (~13 ms). Total ~42–52 ms/frame; export de 30 s caiu de ~3 min para ~50 s.
- **Validação no aparelho:** MP4 1080×1920, 30 fps, 900 frames, 30,000 s; capa correta; export concluiu com o app em segundo plano.
- **Testes:** `StoryExportFailureStoreTest` (2), `StoryNotificationTest` (1); 760 testes no total.
- **Docs:** `ADR-0018` §2.4 (GPU/foreground) e `STORY_V2` §15 (números medidos).

## Sessão 2026-11-04 — Story: mapa mais limpo e nítido (e o limite do tilt)
**Objetivo:** elevar a leitura do mapa sem quebrar o alinhamento rota/ruas.

- **Estilo outdoor:** `OpenFreeMapStyle` agora remove camadas de POI, transporte e aeroporto do `liberty` antes do snapshot; labels de cidade/rua seguem ampliados com halo. Mapa limpo, rota como único elemento colorido.
- **Nitidez:** supersampling do snapshot de 1,95× para 2,25× (2430×4320); custo estimado de ~42 MB de ARGB — validar em aparelho de RAM baixa.
- **Foco na rota:** halo radial lima acompanhando o marcador e ticks discretos por km percorrido, ambos no `Canvas` (determinísticos, sem rede).
- **Tilt nativo — bloqueio registrado:** o `MapSnapshotter` 12.3.1 aceita `tilt`/`bearing`, mas não expõe `Projection`/`getMapAsync` (confirmado no AAR). Sem projeção, um snapshot inclinado desalinharia a rota animada. Saídas mapeadas em `STORY_V2` §14 (`ADR-0015` addendum): portar a matriz de câmera do MapLibre ou assar a rota no snapshot com revelação por keyframes. Fica como spike com validação em aparelho.
- **Golden:** 7 snapshots do story regravados (halo + ticks); nenhuma mudança em tutorial/perfil.
- **Testes:** +1 em `OpenFreeMapStyleTest` (clutter removido); verificação visual do story verde.
- **Verificação:** `check`, `:app:assembleDebug` e `koverVerify` verdes.

## Sessão 2026-11-04 — Story: geração em segundo plano e cancelamento real
**Objetivo:** tirar o story do fluxo "prende a tela e o cancelar é simbólico", sem tocar no motor determinístico.

- **WorkManager (`ADR 0018`):** `exportStory()` virou `StoryExportCoordinator` → `StoryExportWorker` (`@HiltWorker`), com nome único `story-export-<activityId>` e `ExistingWorkPolicy.REPLACE`. O app pode ser fechado; o worker continuar e notificar.
- **Plano reconstruído:** `StoryPlanLoader` + `StorySessionResolver` recarregam atividade, LTHR e sessões planejadas dentro do worker; o mapa da prévia viaja como PNG em `cacheDir/stories/story-map-<id>.png` e só é re-renderizado se o cache sumir (com `Result.retry()` para falha transitória de rede).
- **Cancelamento de verdade:** `CanvasStoryVideoExporter` (novo nome da implementação; interface `StoryVideoExporter`) recebe `isCancelled` derivado do `Job`, checa antes de cada frame e antes do `END_OF_STREAM`, libera codec/muxer e apaga o MP4 parcial. `cancelStory()` chama `cancelUniqueWork` e o worker trata `CancellationException` como cancelamento.
- **Progresso e ETA:** `setProgress` a cada 600 ms com fração e `etaSec`; `StoryEtaEstimator` (puro) suaviza a taxa e faz clamp; a UI mostra “Cerca de N s restantes”, aviso “Pode sair da tela” e botão Cancelar no estado de geração.
- **Estado restaurado:** o card observa o `WorkInfo` por nome único; reabrir a tela adota `Generating`/`Done`/`Error` de um export em andamento ou recém-concluído, ignorando saídas obsoletas quando o usuário já mudou de estado.
- **Notificação:** `StoryNotifier` em canal `meucoach-story`, com deep link para o treino e respeito a `POST_NOTIFICATIONS`.
- **Testes:** 28 novos — `StoryEtaEstimatorTest` (8), `StoryPaletteCodecTest` (2), `StoryExportProcessorTest` (6), `StoryExportCoordinatorTest` (4), `ActivityDetailViewModelTest` (7 de fluxo/estado) e `ActivityDetailScreenTest` (1 de geração); o encoder real continua validado só em aparelho.
- **Verificação:** `./gradlew check`, `:app:assembleDebug` e `koverVerify` verdes; lint 0 erros.

## Sessão 2026-11-03 — Tutorial de boas-vindas (primeira abertura)

### Concluído

- **Tour de 4 telas** (`ui/tutorial`): boas-vindas (“Seu coach de corrida”), as telas do app (Hoje/Corridas/Tendências/Perfil), o que mantém o coach informado (check-in das 4 perguntas com lembrete às 18h, corridas importadas via FIT/TCX/GPX compartilhados, Health Connect, calibração por prova/teste de 30 min) e “Você no controle” (nada sai do aparelho, explicação do treino sem jargão, registrar conclusão/adiamento/pulo, exportar ou apagar dados). Ícone de página em `accentSoft`, bullets com ponto lima, dots de progresso, botões `Continuar`/`Voltar`/`Tudo pronto` e `Pular` (finaliza e marca como visto).
- **Gate de primeira execução:** quando existe perfil e o tutorial nunca foi concluído, o app abre o tour em tela cheia (sem bottom bar) antes de Hoje. Usuários antigos veem o tour uma única vez após atualizar. `TutorialViewModel` (`@HiltViewModel`) expõe `seen`; `TutorialStore` persiste a flag em SharedPreferences (`meucoach_tutorial`), no padrão do `HealthSyncStore` — sem migração de Room.
- **Rever o tutorial:** nova seção “Ajuda” no Perfil (antes de “Editar perfil”) com card “Rever o tour de boas-vindas” e botão “Rever tutorial”; rota `tutorial` esconde a bottom bar e sempre finaliza com `popBackStack`.
- **Texto alinhado ao produto:** sem jargão interno (uma menção genérica a FC/HRV/SpO₂ já traduzidas em outras telas), tom sem culpa (“o app fica conservador” quando falta dado), “Por que este treino?” como porta de explicação.
- **Testes:** 10 novos do tutorial (`TutorialStoreTest` 2, `TutorialViewModelTest` 3, `TutorialScreenTest` 3, `TutorialScreenshotTest` 2 com goldens dark/light) + 1 no perfil (card abre o callback de revisão). Call sites de `ProfileContent` atualizados; goldens de Perfil regravados.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug koverVerify` — sucesso.
- 726 testes, 0 falhas (27 `core:model`, 279 `core:domain`, 89 `core:data`, 331 `:app`).
- Lint: 0 erros; 23 avisos não bloqueantes (aviso `UseKtx` do tutorial corrigido com `prefs.edit { }`).
- Goldens novos: `tutorial-dark.png` e `tutorial-light.png`.

### Decisões e observações

- **SharedPreferences, não Room:** a flag é preferência de UI, não dado do atleta; acompanha o padrão do `HealthSyncStore` e nunca exige migração de schema.
- **Depois do onboarding, não antes:** o tour assume que o usuário já tem perfil, então explica “Calibrar” e “Health Connect” com contexto real; o onboarding continua sendo a única coisa na primeira execução sem perfil.
- **Pular = visto:** “Pular” também marca o tutorial como concluído; a revisão fica no Perfil, sem insistência.
- **Conteúdo declarativo, não interativo:** seguiram o padrão do próprio onboarding (steps declarativos) em vez de spotlight sobre cards reais — mais barato de manter e testável em CI.

### Próximo passo

1. Validar o tour no aparelho real (fluxo pós-onboarding e o acesso pelo Perfil).
2. `P1-12`: validação E2E com 4 semanas de uso real.

## Sessão 2026-11-03 — Câmera flyover do story

### Concluído

- **Câmera que segue o corredor:** `StoryMotion` agora mantém o ponto atual da rota em 43% da altura, começa no overview (1,18×/8°), mergulha em 1,8 s para 1,72×/32° e puxa de volta no primeiro 1,2 s do frame final.
- **Rotação com direção:** a rotação acompanha o heading suavizado da rota, limitado a ±22° para o snapshot ainda cobrir o 9:16; o pitch sobe até 32° e o yaw dá um roll de até 2,5°.
- **Perspectiva mais 3D:** `StoryPerspective` passou a derrubar a borda superior em direção ao horizonte, além de estreitar o topo e alargar a base. O mapa lê como plano inclinado, não apenas como trapézio.
- **Cards e encerramento:** `+0,06` de escala e `+3°` de pitch durante o card; o pullback do encerramento revela a rota inteira atrás do frame final.
- **Rota estável no zoom:** linha, glow e marcadores são compensados por `scale / cameraScale` para manter o mesmo tamanho de tela durante o voo.
- **Mapa nítido:** snapshot de 1,75× (1890×3360), escala de overview no layout e rota projetada no mesmo quadrado.
- **Testes:** `StoryMotionTest` reescrito para overview/mergulho/follow/heading/cards/pullback/teto de escala; `StoryPerspectiveTest` ganhou o caso do horizonte. Goldens do story refeitos.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` — sucesso.
- 714 testes, 0 falhas (27 `core:model`, 279 `core:domain`, 89 `core:data`, 319 `:app`).
- Cobertura `core:domain`: 98,17% de linhas (2.622/2.671), 83,16% de branches (2.049/2.464), 96,90% de instruções (19.475/20.099).
- Lint: 0 erros; 23 avisos não bloqueantes.
- Goldens atualizados: `story-frame-dark`, `story-frame-logo-dark`, `story-map-dark`, `story-card-verdict-dark`, `story-final-dark`, `story-final-map-dark` e `story-final-verdict-dark`.

### Decisões e observações

- **Rotação limitada é intencional:** sem limite, o retângulo do snapshot gira para fora do frame e abre buracos pretos. Com 22° e 1,72× a cobertura é segura e o movimento continua evidente.
- **Zoom alto exige snapshot maior:** 1,75× mantém o mapa praticamente 1:1 no follow. Se o export no aparelho ficar lento, o primeiro ajuste é cair para 1,5×/1,55×.
- **Ainda não é terreno 3D:** a homografia inclina o plano do mapa; um flyover com relevo exigiria DEM e re-renderização do mapa, fora do escopo desta rodada.
- **Próximo passo:** gerar um vídeo real no aparelho e avaliar ritmo, legibilidade dos labels e tempo de export.

## Sessão 2026-11-03 — LTHR manual, calibrar por corrida e câmera do story

### Concluído

- **`CalibrationCandidateDetector`** (`core:domain`): aceita apenas corrida/esteira recente (≤ 8 semanas), de 25–35 min, ≥ 1 km, FC média presente, ≥ 10 amostras de FC cobrindo ≥ 60% dos samples, variação p10–p90 ≤ 30 bpm e sem pausa > 2 min. Fora disso, nenhuma oferta de calibração.
- **LTHR manual no perfil:** campo “FC no limite” no passo Rotina, validado contra 100–230 bpm, FC de repouso e FC máxima observada. Editar o perfil preserva VDOT/pace de limiar.
- **“Usar esta corrida para calibrar”:** card no detalhe da atividade quando o detector aprova; abre a calibração com distância, tempo, data e FC preenchidos e um aviso para confirmar que foi esforço máximo e contínuo. Nada é calculado nem salvo sem o toque em Calcular/Salvar.
- **Navegação:** rota `profile/calibration?activityId={activityId}`; o perfil continua abrindo a calibração sem atividade.
- **Câmera do story:** `StoryMotion` ganhou foco de zoom por card (+0,04), `pitch` de 0 → 4° → 0 e `yaw` de 0 → 2° → 0 → −2° → 0. `StoryPerspective` aplica uma homografia rasa ao mapa **e** à rota com a mesma matriz; `MAX_CAMERA_SCALE` subiu para 1,16 e o layout reserva esse push.
- **Testes:** 11 no detector, 2 no `OnboardingValidator`, 1 no `OnboardingScreen`, 2 no `CalibrationViewModel`, 2 no `ActivityDetailViewModel`, 2 no `ActivityDetailScreen`, 1 no `CalibrationScreen`, 2 no `StoryMotion` e 3 no `StoryPerspective`.

### Evidências

- `./gradlew check` — sucesso (inclui testes, spotless, koverVerify, lint e parser FIT).
- 709 testes, 0 falhas (27 `core:model`, 279 `core:domain`, 89 `core:data`, 314 `:app`).
- Cobertura `core:domain`: 98,17% de linhas (2.622/2.671), 83,16% de branches (2.049/2.464), 96,90% de instruções (19.475/20.099).
- Lint: 0 erros; 23 avisos não bloqueantes; nenhum no código novo.
- Goldens atualizados: `onboarding-routine-dark`, `profile-dark`, `profile-light`, `story-frame-dark`, `story-frame-logo-dark`, `story-map-dark`, `story-card-verdict-dark`, `story-final-verdict-dark`, `story-final-dark` e `story-final-map-dark`.
- `./gradlew :app:verifyRoborazziDebug` — sucesso.

### Decisões e observações

- **LTHR manual não é inferência:** o valor é do usuário, então não recebe `ruleId`; as recomendações continuam citando `R-CAL-01`/`R-CAL-02` quando usam a calibração.
- **Corrida elegível ainda pede confirmação:** o detector reduz o risco, mas não consegue provar que o esforço foi máximo. O app nunca grava um LTHR silenciosamente.
- **Câmera é uma aproximação consciente:** a homografia inclina o snapshot inteiro; um pitch real de MapLibre exigiria re-renderizar o mapa por frame e uma matriz de projeção própria. O alinhamento rota/ruas foi preservado e o limite está em `docs/STORY_V2.md` §12.
- **Próximo passo:** validar em aparelho real o fluxo de calibração por corrida e o movimento da câmera; se o tilt não convencer, avaliar `MapSnapshotter` com pitch na Fase D.

## Sessão 2026-11-03 — Story v2 (Fase B): veredito do coach e rota por zona

### Concluído

- **`StoryVerdictCalculator`** (`core:domain`): transforma sessão planejada + zonas de FC em manchete, prova (`% no alvo`), frase do coach, selos por km e metadados de auditoria. Alvos: fácil Z2, longão Z1–Z2, qualidade Z4–Z5; 70% do tempo medido dentro da zona conta como “no alvo”.
- **Fallbacks honestos e voltados ao público do story:** sem plano, sem LHTR ou sem FC, o veredito fica nulo e o encerramento usa “Corrida feita” + “Cada corrida conta.”, sem expor plano, calibração ou jargão interno.
- **Card por km:** selo `NO ALVO`/`FORTE DEMAIS`/`LEVE DEMAIS`, barra de splits com o km atual aceso e contador de ritmo/FC/kcal nos primeiros 0,45 s.
- **Frame final:** `TREINO CONCLUÍDO` vira overline, a manchete do veredito ganha destaque, o percentual entra abaixo e a frase do coach fecha com o próximo treino da semana.
- **Rota por zona:** `StoryZoneRun` pinta o trecho percorrido com as cores de Z1–Z5; sem LTHR, a rota continua no lima da marca.
- **Fluxo:** `ActivityDetailViewModel` carrega a sessão planejada da data local da atividade e a próxima sessão da semana antes de montar o story.
- **Testes:** 14 testes novos no domínio (alvo, acima, abaixo, longão, qualidade, descanso, sem plano, sem calibração, sem FC, selos e texto sem `ruleId`), 2 do planner, 2 do ViewModel e 2 goldens novos.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug koverVerify` — sucesso.
- 683 testes, 0 falhas (27 `core:model`, 268 `core:domain`, 89 `core:data`, 299 `:app`).
- Cobertura `core:domain`: 98,14% de linhas (2.590/2.639), 83,10% de branches (2.016/2.426), 96,89% de instruções (19.248/19.866).
- Goldens novos `story-card-verdict-dark.png` e `story-final-verdict-dark.png`; goldens finais existentes atualizados com o fallback “Corrida feita”.

### Decisões e observações

- **Veredito é leitura, não nota:** o selo descreve o esforço do dia (“forte demais hoje”), nunca culpa ou “errado” (`PRODUCT.md` §5.5).
- **70% é o piso:** abaixo disso, o lado com mais tempo decide o tom; empate escolhe a leitura mais gentil.
- **A próxima sessão só vira “amanhã” quando é o dia seguinte:** caso contrário, “Próximo”.
- **Sem dados, sem selo:** ausência de plano/calibração/FC reduz o veredito a esforço, sem inventar alvo.

## Sessão 2026-11-03 — Story v2 (Fase A): área segura, câmera e film look

### Concluído

- **Decisão de tom:** veredito de treinador com o número como prova — o selo grande usa “Fácil bem feito” e o percentual entra menor. Registrado em `docs/STORY_V2.md` §9.
- **Área segura do Instagram:** `StoryLayout` centraliza a geometria 9:16 e reserva 13% no topo e na base. Logo no topo, métricas em linha, atribuição OSM com fundo próprio, card até 84% da altura e assinatura “Seu treino, com contexto.” no frame final.
- **Câmera:** `StoryMotion` aplica zoom (1,08→1,13), rotação (0→2°→0) e deriva mínima ao mapa **e** à rota com a mesma matriz; o alinhamento às ruas continua exato. O fator fixo de 1,2× do mapa foi substituído pela moldura da rota.
- **Nitidez:** snapshot do mapa a 1,15× (1242×2208) desenhado reduzido; push e rotação sem borrar labels.
- **Film look:** grade de cor, grão determinístico, vinheta e sombra nas métricas para leitura sobre o mapa claro.
- **Formato e capa:** 30 fps, 10 Mbps, capa PNG 1080×1920 em `Pictures/MeuCoach` e mensagem “Vídeo e capa salvos na galeria”.
- **Performance:** buffer de pixels do encoder reutilizado (antes ~8 MB por frame) e grão aplicado pelo exporter (`StoryFilm`), fora dos goldens.
- **Testes:** `StoryLayoutTest`, `StoryMotionTest`, `StoryFilmTest`, câmera e goldens do story atualizados; teste de UI para a capa.

### Evidências

- `./gradlew spotlessCheck :app:testDebugUnitTest` — sucesso.
- Goldens `story-frame-dark`, `story-frame-logo-dark`, `story-map-dark`, `story-final-dark` e `story-final-map-dark` atualizados.

### Decisões e observações

- **A marca não pode morar no rodapé:** o rodapé é da UI do Instagram. O logo foi para o topo e a assinatura do encerramento foi para dentro do card.
- **A câmera move mapa e rota juntos:** qualquer transformação aplicada só à rota quebraria a correspondência com as ruas.
- **O card cobre a cauda da rota:** é intencional; o painel opaco evita que a linha cruze os números e mantém a leitura limpa.
- **Fase B é a que muda o patamar:** veredito por km, rota colorida por zona e HUD cinético ainda não estão implementados.

## Sessão 2026-11-03 — Perfil → Saúde e dados: explicar o Health Connect

### Concluído

- **Perfil:** a seção “Dados” virou “Saúde e dados”. O card “Alimente o coach com seu descanso” diz o benefício (prontidão e treino do dia mais certos), mostra o Health Connect com um pill de estado real (`Conectado · N dias`, `Ainda não conectado`, `Indisponível neste aparelho`) e explica em uma frase o que é o app de saúde do Android. O backup (“Exportar ou apagar dados”) saiu do mesmo bloco e ganhou um card próprio, “Seus dados, sob seu controle”.
- **Estado real no perfil:** `ProfileViewModel` combina perfil, métricas diárias e status do Health Connect (`HealthDailySource` + `HealthSyncStore`), com refresh no `onResume`; o perfil passa a provar que o coach já usa os dados, em vez de só anunciar a integração.
- **Tela de dados:** “Métricas diárias” virou “Seus dados de saúde”, com o Health Connect em primeiro lugar, um bloco “O que isso muda no treino” (prontidão, risco de exagero e um exemplo com os mesmos guardrails do motor), o CSV como alternativa explícita (“Sem Health Connect? Use um CSV”) e o diagnóstico renomeado para “O que já está salvo”.
- **Quando o Health Connect não está disponível:** a tela oferece “Instalar o Health Connect” (Play Store, com fallback web) e diz que, no Android 14+, ele já vem no sistema.
- **Vocabulário único:** `healthConnectStatusLabel` e `healthConnectLastSyncLabel` (em `ui/common`) são compartilhados pelo perfil e pela tela de dados; “variabilidade cardíaca (HRV)” e “oxigenação (SpO₂)” aparecem por extenso na primeira menção.
- **Testes:** 6 novos testes do vocabulário e casos de UI para conectar, sincronizar, instalar e exibir dias salvos; goldens de perfil atualizados com o estado conectado.

### Evidências

- `./gradlew spotlessCheck :app:testDebugUnitTest` — sucesso.
- `:app:verifyRoborazziDebug` — goldens de perfil e dados verificados.

### Decisões e observações

- **Benefício antes do mecanismo:** o usuário não precisa saber o que é Health Connect para entender que sono e recuperação mudam o treino de hoje; a definição vem logo depois, curta e sem jargão.
- **Status é prova:** um pill com “47 dias” comunica mais do que “Gerenciar métricas”; números ausentes continuam ausentes (sem `0 dias`).
- **Backup não é saúde:** misturar importar métricas com apagar tudo fazia o usuário hesitar; agora são duas intenções separadas.
- **Sem permissão não é erro:** “Ainda não conectado” convida; “Indisponível neste aparelho” explica, e o CSV permanece como caminho válido.

## Sessão 2026-11-03 — Fase 2: plano, carga, métricas e perfil

### Concluído

- **Plano da semana:** cada sessão em uma linha (dia · título · duração); pill só para “Feito”/”Pulado”. O rationale aparece em duas linhas e ganha “Ver mais/Ver menos” quando passa do preview.
- **Carga vazia:** quando não há corrida nem carga (`ctl`/`atl`/`tsb` zerados e 0 km), o card mostra “Nenhuma corrida nesta semana” e o atalho para Tendências, em vez de 0,0 km + 0/0/0.
- **Métricas diárias:** subtítulo curto, Health Connect sem pill lateral, formato CSV atrás de “Ver formato do CSV” e “Escolher CSV” como secundário — sobra um único botão lima (Sincronizar).
- **Perfil:** card “Métricas diárias” com subtítulo “Sono, FC de repouso, HRV e SpO₂ · Health Connect ou CSV” e ação “Gerenciar métricas”.
- **Testes:** formato CSV colapsado, carga vazia e rationale expansível cobertos; goldens verificados.

### Evidências

- `./gradlew check spotlessCheck koverVerify :app:assembleDebug :app:verifyRoborazziDebug` — sucesso.
- 645 testes, 0 falhas (27 `core:model`, 254 `core:domain`, 89 `core:data`, 275 `:app`).
- Cobertura `core:domain` inalterada: 98,40% de linhas, 83,65% de branches.
- Lint sem erros.

### Decisões e observações

- **Um primário por tela:** o sync é a ação lima; o CSV é a alternativa secundária.
- **Formato não é conteúdo de primeira tela:** o cabeçalho técnico do CSV fica sob demanda, mas continua acessível.
- **Zero não é estado vazio:** 0 km e 0/0/0 liam como fracasso; a mensagem explica que falta uma corrida, não que a carga é zero.
- **Rationale recolhível:** duas linhas preservam o resumo; “Ver mais” evita esconder a progressão e o deload.

### Próximo passo

1. Reimportar uma corrida e revisar os cards de Tendências e do detalhe da atividade com dados reais.
2. `P1-12`: validação E2E com 4 semanas de uso real.
3. Fase 3 do plano de apresentação: `ROADMAP.md` U-01 a U-04 (termos, check-in em uma linha, confiança do plano e revisão com corrida real).

## Sessão 2026-11-03 — Hoje: cards compactos e prontidão explicada

### Concluído

- **Sinais de prontidão sem quebra no meio da palavra:** cada sinal agora usa duas linhas (rótulo e valor + hint), com `maxLines`/ellipsis; “Variabilidade cardíaca / acima” deixou de virar “aci/ma” em 360 dp.
- **Menos ruído:** o hint “ok” do sono saiu; HRV mostra “média · 7 noites”; FC de repouso mostra “estável” quando o delta é zero (fim do “-0 bpm”) e “média mensal” quando há variação.
- **Sheet por contexto:** “Por que esta prontidão?” abre um rationale próprio, construído a partir de sono, HRV, FC de repouso e check-in; “Por que este treino?” continua com o rationale da recomendação.
- **Catálogo:** `R-READY-01`, `EV-PLEWS-2013`, `EV-BUCHHEIT-2014` e `EV-WALSH-2021` entraram no `ExplanationCatalog`, mantendo a auditoria.
- **Plano da semana:** a pill de tipo repetia o título (“Longão” ao lado de “Longão”); agora só aparece para sessões concluídas ou puladas (“Feito”/“Pulado”).
- **Golden novo:** `today-narrow-dark.png` em 360 dp, além de `today-dark`/`today-light`, para travar a regressão de largura.
- **Testes:** +4 em `:app` (título do sheet, rationale da prontidão, delta zero e pill única) e catálogo atualizado no domínio.

### Evidências

- `./gradlew check spotlessCheck koverVerify :app:assembleDebug :app:verifyRoborazziDebug` — sucesso.
- 644 testes, 0 falhas (27 `core:model`, 254 `core:domain`, 89 `core:data`, 274 `:app`).
- Cobertura `core:domain`: 98,40% de linhas, 83,65% de branches.
- Lint sem erros.

### Decisões e observações

- **Duas linhas por sinal:** o valor à direita espremia o rótulo em 360 dp; empilhar rótulo + valor/hint preserva a leitura e mantém a altura parecida.
- **“Estável” em vez de “0 bpm”:** zero é um delta válido, mas “estável” comunica melhor e evita o sinal negativo.
- **Sheet da prontidão é determinístico:** os textos vêm dos mesmos componentes do motor, sem LLM; regras e evidências continuam sob demanda.
- **Plano ainda tem rationale de 3 linhas:** reduzir isso e o card de carga vazio ficam para a Fase 2 do plano de apresentação.

### Próximo passo

1. Fase 2 do plano: compactar o plano da semana, o card de carga vazio e a tela de Métricas (um primário por tela, CSV colapsável).
2. Reimportar uma corrida e revisar os cards de Tendências e do detalhe da atividade com dados reais.
3. `P1-12`: validação E2E com 4 semanas de uso real.

## Sessão 2026-11-03 — Apagar dados zera a janela do Health Connect

### Concluído

- **Bug:** “Exportar ou apagar dados” apagava o banco, mas não a marca d'água do sync do Health Connect (`meucoach_health_sync`). Um perfil novo herdava a data do sync anterior e lia só o intervalo incremental (2 dias), em vez dos 30 dias iniciais.
- **`HealthSyncStore.reset()`** remove a data do último sync; `UserDataRepository.deleteAllData` chama o reset depois da transação.
- **Injeção:** `UserDataRepository` recebe o `HealthSyncStore` (mesmo singleton do `HealthSyncService`), garantindo que a tela e o worker usem a mesma marca.
- **Recuperação no aparelho:** com a marca antiga removida, o sync voltou a importar 30 dias (05/10 a 03/11), com 29 dias de sono, 30 de FC de repouso, 28 de HRV e 28 de SpO₂.
- **Testes:** `UserDataRepositoryTest` cobre o reset; constructores de `ActivityRepositoryTest` e `DataManagementViewModelTest` atualizados.

### Evidências

- `./gradlew check spotlessCheck koverVerify :app:assembleDebug` — sucesso.
- 640 testes, 0 falhas (27 `core:model`, 254 `core:domain`, 89 `core:data`, 270 `:app`).
- Cobertura `core:domain` inalterada: 98,39% de linhas, 83,65% de branches.
- No aparelho: “30 dias importados do Health Connect” e “30 dias salvos · última em 03/11/2026”.

### Decisões e observações

- **Reset fora da transação:** o `SharedPreferences` não participa da transação do Room; o reset acontece só depois de a exclusão do banco concluir.
- **Impacto:** apagar os dados e criar um perfil novo volta a ler a janela completa; apagar apenas um dia (`DailyMetricsRepository.delete`) não altera a marca.
- **Dias recentes incompletos são esperados:** o Health Connect ainda pode não ter sono/HRV/SpO₂ do dia corrente; ausência continua `null`.
- **Treinos não foram reimportados:** não havia `import_jobs`, arquivos em `files/imports` nem atividade após o reset. Se uma importação de FIT/TCX/GPX falhar, o próximo passo é capturar a mensagem da tela e o log do `ImportWorker`.

### Próximo passo

1. Reimportar um FIT/TCX/GPX e confirmar que a atividade volta à lista.
2. `P1-12`: validação E2E com 4 semanas de uso real.

## Sessão 2026-11-03 — Mescla de métricas diárias por fonte

### Concluído

- **`DailyMetricsMerger`** (puro, `core:domain`) mescla um dia existente com um dia recebido campo a campo.
- **Precedência:** `MANUAL` > `HEALTH_CONNECT` > `CSV`; fonte de menor precedência só preenche campos nulos e nunca apaga valores. Mesma fonte atualiza o dia, para que reimportar corrija.
- **`DailyMetricsRepository.saveAll`** lê a linha existente dentro da transação e grava a mescla, preservando `createdAt`.
- **`source`:** guarda a fonte dominante do dia. Proveniência por campo fica para um ADR futuro (exigiria schema v10).
- **Docs:** `ADR-0016`, índice de decisões, `DATA_MODEL.md` §3.5/§6 e `ROADMAP.md` (P1-09); corrigidos também dois itens desatualizados do roadmap (histórico de conclusão e “check-in com streak”, que contrariava o princípio sem culpa).
- **Testes:** 8 do merger no domínio, 2 no repositório e 1 de integração no `HealthSyncService`.

### Evidências

- `./gradlew check spotlessCheck koverVerify :app:assembleDebug` — sucesso.
- 639 testes, 0 falhas (27 `core:model`, 254 `core:domain`, 88 `core:data`, 270 `:app`).
- Cobertura `core:domain`: 98,39% de linhas, 83,65% de branches.
- Lint sem erros.

### Decisões e observações

- **Health Connect continua vencendo o CSV** em campos compartilhados, como o `DATA_MODEL.md` §6 já pedia; o CSV entra como fallback nos campos que o dia do Health Connect não trouxe.
- **Valores manuais são intocáveis** por fontes automáticas.
- **Sem mudança de schema:** a mescla acontece na leitura/gravação; nenhuma migração nova.
- **Custo:** uma leitura extra por dia dentro da transação; lotes de sync são de no máximo 30 dias.
- **Limite conhecido:** quando o dia mistura fontes, `source` registra só a dominante. Nenhuma tela exibe esse campo hoje.

### Próximo passo

1. Validar no aparelho um dia que receba CSV e sync do Health Connect.
2. `P1-12`: validação E2E com 4 semanas de uso real.
3. Se a proveniência por campo for necessária, abrir ADR com migração dedicada.

## Sessão 2026-11-03 — Apagar uma atividade pelo detalhe

### Concluído

- **Menu no detalhe:** o cabeçalho da atividade ganhou `Mais opções` → `Apagar atividade`, em coral de perigo.
- **Confirmação explícita:** dialog “Apagar esta atividade?” explica que ela sai do histórico, das tendências e do cálculo de carga, e que a ação não pode ser desfeita.
- **Soft delete:** `ActivityDetailViewModel.deleteActivity()` usa `ActivityRepository.deleteActivity` (marca `deletedAt`), mantendo a política do Room e permitindo restaurar ao reimportar o mesmo arquivo.
- **Feedback:** ao concluir, o detalhe volta para a lista; falha mostra um dialog “Não foi possível apagar”. Lista, Hoje e Tendências reagem sozinhos porque observam os Flows do repositório.
- **Testes:** `ActivityDetailViewModelTest` cobre a exclusão e o sumiço em `openActivity`; `ActivityDetailScreenTest` cobre menu, confirmação e cancelamento implícito. Goldens do detalhe atualizados com o novo menu.

### Evidências

- `./gradlew check koverVerify :app:assembleDebug` — sucesso.
- `./gradlew :app:recordRoborazziDebug :app:verifyRoborazziDebug` — sucesso.
- 628 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 85 `core:data`, 270 `:app`).

### Decisões e observações

- **Soft delete em vez de apagar em cascata:** consistente com `ActivityRepository` e com a importação (arquivo repetido pode restaurar). O export continua incluindo itens com `deletedAt`.
- **Sem “desfazer” na UI:** a confirmação é o único ponto de segurança; para recuperar, é preciso reimportar o arquivo original.
- **Ação no detalhe, não na lista:** evita exclusão acidental e mantém o menu de longo prazo para um gesto de long-press, se necessário.

### Próximo passo

1. Validar no aparelho o menu, o dialog e o retorno à lista.
2. Se a exclusão for frequente na lista, avaliar long-press com a mesma confirmação.

## Sessão 2026-11-03 — Comunicação: menos jargão, referência sob demanda

### Concluído

- **Referências científicas fora do fluxo principal:** o sheet “Por que este treino?” agora mostra `O que usei`, `O que faltou` e `Como decidi` (só títulos legíveis). Fontes e IDs brutos ficaram atrás de `Ver fontes e detalhes técnicos`, colapsado. `ActivityInsights`, `CalibrationScreen` e `TrendsScreen` não exibem mais `R-...`/`EV-...`.
- **Jargão traduzido:** `ACWR` → `Aumento`/`vs. mês`; `LTHR` → `FC no limite`; `VDOT` → `Aptidão`; `RPE` → `esforço percebido`; `Taper` → `semana de prova`; `Deload` → `semana de descarga`; `TT` → `teste de 30 min`; `Qualidade` → `treino forte`; `Pace` → `ritmo`; `Split` → `trecho`; `Hooper` → `Recuperação`; `SWC`/`baseline` → `acima`/`abaixo da média`.
- **Zonas com contexto:** `Z2` virou `Z2 · leve` na pill do treino; o detalhe da atividade mostra `Z1 · Muito leve` … `Z5 · Máximo`; as legendas de 80/20 mantêm `Fácil · Z1–Z2`.
- **Rationales do motor:** textos de prescrição e plano reescritos em linguagem de treinador (calor, carga, taper/deload, sono curto e treino forte).
- **Erros de borda:** falha de importação, séries temporais corrompidas e leitura do Health Connect deixaram de vazar mensagem técnica em inglês; agora dizem o que aconteceu e o que fazer.
- **Fim do texto de demonstração:** o rodapé “Fase 0 · dados de demonstração” saiu da tela Hoje. “Ver tendências” e o card da última corrida agora navegam de verdade (Tendências e detalhe da atividade), em vez de mostrar um toast de fase.
- **Testes:** `TodayPlanTest` cobre a divulgação progressiva (ID ausente antes do toggle, presente depois); `ActivityDetailScreenTest` e `CalibrationScreenTest` garantem ausência de IDs; goldens de Today, Trends, Atividade, Calibração, Check-in e Onboarding atualizados.

### Evidências

- `./gradlew :core:model:test :core:domain:test :core:data:test :app:testDebugUnitTest` — sucesso.
- `./gradlew spotlessCheck` — sucesso.
- `./gradlew :app:recordRoborazziDebug :app:verifyRoborazziDebug` — sucesso.
- 626 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 85 `core:data`, 268 `:app`).

### Decisões e observações

- **Auditoria preservada:** `ruleId`, `evidenceIds` e `confidence` continuam no domínio e no Room; a UI só os mostra sob demanda. Isso mantém `ADR-0004` e `PRODUCT.md` §1 sem entregar bibliografia para quem só quer treinar.
- **Confiança continua visível:** `McConfidenceBadge` permanece no card de prontidão e no plano; o que saiu foi o ID, não o nível de confiança.
- **Fonte única de explicação:** só o sheet de recomendação oferece detalhes técnicos; evita repetir referência em cinco telas.
- **Copy do domínio é copy de usuário:** rationales de `WorkoutRecommender`/`WeeklyPlanGenerator` alimentam Hoje, plano e notificação, então também passaram pela varredura.

### Próximo passo

1. Validar a compreensão com o usuário 0 (`TESTING.md` §7, meta ≥ 80%) e ajustar termos que ainda exijam explicação.
2. Verificar no aparelho o sheet com a divulgação progressiva e o novo detalhe de zonas.

## Sessão 2026-11-03 — Story: mapa vetorial em 1080p

### Concluído

- **Saída do vídeo:** 720×1280 → **1080×1920** (H.264, 24 fps, 8 Mbps), mantendo o layout 9:16 escalável.
- **Mapa vetorial:** troca do raster OSM pelo **OpenFreeMap** (`styles/liberty`, dados OSM) — sem chave, sem limite de visualizações. O `OpenFreeMapStyle` amplia e clareia os labels de lugar/rua/água, para dar para reconhecer o bairro/região em 1080p.
- **Fallback:** se o style do OpenFreeMap não baixar, o renderer usa o style raster OSM inline; o mapa claro mantém o mesmo casing da rota.
- **Contraste:** saturação 85% (antes 60%), sem scrim na animação e 80 no frame final; gradientes de topo/rodapé continuam protegendo o texto. A rota ganhou **casing escuro** e base cinza para o lima ficar legível sobre o mapa claro.
- **Timeout** do mapa: 30 s → 45 s (style + tiles vetoriais + glyphs).
- **Testes:** `OpenFreeMapStyleTest` cobre tamanho/cor dos labels, criação de `paint` e preservação de camadas não simbólicas.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug koverVerify` — sucesso.
- 625 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 85 `core:data`, 267 `:app`).
- Lint sem erros; APK de debug inalterado (~49,7 MB; o mapa é download em runtime).
- Saída do vídeo: ~30 MB para 30 s a 8 Mbps (antes ~15 MB a 4 Mbps).

### Decisões e observações

- **OpenFreeMap em vez de raster:** tiles vetoriais são nítidos em qualquer resolução e os labels podem ser ampliados, o que resolve o “não dá para distinguir a região”. O provedor é gratuito, sem chave e sem limite de requests; os dados continuam sendo OSM.
- **Custo aceito:** 1080p processa ~2,25× mais pixels por frame; o export fica mais lento e o arquivo maior, sem impacto no APK.
- **Fallback raster** é claro e também funciona com o casing; a atribuição `© OpenStreetMap contributors` cobre os dois.
- **Validação pendente no aparelho:** conferir labels reais, tempo de export e nitidez do mapa.

### Próximo passo

1. Instalar este APK e gerar um story real; avaliar o mapa vetorial e o tempo de export.
2. Se ainda faltar detalhe, aumentar o zoom (`MAP_ZOOM_FACTOR`) ou reduzir a área de labels.

## Sessão 2026-11-03 — Ajustes de UX: data, seletores, última corrida e mapa

### Concluído

- **Data de nascimento/prova:** o estado guarda só os 8 dígitos e `DateVisualTransformation` insere as barras apenas na tela (`DateMask` com `OffsetMapping`). Digitar `01111988` produz `01/11/1988`; o cursor acompanha os dígitos e apagar sobre a barra não trava mais.
- **Fuso horário e cidade:** os chips foram substituídos por campos de seleção compactos que abrem um **bottom sheet pesquisável** (busca sem acento), com lista de 56 dp, check na opção atual e “Não informar” para a cidade. O perfil mostra o rótulo amigável em vez do ID IANA.
- **Dados compartilhados:** `TimezoneOption`, `AVAILABLE_TIMEZONES`, `AVAILABLE_CITIES` e `timezoneLabel` foram para `ui/common/LocationOptions.kt`, usados pelo onboarding e pelo perfil (sem dependência entre features).
- **“Última corrida”:** o card só aparece quando existe atividade real. `TodayUiState.recentActivity` virou nullable e o fallback para os dados de demonstração foi removido — perfil novo não mostra mais corrida inventada.
- **Mapa do story:** enquadramento 20% mais próximo (`MAP_ZOOM_FACTOR = 1.2`), saturação de 60% e scrim leve (alpha 50 na animação, 90 no final), com gradientes no topo/rodapé para preservar a leitura do cabeçalho. A rota é ampliada pelo mesmo fator, mantendo o alinhamento com as ruas.
- **Testes:** digitação da data, seleção de fuso pela busca, ausência de última corrida, mapeamento do cursor e atualização dos goldens de onboarding/perfil/story com mapa.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug koverVerify` — sucesso.
- 622 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 85 `core:data`, 264 `:app`).
- Cobertura `core:domain` inalterada.

### Decisões e observações

- **Barras fora do valor:** manter a máscara no estado era a causa do cursor pulando e do backspace preso; o campo agora edita dígitos e a transformação só desenha.
- **Lista em vez de chips:** 15 fusos e 19 cidades em `FlowRow` poluíam a rotina; o sheet reduz a tela a dois campos e ainda permite buscar.
- **“Não informar”:** a cidade é opcional; antes não havia como limpar uma cidade escolhida.
- **Mapa menos apagado:** o cabeçalho ganhou um gradiente próprio em vez de escurecer o mapa inteiro; o centro do mapa e a rota ficam visíveis.
- **Dados de demonstração** continuam existindo só para previews/testes, nunca para o estado real.

### Próximo passo

1. Reinstalar o APK no aparelho e validar a digitação da data, os seletores e o story com o novo enquadramento.
2. Validação E2E com 4 semanas de uso real (P1-12).

## Sessão 2026-11-03 — P3-05 (entrega 2): mapa real no story

### Concluído

- **`MapLibre` 12.3.1 + OSM raster** (estilo inline, sem chave de API): `MapLibreBackgroundRenderer` gera um snapshot 720×1280 via `MapSnapshotter`; a linha 13.x foi descartada porque exige Vulkan (`uses-feature` obrigatório).
- **`StoryMapCameraCalculator`** (puro) alinha o `BoundingBox` ao mesmo quadrado usado pela rota, inclusive o offset vertical do cabeçalho. 5 testes cobrem centro, encaixe, zoom e geometria de preview.
- **Fluxo:** `createStory` baixa o mapa uma vez, mostra `Baixando o mapa do OpenStreetMap…` e guarda a `Bitmap` no estado `Preview`; o export reaproveita a imagem. Sem rede ou após 30 s, o story mostra erro explícito e não gera vídeo.
- **Renderer:** mapa full-bleed dessaturado a 60%, com scrim leve (alpha 50 na animação, 90 no final) e gradientes no topo/rodapé; zoom de 1,2× sobre o quadrado da rota para o mapa não parecer distante; rota base clara e atribuição `© OpenStreetMap contributors` em todo frame com mapa.
- **Manifest:** `INTERNET`/`ACCESS_NETWORK_STATE`; permissões de localização herdadas do MapLibre removidas com `tools:node="remove"`.
- **APK:** `abiFilters` em `arm64-v8a`/`x86_64`; o debug passou de ~24 MB para ~49 MB (~13 MB por ABI).
- **UI:** prévia agora mostra o mapa real; o texto do card explica que tiles do OSM são baixados e que coordenadas exatas não saem do aparelho.
- **Ícone do launcher:** o asset `design/icon/icon_mc.jpg` virou foreground adaptativo (PNGs por densidade sobre o fundo `#08090B`), substituindo o vetor “M” provisório; o `monochrome` usa a mesma silhueta.
- **Testes:** 5 da câmera, 2 novos do ViewModel (mapa no preview e falha de rede) e 2 goldens sintéticos com grade de ruas (`story-map-dark.png`, `story-final-map-dark.png`), sem dados reais.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug koverVerify` — sucesso.
- 618 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 85 `core:data`, 260 `:app`).
- Cobertura `core:domain` inalterada (98,37% de linhas).
- APK debug: ~49 MB com duas ABIs (antes ~24 MB).

### Decisões e observações

- **Versão:** `12.3.1` é a última linha OpenGL; `13.x` adiciona Vulkan obrigatório e reduziria a compatibilidade de aparelhos.
- **Tamanho acima do previsto:** o ADR estimava 3–5 MB; a biblioteca adiciona ~13 MB por ABI. Os filtros de ABI limitam o impacto, e 32 bits fica fora do MVP.
- **Mapa na prévia, não no export:** evita baixar tiles duas vezes e permite ver o enquadramento antes de gerar o vídeo.
- **Sem fallback offline silencioso:** o `ADR-0012` prometia vídeo 100% offline; o `ADR-0015` substitui isso por rede obrigatória, com erro claro. Timeout de 30 s evita travar a tela.
- **Atribuição OSM** é requisito de licença, não decoração; permanece visível mesmo com a logo no rodapé.
- **Pendente de validação real:** geração do snapshot, zoom/qualidade do OSM, alinhamento da rota, tempo de export e APK de release. O ponto de partida em emoji (§2.5) também segue pendente.

### Próximo passo

1. Validar o story com mapa em aparelho real (rede, enquadramento, export e tamanho do APK).
2. Validação E2E com 4 semanas de uso real (P1-12).

## Sessão 2026-11-03 — P3-05 (entrega 1): frame final de 3 s e bounding box

### Concluído

- **`StorySegmentType.FINAL`** encerra o vídeo com 3 s reservados **dentro** da duração alvo: com 30 s, a rota e os cards ocupam os 27 s iniciais. Alvos menores que 3 s geram só o encerramento.
- O encerramento também aparece em treinos sem km completo (sem cards), para o vídeo sempre terminar com o resumo.
- **`StoryFrameRenderer.drawFinal`** desenha o painel escuro com `TREINO CONCLUÍDO`, ritmo médio, FC média e calorias. Distância e tempo continuam no cabeçalho (sem salto de layout na transição) e a logo `MeuCoach` permanece no rodapé.
- **`StoryPlan`** ganhou `averagePace`, `averageHeartRate` e `boundingBox`. Pace e FC preferem os campos canônicos de `ImportedActivity`; quando ausentes, derivam de `durationSec / distância` e da média dos samples. Sem dado, o frame mostra `—`.
- **`BoundingBox`** calculado com todos os pontos GPS (não só a rota amostrada) para o mapa da entrega 2 não cortar extremos do traçado.
- Novo golden `story-final-dark.png` e 6 testes novos do planner (frame final, duração mínima, valores canônicos, ausência de FC e bounding box).

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug koverVerify` — sucesso.
- 609 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 85 `core:data`, 251 `:app`).
- Cobertura `core:domain` inalterada (98,37% de linhas).
- Lint sem erros.

### Decisões e observações

- **Sem dependência nova nesta entrega:** só `Canvas`. `MapLibre` e a `Bitmap` estática do mapa ficam para a entrega 2, como combinado.
- **`FINAL` sempre presente:** o §2.6 do ADR condicionava o encerramento a `splits` não vazio; o vídeo com menos de 1 km também merece fechamento. Divergência registrada na nota de implementação do ADR.
- **Cabeçalho preservado no frame final:** evita que a transição para o resumo pareça um corte de tela; o painel cobre o restante dos dados.
- **Campos canônicos primeiro:** a FC média do arquivo é mais confiável que a média dos samples; a derivação por GPS cobre fontes que não trazem o resumo.
- O ponto de partida em emoji e o fundo escurecido sobre o mapa continuam pendentes na entrega 2.

### Próximo passo

1. `P3-05` entrega 2: `MapLibre` + `Bitmap` estática do mapa a partir do `BoundingBox` + rota animada por cima.
2. Validação E2E com 4 semanas de uso real (P1-12).

## Sessão 2026-11-03 — Hoje: carga honesta quando não há dados

### Concluído

- `TodayUiState.ctl/atl/tsb` e `weeklyLoadKm` agora são **nulos** quando não existe `LoadSnapshot` (antes caíam em 24/31/−7 e 17,9 km de demonstração).
- O card **Carga da semana** mostra "Sem carga ainda" + atalho para Tendências, sem barras, km ou métricas inventadas.
- Barras semanais só aparecem quando há km real em algum dia; a linha de CTL/ATL/TSB só quando há carga calculada.
- `todayState` deixou de reutilizar `days`/`weeklyLoadKm` do estado de demonstração.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug koverVerify` — sucesso.
- 602 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 85 `core:data`, 244 `:app`).
- Golden da tela Hoje passou a usar um `LoadSnapshot` fixo, exercitando o card completo.

### Decisões e observações

- **Ausência é `null`** (`AGENTS.md` §3.7): sem carga não existe fitness, fadiga ou balanço; mostrar zero também seria mentira.
- O estado de demonstração continua existindo para previews e testes, mas não vaza mais para o estado real.
- O atalho "Ver tendências" permanece no card vazio para o usuário entender onde o dado vai aparecer.

### Próximo passo

1. `P3-05`: mapa real (OSM + MapLibre) e frame final de 3 s (ADR 0015).
2. Validação E2E com 4 semanas de uso real (P1-12).

## Sessão 2026-11-03 — P1-11: notificação de importação concluída

### Concluído

- **`ImportNotifier`** posta o resultado do worker em um canal próprio (`meucoach-imports`, importância baixa, sem som/badge).
- **Conteúdo por resultado** em `ImportNotification` (puro): sucesso, treino restaurado, duplicado e falha, com nome do arquivo, substituição, avisos e motivo do erro.
- **Deep link:** sucesso/duplicado abrem o detalhe do treino (`meucoach://activity/<id>`); falha abre a lista (`meucoach://activities`). `NotificationNavigation` reconhece os dois.
- **Worker:** `ImportWorker` notifica depois do processamento; retries de I/O continuam sem notificar.
- **Um id por vez:** importações em lote mantêm o shade limpo e o último resultado vence.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug koverVerify` — sucesso.
- 600 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 85 `core:data`, 242 `:app`).
- Novos testes: `ImportNotificationTest`, `ImportNotifierTest` e casos de rota em `NotificationNavigationTest`.

### Decisões e observações

- **Canal separado dos lembretes:** o usuário pode silenciar importação sem perder o lembrete de treino.
- **Importância baixa:** importar é uma ação que o usuário pediu; não deve interromper nem tocar.
- **Permissão:** já era pedida no primeiro launch (`MainActivity`); sem ela, o notifier simplesmente não posta.
- **Falha abre a lista**, porque ainda não existe uma tela de detalhe do job com o motivo completo.

### Próximo passo

1. `P3-05`: mapa real (OSM + MapLibre) e frame final de 3 s (ADR 0015).
2. Revisar o card de carga da tela Hoje, que ainda usa números de demonstração quando não há carga.
3. Validação E2E com 4 semanas de uso real (P1-12).

## Sessão 2026-11-03 — T-06: exportar e apagar todos os dados

### Concluído

- **Tela Dados** (`Perfil → Exportar ou apagar dados`):
  - Exporta um JSON com perfil, corridas, check-ins, métricas diárias, planos e importações.
  - Usa o seletor de documentos do Android (`CreateDocument`), sem permissão de armazenamento.
  - Apaga perfil, corridas, check-ins, métricas e planos em uma única transação, com diálogo de confirmação.
  - Mostra contagem do que foi removido e deixa claro que Health Connect e arquivos originais não são alterados.
- **`UserDataRepository`** (`core:data`) centraliza export/delete de todas as tabelas; `ActivityRepository` voltou a cuidar só de atividades.
- **DAO:** `getAll` de check-ins, `getAllPlans`/`getAllSessions`/`deleteAllPlans`/`deleteAllSessions` de planos.
- **Design system:** `McDangerButton` (borda e texto `danger`, só para ação destrutiva).
- **Testes:**
  - `UserDataRepositoryTest` cobre export de todas as tabelas e delete completo.
  - `DataManagementViewModelTest` cobre escrita do arquivo, falha de escrita e resumo do delete.
  - `DataManagementScreenTest` cobre confirmação, cancelamento e estado ocupado.
  - Goldens novos: `data-management-dark.png` e `data-management-light.png`.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug koverVerify` — sucesso.
- 591 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 85 `core:data`, 233 `:app`).
- Cobertura `core:domain`: 98,37% de linhas e 83,55% de branches (inalterada).

### Decisões e observações

- **JSON, sem ZIP:** os arquivos brutos são apagados depois da importação (`StagedImportProcessor`), então não há o que empacotar; as amostras continuam representadas pela contagem.
- **Exporta também itens com soft delete** (`getAllIncludingDeleted`), para o backup refletir o histórico real.
- **Delete é transacional:** se uma tabela falhar, nada é apagado.
- **Golden da tela Hoje** dependia da hora do dia (saudação "Bom dia"/"Boa tarde") e quebrava a cada regravação; o teste agora fixa `now = 08:00`.
- Apagar o perfil devolve o app ao onboarding, como esperado.

### Próximo passo

1. `P3-05`: mapa real (OSM + MapLibre) e frame final de 3 s (ADR 0015).
2. `P1-11`: notificação de importação concluída.
3. Revisar o card de carga da tela Hoje, que ainda usa números de demonstração quando não há carga.

## Sessão 2026-11-02 — P1-13: linguagem simples, logo no story e carga honesta

### Concluído

- **Linguagem (Hoje e Tendências):**
  - `CTL`/`ATL`/`TSB` viraram `Acumulada` (42 dias), `Recente` (7 dias) e `Balanço` (recuperação), com o mesmo rótulo nas duas telas.
  - `PMC` virou "Evolução da carga · 42 dias"; a legenda do gráfico usa "Acumulada"/"Recente".
  - `ACWR` aparece como "Proporção" com hint `ACWR` e o texto explica que é sinal de atenção, nunca meta.
  - `Monotonia` virou "Variedade"; recordes viraram "Seus melhores trechos"; consistência virou "Hábito · Dias ativos".
- **Story (P3-05):**
  - `StoryBranding` centraliza a marca em `core:designsystem` (`drawable-nodpi/logo_mc.png`).
  - O rodapé desenha a logo centralizada, com proporção preservada (3,8:1), na prévia e no vídeo.
  - Sem logo, o rodapé de texto "Gerado no aparelho · MeuCoach" continua (ADR 0015 §2.8).
  - Removidos os `println` de depuração e o `getIdentifier` reflexivo.
- **Bug corrigido:** o pill "ACWR 1,1" da tela Hoje era **hardcoded**. Agora vem de `LoadSnapshot.acwr` e desaparece quando não há histórico.
- **Onboarding:**
  - Máscara `dd/mm/aaaa` nos campos de data (nascimento e prova).
  - Data da prova passou a ser opcional (sem data não há taper; o plano continua conservador).
  - Fuso e cidade por chips, com rótulos legíveis ("Recife", "Brasília · Sudeste") mantendo o ID IANA como valor.
- **Docs:** `COMMUNICATION.md`, `GLOSSARY.md`, seções 15–17 do `DESIGN_SYSTEM.md` (tabela Do/Don't restaurada), ADR 0015 registrado em `DECISIONS.md`.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug koverVerify` — sucesso.
- 580 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 84 `core:data`, 223 `:app`).
- Cobertura `core:domain`: 98,37% de linhas (2.416/2.456), 83,55% de branches (1.895/2.268).
- Dois goldens novos: `story-frame-logo-dark.png` e `onboarding-routine-dark.png`.
- Nove goldens regravados pelas mudanças de texto.

### Decisões e observações

- Rótulo curto + `hint` substituiu descrições longas: em `McStat`, texto longo quebrava no meio da palavra ("RECUPERAÇÃ/O") e desalinhava os valores.
- Dado ausente continua `null`: sem histórico de carga não existe pill de proporção, e não há número de reserva.
- A logo fica em `drawable-nodpi` e em uma única cópia recortada; isso evita a escala automática de densidade e 40 KB duplicados no APK.
- `summarizes plan completion` falhava **só às segundas**: duas sessões na mesma data colidem na chave `(weekStart, date)`. O teste passou a ancorar na semana anterior.
- Fuso e cidade seguem em lista brasileira fixa (MVP). Usuário fora do Brasil não conclui o onboarding; registrado como T-09 no backlog.
- O card de carga da tela Hoje ainda cai nos valores de demonstração quando não há carga (`ctl`/`atl`/`tsb`); revisar junto com o T-06.

### Próximo passo

1. Exportar e apagar todos os dados na UI (T-06, critério de saída do MVP).
2. `P3-05`: mapa real (OSM + MapLibre) e frame final de 3 s (ADR 0015).
3. `P1-11`: notificação de importação concluída.

## Sessão 2026-11-02 — P3-05: evolução do story com mapa real (`ADR-0015`)

### Concluído

- `ADR-0015` criado e aceito (`docs/adr/0015-story-video-map.md`): mapa real (`OSM` + `MapLibre`) como background estático, frame final (`FINAL`, 3 s) e branding `MeuCoach`.
- `docs/DECISIONS.md` atualizado (`ADR-0012` marcado como `Substituído parcialmente`).

### Decisões e observações

- **Fonte do mapa:** `OpenStreetMap` (`tile.openstreetmap.org`) — zero custo e usado pelo mercado (`Komoot`, `AllTrails`, `Strava`). O `bounding box` é calculado localmente; só tiles da região aproximada são baixados.
- **Biblioteca:** `org.maplibre.gl:android-sdk` (`BSD-2-Clause`, `~3–5 MB` no APK), justificada pela regra 8 (`AGENTS.md`). **Ainda não foi adicionada**: a evolução não está implementada.
- **Renderização:** `Bitmap` estática do mapa gerada uma vez, antes da exportação, usada como background em todos os frames; a rota continua animada por cima (`drawPath` + `PathMeasure`), preservando o desempenho já validado.
- **Frame final:** novo `StorySegmentType.FINAL` com `distância`, `tempo`, `pace médio`, `FC média`, `kcal` e `MeuCoach`.
- **Privacidade:** a exportação passa a exigir rede para os tiles `OSM`, mas não envia coordenadas exatas (aceito pelo usuário 0, `resposta 2`).
- **Validação:** o protótipo (`P3-05`) está validado no aparelho (`resposta 8`); a evolução do `ADR-0015` ainda precisa ser implementada e validada.

### Próximos passos

1. `BoundingBox` no `StoryPlan` e no `StoryPlanCalculator`.
2. `StoryMapRenderer` para gerar a `Bitmap` estática via `MapLibre`.
3. `StoryFrameRenderer`/`StoryVideoExporter` recebendo `mapBackground` e o segmento `FINAL`.
4. Dependência `org.maplibre.gl:android-sdk` em `gradle/libs.versions.toml` e `:app`.
5. Validar no aparelho real (mapa preciso, desempenho, frame final, branding).

## Sessão 2026-10-31 — P3-05: prévia do story antes do export

### Concluído

- `StoryExportUiState.Preview(plan)` separa preparação de exportação.
- `ActivityDetailViewModel`:
  - `createStory()` calcula o plano e mostra a prévia.
  - `exportStory(palette)` inicia o MediaCodec somente após confirmação.
  - `cancelStory()` volta ao estado inicial.
- UI:
  - Card mostra um frame 9:16 da prévia, com “Gerar vídeo” e “Cancelar”.
  - O frame é renderizado com as cores/fonte do app, no ponto do primeiro card.
- Testes:
  - ViewModel: atividade com GPS prepara prévia e cancelamento volta a Idle.
  - UI: prévia visível e “Gerar vídeo” aciona o callback.
- Screenshot do frame segue válido.

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 570 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 84 `core:data`, 213 `:app`).
- Cobertura `core:domain`: 98,37% linhas / 83,55% branches.

### Decisões e observações

- O usuário vê um frame representativo antes de esperar a codificação.
- A prévia usa 360×640 para ser leve; o vídeo final continua 720×1280.
- O export ainda exige validação em aparelho real; o preview não depende do MediaCodec.

### Próximo passo

1. Testar o protótipo em aparelho real (tempo, tamanho, qualidade).
2. Avaliar 1080×1920.
3. Seguir para `P1-11`/`P1-12`.

## Sessão 2026-10-31 — P3-05: protótipo de story de treino

### Concluído

- `StoryPlanCalculator` (app):
  - Projeta a rota com `routeData` e calcula distância acumulada por Haversine.
  - Deriva splits por km com pace, FC média e kcal proporcional.
  - Monta timeline de 30 s: movimento proporcional + pausa de 2 s por card, no máximo 8 cards.
- `StoryFrameRenderer`:
  - Frame 720×1280 com cabeçalho, rota base, trecho percorrido, marcador e card do km.
  - Usa as cores do design system via `McColors.toStoryPalette()`.
- `StoryVideoExporter`:
  - MediaCodec H.264 (`COLOR_FormatYUV420Flexible`) + MediaMuxer, 24 fps.
  - Converte ARGB para YUV420 por frame, sem EGL nem dependência nova.
  - Android 10+ salva em `Movies/MeuCoach` via MediaStore; anteriores compartilham via FileProvider.
- UI:
  - Card “Story do treino” no detalhe, só quando existem amostras com GPS.
  - Estados ocioso/gerando/concluído/erro, com compartilhar e tentar novamente.
  - Provider de arquivos e intent `ACTION_SEND` com `video/mp4`.
- Testes:
  - Planner: splits, timeline, caso sem GPS e caso sem km completo.
  - ViewModel: erro claro sem rota.
  - UI: card e compartilhamento.
  - Screenshot do frame do story em dark.

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 568 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 84 `core:data`, 211 `:app`).
- Cobertura `core:domain`: 98,37% linhas / 83,55% branches.
- `story-frame-dark.png` gerado e verificado no repositório.

### Decisões e observações

- É um **protótipo**: a codificação compila e a lógica está testada, mas a qualidade/desempenho do MediaCodec precisa ser validada em aparelho real.
- Sem dependência nova; se o encoder não expõe YUV flexível, a UI mostra erro em vez de quebrar.
- A rota usa apenas amostras sanitizadas; o vídeo é gerado e compartilhado localmente.
- Próximo incremento: preview antes de exportar e, se necessário, 1080×1920.

### Próximo passo

1. Validar o protótipo em aparelho real e ajustar bitrate/tamanho.
2. Adicionar preview do story antes do export.
3. Seguir para `P1-11`/`P1-12`.

## Sessão 2026-10-31 — P1-09: sync incremental do Health Connect

### Concluído

- `HealthSyncService` compartilhado:
  - Primeira execução lê 30 dias; depois parte do último sucesso menos 1 dia.
  - Sucesso salva a data; falta de permissão, erro e indisponibilidade não avançam.
- `HealthSyncStore` em `SharedPreferences` guarda apenas a última data de sync.
- `HealthConnectViewModel` passou a usar o serviço, com mensagem de importação
  inicial vs. atualização incremental.
- `HealthSyncWorker` (`@HiltWorker`) roda diariamente via WorkManager, com
  atraso inicial de 30 min, backoff exponencial e tag própria.
- `MeuCoachApplication` agenda o worker de forma best-effort.
- Testes:
  - Serviço: janela inicial, incremental, permissões, erro e indisponibilidade.
  - ViewModel: sync manual via serviço.
  - Scheduler: work único, tag e estado enqueued.

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 562 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 84 `core:data`, 205 `:app`).
- Cobertura `core:domain`: 98,37% linhas / 83,55% branches.
- Screenshots inalterados (mudança é de background/sync).

### Decisões e observações

- A data de sync é metadado local, não dado de saúde; fica em SharedPreferences.
- Ler 1 dia antes do último sucesso captura registros atrasados do wearable.
- Sem permissão ou Health Connect indisponível, o worker não insiste; o ciclo
  diário e o botão manual continuam disponíveis.
- Dias com CSV e Health Connect ainda podem ser sobrescritos pelo sync; mesclar
  por fonte fica para uma evolução futura (ADR 0014).

### Próximo passo

1. Revisar o planejamento do P3-05 com o usuário 0.
2. `P1-11` (notificações) ou `P1-12` (E2E) conforme prioridade.
3. Mescla por fonte para dias com CSV + Health Connect, se necessário.

## Sessão 2026-10-31 — P1-10: explicabilidade do treino

### Concluído

- Domínio:
  - `ExplanationCatalog` com rótulos curtos para as regras e evidências citadas pelo motor.
  - O ID bruto é preservado; IDs não catalogados caem no fallback auditável.
- App:
  - `TodayExplanationUi` com rationale, confiança, regras, evidências, dados usados e ausentes.
  - `buildExplanation` deriva os dados usados/ausentes da prontidão, carga, calibração, calor e esteira.
  - Bottom sheet “Por que este treino?” aberto pela prontidão e pelo card do treino.
  - Botão “Ver explicação” no card do próximo treino; texto determinístico, sem LLM.
- Testes:
  - Catálogo: regras/evidências usadas pelo recomendador e fallback.
  - ViewModel: regras, evidências, confiança e lacunas de dados.
  - UI: abertura do sheet, dados usados, regras e ID auditável.
- Screenshots de Hoje regravados (novo botão “Ver explicação”).

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 556 testes, 0 falhas (27 `core:model`, 246 `core:domain`, 79 `core:data`, 204 `:app`).
- Cobertura `core:domain`: 98,37% linhas / 83,55% branches.
- `today-dark.png` e `today-light.png` atualizados e verificados.

### Decisões e observações

- O sheet mostra o ID bruto junto do rótulo; a explicação continua auditável mesmo se o catálogo evoluir.
- Dados ausentes são listados, não preenchidos com zero; isso mantém a confiança honesta.
- O mesmo sheet serve prontidão e treino porque a recomendação depende dos dois.
- Nenhum texto é gerado por LLM; o rationale é o mesmo do motor determinístico.

### Próximo passo

1. `P1-09`: sync periódico/incremental do Health Connect via WorkManager.
2. Revisar o planejamento do P3-05 com o usuário 0.
3. `P1-11`/`P1-12` conforme prioridade.

## Sessão 2026-10-31 — P1-08: histórico de check-ins

### Concluído

- ViewModel:
  - `CheckInUiState.history` com os últimos 7 check-ins, ordenados do mais recente.
  - `observeAll()` mantém o histórico atualizado após salvar ou editar.
  - O formulário de hoje continua carregado separadamente, sem duplicar a entrada.
- UI:
  - Seção “Últimos check-ins” abaixo do formulário.
  - Cada linha mostra data, as quatro notas, Hooper `/20` e pills de doença/lesão ou calor.
  - Texto explica que Hooper menor é melhor e alimenta a prontidão do dia.
  - A seção só aparece quando há histórico, preservando o estado vazio/screenshot.
- Testes:
  - ViewModel: ordem do histórico e atualização após salvar.
  - UI: histórico, Hooper, sinais de doença e calor.

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 551 testes, 0 falhas (27 `core:model`, 243 `core:domain`, 79 `core:data`, 202 `:app`).
- Cobertura `core:domain`: 98,33% linhas / 83,53% branches.
- Screenshot de check-in inalterado (histórico vazio no golden).

### Decisões e observações

- Histórico é read-only: editar continua sendo o formulário de hoje, para não reescrever dias passados.
- O check-in de hoje aparece no histórico assim que é salvo; ao editar, a mesma linha é atualizada.
- O histórico não calcula prontidão retroativa; isso continua em Tendências/Hoje com os dados disponíveis.
- Sem streak ou julgamento: é um registro, não uma cobrança.

### Próximo passo

1. Revisar o planejamento do P3-05 com o usuário 0.
2. Avaliar `P1-09` (Health Connect) e `P1-10` (explicabilidade).
3. Expandir o histórico para uma tela dedicada se o volume crescer.

## Sessão 2026-10-31 — P1-06: iniciar e trocar treino

### Concluído

- Domínio (`SessionSwapper`):
  - Troca o conteúdo de duas sessões planejadas da mesma semana.
  - Só aceita datas de hoje em diante; recusa concluídas, puladas, passadas e descanso.
  - Revalida a semana: máx. 2 qualidades, sem qualidades consecutivas e qualidade longe do longão.
  - Recalcula `weeklyMinutes`, `longRunMinutes` e `qualityCount`.
- Dados:
  - `TrainingPlanDao.updateSessionContent` e `TrainingPlanRepository.updateSessions`.
  - Atualiza somente conteúdo, preservando `status`, `skipReason` e `completedAt`.
- UI:
  - “Iniciar” abre a sessão guiada com alvos, rationale, cronômetro e “Concluir treino”.
  - “Trocar” lista os dias candidatos; trocas inválidas aparecem desabilitadas com o motivo.
  - A ação de concluir a sessão guiada marca a sessão do dia como feita.
  - `TodayScreen` recebe `today` injetável para testes determinísticos.
- Testes:
  - Domínio: troca válida, datas passadas, status, descanso, qualidade perto do longão e qualidades consecutivas.
  - Dados: atualização de conteúdo sem perder status.
  - App: sessão guiada conclui o dia; troca chama o callback com as datas corretas; ViewModel persiste a troca.

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 548 testes, 0 falhas (27 `core:model`, 243 `core:domain`, 79 `core:data`, 199 `:app`).
- Cobertura `core:domain`: 98,33% linhas / 83,53% branches.
- Screenshots de Hoje inalterados (fluxo em diálogo, sem mudança de layout).

### Decisões e observações

- A troca preserva o histórico: data e status ficam no dia, só o conteúdo muda (ADR 0013).
- A sessão guiada é local e sem GPS; concluir não inventa distância, pace ou carga.
- Se não há sessão planejada hoje, a sessão guiada informa e não marca conclusão.
- A validação no domínio é a fonte de verdade; a UI pré-valida para explicar recusas.

### Próximo passo

1. Revisar o planejamento do P3-05 com o usuário 0.
2. Expandir o histórico de conclusão para uma tela própria.
3. Próximos itens do `P1-08`/`P1-09` conforme prioridade.

## Sessão 2026-10-31 — P1-07: heatmap de consistência

### Concluído

- Domínio:
  - `ConsistencyDay` (data, km e corridas) e `ActivityTrends.heatmap`.
  - Heatmap alinhado à segunda-feira e terminando hoje, com uma coluna por semana.
  - Usa a mesma janela do filtro: 6/12/26 semanas (42/84/182 dias).
- App:
  - Mapa de consistência dentro do card de Consistência.
  - Intensidade da célula proporcional ao volume do dia; dia sem corrida fica no fundo neutro.
  - Legenda “Menos/Mais” e contagem de dias ativos.
  - Descrição de acessibilidade com janela e dias ativos.
  - Filtro de período passou a alinhar consistência e heatmap (42/84/182 dias).
- Testes:
  - Domínio: alinhamento semanal, fim em hoje, soma de km por dia e dias vazios.
  - ViewModel: heatmap não vazio e janela de 42 dias no período padrão.
  - UI: mapa, legenda, contagem e descrição de acessibilidade.

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 539 testes, 0 falhas (27 `core:model`, 238 `core:domain`, 78 `core:data`, 196 `:app`).
- Cobertura `core:domain`: 98,37% linhas / 83,60% branches.
- Screenshots existentes inalterados (golden de Tendências não inclui atividades).

### Decisões e observações

- O heatmap é descritivo: mostra hábito, não pontua, não pune e não cria streak.
- A janela de consistência padrão passou de 28 para 42 dias para casar com o filtro de 6 semanas.
- Células usam volume relativo ao maior dia da janela; dias sem corrida permanecem neutros.
- O heatmap não altera carga, prontidão ou prescrição.

### Próximo passo

1. Iniciar/trocar treino a partir do plano.
2. Revisar o planejamento do P3-05 com o usuário 0.
3. Ampliar o histórico de conclusão para uma tela própria, se necessário.

## Sessão 2026-10-31 — P1-07: eficiência pace@FC e filtros de período

### Concluído

- Domínio:
  - `PaceHeartRatePoint.efficiencyMetersPerBeat` calcula metros por batimento (velocidade média ÷ FC).
  - `ActivityTrendsCalculator` aceita janelas de consistência de 7 a 365 dias.
- App:
  - Filtro de período das atividades: **6, 12 ou 26 semanas** (`TrendsPeriod`).
  - O filtro recalcula volume, consistência e pace@FC; carga e 80/20 mantêm janelas próprias, explicadas na UI.
  - Gráfico de eficiência no card “Pace @ FC”, com média em m/batimento e eixo temporal implícito.
  - Lista das últimas corridas preservada abaixo do gráfico.
  - `TrendsViewModel.selectPeriod` cancela a carga anterior e recarrega de forma determinística.
- Testes:
  - Domínio: cálculo de eficiência, janela de 6 meses e limites de validação.
  - ViewModel: troca de período recarrega 26 semanas e consistência de 182 dias.
  - UI: chips de período, gráfico e textos de eficiência; ajustes de rolagem nos testes existentes.

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 537 testes, 0 falhas (27 `core:model`, 237 `core:domain`, 78 `core:data`, 195 `:app`).
- Cobertura `core:domain`: 98,36% linhas / 83,57% branches.
- Screenshots existentes inalterados (golden de Tendências não inclui atividades).

### Decisões e observações

- Eficiência é um **proxy descritivo** (m/batimento), não diagnóstico de economia; calor e fadiga confundem a leitura.
- O filtro é escopado às atividades; PMC (42 dias) e 80/20 (28 dias) continuam com janelas próprias e rotuladas.
- Recordes continuam considerando todo o histórico, independentemente do filtro.
- Períodos longos (26 semanas) exigem mais dados, mas não mudam nenhuma regra de prescrição.

### Próximo passo

1. Heatmap de consistência.
2. Iniciar/trocar treino a partir do plano.
3. Revisar o planejamento do P3-05 (story de treino) com o usuário 0.

## Sessão 2026-10-31 — P1-06: conclusão do plano em Tendências

### Concluído

- Domínio (`PlanCompletionCalculator`):
  - Janela de 8 semanas (segunda-domingo), com `planned`, `done`, `skipped` por semana.
  - Conta apenas sessões até hoje; sessões futuras não reduzem a semana atual.
  - Ignora descanso; semana sem plano fica com razão `null`, não 0%.
- Dados:
  - `TrainingPlanRepository.getWeeks(weekStarts)` carrega as semanas existentes em lote.
- App:
  - `TrendsViewModel` injeta o repositório de planos e expõe `planCompletion`.
  - Card “Adesão ao plano” em Tendências, com barras por semana, total concluído e puladas.
  - Texto explica que semanas sem plano ficam vazias e a semana atual conta só até hoje.
  - Sem streak, chama ou vermelho de culpa.
- Testes:
  - Domínio: janela, sessões futuras, descanso, semanas sem plano, totais e validação.
  - Dados: carregamento de múltiplas semanas e lacunas.
  - ViewModel e UI: conclusão a partir do banco e card renderizado.

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 533 testes, 0 falhas (27 `core:model`, 235 `core:domain`, 78 `core:data`, 193 `:app`).
- Cobertura `core:domain`: 98,36% linhas / 83,53% branches.
- Screenshots de Tendências inalterados (o golden não inclui plano).

### Decisões e observações

- A adesão é descritiva e serve para transparência da progressão (`R-PLAN-02`), não para punir.
- Sessões passadas ainda `PLANNED` contam como não concluídas; é o que a regra de progressão já faz.
- Sem plano na semana, a razão é `null`; a barra fica vazia em vez de sugerir 0% de adesão.

### Próximo passo

1. Gráfico de eficiência pace@FC e filtros de período.
2. Heatmap de consistência.
3. Iniciar/trocar treino a partir do plano.

## Sessão 2026-10-31 — P1-07: recordes pessoais em Tendências

### Concluído

- Domínio (`ActivityTrendsCalculator`):
  - `PersonalRecords` com maior distância, melhor pace e maior tempo.
  - Considera apenas corridas/esteira; caminhada e outros esportes ficam fora.
  - Melhor pace exige ≥ 3 km para não transformar strides ou imports parciais em recorde.
  - Usa `averagePace` e, quando ausente, `calculatedPace`; datas no fuso do perfil.
  - Recordes usam todo o histórico importado, não só a janela de consistência.
- UI (`TrendsScreen`):
  - Seção “Recordes” depois de Consistência, com rótulo, valor e data/distância.
  - Texto explícito: recorde descritivo, não prescrição, e regra dos 3 km.
  - Sem chama, streak ou gamificação.
- Testes:
  - Domínio: maior distância, melhor pace, maior tempo, exclusão de caminhada e esforço < 3 km, histórico vazio.
  - UI: card visível com valores formatados em pt-BR.

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 526 testes, 0 falhas (27 `core:model`, 231 `core:domain`, 77 `core:data`, 191 `:app`).
- Cobertura `core:domain`: 98,38% linhas / 83,33% branches.
- Screenshots de Tendências inalterados (o golden não inclui atividades).

### Decisões e observações

- Recordes são descritivos: não geram recomendação, meta ou comparação com outros usuários.
- O limite de 3 km evita que um stride ou uma atividade truncada vire “melhor pace”.
- Não há recorde de 5k/10k ainda: isso exigirá melhores esforços a partir dos samples, não da média da atividade.

### Próximo passo

1. Gráfico de eficiência pace@FC e filtros de período.
2. Heatmap de consistência.
3. Histórico de conclusão de treinos (`P1-06`).

## Sessão 2026-10-31 — P1-05: deload a cada 4ª semana

### Concluído

- Domínio (`WeeklyPlanGenerator`):
  - `WeeklyPlanInput.weekNumberInBlock` (1-based) define a posição no bloco.
  - A 4ª semana consecutiva aplica `DELOAD_FACTOR = 0.75` (−25%) em todas as sessões.
  - O tipo/intensidade é preservado: qualidade continua qualidade, com duração menor.
  - Taper tem precedência e o deload não acumula com ele.
  - Rationale cita a semana do bloco; regra `R-PLAN-04` e evidência `EV-ISSURIN-2010`.
- Dados:
  - `TrainingPlanDao.getPlanWeeksBefore` e `TrainingPlanRepository.consecutiveWeeksBefore`.
  - O bloco é ancorado em semanas consecutivas persistidas; lacuna reinicia a contagem.
  - Sem mudança de schema (continua v9); nenhuma migração nova.
- App:
  - `TodayViewModel` carrega a anterior + a posição no bloco e só gera o plano quando o histórico está pronto, evitando persistir uma semana com posição errada.
- Testes:
  - Domínio: deload na 4ª semana, volume −25%, qualidade preservada e precedência do taper.
  - Dados: contagem de semanas consecutivas com lacuna.
  - App: plano real de deload após 3 semanas persistidas.

### Evidências

- `./gradlew check :app:verifyRoborazziDebug` — sucesso.
- 524 testes, 0 falhas (27 `core:model`, 230 `core:domain`, 77 `core:data`, 190 `:app`).
- Cobertura `core:domain`: 98,36% linhas / 83,63% branches.
- Screenshots existentes seguem válidos (mudança é de domínio/plano, não de layout).

### Decisões e observações

- O bloco usa o histórico de planos como fonte de verdade, em vez de uma coluna nova no Room (ADR 0011).
- Um intervalo sem plano reinicia o bloco; é conservador e determinístico.
- Deload reduz volume, não troca a sessão de qualidade por fácil.
- A geração agora espera o histórico carregar; isso também remove a corrida que podia salvar a semana antes de ler a anterior.

### Próximo passo

1. Histórico de conclusão e streak de check-in (`P1-06`).
2. Gráfico de eficiência pace@FC e recordes em Tendências.
3. Blocos/periodização explícitos, se necessários.

## Sessão 2026-10-31 — P1-05: calor e esteira na prescrição

### Concluído

- Modelo:
  - `HeatLevel` (`NONE`/`HOT`) no `DailyCheckIn` como sinal autorreportado, não temperatura medida.
  - `AthleteProfile.treadmillAccess` como preferência durável de rotina.
- Persistência (Room v9, `MIGRATION_8_9`):
  - `daily_check_ins.heatLevel` com default `NONE`.
  - `athlete_profile.treadmillAccess` com default `0`.
  - Teste de migração 8→9 e round-trip nos repositórios.
- Prescrição diária (`WorkoutRecommender`):
  - Calor usa o extremo conservador da faixa (+3%), subordinado a FC/RPE (`R-PLAN-07`, `EV-ELY-2007`).
  - Confiança cai um nível quando há calor informado.
  - Com esteira, a justificativa lembra que a modalidade é válida no calor (`R-PLAN-08`).
- Plano semanal (`WeeklyPlanGenerator`):
  - Qualidade com acesso a esteira cita inclinação de 5–10% em RPE 8/10 (`R-PLAN-08`, `EV-DANIELS-2014`).
  - Quando há pace de limiar, prescreve também velocidade pela zona T (ex.: 9,7–10,0 km/h).
- UI:
  - Switch “Está muito calor?” no check-in, mapeado para `heatLevel`.
  - Switch “Tenho acesso a esteira” no passo de rotina do onboarding/perfil.
  - `TodayViewModel` passa o calor do check-in para a prescrição.

### Evidências

- `./gradlew check` — sucesso (testes, spotless, lint e Kover).
- `./gradlew :app:verifyRoborazziDebug` — sucesso; screenshots existentes seguem válidos.
- 519 testes, 0 falhas (27 `core:model`, 227 `core:domain`, 76 `core:data`, 189 `:app`).
- Testes novos cobrem +3% no pace, downgrade de confiança, regras/evidências, esteira com e sem pace de limiar, migração 8→9 e round-trip de persistência.

### Decisões e observações

- Calor é autorreportado no MVP; clima automático continua na Fase 2 (P2-07).
- O ajuste não reescreve o plano semanal persistido: calor muda a recomendação do dia; a qualidade guardada sempre oferece a alternativa de esteira quando há acesso.
- Inclinação fica em RPE para não inventar intensidade sem dados; velocidade só aparece com limiar calibrado.
- Dados ausentes continuam `null`; calor ausente não vira recuperação ruim.

### Próximo passo

1. Deload por blocos (`P1-05`).
2. Tela de histórico de conclusão e streak de check-in.
3. Gráfico de eficiência pace@FC e recordes em Tendências.

## Sessão 2026-10-31 — P1-07: Distribuição 80/20 por tempo

### Concluído

- `IntensityDistributionCalculator` em `core/domain/.../trends/`:
  - Mede tempo em Z1–Z2 (fácil), Z3 (moderado) e Z4–Z5 (forte), conforme `R-ZONE-02`.
  - Reaproveita `HrZoneDistributionCalculator`: intervalo sem FC fica fora do total.
  - Janela de 28 dias, quebra por semana (segunda-domingo) e semanas vazias omitidas.
  - Confiança por cobertura: < 3 sessões baixa, 3–5 média, 6+ alta.
  - `meetsEasyTarget` apenas reporta a heurística de ~80% (`R-PLAN-06`); não altera o plano.
- `TrendsViewModel`:
  - Abre os samples das corridas (`Sport.RUNNING`/`TREADMILL`) dentro da janela, somente quando há LTHR calibrado.
  - Expõe `intensity` no `TrendsUiState`.
- Tela Tendências:
  - Seção “Distribuição · 80/20” depois de Pace @ FC.
  - Barra empilhada por tempo, legenda com duração e percentual, e linhas por semana.
  - `McConfidenceBadge`, descrição de acessibilidade da barra e citação `R-ZONE-02 · EV-SEILER-2010`.
  - Estados explícitos: sem limiar calibrado e sem corrida com FC no período.
- Testes:
  - Domínio: buckets, janela, lacunas de FC, agregação semanal, confiança e validações.
  - ViewModel: distribuição a partir do blob, ausência de LTHR e ausência de carga.
  - UI: card completo, percentuais, linha semanal, confiança e estados vazios.

### Evidências

- `./gradlew check :app:assembleDebug :app:verifyRoborazziDebug` — sucesso.
- 507 testes, 0 falhas (27 `core:model`, 219 `core:domain`, 73 `core:data`, 188 `:app`).
- `core:domain`: 98,37% de linhas, 83,38% de branches, 97,08% de instruções.
- `IntensityDistributionCalculator`: 100% de linhas e branches.
- `verifyParserBranchCoverage`: 93,01% (572/615).
- Screenshots de Tendências inalterados (estado sem atividades no golden).

### Decisões e observações

- A distribuição é medida, não prescrita: o card mostra tempo por bucket e cita a heurística, sem reprovar a semana.
- A confiança descreve cobertura de dados, não qualidade do treino; é derivada do número de sessões com FC.
- Corridas e esteira entram no cálculo; outros esportes ficam fora para não misturar modalidades.
- Sem LTHR não se estima zona por FC máxima (`R-ZONE-01`); a tela pede calibração.
- Abrir blobs de 28 dias é aceitável nesta fase; se a base crescer, o próximo passo é agregar zonas na importação.

### Próximo passo

1. Calor/esteira na prescrição (`R-PLAN-07`/`R-PLAN-08`).
2. Tela de histórico de conclusão e streak de check-in.
3. Gráfico de eficiência pace@FC, recordes e filtros de período em Tendências.

## Sessão 2026-10-30 — P1-07: Tendências de atividades (parcial)

### Concluído

- `ActivityTrendsCalculator`:
  - Volume por semana (6 semanas) em km e corridas.
  - Consistência de 28 dias: dias ativos, corridas e dias desde a última.
  - Pontos pace×FC para corridas com ambos.
  - Médias de pace e FC no período.
- Tela Tendências:
  - Barras de volume semanal em Canvas.
  - Card de consistência com km e pace médio.
  - Lista “Pace @ FC” com data, pace e bpm.
- Testes de domínio, ViewModel e UI.

### Pendente

- Distribuição 80/20 por tempo — concluída em 31/10/2026.
- Pace@FC como gráfico de eficiência e recordes.
- Heatmap de consistência e filtros de período.
- Calor/esteira e deload por blocos no `P1-05`.

### Próximo passo

1. Recordes e gráfico de eficiência em Tendências.
2. Calor/esteira na prescrição.
3. Tela de histórico de conclusão e streak de check-in.

## Sessão 2026-10-30 — P1-06: Hoje e notificações (parcial)

### Concluído

- Notificações locais via WorkManager:
  - Check-in diário às 18h, apenas se ainda não feito.
  - Treino do dia às 7h, apenas se a sessão estiver `PLANNED` e não for descanso.
  - Canal "Lembretes de treino" e permissão `POST_NOTIFICATIONS` no Android 13+.
  - Toque abre Hoje ou check-in via `meucoach://today` e `meucoach://check-in`.
  - Agendamento idempotente (`enqueueUniquePeriodicWork` com `UPDATE`).
- Testes de conteúdo, delay, navegação, canal/notificação e agendamento.
- Tela Hoje com dados reais e ações de concluir/pular.

### Pendente

- Tela de histórico de conclusão.
- Check-in com streak.
- Ações Iniciar/Trocar treino.

### Evidências

- `./gradlew check :app:assembleDebug spotlessCheck :app:verifyRoborazziDebug` — sucesso.
- 488 testes, 0 falhas (27 `core:model`, 206 `core:domain`, 73 `core:data`, 182 `:app`).

## Sessão 2026-10-30 — P1-05: recomendação diária (parcial)

### Concluído

- `WorkoutRecommender` em `core/domain/.../prescription/`:
  - Doença/lesão ou prontidão vermelha ⇒ descanso.
  - Dia sem disponibilidade explícita ⇒ descanso.
  - Sono < 6 h, âmbar ou `NO_QUALITY` ⇒ fácil sem qualidade.
  - ACWR > 1,5 ⇒ fácil, sem aumento de carga.
  - Verde + calibração ⇒ fácil Z2 com pace E e FC Z2.
  - Sem calibração ⇒ fácil por RPE, confiança baixa.
  - Disponibilidade ausente ⇒ 30 min e confiança reduzida.
  - Toda recomendação cita regras, evidências e confiança.
- `WeeklyPlanGenerator`:
  - Semana segunda→domingo a partir da disponibilidade.
  - No máximo 1 qualidade, nunca adjacente ao longão.
  - Longão 25–30% do volume e ≤150 min para iniciante.
  - Sem progressão até existir histórico de conclusão.
  - Sem disponibilidade ⇒ plano vazio explícito (`R-DATA-01`).
- Plano persistido em Room v7 (`weekly_plans`/`planned_sessions`):
  - Gerado uma vez por semana e reutilizado; check-ins não reescrevem o plano.
  - `TrainingPlanRepository` com leitura observável, substituição de sessões e exclusão.
  - Migração 6→7 e testes 1→7 até 6→7.
- Status por sessão em Room v8:
  - `PLANNED`/`DONE`/`SKIPPED` + motivo e `completedAt`.
  - Ações "Concluir" e "Pular" no card do plano, com diálogo de motivo.
  - Migração 7→8 e testes de migração.
- Card "Plano da semana" na tela Hoje com dias, tipo, duração, confiança e rationale.
- Tela Hoje passa a usar a recomendação real no card de treino.
- CTL/ATL/TSB da tela Hoje vêm do motor de carga quando há atividades.
- Testes dos guardrails, alvos calibrados, RPE e limites de duração.

### Pendente

- Blocos/periodização e deload.
- Calor e esteira.
- Tela de histórico de conclusão e limite visível de 2 qualidades/semana.

### Evidências

- `./gradlew check :app:assembleDebug spotlessCheck :app:verifyRoborazziDebug` — sucesso.
- 447 testes, 0 falhas (27 `core:model`, 194 `core:domain`, 66 `core:data`, 160 `:app`).
- `core:domain`: 98,23% linhas, 82,84% branches, 96,85% instruções.

### Próximos passos

1. Plano semanal e periodização (`P1-05`).
2. Histórico de prontidão e validação do Health Connect em aparelho.
3. `P1-06`: consolidar a tela Hoje com dados reais.

## Sessão 2026-10-30 — P1-04: check-in, CSV e prontidão

### Concluído

- `DailyCheckIn` em `core:model` com validação 1–5 e Hooper sum.
- Room v5:
  - `DailyCheckInEntity`/`DailyCheckInDao` com chave por data.
  - `CheckInRepository` com observação por data, upsert transacional e `createdAt` preservado.
  - `MIGRATION_4_5` e testes 1→5, 2→5, 3→5 e 4→5.
- Prontidão a partir do check-in:
  - `toSubjectiveCheckIn`, `toReadinessSignals`, `toReadinessResult`.
  - Sinal de doença/lesão força vermelho e `NO_QUALITY`.
- Tela de check-in:
  - Quatro escalas 1–5, switch de doença/lesão, edição e salvamento.
  - Rota própria, sem barra inferior.
- Tela Hoje:
  - Passa a ler o check-in real para score/nível/confiança.
  - Sem check-in: 50/âmbar/baixa confiança e sinal "Pendente".
  - Card muda para "Check-in feito hoje" e "Revisar".
- CSV diário:
  - `DailyMetricsCsvParser` com `date`, sono, RHR, HRV e SpO2; datas ISO/BR, aliases e erros por linha.
  - Room v6 (`daily_metrics`) e `DailyMetricsRepository`.
  - `DailyMetricsReadinessBuilder`: sono recente, HRV 7d/60d (≥4 noites), RHR 7d/30d e sinal de RHR elevada por 2 dias.
  - Tela de importação no perfil, com contagem de dias, duplicatas e linhas ignoradas.
  - Fixture `fixtures/csv/daily-metrics.csv`.
- Health Connect:
  - `HealthDailySource` + `HealthConnectDailySource` (read-only, 30 dias, paginação).
  - `HealthMetricsAggregator` puro: sono por data de término, sessões sobrepostas mescladas, médias diárias.
  - Permissões de sono/RHR/HRV/SpO2 no manifest e rationale.
  - Card de status, autorização e sincronização no perfil.
  - `HealthConnectViewModel` com fake source nos testes.
- Histórico de prontidão:
  - `ReadinessHistoryCalculator` recompõe cada dia com dados até aquela data.
  - Card "Prontidão · 14 dias" em Tendências.
- Screenshots dark/light do check-in.

### Pendente

- Validação do Health Connect em aparelho real (a leitura Android compila e a agregação tem testes, mas não há instrumentado no CI).
- Hoje ainda usa treino e atividade de demonstração; a prescrição real vem no P1-05.

### Evidências

- `./gradlew check :app:assembleDebug spotlessCheck :app:verifyRoborazziDebug` — sucesso.
- 425 testes, 0 falhas (27 `core:model`, 176 `core:domain`, 66 `core:data`, 156 `:app`).
- `core:domain`: 98,17% linhas, 83,69% branches, 96,82% instruções.
### Próximos passos

1. Conectar Health Connect e CSV ao `ReadinessCalculator`.
2. Tela de diagnóstico e histórico de prontidão.
3. `P1-05`: prescrição com guardrails e explicação.

## Sessão 2026-10-30 — P1-03: motor de carga e PMC

### Concluído

- `TrainingLoadEngine` em `core/domain/.../load/`:
  - Série diária de 42 dias com carga por dia.
  - TRIMP quando FC + repouso + máxima estão disponíveis; rTSS quando só há pace + limiar; nunca soma os dois no mesmo dia (`R-LOAD-01`).
  - CTL/ATL por EWMA, TSB, médias 7/28, ACWR e monotonia.
  - Dias sem métrica ficam com carga 0 e `missingDays` conta a lacuna.
- Tela Tendências:
  - Cards de CTL, ATL, TSB, carga 7d, ACWR e monotonia.
  - Flag de ACWR (>1,5 alerta; >1,3 atenção; <0,8 cautela) com texto explícito de que não é meta.
  - Gráfico PMC com CTL e ATL em Canvas e descrição de acessibilidade.
  - Estados loading, sem perfil e sem carga.
- Golden `G-LOAD-02` cobre motor de 28 dias com TRIMP + rTSS e valores de PMC.

### Evidências

- `./gradlew check :app:assembleDebug spotlessCheck :app:verifyRoborazziDebug` — sucesso.
- 360 testes, 0 falhas (22 `core:model`, 154 `core:domain`, 57 `core:data`, 127 `:app`).
- `core:domain`: 98,47% linhas, 84,57% branches, 96,73% instruções.

### Decisões e observações

- O motor usa um métrico por dia; não há mistura de TRIMP e rTSS.
- ACWR aparece como flag; a UI não sugere aumentar carga por estar em faixa.
- `Days without load` é explícito para não confundir ausência com recuperação.
- A tela ainda não tem filtros de período nem 80/20; ficam para a evolução de Tendências.

### Próximos passos

1. `P1-04`: prontidão com Health Connect, check-in e CSV.
2. Adicionar zonas de pace e distribuição 80/20 em Tendências.
3. `P1-05`: prescrição com guardrails.

## Sessão 2026-10-30 — P1-02: calibração e zonas

### Concluído

- `CalibrationCalculator` em `core:domain/.../calibration/`:
  - VDOT pelas equações de Daniels (VO2 e %VO2max).
  - Pace de limiar pela velocidade a 88% do VDOT (equação inversa).
  - LTHR = FC média de esforço entre 25 e 35 min; fora da janela fica `null`.
  - Tiers A/B/C: performance ≤ 56 dias, ≥ 3 treinos com FC+pace, ou base inicial.
  - Avisos: maxHR inconsistente (> 95% da FC média), performance antiga/ inválida, sem FC.
  - Toda saída cita `R-CAL-01`/`R-CAL-02` e `EV-DANIELS-2014`/`EV-FRIEL-2018`.
- Tela de calibração no app:
  - Entrada de distância, tempo, data e FC média.
  - Resultado com VDOT, LTHR, pace de limiar, tier, confiança e avisos.
  - Salvamento no perfil sem apagar FC máxima nem outros dados.
- Resumo de calibração no perfil, com CTA para calibrar/recalibrar.
- `HrZoneDistributionCalculator` e card de zonas no detalhe:
  - Tempo por Z1–Z5 por LTHR, intervalos sem FC ficam fora do total.
  - Barra empilhada + legenda com tempo e percentual.
- Testes de motor, formulário, ViewModel, tela e distribuição de zonas.

### Evidências

- `./gradlew check :app:assembleDebug spotlessCheck :app:verifyRoborazziDebug` — sucesso.
- 343 testes, 0 falhas (22 `core:model`, 146 `core:domain`, 57 `core:data`, 118 `:app`).
- `core:domain`: 98,58% linhas, 84,70% branches, 96,70% instruções.

### Decisões e observações

- A confiança da calibração é alta, mas o LTHR continua sendo estimativa; não há teste de lactato.
- Performance fora de 25–35 min não gera LTHR; o app não extrapola.
- Zonas de pace por VDOT existem no domínio, mas a UI do detalhe mostra apenas FC nesta fase.
- A calibração é manual; importar uma prova não a aplica automaticamente.

### Próximos passos

1. `P1-03`: motor de carga integrado às atividades e PMC.
2. Exibir zonas de pace no detalhe e na prescrição.
3. `P1-04`: prontidão com Health Connect e check-in.

## Sessão 2026-10-30 — P1-01: onboarding e perfil

### Concluído

- `AthleteProfile` estendido com `timezone`, `weeklyAvailability`, `goal`, `city`, `latitude`, `longitude` e `units`, com validação de IANA, faixas e minutos por dia.
- Persistência Room v4:
  - `AthleteProfileEntity` + `AthleteProfileDao` (singleton).
  - `ProfileRepository` com fluxo observável, upsert transacional e preservação de `createdAt`.
  - JSON para disponibilidade e objetivo (`ProfileJson`), com tolerância a dados corrompidos.
  - `MIGRATION_3_4` e migrações 1→4/2→4/3→4 testadas.
- Onboarding em 3 passos:
  - Dados pessoais, sexo, altura, peso e experiência.
  - Objetivo, data/tempo alvo e disponibilidade semanal.
  - FC de repouso/máxima, fuso e cidade.
  - Validação por passo, erros em pt-BR, edição preservando calibração existente.
- Gate de primeiro uso: sem perfil, o app mostra o onboarding; com perfil, o shell normal.
- Tela de perfil com resumo, disponibilidade, objetivo e edição.
- Testes: validador, ViewModel, labels, telas e screenshots dark/light.

### Evidências

- `./gradlew check :app:assembleDebug spotlessCheck :app:verifyRoborazziDebug` — sucesso.
- 309 testes, 0 falhas (22 `core:model`, 131 `core:domain`, 57 `core:data`, 99 `:app`).
- `core:domain`: 98,82% linhas, 85,90% branches, 96,88% instruções.

### Decisões e observações

- O perfil é singleton local; multi-perfil continua fora do MVP.
- `units` só tem `METRIC` por enquanto; a UI não oferece milhas.
- Zonas continuam bloqueadas: o perfil coleta FC máxima observada, mas zonas exigem LTHR de calibração (P1-02).
- O onboarding não pede nome para não criar dado que o motor ainda não usa.

### Próximos passos

1. `P1-02`: calibração por prova/TT, VDOT/LTHR e tela de resultado.
2. Ligar zonas de FC e pace ao detalhe da atividade após a calibração.
3. `P1-03`: motor de carga integrado às atividades.

## Sessão 2026-10-30 — P0-10: harness, golden e CI

### Concluído

- Golden scenarios em `fixtures/golden/` com `input.json`, `expected.json` e README:
  - `G-LOAD-01`: TRIMP, rTSS, sRPE, CTL/ATL/TSB, ACWR e monotonia.
  - `G-READY-01`…`04`: dia verde, ausência total, doença/lesão e sono curto.
  - Doubles com tolerância `1e-6`; enums e inteiros exatos.
- Harness `LoadGoldenTest`/`ReadinessGoldenTest` lê os JSON via test resources; `org.json` é dependência **de teste** do `core:domain`.
- Roborazzi 1.77.0 com Robolectric Native Graphics:
  - `ActivityDetailScreenshotTest` grava dark/light em `app/src/test/screenshots/`.
  - `recordRoborazziDebug` atualiza; `verifyRoborazziDebug` bloqueia regressão.
- CI publica testes, Kover, lint e diff de screenshots em toda execução (`if: always()`), além de rodar `verifyRoborazziDebug`.

### Evidências

- `./gradlew check :app:assembleDebug spotlessCheck :app:verifyRoborazziDebug` — sucesso.
- 260 testes, 0 falhas (17 `core:model`, 131 `core:domain`, 46 `core:data`, 66 `:app`).
- `core:domain`: 98,82% linhas, 85,90% branches, 96,88% instruções.
- `verifyParserBranchCoverage`: 93,01% (572/615).

### Decisões e observações

- Cenários `G-001`…`G-006` (plano, taper, calor) ficam para quando `PlanEngine`/`PrescriptionEngine` existirem; não faz sentido golden de motor inexistente.
- Goldens de screenshot usam fixture sintética; nenhuma imagem contém dado real.
- O harness roda no JVM; instrumentado continua reservado para fluxos que dependem de dispositivo.

### Próximos passos

1. `P1-01`: onboarding/perfil com persistência local.
2. `P1-02`: calibração (VDOT/LTHR) para liberar zonas e prescrição.
3. Manter goldens e screenshots atualizados a cada mudança visual/regra.

## Sessão 2026-10-30 — P0-09: detalhe da atividade

### Concluído

- Navegação lista → detalhe (`activity/{activityId}`) com barra inferior oculta e `SavedStateHandle`.
- `ActivityDetailViewModel` abre o agregado no repositório e expõe loading, não encontrado e dados.
- Hero: distância, tempo, pace, FC, cadência, potência, elevação, calorias e tempo em movimento.
- Card de fontes: `FIT · TCX · GPX` a partir do canônico + alternates.
- Gráfico `Pace × FC × tempo` em Canvas, com downsampling, legenda de faixas e descrição de acessibilidade.
- Splits por lap com pace do arquivo ou derivado de tempo/distância e FC.
- Rota offline em Canvas (equiretangular), sem tiles, rede ou nova dependência.
- Insights determinísticos:
  - `R-ACT-01`: ritmo constante/negative split vs queda > 3% na segunda metade.
  - `R-ACT-02`: deriva cardíaca ≥ 5% com pace estável.
  - Cada insight cita evidência (`EV-ABBISS-2008`, `EV-DANIELS-2014`, `EV-FRIEL-2018`) e confiança.
- Testes: ViewModel, formatadores, gráfico, rota, insights e Compose UI (loading, não encontrado, conteúdo e tema claro).
- `RealFixturesDetailTest`: importa e abre os 7 treinos reais sanitizados; TCX confere distância/duração/cadência do README.

### Evidências

- `./gradlew check :app:assembleDebug spotlessCheck` — sucesso.
- 256 testes, 0 falhas (17 `core:model`, 129 `core:domain`, 46 `core:data`, 64 `:app`).
- `core:domain`: 98,82% linhas, 85,90% branches, 96,88% instruções.
- `./gradlew :core:domain:verifyParserBranchCoverage` — 93,01% (572/615).

### Decisões e observações

- Zonas ficam para depois da calibração: LTHR ainda não existe no app, e estimar por maxHR violaria `R-ZONE-01`.
- A rota é um traçado local, não um mapa; mapas com tiles entram quando houver decisão de dependência/offline.
- O gráfico usa duas escalas independentes e declara as faixas na legenda para não sugerir uma unidade única.
- Insights são observações, não prescrição; não alteram carga nem plano.

### Próximos passos

1. `P0-10`: harness restante (goldens e relatórios) — concluído na sessão seguinte.
2. `P1-01`/`P1-02`: onboarding e calibração para liberar zonas e prescrição.
3. Export ZIP com arquivos originais e séries completas (Fase 1).

## Sessão 2026-10-30 — P0-07: persistência Room

### Concluído

- Módulo `:core:data` como Android library, com Room 2.8.5, KSP e schemas exportados em `core/data/schemas/`.
- Entidades e DAOs:
  - `ActivityEntity`: proveniência, esporte, tempo, distância, FC, cadência, potência, elevação, parser, `deletedAt` e índice único de `sourceFileSha256` quando presente.
  - `LapEntity`: chave composta `(activityId, lapIndex)` e FK com `CASCADE`.
  - `SampleBlobEntity`: blob comprimido, versão, encoding, contagem e início.
  - `ImportJobEntity`: status, hash, erro, timestamps e FK `SET NULL` para a atividade.
  - `ActivityDao`, `LapDao`, `SampleBlobDao` e `ImportJobDao`; consultas de lista observável e lixeira.
- `MeuCoachDatabase` v2:
  - `MIGRATION_1_2` adiciona `deletedAt` sem recriar a tabela.
  - Schemas 1 e 2 exportados; teste de migração com `MigrationTestHelper` em Robolectric.
  - Sem `fallbackToDestructiveMigration`.
- `SampleBlobCodec` (`gzip-columnar-v1`):
  - Colunas de offset, posição, altitude, velocidade, FC, cadência, potência e passada.
  - Developer fields preservados em coluna binária própria.
  - Timestamps reconstruídos a partir do início da atividade + offset.
  - Limites de tamanho/contagem, validação de presença, gzip inválido, versão desconhecida e truncamento.
- `ActivityRepository`:
  - Importação transacional de atividade + laps + blob.
  - Dedup por SHA-256 do arquivo; retorna `Duplicate` sem inserir.
  - Listagem/observação como `ActivitySummary`.
  - Abertura como `StoredActivity`, decodificando samples sob demanda.
  - Blob corrompido ou de versão desconhecida mantém a atividade, descarta samples e retorna `sampleWarning`.
  - Soft delete por padrão; exclusão permanente com cascata; `deleteAllData`.
  - Export JSON básico com atividades (incluindo lixeira), laps, contagem de samples e jobs.
  - UUID v7 local e ordenável por tempo.
- Backup Android permanece desativado no manifest (`allowBackup=false`, `fullBackupContent=false`).
- Testes novos em `core:data`:
  - `MeuCoachDatabaseTest`: CRUD, soft delete, cascata, `SET NULL` e unicidade de SHA.
  - `MeuCoachDatabaseMigrationTest`: migração 1→2 preserva dados.
  - `SampleBlobCodecTest`: round-trip, compressão, corrupção, versão, contagem absurda e ordem.
  - `ActivityRepositoryTest`: salvar, listar, abrir, duplicata, blob corrompido, delete, export.
  - `UuidV7Test`: versão, variante e determinismo.

### Evidências

- `./gradlew check :app:assembleDebug` — sucesso.
- `./gradlew :core:data:testDebugUnitTest` — 26 testes, 0 falhas.
- `./gradlew :core:domain:verifyParserBranchCoverage` — `93,01% (572/615)`.
- 160 testes, 0 falhas; `core:domain` com 98,91% de linhas e 86,02% de branches.
- Android Lint: 0 erros; 4 avisos de versão/target. `core:data` sem issues.
- APK debug gerado em `app/build/outputs/apk/debug/app-debug.apk`.

### Decisões e observações

- A dedup do repositório cobre apenas hash exato do arquivo. A dedup por chave de atividade (início ±1 s, duração ±2 s, distância ±1%) e os `alternates` ficam para o fluxo de importação do P0-08.
- Samples não guardam timestamp absoluto por ponto; o início da atividade + offset é a fonte canônica. Isso reduz o blob e evita duplicar informação.
- Developer fields são preservados, mas não entram no JSON de export básico; o blob completo continua no banco.
- A lixeira é lógica: filhos permanecem até a exclusão permanente. O export inclui atividades com `deletedAt`.
- `zoneId` é capturado na criação do repositório e `localDate` é derivada do início da atividade. Mudança de fuso do perfil será tratada no onboarding/perfil.
- `:core:data` ainda não está ligado ao app nem a um módulo Hilt; isso entra junto com a importação real no P0-08.

### Próximos passos

1. `P0-08`: file picker (SAF) + share intent, fila persistente com WorkManager e tela de importação.
2. Ligar `:core:data` ao app, com Hilt e `ActivityRepository`.
3. Dedup por chave de atividade, alternates e substituição FIT > TCX > GPX no fluxo real.
4. `P0-09`: detalhe da atividade com gráficos, splits e rota.
5. Fechar `P0-10`: Robolectric/Roborazzi, golden scenarios e relatórios no CI.

### Riscos/observações

- O codec limita o payload descomprimido a 128 MB e a 5 milhões de samples; arquivos muito maiores falham com erro claro.
- O export básico não inclui séries completas nem arquivos originais; export ZIP/arquivos fica para a Fase 1.
- A migração 1→2 é pequena por design; mudanças futuras de schema exigem novo teste e schema exportado.
- Nenhum dado de saúde real pode entrar no git; revisar `git status` antes de cada commit.

## Sessão 2026-10-29 — P0-06: parsers TCX/GPX e dedup

### Concluído

- Parser TCX em `core/domain/src/main/kotlin/com/meucoach/core/domain/parser/tcx/`:
  - Activity, laps, trackpoints, FC, cadência, posição, altitude, velocidade e potência por extensão.
  - Fallback de início (Activity/Id → Lap/StartTime → primeiro Trackpoint), duração por lap ou intervalo dos pontos e distância declarada → GPS → integração de velocidade.
  - Infere um lap quando o TCX não tem `Lap`; lap e atividade recebem resumo calculado.
  - Cadência de corrida/esteira é multiplicada por 2 (passadas/min → passos/min); walking mantém o valor.
  - Dados fora de faixa física viram `null`; o parser não inventa zero.
- Parser GPX em `core/domain/src/main/kotlin/com/meucoach/core/domain/parser/gpx/`:
  - GPX 1.0/1.1 por nome local, `trkpt`, `ele`, `time` e extensões `hr`, `cad`, `speed`, `power`.
  - Distância por haversine, fallback por integração de velocidade; sem elevação permanece `null`.
  - Sem laps; esporte inferido de `type` e padrão running; `creator` vira `deviceName`.
  - Cadência de corrida/esteira normalizada como no TCX.
- `SecureXml` compartilhado em `core/domain/.../parser/xml/`:
  - `DocumentBuilderFactory` namespace-aware, entidades externas bloqueadas, DOCTYPE desabilitado quando a feature é suportada, `EntityResolver` vazio e XInclude desativado.
  - Helpers DOM por nome local para TCX/GPX.
- Deduplicação em `core/domain/.../importer/ActivityDeduplicator.kt`:
  - Tolerância de ±1 s no início, ±2 s na duração e ±1% (mínimo 1 m) na distância.
  - Preferência FIT > TCX > GPX > Health Connect > Manual; em empate, mais samples e depois versão do parser.
- Sanitização e fixtures:
  - `tools/sanitize_tcx.py` remove `Position`, `Creator`, `Notes` e `Author`; valida o XML de saída.
  - 3 TCX reais sanitizados em `fixtures/tcx/` (~1,9 MB), com README e métricas esperadas.
  - 2 GPX sintéticos em `fixtures/gpx/` (extensões e sem elevação), com README.
- Testes novos:
  - `TcxParserRealFixturesTest`: 3 TCX reais + determinismo.
  - `TcxParserSyntheticTest`: laps, posição, cadência, valores inválidos, lap ausente, encoding, XML malformado e XXE.
  - `GpxParserTest`: extensões, sem elevação, potência, coordenadas inválidas, XML malformado, XXE e determinismo.
  - `ActivityDeduplicatorTest`: prioridade, tolerância, samples e chave.

### Evidências

- `./gradlew check :app:assembleDebug` — sucesso.
- `./gradlew :core:domain:verifyParserBranchCoverage` — `93,01% (572/615)` no pacote FIT.
- `./gradlew :core:domain:koverVerify` — sucesso.
- 134 testes, 0 falhas; `core:domain` com 98,91% de linhas e 86,02% de branches.
- Android Lint: 0 erros; 2 avisos intencionais.

### Decisões e observações

- TCX/GPX são adapters de fallback; FIT continua canônico.
- A remoção de posições dos TCX reais é intencional: GPS e múltiplos laps são cobertos por fixtures sintéticas, sem risco de localização.
- O dedup usa tolerância conforme `DATA_MODEL.md`; a chave exata (`keyOf`) fica disponível para diagnóstico e jobs de importação.
- Alternates e confiança de lap inferido serão ligados ao fluxo de importação no `P0-08`.
- O parser XML é JVM puro (`javax.xml`), sem dependência Android.

### Próximos passos

1. `P0-07`: `core:data` com Room, entidades, DAOs, blob comprimido e migração de teste.
2. `P0-08`: file picker/share intent, fila persistente, progresso/erro e dedup no fluxo real.
3. Integrar TCX/GPX ao detalhe da atividade e validar os 7 treinos reais.
4. Fechar `P0-10`: Robolectric/Roborazzi, golden scenarios e relatórios no CI.

### Riscos/observações

- TCX de outros fabricantes pode exportar cadência já em passos/min; o parser segue o padrão dos arquivos Zepp e a documentação atual. Revisar com uma fixture nova antes de mudar a heurística.
- GPX não tem esporte nem laps; a importação deve tratar distância calculada por GPS como menor confiança que FIT.
- O CI precisa manter platform 37 e build-tools 37.
- Nenhum dado de saúde real pode entrar no git; revisar `git status` antes de cada commit.

## Sessão 2026-10-28 — P0-05: parser FIT

### Concluído

- Modelos canônicos de importação em `core:model`:
  - `ImportedActivity`, `ActivityLap` e `ActivitySample`.
  - Dados ausentes permanecem `null`; nada é convertido em zero artificial.
- Sanitizador determinístico `tools/sanitize_fit.py`:
  - Trabalha no nível de bytes, preservando a estrutura FIT, escalas e developer fields.
  - Substitui todas as posições pelo sentinela inválido do FIT, em vez de deslocar GPS.
  - Limpa serial e identificadores de aplicação/dispositivo.
  - Substitui o developer field `source` por `example.invalid`.
  - Mantém timestamps, recalcula os CRCs e valida a abertura com `fitdecode`.
- Fixtures sanitizadas:
  - 4 arquivos reais do Amazfit Balance em `fixtures/fit/` (~132 KB no total).
  - Nenhum arquivo original ou dado identificável foi commitado.
  - Os 3 TCX antigos continuam em `~/Documents/Rafa/` e serão usados no `P0-06`.
- Parser FIT em `core:domain/src/main/kotlin/com/meucoach/core/domain/parser/fit/`:
  - `FitReader`: framing de 12/14 bytes, CRC de header e arquivo, little/big endian, definições, compressed timestamps, tipos base, developer fields e warnings.
  - `FitParser`: file_id, session, record, lap, event, activity e device_info; fallbacks de início/duração/distância; normalização de cadência; validação de faixas físicas.
  - Cadência de `record.cadence` e `session.avg/max_running_cadence` é strides/min e é multiplicada por 2; `lap.avg_cadence` já é passos/min.
  - Warnings para arquivo sem file_id/sessão, múltiplas sessões, esporte desconhecido, sample sem timestamp/offset inválido, CRC ausente, developer field desconhecido e dados extras.
- Testes:
  - 50 testes do parser, incluindo 4 fixtures reais, casos sintéticos, erros de framing/CRC e cobertura de branches.
  - `FitParserRealFixturesTest` valida resumo e samples dos 4 FIT sanitizados.
  - `FitParserSyntheticTest`, `FitReaderErrorsTest`, `FitParserCoverageTest`, `FitParserBranchTest` e `FitReaderCoverageTest` cobrem os caminhos de fallback e erro.
- Gate de cobertura:
  - Task `:core:domain:verifyParserBranchCoverage` lê o XML do Kover e falha abaixo de 90% de branches no pacote `parser.fit`.
  - Ligada a `check` e `koverVerify`; saída atual: `FIT parser branch coverage: 93,01% (572/615)`.
- Higiene:
  - `__pycache__/` e `*.pyc` passaram a ser ignorados pelo Git.

### Evidências

- `./gradlew check :app:assembleDebug` — sucesso.
- `./gradlew :core:domain:koverVerify` — sucesso, incluindo o gate do parser.
- `./gradlew :core:domain:verifyParserBranchCoverage` — 93,01% (572/615).
- Testes: 105 total, 0 falhas.
- Kover `core:domain`: 99,88% de linhas, 93,37% de branches, 99,04% de instruções.
- Android Lint: 0 erros, 2 avisos (`OldTargetApi` para targetSdk 36 e `NewerVersionAvailable` do Kover 0.9.11).
- APK debug: `app/build/outputs/apk/debug/app-debug.apk` (~20 MB).

### Decisões e observações

- O parser é determinístico, sem I/O e sem dependência de Android.
- O FIT continua canônico; TCX/GPX serão fallbacks com preferência FIT > TCX > GPX.
- Fixtures reais só entram após sanitização no nível de bytes; o CI usa apenas fixtures commitadas.
- A comparação com `fitdecode` foi feita localmente; não é uma dependência de runtime nem de CI.
- A cobertura de branches do parser é medida no pacote inteiro, não apenas em `FitParser`; isso evita esconder branches no leitor de bytes.

### Próximos passos

1. Iniciar `P0-06`: parser TCX com laps, trackpoints, FC, cadência e posição, usando os 3 TCX antigos fora do repo.
2. Implementar GPX com extensões comuns e fallback sem elevação.
3. Adicionar deduplicação entre formatos com preferência FIT > TCX > GPX.
4. Depois, `P0-07`: persistência Room com blob comprimido e migração de teste.
5. Fechar `P0-10`: Robolectric/Roborazzi, golden scenarios e relatórios no CI.

### Riscos/observações

- O parser FIT é o maior risco técnico; a suíte cobre o subconjunto do Amazfit, mas novos dispositivos podem expor campos/ordenações diferentes.
- O CI precisa manter platform 37 e build-tools 37.
- Nenhum dado de saúde real pode entrar no git; revisar `git status` antes de cada commit.
- O build local usa JDK 17; Gradle 9.8 também roda em 27, mas o CI fixa 17.

## Sessão 2026-10-27/28 — Planejamento e fundação

### Concluído

- Entrevista de produto, ciência e design.
- Análise inicial das atividades reais do Amazfit Balance; depois separadas em 4 FIT e 3 TCX.
- Health Connect validado para sono no dispositivo do usuário 0.
- Stack Android validada em projeto limpo:
  - AGP 9.4.1, Gradle 9.8.2, Kotlin 2.4.21, KSP 2.3.12, JDK 17.
  - Compose BOM 2026.09.00, Room 2.8.5, Hilt 2.60.1.
  - `compileSdk 37` necessário para `core-ktx 1.19.1`.
- Documentação criada:
  - `README.md`, `docs/PRODUCT.md`, `docs/ARCHITECTURE.md`, `docs/DATA_MODEL.md`.
  - `docs/SPORTS_SCIENCE.md`, `docs/DESIGN_SYSTEM.md`, `docs/TESTING.md`, `docs/ROADMAP.md`.
  - `docs/RUNBOOK.md`, `docs/DECISIONS.md` + 9 ADRs, `AGENTS.md`.
- Tokens DTCG em `design/tokens/meucoach.tokens.json`.
- Bootstrap Gradle completo:
  - Wrapper 9.8.2, version catalog, módulos `:app`, `:core:model`, `:core:domain`, `:core:designsystem`.
  - Spotless/ktlint, Android Lint, Kover, Makefile e CI GitHub Actions.
- Modelo e domínio iniciais:
  - `Distance`, `Pace`, `ActivitySummary`, `AthleteProfile`, enums e testes.
  - Zonas de FC por LTHR e zonas de pace por limiar.
  - TRIMP, rTSS, sRPE, EWMA, CTL/ATL/TSB, ACWR e monotonia.
  - Prontidão v1 com Hooper invertido, pesos renormalizados, confiança e flags.
- Design system:
  - Tema dark/light, Geist + Inter variáveis, shapes e paleta alinhada aos tokens.
  - `McCard`, botões, pills, stats, badge de confiança, gauge, section header, bottom bar e empty state.
  - Ajustes de contraste AA no claro (`accentText`, `textTertiary`, coral e âmbar) refletidos em tokens e docs.
- App:
  - Shell com 4 abas, navegação, edge-to-edge e ícone adaptativo com camada monochrome.
  - Tela Hoje premium com prontidão, próximo treino, carga semanal, check-in e última corrida.
  - Placeholders de Corridas, Tendências e Perfil com empty states distintos.
  - Backup/device-transfer desativados por regras de extração de dados.
- Verificação visual:
  - APK instalado em emulador API 35 (Pixel 7).
  - Tela Hoje verificada em dark e light; placeholder de Corridas verificado em dark.
  - Splash claro/escuro corrigido via `values-night`.

### Evidências da época

- `./gradlew check :app:assembleDebug` — sucesso.
- `./gradlew :core:domain:koverVerify` — sucesso.
- Kover `core:domain`: 216/216 linhas, 245/260 branches.
- Android Lint: 0 erros, 2 avisos (`OldTargetApi` e `NewerVersionAvailable` do Kover).
- APK debug: `app/build/outputs/apk/debug/app-debug.apk` (~20 MB).

### Decisões-chave

- FIT canônico; parser próprio com validação cruzada.
- Health Connect + check-in + CSV; Zepp direto só na Fase 3.
- Motor determinístico; LLM só para texto.
- Musculação fora do escopo; fadiga global no check-in.
- Sem SQLCipher/biometria no MVP.
- Dark-first com lima como único accent; lima como texto no claro usa `#4F6600`.
- Backend Ktor/Postgres/Dokploy na Fase 2.

## Histórico

| Data | Marco |
|---|---|
| 27/10/2026 | Planejamento concluído; documentação e ADRs; stack validada |
| 28/10/2026 | Fundação verde: build, testes, Kover, lint e tela Hoje em dark/light |
| 28/10/2026 | P0-05 concluído: sanitizador, 4 fixtures FIT, parser, 105 testes e gate de branches |
| 29/10/2026 | P0-06 concluído: parsers TCX/GPX, 3 TCX sanitizados, GPX sintético, dedup e 134 testes |
| 30/10/2026 | P0-07 concluído: Room v2, migração testada, blob comprimido, repositório, export/delete e 160 testes |
| 31/10/2026 | P1-07 80/20 por tempo concluído: calculadora de zonas, card em Tendências e 507 testes |
| 31/10/2026 | P1-05 parcial: calor autorreportado (+3%) e alternativa de esteira na qualidade; Room v9 e 519 testes |
| 31/10/2026 | P1-05 parcial: deload de −25% a cada 4ª semana consecutiva, ancorado no histórico de planos; 524 testes |
| 31/10/2026 | P1-07 parcial: recordes pessoais em Tendências (distância, pace ≥ 3 km e tempo); 526 testes |
| 31/10/2026 | P1-06 parcial: conclusão do plano em 8 semanas em Tendências, sem streak; 533 testes |
| 31/10/2026 | P1-07 parcial: eficiência pace@FC (m/batimento) e filtros de 6/12/26 semanas; 537 testes |
| 31/10/2026 | P1-07 parcial: heatmap de consistência alinhado por semana e por volume; 539 testes |
| 31/10/2026 | P1-06 parcial: sessão guiada com cronômetro e troca de dia com guardrails; 548 testes |
| 31/10/2026 | P1-08 parcial: histórico dos últimos 7 check-ins com Hooper e sinais; 551 testes |
| 31/10/2026 | P1-10 concluído: bottom sheet de explicação com regras, evidências, confiança e lacunas; 556 testes |
| 31/10/2026 | P1-09 concluído: sync incremental do Health Connect + worker diário via WorkManager; 562 testes |
| 31/10/2026 | P3-05 protótipo: planner, renderer Canvas 9:16 e export MP4 via MediaCodec; 568 testes |
| 31/10/2026 | P3-05: prévia antes do export + confirmação/cancelamento; 570 testes |
| 02/11/2026 | P3-05: validação em aparelho real confirmada (`resposta 8`); `ADR-0015` aceito — mapa real (`OSM` + `MapLibre`), frame final (3 s) e logo `MeuCoach` |
| 02/11/2026 | P1-13 concluído: linguagem simples em Hoje/Tendências, logo no story, proporção de carga real e onboarding mais robusto; 580 testes |
| 03/11/2026 | T-06 concluído: tela Dados exporta JSON completo e apaga todos os dados em transação, com confirmação; 591 testes |
| 03/11/2026 | P1-11 concluído: notificação de importação (sucesso/duplicado/falha) com deep link para o treino; 600 testes |
| 03/11/2026 | Hoje: card de carga deixa de usar números de demonstração sem dados; estado vazio honesto; 602 testes |
| 04/11/2026 | Story: geração em segundo plano via WorkManager, cancelamento real no encoder, ETA e notificação (ADR 0018); 754 testes |
| 04/11/2026 | Story: mapa outdoor sem POIs, snapshot 2,25×, foco na rota e ticks por km; bloqueio do tilt nativo documentado (ADR 0015 addendum); 755 testes |
| 04/11/2026 | Story: progresso/ETA reais, foreground service, estado restaurado e encoder na GPU (190→42 ms/frame, export ~50 s); 760 testes |
| 04/11/2026 | Story público: destaques objetivos sem julgamento de plano, mapa Terreno com hillshade e aviso de download; botão full-width; 771 testes |
| 04/11/2026 | Story: estilo Satélite (Esri + labels + véu), recomendado para cidades planas; 772 testes |
| 04/11/2026 | Perfil com nome/foto (Room v10), avatar na Home/Perfil e pin do story; leitura do coach na tela da atividade; 775 testes |
| 04/11/2026 | Story com câmera 3D real: projeção do MapLibre portada para Kotlin, snapshot inclinado e rota alinhada (ADR 0019); 778 testes |
| 04/11/2026 | Story: abertura com overview 32° → follow 42° sob fade-in de 0,6 s (sem corte visível); 778 testes |
| 06/11/2026 | C1-02 concluído: cobertura/frescor de carga, ACWR desconhecido não libera qualidade, gate no plano/recomendador e UI explícita; 924 testes |
| 13/11/2026 | Story V3 Sprint A concluído: Story Studio, prévia de 3 frames, pôster 4:5, share dos três arquivos e atribuição OSM no canto inferior esquerdo; 1.690 testes |
| 13/11/2026 | Story V3 Sprint B MAP-01..MAP-03: MapLibre 13.7.1 OpenGL, projeção `pixelForLatLng` na produção, port Kotlin como fallback e paridade de 0,000244 px no S24 Ultra; 1.698 testes |
| 16/11/2026 | Ciclo 4/S1: oportunidade de qualidade e `QualityGate` puro (C4-01, C4-03); 816 testes de domínio |
| 16/11/2026 | Ciclo 4/S2: longão com piso, título honesto e `fitToVolume` (C4-09..C4-13); 825 testes de domínio |
| 16/11/2026 | Ciclo 4/S3: ACWR confiável em 28 dias, pré-história como “sem dado” e 1,5 único (C4-22..C4-25); 844 testes de domínio |
| 16/11/2026 | Ciclo 4/S4: prontidão sem inversão e sono plausível (C4-28, C4-34..C4-36); 873 testes de domínio |
| 16/11/2026 | Ciclo 4/S5: `VolumeReference`/`StrongRun` e projeção determinística do volume real (C4-38); 887 testes de domínio |
| 16/11/2026 | Ciclo 4/S5.1: reparo `LEGACY_UNVERIFIED` do mesmo dia com confirmação (C4-40); 906 testes de domínio |
| 16/11/2026 | Ciclo 4/S6: `WorkoutStructure`/`WorkoutBlock` e codec JSON versionado (C4-14); 919 testes de domínio |
| 16/11/2026 | Ciclo 4/S6.1: matriz do catálogo de qualidade e `INTRO_FARTLEK` (C4-15); 936 testes de domínio |
| 16/11/2026 | Ciclo 4/S6.2: rotação determinística do catálogo (C4-16); 950 testes de domínio |
| 16/11/2026 | Ciclo 4/S6.3: gerador consome catálogo/estrutura e PEAK por distância (C4-17); 963 testes de domínio |
| 16/11/2026 | Ciclo 4/S7: gates estrutural × do dia, `planDecision` e golden `G-PER-03` (C4-02, C4-07); 975 testes de domínio |
| 16/11/2026 | Ciclo 4/S8: gate do dia no diário, `LOW_READINESS` e motivo auditável (C4-04); 983 testes de domínio |
| 17/11/2026 | Ciclo 4/S8.1: reavaliação antes do `DONE` restaura a qualidade em nova versão; hash cobre prontidão/carga (C4-05); 985 testes de domínio |
| 27/11/2026 | ADR 0071: auditoria completa de UX Writing (39 linhas críticas, 80 de melhoria), glossário canônico, voz por contexto e gate de jargão especificado; Ciclo 5 (F1–F9) aberto no Roadmap |
| 29/11/2026 | PRD UI/UX Hoje (20 achados) e P0-01: grid do plano com colunas fixas, status em linha própria e goldens 100%/200% |
| 29/11/2026 | P0-02: `McCompactPill` e `McStatusLabel`; zona de uma linha acima das métricas, status junto ao título e goldens 360 dp/200% |
| 29/11/2026 | P0-03: header da carga com número + unidade na mesma linha de base, delta neutro de uma linha com seta, descrição acessível e goldens 360 dp/200% dark/light |
