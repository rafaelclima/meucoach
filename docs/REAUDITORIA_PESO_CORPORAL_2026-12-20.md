# Reauditoria adversarial — peso corporal e prescrição — MeuCoach

**Data da reauditoria:** 20/12/2026
**Commit auditado:** `31ee0e1dfff1c7a5d6f7c7ffdadb2a786409ef02` (`dev`, 19/12/2026 22:22 -0300)
**HEAD no momento da reauditoria:** `31ee0e1dfff1c7a5d6f7c7ffdadb2a786409ef02` — idêntico ao auditado.
**Documento reauditedo:** `docs/AUDITORIA_PESO_CORPORAL_2026-12-20.md` (341 linhas, não rastreado no git no momento da leitura)
**Ambiente:** Linux, OpenJDK Temurin 17.0.2+8, Gradle wrapper do projeto (9.8.2 conforme `AGENTS.md`). Android SDK não foi inspecionado diretamente; o build de `core:domain` (JVM puro) não depende dele.
**Natureza:** reauditoria estática adversarial (código/docs/testes) + reprodução executável de `I-01`/`I-02` via teste temporário **não commitado e removido** + verificação bibliográfica de literatura via DOI/PubMed/editoras. Sem aparelho, sem dados reais de saúde, sem alteração de produção/testes/docs existentes. Único arquivo criado: este relatório.

> Método: cada alegação da auditoria original foi tratada como falsificável. Documento (`SPORTS_SCIENCE.md`, ADRs, `DATA_MODEL.md`) foi tratado como alegação, não como prova; o veredito apoia-se em código, testes executados ou fonte primária externa.

---

## 1. Cabeçalho de execução

### 1.1 Estado do repositório

```bash
git rev-parse HEAD
# 31ee0e1dfff1c7a5d6f7c7ffdadb2a786409ef02
git status --short
# ?? docs/AUDITORIA_PESO_CORPORAL_2026-12-20.md
# ?? docs/PROMPT_AUDITORIA_PESO_CORPORAL_2026-12-20.md
git log --oneline 31ee0e1d..HEAD
# (vazio — HEAD não avançou; nenhum diff a registrar)
```

Os dois arquivos não rastreados já existiam antes desta reauditoria (auditoria original + prompt). Nenhum outro arquivo foi alterado.

### 1.2 Comandos executados e resultados

| Comando | Resultado | Duração |
|---|---|---|
| `grep -rnE '\b(weightKg\|heightCm\|bmi\|BMI\|imc\|IMC\|bodyMass\|bodyFat\|leanMass)\b' core/domain/src/main --include='*.kt'` | **Sem saída** (confirmado) | instantâneo |
| `grep -rnE '\b(weightKg\|heightCm)\b' app/src/main --include='*.kt'` | 16 linhas, só `OnboardingForm.kt`, `OnboardingScreen.kt`, `ProfileScreen.kt` | instantâneo |
| Greps de `BodyMeasurement\|WeightRecord\|BodyFatRecord`, `painScale\|talkTest\|runningSec`, `R-START-02` (código), `bmi\|imc` (todo `src/main`), baixo impacto/cross-training, `bridge\|ponte` em `.kt` | Vazios, exceto falsos positivos conhecidos (`StoryExportFailureStore.kt:12` "bridges") | instantâneo |
| Teste temporário `TempReauditTest` (criado, executado, **removido**): iniciante 4×60, 6×60 e par 60 kg vs 100 kg | `BUILD SUCCESSFUL in 2s`; saída: `REAUDIT_4x60 ... weekly=160`, `REAUDIT_6x60 ... weekly=250`, `REAUDIT_WEIGHT a=160/... b=160/...` idênticos | ~2,8 s (parede) |
| `./gradlew :core:domain:test --tests WeeklyPlanGeneratorTest --tests VolumeProgressionTest --tests StartToRunPrescriptionTest --tests LongRunSizingTest --console=plain` | `BUILD SUCCESSFUL in 563ms` — **FROM-CACHE** (resultados em cache; ver ressalva em §1.3 e N-02) | ~0,6 s |

### 1.3 O que não foi possível executar/verificar

- `./gradlew check` completo, testes instrumentados, execução em aparelho: **não executados** (escopo JVM desta reauditoria; o teste temporário executou de fato porque era código novo, sem cache).
- Leitura integral de artigos atrás de paywall: para `E-01` foi lido o texto completo aberto na PLOS; para os demais, abstract/editora/PubMed. Detalhes temporais de `E-13`/`E-14` não foram reextraídos do texto completo (veredito PARCIAL nesses IDs).
- Efeito clínico real de qualquer mudança: **NÃO VERIFICÁVEL** sem piloto (ver §8).

---

## 2. Veredito executivo

**V-01: CONFIRMADO.** O núcleo factual da auditoria original está correto e foi reproduzido por execução: peso/altura não são lidos em `core/domain/src/main`; perfis idênticos exceto peso recebem plano idêntico (provado por execução, não só por leitura); o iniciante sem histórico forte no plano padrão recebe 160 min/semana (4×60) ou 250 min/semana (6×60); a ponte pós-Começo e `R-START-02` estão documentadas e ausentes do motor; não há sessão/modalidade/copy de baixo impacto.

| ID | Veredito | Síntese |
|---|---|---|
| K-01 | **CONFIRMADO** | Peso sem efeito na prescrição; só perfil/export. |
| K-02 | **CONFIRMADO** | Volume inicial sem histórico = teto da agenda; entregue 160/250 min executado. |
| K-03 | **CONFIRMADO** (condicional) | Verdadeiro para usuário manual-only pós-formatura; com atividades importadas `ACTIVITY` ligadas a planos, pode haver referência forte (a auditoria declara essa condição em `I-04`, mas a manchete K-03 a omite). |
| K-04 | **CONFIRMADO** | Dor grosseira; `R-START-02` ausente; quantificação da reauditia torna o gap ainda mais claro (§3.3). |
| K-05 | **CONFIRMADO** | Sem cross-training/baixo impacto; esteira só como regime de qualidade/calor. |
| K-06 | **CONFIRMADO** | Não ajustar pace/VDOT por kg é defensável; problema é dose inicial/carga absoluta/calor/baixo peso. |
| K-07 | **CONFIRMADO** | Evidência observacional, bidirecional por lesão, não sustenta gate por IMC nem prescrição de emagrecimento. |

**Os 5 pontos em que esta reauditoria altera ou qualifica a original:**

