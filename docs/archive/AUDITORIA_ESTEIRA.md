# AUDITORIA — Treinos em esteira: leitura, declaração e ciência

**Versão:** 0.2 · **Data:** 11/12/2026 (v0.2: correções da revisão independente aplicadas) · **Objeto auditado:** codebase em `101517af` + `docs/SPORTS_SCIENCE.md`, `docs/DATA_MODEL.md`, `docs/ARCHITECTURE.md`, `docs/PRODUCT.md`, ADRs 0079/0080
**Status:** revisto por auditor independente — **APROVADO COM RESSALVAS** (`docs/archive/REVISAO_AUDITORIA_ESTEIRA.md`); correções obrigatórias 1–12 aplicadas nesta v0.2 (§9 preenchido). Respostas Q1–Q6 do usuário 0 registradas em 11/12/2026 (§10). **Nenhum código, schema, regra ou ADR foi criado/alterado por esta auditoria.**
**Regra de ouro:** o auditor não confia neste documento; ele reproduz, confronta e derruba o que não se sustentar. O produto é o **veredito por alegação**, não a concordância.

---

## 1. Objetivo

Responder, com evidência confrontável, a quatro perguntas sobre treino em esteira no MeuCoach:

1. **Como adicionar?** O que já funciona hoje (importação, rótulo, splits, carga) e o que falta para a esteira ser cidadã de primeira classe — em especial nos treinos de **qualidade** (acelerações, pausas, ritmo mais rápido), caso típico de quem não tem pista de atletismo.
2. **Como ler corretamente os dados do smartwatch?** Qual é a fonte da distância/velocidade numa corrida de esteira (cinto, acelerômetro, footpod), o que cada parser (FIT/TCX/GPX) captura, transforma ou descarta, e onde a leitura pode estar errada sem o app saber.
3. **Como informar ao app que foi esteira — e isso é relevante?** Quem declara a modalidade hoje (arquivo? perfil? botão do dia?), o que acontece quando o parser classifica errado, e quais decisões mudam (ou não mudam) com a modalidade conhecida.
4. **Como a ciência diferencia rua × esteira?** Custo energético, biomecânica, calor, especificidade de pacing e mecânica do intervalo — e o que disso deve (ou não deve) virar regra no motor.

---

## 2. Escopo

### Dentro

- Conferir cada alegação do ledger (§5) e classificar o veredito (§9).
- Reproduzir os comandos do Anexo A e os testes citados.
- Abrir as fontes externas do Anexo B e confirmar número, população e contexto (velocidade, inclinação, experiência) antes de aceitar qualquer conclusão científica.
- Apontar divergências doc × código e decisões implícitas de equivalência (`esteira ≡ rua`) escondidas em filtros `RUNNING || TREADMILL`.
- Propor fatias de trabalho (§8) **sem implementá-las**.

### Fora

- Implementar campo novo, migração, parser, UI ou regra.
- Criar ADR ou alterar `SPORTS_SCIENCE.md` (quem aplica correções é a sessão seguinte, após o veredito).
- Usar dados reais de saúde: nenhuma fixture privada foi aberta nesta auditoria; os experimentos do Anexo A usam apenas fixtures commitadas ou a máquina do usuário 0, localmente.
- Decidir produto por conta própria: as perguntas abertas estão no §10.

---

## 3. Níveis de evidência e vereditos

| Nível | Significado | Regra |
|---|---|---|
| **M** | Medido/rodado nesta máquina (grep, leitura de fonte, teste executado) | Reproduzível pelo Anexo A; ponto no tempo = HEAD `101517af` |
| **P** | Fonte primária externa (artigo/load PubMed/PMC, doc oficial Google/Garmin) | Confiável, mas sujeita a população/contexto do estudo |
| **S** | Secundária (blog, fabricante de relógio, fórum) | **Não sustenta regra**; só ilustra comportamento de dispositivo |
| **I** | Inferência minha a partir de M/P | Declarar premissas; o auditor deve tentar derrubá-la |

Vereditos por alegação (preencher no §9): `CONFIRMADO` · `PARCIAL` · `REFUTADO` · `NÃO VERIFICÁVEL` · `DESATUALIZADO` · `IMPOPULAR` (vale em outra população/velocidade — ver §6).

---

## 4. Fatos da máquina (M) — reproduzíveis

| ID | Fato | Saída observada |
|---|---|---|
| M1 | HEAD auditado | `101517af50272dd25b55224805ae85cd78b760b7`. Árvore limpa no HEAD na coleta original; na revisão independente (11/12/2026) já havia os docs desta auditoria não commitados (`M docs/PROGRESS.md`, `M docs/ROADMAP.md`, `?? docs/archive/AUDITORIA_ESTEIRA.md`) — correção nº 9 da revisão |
| M2 | Testes focados executados em 11/12/2026 | `./gradlew :core:domain:test --tests "*FitParserRealFixturesTest*" --tests "*FitParserSyntheticTest*" --tests "*RunSplitCalculatorTest*" --tests "*CalibrationCandidateDetectorTest*" …` → **BUILD SUCCESSFUL** |
| M3 | Fixtures FIT commitadas | 4 arquivos em `fixtures/fit/` (Zepp, sanitizados); 2 deles são esteira/indoor segundo `FitParserRealFixturesTest` (L20–54, L92–110) |
| M4 | Fixtures TCX commitadas | 3 arquivos, todos `Sport="Running"`, 1 lap cada (`grep -o 'Sport="[^"]*"' fixtures/tcx/*.tcx`) |
| M5 | Fixtures GPX commitadas | 2 sintéticos, nenhum de esteira real |
| M6 | `fitdecode` (Python) **não instalado** nesta máquina | `ModuleNotFoundError` — o experimento E-6 do Anexo A não foi executado aqui |
| M7 | Usuário 0 (produto) | "2 corridas na rua + 4 sessões de esteira/semana" (`PRODUCT.md:34`); sessões de esteira reais observadas em Z1 caminhada (`SPORTS_SCIENCE.md:607`) |

**Limites:** M2 cobre só os testes nomeados, não a suíte completa. M3/M4 são fixtures sanitizadas: posições removidas/invalidadas — um FIT de rua sanitizado também tem lat/lon `null`, então "sem GPS" ≠ "esteira" nas fixtures (vale também no código, §5.6).

---

## 5. Ledger de alegações

> Formato: `ID · alegação · nível · onde verificar · o que derrubaria`.
> Caminhos relativos à raiz do repo. Linhas conferidas por leitura direta em 11/12/2026 (as marcadas ◆ foram relidas pelo autor; as demais vêm de exploração sistemática e devem ser reconfirmadas pelo auditor).

### 5.1 Modelo canônico

