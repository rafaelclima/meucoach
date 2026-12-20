# Tarefas executáveis — Reauditoria de ciência e dados (19/12/2026)

Backlog derivado de `docs/private/REAUDITORIA_CIENCIA_DADOS_2026-12-19.md` (reauditoria
adversarial da auditoria `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md`),
fatiado para **uma tarefa por sessão de agent de IA**, seguindo a numeração global
(`T-01…T-22` = `docs/TAREFAS_REAUDITORIA_2026-12-17.md`).
Cada tarefa é autônoma: objetivo, contexto/evidência, escopo (faz/não faz), passos,
comandos de verificação e critério de saída mensurável. A evidência numérica completa
(banco real) está nos relatórios privados; aqui os cenários são **sintéticos calibrados
pelo caso auditado** — nenhum dado de saúde real entra em teste, fixture ou commit.

## Decisões do usuário (19/12/2026)

| Bloco | Decisão |
|---|---|
| Semana da prova (F-02) | **`SPORTS_SCIENCE.md` vence**: sem `LONG` na semana civil da prova nem no corte; micro-dose ≤25 min como última sessão intensa (preferencialmente 7–10/10–14 dias); ADR 0030 §2/§8 emendado (T-23). Shakeout `EASY` ≤20 min na véspera decidido pelo usuário 0 em 19/12/2026 (ADR 0088) |
| Sono ausente hoje (F-05) | **Ausente = `null`**: sem herança do sono de ontem; pesos renormalizados (§7.1/R-DATA-02). A tolerância `today−1` sai do builder (T-28) |
| Severidades | Valem as **corrigidas** da reauditoria: F-01/F-03 ALTO; F-02/F-04/F-08 MÉDIO; F-05/F-06/F-07/F-09/F-10/F-11/N-01 BAIXO |
| Execução | Uma tarefa por sessão; T-23 (decisão documental) é o portão das de código da semana da prova (T-25/T-26); T-24/T-27/T-28/T-30 podem correr em paralelo à decisão |

## Como usar (instrução para o agent, colar no início de cada sessão)

```text
Leia AGENTS.md, docs/PROGRESS.md e docs/TAREFAS_REAUDITORIA_CIENCIA_DADOS_2026-12-19.md.
Execute SOMENTE a primeira tarefa pendente da fila indicada no prompt da sessão.
Não mude escopo, não commite, não altere código fora do "Faz" da tarefa.
TDD quando aplicável: escreva o teste que falha antes do código.
Context7 antes de afirmar contrato de biblioteca (Room, Health Connect).
Ao fim: rode os comandos do "Critério de saída", atualize docs/PROGRESS.md
(e ROADMAP.md se a tarefa mexer nele) e reporte o que faltou.
Nunca use dado de saúde real em teste, log ou commit — cenários sintéticos.
```

## Fila de execução (resumo)

| Ordem | ID | Título | Origem | Quando | Quem |
|---|---|---|---|---|---|
| 1 | T-23 | Governança da semana da prova: ADR emenda fonte única (`SPORTS_SCIENCE` vence) | F-02 | Agora (portão) | Agent + decisão sua (shakeout) |
| 2 | T-24 | Janela histórica do preview/replanner ancorada na semana-alvo | F-04 | Agora | Agent |
| 3 | T-25 | Taper: `fitToVolume` pode descartar `EASY` opcional em vez de estourar o alvo | F-01 | Após T-23/T-24 | Agent |
| 4 | T-26 | Semana da prova sem `LONG`; micro-dose na janela 7–10/10–14 | F-02 | Após T-23 | Agent |
| 5 | T-27 | Calibração Tier B nunca usa sessão `QUALITY` ligada como esforço sustentado | F-03 | Agora | Agent |
| 6 | T-28 | Sono ausente = `null`; linhas legadas implausíveis ignoradas/limpas | F-05 | Agora | Agent |
| 7 | T-30 | Calor: `withHeat` recalcula `distanceKm` | F-07 | Agora | Agent |
| 8 | T-31 | Catálogo §13: DOIs/títulos corrigidos + checagem offline de metadados | F-08 | Após P0s | Agent |
| 9 | T-32 | Prontidão: alinhar sono >9h, curva de RHR e confiança×cobertura | F-10 | Após P0s | Agent (+ decisão doc×código por item) |
| 10 | T-33 | Carga/zonas: TRIMP `OTHER`, rTSS×NGP/confiança, aproximação das pace zones | F-10 | Após P0s | Agent |
| 11 | T-34 | `REDUCE` no piso de 20 min: copy honesta | F-09 | Após P0s | Agent |
| 12 | T-35 | Perfil em sincronia: `maxHrObserved`, RHR e proveniência de edição LTHR×pace | F-11/N-01 | Após P0s | Agent |
| 13 | T-29 | Health Connect: confirmar contrato de `stages` e (se aplicável) subtrair `AWAKE` | F-06 | Por último (gate externo) | Agent |

> Nota de numeração: T-29 ficou propositalmente por último apesar do ID menor —
> depende de confirmar a API 1.1.0 do Health Connect (Context7 não a indexa).

---

## T-23 — Governança da semana da prova: fonte única (F-02)