1. **`I-02` deixa de ser inferência e vira fato executado** — mas com uma ressalva que a original subestima: o plano semanal de 160/250 min é o plano *semanal*; o gate diário (`DailyPrescriptionEngine`) pode reduzir/downgrade no dia conforme prontidão/carga. A original menciona isso na coluna de falsificação, mas K-02/P-02 leem como dose entregue certa. O risco real é "o plano semanal prescrito é esse", não "toda sessão será executada nesse tamanho".
2. **`R-03` e a metade `IMC≥30` de `R-01` são mais arriscadas do que a auditoria sugere**: rotear/dosear por IMC é, funcionalmente, um gate diferenciado por IMC, em tensão direta com o ADR 0087 (M-11: "IMC não é gate"). A auditoria rotula "contexto suave (não gate)", mas se o contexto muda dose/roteamento, ele **é** um diferenciador com efeito de gate. Exige ADR novo, bump de fingerprint/hash e revisão de UX antiestigma antes de qualquer implementação — não é P1 executável direto.
3. **Erro factual menor em `E-18`**: a auditoria afirma "7.650 militares"; o abstract (PMID 36342147) compara **745 casos + 4.290 controles = 5.035**. Direção e efeito (+3%/unidade) estão certos; o N está errado ou não explicado. Não muda a conclusão, mas enfraquece a confiança numérica da tabela.
4. **`D-01` está superdimensionado**: `SPORTS_SCIENCE §9.4` já contém, no mesmo bloco, a decisão do ADR 0087 ("o IMC não é gate... a copy educativa vale para qualquer IMC e não libera nem bloqueia treino"). O drift real é entre a promessa de cross-training da primeira frase e o código — não uma contradição não resolvida dentro do documento. Veredito PARCIAL.
5. **`I-04` compara grandezas diferentes**: "75 min de corrida/semana" (tempo correndo na semana 12) vs "160 min/semana" (duração total prescrita). O total da semana 12 é 105 min (3×35, incluindo aquecimento/caminhada). O salto em tempo correndo é até maior do que a auditoria sugere, mas a manchete mistura corrida vs duração total — correção de enquadramento, não de direção.

Nenhum achado central foi REFUTADO. A auditoria original é incomumente precisa nos fatos de código; seus problemas concentram-se em enquadramento de recomendações dependentes de peso (§6) e em dois detalhes numéricos/documentais.

---

## 3. Tabela de verificação por ID

### 3.1 Fatos de código (C-01..C-20)

| ID | Alegação resumida | Veredito | Evidência reproduzível | Correção/observação |
|---|---|---|---|---|
| C-01 | `core/domain/src/main` não lê peso/altura/IMC/composição | **CONFIRMADO** | Grep do §1.2 vazio; `grep -rn "height" core/domain/src/main` só retorna imagem/layout (`ArtPhoto.kt:34,83`, `ArtLayout.kt:25,48`) | O parêntese da auditoria ("único match é `ArtPhoto.kt:34`") é impreciso — há outros `height` não corporais. Não afeta a tese: `heightCm`/`weightKg` = zero matches. Ver N-03. |
| C-02 | Peso/altura opcionais, persistidos, exibidos como resumo | **CONFIRMADO** | `app/src/main` 16 linhas só onboarding/profile; `strings.xml` "Altura (opcional)"/"Peso (opcional)"; `AthleteProfile.kt:95-96`; `ProfileMapper.kt:21-22,54-55` | Linhas conferem (OnboardingScreen 446-456). |
| C-03 | Fingerprints/snapshot/hash excluem peso/altura | **CONFIRMADO** | `PlanningFingerprint.kt` comentário explícito + snapshot sem os campos; `PlanningSnapshotJson.kt` allowlist; `DailyPrescriptionHash.kt` canonical sem peso/altura; testes `PlanningFingerprintTest.kt:51,141` usam `weightKg` só para provar exclusão | Nenhum caminho indireto encontrado (Coach, reflexão, serialização): grep em `coach-contract` e diretórios coach também vazio. |
| C-04 | Export inclui peso/altura; sem histórico/`BodyMeasurement` | **CONFIRMADO** | `UserDataRepository.kt:229-230`; grep `BodyMeasurement\|WeightRecord\|BodyFat` vazio em código-fonte (excluído `build/`) | — |
| C-05 | `ProfileSyncCalculator` só FCmáx e FCrepouso | **CONFIRMADO** | `ProfileSyncCalculator.kt:38` (`maxHeartRateUpdate`), `:50` (`restingHeartRateUpdate`); grep `weight\|height` vazio no arquivo | — |
| C-06 | VDOT/zonas pace/FC sem peso | **CONFIRMADO** | `CalibrationCalculator.kt` equação de Daniels por velocidade; `PaceZoneCalculator.kt` multiplicadores fixos de limiar; `HeartRateZoneCalculator.kt` %LTHR; grep vazio nos três diretórios | — |
| C-07 | Carga (TRIMP/rTSS/sRPE/ACWR) sem peso | **CONFIRMADO** | `TrainingLoadCalculator.kt:16-101` (sexo entra no TRIMP; massa não); `TrainingLoadEngine.kt` usa de `profile.`: `timezone:338`, `restingHeartRate:471`, `maxHeartRateObserved:472`, `sex:485`, `thresholdPace:493` — nenhum peso/altura | A auditoria lista os campos corretamente. |
| C-08 | Prontidão sem peso; pesos 35/25/25/15; `soreness` só no Hooper | **CONFIRMADO** | `ReadinessCalculator.kt:14-20` (0.35/0.25/0.25/0.15), `:118-119` (`subjectiveScore`); `DailyCheckIn.kt:27,32-33`; `CheckInReadiness.kt:5-14` mapeia só `illnessOrInjury` como sinal | — |
| C-09 | Progressão +6% com gates, sem peso | **CONFIRMADO** | `VolumeProgression.kt:179-182` (`GROWTH_PERCENT=6`, `GROWTH_FACTOR=1.06`, `MIN_COMPLETION=0.80`), `:80-156` gates; `WeeklyPlanGenerator.kt:922-949` fornece `VolumeGates` (prontidão verde sem flags, carga conhecida, ACWR, monotonia, strain) | — |
| C-10 | Sem referência utilizável → alvo = teto da agenda | **CONFIRMADO** | `VolumeProgression.kt:88-102` (`NO_HISTORY` → `availabilityCeilingMinutes`); `VolumeProgressionTest.kt:14-23` (`without history the availability ceiling is the target`, 210); `WeeklyPlanGenerator.kt:920` (`availabilityCeiling = sessions.sumOf{durationMin}` antes de `applyLongRunHonesty:985`) | Confirmado também por execução (§3.3). |
| C-11 | `applyLongRunHonesty` trunca não-longos para a duração do longão | **CONFIRMADO** | `WeeklyPlanGenerator.kt:1432-1501`; título `LONG_RUN_HONEST_TITLE="Corrida mais longa"` `:2129`; loop de truncagem ao final | Execução: `[25,45,45,45]` (LONG=45). |
| C-12 | Longão iniciante sem referência: piso 45, `limit=floor`, caps 150/180, sem peso | **CONFIRMADO** | `WeeklyPlanGenerator.kt:1367-1373` (floor/cap), `:1402-1419` (`longRunRamp`: `limit = reference?.minutes?.plus(10) ?: floor`), `:2167-2170` (`longRunFloorMinutes`); `LongRunReference.kt:31-61` | — |
| C-13 | Começo: escada fixa 12 sem, 3×/sem, 15-35 min, RPE4, ≥2/3; `MANUAL` não é forte | **CONFIRMADO** | `StartToRun.kt:107-131` (escada; sem.12 `continuousRunMin=25,totalMin=35`), `StartToRunWeekGenerator.kt:20` (`MAX_SESSIONS_PER_WEEK=3`); `SessionExecution.kt:20` (`isStrong` só ACTIVITY/GUIDED); `VolumeReferenceProjection.kt:42` (`.filter { it.source != ActivitySource.MANUAL }`) | `CompleteSession.kt:104` rejeita `GUIDED` hoje — consistente com Fase A do ADR 0087. |
| C-14 | Ponte 25→45 documentada, não implementada; `R-PLAN-14` só no catálogo | **CONFIRMADO** | `grep -rn "R-PLAN-14" core/domain/src/main app/src/main` → apenas `ExplanationCatalog.kt:150-151`; nenhum plano emite a regra (Start emite `R-START-01/03/04`); `ARCHITECTURE.md:305` "Fora da Fase A: ... `R-PLAN-14` completa"; grep `bridge\|ponte` em `.kt` → só `StoryExportFailureStore.kt:12` | Ressalva de enquadramento: é **decisão de faseamento do ADR 0087** (§2.7), não esquecimento — a auditoria registra isso via D-03, mas C-14 isolado pode ser lido como bug. Ver D-03. |
| C-15 | Onboarding: Começo só se não corre 20 min; sem ramificação por peso | **CONFIRMADO** | `OnboardingScreen.kt:496` (`startToRunOptIn = value != RunAnswer.RUNS_20`), `:501` bloco do checkbox só fora de `RUNS_20`; `OnboardingViewModel.kt:251` | Nuance omitida: dentro do ramo não-`RUNS_20`, o checkbox é alternável pelo usuário (`:523-525`). A alegação vale para o default/roteamento oferecido. Ver N-05. |
| C-16 | Dor grosseira: `soreness` 1-5 + booleano; sem dor focal/`R-START-02` | **CONFIRMADO** | `DailyCheckIn.kt:15-33`; `CheckInReadiness.kt:5-14`; greps `painScale\|talkTest\|runningSec\|painLocation\|gaitAlteration` e `R-START-02` em código: vazios; `ExplanationCatalog.kt:138-152` sem `R-START-02` | — |
| C-17 | Sem sessão/modalidade/copy de baixo impacto; esteira só dica/qualidade/calor | **CONFIRMADO** | `ActivityModality.kt:8-12` (só OUTDOOR/TREADMILL/UNKNOWN); `WorkoutRecommender.kt:20-25` (REST/EASY/LONG/QUALITY); `TreadmillQualityHint.kt:20-37` (só qualidade, regime 1% ou RPE+inclinação); grep baixo impacto vazio | Esteira como "alternativa estruturada para fácil/longo" realmente não existe (só hint de qualidade + override de calor). |
| C-18 | Calorias só importadas/exibidas | **CONFIRMADO** | `FitParser.kt:147`, `TcxParser.kt:76,139` (leitura de arquivo); `ActivityDetailFormatters.kt:40-41` (exibição); `StoryMetrics.kt` (só exibição total). Nenhum cálculo por peso | — |
| C-19 | Health Connect só sono/RHR/HRV/SpO2; sem peso/composição | **CONFIRMADO** | `HealthConnectDailySource.kt:61-66` (4 permissões), `:96-132` (4 record types); `DailyMetrics.kt:9-20` (4 campos) | `grep` de `WeightRecord\|BodyFatRecord` vazio. |
| C-20 | Calor sem peso/altura/IMC/BSA/WBGT | **CONFIRMADO** | `HeatSignal.kt:21,75-118`; `PrescriptionTargets.kt:60-76` (`withHeat`: +3% pace `HEAT_PACE_FACTOR=1.03` ou +1 RPE); `DailyCheckIn.kt:10-13,22` (`HeatLevel.NONE/HOT`) | WBGT de fato ausente; previsão/auto-relato apenas. |

