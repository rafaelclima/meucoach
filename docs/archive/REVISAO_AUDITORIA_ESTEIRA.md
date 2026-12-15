# REVISÃO DA AUDITORIA DE ESTEIRA — parecer independente

**Revisor:** auditor independente (outro modelo) · **Data:** 11/12/2026 · **HEAD auditado:** `101517af50272dd25b55224805ae85cd78b760b7` · **Resposta em português.**
**Método:** reproduzi os comandos do Anexo A, reli cada arquivo:linha citado no ledger (C-01..C-40) tentando refutar, abri as fontes do Anexo B conferindo população/velocidade/contexto. Não alterei código, schema, `SPORTS_SCIENCE.md`, `DATA_MODEL.md` nem `AUDITORIA_ESTEIRA.md`. Não abri `fixtures/private`. Não instalei nada (`fitdecode` ausente → E-6 registrado como NÃO VERIFICÁVEL).

**Comandos reproduzidos nesta revisão:**
- `git rev-parse HEAD` → `101517af50272dd25b55224805ae85cd78b760b7` (igual ao M1), porém `git status` mostra `M docs/PROGRESS.md, M docs/ROADMAP.md, ?? docs/archive/AUDITORIA_ESTEIRA.md` — **árvore suja**, ver §4.
- `./gradlew :core:domain:test --tests "*FitParserRealFixturesTest*" --tests "*FitParserSyntheticTest*" --tests "*RunSplitCalculatorTest*" --tests "*CalibrationCandidateDetectorTest*"` → **BUILD SUCCESSFUL** (M2 confirmado).
- `ls fixtures/fit fixtures/tcx fixtures/gpx` + `grep -o 'Sport="[^"]*"' fixtures/tcx/*.tcx` → 4 FIT / 3 TCX todos `Running` / 2 GPX sintéticos (M3/M4/M5 confirmados).
- `grep -rn "grade\|incline\|gradient" core/model core/domain/src/main core/data/src/main -i` → só falsos positivos (`downgrade`, `Upgrade`, `degrade`); nenhum campo de inclinação (C-02 confirmado).
- `grep -rn "ExerciseSessionRecord" --include="*.kt" .` → vazio em código (só docs); `python3 -c "import fitdecode"` → `ModuleNotFoundError` (M6/C-36 confirmados, E-6 NÃO VERIFICÁVEL).
- `grep -rn "ActivitySource.MANUAL\|source = HEALTH_CONNECT" app/src/main core/data/src/main` → vazio como produtor (C-19 confirmado; só formatação/filtro referenciam `MANUAL`).

---

## 1. Veredito por alegação (C-01..C-40)

Legenda: **CONFIRMADO** = reproduzi e sustenta · **PARCIAL** = mecanismo certo com erro/imprecisão relevante · **REFUTADO** = evidência contrária · **NÃO VERIFICÁVEL** = faltou ferramenta/dado · **DESATUALIZADO** = código/doc mudou · **IMPOPULAR** = vale noutra população/velocidade (uso do §6 da auditoria).

### 1.1 Modelo canônico

- **C-01 CONFIRMADO.** `core/model/.../ActivitySummary.kt:6-19`: `enum Sport { RUNNING, TREADMILL, WALKING, OTHER }`, `ActivitySource` com `HEALTH_CONNECT` e `MANUAL`. Enum idêntico no HEAD.
- **C-02 CONFIRMADO.** `core/model/.../ActivityImport.kt:11-35,73-84,109-121`: `ImportedActivity/ActivityLap/ActivitySample` têm elevação/speed/HR/cadência/power/stepLength/devFields, nenhum `grade/incline`. Grep acima confirma.
- **C-03 CONFIRMADO.** Contrato em `ActivityImport.kt:5-10` ("Missing values stay null; zero is measured") + `ActivityImportTest.kt:142-167` ("allows measured zeros") com `speedMps=0.0` medido vs `heartRate=null` ausente.
- **C-04 CONFIRMADO.** `ActivitySummary.kt:49-62` só tem id/source/sport/start/duration/distance/HR médio-máx/pace médio/cadência média/load/sources. Perde power, cadência máx, elevação, subSport, movingTime, laps/samples. `ActivityRepository.kt` `toSummary` confirma a projeção.

### 1.2 Parser FIT

