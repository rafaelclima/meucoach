# Auditoria de peso corporal, composição e prescrição — MeuCoach

**Data da auditoria:** 20/12/2026
**Commit auditado:** `31ee0e1dfff1c7a5d6f7c7ffdadb2a786409ef02` (`dev`, 19/12/2026 22:22 -0300)
**Objeto:** como o MeuCoach modela peso corporal, altura, IMC, composição corporal, VO₂, gasto calórico, carga mecânica, volume, pace, progressão e recuperação na prescrição de treino.
**Natureza:** auditoria estática de código e documentação + revisão não exaustiva de literatura via web em 20/12/2026. Nenhum arquivo de produção, teste, fixture ou documento existente foi alterado na produção desta auditoria.
**Documento para:** auditoria independente adversarial. O prompt do auditor está em `docs/PROMPT_AUDITORIA_PESO_CORPORAL_2026-12-20.md`.
**Relatório esperado do auditor:** `docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md` (ou retorno integral no chat se o ambiente não permitir escrita).

> **Aviso de método:** este documento contém hipóteses auditáveis, não verdades. A outra LLM deve tratar cada alegação como falsificável, confrontar com o código e as fontes, e registrar **CONFIRMADO / PARCIAL / REFUTADO / NÃO VERIFICÁVEL**. Números de linha referem-se ao commit acima; se o `HEAD` mudou, localize pelo símbolo/função e registre o diff.

## Errata da reauditoria em 20/12/2026 (T-36 / P0-4)

Correções aplicadas após `docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md` (§2 e §4). O texto original deste relatório é preservado; vale o que segue:

| Item | Texto original (resumo) | Correção datada |
|---|---|---|
| `N-01` | `E-18`: "7.650 militares dos EUA" | O abstract (PMID 36342147) compara **745 casos de EHS + 4.290 controles = 5.035** militares, não 7.650. A direção e o efeito (+~3% de risco de EHS por unidade de IMC, sem diferença por sexo, ajustado) permanecem; usar 5.035 ou explicitar a população-fonte. |
| `N-03` | `C-01`: "único match de `height` no domínio é `ArtPhoto.kt:34`" | Há outros matches não corporais de `height` (imagem/layout), ex.: `ArtPhoto.kt:83` e `ArtLayout.kt:25,48`. A tese permanece: `heightCm`/`weightKg` = **zero** em `core/domain/src/main`. |
| `N-04` | `D-01`: contradição doc × ADR 0087 × código | Veredito **PARCIAL**. `SPORTS_SCIENCE.md §9.4` já contém a decisão do ADR 0087 ("o IMC não é gate... a copy educativa vale para qualquer IMC e não libera nem bloqueia treino"). O drift real é a promessa de cross-training de baixo impacto e de progressão conservadora por IMC sem implementação no código (`C-01`, `C-17`); o §9.4 foi alinhado na T-36 (ADR 0090) e mantém "IMC não é gate". |
| `N-05` | `C-15`: "Onboarding só ativa o Começo se a resposta ... for Não ou Consigo com pausas" | Nuance: no ramo não-`RUNS_20`, o opt-in do Começo é um checkbox alternável (default ligado, mas o usuário pode desmarcar). "Sim, consigo" (`RUNS_20`) não vê o opt-in. O roteamento/default não usa peso/IMC. |
| `N-06` | `I-04`/`K-03`: "3 sessões de 35 min (25 min correndo cada = 75 min de corrida/semana) para 160 min/semana" | A condição **manual-only pós-formatura** precisa estar na manchete (atividades importadas `ACTIVITY` ligadas a planos podem gerar referência forte). A semana 12 tem **105 min totais** (3×35) e **75 min correndo** (3×25); não comparar 75 correndo com 160 totais sem rótulo — 160/250 são a duração total prescrita do plano semanal. |
| `N-07` | `E-15`: "Suporte do peso ≈74% do custo metabólico líquido" | Os próprios autores dizem que 74% "provavelmente superestima" (extrapolação a 0 g); a direção (custo absoluto cresce com o peso) e a conclusão permanecem. |
| `N-08` | `R-01`/`R-03`: IMC como "contexto suave (não gate)" para dose/roteamento | Usar IMC para dose/roteamento é **gate de fato** e conflita com o ADR 0087 (M-11: "IMC não é gate"). Qualquer diferenciação por massa corporal exige decisão de produto/ADR explícita (T-41), com bump de fingerprint/hash, evidência `LIMITED`, revisão antiestigma e testes 60 vs 100 kg mostrando o que muda (zonas intactas) e onde não muda. |
| `K-02` | "o entregue pode ser 160 min (4×60) ou 250 min (6×60)" | 160/250 min são o **plano semanal** antes do gate diário; o `DailyPrescriptionEngine` pode reduzir/rebaixar a sessão do dia conforme prontidão/carga. O risco é o plano semanal prescrito, não a execução garantida de cada sessão nesse tamanho. |

Os demais itens da reauditoria (N-02, N-09..N-14 e os vereditos de `V-01`/`C`/`D`/`I`/`E`/`P`/`R`) permanecem como registrados em `docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md`.

---

## 0. Convenções e regras de verificação

### 0.1 Classificação das alegações

| Código | Tipo | O que significa |
|---|---|---|
| `FATO-C` | Fato observado no código | Comportamento que pode ser reproduzido por leitura/comando no repositório. |
| `FATO-D` | Fato documental | O que um documento do repositório afirma; não prova que o código implementa. |
| `INFERÊNCIA` | Conclusão derivada | Derivada logicamente de fatos de código (ex.: mesmo plano para 60 e 100 kg). Pode exigir teste temporário para virar fato executável. |
| `EVIDÊNCIA` | Evidência externa | Literatura científica citada; deve ser conferida em DOI/PubMed; não é prova do comportamento do app. |
| `OPINIÃO` | Julgamento técnico | Veredito/recomendação; deve ser julgado pelas premissas e pela evidência. |

### 0.2 Vereditos do auditor

- **CONFIRMADO:** alegação factual e evidência conferem no snapshot/commit.
- **PARCIAL:** parte procede, parte está errada/incompleta; explicar exatamente o quê.
- **REFUTADO:** a evidência contradiz a alegação; mostrar comando/arquivo/linha.
- **NÃO VERIFICÁVEL:** falta acesso, dado, ferramenta ou o item depende de aparelho/uso real; dizer o que seria necessário.

### 0.3 Regras

1. Não confie em documentação como prova; valide no código. `SPORTS_SCIENCE.md`, ADRs e este documento podem ter drift.
2. Não leia, copie ou exponha dados reais de saúde, `fixtures/private/`, `docs/private/`, `_audit_backup/`, segredos ou keystores.
3. Não altere código de produção, testes, documentação existente nem este documento. O único arquivo que o auditor pode criar é `docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md`; se não houver escrita, devolva o relatório no chat.
4. Registre comandos executados e trechos resumidos da saída; separe fato observado de inferência.
5. Se algo não for verificável (ex.: comportamento em aparelho, efeito clínico em usuários reais, texto completo de artigo pago), marque **NÃO VERIFICÁVEL** e diga o que faltaria.
6. Não invente referências, números, limiares ou APIs. Para bibliotecas, use Context7 quando aplicável; para literatura, confira DOI/PubMed.
7. O relatório final deve ser em pt-BR, com código/identificadores em inglês quando citados.

### 0.4 Snapshot e comandos-base

```bash
git rev-parse HEAD
git status --short
git log -1 --format='%h %ad %s' --date=iso
```

No momento da produção deste documento:

- `HEAD = 31ee0e1dfff1c7a5d6f7c7ffdadb2a786409ef02`.
- `git status --short` estava vazio.
- Os testes de domínio diretamente relacionados foram executados com sucesso:
  `./gradlew :core:domain:test --tests "com.meucoach.core.domain.prescription.WeeklyPlanGeneratorTest" --tests "com.meucoach.core.domain.prescription.VolumeProgressionTest" --tests "com.meucoach.core.domain.prescription.StartToRunPrescriptionTest" --tests "com.meucoach.core.domain.prescription.LongRunSizingTest" --console=plain` → `BUILD SUCCESSFUL in 3s`.
- Não foi executado o `check` completo nem testes instrumentados/de aparelho nesta etapa.

---

## 1. Hipótese de veredito executivo (julgar ao final)

**V-01 — Hipótese:** o app hoje **não** atende plenamente diferentes perfis de massa corporal: peso e altura são coletados como dados opcionais, mas nenhum arquivo de `core/domain/src/main` lê `weightKg`/`heightCm`; para mesmo VDOT, disponibilidade, experiência e histórico, um corredor de 60 kg e outro de 100 kg recebem o mesmo plano, a mesma progressão e a mesma recuperação. O conservadorismo genérico (RPE/FC no fácil, prontidão, ACWR, trava de qualidade do iniciante, escada do Começo) protege parte dos perfis, mas não cobre a exposição inicial de um iniciante pesado no plano padrão, não oferece alternativa de baixo impacto e não operacionaliza dor focal/tolerância.

