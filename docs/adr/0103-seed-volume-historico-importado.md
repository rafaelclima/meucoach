# ADR 0103 — Seed de volume a partir do histórico importado (atletas que já treinam)

**Status:** Aceito pelo usuário 0 em 28/12/2026 (decisões registradas: base do seed = máximo das últimas 4 semanas importadas; escopo da fatia 1 = completa, sem UI nova) — fatias 1–3 implementadas na mesma worktree em 28/12/2026 (fatia 3 com **filler honesto** decidido pelo usuário 0: qualidade 60 sem escalar repetições).
**Data:** 2026-12-28
**Escopo:** `core/domain` (`VolumeProgression`, `VolumeReference`, `WeeklyPlanGenerator`, `ExplanationCatalog`), borda em `:app` (`VolumeReferenceProjection` + chamadores), `SPORTS_SCIENCE.md` §8.3/§14, `ROADMAP.md`/`PROGRESS.md`. Sem schema Room, sem dependência nova, sem API nova de biblioteca.
**Relacionados:** ADR 0038 (progressão por volume realizado), ADR 0050 (volume real e treino extra; §8 deixou o backfill fora de escopo), ADR 0090 (dose inicial `NO_HISTORY`/`R-PLAN-15`), ADR 0053 (cold-start; rejeitou seed autodeclarado), ADR 0046 (carga confiável), ADR 0026 (cobertura de carga), ADR 0042 (graduação), ADR 0066 (taper), ADR 0041 (mesociclo).

---

## 1. Contexto

Auditoria de produto (28/12/2026, 4 frentes: onboarding, motor, backfill, docs×código) sobre o migrante que já treina:

- O onboarding de 3 passos não coleta volume atual, longão atual, pace fácil nem tempo de prática; `AthleteProfile` não tem esses campos. `experience` default é `BEGINNER`, chips sem critério — e a própria copy admite que “a base inicial é a mesma para iniciante e intermediário”.
- Importar FIT/TCX/GPX antigo já alimenta a **carga** retroativamente (CTL/ATL/ACWR, burn-in de 180d), mas **nunca** a **base de volume**: `VolumeReferenceProjection` só emite referências para semanas com plano persistido e `VolumeProgression.isUsableVolumeReference` exige `hasPlan` — “semana sem plano nunca é referência, mesmo com corridas fortes” (ADR 0050 §2.2; `VolumeProgression.kt:171`).
- Resultado: quem importa 8 semanas de 300 min/semana e declara `ADVANCED` recebe a dose inicial de `NO_HISTORY` (200 min/sem, `InitialDosePolicy` ADR 0090) e reconstrói o volume a +6%/semana sobre os minutos que o **próprio plano** mandou — meses de subtreino para quem obedece, atalho para quem treina por fora (extra conta como volume forte, ADR 0050). Caps por sessão (fácil ≤60, qualidade ≤45, longão ≤150/180) também não escalam com fitness comprovado (achado SEG-02 da auditoria geral, sem ADR até aqui).
- O motor fora isso é individualizado: paces relativos ao limiar do atleta, gates por carga/prontidão próprios, taper pela média demonstrada, progressão sobre volume forte real. O problema é de **bootstrap**, não de personalização contínua.

O ADR 0053 rejeitou seed **autodeclarado** no onboarding (“corro 3×40min” digitado infla base sem evidência). Atividade importada é outra classe de evidência: já é a fonte única de `StrongRun` (nunca `MANUAL`, `VolumeReference.kt:24`), com dedup no import (SHA-256 + tolerância semântica ±1s/±2s/±1%).

## 2. Decisão

### 2.1 Fatia 1 (esta entrega): seed mantenedor de volume a partir de atividades importadas

Novo caminho **isolado** em `VolumeProgression.decide`, consultado somente quando não existe referência planejada utilizável (o `NO_HISTORY` atual) e a semana-alvo não é especial:

1. **Elegibilidade por semana importada** (referência sem plano, emitida pela projeção): `!specialWeek`, dentro da janela de 4 semanas (`weekStart ∈ [target−4sem, target)`), `strongSessions ≥ 2` e `strongMinutes ≥ 60` — só `RUNNING`/`TREADMILL` não-`MANUAL` (garantido pela projeção `StrongRun`).
2. **Hábito, não ocorrência**: exigem-se **≥2 semanas elegíveis** na janela. Uma semana isolada pode ser prova, viagem ou retorno de férias.
3. **Frescor por data da atividade**: a semana elegível mais recente precisa estar em `[target−14d, target)` (granularidade semanal: segunda-feira em `target−7d` ou `target−14d`). Importar hoje um histórico encerrado há 3+ semanas **não** semeia — cai na dose inicial por experiência (ADR 0090), como hoje.
4. **Base = máximo** dos `strongMinutes` das semanas elegíveis — mesma estatística de `R-PLAN-01` para planos (decisão do usuário 0 em 28/12/2026). O risco de semana de pico (ex.: pré-lesão) é aceito e mitigado pelas travas 2–3, pelo teto de disponibilidade declarada e pelos gates diários de prontidão/carga; fica registrado como risco residual (§5).
5. **Mantenedor apenas**: `growthPercent = 0` sempre; alvo = `min(base, teto de disponibilidade)`, com o mecanismo existente de “semana mínima” se os pisos superarem o alvo. O +6% normal só volta com ≥1 semana **do plano** ≥80% forte + todos os gates (ACWR confiável 0,8–1,3 etc.) — sem plano não há adesão, e adesão `null` nunca é 100%.
6. **Novo bloqueio auditável** `VolumeGrowthBlock.SEEDED_FROM_IMPORTS` e nova regra **`R-PLAN-17`** (`LIMITED`, evidências `EV-GABBETT-2016`/`EV-SEILER-2010` já catalogadas) emitida no lugar de `R-PLAN-01` quando o seed aplica. Confiança do plano **forçada para `LOW`** na semana semeada (há evidência de minutos, mas sem intenção/adesão e com ACWR provavelmente em calibração).
7. **Copy honesta obrigatória**: o rationale nomeia a origem importada, a semana e os minutos da maior semana recente, e que não há aumento na primeira semana; omitida a nota de treino extra (não há plano base) e suprimido o hint de “semana anterior abaixo de 80%” (não havia plano para concluir). Bump `weekly-plan-v20 → v21`.
8. **Precedências intactas**: semana-alvo especial (deload/taper/prova/recuperação/peak) ignora o seed; `BEGINNER` com histórico semeado recebe o volume demonstrado, mas continua **sem `QUALITY`** (`R-PRESC-04`, ADR 0042) — o rótulo governa intensidade, não minutos demonstrados; seed não sugere nem aplica troca de nível e não alimenta o cold-start (ADR 0053 exige VDOT Tier A/B).
9. **Ponte pós-Começo**: semana elegível ao seed conta como referência forte utilizável para suprimir a ponte 25→45 (`hasUsableReference` passa a enxergar o seed), conforme ADR 0090 §2.3.

### 2.2 Plumbing (menor raio de explosão)

- `VolumeReferenceProjection.build` ganha `anchorWeekStart: LocalDate? = null`. Com âncora, emite também referências sem plano (`VolumeReferenceBuilder.build(monday, null, runs)` — forma já existente: `plannedMinutes=null`, `createdOn=null`, `specialWeek=false`) para segundas-feiras em `[anchor−12sem, anchor)` **sem plano** (plano vence na fusão). Sem âncora (legado/testes/graduação), comportamento idem ao atual. `strongRuns` **não** é filtrado pela janela do seed (a graduação consome a lista cheia).
- Âncora passada nos chamadores de produção que consomem `.references`: Hoje (geração e ciclo), prévia de domingo, `ReplanContextBuilder` e Perfil/ciclo. `LevelGraduationContextBuilder` fica sem âncora.
- `createdOn=null` é **invariante** das referências importadas: `MesoCycle.isLoadWeek` (deload/streak), `TaperBaselineResolver` (média de 3 semanas planejadas, ADR 0066) e a adesão da graduação continuam baseados só em planos — semana importada não vira semana forte de mesociclo, não distorce taper e não sobe nível. Sintetizar `createdOn = weekStart` nas importadas está proibido (ligaria o deload espúrio).
- Efeito conhecido e aceito: `CycleOverviewCalculator` passa a ver histórico de carga importado (`hasLoadHistory=true`; descarga condicional pode aparecer como leitura `CONDITIONAL`/`LOW`) — honesto, sem edição no arquivo. O hash do replanner muda uma vez para quem tem histórico pré-plano (reescrita continua exigindo trigger/confirmação, ADR 0028).