| ID | Alegação | Nível | Onde verificar | O que derrubaria |
|---|---|---|---|---|
| C-01 ◆ | Esteira é **esporte distinto** no modelo: `Sport { RUNNING, TREADMILL, WALKING, OTHER }`; `ActivitySource` inclui `HEALTH_CONNECT` e `MANUAL` (ambos sem produtor, §5.5) | M | `core/model/.../ActivitySummary.kt:6-19` | Enum diferente no HEAD |
| C-02 ◆ | **Não existe campo de inclinação/grade em nenhum nível**: `ImportedActivity`, `ActivityLap` e `ActivitySample` têm elevação/espeed/HR/cadência/power/stepLength/devFields, mas nenhum `grade/incline` | M | `core/model/.../ActivityImport.kt:11-35,73-84,109-121`; `grep -ri "grade\|incline\|gradient" core/model core/domain/src/main` (só texto da dica, §5.4) | Um campo `incline` no modelo ou mappers |
| C-03 | Ausência é `null`, zero é medido — contrato explícito do modelo, com teste "zeros medidos ≠ ausentes" | M | `ActivityImport.kt:5-10`; `ActivityImportTest.kt:142-167` | Teste removido/divergente |
| C-04 | `ActivitySummary` (projeção pós-persistência) **perde** power, cadência máx., elevação, subSport, movingTime — consumidores que leem só o summary não enxergam esses sinais | M | `ActivitySummary.kt:49-62`; `ActivityRepository.kt` `toSummary` | Summary maior no HEAD |

### 5.2 Parser FIT (fonte canônica)

| ID | Alegação | Nível | Onde verificar | O que derrubaria |
|---|---|---|---|---|
| C-05 ◆ | Esteira no FIT exige `sport=1 (RUNNING)` **e** `sub_sport ∈ {1,45}` → `Sport.TREADMILL`; nomes `treadmill`/`indoor_running` preservados em `subSport`. `sub_sport=1` órfão (sport ≠ 1) vira `OTHER` | M | `FitParser.kt:323-341,361-367` | Mapeamento diferente (ex.: aceitar sub_sport sozinho) |
| C-06 | Distância do agregado: sessão campo 9 → último record campo 5 → `0.0`. **A distância acumulada por sample (campo 5) é descartada**; não há integração de velocidade no parser FIT para o total | M | `FitParser.kt:86-88` | Integração presente no parser |
| C-07 | Speed por sample: campo 73 `enhanced_speed` vence, senão campo 6; presença do enhanced **suprime** o base (enhanced inválido → `null`, sem fallback). Altitude idem (78 vs 2). Filtro final 0–30 m/s | M | `FitParser.kt:261-282,207`; coberto em `FitParserCoverageTest.kt:426-471` | Fallback ao campo base presente |
| C-08 | Cadência: sessão **dobra sempre** (inclusive WALKING/OTHER); samples dobram só RUNNING/TREADMILL; **lap não dobra para ninguém** — três comportamentos no mesmo parser, sob a premissa "device reporta strides/min" (KDoc) | M | `FitParser.kt:104-107,164,196-197,229`; KDoc `:18-19` | Normalização única |
| C-09 | Events de pausa/stop do FIT são **ignorados** (só timer-start como âncora); não existe flag stopped/paused por sample no modelo. `movingTimeSec` existe só como agregado da sessão (campo 8) | M | `FitParser.kt:52-54,89-92` | Uso de events de pausa |
| C-10 | Pace médio usa duração **total** (campo 7 elapsed preferido), não moving: pausas diluem o pace do agregado | M | `FitParser.kt:73-84,253-255` | Pace sobre moving time |
| C-11 | Developer fields numéricos sobrevivem **opacos** em `developerFields` (texto/bytes somem); uma inclinação codificada como dev field pelo device ficaria lá, sem promoção a campo canônico, UI ou regra | M | `FitReader.kt:411-435,501-512`; `FitParser.kt:198-200` | Promoção de dev field conhecido |
| C-12 | Múltiplas sessões no arquivo: warning e usa a **primeira**; records de todas são mesclados nos samples | M | `FitParser.kt:33-42` | Seleção por sessão |

### 5.3 Parsers TCX/GPX e dedup

| ID | Alegação | Nível | Onde verificar | O que derrubaria |
|---|---|---|---|---|
| C-13 | TCX: esteira só com atributo literal `Sport="Treadmill"`; **`subSport` nunca preenchido**; distância = laps declarados → haversine → integração trapezoidal de velocidade; sem laps, sintetiza 1 lap; `movingTimeSec = duration` sempre | M | `TcxParser.kt:55-64,76-90,123,212-223,267-272` | Leitura de sub-esporte no TCX |
| C-14 | GPX: esteira só com `<type>treadmill</type>`; ausente/desconhecido → **RUNNING por default**; sem laps; distância haversine → velocidade | M | `GpxParser.kt:24-30,47-53,177-185` | Default `OTHER`/desconhecido |
| C-15 ◆ | Integração trapezoidal — **duas variantes distintas** (desmembrado na revisão): (a) TCX/GPX **pulam** o segmento quando qualquer speed é `null` (`?: continue`) → gap sem samples vira **omissão** de distância, não superestimativa; (b) `RunSplitCalculator` aceita **uma** speed (`fromSpeed ?: toSpeed`) e multiplica pelo Δt total → aí sim **superestima** se o device para de amostrar durante a pausa em vez de emitir speed 0. Gatilho plausível para pausas com botão (Q2, auto-pause off), não medido nas fixtures | M/I | `TcxParser.kt:217-220`; `GpxParser.kt:134-135`; `RunSplitCalculator.kt:191-211` ◆ | Tratamento de gap (split por pausa) em cada implementação |
| C-16 | Altitude constante (ex.: 0 fixo de esteira) vira elevação **0.0/0.0**, não `null`, em TCX/GPX (derivada de deltas com ≥2 amostras) | M | `TcxParser.kt:240-250`; `GpxParser.kt:142` | Guarda de variância |
| C-17 ◆ | Par `(0.0, 0.0)` válido é **preservado como medido** nos três parsers (só faixa é filtrada); dropout substituído por 0,0 no meio do arquivo inflaria o haversine dos fallbacks | M | `FitParser.kt:294-298`; `GpxParserTest.kt:127-151` | Filtro "0,0 inválido" |
| C-18 ◆ | Dedup semântica exige **sport idêntico** (start ±1s, duração ±2s, distância ≤ max(1m, 1%)); preferência FIT>TCX>GPX>HC>MANUAL. Logo FIT-`TREADMILL` × GPX/TCX-`RUNNING` da **mesma sessão importam duas vezes** | M | `ActivityDeduplicator.kt:62-76` ◆; `ActivityRepository.kt:181-196` (perdedor vira alternate só metadados) | Equivalência RUNNING≈TREADMILL na chave |
| C-19 | Nenhum produtor de atividade `MANUAL` ou `HEALTH_CONNECT` existe em `app/src/main`/`core/data/src/main` (enum e dedup os preveem; nada os cria). O "manual" do app é `SessionExecution` (conclusão), não atividade | M | `grep -rn "ActivitySource.MANUAL\|source = HEALTH_CONNECT" app/src/main core/data/src/main` → vazio; `SessionExecution.kt:44-56` ◆ | Um produtor encontrado |