### 3.2 Fatos documentais (D-01..D-05)

| ID | Alegação resumida | Veredito | Evidência | Correção/observação |
|---|---|---|---|---|
| D-01 | §9.4 promete cross-training com IMC elevado; ADR 0087 diz IMC não é gate; nada no motor | **PARCIAL** | `SPORTS_SCIENCE.md:648-653` de fato contém as três frases, **incluindo** a decisão do ADR no mesmo bloco ("o IMC não é gate... não libera nem bloqueia treino"); ADR 0087 §2.6 registra M-11 | A contradição é menor que a alegada: o próprio §9.4 já reconcilia parcialmente (copy para qualquer IMC). O drift confirmado é: (a) cross-training prometido ≠ código (C-17); (b) "progressão conservadora com IMC elevado" ≠ código (C-01). A moldura "promete X, ADR diz não-X, nenhum dos dois no motor" exagera a inconsistência interna do doc. |
| D-02 | `DATA_MODEL` afirma histórico em `BodyMeasurement`, tabela não existe | **CONFIRMADO** | `DATA_MODEL.md:60` ("histórico em `BodyMeasurement`"), `:440-442` (`WeightRecord -> BodyMeasurement` "Planejado (tabela não existe)"); grep vazio | — |
| D-03 | Ponte/`R-PLAN-14` documentados; fora da Fase A por decisão; não implementados | **CONFIRMADO** | ADR 0087 `:40` (transição +5×4), `:43-45` (§2.3), `:73` (Fase B); `SPORTS_SCIENCE.md:790` (`R-PLAN-03 v3` com ponte); `ARCHITECTURE.md:305`; C-14 | Enquadramento correto na original quando lido junto de ARCHITECTURE: é faseamento deliberado, não promessa quebrada silenciosa. |
| D-04 | `R-START-02` no catálogo/§9.2, ausente do código | **CONFIRMADO** | `SPORTS_SCIENCE.md:766` (regra, STRONG), `:632-636` (§9.2); grep em código vazio | Diferente de D-03: **não há** registro de faseamento para `R-START-02` no ADR 0087 (§2.4 adia `painScale`/`talkTest` à Fase B por reconciliação M-7 — motivo, mas `R-START-02` como regra nomeada não aparece no ADR). Lacuna real. |
| D-05 | §4.1 lista altura/peso como entrada; motor não usa | **CONFIRMADO** | `SPORTS_SCIENCE.md:89-98`; `PRODUCT.md:32`; `SPORTS_SCIENCE.md:685` | — |

### 3.3 Inferências (I-01..I-08) — refeitas e, onde aplicável, executadas

**Reprodução executável de I-02/I-01 (teste temporário removido):** perfil `BEGINNER`, prontidão `GREEN` sem flags, `load=null`, sem prova/recuperação/deload, `weekStart=today=2026-11-02` (segunda), helpers replicados de `WeeklyPlanGeneratorTest.kt:2721-2795`:

```
REAUDIT_4x60 sessions=[(EASY, 25), (EASY, 45), (EASY, 45), (LONG, 45)] weekly=160 long=45 longTitle=Corrida mais longa
REAUDIT_6x60 sessions=[(EASY, 25), (EASY, 45), (EASY, 45), (EASY, 45), (EASY, 45), (LONG, 45)] weekly=250 long=45
REAUDIT_WEIGHT a=160/[25, 45, 45, 45] b=160/[25, 45, 45, 45]
```

O traço manual da auditoria (§4.1) confere passo a passo contra `plannedDuration:1335-1353` (`MICRO_DOSE_MIN=25` strides, `MAX_EASY_MIN=60`), `longRunRamp:1402-1419` (`limit=floor=45`), `longRunTarget:1381-1399` (candidato 65 limitado a 45), `VolumeProgression:95-102` (teto=190/310), `fitToVolume` (sem corte) e `applyLongRunHonesty:1490-1501` (trunca >45 para 45). Prontidão/check-in **não** alteram o plano semanal nesta configuração (verde sem flags); alterariam o dia via `DailyPrescriptionEngine`, fora do escopo da inferência semanal.

| ID | Alegação resumida | Veredito | Evidência |
|---|---|---|---|
| I-01 | Mesmo plano para 60 e 100 kg (tudo o mais igual) | **CONFIRMADO** | Execução: par idêntico exceto `weightKg` → durações e total idênticos; reforçado por C-01/C-03/C-06..C-09 e grep vazio em Coach/`coach-contract` |
| I-02 | 4×60 → 160 min (25+45+45+45); 6×60 → 250 min | **CONFIRMADO** | Execução acima, valores exatos; teste existente `builds a conservative beginner week` (40/40/90 → 110) consistente |
| I-03 | "Sim, consigo 20 min" → plano padrão, mesmo com IMC≥30 | **CONFIRMADO** | C-15; peso nunca consultado no roteamento |
| I-04 | Pós-formatura manual-only → `NO_HISTORY` = teto; salto da escada | **PARCIAL** | Cadeia conferida: sem.12 `continuousRunMin=25/totalMin=35` (`StartToRun.kt:130`); `StartToRunCoordinator.kt:34-43` gradua por `DONE`; `MANUAL` não-forte + filtro `:42` → sem refs → `NO_HISTORY` (`VolumeProgression.kt:95-102`). **Parcial** porque: (a) a condição manual-only precisa ser manchete, não nota — atividade importada `ACTIVITY` ligada a semana planejada pode gerar `StrongRun`/referência; (b) compara 75 min *correndo* com 160 min *prescritos* (total da sem.12 = 105 min). Direção correta; magnitude enquadrada de forma imprecisa. |
| I-05 | Mesmo +6%/alvos para 60 e 100 kg; +67% de força de sustentação a igual velocidade | **CONFIRMADO** | Aritmética: `100/60=1,667`; identidade de taxas/alvos por C-01/C-09/C-12; nenhuma métrica de carga absoluta/impacto encontrada em `TrainingLoadCalculator/Engine`. "Atenuada por adaptações" corretamente ressalvado (E-08). |
| I-06 | Sem detecção de baixo peso/composição/risco ósseo | **CONFIRMADO** | C-01/C-02/C-04/C-05/C-19; `ProfileScreen.kt:399-400` só exibe Altura/Peso |
| I-07 | Dor 5/5 sem booleano não é gate; só dilui no Hooper (35%) | **CONFIRMADO** | `DailyCheckIn.kt:27` (`soreness`), `:32-33` (Hooper); `ReadinessCalculator.kt:118-119` (`subjectiveScore=((20-hooperSum)/16*100)`), `:164-168` (`levelFor`: ≥70 GREEN). **Quantificação da reauditia (fortalece a original):** com sono/fadiga/stress ótimos e `soreness=5`, `hooperSum=8` → subjetivo=75 → ainda **GREEN** se for o único componente. Ou seja, a pior dor isolada, sozinha, nem rebaixa o nível no melhor caso dos demais itens. |
| I-08 | Usuário 0: IMC≈32,04, não usado | **CONFIRMADO** | `python3 -c "print(round(97/1.74**2,2))"` → `32.04`; `PRODUCT.md:32`, `SPORTS_SCIENCE.md:685`; C-01 |

### 3.4 Literatura (E-01..E-21)

Verificação por DOI/PMID/editora em 20/12/2026. "CONFIRMADO" = referência existe com os metadados citados e direção/números conferem no abstract/texto aberto. Detalhes extraídos apenas de abstract são sinalizados.

