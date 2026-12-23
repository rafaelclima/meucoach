# ADR 0081 — Coach: como aplicar o treino do dia

**Status:** Aceito em 05/12/2026; F2a (domínio), F2b (fonte/fluxo/proxy), F2c (card/CTA/testes funcionais) e F2d (eval ao vivo 30/30 em 08/12/2026, com correção pack-aware no validador) implementadas; 200%/TalkBack/goldens da F2c adiados por decisão do usuário 0; validação no S24 com token pendente.
**Substituído no novo fluxo por:** ADR 0097 (23/12/2026) — “como aplicar” vira pergunta natural respondida por ferramentas read-only + anexo determinístico do briefing; o motor continua decidindo.
**Data:** 2026-12-05
**Escopo:** `core:domain` (modo `APPLY`, pacote `DAILY_PRESCRIPTION`, parser e validador), `app` (fonte, fluxo e card) e proxy (`SYSTEM_APPLY_WORKOUT`).
**Relacionados:** ADR 0078 (leitura ampliada e `factsUsed`), ADR 0057 (perguntas de sessão), ADR 0023 (plano × prescrição), ADR 0033 (planejado × executado), ADR 0047 (estrutura executável).
**Plano técnico:** `docs/archive/PLANO_COACH_F2_APLICAR_TREINO.md`.

---

## 1. Contexto

A F1 do ADR 0078 entregou a análise da última corrida: card determinístico,
narrativa validada por `factsUsed` e consentimento v4. A próxima fatia do
rollout é a F2 — “Como aplicar o treino” — descrita em uma linha:

> Briefing + prescrição + alvos + comparação + dicas de execução dentro da
> estrutura prescrita.

Hoje o Coach responde “como corro hoje?” pelo caminho antigo de
`ASK_HOW_TO_RUN`: `CoachSessionAnswer` leva o plano e a prescrição em
`engineContext`, mas o prompt proíbe citar pace, FC e números novos. O atleta
recebe uma orientação genérica, não os alvos que o motor já decidiu nem a
estrutura que foi prescrita.

A F2 não pode criar alvo, bloco, aquecimento ou troca de treino. Ela deve
ensinar a executar o que já está persistido, com os mesmos números do briefing
do Hoje e a possibilidade de citar uma corrida anterior como referência.

## 2. Decisão

### 2.1 Entrada e escopo do dia

- `ASK_HOW_TO_RUN` continua sendo a intenção do parser. Novas formulações
  (“como aplico”, “como executo”, “como encaro”) caem nela.
- Quando o alvo é **hoje** e existe prescrição não-descanso, o ViewModel roteia
  para o fluxo estruturado `APPLY`.
- Dia futuro, dia passado, descanso, semana sem plano ou prescrição ausente
  continuam no caminho atual: resposta local quando possível e `CHAT` para o
  plano futuro. A F2 não promete alvos para um dia que ainda não tem
  prescrição.
- O card do próximo treino no Coach ganha um CTA “Como aplicar”, que abre o
  mesmo fluxo quando o dia é hoje. Sem CTA em descanso ou dia futuro.

### 2.2 Novo modo de resposta

`CoachAnswerMode.APPLY` é um contrato próprio, separado de `ANALYSIS`:

- mesmos limites da análise: 3–4 seções, 600 caracteres por seção, 2.500 no
  total, `factsUsed` obrigatório quando houver número pessoal;
- mesmas guardas: sem diagnóstico, nutrição, musculação, prescrição
  estrutural nova, código interno ou promessa de memória;
- prompt próprio no proxy (`SYSTEM_APPLY_WORKOUT`), com seções
  “Como executar”, “O que observar” e “Se apertar”;
- `CoachResponseValidator.validateWithFacts` recebe o modo, para o app validar
  `APPLY` sem duplicar regra.

`ANALYSIS` não muda. Um proxy antigo que não conhece `APPLY` cai no
`SYSTEM_FREE_ANSWER` e tende a devolver o formato de bolhas; o app rejeita o
schema e usa o fallback determinístico, sem quebrar a aba.

### 2.3 Pacote de fatos

Um único pacote `DAILY_PRESCRIPTION`:

- ID estável `prescription:{data}:{briefingEngineVersion}`;
- `sourceLabel` “Treino de {dia}” ou “Descanso de {dia}”;
- texto copiado do `SessionBriefing`: título, tipo, duração, alvos, estrutura
  em ordem, “como executar”, “se apertar”, motivo e confiança;
