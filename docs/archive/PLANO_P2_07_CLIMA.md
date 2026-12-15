# Plano P2-07 — Clima como contexto ambiental

**Status:** documentado em 04/12/2026; A1+A2 implementadas (catálogo de cidades e schema v24); A3+A4 implementadas em 05/12/2026 (cliente Open-Meteo e repositório cache-first); A5 implementada em 05/12/2026 (opt-in em Dados/privacidade); A6 implementada em 05/12/2026 (card do Hoje); A7 implementada em 05/12/2026 (pré-preenchimento do check-in); A8 implementada no código/docs em 05/12/2026 (export dos snapshots e fechamento documental), com a validação interativa no aparelho pendente; P2-07b B1–B6 implementadas em 05/12/2026 (`HeatSignal`/`HeatPolicy`, `daily-prescription-v10`, schema v25, forecast no Hoje/refresh, override de esteira, testes e docs), restando a validação interativa.
**ADR:** [`0079-weather-context.md`](../adr/0079-weather-context.md)
**Escopo da primeira entrega:** P2-07a (contexto + pré-preenchimento do check-in).
**Fora da primeira entrega:** automação do motor (P2-07b), calibração histórica
(P2-07c), WBGT, qualidade do ar, chuva/vento como ajuste de treino.

---

## 1. Objetivo

Reduzir o trabalho manual do check-in e dar contexto ambiental ao dia sem
transformar clima em métrica de carga:

1. o usuário opta por clima local;
2. o app busca a previsão da cidade no horário habitual do treino;
3. o Hoje mostra a previsão com fonte e hora;
4. o check-in pré-marca "Está muito calor?" quando a previsão indicar calor;
5. o usuário confirma ou sobrescreve;
6. o motor continua usando apenas `HeatLevel`, sem dupla contagem.

O valor está em tirar o autorreporte manual e permitir conselho de horário/
esteira. A calibração individual do calor é uma fase posterior.

## 2. Decisões fechadas

| Decisão | Escolha |
|---|---|
| Papel do clima | Contexto ambiental do dia; **não** entra em carga/prontidão/plano |
| Primeira fatia | Contexto + pré-preencher o calor do check-in; motor inalterado |
| Ativação | Opt-in explícito em Perfil → Dados e privacidade; default **off** |
| Precedência | Autorreporte do usuário vence a previsão |
| Provedor | Open-Meteo, sem chave, free não comercial, CC BY 4.0 |
| Coordenadas | Centroide da cidade com 2 casas decimais; sem GPS/geocoding |
| Cache | Room `weather_snapshots`, schema v24, TTL 3 h |
| Pré-preenchimento | Somente se não houver check-in salvo e a previsão tiver ≤ 6 h |
| Contexto visual | Cache de até 24 h, sempre rotulado com hora/fonte |
| Janela | Horário habitual do treino; sem horário, hora atual |
| Threshold | `HOT` se T > 26,0 °C **ou** ponto de orvalho > 20,0 °C |
| Falha/offline | Sem clima = sem pré-preenchimento; autorreporte normal; sem penalidade |
| Dependências | Nenhuma nova; `HttpURLConnection`, `org.json`, Room, WorkManager |
| Gate comercial | Free do Open-Meteo é não comercial; revisar antes de monetizar |

## 3. Comportamento por fatia

### 3.1 P2-07a — contexto + pré-preenchimento

**Fluxo do usuário:**

1. No Perfil, o usuário escolhe a cidade (se ainda não escolheu) e ativa
   "Clima local (Open-Meteo)".
2. O app busca a previsão da cidade no próximo horário habitual de treino.
3. No Hoje, aparece uma linha compacta:
   - "Previsão 18h · 31 °C · sensação 35 °C";
   - "Previsão de 09h · ..." quando o cache estiver antigo;
   - nada quando o opt-in estiver desligado ou não houver dado.
4. No check-in, se ainda não houver check-in salvo e a previsão fresca indicar
   calor, o switch "Está muito calor?" já vem ligado, com a legenda:
   "Calor pré-preenchido pela previsão de 18h. Ajuste se necessário."
5. O usuário pode desligar o switch; o valor salvo é o dele.
6. Se já existir check-in salvo, o app nunca sobrescreve; pode mostrar a
   previsão como contexto, mas o valor do check-in manda.