### 2.3 Fatias seguintes (registradas, não implementadas aqui)

- **Fatia 2 — onboarding “já treino” (Via A, sem schema) — IMPLEMENTADA em 28/12/2026**: ramo condicional no passo 0 (espelho do Começo, gate estrutural `runAnswer == RUNS_20` + só criação) coletando dias/semana (1–7), minutos/semana (30–2.400) e longão atual (10–400, ≤ minutos da semana) — pré-preenchem `weeklyAvailability` no passo 1 (`ceil(min/sem ÷ dias/sem)` no `toggleDay`; dia de longão preferido elevado ao longão declarado) sem inventar dia da semana. Última prova/TT opcional em trio “tudo ou nada” (distância em km numérica 1–100, data não futura, tempo 8min–3h via `TargetTimeParts`): se ≤56d e elegível, aplica como Tier A no primeiro save via equações públicas do `CalibrationCalculator` (mesmos gates/faixas do `calibrate()`, sem perfil provisório), com precedência sobre o pace manual do passo 2, `vdotSource=PERFORMANCE`, referência da prova e `vdotCalibratedAt = hoje` (espelho de `CalibrationViewModel.save()`); o LTHR manual fica como fallback (sem FC média coletada, Tier A não gera LTHR) e preview do ritmo/VDOT aparece no passo 0. Prova >56d simplesmente não calibra (não é erro). Sugestão de `experience` pré-selecionada enquanto o usuário não toca nos chips (≥300 min/sem ou longão ≥120 → `ADVANCED`; ≥120 min/sem ou ≥3 dias com ≥90 → `INTERMEDIATE`; convenção `LIMITED` calibrável). As respostas declaradas **não persistem** (só os derivados no perfil) — persistir exigiria Room v36 (Via B), só com requisito explícito.
- **Fatia 3 — caps por sessão escalados pela base demonstrada — IMPLEMENTADA em 28/12/2026**: gate único `ADVANCED` + base demonstrada ≥300 min/semana (`VolumeProgression.demonstratedBaseMinutes`: máximo planejado utilizável ou seed importado, mesma janela de 4 semanas) → fácil ≤75, qualidade ≤60, longão ≤210 (`weekly-plan-v22`). Decisão filler×repetições (usuário 0, 28/12/2026): **filler honesto** — templates de qualidade não escalam repetições; os minutos acima do template são declarados na copy como rodagem leve (“Complete os N min restantes em ritmo leve”, `WorkoutStructure.steps()`). Pisos, share de 28%, rampa do iniciante, taper e deload intactos; tetos são tetos (o total segue a base/gates e `fitToVolume` só encolhe); fallback sem plano (`WorkoutRecommender`) não escala. Depende do seed da fatia 1 para o gate existir para quem chega.
- **Conectores/backfill**: leitura de `ExerciseSessionRecord` do Health Connect (FR-007; >30 dias exige `PERMISSION_READ_HEALTH_DATA_HISTORY`), import de ZIP (export Strava/Garmin), sync de conta — seguem o roadmap (Fase 2/3), fora deste ADR.

## 3. Alternativas consideradas

