# ADR 0111 — Nota de aderência ao treino do dia em estrelas, derivada em leitura

**Status:** Aceito em 28/12/2026 pelo usuário 0 (decisões da feature aprovadas pelo
arquiteto-chefe) — Fatias 0–1: este ADR, `R-FEEDBACK-02` e o cálculo puro em
`core:domain`; a exibição na UI é uma fatia posterior.
**Data:** 2026-12-28
**Escopo:** nota de aderência (1–5 estrelas) derivada da comparação
planejado × executado do dia; sem persistência, sem schema novo (Room continua v36),
sem mudança de motor, carga ou plano.
**Emenda explícita:** `docs/adr/0033-planned-vs-executed-comparison.md` §3 — a
comparação continua descritiva; a nota é uma leitura separada, posterior e
explicitamente de produto, que nunca reescreve os vereditos do ADR 0033.
**Relacionado:** ADR 0033, ADR 0085 (`R-MOD-01`), ADR 0102 (`R-ACT-01`),
ADR 0107 (RPE/nota do usuário em corrida importada, somente leitura),
`docs/SPORTS_SCIENCE.md` §14 (`R-FEEDBACK-01`, `R-FEEDBACK-02`).

---

## 1. Contexto

O ADR 0033 entregou a comparação determinística planejado × executado e decidiu,
deliberadamente, que ela **descreve sem julgar**: nenhuma qualidade, nenhum
“treino perdido”, nenhum streak. A comparação, porém, é só números e direção
(`WITHIN`/`ABOVE`/`BELOW`); o usuário 0 pede um fechamento positivo e legível do
treino — uma nota — desde que ela não vire julgamento fisiológico nem
combustível para o motor.

Decisões já aprovadas para esta feature:

- a nota é **aderência determinística à prescrição do dia** (o que foi pedido ×
  o que foi executado), nunca qualidade fisiológica, desempenho ou esforço em si;
- é **derivada em leitura**, sem persistir nada (Room continua v36);
- **nunca** alimenta carga, plano, prescrição ou qualquer número do motor;
- sem culpa, sem streak e sem comparação entre semanas;
- treino livre e evidência manual declarada **não recebem nota** na v1
  (execução guiada elegível desde a emenda §2.5).

## 2. Decisão

### 2.1 Nova leitura sobre a comparação existente

`WorkoutFeedbackCalculator` (puro, em `core:domain/.../feedback`) recebe o
`ComparisonPlan` já existente (ADR 0033, sem plano paralelo), um
`ExecutedWorkout` reduzido ao que a comparação mede e as `ActivityInsight`s
`R-ACT-01` já calculadas, e devolve `WorkoutFeedback` com:

- `stars` (`WorkoutStars` 1..5) **ou** `notGradedReason` — exatamente um dos dois;
- o placar por dimensão (`WorkoutDimensionScore`), os motivos estruturados
  (`WorkoutFeedbackReason`, sem copy em pt-BR no domínio) e os tetos aplicados;
- `ruleId = "R-FEEDBACK-02"`, `evidenceIds`, `confidence` (derivada da confiança
  da comparação; ausência de sinal nunca subtrai ponto) e
  `engineVersion = "workout-feedback-v1"`.

`SessionComparisonCalculator` ganha um overload puro
`compare(plan, ExecutedWorkout)`; o overload atual por `ActivitySummary` delega
para ele, sem mudar nenhum veredito, tolerância ou confiança existentes.

### 2.2 Dimensões, pesos e bandas (`R-FEEDBACK-02`)

Pesos: `VOLUME = 2`, `TARGET_INTENSITY = 2`, `PERCEIVED_EFFORT = 1`,
`PACING_STABILITY = 1`, **renormalizados sobre as dimensões medidas** — dimensão
ausente é `NOT_MEASURED` e sai do denominador, nunca vale 0. Cada dimensão vale
0–2 pontos:

| Dimensão | Fonte (já calculada) | Pontos |
|---|---|---|
| `VOLUME` | % do plano: duração; distância só quando a duração prescrita é ausente | 90–110% → 2; 75–89% ou 111–120% → 1; fora → 0 |
| `TARGET_INTENSITY` | veredito do alvo primário (`TargetKind`): pace/FC/RPE; `MIXED` lê a FC (qualidade liderada por FC sem pace) | `WITHIN` → 2; `ABOVE`/`BELOW` → 1 |
| `PERCEIVED_EFFORT` | veredito de RPE, só quando o primário não é RPE | `WITHIN` → 2; fora → 1 |
| `PACING_STABILITY` | insight `R-ACT-01` presente e treino contínuo (fácil/longo ou qualidade contínua) | positivo → 2; neutro → 1; alerta → 0 |