**O que o motor recebe:** exatamente o mesmo `HeatLevel` do check-in. Nenhum
campo novo, nenhum hash novo, nenhuma versão nova.

### 3.2 P2-07b — sinal automático (futuro)

- `HeatSignal(level, source, validAt, fetchedAt, snapshot)` no domínio.
- Precedência: `SELF_REPORT` > `FORECAST`; `NONE` do usuário vence `HOT` do
  forecast.
- Motor `daily-prescription-v10`; só pace/RPE/rationale/esteira.
- Hash na classificação (`level`), não nos valores brutos nem na fonte; a fonte
  fica como proveniência.
- Reavaliação só quando a classe muda (`NONE ↔ HOT`).
- Snapshot aplicado persistido; rationale cita fonte/hora.
- Esteira: se a modalidade for conhecida, não aplicar ajuste outdoor; senão,
  oferecer override explícito.

### 3.3 P2-07c — calibração histórica (futuro)

- Open-Meteo Historical API para clima observado/histórico.
- Cruzar com atividades reais por cidade/data (sem GPS bruto).
- Métrica descritiva de resposta ao calor (pace/FC), com confiança.
- Nenhum fator automático de prescrição sem evidência e aceite.
- Coach pode citar o fato read-only (ADR 0078), sem decidir treino.

## 4. Arquitetura

### 4.1 Fluxo

```text
Perfil: city + lat/lon + preferredTrainingTime + opt-in
        ↓
WeatherRepository (cache-first)
        ↓
OpenMeteoClient (HTTPS, sem chave)
        ↓
weather_snapshots (Room v24)
        ↓
WeatherUi (Hoje) + pre-fill do CheckInForm
        ↓
HeatLevel (check-in salvo) → DailyPrescriptionEngine (inalterado)
```

### 4.2 Camadas

| Camada | Responsabilidade | Não pode |
|---|---|---|
| `core:model` | `CityCatalog`, `WeatherSnapshot`, `WeatherForecast`, `WeatherHeat`, `HeatLevel` | I/O, Android, Room |
| `core:data` | cliente HTTP, parser, repositório, DAO/entidade, migração | regra de treino, UI |
| `app` | opt-in, card do Hoje, pré-preenchimento, estados, copy | decidir treino, calcular carga |
| `core:domain` | **nenhuma mudança na P2-07a** | receber clima como carga |

### 4.3 Interfaces propostas

```kotlin
// core:model
data class CityOption(val name: String, val latitude: Double, val longitude: Double)

data class WeatherSnapshot(
    val locationKey: String,
    val validAtEpochSec: Long,
    val fetchedAtEpochSec: Long,
    val temperatureC: Double?,
    val dewPointC: Double?,
    val apparentTemperatureC: Double?,
    val relativeHumidityPct: Double?,
    val precipitationProbabilityPct: Double?,
    val weatherCode: Int?,
    val windSpeedKph: Double?,
)

enum class WeatherHeat { NONE, HOT, UNKNOWN }
```

```kotlin
// core:data
interface WeatherApi {
    suspend fun forecast(request: WeatherRequest): List<WeatherSnapshot>
}

class WeatherRepository(
    private val api: WeatherApi,
    private val dao: WeatherSnapshotDao,
    private val clock: Clock,
) {
    suspend fun refresh(profile: AthleteProfile): WeatherResult
    fun observeFor(profile: AthleteProfile): Flow<WeatherUiModel>
    suspend fun clear()
}
```

`WeatherApi` é injetável para fake nos testes. O cliente real usa
`HttpURLConnection` e `org.json`; não adicionar Ktor/OkHttp/Retrofit.

### 4.4 Contrato do Open-Meteo

```text
GET https://api.open-meteo.com/v1/forecast
  ?latitude=<2 casas>
  &longitude=<2 casas>
  &hourly=temperature_2m,dew_point_2m,relative_humidity_2m,
          apparent_temperature,precipitation_probability,weather_code,wind_speed_10m
  &timezone=<IANA do perfil>
  &forecast_hours=48
  &timeformat=unixtime
  &temperature_unit=celsius
  &wind_speed_unit=kmh
  &precipitation_unit=mm
```