### 5.4 Domínio: carga, calibração, prescrição

| ID | Alegação | Nível | Onde verificar | O que derrubaria |
|---|---|---|---|---|
| C-20 ◆ | `LoadActivity` **não tem sport, inclinação nem elevação** — só data/duração/FCm/pace/início. O mapeamento no app descarta o sport antes do motor. TRIMP (se FC válida) → rTSS (pace bruto como "normalizado") → sRPE; **NGP não é calculado em lugar nenhum** (só citado no doc) | M | `TrainingLoadEngine.kt:11-22` ◆; `TrainingSignals.kt:62-70`; `TrainingLoadCalculator.kt:37-44` | Campo de modalidade no `LoadActivity` |
| C-21 | `SPORTS_SCIENCE.md:186-190` (§6.2) promete "Treadmill: pace da esteira + inclinação informada; sem GPS" — o comportamento implementado é o bullet de quem não tem elevação: **pace bruto para todos** | M | Doc §6.2 × C-20 | NGP implementado |
| C-22 ◆ | Calibração aceita esteira nos dois caminhos: `CalibrationCandidateDetector` tem `ELIGIBLE_SPORTS={RUNNING,TREADMILL}` (com guardas: 25–35 min, ≥1 km, HR 100–230, ≥60% cobertura, spread ≤30 bpm, gap ≤120 s, ≤56d); Tier B (`recentEffortActivities`) filtra só FC+pace+56d — **sem filtro de esporte e sem checagem de pausa**; e consome `ActivitySummary` (sem samples, via `CalibrationViewModel`), logo a checagem de pausa é **estruturalmente impossível** nesse caminho, não só ausente | M | `CalibrationCandidateDetector.kt:35-44`; `app/.../ui/calibration/CalibrationForm.kt:108-140` ◆; `app/.../ui/calibration/CalibrationViewModel.kt:69`; `CalibrationCalculator.kt:186-251` | Filtro de esporte em Tier B |
| C-23 | Consequência (I, **não medida** — rebaixada pela revisão): TT de esteira plana (sem resistência do ar/terreno) **tende a** gerar pace de limiar rápido demais para a rua; TT inclinado, lento demais (conservador). Tier B escolhe o esforço **mais rápido** — direção do viés demonstrada no código; magnitude não medida no repo | I | `CalibrationCalculator.kt:214-233` (seleção fastest) + C-02 (inclinação não registrada) | Registro de inclinação usado na seleção |
| C-24 ◆ | A única prescrição modalizada é **texto no rationale**: `treadmillQualityHint` anexa a **toda** sessão de qualidade do plano principal (qualquer `QualityKind`, inclusive `HILLS`) quando `treadmillAccess=true`: "inclinação de 5% a 10% em esforço 8 de 10 **ou** X–Y km/h com inclinação de 1%" — duas inclinações na mesma frase; a velocidade só converte a zona **T** (1,00–1,03× limiar), nunca o ritmo I dos intervalos | M | `WeeklyPlanGenerator.kt:1477,1486-1503` ◆; `zones/PaceZoneCalculator.kt:29-30` | Hint por kind / conversão I |
| C-25 ◆ | `PrescriptionTargets` não tem campo de velocidade/inclinação. Na rotina diária e no `WorkoutRecommender`, `R-PLAN-08` só aparece com calor `HOT` ("A esteira também é válida hoje"); em dia ameno, a instrução de esteira do dia é só o texto herdado do plano | M | `PrescriptionTargets.kt:28-39` (sem match `treadmill` ◆); `DailyPrescriptionEngine.kt:528-536,607`; `WorkoutRecommender.kt:129-141,259-270` | Alvo estruturado de esteira |
| C-26 | `SessionComparison` **nunca lê `sport`**; julga pace executado contra a faixa outdoor ±10% (duração/distância) e RPE ±1. Executar a dica de inclinação 5–10% em RPE 8 tende a veredito de pace `BELOW` mesmo acertando o estímulo; pace médio de intervalado (aquecimento+recuperações) também tende a `BELOW` contra alvo de bloco | M/I | `grep sport SessionComparison.kt` → vazio ◆; `SessionComparison.kt:136-140,217-251` | Modalidade no veredito |
| C-27 | `ActivityInsightsCalculator` é cego à modalidade: mudança de velocidade do cinto e pausas de troca leem como "segunda metade caiu"; deriva ≥+5% cita "calor, desidratação ou fadiga" **também indoor** | M | `insights/ActivityInsightsCalculator.kt:46-47,72-73,138-145` | Sport como entrada |
| C-28 | `RunSplitCalculator` é a peça genuinamente capaz em esteira: laps ≥98% da distância vencem; senão integra samples por **velocidade primeiro**, GPS só como fallback; reescala ao total se drift ≤25%. Risco (qualificado na revisão): repetições <1 km não aparecem em splits de km **só no fallback por samples** — com laps cobrindo ≥98% elas aparecem como laps; rampa do cinto "smeared" pelo trapézio é inferência plausível, não medida | M | `RunSplitCalculator.kt:49-62,85-89,126-134,191-212`; `RunSplitCalculatorTest.kt:67-90` | — |
| C-29 ◆ | Tendências: recordes (`PersonalRecords`) **agrupam** RUNNING+TREADMILL — corrida plana de esteira ≥3 km pode virar "melhor pace" | M | `ActivityTrendsCalculator.kt:149-169` ◆ | Separação por esporte nos PRs |
| C-30 | Auto-conclusão de prova aceita esteira: mesma data local, 90–110% da distância, candidata única → conclui o evento de prova de rua (com undo/recusa). Decisão de equivalência registrada como convenção de produto, não como alegação fisiológica | M | `RaceAutoCompletionRule.kt:47-58,83-107`; `SPORTS_SCIENCE.md:704` (`R-RACE-01`) | Exclusão de TREADMILL na regra |

### 5.5 UI: como informar que foi esteira

