# Plano técnico — Coach com leitura ampliada

**Versão:** 0.5 · **Data:** 05/12/2026 · **Status:** F1 encerrada (F1a–F1d concluídas); próxima fatia é a F2 (Como aplicar o treino)
**Fonte de verdade:** `docs/adr/0078-coach-read-only-data-and-open-voice.md` + código
**Escopo da F1:** análise da última corrida com card determinístico, narrativa de IA,
consentimento v4 e números verificados. Sem schema, sem motor, sem ciência.

---

## 1. Objetivo da F1

Fazer o pedido abaixo funcionar de ponta a ponta, com dados reais e sem perder a
autoridade do motor:

> “Analise minha última corrida.”

A resposta deve conter:

1. **Card determinístico** com os fatos da corrida: duração, distância, pace
   médio/melhor, FC média/máx, cadência, elevação, parciais e comparação com a
   prescrição do dia (ou “corrida livre” quando não houver alvo).
2. **Narrativa de treinador** em cima desses fatos: o que foi bem, o que
   observar e como aplicar no próximo treino.
3. **Dados usados** (“Baseado em: corrida de terça · prescrição de terça ·
   prontidão de terça”), com IDs dos pacotes.
4. **Fallback determinístico** se a IA falhar: o card continua na tela.
5. **Nenhuma mudança de plano**: qualquer ajuste abre o fluxo existente de
   replanejamento, com diff, confirmação e undo.

A F1 não implementa recuperação em perguntas abertas. Ela usa **um passe** com
um pacote determinístico escolhido pelo parser. Para a F4, a decisão é **dois
passes JSON**; tool calling nativo só será reavaliado depois do eval da F4. A
F1 não depende dessa escolha.

---

## 2. Decisões travadas (04/12/2026)

- A IA nunca altera treino, carga, pace ou plano sem o motor e a confirmação
  explícita.
- Todos os dados de saúde cobertos pelo consentimento v4 podem ser consultados
  sob demanda; a função deve ser mais ativa do que passiva.
- Números podem aparecer na fala, desde que existam nos pacotes citados e
  estejam rotulados como alvo ou executado.
- Transporte para perguntas abertas: **dois passes JSON** na F4; tool calling
  nativo fica para reavaliação depois do eval. A F1 usa um único pacote e não
  depende da escolha.
- Primeira fatia: análise da última corrida.

---

## 3. Fluxo da F1

```text
"analise minha última corrida"
        │
        ▼
FreeInputParser → ANALYZE_LAST_RUN
        │
        ▼
CoachRunAnalysisFlow.answer() — ViewModel
        │
        ├── RoomCoachLastRunSource (somente leitura)
        │     ├── última corrida (ActivityRepository)
        │     ├── sessão/prescrição/execução do dia (TrainingPlan/
        │     │   DailyPrescription/SessionExecution)
        │     ├── comparação (GetSessionComparison)
        │     ├── prontidão/check-in do dia (CheckIn/Metrics + Readiness)
        │     └── próximo treino (CoachNextSource)
        │
        ├── CoachRunAnalysisCalculator (puro)
        │     └── card determinístico: parciais, metades, deriva,
        │         comparação, insights, dados ausentes
        │
        ├── CoachRunAnalysisPackBuilder (puro)
        │     └── CoachFactPack: id, texto, números, sensibilidade
        │
        ├── CoachFreeAnswerPrompt(mode = ANALYSIS, facts = [...])
        │     └── HttpCoachApi → proxy → DeepSeek
        │
        ├── CoachResponseValidator
        │     ├── factsUsed ∈ pacotes enviados
        │     ├── números ⊆ números dos pacotes usados
        │     ├── pace/FC verificados e rotulados
        │     └── escopo médico/prescrição mantido
        │
        └── CoachRunAnalysisCard
              ├── narrativa validada (ou fallback determinístico)
              ├── dados exatos
              ├── "Dados usados"
              └── ações: Ver corrida · Como correr hoje · Ajustar semana
```

---

## 4. Domínio (`core:domain`)

Tudo abaixo é Kotlin/JVM puro: sem Android, Room, Hilt ou rede.

### 4.1 Novos tipos