- User-Agent: `MeuCoach/<versionName> (github.com/rafaelclima/meucoach)`.
- Timeout: 10 s connect/read; sem retry agressivo.
- Erros 4xx/5xx, JSON inválido ou arrays ausentes → `WeatherUnavailable`; não
  lançar para a UI, não logar coordenadas nem corpo.
- Converter epoch UTC para o fuso do perfil com `Instant`/`ZonedDateTime`;
  não confiar em offset fixo.
- Requisição só com opt-in ligado, cidade válida e cache vencido.

### 4.5 Classificação de calor

```text
HOT     se temperatureC > 26.0 OU dewPointC > 20.0 (usando o dado disponível)
UNKNOWN se nenhum limiar for atingido e temperatureC ou dewPointC for null
NONE    caso contrário
```

- Espelha `R-PLAN-07`; é convenção conservadora, não WBGT.
- Não criar `MILD`/`MODERATE`/`SEVERE` sem evidência e regra novas.
- `HeatLevel` do check-in continua `NONE`/`HOT`.
- O motor não recebe `UNKNOWN`; se não houver classificação, nada é
  pré-preenchido.

### 4.6 Janela do treino

- Com `preferredTrainingTimeMinutes`: escolher a hora cheia mais próxima do
  horário habitual na data local.
- Se o horário já passou há mais de 60 min: usar a hora atual.
- Sem horário habitual: usar a hora atual.
- Se a hora escolhida não existir no array (fuso/limite): usar a mais próxima;
  se nenhuma estiver a ≤ 90 min, `UNKNOWN`.
- O card mostra a hora escolhida e a hora da coleta.

## 5. Dados e migração

### 5.1 `weather_snapshots` (schema v24)

| Campo | Tipo | Notas |
|---|---|---|
| `id` | Long (PK auto) | |
| `locationKey` | String | `"lat,lon"` com 2 casas, `Locale.ROOT` |
| `validAtEpochSec` | Long | hora prevista, UTC |
| `fetchedAtEpochSec` | Long | hora da coleta, UTC |
| `temperatureC` | Double? | ausente = null |
| `dewPointC` | Double? | ausente = null |
| `apparentTemperatureC` | Double? | ausente = null |
| `relativeHumidityPct` | Double? | ausente = null |
| `precipitationProbabilityPct` | Double? | ausente = null |
| `weatherCode` | Int? | WMO; ausente = null |
| `windSpeedKph` | Double? | ausente = null |
| `source` | String | `OPEN_METEO` |
| `timezone` | String | IANA do perfil no momento da coleta |

Índices:

- único `(locationKey, validAtEpochSec)` para cache (upsert/REPLACE);
- índice `fetchedAtEpochSec` para expurgo.

Regras:

- Sem FK, sem backfill, sem `fallbackToDestructiveMigration`.
- Expurgo de snapshots com `fetchedAt` > 90 dias no startup/reset.
- Desligar o opt-in apaga o cache local; "apagar tudo" também apaga.
- Export inclui os snapshots como dados do usuário (não são saúde).
- Na P2-07b, a prescrição guarda os valores aplicados (colunas nullable ou uma
  linha `APPLIED` separada); a linha de cache pode ser atualizada sem alterar a
  proveniência da decisão. O schema v25 só entra se essa proveniência não couber
  no schema v24.

### 5.2 Cidade/coordenadas

- `CityCatalog` em `core:model` com as 19 cidades atuais e centroides.
- `OnboardingForm.toProfile` usa o catálogo para preencher `latitude` e
  `longitude`; não adicionar campos visuais novos.
- Perfil legado com cidade e coordenadas nulas: `WeatherRepository` resolve
  pelo catálogo; cidade desconhecida → `WeatherUnavailable`.
- Sem geocoding online e sem permissão de localização.

## 6. UI/UX

### 6.1 Hoje