**Status:** ✅ concluída em 19/12/2026 (T-23, docs-only) — decisão do usuário 0: `SPORTS_SCIENCE.md` vence e shakeout `EASY` ≤20 min na véspera; ADR 0088 criado, ADR 0030 emendado parcialmente, `SPORTS_SCIENCE.md` v1.33 e `DECISIONS.md` 2.23 alinhados. Implementação no gerador fica na T-26.

**Quando:** Agora (portão de T-25/T-26) · **Quem:** Agent + decisão sua · **Depende de:** nada
**Contexto:** o código segue ADR 0030 §8 (só barra `LONG` na véspera/dia da prova) e
`SPORTS_SCIENCE.md` §8.6/`R-PLAN-10` dizem "dentro do corte e na semana da prova não há
`QUALITY` longa nem `LONG`". Decisão do usuário (19/12): vale o `SPORTS_SCIENCE.md`.
**Faz:**
1. Perguntar ao usuário (uma pergunta, via ferramenta de decisão) se `EASY` curto de
   shakeout na véspera é permitido e com que teto; registrar a resposta.
2. Criar ADR novo (próximo número livre em `docs/adr/`) ou emendar ADR 0030 §2/§8:
   sem `LONG` na semana civil da prova nem dentro do corte; micro-dose ≤25 min como
   última sessão intensa, preferencialmente 7–10d (5K/10K) / 10–14d (meia/maratona);
   definição explícita do que é "ativação" 24–48h vs shakeout fácil.
3. Alinhar `SPORTS_SCIENCE.md` §8.6, §8.8 (bullet do taper) e §14 (`R-PLAN-10`, `R-PLAN-05 v2`)
   ao ADR; emendar ADR 0030 §8 marcando a revogação parcial; atualizar `docs/DECISIONS.md`.
**Não faz:** mudar código do gerador (é T-26); reescrever o ADR 0030 inteiro.
**Critério de saída:** grep por "sem `LONG`"/"semana da prova" sem contradição entre
`SPORTS_SCIENCE.md`, ADR 0030 (emendado) e o ADR novo; `python3 tools/check_docs.py` verde (se o gate cobrir links).
**Comandos:** `python3 tools/check_docs.py` · revisão manual dos trechos citados.

## T-24 — Janela histórica ancorada na semana-alvo (F-04)

**Status:** ✅ concluída em 19/12/2026 (T-24) — janela histórica ampliada para `MesoCycle.MAX_HISTORY_WEEKS` (12 semanas) em `TodayViewModel`/`ReplanContextBuilder` via `PlanHistoryWindow`; preview de domingo consulta semanas relativas a `nextWeekStart` e o `TodayPreviewGenerator` normaliza a janela ancorada na semana-alvo sem duplicar a semana corrente. Testes de regressão: `sunday preview resolves taper baseline anchored at target week` (05 semanas sintéticas: 3 elegíveis além de 4 → média 108, não fallback 127) e `history window reads up to twelve weeks without duplicating previous week`. Sem mudança de elegibilidade (`TaperBaseline.kt`), fatores de taper, schema, engine version ou ADR; T-26 não foi tocada.