**Premissas principais:** `C-01` a `C-18`, `D-01` a `D-05`, `I-01` a `I-07`, `E-01` a `E-21`.
**Critério:** se qualquer premissa central for REFUTADA (sobretudo `C-01`, `C-03`, `I-01`, `I-02`), o veredito deve ser rebaixado ou reescrito.

### 1.1 Conclusões centrais (cada uma remete às alegações)

| ID | Conclusão | Alegações de apoio |
|---|---|---|
| `K-01` | O peso não tem efeito algum na prescrição atual; é dado descritivo de perfil/export. | `C-01`..`C-07`, `C-13`..`C-17` |
| `K-02` | O volume inicial do plano padrão sem histórico forte é o teto da agenda, não uma dose inicial validada; após `applyLongRunHonesty` o entregue pode ser 160 min (4×60) ou 250 min (6×60), com sessões de 45 min. | `C-08`, `I-02` |
| `K-03` | A fase Começo é conservadora e fixa; após a formatura, registros manuais não viram volume forte e o plano padrão pode partir do teto da agenda; a ponte 25→45 está documentada mas não implementada no gerador. | `C-09`, `C-10`, `I-03`, `I-04`, `D-03` |
| `K-04` | Dor/tolerância, que o ADR 0087 usa como substituto do IMC, é capturada de forma grosseira: Hooper “Dor muscular” 1–5 + booleano de doença/lesão; `R-START-02` (dor ≥3/10, alteração da passada, piora no dia seguinte) não está no motor/catálogo. | `C-11`, `D-04`, `I-07` |
| `K-05` | Não há sessão, modalidade ou copy de cross-training/baixo impacto; esteira só aparece como dica/qualidade; `SPORTS_SCIENCE §9.4` promete algo que o código não faz. | `C-12`, `C-15`, `D-01` |
| `K-06` | Pace/zonas sem ajuste por peso é cientificamente defensável (VO₂ relativo/VDOT já normaliza por massa); o problema está em carga absoluta/impacto, dose inicial, calor e baixo peso, não em prescrever pace diferente por kg. | `C-04`, `E-15`..`E-21`, `I-05` |
| `K-07` | A evidência sobre IMC e lesão é observacional, moderada/baixa, específica por lesão e contraditória em parte; não sustenta gate rígido por IMC nem prescrição de emagrecimento. | `E-01`..`E-12` |

---

## 2. Fatos observados no código (`FATO-C`)

### 2.1 Peso no modelo, perfil, persistência e fingerprints

| ID | Alegação (hipótese) | Evidência no commit | Verificação reproduzível | Falsificação se... |
|---|---|---|---|---|
| `C-01` | `core/domain/src/main` não lê `weightKg`, `heightCm`, IMC, massa corporal, gordura ou massa magra. | `grep` vazio; único match de `height` no domínio é `core/domain/.../story/ArtPhoto.kt:34` (`format.height`, altura de imagem, não corporal). | `grep -rnE '\b(weightKg\|heightCm\|bmi\|BMI\|imc\|IMC\|bodyMass\|bodyFat\|leanMass)\b' core/domain/src/main --include=*.kt` → sem saída. | Existir leitura/uso desses símbolos no domínio (fora de testes). |
| `C-02` | Peso/altura são opcionais no onboarding, persistidos no perfil e exibidos apenas como resumo. | `OnboardingForm.kt:89-90,194-195,234-235,271-283,478-482`; `OnboardingScreen.kt:445-460`; `strings.xml:13-14` (“Altura (opcional)”, “Peso (opcional)”); `ProfileScreen.kt:399-400`; `AthleteProfile.kt:95-96,131-132`; `ProfileMapper.kt:21-22,54-55`; `AthleteProfileEntity.kt:15-16`. | Ler os trechos; `grep -rnE '\b(weightKg\|heightCm)\b' app/src/main --include=*.kt` → 16 linhas, todas em onboarding/profile. | Existir uso em cálculo de treino, UI de prescrição ou saúde. |
| `C-03` | Snapshots/fingerprints de planejamento e da prescrição diária excluem peso/altura. | `PlanningFingerprint.kt:56-74,95-102` (comentário explícito: “Name, avatar, weight, height, sex, city and coordinates are deliberately absent”); `PlanningSnapshotJson.kt:13-24`; `DailyPrescriptionHash.kt:16-21`. | Ler os trechos; alterar conceptualmente `weightKg` não muda nenhum campo do hash. | Algum dos artefatos incluir peso/altura na serialização/hash. |
| `C-04` | Perfil/export incluem peso e altura no JSON de export, mas não há histórico de medições nem `BodyMeasurement`. | `UserDataRepository.kt:230` (`putNullable("weightKg", weightKg)`); `ProfileMapper.kt:21-22`; `DATA_MODEL.md:60,440-442`; `grep -rnE "BodyMeasurement\|WeightRecord\|BodyFat" core app --include=*.kt` → sem saída. | Rodar grep; conferir `UserDataRepository` export; procurar entidades/tabelas de medidas corporais. | Existir tabela/entidade/histórico de peso ou composição no código. |
| `C-05` | `ProfileSyncCalculator` só propõe sincronia de FC máxima e FC de repouso; não sincroniza peso. | `ProfileSyncCalculator.kt:38-48,50-74`; nenhum `weight`/`height` no arquivo. | `grep -n "weight\|height" core/domain/.../ProfileSyncCalculator.kt` → vazio. | Existir proposta de atualização de peso. |

### 2.2 Calibração, zonas, carga e prontidão

| ID | Alegação (hipótese) | Evidência no commit | Verificação reproduzível | Falsificação se... |
|---|---|---|---|---|
| `C-06` | VDOT e zonas de pace/FC não usam peso. VDOT é derivado de velocidade via equação de Daniels (`VO₂ = -4,60 + 0,182258·v + 0,000104·v²`, `%VO₂max` por tempo); pace zones são multiplicadores fixos do limiar; FC é %LTHR. | `CalibrationCalculator.kt:191-233`; `PaceZoneCalculator.kt:31-59`; `HeartRateZoneCalculator.kt:21-49`; `PrescriptionTargets.kt:88-256`. | Ler as funções `vdotRaw`, `thresholdPaceForVdot`, `ranges`, `zoneFor`, `easyTargets`; grep por `weightKg`/`heightCm` nos diretórios `calibration`, `zones`, `prescription` → vazio. | Qualquer fórmula dessas incluir massa/altura/IMC. |
| `C-07` | Métricas de carga não usam peso: TRIMP usa sexo, FC repouso/máxima; rTSS usa pace/limiar; sRPE = RPE × minutos; ACWR/CTL/ATL/TSB derivam desses valores. | `TrainingLoadCalculator.kt:16-61,64-101`; `TrainingLoadEngine.kt:327-406,465-527`; o único campo de perfil usado é `restingHeartRate`, `maxHeartRateObserved`, `thresholdPace`, `sex`, `timezone` (`TrainingLoadEngine.kt:338,471-493`). | `grep -n "profile\." TrainingLoadEngine.kt`; ler `TrainingLoadCalculator`. | Massa participar de TRIMP/rTSS/sRPE/ACWR ou de alguma métrica de carga absoluta. |
| `C-08` | Prontidão não usa peso; pesos 35/25/25/15 = subjetivo, sono, HRV, RHR; dor corporal só entra como `soreness` 1–5 na soma do Hooper. | `ReadinessCalculator.kt:14-20,118-119`; `CheckInReadiness.kt:5-14`; `DailyCheckIn.kt:15-33`; `ReadinessModels.kt:25-39`. | Ler os arquivos; `grep -n "weight\|height" ReadinessCalculator.kt` → vazio. | Peso/altura influenciar prontidão ou houver outro campo de dor além de `soreness`/`illnessOrInjury`. |

### 2.3 Planejamento, progressão, longão e Começo

