# ADR 0082 — Preferência de dias para longão e treino forte

**Status:** Aceito em 08/12/2026; A1–A5 implementadas (modelo/persistência, motor, replanejamento, UI e docs). Sem validação no aparelho ainda além do roteiro da A5.
**Data:** 2026-12-08
**Escopo:** `core:model` (`SessionDayPreferences`, `SessionDayRules`), `core:data` (schema v26, mapper, export), `core:domain` (gerador `weekly-plan-v13`, `ReplanIntent.dayPreferences`, `DAY_PREFERENCE_CHANGED`), `app` (onboarding/perfil, `WeekDayPreferenceSheet`, `ReplanController.replanDayPreferences`) e docs (`R-PLAN-12`).
**Relacionados:** ADR 0004 (motor determinístico), ADR 0010 (disponibilidade como teto), ADR 0013 (troca manual), ADR 0023 (plano × prescrição), ADR 0028 (replanejamento versionado), ADR 0031 (fingerprint), ADRs 0045/0067 (`R-PLAN-03`), ADR 0068 (`R-PLAN-02 v2`), ADR 0069 (taper do iniciante), ADR 0071 (vocabulário).
**Plano técnico:** `/home/rafaellima/.opencode/plan/opcao-a-preferencia-dias.md` (Opção A, fatias A1–A5).

---

## 1. Contexto

Escolher o dia do longão e do treino forte é logística, não fisiologia: o dia
da semana não muda a adaptação, mas muda se a sessão cabe na vida real. O motor
já era heurístico no dia do longão (maior disponibilidade, desempate por fim
de semana) e nos dias de qualidade (primeiros dias seguros), então a decisão
pendente era só dar ao atleta uma voz nessa ordenação — sem criar sessão, sem
mudar dose e sem relaxar nenhum guarda.

A troca manual existente (`SessionSwapper`, ADR 0013) não resolve: ela não
conhece disponibilidade nem a semana anterior e não recalcula o rationale
(§2.5 do plano, itens 1–3, mantidos como dívida conhecida). Faltava um caminho
onde o app continua decidindo a dose e explica o dia.

## 2. Decisão

Preferência **soft**: o atleta escolhe, entre os dias em que já declarou
disponibilidade, 1 dia preferido para o longão (opcional) e até 2 dias
preferidos para o treino forte (opcional). O motor tenta o dia preferido
**primeiro**, mas só o usa se ele já satisfizer disponibilidade, mínimo
executável, piso/rampa do longão, máximo de 2 fortes, espaçamento e fases;
senão usa o próximo dia seguro e **explica** qual era a preferência, por que
não deu e onde a sessão ficou.

### 2.1 Modelo e persistência (A1)

- `SessionDayPreferences(longRunDay, qualityDays)` em `core:model`, com
  invariantes (máx. `MAX_QUALITY_DAYS = 2`, longão fora dos fortes), `isEmpty`
  e `canonical()` estável (quality ordenado por `DayOfWeek.value`); não valida
  contra disponibilidade — a preferência é soft e o perfil pode mudar depois.
- `AthleteProfile.dayPreferences` com default vazio, logo após
  `weeklyAvailability`. `PlanningFingerprint` intocado nesta fatia (decisão
  mantida; a trilha é datas + rationale + `R-PLAN-12` + perfil/export).
- `SessionDayRules` centraliza os mínimos executáveis compartilhados
  (`MIN_EASY_MINUTES = 20`, `MIN_QUALITY_MINUTES = 25`,
  `MIN_LONG_MINUTES = 30`); o gerador usa a fonte única.
- Room v26: `dayPreferencesJson` nullable em `athlete_profile`,
  `MIGRATION_25_26` aditiva, schema `26.json`, sem
  `fallbackToDestructiveMigration`. `ProfileJson` com encode (`null` quando
  vazio) e decode tolerante; `ProfileMapper` sanitiza para dias presentes na
  disponibilidade; export inclui `dayPreferences` (objeto ou `NULL`).

### 2.2 Motor semanal (A2)

- `selectLongDay` recebe `preferredDay` como primeira chave de ordenação, só
  entre candidatos já filtrados; `selectQualityDays` recebe `preferredDays` e
  tenta os preferidos primeiro em ordem cronológica, mantendo todos os filtros
  (máx. 2, adjacência, longão, `previousSundayLong`, prova/taper/recovery).
- A duração continua dimensionada pela disponibilidade do dia escolhido:
  mover o longão para um dia com menos tempo pode reduzir a sessão e o volume
  da semana; mover para um dia com mais tempo **não** autoriza crescer.
- Copy no rationale: honra ("como você escolheu") e fallback com motivo (fora
  da agenda, <30/25 min, prova/véspera, recuperação, ao lado do longão, dia já
  passado — que "vale a partir da próxima"). Notas `qualityMoveNote`/
  `qualityNoSafeNote` suprimidas quando a preferência explica; iniciante e
  micro-dose sem copy de preferência (travas prevalecem).