- **C-05 CONFIRMADO.** `FitParser.kt:323-341,361-367`: `sport==1 && sub_sport∈{1,45} → TREADMILL`; nomes `treadmill`/`indoor_running` preservados; `sub_sport=1` órfão (sport≠1) cai em `OTHER`. Mapeamento exato.
- **C-06 CONFIRMADO.** `FitParser.kt:86-88`: `session campo 9 → último record campo 5 → 0.0`. Sem integração de velocidade no FIT para o total (só `Tcx/GpxParser` e `RunSplitCalculator` integram).
- **C-07 CONFIRMADO.** `FitParser.kt:261-282,207`: `field = contains(73) ? 73 : 6` (presença suprime base, sem fallback se 73 inválido → `null`); idem altitude 78 vs 2; filtro final `0–30 m/s`. `FitParserCoverage.kt:426-471` cobre o caso float/inválido.
- **C-08 CONFIRMADO.** Sessão dobra sempre (`:104-107` `.times(2)` sem condição de esporte); samples dobram só RUNNING/TREADMILL (`:164,196-197`); lap não dobra (`:229` `intIn` puro). KDoc `:18-19` ("strides/min → steps/min"). Três comportamentos, como alegado.
- **C-09 CONFIRMADO.** `FitParser.kt:52-54,89-92`: events ignorados exceto `timer-start` como âncora de `startTime`; sem flag stopped/paused por sample no modelo; `movingTimeSec` só do agregado sessão campo 8.
- **C-10 CONFIRMADO.** `FitParser.kt:73-84,253-255`: duração prefere campo 7 (elapsed) a campo 8; `averagePace` usa `durationSec` total → pausas diluem o pace. Campo 7 = `total_elapsed_time` no SDK Garmin (Anexo B-7).
- **C-11 CONFIRMADO.** `FitReader.kt:411-435,501-512` + `FitParser.kt:198-200`: numéricos sobrevivem opacos em `developerFields`, texto/bytes somem; nenhuma promoção a campo canônico/UI/regra.
- **C-12 CONFIRMADO.** `FitParser.kt:33-42`: `sessions.size>1` → warning + usa a primeira; `records` = todos os messages 20 (mesclados, sem partição por sessão).

### 1.3 Parsers TCX/GPX e dedup

- **C-13 CONFIRMADO.** `TcxParser.kt:55-64,76-90,123,212-223,267-272`: só `Sport="Treadmill"` (case-insensitive) → TREADMILL; `subSport` nunca preenchido (construtor sem o campo); distância = soma laps → haversine → trapezoidal; sem laps sintetiza 1; `movingTimeSec = duration` sempre.
- **C-14 CONFIRMADO.** `GpxParser.kt:24-30,47-53,177-185`: só `<type>treadmill</type>` → TREADMILL; `else → RUNNING` por default; sem laps; distância haversine → velocidade.
- **C-15 PARCIAL.** Mecânica do trapézio com `Δt` total confirmada em `TcxParser.kt:219-220`, `GpxParser.kt:134-135`, `RunSplitCalculator.kt:195-209` (média dos extremos × `Δt`). **Imprecisão:** a auditoria funde implementações diferentes — TCX/GPX exigem **ambas** speeds non-null (`?: continue`), isto é, pulam o segmento com gap (distância faltante, não superestimada); `RunSplitCalculator` aceita **uma** speed (`fromSpeed ?: toSpeed`) e aí sim superestima o gap sem samples. O gatilho ("device para de amostrar em vez de emitir speed 0") é real para pausas com botão (Q2: auto-pause off), mas não medido nas fixtures. Direção certa, detalhe errado.
- **C-16 CONFIRMADO.** `TcxParser.kt:240-250`, `GpxParser.kt:142`: com ≥2 altitudes, `gain/loss` derivados de deltas; altitude constante 0 → `0.0/0.0`, não `null`. Fere o princípio "ausência é null".
- **C-17 CONFIRMADO.** `FitParser.kt:294-298` (range inclui 0,0), `GpxParserTest.kt:127-151` (`lat 100/lon 200` → null, `0.0/0.0` preservado como medido). A consequência (dropout 0,0 infla haversine dos fallbacks) é inferência razoável, não fato medido.
- **C-18 CONFIRMADO.** `ActivityDeduplicator.kt:62-76`: `sport` idêntico exigido; tolerâncias start ±1 s, duração ±2 s, distância ≤ max(1 m, 1%); prioridade FIT 5 > TCX 4 > GPX 3 > HC 2 > MANUAL 1. `ActivityRepository.kt:181-196` confirma: `findCandidates(sport=...)` + `deduplicator.matches` (perdedor vira alternate só metadados). FIT-TREADMILL × GPX-RUNNING da mesma sessão **não casam** → duplicam dose. **Achado novo:** o filtro por `sport` está em **duas camadas** (SQL + domínio); corrigir só o comparador não basta (ver §3).
- **C-19 CONFIRMADO.** Grep de produtores vazio; `SessionExecution.kt:44-56` ("MANUAL" é execução de adesão duração+RPE, sem distância/activity). Enum prevê sem produtor.