| ID | Alegação (hipótese) | Evidência no commit | Verificação reproduzível | Falsificação se... |
|---|---|---|---|---|
| `C-09` | Progressão semanal é fixa em +6% sobre `strongMinutes` (4 semanas), apenas com gates de adesão ≥80%, prontidão verde, carga objetiva conhecida, monotonia <2, strain sem spike e ACWR confiável 0,8–1,3; sem peso. | `VolumeProgression.kt:80-156,177-183` (`GROWTH_PERCENT=6`, `GROWTH_FACTOR=1.06`, `MIN_COMPLETION=0.80`); `WeeklyPlanGenerator.kt:922-949`. | Ler `VolumeProgression.decide`; `grep -n "weightKg\|heightCm" VolumeProgression.kt WeeklyPlanGenerator.kt` → vazio. | Peso alterar taxa, gates ou alvo de progressão. |
| `C-10` | Sem referência de volume utilizável (inclui `NO_HISTORY`), o alvo é exatamente o teto de disponibilidade (`availabilityCeilingMinutes`); o gerador calcula esse teto somando as durações das sessões antes de `applyLongRunHonesty`. | `VolumeProgression.kt:88-102`; `WeeklyPlanGenerator.kt:920,922-925,955-966,985-997`; teste `VolumeProgressionTest.kt:14-23`; teste `WeeklyPlanGeneratorTest.kt:63-100`. | Ler os trechos; rodar `./gradlew :core:domain:test --tests "*VolumeProgressionTest" --tests "*WeeklyPlanGeneratorTest"` (verde no snapshot). | Outro caminho para `NO_HISTORY` que não devolva o teto. |
| `C-11` | `applyLongRunHonesty` mantém o longão como a sessão mais longa: se o longão for menor que a maior outra sessão, trunca as outras sessões para a duração do longão. | `WeeklyPlanGenerator.kt:1432-1501` (loop de truncagem em `1490-1501`); título “Corrida mais longa” em `1470-1485`. | Ler `applyLongRunHonesty`; conferir `LONG_RUN_HONEST_TITLE` e o loop. | As sessões não-longas não serem truncadas ou o longão não for 45 em iniciante sem referência. |
| `C-12` | Longão do iniciante sem referência usa piso de 45 min (`LONG_RUN_RAMP_MIN=10` só se houver referência; `limit = reference?.minutes?.plus(10) ?: floor`); cap 150 para iniciante/intermediário, 180 avançado; sem peso. | `WeeklyPlanGenerator.kt:1367-1373,1381-1419,2167-2170`; `LongRunReference.kt:31-61`. | Ler funções; `longRunFloorMinutes(BEGINNER)=45`; `longRunRamp` com `reference=null` → `limit=45`. | Outro valor para iniciante sem referência ou uso de peso. |
| `C-13` | `StartToRun` é escada fixa de 12 semanas, 3 sessões/semana, 15–35 min, RPE 4/talk test, avança com ≥2/3 de adesão; sem peso/IMC. Sessões do Começo são `WorkoutType.EASY` com `CompletionEvidence.MANUAL` possível; `MANUAL` não é evidência forte e nunca alimenta volume. | `StartToRun.kt:80-98,107-131`; `StartToRunWeekGenerator.kt:20,29-62`; `StartToRunCoordinator.kt:27-45`; `StartToRunStore.kt:40-52,73-79`; `SessionExecution.kt:8-20`; `VolumeReference.kt:15-28`; `VolumeReferenceProjection.kt:39-48`. | Ler os arquivos; `grep -n "weightKg\|heightCm" StartToRun*.kt` → vazio; `grep -n "source != ActivitySource.MANUAL" VolumeReferenceProjection.kt` → linha 42. | Peso/IMC alterar escada, ou sessão manual do Começo alimentar `strongMinutes`. |
| `C-14` | A ponte pós-Começo 25→30→35→40→45 está descrita em `ADR 0087:40` e `SPORTS_SCIENCE.md:790` (`R-PLAN-03 v3`), mas não há implementação no gerador padrão; `R-PLAN-14` aparece apenas no `ExplanationCatalog.kt:150-152`, e `ARCHITECTURE.md:305` diz que `R-PLAN-14` completa está fora da Fase A. | `ADR 0087:40,73`; `SPORTS_SCIENCE.md:790,773`; `ExplanationCatalog.kt:150-152`; `ARCHITECTURE.md:305`; `grep -rniE "bridge\|ponte\|25.?→.?30\|25.?->.?30" core/domain/src/main app/src/main --include=*.kt` → só `StoryExportFailureStore.kt:12` (outro contexto). | Rodar os greps; ler `WeeklyPlanGenerator.generate` e `longRunRamp`; verificar se existe código de ponte. | Existir implementação da ponte/R-PLAN-14 fora de `ExplanationCatalog` no código de produção. |
| `C-15` | Onboarding só ativa o Começo se a resposta a “corre 20 min seguidos?” for “Não” ou “Consigo com pausas”; “Sim, consigo” segue para o plano padrão. Não há ramificação por peso/IMC nessa decisão. | `OnboardingScreen.kt:483-500` (`startToRunOptIn = value != RunAnswer.RUNS_20`); `OnboardingViewModel.kt:244-261`; `OnboardingForm.kt:89-111`. | Ler os trechos; `grep -rn "startToRunOptIn" app/src/main --include=*.kt`. | Peso/IMC influenciar a escolha de estágio. |

### 2.4 Checagem da dor, baixo impacto, calorias, Health Connect e calor

| ID | Alegação (hipótese) | Evidência no commit | Verificação reproduzível | Falsificação se... |
|---|---|---|---|---|
| `C-16` | Dor é grosseira: `DailyCheckIn.soreness` é inteiro 1–5 (“Dor muscular”), `illnessOrInjury` é booleano; não há dor focal 0–10, alteração da passada, piora no dia seguinte, `painScale`, `talkTest` ou `runningSec`. `CheckInReadiness` mapeia apenas `illnessOrInjury` como sinal; `soreness` só entra no Hooper. | `DailyCheckIn.kt:15-33`; `ReadinessModels.kt:25-39`; `CheckInReadiness.kt:5-14`; `ReadinessCalculator.kt:88-92,118-119`; `CheckInScreen.kt:158-218`; `CheckInViewModel.kt:24-55`; `SessionExecution.kt:42-79`; `grep -rnE "painScale\|talkTest\|runningSec\|painLocation\|gaitAlteration" core app --include=*.kt` → vazio. | Rodar greps; ler os arquivos; conferir `ExplanationCatalog.kt:138-152` (não há `R-START-02`). | Existir outro campo/gate de dor focal ou `R-START-02` implementado no código. |
| `C-17` | Não há sessão, modalidade ou copy de baixo impacto/cross-training (bicicleta, elíptico, caminhada inclinada etc.); `ActivityModality` só tem `OUTDOOR`, `TREADMILL`, `UNKNOWN`; esteira aparece como dica/regime de qualidade/calor, não como sessão alternativa estruturada para fácil/longo. | `ActivityModality.kt:8-12`; `WorkoutType` em `WorkoutRecommender.kt:20-25`; `TreadmillQualityHint.kt:20-37`; `DailyPrescriptionEngine.kt:679-688,751-780`; `WorkoutRecommender.kt:129-130,259-269`; `grep -rniE "bicicleta\|baixo impacto\|cross.?training\|bike\|el[ií]ptic\|inclinada" app/src/main core/*/src/main --include=*.kt --include=*.xml` → sem saída. | Rodar grep e ler os arquivos; procurar `WorkoutType`/`SessionRole`/`ActivityModality` adicionais. | Existir tipo de sessão ou modalidade de baixo impacto no plano/código de produção. |
| `C-18` | Calorias são apenas importadas de FIT/TCX e exibidas; não há cálculo de gasto energético a partir do peso/perfil. | `FitParser.kt:147`; `TcxParser.kt:76,139`; `ActivityDetailFormatters.kt:40-41`; `StoryMetrics.kt:22,67,150,212`; `grep -rn "calories" core/domain/src/main --include=*.kt` → só parser/story. | Ler os trechos; procurar cálculo de kcal por peso. | Existir estimativa de kcal usando `weightKg`/`heightCm`/peso. |
| `C-19` | Health Connect lê apenas sono, RHR, HRV e SpO2; não há `WeightRecord`, `BodyFatRecord` ou `BodyMeasurement` no código; `DailyMetrics` só tem esses quatro campos. | `HealthConnectDailySource.kt:61-66,96-132`; `DailyMetrics.kt:9-20`; `DATA_MODEL.md:60,440-442`; `grep -rnE "WeightRecord\|BodyFatRecord\|BodyMeasurement" core app --include=*.kt` → sem saída. | Ler os arquivos; rodar grep. | Existir leitura/sincronização de peso/composição. |
| `C-20` | Calor/`HeatSignal` usa apenas autorrelato/previsão e `HeatLevel.NONE/HOT`; não há peso, altura, IMC, BSA:mass ou WBGT na decisão. | `DailyCheckIn.kt:10-13,22`; `HeatSignal.kt`; `DailyPrescriptionEngine.kt:16-27,679-780`; `WorkoutRecommender.kt:65,106-109,259-269`; `PrescriptionTargets.kt:60-76,88-97`; grep por `bmi/imc/bodyMass` no domínio → vazio. | Ler `HeatSignal`/trechos; grep no domínio. | Peso/altura/BSA/IMC influenciar decisão de calor. |