Razão `pontos obtidos / máximo das dimensões medidas` → estrelas:
≥90% → 5; 75–89% → 4; 55–74% → 3; 35–54% → 2; <35% → 1. As bandas de volume
estendem as tolerâncias do ADR 0033 (10% em duração/distância, 1 ponto de RPE)
em anéis concêntricos de mesma família; nada além disso é afirmado.

### 2.3 Tetos de honestidade (pós-razão)

Tetos são aplicados por último e só aparecem nos motivos quando de fato limitam
a nota bruta:

| Condição | Teto |
|---|---|
| Algum alvo prescrito sem veredito (`unmeasuredTargets` não-vazio, com a clarificação abaixo) | 4★ |
| `QualityKind.INTERVALS` avaliado pelo pace agregado da sessão | 4★ |
| Intensidade primária `ABOVE` em treino fácil/longo | 3★ |
| Volume >120% com intensidade primária `ABOVE` | 2★ |

Clarificações e limites honestos:

- **Esteira com primário RPE (ADR 0085/R-MOD-01):** o pace de referência é
  deliberadamente suprimido pelo `SessionComparisonCalculator` nesse regime; ele
  **não** conta como “alvo não medido” para o teto de 4★. Sem essa leitura, um
  fácil perfeito na esteira nunca chegaria a 5★ por um alvo que o próprio plano
  não pediu para ser julgado. Todos os demais alvos ausentes (distância sem GPS,
  FC, RPE) continuam contando.
- **`qualityKind` não viaja no `ComparisonPlan`** (existe no `PlannedSession`;
  a prescrição diária não o carrega). Na v1 o `qualityKind` chega pelo
  `ExecutedWorkout` (construção direta ou parâmetro opcional das fábricas); até a
  fatia de UI fornecer esse dado a partir da sessão/plano, o teto de intervalado
  fica inativo em vez de ser inferido por heurística (título, tipo ou pace agregado
  chutado). Nenhuma heurística nova é fabricada para compensar.
- O teto volume+intensidade é mantido como garantia declarada mesmo quando, com
  as bandas atuais, a pontuação bruta já não passaria de 2★ — ele protege a
  leitura se pesos/bandas mudarem em versão futura do `workout-feedback-vN`.

### 2.4 Quando não há nota

`stars = null` com `notGradedReason`, por precedência:

| Motivo | Quando |
|---|---|
| `FREE_RUN_NO_TARGET` | sem plano vinculado (treino livre não inventa alvo, ADR 0033) |
| `NOT_A_COMPLETED_SESSION` | execução não concluída (marcador explícito no `ExecutedWorkout`; os registros existentes são sempre concluídos) |
| `MANUAL_EVIDENCE_V1` | fonte manual declarada — minutos declarados não recebem estrelas na v1 (guiada elegível, §2.5); feedback textual é fatia de UI posterior |
| `INSUFFICIENT_DIMENSIONS` | menos de 2 dimensões medidas |

### 2.5 Emenda (29/12/2026): execução guiada elegível

Decisão do arquiteto-chefe na fatia "celebração nos caminhos guiado/importação":
a execução `GUIDED` passa a receber a nota, porque o próprio app cronometrou a
duração líquida (pausas registradas) e o RPE é obrigatório — há leitura medida
de volume (duração) e de esforço (RPE), ainda que pace/FC de sessão importada
não existam; alvo prescrito não medido (ex.: FC) continua aplicando os tetos
de honestidade de §2.3. A evidência `MANUAL` ("fiz sem registro", minutos
declarados + RPE) continua `NOT_RATED` com `MANUAL_EVIDENCE_V1` na v1: os
minutos são declarados, não medidos. Nenhuma persistência nova (Room v36) e
`engineVersion` mantida em `workout-feedback-v1`: pesos, bandas, tetos,
dimensões e a confiança derivada da comparação não mudaram — só a elegibilidade
por fonte. Como a nota é derivada em leitura e nunca persistida, não há
snapshot antigo a invalidar; se um dia a nota for congelada, o bump de versão
acompanha essa fatia.

## 3. Alternativas rejeitadas

