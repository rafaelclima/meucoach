# Handoff P2-07a — Clima (A3+A4)

**Status:** A1+A2 concluídas em 04/12/2026; A3+A4 é a próxima fatia.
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

## 3. Próxima fatia — A3+A4

### A3. Cliente Open-Meteo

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

### A4. Repositório e cache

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

## 4. Fora desta fatia

- UI (A5–A7), opt-in no Perfil, card do Hoje e pré-preenchimento.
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

> Continue a P2-07a (clima) do MeuCoach na fatia **A3+A4**. Leia
> `docs/HANDOFF_P2_07_CLIMA.md`, `docs/adr/0079-weather-context.md`,
> `docs/PLANO_P2_07_CLIMA.md` e a sessão P2-07a A1+A2 do `docs/PROGRESS.md`.
> Implemente o cliente Open-Meteo (`WeatherApi`/`OpenMeteoClient`) com fixture
> sintética, timeout, parser de epoch/fuso e erros como `WeatherUnavailable`, e
> o `WeatherRepository` cache-first sobre `weather_snapshots` com TTL 3 h,
> stale 6 h para pré-preencher, 24 h para contexto, chave de localização com 2
> casas, opt-out/clear e prune de 90 dias. Não toque no motor, na prescrição
> (`daily-prescription-v9`), na UI ou nos arquivos do Coach F1b. Rode
> `:core:model:test`, os testes de `db.*`/`weather.*` do `:core:data` e
> `:app:assembleDebug`; se o `:app:testDebugUnitTest`/`spotlessCheck` global
> continuarem bloqueados pelo F1b, registre no `PROGRESS.md` e siga com os
> testes focados. Atualize `DATA_MODEL`/`ARCHITECTURE`/`TESTING`/`PROGRESS` e
> faça um commit Conventional Commits.