| ID | Alegação | Nível | Onde verificar | O que derrubaria |
|---|---|---|---|---|
| C-31 | Existem **três conceitos desconectados**: (1) `AthleteProfile.treadmillAccess` ("tenho acesso", durável, editável no onboarding/perfil); (2) override do dia "Vou correr na esteira" (`SharedPreferences`, só para suprimir calor do forecast); (3) `Sport.TREADMILL` do arquivo (só o parser declara). Nenhum alimenta os outros | M | `AthleteProfile.kt:120-121`; `OnboardingScreen.kt:638-650`; `TreadmillHeatOverrideStore.kt:9-38` ◆ | Log gravando a escolha do dia na execução |
| C-32 ◆ | O override do dia é **frágil**: botão só aparece com forecast `HOT` + sem check-in salvo + `treadmillAccess=true` + plano não-descanso; check-in diz a palavra final (inclusive suprimir o alívio se o autorreporte foi "calor"); escolha **expira na virada do dia** e nunca chega a `SessionExecution`/`Activity` | M | `TodayViewModel.kt:439-446,463,691-694`; `HeatSignal.kt:101-119`; ADR 0080 §2.3 | Persistência da modalidade no dia |
| C-33 | **Não há correcção pós-import**: nenhuma UI/use-case muda `sport` de uma atividade salva (menu do detalhe = excluir). Parser errado (ex.: GPX sem `<type>`, watch em modo rua correndo indoor) rotula "Corrida" para sempre — rótulo, prompt e Coach herdam o erro (carga/volume não mudam, pois tudo aceita RUNNING∪TREADMILL) | M | `ActivityDetailScreen.kt:497-523`; `ActivityRepository.kt:60-89` (API sem update de sport); `ImportedRunPromptDialog.kt:158-201` | Um "foi esteira?" em qualquer tela |
| C-34 | "Fiz sem registro" (manual) só tem duração+RPE: **sem modalidade, sem distância**. Esteira sem relógio/arquivo só pode ser registrada como adesão muda | M | `TodayScreen.kt:2611,2724-2761`; `SessionExecution.kt:44-56,74-79` ◆ | Campo de modalidade no diálogo |
| C-35 | Mapa/story/arte são gated por **presença de GPS**, não por esporte: esteira sem GPS e rua sem GPS (fixture sanitizada) recebem o mesmo tratamento; esteira com GPS espúrio ganharia rota. Copy da arte fala "ícone de corrida" até para esteira | M | `ActivityDetailScreen.kt:365-387,798-810,824`; `ActivityRoute.kt:38-50`; `StoryPlanCalculator.kt:137-164` | Gate por `sport == TREADMILL` |
| C-36 | Health Connect de exercício **não é lido**: `HealthConnectDailySource` pede/lê só sono/RHR/HRV/SpO2. `ExerciseSession` (FR-007, ciclo 2) não aparece em nenhum `.kt`. O HC nem tem tipo "esteira" distinto (`EXERCISE_TYPE_RUNNING`; modalidade teria de vir de `title/notes`/ausência de rota — inferência) | M/P | `HealthConnectDailySource.kt:61-66,102-127`; `AGENTS` docs `ARCHITECTURE.md:119`, `PRODUCT.md:74`; Context7/Android docs (Anexo B) | Leitura de `ExerciseSessionRecord` no código |

### 5.6 Ciência externa (resumo; detalhes no §6)

| ID | Alegação | Nível | Fonte | O que derrubaria |
|---|---|---|---|---|
| C-37 | A "regra do 1%" (Jones & Doust 1996: 1% de inclinação ≈ custo outdoor) valeu para **9 homens treinados em velocidades rápidas** (≈5:42–3:20/km); em velocidades lentas, 0% já bastava no próprio estudo | P | Jones & Doust, *J Sports Sci* 1996 (PMID 8887211) | — (fato histórico; o uso universal é a extrapolação) |
| C-38 | Meta-análises recentes **contestam** a universalidade: Miller et al. 2019 (**34 estudos**, n=468 — corrigido na revisão; a v0.1 dizia "53 cruzados", número herdado de citação secundária) achou VO₂/FC submáximos comparáveis (com ressalvas de sinal por velocidade); Shahidi et al. 2026 (n=12 treinados, pista 400 m) achou custo energético outdoor **maior mesmo a 1%**, divergindo perto do VT2 | P | Miller 2019 (PMID 30847825); Shahidi et al., *PLoS ONE* 2026 (Anexo B) | Réplica com a população do usuário 0 |
| C-39 | Biomecânica de esteira motorizada × rua: **largamente comparável** (33 estudos, n=494); diferenças sagitais no contato (ângulo pé-solo, flexão de joelho, deslocamento vertical) em evidência **baixa/muito baixa** (GRADE) | P | Van Hooren et al., *Sports Med* 2020 (PMC7069922) | — |
| C-40 | Sem fluxo de ar, a esteira **acumula calor** (sem convecção do avanço); com ventilador dedicado o efeito cai, sem ele a FC deriva mais — "esteira = sem ajuste de calor" é falso em ginásio quente/parado. **Contexto Q1 mitiga:** academia do usuário 0 tem ar-condicionado e ventiladores são comuns (relato do usuário); magnitude em ginásio climatizado não medida e não relida integralmente na revisão — princípio mantido, universalização removida | P | Revisões de termorregulação (Périard 2021); UTCI/wind studies (Anexo B) | Medição local (FC dériva esteira×rua no mesmo treino) |

---

## 6. Ciência: o que muda de fato entre rua e esteira

Síntese honesta para não inventar regra: a literatura sustenta **diferenças pequenas e dependentes de contexto**, não um fator de conversão único de pace. Recomendações abaixo são **insumos para decisão** (§8/§10), não regras novas.

### 6.1 Custo energético e a regra do 1%

- O mecanismo clássico é a **resistência do ar**: na rua o corpo se move através do ar (custo ∝ ~v³); na esteira o ar está parado e o cinto devolve a perna de apoio. Jones & Doust (1996) estimaram que ~1% de inclinação compensava esse custo em corredores treinados rápidos — daí a regra popular. Velocidades do estudo, para situar o leitor: 2,92–5,0 m/s (**10,5–18,0 km/h ≈ 5:43–3:20/km**); o usuário 0 (~10 km/h) está na **borda inferior** dessa faixa, onde o próprio estudo achava 0% suficiente — mais um motivo para não tratar 1% como identidade.
- Desde então: Miller et al. (2019) não encontrou diferença submáxima consistente até ~16 km/h nas métricas clássicas (VO₂ por tempo, lactato); Shahidi et al. (2026), com métricas por distância (custo de transporte, custo energético) ancoradas em limiares ventilatórios, encontrou a rua **mais cara mesmo a 1%**, com a divergência crescendo perto do VT2 — justamente a faixa da qualidade.
- **Leitura para o MeuCoach (I):** para o usuário 0 (≈6:00/km de prova, ~10 km/h), velocidades de qualidade ficam na borda onde a regra já era fraca. Um fator fixo ("esteira 1% = rua") seria **precisão falsa**. A doutrina vigente do projeto já aponta a saída: fácil/longo liderado por FC/RPE com pace de referência; qualidade com pace do bloco **e** FC como guarda-corpo (`R-ZONE-01 v2`). Esteira reforça, não enfraquece, essa hierarquia — desde que o veredito pós-treino não puna o pace de cinto inclinado (C-26).