- Separar `TodayUiState.cityLabel` de `TodayUiState.weather: WeatherUi?`.
- Estados:
  - `Disabled`: opt-in off; não mostrar linha de clima (ou CTA discreto).
  - `Loading`: primeira busca; mostrar "Consultando previsão..." sem bloquear.
  - `Available`: "Previsão 18h · 31 °C · sensação 35 °C" + fonte.
  - `Stale`: "Previsão de 09h · ..." quando idade > 3 h e ≤ 24 h.
  - `Unavailable`: sem cache/rede; não mostrar número; opcional "Clima
    indisponível" em texto terciário.
- Não usar ícone de sol fixo ao lado da cidade. O ícone, se houver, segue o
  código do tempo; se não houver ícone adequado no design system, usar texto.
- Atribuição: "Open-Meteo" em caption; link em Dados/Privacidade.
- Acessibilidade: content description com hora, temperatura, sensação e fonte.

### 6.2 Check-in

- Se `checkIn == null` e `weatherHeat == HOT` e idade ≤ 6 h:
  - `heatLevel = HOT` no formulário;
  - legenda: "Calor pré-preenchido pela previsão de 18h (Open-Meteo). Ajuste
    se necessário."
- Se `checkIn != null`: carregar o valor salvo; não pré-preencher de novo.
- Se o usuário tocar no switch: a escolha dele prevalece; a previsão não
  reaplica em recomposição.
- Se `weatherHeat` for `NONE`/`UNKNOWN`/indisponível: não pré-preencher; sem
  erro, sem confiança reduzida.
- O restante do check-in (sono, fadiga, dor, estresse) não muda.

### 6.3 Perfil → Dados e privacidade

- Toggle "Clima local (Open-Meteo)", default off.
- Sem cidade: mostrar CTA "Escolha sua cidade" antes de ativar.
- Copy: "Usa a previsão da sua cidade para sugerir o calor do check-in.
  Enviamos só as coordenadas aproximadas da cidade; nenhum dado de treino ou
  saúde."
- Ao desligar: parar chamadas e apagar o cache local.
- Link para a atribuição CC BY 4.0 e para o guia "Dados e privacidade".

### 6.4 Copy inicial (sujeita ao gate de vocabulário)

- Toggle: **Clima local (Open-Meteo)**
- Ajuda: **Usa a previsão da sua cidade para sugerir o calor do check-in.**
- Hoje: **Previsão 18h · 31 °C · sensação 35 °C**
- Check-in: **Calor pré-preenchido pela previsão de 18h. Ajuste se necessário.**
- Atribuição: **Dados do tempo por Open-Meteo.com (CC BY 4.0)**
- Offline: **Sem previsão agora. O check-in continua valendo.**

Não usar "sensação" como diagnóstico, "temperatura real", "WBGT" ou
"recomendação médica".

## 7. Privacidade, segurança e termos

- Opt-in explícito, default off; cidade sozinha não liga a rede.
- Enviar apenas centroide da cidade com 2 casas decimais (~1 km), fuso e
  horário da previsão. Sem nome, saúde, treino, GPS, arquivo bruto ou
  timestamp exato de atividade.
- Open-Meteo registra IP e coordenadas em log por até 90 dias; informar isso na
  tela de privacidade.
- HTTPS obrigatório; `usesCleartextTraffic=false` já existe.
- Sem chave/segredo no app.
- Atribuição CC BY 4.0 visível.
- Free não comercial: gate de release se houver assinatura/anúncio; alternativas
  documentadas no ADR (MET Norway, plano pago Open-Meteo).
- Logs: só status/fonte, nunca coordenadas, corpo ou dados de saúde.
- Export/delete incluem snapshots; reset apaga cache.

## 8. Ciência e limites do motor

- `R-PLAN-07` continua `LIMITED`; `+3%` é o extremo conservador da faixa
  documentada.
- `EV-ELY-2007` e `EV-MANTZIOS-2022` sustentam direção/magnitude; `EV-ACSM-2023`
  sustenta segurança/aclimatação, não pace.
- Nenhuma regra nova na P2-07a; nenhum bump de motor.
- Nenhuma alteração em `TrainingLoadEngine`, `ReadinessCalculator`,
  `WeeklyPlanGenerator` ou no plano persistido.
- Clima não reduz confiança por ausência; o `HOT` confirmado continua com o
  downgrade atual.
- WBGT fica fora do v1; não inventar fórmula.
- Qualidade do ar, chuva/vento e raio ficam fora; se entrarem, exigem ADR
  próprio.

