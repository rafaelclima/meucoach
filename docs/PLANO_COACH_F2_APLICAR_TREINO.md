# Plano técnico — F2: Como aplicar o treino

**Versão:** 0.3 · **Data:** 05/12/2026 · **Status:** F2a, F2b e F2c concluídas no código e nos testes funcionais; 200%/TalkBack/goldens da F2c adiados por decisão do usuário 0; F2d pendente
**Fonte de verdade:** `docs/adr/0081-coach-apply-workout.md` + código
**Escopo:** briefing do dia + prescrição + alvos + referência da última corrida
do mesmo tipo + dicas de execução dentro da estrutura prescrita. Sem schema,
sem motor, sem ciência e sem nova categoria de consentimento.

---

## 1. Objetivo

Fazer o pedido abaixo funcionar de ponta a ponta, com o card determinístico
antes da rede:

> “Como aplico o treino de hoje?”

A resposta deve conter:

1. **Card determinístico** com título, tipo, duração, alvos, estrutura em
   ordem, “como executar”, “se apertar”, motivo e confiança.
2. **Narrativa de treinador** em cima desses fatos: como executar, o que
   observar e o que fazer se apertar.
3. **Referência opcional** da última corrida do mesmo tipo, rotulada como
   executada, nunca como alvo.
4. **Fallback determinístico** se a IA falhar: o card continua na tela.
5. **Nenhuma mudança de plano**: ajuste abre o fluxo existente de
   replanejamento, com confirmação e undo.

A F2 cobre **hoje**. Dia futuro continua no `CHAT` atual (planejado, sem alvos);
dia passado, descanso ou sem prescrição respondem localmente.

---

## 2. Decisões fechadas (05/12/2026)

- Escopo: hoje + CTA proativo “Como aplicar” no card do próximo treino.
- Contrato: novo `CoachAnswerMode.APPLY`, separado de `ANALYSIS`.
- Comparação: última corrida vinculada do **mesmo tipo**, até 28 dias; sem
  referência, o card declara a ausência.
- F1d (eval/S24 da análise da corrida) continua aberta e não bloqueia a F2.

---

## 3. Fluxo

```text
"como aplico o treino de hoje?"
        │
        ▼
FreeInputParser → ASK_HOW_TO_RUN (slots de hoje)
        │
        ▼
CoachViewModel.route
        │
        ├── hoje + prescrição não-descanso → CoachApplyWorkoutCoordinator
        │     ├── CoachTodayWorkoutSource (somente leitura)
        │     │     ├── DailyPrescription de hoje
        │     │     ├── SessionBriefingEngine
        │     │     ├── última corrida vinculada do mesmo tipo (≤ 28 dias)
        │     │     └── TimeProvider
        │     ├── CoachApplyWorkoutPackBuilder (puro)
        │     ├── CoachFreeAnswerPrompt(mode = APPLY, intent = ASK_HOW_TO_RUN)
        │     ├── CoachResponseValidator.validateWithFacts(mode = APPLY)
        │     └── CoachApplyWorkoutCard
        │           ├── narrativa validada ou fallback howToRun + ifHard
        │           ├── alvos e estrutura do briefing
        │           ├── referência executada (quando existir)
        │           ├── "Dados usados"
        │           └── ações: Ver no Hoje · Analisar última corrida
        │
        └── futuro/passado/descanso → caminho atual (local ou CHAT)
```

---

## 4. Domínio (F2a — concluída)

Arquivos:

- `core/domain/.../coach/CoachFactPack.kt`
  - `CoachAnswerMode.APPLY`;
  - `CoachFactNumbers.decimals`.
- `core/domain/.../coach/CoachApplyWorkoutPackBuilder.kt`
  - `CoachApplyReference`;
  - pacote `DAILY_PRESCRIPTION` com ID
    `prescription:{data}:{briefingEngineVersion}`.
- `core/domain/.../coach/FreeInputParser.kt`
  - “como aplico/aplicar/executo/executar/encaro/encarar” e variações com
    treino/sessão/corrida caem em `ASK_HOW_TO_RUN`.
- `core/domain/.../coach/CoachResponseValidator.kt`
  - `validateWithFacts(..., mode)` aceita `APPLY`;
  - `APPLY` compartilha forma/limites/guardas da análise;
  - `citedAllowList` inclui `decimals`.
- `core/domain/.../coach/CoachFreeAnswerPrompt.kt`
  - qualquer modo estruturado exige ao menos um pack.

Texto do pack (ordem fixa):

```text
BRIEFING DO DIA: terça-feira · forte · 40 min.
PRESCRIÇÃO: Intervalado.
ALVOS: ritmo entre 6:00 e 6:30 por km · FC 140–160 bpm · distância 4,8 km ·
       esforço percebido 6/10.
ESTRUTURA (executar nesta ordem):
- Aqueça 10 min em ritmo leve.
- Faça 5 × 3 min ...
COMO EXECUTAR: ...
SE APERTAR: ...
MOTIVO DO DIA: ...
CONFIANÇA: média.
REFERÊNCIA (ÚLTIMA CORRIDA DO MESMO TIPO): terça · 4,8 km · 30 min ·
    pace médio 6:15/km · FC média 152 bpm · RPE 5.
DADOS AUSENTES: ...
```