- nenhum bloco, alvo ou duração é recalculado; o pack só formata;
- todo número impresso entra em `CoachFactNumbers`.

`CoachFactNumbers` ganhou `decimals` para que um decimal impresso no motivo
(ex.: “1,6”) também seja citável. O validador já tinha `decimals` no
allow-list; faltava o pack alimentá-lo.

### 2.4 Referência da última corrida

- A fonte escolhe a corrida **vinculada a uma sessão do mesmo `WorkoutType`**
  mais recente dentro de 28 dias.
- A referência é executada: distância, duração, pace médio, FC média e RPE.
- Tipo diferente ou corrida livre não geram referência; o pack declara
  “sem referência recente do mesmo tipo”.
- A narrativa deve rotular referência como executado e alvo como alvo. O card
  determinístico também separa os dois.

### 2.5 Fallback e autoridade

- O card determinístico aparece antes da rede; a narrativa só o complementa.
- Sem consentimento, sem rede ou com resposta inválida, o card mostra o
  briefing e o fallback `howToRun` + `ifHard`.
- Nenhum caminho grava plano, prescrição, carga, pace ou conclusão. Ajuste
  continua passando pelo `ReplanController` com confirmação e undo.
- Consentimento v4 não muda: o payload já cobre prescrições, check-in e
  corridas. Sem schema, migração, motor ou ciência.

## 3. Consequências

- O atleta recebe os alvos e a estrutura reais do dia, com explicação de como
  executá-los, sem uma segunda autoridade de treino.
- O mesmo pacote serve ao card determinístico e à narração; a auditoria é a
  mesma da F1 (`factsUsed` + números tipados).
- A F2 depende do briefing persistido; dias sem prescrição continuam no
  caminho antigo. Isso é intencional e evita inventar alvo para o futuro.
- O proxy ganha mais um prompt, mas o contrato de transporte não muda.
- `decimals` no pack melhora a invariante “todo número impresso é citável” e
  não altera o comportamento da F1.

## 4. Testes da F2a

- `CoachApplyWorkoutPackBuilderTest`: identidade, alvos, estrutura em ordem,
  referência do mesmo tipo, referência de outro tipo ignorada, descanso sem
  alvos/estrutura/referência, ausência declarada, ausência de GPS/nome/arquivo
  e invariante de números.
- `CoachApplyValidatorTest`: `APPLY` aceita pace/FC dos fatos, rejeita valores
  não citados, exige `factsUsed` com número pessoal, rejeita ID desconhecido,
  exige 3 seções, mantém guardas médicas/prescrição e preserva o limite menor
  do chat.
- `CoachFreeAnswerPromptTest`: `APPLY` exige pack e carrega o briefing.
- `FreeInputParserTest`: “como aplico o treino de hoje” e “como executo a
  sessão de hoje” viram `ASK_HOW_TO_RUN`.

## 5. Rollout

1. **F2a — Domínio.** Modo `APPLY`, pack `DAILY_PRESCRIPTION`, padrões do
   parser, `validateWithFacts(mode)` e `decimals`. **Concluída.**
2. **F2b — Dados, contrato e fluxo.** `CoachTodayWorkoutSource` (briefing +
   referência do mesmo tipo em 28 dias), `CoachApplyWorkoutFlow`/coordinator,
   `SYSTEM_APPLY_WORKOUT`, hash/cache, fallback e roteamento de hoje ×
   futuro × descanso. **Concluída.**
3. **F2c — UI.** Card determinístico, narrativa, CTA “Como aplicar” e
   estados, com testes funcionais. **Concluída em 05/12/2026 sem 200%,
   TalkBack e goldens (adiados por decisão do usuário 0).**
4. **F2d — Eval e aparelho.** 30 cenários e validação no S24, incluindo
   descanso, sem referência, falha de rede e revogação.

### 5.1 Testes da F2b

- `RoomCoachTodayWorkoutSourceTest`: briefing, sem prescrição, descanso,
  sessão concluída, referência mais recente do mesmo tipo, tipo diferente,
  janela de 28 dias, corrida livre e privacidade do pack.
- `CoachViewModelTest`: pergunta de hoje vira `APPLY` com pack e narrativa;
  amanhã continua no caminho antigo.
- `ApplyWorkoutPromptTest` e `CoachApiTest`: prompt, red line, DeepSeek e
  `decimals` no payload.

### 5.2 Testes da F2c