---

## 3. Fatos documentais e divergências (`FATO-D`)

| ID | Alegação (hipótese) | Evidência documental | Verificação | Falsificação se... |
|---|---|---|---|---|
| `D-01` | `SPORTS_SCIENCE.md §9.4` promete progressão conservadora e incentivo a cross-training de baixo impacto com IMC elevado, mas o ADR 0087 decide que **IMC não é gate** e registra a divergência doc×código (M-11); nenhum dos dois comportamentos está no motor (ver `C-01`, `C-17`, `C-20`). | `SPORTS_SCIENCE.md:648-653`; `ADR 0087:68`; `ADR 0087:30-34,43-45`. | Ler os trechos e confrontar com `C-01`/`C-17`/`C-20`. | Código implementar um dos comportamentos ou doc/ADR não conterem essas frases. |
| `D-02` | `DATA_MODEL.md` afirma que há histórico de peso em `BodyMeasurement` (`DATA_MODEL.md:60`) e lista `WeightRecord -> BodyMeasurement` como planejado, com a observação explícita de que a tabela não existe (`:440-442`); o código confirma ausência (`C-04`, `C-19`). | `DATA_MODEL.md:60,440-442`. | Ler; confrontar com `grep` de `BodyMeasurement`. | Tabela/entidade existir ou doc não dizer que é planejada. |
| `D-03` | ADR 0087 (`:40`) e `R-PLAN-03 v3` (`SPORTS_SCIENCE.md:790`) descrevem a ponte pós-Começo 25→30→35→40→45 e `R-PLAN-14`; `ARCHITECTURE.md:305` e `ADR 0087:73` dizem que `R-PLAN-14` completa/GUIDED estão fora da Fase A. O código não implementa a ponte nem emite `R-PLAN-14` (`C-14`). | `ADR 0087:40,43-45,73`; `SPORTS_SCIENCE.md:773,790`; `ARCHITECTURE.md:305`; `ExplanationCatalog.kt:150-152`. | Ler; rodar greps de `C-14`. | Existir implementação em outro módulo/fluxo não procurado (ex.: `app/src/main`). |
| `D-04` | `R-START-02` está no catálogo de regras (“Dor ≥3/10, alteração da passada ou piora no dia seguinte: parar/reduzir”, `STRONG`) e §9.2 detalha a conduta (`SPORTS_SCIENCE.md:632-636`), mas a regra não aparece no código de produção nem no `ExplanationCatalog`; a captura real é `C-16`. | `SPORTS_SCIENCE.md:632-636,766`; `grep -rn "R-START-02" core/domain/src/main app/src/main --include=*.kt` → sem saída. | Rodar grep; conferir `ExplanationCatalog`. | Haver implementação/citação em código de produção. |
| `D-05` | `SPORTS_SCIENCE.md §4.1` (`:91`) lista idade, sexo, altura e peso como dados de entrada; altura/peso não são usados pelo motor (`C-01`). | `SPORTS_SCIENCE.md:89-98`; `PRODUCT.md:32` (usuário 0: 174 cm / 97 kg); `SPORTS_SCIENCE.md:685` (97 kg, 174 cm, 38 anos, 5 km 30:59). | Ler; confrontar com `C-01`. | Os dados serem usados em outro lugar do motor. |

---

## 4. Inferências de prescrição (`INFERÊNCIA`) — com reprodução

> Todas as inferências abaixo assumem o snapshot e podem virar `FATO-C` com leitura/teste temporário. O auditor deve tentar refutá-las: se achar caminho diferente, corrija.

| ID | Inferência | Premissas | Reprodução / cálculo | Falsificação se... |
|---|---|---|---|---|
| `I-01` | Dois perfis idênticos em VDOT, experiência, disponibilidade, preferências e histórico, diferindo **apenas** em `weightKg`/`heightCm`, recebem o mesmo plano semanal, a mesma prescrição diária, as mesmas zonas e a mesma recuperação. | `C-01`, `C-03`, `C-06`..`C-09`, `C-13`, `C-19` | Como nenhum campo de peso/altura é lido no domínio nem nos hashes, a igualdade de saída é consequência direta. | Existir algum caminho de decisão que leia peso/altura (inclusive via `AthleteProfile` serializado/igualdade, Coach, UI ou outro módulo). |
| `I-02` | Iniciante no plano padrão, prontidão verde, sem histórico forte, sem prova/recuperação, disponibilidade de 4 dias × 60 min, recebe: `strides` 25 + 2 sessões `EASY` de 60 + `LONG` de 45 (bruto = **190**); `VolumeProgression` `NO_HISTORY` devolve `availabilityCeilingMinutes=190`; `applyLongRunHonesty` vê `longestOther=60 > 45` e trunca as `EASY` para 45, fechando **160 min/semana** (25 + 45 + 45 + 45), com o `LONG` de 45 rotulado “Corrida mais longa”. Com 6 dias × 60: bruto 310 (25 + 4×60 + 45), alvo 310, entregue **250** (25 + 4×45 + 45). | `C-10`, `C-11`, `C-12`; `WeeklyPlanGenerator.kt:1343-1353,1414-1419,1432-1501`; `WeeklyPlanQuality.kt:401`; `WeeklyPlanGeneratorTest.kt:63-100` (teste 3 dias 40/40/90 → 110). | Ver cálculo em §4.1 abaixo; opcionalmente inserir teste temporário na classe `WeeklyPlanGeneratorTest` usando os helpers privados da própria classe (não commitar) e rodar `./gradlew :core:domain:test --tests "*WeeklyPlanGeneratorTest"`. | O cálculo não reproduzir 160/250, houver corte de qualidade/piso, ou a prontidão/ausência de check-in alterar o plano entregue (o gate diário pode reduzir depois; o plano semanal acima é antes do dia). |
| `I-03` | Iniciante que responde “Sim, consigo” correr 20 min seguidos no onboarding **não** entra no Começo; vai para o plano padrão, mesmo com IMC ≥30 (peso não é consultado). Só “Não” ou “Consigo com pausas” ativam `StartToRunStore`. | `C-15` | Ler `OnboardingScreen.kt:483-500`; `OnboardingViewModel.kt:244-261`. | Peso/IMC influenciar o roteamento ou a pergunta ter outro fluxo. |
| `I-04` | Após a formatura do Começo (semana 12, ou formatura antecipada por 25 min contínuos), se o usuário só tiver registros `MANUAL` (piloto sem vestível), não há `StrongRun`/`strongMinutes`; a primeira semana do plano padrão cai em `NO_HISTORY` = teto da agenda (sujeito a piso/truncagem), podendo saltar de 3 sessões de 35 min (25 min correndo cada = 75 min de corrida/semana) para, p. ex., 160 min/semana com 4 dias de 60 min disponíveis. | `C-10`, `C-11`, `C-13`, `C-14`, `C-15` | `StartToRun` semana 12: `continuousRunMin=25`, `totalMin=35`, 3 sessões (`StartToRun.kt:130`, `StartToRunWeekGenerator.kt:20`); `StartToRunCoordinator` só gradua/avança por `DONE` (`:34-43`); `MANUAL.isStrong=false` (`SessionExecution.kt:20`); `VolumeReferenceProjection` filtra `source != MANUAL` (`:42`); sem refs → `NO_HISTORY` (`VolumeProgression.kt:95-102`). | O saldo de semanas/atividades importadas criar referência forte, ou existir lógica de ponte/volume manual em outro módulo. |
| `I-05` | O mesmo plano para 60 e 100 kg significa que a taxa de progressão (+6%) e o alvo de longão (piso 45/60, alvo 28%, teto 150/180) são idênticos; a carga absoluta de impacto não é representada. Em física simples, para mesma distância/velocidade, o peso de 100 kg implica ~+67% de força de sustentação vs 60 kg (`m·g`), atenuada por adaptações biomecânicas. | `C-01`, `C-07`, `C-09`, `C-12`; `E-08`..`E-10`, `E-15`..`E-17` | `100/60 = 1,667` → +66,7%; conferir que nenhuma métrica de impacto/absoluta existe em `TrainingLoadCalculator`/`TrainingLoadEngine`. | Existir métrica de carga absoluta/impacto em algum lugar do app. |
| `I-06` | O app não tem como detectar baixo peso/composição ou risco ósseo: não calcula IMC, não coleta gordura/massa magra/cintura, não lê Health Connect de peso; só exibe “Peso” e “Altura”. | `C-01`, `C-02`, `C-04`, `C-05`, `C-19` | Ler `ProfileScreen.kt:399-400`; `grep` de `bmi/imc/bodyFat` → sem saída. | Existir cálculo/flag de IMC/composição/baixo peso em outro módulo. |
| `I-07` | Reportar “Dor muscular” 5/5 sem marcar “Doente ou lesionado?” não existe como gate explícito de dor ≥3/10/alteração da passada/piora no dia seguinte; a dor só reduz o componente subjetivo do Hooper (peso 35% na prontidão), podendo ou não rebaixar o nível conforme os demais componentes. | `C-16`, `D-04` | `ReadinessCalculator.kt:14-20,118-119`; `DailyCheckIn.kt:27,32-33`; `CheckInReadiness.kt:5-14`; exemplo: `hooperSum` 4–20; `subjectiveScore=(20-hooperSum)/16*100`; sozinho, `soreness=5` não gera `ILLNESS_OR_INJURY` nem `SHORT_SLEEP`. | Existir regra explícita de dor ≥3/10 ou `R-START-02` no motor. |
| `I-08` | O usuário 0 documentado (97 kg, 174 cm) tem IMC ≈ 32,04 kg/m²; o app não usa esse número em nenhuma decisão. | `PRODUCT.md:32`; `SPORTS_SCIENCE.md:685` | `python3 -c "print(round(97/1.74**2, 2))"` → `32.04`; confrontar com `C-01`. | O IMC aparecer em alguma decisão/copy do app. |