- `R-PLAN-12` (`LIMITED`, convenção de produto, sem alegação fisiológica) no
  `ruleIds` quando há preferência; título no `ExplanationCatalog`: "Seu dia
  preferido vale quando a semana permite; a dose segue as regras". Engine
  `weekly-plan-v13`; sem preferência, a projeção é idêntica e o upgrade é
  `Skipped`.

### 2.3 Replanejamento da semana vigente (A3)

- `ReplanIntent.dayPreferences` (`null` = usa o perfil; vazio = "o app escolhe
  nesta semana"), incluído em `isEmpty`, no `canonical`
  (`;dayPreferences=<canonical|null>`) e no `canonical` do `ReplanInput` via
  `profile.dayPreferences.canonical()`; mudar intent ou perfil muda
  `inputsHash` e invalida sugestões antigas no aceite (`Stale`).
- Perfil efêmero: `PlanReplanner` aplica `withDayPreferences` só na avaliação,
  depois da disponibilidade temporária; perfil persistido e
  `availabilityHash` intactos. Intent explícito fora da agenda/abaixo do
  mínimo vira `NoChange` com motivo (sem fallback silencioso).
- Causa `DAY_PREFERENCE_CHANGED` + `activeTrigger → USER_REQUEST`, label "dias
  preferidos", headline/body próprios ("Ajustar os dias desta semana?" /
  "Deixar o app escolher esta semana?") e rationale "desta semana, nos mesmos
  limites, sem repor carga".
- Teto da revisão: `ceilingFailure` com `preferenceRequested` recusa candidato
  que cresceria ("vale para a próxima"); mover para dia menor pode reduzir e é
  explicado. A revisão nunca aumenta volume, fortes ou longão.
- `PLANNED` de hoje conta no conjunto efetivo de `PlanReplanner` e
  `PlanUpgrade`: forte amanhã com forte hoje, terceiro forte e longão duplicado
  são recusados com motivo.
- `ProfilePlanEvaluationStore` guarda `ProfilePlanEvaluation(result,
  explicit)`; `OnboardingViewModel.save` avalia `explicit = true` com o novo
  intent quando a preferência muda. `ReplanController.replanDayPreferences`
  (via `ReplanViewModel`) é o entrypoint da UI da semana.

### 2.4 UI (A4a/A4b)

- Perfil guarda o **padrão** (onboarding + editar perfil, seção "Dias
  preferidos (opcional)" com chips dia+min, validação `DAY_PREFERENCES`,
  resumo "Longão/Treino forte preferido" com "O app escolhe" vazio);
  `R-PLAN-12` adiciona "Seus dias preferidos" em `usedData`.
- Hoje tem **"Ajustar dias"** (só com dias futuros) + CTA "Mudar os dias desta
  semana" no "Por que este plano?"; o `WeekDayPreferenceSheet` ("Dias desta
  semana", "vale só para esta semana") mostra dia+min+sessão atual, prévia
  honesta ("Longão: sábado 90 min → domingo (até 60 min)"), validação
  imediata e "Ver sugestão". O sheet nunca grava o perfil; o `ReplanIntent` é
  o único transporte e o diff/aceite/undo continuam no `ReplanCard`.

## 3. Alternativas rejeitadas

- **Drag-and-drop livre / editor de semana:** vira planilha e permite
  combinações que o motor vetaria (forte ao lado do longão, 3 fortes, longão
  em dia de 20 min). A preferência soft mantém as travas e o app explicando.
- **Mudar a disponibilidade para forçar o dia:** corrompe o teto de volume
  (ADR 0010) — disponibilidade é teto, não voto. Preferência e disponibilidade
  são campos separados exatamente para não misturar as duas intenções.
- **Regenerar a semana inteira sem diff:** quebra o contrato do ADR 0028
  (sugestão com diff, aceite, undo, hoje/passado intactos). A semana vigente
  só muda pelo caminho versionado existente.
- **Relaxar o espaçamento para honrar a preferência:** os estudos citados no
  §6 são contexto de adesão, não autorização para empilhar estímulos em
  corredores recreativos. Adjacência (`diff == 1 || 6`, conservadora entre
  domingo e segunda) e máximo de 2 fortes continuam valendo.

## 4. Consequências

- Boas: dia logístico sem virar regra fisiológica; trilha auditável (rationale
  + `R-PLAN-12` + intent/`inputsHash` + perfil/export); reutiliza replan, diff,
  aceite e undo; sem preferência, nada muda (regressão coberta por golden).
- Custos/limites: `SessionSwapper` continua sem disponibilidade/semana
  anterior/rationale (dívida §2.5 itens 1–3); adjacência `diff == 6`
  conservadora entre semanas (item 4); sem `dayPreferencesHash` no
  fingerprint/checkpoint (item 5) — a sugestão pós-save aparece uma vez e, se
  dispensada, a preferência vale para as próximas semanas e o Hoje oferece
  "Ajustar dias"; editor por semana futura, se desejado, é follow-up.