### 1.4 Domínio

- **C-20 CONFIRMADO.** `TrainingLoadEngine.kt:11-22`: `LoadActivity` só data/duração/FCm/pace/início. `app/.../TrainingSignals.kt:62-70` mapeia `summary → LoadActivity` descartando `sport`. TRIMP→rTSS→sRPE; `grep -rni "\bNGP\b" core` → só `docs/SPORTS_SCIENCE.md:171,186` (doc), zero código.
- **C-21 CONFIRMADO.** Doc `§6.2` promete "Treadmill: pace + inclinação informada; sem GPS"; código entrega pace bruto (bullet sem elevação) para todos.
- **C-22 PARCIAL.** Primeira metade **confirmada**: `CalibrationCandidateDetector.kt:44` + guardas 25–35 min, ≥1 km, HR 100–230, ≥60% cobertura, spread ≤30, gap ≤120 s, ≤56 d. Segunda metade **conteúdo confirmado, referência errada**: o citado `CalibrationForm.kt:108-140` não existe em `core/domain`; o real é `app/.../ui/calibration/CalibrationForm.kt:108-140` (`recentEffortActivities` filtra só FC+pace+56 d, sem esporte/pausa) + `CalibrationViewModel.kt:69` (`summaries → recentEffortActivities → toCalibrationEfforts`). Tier B usa `ActivitySummary` (sem samples) logo **não poderia** checar pausa mesmo que quisesse. Correção obrigatória de caminho.
- **C-23 PARCIAL (inferência plausível, não medida).** `CalibrationCalculator.kt:214-233` escolhe o esforço mais rápido (`minWithOrNull pace`); sem inclinação (C-02) o histórico misto favorece o cinto mais plano/rápido. Direção do viés demonstrada no código; magnitude e "TT plano rápido demais / inclinado lento demais" são fisiologia assumida, sem medição no repo. Não pode ser CONFIRMADO como fato.
- **C-24 CONFIRMADO.** `WeeklyPlanGenerator.kt:1477,1486-1503` + `zones/PaceZoneCalculator.kt:34-40` (não `prescription/PaceZoneCalculator.kt:29-30` como citado — caminho errado, conteúdo certo): hint anexado a **toda** qualidade quando `treadmillAccess` (sem filtro por `QualityKind`, inclui `HILLS`); mesma frase soma "5–10% em RPE 8 **ou** X–Y km/h a 1%"; velocidade só converte zona T (`1.00–1.03×`), nunca I.
- **C-25 CONFIRMADO.** `PrescriptionTargets.kt:28-39` sem `treadmill` (grep vazio); `DailyPrescriptionEngine.kt:528-536,607` e `WorkoutRecommender.kt:129-141,259-270` só citam "esteira válida" com calor `HOT`. Em dia ameno, só o texto herdado do plano.
- **C-26 CONFIRMADO.** `grep -n sport .../feedback/SessionComparison.kt` → vazio; vereditos em `:136-140,217-251` julgam pace médio outdoor ±10% e RPE ±1. Executar a dica 5–10%/RPE 8 ou intervalado com recuperações tende a `BELOW` — inferência sustentada pelo uso de `ActivitySummary.averagePace`.
- **C-27 CONFIRMADO (com correção de caminho).** O real é `insights/ActivityInsightsCalculator.kt:46` (não `coach/...`): `calculate(laps)` sem `sport`; deriva ≥+5% cita "Calor, desidratação ou fadiga" e queda de pace cita "fadiga, calor ou largada forte" — também indoor. Cego à modalidade, como alegado.
- **C-28 PARCIAL.** Confirmado: laps ≥98% vencem (`:49-62,85-89`), velocidade antes de GPS (`:191-212`), reescala ao total se drift ≤25% (`:126-134`), teste `:67-90`. **Qualificador faltante:** "reps <1 km não aparecem em splits de km" só vale no fallback por samples; quando laps cobrem a distância, reps aparecem como laps. "Rampa smeared pelo trapézio" é inferência plausível, não medida.
- **C-29 CONFIRMADO.** `ActivityTrendsCalculator.kt:149-169`: `RUNNING || TREADMILL` agrupados; melhor pace ≥3 km pode vir do cinto plano.
- **C-30 CONFIRMADO.** `RaceAutoCompletionRule.kt:47-58,83-107`: mesma data local, 90–110%, candidata única → conclui prova de rua com `isRunning = RUNNING || TREADMILL`; `SPORTS_SCIENCE.md:704` (`R-RACE-01`) declara a equivalência como convenção LIMITED, não fisiologia.