```kotlin
enum class CoachAnswerMode { CHAT, ANALYSIS }

enum class CoachFactKind {
    ACTIVITY_DETAIL, ACTIVITY_LIST, WEEK_PLAN, DAILY_PRESCRIPTION,
    EXECUTION, READINESS, CHECK_IN, PROGRESS, WEEKLY_REVIEW,
    RACE, CYCLE, RULE_EXPLANATION, APP_GUIDE,
}

enum class CoachFactSensitivity { TRAINING, HEALTH, APP }

data class CoachFactNumbers(
    val minutes: Set<Int> = emptySet(),
    val percents: Set<Int> = emptySet(),
    val distancesKm: Set<Double> = emptySet(),
    val counts: Set<Int> = emptySet(),
    val paces: Set<Int> = emptySet(),       // segundos por km
    val heartRates: Set<Int> = emptySet(),  // bpm
)

data class CoachFactPack(
    val id: String,                          // "activity:2026-12-01"
    val kind: CoachFactKind,
    val text: String,
    val numbers: CoachFactNumbers,
    val sensitivity: CoachFactSensitivity,
    val sourceLabel: String,                 // "Corrida de terça"
)

data class CoachSection(val heading: String, val text: String)
```

`CoachRawResponse`/`CoachResponse` ganham:

```kotlin
val sections: List<CoachSection> = emptyList()
val factsUsed: List<String> = emptyList()
```

`CoachFreeAnswerPrompt` ganha:

```kotlin
val mode: CoachAnswerMode = CoachAnswerMode.CHAT
val facts: List<CoachFactPack> = emptyList()
```

O `engineContext` atual continua para explain/review/chat legado. Para
`ANALYSIS`, `facts` é a fonte e `engineContext` pode carregar só a pergunta.

### 4.2 Intenção

Novo `FreeInputIntent.ANALYZE_LAST_RUN`, reconhecido antes de `ASK_SESSION`:

- “analisa/analise/avalia/como foi” + “minha última corrida/meu último treino/
  minha última atividade”;
- “analisa a corrida de hoje/ontem” quando a data for resolvível;
- sem correspondência clara, continua `ASK_COACHING`/`ASK_CLARIFY`.

A F1 cobre a última corrida; pedidos de “compara as duas últimas” ou “analisa a
corrida do dia 10” vão para a F4 com `ACTIVITY_LIST`.

### 4.3 Calculadora determinística

`RunSplitCalculator` (puro):

- usa laps quando existem e cobrem a distância;
- senão deriva parciais por km dos samples de distância/tempo;
- funciona sem GPS (esteira);
- FC por parcial só quando existe;
- elevação por parcial só quando existe;
- última parcial marcada como incompleta;
- sem dados suficientes → lista vazia + `MISSING_SPLITS`.

`CoachRunAnalysis` (puro):

```kotlin
data class CoachRunAnalysis(
    val activityId: String,
    val date: LocalDate,
    val sport: Sport,
    val durationSec: Int,
    val movingTimeSec: Int?,
    val distanceKm: Double,
    val averagePace: Pace?,
    val bestPace: Pace?,
    val averageHeartRate: Int?,
    val maxHeartRate: Int?,
    val averageCadenceSpm: Int?,
    val elevationGainM: Double?,
    val splits: List<CoachRunSplit>,
    val halves: CoachRunHalves?,
    val comparison: SessionComparison?,
    val insights: List<ActivityInsight>,
    val readiness: ReadinessResult?,
    val checkIn: DailyCheckIn?,
    val nextSession: PlannedSession?,
    val missing: Set<CoachMissingFact>,
)
```

`CoachRunHalves`: pace/FC da primeira e da segunda metade e a variação
percentual. Reusa a lógica descritiva de `ActivityInsightsCalculator`; não cria
regra fisiológica nova.

`CoachRunAnalysis` também expõe `wentWell`, `watch` e `applyNext` como listas
determinísticas curtas, usadas no fallback. `applyNext` só reproduz o briefing
da prescrição existente; não prescreve nada novo.

### 4.4 Pacote de fatos

`CoachRunAnalysisPackBuilder` (puro) recebe `CoachRunAnalysis` + contexto e
devolve `CoachFactPack`:

```text
PERGUNTA: ...
CORRIDA: terça-feira · 4,8 km · 30 min · pace médio 6:15/km · FC média 152 bpm
PARCIAIS: km 1 6:05 · km 2 6:10 · ...
METADES: primeira 6:08/km · segunda 6:22/km · variação +3,8%
COMPARAÇÃO COM A PRESCRIÇÃO: duração dentro; distância dentro; ritmo acima; FC dentro; esforço dentro
PRONTIDÃO NAQUELE DIA: moderada; sono curto
CHECK-IN: feito
PRÓXIMO TREINO: quinta · fácil 30 min · ...
DADOS AUSENTES: sem FC nos últimos 2 km
```

Regras:

- todo número impresso entra em `CoachFactNumbers`;
- datas no texto usam “terça/ontem/última terça”, sem dígitos de data;
- nada de GPS, nome, arquivo bruto ou samples;
- `sourceLabel` é o rótulo da UI (“Corrida de terça”);
- o ID é estável: `activity:{localDate}:{activityId}`.

### 4.5 Validador

Alterações em `CoachResponseValidator` / `CoachNumberAllowList`:

- `allowedPaces: Set<Int>` (segundos/km) e `allowedHeartRates: Set<Int>` (bpm);
- `factsUsed` obrigatório quando a resposta é `ANALYSIS` e cita número
  pessoal; IDs precisam existir nos pacotes enviados;
- conjuntos permitidos montados só dos pacotes citados + fatos gerais;
- `pacePattern`/`bpmPattern` passam a comparar com os conjuntos em vez de
  rejeitar sempre;
- `ANALYSIS`: até 2.500 caracteres, 3–4 seções, cada uma até 600;
- `CHAT` mantém o limite e as bolhas atuais;
- continuam proibidos: código interno, diagnóstico, prescrição estrutural
  nova, nutrição/musculação, promessa de memória;
- resposta inválida → fallback determinístico, sem persistir.

O risco residual é de atribuição (alvo × executado). O prompt separa os
rótulos e o card determinístico mostra os dois; o teste cobre os casos.

---

## 5. Dados (`core:data` + `app/coach`)

### 5.1 Fonte

Interface em `app/coach`:

```kotlin
interface CoachLastRunSource {
    suspend fun load(): CoachLastRunData?
}

data class CoachLastRunData(
    val activity: StoredActivity,
    val summary: ActivitySummary,
    val localDate: LocalDate,
    val session: PlannedSession?,
    val prescription: DailyPrescription?,
    val execution: SessionExecution?,
    val comparison: SessionComparison?,
    val readiness: ReadinessResult?,
    val checkIn: DailyCheckIn?,
    val nextSession: PlannedSession?,
    val today: LocalDate,
)
```

Implementação `RoomCoachLastRunSource`:

- `ActivityRepository.listActivitySummaries()` (mais recente primeiro) ou um
  DAO `latestForSports` novo, sem carregar a lista inteira;
- `ActivityRepository.openActivity(id)` para laps/samples;
- `GetSessionComparison.forActivity(activity)` para a comparação;
- `SessionExecutionRepository.getForActivity(id)` para RPE/evidência;
- `DailyPrescriptionRepository.getLatest(localDate)`;
- `TrainingPlanRepository.getWeek(weekStart)` para a sessão;
- `CheckInRepository.get(localDate)` e `DailyMetricsRepository` para prontidão;
- `CoachNextSource`/`GetTodayDecision` para o próximo treino;
- `TimeProvider` para hoje/fuso.

**Implementação F1b:** `RoomCoachLastRunSource` lê check-ins, métricas, atividades e execuções em uma única emissão de `CoachSignalsSource`; abre a atividade escolhida com `ActivityRepository.openActivity`; usa `GetSessionComparison` para a comparação e `CoachNextSource` para o próximo treino. `CoachLastRunData.toRunInput()` leva laps/samples apenas para o cálculo de splits no aparelho — o `CoachFactPack` não recebe nome, device, arquivo, GPS nem timestamps UTC.

### 5.2 Regras de seleção

- considerar só corrida/esteira (`RUNNING`, `TREADMILL`), não lixo/trilha;
- ignorar lixeira;
- se houver mais de uma corrida no dia, preferir a vinculada à sessão; senão a
  mais recente;
- se a corrida for de outra semana, buscar a semana correspondente; sem
  sessão → corrida livre;
- se não houver corrida, retornar `null` e o ViewModel responde
  deterministicamente com CTA de importação.