**Quando:** Agora · **Quem:** Agent · **Depende de:** nada
**Contexto:** `TodayViewModel.kt:196` e `ReplanContextBuilder.kt:86` buscam só 4 semanas
relativas à semana corrente; `TodayPreviewGenerator.kt:58` monta referências dessa janela.
No caso auditado o preview da semana da prova perdeu a 3ª semana elegível do baseline de
taper (média de 3 virou fallback "maior semana") só pela âncora móvel.
`TaperBaselineResolver` está correto — quem limita é a busca (ADR 0066 §2.1 manda "caminhar
para trás até reunir 3 elegíveis ou esgotar o histórico"; `MesoCycle.MAX_HISTORY_WEEKS=12`).
**Faz (TDD primeiro):**
1. Teste que falha: `sunday preview resolves taper baseline anchored at target week`
   (cenário sintético com 5 semanas: 3 elegíveis só alcançáveis caminhando além de 4).
2. Buscar semanas relativas a `nextWeekStart` no preview e ampliar a janela em
   `TodayViewModel`/`ReplanContextBuilder` (até 3 elegíveis, teto 12).
3. Manter `previousWeek`/volumeReferences coerentes (sem duplicar a semana corrente).
**Não faz:** mudar elegibilidade (`TaperBaseline.kt`) nem fatores de taper (0,55/0,45).
**Critério de saída:** teste novo verde + suítes `TodayPreview*`/`Replan*` afetadas verdes;
`./gradlew :core:domain:test :app:testDebugUnitTest` (classes tocadas) e `spotlessCheck` verdes.
**Comandos:** `./gradlew :app:testDebugUnitTest --tests "*TodayPreview*" --tests "*Replan*"` · `./gradlew spotlessCheck`

## T-25 — Taper sem inversão: descartar `EASY` opcional (F-01)

**Status:** ✅ concluída em 19/12/2026 (T-25) — `fitToVolume` com `dropOptionalForTaper` descarta dias opcionais de volume (`EASY` sem estrutura e `LONG`) quando os pisos excedem o alvo de taper, preservando micro-estímulo/qualidade estrutural/recuperação; mantém o maior subconjunto que cabe no alvo (ou mínimo com 1 estímulo), declara “semana mínima” só quando o piso do estímulo excede o alvo nomeando o piso real. Testes de regressão: `race week volume is below taper week` (caso sintético auditado: 95→45 vs taper 55) e `taper minimal copy names the stimulus floor when only stimulus exceeds target`; golden `G-TAPER-01` revisado; ADR 0066 §7, `SPORTS_SCIENCE` 1.34, `weekly-plan-v16`, sem schema/migração.

**Quando:** Após T-23/T-24 · **Quem:** Agent · **Depende de:** T-23, T-24
**Contexto:** semana da prova planejada (95 min) maior que a semana anterior de taper
(55 min), ambas acima dos alvos (57/49 min): `fitToVolume` (`WeeklyPlanGenerator.kt:1657+`)
respeita pisos (EASY 20 / QUALITY 25 / LONG 30) e nunca descarta sessão — com 4 dias,
os pisos somam o volume inteiro. O ADR 0066 permite "semana mínima" quando os pisos
impedem a faixa, mas não prevê semana 2 > semana 1.
**Faz (TDD primeiro):**
1. Teste que falha: `race week volume is below taper week` com fixture sintética do caso
   auditado (4 dias, slots 20–60 min, baselines do cenário) — deve falhar hoje (95 > 55).
2. Quando pisos > alvo de taper: descartar dias `EASY` opcionais (nunca o micro-estímulo
   nem a qualidade estrutural) até caber no alvo ou no mínimo com 1 estímulo; manter a
   copy "semana mínima" só quando nem isso couber, nomeando o motivo real.
3. Se a saída do gerador mudar para cenários existentes, subir `ENGINE_VERSION`
   (conferir o valor atual em `WeeklyPlanGenerator`) e atualizar goldens afetados com
   revisão visual dos compares.
**Não faz:** baixar pisos por sessão (20/25/30 são contrato de produto); mudar fatores 0,55/0,45.
**Critério de saída:** teste novo verde; suíte do gerador verde; `check_docs` OK se `SPORTS_SCIENCE`
mencionar o mecanismo novo (atualizar §8.6 na mesma tarefa).
**Comandos:** `./gradlew :core:domain:test --tests "*WeeklyPlan*"` · `./gradlew check spotlessCheck`

## T-26 — Composição da semana da prova (F-02, código)

**Status:** ✅ concluída em 19/12/2026 (T-26) — `RacePlan.allowsLongRun`/`allowsMicroDose` e `longCandidateDays` sem `LONG` na semana civil da prova nem no corte conservador (10 dias 5K/10K, 14 meia/maratona; onde o longão cairia, o dia vira `EASY`/descanso); micro-dose ≤25 min escolhida por `selectMicroDoseDay` na janela preferencial 7–10/10–14 (mais perto do fim), com fallback nomeado em copy e nunca nas 48 h finais/véspera/dia/depois; véspera só 1 shakeout `EASY` ≤20 min sem estrutura/qualidade (alvo só RPE; descanso sem agenda); strides do iniciante também fora das 48 h finais; `PlanReplanner` rejeita `LONG` no corte/semana, ativação nas 48 h e sessão que não seja shakeout na véspera. Motor `weekly-plan-v17`; testes novos em `RaceWeekCompositionTest` (10), `RacePlanTest` (+2) e `PlanReplannerMoveTest` (+3); goldens `G-TAPER-01`/`G-BEGINNER-TAPER-01` sem mudança de valor; sem schema/migração. ADR 0088 implementado, `SPORTS_SCIENCE` 1.35, ADR 0030 §9 e `DECISIONS` 2.25 alinhados.

**Quando:** Após T-23 · **Quem:** Agent · **Depende de:** T-23
**Contexto:** vigente a decisão "`SPORTS_SCIENCE` vence". Hoje `longCandidateDays`
(`WeeklyPlanGenerator.kt:347-351`) só barra véspera/dia; `microDoseCandidateDays`
(`:452-460`) não aplica janela; para iniciante já existe janela em
`selectTaperStridesDay` (`WeeklyPlanQuality.kt:71-111`).
**Faz (TDD primeiro):**
1. Testes que falham: `race week never schedules LONG` (5K e meia/maratona, inclusive
   agenda de 4 dias); `last intense micro-dose prefers 7..10d window`;
   comportamento da véspera conforme o ADR da T-23.
2. Ajustar `longCandidateDays` (excluir semana civil da prova/corte) e a seleção da
   micro-dose (preferência de janela com fallback nomeado na copy), reaproveitando o
   padrão de `selectTaperStridesDay` sem quebrar o iniciante (ADR 0069).
3. Bump de `ENGINE_VERSION` se a saída mudar; goldens revisados um a um.
**Não faz:** mudar a janela do iniciante além do necessário; inventar janela nova sem ADR.
**Critério de saída:** testes novos verdes; suíte do gerador + `WeeklyPlanQuality` verdes;
nenhum golden regenerado sem revisão do compare.
**Comandos:** `./gradlew :core:domain:test --tests "*WeeklyPlan*"` · `./gradlew check spotlessCheck`

## T-27 — Calibração: `QUALITY` ligada nunca é "esforço sustentado" (F-03)

**Status:** ✅ concluída em 19/12/2026 (T-27) — vínculo `planned_sessions.activityId` lido em lote (`getSessionsByActivityIds`/`getLinkedSessionsByActivityId`) e propagado (tipo/`qualityKind`) em `CalibrationPerformance` e `CalibrationCandidate`; `CalibrationCalculator` exclui do candidato Tier B esforços ligados a sessão planejada `QUALITY`/`LONG`, conta `excludedStructuredEfforts` ao lado das exclusões de modalidade e mantém Tier B sem números quando não há candidato; `CalibrationCandidateDetector` leva o vínculo e a tela sinaliza sessão estruturada no pré-preenchimento mantendo a confirmação explícita de TT contínuo; nenhuma gravação sem ação explícita. Sem filtro por variabilidade de pace, mudança de equações, schema, migração ou motor; ADR 0035 §9, `SPORTS_SCIENCE` 1.36, `DECISIONS` 2.26. Testes novos: `CalibrationCalculatorTest` (5), `CalibrationCandidateDetectorTest` (2), `CalibrationFormTest` (3), `CalibrationViewModelTest` (4), `CalibrationScreenTest` (2), `TrainingPlanRepositoryTest` (1); 2 testes de integração falharam antes (376/VDOT 30,8318 em vez de 409 no contínuo; histórico só estruturado ainda virava estimativa).

**Quando:** Agora · **Quem:** Agent · **Depende de:** nada
**Contexto:** no caso auditado, uma sessão planejada `QUALITY/RACE_PACE` intervalada
(2×4 min + recuperações, razão P90/P10 de velocidade 1,38) foi escolhida como melhor
esforço sustentado e gerou o par LTHR/pace do perfil. `CalibrationCalculator.kt:241-248`
escolhe o menor pace médio entre OUTDOOR 20–35 min com FC, sem olhar a sessão ligada;
`CalibrationCandidateDetector` aceita (spread FC ≤30 bpm não separa intervalado de
contínuo — no caso, 29). Alternativa ingênua recusada pela reauditoria: filtrar por
variabilidade de pace também rejeitaria o candidato "contínuo" do caso (LONG com razão
1,32). O separador confiável é o **vínculo com a sessão planejada**.
**Faz (TDD primeiro):**
1. Testes que falham: `interval race-pace session linked to QUALITY is rejected as Tier-B candidate`;
   `steady outdoor run is accepted (with user confirmation)`; `planned LONG does not silently become threshold TT`;
   `treadmill and UNKNOWN remain excluded`.
2. Plumbear o vínculo (tipo/`qualityKind` da sessão ligada a `CalibrationPerformance`/
   candidato e/ou parâmetro no detector — menor mudança que cubra Calculator **e** form),
   mantendo as contagens de exclusão visíveis na tela.
3. Copy da calibração: sinalizar quando o candidato for sessão estruturada (e exigir a
   confirmação de TT contínuo já existente na tela, `CalibrationScreen.kt`).
**Não faz:** recalibrar automaticamente o perfil do usuário real; mudar as equações de
VDOT/limiar; filtrar por variabilidade de pace como critério único.
**Critério de saída:** testes novos verdes; suítes `Calibration*` (domain+app) verdes;
perfil real intocado sem confirmação explícita do usuário.
**Comandos:** `./gradlew :core:domain:test :app:testDebugUnitTest --tests "*Calibration*"` · `./gradlew spotlessCheck`

## T-28 — Sono: ausente = `null` e legado implausível fora das leituras (F-05)

**Status:** ✅ concluída em 19/12/2026 (T-28/F-05) — decisão do usuário 0 aplicada: sono ausente hoje = `null` (sem herdar `today−1`; o sono pertence à data de acordar) e pesos renormalizam. `DailyMetricsReadinessBuilder` usa só o sono de hoje e ignora fora de 180–840; `ReadinessCalculator` e `WeeklyReviewCalculator` tratam fora da faixa como ausente (nunca `SHORT_SLEEP`). Migração `MIGRATION_28_29` (schema v29, testada em `MigrationTestHelper`, sem `fallbackToDestructiveMigration`) anula apenas `daily_metrics.sleepDurationMin` fora da faixa (linhas legadas 26/36/37 entre outras), preservando valores plausíveis e as demais métricas. Faixa 180–840, `SleepNightValidator` e motor (`weekly-plan-v17`) intactos; sem re-sync do Health Connect. Testes novos (7): `DailyMetricsReadinessBuilderTest` (+3: `missing sleep today is not replaced by yesterday`, `stored implausible sleep is ignored by readiness`, limites 180/840), `ReadinessCalculatorTest` (+1), `WeeklyReviewCalculatorTest` (+2) e `MeuCoachDatabaseMigrationTest` (+1, 28→29). `SPORTS_SCIENCE.md` 1.37, ADR 0049 §11, `ARCHITECTURE`/`DATA_MODEL`/`TESTING`/`DECISIONS`/`ROADMAP` atualizados.

**Quando:** Agora · **Quem:** Agent · **Depende de:** nada
**Contexto:** `DailyMetricsReadiness.kt:27-33` aceita sono de `today−1` quando o de hoje
é nulo (no caso auditado inflou o score de 57→68, mesma faixa); linhas legadas de
26/36/37 min (anteriores ao `SleepNightValidator`, commit `66781651`) persistem porque o
sync incremental (`HealthSyncService.kt:109-110`) nunca revisita o passado, e
`WeeklyReview.kt:258-266` lê bruto sem validar 180–840 min (`R-DATA-02`).
**Faz (TDD primeiro):**
1. Testes que falham: `missing sleep today is not replaced by yesterday` (builder →
   `sleep=null`, pesos renormalizados); `stored implausible sleep is ignored by readiness`;
   `weekly review ignores sleep outside 180..840`.
2. Builder: só o sono do dia (data = data de acordar, como já atribui o agregador).
3. Leitura defensiva: readiness e revisão tratam fora de 180–840 como ausente.
4. Limpeza das linhas já persistidas: **primeiro** leitura defensiva; migração/backfill
   de dados só com teste de migração dedicado e sem `fallbackToDestructiveMigration`;
   não apagar dado de saúde sem passo explícito e testado.
**Não faz:** mudar a faixa 180–840 nem o `SleepNightValidator`; re-sincronizar Health Connect inteiro.
**Critério de saída:** testes novos verdes; suítes `DailyMetricsReadiness*`, `WeeklyReview*`,
`HealthSync*` verdes; `koverVerify` se a tarefa for de `:core:domain`.
**Comandos:** `./gradlew :core:domain:test --tests "*Readiness*" --tests "*WeeklyReview*"` · `./gradlew :core:data:test` (se tocar sync)

## T-30 — Calor: `distanceKm` coerente com o pace ajustado (F-07)

**Status:** ✅ concluída em 19/12/2026 (T-30/F-07) — `PrescriptionTargets.withHeat` recalcula `distanceKm` a partir do pace já ajustado, preservando o arredondamento a 0,1 km e o ramo sem pace (RPE, distância `null`); `PrescriptionPolicy.targets` e `DailyPrescriptionEngine` aplicam o calor antes de `forDuration`, derivando a distância do pace ajustado. Fator +3% mantido (piso conservador da faixa 3–8%); sem WBGT, percentual novo ou fator por distância; motor `daily-prescription-v12`, schema e goldens intactos. Teste de regressão `withHeat recomputes distanceKm from adjusted pace` em `TargetPrecedenceTest` (perfil sintético calibrado: pace E 470–526 → HOT 484–541; 20 min 2,4→2,3 km, 30 min 3,6→3,5 km; RPE HOT 4→5 sem pace/distância). `SPORTS_SCIENCE.md` 1.38 (§8.9/§14 `R-PLAN-07`), ADR 0080 §2.3; `TESTING.md` 1.56 (4.690 `@Test`).

**Quando:** Agora · **Quem:** Agent · **Depende de:** nada
**Contexto:** `PrescriptionTargets.kt`: `forDuration()` (l.52-58) calcula `distanceKm` com
o pace pré-calor; `withHeat()` (l.60-73) só altera `pace`/`rpe`. No caso auditado, cards
HOT mostravam pace 484–541 s/km com a distância do pace 470–526 (erro ~0,1 km em 20–30 min).
O fator +3% **permanece** (piso declarado da faixa 3–8%; sem evidência para cravar outro valor para 5K).
**Faz (TDD primeiro):**
1. Teste que falha: `withHeat recomputes distanceKm from adjusted pace` (20 e 30 min,
   pace E de um perfil sintético calibrado).
2. Recalcular a distância a partir do pace já ajustado, preservando arredondamento (0,1 km)
   e o ramo sem pace (RPE).
**Não faz:** inventar WBGT, novo percentual de calor ou fator por distância.
**Critério de saída:** teste novo verde; suítes de targets/prescription verdes; nenhum golden muda sem motivo.
**Comandos:** `./gradlew :core:domain:test --tests "*Prescription*"` · `./gradlew spotlessCheck`

## T-31 — Catálogo de evidências §13 e drift documental (F-08)

**Status:** ✅ concluída em 19/12/2026 (T-31/F-08) — `SPORTS_SCIENCE.md` 1.39 (`evidence 1.2.1`) com DOIs corrigidos de Impellizzeri (`10.1007/s40279-020-01378-6`; *Sports Med* 51(3):581–592, 2021 online 2020), Gabbett (`10.1136/bjsports-2015-095788`), Walsh (`10.1136/bjsports-2020-102025`) e ACSM 2007 (`10.1249/mss.0b013e31802ca597`, PubMed PMID 17277604); títulos completos/desenho de Relph (coorte observacional, mantendo 64,5% de desistência e 19% de lesão), Ooms (estudo controlado, não RCT), Bok, Gabbett, Plews, Saw, Watson, Schubert, Injury 2015 e NATA 2017 (todos conferidos na tabela §3 da reauditoria e no Crossref em 19/12/2026). Errata datada em `PROGRESS.md` para o par LTHR/pace/VDOT de 15/12 (164/376/30,83, não 163/396/28,87), sem reescrever o histórico. Checagem offline nova: `tools/evidence_metadata.json` (DOI→título/ano, 23 EV-* com DOI do §13) conferida por `tools/check_docs.py` sem rede; falhou antes com 17 achados (13 no catálogo: títulos/DOIs/anos; 4 DOIs corretos ainda não usados) e passou depois. Sem troca de evidências, regra, motor, schema ou dado de saúde.

**Quando:** Após P0s · **Quem:** Agent · **Depende de:** nada
**Contexto:** revalidação Crossref/PMC da reauditoria: DOIs de Impellizzeri, Gabbett e
Walsh apontam para outros artigos (ou 404); títulos abreviados de Bok/Ooms/Relph divergem
do registro. Detalhe completo na tabela da reauditoria §3 — **incluindo as duas correções
à correção anterior**: Relph mantém 64,5%/19% (confirmados no texto completo; corrige-se
título/desenho para coorte observacional) e Ooms é "a controlled study" no Crossref.
**Faz:**
1. Corrigir `SPORTS_SCIENCE.md` §13: Impellizzeri `10.1007/s40279-020-01378-6`;
   Gabbett `10.1136/bjsports-2015-095788`; Walsh `10.1136/bjsports-2020-102025`;
   títulos completos de Bok, Ooms e Relph (com desenho correto); manter os números de Relph.
2. Corrigir a frase de drift em `docs/PROGRESS.md` (par LTHR/pace/VDOT da recalibração
   citada) como errata datada — não reescrever o histórico silenciosamente.
3. Checagem offline de metadados: fixture local DOI→título/ano conferida por teste ou
   extensão de `tools/check_docs.py` (sem rede no CI), cobrindo os `EV-*` do §13.
**Não faz:** trocar evidências por outras sem ADR; afirmar metadado sem fonte Crossref/PubMed.
**Critério de saída:** cada DOI do §13 resolve para o título/ano impressos (verificação
registrada na tarefa); `python3 tools/check_docs.py` verde; suíte tocada verde.
**Comandos:** `python3 tools/check_docs.py` · `./gradlew spotlessCheck`

## T-32 — Prontidão: desvios doc×código (F-10, parte prontidão)

**Status:** ✅ concluída em 19/12/2026 (T-32/F-10) — sono ≥7 h = 100 (incl. 560/600/840 min; removida a queda não documentada para 90 acima de 540); curva de RHR `50−10Δ` mantida e documentada no §7.1 (clamp 0–100, saturação em +5; +7 bpm por 2 dias segue override `R-READY-05`); `confidenceFor` passou a calcular cobertura pela soma dos pesos 35/25/25/15 e exige ≥80% para Alta (≥40% ou 2 entradas para Média), com §7.3 definindo cobertura (com os pesos atuais Alta = 4 entradas = 100%). Testes de tabela em `ReadinessCalculatorTest` (+2 métodos, tabela de sono ampliada): sono 560/600/840 = 100, curva RHR de −7 a +7 bpm e matriz de confiança × cobertura. Pesos 35/25/25/15, cortes 70/40, schema, motores e goldens intactos; `SPORTS_SCIENCE.md` 1.40, ADR 0049 §12, `TESTING.md` 1.57 (4.692 `@Test`). Justificativas por item: sono — o §7.1 promete 7–9 h = 100 e o 90 acima de 9 h era regra não documentada; RHR — curva mantida para não recalibrar score sem evidência, agora com fórmula/saturação explícitas e override de +7 separado; cobertura — o código passou a exigir explicitamente o ≥80% prometido no §7.3 e o doc definiu cobertura como soma dos pesos.

**Quando:** Após P0s · **Quem:** Agent (decisão doc×código por item, registrada) · **Depende de:** T-28
**Contexto:** três divergências silenciosas em `ReadinessCalculator.kt`: sono >540 min → 90
(o doc do §7.1 diz 7–9h = 100); score de RHR `50−10Δ` satura em Δ=+5 (doc: +7 = pior);
confiança alta conta componentes sem exigir cobertura ≥80% (§7.3).
**Faz (TDD primeiro):**
1. Testes de tabela que falham para os três pontos (incl. sono de 560 min do caso auditado,
   como fixture sintética).
2. Para cada item: alinhar código **ou** doc, com justificativa de uma linha no PR/diário —
   default recomendado: corrigir o código onde o doc é a promessa ao usuário (sono >9h,
   cobertura), documentar a curva de RHR se for mantida.
**Não faz:** recalibrar pesos 35/25/25/15 nem cortes 70/40 (são convenção de produto registrada).
**Critério de saída:** tabela de testes verde nos três pontos; §7.1/§7.3 e código dizendo o mesmo.
**Comandos:** `./gradlew :core:domain:test --tests "*Readiness*"` · `python3 tools/check_docs.py`

## T-33 — Carga/zonas: documentar ou corrigir os limites (F-10, resto)

**Status:** ✅ concluída em 19/12/2026 (T-33/F-10) — (1) rTSS sem NGP usa o pace médio bruto e o dia passa a carregar `DailyLoad.confidence = MEDIUM` (teste novo `marks rtss from raw pace with medium confidence`, que falhou antes com `confidence` nulo); NGP fica para feature futura própria. (2) Decisão do usuário 0: TRIMP `OTHER`/`UNSPECIFIED` mantém `0,75`/`1,80`, documentado no §6.1 como ponto médio neutro dos coeficientes masculino/feminino (convenção de produto declarada, sem evidência específica), com teste de regressão dos dois sexos. (3) §5.2 documenta que as pace zones são multiplicadores fixos sobre o pace de limiar (aproximação de Daniels, não inversão exata de `%VO2max`); §6.2 alinhado; `PaceZoneCalculatorTest` liga as faixas ao VDOT sintético 30,82 (5K 30:00 → limiar 376 s/km → E 470–526, M 414–432, T 376–387, I 346–357, R 320–338). `SPORTS_SCIENCE.md` 1.41 (`R-ZONE-01 v2` esclarecida), `TESTING.md` 1.58 (4.695 `@Test`); sem mudança de schema, motores, goldens, prontidão, calor ou dados de saúde.

**Quando:** Após P0s · **Quem:** Agent · **Depende de:** nada
**Contexto:** TRIMP `OTHER/UNSPECIFIED` 0,75/1,80 sem fonte (`TrainingLoadCalculator.kt:27-30`);
rTSS com pace médio sem NGP e sem rebaixar confiança como promete §6.2; pace zones por
multiplicadores fixos (`PaceZoneCalculator.kt:25-32`) que são aproximação, não inversão
exata de %VO2max de Daniels. Nenhum mordeu o caso auditado (perfil masculino, todas as
atividades com FC) — é dívida de honestidade documental.
**Faz:**
1. rTSS: sem elevação confiável, usar pace bruto **com confiança rebaixada** (teste novo);
   se NGP entrar um dia, é feature própria fora desta tarefa.
2. TRIMP `OTHER/UNSPECIFIED`: documentar a fonte dos coeficientes no §6.1 ou remover o ramo
   com erro claro — decidir pelo menor risco de regressão silenciosa.
3. Pace zones: registrar no §5/§6 que são multiplicadores sobre o pace de limiar
   (aproximação de Daniels), com teste ligando as faixas a um VDOT sintético conhecido.
**Não faz:** implementar NGP; trocar multiplicadores por tabela nova sem evidência.
**Critério de saída:** testes novos verdes; doc e código coerentes nos três pontos.
**Comandos:** `./gradlew :core:domain:test --tests "*TrainingLoad*" --tests "*PaceZone*"` · `./gradlew spotlessCheck`

## T-34 — `REDUCE` no piso: copy honesta (F-09)

**Status:** ✅ concluída em 19/12/2026 (T-34/F-09) — em sessão `EASY` planejada de 20 min com prontidão âmbar, a duração continua 20 min (piso intacto) e o dia passa a ficar `KEEP` com o motivo e a copy nomeia o piso ("já está no piso de 20 min, então a duração não diminui"), citando `R-READY-03`/`R-PRESC-01` e `EV-SAW-2016`; `REDUCE` só é emitido quando a duração efetivamente diminui. Teste de regressão `amber easy at floor does not claim reduction` em `DailyPrescriptionEngineTest` (falhou antes com `REDUCE`/rationale sem piso e passou depois). `SPORTS_SCIENCE.md` 1.42 (§7.2/§8.7/§8.11/§14 `R-READY-03`/`R-PRESC-02`), `TESTING.md` 1.59 (4.696 `@Test`); sem schema, motores (`daily-prescription-v12`/`weekly-plan-v17`) ou goldens.

**Quando:** Após P0s · **Quem:** Agent · **Depende de:** nada
**Contexto:** em sessão `EASY` planejada de 20 min com prontidão âmbar, o motor persiste
ajuste `REDUCE` sem reduzir nada (`reducedDuration` = `max(20, round(20×0,8))` =
20; `DailyPrescriptionEngine.kt:827-832`). Dano é só de copy honesta.
**Faz (TDD primeiro):**
1. Teste que falha: `amber easy at floor does not claim reduction` (20 min planejados,
   âmbar → duração 20 com ajuste/copy que nomeia o piso ou `KEEP` com motivo).
2. Ajustar rótulo/racional no ramo de redução quando `prescribed == planned` por piso.
**Não faz:** furar o piso de 20 min nem transformar redução de volume em redução de intensidade disfarçada.
**Critério de saída:** teste novo verde; suíte `DailyPrescription*` verde; copy revista em pt-BR.
**Comandos:** `./gradlew :core:domain:test --tests "*DailyPrescription*"` · `./gradlew spotlessCheck`

## T-35 — Perfil em sincronia com os dados observados (F-11/N-01)

**Status:** ✅ concluída em 19/12/2026 (T-35/F-11/N-01) — `ProfileSyncCalculator` puro: atividade importada com pico acima de `maxHeartRateObserved` gera oferta de atualização e a média de FC de repouso dos últimos 7 dias (≥3 dias válidos, divergência ≥3 bpm) gera proposta com confirmação explícita na tela de perfil; importação e Health Connect nunca alteram o perfil (testes em `ProfileViewModelTest`, `StagedImportProcessorTest`, `HealthSyncServiceTest`). Edição manual de LTHR/ritmo no perfil: campo de ritmo opcional (2:30–15:00/km), `CalibrationManualCheck` pede confirmação quando diverge da estimativa Tier B (≥5 bpm ou ≥10 s/km), cancelar não grava e confirmar grava `vdotSource = MANUAL` + data, limpa referência Tier A e deriva VDOT do ritmo a 88%; edição não relacionada preserva a proveniência; `MANUAL` não gera previsão de prova, não libera cold-start e não conta como calibração. Testes novos (24): `ProfileSyncCalculatorTest` (3), `CalibrationCalculatorTest` (+1), `RaceTimePredictionTest` (+1), `ColdStartAllowanceTest` (+1), `CoachProgressLabelsTest` (+1), `ProfileViewModelTest` (+4), `ProfileScreenTest` (+2), `OnboardingValidatorTest` (+4), `OnboardingViewModelTest` (+3), `OnboardingScreenTest` (+2), `StagedImportProcessorTest` (+1), `HealthSyncServiceTest` (+1). ADR 0089 (e emenda ADR 0036 §11), `SPORTS_SCIENCE.md` 1.43 (§4.1/§4.5/§14 `R-PROFILE-01`/`R-CAL-05`), `TESTING.md` 1.60 (4.720 `@Test`), golden `onboarding-routine-dark` regravado após o campo novo; sem schema, migração ou bump de motores (`weekly-plan-v17`/`daily-prescription-v12`).

**Quando:** Após P0s · **Quem:** Agent · **Depende de:** T-27 (proveniência de calibração)
**Contexto:** no caso auditado, `maxHeartRateObserved=185` com atividade de pico 186 já
importada; RHR do perfil (55) dessincronizado das médias recentes (~49–50 Health Connect);
e o par LTHR×pace oscilou (164/376 → 185/376 → 164/376) sem registro de proveniência nas
edições manuais. Efeito numérico pequeno hoje; o risco é o perfil virar fonte silenciosa de erro.
**Faz (TDD primeiro):**
1. Testes: atividade importada com pico > `maxHrObserved` gera oferta/aviso de atualização
   (nunca alteração silenciosa); edição manual de LTHR/pace divergente do candidato
   calculado pede confirmação e grava proveniência (`vdotSource`/data coerentes).
2. RHR do perfil: mostrar conferir/atualizar a partir da média recente quando houver
   divergência material (proposta na tela de perfil, confirmação do usuário).
**Não faz:** sobrescrever perfil automaticamente a partir de importação ou do Health Connect.
**Critério de saída:** testes novos verdes; nenhum caminho grava LTHR/pace/`maxHrObserved`
sem ação explícita do usuário.
**Comandos:** `./gradlew :core:domain:test :app:testDebugUnitTest --tests "*Profile*"` · `./gradlew spotlessCheck`

## T-29 — Health Connect: contrato de `stages` (F-06)

**Status:** ✅ concluída em 19/12/2026 (T-29/F-06) — contrato do Health Connect 1.1.0 confirmado no AAR local `connect-client-1.1.0.aar` (`SleepSessionRecord.stages: List<Stage>`, 8 tipos incl. `AWAKE`/`AWAKE_IN_BED`/`OUT_OF_BED`, estágios dentro de `start..end` e sem sobreposição) e na documentação oficial (escrita de estágios é opcional); Context7 não indexa a versão exata 1.1.0 e serviu a doc atual. A semântica do provedor em uso (Zepp) não é observável no backup (só `daily_metrics` agregado) — **hipótese não confirmada** (severidade BAIXO). Decisão: manter o comportamento atual contando `start..end` sem subtrair `stages`; limitação documentada em `SPORTS_SCIENCE.md` 1.44 (`R-DATA-02`, §9.3, §15), ADR 0049 §13 e `DATA_MODEL.md` §6; teste de regressão `HealthConnectSleepStagesTest` com `SleepSessionRecord` fake e estágio `AWAKE` de 60 min dentro de 8 h trava 480 min (não 420). Faixa 180–840, `SleepNightValidator`, schema, Room e motores intactos.

**Quando:** Por último (gate externo) · **Quem:** Agent · **Depende de:** confirmar a API 1.1.0
**Contexto:** `HealthConnectDailySource.kt:108` mapeia só `start/end` e descarta `stages`.
Context7 confirma que `SleepSessionRecord.stages` existe (8 tipos, incluindo `AWAKE`,
`AWAKE_IN_BED`, `OUT_OF_BED`) e que escrever estágios é **opcional**; a versão 1.1.0 exata
não está indexada no Context7.
**Faz:**
1. Confirmar no artefato/schema do Health Connect 1.1.0 e na doc oficial como o provedor
   em uso escreve `stages` (sessão já é só-sleep ou inclui acordado?).
2. Se houver `AWAKE` dentro da sessão: teste com fake (`SleepSessionRecord` com estágio
   acordado de X min → sono = total − X) e propagar estágios por `HealthSleepSession`
   até o `SleepNightValidator`, sem estágios mantendo o comportamento atual.
3. Se não for confirmável: fechar como limitação documentada em `SPORTS_SCIENCE.md`
   (R-DATA-02) com teste que trava o comportamento atual — não inventar subtração.
**Não faz:** assumir `AWAKE` sem evidência do provedor; mudar a faixa 180–840.
**Critério de saída:** ou teste novo com estágios verde, ou limitação documentada +
teste de regressão do comportamento atual; decisão registrada em `PROGRESS.md`.
**Comandos:** Context7 (Health Connect) antes de afirmar qualquer contrato ·
`./gradlew :core:data:test :core:domain:test --tests "*Health*"` · `./gradlew spotlessCheck`

---

## Fora de escopo desta fila

- Recalibrar o perfil real do usuário 0 (só com confirmação dele, via T-27/T-35).
- Novo percentual de calor, NGP, WBGT (sem evidência nova).
- Itens adosados das auditorias anteriores já cobertos por T-01…T-22 ou pelo roadmap.
- Qualquer migração de schema não exigida acima; se uma tarefa concluir que precisa,
  parar e registrar ADR + teste de migração na própria tarefa antes de codar.