### 1.5 UI e Health Connect

- **C-31 CONFIRMADO.** Três conceitos desconectados: (1) `AthleteProfile.kt:120-121` durável; (2) `TreadmillHeatOverrideStore.kt:9-38` SharedPreferences por data; (3) `Sport` do arquivo (só parser). Nenhum alimenta os outros (greps `treadmillAccess` mostram consumo só para calor/dica, nunca gravação em execução/atividade).
- **C-32 CONFIRMADO.** `TodayViewModel.kt:439-446,463,691-694` + `HeatSignal.kt:114-119` (atual `HeatPolicy`): botão só com forecast HOT + sem check-in + `treadmillAccess` + não-descanso; check-in vence (inclusive suprime o alívio); expira na virada (`isTreadmill(date)`); nunca chega a `SessionExecution/Activity`.
- **C-33 CONFIRMADO.** `activitydetail/ActivityDetailScreen.kt:318,420-468,497-523` (menu = excluir); `ActivityRepository.kt:60-89` sem update de `sport`; `ImportedRunPromptDialog.kt:158-201` sem pergunta de modalidade. Parser errado (GPX sem tipo, watch em modo errado) rotula para sempre.
- **C-34 CONFIRMADO.** `TodayScreen.kt:2611,2724-2761` manual só duração+RPE ("não entra em volume/carga/zonas"); `SessionExecution.kt:44-56,74-79` MANUAL proíbe distância/activity e exige RPE.
- **C-35 CONFIRMADO.** `ActivityDetailScreen.kt:365-387,798-824` + `ActivityRoute.kt:38-50` + `StoryPlanCalculator.kt:137-164`: gate por presença de GPS, não por esporte; copy "ícone de corrida" sem GPS (`:810-815`).
- **C-36 CONFIRMADO.** `HealthConnectDailySource.kt:61-66,102-127`: só sono/RHR/HRV/SpO2; `ExerciseSessionRecord` ausente em `*.kt`; `ARCHITECTURE.md:119`, `PRODUCT.md:74` (FR-007 ciclo 2). HC sem tipo esteira (Anexo B-6). **Ressalva:** alegação "sem tipo esteira" veio via Context7 (11/12/2026), não relida aqui; aceita por coerência, não por reprodução própria.

### 1.6 Ciência externa

- **C-37 CONFIRMADO.** Jones & Doust, *J Sports Sci* 1996 (PMID 8887211): **9 homens treinados, habituados à esteira**, 6 min × 6 velocidades **2.92–5.0 m/s (10.5–18.0 km/h ≈ 5:42–3:20/km)**, esteira 0/0/1/2/3% + rua plana. Resultado por velocidade (abstract): nas **2 mais lentas** rua ≈ 0% e 1%; em 3.75 m/s só 1%; em 4.17–4.58 m/s 1% ou 2%; em 5.0 m/s rua entre 1–2% sem diferença significativa para nenhum. A síntese ("1% foi o único que casou em todas; em lento 0% bastava") é fiel.
- **C-38 PARCIAL (erro de N, resto fiel).** Miller et al., *Sports Med* 2019 (PMID 30847825): a auditoria diz "**53 cruzados**" — **REFUTADO o número**: o paper inclui **34 estudos** (468 participantes: 350 H/102 M/16 NS; 12 usaram 1%, 3 usaram >1%). O resto **confirmado**: VO₂ submáximo similar (0%: MD −0.55±0.93; 1%: +0.37±1.12 mL/kg/min) com lactato menor; HR/RPE maiores no cinto em submáximo rápido e menores no lento; near-maximal/maximal similares; endurance pior no cinto (SMD −0.50). Shahidi et al., *PLoS ONE* **21(8):e0355988, 17/08/2026** (PMID 42607059, PMCID PMC13480612) **confirmado**: **12 homens 21.3±2.4 a, pista 400 m × esteira 1%, 8–15 km/h em estágios 3 min**, ancorados em VT2; overground mais caro em RE/O2-COT/EC em todas as faixas, divergência crescendo perto do VT2 (ex.: EC a 90–100% VT2 4.60±0.27 vs 4.10±0.18 J/kg/m). A leitura "contesta a universalidade" sustenta-se; "réplica com a população do usuário 0" como derrubada é correta (populações treinadas/jovens, não homem 38 a iniciante a ~10 km/h).
- **C-39 CONFIRMADO.** Van Hooren et al., *Sports Med* 2020;50:785-813 (PMID 31802395, **PMC7069922**): **33 estudos, n=494** (349 H/111 M/34 NS), não-inclinada/não-amortecida/quase-constante. Maioria sem diferença; diferenças sagitais no contato: ângulo pé-solo −9.8° [−13.1,−6.6], flexão joelho no contato −2.3° [−3.6,−1.1], ROM flexão 6.3° [4.5,8.2], deslocamento vertical −1.5 cm, propulsão pico −0.04 BW — GRADE **low/very low** (Tabela 2). "Largamente comparável" é citação fiel dos Key Points.
- **C-40 PARCIAL.** Mecanismo (sem fluxo de ar → menos convecção/evaporação → maior strain térmico; ventilador atenua) é física padrão e coerente com Périard *Physiol Rev* 2021 (convecção/evaporação; exercício sem fluxo). **Não verificado aqui no primário** (revisão longa, sem acesso integral nesta sessão) e **contexto do usuário 0 mitiga**: Q1 registra ar-condicionado + ventiladores comuns em academia. "Esteira = sem ajuste de calor é falso" vale como princípio; a magnitude em ginásio climatizado não foi medida. Não autoriza regra universal de ajuste indoor.