### 5.3 Privacidade da fonte

- samples brutos ficam no aparelho; o pacote leva só parciais/derivados;
- sem nome, GPS, timestamps UTC exatos, device name ou arquivo;
- dados de saúde só entram no pacote com consentimento v4;
- sem log de payload; no máximo IDs/tamanhos para diagnóstico.

---

## 6. App / ViewModel

### 6.1 Fluxo

`CoachViewModel.sendFreeText`:

- `ANALYZE_LAST_RUN` → `CoachRunAnalysisFlow.answer(parsed, exchangeId, noRunHash)`:
  - carrega `CoachLastRunSource.load()`;
  - se `null` → resposta determinística “não encontrei uma corrida recente” +
    CTA “Importar corrida”;
  - monta `CoachRunAnalysis` + `CoachFactPack`;
  - envia `FreeAnswerRequest(mode=ANALYSIS, facts=[...], question, recentTurns)`;
  - valida e publica o `ANSWER`;
  - guarda o card determinístico no estado para a UI.

- cache em memória por
  `run|{activityId}|{prescriptionId}|{engineVersion}|{promptVersion}`;
- persistência: `YOU` como hoje; `ANSWER` validado com `inputsHash` estável
  `run|...`; a dedupe `(origin, inputsHash)` evita duplicar a mesma análise;
- fallback não persiste (regra atual);
- revogar consentimento bloqueia a chamada e limpa a thread.

**Implementação F1b:** o fluxo vive em `CoachRunAnalysisFlow` para manter o
`CoachViewModel` sob o limite do detekt; ele carrega a corrida, monta o pacote,
chama o `free-answer`, valida com `validateWithFacts` e publica/persiste só o
`ANSWER` válido. Sem corrida há resposta determinística com CTA; falha ou
resposta inválida vira `Fallback` efêmero. Revogar também limpa o cache em
memória.

Sem schema novo: o card é derivado; o turno guarda só o texto validado. Se
quisermos persistir `factsUsed` no histórico, será uma coluna nullable em
migração futura (fora da F1).

### 6.2 Oferta ativa

`CoachNewRunStore` (prefs locais):

- `lastSeenActivityId`;
- `lastAnalyzedActivityId`;
- `autoAnalyzeRuns` (padrão **ligado** nesta fase pessoal);
- contador diário de análises automáticas (máx. 3).

Comportamento ao abrir o Coach:

1. observa a corrida mais recente;
2. se for nova e ainda não analisada, mostra o card determinístico na hora;
3. se `autoAnalyzeRuns` estiver ligado e houver consentimento v4, dispara a
   narrativa uma vez (máx. 1 por atividade, 3 por dia);
4. se estiver desligado, mostra `CoachRunAnalysisOfferCard` com
   “Analisar minha corrida”;
5. sem corrida nova, o primeiro paint continua sem chamada de IA.

Não há worker nem chamada em segundo plano com o app fechado. A “atividade” é
dentro do app: a corrida nova aparece e o Coach já oferece a análise.

### 6.3 Ação de ajuste

Se a narrativa sugerir ajuste, o `suggestedAction` vira
`ADJUST_WEEK`/`MISSED_SESSION`/`LESS_TIME` e abre o `ReplanController`
existente. Nenhuma aplicação automática.

---

## 7. Contrato do proxy

### 7.1 Payload

`HttpCoachApi.payload(CoachFreeAnswerPrompt)` passa a incluir:

```json
{
  "inputsHash": "...",
  "locale": "pt-BR",
  "intent": "ANALYZE_LAST_RUN",
  "mode": "ANALYSIS",
  "question": "analise minha última corrida",
  "facts": [
    {
      "id": "activity:2026-12-01:...",
      "kind": "ACTIVITY_DETAIL",
      "text": "...",
      "numbers": {
        "minutes": [30, 28],
        "percents": [3],
        "distancesKm": [4.8],
        "counts": [152, 6],
        "paces": [375, 382],
        "heartRates": [152, 168]
      },
      "sensitivity": "TRAINING",
      "sourceLabel": "Corrida de terça"
    }
  ],
  "recentTurns": [...]
}
```