| Alternativa | Por que não (nesta fatia) |
|---|---|
| Mediana das semanas importadas (+ teto pela última) | Mais robusta contra pico pré-lesão, mas desvia da estatística única de base (`R-PLAN-01` = máximo demonstrado) e foi rejeitada pela decisão do usuário 0 em 28/12/2026; as travas de elegibilidade/frescor/mantenedor mitigam o risco sem trocar a estatística. |
| Última semana importada como base | Volátil: semana parcial, illness week ou fim de taper subestimam quem está estável. |
| Relaxar `hasPlan` globalmente em todos os consumidores | Superfície desnecessária: mesociclo, taper e graduação têm semânticas próprias ligadas a planos; o seed é escopo de volume, não de intenção. |
| +6% já na primeira semana semeada | Sem adesão planejada e sem ACWR confiável, crescer sobre dose não contextualizada viola “sem dados, não aumentar” (ADR 0046/0038). |
| Teto do seed pela experiência declarada (ex.: `BEGINNER` ≤110) | Ignora minutos demonstrados e recria o loop perverso do ADR 0050 (“treina por fora, é segurado”); o rótulo continua governando qualidade/graduação. |
| Seed autodeclarado no onboarding | Já rejeitado no ADR 0053 §3 — inalterado: só atividade importada (`StrongRun`, fonte ≠ `MANUAL`) prova o seed. |
| Exigir FC/pace nas sessões do seed | Excluiria quem tem duração real sem sensores utilizáveis; duração já é a evidência de volume do ADR 0050 §2.2, e o gate objetivo de carga continua protegendo a qualidade separadamente. |

## 4. Critérios de aceite (TDD)

1. **Regressão do iniciante**: sem histórico → `NO_HISTORY` → dose inicial 110/160/200 (`R-PLAN-15`) inalterada; suítes `NO_HISTORY`/ponte existentes verdes sem edição de assert.
2. **Veterano estável**: 2+ semanas elegíveis (≥2 sessões, ≥60 min, última ≤14d) → alvo = máximo importado capado pela agenda, `growthPercent=0`, confiança `LOW`, `R-PLAN-17` emitida (sem `R-PLAN-01`/`R-PLAN-15`), rationale citando histórico importado.
3. **Guards**: 1 semana elegível → `NO_HISTORY`; semanas de 1 sessão → inelegíveis; última corrida há 3+ semanas → `NO_HISTORY`; teto de agenda corta a base com `cappedByAvailability=true`.
4. **Precedências**: referência planejada utilizável vence o seed (caminho normal intacto); semana-alvo especial ignora o seed; `BEGINNER` semeado recebe volume **sem** `QUALITY`.
5. **Não-efeitos colaterais**: mesociclo não conta semana importada como forte (sem deload espúrio); taper segue `NO_HISTORY` para só-importado; projeção sem âncora mantém o comportamento legado; determinismo (ordem das atividades não muda o seed).
6. **Transição**: após 1 semana do plano ≥80% forte com gates verdes, a semana seguinte volta ao caminho normal (+6% sobre a base planejada) sem somar o seed de novo.

## 5. Consequências e riscos residuais

- **Positivas**: o migrante com evidência real deixa de pagar meses de rampa; o iniciante sem evidência não muda nada; o motor continua determinístico, auditável (`R-PLAN-17` + rationale + hash via referências) e sem schema novo. A assimetria “obediente punido” some: seguir o plano e treinar por fora passam a convergir para a mesma base demonstrada.
- **Risco aceito (máximo)**: semana de pico pré-lesão dentro da janela/frescor vira base mantida na semana 1; mitigado por elegibilidade (≥2 sem × ≥2 sessões), frescor ≤14d, teto da agenda declarada, tetos por sessão existentes e redução diária por prontidão/carga. Lesão ≤14d só é capturada pelo check-in do dia (`recentRunningProblem` é copy-only, ADR 0093).
- **Risco aceito (intenção invisível)**: semana importada de taper/deload/prova conta como normal (sem plano não há `specialWeek`); o máximo pode tomá-la como base — direção de manutenção demonstrada, autocorrigível na semana seguinte pelo caminho normal.
- **Limites conhecidos (fatias seguintes)**: disponibilidade continua 100% declarada (nada infere a agenda real); rampa de longão do iniciante e `previousSundayLong` seguem lendo só planos; mesociclo não aprende com semanas importadas; caps por sessão seguem absolutos até a fatia 3; sem ZIP/sync/HC-corridas até os conectores do roadmap.
- **Fora**: UI nova, schema, dependência, mudança de gates de qualidade/carga/prontidão, CB/Coach Livre (o seed só alimenta o motor determinístico; números pessoais da conversa continuam vindos de ferramentas, ADR 0097/0099).