**Síntese do §6:** honesta e conservadora. Nenhum fator único de conversão é autorizado (correto). A hierarquia "fácil/longo por FC/RPE, qualidade por pace do bloco + FC guarda-corpo, veredito sem punir cinto inclinado" é a tradução mínima suportada por C-37..C-40. Para o usuário 0 (~10 km/h, qualidade na borda onde a regra do 1% já era fraca), tratar 1% como identidade seria precisão falsa — concordo.

---

## 2. Tensões T1..T8

- **T1 CONFIRMADA (Alta).** `SPORTS_SCIENCE.md:186-190` promete NGP/esteira+inclinação; `C-20` mostra pace bruto e `sport` descartado. Doc-fonte vs código: um dos dois está errado (ou doc marca futuro sem marcar).
- **T2 CONFIRMADA (Alta).** `WeeklyPlanGenerator.kt:1486-1503`: mesma frase soma RPE 8 a 5–10% com velocidade-T a 1%; sem filtro por `QualityKind` (HILLS incluído); só T convertido, nunca I. Risco real, confirmado por Q5 (atleta traduziu manualmente 7.8/12.5 km/h a 0.5%).
- **T3 CONFIRMADA (Média, com nuance).** Catálogo `R-PLAN-08` diz "no calor" (`SPORTS_SCIENCE.md:694`, LIMITED) mas `WeeklyPlanGenerator.kt:676-684` adiciona `R-PLAN-08` a **toda** qualidade com acesso, mesmo em dia ameno; `DailyPrescriptionEngine`/`WorkoutRecommender` restringem ao HOT. Ou o catálogo está estreito ou o plano semanal está largo. (Auditoria citou `SPORTS_SCIENCE.md:694` genérico; o ponto vale.)
- **T4 CONFIRMADA (Média).** Override expira por data (`TreadmillHeatOverrideStore`), check-in HOT reaplica ajuste outdoor mesmo se o treino foi indoor (ADR 0080 §2.3 intencional). Decisão consciente, mas perde a modalidade real — como alegado.
- **T5 CONFIRMADA (Alta).** Axioma `esteira ≡ rua` em calibração (C-22), PRs (C-29), auto-prova (C-30), volume/revisão, sem regra de equivalência no §13 do SPORTS_SCIENCE. Equivalência implícita não auditada — o ponto central da auditoria, sustenta-se.
- **T6 CONFIRMADA (Alta).** Dedup exige `sport` idêntico em duas camadas (C-18); FIT-esteira × GPX-rua duplica dose silenciosamente. Incidência real em export Zepp FIT+GPX não medida aqui, mas o mecanismo é determinístico.
- **T7 CONFIRMADA (Média).** Cadência ×2 pressupõe strides/min "porque Zepp"; device em SPM dobra por engano; três comportamentos (sessão/sample/lap). KDocs dos três parsers repetem a premissa sem detecção.
- **T8 CONFIRMADA (Baixa).** Elevação `0.0/0.0` fabricada de altitude constante finge terreno plano (C-16), contra "ausência é null". Baixa porque só afeta TCX/GPX (FIT usa null quando ausente).