| ID | Veredito | Evidência (DOI/PMID) e conferência |
|---|---|---|
| E-01 Naderi 2026 | **CONFIRMADO** | DOI 10.1371/journal.pone.0363353, PMID 43171368, texto completo PLOS lido: 35 coortes prospectivas; HR=1,052 (IC 1,030-1,074; 6 coortes) por +1 kg/m²; MD patelofemoral +0,409; fratura por estresse MD −0,74; MTSS frágil (I²=71,7%); Aquiles sem associação; autores: recomendações de perda de peso só por IMC "clinicamente inapropriadas", risco LEA/RED-S. Publicado 11/12/2026 — síntese muito recente; a auditoria a usa corretamente como contexto, não como lei. |
| E-02 Nielsen 2014 | **CONFIRMADO** | PMID 24944852/PMC4060311: 749 novatos, 3 sem; CRD 14,3% (3,3-25,3) e 16,2% (4,4-28,0); NNT 8,5 (IC 4,6-52) — todos conferem. Observacional, como a auditoria declara. |
| E-03 Bertelsen 2018 | **CONFIRMADO** | PMID 30534460/PMC6253747: n=56, IMC 30-35, 3 vs 6 km/sem × 4 sem; ITT −16,3% (IC −43,8;11,3; p=0,25); per-protocol −31,2% (IC −57,0;−5,2; p=0,02), overuse −47,8% (p=0,01); 15 sem upload. Exatamente como citado. |
| E-04 Bertelsen 2018 (JOSPT) | **CONFIRMADO** | DOI 10.2519/jospt.2018.8169: 914 novatos; obesos −1,7 km/h e −0,4 km na 1ª sessão; distância/duração semanais semelhantes. Resumo da auditoria fiel. |
| E-05 Buist 2010 | **CONFIRMADO** | PMID 19966104: n=532; homens HR 1,15/unidade de IMC (1,05-1,26), lesão prévia HR 2,7; mulheres sem associação. |
| E-06 Lindman 2025 | **CONFIRMADO** | DOI 10.1002/ejsc.12206, PMID 39659032: 6.861 corredores, 18 meses; IMC>30+problema prévio (3 meses) 71% vs IMC 19-25 sem problema 43%, cIRD 28% (IC 19-36%). A auditoria cita "27,6%" — diferença de arredondamento/não-arredondado; imaterial. |
| E-07 Juhler 2020 | **CONFIRMADO** | DOI 10.2519/jospt.2020.9233, PMID 32605464: 2.612 corredores; proporção de lesão de joelho 13 pp menor (sobrepeso) e 12 pp menor (obesidade) vs normoponderais — **proporção entre lesionados, não incidência**, como a auditoria ressalva. Conflito real com E-01/E-02 por local de lesão. |
| E-08 Vincent 2020 | **CONFIRMADO** | DOI 10.1002/pmrj.12335, PMID 31994820: 18 obesos vs 36 pareados; impulso GRF 339,6±55,2 vs 255,0±45,8 N·s (p=0,0001); pico normalizado/VALR menores nos obesos; rigidez vertical e momentos de quadril maiores. Números exatos. |
| E-09 Willy 2016 | **CONFIRMADO** | DOI 10.1016/j.jbiomech.2016.10.043, PMID 27839698: colete +15 kg aumentou pico/impulso PFJ/TFJ; cadência +7,5% eliminou aumento por passo, reduziu só parcialmente por km. |
| E-10 Rice 2023 | **CONFIRMADO** | DOI 10.1111/sms.14476, PMID 37642291: +20% de massa em colete → pico tibial +6,6%/km e cumulativa +8,5%/km; velocidade +20% → +8,0%/+4,8%. Exato. |
| E-11 Damsted 2018 | **CONFIRMADO** | PMID 30534459: 4 estudos, evidência "muito limitada", sem suporte à regra dos 10%; HR 1,59 (IC cruza 1) para >30% em desfecho específico; 10% vs 24% HR 0,8 sem diferença. |
| E-12 Fredette 2022 | **CONFIRMADO** | DOI 10.4085/1062-6050-0195.21, PMID 34478518: 36 artigos, 23.047 corredores; evidência conflitante; "10% rule not justified". |
| E-13 Warden 2014 | **PARCIAL** | DOI 10.2519/jospt.2014.5334, PMID 25103133 existe e é comentário clínico (nível 5, como citado). A afirmação específica "remodelação ~3-4 meses" não foi reextraída do texto completo nesta reauditoria — plausível no tema (homeostase microdano/reparo), mas o prazo exato fica **não reverificado** aqui. |
| E-14 Lazarczuk 2022 | **PARCIAL** | DOI 10.1007/s40279-022-01695-y, PMID 35657492 confere; tema correto (adaptações de tendão à carga, heterogeneidade). O recorte "maioria ≤14 semanas/dose-resposta inconsistente" não foi reextraído do texto completo. |
| E-15 Teunissen 2007 | **CONFIRMADO** (com ressalva) | DOI 10.1242/jeb.004481, PMID 18055630: suporte do peso "apelo máximo ~74%" do custo líquido; massa sem peso não alterou custo substancialmente. Ressalva omitida pela auditoria: os próprios autores dizem que 74% "provavelmente superestima" (extrapolação a 0 g). Direção intacta. |
| E-16 Taboga 2012 | **CONFIRMADO** | DOI 10.1007/s00421-012-2389-6, PMID 22457012: 10 obesos graves (108,5-172 kg) vs 15 normais (52-89 kg) a 8 km/h; custo específico por kg independente da massa. |
| E-17 Barnes & Kilding 2015 | **CONFIRMADO** | DOI 10.1186/s40798-015-0007-y, PMID 27747844: revisão; massa/distribuição influenciam economia; normalização por kg imperfeita. |
| E-18 Giersch 2023 | **PARCIAL** | DOI 10.1152/ajpregu.00168.2022, PMID 36342147: efeito confere (+~3% de risco de EHS/unidade de IMC, sem diferença por sexo, ajustado). **N errado:** abstract compara 745 casos EHS + 4.290 controles = **5.035**, não "7.650 militares". Ver N-01. |
| E-19 Roberts 2023 (ACSM) | **CONFIRMADO** | DOI 10.1249/JSR.0000000000001058, PMID 37036463: consenso lista obesidade/baixa aptidão/falta de aclimatação/calor extremo entre fatores predisponentes. |
| E-20 Taylor 2024 | **CONFIRMADO** | DOI 10.1152/japplphysiol.00597.2023, PMID 38234291: BSA·mass⁻¹ menor → maior risco de EHS, persistindo após ajuste por peso/IMC/BSA (caso-controle pareado militar). |
| E-21 Wu 2024 | **CONFIRMADO** | DOI 10.1007/s40279-024-01993-7, PMID 38261240: 9 artigos, 1.904 participantes; pooled sem redução significativa de risco (p=0,110) nem taxa (p=0,329); subgrupo supervisionado com menor risco (post hoc); 7/9 baixa qualidade. |

### 3.5 Perfis (P-01..P-07) e recomendações (R-01..R-09)

