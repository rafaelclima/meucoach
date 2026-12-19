# ADR 0080 — Sinal automático de calor no motor

**Status:** Aceito em 05/12/2026; B1–B6 implementadas (domínio `HeatSignal`/`HeatPolicy`, `DailyPrescriptionInput`, `daily-prescription-v10`, schema v25, forecast no Hoje/refresh, override de esteira, testes e docs). A UI do override foi ajustada em 16/12/2026 (UX-HOJE-21): switch explícito no card “Treino de hoje”, fora do card de clima. Resta a validação interativa no aparelho.
**Data:** 2026-12-05
**Escopo:** `core:domain` (sinal, política, input e motor), `core:data` (schema v25 e
persistência da proveniência), `app` (forecast no Hoje/refresh, rationale/fonte e
override de esteira). Sem mudança em carga, prontidão, volume, plano ou payload
do Coach.
**Relacionados:** ADR 0004 (motor determinístico), ADR 0023 (plano × prescrição), ADR 0030 (autoridade do dia), ADR 0037 (recuperação pós-prova), ADR 0044 (gate do dia), ADR 0048 (schema/upgrade), ADR 0079 (clima como contexto; P2-07a..c).
**Plano técnico:** `docs/archive/PLANO_P2_07_CLIMA.md` §9 (B1–B6).

---

## 1. Contexto

A P2-07a já leva o clima para o app, mas só como contexto visual e
pré-preenchimento do check-in. O motor continua lendo apenas `HeatLevel` salvo:
sem check-in, ele recebe `NONE` e não aplica `R-PLAN-07`, mesmo quando a
previsão da cidade indica calor no horário do treino.

O ADR 0079 §2.3 já fixou a direção da P2-07b: o forecast pode alimentar o motor
quando não há autorreporte, com fonte/proveniência, sem dupla contagem e sem
entrar em carga, prontidão, volume ou qualidade. Falta transformar isso em um
contrato de domínio e bumpar a versão do motor.

## 2. Decisão

### 2.1 `HeatSignal` é o único canal de calor no motor

`HeatSignal` carrega:

- `level`: `WeatherHeat` (`NONE`/`HOT`/`UNKNOWN`);
- `source`: `SELF_REPORT`, `FORECAST` ou `NONE`;
- `validAtEpochSec`/`fetchedAtEpochSec` e `temperatureC`/`dewPointC` como
  proveniência do forecast.

`UNKNOWN` pode existir no sinal, mas `HeatPolicy` o normaliza para ausência
antes do motor. O motor expõe apenas `HeatLevel` (`NONE`/`HOT`) via
`HeatSignal.effectiveLevel`; `DailyPrescriptionInput.heatLevel` passa a ser uma
propriedade calculada, não um campo independente.

### 2.2 Precedência

1. Check-in salvo (inclusive `NONE`) é `SELF_REPORT` e vence a previsão.
2. Sem check-in, um `FORECAST` `HOT` preenche o sinal.
3. Sem check-in e sem forecast válido, o dia segue `NONE`.
4. `FORECAST` `UNKNOWN` não aplica calor e não vira `NONE` de autorreporte.

### 2.3 Ajuste idêntico ao autorreporte

`HOT` vindo de `FORECAST` aplica exatamente o mesmo caminho da P2-07a:
`R-PLAN-07`, `+3%` no pace, `+1` RPE sem pace, redução de um nível de
confiança, `EV-ELY-2007` e alternativa de esteira quando `treadmillAccess`.
A distância alvo (`distanceKm`) é derivada do pace já ajustado e arredondada
a 0,1 km; sem pace, a sessão segue em RPE e sem distância.
Nada entra em `TrainingLoadEngine`, `ReadinessCalculator`, volume, qualidade
ou plano. O clima não é somado duas vezes (uma como sinal e outra como carga).

Se a modalidade conhecida for esteira, o ajuste outdoor não deve ser aplicado.
Como o app não sabe a modalidade antes da corrida, o Hoje oferece um override
explícito por data no card "Treino de hoje" — switch "Correr na esteira hoje",
com contexto, estado e consequência visíveis ao lado dos alvos que muda
(UX-HOJE-21) — quando o perfil tem acesso e a previsão é `HOT` sem check-in
salvo. O override suprime apenas o `FORECAST`; o autorreporte continua vencendo,
porque é a resposta explícita do atleta. A escolha vive em `SharedPreferences`
(`TreadmillHeatOverrideStore`), expira por data e é limpa no reset.