---

## 3. Achados novos que a auditoria perdeu (todos com arquivo:linha)

1. **Filtro de dedup em duas camadas.** `ActivityRepository.kt:181-196` (`findCandidates(sport=...)`) + `ActivityDeduplicator.kt:62-68`. A fatia F2 ("tratar RUNNING≈TREADMILL como equivalentes") precisa mexer no DAO **e** no comparador, senão o candidato nem chega ao comparador. Subestimado no plano.
2. **`movingTimeSec` de TCX/GPX é fictício.** `TcxParser.kt:123`, `GpxParser.kt:68`: `movingTimeSec = duration` sempre (cópia, não medição); só FIT preenche de verdade (`FitParser.kt:89-92`). F1 ("fazer chegar ao motor") deve tratar TCX/GPX como ausente ou rebaixar confiança, senão troca um null honesto por um número inventado.
3. **Tier B não *poderia* checar pausa.** Tier B consome `ActivitySummary` (sem samples) via `CalibrationViewModel.kt:69`; o guard `hasLongPause` do detector (`CalibrationCandidateDetector.kt:61,85`) é inaplicável por construção, não por esquecimento de filtro. Assimetria estrutural, não só "filtro faltante".
4. **Erro de N em C-38.** "53 cruzados" não existe no Miller 2019; são **34 estudos**. Ver §1 C-38 e §5 correção nº 1.
5. **Caminhos citados errados (conteúdo certo):** C-22 (`core/.../CalibrationForm.kt` → real `app/.../ui/calibration/CalibrationForm.kt`); C-24 (`prescription/PaceZoneCalculator.kt` → real `zones/PaceZoneCalculator.kt:34-40`); C-27 (`coach/ActivityInsightsCalculator.kt` → real `insights/ActivityInsightsCalculator.kt:46`). Compilam a lista de correções.
6. **C-15 funde variantes distintas.** TCX/GPX pulam segmento sem ambas speeds; RunSplit usa speed única. O risco de superestimar gap é específico do RunSplit + reescala ≤25%; TCX/GPX subestimam por omissão. Implicação para F2: testes de pausa precisam cobrir os três separadamente (gap vs speed-0 vs timer-stop).
7. **C-28 sem qualificador de laps.** Quando laps cobrem ≥98%, reps <1 km **aparecem** como laps; o apagamento só ocorre no fallback por samples. Golden "intervalado curto em esteira sem laps" é o caso que falta (as 2 fixtures de esteira são contínuas — M3).
8. **M1 "árvore limpa" refutado.** `git status` nesta revisão: `M PROGRESS.md, M ROADMAP.md, ?? AUDITORIA_ESTEIRA.md`. O HEAD é o mesmo, a árvore não.
9. **GPX `<type>` é case-insensitive por construção** (`GpxParser.kt:178` `uppercase()`), TCX idem (`:267`). "Treadmill" com caixa arbitrária casa — detalhe a favor da auditoria, não contra; útil para o teste F2.
10. **Copy de calor indoor já é condicionalmente correta.** `ActivityInsightsCalculator` cita calor como hipótese ("podem explicar"), não diagnóstico — compatível com Q1 (ar-condicionado). O problema é ausência de contexto indoor, não afirmação falsa.

---

## 4. Veredito geral

**APROVADO COM RESSALVAS.**

A auditoria sustenta-se no essencial: 30 de 40 alegações confirmadas integralmente por reprodução; mecanismos das 10 restantes corretos com imprecisões de número/caminho/qualificador (nenhuma refutação de mecanismo central). As 8 tensões confirmam-se (3 altas). A síntese científica é fiel às primárias e conservadora onde deve ser (sem fator único). As ressalvas (lista de correções no §5) precisam entrar antes de qualquer ADR ou código, mas **não derrubam** o diagnóstico: sem inclinação no modelo, sem NGP, sem declaração/correção de modalidade, dedup quebrando entre formatos e equivalência implícita são reais e de alta gravidade (T1/T2/T5/T6).

Não é APROVADO puro (há erro factual de N, caminhos errados e qualificadores faltantes que virariam testes/ADR imprecisos). Não é REPROVADO (nenhum pilar foi derrubado; as fontes científicas existem e dizem o alegado).

---