## 9. Fatias de implementação

### P2-07a — contexto + pré-preenchimento

#### A1. Catálogo de cidades e coordenadas — concluída em 04/12/2026

- Criar `CityCatalog` em `core:model` com nome, latitude e longitude das 19
  cidades atuais.
- Substituir `AVAILABLE_CITIES` em `OnboardingScreen` pelo catálogo.
- `OnboardingForm.toProfile` preenche `latitude`/`longitude` pelo catálogo.
- Resolver perfis legados por nome no `WeatherRepository`.
- Testes: catálogo único/ válido, Natal, cidade desconhecida, onboarding
  persiste coordenadas, edição preserva coordenadas.
- Aceite: nenhum campo visual novo; cidade sem coordenada não chama rede.

#### A2. Modelo, DAO e migração v24 — concluída em 04/12/2026

- `WeatherSnapshot`, `WeatherForecast`, `WeatherHeat`, `WeatherSource` em
  `core:model`.
- `WeatherSnapshotEntity`/`WeatherSnapshotDao` em `core:data`.
- Migração 23→24 cria `weather_snapshots`; sem backfill; sem perda.
- Teste de migração em `MeuCoachDatabaseMigrationTest`.
- Aceite: schema exportado `24.json`; cadeia 1→24 verde.

#### A3. Cliente Open-Meteo — concluída em 05/12/2026

- `WeatherApi` + `OpenMeteoClient` em `core:data/weather`.
- Query do §4.4; User-Agent; timeout; parser org.json.
- Tratar campos ausentes como `null`; erro como `WeatherUnavailable`.
- Fixture sintética `open-meteo-forecast.json` em testes; sem rede no CI.
- Testes: query/headers, parse, epoch/fuso, arrays ausentes, 4xx/5xx, JSON
  inválido, exceção sem coordenadas.

#### A4. Repositório e cache — concluída em 05/12/2026

- `WeatherRepository` com cache-first, TTL 3 h, stale 6 h para pré-preencher,
  24 h para contexto.
- `locationKey` com 2 casas; mudança de cidade/fuso invalida a chave.
- `clear()` no opt-out/reset; expurgo de 90 dias.
- Testes: opt-in off não chama API; cache hit; TTL; stale; upsert; cidade
  desconhecida; falha de rede; sem main thread.

#### A5. Opt-in no Perfil/Dados — concluída em 05/12/2026

- Toggle default off, cidade obrigatória, copy do §6.3.
- Estado ligado/desligado; desligar apaga cache.
- Testes de ViewModel e UI; TalkBack; 48 dp.
- Aceite: com opt-in off, nenhuma chamada (teste com fake que falha se chamado).

#### A6. Card do Hoje — concluída em 05/12/2026

- Separar `cityLabel` e `weather`; remover o sol fixo da cidade.
- Estados `Disabled/Loading/Available/Stale/Unavailable`; sem número falso.
- Atribuição e content description.
- Testes de ViewModel/UI; goldens dark/light/stale.
- Aceite: o card nunca mostra `0`/temperatura inventada; o layout não quebra
  com 200% de fonte.
- Implementação: `TodayWeatherUi`/`TodayWeatherState` no app; `cached()` antes
  de `refresh()`, opt-in observado em tempo real e virada do dia; card `INSET`
  com hora-alvo, coleta, fonte e aviso de cache >3 h; TalkBack em uma frase;
  goldens `today-weather-{dark,light,stale-dark,narrow-200-dark}`.

#### A7. Pré-preenchimento do check-in — concluída em 05/12/2026

- `CheckInViewModel` recebe `WeatherHeat`/hora/fonte.
- Pré-preencher só sem check-in salvo e com idade ≤ 6 h.
- Valor salvo do usuário vence; override persiste.
- Legenda do §6.2; não alterar os outros campos.
- Testes: sem check-in + HOT; com check-in salvo; override; NONE/UNKNOWN;
  offline; recomposição não reaplica.