| Alternativa | Por que não |
|---|---|
| Persistir um snapshot da nota (Room v37) | Duplicaria um valor derivado de dados já persistidos, exigiria migração/export/reset/backfill e criaria uma segunda verdade que pode divergir quando prescrição ou evidência é corrigida. **Gatilho futuro para reavaliar:** somente se uma fatia de UI/agregação precisar mostrar notas sem ter plano+evidência+insights à mão em escala (ex.: média de aderência em listas longas) ou se a regra passar a exigir nota congelada do dia — aí, snapshot versionado com ADR próprio. |
| LLM gerar ou ajustar a nota | Viola o determinismo auditável (ADR 0033 §4, AGENTS §3): a mesma entrada daria notas diferentes, sem `ruleId`/evidência reproduzível. O Coach Livre continua fora desta leitura. |
| Estrelas tocáveis digitadas pelo usuário | Misturaria satisfação subjetiva com aderência ao plano. O registro subjetivo do usuário já existe e é somente leitura para carga/plano (RPE/nota do ADR 0107); uma nota digitada não é evidência de execução. |
| Calcular a nota na UI | A UI não calcula regra de treino (AGENTS §3.2): duplicaria bandas/pesos por tela, escaparia dos testes de domínio e divergiria entre detalhe e futuras listas. O cálculo vive puro no domínio; a UI só formata `WorkoutFeedback`. |
| Nota como qualidade/desempenho fisiológico | Não há evidência para transformar aderência em “treino bom/ruim”; um fácil mais rápido que a faixa é “acima do alvo”, não mérito — e continua punido pelos tetos, nunca premiado. |

## 4. Consequências

- **Domínio:** `WorkoutFeedback.kt` (`WorkoutStars`, `WorkoutDimension`,
  `DimensionStatus`, `NotGradedReason`, `WorkoutFeedbackReason`,
  `ExecutedWorkout`, `WorkoutDimensionScore`, `WorkoutFeedback`,
  `WorkoutFeedbackCalculator`) e o overload aditivo em
  `SessionComparisonCalculator`; `R-FEEDBACK-02` no `ExplanationCatalog`.
- **Ciência:** `R-FEEDBACK-02` em `SPORTS_SCIENCE.md` §14 como **LIMITED —
  convenção de produto**: as faixas de pace/FC e as tolerâncias herdadas são as
  de `R-FEEDBACK-01` (`EV-DANIELS-2014`, `EV-FRIEL-2018`, e `EV-ABBISS-2008`
  quando a estabilidade de ritmo entra); pesos, bandas e tetos são convenção
  desta feature, sem alegação fisiológica nova e sem `EV-*` inventado.
- **Dados:** nada persistido; Room v36, export/reset e o motor intactos. A nota
  não entra em carga, prontidão, revisão semanal nem no Coach Livre.
- **Limites conhecidos:** pace agregado de intervalado não lê os blocos (por isso
  o teto); médias de sessão escondem trechos fora do alvo (herdado do ADR 0033);
  `MIXED` é lido pela FC; o teto de intervalado depende de a fatia de UI fornecer
  o `qualityKind` (§2.3).

## 5. Testes

- `WorkoutFeedbackCalculatorTest`: fácil e longão perfeitos → 5★; intervalado
  agregado → teto de 4★; sem GPS e sem FC → teto de 4★ com renormalização sem
  perda de pontos; excedeu o prescrito → ≤2★; volume <50% → ≤3★; intensidade
  acima em fácil → teto de 3★; esteira com primário RPE → pace ignorado e 5★
  possível; volume por distância quando não há duração prescrita; treino livre,
  manual, não concluído e <2 dimensões → sem nota com o motivo correto; guiado
  com duração/RPE dentro do plano → nota (emenda §2.5; teto de 4★ quando alvo
  prescrito não medido, 5★ sob prescrição só-RPE perfeita);
  ausência de insight de ritmo nunca derruba as estrelas de um treino perfeito;
  determinismo; equivalência do novo overload de comparação com o atual; e
  propriedades com seed fixa (faixa 1..5 ou sem nota, teto de excesso, remover um
  alerta de ritmo nunca reduz as estrelas).

## 6. Referências

- `docs/adr/0033-planned-vs-executed-comparison.md` (§3 emendado por este ADR)
- `docs/SPORTS_SCIENCE.md` §14 (`R-FEEDBACK-01`, `R-FEEDBACK-02`, `R-ACT-01`)
- `core/domain/.../feedback/SessionComparison.kt`, `WorkoutFeedback.kt`
- `core/domain/.../insights/ActivityInsightsCalculator.kt` (tons de `R-ACT-01`)