- `CoachApplyWorkoutLabelsTest` (4): resumo, precedência dos alvos, linha da
  referência e seções determinísticas.
- `CoachApplyWorkoutCardTest` (7): dados, ações, loading, fallback, erro,
  descanso e ausência de referência — sem 200% nem TalkBack.
- `CoachApplyWorkoutScreenTest` (4): CTA visível em hoje e oculto em
  descanso/futuro; card sem duplicar a resposta persistida.
- `CoachViewModelTest` (+1): o CTA usa o mesmo fluxo `mode=APPLY`.

Cada fatia termina com testes, gates do AGENTS.md e `PROGRESS.md`.

## 6. Emenda 06/12/2026 — R-SAFE-01 no prompt e no validador

**Achado no aparelho (S24, dia de longão):** o CTA “Como aplicar” publicava o
card determinístico e caía em `APPLY_REJECTED` (“Não consegui validar a
explicação”), com `apply workout rejected: Resposta fora do escopo do Coach`
no logcat. Causa: o `SessionBriefingEngine.ifHard` carrega a copy da
`R-SAFE-01` (“Dor no peito, tontura ou falta de ar… parar e procurar
avaliação”, `SPORTS_SCIENCE` §8.10, STRONG), o pack copia esse texto nos
fatos e o modelo fiel repetia os sintomas na seção “Se apertar” — e o
validador barrava qualquer menção a dor/tontura/falta de ar. Toda resposta
fiel ao briefing era rejeitada; o determinístico seguia visível, mas sem
narrativa.

**Duas partes (decisão do usuário 0):**

1. **Prompt (desbloqueio imediato, sem mudar guarda):**
   `SYSTEM_APPLY_WORKOUT` proíbe nomear sintomas, dores, partes do corpo,
   doenças ou quadros; a seção “Se apertar” diz apenas para reduzir o
   esforço ou interromper e procurar avaliação profissional, sem nomear
   sintoma. O card determinístico continua exibindo a copy R-SAFE-01
   completa; o proxy precisa de redeploy (publicação automática no push).
2. **Validador (correção definitiva):** `CoachResponseValidator.freeAnswerReason`
   aceita sintomas genéricos de alerta (dor, febre, tontura, desmaio,
   vertigem, falta de ar e o encaminhamento “médico”) quando a prosa contém
   **verbo de parada** (pare/parar, interrompa/interromper, reduza/reduzir)
   **e encaminhamento** (procure/procurar, avaliação, médico, profissional).
   Diagnóstico (tendinite, canelite…), tratamento (remédio, suplemento,
   dieta, fisioterapia…), condições cardíacas nomeadas e liberação (“é
   seguro…”, “pode seguir o treino” com sintoma) continuam `Invalid` mesmo
   com encaminhamento; sem a dupla parada + encaminhamento, o léxico
   fail-closed integral continua valendo (PRD IA Coach §5). Vale para
   `APPLY`, `ANALYSIS` (via `analysisScopeReason`) e `CHAT`
   (`validateFreeAnswer`); a porteira de perguntas do usuário (parser
   `OUT_OF_SCOPE` antes da rede) não muda.

**Testes:** `ApplyWorkoutPromptTest` (+1: prompt sem nomear sintoma),
`CoachApplyValidatorTest` (+2: R-SAFE-01 com parada + avaliação passa;
encaminhamento sem parada continua barrado; guarda médica passa a usar
diagnóstico “tendinite”), `CoachFreeAnswerValidatorTest` (sintoma com
parada + médico passa; encaminhamento sem parada continua barrado).
Gates: domínio, proxy, `:app` (coach), `spotlessCheck` verdes; sem schema,
motor, ciência nova ou dependência.

**Emenda 2 (mesmo dia, log detalhado no aparelho):** a primeira correção
trocou o motivo para `prescreve (verbo 'troque' + número '133')`. O “133” é
a FC mínima: o briefing escreve “entre 133 e 147 bpm” (conjunção
`SessionBriefingEngine.heartRateLed`), mas `CoachNumberPatterns.bpmRange`
só aceitava hífen — o “133” virava número avulso e qualquer verbo de
prescrição na resposta a derrubava. `bpmRange` passa a aceitar a conjunção
(`133 e 147 bpm`), cobrindo `typedRanges`, `invalidHeartRate` e
`fromText`; o motivo de recusa agora cita o gatilho (só no logcat, sem
PII) para diagnóstico futuro. Teste de regressão com a copy exata do
motor.
