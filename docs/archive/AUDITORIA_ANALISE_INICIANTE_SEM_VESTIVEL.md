# AUDITORIA — Análise do iniciante sem vestível

- **Documento auditado:** `docs/ANALISE_INICIANTE_SEM_VESTIVEL.md` v1.0 (13/12/2026)
- **Commit analisado pela análise:** `788d6344` (`feat(plano): UI e cancelamento da antecipação para hoje (ADR 0086 F3)`)
- **HEAD no momento desta auditoria:** `3b078636` (`fix(dev): excluir modelos locais do backup…`) — 1 commit à frente; toca só `README.md`/`install.sh`/`docs/PROGRESS.md`, nenhum símbolo de F-01..F-12.
- **Árvore de trabalho (verificado):** `git status` → `M docs/PROGRESS.md`, `?? docs/ANALISE_INICIANTE_SEM_VESTIVEL.md`, `?? docs/PROMPT_AUDITORIA_INICIANTE_SEM_VESTIVEL.md`. **`README.md`/`install.sh` estão limpos** (as modificações citadas em DOC-02 foram commitadas em `3b078636`). Nada do não-commitado foi atribuído à análise.
- **Método:** cada afirmação F/E foi reconferida contra `git show 788d6344:<arquivo>` (símbolo + linha), ADRs 0024/0026/0039/0045/0067/0085, `SPORTS_SCIENCE.md`, `PRODUCT.md`, `ARCHITECTURE.md`; evidências externas conferidas em PubMed/editoras; FGS conferido via **Context7** (`/websites/developer_android`, service-types). Nenhum código alterado; nenhum dado real usado; nenhum build executado.

---

## Veredito executivo: **APROVADO COM MUDANÇAS**

O diagnóstico central está **correto e bem evidenciado**: o plano assume corrida contínua (F-01..F-03), `MANUAL` não vira volume forte (F-04), progressão/qualidade exigem carga objetiva (F-05), `GUIDED` é contrato recusado (F-06) e o onboarding não distingue quem nunca correu (F-08). A direção da recomendação — fase Começo, tempo+conversa, manual primeiro, GPS depois — é defensável.

Mas **três blockers invalidam partes do desenho como escrito** e precisam ser resolvidos antes do ADR 0087:

1. **B-1:** implementar `GUIDED` em `CompleteSession` **não** alimenta volume/progressão — a projeção de produção (`VolumeReferenceProjection`) só lê atividades importadas, e `StrongRun.source` nem tem valor para sessão guiada. O §8.4/§8.5 pressupõe um caminho que não foi desenhado.
2. **B-2:** a escada §8.2 é **não-monotônica** (regride nas semanas 6 e 9), **excede o próprio teto** (semana 12 = 40 min > 35 min de `R-START-01`) e **contradiz o exemplo** §8.1. Não pode virar regra sem recomputação.
3. **B-3:** o split `MODERATE` (princípio) × `LIMITED` (escada) é, como formulado, **racionalização**: a regra `MODERATE` invocada (`R-PLAN-01 v2`) exige carga objetiva conhecida; o aumento de carga do iniciante seria gerado pela parte `LIMITED`, o que `SPORTS_SCIENCE.md:66` proíbe. O caminho honesto é emendar a política com exceção explícita para iniciantes — que é exatamente a alternativa que a análise apresenta como plano B.

Abaixo, tudo que está errado, impreciso ou ausente — e o que está certo, com evidência.

---

## 1. Tabela de claims (F-01..F-12, DOC-01/02)

Veredito: ✅ confirmado · 🟡 confirmado com ressalva · ❌ refutado/parcialmente errado.