### 6.2 Biomecânica

- Van Hooren et al. (2020): parâmetros espaçotemporais, cinética e atividade muscular são **em sua maioria comparáveis**; diferenças pontuais no plano sagital ao contato e menor força propulsiva de pico, com GRADE baixo/muito baixo — não sustentam "esteira não transfere".
- Ressalvas práticas (I): cinto desacelera no contato e reacelera na saída (variabilidade intra-passada dependente do motor); superfície e familiarização variam; **não há descida** na esteira (estímulo excêntrico de quadríceps da descida não existe) nem curvas/terreno irregular — especificidade incompleta para prova de rua com subidas/descidas. Nada disso impede usar esteira para o estímulo metabólico de qualidade; impede tratar pace de esteira como **medição equivalente** de pace de rua para calibração/PRs (C-23, C-29).

### 6.3 Calor: o paradoxo

- Na rua em Natal, calor+umidade pedem o ajuste `R-PLAN-07` (+3%, `LIMITED`). Na esteira, some o calor do ambiente **e** some o vento relativo do avanço: sem ventilador, a troca convectiva cai e a temperatura central sobe mais rápido na mesma velocidade.
- O código atual acerta **metade**: o clima da cidade não representa a esteira (supressão do forecast está certa, ADR 0080), mas "esteira escolida ⇒ zero preocupação térmica" é falso como princípio (C-40) — com a ressalva contextual de Q1: academia climatizada/ventilada mitiga o efeito, sem medi-lo. O autorreporte "está muito calor?" continua sendo a autoridade — inclusive, ironicamente, quando ele foi dito olhando para a rua e o treino foi indoor.

### 6.4 Especificidade do intervalado (o caso de uso central)

**A favor da esteira para qualidade (P/S, coerente com a prática):**

- Pace cravado sem deriva de GPS, semáforo, curva ou vento — o cinto **impõe** o ritmo; para quem não tem pista, é a única pista precisa disponível (o próprio `SPORTS_SCIENCE.md:619` já prescreve "5×3 min Z4 na esteira" ao usuário 0).
- Inclinação controlável por fração de % — subidas repetíveis sem rua (mas ver C-24: a dica atual mistura dois regimes).
- Segurança: sem trânsito, sem interrupção no meio da repetição, calor controlável por ventilação do ambiente.

**Contra / custos (devem aparecer no produto, sem virar proibição):**

- **Rampa do cinto:** repetição de 30–60 s (fartlek/strides/subidas de 45 s do catálogo) gasta fração grande do tempo acelerando/desacelerando; "tempo na velocidade-alvo" ≠ tempo prescrito (C-28). Pausar o cinto para trocar velocidade infla o elapsed e dilui pace médio (C-10) e carga por média (abaixo).
- **FC atrasa:** em reps curtas a FC nem estabiliza (o motor já trata intervalo I com Z5 como piso, §8.4 do SPORTS_SCIENCE) — na esteira isso convive com o atraso extra da rampa. Pace/RPE são os guias; FC é guarda-corpo atrasado.
- **Habilidade de pacing:** quem sempre corre com o cinto impondo o ritmo pode perder a capacidade de regular o próprio pace na prova. Mitigação de produto (I): manter ao menos parte da qualidade na rua quando possível — é especificidade, não moralismo.
- **Carga por média subestima intervalo — nas duas modalidades:** TRIMP/rTSS/sRPE do motor usam FC/pace **médios da sessão** (`LoadActivity` sem laps/samples, C-20). Intervalado com recuperações tem pico metabólico maior que a média sugere (o termo quadrático do rTSS sobre a média achata os picos). Este achado **não é específico de esteira**, mas é mais visível nela porque é onde o intervalado acontece.
- **Conforto/adesão:** ambiente monótono, sem fluxo visual; para longões é custo real (o usuário 0 historicamente usa esteira curta/Z1, `SPORTS_SCIENCE.md:607,617`).

### 6.5 O que a ciência NÃO autoriza afirmar

- ❌ "Pace de esteira a 1% ≡ pace de rua" como identidade (C-37/C-38).
- ❌ "Esteira não conta / conta menos" como regra de volume: volume e carga por FC transferem bem o suficiente para equiparação de **dose** (C-39); o problema é **medição de pace** para calibração/PR, não a dose.
- ❌ Fator de conversão único (ex.: "+30 s/km na esteira") — nenhuma fonte primária sustenta um número universal; seria inventar número, violando o princípio nº 1 do projeto.
- ❌ Diagnóstico de "já está adaptado" por repetir pace de esteira e de rua: paralelismo de pace ≠ equivalência fisiológica medida.

### 6.6 Tradução recomendada para o domínio (proposta, §8)

1. **Dose conta igual; medição de pace não.** Volume/carga via FC (TRIMP) e tempo: equivalentes entre modalidades. Pace de esteira para calibração (VTOT/LTHR por pace), PRs e veredito de execução: **declarar a modalidade** e, no mínimo, não misturar sem aviso.
2. **Qualidade na esteira prescreve por modalidade conhecida**: com `treadmillAccess` e sessão de qualidade, a rota primária é **velocidade de cinto por zona com UMA inclinação declarada** (hoje a frase mistura 5–10% c/ RPE 8 e 1% c/ velocidade-T, C-24) **ou** RPE 8 com faixa de inclinação — nunca os dois regimes somados, e convertendo também o ritmo I quando o kind é `INTERVALS`.
3. **Intervalado na esteira ganha instrução de rampa**: antecipar a troca de velocidade nos últimos segundos da recuperação (copy), em vez de fingir troca instantânea.

---

## 7. Tensões e contradições encontradas