### 4.1 Detalhamento do cálculo de `I-02`

Premissas: `WeeklyPlanGenerator`, `profile.experience = BEGINNER`, `weekStart = today` (segunda), `readiness = GREEN` sem flags, `load = null` ou qualquer estado (não usado para `NO_HISTORY`), `volumeReferences` vazio/ausente, sem prova, sem recuperação, sem deload, disponibilidade = 4 dias (ex.: seg/qua/sex/dom) × 60 min.

1. `plannedDuration`: `day == stridesDay` → `min(60, MICRO_DOSE_MIN=25) = 25`; demais dias não-longos → `min(60, MAX_EASY_MIN=60) = 60`; long day é escolhido por maior disponibilidade/prioridade de fim de semana → domingo.
2. `longRunRamp`: `reference = null` (sem longão normal anterior) → `limit = floor = 45`; `longRunCandidate` = `max(45, 60+5, round((25+60+60)×0,28/0,72)) = max(45,65,56) = 65`; `longRunTarget = min(maxAvailable=60, cap=150, max(45, min(65,45))) = 45`.
3. Sessões brutas: `[EASY 25 (strides), EASY 60, EASY 60, LONG 45]`; `availabilityCeiling = 190`.
4. `VolumeProgression.decide`: lista de referências utilizáveis vazia → `VolumeDecision(minutes=190, block=NO_HISTORY)`.
5. `fitToVolume(target=190)`: `current=190`, nada a cortar.
6. `applyLongRunHonesty`: `duration=45`, `longestOther=60`; entra no ramo `duration < longestOther` (título `LONG_RUN_HONEST_TITLE` = “Corrida mais longa”, `PlanDecisionReason.LONG_DAY_TOO_SHORT`); o `map` final trunca qualquer não-`LONG` com `minutes > 45` para 45 → `[25,45,45,45]`; `weeklyMinutes = 160`.
7. Para 6 dias × 60: brutos `[25,60,60,60,60,45]` = 310; `NO_HISTORY` = 310; `applyLongRunHonesty` → `[25,45,45,45,45,45]` = 250.

**Teste temporário sugerido (não commitar):** adicionar em `WeeklyPlanGeneratorTest` (que já tem os helpers privados `input`, `profile`, `readiness`, `load`) um teste com `profile(Experience.BEGINNER, mapOf(MONDAY to 60, WEDNESDAY to 60, FRIDAY to 60, SUNDAY to 60))`, `readiness(ReadinessLevel.GREEN)` e `input(...)`; esperar `sessions.size == 4`, `weeklyMinutes == 160`, `longRunMinutes == 45`, título do `LONG` = “Corrida mais longa”. Repetir com 6 dias e esperar 250.

---

## 5. Evidência científica externa (`EVIDÊNCIA`)

> A seleção é **não exaustiva** e foi feita por busca web em 20/12/2026. O auditor deve verificar DOI/PubMed e, quando possível, o texto/abstract original; não aceitar resumos de imprensa. As limitações estão explícitas; nenhuma referência aqui é prova de comportamento do app.