## 5. Correções obrigatórias em `AUDITORIA_ESTEIRA.md` antes de ADR/código (só listar, não aplicar)

1. **C-38: trocar "53 cruzados" por "34 estudos (n=468)".** Fonte: Miller et al. 2019, abstract + Tabela 1 (busca até mai/2018). Manter o resto da síntese.
2. **C-22: corrigir caminho** `CalibrationForm.kt:108-140` → `app/src/main/kotlin/com/meucoach/app/ui/calibration/CalibrationForm.kt:108-140` (+ `CalibrationViewModel.kt:69` como montagem do Tier B). Acrescentar que Tier B consome `ActivitySummary` (sem samples), logo a checagem de pausa é estruturalmente impossível.
3. **C-24: corrigir caminho** `PaceZoneCalculator.kt:29-30` → `core/domain/.../zones/PaceZoneCalculator.kt:34-40`.
4. **C-27: corrigir caminho** `coach/ActivityInsightsCalculator.kt` → `insights/ActivityInsightsCalculator.kt:46` (API `calculate(laps)`).
5. **C-15: desmembrar** TCX/GPX (exigem ambas speeds; gap = omissão) vs RunSplit (aceita uma; gap = superestimativa). Ajustar "o que derrubaria" por implementação.
6. **C-28: adicionar qualificador** "quando o fallback é por samples; com laps ≥98% as reps aparecem como laps".
7. **C-23: rebaixar de fato para inferência** (manter código, trocar verbo "gera" por "tende a gerar nestas condições"; magnitude não medida).
8. **C-40: adicionar contexto Q1** (ar-condicionado/ventiladores mitigam; sem medição no ginásio do usuário). Manter o princípio, remover universalização.
9. **M1: trocar "árvore limpa" por HEAD + status real** (`M PROGRESS.md, M ROADMAP.md, ?? AUDITORIA_ESTEIRA.md` em 11/12/2026) ou re-fixar o HEAD limpo.
10. **F1/F2: registrar as duas camadas da dedup** (DAO `findCandidates(sport)` + `Deduplicator.matches`) e que `movingTimeSec` de TCX/GPX é cópia de `duration` (não medição). Sem isso o ADR prescreveria migração incompleta e carga com número inventado.
11. **Anexo A E-1: corrigir escopo** (`grep -rn "treadmillAccess" core app`) — o atual omite `app`, onde vivem override/store/ViewModel.
12. **§6.1: explicitar velocidades em km/h e pace** (2.92 m/s = 10.5 km/h ≈ 5:43/km; 5.0 m/s = 18 km/h = 3:20/km) para o leitor saber que o usuário 0 (~10 km/h) está na borda inferior do Jones.

Preencher o §9 só após aplicar 1–12. Sugestão de linha: C-01..C-14 CONFIRMADO; C-15 PARCIAL; C-16..C-21 CONFIRMADO; C-22 PARCIAL; C-23 PARCIAL; C-24 CONFIRMADO; C-25..C-27 CONFIRMADO; C-28 PARCIAL; C-29..C-37 CONFIRMADO; C-38 PARCIAL; C-39 CONFIRMADO; C-40 PARCIAL; T1..T8 confirmadas.

---

## 6. Q1..Q6 (§10) e fatias F0..F5 (§8)

**Q1–Q6 são decisões do usuário 0; não as re-pergunto. Avalio consequências:**

- **Q1 (Matrix T600X, multi-academia, relógio em modo esteira, distância corrigível no relógio, histórico = acelerômetro, AC/ventiladores, Zepp sem campo de inclinação):** encerra a via "inclinação virá do arquivo Zepp" (adendo correto). Consequência: F1 com proveniência `USER` para inclinação é o **único** caminho Zepp; promoção de dev field fica restrita a ecossistemas que comprovem grade (nenhum hoje). "Várias esteiras" proíbe presumir precisão de cinto — modalidade/confiança por declaração, nunca por hardware. AC mitiga C-40 sem eliminá-lo (ar parado + umidade de academia seguem).
- **Q2 (troca em movimento, auto-pause off, botão para pausar, contínuo sem lap manual):** valida C-09/C-15 e a necessidade do E-3 (FIT privado local): pausas como timer-stop ou speed~0, sem segmentação por laps → splits dependem de integração. Nenhum ajuste no plano.
- **Q3 (c — pace de rua só de corrida de rua):** inverte o comportamento atual (C-22). Vira regra candidata do ADR (F0/F4): esforço de esteira não calibra pace de rua. Decisão forte e coerente com T5; custo: descarta dose válida de FC (manter FC para LTHR? o ADR deve decidir — hoje o prefill usa pace+FC juntos).
- **Q4 (b — prova em esteira só com confirmação):** transforma C-30 de auto-conclusão em oferta com aceite. Preserva undo/recusa; exige copy explícita "esteira conclui prova de rua?" no ADR.
- **Q5 (c — depende do treino; ex.: 20 s RPE 9/10 a 12.5 km/h, trote 7.8, inclinação 0.5):** prova viva de T2. O atleta traduz manualmente; o app deve entregar **um regime por vez** (velocidade de cinto a inclinação única **ou** RPE com faixa) e converter T **e** I por kind. Reforça F4; nenhum novo requisito além do já proposto.
- **Q6 (não diferenciar rua/esteira; não saber se importa):** a fricção nº 1 é declarabilidade + transparência do efeito. A resposta de produto é F0 (regra de equivalência: dose conta, pace não mistura) + F3 (declarar/corrigir) com copy onde muda (calibração, veredito, dica/calor) e onde não muda (volume/carga por FC). Leitura da auditoria correta.