| # | Tensão | Lados | Gravidade |
|---|---|---|---|
| T1 | §6.2 promete NGP/esteira+inclinação; o código usa pace bruto para todos e descarta o sport antes do motor | `SPORTS_SCIENCE.md:186-190` × C-20/C-21 | **Alta** — doc é fonte de verdade (§ inicial do SPORTS_SCIENCE); ou o código está errado ou o doc promete futuro |
| T2 | A frase da dica mistura inclinação 5–10% (RPE 8) com velocidade-T a 1%; aplicar velocidade-T a 5–10% superestima muito a intensidade; em `HILLS` a inclinação soma com o estímulo | `WeeklyPlanGenerator.kt:1486-1503` × catálogo de kinds | **Alta** — risco de prescrição incoerente ao usuário |
| T3 | `R-PLAN-08` no catálogo diz "esteira válida no calor" (`LIMITED`), mas o plano semanal cita a regra em qualidade **mesmo em dia ameno** sempre que há acesso | `SPORTS_SCIENCE.md:694` × `WeeklyPlanGenerator.kt:676-684` | Média — ou o catálogo está estreito ou o uso está largo |
| T4 | Override "vou correr na esteira" não persiste: check-in `HOT` salvo volta a aplicar ajuste outdoor mesmo se o treino for indoor; escolha some na virada do dia | ADR 0080 §2.3 × C-32 | Média — decisão consciente documentada, mas perde a modalidade real do treino |
| T5 | "Esteira ≡ rua" é o axioma de fato (PR, calibração, auto-conclusão de prova, volume, revisão) sem nunca ter sido decidido como regra científica com força declarada | C-22,C-29,C-30 × §13 do SPORTS_SCIENCE (sem regra de equivalência) | **Alta** — equivalência implícita não auditada |
| T6 | Dedup pune a divergência de rótulo entre formatos: a mesma sessão pode virar duas atividades (FIT esteira + GPX rua) e dobrar volume/carga | C-18 × fluxo real de exportação Zepp (FIT+GPX) | **Alta** — erro silencioso de dose |
| T7 | Cadência ×2 pressupõe strides/min "porque Zepp"; device que já reporta SPM dobra por engano; FIT ainda tem três comportamentos (sessão/sample/lap) | C-08 × KDocs dos três parsers | Média |
| T8 | Elevação 0.0 fabricada de altitude constante (TCX/GPX) finge terreno plano medido onde houve ausência | C-16 × princípio "ausência é `null`" | Baixa |

---

## 8. Plano proposto (fatias — nenhuma implementada)

> Ordem sugerida por dependência, não por tamanho. Cada fatia exige ADR próprio quando mudar ciência/arquitetura (protocolo do projeto, `AGENTS.md` §10).

### F0 — Decisão de ciência (docs-only, antes de código)

- Escrever em `SPORTS_SCIENCE.md` a regra de equivalência modal: o que conta igual (dose/FC/volume) × o que não mistura (pace para calibração/PR/veredito), com força `LIMITED` e evidências C-37..C-40.
- Resolver T1/T3 no texto (corrigir §6.2 ou marcar explicitamente como futuro) e T2 desambiguando a dica (um regime por vez).

### F1 — Modelo: modalidade declarada e origem

- Adotar fonte única de modalidade por atividade com **proveniência**: `PARSER` (sub_sport/atributo), `USER` (correção), `UNKNOWN`. Opções em aberto (§10): reusar `sport+subSport` com novo campo `modalitySource`, ou enum `OUTDOOR/INDOOR_TREADMILL/UNKNOWN` separado de `sport`.
- Campo opcional de inclinação (agregado): para Zepp ela só pode nascer de declaração no MeuCoach (proveniência `USER`, §10/Q1); promoção de dev field (C-11) ficaria para ecossistemas que comprovadamente emitam grade — nenhum confirmado hoje.
- `movingTimeSec` já existe: F1 inclui fazê-lo chegar ao motor — **só FIT o preenche de verdade**; em TCX/GPX ele é cópia de `duration` (C-13/C-14, achado novo da revisão), portanto deve ser tratado como **ausente** nesses formatos, nunca como medição, sob pena de trocar um `null` honesto por número inventado.

### F2 — Parsers e dedup

- TCX `Sport="Treadmill"` com teste (hoje zero cobertura, §5.3/M4 é outdoor).
- GPX sem `<type>`: parar de afirmar `RUNNING` — `OTHER`/desconhecido com warning, ou manter default **declarado** como heurística com proveniência fraca (decisão F0).
- Dedup (T6): tratar `RUNNING≈TREADMILL` como **equivalentes para casamento** (sem apagar a modalidade do preferido) — ou exigir `subSport` compatível quando presente. **Duas camadas** (achado novo da revisão): o filtro por `sport` está no DAO (`ActivityRepository.findCandidates(sport=...)`, `ActivityRepository.kt:185-189`) **e** no comparador (`ActivityDeduplicator.kt:62-68`); corrigir só o comparador não basta — o candidato nem chega até ele.
- Zepp/FIT: confirmar no arquivo privado do usuário 0 (localmente, nunca commitado) como pausas aparecem (speed 0 vs gap vs timer events) e o comportamento da rampa — experimento E-3. Inclinação em arquivo Zepp: descartada por relato do usuário (§10/Q1), não perseguir.

### F3 — UI: declarar e corrigir

- Detalhe da atividade: "Rua / Esteira" editável (corrige C-33) gravando proveniência `USER`.
- Prompt de importação: pergunta de modalidade só quando o parser não sabe (GPX sem tipo, `OTHER`).
- "Fiz sem registro": campo modalidade (sem distância — não inventar pace, C-34).
- Override do dia: ao concluir o treino, a intenção vira registro (execução carrega modalidade) em vez de expirar em `SharedPreferences` (C-32). Check-in `HOT` continua autoridade para o **ajuste**, mas não apaga o fato "foi esteira".

### F4 — Domínio

- `LoadActivity` ganha modalidade (e `movingTimeSec`): rTSS continua pace bruto **declarado**, ou ganha NGP só quando houver inclinação confiável — nunca inventada.
- Calibração: esforço de esteira não alimenta pace de limiar/VDOT sem aviso; opções: excluir, ou manter com confiança rebaixada + copy "estimado em esteira" (§10 Q3).
- `SessionComparison`/insights: veredito por modalidade (rota RPE/inclinação não pune pace de cinto; insight de deriva não cita calor indoor sem contexto).
- Tendências/PRs separados por modalidade; auto-conclusão de prova (`R-RACE-01`) decide explicitamente se esteira conclui prova de rua (§10 Q4).
- Hint de qualidade por `QualityKind`: converter T **e** I para km/h de cinto a uma inclinação única declarada; `HILLS` na esteira vira inclinação nomeada, não "subida" abstrata; copy de rampa (§6.4).

### F5 — Health Connect (FR-007, ciclo 2 — já backlog)

- Ler `ExerciseSessionRecord` + `Speed/Distance/HR` na janela (padrão Google, Anexo B), deduplicar com arquivos (`HEALTH_CONNECT` já tem prioridade 2 na dedup, C-18).
- Modalidade no HC: sem tipo esteira — tratar `RUNNING` sem rota como `UNKNOWN` (nunca afirmar esteira), salvo `title/notes` explícitos de forma conservadora.
- Pré-requisito: validar no aparelho o que Zepp escreve em HC (experimento E-5) — hoje é **desconhecido**, não promessa.

### Testes/fixtures mínimos por fatia

- F2: TCX esteira sintético; GPX sem tipo; dedup FIT-TREADMILL×GPX-RUNNING mesma sessão; pausa (gap e speed-0) nos três parsers; cadência já-em-SPM.
- F3/F4: golden de calibração mista rua+esteira; comparação executada em esteira inclinada; PR separado por modalidade.
- FIT real de esteira **com pausas e troca de velocidade** (sanitizado) — hoje as 2 fixtures de esteira são recuperação/caminhada contínua, sem intervalo.