Regras:

- todo número impresso entra em `CoachFactNumbers` (inclusive decimais);
- datas usam dia da semana, nunca `dd/MM` ou ISO;
- sem nome, GPS, arquivo bruto, device ou samples;
- descanso: sem alvos, estrutura ou referência.

---

## 5. Dados e app (F2b)

### 5.1 Fonte

Nova interface em `app/coach`:

```kotlin
interface CoachTodayWorkoutSource {
    suspend fun load(): CoachTodayWorkoutData?
}

data class CoachTodayWorkoutData(
    val today: LocalDate,
    val prescription: DailyPrescription,
    val briefing: SessionBriefing,
    val reference: CoachApplyReference?,
    val sessionStatus: SessionStatus?,
)
```

Implementação **Implementação F2b:** `RoomCoachTodayWorkoutSource` usa `CoachNextSource` para
prescrição/sessão, `SessionBriefingEngine` para o briefing e varre as últimas
5 semanas do `TrainingPlanRepository` para a referência. Só entram sessões
`DONE`/`CLOSED` de corrida/esteira vinculadas, do mesmo tipo, dentro de 28 dias.

`RoomCoachTodayWorkoutSource`:

- `DailyPrescriptionRepository.getLatest(today)` (ou `GetTodayDecision` quando
  a decisão do dia precisa existir);
- `SessionBriefingEngine().brief(prescription, sessionStatus)`;
- `ActivityRepository.listActivitySummaries()` + `openActivity` somente para
  escolher a referência;
- vínculo com a sessão via `GetSessionComparison`/`TrainingPlanRepository`;
- RPE da referência via `SessionExecutionRepository.getForActivity(id)`;
- `TimeProvider` para hoje/fuso.

Seleção da referência:

1. considerar só corrida/esteira com sessão vinculada;
2. mesmo `WorkoutType` da prescrição;
3. mais recente dentro de 28 dias;
4. corrida livre ou tipo diferente não entram;
5. sem referência → `null`.

Privacidade:

- só derivados (distância, duração, pace, FC, RPE);
- nada de GPS, nome, arquivo, device ou timestamp UTC;
- consentimento v4 já cobre o payload.

### 5.2 Fluxo

`CoachApplyWorkoutFlow` (espelha `CoachRunAnalysisFlow`):

- carrega `CoachTodayWorkoutSource.load()`;
- `null` → resposta determinística “não encontrei a prescrição de hoje” com CTA
  para o Hoje;
- monta o pack e publica o card determinístico;
- sem consentimento → fallback `howToRun` + `ifHard`;
- com consentimento → `freeAnswer(mode = APPLY)`, valida com
  `validateWithFacts(..., mode = APPLY)` e publica/persiste só `ANSWER`
  válido;
- falha/rejeição → fallback efêmero, sem persistir.

Hash/cache:

```text
apply|{data}|{prescription.id}|{prescription.engineVersion}|
{briefing.engineVersion}|apply-workout-v1
```

- cache em memória por hash;
- dedupe por `(origin, inputsHash)`;
- revogar limpa card, thread e cache e bloqueia chamada em voo.

Roteamento no `CoachViewModel`:

- `ASK_HOW_TO_RUN` com alvo hoje e prescrição não-descanso → fluxo `APPLY`;
- descanso → resposta local atual;
- futuro/passado → caminho atual.

**Implementação F2b:** o fluxo vive em `CoachApplyWorkoutFlow` + coordinator,
com estado `Hidden/Loading/Ready/Error`; o roteamento no `CoachViewModel` exige
alvo hoje, prescrição não-descanso e sessão ainda não concluída. `CoachSources`
passou a agrupar a nova fonte.

### 5.3 Proxy

Novo `SYSTEM_APPLY_WORKOUT` quando `kind=free-answer` e `mode=APPLY`:

- responder só dos pacotes citados em `factsUsed`;
- separar ALVO (prescrição) de EXECUTADO (referência);
- não criar treino, bloco, aquecimento, pace ou carga;
- seções exatamente “Como executar”, “O que observar” e “Se apertar”;
- `suggestedAction` `NONE` ou `ADJUST_WEEK` (o app só abre o fluxo existente);
- 2.500 caracteres, 600 por seção, JSON válido;
- sem siglas/códigos internos, diagnóstico, nutrição ou musculação.

Testes do proxy:

- seleção do prompt por modo;
- DeepSeek/OpenRouter usam o prompt efetivo;
- legado `ANALYSIS`/`CHAT` intacto;
- contrato e limites no texto do prompt.

---

## 6. UI (F2c)

`CoachApplyWorkoutCard` anexado à thread, no mesmo idioma visual do card da F1:

- título “Como aplicar hoje” + dia;
- resumo da IA ou fallback;
- três seções: Como executar · O que observar · Se apertar;
- alvos (pace/FC/distância/RPE) e estrutura em lista ordenada;
- referência executada separada, quando existir;
- “Dados usados” expansível com `sourceLabel`;
- ações “Ver no Hoje” e “Analisar última corrida” (quando houver);
- estados: loading da narrativa com card determinístico já visível, pronto,
  fallback e erro com “Tentar de novo”;
- 200%/TalkBack/goldens adiados por decisão do usuário 0 (o card não usa
  `semantics` de acessibilidade nem layout específico de fonte grande nesta
  fatia; retomar antes do release).

CTA proativo:

- `CoachNextCard`/anexo do dia ganha “Como aplicar” só quando o dia é hoje e a
  prescrição não é descanso;
- o CTA chama o mesmo fluxo; não duplica estado nem chamada.

Goldens (adiados por decisão do usuário 0, junto com 200%/TalkBack):

- `coach-apply-workout-{dark,light,200-dark}.png`;
- revisar dark/light e 200% antes de commitar a fatia de acessibilidade.

---

## 7. Testes e gates

### 7.1 F2a (concluída)

- `CoachApplyWorkoutPackBuilderTest` (10);
- `CoachApplyValidatorTest` (9);
- `CoachFreeAnswerPromptTest` (+2);
- `FreeInputParserTest` (+2).

### 7.2 F2b (concluída)

- `RoomCoachTodayWorkoutSourceTest`: prescrição de hoje, briefing, descanso,
  referência do mesmo tipo, tipo diferente, corrida livre, janela de 28 dias,
  sem referência e privacidade do pack.
- `CoachApplyWorkoutFlowTest`: determinístico antes da rede, sem consentimento,
  cache, dedupe, falha, resposta inválida, revogação em voo e persistência só
  do válido.
- `CoachViewModelTest`: roteamento de hoje × futuro × descanso; CTA;
  `ASK_HOW_TO_RUN` continua funcionando no caminho antigo.
- `CoachApiTest`/proxy: `mode=APPLY`, prompt e parse.
- `CoachApplyWorkoutCardTest` (F2c): dados, seções, referência, “dados usados”,
  ações, loading/fallback/erro, descanso e ausência de referência — sem 200%
  nem TalkBack por decisão do usuário 0.
- `CoachApplyWorkoutScreenTest` (F2c): CTA “Como aplicar” visível em hoje e
  oculto em descanso/futuro; card na thread sem duplicar a resposta persistida.
- `CoachApplyWorkoutLabelsTest` (F2c): resumo, precedência dos alvos, linha da
  referência e seções determinísticas.

### 7.3 F2d

- 10 cenários de aplicação: fácil, longo, forte com estrutura, sem estrutura,
  sem alvos (RPE), com referência, sem referência, descanso, dia ajustado e
  prova (`CoachF2dEvalTest` A01–A10; teste escrito em 05/12/2026, execução com
  token pendente).
- 20 cenários gerais para não regredir: análise da corrida, semana, revisão,
  progresso, sessão, saúde, plano, recusa médica, small talk e follow-up
  (G01–G20, mesmos da F1d).
- Validação no S24 com token: CTA, card, narrativa, offline, revogação e
  esteira.

### 7.4 Gates

```bash
./gradlew :core:domain:test
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew check
./gradlew spotlessCheck
./gradlew koverVerify
./gradlew :app:verifyRoborazziDebug --tests '*CoachApplyWorkout*'
./gradlew -p infra/coach-proxy test
```

Sem dados reais no CI; sem `fallbackToDestructiveMigration`.

---

## 8. Fora da F2

- Alvos para dias futuros sem prescrição.
- Comparação entre duas corridas ou lista de corridas (F4).
- Guia do app (F3).
- Perguntas abertas com dois passes (F4).
- Sugerir/aplicar ajuste automático (F5).
- Persistir `factsUsed` no histórico.
- Samples brutos ou GPS no prompt.

---

## 9. Riscos e mitigação

| Risco | Mitigação |
|---|---|
| Modelo transforma alvo em executado | Card separa alvo × referência; prompt e validador reforçam |
| Modelo cria bloco ou aquecimento | Pack já traz a estrutura; prompt proíbe e o validador barra verbo de prescrição com número |
| Briefing ausente/descanso | ViewModel responde localmente; não chama o fluxo `APPLY` |
| Referência de tipo errado | Fonte filtra por `WorkoutType` vinculado; pack ignora mismatch |
| Latência | Card determinístico primeiro; 1 tentativa; cache; timeout atual |
| Custo | 1 por pedido explícito; CTA só com intenção do atleta; sem worker |
| Proxy antigo sem `APPLY` | Schema inválido cai no fallback determinístico |
| Regressão da F1 | `ANALYSIS` e prompt intactos; testes de regressão |

---

## 10. Ordem de implementação

1. **F2a — Domínio.** ✅ 05/12/2026.
2. **F2b — Fonte, fluxo e proxy.** ✅ 05/12/2026.
3. **F2c — Card, CTA e testes funcionais.** ✅ 05/12/2026 (200%/TalkBack/goldens adiados por decisão do usuário 0).
4. **F2d — Eval e aparelho.**