**Ordem F0→F5: faz sentido; nada a reordenar. Sub/superestimados:**

- **F0 (docs-only) corretamente primeiro** e corretamente bloqueante de tudo. Subestimado num ponto: precisa de critérios de aceite (quando a equivalência LIMITED vira regra testável) senão F1–F4 partem de texto ambíguo.
- **F1 corretamente antes de F2–F4** (proveniência PARSER/USER/UNKNOWN + inclinação opcional USER + `movingTimeSec` real). Subestimado: com Q1, "inclinação USER" vira tela + persistência + regra de uso (não só campo); dimensionar.
- **F2 corretamente escopado** (TCX treadmill com teste, GPX sem tipo, dedup, E-3 rampa/pausas). **Subestimado:** dedup exige DAO + comparador + migração de alternates; teste FIT-TREADMILL×GPX-RUNNING mesma sessão é o golden que prova T6.
- **F3 corretamente o valor visível** (editar rua/esteira, prompt quando UNKNOWN, manual com modalidade, override virando registro). Nada superestimado; é a resposta direta a Q6.
- **F4 corretamente depois do modelo** (modalidade no `LoadActivity`, calibração excluída/rebaixada por Q3, veredito por modalidade, PRs separados, auto-prova com confirmação por Q4, hint por kind + rampa). Risco de escopo: "NGP só com inclinação confiável" deve permanecer proibição de inventar, não virar mini-F1.
- **F5 corretamente por último** (já backlog FR-007 ciclo 2; HC sem tipo esteira; `RUNNING` sem rota = UNKNOWN). Experimento E-5 no aparelho é pré-requisito real, não promessa.

**Resumo:** Q1–Q6 bem registradas e com leituras I separadas das respostas — mantenho todas. F0–F5 na ordem certa; corrigir apenas o dimensionamento de F0 (aceite), F1 (tela de declaração) e F2 (duas camadas + `movingTime` fictício de TCX/GPX).

---

### Fontes primárias conferidas (acesso 11/12/2026)

- Jones AM, Doust JH. *J Sports Sci* 1996;14:321-327. PMID 8887211 (9 homens treinados, 2.92–5.0 m/s, 0/0/1/2/3% + rua).
- Miller JR et al. *Sports Med* 2019;49:763-782. PMID 30847825 (**34 estudos**, não 53; HR/RPE com inversão por velocidade).
- Shahidi SH et al. *PLoS ONE* 2026;21(8):e0355988. PMID 42607059 / PMCID PMC13480612 (n=12, 21.3±2.4 a, 400 m × 1%, 8–15 km/h, VT2; rua mais cara mesmo a 1%).
- Van Hooren B et al. *Sports Med* 2020;50:785-813. PMID 31802395 / PMCID PMC7069922 (33 estudos, n=494, GRADE low/very low).
- Périard JD et al. *Physiol Rev* 2021 (termorregulação; convecção/evaporação) — mecanismo invocado para C-40, sem extração integral nesta sessão; Q1 (AC) como mitigador contextual.
- Garmin FIT SDK (session sport/sub_sport, record distance/enhanced_speed) — Anexo B-7, conferência de campos da auditoria, sem divergência encontrada.
- Android Health Connect (ExerciseSession; sem tipo esteira) — via Context7 11/12/2026, não re-extraído aqui; C-36 sustenta-se pelo código (ausência de leitura).