| ID | Veredito | Fundamento |
|---|---|---|
| P-01 Iniciante sedentário c/ sobrepeso no Começo | **CONFIRMADO** | C-13/C-15/E-02..E-04; ressalvas (dor focal, baixo impacto) corretas. |
| P-02 Iniciante c/ sobrepeso que corre 20 min | **CONFIRMADO** | I-02 executado + I-03; leitura de "~5-6 km" por sessão de 45 min é estimativa dependente de pace — plausível para pace de iniciante, mas é inferência não medida (a auditoria não apresenta pace). Direção do risco sustentada por E-02/E-03. |
| P-03 Intermediário c/ sobrepeso | **PARCIAL** | Proteção por ACWR/+6% conferida (C-07/C-09). Ressalvas: `ColdStartAllowance` de fato libera ≤30 min sem 8 dias de carga objetiva, mas **nunca para BEGINNER** e exige VDOT recente não-manual ≤56 dias (`ColdStartAllowance.kt`) — a auditoria não erra, mas omite os dois qualificadores; "manual-only → NO_HISTORY" é condicional (ver I-04). |
| P-04 Atleta leve de performance | **PARCIAL** | Julgamento plausível (sem flag de baixo peso, C-01/E-01 baixo IMC↔fratura), mas nenhum dado de prevalência/efeito no app; é hipótese de perfil, não achado. |
| P-05 Retorno/pós-prova | **PARCIAL** | `RecoveryWindow` por distância e prontidão conferidos; combinação IMC+lesão prévia (E-06) realmente ausente. A parte "ganho/perda no pausa não altera nada" é consequência de C-01, correta, mas o risco clínico atribuído é inferência. |
| P-06 Calor/maior massa | **PARCIAL** | Fato (C-20) confirmado; quantificação de risco por tamanho corporal apoia-se em coortes militares observacionais (E-18/E-20) com confundimento reconhecido. "Contexto suave defensável, gate não" é a leitura correta. |
| P-07 Sem peso/altura | **CONFIRMADO** | `null` nunca penaliza hoje (campos opcionais, sem leitura no domínio); qualquer regra nova deve preservar isso (`AGENTS.md` regra 7). |
| R-01 Separar teto de dose inicial + ponte; rotear IMC≥30 ao Começo | **PARCIAL** | Primeira metade **segura e decorre** de I-02/I-04 (P0 legítimo, sem peso). Segunda metade (roteamento por IMC≥30) **conflita com ADR 0087 M-11** e cria diferenciação por IMC — exige ADR novo + decisão de produto/UX; não deve ser P0 silencioso. Ver §6. |
| R-02 Operacionalizar dor/tolerância (`R-START-02`) | **CONFIRMADO** | Decorre de C-16/D-04/I-07; respeita escopo (sem diagnóstico). Implementação deve reconciliar com ADR 0087 §2.4/Fase B (`painScale` mapeado contra `soreness`, sem duplicar em silêncio) e usar regra/evidência/confiança. |
| R-03 `BodyMassContext` suave por IMC | **PARCIAL** | Conceito ("contexto, nunca pace/zonas, `null` ausente") é compatível com `AGENTS.md`. Mas usá-lo para "dose inicial/roteamento conservador" é gate de fato (ver ponto 2 do §2): exige emenda ao ADR 0087 (hoje: "IMC não é gate"), bump de `PlanningFingerprint.Version`/`DailyPrescriptionHash` (decisão muda → hash deve mudar), catálogo de regras/evidências e teste 60 vs 100 kg mostrando *onde* difere e onde não difere (zonas). Pseudo-precisão: recalcular IMC de peso autorrelatado único e tratá-lo como dose é frágil (E-01: IMC não distingue gordura/músculo). |
| R-04 Alternativa opcional de baixo impacto | **CONFIRMADO** (com escopo) | Decorre de C-17; contar separado de `StrongRun` respeita ADR 0024/0050. Bicicleta/água = modalidade nova (ADR de produto, sem GPS/BLE Fase A); esteira/caminhada inclinada são extensões menores. Sem prescrever musculação — ok. |
| R-05 Calor com contexto BSA:mass | **PARCIAL** | Direção defensável (E-18/E-19/E-20), mas: evidência é observacional militar, confundida por condicionamento/aclimatação; escolher fórmula de BSA transforma peso+altura autorrelatados em número com cara de precisão. Aceitável só como reforço de copy/medida (caminhar, sombra, esteira) em `HOT`, nunca como bloqueio ou ajuste fino de pace, e com `LIMITED` explícito. |
| R-06 Baixo peso: sem celebração de perda, copy educativa | **CONFIRMADO** | Respeita `AGENTS.md` (sem prescrever emagrecimento/dieta); E-01/E-13 sustentam cautela RED-S/fratura. |
| R-07 Histórico de peso (`BodyMeasurement`, Health Connect) | **CONFIRMADO** (P2 condicional) | Só se peso for usado longitudinalmente; exige migração testada, consentimento, export/delete (não `fallbackToDestructiveMigration`, `AGENTS.md` regra 9). |
| R-08 Estimar kcal com peso + rótulo | **PARCIAL** | Tecnicamente fazível e a auditoria condiciona bem ("nunca meta nutricional"). Risco: qualquer kcal exibida tende a virar meta de fato na UI; manter fora de recomendação e com incerteza declarada. Preferir adiar até haver uso concreto — não é necessidade de prescrição. |
| R-09 Atualizar docs (SPORTS §9.4, ADR, DATA_MODEL...) | **CONFIRMADO** | D-01..D-05 sustentam; é pré-requisito de R-01/R-03, não tarefa cosmética. |

---

## 4. Erros, ambiguidades e omissões da auditoria original

### 4.1 Corrigidos nesta reauditoria

| ID novo | Severidade | Achado | Correção |
|---|---|---|---|
| N-01 | Baixa (numérica) | `E-18`: "7.650 militares" | Abstract: 745+4.290=5.035 na análise. Corrigir o N ou explicitar a população-fonte se 7.650 vier de outro recorte. Efeito/conclusão intactos. |
| N-02 | Baixa (método) | §0.4 afirma testes "BUILD SUCCESSFUL in 3s" | Reexecução caiu em FROM-CACHE (563 ms). A alegação é plausível, mas não reproduzível como evidência de execução fresca. Nesta reauditoria, a evidência executável é o teste temporário novo (160/250), não o cache. |
| N-03 | Baixa | C-01: "único match de height é `ArtPhoto.kt:34`" | Há outros `height` não corporais (`ArtPhoto.kt:83`, `ArtLayout.kt`). A tese (zero `heightCm`) permanece confirmada por grep específico. |
| N-04 | Média (enquadramento) | D-01/K-05: moldura de contradição doc×ADR×código | §9.4 já contém a decisão do ADR no mesmo bloco. Drift real: promessa de cross-training/progressão-por-IMC sem implementação. Reescrever D-01 nesse recorte mais estreito. |
| N-05 | Baixa | C-15 omite o checkbox alternável dentro do ramo não-`RUNS_20` | "Sim, consigo" não vê opt-in (confirmado); "Não/pausas" veem com default ligado, mas podem desligar. Sem impacto no veredito. |
| N-06 | Baixa | I-04 mistura tempo-correndo (75) com duração total (160) e omite manchete condicional | Total sem.12 = 105 min; condição manual-only deve estar na manchete de K-03/I-04. |
| N-07 | Baixa | E-15 omite a ressalva dos autores ("74% provavelmente superestima") | Incluir; direção inalterada. |
| N-08 | Média (enquadramento de recomendação) | R-01/R-03 tratam diferenciação por IMC como "contexto suave", subestimando o conflito com ADR 0087 M-11 | Qualquer uso de IMC para dosear/rotear é decisão de produto nova: ADR, fingerprint/hash, evidência `LIMITED`, revisão antiestigma. Ver §6/§7. |

### 4.2 Achados novos (N-09...) — o que a original deixou passar

| ID novo | Severidade | Achado | Evidência |
|---|---|---|---|
| N-09 | Informativa | Validação de plausibilidade de peso/altura no onboarding (80-250 cm, 30-300 kg) não mencionada; `AthleteProfile` exige só >0 | `OnboardingForm.kt:271-283`; `AthleteProfile.kt:131-132`. Irrelevante para prescrição hoje; relevante se R-03/R-07 forem implementados (peso autorrelatado com range amplo = IMC ruidoso). |
| N-10 | Baixa (reforça I-07) | Quantificação do pior caso isolado: `soreness=5` com demais itens ótimos → subjetivo 75 → GREEN | `ReadinessCalculator.kt:118-119,164-168`. A auditoria estava certa e conservadora; o gap é mecanicamente maior do que "pode ou não rebaixar". |
| N-11 | Média | A auditoria não verificou Coach/`coach-contract` como caminho indireto de peso (foi verificado aqui: vazio) | Grep em `core/coach-contract/src` e diretórios coach: sem `weightKg/heightCm`. Fecha o último caminho indireto plausível de I-01. |
| N-12 | Média | `E-01` é uma síntese publicada **9 dias antes** da auditoria (11/12/2026) e sustenta sozinha a formulação bidirecional de K-07 | Texto completo conferido (HR/MD exatos). Uso correto como contexto; a reauditoria recomenda não tratá-la como consenso estável sem triangulação com E-02/E-05/E-06/E-07 — que a auditoria de fato apresenta. Fragilidade de recência, não erro. |
| N-13 | Baixa | §9.4 lista "esteira" como cross-training de baixo impacto; esteira correndo continua sendo corrida com impacto — a auditoria aceita a lista do doc sem contestar a classificação | `SPORTS_SCIENCE.md:651` vs `TreadmillQualityHint.kt` (regime de qualidade). Ao implementar R-04, distinguir "esteira como véu de calor/qualidade" de "baixo impacto" (caminhada inclinada/bike/água). |
| N-14 | Informativa | Nenhum achado de peso via reflexão/serialização/hash além dos três artefatos já auditados; `PlanningFingerprintTest` já cobre exclusão com `weightKg` sintético | `PlanningFingerprintTest.kt:51,141`. |