`allowedMinutes`/`allowedPercents`/`allowedDistancesKm`/`allowedCounts` continuam
no payload por compatibilidade, mas a validação real usa os `facts` que o app
enviou.

### 7.2 System prompt

Novo `SYSTEM_RUN_ANALYSIS` (ou bloco dentro de `SYSTEM_FREE_ANSWER` quando
`mode=ANALYSIS`):

- “Você é o Coach do Rafael, treinador de corrida, pt-BR, sem culpa.”
- “Recebe uma pergunta e pacotes de fatos. Responda usando SÓ os fatos dos
  pacotes cujos IDs você citar em `factsUsed`.”
- “Pode citar pace, FC, distância, duração, RPE e parciais que estejam nos
  fatos; diga se é alvo ou executado. Não invente número.”
- “Estrutura: `title`, `body` (resumo), `sections` (O que foi bem, O que
  observar, Como aplicar), `factsUsed`, `suggestedAction`.”
- “Não prescreva treino novo, não troque a estrutura, não altere o plano. Se
  sugerir ajuste, use `ADJUST_WEEK` e diga que o motor recalcula com
  confirmação.”
- “Sem diagnóstico, nutrição ou musculação. Se faltar dado, diga o que falta.”
- “Sem siglas/códigos internos; linguagem de corredor.”
- “Máximo 2.500 caracteres; 3 seções; JSON válido.”

`recentTurns` continua como histórico do dia; não substitui fatos.

**Implementado na F1b:** `SYSTEM_RUN_ANALYSIS` é escolhido quando
`kind=free-answer` e `mode=ANALYSIS`; `buildOpenRouterBody`/`buildDeepSeekBody`
aplicam o prompt efetivo. Testes em
`infra/coach-proxy/src/test/kotlin/com/meucoach/proxy/RunAnalysisPromptTest.kt`.

### 7.3 Resposta

```json
{
  "title": "Sua terça foi sólida",
  "body": "Resumo curto...",
  "sections": [
    {"heading": "O que foi bem", "text": "..."},
    {"heading": "O que observar", "text": "..."},
    {"heading": "Como aplicar", "text": "..."}
  ],
  "factsUsed": ["activity:...", "prescription:...", "readiness:..."],
  "suggestedAction": "NONE"
}
```

`CoachApi.parse` aceita o formato antigo (`title/body/bullets`) e o novo
(`sections/factsUsed`); `factsUsed`/`sections` inválidos → `IOException` →
fallback.

### 7.4 Transporte da recuperação (decisão A, 04/12/2026)

A F1 não usa nenhum dos dois: ela sabe exatamente qual pacote mandar para a
última corrida. A decisão abaixo vale para a F4, quando a pergunta é aberta e o
modelo precisa decidir o que consultar. **Decisão: dois passes JSON.** Tool
calling nativo fica para uma reavaliação depois do eval da F4.

**Dois passes JSON (escolhido)**

1. o app manda a pergunta + o menu de pacotes disponíveis;
2. o modelo responde um JSON curto: “preciso da última corrida, da prescrição
   e da prontidão”;
3. o app busca só esses pacotes e manda de volta;
4. o modelo escreve a resposta final.

- **Vantagens:** funciona com qualquer provedor que aceite JSON mode; o proxy
  continua simples; o app controla exatamente o que sai do aparelho; é fácil
  testar e fazer fallback.
- **Limitações:** são duas chamadas ao modelo; a recuperação é “uma rodada”,
  não uma investigação passo a passo.

**Tool calling nativo (adiado)**

1. o app manda a pergunta + a lista de ferramentas de leitura;
2. o modelo chama “última corrida”, recebe o resultado, chama “prescrição”,
   recebe, e só então responde;
3. podem ser várias rodadas, em qualquer ordem.

- **Vantagens:** mais flexível para perguntas encadeadas (“compara as três
  últimas qualidades e me diz o que mudou”); o modelo decide a ordem.
- **Limitações:** exige que o provedor suporte ferramentas e que o proxy
  transporte `tools`/`tool_calls`; são mais rodadas, mais latência e mais
  complexidade de teste/fallback; modelos diferentes na cadeia podem se
  comportar de forma diferente.

**Por que A:** o dois passes é mais portável entre DeepSeek/Go/OpenRouter,
mantém o proxy simples, deixa o app no controle exato dos dados enviados e é
mais fácil de testar e fazer fallback. O eval da F4 dirá se as perguntas
encadeadas justificam trocar o transporte por tool calling; a camada de
pacotes permanece a mesma.