| ID | Referência (autores, ano, título, periódico, DOI/PMID) | Achado/conclusão | Limitações / certeza | Uso nesta auditoria |
|---|---|---|---|---|
| `E-01` | Naderi A, Shaabani F, Gholami F, Degens H (2026). *Injury-specific associations between body mass index and running-related injuries: A systematic review and meta-analysis.* PLoS One 21(12):e0363353. doi:10.1371/journal.pone.0363353. PMID 43171368. | 35 coortes prospectivas. +1 kg/m² de IMC → HR 1,052 para RRI geral (IC 1,030–1,074; 6 coortes); maior IMC associado a dor patelofemoral; menor IMC associado a fratura por estresse de membro inferior (MD −0,74 kg/m²); sem associação com tendinopatia de Aquiles; MTSS frágil/heterogêneo. | Observacional; apenas 6 coortes no HR; intervalos de previsão largos; IMC não distingue gordura/músculo; não causal; autores explicitamente contra prescrever perda de peso só por IMC (LEA/RED-S). | Base para “contexto, não gate” (`K-07`). |
| `E-02` | Nielsen RO, Bertelsen ML, Parner ET, Sørensen H, Lind M, Rasmussen S (2014). *Running more than three kilometers during the first week of a running regimen may be associated with increased risk of injury in obese novice runners.* Int J Sports Phys Ther 9(3):338–345. PMID 24944852. | 749 novatos; IMC>30 correndo 3–6 km ou >6 km na 1ª semana: diferença de risco acumulada de lesão 14,3% e 16,2% vs referência (<3 km, IMC≤30); NNT 8,5 para reduzir distância. | Observacional, 3 semanas, grupos de IMC>30 pequenos, ajuste limitado (só distância da semana 2); não causal. | Suporta dose inicial conservadora para novatos com IMC>30 (`I-02`, `R-01`). |
| `E-03` | Bertelsen ML, Hansen M, Rasmussen S, Nielsen RO (2018). *The start-to-run distance and running-related injury among obese novice runners: a randomized trial.* Int J Sports Phys Ther 13(6):943–955. PMID 30534460; PMCID PMC6253747. | ECR n=56, IMC 30–35, 3 vs 6 km/semana por 4 semanas: ITT −16,3% lesão (IC −43,8 a 11,3; p=0,25); per-protocol −31,2% lesão (IC −57,0 a −5,2; p=0,02) e −47,8% sintomas de overuse (p=0,01). | Subpotente (meta 140, incluídos 56), 4 semanas, análise per-protocol sujeita a viés, 15 sem upload, recrutamento encerrado antes do previsto. | Suporte limitado a começar por 3 km/semana; não é limiar definitivo. |
| `E-04` | Bertelsen ML, Hansen M, Rasmussen S, Nielsen RO (2018). *How do novice runners with different body mass indexes begin a self-chosen running regime?* J Orthop Sports Phys Ther 48(11):873–877. doi:10.2519/jospt.2018.8169. | 914 novatos; sobrepeso/obesidade correram mais devagar, mas distância/duração semanais semelhantes às de normoponderais. | Observacional de 7 dias; dose escolhida pelo usuário. | Sugere que orientação por peso pode ser necessária; não prova obrigatoriedade. |
| `E-05` | Buist I, Bredeweg SW, Lemmink KAPM, van Mechelen W, Diercks RL (2010). *Predictors of running-related injuries in novice runners enrolled in a systematic training program.* Am J Sports Med 38(2):273–280. doi:10.1177/0363546509347985. | 532 novatos: em homens, IMC HR 1,15/unidade (IC 1,05–1,26); em mulheres, sem associação; lesão prévia forte preditor. | Observacional; perfis por sexo diferentes. | Evidência de associação em novatos, não de gate. |
| `E-06` | Lindman I, Abrahamson J, Nielsen RO (2025). *Runners with a high body mass index and previous running-related problems is a high-risk population for sustaining a new running-related injury: A 18-month cohort study.* Eur J Sport Sci 25(1):e12206. doi:10.1002/ejsc.12206. | 6.861 corredores: IMC>30 + problema prévio nos últimos 3 meses = 71% de incidência acumulada vs 43% em IMC 19–25 sem problema prévio (diferença 27,6%). | Observacional, 18 meses; definições autorreportadas. | Apoia combinar massa com lesão prévia; não usar IMC sozinho. |
| `E-07` | Juhler C, Andersen KB, Nielsen RO, Bertelsen ML (2020). *Knee Injuries in Normal-Weight, Overweight, and Obese Runners: Does Body Mass Index Matter?* J Orthop Sports Phys Ther 50(7):397–401. doi:10.2519/jospt.2020.9233. | 2.612 corredores de 4 coortes: proporção de lesões no joelho 13% menor em sobrepeso e 12% menor em obesos vs normoponderais; maior proporção de lesões na perna. | Descritivo, sem causalidade; proporção ≠ incidência absoluta. | Mostra conflito/heterogeneidade por local de lesão; reforça não criar regra simples. |
| `E-08` | Vincent HK, Kilgore JE 3rd, Chen C, Bruner M, Horodyski M, Vincent KR (2020). *Impact of Body Mass Index on Biomechanics of Recreational Runners.* PM&R 12(11):1106–1112. doi:10.1002/pmrj.12335. | 18 corredores com obesidade vs 36 pareados: menor pico normalizado de GRF e VALR, mas maior impulso absoluto de GRF (339,6 ± 55,2 vs 255,0 ± 45,8 N·s), maior rigidez vertical, passada mais larga e momentos de quadril maiores. | Caso-controle pequeno, velocidade pareada; adaptações neuromusculares. | Base para carga absoluta maior sem assumir que pico normalizado é maior. |
| `E-09` | Willy RW, Willson JD, Clowers K, Baggaley M, Murray N (2016). *The effects of body-borne loads and cadence manipulation on patellofemoral and tibiofemoral joint kinetics during running.* J Biomech 49(16):4028–4033. doi:10.1016/j.jbiomech.2016.10.043. | +15 kg em vest aumentou pico e carga cumulativa de joelho; cadência +7,5% reduziu carga por passo e parcialmente por km. | Carga externa experimental, não adiposidade; amostra pequena. | Ilustra relação massa↔carga e potencial de cadência; não valida fórmula no app. |
| `E-10` | Rice H, Seynnes O, Werkhausen A (2023). *Effect of increased running speed and weight carriage on peak and cumulative tibial loading.* Scand J Med Sci Sports 33(12):2516–2523. doi:10.1111/sms.14476. | +20% de massa em vest aumentou pico e carga tibial cumulativa por km em 6,6% e 8,5%; velocidade também aumentou carga. | n=14 homens treinados; carga adicional aguda; não é ganho de peso crônico. | Evidência biomecânica de que carga absoluta cresce com massa, mas menos que proporcional em parte dos desfechos. |
| `E-11` | Damsted C, Glad S, Nielsen RO, Sørensen H, Malisoux L (2018). *Is there evidence for an association between changes in training load and running-related injuries? A systematic review.* Int J Sports Phys Ther 13(6):931–942. doi:10.26603/ijspt20180931. | 4 estudos; evidência muito limitada; sem suporte para a regra dos 10%; >30% de aumento semanal/semana associado a HR 1,59 (IC 0,96–2,66); 10% vs 24% sem diferença (HR 0,8; IC 0,6–1,3). | Poucos estudos, novatos/amadores, definições heterogêneas. | Suporta conservadorismo sem tratar 6% ou 10% como lei. |
| `E-12` | Fredette A, Roy JS, Perreault K, Dupuis F, Napier C, Esculier JF (2022). *The Association Between Running Injuries and Training Parameters: A Systematic Review.* J Athl Train 57(7):650–671. doi:10.4085/1062-6050-0195.21. | 36 artigos, 23.047 corredores; evidência conflitante entre distância/duração/frequência/intensidade e mudanças; regra dos 10% não justificada. | Heterogeneidade de definições de lesão; muitos observacionais. | Reforça que não há taxa universal validada por massa. |
| `E-13` | Warden SJ, Davis IS, Fredericson M (2014). *Management and Prevention of Bone Stress Injuries in Long-Distance Runners.* J Orthop Sports Phys Ther 44(10):749–765. doi:10.2519/jospt.2014.5334. | Remodelação óssea leva ~3–4 meses; magnitude, taxa e número de ciclos de carga importam; progressão rápida pode superar capacidade. | Comentário clínico (nível 5), narrativo. | Contexto para progressão conservadora e risco ósseo em baixo peso. |
| `E-14` | Lazarczuk SL, Maniar N, Opar DA, Duhig SJ, Shield A, Barrett RS, Bourne MN (2022). *Mechanical, Material and Morphological Adaptations of Healthy Lower Limb Tendons to Mechanical Loading: A Systematic Review and Meta-Analysis.* Sports Med 52(10):2405–2429. doi:10.1007/s40279-022-01695-y. | Carga mecânica aumenta rigidez/molde de tendão; maioria dos estudos ≤14 semanas; curso temporal e dose-resposta inconsistentes. | Heterogeneidade de protocolos, amostras pequenas. | Adaptação tecidual é mais lenta que ganho aeróbio; não valida prazo individual. |
| `E-15` | Teunissen LPJ, Grabowski A, Kram R (2007). *Effects of independently altering body weight and body mass on the metabolic cost of running.* J Exp Biol 210(24):4418–4427. doi:10.1242/jeb.004481. | Suporte do peso ≈74% do custo metabólico líquido; adicionar massa sem peso não alterou substancialmente o custo; custo absoluto cresce com peso. | n=10; manipulação aguda em esteira; extrapolação a 0 g. | Explica por que o custo absoluto/calor cresce com massa embora o VO₂ relativo seja normalizado. |
| `E-16` | Taboga P, Lazzer S, Fessehatsion R, Agosti F, Sartorio A, di Prampero PE (2012). *Energetics and mechanics of running men: the influence of body mass.* Eur J Appl Physiol 112(12):4027–4033. doi:10.1007/s00421-012-2389-6. | 10 obesos graves (108,5–172 kg) vs 15 normais (52–89 kg) a 8 km/h: custo energético específico e trabalho mecânico por kg independentes da massa; total escala com massa. | Amostra pequena, uma velocidade, homens/jovens. | Sustenta que pace/VDOT relativo não precisa mudar por kg, mas energia/calor absolutos mudam. |
| `E-17` | Barnes KR, Kilding AE (2015). *Running economy: measurement, norms, and determining factors.* Sports Med Open 1:8. doi:10.1186/s40798-015-0007-y. | Revisão: massa e distribuição de massa influenciam economia; relação inversa pequena/moderada entre massa e economia por kg; normalização por kg é imperfeita. | Revisão narrativa/metodológica. | Limita a interpretação de VO₂/kg/VDOT como normalização perfeita. |
| `E-18` | Giersch GEW, Taylor KM, Caldwell AR, Charkoudian N (2023). *Body mass index, but not sex, influences exertional heat stroke risk in young healthy men and women.* Am J Physiol Regul Integr Comp Physiol 324(1):R15–R19. doi:10.1152/ajpregu.00168.2022. | 7.650 militares dos EUA: +3% de risco de EHS por unidade de IMC; sem diferença por sexo. | Coorte militar observacional; não controla condicionamento/aclimatação/hidratação; não prova causalidade. | Contexto suave de calor, não gate. |
| `E-19` | Roberts WO et al. (2023). *ACSM Expert Consensus Statement on Exertional Heat Illness: Recognition, Management, and Return to Activity.* Curr Sports Med Rep 22(4):134–149. doi:10.1249/JSR.0000000000001058. | Lista sobrepeso/IMC alto entre fatores predisponentes de doença pelo calor, junto com baixo condicionamento, falta de aclimatação e calor extremo. | Consenso; fatores interdependentes. | Sustenta cautela adicional no calor; não valida IMC como bloqueio. |
| `E-20` | Taylor KM, Giersch GEW, Caldwell AR, Epstein Y, Charkoudian N (2024). *Relation of body surface area-to-mass ratio to risk of exertional heat stroke in healthy men and women.* J Appl Physiol 136(3):549–554. doi:10.1152/japplphysiol.00597.2023. | BSA:mass menor associado a maior risco de EHS em militares, persistindo após ajuste por peso/IMC/BSA. | Observacional; coorte militar; associação não causal. | Mecanismo biopsicossocial plausível para contexto de calor. |
| `E-21` | Wu H, Brooke-Wavell K, Fong DTP, Paquette MR, Blagrove RC (2024). *Do Exercise-Based Prevention Programs Reduce Injury in Endurance Runners? A Systematic Review and Meta-Analysis.* Sports Med 54(5):1249–1267. doi:10.1007/s40279-024-01993-7. | 9 artigos, 1.904 participantes; programas de exercício não reduziram significativamente lesão/ taxa de lesão em geral; subgrupo supervisionado teve menor risco; 7/9 baixa qualidade. | Heterogeneidade, baixa qualidade, subgrupo post hoc. | Sustenta não prescrever força como solução garantida e manter força como rotina do usuário. |