| ID | Veredito | Evidência (commit `788d6344`) | Correção / ressalva |
|---|---|---|---|
| F-01 | ✅ | `SessionLibrary.kt:103-122` `easyTemplates` (easy+stridesBase, intro condicional); `easy()` "Rodagem" :264, `stridesBase()` :279, `introFartlek()` :291 (6×30s WORK/**RECOVERY** — trote leve, não caminhada); `SPORTS_SCIENCE.md:383` strides semana 1 + intro após 4 sem. `Sport.WALKING` só em `ActivitySummary.kt:9` (importado). | Linhas conferem (±2). Ressalva menor: `WORK`+`RECOVERY` poderia *codificar* alternância, mas `WorkoutStructure.kt:203` descreve RECOVERY como "Corra … em ritmo leve" (trote), e `BlockKind` (`WorkoutStructure.kt:4-9`) **não tem WALK** — ver M-4. |
| F-02 | ✅ | `SessionDayRules.kt:12` `MIN_EASY_MINUTES=20`; filtro em `WeeklyPlanGenerator.kt:~285-287`; copy :1088-1090. | Linhas conferem. |
| F-03 | ✅ | `longRunFloorMinutes` :2332 (45/60); candidato `MIN_LONG_MINUTES`=30 :322; títulos :1716-1743. | Omitido: em deload/taper o piso cai para 30 (`SPORTS_SCIENCE.md:392`) — continua contínuo, não muda o achado. |
| F-04 | 🟡 | Aviso `CompleteSession.kt:178`; filtro `VolumeReferenceProjection.kt:41-42`; invariante `VolumeReference.kt:23`; `SessionExecution.kt:20` `isStrong`; `VolumeProgression.kt:197-203`. | **Impreciso sobre "carga"**: `MANUAL` **alimenta sRPE** (`ADR 0039` D2: execuções com RPE viram `LoadExecution`/SRPE; `SPORTS_SCIENCE.md:191`). Correto: não entra em volume forte, carga **objetiva** nem zonas. A frase do app ("não entra em volume, carga ou zonas") está tecnicamente errada para carga subjetiva — a análise reproduz o aviso sem notar a contradição. Ver M-2. |
| F-05 | 🟡 | `WeeklyPlanGenerator.kt:344-346`; `VolumeProgression.kt:121-123`; `TrainingLoadEngine.kt:186-192,259-275`; `QualityGate.kt:79`; `SPORTS_SCIENCE.md:191,339,694`. | **Mecanismo impreciso** (ver M-1): `objectiveDataState` **pode** ser `KNOWN` com dias subjetivos se houver ≥8 dias objetivos (`TrainingLoadEngine.kt:189-192`); quem bloqueia é `acwrReliable` (exige `subjectiveDaysInWindow==0`, :233-238) via `permitsProgression`. E "manutenção eterna" está errado para quem não tem histórico forte: `VolumeProgression.decide` sem referência devolve o **teto de disponibilidade** (`NO_HISTORY`), semana após semana. |
| F-06 | ✅ | `CompleteSession.kt:104-108` rejeita GUIDED; `SessionExecution.kt:44-58` campos; `SessionExecutionEntity.kt:28-30`; repo só tem `recordActivity/ManualExecution` (`SessionExecutionRepository.kt:69,142`); `recordGuidedExecution` ausente em código (só docs de plano). Cronômetro: `TodayScreen.kt` `WorkoutSessionDialog` (~:2853-2958), `RpeChips` :2823-2850. | Confirmado. Lacuna da análise: existe desenho anterior não citado — `docs/archive/PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md` + ROADMAP etapa G (:541) com tabela `guided_sessions` proposta; ADR 0027 **não existe como arquivo** (só índice em `DECISIONS.md`). Verificar esse plano antes de redesenhar. |
| F-07 | ✅ | `SPORTS_SCIENCE.md:87` Tier C "2 semanas de base + teste de 30 min guiado"; protocolo :89 (10+30+10); `PRODUCT.md:69` "não há player guiado". Nenhum gate de estágio na UI de calibração (grep em `app/src/main` : nenhum bloqueio por experiência/tempo). | Citação `AUDITORIA_GERAL_2026-11.md:720` está deslocada 1-2 linhas (fato :719, sugestão :721). Substância ok; o TT é opt-in/manual, não um convite automático — a análise diz isso ("teste é opcional") corretamente. |
| F-08 | ✅ | `AthleteProfile.kt:14-18,106`; `OnboardingForm.kt:50`; seletor `OnboardingScreen.kt:411-413`; promessa em `GUIA_IMPLEMENTACAO_BOAS_VINDAS.md:604-607`. `trainingStage/startToRun` ausentes (grep vazio). | Confirmado integralmente. |
| F-09 | 🟡 | `RpeChips` só números 1-10, **38 dp** (`TodayScreen.kt:2823+`) — abaixo do alvo de 48 dp do próprio design system (reforça o achado, a análise não notou); `GLOSSARY.md:193`; `EASY_RPE=4` `PrescriptionTargets.kt:87`; sRPE Foster `SPORTS_SCIENCE.md:183,191`. | A afirmação "4 = somewhat hard na CR10" é aproximada: CR10 âncora 3=moderado, 5=duro; "somewhat hard" é vocabulário Borg 6-20. O desalinhamento existe, a âncora citada não é exata. Itens de acessibilidade 38 dp deveriam entrar em F-09. |
| F-10 | ✅ | `SPORTS_SCIENCE.md:66` (política), `:694` `R-LOAD-04 LIMITED`, `ADR 0039` D5 (:44-48 na análise; §3.4/§2.3 no ADR), `:701` `R-PLAN-01 v2 MODERATE`. Nenhuma exceção para iniciantes encontrada. | Confirmado — e é a decisão correta colocá-lo como tensão explícita. Ver B-3 para o veredito sobre a solução proposta. |
| F-11 | ✅ | `HealthConnectDailySource.kt:62-65` (sono/RHR/HRV/SpO2); `ARCHITECTURE.md:119`; `PRODUCT.md:74`. `ExerciseSessionRecord/READ_EXERCISE` ausentes (grep vazio). | Confirmado. |
| F-12 | 🟡 | `TodayScreen.kt:1268` "carga estimada pelo esforço…"; tutorial real em `res/values/strings.xml:96` (`tutorial_scene_3_body`). | Fonte citada (`PROGRESS.md:1849`) é **log de sessão**, não a copy vigente — a copy existe, mas a evidência certa é `strings.xml:96`. Achado de UX é julgamento ("pode parecer quebrado"), corretamente marcado como confiança média; não foi testado em aparelho. |
| DOC-01 | ✅ | `README.md:12,85` "Room v17"; `MeuCoachDatabase.kt:95` `VERSION=28`; `ARCHITECTURE.md:297-298` diz 28 e v27 na linha seguinte. | Confirmado; é drift documental real, sem impacto de código. |
| DOC-02 | 🟡 | Na auditoria: `README.md`/`install.sh` **limpos**; foram commitados em `3b078636`. | Era verdade no momento da análise; está **vencido** agora. A análise deve ser atualizada ou datada: o commit analisado continua `788d6344`, mas a árvore mudou. |

**Caminhos alternativos procurados (§2.3 da análise) — resultado:** nenhum gerador walk-run escondido; nenhum consumidor de volume contando `MANUAL` (com a ressalva latente de M-2); nenhum `recordGuidedExecution`; nenhum estágio no perfil. A análise **não** procurou dois caminhos que importam: (a) `WorkoutRecommender`/`DailyPrescriptionEngine.noPlan` (ver §3, O-1) e (b) `VolumeReferenceBuilder.fromPlans` fallback (ver B-1). Também não procurou o plano prévio de sessão guiada (F-06 acima).

---

## 2. Tabela de evidência externa (E-01..E-13)

| ID | Veredito | Conferência | Correção |
|---|---|---|---|
| E-01 ACSM | 🟡 | Wording "5–10 min a cada 1–2 semanas nas primeiras 4–6 semanas" e "start low and go slow" confirmados em fontes secundárias que citam ACSM; livro (2018) não acessado integralmente. | Marcar como **parcialmente verificado**. A extrapolação para escada de corrida é declarada na análise — ok. |
| E-02 ACE IFT | 🟡 | Zona 1 RPE 3–4 abaixo de VT1 e critério "não faz 30 min contínuos → fase 1" confirmados nas páginas ACE. O "≤10%/semana" específico não foi localizado na fonte ACE consultada. | Remover/atribuir o 10% a outra fonte ou marcar não verificado. |
| E-03 Relph 2023 | ✅ | 19% lesão, 27,3% conclusão, OR 7,56 (PubMed 37681822 / PMC10487403). "64,5% desistência" é coerente com 71/110 não-concluintes. | Limites declarados corretamente (modificado, não NHS puro; 82% mulheres; experiência prévia). Não sustenta "C25K é seguro para todos" — análise não afirma isso. |
| E-04 Ooms 2013 | ✅ | 69% ainda correndo aos 6 meses (PMC3735486); programa de 6 semanas visando 3 km contínuos. | Observação importante contra a própria proposta: um programa publicado de **6 semanas** existe e é viável — a análise deve justificar por que 12 semanas (ver B-2), não apenas citar E-04 a favor. |
| E-05 Buist 2008 | ✅ | RCT GRONORUN: 20,8% vs 20,3%, p=0,90 (PubMed 17940147). | Uso correto e honesto ("10% não é mágico"). Corta nos dois sentidos: também **não** prova que a escada proposta previne lesão. Nenhuma copy pode prometer prevenção. |
| E-06 Nielsen 2014 | ✅ | HR 1,59 (IC 0,96–2,66; p=0,07) para lesões **relacionadas à distância** com progressão >30%/2sem (JOSPT 44(10)). | Uso correto no essencial. Overreach menor: `R-PLAN-03` emenda (+5 min/sem por 4 sem) cita E-06, que trata de **% de distância**, não de minutos absolutos na transição 30→45. |
| E-07 NLstart2run | 🟡 | PMID 26452583 existe; resumo: maior intensidade → mais lesão; frequência NS. A trecho "menor volume → mais lesão (provável confundimento)" **não foi verificado** no abstract acessível. | Marcar a segunda metade como não verificada ou remover. |
| E-08 Bok 2022 | ✅ | PMID 35507232: TT válido para VT, grosseiro; limites declarados. | Ok. Nota: talk test pressupõe falar frases completas em voz alta — um iniciante sozinho raramente testa de verdade. Ver M-5/§8. |
| E-09 Haddad 2017 | ✅ | Revisão (PMC5673663): validade/confiabilidade do sRPE em vários esportes, base atleta. | Uso correto; não autoriza progressão — análise respeita. |
| E-10 Nguyen 2026 | ✅ | DOI confere (J Strength Cond Res 40(2):e125–e130, 2026; n=55 recreacionais; ICC 0,93–0,97). | Limites declarados. Ressalva não notada: velocidades ~20% menores na esteira no mesmo RPE — RPE autosselecionado não transfere perfeitamente entre contextos; irrelevante para iniciante ao ar livre, mas enfraquece "RPE basta" como precisão. |
| E-11 GPS celular | 🟡 | DOI 10.1080/02640414.2014.994659 existe (J Sports Sci 2015, PMID 25555093, n=40, ≤1 Hz). "Erro 1–4%" não foi reconferido número a número. | Números específicos: não verificado. Conclusão "GPS depois" não depende deles. |
| E-12 Sono autorreportado | 🟡 | Citações existem (dois PMC conferíveis pelo ID), números (~0,8–0,9 h; r 0,14–0,45) não reconferidos. | Não-verificado; não é load-bearing (o app já trata check-in como subjetivo). |
| E-13 WHO ≥150 min | ✅ | Diretriz populacional conhecida; uso correto ("meta de longo prazo"). | Ok. |

**Síntese de ciência:** a extrapolação ACSM/C25K/Start2Run para **um** iniciante adulto é razoável como desenho conservador, *desde que* apresentada como convenção (a análise faz isso em §5.2). Talk test + RPE é suficiente para **intensidade fácil** (E-08/E-10), não como instrumento de precisão — a análise não promete mais que isso. sRPE continua no lugar certo (conserva, não libera). "5K em 16–20 semanas" é apresentado como estimativa de produto (§5.2) — honesto; mas não há conta que sustente 16 vs 12 vs 24, e o piloto (§10.1) permite meta de 5K ≥16 semanas sem reconciliar com a tabela macro de 12 semanas do motor atual. Tratar como hipótese do piloto, não como estimativa publicada.

---

## 3. Achados da auditoria (o que a análise errou ou não viu)

Severidade: **BLOCKER** = invalida decisão/recomendação como escrita · **MAJOR** = exige correção de desenho · **MINOR** = precisão · **NIT** = cosmético.

| ID | Sev. | Problema | Evidência | Correção sugerida |
|---|---|---|---|---|
| B-1 | BLOCKER | **`GUIDED` não entra em volume no caminho de produção.** `VolumeReferenceProjection.build` monta `StrongRun`s só de `ActivitySummary` importada (RUNNING/TREADMILL, ≠MANUAL). Execução guiada não tem atividade → `strongMinutes=0` → sem base, sem mesociclo, sem rampa de longão. O fallback `VolumeReferenceBuilder.fromPlans` (conta duração planejada de sessões `isStrong`) só roda quando `volumeReferences==null` (`WeeklyPlanGenerator.kt:359`, `PlanReplanner.kt:867`) — produção passa a projeção (`TodayViewModel.kt:278`, `ReplanContextBuilder.kt:85`…). Além disso `StrongRun.source: ActivitySource` não tem valor GUIDED (fingir FIT seria desonesto) e `strongMinutes` usa duração total da atividade — para caminhada-corrida, somar elapsed infla a dose correndo 2–3×. | `VolumeReferenceProjection.kt:40-54`; `VolumeReference.kt:18-23,81-86,100-112` | O ADR 0087 precisa desenhar a projeção GUIDED: nova fonte em `StrongRun` (ou tipo de evidência), minutos = `runningSec` (não elapsed), e tratamento em dedup/mesociclo/graduação (`LevelGraduationEngine` consome `strongRuns`). Sem isso, R-04+R-05 não entregam progressão. |
| B-2 | BLOCKER | **Escada §8.2 não-monotônica e fora dos próprios limites.** Totais: 28,31,30,30,34,**31,30**,34,**25**,30,35,**40**. Correndo: 6,9,10,12,16,**15**,16,20,**15**,20,25,30. Semanas 6 e 9 regridem; semana 12 (40 min) viola `R-START-01` (15–35); §8.1 ex. "semana 3 = 28 min 6×(1+2)" contradiz a tabela (semana 3 = 30 min, 5×(2+2)); semana 0 opcional torna o total 13 semanas, não 12. Saltos de `runningSec`: +50% (sem1→2) — muito acima dos tetos que a própria análise cita (E-01, E-06). | §8.1, §8.2, §8.3 da análise | Recomputar a escada com monotonicidade (total e correndo), teto coerente (definir se 35 min inclui aquecimento/desaquecimento), semana 0 dentro ou fora das 12, e justificar cada salto contra E-01/E-06. Validar com profissional antes de virar regra (a análise já pede isso §8.2 — manter como gate bloqueante). |
| B-3 | BLOCKER | **Split MODERATE/LIMITED é racionalização como formulado.** `R-PLAN-01 v2` (MODERATE) exige "carga objetiva conhecida + ACWR confiável 0,8–1,3" (`SPORTS_SCIENCE.md:701`). Invocá-la como "princípio" para uma regra que dispensa exatamente essas condições não transfere a força. O aumento é gerado pela escada `LIMITED` → viola `SPORTS_SCIENCE.md:66`. | `SPORTS_SCIENCE.md:66,701`; ADR 0039 D5 | Duas saídas honestas: (a) classificar `R-START-01`/`R-PLAN-14` como `LIMITED` e **emendar §3** com exceção explícita e escopada ("iniciantes em fase Começo podem aumentar *duração easy* até teto, nunca qualidade"); ou (b) evidência nova nível B para progressão por tempo sem carga objetiva. Não manter o split retórico. Isso muda D-08 e o esqueleto do ADR (Ap. D §4). |
| M-1 | MAJOR | F-05 mecanismo/falsificador errados (ver tabela §1). | `TrainingLoadEngine.kt:186-192,233-238,269-275` | Corrigir texto: puro-sRPE → `objectiveDataState=INSUFFICIENT`; misto → `KNOWN` possível, mas `acwrReliable=false` bloqueia. E trocar "manutenção eterna" por "sem base demonstrada, toda semana volta ao teto da disponibilidade (ou mantém base forte se ela existir via importação)". |
| M-2 | MAJOR | F-04 omite sRPE e um consumidor latente: `WeeklyReviewAssembler.kt:47-63` soma volume de `ActivitySummary` RUNNING/TREADMILL **sem filtrar MANUAL** (hoje inofensivo: nenhum produtor de atividade MANUAL existe). | `WeeklyReviewAssembler.kt`; ADR 0039 §3.2 | Corrigir F-04 ("não entra em volume forte nem carga objetiva; entra em sRPE") e adicionar filtro defensivo ao assembler se/quando existir produtor manual. |
| M-3 | MAJOR | **Guards não especificados:** `PlanUpgrade`/`UpgradeWeekOnOpening` auto-aplica revisão na abertura (`ARCHITECTURE.md` §6.4); sem guarda por estágio, pode sobrescrever semanas futuras do Começo. Design não menciona: bump `engineVersion` (hoje `weekly-plan-v14`), inclusão de `trainingStage`/`startToRunWeek` no `planning-v1` fingerprint/canonical (ADR 0031), nem onde mora o guard. | `ARCHITECTURE.md:195,215,292-294` | Adicionar ao ADR: guard por `trainingStage` nas três superfícies (Upgrade/Replan/CycleOverview), bump de motor, fingerprint. Regressão user-0 dedicada. |
| M-4 | MAJOR | **Walk não cabe no `WorkoutStructure` atual:** `BlockKind` sem WALK; `RECOVERY` é trote ("Corra… leve", `WorkoutStructure.kt:203`); `fittedTo` encolhe repetições/trabalho — encaixar escada em disponibilidade de 20 min é afirmado ("usa menos repetições") sem algoritmo. Esforço R-02/R-03 subestimado. | `WorkoutStructure.kt:4-9,60+ ,170-210`; `SessionLibrary.kt:291-315` | Desenhar `BlockKind.WALK` (ou semântica), texto de briefing, e função pura de fit escada→disponibilidade com testes. Reestimar esforço. |
| M-5 | MAJOR | **Força probatória do `GUIDED` superestimada.** Timer prova **elapsed + pausas**, não `runningSec`: usuário pode caminhar nos segmentos de corrida. `talkTest` capturado retrospectivamente ("conseguiu conversar?" ao concluir) é recall, não teste. Chamar de "evidência forte de tempo" (§8.4) e usá-la para liberar progressão (R-05) mistura tempo decorrido com dose correndo. | `SessionExecution.kt:71-73` (GUIDED só exige `activityId==null`); §8.4/§8.7 da análise | Rebaixar: GUIDED = evidência **média de sessão realizada** (elapsed/pausas), **baixa para runningSec**; progressão pós-Começo deve declarar isso na confiança/copy. Capturar talk test *durante* (prompt de áudio nos transitions) ou removê-lo do gate. |
| M-6 | MAJOR | **FGS: viável, mas incompleto.** Context7 confirma: tipo `health` (API 34+) exige `FOREGROUND_SERVICE_HEALTH` + **uma** de {`ACTIVITY_RECOGNITION`, `BODY_SENSORS` (≤API35), READ_HEART_RATE/SKIN_TEMP/OXYGEN (HC), `HIGH_SAMPLING_RATE_SENSORS`}. Logo `health`+`ACTIVITY_RECOGNITION` é válido. Faltam: caminho **API 31–33** (minSdk 31; tipo `health` não existe antes da 34 — declarar/atribuir condicional), permissão negada ⇒ FGS não inicia (fallback "tela ligada" não resolve tela apagada), `VIBRATE` não declarada no manifest atual, voz pt-BR do TTS não garantida, OEM killers Samsung/Xiaomi (só "desativar otimização" §10.3). App já usa FGS `dataSync` (story/modelo) — não reutilizar tipo (timeout 6h/24h no Android 15+ para `dataSync`, irrelevante a 35 min mas o tipo está semanticamente errado). | Manifest atual :11-12,140; `StoryExportWorker.kt:102`; Context7/developer.android.com service-types | ADR deve fixar: `health`+`ACTIVITY_RECOGNITION` com racional, branch API<34, fallback beeps+vibração, teste em aparelho Android 12/13 e 14+ antes do piloto guiado. `specialUse` só para build pessoal, com justificativa Play se distribuir. |
| M-7 | MAJOR | **Schema v29 não é mínimo como alegado:** `painScale` 0–10 duplica `DailyCheckIn.soreness` 1–5 (`DailyCheckIn.kt:20-31`) com escala conflitante para a mesma regra de dor; `talkTest` duplica o critério RPE≤6 de R-05; `startToRunWeek` em `weekly_plans` (PK `weekStart`, versões via revisions) não-define resolução quando há replan/preview de domingo; `trainingStage` duplica `Experience` sem interlock com `LevelGraduationEngine` (que exige Tier A/B — §8.1.7 "usuário aceita" precisa de dono/efeito). | `DailyCheckIn.kt`; `LevelGraduationEngine.kt:14-40`; ADR 0031 | Minimizar: reusar soreness do check-in (ou justificar campo novo com mapeamento), um critério só (talk test **ou** RPE), `startToRunWeek` derivado de contagem de semanas concluídas em vez de coluna, e regra de transição de estágio explícita. |
| M-8 | MAJOR | **Prova/macro durante o Começo não resolvido:** `RaceEvent` dispara `MacroPlanResolver`/taper/recuperação no gerador; `R-RACE-05` ("meta de conclusão, sem taper agressivo") não diz onde o guard mora. Piloto permite 5K ≥16 sem, mas a tabela macro 5K é de 12 sem a partir de 9+ sem (`SPORTS_SCIENCE.md:355-363`). | §8.3/§10.1 da análise; `SPORTS_SCIENCE.md:355-363` | Definir no ADR: criar prova durante Começo ou é bloqueado, ou é só data-alvo sem macro; transição Começo→macro ao graduar. |
| M-9 | MAJOR | **Ordem do roadmap atrasa o aprendizado:** §9 põe piloto (F6) **depois** de GUIDED (F4) e progressão (F5), contradizendo D-01 ("B primeiro") e §10 ("manual (ou guiado, se F4 pronto)"). O piloto de 4 semanas não testa progressão/GUIDED mesmo assim — logo testá-los **antes** do piloto não compra informação sobre o risco principal (aceitação da fase). | §9, §10.1, D-01 da análise | Reordenar: F0–F3 → piloto 4 sem → F4/F5 informados pelo piloto. |
| M-10 | MINOR | F-09 âncora CR10 imprecisa; chips de 38 dp < 48 dp não notados. | `TodayScreen.kt` RpeChips 38.dp | Corrigir âncora; adicionar alvo 48 dp a R-03. |
| M-11 | MINOR | §8.8 "app não usa IMC para liberar/bloquear" contradiz `SPORTS_SCIENCE.md:578` ("com IMC elevado, progressão conservadora…"). Código hoje não usa IMC (grep) — divergência doc×código pré-existente que a análise resolve em silêncio a favor do código. | `SPORTS_SCIENCE.md:575-580` | Registrar a divergência e decidir no ADR (manter §9.4 só como copy, sem gate por IMC — recomendação desta auditoria). |
| M-12 | MINOR | DOC-02 vencido; arredondamentos de linha em F-02/F-03/F-07 (§1). | `git status`; `3b078636` | Atualizar cabeçalho/DOC-02 na reconciliação. |
| N-1 | NIT | `R-007` aparece em buscas como falso positivo de "FR-007" — contagens F/E/R/D/Q da análise estão consistentes (12/13/14/10/10). | — | Sem ação. |

---

## 4. Lacunas e riscos não cobertos pela análise

| ID | Lacuna |
|---|---|
| O-1 | **Caminho `NO_PLAN`:** `DailyPrescriptionEngine.noPlan` (:417-461) cai em `WorkoutRecommender` — fácil **contínuo** por disponibilidade (default 30 min). Se o Começo não gerar plano num dia, o iniciante recebe corrida contínua. A análise não audita esse caminho; o desenho precisa gateá-lo por estágio. Idem `REDUCE`/`DOWNGRADE`+calor do `DailyPrescriptionEngine` sobre sessões Começo (prescrito ≠ planejado afeta "repete semana se <2/3" e `runningSec` alvo). |
| O-2 | **Plano prévio de GUIDED ignorado:** `PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md` já propõe `guided_sessions`, FGS, TTS e gates A3/A4/A7 pendentes (ROADMAP G). A proposta §8.5/8.6 ("sem tabela nova") conflita com esse plano sem discutir a divergência. Decidir explicitamente qual desenho vale. |
| O-3 | **Projeção GUIDED / `StrongRun.source`** (B-1) e semântica `runningSec` vs elapsed no volume, mesociclo, `LongRunReferenceResolver`, graduação. |
| O-4 | **Engine/fingerprint:** bump `weekly-plan-v15` (e `daily-prescription-v12` se briefing/alvos mudarem), `planning-v1` canonical com `trainingStage`, `PlanUpgrade` idempotência para planos Começo. |
| O-5 | **Distribuição ao irmão:** APK debug + `install.sh` pressupõem cabo/`adb` ou keystore compartilhado; a análise §10.3 subestima ("se mudar, dados podem ser perdidos" — na real, assinatura diferente **impede** atualizar mantendo dados; uninstall apaga). Sem canal de update, o piloto morre na primeira correção. Definir canal (mesmo debug keystore versionado fora do repo? APK assinado com chave do projeto?) antes de F6. |
| O-6 | **Acessibilidade da sessão guiada:** cues só de áudio excluem surdos/baixa audição; vibração precisa de padrão distinguível corrida/caminha; TalkBack durante corrida é impraticável — desenho precisa de alternativa (tela always-on com texto grande, padrão vibratório) e testes. `AGENTS.md` §6 exige AA/48dp/TalkBack. |
| O-7 | **Reset/época durante sessão guiada:** estado em DataStore deve ser invalidado pelo `DataEpochStore`/reset; `session_executions` em voo no reset não pode ressuscitar. Não mencionado. |
| O-8 | **Triagem:** "uma tela curta" (§8.8) sem instrumento nomeado (PAR-Q+?), sem conduta para resposta positiva além de "encaminhar", e sem registro persistido da resposta (auditoria). Dor no peito/tontura já são sinais de parada (§9.1) mas triagem pré-participação é afirmação de produto nova — precisa de texto aprovado, não só de tela. |
| O-9 | **Calor:** copy "início do dia, sombra" ok, mas Natal/RN + iniciante + sem FC: falta regra de adiamento por calor extremo (check-in `HOT` hoje só ajusta pace +3% — aqui deveria poder **trocar corrida por caminhada**; não desenhado). |
| O-10 | **Coach/IA:** com consentimento v4 o Coach lê execuções; `GUIDED`/`runningSec`/`painScale` entrando em `CoachFactPack` precisa de checagem de vocabulário (`ForbiddenVocabulary`) e de não vazar número não-factual. §9.1 não lista. Menor, mas real. |
| O-11 | **Métrica do piloto:** "≥8/12, sem lesão, entende, quer continuar" ok para n=1, mas sem definição de "lesão que interrompa" nem plano se ele abandonar na semana 2 (critério de parada do piloto). Adicionar regra de abortar/encaminhar. |
| O-12 | **Alternativa mais barata não avaliada (Q-10):** fatia mínima de piloto = template walk-run na `SessionLibrary` + exceção de mínimo 15 min para iniciantes + escada derivada de contagem de `MANUAL` concluídos (app layer, **sem schema novo, sem gerador novo, sem estágio persistido**) + copy. A análise rejeita "só baixar mínimo" (Alt A) por não resolver volume — mas para um piloto de 4 semanas cujo objetivo é aprender, volume forte é irrelevante; adesão à escada é o sinal. O desenho completo (F0–F5) pode ser a segunda fatia, não a primeira. |

---

## 5. Resposta direta às perguntas da análise (Q-01..Q-10)

- **Q-01** (há caminho de progressão sem carga objetiva?): Não para volume planejado (M-1). Existe o caminho `NO_HISTORY` → teto de disponibilidade — que é o oposto de progressão a partir de base.
- **Q-02** (`MANUAL` é adesão pura?): Não exatamente — alimenta **sRPE** (M-2), mas não volume/zona/carga objetiva. A frase do app está errada; corrigir copy **e** F-04.
- **Q-03** (`GUIDED` cabe em `session_executions`?): Na tabela, sim (já tem início/fim/pausas/duração/RPE). No **sistema**, não: falta projeção de volume, fonte em `StrongRun`, estado recuperável de sessão em andamento (DataStore novo) e decisão vs. plano `guided_sessions` prévio (O-2). "Cabe no schema" ≠ "cabe no produto".
- **Q-04** (progressão por tempo defensável?): Como **convenção conservadora** para duração easy em iniciantes, sim (ACSM/E-01 como princípio geral). Como regra `MODERATE` que "libera aumento", não sem emendar §3 (B-3).
- **Q-05** (split honesto?): Não, como formulado (B-3). Virar exceção explícita.
- **Q-06** (escada?): Arbitrária e com erros aritméticos (B-2). Recomputar; 12 semanas é escolha de produto legítima, os degraus atuais não.
- **Q-07** (15 min seguro/compatível?): 15 min de caminhada-corrida é dose inicial defensável; compatibilidade com `R-PER-02`/`R-PLAN-03` exige provar que nada mais (strides, longão, intro) vaza para a fase — hoje vazaria via `easyTemplates` se o gerador padrão for usado. Com gerador separado + guards (M-3/O-1), ok.
- **Q-08** (FGS health viável?): Sim em API 34+ com `ACTIVITY_RECOGNITION` (Context7). Em API 31–33 e com permissão negada, o desenho atual não se sustenta sem fallback adicional (M-6). Validar em aparelho antes de prometer.
- **Q-09** ("sem relógio" vira segunda classe?): Risco real de UX (F-12), mas a mitigação correta é a que a análise propõe (celebrar tempo/consistência). Não é argumento contra a fase; é requisito de copy.
- **Q-10** (alternativa 80% mais barata?): Sim — O-12. Para o piloto, template + mínimo 15 + escada por adesão manual, sem schema/gerador novo.

---

## 6. Recomendação de próximo passo

**Implementar primeiro (nesta ordem):**
1. **Reconciliar a análise** com esta auditoria (F-04/F-05 texto, escada recomputada, DOC-02 atualizado, `strings.xml:96` como fonte de F-12) — docs-only, sem código.
2. **ADR 0087 com as decisões corrigidas:** exceção explícita na política §3 (não split), desenho da projeção GUIDED (B-1), guards Upgrade/Replan/NO_PLAN/fingerprint/bump (M-3, O-1, O-4), prova durante Começo (M-8), canal de distribuição do piloto (O-5). Sem ADR aprovado, nenhum código — como a própria análise pede.
3. **Fatia mínima de piloto (O-12):** template caminhada-corrida + mínimo 15 min para iniciantes + escada por adesão (manual) + copy "sem relógio" + gate de calibração. Schema só se o piloto mostrar necessidade.
4. **Piloto de 4 semanas** com critérios de parada definidos (O-11), triagem com texto aprovado (O-8) e regra de calor→caminhada (O-9).

**Não implementar agora:**
- Sessão guiada com FGS/TTS (M-5/M-6) antes de aparelho validado e de o piloto mostrar que o timer externo é o atrito nº 1.
- GPS nativo, BLE, `ExerciseSession` (concordo com a análise: depois do piloto).
- `painScale`/`talkTest` como campos novos sem reconciliar com soreness/RPE existentes (M-7).
- Nenhuma promessa de prevenção de lesão na copy (E-05) nem de prazo de 5K (16–20 sem é hipótese, não estimativa publicada).

---

## 7. Não verificado

- Texto integral do ACSM 2018 (E-01) — verificado via fontes secundárias concordantes.
- Números finos de E-11 (erro 1–4%) e E-12 (r/os autorrelato) — citações existem, valores não reconferidos.
- Trecho "menor volume → mais lesão" de E-07 — não localizado no abstract acessível.
- Comportamento do diálogo de sessão para usuário só-RPE (placeholders de pace/FC) — não tracejado até a formatação; registrar como hipótese a confirmar, não como achado.
- Qualquer comportamento em aparelho (FGS, áudio, tela apagada, bateria) — fora do escopo desta auditoria, como era no da análise.
- Estado da árvore no instante exato da análise original (DOC-02) — hoje resolvido por `3b078636`.

## 8. Limites desta auditoria

Auditoria documental e de código no commit indicado; sem build, sem testes executados, sem aparelho, sem dado real. As linhas citam `788d6344` salvo indicação contrária. Julgamentos de produto estão marcados como tais; onde a análise acertou, o veredito diz por quê (§1/§2), conforme o prompt — concordar sem evidência seria tão errado quanto discordar sem ela.