---

## 8. UI

### 8.1 Card

`CoachRunAnalysisCard` (anexo da thread, não bolha gigante):

- título “Análise da corrida” + dia (sem overline);
- resumo da IA (ou determinístico);
- três seções: O que foi bem · O que observar · Como aplicar;
- bloco de fatos: distância, tempo, pace médio, FC média/máx, cadência,
  elevação; parciais em lista compacta;
- comparação com a prescrição (ou “corrida livre, sem alvo”);
- “Dados usados” expansível com os `sourceLabel`;
- ações: “Ver corrida”, “Como correr hoje”, “Ajustar a semana” (quando
  sugerido);
- estados: carregando narrativa (card determinístico já visível), pronto,
  fallback, erro com “Tentar de novo”;
- 200%: linhas empilham, sem corte; TalkBack: card como grupo, seções com
  `heading()`, parciais como lista.

### 8.2 Oferta

`CoachRunAnalysisOfferCard`:

- “Você tem uma corrida nova. Quer a análise?”
- CTA “Analisar minha corrida” (48 dp);
- aparece só quando há corrida nova e ainda não analisada;
- se `autoAnalyzeRuns` estiver ligado, vira o próprio card de loading.

### 8.3 Consentimento v4

`CoachConsentStore.CONSENT_VERSION = 4`; grant v3 exige novo aceite.

Copy sugerida:

> “Para analisar seus treinos e responder suas perguntas, o Coach pode
> consultar, sob demanda, suas corridas (incluindo ritmo, frequência cardíaca
> e parciais), seu plano e prescrições, check-ins, sono, FC de repouso, HRV,
> SpO2, provas e o guia do app. Nome, mapa, GPS e arquivo original não são
> enviados. O proxy não guarda a conversa; o histórico fica no aparelho e você
> pode apagar quando quiser.”

Toggle “Analisar corridas automaticamente” no sheet “Como funciona”, com a
copy de que usa a IA após cada corrida nova e pode ser desligado.

---

## 9. Testes e gates

### 9.1 Domínio

- `FreeInputParserTest`: reconhece `ANALYZE_LAST_RUN`; não confunde com
  `ASK_SESSION`/`ASK_REVIEW`; ambiguidade → clarify.
- `RunSplitCalculatorTest`: laps, samples, esteira sem GPS, parcial final,
  sem distância, FC ausente.
- `CoachRunAnalysisTest`: corrida vinculada, corrida livre, prescrição
  ajustada, sem FC, sem laps, negative split, deriva, prova.
- `CoachRunAnalysisPackBuilderTest`: todo número impresso existe em
  `CoachFactNumbers`; sem GPS/nome/arquivo; IDs estáveis; datas sem dígitos.
- `CoachResponseValidatorTest`: pace/FC permitidos se nos fatos; rejeitados se
  não; `factsUsed` ausente/desconhecido; seções longas; médico; prescrição
  estrutural; fallback.
- `CoachFactNumbersTest`: extração de números do texto do pacote.

### 9.2 Dados/API

- `RoomCoachLastRunSourceTest` (banco em memória): última corrida, lixeira
  ignorada, vínculo com sessão, corrida livre, semana anterior, sem corrida.
- `CoachApiTest`: payload com `mode`/`facts`; parse de `sections`/`factsUsed`;
  formato antigo; JSON inválido.
- `CoachFreeAnswerPromptTest`: `ANALYSIS` exige `facts`; `CHAT` continua.

**F1b:** os três arquivos existem com os casos acima; o teste da fonte também
cobre esteira/outros esportes e o invariante de que o pacote não carrega
device, arquivo, GPS ou timestamp UTC. O proxy tem
`RunAnalysisPromptTest` (6 casos) cobrindo modo, red line, segurança, legado e
DeepSeek.

### 9.3 App/UI

- `CoachViewModelTest`: intenção → análise; sem corrida; consentimento v3→v4;
  cache; fallback; revogação; turnos recentes.