### 5.1 Matriz ciência × algoritmo (julgamento derivado)

| Tema | Evidência | Algoritmo atual (fatos) | Julgamento (`OPINIÃO` a validar) |
|---|---|---|---|
| Carga mecânica | `E-08`, `E-09`, `E-10`: carga absoluta cresce com massa, com adaptações; `E-01`, `E-05`, `E-06`: risco maior em subgrupos (novato/lesão prévia/IMC alto), específico por lesão. | `C-01`, `C-07`: nenhuma métrica de impacto/massa; carga relativa. | **Lacuna real.** Não criar “fórmula de carga articular”; usar dose inicial conservadora, contexto de massa e dor/tolerância. |
| Progressão/dose inicial | `E-02`..`E-05`, `E-11`..`E-14`: evidência limitada, sem regra universal; começo mais curto em novatos obesos é plausível; adaptação lenta. | `C-09`..`C-12`: +6% fixo com gates; `NO_HISTORY` = teto da agenda; `applyLongRunHonesty` trunca. | **Lacuna maior:** o +6% é conservador, o **ponto de partida** não é; mesma regra para 60 e 100 kg. |
| Recuperação | `E-06`, `E-13`, `E-14`: multifatorial; lesão prévia + massa alta é subgrupo de risco; tecidos têm tempos distintos; sem evidência de janela pós-prova por peso. | `C-08`, `C-16`: prontidão 35/25/25/15; `RecoveryWindow` por distância; dor grosseira. | Não inventar recuperação proporcional ao peso; lacuna é operacionalizar dor/tolerância e histórico de lesão. |
| Zonas/pace | `E-15`..`E-17`: VO₂/kg normaliza parcialmente; custo absoluto/calor crescem com massa. | `C-06`: VDOT por velocidade; zonas fixas; fácil/longo com FC/RPE; qualidade com pace; calor +3%/RPE+1. | **Sem lacuna em pace por peso**; não introduzir ajuste de pace por kg. Lacuna em calor/energia absoluta. |
| Energia/calorias | `E-15`..`E-17`. | `C-18`: kcal só importada; `C-01`: peso não usado. | Sem erro de prescrição; se estimar kcal, rótulo de estimativa e nunca meta nutricional. |
| Calor | `E-18`..`E-20`: associação em coortes; mecanismo BSA:mass; fatores confundidores. | `C-20`: só self-report/previsão; sem massa/BSA. | Contexto suave é defensável; gate rígido por IMC não é. |
| Força/baixo impacto | `E-21`: prevenção por exercício é equívoca; cross-training reduz carga articular por biomecânica, mas evidência de prevenção/transferência é limitada. | `C-17`: sem sessão de baixo impacto; força fora de escopo. | Alternativa opcional e transparente; não prescrever musculação. |
| Baixo peso | `E-01`, `E-13`: menor IMC associado a fratura por estresse; risco LEA/RED-S. | `C-01`, `C-02`, `C-19`: sem flag/histórico/composição. | Não usar peso como métrica de sucesso; evitar gate clínico improvisado; documentar lacuna. |

---

## 6. Perfis de usuário (`INFERÊNCIA` + `OPINIÃO`) — hipóteses a validar

| ID | Perfil | Avaliação atual (hipótese) | Premissas | Risco principal |
|---|---|---|---|---|
| `P-01` | Iniciante sedentário com sobrepeso/obesidade que **não corre 20 min** (entra no Começo) | **Bem atendido dentro do conservadorismo.** Escada 12 semanas, 3×/semana, 1 min corre/2 min caminha, RPE 4/talk test, avança só com 2/3 de adesão, calor autorreportado vira caminhada. | `C-13`, `C-15`, `D-01`; `E-02`..`E-04` | Sem uso de peso/IMC, sem baixo impacto além de caminhar, dor focal não capturada; escada fixa pode não individualizar tolerância. |
| `P-02` | Iniciante com sobrepeso/obesidade que **consegue correr 20 min** (ou pós-Começo) | **Exposto a sobrecarga.** Vai para o plano padrão (`I-03`); sem histórico forte o volume é o teto da agenda (`I-02`): 4×60 → 160 min/semana entregues; 6×60 → 250 min/semana; sessões de 45 min rotuladas “Corrida mais longa”. | `C-08`..`C-12`, `C-15`, `I-02`..`I-04`; `E-02`..`E-05` | É o perfil mais crítico: a literatura associa IMC>30 + >3 km na 1ª semana a mais lesões; sessões de 45 min (~5–6 km) excedem em muito isso. |
| `P-03` | Recreativo intermediário com sobrepeso (ex.: 90–100 kg, IMC ≈30) | **Parcialmente.** ACWR, prontidão, máximo de 2 qualidades e +6% protegem quando há histórico objetivo completo. | `C-07`, `C-09`, `C-12`, `C-14`; `E-06` | Mesma progressão/longão/zonas de 60 kg; `ColdStartAllowance` libera 1 qualidade ≤30 min sem 8 dias de carga; sem métrica de impacto; manual-only → `NO_HISTORY`. |
| `P-04` | Atleta leve focado em performance (baixo peso) | **Parcialmente.** Pace/VDOT/zonas individualizados pelo desempenho; não há incentivo a perda de peso. | `C-01`, `C-06`, `C-19`; `E-01`, `E-13` | Sem contexto de baixo peso/fratura por estresse, composição ou histórico; pode receber 2 qualidades + longão com agenda alta. |
| `P-05` | Retorno de pausa / pós-prova | **Parcialmente.** `RecoveryWindow` por distância, prontidão e `ColdStartAllowance` por VDOT recente. | `C-08`, `C-14`, `C-16`; `E-06`, `E-13` | Sem histórico de lesão; não combina IMC alto + lesão prévia; ganho/perda de peso na pausa não altera nada; baixo peso não sinalizado. |
| `P-06` | Usuário em calor (especialmente maior massa) | **Parcialmente.** Autorrelato/previsão `HOT` → +3% pace ou +1 RPE; FC/RPE como guia; no Começo, `HOT` autorreportado vira caminhada; esteira é dica. | `C-20`, `D-01`; `E-18`..`E-20` | Sem contexto de tamanho corporal/BSA:mass; sem WBGT; evidência é observacional e confundida. |
| `P-07` | Usuário sem peso/altura preenchidos | **Não penalizado** (correto: `null` não vira zero). | `C-02`; `AGENTS.md` regra 7 | Qualquer regra nova precisa manter fallback sem bloquear. |

---

## 7. Recomendações propostas (`OPINIÃO` — não são fatos)

> O auditor deve julgar se as recomendações decorrem das premissas e se respeitam `AGENTS.md`, ADR 0087 e o escopo (sem prescrever emagrecimento, dieta ou musculação; sem IMC como gate).

