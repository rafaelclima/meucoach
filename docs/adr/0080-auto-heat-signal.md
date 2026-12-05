# ADR 0080 — Sinal automático de calor no motor

**Status:** Aceito em 05/12/2026; B1+B2 implementadas (domínio `HeatSignal`/`HeatPolicy`, `DailyPrescriptionInput` e `daily-prescription-v10`). B3 (persistência da proveniência) e B4 (override de esteira/UI) pendentes.
**Data:** 2026-12-05
**Escopo:** `core:domain` (sinal, política, input e motor), `app` (mapeamento do check-in para o sinal). Sem schema, sem UI nova, sem migração e sem payload do Coach na B1+B2.
**Relacionados:** ADR 0004 (motor determinístico), ADR 0023 (plano × prescrição), ADR 0030 (autoridade do dia), ADR 0037 (recuperação pós-prova), ADR 0044 (gate do dia), ADR 0048 (schema/upgrade), ADR 0079 (clima como contexto; P2-07a..c).
**Plano técnico:** `docs/PLANO_P2_07_CLIMA.md` §9 (B1–B6).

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
Nada entra em `TrainingLoadEngine`, `ReadinessCalculator`, volume, qualidade
ou plano. O clima não é somado duas vezes (uma como sinal e outra como carga).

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

Na B1+B2 a proveniência fica no sinal e o rationale já distingue
“Calor previsto” de “Calor informado”. A persistência dos valores aplicados
(B3) e o override explícito de esteira/UI (B4) ficam para as próximas fatias;
até lá, nenhuma coluna nova e nenhuma migração.

## 3. Consequências

- O motor continua determinístico e auditável; a IA não participa.
- O check-in salvo mantém a autoridade do atleta, inclusive quando diz `NONE`.
- A previsão só muda a decisão quando muda a classe; refresh de valores não
  invalida a prescrição do dia.
- B3 precisará persistir `source`/horários/valores aplicados (schema v25 ou
  estrutura equivalente) e B4 precisará do override de esteira antes de a UI
  mostrar a origem do ajuste.
- Nenhuma dependência nova.

## 4. Testes da B1+B2

- `HeatSignalTest`: construção, invariantes, `NONE`, autorreporte, forecast e
  `UNKNOWN`.
- `HeatPolicy`: autorreporte `HOT`/`NONE` vence forecast; sem check-in o
  forecast `HOT` preenche; `UNKNOWN` vira ausência.
- `DailyPrescriptionEngineTest`: forecast `HOT` produz os mesmos alvos/hash do
  autorreporte; refresh que mantém a classe não muda o hash; forecast `NONE`
  não aplica calor; autorreporte `NONE` vence forecast `HOT`.
- Versão do motor atualizada para `daily-prescription-v10`.