- `CoachRunAnalysisCardTest`: dados, seções, “dados usados”, ações, 200%.
- `CoachScreenTest`: oferta de corrida nova; card na thread; sem duplicata.
- `CoachRunAnalysisScreenshotTest`: dark/light/200%.
- `CoachConsentStoreTest`: v4; grant antigo exige novo aceite.

### 9.4 Eval

- 10 cenários de corrida: vinculada, livre, esteira, sem FC, sem laps,
  prescrição ajustada, dia de descanso após corrida, prova, corrida curta,
  corrida longa.
- 20 cenários gerais para não regredir: semana, revisão, progresso, como
  correr, saúde, plano, recusa médica, small talk, follow-up.
- Checagem automática: todo número da narrativa existe nos `factsUsed`; toda
  resposta `ANALYSIS` tem `factsUsed`; nenhuma resposta altera plano.

**F1d (05/12/2026):** o harness `CoachF1dEvalTest` roda os 30 cenários
sintéticos pelo parser, calculadora, pack, contrato e validador de produção.
Resultado no proxy de produção: **29 válidos + 1 fallback seguro** (R10,
“análise longa demais”), 0 falhas duras. Em todas as respostas válidas, todo
número estava nos `factsUsed`; toda `ANALYSIS` citou pacote; nenhuma ação
sugerida saiu de `NONE`/`ADJUST_WEEK`/`MISSED_SESSION`/`LESS_TIME`. O teste é
opt-in por token (`COACH_EVAL_TOKEN`/`COACH_EVAL_TOKEN_FILE`), fica skip nos
gates normais e grava o relatório em `app/build/coach-eval/f1d-results.md`.

### 9.5 Gates

- `./gradlew :core:domain:test`
- `./gradlew :app:testDebugUnitTest`
- `./gradlew :app:assembleDebug`
- `./gradlew check`
- `./gradlew spotlessCheck`
- `./gradlew koverVerify`
- `./gradlew :app:verifyRoborazziDebug --tests '*CoachRunAnalysis*'`
- `./gradlew -p infra/coach-proxy test`
- Sem dados reais no CI; sem `fallbackToDestructiveMigration`.

---

## 10. Ordem de implementação

### F1a — Domínio

**Status:** concluída em 04/12/2026 (pacotes, splits, análise, pack, `ANALYZE_LAST_RUN` e validador com testes de domínio verdes).

1. `CoachFactPack`/`CoachFactNumbers`/`CoachAnswerMode`.
2. `RunSplitCalculator` + `CoachRunAnalysis` + `CoachRunAnalysisPackBuilder`.
3. `ANALYZE_LAST_RUN` no parser.
4. Extensão do validador (`factsUsed`, paces, heartRates, ANALYSIS).
5. Testes de domínio verdes.

### F1b — Dados e contrato

**Status:** concluída em 04/12/2026 (fonte Room, `mode`/`facts`, `sections`/`factsUsed`, `SYSTEM_RUN_ANALYSIS`, `CoachRunAnalysisFlow` com cache/fallback e testes verdes; a UI/consentimento v4 fica na F1c).

1. `CoachLastRunSource` + `RoomCoachLastRunSource` + teste de banco. ✅
2. Extensão de `CoachFreeAnswerPrompt`/`HttpCoachApi`/parser. ✅
3. Prompt `SYSTEM_RUN_ANALYSIS` no proxy + testes. ✅
4. `CoachRunAnalysisFlow.answer` + cache + fallback. ✅
5. Testes de API/VM. ✅

### F1c — UI e consentimento

**Status:** concluída em 05/12/2026 (consentimento v4, card determinístico, oferta de corrida nova, `CoachNewRunStore`, toggle, testes/goldens dark/light/200% e integração sem duplicar a análise). A F1d foi concluída na sequência (ver §9.4 e F1d).

1. `CoachConsentStore` v4 + copy. ✅
2. `CoachRunAnalysisCard` + `CoachRunAnalysisOfferCard`. ✅
3. `CoachNewRunStore` + toggle de análise automática. ✅
4. Tela/testes/goldens. ✅
5. Acessibilidade e 200%. ✅

### F1d — Eval e aparelho

**Status:** concluída em 05/12/2026 (eval 29/30 válidos + 1 fallback seguro;
validação no S24 com corrida vinculada, livre/esteira/sem FC, descanso,
offline, revogação, toggle, “Dados usados” e fluxo de ajuste).