- Nenhuma regra fisiológica nova; `R-PLAN-02`/`R-PLAN-03`/`R-PLAN-06` não
  mudam de força. Schema v26, engine v13.

## 5. UX

O perfil define o padrão para as próximas semanas; a semana vigente tem um
ajuste próprio e temporário. O app nunca promete o dia ("quando a semana
permitir"), nada muda em silêncio (prévia + diff + aceite + undo) e o
trade-off é mostrado (dia com menos tempo encurta; com mais tempo não aumenta
no meio da semana). Uma decisão por tela; 48 dp, TalkBack, dark/light e fonte
grande; copy sem "motor/qualidade/pace/taper/micro-dose/ACWR/VDOT/R-/EV-"
(travada pelo gate de vocabulário).

## 6. Evidências como contexto (não viram regra nova)

Os estudos abaixo mostram que o dia da semana não é variável fisiológica e que
autonomia/flexibilidade podem ajudar a adesão; **não** autorizam empilhar
estímulos nem mudam nenhum guarda. Por isso entram aqui como contexto da
decisão de produto, sem `EV-*` novo e sem alterar força de regra existente.

- Gross, Swensen, King. *Nonconsecutive- versus Consecutive-Day High-Intensity
  Interval Training in Cyclists.* MSSE 2007. DOI
  10.1249/mss.0b013e3180cac209.
- Atakan et al. *Six HIIT sessions over 5 days increases VO2max, endurance
  capacity, and sub-maximal fat oxidation as much as 6 sessions over 2 weeks.*
  J Sport Health Sci 2021. DOI 10.1016/j.jshs.2020.06.008.
- Yang et al. *Effects of Consecutive Versus Non-consecutive Days of Resistance
  Training...* Front Physiol 2018. DOI 10.3389/fphys.2018.00725.
- Tønnessen et al. *Training Session Models in Endurance Sports: A Norwegian
  Perspective...* Sports Med 2024. DOI 10.1007/s40279-024-02067-4.
- Colquhoun et al. *Comparison of Powerlifting Performance in Men Using
  Traditional and Flexible Daily Undulating Periodization.* JSCR 2017. DOI
  10.1519/JSC.0000000000001500.
- McNamara & Stearne. *Flexible nonlinear periodization in a beginner college
  weight training class.* JSCR 2010. DOI 10.1519/JSC.0b013e3181bc177b.
- Mossman et al. *Autonomy support in sport and exercise settings: a systematic
  review and meta-analysis.* IRSEP 2022. DOI
  10.1080/1750984X.2022.2031252.
- Abrahamson et al. *Garmin-RUNSAFE Running Health Study.* Scand J Med Sci
  Sports 2024. DOI 10.1111/sms.70004.

## 7. Testes

- A1: `SessionDayPreferencesTest`, `ProfileJsonTest`, `ProfileRepositoryTest`,
  `UserDataRepositoryTest`, `MeuCoachDatabaseMigrationTest` (cadeias até v26 +
  25→26 nullable).
- A2: `SessionDayRulesTest`, `WeeklyPlanGeneratorTest` (+13 incl. regressão
  sem preferência, `R-PLAN-12`, dia passado, supressão de nota) + golden
  `G-PLAN-12` (`fixtures/golden/day-preferences/`).
- A3: `PlanReplannerTest` (+9), `PlanUpgradeTest` (+2), `ReplanCopyTest` (+3),
  `ApplyReplanTest` (+2), `ProfilePlanEvaluationStoreTest`,
  `OnboardingViewModelTest`, `ReplanViewModelTest`.
- A4a: `OnboardingValidatorTest` (+8), `OnboardingFormTest`,
  `OnboardingScreenTest` (+8), `ProfileLabelsTest`, `ProfileScreenTest`,
  `TodayExplanationPlanTest`, `ContentVocabularyUiTest`, screenshots
  onboarding/perfil.
- A4b: `WeekDayPreferenceSheetTest` (19), `TodayScreenTest` (7),
  `ContentVocabularyUiTest` (+20 strings), `TodayPlanVersionAuditTest`,
  screenshots da semana; flakes narrow-200 de `TodayLoadChart`/`TodayLoad`
  preexistentes (verdes isolados, goldens intocados).
- A5: gates (`testDebugUnitTest`, `assembleDebug`, `spotlessCheck`,
  `verifyRoborazziDebug`, `check`, `koverVerify`) + validação no aparelho
  pelo roteiro do §10 A5 do plano.

## 8. Rollout

A1 (modelo/persistência) → A2 (motor + `R-PLAN-12` + v13) → A3 (replan +
`DAY_PREFERENCE_CHANGED` + hoje no espaçamento) → A4a (perfil/onboarding) →
A4b (sheet da semana no Hoje) → A5 (este ADR, docs restantes, microcopy e
validação no aparelho). Sem editor por semana futura; se o produto pedir
proveniência exata por hash, uma fatia futura adiciona `dayPreferencesHash`
ao checkpoint/plano (schema v27).