- Aceite: o check-in continua funcionando sem clima.
- Implementação: `HeatHint`/`HeatHintSource` com `WeatherHeatHintSource`, que
  lê só o cache (`cached()`, nunca a rede); opt-in off, cidade ausente, cache
  vazio/velho ou erro viram `null`. Só `HOT` liga o switch; o valor salvo de hoje
  e o override do usuário vencem, e o override é lembrado por data para uma
  recomposição/reload não reaplicar a previsão. A legenda nomeia a hora da
  previsão e a fonte e some no primeiro toque no switch ou no save. Testes
  `CheckInViewModelTest` (+8), `WeatherHeatHintSourceTest` (7),
  `CheckInScreenTest` (+2) e golden `checkin-heat-prefill-dark.png`.

#### A8. Fechamento da fatia — implementada no código/docs em 05/12/2026

- Atualizar `SPORTS_SCIENCE.md`, `PRD`, `ROADMAP`, `DATA_MODEL`,
  `ARCHITECTURE`, `TESTING`, `PROGRESS`, `GLOSSARY` se necessário.
- Rodar `./gradlew check`, `spotlessCheck`, `koverVerify`, migração e testes de
  UI; sem dados reais.
- Confirmar que `daily-prescription-v9`, `PrescriptionPolicy` e
  `DailyPrescriptionEngine` não mudaram.
- Aceite: todos os critérios do ADR §4/P2-07a verdes.
- Implementação: `UserDataRepository.exportJson()` inclui `weatherSnapshots`
  com `locationKey`, `validAt`/`fetchedAt` em ISO, valores possíveis como
  número ou `null`, `source` e `timezone`; `UserDataRepositoryTest` cobre a
  exportação, campos ausentes e o reset. Docs de ciência/PRD/arquitetura/modelo
  de dados/testes/glossário/roadmap atualizados. O APK debug foi instalado e
  aberto no aparelho do usuário 0 sem crash; a validação interativa do fluxo
  (opt-in, offline, prefill e override) continua pendente porque o check-in do
  dia já estava salvo.

### P2-07b — sinal automático (B1–B4 implementadas em 05/12/2026; B5–B6 pendentes)

- B1: `HeatSignal`/`HeatPolicy` puros no domínio. **Concluída:** `HeatSource`,
  `HeatSignal` e `HeatPolicy.resolve` (autorreporte vence; forecast sem
  check-in; `UNKNOWN` vira ausência; esteira suprime só o forecast); testes de
  invariantes e precedência.
- B2: `DailyPrescriptionInput` + engine `daily-prescription-v10`; hash na
  classificação; precedência. **Concluída:** input recebe `heatSignal`,
  `heatLevel` é derivado de `effectiveLevel`; hash inclui só `NONE`/`HOT`;
  forecast `HOT` gera os mesmos alvos/hash do autorreporte e refresh que mantém
  a classe não cria versão. Rationale distingue “Calor previsto” de “Calor
  informado”.
- B3: proveniência persistida. **Concluída:** `DailyPrescription.appliedHeat`
  + colunas nullable `heatSource`/`heatValidAtEpochSec`/`heatFetchedAtEpochSec`/
  `heatTemperatureC`/`heatDewPointC` em `daily_prescriptions` (schema v25,
  migração 24→25, sem backfill); export inclui os campos; round-trip e
  normalização de linha corrompida testados.
- B4: rationale/fonte e override de esteira. **Concluída:** `TodayWeatherState`
  entrega card + `HeatSignal` da mesma leitura (cache ≤6 h); `TodayViewModel` e
  `RefreshTodayPrescription` aplicam `HeatPolicy` (check-in vence, refresh usa
  só cache); rationale cita “Open-Meteo” e a hora, explicação lista “Calor
  previsto (Open-Meteo)”; override de esteira por data em
  `TreadmillHeatOverrideStore`, ação no card do clima e limpeza no reset.
- B5: testes de precedência, hash estável para mudanças que não alteram a
  classe, versão, esteira e ausência de dupla contagem. **Concluída:** além de
  precedência/hash/versão, a fatia cobre forecast no Hoje/refresh, override de
  esteira ida/volta, proveniência e ausência de dupla contagem; `check`,
  `spotless`, `kover` e goldens do Hoje verdes.
- B6: docs/gates. **Concluída:** ADR 0079/0080, DATA_MODEL, ARCHITECTURE,
  TESTING, PROGRESS, ROADMAP, SPORTS_SCIENCE e este plano atualizados; falta só
  a validação interativa no aparelho.