---

## 9. Vereditos do auditor — preenchido em 11/12/2026

Fonte: `docs/archive/REVISAO_AUDITORIA_ESTEIRA.md` (auditor independente, mesmo repo/HEAD). Resumo conferido e correções 1–12 aplicadas nesta v0.2 — com uma divergência parcial registrada abaixo (item 11).

| Alegação | Veredito | Evidência do auditor |
|---|---|---|
| C-01..C-14 | CONFIRMADO | Enum/modelo lidos; parser FIT/TCX/GPX relidos linha a linha; comandos do Anexo A reproduzidos (BUILD SUCCESSFUL) |
| C-15 | **PARCIAL** | Mecânica certa, detalhe errado: TCX/GPX pulam o segmento (omissão); só o `RunSplitCalculator` superestima o gap. Desmembrado nesta v0.2 |
| C-16..C-21 | CONFIRMADO | Elevação 0.0 fabricada; (0,0) preservado; `LoadActivity` sem sport; doc §6.2 × código |
| C-22 | **PARCIAL** | Conteúdo confirmado; caminho citado errado nesta v0.2 corrigido (`app/.../CalibrationForm.kt` + `CalibrationViewModel.kt:69`); Tier B sem samples ⇒ pausa impossível por construção |
| C-23 | **PARCIAL** | Inferência plausível não medida; verbo rebaixado para "tende a" nesta v0.2 |
| C-24..C-27 | CONFIRMADO | Hint ambíguo (T2) relido; caminho do `PaceZoneCalculator` corrigido para `zones/`; insights sem sport |
| C-28 | **PARCIAL** | Qualificador de laps adicionado nesta v0.2 (reps <1 km só somem no fallback por samples) |
| C-29..C-37 | CONFIRMADO | PRs agrupados; auto-prova com esteira; UI/HC; Jones 1996 (9 homens, 2,92–5,0 m/s) |
| C-38 | **PARCIAL** | **N=34 estudos (n=468), não 53** — erro factual da v0.1 corrigido (fonte primária Springer/PubMed); resto fiel |
| C-39 | CONFIRMADO | Van Hooren: 33 estudos, n=494, GRADE low/very low |
| C-40 | **PARCIAL** | Mecanismo ok; contexto Q1 (AC/ventiladores) mitiga; sem medida local. Universalização removida nesta v0.2 |
| T1..T8 | Todas confirmadas | Altas: T1, T2, T5, T6 |

**Veredito geral do auditor: `APROVADO COM RESSALVAS`** — 30 CONFIRMADO, 7 PARCIAL (C-15, C-22, C-23, C-28, C-38, C-40 + M1), 0 REFUTADO de mecanismo. Correções obrigatórias §5 (12 itens) aplicadas na v0.2, **exceto divergência parcial no item 11**: o revisor pediu incluir `app` no escopo do E-1, mas o Anexo A já dizia `grep -rn "treadmillAccess" core app` — mantido como estava (o revisor provavelmente leu outra linha). Achados novos incorporados: dedup em duas camadas (DAO+comparador), `movingTimeSec` fictício em TCX/GPX, Tier B sem samples por construção.

> Próximo passo liberado por esta revisão: ADR (F0) com as decisões Q3=(c) e Q4=(b) e a regra de equivalência (§6.6), já com F0/F1/F2 dimensionados conforme §6 da revisão.

---

## 10. Perguntas ao usuário 0 — respondidas em 11/12/2026

> Registro literal das respostas do usuário 0 (11/12/2026), com formatação apenas. A "leitura para o ADR" ao final de cada item é inferência minha (I), separada da resposta.

- **Q1 (dispositivo/fonte):** "Temos que levar em consideração várias esteiras do mercado de academias, pois o usuário pode ser aluno da Smart Fit, Selfit etc. A que eu uso é uma Matrix T600X e a velocidade e distância, quando estou na esteira, é sempre baseada na esteira."
  - "Sempre inicio o treino no relógio em modo esteira específico."
  - "A velocidade que uso para me basear na hora do treino é a da esteira, mas nos dados finais acaba sendo o do relógio, pois não tenho como alterar isso direto no relógio. No relógio só consigo dizer qual foi a distância percorrida na esteira."
  - "Todo treino de esteira o relógio mostra o quanto ele marcou, mas deixa eu alterar se estiver divergindo da esteira."
  - "Para mim tem ar-condicionado e acredito que na maioria das academias hoje em dia tem, pelo menos, ventiladores."
  - **Inclinação (adendo do usuário 0, 11/12/2026):** "O Zepp não tem nenhum campo onde eu possa indicar a inclinação da esteira."
  - *Leitura (I):* o total de distância pode ser corrigido no relógio após o treino, mas o histórico de velocidade por amostra continua sendo o do acelerômetro do relógio — é exatamente o desvio que o reescalonamento ≤25% do `RunSplitCalculator` (C-28) absorve. E "várias esteiras de academia" significa que nenhuma precisão de cinto pode ser presumida pelo app: a modalidade e a confiança têm de vir da declaração/observação, não do hardware. **Consequência direta do adendo:** para usuários Zepp, inclinação jamais virá do arquivo (não há onde declará-la na origem) — se o app quiser esse dado, ele só pode nascer de declaração **no próprio MeuCoach** (F1/F3, proveniência `USER`), nunca de promoção de dev field (C-11 vale, no máximo, para outros ecossistemas que o emitam).
- **Q2 (uso real):** "Particularmente, troco as velocidades em movimento. O relógio está com auto-pause desligado, tenho que apertar o botão lateral para pausar. Contínuo (sem lap manual)."
  - *Leitura (I):* pausas no arquivo tendem a aparecer como timer parado (botão) ou speed ~0 nas trocas correndo — nenhuma das duas formas é modelada hoje (C-09/C-15); sem lap manual, os splits dependem de laps automáticos do relógio ou da integração por velocidade.
- **Q3 (calibração):** **(c)** — "Prefiro separar, deixar o pace de rua só para corrida na rua."
  - *Leitura (I):* decisão de produto contrária ao comportamento atual (C-22: esteira alimenta Tier B e o prefill). Vira regra candidata do ADR (F0/F4): esforço de esteira não calibra pace de rua.
- **Q4 (prova):** **(b)** — só com confirmação do usuário.
  - *Leitura (I):* muda a auto-conclusão de prova para atividades de esteira (C-30): manter a oferta, exigir aceite explícito em vez de concluir sozinha.