| ID | Prioridade | Proposta | Premissas | Critério de aceite sugerido |
|---|---|---|---|---|
| `R-01` | P0 | Separar “teto da agenda” de “dose inicial”: quando não houver histórico forte, não devolver `availabilityCeilingMinutes` como prescrição inicial; introduzir teto inicial por experiência/atividade (parâmetro de produto a calibrar) ou rotear iniciante de baixa tolerância/IMC≥30 para o Começo; implementar a ponte pós-Começo 25→30→35→40→45. | `C-10`, `C-11`, `C-14`, `I-02`, `I-04`; `E-02`..`E-04`, `E-13` | Iniciante com 4–6 dias de 60 min não recebe 160–250 min na semana 1; golden/teste cobrindo o caso; +6% preservado nos gates. |
| `R-02` | P0 | Operacionalizar dor/tolerância: dor focal 0–10, alteração da passada, piora no dia seguinte; mapear `R-START-02`/§9.2: dor ≥3/10 ou alteração/piora → não aumentar, reduzir/rebaixar e repetir semana no Começo. | `C-16`, `D-04`, `I-07`; `E-01`, `E-06` | Testes de tabela para os gatilhos; nenhum diagnóstico; copy não culposa. |
| `R-03` | P1 | Criar `BodyMassContext` como contexto suave (não gate): IMC só quando peso+altura presentes; `null` quando ausente; usar para dose inicial/roteamento conservador em novato com IMC elevado, sugestão de baixo impacto e cautela de calor; nunca alterar pace/FC/zonas nem prescrever perda de peso. | `C-01`, `C-03`, `C-20`; `E-01`, `E-02`, `E-06`, `E-18`..`E-20` | Regras/evidências novas no catálogo; `SPORTS_SCIENCE §9.4` e ADR 0087 alinhados; testes 60 vs 100 kg preservando zonas; versão de fingerprint/hash se mudar decisão. |
| `R-04` | P1 | Alternativa opcional de baixo impacto (caminhada inclinada, esteira, bicicleta/água profunda) para parte do volume fácil/longo, com modalidade e contagem separada: não contar como `StrongRun`/volume forte sem regra própria. | `C-17`; `E-21`; biomecânica `E-08`..`E-10` | Sessão/atributo novo com regra explícita; usuário pode recusar; relatórios separam minutos de corrida × aeróbios. |
| `R-05` | P1 | Calor com contexto suave de tamanho corporal/BSA:mass (quando peso+altura existirem): reforçar caminhada/esteira/baixo impacto em `HOT`, manter FC/RPE como guia, sem bloquear por IMC. | `C-20`; `E-18`..`E-20` | Testes de calor com/sem contexto; nenhum gate rígido; evidência marcada LIMITED/MODERATE. |
| `R-06` | P1 | Baixo peso: não celebrar perda de peso, não prescrever déficit; considerar apenas copy educativa não diagnóstica e revisão de escopo antes de qualquer gate clínico. | `C-01`, `C-19`; `E-01`, `E-13`; `R-SAFE-02/03` | Nenhuma copy de emagrecimento; documentar lacuna em `SPORTS_SCIENCE`/ADR. |
| `R-07` | P2 | Histórico de peso/composição (`BodyMeasurement`, Health Connect `WeightRecord`/`BodyFatRecord` com consentimento, export/delete, média móvel) só se o peso for usado ao longo do tempo. | `C-04`, `C-19`; `DATA_MODEL.md:60,440-442` | Tabela/migração testada; privacidade atualizada; `null` não penaliza. |
| `R-08` | P2 | Se estimar gasto calórico, usar equação validada com peso e rótulo “estimativa”; nunca meta nutricional. | `C-18`; `E-15`..`E-17` | Cálculo testado; copy sem prescrição alimentar. |
| `R-09` | P0/P1 | Atualizar documentação: `SPORTS_SCIENCE §9.4`, ADR 0087 (M-11), `DATA_MODEL`, `TESTING`, `PROGRESS`/`ROADMAP`; decidir consciente o que é Fase A vs Fase B (ponte, R-PLAN-14, dor focal). | `D-01`..`D-05`, `C-14` | Docs e código sem contradição; ADR registra decisões e evidências. |

---

## 8. Limitações desta auditoria e itens não verificados aqui

1. **Não houve execução em aparelho, teste instrumentado, piloto com usuários reais nem análise de dados reais** (proibido por `AGENTS.md`); conclusões de perfil são inferências de código + literatura, não medições clínicas.
2. **Não foi executado `./gradlew check` completo** nesta etapa; só os testes de domínio listados em §0.4. O auditor pode rodar mais, sem alterar código.
3. **O cálculo de `I-02` (160/250 min) foi derivado por leitura**, não por teste permanente; a reprodução temporária está sugerida em §4.1. Se o auditor executar e o resultado divergir, prevalece o resultado executado.
4. **A revisão de literatura não é sistemática**: foi uma busca direcionada em 20/12/2026; podem existir estudos relevantes não citados, e alguns textos completos podem estar atrás de paywall. As limitações de cada estudo estão na tabela `E`.
5. **O usuário 0 (97 kg/174 cm) foi tratado apenas como dado documentado em `PRODUCT.md`/`SPORTS_SCIENCE.md`**, não como dado de saúde real de fixture privada.
6. **Não há dados de composição corporal** no app; conclusões sobre composição são sobre a ausência de modelagem, não sobre desempenho clínico.
7. **Não foi feita validação de UX/copy** para estigma/linguagem; recomendações de copy são propostas a revisar.

---

## 9. Checklist de reprodução para o auditor

### 9.1 Estado e leitura obrigatória

```bash
git rev-parse HEAD
git status --short
git log -1 --format='%h %ad %s' --date=iso
```

Ler: `AGENTS.md`, este documento, `docs/PROMPT_AUDITORIA_PESO_CORPORAL_2026-12-20.md`, `docs/PRODUCT.md`, `docs/SPORTS_SCIENCE.md` (§4.1, §7, §8, §9, §14), `docs/DATA_MODEL.md`, `docs/adr/0087-start-to-run-no-wearable.md`, `docs/ARCHITECTURE.md` (§6.7/§6.8 e linha 305).

### 9.2 Comandos de verificação dos fatos de código

```bash
# C-01: domínio puro sem massa/altura/IMC
grep -rnE '\b(weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass)\b' \
  core/domain/src/main --include=*.kt
# esperado: nenhuma saída

# C-02: peso/altura só em onboarding/profile
grep -rnE '\b(weightKg|heightCm)\b' app/src/main --include=*.kt
# esperado: 16 linhas (OnboardingForm/OnboardingScreen/ProfileScreen)

# C-03: fingerprints sem peso/altura
grep -n "weight\|height\|PlanningProfileSnapshot\|daily" \
  core/domain/src/main/kotlin/com/meucoach/core/domain/replan/PlanningFingerprint.kt \
  core/data/src/main/kotlin/com/meucoach/core/data/prescription/PlanningSnapshotJson.kt \
  core/domain/src/main/kotlin/com/meucoach/core/domain/prescription/DailyPrescriptionHash.kt

# C-04/C-19: sem histórico de peso/composição e sem Health Connect de peso
grep -rnE "BodyMeasurement|WeightRecord|BodyFat" core app --include=*.kt
# esperado: nenhuma saída

# C-13/C-14: Start manual não é volume forte; ponte e R-PLAN-14
grep -n "isStrong\|MANUAL" core/model/src/main/kotlin/com/meucoach/core/model/SessionExecution.kt
grep -n "source != ActivitySource.MANUAL" app/src/main/kotlin/com/meucoach/app/application/VolumeReferenceProjection.kt
grep -rn "R-PLAN-14" core/domain/src/main app/src/main --include=*.kt
# esperado: só ExplanationCatalog.kt:150-152
grep -rniE "bridge|ponte|25.?→.?30|25.?->.?30" core/domain/src/main app/src/main --include=*.kt
# esperado: só StoryExportFailureStore.kt:12 (falso positivo de "bridges")

# C-16: dor grosseira; R-START-02 ausente
grep -rnE "painScale|talkTest|runningSec|painLocation|gaitAlteration" core app --include=*.kt
# esperado: nenhuma saída
grep -rn "R-START-02" core/domain/src/main app/src/main --include=*.kt
# esperado: nenhuma saída

# C-17: sem baixo impacto/cross-training
grep -rniE "bicicleta|baixo impacto|cross.?training|bike|el[ií]ptic|inclinada" \
  app/src/main core/*/src/main --include=*.kt --include=*.xml
# esperado: nenhuma saída

# C-18: calorias só importadas/exibidas
grep -rn "calories" core/domain/src/main app/src/main --include=*.kt | grep -v -i story

# C-20/I-06: sem IMC/BSA/composição
grep -rniE '\b(bmi|imc|bodyFat|bodyMass|leanMass)\b' app/src/main core/*/src/main --include=*.kt
# esperado: nenhuma saída
```

### 9.3 Verificações de cálculo e testes

```bash
./gradlew :core:domain:test \
  --tests "com.meucoach.core.domain.prescription.WeeklyPlanGeneratorTest" \
  --tests "com.meucoach.core.domain.prescription.VolumeProgressionTest" \
  --tests "com.meucoach.core.domain.prescription.StartToRunPrescriptionTest" \
  --tests "com.meucoach.core.domain.prescription.LongRunSizingTest" \
  --console=plain
```

Ler em `WeeklyPlanGeneratorTest.kt`: teste `builds a conservative beginner week` (`:63-100`) e `caps the volume at the availability ceiling` (`:2066+`). Conferir `I-02` pelo cálculo de §4.1 e, se possível, teste temporário (não commitado).

### 9.4 Verificação da literatura

Para cada `E-*` que sustentar conclusão central (`E-01`, `E-02`, `E-03`, `E-06`, `E-08`, `E-09`, `E-10`, `E-11`, `E-12`, `E-18`, `E-19`, `E-20`, `E-21`), conferir DOI/PMID e, se possível, abstract; registrar se o achado foi mal resumido, se a direção está correta ou se há conflito. Não aceitar citações sem verificação.

### 9.5 Checklist de saída do auditor

- [ ] Todos os IDs `V-01`, `C-01`..`C-20`, `D-01`..`D-05`, `I-01`..`I-08`, `E-01`..`E-21`, `P-01`..`P-07`, `R-01`..`R-09` com veredito.
- [ ] Evidência de arquivo/linha/comando para cada veredito.
- [ ] Erros/ambiguidades/exageros/omissões encontrados.
- [ ] Referências verificadas e limitações registradas.
- [ ] Nenhum dado real de saúde exposto.
- [ ] Relatório em `docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md` ou no chat.
