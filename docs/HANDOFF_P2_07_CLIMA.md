# Handoff P2-07a — Clima

**Status:** A1–A8 concluídas no código/docs (A1+A2 em 04/12/2026; A3+A4, A5, A6,
A7 e A8 em 05/12/2026). A P2-07a está fechada; falta só a validação interativa
no aparelho do usuário 0 (opt-in, offline, prefill e override), registrada como
pendência da A8.
**Leia primeiro:** `AGENTS.md`, `docs/adr/0079-weather-context.md`,
`docs/PLANO_P2_07_CLIMA.md`, `docs/PROGRESS.md` (sessão P2-07a A1+A2),
`docs/DATA_MODEL.md` §3.13 e `docs/ARCHITECTURE.md` §7.

## 1. O que já está pronto

- `CityCatalog` em `core:model` com 19 cidades/centroides de 2 casas,
  `Coordinates` e `AthleteProfile.weatherCoordinates()` com fallback por nome.
- Onboarding persiste `latitude`/`longitude` a partir da cidade; cidade vazia
  limpa as coordenadas.
- `WeatherSnapshot`/`WeatherForecast`/`WeatherHeat`/`WeatherSource` em
  `core:model`; `HOT` quando T > 26 °C ou ponto de orvalho > 20 °C usando o
  dado disponível; `UNKNOWN` só quando nenhum limiar é atingido e falta um
  valor.
- `weather_snapshots` (Room v24) com entity, DAO, mapper, índices único
  `(locationKey, validAtEpochSec)` e `fetchedAtEpochSec`; migração 23→24 e
  schema `24.json`.
- Testes: `CityCatalogTest`, `WeatherTest`, `WeatherSnapshotDaoTest`,
  `WeatherSnapshotMapperTest` e migração 1→24.
- Hoje: `TodayWeatherUi`/`TodayWeatherState` com card compacto, cache antes da
  rede, opt-in reativo e estados explícitos.
- Check-in: `HeatHint`/`WeatherHeatHintSource` pré-preenchem só `HOT` de cache
  ≤ 6 h, sem check-in salvo; legenda com hora/fonte, override por data e valor
  salvo vencem.
- Export: `weatherSnapshots` entram no JSON com `validAt`/`fetchedAt` em ISO,
  `source`, `timezone` e campos ausentes como `null`.
- Motor/prescrição intactos (`daily-prescription-v9`).

## 2. Decisões fechadas

- Open-Meteo, sem chave, free **não comercial**, CC BY 4.0. Gate de release se
  o app monetizar.
- Opt-in explícito, default **off**; sem opt-in, nenhuma chamada de rede.
- Cidade em centroide com 2 casas; sem GPS/geocoding.
- Previsão na janela do horário habitual; sem horário, hora atual.
- Precedência: autorreporte vence a previsão.
- P2-07a só pré-preenche o check-in; o motor continua usando `HeatLevel`.
- Cache TTL 3 h; pré-preenchimento só com idade ≤ 6 h; contexto visual até
  24 h, rotulado. Sem cache/rede, autorreporte normal e nenhuma confiança cai.
- Nada entra em carga, prontidão, volume ou plano.
- Sem dependência nova: `HttpURLConnection`, `org.json`, Room.

## 3. Fatias A7 e A8

### Registro — A7 (concluída em 05/12/2026)

- `HeatHint`/`HeatHintSource` + `WeatherHeatHintSource` em
  `app/.../ui/checkin/CheckInHeatHint.kt`; o ViewModel recebe o `heat` da
  previsão, a hora-alvo e a fonte.
- `WeatherHeatHintSource` usa só `WeatherRepository.cached()` (nunca rede) e
  `canPrefill` (≤ 6 h) + hora escolhida existente; opt-in off, sem perfil,
  cache vazio/velho ou erro viram `null` e o check-in segue normal.
- O ViewModel só aplica `WeatherHeat.HOT`, só sem check-in salvo hoje; valor
  salvo e override do usuário vencem. O override é lembrado por data, então
  recomposição/reload no mesmo dia não reaplica. A legenda nomeia a hora e a
  fonte e some no primeiro toque no switch ou no save.
- Testes: `CheckInViewModelTest` (+8), `WeatherHeatHintSourceTest` (7),
  `CheckInScreenTest` (+2) e golden `checkin-heat-prefill-dark.png`.
- Sem tocar em `DailyPrescriptionEngine`, `PrescriptionPolicy` ou no plano.

### Registro — A8 (implementada no código/docs em 05/12/2026)

- `UserDataRepository.exportJson()` inclui `weatherSnapshots`: `locationKey`,
  `validAt`/`fetchedAt` em ISO, valores possíveis como número ou `null`,
  `source` e `timezone`. O teste cobre a exportação, ausência como `null` e o
  reset.
- Docs atualizados: `SPORTS_SCIENCE` §8.9, PRD FR-017, `ROADMAP`, `DATA_MODEL`,
  `ARCHITECTURE`, `TESTING`, `PROGRESS` e `GLOSSARY`.
- O APK debug foi compilado, instalado e aberto no aparelho do usuário 0 sem
  crash. A validação interativa (opt-in off/on, offline, prefill e override)
  continua pendente porque o check-in do dia já estava salvo; fazer em dia sem
  check-in e com consentimento explícito.