- **Q5 (regime da dica):** **(c)** — depende do treino. Exemplo relatado (treino de 10/12/2026): o motor recomendou tiros curtos de 20 s com RPE 9/10; a configuração dele na esteira foi inclinação 0,5, velocidade 7,8 nos momentos leves e 12,5 nos tiros de 20 s.
  - *Leitura (I):* a tradução para velocidade de cinto é **manual, feita pelo atleta** — o app prescreve a estrutura (20 s fortes por RPE) e não entrega os km/h de cinto por bloco. Isso reforça F4 (converter por `QualityKind`, com uma inclinação declarada) e confirma T2 como problema real, não teórico.
- **Q6 (prioridade):** "O que me incomoda é não poder diferenciar o que foi rua de esteira e não saber se isso é relevante para a evolução ou até mesmo para a geração de treino do motor. Eu não sei, por exemplo, se o treino que o motor gerou para eu fazer na rua seria o mesmo que ele geraria se eu indicasse que iria fazer na esteira."
  - *Leitura (I):* a fricção nº 1 é **declarabilidade + transparência do efeito**, não a importação. A resposta de produto precisa deixar visível onde a modalidade muda algo (calibração, veredito, dica de qualidade/calor) e onde não muda (volume/carga por FC) — exatamente a regra de equivalência de F0 (§6.6).

> Inclinação no Zepp: **encerrada por relato do usuário 0** — não há campo de declaração na origem (adendo Q1 acima). O experimento E-3 continua útil para pausas/rampa/dev fields em geral, mas não para esperar inclinação de arquivos Zepp; para outros dispositivos, a existência de grade emitida segue não verificada.

---

## 11. Protocolo para o auditor (outro modelo)

Copie e adapte:

```text
Você é o auditor independente da docs/archive/AUDITORIA_ESTEIRA.md (HEAD 101517af).
Não confie no ledger §5: reproduza cada comando do Anexo A, releia os arquivos:números
citados e tente REFUTAR cada alegação. Para C-37..C-40, abra as fontes do Anexo B e
confirme população/velocidade/contexto antes de aceitar a síntese do §6.
Dê veredito por alegação no §9 (CONFIRMADO/PARCIAL/REFUTADO/NÃO VERIFICÁVEL/
DESATUALIZADO/IMPOPULAR), julgue T1..T8, e liste correções obrigatórias antes de
qualquer ADR/código. Não implemente nada, não edite SCIENCE/DATA_MODEL, não use
dados reais de saúde. Experimentos com fixture privada são locais e nunca commitados.
```

---

## Anexo A — Comandos reproduzíveis (executados nesta auditoria, salvo indicação)

```bash
git rev-parse HEAD                                        # M1 → 101517af…
./gradlew :core:domain:test --tests "*FitParserRealFixturesTest*" \
  --tests "*FitParserSyntheticTest*" --tests "*RunSplitCalculatorTest*" \
  --tests "*CalibrationCandidateDetectorTest*"          # M2 → BUILD SUCCESSFUL
grep -o 'Sport="[^"]*"' fixtures/tcx/*.tcx               # M4 → todos Running
ls fixtures/fit fixtures/gpx                            # M3/M5
grep -rn "treadmill\|esteira" core/model core/domain/src/main --include=*.kt -i
grep -rn "grade\|incline\|gradient" core/model core/domain/src/main core/data/src/main -i
grep -n "sport" core/domain/src/main/kotlin/com/meucoach/core/domain/feedback/SessionComparison.kt
grep -rn "ExerciseSessionRecord" --include=*.kt .        # C-36 → vazio (só docs)
```

**Experimentos para o auditor (não executados aqui):**

- **E-1** `grep -rn "treadmillAccess" core app --include=*.kt` e conferir cada consumidor contra C-31.
- **E-2** Importar (teste JVM) um GPX sintético de esteira **sem** `<type>` e um TCX `Sport="Treadmill"`: confirmar C-13/C-14 e a dedup C-18 com o FIT correspondente.
- **E-3 (local, usuário 0)** Inspecionar um FIT privado de intervalado em esteira com `fitdecode` (instalar fora do repo): sub_sport, dev fields (inclinação?), forma das pausas, speed por sample na rampa. Nada disso entra no git.
- **E-4** Teste de propriedade mental: sessão intervalada 5×3 min com 2 min de trote — calcular rTSS pela média (C-20) × rTSS por trecho a partir dos samples; quantificar a subestimativa.
- **E-5 (aparelho)** Verificar o que o Zepp escreve no Health Connect após uma corrida de esteira (tipo, distância, rota?) — decide F5.
- **E-6** `pip install fitdecode` (ambiente isolado) e despejar as 4 fixtures FIT commitadas: sport/sub_sport/distância/dev fields — confere M3 sem depender do parser do projeto.

## Anexo B — Fontes externas (acesso 11/12/2026)

| # | Fonte | Tipo | Usada em |
|---|---|---|---|
| 1 | Jones AM, Doust JH. *A 1% treadmill grade most accurately reflects the energetic cost of outdoor running.* J Sports Sci 1996. PMID 8887211 | P | C-37, §6.1 |
| 2 | Miller JR et al. *Systematic review/meta-analysis: physiological/perceptual/performance, treadmill vs overground.* Sports Med 2019;49:763-782 (**34 estudos, n=468**). PMID 30847825 | P | C-38, §6.1 |
| 3 | Shahidi SH et al. *Overground running incurs a higher energetic cost than treadmill running at a 1% grade.* PLoS ONE 21(8):e0355988, 2026 (n=12 treinados; pista 400 m × esteira a 1%, 8–15 km/h) | P | C-38, §6.1 |
| 4 | Van Hooren B et al. *Is motorized treadmill running biomechanically comparable to overground running?* Sports Med 2020;50:785–813 (33 estudos, n=494, PMC7069922) | P | C-39, §6.2 |
| 5 | Périard JD et al. *Exercise under heat stress: thermoregulation, hydration, performance, and aging.* Physiol Rev 2021 (convecção/evaporação; exercício sem fluxo de ar) | P | C-40, §6.3 |
| 6 | Android Developers — Health Connect workouts/ExerciseSession (via Context7, 11/12/2026): `ExerciseSessionRecord` central; FC/distância/velocidade lidos na janela da sessão; sem tipo "esteira" | P | C-36, F5 |
| 7 | Garmin FIT SDK (cookbook/protocol) — `session.sport/sub_sport`, `record.distance/enhanced_speed` | P | C-05..C-07 (conferência de campos) |
| 8 | Amazfit/Garmin manuais de suporte — distância indoor por acelerômetro; "distance calibration" pós-treino; precisão mejora após corridas outdoor | S | §5.2 contexto (não sustenta regra) |

> Fontes S (8) aparecem só para explicar o comportamento típico do relógio (a distância de esteira **nasce** de acelerômetro/cinto, com calibração manual pós-treino no Zepp). O app não recebe esse pedigree: para ele, a distância do FIT é um número sem carimbo de origem — é exatamente essa a lacuna que F1/F2 atacam.