### P2-07c — calibração histórica (depois da P2-07b)

- C1: cliente Open-Meteo Historical + fixture.
- C2: calculadora descritiva de resposta ao calor (pace/FC), com confiança.
- C3: fato read-only no `CoachFactPack`.
- C4: UI de leitura (Tendências/Coach), sem fator automático.
- C5: testes/docs.

## 10. Matriz de testes

| Área | Testes |
|---|---|
| Cidade | `CityCatalogTest`, onboarding persiste coordenadas, legado por nome |
| Clima/domínio | `WeatherHeatTest` (26,0/26,1; 20,0/20,1; null; negativos) |
| Cliente | fixture, query/headers, epoch/fuso, campos ausentes, 4xx/5xx, JSON inválido |
| Cache | opt-in off, hit, TTL, stale, upsert, mudança de cidade, expurgo |
| Migração | 23→24, schema 24, sem backfill |
| Hoje | estados, sem número falso, atribuição, 200% fonte |
| Check-in | pré-preenchimento, salvo vence, override, offline, outros campos |
| Privacidade | sem rede off, coordenadas 2 casas, sem GPS, sem log de coords |
| Acessibilidade | TalkBack, content description, 48 dp, contraste |
| Regressão | motor/prescrição idênticos; goldens existentes sem drift |

Sem rede real no CI. Fixtures sintéticas; nenhum dado de saúde real.

## 11. Rollout

- O opt-in é o feature flag: sem ele, o comportamento atual permanece.
- P2-07a entra em debug e é validada no aparelho do usuário 0 antes de qualquer
  release.
- Não ligar por padrão em atualização; não pedir localização.
- Se o app for monetizado, pausar release e migrar o provedor/plano.
- P2-07b/c só depois de evidência de uso e validação da P2-07a.

## 12. Definição de pronto (P2-07a)

- [ ] `assembleDebug` e `check` verdes.
- [ ] `spotlessCheck`, `koverVerify` e detekt verdes.
- [ ] Migração 23→24 testada; sem `fallbackToDestructiveMigration`.
- [ ] Testes de rede/cache/UI/privacidade verdes; sem dados reais.
- [ ] Docs atualizados; `PROGRESS.md` com a sessão.
- [ ] Nenhum TODO crítico escondido.
- [ ] Validação no aparelho: opt-in off/on, offline, pré-preenchimento,
      override, troca de cidade e virada de dia.

## 13. Questões abertas (decidir na fatia)

1. Mostrar ponto de orvalho no card compacto ou só no detalhe/"por quê"?
   **Decidido:** card com T e sensação; o “Por quê?” mostra T e ponto de orvalho
   aplicados (ex.: “Calor previsto (Open-Meteo) · 31 °C, orvalho 23 °C”).
2. O card do Hoje deve ter link para "por que o pace mudou?" na P2-07a?
   Proposta: não; o rationale atual já explica o calor.
3. Formato exato da proveniência na P2-07b: colunas nullable em
   `daily_prescriptions` ou tabela de junção? **Decidido na B3:** colunas
   nullable em `daily_prescriptions` (schema v25), com `appliedHeat` no
   domínio e leitura tolerante a linha parcial.
4. Retenção de 90 dias é suficiente para a P2-07c? Se não, o histórico pode
   usar a API histórica e guardar só o derivado.
5. O Coach cita clima na P2-07b ou só na P2-07c? Proposta: P2-07c, quando o
   fato histórico tiver confiança.

## 14. Referências

- ADR 0079 (`docs/adr/0079-weather-context.md`).
- `docs/SPORTS_SCIENCE.md` §8.9, §13, §16.4.
- `docs/archive/PRD_COACH_CORRIDA.md` FR-017/BL-031.
- `docs/ROADMAP.md` P2-07.
- `docs/ARCHITECTURE.md` §6/§12.
- `docs/DATA_MODEL.md` §3.6/§3.8.
- Open-Meteo: https://open-meteo.com/en/docs e
  https://open-meteo.com/en/terms
- Ely 2007, Mantzios 2022 e ACSM 2023 (ver ADR 0079 §6).