### 2.4 Hash pela classificação

O `inputsHash` inclui `heat=<NONE|HOT>`, **não** a fonte nem os valores brutos.
Assim:

- atualizar a previsão de 31 °C para 33 °C mantendo `HOT` não cria nova versão;
- `SELF_REPORT HOT` e `FORECAST HOT` produzem o mesmo hash e os mesmos alvos;
- `NONE ↔ HOT` muda o hash e cria uma nova versão da prescrição.

A versão do motor sobe para `daily-prescription-v10` para que prescrições v9
persistidas sejam superadas pelo fluxo normal de `GetTodayPrescription`, nunca
sobrescritas.

### 2.5 Proveniência e rationale

`DailyPrescription.appliedHeat` guarda o `HeatSignal` efetivamente aplicado
(inclusive `FORECAST` com `validAt`/`fetchedAt`, temperatura e ponto de
orvalho) e é `null` quando não houve ajuste. A origem e os valores brutos não
entram no `inputsHash`, então atualizar a previsão sem mudar a classe não cria
versão e a proveniência persistida continua sendo a do snapshot que decidiu o
dia. O rationale nomeia a fonte e a hora da previsão (“Calor previsto
(Open-Meteo, 18h)”) ou o check-in, e o card do Hoje expõe “Calor previsto
(Open-Meteo)” na explicação, com a temperatura e o ponto de orvalho aplicados
quando existem (“31 °C, orvalho 23 °C”), sem inventar zero para valor ausente.

O schema v25 adiciona cinco colunas nullable em `daily_prescriptions`
(`heatSource`, `heatValidAtEpochSec`, `heatFetchedAtEpochSec`,
`heatTemperatureC`, `heatDewPointC`). Linhas anteriores ficam `NULL`; a
migração não inventa fonte nem valores. Linhas corrompidas ou com proveniência
parcial são lidas como “sem ajuste”, nunca derrubam a prescrição.

### 2.6 Forecast no Hoje e no refresh

`TodayWeatherState` lê `cached()` e depois `refresh()` uma única vez
(`StateFlow` compartilhado) e entrega o card e um `HeatSignal` da mesma hora.
Só uma previsão com idade ≤ 6 h (mesma janela do pré-preenchimento do check-in)
pode entrar no motor; cache visual de até 24 h continua só como contexto. O
`RefreshTodayPrescription` usa apenas `cached()`, nunca chama a rede em
background, e aplica a mesma precedência do `HeatPolicy`.

## 3. Consequências

- O motor continua determinístico e auditável; a IA não participa.
- O check-in salvo mantém a autoridade do atleta, inclusive quando diz `NONE`.
- A previsão só muda a decisão quando muda a classe; refresh de valores não
  invalida a prescrição do dia.
- A proveniência aplicada é persistida e exportada, permitindo explicar o
  ajuste depois; linhas legadas ficam sem fonte e não são reescritas.
- O override de esteira é explícito, por data, e não altera o check-in.
- Nenhuma dependência nova.

## 4. Testes da B1–B4

- `HeatSignalTest`: construção, invariantes, `NONE`, autorreporte, forecast,
  `UNKNOWN`, precedência e override de esteira (inclusive autorreporte vencendo).
- `HeatPolicy`: autorreporte `HOT`/`NONE` vence forecast; sem check-in o
  forecast `HOT` preenche; `UNKNOWN` vira ausência; esteira suprime só o
  forecast.
- `DailyPrescriptionEngineTest`: forecast `HOT` produz os mesmos alvos/hash do
  autorreporte; refresh que mantém a classe não muda o hash; forecast `NONE`
  não aplica calor; autorreporte `NONE` vence forecast `HOT`; `appliedHeat`
  persiste fonte/valores só quando há ajuste; rationale cita Open-Meteo.
- `DailyPrescriptionRepositoryTest` + migração 24→25: round-trip da
  proveniência, colunas nulas no legado e ausência de backfill.
- `WeatherHeatSignalTest`: `HOT`/`NONE` preservam hora e valores; cache > 6 h,
  `UNKNOWN` e hora ausente não entram; `TodayViewModelPersistTest` cobre
  forecast no Hoje, check-in `NONE` vencendo e override de esteira ida/volta;
  `TodayPrescriptionSyncTest` cobre o refresh em background.
- Versão do motor permanece `daily-prescription-v10`; schema v25.