- `daily-prescription-v9`, `PrescriptionPolicy` e `DailyPrescriptionEngine`
  inalterados.

### Pós-A8

- P2-07b (`HeatSignal`, motor v10) e P2-07c (calibração histórica) só depois da
  validação interativa da P2-07a no aparelho.

### Registro — A3+A4 (concluída em 05/12/2026)

#### A3. Cliente Open-Meteo

- Criar `WeatherApi` + `OpenMeteoClient` em
  `core/data/src/main/kotlin/com/meucoach/core/data/weather/`.
- `GET https://api.open-meteo.com/v1/forecast` com:
  `latitude`, `longitude`, `hourly=temperature_2m,dew_point_2m,relative_humidity_2m,apparent_temperature,precipitation_probability,weather_code,wind_speed_10m`,
  `timezone=<IANA do perfil>`, `forecast_hours=48`, `timeformat=unixtime`,
  `temperature_unit=celsius`, `wind_speed_unit=kmh`, `precipitation_unit=mm`.
- User-Agent `MeuCoach/<versionName> (github.com/rafaelclima/meucoach)`.
- Timeout 10 s connect/read; sem retry agressivo.
- Parsear epoch UTC para `WeatherSnapshot` no fuso do perfil; ausente = `null`.
- 4xx/5xx, JSON inválido ou arrays ausentes → `WeatherUnavailable`; não lançar
  para a UI e não logar coordenadas/corpo.
- Fixture sintética em `core/data/src/test/resources/weather/` (sem dados
  reais); sem rede no CI.
- Testes: query/headers, parse, epoch/fuso, campos ausentes, erro HTTP, JSON
  inválido.

#### A4. Repositório e cache

- `WeatherRepository` cache-first sobre `WeatherSnapshotDao`.
- `locationKey` = `"lat,lon"` com 2 casas (`Locale.ROOT`); mudança de cidade
  muda a chave.
- TTL 3 h; `fresh` para pré-preencher até 6 h; contexto até 24 h; acima disso,
  indisponível.
- Sem opt-in/cidade/coordenadas, retorna `Disabled`/`Unavailable` sem chamar a
  API.
- `clear()` no opt-out/reset; `pruneBefore(now - 90 dias)` no startup/reset.
- Erros de rede não propagam; usam cache válido ou `Unavailable`.
- Testes: opt-in off não chama fake; hit/miss; TTL; stale; upsert REPLACE;
  cidade desconhecida; falha de rede; prune; clear; sem main thread.

## 4. Fora da A7/A8

- `HeatSignal` automático/engine v10 (P2-07b).
- Calibração histórica (P2-07c).
- WBGT, qualidade do ar, chuva/vento como ajuste de treino.
- Alterações em `DailyPrescriptionEngine`, `PrescriptionPolicy` ou
  `daily-prescription-v9`.

## 5. Arquivos de referência

- `docs/adr/0079-weather-context.md`
- `docs/PLANO_P2_07_CLIMA.md`
- `core/model/.../CityCatalog.kt`, `Weather.kt`
- `core/data/.../db/entity/WeatherSnapshotEntity.kt`
- `core/data/.../db/dao/WeatherSnapshotDao.kt`
- `core/data/.../weather/WeatherSnapshotMapper.kt`
- `core/data/.../db/MeuCoachDatabase.kt`
- `core/data/schemas/.../24.json`
- `app/.../ui/today/TodayWeather.kt`, `TodayWeatherState.kt`, `TodayScreen.kt`
- `app/.../ui/checkin/CheckInHeatHint.kt`, `CheckInViewModel.kt`,
  `CheckInScreen.kt`
- `docs/DATA_MODEL.md` §3.13, `docs/ARCHITECTURE.md` §7

## 6. Comandos

```bash
./gradlew :core:model:test
./gradlew :core:data:testDebugUnitTest \
  --tests 'com.meucoach.core.data.db.*' \
  --tests 'com.meucoach.core.data.weather.*'
./gradlew :app:assembleDebug
./gradlew spotlessApply
```

O `:app:testDebugUnitTest` e o `spotlessCheck` global podem estar bloqueados
pelo trabalho paralelo do Coach F1b (`CoachViewModelTest` sem `lastRun` e
arquivos do Coach em edição). Não tocar nesses arquivos; rodar os testes do
`:app` quando o F1b estabilizar.

## 7. Prompt para a próxima sessão

> Continue a P2-07 (clima) do MeuCoach **depois da A8**. Leia
> `docs/HANDOFF_P2_07_CLIMA.md`, `docs/adr/0079-weather-context.md`,
> `docs/PLANO_P2_07_CLIMA.md` e as sessões P2-07a A5/A6/A7/A8 do
> `docs/PROGRESS.md`. Primeiro feche a validação interativa da P2-07a no
> aparelho do usuário 0, em dia sem check-in e com consentimento explícito:
> opt-in off/on, offline, “Está muito calor?” pré-marcado e override. Ela é a
> única pendência da A8. Só depois iniciar a P2-07b (`HeatSignal`/motor
> `daily-prescription-v10`), com ADR/plano e sem tocar no payload do Coach nem
> na P2-07c. Rode `./gradlew check`, `spotlessCheck`, `koverVerify` e os goldens
> afetados; sem dados reais. Faça um commit Conventional Commits.