Nenhuma omissão encontrada muda um veredito central. A lacuna mais relevante da original é de **enquadramento de risco das próprias recomendações** (N-08), não de leitura de código.

---

## 5. Avaliação científica revisada

**O que a evidência sustenta (com a força indicada):**

- **Associação IMC↔lesão é real, observacional e específica por lesão** — bidirecional em E-01 (maior IMC: RRI geral/patelofemoral; menor IMC: fratura por estresse), heterogênea em E-07 (proporção de joelho menor em sobrepeso/obesidade). Não sustenta gate, peso-alvo ou prescrição de perda de peso. A formulação K-07 da auditoria está correta.
- **Dose inicial do novato obeso importa mais que a taxa depois**: E-02 (7 dias, >3 km) e E-03 (ECR subpotente, ITT não-significativo, per-protocol positivo) são os dois únicos apoios diretos — ambos limitados. Sustentam "começar conservador", não um limiar exato em minutos/km para o app.
- **Carga absoluta cresce com massa, com adaptação**: E-08 (impulso ↑, pico normalizado ↓), E-09/E-10 (carga externa ↑ carga articular/tibial por km, menos que proporcional em parte). Não existe fórmula validada de "dose por kg" — a auditoria acerta em não propor uma.
- **Progressão semanal**: E-11/E-12 não validam 6%, 10% nem 30%. O +6% do app é convenção conservadora com gates; defensável como produto, não como fisiologia medida.
- **Pace/VDOT por kg**: E-15/E-16/E-17 sustentam que custo específico por kg é aproximadamente independente da massa a velocidade dada; custo absoluto/calor escalam. Não introduzir ajuste de pace por peso — K-06 correta.
- **Calor**: E-18/E-20 associam IMC/BSA:mass a EHS em militares, confundido por aptidão/aclimatação. Contexto suave, nunca bloqueio.
- **Força/prevenção**: E-21 não sustenta prescrever força como prevenção garantida em corredores — alinhado a manter força fora do escopo (`AGENTS.md`).

**O que a auditoria original exagerou ou deixou incerto:**

- Tratou E-01 (sintese de 11/12/2026) com o peso de consenso consolidado; é a melhor síntese disponível *na data*, mas recém-publicada e com intervalos de predição largos (ela própria ressalva). K-07 sobrevive sem E-01 (E-02/E-05/E-06/E-07 bastam para "observacional e contraditório").
- P-02 traduz 45 min em "~5-6 km" sem pace declarado: depende inteiramente da velocidade do iniciante. Manter como ilustração, não como dado.
- A matriz §5.1 afirma que cross-training "reduz carga articular por biomecânica" sem E específico para bicicleta/água/caminhada inclinada como intervenção — inferência razoável de E-08..E-10, mas deve ser rotulada como tal.

**Conflitos que a original apresentou bem** (e que esta reauditoria confirma): E-07 vs E-02/E-06 por local de lesão; ITT vs per-protocol em E-03; pico normalizado vs impulso absoluto em E-08. Nenhum conflito material foi ocultado.

---

## 6. Avaliação das recomendações (síntese normativa)

Respeito a `AGENTS.md` (domínio puro; recomendação com `ruleId`/`evidenceId`/`confidence`; ausência = `null`, nunca 0; sem prescrever emagrecimento/dieta/musculação; sem dynamic color — não aplicável aqui), `SPORTS_SCIENCE.md` e ADR 0087:

- **Seguras e fundamentadas (fazer):** R-02 (dor focal/`R-START-02`, com reconciliação M-7 da Fase B e tabela de testes), R-09 (docs), primeira metade de R-01 (teto inicial por experiência/atividade observável, **sem peso**), R-06 (copy de baixo peso).
- **Seguras com ADR/escopo explícito:** R-04 (baixo impacto opcional, contagem separada; bicicleta/água = Fase B de produto), R-07 (histórico de peso, P2).
- **Exigem decisão de produto + ADR antes de código:** roteamento/dose por IMC dentro de R-01 e R-03; contexto BSA:mass de R-05 (se passar de copy para ajuste). O ADR 0087 vigente decide o contrário ("IMC não é gate", M-11); inverter sem registrar a reversão repetiria exatamente o drift doc×código que a auditoria denuncia.
- **Não fazer:** gate rígido por IMC; ajuste de pace/FC/zonas por kg; "carga articular por kg" como fórmula; prescrição de perda de peso/déficit/musculação; meta de kcal (R-08 só como estimativa rotulada e fora de prescrição — preferir adiar).

Riscos transversais de R-01/R-03/R-05 se implementados sem esse cuidado: **pseudo-precisão** (IMC/BSA de peso autorrelatado único tratados como dose), **estigma/gate de fato** (usuário pesado sistematicamente roteado para o Começo), **iatrogenia por subdosagem** (atleta pesado e treinado sub-prescrito por um número de perfil que o motor hoje ignora corretamente via desempenho observado).

---

## 7. Plano priorizado revisado

### P0 — antes de qualquer uso de peso/altura na prescrição

| Item | Ação | Critério de saída mensurável |
|---|---|---|
| P0-1 | Separar "teto da agenda" de "dose inicial" para `NO_HISTORY` por experiência/atividade observável (sem peso): teto inicial de produto calibrado, preservando `fitToVolume`, piso/rampa de longão e gates de +6% | Teste permanente: BEGINNER 4×60 sem histórico **não** entrega 160 min; BEGINNER 6×60 **não** entrega 250 min; caso 40/40/90=110 continua verde. Nenhum campo de peso lido (grep `core:domain` continua vazio). |
| P0-2 | Ponte pós-Começo 25→30→35→40→45 como ramo do gerador padrão (ou teto inicial equivalente para recém-formados), alinhando `R-PLAN-03 v3` ao código | Golden de transição: formado manual-only com agenda 4×60 não parte do teto; regra/evidência citadas no plano; `R-PLAN-14` emitida **ou** removido do catálogo — uma das duas, sem estado intermediário silencioso. |
| P0-3 | Operacionalizar dor/tolerância (`R-START-02`): dor focal 0-10, alteração da passada, piora no dia seguinte → não aumentar/reduzir/repetir; reconciliar com `soreness` 1-5 (M-7) | Testes de tabela para cada gatilho (≥3/10, passada, dia seguinte) + caso `soreness=5` isolado; nenhum diagnóstico na copy; regra aparece em `ExplanationCatalog` e nos planos afetados. |
| P0-4 | Corrigir a auditoria original nos pontos N-01/N-04/N-06 e alinhar `SPORTS_SCIENCE §9.4`/`DATA_MODEL` ao código (R-09) | Grep documental sem promessa de cross-training/IMC sem implementação; ADR registra faseamento (ponte agora vs `R-PLAN-14` completa). |