1. Rodar os 30 cenários. ✅
2. Instalar com token e validar no S24:
   - corrida vinculada; ✅
   - corrida livre; ✅
   - esteira sem GPS; ✅
   - sem FC; ✅
   - dia de descanso após corrida; ✅
   - falha de rede/fallback; ✅
   - revogação; ✅
   - análise automática ligada/desligada. ✅
3. Atualizar `PROGRESS.md` e este plano com os resultados. ✅

**Decisão do `dayOffset` (F1d):** honrado para hoje/ontem.
`CoachLastRunSource.load(dayOffset)` filtra a corrida pela data local e devolve
`null` quando o dia não tem corrida, em vez de cair na mais recente. Oferta e
análise automática continuam usando a última corrida; data de calendário
explícita permanece fora da F1 (F4, se entrar no produto).

**Encerramento (05/12/2026):** F1 encerrada. O push publica o proxy
automaticamente, então o prompt de 450 caracteres/seção entrou no ar. A
reexecução do eval/R10, o 200% global (barra de ações rápidas/labels da nav) e o
TalkBack físico ficam deferidos a pedido do usuário.

---

## 11. Critérios de aceite da F1

- [x] “Analise minha última corrida” retorna card + narrativa com dados reais
      da corrida.
- [x] Todo número da narrativa existe nos pacotes citados em `factsUsed`.
- [x] Pace/FC aparecem como alvo ou executado, sem ambiguidade.
- [x] Corrida livre não inventa comparação; dia sem corrida não inventa
      corrida.
- [x] Esteira sem GPS funciona; ausência de FC é declarada.
- [x] O card determinístico aparece mesmo com proxy desligado/offline.
- [x] Nenhum caminho altera plano, carga, pace ou conclusão.
- [x] “Ajustar a semana” abre o fluxo existente com confirmação/undo (a ação
      do card só aparece quando a narrativa sugere `ADJUST_WEEK`; o fluxo foi
      validado pelo caminho existente).
- [x] Consentimento v4 cobre os dados; v3 exige novo aceite; revogar apaga a
      thread e bloqueia chamadas.
- [x] Nome, GPS, arquivo bruto e timestamps UTC exatos continuam fora do
      payload.
- [x] Oferta de corrida nova aparece; análise automática respeita o toggle e
      os limites (1/atividade, 3/dia).
- [x] Gates verdes; nenhum dado real no diff.

---

## 12. Fora da F1

- Dois passes de perguntas abertas (F4).
- Comparação entre duas corridas (F4).
- Guia do app (F3).
- Dicas de aplicação do treino além do briefing atual (F2).
- Persistir `factsUsed` no histórico (migração futura).
- Sinais proativos de sono/carga/adesão (fase posterior).
- Tool calling nativo.
- Qualquer ferramenta de escrita.
- Samples brutos no prompt.

---

## 13. Riscos e mitigação

| Risco | Mitigação |
|---|---|
| Modelo atribui pace alvo como executado | Pacotes separados + rótulos “alvo”/“executado” + card determinístico |
| Número inventado | `factsUsed` + validação contra os pacotes + fallback |
| Latência | F1 em um passe; cache; timeout de 25–35 s; card instantâneo |
| Custo | 1 análise por atividade; 3/dia; toggle; orçamento do proxy |
| Privacidade | Consentimento v4; pull-based; sem GPS/nome/arquivo; sem log |
| Complexidade | Camada de pacotes pura e testável; uma fatia por sessão |
| Regressão dos fluxos atuais | Não tocar em explain/review/replan; manter tags/testes |
| Expectativa de memória | Copy honesta: histórico local, sem prometer memória do modelo |

---

## 14. Documentos a atualizar na implementação

- `docs/adr/0078-coach-read-only-data-and-open-voice.md` (status/registro).
- `docs/PRD_IA_COACH.md` §11 e guardrails de números.
- `docs/PRD_COACH_CHAT.md` princípio 1 e fases.
- `AGENTS.md` §3.6/§4/§5 (já atualizado nesta sessão).
- `docs/DECISIONS.md` (índice).
- `docs/PROGRESS.md` (sessões F1a–F1d).
- `docs/TESTING.md` se as contagens/gates mudarem.
- `docs/HANDOFF_IA_COACH.md` (próxima fatia).