### P1 — após P0, com ADR quando houver peso

| Item | Ação | Critério de saída mensurável |
|---|---|---|
| P1-1 | **Decisão de produto/ADR:** manter ADR 0087 (IMC nunca diferencia dose/roteamento) **ou** emendá-lo explicitamente para "contexto suave" com limites escritos | ADR aceito antes de código; se emendado: `BodyMassContext` com `null` ausente, bump de fingerprint/hash, testes 60 vs 100 kg provando zonas intactas e diferença só onde o ADR permite. Se mantido: nenhum uso de IMC em decisão (grep continua limpo no domínio). |
| P1-2 | Alternativa opcional de baixo impacto (caminhada inclinada/esteira; bike/água só com ADR de modalidade) | Minutos separados de corrida nos relatórios; não alimenta `StrongRun`/`strongMinutes`; usuário pode recusar sem penalidade; regra/evidência citadas. |
| P1-3 | Calor: reforço **de copy/medida** em `HOT` quando houver contexto corporal confiável (sem ajuste fino de pace por BSA, sem bloqueio) | Teste: com/sem contexto, prescrição de pace nunca bloqueia; evidência marcada `LIMITED`; `null` = comportamento atual. |
| P1-4 | Histórico de lesão prévia como contexto (não IMC isolado) — insumo de E-06 | Campo opcional sem penalidade por ausência; combinado a cautela de dose, nunca como gate clínico. |

### P2 — somente com uso longitudinal comprovado

| Item | Ação | Critério de saída mensurável |
|---|---|---|
| P2-1 | `BodyMeasurement`/Health Connect `WeightRecord` com consentimento, migração testada, export/delete | Migração sem `fallbackToDestructiveMigration`; `null` não penaliza; `DATA_MODEL` atualizado. |
| P2-2 | Estimativa de kcal (se houver caso de uso) | Equação validada citada, rótulo "estimativa", zero meta nutricional em qualquer superfície. |

---

## 8. Itens NÃO VERIFICÁVEIS

| Item | Por que não verificável aqui | O que seria necessário |
|---|---|---|
| Efeito clínico de P0-1/P0-2/P1-2 (menos lesões) | Exige seguimento de usuários | Piloto com definição operacional de lesão (ADR 0087: dor ≥7 dias ou avaliação), denominador de exposição e grupo de comparação |
| Comportamento em aparelho / TalkBack / UX das sessões novas | Sem dispositivo/nesta sessão | Teste instrumentado + revisão de copy antiestigma com usuários |
| Prazo exato de remodelação óssea (E-13) e recorte ≤14 sem (E-14) | Texto completo não reextraído | Leitura integral via acesso institucional/editora |
| Validade de qualquer limiar de dose inicial derivado de E-02/E-03 para a população do app | E-02 é coorte de 3 sem; E-03 é ECR subpotente de 4 sem | O próprio piloto da Fase A/B do ADR 0087 antes de calibrar limiares |
| Prevalência/impacto dos perfis P-04/P-05 no uso real | Sem dados de campo (e dados reais são proibidos no repo) | Telemetria opt-in fora do repo ou estudo externo — nunca fixtures reais |

---

## 9. Veredito final sobre a auditoria original

**Confiável para orientar o plano de ação, com as correções desta reauditoria aplicadas.** Os fatos de código (C-01..C-20), o cálculo central (I-02) e a leitura de K-07 foram confirmados por leitura, grep e execução. Antes de usá-la como decisão, corrigir: (1) o N de E-18; (2) o enquadramento de D-01; (3) a manchete condicional de I-04/K-03; (4) rebaixar a metade "rotear por IMC≥30" de R-01 e o `BodyMassContext` de R-03 de "proposta P0/P1" para "decisão de produto que exige emenda ao ADR 0087". Feito isso, P0-1..P0-4 acima são executáveis sem tocar em peso — que é exatamente a ordem segura: corrigir a dose inicial pelo que o usuário **faz** (experiência, histórico, dor) antes de corrigi-la pelo que o usuário **pesa**.

---

## 10. Checklist de reprodução (para uma terceira reauditoria)

```bash
git rev-parse HEAD                       # esperado: 31ee0e1dfff1c7a5d6f7c7ffdadb2a786409ef02
git status --short                       # apenas os dois docs não rastreados da auditoria + este relatório
git log --oneline 31ee0e1d..HEAD         # esperado: vazio

grep -rnE '\b(weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass)\b' \
  core/domain/src/main --include='*.kt'  # esperado: sem saída
grep -rnE '\b(weightKg|heightCm)\b' app/src/main --include='*.kt'   # 16 linhas onboarding/profile
grep -rnE "BodyMeasurement|WeightRecord|BodyFatRecord" core app --include='*.kt'  # vazio (excluir build/)
grep -rnE "painScale|talkTest|runningSec|painLocation|gaitAlteration" core app --include='*.kt'  # vazio
grep -rn "R-PLAN-14" core/domain/src/main app/src/main --include='*.kt'  # só ExplanationCatalog.kt:150
grep -rn "R-START-02" core/domain/src/main app/src/main --include='*.kt' # vazio
grep -rniE '\b(bmi|imc)\b' core/*/src/main app/src/main --include='*.kt' --include='*.xml'  # vazio

# Reprodução executável de I-01/I-02 (teste temporário, NÃO commitar):
# recriar TempReauditTest no pacote prescription com profile BEGINNER,
# prontidão GREEN, load=null — cenários 4x60, 6x60 e par 60/100 kg.
./gradlew :core:domain:test --tests "com.meucoach.core.domain.prescription.TempReauditTest" --console=plain
# esperado nos system-out do XML: weekly=160, weekly=250, durações idênticas por peso
# apagar o arquivo temporário ao final e conferir `git status --short` limpo

./gradlew :core:domain:test \
  --tests "com.meucoach.core.domain.prescription.WeeklyPlanGeneratorTest" \
  --tests "com.meucoach.core.domain.prescription.VolumeProgressionTest" \
  --tests "com.meucoach.core.domain.prescription.StartToRunPrescriptionTest" \
  --tests "com.meucoach.core.domain.prescription.LongRunSizingTest" --console=plain
```

Literatura: conferir cada DOI/PMID da tabela §3.4 no PubMed/editora (E-01 texto completo aberto na PLOS; E-02/E-03 em PMC; E-18 abstract com n=745+4.290). Leituras obrigatórias: `AGENTS.md`, auditoria original, `docs/SPORTS_SCIENCE.md` (§4.1, §7, §8, §9, §13, §14), `docs/DATA_MODEL.md`, `docs/ARCHITECTURE.md:305`, ADR 0087 integral.
