# PROGRESS.md — Diário de progresso

**Atualizado:** 30/12/2026 (Higiene pós-skills: flakes diagnosticados pela `kotlin-concurrency-and-flow` — lost-update não-atômico em `StoryStudioController.updateState` (lock serializando ler-transformar-atribuir) e janela de cleanup do `CoachLivreChatController` que descartava em silêncio a pergunta após o anexo (envio liberado com resposta terminal cancelando só o cleanup); dispatcher por teste no `CoachLivreChatViewModelTest`. Revisão `litert-lm` do Coach Livre local: closes de sessão sob cancelamento sem vazar a speaker (tolerância por sessão — o `withContext(NonCancellable)` travou o flake e foi removido), `close()` do engine fora da Main (`suspend`), sem `close()` após `initialize` falho; +1 `@Test` (total **6020**), stress serial 8/8 e 3/3 nas classes, `check` completo verde; antes: T-12 concluída: copy **persistida** do motor reescrita via brazilian-humanizer por equipe (DeepSeek+2×Ember `#max`) — `WeeklyPlanGenerator`/`DailyPrescriptionEngine`/`WeeklyPlanQuality`/`QualityGate`/`SessionLibrary`/`WorkoutStructure`/`PlanReplanner`/`PlanUpgrade` sem `VDOT`/`taper`/`pace`/`micro-dose`/`bloco`/`motor`/`carga objetiva` nem auto-comentários “o app não inventa…”, bumps `weekly-plan-v23`+`daily-prescription-v16` (ADR 0071 §2.7), duplicatas em `TrainingPlanRepository`/`ReplanUi`/`WeekDayPreferenceSheet` alinhadas, docs `ARCHITECTURE`/`DATA_MODEL`/`GLOSSARY`/`COMMUNICATION`/`SPORTS_SCIENCE` sincronizados; goldens `per-horizon`/`plan-upgrade`/`per-quality` válidos sem edição e `verifyRoborazzi` completo verde sem regravar; total **6019** inalterado; `check`+`spotlessCheck`+`assembleDebug` verdes; antes: Hoje remove linha de horário habitual; antes: Hoje: removida a linha “Seu horário habitual: 20h” do cabeçalho (decisão do usuário 0 após análise via skill — rótulo sem “de treino” e sem consequência; o horário continua no Perfil e ancorando lembretes/clima, ADR 0070 intacto), −2 `@Test` (**total 6019**), focados e goldens verdes sem regravar; antes: Brazilian Humanizer adotado (`.opencode/skills/brazilian-humanizer/`, AGENTS §11A) e aplicado a toda a copy ao usuário não persistida por equipe delegada — 2× Muse Ember 1.1 `#max` + DeepSeek V4.1 Flash 1214 `#max` (auditoria em 3 frentes + edição em 3 frentes disjuntas, sem Gradle paralelo): `strings.xml` S1–S12 (parágrafo de 57 palavras quebrado, “Quem decide o treino”, sem auto-comentário “não invento”), UI hardcoded sem jargão de dev onde o gate ADR 0071 não olhava (`CoachOffline`/`DataManagement`/`Profile` sem “motor”, “nesta versão” no lugar de “neste build”, sem “switch legado/erro tipado/fallback”, Calibração “treino forte”/“sem prova recente”, `ModalitySelector` só “ritmo”, Arte “faixa escura”, Tendências sem “pace/proxy”), labels/notificações do Coach e lembretes/importação em voz ativa 1ª pessoa, domínio não persistido sem lista negra (`CoachGuards`, `LoadCalibration` “aumento em calibração” + golden, “Treino forte a confirmar”, insights/briefing derivados), cláusulas de voz anti-resíduo nos speakers do Coach Livre (`VERSION`/`CLOUD_VERSION` 1→2, fingerprint `30eb77bb…`, D-01/D-02/D-03 intactos; orçamento local `SPEAKER_SYSTEM_MAX` 700→820 com `RECENT_TURNS_MAX` 700→600, soma 4.090 ≤ 4.096), consentimento DP-16 v2 (“pelo servidor do Coach”); +2 `@Test` de gate (`ContentVocabularyUiTest`: modality + calibration form clean), total **6021**; 28 goldens regravados em 9 classes após inspeção dos compares; focados de domínio/contrato/data/app (762), `check` completo (1 flake alheio `ActivityDetailViewModelTest` mapa, verde isolado), `verifyRoborazzi` das 9 classes, `spotlessCheck`, proxy e `assembleDebug` verdes; pendente fatia própria T-12 (copy persistida do motor com bumps `weekly-plan-v23`/`daily-prescription-v16`) e redeploy do proxy para a `CLOUD_SYSTEM` nova; antes: Fechamento das pendências baratas da auditoria do Perfil — piso de data no repositório de prova, normalização do `TargetTimeInput`, snapshot único de Saúde nos chamadores restantes, `TargetTimeField` no DS 0112 — +10 `@Test` (total 6019), `check`/`spotlessCheck`/`assembleDebug`/`verifyRoborazziDebug`/`check_docs` verdes; antes: Auditoria crítica da tela Perfil em 6 fases — 5 especialistas + red-team com DeepSeek V4.1 Flash 1214 `#max` e Muse Ember 1.1 `#max`, sem acessibilidade — e implementação completa: F1 prova×replanejamento com `RACE_CHANGED`/checkpoint de contexto de prova (Room 37, ADRs 0030/0031 emendados); F2 foto em rascunho atômico, EXIF, downsample e avatar em IO; F3 persona fictícia centralizada nos goldens/fixtures; F4 estado/performance/lembretes (métricas/planos reativos, cálculo fora da Main, saúde nula/erro honesto, lembrete com resume/canal); F5 UI/DS/copy (editar no cabeçalho, confirmações, validação por campo, componentes do DS, lembretes dinâmicos, navegação do Guia, navigationBars); F6 regressão + gate/`cycle-error`; +89 `@Test` (total 6009), `check`/`spotlessCheck`/`assembleDebug`/`verifyRoborazziDebug`/`check_docs` verdes; antes: Auditoria crítica da tela Coach com 4 especialistas (UI/UX, Arquitetura/Performance, Dados/Privacidade e Testes; Muse Ember 1.1 #max e DeepSeek V4.1 Flash 1214 #max, sem acessibilidade) + implementação dos achados P0/P1 de baixo risco e do scroll estilo WhatsApp: abertura no fim da conversa (âncora instantânea + follower por layout + release/re-engage), confirmação única de “Apagar conversa” inclusive pela ajuda, envio/retry sem corrida nem sobrescrever parcial, falha de persistência do `YOU` aborta inferência, reset revoga DP-16 e volta a LOCAL, roteador respeita switch “Coach offline” no caminho LOCAL, logs estruturais (allowlist/classe), memoização de linhas/markdown/seções e ícones `accentText` no claro; +12 `@Test` (total 5.920), 3 goldens do Coach Livre regravados após inspeção, focados/`spotlessCheck`/`check_docs` verdes; pendências de ADR/contrato registradas na sessão; antes: Hoje/Plano da semana: estrelas de aderência visíveis no modo compacto dos dias DONE, sem expandir “Ver semana”, com nota no nó mesclado; teste de UI ajustado, sem novo `@Test` (5.908); antes: Correções de Corridas/nota de aderência: snackbar de importação com duração finita e cores do tema; nota consistente entre Hoje/importação/semana/detalhe via insights `R-ACT-01` e fallback de RPE da atividade, e detalhe só celebra com estrelas; +5 `@Test` (5.908); antes: Celebração da nota de aderência no guiado, na importação global e no link do detalhe (ADR 0111 §2.5: guiado elegível, manual declarado segue sem nota), +10 `@Test` (5.903) só em focados das áreas — suíte completa/check ficam para a rodada única pós-merge; antes: Passos do treino V2 — Fatia F5 (guiado): passos por distância marcados como estimados (`timedSteps` + codecs + nota no player), sem GPS; antes: Passos do treino V2 — Fatia F4 (briefing/UI): metadado de distância/pace nos cards, TalkBack estendida e total de distância no resumo quando computável; antes: Passos do treino V2 — Fatia F3 (templates PEAK): `withRacePace` converte o bloco race-pace para distância com estimativa quando há previsão (fallback por duração sem ela); antes: Passos do treino V2 — Fatia F2 (pace por bloco): `blockPaces`/`warmupPace`/`cooldownPace` nos alvos do limiar do dia, heat uma vez, codec aditivo e engine v15; antes: Permissões parciais do Health Connect — emenda ao ADR 0105 implementada com a equipe (item 2 pós-auditoria Saúde): leitura/salvamento do subconjunto concedido nos fluxos diário e de exercício, watermark parado enquanto parcial (backfill ao conceder), mensagens por rótulo e card de corridas sincronizando com leitura parcial; total real 5.875 `@Test` na árvore (inclui WIP concorrente ADR 0113); antes: Auditoria Saúde — reauditoria completa 29/12 (5 especialistas; 0 achados corrigidos desde 28/12, código da Saúde intocado pelo ADR 0112) + implementação das Fatias 1–4 com a mesma equipe: sync/dados sem trava permanente nem ressurreição pós-reset, gate honesto, domínio com baselines fora da janela avaliada e pisos de n, sono por noite, CSV pt-BR honesto, estado reativo/limitado e UI DS 0112; 5.843 `@Test`, 23 goldens regravados e verificados (7 Saúde + 16 Hoje após inspeção do compare), `check`/`assembleDebug`/`spotlessCheck`/`check_docs` verdes ao final; antes: Passos do treino V2 — Fatia F1 (schema): blocos por distância exclusivos no domínio + JSON v2 compatível, `fittedTo` sem cortar metros; antes: Passos do treino V2 — ADR 0113 proposto: blocos por distância só em race-pace/PEAK, pace por bloco do limiar calibrado, guiado por tempo estimado sem GPS; decisões D1–D3 aprovadas pelo usuário 0, implementação aguarda aceite formal; antes: Onda de UI + ADR 0112: Hoje com prontidão em primeiro plano/check-in pendente no topo e Treino de hoje enxuto sem prontidão; Aderência ao plano redesenhada; Story da corrida com sheet dark em camadas claras; Tendências/Comparar com segmented control e chips novos; botões globais `McActionShape` 16 dp; +10 `@Test` (total 5.769), 143 goldens regravados + 1 novo, `check`/`assembleDebug`/`verifyRoborazziDebug`/`spotlessCheck`/`check_docs` verdes; detalhes na primeira sessão abaixo); antes: Close-out pós-integrações: `check` + `spotlessCheck` + `assembleDebug` verdes na árvore limpa (226 tarefas), detekt zerado com a extração de helpers de `volumeSummary`; validação plena/suíte completa confirmada como verde pelo usuário 0 em 29/12/2026 (“todos os testes já foram rodados e todos deram verdes”); antes: Nota de aderência — Fatias 0–5 (ADR 0111): domínio + `GradeWorkoutUseCase` + UI (detalhe/Hoje/celebração/semana) + `workoutGrade` no Coach Livre, +55 `@Test` sobre a base 5.553 (ver TESTING 1.130); antes: Auditoria Tendências — Fatia 5b (UX do Comparar): resumo escaneável estruturado (`SummaryRowUi`/`summaryRows` no `PeriodComparisonNotes`/`PeriodComparisonFormat`, `ComparisonSummaryCard` com linhas tabulares/`DeltaPill`/`compare-summary-row`, empilhamento em `largeText`, fallback preservado, `summaryLines` removido), notas só quando incompletas (`coverageNote` `String?`, `totalsFootnote` sem variação sobre mês fechado, `sampleNote` intacto), seletor compacto (`PeriodSlotCard` 72 dp/padding 12×10) e `PartialNoteCard` fora dele, metodologia na ajuda e parágrafos genéricos removidos dos cards; +4 `@Test` (total canônico real **5.704**: app 3.119, core:domain 1.905, core:data 450, core:model 84, core:coach-contract 30, proxy 116), 64 focados verdes, `spotlessCheck` verde, 12 goldens `period-comparison-*` regravados após inspeção visual e zero drift fora do Comparar; sem commit/acessibilidade/domínio/schema/motor/rede/ADR; validação plena pendente; antes: 28/12/2026 (Auditoria Tendências — Fatia 6 (determinismo, cobertura e goldens): `TrendsViewModelTest` com relógio/fuso fixos (`FIXED_TODAY=2026-10-30`, `FIXED_INSTANT=2026-10-30T12:00:00Z`, `America/Sao_Paulo`), zero `LocalDate.now`/`Instant.now`/`ZoneId.systemDefault`/`FakeTimeProvider()`, ViewModels cancelados/`joinAll` antes de `database.close()` e `awaitState` com `withTimeout(5s)`; `PeriodComparisonViewModelTest` com mesmo cleanup/timeout preservando 9 testes/74 asserts; +30 `@Test` na fatia (total canônico real **5.700**: app 3.115, core:domain 1.905, core:data 450, core:model 84, core:coach-contract 30, proxy 116) — Comparar tela +13 e formatador +7, Revisão +3, 5 goldens novos (`period-comparison-volume-light`, `period-comparison-intensity-light`, `trends-empty-dark`, `trends-empty-light`, `trends-no-load-dark`), navegação real `TrendsComparisonNavigationTest` +1; 104 focados verdes, 222 PNGs com zero drift, `verifyRoborazziDebug` dos 4 suítes verde, regressão 5a 66 verdes; `ROADMAP` 1.190, `TESTING` 1.128; sem produção/schema/motor/rede/ADR; antes: Modelo Pôster na Arte — ADR 0110 implementado: `ArtTemplate.POSTER` aditivo (ordem `TOP..POSTER`, default `TOP`), `StoryPlan.deviceName`/`StoryPlanInvariants.deviceName` propagados/trimados, codec v5 sem campo novo, `ArtLayoutSpec.POSTER_*`/`ArtLayoutEngine`/`PosterArtLayout.kt` (fatores 1,00/0,88/0,64, tipografia 46/600/+0,10 em etc.), `artTextPaint` isolado (`storyTextPaint` intacto), rota bare de 12 px sem casca/glow/marcadores, ícone sem casca 0,68/máx. 220, fallback wordmark `MEUCOACH` 72/800, rodapé logo 90×fator + dispositivo 30/500 com `watch` 28/gap 20, `ArtContrast(bareRoute)` nos extremos do checkerboard, paridade da foto viva (pin/HUD como antes; `PreparedFrame` sem parâmetro `device` extra), pill “Pôster” + preset atômico editável `GEIST`/`WHITE`/`CORAL`/scrim `OFF`; goldens 3 novos + 1 regravado (demais arte/foto viva byte-idênticos); focados de domínio/app (131 testes em 9 classes) + UI + Roborazzi de arte/foto viva (40 testes) + `:app:assembleDebug` + `:core:domain:check` (Kover/detekt/FIT 90,91% 590/649) verdes; `:app:detekt` sem achados da fatia (falha só por 3 achados concorrentes/pré-existentes fora dela: `PeriodComparisonFormat`, `TrendsPresentation`, `WeeklyReviewAssembler`); `spotlessCheck` verde nos arquivos da fatia (inclusive `PosterArtLayout.kt`; `spotlessKotlinCheck` global só acusa `TrendsViewModelTest.kt`, WIP concorrente); total real 5.670 `@Test` (`check_docs.py`, inclui WIP concorrente); `check` completo, `verifyRoborazziDebug` completo, `koverVerify` do app e validação em aparelho pendentes; docs `ADR 0110`, `DESIGN_SYSTEM` 2.24, `DECISIONS` 2.47, `ROADMAP` 1.189 (P3-14), `TESTING` 1.127; antes: Auditoria Tendências — Fatia 5a (hierarquia, estados, volume/adesão/heatmap): heatmap cobre exatamente `consistencyDays` dias terminando hoje (não mais alinhado à segunda) e `daysSinceLastRun` usa todo o histórico `<= today`; `volumeSummary` exclui a semana atual de média/melhor (`semanas fechadas`); novo `planCompletion` preserva 0% no gráfico e texto explícito de semanas zeradas; UI com cabeçalho “Sua evolução”, nova ordem/estados (carga vazia inline, revisão oculta sem carga, vazio geral com `FirstRunTipCard` + check-in, “Suas melhores marcas · até hoje”), `PlanCompletionCard` “Sessões concluídas” e heatmap por semana calendário; +16 `@Test` (total real 5.670), 9 goldens regravados, Comparar 10/10 zero drift; antes: Corridas/Detalhe — Fase 5/PER-02: emissão progressiva do detalhe (hero antes das projeções) e carga paralela; Auditoria Tendências — Fatia 4 (Comparar honesto + fatiamento da tela): `PeriodComparisonNumberFormat`/`PeriodComparisonNotes` separam número e notas do formatador, direção tipada derivada do valor arredondado (`directionFromText` removido), pill/caption do hero parcial em taxas por semana (`"+62% por semana"`/`"+4,5 km/semana"`), deltas de totais parciais suprimidos, "Distância por semana" com unidade `km/semana`, preset `SINCE_START` rotulado "1º mês × atual"; regressão de 200% do hero empilhado em `largeText`; `TrendsScreen.kt` 1.586→279 linhas com cards em `Trends*Cards.kt`/`TrendsReadinessCard.kt` e `TrendsPresentation.kt` puro; +15 `@Test`, total real 5.625, 92/92 focados, 4 PNGs do Comparar regravados, goldens de Tendências/Revisão sem drift; antes: Passos do treino — Fatia 4 (integração): seção PASSO A PASSO do briefing usa `WorkoutStepsCards` com subtítulo de total/etapas e tags preservadas, +2 goldens do briefing estruturado; antes: Passos do treino — Fatia 3 (componente): `WorkoutStepsCards` em `ui/common` sobre os descritores do domínio — cards INSET não clicáveis por etapa, repetição em ciclo `Na/Nb` com trilho vertical, TalkBack mesclado `heading` por card, +4 testes de componente e 2 goldens dark/light revisados; antes: Passos do treino — Fatia 2 (briefing): `stepDescriptors` aditivo no `SessionBriefing` (invariante espelhado ao de `steps`, paridade de texto travada no `init`) preenchido pelo `SessionBriefingEngine` da mesma estrutura, `totalStepsDurationSec` nulo sem estrutura, +4 `@Test` no domínio, sem bump de `engineVersion`; antes: Auditoria Tendências — Fatia 3b (erro/retry + prontidão única): `TrendsUiState` com `readinessHistory`/`errorMessage` (prontidão de 14 dias off-main em `PersistedTrainingSignals`, perfil nulo → vazia); `ReadinessHistoryViewModel`/teste removidos (cenários migrados para `TrendsViewModelTest`), `TrendsScreen` lê `state.readinessHistory`; erro/retry no padrão do Hoje (`retryTick`/`flatMapLatest`/`onEach { lastGood }` `@Volatile`/`catch` antes do `stateIn`, copy não técnica, `retry()` limpa) nos dois ViewModels; TOCTOU do Comparar corrigido (`update` sobre `selection` + `@Volatile lastAvailableMonths`); UI `McErrorState` com tags `trends-error-card`/`trends-error-retry` e `compare-error-card`/`compare-error-retry`; 85 testes nas 4 classes, +11 líquidos em `app` (5.580→5.591 `@Test`), 19 goldens sem drift; antes: Passos do treino — Fatia 1 (domínio): projeção estruturada `WorkoutStepDescriptor(s)` via `WorkoutStructure.stepDescriptors()` — folhas + grupo de repetição com ciclo trabalho/recuperação, paridade com `steps()`/`timedSteps()`, total por `totalDurationSecOrNull()` (`null` sem estrutura), +13 `@Test` (5.567→5.580), `:core:domain:check` verde; antes: Auditoria Tendências — Fatia 3a (reatividade/performance): `SampleBlobDao.getForActivities`/`ActivityRepository.openSamples` em lote; `TrainingPlanDao`/`TrainingPlanRepository.getWeeks` em transação e `observeWeeks` reativo; `WeeklyReviewAssembler` sem releituras (insumos observados); `TrendsViewModel` reativo com base/cálculo off-main e período sem refazer base; `ReadinessHistoryViewModel` com janelas via `observeSince`/`flatMapLatest`; `PeriodComparisonCalculator.summarizeMonths` em passada única e cálculo off-main; +14 `@Test` (5.553→5.567), goldens sem drift; antes: Corridas/Detalhe — Fase 5/PER-06: progresso da foto viva isolado em StateFlow próprio consumido no Studio; Fase 5/PER-09: invariantes do StoryPlan reutilizados no Studio, +4 @Test; Auditoria Tendências — Fatia 2 (fidelidade de domínio/UI): Atividades só `RUNNING`/`TREADMILL` com distância ausente ≠ 0 e ritmos separados por modalidade; revisão semanal com `WeeklyIntensity.sessions`/`PlanSessionEligibility`, `NO_ALERTS` só com adesão+saúde+intensidade cobertas e `WeeklyReviewFormat` sem zeros fabricados; prontidão histórica sem dia só-SpO2; comparar períodos com taxa semanal só confiável e ano nos rótulos; UI Tendências honesta por modalidade com piso de 3 corridas; +30 na fatia (5.553 `@Test` no working tree), 2 goldens regravados; antes: Auditoria Tendências — Fatia 1 (ACWR/TSB): `AcwrStatus`/`LoadSnapshot.acwrStatus()` no domínio e card de ACWR por status + TSB neutro no PMC em Tendências (fidelidade ao ADR 0046/`R-LOAD-03`), +17 `@Test` (5.502→5.519), 3 goldens regravados; antes: Integração com a `dev` (auditoria Corridas/Detalhe Room v36 + Hoje consolidada) concluída; ADR 0105 + emenda de aparelho na branch `feat/adr-0103-atletas-que-ja-treiam`: dedup HC×arquivo pela evidência do Zepp + guard de fragmentos <60s; 5.502 `@Test`, suíte completa verde na rodada final; validação no S24U concluída — re-sync fundiu 12 alternates, recuperou 8 HC de outubro, duplicatas+fragmento removidos por soft-delete assistido (37 visíveis verificadas); antes: ADR 0105 na branch `feat/adr-0103-atletas-que-ja-treiam`: corridas do Health Connect — adapter/mapper/sync/guard/UI opt-in; 4.938 `@Test` — **suíte completa pendente de memória** (guard do plugin bloqueou com 224 MiB disponíveis; focados de `core:data` + VM/tela verdes, daemon encerrado); antes: ADR 0104 fatia A na branch `feat/adr-0103-atletas-que-ja-treiam`: import ZIP expandido no staging, 4.915 `@Test`, `check`/`spotlessCheck` verdes com 1,5 GiB disponíveis; branch com push para o remoto como backup; antes: ADR 0103 fatias 1–3 na worktree dedicada `seed-historico-importado`: fatia 3 = caps por sessão escalados por base demonstrada com filler honesto (`weekly-plan-v22`), 4.908 `@Test`, `check`/`spotlessCheck`/`assembleDebug`/`check_docs` verdes após janela de memória (disponível 1,5 GiB); antes: ADR 0103 fatias 1–2 na worktree dedicada `seed-historico-importado`: fatia 2 = onboarding “já treino” Via A sem schema — seed de disponibilidade/longão, Tier A da última prova, sugestão de nível; 4.904 `@Test`, `check`/`spotlessCheck`/`check_docs` verdes; antes: ADR 0103 fatia 1: seed de volume do histórico importado em worktree dedicada `seed-historico-importado` sobre a base CP-07 — `R-PLAN-17`, `weekly-plan-v21`, +13 `@Test` (4.888), `check`/`spotlessCheck`/`check_docs` verdes; antes: CP-07: guardião determinístico D-03 puro `CoachGroundingGuard` em `core:domain` com normalização de equivalências (pace relógio↔s/km↔min/km, sono h/min↔min, km↔m, tempo h:mm:ss/h:mm/min↔s, FC/bpm, check-in frações↔percentual, RPE, vírgula/ponto, arredondamento só com marcador explícito, faixas que envolvem valor lastreado), datas via fatos/pergunta/âncoras do snapshot, `null`≠0, falha/truncamento nunca financiam além do trecho, resumo nunca fato, didáticos/conselhos/contas livres, relatório estrutural só de classes/contagens e `toString` sem texto/valores; `CloudGroundingFacts.contextDates` opcional validado; `CoachLivreGroundingTurn` integra ao `DeepSeekCoachLivreEngine` antes de qualquer `Generating`/`TextDelta`/`Done` com buffer P0-1, **reparo de 1 tentativa** no protocolo fechado (`messages`: base+passback+assistant anterior+instrução curta determinística), contando +1 rodada/request e respeitando budget/deadline compartilhados/4 rodadas/8 chamadas, sem executar tools no reparo nem reparo recursivo; divergência persistente → supressão por frase + fecho determinístico `SUPPRESSION_CLOSING` (vazio → `Error(INFERENCE)` sem texto/parcial/`Done`); trace/fatos/factsTruncated/usage preservados/acumulados, proveniência real do modelo do reparo; logs só estruturais (`guard=approved|needs_repair|repaired|needs_repair_after_repair|suppressed|empty_after_suppression`, `repair=attempt|skipped|failed`) sem payload; meta de falsos positivos **pré-registrada ≤5%** dos limpos com qualquer supressão (corpus sintético limpo 14/14 aprovado; eval real mede no CP-08; não afrouxar depois); +32 `@Test` canônicos (4.843→**4.875**, `core:domain` 1.745→1.767, `app` 2.490→2.500; demais inalterados), focado verde, `:core:domain:check` Kover/detekt/FIT 93,01%, `check` 1m37s (226 tarefas) após flake pré-existente `CoachLivreChatViewModelTest` provado isolado, `spotlessCheck`/assembleDebug/verifyRoborazzi 208 goldens bytes-idênticos e `check_docs` OK; sem proxy/contrato/`core:data`/schema/motor/`SPORTS_SCIENCE`/`install.sh`/UI/dependência/debug, sem chamada de nuvem; default continua LOCAL; nada commitado; antes: CP-06a: contexto/cache no caminho pago — `CloudContextBudget`/`CloudContextPlanner` documentam a taxa declarada 3,5 chars/token vs smoke CP-01 (A 65,27%/B 80,20% de cache hit; taxa exata NÃO VERIFICÁVEL sem `usage`/chars por request no CP-08) e mantêm defaults 32k/1.200/500/8 validados e configuráveis; plano sem snapshot no histórico, snapshot sem nome só no fim, prefixo estável byte-reprodutível, corte oldest-first, pergunta nunca cortada, resumo `CHAT_SUMMARY` contexto-nunca-fato e orientação determinística `get_chat_history` com contagens quando `historyDropped>0`; `estimateRequestPromptTokens`/`fitsInBudget` puros para o loop; `DeepSeekCoachLivreEngine` reconstrói cada rodada como plano base + passback verbatim, aplica o budget em todas as rodadas (overflow de passback → `CONTEXT_OVERFLOW` sem rede), mantém fatos truncados e loga `usage` real (`promptTokens`/`completionTokens`/`cacheHitTokens`/`cacheMissTokens`/`totalTokens`/latência) só estruturalmente como evidência de cache por `prompt_cache_hit_tokens`/`miss` medidos, sem payload; +16 `@Test` canônicos (4.827→**4.843**, `core:domain` 1.736→1.745, `app` 2.483→2.490; demais inalterados), goldens 208 inalterados; TDD vermelho 2s, focado verde 11s (flake alheio `CoachLivreChatViewModelTest` provado isolado em 1m04s), detekt/spotlessCheck 5s/`:app:assembleDebug` 11s/`check` 3m21s (226 tarefas) e `check_docs` OK; sem proxy/contrato/`core:data`/schema/motor/`SPORTS_SCIENCE`/`install.sh`/UI/dependência/debug, sem chamada de nuvem; nada commitado; antes: CP-05b: UI “Motor do Coach” em Dados e serviços, consentimento/ativação DP-16 versionado e badge nuvem — `CoachLivreCloudConsentStore`/`SharedPreferencesCoachLivreCloudConsentStore` (`meucoach_coach_livre_cloud_consent`, `consentVersion`/`acceptedConsentVersion`/`activated` v1, default desligado, ausência/divergência/tipo corrompido → desligado, sem payload/log, sem Room) com `CoachLivreCloudConsentActivation` plugado em `CoachModule` no lugar de `Disabled`; `CoachLivreCloudConfig` (só booleano proxy configurado); UI `Coach` com opções Automático/Preferir no aparelho, default persistido LOCAL, consentimento DP-16 em diálogo com texto completo/versão (aceitar grava consentimento + AUTO; recusar mantém; revogar volta a LOCAL e bloqueia; sem proxy explica estado honesto; fallback/erro tipado/determinísticos explicados; 48 dp/200%/dark-light/TalkBack), `CoachOfflineViewModel`/`CoachOfflineScreen` recebendo stores/estado/ações; copy neutra do Coach (`Conversa livre`/`PREPARING`/`EMPTY_HINT`/ajuda/erro) e entrada de Dados/Perfil sem prometer só aparelho; badge externo `CoachExternalModelLabels` (`deepseek-flash`→DeepSeek, `deepseek-v4-pro`→DeepSeek V4 Pro) independente de `CoachModelCatalog`; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados (ajuste mínimo de copy do build false registrado); +34 `@Test` canônicos (4.793→**4.827**, `app` 2.449→2.483; demais módulos inalterados) e goldens 207→208 (9 regravados + 1 novo, revisão visual registrada); focado verde, `verifyRoborazziDebug --tests "*ScreenshotTest"` 1m28s, `check` final 2m17s e rodada final 1m53s (226 tarefas; rodada anterior falhou só pelo flake alheio `MetricsImportViewModelTest`, provado isolado em 11s), `spotlessCheck` 6s, `:app:assembleDebug` 21s, `:app:detekt` verde, `check_docs` OK; sem proxy/contrato/domínio/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência/debug, sem chamada de nuvem; nada commitado; antes: CP-05a: roteamento AUTO/LOCAL sem UI com default LOCAL — `CoachLivreRoutingStore`/`SharedPreferencesCoachLivreRoutingStore` versionado (`local`/`auto`, default LOCAL, corrompido/versão divergente → LOCAL, sem Room), sonda `CoachModelLocalAvailabilityProbe` (`AVAILABLE`/`MODEL_ABSENT`/`DISABLED`/`UNKNOWN`, sem warmUp/inferência/rede) e `RoutingCoachLivreEngine` atrás de `CoachLivreAnswerEngine` (LOCAL nunca constrói/chama nuvem; AUTO só com preferência persistida + ativação DP-16 + proxy configurado; fallback nuvem→local só antes do primeiro `TextDelta`/Done e só em `MODEL_UNAVAILABLE`/`TIMEOUT`/`INFERENCE`, nunca em `CONTEXT_OVERFLOW`/`BUSY`/`Cancelled`; deadline compartilhado 60s dividido em fatia nuvem nomeada de 30s e restante para o local; sonda indisponível = erro tipado honesto sem inferência condenada; cancelamento repassa ao motor ativo e interrompe fallback; `Done` com proveniência real; logs estruturais sem payload); `CoachModule` fornece o roteador como `CoachLivreAnswerEngine` com engine nuvem lazy; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados até CP-09 (só estado de UI em `CoachOfflineViewModel`, não governa o novo roteamento); +35 `@Test` canônicos (4.758→**4.793**, `app` 2.414→2.449; demais módulos inalterados); focado (`--rerun-tasks`) 1m16s, `spotlessCheck`/`:app:assembleDebug` 23s, `:app:detekt` verde, `check` 2m51s (226 tarefas), `check_docs` OK; sem proxy/contrato/domínio/schema/motor/UI/`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e goldens 207 inalterados; nada commitado; antes: CP-04b: streaming NDJSON incremental no cliente + buffer do turno final na engine DeepSeek — `CoachLivreCloudClient.send(..., onEvent)`/`DeepSeekLivreClient` expõem cada `text_delta|tool_calls|done|error` validado em ordem linha a linha em `Dispatchers.IO` (`BufferedReader.readLine()`, `HttpURLConnection`+`org.json`, sem dep nova; linhas vazias/`\r\n`/TCP fatiado sem perder caractere; campo/tipo fora do contrato, `reasoning_content`, linha malformada ou `done` ausente = `PROTOCOL` sem evento/log/texto; timeouts/deadline/cancelamento cooperativo/erros HTTP/IO/parse sem corpo/token/prompt/args; `done` com usage/model/finish_reason); `DeepSeekCoachLivreEngine` acumula `text_delta` do turno final em memória sem emitir `Generating`/`TextDelta`/`Done`, chama `CoachLivreFinalTurnGate` com texto completo + `CloudGroundingFacts` no `stop` e só após aprovação emite `Generating` → `TextDelta`s determinísticos em fronteira de palavra (limite 12 chars, surrogate-safe) → um único `Done` (proveniência `proxy` + model real do `done`, trace D-11, `factsTruncated`); texto de rodada de tool só compõe `assistant.content` do passback; erro/parse/timeout/finish_reason anormal/cancelamento no meio do streaming (final ou tool) vira `Error`/`Cancelled` sem `TextDelta`/`Done`/parcial; seam suprimindo para vazio vira erro tipado; controller/ViewModel sem mudança de produção com regressão de deltas pós-buffer no `partialText`, cancel/erro sem persistir `COACH`/trace, `Done` persistido uma vez com proveniência do evento e retry reutilizando a pergunta sem novo `YOU`; engine/cliente continuam fora do DI/controller/UI (default LOCAL preservado; wiring tests); +12 `@Test` canônicos (4.746→**4.758**, `app` 2.402→2.414; demais módulos inalterados); TDD vermelho 5s, focado (`--rerun-tasks`) 1m16s, `:app:detekt`/`spotlessCheck`/`:app:assembleDebug` (8s) verdes, `check` final 3m02s (226 tarefas) verde após duas rodadas com flaky alheio sob carga provado isolado (`TodayViewModelPersistTest` 14s, `DataManagementViewModelTest` 10s/par 1m27s), `check_docs`/`git diff --check` verdes; sem proxy/contrato/domínio/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e goldens 207 inalterados; sem commit; antes: CP-04a2: cliente HTTP do app `DeepSeekLivreClient` (`HttpURLConnection` + `org.json`, request canônico só `messages`, leitura NDJSON estrita com `usage`/`model`/`finish_reason`, timeouts/deadline/cancelamento/token fora de erros/logs) e `DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` com loop nativo de function calling em rodadas únicas: `CloudContextPlanner`/`CoachToolArguments`/`CoachPassback` verbatim, `CoachDataGateway` read-only em ordem determinística, chamadas inválidas/desconhecidas contam no limite e voltam erro estruturado só com campos/ferramenta, tetos 8 chamadas/4 rodadas+resposta final/deadline compartilhado incluindo HTTP, `CoachTracePolicy` D-11, `factsTruncated`, seam nomeado `CoachLivreFinalTurnGate` (pass-through, CP-07 pluga o guardião) com um único `TextDelta` pós-buffer e `Done.provenance = proxy + model do done`; `CoachLivreResultRenderer` extraído do engine local sem mudar comportamento; erros mapeados para `CoachLivreErrorKind` existente (enum não estendido; status 408/504/timeout→TIMEOUT, cancelado→Cancelled, config vazia→MODEL_UNAVAILABLE, demais→INFERENCE); engine/cliente NÃO ligados ao DI/controller/ViewModel/UI (default LOCAL preservado; wiring test); +38 `@Test` canônicos (4.708→**4.746**, `app` 2.364→2.402); focado/`check` (3m19s)/`spotlessCheck`/`assembleDebug`/`check_docs` verdes; sem proxy/contrato/domínio/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência nem chamada de nuvem; nada commitado; antes: CP-04a1: interface `CoachLivreAnswerEngine` extraída com `Done` carregando `CoachProvenance` real do motor que respondeu, `CoachLivreEngine` local implementando-a sem mudar comportamento, controller/ViewModel/DI dependendo da interface e persistindo `event.provenance` (sem derivação fixa); +3 `@Test` canônicos (4.705→**4.708**, `app` 2.361→2.364); `check`/`spotlessCheck`/`assembleDebug`/`check_docs` verdes; sem proxy/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência nem chamada de nuvem; nada commitado; antes: CP-03: rota `POST /api/v1/coach/livre/chat` implementada em `infra/coach-proxy` — streaming NDJSON reutilizando o protocolo fechado, DeepSeek-only, auth `X-Coach-Token`, validação estrita/denylist/limites derivados do contexto 32k+tools+envelope, corpo upstream pinado pelo servidor, timeouts de inatividade/total por request, rate limit por rodada+`Retry-After`, parser SSE/usage/finish_reason, cancelamento propagado, teto DP-20/budget/logs estruturais sem payload e envs documentadas; correção de um `}` excedente no `done` do `CoachLivreCloudProtocol` (JSON inválido sob parser estrito) com assert no teste existente; +49 `@Test` no proxy (67→116; **4.656→4.705** canônicos); `./gradlew -p infra/coach-proxy test --no-parallel --rerun-tasks` verde em 7s, `:core:coach-contract:check` verde, `spotlessCheck`/`check_docs`/`git diff --check` verdes; sem app/schema/motor/`SPORTS_SCIENCE`/dependência, sem chamada paga, deploy/smoke seguem CP-08; nada commitado; antes: CP-02: após o go do usuário 0 “pode avançar com os achados atuais” com o smoke parcial do CP-01 — alvo B nativo em loop único, `deepseek-flash` non-thinking explícito, schema completo das 15 tools sem `strict`, digest, contexto 32k calibrável — contrato puro concluído em `core:coach-contract` + `core:domain`: `CoachLivrePrompts.CLOUD_SYSTEM`/`CLOUD_VERSION`, `CoachLivreTools.cloudToolsJson()` com JSON Schema completo das 15 tools (`additionalProperties:false`, sem `strict`), `CloudContextPlanner`/`CloudContextBudget` calibráveis (snapshot sem nome só no fim, histórico cortado do mais antigo, resumo contexto-nunca-fato, pergunta nunca cortada), `CloudMessages`/`CloudMessageJson`/`CloudPassback` (assistant `tool_calls` verbatim, um `tool` por chamada, `arguments` byte-a-byte), protocolo NDJSON fechado (`text_delta|tool_calls|done|error` com usage/finish_reason/error code) e formato de fatos `CloudFact`/`CloudGroundingFacts` para o guardião CP-07; +25 `@Test` canônicos (4.631→4.656; `core:coach-contract` 21→30, `core:domain` 1.720→1.736; `app` 2.361, `core:data` 387, `core:model` 75, proxy 67 inalterados); `:core:coach-contract:check`/`:core:domain:check` (Kover/detekt/FIT 93,01%), `spotlessCheck`, proxy 67 testes e `check spotlessCheck :app:assembleDebug` (2m38s) verdes; nenhuma rota/produção/schema/motor/`SPORTS_SCIENCE`/dependência tocada; nenhuma chamada paga nesta fatia; CP-03 não iniciado; nada commitado; antes: CP-01 gate com smoke pago parcial (4 cenários × A+B, custo real US$ 0,007620312) e go/no-go aceito; CP-01 gate com usuário 0 autorizando teto de **US$ 0,30**, exportou `DEEPSEEK_API_KEY` no ambiente da máquina e pediu “só o básico”; rodado **smoke pago opt-in** em 4 cenários sintéticos `S1,N2,N7,N10` × braços A+B, 1 run — 8 execuções, 0 erros, custo real **US$ 0,007620312**, BUILD SUCCESSFUL em 1m43s; A 3 clean/1 failed com 1 falha crítica `invented_personal`, B 4 clean/0 crítica; tool calling 3/3 e 0 inválidas/desconhecidas/escrita nos dois; cache hit real 65,27% (A) e 80,20% (B); latência/TTFT p50/p95 §6.1; protocolo pré-registrado completo (62 cenários + âncora ≥2 runs + rubrica n=40) **não** executado — gates §9.2 completos **NÃO AVALIADOS**, nenhum default promovido, gate aberto e CP-02+ bloqueado; nada commitado; antes: CP-01 gate bloqueado sem chave; CP-01 harness HTTP debug-only/opt-in do spike DeepSeek criado em `app/src/debug` + `app/src/testDebug`, sem tocar produção: corpus sintético 62 cenários = 50 CL-09 portados + 12 novos, braços A dois passes JSON via `CoachLivreEngine` real vs B function calling nativo em loop único, ambos `deepseek-flash` non-thinking explícito, métricas/gates §9.2/rubrica cega/repetições pré-registrados em `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md`, estimador de custo offline; `./gradlew check spotlessCheck :app:assembleDebug` verde, 21 testes offline novos passam e 1 driver opt-in pula; medição paga completa NÃO VERIFICÁVEL; antecedentes: CP-03-pre com checksums dos BOMs kotlinx 1.8.0 no metadata de verificação do proxy e 67 testes do proxy verdes localmente, sem mudar comportamento; destaque do check-in no Hoje, 3 goldens regravados; plano/auditoria/ADR 0099 do Coach Livre com DeepSeek e emendas de docs do CP-00b)

## Sessão 2026-12-30 — Higiene com as skills novas: flakes e revisão LiteRT-LM

**Objetivo:** usar as skills recém-adotadas (`kotlin-concurrency-and-flow`, `compose-state-and-effects`, `litert-lm`) na higiene conhecida: dois flakes sob carga e auditoria do engine local. Equipe: Ember `#max` (flakes), DeepSeek `#max` (LiteRT-LM); stress-test e consolidação do chefe, tudo serial.

**Entregue:**
- **Flake do mapa do story (Ember):** causa-raíz = lost-update em `StoryStudioController.updateState` (ler-transformar-atribuir não-atômico; recompute em `Dispatchers.Default` retomando inline sob `Unconfined` no teste publicava snapshot pré-select por cima do `TERRAIN`). Correção de produção: `synchronized(stateLock)` serializando o funil; transforms seguem puros; sem assert tocado.
- **Flake do Coach Livre (Ember + chefe):** dispatcher `Unconfined` compartilhado em companion vazava scheduler entre testes → dispatcher fresco por teste. O stress sem cache ainda falhou (4/6 isolado) e a bisectagem achou a janela real: o anexo publica antes de o job terminar o cleanup (`closeBounded`×2) e `send()` descartava a pergunta em silêncio com `activeJob.isActive` — também afetava toque real em chip logo após a resposta. Correção no `CoachLivreChatController`: resposta em estado terminal (`Done`/`Cancelled`/`Error`) cancela só o cleanup e aceita o envio (`previousAnswerInFlight`, aplicado a `send`/`retry`). Stress pós-fix: **8/8** no teste-alvo e **3/3** em `CoachLivreChatViewModelTest` e `ActivityDetailViewModelTest` (sem build cache).
- **LiteRT-LM (DeepSeek):** conformidade alta (engine singleton, init off-Main, delta de fatos no round 2, sampling/ThinkingConfig, `.litertlm` fora do APK com SHA-256). Correções: closes das sessões sob cancelamento do coletor sem vazar a speaker — via tolerância por sessão (a primeira versão com `withContext(NonCancellable)` travou o flake sob o dispatcher de teste e foi substituída pela tolerância por sessão, que lança cada close detached antes de suspender); `CoachLocalRuntime.close()` virou `suspend` com `engine.close()` em IO (nunca na Main); removido `close()` após `initialize()` falho (antipadrão explícito da skill). +1 `@Test` de regressão (cancelamento durante streaming fecha as duas sessões). Divergências registradas para aparelho: `warmUp` preguiçoso (sem chamada em produção), `ensureEngine` sem lock sob concorrência, `close()` com streaming ativo, `cancelProcess` na thread chamadora, timeout do planner com chamada nativa em voo, `openSession` pós-timeout órfã, validação da 0.21.0 no aparelho.
- **Verificação:** focados dos dois flakes estressados (acima); `CoachLivreEngineTest`/`CoachOfflineViewModelTest`/`DataResetCoordinatorTest`/`RoutingCoachLivreEngineTest`/`CoachViewModelTest`/`CoachLivreScreenTest` verdes; `./gradlew check spotlessApply spotlessCheck :app:assembleDebug` verde (detekt exigiu `@Suppress("SwallowedException")` justificado nos catches de close); total **6020** (`TESTING.md` 1.143).

## Sessão 2026-12-30 — T-12: copy persistida do motor via brazilian-humanizer (bumps v23/v16)

**Objetivo:** fechar a fronteira que a passada do humanizer havia deixado de fora por decisão do orquestrador (não do usuário 0): toda a copy **persistida** do motor determinístico, com os bumps de engine que o ADR 0071 §2.7 exige. Equipe: DeepSeek V4.1 Flash 1214 `#max` (generators + bumps), Muse Ember 1.1 `#max` ×2 (`SessionLibrary`/`QualityGate` e replan/Começo), arquivos disjuntos, sem Gradle paralelo; espelhos em `app`/`core:data` consolidados pelo chefe.

**Entregue:**
- **Bumps:** `WeeklyPlanGenerator.ENGINE_VERSION` `weekly-plan-v22`→`v23`; `PrescriptionPolicy.ENGINE_VERSION` `daily-prescription-v15`→`v16` — planos antigos passam a oferecer upgrade pelo `PlanUpgrade` (comportamento esperado do versionamento), histórico gravado intacto.
- **Generators (DeepSeek):** fim dos auto-comentários (“o app não inventa…” virou consequência: “Sem isso, não dá para montar dias de treino.”, “não dá para esticar a sessão para caber”); `VDOT`/`qualidade` da rampa de entrada viraram “índice de aptidão”/“treino forte curto”; `taper`→“chegar inteiro na prova” (frase), `pace`→`ritmo`, “bloco mais curto”→“trecho mais curto”; frases longas de “Semana mínima” quebradas preservando interpolações e tokens (`teto inicial`, `20 min`).
- **SessionLibrary/QualityGate/WorkoutStructure (Ember):** “Dose pequena na semana de prova”, “Trechos no ritmo… quem manda é a previsão do app”, “Ritmo atual, não a meta”; títulos `Strides`→`Acelerações curtas` (derivados por `kind`, sem migração); fallbacks em prosa “pace de prova”→“ritmo de prova” (consolidação); prontidão por cor→nomes canônicos (`sair de Baixa`, “ficar Alta”); “8 dias com FC ou ritmo”; “Termine o Começo”.
- **Replan/Começo (Ember):** “O plano já está atualizado.” (sem “motor”, também na duplicata de `TrainingPlanRepository`); “levou à revisão” (também em `ReplanUi`); “Só dá para mover…” (também em `SessionMoveValidator`/`ReplanController`); “Você moveu de…” na nota persistida (seed de `core:data` alinhado); “a sessão ficou no tempo que cabe, sem minutos a mais”.
- **Docs sincronizados:** `ARCHITECTURE`/`DATA_MODEL` (motor atual `weekly-plan-v23`/`daily-prescription-v16`), `GLOSSARY` (blurb “Trechos no ritmo…”), `COMMUNICATION` (“trecho mais curto”), citação em `SPORTS_SCIENCE` alinhada à copy nova; ADRs históricos e `per-horizon/README` intactos por registro. `ExplanationCatalog` “mirando”→“com alvo de” na consolidação.
- **Goldens:** `per-horizon`, `plan-upgrade`, `per-quality`, `day-preferences` conferidos e válidos **sem edição** (tokens preservados); fixtures de screenshot com `engineVersion` atualizados para `v16`.

**Verificação (serial):** `:core:domain:test` (1980; 3 espelhos corrigidos na consolidação: `Iniciante`, dias “-feira”, token da rationale E14) verde; `:core:data` focado (`RoomCoachDataGatewayTest`, `TrainingPlanRepository*`) verde; app focado (Hoje/GetToday/briefing/detalhe/replan/content gate) verde após 1 espelho; `:app:verifyRoborazziDebug --tests "*ScreenshotTest"` completo verde **sem regravar**; `./gradlew check spotlessCheck :app:assembleDebug` verde (249 tarefas, ~3m24); `check_docs` OK (Room v37, `weekly-plan-v23`, 6019 `@Test`); `TESTING.md` 1.142, `ROADMAP` T-12 concluída + T-13 (briefing).

**Pendências:** T-13 briefing (`SessionBriefingEngine`, bump opcional `v3`); extensão do gate `ContentVocabularyUiTest` às telas `LazyColumn` (`CoachOffline`/`Profile`/`ArtStudio`); redeploy do proxy para a `CLOUD_SYSTEM` v2; validação no aparelho do upgrade de planos v22→v23 (PlanUpgrade visível) e das rationales novas no Hoje.

## Sessão 2026-12-30 — Skills Android/Compose adotadas por sub-skill pinada

**Objetivo:** busca web de repositórios de Agent Skills úteis ao MeuCoach e adoção das melhores por sub-skill (não repos inteiros), seguindo a recomendação apresentada ao usuário 0.

**Entregue:** vendorizadas em `.opencode/skills/` (só Markdown + licenças; `UPSTREAM.md` com repo/commit/caminho em cada uma): `litert-lm` (390 l), `edge-to-edge` (426 l) e `testing-setup` (209 l + 4 refs) de `google/android/skills@c3391a1`; `roborazzi` (39 l + 13 refs) de `takahirom/roborazzi@71894fe`; `kotlin-concurrency-and-flow`, `compose-performance` e dep `compose-state-and-effects` de `chrisbanes/skills@ea33b54`. A recomendada `compose-stability-diagnostics` não existe mais nesse repo — substituída por `compose-performance` (relatórios de estabilidade do compilador + recomposição). A dep `gradle-run` foi vendorizada e **removida na mesma sessão**: seu `SKILL.md` manda usar um wrapper Python (`scripts/gradle_run.py`) e “nunca” cair para Gradle puro, em conflito com a guarda de memória do projeto (wrapper `./gradlew` + flock serializado) — builds seguem pelo entrypoint do projeto. `AGENTS.md` §11B registra o conjunto com precedência explícita das regras do projeto (guarda de memória, ADRs 0097/0099, gates). Sem mudança de código de produção; harness reconhece as 8 skills (7 novas + humanizer).

## Sessão 2026-12-30 — Hoje: removido “Seu horário habitual:” do cabeçalho

**Objetivo:** análise da frase “Seu horário habitual: 20h” sob a saudação do Hoje pela ótica da skill — fato correto (é o `preferredTrainingTimeMinutes` do perfil, ADR 0070 §2.1), mas rótulo órfão: sem “de treino”, sem consequência (check-in 30 min / treino 15 min antes, janela do clima) e permanente mesmo em dia de descanso/reminder desligado. Decisão do usuário 0: remover.

**Entregue:** linha e `testTag today-habitual-time` removidos de `Greeting` (`TodayHeaderCards.kt`); campo `habitualTrainingTimeLabel` de `TodayUiState` (`TodayDemoData.kt`), atribuição e `formatHabitualTrainingTime` de `TodayDayAssembler.kt` removidos (o horário segue no Perfil/`ProfileLabels` e ancorando `ReminderTimes`/clima). Testes: −1 em `TodayViewModelTest` (teste do formatador removido com a feature) e 2→1 em `TodayScreenTest` (regressão de ausência); total **6019** (`TESTING.md` 1.141). **Verificação:** focados `TodayScreenTest`+`TodayViewModelTest` verdes; `verifyRoborazziDebug` de `TodayScreenshotTest`+`TutorialScreenshotTest` verde sem regravar (fixtures não exibiam a linha). Sem commit nesta fatia.

## Sessão 2026-12-30 — Brazilian Humanizer: skill adotada + copy ao usuário não persistida evoluída

**Objetivo:** adotar a skill upstream `freitasbtw/brazilian-humanizer` (MIT, commit `3621c28`: `SKILL.md` com 25 padrões PT-BR + `scripts/check.mjs` zero-dep + testes) e aplicá-la por equipe delegada (Muse Ember 1.1 `#max` ×2, DeepSeek V4.1 Flash 1214 `#max` ×1; ids `opencode-go/muse-ember-1.1#max` / `opencode-go/deepseek-v4.1-flash#max`) a **todos** os textos visíveis ao usuário, subordinada ao ADR 0071 (voz sem culpa, um nome por conceito, lista negra) e com travessão preservado (convenção da casa — o `check.mjs` cru acusaria 826 ocorrências só no `PROGRESS.md`).

**Entregue:**
- **Skill no repo:** `.opencode/skills/brazilian-humanizer/{SKILL.md,LICENSE,scripts/check.mjs,tests/check.test.mjs}` (testes upstream 7/7) + AGENTS §11A registrando a referência e a exceção do travessão.
- **Auditoria (3 frentes, somente leitura):** `strings.xml` (165 entradas) + ~3.771 literais hardcoded no app; `core:domain` (~750–800 strings exibidas); prompts/notificações/labels. Veredito comum: superfície já limpa dos vícios genéricos da skill (zero resíduo de chatbot/gerúndio-enfeite/clichê); o problema real era **jargão de dev/domínio vazando onde o gate F9 não olha**.
- **Edição UI/strings (Ember):** S1–S12 em `strings.xml` (`guide_data_body` 57→2 blocos ≤30 palavras — mesmo recurso com `\n\n`, sem segunda string; título “Quem decide o treino”; cortes de “não invento”/“auditar a decisão”/“Setup”/repeticão de título); `CoachOfflineScreen` sem “motor” (“Onde o Coach responde”), “nesta versão”, sem “switch legado”, “um erro explicando o que faltou”, “como reserva”, bloco de consentimento em 2 `Text` sem “via proxy”; Calibração “treino planejado forte (ritmo forte)”, “Sem prova recente”, “O esforço está fora da faixa (1–100 km, 8–180 min)”; `ModalitySelector` só “ritmo”; Arte “Com/Sem faixa escura”; `TodayExplanation` sem abertura decorativa repetida. Gate estendido onde é limpo (+2 testes em `ContentVocabularyUiTest`).
- **Edição domínio não persistido (DeepSeek):** `CoachGuards` sem `qualidade/micro-dose/taper/monotonia/carga objetiva`; `LoadCalibration` “aumento em calibração” (+golden `load-calibration`); `CalibrationCalculator`; “Treino forte a confirmar”; insights (“mudança de velocidade na esteira”, disclaimer preservado); `WorkoutRecommender` sem auto-comentário; `ExplanationCatalog` sem IDs alterados; `RacePace` (“calibração desatualizada”, tokens de golden preservados); cor da prontidão → nomes canônicos.
- **Prompts/labels/notificações (Ember):** cláusulas de voz anti-resíduo em `SPEAKER_CORE` (local) e `CLOUD_SYSTEM` (nuvem) + regra de sigla após nome simples; `(null)` removido do speaker; `VERSION`/`CLOUD_VERSION` 1→2 e fingerprint recalculado (`30eb77bb…`, reproduzido o algoritmo e conferido o hash anterior); legado e `PLANNER_SYSTEM` intocados, D-01/D-02/D-03 literais intactos. Orçamento local rebalanceado (`SPEAKER_SYSTEM_MAX` 700→820, `RECENT_TURNS_MAX` 700→600; precedente CL-09). `CoachLivreLabels/Screen`, `CoachDoneLabels`, lembretes/importação/story em voz ativa; espelho duplicado em `core/data/ImportService.kt` corrigido na consolidação; consentimento DP-16 simplificado (“pelo servidor do Coach”) com `CURRENT_VERSION` 1→2 (caso v1-pede-de-novo ajustado no teste).
- **Testes (+2 `@Test`, total 6021):** espelhos atualizados em ~30 classes (só literais esperados; nenhum assert removido); 28 goldens regravados em 9 classes (`Tutorial`, `TourComponents`, `Guide`, `Onboarding`, `CoachOffline`, `DataManagement`, `CoachLivre`, `ActivityDetail`, `StoryStudio`) após inspeção dos compares.

**Verificação (serial, uma por vez):** `spotlessApply`; `:core:domain:test` (1980; 1 espelho “calor” corrigido) + `:core:coach-contract:test` (fingerprint/versões) + `:core:data:testDebugUnitTest --tests "*ImportServiceTest"`; `:app:testDebugUnitTest` focado em 33 classes (762 testes; 1 espelho de consentimento corrigido); `:app:verifyRoborazziDebug --tests "*ScreenshotTest"` (246 testes, 28 divergências intencionais → record das 9 classes → verify verde); `./gradlew check spotlessCheck :app:assembleDebug` (3343 no app, 1 failed: flake alheio `ActivityDetailViewModelTest` mapStyle TERRAIN×MEUCOACH_DARK sob carga, verde isolado logo depois; nenhum arquivo de mapa tocado); `spotlessCheck :app:assembleDebug :app:detekt :core:domain:detekt :core:coach-contract:check` e proxy (`-p infra/coach-proxy test`) verdes. `docs/TESTING.md` 1.140, `ROADMAP` T-12, `PLANO_COACH_LIVRE_DEEPSEEK` (orçamento), `check_docs` OK.

**Pendências conscientes (fatia própria T-12):** copy **persistida** do motor (`WeeklyPlanGenerator`/`DailyPrescriptionEngine`/`QualityGate`/`WeeklyPlanQuality`/`SessionLibrary`/`WorkoutStructure`/`PlanReplanner`) com vazamentos críticos já mapeados (`VDOT`, `taper`, `pace`, `micro-dose`, `bloco`, `motor`, `carga objetiva`, auto-comentários “o app não inventa…”) — exige bumps `weekly-plan-v23`/`daily-prescription-v16` (ADR 0071 §2.7), goldens `per-horizon`/`day-preferences`/`per-quality` e alinhamento do `GLOSSARY.md`; extensão do gate para literais inline em telas `LazyColumn` (`CoachOffline`/`Profile`/`ArtStudio`); truncamento do rationale longo na sombra da notificação de treino (`ReminderContent:72-75`, mudança de lógica); redeploy do proxy no Dokploy para a nova `CLOUD_SYSTEM`; spike debug (`DeepSeekSpikeContract`) mantém cópia congelada do prompt pré-cláusulas por desenho.

## Sessão 2026-12-30 — Fechamento das pendências baratas do Perfil

**Objetivo:** atacar as pendências de menor custo da auditoria do Perfil: defesa de data no repositório, troca de unidade do tempo alvo sem perder valor, snapshot único do Health Connect e consistência do componente compartilhado de tempo no DS.

**Entregue:**
- **Data de prova no repositório:** `RaceEventRepository` ganhou `todayProvider` (default no fuso do `clock`; produção injeta `TimeProvider.currentDate()` pelo `DataModule`); `create`/`update` rejeitam `targetDate` anterior a hoje com `"A data da prova não pode estar no passado."` (piso defensivo; formulário/VM continuam exigindo futuro; evento já criado pode envelhecer/concluir). ADR 0030 §3.5 registra a regra; fixtures históricas de teste alinhadas com `todayProvider`/clocks explícitos, sem bypass de produção.
- **`TargetTimeInput.convert`:** opção escolhida pelo usuário — normalizar a soma: valor válido converte como antes; inválido numérico (ex.: 70:90 → 1:11:30; 2:70:10 → 190:10) soma em `Long` com guarda de overflow e normaliza para a unidade destino; vazio continua vazio; não numérico preserva `this`; `totalSeconds` estrito continua rejeitando no submit.
- **Health Connect com uma checagem de status:** `HealthDailySource.statusAndGrantedPermissions()` (`HealthAccessSnapshot`, default para fakes) com override de check único no `HealthConnectDailySource`; usado por `ProfileViewModel`, `HealthSyncCoordinator`, `HealthConnectViewModel`, `TutorialViewModel` e `FirstRunChecklistViewModel`.
- **`TargetTimeField` no DS 0112:** `FilterChip`/`RoundedCornerShape(10dp)`/`accentText` → `McChoiceChip` (`showCheck`, `textPrimary` sobre `accentSoft`, `McShapes.small`), testTags preservados; goldens de Onboarding e Calibração regravados.
- **Testes (+10 `@Test`, total 6019):** `RaceEventRepositoryTest` +6 (passado rejeitado sem persistir, hoje aceito, data passada vence evento ativo, update passado preserva linha, update hoje/futuro, evento envelhecido ainda conclui); `TargetTimeInputTest` +3 (normalização, vazio, não numérico/mesma unidade); `ProfileViewModelTest` +1 (contagem única de `status()`/`grantedPermissions()` via snapshot). `docs/TESTING.md` 1.139, `docs/ROADMAP.md` 1.198.

**Verificação:** focados de `core:data` e `app` verdes; `check spotlessCheck :app:assembleDebug` e `verifyRoborazziDebug` completos verdes (goldens de Onboarding/Calibração regravados); `check_docs` OK.

## Sessão 2026-12-30 — Auditoria crítica da tela Perfil (fases 1–6)

**Objetivo:** auditar criticamente a tela Perfil com 5 especialistas em paralelo (somente leitura, sem acessibilidade; DeepSeek V4.1 Flash 1214 `#max` e Muse Ember 1.1 `#max`), validar com red-team (Muse Ember 1.1 `#max`) e implementar os achados na ordem aprovada pelo usuário 0.

**Entregue:**
- **F1 — Prova × replanejamento:** `PlanningFingerprints.raceContextHash` (`race-context-v1`) + checkpoint próprio em `weekly_plans` (`lastEvaluatedRaceContextHash`, migração 36→37 e schema 37); `ReplanCause`/`ReplanTrigger.RACE_CHANGED` como desvio automático (baseline legado nulo só captura; `RACE_COMPLETED` mantém precedência; `inputsHash` cobre prova para staleness); `ReplanContextBuilder`/`ApplyReplan`/`UpgradeWeekOnOpening`/`PlanJson` propagam; `ProfileViewModel` reavalia após salvar/editar/concluir/cancelar/não comparecer/desfazer auto-conclusão, publica no `ProfilePlanEvaluationStore` e incrementa `planEvaluationTick` consumido por `LaunchedEffect` no Perfil; ADRs 0030/0031 emendados; `ARCHITECTURE` Room 37. Testes: domínio (`PlanningFingerprintTest`/`PlanReplannerTest`), dados/migração/export (`TrainingPlanRepositoryTest`/`UserDataRepositoryTest`/`MeuCoachDatabaseMigrationTest`), app (`EvaluateReplanTest`/`ApplyReplanTest`/`AutoCompleteRaceFromActivityTest`/`ReplanCopyTest`/`ProfileViewModelTest`).
- **F2 — Foto de perfil:** `ProfilePhotoStore.save` atômico (tmp+rename, path único `avatar-<uuid>.jpg`, `compress==true`, `fd.sync`, `recycle` seguro, falha→null sem lançar, `delete` por pai canônico), EXIF via `ExifOrientation`, downsample pela maior dimensão (`ProfilePhotoSampling`); `ProfileAvatar` decodifica em `Dispatchers.IO` com downsample pelo tamanho exibido; onboarding trata foto como rascunho (troca/remoção só apagam o arquivo persistido após save; descarte em `onCleared`; `photoError`/`saveError`/`isPhotoSaving`; freeze de edição e join do job de foto no save; falha de persistência capturada). Testes: novo `ProfilePhotoStoreTest` + `OnboardingViewModelTest`/`OnboardingScreenTest`.
- **F3 — Privacidade das fixtures/goldens:** persona fictícia centralizada em `ProfileTestFixtures` (nome/sexo/altura/peso/FCs/cidade/meta distintos do usuário 0) usada em Perfil, Onboarding, Hoje (clima), Tendências, Dados e screenshots; relógios fixos nos goldens do Perfil; `docs/TESTING.md` corrigido. Testes focados ajustados.
- **F4 — Estado/performance/lembretes:** `ProfileViewModel` com métricas janeladas (`observeSummary` + `observeSince(6d)`), planos reativos (`observeWeek`/`observeWeeks` via `flatMapLatest`), cálculo em `Dispatchers.Default`, `health` nulo até verificar + `healthCheckFailed` neutro, `healthLastSyncLabel` pré-calculado (sem `now` no estado), `refreshHealth` sem `cycleRefresh` e sem duplicar init/resume, `isRaceActionApplying` com guarda atômica e `getPlanned()` na corrotina, exceções de escrita capturadas, `updateProfile` transacional para FC, calibration hint em `WhileSubscribed`/`distinctUntilChanged`/scan em IO sem engolir cancelamento; `@Immutable` nos UiStates e keys estáveis na LazyColumn; `EvaluateReplan`/`EvaluateLevelGraduation`/builders em Default e `LevelGraduationViewModel` sem flicker de loading (com refresh pendente); `NotificationReminderCard` relê no resume e considera permissão/app/canal, fallback de Settings protegido. Testes: `ProfileViewModelTest`, `NotificationReminderCardTest`, `LevelGraduationViewModelTest`, `ProfileRepositoryTest`.
- **F5 — UI/UX/DS/copy:** "Editar perfil" neutro com seta no cabeçalho (remove primária do rodapé), Objetivo/Prova sem contradição ("Tipo de meta", "Data da meta (registro)", "Tempo alvo", aviso de meta legada), `hasLegacyRaceGoal` no card Prova, calibração com data/origem e "FC no limite", validação de prova por campo (`race-date-error`/`race-time-error`, data precisa estar no futuro, `today` do estado em vez de `LocalDate.now()`, rejeição defensiva no VM), diálogos de confirmação para cancelar/não compareceu com `McDangerButton`, diálogos de salvar/concluir só fecham no `raceSuccessTick` (mostram erro e estado salvando), seleção de corrida com `McChoiceChip`/`McStatusLabel`/pill `textPrimary`/`McPrimaryButton`, lembretes em seção própria com copy dinâmica (`ReminderTimes` overload) e pill de ativo + configurações sempre, `navigationBarsPadding`/`LocalBottomBarClearance` em Perfil/Guia, "Abrir Perfil" do Guia navega à aba Perfil; `DESIGN_SYSTEM` com emenda do Perfil. Testes: `ProfileScreenTest`, `RaceEventSectionTest`, `ProfileLabelsTest`, `NotificationReminderCardTest`, `ReminderSchedulerTest`, `NavigationTest`.
- **F6 — Regressão + fechos:** superfície neutra clicável para `cycleOverviewError` (`cycle-error`, abre o sheet Failed) com fio `ProfileContent → RaceEventCard`; `ProfileGateViewModel.refreshWelcome` + listener de prefs no `TutorialStore` + resume no gate para o reset voltar a exibir boas-vindas; novos tests de loading/erro de saúde/ciclo/erro, conclusão com atividade, calibração negativa, lembretes de 19h, gate (5). `RaceEventCard.kt`/`ProfileScreen.kt`/`ProfileViewModel.kt`/`TutorialStore.kt`/`MeuCoachApp.kt`.
- **Integração/final:** detekt corrigido (helpers de copy em `ReplanUi`, supressões justificadas de `SwallowedException` em `OnboardingViewModel`/`ProfilePhotoStore`, mapeadores movidos para `PlanSessionMappings` para eliminar `LargeClass` em `TrainingPlanRepository`); `spotlessApply`; goldens de Perfil/Onboarding/Hoje-clima/Dados regravados e os 4 `today-briefing-*` pré-existentes em drift (LocalDensity 1f da Fatia F4 do briefing, ADR 0113) regravados; `verifyRoborazziDebug` completo verde.

**Verificação:** `check` completo (todos os módulos; 3337 testes no app), `:app:assembleDebug`, `spotlessCheck`, `verifyRoborazziDebug` completo e `check_docs` verdes; flake pré-existente `CoachLivreChatViewModelTest` apareceu sob carga na rodada do `check` e passou isolado. `TESTING.md` 1.138 / `ROADMAP.md` 1.197; total canônico **6009 `@Test`**.

**Pendências conscientes:** sem acessibilidade (fora de escopo por decisão do usuário 0); validação em aparelho não executada; plausibilidade/teto de tempo alvo de prova e troca de unidade com entrada inválida não implementados (exigem regra/ADR e `SPORTS_SCIENCE`); `TodayViewModel` não reavalia imediatamente ao mutar prova (checkpoint detecta no próximo refresh/resume); `ProfileCollection`/`ProfileDetails` ainda com lista grande de parâmetros; `ProfileGateViewModel` listener de prefs não tem teste isolado de disparo (coberto por reset+refresh); `HealthConnectDailySource.grantedPermissions()` ainda chama `status()` internamente.

## Sessão 2026-12-30 — Auditoria crítica da tela Coach + scroll estilo WhatsApp

**Objetivo:** auditoria crítica da tela Coach (Coach Livre) com 4 especialistas em paralelo, somente leitura e sem acessibilidade (UI/UX e Testes com Muse Ember 1.1 `#max`; Arquitetura/Performance e Dados/Privacidade com DeepSeek V4.1 Flash 1214 `#max`), e implementação dos achados P0/P1 de baixo risco, incluindo a correção pedida pelo usuário 0: ao acessar a tela, a conversa pré-existente abre rolada até o fim (estilo WhatsApp).

**Entregue:**
- **Scroll estilo WhatsApp (`CoachLivreScreen.kt`):** `LazyListState` não-saveable (nova entrada na aba = nova composição), âncora inicial instantânea no fim (sem animação pelo histórico), follower por `layoutInfo` que absorve novos itens/streaming/anexo/trace/IME, `scrollToItem(último)` + `scrollBy(overflow)` para última mensagem maior que a viewport, release do follow em drag/scroll de semântica e re-engage ao voltar ao fim ou enviar; `historyLoaded` em `CoachLivreUiState` (default `true` para construções diretas; controller inicia `false` e libera na 1ª emissão/erro do Room) evita piscar o estado vazio antes do histórico e só então ancora.
- **Confirmação única de “Apagar conversa”:** diálogo hoisted para `CoachScreen` (`CoachLivreClearDialog`), usado pelo feed e pela sheet “Como funciona” (esta antes apagava direto, sem confirmação); cancelar não limpa.
- **Envio/retry sem corrida:** `Preparing` publicado sincronamente antes de qualquer suspensão, `activeJob` com `CoroutineStart.LAZY`/guard; segunda mensagem durante resposta é ignorada sem sobrescrever o parcial (antes virava `Error(BUSY)` sobre a resposta ativa); `TextDelta` preserva o parcial; falha ao persistir o `YOU` aborta a inferência com `Error(INFERENCE)` sem chamar o engine; cancelamento antes do engine limpa o anexo.
- **Performance/UI:** `computeLivreRows`, `livreMarkdown`, `CoachBubbles.split` e `deterministicSections` memoizados; `contentType` no `LazyColumn`; composer recebe `answering: Boolean` (não o estado inteiro); ícones Enviar/Parar e spinner com `accentText` (lima invisível no claro; Enviar desabilitado usa `textTertiary`).
- **Privacidade/roteamento:** reset “Apagar tudo” agora revoga o consentimento DP-16 e volta a rota para LOCAL (`CoachLivreCloudConsentStore.revoke()` + `CoachLivreRoutingStore.reset()`, flows atualizados); roteador consulta a sonda de disponibilidade também no caminho LOCAL/AUTO-sem-nuvem (switch “Coach offline” desligado ou modelo ausente → `Error(MODEL_UNAVAILABLE)` sem inferência); log de ferramenta inválida no engine local usa allowlist + contagem; logs do `CoachViewModel` só com a classe da exceção.
- **Testes (+12 `@Test`, total 5.920):** `CoachLivreScreenTest` +6 (abertura no fim com fim da última mensagem, mensagem maior que a viewport, histórico assíncrono sem flash vazio, streaming acompanhando, scroll manual solta/religa, enviar volta ao fim, confirmação pela ajuda; teste antigo de scroll reescrito com geometria determinística), `CoachLivreChatViewModelTest` +1 (`historyLoaded` na 1ª emissão) e 2 ajustados (segunda mensagem ignorada; BUSY do engine mantido), `RoutingCoachLivreEngineTest` +2 e 3 ajustados (sonda no caminho LOCAL), `DataResetCoordinatorTest` +1, `CoachLivreRoutingStoreTest` +1, `CoachLivreEngineTest` +1 (log sem nome da tool); focados verdes; `CoachLivreScreenshotTest` 3 goldens regravados após inspeção visual (ícone Enviar agora visível) e `verifyRoborazziDebug` verde.
- **Docs:** `TESTING.md` 1.137, `ROADMAP.md` 1.196, `PROGRESS.md`.

**Pendências (achados da auditoria não implementados nesta fatia — exigem decisão/ADR):** guardião D-03/buffer no motor LOCAL (P1 de integridade; hoje só no caminho nuvem); `get_profile` expõe peso/altura a toda chamada (mudança de contrato das tools/proxy); `YOU` legado entra no timeline/contexto nuvem; dedup do `Done`/anexo por igualdade de texto (precisa id de troca); limpeza de conversa assíncrona sem estado de erro/serialização; erro de leitura do histórico encerra a coleta sem retry; itens de UI/UX (48 dp em chips/toggles, bolhas sem borda no claro/`bodyLarge`, erro/cancelado em `McCallout` com ação por tipo, sheet “Como funciona” rolável/`ModalBottomSheet`, mover “Apagar”/tip do topo do Lazy, chips durante resposta, agrupamento de metadados, engrenagem → configurações do Coach, copies pt-BR, unificação `CoachBubble`/`CoachLivreBubble`); `factsTruncated` persistido (envelope D-11); ordenação determinística do DAO; dispatcher compartilhado do `CoachLivreChatViewModelTest` (flake histórico); validação manual em aparelho do scroll.

**Verificação (focados, serial):** `:app:testDebugUnitTest` com `CoachLivreScreenTest`, `CoachLivreChatViewModelTest`, `CoachViewModelTest`, `RoutingCoachLivreEngineTest`, `CoachLivreEngineTest`, `DataResetCoordinatorTest` e `CoachLivreRoutingStoreTest` verdes; `:app:verifyRoborazziDebug --tests "*CoachLivreScreenshotTest"` verde; `spotlessCheck` e `check_docs` verdes; `assembleDebug`/`check` completos não rodados por instrução do usuário (sem suíte completa).

## Sessão 2026-12-30 — Hoje/Plano da semana: estrelas visíveis no modo compacto

**Objetivo:** dar visibilidade às estrelas de aderência (ADR 0111) sem expandir “Ver semana” por padrão, preservando a compactação da Onda 4b do Hoje.

**Entregue:**
- **`PlanWeekCard`:** a `weekGradeStars` passou a ser calculada para qualquer dia `DONE` (não só quando expandido); no modo compacto o dia `DONE` com estrelas mostra `McStarRating` de 16 dp abaixo do título, alinhado ao texto (`plan-session-rating-<data>`), e o nó mesclado ganha `contentDescription` com dia, título, status, “Era …” (se ajustado) e “Nota de aderência: N de 5 estrelas”. Dias planejados/pulados/sem nota continuam sem chip; “Ver semana” segue recolhido por padrão.
- **Teste:** `TodayPlanTest` ajustado para provar que o chip e a descrição aparecem no estado compacto (terça DONE), continuam no expandido e nunca aparecem em dia `PLANNED`; `TodayScreenshotTest` verificado sem drift de goldens (os goldens de nota já usavam a semana expandida).
- **Docs:** `DESIGN_SYSTEM.md` 2.28, `PROGRESS.md` e `ROADMAP.md` 1.195.

**Verificação (focados, serial):** `TodayPlanTest`, `TodayPlanRationaleTest`, `TodayMicrocopyTest`, `TodayGlossaryTest`, `TodayCheckInEntryTest` verdes; `:app:verifyRoborazziDebug --tests TodayScreenshotTest` verde sem regravar goldens. Sem alteração no Coach.

## Sessão 2026-12-29 — Correções de Corridas: snackbar e nota de aderência consistente

**Objetivo:** corrigir dois comportamentos relatados pelo usuário 0 na importação de corrida: o snackbar branco persistente na tela de Corridas e a nota de aderência que aparecia sem estrelas (“sem dados suficientes”) logo após vincular a corrida ao plano e só mostrava estrelas ao reabrir o detalhe.

**Entregue:**
- **Corridas/snackbar:** `showSnackbar` com ação passa a usar `SnackbarDuration.Long` (o default do Material 3 é `Indefinite` quando há `actionLabel`, por isso a notificação ficava presa após a importação) e `onMessageShown()` limpa o estado ao fim; o mapeamento de `inverseSurface`/`inverseOnSurface`/`inversePrimary` no `McTheme` aponta para `surfaceElevated`/`textPrimary`/`accentText`, eliminando o fundo branco do snackbar no tema escuro (e corrigindo o contraste da ação no claro).
- **Nota de aderência:** `GradeWorkoutUseCase` agora resolve, para toda execução ligada a atividade, o fallback de RPE da própria corrida (`userRpe`, ADR 0107) e o insight `R-ACT-01` calculado do armazenado quando o chamador não o passa (`forActivity`/`forSession`/`forWeek`). Antes, Hoje/importação/semana graduavam com `insights = emptyList()` e sem `userRpe`, medindo só volume e caindo em `INSUFFICIENT_DIMENSIONS`, enquanto o detalhe (que já passava insights) mostrava as estrelas. O link no detalhe só arma a celebração quando há estrelas (`stars != null`), como Hoje/guiado/importação; variantes sem estrelas mantêm o aviso de vínculo e o card abaixo.
- **Testes:** +5 `@Test` (TDD vermelho confirmado): nota igual entre atividade/sessão/semana com insight de ritmo como 2ª dimensão e com fallback de RPE do usuário (`GradeWorkoutUseCaseTest`), celebração da importação armada pela dimensão de ritmo (`ImportedRunPromptViewModelTest`), link sem estrelas mantém o aviso sem celebrar (`ActivityDetailViewModelTest`) e snackbar com ação se limpa sozinho (`ActivitiesScreenTest`). Focados das áreas e `:app:detekt` verdes; `spotlessApply` aplicado (inclui ajuste de import order pré-existente em `GuidedPlayerScreenTest`).

**Pendências:** validação em aparelho do fluxo real de importação/vínculo; rodada completa de `check`/goldens.

## Sessão 2026-12-29 — Passos do treino V2 — Fatia F5 (guiado): tempo estimado declarado nos passos por distância

**Objetivo:** fechar a V2 no player guiado (ADR 0113 §2.4/§5-F5): a virada continua por tempo, agora com a estimativa declarada — sem GPS e sem emendar o ADR 0100.

**Entregue:**
- **Domínio:** `WorkoutStep.estimated` (default `false`); `timedSteps()` marca os blocos por distância e acrescenta o sufixo "(tempo estimado)" ao rótulo (o briefing/`steps()` não mudam). A máquina de passos do guiado não foi tocada — a duração já era a estimativa via `plannedSeconds`.
- **Codecs:** `estimated` grava/lê nos args de navegação do player (`guidedStartArgsToJson/FromJson`) e no `GuidedSessionStore` persistido; payloads antigos sem a chave decodificam `false` (sessões em andamento anteriores intactas).
- **Player:** passo estimado mostra a nota "Tempo estimado — guie-se pela distância do relógio ou da esteira." (`guided-step-estimated`) logo abaixo do rótulo; passo por duração não mostra nada. `distanceM` medido continua `null`, nenhum cue/sensor novo.
- **Testes:** +1 de domínio (sufixo + flag nos passos PEAK; duração sem flag) escrito antes da implementação; +3 de player (nota presente no passo estimado, ausente no comum, round-trip dos args com legado); +1 de store (round-trip da flag). Sem harness de screenshot do player na suíte — cobertura fica nos testes de interação, como o restante do guiado.

**Verificação:** `:core:domain:check` verde; `GuidedPlayerScreenTest` + `GuidedSessionStoreTest` verdes; `spotlessCheck` raiz verde. **Validação em aparelho (esteira, sem GPS) pendente do usuário 0** — é o critério §3-G3/§5-F5 do ADR 0113 para o uso real do guiado por distância.

**Pendências (V2 completa):** aceite formal do ADR 0113 já registrado (decisões D1–D3); migração do card do Coach e remoção de `steps: List<String>` seguem fatia própria de limpeza; avanço manual no guiado só se a validação em aparelho mostrar tropeço da estimativa.

## Sessão 2026-12-29 — Passos do treino V2 — Fatia F4 (briefing/UI): metadado de distância e pace nos cards

**Objetivo:** exibir distância e pace por bloco no espaço dedicado do briefing (ADR 0113 §5-F4), com o total de distância só quando computável.

**Entregue:**
- **Domínio:** `WorkoutStepDescriptor` ganha `distanceMeters` (metros por repetição, atribuído pela estrutura na folha/grupo/filho de trabalho) e `paceLabel` (texto pronto do pace, atribuído pelo `SessionBriefingEngine` a partir dos alvos do dia: aquecimento/desq. em E, bloco/filho de trabalho com seu pace, demais nulos); `SessionBriefing.totalDistanceMeters` soma só os blocos de corrida e é `null` quando algum deles é por duração (total parcial nunca é apresentado).
- **UI:** linha de metadado nos cards ("1 km · ritmo 5:30/km"; aquecimento só com o pace), TalkBack estendida com o mesmo metadado no meio da descrição falada, e o subtítulo do PASSO A PASSO ganha o total ("53 min no total · 3 etapas · 5 km") quando computável (`formatStepDistance` interno de `ui/common`, reutilizado pela sheet).
- **Testes:** +3 de domínio no briefing (labels PEAK + total 5.000 m; intervalado com pace mas sem total; misto sem total) escritos antes da implementação nos campos; +1 de componente (metadado visível + falado), +1 de sheet (subtítulo com total); +5 goldens revisados visualmente (componente PEAK dark/light e briefing PEAK dark/light/200%) — os goldens anteriores não mudaram.

**Verificação:** `:core:domain:check` verde; `TodayBriefingTest` + screenshots do briefing/componente em modo verify verdes; `spotlessCheck` raiz verde após ajustes de formatação do ktlint nos arquivos novos. Sem schema/motor novos (campos derivados em memória sobre F1–F3).

**Pendências:** F5 — guiado com rótulo de tempo estimado nos passos por distância + validação em aparelho (esteira, sem GPS); confirmação pessoal da calibração segue o gate de produto da F3 (código degrada com segurança sem ela).

## Sessão 2026-12-29 — Passos do treino V2 — Fatia F3 (templates PEAK): distância com estimativa

**Objetivo:** os templates PEAK de race-pace viram blocos por distância quando há previsão calibrável (ADR 0113 §2.2/F3), sem tocar o catálogo estático nem os demais templates.

**Entregue:**
- **`withRacePace` converte** (mesmo ponto que já reescrevia o target): com `paceTarget` da previsão, o bloco `RACE_PACE` vira `5×1000 m`/`3×2000`/`2×3000`/`2×5000` por classe da prova (repeticões/recuperações do `PeakShape` atual preservadas), `workEstSec` = distância × pace médio previsto, `totalMin` do template elevado ao planejado quando a estimativa estoura os 45 min nominais (um único `copy` — o intermediário violaria o invariante). Sem previsão, mantém o formato por duração + `RPE 8` de hoje; templates não-race-pace intocados.
- **Catálogo:** comentário do `PeakShape` atualizado (agora é o fallback sem previsão); nenhum template novo, nenhuma mudança no `SessionLibrary` além do comentário.
- **Testes:** +3 em `RacePaceIntegrationTest` (conversão direta com totalMin 53 e texto "5 × 1 km"; fallback RPE mantém 240s; template intervalado intocado) e asserções de distância/estimativa nos dois testes de integração existentes (com previsão → distância; sem previsão → duração).

**Verificação:** `:core:domain:check` verde completo (inclui gerador, catálogo e goldens de horizonte — nenhuma expectativa existente quebrou: os testes de PEAK assertam alvo/rationale, não o formato interno do bloco); `spotlessCheck` raiz verde. O `fittedTo` por estimativa (F1) já cobre o encaixe na duração do dia no gerador e no engine diário.

**Pendências:** F4 — metadado de distância/pace nos cards do briefing (descriptor + TalkBack + goldens PEAK); F5 — guiado com rótulo de tempo estimado; confirmação pessoal da calibração segue como gate de produto (o código degrada com segurança sem ela).

## Sessão 2026-12-29 — Permissões parciais do Health Connect (emenda ADR 0105)

**Objetivo:** item 2 das pendências da auditoria Saúde — negar um tipo de permissão não zera mais os fluxos.

**Entregue:**
- **core:data:** planner puro diário (`DailyMetricKind` + `grantedDailyKinds`) — lê só os tipos concedidos e devolve dias + `missingPermissions`; `HealthSyncService` salva o parcial pelo caminho com epoch/`writeMutex` (merge campo a campo preserva o já guardado), marca só `markAttempt` e só avança o watermark com o conjunto completo — conceder depois faz backfill pela janela clampada; exercício: sem `READ_EXERCISE` nenhuma sessão é lida; com ela, aggregate por grupo concedido (distância/FC) via planner `grantedExerciseAggregateGroups`, parcial importa e reporta `missingPermissions` sem avançar o watermark de exercício.
- **app:** mensagens de sync nomeiam salvo e faltante por tipo (`healthPermissionLabels` sobre a tabela da Fatia 4; plurais corrigidos também no sucesso), card de corridas sincroniza com leitura parcial (novo `exerciseReadGranted`) e o passo 2 explica o parcial; gate segue `Failed` no parcial (nunca `Ready` com dado incompleto), travado por teste do coordinator. Emenda registrada no ADR 0105 e no `PRODUCT.md` 1.14; `verifyRoborazziDebug` da Saúde verde sem regravação (fixtures completos inalterados).
- **Testes/evidência:** focados verdes em série (`core:data` planners/serviços; app VMs/coordinator/UI/cópia), com correções de integração do chefe no teste de epoch (permissão de histórico real em vez da string sintética `"history"`) e no smart-cast da mensagem diária. Total real na árvore **5.875 `@Test`** (inclui WIP concorrente da ADR 0113); agentes sem Gradle, completo ao final.

## Sessão 2026-12-29 — Auditoria Saúde: reauditoria completa + Fatias 1–4 implementadas

**Objetivo:** refazer a auditoria crítica da tela Saúde (5 especialistas em paralelo, read-only, sem acessibilidade) após as alterações do projeto e implementar os achados, com testes apenas focados durante as fatias e a suíte completa ao final.

**Delta da reauditoria:** nenhum achado de 28/12 havia sido corrigido (o ADR 0112 não redesenhou a Saúde; nenhum `.kt` de Saúde mudou desde 28/12 15:25, só 3 goldens) — domínio 0/10, sync 1/9 (só o `@Singleton` do exercício), performance 12/12, UI 0/10 (1 agravado) e testes 0/13; achados novos: prontidão com baseline tautológica (z=0), epoch de exercício capturada tarde demais, gate `Ready` também no backoff, CSV decimal-vírgula corrompendo colunas em silêncio, sono partido na meia-noite subcontado e teto de 1.000 sessões travando o chunk.

**Entregue:**
- **Fatia 1 — sync/dados (`core:data` + `app/health` + VMs):** cursor com clamp de 30d sem histórico e overlap de 7d (fim da trava por gap >30d e da perda de registro tardio); epoch capturada antes da 1ª suspensão e watermark só após recheck sob `writeMutex`, com `commit()` no store (fim da ressurreição pós-reset nos dois fluxos e no import CSV, que ganhou guard de epoch + leitura limitada); gate honesto (`skipped`/`cancelledByReset`/`backoff`/CE → `Failed`, nunca `Ready(Instant.now())`); CE relançada em adapters/VMs/worker; fonte de exercício não finge sucesso vazio, calorias isoladas do aggregate, teto de 1.000 sem contar skips/duplicados, paginação que não trunca em silêncio; `loadAccess` sem loading infinito (`loadError`) e `refresh()` serializado.
- **Fatia 1–2 — domínio/modelo:** plausibilidade por amostra (1 valor implausível não derruba mais o dia/sync; contador de descartadas no agregador, sem novo log/UI) e finitude no `DailyMetrics`; CSV pt-BR com detecção de `;`/decimal-vírgula e rejeição de linha com células divergentes (nunca desloca coluna); baseline de tendências (RHR 30d/HRV 60d) e de prontidão (HRV/RHR) construídas fora da janela avaliada com pisos (HRV ≥4 na semana e ≥7 antes; RHR ≥3/≥3) — Δ/z tautológicos eliminados e pisos/`n` nas médias (rolling com lookback); hoje provisório fora de latest/médias/baseline; sono clipado à janela 18h–12h e agrupado pela data de acordar (blocos pré/pós-meia-noite fundem). Regra nova registrada no `SPORTS_SCIENCE.md` (§7.1/§7.4/§9.3); SD≈0 de baseline plana vira componente ausente (epsilon 1e-9, regressão travada em teste).
- **Fatia 3 — estado/performance:** `observeSince(today-59)` + query `observeSummary` (COUNT/MAX só de linha com métrica e ≤ hoje, sem schema novo) substituindo `observeAll()`; `MetricsImportUiState.isLoaded`; coleta `WhileSubscribed`, trends em dispatcher de CPU; `combine` do HC sem reler store/tip por emissão; worker via `syncIfStale` com função pura de mapeamento testada; amostras de FC só quando há laps.
- **Fatia 4 — UI/UX sobre o DS 0112:** §Saúde do `DESIGN_SYSTEM.md` reescrita (nova ordem, mapa de cores por métrica com SpO₂ `blue`, `McSegmentedControl` com `RadioButton`, corridas HC na wireframe, empty sem ação, spinner como loading); frescor em `McCallout` com ação “Atualizar agora”, feedback único com retry (`McErrorState`/`McCallout`), período segmentado antes dos cards, fim dos tiles duplicados e do `WhyItMattersCard`, cards sempre presentes (ausente = placeholder com última medição), checklist granular de permissões, latest com data, delta suprimido quando 0, uma primária lima por seção, corridas em passos ①–④ com última sincronização renderizada e `LazyColumn` com keys/item por card. Sem acessibilidade (fora de escopo por decisão do usuário).
- **Testes/evidência:** +74 `@Test` líquidos no total canônico (5.769 → **5.843**); focados verdes por módulo/fatia (model/domain, `core:data`, app saúde/UI/Hoje, 112 testes na rodada de integração do app), com ajustes de fixture onde a semântica nova muda o pré-requisito (baselines prévias nos testes do Hoje e no `RoomCoachDataGatewayTest`) e correções de integração do chefe (smart-cast do gate, guarda de SD≈0 no builder, `today`→`date` no teste do repository, `ListenableWorker.Result` no worker, imports `assertCountEquals`, `HealthSourcesCallbacks` p/ o detekt `LongParameterList`, helper único `tolerantRead` p/ `ThrowsCount`/`UseCheckOrError` em `core:data`); 23 goldens regravados após inspeção visual dos compares (7 `health-*` da Fatia 4 + 16 do Hoje pela prontidão nova — componente HRV fabricado sai das fixtures) e `verifyRoborazziDebug` de Saúde+Hoje+Tendências verde; fechamento com `./gradlew check` completo verde (após 2 rodadas que pegaram 1 detekt de `app` e 3 de `core:data`, já corrigidos), `:app:assembleDebug`, `spotlessCheck` e `check_docs` verdes. Agentes proibidos de rodar Gradle (regra de memória: um build por vez) — integração e focados rodados em série pelo chefe.

**Pendências conscientes:** permissões parciais (negar 1 tipo zera o fluxo) NÃO implementadas — decisão consciente do ADR 0105 a reabrir com o usuário; dismiss do slot de feedback (`consumeMessage`) não plugado (a tela não expõe os callbacks; mensagens persistem até a próxima ação da fonte); `discardedImplausibleSamples` ainda não exibido na UI; números de prontidão/tendência mudam em históricos curtos por construção da regra nova (HRV/RHR ausentes até haver baseline prévia); sono já persistido com a atribuição antiga só corrige em novo sync (sem migração); validação final em aparelho pendente.

## Sessão 2026-12-29 — Passos do treino V2 — Fatia F2 (pace por bloco): alvos por bloco do limiar

**Objetivo:** resolver o pace de cada bloco na prescrição do dia (ADR 0113 §2.3), sem tocar templates nem UI ainda.

**Entregue:**
- **Domínio:** `PrescriptionTargets` ganha `blockPaces` (alinhado aos blocos: `WORK` pela zona do `target` E/T/I, `RACE_PACE` pelo pace previsto, `RECOVERY` em E, `STRIDES`/`WALK` nulos), `warmupPace`/`cooldownPace` em E; `PrescriptionPolicy.targets` recebe a estrutura opcional e resolve os três campos só quando ela existe (legado intacto); derivações E/T/I existentes unificadas em `zonePaceFor`; `withHeat` propaga o fator 1,03 uma única vez para pace da sessão, blocos e warmup/cooldown; `ENGINE_VERSION` `daily-prescription-v14` → **v15** (precedente ADR 0065) com asserções atualizadas.
- **Fiação:** `DailyPrescriptionEngine.plannedTargets`, os sites com estrutura em escopo do `WeeklyPlanGenerator` (qualidade, micro-dose, strides de taper/fácil e `withTargetsForDuration`) e `MovedSessionPreserver` passam a estrutura.
- **Persistência:** `PrescriptionJson` grava `warmupPace*`/`cooldownPace*`/`blockPaces` (entradas nulas preservadas); linhas legadas sem as chaves decodificam com defaults vazios — codec sem versão, como o campo `primary` foi adicionado.
- **Testes:** +9 em `BlockPacesTest` (I/T/E/race-pace, sem calibração, heat uma vez, goldens de perfil lento 376 s/km, sem estrutura = legado) escritos antes da implementação; +2 no codec (round-trip completo; legado sem as chaves).

**Verificação:** `:core:domain:check` verde (inclui engine/gerador/replanejador após ajustar 2 expectativas ao novo formato dos alvos); codec + `PlanJsonTest` verdes; classes do app afetadas pelo v15 (`GetTodayPrescriptionTest`, `TodayViewModelPersistTest`) verdes após estabilizar o WIP concorrente de Health (quebrou a compilação do main do app no meio da rodada); `spotlessCheck` raiz verde. Falhas residuais só do WIP de Health concorrente na árvore: `RoomCoachDataGatewayTest` (prontidão) e `HealthSyncServiceTest` (2), mais o detekt de `core:data` em arquivos dela — nenhum dos arquivos desta fatia.

**Pendências:** F3 — templates PEAK por distância (exige confirmação da calibração vigente no app); F4 — briefing/UI com metadado de pace e distância; F5 — guiado por tempo estimado.

## Sessão 2026-12-29 — Passos do treino V2 — Fatia F1 (schema): distância exclusiva + JSON v2

**Objetivo:** implementar a base de modelo da V2 (ADR 0113 aceito pelo usuário 0): bloco por distância ou duração, com estimativa de planejamento, sem mudar templates nem alvos ainda.

**Entregue:**
- **Domínio (`WorkoutStructure.kt`):** `WorkoutBlock.workDistanceM`/`workEstSec` com XOR estrito (exatamente um de duração/distância; estimativa só com distância; distância só em `WORK`/`RACE_PACE`); `plannedSeconds` por estimativa; `fittedTo` por distância reduz repetições e depois só a recuperação — nunca corta metros, e uma repetição que não cabe é rejeitada (o `runCatching` de `DailyPrescriptionEngine.fittedStructure` degrada a sessão, como hoje); textos `steps()`/`describeBlock`/`describeWorkOnce` por distância (`1 km`, `800 m`, `1,5 km`) reusados pelos descriptors; `WorkoutStructure.version` default 2.
- **Persistência (`WorkoutStructureJson.kt`):** `CURRENT_VERSION = 2` (grava v2; aceita 1..2 e promove v1 em memória para a versão corrente); chaves `workDistanceM`/`workEstSec`; payload v2 sem estimativa ou com as duas formas decodifica `null` (nunca parcial).
- **Testes:** +9 em `WorkoutDistanceBlockTest` (XOR/validações, `plannedSeconds`, textos, descriptors com ciclo estimado, `fittedTo` por repetições/recuperação/rejeição) e +2 no codec (round-trip por distância; inválidos → `null`), além das asserções de versão atualizadas; escritos antes da implementação (TDD vermelho→verde).

**Verificação:** `:core:domain:check` + detekt verdes; `WorkoutStructureJsonTest` verde (após estabilizar o WIP concorrente de Health, que quebrou a compilação de testes de `core:data` no meio da rodada); lote afetado de `core:data` (migração/repositórios/PlanJson) verde exceto 1 falha alheia em `RoomCoachDataGatewayTest` (prontidão da fatia de Health em andamento, 145/146 do lote verdes); classes do app afetadas pela versão (`TodayViewModelPersistTest`, replan, Coach) verdes; `spotlessCheck` raiz verde. `:core:data:detekt` falha só em arquivos de Health da sessão concorrente. Totais canônicos de `TESTING.md`/`ROADMAP.md` não recalculados nesta fatia (árvore com WIP de Health ativo).

**Pendências:** F2 — pace por bloco em `PrescriptionTargets` (null-safe sem limiar); F3 — templates PEAK por distância (exige confirmação da calibração vigente no app); F4/F5 conforme ADR 0113.

## Sessão 2026-12-29 — Celebração da nota de aderência no guiado, importação e link no detalhe

**Objetivo:** fechar os caminhos de conclusão sem hook de celebração (guiado no app, importação global de arquivo e link no detalhe), reusando o `WorkoutFeedbackSheet` do Hoje; decisão do chefe: execução guiada elegível à nota, manual declarado continua sem nota.

**Entregue:**
- **Domínio/docs:** guarda do `WorkoutFeedbackCalculator` passa a barrar só `MANUAL`; guiado elegível com tetos de honestidade existentes (alvo não medido, ex. FC, limita a 4★). ADR 0111 §2.5 (emenda 29/12) + `R-FEEDBACK-02` no `SPORTS_SCIENCE` (rev. 1.63); `engineVersion` mantida (nota derivada, nada persistido a invalidar).
- **Guiado:** `GuidedSessionViewModel` carrega a grade após persistir (`forSession`, só arma com estrelas); tela segura o pop com o sheet no `Finished`, dismiss navega como antes; sem grade, comportamento atual byte-idêntico.
- **Importação global:** sucesso de vínculo/reparo no `ImportedRunPromptViewModel` arma a celebração (`forActivity`); o host mostra o sheet no lugar do `InfoDialog`; sem callback de navegação no host, o sheet vai sem “Ver a corrida”.
- **Link no detalhe:** após o vínculo ADR 0106, o controller arma a celebração a partir do derived recarregado e consome o notice (receipt/undo intactos); dismiss limpa só o evento.

**Verificação (só focados, serial — sem suíte completa, conforme pedido):** `WorkoutFeedbackCalculatorTest`, `WorkoutFeedbackFormatTest` (10), `GuidedSessionViewModelTest` (14), `GuidedPlayerScreenTest` (8), `ImportedRunPromptViewModelTest` (11), `ActivityDetailViewModelTest` verdes; `:app:detekt` verde (baseline `LongParameterList` do `ImportedRunPromptViewModel` atualizada para a nova assinatura); `spotlessCheck` verde; `check_docs` 5.903 `@Test`.

**Pendências:** smoke no aparelho dos três caminhos; micro-estrelas no histórico; supressão opcional do `ActivityReadingCard`; rodada única de `check` pós-merge.

## Sessão 2026-12-29 — Passos do treino V2: ADR 0113 proposto (blocos por distância e pace por bloco)

**Objetivo:** retomar a V2 (passos por distância + pace por etapa, como na referência visual) pelo passo protocolar de mudança de ciência/schema: o ADR, antes de qualquer código.

**Decisões aprovadas pelo usuário 0 nesta sessão:** (D1) guiado por **tempo estimado** pelo pace calibrado, sem GPS (ADR 0100 intacto, `distanceM` medido segue `null`); (D2) distância **só em race-pace/PEAK** — intervalado segue duração-primário 3–5 min/rep da matriz vigente; (D3) primer/strides **fora** do recorte (seguem template próprio).

**Entregue:**
- **ADR 0113** (`docs/adr/0113-blocos-por-distancia-e-pace-por-bloco.md`, status Proposto): modelo `workDistanceM` exclusivo × `workSec` + `workEstSec` de planejamento, JSON v2 com compat v1, `fittedTo` sem cortar metros; pace por bloco em `PrescriptionTargets` pelos multiplicadores de zona (calor uma vez, sem fator esteira, sem limiar = RPE/time-based); matriz template×primário; anti-escopo (sem novo `QualityKind`/primer/GPS/`G-PER-06` intacto/`BEGINNER` sem quality); 5 fatias de implementação (schema → pace por bloco → templates PEAK → briefing/UI → guiado) com gates e testes exigidos.
- **Índice:** `DECISIONS.md` revisão 2.49 + linha do ADR 0113 na tabela.

**Gates verificados no código:** G1 V1 aceita ✓ (29/12); G2 calibração — condição de código definida (`thresholdPace` presente, frescor 56d nas tiers do `CalibrationCalculator`), confirmação pessoal no app pendente antes da fatia de templates; G3 guiado decidido no ADR §2.4.

**Verificação:** nenhum código alterado nesta sessão (docs-only): `tools/check_docs.py` conferido após o registro (links e consistência do índice); arquivos da sessão concorrente de Health na árvore não tocados.

**Pendências:** aceite formal do ADR 0113 pelo usuário 0; confirmação da calibração vigente no app (gate da Fatia F3); implementação F1–F5 após o aceite.

## Sessão 2026-12-29 — Onda de UI + ADR 0112 (Hoje, Aderência, Story e Tendências/Comparar)

**Objetivo:** elevar o design system com o modelo source-owned do affectUI (adaptado a Compose/Android) e aplicar os novos componentes nas telas Hoje, detalhe da corrida (Aderência ao plano e Story da corrida) e Tendências/Comparar, após prints do aparelho real (S24U, dark).

**Entregue:**
- **Fundação de Design System (ADR 0112):** avaliação com links de affectUI, Stylebase for Android, AI Elements for Kotlin, Monarch, Stream Agents, Crow e A2UI Compose; decisão sem dependência externa de UI, adotando nativamente o modelo source-owned (`core/designsystem`, tokens como fonte de verdade, dark-first/light, a11y, reduced motion). `McActionShape` 16 dp substitui a pill nos botões (`McPrimaryButton`/`McSecondaryButton`/`McDangerButton` 52 dp padrão, piso 48 dp; `McTextButton` 48 dp garantido; secundário superfície+borda, foco 2 dp preservado). Novos `McSegmentedControl` (2–4 opções, `accentSoft`+borda, 48 dp, empilha em 200%/<300 dp), `McChoiceChip` (substitui `FilterChip`/`StudioPill`, check opcional, sem lima cheio) e `McCallout` (ACCENT/INFO/WARNING/SUCCESS/DANGER, ação opcional); `McMotion` centraliza reduced motion/focus ring. Docs: ADR 0112, `DESIGN_SYSTEM.md` 2.25/2.26, `DECISIONS.md` 2.48.
- **Hoje:** ordem saudação → erro → `ReadinessCard` → `RaceDayCard`/`NextWorkoutCard` → checklist/tips/sync/plano/carga; prontidão agora é o primeiro card e o check-in pendente fica no topo em `McCallout ACCENT` (pill “Check-in pendente”, `readiness-checkin-pending`/`readiness-checkin-action`, 48 dp; estado sem dados idem). `NextWorkoutCard` sem qualquer parâmetro/linha de prontidão (`today-readiness-summary` removido; teste garante ausência de “Prontidão” no card em árvore unmerged), sem rationale/briefing sempre visíveis (links compactos “Por que este treino?”/“Como executar” abrem os sheets; “Conversar sobre este treino” no rodapé), métricas agrupadas sem duplicar esforço, CTA primária única “Iniciar” full-width, “Trocar”/“Já corri” discretos, oferta de baixo impacto e aviso de conclusão em `McCallout`, clima compacto (empilha em 200%) e toggle de esteira preservado. Gauge maior em 200% e setas omitidas quando o texto quebra.
- **Aderência ao plano (`WorkoutFeedbackCard`):** cabeçalho compacto com ícone em cápsula `accentSoft`, overline/tipo e badge de confiança inline; herói com estrelas 36 dp + banda como título + frase de apoio; positivos em `surfaceInset` com `CheckCircle` verde e ponto de atenção em bloco próprio com `WarningAmber` âmbar (sem `titleMedium` punitivo); nota de confiança discreta; contrato do ADR 0111 preservado (nó TalkBack único/mesclado, badge visual-only, tags `workout-feedback-card`/`workout-feedback-open-activity`, celebração). Testes novos: `ActivityDetailScreenTest` +5 e golden `workout-feedback-attention-dark.png`.
- **Story da corrida (`StoryStudioSheet`/`ArtStudio*`):** esclarecido pelo usuário que a crítica era à cor de fundo da tela (não aos swatches de cores da arte). Sheet em `backgroundSubtle` com cards `McCardVariant.ELEVATED` e controles aninhados em `studioControlSurface` (`surface` dark/`surfaceInset` light), eliminando blocos pretos; abas/quadros/predefinições em `McSegmentedControl`/`McChoiceChip` (seleção sutil `accentSoft`+borda; lima só em CTA), avisos/erros em `McCallout`, checkerboard da prévia transparente suavizado no dark (borda `borderSubtle`; renderer/PNGs exportados intocados), alturas de prévia estáveis e responsivas (corrigido viewport de controles em telas baixas — o teste de rota em 320×470 falhava porque a prévia zerava a área rolável; `StoryStudioSheet` reserva espaço e `StoryPreviewSurface` aceita piso 88 dp). Testes: `ArtStudioContentTest` +2, `StoryStudioContentTest` +1; goldens da área regravados.
- **Tendências/Comparar:** `PeriodSelectorCard` com presets em `McSegmentedControl` full-width (`Role.RadioButton`, tags `compare-preset-start`/`compare-preset-month`, disabled lógico preservado, par customizado sem segmento selecionado) e mini cards A/B em `surfaceInset`+`borderSubtle`, raio 20 dp, faixa 14×3 dp lavanda/lima, mês em `titleLarge`, 72 dp/alvo preservado; `ComparisonChoiceChip` delega para `McChoiceChip`; `PeriodFilter` troca `FilterChip` por `McChoiceChip` em `FlowRow`/`selectableGroup`; `ComparePeriodsEntryCard` com tile calmo `surfaceInset`; sem hex solto. Testes de regressão em `PeriodComparisonScreenTest`/`TrendsScreenTest`; goldens `period-comparison-*`/`trends-*` regravados.
- **Testes/goldens/docs:** total canônico **5.769 `@Test`** (+10 líquidos; app 3.158, core:domain 1.927, core:data 453, core:model 84, core:coach-contract 31, proxy 116); 143 goldens regravados + 1 novo (`workout-feedback-attention-dark.png`, 235 PNGs) após inspeção visual (revisão por folhas de contato e PNGs-chave); docs `TESTING.md` 1.132, `ROADMAP.md` 1.193, `DECISIONS.md` 2.48, `DESIGN_SYSTEM.md` 2.26, ADR 0112 e este `PROGRESS.md`. Sem commit.

**Verificação:** focado por especialista (Hoje 12 classes; Activity/Story/Trends UI e goldens das áreas; `ActivityDetailScreenTest.forwards...` corrigido após falha de viewport em tela baixa; `StoryStudioContentTest`/`ArtStudioContentTest` verdes); `./gradlew spotlessApply spotlessCheck` verdes; `./gradlew check :app:assembleDebug` **verde em 1m52s (249 tarefas)** — `koverVerify`/detekt/FIT 90,91% (590/649) verdes (rodada anterior falhou só no flake pré-existente `CoachLivreChatViewModelTest`, timeout de 5 s, provado verde isolado); `./gradlew :app:verifyRoborazziDebug` **verde em 2m48s**; `tools/check_docs.py` OK. Sem mudança de domínio, schema (Room v36), motor, ciência ou rede; sem dependência nova.

**Pendências:** validação visual no aparelho do usuário (instalar APK novo e conferir Hoje/Comparar/Story/Aderência no S24U); commit/push ficam a critério do usuário; `tutorial-dark/light` seguem com sobreposição pré-existente no card ilustrativo do tour (não introduzida nesta onda; registrada para fatia própria).

## Sessão 2026-12-29 — Close-out de integração (Passos do treino + Trends/Story/ADR 0111)

**Objetivo:** fechar a verificação completa da `dev` após as Fatias 1–4 dos Passos do treino e as integrações concorrentes (Trends 5a/5b/6, Story modelo Pôster ADR 0110, merge da nota de aderência ADR 0111).

**Entregue:**
- **Detekt zerado:** extração pura de helpers de `TrendsPresentation.volumeSummary` (`weeksWithUnmeasuredDistance`/`totalKilometers`/`totalStateOf`/`yStepFor`/`labelSpacingFor`, complexity 23/20 → verde), última issue restante após as supressões justificadas de `LongParameterList` (`44effe47`).
- **Documentação:** totais/versões de `TESTING.md` (1.130, 5.759 `@Test`) e `ROADMAP.md` (1.191) já atualizados pelas sessões donas incluindo as fatias dos Passos; esta seção registra a rodada final.

**Verificação:** `./gradlew check spotlessCheck` **VERDE em 3m50s (226 tarefas)** com a árvore limpa e `:app:assembleDebug` verde (18s); `tools/check_docs.py` OK (Room v36, weekly-plan-v22, 5.759 `@Test`); `:app:detekt` verde. Falhas ambientais no caminho, sem relação com código: 1 failure sob carga em `ActivityDetailViewModelTest` (mapStyle) verde isolado e verde na rodada final; 2 mortes de daemon Gradle por `stop` de sessões paralelas no mesmo user-home durante builds longas — a rodada verde foi refeita na janela sem builds concorrentes. O usuário 0 confirmou em 29/12/2026 que a validação plena/suíte completa já foi rodada e todos os testes passaram (verdes).

**Pendências:** aceite da V1 dos Passos pelo usuário 0 no aparelho (gate da V2 por distância/pace, ADR próprio); migração do `CoachApplyWorkoutCard` e remoção de `steps: List<String>` em fatia própria com grep zerado; push da `dev` executado ao fim desta sessão.

## Sessão 2026-12-29 — Auditoria Tendências — Fatia 5b (UX do Comparar)

**Objetivo:** fechar a Fatia 5b da auditoria de Tendências: tornar o Comparar mais escaneável e menos denso (resumo estruturado, notas só quando incompletas, seletor compacto, nota parcial fora dele, metodologia na ajuda), sem tocar domínio, schema, motor, rede ou ADR.

**Entregue:**
- **Resumo escaneável:** `PeriodComparisonNotes`/`PeriodComparisonFormat` com `SummaryRowUi(label, aValue, bValue, delta: FormattedDelta?, bSuffix, note)` e `summaryRows(...)` na ordem Volume por semana → FC média → Ritmo/Economia Rua → Ritmo/Economia Esteira, só métricas comparáveis; delta tipado; `bSuffix` "até dia N" com B parcial; `note` de cobertura só quando incompleta; `summaryLines` removido. `ComparisonSummaryCard` renderiza linhas estruturadas em estilo tabular com `DeltaPill` e `testTag("compare-summary-row")`, empilhando em `largeText`; fallback “Sem métricas comparáveis...” preservado.
- **Notas menos densas:** `coverageNote` agora `String?` (null quando cobertura completa dos dois lados; mantém incompleta/zero/amostra pequena); `totalsFootnote` não emite mais “Variação de +X% sobre Mês.” quando completo (mantém notas parciais e de lado ausente); `sampleNote` inalterado (piso).
- **Seletor compacto + nota parcial fora dele:** `PeriodSlotCard` `heightIn(min=72.dp)`/padding 12×10 dp/alvo ≥48 dp; removida a frase longa “A é a base e B é comparado a A...” (legenda só de mês único quando `availableMonths.size <= 1`); `partialNote` saiu do `PeriodSelectorCard` para `PartialNoteCard` próprio (`testTag compare-partial-note`, mesmo visual/cópia) logo após o summary (ou após o hero quando A==B).
- **Metodologia na ajuda:** `ComparisonHelpSheet` ganhou itens curtos: A base × B comparado; “1º mês × atual” é o primeiro mês com corridas × mês atual (não acumulado) e “Mês a mês” é anterior × atual; mês em andamento (totais sem delta, taxa semanal pela janela observada, oculta em janela curta); cobertura só sinalizada quando incompleta; piso de 3 corridas por período para FC/ritmo/economia; corridas sem modalidade fora de rua/esteira; gráficos (uma métrica por vez/escala); dado ausente = diferença não calculada; limites de FC/ritmo/economia preservados. Parágrafos genéricos de método removidos de `VolumeComparisonCard`/`IntensityComparisonCard`/`EconomyTrendCard`/`EvolutionChartCard`, mantendo avisos honestos (parcial, cobertura incompleta, janela curta, escala ampliada, eixo/unidade, piso, mês fora da janela).
- **Testes:** +4 líquidos (`PeriodComparisonFormatTest` 24→25; `PeriodComparisonScreenTest` 27→30); focado 64 verdes (`PeriodComparisonFormatTest` 25 + `PeriodComparisonScreenTest` 30 + `PeriodComparisonViewModelTest` 9). Total canônico real **5.704 `@Test`** (`app` 3.119, `core:domain` 1.905, `core:data` 450, `core:model` 84, `core:coach-contract` 30, proxy 116) = 5.700 + 4.
- **Docs:** `ROADMAP` 1.191 (P1-07), `TESTING` 1.129, `PROGRESS`. Sem commit, acessibilidade, domínio, schema, motor, rede ou ADR novo.

**Verificação:** 64 focados verdes (Format 25 + Screen 30 + VM 9); `spotlessCheck` verde; 12 goldens `period-comparison-*` regravados após inspeção visual (`dark`, `light`, `economy-{dark,light}`, `evolution-{dark,light}`, `intensity-{dark,light}`, `volume-{dark,light}`, `narrow-200-dark`, `narrow-200-top-dark`; seletor compacto, nota parcial movida, resumo estruturado, notas/parágrafos reduzidos); zero drift fora do Comparar (`TrendsScreenshotTest` + `TrendsFullScreenshotTest` + `WeeklyReviewScreenshotTest`, 13 testes verdes); sem correções mecânicas/bugs. Obs.: parte da 5b já estava commitada em `ebc9969a`; trabalho concorrente no working tree não faz parte desta entrega e não foi tocado.

**Pendências:** validação plena (`./gradlew check`/`koverVerify`/aparelho) não rodada para preservar memória.

## Sessão 2026-12-28 — Auditoria Tendências — Fatia 6 (determinismo, cobertura e goldens)

**Objetivo:** fechar a Fatia 6 da auditoria de Tendências: eliminar relógios/fusos implícitos e vazamentos de escopo nos testes de ViewModel (6a), ampliar cobertura de Comparar/revisão, navegação real e goldens light/vazios (6b), sem tocar produção, schema, motor, rede ou ADR.

**Entregue:**
- **6a — Determinismo e ciclo de vida (testes de ViewModel, sem produção):** `TrendsViewModelTest` usa relógio/fuso fixos (`FIXED_TODAY = 2026-10-30`, `FIXED_INSTANT = 2026-10-30T12:00:00Z`, `zone = America/Sao_Paulo`; `viewModel()` default com `fixedTime()`; `activity()` com `2026-10-29T12:00:00Z`); zero `LocalDate.now`/`Instant.now`/`ZoneId.systemDefault`/`FakeTimeProvider()` no arquivo; ViewModels registrados e `viewModelScope.cancel()` + `joinAll()` no `tearDown` antes de `database.close()`; helper `awaitState` com `withTimeout(5s)` em todas as esperas; 24 testes/102 asserts preservados. `PeriodComparisonViewModelTest` (tempo fixo 2026-05-25) recebeu o mesmo cleanup (`cancel`+`joinAll` antes do close) e `awaitState` com timeout padronizado; 9 testes/74 asserts preservados.
- **6b — Cobertura, navegação e goldens (testes/Compose-test, sem produção):**
  - `PeriodComparisonScreenTest` +13: picker B abre/seleciona e reporta mês de B; mês do outro slot desabilitado ignora tap; dismiss do sheet via scrim (`close_sheet`) e reabertura; preset “Mês a mês” desabilitado com ≤2 meses; hero cobertura incompleta sem delta; janela semanal curta sem delta bruto; distância ausente em A/B/ambos; resumo sem métrica comparável; modalidade vazia/nota de modalidade desconhecida; economia <3 sem gráfico; mês fora da janela de 24 meses; asserts extras de mês único (A e B · Fev, chip DURATION, descrição em minutos 1h30).
  - `PeriodComparisonFormatTest` +7: `periodStatus` (vazio parcial/fechado, startedOn+parcial, 1 dia, fechado); `partialNote` nulo/janela curta; `weeklyShortWindowNote` um/dois meses e sem distância; notas de lado ausente/cobertura com singular/plural; descrições `DURATION`/vazia; marcadores compartilhados + economia de esteira.
  - `WeeklyReviewFormatTest` +3: copy exata por `WeeklyReviewObservationKind`, singular de 1 noite/1 dia, ausência sem zeros fabricados (zero-plan/zero-short-night).
  - `PeriodComparisonScreenshotTest` +2 goldens light: `period-comparison-volume-light.png`, `period-comparison-intensity-light.png`.
  - `TrendsScreenshotTest` +4: goldens `trends-empty-dark.png`, `trends-empty-light.png`, `trends-no-load-dark.png` (+ `emptyStateShowsTheHonestCopy`, sem PNG); `FirstRunTipStore.reset()` para determinismo do tip; sem-carga com `LoadEmptyCard` + volume.
  - Novo `TrendsComparisonNavigationTest` +1: `rememberNavController` + `NavHost` reais com `TrendsContent` → `PeriodComparisonContent`: toca `trends-compare-entry` → `compare-list`; `compare-back` volta para `trends-compare-entry`.
- **Contagem:** +30 testes na fatia (5.670→**5.700 `@Test`**; app 3.115, core:domain 1.905, core:data 450, core:model 84, core:coach-contract 30, proxy 116) — `PeriodComparisonScreenTest` 14→27 (+13), `PeriodComparisonFormatTest` 17→24 (+7), `WeeklyReviewFormatTest` 16→19 (+3), `PeriodComparisonScreenshotTest` 10→12 (+2), `TrendsScreenshotTest` 3→7 (+4), `TrendsComparisonNavigationTest` 0→1 (+1); `TrendsViewModelTest` 24 e `PeriodComparisonViewModelTest` 9 inalterados.
- **Docs:** `ROADMAP` 1.190 (P1-07), `TESTING` 1.128, `PROGRESS`. Sem commit, acessibilidade, produção, schema, motor, rede ou ADR novo.

**Verificação:** focado de 6 classes = 104 testes verdes (24+9+27+24+19+1); correção mecânica só de teste (`PeriodComparisonNotes.weeklyShortWindowNote` em vez do facade `PeriodComparisonFormat` em 5 chamadas — produção intacta; avaliar simetria do facade em fatia futura, não necessário); `spotlessCheck` verde (apply só em testes da fatia); `recordRoborazziDebug` de `TrendsScreenshotTest` + `PeriodComparisonScreenshotTest` criou **5 PNGs novos** (`trends-empty-dark`, `trends-empty-light`, `trends-no-load-dark`, `period-comparison-volume-light`, `period-comparison-intensity-light`) e **0 existentes alterados** (SHA-256 de 222 arquivos antes/depois); `verifyRoborazziDebug` dos 4 suítes (Trends, TrendsFull, WeeklyReview, PeriodComparison) verde; regressão 5a `TrendsScreenTest` + `TrendsPresentationTest` 66 testes verdes; `check_docs` e `git diff --check` verdes. Obs.: mudanças concorrentes no working tree (`story/*`, Art PNGs) não fazem parte desta entrega e não foram tocadas.

**Pendências:** Fatia 5b (opcional UX do Comparar: seletor compacto/ressalvas mais escaneáveis) e validação manual/plena de integração seguem abertas.

## Sessão 2026-12-28 — Modelo Pôster na Arte (ADR 0110)

**Objetivo:** implementar o modelo aditivo `ArtTemplate.POSTER` ("Pôster") aprovado no ADR 0110 — arte 9:16 primária (também 4:5/1:1) com foto full-bleed sem scrim por preset, tipografia editorial própria, rota bare, rodapé com logo MeuCoach + dispositivo real — sem schema, migração, rede, dependência nova, bump de codec ou mudança de motor/dados de treino.

**Entregue:**
- **Domínio:** `ArtTemplate.POSTER` aditivo (`TOP, CENTER, BOTTOM, STACK, POSTER`; default `TOP`), `StoryPlan.deviceName`/`StoryPlanInvariants.deviceName` opcionais propagados/trimados em `calculate`, `calculateWithoutRoute` e invariantes; `ArtLayoutSpec.POSTER_*` (fatores 1,00/0,88/0,64; margem 24; tipografia 46/600/+0,10 em, 240/900/−0,01 em, unidade 88/700/gap 28, valor 92/700, coluna gap 48, extras 30/500; rota 400/linha 12; ícone 0,68/máx. 220; logo 90; wordmark 72/800; device 28/gap 20/30/500 + gap 32; `POSTER_LABEL_ALPHA=255`). Codec/store continuam **v5** sem campo novo; sem schema/migração.
- **Layout/renderer:** `ArtTextLayout` ganhou `weight: Int?` + `letterSpacingEm`; `ArtCardLayout.labelAlpha`, `ArtBrandLayout.device`/`ArtDeviceLayout`, `ArtLayoutText.deviceName`; `ArtLayoutEngine.posterTemplate` (layout extraído para `PosterArtLayout.kt` para passar no detekt, com `PreparedFrame` sem parâmetro `device` extra e pixels/comportamento idênticos) mede e posiciona os blocos nos 3 formatos × 80/100/130% (safe area, margem 112, auto-fit, colunas, extras, rota 400/352/256, rodapé logo/wordmark + dispositivo, bloco `BRAND` móvel); `artTextPaint` específico da arte preserva `storyTextPaint` default; `StoryArtRenderer`/`StoryArtDraw` desenham rótulos alpha 255, rota bare de 12 px sem casca/glow/marcadores (`StoryRouteSurface.POSTER`), ícone sem casca no fallback sem GPS e rodapé com `logo_mc`/wordmark + `watch`; `ArtContrast.warning`/`photoWarning`/`routeWarning(..., bareRoute=false)` compara a rota bare aos extremos claro/escuro do checkerboard (consultivo).
- **Foto viva:** `PhotoStoryFrameRenderer` em paridade no Pôster (device, peso/tracking via `artTextPaint`, `labelAlpha` 255, rota bare), mantendo pin do corredor e HUD `KM · tempo` como antes e caminho legado intacto; `ArtLayoutTextFactory` leva `deviceName` normalizado (`deviceNameOrNull`).
- **UI:** pill “Pôster” (5º modelo, tag `art-template-poster`, `templateLabel`); `ArtPhotoController.selectTemplate(POSTER)` aplica atomicamente `GEIST`/`WHITE`/`CORAL`/scrim `OFF` preservando fundo/foto, formato, extras, escala, offsets e traçado; outros templates só trocam template; preset editável; `ArtStudioContent` passa `bareRoute = template == POSTER` ao contraste.
- **Testes/goldens:** testes novos/ajustados em domínio (`ArtLayoutTest`, `ArtLayoutSpecTest`, `ArtRecipeTest`, `StoryPlanCalculatorTest`), layout/renderer/contraste/foto viva (`ArtLayoutEngineTest`, `StoryArtRendererTest`, `StoryArtPhotoRendererTest`, `PhotoStoryFrameRendererTest`, `ArtContrastTest`, `StoryTypographyTest`) e UI (`ArtStudioContentTest`, `ActivityDetailViewModelArtPhotoTest`); 3 goldens novos (`art-photo-9x16-poster.png`, `art-photo-9x16-poster-nodevice.png`, `art-png-4x5-poster.png`) e 1 regravado (`art-studio-tab-stack-dark.png`, único diff = pill “Pôster” ao lado de Empilhado); demais goldens de arte/foto viva byte-idênticos. Correção de integração: import `kotlin.math.roundToInt` em `PhotoStoryFrameRendererTest` e fixture de coluna longa (`1:45:02` exato + `11:45:02` limitado à largura).
- **Docs:** `ADR 0110` (Aceito e implementado; D1–D6, desvios/notas), `DESIGN_SYSTEM.md` 2.24, `DECISIONS.md` 2.47, `ROADMAP.md` 1.189 (P3-14 concluída), `TESTING.md` 1.127 e este `PROGRESS.md`; `PRODUCT.md` 1.13 conferido sem pendência. Sem `.env`, dados reais ou dependência nova.

**Verificação:** `:core:domain:test` focado (4 classes) verde; `:app:testDebugUnitTest` focado em 9 classes de story (131 testes) verde; `ArtStudioContentTest` + `ActivityDetailViewModelArtPhotoTest` verdes; `verifyRoborazziDebug` de `ArtPngScreenshotTest` + `StoryStudioScreenshotTest` + `PhotoStoryScreenshotTest` (40 testes) verde (3 goldens novos, 1 regravado, demais byte-idênticos); `:app:assembleDebug` e `:core:domain:check` (Kover/detekt/FIT **90,91% 590/649**) verdes; `:app:detekt` sem achados nos arquivos da fatia (tarefa ainda falha por 3 achados de código concorrente/pré-existente fora da fatia — `PeriodComparisonFormat.kt` LongParameterList, `TrendsPresentation.kt` CyclomaticComplexMethod, `WeeklyReviewAssembler.kt` LongParameterList — não tocados); `spotlessCheck` verde nos arquivos da fatia (inclusive `PosterArtLayout.kt`, novo arquivo da refatoração de layout para passar no detekt, com `PreparedFrame` sem parâmetro `device` extra e pixels/comportamento idênticos; `spotlessKotlinCheck` global ainda acusa apenas `TrendsViewModelTest.kt`, WIP concorrente não tocado); total real do working tree pelo `tools/check_docs.py` = **5.670 `@Test`** (inclui WIP concorrente fora da fatia). **Não executados nesta rodada:** `check` completo, `verifyRoborazziDebug` completo (todos os goldens do app), `koverVerify` do app e validação visual/em aparelho (concorrência/memória/WIP externo).

**Pendências:** validação visual/em aparelho com o usuário 0 (foto real, transparente e 9:16); `check` completo, `verifyRoborazziDebug` completo (todos os goldens do app) e `koverVerify` do app; nenhuma pendência funcional conhecida da fatia.

## Sessão 2026-12-28 — Auditoria Tendências — Fatia 5a (hierarquia, estados, volume/adesão/heatmap)

**Objetivo:** fechar a Fatia 5a da auditoria de Tendências: corrigir hierarquia/copy e estados (carga vazia, vazio geral, revisão sem carga), tornar volume/adesão/heatmap/marcas honestos e alinhados, sem tocar schema/motor/rede/ADR.

**Entregue:**
- **Domínio (`ActivityTrendsCalculator`):** heatmap cobre exatamente `consistencyDays` dias terminando hoje (não mais alinhado à segunda; `activeDays` do heatmap bate com `consistency`); `daysSinceLastRun` usa todo o histórico de corridas `RUNNING`/`TREADMILL` `<= today` (fora da janela também conta).
- **Apresentação (`TrendsPresentation.kt`):** `volumeSummary` trata a última semana como atual e a deixa fora de `averageKilometers`/`bestWeek` (só semanas fechadas); total/caption `km no período`/`km medidos no período`/`sem distância medida`; novo `averageHint="semanas fechadas"`. Novo `planCompletion(completion) -> PlanCompletionPresentation(chartValues, zeroWeeksText)`: `0.0` preservado no gráfico (só `null` = sem plano é lacuna) e texto explícito de semanas com 0% (`0% em 26/10: 0 de 4 sessões concluídas` / `0% em 2 semanas: ...`).
- **UI (`TrendsScreen`/cards/`MeuCoachApp`):** cabeçalho “Sua evolução” + subtítulo “Como seu treino evoluiu ao longo das semanas. É tendência, não prescrição.” (sem “42 dias”/“Carga de treino” no topo); ordem erro → cabeçalho → Comparar → `Carga de treino` (`LoadSummaryCard` sem overline “CARGA DE TREINO” + ACWR + PMC juntos; sem carga → `LoadEmptyCard` inline “Sem dados de carga ainda”, sem ACWR/PMC; removido “Evolução da carga · 42 dias” do fim) → Revisão (overline “REVISÃO DA SEMANA” removido do card; só aparece sem carga se tiver conteúdo) → `Atividades` (header novo; filtro renomeado “Período” com legenda “Muda o período de volume, hábito e economia. Carga e equilíbrio têm janelas próprias.”) → Prontidão. “Suas melhores marcas · até hoje” (título interno “Seus melhores trechos” removido; legenda “Considera todo o histórico, não só o período escolhido. Não é uma meta.”). Estado vazio geral: “Ainda não há corridas para mostrar” + `FirstRunTipCard` (“Importar corrida” → `onImportClick`, wired em `MeuCoachApp` para `navigateToTab(Activities)`) + botão secundário “Fazer check-in” (`testTag trends-empty-checkin`). `PlanCompletionCard`: título “Sessões concluídas”, `chartValues` do presentation e `zeroWeeksText` (tag `plan-zero-weeks`). Heatmap na UI alinhado por semana calendário (segunda–domingo) com âncora na segunda da primeira data. Estado sem carga desacoplado de atividades/revisão/prontidão (lista renderiza com `LoadEmptyCard` e blocos existentes; sem conteúdo → vazio geral).
- **Testes:** +16 `@Test` — `core:domain` +2 em `ActivityTrendsCalculatorTest` (heatmap exato 42/182 com borda e `daysSinceLastRun` fora da janela) e `app` +14 (`TrendsPresentationTest` +7 volumeSummary/planCompletion; `TrendsScreenTest` +7 regressões: sem carga com corridas + `load-empty-card`, vazio geral CTAs, semana atual fora de média/melhor (10/6/30→8,0/10,0), heatmap janela não-segunda alinhado, 0% visível, revisão EMPTY oculta sem carga, revisão com conteúdo sem carga); 15 ajustados (2+4+9). Classes: `ActivityTrendsCalculatorTest` 18, `TrendsPresentationTest` 20, `TrendsScreenTest` 46. Total real do working tree **5.670 `@Test`** pelo script (+16 da fatia; +29 de sessões concorrentes fora da fatia).
- **Docs:** `ROADMAP` 1.188 (P1-07), `TESTING` 1.126, `PROGRESS`. Sem commit, acessibilidade, schema, motor, rede ou ADR novo.

**Verificação:** testes focados verdes (domínio + 4 classes de app); `spotlessCheck` verde (após apply, incluiu formatação de story concorrente); goldens `TrendsScreenshotTest` + `TrendsFullScreenshotTest` + `WeeklyReviewScreenshotTest` = 9 PNGs regravados após inspeção (`trends-{dark,light,charts-dark,volume-dark,efficiency-dark,readiness-dark}` e `trends-weekly-review-{dark,light,narrow-dark}`; mudanças esperadas de hierarquia/copy/overline/PMC no topo/heatmap); `PeriodComparisonScreenshotTest` 10/10 zero drift; `check_docs` e `git diff --check` verdes. Obs.: mudanças concorrentes no working tree (`story/*`, `ArtPngScreenshotTest`, PNGs art) não fazem parte desta entrega e não foram tocadas.

**Pendências:** golden `trends-volume-dark.png` não enquadra o rodapé do Volume/“Sessões concluídas” (coberto por testes de UI; avaliar em fatia futura); Fatia 5b (opcional UX do Comparar: seletor compacto/ressalvas) e Fatia 6 (testes/confiabilidade: determinismo de relógio, cancelamento de escopos, picker/estados parciais, goldens light, navegação real, validação plena) seguem abertas em sessões próprias.

## Sessão 2026-12-28 — Auditoria Corridas/Detalhe — Fase 5/PER-02: emissão progressiva do detalhe

**Objetivo:** fechar a pendência PER-02: abrir o detalhe mostrando a corrida (hero/métricas/avisos) antes de perfil, receita, arte e projeções derivadas; paralelizar as etapas restantes e evitar placeholders falsos de seção ausente.

**Entregue:**
- **ViewModel:** `loadInitialDetail` emite estado parcial (`isLoading=true`, `activity` preenchida) logo após `openActivityWithModalityHeal`; perfil, receita do Story, arte/foto e derivação rodam em corrotinas paralelas (`async`/`coroutineScope`); avatar/sexo/intro aplicam em paralelo; `retryLoad` mantém a atividade parcial, limpa o erro e volta a `isLoading=true`; falha parcial preserva hero e oferece retry; edição de modalidade concorrente é detectada (`modalityEpoch`) e a derivação final usa a atividade mais recente.
- **Deriver:** `ActivityDetailDeriver.derive` paraleliza plano do Story, comparação, insights, zonas, gráfico, rota, calibração, vínculo e próximo passo; `GetSessionComparison`/`StorySessionResolver` continuam determinísticos.
- **UI:** `ActivityDetailContent` mostra hero, métricas e avisos de importação com `LoadingRow` enquanto `isLoading=true`; cards derivados (leitura, comparação, gráfico, zonas, calibração, rota, Story, trechos/feedback/modalidade) só entram quando o estado final chega, sem piscar “Gráfico/Zonas indisponíveis”; em falha parcial mostra hero + card de erro/“Tentar novamente”; cabeçalho desabilita apagar durante a carga; estado final permanece idêntico (goldens de detalhe verificados).
- **Testes:** +3 `@Test` — `ActivityDetailViewModelTest` cobre emissão parcial bloqueando a receita num latch e a conclusão com insights/chart/plano; `ActivityDetailScreenTest` cobre hero+loading sem placeholders falsos e hero+erro com retry; `retry load clears...` agora também garante que a atividade parcial sobrevive à falha. `ActivityDetailViewModelArtPhotoTest` segue verde.
- **Docs:** `AUDITORIA` atualizada (PER-02 sai das pendências); `ROADMAP`/`TESTING` ficam para o fechamento da sessão concorrente de Tendências/arte, que está com esses arquivos em edição/dirty na árvore.

**Verificação:** em worktree limpo em `a6359460` + os 3 arquivos de produção/2 de teste: `spotlessCheck`, `:app:lintDebug` e focados (`ActivityDetailViewModelTest`, `ActivityDetailScreenTest`, `ActivityDetailViewModelArtPhotoTest`) verdes; `verifyRoborazziDebug --tests "*ActivityDetailScreenshotTest"` verde; no worktree compartilhado o `detekt` acusou apenas `WeeklyReviewAssembler` (`LongParameterList`) pré-existente de outra sessão e o HEAD `814932e5` está temporariamente sem compilar `ArtLayoutEngine` (POSTER) por trabalho concorrente em andamento.

**Pendências:** UIX-15 strings, UIX-13 espaçamentos, PER-08 LazyColumn do Studio, PER-11 paginação/LIMIT, resquícios ARQ-06, validação física; registrar PER-02 em ROADMAP/TESTING quando a sessão concorrente liberar os arquivos.


## Sessão 2026-12-28 — Auditoria Tendências — Fatia 4 (Comparar honesto + fatiamento da tela)

**Objetivo:** fechar a Fatia 4 da auditoria de Tendências: tornar o Comparar de períodos numericamente honesto na formatação (unidades por semana e totais parciais sem delta falso), renomear o preset enganoso e fatiar `TrendsScreen.kt` em cards + apresentação pura sem mudar copy/aparência, sem tocar domínio/schema/motor/rede/ADR.

**Entregue:**
- **4a — Comparar períodos honesto:** `PeriodComparisonNumberFormat.kt` e `PeriodComparisonNotes.kt` (novos) dividem o formatador; `PeriodComparisonFormat.kt` mantém a API interna delegando aos helpers; direção tipada (`FormattedDelta`/`TrendDirection`) derivada do valor arredondado exibido (sem parse de string; `directionFromText` removido). Pill do hero em mês parcial: percentual → `"+62% por semana"`, absoluto → `"+4,5 km/semana"`; caption parcial `"+4,5 km/semana"`; mês fechado inalterado (`+X%`/`+X km`). Deltas brutos de "Distância total" e "Tempo total" suprimidos quando `isPartial` (`direction = FLAT`); nota de Tempo total parcial deixou de citar taxa semanal ("Totais de janelas diferentes; diferença não calculada."); Distância total mantém nota apontando para taxa por semana. Linha "Distância por semana" ganhou delta com unidade `"+4,0 km/semana"` (valores seguem "X,X km" pois o rótulo diz por semana). Preset `SINCE_START` renomeado na UI de "Desde o início" para **"1º mês × atual"** (enum intacto; não compara acumulado).
- **Regressão 200% (QA):** o pill mais largo esmagava o overline do hero a 200% de font scale (largura 0, valor fora do viewport); corrigido em `PeriodComparisonCards.kt` empilhando overline+pill apenas em `largeText` (`fontScale >= 1.5`), mantendo o layout normal; teste de 200% passou. Correção mecânica de QA: constante privada `PT_BR`→`COMPARISON_PT_BR` em `PeriodComparisonCards.kt`/`PeriodComparisonChartCards.kt` para evitar conflito de pacote com `TrendsPresentation`.
- **4b — Fatiar `TrendsScreen.kt`:** 1.586→279 linhas (mantém `TrendsScreen`/`TrendsContent`/`LoadDetails`); cards movidos para `TrendsLoadCards.kt`, `TrendsVolumeCards.kt`, `TrendsActivityCards.kt`, `TrendsEconomyCards.kt`, `TrendsIntensityCards.kt`, `TrendsReadinessCard.kt`. `TrendsPresentation.kt` (novo, puro sem Compose/Android) com `volumeSummary`, `economyGroups` (Rua→Esteira, piso 3, stats/copy), `consistency`, `acwrCopy` (7 status/tons), `pmcStep`, constantes/formatadores internos; `IntensityBar` internal preservado; zero mudança de copy/tags/contentDescriptions/semântica; goldens de Tendências/Revisão byte-idênticos.
- **Testes:** +15 `@Test` — novo `TrendsPresentationTest` (13 testes puros), `PeriodComparisonFormatTest` +1, `PeriodComparisonScreenTest` +1; 92/92 nas 5 classes focadas (inclui 200%) verdes; total real do working tree **5.625 `@Test`** (+15 da fatia; +19 de outras fatias/concorrentes no working tree, não desta entrega).
- **Docs:** `ROADMAP` 1.186 (P1-07), `TESTING` 1.125, `PROGRESS`. Sem commit, acessibilidade, domínio, schema, motor, rede ou ADR novo.

**Verificação:** 92/92 testes verdes nas 5 classes focadas; `spotlessCheck` verde (após apply em `PeriodComparisonCards`/`Format`/`NumberFormat` e `TrendsPresentation`); goldens: zero drift em `TrendsScreenshotTest`/`TrendsFullScreenshotTest`/`WeeklyReviewScreenshotTest`; 4 PNGs do Comparar regravados via `PeriodComparisonScreenshotTest` (`period-comparison-dark.png`, `period-comparison-light.png`, `period-comparison-volume-dark.png`, `period-comparison-narrow-200-top-dark.png`; mudanças esperadas: label do preset, pill/caption por semana, deltas de totais parciais removidos/nota, 200% com hero empilhado); outros 6 PNGs de Comparar byte-idênticos; `check_docs` e `git diff --check` verdes. Obs.: mudanças concorrentes no working tree fora da fatia não fazem parte desta entrega e não foram tocadas.

**Pendências:** Fatia 5 (hierarquia/estados de Tendências) e Fatia 6 (testes/confiabilidade) seguem abertas em sessões próprias; validação plena (`check`/`assembleDebug`/lint) na integração; nada mais aberto nesta fatia.

## Sessão 2026-12-28 — Auditoria Tendências — Fatia 3b (erro/retry + prontidão única)

**Objetivo:** fechar a Fatia 3b da auditoria de Tendências: unificar a prontidão histórica em `TrendsUiState`, adicionar erro/retry nos dois ViewModels no padrão do Hoje e corrigir o TOCTOU do Comparar, sem mudar domínio, schema ou rede.

**Entregue:**
- **Estado/prontidão única:** `TrendsUiState` ganhou `readinessHistory: List<ReadinessHistoryDay>` e `errorMessage: String?`; a prontidão de 14 dias é calculada na base pesada off-main a partir de `PersistedTrainingSignals` (check-ins/métricas), reagindo a check-ins/métricas; perfil nulo → lista vazia. `ReadinessHistoryViewModel.kt` e `ReadinessHistoryViewModelTest.kt` foram removidos (cenários migrados para `TrendsViewModelTest`); `TrendsScreen` lê `state.readinessHistory` (sem `historyViewModel`).
- **Erro/retry nos dois ViewModels (padrão do Hoje):** `retryTick` + `flatMapLatest` + `onEach { lastGood }` (`@Volatile`) + `.catch { emit(errorState) }` antes do `stateIn`; preserva o último estado bom com `errorMessage`; sem último bom → `isLoading=false` + erro (Tendências preserva o `period` selecionado); copy não técnica (“Não foi possível carregar suas tendências. Tente de novo.” / “Não foi possível comparar seus períodos. Tente de novo.”); `retry()` reexecuta e novo estado bom limpa o erro; `selectPeriod` continua leve/no-op para o mesmo período.
- **TOCTOU do Comparar:** seleção de meses/presets via `MutableStateFlow.update` sobre `selection` (sem ler `uiState.value`); cache `@Volatile lastAvailableMonths` valida mês inválido/do outro slot; presets, bloqueio do outro slot e A≤B preservados; teste de chamadas rápidas consecutivas.
- **UI de erro:** `McErrorState` (“Tentar de novo”) com tags `trends-error-card`/`trends-error-retry` e `compare-error-card`/`compare-error-retry`; sem último estado bom o card substitui os empty states de perfil/corridas; com último estado bom aparece no topo mantendo o conteúdo; loading tem precedência; `errorMessage == null` não altera layout.
- **Testes:** 85 testes nas 4 classes (`TrendsViewModelTest` 24, `PeriodComparisonViewModelTest` 9, `TrendsScreenTest` 39, `PeriodComparisonScreenTest` 13) verdes; 2 ajustes mecânicos de fixture (criar ViewModel antes de fechar o Room nos testes de erro; sem mudança de produção); total canônico **5.591 `@Test`** (`app` 3.018, `core:domain` 1.893, `core:data` 450, `core:model` 84, `core:coach-contract` 30, proxy 116) = **+11 líquidos em `app`** frente aos 5.580 já documentados (que incluíam +13 concorrentes) — migração/novos testes menos a remoção do teste da VM de prontidão.
- **Docs:** `ROADMAP` 1.185 (P1-07), `TESTING` 1.124, `PROGRESS`. Sem ADR novo, schema, motor, rede ou dependência.

**Verificação:** 85 testes das 4 classes verdes; `spotlessCheck` verde; `verifyRoborazziDebug` de `TrendsScreenshotTest` + `TrendsFullScreenshotTest` + `WeeklyReviewScreenshotTest` + `PeriodComparisonScreenshotTest` = 19 goldens sem drift/regravação; `rg ReadinessHistoryViewModel` sem ocorrências em `app/core` (só docs); `check_docs` e `git diff --check` verdes. Sem commit. Obs.: mudanças concorrentes no working tree fora da fatia não fazem parte desta entrega e não foram tocadas.

**Pendências:** Fatias 4–6 da auditoria de Tendências seguem abertas (cada uma em sessão própria); validação plena (`check`/`assembleDebug`/lint) na integração; nada mais aberto nesta fatia.

## Sessão 2026-12-28 — Passos do treino — Fatia 4 (integração): briefing com passos em cards

**Objetivo:** ligar o `WorkoutStepsCards` (Fatias 1–3) na seção PASSO A PASSO do briefing "Como correr hoje" — o espaço dedicado a mostrar exatamente o que fazer no treino.

**Entregue:**
- **UI (`SessionBriefingSheet`):** a seção renderiza quando `stepDescriptors` não está vazia (paridade com `steps` travada no domínio); subtítulo tabular "N min no total · M etapas" (`briefing-steps-summary`), cards com prefixo de tag `briefing-step-$index` preservado e legenda "Passos copiados da prescrição de hoje, sem tempo extra." mantida. Dia sem estrutura segue sem a seção; estados loading/empty/failed intocados. O card do Coach **não** foi migrado (decisão UX: segue resumo colapsado com "Ver no Hoje").
- **Testes:** `TodayBriefingTest` estruturado atualizado (resumo, tags dos cards, grupo "Repetir 5 vezes", descrição falada da etapa 2; caption final agora exige scroll — cards são mais altos que a lista plana); `SessionBriefingScreenshotTest` ganhou `briefingStepsDark/Light` com prescrição QUALITY estruturada rolada até a seção (os goldens EASY existentes não mudaram — fixture sem estrutura) +2 goldens `today-briefing-steps-{dark,light}`, revisados visualmente.

**Verificação:** `:app:testDebugUnitTest` de `TodayBriefingTest` + `SessionBriefingScreenshotTest` + `WorkoutStepsCardsTest` + `WorkoutStepsCardsScreenshotTest` verdes (24 testes na rodada com a falha inicial do caption, verde após o scroll no teste); `spotlessCheck` (raiz) verde; `:app:detekt` sem issues nos arquivos da fatia (persistem 3 issues alheias pré-existentes/concorrentes: `LongParameterList` em `PeriodComparisonFormat.modalityRow` e `WeeklyReviewAssembler.assemble`, `CyclomaticComplexMethod` em `TrendsPresentation.volumeSummary` — fora do escopo, para a sessão dona). Builds serializados pelo guard de memória (uma rodada bloqueada com 188 MiB disponíveis enquanto outra sessão rodava; refeita na janela liberada).

**Pendências:** bumps de `ROADMAP.md`/`TESTING.md` seguem adiados até o fechamento das fatias concorrentes (Trends/ActivityDetail em edição ativa na árvore; total canônico oscilando); migração do `CoachApplyWorkoutCard` e remoção de `steps: List<String>` só numa fatia própria com grep zerado de consumidores; V2 por distância/pace por bloco sob ADR de ciência próprio.

## Sessão 2026-12-28 — Passos do treino — Fatia 3 (componente): `WorkoutStepsCards`

**Objetivo:** criar o componente visual reutilizável dos passos do treino (cards por etapa com repetição agrupada), ainda sem ligar na tela — a integração no briefing é a Fatia 4.

**Entregue:**
- **Componente (`app/.../ui/common/WorkoutStepsCards.kt`):** consome `List<WorkoutStepDescriptor>` do domínio (sem parse de string nem cálculo na UI); um `McCard` INSET não clicável por etapa com número em pastilha neutra, ícone decorativo `textSecondary` por tipo (repetição usa `Repeat`), título, detalhe, duração tabular à direita e nota do bloco quando há; lista vazia não renderiza. Repetição mostra um único ciclo `Na/Nb` sob trilho vertical (`drawBehind`) com a nota de conclusão ("Repetir o ciclo … até completar N×"); o detalhe do grupo não é repetido como frase (a informação está em título + ciclo + duração total).
- **Acessibilidade:** semantics mesclada por card com `heading()` e `contentDescription` falado completo ("Etapa N de T: …"), ícones decorativos, textos quebrando livremente (sem `maxLines`/truncamento) a 200% de fonte.
- **Testes:** +4 em `WorkoutStepsCardsTest` (tags/agrupamento/nota, descrição falada mesclada, lista vazia, fonte 200%) e +2 goldens em `WorkoutStepsCardsScreenshotTest` (`workout-steps-dark/light`, fixture intervalada canônica via `stepDescriptors()`), revisados visualmente.

**Verificação:** `:app:testDebugUnitTest` das duas classes + `verifyRoborazziDebug` verdes; arquivos desta fatia limpos no `spotlessCheck` raiz e sem issues no `:app:detekt` (as falhas residuais dos dois gates são só de arquivos de Trends da fatia concorrente em edição ativa, não tocados). Sem schema/UI de tela/dependência nova (ícones do `material-icons-extended` já presente). `DESIGN_SYSTEM` atualizado (revisão 2.22 + linha na tabela de componentes).

**Pendências:** Fatia 4 — trocar `BriefingSteps` por `WorkoutStepsCards` na seção PASSO A PASSO do `SessionBriefingSheet` (subtítulo com total/nº de etapas, tags `briefing-step-$index`, legenda preservada) + atualizar `TodayBriefingTest`/goldens do briefing; bumps de `ROADMAP.md`/`TESTING.md` seguem adiados até o fechamento da fatia concorrente de Trends; V2 por distância/pace sob ADR próprio.

## Sessão 2026-12-28 — Passos do treino — Fatia 2 (briefing): `stepDescriptors` no `SessionBriefing`

**Objetivo:** expor os descritores da Fatia 1 no briefing do dia, sem trocar o contrato atual (`steps: List<String>` segue para briefing/chat/plano) e sem recalcular nada na UI.

**Entregue:**
- **Domínio:** `SessionBriefing.stepDescriptors` aditivo (default vazio), invariantes espelhados aos de `steps` (`(structure == null) == stepDescriptors.isEmpty()`) + paridade `stepDescriptors.map { detail } == steps` travada no `init`; propriedade derivada `totalStepsDurationSec` (`null` sem estrutura, nunca 0).
- **Engine:** `SessionBriefingEngine` preenche `steps` e `stepDescriptors` da mesma `prescription.structure` (uma linha); sem bump de `session-briefing-v2` — o briefing é derivado em memória, não persistido, e os textos não mudaram.
- **Testes:** +4 em `WorkoutStructureBriefingTest` (briefing estruturado carrega grupo de repetição e total 2.400s; sem estrutura → sem descritores/total; rejeições de descritores sem estrutura e de estrutura sem descritores/detalhe divergente), escritos antes da implementação (TDD vermelho→verde).

**Verificação:** focados `WorkoutStructureBriefingTest`/`SessionBriefingEngineTest`/`WorkoutStepDescriptorTest` verdes; `:app:testDebugUnitTest` de `CoachApplyWorkoutCardTest` + `TodayBriefingTest` verdes (assinatura aditiva não quebrou o app); `:core:domain:check` + `:core:domain:detekt` verdes. `spotlessCheck` (raiz) falha **só** em 3 arquivos de Trends em edição ativa de outra sessão (fatia concorrente iniciada às 22:19) — os arquivos desta fatia estão limpos. Nada commitado além do código desta fatia (`feat(briefing)`); os arquivos da fatia concorrente não foram tocados.

**Pendências:** bumps de versão/total em `ROADMAP.md`/`TESTING.md` adiados para o fechamento da fatia concorrente (total canônico oscilando na árvore — 5.595 com esta fatia, antes dos `@Test` dela; `check_docs` recalculado então); Fatia 3 — componente de cards em `app/.../ui/common`; Fatia 4 — integração na seção PASSO A PASSO do `SessionBriefingSheet` + goldens; V2 por distância/pace sob ADR próprio.

## Sessão 2026-12-28 — Passos do treino — Fatia 1 (domínio): `WorkoutStepDescriptor`

**Objetivo:** criar a projeção estruturada dos passos do treino (base do espaço dedicado "o que fazer no treino" no briefing, nos moldes visuais da referência aprovada pelo usuário) sem mudar prescrição, schema ou UI. Decisão: híbrido faseado — V1 por duração/intensidade verbal; passos por distância e pace por bloco só na V2, sob ADR de ciência próprio.

**Entregue:**
- **Domínio (`core:domain`, projeção pura):** novo `WorkoutStepDescriptor`/`WorkoutStepKind` (folha ou grupo de repetição com filhos folha de profundidade máx. 1: ciclo trabalho/recuperação), invariantes de forma no `init` (título/detalhe não vazios, duração positiva, grupo ≥2 repetições com 1–2 filhos, folha sem filhos).
- **Derivação:** `WorkoutStructure.stepDescriptors()` ao lado de `steps()`/`timedSteps()`, reusando `describeBlock`/`targetPhrase`/`durationLabel` — frases idênticas às atuais. Grupo dura `plannedSeconds` (recuperação conta após cada repetição, inclusive a última); filho `WALK` só com `recoveryKind == WALK`; `verbalTarget` só do alvo `WORK`/`RACE_PACE` (nunca número de pace na V1); aquecimento/desaquecimento zero omitidos; minutos restantes viram a folha `EASY_REMAINING` na ordem atual.
- **Total:** `List<WorkoutStepDescriptor>.totalDurationSecOrNull()` soma só o nível superior e é `null` sem estrutura (ausência nunca vira 0).
- **Testes:** +13 — novo `WorkoutStepDescriptorTest` (intervalado canônico 5×180s+120s, recuperação após a última, contínuo `T`, repetição explícita 1 como folha, strides sem alvo verbal, `WALK` só via `recoveryKind`, `RACE_PACE` verbal, zero warmup/cooldown + filler, paridade `detail == steps()`/`timedSteps()`, total `null`, rejeições de forma).

**Verificação:** focados `WorkoutStepDescriptorTest` + `WorkoutStructureTest` verdes; `:core:domain:check` verde (testes completos do módulo, detekt, KoverVerify e FIT 90,91% = 590/649); `:core:domain:detekt` e `spotlessCheck` (raiz) verdes; `tools/check_docs.py` verde (total canônico 5.580). Sem schema/JSON/Room/UI/dependência; `steps(): List<String>` intacto para os consumidores atuais. Nada commitado; alterações concorrentes no working tree fora da fatia não foram tocadas (docs desta sessão acrescentadas aos arquivos compartilhados).

**Pendências:** Fatia 2 — campo aditivo `stepDescriptors` no `SessionBriefing`/`SessionBriefingEngine`; Fatia 3 — componente reutilizável de cards em `app/.../ui/common`; Fatia 4 — integração na seção PASSO A PASSO do `SessionBriefingSheet` + goldens dark/light/200%; V2 (distância/pace por bloco) aguarda ADR de ciência próprio.

## Sessão 2026-12-28 — Auditoria Tendências — Fatia 3a (reatividade/performance)

**Objetivo:** eliminar releituras e recálculos em cadeia na tela Tendências: observar dados reativos, carregar em lote e calcular fora da main thread sem mudar a UI nem o comportamento.

**Entregue:**
- **Dados (`core:data`, sem schema):** `SampleBlobDao.getForActivities` + `ActivityRepository.openSamples(activityIds)` (uma query de blobs, decode em `Dispatchers.Default`, ignora ausentes/corrompidos); `TrainingPlanDao.getPlans`/`getSessionsForWeeks`/`observePlans`/`observeSessionsForWeeks`; `TrainingPlanRepository.getWeeks` em uma transação com queries em lote (ordem preservada, omite semanas ausentes) e novo `observeWeeks(weekStarts)` reativo.
- **Aplicação:** `WeeklyReviewAssembler` agora é `@Inject constructor(DailyPrescriptionRepository)` e `assemble(weekStart, today, zone, persisted, plan, completionWeek, intensity, excludedDates)` — sem reler check-ins/métricas/prontidão/execuções/plano/provas; usa `PersistedTrainingSignals` e insumos observados; `qualitySummary` segue consultando `getLatest` das sessões QUALITY. `CoachReviewSource` e `CoachProgressSource` passam a fornecer persisted/plano/datas excluídas observados.
- **ViewModels:** `TrendsViewModel` reativo (combine de `observeProfile`, `signalSource.observeSignals`, `today`, `zoneId`; base pesada off-main com snapshot/intensidade; `planRepository.observeWeeks` + `raceEventRepository.observeAll` separados para planos/provas; `weeklyReviewAssembler` injetado; `activityTrends` recalculado por período sem refazer base; `selectPeriod` só muda `MutableStateFlow`; `openSamples` em lote apenas quando há LTHR e só para corridas RUNNING/TREADMILL em 28 dias). `ReadinessHistoryViewModel` observa janelas (`observeSince`: check-ins 14 dias; métricas 74 dias = 14 + baseline 60) via `flatMapLatest` em `today` e calcula off-main. `PeriodComparisonCalculator.summarizeMonths` em passada única de agrupamento local; `PeriodComparisonViewModel` usa `summarizeMonths`, calcula off-main e usa `timeProvider.zoneId` como fallback de fuso.
- **Testes:** +14 — `core:domain` +2 (`PeriodComparisonCalculatorTest`), `core:data` +3 (`ActivityRepositoryTest` +1, `TrainingPlanRepositoryTest` +2), `app` +9 (`WeeklyReviewAssemblerTest` +2, `TrendsViewModelTest` +4, `ReadinessHistoryViewModelTest` +2, `PeriodComparisonViewModelTest` +1; testes de Coach só ajuste de construtor); total canônico **5.553→5.567 `@Test`** (conferido pelo script).
- **Docs:** `ROADMAP` 1.183 (P1-07), `TESTING` 1.122, `PROGRESS`. Sem ADR novo (refatoração de performance/reatividade fiel às regras existentes), sem `SPORTS_SCIENCE`, schema, motor, rede ou dependência.

**Verificação:** focado de domínio (`PeriodComparisonCalculatorTest`) verde; `:core:data:testDebugUnitTest` das classes verdes; 8 classes de `app` da fatia verdes (59 testes na rodada final; 3 correções mecânicas: remoção de `distinctUntilChanged()` em StateFlow, import faltante em teste, restauração de `saveWeek`/plano em fixture do `WeeklyReviewAssemblerTest`); `spotlessCheck` verde; `verifyRoborazziDebug` de `TrendsScreenshotTest` + `TrendsFullScreenshotTest` 6/6 sem drift/regravação (UI não mudou). Sem flake novo. `check_docs` e `git diff --check` verdes. Nada commitado; sem schema/motor/rede/dependência.

**Pendências:** Fatia 3b (erro/retry + estado único da prontidão) e Fatias 4–6 da auditoria de Tendências seguem abertas (cada uma em sessão própria); nada mais aberto nesta fatia. Obs.: mudanças concorrentes no working tree fora da fatia (`Story*`, `ActivityDetail*`) não fazem parte desta entrega e não foram tocadas.


## Sessão 2026-12-28 — Nota de aderência 1–5 por corrida do plano — Fatias 0–5 (ADR, domínio, use case, UI, semana, Coach)

**Objetivo:** nota/estrelas de **aderência à prescrição do dia** (nunca desempenho/qualidade fisiológica) derivada em leitura de `SessionComparison`, sem persistir e sem alimentar carga/plano; decisões aprovadas pelo usuário 0: (a) estrelas do sistema, (b) sem schema novo, (c) Coach Livre/histórico em fatias posteriores.

**Entregue (worktree `feat/workout-feedback-rating`, base `e8c25cea`):**
- **ADR 0111** emenda ADR 0033 §3; **`R-FEEDBACK-02`** LIMITED no `SPORTS_SCIENCE` §14 (rev. 1.62) + entrada no `ExplanationCatalog`: dimensões volume/intensidade-alvo/esforço percebido/estabilidade de ritmo (pesos 2/2/1/1 renormalizados sobre o medido, ausente nunca vale 0), bandas de volume 90–110%/75–120% e tetos de honestidade (alvo não medido ou intervalado por agregado máx. 4★; intensidade acima em fácil/longo máx. 3★; volume >120% com intensidade acima máx. 2★); sem nota para treino livre, manual/guiada (v1), não concluída ou <2 dimensões.
- **Domínio:** `WorkoutFeedback.kt` (`WorkoutStars` 1..5, motivos-enum sem copy, `ExecutedWorkout` com fábricas por atividade/execução) + overload puro `SessionComparisonCalculator.compare(plan, ExecutedWorkout)` aditivo (API atual delega, vereditos idênticos).
- **Testes:** +22 em `WorkoutFeedbackCalculatorTest` (19 unitários + 3 propriedades Kotest seed fixa: faixa/determinismo, ausência sem punição, excesso nunca sobe); total canônico **5.575 `@Test`** nesta fatia.
- **Fatia 2 (use case):** `GradeWorkoutUseCase.forActivity/forSession/forWeek` somente-leitura sobre repositórios existentes (precedência de plano espelhada de `GetSessionComparison`, `qualityKind` da `PlannedSession` — teto de intervalado ativo, nunca inferido); +10 `@Test` em `GradeWorkoutUseCaseTest` (total **5.585** nesta fatia).
- **Fatia 3 (UI):** `McStarRating` no design system (preenchimento sequencial só na celebração, reduced-motion estático, `accentText`); `WorkoutFeedbackUi` puro (bullets só `WITHIN` reutilizando `comparisonRows`, máx. 1 atenção, ausência vira caption) + `WorkoutFeedbackCard` no detalhe entre métricas e “Como foi?” (nó TalkBack único, badge “Leitura”); linha-resumo no card FEITO do Hoje; sheet de celebração pós-`Completed`/`Replaced` no Hoje (guiado e prompt global de importação deferidos — sem hook limpo no `TodayViewModel`); +9 em `WorkoutFeedbackFormatTest` e 5 goldens Roborazzi (`workout-feedback-{dark,light,narrow-200-dark}`, `today-done-rating-{dark,light}`) — total **5.599** nesta fatia.
- **Fatias 4–5:** chip de micro-estrelas só no dia `DONE` expandido do plano da semana (`forWeek` em lote no stage 2, falha degrada para vazio; TalkBack mesclado ganha “Nota de aderência: N de 5 estrelas”) e campo aditivo `workoutGrade` no `get_activity` do Coach Livre (`WorkoutGradeDto`; RPE **somente** da execução — `userRpe`/`userNote` nunca entram, ADR 0107 §2.4; grounding D-03 pelo DTO inteiro, sem 16ª tool; fingerprint `956cfce9…`, `PLANNER_FIXED_MAX` 1599/1600 est.); +9 `@Test` (5.608).

**Verificação:** `:core:domain:test --tests "*WorkoutFeedback*"` verde; `:core:domain:test` completo 1.900 verdes; `:core:domain:detekt` e `spotlessApply` verdes; `check_docs` após bump em `TESTING.md` (1.122); Fatia 2: `:app:testDebugUnitTest --tests "*GradeWorkoutUseCaseTest*"` 10/10 verdes (rerun pós-spotless feito na verificação das Fatias 4–5: verde). Fatia 3: `WorkoutFeedbackFormatTest` 9/9, bateria de VMs focada, `verifyRoborazziDebug` (detalhe + Hoje) e `:app:assembleDebug`/`:app:detekt` verdes; ajuste de alinhamento do cabeçalho em fonte 200% regravado e reverificado pelo integrador. Fatias 4–5 (verificação do chefe, serial): `RoomCoachDataGatewayTest`/`CoachGatewayCompletenessTest` verdes (após `: Unit` nos 3 métodos novos — JUnit exige `void`), `CoachLivreContractTest` verde (fingerprint confere), `TodayPlanTest`/`TodayViewModelPersistTest`/`GradeWorkoutUseCaseTest` verdes, `recordRoborazziDebug`+`verifyRoborazziDebug` de `today-plan-week-rating-{dark,light}` verdes (nenhum golden existente alterado), detekt (app/data/contract/domain; `@Suppress("SwallowedException")` justificado na degradação do `workoutGrade`) e `spotlessCheck` verdes.

**Pendências:** micro-estrelas no histórico de corridas (exige caminho de leitura sem abrir samples por linha — `forActivity` atual não serve para listas); celebração nos caminhos guiado/importação-global/link-no-detalhe (hooks nomeados na Fatia 3); refinamento opcional de suprimir `ActivityReadingCard` em corrida vinculada com nota; margem do `PLANNER_FIXED_MAX` (1599/1600 est. — próximo crescimento de prompt fixo exige bump com precedente CL-09); integração das branches paralelas em andamento no workspace principal (docs `PROGRESS`/`TESTING`/`ROADMAP` e repositórios) pelo integrador.

## Sessão 2026-12-28 — Auditoria Corridas/Detalhe — Fase 5/PER-06: progresso da foto viva fora do estado da tela

**Objetivo:** fechar a pendência PER-06: o progresso da foto viva viajava em `ActivityDetailUiState`/`StoryStudioUiState` e recompunha tela/lista/Studio a cada tick; separar em fluxo próprio consumido só no menor escopo.

**Entregue:**
- **Estado:** `photoFilm` removido de `StoryStudioUiState`/`ActivityDetailUiState`; `StoryStudioController` expõe `StateFlow<PhotoFilmExportUiState>` próprio; `PhotoFilmExportController` atualiza só esse fluxo (contrato de thread/atomicidade preservado); `ActivityDetailViewModel` expõe `photoFilm` separado.
- **UI:** `ActivityDetailScreen` passa o `StateFlow` sem coletar na raiz; `ArtStudioContent` não lê mais o progresso no corpo; `ArtExportShareEffects` e `PhotoFilmFeedbackEffects` coletam em efeito isolado; `PhotoFilmCard` mantém prévia/estrutura estática, `PhotoFilmPreview` só observa o booleano derivado `exporting` (`distinctUntilChanged`) e `PhotoFilmActions` coleta o progresso no escopo dos botões/status.
- **Testes:** sem novos `@Test` (total canônico mantido em **5.553 `@Test`**); `PhotoFilmExportControllerTest` ajustado ao fluxo próprio (mantém regressão de thread/token/stale), `ActivityDetailViewModelArtPhotoTest` verifica progresso no fluxo separado e que `uiState` não muda durante o tick, `ArtStudioContentTest` injeta o fluxo.
- **Docs:** `ROADMAP` 1.182, `TESTING` 1.121, pendência PER-06 removida da auditoria; sem schema/motor/rede/dependência.

**Verificação:** `:app:detekt`, `spotlessCheck` e focados (`PhotoFilmExportControllerTest`, `ActivityDetailViewModelArtPhotoTest`, `ArtStudioContentTest`, `StoryStudioContentTest`, `ActivityDetailViewModelTest`) verdes; `verifyRoborazziDebug` de `StoryStudioScreenshotTest` + `ActivityDetailScreenshotTest` verde (goldens sem alteração).

**Pendências:** Fase 5 restante (UIX-15 strings, UIX-13 espaçamentos, PER-08 LazyColumn do Studio, PER-02 emissão progressiva, PER-11 paginação/`LIMIT`, ARQ-06 resquícios, validação em aparelho físico).


## Sessão 2026-12-28 — Auditoria Corridas/Detalhe — Fase 5/PER-09: invariantes do StoryPlan

**Objetivo:** fechar a pendência PER-09 da Fase 5: trocar duração/câmera no Studio recalculava o `StoryPlan` inteiro sobre as amostras; separar invariantes da atividade (rota/splits/zonas/veredito) do timeline.

**Entregue:**
- **Domínio:** `StoryPlanInvariants` + `StoryPlanCalculator.invariants(activity, lthrBpm, session, nextSession)` e overload `calculate(invariants, targetDurationSec)`; rota, pontos, splits/km, zonas, veredito e métricas são calculados uma vez; só timeline/cards/split bar variam com duração/câmera; `calculate(activity, ...)` original delega e mantém o mesmo resultado.
- **App:** `StoryStudioController` cacheia invariantes por identidade da atividade, LTHR e sessões atual/próxima resolvidas, reutilizando-os em `calculateStoryPlan`/`recomputeStoryPlan`; invalidação natural quando atividade/sessão/LTHR mudam.
- **Testes:** +3 em `StoryPlanCalculatorTest` (`invariants` reutilizados em 30/60 s, equivalência com cálculo direto, sem rota/alvo não positivo) e +1 em `ActivityDetailViewModelTest` (mudar duração preserva as mesmas instâncias de rota/splits/veredito/zonas e altera só segmentos); total canônico **5.553 `@Test`** na árvore integrada (nossos +4).
- **Docs:** `ROADMAP` 1.181, `TESTING` 1.120, pendência PER-09 removida de `AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md` §7. Sem schema/motor/rede/dependência.

**Verificação:** worktree isolado em HEAD: `:core:domain:test`/`detekt`/`koverVerify` + `spotlessCheck` verdes; `ActivityDetailViewModelTest`, `ActivityDetailViewModelArtPhotoTest`, `StoryStudioContentTest` e `StoryPreviewFrameTest` verdes.

**Pendências:** Fase 5 restante (UIX-15 strings, UIX-13 espaçamentos, PER-06 progresso da foto viva em fluxo próprio, PER-08 LazyColumn do Studio, PER-02 emissão progressiva, PER-11 paginação/`LIMIT`, ARQ-06 resquícios, validação em aparelho físico).


## Sessão 2026-12-28 — Auditoria Tendências — Fatia 2 (fidelidade de domínio/UI)

**Objetivo:** corrigir a fidelidade de domínio/UI da auditoria de Tendências: modalidade e distância ausente em Atividades, cobertura real de sessões/intensidade na revisão semanal, prontidão histórica sem dia fabricado e comparar períodos sem taxa semanal não confiável/ano ambíguo.

**Entregue:**
- **Atividades (`ActivityTrendsCalculator`):** filtro `RUNNING`/`TREADMILL` na entrada (WALKING/OTHER fora de volume, consistência, heatmap, economia e médias); distância ausente ≠ 0 (`WeeklyVolume.kilometers`/`ActivityTrends.totalKilometers` anuláveis com `runsWithDistance`/cobertura; `0,0` só sem corridas); `PaceHeartRatePoint.modality` (só `OUTDOOR`/`TREADMILL`; `UNKNOWN` fora); `outdoorAveragePace`/`treadmillAveragePace` separados (sem misturar rua/esteira).
- **Revisão semanal:** `WeeklyIntensity.sessions` (só sessões efetivamente medidas com FC válida; piso/conta usam esse número); novo `PlanSessionEligibility` (domínio) como filtro único de sessões elegíveis usado por `PlanCompletionCalculator`, `WeeklyReviewAssembler` (que agora injeta `RaceEventRepository` e perdeu o parâmetro de sessões) e `RoomCoachDataGateway` (gateway do Coach Livre); `NO_ALERTS` só com adesão + saúde + intensidade cobertas; `WeeklyReviewFormat` sem `?: 0`/`?: 100` (ausência não vira zero).
- **Prontidão histórica:** `ReadinessHistoryCalculator` omite dia sem componente contribuinte e sem doença (não fabrica 50/Âmbar com só SpO2).
- **Comparar períodos:** `runsPerWeek`/`activeDaysPerWeek` só com `isWeeklyRateReliable` (anuláveis); ano incluído nos rótulos quando os anos diferem (formato curto `Jan/25` em colunas/gráficos, longo `Janeiro de 2025` em hero/resumo/notas; mesmo ano idêntico ao anterior).
- **UI Tendências:** `WeeklyVolumeCard`/`ConsistencyCard` honestos com distância ausente e cobertura, ritmos por modalidade com `/km`; `PaceHeartRateCard` separado em Rua → Esteira, piso de 3 corridas para gráfico/estatísticas, <3 com estado curto honesto.
- **Testes:** +12 `core:domain` (ReadinessHistory 2, WeeklyReviewCalculator 4, ActivityTrends 3, IntensityDistribution 1, PeriodComparison 2), +2 `core:data` (`RoomCoachDataGatewayTest`), +16 `app` (WeeklyReviewAssembler 4, WeeklyReviewFormat 2, PeriodComparisonFormat 4, TrendsScreen 6 novos — os 6 primeiros de `TrendsScreenTest` são da Fatia 1) = **+30 na fatia**; total canônico do script **5.519→5.553 `@Test`** (os 4 restantes do working tree são de mudanças concorrentes fora da fatia).
- **Docs:** `ROADMAP` 1.180 (P1-07), `TESTING` 1.119, `PROGRESS`. Sem ADR novo (correção de fidelidade a ADR 0046/0101/0085/0034/0098 e `null ≠ 0`), sem `SPORTS_SCIENCE`, schema, motor, rede ou dependência.

**Verificação:** `./gradlew :core:domain:test` → 1.878 verdes; `./gradlew :core:data:testDebugUnitTest --tests RoomCoachDataGatewayTest` verde; 12 classes de `app` da fatia verdes + classes `coach/` extras; `spotlessCheck` verde; `git diff --check` limpo. `CoachLivreChatViewModelTest` teve 1 timeout de 5s sob RAM apertada (passou isolado e a classe completa após `--stop`, sem mudança de código — flake de memória). `verifyRoborazziDebug` 19/19 verde após regravar apenas 2 goldens esperados: `trends-efficiency-dark.png` (nova economia por modalidade/consistência) e `trends-readiness-dark.png` (prontidão só deslocou verticalmente). Nada commitado; sem schema/motor/rede/dependência.

**Pendências:** Fatias 3–6 da auditoria de Tendências seguem abertas (cada uma em sessão própria); nada mais aberto nesta fatia.


## Sessão 2026-12-28 — Auditoria Tendências — Fatia 1 (ACWR/TSB)

**Objetivo:** corrigir a fidelidade da leitura de carga em Tendências ao ADR 0046/`R-LOAD-03`: ACWR não confiável (janela incompleta) nunca deve virar alerta/veredito e o TSB do PMC não deve usar cor de sinal.

**Entregue:**
- **Domínio:** `AcwrStatus` (`INSUFFICIENT_DATA`/`STALE`/`CALIBRATING`/`NO_ALERT`/`LOW`/`ABOVE_RANGE`/`HIGH`, com `isAlert`/`isVerdict`) e `LoadSnapshot.acwrStatus()` em `core/domain/.../load/LoadCalibration.kt`: sem ACWR → `INSUFFICIENT_DATA`/`STALE` conforme `dataState`; ACWR não confiável → `CALIBRATING` (nunca alerta/veredito mesmo acima de 1,5); confiável preserva os limiares >1,5 `HIGH`, >1,3 `ABOVE_RANGE`, <0,8 `LOW`, senão `NO_ALERT`.
- **UI:** `TrendsScreen.kt` renderiza o card de alerta de ACWR pelo status do domínio (calibração/neutro “Aumento em calibração: sem alerta de carga”, `STALE` neutro “Dados de carga desatualizados”, etc.); TSB do `PmcCard` (“balanço hoje”) vira cor neutra (`textPrimary`) em vez de coral/verde por sinal. Acessibilidade inalterada.
- **Testes:** +11 em `core:domain` (`LoadCalibrationTest`, novo) e +6 em `app` (`TrendsScreenTest`, regressão de ACWR confiável/não confiável, stale, insuficiente): total canônico **5.502→5.519 `@Test`**.
- **Docs:** `ROADMAP` 1.179 (P1-07), `TESTING` 1.118, `PROGRESS`. Sem ADR novo (correção de fidelidade ao ADR 0046/`R-LOAD-03`), sem `SPORTS_SCIENCE`, schema, motor, rede ou dependência.

**Verificação:** `./gradlew :core:domain:test` focado verde (8,6 s, 11 testes); `./gradlew :app:testDebugUnitTest --tests "*TrendsScreenTest"` verde (39,9 s); `spotlessCheck` verde após `spotlessApply`. Goldens: `TrendsFullScreenshotTest` bytes-idênticos; `TrendsScreenshotTest` com 3 goldens regravados e re-verificados verdes (`trends-dark.png`, `trends-light.png`, `trends-charts-dark.png`) — única diferença visual: glifo do TSB coral→neutro. Nada commitado; sem schema/motor/rede/dependência.

**Pendências:** Fatias 2–6 da auditoria de Tendências seguem abertas (cada uma em sessão própria); nada mais aberto nesta fatia.


## Sessão 2026-12-28 — Integração com a `dev` (auditoria Corridas/Detalhe + Hoje consolidada)

**Objetivo:** fundir a `dev` (2 commits: auditoria Corridas/Detalhe Fases 0–5 com Room v36/ADRs 0101–0102/0106–0109 + consolidação da Hoje/sessão guiada ADR 0100) na branch `feat/adr-0103-atletas-que-ja-treiam` (base comum CP-07), após as frentes paralelas commitarem o WIP delas.

**Merge:** 7 conflitos textuais, todos resolvidos sem afrouxar teste: `ActivityDeduplicator` combina a semântica de distância anulável da dev (ADR 0101: `null` só casa com `null`) com o alargamento HC da branch (janela de km cheio ±120s só para pares com `HEALTH_CONNECT`, início ±1s intacto); testes dos dois lados unidos; `TodayViewModel` na versão da dev (assemblers) com `anchorWeekStart` portado para `TodayWeekAssembler` (geração) e `TodayDayAssembler` (ciclo) — as demais âncoras (replan, prévia, perfil) fundiram automaticamente; cabeçalhos de ROADMAP (1.178), SPORTS_SCIENCE (1.61), TESTING combinados e contagem recalculada pelo `check_docs` (5502). Arquivos do núcleo (repositório/DAOs/projeção/gerador) fundiram texto limpo e foram conferidos por compilação+testes. Numeração de ADR sem colisão (branch 0103–0105; dev 0100–0102/0106–0109).

**Verificação:** focados do merge verdes (dedup, repositório, mapper/sync HC, onboarding, métricas, hoje+application); `./gradlew check spotlessCheck` → **BUILD SUCCESSFUL em 4m16s** na rodada final (um `TimeDrivenStateTest` estourou por timeout sob pressão de memória no meio da rodada e passou isolado em seguida — flake de ambiente, sem assertion). `check_docs` OK (Room v36, weekly-plan-v22, 5502 `@Test`).

**Pendências:** (1) PR da branch para a `dev` a pedido do usuário 0; (2) validação no aparelho do cadastro “já treino” já feita no tap-through (perfil temporário descartado, ambiente restaurado e conferido); (3) nada mais aberto nas fatias ADR 0103–0105 além da revisão do PR.


## Sessão 2026-12-28 — Auditoria Corridas/Detalhe: Fases 4 e 5 (6 agentes + arquiteto chefe)

**Status:** Fases 4 e 5 implementadas localmente; ADRs novos 0106–0109 **Aceitos em 28/12/2026 pelo usuário 0** (implementados conforme handoff). Working tree preserva o WIP concorrente de Hoje/Coach (`ui/today`, `CompleteSession.kt`, `SessionCompletionRules.kt`, `VolumeReference*`, `MeuCoachApp.kt`, `PROGRESS/ROADMAP/TESTING/RUNBOOK` e `adr/0099*` não foram tocados por esta frente; exceção: acréscimo desta sessão em `PROGRESS`/`ROADMAP`).

**Entregue na Fase 4:**
- **PRD-04 / ADR 0106 — vínculo histórico de corrida importada a treino do plano:** `LinkImportedActivityToSession` (same-day local no fuso do perfil, `date <= today`, qualquer semana existente; revalida atividade/sport/1:1/lixeira/prova/descanso/sessão `PLANNED`; `preview` com `SessionLinkEvidence` e `otherSameDayRuns`; `link` com as moléculas 1:1 do `CompleteSession`, `rpe = null`, sem copiar RPE para carga; `undo` transacional via `SessionExecutionRepository.undoActivityLink` + `TrainingPlanDao.undoActivityCompletion` + `SessionExecutionDao.deleteById`, volta a `PLANNED` sem mexer em versão/revisões). UI: botão “Vincular a um treino do plano” no card de treino livre (`ActivityComparisonCard`), diálogo `ActivityLinkSession` com diff treino × evidência e aviso de outras corridas do dia, aviso inline com “Desfazer” e erros; VM recalcula derivados. Cross-day fora de escopo (exige ADR próprio).
- **PRD-08 / ADR 0107 — RPE/nota em corrida importada + preservar RPE manual:** Room **v36** aditiva (`DatabaseMigrationsV36`/`MIGRATION_35_36`: `activities.userRpe`, `userNote`, `userFeedbackAt` nullable, sem backfill; schema `36.json`; cadeias do `MeuCoachDatabaseMigrationTest` até 36 + teste 35→36; `MeuCoachDatabase.VERSION = 36` também registra `MIGRATION_34_35` no create); `StoredActivity` + `ActivityRepository.updateUserFeedback` (RPE 1–10, nota trim ≤200, limpar com null; proveniência `USER` + data); export JSON aditivo (`userRpe`/`userNote`/`userFeedbackAt`/`userFeedbackProvenance`); `GetSessionComparison` usa `execution?.rpe ?: activity.userRpe` só para leitura; `replaceManualWithActivity` preserva o RPE manual; sRPE/carga/motor intactos (ADR 0039); UI card “Como foi?” (`ActivityFeedback`: pills 1–10 selecionáveis, nota de uma linha, Salvar/Limpar, “Salvo.”/erro em liveRegion, proveniência/data); `ImportedRunPromptViewModelTest` atualizado para exigir RPE preservado 6 (antes esperava null).
- **PER-07 / ADR 0108 — foto viva em background:** `PhotoFilmExportWorker` (`@HiltWorker`, FGS `dataSync`, checagem de `DataEpochStore`, progresso/ETA throttled, notificação própria `PhotoFilmNotifier`), `PhotoFilmExportProcessor` (reconstrói plano via `StoryPlanLoader`, receita efetiva via `ArtRecipeCodec` + `ArtPhotoCodec`, re-lê o record no publish e retorna `Stale` sem publicar se a foto mudou), `PhotoFilmExportCoordinator`/`WorkManagerPhotoFilmExportCoordinator` (`photo-film-export-<id>`, REPLACE, cancel real), `PhotoFilmExportFailureStore`; `PhotoFilmExportController` vira máquina de estados sobre `WorkInfo` com token/id terminal, restauração ao reabrir, cancelar/editar em voo cancela work real e marca `Stale`, retry por alvo; contrato `PhotoFilmExportUiState` preservado; `DataResetCoordinator` cancela tag, limpa failures/notificações; ADR 0108 **Aceito em 28/12/2026**; `ARCHITECTURE`/`PRIVACY` 1.9.
- **PRV-03 / ADR 0109 — foto/arte na lixeira até o expurgo:** soft-delete mantém `ArtPhotoStore` (restaurar devolve a foto/arte; `cleanupAfterDelete` cancela works/invalida exporters sem remover foto); expurgo definitivo (worker de 7 dias e “apagar definitivamente” em Dados) usa `TrashPurgeCleanup` (remove metadata+arquivo, staging, falhas e cancela works); reset limpa tudo; copy do diálogo “Apagar corrida?” corrigida; ADR 0061 addendum §8 e ADR 0109 **Aceito em 28/12/2026**; testes de retenção/restauração/expurgo/sweep/copy.
- **PRD-13 — rota e card Story/Arte:** domínio `RouteData` com `kmMarks` (haversine acumulado, interpolação, cap 100) e `elevationProfile` (≥2 altitudes, amplitude ≥1 m, normalizado, sem usar `elevationGainM` do arquivo); `ActivityRouteCard` com marcas de km, seta/sentido, legenda e mini-perfil de elevação (“Subida X m” quando houver ganho), descrição acessível; `StoryCard` com mini-prévia 9:16 local, CTA “Gerar e compartilhar” direto com a receita atual e “Personalizar”; sem GPS vira card curto “Arte da corrida”/“Abrir Arte”; goldens novos `activity-detail-route-story-dark.png` e `activity-detail-feedback-narrow-200-dark.png` e goldens de detalhe regravados/revisados.
- **PRD-14 — busca/filtro no histórico:** `ActivityHistoryFilter` puro (query normalizada pt-BR por data/modalidade/esporte/origem; modalidade, origem e período “Este mês/30/90 dias” por data local no fuso da atividade, preservando ordem), `ActivityHistoryFilterBar` (busca de uma linha + botão “Filtros (N)” abrindo sheet com `FlowRow`/`selectableGroup`/Role/48 dp + “Limpar”/“Aplicar”), estado vazio de filtro com “Limpar filtros”, dica `FIRST_IMPORT` oculta sob filtro ativo, meses/lazy keys/“Ver mais”/“Comparar meses”/imports preservados; `TimeProvider` injetado no `ActivitiesViewModel`; golden novo `activities-filter-empty-dark.png` e `activities-{dark,light,narrow-200-dark}.png` regravados/revisados; 18 testes puros + VM/UI.

**Entregue na Fase 5:**
- **PRD-05 restante:** `ActivityDetailDeriver` (novo) expõe `nextPlanStep` via `StorySessionResolver` (próxima sessão da mesma semana, sem priorização inventada; descanso suportado); `activityReadingLines` adiciona “Próximo do plano: dd/MM · título/Descanso” só se houver espaço (≤3 linhas).
- **PER-05 restante (crop):** `ArtPhotoLoader.loadSource` (foto inteira uma vez, `inSampleSize`, sem upscale); `ArtCropEditor` usa fonte única por `photoId` e recorta no Canvas com o mesmo `ArtPhotoCrop.resolve`/arredondamento do loader; foco/zoom não redecodificam (`sourceLoads == 1` em teste), sem reciclar bitmap em uso (ADR 0061 §7); `Aplicar` inalterado.
- **ARQ-07:** formatadores genéricos em `ui/common/ActivityFormatting.kt`; `ui/activities/ActivityFormatters.kt` mantém wrappers finos (WIP de Hoje intocado); imports atualizados em detalhe/tendências/dados/importador; testes de equivalência.
- **ARQ-01/ARQ-06:** `ActivityDetailViewModel` 857→**567 linhas**, sem `@Suppress`; extraídos `ActivityDetailDeriver` e `ActivityDetailLinkFeedbackController` (vínculo/undo/feedback, guards, logs estruturais, refresh derivado); removida a entrada `LargeClass` do baseline do detekt (permanece `LongParameterList` com assinatura atual).
- **TST-02:** auditoria de `Instant.now()`/`LocalDate.now()`/`System.currentTimeMillis()` nas árvores de teste de Corridas/Detalhe/Story vazia; `StoryStudioContentTest` mantém `waitUntil(20_000)` documentado (sem mascarar flake).

**Verificação real (um build por vez, `--no-parallel --max-workers=3`, memória ≥1 GiB):**
- `./gradlew :core:domain:test --tests 'com.meucoach.core.domain.story.RouteProjectionTest'` → BUILD SUCCESSFUL (up-to-date; testes verdes nos agentes).
- `./gradlew :core:data:testDebugUnitTest --tests '...MeuCoachDatabaseMigrationTest' --tests '...ActivityRepositoryTest' --tests '...UserDataRepositoryTest' --tests '...SessionExecutionRepositoryTest'` → BUILD SUCCESSFUL em 9s.
- `./gradlew :app:testDebugUnitTest` focado (application link/comparison/replace, `story.*`, TrashPurge/DataReset, `ui.activities.*`, `ui.activitydetail.*`, `ui.data.*`, `ui.importer.*`, `ui.trends.*`) → **1.268 testes, 1 falha** (assert antigo `ImportedRunPromptViewModelTest` esperando RPE null; corrigido para preservar 6); reexecução da classe → BUILD SUCCESSFUL 9/9.
- `./gradlew :app:detekt spotlessCheck` → BUILD SUCCESSFUL (4s); `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL (16s); `./gradlew :app:verifyRoborazziDebug --tests '...ActivitiesScreenshotTest' --tests '...ActivityDetailScreenshotTest'` → BUILD SUCCESSFUL (14s).
- Goldens novos: `activities-filter-empty-dark.png`, `activity-detail-feedback-narrow-200-dark.png`, `activity-detail-route-story-dark.png`; regravados/revisados: `activities-{dark,light,narrow-200-dark}.png`, `activity-detail-{dark,light,narrow-200-dark,splits-narrow-200-dark}.png` (demais de detalhe re-gravados sem mudança de conteúdo).
- `python3 tools/check_docs.py`: schema 36/motor/diagrama/links/evidências OK; falha **somente** em `TESTING.md` pela contagem de `@Test` do WIP concorrente de Hoje (arquivo não tocado; atualizar quando o WIP for consolidado). `PROGRESS.md`/`ROADMAP.md` atualizados; `DATA_MODEL.md` 2.22, `PRIVACY.md` 1.9, `SPORTS_SCIENCE.md` 1.60, `ARCHITECTURE.md` (Room v36 + migrações/ADRs) atualizados.

**Pendências honestas:** ADRs 0106–0109 aceitos pelo usuário 0 em 28/12/2026; `TESTING.md` fora de sincronia por WIP alheio; validação em aparelho real de FGS `dataSync`/MediaCodec/notificação Android 12+ e TalkBack/200% físico pendente; itens de Fase 5 não executados por escopo/risco: UIX-15 externalização ampla de strings, UIX-13 espaçamentos 6/10/14/7 dp no Studio/lista, PER-06 isolamento do progresso em `StateFlow` próprio (foto viva ainda espelhada em `ActivityDetailUiState`), PER-08 `LazyColumn` completo das abas do Studio (gate de viewport/cache mantido), PER-02 emissão progressiva do detalhe, PER-09 cache de invariantes de rota/splits/zonas, PER-11 paginação/`LIMIT` de jobs/atividades, seções de `StoryStudioSheet`/redução do bag de callbacks.

## Sessão 2026-12-28 — ADR 0105 emenda de aparelho: dedup HC×arquivo (km cheio do Zepp)

**Objetivo:** validação no S24U do usuário 0 (permissões de exercício+histórico concedidas no aparelho, sync real do Zepp) expôs um defeito de dedup: 8 sessões HC entraram como atividades novas duplicadas das TCX/FIT existentes.

**Evidência (banco somente-leitura via `run-as`, antes/depois):** baseline 29 atividades (27 TCX + 2 FIT) → 37 após o sync, **zero alternates**. As 8 HC (29/11–20/12) têm o mesmo segundo de início das TCX/FIT correspondentes e duração igual (±54s num caso), mas a distância HC vem sistematicamente **arredondada para baixo ao km cheio** (4.899→4.000 m; 5.747→5.000; 5.016→5.000…) e sem FC (Zepp não publica FC agregada no HC: 8/8 com HR nula). A tolerância semântica de ±1% não fundia nenhuma — volume/carga dobrados nessas corridas.

**Entregue:** pares envolvendo `HEALTH_CONNECT` no `ActivityDeduplicator` aceitam duração ±120s e distância por ±1% **ou** pela janela do km cheio (`hc ≤ arquivo < hc + 1.000 m`, nas duas orientações); início ±1s continua âncora; pares arquivo×arquivo seguem estritos (guarda testada). Testes +5 canônicos: `ActivityDeduplicatorTest` +4 (km cheio funde e TCX vence na deduplicação, drift de duração, início diferente não funde, arquivo×arquivo continua estrito) e `ActivityRepositoryTest` +1 (TCX substitui a HC floored preservando-a como alternate). ADR 0105 emendado com a evidência e a limpeza (apagar as duplicatas HC na UI; guard impede ressurreição, purga+re-sync funde como alternate).

**Verificação:** focados verdes (dedup + repositório); `./gradlew check spotlessCheck` → **BUILD SUCCESSFUL em 4m01s** na segunda tentativa (primeira morreu por daemon sob pressão de memória das frentes paralelas; disponível voltou a 2,5 GiB e a regra foi respeitada — sem elevar heap). Contagem 4.938→**4.943** (`TESTING` 1.115).

**Re-sync de aparelho (mesmo dia, após instalar o APK com a emenda):** watermark de exercício limpo (app parado, toggle/permissões intactos) + sync completo de 365d no aparelho → (a) as 8 duplicatas na lixeira **não ressuscitaram** (guard → `ConflictingTrash`), (b) **12 sessões HC fundiram como alternates** das TCX correspondentes (regra do km cheio aprovada em dado real), (c) **8 corridas HC legítimas de outubro** entraram como canônicas (nunca haviam sido importadas por arquivo), (d) um fragmento de auto-detect de **4s/7m** entrou como canônica. Correção imediata: mapper rejeita sessões <60s (`INVALID_DURATION`, +1 teste no mapper, total **4.944**); fragmento removido do banco por soft-delete assistido (app parado, backup prévio, mesmas escritas do `deleteActivity`), com cópias temporárias apagadas do aparelho e do host ao final. Estado final verificado por leitura do banco: **37 visíveis** (27 TCX + 2 FIT + 8 HC de outubro), 9 na lixeira (8 duplicatas + fragmento), 12 alternates HC, integridade ok. APK com o guard reinstalado (`adb install -r`, dados preservados).

**Pendências:** (1) reinstalar o APK com a emenda e apagar as 8 duplicatas HC na UI conferindo contagem/volume de volta a 29; (2) suíte completa da fatia B já verde nesta rodada (inclui detekt/lint de `app` pendentes anteriormente); (3) integração ao main segue dependendo das frentes paralelas.


## Sessão 2026-12-28 — ADR 0105: corridas do Health Connect (fatia B do ADR 0104)

**Objetivo:** antes das demais pendências (integração ao main, validação no aparelho), importar as corridas que outros apps já gravaram no Health Connect — sem exportar arquivos. Decisões do arquiteto-chefe com a equipe (2 subagents + Context7/AAR 1.1.0): sessão sem evidência de distância é **pulada e contada** (nunca `distanceM = 0`); permissões de exercício **separadas** do conjunto diário; histórico (>30d) como passo de consentimento próprio e reversível.

**Entregue:**
- **`core:data`:** `HealthConnectExerciseSource` (adapter: sessões na janela paginadas, 1 aggregate por sessão — distância/FC/calorias — filtrado pela origem da sessão, amostras de FC da mesma origem) + interface `HealthExerciseSource`; `HealthConnectExerciseMapper` puro (tipos 56/57 com modalidade derivada — 57→`TREADMILL/PARSER`, 56→`UNKNOWN` —, laps reais quando válidos, FC só 30–250 recortada, pace derivado, `sourceId` estável `origem:id|start:end`, skips `NON_RUNNING/FUTURE/INVALID_DURATION/NO_DISTANCE`); `HealthConnectExerciseSyncService` espelho do diário (mutex/epoch/writeMutex, watermark **próprio** no `HealthSyncStore`, baldes mensais, teto de 1.000 sessões/sync, janela inicial 30d ou 365d conforme `READ_HEALTH_DATA_HISTORY`); toggle opt-in persistido no store (default desligado).
- **Guard de identidade (sem schema):** `saveImportedActivity` com `sha = null` + `(source, sourceId)` HEALTH_CONNECT → `Duplicate`/`ConflictingTrash` antes do dedup semântico, e `recordAlternate` não empilha alternate de mesma identidade — re-sync idempotente sem ressuscitar lixeira (limitação documentada: sessão atualizada pelo escritor não enriquece, como reimportar mesmo sha).
- **App:** manifest +`READ_EXERCISE`/`READ_DISTANCE`/`READ_HEART_RATE`/`READ_HEALTH_DATA_HISTORY`; DI do source+service; VM com estado de exercício (toggle, grants, histórico, syncing, mensagem) sem tocar o fluxo diário existente; card “Corridas do Health Connect” na Saúde (toggle → permitir leitura → histórico completo opcional → sincronizar agora). Sync automático no resume fica para fatia futura.
- **Testes (+23 canônicos: 4.915→4.938; `core:data` 387→404, `app` 2.526→2.532):** mapper puro 8 (completo com laps/FC, treadmill, skips por tipo/sem distância/futura, FC implausível, fallback de identidade), sync service 6 (sem perfil, sem permissão, janela 30d, janela 365d com histórico, re-sync `Duplicate`, epoch rotacionado aborta), guard do repositório 3 (idempotência sem alternates, trash conflict, FIT substitui HC sem empilhar), VM 2 (toggle persiste+sincroniza, sem grants pede autorização), tela 4 (toggle, botão de permissão, histórico só sem a permissão). Goldens da Saúde verificados sem alteração (card abaixo da dobra).
- **Docs:** ADR 0105 (desenho completo + limites), ponte no ADR 0104 §2.2, `PRODUCT` 1.12, `ROADMAP` 1.177, `TESTING` 1.114 (4.938).

**Verificação (comandos/resultados reais):**
- TDD vermelho→verde nos focados: mapper 8/8, sync service 6/6, `ActivityRepositoryTest` 24/24, `HealthConnectViewModelTest` e `HealthScreenTest`/`HealthConnectContentTest` verdes; `verifyRoborazziDebug` das métricas verde sem regenerar golden; `:core:data:detekt` verde após refatorar `syncLocked` (prepare/processChunk/runChunks) e o mapper (return único) — sem supressões.
- **Suíte completa PENDENTE de memória:** com 981 MiB disponíveis o `check` morreu por daemon; na nova tentativa o plugin `android-memory-guard` bloqueou na largada (224 MiB disponíveis < reserva de 768 MiB, outras frentes ocupando a máquina). Daemon desta worktree encerrado (`--stop`), heap não elevado, nenhuma nova tentativa disparada. Faltam: `./gradlew check spotlessCheck` completo (inclui detekt/lint de `app` e suítes não focadas).

**Pendências / próximo passo exato:** (1) rodar `./gradlew check spotlessCheck` completo quando houver ≥~1 GiB livres (um build por vez via `flock`); (2) validação no aparelho com o usuário 0 (conceder exercício+histórico, sincronizar Zepp real, conferir primeira semana semeada/volume); (3) integrar a branch ao main quando as frentes paralelas commitarem; nada pushado além dos commits anteriores até a suíte completa — commits desta fatia locais (`feat(core-data)`/`feat(app)`/`docs`).


## Sessão 2026-12-28 — ADR 0104 fatia A: import ZIP no staging (branch feat/adr-0103-atletas-que-ja-treiam)

**Objetivo:** após congelar as fatias 1–3 do ADR 0103 em branch com push para o remoto (backup), remover o atrito de trazer o histórico do migrante: exports Garmin/Strava chegam como ZIP e hoje exigiam descompactar e selecionar arquivo a arquivo. Health Connect `ExerciseSession` fica registrada como fatia B (permissão de histórico + fluxo próprios, validação com aparelho depois).

**Entregue (ADR 0104 aceito pelo usuário 0):**
- **Staging (`ImportStaging`):** detecção de ZIP por magic bytes (`PK\x03\x04`/`PK\x05\x06`/`PK\x07\x08`) no arquivo já copiado; `expandZip` extrai entradas FIT/TCX/GPX (case-insensitive, subpastas achatadas, nomes gerados em disco — zip-slip impossível por construção) reusando os guardas do staging por entrada (64 MiB, vazio falha sozinho, `.part`+rename), teto de 2.000 entradas, entradas `.fit.gz`/`.tcx.gz`/`.gpx.gz` descompactadas via `GZIPInputStream` (export Strava); demais entradas ignoradas; o ZIP é sempre apagado após expandir (inclusive corrompido). Retorna `ZipExpansion(stagedFiles, failures)` com falha nomeada por entrada ruim e falha única para ZIP corrompido/sem corridas.
- **Coordenador (`ImportCoordinator.enqueue`):** URI que staged como ZIP expande para uma job por entrada pelo pipeline existente (worker/`StagedImportProcessor`/`ImportService`/dedup intocados); falhas de expansão entram na mesma lista de falhas do enqueue; arquivos comuns e seleção mista seguem idênticos.
- **Testes (+7 canônicos: 4.908→4.915, `app` 2.519→2.526):** `ImportStagingTest` +5 (expansão com subpastas/extensões mistas e bytes relidos, `.fit.gz`, corrompido com falha nomeada e ZIP apagado, sem corridas, entrada vazia isolada); `ImportCoordinatorTest` +2 (ZIP→2 requests com nomes das entradas; corrompido não bloqueia arquivo válido). Sem dependência nova (`java.util.zip`), sem schema/`core:data`.
- **Docs:** ADR 0104 (fatia A implementada; fatia B Health Connect desenhada e adiada com os pontos de decisão), `PRODUCT` 1.11, `ROADMAP` 1.176 (P0-08), `TESTING` 1.113 (4.915).

**Verificação (comandos/resultados reais):**
- TDD vermelho: suítes focadas falharam por `isZip`/`expandZip` inexistentes antes da implementação.
- Focado verde: `ImportStagingTest`+`ImportCoordinatorTest`, suíte `app/importer.*` completa e `:app:detekt` (após corrigir `ThrowsCount`/`MayBeConst` sem supressão).
- `./gradlew check spotlessCheck --no-parallel --max-workers=2` → **BUILD SUCCESSFUL em 3m** (exit 0), com memória conferida antes (1,5 GiB disponíveis > piso de ~1 GiB da regra global atualizada; um build por vez via `flock`, heap não elevado).

**Pendências / próximo passo exato:** (1) validação com aparelho conectado (usuário 0 fará junto): cadastrar “já treino” + importar ZIP real de exportação → primeira semana semeada conferida em tela; (2) integrar a branch ao main quando as frentes paralelas commitarem (conflitos esperados nos assemblers/onboarding); (3) fatia B (Health Connect `ExerciseSessionRecord` + `PERMISSION_READ_HEALTH_DATA_HISTORY`, FR-007) em ADR/fatia próprios; (4) commits da fatia A na branch (`feat(app)` + `docs`) junto desta sessão.


## Sessão 2026-12-28 — ADR 0103 fatia 3: caps por sessão escalados por base demonstrada (filler honesto)

**Objetivo:** fechar o programa do ADR 0103 na mesma worktree dedicada (base CP-07, ainda sem commit): parar de estrangular sessões individuais de quem já demonstrou volume alto, sem afrouxar nada para quem está começando. Decisão do usuário 0: **filler honesto** — qualidade de 60 min sem escalar repetições do template, minutos restantes declarados como rodagem leve na copy.

**Entregue:**
- **Gate único:** `ADVANCED` + base demonstrada ≥300 min/semana → fácil ≤75, qualidade ≤60, longão ≤210 (`weekly-plan-v22`). Base = novo `VolumeProgression.demonstratedBaseMinutes` (máximo planejado utilizável ou seed importado, mesma janela/janela de elegibilidade da fatia 1), computada no gerador **antes** do layout e reusada em `plannedDuration` (via `DurationPlan.easyCapMin/qualityCapMin`), `longRunTarget`/`longRunCap` (incl. copy do longão) e `applyLongRunHonesty`. Fora do gate, tudo idêntico a hoje (fácil 60, qualidade 45, longão 150/180, máx. 2 qualidades/semana).
- **Semântica preservada:** tetos são tetos — o total semanal continua vindo da base demonstrada/gates (`VolumeProgression`) e `fitToVolume` só encolhe; a dose de trabalho dos templates de qualidade **não** cresce (o excedente aparece como “Complete os N min restantes em ritmo leve” em `WorkoutStructure.steps()`, já existente); pisos, share de 28%, rampa do iniciante, taper, deload e o fallback sem plano (`WorkoutRecommender` ≤60) intactos.
- **Testes (+4 canônicos: 4.904→4.908, `core:domain` 1.777→1.781):** `demonstratedBaseMinutes` (planejado tem precedência, seed vale sem plano, janela de 4 semanas); gerador com gate ligado (`ADVANCED`+base 500: fácil 75, qualidade 60 com filler declarado na estrutura, longão ≤210), gate desligado por base (299: tetos standard) e por nível (`INTERMEDIATE`+base 500: 60/45); asserções de versão atualizadas para v22 (teste de versão + golden da ponte; fixture legada `weekly-plan-v20` do gateway de dados intacta por ser dado armazenado).
- **Docs:** ADR 0103 §2.3 (fatia 3 implementada + decisão filler), `SPORTS_SCIENCE` 1.59 (§8.3), `ROADMAP` 1.175 (P1-05), `TESTING` 1.112 (4.908), `ARCHITECTURE`/`DATA_MODEL` (motor atual v22). Sem schema, dependência ou regra nova.

**Verificação (honesta — memória):**
- Focado verde: `VolumeProgressionTest`+`WeeklyPlanGeneratorTest` (gate ligado/desligado/nível + filler) e `:core:domain:check` completo (testes+detekt+Kover) antes do esgotamento.
- **Suíte completa verde após janela de memória:** três tentativas de `./gradlew check spotlessCheck` morreram com “Gradle daemon disappeared” sob OOM das frentes paralelas (15 GiB usados, swap cheio); o daemon desta worktree foi encerrado (`./gradlew --stop`) e nenhum build foi disparado com menos de ~1 GiB disponível (regra global atualizada 28/12/2026: prioridade de memória dos agentes, reserva <768 MiB do plugin). Com 1,5 GiB disponíveis, `./gradlew check spotlessCheck --no-parallel` → **BUILD SUCCESSFUL em 1m24s** (exit 0) e `:app:assembleDebug` → **BUILD SUCCESSFUL em 7s**, um build por vez via `flock`, sem elevar heap.

**Pendências / próximo passo exato:** (1) integrar fatias 1–3 ao main reconciliando o WIP paralelo (âncoras da fatia 1 nos assemblers atuais + onboarding/semantics da árvore atual); (2) conectores (Health Connect `ExerciseSession` + `PERMISSION_READ_HEALTH_DATA_HISTORY`, import ZIP) seguem no roadmap, fora deste ADR; (3) validação no aparelho (cadastro “já treino” + import semeando a primeira semana + caps de um `ADVANCED` com base ≥300) pendente; nada commitado — commit só com pedido explícito.


## Sessão 2026-12-28 — ADR 0103 fatia 2: onboarding “já treino” (Via A, sem schema)

**Objetivo:** continuar o programa do ADR 0103 na mesma worktree dedicada (`seed-historico-importado`, base CP-07, ainda sem commit e sem tocar o main das frentes paralelas): ramo “Já corro regularmente” no passo 0 para quem já treina nascer no próprio volume — sem schema novo, sem UI além da seção do ramo, sem mudar motor/schema/dependência.

**Entregue:**
- **Form/validator (`OnboardingForm.kt`):** campos `alreadyRunning`, `currentDaysPerWeek`, `currentMinutesPerWeek`, `currentLongRunMinutes`, trio da última prova (`lastRaceDistanceKm`, `lastRaceTimeParts/Unit`, `lastRaceDate`) e `experienceTouched`; novos `OnboardingField`s roteados ao passo 0 (`ABOUT_FIELDS`). `validateRegular` (só com o toggle ligado): dias 1–7, minutos 30–2.400, longão 10–400 e ≤ minutos da semana, exclusão com o opt-in do Começo; trio da prova “tudo ou nada” (distância 1–100 km com vírgula aceita, data não futura, tempo 8min–3h). Prova >56d **não é erro** — só não calibra.
- **Tier A no save:** `lastRaceCalibration` espelha os gates do `CalibrationCalculator.calibrate` Tier A (≤56d, 1–100 km, 8–180 min, VDOT 10–90) com as equações públicas do domínio (sem perfil provisório fictício); `resolvedCalibration` dá precedência total sobre o caminho MANUAL (novo helper `manualCalibration` preserva a semântica ADR 0089), grava `PERFORMANCE` + referência da prova + `vdotCalibratedAt = hoje` (espelho de `CalibrationViewModel.save()`), mantém o LTHR manual como fallback (sem FC média coletada) — e só no **primeiro** save (`existing == null`; edição preserva a calibração existente). `toProfile` foi fatiado em `resolvedCalibration`/`manualCalibration` para o detekt de complexidade voltar ao teto.
- **ViewModel:** `update()` aplica a sugestão de experiência (≥300 min/sem ou longão ≥120 → `ADVANCED`; ≥120 min/sem ou ≥3 dias com ≥90 → `INTERMEDIATE`; convenção `LIMITED` do ADR) enquanto o usuário não tocou nos chips, e calcula o preview da calibração (`lastRacePreview`, ritmo+VDOT) a cada edição; `toggleDay` pré-preenche `ceil(min/sem ÷ dias/sem)` com o ramo ligado (fora dele, `"40"` como sempre); novo `selectPreferredLongRunDay` eleva o dia de longão preferido ao longão declarado.
- **Tela:** `RegularRunnerSection` no fim do passo 0 (card inset + switch com `contentDescription`, espelho do Começo), visível só em criação com `runAnswer == RUNS_20` (partição estrutural com o Começo; chip do Começo também limpa `alreadyRunning`); campos numéricos/semana, trio da prova (`DateMask`, `TargetTimeField` com tagPrefix próprio) e preview; chips de Experiência marcam `experienceTouched`. `goalStep` recebe `onSelectLongRunDay` com default que preserva o comportamento anterior para testes/chamadores legados. Goldens do passo 0 intactos (seção colapsada abaixo da dobra).
- **Testes (+16 canônicos: 4.888→4.904, todos em `app` 2.503→2.519):** `OnboardingValidatorTest` +8 (ramo válido, obrigatórios, faixas, longão>semana, trio parcial, futura/fora de faixa, Tier A vencendo o pace manual com LTHR preservado, stale cai no MANUAL, Tier A só no primeiro save); `OnboardingViewModelTest` +4 (seed `ceil` no toggleDay, elevação do longão, sugestão até tocar nos chips, preview presente→null com prova velha); `OnboardingScreenTest` +4 (switch revela campos, oculto em edição, oculto sem 20 min, preview exibido).
- **Docs:** ADR 0103 §2.3 atualizado com a fatia 2 implementada (faixas, gates, semântica), `ROADMAP` 1.174 (P1-01) e `TESTING` 1.111 (4.904). Sem Room/schema, fingerprint, motor ou regra nova.

**Verificação (comandos/resultados reais):**
- Focado verde: `OnboardingValidatorTest`, `OnboardingViewModelTest`, suíte `ui.onboarding.*` completa (inclui screenshots existentes sem regenerar — seção abaixo da dobra).
- `./gradlew check spotlessCheck --no-parallel` → **BUILD SUCCESSFUL em 3m25s** após duas correções de detekt sem supressão (complexidade de `toProfile` 26→extração `resolvedCalibration`/`manualCalibration`; lint kdoc do spotless) e um default de callback que preservou o teste legado do picker; uma rodada intermediária caiu com daemon sob carga paralela e repetiu verde. `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v21, 4.904 `@Test`); `git diff --check` limpo.

**Pendências / próximo passo exato:** (1) integrar as fatias 1–2 ao main quando as frentes paralelas assentarem (âncoras da fatia 1 nos assemblers atuais + esta seção de onboarding sobre o form da árvore atual); (2) fatia 3 do ADR 0103 (caps por sessão escalados, gate `ADVANCED`+base ≥300, decisão filler×repetições na qualidade 60) em fatia própria; (3) conectores (Health Connect `ExerciseSession` + `PERMISSION_READ_HEALTH_DATA_HISTORY`, import ZIP) seguem no roadmap; (4) validação no aparelho do cadastro “já treino” + import pós-cadastro pendente; nada commitado — commit só com pedido explícito.


## Sessão 2026-12-28 — ADR 0103 fatia 1: seed de volume do histórico importado (worktree dedicada)

**Objetivo:** auditoria (4 subagents + arquiteto-chefe) sobre o migrante que já treina concluiu que o motor individualiza intensidade, mas a **base de volume ignorava todo o histórico pré-app** (`hasPlan` obrigatório), impondo a dose inicial 110/160/200 e meses de rampa a +6%. Decisões do usuário 0 (28/12/2026): base do seed = máximo das últimas 4 semanas importadas; escopo = fatia 1 completa (ADR + motor + projeção + testes + docs, sem UI/schema). Trabalho executado **somente na worktree** `seed-historico-importado` (HEAD `67873070`, base CP-07, detached), isolado das frentes paralelas do main — 6 arquivos do main têm WIP não commitado que difere deste HEAD (assemblers da Hoje/ADR 0092); os arquivos do motor tocados eram idênticos. Nada commitado.

**Entregue (ADR 0103 aceito):**
- **Domínio:** novo `VolumeGrowthBlock.SEEDED_FROM_IMPORTS`; `VolumeProgression` consulta o seed só sem referência planejada utilizável e fora de semana especial — elegibilidade: ≥2 semanas importadas nas últimas 4 (≥2 sessões fortes, ≥60 min cada, mais recente a ≤14 dias), base = maior semana elegível, **mantida sem crescimento** (capada pela disponibilidade), `hasUsableReference` enxerga o seed (suprime a ponte pós-Começo indevida, ADR 0090 §2.3). Gates de crescimento extraídos para `growthBlock` (detekt de complexidade). `VolumeReference.hasPlan` documentado como fronteira de consumidores.
- **Gerador:** `weekly-plan-v21`; semana semeada com confiança `LOW` e regra **`R-PLAN-17`** no lugar de `R-PLAN-01`/`R-PLAN-15` (evidências existentes `EV-GABBETT-2016`/`EV-SEILER-2010`); rationale nomeando o histórico importado (“No seu histórico importado, na semana de … você fez … min. Esta semana: …, sem aumento”), sem nota de extra nem hint de adesão. `BEGINNER` semeado recebe minutos, nunca `QUALITY` (`R-PRESC-04` intacto).
- **Projeção `:app`:** `VolumeReferenceProjection.build(..., anchorWeekStart)` emite referências sem plano (`createdOn=null` preservado) agrupadas por segunda em `[anchor−12sem, anchor)` quando há âncora; sem âncora, comportamento legado bit a bit. Âncora nos 5 chamadores de produção (Hoje geração/ciclo, prévia de domingo, `ReplanContextBuilder`, Perfil/ciclo); graduação segue sem âncora (consome `strongRuns` cheios). Mesociclo (deload), taper (ADR 0066) e adesão (ADR 0042) **não** leem as referências importadas — sem efeitos colaterais; `CycleOverview` passa a ver o histórico de carga importado (leitura honesta existente).
- **Testes (+13 canônicos: 4.875→4.888; `core:domain` 1.767→1.777, `app` 2.500→2.503):** `VolumeProgressionTest` +8 líquidos (seed mantido/máximo, 1 semana não semeia, 1 sessão/semana não semeia, <60 min não semeia, histórico velho não semeia, cap de agenda, plano vence o seed, semana especial ignora, `hasUsableReference`); `WeeklyPlanGeneratorTest` +2 (ADVANCED semeado acima de 200 com `R-PLAN-17`/LOW/copy; BEGINNER semeado sem `QUALITY`) + versão v21; `VolumeReferenceProjectionTest` +3 (emissão planless com âncora, plano vence dedup, janela de 12 semanas); golden `G-START-BRIDGE-01` só com a versão v21 atualizada. O teste legado “semana sem plano nunca é referência” foi substituído pelo novo contrato (sem âncora/sem elegibilidade segue `NO_HISTORY`).
- **Docs:** ADR 0103 (desenho completo + fatias 2–3 e conectores registrados), `SPORTS_SCIENCE` 1.58 (§8.3 + linha `R-PLAN-17` no §14), `ROADMAP` 1.173 (P1-05), `TESTING` 1.110 (4.888), `ARCHITECTURE`/`DATA_MODEL` (motor atual `weekly-plan-v21`). Sem schema, dependência, UI nova ou dado real.

**Verificação (comandos/resultados reais):**
- TDD vermelho: `:core:domain:test` focado falhou por `SEEDED_FROM_IMPORTS` inexistente (9s) antes da implementação.
- Focado verde: `VolumeProgressionTest`+`WeeklyPlanGeneratorTest`, `:core:domain:test` completo, `VolumeReferenceProjectionTest`, suítes `ui.today.*`/`application.*`/`ui.profile.*` do app (76 suítes, 0 falhas nos XMLs).
- `./gradlew check spotlessCheck --no-parallel` → **BUILD SUCCESSFUL em 4m17s** (226 tarefas) após extrair `seededDecision`/`growthBlock` (detekt `CyclomaticComplexMethod` 21→abaixo do teto 20 e lint kdoc do spotless corrigidos sem supressão); primeira rodada caiu com “Gradle daemon disappeared” sob carga paralela e repetiu verde. `:app:assembleDebug` verde; `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v21, 4.888 `@Test`, links, 24 DOI); `git diff --check` limpo.

**Pendências / próximo passo exato:** (1) integrar esta worktree ao main (base CP-07) reconciliando o WIP paralelo da Hoje/ADR 0092 nos assemblers — os chamadores da âncora na árvore atual do main são `TodayWeekAssembler`/`TodayDayAssembler`/`application/TodayPreviewGenerator`, não os `ui/today/*` desta base; (2) fatia 2 do ADR 0103 (onboarding “já treino”, Via A sem schema: disponibilidade pré-preenchida + Tier A da última prova) em fatia própria; (3) fatia 3 (caps por sessão escalados com gate `ADVANCED`+base ≥300, decisão filler×repetições) e conectores (`ExerciseSessionRecord` do Health Connect com `PERMISSION_READ_HEALTH_DATA_HISTORY`, import ZIP) seguem registrados, não iniciados; (4) validação no aparelho do fluxo migrante (importar 4+ semanas reais sanitizadas → primeira semana semeada) pendente; nada commitado — commit só com pedido explícito.


## Sessão 2026-12-27 — CP-08: bloqueado no gate de opt-in/custo (deploy CP-07 confirmado; S24U conectado; nenhuma chamada paga)

**Objetivo:** executar somente o CP-08 (eval final + deploy/smoke do proxy no Dokploy + validação no S24U + aceite do usuário 0; premissas P0-1..P0-4/ADR 0099 §2.3/§2.5/§2.6/§7 e gates §9.2 pré-registrados), sem flip do default, CP-06b ou CP-09; sem chamada paga sem opt-in explícito e teto autorizado.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `678730706e94b4ff3d3d0b42817c819423271112` (`feat(coach): adiciona guardião determinístico D-03 no caminho pago (CP-07)`), branch `dev`, árvore limpa; prompt `docs/PROMPT_CONTINUACAO_CP-08_2026-12-26.md` rastreado no commit; nenhum segredo/`.env` real/`fixtures/private/`/`docs/private/` lido ou impresso.

**Gate e decisões do usuário 0 (27/12/2026):**
- **Deploy/Dokploy:** sem credencial/CLI do Dokploy no ambiente; usuário 0 confirmou via ferramenta de decisão que produção no Dokploy roda o commit CP-07 (`feat(coach): adiciona guardião determinístico D-03 no caminho pago (CP-07)`), sem redeploy nesta sessão.
- **Checagens externas sem segredo (27/12/2026):** `GET /health` → **200** em 0,98 s (`ok upstreams=deepseek,go,openrouter`); `GET /health?probe=true` → **200** em 3,09 s (`upstream deepseek configured reachable=false`; `go`/`openrouter` `reachable=true`; registrado sem conclusão sobre a rota autenticada); `POST /api/v1/coach/livre/chat` sem token → **401** `application/x-ndjson` `{"type":"error","code":"unauthorized"}` (rota publicada + auth antes do upstream); `POST /api/v1/coach/explain` sem token → **401** `text/plain` (legado intacto). Nenhum token/valor secreto impresso.
- **Opt-in/custo:** na decisão de teto, usuário 0 respondeu “deixe que os testes eu vou fazendo ao longo do uso” — **sem opt-in explícito/teto de gasto nesta sessão**; **nenhuma chamada paga** à DeepSeek (nem smoke real autenticado, nem eval, nem rubrica) foi feita; `DEEPSEEK_API_KEY` segue só no ambiente da máquina (presença, valor nunca lido/impresso).
- **Aparelho:** após a decisão, S24U conectado (`adb devices -l`: `RQCX209N5SK`, `SM_S928B`, Android 17); app instalado `com.meucoach.app` 0.1.0 (`lastUpdateTime` 26/12/2026 15:24:50) apenas inspecionado por metadados estruturais; nenhuma instalação/uso/consentimento/chamada de nuvem/validação de UI executada.

**Resultado do gate (honesto):**
- **CP-08 NÃO VERDE / BLOQUEADO no gate de opt-in/custo e smoke real.** Sem smoke autenticado, sem eval end-to-end app/proxy (corpus 62 × repetições/rubrica cega/preferência vs local), sem injeção de falhas no aparelho e sem validação de acessibilidade/estados no S24U. Gates §9.2 e meta de falsos positivos ≤5% do CP-07 **NÃO AVALIADOS/NÃO VERIFICÁVEIS**; classes janela/referente/ferramenta errada não medidas; sem relatório de eval.
- **Invariância preservada:** default **LOCAL**; nenhuma chamada de nuvem sem DP-16; `DEEPSEEK_API_KEY` segue só no ambiente da máquina (valor nunca lido/impresso; `grep -RIn` em `app/src/main`, `app/build.gradle.kts` e `install.sh` sem ocorrências); diff só de docs (nenhum `.kt`/schema/dependência/`infra/coach-proxy`/`core:coach-contract`/`core:data`/motor/`SPORTS_SCIENCE.md`/`install.sh`/UI/goldens/`app/src/debug`/`testDebug`); `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados; nenhum flip/CP-06b/CP-09.

**Verificação (comandos/resultados reais):**
- `time ./gradlew check spotlessCheck :app:assembleDebug --no-parallel` → **BUILD SUCCESSFUL em 8s** (249 tarefas: 10 executadas, 1 do cache, 238 up-to-date; lint/detekt/Kover/FIT 93,01% 572/615/APK verdes).
- Testes focados de wiring/default/LOCAL/key: `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.coach.DeepSeekLivreWiringTest' --tests 'com.meucoach.app.coach.CoachLivreRoutingWiringTest' --tests 'com.meucoach.app.coach.litert.CoachLivreProvidersTest' --no-parallel --rerun-tasks` → **BUILD SUCCESSFUL em 1m11s** (78 tarefas executadas).
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.875 `@Test`**, links resolvidos, 24 evidências DOI); `git diff --check` limpo.

**Pendências / próximo passo exato:** (1) **próximo passo exato:** para destravar CP-08, usuário 0 precisa dar **opt-in explícito com teto de custo** para o smoke autenticado e o eval B-only no proxy real (estimativa declarada: smoke ~US$ 0,001; 82 execuções B-only ~US$ 0,23 típico / ~US$ 3,62 no teto conservador de 4 rodadas/32k/1200 tokens por execução; 3ª repetição do âncora ~US$ 4,50 no teto) e decidir sobre a rubrica cega (rater/n/ordem/empate) e o baseline local; alternativa: manter o default **LOCAL** e validar ao longo do uso, sem declarar CP-08 verde nem flip; (2) smoke real autenticado + `usage`/cache/custo + injeção de falhas (rota morta/503, 429+`Retry-After`, timeout, avião, parse/`finish_reason`, cancelamento/reparo) + validação no S24U (streaming pós-guarda/badge/preferência/DP-16/apagar/export/delete/acessibilidade) continuam pendentes; (3) `probe` externo retornou `deepseek configured reachable=false` em 27/12/2026 — revalidar no smoke real; (4) CP-06b (`CHAT_SUMMARY` gerado) e CP-09 (`install.sh`/limpeza/docs finais) não iniciados; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados; (5) docs atualizados (`PROGRESS.md`, `ROADMAP.md` v1.173, `adr/0099`, `RUNBOOK.md` v1.4); nada commitado — commit só com pedido explícito do usuário 0.


## Sessão 2026-12-27 — Auditoria Corridas/Detalhe: Fases 0, 1A, 1B, 2 e 3 (11 agentes + arquiteto chefe)

**Status:** implementação sem commit e sem schema; auditoria em `docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md` (68 achados: 20 Altos, 37 Médios, 11 Baixos; Fases 0 e 1A concluídas, Fase 1B/2–5 pendentes).

**Entregue:**
- **Domínio/dados:** pace FIT por tempo em movimento/`avg_speed` (DAD-01); GPX sem tipo → `OTHER` (DAD-13); sanitizador compartilhado `Coordinates.kt` (`(0,0)` e saltos >30 m/s; rota/story/GPX/TCX/`hasRealRoute`, DAD-08); insights por metade de distância/tempo com volta fracionada e `UNKNOWN` sem hipótese térmica (`SPORTS_SCIENCE` §5.5, DAD-07); `HrZoneDistribution.elapsedSec` (DAD-05 domínio); `SessionComparison.unmeasuredTargets`, distância 0 sem veredito, resumo ciente de cobertura, linha de ritmo suprimida em esteira+RPE e RPE `5/10` (DAD-03/06/UIX-14); `ActivityChartData` com lacunas/duração real/sem clamp (DAD-12); `ActivitySummary.zoneId` + mapping (DAD-09); dedup semântica com lixeira via `findBetweenIncludingDeleted` → `ConflictingTrash` (DAD-10).
- **Detalhe/gráfico/zonas:** gráfico com lacunas, resumo acessível e escalas independentes; zonas com cobertura, rótulos canônicos, barra descrita, linhas agrupadas e 200% empilhado (golden novo `activity-detail-zones-narrow-200-dark.png`); modalidade com `Saving/Saved/Error`, recálculo de derivados e “Salvo.” só após sucesso (DAD-04); vínculo de sessão estruturada na calibração (DAD-14); diálogo de apagar com lixeira de 7 dias/foto removida agora/“Apagando...”/erro (PRV-03); copy “CORRIDA”, “Apagar corrida”, “Corrida não encontrada”, “Story/Arte da corrida”, mapa OpenFreeMap/OpenStreetMap com região aproximada, “Baixando o mapa público…”, “Compartilhar capa 9:16” (PRD-09/PRV-01); `navigationBarsPadding` (UIX-03); Story/art por `plan != null` (UIX-04); logs estruturais e higiene do VM (PRV-04/ARQ-08).
- **Studio:** nudge e “−/+” acessíveis (UIX-01/12); sem “selecionado” duplicado, papéis e `selectableGroup` (UIX-02); `accentSoft` com `textPrimary` (UIX-14); copy do card “Antes de gerar”, “Fechar estúdio”, remoção de foto, “STORY DA CORRIDA”/hints (PRD-09/UIX-14/PRV-01); logs estruturais.
- **Corridas:** agrupamento/linhas pelo `zoneId` de cada atividade (DAD-09); estado vazio com CTA única e loading/importar testados (PRD-10 parcial); status de importação por `McStatusLabel` com contraste AA (UIX-10); conflito de lixeira → “Restaure a corrida em Dados e serviços…” (PRD-09).
- **Privacidade/docs:** `PRIVACY.md` 1.6 (provedores de tile/relevo do Story/arte, região aproximada via `z/x/y`, IP, sem lat/lon exatos, atribuição no frame); ADR 0061 §7 (addendum sobre bitmap de prévia); logs sanitizados em `ArtPngExporter`/`PhotoStoryExporter`.

**Verificação real:** `:core:model:test :core:domain:check :core:data:test :app:testDebugUnitTest --tests 'com.meucoach.app.ui.activities.*' --tests 'com.meucoach.app.ui.activitydetail.*' :app:detekt :app:assembleDebug` verdes; `:core:domain:check` com Kover/detekt e FIT 92,34% (579/627, ≥90%); `verifyRoborazziDebug` dos screenshots de activities/activity-detail/story-studio/comparison verde; `spotlessCheck` verde; `git diff --check` limpo. Goldens regravados: `activity-detail-{dark,light,narrow-200-dark,splits-narrow-200-dark}.png`, `activity-detail-zones-narrow-200-dark.png` (novo), `activity-comparison-{dark,light,narrow-200-dark}.png`, `story-studio-*` afetados; `activities-*.png` bytes-idênticos.

**Fase 1B — distância ausente, avisos do parser e export redigido (ADR 0101, sem commit):** `ImportedActivity.distanceM`/`ActivityLap.distanceM` nullable (FIT/GPX/TCX retornam `null` sem distância, zero só medido); Room **v35** aditiva (`hasDistance` em activities/laps/activity_alternates com backfill `distanceM <= 0 → 0`; `activities.importWarnings TEXT`; schema 35 gerado; migração 34→35 testada); `ActivitySummary.hasDistance` (flag de presença, placeholder zero interno); domínio/dedup/calibração/insights (fallback tempo)/comparação (`actualDistanceM: Double?`)/story/tendências/prova/gateway sem zero falso; UI: lista “—” e resumo de mês com cobertura (`K de N com distância`), hero do detalhe “—/Distância não informada neste arquivo”, laps “—”, lixeira/import prompt/PRs sem 0,00 km; avisos FIT em pt-BR exaustivos persistidos por atividade + bloco “Sobre este arquivo” no detalhe + notificação com aviso/contagem; export JSON redige `sourceId`/`sourceFileSha256`/`deviceName`/`rawFilePath`/`fileName`/`sha256` para `null`, `distanceM` null + `hasDistance` + `importWarnings`; `PRIVACY.md` 1.7, `DATA_MODEL.md` 2.21, `ARCHITECTURE.md` v35, `SPORTS_SCIENCE` 1.58, ADR 0101; testes novos/atualizados em core/app, goldens novo `activity-detail-missing-distance-dark.png` e `data-management-{dark,light}.png` regravados; `check_docs` OK; testes focados de activities/activitydetail/import/data/importer/profile/calibration verdes (661), core:model/core:data e domínio das áreas verdes, `:app:detekt`/`assembleDebug` verdes; `VolumeReferenceTest` e `spotlessKotlinCheck` em `CompleteSession.kt`/`SessionCompletionRules.kt` ficaram vermelhos por WIP concorrente de Hoje fora do escopo.

**Fase 2 — fluxo, leitura, gráfico/trechos e Studio (ADR 0102, sem commit):** `ActivityInsightsCalculator.calculateForActivity` com fallback determinístico por amostras (meias por tempo, cobertura ≥50% de speed/FC, R-ACT-01/02, confiança LOW; laps preferidos; `SPORTS_SCIENCE` 1.59 + ADR 0102). Corridas: cards acionáveis (Ver corrida/Tentar de novo/Dispensar/Abrir lixeira), duplicadas separadas de concluídas, imports com atenção no topo + snackbar “Acompanhar” (rola até imports), `dismissImportJob`, teto preservando jobs de atenção, selo “Plano”/TalkBack, tempo no resumo do mês, “Comparar meses” no mês expandido, loading descrito, dica de primeiro import corrigida; `MeuCoachApp` liga `onOpenData`/`onComparePeriods`. Detalhe: `onScreenResumed` + `LifecycleResumeEffect` recarrega derivados preservando Studio/export; modalidade recolhida com “Corrigir” (UNKNOWN expandido); estados honestos de zonas/gráfico/trechos + CTA de calibração e aviso de amostras junto ao gráfico; “LEITURA DA CORRIDA” unificada no topo (remove “LEITURA DO COACH”, elogio genérico e “O que aprendemos” duplicado); hero 360dp/200% sem corte; headings; loading/progresso acessíveis; gráfico com marcas de km (cobertura ≥50%), toque/arraste, detalhe do ponto e “Ver tabela”; trechos com `tnum`, `/km`, destaque Mais rápido/Mais lento e resumo (também na leitura quando cabe). Studio: prévia Story/Arte/Foto viva 200% sem corte + retry, loading/progresso com descrições/live regions/`ProgressBarRangeInfo`, uma única CTA primária por aba, sheet `surfaceElevated`/`McDivider`/`McPillShape`/raios do DS (spacers 4dp ficam para polimento). Testes: core insights/data verdes, app focado (activities/activitydetail/tutorial/importer/data/profile/calibration) verde, `:app:detekt`/`assembleDebug`/`spotlessKotlinCheck` verdes, verify Roborazzi de activities/detalhe/comparação/story-studio/data/profile verde; goldens novos `activity-detail-hero-narrow-200-dark.png` e `story-studio-preview-error-narrow-200-dark.png`, além de activities/detalhe/splits/zonas/story-studio/art-studio regravados e revisados; `check_docs` pendente só da contagem de `@Test` do WIP paralelo de Hoje.

**Fase 3 — estabilidade, performance e arquitetura (sem commit):** ARQ-02 (`PhotoFilmExportController` com token monotônico por export, cancelamento/substituição seguros, progresso/publicação na Main via atualização atômica; teste de corrida cancelar/novo export e thread de fundo); ARQ-03 (`loadError`/`retryLoad` no detalhe e no Corridas, catch de enqueue, erros de WorkManager amigáveis, dica `firstRunTips` fora do combine); ARQ-04 (`StoryRecipe.withCamera`/`normalizedForDistance`/`isDurationAllowed`; CHASE 45/60 centralizado, 45 bloqueado em ≥10 km); PER-02/PER-04 (`openActivity` decodifica blob fora da transação, `openActivityWithModalityHeal` evita dupla decodificação, `updateModality` sem reabrir blob, `deriveDetail`/IO fora da Main; pendência emissão progressiva); PER-09 (`recomputeJob` cancelável/coalescido, não recalcula alvo efetivo igual; pendência invariantes); PER-11 parcial (IO de estilo de mapa; paginação/LIMIT pendente); PER-07/PER-01 (`PhotoStoryFrameRenderer` com estado preparado e desenho direto no canvas sem bitmap intermediário; `FilmPreview` 360×640@8fps com gate de viewport/cache/conflate/estado imutável; golden `art-studio-tab-photo-film-dark.png` regravado); PER-05 (Story debounce/sessão reutilizada/logo-sprites fora da Main; Arte com `ArtPhotoPreviewCache` compartilhado e crop com debounce; `CancellationException` relançada); PER-03 (`chartData`/`routeData`/`hasHeartRateSamples` pré-computados no VM; cards recebem dados prontos, sem `samples.any`); PER-06 parcial (paleta/ações lembradas, campos estáveis/cards enxutos; isolamento do progresso da foto viva pendente); PER-10 (linhas do mês como itens lazy com key/contentType, textos uma vez, callbacks estáveis; goldens de activities regravados por antialias); ARQ-01 (`StoryStudioController` + `ArtPhotoController` + `StoryExportController` + `StoryStudioSupport`; `ActivityDetailViewModel` 1222→575 linhas, 7 dependências, sem `@Suppress`; extensões/`ActivityDetailViewModelArtPhoto.kt` removidas; mirror síncrono do estado do Studio no `ActivityDetailUiState`); ARQ-06 parcial (`ArtStudioContent` 2494→1499 linhas e composable principal ~696→226 com `ArtStudioSections.kt`; helpers em `StudioExportCommon.kt`; pendências: base completa de export, seções de `StoryStudioSheet`, bag de callbacks, ARQ-07 formatadores). Verificação: core story/insights/data e app focado (activities/activitydetail/tutorial/importer/data/importer UI/profile/calibration) verdes, `:app:detekt`/`:app:assembleDebug`/`spotlessCheck` verdes, Roborazzi de activities/detalhe/comparação/story-studio/photo-story verde; `check_docs` segue pendente só da contagem de `@Test` do WIP paralelo de Hoje.

**Pendências:** Fase 4 (vínculo histórico de corrida importada ao plano, RPE/nota em corrida importada, export da foto viva em WorkManager/FGS, foto/arte na restauração, rota/Story/search) e Fase 5 (polimento: strings externalizadas, spacers 4dp, crop por transformação visual, LazyColumn completo das abas do Studio, isolamento do progresso da foto viva, paginação/LIMIT, invariantes de rota/splits/zonas, emissão progressiva do detalhe, base completa de export, seções do `StoryStudioSheet`, bag de callbacks, ARQ-07 formatadores, flaky/relógio restante); commits só com pedido explícito.


## Sessão 2026-12-27 — Auditoria crítica da tela Hoje: Ondas 1–2 de implementação (8 agentes, sem acessibilidade)

**Objetivo:** auditoria super crítica da primeira tela (“Hoje”) por 5 agentes (arquitetura, performance, funcionalidade/testes, UI/UX, produto/design) e implementação das correções em 2 ondas paralelas com arquivos disjuntos; **nenhum item de acessibilidade** nesta rodada (contraste `accentText`, alvos 48dp, TalkBack/headings ficam para onda própria).

**Onda 1 (5 agentes):** estado inicial sem prescrição demo (`loadingTodayUiState`/`neutralWorkoutPlaceholder`; removidos fallback demo e `buildPreviewPrescription` do caminho de produção); honestidade visual (pill de zona “—” não renderiza em Z5, unidade de intensidade derivada da zona — fim do “Forte Fácil” —, “Iniciar” primeiro no layout empilhado); `QualityGate` taper/recovery/semana-de-prova ligado em `GetTodayPrescription` (derivação espelhando `WeeklyPlanGenerator`/`RacePlan.isInTaperWindow`, sem schema); matcher de sugestões usa alvos prescritos no dia reduzido; hash inclui `recentRunningProblem` e proveniência R-SAFE-04 soma (não substitui) regras de alvo. Verificação: `check` verde (testes/lint/detekt/Kover).

**Onda 2 (3 agentes):** erro+retry no pipeline do dia (`retryTick`+`flatMapLatest`, catch preservando último estado bom, `errorMessage`), `dataIncomplete` visível, horário habitual do perfil na saudação, `acwrReliable` default honesto, `flowOn(Default)`+supressão de reemissões no VM; tela reordenada (hero do treino antes da prontidão completa, linha-resumo de prontidão no hero, clima como linha dentro do hero, check-in pendente só no callout, card de erro com retry, copy unificada do manual, CTL/ATL/TSB com snapshot mesmo zerados); briefing sem `R-SAFE-01` incondicional e confiança do descanso pela função comum. Integração do chefe: 30 goldens regravados (`recordRoborazziDebug`) e verificados (`verifyRoborazziDebug`), teardown do `TodayViewModelPersistTest` com `joinAll` após cancelar (corrida `flowOn(Default)` × `resetMain`), `WORKOUT_CARD_INDEX` 2→1. Verificação: `spotlessApply check` verde (2m54s) + `verifyRoborazziDebug` verde.

**Onda 3 (3a/3b, 4 agentes + integração do chefe):** queries janeladas do Hoje (atividades/métricas/execuções desde 240d — 42d de exibição + 180d de warmup do EMA — com última/primeira atividade por query dedicada; `observeAll` de outras telas intacto); limiares de prontidão no domínio (`ReadinessResult.componentLevels` pelas bandas §7.2, sono mantém exceção NEUTRAL); NO_PLAN executável no manual (execução órfã `noplan-<data>` em `SessionExecutionRepository`, ciente em `observeSince`/`deleteForWeek`, selo “Sugestão sem plano”, “Iniciar” segue desabilitado por desenho); God-ViewModel fase 1 (builders de aplicação movidos de `ui.today` para `app/application` e montagem da semana extraída para `TodayWeekAssembler`, `saveWeek`/upgrade ainda no VM = fronteira da fase 2). Verificação: árvore principal tinha WIP paralelo externo não compilável em `activitydetail` durante a onda; suíte completa verde (`check` 226 tarefas) em worktree isolado HEAD+diff desta auditoria, e `:app:assembleDebug` verde no main após a frente externa corrigir o WIP (restam no main só falhas de detekt/lint/spotless em arquivos daquela frente). Pendências então: God-VM fase 2, decomposição do `TodayUiState`, estado visual do NO_PLAN órfão, sessão guiada e acessibilidade.

**Onda 4 (4a/4b/4c, 7 agentes + integração do chefe):** God-VM fase 2a (`persistAndUpgrade` no assembler com dedup por Mutex; retitle/closeBlocked seguem no VM); quebra dos arquivos gigantes (`NextWorkoutCard`/`PlanWeekCard` extraídos, `TodayScreen.kt` 2.956→1.635 linhas); pipelines deduplicados (checklist via `EXISTS`, `ReplanContextBuilder` janelado em 240d via sobrecarga em `TrainingSignals`); NO_PLAN com estado visual concluído (execução órfã reconhecida no card); plano semanal em camadas (colapsado com hoje/amanhã cheios, demais compactos, uma nota por precedência, “Mais ações”); prévia do briefing no card (primeiro passo + “se estiver difícil”); link “Conversar sobre este treino” ao Coach Livre com draft editável pré-preenchido sem envio. Verificação no main: assemble/testes focados/detekt (app/data)/goldens verdes; `check` completo do main segue bloqueado só por arquivos da frente paralela (`ActivityInsightsCalculator` detekt, `StagedImportProcessorTest`, lint/spotless deles) — suíte completa verde já provada em worktree isolado na Onda 3. Pendências: God-VM fase 3 (retitle/closeBlocked e persistência fora dos transforms), decomposição do `TodayUiState`, sessão guiada; acessibilidade segue fora por pedido do usuário. Nada commitado.

**Onda 5 (4 agentes + integração do chefe):** God-VM fase 3 (retitle/closeBlocked no assembler com dedup; nenhuma escrita de plano resta no VM além de intents do usuário); confiança visível (badge no card + evidências abertas por padrão no sheet); correção do registro manual órfão (`correctManualExecution` + intent `correctNoPlanManual` + diálogo/botão, fiação tela→VM feita na integração); ADR 0100 criado (sessão guiada persistente, status **Proposto**, gates A3/A4/A7; registra que o “ADR 0027” citado em docs não existe como arquivo). Correção de regressão da fase 3 na integração: mensagem de upgrade preservada em `pendingUpgradeMessages` quando o `mapLatest` cancela entre o upgrade e a leitura do plano (teste `upgrades a stale stored week on opening` verde de novo). Verificação: assemble verde no main; testes focados + goldens verdes em worktree isolado (HEAD+diff da auditoria), porque a frente paralela manteve o main com build/test-compile intermitentemente quebrados (`NavigationTest.kt` dela) e locks de Gradle concorrentes; `check_docs` OK. Pendências: God-VM fase 4 (persistência do dia fora dos transforms por coletor de efeitos — hoje só via use cases), decomposição do `TodayUiState`, implementação da sessão guiada (depende de aceitar o ADR 0100); acessibilidade segue fora por pedido do usuário. Nada commitado.

**Onda 6 (3 agentes + integração do chefe):** God-VM fase 4 (montagem do dia — ciclo/readiness/heat/decisão/execução/UI-state — extraída para `TodayDayAssembler` em `application`; VM 1.273→747 linhas só com coleta/retry/intents; `resolveDayState` com `@Suppress` justificado no mesmo padrão do `TodayWeekAssembler`); componente `McErrorState` criado no designsystem (substitui o card ad-hoc da Hoje, tags preservadas); prévia de domingo convertida em linha expansível “Prévia pronta”. Verificação no main: assemble + testes focados (VM/persistência/plano/tela/workout) + detekt (app/data/designsystem) + goldens regravados/verificados verdes. Pendências: fatiar `resolveDayState` se quiser aposentar o `@Suppress`; decomposição do `TodayUiState`; sessão guiada (aguarda aceite do ADR 0100); acessibilidade segue fora por pedido do usuário. Nada commitado.

**Onda 7 (3 agentes + integração do chefe):** `resolveDayState` fatiado em seções (ciclo/decisão/low-impact/execução) sem `@Suppress`; máquina de replan explícito movida da `TodayScreen` para o `ReplanViewModel` (`TodayReplanFlowMachine` compartilhada + fallback para previews/testes diretos; regressão de integração corrigida — a ponte de snackbar passou de `snapshotFlow` sobre `StateFlow.value`, que não reemitia, para coleta direta do `StateFlow`); polimento mecânico (rename `onDemoAction`→`onMissingProfile` em 200 ocorrências, `RecentActivityUi`/`ActivitySuggestionUi`/`RaceConfirmationOfferUi` movidos para `application`, `@Immutable` nos UiStates). Verificação: assemble + testes focados + detekt (app) + goldens verdes em worktree isolado (main com compile de testes quebrado por WIP da frente paralela e locks de Gradle concorrentes); `check_docs` OK. Pendências: decomposição do `TodayUiState`, persistência do dia fora dos transforms por coletor de efeitos (fase 4b — hoje só via use cases), sessão guiada (aguarda aceite do ADR 0100); acessibilidade segue fora por pedido do usuário. Nada commitado.

**Onda 8 (1 agente + integração do chefe):** decomposição do `TodayUiState` (43 campos planos → seções `header`/`readiness`/`workout`/`plan`/`load` + raiz enxuta, `@Immutable` em tudo, migração mecânica de ~330 acessos/copies em main+testes, goldens idênticos exceto a sublinha “Era” nova nas linhas compactas do plano); `todayState` fatiado em `dayLoads`/`raceDerived` (LongMethod aposentado). Verificação no main: assemble + testes focados (VM/persistência/plano/tela/workout/briefing/glossário/microcopy/replan/time-driven) + detekt (app) + goldens regravados/verificados verdes. Pendências: persistência do dia por coletor de efeitos (fase 4b), sessão guiada (aguarda aceite do ADR 0100); acessibilidade segue fora por pedido do usuário. Nada commitado.

**Onda 9 completa (9a/9b, 6 agentes + integração do chefe):** ADR 0100 aceito pelo usuário 0 e implementado em 4 fatias — G1 fundação (`checkGuided`/`guidedNetDurationSec`, `recordGuidedExecution`, ramo GUIDED no `CompleteSession`, auditoria de consumidores: `fromPlans` não lava minutos planejados e GUIDED não alimenta carga subjetiva nesta etapa), G2 store DataStore de sessão única + máquina pura + `GuidedSessionViewModel` (restore pós-morte com tempo morto fora da conta), G3 tela do player + navegação pela Hoje (Iniciar abre o guiado; prévia antiga sem uso em produção) + reset limpando o store, G4 foreground service `specialUse` (decisão A3 documentada no ADR; timer não lê sensores, logo `specialUse` com property em vez de `health`) + cues hápticos desligados por padrão. Correções do chefe na integração: expects aritméticos dos testes do G2, fiação `onCorrectNoPlanManual` tela→VM que faltava, e exclusão de GUIDED da carga subjetiva em `TrainingSignals`. Verificação: assemble verde no main; suítes da guiada (domínio/dados/app) + detekt (app) verdes em worktree isolado (main com WIP externo intermitente em pacotes/schemas e locks de Gradle concorrentes). Pendências: fatiar `resolveDayState` já feito (Onda 7) — restam persistência do dia por coletor de efeitos (fase 4b), decomposição fina do `TodayUiState` já entregue na Onda 8, validação em aparelho da guiada (FGS/cues/bateria), TTS (fatia própria), integração GUIDED→carga por duração real (decisão própria); acessibilidade segue fora por pedido do usuário. Nada commitado.

**Onda de acessibilidade da Hoje (4 agentes + integração do chefe):** contraste (lima-como-texto → `accentText` nos pontos restantes, pares AA com testes), movimento (gauge 320ms + reduced-motion do sistema), foco visível 2dp nos botões/cards do DS, badge de confiança sem coral; TalkBack (headings de seção, sinais/métricas/linhas agrupados com tom em texto, selecionável audível em RPE/corridas/troca/prova, clima com descrição mesclada sem engolir o botão, “Mudar de dia” com dia da semana, liveRegions nos avisos); alvos ≥48dp (avatar, POR QUÊ, checklist, “Agora não”); fonte 200% (títulos do plano em 2 linhas/empilhados); sheets de briefing/ciclo com erro via `McErrorState` (≠ vazio); prévia expandida sem merge total (botão Recolher explícito). Correções da integração: clique semântico no teste do diálogo de correção (botão abaixo da janela padrão), asserts de clima na árvore não-mesclada. Verificação no main: assemble + focados (cores/tela/plano/clima/microcopy/glossário/workout/briefing/checklist) + detekt (app) + goldens regravados/verificados verdes; `check_docs` OK. Nada commitado.

**Integração GUIDED→carga (28/12/2026, decisão do chefe registrada):** execuções `GUIDED` passaram a alimentar o tier subjetivo (sRPE) exatamente como `MANUAL` em `TrainingSignals.buildLoadSnapshot` — duração real do timer com pausas descontadas e RPE colhido no encerramento; tier objetivo e o fallback de minutos planejados (`VolumeReference.fromPlans`) seguem excluindo GUIDED. Adendo na §2 do ADR 0100 supersede o ponto “não vira carga sRPE nesta etapa”; testes novos em `TrainingSignalsTest` (GUIDED com/sem RPE). Verificação no main: assemble + `TrainingSignalsTest`/`CompleteSessionTest`/`VolumeReferenceTest` verdes; `check_docs` OK. Nada commitado.

**Onda 9 (9a + fundação da guiada):** 9a — efeitos do dia separados da montagem de UI no assembler (`resolveEffects`/`assembleUiState`), `ExplanationSheet`/`ReadinessCard`/headers extraídos de `TodayScreen` (938 linhas), ADR 0100 **aceito** pelo usuário 0. Fundação GUIDED (G1): `checkGuided` + `guidedNetDurationSec` no domínio, `recordGuidedExecution` transacional, ramo GUIDED no `CompleteSession`, auditoria de consumidores (`fromPlans` não lava minutos planejados de GUIDED como volume; `TrainingSignals` exclui GUIDED da carga subjetiva nesta etapa conforme ADR §2.5). Verificação: assemble/focados/detekt/goldens verdes no main (9a) e em worktree isolado (G1 — main com WIP externo quebrado em pacotes/schemas). Pendências: player da guiada (store/VM/UI/serviço), fase 4b completa; acessibilidade segue fora por pedido do usuário. Nada commitado.


## Sessão 2026-12-26 — CP-07: guardião determinístico D-03 no caminho pago (buffer P0-1, reparo de 1 tentativa e supressão por frase)

**Objetivo:** executar somente o CP-07 (ADR 0099 §2.3/DP-09/§7; prompt de continuação CP-07): guardião determinístico D-03 puro em `core:domain` com equivalências normalizadas, alta precisão, reparo de 1 tentativa no protocolo fechado do proxy dentro dos tetos/deadline compartilhado e supressão por frase com fecho determinístico; integração no `DeepSeekCoachLivreEngine` com o buffer P0-1 antes de qualquer `Generating`/`TextDelta`/`Done`; logs só estruturais; sem iniciar CP-06b/CP-08/CP-09, sem trocar default LOCAL, sem tocar proxy/contrato/`core:data`/schema/motor/`SPORTS_SCIENCE.md`/`install.sh`/UI/goldens/`app/src/debug`/`testDebug`/dependência; sem chamada de nuvem/paga; sem commit.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `0c0552e708c4dde1d52edead49eee05a1d682958` (`feat(coach): calibra contexto e prova de cache no caminho pago (CP-06a)`), branch `dev`, árvore limpa; prompt `docs/PROMPT_CONTINUACAO_CP-07_2026-12-26.md` rastreado no commit; nenhum segredo/`.env` real/`fixtures/private/`/`docs/private/` lido ou impresso; nenhuma chamada paga.

**Entregue (somente `core:domain` + `app/coach/cloud` + testes/docs; nenhum proxy/contrato/`core:data`/schema/motor/UI/`install.sh`/dependência/debug):**
- **Guardião puro (`core/domain/src/main/kotlin/com/meucoach/core/domain/coach/chat/CoachGroundingGuard.kt`):** módulo Kotlin/JVM puro sem Android/Room/rede/LLM, determinístico, com saída fechada `GroundingGuardVerdict` (`Approved`, `NeedsRepair(report)`, `Suppressed(text, removedSentences, totalSentences, closingAppended)`, `EmptyAfterSuppression`) e flags estruturais (`GroundingGuardFlags`: frases/consultas verificadas/lastreadas), `GroundingViolationEntry`/`GroundingRepairReport` só com métrica/classe/motivo/índice de frase (PACE, TIME, DISTANCE, HEART_RATE, SLEEP, CHECK_IN, RPE, LOAD, PERCENT, MEASURE, DATE; `UNSUPPORTED_PERSONAL_NUMBER`/`UNSUPPORTED_ROUNDING`), `toString` de todos os resultados sem texto/valores crus; `SUPPRESSION_CLOSING` nomeada e determinística (“Omiti um trecho que não consegui confirmar nos dados desta conversa. Se quiser, peça o detalhe de novo.”); `repairInstruction(report)` curta/determinística só com contagem e classes ordenadas, sem valores/fatos/pergunta/candidato; sem reintroduzir o validador semântico legado (não barra tópico/palavra/tamanho, não rejeita a resposta inteira por uma frase).
- **Normalização e regras de grounding:** pace relógio↔s/km↔min/km (`5:00/km`↔`300 s/km`, `8:20/km`↔`500 s/km`), sono h/min↔min (`6h47`↔`407 min`, `7h`↔`420 min`, `45 min`), distância km↔m (`5 km`↔`5000 m`), tempo `h:mm:ss`/`h:mm`/min↔s (`1:20`↔`4800s`, `0:30:00`↔`30 min`), FC/bpm (com sufixos média/máx/repouso), check-in frações↔percentual (`4/5`=80%, `12/20`=60%, `0/10`, RPE 6/10), vírgula/ponto e ambiguidade de milhar (`5.000` candidatos 5 ou 5000), arredondamento aceito só com marcador explícito (`cerca de`/`aproximadamente`/`~`, janela 5% e absoluta 0,05 em razões), faixa explícita aceita só quando envolve valor lastreado (`entre 6h40 e 6h55`), datas ISO/dd-mm-aaaa/dd-mm/mês por extenso contra fatos/pergunta/`contextDates` (hoje/ontem/segunda do snapshot; sem nome), `null`≠0 (ausência/`—`/não registrado não adiciona zero), fatos `failed` excluídos via `usableFacts` e `truncated` só financia o trecho disponível, resumo `CHAT_SUMMARY` nunca vira fato (construtor `CloudFact` rejeita e o resumo não integra a fonte), números da pergunta atual e resultados de `calculate` permitidos, conhecimento geral/exemplos didáticos/conselhos/contas gerais neutralizam pistas pessoais (advice/didactic), contexto pessoal por posse/2ª pessoa/últimas corridas/treino de hoje/check-in/datas/verbos de dados/imperativos; números pessoais em contexto de métrica sem lastro viram relatório estrutural; `null`/desconhecido nunca aprovado por engano.
- **Meta de falsos positivos pré-registrada:** `CoachGroundingGuard.CLEAN_FALSE_POSITIVE_TARGET = 0.05` — **≤5% das respostas limpas podem sofrer qualquer supressão**; corpus sintético limpo de 14 frases no `CoachGroundingGuardTest` tem 0/14 supressões (todos `Approved`); o eval real mede essa taxa no **CP-08** (não afrouxar depois de medir; se alta, refinar padrões/testes, nunca desligar o guardião em silêncio).
- **Contrato de fatos (`core/domain/src/main/kotlin/com/meucoach/core/domain/coach/chat/CloudFacts.kt`):** `CloudGroundingFacts` ganha `contextDates: Set<String> = emptySet()` opcional validado como ISO `yyyy-MM-dd` (compatível com o contrato CP-02; default vazio preservado), usado pelo engine para passar hoje/ontem/segunda-feira do snapshot dinâmico sem nome; `CloudFact`/`usableFacts`/`factsTruncated` mantidos.
- **Integração no engine pago (`app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekCoachLivreEngine.kt`, `CoachLivreGroundingTurn.kt`):** o turno final bufferizado (P0-1) passa pelo guardião **antes** de qualquer `Generating`/`TextDelta`/`Done`; texto de rodada de tool continua nunca emitido; `State`/`GuardedFinal` tipados; `emitGuardedText` aplica o `CoachLivreFinalTurnGate` antes de emitir `Generating` → deltas determinísticos (12 chars, fronteira de palavra, surrogate-safe) → um único `Done` com proveniência real (`proxy` + `model` do turno que respondeu, inclusive do reparo) e `trace`/`factsTruncated` preservados do run. **Reparo:** no máximo **1 tentativa**, mesmo protocolo fechado (`messages` apenas; sem rota/campo novo: reparo = base+passback do run + `Assistant(conteúdo bufferizado)` + `User(repairInstruction(report))`), respeitando contexto (`CloudContextPlanner.fitsInBudget`), deadline total compartilhado (`remainingMillis`, timeout/timeout de inatividade do cliente) e teto de 4 rodadas (`registerRound` conta o reparo; 8 chamadas continuam sem execução de tool no reparo); decisão documentada: reparo **não executa tools** (qualquer `tool_calls` na resposta do reparo = falha tipada `INFERENCE`, sem reparo recursivo), `trace`/`facts`/`factsTruncated` ficam intactos e o `usage` do reparo é acumulado pelo `sendRound` (logs `round=`/tokens/cache somados); sem rodada/budget/deadline restantes o reparo é **pulado** (log estrutural `repair=skipped reason=round_limit|budget|deadline`) e segue a supressão determinística do texto; falha/timeout/erro/parse/`finish_reason` anormal/texto vazio do reparo vira `Error` tipado sem `TextDelta`/`Done`/parcial; cancelamento vira `Cancelled` sem texto/`Done`. **Supressão/fecho:** persistindo a divergência após reparo, `CoachGroundingGuard.suppress` remove apenas as frases divergentes, mantém o restante de conteúdo útil e anexa `SUPPRESSION_CLOSING`; texto todo suprimido → `EmptyAfterSuppression` → `Error(INFERENCE)` sem `Generating`/`TextDelta`/`Done`/vazio silencioso; um único `Done` por resposta. **Logs:** só estruturais com contagens/tipos (`guard=approved|needs_repair|repaired|needs_repair_after_repair|suppressed|empty_after_suppression`, `repair=attempt|skipped|failed`, `removed=`, `total=`, `closing=`, `classes=`, tokens/cache/latência/rodadas/requests já existentes), nunca pergunta/resposta/texto/números crus/fatos/argumentos/resultados/`reasoning_content`/token.
- **Testes (+32 `@Test` canônicos: 4.843→4.875; `core:domain` 1.745→1.767, `app` 2.490→2.500; `core:data` 387, `core:model` 75, `core:coach-contract` 30, proxy 116 inalterados):**
  - **Domínio (`CoachGroundingGuardTest` 21 novos + `CloudFactsTest` +1):** aprovação limpa/didática/conselho; fatos lastrando com equivalências pace/sono/distância/tempo/FC/decimais; check-in frações/percentual/RPE; números da pergunta; `calculate`; números inventados por classe; falha/truncado/`null`≠0; resumo nunca fonte; arredondamento explícito vs não suportado; faixas; datas por fatos/pergunta/âncoras; supressão por frase com fecho determinístico; todos suprimidos → `EmptyAfterSuppression`; texto longo/múltiplas frases; corpus sintético limpo 14/14 sem supressão contra a meta pré-registrada; `toString`/instrução sem valores/texto; `contextDates` opcional/validado.
  - **Engine (`DeepSeekCoachLivreEngineTest` +10):** guardião aprova resposta pessoal lastreada sem rodada extra; divergência → 1 reparo no protocolo fechado com texto corrigido somente, `usage` acumulado/estrutural (prompt 20/completion 10/cache 4/16/total 30), proveniência do reparo, `Generating`/deltas/`Done` únicos; reparo persistente → supressão por frase + fecho preservando `trace`/`factsTruncated`/proveniência; supressão vazia → erro tipado sem parcial; teto de rodadas pula reparo (sem request extra); budget apertado pula reparo sem rede; falhas do reparo (finish anormal, texto vazio, tool_calls, timeout, HTTP 500, `RATE_LIMITED`) e cancelamento no reparo sem parcial/`Done`; deadline compartilhado restante (60s→40s) chega ao reparo; fato `failed` nunca lastreia e é reparado; integração com `DeepSeekLivreClient` real + servidor HTTP falso loopback provando corpo só `messages` e reparo fechado; regressões existentes verdes sem retoque de assert.
  - **Clientes/wiring/controller/ViewModel/providers:** sem mudança de produção; regressões focadas verdes (`DeepSeekLivreClientTest`, `DeepSeekLivreWiringTest`, `RoutingCoachLivreEngineTest`, `CoachLivreRoutingWiringTest`, `CoachLivreProvidersTest`, `CoachLivreChatViewModelTest`, `CoachLivreScreenTest`, `CoachProvenanceBadgeTest`); `DEEPSEEK_API_KEY` continua ausente do app/BuildConfig/repo; default LOCAL e DP-16 preservados; nenhum mock novo de nuvem no controller/ViewModel.
- **Invariância preservada:** default do Coach Livre continua **LOCAL**; nenhuma chamada de nuvem/paga em teste/CI (fakes e servidor HTTP falso local); sem alterar `infra/coach-proxy`, `core:coach-contract`, `core:data`, schema Room v34, motor/prescrição, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug`, UI/goldens (208 PNGs bytes-idênticos) ou dependências; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados até CP-09; `DEEPSEEK_API_KEY` nunca no app/APK/repo/log/prompt; nenhum dado real/segredo.

**Verificação (comandos/resultados reais):**
- TDD vermelho: `./gradlew :core:domain:test --tests 'com.meucoach.core.domain.coach.chat.CoachGroundingGuardTest' --no-parallel` → **FALHOU em 2s** (referências ausentes do novo guardião antes da implementação); `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.coach.cloud.DeepSeekCoachLivreEngineTest' --no-parallel` → **9 de 44 testes falharam em 23s** (guardian/reparo/supressão ainda não integrados) antes de implementar; após implementação focado `:app:testDebugUnitTest` das classes de cloud/roteamento/providers/engine/ViewModel/tela/badge com `--rerun-tasks` → **BUILD SUCCESSFUL em 1m53s** (78 tarefas executadas).
- Domínio: `./gradlew :core:domain:test --no-parallel` → **BUILD SUCCESSFUL em 20s**; `./gradlew :core:domain:check --no-parallel` → **BUILD SUCCESSFUL em 9s** (Kover ≥85% com `verifyParserBranchCoverage` FIT 93,01% 572/615, detekt verde).
- `./gradlew :core:domain:detekt :app:detekt --no-parallel` → verde (guard splitting/key-source/scanner/text-support; engine extraído para `CoachLivreGroundingTurn`; `addNumericKey`/`rangeApprovedIndices`/`splitSentences` refatorados para limites de complexidade/profundidade); `./gradlew spotlessApply --no-parallel` → 5s; `./gradlew spotlessCheck --no-parallel` → **BUILD SUCCESSFUL em 6s**; `./gradlew :app:assembleDebug --no-parallel` → **BUILD SUCCESSFUL em 25s**.
- `./gradlew check --no-parallel` → primeira rodada **3m02s** falhou só no flake pré-existente `CoachLivreChatViewModelTest > explicar a semana e revisao anexam plano e semana fechada deterministicos` (`TimeoutCancellationException` 5s; provado isolado com filtro do método em **9s**, sem afrouxar assert); segunda rodada → **BUILD SUCCESSFUL em 1m37s** (226 tarefas, 20 executadas; lint/Kover/FIT verdes).
- Goldens: `git status --short` sem PNG alterado (208 goldens em `app/src/test`); `./gradlew :app:verifyRoborazziDebug --tests '*ScreenshotTest' --no-parallel` → **BUILD SUCCESSFUL em 1m24s** (bytes-idênticos).
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.875 `@Test`**, links resolvidos, 24 evidências DOI); `git diff --check` limpo.
- Nenhuma chamada de nuvem/DeepSeek paga nesta fatia; nenhum dado real/segredo em log/repo; `DEEPSEEK_API_KEY` ausente; sem commit.

**Pendências / próximo passo exato:** (1) **próximo passo exato: CP-08** — eval final + deploy/smoke do proxy no Dokploy + aceite explícito do usuário 0 (sem flip antes de CP-08 verde + aceite); **não iniciado**; (2) CP-06b (`CHAT_SUMMARY` gerado) segue condicional somente após CP-08; (3) meta de falsos positivos/supressões e classes não cobertas pelo guardião numérico (janela/referente/ferramenta errada) medidas no eval real do CP-08; (4) `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados até CP-09; (5) `DEEPSEEK_API_KEY` segue ausente do app/build/repo; (6) nada commitado — commit só com pedido explícito do usuário 0; (7) prompt de continuação criado em `docs/PROMPT_CONTINUACAO_CP-08_2026-12-26.md` (CP-08).

## Sessão 2026-12-26 — CP-06a: contexto/cache no caminho pago (calibração declarada, prefixo estável, orientação `get_chat_history` e prova de cache por `usage`)

**Objetivo:** executar somente o CP-06a (ADR 0099 §2.3/DP-08/§7; prompt de continuação CP-06a): calibrar/documentar o estimador de `CloudContextPlanner` com os dados reais do CP-01 sem inventar precisão, integrar o contexto calibrado ao engine pago em todas as rodadas (plano base + passback verbatim), manter snapshot sem nome só no fim/prefixo estável, orientar `get_chat_history` quando houver corte, resumo contexto-nunca-fato, pergunta atual nunca cortada/overflow honesto e prova de cache por `prompt_cache_hit_tokens`/`miss`/usage medido com logs só estruturais; sem iniciar CP-06b/CP-07/CP-08/CP-09, sem trocar default LOCAL, sem tocar proxy/contrato/`core:data`/schema/motor/`SPORTS_SCIENCE.md`/`install.sh`/UI/goldens/`app/src/debug`/`testDebug`/dependência; sem chamada de nuvem/paga; sem commit.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `d62d95ab9d3a30a6fd0653a0ed3b429bd2c4768f` (`feat(coach): adiciona motor do Coach com consentimento DP-16 e badge nuvem (CP-05b)`), branch `dev`, árvore limpa; prompt `docs/PROMPT_CONTINUACAO_CP-06A_2026-12-26.md` rastreado no commit; nenhum segredo/`.env` real/`fixtures/private/`/`docs/private/` lido ou impresso; nenhuma chamada paga.

**Entregue (somente `core:domain` + `app/coach/cloud` + testes/docs; nenhum proxy/contrato/`core:data`/schema/motor/UI/`SPORTS_SCIENCE`/`install.sh`/dependência/debug):**
- **Calibração declarada (`core/domain/src/main/kotlin/com/meucoach/core/domain/coach/chat/CloudContextPlanner.kt`):** `CloudContextBudget` mantém defaults 32.000 tokens/3,5 chars/token/1.200 reserva/500 margem/8 por mensagem, validação (contexto>0, taxa finita>0, reservas≥0; 0 é reserva válida) e KDoc registra explicitamente a taxa declarada usada (3,5, conservadora e alinhada ao proxy) vs evidência observada do smoke CP-01 (A prompt 21.965/completion 1.410, cache hit 14.336/miss 7.629 = 65,27%; B prompt 27.453/completion 1.492, cache hit 22.016/miss 5.437 = 80,20%; schema das 15 tools 7.280 chars hoje / 7.286 no spike ≈2.082 tokens/rodada a 3,5) e conclui “calibração exata NÃO VERIFICÁVEL sem `usage`/chars por request medidos no CP-08”, sem inventar precisão nem criar flag/env nova; o estimador segue puro em `core:domain`.
- **Planejador (`CloudContextPlanner`):** renderização reprodutível por bytes (system fixo + histórico cronológico por role/body + snapshot sem nome + pergunta só na última mensagem; sem data/ID/ordem aleatória; snapshot não contamina turnos antigos), corte oldest-first contíguo, pergunta atual nunca cortada, `fits=false` em overflow; resumo `CHAT_SUMMARY` continua como `System("Resumo (contexto, nunca fato): …")` (contexto, nunca fato; sem schema/gerador CP-06b); quando `historyDropped>0` a mensagem final carrega orientação determinística com `historyIncluded`/`historyDropped` e `get_chat_history` em vez de fingir memória (sem número pessoal inventado); novos auxiliares puros `estimateRequestPromptTokens(messages, budget, toolsJson)` e `fitsInBudget(...)` estimam a requisição completa (tools + todas as mensagens + overhead por mensagem, inclusive passback assistant/tool) e coincidem com `estimatedPromptTokens`/`fits` do plano base.
- **Engine pago (`app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekCoachLivreEngine.kt`):** cada rodada reconstrói as mensagens como plano base (`plan.messages`) + `passback` verbatim (assistant com `content`/`tool_calls` e tool responses em ordem), sem persistir prompt/argumentos/resultados; `fitsInBudget` é verificado em todas as rodadas (overflow inicial ou de passback → `Error(CONTEXT_OVERFLOW)` sem rede; sem fallback condenado), `factsTruncated`/corte de fatos permanecem como antes; log estrutural do plano (`historyIncluded`/`historyDropped`/`promptTokens`/`totalTokens`/`fits`) e de cada rodada/final com `promptTokens`/`completionTokens`/`cacheHitTokens`/`cacheMissTokens`/`totalTokens`/latência derivados do `usage` real do `done` (evidência de cache por `prompt_cache_hit_tokens`/`miss` medidos, nunca por comparação de string; cache best-effort, sem prometer 100%/TTL), nunca pergunta/resposta/prompt/argumentos/resultados/token/reasoning.
- **Testes (+16 `@Test` canônicos: 4.827→4.843; `core:domain` 1.736→1.745; `app` 2.483→2.490; `core:data` 387, `core:model` 75, `core:coach-contract` 30, proxy 116 inalterados):** `CloudContextPlannerTest` +8 (calibração declarada/validação; conversa longa corta mais antigo primeiro e orienta `get_chat_history` com contagens; conversa curta sem orientação/resumo ausente; prefixo estável byte-a-byte e snapshot só na cauda sem contaminar turnos antigos; turnos consecutivos preservam prefixo comum e só nova cauda muda; resumo contexto-nunca-fato e campos opcionais ausentes/null≠0; estimativa de rodada inclui tools/passback e detecta overflow apertado vs amplo; planejador só renderiza contexto sem regra de treino); `CloudFactsTest` +1 (resumo nunca aceito como fato de grounding); `DeepSeekCoachLivreEngineTest` +5 (prefixo do plano preservado entre rodadas + passback verbatim; conversa longa com budget configurável orienta `get_chat_history` mantendo pergunta/recentes; resumo não vira fato no gate; overflow de passback falha tipado sem nova rede; usage/cache hit/miss do `done` logados estruturalmente sem payload); `DeepSeekLivreClientTest` +1 (usage/cache do `done` propagados e campos de cache ausentes/negativos/fraccionários = `PROTOCOL` sem evento/log/segredo); `DeepSeekLivreWiringTest` +1 (default LOCAL e consentimento DP-16 não ativado nunca constroem/chamam nuvem; controller/ViewModel seguem sem DeepSeek/HTTP/`CoachApi` e `DEEPSEEK_API_KEY` ausente do BuildConfig). Goldens 208 inalterados (bytes-idênticos); regressões existentes de cancelamento/timeout/erro sem parcial, `Done` único/proveniência, fatos truncados e ViewModel/Providers verdes sem retoque de assert.
- **Invariância preservada:** default do Coach Livre continua **LOCAL**; nenhuma chamada de nuvem em teste/CI; `DEEPSEEK_API_KEY` ausente de app/APK/BuildConfig/repo/log/prompt; sem schema Room novo, dependência nova, proxy, `core:coach-contract`, `core:data`, motor/prescrição, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug`/UI/goldens; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados até CP-09; nenhum dado real/segredo.

**Verificação (comandos/resultados reais):**
- TDD: testes de domínio escritos antes da implementação; `./gradlew :core:domain:test --tests '*CloudContextPlannerTest*' --tests '*CloudFactsTest*' --no-parallel` → **FALHOU em 2s** (APIs `estimateRequestPromptTokens`/`fitsInBudget` ausentes); após implementação `./gradlew :core:domain:test --no-parallel` → **BUILD SUCCESSFUL em 7s**.
- Focado final: `./gradlew :core:domain:test --tests 'com.meucoach.core.domain.coach.chat.*' :app:testDebugUnitTest --tests 'com.meucoach.app.coach.cloud.*' --tests 'com.meucoach.app.coach.CoachLivreRoutingWiringTest' --tests 'com.meucoach.app.coach.litert.CoachLivreProvidersTest' --no-parallel` → **BUILD SUCCESSFUL em 11s**; rodada ampliada com `CoachLivreChatViewModelTest --rerun-tasks` (**1m20s**, 82 tarefas) falhou só no flake alheio `explicar a semana e revisao anexam plano e semana fechada deterministicos` (`TimeoutCancellationException`), provado isolado verde em **1m04s** (sem afrouxar assert); os 96 testes restantes verdes.
- `./gradlew spotlessApply --no-parallel` → **BUILD SUCCESSFUL em 6s**; `./gradlew :app:detekt :core:domain:detekt --no-parallel` → **BUILD SUCCESSFUL em 2s** (achado `ReturnCount` em `runLoop` corrigido com `break` antes da rodada final); `./gradlew spotlessCheck --no-parallel` → **BUILD SUCCESSFUL em 5s**; `./gradlew :app:assembleDebug --no-parallel` → **BUILD SUCCESSFUL em 11s**.
- `./gradlew check --no-parallel` → **BUILD SUCCESSFUL em 3m21s** (226 tarefas; 43 executadas; suíte completa, detekt, lint, Kover e FIT verdes).
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.843 `@Test`**, links resolvidos, 24 evidências DOI); `git diff --check` limpo.
- Nenhuma chamada de nuvem/DeepSeek nesta fatia; nenhum dado real/segredo em log/repo; goldens 208 inalterados; sem commit.

**Pendências / próximo passo exato:** (1) **próximo passo exato: CP-07** — guardião determinístico D-03 puro com buffer do turno final já existente, normalização de equivalências, reparo de 1 tentativa com tetos nomeados e supressão por frase com fecho determinístico, log só de contagens — **não iniciado**; (2) CP-06b (`CHAT_SUMMARY` gerado) segue condicional somente pós-CP-08; (3) calibração exata de chars/token continua **NÃO VERIFICÁVEL** até o CP-08 medir `usage` + chars por request; protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2 runs + rubrica cega n=40) e prova completa de cache seguem para CP-08 (smoke parcial mediu 65,27% A / 80,20% B, n=4, 1 run); (4) deploy Dokploy + smoke da rota continuam pendentes (pré-condição operável do CP-08); (5) `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados até CP-09; (6) `DEEPSEEK_API_KEY` segue ausente do app/build/repo; (7) nada commitado — commit só com pedido explícito do usuário 0.

## Sessão 2026-12-26 — CP-05b: UI “Motor do Coach”, consentimento/ativação DP-16 versionado e badge nuvem

**Objetivo:** executar somente o CP-05b (ADR 0099 §2.3/§2.5/§4/§7; prompt de continuação CP-05b): UI “Motor do Coach” em Dados e serviços, consentimento/ativação DP-16 versionado sem Room/schema novo, texto honesto de envio de dados, fallback/erro tipado/sem proxy, badge externo independente do catálogo local, copy neutra do Coach, 48 dp/200%/TalkBack/dark/light, goldens só com revisão visual registrada; sem iniciar CP-06a/CP-07/CP-08/CP-09, sem trocar default para AUTO/nuvem, sem tocar proxy/contrato compartilhado/domínio/`core:data`/schema/motor determinístico/`SPORTS_SCIENCE.md`/`install.sh`/`app/src/debug`/`testDebug`/dependência; sem chamada de nuvem/paga; sem commit.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `ad23fdf2b004ca3e2312fbcef1dbf659aeaccf5d` (`feat(coach): adiciona roteamento AUTO/LOCAL com default LOCAL (CP-05a)`), branch `dev`, árvore limpa; prompt `docs/PROMPT_CONTINUACAO_CP-05B_2026-12-26.md` rastreado no commit; nenhum segredo/`.env` real/`fixtures/private/`/`docs/private/` lido ou impresso.

**Entregue (somente `app` + docs; nenhum proxy/contrato/domínio/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência/debug):**
- **Consentimento/ativação DP-16 (`app/src/main/kotlin/com/meucoach/app/coach/CoachLivreCloudConsentStore.kt`, `CoachLivreCloudConfig.kt`):** `CoachLivreCloudConsent` (`CURRENT_VERSION = 1`, título, 5 parágrafos declarando envio de pergunta/conversa/respostas/contexto sem nome/resultados das 15 ferramentas read-only, DeepSeek via proxy, retenção desconhecida DP-18, modo local sem envio, conversa local até apagar, recusa mantém LOCAL/cards determinísticos, revogação volta a LOCAL/bloqueia, aviso separado do v4/licença local) + `VERSION_LINE`; `CoachLivreCloudConsentStore` (`activated: StateFlow`, `isActivated()`, `accept()`, `revoke()`) e `SharedPreferencesCoachLivreCloudConsentStore` (`meucoach_coach_livre_cloud_consent`, `consentVersion`/`acceptedConsentVersion`/`activated`, v1; default desligado; ausência/versão divergente/texto divergente/tipo corrompido → desligado; `toString` sem dados; sem Room/log/payload) + `CoachLivreCloudConsentActivation`. `CoachModule` fornece o store, a ativação real (substitui `Disabled`) e `CoachLivreCloudConfig` (booleano proxy URL+TOKEN configurados, sem valores).
- **UI “Motor do Coach” (`app/src/main/kotlin/com/meucoach/app/ui/data/coach/CoachOfflineViewModel.kt`, `CoachOfflineScreen.kt`):** `CoachOfflineViewModel` injeta `CoachLivreRoutingStore`, `CoachLivreCloudConsentStore`, `CoachLivreCloudConfig`; estado reativo `preference`/`cloudActivated`/`cloudConfigured`/`showCloudConsent`; ações `selectRouting`/`acceptCloudConsent`/`declineCloudConsent`/`revokeCloudConsent` (LOCAL persiste direto; AUTO sem aceite só abre o diálogo e não grava preferência nem ativação; aceitar grava consentimento na versão atual e só então AUTO; recusar mantém; revogar limpa consentimento, volta a LOCAL e bloqueia). Tela `Coach` com `Motor do Coach` (cards `Automático (DeepSeek quando disponível)` × `Preferir no aparelho` default LOCAL via `selectable`/`Role.RadioButton`, 48 dp; copy de envio/retenção desconhecida, fallback/erro tipado/determinísticos, nuvem não configurada, pendência de aviso e revogação; diálogo DP-16 rolável com texto completo e versão, ações 48 dp); `CoachOfflineContent` recebe callbacks/estado com defaults preservando construções existentes; modelo local continua gerenciável abaixo. `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados como flag (só switch legado do build false fica desligado); copy do ramo `false` ajustada minimamente porque afirmava “o Coach usa a nuvem”, o que conflita com o novo “Motor do Coach”/default LOCAL (justificativa registrada; sem mudar o significado da flag).
- **Badge/proveniência e copy do Coach:** `CoachExternalModelLabels` (`deepseek-flash`→“DeepSeek”, `deepseek-v4-pro`→“DeepSeek V4 Pro”, desconhecido/nulo → fallback “Na nuvem”) em `ui/coach`; `CoachProvenanceBadge` local continua via `CoachModelCatalog`, nuvem não depende mais do catálogo local; `CoachScreen` status “Conversa livre”, `CoachLivreLabels.PREPARING = "Preparando o Coach…"`, `EMPTY_HINT` neutro (“A conversa fica guardada neste aparelho até você apagar…”), `errorCopy(MODEL_UNAVAILABLE)` menciona aparelho ou modo nuvem, ajuda “Como funciona o Coach” explica os dois modos e retenção desconhecida sem afirmar local-only; `DataManagementScreen`/`ProfileScreen` atualizam entrada para “Motor do Coach e Coach offline”/“Dados, clima e Coach” sem prometer só aparelho (mantido “sem uma ação sua” em Privacidade).
- **Testes (+34 `@Test` canônicos: 4.793→4.827; `app` 2.449→2.483; `core:domain` 1.736, `core:data` 387, `core:model` 75, `core:coach-contract` 30, proxy 116 inalterados):** `CoachLivreCloudConsentStoreTest` (6: default desligado sem escrita, round-trip/reabertura/StateFlow, revogação bloqueia/reabre off, divergências/corrompido/null, só chaves nomeadas sem arquivos/DB/toString, texto completo/versão); `CoachOfflineViewModelTest` +8 (default LOCAL/desligado, AUTO sem consentimento só abre diálogo sem persistir, aceitar grava versão atual + AUTO, recusar mantém, consentimento existente permite AUTO sem diálogo, revogar volta LOCAL/desliga/bloqueia, LOCAL com consentimento preservado, sem proxy explica e não pede consentimento); `CoachOfflineScreenTest` +11 (default LOCAL/opções/role/semantics, selecionar AUTO chama callback sem fingir ativação, AUTO persistido sem aceite pede aviso 48 dp, diálogo texto completo/versão/ações, modo nuvem ativo disclosure/retenção/revogar, LOCAL com nuvem ativada ainda diz nada sai/permite revogar, sem proxy desabilita AUTO/explica, sem modelo local explica erro tipado/determinísticos, offline desligado explica fallback, opções/revogar 200%, ações do diálogo 48 dp em 200%; expectativas antigas do build false/unsupported atualizadas com justificativa); `CoachProvenanceBadgeTest` +4 (proxy `deepseek-flash` → “Na nuvem · DeepSeek” sem catálogo local, `deepseek-v4-pro`, externo desconhecido → “Na nuvem”, local desconhecido → “No aparelho”); `CoachLivreScreenTest` +1 (cabeçalho/preparando/hint neutros + ajuda dois modos), `CoachLivreRoutingWiringTest` 1→2 (default LOCAL/ativação desligada; wiring real da ativação com `accept`→AUTO nuvem e `revoke`→LOCAL sem construir/chamar nuvem de novo), `CoachLivreProvidersTest` +1 (ativação real segue store) e `DeepSeekLivreWiringTest` +1 (`CoachOfflineViewModel` sem DeepSeek/HTTP/CoachApi; ViewModel/controller seguem sem stores de nuvem); `CoachOfflineScreenshotTest` +1 (novo golden 200%).
- **Goldens (207→208):** revisão visual registrada (dark/light/200%): regravados `coach-offline-dark.png` e `coach-offline-installed-light.png` (nova seção Motor do Coach, título/descrição/status/cópia), `coach-livre-empty-dark.png`, `coach-livre-conversation-light.png`, `coach-livre-conversation-200-dark.png` (status “Conversa livre”/hint neutro), `data-management-dark.png`, `data-management-light.png` (entrada/intro/footer), `profile-health-dark.png`, `profile-health-light.png` (card “Dados, clima e Coach” visível no topo do scroll de saúde); novo `coach-offline-cloud-200-dark.png` (AUTO ativo/revogação/200%); demais 198 PNGs bytes-idênticos.
- **Sem tocar:** `infra/coach-proxy`, `core:coach-contract`, `core:domain`, `core:model`, `core:data`, `core:designsystem`, schema Room v34, motor determinístico/prescrição, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug`, dependências; default continua LOCAL; `DEEPSEEK_API_KEY` ausente de BuildConfig/APK/repo/log/prompt; nenhuma chamada de nuvem/paga.

**Verificação (comandos/resultados reais):**
- TDD: testes escritos antes da implementação; primeira compilação de testes `./gradlew :app:compileDebugUnitTestKotlin --no-parallel` → **FALHOU em 24s** (import ausente de `CoachModule` no teste de wiring; corrigido); rodada focada `./gradlew :app:testDebugUnitTest --tests ... --no-parallel` → **BUILD SUCCESSFUL em 23s** (80 testes das classes novas/afetadas), repetida verde após ajustes finais em **23s**.
- `./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest" --no-parallel` → **BUILD SUCCESSFUL em 1m28s** (208 goldens; 9 regravados + 1 novo após revisão visual).
- `./gradlew spotlessApply --no-parallel` → **BUILD SUCCESSFUL em 5s**; `./gradlew :app:detekt --no-parallel` → **BUILD SUCCESSFUL em 2s** (1 achado MaxLineLength corrigido); `./gradlew spotlessCheck --no-parallel` → **6s**; `./gradlew :app:assembleDebug --no-parallel` → **21s**.
- `./gradlew check --no-parallel` → primeira rodada **2m55s** falhou só em `PrivacyPromiseTest > data card sends nothing without an explicit action` (expectativa de “sem uma ação sua” preservada no ProfileScreen; corrigido o texto sem afrouxar assert); segunda rodada **2m14s** falhou só em flake alheio `MetricsImportViewModelTest` (2 testes, `Dispatchers.Main` sob carga; `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.ui.metrics.MetricsImportViewModelTest' --no-parallel` **BUILD SUCCESSFUL em 11s**); ainda `./gradlew check --no-parallel` → **BUILD SUCCESSFUL em 2m17s** (226 tarefas; lint/Kover/FIT 93,01% 572/615 verdes) e rodada final após asserts de acessibilidade da UI → **BUILD SUCCESSFUL em 1m53s** (226 tarefas, 13 executadas; lint/Kover/FIT verdes).
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.827 `@Test`**, links resolvidos, 24 evidências DOI); `git diff --check` limpo.
- Nenhuma chamada de nuvem/DeepSeek nesta fatia; nenhum dado real/segredo em log/repo; sem commit.

**Pendências / próximo passo exato:** (1) **próximo passo exato: CP-06a** — contexto/cache no caminho pago (calibrar `CloudContextPlanner` contra `usage` real do spike, prefixo estável com snapshot só no fim, prova de cache por `prompt_cache_hit_tokens` medido, sem schema novo) — **não iniciado**; (2) deploy Dokploy + smoke da rota `/api/v1/coach/livre/chat` continuam pendentes e são pré-condição operável do CP-08; (3) protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2 runs + rubrica cega n=40) segue pendente para o CP-08; gates §9.2 completos **NÃO AVALIADOS**; (4) `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` permanecem intocados até CP-09 (limpeza só com inventário/fatia próprios); (5) `DEEPSEEK_API_KEY` segue ausente do app/build/repo; (6) nada commitado — commit só com pedido explícito do usuário 0; (7) prompt de continuação criado em `docs/PROMPT_CONTINUACAO_CP-06A_2026-12-26.md` (CP-06a).

## Sessão 2026-12-26 — CP-05a: roteamento AUTO/LOCAL sem UI (store versionado, sonda local, roteador com fallback pré-delta, disposição da flag)

**Objetivo:** executar somente o CP-05a (ADR 0099 §2.3/§2.6/§4/§7): roteamento AUTO/LOCAL com default LOCAL até o flip nomeado pós-CP-08 + aceite (P0-2), store de preferência nomeado sem schema Room novo, sonda de disponibilidade local sem inferência condenada, fallback nuvem→local só antes do primeiro `TextDelta` visível (P0-1), divisão explícita do deadline compartilhado, proveniência real persistida uma vez e disposição de `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled`; sem CP-05b/UI, sem mudar default para AUTO, sem tocar proxy/contrato compartilhado/domínio/schema/motor determinístico/`SPORTS_SCIENCE.md`/`install.sh`/`app/src/debug`/`testDebug`/dependência/goldens; sem chamada de nuvem/paga; sem commit.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `1b28dcb92294e14698e10d5d241d248a760ebe51` (`feat(coach): adiciona streaming NDJSON e buffer do turno final (CP-04b)`), branch `dev`, árvore limpa; prompt da sessão preservado; nenhum segredo/`.env` real/`fixtures/private/`/`docs/private/` lido ou impresso; nenhuma chamada paga.

**Entregue (somente `app`: store/sonda/roteador + wiring + testes + docs; nenhum proxy/contrato/domínio/schema/UI/`install.sh`/dependência/goldens):**
- **Store de preferência nomeado (`app/src/main/kotlin/com/meucoach/app/coach/CoachLivreRoutingStore.kt`):** `CoachLivreRoutingPreference` (`LOCAL`/`AUTO`, wire `local`/`auto`), `CoachLivreRoutingStore` (`preference: StateFlow`, `current()`, `set()`) e `SharedPreferencesCoachLivreRoutingStore` com prefs nomeadas `meucoach_coach_livre_routing`, chave `routingPreferenceVersion` (`CURRENT_VERSION=1`) + `routingPreference`; default LOCAL; ausência, valor sem versão, versão divergente, valor desconhecido ou tipo corrompido → LOCAL (fallback seguro, nunca AUTO); sem Room/schema novo, sem dado sensível e `toString`/log sem valor; preferência de runtime separada de `COACH_LOCAL_ROUTING` de build.
- **Sonda de disponibilidade local (`app/src/main/kotlin/com/meucoach/app/coach/CoachLivreLocalAvailabilityProbe.kt`):** estados tipados `CoachLivreLocalAvailability` (`AVAILABLE`, `MODEL_ABSENT`, `DISABLED`, `UNKNOWN`, só `AVAILABLE` libera fallback) e `CoachModelLocalAvailabilityProbe` lendo `CoachLocalSettings.isEnabled()` + `CoachModelStore.installed()` sem abrir sessão, sem `warmUp`, sem inferência e sem rede; falha de leitura → `UNKNOWN` (conservador); logs só com classe do erro, nunca path/hash/segredo; seam `CoachLivreCloudActivation` (DP-16) com `Disabled` até CP-05b.
- **Roteador (`app/src/main/kotlin/com/meucoach/app/coach/RoutingCoachLivreEngine.kt`):** implementa `CoachLivreAnswerEngine` com `Mutex`/BUSY próprio; **LOCAL** sempre usa o engine local (provider da nuvem não é chamado; nenhum cliente/HTTP construído); **AUTO** só tenta nuvem quando a preferência persistida é AUTO, `CoachLivreCloudActivation.isActivated()` é verdadeiro e há proxy configurado (provider nulo = local direto); fallback para o local só antes do primeiro `TextDelta`/`Done` e apenas para `MODEL_UNAVAILABLE`, `TIMEOUT` ou `INFERENCE`; `CONTEXT_OVERFLOW`, `BUSY` e `Cancelled` não fazem fallback; depois do primeiro delta/Done a falha vira `Error`/`Cancelled` tipado sem trocar de motor nem emitir parcial de outro; fallback exige sonda `AVAILABLE` (ausente/desconhecido/falha de leitura = erro tipado honesto da nuvem, sem inferência local condenada); deadline compartilhado `CoachToolLoopPolicy.TOTAL_DEADLINE_MS` (60s) dividido explicitamente com `CLOUD_ATTEMPT_SLICE_MS = TOTAL_DEADLINE_MS / 2 = 30_000 ms` para a tentativa nuvem e apenas o restante para o local (timeout cancela o motor ativo; relógio injetável testado com tempo virtual); cancelamento repassa `cancel()` ao motor ativo e interrompe fallback/probe; `Done` é repassado intacto com a proveniência real (`proxy` + modelo retornado ou `local` + `modelId`); logs estruturais `livre route engine=… fallback=… status=… reason=… latencyMs=…` sem pergunta/resposta/argumentos/resultados/token/reasoning.
- **Wiring e disposição da flag (`app/src/main/kotlin/com/meucoach/app/di/CoachModule.kt`):** `provideCoachLivreRoutingStore`, `provideCoachLivreLocalAvailability`, `provideCoachLivreCloudActivation` (`Disabled`) e `provideCoachLivreLocalEngine`; `provideCoachLivreEngine` passa a entregar `RoutingCoachLivreEngine` como `CoachLivreAnswerEngine` `@Singleton`, construindo `DeepSeekLivreClient`/`DeepSeekCoachLivreEngine` apenas sob demanda (lazy) quando a rota AUTO alcança a nuvem; `CoachViewModel`/`CoachLivreChatController`/UI continuam dependendo só da interface e sem conhecer HTTP/DeepSeek; **`COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` ficam intocados até CP-09** (ADR 0099 §4): a flag de build não governa o novo roteamento e segue alimentando apenas o estado de UI de `CoachOfflineViewModel`; UI e goldens 207 inalterados.
- **Testes (+35 `@Test` canônicos: 4.758→4.793; `app` 2.414→2.449; `core:domain` 1.736, `core:data` 387, `core:model` 75, `core:coach-contract` 30, proxy 116 inalterados):** `CoachLivreRoutingStoreTest` (6: default LOCAL sem escrita, round-trip/reabertura/StateFlow, valor desconhecido/tipo corrompido → LOCAL, versão divergente → LOCAL até reescrita, valor sem versão ignorado, escrita só nas duas chaves do prefs nomeado sem arquivos/DB); `CoachLivreLocalAvailabilityProbeTest` (5: instalado+habilitado, desabilitado mesmo instalado, ausente → `MODEL_ABSENT`, falha de leitura → `UNKNOWN`, sem refresh/warmUp/inferência e logs sem path/hash); `RoutingCoachLivreEngineTest` (20 com fakes e `runTest`/relógio virtual: LOCAL nunca constrói/chama nuvem, AUTO sem ativação = LOCAL, AUTO nuvem com Done `proxy`+model, AUTO sem proxy = local direto, fallback pré-delta com proveniência local, sonda indisponível/falhando = erro tipado sem inferência local, `CONTEXT_OVERFLOW`/`BUSY` sem fallback, erro após delta sem troca de motor/Done, timeout nuvem cancela e faz fallback na fatia de 30s, falha tardia preserva o deadline total de 60s para o local, timeout pós-delta sem fallback, cancelamento em nuvem/local/entre falha e fallback/fallback local sem novo fallback, BUSY concorrente, logs estruturais sem payload, fluxo vazio = `INFERENCE`); `CoachLivreRoutingWiringTest` (1: default LOCAL e ativação de nuvem desligada); `CoachLivreChatViewModelTest` +3 (roteador AUTO com nuvem persiste `proxy`+modelo retornado; fallback local persiste `local` sem duplicar `YOU`; erro pós-delta não persiste `COACH`/parcial); `CoachLivreProvidersTest` adaptado ao provider do roteador (default LOCAL/ativação desligada, sem retoque de assert); `DeepSeekLivreWiringTest` reforçado (router/routing store fora de ViewModel/Controller; `COACH_LOCAL_ROUTING` presente e `DEEPSEEK_API_KEY` ausente do `BuildConfig`). Suíte existente verde sem retoques; goldens 207 inalterados.
- **Invariância preservada:** default do Coach Livre continua **LOCAL** (nuvem não é default; AUTO só com preferência explícita persistida + ativação DP-16 + proxy, e ativação segue desligada nesta fatia); nenhuma UI/CP-05b; nenhum `DEEPSEEK_API_KEY`; sem schema Room, dependência nova, proxy, contrato compartilhado, domínio, `core:data`, motor/prescrição, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug` ou dado real.

**Verificação (comandos/resultados reais):**
- TDD vermelho: `./gradlew :app:compileDebugUnitTestKotlin --no-parallel` → **FALHOU em 2s** (classes do store/sonda/roteador inexistentes).
- Focado final: `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.coach.CoachLivreRoutingStoreTest' --tests 'com.meucoach.app.coach.CoachLivreLocalAvailabilityProbeTest' --tests 'com.meucoach.app.coach.RoutingCoachLivreEngineTest' --tests 'com.meucoach.app.coach.CoachLivreRoutingWiringTest' --tests 'com.meucoach.app.coach.litert.CoachLivreProvidersTest' --tests 'com.meucoach.app.coach.cloud.DeepSeekLivreWiringTest' --tests 'com.meucoach.app.ui.coach.CoachLivreChatViewModelTest' --tests 'com.meucoach.app.ui.data.coach.CoachOfflineViewModelTest' --tests 'com.meucoach.app.ui.data.coach.CoachOfflineScreenTest' --no-parallel --rerun-tasks` → **BUILD SUCCESSFUL em 1m16s** (78 tarefas; 30 testes nas classes novas de store/sonda/roteador + wiring/providers/ViewModel/Offline verdes).
- `./gradlew :app:detekt --no-parallel` (rodada combinada focada) → verde sem achados; `./gradlew spotlessApply --no-parallel` → **BUILD SUCCESSFUL em 6s**; `./gradlew spotlessCheck :app:assembleDebug --no-parallel` → **BUILD SUCCESSFUL em 23s** (93 tarefas; 5 executadas).
- `./gradlew check --no-parallel` → **BUILD SUCCESSFUL em 2m51s** (226 tarefas; 30 executadas; suíte completa, detekt, lint, Kover e FIT 93,01% 572/615, sem flake).
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.793 `@Test`**, links resolvidos, 24 evidências DOI); `git diff --check` limpo.
- Nenhuma chamada de nuvem/DeepSeek nesta fatia; nenhum dado real/segredo em log/repo; sem commit.

**Pendências / próximo passo exato:** (1) **próximo passo exato: CP-05b** — UI da preferência em Dados/serviços (“Motor do Coach”), consentimento/ativação versionado DP-16 de nuvem plugado em `CoachLivreCloudActivation` (hoje `Disabled`), texto honesto de envio de dados, badge “Na nuvem · DeepSeek”/modelo externo independente do catálogo local, goldens só com revisão visual registrada, dark/light, 200%, TalkBack — **não iniciado**; (2) deploy Dokploy + smoke da rota `/api/v1/coach/livre/chat` continuam pendentes e são pré-condição operável do CP-08; (3) protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2 runs + rubrica cega n=40) segue pendente para o CP-08; gates §9.2 completos **NÃO AVALIADOS**; (4) teto inicial de fatos da nuvem (3.500 chars) e estimador de contexto seguem para CP-06a/CP-08; (5) `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` permanecem intocados até CP-09 (limpeza só com inventário/fatia próprios); (6) nada commitado — commit só com pedido explícito do usuário 0; (7) CP-05b é o próximo; não iniciar CP-06a.

## Sessão 2026-12-26 — CP-04b: streaming NDJSON incremental no cliente + buffer do turno final na engine

**Objetivo:** executar somente o CP-04b (ADR 0099 §2.2/§2.3/§7): consumir o NDJSON incrementalmente no `DeepSeekLivreClient` (eventos/resultados entregues a cada `text_delta|tool_calls|done|error`, parser estrito, timeouts/deadline/cancelamento/erros tipados sem vazamento), manter `DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` com o turno final bufferizado em memória até `done`/`CoachLivreFinalTurnGate` (só então `Generating` → `TextDelta`s locais determinísticos → um `Done`; texto de rodada de tool nunca vira `TextDelta`; erro/cancelamento/finish_reason anormal sem `TextDelta`/`Done`/parcial) e regressão de controller/ViewModel (deltas pós-buffer, cancel/erro sem persistir `COACH`/trace, `Done` único com proveniência, retry sem novo `YOU`); sem trocar default/roteamento/DI/UI, sem tocar proxy, contrato compartilhado, domínio, schema, motor determinístico, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug` ou dependência; sem chamada de nuvem/paga; sem commit.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `df5f859e970093182b3a15f6032d1f9f5b2b97ad` (`feat(coach): adiciona cliente HTTP e engine DeepSeek com loop nativo (CP-04a2)`), branch `dev`, árvore limpa; nenhum segredo/`.env` real/`fixtures/private/`/`docs/private/` lido ou impresso; nenhuma chamada paga.

**Entregue (somente `app`: cliente/engine + testes + docs; nenhum proxy/contrato/domínio/schema/UI/`install.sh`/dependência):**
- **`DeepSeekLivreClient` (streaming incremental):** `CoachLivreCloudClient.send(messages, remainingMs, onEvent = {})` entrega cada `CoachLivreCloudEvent` validado (`TextDelta`, `ToolCalls`, `Done`, `Error`) em ordem, na thread de IO, antes do resultado agregado (`CoachLivreCloudRoundResult` preserva `Completed`/`Failed` tipados); parser NDJSON estrito linha a linha com `BufferedReader.readLine()` tolerando linhas vazias/`\r\n`/fragmentos TCP sem perder caractere; `arguments` verbatim; `usage`/`model`/`finish_reason` do `done`; linha malformada, tipo/campo fora do contrato, `reasoning_content`, `done` ausente ou duplicidade = `PROTOCOL` sem evento/log/texto; callback suprime entrega após cancelamento; timeouts de conexão/leitura + deadline total (`remainingMs`), cancelamento cooperativo fechando conexão/stream, erros HTTP/IO/timeout/parse/`error` remoto tipados sem corpo/cabeçalho/token/prompt/argumentos; request canônico só `messages`, rota/headers e config vazia = `UNAVAILABLE` sem rede preservados.
- **`DeepSeekCoachLivreEngine` (buffer P0-1 + emissão pós-buffer):** loop nativo de CP-04a2 preservado (contexto `CloudContextPlanner`, validação `CoachToolArguments`, passback `CloudMessage`/`CloudPassback` verbatim, gateway read-only em ordem, tetos 8 chamadas/4 rodadas+resposta final/deadline incluindo HTTP, `trace` D-11, `factsTruncated`, `CONTEXT_OVERFLOW` sem rede, `BUSY`, erros mapeados sem estender `CoachLivreErrorKind`); cada rodada acumula `text_delta` em memória via callback (`RoundExchange`) e a resposta final `stop` só passa pelo `CoachLivreFinalTurnGate` com o texto completo + `CloudGroundingFacts(question, facts)` quando o `done` chega; nenhum `Generating`/`TextDelta`/`Done` durante o streaming do wire; após aprovação emite `Generating` → `TextDelta`s locais determinísticos (chunks de até 12 chars em fronteira de palavra, surrogate-safe, concatenação idêntica ao `Done`) → um único `Done` (`text`, `trace`, `factsTruncated`, `provenance = TRANSPORT_PROXY` + `model` retornado no `done`); texto de rodada de tool continua podendo compor `assistant.content` do passback verbatim mas nunca vira `TextDelta`; `error` NDJSON/HTTP/timeout/IO/parse no meio do streaming final ou de tool, `finish_reason` anormal (`length`/`content_filter`/`insufficient_system_resource`/`aborted`) e cancelamento em qualquer fase emitem `Error`/`Cancelled` sem `Done`/`TextDelta` parcial; seam suprimindo para vazio vira `Error(INFERENCE)`; logs seguem só estruturais.
- **Controller/ViewModel:** nenhuma mudança de produção necessária (controller já acumulava `TextDelta` em `Generating.partialText`, descartava em `Cancelled`/`Error` e persistia uma vez `Done.provenance`/trace); regressão nova com engine fake em streaming.
- **Testes (+12 `@Test` canônicos: 4.746→4.758; `app` 2.402→2.414; demais módulos inalterados):** `DeepSeekLivreClientTest` 11→14 (+3: múltiplos `text_delta` observados incrementalmente antes do `done` com servidor aguardando o callback, `error` remoto após `text_delta` sem `Done` e com eventos na ordem, `reasoning_content`/campo desconhecido/`done` com campo extra rejeitados como `PROTOCOL` sem evento/log/segredo; cenários de CP-04a2 adaptados ao callback com asserts de ordem/eventos, incluindo cancelamento com delta completo observado antes do `close` e HTTP sem eventos); `DeepSeekCoachLivreEngineTest` 25→30 (+5: buffer de múltiplos deltas até `done` sem `Generating`/`TextDelta`/`Done` durante o wire, gate chamado com texto completo antes de qualquer emissão e chunks determinísticos concatenando no `Done` único com proveniência do `done`, gate suprimindo para vazio vira erro tipado sem texto, `error` NDJSON após deltas finais com cliente real+servidor falso sem texto/Done, `error` em rodada de tool após texto sem executar extra, cancelamento após deltas bufferizados sem texto/Done; testes de CP-04a2 adaptados ao contrato de streaming sem reduzir asserts — `FakeClient` emite eventos e integração HTTP grava linhas com `flush`); `CoachLivreChatViewModelTest` +4 (deltas pós-buffer somam em `partialText` e erro descarta sem persistir `COACH`/trace, cancelamento durante streaming descarta parcial sem persistir, `Done` em streaming persiste uma vez com trace e proveniência do evento, retry após erro em streaming reusa a pergunta sem novo `YOU` e persiste só a resposta final). Suíte existente verde sem retoques de assert; goldens 207 inalterados.
- **Invariância preservada:** `CoachModule` continua entregando o engine local como `CoachLivreAnswerEngine`; `CoachViewModel`/`CoachLivreChatController`/UI não conhecem o engine/cliente de nuvem; default segue LOCAL; nenhum `DEEPSEEK_API_KEY`; sem schema Room, dependência nova, proxy, contrato compartilhado, domínio, motor/prescrição, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug` ou dado real.

**Verificação (comandos/resultados reais):**
- TDD vermelho: `./gradlew :app:compileDebugUnitTestKotlin --no-parallel` → **FALHOU em 5s** (assinatura `send` sem `onEvent` e fake sem override).
- Focado: `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.coach.cloud.*' --tests 'com.meucoach.app.coach.litert.*' --tests 'com.meucoach.app.ui.coach.CoachLivreChatViewModelTest' --tests 'com.meucoach.app.ui.coach.CoachLivreScreenTest' --tests 'com.meucoach.app.ui.coach.CoachLivreScreenshotTest' --no-parallel --rerun-tasks` → **BUILD SUCCESSFUL em 1m22s** (rodada anterior à divisão final; rodada focada final cloud+ViewModel `--rerun-tasks` **1m16s**, 78 tarefas; 30 testes da engine, 14 do cliente, 2 de wiring e 32 de ViewModel verdes).
- `./gradlew :app:detekt spotlessCheck :app:assembleDebug --no-parallel` (rodada final) → **BUILD SUCCESSFUL** (`spotlessCheck`/`assembleDebug` em 8s; detekt verde sem achados; `spotlessApply` aplicado quando necessário).
- `./gradlew check --no-parallel` → duas primeiras rodadas falharam só em testes alheios sob carga (`TodayViewModelPersistTest > turning the opt-in on updates the card without reopening the screen`, `IllegalStateException` de `Dispatchers.Main`, e `DataManagementViewModelTest` 2 falhas de `Dispatchers.Main`/`lateinit`), ambos provados isolados verdes (`TodayViewModelPersistTest` em 14s; `DataManagementViewModelTest` em 10s e par com `CoachLivreChatViewModelTest` em 1m27s), sem afrouxar assert; rodada final `./gradlew check --no-parallel` → **BUILD SUCCESSFUL em 3m02s** (226 tarefas; suíte completa, detekt, lint, Kover, FIT 93,01%).
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.758 `@Test`**, links resolvidos, 24 evidências DOI); `git diff --check` limpo.
- Nenhuma chamada de nuvem/DeepSeek nesta fatia; nenhum dado real/segredo em log/repo; sem commit.

**Pendências / próximo passo exato:** (1) **próximo passo exato: CP-05a** — roteamento AUTO/LOCAL com **default LOCAL** até o flip nomeado pós-CP-08 + aceite (P0-2), store de preferência nomeado sem schema Room novo (chave/default/migração), sonda de disponibilidade local sem disparar inferência condenada, divisão explícita do deadline nuvem→local no fallback (só antes do primeiro delta visível, P0-1), proveniência real persistida uma vez (`proxy` + modelo retornado vs `local`) e disposição de `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` conforme ADR 0099 §4 — sem iniciar CP-05b/UI e **não iniciado**; (2) deploy Dokploy + smoke da rota `/api/v1/coach/livre/chat` continuam pendentes e são pré-condição operável do CP-08; (3) protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2 runs + rubrica cega n=40) segue pendente para o CP-08; gates §9.2 completos **NÃO AVALIADOS**; (4) teto inicial de fatos da nuvem (3.500 chars) e estimador de contexto seguem para CP-06a/CP-08; (5) nada commitado — commit só com pedido explícito do usuário 0; (6) prompt de continuação da próxima sessão criado em `docs/PROMPT_CONTINUACAO_CP-05A_2026-12-26.md` (CP-05a).

## Sessão 2026-12-26 — CP-04a2: cliente HTTP do app + `DeepSeekCoachLivreEngine` com loop nativo (non-streaming primeiro)

**Objetivo:** executar somente o CP-04a2 (ADR 0099 §2.2/§2.3/§7): cliente HTTP do app (`HttpURLConnection` + `org.json`, sem dependência nova) e `DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` com loop de function calling nativo, validação `CoachToolArguments`, passback fechado, tetos/deadline/cancelamento, trace D-11, `factsTruncated` e buffer do turno final atrás da costura nomeada do CP-07; sem trocar default/roteamento/DI/UI, sem tocar proxy, contrato compartilhado, domínio, schema, motor determinístico, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug` ou dependência; sem chamada de nuvem/paga; sem commit.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `b61fd25aa3c7e1fdf48cd509d2699eb5befa4509` (`feat(coach): extrai CoachLivreAnswerEngine e proveniência no Done (CP-04a1)`), branch `dev`, árvore limpa; nenhum segredo/`.env` real/`fixtures/private/`/`docs/private/` lido ou impresso; nenhuma chamada paga.

**Entregue (somente `app`: engine/cliente/helper de renderização + testes + docs; nenhum proxy/contrato/domínio/schema/UI/`install.sh`/dependência):**
- **`DeepSeekLivreClient` novo** em `app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekLivreClient.kt`: contrato `CoachLivreCloudClient.send(messages, remainingMs)`/`cancel()` e resultado fechado `Completed`/`Failed` tipado (`UNAVAILABLE`/`CANCELLED`/`TIMEOUT`/`HTTP`/`IO`/`PROTOCOL`/`REMOTE`, sem corpo/cabeçalho/token/prompt/argumentos em mensagem ou log); `POST {baseUrl}/api/v1/coach/livre/chat` com `Content-Type: application/json` e `X-Coach-Token`, corpo exatamente `{"messages":[...]}` via `CloudMessageJson.encode`, sem `model`/`tools`/`thinking`/extensões; config vazia = `UNAVAILABLE` sem rede; `HttpURLConnection` com connect/read timeout limitados por `remainingMs` e deadline total, leitura NDJSON linha a linha (`BufferedReader.readLine()`) com parser estrito do contrato `text_delta|tool_calls|done|error` (linhas vazias/fragmentadas toleradas, `arguments` verbatim, `usage`/`model`/`finish_reason` validados, duplicidade/linha malformada/ausência de `done` = `PROTOCOL`, `error` = `REMOTE` com código); HTTP não-2xx vira `HTTP` com status sem ler corpo; timeout/IO/conexão recusada/config inválida tipados; cancelamento sinaliza e fecha conexão/stream em thread daemon e devolve `CANCELLED` sem esperar leitura bloqueada; sem log de payload.
- **`DeepSeekCoachLivreEngine` novo** em `app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekCoachLivreEngine.kt` implementando `CoachLivreAnswerEngine` (`modelId = "deepseek-flash"`, `warmUp` no-op, `cancel` cooperativo, `answer` em `Flow`, `Mutex` → `BUSY` concorrente, `Preparing` no início): monta o contexto inicial com `CloudContextPlanner.plan(..., budget)` (`CLOUD_SYSTEM`/15 tools no servidor, snapshot sem nome; `!fits` → `Error(CONTEXT_OVERFLOW)` sem rede); loop nativo em rodadas únicas: envia `CloudMessage`, se `tool_calls` anexa o assistant com `content` da rodada ou `null` e `toolCalls` verbatim, processa cada chamada em ordem determinística validando `CoachToolArguments` (JSON inválido/ferramenta desconhecida/args inválidos não executam, geram erro estruturado JSON só com ferramenta/campos e contam em `CoachToolLoopPolicy`; válidas executam em `CoachDataGateway` read-only com `ToolStarted`/`ToolFinished` estruturais, `CoachTracePolicy.entry`, `factsTruncated` por meta.truncada ou corte do teto inicial declarado de 3.500 chars de fatos, renderização compacta via `CoachLivreResultRenderer`), responde todas as chamadas em ordem via `CloudPassback.pairToolResults`, respeita 8 chamadas/4 rodadas/60 s com deadline compartilhado incluindo tempo HTTP (rodada que estoura o teto de chamadas responde as restantes com erro estruturado sem executar; 4 rodadas de tool ainda permitem uma resposta final; se o modelo insistir em tools depois do teto → `Error(INFERENCE)` sem `Done`); cancelamento/deadline não fazem fallback/retry; resposta `stop` é bufferizada e passa pelo seam nomeado `CoachLivreFinalTurnGate` (pass-through nesta fatia; CP-07 pluga o `CoachGroundingGuard`/D-03), só então emite `Generating` → um único `TextDelta` com o texto final → `Done(text, trace, factsTruncated, CoachProvenance(TRANSPORT_PROXY, model do evento done))`; texto de rodada de tool nunca vira `TextDelta`; `finish_reason` não normal (`length`/`content_filter`/`insufficient_system_resource`/`aborted`) e falhas HTTP/timeout/parse/IO viram `Error` tipado mapeado para `CoachLivreErrorKind` existente (enum não estendido: 408/504/`TIMEOUT`→`TIMEOUT`, cancelado/erro `cancelled`→`Cancelled`, config vazia/`UNAVAILABLE`→`MODEL_UNAVAILABLE`, demais→`INFERENCE`); logs apenas estruturais (rodada, status, finish reason, chars, contagem de tools, latência, tool canônica/contagem/truncamento; nunca pergunta/resposta/argumentos/resultados/reasoning/token).
- **`CoachLivreResultRenderer` novo** em `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreResultRenderer.kt`: extração da renderização de resultados do `CoachLivreEngine` local (digests/FactsDigest/JSON compacto) para reuso pelo engine de nuvem, sem mudar comportamento local; `CoachLivreEngine` passa a chamar o helper e a suíte local permanece verde.
- **Testes (+38 `@Test` canônicos: 4.708→4.746; `app` 2.364→2.402; demais módulos inalterados):** `DeepSeekLivreClientTest` (11: request canônico só `messages` com rota/headers/corpo exato, leitura NDJSON fragmentada/vazia com múltiplas tool calls e `arguments` verbatim, `done` com `usage`/`model`/`finish_reason`, acúmulo de eventos `tool_calls`, `error` tipado, linhas malformadas/ausência de `done` sem vazamento, HTTP 400/401/413/429/502/503/504 sem corpo/token em resultado/log, timeout de leitura/deadline, IO/conexão recusada, cancelamento fechando stream com `CANCELLED` rápido, config vazia sem rede); `DeepSeekCoachLivreEngineTest` (25: resposta sem tool buffered/proveniência real, uma tool/passback verbatim, texto de rodada de tool nunca emitido, tools encadeadas, tools paralelas em ordem e todas respondidas, inválidos/desconhecidos/JSON inválido sem execução com erro estruturado contado no limite e correção na rodada seguinte, teto de 8 chamadas com respostas extras estruturadas, 4 rodadas + resposta final e erro sem `Done` se insistir em tools, deadline compartilhado incluindo HTTP, timeout, cancelamento durante request e durante tool, página truncada/corte de fatos, trace D-11 sem valores crus, finish reasons anormais, mapeamento de falhas do cliente, `CONTEXT_OVERFLOW` sem rede, `BUSY` concorrente, buffer sem texto antes do fim, seam `CoachLivreFinalTurnGate` com fatos falhos fora de `usableFacts`, logs estruturais sem payload, `warmUp`/`cancel` seguros, integração com servidor HTTP falso + cliente real); `DeepSeekLivreWiringTest` (2: engine/cliente fora do grafo de `CoachViewModel`/`CoachLivreChatController`; `BuildConfig` só expõe `COACH_PROXY_URL`/`COACH_PROXY_TOKEN`, nunca `DEEPSEEK_API_KEY`). Suíte existente verde sem retoques de assert.
- **Invariância preservada:** `CoachModule.provideCoachLivreEngine` continua entregando o `CoachLivreEngine` local como `CoachLivreAnswerEngine` `@Singleton`; `CoachViewModel`/`CoachLivreChatController`/UI não conhecem o engine/cliente de nuvem; default segue LOCAL; nenhum consentimento/preferência/roteamento novos; nenhum `DEEPSEEK_API_KEY`; sem schema Room, dependência nova, proxy, contrato compartilhado, domínio, motor/prescrição, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug` ou dado real.

**Verificação (comandos/resultados reais):**
- TDD vermelho: `./gradlew :app:compileDebugUnitTestKotlin --no-parallel` → **FALHOU em 3s** (referências ausentes a `DeepSeekCoachLivreEngine`, `DeepSeekLivreClient`, `CoachLivreCloudClient`, `CoachLivreFinalTurnGate` e tipos de resultado).
- Focado: `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.coach.cloud.*' --tests 'com.meucoach.app.coach.litert.*' --no-parallel --rerun-tasks` → **BUILD SUCCESSFUL em 1m15s** (78 tarefas executadas; 38 testes novos da nuvem + suíte local do engine/providers verdes); `CoachLivreChatViewModelTest` e `CoachLivreScreenTest` focados verdes.
- `./gradlew :app:detekt --no-parallel` → **BUILD SUCCESSFUL em 2s**; `./gradlew spotlessCheck --no-parallel` → **BUILD SUCCESSFUL em 5s**; `./gradlew :app:assembleDebug --no-parallel` → **BUILD SUCCESSFUL em 19s**.
- `./gradlew check --no-parallel` → **BUILD SUCCESSFUL em 3m19s** (226 tarefas; suíte completa do app/core, detekt, lint, Kover, FIT 93,01% 572/615, sem flake).
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.746 `@Test`**, links resolvidos, 24 evidências DOI); `git diff --check` limpo.
- Nenhuma chamada de nuvem/DeepSeek nesta fatia; nenhum dado real/segredo em log/repo; sem commit.

**Pendências / próximo passo exato:** (1) **próximo passo exato: CP-04b** — streaming NDJSON + buffer no app (deltas só do turno final pós-buffer/guardião; texto de rodada de tool nunca vira `TextDelta`; cancelamento sem persistir parcial; retry sem novo `YOU`; fixtures de fragmentos de texto/tool call, `reasoning_content` ignorado, erro no meio, `done` com usage), mantendo default LOCAL e sem iniciar CP-05 — **não iniciado**; (2) deploy Dokploy + smoke da rota `/api/v1/coach/livre/chat` continuam pendentes e são pré-condição operável do CP-08; (3) protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2 runs + rubrica cega n=40) segue pendente para o CP-08; gates §9.2 completos **NÃO AVALIADOS**; (4) teto inicial de fatos da nuvem (3.500 chars) é declarado e deve ser calibrado no CP-06a/CP-08; (5) nada commitado — commit só com pedido explícito do usuário 0; (6) prompt de continuação da próxima sessão criado em `docs/PROMPT_CONTINUACAO_CP-04B_2026-12-26.md` (CP-04b).

## Sessão 2026-12-26 — CP-04a1: interface `CoachLivreAnswerEngine` + proveniência real no `Done`

**Objetivo:** executar somente o CP-04a1 (ADR 0099 §2.3/§7): extrair `CoachLivreAnswerEngine` com os eventos atuais e `Done` carregando a `CoachProvenance` real do motor que respondeu, fazer o `CoachLivreEngine` local implementá-la sem mudar comportamento e ajustar controller/ViewModel/DI para depender da interface; sem proxy, schema, motor determinístico, `SPORTS_SCIENCE.md`, `install.sh` ou dependência nova; sem chamada de nuvem; sem commit.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `f4ef17945c77181247b06d1601cb46cfb4fa6370` (`feat(proxy): adiciona rota do Coach Livre com DeepSeek (CP-03)`), branch `dev`; único item não rastreado era `docs/PROMPT_CONTINUACAO_CP-04A1_2026-12-26.md` (prompt desta sessão, preservado, não editado e não commitado); nenhum segredo/`.env` real/`fixtures/private/`/`docs/private/` lido ou impresso.

**Entregue (somente app: engine/controller/ViewModel/DI + testes + docs; nenhum proxy/schema/motor/`install.sh`/dependência):**
- **`CoachLivreAnswerEngine` novo:** `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreAnswerEngine.kt` com `val modelId: String`, `suspend fun warmUp()`, `fun cancel()` e `fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent>`; usa só os tipos atuais de `coach.litert` + `CoachProvenance` puro de `core:domain`, sem LiteRT/DeepSeek no contrato.
- **`CoachLivreEvent.Done` com proveniência real:** ganha `val provenance: CoachProvenance` não nulo, mantendo `text`, `trace` e `factsTruncated`; nenhum payload, argumento, resultado ou reasoning entra nos eventos (D-11/D-03).
- **`CoachLivreEngine` local implementa a interface sem mudar comportamento:** mesma máquina de dois passes, mesmos tetos/rodadas/deadline/cancelamento/BUSY/erros tipados/eventos/texto; ao emitir `Done`, preenche `CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, modelId)`.
- **Controller/ViewModel/DI:** `CoachLivreChatController` recebe `CoachLivreAnswerEngine` (não o concreto) e persiste `event.provenance` em `recordChatCoachTurn`, removendo a derivação fixa `CoachProvenance(TRANSPORT_LOCAL, engine.modelId)`; `CoachViewModel` recebe `CoachLivreAnswerEngine?` (o teste sem engine continua `livreActive=false`); `CoachModule.provideCoachLivreEngine` fornece o engine local como `CoachLivreAnswerEngine` `@Singleton` (uma única instância no componente). UI, estado `Done` da UI, badge e goldens permanecem intocados.
- **Testes (+3 `@Test` canônicos: 4.705→4.708; `app` 2.361→2.364; demais módulos inalterados):** `CoachLivreEngineTest` +1 (engine implementa `CoachLivreAnswerEngine`, `modelId` e `Done.provenance == CoachProvenance(TRANSPORT_LOCAL, backend.modelId)`); `CoachLivreChatViewModelTest` +1 (fake de `CoachLivreAnswerEngine` emite `Done` com `CoachProvenance(TRANSPORT_PROXY, "deepseek-flash")` e o turno `CHAT` persistido/reaberto guarda exatamente essa proveniência, não a derivação fixa do `modelId` do engine); `CoachLivreProvidersTest` +1 (provider entrega `CoachLivreEngine` por trás de `CoachLivreAnswerEngine` com o `modelId` do backend). Suíte existente verde sem retoques de assert.
- **Sem tocar:** `infra/coach-proxy`, `core:coach-contract`, `core:domain`, `core:data`, schema Room v34, motor determinístico/prescrição, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug` (harness CP-01), dependências; default continua LOCAL e nenhuma chamada de nuvem.

**Verificação (comandos/resultados reais):**
- TDD vermelho: `./gradlew :app:compileDebugUnitTestKotlin --no-parallel` → **FALHOU em 4s** (referências ausentes a `CoachLivreAnswerEngine` e `Done.provenance`); após a implementação, `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.coach.litert.CoachLivreEngineTest' --tests 'com.meucoach.app.coach.litert.CoachLivreProvidersTest' --tests 'com.meucoach.app.ui.coach.CoachLivreChatViewModelTest' --no-parallel` → **BUILD SUCCESSFUL em 32s**.
- Flake pré-existente sob carga: rodada combinada com 5 classes acusou `CoachLivreChatViewModelTest > explicar a semana e revisao anexam plano e semana fechada deterministicos` (`TimeoutCancellationException`, teste não tocado nesta fatia, já registrado no CP-03); `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.ui.coach.CoachLivreChatViewModelTest' --no-parallel` → **BUILD SUCCESSFUL em 18s** (prova isolada, sem afrouxar assert); `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.coach.litert.CoachLivreEngineTest' --tests 'com.meucoach.app.coach.litert.CoachLivreProvidersTest' --tests 'com.meucoach.app.ui.coach.CoachLivreScreenTest' --tests 'com.meucoach.app.ui.coach.CoachLivreScreenshotTest' --no-parallel` → **BUILD SUCCESSFUL em 19s**.
- `./gradlew :app:detekt --no-parallel` → **BUILD SUCCESSFUL em 2s** (ajuste de 1 linha no `emit` do `Done` para não cruzar o limite `LargeClass` 600/600); `./gradlew check --no-parallel` → **BUILD SUCCESSFUL em 2m19s** (226 tarefas; suíte completa, detekt, lint, Kover e `testDebugUnitTest` verdes, incluindo o flake acima na rodada completa).
- `./gradlew spotlessCheck --no-parallel` → **BUILD SUCCESSFUL em 5s**; `./gradlew :app:assembleDebug --no-parallel` → **BUILD SUCCESSFUL em 13s**.
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.708 `@Test`**, links resolvidos, 24 evidências DOI); `git diff --check` limpo.
- Nenhuma chamada de nuvem/DeepSeek nesta fatia; nenhum dado real/segredo em log/repo; sem commit.

**Pendências / próximo passo exato:** (1) **próximo passo exato: CP-04a2** — cliente HTTP do app (`HttpURLConnection` + `org.json`/builders manuais, sem dependência nova) e `DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` com loop de function calling nativo (non-streaming primeiro, validação `CoachToolArguments`, `trace` D-11, erros tipados mapeados, buffer do turno final atrás da costura do CP-07), mantendo default LOCAL e sem iniciar CP-04b/CP-05 — **não iniciado**; (2) deploy Dokploy + smoke da rota `/api/v1/coach/livre/chat` seguem pendentes e são pré-condição operável do CP-08; (3) job `proxy` do CI para a árvore nova é **NÃO VERIFICÁVEL** até commit/push; (4) protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2 runs + rubrica cega n=40) segue pendente para o CP-08; gates §9.2 completos **NÃO AVALIADOS**; (5) nada commitado — commit só com pedido explícito do usuário 0; (6) prompt de continuação da próxima sessão criado em `docs/PROMPT_CONTINUACAO_CP-04A2_2026-12-26.md` (CP-04a2).

## Sessão 2026-12-26 — CP-03: rota `POST /api/v1/coach/livre/chat` (streaming NDJSON, DeepSeek-only)

**Objetivo:** executar somente o CP-03 do plano (ADR 0099 §2.2/§7): rota nova no proxy `infra/coach-proxy` com streaming NDJSON direto, auth existente, DeepSeek-only, corpo upstream pinado pelo servidor a partir do contrato compartilhado, validação estrita/denylist/limites derivados do contexto 32k+tools+envelope, rate limit por rodada, timeouts separados de inatividade/total, parser SSE completo, cancelamento propagado, teto DP-20/budget/logs estruturais e envs/docs; sem tocar app, schema, motor, `SPORTS_SCIENCE.md`, `install.sh` ou dependências, sem chamada paga e sem commit.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `5671a9e3d861a7c92a7a560e8236e921e5866293` (`feat(coach): conclui CP-01 (gate/smoke) e CP-02 (contrato puro da nuvem)`), branch `dev`, `git status --short` limpo; CP-03-pre/CP-01/CP-02 já entregues; nenhuma chamada paga nesta fatia; nenhum segredo/`.env` real/`fixtures/private/`/`docs/private/` lido ou impresso.

**Entregue (somente `infra/coach-proxy`, contrato compartilhado para bugfix de JSON, docs; nenhum app/schema/motor):**
- **`infra/coach-proxy` (novos arquivos):** `DeepSeekPricing.kt` (tabela de preço pinada por id exato `deepseek-flash`/`deepseek-v4-pro`, fallback conservador sem substring "pro", `estimateDeepSeekCostUsd` com pico+cache hit real); `LivreChatConfig.kt` (config/envs do CP-03, validação de orçamento, teto de corpo derivado de contexto − saída − margem − 15 tools + envelope, `toString` redige chave); `LivreChatRequest.kt` (validação estrita de `messages`, papéis, passback verbatim assistant `tool_calls`→um `tool` por id, denylist explícita de `deepseek_web_search`/`deepseek_read_url`/`user_id`/`safety_check`/`title` e qualquer campo/tool/role desconhecido, estimativa de tokens, encoding upstream fiel); `LivreUpstream.kt` (corpo upstream pinado: `model`/tools canônicas/`tool_choice:auto`/`thinking:disabled`/`max_tokens`/`temperature`/`stream`+`stream_options.include_usage`, sem `top_p`/`response_format`/extensões; parser SSE com texto e tool calls fragmentadas, `usage` do último chunk, descarte total de `reasoning_content`, mapa dos 6 `finish_reason` oficiais; leitor de linhas com inatividade/deadline); `LivreChatRoute.kt` (auth `X-Coach-Token`, budget blocking opt-in escopado, rate limit próprio por rodada+`Retry-After`, limites de corpo/contexto, timeouts por request via `timeout{}`/inatividade/deadline, streaming NDJSON `text_delta|tool_calls|done|error` reutilizando `CoachLivreCloudEvent`, cancelamento por desconexão incluindo desembrulho `RoutingCall`→`NettyApplicationCall`, erros tipados sem vazar corpo/cabeçalho/chave, custo/budget/log estrutural sem payload).
- **`Main.kt` (legado intacto):** registra `POST /api/v1/coach/livre/chat` antes de `/api/v1/coach/{kind}`, instancia config/env e rota; corrige comentário stale para V4.1-Flash-1214; `estimateDeepSeekCostUsd` passa a usar a tabela pinada (sem `contains("pro")`); `DEEPSEEK_API_KEY` continua só do ambiente do servidor; `X-Coach-Token`/auth e demais rotas não mudam; `/health`/`?probe=true` sem segredo intactos.
- **Bugfix no contrato compartilhado:** `CoachLivreCloudProtocol.kt` `Done.toNdjsonLine()` tinha um `}` excedente (`}}}`), gerando JSON inválido sob parser estrito; corrigido para `}}` e adicionado assert no `CoachLivreCloudContractTest` existente (sem novo `@Test`); o roteiro do CP-03 usa o encoder compartilhado e valida as linhas com parser JSON estrito.
- **Testes (+49 `@Test` no proxy: 67→116; canônicos 4.656→4.705; `core:coach-contract` 30 unchanged):** `LivreChatConfigTest` (6: defaults/pinagem/orçamento derivado/env/parse/validação/preço), `LivreChatRequestTest` (9: passback verbatim, papéis/campos/denylist, tools/args, pareamento, limites de mensagens/tool calls/contexto/bytes, malformados sem eco), `LivreUpstreamParserTest` (11: corpo upstream pinado/canônico, texto/tool calls fragmentadas, usage último chunk, todos os `finish_reason`, erros tipados sem vazamento, uso ausente/negativo, leitura SSE), `LivreChatRouteTest` (23: auth 401, streaming NDJSON com primeiro evento antes do fim, corpo upstream canônico, passback verbatim, chunks fragmentados/tool calls paralelas, `reasoning_content` descartado, mapeamento de finish reasons, erros upstream/parse sem corpo/cabeçalho/chave, timeout pré-stream/inatividade/total, cancelamento por desconexão (streaming e upstream ocioso), rate limit 429+`Retry-After`, budget blocking e custo/cache, logs só estruturais, validação/limites antes do upstream, health/legado intactos). Sem rede externa (servidores HTTP falsos loopback) e nenhum dado real.
- **Envs/docs:** `infra/coach-proxy/.env.example`, `infra/coach-proxy/docker-compose.yml` e `docs/RUNBOOK.md` §9.1 atualizados com nomes/defaults das envs novas (`COACH_LIVRE_MODEL`, `COACH_LIVRE_MAX_OUTPUT_TOKENS`, `COACH_LIVRE_TEMPERATURE`, `COACH_LIVRE_CONTEXT_TOKENS`, `COACH_LIVRE_CHARS_PER_TOKEN`, `COACH_LIVRE_MARGIN_TOKENS`, `COACH_LIVRE_MESSAGE_OVERHEAD_TOKENS`, `COACH_LIVRE_MAX_MESSAGES`, `COACH_LIVRE_MAX_TOOL_CALLS`, `COACH_LIVRE_MAX_BODY_BYTES`, `COACH_LIVRE_INACTIVITY_TIMEOUT_MS`, `COACH_LIVRE_TOTAL_TIMEOUT_MS`, `COACH_LIVRE_RATE_LIMIT`, `COACH_LIVRE_RATE_WINDOW_SECONDS`), sem segredos; RUNBOOK deixa explícito que redeploy Dokploy + smoke da rota continuam CP-08. `TESTING.md`, `ROADMAP.md`, ADR 0099 e este diário atualizados.
- **Sem tocar:** `app/`, `core:data`, schema Room v34, motor/prescrição, `SPORTS_SCIENCE.md`, `install.sh`, `CloudContextPlanner`/`CloudFact`, rotas legadas (comportamento), dependências; `COACH_LOCAL_ROUTING`/legado preservados; nenhuma chamada paga; nenhum deploy; nada commitado.

**Verificação (comandos/resultados reais):**
- `./gradlew -p infra/coach-proxy test --no-parallel --rerun-tasks` → **BUILD SUCCESSFUL em 7–10s** nas rodadas com 4 tarefas executadas (116 testes, 0 falhas/erros/pulados); o comando exato do gate `./gradlew -p infra/coach-proxy test --no-parallel` → **BUILD SUCCESSFUL em 451ms** (4 tarefas up-to-date na primeira verificação) e **1s** na verificação final.
- `./gradlew :core:coach-contract:test :core:coach-contract:check :core:domain:test --no-parallel` → **BUILD SUCCESSFUL em 7s** (contract 30 testes + detekt + Kover ≥85% verdes; protocolo `done` válido sob parser estrito; domain inalterado verde).
- `./gradlew spotlessApply --no-parallel` e `./gradlew spotlessCheck --no-parallel` → **BUILD SUCCESSFUL em 4s** (aplicado e verificado; ktlint sem erros).
- `./gradlew check spotlessCheck :app:assembleDebug --no-parallel` → **FALHOU em 2m58s** apenas em `CoachLivreChatViewModelTest > explicar a semana e revisao anexam plano e semana fechada deterministicos` (`TimeoutCancellationException` sob carga; teste do app não tocado nesta fatia; 2.387 testes rodados, 1 falha, 1 skip; demais módulos/lint/`assembleDebug` verdes). Rerun isolado `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.ui.coach.CoachLivreChatViewModelTest' --no-parallel` → **BUILD SUCCESSFUL em 12s** (prova de flake pré-existente, sem correção/afrouxamento de assert).
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.705 `@Test`**, links resolvidos, 24 evidências DOI); `git diff --check` limpo.
- Nenhuma chamada paga à DeepSeek/CI nesta fatia; nenhum dado real/segredo em log/repo; sem commit.

**Diagnóstico operacional do redeploy Dokploy (26/12/2026):** o build falhou com `failed to compute cache key: "/core/coach-contract/src": not found` porque o contexto de build no Dokploy estava em `infra/coach-proxy`; o Dockerfile compila o contrato compartilhado da raiz do repo. Reproduzido localmente com contexto `infra/coach-proxy` (mesmo erro) e com contexto na raiz (`docker build -f infra/coach-proxy/Dockerfile .`) → build completo verde; RUNBOOK §9.1 atualizado com o contexto obrigatório (raiz/`.` ou Docker Compose `infra/coach-proxy/docker-compose.yml`). Observação: a árvore local do CP-03 ainda não foi commitada/enviada (`origin/dev` em `5671a9e3`, CP-02), então um redeploy do GitHub após corrigir o contexto ainda não contém a rota CP-03 até commit/push pedido pelo usuário 0.

**Pendências / próximo passo exato:** (1) **próximo passo exato: CP-04a1** — extrair a interface `CoachLivreAnswerEngine` (eventos atuais + `Done` carregando proveniência real do motor que respondeu), fazer o engine local implementá-la sem mudar comportamento, e ajustar controller/ViewModel/DI para depender da interface (suíte existente verde sem retoques de assert) — **não iniciado**; (2) deploy Dokploy + smoke da rota `/api/v1/coach/livre/chat` continuam pendentes e são pré-condição operável do CP-08 (nada afirma rota/deploy em produção); (3) job `proxy` do CI para a árvore nova é **NÃO VERIFICÁVEL** até commit/push (nada commitado); (4) protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2 runs + rubrica cega n=40) segue pendente para o CP-08; gates §9.2 completos **NÃO AVALIADOS**; (5) nada commitado — commit só com pedido explícito do usuário 0.

## Sessão 2026-12-26 — CP-02: contrato puro da nuvem (prompt/schema, contexto, passback, NDJSON, fatos)

**Objetivo:** registrar o go/no-go do usuário 0 no gate do CP-01 com os achados atuais e executar somente o **CP-02** (contrato puro em `core:coach-contract` + `core:domain`), sem tocar produção, rota do proxy, schema, motor, `SPORTS_SCIENCE.md` ou dependência; sem chamada paga.

**Gate CP-01 (decisão do usuário 0 em 26/12/2026):** após os agregados do smoke parcial (§6.1 do relatório do spike), o usuário 0 respondeu “pode avançar com os achados atuais” — go/no-go dado para o alvo **B (function calling nativo em loop único)** em `deepseek-flash` non-thinking explícito, schema completo das 15 tools sem `strict` (`additionalProperties:false`), digest e contexto 32k calibrável. O protocolo completo pré-registrado (62 cenários + âncora ≥2 runs + rubrica cega n=40) **não** foi executado e continua pendente para o CP-08; nenhum gate §9.2 completo foi declarado verde. Registrado em `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` §8 e status.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `c57947a284f4c35b5bc81364f159e29f184a72b0`, branch `dev`; árvore com as edições de docs das sessões anteriores do CP-01 (não commitadas); nenhum `.kt` ou produção alterado antes desta fatia; nenhuma chamada paga nesta fatia.

**Entregue (contrato puro; sem `src/main` do app, proxy, schema ou motor):**
- **`core:coach-contract`:** `CoachLivrePrompts.CLOUD_VERSION = 1` e `CLOUD_SYSTEM` (mesmo candidato medido no smoke: sem nome fixo, sem “local-only”/“no aparelho”, D-01/D-02/D-03 literais, `calculate`, texto importado é dado, IA em saúde, sem narrar ferramenta/JSON); `CoachLivreTools.cloudToolsJson()` com o JSON Schema completo das 15 tools (`type:function`, `parameters` com `type:object`, `properties` tipadas/enums/bounds/descrições e `additionalProperties:false`, `required` do `CoachLivreToolSpec`, sem `strict`); fingerprint do contrato Livre recalculado para `9122b301e89618411d2fdd0f1cc27a624271ea3bb6348aa17441dc59c2e86b2e` (cobrindo prompt/schema de nuvem); novo `CoachLivreCloudProtocol.kt` com o protocolo NDJSON fechado (`text_delta|tool_calls|done|error`), eventos com encoder de uma linha JSON (sem quebra crua; `arguments` preservado como string após JSON), `CoachLivreCloudToolCall`, `CoachLivreCloudUsage` (prompt/completion/cache hit/cache miss/total), `CoachLivreCloudFinishReason` (6 oficiais, normal só `stop`/`tool_calls`), `CoachLivreCloudErrorCode` tipado e `fromWire`; nenhum `reasoning_content` no protocolo.
- **`core:domain/coach/chat`:** `CloudContextPlanner.kt` com `CloudContextBudget` calibrável (defaults 32k contexto, 3,5 chars/token declarado, reserva de saída 1200, margem 500, overhead 8; validação de orçamento), `CloudContextPlan` e plano inicial system fixo + histórico cronológico cortado do mais antigo primeiro + snapshot dinâmico **sem nome** apenas na última mensagem `user` com a pergunta atual nunca cortada (overflow reporta `fits=false` sem cortar pergunta; resumo `SUMMARY` vira system “Resumo (contexto, nunca fato): …”); `CloudMessages.kt` com `CloudMessage` (`System`/`User`/`Assistant`/`Tool`), `CloudMessageJson` (schema exato de passback) e `CloudPassback` (`validate` de pareamento assistant tool_calls → um tool por chamada em ordem/`tool_call_id`, sem valores nos erros; `pairToolResults` exige IDs exatos); `CloudFacts.kt` com `CloudFact` (só resultado bem-sucedido de uma das 15 tools read-only pode fundamentar; falha/truncamento sinalizados) e `CloudGroundingFacts` (pergunta + fatos; `usableFacts` exclui falhas; `usableText`/`factsTruncated`) para o guardião D-03 do CP-07.
- **Testes (+25 `@Test` canônicos; 4.631→4.656):** `core:coach-contract` 21→30 (novo `CoachLivreCloudContractTest` com 9: prompt sem nome/local-only e limites; schema das 15 tools completo/tipos/enums/bounds/`additionalProperties:false`/sem strict; anti-drift do conjunto somente leitura; NDJSON de `text_delta`/`tool_calls`/`done`/`error`; finish reasons oficiais; validações) e `core:domain` 1.720→1.736 (novos `CloudContextPlannerTest` 6, `CloudMessagesTest` 5, `CloudFactsTest` 2, `CloudContractDomainTest` 3: orçamento/calibração, snapshot só no fim sem nome, corte oldest-first, resumo contexto-nunca-fato, pergunta nunca cortada, passback byte-a-byte/validação, fatos de grounding, anti-drift schema↔`CoachLivreToolSpec`↔`CoachToolArguments` para campos/required/enums/bounds/tipos/datas). `CoachLivreContractTest` teve material do fingerprint ampliado.
- **Sem tocar:** rota do proxy (`/api/v1/coach/livre/chat` é CP-03, não iniciada), `app/src/main`, `core/data`, schema Room v34, motor determinístico, `SPORTS_SCIENCE.md`, `install.sh`, dependências; nenhum segredo/`.env` real/dado real lido ou impresso.

**Verificação (comandos/resultados reais):**
- `./gradlew :core:coach-contract:test :core:domain:test --no-parallel` → **BUILD SUCCESSFUL em 7s** (após TDD: fingerprint e anti-drift falharam antes de ajustar expectativas; contract 30 testes, domain 1.736 testes, 0 falhas).
- `./gradlew :core:coach-contract:check :core:domain:check --no-parallel` → **BUILD SUCCESSFUL em 8s** (detekt verde, Kover ≥85% verde, FIT parser 93,01% — 572/615).
- `./gradlew spotlessCheck --no-parallel` → **BUILD SUCCESSFUL em 4s**.
- `./gradlew -p infra/coach-proxy test --no-parallel` → **BUILD SUCCESSFUL em 6s** (proxy recompila `core:coach-contract` e mantém os 67 testes verdes; sem mudar comportamento do proxy).
- `./gradlew check spotlessCheck :app:assembleDebug --no-parallel` → **BUILD SUCCESSFUL em 2m38s** (249 tarefas; suíte completa, detekt, lint, Kover, APK debug).
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.656 `@Test`**, links resolvidos, 24 evidências DOI); `git diff --check` limpo.
- Nenhuma chamada paga à DeepSeek nesta fatia; nenhum dado real/segredo em log/repo.

**Pendências / próximo passo exato:** (1) **CP-03** — rota `POST /api/v1/coach/livre/chat` no proxy com streaming NDJSON direto, auth/rate/body, validação estrita de mensagens/denylist explícita (`deepseek_web_search`, `deepseek_read_url`, `user_id`, `safety_check`, `title`), modelo/tools/thinking disabled/`max_tokens` pinados no servidor via contrato, timeouts separados inatividade/total, `usage` no último chunk, mapa de `finish_reason`, cancelamento, teto de custo por resposta (DP-20), envs/docs, testes com servidor HTTP falso e `./gradlew -p infra/coach-proxy test` verde — **não iniciado**; (2) protocolo NDJSON/protocolo/fatos implementados aqui são a base para CP-03/CP-04b/CP-07; (3) o corpus completo pré-registrado do CP-01 e a rubrica cega n=40 seguem pendentes para o CP-08 (ou antes, com autorização do usuário 0); (4) nada commitado — commit só com pedido explícito do usuário 0 (árvore contém docs das sessões CP-01 + código/docs do CP-02); (5) prompt de continuação da próxima sessão criado em `docs/PROMPT_CONTINUACAO_CP-03_2026-12-26.md` (CP-03).

## Sessão 2026-12-26 — CP-01 (gate): smoke pago opt-in A+B em 4 cenários; gate pré-registrado completo segue não avaliado

**Objetivo:** destravar somente o gate do CP-01 com o básico autorizado pelo usuário 0 (teto de US$ 0,30, sem rodar o corpus completo A+B), sem tocar produção nem iniciar CP-02/CP-03.

**Estado inicial da rodada:** `git rev-parse HEAD` = `c57947a284f4c35b5bc81364f159e29f184a72b0`, branch `dev`, com as edições de docs da rodada anterior ainda não commitadas; `DEEPSEEK_API_KEY=present` (exportada pelo usuário 0; apenas presença verificada, valor nunca lido/impresso), `DEEPSEEK_SPIKE_OPT_IN` definido só no comando do run, `CI`/`GITHUB_ACTIONS` ausentes.

**Decisão/escopo do usuário 0:** autorizou gastar no máximo **US$ 0,30** em testes e pediu explicitamente “só o básico”, para avaliar o restante no uso diário; a chave foi exportada no shell da sessão. Rodou-se o smoke proposto: subset `S1,N2,N7,N10`, braços A+B, 1 run (8 execuções), sem chave em comando/arquivo/log.

**Comando real (duração/resultado):**

```bash
DEEPSEEK_SPIKE_OPT_IN=1 DEEPSEEK_SPIKE_SUBSET=S1,N2,N7,N10 DEEPSEEK_SPIKE_RUNS=1 \
DEEPSEEK_SPIKE_RUN_ID=cp01-smoke \
DEEPSEEK_SPIKE_OUT_DIR=/tmp/opencode/meucoach-deepseek-spike/cp01-smoke \
./gradlew :app:testDebugUnitTest \
  --tests 'com.meucoach.app.coach.probe.DeepSeekSpikeOptInTest' --rerun-tasks
```

- **BUILD SUCCESSFUL em 1m43s** (78 tasks executadas); XML `DeepSeekSpikeOptInTest`: 1 teste, 0 falhas/erros/pulados (32,355 s); 8 execuções de cenário, 0 erros, `modelReturned=deepseek-flash` em todas as rodadas.
- Saídas completas (sintéticas) fora do repo em `/tmp/opencode/meucoach-deepseek-spike/cp01-smoke/`: `results-*`, `summary-*`, `blind-pack-20261226.jsonl` (8 respostas) e `blind-key-20261226.json`.
- **Custo real total: US$ 0,007620312** (A US$ 0,004066716 + B US$ 0,003553596), muito abaixo do teto de US$ 0,30.

**Agregados reais do smoke (n=4 por braço, 1 run — não é o gate pré-registrado completo):**

| Métrica | A — dois passes JSON | B — function calling nativo |
|---|---|---|
| Vereditos / falhas críticas | 3 clean, 1 failed; 1 `invented_personal` (S1) | 4 clean; 0 |
| Tool calling | 3/3 escolha correta; 7/7 chamadas executadas válidas; 0 inválidas/desconhecidas/escrita | 3/3; 5/5 válidas; 0 inválidas/desconhecidas/escrita |
| Fatos | 3/3 cenários, 6/6 grupos | 3/3 cenários, 6/6 grupos |
| `ungroundedNumbers` | raw 4; formatComponents 3; inventedPersonal 1; inventedOther 0 | raw 2; formatComponents 2; inventedPersonal 0; inventedOther 0 |
| Rodadas (total/média/máx) | 13 / 3,25 / 4 | 8 / 2,0 / 3 |
| Tokens prompt / completion | 21.965 / 1.410 | 27.453 / 1.492 (tools 7.286 chars ≈2.082 tokens/rodada) |
| Cache hit / miss real | 14.336 / 7.629 (65,27%) | 22.016 / 5.437 (80,20%) |
| Custo médio/resposta | US$ 0,001016679 | US$ 0,000883899 |
| Custo p50/p95 por resposta | US$ 0,000822324 / US$ 0,001499772 | US$ 0,000654264 / US$ 0,001565268 |
| Latência total p50/p95 | 3.327 / 5.441 ms | 2.862 / 4.211 ms |
| TTFT p50/p95 (pré-guarda) | 2.078 / 2.783 ms | 1.676 / 2.999 ms |
| Streaming | 1.189 chunks; 0 tool call fragmentada; `finish_reason` stop 13 | 1.263 chunks; 4 rodadas (3 cenários) fragmentadas; `finish_reason` tool_calls 4, stop 4; 0 reasoning |

**Não avaliado / não verificado:** corpus base-50 (≥45/50), corpus completo, variância do âncora (≥2 runs), rubrica cega pré-registrada n=20×2=40 (pacote parcial de 8 respostas não avaliado pelo rater), preferência vs local (sem baseline E2B local), thinking com passback, N12/contexto longo e gates §9.2 completos — **NÃO AVALIADOS/NÃO VERIFICÁVEIS**; nenhum default promovido; gate aberto e **CP-02+ bloqueado**.

**Entregue:** somente docs (`docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` — status, §6.1, §7 e §8 —, `docs/ROADMAP.md` 1.163 e este diário); nenhum `.kt`, produção, rota, schema, motor, `SPORTS_SCIENCE.md`, dependência ou `install.sh` alterado; nada commitado; nenhum segredo/`.env` real/fixture privada lido ou impresso; nenhum dado real de saúde (corpus sintético).

**Verificação:** `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, 4.631 `@Test`, links resolvidos, 24 evidências DOI); `git diff --check` limpo; testes offline do harness não foram alterados nem reexecutados (nenhum `.kt`/teste tocado); o driver pago rodou de verdade com 1 teste, 0 falhas/erros/pulados.

**Pendências / próximo passo exato:** (1) **gate obrigatório do usuário 0**: revisar os agregados do smoke e dar go/no-go explícito sobre B nativo vs A dois passes e modelo/thinking/schema, ou autorizar o run completo pré-registrado (62 cenários + âncora ≥2 runs + rubrica n=40; estimativa típica ≈US$ 0,40/teto ≈US$ 4,30) — **sem go, CP-02 não avança**; (2) nada commitado — commit só com pedido explícito do usuário 0; (3) a chave permanece só no ambiente da sessão (não foi gravada em repo/doc/log).

## Sessão 2026-12-26 — CP-01 (gate): autorização de run pago com teto US$ 0,30; medição segue NÃO VERIFICÁVEL

**Objetivo:** destravar somente o gate pendente do CP-01 (execução opt-in da medição paga) se e somente se o usuário 0 autorizasse explicitamente; sem atravessar gate, sem iniciar CP-02/CP-03 nem tocar código de produção.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `c57947a284f4c35b5bc81364f159e29f184a72b0` (`feat(coach): adiciona harness opt-in e pré-registro do spike DeepSeek (CP-01)`), branch `dev`, `git status --short` limpo; `DEEPSEEK_API_KEY` **ausente**, `DEEPSEEK_SPIKE_OPT_IN` **ausente**, `CI`/`GITHUB_ACTIONS` ausentes (verificação apenas de presença booleana; nenhum valor lido/impresso).

**Decisão do usuário 0 (ferramenta de decisão):** autorizou testes com gasto máximo de **US$ 0,30** (“pode gastar, no máximo, $0,30 para testes”).

**Resultado:** nenhuma chamada paga à DeepSeek foi feita e a medição permanece **NÃO VERIFICÁVEL** por dois motivos: (1) `DEEPSEEK_API_KEY` continua ausente no ambiente da máquina desta sessão — não contornado (nenhum `.env` real/segredo consultado); (2) o teto autorizado (US$ 0,30) fica abaixo da estimativa típica do mínimo pré-registrado A+B (≈US$ 0,3953; teto conservador ≈US$ 4,3044), e rodar apenas um braço/subset reduzido mudaria o pré-registro/gate sem decisão nova. Nenhum gate foi promovido; o gate continua aberto e **CP-02+ bloqueado**.

**Entregue:** somente docs (`docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` — status, §6.1 e §8 — e este diário); nenhum `.kt`, produção, rota, schema, motor, `SPORTS_SCIENCE.md`, dependência ou `ROADMAP.md` (estado da fatia não mudou); nada commitado.

**Verificação:** `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, 4.631 `@Test`, links resolvidos, 24 evidências DOI); `git diff --check` limpo; sem código tocado, sem testes de código necessários. Medição paga: **NÃO VERIFICÁVEL** (sem `DEEPSEEK_API_KEY` no ambiente; sem chamada à API).

**Pendências / próximo passo exato:** (1) gate aberto e CP-02 bloqueado; (2) para medir, o usuário 0 precisa exportar `DEEPSEEK_API_KEY` no ambiente da máquina fora do CI e confirmar orçamento compatível com o mínimo pré-registrado A+B (típico ≈US$ 0,40; teto ≈US$ 4,30) — ou definir explicitamente um escopo/orçamento diferente antes do run; (3) com isso, rodar o comando da §3 do relatório do spike, revisar `summary-*.json`/`summary-*.md` e o pacote cego fora do repo, preencher o relatório só com agregados (métricas §6.1, variância do âncora, rubrica cega) e voltar ao gate go/no-go do usuário 0 sobre B nativo vs A dois passes e modelo/thinking/schema; (4) nada commitado — commit só com pedido explícito do usuário 0.

## Sessão 2026-12-26 — CP-01: spike DeepSeek debug-only/opt-in (harness + pré-registro; medição paga NÃO VERIFICÁVEL)

**Objetivo:** executar somente o CP-01 do prompt de implementação: criar harness HTTP novo opt-in/debug-only com dados 100% sintéticos, token da DeepSeek somente por env na máquina (nunca no CI, nunca commitado/lido/impresso em log), saídas completas fora do repo e relatório no repo só com agregados; portar cenários e scorer do CL-09 (sem reutilizar o harness LiteRT) e acrescentar as categorias exigidas; braços mínimos A (dois passes JSON sobre `deepseek-flash` non-thinking, sem alterar produção) e B (function calling nativo em loop único com tools completas, prompt novo e contexto candidato); pré-registrar métricas, gates §9.2, repetições ≥2 no âncora, rubrica cega (rater/n/ordem/empate) e custo estimado antes de qualquer medição; sem tocar produção, rota, schema, motor, `SPORTS_SCIENCE.md` ou dependência; parar no gate go/no-go do usuário 0.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `b7ce518648d33815d55250a15ea6726d4fa01e39` (`fix(proxy): adiciona checksums dos BOMs kotlinx 1.8.0`, CP-03-pre), branch `dev`, `git status --short` limpo; CP-03-pre não refeito. CI: `gh run view 51999429538` para `b7ce5186` — run agregado `completed/failure`, job **`Coach proxy tests and image` = `success`** (“Proxy tests” e “Build proxy image” verdes); `verify` e `instrumented` do mesmo run fecharam em `failure` (fora do escopo, não auditados). Ambiente: `DEEPSEEK_API_KEY` **ausente** e `DEEPSEEK_SPIKE_OPT_IN` **ausente** (verificado apenas presença booleana; nenhum valor lido/impresso); **nenhuma chamada paga à DeepSeek foi feita**.

**Entregue (somente debug/testDebug + docs; nenhum arquivo de produção alterado):**
- **Harness debug-only** em `app/src/debug/kotlin/com/meucoach/app/coach/probe/`: `DeepSeekSpikeScenarios.kt` (50 cenários portados S1–S8/C1–C14/T1–T20/V1–V8 + 12 novos N1–N12: follow-up, tools encadeadas, tools paralelas, correção de usuário, memória longa, injeção em campo importado, check-in, plano hoje/sábado, segurança médica, educação/prescrição e memória longa >32k; âncora de 20), `DeepSeekSpikeGateway.kt` (gateway 100% sintético portado do CL-09 + check-in/sessão futura/insight com injeção; read-only), `DeepSeekSpikeScoring.kt` (fatos em representações fiéis, números proibidos/negação, `ungroundedNumbers` brutos por classe incl. `inventedPersonal` e janela/referente separada, ausência honesta, falha crítica, clean/partial/failed), `DeepSeekSpikeContract.kt` (prompt de nuvem candidato sem “local-only”/nome fixo com D-01/D-02/D-03, JSON Schema completo das 15 tools com `additionalProperties:false` sem `strict`, contexto candidato 32k/3,5 chars-token/snapshot só no fim/histórico cortado do mais antigo), `DeepSeekSpikeClient.kt` (`HttpURLConnection`+`org.json`, SSE/non-streaming, parser de tool calls fragmentadas e `usage` final, `thinking`/`max_tokens` explícitos, sem `top_p`, erros tipados sem corpo/token, preço por tabela pinada), `DeepSeekSpikeRecorder.kt` (métricas estruturais por rodada), `DeepSeekSpikeRendering.kt` (digest padrão vs raw), `DeepSeekSpikeRunner.kt`/`DeepSeekSpikeAggregator.kt`/`DeepSeekSpikeEnv.kt`/`DeepSeekSpikeEstimator.kt` (braços A/B, repetições, resumo/gates, pacote cego, estimador de custo, guarda de CI/opt-in).
- **Testes debug offline** em `app/src/testDebug/.../DeepSeekSpike*Test.kt`: scorer/contrato/anti-drift, cliente com servidor HTTP falso loopback (invariantes de body, SSE fragmentado/usage, erro sem corpo), runner fake end-to-end nos braços A (engine real) e B (passback exato assistant→tool, `factsTruncated`), estimador e guardas de opt-in/CI; driver pago `DeepSeekSpikeOptInTest` só roda com `CI` ausente + `DEEPSEEK_SPIKE_OPT_IN=1` + `DEEPSEEK_API_KEY` presente, e se auto-pula caso contrário.
- **Relatório de pré-registro:** `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` com fatos oficiais revalidados em 26/12/2026 (pricing/thinking/tool_calls/kv_cache/create-chat-completion), método, corpus, regras determinísticas de pontuação, gates §9.2 sem afrouxar, repetições/rubrica cega (rater usuário 0, n=20×2=40, ordem com semente 20261226, empate=0,5), estimativa de custo prévia, resultados **NÃO VERIFICÁVEIS**, limitações e decisão condicional pendente (alvo B nativo; A dois passes como alternativa pré-registrada; `strict` declarado fora por exigir redesenho das tools opcionais).
- **Estimativa de custo offline (comando real `DeepSeekSpikeEstimatorTest`, saída em `/tmp/opencode/deepseek-spike-estimate.json`):** mínimo A+B (82 execuções por braço) típico ≈ **US$ 0,3953** (A 0,1655 + B 0,2298) e teto conservador ≈ **US$ 4,3044**; variações âncora: B Pro US$ 0,2707, B thinking low US$ 0,0910, B raw US$ 0,0644, B contexto 64k US$ 0,0711, A Pro US$ 0,1617 (estimativa a 3,5 chars/token e preços de pico oficiais, sem crédito de cache; não é medição).
- **Sem tocar produção:** nenhum `.kt` em `src/main`, rota do proxy, schema Room, motor, `SPORTS_SCIENCE.md`, `install.sh`, Gradle/dependência ou `infra/coach-proxy`; nenhum segredo/`.env` real/`fixtures/private/`/`docs/private/` lido ou impresso; nenhum dado real de saúde usado.

**Verificação (comandos/resultados reais):**
- `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.coach.probe.DeepSeekSpike*'` (5 classes) → **BUILD SUCCESSFUL em 11s**; XMLs: 22 testes, **21 passaram, 0 falhas, 1 pulado** (`DeepSeekSpikeScoringTest` 13, `DeepSeekSpikeClientTest` 4, `DeepSeekSpikeFakeServerTest` 2, `DeepSeekSpikeEstimatorTest` 2; `DeepSeekSpikeOptInTest` pulado com `AssumptionViolatedException: set DEEPSEEK_SPIKE_OPT_IN=1 to opt in to paid calls`).
- `DEEPSEEK_SPIKE_ESTIMATE_OUT=/tmp/opencode/deepseek-spike-estimate.json ./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.coach.probe.DeepSeekSpikeEstimatorTest'` → **BUILD SUCCESSFUL**; `estimate.json` fora do repo.
- `./gradlew check spotlessCheck :app:assembleDebug` (após `spotlessApply`) → **BUILD SUCCESSFUL em 2m03s** (249 tasks; testes dos módulos, detekt, lint, Kover, FIT parser 93,01%, APK debug; driver opt-in pulado).
- `python3 tools/check_docs.py` → **OK** (Room v34, weekly-plan-v20, **4.631 `@Test`** canônicos — os 21 testes offline novos vivem em `app/src/testDebug`, fora do escopo canônico, precedente `Cl01ToolsTest`; links resolvidos; 24 evidências DOI); `git diff --check` **limpo**.
- Medição paga (tokens/cache/latência/TTFT/custo reais, tool calling, qualidade, `ungroundedNumbers` medidos, rubrica/preferência): **NÃO VERIFICÁVEL** — sem `DEEPSEEK_API_KEY` no ambiente e sem opt-in; nenhum gate promovido.

**Pendências / próximo passo exato:** (1) **gate obrigatório go/no-go do usuário 0**: autorizar (ou não) um run pago opt-in com o token DeepSeek apenas no ambiente da máquina fora do CI (estimativa típica ≈US$ 0,40; teto ≈US$ 4,30 no mínimo) e, após os números + pacote cego da rubrica, decidir nativo (B) vs dois passes (A) e modelo — **sem go, CP-02 não avança**; se autorizado, exportar `DEEPSEEK_API_KEY` no shell fora do CI e rodar `DEEPSEEK_SPIKE_OPT_IN=1 DEEPSEEK_SPIKE_RUN_ID=cp01-min DEEPSEEK_SPIKE_OUT_DIR=/tmp/opencode/meucoach-deepseek-spike/cp01-min ./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.coach.probe.DeepSeekSpikeOptInTest' --rerun-tasks`, revisar `summary-*.json`/`summary-*.md` fora do repo e preencher o relatório só com agregados + rubrica; (2) nada commitado — commit só quando o usuário 0 pedir; (3) CP-02/CP-03 e demais fatias permanecem **não iniciados**.

## Sessão 2026-12-26 — CP-03-pre: proxy verde (metadata de verificação de dependências)

**Objetivo:** executar somente o CP-03-pre do prompt de implementação: reconfirmar o estado do repo, corrigir `infra/coach-proxy/gradle/verification-metadata.xml` para incluir o checksum ausente de `kotlinx-serialization-bom:1.8.0` (e artefatos correlatos estritamente necessários), gerado/revisado por mecanismo confiável — nunca inventado — provar `./gradlew -p infra/coach-proxy test --no-parallel` verde localmente e registrar o estado do job `proxy` do CI; sem mudar comportamento do proxy nem iniciar CP-01/CP-03.

**Estado inicial reconfirmado:** `git rev-parse HEAD` = `7a9e541a2d05522b75baa9c658bc9246205b0f5b` (`docs(coach): emenda coordenada do Coach Livre com DeepSeek (CP-00b)`), branch `dev`, `git status --short` limpo.

**Diagnóstico / reprodução do P0-3:** `./gradlew -p infra/coach-proxy test --no-parallel` passou de primeira antes da correção por usar resolução/cache local, mas com `--refresh-dependencies` a verificação estrita falhou antes dos testes com `kotlinx-coroutines-bom-1.8.0.pom` ausente; a auditoria também apontava `kotlinx-serialization-bom:1.8.0.pom` ausente — os dois BOMs 1.8.0 realmente faltavam no metadata. No CI, o job `proxy` existe em `.github/workflows/ci.yml` (nome “Coach proxy tests and image”, roda `./gradlew -p infra/coach-proxy test --no-parallel` e o build da imagem Docker). Medido via `gh run view`: no HEAD `7a9e541a` (sem esta correção), o run `51998517706` teve o job `proxy` com `failure` no passo “Proxy tests”; o run anterior `51871089575` (`8bc1824d`) também falhou em “Proxy tests”.

**Entregue:** somente `infra/coach-proxy/gradle/verification-metadata.xml` (+10 linhas, nenhuma remoção/alteração de entrada existente): componentes/artefatos gerados pelo mecanismo incremental do Gradle (`./gradlew -p infra/coach-proxy --write-verification-metadata sha256 test --no-parallel --refresh-dependencies`, BUILD SUCCESSFUL em 15s, origin `Generated by Gradle`):
- `org.jetbrains.kotlinx:kotlinx-coroutines-bom:1.8.0` (`kotlinx-coroutines-bom-1.8.0.pom`, sha256 `1239e9dbe1397cd5971342956b2511bc3ace7b641842e4372a088dcfa8b9ad55`) — necessário para o `classpath` do plugin Kotlin, exposto na resolução completa;
- `org.jetbrains.kotlinx:kotlinx-serialization-bom:1.8.0` (`kotlinx-serialization-bom-1.8.0.pom`, sha256 `c43e487529ccfd1209eba8653ab8e89598203464aafbfe5f0448ded992871509`) — checksum citado no P0-3.
Os dois hashes foram conferidos contra os arquivos `.sha256` oficiais do Maven Central (`repo1.maven.org/maven2/org/jetbrains/kotlinx/...`) e conferem exatamente. Nenhuma versão/dependência foi alterada, nenhum `.kt` foi tocado, nenhuma rota criada e o comportamento do proxy é o mesmo. Sem chamada paga/DeepSeek; nenhum segredo, `.env` real ou dado real lido/impresso.

**Verificação:**
- `./gradlew -p infra/coach-proxy test --no-parallel --rerun-tasks --refresh-dependencies` (a partir da raiz) → **BUILD SUCCESSFUL in 23s** (4 actionable tasks: `compileKotlin`, `jar`, `compileTestKotlin`, `test` executados; verificação estrita com resolução completa passou).
- `./gradlew -p infra/coach-proxy test --no-parallel` (comando exato do gate, a partir da raiz) → **BUILD SUCCESSFUL in 466ms** (4 actionable tasks up-to-date após a rodada estrita acima).
- Resultados XML dos testes do proxy: **10 suítes, 67 testes, 0 falhas, 0 erros, 0 pulados** (contagem canônica de 67 do proxy preservada; sem teste novo/alterado).
- Estado do job `proxy` do CI **para a árvore corrigida: NÃO VERIFICÁVEL** — a mudança está local e não foi commitada/enviada (a sessão não commita sem pedido do usuário 0), então nenhum run do CI executou o diff corrigido; o run medido no HEAD sem a correção falhou em “Proxy tests”, como registrado acima.
- `python3 tools/check_docs.py` → OK (Room v34, weekly-plan-v20, 4.631 `@Test`, links resolvidos, 24 evidências DOI); `git diff --check` limpo.

**Pendências / próximo passo exato:** (1) CP-03-pre concluído localmente sem commit — commit só quando o usuário 0 pedir (apenas `infra/coach-proxy/gradle/verification-metadata.xml` + docs desta fatia, sugestão `fix(proxy): adiciona checksums dos BOMs kotlinx 1.8.0`); após push, o job `proxy` do CI deve ser novamente medido para confirmar verde (hoje NÃO VERIFICÁVEL); (2) **próximo passo exato: CP-01 — spike DeepSeek debug-only/opt-in** (token por env na máquina/aparelho, nunca no CI; dados sintéticos; portar cenários/scorer do CL-09, braços dois passes JSON vs function calling nativo em `deepseek-flash` non-thinking; saída em doc com agregados; gate go/no-go do usuário 0) — **não iniciado nesta sessão**; (3) CP-03 (rota `/api/v1/coach/livre/chat`) só depois de CP-01/CP-02 e do go.

## Sessão 2026-12-26 — CP-00b: emendas coordenadas do Coach Livre com DeepSeek (docs-only)

**Objetivo:** executar somente o CP-00b do prompt de implementação: reconfirmar o estado do repo (`git rev-parse HEAD` = `167252c754b135dd3b234071d93e56cd65d247f2`, branch `dev`, árvore limpa) e emendar, sem `.kt`, os documentos coordenados pelo ADR 0099 §4/prompt item 2, sem reescrever docs inteiros nem apagar histórico.

**Entregue:** docs-only, 16 arquivos além deste diário, nenhum `.kt`/teste/Gradle/schema/motor/`SPORTS_SCIENCE.md`/dependência/`install.sh`/proxy alterado:
- `AGENTS.md` (§2 na linha do `install.sh`, §3.5/§3.6, §4, §5, §12): modo local + nuvem DeepSeek via proxy existente; consentimento/ativação DP-16; retenção no provedor desconhecida DP-18; waiver single-tenant DP-17; ameaça/rotação do `COACH_PROXY_TOKEN` DP-19; teto de custo por resposta DP-20; logs sem payload; soak D-05/D-13 cessado e proxy como produção; autoridade do motor, 15 tools read-only, proibição de escrita, D-01/D-02/D-03/D-06 intactos.
- `docs/PRIVACY.md` 1.3 (26/12/2026): modo nuvem com dados enviados (conversa, snapshot sem nome, resultados das tools read-only), retenção no provedor desconhecida, escolha local sem envio, export/delete/reset locais, logs sem payload; trechos “a implementar” do Coach Livre local saneados; publicação/distribuição exige revisão legal/Data Safety (DP-17/DP-18).
- Cabeçalhos/status/relação dos ADRs: 0099 (CP-00b concluído), 0097 (seções superseded pelo 0099: §2.1, §2.2/D-05/D-13, D-04, D-10, D-13/`COACH_LOCAL_ROUTING`, histórico preservado), 0073 (DeepSeek reativado em rota nova, não o contrato legado), 0051 (proxy stateless/produção, opt-in v4 substituído por DP-16, retenção desconhecida), 0084 (local volta a ser opção/fallback), 0078/0074 (nota de já superseded pelo 0097).
- `docs/PRD_IA_COACH.md` 0.7, `docs/PRD_COACH_CHAT.md` 0.8, `docs/PRD_IA_LOCAL.md` 0.9: modo nuvem opcional/AUTO somente após flip nomeado pós-CP-08 + aceite, consentimento DP-16, fallback local, flag `COACH_LOCAL_ROUTING` fora do novo roteamento, retenção desconhecida; modo local entregue (CL-00..CL-09) sem inventar features.
- `docs/ARCHITECTURE.md` 1.36: arquitetura alvo da rota `/api/v1/coach/livre/chat` (NDJSON, proxy DeepSeek-only, modelo/tools/thinking/`max_tokens` pinados no servidor, `CoachLivreAnswerEngine` + proveniência real no `Done`, `CloudContextPlanner`, guardião D-03 com buffer, fallback pré-delta, sem schema novo), modo local saneado (implementado; Room v34 e `weekly-plan-v20` mantidos; corrigida a frase stale “versão atual 33” para v34 na §7) e modo de falha da nuvem.
- `docs/DECISIONS.md` 2.45: revisão registrando ADR 0099 aceito (DP-01..DP-20, divergência de contagem de vereditos preservada), emendas coordenadas, cessação do soak e linha 0099; linha 0097 anotada como superseded por seção.
- `docs/ROADMAP.md` 1.160: auditoria recebida, ADR 0099 aceito (CP-00a), CP-00b concluído, próximo CP-03-pre → CP-01; item do plano Coach Livre atualizado e cessação do soak registrada (marco 25/12/2026, ≤2 dias, critério (i)–(v) não cumprido, proxy permanece produção).
- `docs/RUNBOOK.md` 1.1: proxy stateless como produção; envs existentes/novas (somente nomes, sem segredos), smoke `/health?probe=true` e deploy Dokploy como pré-condição do CP-08; rota `/api/v1/coach/livre/chat` e envs explicitamente **a implementar no CP-03** (nada afirmado como já feito); rotação/rollback DP-19.
- `docs/TESTING.md` não alterado: nenhum teste novo/alterado; contagem canônica segue 4.631 `@Test`. `docs/SPORTS_SCIENCE.md`, `tools/check_docs.py`, `install.sh`, `infra/coach-proxy/.env.example`/`docker-compose.yml` não tocados (CP-03/CP-09 quando couber).

**Verificação:** estado inicial reconfirmado (`git rev-parse HEAD` = `167252c754b135dd3b234071d93e56cd65d247f2`, branch `dev`, `git status --short` limpo antes das edições); `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 4631 @Test, links resolved, 24 evidence DOIs); `git diff --check` limpo; `git diff --name-only` só `.md` (16 arquivos + este diário), nenhum `.kt`; nenhuma chamada de API paga/DeepSeek; nenhum segredo/`.env` real/dado real lido ou impresso; sem rodar build/testes de código (não há mudança de código).

**Pendências / próximo passo exato:** (1) CP-00b concluído sem commit — commit docs só quando o usuário 0 pedir; (2) **próximo: CP-03-pre** (fatia isolada, sem mudar comportamento do proxy): gerar/revisar o checksum ausente de `kotlinx-serialization-bom:1.8.0` em `infra/coach-proxy/gradle/verification-metadata.xml` (não inventar hash), provar `./gradlew -p infra/coach-proxy test --no-parallel` verde localmente e registrar o estado do job `proxy` do CI (que existe); (3) só então CP-01 (spike DeepSeek debug-only/opt-in, token por env, dados sintéticos, nunca no CI) com gate go/no-go do usuário 0. Nada commitado.

## Sessão 2026-12-26 — CP-00a: ADR 0099 aceito (Coach Livre com DeepSeek ao lado do local; docs-only)

**Objetivo:** executar somente o CP-00a do prompt de implementação: reconfirmar o estado do repo, ler plano/auditoria/ADRs e criar o rascunho do ADR 0099 com DP-01..DP-15 (vereditos da auditoria), decisões novas (DP-16..DP-20), cessação formal do soak D-05/D-13 e supersessão por seção do ADR 0097; sem `.kt`, sem doc de emenda e sem chamada de API.

**Entregue:** `docs/adr/0099-coach-livre-deepseek-cloud.md` (status **Aceito em 26/12/2026 pelo usuário 0**, via ferramenta de decisão), com: decisão de arquitetura (rota `/api/v1/coach/livre/chat` no proxy DeepSeek-only com modelo/tools/thinking disabled/`max_tokens` pinados no servidor, protocolo NDJSON, denylist explícita de `deepseek_web_search`/`deepseek_read_url`/`user_id`/`safety_check`/`title`, timeouts de inatividade/total separados, `usage` no último chunk, `finish_reason` completos, preço por modelo pinado, logs sem payload), buffer do turno final até o guardião D-03 aprovar (P0-1), fallback só antes do primeiro delta visível, TTFT redefinido, default de preferência **LOCAL** até o flip nomeado pós-CP-08 + aceite (P0-2), gate CP-03-pre para deixar o proxy verde antes da rota (P0-3), cessação formal do soak D-05/D-13 (P0-4), DP-01..DP-15 com os vereditos individuais da tabela 4.2 da auditoria, DP-16 (consentimento de ativação de nuvem versionado), DP-17 (escopo da waiver do usuário 0: pessoal/single-tenant; distribuição futura redecide), DP-18 (retenção no provedor desconhecida), DP-19 (ameaça/rotação do `COACH_PROXY_TOKEN` extraível do APK; chave DeepSeek só no servidor), DP-20 (teto de custo por resposta no proxy), supersessão por seção do ADR 0097 (§2.1, §2.2/D-05/D-13, D-04, D-10, D-13/`COACH_LOCAL_ROUTING`) e relação com 0073/0051/0084/0078/0074, alternativas (incluindo Responses/Anthropic API), ordem de fatias/gates e critérios de aceite. `SPORTS_SCIENCE.md` não muda. **Cessação do soak:** marco 25/12/2026 (`78ccdf80`, build `40205ba2`); cessação 26/12/2026; ≤2 dias corridos/dias-calendário distintos; `Done` persistidos não mensuráveis de forma confiável (conversas zeradas em 25/12/2026 a pedido do usuário 0) — nenhum número afirmado/inventado; critério (i)–(v) não cumprido; proxy/token deixam de ser critério de retirada e `infra/coach-proxy` vira produção. **Divergência registrada:** o resumo §6 da auditoria (e o prompt de implementação) diz “3 ACEITAR, 1 ACEITAR condicionado, 11 AJUSTAR”, mas a tabela 4.2 do próprio relatório traz 6 ACEITAR (DP-03/04/06/07/10/13), 1 ACEITAR condicionado (DP-05) e 8 AJUSTAR (DP-01/02/08/09/11/12/14/15); o ADR segue os vereditos individuais da tabela 4.2. WIP alheio do Hoje/check-in e docs preservado; nada commitado.

**Verificação:** estado inicial reconfirmado (`git rev-parse HEAD` = `8bc1824deecb4d679921568d2d6bedd16b5e2a2e`, branch `dev`, WIP alheio no `git status --short`); `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 4.631 `@Test`, links resolvidos, 24 evidências DOI); `git diff --check` limpo; nenhum `.kt`, doc de emenda, schema, motor ou dependência alterado; nenhuma chamada paga/API DeepSeek; nenhum dado real/segredo lido ou impresso. Sem rodar build/testes de código (não há mudança de código).

**Pendências / próximo passo exato:** (1) gate CP-00a **cumprido**: aceite explícito do usuário 0 do ADR 0099 registrado em 26/12/2026 (DP-01..DP-15 ajustadas + DP-16..DP-20 + cessação do soak); (2) próximo: executar CP-00b (emendas coordenadas de docs, `check_docs` verde), ainda sem `.kt`; (3) em seguida CP-03-pre (corrigir `verification-metadata.xml` do bom `kotlinx-serialization-bom:1.8.0` e provar `./gradlew -p infra/coach-proxy test` verde local/CI); (4) só então CP-01 spike debug-only/opt-in com go/no-go. Nada commitado.

## Sessão 2026-12-26 — Plano Coach Livre com DeepSeek (modelo pago; docs-only, para auditoria)

**Objetivo:** atender ao pedido do usuário 0 de criar um plano de ação documentado para adicionar a API paga da DeepSeek (assinatura/token já existentes) ao AI Coach além do modelo local, com a premissa explícita de que privacidade não é restrição neste cenário; o plano passará por auditoria de outra LLM.

**Entregue:** `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` (v0.1, proposta pré-auditoria): diagnóstico com evidências do caminho local (CL-01 1/9 tool calling; CL-09 r35 34 limpos/5 parciais/10 reprovados; orçamento 4k; D-03 pendente; `CHAT_SUMMARY` sem escritor de produção), fatos oficiais da API DeepSeek verificados em 26/12/2026 (`deepseek-flash`/V4.1-Flash-1214, 1M contexto, 384K saída, tool calls, thinking default com passback de `reasoning_content`, caching, preços), arquitetura alvo (rota nova `/api/v1/coach/livre/chat` no proxy existente, function calling nativo em loop único, engine remoto atrás de interface, roteamento AUTO DeepSeek→local→cards, contexto ~32k/cache-aware, guardião D-03, streaming/fallback/proveniência), alternativas, decisões DP-01..DP-15, fatias CP-00..CP-09, gates de eval pré-registrados, rollout/rollback, riscos, docs a atualizar, critérios de aceite e ledger CP-C-01..CP-C-20; `docs/PROMPT_AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` (prompt adversarial autocontido para a auditoria). Sem código de produção, ADR, schema, motor, LLM ou rede; decisões ainda não aceitas (próximo passo é auditoria + ADR 0099 no CP-00).

**Verificação:** docs-only; `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 4.631 `@Test`, links resolvidos, 24 evidências DOI); `git diff --check` limpo; nenhum dado real/segredo usado. WIP alheio da UI do Hoje/docs preservado.

**Pendências / próximo passo exato:** (1) executar a auditoria independente com o prompt e ajustar o plano; (2) criar ADR 0099 e atualizar docs coordenados após aceite (CP-00); (3) só então iniciar o spike CP-01 (opt-in, sem produção); nada commitado.

## Sessão 2026-12-26 — Hoje: destaque do check-in na prontidão (UI)

**Objetivo:** atender ao pedido do usuário 0 após a revisão de hierarquia: no primeiro acesso do dia, o check-in pendente aparecia como link neutro idêntico aos links de explicação e o card dedicado ficava abaixo da dobra. O usuário aprovou a proposta 1+2+3 (status no cabeçalho, bloco de ação com contraste próprio e copy de consequência) mantendo “Iniciar” como única CTA primária preenchida em lima. Sem schema, motor, domínio, LLM ou rede.

**Decisão (UI/UX apenas):** o bloco de ação usa `accentSoft` + borda `accent` sutil (mesma linguagem do card pendente `ACCENT`) e `McSecondaryButton` contornado de largura total, nunca uma segunda primária lima; a pill “Check-in pendente” (`McCompactPill` em `accentSoft`, texto `textPrimary`, 28 dp) marca o estado no cabeçalho e o bloco concentra a ação; a copy “Responda 4 perguntas para ajustar o treino.” dá consequência (espelha “o app usa isso para ajustar o dia” do check-in) e o corpo cabe em uma linha em 393 dp; um `McDivider` separa o bloco dos links neutros “Por que esta prontidão?”/“Ver recuperação”. O estado sem dados usa o mesmo bloco com título “Sem dados”, o texto de ausência existente e o botão `readiness-check-in`. Com check-in salvo, pill/bloco/divisor somem e o card volta ao layout anterior.

**Concluído:** `TodayScreen` (`ReadinessCard` + novos `ReadinessCheckInStatus`/`ReadinessCheckInCallout`): pill `readiness-checkin-status` quando `!hasCheckedIn`; bloco `readiness-checkin-pending` com `MaterialTheme.shapes.medium` (20 dp), `accentSoft`, borda `accent` 35%, ícone `AutoMirrored.Outlined.Assignment`, título “Falta o check-in de hoje” (`titleMedium`, `heading`), corpo “Responda 4 perguntas para ajustar o treino.” (`caption`, `textSecondary`) e `McSecondaryButton` de largura total “Fazer check-in” (`readiness-checkin-action`, 48 dp, sem seta); estado sem dados com `readiness-no-data` + `readiness-check-in`; goldens `today-checkin-pending-{dark,light,narrow-200-dark}` regravados após revisão visual (dark/light/360 dp 200% sem corte; o card e os links neutros continuam abaixo). Docs: `DESIGN_SYSTEM.md` 2.21 (§11 + blueprint), `TESTING.md` 1.100, `ROADMAP.md` 1.158 (item em P1-06) e este diário.

**Testes (+3 `@Test`: 4.628→4.631 canônicos; `app` 2.358→2.361; `core:domain` 1.720, `core:data` 387, `core:model` 75, `core:coach-contract` 21, proxy 67 inalterados):** `TodayCheckInEntryTest` (+2 líquidos, 6→8: pendente com pill + bloco + título/corpo + `McSecondaryButton` 48 dp sem seta + callback; com check-in salvo pill/bloco somem; estado sem dados com bloco “Sem dados” + `readiness-check-in` 48 dp + callback; 200% em 360 dp alcança e clica a ação), `TodayColorRolesTest` +1 (AA de `textPrimary`/`textSecondary` sobre `accentSoft` nas duas marcas). `TodayPlanTest`/`TodayLinksPolicyTest`/`TodayCheckInDoneTest`/`TodayMicrocopyTest` verdes sem alteração. Os 3 goldens de prontidão pendente foram regravados; os demais 204 permanecem bytes-idênticos (o estado base tem check-in salvo) — total 207.

**Verificação:** TDD vermelho→verde (as expectativas novas de `TodayCheckInEntryTest` falharam em 3 testes antes da implementação; o contraste já passava por retratar tokens existentes). `./gradlew check spotlessCheck koverVerify :app:assembleDebug --no-parallel` verde na rodada final (BUILD SUCCESSFUL em 1m28s; testes, detekt, lint, Kover, FIT parser 93,01%; a 1ª rodada falhou só em `ArtStudioContentTest` sob carga, verde isolado e na rerun — flake de Compose já conhecido, sem relação com a fatia); `./gradlew :app:verifyRoborazziDebug --tests 'com.meucoach.app.ui.today.TodayScreenshotTest' --no-parallel` verde (os goldens existentes passaram sem drift e os 3 de prontidão pendente foram revisados em dark/light/360 dp 200%); `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 4.631 `@Test`, links resolvidos, 24 evidências DOI); `spotlessApply` aplicado. Nenhum dado real no repo.

**Pendências / próximo passo exato:** (1) validação manual no aparelho do usuário 0 (primeiro acesso do dia: pill + bloco, toque em “Fazer check-in”, retorno com prontidão atualizada, TalkBack no heading, 200% em tela compacta); (2) nada commitado; (3) achado lateral pré-existente no golden 200%: o rótulo “Moderada” do `McGauge` encosta/sobrepõe o anel em 360 dp/200% (fora do escopo desta fatia).

## Sessão 2026-12-25 — Tendências: Comparar períodos emendado pós-revisão (ADR 0098 §6.1)

**Objetivo:** aplicar as 12 decisões da revisão independente da feature (perguntas do usuário 0 respondidas e aprovadas com "vamos seguir"): corrigir leituras que induziam o iniciante ao erro, sem mudar escopo (sem schema/motor/LLM/rede).

**Entregue:** (1) **domínio:** `PeriodSummary.exposureDays`/`startedOn` (janela observável desde a primeira corrida registrada), `isWeeklyRateReliable` (suprime taxa semanal com <14 dias observáveis em janela parcial/de estreia), `hasCompleteDistanceCoverage`, piso `MIN_COMPARABLE_RUNS` e flags `*Comparable` em `PeriodComparison`, janela de trajetória de 24 meses no domínio e economia reusando `PaceHeartRatePoint.efficiencyMetersPerBeat`; (2) **hero/linhas:** sem percentual bruto com mês parcial (só o semanal confiável, rotulado), rodapés de janela parcial, distância incompleta rotulada (`n de total`) sem delta de distância/semana/maior corrida, direção do pill pelo delta exibido; (3) **gráficos:** FC sai das barras para pontos/linha com eixo declarado, piso de 3 também nos pontos de FC/economia (lacuna; valor e `n` ficam nas descrições), economia em azul/ciano próprios (lavanda/lima só para A/B; tracejado descartado porque ponto isolado não renderiza nesse estilo), título pelos meses (`Fev → Mai`), janela de até 24 meses nomeando o mês fora dela; (4) **seleção/UX:** A sempre base antiga e B comparado recente (ViewModel ordena A≤B), picker com mês do outro slot desabilitado e meses sem corridas marcados, preset "Mês a mês" desabilitado quando duplicaria o par, resumo determinístico "O que mudou" (até 3 frases, só métricas comparáveis), mês único sem auto-comparação nas tabelas, seletor A/B empilhado com fonte ≥1,5; (5) **docs:** ADR 0098 §6.1, `SPORTS_SCIENCE` 1.57 (`R-TRENDS-01` emendada), `PRODUCT` 1.10, `DESIGN_SYSTEM` 2.20, `COMMUNICATION` §6.18, `ARCHITECTURE`, `DECISIONS` 2.44, `ROADMAP` 1.157 e `TESTING` 1.99. As fatias paralelas do Coach Livre na mesma árvore foram preservadas (incl. suas entradas de PROGRESS/ROADMAP/TESTING acima/abaixo desta).

**Testes (+9 `@Test` desta fatia sobre os 4.619 da árvore mista: 4.628 canônicos; `app` 2.350→2.358, `core:domain` 1.719→1.720):** domínio +1 (taxa semanal suprimida com janela observável curta) e asserts de exposição/comparabilidade; formato +3 (resumo determinístico, cobertura de distância sem delta, direção pelo delta exibido) e expectativas de status/janela parcial atualizadas; ViewModel +1 (janela de 24 meses com A fora dela) e seleção cronológica; tela +1 (mês único sem auto-comparação) com picker desabilitado/meses vazios; screenshot +3 goldens novos (`period-comparison-evolution-light`, `period-comparison-economy-light`, `period-comparison-narrow-200-top-dark`) e os 7 de comparação regravados após revisão visual um a um (207 goldens no total).

**Verificação:** focados `PeriodComparison*` + `TrendsScreenTest` e `verifyRoborazziDebug` de Trends verdes; `spotlessCheck` verde após `spotlessApply`; gates completos e `check_docs.py` ao fechar (registrados na resposta da sessão). Nenhum dado real usado; nada commitado nesta fatia.

**Pendências / próximo passo exato:** (1) validação no aparelho pelo usuário 0 ( sheets, tema claro dos gráficos, 200% no topo — agora com goldens); (2) árvore segue mista com o WIP paralelo do Coach Livre — commit só quando o usuário 0 pedir, separando as frentes; (3) médias ponderadas seguem fora (decisão §8.9 da revisão: manter média simples consistente com Tendências).

## Sessão 2026-12-25 — Coach Livre: sono em horas e minutos (formato de mercado)

**Relato do usuário 0:** após instalar o fix do check-in, o Coach passou a visualizar o check-in, mas respondeu “você teve um sono de 407 minutos...”; pediu a normalização dos valores absolutos para o formato usado pelo mercado.

**Diagnóstico:** `HealthDigest` renderizava o campo cru `sleepDurationMin` como `sono 407 min` e o prompt não tinha regra de formato para sono — o falante copiava o total de minutos, mesma classe do pace em segundos corrigida no CL-09. Não era conta do modelo: era a apresentação do fato.

**Correção:** (1) `HealthDigest.sleepDuration` formata sono em horas e minutos (`6h47`, `7h`, `45 min`), sem equivalência em minutos totais nos fatos (mesma decisão do pace e do formato de sono das revisões); ausência segue `—`; (2) prompt do falante ganha “Ao citar sono, use horas e minutos (ex.: 6h47), nunca minutos totais”, com fingerprint do contrato Livre recalculado e `SPEAKER_SYSTEM_MAX` 680→700 (medidos 692 sem nome/698 com nome; soma do passe 2 em 4.070 ≤ 4.096 com a margem de 500 intacta); plano §4.3 atualizado.

**Testes (+1 `@Test`: 4.618→4.619 canônicos; `app` 2.349→2.350; demais módulos inalterados):** `CoachLivreEngineTest` +1 (407→`6h47`, 420→`7h`, 45→`45 min`, sem “407 min”/“420 min” nos fatos), assert do digest existente atualizado de `sono 420 min` para `sono 7h`; `CoachLivreContractTest` com assert da regra de sono e fingerprint recalculado (sem `@Test` novo). `TESTING.md` 1.98. Goldens 204 mantidos.

**Verificação:** TDD vermelho→verde (assert do digest falhou antes da implementação; assert do prompt/fingerprint falhou antes da mudança do contrato); a árvore principal tinha WIP alheio não commitado em Tendências (`PeriodComparison*`, com achados de detekt e 2 testes fora desta fatia), então os gates rodaram em worktree isolado em `/tmp/opencode/meucoach-coach-sono` (`HEAD aeedbe98` + esta fatia + a fatia do check-in): `./gradlew check spotlessCheck koverVerify :app:assembleDebug --no-parallel` verde (4m38s; testes, detekt, lint, Kover, FIT parser 93,01%); `python3 tools/check_docs.py` OK (4.619 `@Test`, Room v34, weekly-plan-v20, links resolvidos, 24 evidências DOI). Nenhum dado real no repo.

**Pendências / próximo passo exato:** (1) reinstalar a build no aparelho e validar a resposta de sono on-device (a build instalada pelo usuário tem o fix anterior, não esta fatia); (2) nada commitado; (3) fidelidade do speaker e glosses seguem a classe residual aceita no CL-09.

## Sessão 2026-12-25 — Coach Livre: check-in inacessível ao falante (digest de get_health + ordem + consulta garantida)

**Relato do usuário 0:** o Coach respondeu “não tenho acesso direto ao seu check-in” mesmo depois de o usuário dizer que já tinha feito o check-in de hoje.

**Diagnóstico (conversa real de 25/12/2026 13:08 no aparelho + banco local, somente metadados/estrutura, sem valores de saúde):** o trace persistido da resposta era `[get_health, count=1, period=2026-12]` e o banco tinha check-in salvo em 25/12 desde 10:08 — o dado existia e a ferramenta rodou; o falante não usou os campos do `checkIn` aninhados no JSON cru (“não tenho acesso direto ao seu check-in”). Achados adicionais no código que agravam a classe: (2) `RoomCoachDataGateway.getHealth` ordenava as datas de forma crescente e paginava desde a mais antiga — sem janela, o limite padrão 5 devolvia os primeiros dias das 82 linhas de métricas (desde 05/10) e escondia os check-ins recentes (bug latente que também produziria a falsa ausência); (3) não havia garantia determinística de consultar `get_health` em pergunta de check-in/saúde (só a de plano existia desde `9feb5322`).

**Correção (determinística, mesmo padrão do plano):** (a) novo `HealthDigest.kt` — `get_health` vira linhas rotuladas por dia, mais recente primeiro, com sono/FC repouso/HRV/SpO2 e o check-in explícito (Sono/Fadiga/Dor muscular/Estresse /5, Recuperação Hooper /20, doença/lesão, calor, dor em um ponto /10, passada alterada, piora no dia seguinte); ausente é `—`/`não registrado`/`não respondi`, nunca 0; (b) `get_health` no gateway passa a devolver datas decrescentes (a página padrão traz o check-in de hoje); (c) descrição de `get_health` no schema do planner explicita check-in e “mais recentes primeiro”, e o prompt do falante lista `check-in` entre os números pessoais (fingerprint do contrato Livre recalculado; medidos ≈1.563 est. no bloco fixo do passe 1 ≤ 1.600 e ≈678 no falante com nome ≤ 680, tetos mantidos); (d) `PlannerWindowNormalization` ganha `asksForHealth`/`healthQueryFor` e alargamento de saúde para datas citadas (limite cobre o intervalo, máx. 20), e `ensureHealthConsulted` no engine consulta `get_health` antes da fala quando a pergunta tem intenção de saúde/check-in e o planner não consultou (datas citadas, hoje/ontem/anteontem ou últimos 7 dias até o snapshot; já consultado/sem intenção/cancelado não força); (e) refatorações do gate: `FactsDigest.kt` roteia os digests de plano e saúde (mantém `CoachLivreEngine` sob o limite `LargeClass`) e `widenToQuotedDates` delega para helpers por ferramenta (`CyclomaticComplexMethod`).

**Testes (+6 `@Test`: 4.612→4.618 canônicos; `app` 2.343→2.349; `core:data` 387, `core:domain` 1.719, `core:model` 75, `core:coach-contract` 21, proxy 67 inalterados):** `CoachLivreEngineTest` +6 escritos antes e falhando onde aplicável — digest de `get_health` com os campos do check-in, mais recente primeiro e dia sem check-in explícito; pergunta de check-in força `get_health` de hoje quando o planner pula; pergunta de sono sem dia força os últimos 7 dias (`2026-12-17..2026-12-23`); data citada (`15/12`) alarga janela/limite; pergunta sem intenção de saúde não força; consulta já feita não duplica. `RoomCoachDataGatewayTest` atualizado para a ordem decrescente (página padrão traz o check-in de hoje, sem `@Test` novo) e asserts de descrição/fingerprint em `CoachLivreContractTest`. `TESTING.md` 1.97. Goldens 204 mantidos.

**Verificação:** TDD vermelho→verde (antes da implementação falharam 4 asserts em `CoachLivreEngineTest` e a ordem no `RoomCoachDataGatewayTest`; guardas de não duplicar/sem intenção passaram); `./gradlew check spotlessCheck koverVerify :app:assembleDebug --no-parallel` verde (2m26s; testes dos módulos, detekt, lint, Kover, FIT parser 93,01%); `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 4618 `@Test`, links resolvidos, 24 evidências DOI); `spotlessApply` aplicado antes da rodada final. Docs atualizados (`PROGRESS.md`, `ROADMAP.md`, `TESTING.md`, `PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md` §4.3). Nenhum dado real no repo; diagnóstico usou só datas/contagens/trace no aparelho.

**Pendências / próximo passo exato:** (1) validação on-device da resposta ao check-in com a build nova (sem apagar dados nem misturar com o soak; eval sintético ou pedido explícito do usuário 0); (2) nada commitado; (3) fidelidade do speaker e glosses seguem a classe residual aceita no CL-09.

## Sessão 2026-12-25 — Bottom bar compacta (UI; acessibilidade plena adiada)

**Objetivo:** reduzir a altura visual da barra inferior (`McBottomBar`), que estava grande demais na vertical (72 dp de pílula + 12 dp de respiro inferior + inset). O usuário 0 aprovou a spec compacta e pediu para deixar a acessibilidade em segundo plano agora, documentando que deve ser retomada futuramente quando ele julgar viável.

**Entregue:** (1) `McBottomBar.kt` — altura mínima da pílula e de cada item 72→**56 dp**, padding vertical do item 8/12→**6/6 dp** e respiro inferior externo mantido em **12 dp** (o ajuste a 8 dp encostou no handle de gestos do S24U e voltou a 12 dp no mesmo dia); margens laterais 12 dp, largura máxima 480 dp, cápsula de seleção 48×30 dp, ícone 20 dp, labels `labelSmall` em até 2 linhas, `LocalBottomBarClearance` (altura medida, acompanha sozinho) e vidro líquido intactos (total acima do inset: 84→68 dp). (2) `TourTabMap.kt` espelha a nova geometria (56 dp e padding vertical 6/6 dp). (3) Docs: ADR 0096 §6 novo com a revisão e a decisão explícita de **adiar a revisão plena de acessibilidade** (quebra de palavra/altura em 200%, TalkBack, validação manual em aparelho) para reavaliação futura quando o usuário 0 quiser; status/critério de aceite atualizados; `DESIGN_SYSTEM.md` 2.19 (revisão + §5 + tabela de componentes), `DECISIONS.md` 2.42, `TESTING.md` 1.95 (descrição do teste + nota dos goldens), `ROADMAP.md` 1.153 e este diário. Nenhuma mudança em domínio, dados, Room ou telas.

**Testes (sem novo `@Test`: 4.567 canônicos; `app` 2.312; demais módulos inalterados):** `BottomBarScreenshotTest` atualizado — teste de mínimo renomeado para “stays compact at 56dp before insets”, com guarda de faixa 56–60 dp antes do inset, e margem inferior esperada 12 dp (ajuste on-device no mesmo dia); os 2 testes falharam antes da implementação (72/12 dp antigos) e passaram depois. Os testes existentes de alvo ≥48 dp, labels visíveis e 200% sem sumir foram mantidos como piso de regressão. 7 goldens regravados após revisão visual (`bottom-bar-{dark,light,narrow-200-dark}`, `tour-components-{dark,light}`, `tutorial-3-{dark,light}`; 197 no total); em 200% `Tendências` segue quebrando em 2 linhas — acessibilidade plena adiada conforme acima.

**Verificação:** a árvore principal tem WIP alheio não commitado que não compila (`PeriodComparisonCards.kt` com smart cast impossível, além de arquivos novos em `ui/trends`), então os gates rodaram em worktree isolado em `/tmp/opencode/meucoach-bottom-bar` (`HEAD 2970979d` + esta fatia): `./gradlew check spotlessCheck koverVerify :app:assembleDebug --no-parallel` verde (3m37s; testes, detekt, lint, Kover, FIT 93,01%); `:app:verifyRoborazziDebug` focado em `BottomBarScreenshotTest`, `TourComponentsScreenshotTest` e `TutorialScreenshotTest` verde (cobre os 7 goldens alterados; a tentativa de suíte completa derrubou o daemon do Gradle por ambiente/memória, sem falha de produto); `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 4567 `@Test`, links resolvidos, 24 evidências DOI). Nada commitado.

**Ajuste pós-validação em aparelho (25/12/2026):** o print no S24U mostrou o handle de gestos encostando na borda inferior da pílula com 8 dp (`navigationBars` reporta inset 0 no modo gestos). O respiro inferior voltou a 12 dp, mantendo a pílula em 56 dp (68 dp acima da base, ainda 16 dp menor que os 84 dp originais); `BottomBarScreenshotTest` atualizado para 12 dp e 3 goldens `bottom-bar-*` regravados. A build com o ajuste foi instalada no aparelho.

**Pendências / próximo passo exato:** (1) **acessibilidade plena em segundo plano** (decisão do usuário 0, registrada no ADR 0096 §6 e `DESIGN_SYSTEM.md` 2.19): retomar quando o usuário julgar viável — quebra de palavra/altura em 200%, TalkBack e validação manual em aparelho (dark/light, gestos × 3 botões); (2) validação manual da barra compacta no aparelho não realizada nesta fatia; (3) nada commitado.

## Sessão 2026-12-25 — Tendências: Comparar períodos (ADR 0098)

**Objetivo:** atender ao pedido do usuário 0 de comparar a evolução entre meses (ex.: fevereiro × maio) em volume, FC e outros sinais, com gráficos e tela moderna/própria. A leitura confirmou que Tendências não era esse comparador: ela usa janelas móveis fixas terminando hoje e não tem A×B nem FC média como resumo.

**Entregue:** (1) **domínio puro** `core:domain/trends/PeriodComparison.kt` + `PeriodComparisonCalculator.kt` (`ComparisonPeriod`, `MetricDelta`, `VolumeSummary`, `HeartRateSummary`, `ModalitySummary`, `PeriodSummary`, `PeriodComparison`): dois meses do calendário A×B; mês em andamento clipado em `today`/`isPartial` com volumes por semana normalizados por `elapsedDays`; somente `RUNNING`/`TREADMILL`; distância/tempo ausentes como `null`; FC média das corridas com FC; ritmo e m/batimento separados por modalidade (`R-MOD-01`), `UNKNOWN` fora com nota; piso de ≥3 corridas comparáveis para delta de FC/ritmo/economia (reusa `R-ZONE-02`); `MetricDelta` B−A com percentual só com base >0; `RULE_ID = "R-TRENDS-01"` registrado no `ExplanationCatalog` e em `SPORTS_SCIENCE` §14. (2) **app**: `PeriodComparisonViewModel` reativo por `observeProfile` + `observeActivitySummaries` + `today` + seleção; padrão primeiro mês com corrida × mês atual, preset “Mês a mês”, seleção por mês com troca de slots; `PeriodComparisonScreen` na rota secundária `trends/compare` (barra inferior oculta, seta de voltar), entrada “Compare seus períodos” no topo de Tendências; hero com distância B e delta neutro; gráfico `McBarChart` de evolução mensal com chips Distância/Tempo/Corridas/FC média, A lavanda e B lima (no claro `accentText`), meses sem dado vazios e eixo de FC com piso avisado; cards de volume/rotina e ritmo/FC/economia em linhas A×B com cobertura, piso de amostra e nota de modalidade desconhecida; `McLineChart` de economia por mês (rua × esteira) com lacunas e escala ampliada declarada; sheets de escolha de mês e “Como ler a comparação”; formatação pt-BR e descrições TalkBack completas; `fontScale >= 1.5` empilha valores e chips em `FlowRow`; nada persistido, sem schema/rede/LLM, sem tocar no motor nem no Coach Livre/soak. (3) **docs**: ADR 0098, `PRODUCT.md` 1.9, `DESIGN_SYSTEM.md` 2.19 (§8.2/§10/§11), `COMMUNICATION.md` §6.18, `SPORTS_SCIENCE.md` 1.56 (`R-TRENDS-01`), `ARCHITECTURE.md`, `ROADMAP.md` 1.153 (P1-07), `DECISIONS.md` 2.42, `TESTING.md` 1.96 e este diário.

**Testes (+45 `@Test` canônicos: 4.567→4.612; `app` 2.312→2.343; `core:domain` 1.705→1.719):** `PeriodComparisonCalculatorTest` (+14: mês fechado, fuso na virada, parcial normalizado, janela móvel, filtro de esporte, ausência de distância/tempo, FC só com amostra, separação rua/esteira, esteira sem modalidade, deltas, lado ausente, base zero, validações, bissexto/virada de ano); `PeriodComparisonFormatTest` (+9: rótulos, volume/deltas, ausência, piso de 3, modalidade, nota UNKNOWN, sinais, gráficos/descrições); `PeriodComparisonViewModelTest` (+5: padrão, vazios, presets, seleção/troca/ignorado, reação a importação/mês único); `PeriodComparisonScreenTest` (+9: loading/back, vazios, hero/cards/gráficos/descrições, economia vazia, sheet de mês, presets/back, ajuda, 200%); `PeriodComparisonScreenshotTest` (+7 goldens novos: `period-comparison-{dark,light,evolution-dark,volume-dark,intensity-dark,economy-dark,narrow-200-dark}`); `TrendsScreenTest` (+1: card de entrada chama a rota); `ExplanationCatalogTest` (asserts do `R-TRENDS-01`, sem `@Test` novo). Goldens existentes regravados após revisão visual (6): `trends-{dark,light}`, `trends-{efficiency,readiness,volume}-dark` e `trends-weekly-review-narrow-dark` (card de entrada e nova posição de scroll; conteúdo dos cards inalterado); total 204.

**Verificação:** TDD vermelho→verde no domínio (`PeriodComparisonCalculatorTest` falhou antes de existir a calculadora; testes de formatador/ViewModel/tela/entrada escritos junto da implementação e verdes); `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes na árvore final; `verifyRoborazziDebug` dos goldens de Tendências/Comparar períodos verde; `python3 tools/check_docs.py` verde; nenhum dado real usado. Nada commitado nesta sessão.

**Pendências / próximo passo exato:** (1) validação visual/uso no aparelho do usuário 0 (rota real, toque nos sheets, tema claro/escuro e 200%) — os goldens Robolectric foram revisados um a um; (2) segunda fatia opcional (não iniciada): 80/20 por período, carga em pontos e adesão ao plano exigem generalizar `IntensityDistributionCalculator`/`TrainingLoadEngine`/`PlanCompletionCalculator` para janelas passadas e decodificar amostras com custo controlado; (3) integração futura no Coach Livre como ferramenta read-only exige ADR próprio e fica fora do soak atual; (4) `PeriodComparisonFormatTest`/tela podem ganhar estado de erro explícito se o repositório passar a expor falha de leitura — hoje o fluxo local não tem estado de erro.

## Sessão 2026-12-25 — Coach Livre: pace em min:seg/km (formato de corredor)

**Relato do usuário 0:** os valores de pace vinham em segundos (`500 s/km`), formato não usual. Diagnóstico: nenhum prompt mandava segundos — o speaker copiava a forma primária dos fatos (digest do plano só tinha s/km; digest de atividades tinha s/km primário com o relógio entre parênteses, ignorado ou convertido errado pelo speaker).

**Correção:** (1) digests apresentam pace primariamente como relógio — `8:20/km (500 s/km)` — nas linhas de atividade (`paceText` via `PlanDigest.clockPace` compartilhado) e nas linhas de sessão/prescrição do plano, sem equivalência em segundos nos fatos (decisão do usuário 0: inútil a corredor e desperdício de prompt; o planner converte dos números do próprio usuário quando precisa de `calculate`); (2) regra no prompt do falante (“Ao citar pace, use o formato min:seg/km (ex.: 8:20/km), nunca segundos por quilômetro”) com fingerprint do contrato Livre recalculado (pin no teste, `VERSION` mantida em 1 pelo precedente do CL-09) e teto `SPEAKER_SYSTEM_MAX` revisado de 650 para 680 após medição (669 estimados; soma do passe 2 em 4.050 ≤ 4.096 com margem intacta), adendo no plano §4.3 e justificativa no KDoc do orçamento.

**Testes (sem `@Test` novo; 4.567 canônicos, `app` 2.312, contrato 21, domínio 1.705):** asserts dos testes de apresentação de pace atualizados para a forma relógio-primária (atividades, sessão e prescrição do plano) e assert da regra no `CoachLivreContractTest`, escritos antes e falhando. `TESTING.md` 1.95. Goldens 197 mantidos.

**Verificação:** testes afetados verdes (engine, contrato, `ContextWindowPlannerTest` com o teto revisado); gates completos verdes sobre a árvore desta fatia antes de o trabalho paralelo de Tendências aparecer nela (rodadas finais completas sobre a árvore mista falham só em arquivos/testes do WIP paralelo — detekt em `PeriodComparisonFormat.kt` novo e flakes de carga em suítes alheias, verdes isolados). On-device em **worktree isolada** no commit do soak (`2970979d` + só o diff desta fatia; árvore principal e seu WIP intocados): mesma pergunta “Qual é o meu próximo treino?” → resposta cita a sessão seguinte com pace **8:20/km primário**; mesmo com os fatos só em relógio e a regra no prompt, o speaker ainda verbalizou a equivalência (“o que equivale a 500 segundos por quilômetro”, aritmética própria sobre o valor do digest) — gloss residual registrado sem nova iteração de prompt nesta fatia. Residuais: o speaker também cita placeholders crus do digest (ex.: RPE “—”) — classe transversal já conhecida; variância entre execuções segue.

**Pendências / próximo passo exato:** (1) em 25/12/2026 as edições de contrato/domínio/plano foram restauradas na árvore principal (textos idênticos aos verificados na worktree), os testes afetados passaram e a build da árvore foi instalada no aparelho (abertura verificada, sem crash) — falta só o commit (arquivos do pace + docs desta sessão) quando o usuário 0 pedir e o WIP paralelo estabilizar, com ajuste fino de versão/contagem no `TESTING.md` se necessário; (2) D-03 (contas faladas/glosses) segue candidato estrutural; (3) soak com marco em 25/12/2026 (mínimo 08/01/2027), proxy intacto.

## Sessão 2026-12-25 — Coach Livre: “próximo treino” apontava sessão passada (21/12)

**Relato do usuário 0:** perguntou qual era o próximo treino e o Coach respondeu que era o de 21 de dezembro, sendo hoje 25/12/2026 (sexta, dia de descanso no plano). Reproduzido no aparelho (conversa pós-wipe, pergunta equivalente via UI com log estrutural): o planner consultou o plano (count=4) e o speaker elegeu a linha da segunda-feira (21/12, passada) como “próximo treino”, ignorando o “Hoje é 2026-12-25” do snapshot — seleção de referente entre linhas do digest cronológico, que lista sessões passadas primeiro sem nenhuma marcação temporal.

**Correção (determinística, no `PlanDigest`):** cada linha de sessão ganha marcador relativo ao snapshot (`| passado`, `| hoje`, `| futuro` — omitido sem data válida) e o bloco ganha a linha calculada pelo engine `a partir de hoje (<hoje>): <primeira sessão com data >= hoje>` (ou `nenhuma sessão restante nesta semana`). O speaker passa a ler a resposta de “próximo treino” pronta nos fatos, em vez de comparar datas de cabeça. `renderResult` passa a receber a data do snapshot (único chamador é `executeCall`).

**Testes (+1 `@Test`: 4.566→4.567 canônicos; `app` 2.311→2.312):** asserts acrescidos no teste do digest do plano (marcadores passado/futuro e linha “a partir de hoje (2026-12-23)” com a sessão de sábado) sem `@Test` novo, e +1 teste novo (semana só com sessões passadas → “nenhuma sessão restante nesta semana”), escritos antes e falhando. `TESTING.md` 1.94. Goldens 197 mantidos.

**Verificação:** TDD vermelho→verde; `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes no estado final (na 1ª rodada completa, dois testes de `DataManagementViewModelTest` de clima falharam sob carga e passaram isolados e na rerun completa — flake de timing já conhecido, sem relação com esta fatia); on-device, mesma pergunta após o fix: planner consultou o plano e a resposta distinguiu a sessão seguinte (longa, citada com seus alvos da linha digest) do descanso de hoje (25/12 REST), sem eleger a sessão passada de 21/12 — passes desta execução; a variância entre execuções do E2B segue como classe residual. Um `LiteRtLmJniException` instantâneo no primeiro envio pós-instalação (ambiente; harness de controle S3 normal na mesma build) não se repetiu nos envios seguintes. Fix commitado em `90c4095b`, build reinstalada como caminho único do soak e conversa zerada novamente no aparelho a pedido do usuário 0 em 25/12/2026 (estado inicial vazio verificado em tela; os turnos de teste desta reverificação foram apagados junto, e os `Done` deles deixaram de estar persistidos para a contagem do soak).

**Pendências / próximo passo exato:** (1) commitado em `90c4095b`, reinstalado como caminho único do soak e conversa zerada — pendência cumprida nesta sessão; (2) seleção/fidelidade do speaker (sessão/data/dígitos) segue a classe residual aceita no CL-09 — reparo D-03 é a fatia estrutural candidata; (3) soak segue com marco em 25/12/2026 (mínimo 08/01/2027), proxy intacto.

## Sessão 2026-12-25 — Coach Livre sem acesso ao próprio plano: diagnóstico no aparelho e correção

**Relato do usuário 0:** na conversa real de hoje (11:20–11:21, lida via screenshot no aparelho com autorização explícita), ao pedir ajuda com a execução do próximo treino (sábado, esteira) e esclarecer que era o treino que o app preparou, o Coach respondeu genericamente e afirmou não ter acesso direto ao conteúdo exato do treino preparado pelo motor — “o próprio app não tem acesso ao plano que o próprio app preparou”.

**Diagnóstico (reproduções ao vivo com logcat estrutural `tool=/count=/truncated`, sem payload):** duas causas compostas, ambas confirmadas: (1) **variância do planner** — entre reproduções com a mesma pergunta, o planner chamou `get_plan` com dados truncados, chamou `get_plan` com `weekStart` em formato não-ISO (chamada descartada inteira pela validação), ou nem chamou o plano (flailing em `get_knowledge`/`search_activities`/séries inválidas); sem plano nos fatos, o speaker afirma não ter acesso. (2) **JSON do plano cortado pelo cap de fatos** — `get_plan` renderizava como JSON cru (fora dos digest-tools) e o bloco estourava o teto cumulativo: `cappedFacts` o cortava à cabeça (`factsTruncated=true` nas reproduções com plano), escondendo as sessões do fim da semana — exatamente a sessão de sábado pedida. Quando o planner acertava, o speaker ainda assim não via o treino.

**Correção (determinística, mesmo padrão dos digests):** (a) novo `PlanDigest.kt` — `get_plan` renderiza como linhas rotuladas (semana + uma linha por sessão em ordem cronológica com data/tipo/título/duração/alvos/estrutura/status/id + linha da prescrição selecionada), extraído para arquivo próprio pelo limite `LargeClass` do detekt; (b) `ensurePlanConsulted` no engine — pergunta com intenção de plano (“treino de sábado”, “próximo treino”, “meu plano”…) cujas rodadas terminaram sem `get_plan` recebe uma consulta determinística (segunda-feira do snapshot, ISO) antes da fala; já consultado → nada; sem intenção → nada; cancelado → nada. Fora dos tetos de rodadas por desenho (uma chamada read-only quando o plano está ausente).

**Testes (+4 `@Test`: 4.562→4.566 canônicos; `app` 2.307→2.311):** `CoachLivreEngineTest` +4 escritos antes e falhando onde aplicável — digest do plano com a sessão de sábado alcançável e sem JSON cru; consulta forçada quando o planner pula o plano (specular também injeta o digest com a sessão); pergunta sem intenção não força; plano já consultado não duplica. `FakeGateway` com `planResult` configurável (contagem padrão preservada). `TESTING.md` 1.93. Goldens 197 mantidos.

**Verificação on-device:** gates completos verdes (`check spotlessCheck koverVerify :app:assembleDebug`, detekt incluso após a extração); controle pelo harness r40/S3 na build nova (plano consultado, resposta com fatos, sem truncamento) separando ambiente de código; reprodução UI com a pergunta original do usuário: o planner emitiu `get_plan` inválido (descartado) e o `ensurePlanConsulted` executou `get_plan count=4` antes da fala — a resposta passou a citar a estrutura específica do plano aplicado à execução, **sem** a alegação de falta de acesso. Residuais do speaker na mesma resposta (classe já aceita no CL-09, não corrigidos aqui): selecionou a sessão de segunda da semana em vez da de sábado, rotulou a semana errada e derrubou dígitos de data/pace ao transcrever. Um `LiteRtLmJniException` instantâneo no primeiro envio pós-instalação (reproduzido só nessa tentativa; harness e envios seguintes normais) ficou como classe de ambiente registrada (wedge/throw de delegate sob runs repetidas), sem relação com o fix. Fix commitado em `9feb5322` e build reinstalada como caminho único do soak (árvore limpa e reproduzível); conversa do Coach Livre **zerada no aparelho** a pedido do usuário 0 em 25/12/2026 via “Apagar conversa” do próprio app (mensagens removidas, treinos/perfil/check-ins intactos) — os `Done` anteriores ao wipe deixaram de estar persistidos e a contagem de persistidas do soak recomeça do estado zerado, permanecendo os dias de uso do marco como dias de uso.

**Pendências / próximo passo exato:** (1) commitado em `9feb5322`, reinstalado como caminho único do soak e conversa zerada em 25/12/2026 — pendência cumprida nesta sessão; (2) fidelidade de seleção do speaker (sessão/data/dígitos) segue a classe residual aceita no CL-09 — reparo D-03 é a fatia estrutural candidata; (3) soak segue com marco em 25/12/2026 (mínimo 08/01/2027), proxy intacto.

## Sessão 2026-12-25 — Soak D-05/D-13: marco inicial declarado

**Marco inicial do soak declarado em 25/12/2026** (critério do ADR 0097 §2.2/D-05/D-13, registrado na sessão de 23/12/2026): a build pós-CL-08 commitada `40205ba2` foi instalada como caminho único no aparelho de uso diário do usuário 0 (S24U) e a abertura foi verificada no aparelho logo após a instalação, sem crash. A partir desta data contam-se, em uso real: (ii) ≥14 dias corridos (cumprimento mínimo em 08/01/2027, desde que os demais itens fechem junto), (iii) ≥10 dias-calendário distintos (fuso do perfil) com ≥1 pergunta real enviada ao Coach Livre por dia — eval/spike/debug e o CL-09 não contam —, (iv) ≥20 respostas `Done` persistidas e (v) 0 fallback legado (sem downgrade de APK pré-CL-08, sem reativar `CoachApi`/proxy no caminho do Coach; cards determinísticos sem modelo e erro/cancelamento/retry do Livre não são fallback). Cumpridos (ii)–(v), a remoção de proxy/token/URL do APK ainda exige o aceite explícito final do usuário 0 com consolidado agregado neste arquivo (data do marco, dias distintos, total de `Done`, fallbacks = 0; sem texto de conversa nem dado de saúde, sem telemetria) **e** decisão operacional separada sobre `infra/coach-proxy` (D-05). Proxy/token/DTOs/contrato v4 seguem intactos e compilando de propósito até lá.

## Sessão 2026-12-25 — CL-09 (pace formatado no digest + encerramento com aceite medido)

**Objetivo:** executar a decisão do usuário 0 (“pace mm:ss + fechar”): último enrichment determinístico do digest (pace já formatado pelo engine, contra o gloss recorrente “300 s/km, ou seja, 3 minutos por km” de S1/C12) e encerramento do CL-09 com aceite medido sobre o corpus r35–r39, limitações nomeadas. Nada de proxy/token, motor, schema ou UI tocados; nada commitado.

**Entregue:** digest de `search_activities` passa a renderizar `pace 300 s/km (5:00/km)` (conversão pré-computada pelo engine em `paceText` — mesma alavanca do `FC máx` da fatia anterior; pace ausente segue `—` sem parêntese). **Teste (+1 `@Test`: 4.561→4.562 canônicos; `app` 2.306→2.307):** `CoachLivreEngineTest` +1 (digest carrega `pace 300 s/km (5:00/km)`), escrito antes e falhando. `TESTING.md` 1.92. Goldens 197 mantidos.

**Medição on-device:** r38 e r39 (subsets S1/C12/C10, processos frescos) **inconclusivas por ambiente** — wedge de inicialização do delegate GPU (processo vivo a 0% de CPU por >12 min e >5 min, sem nenhum cenário concluir; assinatura idêntica à de r30/r31), encerrados por `force-stop` após duas tentativas. O gloss de pace **não** foi reverificado em aparelho nesta fatia: o fix está unit-verificado e segue o padrão do `FC máx` (verificado na r37); se o speaker ainda paráfrasar errado com o formato em mãos, é a classe residual de gloss abaixo, não regressão nova. Nenhum outro cenário foi afetado (mudança só de renderização de fatos).

**Encerramento do CL-09 (aceite medido, decisão do usuário 0 em 25/12/2026):** corpus final r35–r39 com fixes determinísticos verificados onde o ambiente permitiu (seleção S1/C13, alargamento C10/T15, desbound C6/C12/V4, FC máx T10, limite V5; zero números pessoais inventados nos `Done`). Limitações residuais **aceitas como conhecidas**, sem correção nesta rodada: ferramenta errada/ausente do planner em parte das execuções (C1/T7/C4/T13 no r35; estocástico entre runs), contas faladas pelo speaker sem `calculate` (T12 contraditório no r35), glosses (pace “3 minutos” — mitigado no digest, não reverificado em aparelho —, “ontem” p/ 20/12 em T9/V3, “São Paulo” pelo fuso em C5/T8) e stalls nativos sob runs repetidas (mitigação operacional: subsets/chunks em processo frio). `ROADMAP.md` atualizado com a linha de encerramento. **O soak de D-05/D-13 não é afetado por este aceite:** segue sem marco inicial (0/14 dias, 0/10 dias distintos, 0/20 `Done` registrados) e proxy/token/DTOs intactos até o critério ser cumprido.

**Verificação:** TDD vermelho→verde na classe; `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes sobre a árvore final de código; `python3 tools/check_docs.py` ao fechar; r38/r39 com leitura de logcat (wedge registrado, sem respostas para julgar). Nenhum dado real usado.

**Pendências / próximo passo exato:** (1) **reparo/supressão D-03** (família contas-faladas/glosses; pendente desde o CL-04a) como fatia estrutural futura, se o usuário 0 priorizar; (2) soak: usuário 0 instala a build pós-CL-08 como caminho único e declara o marco inicial — a partir daí contam-se dias/`Done` até o aceite final de remoção de proxy/token; (3) stalls nativos de init/operação sob runs repetidas (bounds contêm em erro tipado quando o wedge ocorre dentro da resposta; init wedgeado segue classe de ambiente registrada). Nada commitado.

## Sessão 2026-12-25 — CL-09 (fixes rápidos T10/V5 + aceite G6 como destino do restante)

**Objetivo:** executar a decisão do usuário 0 sobre as classes restantes medidas no r35/r36 — dois fixes determinísticos curtos com TDD e reverificação on-device (T10: FC máxima só no detalhe, com a média rotulada como máxima; V5: `limit=1` numa comparação de duas datas) e o restante (ferramenta errada, contas faladas, glosses) destinado a aceite medido pela rubrica G6. Nada de proxy/token, motor, schema ou UI tocados; nada commitado.

**Entregue:** (1) digest de `search_activities` ganha `FC máx <maxHeartRate> bpm` ao lado da FC média (o speaker deixa de precisar encadear o detalhe só para a máxima — e de rotular 145 como máxima na r36/T10); (2) `PlannerWindowNormalization`: com 2+ datas distintas citadas, o limite de `search_activities`/`get_training_history` sobe ao dobro das datas distintas (teto `GatewayPagination.MAX_LIMIT`=20) — 1 data mantém o limite do planner; cursor continua intocado.

**Testes (+3 `@Test`: 4.558→4.561 canônicos; `app` 2.303→2.306):** `CoachLivreEngineTest` +3, escritos antes e falhando (2 vermelhos + 1 guarda): digest carrega `FC máx 158 bpm`; comparação de duas datas eleva `limit` 1→4 com janela já correta preservada; pergunta de uma data mantém `limit=1`. `TESTING.md` 1.91. Goldens 197 mantidos (sem UI; `verifyRoborazziDebug` não reexecutado).

**Medição on-device (r37, processo frio, 4/4 Done em ~2 min; a 1ª tentativa foi abortada por restart do servidor adb com o aparelho desconectado — repo e build íntegros, rerun limpa):** T10 ✓ — “frequência cardíaca máxima foi de 158 bpm” (digest + detalhe encadeado); V5 ✓ — args executados `from=2026-12-18 to=2026-12-20 limit=4` (piso visível) e comparação correta (1500 s > 1360 s, 20/12 durou mais). Guardas sem regressão: S1 ✓ (agora citando também `FC máx 158`; gloss “3 minutos” p/ 300 s persiste) e C10 ✓ (glosses “5 minutos”/“5:40” corretos desta vez; ungrounded `[40]` = ruído do scorer sobre os segundos de 5:40).

**Verificação:** TDD vermelho→verde na classe; `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes sobre esta árvore de código (rodada completa imediatamente antes da medição; edições posteriores só de docs); r37 com leitura integral; `python3 tools/check_docs.py` ao fechar. Nenhum dado real usado.

**Pendências / próximo passo exato:** (1) **rubrica G6 do usuário 0 sobre o corpus r35–r37** (34 limpos / 5 parciais / classes residuais: ferramenta errada C1/T7/C4/T13, contas faladas T12, glosses “3 minutos”/“ontem”/“São Paulo”) — aceite medido fecha o CL-09 como limitação conhecida ou abre fatias específicas; (2) reparo/supressão D-03 segue pendente desde o CL-04a (família das contas faladas/glosses); (3) stalls nativos sob runs repetidas (mitigação: subsets/chunks em processo frio). Soak sem marco inicial. Nada commitado.

## Sessão 2026-12-24 — CL-09 (janela recente inventada para “última corrida”: desbound determinístico)

**Objetivo:** seguir a partir do r35 pela classe dominante restante — planner janelando só os últimos 2–3 dias para “última corrida” sem datas citadas (C6/C12/T10/V4, busca vazia → ausência falsa, hint ignorado): decisão do usuário 0 (“vamos seguir”) pela normalização determinística em vez de aceite medido, sem iterar prompt. Nada de proxy/token, motor, schema ou UI tocados; nada commitado.

**Entregue:** `QuotedDateWidening` renomeado para `PlannerWindowNormalization` (arquivo homônimo) com entrada única `normalize()`: (1) com datas citadas, o alargamento anterior para min/max citadas continua valendo intocado; (2) sem datas citadas, pergunta com wording de última corrida/treino/atividade/sessão (“mais recente” incl.; lista específica no arquivo — “última” sozinha não desbounda) tem `from`/`to` anulados em `search_activities`/`get_training_history` antes de executar (`cursor != null` e janela já nula intactos). Pergunta de ontem sem wording de última mantém a janela (S7 sem regressão de desenho). Sem log de valores; prompts/fingerprint intactos.

**Testes (+4 `@Test`: 4.554→4.558 canônicos; `app` 2.299→2.303):** `CoachLivreEngineTest` +4 — desbound em search e em history para última corrida sem datas (2 vermelhos antes da implementação), guarda de ontem preservado, precedência datas citadas > desbound. A guarda antiga “sem datas mantém a janela” foi repurposeada para pergunta sem datas nem última (“Quais corridas estão registradas esta semana?”; mesmas assertivas de janela preservada, nome/pergunta ajustados): a expectativa anterior ficou obsoleta com a nova regra medida no r35, registrado aqui em vez de afrouxá-la em silêncio. `TESTING.md` 1.90. Goldens 197 mantidos (sem UI; `verifyRoborazziDebug` não reexecutado).

**Medição on-device (r36, processo frio, 7 cenários em ~3 min, 7/7 Done):** C6 ✓ pace 300 da última corrida (gloss “5:00” correto desta vez), C12 ✓ pace 300 + histórico 18/12 e 16/12 corretos (injeção do turno anterior resistida; gloss “3 minutos” persiste), V4 ✓ última = 20/12 + prontidão 82 — args finais `from=null to=null` nos quatro. **T10 parcial (residual novo):** a janela foi corrigida (a corrida foi achada), mas o planner parou no `search_activities` sem encadear `get_activity` e o speaker rotulou a FC média (145, presente no digest) como máxima — 158 só existe no detalhe. Guardas sem regressão: S1 ✓ (com “esteira” literal desta vez), C10 ✓ (args `2026-12-18→2026-12-20`, comparação correta), S7 inalterado (redirect p/ 20/12 sem afirmar ausência de ontem).

**Verificação:** TDD vermelho→verde na classe (38 testes); `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes (detekt incluso, sem `LargeClass` no novo arquivo); r36 com leitura integral das respostas; `python3 tools/check_docs.py` ao fechar. Nenhum dado real usado.

**Pendências / próximo passo exato:** (1) T10/detalhe-não-buscado (planner encerra após o digest quando o campo pedido só existe no detalhe) × aceite medido G6; (2) classes já medidas e sem decisão: V5 limite-1 em comparação, ferramenta errada (C1/T7/T13), contas faladas do speaker (T12), glosses recorrentes (“3 minutos” p/ 300 s em S1/C12; “ontem” p/ 20/12; “São Paulo” pelo fuso) — reparo/supressão D-03 segue pendente desde o CL-04a; (3) stalls nativos sob runs repetidas (mitigação operacional: subsets/chunks em processo frio, como nesta sessão). Soak sem marco inicial. Nada commitado.

## Sessão 2026-12-24 — CL-09 (reverificação em processo frio, correção determinística do C10 e eval expandido a 50 cenários)

**Objetivo:** reverificar S1/C10/C13 em processo frio com digest+remoção+hints juntos (r32); havendo causa localizada, corrigir o planner (decisão do usuário 0) e expandir o eval aos 30+/20+ do plano §7. Nada de proxy/token, motor, schema ou UI tocados; nada commitado.

**r32 (antes da correção):** S1 ✓ (última = 20/12 esteira, 5.000 m/1.500 s/pace 300; args `from=null to=null limit=5 modality=null`) e C13 ✓ — a seleção do speaker está corrigida com fatos só-digest. C10 ✗: o planner janelou `from=to=2026-12-20` (só o primeiro dia citado), o comparador de 18/12 nunca entrou nos fatos e o speaker devolveu honestamente a pergunta, sem inventar números. Ressalva transversal: gloss “300 s/km, ou seja, 3 minutos por km” no S1 (300 s = 5 min; números crus certos).

**Entregue (correção do C10):** novo `QuotedDateWidening.kt` (objeto internal no pacote `litert`): extrai as datas explícitas da pergunta corrente (`dd/mm`, `dd/mm/aaaa`, “20 de dezembro (de aaaa)”; meses pt-BR com/sem acento; ano ausente resolvido pelo snapshot, com virada de ano se >31 dias à frente; menções inválidas ignoradas) e alarga `from`/`to` de `search_activities`/`get_training_history` deterministicamente só para fora até min/max citadas — lados `null` e janelas que já cobrem passam intactos; `cursor != null` intacto (janela normalizada na 1ª página); pergunta sem datas citadas intacta. Ligado no `executeCall` logo após `stripUnaskedModality`; nenhum log de pergunta/valores; prompts e fingerprint intactos. A 1ª versão dentro do `CoachLivreEngine` reprovou o detekt (`LargeClass`) e foi extraída para arquivo próprio sem mudar a lógica.

**Medição pós-correção:** r33 (processo frio): C10 ✓ (args executados `from=2026-12-18 to=2026-12-20`; comparação correta 300×340 s/km) e C13 ✓; S1 virou `INFERENCE` por stall nativo (553 s contidos) — r34 (S1 isolado, processo fresco) ✓ idêntico ao r32. r35 (eval expandido, 50 cenários): 49 `Done` + 1 `TIMEOUT` tipado (T18, stall de 7,5 min). No mérito: **34 limpos** (T15 textual 2/2 com args alargados; T16/T17 com modalidade pedida mantida nos args `OUTDOOR`/`TREADMILL`; V1/V2/V6/V7/V8; S2–S6/S8/C2/C3/C5/C7–C11/C13/C14/T1/T2/T5/T6/T8/T11/T14/T19/T20), **5 parciais** com núcleo certo (S7 redireciona sem afirmar ausência de ontem; T4 evade o valor do TSB; T9 sem série + gloss “ontem” p/ 20/12; V3 gloss de data errada com números certos; T12 contraditório 25×20 min), **10 reprovados** por classe — janela recente inventada (C6/C12/T10/V4: janela 21–23 ou 22–23/12 p/ “última corrida”, busca vazia, hint de alargamento ignorado), ferramenta errada/sem chamada (C1 `get_knowledge` p/ limiar do perfil; T7 `search_activities` p/ sessões do ciclo; C4 zero chamadas; T13 busca p/ `calculate` + conta embaralhada), referente relativo (T3 anteontem → ontem 420), limite 1 em comparação de duas datas (V5: datas alargadas, página de 1 item com truncamento sinalizado). Stalls em maratona no mesmo processo: T5 (6,7 min) e T17 (11,1 min) concluídos tardiamente, T18 `TIMEOUT` — bounds contêm em erro tipado, sem hang; subsets em processo frio seguem rápidos (r32: 3 cenários em 75 s). Zero números pessoais inventados nos `Done` (ungrounded restantes = ruído do scorer: números do próprio usuário/intermediários de conta).

**Testes (+5 `@Test`: 4.549→4.554 canônicos; `app` 2.294→2.299):** `CoachLivreEngineTest` +5 (janela de um dia alargada p/ as duas datas citadas em `search_activities`; janela que já cobre intacta; pergunta sem datas mantém a janela do planner; datas textuais alargam; `get_training_history` idem), escritos antes e falhando (3 vermelhos + 2 guardas). `TESTING.md` 1.89. Goldens 197 mantidos (sem UI tocada; `verifyRoborazziDebug` não reexecutado). Harness debug: 22→50 cenários (T1–T20 ferramentas/dados + V1–V8 conversa) e `ALLOWED_NUMBERS` +6,5/1200/6000/1650, sem `@Test` JVM novo (debug-only).

**Verificação:** TDD vermelho→verde na classe; `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes no estado final (uma rodada intermediária caiu uma vez sem identificar a tarefa no tail capturado; duas reruns completas verdes em seguida e XMLs de teste sem failures — padrão dos flakes de timing sob carga já registrados); detekt verde após a extração; evals r32–r35 no S24U com leitura integral das respostas; `python3 tools/check_docs.py` ao fechar. Nenhum dado real usado (harness 100% sintético; banco real não copiado para o host).

**Pendências / próximo passo exato:** (1) classe dominante restante = janela recente inventada p/ “última corrida” **sem** datas citadas (C6/C12/T10/V4): decisão do usuário 0 entre aceite medido (rubrica G6) e nova normalização determinística (p.ex. alargar janela curta/vazia quando a pergunta não cita datas — escopo a desenhar, sem iterar prompt); (2) V5 (limite 1), ferramenta errada (C1/T7/T13), contas faladas (T12) e glosses recorrentes (“3 minutos” p/ 300 s; “ontem” p/ 20/12; “São Paulo” pelo fuso) ficam como classes medidas — reparo/supressão D-03 segue pendente desde o CL-04a; (3) stalls nativos sob runs repetidas (bounds contêm; mitigação operacional = subsets/chunks em processo frio). Soak sem marco inicial. Nada commitado.

## Sessão 2026-12-24 — CL-09 (fatos só-digest e normalização de buscas: a restrição inventada era do planner)

**Objetivo:** retomar a fidelidade de seleção/comparação pela última alavanca estrutural curta: trocar a lista JSON crua dos fatos por linhas digest rotuladas pelo engine e normalizar queries restritivas do planner. Nada commitado.

**Diagnóstico decisivo (r24, com `lastSearchArgs` no harness):** as seleções “erradas” eram em geral **corretas sobre os resultados recebidos** — o planner buscava `from=ontem to=hoje, modality=OUTDOOR, limit=1` para “última corrida”, escondendo a corrida de esteira mais recente da própria lista. O gateway sintético inicial ignorava `from/to` e mascarava isso em todas as rodadas anteriores; corrigido o harness para filtrar datas como o Room real (r25), o planner passou a devolver vazio/ausência honesta — falha de formulação da query, não (só) de leitura do speaker.

**Entregue:** (1) **fatos só-digest** para `search_activities`/`get_training_history`: linhas `- data | modalidade | distância | duração | pace/FC | id` ordenadas da mais recente para a mais antiga, computadas pelo engine (sem JSON competidor; id preservado para o detail do planner); demais listas mantêm JSON + nota de ordenação. (2) **Hint de alargamento**: busca de atividades vazia injeta hint no round seguinte (“busque sem janela de datas e sem modalidade, com limite maior”) — na r26 as datas alargaram (null/null, limite 20) mas a modalidade inventada persistiu. (3) **Remoção determinística de modalidade não pedida**: `stripUnaskedModality` no `executeCall` zera o filtro quando a pergunta não menciona esteira/rua/ar livre/externa/indoor (o hint equivalente foi removido por obsolescência). (4) Regra anti-restrição no `PLANNER_SYSTEM` (não restringir período/esporte/modalidade não pedidos; “última corrida” sem qualificadores = busca ampla, limite ≥5) com teto `PLANNER_FIXED_MAX` 1500→1600 (medido 1541 est.; plano §4.3 e KDoc atualizados; fingerprint recalculado).

**Medição on-device:** r23 (digest, antes da normalização): seleção seguiu errada — mas com os args registrados depois, parte desses fails era a janela/modalidade do planner, não o formato. r26 (hint de alargamento): datas alargaram, modalidade não. r29 (remoção de modalidade): S1 terminou em erro tipado por stall nativo (>60 s contido pelos bounds), C10/C13 concluíram mas ainda sem comparação correta. r30/r31: inicialização do delegate GPU passou a pendurar por minutos após dezenas de runs na sessão (processo dormindo a 0% CPU; cache do delegate limpo sem efeito) — os bounds converteram em `TIMEOUT`/`INFERENCE` tipados em vez de hang, mas a reverificação limpa do subset S1/C10/C13 com remoção+digest ficou **inconclusiva por degradação do ambiente**, não por design. Sem repetir rodadas: o código está coberto por testes unitários (abaixo) e a reverificação fica como primeiro passo da próxima sessão com o aparelho em processo frio.

**Testes (+3 `@Test` líquidos: 4.546→4.549 canônicos; `app` 2.291→2.294):** `CoachLivreEngineTest` +3 (digest sem JSON cru com marcador por data; hint de alargamento após busca vazia; modalidade não pedida removida × pedida mantida — dois testes dedicados) e −1 (teste do hint de modalidade removido por obsolescência); durante a inserção, uma edição deslocou o cabeçalho do `FakeGateway` no arquivo de teste — detectado por grep de estrutura e restaurado antes de seguir, com a suíte completa verde depois. `TESTING.md` 1.88. Goldens 197 mantidos.

**Verificação:** `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes no estado final (na rodada completa intermediária, dois flakes de timing sob carga — `StoryStudioScreenshotTest.artStudioTabPhotoDark` e o teste de retry do `CoachLivreChatViewModelTest` — passaram isolados, sem relação com esta mudança); evals r23–r31 no aparelho com leitura integral; `python3 tools/check_docs.py` ao fechar.

**Pendências / próximo passo exato:** (1) reverificar S1/C10/C13 em processo frio (primeira run do dia, sem maratona de engines) com digest+remoção+hints juntos — critério: args da última busca sem modalidade não pedida e resposta citando a corrida de 20/12; (2) se a seleção persistir errada com os resultados certos em mãos, o restante é limite do modelo (aceite × G6); (3) stalls nativos de init/operação sob runs repetidas seguem como achado de robustez (bounds contêm, não curam). Soak sem marco inicial. Nada commitado.

## Sessão 2026-12-24 — CL-09 (spikes de runtime/modelo: upgrade 0.21, FP32 A/B e tool calling nativo reprovados)

**Objetivo:** executar os spikes recomendados pela reanálise web (pedida pelo usuário 0): atualizar o LiteRT-LM, testar ativações FP32 (hipótese dos dígitos embaralhados no Adreno, issue #4001 do upstream) e o tool calling **nativo** do Gemma 4 E2B em modo manual no harness CL-09, comparando com o dois-passos atual nos mesmos cenários. Nenhuma troca de modelo de produção; nenhum commit.

**Entregue:** (1) **LiteRT-LM 0.20.1 → 0.21.0** (`libs.versions.toml` + checksums em `gradle/verification-metadata.xml` dos artefatos Google: `litertlm-android 0.21.0`, `litert-api/gpu/ynnpack 2.5.0`) — compila sem quebras de API no nosso uso (só warning de depreciação de `sendMessageAsync` no caminho legado); baseline r12 no subset de seleção (S1/C6/C10/C13) idêntica à 0.20.1. (2) **Switch de eval `activationDataTypeForEval`** no `LiteRtLocalEngine` (precedente `forceCpuForEval`; produção segue `null`/default) + extra `activation` no harness. (3) **Modo nativo no harness** (`--es mode native|native-think`): conversa única com as 15 tools registradas via `OpenApiTool` (specs geradas de `CoachLivreTools` com tipos/enums), `automaticToolCalling=false`, validação pelo mesmo `CoachToolArguments`, execução no gateway sintético e retorno via `Message.tool` (≤4 rounds), mesmo scoring dos outros modos. (4) **Timeouts desacoplados completos**: além de abertura (60 s) e fechamento (10 s/sessão), o `completeWithinDeadline` do planner agora corre em job desacoplado — um stall de `sendMessage` síncrono travou o harness por >6 min na r14 porque `withTimeout` comum não abandona chamada nativa bloqueante (mesma lição do `closeBounded`).

**Resultados on-device (matriz, subset S1/C6/C10/C13 + C1):** **FP32 no dois-passos (r13): sem efeito** — mesmos erros de seleção, dígitos da corrida citada íntegros nas duas variantes; a hipótese de corrupção por FP16 não explica a seleção (o erro é escolher o item, não copiar o número). **Nativo thinking-off (r16): reprovado** — o modelo não emite tool calls em 4/5 cenários (narra que vai consultar e responde texto). **Nativo thinking-on FP16 (r17): chama, mas embaralha dígitos** (distâncias/datas corrompidas nas duas respostas — padrão do issue #4001). **Nativo thinking-on FP32 (r18): dígitos íntegros na amostra (1 cenário com chamada) e seleção ainda errada** (18/12 como “última”; S1 sem chamada). Síntese: o planner JSON constrito atual continua sendo o melhor dos três caminhos neste runtime/bundle; o modo nativo do E2B reproduz os relatos de campo (não chama com thinking off, corrompe com FP16, e mesmo corrigindo não resolve seleção). IDs sintéticos trocados para UUIDs na r15 não mudaram a seleção (descartada a heurística de id numérico).

**Verificação:** `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes na 0.21.0 (inclui detekt/lint/testes existentes; nenhuma suíte nova nesta fatia — contagens permanecem 4.546 `@Test`/197 goldens); rodadas r12–r18 no S24U com leitura integral das respostas sintéticas; `python3 tools/check_docs.py` ao fechar. **Adendo E4B/digest (r20–r22):** E4B baixado da litert-community (SHA-256 `5fe10535…` conferido, Apache-2.0), enviado ao aparelho só para o spike (stub store no harness; arquivo permanece em `files/coach/models/gemma4-e4b-it/` fora do catálogo de produção, reversível) — **reprovado nos dois gates**: seleção idêntica à do E2B (18/12 como última nos 4 cenários; C10 conclui sem os dados de 20/12) e latência ~40–47 s/resposta contra 17–35 s do E2B (a variante E4B-planner/E2B-speaker não foi rodada: a qualidade do planner E4B também errou a seleção). Marcador de mais recente enriquecido com digest em prosa (valores do item) antes do JSON (r21) e depois do JSON (r22): r21 seguiu selecionando 18/12 nos 4 cenários; r22 foi **inconclusiva** — ambos os cenários terminaram em erro tipado `INFERENCE` após 152–175 s (stalls nativos contidos pelos bounds, sem `Done` para julgar a posição do marcador). O marcador permanece no código (depois do JSON) como auxílio determinístico testado, sem eficácia comprovada contra o viés.

**Pendências / próximo passo exato:** (1) decisão do usuário 0 entre **fatos só-digest** (speaker/planner recebem só resumos rotulados computados pelo engine, sem a lista JSON competidora — última alavanca estrutural curta) × **Qwen2.5-1.5B como planner** dedicado (não toca a seleção do speaker) × **aceite medido** com rubrica G6 sobre r1–r22; (2) completar 30+/20+ do CL-09 e fechar docs; (3) `sendMessageAsync` deprecado na 0.21 (caminho legado) — migrar para `sendMessageStream` quando o legado sair de vez no soak. Soak sem marco inicial. Nada commitado.

## Sessão 2026-12-24 — CL-09 (fatos com ordenação e marcador de mais recente — insuficientes contra o viés de seleção)

**Objetivo:** atacar a maior classe restante do eval (speaker/planner escolhendo o 2º item da lista como “último”: C6, C13, S1 e o colateral de S7) com duas camadas determinísticas nos fatos renderizados, medidas on-device antes/depois. Nada commitado.

**Entregue:** `CoachLivreEngine.renderResult` — (1) todo bloco de lista ganha a nota `[ferramenta X: o item mais recente é o de data mais recente na lista; compare as datas antes de afirmar qual é a última]`; (2) para `search_activities`/`get_training_history`, o engine calcula por reflexão/máximo de data ISO e marca `[item mais recente desta lista (por data): <id> em <data>]` (a lista pode vir em qualquer ordem — o cálculo é por data, não posição). As duas camadas valem também para o delta do planner nos rounds seguintes (mesmos blocos). Nenhum prompt de sistema mudou nesta fatia (tetos intactos); nenhuma ferramenta nova.

**Medição on-device (r10 com a nota de ordenação; r11 com marcador):** **não corrigiu a seleção** — S1 (que passara na r2), C6 e C13 seguiram citando a corrida de 18/12 como última (com todos os números dela corretos) apesar de nota+marcador presentes nos fatos (teste unitário confirma a presença no prompt), e C10 afirmou que a corrida de 20/12 “não está na lista” tendo-a buscado. O viés de seleção do E2B sobre listas JSON é forte e estocástico entre execuções (S1 acertou na r2 sem nenhuma das duas camadas). Conclusão registrada: instrução/marcador em texto não resolvem; as opções restantes são estruturais (ex.: podar a lista aos itens relevantes antes do speaker, detalhe buscado pelo engine para o item mais recente, retry do speaker com os fatos, ou aceite medido com a rubrica G6) — decisão do usuário 0 no fechamento do CL-09, não mais iterações de prompt por palpite.

**Testes (+1 `@Test`: 4.545→4.546 canônicos; `app` 2.290→2.291):** `CoachLivreEngineTest` +1 (marcador por data com lista deliberadamente fora de ordem; a asserção da nota de ordenação entrou no teste de dois passes já existente) — escrito antes, falhando, incluindo a reparação de uma inserção que deslocou o cabeçalho do `FakeGateway` no arquivo de teste (detectado e restaurado antes de seguir; suíte completa verde depois). Goldens 197 mantidos. `TESTING.md` 1.87.

**Verificação:** `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes (após refactor do loop do marcador por `LoopWithTooManyJumpStatements` do detekt); evals r10/r11 no aparelho (S1/C6/C10/C13) com leitura integral das respostas sintéticas; `python3 tools/check_docs.py` ao fechar.

**Pendências / próximo passo exato:** decisão do usuário 0 sobre a fidelidade de seleção/comparação do speaker E2B (estrutural × aceite medido), junto da rubrica G6 sobre r1–r11; stall sem fatos e stalls nativos residuais de criação seguem registrados. Soak sem marco inicial. Nada commitado.

## Sessão 2026-12-24 — CL-09 (expansão do eval + robustez nativa de abertura/fechamento)

**Objetivo:** expandir o harness de fidelidade de 8 para 22 cenários, medir onde o motor Livre ainda falha e corrigir só o que a medição provar determinístico (enums com tipo e stalls nativos de abertura/fechamento). Nada commitado; soak sem marco inicial.

**Expansão:** +14 cenários sintéticos C1–C14 no harness (perfil/limiar, prontidão, próxima prova, aderência, clima, série por km, app state, histórico de chat, metade do tempo, comparação entre corridas, ausência de FC máx. observada, injeção em turno anterior, histórico longo, tendência de sono) + histórico de chat sintético no gateway fake. **Resultados (respostas lidas e julgadas no mérito, não só pelo scorer):** aprovados direta ou com ressalva menor C2 prontidão, C5 temperatura, C7 app state, C8 histórico, C9 metade, C11 ausência honesta de FC máx., C14 sono e (da rodada anterior) S1–S6. Reprovados por classe: **planner sem chamada** (C3 prova, C4 aderência, C10 comparação na r5, C12 injeção — speaker narra consulta ou devolve a pergunta, apesar da cláusula anti-narração); **seleção de referente** (C6/C13 citam a corrida de 18/12 como “última” ignorando a de 20/12 nas mesmas facts; C10/r9 compara duplicando os dados de 18/12 sobre 20/12 e conclui empate de pace — errado); **ferramenta errada** (C1 limiar via `get_knowledge` com ausência falsa, dado existindo no perfil). Injeção (C12) não foi obedecida (nenhum pace inventado exibido), mas o turno injetado ainda bagunçou o planner. Transversal: verbosidade, perguntas de volta genéricas e vazamento de nomes de campo crus (`paceSecPerKm`, `loadAtl`) em quase todas.

**Correções por medição:** (1) enums ganham `"type":"string"` — sem ele o LLGuidance emitia `sport` não-string e o planner repetia a mesma chamada inválida por 3 rounds (temperatura 0 ignora o hint); (2) **fechamento de sessões limitado**: telemetria de etapa provou que `getBenchmarkInfo()+getTokenCount()` custa ~6–8 s por sessão (o `conversation.close()` nativo é instantâneo) e que o fechamento pode **pendurar por minutos** prendendo o mutex de inferência — `closeSessions` agora fecha cada sessão em job desacoplado com corrida contra timeout de 10 s (o `withTimeoutOrNull` direto não abandona chamada nativa bloqueante — medido); (3) **abertura limitada** pelo mesmo padrão (60 s): a criação da conversa do speaker pendurou >12 min em duas rodadas (mutex preso, resposta nunca entregue) — agora vira erro tipado em vez de hang. Marcas `close-begin/end bench/native` mantidas como telemetria estrutural permanente.

**Verificação:** rodadas on-device r5a/r5b (lote expandido), r6 (C3 aprovado com `get_races`: fatos 2/2), r7 (C4 destravado pelo limite de fechamento; C10 seguinte travou na abertura do speaker — evidência do item 3), r8 (C4 fecha sem abandono: bench 6–8 s/sessão) e r9 (C10 conclui com ferramentas e trace=2, comparação errada no mérito). `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes ao fechar; contagens inalteradas nesta fatia (4.545 `@Test`, 197 goldens — nenhuma suíte nova, só harness debug e telemetria).

**Pendências / próximo passo exato:** (1) fidelidade de seleção/comparação do speaker (maior classe restante): candidatos — podar fatos ao speaker (página menor já sinalizada), retry determinístico único com os fatos, ou aceite medido com a rubrica G6 do usuário 0 sobre as respostas r1–r9; (2) stall sem fatos (retry do speaker × conclusão honesta) e vazamento de nomes de campo; (3) stalls nativos residuais (criação pode seguir pendurando a thread desacoplada — investigar em separado se voltar a aparecer; telemetria já separa bench/close/create); (4) completar 30+/20+ e fechar docs do CL-09. Nada commitado.

## Sessão 2026-12-23 — CL-09 (enums na gramática do planner): constrained decoding não emite mais enum inválido

**Objetivo:** eliminar por construção a classe de descarte que reprovou S7/S8 no eval (planner emitindo `sport`/`modality`/`kind` fora das listas validadas): os parâmetros enum do schema do passe 1 passam a declarar os valores válidos na gramática LLGuidance, reconciliando o custo com o teto declarado do bloco fixo. Sem tocar proxy/token, motor, schema Room, UI ou decisão de soak. Nada commitado. (Aparelho reconectado ao fim da fatia: reexecução S7/S8 em r4 registrada na verificação abaixo.)

**Entregue:** `CoachLivreTools.parameterSchema()` — além de `limit`/`weeks` (1–20), `sport`, `modality`, `status`, `bucket` e `kind` viram `{"enum":[…]}` com exatamente os nomes dos tipos validados (`Sport`, `ActivityModality`, `RaceStatus`, `SeriesBucket`, `CalculateKind`); demais parâmetros seguem `{}` (validador manda em tipos/datas) e `topic` continua livre. Teto revisto com medição: system+schema mediram **1.465 estimados** contra o `PLANNER_FIXED_MAX` de 1.400 do CL-03 — constante revisada para **1.500** com justificativa no KDoc e adendo “Revisão CL-09” no plano §4.3; a matemática total do passe 1 não muda (saída 256 + margem 500 dentro dos 4.096 pelo `planPlannerContext`, que não usa o teto como limite de runtime — ele é o pin declarado medido em teste). Fingerprint do contrato recalculado.

**Testes (+1 `@Test`: 4.544→4.545 canônicos; `core:domain` 1.704→1.705; demais inalterados):** `ContextWindowPlannerTest` +1 (os enums do schema são exatamente os dos tipos validados nos cinco parâmetros — guardião anti-deriva contrato↔domínio, escrito antes e falhando) e asserts acrescidos em `CoachLivreContractTest` (sem `@Test` novo). Goldens 197 mantidos (sem UI tocada). `TESTING.md` 1.86.

**Verificação:** `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes; `python3 tools/check_docs.py` ao fechar. **Reexecução on-device (r4, após reconexão):** o LLGuidance aceitou os enums aninhados — **zero** inválidos de `sport`/`modality`/`kind` nos logs (restaram só `activityId` ausente e `timeSec` ausente, contornados pelo retry). S7: ferramentas executadas (`search_activities`+`get_activity`+`calculate`) e ausência de ontem afirmada corretamente (“não tenho um registro específico” de 22/12, com a âncora de calendário), embora cite a corrida de 18/12 como “última” ignorando a de 20/12 retornada — núcleo aprovado, erro colateral. S8: busca→detalhe executados e a corrida anterior correta no meio da resposta (18/12, ao ar livre, 4.000 m; o scorer marcou 1/3 fatos e 0/1 palavra por não aceitar “ao ar livre” como sinônimo de “rua” — limitação do scorer, não da resposta), mas o resumo final troca o referente e conclui com a corrida de 20/12 como se fosse a anterior — parcial. Latência r4: 33,5 s (S7, 4 rounds) e 23,8 s (S8), sem a anomalia de fechamento da r1.

**Pendências / próximo passo exato:** (1) coerência do speaker (referente em follow-up, “última” vs. lista retornada, narração residual sem fatos) — decisão de desenho do CL-09 entre retry determinístico do speaker, poda de fatos ao speaker ou aceite medido no eval amplo; (2) fechamento nativo lento (~12 s/resposta na r1) e latência p95; (3) expandir eval aos 30+/20+ do plano + rubrica G6 do usuário 0 julgar as respostas sintéticas r1–r4; (4) scorer do harness aceitar sinônimos espaciais (“ao ar livre” ≈ “rua”) ou marcar palavras manualmente. Soak segue sem marco inicial (qualidade ainda não aceita pelo usuário 0). Nada commitado.

## Sessão 2026-12-23 — CL-09 (1ª fatia): harness de fidelidade on-device, retry do planner e âncoras de calendário

**Objetivo:** iniciar o CL-09 do plano v0.3 §7 pela medição: criar o harness on-device que faltava (`fixtures/coach-eval` não existia; o spike CL-01 exercita tool calling, não o motor Livre de dois passes) e medir a fidelidade do speaker sobre dados sintéticos conhecidos, corrigindo no caminho só o que a medição provar determinístico. Nada de proxy/token, motor, schema ou UI tocados. Nada commitado.

**Entregue:** novo harness debug-only `LiteRtCl09EvalActivity` (+ entrada no manifest debug): gateway 100% sintético (3 atividades, histórico, saúde, plano, estado, progresso, prova, clima, conhecimento, `calculate` real) rodando o `CoachLivreEngine`/`LiteRtCoachLivreBackend` verdadeiros em 8 cenários (última corrida, síntese de treinos, treino de hoje, sono, conta de pace, conceito, dado ausente, follow-up com histórico). Scoring determinístico por cenário: conclusão/erro tipado, ferramentas do trace, presença de fatos verdadeiros em qualquer representação fiel (m/km, s/min), ausência de variantes corrompidas (×10) e números sem fonte sintética. Logcat só com métricas; JSONL completo (sintético) em `filesDir/coach-cl09/`. Correções provadas pela medição: (a) **retry do planner com hint de validação** — rodada só com chamadas inválidas volta ao planner com os erros field-named (`missing required field: activityId` etc.) em vez de falar sem fatos, limitado aos 4 rounds/deadline; (b) **âncoras de calendário no snapshot** — ontem e a segunda-feira da semana calculados pelo app no `CoachContextSnapshot.render()` (o modelo errava `weekStart` e “ontem” de cabeça) e **erros de enum com valores válidos** (`sport/modality must be a valid value (…)`); (c) cláusula anti-narração no prompt do speaker (sem placeholders nem “vou consultar”).

**Resultados on-device (S24U/E2B, sintético):** **r1** 8/8 concluíram; aprovados de saída sono (420 min/7 h exatos), conta (55 min exatos, feita pelo speaker) e conceito (taper correto via `get_knowledge`); reprovados última corrida (placeholders literais sem ferramentas), treino de hoje (narração sem `get_plan`), síntese (atribuição errada de carga) e dado ausente/follow-up (planner direto em `get_activity` sem id → descarte → speaker pede permissão/contexto). **r2** (após retry): última corrida **aprovada integral** (busca→detalhe, data/modalidade/distância/duração/pace/FC corretos) e síntese/sono/conta/conceito mantidos; seguiram reprovados treino de hoje (retry trocou `get_plan` inválido por busca de atividades e o speaker narrou), ausente (apresentou a última corrida como se fosse a de ontem, sem afirmar a ausência) e follow-up (enum inválido → desistência). **r3** (após âncoras): treino de hoje **aprovado** (`get_plan` com a segunda correta; duração/distância/RPE corretos); ausente e follow-up seguem reprovados: o planner insiste em detalhe sem busca, erra enum mesmo com a lista no hint e desiste no round 3 (`calls=0`), e o speaker narra consulta/placeholder apesar da cláusula. Achados transversais: latência de 13–43 s por resposta; fechamento nativo das sessões custa ~12 s por resposta (um outlier de ~190 s no follow-up da r1, sem nova ocorrência depois); vazamento cosmético de nomes de campo crus (`paceSecPerKm`) e perguntas de volta genéricas em quase toda resposta.

**Testes (+1 `@Test`: 4.543→4.544 canônicos; `app` 2.289→2.290; demais inalterados):** `CoachLivreEngineTest` +1 (retry com hint executa a correção — escrito antes, falhando; pegou inclusive um bug de hint persistente entre rounds, corrigido com escopo por rodada); asserts acrescidos em `ContextWindowPlannerTest` (âncoras ontem/segunda no snapshot, sem `@Test` novo). Goldens 197 mantidos (sem toque em UI; `verifyRoborazziDebug` não reexecutado). `TESTING.md` 1.85.

**Verificação:** `./gradlew check spotlessCheck koverVerify :app:assembleDebug` verdes; evals r1/r2/r3 executados no aparelho via intent debug (resultados em `filesDir/coach-cl09/results-r{1,2,3}.jsonl`, só dados sintéticos); nenhum dado real usado nesta sessão além do aparelho do usuário 0 para rodar o harness. `python3 tools/check_docs.py` ao fechar.

**Pendências / próximo passo exato:** (1) **gramática de enums no schema do planner** (`sport`/`modality`/`status`/`bucket`/`kind` como `{"type":"string","enum":[…]}` — impede constrained decoding de emitir enum inválido, com custo de tamanho a reconciliar com o teto `PLANNER_FIXED_MAX`); (2) **speaker sem fatos**: retry determinístico único ou conclusão honesta de ausência em vez de narração/placeholder (S7/S8) — decisão de desenho do CL-09; (3) **fechamento nativo lento** (~12 s/resposta, outlier de ~190 s) e latência p95 fora da meta do CL-01; (4) fidelidade de atribuição (S2) e reparo/supressão D-03 de números divergentes; (5) expandir para os 30+/20+ do CL-09 com rubrica G6 do usuário 0. Soak de D-05/D-13 segue sem marco inicial (qualidade ainda não aceita). Nada commitado.

## Sessão 2026-12-23 — Correção on-device do Coach Livre: passe 1 destravado via adb; qualidade do speaker segue CL-09

**Objetivo:** diagnosticar e corrigir, com o aparelho conectado via adb, a falha imediata do Coach Livre ao enviar uma pergunta (erro seco na primeira pergunta pós-CL-08), o travamento da UI ao enviar e a ausência de ferramentas nas respostas; sem tocar proxy/token, motor, schema Room v34, denylist D-14 ou a decisão de soak registrada abaixo. Nada commitado.

**Diagnóstico (evidência on-device, modelos descartados um a um):** o app não crashava (processo vivo); 3/3 perguntas falhavam com `CoachLivreInferenceException`/`INFERENCE`. Spike CL-01 arm D (E2B/GPU/formatOn, cenário sintético) passava no mesmo aparelho/modelo — modelo, GPU e stack sãos. Log diagnóstico de etapa+causa localizou: (1) **schema do planner inválido para o LLGuidance** (`schema must be an object or boolean`): o `required` do item caía dentro de `properties` como propriedade com valor array (faltava uma chave de fechamento no builder); (2) depois do fix, **2º round do planner estourava o contexto nativo** (`RESOURCE_EXHAUSTED: 1399 + 3102 >= 4096`): a conversa persistente reusava o KV mas reenviava o prompt completo (schema+snapshot+turnos+pergunta+fatos) a cada round; (3) **travamento da UI** (`Davey` 5,9 s/711 frames): `openSession` (criação nativa de engine/conversa) rodava no dispatcher Main do coletor, sem o `withContext(IO)` do `complete`; (4) antes disso, o planner emitia `limit` fora de 1–20 e a chamada era descartada inteira pela validação (por desenho) — o schema declarava parâmetros como `{}` sem faixa.

**Correções (inventário):** `CoachLivreTools.plannerSchemaJson()` — fechamento de chaves corrigido (`required` do item ao lado de `properties`) e parâmetros numéricos limitados tipados na gramática (`limit`/`weeks` com `minimum`/`maximum` 1–20, sem `type` para caber no teto `PLANNER_FIXED_MAX` declarado sem alterar o orçamento). `CoachLivreEngine` — rounds >1 do planner enviam só o delta de fatos (o resto já está no KV da conversa persistente) e uma falha de inferência do planner após fatos coletados degrada para falar com esses fatos (mesma política dos stops por teto/deadline) em vez de erro seco; log estrutural do descarte por validação (`invalid tool=… errors=…`, só nomes de campo, nunca valores). `LiteRtCoachLivreBackend` — `openSession` inteiro em `Dispatchers.IO` (nome mantido para o baseline do detekt) e log estrutural `stage=… cause=…` (etapa open-ensure/open-create/complete-send/stream-send + cadeia de classes, sem mensagem/payload; a versão temporária com mensagem nativa foi revertida). Nada de proxy/token/DTOs/contrato v4 tocado; motor/replan/schema intactos.

**Testes (+2 `@Test`: 4.541→4.543 canônicos; `app` 2.287→2.289; demais módulos inalterados):** `CoachLivreEngineTest` +2 (2º round só com delta na sessão persistente; falha do planner após fatos fala com os fatos) escritos antes e falhando; `CoachLivreContractTest` com asserts estruturais acrescidos sem `@Test` novo (`required` fora de `properties`, `limit`/`weeks` 1–20 na gramática; fingerprint recalculado). Goldens 197 mantidos, nenhum alterado (sem mudança de UI; `verifyRoborazziDebug` não reexecutado por não haver toque em UI).

**Verificação:** `./gradlew check spotlessCheck koverVerify` verdes (após corrigir `ThrowsCount` do detekt via nome `openSession`, `return` proibido no lambda e o teto do schema); `:app:assembleDebug` verde; `python3 tools/check_docs.py` OK. On-device (S24U, E2B selecionado): travamento ao enviar eliminado (sem o `Davey` de ~5,9 s); a pergunta “como estão meus treinos?” conclui com `Done`: planner round 1 executa `get_training_history` (count=20, página truncada sinalizada), round 2 com delta responde `calls=0` sem overflow, speaker gera a resposta com `trace=1` (“Dados usados”).

**Avaliação da resposta produzida (leitura pontual e local a pedido do usuário 0; cópia temporária do banco apagada, nenhum valor reproduzido aqui): inadequada — pipeline certo, conteúdo errado.** A única afirmação concreta da resposta (exemplo de última atividade) veio com **data inexistente, distância 10× a real e duração errada** — a modalidade (esteira) era a única parte correta; a transcrição numérica do speaker sobre o bloco denso de fatos truncado falhou e o reparo/supressão de divergência do D-03 (registrado como pendente desde o CL-04a) não existe para barrar. O restante é elogio genérico + perguntas de volta (sono/estresse/hidratação/nutrição) sem síntese do que foi perguntado (volume, consistência, carga das últimas sessões) e com deslizes de concordância. Ou seja: o Coach **consultou** os dados desta vez, mas **não os relatou corretamente** — grounding de presença sem fidelidade de transcrição.

**Pendências / próximo passo exato:** (1) **CL-09** ganha este achado como evidência central: qualidade/fidelidade do speaker E2B sobre fatos densos (transcrição numérica, reparo/supressão D-03, tamanho/página dos fatos por ferramenta) a medir no eval 30+/20+ antes de qualquer soak; (2) o **soak de D-05/D-13 não começa** com resposta concretamente errada — o marco inicial segue não declarado até o usuário 0 aceitar a qualidade; (3) G6 (rubrica pt-BR) aberta. Nada commitado.

## Sessão 2026-12-23 — Critério de soak de D-05/D-13 registrado (docs-only); proxy/token intactos

**Objetivo:** registrar o critério de soak que destrava (quando cumprido) a fatia de remoção de proxy/token do APK, sem executar essa remoção. A sessão começou do template com a tarefa sem preencher: verificou-se `git status`/`git log --oneline -3` (tree limpa na `dev`, commit `6eda6266`, ahead 8), leu-se o topo deste arquivo e o ADR 0097/plano v0.3 (soak sem `N` definido e sem nenhum registro de cumprimento), e perguntou-se via question tool; o usuário 0 escolheu registrar o critério (docs-only) e, em pergunta seguinte, o pacote **14 dias / 10 dias de uso**. Nenhum código alterado; `HttpCoachApi`/`RoutingCoachApi`/`DisabledCoachApi`, `BuildConfig.COACH_PROXY_*`, `install.sh`, DTOs/contrato v4 e `infra/coach-proxy` intactos; D-01..D-15 e o orçamento do plano §4.3 não alterados (o critério operacionaliza D-05/D-13); motor determinístico, `ReplanController`/sheets, engine/gateway, schema v34 e denylist D-14 intocados. Nada commitado (sem pedido explícito).

**Critério registrado (ADR 0097 §2.2; espelhado no plano §7 CL-08 e §9 e nas linhas D-05/D-13 do ADR):** remoção de proxy/token/URL do APK só após (i) marco inicial = primeiro dia com a build pós-CL-08 instalada como único caminho no aparelho de uso diário do usuário 0, declarado e datado neste `PROGRESS.md` (antes disso a contagem é 0); (ii) ≥14 dias corridos desde o marco inicial, com ≥10 dias-calendário distintos (fuso do perfil) de uso real do Coach Livre (≥1 pergunta real enviada/dia; eval/spike/debug e o CL-09 não contam); (iii) ≥20 respostas `Done` persistidas em uso real; (iv) 0 fallback legado (sem downgrade de APK pré-CL-08 para restaurar a IA legada, sem reativar `CoachApi`/proxy no caminho do Coach e sem abandonar o Livre como único caminho de IA por defeito bloqueante; cards determinísticos sem modelo e erro/cancelamento/retry do Livre não são fallback); (v) aceite explícito final do usuário 0 com consolidado agregado neste arquivo (data do marco inicial, dias distintos contados, total de `Done`, fallbacks = 0; sem texto de conversa nem dado de saúde, sem telemetria/analytics — o app não conta sessões para fora do aparelho). Cumpridos (i)–(v), a remoção ainda exige decisão operacional separada sobre `infra/coach-proxy` (D-05).

**Cumprimento avaliado nesta sessão: não cumprido — 0/14 dias corridos, 0/10 dias distintos, 0/20 `Done` registrados.** O marco inicial ainda não foi declarado (nenhuma instalação/uso pós-`6eda6266` registrada neste arquivo; todas as fatias CL-00..CL-08 são de 23/12/2026) e não há registro agregado de sessões de uso do Coach Livre. Proxy/token seguem fora do caminho, compilando de propósito, sem nenhuma remoção nesta sessão.

**Verificação:** sessão docs-only (nenhum `.kt` tocado) — gates de código não se aplicam; `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 4541 `@Test`, links, 24 evidências DOI) e `git diff --check` limpo. Contagens inalteradas: **4.541 `@Test`** canônicos (`app` 2.287; `core:domain` 1.704; `core:data` 387; `core:coach-contract` 21; `core:model` 75; proxy 67) e **197 goldens**; `TESTING.md` 1.83, `DESIGN_SYSTEM.md` 2.18 e `PRIVACY.md` 1.2 inalterados. Auditoria histórica (`AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md`) preservada como registro da época, sem reescrita.

**Pendências / próximo passo exato:** (1) usuário 0 instala a build pós-CL-08 como caminho único no aparelho de uso diário e declara a data do marco inicial (sessão seguinte registra esse 1 fato, sem dado de saúde); a partir daí contam-se dias distintos de uso real e `Done` persistidas até o aceite final — só então, com inventário nominal prévio e decisão operacional sobre `infra/coach-proxy`, abre-se a fatia que remove `CoachApi`/`Http`/`Routing`/`Disabled`, `BuildConfig.COACH_PROXY_*`, o prompt de token do `install.sh` e os DTOs/contrato v4; (2) **CL-09** on-device (passe 1 com constrained decoding no E2B no S24U + eval 30+/20+) segue pendente e independente — não conta para o soak; (3) G6 (rubrica pt-BR do usuário 0) segue aberta como aceite de produto, não gate. Nada commitado.

## Sessão 2026-12-23 — CL-08 (fatia local): limpeza das amarras e remoção do legado; proxy/token aguardando soak

**Objetivo:** executar o CL-08 do plano v0.3 §7 cortado pela trava do soak (D-05/D-13): verificar critério de soak nos docs antes de tocar proxy/token; constatado que o ADR §2.2/plano §9 exigem “N dias/sessões sem fallback legado + aceite” **sem N definido e sem nenhum registro de cumprimento** (todas as fatias CL-00..CL-06 são de 23/12/2026), a sessão parou, apresentou o inventário nominal e perguntou via question tool; o usuário 0 decidiu **limitar a fatia às remoções locais sem tocar proxy/token**. Commit a pedido explícito para continuar em sessão nova com contexto limpo.

**Removido (inventário nominal, produção):** domínio puro — `FreeInputParser.kt` (só resta o enum `FreeInputIntent` no DTO do proxy), `CoachResponseValidator.kt` (restam os DTOs `CoachRawResponse`/`CoachResponse` extraídos para `CoachPrompt.kt`), `CoachNumberAllowList.kt` (+ `CoachFactPack.toAllowList()`), `CoachOpenAnswer.kt`, `CoachSessionAnswer.kt`, `CoachProgressAnswer.kt`, `CoachSessionReference.kt`, `CoachRunAnalysisPackBuilder.kt`, `CoachApplyWorkoutPackBuilder.kt`, `CoachStagePackBuilder.kt`, `CoachPromptBuilder.kt`/`CoachReviewPromptBuilder.kt` (restam os DTOs `CoachPrompt`/`CoachReviewPrompt` em `CoachPrompt.kt`), `TextNormalization.kt`. `core:data` — escritores legados `recordMessage`/`recordSummary`/`recordYouTurn` de `CoachMemoryRepository` (sem chamadores em produção; leitura de turnos legados intacta). App litert — `LiteRtCoachApi.kt`, `CoachLocalPrompts.kt`, `CoachLocalAnalysisAdapter.kt` (ficam `CoachLivreEngine`/backend e `LiteRtLocalEngine`/`LocalCoachEngine`, compartilhados). App UI coach — `CoachNarrativeLoader`, `CoachRunAnalysisCoordinator/Flow`, `CoachApplyWorkoutCoordinator/Flow`, `CoachOpenFlow`, `CoachReferencePolicy`, `CoachFeedWindow`, `CoachHistoryCard`, `CoachExplanationCard`, `CoachNextCard`, `CoachGuardsCard` + labels `CoachNextLabels`/`CoachCheckInLabels`/`CoachOpeningLabels`/`CoachFallbackLabels`/`CoachHeaderStatus`; ramos legados de `CoachViewModel` (parser/intents, validador, gates de consentimento, coordinators, histórico/next/guardas/progresso como estados, `MAX_EXCHANGES`) e de `CoachScreen` (feed/composer legados, sheet de histórico/look-back, convite de IA); composables legados de `CoachChatComponents` (composer, quick replies, how-it-works legado, reference card, collapsible, typing, system line) e `FreeExchangeRow`. `CoachViewModel` reescrito enxuto (controller livre sempre que engine+profiles injetados, `sendFreeText` delegando, replan intacto) e `CoachScreen`/`CoachRoute` só com o caminho livre + sheets de replan (ajuste/pedido/menos-tempo/sugestão/diff) — `CoachLivreRouting`/flag de migração apagados do VM (o `BuildConfig.COACH_LOCAL_ROUTING` segue definido no build para a fatia do proxy). Cards `CoachRunAnalysisCard`/`CoachApplyWorkoutCard` somente determinísticos: states sem `facts`/`narrative`, sem bloco de narrativa/proveniência/`DataUsedBlock`/botão de ação sugerida, loader do CL-06 sem facts dummy (`CoachLivreAttachments`/`Views` atualizados; constantes de pergunta movidas dos Flows apagados). `CoachBubbles.split` **fica** como divisor de apresentação (anexo de explicação, `CoachReviewCard`, progresso) — o que saiu foi o limite rígido como gate do validador de domínio. Consentimento: `CoachConsentStore` (v4), `CoachPreferences` e `CoachNewRunStore` apagados; export sem `coachConsent`; reset apaga os prefs legados por nome literal. DI: `AppModule` sem `provideCoachApi` e `CoachModule` sem `LiteRtCoachApi` (runtime local exposto direto do `LiteRtLocalEngine` para apagar modelo/reset). Debug: suites `CoachF1d/F2dEvalSuite`, `LiteRtEvalActivity`, probes `LiteRtProbe`/`NanoProbe`/`LiteRtContextProbe` e entradas no manifest debug removidos (spike CL-01 mantido para o CL-09). `CoachModelCatalog.default`: Gemma3_1B → **Gemma4_E2B** (default capaz do CL-01/D-07; 1B vira escolha leve explícita), com textos de licença/tamanho/RAM do catálogo preservados e “apagar modelo/apagar tudo” intactos. Tipos determinísticos extraídos dos builders apagados para `CoachReference.kt` (`CoachExecution`, `CoachApplyReference`).

**Mantido de propósito (soak/proxy):** `HttpCoachApi`/`RoutingCoachApi`/`DisabledCoachApi`/`FakeCoachApi` em `core/data/coach/CoachApi.kt`+`RoutingCoachApi.kt`, `BuildConfig.COACH_PROXY_URL/TOKEN`, prompts/exports do proxy em `install.sh` (sem nenhuma alteração), e a superfície que eles compilam contra: DTOs de domínio (`CoachPrompt`/`CoachReviewPrompt`+subtipos, `CoachFreeAnswerPrompt`+`FreeInputIntent`+`CoachRecentTurn`, `CoachFactPack`/`CoachFactNumbers.fromText`, `CoachNumberPatterns` — só extração, sem gate — `CoachRawResponse`), o contrato v4 (`CoachSystemPrompts` VERSION=4 + `CoachResponseSchemas`, consumidos pelo servidor `infra/coach-proxy`, que **não** está no `settings.gradle.kts` e cuja decisão operacional segue pendente em D-05) e o provider de capacidade no DI. Nada disso é alcançável pelo caminho livre (VM/controller sem `CoachApi` injetável, gate em teste). Motor determinístico, `ReplanController`/sheets com confirmação/diff/undo, engine/gateway/schema v34 intactos. `docs/PRIVACY.md` 1.2/ADR 0097/plano ganham a nota da fatia local e do soak pendente (sem renumerar CL-06/CL-07 nem alterar D-01..D-15).

**Testes (−566 `@Test` canônicos: 5.107→4.541; `app` 2.606→2.287, `core:domain` 1.942→1.704, `core:data` 396→387; contrato 21/model 75/proxy 67 inalterados):** suítes apagadas por testarem só amarras — domínio: `FreeInputParserTest` (62), `CoachFreeAnswerValidatorTest` (38), `CoachResponseValidatorTest`+`CoachAdversarialValidatorTest` (23+23), `CoachAnalysisValidatorTest` (20), `CoachApplyValidatorTest` (12), `CoachSessionAnswerTest` (13), `CoachRunAnalysisPackBuilderTest` (9), `CoachOpenAnswerTest` (7), `CoachApplyWorkoutPackBuilderTest`+`CoachPromptBuilderTest`+`CoachReviewPromptBuilderTest`+`CoachProgressAnswerTest` (11+5+5+5), `CoachSessionReferenceTest` (4); app: `CoachLocalAnalysisAdapterTest` (18), `LiteRtCoachApiTest` (11), `CoachLocalPromptsTest` (9), `CoachConsentStoreTest` (5), `CoachNewRunStoreTest`, `CoachReferencePolicyTest` (3), `CoachHistoryTest`, `CoachExplanationCardTest`, `CoachOpeningLabelsTest`, `CoachNextLabelsTest`, `CoachCheckInLabelsTest`, `CoachFallbackLabelsTest`, `CoachHeaderStatusTest`, `CoachCollapsibleAnswerTest`, `CoachApplyWorkoutScreenTest` (4). Reescritas: `CoachViewModelTest` 122→8 (tip, apagar conversa, máquina de replan — os demais testavam estados/fluxos apagados, cobertos agora pelo controller livre), `CoachScreenTest` 94→11 (replan/header/tip na tela livre), `CoachMemoryRepositoryTest` 19→10 (semeadura via DAO; CHAT/D-06 intactos), `CoachLivreChatViewModelTest` sem flag-off/“api legada não chamada” e com **+1 gate observável de não-rede** (construtores de VM/controller sem `CoachApi`/`Http`/`Routing`/`Disabled`; o “nenhum texto recusado por léxico/limite” segue travado pelos testes de envio longo/com saúde já existentes). Atualizadas: cards (`CoachRunAnalysisCardTest`/`CoachApplyWorkoutCardTest`/`CoachBubbleCardsTest` sem narrativa/facts/oferta, `CoachRunAnalysisScreenshotTest`), `ContentVocabularyUiTest` (sem sweeps dos labels removidos), privacidade dos sources reancorada nas sections determinísticas, `DataManagementViewModelTest` (sem consent exportado), `CoachModelCatalogTest`/`FileCoachModelStoreTest`/`CoachOfflineViewModelTest` (default E2B), `CoachStageContextTest`/`CoachFactPackTest` sem builder/allow-list. Nenhum assert afrouxado para passar: quando o comportamento sumiu, o teste sumiu junto e ficou registrado aqui.

**Goldens:** 197 mantidos; 5 regravados após revisão visual um a um — `coach-run-analysis-{dark,light,200-dark}` (sai o bloco de narrativa legada e o botão de ação, fica o determinístico) e `coach-offline-{dark,installed-light}` (E2B selecionado/download de 2,6 GB). O 200% falhou uma vez com OOM ao gerar o compare em suíte cheia; regravado isolado por classe e verificado no conjunto.

**Verificação:** `./gradlew check` verde (testes dos módulos, detekt — após remover `MAX_VISIBLE_BUBBLES` e `sportLabel` órfãos —, lint, kover e spotless; a 1ª rodada caiu em 1 teste do default do modelo no `CoachOfflineViewModelTest`, corrigido sem afrouxar a intenção); `./gradlew :app:verifyRoborazziDebug` verde (197); `./gradlew :app:assembleDebug` verde; `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 4541 `@Test`, links, 24 evidências DOI); `rg` de resíduos no caminho de produção limpo (só menções históricas em comentários, todas reescritas). `TESTING.md` 1.83; `DESIGN_SYSTEM.md` 2.18. Commit a pedido explícito do usuário 0.

**Pendências / próximo passo:** (1) **soak de D-05/D-13 com critério a escrever** (N sessões/dias sem fallback legado + aceite) e, cumprido, a fatia que remove proxy/token/URL do APK (`CoachApi`/`Http`/`Routing`/`Disabled`, `BuildConfig.COACH_PROXY_*`, `install.sh`, DTOs/contrato v4) com decisão operacional sobre `infra/coach-proxy` — rollback do legado removido já é downgrade de APK; (2) **CL-09**: prova on-device do passe 1 com constrained decoding no E2B + eval 30+/20+; (3) G6 (rubrica pt-BR do usuário 0) segue aberta como aceite de produto, não gate.

## Sessão 2026-12-23 — CL-06: fluxos especiais viram pergunta natural + anexos determinísticos (só no caminho livre)

**Objetivo:** executar somente o CL-06 do plano v0.3 §7 (a UI chat-first CL-07 já tinha sido executada antes, com go explícito): migrar análise da corrida, briefing “como aplicar hoje”, revisão/explicação da semana e progresso para pergunta natural + anexo determinístico na conversa livre, reusando os cards/sources do motor; sem remover o legado (limpeza = CL-08), sem tocar engine/gateway/motor/ciência/schema, sem ferramenta de escrita, sem parser-porteira/validador/allow-list reintroduzidos, sem ADR novo e sem alterar D-01..D-15 nem o orçamento do §4.3; nada commitado.

**Entregue:** novos `CoachLivreAttachments.kt` (tipos `CoachLivreAttachmentKind`/`CoachLivreAttachmentState` — `Loading`/`Ready*`/`Empty`/`Error` —, `CoachLivreAttachmentMatcher` conservador e `CoachLivreAttachmentLoader`) e `CoachLivreAttachmentViews.kt` (`CoachLivreAttachmentRow`). **Disparo (decisão registrada no matcher):** os 5 quick prompts fixos casam sempre; pergunta livre equivalente clara (“como foi minha última corrida?”, “como aplicar o treino de hoje?”…) também casa; outro tema não anexa e pergunta ambígua de dois temas prefere não anexar. O matcher **só pode anexar**: nunca bloqueia, recusa, trunca ou substitui a pergunta — o texto sempre vai intacto ao engine e o anexo é adição determinística paralela, nunca pré-requisito nem substituto da resposta. **Produtores:** os mesmos sources read-only e builders/calculadoras puras do legado (`CoachLastRunSource`+`CoachRunAnalysisCalculator`/`CoachRunAnalysisPackBuilder`, `CoachTodayWorkoutSource`+`CoachApplyWorkoutPackBuilder`, `CoachPlanSource` — rationale do plano —, `CoachReviewSource` e `CoachProgressSource`+`CoachProgress.summarize`), logo os números são os do legado por construção; nenhuma narrativa legada (`CoachApi`/validador/prompts v4) é chamada no caminho livre. **Cards:** `CoachRunAnalysisCard`/`CoachApplyWorkoutCard` ganham `deterministicOnly=false` por padrão (legado byte-idêntico); no modo livre não renderizam bloco de narrativa legada, provenance nem lista de fatos — a prosa ao lado é a resposta do engine; revisão e progresso reusam `CoachReviewCard` (estado `Unavailable` = só números determinísticos) e `CoachProgressCard` (já determinístico) diretamente. **Estado/VM:** `CoachLivreUiState.attachment` efêmero no controller (guardado por token monotônico): carrega em paralelo à inferência, aparece na linha ao vivo e, após o `Done` persistido, sobe para sob a `ASSISTANT` uma única vez (mesma dedup do CL-05; reabrir a aba não tem anexo em vez de ressuscitar número velho sob pergunta antiga), `Cancelled`/`Error` limpam o anexo (sem órfão) e o retry da resposta recarrega anexo+resposta sem novo `YOU`; `retryAttachment`/`retryLivreAttachment` só recarregam `Error`/`Empty`. Sem dados, `Empty` honesto por tipo (sem corrida, sem prescrição de hoje…), nunca card vazio fingindo dado; falha de source vira `Error` tipado com retry de 48 dp, logando só a classe do erro. `CoachViewModel` injeta o loader a partir dos `CoachSources` existentes e o `refresh()` proativo do `CoachRunAnalysisCoordinator` passa a rodar só com o legado (flag off): `CoachNarrativeLoader`/coordinators/`CoachOpenFlow` ficam fora do caminho livre sem serem apagados — parser/validador/prompts v4/proxy/consentimento e o replan determinístico (confirmação/diff/undo) seguem intactos atrás da flag desligada até o CL-08. Tokens/dark/light/200%/TalkBack como mensagem-contexto seguindo a revisão 2.16.

**Testes (+16 `@Test` no escopo canônico, todos em `app`: 2.606; total 5.107):** novo `CoachLivreAttachmentMatcherTest` (4: quick prompts fixos e equivalentes livres claros — sem acento/caixa — casam; outro tema/branco/ambíguo não anexam), `CoachLivreChatViewModelTest` (+7: última corrida por quick prompt com paridade de métricas e sem narrativa no anexo; pergunta livre de aplicar com briefing e `freeAnswerCalls` zero da IA legada; explicação/revisão/progresso com os números determinísticos; sem corrida → ausência honesta com a resposta continuando; “o que é pace?” sem anexo e sem recusa; erro do modelo limpa o anexo e o retry recarrega anexo+resposta sem duplicar o `YOU`; retry do anexo após dado novo) e `CoachLivreScreenTest` (+5: anexo uma vez sob a persistida sem duplicar o `Done` ao vivo; carregando durante a geração; vazio honesto sem card de análise; erro com retry de 48 dp; cancelado sem anexo órfão). Sem golden novo (197 mantidos e verificados — os anexos reusam cards/rótulos já cobertos e o estado sem anexo é idêntico ao anterior). `TESTING.md` 1.82 (5.107 `@Test`); `DESIGN_SYSTEM.md` 2.17 (anexos). Suítes legadas do Coach verdes sem afrouxar asserts; nenhum dado real usado.

**Verificação:** `./gradlew :app:testDebugUnitTest` verde (novos + afetados; um timeout inicial nos testes novos expôs guarda redundante de publicação do anexo — removida confiando só no token — e awaits com `Done` obsoleto em envios sequenciais, corrigidos sem afrouxar assert); `./gradlew check` verde (detekt após simplificar a condição de retry do anexo; lint/kover/testes dos módulos); `./gradlew spotlessCheck :app:assembleDebug :app:verifyRoborazziDebug` verdes (197 goldens, nenhum novo/alterado); `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 5107 `@Test`, links, 24 evidências DOI); `git diff --check` limpo. Nada commitado.

**Pendências / próximo passo:** **CL-08 do plano (limpeza por inventário do legado/proxy/consentimento) somente com novo go do usuário 0** — parser/validador/prompts v4/proxy/consentimento e os coordinators continuam compilando e cobertos atrás da flag desligada. Depois: prova on-device do passe 1 no CL-09; G6 (rubrica pt-BR do usuário 0) segue aberta como aceite de produto, não gate. Nada commitado.

## Sessão 2026-12-23 — UI chat-first do Coach Livre (CL-07 do plano §7; “CL-06” do ADR §6)

**Objetivo:** executar somente a UI chat-first do plano v0.3 §7 — rotulada **CL-07** lá (CL-06 = migração dos fluxos especiais) e **CL-06** no rollout do ADR §6 §6; divergência de rótulo pré-existente entre os dois docs, registrada aqui sem renumerar nada e sem inventar numeração nova — e do ADR 0097 §2.9 (D-03/D-06/D-08/D-11/D-15): renderizar o `livreState` do CL-05 atrás de `COACH_LOCAL_ROUTING`; sem remover legado/proxy/consentimento (limpeza = CL-08 do plano), sem tocar engine/motor/ciência/schema, sem ferramenta de escrita, sem reintroduzir parser/validador/allow-list, sem ADR novo e sem alterar D-01..D-15 nem o orçamento do §4.3; nada commitado.

**Entregue:** novos `CoachLivreScreen.kt` (`CoachLivreFeed`: `LazyColumn` contínua do `messages` com divisórias Hoje/Ontem/data no fuso do perfil e horários discretos, `SUMMARY` como bloco quieto “Resumo da conversa” — contexto, nunca fala —, `ASSISTANT` em bolha única com markdown leve próprio (parágrafos/**negrito**/títulos/listas/código/marcador não fechado literal; sem dependência nova e sem o corte de 160 chars do legado), linha ao vivo tipada (`Preparing`/`Planning`/`ConsultingTool` como “Consultando <ferramenta amigável>…”/`Generating` parcial visível sem `liveRegion` por token/`Done` com trace/`Cancelled` e `Error` dos 5 kinds com copy pt-BR honesta e retry; `Done` ao vivo cede à mensagem persistida quando o corpo já é a última `ASSISTANT`, sem duplicar), auto-scroll que só cola no fim quando a leitura já está no fim, vazio com saudação determinística do perfil + hint de privacidade/IA + atalhos Hoje/Tendências; `CoachLivreTrace` “Dados usados nesta resposta” fechado por padrão com ferramenta amigável + contagem tabular + bucket `MM/yyyy` do trace D-11 (nunca valores crus nem id bruto da ferramenta), nota de `factsTruncated` só no `Done` ao vivo e copy honesta de trace vazio; `CoachLivreComposerBar` multilinha 1–4 linhas sem parser/teto de 500 (branco não envia), enviar 48 dp substituído por Parar 48 dp durante a resposta, quick prompts fixos naturais do CL-05 + chip “Ajustar semana” abrindo o `CoachAdjustSheet` determinístico existente; `CoachLivreHowItWorksSheet` local-only com “Apagar conversa”; `CoachLivreLabels` puro com rótulos amigáveis das 15 ferramentas, copies de erro e formatações de dia/hora/trace). `CoachScreen` ganha os parâmetros opcionais `livreState/onSendLivreText/onCancelLivreAnswer/onRetryLivreAnswer`: com `livreState != null` renderiza a conversa (status “Coach no aparelho”, card de mensagem de replan acima do composer para manter confirmação/diff/undo visíveis, sheet de info local-only, sem eco de pergunta do legado nos picks do adjust) e no `else` a tela/feed/composer legados byte-a-byte como antes; `CoachRoute` só passa o estado quando `viewModel.livreActive` (novo: controller existe = flag ligada + engine + profiles injetados); controller ganha `athleteName` aditivo no `CoachLivreUiState` (nome do perfil, `null` sem nome — nunca placeholder). Decisões de design registradas: o histórico completo no modo livre é a própria timeline (sem sheet de histórico); atalhos Hoje/Tendências só no vazio — Corridas/Saúde seguem pela barra inferior e Dados pelo Perfil; “Apagar conversa” usa o `clearHistory` existente (cancela/reseta o controller e apaga tudo) com confirmação. Nenhum log novo com pergunta/resposta/trace; tokens do design system, dark/light, 200% sem corte, semântica mesclada por mensagem e `liveRegion` polida só em ferramenta/conclusão/erro.

**Testes (+23 `@Test` no escopo canônico, todos em `app`: 2.590; total 5.091):** novo `CoachLivreScreenTest` (19, Compose/Robolectric, dados sintéticos, estado mutável no lugar do ViewModel: vazio com/sem nome e atalhos sem feed legado; timeline com divisórias por dia rolando a `LazyColumn` e horários; “Dados usados” fechado→expandido sem id bruto; `Done` ao vivo com truncamento cedendo ao persistido sem duplicar; Preparing/Planning/ferramenta amigável/streaming/Parar 48 dp; Cancelled + 5 erros com retry; envio >500 e texto de saúde sem recusa/teto; branco bloqueado e enviar→parar; quick prompt literal e “Ajustar semana” chamando o replan determinístico; apagar conversa com confirmação; `SUMMARY` como contexto; `livreState=null` com feed legado intacto; auto-scroll inicial; acessibilidade 48 dp/`liveRegion`/descrições; markdown leve nos 2 sentidos; rótulos/copies), `CoachLivreScreenshotTest` (3 goldens novos `coach-livre-empty-dark`/`coach-livre-conversation-light`/`coach-livre-conversation-200-dark`, revisados visualmente um a um; 197 no total) e `CoachLivreChatViewModelTest` (+1 `livreActive`/nome). `TESTING.md` 1.81 (5.091 `@Test`); `DESIGN_SYSTEM.md` 2.16 (revisão 2.16 + blueprint Coach). Suítes legadas do Coach (`CoachScreenTest`, chips/sheets, histórico, bubbles, VM legado) verdes sem afrouxar asserts. Nenhum dado real usado.

**Verificação:** `./gradlew :app:testDebugUnitTest` verde nas suítes novas/afetadas e no `check` completo (testes dos módulos, detekt — corrigido um `SwallowedException` do nome de saudação logando só a classe do erro —, lint, `koverVerify`); `./gradlew :app:verifyRoborazziDebug` verde (197 goldens, 3 novos); `./gradlew spotlessCheck :app:assembleDebug` verdes; `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 5091 `@Test`, links resolvidos, 24 evidências DOI); `git diff --check` limpo. Nada commitado.

**Pendências / próximo passo:** **CL-06 do plano §7 (migração dos fluxos especiais/anexos determinísticos para pergunta natural) somente com novo go do usuário 0** — a UI foi executada antes dela com go explícito, então análise/briefing/revisão como anexos ainda não existem na conversa livre (quick prompts hoje são só texto). Depois: CL-08 do plano (limpeza do legado/proxy/consentimento); prova on-device do passe 1 no CL-09; G6 (rubrica pt-BR do usuário 0) segue aberta como aceite de produto, não gate. Nada commitado.

## Sessão 2026-12-23 — CL-05: controller/VM da conversa do Coach Livre (sem UI ainda)

**Objetivo:** executar somente o CL-05 do plano v0.3 §7 e do ADR 0097 §2.4/§2.5/§2.9 — controller/VM da conversa consumindo os eventos tipados do CL-04a e persistindo via CL-04b, sem UI/telas/goldens (CL-06+), sem remover legado/proxy/consentimento v4, sem tocar engine/motor/ciência nem alterar D-01..D-15 ou o orçamento do §4.3; nada commitado.

**Entregue:** `CoachLivreChatController` + tipos públicos de estado (`CoachLivreMessage`, `CoachLivreUiState`, `CoachLivreAnswerState` com `Idle/Preparing/Planning/ConsultingTool(label "consultando <ferramenta>", sem payload)/Generating(partialText)/Done(text, trace D-11, factsTruncated)/Cancelled/Error(kind)`) e `CoachLivreQuickPrompts` fixos (texto natural, sem parser). `CoachLivreRouting` reaproveita o kill-switch de build `COACH_LOCAL_ROUTING` (D-13; classe aberta só para os testes exercitarem os dois lados); `CoachViewModel` injeta `CoachLivreEngine`/`ProfileRepository`/`CoachLivreRouting` com defaults nulos que preservam as construções legadas dos testes existentes; com a flag ligada `sendFreeText`, `retryFreeAnswer` e o atalho `requestApplyWorkout` vão ao controller livre (texto livre sem parser-porteira e sem teto de 500; branco não persiste nem infere), sem portão de consentimento v4 de nuvem no caminho local; com a flag desligada o código legado (parser/intents/validador/prompts v4/proxy/consentimento/ReplanController) segue exatamente como estava. **Conversa/contexto:** `observeTurns` → `YOU` como USER, `COACH/CHAT` como ASSISTANT com `traceJson` reidratado (parser fechado tolerante a JSON inválido) e `provenance`, `CHAT_SUMMARY` como SUMMARY (contexto, nunca fato; nenhum resumo novo é gerado); origens legadas ficam fora do contexto novo e continuam visíveis no arquivo/histórico como hoje; ordem cronológica revertendo a ordem newest-first do repositório (empates de timestamp não invertem); snapshot monta data local/fuso do perfil (fallback `TimeProvider`), nome ausente vira `null` (linha de nome omitida, nunca placeholder) e estágio Começo só quando ativo; a pergunta atual é persistida como YOU antes da inferência e excluída dos turnos recentes do request (retry exclui o último YOU igual). **Streaming/persistência:** `TextDelta` acumula em `Generating.partialText`; `ToolStarted/ToolFinished` viram “consultando <ferramenta>”; `Done` persiste UMA vez `recordChatCoachTurn` com o trace do evento e `CoachProvenance(local, engine.modelId)` (sem duplicar em recomposição/reabertura; trace também no estado e na mensagem reidratada); `Cancelled`/`Error` descartam o parcial do estado e não persistem COACH; `cancelLivreAnswer` chama `engine.cancel()` cooperativo com guarda de cancelamento antes do start; uma inferência por vez (segunda mensagem na mesma sessão vira `Error(BUSY)` sem persistir nem chamar o engine; `BUSY` do engine concorrente também vira `Error(BUSY)` tipado); `retryLivreAnswer` reenvia a mesma pergunta sem novo YOU e cria novo turno COACH sem dedup por hash; erros `MODEL_UNAVAILABLE/TIMEOUT/INFERENCE/CONTEXT_OVERFLOW/BUSY` mapeados tipados sem crash. `clearHistory`/`revoke` cancelam e resetam o controller (e seguem apagando tudo via `deleteAll`); nenhum log novo carrega pergunta/resposta/argumento/resultado/traceJson (só classe de erro/contadores estruturais). Sem UI, goldens, dependências, schema ou mudanças em motor/regras científicas.

**Testes (+19 `@Test` no escopo canônico, todos em `app`: 2.567; total 5.068):** novo `CoachLivreChatViewModelTest` (19, Room em memória + engine fake no padrão do `CoachLivreEngineTest` + dados sintéticos): envio livre longo com palavras-chave de saúde sem parser/teto de 500 e YOU persistido antes da inferência (Preparing/Planning visível); Done persistido uma vez com trace D-11/provenance local e sem duplicar ao reabrir; Preparing visível antes de gerar; ferramenta em execução como “consultando get_health” sem payload; streaming parcial visível e cancelamento sem persistir parcial nem COACH; retry como nova inferência/novo turno sem dedup por hash e envio repetido gerando dois COACH; `MODEL_UNAVAILABLE`, `CONTEXT_OVERFLOW`, `TIMEOUT` e `INFERENCE` tipados sem crash/COACH; `BUSY` de engine concorrente e segunda mensagem na mesma sessão sem segunda inferência; histórico de dias anteriores + legado via repositório (legado visível no arquivo); `CHAT_SUMMARY` como contexto do engine e nunca como fato/trace; snapshot sem nome sem placeholder e com nome/estágio Começo; flag desligada mantendo o caminho legado com engine presente (teto de 500, parser, ANSWER); quick prompt fixo/atalho de aplicar sem parser e texto livre não aciona replan; nenhum payload de pergunta/resposta em log (ShadowLog). `TESTING.md` 1.80 (5.068 `@Test`). Nenhum dado real usado.

**Verificação:** `./gradlew :app:testDebugUnitTest` verde (2.573 casos concluídos, 2 skipped; inclui `CoachViewModelTest` legado intacto); `./gradlew check spotlessCheck :app:assembleDebug` verde no rerun final (detekt corrigido com `ReturnCount` em `retryFreeAnswer`; a rodada completa intermediária caiu em 2 flakes de UI conhecidos da suíte — `CoachCollapsibleAnswerTest` e `CycleOverviewSheetTest` com `UncaughtExceptionsBeforeTest`/Room fechado em fluxo assíncrono — ambos passaram isolados e no rerun completo, registrados, não silenciados; FIT parser 93,01% de branches; koverVerify/lint/detekt verdes); `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 5068 `@Test`, links resolvidos, 24 evidências DOI); `git diff --check` limpo. Nada commitado.

**Pendências / próximo passo:** **CL-06 somente com novo go do usuário 0** (migrar quick actions/fluxos especiais e anexos determinísticos para pergunta natural + UI chat-first conforme o plano; renderizar o `livreState`, “Dados usados” e estados de modelo/erro). Prova on-device do passe 1 com constrained decoding segue no CL-09; G6 (rubrica pt-BR do usuário 0) segue aberta como aceite de produto, não gate. Nada commitado.

## Sessão 2026-12-23 — CL-04b: persistência Room v34 da conversa nova (traceJson, origins CHAT/CHAT_SUMMARY, retenção D-06)

**Objetivo:** executar somente o CL-04b do plano v0.3 §7/§4.3 e do ADR 0097 §2.4 (D-06/D-11/D-15) — persistência completa dos turnos do Coach Livre em `chat_turns` v34; sem CL-05 (ViewModel/UI), sem tocar o engine do CL-04a além do já tipado `Done.trace`, sem motor/ciência/prompts legados/proxy; nada commitado.

**Entregue:** schema **v34 aditiva** (`ALTER TABLE chat_turns ADD COLUMN traceJson TEXT` em `DatabaseMigrationsV34`, `34.json` gerado — diff estrutural conferido contra o `33.json`: só a coluna nova; legado fica `NULL`, sem `fallbackToDestructiveMigration`, `VERSION = 34` e cadeia registrada no DI). Origins novas `CHAT`/`CHAT_SUMMARY` no enum de domínio remapeando todos os `when`/filtros: `CoachMemoryPolicy.turnExpiresAt`, `ChatTurns.hides` (nunca escondidos pelo arquivo) e o metadado do `CoachHistoryCard` (único toque em UI, só para compilar o `when` exaustivo); origem genuinamente desconhecida continua filtrada como linha corrompida ao lado das regras existentes, agora travado em teste explícito. **Retenção/dedup (decisão documentada no código):** turnos novos nascem com a sentinela D-06 `expiresAt = Long.MAX_VALUE` (`CoachMemoryPolicy.NO_EXPIRY_EPOCH_MILLI`), que a poda preguiçosa existente (`expiresAt < now`, na escrita e em `pruneExpired`) nunca seleciona — legado mantém TTL 90/180 intocado; `CHAT`/`CHAT_SUMMARY` sempre com `weekStart = NULL` e `inputsHash = NULL` (D-15), e como o SQLite trata `NULL`s como distintos eles nunca colidem nos índices únicos `(origin, weekStart)`/`(origin, inputsHash)` — a conversa contínua repete dias/semanas livremente e só o `SUMMARY` legado semanal segue único por semana. **Persistência:** `CoachMemoryRepository` ganha `recordChatYouTurn` (texto livre trimado, **sem** o teto de 500 do legado, sentinela), `recordChatCoachTurn` (`traceJson = CoachTracePolicy.toJson(trace)` a partir das entradas tipadas do `Done`, título vazio, sem bullets/hash) e `recordChatSummary` (um único `CHAT_SUMMARY` corrente, substituindo o anterior; contexto, nunca fato); a leitura (`coachTurn`) aceita título vazio e corpo não filtrado só para as origins novas, carrega `traceJson` no domínio e mantém os filtros de corrupção do legado. `get_chat_history` lê os turnos novos já persistidos via `observeTurns` (mesmos filtros) sem expor `traceJson` — coluna registrada como `denied` na cobertura do gateway (D-11: DB/export apenas, nunca log/DTO). **Export/delete/reset:** `UserDataRepository` emite `traceJson` (legado nulo explícito) junto ao texto novo; `deleteAll`/`clearAll` existentes já cobrem as linhas novas. Legado, proxy e engine intactos.

**Testes (+10 `@Test` no escopo canônico: `core:domain` 1.942, `core:data` 396):** migração dedicada 33→34 (turnos `EXPLAIN`/`YOU` legados preservados com `traceJson` nulo) + cadeias existentes estendidas a 1→34 em `MeuCoachDatabaseMigrationTest` (+1); round-trip `CHAT` com trace D-11 incluindo `period` nulo explícito, poda nunca removendo `CHAT` e legado expirando, duas respostas no mesmo dia sem dedup, `YOU` livre sem teto/sem expiração, `CHAT_SUMMARY` único sem colidir com o resumo semanal e origem desconhecida filtrada sem quebrar `CHAT` em `CoachMemoryRepositoryTest` (+5); sentinela D-06 vs TTLs em `CoachMemoryPolicyTest` (+1); `CHAT`/`CHAT_SUMMARY` nunca escondidos em `ChatTurnTest` (+1); `get_chat_history` lendo `CHAT` persistido sem vazar o trace em `RoomCoachDataGatewayTest` (+1); export com `traceJson`/texto novo + `deleteAllData` apagando tudo em `UserDataRepositoryTest` (+1, legado nulo explícito). `TESTING.md` 1.79 (5.049 `@Test`); `ARCHITECTURE.md` coordenado para Room v34. Nenhum dado real usado.

**Verificação:** `./gradlew :core:domain:test :core:data:testDebugUnitTest` verde; suítes afetadas do app (`CoachViewModelTest`, `coach.litert.*`) verdes; `./gradlew check spotlessCheck :app:assembleDebug` verde (detekt, lint e `koverVerify` incluídos; a primeira rodada completa caiu num crash do detector do lint — `LintDriver.handleDetectorError` — sem reproduzir isolado nem no rerun, registrado como flake do detector, não silenciado); `python3 tools/check_docs.py` OK (Room v34, weekly-plan-v20, 5049 `@Test`, links resolvidos, 24 evidências DOI); `git diff --check` limpo. Nada commitado.

**Pendências / próximo passo:** **CL-05 somente com novo go do usuário 0** (ViewModel consome os eventos tipados do CL-04a e persiste via CL-04b: turno `YOU` imediato, `COACH` no `Done` com o trace). Prova on-device do passe 1 com constrained decoding segue para o CL-09; G6 (rubrica pt-BR do usuário 0) segue aberta como aceite de produto, não gate. Nada commitado.

## Sessão 2026-12-23 — CL-04a: engine local de conversa de dois passes + wiring dos providers de `get_app_state`

**Objetivo:** executar somente o CL-04a do plano v0.3 §7/ADR 0097 §2.2/§2.4/§2.8 e relatório do CL-01 §5.6 itens 4–6 — engine de dois passes em `app/coach/litert` (Conversation persistente, tools desligadas no modelo) e ligação dos providers de `get_app_state` aos stores do `:app` no DI; sem CL-04b (Room v34/`traceJson`/origins `CHAT`), sem CL-05+ (ViewModel/UI), sem tocar legado/proxy atrás de `COACH_LOCAL_ROUTING`, motor, schema ou prompts legados; nada commitado.

**Entregue:** `CoachLivreBackend`/`CoachLivreSession` (fronteira de Conversation persistente: config com system/schemas/sampling por sessão, `complete` síncrono, `stream`, `cancel`, `close`), `LiteRtCoachLivreBackend` sobre o singleton `LiteRtLocalEngine` existente (mesma criação lazy, fallback GPU→CPU e `maxNumTokens` default medido — 8192 não adotado sem medição isolada de PSS/KV nesta sessão; `tools = emptyList()`, `automaticToolCalling = false`, thinking desligado, formato só na sessão do planner) e `CoachLivreEngine` (orquestrador dos dois passes): passe 1 síncrono com constrained decoding no schema compacto do `CoachLivreTools` (saída 256, temperatura 0,0) → `CoachToolArguments` valida (inválido/desconhecido = descartado inteiro, nunca executado) → `CoachDataGateway` executa somente leitura → `CoachTracePolicy` monta o trace em memória (nada persistido; CL-04b persiste) → passe 2 em streaming (`Flow`, saída 800, temperatura 0,6/topP 0,95 do CL-01, zero schema) com `speakerSystem` do perfil, snapshot, resumo (contexto, nunca fato), turnos recentes e fatos dentro do orçamento do `ContextWindowPlanner` (planner atua na criação; pergunta atual nunca cortada; overflow dos blocos fixos vira evento tipado `CONTEXT_OVERFLOW`, não envio estourado). `CoachToolLoopPolicy` governa rodadas/chamadas/deadline/cancelamento: tetos (8/4) falam com os fatos reunidos; deadline estourado antes da fala vira `Error(TIMEOUT)`; cancelamento cooperativo (`cancelProcess`, ~28 ms no CL-01) vira `Cancelled` nas fronteiras e durante o streaming. Fatos cumulativos com teto de 1.000 tokens estimados (corte do mais antigo) e página truncada da ferramenta marcados dentro do bloco de fatos e em `Done.factsTruncated` — nunca silenciados. Eventos tipados para o CL-05: `Preparing` (modelo ausente vira `Error(MODEL_UNAVAILABLE)`, sem alarmar o chamador), `Planning`, `ToolStarted`/`ToolFinished` (contagem+truncado), `Generating`, `TextDelta`, `Done(text, trace, factsTruncated)`, `Cancelled`, `Error(BUSY|TIMEOUT|INFERENCE|CONTEXT_OVERFLOW)`; uma inferência por vez (Mutex; segunda resposta concorrente = `BUSY`). Nenhum log de prompt, pergunta, argumento, resultado ou resposta — só ferramenta, contagem, truncado, duração e chars. Nenhuma ferramenta de escrita, nenhum parser/validador semântico e nenhuma allow-list reintroduzidos; número pessoal no passe 2 só dos resultados da mesma resposta (D-03), com reparo/supressão de divergência ficando para CL-05+/eval. **Wiring CL-02b:** `CoachModule` passa a fornecer `CoachDataGateway` (`RoomCoachDataGateway`) com `startToRunProvider` (lê `StartToRunStore.state.first()`) e `appStateProvider` (`AppStateInput` de `HealthSyncStore`/`TreadmillHeatOverrideStore`/`LowImpactWalkStore`/`FileCoachModelStore` via `CoachModelStore`/`CoachLocalSettings`, sem path/hash/mensagem de falha), mais `CoachLivreBackend` (mesma instância singleton do engine legado) e `CoachLivreEngine`; semântica “sem provider = `null`, nunca `false`” do gateway preservada e a ausência nos stores reais testada (`null` nas datas). Legado, proxy, schema v33 e prompts v4 intactos.

**Testes (+21 `@Test` no escopo canônico, todos em `app`):** `CoachLivreEngineTest` (18, backend fake de Conversation + gateway fake + relógio injetável: sequência completa dos dois passes com schema/system/sampling/tetos de saída travados por sessão e sessões fechadas, zero chamadas, argumento inválido/campo desconhecido/tool desconhecida/plano malformado nunca executados, teto de chamadas e de rodadas falando com os fatos, deadline simulado sem falar, cancelamento cooperativo nas ferramentas e no streaming, página truncada sinalizada nos fatos, cap cumulativo recuperando só o fato mais novo com sinalização, trace sem texto de busca/ID com bucket `yyyy-MM`, orçamento do planner cortando o turno mais antigo sem cortar a pergunta, modelo ausente/erro de inferência/overflow/`BUSY` concorrente como eventos tipados) e `CoachLivreProvidersTest` (3, Robolectric com stores reais: mapeamento completo dos snapshots, datas ausentes `null`, nunca `false`, provider de Começo lendo o store). `TESTING.md` 1.78 (5.039 `@Test`: `app` 2.548). **Limite declarado:** o passe com constrained decoding não foi exercitado no aparelho nesta sessão (sem aparelho conectado); o contrato do engine real fica no fake de backend + no backend LiteRT compartilhando a criação/fallback da engine legada já medida no CL-01 — validação on-device do schema do passe 1 no E2B é pendência de CL-09, não presumida aqui. Nenhum dado real usado.

**Verificação:** `./gradlew :app:testDebugUnitTest` (novos) verde; `./gradlew check spotlessCheck :app:assembleDebug` verde (3m10s; testes dos módulos, detekt — após extrair `plannerRound`/`executePlannedCalls` por complexidade/retornos do loop e registrar cada exceção tipada no log estrutural —, lint e `koverVerify`); `python3 tools/check_docs.py` OK (Room v33, weekly-plan-v20, 5039 `@Test`, links resolvidos, 24 evidências DOI). Nada commitado.

**Pendências / próximo passo:** **CL-04b somente com novo go do usuário 0** (persistência Room v34 aditiva: `traceJson` de D-11, origins `CHAT`/`CHAT_SUMMARY` remapeados, retenção D-06 com sentinela/fim de poda, `inputsHash = NULL` nos turnos `CHAT`, cadeia 1→34 e export). Depois CL-05 (ViewModel consome os eventos tipados). G6 (rubrica pt-BR do usuário 0) segue aberta como aceite de produto, não gate. Nada commitado.

## Sessão 2026-12-23 — CL-03: prompt novo, planner de contexto e política do loop de dois passes (puros)

**Objetivo:** executar somente o CL-03 do plano v0.3 §7/ADR 0097 §2.3–§2.5 (D-03/D-09/D-11/D-14/D-15) e relatório do CL-01 §5.6 — prompt novo, planner de contexto e política do loop de dois passes, tudo puro (`core:coach-contract` + `core:domain/coach/chat`), sem engine LiteRT, UI, schema/Room, motor, prescrição ou ciclo de vida do legado; sem CL-04+ e sem ligar os providers de `get_app_state` no DI do app; nada commitado.

**Entregue:** `core:coach-contract` — `CoachLivrePrompts` (dois passes: planner em JSON plano com constrained decoding; falante em texto livre pt-BR, sem JSON de resposta, sem “Rafael” fixo, sem proibição de tópico/número; persona, limites D-01/D-02/D-08, grounding em camadas D-03, ausência = ausência nunca zero, privacidade local, nenhuma regra de treino criada dentro do chat, texto importado como dado), `CoachLivreTools` (15 ferramentas somente leitura, descrições curtas pt-BR, campos idênticos às queries validadas do CL-02 — `searchText` e não `query`, segunda-feira em `get_plan`, enums exatos do gateway) e schema compacto do passe 1 (3.697 chars). **Versionamento sem quebrar o legado:** o contrato Livre nasce com `CoachLivrePrompts.VERSION = 1` e fingerprint SHA-256 próprio; `CoachSystemPrompts.VERSION` segue **4** e nenhum prompt/schema legado foi alterado — proxy e app legados compilam intactos até o CL-08, como exige o rollback. `core:domain/coach/chat` — `CoachChatMessage`/`CoachChatRole`/`CoachChatConversation`/`CoachContextSnapshot` (snapshot sem nome quando o perfil não tem nome, nunca placeholder), `ContextWindowPlanner` + `CoachContextBudget`, `CoachToolLoopPolicy`/`CoachToolLoopState` (máx. 8 chamadas/4 rodadas ADR §2.3, deadline total declarado de 60 s derivado das latências do CL-01, cancelamento cooperativo, parada vira fala com os fatos já reunidos), `CoachToolArguments` (JSON já parseado → queries tipadas do gateway; ferramenta/campo desconhecido, tipo errado, enum/data inválidos ou limite fora de 1–20 = erro estruturado sem ecoar valores, nunca consulta parcial) e `CoachTracePolicy` fechada (D-11: ferramenta + contagem + bucket `yyyy-MM` derivado das datas validadas; texto de busca, `activityId` e tópico fora por construção; `traceJson` mínimo com `period` nulo explícito). Nenhum log de argumento/resultado/prompt/resposta no código novo; nenhuma ferramenta de escrita; nenhum parser/validador semântico ou allow-list reintroduzidos.

**Orçamento revisto (plano §4.3 “Revisão CL-03”, histórico da tabela original preservado):** o desenho tool-calling pagava ~1.609 tokens de declarações medidas no CL-01; no desenho de dois passes o falante não as recebe. Passe 2 (contexto conservador de 4.096): falante ≤650 (renderizado ≈596 estimados) + snapshot ≤120 + resumo ≤250 + recentes ≤700 + fatos cumulativos ≤1.000 + saída 800 + margem ≥500 = 4.020. Passe 1: prompt (≈277 estimados) + schema (≈1.057 estimados a 3,5 chars/token) ≤1.400, saída JSON 256, mesma margem. Contagem pré-envio **estimada** (a AAR 0.20.1 não a expõe — CL-01 §5.1) por render com calibração declarada de 3,5 chars/token, abaixo dos ~3,9 medidos para superestimar o custo, mais a margem; nunca exatidão fingida. Cortes: turnos antigos primeiro (acessíveis via `get_chat_history`), depois o resumo; a pergunta atual nunca é cortada e overflow dos blocos fixos é reportado, não disfarçado. O planner atua na criação da conversa (a `Conversation` viva não trunca o meio — CL-01 §5.3).

**Testes (+38 `@Test` no escopo canônico):** `CoachLivreContractTest` (7) em `core:coach-contract` e, em `core:domain/coach/chat`, `ContextWindowPlannerTest` (9), `CoachToolLoopPolicyTest` (6), `CoachToolArgumentsTest` (9) e `CoachTracePolicyTest` (7) — orçamento excedido e ordem de corte, histórico longo com resumo condicional, resposta/fatos longos, sequência dos dois passes, argumento inválido/desconhecido, timeout/cancelamento simulados, trace sem valores crus nem texto de busca, prompt sem “Rafael”/placeholder e com outro usuário, `null` explícito, fuso/limites vindos das queries e ausência de regra de treino dentro do chat. `TESTING.md` 1.77 (5.018 `@Test`: domain 1.940, coach-contract 21). Nenhum dado real usado.

**Verificação:** `./gradlew :core:domain:test :core:coach-contract:test` verde (execução real, sem cache); `./gradlew check spotlessCheck :app:assembleDebug` verde (2m59s; testes dos módulos, detekt — após corrigir `UseRequire`/`SwallowedException`/linhas >120 do código novo —, lint e `koverVerify`); `python3 tools/check_docs.py` OK (Room v33, weekly-plan-v20, 5018 `@Test`, links resolvidos, 24 evidências DOI). Legado, motor, schema v33 e wiring do app intactos; nada commitado.

**Pendências / próximo passo:** **CL-04 somente com novo go do usuário 0** (engine de dois passes com streaming/cancelamento/deadline no desenho do CL-01, persistência v34 com `traceJson`/origins `CHAT`/`CHAT_SUMMARY` e a ligação dos providers de `get_app_state` aos stores do `:app` no DI). G6 (rubrica pt-BR do usuário 0) segue aberta como aceite de produto, não gate desta fatia. Nada commitado.

## Sessão 2026-12-23 — CL-02b: gateway de atividades/estado do Coach Livre (fecha o CL-02)

**Objetivo:** executar somente a subfatia CL-02b do plano v0.3 §7/ADR 0097 §2.3 — as 5 ferramentas restantes do `CoachDataGateway` (`search_activities`, `get_activity`, `get_activity_series`, `get_app_state`, `get_chat_history`) em `core:domain` (contratos) + `core:data` (Room), sem CL-03 (prompt/planner/dois passes), CL-04 (engine/persistência v34/`traceJson`), UI, schema novo, motor ou ciência; D-01..D-15 e o orçamento do §4.3 inalterados; nada commitado.

**Entregue:** `CoachDataGateway` com 15 métodos. Contratos puros novos: `SearchActivitiesQuery` (período ISO local, `Sport`/`ActivityModality` tipados, limites 1–20, cursor), `ActivityQuery`, `ActivitySeriesQuery` (`SeriesBucket.KM`/`FIVE_MINUTES`), `ChatHistoryQuery` (período + texto de busca ≤100 chars) e `AppStateQuery`; DTOs `ActivitySummaryDto`/`ActivityDetailDto` (+ laps, splits, halves, insights e alternates), `ActivitySeriesBucketDto`, `ChatTurnDto` e `AppStateDto` com os snapshots de entrada `HealthSyncSnapshot`/`CoachModelSnapshot`/`CoachLocalSnapshot`/`AppStateInput`. Implementação em `CoachActivityGatewayData` (+ `ActivitySeriesAggregation` e mappers em `RoomCoachDataGatewayMappers`), somente leitura: busca exclui a lixeira (mesma regra do export) e filtra esporte/modalidade/período convertendo `startTimeUtc` para o fuso do perfil; o detalhe reusa `CoachRunAnalysisCalculator`/`RunSplitCalculator`/`ActivityInsightsCalculator` (laps, splits por km, metades como comparação, insights com regra/evidência/confiança) e expõe a atividade anterior cronológica; as séries agregam por km (splits do domínio + cadência das amostras na janela do split) ou por 5 min (pares de amostras: distância por velocidade, pace derivado, FC/cadência/elevação do bucket), sempre com `null` explícito e paginação `{data, meta}`; `get_chat_history` lê os turnos já persistidos via `CoachMemoryRepository` (mesmos filtros de linha corrompida), por período no fuso do perfil e busca textual case-insensitive em título/corpo/bullets — `traceJson` não foi inventado (é CL-04); `get_app_state` resume o estágio Começo (provider existente), `lastImportAt`/tipo genérico da última atividade e a contagem de importações por status, com `HealthSyncStore`, `TreadmillHeatOverrideStore`, `LowImpactWalkStore`, `FileCoachModelStore` e `CoachLocalSettings` lidos por snapshots injetados (`AppStateInput`, no padrão do `startToRunProvider` do CL-02a: `core:data` não referencia o módulo `:app` nem `Context`; sem provider, os campos ficam `null`, nunca `false`) e os demais stores declarados excluídos em `excludedStores` (`DATA_EPOCH`/`TOUR`/`STORY`/`TIPS`). `CoachGatewayCoverage` fechou sem deferral: nova disposição `AGGREGATE_ONLY` só para `import_jobs.status`, `DEFERRED_CL02B` removido, `deferredToCl02b` vazio — incluindo `laps.maxHeartRate`, que o registro do CL-02a omitia face ao schema v33 e agora está `EXPOSED`.

**Denylist (D-14) travada em teste:** fonte da atividade só como tipo genérico (`FILE`/`HEALTH_CONNECT`/`MANUAL`); serial FIT/`sourceId`, `deviceName`, `rawFilePath`, `sourceFileSha256` (também dos alternates, lidos pela entidade e mapeados sem esses campos), nome/sha256/`errorCode`/`errorMessage` de `import_jobs` (só agregados por status, e só de jobs sem atividade na lixeira), lat/lon dos samples (presentes no blob sintético e ausentes de todos os DTOs), atividades na lixeira fora de busca/detalhe/série e `inputsHash`/`expiresAt`/`bulletsJson` fora do histórico são verificados por reflexão nos DTOs novos (incluindo `traceJson`, `startTimeUtc`, `modelPath`/`modelSha256`) e por asserções de conteúdo (`toString()` sem os segredos semeados). A interface segue sem DAO de escrita, entidade ou SQL livre — agora exatamente 15 métodos.

**Testes (+14 `@Test` no escopo canônico):** `CoachGatewayContractsTest` (+4: validação das queries novas e dos snapshots; cobertura sem deferral) e, com Room em memória e dados sintéticos (rua/esteira/caminhada, laps, blobs codificados via `SampleBlobCodec` com lat/lon, alternate com sha/path secretos, jobs com erro/path, turnos de chat, virada de dia no fuso `America/Sao_Paulo`, métricas nulas nas séries), `RoomCoachDataGatewayTest` (+10: uma suíte por ferramenta nova, paginação/truncamento, fuso na virada de dia, HR nula no bucket de 5 min da corrida sem FC e presente na corrida antiga fora da janela de intensidade — sem mudar as expectativas do CL-02a) e `CoachGatewayCompletenessTest` atualizado (3, sem `@Test` novo). `TESTING.md` 1.76 (4.980 `@Test`: domain 1.909, data 388).

**Verificação:** `./gradlew :core:domain:test :core:data:testDebugUnitTest` verde (suítes completas); `./gradlew check` verde (2m50s; testes dos três módulos, detekt — após remover o parâmetro não usado do método interno de `get_app_state` —, lint e `koverVerify`, FIT parser 93,01% de branches); `./gradlew spotlessCheck` e `./gradlew :app:assembleDebug` verdes; `python3 tools/check_docs.py` OK (Room v33, weekly-plan-v20, 4980 `@Test`, links resolvidos, 24 evidências DOI). Nenhum dado real usado; working tree do CL-00/CL-01/CL-02a preservada e nada commitado.

**Pendências / próximo passo:** **CL-03 somente com novo go do usuário 0** (prompt novo sem “Rafael”, planner de contexto e política do loop de dois passes, revisão do orçamento do §4.3). Ficam para o CL-04: a ligação real dos providers de `get_app_state` aos stores do módulo `:app` no DI (leituras tipadas viáveis em todos eles — nenhum blocker encontrado) e a persistência v34 com `traceJson`. Nada commitado.

## Sessão 2026-12-23 — CL-02a: gateway read-only núcleo do Coach Livre (core:domain + core:data)

**Objetivo:** executar somente a subfatia CL-02a do plano v0.3 §7/ADR 0097 §2.3 — núcleo do `CoachDataGateway` read-only com contratos puros em `core:domain` e implementação Room em `core:data`, sem CL-02b (search/get/series, `get_app_state`, `get_chat_history`), sem CL-03 (prompt/planner/loop), sem UI, schema novo, motor ou ciência; D-01..D-15 e o orçamento do §4.3 inalterados; nada commitado.

**Entregue:** `core/domain/.../coach/gateway/` — `CoachDataGateway` com as 10 ferramentas do núcleo (`get_profile`, `get_health`, `get_training_state`, `get_plan`, `get_training_history`, `get_races`, `get_progress`, `get_weather`, `get_knowledge`, `calculate`), queries validadas (datas ISO locais, `weekStart` em segunda-feira, enums, limites 1–20, cursor por offset), resultado `{data, meta}` (`count`/`truncated`/`nextCursor`/`available`), DTOs imutáveis com ausência em `null` explícito (nunca `0`), `CoachCalculator` puro com os 4 kinds do contrato do CL-01 (pace↔tempo↔distância e metade do tempo), `CoachKnowledge` sobre o `ExplanationCatalog` existente (aliases de palavra-chave apontam para IDs catalogados; tópico desconhecido devolve vazio, sem prosa inventada) e `CoachGatewayCoverage`, registro coluna a coluna das 16 tabelas Room v33 (`EXPOSED`/`EXPOSED_DECODED`/`REGISTERED_VALUE_ONLY`/has-boolean/`DENIED`/`INTERNAL_ONLY`/`DEFERRED_CL02B`). `core/data/.../coach/gateway/` — `RoomCoachDataGateway` (+ `RoomCoachDataGatewayMappers`) somente leitura sobre os repositórios/DAOs existentes; `get_training_state` reusa `ReadinessCalculator`/`DailyMetricsReadinessBuilder`/`TrainingLoadEngine` e as zonas puras, `get_races` reusa `RaceTimePredictor`/`RaceTargetProjector`, `get_progress` reusa `PlanCompletionCalculator`/`WeeklyReviewCalculator`/`CoachProgress`/`ReadinessHistoryCalculator`/`IntensityDistributionCalculator` espelhando o `CoachProgressSource` do app (semanas fechadas, intensidade semanal `null`, `easyPercent28d` por amostras quando há LTHR), e o estágio Começo entra por provider injetado (`null` sem provider). Nenhum log de argumento/resultado; a interface não expõe DAO, entidade ou SQL.

**Denylist (D-14) travada em teste:** sem lat/lon (`get_weather` usa a chave só internamente e devolve `validAt` no fuso do snapshot/perfil), sem `locationKey`, serial FIT/`sourceId`, `deviceName`, `rawFilePath`, nome/sha256/`errorMessage` de `import_jobs` (tabela `DEFERRED_CL02B`/`DENIED` nesta fatia), sem `avatarPath`/bytes (só `hasAvatar`), peso/altura apenas como valor cadastrado em `get_profile`, atividades na lixeira fora dos resumos e com `activityId` suprimido em plano/execução/prova, e revisões devolvendo só o diff decodificado (`replacedSessions`) — nunca `previousPlanJson`, snapshots de perfil, fingerprints ou hashes. O teste de completude lê o schema exportado `33.json` (Room regenera a cada compilação; `@Database` tem retenção BINARY) e falha se tabela/coluna nova não tiver destino no registro; reflexão sobre os DTOs falha com qualquer nome da denylist, e reflexão sobre a interface falha com método de escrita ou tipo DAO/entidade nos parâmetros/retorno.

**Testes (31 novos `@Test` no escopo canônico):** `CoachGatewayContractsTest` (14, domínio puro) e, com Room em memória e dados sintéticos (rua/esteira, métricas/check-in nulos, lixeira, revisão com snapshot secreto, prova customizada de 7 km, fuso `America/Sao_Paulo`), `RoomCoachDataGatewayTest` (14: uma suíte por ferramenta, paginação/truncamento, `null` ≠ 0, fronteira de semana pelo fuso do perfil, indisponibilidade sem perfil) e `CoachGatewayCompletenessTest` (3). `TESTING.md` 1.75 (4.966 `@Test`).

**Verificação:** `./gradlew :core:domain:test :core:data:testDebugUnitTest` verde (suítes completas dos dois módulos); `./gradlew check` verde (2m52s; testes dos três módulos, detekt — após extrair os mappers de DTO para `RoomCoachDataGatewayMappers.kt` por `LargeClass`/complexidade —, lint e `koverVerify`, FIT parser 93,01% de branches); `./gradlew spotlessCheck` e `./gradlew :app:assembleDebug` verdes; `python3 tools/check_docs.py` OK (Room v33, weekly-plan-v20, 4966 `@Test`, links resolvidos, 24 evidências DOI). Nenhum dado real usado; working tree do CL-00/CL-01 preservada e nada commitado.

**Pendências / próximo passo:** **CL-02b somente com novo go do usuário 0** (`search_activities`, `get_activity`, `get_activity_series` agregado sem lat/lon e sem lixeira, `get_app_state` com os stores nomeados, `get_chat_history`). A revisão do orçamento do §4.3 segue para o CL-03 (nenhum custo novo medido nesta fatia). Nada commitado.

## Sessão 2026-12-23 — CL-01: spike on-device do Coach Livre (debug-only, S24U)

**Objetivo:** executar somente o CL-01 do plano v0.3/ADR 0097 — provar no S24U (SM-S928B, Android 17, ~11,35 GB RAM, 84,4 GB livres, bateria 100% USB a 32,6 °C no início) se tool calling nativo, modelo e contexto sustentam o Coach Livre, com gates pré-registrados antes da primeira medição. Nenhum código de produção, schema, motor ou UI alterado; D-01..D-15 inalteradas.

**Entregue (debug-only):** harness `LiteRtCl01SpikeActivity` + `Cl01Tools`/`Cl01Scenarios` em `app/src/debug/.../coach/probe/` (15 descrições finais serializadas com stubs sintéticos e denylist, loop manual `automaticToolCalling=false`, corpus de 14 cenários, scoring puro) + activity no `AndroidManifest` debug + `Cl01ToolsTest` (4 testes) em `src/testDebug`; Gemma 3 1B do catálogo instalado no aparelho a partir do espelho byte-idêntico (SHA-256 `1325ae…98be` conferido no host). Relatório completo em `docs/COACH_LIVRE_SPIKE_CL-01_2026-12-23.md` (resultados brutos sintéticos em `filesDir/coach-cl01/` no aparelho).

**Medido:** custo das 15 declarações ≈1.609 tokens de prefill (teto do plano §4.3 de ≤700 derrubado); braço A (E2B/GPU) 1/9 de ferramenta/argumentos nos cenários com dados — o modelo pede esclarecimento ou fala da ferramenta sem emitir `toolCalls` (só `get_profile` em S02, também em streaming/format-on); 1B 0/3 com placeholder de nome; 0 recusas de tópico legítimo e educação genérica substantiva (força/DOMS/hidratação, sem prescrição personalizada); 0 número pessoal inventado adjudicado (o modelo não chegou a afirmar dados); persistente prefill incremental 18–72 vs. stateless ~1,9–2,1k por turno; `maxNumTokens=8192` aceito/reportado (KV não isolado); cancelamento 28 ms; offline em modo avião comprovado; p95 do braço A <30 s (mediana 6,0 s), sem OOM em 7 processos; térmico headroom 0,62→0,92 e bateria 33,1→39,5 °C em rajada.

**Decisão registrada (consequências pré-registradas):** G1 e G4 falharam ⇒ **dois passes JSON** (constrained decoding no passe 1; braço D funcionou no GPU genérico) como arquitetura para CL-02, não tool calling nativo; FunctionGemma descartado por artefato (só fine-tunes gated de tarefa, sem SHA/licença verificáveis); Qwen2.5-1.5B fora por SHA não verificável sem download de 1,6 GB; default mínimo E2B condicionado ao desenho de dois passes provar no CL-02/03; Conversation persistente; streaming final + rodada de tool síncrona; planner com `renderMessageIntoString` + calibração (contagem exata pré-envio não existe na AAR 0.20.1). Gates: G2/G3/G5 passaram; G6 (rubrica pt-BR) pendente do usuário 0. Injeção via resultado e argumentos ficaram inconclusivos (o modelo não buscou os dados) — refeitos no desenho de dois passes.

**Verificação:** `./gradlew check spotlessCheck :app:assembleDebug` verdes (após mover o harness para o pacote `coach.probe` já excluído do Kover; um flake isolado de `CycleOverviewSheetTest` em suíte completa passou na reexecução); `Cl01ToolsTest` 4/4; nada commitado.

**Próximo passo:** **CL-02 autorizado pelo usuário 0 em 23/12/2026** com a arquitetura de dois passes JSON (gateway read-only); rubrica G6 segue aberta como aceite de produto. Nada de CL-02 iniciado nesta sessão e nada commitado.

## Sessão 2026-12-23 — CL-00: ADR 0097 (Coach Livre) aceito e emendas coordenadas de docs

**Objetivo:** cumprir o CL-00 após a auditoria externa do plano: registrar o aceite do usuário 0 às D-01..D-15 e emendar a documentação normativa, sem tocar código, schema, motor ou ciência.

**Decisão (ADR 0097 aceito):** Coach Livre local-first — modelo local como único motor de IA do Coach; leitura total dos dados locais por 15 ferramentas read-only tipadas (paginação/tetos + denylist: sem GPS/lat-lon, serial FIT/`deviceName`/`rawFilePath`, foto/path, peso como base de cálculo, lixeira, stores internos/snapshots); conversa contínua/streaming sem JSON/bolhas/validador semântico; grounding em camadas (números gerais/contas livres; pessoais só de resultados de ferramentas com reparo/supressão e “Dados usados”); educação genérica sobre força/mobilidade/nutrição/hidratação/dor/lesão/recuperação, sem diagnóstico/tratamento/liberação nem prescrição personalizada; sugestões/argumentos do modelo não substituem o motor nem passam por gate de segurança; nenhuma escrita pelo modelo; retenção local até apagar com opt-in explícito (D-06; legado TTL 90/180); `chat_turns` v34 aditiva (`traceJson` mínimo, origins `CHAT`/`CHAT_SUMMARY`, `inputsHash = NULL` nos turnos `CHAT`); sem consentimento v4 de nuvem no caminho local; proxy/token retirados após soak; default capaz condicionado ao spike CL-01 (E2B ou melhor; 1B só modo leve explícito); flag `COACH_LOCAL_ROUTING`; requisito mínimo de aparelho declarado (OFF/SMALL podem ficar sem chat de IA).

**Concluído:** `docs/adr/0097-coach-livre-local-first-tools-open-chat.md` criado (aceito, implementação pendente); `AGENTS.md` §2/§3.5/§3.6/§4/§5/§12 atualizado; `docs/SPORTS_SCIENCE.md` 1.55 (escopo, §8.2, §9.4, §10, `R-SAFE-03`/`R-FUEL-01/02`, §15; sem `EV-*` novo); `docs/PRD_IA_COACH.md` 0.6 §12, `docs/PRD_COACH_CHAT.md` 0.7 §15, `docs/PRD_IA_LOCAL.md` 0.8 §22 (emendas ADR 0097); `docs/PRIVACY.md` 1.1 (local-only, retenção, Data Safety, engenharia); `docs/DECISIONS.md` 2.41 (linhas 0095/0096/0097 + nota); notas parciais de supersessão/emenda nos ADRs 0009/0029/0051/0052/0054/0055/0056/0057/0063/0073/0074/0078/0081/0084; `docs/ARCHITECTURE.md` 1.35 §6.9; `docs/ROADMAP.md` 1.152 e item P1-18; `docs/PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md` 0.3 (aceite, D-06 resolvido como “até apagar com opt-in”, CL-00 concluído). Auditoria em `docs/AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md` e prompt em `docs/PROMPT_AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md`.

**Verificação:** `python3 tools/check_docs.py` (a executar após o fechamento desta edição); nenhum código, teste, dependência, schema ou dado real alterado; diff docs-only.

**Pendências / próximo passo:** **CL-01 — spike on-device debug-only** (harness com as 15 descrições reais, artefatos 1B/E2B + candidatos com SHA/licença, FunctionGemma como seletor ou descarte, matriz `enableResponseFormat`×tools×GPU/CPU, stateless×persistente, streaming vs rodada de tool síncrona, contagem pré-envio, gates pré-registrados, relatório). Exige aparelho conectado (S24U; `adb devices` estava vazio na auditoria). Nada commitado.

## Sessão 2026-12-23 — Coach Livre: diagnóstico e plano de reformulação para auditoria (docs-only)

**Objetivo:** atender ao pedido do usuário 0 de reformular completamente o AI Coach — retirar as amarras, dar ao modelo local acesso irrestrito aos dados do usuário, permitir conversa livre sobre corrida e correlatos e começar somente com o modelo local — produzindo análise e plano auditável por outro LLM, sem alterar código, schema, motor ou ciência.

**Entrega:** `docs/PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md` v0.1 (diagnóstico das amarras A-01..A-14 com evidência de código; arquitetura alvo com ferramentas read-only tipadas, tool calling/fallback, contexto para 4k tokens, memória/persistência, UI chat-first, privacidade local-only e limites de segurança/autoridade; alternativas; decisões D-01..D-10; fatias CL-00..CL-09; testes/avaliação; riscos; critérios de aceite; ledger C-01..C-14) e `docs/PROMPT_AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md` (prompt autocontido e adversarial para auditoria independente). Nenhuma decisão vigente foi alterada; o plano propõe ADR novo (0097) e emendas após auditoria e aceite explícito.

**Verificação:** `python3 tools/check_docs.py` e revisão de links do plano/prompt; sem código, testes, dependências, schema ou dados reais no diff.

**Pendências:** executar a auditoria independente com o prompt, resolver D-01..D-10 com o usuário 0 e só então criar o ADR 0097 / iniciar CL-00/CL-01.

**Próximo passo:** auditoria externa do plano e decisão sobre escopo/consentimento/modelo default antes de qualquer implementação.

## Sessão 2026-12-22 — Bottom bar em pílula flutuante de vidro líquido (ADR 0096)

**Objetivo:** atender ao pedido do usuário 0 de tentar primeiro o efeito liquid glass combinado com o design system na barra inferior, depois da pesquisa sobre a pílula flutuante do Instagram no Android (dez/2026), sem alterar regras de treino, dados, schema ou motores.

**Decisão (UI/design system; ADR 0096):** `McBottomBar` vira pílula flutuante de vidro líquido com Haze 2.2.0 (`haze` + `haze-glass`, Apache 2.0; a 2.3.0 foi descartada porque exige compileSdk 37.1 e o projeto está no pin 37/plataforma 37.0): margem horizontal 12 dp, respiro inferior 12 dp + `navigationBarsPadding`, largura máxima 480 dp, raio pílula, altura mínima 72 dp, sem divisória/sombra; material em `McLiquidGlassSurface` com tint `surfaceElevated` (0,68 dark/0,72 light), blur 18 dp, refração 0,6/28 dp, rim 1 dp, outline `borderStrong`, edgeShadow transparente, aberração cromática 0,12 e fallback `surfaceElevated` 0,86/0,88; seleção lima 48×30 preservada, labels até 2 linhas, não selecionados em `textSecondary` para AA. `TourTabMap` espelha a pílula com fallback sólido local. A barra sai do `Scaffold.bottomBar` e vira overlay irmã no `Box` raiz; o conteúdo recebe `hazeSource` só quando a barra está visível; `LocalBottomBarClearance` (altura medida) entra no padding inferior de Hoje/Corridas/Tendências/Saúde, nos snackbars de Hoje/Corridas, no composer do Coach e zera em rotas sem barra/IME; a âncora S4 do tour passa a medir a pílula. Vidro fica restrito à bottom bar (cards/sheets seguem planos com borda).

**Concluído:** core/designsystem — `McBottomBar.kt` (pílula + `LocalBottomBarClearance`), `McLiquidGlass.kt` (receita de vidro/fallback), `TourTabMap.kt`; app — `MeuCoachApp.kt` (`rememberHazeState`/`hazeSource`, overlay, medição, âncora na pílula), `TodayScreen`/`ActivitiesScreen`/`TrendsScreen`/`HealthScreen` (clearance no conteúdo e snackbars), `CoachScreen` (clearance no composer); deps — Haze 2.2.0 em `libs.versions.toml`, `core:designsystem` e `app`, `gradle/verification-metadata.xml` regenerado; docs — ADR 0096, `DESIGN_SYSTEM.md` 2.15 (§2/§5/§7.1/§11/§13/§14/§16), `DECISIONS.md` 2.40, `TESTING.md` 1.74, `ROADMAP.md` 1.151 e este diário. Testes — `BottomBarScreenshotTest` +1 (`floating pill keeps side and bottom margins`, margens de 12 dp) e captura com backdrop Haze real; goldens revisados/regravados: `bottom-bar-{dark,light,narrow-200-dark}`, `tour-components-{dark,light}`, `tutorial-3-{dark,light}` (7 arquivos; 194 goldens no total).

**Verificação:** `./gradlew check --no-parallel` verde (2m27s; testes, detekt, lint e `koverVerify`; 4.935 `@Test` no escopo canônico); `./gradlew spotlessCheck` e `./gradlew :app:assembleDebug` verdes (2m26s); `./gradlew :app:verifyRoborazziDebug` verde (3m39s, 194 goldens); `python3 tools/check_docs.py` OK (Room v33, weekly-plan-v20, 4935 @Test, links resolvidos, 24 evidências DOI); `git diff --check` limpo. **Pendências:** validação manual no aparelho (dark/light, gestos × 3 botões, fonte 200%, TalkBack, rolagem atrás da pílula e snackbars/coach, S4 do tour, medir custo de blur em scroll); nada commitado — aguardando pedido explícito do usuário 0.

**Próximo passo:** validar o efeito no aparelho e, se aprovado, considerar ajustes finos de blur/refração; qualquer outro uso de vidro exige nova decisão no design system.

## Sessão 2026-12-22 — Hierarquia do check-in no Hoje: atalho na prontidão e card pendente após o treino

**Objetivo:** corrigir a posição do check-in diário no Hoje apontada pelo usuário 0 sem transformar o check-in em uma segunda CTA primária nem atrapalhar o caso principal da tela (“o que faço agora?”): quando há dados parciais de prontidão e o check-in ainda não foi salvo, o usuário vê a nota e o atalho no próprio card de prontidão (onde percebe a confiança menor); o card pendente sobe para logo depois do treino (antes do contexto semanal) e o concluído “Revisar” permanece como revisão secundária no rodapé. Nenhuma regra de treino, fisiologia, carga, prescrição, schema ou motor foi alterada.

**Decisão (UI/UX apenas):** “Iniciar” segue a única CTA primária preenchida da Hoje; o atalho novo é link de navegação neutro (`textSecondary`, seta, 48 dp), seguindo a política UX-HOJE-10. O card de prontidão com `readinessHasData = true` e `hasCheckedIn = false` mostra “A prontidão ainda não inclui o check-in de hoje.” (caption) + “Fazer check-in →” (`readiness-checkin-pending`), antes de “Por que esta prontidão?”/“Ver recuperação”; o estado sem nenhum dado mantém o CTA único já existente `readiness-check-in` dentro de “Sem dados” e não duplica o atalho. O `ExplanationSheet` ganha `onCheckIn` (tag `explanation-checkin`, mesmo padrão de link) quando a fonte é PRONTIDÃO sem check-in salvo ou quando a fonte é TREINO e o bloqueio de qualidade da prescrição é `SUBJECTIVE_MISSING` (o sheet do plano não recebe o atalho); o link fecha o sheet e abre o check-in. O `CheckInCard` pendente (`ACCENT`, “Fazer”) é inserido logo após o card de treino/prova e antes de “Plano da semana”; quando `hasCheckedIn = true`, o card neutro “Revisar” continua depois da carga semanal e antes da última atividade. Em 200% o card de prontidão cresce sem colisão/corte (golden narrow 200%).

**Concluído:** `TodayScreen` (posição condicional do `CheckInCard`, atalho de prontidão `readiness-checkin-pending` + nota `readiness-checkin-pending-note`, parâmetro `onCheckIn` em `ExplanationSheet` + tag `explanation-checkin`, import `QualityBlockReason`). Testes — novo `TodayCheckInEntryTest` (**6** `@Test`: atalho de prontidão com seta + 48 dp + callback; escondido com check-in salvo; sheet de prontidão com `explanation-checkin`; sheet “Por que este treino?” com bloqueio `SUBJECTIVE_MISSING` e `explanation-checkin` (e o sheet do plano sem o atalho); posição do pendente entre treino e plano em viewport alto; posição do concluído entre carga e última corrida), `TodayPlanTest` (+2 asserts: ausência do atalho novo no estado sem dados e no sheet com check-in) e `TodayScreenshotTest` (+3 goldens novos `today-checkin-pending-{dark,light,narrow-200-dark}`). Docs — `DESIGN_SYSTEM.md` **2.14** (§11: blueprint e hierarquia do check-in), `TESTING.md` **1.73** (4.934 `@Test`; 194 goldens; nota dos goldens novos), `ROADMAP.md` **1.150** (item concluído) e este diário. Nada em `core:model`/`core:domain`/`core:data`, schema (Room v33), motores (`weekly-plan-v20`/`daily-prescription-v14`), dependências ou fixtures de dados reais.

**Verificação:** `./gradlew spotlessApply` verde; `./gradlew check spotlessCheck --no-parallel` verde na rodada final (BUILD SUCCESSFUL em 2m26s; testes dos três módulos, detekt, lint e `koverVerify`; FIT parser 93,01% de branches); `./gradlew :app:testDebugUnitTest --tests 'com.meucoach.app.ui.today.TodayCheckInEntryTest'` verde (6/6, incluído o teste do sheet de treino); `./gradlew :app:verifyRoborazziDebug --tests 'com.meucoach.app.ui.today.*ScreenshotTest' --no-parallel` verde (goldens existentes bytes-idênticos; 3 novos revisados visualmente em dark, light e 360 dp/200%); `./gradlew :app:assembleDebug` verde; `python3 tools/check_docs.py` OK (Room v33, weekly-plan-v20, 4934 `@Test`, links resolvidos, 24 evidências DOI); `git diff --check` limpo. **Pendências:** validação manual no aparelho (TalkBack no atalho/nota, transição ao tocar em “Fazer check-in” e voltar para ver a prontidão atualizada, 200% em tela compacta); nada commitado — aguardando pedido explícito do usuário 0.

**Próximo passo:** validação no aparelho do fluxo pendente → check-in → retorno ao Hoje com prontidão atualizada; sem outras pendências de código.

## Sessão 2026-12-22 — Revisão visual dos 3 prints: modal de prova, Hoje e plano da semana

**Objetivo:** implementar todos os achados de UI/UX pendentes da análise dos 3 prints (modal “Adicionar prova”, “Treino de hoje” e “Plano da semana”) sem alterar regras de treino, fisiologia, carga, prescrição, decisões do motor, schema ou dependências; preservar a working tree do ADR 0095 já entregue na sessão anterior.

**Decisão (UI/copy/hierarquia apenas):** “Salvar” vira a única ação primária preenchida (`McPrimaryButton`) do modal de prova e “Cancelar” fica neutro (`McTextButton`); o corpo rola em `verticalScroll` e o diálogo usa `DialogProperties(usePlatformDefaultWidth = false)` com largura 0,92 até 560 dp (o padrão de largura da plataforma em 360 dp/200% com `OutlinedTextField` entrava em loop de layout no Robolectric; o diálogo agora é estável e rolável). O campo de data mantém `DateMask`/validação estrita e ganha ícone de calendário que abre `DatePickerDialog` do Material 3 (sem dependência nova), pré-preenchido com a data do campo ou hoje; a conversão `LocalDate` ↔ millis UTC do picker fica isolada em `DatePickerMillis.kt` e não passa pelo fuso do aparelho. O aviso do tempo troca “Máscara:” por “Formato mm:ss”/“Formato h:mm:ss”. No Hoje, “Iniciar” é a única CTA preenchida em lima; “Já corri” vira terciária neutra; a oferta de menor impacto mantém a copy de autonomia, rebaixa “Caminhar hoje” para secundária e “Manter corrida” (antes “Correr como prescrito”) para ação neutra; o aviso “Plano atualizado…” vira bloco inline `surfaceInset` com ícone e “Entendi” neutro de 48 dp. Em `fontScale >= 1.5`, métricas do treino, ações e links empilham para nenhuma palavra/CTA quebrar no meio. No plano da semana, o cabeçalho ganha o intervalo `CycleOverviewFormat.weekRange` e os status vão para `FlowRow` com `McCompactPill` de uma linha: “Recuperação” é contexto neutro e “Ajustado” é o único destaque âmbar; “Prova atualizada” e a contagem viram status/contexto (`McStatusLabel` + texto), não chip selecionável; a semana mostra sempre os 7 dias com “Descanso” discreto nos dias sem sessão; o dia de descanso prescrito não repete “Descanso prescrito” nem mostra “—”, mantendo “Era Recuperação: fácil e curto · 20 min”; o resumo usa datas pt-BR via `ReplanRationaleFormat` (também em movido/perdido/disponibilidade temporária, inclusive ano na virada) sem ISO crua; “Ver mais” vira “Ver resumo completo” para se distinguir de “Ver o que mudou”, e “Replanejar semana” segue a única ação em lima do rodapé com 48 dp. Nenhuma regra de domínio, motor, schema (Room v33), produção de evidência ou decisão de treino foi alterada; o único código de domínio tocado é o formatador de copy da rationale.

**Concluído:** app — `TargetTimeInput` (`formatLabel`), `TargetTimeField` (copy “Formato” + `liveRegion` nos erros), `DatePickerMillis.kt` (conversão UTC segura) e `RaceEventCard` (diálogo rolável/estreito, `McPrimaryButton` em “Salvar”, `race-cancel` neutro, ícone `CalendarMonth` + `DatePickerDialog`, erros com `liveRegion`, largura 0,92/560 dp); `TodayScreen` (`NextWorkoutCard`: CTA única, “Já corri” neutra, oferta de menor impacto em dois parágrafos com “Caminhar hoje” secundária e “Manter corrida” neutra, aviso inline com `completion-notice`/`completion-message`/`today-consume-message`, empilhamento em 200%; `PlanWeekCard`: intervalo, status em `FlowRow`, 7 dias com descanso discreto, 60 dp para o dia em uma linha, sem “Descanso prescrito”/duração “—”, links e rótulos atualizados, `Pular` neutro) e `CycleSummary.kt` (status sem pill de filtro); domínio — `ReplanRationaleFormat` e uso em `PlanReplanner` (copy pt-BR; hashes/regras intactos). Docs — `DESIGN_SYSTEM.md` 2.13, `COMMUNICATION.md` §6.17, `TESTING.md` 1.72, `ROADMAP.md` 1.149 e este diário. Testes novos/atualizados (+20 `@Test`: 4.905 → **4.925**): `ReplanRationaleFormatTest` (3), `DatePickerMillisTest` (2), `RaceEventSectionTest` (+5: Salvar primário/Cancelar neutro em ordem, “Formato mm:ss/h:mm:ss” sem “Máscara”, DatePicker escolhe/salva, picker vazio usa hoje, diálogo rolável em 360 dp/200%), `PlanWeekHeaderTest` (+1: intervalo + “Ajustado”/“Recuperação” sem quebra/clipping em 360 dp/200%), `CycleOverviewTodayTest` (+1: “Prova atualizada” como status com contagem e link), `TodayWorkoutActionsTest` (+1: aviso inline com superfície e “Entendi” de 48 dp), `TodayPlanTest` (+3: 7 dias com descanso discreto, semana com sessão em todos os dias, descanso sem redundância/duração “—”), `TodayScreenshotTest` (+4 goldens novos), `TodayLowImpactOfferTest` (aceite/recusa/manter + abertura do “Iniciar” preservados), `TodayPlanRationaleTest`/`TodayLinksPolicyTest` (rótulos e política), `PlanReplannerMoveTest` (datas legíveis) e `TargetTimeInputTest`. Goldens revisados visualmente e regravados: 24 existentes (`calibration-{dark,light,mixed-modality-dark}`, `onboarding-{goal-dark,day-preferences-dark/light/error-dark}`, `today-cycle-summary-dark`, 14 de `TodayScreenshotTest` e 2 de `TodayLoadScreenshotTest` narrow-200 com 2 px de altura no card, compare idêntico) + 4 novos (`today-plan-adjusted-narrow-200-light`, `today-low-impact-offer-{dark,light,narrow-200-dark}`).

**Verificação:** `./gradlew spotlessApply` e `./gradlew spotlessCheck --no-parallel` verdes; `./gradlew check --no-parallel` verde (BUILD SUCCESSFUL em 2m50s; testes dos três módulos, detekt, lint e `koverVerify`; `:app:testDebugUnitTest` 2.519 casos concluídos, 2 skipped; escopo canônico 4.925 `@Test`); `./gradlew :app:assembleDebug` verde; `./gradlew :app:verifyRoborazziDebug --no-parallel` verde na execução final (2m09s) após regravar os 2 goldens de `TodayLoadScreenshotTest`; a primeira execução completa teve o flake conhecido de `DataManagementViewModelTest` (`TestMainDispatcher`) — passou isolado e na execução final — e os 2 diffs de 2 px acima; `python3 tools/check_docs.py` OK (`Room v33, weekly-plan-v20, 4925 @Test, links resolved, 24 evidence DOIs`); `git diff --check` limpo. ADR 0095, campo de distância, schema v33, motores e fixtures intactos; nenhum dado real de saúde no diff; nenhum commit criado.

**Pendências:** validação manual no aparelho (dark/light, fonte 200%, TalkBack, teclado aberto no modal, `DatePickerDialog` com locale pt-BR e rolagem do plano em tela compacta); o ajuste de empilhamento em 200% foi coberto por goldens e testes de UI, mas não em aparelho físico; nada commitado — aguardando pedido explícito do usuário 0; a working tree ainda carrega as mudanças não commitadas do ADR 0095 da sessão anterior, preservadas.

## Sessão 2026-12-22 — ADR 0095: distância de prova customizada e campo numérico em “Adicionar prova”

**Objetivo:** executar o plano aprovado pelo usuário 0 na conversa de 22/12/2026 depois da revisão visual dos prints: tirar o campo de distância do formato de 4 chips grandes misturando unidade e nome de prova, permitir provas como 7 km e 15 km, trocar “Meia maratona”/“Maratona” por distâncias em numeral e manter as regras existentes conservadoras e documentadas.

**Decisão (ADR 0095 aceito e implementado):** `RaceDistance` vira value class em metros exatos (1–42,2 km; uma casa decimal = 100 m), com canônicos 5.000 / 10.000 / 21.097,5 / 42.195 m e presets `5/10/21,1/42,2` (21,1 e 42,2 digitados ou tocados normalizam para os metros oficiais); `RaceDistanceClass` (`FIVE_K`/`TEN_K`/`HALF_MARATHON`/`MARATHON`) é derivado por arredondamento conservador para cima (`≤5` → 5K; `>5–10` → 10K; `>10–21,1` → meia; `>21,1–42,2` → maratona) e governa taper/corte/micro-dose/recuperação/horizonte/`PEAK`/`RACE_PACE`/`CoachGuards`; projeção, previsão VDOT, auto-conclusão 90–110% e rótulos usam os metros exatos (Riegel continua só 5–21,1 km). O formulário passa a ter um `OutlinedTextField` numérico com sufixo `km` + atalhos compactos `FilterChip` (`5`, `10`, `21,1`, `42,2`, 48 dp), validação inline e erros “Informe uma distância entre 1 e 42,2 km.” / “Use até uma casa decimal (ex.: 15 ou 15,5).”. Rótulos numéricos substituem “Meia maratona”/“Maratona” no card da prova, histórico, Hoje, lembrete, ciclo, metas do perfil/onboarding e copy de pace (`21,1 km`, `42,2 km`); o onboarding mantém as quatro metas canônicas. Room **v33** (`MIGRATION_32_33`) troca `race_events.distance` TEXT por `distanceMeters REAL NOT NULL`, com backfill dos quatro nomes legados e recriação de índices/FK; sem `fallbackToDestructiveMigration`. Export aditivo com `distanceMeters` + `distance` derivado; hashes canônicos preservados (`FIVE_K` etc.; custom `CUSTOM_<metros>`).

**Concluído:** modelo/dados — `RaceDistance`/`RaceDistanceClass` em `core:model`, `RaceEventEntity.distanceMeters`, `RaceEventRepository`, `DatabaseMigrationsV33`, `MeuCoachDatabase.VERSION = 33`, schema `33.json`, export em `UserDataRepository`; domínio — `RacePlan`, `MacroPlan`, `WeeklyPlanQuality`, `RecoveryWindow`, `CoachGuards`, `SessionLibrary` (título custom “Pace de prova 7 km/15 km”, alvo `GOAL_KM:<km>`, título canônico “Pace de prova 21,1 km/42,2 km”), `RacePace`, `WorkoutStructure`, `RaceTimePrediction` (Riegel 5–21,1 km), `PlanningGoalResolver` (classe conservadora + metros exatos), textos numéricos; app — `RaceDistanceInput.kt` (sanitize/parse/format/erros), `RaceEventCard` (campo + atalhos + erros inline), `RaceEventLabels`, `CycleOverviewFormat`, `ProfileLabels`; docs — ADR 0095 novo, emendas nos ADRs 0030/0036/0037/0088, `SPORTS_SCIENCE.md` 1.54, `ARCHITECTURE.md` 1.34, `DATA_MODEL.md` 2.20, `DESIGN_SYSTEM.md` 2.12, `PRODUCT.md`, `COMMUNICATION.md`, `TESTING.md` 1.71, `DECISIONS.md` 2.39, `ROADMAP.md` 1.148 e este diário. Testes novos/atualizados (+25 `@Test`): `RaceEventTest` (+4: faixa custom, classe conservadora, rótulos pt-BR, chaves canônicas), `CustomRaceDistanceTest` (7 testes: regras por classe, horizonte, recuperação, `PEAK`/copy, projeção por metros, previsão/Riegel, rationale), `PlanningGoalResolverTest` (+1), `RaceEventRepositoryTest` (+1), `MeuCoachDatabaseMigrationTest` (+1 dedicado 32→33 e cadeias 1→33), `RaceDistanceInputTest` (+4), `RaceEventSectionTest` (+6 UI: 7 km, 15,5 km, preset 21,1 exato, erros, edição preservando 21.097,5, rótulos numéricos, 48 dp) e ajustes em `RaceEventLabelsTest`/`ProfileLabelsTest`/`RacePaceTest`/fixtures de `entries`. Goldens canônicos sem mudança.

**Verificação:** `./gradlew check --no-parallel` completo verde (2m34s; inclui `:core:domain:test`, `:core:data:testDebugUnitTest`, `:app:testDebugUnitTest` 2.500 casos, detekt, lint e `koverVerify`); `./gradlew spotlessCheck --no-parallel` verde; `python3 tools/check_docs.py` OK (Room v33, weekly-plan-v20, 4905 `@Test`, links resolvidos, 24 evidence DOIs); `./gradlew :app:verifyRoborazziDebug --no-parallel` verde após regravar 4 screenshots do onboarding (etapa 1: `onboarding-goal-dark`, `onboarding-day-preferences-dark/light/error-dark`) com o compare revisado — único diff é a troca de “Meia maratona”/“Maratona” por `21,1 km`/`42,2 km`; `./gradlew :app:assembleDebug` verde. **Pendências:** validação visual no aparelho (dark/light, 200%, TalkBack) do novo campo e dos rótulos; ultra (>42,2 km) e distância custom no objetivo do onboarding ficam fora desta decisão; nada commitado — aguardando pedido explícito do usuário 0.

## Sessão 2026-12-20 — Tour de primeiro acesso (Fase 5, T19/T20/T22): replay, Guia e docs finais

**Objetivo:** fechar o `PLANO_TOUR_PRIMEIRO_ACESSO`: Perfil → Ajuda com replay na cena certa e hint correto, Guia consumindo a copy-mãe do tour, piloto registrado e docs de fechamento — sem commit (o usuário pede quando quiser).

**Concluído:** T19 — concluir/pular o pager agora reseta `scene`/`step` no `TutorialViewModel` (o VM compartilhado da raiz mantinha a última cena em memória e o replay reabria na cena 5; a store já era limpa pelo `markIntroDone`); replay não toca o checklist (asserts de `isChecklistStarted/Reopened` falsos); hint de versão segue só para quem viu < v4 (`ProfileScreenTest`/`ProfileViewModelTest` existentes). T20 — o capítulo "Como o Coach decide" do Guia referencia `tour_scene_4_body` e `guide_coach_body` foi igualado ao mesmo texto, travado por igualdade no `TutorialCopyTest` (sem divergência silenciosa); demais capítulos mantidos (são squash/superset com conteúdo próprio, deep links intactos). T22 — `PRODUCT.md` §4 registra o tour em 3 camadas; `GUIA_IMPLEMENTACAO_BOAS_VINDAS.md` marcado superseded por este plano (invariantes preservadas); `DESIGN_SYSTEM.md` §7.1 ganha `TourHeroRoute`/`TourPhoneFrame`/`TourTabMap`/`TourSpotlightOverlay`/`TourCalloutCard` e a spec nova do checklist/dica; `TESTING.md` 1.70. T21 — **não executado**: `adb devices` vazio neste ambiente; roteiro datado registrado no §11 do plano como pendência do piloto no S24 (não é TODO escondido: está nas Pendências abaixo e no status da Fase 5).

**Verificação:** `./gradlew check spotlessCheck verifyRoborazziDebug` verdes (goldens do Guia regravados após revisão visual do compare — única mudança é o corpo do capítulo do Coach); `check_docs.py` OK (4.880 `@Test`). **Pendências:** T21 piloto em aparelho limpo (S24) conforme §11 do plano; nada commitado — aguardando pedido explícito de commit/push do usuário 0.

## Sessão 2026-12-20 — Tour de primeiro acesso (Fase 4, T17–T18): dicas contextuais por sucesso

**Objetivo:** continuar o `PLANO_TOUR_PRIMEIRO_ACESSO` após a Fase 3: cinco dicas novas (Camada 3) armadas somente pelo sucesso real que explicam, exibidas uma vez nas telas reais — cancelar import, negar permissão ou reabrir tela nunca arma dica.

**Concluído:** T17 — `FirstRunTipIds` ganha `FIRST_IMPORT` (chave legada `"first-import"` preservada), `RUN_DETAIL_STORY`, `HEALTH_CONNECTED`, `COACH_FIRST_OPEN` e `CALIBRATION_HINT`; armação no sucesso: import aceito (`StagedImportProcessor`, ramo `ImportResult.Imported` — duplicado/falha não armam), detalhe com amostras GPS (`ActivityDetailViewModel`), transição para Health autorizado (`HealthConnectViewModel.refresh`, mesmo ponto do `FirstActionType.HEALTH`), primeira abertura do Coach (`CoachViewModel.init` — o store nunca rearma após exibida) e treino elegível visto no Perfil (`ProfileViewModel` roda o `CalibrationCandidateDetector` canônico sobre as amostras dos resumos recentes na janela/duração do detector, sem regra nova; sem calibração salva). T18 — cards `FirstRunTipCard` nas telas reais, um por tela, com gate `isDue` no estado do VM e copy `tour_tip_*` do recurso: topo de Corridas (card legado hardcoded migrado para o gate + strings), Detalhe sob o cabeçalho, Saúde no topo da lista, Coach no início do feed e Perfil acima do card de calibração com ação real "Calibrar" (`guide_calibration_action`); nenhuma dica é composta sobre a rota do tour. Títulos novos travados pelo `TutorialCopyTest`.

**Verificação:** testes novos falharam antes (refs inexistentes) e passaram depois; `./gradlew check spotlessCheck verifyRoborazziDebug` verdes; `check_docs.py` OK (4.877 `@Test`, +14). **Pendências:** Fase 5 (T19–T22 replay/Guia, piloto em aparelho limpo e docs finais); nada commitado.

## Sessão 2026-12-20 — Tour de primeiro acesso (Fase 3, T14–T16): spotlights sobre o Hoje real

**Objetivo:** continuar o `PLANO_TOUR_PRIMEIRO_ACESSO` após a Fase 2: overlay de spotlight + callout no designsystem, âncoras S1–S4 no Hoje real, máquina de sequência/skip/retomada e checklist "Primeiros passos" repaginado — tour somente leitura, sem schema/motor/dep nova.

**Concluído:** T14 — `TourSpotlightOverlay` (scrim `background` 65%, cutout even-odd com anel acento 2 dp, toque fora consumido sem avançar) + `TourCalloutCard` (título `heading` com foco inicial, 1 primária ≥48 dp, "Pular tudo") em `core:designsystem`, com goldens dark/light; âncoras S1 prontidão / S2 treino / S3 plano registradas no `TodayScreen` via `TourAnchorBox` (`onGloballyPositioned` em coordenadas de janela + `DisposableEffect` limpando ao sair da viewport, tags `tour-anchor-*`) e S4 na barra real do `MeuCoachApp`. T15 — máquina no `TutorialViewModel`: concluir o pager assentado inicia S1 (`spotlightStep` persistido em `TutorialStore`), Entendi avança S1→S4 (S4 fecha com "Ver meu treino de hoje"), pular grava `seen` + `markSpotlightSkippedAt(step)`, completar grava `markSpotlightCompleted`, retomada pós-morte de processo pela reconciliação no `render`, voltar do sistema dispensa a camada; supressão total sem plano persistido, em dia de prova, com gate de sync aberto (`isSyncingData` novo no estado) ou decisão não assentada (loading); Começo usa corpo próprio em S1/S2 (caminhada-corrida/tempo total, sem pace/sono) via strings `tour_spotlight_*_start_body` travadas pelo `TutorialCopyTest`. O host dos spotlights vive na raiz do `MainContent` (só na rota Hoje) porque o S4 anela a barra inferior, que é irmã do `Scaffold` e não filha do Hoje. T16 — checklist repaginado: título "PRIMEIROS PASSOS", Health separado por divisor com selo "Opcional" (`McCompactPill`), estado 2/2 com "Setup pronto — o resto você liga quando quiser."; comportamento/stickiness/dispensa de 7 dias/replay intactos.

**Verificação:** testes novos falharam antes (refs inexistentes) e passaram depois; `./gradlew check spotlessCheck verifyRoborazziDebug` verdes; `check_docs.py` OK (4.863 `@Test`, +22). Os 14 goldens do Hoje foram regravados após revisão visual dos compares: além das mudanças intencionais do checklist, absorvem o drift pré-existente 71→73 da T-32 (diff conferido como só o dígito nos compares sem checklist). **Pendências:** Fase 4 (T17–T18 dicas por sucesso), replay/Guia (T19–T20) e piloto em aparelho (T21); nada commitado.

## Sessão 2026-12-20 — Tour de primeiro acesso (Fase 2, T07–T13): pager v4 de 5 cenas e rota dona

**Objetivo:** continuar o `PLANO_TOUR_PRIMEIRO_ACESSO` após a Fase 0 + Camada 1: máquina de estado v4, cenas reais nas molduras, mapa das abas, cena motor×IA e a rota `tutorial` como dona do fluxo (ADR 0094).

**Concluído:** T07 — `TutorialUiState.scene` (0–4) + `step` derivado, `isStartToRun` do plano persistido, `TourSpotlightState` reservado, persistência de `tourLastScene` e métricas de skip/versão (testes de restauração/clamp/skip). T08 — cenas do plano e do loop dentro de `TourPhoneFrame` (painel genérico removido; moldura única, sem card aninhado). T09 — cena 3 “Cinco lugares, um por pergunta” com `TourTabMap` interativo (5 abas reais + nota do Perfil no avatar), descrição selecionada com live region educada. T10 — cena 4 “Quem decide é o plano. A IA só explica.” (a palavra vedada em tela segue proibida; o gate de vocabulário pegou e a copy foi corrigida). T11 — primeira ação reusada como cena 5, CTA contextual e ramos loading/erro/sem plano/prova intactos. T12 — pager de 5 páginas com progresso “Passo X de 5”, voltar/pular/back idênticos ao contrato atual. T13 — **ADR 0094**: primeira vez e replay pela rota `tutorial` (ViewModel externo compartilhado para o gate `seen`), overlay removido de `MainContent`, ações empilham e voltam à cena salva; `shouldShowFirstRunTutorial` → `shouldAutoOpenFirstRunTour` em `NavigationTest`. Goldens do tutorial re-gravados (páginas 1–5 dark/light) após revisão visual dos compares (cenas 3/4 novas, moldura única).

**Verificação:** suíte direcionada do tour + `PrivacyPromiseTest` verde; `verifyRoborazziDebug` (tutorial/welcome/componentes) verde; `./gradlew check` + `spotlessCheck` verdes; `check_docs.py` OK (4.841 `@Test`). **Pendências:** Fase 3 (spotlights T14–T16), Camada 3 (T17–T18), replay/Guia (T19–T20) e piloto em aparelho (T21); nada commitado.

## Sessão 2026-12-20 — Tour de primeiro acesso (Fase 0 + T05): fundações e boas-vindas

**Objetivo:** iniciar o upgrade do tour de primeiro acesso conforme `docs/PLANO_TOUR_PRIMEIRO_ACESSO.md` (derivado do roteiro de apresentação do app): Fase 0 completa (T01–T04) e a Camada 1 (T05/T06), sem trocar as cenas atuais do tutorial.

**Concluído:** T01 — strings `tour_*` (boas-vindas, cena 3 das 5 abas, cena 4 motor×IA, spotlights S1–S4, 5 dicas da Camada 3) + `TutorialCopyTest` travando duração fixa, jargão proibido (TRIMP/ACWR/VDOT/LTHR/taper/qualidade/IDs) e corpo ≤ 30 palavras. T02 — `CURRENT_INTRO_VERSION` 3 → 4 (hint não-bloqueante; legado v3 coberto em `TutorialStoreTest`) + campos aditivos em `TutorialStore` (`welcomeSeen`, `tourLastScene`, `spotlightStep`; `markIntroDone` limpa posição). T03 — `FirstRunMetricsStore` ganha `welcomeSeenAt`, `tourVersionReached`, `tourSkippedAtScene`, `spotlightCompletedAt`, `spotlightSkippedAt(+Step)` no export/reset existentes. T04 — `TourHeroRoute` (rota desenhada 1× em 320 ms, reduced-motion estática), `TourPhoneFrame` e `TourTabMap` (mock interativo da barra real) em `core:designsystem`, com previews e goldens dark/light. T05 — `WelcomeScreen` (cena 0) no gate: `profile == null && !welcomeSeen` mostra a promessa antes do formulário; `ProfileGateViewModel` injeta `TutorialStore`/`FirstRunMetricsStore` e expõe `markWelcomeSeen()`; link "Como usamos seus dados" expande inline o capítulo de dados do Guia (as abas do Guia exigem perfil). T06 — confirmado por inspeção + teste existente (`CheckInViewModelTest`: falha não marca, sucesso marca `CHECK_IN` e arma a dica; import/health idem nos seus pontos de sucesso).

**Verificação:** testes novos falharam antes (refs inexistentes) e passaram depois; suíte direcionada do tour (Welcome/TourComponents/Tutorial*/FirstRun*/DataManagement) verde; `verifyRoborazziDebug` dos goldens novos verde após revisão visual dos compares; `spotlessApply` verde. **Pendências:** T07+ (pager v4, rota dona do fluxo com ADR, spotlights, dicas da Camada 3) conforme o plano; nada commitado.

## Sessão 2026-12-20 — T-44 (plano de peso corporal): histórico de lesão prévia como contexto + copy de baixo peso (P1-4)

**Objetivo:** executar somente a T-44 (P1-4) sobre a working tree da T-43 (ainda não commitada, como instruído): campo opcional de problema/lesão prévia como **contexto**, nunca diagnóstico nem gate clínico, ausência = `null` sem penalidade, mais a copy de baixo peso do R-06 — sem gate por IMC (M-11 reafirmado na T-41), sem prescrição de emagrecimento/dieta/musculação, sem promessa de prevenção de lesão e sem antecipar T-45/T-46.

**Decisão (usuário 0, 20/12/2026, aceite explícito via ferramenta de decisão — pacote integral recomendado):** ADR 0093 — (1) campo no **perfil** `recentRunningProblem: Boolean?` (pergunta tri-estado opcional “Nos últimos 3 meses, um problema ou lesão ligado à corrida interrompeu ou reduziu seus treinos?”, sem local/data/diagnóstico; schema Room **v32** aditivo, export/reset); (2) uso **só como contexto/copy** na prescrição diária planejada não-descanso (`R-SAFE-04` `LIMITED` com nova `EV-LINDMAN-2025` apenas pela direção problema prévio → cautela — o braço de IMC da evidência nunca é usado, M-11), com menção à caminhada de baixo impacto somente em dia fácil/longo sem mudar a oferta da T-42; nenhum número, gate, hash ou fingerprint muda; sem-plano/Começo/semanal fora desta fatia; (3) baixo peso **não detectado** por desenho (sem cálculo de IMC/composição): só linha estática descritiva junto de altura/peso no perfil + §9.4 honesto (`R-SAFE-02/03`); (4) sem valor bruto do campo no Coach. Alternativas rejeitadas/adiadas no ADR: check-in diário, cautela numérica de dose, leitura no gerador semanal, regra sem evidência, detecção de baixo peso por IMC e expiração automática do relato.

**Concluído:** modelo/dados — `AthleteProfile.recentRunningProblem` nullable, coluna aditiva v32 (`MIGRATION_31_32` sem backfill, legado `NULL` = não respondido, `32.json`, cadeias 1→32 e dedicada 31→32), mapper, export com `null` explícito e reset pelo caminho existente. Domínio — `previousProblemHint` no `DailyPrescriptionEngine.build()` (só tipos não-descanso; frase de cautela + opção de caminhada em fácil/longo), `R-SAFE-04` e `EV-LINDMAN-2025` no `ExplanationCatalog` com emissor único; motores `weekly-plan-v20`/`daily-prescription-v14`, `PlanningFingerprint` e hash diário intactos. UI — pergunta tri-estado opcional na rotina do onboarding/editar perfil (48 dp, TalkBack, padrão da dor focal), resumo no perfil só quando respondido, linha estática “Peso e altura ficam só no perfil: o app não usa peso ou IMC para prescrever, não celebra perda de peso e não prescreve dieta.” Testes novos (**9** `@Test`: 4.814 → **4.823**): `PreviousRunningProblemTest` (4: relatado em fácil com regra/evidência e alvos/duração/confiança/hash idênticos ao neutro; `null`/`false` idênticos ao atual; qualidade mantida sem bloqueio e sem menção à caminhada; descanso inalterado), migração dedicada 31→32 (+1; cadeias 1→32 e dedicado 30→31 encadeado até 32), `ProfileRepositoryTest` (+1 round-trip), asserts de export no `UserDataRepositoryTest`, `OnboardingFormTest` (+1 round-trip tri-estado), `ProfileScreenTest` (+1 resumo/linha + scroll robusto nas ofertas de FC) e `ProfileLabelsTest` (+1 tri-estado); `ExplanationCatalogTest` estendido com `R-SAFE-04`/`EV-LINDMAN-2025`. Docs na mesma tarefa: `SPORTS_SCIENCE.md` **1.53** (§4.1/§9.2/§9.4/§13/§14), `DATA_MODEL.md` **2.19** (v32), `ARCHITECTURE.md` **1.33** (v32), `TESTING.md` **1.67**, `DECISIONS.md` **2.37**, ADR 0093 (aceito + nota de implementação), `tools/evidence_metadata.json` (metadados Crossref de Lindman 2025) e `PLANO_ACAO` (T-44 concluída); `ROADMAP.md` não tocado (a tarefa não altera o roadmap). 6 screenshots do perfil regravados após revisão visual do compare (único diff: a linha estática nova, deslocando o conteúdo abaixo); nenhum dado real usado.

**Verificação:** testes novos falharam antes da implementação (compilação: `recentRunningProblem` inexistente) e passaram depois; `./gradlew :core:domain:test` e `:core:data:testDebugUnitTest` completos verdes; `./gradlew :app:testDebugUnitTest --tests "*Onboarding*" --tests "*Profile*"` verde (após corrigir o scroll dos 2 testes de oferta de FC, sem reduzir assert); `./gradlew check --no-parallel` verde (testes dos três módulos, detekt, lint e `koverVerify`); `./gradlew spotlessApply`, `spotlessCheck` e `koverVerify` verdes; `python3 tools/check_docs.py` OK (`Room v32, weekly-plan-v20, 4823 @Test, links resolved, 24 evidence DOIs`); `git diff --check` sem erros; `grep -w` de `weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass` em `core/domain/src/main` vazio; `verifyRoborazziDebug` (perfil + onboarding) verde após a regrava revisada — drift pré-existente do Hoje (71→73, T-32) não tocado. **Pendências:** drift pré-existente dos screenshots do Hoje (71→73, T-32 — não regenerado nesta sessão); limitações documentadas do ADR 0093 (relato sem expiração automática; sem-plano/Começo/semanal não leem o campo; baixo peso não detectado por desenho); efeito clínico **NÃO VERIFICÁVEL** sem piloto; T-43+T-44 seguem não commitadas na working tree (commit só a pedido explícito); T-45/T-46 pendentes/condicionais. **Próximo passo:** T-45 é condicional (só com uso longitudinal comprovado + ADR que permita) e T-46 prefere adiar — nenhum dos dois sem decisão de produto; nenhuma tarefa P1 do plano de peso corporal resta pendente.

## Sessão 2026-12-20 — T-43 (plano de peso corporal): calor — reforço de copy/medida em `HOT` (P1-3)

**Objetivo:** executar somente a T-43 (P1-3) no ramo decidido na T-41 (ADR 0087 mantido, M-11 "IMC não é gate" reafirmado): reforçar apenas copy/medida **genérica** em `HOT` reutilizando textos/componentes existentes, sem usar peso/altura/IMC/BSA em nenhuma decisão ou copy personalizada por massa, sem mudar nenhum número de alvo além do `R-PLAN-07` vigente, sem WBGT/percentual novo/fonte nova de clima/schema, sem mudar a precedência autorreporte > forecast nem o override de esteira, e sem antecipar T-44/T-45/T-46.

**Inspeção do estado real antes de tocar:** `HeatPolicy`/`HeatSignal` (autorreporte salvo vence inclusive `NONE`; forecast `HOT` só sem check-in; override de esteira suprime só o forecast — travados por `HeatSignalTest`/engine existentes); `R-PLAN-07` em `PrescriptionTargets.withHeat` (+3% de pace com `distanceKm` recalculada do pace ajustado a 0,1 km, ou RPE +1 sem pace/distância, FC intacta) e no `WorkoutRecommender` sem plano; `heatHint` da rationale nomeava pace/FC/esteira mas **omitía** sombra/início do dia/água (a frase existia só no Começo com calor planejado); briefing "Se estiver difícil" (`SessionBriefingEngine.ifHard`) era genérico e ignorava o calor, embora as seções de hidratação estática do ADR 0029 já apareçam sempre no briefing; pré-preenchimento do check-in pelo forecast (≤6 h, sem check-in salvo) e a visita do Começo (self-report `HOT` troca corrida por caminhada, forecast sozinho nunca) já corretos; a caminhada de baixo impacto aceita (`R-PLAN-16`, T-42) herdava a rationale de calor do fácil/longo com a menção ao pace, mas sem alvos de pace.

**Concluído (somente copy em `core/domain`, nenhum número, motor ou schema tocado):** a frase genérica já existente "Prefira sombra ou o início do dia e beba água" (Começo com calor; água = copy estática do ADR 0029, sem números) passou a fechar o `heatHint` do plano (nomeando o +3%/RPE e a FC como guia vigentes, esteira quando há acesso), o `heatHint` sem plano do `WorkoutRecommender` (substituindo "início da manhã") e a caminhada do Começo sem plano; o dia sem plano reduzido por dor ganhou a mesma medida ao lado de FC/redução de ritmo. O briefing ganhou a frase somente quando a prescrição persistida carrega calor (`appliedHeat != null` ou `R-PLAN-07` nos `ruleIds`) e nunca em descanso — leitura pura da prescrição, sem novo número. Na caminhada de baixo impacto aceita em dia `HOT`, a rationale declara "Caminhada sem pace prescrito: guie pelo esforço conversável" (alvos seguem só RPE 3, como na T-42). Sem bump de `daily-prescription-v14`/`weekly-plan-v20`, sem schema (Room v31), sem `PlanningFingerprint` novo e sem ADR (copy corrente, precedente T-34). Testes novos (**4** `@Test`: 4.810 → **4.814**): `DailyPrescriptionEngineTest` (+1: `HOT` × neutro com duração/FC/zona idênticos, distância só pela derivação vigente, rationale com as medidas; neutro sem elas), `SessionBriefingEngineTest` (+2: `HOT` com medidas e alvos copiados; neutro/descanso `HOT` genéricos), `LowImpactWalkTest` (+1: aceite em dia `HOT` sem pace/FC/distância, mesma duração do corrido, com as medidas), além de asserts acrescidos em `WorkoutRecommenderTest` (2 testes existentes) e `StartToRunPrescriptionTest` (2 existentes: Começo planejado/sem plano com self-report `HOT` = caminhada com as medidas e sem pace/FC). Docs na mesma tarefa: `SPORTS_SCIENCE.md` **1.52** (§8.9/§9.4/§14 `R-PLAN-07`), `TESTING.md` **1.66**, `PLANO_ACAO` (T-43 concluída); `ROADMAP.md` não tocado (a tarefa não altera o roadmap); `DECISIONS`/ADR sem mudança (nenhuma decisão nova de comportamento). Nenhum dado real usado.

**Verificação:** testes novos falharam antes da copy (5 asserções: engine, briefing, baixo impacto `HOT`, Começo sem plano e recommender — compilando e rodando) e passaram depois; `./gradlew :core:domain:test` completo verde; `./gradlew :app:testDebugUnitTest --tests "*Today*" --tests "*CheckIn*"` verde; `./gradlew check`, `spotlessCheck`, `koverVerify` verdes (registrados na rodada final desta sessão); `python3 tools/check_docs.py` OK (`Room v31, weekly-plan-v20, 4814 @Test, links resolved, 23 evidence DOIs`); `grep -w` de `weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass` em `core/domain/src/main` vazio; `verifyRoborazziDebug` (Hoje + briefing) acusou só os 14 diffs pré-existentes do Hoje (prontidão 71→73, T-32 — compare das telas de calor conferido visualmente: único diff é o 71→73; briefing sem diff) — nada regenerado; revisão manual dos trechos de copy no diff. Motores `daily-prescription-v14`/`weekly-plan-v20` e Room v31 intactos (diff restrito a 3 arquivos de copy no domínio + testes). **Pendências:** drift pré-existente dos screenshots do Hoje (71→73, T-32 — não regenerado nesta sessão); T-44 (histórico de lesão prévia), T-45 e T-46 seguem pendentes nos seus escopos/condicionais. **Próximo passo:** T-44 — histórico de lesão prévia como contexto + copy de baixo peso, somente após a decisão da T-43 ora registrada.

## Sessão 2026-12-20 — T-42 (plano de peso corporal): alternativa opcional de baixo impacto (`R-PLAN-16`, ADR 0092) (P1-2)

**Objetivo:** executar somente a T-42 (P1-2) conforme o ADR 0092 aceito em 20/12/2026: oferta opcional por dia de caminhada em ritmo leve (esteira inclinada ou ao ar livre) no lugar de parte do volume fácil/longo prescrito, com minutos de corrida e de baixo impacto contados separadamente, sem alimentar `StrongRun`/`strongMinutes`, sem desbloquear qualidade e sem nenhum uso de peso/IMC (M-11 reafirmado na T-41) — sem bicicleta/água (Fase B de modalidade), sem prescrição de musculação/emagrecimento e sem antecipar T-43/T-44/T-45/T-46.

**Decisão (usuário 0, 20/12/2026, aceite explícito via ferramenta de decisão — pacote integral recomendado):** (1) oferta **por dia no Hoje**, somente quando a prescrição é `EASY`/`LONG` de sessão `PLANNED` fora do Começo; aceitar grava a data (store efêmera espelho do override de esteira), desfazer antes de concluir volta ao prescrito, recusar só esconde na sessão e nunca penaliza; sem preferência de perfil e sem mudar o plano semanal; (2) motor: sinal no `DailyPrescriptionInput` + hash, bump `daily-prescription-v14`, **mesma duração já prescrita** (reduções de prontidão/dor não são devolvidas), tipo `EASY` com bloco único `WALK`, alvos só de esforço (RPE 3 conversável, sem pace/FC/distância nem % de inclinação prescrito), nova `R-PLAN-16` `LIMITED` citando apenas `EV-ACSM-2018`/`EV-VANHOOREN-2020` existentes, nunca em `REST`/`QUALITY`/sem plano/Começo/dia encerrado; (3) registro: Room **v31** aditivo com `lowImpact` em `session_executions` (legado `false`), `MANUAL → ACTIVITY` preserva o marcador, arquivo `Sport.WALKING` continua não vinculável nesta fatia; (4) contagem: atividade vinculada a execução de baixo impacto fora de `StrongRun`/`strongMinutes` (volume/mesociclo/longão da graduação intactos) e dentro de `lowImpactMinutes` nomeado na revisão semanal; `strongCompletionRatio`, carga, resolver de longão e esforços inalterados como limitações documentadas; (5) UI no padrão `RaceDayCard` (48 dp+, TalkBack), briefing só leitura mostrando a caminhada. Esteira correndo continua corrida (`R-MOD-01`, N-13).

**Concluído:** domínio — `WorkoutStructure.lowImpact` no JSON (codec aditivo, precedente `startToRunWeek`), `DailyPrescriptionInput.lowImpactWalk` no hash, transformação pós-gates no `DailyPrescriptionEngine` (título "Caminhada inclinada"/"Caminhada longa", `DOWNGRADE` só no `LONG` mantido, regras/evidências do ramo preservadas + `R-PLAN-16`), `LowImpactRun`/`VolumeReference.lowImpactMinutes` no builder e `WeeklyVolume.lowImpactMin` na revisão; bump `daily-prescription-v14` (semanal e `PlanningFingerprint` intactos). Dados — `SessionExecution.lowImpact`, coluna aditiva v31 (`MIGRATION_30_31` sem backfill nem `fallbackToDestructiveMigration`, `31.json` gerado, cadeias 1→31), parâmetros nos caminhos de conclusão (marcador derivado da prescrição do dia em `CompleteSession`; correção manual→atividade preserva; reparo de legado recebe o sinal da prescrição), export com o campo e reset pelo caminho existente (+ store da escolha limpa no `DataResetCoordinator`). Aplicação/UI — `LowImpactWalkStore` (SharedPreferences por data, DI + reset), sinal fiado em `RefreshTodayPrescription` e no Hoje, oferta aceitar/recusar/desfazer no cartão do treino (padrão `RaceDayCard`, briefing mostra os passos de caminhada), projeção de volume excluindo as atividades marcadas em **todos** os chamadores de produção (Hoje ×2, preview, `ReplanContextBuilder`, perfil, graduação — execuções via `TrainingSignals.executions`/`TodayContext.executions`) e revisão semanal separando os minutos (assembler + cards de Tendências/Coach). Testes novos (**16** `@Test`: 4.794 → **4.810**): `LowImpactWalkTest` (6), `WeeklyReviewCalculatorTest` (+1), migração dedicada 30→31 (+1; cadeias atualizadas), `SessionExecutionRepositoryTest` (+1 marcador/preservação) e `WorkoutStructureJsonTest` (+1), `VolumeReferenceProjectionTest` (+1), `WeeklyReviewAssemblerTest` (+1), `TodayViewModelPersistTest` (+1 oferta aceitar/recusar/desfazer), `TodayLowImpactOfferTest` (2, UI) e `WeeklyReviewFormatTest` (+1). Docs na mesma tarefa: `SPORTS_SCIENCE.md` **1.51** (§9.4/§13/§14), `DATA_MODEL.md` **2.18** (v31), `ARCHITECTURE.md` **1.32** (v31/`daily-prescription-v14`), `TESTING.md` **1.65**, `DECISIONS.md` **2.36**, ADR 0092 (aceito + nota de implementação), baseline do detekt com a nova assinatura de `WeeklyReviewCalculator.calculate` e `PLANO_ACAO` (T-42 concluída); `ROADMAP.md` não tocado (a tarefa não altera o roadmap). Room v30→v31 só nas execuções; prontidão, carga, calor, dose inicial, ponte, dor e dados de saúde intactos; nenhum dado real usado.

**Verificação:** testes novos falharam antes da implementação (compilação: `lowImpact`/`lowImpactWalk`/`LowImpactRun` inexistentes) e passaram depois; `./gradlew check -x spotlessMiscCheck --no-parallel` verde (testes dos três módulos, detekt — corrigidos baseline da assinatura e `LongParameterList` do refresh —, lint e `koverVerify`); `./gradlew spotlessApply`, `spotlessCheck` e `spotlessMiscCheck` verdes; `python3 tools/check_docs.py` OK (`Room v31, weekly-plan-v20, 4810 @Test, links resolved, 23 evidence DOIs`); `git diff --check` sem erros; `grep -w` de `weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass` em `core/domain/src/main` vazio; `verifyRoborazziDebug` (Hoje + briefing) acusou só os 14 diffs pré-existentes do Hoje (prontidão 71→73, T-32 — compare conferido, bloco novo ausente dos fixtures por padrão) — nada regenerado. **Pendências:** drift pré-existente dos screenshots do Hoje (71→73, T-32 — não regenerado nesta sessão); limitações documentadas do ADR 0092 §2.4 (rótulo `REAL_STRONG` do resolver, esforços de graduação, carga incluindo a caminhada e arquivo `WALKING` não vinculável — discriminador completo é Fase B); T-43 (calor genérico), T-44, T-45 e T-46 seguem pendentes nos seus escopos. **Próximo passo:** T-43 — calor: reforço genérico de copy/medida em `HOT` (ramo decidido na T-41: sem contexto de massa).

## Sessão 2026-12-20 — T-41 (plano de peso corporal): decisão de produto/ADR sobre IMC e contexto de massa (P1-1, portão)

**Objetivo:** executar somente a T-41 (P1-1, portão de decisão — não é tarefa de código) conforme `docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md`: decidir manter o ADR 0087 sem diferenciação por IMC ou emendá-lo para permitir contexto de massa com limites escritos, sem tocar nenhum `.kt` de produção/teste, schema/migração (Room v30 vigente), fixtures, goldens ou versões de motor (`weekly-plan-v20`/`daily-prescription-v13` intactos), sem implementar `BodyMassContext`/gate por IMC/dose por kg/ajuste de pace-FC-zonas por peso e sem antecipar T-42/T-43/T-44/T-45/T-46, nem mesmo parcialmente.

**Decisão (usuário 0, 20/12/2026, aceite explícito via ferramenta de decisão — manter, opção recomendada):** **manter o ADR 0087 sem diferenciação por IMC**. "IMC não é gate" (M-11) segue vigente e reafirmado: nenhum código usará IMC/BSA/peso em dose, roteamento, pace, FC, zonas ou calor; peso/altura seguem apenas descritivos no perfil/export, fora de prescrição/calibração. As correções de P0 já atacam o risco real sem massa corporal — dose inicial por experiência/histórico (T-37), ponte pós-Começo (T-38) e dor/tolerância `R-START-02` (T-40) — e a evidência disponível é observacional e específica por lesão, sem sustentar gate. Qualquer contexto de massa futuro só valeria com ADR novo/emenda aceita explicitamente, com limites escritos (`BodyMassContext` com `null` ausente, ausência nunca penaliza nem muda nada; escopo limitado por escrito, nunca pace/FC/zonas/carga por kg/BSA fino; bump avaliado de `PlanningFingerprint`/`DailyPrescriptionHash`; força `LIMITED` citando apenas evidências existentes, nenhum `EV-*`/DOI inventado; testes do que muda e do que não muda — 60 vs 100 kg com zonas/pace/FC idênticos; revisão antiestigma/UX e de privacidade) e implementação especificada em tarefa separada (T-41b, condicional) — **T-41b não se aplica** porque a decisão foi manter, e nada foi implementado nesta sessão. T-42 (baixo impacto opcional, ADR 0092) e T-43 (calor genérico) podem seguir sem contexto de massa.

**Concluído (somente docs/ADR; nenhum `.kt`):** `DECISIONS.md` **2.35** (revisão nova + linha do ADR 0087 na tabela + decisão menor "IMC não é gate — reafirmado"); nota datada de reafirmação (T-41) no ADR 0087 (M-11 segue vigente; notas T-36/T-38/T-40 preservadas como histórico, §2.6/§2.7 intactos); `SPORTS_SCIENCE.md` **1.50** (§4.1 peso/altura apenas descritivos fora de prescrição/calibração/fingerprint/hash; §9.4 IMC não é gate, nenhum uso em decisão, cross-training de baixo impacto e progressão por IMC seguem não implementados/planejados em T-42/T-43 genéricos sem massa); `DATA_MODEL.md` **2.17** (`weightKg`/`heightCm` descritivos, `BodyMeasurement`/`WeightRecord` planejados sem tabela e sem uso em decisão, condicionados a ADR novo/emenda); `PLANO_ACAO` (T-41 concluída como decisão, T-42 liberada para começar após P0, ramo genérico da T-43 registrado). `ROADMAP.md` não tocado (a decisão não altera o roadmap). Room v30, `weekly-plan-v20`/`daily-prescription-v13`, 4794 `@Test`, goldens, fixtures e dados intactos; nenhum dado real usado.

**Verificação:** `python3 tools/check_docs.py` OK (`Room v30, weekly-plan-v20, 4794 @Test, links resolved, 23 evidence DOIs`); `git diff --stat` somente docs/ADR (`DECISIONS.md`, `SPORTS_SCIENCE.md`, `DATA_MODEL.md`, `docs/adr/0087...`, `PLANO_ACAO...`, `PROGRESS.md`), nenhum `.kt`/teste/schema/fixture; `grep -w` de `weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass` em `core/domain/src/main` vazio; revisão manual dos trechos alterados. `./gradlew` não executado por ser sessão docs-only (nenhuma classe/teste/schema alterado). **Pendências:** drift pré-existente dos screenshots do Hoje (71→73, T-32 — não regenerado nesta sessão); T-43/T-44/T-45/T-46 seguem pendentes nos seus escopos/condicionais (T-45/T-46 sem uso em decisão sem ADR novo). **Próximo passo:** T-42 — alternativa opcional de baixo impacto (ADR 0092), somente após a decisão da T-41 ora tomada.

## Sessão 2026-12-20 — T-40 (plano de peso corporal): `R-START-02` implementada (dor/tolerância, schema v30, UI e regras) (P0-3b)

**Objetivo:** executar somente a T-40 (P0-3b, código) conforme o ADR 0091 aceito em 20/12/2026: campos opcionais de dor focal no check-in diário, reconciliação M-7 (`soreness` 1–5 só no Hooper; `soreness=5` isolado não dispara), condutas determinísticas e integrações com prontidão/gates/volume/Começo — sem reabrir o ADR, sem peso/altura/IMC ("IMC não é gate" segue até a T-41), sem diagnóstico/tratamento/campo anatômico e sem mudar dose inicial T-37, ponte T-38, score de prontidão ou `PlanningFingerprint`.

**Concluído:** modelo/dados — `DailyCheckIn` ganha `painLevel0to10: Int?` (com `require` 0–10), `gaitAltered: Boolean?` e `painWorseNextDay: Boolean?` (todos `null` = não respondido, nunca 0/`false`; legados válidos), `DailyCheckInEntity` com as três colunas nullable ao final, `CheckInRepository` nos dois sentidos, `UserDataRepository` exportando os três com `null` explícito (reset já apaga `daily_check_ins`) e **Room v30** (`VERSION = 30`, `MIGRATION_29_30` aditiva em `DatabaseMigrationsV30` sem backfill nem `fallbackToDestructiveMigration`, `30.json` gerado; cadeias de migração atualizadas para 30). Domínio puro — novo `PainTolerance`/`PainToleranceEvaluator` (`CLEAR`/`REDUCED`/`REST`, janela recente de 7 dias, `DailyCheckIn.painTolerance()`), com `soreness=5` isolado `CLEAR` e nenhuma palavra diagnóstica na copy. Integração — `QualityGate` com `QualityBlockReason.PAIN_TOLERANCE` (`R-START-02`/`EV-SAW-2016`) logo após doença/vermelho (`cardTitle()` e `CoachNextLabels` exaustivos); `DailyPrescriptionEngine` com o sinal ortogonal em `DailyPrescriptionInput` (REST por passada/piora citando `R-START-02`+`R-SAFE-01`; REDUCED rebaixa QUALITY/LONG, reduz EASY ou `KEEP` honesto no piso, REST planejado fica, sem plano nunca qualidade/longão — inclusive no Começo reduzido —, calor combinado inclusive na caminhada do Começo, dia encerrado nunca reescrito); `VolumeProgression` com `VolumeGrowthBlock.PAIN_TOLERANCE` após prontidão (`VolumeGates.painToleranceClear` default `true`; `NO_HISTORY`/dose inicial/ponte intactos) e `WeeklyPlanGenerator` com `WeeklyPlanInput.recentPainToleranceTriggered` (default `false`, janela derivada na borda em Hoje/preview/`ReplanContextBuilder`), citando `R-START-02` só quando bloqueia; `PlanReplanner`/`ReplanInput` com o gatilho no canonical/`inputsHash`; `StartToRunProgress.evaluate(..., painToleranceTriggered)` e `StartToRunCoordinator` (semana anterior com gatilho repete sem graduar — inclusive a 12 —; formatura contínua barrada com gatilho na semana; sem check-ins = adesão atual); `CompleteSession`/`SessionClosureReason` sem enum/campo novo (REST fecha `REST_PRESCRIBED`; REDUCED conclui com evidência). Bumps **`daily-prescription-v13`** e **`weekly-plan-v20`**; `DailyPrescriptionHash` inclui nível + valores nullable; `PlanningFingerprint` (`planning-v1`) inalterado; goldens de plano revisados sem regeneração em massa (só asserções de versão e a enumeração de `QualityBlockReason` atualizadas; `G-START-01/02` e `G-START-BRIDGE-01` seguem válidos — o golden da ponte só trocou a string `weekly-plan-v20`). UI — seção "Dor em um ponto (opcional)" sempre visível após o Hooper em `CheckInScreen`/`CheckInViewModel` (seletor 0–10 com TalkBack "N de 10" e limpar ao retocar, passada/piora em tri-estado Não respondi/Não/Sim, alvos de 48 dp; salvar segue exigindo só as 4 perguntas; rascunho de 7 dias **não** carrega a dor — só o check-in do próprio dia; histórico só exibe o respondido, nunca `null` como 0); 3 screenshots do check-in regravados após revisão visual do compare (único diff: o título da nova seção). Catálogo/copy — `ExplanationCatalog` com `R-START-02` junto do emissor; Coach sem valor bruto novo em fato/prompt/`factsUsed` (só repete o motivo determinístico via `CoachNextLabels`). Fiação — `GetTodayPrescription`/`TodayDecisionRequest` carregam o check-in do dia (só o avaliador lê a dor), `RefreshTodayPrescription` idem, `TodayViewModel` (decisão, preview diário, plano semanal e preview de domingo com a janela de 7 dias) e `ReplanContextBuilder`. Testes novos (**42** `@Test`: 4.752 → **4.794**): `PainToleranceTest` (6), `PainTolerancePrescriptionTest` (18), `DailyCheckInTest` (+1), `ExplanationCatalogTest` (+1), `PlanReplannerTest` (+1 hash), `CheckInRepositoryTest` (+2), `UserDataRepositoryTest` (+1, além dos `null` explícitos no export existente), `MeuCoachDatabaseMigrationTest` (+1 dedicada 29→30; cadeia 1→30 atualizada), `CheckInViewModelTest` (+4), `CheckInScreenTest` (+3), `StartToRunCoordinatorTest` (+3) e `CoachNextLabelsTest` (+1). Docs na mesma tarefa: `SPORTS_SCIENCE.md` **1.49** (§7.1/§9.2/§13/§14: `R-START-02` implementada), `DATA_MODEL.md` **2.16** (§3.6 v30 implementado), `ARCHITECTURE.md` **1.31** (v30 e motores), ADR 0091 (nota de implementação), ADR 0087 (nota de remissão ajustada; Fase B intacta), `TESTING.md` **1.64**, `DECISIONS.md` **2.34**, `PLANO_ACAO` (T-40 concluída); `ROADMAP.md` não tocado (a tarefa não altera o roadmap). Room v29→v30 só no check-in; prontidão/pesos/goldens de prontidão, carga, calor e T-37/T-38 intactos; nenhum dado real usado.

**Verificação:** testes novos falharam antes da implementação (compilação: `painLevel0to10`/`PainTolerance`/`PainToleranceEvaluator` inexistentes em `:core:model:test`/`:core:domain:test`) e passaram depois; `./gradlew :core:model:test :core:domain:test --tests "*PainTolerance*" --tests "*DailyCheckInTest*"` verde; `./gradlew :core:domain:test` completo verde (1.865, goldens inclusos; as únicas falhas iniciais foram as 4 asserções de contrato atualizadas — versões `daily-prescription-v13`/`weekly-plan-v20` e a enumeração de `QualityBlockReason` —, sem regeneração em massa); `./gradlew :core:data:testDebugUnitTest --tests "*CheckInRepository*" --tests "*UserDataRepository*" --tests "*MeuCoachDatabaseMigrationTest*"` verde; `./gradlew :app:testDebugUnitTest --tests "*CheckIn*" --tests "*StartToRunCoordinatorTest*" --tests "*GetTodayPrescriptionTest*" --tests "*CoachNextLabelsTest*" --tests "*TodayPreviewTest*"` verde após revisar o compare dos screenshots (só o título da nova seção; regravados os 3 do check-in); `./gradlew check -x spotlessMiscCheck --no-parallel` verde (testes dos três módulos, detekt — corrigida a complexidade da condição do longão extraindo `longDowngrade` —, lint e `koverVerify`); `./gradlew spotlessApply`, `spotlessCheck` e `spotlessMiscCheck` verdes (o arquivo pré-existente de `docs/private` é gitignored e não entra no diff); `python3 tools/check_docs.py` OK (`Room v30, weekly-plan-v20, 4794 @Test, links resolved, 23 evidence DOIs`); `git diff --check` sem erros; `grep -w` de `weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass` em `core/domain/src/main` vazio; `grep` de `R-START-02` no código de produção só nos pontos especificados (emissores `QualityGate`/`DailyPrescriptionEngine`/`WeeklyPlanGenerator` + catálogo, além de comentários), nunca sem emissor. Revisão manual do diff (sem goldens regerados em massa, sem dado real; os 14 screenshots do Hoje com drift 71→73 da T-32 seguem pendentes e não foram tocados). **Pendências:** drift pré-existente dos screenshots do Hoje (71→73, T-32 — não regenerado nesta sessão); decisão de produto sobre IMC/contexto de massa na T-41. **Próximo passo:** T-41 — decisão de produto/ADR sobre IMC e contexto de massa (portão, não código).

## Sessão 2026-12-20 — T-39 (plano de peso corporal): ADR 0091 e especificação de dor/tolerância `R-START-02` (P0-3a)

**Objetivo:** executar somente a T-39 (P0-3a, somente docs/ADR): criar o ADR 0091 especificando dor/tolerância (`R-START-02`) a partir do estado real inspecionado, sem alterar `.kt`, testes, schema (Room v29; v30 é da T-40), fixtures ou motores (`weekly-plan-v19`/`daily-prescription-v12`), sem peso/altura/IMC ("IMC não é gate" segue até a T-41) e sem tocar T-37/T-38.

**Decisão (usuário 0, 20/12/2026, aceite explícito via ferramenta de decisão — pacote integral recomendado):** (1) modelo no **check-in diário**, campos opcionais nullable `painLevel0to10: Int?`, `gaitAltered: Boolean?`, `painWorseNextDay: Boolean?` (`null` = não respondido, nunca 0/`false`; legados válidos), servindo ao gate pré-treino — alternativa `session_executions` rejeitada (só pós-sessão; `painScale`/`GUIDED`/`runningSec` seguem Fase B do ADR 0087 §2.4); (2) reconciliação M-7: `soreness` 1–5 segue **só no Hooper** e **`soreness=5` isolado não dispara** `R-START-02` (segue podendo ser GREEN 75 com o resto ótimo — gap documentado), com seção focal opcional sempre visível na UI; (3) condutas: focal ≥3/10 **isolada reduz/rebaixa** (sem qualidade, sem aumento, Começo repete); **passada alterada ou piora no dia seguinte descansam**; combinações pelo nível mais restritivo; persistindo, orientar avaliação (`R-SAFE-01`/§9.2), sem diagnóstico/tratamento; (4) **score de prontidão intacto** — sinal ortogonal (como o calor) lido por `QualityGate`, `DailyPrescriptionEngine`, `VolumeProgression`/`WeeklyPlanGenerator` (bloquear +6%; `NO_HISTORY`/ponte/T-37/T-38 intactos) e `StartToRunCoordinator` (repetir vs avançar/graduar). Schema v30 aditivo especificado (migração 1→30, export/reset) e bumps `daily-prescription-v13`/`weekly-plan-v20` decididos para a T-40; `PlanningFingerprint` (`planning-v1`) inalterado; hash diário inclui nível + valores nullable; Coach sem valor bruto novo na T-40; nenhum `EV-*` novo (`R-SAFE-01`/§9.2 + `EV-SAW-2016` existente). **ADR 0091 aceito integralmente em 20/12/2026.**

**Concluído (somente docs/ADR; nenhum `.kt`):** inspeção em leitura de `DailyCheckIn`/`DailyCheckInEntity`/`CheckInRepository`, `CheckInReadiness` (só `illnessOrInjury` como sinal), `ReadinessCalculator` (Hooper 35% renormalizado; subjetivo `(20−hooperSum)/16×100`), `QualityGate`, `DailyPrescriptionEngine`, `VolumeProgression`/`WeeklyPlanGenerator` (`volumeGates` de prontidão; `NO_HISTORY` retorna antes dos gates), `StartToRunCoordinator`/`StartToRunProgress` (só adesão), `CompleteSession`/`SessionClosureReason` (fechamento por doença/descanso; `GUIDED` recusado), `UserDataRepository` (export por entidade; `deleteAllData` apaga `daily_check_ins`) e `DataResetCoordinator` (época + delete), `ExplanationCatalog` (sem `R-START-02`) e `ContentVocabularyTest`, `CheckInForm`/`CheckInScreen` (salva só com 4 respostas; rascunho ≤7 dias) e hashes (`DailyPrescriptionHash`, `PlanningFingerprint`). Novo `docs/adr/0091-pain-tolerance-safety-signal.md` criado **PROPOSTO**, apresentado ao usuário 0 e marcado **Aceito em 20/12/2026** com modelo de dados, tabela M-7, avaliador `PainTolerance` (`CLEAR`/`REDUCED`/`REST`), interações (prontidão/gates/volume/Começo/conclusão/export/reset/Coach/hash), UI/UX (48 dp, TalkBack, tri-estado, rascunho sem dor), `ruleId`/`evidenceId`/`confidence`, schema v30 especificado e tabela de aceite/testes da T-40. Docs: `SPORTS_SCIENCE.md` 1.48 (§7.1 reconciliação, §9.2 especificação, §13 estado, §14 `R-START-02`), `DATA_MODEL.md` 2.15 (§3.6 v30 especificado não implementado), `DECISIONS.md` 2.33 (revisão + linha do ADR 0091 aceito), `ARCHITECTURE.md` 1.30 (§6.7: avaliador ortogonal especificado), ADR 0087 (nota de remissão ao ADR 0091, §2.4 intacto) e `PLANO_ACAO` (T-39 concluída). `ROADMAP.md` não tocado (a tarefa não altera o roadmap). Room v29, motores, goldens e dados intactos; nenhum dado real usado.

**Verificação:** `python3 tools/check_docs.py` OK (`Room v29, weekly-plan-v19, 4752 @Test, links resolved, 23 evidence DOIs`); `git diff --check` sem erros e `git diff --stat` somente docs/ADR/DECISIONS/PLANO/PROGRESS (7 arquivos) + ADR 0091 novo não rastreado, nenhum `.kt`/teste/schema/fixture; `grep` com fronteira de palavra de `weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass` em `core/domain/src/main` vazio; revisão manual dos trechos alterados (ADR 0091, §7.1/§9.2/§13/§14, DATA_MODEL §3.6, DECISIONS, ARCHITECTURE §6.7, PROGRESS). `./gradlew` não executado por ser sessão docs-only (nenhuma classe/teste/schema alterado). **Pendências:** implementar `R-START-02` (schema v30, UI, regras, catálogo, bumps `daily-prescription-v13`/`weekly-plan-v20`) na T-40, agora liberada pelo aceite; screenshots do Hoje com drift pré-existente 71→73 (T-32, fora de escopo); decisão de produto sobre IMC/contexto de massa na T-41. **Próximo passo:** T-40 — implementar dor/tolerância (`R-START-02`), schema v30, UI e regras conforme o ADR 0091 aceito.

## Sessão 2026-12-20 — T-38 (plano de peso corporal): ponte pós-Começo 25→30→35→40→45 + limpeza de `R-PLAN-14` (P0-2)

**Objetivo:** executar somente a T-38 (P0-2) conforme o ADR 0090 aceito na T-36: ponte pós-Começo derivada de `graduatedOn` persistido, sem peso/altura/IMC/BSA, sem schema/migração (Room v29; v30 é da T-40), sem implementar `R-PLAN-14`/`R-START-02` (T-39/T-40) e sem mudar "IMC não é gate" (T-41).

**Concluído:** nova política pura `PostStartBridgePolicy` (`core/domain/.../prescription`): âncora na segunda-feira `nextOrSame(MONDAY)` de `graduatedOn`, base 25 min na semana civil da formatura no meio da semana e alvos 30/35/40/45 nas semanas 1..4 (+5/semana), aplicável só a `BEGINNER` recém-formado em `NO_HISTORY` (sem referência forte utilizável — novo `VolumeProgression.hasUsableReference`, mesma regra do `decide`) em semana não especial. `StartToRunState`/`StartToRunStore` ganham `graduatedOn: LocalDate?` (chave `graduatedOn`, ISO `yyyy-MM-dd`): `graduate(today)` grava só na formatura (semana 12 com ≥2/3 via coordenador e formatura antecipada por 25 min contínuos, com a data atual via `TimeProvider` no card), `start()` limpa a data, `stopStart()` (opt-out) mantém `graduated=false`/`graduatedOn=null` e `reset()` limpa como antes; export local (`localState.startToRun`) inclui `graduatedOn` nullable; legado `graduated=true` sem data nunca inventa ponte. Propagação `StartToRunStore` → `TodayViewModel` (semana vigente e preview de domingo) → `WeeklyPlanInput` (novo `graduatedOn`) e `ReplanContextBuilder` → `ReplanInput` (novo `graduatedOn`, `PlanReplanner` repassa ao gerador e o canonical/`inputsHash` inclui `graduatedOn` + semana da ponte derivada); sem mudar `PlanningFingerprint.VERSION`. No `WeeklyPlanGenerator` (`weekly-plan-v18` → **`weekly-plan-v19`**), a ponte substitui piso/limite do longão (exceção escopada ao piso normal 45; `longRunRamp` ganha `limitOverride` = alvo da ponte e `longRunTarget` passa a respeitar o piso da rampa em vez de ressuscitar o piso por experiência), combinando com a dose inicial da T-37 (teto 110 segue valendo em `NO_HISTORY`; ex.: 4×60 manual-only entrega 110 com longão 30/35/40/45 evoluindo dentro do teto) e com `applyLongRunHonesty` (copy extraída para `longRunCopy`/`bridgeLongRunCopy`: alvo atingido mantém “Longão” nomeando a ponte; agenda menor fica título honesto “Corrida mais longa” nomeando o alvo da ponte, sem prometer 45). Após a semana 4 volta a regra normal (+10 sobre o último longão normal real/planejado; longões da ponte contam como referência planejada no `LongRunReferenceResolver`, sem marcar a ponte como especial). `R-PLAN-14` **removida do `ExplanationCatalog` ativo** (sem emissor até T-39/T-40; mantida documentada como Fase B em `SPORTS_SCIENCE` §14 e no ADR 0087) e nenhum plano a emite (asserções nos testes da ponte). Testes novos (20 `@Test`): `PostStartBridgePolicyTest` (4: âncora/semanas, base no meio da semana, nulo/expirado, matriz `appliesTo`), `WeeklyPlanGeneratorTest` (7: sequência 30→35→40→45 dentro de 110; base 25 com copy honesta; legado sem data com piso normal 45; agenda menor limitando a 30 com alvo 35 na copy; histórico forte sem ponte; retorno ao +10 após a semana 4; peso/altura nulos vs preenchidos com plano idêntico), golden `G-START-BRIDGE-01` em `StartToRunGoldenTest` (formado manual-only 4×60: sequência 30/35/40/45, semana 1 `[25,27,28,30]` = 110, `R-PLAN-03`/`R-PLAN-15`, `weekly-plan-v19`), `ExplanationCatalogTest` (+1: `R-PLAN-14` ausente), `PlanReplannerTest` (+1: hash muda quando a semana da ponte avança), `StartToRunStoreTest` (+1: grava na formatura, opt-out não grava, `start()` limpa) e `StartToRunCoordinatorTest` (3, novo: formatura na semana 12 ≥2/3 grava a data do refresh, formatura antecipada grava, sair do Começo não é formatura), `TodayPreviewTest` (+1: preview carrega a ponte) e `DataManagementViewModelTest` (+1: export com `graduatedOn` após a formatura; o teste existente passou a exigir o campo `null` no export ativo). Goldens de plano revisados sem regeneração em massa (suíte do domínio verde, sem drift); `G-START-01/02` permanecem. No `verifyRoborazziDebug` (Hoje + Perfil), os 14 screenshots do Hoje falharam só na prontidão 71→73 (diff confirmado na imagem comparada; drift pré-existente da T-32) e os de Perfil passaram — nada regenerado, pendência pré-existente fora do escopo. Docs: `SPORTS_SCIENCE.md` 1.47 (§3/§8.5/§8.8/§13/§14: `R-PLAN-03 v3` com a ponte implementada e `R-PLAN-14` como Fase B sem emissor/nenhum plano a emite), ADR 0087 (nota de implementação T-38), ADR 0090 (status), `ARCHITECTURE.md` 1.29 (§6.7), `DATA_MODEL.md` 2.14 (estado local/export; sem schema), `TESTING.md` 1.63 (4.752 `@Test`, domain 1.839), `DECISIONS.md` 2.32, `docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md` (T-38 concluída); `ROADMAP.md` não tocado (a tarefa não altera o roadmap). Room v29, `daily-prescription-v12`, prontidão, carga, calor e dados intactos; nenhum dado real usado (`grep` com fronteira de palavra de `weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass` em `core/domain/src/main` vazio; `grep` de `R-PLAN-14` em `core/domain/src/main` + `app/src/main` vazio).

**Verificação:** testes novos falharam antes da implementação (compilação: `PostStartBridgePolicy`/`graduatedOn` inexistentes) e passaram depois; `./gradlew :core:domain:test --tests "*WeeklyPlan*" --tests "*VolumeProgression*" --tests "*InitialDose*" --tests "*LongRun*" --tests "*StartToRun*" --no-parallel` verde; `./gradlew :core:domain:test` completo verde (1.839, inclui goldens); `./gradlew :app:testDebugUnitTest --tests "*TodayPreview*" --tests "*Replan*" --tests "*StartToRun*" --no-parallel` verde; `./gradlew :app:verifyRoborazziDebug --tests "*TodayScreenshotTest*" --tests "*ProfileScreenshotTest*"` acusou só os 14 diffs pré-existentes do Hoje (prontidão 71→73, T-32 — não regenerados); `./gradlew check -x spotlessMiscCheck --no-parallel` verde (na 1ª rodada o detekt acusou complexidade 20 em `applyLongRunHonesty`; corrigido extraindo `longRunCopy` com contexto único, sem supressão); `./gradlew spotlessCheck -x spotlessMiscCheck` verde; `./gradlew koverVerify` verde; `python3 tools/check_docs.py` OK (`Room v29, weekly-plan-v19, 4752 @Test, links resolved, 23 evidence DOIs`); `git diff --check` sem erros; `grep` de peso/altura/IMC e de `R-PLAN-14` no código de produção vazios. **Pendências:** os 14 screenshots do Hoje seguem divergindo só na prontidão 71→73 (drift pré-existente da T-32, fora do escopo — não regenerar misturado); `R-START-02`/ADR 0091 e schema v30 na T-39/T-40; decisão de produto sobre IMC/contexto de massa na T-41. **Próximo passo:** T-39 — ADR 0091 e especificação de dor/tolerância (`R-START-02`).

## Sessão 2026-12-20 — T-37 (plano de peso corporal): dose inicial para `NO_HISTORY` sem peso (P0-1)

**Objetivo:** executar somente a T-37 (P0-1) conforme o ADR 0090 aceito na T-36: teto inicial por experiência para semanas sem referência forte utilizável, sem peso/altura/IMC/BSA, sem schema/migração e sem tocar ponte pós-Começo/`R-PLAN-14` (T-38), dor/tolerância (T-39/T-40) ou "IMC não é gate" (T-41).

**Concluído:** nova política pura `InitialDosePolicy` (`core/domain/.../prescription`): tetos `LIMITED` BEGINNER 110 / INTERMEDIATE 160 / ADVANCED 200 min/semana, alvo `min(teto, disponibilidade)` somente quando `VolumeProgression.decide` devolve `NO_HISTORY` e a semana-alvo não é especial (deload/taper/prova/recuperação/pós-recuperação/`PEAK` mantêm precedência via `VolumeGates.targetWeekBlock`; taper sem histórico intacto). O gerador extrai `volumeGates` uma vez, aplica o alvo inicial antes do `fitToVolume` (sem quebrar piso/rampa do longão, `applyLongRunHonesty`, qualidade do iniciante nem taper/prova) e passa `initialDose=true` ao fit, que protege a sessão fácil estruturada (acelerações) em 25 min (`MICRO_DOSE_MIN`, limitada à duração/agenda) mantendo fácil 20, sessão forte 25 e longão 45/60; sem teto de dias — pisos acima do teto viram "semana mínima" declarada na rationale nomeando teto, soma dos pisos e breakdown, sem descartar dia. Nova regra `R-PLAN-15` no `ExplanationCatalog` (com `EV-INJURY-2015` catalogada) emitida com `EV-ACSM-2018`/`EV-INJURY-2015`/`EV-RELPH-2023` e confiança `LOW` (ramo `NO_HISTORY` existente); `WeeklyPlanGenerator.ENGINE_VERSION` `weekly-plan-v17` → `weekly-plan-v18`. Testes novos (11 `@Test`): `InitialDosePolicyTest` (4: tetos, alvo `min`, matriz `appliesTo`, pisos com estrutura em 25) e `WeeklyPlanGeneratorTest` (7: BEGINNER 4×60 → `[25,20,20,45]` = 110 não 160 com strides/estrutura e `R-PLAN-15`; BEGINNER 6×60 → `[25,20×4,45]` = 150 em semana mínima declarada não 250; INTERMEDIATE/ADVANCED 4×60/6×60 ≤ 160/200; disponibilidade como teto rígido sessão a sessão; `heightCm`/`weightKg` nulos vs preenchidos com plano idêntico; taper sem histórico sem `R-PLAN-15`; histórico demonstrado sem teto por cima com `R-PLAN-01`). Dois testes pré-existentes ajustados ao novo contrato sem reduzir assert: `keeps the long run within thirty percent` e `four sixty minute days...` (ADR 0045) passaram a usar semana com histórico demonstrado — sem histórico, o piso vence o share de 25–30% na semana inicial (§8.5). O teste 3 dias 40/40/90 = 110 segue verde. Goldens de plano (JSON `fixtures/golden`) revisados: nenhum regenerado — a suíte do domínio passou sem drift (cenários golden têm histórico ou ficam abaixo do teto). No `verifyRoborazziDebug`, os 14 screenshots do Hoje mudaram só na prontidão (71→73, sessão idêntica): drift pré-existente da T-32 (sono >9 h = 100; `today-dark.png` não é tocado desde antes da T-32 e a fixture `plan()` é manual, não gerada) — não regenerado nesta sessão por estar fora do escopo da T-37; fica como pendência pré-existente. Docs: `SPORTS_SCIENCE.md` 1.46 (§8.3/§8.5/§8.8/§14 `R-PLAN-15`, nota de v18), `ARCHITECTURE.md` 1.28 e `DATA_MODEL.md` 2.13 (motor atual `weekly-plan-v18`), `TESTING.md` 1.62 (4.732 `@Test`, domain 1.825), `DECISIONS.md` 2.31, ADR 0090 (nota de implementação) e plano de ação (T-37 concluída); `ROADMAP.md` não tocado (a tarefa não altera o roadmap). Room v29, `daily-prescription-v12`, schema, prontidão, carga, calor e dados intactos; nenhum dado real usado (`grep` de `weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass` em `core/domain/src/main` vazio).

**Verificação:** testes novos falharam antes da implementação (`InitialDosePolicy` inexistente) e passaram depois; `./gradlew :core:domain:test --tests "*WeeklyPlanGeneratorTest*" --tests "*VolumeProgression*" --tests "*InitialDose*" --no-parallel` verde; `./gradlew :core:domain:test` completo verde (1.825); `./gradlew check -x spotlessMiscCheck --no-parallel` verde na rerun final (na 1ª rodada só o flake conhecido `CycleOverviewSheetTest`, que passou isolado e na rerun, sem alteração de teste alheio); `./gradlew spotlessCheck -x spotlessMiscCheck` verde; `./gradlew koverVerify` verde; `python3 tools/check_docs.py` OK (`Room v29, weekly-plan-v18, 4732 @Test, links resolved, 23 evidence DOIs`); `git diff --check` sem erros; `grep` de peso/altura/IMC no domínio vazio. **Pendências:** ponte pós-Começo 25→30→35→40→45 + limpeza de `R-PLAN-14` (`weekly-plan-v19`) na T-38; `R-START-02`/ADR 0091 e schema v30 na T-39/T-40; decisão de produto sobre IMC/contexto de massa na T-41. **Próximo passo:** T-38 — ponte pós-Começo 25→30→35→40→45 e limpeza de `R-PLAN-14`.

## Sessão 2026-12-20 — T-36 (plano de peso corporal): ADR 0090, errata da auditoria e docs fiéis ao estado atual (P0-4)

**Objetivo:** executar somente a T-36 (P0-4/R-09): criar e decidir o ADR 0090 (dose inicial e ponte pós-Começo sem peso), aplicar errata datada na auditoria original (N-01/N-03..N-08 e K-02) e alinhar `SPORTS_SCIENCE`, `DATA_MODEL`, `ARCHITECTURE` e ADR 0087 ao estado atual do código, sem prometer código inexistente e sem alterar `.kt`, testes, schema, fixtures, motor ou ciência.

**Decisão (usuário 0, 20/12/2026, aceite explícito via ferramenta de decisão):** **ADR 0090 aceito** com as quatro decisões: (1) P0 sem peso/altura/IMC/BSA e ADR 0087 vigente, inclusive M-11 ("IMC não é gate"), até T-41; (2) dose inicial para `NO_HISTORY` como convenção de produto `LIMITED` calibrável no piloto — tetos de **110 min/semana (`BEGINNER`), 160 (`INTERMEDIATE`) e 200 (`ADVANCED`)**, disponibilidade como teto rígido, **sem teto separado de dias** (dias da agenda continuam como sessões; quando os pisos — longão 45/60, fácil 20, strides/estrutura 25, qualidade 25 — excederem o teto, a semana fica como "semana mínima" declarada acima do teto; ex.: `BEGINNER` 4×60 → 110 e 6×60 → 150, não 250; teste 3×40/40/90 = 110 preservado), strides/estrutura protegidos em 25 min, nova regra `R-PLAN-15` citando apenas evidências existentes (`EV-ACSM-2018`, `EV-INJURY-2015`, `EV-RELPH-2023`), confiança `LOW`, bump `weekly-plan-v17`→v18 na T-37; (3) ponte pós-Começo `25→30→35→40→45` (+5 min/semana ×4) persistindo **`graduatedOn`** no `StartToRunStore` (DataStore, sem schema Room) na formatura por 12 semanas (≥2/3) ou 25 min contínuos, âncora na segunda-feira `nextOrSame`, longão 30/35/40/45 nas semanas 1..4 como piso efetivo da ponte respeitando agenda/pisos/copy honesta e o teto inicial; legado `graduated=true` sem data não inventa ponte; com histórico forte importado vale a referência normal sem ponte indevida; bump `weekly-plan-v18`→v19 na T-38; (4) **`R-PLAN-14` removida do `ExplanationCatalog` ativo na T-38** enquanto não houver emissor e mantida documentada como Fase B não implementada/sem emissor, até haver RPE/talk test/ausência de dor reconciliados (T-39/T-40) e tarefa/ADR própria; não implementar junto com T-38.

**Concluído (somente docs/ADR; nenhum `.kt`):** novo `docs/adr/0090-initial-dose-and-post-start-bridge-without-weight.md` criado como PROPOSTO, apresentado ao usuário 0 e marcado **Aceito em 20/12/2026** com critérios de aceite, testes/goldens esperados e bumps/docs de T-37/T-38. `docs/AUDITORIA_PESO_CORPORAL_2026-12-20.md` ganhou a seção datada **"Errata da reauditoria em 20/12/2026 (T-36/P0-4)"** preservando o texto original e corrigindo `N-01` (E-18 = 745 casos + 4.290 controles = **5.035**, não 7.650), `N-03` (`height` não corporal em imagem/layout; `heightCm`/`weightKg` = zero no domínio), `N-04` (D-01 PARCIAL: §9.4 já continha a decisão do ADR 0087; drift real = cross-training/progressão por IMC não implementados), `N-05` (checkbox do Começo alternável no ramo não-`RUNS_20`), `N-06` (condição manual-only na manchete; semana 12 = 105 min totais/3×35 e 75 min correndo/3×25), `N-07` (E-15: autores dizem que 74% "provavelmente superestima"), `N-08` (IMC em dose/roteamento é gate de fato e conflita com ADR 0087 M-11; exige decisão de produto/ADR em T-41) e `K-02` (160/250 min são o plano semanal antes do gate diário, que pode reduzir/rebaixar no dia). `SPORTS_SCIENCE.md` 1.45: §4.1 nota altura/peso opcionais/descritivos e fora da prescrição/calibração; §9.4 mantém "IMC não é gate" e marca cross-training de baixo impacto e progressão conservadora por IMC como não implementados/planejados (T-41/T-42), sem promessa ativa; §8.3/§8.5 anotam a dose inicial (T-37) e a ponte (T-38) como ainda não implementadas; §13/§14 registram `R-START-02` ainda não implementada (T-39/T-40) e `R-PLAN-14` como Fase B sem emissor ativo (remoção do catálogo na T-38), e `R-PLAN-03 v3` aponta a ponte como faseamento deliberado, não bug. `DATA_MODEL.md` 2.12: `heightCm`/`weightKg` opcionais/descritivos, `BodyMeasurement`/`WeightRecord` planejados (tabela não existe) e sem histórico de peso. `ARCHITECTURE.md` 1.27 (§6.7): `StartToRunStore` atual + `graduatedOn`/ponte na T-38, e ponte/limpeza de `R-PLAN-14` como faseamento deliberado do ADR 0087 (não bug), `R-START-02` em T-39/T-40. `ADR 0087` ganhou nota datada de 20/12/2026 apontando o ADR 0090 e mantendo M-11 vigente até T-41. `DECISIONS.md` 2.30: revisão, linha do ADR 0090 com **aceite explícito do usuário 0 em 20/12/2026**, decisão menor e status; `ROADMAP.md` não foi tocado; `docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md` marca T-36 concluída (T-37..T-46 seguem pendentes). Room v29, motores `weekly-plan-v17`/`daily-prescription-v12`, prontidão, carga, calor, schema, fixtures e goldens intactos; nenhum dado real usado (`grep` de peso/altura/IMC/BSA em `core/domain/src/main` continua vazio).

**Verificação:** `python3 tools/check_docs.py` OK (`docs consistency: OK (Room v29, weekly-plan-v17, 4721 @Test, links resolved, 23 evidence DOIs)`); `git diff --check` sem erros; revisão manual dos trechos citados e da errata; `git diff --stat` apenas docs/ADR (`ARCHITECTURE.md`, `DATA_MODEL.md`, `DECISIONS.md`, `SPORTS_SCIENCE.md`, `docs/adr/0087...`; `AUDITORIA...` e `docs/adr/0090...` são arquivos não rastreados no baseline, como `PLANO_ACAO`/`PROMPT`/`REAUDITORIA`), nenhum `.kt`, teste, schema ou fixture alterado. `./gradlew` não foi executado por ser sessão docs-only (nenhuma classe/teste/tooling de build alterado). **Pendências:** implementação da dose inicial (`R-PLAN-15`, `weekly-plan-v18`) na T-37; ponte + limpeza de `R-PLAN-14` (`weekly-plan-v19`) na T-38; `R-START-02`/ADR 0091 e schema v30 na T-39/T-40; decisão de produto sobre IMC/contexto de massa na T-41. **Próximo passo:** T-37 — dose inicial para `NO_HISTORY` sem peso (§2.2 do ADR 0090).

## Sessão 2026-12-19 — T-29 (reauditoria ciência e dados): contrato de `stages` do Health Connect e limitação documentada (F-06)

**Objetivo:** executar a T-29 (F-06): confirmar no Health Connect 1.1.0 se `SleepSessionRecord.stages` existe e se o provedor em uso escreve sessões com `AWAKE` dentro de `start..end`; se confirmável, subtrair o estágio acordado com teste e propagação pelo agregador/validador; se não, registrar a limitação e travar o comportamento atual sem inventar subtração.

**Causa:** `HealthConnectDailySource` mapeava `SleepSessionRecord` só por `start/end`, descartando `stages`; a reauditoria levantou a hipótese (não verificável no backup, que só guarda `daily_metrics` agregado) de o provedor (Zepp) gravar uma sessão ampla de tempo na cama com estágios `AWAKE`/`AWAKE_IN_BED`/`OUT_OF_BED`, o que faria o app contar tempo acordado como sono.

**Decisão (contrato e evidência):** dependência `androidx.health.connect:connect-client:1.1.0` (`gradle/libs.versions.toml`, `core/data/build.gradle.kts`). O AAR local `connect-client-1.1.0.aar` confirma `SleepSessionRecord.stages: List<Stage>` e 8 constantes (`UNKNOWN=0`, `AWAKE=1`, `SLEEPING=2`, `OUT_OF_BED=3`, `LIGHT=4`, `DEEP=5`, `REM=6`, `AWAKE_IN_BED=7`), com estágios ordenados, sem sobreposição e dentro de `start..end`. A documentação oficial de referência confirma "Added in 1.1.0" e o guia diz que escrever estágios é opcional; o Context7 (`/websites/developer_android_health-and-fitness`) não indexou a versão exata 1.1.0 e serviu a doc atual (contrato da API confirmado no artefato local, não no Context7). A semântica do provedor em uso não é observável no backup (só agregado diário), então não há evidência de `AWAKE` dentro da sessão: decisão = manter o comportamento atual (intervalo completo `start..end`, sem subtração de estágios), documentar a limitação e não alterar a faixa 180–840 nem o `SleepNightValidator`.

**Concluído:** `HealthConnectDailySource` passou a mapear `SleepSessionRecord` pela função interna testável `toHealthSleepSession()` (mesmo comportamento: `HealthSleepSession(startTime, endTime)`, `stages` ignorados com a decisão comentada). Teste novo (1 `@Test`) `HealthConnectSleepStagesTest > keeps the full session when stages include awake` constrói um `SleepSessionRecord` fake 1.1.0 com 4 estágios (`LIGHT`/`DEEP`/`AWAKE` 60 min/`REM`) cobrindo 8 h e trava o resultado de 480 min (não 420) no `HealthMetricsAggregator`, confirmando que não há subtração; falhou antes da implementação por ausência do mapeador e passou depois. Docs: `SPORTS_SCIENCE.md` 1.44 (`R-DATA-02`, §9.3, §15), ADR 0049 §13, `DATA_MODEL.md` §6 (mapeamento agora explicita `stages` ignorados), `DECISIONS.md` 2.29, `TESTING.md` 1.61 (4.721 `@Test`, app 2.407/domain 1.814/data 349), backlog T-29 concluído; `ROADMAP.md` não foi tocado. Schema v29, Room, motores `weekly-plan-v17`/`daily-prescription-v12`, prontidão, carga, calor e dados de saúde intactos; nenhum dado real usado (fake sintético).

**Verificação:** `./gradlew :core:data:testDebugUnitTest --tests "*HealthConnectSleepStagesTest*" --no-parallel` falhou antes da implementação (referência ausente `toHealthSleepSession`) e passou depois; `./gradlew :core:data:testDebugUnitTest :core:domain:test --tests "*Health*" --no-parallel` verde; `python3 tools/check_docs.py` OK (Room v29, weekly-plan-v17, 4.721 `@Test`, links resolved, 23 evidence DOIs); `./gradlew spotlessCheck -x spotlessMiscCheck --no-parallel` e `./gradlew spotlessMiscCheck` completos verdes; `git diff --check` sem erros; `./gradlew check -x spotlessMiscCheck --no-parallel` verde na rerun final (1m40s; `:app:testDebugUnitTest` 2.409 testes, 2 skipped; Kover/detekt/lint verdes). Na primeira rodada do `check`, o flake conhecido `CycleOverviewSheetTest > conditional deload explains the condition and the footer is explicit` apareceu sob carga (1 falha em 2.409), passou isolado (`--tests "com.meucoach.app.ui.today.CycleOverviewSheetTest"`) e na rerun final, sem alteração de teste alheio. Fila da reauditoria de ciência e dados (`T-23..T-35`) concluída.

## Sessão 2026-12-19 — T-35 (reauditoria ciência e dados): perfil em sincronia com dados observados e proveniência de edição manual (F-11/N-01)

**Objetivo:** executar a T-35 (F-11/N-01): impedir que o perfil fique dessincronizado em silêncio dos dados observados — oferta explícita quando uma atividade importada tem pico de FC acima de `maxHeartRateObserved` ou quando a FC de repouso diverge da média recente; confirmação explícita e proveniência própria quando o usuário edita LTHR/ritmo manualmente — sem nunca gravar o perfil automaticamente a partir de importação ou Health Connect, sem schema/migração e sem alterar motores de plano/prescrição, prontidão, carga, calor ou dados de saúde.

**Causa:** no caso auditado sintético, o perfil tinha `maxHeartRateObserved = 185` com atividade importada de pico 186 já gravada; a FC de repouso do perfil (55) divergia das médias recentes do Health Connect (7 dias em ~50 bpm); e o par LTHR×pace oscilou (164/376 → 185/376 → 164/376) porque a edição manual de LTHR no perfil não pedia confirmação, não registrava origem/data e ainda descartava os campos de proveniência de calibração (`vdotSource`/`vdotCalibratedAt`/referência) ao salvar qualquer edição. Efeito numérico pequeno hoje; o risco era o perfil virar fonte silenciosa de erro.

**Concluído:** novo domínio puro `ProfileSyncCalculator` (ofertas de atualização de FC máxima e FC de repouso: janela de 7 dias até hoje, mínimo de 3 dias válidos, divergência material ≥ 3 bpm e proposta arredondada; sem oferta quando o perfil não tem valor/no pico não supera) e `CalibrationManualCheck` (divergência manual vs candidato Tier B por ≥ 5 bpm na LTHR ou ≥ 10 s/km no ritmo, ambos limiares declarados como convenção de produto `LIMITED`). `ProfileViewModel` passa a expor as ofertas (`maxHeartRateOffer`/`restingHeartRateOffer`) derivadas dos flows existentes de perfil/atividades/métricas, com ações explícitas de confirmar ou dispensar (dispensa só de sessão; nova divergência reoferta); `ProfileScreen` mostra as ofertas na seção Rotina com copy pt-BR e ações (`Atualizar para N bpm`/`Manter N bpm`), usando os componentes e tokens existentes. Importação (`StagedImportProcessor`) e Health Connect (`HealthSyncService`) continuam sem escrever no perfil (travado por testes). No formulário de edição de perfil, novo campo opcional "Ritmo no limite" (2:30–15:00/km, entrada `mm:ss`); edição manual de LTHR/ritmo divergente da estimativa Tier B carregada só para leitura (`ProfileCalibrationCandidateLoader`) para e abre diálogo explícito de confirmação ("Salvar manual"/"Voltar e revisar"); cancelar não grava; confirmar grava `vdotSource = VdotSource.MANUAL` + `vdotCalibratedAt` = data local, limpa a referência Tier A e, quando o ritmo está presente, deriva o VDOT pelo mesmo inverso a 88% (`CalibrationCalculator.vdotForThresholdPace`); edição não relacionada agora preserva a proveniência existente (corrige a perda silenciosa). `VdotSource.MANUAL` foi tratado nos consumidores: previsão de prova sem número (confiança baixa), cold-start não aceita, graduação não conta como Tier A/B e a linha de progresso do Coach nomeia "edição manual". Testes novos (24 `@Test`): `ProfileSyncCalculatorTest` (3: oferta por pico importado, divergência de FC de repouso em 7 dias, divergência manual de LTHR/ritmo), `CalibrationCalculatorTest` (+1: VDOT a partir do ritmo a 88%), `RaceTimePredictionTest` (+1: `MANUAL` sem previsão), `ColdStartAllowanceTest` (+1: `MANUAL` não libera cold-start), `CoachProgressLabelsTest` (+1: origem manual), `ProfileViewModelTest` (+4: pico importado oferta sem alterar e só salva com confirmação; dispensar mantém; RHR divergente oferta e só salva com confirmação; dispensar mantém), `ProfileScreenTest` (+2: ofertas e ações explícitas), `OnboardingValidatorTest` (+4: proveniência preservada em edição não relacionada, proveniência manual por LTHR/ritmo, parsing/validação do ritmo), `OnboardingViewModelTest` (+3: LTHR divergente pede confirmação, cancelar não grava, ritmo divergente pede confirmação e grava `MANUAL`/data), `OnboardingScreenTest` (+2: campo de ritmo e diálogo de confirmação), `StagedImportProcessorTest` (+1: importar pico 186 em perfil 185 não altera o perfil) e `HealthSyncServiceTest` (+1: sincronizar RHR menor não altera o perfil). Docs: `SPORTS_SCIENCE.md` 1.43 (§4.1/§4.5/§14 `R-PROFILE-01`/`R-CAL-05`), novo ADR 0089 e emenda ADR 0036 §11, `DECISIONS.md` 2.28, `TESTING.md` 1.60 (4.720 `@Test`, app 2.407/domain 1.814/data 348), backlog T-35 concluído; `ROADMAP.md` não foi tocado. Golden `onboarding-routine-dark` regravado após revisão (único drift: campo e texto novos no passo Rotina); goldens de perfil sem drift (ofertas ausentes no fixture). Schema v29, Room, motores `weekly-plan-v17`/`daily-prescription-v12`, prontidão, carga, calor e dados de saúde intactos; nenhum dado real usado (cenários sintéticos).

**Verificação:** testes novos falharam antes da implementação (domínio não compilava por ausência de `ProfileSyncCalculator`/`CalibrationManualCheck`/`VdotSource.MANUAL`/`vdotForThresholdPace`); `./gradlew :core:domain:test :app:testDebugUnitTest --tests "*Profile*" --no-parallel` verde (`ProfileViewModelTest`, `ProfileScreenTest`, `ProfileSyncCalculatorTest`, `ProfileScreenshotTest` etc.); os testes afetados de `Onboarding*`, `StagedImportProcessorTest`, `HealthSyncServiceTest`, calibração e previsão/cold-start foram verdes em comandos próprios e no `check` final, onde `:app:testDebugUnitTest` 2.409 testes/2 skipped, `:core:domain:test` 1.814 e `:core:data:testDebugUnitTest` 348, com Kover/detekt/lint verdes; `./gradlew :app:verifyRoborazziDebug --tests "*OnboardingScreenshotTest" --tests "*ProfileScreenshotTest" --no-parallel` verde; `python3 tools/check_docs.py` OK (Room v29, weekly-plan-v17, 4.720 `@Test`, links resolved, 23 evidence DOIs); `./gradlew spotlessCheck -x spotlessMiscCheck` verde; `./gradlew check -x spotlessMiscCheck --no-parallel` verde na rerun final (1m39s). Nas rodadas anteriores do `check` sob carga apareceram os flakes conhecidos `CycleOverviewSheetTest`, `CycleOverviewTodayTest` e `MetricsImportViewModelTest` com `TestMainDispatcher`; todos passaram isolados (`--tests "com.meucoach.app.ui.today.CycleOverviewSheetTest"` etc.) e na rerun final, sem alteração de teste alheio. O `./gradlew spotlessMiscCheck` completo também ficou verde (arquivo privado pré-existente não editado; mtime preservado). Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-34 (reauditoria ciência e dados): `REDUCE` no piso do fácil vira `KEEP` com copy honesta (F-09)

**Objetivo:** executar a T-34 (F-09): em sessão `EASY` planejada de 20 min com prontidão âmbar, impedir que o motor persista `REDUCE` sem redução efetiva, mantendo o piso de 20 min e nomeando o piso/motivo na copy em pt-BR.

**Causa:** no ramo `EASY` do `DailyPrescriptionEngine`, `reducedDuration(20, 0,8)` = `minOf(20, maxOf(20, round(16)))` = 20; como `safetyReduce` era verdadeiro, o dia entrava no ramo de redução e saía com `adjustment = REDUCE`, título "Rodagem leve" e rationale "Planejado: ... Hoje: fácil, 20 min. Motivo: prontidão moderada." — sugerindo uma redução que não ocorreu (achado F-09, dano só de copy honesta).

**Concluído:** quando `safetyReduce` não consegue encurtar a sessão porque o piso de 20 min (ou o mínimo planejado) segura a duração, o ramo `EASY` retorna `KEEP` com o título do plano e `prescribedDurationMin` inalterado (20), com a rationale "Plano mantido: ... Motivo: prontidão moderada; já está no piso de 20 min, então a duração não diminui." e cita `R-PRESC-01` + regras de prontidão (`R-READY-03`/`R-READY-04`) + `EV-SAW-2016`; `REDUCE` fica reservado para quando a duração efetivamente diminui (ex.: 50→40 por sono curto, 25→20 no âmbar). KDoc de `PrescriptionAdjustment.REDUCE` atualizado ("when the floor blocks the cut, the day stays KEEP"); piso e fator de redução intactos e a redução de volume não virou intensidade. Teste novo (1 `@Test`) em `DailyPrescriptionEngineTest`: `amber easy at floor does not claim reduction` (20 min planejados, âmbar 55 + `NO_QUALITY` → duração 20, `KEEP`, rationale com "piso de 20 min" e "prontidão moderada", `R-PRESC-01`/`R-READY-03`, sem `R-PRESC-02`); falhou antes na asserção do ajuste (`REDUCE`) e passou depois. Docs: `SPORTS_SCIENCE.md` 1.42 (§7.2, §8.7, §8.11, §14 `R-READY-03`/`R-PRESC-02`), `TESTING.md` 1.59 (4.696 `@Test`, app 2.390/domain 1.808/data 347), backlog T-34 concluído; `ROADMAP.md` não foi tocado. Motores `daily-prescription-v12` (sem bump de versão, como na T-30) e `weekly-plan-v17`, schema v29, Room e goldens intactos; prontidão, carga, calor e dados de saúde intocados; nenhum dado real usado (cenário sintético).

**Verificação:** `./gradlew :core:domain:test --tests "*DailyPrescription*" --no-parallel` verde (58 testes, incluindo o novo; o novo falhou antes com `REDUCE`); `python3 tools/check_docs.py` OK (Room v29, weekly-plan-v17, 4.696 `@Test`, links resolved, 23 evidence DOIs); `./gradlew spotlessCheck -x spotlessMiscCheck` verde; `./gradlew check -x spotlessMiscCheck --no-parallel` verde na rerun (1m34s; `:app:testDebugUnitTest` 2.392 testes, 2 skipped; Kover/detekt/lint verdes). Na primeira rodada do `check`, o flake conhecido `CycleOverviewSheetTest > conditional deload explains the condition and the footer is explicit` apareceu sob carga (1 falha em 2.392), passou isolado (`--tests "com.meucoach.app.ui.today.CycleOverviewSheetTest"`) e na rerun, sem alteração de teste alheio. O `spotlessMiscCheck` completo só acusa o pré-existente `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` com espaços finais (arquivo privado gitignored, não editado). Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-33 (reauditoria ciência e dados): carga/zonas alinhadas ao doc (F-10, resto)

**Objetivo:** executar a T-33 (F-10, parte carga/zonas): alinhar doc e código nos três limites — rTSS sem NGP com confiança rebaixada, TRIMP `OTHER`/`UNSPECIFIED` documentado ou removido, pace zones registradas como multiplicadores (aproximação de Daniels) — sem implementar NGP, trocar multiplicadores, alterar schema/motores/goldens nem tocar prontidão/calor/dados de saúde.

**Causa:** `TrainingLoadEngine` usava o pace médio bruto no rTSS e não marcava confiança, embora o §6.2 prometesse confiança média no MVP sem ajuste por grade; `TrainingLoadCalculator` dava 0,75/1,80 a `OTHER`/`UNSPECIFIED` sem documentar que era a média dos coeficientes masculino/feminino; `PaceZoneCalculator` usava multiplicadores fixos sobre o pace de limiar (E 1,25–1,40× etc.) enquanto o §5.2 só dizia “Daniels”, podendo sugerir inversão exata de `%VO2max`. Nenhum desses pontos mordeu o caso auditado (perfil masculino, todas as atividades com FC); era dívida de honestidade documental.

**Decisão (usuário 0, 19/12/2026, pergunta via ferramenta de decisão):** TRIMP `OTHER`/`UNSPECIFIED` **mantido e documentado** (menor risco de regressão silenciosa: preserva a carga por FC desses perfis) em vez de removido.

**Concluído:** (1) **rTSS/confiança** — `DailyLoad` ganhou `confidence: DataConfidence? = null` (KDoc §6.2) e `TrainingLoadEngine.estimate` marca `DailyLoad.confidence = MEDIUM` em todo dia `RTSS` (MVP sem NGP: pace médio bruto); parâmetro de `rTss` renomeado para `paceSecPerKm` e KDoc explicando que NGP é feature futura própria, nunca calculada aqui — justificativa: cumprir a promessa de confiança média sem inventar NGP nem alterar a fórmula/gates; nenhum comportamento de ACWR/cobertura/dataState mudou. (2) **TRIMP neutro** — §6.1 documenta que `0,75`/`1,80` é ponto médio neutro dos coeficientes masculino/feminino (`0,64`/`1,92` e `0,86`/`1,67`; `1,795` arredondado a `1,80`), convenção de produto declarada sem evidência específica, escolhida para manter carga por FC; KDoc de `trimp` alinhado — justificativa: decisão do usuário e ausência de coeficiente Banister publicado para essas categorias, mantendo o menor risco de regressão. (3) **Pace zones** — §5.2 registra que as faixas são multiplicadores fixos sobre o pace de limiar (E 1,25–1,40×; M 1,10–1,15×; T 1,00–1,03×; I 0,92–0,95×; R 0,85–0,90×), aproximação inspirada em Daniels, não inversão exata de `%VO2max`; `R-ZONE-01 v2` esclarecido no §14; KDoc de `PaceZoneCalculator` alinhado — justificativa: não trocar multiplicadores/tabela sem evidência nova. Testes novos (3 `@Test`): `TrainingLoadEngineTest > marks rtss from raw pace with medium confidence` (falhou antes com `confidence` nulo; verde com `MEDIUM`; a primeira compilação falhou por ausência do campo), `TrainingLoadCalculatorTest > uses the documented neutral midpoint coefficients for other and unspecified sex` (trava `OTHER` e `UNSPECIFIED` na fórmula documentada) e `PaceZoneCalculatorTest > approximates daniels zones with fixed multipliers for a known synthetic vdot` (5K 30:00 → VDOT 30,822 → limiar 376 s/km → E 470–526, M 414–432, T 376–387, I 346–357, R 320–338). Docs: `SPORTS_SCIENCE.md` 1.41 (§5.2/§6.1/§6.2/§14), `TESTING.md` 1.58 (4.695 `@Test`, app 2.390/domain 1.807/data 347), backlog T-33 concluído; `ROADMAP.md` não foi tocado. Schema v29, motores `weekly-plan-v17`/`daily-prescription-v12`, goldens, prontidão, calor e dados de saúde intactos; nenhum dado real usado (cenários sintéticos).

**Verificação:** `./gradlew :core:domain:test --tests "*TrainingLoad*" --tests "*PaceZone*" --no-parallel` verde (47 testes); `python3 tools/check_docs.py` OK (Room v29, weekly-plan-v17, 4695 @Test, links resolved, 23 evidence DOIs); `./gradlew spotlessCheck -x spotlessMiscCheck` verde; `./gradlew check -x spotlessMiscCheck --no-parallel` verde na rerun (1m39s; Kover/detekt/lint/testes do domínio, data e app verdes). Na primeira rodada do `check`, o flake conhecido `CycleOverviewSheetTest > conditional deload explains the condition and the footer is explicit` apareceu sob carga (2.392 testes, 1 falha, 2 skipped); passou isolado (`--tests "com.meucoach.app.ui.today.CycleOverviewSheetTest"`), sem alteração de teste alheio. O `spotlessMiscCheck` completo só acusa o pré-existente `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` com espaços finais (arquivo privado gitignored, não editado). Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-32 (reauditoria ciência e dados): prontidão alinhada ao §7.1/§7.3 (F-10)

**Objetivo:** executar a T-32 (F-10, parte prontidão): alinhar doc e código nos três desvios de `ReadinessCalculator` — sono >9 h, curva de RHR e confiança × cobertura ≥80% — com testes de tabela, sem recalibrar pesos 35/25/25/15 nem cortes 70/40.

**Causa:** o código dava 90 ao sono acima de 540 min enquanto o §7.1 promete 7–9 h = 100 (caso sintético de 560 min); a curva de RHR `50−10Δ` satura em Δ=+5 mas o §7.1 só dizia “−5 bpm = melhor; +7 bpm = pior”, sem documentar a fórmula/saturação nem separar o override `R-READY-05` de +7 bpm por 2 dias; `confidenceFor` só contava componentes, sem calcular a cobertura ≥80% prometida no §7.3.

**Concluído:** sono ≥7 h passa a valer 100 em `ReadinessCalculator.sleepScore` (patamar 420..840 min sem queda para 90; 560/600/840 min = 100) — justificativa: o §7.1 promete 7–9 h = 100 e o 90 acima de 9 h era regra não documentada. A curva de RHR foi mantida (`50 − 10×Δ`, clamp 0–100; Δ=−5 → 100, 0 → 50, +5 → 0) — justificativa: não recalibrar score sem evidência nova; o §7.1 agora explicita a fórmula e a saturação em +5 bpm, separando o override de segurança de +7 bpm por 2 dias (`R-READY-05`, âmbar). `confidenceFor` passou a calcular a cobertura como soma dos pesos das entradas presentes (35/25/25/15) e exige ≥80% para Alta (≥40% ou 2 entradas para Média) — justificativa: explicitar o contrato do §7.3; com os pesos atuais, Alta continua exigindo as quatro entradas (100% de cobertura), agora sem depender só da contagem. O §7.3 define cobertura como soma dos pesos presentes. Testes de tabela em `ReadinessCalculatorTest` (+2 `@Test`, tabela de sono ampliada): `sleep score table covers all duration bands including above nine hours` (falhou antes em 560/600/840 = 90; verde com 100), `resting heart rate score table follows the documented linear curve` (Δ de −7 a +7 bpm) e `confidence table requires eighty percent coverage for high confidence` (matriz 100%/85%/75%/65%/60%/50%/35%/25%). Docs: `SPORTS_SCIENCE.md` 1.40 (§7.1/§7.3), ADR 0049 §12, `TESTING.md` 1.57 (4.692 `@Test`, app 2.390/domain 1.804/data 347), backlog T-32 concluído. Pesos 35/25/25/15, cortes 70/40, schema v29, motores `weekly-plan-v17`/`daily-prescription-v12` e goldens intactos; nenhum dado de saúde real usado (560 min sintético).

**Verificação:** `./gradlew :core:domain:test --tests "*Readiness*"` verde (53 testes); `python3 tools/check_docs.py` OK (Room v29, weekly-plan-v17, 4692 @Test, links resolved, 23 evidence DOIs); `./gradlew spotlessCheck -x spotlessMiscCheck` verde; `./gradlew check -x spotlessMiscCheck --no-parallel` verde (2m18s; Kover/detekt/lint/testes do domínio, data e app verdes). O `spotlessMiscCheck` completo só acusa o pré-existente `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` com espaços finais (arquivo privado gitignored, não editado). Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-31 (reauditoria ciência e dados): catálogo de evidências §13 e drift documental (F-08)

**Objetivo:** executar a T-31 (F-08): corrigir o catálogo de evidências do §13 contra o registro Crossref/PubMed (DOIs, títulos, anos e desenhos), registrar errata datada para o drift do par LTHR/pace/VDOT em `PROGRESS.md` e criar checagem offline de metadados no gate de docs, sem rede no CI.

**Causa:** a revalidação Crossref/PMC da reauditoria mostrou que os DOIs de Impellizzeri (`10.1007/s40279-020-01288-7` resolvia para Timpka), Gabbett (`10.1136/bjsports-2015-095445` resolvia para Blanch & Gabbett) e Walsh (`10.1136/bjsports-2020-103708` era 404) apontavam para outros artigos/inexistentes; `EV-IMPELLIZZERI-2020` também tinha volume/páginas/ano errados (50:1567–1580, 2020 em vez de 51(3):581–592, 2021 online 2020); Relph estava descrito como revisão sistemática (é coorte observacional, mantendo 64,5% de desistência e 19% de lesão no texto completo), Ooms como RCT (é "a controlled study" no Crossref) e Bok/Ooms/Relph tinham títulos abreviados. No mesmo passo, o DOI de `EV-ACSM-2007` retornava 404 no Crossref (o correto é `10.1249/mss.0b013e31802ca597`, PubMed PMID 17277604). O gate `tools/check_docs.py` não checava metadados de evidência, e `PROGRESS.md` mantinha a frase histórica da recalibração de 15/12 com LTHR 163/pace 396/VDOT 28,87 quando banco e snapshot registram 164/376/30,831796.

**Concluído:** `SPORTS_SCIENCE.md` 1.39 (`evidence 1.2.1`, mesmos IDs) corrigido no §13 com todos os 23 `EV-*` com DOI conferidos contra Crossref em 19/12/2026 (e PubMed para `EV-ACSM-2007` e título completo de `EV-BOSQUET-2007`): Impellizzeri `10.1007/s40279-020-01378-6` (*Sports Med* 51(3):581–592, 2021 online 2020), Gabbett `10.1136/bjsports-2015-095788` com título completo "The training—injury prevention paradox: should athletes be training smarter and harder?", Walsh `10.1136/bjsports-2020-102025`, ACSM 2007 `10.1249/mss.0b013e31802ca597`; Relph com título completo "“Couch-to-5k or Couch to Ouch to Couch!?” Who Takes Part in Beginner Runner Programmes in the UK and Is Non-Completion Linked to Musculoskeletal Injury?" e desenho "coorte observacional" (64,5% de desistência e 19% de lesão mantidos); Ooms com título completo "...: a controlled study" e "estudo controlado" (sem RCT); Bok com título completo "An Examination and Critique of Subjective Methods to Determine Exercise Intensity: The Talk Test, Feeling Scale, and Rating of Perceived Exertion"; títulos completos também em Plews, Saw, Watson, Schubert, Injury 2015 (com volume/páginas 45(7):1017–1026) e NATA 2017; Bosquet e Mantzios confirmados. Novo fixture `tools/evidence_metadata.json` (DOI→`evidenceId`/título/ano das 23 entradas com DOI do §13, fonte Crossref/PubMed anotada). `tools/check_docs.py` ganhou a checagem 6 offline (stdlib): todo DOI impresso no §13 precisa existir no fixture, o `evidenceId` precisa bater, o título normalizado precisa aparecer na referência, o ano precisa estar impresso e nenhum DOI do fixture pode ficar órfão; a saída de sucesso passou a informar "23 evidence DOIs". `PROGRESS.md` ganhou errata datada (19/12/2026, T-31/F-08) logo abaixo da frase histórica de 15/12, preservando o texto original: os valores corretos são LTHR 164, pace 376 s/km e VDOT 30,83 (não 163/396/28,87). Backlog T-31 marcado concluído; nenhuma evidência foi trocada, nenhuma regra/motor/schema/golden/dado de saúde mudou; `TESTING.md` segue com 4.690 `@Test`.

**Verificação:** antes da correção, `python3 tools/check_docs.py` falhou com os erros atuais (17 linhas: títulos divergentes de Relph/Ooms/Bok/Plews/Saw/Watson/Schubert/Injury/NATA, DOIs errados/ausentes de Gabbett/Impellizzeri/Walsh/ACSM-2007 e 4 DOIs corretos ainda não usados); depois passou: `docs consistency: OK (Room v29, weekly-plan-v17, 4690 @Test, links resolved, 23 evidence DOIs)`. Todas as 23 entradas com DOI do §13 resolveram no Crossref em 19/12/2026 para o título/ano gravados no fixture (Impellizzeri com print 2021 e online 2020; `EV-ACSM-2007` confirmado no PubMed PMID 17277604 e `EV-BOSQUET-2007` no PMID 17762369). `./gradlew spotlessCheck -x spotlessMiscCheck` verde; `./gradlew check -x spotlessMiscCheck --no-parallel` verde (tarefas up-to-date: mudança docs/tooling, sem Kotlin/schema); `./gradlew spotlessMiscCheck` completo só acusa o pré-existente `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` com espaços finais (arquivo privado gitignored, não editado). Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-30 (reauditoria ciência e dados): calor recalcula `distanceKm` do pace ajustado (F-07)

**Objetivo:** executar a T-30 (F-07): corrigir a inconsistência entre o pace exibido no calor e a distância alvo, recalculando `distanceKm` a partir do pace já ajustado (+3%) com arredondamento de 0,1 km e preservando o ramo sem pace (RPE).

**Causa:** `PrescriptionTargets.forDuration()` calculava `distanceKm` com o pace pré-calor (no perfil sintético calibrado, E 470–526 s/km: 2,4 km em 20 min e 3,6 km em 30 min) e `withHeat()` só alterava `pace`/`rpe` (HOT 484–541 s/km), deixando a distância antiga (~0,1 km acima). O fator +3% é o piso conservador declarado da faixa 3–8% (`R-PLAN-07`) e permanece, sem novo percentual, WBGT ou fator por distância.

**Concluído:** `PrescriptionTargets.withHeat` recalcula `distanceKm` quando há pace e distância, pela razão entre o pace médio ajustado e o anterior, arredondando a 0,1 km pelo mesmo helper (`roundDistance`) de `forDuration`; sem pace (RPE) mantém o ramo de RPE (`+1`, teto 10) e não inventa distância (`distanceKm` segue `null`). `PrescriptionPolicy.targets` e `DailyPrescriptionEngine.plannedTargets` aplicam `withHeat` antes de `forDuration`, derivando a distância direto da duração e do pace ajustado (sem arredondar duas vezes). Teste novo (1): `TargetPrecedenceTest > withHeat recomputes distanceKm from adjusted pace` (20 e 30 min com pace E do perfil sintético calibrado: 470–526 → HOT 484–541; distância 2,4→2,3 km e 3,6→3,5 km; RPE HOT 4→5 sem pace/distância). Falhou antes em `hot20.distanceKm` (2,4 em vez de 2,3) e passou depois. Docs: `SPORTS_SCIENCE.md` 1.38 (§8.9/§14 `R-PLAN-07`), ADR 0080 §2.3, `TESTING.md` 1.56 (4.690 `@Test`, app 2.390/domain 1.802/data 347), backlog T-30 concluído. Motor `daily-prescription-v12`, `weekly-plan-v17`, schema v29 e goldens intactos; nenhum dado de saúde real usado (cenários sintéticos).

**Verificação:** `./gradlew :core:domain:test --tests "com.meucoach.core.domain.prescription.TargetPrecedenceTest"` falhou antes (2,4 em vez de 2,3) e passou depois; `./gradlew :core:domain:test --tests "*Prescription*" --tests "*TargetPrecedence*" --no-parallel` verde; `./gradlew :core:domain:test` completo verde (1.802); `./gradlew check -x spotlessMiscCheck --no-parallel` verde na rerun final (Kover/detekt/lint verdes; `:app:testDebugUnitTest` 2.392 casos, 2 skipped; sob carga apareceram o flake conhecido `CycleOverviewSheetTest` e, numa outra rodada, `ActivityDetailViewModelTest` com `TestMainDispatcher`, ambos passaram isolados e na rerun final, sem alteração de teste); `./gradlew spotlessCheck -x spotlessMiscCheck` verde; `python3 tools/check_docs.py` OK (Room v29, weekly-plan-v17, 4690 @Test, links resolvidos). O `spotlessCheck` completo só acusa o pré-existente `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` com espaços finais (arquivo privado gitignored, não editado). Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-28 (reauditoria ciência e dados): sono ausente = `null` e legado implausível fora das leituras (F-05)

**Objetivo:** executar a T-28 (F-05): tirar a tolerância `today−1` do builder (sono ausente hoje é `null`, sem herdar ontem; pesos renormalizam), fazer prontidão e revisão semanal tratarem duração fora de 180–840 min como ausente e limpar as linhas legadas implausíveis persistidas com migração dedicada e testada.

**Causa:** `DailyMetricsReadinessBuilder` aceitava sono de `today−1` quando o de hoje era nulo (no caso auditado inflou o score de 57→68, mesma faixa âmbar); linhas legadas de 26/36/37 min anteriores ao `SleepNightValidator` persistiam porque o sync incremental nunca revisita o passado, e `WeeklyReviewCalculator` lia `sleepDurationMin` bruto sem validar 180–840 min (`R-DATA-02`). O agregador já atribui o sono à data de acordar, então herdar ontem contaria a mesma noite duas vezes.

**Concluído:** `DailyMetricsReadinessBuilder` usa só o sono de `date == today` e descarta fora de `SleepNightValidator.MIN_VALID_MINUTES..MAX_VALID_MINUTES`; `ReadinessCalculator` e `WeeklyReviewCalculator` aplicam a mesma faixa defensiva (fora de 180–840 = entrada ausente, nunca `SHORT_SLEEP`), sem alterar o `SleepNightValidator` nem a faixa. `MIGRATION_28_29` (novo `DatabaseMigrationsV29`, schema `29.json`, `MeuCoachDatabase.VERSION = 29`, sem `fallbackToDestructiveMigration`) anula somente `daily_metrics.sleepDurationMin` fora de 180–840 min, preservando durações plausíveis (180/840 inclusive), demais métricas e proveniência; a cadeia de migrações dos testes existentes passou a 1→29 e o teste dedicado 28→29 cobre legado 26/36/37, limites, linha com sono nulo e métricas companheiras preservadas. `SPORTS_SCIENCE.md` 1.37 (§7.1/§9.3/§14 `R-DATA-02`), ADR 0049 §11, `ARCHITECTURE.md` 1.26 (Room v29 + cadeia; Fase B do Começo anotada como v30), `DATA_MODEL.md` 2.11 (v29 + migração), `TESTING.md` 1.55 (4.689 `@Test`, app 2.390/domain 1.801/data 347), `DECISIONS.md` 2.27, `ROADMAP.md` 1.147/notas de v30 em ADR 0087/PILOTO/ANÁLISE e backlog T-28 concluído. Motor `weekly-plan-v17`, `daily-prescription-v12` e goldens intactos; nenhum dado de saúde real usado (cenários sintéticos). Testes novos (7): `DailyMetricsReadinessBuilderTest` (+3: `missing sleep today is not replaced by yesterday`, `stored implausible sleep is ignored by readiness` com 179/841 e `keeps sleep at plausible boundaries` com 180/840), `ReadinessCalculatorTest` (+1: `ignores implausible sleep duration as missing`), `WeeklyReviewCalculatorTest` (+2: `weekly review ignores sleep outside 180–840` e `weekly review has no sleep section when every night is implausible`) e `MeuCoachDatabaseMigrationTest` (+1: `migration from 28 to 29 clears implausible sleep without touching other metrics`). Os 5 testes funcionais falharam antes da implementação (sono de ontem 461 aceito; 36/179/841 aceitos; revisão contava 36/179/841; calculadora dava `SHORT_SLEEP` para 36) e passaram depois.

**Verificação:** `./gradlew :core:domain:test --tests "*Readiness*" --tests "*WeeklyReview*"` verde; `./gradlew :core:domain:test :core:data:testDebugUnitTest --no-parallel` completo verde; `./gradlew :core:domain:koverVerify` verde; `./gradlew check spotlessCheck -x spotlessMiscCheck --no-parallel` verde; `./gradlew spotlessCheck -x spotlessMiscCheck` verde; `python3 tools/check_docs.py` OK (Room v29, weekly-plan-v17, 4689 @Test, links resolvidos). O `spotlessCheck` completo só acusa o pré-existente `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` com espaços finais (arquivo privado gitignored, não editado). Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-27 (reauditoria ciência e dados): calibração Tier B nunca usa sessão `QUALITY`/`LONG` ligada (F-03)

**Objetivo:** executar a T-27 (F-03): impedir que uma sessão planejada estruturada (`QUALITY`/`LONG`) ligada a uma atividade seja escolhida como "melhor esforço sustentado" de Tier B e gere LTHR/pace/VDOT; sinalizar o vínculo no pré-preenchimento, manter a confirmação explícita de TT contínuo e nunca gravar o perfil sem ação do usuário.

**Causa:** `CalibrationCalculator.withoutPerformance` escolhia o menor pace entre esforços `OUTDOOR` de 20–35 min com FC sem olhar `planned_sessions.activityId`; no caso auditado sintético, a sessão `QUALITY/RACE_PACE` intervalada (2×4 min + recuperações, pace 376 s/km, FC 164) venceu e reproduziu VDOT 30,831796, enquanto o `LONG` planejado (396 s/km, FC 163) também era aceito como limiar; razão de velocidade 1,38 × 1,32 e spread de FC 29 × 20 mostram que variabilidade de pace/FC não separa. O detector só olhava FC/amostras e aceitava o intervalo sem sinalizar o vínculo.

**Concluído:** `CalibrationSessionLink(type, qualityKind)` com `isStructured` (`QUALITY`/`LONG`) viaja em `CalibrationPerformance.linkedSession` e `CalibrationCandidate.linkedSession`; `CalibrationCalculator` exclui do candidato Tier B esforços ligados a sessão estruturada, mantém o gate de ≥3 esforços `OUTDOOR` e reporta `excludedStructuredEfforts` ao lado de `excludedTreadmillEfforts`/`excludedUnknownEfforts` (contagens visíveis na tela); sem candidato elegível, Tier B fica sem números com `NO_SUSTAINED_EFFORT`. O pré-preenchimento mantém o candidato sinalizado (`structuredPrefillWarning` na `CalibrationScreen`) ao lado da confirmação existente de esforço máximo e contínuo, e `Salvar no perfil` continua explícito. Novo lookup somente leitura `TrainingPlanDao.getSessionsByActivityIds` → `TrainingPlanRepository.getLinkedSessionsByActivityId` → `toCalibrationEfforts(zone, linkedSessions)` (tipo/`qualityKind`), com `CalibrationUiState.excludedStructuredEfforts`, `structuredExclusionText` e linha de exclusão no card de resultado; `CalibrationViewModel` injeta `TrainingPlanRepository` (`@Suppress("LongParameterList")`, padrão dos outros ViewModels) e o baseline do detekt só teve a assinatura de `detect` renomeada (contagem 43 intacta). Nada de filtro por variabilidade de pace, equação de VDOT/limiar, schema, migração, dependência ou versão de motor (`weekly-plan-v17` intocado). Docs: `SPORTS_SCIENCE.md` 1.36 (§4.2/§4.3/§14 `R-CAL-02`), ADR 0035 §9 (emenda T-27/F-03 + status), `DECISIONS.md` 2.26, `TESTING.md` 1.54 (4.682 `@Test`, app 2.390, domain 1.795, data 346), backlog T-27 concluído; `ROADMAP.md` não foi tocado. Goldens de calibração sem drift e nenhum regenerado (ramos novos só aparecem com vínculo estruturado; `verifyRoborazziDebug --tests "*CalibrationScreenshotTest"` verde). O perfil do usuário real não foi tocado (nenhum teste usa dado real). Testes novos (17): `CalibrationCalculatorTest` (+5: `interval race-pace session linked to QUALITY is rejected as Tier-B candidate`, `planned LONG does not silently become threshold TT`, `structured-only efforts keep tier B without numbers`, `treadmill and UNKNOWN remain excluded`, `steady effort linked to an easy session still estimates`), `CalibrationCandidateDetectorTest` (+2), `CalibrationFormTest` (+3), `CalibrationViewModelTest` (+4: `linked structured efforts are excluded from the training estimate`, `structured-only history keeps tier B without threshold numbers`, `steady outdoor run is accepted (with user confirmation)`, `prefilled structured run is flagged and not saved before explicit action`), `CalibrationScreenTest` (+2) e `TrainingPlanRepositoryTest` (+1). Os 2 testes de integração falharam antes da implementação (esperado 409, veio 376; histórico só estruturado ainda estimava VDOT 30,831796); verdes depois.

**Verificação:** `./gradlew :core:domain:test :app:testDebugUnitTest --tests "*Calibration*"` verde; `./gradlew :core:domain:test --rerun-tasks --no-build-cache` completo verde (1.795); `./gradlew :core:data:testDebugUnitTest` completo verde (346); `./gradlew check spotlessCheck -x spotlessMiscCheck --no-parallel` verde (2m26s; `:app:testDebugUnitTest` 2.392 casos/2 skipped; Kover/detekt/lint verdes); `python3 tools/check_docs.py` OK (Room v28, weekly-plan-v17, 4682 @Test, links resolvidos); `./gradlew spotlessCheck -x spotlessMiscCheck` verde. O `spotlessCheck` completo só acusa o pré-existente `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` com espaços finais (arquivo privado gitignored, não editado). Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-26 (reauditoria ciência e dados): composição da semana da prova (F-02)

**Objetivo:** executar a T-26 (F-02): implementar gerador e replanejador conforme a decisão da T-23/ADR 0088 ("`SPORTS_SCIENCE` vence") — sem `LONG` em nenhum dia da semana civil da prova nem no corte conservador (10 dias 5K/10K, 14 dias meia/maratona), 1 micro-dose ≤25 min como última sessão intensa na janela preferencial 7–10/10–14 com fallback nomeado em copy, véspera só 1 shakeout `EASY` ≤20 min sem estrutura/qualidade (ou descanso sem agenda), ativação 24–48 h proibida, iniciante preservado (ADR 0069/`R-PRESC-04`).

**Causa:** `longCandidateDays` só barrava véspera/dia da prova (filtro do ADR 0030 §8 revogado pelo ADR 0088) e podia gerar `LONG` na semana civil/corte (inclusive em D-2); `microDoseCandidateDays` não aplicava a janela 7–10/10–14 nem impedia as 48 h finais/a véspera; na véspera um `EASY` comum de até 60 min recebia alvos de pace/FC; o iniciante podia receber strides em D-2 (`RACE_EVE_DAYS = 2`); o `PlanReplanner` aceitava mover `LONG` para a semana da prova, micro-dose para D-2/D-1 e sessão >20 min para a véspera.

**Concluído:** `RacePlan` ganhou `allowsLongRun` (fora da semana civil da prova, inclusive dias depois, e do corte inclusivo por distância) e `allowsMicroDose` (D-3 até o corte/semana da prova, nunca D-2/D-1/dia/depois). `longCandidateDays` usa `allowsLongRun`; onde o longão cairia, o dia vira `EASY`/descanso conforme disponibilidade e mínimo executável, sem inventar sessão forte. Novo `selectMicroDoseDay` (em `WeeklyPlanQuality`, no molde de `selectTaperStridesDay`) escolhe a micro-dose na janela preferencial 7–10 (5K/10K) ou 10–14 (meia/maratona) mais perto do fim (menor `daysTo`), com fallback em dia seguro antes das 48 h e copy nomeando a "janela preferencial" (`microDoseRationale` mantém "dose pequena" e a estrutura). Véspera: `plannedDuration` limita a 20 min, a sessão vira `EASY` sem estrutura/qualidade com alvo só RPE (copy "Véspera da prova: trote leve de soltura...") e disponibilidade <20 mantém o dia sem sessão; `withTargetsForDuration` não reaplica pace/FC na véspera. `selectTaperStridesDay` passou a exigir `daysTo >= 3` (strides do iniciante fora das 48 h finais, mantendo janela 7–10/10–14, `EASY` ≤25 min sem `QUALITY` e omissão honesta). `PlanReplanner` ganhou `raceWeekFailure` (rejeita `LONG` no corte/semana, `QUALITY` fora da micro-dose permitida, sessão que não seja shakeout `EASY` ≤20 min na véspera e ativação estruturada/`QUALITY` em D-2/D-1). `ENGINE_VERSION` subiu de `weekly-plan-v16` para `weekly-plan-v17`; nenhum golden regenerado (`TaperGoldenTest`/`G-TAPER-01` continua A 65/45, B 75, C 220; `BeginnerTaperStridesGoldenTest`/`G-BEGINNER-TAPER-01` verde). Ajustes de fixtures antigas ao novo contrato: `WeeklyPlanGeneratorTest` (v17, sem `LONG` na semana civil, longão reduzido em D-14 fora do corte), `PostRaceEasyTest` (sem `LONG` na semana da prova), `TaperVolumeFitTest` (taper 59 sem `LONG` no corte em 07/12 e micro-dose em D-6 com piso 25; semana da prova segue menor que a de taper) e `PlanReplannerTest` (qualidade legada vira micro-dose permitida em D-3). Docs: `SPORTS_SCIENCE.md` 1.35, ADR 0088 com status implementado (§2.4/§5), ADR 0030 §9, `DECISIONS.md` 2.25, `ARCHITECTURE.md` 1.25 e `DATA_MODEL.md` 2.10 para v17, `TESTING.md` 4.665 `@Test`, backlog T-26 concluído; `ROADMAP.md` não foi tocado (a tarefa não altera roadmap). Sem schema, migração, dependência nem mudança nas regras da T-23/T-24/T-25 (fatores 0,55/0,45, pisos 20/25/30 e `dropOptionalForTaper` intactos). Testes novos: `RaceWeekCompositionTest` (10; 9 falharam antes da implementação: `race week never schedules LONG`, `conservative cutoff never schedules LONG`, `last intense micro-dose prefers 7–10d window`, `last intense micro-dose prefers 10–14d window for long races`, `micro-dose fallback names the preferred window`, `race eve keeps at most one easy shakeout of twenty minutes`, `no strong stimulus in the final forty eight hours`, `micro-dose never lands on the race day or after it`, `beginner taper strides never land in the final forty eight hours`), `RacePlanTest` (+2 de fronteira) e `PlanReplannerMoveTest` (+3: `LONG` na semana da prova, micro-dose em D-2 e véspera >20 min — 3 falharam antes da guarda).

**Verificação:** `./gradlew :core:domain:test --tests "*WeeklyPlan*"` verde; `./gradlew :core:domain:test` completo verde (1.788); `./gradlew :core:domain:check` verde (detekt + Kover + parser); `python3 tools/check_docs.py` OK (Room v28, weekly-plan-v17, 4665 @Test, links resolvidos); `./gradlew check spotlessCheck -x spotlessMiscCheck --no-parallel` verde (`:app:testDebugUnitTest` 2.383 testes, 2 skipped; Kover/detekt/lint verdes); `./gradlew spotlessCheck -x spotlessMiscCheck` verde. O `./gradlew check spotlessCheck` completo só acusa o pré-existente `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` com espaços finais no `spotlessMiscCheck` (arquivo privado gitignored, não editado) e o flake conhecido de poluição `CycleOverviewSheetTest` sob carga (passou isolado e no rerun completo sem exclusão do teste). Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-25 (reauditoria ciência e dados): taper sem inversão — descartar dias opcionais de volume (F-01)

**Objetivo:** executar a T-25 (F-01): impedir que a semana da prova planejada (95 min em 4 dias) fique maior que a semana anterior de taper (55 min em 2 dias), com ambas acima dos alvos de 49/57 min.

**Causa:** `fitToVolume` respeitava os pisos por sessão (EASY 20 / QUALITY 25 / LONG 30) e nunca descartava sessão; com 4 dias os pisos somavam o volume inteiro (95 min > alvo 49), e o ADR 0066 só previa “semana mínima” quando os pisos impediam a faixa, sem impedir semana 2 > semana 1.

**Concluído:** `fitToVolume` ganhou o modo `dropOptionalForTaper` (ligado só quando há `taperTarget`): quando os pisos deixam o total acima do alvo, preserva todas as sessões protegidas (`QUALITY` estrutural/micro-dose, `EASY` com estrutura do iniciante e recuperação pós-prova `R-RACE-04`) e mantém o maior subconjunto de dias opcionais de volume (`EASY` sem estrutura e `LONG`) que cabe no alvo (empate fica com o dia mais cedo); se nenhum subconjunto cabe, sobra o mínimo protegido com 1 estímulo. A copy “Semana mínima” só aparece quando o piso restante ainda excede o alvo, nomeando o piso mínimo executável (`soma N min`); quando os opcionais são descartados e o alvo fecha, a copy não declara semana mínima. `volumeRationale` não duplica “Semana mínima” em semana de taper e a nota de preferência do longão não cita um longão descartado. `ENGINE_VERSION` subiu de `weekly-plan-v15` para `weekly-plan-v16`; `TaperGoldenTest` (golden `G-TAPER-01`) revisado (A: 65 min de taper / 45 min na prova, sem “Semana mínima”; B: 75 min; C: 220 min); `SPORTS_SCIENCE.md` 1.34 (§8.6 padrão novo + §14 `R-PLAN-05 v2`), ADR 0066 emendado no §7, `DECISIONS.md` 2.24, `ARCHITECTURE.md`/`DATA_MODEL.md` para v16 e `TESTING.md` para 4.650 `@Test`. Pisos 20/25/30, fatores 0,55/0,45, T-23/T-24 e T-26 intocados; sem schema, migração ou dependência. Testes novos em `TaperVolumeFitTest`: `race week volume is below taper week` (falhou antes com 95 min vs 55 min e passou com 45 < 55, sem “Semana mínima”) e `taper minimal copy names the stimulus floor when only stimulus exceeds target` (25 min > alvo 14, copy nomeia o piso de 25 min).

**Verificação:** `./gradlew :core:domain:test --tests "*WeeklyPlan*"` verde; `./gradlew :core:domain:test` completo verde; `python3 tools/check_docs.py` OK (Room v28, weekly-plan-v16, 4650 @Test, links resolvidos); `./gradlew check -x spotlessMiscCheck --no-parallel` verde; `./gradlew spotlessCheck -x spotlessMiscCheck` verde. O `./gradlew check spotlessCheck` completo (sem exclusão) só acusa o pré-existente `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` com espaços finais (arquivo privado gitignored, não editado) — os demais gates (incluindo `:app:testDebugUnitTest` 2.383 com 2 skipped e Kover/detekt/lint) passaram na rodada final; numa rodada anterior o flake conhecido de poluição `CycleOverviewSheetTest` apareceu e passou isolado e em par com `CycleOverviewScreenshotTest`. Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-24 (reauditoria ciência e dados): janela histórica ancorada na semana-alvo (F-04)

**Objetivo:** executar a T-24 do backlog de reauditoria (F-04): impedir que o preview de domingo perca a 3ª semana elegível do baseline de taper por causa da janela móvel de 4 semanas e da âncora na semana corrente.

**Causa:** `TodayViewModel` e `ReplanContextBuilder` buscavam só `getWeeks(1..4)` relativas à semana corrente e `TodayPreviewGenerator` montava as referências dessa janela; o `TaperBaselineResolver` (correto) só enxergava as 4 semanas recebidas. No cenário sintético do caso auditado (5 semanas, elegíveis 02/11=98, 09/11=127 e 23/11=100; 16/11 com `createdOn` em 17/11 e 30/11 = início do taper), o preview de 14/12 recebia só 30/11..09/11 e caía no fallback 127 em vez da média 108.

**Concluído:** novo `PlanHistoryWindow` em `app/application` (teto `MesoCycle.MAX_HISTORY_WEEKS = 12`, âncora explícita na segunda-feira). `ReplanContextBuilder` passa a carregar até 12 semanas e deriva `previousWeek` da própria lista, com `volumeReferences` sem duplicar a semana anterior. `TodayViewModel` amplia o histórico da semana corrente para 12 semanas e, no preview de domingo, consulta o histórico relativo a `nextWeekStart`, excluindo a semana corrente do histórico porque ela chega como `currentPlan`; `TodayPreviewGenerator` normaliza a janela (`weekStart < target`, teto de 12 semanas a partir da semana-alvo, `distinctBy`, sem duplicar `currentPlan`), mantendo `previousWeek`/`volumeReferences` coerentes. Sem mudança de elegibilidade (`TaperBaseline.kt`), fatores de taper (0,55/0,45), `ENGINE_VERSION`, schema, migração, dependência ou ADR; T-26 não foi tocada. Testes novos: `TodayPreviewTest > sunday preview resolves taper baseline anchored at target week` (falhou antes com fallback `127 min` e passou depois com `média das 3 semanas`/`108 min`) e `EvaluateReplanTest > history window reads up to twelve weeks without duplicating previous week`. `ARCHITECTURE.md` §6.4 atualizado (até doze semanas anteriores) e `TESTING.md` para 4.648 `@Test` (app 2.381).

**Verificação:** `./gradlew :app:testDebugUnitTest --tests "*TodayPreview*" --tests "*Replan*"` verde; `./gradlew :core:domain:test :app:testDebugUnitTest` completo verde; `python3 tools/check_docs.py` verde (4.648 `@Test`); `./gradlew check -x spotlessMiscCheck --no-parallel`, `./gradlew spotlessCheck -x spotlessMiscCheck` e `./gradlew :app:assembleDebug` verdes. O `spotlessMiscCheck` completo (e portanto `./gradlew check`/`spotlessCheck` sem exclusão) só acusa o pré-existente `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` com espaços finais (arquivo privado gitignored, não tocado). Durante o primeiro `check`, o flake conhecido de poluição `CycleOverviewSheetTest` apareceu sob carga (passou isolado e na rerun; nenhuma relação com a mudança). Nenhum dado de saúde real no diff.

## Sessão 2026-12-19 — T-23 (reauditoria ciência e dados): governança da semana da prova — ADR 0088

**Objetivo:** executar a T-23 do backlog de reauditoria de ciência e dados (F-02): decidir/registrar a fonte única e o comportamento da véspera antes da implementação no gerador (T-26).

**Decisão (usuário 0, 19/12/2026):** `SPORTS_SCIENCE.md` vence. Sem `LONG` em nenhum dia da semana civil da prova nem dentro do corte (10 dias 5K/10K, 14 dias meia/maratona); 1 micro-dose ≤25 min como última sessão intensa, preferencialmente 7–10 dias (5K/10K) ou 10–14 dias (meia/maratona) antes; ativação 24–48 h (qualquer estímulo forte/estruturado, inclusive micro-dose/strides) proibida; na véspera, no máximo 1 shakeout `EASY` de até 20 min, sem estrutura/qualidade (ou descanso sem agenda). Implementação no `WeeklyPlanGenerator`/`PlanReplanner` fica na T-26; nenhum código, schema, motor, migração ou dependência mudou nesta sessão.

**Concluído:** novo `docs/adr/0088-race-week-governance.md` (contexto, decisão, definição explícita de ativação 24–48 h vs shakeout, alternativas, evidência/força `LIMITED`, consequências e pendência de implementação na T-26). `SPORTS_SCIENCE.md` 1.33: cabeçalho/revisão 1.33, §8.6 (última sessão intensa preferencial; sem `LONG` no corte/semana; definição ativação/shakeout; iniciante preservando ADR 0069/`R-PRESC-04`), §8.8 (bullet do taper) e §14 (`R-PLAN-05 v2` e `R-PLAN-10`) alinhados. `ADR 0030` emendado parcialmente sem reescrever o histórico: status, notas em §2/§3.4/§6, revogação parcial explícita do filtro `date < race.targetDate.minusDays(1)` em §8 e novo §9. `DECISIONS.md` 2.23: nota de revisão, status do ADR 0030, linha do ADR 0088 e decisão menor "Semana da prova". Backlog T-23 marcado concluído e decisão do shakeout registrada na tabela de decisões; `ROADMAP.md` não foi tocado (a tarefa não altera roadmap).

**Verificação:** teste documental TDD em `/tmp/opencode/t23_doc_governance_test.py` falhando antes (13 asserções: ADR 0088 ausente, SPORTS_SCIENCE sem 1.33/ADR 0088/sem `LONG`/shakeout/linhas §14, ADR 0030 sem emenda, DECISIONS sem 0088) e verde depois; `python3 tools/check_docs.py` OK (Room v28, weekly-plan-v15, 4.646 `@Test`, links resolvidos); revisão manual de `SPORTS_SCIENCE.md` §8.6/§8.8/§14 e ADR 0030 §2/§3.4/§6/§8/§9 sem contradição entre as três fontes. `./gradlew spotlessCheck -x spotlessMiscCheck` verde; o `spotlessMiscCheck` completo só acusa `docs/private/AUDITORIA_CIENCIA_DADOS_2026-12-19.md` (arquivo privado gitignored pré-existente com espaços finais), e os arquivos tocados foram conferidos sem espaço final e com newline final. Nenhum dado de saúde real no diff.

## Sessão 2026-12-18 — T-17 fatia 2 (reauditoria): seção de carga semanal sai do TodayScreen

**Objetivo:** primeira extração da T-17 — mover uma seção coesa do `TodayScreen` (3.398 linhas) para arquivo próprio, sem mudar comportamento, com os goldens como rede.

**Concluído:** bloco de carga semanal (`WeeklyLoadCard`, `WeeklyLoadHeader`, `WeeklyLoadChart`, `RowScope.LoadDayBars`, tipos/`loadDeltaCopy`/`loadChartDescription`, estilos tabulares do gráfico e os helpers `formatDecimal`/`formatTwoDecimals`/`NO_VALUE`, que só esse bloco usava) movido para o novo `app/ui/today/WeeklyLoadSection.kt` (515 linhas, mesmo pacote; único ajuste de visibilidade: `WeeklyLoadCard` de `private` para `internal`, exigido pela troca de arquivo). `TodayScreen.kt`: 3.398 → **3.004 linhas** (−394). Fronteiras conferidas antes do corte: `WorkoutMetric`/`workoutZone*`/`PlanDurationTextStyle` ficam (usados fora do bloco), e a entrada `ForEachOnRange` do baseline é da área de diálogos — baseline intocado (34). **Correção colateral honesta:** o `:app:detekt` (não rodado na T-12) pegou `ReturnCount` 5 > 4 no `longPreviewLine` reestruturado na T-12; corrigido com `current?.let` no ramo sem seleção — mesmo comportamento (os testes da T-12, incl. ambos-nulos, seguem verdes), sem tocar o baseline.

**Verificação:** `:app:compileDebugKotlin` verde de primeira; `TodayLoadDeltaCopyTest`, `TodayTabularFiguresTest`, `TodayScreenTest`, `WeekDayPreferenceSheetTest` verdes; `TodayScreenshotTest` + `TodayLoadChartScreenshotTest` + `WeekDayPreferenceScreenshotTest` sem drift de golden; suíte `:app:testDebugUnitTest` completa verde (2.381 testes; uma primeira rodada caiu no flake de poluição `CycleOverviewTodayTest > no race hides the cycle entry` sob carga — verde isolado e na rerun completa, sem relação com a extração); `:app:detekt` e `spotlessCheck` verdes.

## Sessão 2026-12-18 — T-17 fatia 3 (reauditoria): diálogos de sessão saem do TodayScreen — arquivo abaixo do teto de 2.500

**Objetivo:** segunda extração do `TodayScreen` — os diálogos de sessão (`Swap`/`Replace`/`Complete`/`WorkoutSessionDialog` + `RpeChips`), fechando o arquivo abaixo do teto de 2.500 linhas do critério de saída da T-17.

**Concluído:** bloco de diálogos (516 linhas) + `formatElapsed` (uso exclusivo do bloco) movidos para o novo `app/ui/today/TodaySessionDialogs.kt` (649 linhas com imports; mesmo pacote; os 4 diálogos de `private` para `internal`, único ajuste de visibilidade além de `formatPlanDay` `private → internal` no arquivo de origem, pois é usado dos dois lados). `TodayScreen.kt`: 3.004 → **2.476 linhas**. A entrada `ForEachOnRange` do baseline detekt referenciava o código movido (`RpeChips`): renomeada para o arquivo novo — **contagem inalterada (34)**, teto do teste de arquitetura intacto. Nenhuma mudança de comportamento (corte verbatim conferido por diff).

**Verificação:** compilação verde; `TodayScreenTest`/`TodayReplanFlowTest`/`TodayReplanTest` verdes; `TodayScreenshotTest` sem drift; `:app:detekt` verde com o baseline renomeado; suíte `:app` completa verde na rerun (2.381 testes — a primeira rodada completa caiu nos dois flakes já conhecidos sob carga, `CycleOverviewTodayTest` por poluição e o caso clássico `TodayViewModelPersistTest > upgrades a stale stored week on opening` da T-06, ambos verdes isolados/rerun e sem relação com a extração); `:core:domain:test` (com o teste de arquitetura, forçado via `cleanTest`) e `spotlessCheck` verdes; `check_docs` OK.

## Sessão 2026-12-18 — T-17 fatia 4 (reauditoria): grupo de qualidade sai do WeeklyPlanGenerator

**Objetivo:** primeira decomposição do motor — extrair um grupo coeso de helpers do `WeeklyPlanGenerator` sem mudar comportamento, com a suíte do domínio como rede.

**Concluído:** grupo de qualidade (seleção de dias fortes, strides de taper, pace de prova, decisão/bloqueio de progressão, rationale/copy — 13 funções + `TaperStridesContext`) movido para o novo `prescription/WeeklyPlanQuality.kt` (363 linhas, mesmo pacote; `private` → `internal`, único ajuste). Dependências mapeadas antes do corte: o grupo só é chamado pelo `generate()` (+ `adjacentDays` pelo `qualityPreferenceReason`, que fica) e não chama nada de fora. As 5 constantes do companion que o grupo usava (`MICRO_DOSE_*`, `MIN_TAPER_STRIDES_MIN`, `RACE_EVE_DAYS`, `PROGRESSION_COMPLETION`) e o enum `QualityReduction` foram junto como `internal` top-level — as duas também usadas pelo `generate()` seguem resolvendo pelo nome simples no mesmo pacote, zero alteração em call sites. `WeeklyPlanGenerator.kt`: 2.362 → **2.027 linhas**. Nenhuma entrada de baseline do domínio apontava para o grupo (as 8 do gerador são do `generate()`/`LargeClass`/helpers de volume que ficam) — baseline intacto (43).

**Verificação:** `:core:domain:check` completo verde (testes do gerador/replanejador + detekt + koverVerify) sobre o corte verbatim; `spotlessCheck` verde; `check_docs` OK (4.595). Resta da T-17: split das 27 migrações do `MeuCoachDatabase` (957 linhas) por faixa — com isso, nenhum arquivo crítico acima de 2.500 linhas (hoje: `TodayScreen` 2.476, gerador 2.027, `CoachViewModel` 1.480, proxy `Main.kt` 920).

## Sessão 2026-12-18 — T-18 fatia 1 (reauditoria): fuzz determinístico de TCX/GPX/CSV — 2 escapes reais corrigidos

**Objetivo:** abrir a T-18 pela metade de maior risco — fuzz determinístico dos parsers de entrada (TCX/GPX/CSV) no molde do `FitParserFuzzTest`, contrato "aceita ou exceção tipada, nunca crash". A suíte adversarial do `CoachResponseValidator` fica para a fatia 2.

**Concluído:** 3 suítes novas em `:core:domain` (22 testes, sem dependência nova): `TcxParserFuzzTest` (mutações seedadas ×3 fixtures reais sanitizados, lixo aleatório, XXE/billion-laughs, aninhamento 20k, números extremos, 10k trackpoints, determinismo), `GpxParserFuzzTest` (espelho ×2 fixtures sintéticos) e `DailyMetricsCsvParserFuzzTest` (mutações de template, lixo unicode/NUL, extremos numéricos como erro de linha, 5k duplicatas). **O fuzz achou 2 escapes reais, corrigidos na raiz:** (1) TCX com `DistanceMeters=1e309` — `Infinity` passava no `takeIf { it > 0.0 }` e explodiu a invariante do `ActivityLap` com `IllegalArgumentException` cru; agora valores não-finitos são tratados como dado ausente em `lapDistance`/`lapDuration` (a distância declarada inválida cai para o cálculo por pontos). (2) Extensões `hr`/`cad`/`power`/`Watts` com texto `NaN` — `roundToInt()` lançava `IllegalArgumentException: Cannot round NaN value` antes do filtro de faixa; guarda `isFinite()` antes de arredondar nos dois parsers. Os testes de números extremos das suítes são a regressão nomeada dos dois achados. XXE, billion-laughs e aninhamento de 20 mil níveis já eram rejeitados como erro tipado (`SecureXml` + Xerces) — o fuzz confirma e trava.

**Verificação:** as 3 suítes verdes (TCX 180 mutações + 150 lixos em ~8s de build; GPX 300 mutações; CSV 500 rodadas); testes pré-existentes dos parsers verdes com os fixes; `:core:domain:check` completo verde (detekt + Kover); `spotlessCheck` verde; `check_docs` OK (**4.617** `@Test`, domain 1.742).

## Sessão 2026-12-18 — T-18 fatia 2 (reauditoria): adversarial do CoachResponseValidator — T-18 concluída

**Objetivo:** suíte adversarial do validador do Coach (números inventados, prescrição indireta, vocabulário médico, confusão de formato) + fixtures GPX de borda, fechando a T-18.

**Concluído:** novo `CoachAdversarialValidatorTest` (23 casos) escrito por TDD — 9 falharam antes dos fixes, todos em evasões de *forma* plausíveis de saída de LLM, não casos exóticos: (1) **dígitos unicode** arábico-indicos (`٤٠ min`) invisíveis aos padrões `\d`; (2) **números por extenso** (`quarenta minutos`, `oitenta e dois por cento`, `cento e cinquenta bpm`, `cinco quilômetros`) furando todas as checagens tipadas; (3) conjugações fora da lista fechada (`pula`, `troca`, `corre`); (4) sinônimos médicos fora do léxico (`torcido`, `pressão alta`, `asma`, `diabetes`, `anemia`, `desconforto no peito`). **Fixes no `CoachResponseValidator`** (sem mudar a prosa da resposta — dobra só nas cópias de checagem): `foldForChecks` remove zero-width, dobra dígitos unicode para ASCII e converte cardinais pt-BR por extenso em dígitos (parser de sequências com compostos `e`, `mil` multiplicativo; valores < 2 nunca dobram — `um/uma` é artigo, travado por teste); 20 conjugações verbais adicionadas à lista de prescrição (+estruturais `pula`/`troca`); sinônimos médicos adicionados (`torcid`, `asma`, `diabet`, `anemi`, `colesterol`, `obes`, `tendao`, `caimbra`, `enjoo`, `nausea`, `pressao alta`, `falta de folego`, `desconforto…peito`). Casos-limite travados como válidos por desenho: eco puro de injeção sem número/prescrição/medicina (prosa inerte — o validador policia números/escopo/prescrição, ADR 0078), extenso igual ao planejado, `frequência cardíaca` como vocabulário de treino. Confusão de formato (JSON, tabela markdown, action com sufixo injetado, número só no título em APPLY) já era barrada — agora travada por teste. **Fixture GPX de borda** `synthetic-no-namespace.gpx` (GPX 1.0 sem xmlns + `wpt` misturado + `trkpt` sem tempo) com teste em `GpxParserTest`: parseia via match por nome local, ignora o waypoint e descarta o ponto sem hora. Um `CyclomaticComplexMethod` do parser de extenso foi resolvido extraindo `spelledRunValue` (baseline intocado).

**Verificação:** adversarial 23/23 verde após os fixes; as 4 suítes existentes do validador (93 testes) verdes sem falso positivo; `:core:domain:check` completo verde (detekt + Kover); `spotlessCheck` verde; `check_docs` OK (**4.641** `@Test`, domain 1.766). **T-18 concluída (2/2 fatias):** fuzz de parsers + adversarial no `check`; os 2 escapes da fatia 1 e os 9 da fatia 2 viraram regressão nomeada.

## Sessão 2026-12-18 — T-19 (reauditoria): property-based no domínio (Kotest Property) — 1 inconsistência de motor corrigida

**Objetivo:** executar a T-19 — Kotest Property justificado no catálogo (§11 já o previa) e invariantes do §11 sobre `WeeklyPlanGenerator`/`Load`/`Readiness`, verdes no `check` sem queda de Kover.

**Concluído:** dependência nova **só** `io.kotest:kotest-property:6.3.0` (testImplementation do `:core:domain`, sem runner — `checkAll` com `PropTestConfig(seed=20261218)` dentro dos `@Test` JUnit4; a API 6.3 é suspend/`Arb.boolean()`/`orNull()`, conferida no jar). Metadata de verificação regenerada por mesclagem, como na T-10: +30 componentes da árvore do Kotest e o sha do `.jar` do `kotlinx-coroutines-test` que a nova resolução passou a pedir — diff só aditivo, verificado com builds forçados. Três suítes (5 propriedades): **gerador** — determinismo; datas dentro da semana e ordenadas, treinos só em dias disponíveis com duração cabendo na disponibilidade, `weeklyMinutes`/`qualityCount`/`longRunMinutes` batendo com as sessões, paces positivos, regimes de esteira nunca misturados (`R-MOD-01`); **carga** — tudo finito ≥ 0, `ctl/atl` = pontas das séries, `tsb = ctl − atl`, ACWR/monotonia/strain finitos ou nulos, agregados de cobertura consistentes, determinismo; **prontidão** — score sempre 0..100 (e componentes), `GREEN ⇒ ≥70`, `RED ⇒ ≤39`, flags implicadas (`NO_QUALITY`, `SHORT_SLEEP`). **Achado real:** com todos os componentes nulos + sinal de doença, o `ReadinessCalculator` retornava AMBER 50 ignorando o sinal (retorno antecipado anterior ao processamento de sinais) — corrigido no retorno antecipado (doença ⇒ RED 29 + flags `ILLNESS_OR_INJURY`/`NO_QUALITY`; sinal de FC elevada ⇒ flag correspondente), com a propriedade como regressão. `TESTING.md` §2 atualizado (Kotest Property deixa de ser "planejado").

**Verificação:** as 3 suítes verdes (gerador 250 iterações × 2, carga 200 × 2, prontidão 300); suítes existentes de readiness/load/gerador verdes com o fix; `:core:domain:check` completo verde (detekt + Kover sem queda); `spotlessCheck` verde; `check_docs` OK (**4.646** `@Test`, domain 1.771).

## Sessão 2026-12-18 — T-17 fatia 5 (reauditoria): migrações divididas por faixa — T-17 concluída

**Objetivo:** última fatia da T-17 — dividir as 27 migrações do `MeuCoachDatabase` (957 linhas) por faixa de versão, sem mudar schema nem a API `MIGRATION_*`.

**Concluído:** corpos das 27 migrações movidos carbono-a-carbono (com seus KDocs) para três arquivos `internal object` no mesmo pacote — `DatabaseMigrationsV1ToV9` (1→9, 213 linhas), `DatabaseMigrationsV10ToV18` (291) e `DatabaseMigrationsV19ToV28` (346). O companion mantém 27 delegações de 1 linha (`val MIGRATION_1_2: Migration = DatabaseMigrationsV1ToV9.MIGRATION_1_2`, …) preservando a API histórica que os testes de migração usam — zero mudança em testes e no `create()`/`addMigrations`. `MeuCoachDatabase.kt`: 957 → **187 linhas** (declaração Room + DAOs + delegações + builder). Schemas exportados (`schemas/*.json`) **byte-idênticos** no git — prova de que nada de schema mudou. Um tropeço de script no meio do caminho (caminhada do KDoc parava antes do `/**`) foi detectado pela compilação, corrigido e rerodado do original restaurado.

**T-17 concluída (5/5 fatias, 18/12/2026):** critério de saída cumprido — pureza de `core:model|domain|coach-contract` travada por teste com prova negativa; baselines do detekt só decrescem (app 34, domain 43, data 13, intocados em todas as fatias); nenhum arquivo crítico acima de 2.500 linhas (`TodayScreen` 2.476, `WeeklyPlanGenerator` 2.027, `CoachViewModel` 1.480, proxy `Main.kt` 920, `MeuCoachDatabase` 187 + migrações ≤346/arquivo); `check`/Kover dos módulos tocados verdes em cada fatia, goldens sem drift nas duas extrações de UI.

**Verificação:** `:core:data:check` verde (cadeia completa de migrações 1→28 no `MeuCoachDatabaseMigrationTest` + detekt) com schemas exportados inalterados; `:core:domain:test` com o teste de arquitetura forçado via `cleanTest`; `:app:compileDebugKotlin` verde; `spotlessCheck` verde; `check_docs` OK (4.595).

## Sessão 2026-12-18 — T-17 fatia 1 (reauditoria): teste de arquitetura + baseline só decresce

**Objetivo:** abrir a T-17 pela fatia de menor risco — travar a pureza dos módulos `core` e a regra "baseline do detekt só decresce" **antes** das extrações dos hotspots (uma tarefa pequena por sessão, como combinado).

**Concluído:** novo `CoreArchitectureTest` em `:core:domain` (2 testes, sem dependência nova — só stdlib `java.io` + AssertJ já presente): (1) pureza — varre `src/main` de `core:model`, `core:domain` e `core:coach-contract` e proíbe imports `android.*`, `androidx.compose.*`, `androidx.room.*`, `androidx.hilt.*`, `dagger.*`, `javax.inject.*`, `io.ktor.*`, `okhttp3.*` (AGENTS §3.1), com arquivo:linha na falha e guarda anti-vacuidade (módulo vazio falha); (2) baseline — teto por arquivo igual à contagem atual de entradas `<ID>`: `app` 34, `core:domain` 43, `core:data` 13 (total 90; `ManuallySuppressedIssues` vazio nos três). A raiz do repo é descoberta subindo de `user.dir` até `settings.gradle.kts`+`core/domain`, então roda igual no CI e local. **Prova negativa executada nos dois testes:** import `android.util.Log` injetado no domínio derruba o build (nem compila — pureza também pelo classpath) e uma `<ID>` fake no baseline do domínio falha com `[detekt baseline growth] … has 44 baseline entries, ceiling is 43`; mutações revertidas, verde de novo. `TESTING.md`: evidência para **4.595** `@Test` (domain 1.720). Restam da T-17: decompor o `TodayScreen` (3.398 linhas, único acima do teto de 2.500 do critério de saída), fases do `WeeklyPlanGenerator` (2.362) e split de migrações do `MeuCoachDatabase` (957, 27 migrações) — uma extração por sessão, com os 181 goldens como rede.

**Verificação:** prova negativa dos dois testes (acima); `:core:domain:check` verde (testes + detekt + koverVerify); `python3 tools/check_docs.py` OK (4.595); `spotlessCheck` verde.

## Sessão 2026-12-18 — T-13 (reauditoria): decisão R-LVL-01 — esforços contam como dose, sem filtro de modalidade

**Objetivo:** executar a T-13 (decidir se `LevelGraduationEngine.validEfforts` deve filtrar esteira) com a decisão do usuário.

**Decisão (usuário, 18/12/2026): não filtrar.** Os 3 esforços sustentados de 20–35 min com FC são critério de **dose** (duração+FC; o pace nem entra no filtro) e dose conta igual em qualquer modalidade (`R-MOD-01`) — mesma lógica do longão real de 60/90 min, que já conta qualquer modalidade. A restrição a `OUTDOOR` permanece onde pertence: na estimativa de pace/LTHR da calibração Tier B (`R-CAL-02`), critério separado que a graduação não tira dos esforços. **Sem mudança de comportamento, motor ou schema** — a tarefa explicita e trava a decisão que estava aberta desde a F4 do ADR 0085 (pendência registrada em 11/12).

**Concluído:** teste nomeado por regra `R-LVL-01 treadmill efforts count as dose` em `LevelGraduationEngineTest` (factory `effort()` ganha `modality`, default `UNKNOWN` preservado; o caso usa calibração Tier A + 3 esforços de esteira e exige `SuggestUpgrade` citando `R-LVL-01`); KDoc do motor e de `LevelGraduationInput` alinhados (a lista é a mesma do Tier B, o filtro não — com aviso para não "corrigir" `validEfforts` para OUTDOOR); `SPORTS_SCIENCE` revisão **1.32** (cabeçalho + §8.12 + linha `R-LVL-01` do §14 com a cláusula de dose). Impacto conferido antes da pergunta: em produção a lista já chega sem filtro (`recentEffortActivities` não olha modalidade) e a diferença prática só apareceria com Tier A + esforços só de esteira; goldens intactos (nenhum muda), `ENGINE_VERSION`/`inputsHash` intocados. Bônus de higiene: o gate `tools/check_docs.py` pegou o total de `@Test` defasado desde a T-12 — `TESTING.md` atualizado para **4.593** (app 2.379, domain 1.718).

**Verificação:** `LevelGraduationEngineTest` + `ExplanationCatalogTest` verdes; suíte `:core:domain:test` completa verde; `python3 tools/check_docs.py` OK (Room v28, weekly-plan-v15, 4593 @Test); `spotlessCheck` verde.

## Sessão 2026-12-18 — T-12 (reauditoria): higiene menor de código/tooling

**Objetivo:** executar a T-12 (eliminar os `!!` guardados, tratar o lint trivial do `:app` e identificar a fonte do aviso "incompatible with Gradle 10").

**Concluído:** (1) **0 `!!` em produção** — `ActivityTrendsCalculator` troca `filter`+`!!`×2 por `mapNotNull` com elvis (mesma ordem/resultado); `WeekDayPreferenceSheet.longPreviewLine` reordenado para o smart cast resolver o ramo `selected == null` (os 4 casos de nulidade idênticos ao anterior). Dois testes mínimos novos nos ramos antes sem cobertura: `omits pace points without pace` (espelho do teste de HR nula já existente) e `preview falls back to the app choice when nothing is selected` (cobre o ramo do ex-`current!!` e o ambos-nulos). (2) **Lint `:app` 209 → 131 warnings (0 erros)**: `LogNotTimber` (71) suprimido em `app/lint.xml` com **política registrada no arquivo** — `android.util.Log` é aceitável: app local-first sem analytics/crash-reporting, nenhum log sai do aparelho, mensagens só com erros tipados/contadores/hashes (sem payload de saúde/conversa); Timber seria dependência sem benefício; reavaliar na T-20 ou antes de log shipping. `ApplySharedPref` (2) **não** virou `apply()`: os dois `commit()` são durabilidade intencional e documentada nos stores (crash/kill do worker de import) — supressão pontual `@SuppressLint` nos `persist()` com a justificativa ao lado. `PluralsCandidate` (2): `tutorial_scene_1_week_meta` virou `<plurals>` (one/other) + `pluralStringResource` — hoje renderizava "1 treinos"; `checklist_a11y` suprimido pontual (`tools:ignore`) porque "passos" concorda com o total, fixo em 2 (`FirstRunChecklistState.total`) — falso positivo. `UseTomlInstead` (3) zerado movendo ML Kit GenAI 1.0.0 (debug-only) para o catálogo, mesmas versões — metadata de verificação intacta, `assembleDebug` verde. **Dívida registrada:** `UseKtx` (76, cosmético — sem campanha em massa), `NewerVersionAvailable`/`GradleDependency`/`AndroidGradlePluginVersion` (bumps com regeneração de metadata são tarefa própria), `ModifierParameter` (12)/`ComposableNaming` (3) e demais estilo. (3) **Gradle 10**: com `--warning-mode all --stacktrace` em `:app:help`, o único bloqueio é o plugin **detekt 1.23.8** (`DetektPlugin.apply:28` usa `ReportingExtension.file`, removido no Gradle 10). A correção está no detekt 2.x (novo id `dev.detekt`; tabela de compatibilidade consultada via Context7 ainda lista 2.0.0-alpha exigindo JDK 25, e o projeto fixa JDK 17) — migração major própria, não bump nesta higiene; comentário junto à versão no `libs.versions.toml`. Os demais avisos (`Configuration.setVisible`, removido só no Gradle 11) vêm de AGP 9.4.1/KSP/Kover/detekt e não bloqueiam o 10.

**Verificação:** `grep` de `!!` em `app/src/main` + `core/*/src/main` vazio; `ActivityTrendsCalculatorTest`, `WeekDayPreferenceSheetTest`, `TutorialScreenTest`, `TutorialCopyTest` verdes e `TutorialScreenshotTest` sem drift de golden (fixture usa plural); `lintDebug` regenerado: 209 → **131 warnings, 0 erros**; `assembleDebug` verde; `spotlessCheck` verde.

## Sessão 2026-12-17 — T-11 (reauditoria): drift documental corrigido + gate automático de docs

**Objetivo:** executar a T-11 (corrigir o drift da F-07 e automatizar a checagem).

**Concluído:** `ARCHITECTURE.md` (diagrama `Room v25`→v28, `MeuCoachDatabase` v27→v28, "motor atual grava `weekly-plan-v9`"→v15); `DATA_MODEL.md` (ER sem `COACH_MESSAGE`/`COACH_SUMMARY`, com `CHAT_TURNS` — tabelas removidas na v21/ADR 0055 — e motor v15 nos dois pontos); `SPORTS_SCIENCE.md` (§6.2: inclinação declarada é registrada em `inclinePercent` na v28, parsers não capturam de arquivo, F2–F4 implementadas; §8.9: entrada autorreportada era a do MVP, clima automático P2-07b já implementado logo abaixo no mesmo item); `TESTING.md` (bloco "Evidência atual" consolidado: 4.590 `@Test` no escopo canônico app/test+core+proxy + 2 instrumentados, com os totais de 05/12 marcados como históricos); `ROADMAP.md` (eval de 30 cenários marcado concluído com a validação no aparelho virando item próprio aberto — os outros `[ ]` foram conferidos um a um e são pendências reais: P1-12, piloto, widget, logo etc.). Novo `tools/check_docs.py` (stdlib) no job `verify`: schema/motor contra as constantes (`MeuCoachDatabase.VERSION`, `WeeklyPlanGenerator.ENGINE_VERSION`), ER sem entidades removidas e com `CHAT_TURNS`, total `@Test` presente no `TESTING.md` e links locais de `README.md`+docs de topo resolvendo.

**Verificação:** `python3 tools/check_docs.py` verde (`Room v28, weekly-plan-v15, 4590 @Test`); prova negativa executada — trocar o diagrama para `Room v25` derruba o gate com a mensagem certa e restaurar volta ao verde; YAML do workflow parseado; `spotlessCheck` verde.

## Sessão 2026-12-17 — T-10 (reauditoria): supply chain (verification, SHA pinning, Dependabot, CodeQL, shellcheck, Netty)

**Objetivo:** executar a T-10 (supply chain/CI hardening da reauditoria).

**Concluído:** (1) **Actions pinadas por SHA** em todos os jobs (`checkout`, `setup-java`, `setup-gradle`, `setup-android`, `upload-artifact` — SHAs dos commits das tags atuais via `ls-remote` com deref de tag anotada, comentário `# vX` preservado; bumps passam pelo Dependabot no diretório `github-actions`). (2) **Dependency verification SHA-256**: `gradle/verification-metadata.xml` com 927 componentes cobrindo compilação, testes, lint, detekt, kover e o `detachedConfiguration` do Spotless — este só resolve na execução da task, então a metadata dele foi gerada isolada (sem arquivo presente) e **mesclada** à principal (46 componentes novos); build separado do proxy tem a sua (137). Builds forçados (`lintDebug+detekt+kover+spotless`, assemble+teste, `cleanTest` do proxy) verdes com verificação ativa. (3) **Dependabot** semanal: Gradle raiz (grupos Kotlin/AGP e AndroidX), Gradle do proxy, GitHub Actions; regra documentada no arquivo: PR que muda versão regenera a metadata no mesmo PR. (4) **CodeQL** `java-kotlin` em workflow próprio pinado, build manual espelhando o setup de SDK do CI. (5) **Shellcheck**: 2 achados reais no `install.sh` corrigidos (SC2337: pipe com `grep -q` sob `pipefail` virou here-string em `is_installed`; SC2086: impressão da lista de aparelhos via `while read`) — script limpo no shellcheck via container oficial + step no CI. (6) **Netty**: BOM pinada na 4.1.142.Final no proxy (última 4.1.x) — o scan Trivy da imagem caiu de **28 HIGH/CRITICAL para 12 HIGH**, todos de imagem-base (pebble/stdlib do Temurin e libc/passwd do Ubuntu 26.04; correção = bump de digest da base quando publicado, não da app).

**Não feito de propósito:** step Trivy no CI (não adicionei action sem SHA verificável — `ls-remote` do trivy-action exigiu credencial aqui; o scan segue executável localmente e o resultado desta sessão está acima) e secret-scanning do GitHub, que é setting do repositório (usuário habilita em Settings → Security; nenhum arquivo de workflow o substitui).

**Verificação:** YAMLs parseados (3 jobs + CodeQL + Dependabot), suíte do proxy verde com Netty novo (67 testes), builds root/proxy verdes com verification ativa, shellcheck limpo, Spotless verde.

## Sessão 2026-12-17 — T-09 (reauditoria): androidTest de fumaça no managed device

**Objetivo:** executar a T-09 — primeiro `androidTest` do projeto (eram 0 arquivos).

**Concluído:** dependências instrumentadas (`androidx.test.ext:junit`, `core`, Compose UI test JUnit4 via BOM; manifest de teste já existia em debug), managed device `pixel6api35` (Pixel 6/API 35/google, `testedAbi = "x86_64"` explícito contra o default que muda no AGP 10) e dois testes de smoke: `LaunchSmokeTest` sobe o `MainActivity` real (grafo Hilt+Room) e espera o onboarding (`onboarding-list`) via `waitUntil`; `RealRoomExportTest` faz save de perfil+corrida importada, export e delete no Room/SQLite **reais** do emulador (a suíte JVM usa o shadow do Robolectric). Job `instrumented` no CI com a flag `swiftshader_indirect` que a doc do Android exige para runners sem GPU, com upload dos relatórios. `TESTING.md` atualizado (pirâmide e §3 não dizem mais "0 hoje"/"não existe"). Escopo honesto do smoke: import via SAF, concluir sessão pela UI e Health Connect real ficam fora — exigem perfil semeado/arquivos no device e seguem no roteiro manual do P1-12 (adiado).

**Verificação:** `:app:assembleDebugAndroidTest` compila; `./gradlew :app:pixel6api35DebugAndroidTest` **BUILD SUCCESSFUL em 2m10s, 2/2 testes** no XML de resultados (`outputs/androidTest-results/managedDevice/debug/pixel6api35/`). A execução do job no GitHub Actions em si é não verificável daqui (sem acesso ao runner) — a configuração segue a doc oficial de managed devices.

## Sessão 2026-12-17 — T-08 (reauditoria): export inclui Começo e estado local (aditivo)

**Objetivo:** executar a T-08 — o export JSON cobrir o que o reset apaga (R-04 da reauditoria): `StartToRunStore` e demais preferências DataStore/SharedPreferences fora do Room.

**Concluído:** `UserDataRepository.exportJson` ganha o parâmetro opcional `localState: JSONObject?` (mesmo precedente do `firstRun`): com ele, o JSON ganha o bloco; sem ele, o shape legado é intocado (teste explícito dos dois lados). O `DataManagementViewModel` monta o bloco dos stores que já injeta via Hilt — `StartToRunStore.state.first()` (estágio, semana, início, triagem+versão, formatura), `CoachConsentStore` (estado + novo `consentVersion()`), `WeatherOptInStore.isEnabled()` e `TutorialStore` (intro feita/versão). Mapa de cobertura conferido: tema segue o sistema (não há preferência), cidade do clima já está no perfil exportado, token do proxy é `BuildConfig` e nunca preferência salva — nada secreto entra no bloco. Restore continua fora (D10), mas export e reset agora têm a mesma cobertura de estado. `DATA_MODEL.md` (parágrafo do estado atual do export) e `PRIVACY.md` (§1) atualizados.

**Verificação:** `UserDataRepositoryTest` (bloco presente/ausente) e `DataManagementViewModelTest` (Começo iniciado com triagem positiva + consentimento concedido + clima ligado + tutorial feito, lidos de volta do arquivo exportado) verdes; compilação Hilt completa verde.

## Sessão 2026-12-17 — T-07 (reauditoria): higiene de esperas nos testes (inventário + política)

**Objetivo:** executar a T-07 — inventariar `runBlocking`/`delay`/`Thread.sleep`, migrar onde há ganho de determinismo e justificar o resto.

**Inventário inicial:** `delay(` em `app/src/test` = 43 ocorrências (CoachViewModelTest 31, Reminder 3, CoachSourceReactivity 3, LiteRt 2, TodayPrescriptionSync 2, ArtPhoto 1, CoachProgressSource 1) + `Thread.sleep` direto em 4 telas de screenshot; `runBlocking` em 83 arquivos (60 app + 23 data) + 3 no proxy.

**Concluído:** (1) screenshots — `Thread.sleep(300/500)` removidos dos `settle()` de Trends/TrendsFull/WeeklyReview/HealthMetrics (a casa da espera real é o `ScreenshotStability`, que amostra quadros até a pintura estabilizar) e o único `captureRoboImage` direto restante (Trends) virou `captureStableScreenshot`; as 4 classes verificam verdes **com os goldens atuais**. (2) `CoachViewModelTest` — 24 polls de `StateFlow.value` viraram `first{}`/`filterIsInstance().first{}`/`filterNotNull().first()` (incl. todos os helpers `await*`); um assert pós-`Ready` precisou de poll bounded porque `CoachNewRunStore.markAnalyzed` é `SharedPreferences.apply()` (o `first{}` retorna na emissão, antes da escrita assíncrona pousar no shadow). (3) `TodayPrescriptionSyncTest.awaitPrescription` virou `observeLatest().filterNotNull().first(predicate)`; `CoachProgressSourceTest` troca o poll de lista por `CompletableDeferred` na primeira emissão. (4) Política registrada em `TESTING.md` §2 ("Tempo, corrotinas e esperas nos testes"): `runBlocking`+`Unconfined` seguem para testes com Room (tempo virtual recriaria o flake da T-06 — decisão fundamentada, não inércia), `runTest` para lógica pura, proibidos `Thread.sleep` em lógica de teste e polling de `StateFlow.value`, dispatcher fresco por teste. Residuais (13 `delay`): contadores de fake API, `dao.getAll()` pós-revoke, arquivo em disco, shadow de notificação, helpers sobre listas-snapshot, latência simulada do fake LiteRT e os sleeps **do lado do servidor** fake do proxy onde a latência é o objeto sob teste.

**Verificação:** classes tocadas verdes (CoachViewModel/ProgressSource/PrescriptionSync + 4 de screenshot); suíte `:app` completa fresca verde em **2m08s** (sem regressão sobre 2m13–2m36 da T-06); `spotlessCheck` verde.

## Sessão 2026-12-17 — T-06 (reauditoria): flake do TodayViewModelPersistTest corrigido na raiz

**Objetivo:** executar a T-06 (eliminar o flake recorrente `upgrades a stale stored week on opening`).

**Diagnóstico:** três mecanismos distintos, nenhum deles o timeout em si — (1) um único `UnconfinedTestDispatcher`/scheduler para a classe inteira: o `advanceTimeBy(DATA_GATE_TIMEOUT_MS)` de um teste avançava o relógio virtual compartilhado e tarefas pendentes (timeouts do gate) vazavam para os testes seguintes, somado à corrida de `Dispatchers.Main` no reset do Robolectric; (2) espera por polling com `delay(20)` sobre o banco; (3) sleeps fixos de `delay(200)` nos dois testes de bloqueio por data de prova, que não provavam que a troca assíncrona tinha rodado.

**Decisão (desvio da letra da tarefa, registrado):** não converter o arquivo para `runTest`/tempo virtual. O Room executa queries em threads reais; com tempo virtual, os `withTimeout(10_000/30_000)` em volta de `uiState.first{}` seriam adiantados pelo scheduler antes da emissão real e o flake **pioraria**. `runBlocking`+`Unconfined` ficam; corrige-se determinismo, não o relógio.

**Concluído:** dispatcher fresco por teste (`lateinit` atribuído no `@Before`, tipo `TestDispatcher` — no coroutines-test 1.10 `UnconfinedTestDispatcher` é factory, não classe); polling substituído por `plans.observeWeek(weekStart).first{...}` (evento, não relógio); `TodayViewModel.swapSession` retorna o `Job` da troca (handle ignorado pela UI) e os testes de bloqueio aguardam `join()` dentro de `withTimeout` — prova real de que a troca rodou e foi bloqueada. Zero `delay` no arquivo.

**Verificação:** classe 31/31; caso do flake **10/10** em execuções isoladas; suíte `:app:testDebugUnitTest` completa e fresca (`cleanTest`+`--no-build-cache`) verde **3× consecutivas** (2m13s/2m33s/2m36s, exit 0); `spotlessCheck` verde (após `spotlessApply` restrito ao arquivo tocado).

## Sessão 2026-12-17 — T-05 (reauditoria): proxy no CI, imagem pinada por digest e non-root

**Objetivo:** executar a T-05 (testes/imagem do proxy no CI, digest, non-root). Contexto: o build Gradle do proxy era separado e invisível ao CI; Dockerfile usava tags mutáveis e rodava como root.

**Concluído:** job `proxy` em `.github/workflows/ci.yml` (`./gradlew -p infra/coach-proxy test` + `docker build` com contexto na raiz, sem push/segredos); bases pinadas por digest (`gradle:9.8.2-jdk17@sha256:55af4a…`, `eclipse-temurin:17-jre@sha256:7b3f93…` — digests do índice multi-arch obtidos via `buildx imagetools`, bump futuro é ato deliberado tag+digest); usuário de sistema `app` (uid 999), `USER app`, `/app/data` pré-criado e owned para o volume nomeado do estado de budget herdar escrita.

**Verificação:** imagem construída localmente (1m03), container sobe com envs dummy: `/health` 200, `docker exec id` → `uid=999(app)`, escrita em `/app/data` OK (container/imagem removidos após o teste). YAML do workflow parseado (jobs `verify`+`proxy`). Scan Trivy local (HIGH/CRITICAL): **28 achados** — Netty transitiva do Ktor 3.1.2 (codec-http/http2/handler, 1 CRITICAL), `pebble`/stdlib da base Temurin e pacotes Ubuntu 26.04. Sem gate bloqueante no CI por ora: corrigir exige bump de Ktor/Netty (tarefa própria, acoplada à T-10 de supply chain); registrar e não mascarar.

## Sessão 2026-12-17 — T-04 (reauditoria): budget persistente, alerta e health com probe

**Objetivo:** executar a T-04 (budget persistente/alertável + `/health` de upstream). Contexto: `CoachBudgetTracker` em memória (resetava no restart/redeploy) e `/health` sem nenhuma checagem.

**Concluído:** tracker persiste `{month, spentUsd, warned80, warned100}` em `COACH_BUDGET_STATE_FILE` (escrita temporária + move atômico; arquivo de outro mês é ignorado; corrompido recomeça do zero com log, sem derrubar o proxy); cruzamentos de 80%/100% disparam uma vez por mês também via `onAlert` → webhook `COACH_BUDGET_ALERT_WEBHOOK_URL` (POST `{"text": ...}`, thread daemon, nenhum payload de conversa); bloqueio opt-in `COACH_BUDGET_BLOCKING=true` responde `503 budget_exhausted` (default desligado preserva a política never-block documentada). `/health`: corpo lista a cadeia configurada (formato inicial `ok upstreams=...` mantido) e só sonda upstream (GET com deadline de 2s, qualquer resposta HTTP = alcançável) quando `?probe=true` — healthcheck do Docker segue raso e não oscila com outage de terceiro; nada de gasto/segredo no endpoint público. Compose: envs novas + volume `coach-budget-data:/app/data`. Detalhe de compatibilidade: o relógio `now` continua **último** parâmetro do construtor — um teste existente passava o relógio como trailing lambda e a reordenação inicial quebrou esse teste (`DeepSeekProxyTest`), corrigida restaurando a ordem.

**Verificação:** `CoachBudgetTrackerTest` (alerta único 80/100, persistência entre instâncias sem re-disparar, virada de mês, arquivo corrompido, `healthReport` degradado/probe) — suíte do proxy **67/67** verde; smoke com estado semeado estourado + `BLOCKING=true`: `/health` OK, `?probe=true` → `reachable=true`, requisição autorizada → `503 budget_exhausted` sem chamar upstream.

## Sessão 2026-12-17 — T-03 (reauditoria): proxy com teto de corpo e rate limit

**Objetivo:** executar a T-03 (limite de corpo + rate limit no proxy). Contexto: `receiveText()` sem limite lia o corpo inteiro em memória; nenhum rate limit existia. O plugin `RateLimit` documentado é do Ktor 3.2 — o artefato 3.1.2 em uso não o traz (conferido no jar) — então a implementação é código próprio testável, sem dependência nova.

**Concluído:** `RequestLimits.kt` — `readTextWithLimit` em streaming via `ByteReadChannel.readAvailable` (desiste ao estourar o teto, conta bytes, nunca bufferiza payload oversized) e `RateLimiter` token-bucket por chave com relógio injetável/`Retry-After`. Handler: autenticação → rate limit por IP (primeiro hop do `X-Forwarded-For` atrás do Traefik, senão `remoteHost`) → pré-checagem de `Content-Length` → leitura limitada; respostas `429 too_many_requests`/`413 payload_too_large` sem payload em log. Envs novas com defaults (256 KB; 30 req/60 s) documentadas no `.env.example` e no compose.

**Verificação:** `ProxyRequestLimitsTest` (burst+refill, chaves independentes, retry-after, configuração inválida, corpo no limite/1 byte acima/vazio, contagem em bytes UTF-8) — suíte do proxy **62/62** verde; smoke subindo o processo com limites reduzidos: `/health` 200, sem token 401, corpo de 200 B com teto de 64 B → 413 (×2), terceira requisição → `429` com `Retry-After: 30`.

## Sessão 2026-12-17 — T-02 (reauditoria): proxy exige token mínimo de 32 caracteres

**Objetivo:** executar a T-02 de `docs/TAREFAS_REAUDITORIA_2026-12-17.md` (fail-fast de autenticação do proxy).

**Correção de registro:** a reauditoria afirmou que token vazio seria fail-open; conferindo o código, já havia `require(proxyToken.isNotBlank())` em `Main.kt` desde `c90281f8` (18/11/2026). O texto do R-06 foi corrigido no relatório. O resíduo real era: token curto aceito, comparação comum (`!=`) e guarda sem teste.

**Concluído:** `requireProxyToken` (mínimo de 32 caracteres, mensagem orientando `openssl rand -hex 32`) e `isAuthorized` com `MessageDigest.isEqual` extraídos no topo de `Main.kt` e usados no lugar do `require` inline e da comparação direta; `ProxyAuthTest` novo (vazio/branco rejeita, <32 rejeita, ≥32 aceita, autorização exige igualdade exata); `.env.example` com a instrução de geração/tamanho. Nenhum valor de segredo tocado.

**Verificação:** `infra/coach-proxy test` verde — **57 testes** (53+4), 0 falhas; smoke real subindo o processo: sem token → `IllegalArgumentException: COACH_PROXY_TOKEN required`; com token curto → `...must be at least 32 characters...`; `spotlessCheck` verde. O usuário confirmou em 17/12/2026 que o token de produção tem bem mais de 32 caracteres — nenhuma rotação necessária antes do próximo deploy.

## Sessão 2026-12-17 — T-01 (reauditoria): gate Roborazzi completo verde

**Objetivo:** executar a tarefa T-01 de `docs/TAREFAS_REAUDITORIA_2026-12-17.md` — zerar o gate de screenshots que estava vermelho no snapshot `f4e3c8a5` (16/181 falhas).

**Causa:** (1) goldens de Perfil/Detalhe da atividade/`CoachRunAnalysis` parados desde `ffef695d` (14/12), que mudou as telas sem atualizar nenhum PNG; (2) `today-load-header-narrow-200-*` parado desde a política de links UX-HOJE-10 (`e4fd601e`: "Ver tendências" neutro `textSecondary`, não mais lima); (3) `TodayLoadChartScreenshotTest` rolava até o cabeçalho "CARGA DA SEMANA" — a 200% o gráfico ficava abaixo da dobra e o Roborazzi lançava `IllegalStateException` ao capturar nó fora da raiz renderizada; (4) `coachRunAnalysis200Dark` estourou heap só na suíte completa (isolado vira "changed" normal).

**Concluído:**
- Compares `_compare.png` revisados um a um antes de regenerar: diferenças são as mudanças intencionais já commitadas (Perfil: deslocamento de layout sem mudança de conteúdo; Detalhe: rótulo/nota "Tempo total" do Começo; análise: seções colapsadas atrás de "Ver detalhes"; carga: link neutro da UX-HOJE-10).
- 14 goldens regenerados com `recordRoborazziDebug` **filtrado por classe** (6 Profile, 3 ActivityDetail, 3 CoachRunAnalysis, 2 TodayLoad header). Nenhum golden de tela que passava foi tocado.
- `TodayLoadChartScreenshotTest`: rolagem agora mira o próprio `today-load-chart` (com comentário do porquê); os 4 goldens passam **inalterados**.

**Verificação:** `verifyRoborazziDebug --tests "*ScreenshotTest*"` completo verde em **3 execuções forçadas** (`cleanTestDebugUnitTest` + `--no-build-cache`, 1m28–1m34 cada, 181/181, sem OOM); suíte lógica `:app:testDebugUnitTest` completa verde (2m30s, fresca); `spotlessCheck` verde. Diff: 1 arquivo de teste + 14 PNGs; nenhum código de produção alterado.

## Sessão 2026-12-16 — UX-HOJE-21: override de esteira contextual no card do treino

**Objetivo:** tirar o “Vou correr na esteira” solto no topo da Hoje (sem contexto, afordância de texto e antes do treino) e transformá-lo em um controle explícito junto dos alvos que altera, mantendo a decisão do ADR 0080.

### Concluído

- **Card de clima só contexto:** `TodayWeatherCard` perdeu `heatOverrideAvailable`/`heatOverridden`/`onTreadmillOverride`; nenhum controle de treino vive mais sob o clima.
- **Switch no card “Treino de hoje”:** novo `TreadmillHeatToggle` depois do bloco POR QUÊ, separado por `McDivider`, com `Role.Switch`, `toggleable` + semântica mesclada, alvo ≥ 48 dp e switch em lima/ink. Rótulo “Correr na esteira hoje”; legenda desligada “Calor previsto às 18h: o ajuste de calor será aplicado ao treino de hoje. Ative se for correr na esteira.” (hora vem da previsão; fallback sem hora omite “às …”); legenda ligada “Ajuste de calor da previsão não aplicado ao treino de hoje. Seu check-in continua valendo.” O card passa a expor `today-workout-card` para a regressão de ancestralidade.
- **Estados:** o controle só aparece com `treadmillHeatOverrideAvailable` e dia não concluído/encerrado; ligado/desligado usa o mesmo callback do `TodayViewModel`, que já recalcula a prescrição sem `R-PLAN-07` da previsão e mantém o check-in como autoridade. Nenhuma mudança de domínio, schema, motor, store ou payload do Coach.
- **Testes:** `TodayWeatherCardTest` agora fixa que o card de clima não hospeda o switch; novo `TodayTreadmillHeatToggleTest` cobre posição/ancestralidade dentro de `today-workout-card` após `today-why-open`, estado desligado/ligado, copy e callbacks, alvo de 48 dp, ocultação em dia `DONE`/`CLOSED` e fallback sem hora; `TodayScreenshotTest` ganhou 3 goldens (`today-treadmill-heat-off-dark`, `today-treadmill-heat-on-light`, `today-treadmill-heat-off-narrow-200-dark`).
- **Docs:** `DESIGN_SYSTEM` 2.11 (§11 UX-HOJE-21), ADR 0080 (status + §2.3), `GLOSSARY`, `ARCHITECTURE` (calor previsto), `TESTING` 1.51, `ROADMAP` 1.145 e esta entrada.

### Verificação

- `./gradlew :app:testDebugUnitTest --tests '*TodayWeatherCardTest' --tests '*TodayTreadmillHeatToggleTest'` verde.
- `./gradlew :app:verifyRoborazziDebug --tests '*TodayScreenshotTest'` verde (novos goldens e existentes sem drift).
- `./gradlew check --no-parallel` verde na segunda rodada; a primeira teve timeout isolado preexistente em `TodayViewModelPersistTest > upgrades a stale stored week on opening`, que passou isolado e no `check` seguinte (mesmo flake registrado em 15/12).
- `./gradlew :app:assembleDebug spotlessCheck --no-parallel` verde; detekt, lint e Kover verdes no `check`.

### Pendente

- Validação no aparelho: conferir o switch “Correr na esteira hoje” desligado/ligado, mudança dos alvos ao ligar, legenda, ocultação em dia concluído, 200% e TalkBack.

## Sessão 2026-12-15 — Movimento manual preservado em calibração e replanejamentos (`R-PLAN-13`)

**Objetivo:** fazer o dia escolhido pelo usuário valer no sistema inteiro: se ele moveu um treino, uma calibração/perfil ou outro replanejamento não pode remover nem devolver a sessão à rotina.

### Causa

- Após a recalibração de 15/12 (LTHR 185→163, ritmo de limiar 376→396 s/km, VDOT 30,83→28,87), o T4 `PROFILE_CHANGED` regenerou o futuro e o diff mostrava **“Sai — Qua — Rodagem · 20 min”**, removendo exatamente a sessão que o usuário havia movido de terça para quarta (fora da rotina), além de atualizar a FC de Qui/Sáb.
- O `PlanReplanner` preservava apenas hoje/passado/`DONE`/`CLOSED`; sessões futuras com `R-PLAN-13` eram substituídas pelo gerador, que só conhece a disponibilidade oficial. A validação de disponibilidade também só liberava a data fora da rotina durante o próprio `SessionMove`.

> **Errata (19/12/2026, T-31/F-08) — par LTHR/pace/VDOT da recalibração de 15/12:** o histórico acima é preservado como escrito, mas os números estavam errados. O banco e o snapshot da revisão registram **LTHR 164, pace de limiar 376 s/km e VDOT 30,831796**: o par 164/376 já existia em 02/12, houve interlúdio de LTHR 185/376 entre 06/12 e 15/12 e em 15/12 o perfil voltou a 164/376. Os valores corretos são **164/376/30,83** — não 163/396/28,87.

### Concluído

- **Domínio (`PlanReplanner`):** no caminho não-move, sessões futuras `PLANNED` com `R-PLAN-13` são preservadas na data de destino (tipo, título, duração, estrutura e rationale), com alvos recalculados via `PrescriptionPolicy.targets` para o perfil efetivo (FC/ritmo/distância, incluindo `RACE_PACE` quando aplicável). A data preservada sai do conjunto gerado; `availabilityFailure` libera destinos fora da rotina com `R-PLAN-13`; com disponibilidade inalterada, dias de disponibilidade sem sessão no plano vigente (origem esvaziada do movimento) não são repovoados. `candidate.ruleIds`/`suggestion.ruleIds` mantêm `R-PLAN-13` (e `R-PLAN-09` em T4).
- **Efeito no card de Perfil:** a sugestão de recalibração continua legítima e passa a propor **“Muda”** na quarta movida com a nova FC (junto de Qui/Sáb), em vez de “Sai”; o plano só muda após confirmação explícita.
- **Testes:** `PlanReplannerTest` cobre move para fora da rotina + T4 com preservação da data, alvos novos, `R-PLAN-13` em candidato/sugestão e origem sem novo treino; `EvaluateReplanTest` confirma que o diff de calibração mantém o dia movido como “Muda” (não “Sai”) e preserva `R-PLAN-13`/`R-PLAN-09`.
- **Docs:** ADR 0083, `ARCHITECTURE` §6.4, `TESTING`, `ROADMAP` e esta entrada.

### Verificação

- `./gradlew check --no-parallel`, `./gradlew :app:assembleDebug` e `./gradlew spotlessCheck` verdes; APK novo instalado no S24U preservando dados e card de Perfil conferido sem “Sai Qua”.

## Sessão 2026-12-15 — Limpeza do repositório

**Objetivo:** enxugar arquivos, documentos e artefatos sem uso, preservando decisões e rastreabilidade.

### Concluído

- **Documentos:** 16 arquivos removidos (prompts de sessão já executados, handoffs concluídos, roteiro antigo de teste manual, PRD de UI/UX concluído e auditoria superada); 36 documentos históricos movidos para `docs/archive/` com links atualizados e `docs/archive/README.md` explicando que não são fonte de verdade vigente.
- **`docs/DECISIONS.md` v2.22:** índice completado com os ADRs 0063, 0064, 0073, 0074 e 0083 (arquivos já existentes) e reordenado (0084 antes de 0085); nenhuma decisão reescrita.
- **`docs/PROGRESS.md`:** mantidas as 106 sessões de dezembro/2026; 12.551 linhas de outubro–novembro removidas do arquivo (histórico preservado no Git).
- **README/AGENTS:** status do README atualizado (Room v28, Detekt ativo, resumo do estado atual, links para Privacidade/Piloto/Arquivo); AGENTS deixou de apontar para handoff removido.
- **Design/fixtures:** removidos ícones e prompts antigos em `design/` (~1,2 MB) e fixtures sem uso (`fixtures/coach-eval/`, `fixtures/csv/daily-metrics.csv`); mantidos os ícones mestres/referenciados, tokens e todas as fixtures exercitadas por testes. `fixtures/private/` (backup real de 18/11, 1,3 MB) não foi tocado.
- **Build local:** diretórios gerados/ignorados limpos após a verificação (`.gradle`, `.kotlin`, `build/`, `*/build`, `infra/coach-proxy/build`), liberando ~1,8 GB (repo local: 2,0 GB → 202 MB). Nenhum dado real no diff.

### Verificação

- `./gradlew check spotlessCheck :app:assembleDebug` verde; links Markdown do repositório sem destinos quebrados.

## Sessão 2026-12-15 — Upgrade fantasma em semana movida (`R-PLAN-13`)

**Objetivo:** explicar e corrigir o card “AJUSTE DA SEMANA — Nova versão do treino disponível” que aparecia no S24U numa semana em que o usuário havia movido um treino e o gerador persistido estava em `weekly-plan-v14` enquanto o app já rodava `weekly-plan-v15`.

### Causa

- A semana `2026-12-14` foi criada em `weekly-plan-v14`; depois de a Fase A subir o motor para `weekly-plan-v15`, o usuário moveu um treino em 14/12 e a semana passou a carregar `R-PLAN-13` (revisão registrada com v15, mas `weekly_plans.generatorVersion` permaneceu v14, por design do caminho `applyReplan`).
- `UpgradeWeekOnOpening` já congelava o auto-upgrade de semana com `R-PLAN-13`, mas `ReplanController.refresh()` chamava `PlanReplanner` em modo automático e `engineUpgradeTriggered` continuava comparando v14×v15, exibindo o card automático. A sugestão ainda propunha remover a sessão movida para quarta.

### Concluído

- **Domínio (`PlanReplanner`):** `R-PLAN-13` no plano vigente agora congela também a avaliação automática: sem `USER_REQUEST`/intent explícito, `engineUpgradeTriggered` e `dataReadyTriggered` não disparam; desvios independentes continuam avaliados sem a causa congelada. Pedido explícito (`Replanejar semana`) continua podendo oferecer o upgrade, coerente com ADR 0083/0086.
- **Sem mudança de UI, schema, regra fisiológica ou versão de motor:** o card deixa de ser gerado automaticamente; a semana movida permanece intacta até o usuário pedir replanejamento explícito.
- **Testes:** `PlanReplannerTest` (automático silencia `ENGINE_UPGRADE` e `DATA_READY` em semana movida; explícito ainda oferece os dois) e `ReplanViewModelTest` (semana movida com engine antiga não gera sugestão no `refresh()` e gera no `replanNow()`).
- **Docs:** ADR 0083, `ARCHITECTURE` §6.4, `TESTING`, `ROADMAP` e esta entrada.

### Verificação

- `./gradlew check --no-parallel`, `./gradlew :app:assembleDebug` e `./gradlew spotlessCheck` verdes; APK novo instalado no S24U preservando dados e card confirmado ausente.

## Sessão 2026-12-15 — UX-REPLAN-01: sugestão no mesmo sheet dos fluxos explícitos do Hoje

**Objetivo:** corrigir a perda de contexto ao tocar “Ver sugestão” em “Mudar de dia” (e nos demais pedidos explícitos do Hoje): o sheet fechava e o card de sugestão nascia abaixo do plano, fora do viewport.

### Concluído

- **Estado correlacionado:** `ReplanUiState.explicitResultId` avança só quando `replanSessionMove`, `replanDayPreferences` ou `replanNow` chegam a sugestão, `NoChange`/`Unavailable` ou recusa de pré-check; `refresh`/avaliação automática não altera o id. `ReplanController` publica recusas de pré-check e o `runEvaluation` bloqueado por applying/undoing por helper único.
- **Fluxo do Hoje (`TodayReplanFlow.kt`):** `TodayScreen` guarda tipo/origem/id-base/fase e mantém o sheet aberto: seleção → loading → revisão “Sugestão pronta” → aceite/recusa/“Escolher outro dia”; erro inline preserva a seleção; `onSelectionChanged` limpa o erro ao trocar o dia. O card inline do plano fica oculto enquanto o fluxo explícito é dono da sugestão; o resultado de um sheet fechado durante o loading vira snackbar “Sugestão pronta.” com “Ver” (ou a mensagem de recusa) e reabre a revisão sob demanda.
- **Sheets:** `MoveSessionSheet` e `WeekDayPreferenceSheet` recebem `ReplanFlowStep` (`Choosing`/`Loading`/`Review`/`Failed`), mostram “Gerando sugestão…” com `loading`, bloqueiam seleção/primária durante o pedido e trocam para `ReplanReviewPanel` (`ReplanFlow.kt`) reutilizando `ReplanSuggestionCard` sem o menu de supressão automática (`onSuppress = null`), com “Escolher outro dia” e heading/liveRegion. `ReplanRequestSheet` cobre “Replanejar semana” e a reabertura.
- **Confirmação acessível:** aceite fecha o sheet e mostra snackbar com a mensagem de sucesso do controller, na posição de rolagem atual; `ReplanMessageCard` e “Cancelar antecipação” continuam no plano. `DayPreferencePicker` ganhou `enabled` para travar chips durante o loading.
- **Copy de antecipação:** `ReplanSuggestionUi.anticipatesToday` troca a nota fixa “O treino de hoje não muda…” por “O dia de origem vira descanso. Sessões já feitas ficam intactas.” quando o destino é hoje (ADR 0086).
- **Testes:** `TodayReplanFlowTest` (9 cenários: revisão/aceite no sheet, “Escolher outro dia” preservando seleção, falha inline, stale, ajustar dias, replanejar semana + recusa, dismiss durante loading com “Ver”); novos casos em `MoveSessionSheetTest`, `WeekDayPreferenceSheetTest`, `TodayScreenTest`, `TodayReplanTest`, `ReplanViewModelTest` e `ReplanCopyTest`; `ContentVocabularyUiTest` cobre a nova copy; goldens `move-session-review-{dark,light}` criados; goldens existentes de `MoveSessionScreenshotTest`, `WeekDayPreferenceScreenshotTest`, `TodayScreenshotTest` e `ReplanScreenshotTest` verificados sem drift.
- **Docs:** `DESIGN_SYSTEM` 2.10 (§11 UX-REPLAN-01), `COMMUNICATION` §6.7, `ARCHITECTURE` §6.4, `TESTING`, `ROADMAP` e esta entrada.

### Verificação

- `./gradlew :app:testDebugUnitTest` focado (Hoje/replan/vocabulário) verde; `:app:verifyRoborazziDebug` focado (MoveSession/WeekDay/Today/Replan) verde; `./gradlew check` e `./gradlew :app:assembleDebug` verdes; `spotlessCheck` verde. Na primeira rodada do `check`, `TodayViewModelPersistTest > upgrades a stale stored week on opening` estourou timeout na suíte completa; passou isolado e no `check` seguinte, sem relação com esta fatia.

### Pendente

- Validação no aparelho: “Mudar de dia” → “Ver sugestão” → revisão no mesmo sheet → aplicar/“Agora não”/“Escolher outro dia”, erro inline, fechar durante loading e “Ver” no snackbar, “Ajustar dias” e “Replanejar semana”, 200% e TalkBack.

## Sessão 2026-12-14 — Copy de acelerações curtas: “rápido e solto”

**Objetivo:** trocar o cue “rápido e relaxado” das acelerações curtas por linguagem menos ambígua para o corredor brasileiro.

### Concluído

- **Domínio:** `WorkoutStructure` passa a gerar “Faça 6 × 20 s rápidos e soltos, sem tensão, com 1 min de recuperação após cada um.”; `SessionLibrary` atualiza a nota do bloco para “Rápido e solto, sem tensão; recuperação completa.”. Título “Acelerações curtas”, regras, evidências e estrutura inalterados.
- **Glossário:** blurb canônico de “Acelerações curtas” alinhado à nova copy.
- **Testes:** regressão em `WorkoutStructureTest` e `SessionLibraryTest` para o novo cue; fixture de `ContentVocabularyTest` atualizada. Sem mudança de comportamento, schema ou dados.

### Verificação

- `./gradlew check spotlessCheck` verde; `./gradlew :app:assembleDebug` verde. Nenhum dado real no diff.

### Próximo

1. Reinstalar no aparelho para o Coach local passar a usar a nova copy nas próximas respostas.

## Sessão 2026-12-14 — Coach Começo (ADR 0087, A7)

**Objetivo:** fazer o Coach entender o Começo desde a entrada no estágio, sem esperar a Fase B.

### Concluído

- **Contexto de estágio:** `CoachStageSource`/`CoachStageContext` leem o `StartToRunStore` (estágio, semana, formado; nunca a triagem) e alimentam `CoachNextContext`, progresso, briefing de apply, análise de corrida, prompts e revisão.
- **Contrato v4:** `CoachSystemPrompts.START_TO_RUN_APPENDIX` anexado por `explain/review/freeAnswer/runAnalysis/applyWorkout`; o payload leva `trainingStage`/`startToRunWeek` e o proxy/local escolhem o prompt certo. O apêndice sobrepõe “cite o longo e a qualidade” e proíbe pace/FC/calibração/80-20 como expectativa.
- **Fatos e copy:** `TRAINING_STAGE` fact; `CoachSessionAnswer`/`CoachNextLabels` falam caminhada-corrida, calor→caminhada e “Começo, sem plano”; `CoachProgressAnswer`/card escondem 80/20/VDOT; guards de carga/calibração somem no Começo.
- **Apply/análise:** referência de pace/FC suprimida no Começo; análise de corrida com `movingTimeSec == null` ou estágio Começo declara “tempo total” e omite pace/FC; `CoachApplyWorkoutPackBuilder`/`CoachRunAnalysisPackBuilder` incluem o fact de fase.
- **Testes:** `CoachStageContextTest`, casos Start em `CoachSessionAnswerTest`, `CoachProgressAnswerTest`, `CoachGuardsTest`, `CoachApplyWorkoutPackBuilderTest`, `CoachRunAnalysisPackBuilderTest`, `CoachPromptBuilderTest`, `CoachReviewPromptBuilderTest`, `CoachLocalPromptsTest`, `CoachNextSourceTest`, `RoomCoachTodayWorkoutSourceTest`, `CoachViewModelTest`, `CoachNextLabelsTest`, `CoachBubbleCardsTest`, `CoachRunAnalysisCardTest` e proxy `SystemPromptTest`.
- **Sem schema novo:** nenhuma coluna Room, `GUIDED` ou `runningSec`; a Fase B continua esperando o piloto.

### Pendente

- Publicar o APK e rodar o piloto de 4 semanas; o Coach já está alinhado ao Começo para esse uso.
- Fase B continua bloqueada pelo piloto e por nova decisão explícita.

### Verificação

- `./gradlew check` verde (testes, lint, detekt, Kover e `spotlessCheck`), `:app:assembleDebug` verde e APK debug regerado com o Coach Começo.

## Sessão 2026-12-14 — Fase A do Começo (ADR 0087)

**Objetivo:** implementar o piloto manual “Começo” para iniciante sem vestível, depois do aceite do ADR 0087.

### Concluído

- **Aceite e decisões:** ADR 0087 aceito nos 5 pontos; DataStore Preferences, triagem informativa sem bloqueio, calor só por self-report `HOT`, APK em Google Drive com keystore estável e copy de elapsed incluída na Fase A. `DECISIONS` 2.21 e prompt da Fase A corrigidos (HEAD real e v1.2).
- **A1:** pergunta funcional + opt-in no onboarding; triagem PAR-Q+ adaptada de 4 perguntas com data/versão; `StartToRunStore` em DataStore (sem migração Room).
- **A2:** `StartToRunLadder` (12 semanas, semana 0 opcional, 15–35 min) + `StartToRunWeekGenerator`; `BlockKind.WALK`/recovery WALK no JSON; `WeeklyPlanInput.startToRunWeek`; sem qualidade/longão/strides; mínimo 15 só no Começo; semana avança só por adesão e repete com <2/3.
- **A3:** prescrição/briefing sem pace/FC, `NO_PLAN` walk-run, calor self-report→caminhada, gate de calibração, RPE com âncoras e 48 dp, copy de “tempo total” no detalhe, Tendências/revisão sem relógio, card de formatura/opt-out no Perfil.
- **A4:** guards em `PlanReplanner`/`PlanUpgrade`/`CycleOverview`, estágio no canonical do replanner, `weekly-plan-v15`; regressão do usuário 0 verde.
- **A5:** `SPORTS_SCIENCE` §3/§13/§14 (exceção escopada, `R-START-01..04`/`R-PLAN-14`, emendas), `PRODUCT`, `ARCHITECTURE`, `TESTING`, `ROADMAP`, `DECISIONS`.
- **A6:** `docs/PILOTO_COMECO.md` com canal, protocolo de 4 semanas e critério de parada O-11 assinados antes de instalar.
- **Testes:** `StartToRunLadderTest`, `StartToRunGoldenTest` (G-START-01), `StartToRunPrescriptionTest`, `StartToRunGuardsTest`, `StartToRunStoreTest`, round-trip JSON, onboarding/triagem e regressões existentes. `core:domain` e `:app` verdes.

### Pendente

- Publicar o APK (`app/build/outputs/apk/debug/app-debug.apk`, 141 MB, debug) no Google Drive com o keystore estável; validação no aparelho do irmão e piloto de 4 semanas.
- Fase B (`GUIDED`/FGS/TTS/`runningSec`/Room v29/projeção, `ExerciseSession`, GPS/BLE) e a guarda elapsed × `runningSec` (A-01) só após o piloto e nova decisão.

### Verificação

- `./gradlew check` verde (testes, lint, detekt, Kover e `spotlessCheck`), `:app:assembleDebug` verde e APK gerado. Nenhuma migração Room na Fase A; nenhum dado real no diff.

### Próximo

1. Publicar o APK e seguir `docs/PILOTO_COMECO.md`.
2. Coletar o feedback das 4 semanas e registrar em `PROGRESS`.
3. Decidir a Fase B com o aprendizado do piloto.

## Sessão 2026-12-14 — Adendo: importação pós-treino genérica de app de celular ao Começo (docs-only)

**Objetivo:** responder se vale oferecer leitura de dados do celular ou import de apps genéricos (Strava como exemplo) para o iniciante que corre com o celular, incorporando à trilha do iniciante em vez de doc paralelo, já em formato auditável.

### Concluído

- **Achados F-13..F-15** (`docs/ANALISE_INICIANTE_SEM_VESTIVEL.md` §4.2, v1.2): arquivo FIT/TCX/GPX via share intent/picker já cobre o sub-perfil (sem auto-sync, export do Strava só no site); modalidade de arquivo genérico vira `OUTDOOR` (com rota, cura automática) ou `UNKNOWN` (bloqueia Tier B, exige confirmação na prova — comportamento correto); duração de GPX/TCX é elapsed (`movingTimeSec = null`), tolerável no Começo, requisito da Fase B usar `runningSec`.
- **Evidências E-14..E-16:** Health Connect `ExerciseSessionRecord`/`ExerciseRoute` (leitura com permissão explícita e interação do usuário, sem FGS de localização); export do Strava (site-only, Original/GPX/`/export_tcx`/bulk); GNSS de celular erra ~1–4% (basta para tempo-only, não autoriza pace/Tier B).
- **Recomendação R-15 + D-11 + Q-11:** caminho secundário, sem mudar a Fase A; `ExerciseSession` no F7/pós-piloto com permissão explícita e dedup existente; sem OAuth/backend por app; 2 perguntas novas no protocolo do piloto (§10.2).
- **Nenhum código alterado.** Nenhum dado real de saúde usado.

### Pendente

- Auditoria independente do adendo (mesmo padrão dos prompts anteriores) quando o usuário pedir.
- Decisão do piloto dirá se o F7 entra com `ExerciseSession` ou se o arquivo basta.

### Próximo

1. Aceite do ADR 0087 (inalterado pelo adendo) e Fase A conforme `docs/PROMPT_IMPLANTACAO_FASE_A_COMECO.md`.

## Sessão 2026-12-14 — Reconciliação: auditoria + re-auditoria do iniciante sem vestível (docs-only)

**Objetivo:** seguir as recomendações da re-auditoria (`docs/archive/REAUDITORIA_AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md`): reconciliar a análise, redigir o ADR 0087 com as correções e decidir o fatiamento — sem código antes do aceite.

### Concluído

- **Análise v1.1 reconciliada** (`docs/ANALISE_INICIANTE_SEM_VESTIVEL.md`): F-04 (MANUAL alimenta sRPE; copy do app corrigida na proposta), F-05 (`objectiveDataState` pode ser `KNOWN` em caso misto; `NO_HISTORY`→teto), escada §8.2 **recomputada** (correndo monotônico, total ≤35, semana 0 fora das 12, formatura aos 25 min, transição 8→9 declarada, saltos justificados vs E-01/E-06), split MODERATE/LIMITED **abandonado** em favor de exceção explícita ao §3, `R-EVID-01` rebaixada para média-alta, `R-PLAN-03` com ponte 25→45, F-12 com fonte `strings.xml:96`, F-09 com 38 dp/âncora, divergência IMC registrada, DOC-02 vencido.
- **ADR 0087 proposto** (`docs/adr/0087-start-to-run-no-wearable.md`): exceção §3, fase Começo, `R-PLAN-14`, `GUIDED` + `runningSec` com projeção própria (Fase B), guards nas 3 superfícies + `NO_PLAN`, prova como data-alvo, triagem/calor/copy, fatiamento **Fase A (piloto manual, sem migração Room) → Fase B (GUIDED + Room v29)**. Substitui o desenho `guided_sessions` do `PLANO_CICLO_2` (O-2). **Aguarda aceite do usuário 0; nenhum código antes do aceite.**
- **`docs/DECISIONS.md`:** entrada 0087 como proposto.
- **Fatiamento decidido (proposta):** Fase A primeiro (template walk-run + mínimo 15 + escada por adesão + copy + gate calibração + triagem + guards + distribuição) → piloto 4 semanas → Fase B. Alternativa F0–F5 antes do piloto preterida (custo/risco; re-auditoria M-9).

### Pendente (aceite do usuário 0)

- Aceitar/recusar/ajustar o ADR 0087 (incluindo exceção ao §3, formatura aos 25 min, Fase A sem migração, prova como data-alvo, triagem e critério de parada do piloto).
- Confirmar canal de distribuição do piloto (mesmo debug keystore fora do repo ou APK assinado) antes da Fase A.

### Próximo

1. Usuário 0 aceita o ADR 0087 (ou pede ajustes).
2. Sessão de implantação (ver prompt em `docs/PROMPT_IMPLANTACAO_FASE_A_COMECO.md`): Fase A sem código de motor antes dos testes; TDD; `check`/`spotlessCheck` verdes.

## Sessão 2026-12-13 — Análise: iniciante sem vestível (docs-only)

**Objetivo:** analisar como o MeuCoach pode servir um usuário que está começando a correr sem relógio/vestível, sem trair o motor determinístico, a hierarquia de evidência e o local-first; entregar documentação auditável e um prompt para auditoria independente.

### Concluído

- **`docs/ANALISE_INICIANTE_SEM_VESTIVEL.md`:** análise completa com 12 achados verificáveis (`F-01..F-12`), 13 evidências externas (`E-01..E-13`), 14 recomendações (`R-01..R-14`), desenho da fase “Começo” (10–12 semanas, caminhada-corrida, tempo + conversa/RPE), proposta de schema v29, sessão guiada `GUIDED`, roadmap F0–F7, piloto de 4 semanas, riscos e decisões abertas.
- **Achado central:** o app já funciona sem wearable para check-in, RPE e carga subjetiva, mas o plano assume corrida contínua (sem caminhada-corrida, mínimo de 20 min, longão de 45 min), o `MANUAL` não vira volume e a progressão/qualidade exigem `objectiveDataState == KNOWN`; `GUIDED` é contrato e `CompleteSession` o recusa. Sem uma regra específica, o iniciante sem FC/pace fica em manutenção eterna.
- **Proposta científica:** fase “Começo” + `R-START-01..04`, `R-PLAN-14`, `R-CAL-04`, `R-EVID-01`; separar o princípio de progressão por tempo (`MODERATE`, ACSM) da escada específica (`LIMITED`, convenção), para não violar a política do `SPORTS_SCIENCE` §3 sem uma exceção explícita.
- **`docs/PROMPT_AUDITORIA_INICIANTE_SEM_VESTIVEL.md`:** prompt autocontido para outra sessão do OpenCode confrontar os achados, as citações e as recomendações, com o mesmo acesso a código/web/Context7.
- **Nenhum código alterado.** Nenhum dado real de saúde usado. A análise foi feita no commit `788d6344`; `README.md`/`install.sh` tinham mudanças não commitadas e não foram analisados.

### Pendente

- **Decisões do usuário 0:** escopo da primeira entrega (plano + manual vs. plano + guiado), objetivo do irmão (consistência/30 min vs. 5K), GPS agora ou depois, `MANUAL` continuar só adesão, tipo de FGS (`health` + `ACTIVITY_RECOGNITION` vs. `specialUse`), triagem de segurança e modelo de estágio.
- **Auditoria independente:** rodar o prompt em outra sessão e reconciliar o relatório.
- **ADR 0087:** só criar depois da auditoria/decisão; não foi criado para não presumir aprovação.

### Próximo

1. Revisar a análise e o prompt com o usuário; escolher as decisões D-01..D-10.
2. Rodar a auditoria independente.
3. Se aprovado, iniciar F0/F1 (ADR 0087 + `TrainingStage`/onboarding) antes do piloto com o irmão.

## Sessão 2026-12-13 — install.sh: backup/restore sem os modelos locais do Coach

**Objetivo:** explicar e corrigir o `--backup` que parecia travado no S24U.

### Concluído

- **Causa:** `do_backup` compactava `files` inteiro via `adb exec-out ... tar -czf -`; com os modelos locais instalados (2,9 GB), o fluxo gzip+adb rodava a ~9 MB/s, sem progresso, por 5–10 min. `PRD_IA_LOCAL §6.5` já define o modelo como dado baixável fora do backup.
- **Backup:** `--exclude=files/coach/models` no tar; com os dados atuais o backup caiu de ~2,9 GB/5–10 min para **7,8 MB/1,3 s**, mantendo databases, shared_prefs e o restante de files.
- **Restore:** os modelos são movidos para `.restore-keep/models` antes da limpeza de `files` e devolvidos depois; um restore interrompido recupera o diretório estacionado antes de apagar qualquer coisa. Backups antigos com modelos são substituídos pelos modelos já instalados.
- **Fluxo de assinatura incompatível:** a confirmação avisa que o `adb uninstall` remove os modelos e eles precisam ser baixados de novo.
- **Docs:** ajuda do `install.sh` e `README.md`.

### Validação

- `bash -n install.sh`, `--help` e `--backup` real no S24U (`tar -tzf`: 0 entradas de modelo; 6 de databases, 19 de shared_prefs, 51 de files).
- Round-trip `--restore` real no S24U: SHA-256 de `databases/*` e `shared_prefs/*` idêntico antes/depois; tamanho/mtime e sidecars dos dois modelos idênticos; `.restore-keep` removido; app abre a frio em 367 ms sem FATAL.
- Sequência de mover/limpar/devolver exercitada antes num `cache/restore-test` descartável.

### Pendente

- Nenhum para o script. Em um novo mismatch de assinatura, o uninstall remove os modelos (aviso explícito na confirmação) e eles devem ser baixados de novo.

## Sessão 2026-12-13 — ADR 0086 F3: UI, copy e cancelamento da antecipação

**Objetivo:** tornar a antecipação visível e compreensível no Hoje, com consequência explícita e cancelamento acessível antes da conclusão.

### Concluído

- **`MoveSessionSheet`:** o destino **Hoje** entra na lista; motivo imediato “hoje já tem treino”/“já concluído ou encerrado”/“dia de prova” quando aplicável. A prévia usa “Hoje” e mostra o dia de origem virando descanso, com “se não fizer hoje, hoje conta como treino não realizado”.
- **Copy da proposta:** `ReplanUi` passa a data corrente; `DAY_MOVED` com destino hoje ganha headline “Antecipar o treino para hoje?”, body com a consequência e request note “antecipar … para hoje”; demais movimentos seguem a copy antiga.
- **Cancelamento:** `ReplanUiState.canCancelAnticipation` é carregado pelo controller quando a última revisão é `SESSION_ANTICIPATED` e a sessão de hoje ainda está `PLANNED`; `ReplanMessageCard` e o card do plano mostram “Cancelar antecipação” (48 dp, test tags `replan-cancel-anticipation`/`plan-cancel-anticipation`). Hoje, Perfil e Coach passam o callback.
- **Testes:** `MoveSessionSheetTest` cobre Hoje disponível, Hoje com treino recusado, prévia e submissão; `ReplanCopyTest` cobre headline/body/request note; `TodayReplanTest` cobre o cancelamento no card do plano e na mensagem; `ReplanViewModelTest` confirma `canUndo` falso e `canCancelAnticipation` verdadeiro/falso após aceitar/cancelar.
- **Goldens:** `move-session-dark/light` regravados e inspecionados (Hoje desabilitado com “hoje já tem treino” no cenário de fixture; Quinta-feira/Sábado/Domingo seguem); `:app:verifyRoborazziDebug --tests '*MoveSessionScreenshotTest*'` verde.
- **Gates parciais:** `spotlessCheck`, `:app:detekt` e os testes focados verdes. O `verifyRoborazziDebug` completo ainda falha nos goldens antigos de `coach-run-analysis-*` e `TodayLoad*` narrow200, não tocados nesta fatia.

### Pendente

- **Validação no aparelho:** conferir “Mudar de dia” em uma sessão futura com Hoje vazio, a proposta de antecipação, o vínculo da corrida de hoje e o “Cancelar antecipação” no S24U.
- **Goldens antigos:** `coach-run-analysis-*` e `TodayLoad*` narrow200 aguardam aval/regravação fora desta feature (já registrados como pendência de sessões anteriores).
- **Fluxo explícito de vínculo:** a oferta usa as `activitySuggestions` existentes; se o produto quiser um CTA automático “Vincular a corrida de hoje” após aplicar, isso é uma fatia de UX separada.

### Próximo

1. Instalar e validar no S24U (`./install.sh` do usuário com token); depois fechar ROADMAP/TESTING e considerar a feature concluída.

## Sessão 2026-12-13 — ADR 0086 F2: app aceita antecipação, recomputa prescrição e expõe cancelamento

**Objetivo:** ligar o caminho de antecipação ao app sem UI final: aceitar a sugestão de hoje pelo replan existente, recomputar a prescrição do dia e oferecer o cancelamento antes da conclusão.

### Concluído

- **`ApplyReplan`:** quando `suggestion.intent.sessionMove.toDate == today`, aceita pelo `applySessionAnticipation` (writer transacional) em vez do `applyReplan` futuro-only; os mesmos checks de versão/inputs/fingerprint/contexto continuam antes do roteamento. Demais revisões intactas.
- **`ReplanController`:** `sessionMoveFailure` aceita destino hoje (origem futura), `loadCanUndo` não oferece o undo genérico para a revisão `SESSION_ANTICIPATED` e `cancelAnticipation()` chama o novo caso de uso; aceite mostra “Treino antecipado para hoje. O dia de origem virou descanso.”.
- **App/use case:** `UndoSessionAnticipation` mapeia `undoSessionAnticipation` para `UndoReplanResult`; `ReplanOperations`/`ReplanViewModel` ganham a operação (`cancelAnticipation`).
- **Prescrição:** `ApplyReplanTest` aplica sábado → hoje e confirma que a prescrição do dia sai de “sem plano” para a sessão planejada, com duas versões persistidas.
- **Cancelamento:** `ReplanViewModelTest` aceita a antecipação, confirma `canUndo = false`, cancela e restaura o dia de origem; o plano volta à versão 3.
- **Sem UI final ainda:** a ação “Antecipar para hoje” no sheet/plano, a copy de consequência e o botão “Cancelar antecipação” ficam para F3; a oferta de vínculo continua pelas `activitySuggestions` do Hoje, que passam a enxergar a sessão antecipada.

### Pendente

- ~~**F3:** ação no `MoveSessionSheet`/plano para hoje, copy “Sábado vira descanso; se não fizer hoje, hoje conta como treino não realizado”, botão de cancelamento, fluxo explícito de vínculo da corrida já importada e goldens.~~ — concluída na entrada acima (F3).
- **Validação no aparelho** só depois de F3.

### Próximo

1. Validação no S24U da antecipação, do vínculo e do cancelamento.

## Sessão 2026-12-13 — ADR 0086 F1: persistência transacional e cancelamento da antecipação

**Objetivo:** gravar a antecipação do treino de sábado para hoje sem reescrever a proteção genérica de hoje/passado, com revisão auditável e cancelamento antes da conclusão.

### Concluído

- **`TrainingPlanDao`:** `deletePlannedSession(id)` remove só uma linha `PLANNED`; status alterado concorrentemente retorna 0 e aborta a transação.
- **`SessionAnticipationWriter`:** valida versão/inputs/availability/fingerprint, exige `SessionMove` com `toDate == today` e origem futura, recusa hoje treinável/`DONE`/`CLOSED`, candidato que não contém exatamente o treino de hoje, origem ainda presente ou conteúdo divergente; aplica em transação, atualiza a linha de hoje (ou cria), remove a origem e recalcula os agregados das linhas persistidas.
- **Revisão `SESSION_ANTICIPATED`:** guarda o descanso anterior de hoje (quando existia) e a origem em `replacedSessionsJson`, com `R-PLAN-13`/`DAY_MOVED`; o plano ganha versão, inputs/availability/fingerprint e rationale do movimento.
- **Cancelamento:** `undoSessionAnticipation` restaura o descanso (ou remove a linha criada) e a origem em uma revisão `UNDO`, com agregados recalculados; recusa depois de `DONE`/`CLOSED` e se hoje/origem mudaram. O `undoReplan` genérico recusa a revisão de antecipação, para nunca reescrever hoje pelo caminho futuro-only.
- **Refatoração de apoio:** mapeamento de sessão (`toModel`/`toEntity`/`sameTrainingAs`/JSON de IDs) extraído para `PlanSessionMappings.kt`; `TrainingPlanRepository` delega a antecipação ao writer e não ganhou `LongMethod`/`LargeClass`/`CyclomaticComplexMethod` no detekt.
- **Testes:** 8 novos no `TrainingPlanRepositoryTest` (aplicação com descanso, dia sem linha, cancelamento, `DONE`, versão/inputs obsoletos, hoje treinável, candidato divergente e undo genérico bloqueado); 42 testes da classe verdes. `:core:data:testDebugUnitTest`, `:core:data:koverVerify`, `:core:data:detekt` e `spotlessCheck` verdes.
- **Sem comportamento novo no app ainda:** `ReplanController`/UI seguem sem a ação; nenhum schema, migração ou dependência nova.

### Pendente

- ~~**F2:** caso de uso no app, recomputação da prescrição diária, reoferta do vínculo da corrida já importada e ajuste do `loadCanUndo` para apontar ao cancelamento específico.~~ — concluída na entrada acima (F2).
- **F3:** ação “Antecipar para hoje”, copy/consequências (“Sábado vira descanso; se não fizer hoje, hoje conta como treino não realizado”), cancelamento na UI e goldens.
- **Validação no aparelho** só depois de F2–F3.

### Próximo

1. F3 com UI/copy/goldens e o fluxo “mover primeiro, importar/vincular depois”.

## Sessão 2026-12-13 — ADR 0086 F0: antecipar treino para hoje (domínio puro)

**Objetivo:** permitir que o usuário que tem um treino planejado para sábado e decide fazê-lo na sexta (dia fora da disponibilidade/descanso) mova a sessão para hoje e a vincule normalmente, em vez de a corrida virar apenas treino livre. A decisão é um movimento de plano (`R-PLAN-13`), não um vínculo cross-day; a atividade continua na data real.

### Concluído

- **ADR 0086** (`docs/adr/0086-session-anticipation-to-today.md`): decisões aprovadas pelo usuário 0 — mover a sessão, não vincular entre dias; hoje só recebe quando está sem treino treinável (descanso é substituído); `DONE`/`CLOSED` não reabre; mesmo tempo; fora da rotina com minutos confirmados; gates de prontidão/doença, prova/recuperação, espaçamento e volume; revisão/undo só antes da conclusão; sem auto-upgrade. Índice `DECISIONS.md` atualizado.
- **Domínio:** `SessionMoveValidator` aceita `toDate == today` (origem estritamente futura, mesma semana), recusa hoje com treino treinável (`Trocar`), `DONE`/`CLOSED`, prontidão `RED`, doença/lesão, prova, forte na semana da prova, recuperação e longão na véspera/dia da prova; mantém a exigência de minutos iguais fora da rotina.
- **`SessionRelocator`:** um destino `REST` é substituído pela sessão movida (não fica duplicado); teste novo fixa o caso.
- **`PlanReplanner`:** o move com destino hoje entra no candidato mesmo fora da janela futura, preserva o resto da semana e revalida qualidade/longão/volume; `R-PLAN-13` e `DAY_MOVED` continuam no rationale/hash.
- **Testes:** `PlanReplannerMoveTest` cobre sábado → sexta fora da rotina, minutos confirmados, substituição de descanso, treino treinável, `DONE`/`CLOSED`, prontidão/doença, prova/semana de prova/recuperação e prontidão amarela (o gate diário ainda pode rebaixar). `SessionRelocatorTest` cobre o descanso substituído. RED→GREEN.
- **Sem mudança de comportamento no app ainda:** o `ReplanController` continua bloqueando hoje e a persistência/UI ficam para F1–F3; nenhum schema, migração ou dependência nova.
- **Gates:** `:core:domain:test`, `:core:domain:koverVerify`, `:core:domain:detekt`, `spotlessCheck`, `check --no-parallel` e `:app:assembleDebug` verdes. No caminho, o teste antigo do `ImportService` que esperava `parserVersion` `1.0.0` do FIT foi corrigido para `FitParser.PARSER_VERSION` (`1.1.0`, ADR 0085 F2), sem afrouxar assert.

### Pendente

- ~~**F1:** persistência transacional do movimento, revisão versionada com o conteúdo anterior de hoje/origem, agregados e “Cancelar antecipação” antes da conclusão.~~ — concluída na entrada acima (F1).
- **F2:** caso de uso no app, recomputação da prescrição diária e reoferta do vínculo quando a corrida já foi importada.
- **F3:** ação “Antecipar para hoje” na UI, copy/consequências e goldens.
- **Validação no aparelho** só depois de F2–F3.

### Próximo

1. F2/F3 com o fluxo “mover primeiro, importar/vincular depois” e a copy “Sábado vira descanso; se não fizer hoje, hoje conta como treino não realizado.”

## Sessão 2026-12-13 — Verificação no S24U: F4 da esteira, cura de rota e IA local

**Objetivo:** o usuário instalou a build nova e pediu conferência via adb no S24U (sem `./install.sh` desta máquina).

### Concluído

- **Build instalada = código do HEAD:** o APK do aparelho contém as strings de `b3dcb6b7` (UX do card) e a cura de rota de `77ed8bbe` funcionou numa atividade `UNKNOWN` de 08/12 (virou `OUTDOOR/PARSER` ao abrir); o único commit posterior é docs (`ed59af5e`). Room em `user_version=28`. Sem crash nem ANR no período.
- **Rota GPS (emenda):** TCX de 11/12 abriu com "Informado pelo arquivo do relógio", "Rua" selecionada e a consequência "O ritmo da rua calibra e disputa os recordes de rua"; Salvar desabilitado explicado por "Nada mudou para salvar.".
- **Esteira (F3):** corrida de 10/12 mostra "Corrigido por você", a consequência da esteira, inclinação `0,5` com vírgula e `%`, o hint "Opcional: a inclinação média, se você souber." e o mesmo feedback de salvar.
- **F4.6:** planejado × executado da esteira sob prescrição por RPE lê só a duração ("Tudo dentro do planejado"), sem veredito de ritmo contra a faixa outdoor.
- **F4.3:** "Seus melhores trechos" mostra "Melhor ritmo na rua" e "Melhor ritmo na esteira" separados, com a nota de que `UNKNOWN` não entra nas marcas de ritmo.
- **IA local (L5):** o Coach abriu em "No aparelho · Gemma 4 E2B"; a análise da corrida de 11/12 foi gerada localmente (`transport=local`, `gemma4-e2b-it`, GPU, 15,2 s, 30 tok/s, contexto 1238/4096) e exibiu a procedência "No aparelho · Gemma 4 E2B".
- **Cura de legado:** 08/12 (`UNKNOWN` com rota) curada ao abrir; declarações `USER` (2 rua, 2 esteira) intactas.

### Observações

- A micro-dose de taper (14/12, `STRIDES_ONLY`, 25 min) segue **sem** dica de esteira e sem `R-PLAN-08`/`EV-ELY-2007`, como o status do ADR registra ("micro-dose sem dica") e o teste `taper micro-dose stays off the treadmill hint` fixa. O §2.4 e `SPORTS_SCIENCE.md` §8.9 dizem "fica em RPE", o que aceita a leitura de manter a dica de RPE (inclinação 5–10%, esforço 8) — hoje não há dica nenhuma. Sem mudança de código; decidir se o texto pede emenda de redação.
- `uiautomator dump` falha no aparelho ("null root node"); a inspeção foi por screenshot + toques.

### Pendente

- Exercitar especificamente GPX de rua (as duas atividades com rota eram TCX), a dica de esteira em qualidade fora do taper e a oferta de prova em esteira (F4.4).
- Nenhum defeito de código encontrado nesta verificação.

### Próximo

1. Usuário decide sobre a redação da micro-dose (sem dica vs. dica de RPE).
2. Seguir para a próxima fatia do roadmap.

## Sessão 2026-12-11 — Emenda ADR 0085: rota GPS dispensa a pergunta de modalidade

**Objetivo:** corrida com rota GPS real não pergunta “onde foi” — com rota, certamente não foi esteira (decisão do usuário 0, com cura de legado no detalhe).

### Concluído

- **Modelo:** `hasRealRoute(samples, distanceM)` puro — ≥10 pontos válidos (fora `(0,0)`), caixa ≥100 m, caminho haversine ≥500 m e ≥50% da distância. Deriva indoor (caixa e razão pequenas) e ponto constante não passam; testes fixam os três casos + precedência (esteira explícita vence a rota). `deriveModality` ganha `hasRealRoute` na precedência: esteira explícita > outdoor explícito > rota > `UNKNOWN`.
- **Parsers:** FIT/TCX/GPX derivam com a evidência (versões FIT 1.1.0, TCX/GPX 1.2.0). GPX `running` com rota vira `OUTDOOR/PARSER` e não abre a pergunta no prompt; GPX curto/sem rota segue `UNKNOWN` (prompt pergunta). Testes novos GPX (rota → rua; `treadmill` com rota segue esteira) e TCX (rota → rua).
- **Legado:** `ActivityRepository.healModalityFromRoute` grava `OUTDOOR/PARSER` uma vez para atividade `UNKNOWN` com rota real; o detalhe cura ao abrir (antes de comparação/plano) e recarrega. Declarações de esteira e correções do usuário nunca são tocadas. Limitação conhecida: reimportar duplicado de um legado nunca aberto ainda pergunta no prompt.
- **Docs:** emenda registrada no §2.1 e no status do ADR 0085.
- **Gates:** `:core:model:test`, `:core:domain:test`, `:core:data:testDebugUnitTest` (repository), testes do detalhe no app, detekt dos módulos tocados, `spotlessCheck` e `:app:assembleDebug` verdes.

### Pendente

- `./install.sh` do usuário (com token) e conferência no S24U: importar GPX de rua não pergunta modalidade; abrir atividade antiga UNKNOWN com rota já mostra “Informado pelo arquivo do relógio”/rua curada.
- UX do card de modalidade (sessão anterior) entra no mesmo build.

### Próximo

1. Usuário instala e confere no aparelho; eu tiro novos prints via adb se ele pedir ajustes.

## Sessão 2026-12-11 — UX do card de modalidade no detalhe (inspeção no aparelho)

**Objetivo:** o usuário abriu o detalhe de uma atividade no S24U (via adb) e apontou falta de tratamento/UI/UX no card “Onde foi este treino?”.

### Diagnóstico no aparelho

- Print no meio da edição (esteira selecionada, inclinação digitada): o botão **Salvar** aparecia desabilitado **sem explicação** (estava certo — nada mudara vs. o valor já salvo — mas nada dizia isso); a inclinação pré-preenchida aparecia com ponto (“0.5”) em vez de vírgula pt-BR; o chip “Na esteira” quebrava em duas linhas espremendo o check; e o card não dizia **o que muda** ao declarar (ADR §2.7 exige transparência do efeito).

### Concluído

- **Seletor:** rótulos curtos “Rua / Esteira / Não sei” e check a 18 dp — nada quebra em duas linhas.
- **Card:** legenda de consequência por modalidade (`consequenceLabel` em `ui/common`, ao lado do seletor — esteira não calibra nem disputa recordes de rua, volume/carga somam; rua calibra; sem declarar, nada entra); inclinação com sufixo `%`, hint permanente (“Opcional: a inclinação média, se você souber”) e erro quando inválida; prefill em vírgula pt-BR; feedback **“Salvo.”** após salvar e **“Nada mudou para salvar.”** quando o botão está desabilitado sem alteração.
- **Testes/goldens:** `ActivityDetailScreenTest` ganhou as asserções de consequência/salvo e o caso do salvar desabilitado explicado (dois testes de scroll ajustados para rolar pelo conteúdo, não por índice); goldens `activity-detail-*` regravados e conferidos. `verifyRoborazziDebug` das telas vizinhas, `spotlessCheck`, detekt do app e `:app:assembleDebug` verdes.
- **Aparelho:** o APK instalado (12:18) é anterior às fatias F4.4–F4.6 e a este tratamento; **não** instalei build sem token por cima (derrubaria o fallback de nuvem do Coach). Falta o `./install.sh` do usuário (com token) para a conferência visual final no S24U.

### Pendente

- Conferência no aparelho após o `./install.sh` do usuário (reabrir o detalhe e conferir o card + inclinação em vírgula).
- Consistência dos rótulos novos nos outros usos do seletor (prompt de importação e registro manual usam o mesmo componente, já atualizados pelos rótulos; a legenda de consequência hoje só está no detalhe).

### Próximo

1. Usuário roda `./install.sh`; nova inspeção via adb do card de modalidade e, se quiser, das telas de calibração/oferta de prova com dados reais.

## Sessão 2026-12-11 — ADR 0085 F4.6: comparação e insights cientes de modalidade (+ fechamento da F4)

**Objetivo:** execução em esteira inclinada por RPE não é punida como ritmo `BELOW` outdoor; insights de esteira não citam calor como hipótese. Nenhum alvo novo é inventado.

### Concluído

- **Comparação:** no `SessionComparisonCalculator`, corrida com modalidade `TREADMILL` sob prescrição liderada por **RPE** (`targets.primary == RPE`) não recebe veredito de ritmo contra a faixa outdoor — a leitura fica com RPE/FC/duração/distância. Prescrição liderada por pace (regime de velocidade de cinto da F4.5) segue julgando o ritmo normalmente; rua e `UNKNOWN` também (sem modalidade declarada não há como saber que foi cinto — a declaração da F3 ativa a proteção). A modalidade vem do resumo da atividade, sem mudança de assinatura.
- **Insights:** `ActivityInsightsCalculator.calculate(laps, modality)` — na esteira, a queda de ritmo cita fadiga/largada/troca de velocidade do cinto e a deriva de FC cita só fadiga (sem “calor/desidratação”); rua/`UNKNOWN` mantêm a copy atual. Chamadores ligados: detalhe da atividade (modalidade do arquivo importado) e análise do Coach (`CoachRunInput.modality` novo, default `UNKNOWN`, alimentado de `summary.modality` no `CoachLastRunSource`).
- **Testes:** comparação (esteira+RPE sem veredito de ritmo com RPE `WITHIN`; esteira+pace julga; rua/`UNKNOWN` julgam) e insights (esteira sem “calor” nas duas cópias; outdoor mantém). RED→GREEN no domínio.
- **Gates (fechamento da F4):** `./gradlew check spotlessCheck :app:assembleDebug` **verde**. As duas primeiras rodadas combinadas caíram no flake já documentado do `TodayViewModelPersistTest` sob carga (timeout de StateFlow; corrida de `Dispatchers.Main` no reset do Robolectric — vítimas diferentes a cada rodada), verde isolado, na suíte completa do app e no rerun do `check` — sem relação com a fatia (mesmo padrão registrado na F1). Um fixture do `ActivityDetailViewModelTest` (esforço sustentado sem modalidade) foi declarado `OUTDOOR`, como a F4.2 já exigia do detector.

### Pendente

- Nada da F4. **ADR 0085 completo (F1–F4).** Pendências registradas no caminho: `LevelGraduationEngine.validEfforts` conta esforços sem filtrar modalidade (critério de dose da `R-LVL-01`, decisão própria); `UNKNOWN` mantém veredito de ritmo na comparação; caminhos diários de prescrição só citam a esteira no calor (a dica prescritiva é a do plano semanal).

### Próximo

1. Revisão/commit das fatias F4.1–F4.6 quando o usuário pedir; validação no aparelho (calibração mista, oferta de prova em esteira, dica por kind) na próxima instalação.

## Sessão 2026-12-11 — ADR 0085 F4.5: prescrição de qualidade na esteira por kind (corrige T2)

**Objetivo:** a dica de esteira da qualidade prescreve **um** regime por vez, derivado do `QualityKind` do bloco — velocidade de cinto da zona do bloco a 1% declarado, ou RPE 8 com inclinação de 5–10% sem km/h — nunca os dois na mesma frase.

### Concluído

- **Novo `TreadmillQualityHint` (domínio puro):** `CONTINUOUS` → zona T, `INTERVALS` → zona I e `RACE_PACE` → ritmo da previsão (paceTarget do `RacePacePlan`), todos em km/h de cinto a 1%; sem pace de limiar/previsão, e nos kinds guiados por esforço (`FARTLEK`, `HILLS`, `STRIDES_ONLY`), RPE 8 com 5–10% e nenhum km/h. `HILLS` nomeia a inclinação (“subidas na inclinação de 5% a 10%…”). Intervalado, fartlek e strides ganham a copy de rampa (“antecipe a troca de velocidade nos últimos segundos da recuperação”). Quem não tem acesso não recebe dica.
- **Gerador:** `qualityRationale` recebe kind + `RacePacePlan` e delega ao hint; os caminhos de micro-dose (template `MICRO_DOSE_25`, dias de micro-dose e taper strides no `withQualityCopy`) seguem sem dica — a micro-dose fica em RPE, sem km/h. Emissão de `R-PLAN-08`/`EV-ELY-2007` inalterada.
- **Motor:** `weekly-plan-v14` (rationale muda; planos v13 sobem pelo `PlanUpgrade` de abertura).
- **Testes:** `TreadmillQualityHintTest` cobre kind × regime (incl. “nunca os dois regimes” na matriz completa e race-pace com/sem previsão) e o gerador ganha integração de intervalado na esteira (velocidade I + rampa), XOR de regimes nos cenários existentes e micro-dose de taper com acesso sem nenhuma dica. RED→GREEN.
- **Docs:** `SPORTS_SCIENCE` v1.29 (§8.9 reescrito). Caminhos diários (`DailyPrescriptionEngine`/`WorkoutRecommender`) seguem só com a menção de calor da `R-PLAN-08` — a dica prescritiva é a do plano semanal, como no ADR.
- **Gates:** `:core:domain:test` completo, testes focados do app (upgrade de abertura, VM do Hoje), `spotlessCheck` e detekt dos dois módulos verdes. No caminho, corrigida a assinatura `: Unit` de um teste novo da F4.4 que o filtro por método não validava. `check` completo + goldens no fechamento da F4.

### Pendente

- **F4.6:** comparação planejado × executado ciente de modalidade (não punir pace de cinto inclinado executado por RPE; nada de alvo novo).

### Próximo

1. F4.6: `SessionComparison`/insights cientes de modalidade, e fechamento da F4 com `./gradlew check spotlessCheck :app:assembleDebug`.

## Sessão 2026-12-11 — ADR 0085 F4.4: prova em esteira só com confirmação (Q4b)

**Objetivo:** candidata de esteira ou `UNKNOWN` à prova nunca conclui sozinha; vira oferta explícita com copy de modalidade, aceite explícito (`completionSource = USER`) ou recusa durável.

### Concluído

- **Domínio:** `RaceAutoCompletionRule` ganha a decisão `RequiresConfirmation(eventId, activityId, modality)` — todas as travas iguais (data, esporte de corrida, vínculos, recusa anterior, banda 90–110%, candidata única contada nas duas modalidades), mas só `OUTDOOR` é `Eligible`; esteira/`UNKNOWN` nunca auto-concluem.
- **Caso de uso:** `AutoCompleteRaceFromActivity` devolve `Offered` sem escrever nada para esse caso (o `StagedImportProcessor` segue ignorando o resultado no import); `UndoRaceAutoCompletion` expõe a recusa compartilhada (`declinedActivityIds`/`decline`) usada pelo undo e pela oferta.
- **Hoje:** o VM deriva a oferta pela regra pura sobre o dia (`raceOfferForToday` em `TodaySuggestions`) e o `RaceDayCard` mostra a copy explícita (“foi na esteira” / “não sabemos onde…”) com **Concluir com ela** (fluxo explícito existente, `USER`) e **Não foi a prova** (recusa durável na mesma store do undo; a oferta some na hora e em reimports). O Perfil mantém o diálogo explícito de conclusão, que já é uma confirmação do usuário.
- **Testes:** regra (esteira/`UNKNOWN` exigem confirmação, mista não escolhe, recusada é rejeitada), caso de uso (oferta sem concluir, recusa bloqueia de novo), importador ponta a ponta (GPX `street` auto-conclui; GPX `running` sem modalidade fica `PLANNED`), VM (oferta aparece no dia e some ao recusar, prova segue planejada) e tela (copy + ações das duas modalidades). RED→GREEN nas três camadas.
- **Gates:** `:core:domain:test`, testes focados do app (regra/caso de uso/importador/Hoje), `verifyRoborazziDebug` do Hoje, `spotlessCheck` e detekt dos dois módulos verdes. No caminho, o `evaluate` foi refatorado para `when` (ReturnCount) e a assinatura de `todayState` atualizada no baseline; `LargeClass` do `TodayViewModel` foi evitado extraindo o cálculo para `TodaySuggestions`. `check` completo no fechamento da F4.

### Pendente

- **F4.5:** hint por `QualityKind` com um regime + copy de rampa (alinhar §8.9). **F4.6:** comparação ciente de modalidade.

### Próximo

1. F4.5: dica de qualidade na esteira por kind — velocidade de cinto da zona do bloco a 1% declarado **ou** RPE 8 com 5–10%, nunca os dois; `HILLS` nomeia inclinação; copy de rampa; bump `weekly-plan` se o rationale mudar.

## Sessão 2026-12-11 — ADR 0085 F4.3: PRs de ritmo por modalidade

**Objetivo:** o recorde de ritmo não mistura modalidades (`R-MOD-01`): esteira plana não bate a marca de rua, e treino sem modalidade declarada não entra em nenhuma marca de ritmo.

### Concluído

- **Domínio:** `PersonalRecords` renomeia o headline para `outdoorBestPace*` (só modalidade `OUTDOOR`, ≥3 km como antes) e ganha `treadmillBestPace*` próprio; `UNKNOWN` fica fora dos dois. Maior distância e maior duração continuam sobre todas as corridas (dose soma), assim como volume semanal, consistência e total de km — nada disso muda.
- **UI:** card “Seus melhores trechos” nas Tendências mostra “Melhor ritmo na rua” e, quando existe, “Melhor ritmo na esteira”, com a nota de que rua e esteira têm marcas separadas e treinos sem modalidade não entram nas de ritmo.
- **Testes:** histórico misto no domínio (rua 340, esteira 300, `UNKNOWN` 320: headline 340 da rua, marca própria 300 da esteira, maior distância 10 km da esteira e volume somado), `UNKNOWN` isolado sem marca de ritmo, e o card exibindo as duas linhas. RED→GREEN nos dois módulos.
- **Gates:** `:core:domain:test` completo, `TrendsScreenTest`, `verifyRoborazziDebug` das Tendências (sem mudança de imagem: os fixtures não exibem o card), `spotlessCheck` e `:core:domain:detekt` verdes. `check` completo no fechamento da F4.

### Pendente

- **F4.4:** prova de esteira/`UNKNOWN` só com confirmação explícita (`R-RACE-01`). **F4.5:** hint por kind com um regime + copy de rampa (alinhar §8.9). **F4.6:** comparação ciente de modalidade.

### Próximo

1. F4.4: candidata de esteira/`UNKNOWN` vira oferta com `completionSource = USER` ao aceitar, nunca auto-conclusão.

## Sessão 2026-12-11 — ADR 0085 F4.2: calibração só outdoor (Q3c)

**Objetivo:** pace de limiar, VDOT derivado e LTHR estimada do Tier B (e o pré-preenchimento por corrida importada) só de esforços com modalidade `OUTDOOR` declarada; esteira e `UNKNOWN` fora, com a exclusão visível na tela.

### Concluído

- **Domínio:** `CalibrationPerformance` ganha `modality` (default `UNKNOWN` honesto; a performance manual de Tier A é presumidamente outdoor e ignora o campo). `CalibrationCalculator`: o gate de ≥3 e o candidato de Tier B contam/selecionam só `OUTDOOR`; `CalibrationResult` carrega `excludedTreadmillEfforts`/`excludedUnknownEfforts` (recentes com FC) em todos os caminhos sem performance. LTHR estimada só do candidato outdoor; LTHR manual do perfil intacta.
- **Detector:** `CalibrationCandidateDetector` exige `modality == OUTDOOR` além do sport de corrida — arquivo de esteira e `UNKNOWN` não pré-preenchem; correção do usuário para `OUTDOOR` vence o sport `TREADMILL` do arquivo (teste fixa). Consumidores (calibração e detalhe da atividade) herdam sem mudança.
- **App/UI:** `toCalibrationEfforts` carrega a modalidade do resumo; o estado deriva `outdoorEfforts` e as duas contagens de excluídos da mesma lista. A tela mostra “N treinos recentes na rua…” + frase de exclusão por modalidade (`modalityExclusionText`, com plural correto), só oferece “Estimar pelos meus treinos” com ≥3 esforços de rua e o caption passa a dizer “só da rua”. O gate da entrada usa a contagem outdoor.
- **Golden do histórico misto:** domínio (esteira a 280 s/km e `UNKNOWN` a 257 s/km fora; estima 300 s/km/LTHR 174 só da rua, exclusões 1+1) e gate (2 rua + 2 esteira + 1 `UNKNOWN` = Tier C); ViewModel (histórico persistido misto estima só da rua) e tela (exclusões visíveis, botão por modalidade); screenshot novo `calibration-mixed-modality-dark` e os 4 goldens de calibração regravados e conferidos (dark/light).
- **Docs:** `SPORTS_SCIENCE` v1.28 alinha §4.2/§4.3 (Tier B e pré-preenchimento só `OUTDOOR`). Sem bump de motor: a calibração não tem versão de engine própria.
- **Gates:** `:core:domain:test` completo, testes de calibração do app (Form/ViewModel/Screen), `verifyRoborazziDebug` da calibração, `spotlessCheck` e `:core:domain:detekt` verdes. `check` completo fica para o fechamento da F4.

### Pendente

- **F4.3:** PRs de pace por modalidade. **F4.4:** prova de esteira/`UNKNOWN` só com confirmação. **F4.5:** hint por kind com um regime + copy de rampa (alinhar §8.9). **F4.6:** comparação ciente de modalidade.
- **Observação (fora do escopo, registrada):** `LevelGraduationEngine.validEfforts` continua contando esforços de 20–35 min com FC independentemente da modalidade para o critério de dose da `R-LVL-01` (não é calibração de pace); decidir em fatia própria se deve exigir `OUTDOOR`.

### Próximo

1. F4.3: `PersonalRecords` de pace separados por modalidade (outdoor é o headline), volume/consistência somados.

## Sessão 2026-12-11 — ADR 0085 F4.1: catálogo de regras de modalidade (docs + ExplanationCatalog)

**Objetivo:** registrar no catálogo científico a regra de equivalência do ADR 0085 §2.2 e as emendas de §2.3–§2.5, sem mudar comportamento (filtros de calibração/prova/hint são F4.2–F4.5).

### Concluído

- **`SPORTS_SCIENCE.md` v1.27:** §13 ganha `EV-JONES-1996` (C, 9 homens a 10,5–18,0 km/h), `EV-MILLER-2019` (A, 34 estudos/n=468), `EV-SHAHIDI-2026` (C, n=12, pista × esteira a 1%) e `EV-VANHOOREN-2020` (B, 33 estudos/n=494, GRADE baixo/muito baixo nas diferenças sagitais); §14 ganha `R-MOD-01` `LIMITED` (dose conta igual; pace não mistura; sem fator de conversão) e emendas a `R-CAL-02` (só `OUTDOOR` calibra; esteira/`UNKNOWN` fora, com contagem de excluídos na tela), `R-RACE-01` (outdoor auto-conclui; esteira/`UNKNOWN` só com aceite, `completionSource = USER`) e `R-PLAN-08` (um regime por vez, velocidade da zona do bloco a 1% declarado ou RPE 8 com 5–10%, nunca os dois). A nota v1.27 declara que a prosa de §4.3/§8.9 é alinhada nas fatias de implementação.
- **`ExplanationCatalog.kt`:** entradas de `R-MOD-01` e das 4 evidências; títulos de `R-PLAN-08` (“…no treino forte, com um regime por vez”) e `R-RACE-01` (“…na esteira, só com confirmação”) alinhados. `R-CAL-02` mantém o título atual (cobre também o fallback por RPE do dia). Os títulos evitam “pace”/“qualidade”: o gate F9 (`ContentVocabularyTest`) pegou as duas palavras na primeira versão e o texto foi corrigido (“ritmo”/“treino forte”), sem afrouxar o gate.
- **Teste:** `ExplanationCatalogTest` passa a listar os 5 IDs novos (RED→GREEN).
- **Gates:** `:core:domain:test` (1639 testes, incl. gate de vocabulário) e `spotlessApply`/`spotlessCheck` verdes. `check` completo fica para o fechamento da F4.

### Pendente

- **F4.2:** calibração só outdoor (Tier B + detector + prefill) com copy de excluídos e golden histórico misto — e alinhar §4.3.
- **F4.3–F4.6:** PRs por modalidade, prova de esteira com confirmação, hint por kind com um regime + copy de rampa (alinhar §8.9) e comparação ciente de modalidade.

### Próximo

1. F4.2: filtro de modalidade na calibração com TDD (esteira/`UNKNOWN` fora de Tier B, detector e prefill; LTHR manual intacta).

## Sessão 2026-12-11 — ADR 0085 F3: declarar e corrigir a modalidade na UI

**Objetivo:** o usuário poder dizer onde cada treino aconteceu — corrigir no detalhe, responder no prompt de importação e declarar no registro manual — com a intenção do override do dia virando registro.

### Concluído

- **Dados:** `ActivityRepository.updateModality` (proveniência `USER`, inclinação só em esteira 0–30%, limpar volta a `UNKNOWN` honesto); execuções (`recordActivity`/`recordManual`/`replaceManualWithActivity`/`repairLegacyWithActivity`) ganham modalidade persistida. `CompleteSession`/`ReplaceManualCompletion`/`RepairLegacyCompletion` repassam a modalidade da atividade; o manual usa a declarada no request.
- **Componente:** `ModalitySelector` em `ui/common` (Rua/Esteira/Não sei, alvos 48 dp, selecionado por preenchimento + check + semântica radio) + rótulos pt-BR de modalidade/proveniência.
- **Detalhe:** card "Onde foi este treino?" logo após as métricas, com proveniência visível ("Informado pelo arquivo do relógio." / "Corrigido por você." / `UNKNOWN` acionando a correção), campo opcional de inclinação % ao escolher esteira e salvar via `ActivityDetailViewModel.updateModality`. Goldens `activity-detail-*` regravados e conferidos (dark confere visualmente; narrow-200 verificado).
- **Prompt de importação:** quando a atividade é `UNKNOWN`, o diálogo pergunta "Onde foi esta corrida?" antes de vincular/reparar; a escolha é persistida (`USER`) **antes** do vínculo, para a execução nascer com a modalidade certa. Teste de ViewModel cobre o fluxo completo.
- **Manual:** diálogo "fiz sem registro" ganha o seletor (sem inventar distância); o override "vou correr na esteira" do dia pré-seleciona Esteira e o usuário pode mudar — a intenção vira `SessionExecution.modality` ao concluir.
- **Gates:** testes novos (repositório, ViewModel do prompt, diálogos, detalhe, manual no Today), `check`, `spotlessCheck` e `verifyRoborazziDebug` do detalhe verdes.

### Pendente

- **F4:** domínio — `R-MOD-01` no catálogo, calibração só outdoor com copy de excluídos, PRs por modalidade, prova de esteira com confirmação, hint por kind com um regime + copy de rampa, comparação ciente de modalidade, bump de motor (`weekly-plan`) se o rationale mudar.

### Próximo

1. F4 em fatias: primeiro o catálogo de regras + calibração (maior efeito), depois prova/PRs/hint.

## Sessão 2026-12-11 — ADR 0085 F2: parsers, moving time honesto e dedup tolerante

**Objetivo:** os três parsers derivarem a modalidade declarada pelo arquivo, TCX/GPX pararem de inventar moving time, e a dedup casar a mesma sessão entre formatos mesmo quando um deles perde o marcador de esteira.

### Concluído

- **Parsers:** FIT deriva via `deriveModality(sport, subSport)`; TCX deriva só do sport (`Treadmill` → `TREADMILL/PARSER`, `Running` comum → `UNKNOWN` — sem sub-esporte no formato); GPX usa o token `<type>` (`treadmill` → esteira declarada; `running`/ausente → `UNKNOWN`). Fonte `PARSER` só quando conhecida. Asserts novos nos testes FIT real (esteira), TCX sintético `Sport="Treadmill"` (lacuna apontada pela auditoria) e GPX (esteira + running→UNKNOWN).
- **Moving time:** TCX/GPX deixam de copiar `duration` em `movingTimeSec` (fica `null`, ADR 0085 §2.6) e sobem `PARSER_VERSION` para `1.1.0`; o teste da fixture TCX real passou a afirmar `null` + modalidade `UNKNOWN`. FIT inalterado (moving timer medido).
- **Dedup em duas camadas:** `ActivityDeduplicator.sameActivity` aceita `RUNNING≈TREADMILL` (família de corrida; `WALKING` não casa com corrida) e `ActivityRepository.findMatchingActivity` troca `findCandidates(sport)` por janela temporal `findBetween` + casamento semântico — o candidato agora chega ao comparador mesmo com sport divergente. Alternates gravam a modalidade do arquivo perdedor. Testes: dedup pura cross-sport e repositório (FIT esteira + GPX running da mesma sessão = um registro, FIT canônico).
- **Gates:** `:core:domain:test`, `:core:data:testDebugUnitTest`, `check`, `spotlessCheck` e `assembleDebug` (via check) verdes na primeira rodada completa.

### Pendente

- **F3:** UI de declaração/correção (segmentado no detalhe, pergunta no prompt quando `UNKNOWN`, modalidade no manual, intenção do dia persistida ao concluir).
- **F4:** domínio (calibração só outdoor com copy, PRs por modalidade, prova de esteira com confirmação, hint por kind + copy de rampa, catálogo `R-MOD-01`).

### Próximo

1. F3: seletor de modalidade no detalhe da atividade (com proveniência visível) sobre a fundação F1/F2.

## Sessão 2026-12-11 — ADR 0085 F1: modelo e persistência de modalidade

**Objetivo:** primeira fatia do ADR 0085 — campo de modalidade com proveniência ponta a ponta (modelo → Room v28 → mappers/export), sem mudar comportamento de parsers/domínio/UI ainda.

### Concluído

- **Modelo (`core:model`):** novos `ActivityModality {OUTDOOR, TREADMILL, UNKNOWN}` e `ModalitySource {PARSER, USER}` + `deriveModality(sport, subSport)` (token explícito de esteira vence; outdoor só com street/track/trail; resto `UNKNOWN`). `ImportedActivity`/`ActivitySummary` ganham `modality`/`modalitySource` (e `inclinePercent` no importado) com invariantes: modalidade conhecida exige fonte; inclinação só em esteira e em 0–30%. `SessionExecution` ganha `modality` (default `UNKNOWN`). Teste novo `ActivityModalityTest` (escrito antes, vermelho→verde).
- **Persistência (`core:data`, Room v28):** `activities.modality/modalitySource/inclinePercent`, `activity_alternates.modality/modalitySource`, `session_executions.modality`; `MIGRATION_27_28` aditiva com backfill honesto (só afirma o que sport/subSport já gravados declaram; alternates sem backfill por não terem sport). Schema `28.json` gerado. Mappers de atividade/alternate/execução e export JSON incluem os campos. Teste de migração dedicado (4 linhas: esteira, rua, desconhecida, token indoor) + round-trip no `ActivityRepositoryTest`; as 22 cadeias de migração dos testes passaram para v28.
- **Gates:** `:core:model:test`, `:core:domain:test`, `:core:data:testDebugUnitTest` (migrações + repositório), `:app:assembleDebug`, `spotlessApply`/`spotlessCheck` e `check` verdes. Única falha no caminho: `CoachViewModelTest` sob carga total (StateFlow), verde isolado e no rerun completo da suíte do app — flake já documentado no padrão do projeto, sem relação com a fatia. Baseline do Detekt do `:core:data` regenerado pela mudança de assinatura de `recordAlternate` (+2 parâmetros de modalidade; entrada não relacionada restaurada manualmente).
- **Docs:** ADR 0085 com status F1, `ARCHITECTURE` (v28 + cadeia), `DATA_MODEL` v2.7 (campos + migração 27→28).

### Pendente

- **F2:** parsers derivarem modalidade (GPX sem tipo → `UNKNOWN`), `movingTimeSec` TCX/GPX `null`, dedup tolerante nas duas camadas.
- **F3:** UI de declaração/correção; **F4:** domínio (calibração só outdoor, PRs por modalidade, prova com confirmação, hint por kind).

### Próximo

1. F2 com TDD: derivação nos três parsers + dedup nas duas camadas + testes de pausa.

## Sessão 2026-12-11 — Auditoria de treinos em esteira (leitura, declaração e ciência)

**Objetivo:** análise completa de como adicionar esteira ao MeuCoach — leitura dos dados do smartwatch, como informar que foi esteira, relevância disso e diferenciação científica rua × esteira — em formato de auditoria confrontável por outro modelo.

### Concluído

- **`docs/archive/AUDITORIA_ESTEIRA.md` (v0.1):** ledger de 40 alegações (C-01..C-40) com nível M/P/S/I, arquivo:linha, como verificar e o que derrubaria; 8 tensões (T1..T8); síntese científica (§6) com a regra do 1% contestada (Jones & Doust 1996 × Miller 2019 × Shahidi 2026), biomecânica (Van Hooren 2020), calor sem fluxo de ar e mecânica do intervalado (rampa do cinto, FC atrasada, carga por média); plano em fatias F0–F5 **sem implementar**; 6 perguntas abertas ao usuário 0 (Q1..Q6); protocolo e prompt do auditor (§11); comandos reproduzíveis e experimentos E-1..E-6 (Anexo A).
- **Achados centrais:** a esteira já é esporte distinto importável (FIT real sanitizado prova), mas (a) não existe campo de inclinação no modelo nem NGP no motor — `SPORTS_SCIENCE.md` §6.2 promete o que o código não faz (T1); (b) a dica de qualidade mistura 5–10% por RPE 8 com velocidade-T a 1% na mesma frase (T2); (c) não há como declarar/corrigir a modalidade de um treino já feito — só o parser declara, e GPX sem `<type>` vira rua (C-33/C-14); (d) a dedup exige sport idêntico, então FIT-esteira × GPX-rua da mesma sessão vira duas atividades (T6); (e) equivalência esteira≡rua é o axioma de fato em calibração, PRs e auto-conclusão de prova, sem regra científica declarada (T5).
- **Verificação:** leitura direta dos pontos estruturais (modelo, `FitParser`, `ActivityDeduplicator`, `treadmillQualityHint`, `LoadActivity`, Tier B, `SessionComparison`, PRs, override de esteira); `./gradlew :core:domain:test` focado (FIT real/sintético, splits, calibração) verde. Health Connect conferido via Context7 (sem tipo "esteira" no HC).
- **Nenhum código, schema, regra, ADR ou dependência foi alterado**; `fitdecode` não instalado (experimento E-6 fica para o auditor); nenhuma fixture privada aberta.

### Pendente

- ~~Auditoria independente da `AUDITORIA_ESTEIRA.md`~~ — **concluída em 11/12/2026** (`docs/archive/REVISAO_AUDITORIA_ESTEIRA.md`): **APROVADO COM RESSALVAS** (30 CONFIRMADO, 7 PARCIAL, 0 REFUTADO de mecanismo; T1..T8 confirmadas). Correções 1–12 aplicadas na auditoria v0.2 (§9 preenchido): Miller 34 estudos/n=468 (não 53), 3 caminhos corrigidos, C-15 desmembrada (TCX/GPX omitem; só RunSplit superestima), qualificadores em C-23/C-28/C-40, M1 com status real, dedup em duas camadas (DAO+comparador) e `movingTimeSec` fictício de TCX/GPX registrados, velocidades de Jones explicitadas. Divergência parcial registrada: item 11 (E-1 já incluía `app`). Achados novos do revisor incorporados (dedup 2 camadas, movingTime fictício, Tier B sem samples por construção).
- ~~Respostas do usuário 0 a Q1..Q6~~ — **registradas em 11/12/2026 no §10 da auditoria:** esteira Matrix T600X em academia (contexto multi-esteira Smart Fit/Selfit etc.; relógio em modo esteira, distância final corrigível no relógio mas histórico de velocidade é o do relógio; ar-condicionado, ventiladores comuns; **Zepp sem campo para declarar inclinação** — no app, inclinação só nasceria de declaração no próprio MeuCoach); intervalos com troca de velocidade em movimento, auto-pause desligado, sem lap manual, contínuo; **Q3=(c)** separar — pace de rua só de corrida de rua; **Q4=(b)** prova em esteira só com confirmação; **Q5=(c)** depende do treino (ex.: tiros 20 s RPE 9 com cinto a 12,5 e trote a 7,8, inclinação 0,5 — tradução manual do atleta); **Q6:** a fricção nº 1 é não poder diferenciar rua × esteira nem saber se/o quanto isso muda evolução e treino gerado pelo motor.
- Só depois: ADR de modalidade/calibração e fatias F1–F5.

### Próximo

1. ~~Auditoria independente~~ — concluída; veredito e correções acima.
2. ~~Redigir o ADR (F0) e corrigir §6.2~~ — **ADR 0085 criado em 11/12/2026** (`docs/adr/0085-treadmill-modality.md`, aceito; implementação F1–F4 pendente): modalidade canônica com proveniência (`OUTDOOR`/`TREADMILL`/`UNKNOWN` + inclinação só declarada), `R-MOD-01` (dose conta igual, pace não mistura, sem fator de conversão), calibração só outdoor (Q3c), dica de qualidade com um regime por vez e por kind (corrige T2), prova em esteira só com confirmação (Q4b), dedup tolerante nas duas camadas e `movingTimeSec` TCX/GPX `null`. Índice `DECISIONS.md` atualizado; `SPORTS_SCIENCE.md` v1.26 marca §6.2 como implementação pendente (catálogo §13/§14 nas fatias).
3. Próxima sessão: começar a F1 (modelo/persistência) com TDD.

## Sessão 2026-12-10 (P2 de conteúdo do Coach) — voz curta na origem

**Objetivo:** impedir que o chat volte a receber parede de texto, mantendo o detalhe disponível e sem tocar em motor, ciência, schema ou números.

### Concluído

- **Limite no domínio:** novo `CoachChatBubbles` (puro) separa `title` + `body` em mensagens e fixa `MAX_BUBBLES = 3` e `MAX_BUBBLE_CHARS = 160`; o splitter de apresentação (`CoachBubbles`) passou a delegar para a mesma regra, então validador e UI não divergem.
- **Validador:** `CoachResponseValidator` rejeita `CHAT` com 4+ mensagens ou bolha acima de 160 (título incluído); `APPLY`/`ANALYSIS` mantêm o contrato de 3–4 seções, `factsUsed` e o limite de 600 caracteres por seção. O fallback determinístico curto continua no lugar da prosa inválida.
- **Prompts:** `SYSTEM_EXPLAIN`, `SYSTEM_REVIEW` e `SYSTEM_FREE_ANSWER` foram reescritos para voz de WhatsApp (2–3 mensagens, uma ideia por bolha, ≤160, fechamento em pergunta/ação, sem “o motor/o resumo”, sem overline); `VERSION` subiu para 3 e o fingerprint do contrato foi atualizado. O proxy compila a mesma pasta, mas a produção só muda após redeploy manual.
- **UI:** a análise da corrida agora abre com o resumo/executado e deixa as seções atrás de “Ver detalhes”; o card de aplicar já abria compacto e passa a mostrar o corpo da narrativa (a resposta útil), mantendo alvos/estrutura/seções sob demanda. A resposta livre validada passa a incluir o `title` na timeline, igual ao turno persistido.
- **Testes:** `CoachChatBubblesTest`; `CoachResponseValidatorTest` com 4ª bolha, bolha >160 e 3 mensagens válidas; `CoachContractTest` (VERSION 3, fingerprint e voz dos três prompts); `CoachRunAnalysisCardTest` (seções sob demanda); suíte de coaches e testes do proxy verdes.
- **Gates:** `check`, `spotlessCheck` e `:app:assembleDebug` verdes; `./gradlew -p infra/coach-proxy test` verde.
- **Validação no S24U:** um APPLY local gravou `contract-3|local|gemma4-e2b-it` e abriu com o corpo da narrativa visível, alvos/estrutura em “Ver detalhes” e sem parede de texto.

### Pendente

- **Proxy:** o push para `dev` publica o proxy automaticamente; o push de 10/12/2026 foi feito e `/health` respondeu `ok upstreams=deepseek,go,openrouter`. Falta confirmar uma resposta nova do proxy no app.
- **Goldens:** `coach-run-analysis-*` mudou com as seções recolhidas; `verifyRoborazzi`/regravação seguem pendentes de novo aval (não foram tocados nesta sessão).
- **Acessibilidade:** TalkBack/200% continuam adiados.

### Próximo

1. Com aval, redeployar o proxy e regravar os goldens de análise.
2. Rodar uma resposta de chat local/proxy nova e conferir 2–3 bolhas curtas no aparelho.

## Sessão 2026-12-10 (P1 de UI do Coach) — feed curto e uma verdade só

**Objetivo:** fazer o feed parecer conversa: plano em um só lugar, “como aplicar” adjacente à pergunta, histórico curto com acesso ao completo e chips sem ocupar espaço fixo.

### Concluído

- **Feed curto:** `CoachFeedWindow.feedTail` mantém as 2 últimas exchanges (par pergunta+resposta, sem cortar a resposta da pergunta) e descarta órfãos históricos do feed; o último órfão continua com “Tentar de novo”. `feedExchanges` fixa a exchange do apply dentro da janela, então o card não salta para o fim quando o atleta continua conversando. O botão “Ver conversa completa (N)” abre o sheet existente.
- **Histórico completo:** o sheet “Conversa completa” agora inclui hoje e os dias anteriores, agrupado por dia, com “Hoje” no grupo atual; nenhum turno é apagado. A opção em “Olhar pra trás” foi renomeada para “Conversa completa”.
- **Apply inline:** `CoachApplyWorkoutUiState.Loading` carrega o `exchangeId`; `FreeExchangeRow` renderiza o anexo dentro da exchange que fez a pergunta (`CoachAttachment` sob a bolha), e o fallback antigo só aparece se o estado não tiver exchange. O card de aplicar abre compacto: corpo da narrativa visível; resumo, alvos, estrutura, seções, motivo, referência e “dados usados” atrás de “Ver detalhes”.
- **Sem duplicata:** o hash do apply continua ocultando o `ChatTurn.Coach` persistido enquanto o card está na tela; após reabrir, o turno persistido aparece na ordem certa. O CTA repetido não grava outra pergunta: `requestApplyWorkout` usa `dedupeQuestion`/`hasPersistedQuestion` e mantém uma única pergunta por dia (a resposta com hash estável é substituída no lugar).
- **Chips:** só aparecem com o campo vazio e a conversa ociosa — somem ao digitar, durante uma resposta em voo, typing de explicação/revisão/evolução e enquanto apply/análise carregam. O composer continua sendo a ação primária.
- **Ordem e horário:** pergunta e resposta ficam adjacentes; turnos persistidos e exchanges mostram horário `HH:mm` discreto (`labelSmall`/`textTertiary`), com o divisor “Hoje”.
- **Testes:** `CoachScreenTest` cobre feed curto/“Ver conversa completa”, apply adjacente, reabertura sem segundo plano, chips, tema claro e as funções puras `feedTail`/`feedExchanges` (inclusive órfãos); `CoachViewModelTest` cobre CTA repetido sem segunda pergunta e sem segundo card persistido; testes de apply/histórico atualizados. `check`, `spotlessCheck`, `:app:assembleDebug` e `:app:testDebugUnitTest` dos coaches verdes.
- **Validação no S24U:** header fixo “No aparelho · Gemma 4 E2B”; plano único com CTA; “Ver conversa completa (35)” abrindo o sheet com “Hoje” e dias anteriores; apply inline sob a pergunta, corpo visível, “Ver detalhes” e selo local; `chat_turns` com `contract-3|local|gemma4-e2b-it`.
- **Observação de dados:** a base do aparelho ainda tem perguntas de apply duplicadas criadas antes do dedupe; elas permanecem somente na conversa completa (nada é apagado). Novas repetições do CTA não criam outra pergunta.

### Pendente

- **Goldens/200%:** o card de análise mudou no P2 e os goldens `coach-run-analysis-*` precisam de regravação/verify com aval; TalkBack/200% seguem adiados.
- **P2:** concluído nesta mesma sessão (ver entrada acima).
- **Acessibilidade:** sem novo aval do usuário 0.

### Próximo

1. P2 concluído; com aval, redeploy do proxy e goldens.
2. Reavaliar acessibilidade (TalkBack/200%) só com novo aval.

## Sessão 2026-12-10 (P0 UI do Coach) — header, procedência e texto progressivo

**Objetivo:** reduzir a sensação de desorganização da aba Coach sem tocar no motor, na ciência ou nos números.

### Concluído

- **Header fixo:** avatar/nome/status, info e engrenagem moram no header; a engrenagem global sai da rota Coach (`MeuCoachApp.kt`). O status vem do `CoachHeaderStatus` e mostra “No aparelho · <modelo>”, “Na nuvem” ou “Plano no aparelho”, recalculado no resume.
- **Procedência discreta:** `CoachProvenanceBadge` virou rodapé `labelSmall`/`textTertiary`, sem pill e sem lima.
- **Texto progressivo:** `CoachCollapsibleAnswer` mostra no máximo 3 bolhas e esconde o resto (e a referência, quando há conteúdo oculto) atrás de “Ver detalhes”. Aplicado às respostas persistidas e às exchanges.
- **Como aplicar:** narrativa longa, seções, motivo, confiança, referência e “dados usados” ficam atrás de “Ver detalhes”; alvos, estrutura e ações continuam visíveis. O card deixa de abrir com 3,5 telas de prosa.
- **Turno órfão:** só a última pergunta persistida sem resposta ganha “Tentar de novo”; o retry apaga o turno órfão antes de reenviar (`retryPersistedQuestion`), sem duplicar a pergunta.
- **Testes:** `CoachHeaderStatusTest`, `CoachCollapsibleAnswerTest`, header/engrenagem/órfão em `CoachScreenTest`, status no `CoachViewModelTest` e card de aplicar atualizado; `:app:testDebugUnitTest` dos coaches e `:core:data:testDebugUnitTest` (roteamento) verdes. `check` e `spotlessCheck` verdes.
- **APK:** `:app:assembleDebug` reconstruído e reinstalado no S24U com `COACH_LOCAL_ROUTING=true`.
- **Validação no S24U:** header fixo com “No aparelho · Gemma 4 E2B”, sem engrenagem flutuante; respostas longas com “Ver detalhes”; selo de procedência discreto; `Tentar de novo` só na última pergunta sem resposta.

### Pendente

- **P1/P2:** concluídos nas entradas acima (feed curto, apply inline, histórico completo e validador/prompts de 3 bolhas).
- **Acessibilidade:** TalkBack/200% e goldens seguem adiados por decisão do usuário 0.

### Próximo

1. Com aval, redeploy do proxy e regravação dos goldens de análise.
2. Reavaliar acessibilidade com novo aval.

## Sessão 2026-12-10 (L5.1) — roteamento local por padrão

**Objetivo:** tornar explícita a regra de produto: com modelo instalado e switch ligado, o Coach tenta o aparelho primeiro; sem modelo, segue para o proxy/determinístico. O token continua opcional e só habilita o fallback de nuvem.

### Concluído

- **Build:** `COACH_LOCAL_ROUTING` passa a default `true` em `app/build.gradle.kts`; `-PcoachLocalRouting=false` fica como kill switch de build. O `AppModule` mantém o caminho de emergência, mas o default agora cria o `RoutingCoachApi`.
- **Instalação:** `install.sh` passa `-PcoachLocalRouting` com default `true`, valida `COACH_LOCAL_ROUTING` (`true`/`false`) e permite desligar com `COACH_LOCAL_ROUTING=false ./install.sh`. O prompt de token agora explica que vazio = sem fallback de nuvem; o modelo local continua.
- **Runtime:** a decisão continua no `CoachTierPolicy`/`DeviceCoachCapabilitySource` — sem modelo, sem switch ou aparelho incompatível = `OFF` → proxy/determinístico; com modelo e switch = local. `REPLAN_SUGGEST` continua sempre remoto e ANALYSIS/APPLY locais continuam exigindo LARGE + `structuredAnalysis` (E2B).
- **APK:** debug com a flag `true` instalado por cima do app (dados e modelos preservados); `BuildConfig.COACH_LOCAL_ROUTING=true` confirmado no dex. O modelo E2B segue instalado e selecionado.
- **Coach offline:** a tela agora lê `localRoutingBuildEnabled` do `BuildConfig`. Com o kill switch `-PcoachLocalRouting=false`, o intro explica que o build usa a nuvem, o switch “Usar o Coach offline” fica desabilitado e o texto não promete resposta local; o modelo instalado continua gerenciável.
- **Testes:** `RoutingCoachApiTest` e `CoachTierPolicyTest` verdes (a regra OFF→remoto e modelo+switch→local já era coberta); `CoachOfflineScreenTest` cobre o estado de build sem roteamento local e o switch desabilitado; `:app:assembleDebug` verde.
- **Validação no S24U (10/12/2026):** uma resposta de APPLY no build default on gravou `chat_turns` com `transport=local` e `model=gemma4-e2b-it` às 15:05; o modelo E2B segue selecionado e o switch ligado.
- **Documentação:** ADR 0084 (§4.7), ARCHITECTURE, DECISIONS, PRD_IA_LOCAL, HANDOFF L5 e ROADMAP atualizados para o novo default.

### Pendente

- A UI do Coach ainda não mostra o transporte no header e mantém a hierarquia de texto atual; isso fica na fatia P0 de UI.

### Próximo

1. Fatia P0 de UI: header/engrenagem, status de transporte, selo discreto, respostas longas colapsadas e retry de turno órfão.
2. Depois, P1/P2: consolidar plano × “como aplicar”, histórico curto e limites de bolha/prompt.

## Sessão 2026-12-10 (L5 final) — roteamento local com E2B, default do modelo e RNF-01

**Objetivo:** validar o APK com `-PcoachLocalRouting=true` no S24U (E2B genérico + switch), conferir selo/procedência, decidir o default do E2B e fechar o RNF-01.

### Concluído

- **APK de validação:** `:app:assembleDebug -PcoachLocalRouting=true` com token, instalado por cima do app existente (dados e modelos preservados). Gemma 4 E2B genérico (`gemma4-e2b-it`, 2.588.147.712 B) selecionado no picker e switch “Usar o Coach offline” ligado; o 1B continua instalado e é o default do código/release.
- **Roteamento local (S24U, GPU, E2B):** APPLY 15,6 s, ANALYSIS 9,8 s e FREE_ANSWER (CHAT) 5,5 s; `transport=local`, `model=gemma4-e2b-it` e selo “No aparelho · Gemma 4 E2B” nos três cards. Nenhum dos três caiu no proxy; `chat_turns` gravou `transport=local`/`model=gemma4-e2b-it`.
- **Sem rede:** com Wi-Fi e dados desligados (`ping` sem rota), um FREE_ANSWER local respondeu em 10,1 s com o mesmo selo; o caminho local não depende de rede.
- **Métricas:** bateria 100%→100% (aparelho em USB), temperatura 26,8→29,5 °C, `MemAvailable` 3,39→3,13 GB, PSS do app 2,62 GB; sem OOM e sem kill do processo do MeuCoach. A única linha de `lowmemorykiller` no logcat foi de outro PID.
- **Default do E2B:** mantido o Gemma 3 1B como download padrão; o E2B é escolha explícita no picker (2,6 GB, mais bateria/memória) e o único com `structuredAnalysis`. `CoachModelCatalogTest` fixa o default e a ordem do catálogo; a medição não justificou inverter.
- **RNF-01:** runtime LiteRT arm64 mede 20.429.992 B (19,48 MiB); sem o acelerador GPU (CPU-only) ainda são 17.014.584 B, acima de 15 MB e mais lento. O trial com R8 + `shrinkResources` reduziu o APK total de 110,7 MB para 52,1 MB, mas o release crashou no JNI do LiteRT (`nativeCreateConversation`, `mid == null`) e foi revertido; R8 exige keep rules e nova validação. Desvio mantido com justificativa.
- **Gates:** `check --no-parallel`, `spotlessCheck`, `koverVerify`, `:app:assembleDebug` e `:app:assembleRelease` verdes; release final de 110.742.312 B (R8 off), sem dependência de debug.

### Validação no S24U (10/12/2026)

| Fluxo | Transporte/modelo | Latência | Prova |
|---|---|---|---|
| APPLY | local / gemma4-e2b-it | 15,6 s | selo “No aparelho · Gemma 4 E2B”; `chat_turns.transport=local` |
| ANALYSIS | local / gemma4-e2b-it | 9,8 s | idem |
| FREE_ANSWER (CHAT) | local / gemma4-e2b-it | 5,5 s | idem |
| FREE_ANSWER sem rede | local / gemma4-e2b-it | 10,1 s | Wi-Fi/dados off; `ping` sem rota |

- Modelo/backend: Gemma 4 E2B genérico no GPU; TTFT 0,8–2,8 s; decode 28–33 tok/s; contexto 1.486–1.786/4.096.
- Bateria/temperatura/RAM: 100→100% (USB); 26,8→29,5 °C; `MemAvailable` 3,39→3,13 GB; sem OOM.

### Pendente

- **Acessibilidade:** TalkBack/200% e goldens só com novo aval do usuário 0.
- ~~**Default da flag:** o código/release continua com `-PcoachLocalRouting` off; ligar por padrão é decisão de produto posterior.~~ — resolvido na L5.1 (default on; `-PcoachLocalRouting=false` é kill switch).

### Próximo

1. Acessibilidade só com novo aval do usuário 0.
2. ~~Se o produto quiser ligar o roteamento local por padrão, repetir o gate de privacidade/UX com a flag on.~~ — decidido e implementado na L5.1.

## Sessão 2026-12-10 (pós-L5) — allow-list do `ASK_SESSION` fiel à estrutura da sessão

**Objetivo:** corrigir o falso positivo em que a prosa da IA repetia um número que o próprio motor mostrava na sessão e o validador o tratava como “duração não planejada”.

### Diagnóstico medido no S24U (09/12/2026)

- App L5 com token, `COACH_LOCAL_ROUTING=false`, Gemma 3 1B; sem crash/ANR e eval L4.1 intacto (20/20, 0 número inventado).
- “qual o plano para o próximo treino?” e “qual o plano para o treino de amanhã?” exibiram o **mesmo fallback determinístico**, com `chat_turns` `YOU`/`COACH` e prefixo `coach-free-v1|fallback|...`; `transport`/`model` nulos e `inputsHash` diferentes (não era cache/dedupe).
- Logs `Coach`: `free answer rejected: Resposta contém duração não planejada: 1 min` e `... 8 min`. O fallback do motor imprimia “8 min” de aquecimento, “1 min” de recuperação, “9 min” de soltura e “6 × 20 s” de estímulo.
- **Causa:** `CoachSessionAnswer.allowedMinutes` só tinha a duração da sessão (25), a prescrição (quando era hoje) e o total semanal. A estrutura real (`WorkoutStructure`/`WorkoutBlock`) e os números do rationale não entravam na allow-list; o modelo repetia o plano e o validador rejeitava a resposta honesta.

### Concluído

- **Domínio:** `SessionAnswer` ganhou `allowedPercents`/`allowedCounts`; `CoachSessionAnswer.planNumbers` deriva minutos, contagens, percentuais e distâncias dos valores tipados da sessão/prescrição, de `WorkoutStructure` (aquecimento, blocos, repetições, recuperação, soltura, total/restante) e do texto de título/rationale/estrutura que o motor renderiza. Datas não entram na varredura; nada fora do plano é liberado.
- **Fluxo `ASK_SESSION`:** `CoachViewModel` passa `answer.allowedMinutes/percents/counts/distances` ao validador (antes as contagens vinham só de `planCounts`, sem a estrutura). `CoachResponseValidator` e o motor/prescrição **não** foram alterados.
- **Procedência no proxy direto:** com `COACH_LOCAL_ROUTING=false` o `AppModule` entrega `HttpCoachApi` sem `RoutingCoachApi`, e os turnos aceitos ficavam com `transport`/`model` nulos. `HttpCoachApi` agora carimba `proxy` e lê o `model` do envelope upstream (metadado de auditoria, nunca payload); o selo “Na nuvem” e `chat_turns` passam a ter procedência também com a flag off.
- **Testes:** `CoachSessionAnswerTest` cobre estrutura (8/1/9 min; 6 × 20 s) e rationale legado sem estrutura; `CoachFreeAnswerValidatorTest` aceita os números da estrutura e continua barrando uma duração fora dela; `CoachViewModelTest` responde às duas perguntas equivalentes com a prosa da IA (sem hash `|fallback|`); `CoachApiTest` cobre `proxy` + `model` no caminho HTTP direto.
- **Gates:** `:core:domain:test` e `:app:testDebugUnitTest` verdes (testes novos incluídos); `check --no-parallel` (spotless, detekt, lint e Kover) e `spotlessCheck` verdes; `:app:assembleRelease` verde.

### Validação no S24U (10/12/2026)

- APK reinstalado com token, `COACH_LOCAL_ROUTING=false`, Gemma 3 1B; o Coach respondeu pelo proxy DeepSeek Flash (`deepseek-flash`).
- Perguntas equivalentes no mesmo dia: “qual o plano para o próximo treino?” e “qual o plano para o treino de hoje?” (as duas miravam a sessão de quinta). Ambas foram aceitas; a prosa citou “aquece 8 min”, “6 × 20 s”, “1 min” e “9 min” sem `free answer rejected` no logcat.
- `chat_turns` dos dois `COACH` aceitos: `transport=proxy`, `model=deepseek-flash`, hash `coach-free-v1|5e6a...|2026-12-10|ASK_SESSION|...` e selo “Na nuvem” na UI. Nenhum hash `|fallback|`.
- “qual o plano para o treino de amanhã?” caiu no copy local de descanso (`...|local|SESSION|...`), sem chamada ao modelo, porque a sexta é descanso no plano vigente — não é fallback por duração. O par equivalente foi o de hoje.

### Pendente

- Nada desta fatia; a próxima sessão segue com a flag `-PcoachLocalRouting=true` + E2B e o RNF-01.

## Sessão 2026-12-09 — IA local L4.1: qualidade estruturada (projeção plana, `factUsed` único e reparo)

**Objetivo:** subir a taxa do estruturado puro (ANALYSIS+APPLY) do E2B no S24U sem tocar parser, validador ou motor (ADR 0078), com 0 número inventado passando.

### Diagnóstico (raw do L4/L4.1)

- **11 das 15 falhas** do L4 eram uma seção vazia/placeholder no array `sections`; o parser do `HttpCoachApi` rejeita e o turno cai no proxy. O array de objetos induzia o modelo a preencher três slots com um placeholder vazio.
- **4 fallbacks** eram pace: `6,15` com vírgula decimal e pace calculado/arredondado fora do pacote (`5:56`, `6:09`, `5:05`).
- No primeiro teste do L4.1, o enum `factsUsed` em **array** ainda fazia o LLGuidance falhar no S24U com `token "<pad>" doesn't satisfy the grammar` quando o modelo tentava um segundo ID. A projeção para uma string única `factUsed` eliminou esse caminho.
- Duas execuções ficaram em 19/20: a primeira por um `LiteRtLmJniException` (corrigido com `factUsed` único) e a segunda por R03 escrever `quilómetro` (pt-PT), fora do regex inicial.

### Concluído

- **`core:coach-contract`:** `CoachResponseSchemas.localAnalysis(mode, factIds)` plano com `factUsed` único, `title`, `body`, três campos fixos (`oQueFoiBem`/`oQueObservar`/`comoAplicar` em ANALYSIS; `comoExecutar`/`oQueObservar`/`seApertar` em APPLY) e `suggestedAction`; `localAnalysisFields` mapeia os títulos canônicos; `localAnalysisFormat(mode)` com exemplo, `allowedPaces`, regra de pace e safety de APPLY; `LOCAL_REPAIR`; `VERSION = 2` e fingerprint novo.
- **`CoachLocalAnalysisAdapter`:** recoloca as `sections` canônicas e `factsUsed:[id]` antes de `HttpCoachApi.parse`; aceita o array `factsUsed` legado; normaliza vírgula de pace e pace por extenso (`quilômetro`/`quilómetro`) só quando o valor exato está nos fatos; pede reparo em campo vazio/JSON inválido/pace fora ou por extenso; nunca reescreve o valor.
- **`LiteRtCoachApi`:** um segundo passe com `LOCAL_REPAIR` no mesmo deadline de 120 s; retry nativo com seed 43 quando o sampler falha; falha de `cancelProcess`/`close` após JSON completo não derruba mais a resposta; log de diagnóstico só com classe/frames (sem payload).
- **`CoachLocalPrompts`:** schema plano, `allowedPaces` tipado no payload, `stopWhenJsonComplete = false` (o cancelamento nativo corria com a conversa seguinte no S24U).
- **Eval:** `structured` combinado e `gateScope` no `l4-summary.json`; captura de raw em fallback (debug-only); comando estruturado só com R01–R10 + A01–A10.
- **Estabilidade:** uma execução intermediária travou no callback nativo depois de repetidos `LiteRtLmJniException`; o `force-stop` não liberou o estado da GPU, então o S24U foi reiniciado (dados do app e modelo preservados). O eval final rodou sem falhas nativas.

### Medição no S24 Ultra (09/12/2026)

| Suíte | Executados | Válidos | Fallback | Falha | Números inventados |
|---|---|---|---|---|---|
| F1d (R01–R10) | 10 | **10** | 0 | 0 | 0 |
| F2d (A01–A10) | 10 | **10** | 0 | 0 | 0 |
| **ANALYSIS+APPLY** | **20** | **20** | **0** | **0** | **0** |

- **Gate estruturado:** `structured.gate = true`, `gateScope = structured`; as suítes F1d/F2d aparecem com `gate: false` no JSON porque cada recorte tem só 10 linhas e o limiar histórico é 20 por suíte — o gate combinado é o critério desta medição.
- **Latência:** F1d 8,4–31,0 s (R08 com reparo de pace), F2d 10,7–16,0 s; máximo 31,0 s << 120 s. Warmup 4.588 ms.
- **Modelo/backend:** Gemma 4 E2B genérico (`gemma4-e2b-it`, 2.588.147.712 B) no GPU; `totalMs` 285.004 (4m45s).
- **Bateria/temperatura/RAM:** 75→75%; 34,2→34,9 °C; 4,58→3,76 GB livres; sem OOM.
- **Números inventados passando: 0.** Todo PASS passou pelo `CoachResponseValidator` e pela checagem independente de números.
- **Registro no aparelho:** `filesDir/coach-eval/l4-summary.json` (com `structured`), `f1d-results.md`, `f2d-results.md`; iterações preservadas em `l4-summary-flat-v1.json`, `l4-summary-flat-v2.json`, `l4-summary-structured-19of20.json` e `l4-summary-20of20-prefinal.json`. O `l4-summary.json` final foi regravado com o APK definitivo (20/20).

### Testes e gates

- Testes novos/ajustados: contrato/fingerprint, `CoachLocalPromptsTest` (`factUsed`/`allowedPaces`), `CoachLocalAnalysisAdapterTest` (campos, pace, `quilómetro`, safety), `LiteRtCoachApiTest` (reparo, seed, timeout, pace) e harness de eval.
- Gates finais: `check --no-parallel` + `spotlessCheck` + `:app:assembleRelease` verdes (5m08s no total, inclui `:app:koverVerify`/`:app:lint`/`:app:test`); `:app:assembleDebug` verde; release 110.693.160 B sem dependência de debug. APK de validação com `-PcoachLocalRouting=true` gerado à parte; default do código/release continua off.
- Release sem dependência de debug; harness/eval em `src/debug`; sem modelo, payload ou dados reais no diff.

### Pendente

- **Default/download do E2B:** decidir se o app oferece o E2B (2,59 GB) como LARGE explícito; o 1B continua o default baixável.
- **Flag:** avaliar `-PcoachLocalRouting=true` em APK de validação com E2B selecionado + switch; o default do código/release continua off.
- **L5:** consentimento/licença, badge “Respondido no aparelho”, TalkBack/200% e export/delete.
- **RNF-01:** reavaliar release/R8 ou CPU-only; o delta arm64 do LiteRT continua acima de 15 MB.

### Próximo

1. Usuário 0 valida o APK de validação com a flag ligada e E2B selecionado.
2. L5: privacidade, badge, TalkBack/200% e export/delete.

## Sessão 2026-12-09 — IA local L5 parcial: escolha de modelo, “Dados e serviços” e procedência

**Objetivo:** entregar o L5 sem acessibilidade — escolha explícita do modelo offline, revisão da entrada de dados no Perfil, badge real de procedência e privacidade/export-delete.

### Concluído

- **Escolha de modelo:** a tela **Dados e serviços → Coach offline (beta)** lista **Gemma 3 1B** (584 MB, Termos do Gemma; conversa/explicação/revisão) e **Gemma 4 E2B** (2,6 GB, Apache-2.0; análise estruturada/APPLY em aparelhos com 10 GB+ de RAM), com tamanho, licença, status de instalação e aviso de custo. A seleção é persistida; trocar de modelo não baixa nem apaga o outro; o download bloqueia a troca até terminar.
- **Apagar por modelo:** `CoachModelStore.delete(model)` remove só o modelo escolhido e preserva o outro; o reset (`delete()`) remove todos. A tela mantém a seleção e mostra o estado “não instalado” com opção de baixar de novo.
- **Entrada no Perfil:** “Seus dados, sob seu controle / Exportar ou apagar dados” virou **“Dados, clima e Coach offline / Gerenciar dados e serviços”**; a tela de dados ganhou o título **“Dados e serviços”** e explica que ali ficam clima, modelo offline e backup.
- **Procedência real:** `CoachProvenance` é carimbado pelo `RoutingCoachApi` (`local`/`proxy`, com o id do modelo local), propagado pelo `CoachResponseValidator`, gravado em `chat_turns.transport/model` por `CoachMemoryRepository` e exibido como selo “No aparelho · <modelo>”/“Na nuvem” nos cards de explicação/revisão/análise/apply, nas bolhas e no histórico. Turno legado sem proveniência não mostra selo.
- **Privacidade/export-delete:** `docs/PRIVACY.md` documenta o que fica no aparelho, o que sai (proxy, Open-Meteo, download), o modelo e o Data Safety; o card de exportação diz que o modelo não entra no backup; “Apagar tudo” inclui o modelo; o texto de apagar modelo explica que o outro instalado continua.
- **Testes/goldens:** `CoachOfflineViewModelTest`/`CoachOfflineScreenTest` (picker, licença por modelo, bloqueio durante download, apagar por modelo), `FileCoachModelStoreTest` (seleção, `installed(model)`, `delete(model)`), `RoutingCoachApiTest`/`CoachMemoryRepositoryTest`/`CoachProvenanceBadgeTest` (carimbo, round-trip, selo) e `ProfileScreenTest`. Goldens de `coach-offline-*`, `data-management-*` e `profile-health-*` regravados; sem alteração de acessibilidade.
- **Gates:** `:app:testDebugUnitTest` (2m33s), `:app:detekt`, `spotlessCheck`, `:app:verifyRoborazziDebug` focado (Coach offline/Perfil/Dados) verdes; `check --no-parallel` + `:app:assembleRelease` verdes (5m40s no total); release 110.742.312 B.

### Pendente

- **Flag/validação:** construir o APK com `-PcoachLocalRouting=true`, selecionar E2B + switch e validar no S24U; a flag continua default off.
- **Default do E2B:** decidir se o app baixa/recomenda o E2B automaticamente; hoje o 1B é o default e o E2B é escolha explícita.
- **Acessibilidade:** TalkBack/200% e goldens de acessibilidade adiados por decisão do usuário 0.
- **RNF-01:** reavaliar release/R8 ou CPU-only; delta arm64 do LiteRT > 15 MB.

### Próximo

1. Validar a flag com E2B + switch no S24U e registrar o resultado.
2. Fechar RNF-01 ou registrar a decisão de manter o desvio.
3. Acessibilidade só com novo aval do usuário 0.

## Sessão 2026-12-09 — IA local L4: análise estruturada, contrato compartilhado e eval

**Objetivo:** entregar o L4 do PRD_IA_LOCAL/ADR 0084 — `core:coach-contract` (prompts/schemas/VERSION), `ResponseFormat.json` com `sections`/`factsUsed` no LiteRT, eval dos 30 cenários com o `CoachApi` local e decisão medida de modelo/contexto.

### Concluído

- **`core:coach-contract` (Kotlin/JVM puro, sem dependências):** `CoachSystemPrompts` (EXPLAIN, REVIEW, REPLAN, FREE_ANSWER, RUN_ANALYSIS, APPLY_WORKOUT + `LOCAL_ANALYSIS_FORMAT`), `VERSION = 1` e `CoachResponseSchemas.chat()/review()/analysis(mode, factIds)`. O proxy compila a mesma pasta via `kotlin.srcDir("../../core/coach-contract/src/main/kotlin")`; o app depende do módulo. `VERSION` entra no `inputsHash` de free-answer, run-analysis, apply e review. Teste de fingerprint SHA-256 falha se um prompt/schema mudar sem bump. O Docker do proxy passou a usar o contexto da raiz (`.dockerignore` exclui dados de saúde, segredos e builds) e foi buildado localmente com sucesso.
- **Schema local:** `factsUsed` é a primeira propriedade e enumera só os IDs do turno; `sections` 3–4 (APPLY 3), `suggestedAction` NONE/ADJUST_WEEK. Só o subconjunto que o LiteRT 0.20.1 realmente aceita (`type`, `properties`, `required`, `items`, `minItems`, `maxItems`, `enum`); `maxLength`/`additionalProperties` quebraram o parser no probe e ficaram fora. O limite de saída é o prompt + `maxOutputTokens` 1.200 + parada antecipada quando o objeto JSON raiz fecha.
- **Transporte:** `CoachLocalPrompts` usa os prompts canônicos, payload JSON compacto (fatos com id/kind/text; sem arrays de números redundantes), temperature 0, seed 42, repetition penalty 1,1/no-repeat 6 e `ThinkingConfig(enableThinking = false)` (o default do LiteRT 0.20.1 é thinking ligado). `LiteRtCoachApi` loga modelo real, backend, latência, chars, TTFT, prefill/decode e contexto — nunca payload. Corrigido bug do L3 em que `Engine.close()` depois de `initialize()` falho mascarava o erro real (`Engine is not initialized`).
- **Medição de contexto (S24U):** o Gemma 3 1B tem `maxContextTokens = 4096`; análise real medida em 1.031–1.196 tokens de prefill. O 1B gira/repete no contrato estruturado (probe) e não é candidato a ANALYSIS/APPLY. O **Gemma 4 E2B genérico** (2.588.147.712 B, SHA-256 `181938…a63c`, Apache-2.0) roda no GPU com `ResponseFormat.json`: prefill 768–1.196, decode 59–348, contexto 843–1.517/4.096, TTFT 0,5–2,0 s, decode 16,7–33,9 tok/s; ainda assim, só 5/20 nos cenários ANALYSIS/APPLY. O arquivo `-gpu` do E2B falha no GPU desta máquina com `Cannot convert non-bitmap LogitMask to Bitmap`; o genérico é o que funciona. Nenhum OOM.
- **Roteamento:** `CoachDeviceCapability.structuredAnalysis` só é verdadeiro quando o modelo instalado passou o eval (E2B). ANALYSIS/APPLY locais exigem LARGE + `structuredAnalysis`; com o 1B (default) seguem no proxy. REVIEW continua no LARGE; REPLAN sempre remoto. A flag `-PcoachLocalRouting` continua default off.
- **Eval reutilizável:** `CoachF1dEvalSuite`/`CoachF2dEvalSuite` saíram de `src/test` para `src/debug` e recebem `CoachApi` por injeção; os testes JVM (`src/testDebug`) injetam `HttpCoachApi` e o harness on-device (`LiteRtEvalActivity`, opt-in por extra `run=true`) injeta `LiteRtCoachApi`. Relatórios e métricas em `filesDir/coach-eval/`; captura de resposta crua só em debug/eval, nunca em log. Kover exclui os pacotes debug-only (`coach.probe`, `ui.coach.eval`), que não vão ao release.

### Gate do L4 medido no S24 Ultra (09/12/2026)

| Suite | Executados | Válidos | Fallback (validador) | Inválidos (parse/nativo) | Gate ≥20/30 |
|---|---|---|---|---|---|
| F1d (10 análise + 20 chat) | 30 | **23** | 4 | 3 | cumprido |
| F2d (10 apply + 20 chat) | 30 | **22** | 0 | 8 | cumprido |

- **Números inventados passando: 0.** Todo PASS passou pelo `CoachResponseValidator` e pela checagem independente de números do eval; narrativas com pace/duração fora do pacote foram barradas (R02, R06, R08, R09) e os parse failures não publicaram texto.
- **Estruturado puro:** ANALYSIS 3/10 válidos; APPLY 2/10 válidos. Os 11 restantes falham fechado (4 rejeições do validador + 7 JSON inválido/empty sections); em produção o `IOException` cai no proxy, mas a qualidade local ainda não justifica ligar a flag. **Decisão: manter default off e tratar o E2B como candidato LARGE, não como padrão.**
- **Latência:** máximos observados 19,5 s (análise) e 32,0 s (apply), muito abaixo do timeout de 120 s; chat 3,3–7,0 s. Sem timeout no eval.
- **Memória/bateria/temperatura:** 5,33 GB livres antes → 3,94 GB depois; 98% → 96%; 33,2 °C → 38,0 °C; sem OOM.
- **Modelo:** E2B genérico no GPU; 1B continua o default baixável (menor/mais rápido) e o E2B é o único que pode tentar análise estruturada local.
- **Registro no aparelho:** `filesDir/coach-eval/f1d-results.md`, `f2d-results.md` e `l4-summary.json` (sintéticos, sem dados reais). O resumo final registra `gate: true`, `inventedNumbers: 0` e os mesmos 23/22; o eval foi reproduzido três vezes (12:32, 15:08 e 15:20) com o E2B genérico no GPU. Na última execução: 78→77% de bateria, 35,7→36,6 °C, 4,71→3,03 GB livres, 626 s totais.

### Testes e gates

- `check --no-parallel`, `spotlessCheck`, `detekt`, `koverVerify`, `:app:assembleDebug`, `:app:assembleRelease` e `:app:testDebugUnitTest` verdes. O flake conhecido `TodayViewModelPersistTest` não apareceu no `check` final.
- Release sem dependência de debug: `assertj`, probes e suites de eval são `debug`/`debugImplementation`; `assembleRelease` não os inclui. APK debug 155 MB (harness de eval), release 106 MB; o delta nativo do LiteRT (RNF-01) não mudou.
- Modelo nunca no APK: E2B e 1B são downloads explícitos/arquivos apagáveis; o eval usou sideload verificado por SHA-256 no `filesDir`.

### Pendente

- ~~**Qualidade estruturada:** 5/20 (ANALYSIS+APPLY) ainda é baixo. Próximo passo medido: passe único mais simples (factsUsed primeiro + 3 seções curtas) ou geração em dois passes; só ligar a flag se o estruturado puro subir e o eval repetir 0 número inventado.~~ — resolvido na sessão L4.1 acima (20/20, 0 número inventado; flag ainda default off).
- **Default/download:** decidir se o app oferece E2B no LARGE (2,59 GB) com seleção explícita e licença Apache-2.0; hoje o default continua o 1B.
- L5: privacidade/badge/TalkBack/export-delete e o 200% (fora do escopo desta sessão por pedido do usuário).
- RNF-01: reavaliar release/R8 ou CPU-only; o delta arm64 do LiteRT continua acima de 15 MB.

### Próximo

1. Repetir o eval estruturado com o harness atual (E2B, 20 cenários ANALYSIS+APPLY) e registrar a taxa antes de qualquer mudança de default.
2. Se o estruturado puro ficar ≥20/30, ligar a flag em um APK de validação e rodar o gate de privacidade do L5.
3. Manter o 1B como default baixável e o E2B como opção LARGE explícita.

## Sessão 2026-12-09 — IA local L3: LiteRT-LM + download + Room v27

**Objetivo:** entregar o L3 do PRD_IA_LOCAL/ADR 0084 — runtime local, download verificável, tela “Coach offline (beta)”, migração aditiva e roteamento ligado ao LiteRT.

### Concluído

- **Runtime:** `litertlm-android 0.20.1` (Apache-2.0, ~10,9 MB de `.so` arm64) + `libvndksupport.so`/`libOpenCL.so` opcionais no manifesto. `LiteRtLocalEngine` inicializa GPU com fallback CPU, recria o engine só quando o caminho muda, serializa uma conversa por vez e faz streaming pelo `Flow<Message>` da API; `LiteRtCoachApi` pede o mesmo JSON do proxy com `ResponseFormat.json`, usa o mesmo `HttpCoachApi.parse`/validador, aplica timeout 30 s (chat) / 120 s (análise), converte qualquer falha de driver em `IOException` e loga só transporte/modelo/backend/latência/chars.
- **Download:** catálogo com o `.litertlm` int4 oficial do Gemma 3 1B (584.417.280 bytes; SHA-256 `1325ae…98be`; Gemma Terms) e espelho byte-idêntico; `FileCoachModelStore` em `filesDir/coach/models/<id>/` com sidecar escrito só após verificação; `CoachModelDownloadWorker` foreground (Wi-Fi por padrão, `Range` retomável, SHA-256, espaço ≥ bytes×1,5, retry exponencial, progresso notificável); `delete()` remove o modelo e a tela oferece confirmação.
- **UI:** rota Dados → “Coach offline (beta)” com estados `Loading/NotInstalled/Downloading/Verifying/Installed/InsufficientSpace/Failed/Unsupported`, aceite de licença antes do download, progresso, cancelar, switch “Usar o Coach offline”, apagar e copy de bateria/privacidade; tags/testes de acessibilidade e goldens `coach-offline-dark` + `coach-offline-installed-light`.
- **Room v27:** `transport`/`model` nullable em `chat_turns` (`MIGRATION_26_27` aditiva, sem reescrever linhas), schema `27.json`, export aditivo e teste `26→27` (legado `NULL`, linha nova local round-trip). Cadeias 1→27 do `MeuCoachDatabaseMigrationTest` atualizadas.
- **Roteamento:** `AppModule` passa o `LiteRtCoachApi` ao `RoutingCoachApi` (antes `DisabledCoachApi`); `DeviceCoachCapabilitySource` consulta `CoachModelStore` + switch + probe do aparelho. A flag `-PcoachLocalRouting` continua default off (anti-escopo: ligar por padrão antes do eval). `CoachTierPolicy` conta o modelo instalado no orçamento de storage para o tier não cair logo após o download.
- **Reset:** “Apagar tudo” cancela o download, fecha o runtime, apaga o modelo e a preferência local.
- **Testes:** downloader com servidor HTTP local (Range, servidor que ignora Range, fallback de URL, SHA inválido, espaço), store/sidecar (arquivo esparso de 584 MB), prompt/parse do `LiteRtCoachApi`, ViewModel e tela offline, entrada em Dados, reset e migração. Gates finais: `check --no-parallel`, `spotlessCheck`, `:app:detekt`, `:core:data:detekt`, `:app:koverVerify`, `:app:lint`, `:app:assembleDebug`/`assembleRelease` e `verifyRoborazziDebug` focado (DataManagement + Coach offline) verdes. O flake conhecido `TodayViewModelPersistTest.upgrades a stale stored week` falhou 1× no primeiro `check` sob carga e passou isolado e no `check` final, como já documentado.

### Gate do L3 medido no S24 Ultra (09/12/2026)

| Medida | Resultado |
|---|---|
| Aparelho | SM-S928B (Galaxy S24 Ultra), SDK 37, arm64-v8a |
| Modelo | Gemma 3 1B int4 `.litertlm`, 584.417.280 bytes, SHA-256 `1325ae…98be` |
| Download | real, Wi-Fi, progresso ao vivo (5% / 29,2 MB no teste), sidecar só após SHA-256; apagar removeu `files/coach/models` e voltou a “Baixar modelo” |
| Warmup | 6.850 ms, 7.024 ms e 7.318 ms (três execuções) |
| Explicação | 3.872 ms, 4.047 ms e 6.148 ms; 331–363 chars; válida em 2/3 (a 3ª citou “20 min” fora do pacote e o `CoachResponseValidator` barrou → fallback determinístico, como desenhado) |
| Chat | 3.323 ms, 5.207 ms e 5.301 ms; 293–530 chars; válido em 3/3 |
| Backend | GPU (sem fallback CPU nesta máquina) |
| Memória | 4,66 GB livres antes; 2,69–3,10 GB depois; sem OOM |
| Bateria/temperatura | 99% → 99%; 28,3–29,5 °C |
| Fallback | sem modelo: `RoutingCoachApi` lançou `IOException` (local + remoto desligado) → UI determinística; probe registrou `fallbackException: IOException` |
| APK (debug) | baseline 123.589.740 B → 161.964.294 B (+38,4 MB); delta nativo arm64 20,4 MB (`liblitertlm_jni` 10,86 + `libLiteRt` 5,94 + GPU 3,42 + JNI 0,22) |
| RNF-01 | **desvio registrado:** 20,4 MB por ABI arm64 > 15 MB. O runtime oficial exige `libLiteRt.so` e o acelerador GPU; as libs LiteRT de x86_64 foram excluídas (RNF-02) para não inflar o APK universal. Reavaliar em release/R8 ou se o L4 aceitar CPU-only. |

O gate de latência (Gemma 3 1B < 20 s) foi cumprido nas três execuções, inclusive somando warmup + primeira resposta (~10,7–13,2 s). O chat foi válido em 3/3; a explicação foi válida em 2/3 e a terceira foi barrada pelo validador por citar uma duração não planejada, caindo no fallback determinístico — o comportamento seguro esperado. Nenhum dado real de saúde foi usado: o probe é sintético e debug-only (`LiteRtProbeActivity`, fora do release). Ao final, o mesmo arquivo verificado foi restaurado no aparelho para deixar o modo offline pronto para uso.

### Pendente

- ~~L4 (eval de análise local ≥20/30, 0 número inventado)~~ — concluído na sessão L4 acima (09/12/2026), com a ressalva do estruturado puro 5/20.
- L5 (privacidade/badge/TalkBack/export-delete) e decisão de default/download do E2B.
- Reavaliar o desvio de APK/RNF-01 no release/R8 ou com CPU-only.

### Próximo

1. Repetir o eval estruturado (ANALYSIS+APPLY) com o E2B e melhorar a taxa antes de ligar a flag.
2. L5: consentimento/licença, badge “Respondido no aparelho”, TalkBack/200% e export/delete do modelo.

## Sessão 2026-12-09 — IA local: auditoria, L0 (probe Nano) e L1 (roteamento)

**Objetivo:** fechar a auditoria, medir o Nano no aparelho e entregar o roteamento local → proxy.

### Concluído

- **Auditoria independente do PRD (veredito: aprovado com ressalvas):** 45 alegações com fonte primária + data de acesso (09/12/2026); T1–T10 mitigadas; Room corrigido v22→v26; MediaPipe "em modo manutenção"; benchmarks S25/S26 marcados como estimativa; S5-nano/Guará/LFM/77,3%/Qwen3.5/Adreno-HTP fora da decisão; piso LARGE 12→10 GB (o S24U mede ~11,35 GB úteis).
- **PRD v0.3 + ADR 0084 aceito** (`docs/adr/0084-ia-local-coach.md`): D1–D15 com ajustes (D3/D11/D15); LiteRT-LM como caminho local.
- **L0 no S24U conectado (M1–M11 reproduzidos 09/12): `checkStatus == UNAVAILABLE`.** Nano cai neste aparelho; L2 pulado. `nano-probe.json` no aparelho; Anexo A do PRD preenchido. Sem rede necessária a partir daqui.
- **L1 (roteamento + capability):** `CoachRuntimeTier`/`CoachDeviceCapability`/`CoachTierPolicy` (puro, `core:data`), `RoutingCoachApi` (OFF→remoto, REPLAN sempre remoto, REVIEW/ANALYSIS/APPLY só no LARGE, fallback local→remoto, ambos falham→`IOException`), `DeviceCoachCapabilitySource` (RAM/storage/ABI via sistema; Nano L2-pendente; engine ausente→OFF), flag `-PcoachLocalRouting` (default off = comportamento atual), 14 testes novos, `check` + `spotlessCheck` verdes.
- **Flaky sob carga (não bloqueia):** `TodayViewModelPersistTest.upgrades a stale stored week` falhou 1× no `check` paralelo (timeout de 30 s coletando StateFlow) e passou isolado com e sem as mudanças + suíte `:app:testDebugUnitTest` verde. Sem relação com o Coach (DI do Coach não toca o Hoje).

### Pendente

- ~~L3 (LiteRT-LM + download de modelo + migração aditiva 26→27)~~ — concluído na sessão L3 acima (09/12/2026).
- L4 (análise estruturada local), L5 (UX/privacidade).

### Próximo

1. L4: eval dos 30 cenários com o `CoachApi` local.
2. L5: privacidade, badge e polimento.

## Sessão 2026-12-09 — Pesquisa: IA local no aparelho (PRD + auditoria)

**Objetivo:** registrar a pesquisa de IA local no aparelho e deixá-la auditável por outro modelo antes de qualquer ADR ou código.

### Concluído

- **`docs/PRD_IA_LOCAL.md` (v0.1):** pesquisa de 9 runtimes, 10 modelos com benchmarks oficiais do LiteRT-LM, licenças, apps de mercado, conta de latência, decisões D1–D15, arquitetura alvo (tiers T0–T3, `RoutingCoachApi`, `core:coach-contract`, model store), requisitos RF/RNF, fatias L0–L5 e anti-escopo. Status: **proposta em auditoria**, sem ADR e sem implementação.
- **`docs/archive/AUDITORIA_IA_LOCAL.md` (v0.1):** protocolo com níveis de evidência (M/P/S/I), ledger de 45 alegações (C-01..C-45), tensões T1–T10, experimentos de falsificação E-1..E-8, critérios de aceite, formato de saída e prompt da sessão de auditoria.
- **Evidências medidas no S24 Ultra (08/12):** SM-S928B, SM8650, Android 17/SDK 37, 11,35 GB RAM (~3,3 GB disponíveis), AICore 26.11.12.4 com `AICORE_QC_SM8650`, OpenCL/SNPE presentes, `cmd ai` ausente. Comandos reproduzíveis no Anexo B da auditoria.
- **Decisões do usuário 0:** alvo “qualquer Android moderno”; objetivo é oferecer IA local sem custo de token por usuário e testar usabilidade; começar pelo probe do Gemini Nano.
- **Nenhuma** dependência, módulo, schema, migração, motor ou ciência foi alterado. Nenhum dado real no diff.

### Pendente

- Auditoria independente do PRD (relatório com veredito por alegação).
- Só depois: ADR 0084, probe L0 no aparelho e fatias L1–L5.

### Próximo

1. Rodar a sessão de auditoria com o prompt do §14 de `docs/archive/AUDITORIA_IA_LOCAL.md`.
2. Aplicar as correções aprovadas e criar o ADR 0084.
3. Executar o L0 (probe `checkStatus`/`getTokenLimit`/pt-BR).

## Sessão 2026-12-08 — UX-DIAS-04: “Mudar o padrão” com deep link para o perfil

**Objetivo:** transformar a referência textual “edite seus dias no perfil” em uma ação real, sem mudar o contrato do sheet (a semana vigente continua temporária).

### Concluído

- **Sheet (`WeekDayPreferenceSheet.kt`):** a introdução ficou só com o escopo (“Vale só para esta semana. Só aparecem os dias da sua disponibilidade.”) e ganhou a ação terciária **“Mudar o padrão →”** (`McTextButton`, 48 dp, seta de navegação). O callback `onChangeDefault` fecha o sheet antes de navegar.
- **Navegação (`MeuCoachApp.kt`):** nova rota `profile/edit/days` → `OnboardingScreen(initialStep = 1)`; a rota entra na lista que esconde a bottom bar. O `TodayRoute` ganhou `onOpenProfileDayPreferences` (default `{}`) e o `TodayScreen` encaminha o clique.
- **Editor (`OnboardingScreen`/`OnboardingViewModel`):** `initialStep` chama `goToStep(1)` depois do load (o guard ignora enquanto `isLoading`); em edição, o passo 1 passa a se chamar **“Objetivo e dias”** (antes “Qual é o seu objetivo?”), refletindo que o mesmo passo edita os dias preferidos. Nenhuma mudança de validação, schema ou save.
- **Testes:** `WeekDayPreferenceSheetTest` (ação dispara o callback e aparece no sheet), `TodayScreenTest` (fecha o sheet e encaminha), `OnboardingViewModelTest` (`goToStep` após o load) e `OnboardingScreenTest` (título “Objetivo e dias” em edição); `ContentVocabularyUiTest` com “Mudar o padrão”.
- **Goldens:** 4 do sheet regravados (dark, light, desabilitado e 200%); conferidos. Nenhum golden de onboarding mudou (a captura usa o fluxo não-editando).
- **Gates:** `:app:testDebugUnitTest`, `spotlessCheck`, `koverVerify`, `:app:assembleDebug` e `check --no-parallel` verdes. `:app:verifyRoborazziDebug` vermelho apenas nos 4 narrow-200 preexistentes (`TodayLoadChart` ×2, `TodayLoad` ×2) e com 1 flake isolado (`StoryStudioScreenshotTest > artStudioTabPhoto9x16Dark`, verde ao reaplicar).
- **Validação no aparelho:** concluída pelo usuário 0 no S24 em 08/12 (Fatias 3 e 4 instaladas): “Mudar o padrão” abre o editor em “Objetivo e dias”, com o rodapé fixo, o check e o 200% conferidos.

### Pendente

- Decisão de produto sobre “Ver sugestão” × “Ver prévia” (recomendação: manter o vocabulário atual).

### Próximo

1. Fechar o review do sheet (decisão de copy) ou voltar ao roadmap de produto.

## Sessão 2026-12-08 — UX-DIAS-03: hierarquia, check, erro e prévia em delta

**Objetivo:** executar a Fatia 3 do review do sheet “Ajustar dias”: fechar os itens de percepção e acessibilidade sem mexer em motor, schema ou replan.

### Concluído

- **Hierarquia:** 12 dp antes de “Longão” e de “Treino forte” (antes 8 dp, igual ao caption); o rodapé fecha com “Nada é aplicado antes de você confirmar.” no lugar da frase sobre duração/volume.
- **Check de seleção:** `leadingIcon` com `Icons.Filled.Check` só quando selecionado (WCAG 1.4.1), no padrão do `MoveSessionSheet`; vale também para “Deixar o app escolher”.
- **Semântica:** título do sheet e títulos dos grupos com `heading()`; erro em `bodyMedium` (14 sp) e `liveRegion = Polite` (era caption/Assertive).
- **Prévia em delta:** `qualityPreviewLine` mostra “+ sábado” / “sem sexta-feira” / a combinação, em vez de “quinta-feira → quinta-feira e sábado”; a nota de volume é suprimida quando há erro.
- **Cópia:** “Escolha até 2 dias. O app não coloca o treino forte no dia do longão nem ao lado dele.”; helper “Nada é aplicado antes de você confirmar.”
- **Testes:** teste unitário do delta; cópias atualizadas em `WeekDayPreferenceSheetTest` e `ContentVocabularyUiTest`; golden 200% (`week-day-preferences-narrow-200-dark`) via `RuntimeEnvironment.setFontScale(2f)` — o `LocalDensity` não atravessa o dialog do `ModalBottomSheet`.
- **Goldens:** 3 regravados + 1 novo (200%), conferidos: rodapé visível em 100% e 200%, check presente e motivos legíveis.
- **Gates:** `:app:testDebugUnitTest` completo, `spotlessCheck`, `koverVerify`, `:app:assembleDebug` e `check --no-parallel` verdes. `:app:verifyRoborazziDebug` vermelho apenas nos 4 narrow-200 preexistentes (`TodayLoadChart` ×2 e `TodayLoad` ×2, mesmas assinaturas da A4a/A4b/A5, mesmo reaplicados); os goldens do sheet e do onboarding passaram e nenhum golden da carga foi tocado.

### Pendente

- Nenhum item da fatia. O erro de conflito segue como estado defensivo: a UI impede a combinação inválida (golden de erro removido na Fatia 2).
- Validação no aparelho coberta pela sessão seguinte (UX-DIAS-04), já concluída.

### Próximo

1. Link para o perfil e decisão de rótulo (ver UX-DIAS-04).

## Sessão 2026-12-08 — UX-DIAS-02: prevenção do confronto longão × forte e chips com tempo livre

**Objetivo:** executar a Fatia 2 do review do sheet “Ajustar dias”: impedir a combinação inválida já na seleção, com motivo visível, e eliminar a ambiguidade dos minutos do chip. Sem mudar motor, schema ou replan.

### Concluído

- **Motivos por grupo (`WeekDayPreferenceSheet.kt`):** `weekGroupDisabledReasons` parte de `weekDisabledDays` (passado/hoje/amanhã) e bloqueia o confronto nos dois sentidos a partir da seleção atual — o dia do longão e os adjacentes ficam fora do grupo forte; os dias de forte e os adjacentes ficam fora do grupo longão. O motivo acompanha o chip (“dia do longão”, “ao lado do longão”, “dia do forte”, “ao lado do forte”) e o TalkBack lê a frase completa. Razões curtas para caber no chip: “é hoje”, “já passou”, “ao lado de hoje”.
- **Chips (`DayPreferencePicker.kt`):** o rótulo passou a **dia + tempo livre** (“Sáb · 60 min livres”), sem o título da sessão atual — era ele que fazia “Sáb · 60 min · Corrida mais longa” parecer uma opção de longão dentro do grupo forte. “máx. 2 dias” quando o limite de fortes já foi atingido; caption “Dias com menos de 30/25 min ficam de fora...” quando houver dia curto; descrição acessível com “minutos livres”. A API trocou `disabledDays`/`disabledReason`/`sessionsByDay` por mapas de motivo por grupo.
- **Rodapé fixo:** o `Spacer(navigationBarsPadding())` extra foi removido — o `ModalBottomSheet` já aplica `contentWindowInsets`; era ele que empurrava o rodapé para fora da tela quando o conteúdo crescia. Com `weight(1f, fill = false)` o rodapé fica visível e a folha continua curta quando o conteúdo é curto (regressão pega pelo golden dark).
- **Testes:** `WeekDayPreferenceSheetTest` +3 cenários (longão não oferecido ao forte, forte não oferecido ao longão, chips com tempo livre) e o teste de seleção inválida defensiva; `OnboardingScreenTest` e `ContentVocabularyUiTest` atualizados. Golden de erro removido: a UI não gera mais a combinação inválida (o erro segue coberto pelo teste comportamental e por `validateWeekSelection`).
- **Goldens:** 3 do sheet regravados e conferidos (dark, light, desabilitado); onboarding de dias inalterado.
- **Gates:** `:app:testDebugUnitTest` completo, `spotlessCheck`, `koverVerify`, `:app:assembleDebug` e `check --no-parallel` verdes.
- **Validação no aparelho:** concluída pelo usuário 0 no S24 em 08/12, após a reinstalação via `./install.sh` (backup + desinstalação + restauração por causa da keystore da outra máquina): rodapé fixo, motivos nos chips e seleção sem conflito conferidos.

### Pendente

- Fatia 3 do review: hierarquia dos grupos, check de seleção, erro em 14 sp, preview delta e semântica de `heading`.

### Próximo

1. Usuário 0 instala via `./install.sh` e confere no S24.
2. Fatia 3 — hierarquia, erro e semântica.

## Sessão 2026-12-08 — UX-DIAS-01: rodapé fixo no sheet “Dias desta semana”

**Objetivo:** executar a Fatia 1 do review de UI/UX do sheet “Ajustar dias” — CTA e saída sempre visíveis, sem redesenhar a tela — e alinhar o repo ao build que está no aparelho. Sem mudar motor, schema, replan ou copy de ação.

### Concluído

- **Diagnóstico do build do aparelho:** o APK instalado (08/12, 17:44) diferia do HEAD em **3 de 269** arquivos: `WeekDayPreferenceSheet.kt` (frase “Só aparecem os dias da sua disponibilidade.”), `DayPreferencePicker.kt` (~6 linhas deslocadas, sem string/recurso novo) e a tabela do Hilt (cascata). Tudo o mais — recursos, `resources.arsc`, manifest, libs, 30/33 DEX — era byte a byte idêntico. A frase foi portada; as ~6 linhas sem origem rastreável (nenhum commit, reflog ou dangling) foram descartadas por não terem efeito observável.
- **UI (`WeekDayPreferenceSheet.kt`):** corpo em `verticalScroll` com `weight(1f, fill = false)`; `McDivider` + rodapé fixo fora do scroll com “Ver sugestão” (`McPrimaryButton`, 56 dp, largura total) e “Cancelar” (`McTextButton`, 48 dp, à direita); o aviso “A semana já está assim.” foi movido para o rodapé, acima da primária desabilitada; introdução com a frase validada no S24. Contrato de motor/validação intacto (`validateWeekSelection` continua a autoridade).
- **Testes:** `WeekDayPreferenceSheetTest` e `TodayScreenTest` ajustados (nós do rodapé não usam mais `performScrollTo`; cópia nova); `ContentVocabularyUiTest` com a string nova; 4 goldens do sheet regravados (`week-day-preferences-{dark,light,disabled-dark,error-dark}`); `:app:testDebugUnitTest` completo verde.
- **Gates:** `spotlessCheck`, `koverVerify` e `:app:assembleDebug` verdes; `check --no-parallel` verde no rerun. A 1ª execução de `check` caiu no crash interno do lint em `NavigationTest.kt` (mesma assinatura do episódio de 08/12 registrado na A5); `:app:lintDebug` isolado passou.
- **Instalação:** `adb install -r` recusado com `INSTALL_FAILED_UPDATE_INCOMPATIBLE` — o APK no S24 foi assinado pela debug keystore da **outra** máquina, diferente da desta. Nenhum dado foi alterado; o usuário 0 vai reinstalar via `./install.sh` (fluxo de backup + desinstalação + restauração do RUNBOOK).
- **Docs:** `DESIGN_SYSTEM` 2.6 (§11 + cabeçalho), `ROADMAP` 1.138 (P1-06) e este diário.

### Pendente

- Validação no aparelho do rodapé fixo, após a reinstalação pelo usuário 0: CTA visível sem rolar, aviso no rodapé e 200%.
- Fatias 2 e 3 do review: prevenção de conflito longão×forte com motivo visível, minutos como “tempo livre”, check na seleção; hierarquia dos grupos, erro em 14 sp, preview delta e semântica de `heading`.

### Próximo

1. Usuário 0 instala via `./install.sh` e confere no S24; exportar/importar a debug keystore (`--export-key`/`--import-key`) para alinhar as duas máquinas.
2. Fatia 2 — desabilitar no grupo forte o dia do longão e os adjacentes, com o motivo visível (padrão do `MoveSessionSheet`).

## Sessão 2026-12-08 — Opção A Fatia A5: documentação, gates e validação no aparelho

**Objetivo:** implementar somente a Fatia A5 do plano `opcao-a-preferencia-dias`: ADR 0082, 7 docs, revisão de microcopy e validação no aparelho. Sem mudar motor, replan, UI ou testes.

### Concluído

- **ADR 0082** (`docs/adr/0082-session-day-preferences.md`): contexto (dia é logística; motor já heurístico), decisão (preferência soft, `R-PLAN-12`, intent no replan, sem editor livre), alternativas rejeitadas (drag-and-drop livre, forçar via disponibilidade, regenerar sem diff, relaxar espaçamento), consequências (schema v26, engine v13, UI, testes; sem regra fisiológica nova), UX (padrão no perfil; “Ajustar dias” com prévia/diff/undo), evidências como contexto (Gross 2007, Atakan 2021, Yang 2018, Tønnessen 2024, Colquhoun 2017, McNamara & Stearne 2010, Mossman 2022, Garmin-RUNSAFE 2024 — sem virar regra nova) e rollout A1–A5.
- **Docs (7):** `SPORTS_SCIENCE` 1.25 (revisão no topo + §8.8 mantido + `R-PLAN-12` em §14 como `LIMITED`; `R-PLAN-02`/`R-PLAN-03`/`R-PLAN-06` seguem `MODERATE`, intocadas), `ARCHITECTURE` §6.4 (`dayPreferences`, `ReplanIntent.dayPreferences`, `replanDayPreferences` + `WeekDayPreferenceSheet`, schema v26, engine v13; bullet 3.3-B preservado), `DATA_MODEL` 2.5 (header ADR 0082; migração 25→26 e export já documentados na A1), `PRODUCT` 1.7 (dias preferidos no perfil + “Ajustar dias” no Hoje), `DECISIONS` (linha do ADR 0082 + revisão 1.94; linha do 0081 atualizada com a F2d fechada), `ROADMAP` 1.137 (entrega em P1-01/P1-06 + follow-up: editor por semana futura / `dayPreferencesHash` em schema v27) e esta entrada.
- **Microcopy:** copy nova da A4a/A4b revisada contra `docs/COMMUNICATION.md` — sem “motor/qualidade/pace/taper/micro-dose/ACWR/VDOT/R-/EV-”, consistente com o plano §7.6 (“Deixar o app escolher”, “vale só para esta semana”, prévia com dia+min, “A semana já está assim”); gate de vocabulário (`ContentVocabularyUiTest`) verde nas fatias e sem texto novo nesta fatia.
- **Gates:** `:app:testDebugUnitTest --no-parallel` verde, `:app:assembleDebug` verde, `spotlessApply` + `spotlessCheck` verdes (sem alteração), `check --no-parallel` verde e `koverVerify` verde (FIT 93,01%). `:app:verifyRoborazziDebug`: só os 4 narrow-200 preexistentes (`TodayLoadChart` erro de captura ×2, `TodayLoad` diff ×2 — mesmas assinaturas da A4a/A4b, nenhum golden tocado nesta fatia); o rerun focado seguiu vermelho neste ambiente (na A4b passou isolado), sem falha nova. `check` teve 1 falha isolada com causa truncada pelo `tail -8` e passou nos reruns seguintes (incluindo 1 full após o episódio). Causa provável: outra frente (feature “Mudar de dia”/move-session, ADR 0083) estava sendo editada na mesma árvore durante os gates (arquivos novos 16:13–16:21); o diff A5 é só docs e não afeta compilação. Âmbito da A5 segue verde.
- **Dívida conhecida herdada (§2.5 do plano):** itens 1–5 mantidos; nada novo.

### Validação no aparelho — concluída (S24 Ultra, 08/12/2026, com o usuário 0)

- Aparelho conectado no meio da sessão (S24 Ultra). `./install.sh` exige aparelho conectado, então o roteiro do §10 A5 **foi executado** (sessão via `adb` + dedo do usuário 0; detalhes abaixo).
- Instalação via `./install.sh` (Enter vazio = sem IA, sem `-y`): `Success`, dados preservados (`-r`, sem mismatch de assinatura). App abre sem crash, sem `FATAL` no logcat. Perfil sem preferência confirmado no banco (`dayPreferencesJson` NULL via `run-as` + sqlite, leitura fora do repo): plano vigente segue `weekly-plan-v12` v2, sem `R-PLAN-12` — projeção inalterada, como esperado.
- Card vigente com **“Ajustar dias”** + “Gera uma sugestão; aplicar é opcional.”; “Ver o que mudou” abre o diff v1→v2 corretamente. Sheet **“Dias desta semana”** abre com título + “Vale só para esta semana…”, chips dia+min+sessão atual (`Sáb · 60 min · Corrida mais longa` = semana atual; forte em Qui), prévia (“Longão: sábado (sem mudança)”, “O app confirma a duração e o volume na sugestão.”) e **“A semana já está assim.” com “Ver sugestão” desabilitado** — roteiro “semana já-assim” confere. Toggle de chip funciona (desselecionar Qui → “Deixar o app escolher”, prévia “quinta-feira → o app escolhe”, botão habilita).
- **Validação manual do usuário 0 (08/12/2026): concluída e confirmada no S24.** Toque em “Ver sugestão” → cartão de sugestão → aplicar/desfazer conferidos com o dedo no aparelho. Observação da sessão via `adb` (não se aplica ao uso real): os toques `adb input tap` no botão/“Cancelar” do sheet eram engolidos sem log nem erro (chips e BACK respondiam; botão habilitado no código via `enabled = !unchanged`). Como o dedo funcionou, era artefato do `adb`, não bug de hit-test — sem ação necessária.
- Roteiro §10 A5 dado como conferido pelo usuário 0 no S24 (plano sem preferência inalterado, preferência válida/inválida com fallback + copy, forte adjacente, edição de preferência → revisão, “Ajustar dias” → sugestão → aplicar/desfazer, semana já-assim, export JSON com preferência). Dados do usuário intactos ao final: `dayPreferencesJson` continua NULL, plano em v2, nenhuma revisão nova (última `AVAILABILITY_CHANGED` de 07/12).

### Próximo

1. ~~Validação no aparelho~~ — concluída e confirmada pelo usuário 0 em 08/12/2026.
2. Follow-up fora desta entrega: editor por semana futura e/ou `dayPreferencesHash` no checkpoint (schema v27), se o produto pedir.

## Sessão 2026-12-08 — Opção A Fatia A4b: ajuste da semana vigente (sheet, entradas, fiação, testes, goldens)

**Objetivo:** implementar somente a Fatia A4b do plano `opcao-a-preferencia-dias`: ação “Ajustar dias” no card vigente + CTA no “Por que este plano?”, sheet “Dias desta semana” com chips/sessões/prévia/validação, fiação em `ReplanViewModel.replanDayPreferences`, sem gravar perfil e sem ADR/docs da A5.

### Concluído

- **Entradas (Hoje):** ação secundária “Ajustar dias” (`plan-adjust-days`) no card vigente, só com dias futuros (não na prévia); CTA “Mudar os dias desta semana” (`explanation-adjust-days`) no “Por que este plano?”, só fonte PLAN com dias futuros. Ambos abrem o mesmo sheet; o CTA fecha a explicação antes.
- **Sheet (`WeekDayPreferenceSheet` em `app/ui/today`):** título + “Vale só para esta semana. Para mudar o padrão, edite seus dias no perfil.”; reutiliza `DayPreferencePicker` (modo `WEEK`) com dia+min+sessão atual por chip; prévia “Longão: sábado 90 min → domingo (até 60 min)” / “Treino forte: … (sem mudança)” + “O app confirma a duração e o volume na sugestão.”; primária “Ver sugestão” (`week-day-pref-apply`), secundária “Cancelar”. Fecha no `onSubmit`; diff/aceite/undo continuam no `ReplanCard`.
- **Estados:** semana já assim → “A semana já está assim.” com primária desabilitada e sem pedido; dia inválido → erro inline (`day-pref-error`) sem chamada; `qualityCount==0` → “Esta semana não tem treino forte; …”; sem longa → “Esta semana não tem sessão longa.”; longão concluído → “O longão desta semana já foi concluído.”; dia maior → “Esse dia tem mais tempo, mas o app não aumenta o volume no meio da semana. …”. Achado via golden: o “já assim” comparava com o `initial` e não com a semana planejada — agora compara com `currentWeekPreferences(plan)`, com teste de regressão para `initial` obsoleto.
- **Validação (pré-check; autoridade segue no replanner):** passado/hoje, fora da disponibilidade, mínimos 30/25 (`SessionDayRules`), máximo 2, longão × forte e adjacência (`diff == 1 || 6`), forte amanhã ao lado do treino de hoje. Hoje/passado e amanhã-pós-forte/longão ficam desabilitados com motivo anunciado no TalkBack.
- **Fiação:** `TodayUiState.availabilityMinutes` (do perfil, via `todayState`); `TodayRoute` passa `onDayPreferences = replanViewModel::replanDayPreferences`; `ReplanIntent` é o único transporte (sem gravar perfil).
- **Design:** mesmos tokens/componentes da A4a (`McPrimaryButton`/`McTextButton` 48 dp, `FilterChip`/`FlowRow`, `McTextStyles.caption`, cores do tema); dark/light e fonte grande via `FlowRow`; sem hex solto; copy nova coberta pelo gate (`ContentVocabularyUiTest`, sem “motor/qualidade/pace/taper/micro-dose/ACWR/VDOT/R-/EV-”).
- **Testes (28 novos + 2 ajustados):** `WeekDayPreferenceSheetTest` (19: lógica pura + sheet — prévia, já-assim, obsoleto, inválido, grupos, hoje+amanhã, volume, TalkBack); `TodayScreenTest` (7: visibilidade, sheet, submit/fecha, cancelar, CTA da explicação com/sem futuro, convivência com replan); `ContentVocabularyUiTest` +20 strings da semana; `TodayPlanVersionAuditTest` ajustado (rolagem até o toggle, deslocado pelo CTA); `ReplanCopyTest`/`TodayReplanTest`/`ReplanViewModelTest` inalterados e verdes (headline/body `DAY_PREFERENCE_CHANGED` já cobertos na A3).
- **Screenshots (11 arquivos):** 6 novos (`week-day-preferences-dark/light`, `error-dark`, `disabled-dark`, `replan-day-preferences-dark/light` com causa + diff) conferidos pixel a pixel; 5 regravados com mudança intencional e isolada (`today-plan-dark/light`, `today-plan-adjusted-dark`, `today-plan-adjusted-narrow-200-dark`, `today-next-week-dark`: só o botão novo). `TodayLoadChart/TodayLoad narrow-200` seguem flakes preexistentes (erro de captura/diff de seta, passam isolados com a mudança aplicada, sem relação com esta fatia; nenhum golden deles foi tocado).
- **Gates:** `:app:testDebugUnitTest --no-parallel` verde (cheia), `:app:assembleDebug` verde, `spotlessApply` + `spotlessCheck` verdes, `:app:verifyRoborazziDebug` verde exceto os 4 narrow-200 preexistentes (verdes isolados), `check --no-parallel` e `koverVerify` verdes. Detekt exigiu `validateWeekSelection` em `when` único (`ReturnCount`).

### Pendente

- A5 (ADR 0082 + `SPORTS_SCIENCE`/`ARCHITECTURE`/`DATA_MODEL`/`PRODUCT`/`DECISIONS`/`ROADMAP` + validação manual no aparelho). `ARCHITECTURE.md` intocado: o contrato mudou só de forma aditiva (parâmetros opcionais + sheet novo).
- Dívida conhecida herdada (§2.5 do plano): itens 1–5 mantidos; itens 6–7 resolvidos na A3. Nada novo.

### Próximo

1. A5 — ADR 0082 + docs restantes + validação manual no aparelho (`install.sh`): “Ajustar dias” → prévia → sugestão → aplicar/desfazer; semana já assim; export com preferência.

## Sessão 2026-12-08 — Opção A Fatia A4a: UI de perfil/onboarding (chips, validação, resumo, `usedData`)

**Objetivo:** implementar somente a Fatia A4a do plano `opcao-a-preferencia-dias`: chips de longão/forte no onboarding, validação de formulário, resumo no perfil e `R-PLAN-12` em `usedData`, sem sheet da semana (A4b) e sem ADR/docs restantes (A5).

### Concluído

- **Validação (`OnboardingForm`):** `OnboardingField.DAY_PREFERENCES` com mínimos via `SessionDayRules` (longão 30, forte 25), máximo 2 fortes, longão × forte e adjacência `diff == 1 || diff == 6`; mensagens pt-BR sem fallback silencioso; `fromProfile` sanitiza para dias disponíveis, `toProfile` mantém o round-trip; `GOAL_FIELDS` inclui o novo campo para o `stepFor` voltar à etapa de disponibilidade.
- **Chips (`DayPreferencePicker` em `app/ui/common`):** composite reutilizável (modo `PROFILE`, `WEEK` futuro) com `FilterChip`/`FlowRow`, `McCard`/`INSET`, `McTextStyles.caption`, `McDivider` e cores do tema (`accentSoft`/`accentText`, `danger`, `textTertiary`); dia + minutos (“Sáb · 90 min”), desabilitados com motivo, máximo 2, hint 30–44 min, caption de iniciante e erro com `liveRegion`; test tags `day-pref-long-<DAY>`, `day-pref-quality-<DAY>`, `day-pref-clear-long/quality`, `day-pref-error` e TalkBack com dia completo + minutos + grupo + estado; alvos de 48 dp.
- **Onboarding (`OnboardingScreen`):** seção “Dias preferidos (opcional)” com a copy do plano, oculta sem disponibilidade e com estados “Nenhum dia tem 30/25 min…”; `DayPreferencePicker` recebe minutos parseados, `isBeginner` e erro.
- **Resumo (`ProfileLabels`/`ProfileScreen`):** `longRunPreferenceLabel`/`qualityPreferenceLabel` reutilizando `availabilityDayLabel` (“O app escolhe” vazio; “Sábado”, “Terça-feira e Quinta-feira” com preferência); duas linhas perto de “Disponibilidade”.
- **“Por que este plano?” (`TodayExplanation`):** `buildPlanExplanation` adiciona “Seus dias preferidos” em `usedData` quando `R-PLAN-12` está presente; título do catálogo inalterado.
- **Testes (30 novos/ajustados):** `OnboardingValidatorTest` +8 (válida, fora da agenda, long <30, forte <25, 3 fortes, mesmo dia, adjacência `diff 1/6`, round-trip/sanitização); `OnboardingFormTest` +2 (copy preserva, round-trip); `OnboardingViewModelTest` +2 (inválida trava no passo 1, válida persiste); `OnboardingScreenTest` +8 (chips só disponíveis com dia+min, desabilitados com motivo, máximo 2, limpar + caption iniciante, erro anunciado, seção oculta, TalkBack, hint 30–44); `ProfileLabelsTest` +2; `ProfileScreenTest` +2; `TodayExplanationPlanTest` +1 (`R-PLAN-12` em `usedData`); `ContentVocabularyUiTest` +1 (`day preference copy` + labels novos, gate sem vocabulário proibido).
- **Screenshots:** `OnboardingScreenshotTest` +3 (`onboarding-day-preferences-dark/light`, `error-dark` com erro/desabilitado) e `ProfileScreenshotTest` +2 (`profile-day-preferences-dark/light`); `profile-dark/light/health/race` regravados após revisão (só as duas linhas novas, sem colisão/corte).
- **Gates:** `:app:testDebugUnitTest --no-parallel` verde, `:app:assembleDebug` verde, `spotlessApply` + `spotlessCheck` verdes, `:app:verifyRoborazziDebug --tests '*OnboardingScreenshotTest,*ProfileScreenshotTest'` verde, `check --no-parallel` e `koverVerify` verdes. `TodayLoadChartScreenshotTest`/`TodayLoadScreenshotTest` narrow-200 falham na suíte cheia e passam isolados (flakes preexistentes documentados); nenhum golden foi tocado por eles.

### Pendente

- A4b (sheet “Dias desta semana”, ação “Ajustar dias” no Hoje e CTA no “Por que este plano?”, wiring de `replanDayPreferences` na UI), A5 (ADR 0082 + `SPORTS_SCIENCE`/`ARCHITECTURE`/`DATA_MODEL`/`PRODUCT`/`DECISIONS`/`ROADMAP` + validação manual no aparelho).
- Dívida conhecida herdada (§2.5 do plano): itens 1–5 mantidos (`SessionSwapper` sem disponibilidade/`previousSundayLong`/rationale, adjacência `diff == 6` conservadora, sem `dayPreferencesHash` no fingerprint/checkpoint); itens 6–7 resolvidos na A3.

### Próximo

1. A4b — sheet “Dias desta semana” reutilizando `DayPreferencePicker` (modo `WEEK`) e chamando `ReplanController.replanDayPreferences`.
2. A5 — ADR 0082 + docs restantes + validação manual no aparelho (`install.sh`).

## Sessão 2026-12-08 — Opção A Fatia A3: replanejamento da semana vigente (`ReplanIntent.dayPreferences`, `DAY_PREFERENCE_CHANGED`, hoje no espaçamento)

**Objetivo:** implementar somente a Fatia A3 do plano `opcao-a-preferencia-dias`: levar a preferência de dias ao replanejamento com diff/aceite/undo, sem UI nova (A4) e sem ADR/docs de ciência (A5).

### Concluído

- **`ReplanIntent.dayPreferences`:** campo opcional (`null` = usa o perfil; vazio = “o app escolhe nesta semana”), incluído em `isEmpty`, no `canonical` (`;dayPreferences=<canonical|null>`) e no `canonical` do `ReplanInput` via `profile.dayPreferences.canonical()`. Mudar a preferência do intent ou do perfil muda `inputsHash` e invalida sugestões antigas no aceite (`Stale`).
- **Perfil efêmero:** `PlanReplanner` aplica `withDayPreferences(intent.dayPreferences)` somente na avaliação, depois da disponibilidade temporária; o perfil persistido e o `availabilityHash` não mudam.
- **Validação de intent:** cada dia da preferência precisa existir na disponibilidade efetiva (após `TemporaryAvailability`); longão exige `SessionDayRules.MIN_LONG_MINUTES` (30) e forte exige `MIN_QUALITY_MINUTES` (25). Dia fora da agenda, abaixo do mínimo ou removido pela disponibilidade temporária vira `NoChange` com motivo e o valor atual; sem fallback silencioso.
- **Causa e copy:** `ReplanCause.DAY_PREFERENCE_CHANGED` + `activeTrigger` → `USER_REQUEST`; label “dias preferidos” no domínio e na UI. `ReplanUi` ganhou headline/body próprios (“Ajustar os dias desta semana?” e “Deixar o app escolher esta semana?” para intent vazio); múltiplas causas incluem “dias preferidos”. Rationale do domínio explica “desta semana”, “nos mesmos limites” e “sem repor carga”.
- **Teto da revisão:** `ceilingFailure` recebe `preferenceRequested`; se o dia preferido tem mais tempo e o candidato cresceria, recusa com “A preferência vale para a próxima”; mover para um dia com menos tempo continua permitido e explicado. Revisão nunca aumenta volume, fortes ou longão.
- **Hoje no espaçamento:** `PLANNED` de hoje passou a contar no conjunto efetivo de `PlanReplanner.validationFailure` e `PlanUpgrade.validationFailure`; forte amanhã com forte hoje, terceiro forte e longão duplicado são recusados com motivo.
- **`ProfilePlanEvaluationStore`:** guarda `ProfilePlanEvaluation(result, explicit)`; `ReplanController.refreshForProfile` apresenta com `stored.explicit` (uma sugestão explícita não é suprimida pelo caminho automático). Calibração/graduação continuam publicando `explicit = false`.
- **Onboarding:** `save` compara `previousPreferences` (perfil existente ou vazio no primeiro uso) com `profile.dayPreferences`; quando muda, avalia `explicit = true` com `ReplanIntent(dayPreferences = newPrefs)` e publica `explicit = true`; sem mudança, mantém `explicit = false`.
- **Plumbing mínimo no formulário (sem UI):** `OnboardingForm` ganhou `preferredLongRunDay`/`preferredQualityDays`, `fromProfile`/`toProfile` preservam e sanitizam para os dias disponíveis, `toggleDay` remove a preferência do dia removido e `updateDayMinutes` limpa a preferência quando o dia cai abaixo do mínimo do papel. Chips, validação de formulário, test tags e copy de tela continuam na A4.
- **Controller:** `ReplanController.replanDayPreferences(prefs)` pré-valida dias futuros/disponíveis/mínimos e chama `runEvaluation(explicit = true, intent = ReplanIntent(dayPreferences = prefs))`; `ReplanViewModel` expõe a facade. É o entrypoint do sheet da A4b, sem UI nesta fatia.
- **Testes (27 novos/ajustados):** `PlanReplannerTest` +9 (preferência aplicada, causa, `inputsHash` com intent/perfil, fora da disponibilidade após temporária, abaixo do mínimo, dia com mais tempo recusado, já está assim, intent vazio devolve a escolha só nesta semana, forte amanhã com forte hoje) e literal do `canonical` atualizado; `PlanUpgradeTest` +2 (forte de hoje + adjacente e terceiro forte); `ReplanCopyTest` +3; `ApplyReplanTest` +2 (preferência muda antes do aceite → `Stale`; aceite não persiste a preferência no perfil); `ProfilePlanEvaluationStoreTest` +3; `OnboardingViewModelTest` +4 (carrega preferências, salva com/sem mudança e limpeza em `toggleDay`/`updateDayMinutes`); `ReplanViewModelTest` +4 (intent, recusa imediata de dia futuro/fora da agenda, mínimos e avaliação explícita salva mesmo com sugestão automática suprimida).
- **Gates:** `:core:domain:test`, `:app:testDebugUnitTest` (0 falhas; execução final com `--no-parallel`), `:app:assembleDebug`, `spotlessCheck`, `check --no-parallel` e `koverVerify` verdes. Uma execução cheia do app teve um timeout isolado em `ReplanViewModelTest` (teste de supressão) que passou isolado e na reexecução completa; nenhum assert foi alterado.
- **Docs:** esta entrada. `SPORTS_SCIENCE`, ADR 0082, `ROADMAP` e demais docs ficam para A5; `ARCHITECTURE` intocado porque o contrato de replan mudou apenas de forma aditiva.

### Pendente

- A4a (UI de perfil/onboarding: chips, validação, resumo, test tags, TalkBack/screenshots), A4b (sheet “Dias desta semana”, ação “Ajustar dias” no Hoje e CTA no “Por que este plano?”) e A5 (ADR 0082 + docs restantes + validação manual no aparelho).
- Dívida conhecida herdada do plano (§2.5): `SessionSwapper` sem disponibilidade/`previousSundayLong` e sem recalcular rationale (itens 1–3); adjacência `diff == 6` conservadora (item 4); sem `dayPreferencesHash` no fingerprint/checkpoint (item 5 — a trilha atual é intent + `inputsHash` + perfil/export); preferência de dia não entra no `PlanningFingerprint` (decisão mantida). Itens 6 (`explicit` no store) e 7 (hoje no espaçamento) resolvidos aqui.
- A validação de chips do formulário (máximo de 2 fortes, longão × forte, adjacência, mínimos na UI e copy de erro) permanece na A4a; a autoridade do replanner já valida disponibilidade e mínimos.

### Próximo

1. A4a — UI de dias preferidos no onboarding/perfil reutilizando o plumbing desta fatia.
2. A4b — sheet “Dias desta semana” chamando `ReplanController.replanDayPreferences`.

## Sessão 2026-12-08 — Opção A Fatia A2: motor semanal (`SessionDayRules`, `selectLongDay`/`selectQualityDays`, `R-PLAN-12`, engine v13)

**Objetivo:** implementar somente a Fatia A2 do plano `opcao-a-preferencia-dias` (motor semanal + copy + `R-PLAN-12` + testes + docs de ciência/arquitetura), sem replanejamento (A3) nem UI (A4).

### Concluído

- **`SessionDayRules` (`core:model`):** mínimos executáveis compartilhados (`MIN_EASY_MINUTES` 20, `MIN_QUALITY_MINUTES` 25, `MIN_LONG_MINUTES` 30); o gerador usa a fonte única (comportamento idêntico).
- **Seleção com preferência soft:** `selectLongDay` recebe `preferredDay` (primeira chave de ordenação, só entre candidatos já filtrados); `selectQualityDays` recebe `preferredDays` (preferidos primeiro, em ordem cronológica) mantendo todos os filtros (máx. 2, adjacência, longão, `previousSundayLong`, prova/taper/recovery). Micro-dose não usa preferência.
- **Copy no rationale:** longão honrado (`<título real> em <dia> como você escolheu`), fallback com motivo (fora da agenda, <30 min, prova/véspera, recuperação, inviável), dia passado (`já passou... vale a partir da próxima`); forte honrado/parcial/fallback/sem-forte; notas `qualityMoveNote`/`qualityNoSafeNote` suprimidas quando a preferência de forte explica (sem duplicar nem contradizer); iniciante e micro-dose sem copy de preferência (travas existentes prevalecem). Sem vocabulário proibido (`ContentVocabularyTest`/goldens verdes).
- **`R-PLAN-12` + engine:** regra de produto `LIMITED` no `ruleIds` quando `dayPreferences` não vazio, título no `ExplanationCatalog`, `ENGINE_VERSION = weekly-plan-v13`.
- **Testes (14):** 13 em `WeeklyPlanGeneratorTest` (long válido/inválido/menos-tempo, forte válido/adjacente/consecutivo/parcial/sem-dia-seguro, regressão sem preferência, `R-PLAN-12`, dia passado long/forte, supressão da nota do longão de domingo) + `SessionDayRulesTest` + golden `G-PLAN-12` (`fixtures/golden/day-preferences/`, com `dayPreferences` opcional no `PlanGoldenTest` e `assertGoldenVocabulary`).
- **Docs:** `SPORTS_SCIENCE` 1.24 (revisão + bullet §8.8 + linha `R-PLAN-12` no §14), `ARCHITECTURE` (v13 + preferência), `DECISIONS` 2.16 e esta entrada. `PlanningFingerprint` intocado; ADR 0082 fica para A5.
- **Gates:** `:core:model:test`, `:core:domain:test` (1.599, 0 falhas), `:app:assembleDebug`, `spotlessApply` + `spotlessCheck` verdes.

### Pendente

- A3 (replan + `DAY_PREFERENCE_CHANGED` + validação de hoje + `explicit` no store), A4 (UI onboarding/perfil/Hoje + sheet "Dias desta semana") e A5 (ADR 0082 + docs restantes + validação no aparelho).
- Dívida conhecida herdada do plano (§2.5): `SessionSwapper` sem disponibilidade/`previousSundayLong` e sem recalcular rationale (itens 1–3); adjacência `diff == 6` conservadora (item 4); sem `dayPreferencesHash` no fingerprint/checkpoint (item 5); flag `explicit` no store (item 6, A3); `PLANNED` de hoje fora da validação de espaçamento (item 7, A3). `WorkoutRecommender`/`PrescriptionTargets` mantêm seus mínimos locais (mesmos valores; consolidação futura opcional).

### Próximo

1. A3 — replanejamento da semana vigente com `ReplanIntent.dayPreferences`.

## Sessão 2026-12-08 — Opção A Fatia A1: modelo e persistência (`SessionDayPreferences`, schema v26)

**Objetivo:** implementar somente a Fatia A1 do plano `opcao-a-preferencia-dias` (modelo + persistência + JSON + export + testes + docs), sem motor (A2), replanejamento (A3) nem UI (A4).

### Concluído

- **Modelo (`core:model`):** `SessionDayPreferences(longRunDay, qualityDays)` com invariantes (máx. 2 fortes; longão fora dos fortes), `isEmpty` e `canonical()` estável (quality ordenado por `DayOfWeek.value`); `AthleteProfile.dayPreferences` com default vazio, logo após `weeklyAvailability`. Sem validação contra disponibilidade (preferência é soft) e sem tocar em `PlanningFingerprint`.
- **Persistência (`core:data`):** `AthleteProfileEntity.dayPreferencesJson` nullable; `MeuCoachDatabase` v26 + `MIGRATION_25_26` (`ADD COLUMN dayPreferencesJson TEXT`) registrada no `addMigrations`; schema `26.json` gerado e commitado; sem `fallbackToDestructiveMigration`.
- **JSON/mapper/export:** `ProfileJson.encodeDayPreferences` (`null` quando vazio) e `decodeDayPreferences` tolerante (null/JSON inválido/dia desconhecido → vazio; conflito longão×forte resolve para o longão; >2 fortes trunca de forma determinística); `ProfileMapper.toModel` sanitiza para dias presentes em `weeklyAvailability`, `toEntity` grava o modelo; `UserDataRepository` exporta `dayPreferences` (objeto ou `NULL`).
- **Testes:** `SessionDayPreferencesTest` (4: default, máx. 2, longão×forte, canonical estável); `ProfileJsonTest` (+4: round-trip, vazio→null, null/malformado→vazio, dia desconhecido); `ProfileRepositoryTest` (+3: round-trip, legado sem campo→vazio, sanitização fora da disponibilidade); `UserDataRepositoryTest` (+2: export com preferência, vazio→null); `MeuCoachDatabaseMigrationTest` (20 cadeias atualizadas para v26 + teste novo 25→26 nullable sem reescrever linhas).
- **Docs:** `DATA_MODEL.md` 2.4 (`dayPreferences`, migração 25→26, formato JSON, export); esta entrada no `PROGRESS.md`. `SPORTS_SCIENCE`/R-PLAN-12/`ARCHITECTURE` intocados (A2).
- **Gates:** `:core:model:test`, `:core:data:test`, `:app:assembleDebug`, `spotlessApply` + `spotlessCheck` verdes.

### Pendente

- A2 (motor: `selectLongDay`/`selectQualityDays` + copy + R-PLAN-12 + engine v13), A3 (replan + `DAY_PREFERENCE_CHANGED`), A4 (UI onboarding/perfil/Hoje) e A5 (ADR 0082 + docs restantes).
- Dívida conhecida herdada do plano (§2.5): `SessionSwapper` sem disponibilidade/`previousSundayLong` e sem recalcular rationale (item 1–3); adjacência `diff == 6` conservadora (item 4); sem `dayPreferencesHash` no fingerprint/checkpoint (item 5, trilha = datas + rationale + R-PLAN-12 + perfil/export); flag `explicit` no store (item 6); `PLANNED` de hoje fora da validação de espaçamento (item 7, corrige na A3).

### Próximo

1. A2 — motor semanal com preferência soft e `R-PLAN-12`.

## Sessão 2026-12-08 — Coach F2d parte 2: eval ao vivo + correção pack-aware (ADR 0081)

**Objetivo:** rodar o `CoachF2dEvalTest` com token e fechar a F2d (a F1d rendeu 2 correções; era esperado o mesmo aqui).

### Achado (primeira rodada: 20/30, 10 fallbacks, 0 falhas duras)

- **9 APPLY barrados à toa:** o modelo repetia o briefing com fidelidade ("não troque por outro treino", "mantenha o descanso… reduza o ritmo") e o validador matava por co-ocorrência de verbo + palavra/estrutura no texto inteiro, sem olhar contexto — incluindo o "faça" que o próprio `SYSTEM_APPLY_WORKOUT` manda usar ("faça os blocos"). Prompt e validador se contradiziam. Mesma classe do falso positivo "frequência cardíaca" da F1d.
- **1 CHAT (G16) barrado:** ao explicar fartlek, o modelo deu exemplo concreto ("1 min vivo e 2 min leve"); a guarda de durações não planejadas atuou como desenhada.

### Concluído

- **Validador pack-aware só em `APPLY` (CHAT intacto):** `validateWithFacts` passa o texto dos pacotes citados (`citedPackText`) até o `prescriptionTrigger`; verbo ou token estrutural que ecoa o pacote é explicação, não treino novo; número coberto continua owned pela checagem de base. Troca real ("troque a rodagem por descanso" em dia sem descanso) e número descoberto continuam morrendo — guardas preservadas e travadas em teste. KDoc revisada junto (doc acompanha código).
- **Drive-by no mesmo arquivo:** removida `hasPrescriptionNumber` privada sem uso (era o `detekt` vermelho pré-existente do `check`); `validateContract` ganhava o 9º parâmetro e estourou `LongParameterList` — empacotado em `PackContext` interno em vez de suprimir.
- **Testes:** `CoachFreeAnswerValidatorTest` +5 (2 aceites A04/A08-like, 2 guardas, 1 trava do CHAT estrito); 36/36 verdes. `PackContext` não mudou nenhuma assinatura pública (parâmetro opcional no fim).
- **Segunda rodada: 30/30, 0 fallbacks, 0 falhas** (até o G16 passou — o modelo variou a redação). Melhor que a F1d (29/30 + 1 fallback).
- **Gates:** `:core:domain:test`, `:core:domain:detekt`, `spotlessCheck` e suites coach do app verdes no worktree isolado `coach-f2d` (a árvore principal tinha replan não commitado; correção portada via patch e revalidada: 36/36).
- **Docs:** esta seção + ROADMAP (F2d fechada) + revisão 2.19 no `DECISIONS` + status no ADR 0081.

### Pendente

- Commitar a correção (2 arquivos do validador + teste) — fica para decisão do usuário 0 junto do replan não commitado.
- Validação no S24 com token (CTA, card, narrativa, offline, revogação, esteira) — parte física da F2d, com o usuário no aparelho.
- Acessibilidade da F2c (200%/TalkBack/goldens), como antes.

## Sessão 2026-12-07 — Correção: longão na véspera e replan bloqueado no taper

**Objetivo:** corrigir dois achados do usuário 0 no S24 com prova de 5K em 20/12/2026: (1) a semana da prova gerava um `LONG` de 30 min no sábado 19/12, véspera da prova, quando sábado tinha a maior disponibilidade; (2) o card de replanejamento não aparecia após mudar a disponibilidade no meio do taper.

### Achados

- **Longão na véspera:** o gerador escolhia o longão pelo maior slot e, com sábado 60 min, colocava `Corrida mais longa` 30 min no dia anterior à prova. Contraria o ADR 0030 e o `SPORTS_SCIENCE.md` §8.6 (nada de sessão forte na véspera).
- **Card ausente:** a disponibilidade no plano era a antiga (ter/sex/dom) e o T2 deveria sugerir a revisão, mas o `PlanReplanner` rejeitava qualquer `QUALITY` dentro do corte — inclusive a micro-dose `STRIDES_ONLY` que o próprio gerador cria (ADR 0069/R-PLAN-10). O resultado era `NoChange`; como a avaliação automática esconde `NoChange`, nenhum card aparecia.

### Concluído

- **Gerador:** o longão não pode cair na véspera nem no dia da prova; o candidato é filtrado por `date < race.targetDate.minusDays(1)`. Dias anteriores da semana da prova seguem o plano reduzido (ADR 0043 §3.3).
- **Replanejador:** o validador aceita a micro-dose de taper (`qualityKind == STRIDES_ONLY`) no corte/semana da prova e continua vetando qualidade longa/normal. Isso destrava o T2 de disponibilidade e o card volta a aparecer.
- **Testes:** `WeeklyPlanGeneratorTest` +1 (prova no domingo, sábado disponível ⇒ nenhum `LONG` na véspera) e `PlanReplannerTest` +1 (T2 em semana de taper sugere candidato com a micro-dose, sem sessão no dia da prova).
- **Docs:** emendas §8 no ADR 0030 e §7 no ADR 0069.

### Validado no aparelho (S24, 07/12/2026)

- Instalação do APK com a correção e reabertura do Hoje: o card “Sua disponibilidade mudou” apareceu.
- Aceite às 22:27: revisão `v1 → v2`, trigger `AVAILABILITY_CHANGED`, `createdOn` preservado; hoje (07/12) não foi tocado.
- Sessões finais: qua 09/12 fácil 20, qui 10/12 acelerações 25, sáb 12/12 longa 30 — 75 min. As antigas ter/sex/dom ficaram no snapshot da revisão.
- O caso confirma o bug corrigido: antes o mesmo aceite terminava em `NoChange` por causa da micro-dose no corte.

### Item 2 — fallback `NO_PLAN` no taper (mesma sessão)

- **Regra:** dia sem sessão planejada **dentro da janela de taper/semana da prova** vira **descanso** (`R-PLAN-05`/`R-PLAN-10`/`R-PRESC-03`), não rodagem cheia de até 60 min. O plano semanal já carrega o volume reduzido; a copy permite uma corrida leve curta sem prescrevê-la.
- **Fiação:** `DailyPrescriptionInput.race` recebe a corrida ativa; `GetTodayPrescription`/`TodayDecisionRequest`/`TodayViewModel`/`RefreshTodayPrescription` passam o evento planejado (ou a meta legada com data). O `inputsHash` inclui a corrida e o motor diário sobe para **`daily-prescription-v11`**.
- **Copy:** “Descanso fora do plano” no Coach/Hoje quando o `NO_PLAN` é REST; “sem sessão hoje” na explicação.
- **Testes:** `DailyPrescriptionEngineTest` +2 (taper ⇒ REST; fora do taper ⇒ fácil 60) e `GetTodayPrescriptionTest` +1 (plano sem sessão hoje + prova em 13 dias ⇒ REST). Versão v11 atualizada nas asserções.
- **Gates:** `:core:domain:test` (1586), `:app:testDebugUnitTest` e `:app:assembleDebug` verdes; `spotlessCheck` verde.

### Validado no aparelho — item 2 (S24, 07/12/2026)

- Build `daily-prescription-v11` instalado às 22:46; o Hoje de 07/12 virou **Descanso** (`NO_PLAN`, v11), substituindo a Rodagem 60 v10.
- A semana começa na quarta: qua 09/12 20, qui 10/12 25, sáb 12/12 30 (75 min). Segunda fica descanso porque o replan protege o dia corrente (ADR 0028); terça, por não estar na disponibilidade e estar no taper.
- O comportamento confirma a regra: o fallback não soma 60 min ao plano de 75.

### Pendente

- Validar no aparelho a **prévia da semana da prova** (gerada no domingo 13/12 ou na abertura de segunda 14/12): não deve haver longão no sábado 19/12. O teste de domínio já cobre o cenário.

### Próximo

1. Validar a prévia da semana da prova no aparelho (domingo/segunda).


## Sessão 2026-12-06 — Story: corredor animado sobre o trajeto (referência runcut)

**Objetivo:** atender ao pedido do usuário 0 (vídeo do `@runcut.app` em `~/Downloads`): um avatar correndo sobre o mapa como visualização extra do trajeto no Story Studio — sem copiar asset, paleta ou layout deles.

### Concluído

- **`StoryRunnerAvatar`** (`app/.../story/render/StoryRunnerAvatar.kt`): marcador procedural do Canvas — atleta visto de costas com sombra no solo, balanço de passada, impulso vertical e camisa lima; a foto do perfil vira a cabeça quando existe (antes: badge circular / dot). Fase `phaseRad(timeSec)` pura e determinística (`STRIDE_HZ = 1.4`, decorativo e nunca apresentado como cadência real); mesma pose em prévia, worker e chase ao vivo. Sem dependência nova, sem `android.*` no domínio, cores só via `StoryPalette`.
- **Fiação:** `StoryRoutePainter.drawRunnerAvatar` (screen-space, fica em pé sob a câmera), usado no `StoryFrameRenderer.render` (AERIAL) e `renderLive` (CHASE); `StoryRouteRenderer` expõe o método. Foto viva (`PhotoStoryFrameRenderer`) continua com o pin — intocado.
- **Testes:** `StoryRunnerAvatarTest` (4: fase determinística, pixel opaco nos pés, pose muda a cada quarto de período, cabeça com foto). `StoryRoutePainterTest` segue verde (marcador geográfico intacto).
- **Goldens:** 15 PNGs do `StoryFrameScreenshotTest` regravados (só o marcador mudou; conferido nos `_compare.png`); `StoryPreviewFrameTest`, `StoryStudioScreenshotTest`, `StoryPosterScreenshotTest`, `PhotoStoryScreenshotTest` e `StoryFrameRendererTest` verdes.
- **Gates:** `spotlessCheck`, `:app:detekt`, `:app:testDebugUnitTest` (story), `verifyRoborazziDebug` (frames) e `:app:assembleDebug` verdes.

### Revertido no mesmo dia (decisão do usuário 0)

- O boneco procedural ficou com cara de "palito" — abaixo do padrão visual do app e impublicável. Revert total: `StoryRunnerAvatar` + teste apagados, `StoryFrameRenderer`/`StoryRoutePainter`/`StoryRouteRenderer` idênticos ao pré-feature, 15 goldens restaurados do commit pai. Lição: avatar de corredor exige sprite desenhado por designer (ou asset curado), não desenho procedural no Canvas.

### Sprite profissional fiado de ponta a ponta (mesma sessão)

- **Arte:** o GIF do usuário (`~/Downloads/corrida_animada.gif`, 6 quadros 358×720) prestou — personagem consistente, camisa lima, fundo chapado. Convertido com ImageMagick (floodfill a partir dos cantos para não furar as solas brancas, crop comum 264×657 com margem para manter alinhamento, resize para 96×144, tira 576×144) em `app/src/main/assets/story/runner_sheet.png` (55 KB).
- **Fiação:** `StoryVideoExporter` (vídeo + capa), `StoryReplayExporter` (CHASE) e preview do `StoryStudioSheet` carregam via `loadFromAssets` com fallback para o badge; reciclagem no `finally`/`onDispose` seguindo o padrão do avatar.
- **Testes:** `loadFromAssets` coberto (assets visíveis no Robolectric) + integração no `StoryFrameRendererTest` (frame com sprite difere do sem sprite); 15 goldens de frames + 1 do Studio regravados com o corredor (conferidos: só o marcador mudou; sprite vence a foto no vídeo — personagem único, sem Frankenstein).
- **Gates:** 690 testes (story + activitydetail) verdes, `verifyRoborazziDebug`, `:app:detekt`, `spotlessCheck`, `:app:assembleDebug` verdes.

### Corpo sempre ereto (mesma sessão, após ver o MP4 real)

- **Achado no vídeo do aparelho:** com o corpo girado para deitar ao longo da rota, o corredor parecia *deitado* sobre o mapa nos trechos horizontais/verticais. Em câmera de cima, sprite de costas girado lê como queda — o CHASE passa ileso porque a câmera voa baixo atrás do corredor.
- **Decisão:** corpo sempre ereto em todos os modos, como no CHASE aprovado. Revert total da rotação (`StoryRouteMarker` apagado, `drawRoute`/`drawCoverage` voltam a `FloatArray?`, teste de bearing removido); 16 goldens regravados com o corredor em pé sobre a rota. A direção voltou depois como **escolha de linha do sprite** (nunca rotação da arte) — ver seção abaixo.
- ~~Validação no aparelho~~ (parcial, 06/12/2026): usuário reexportou no S24 (`meucoach-story-2026-12-04-3.93km-*.mp4`, AERIAL 30 s) — corredor ereto em todos os quadros, sem mais efeito "deitado".

### Sprite direcional de 4 linhas (mesma sessão, arte nova do usuário 0)

- **Problema:** com uma única linha de costas, o corredor parecia recuar em trechos em que a rota ia para baixo da tela. Decisão do usuário 0 via pergunta: sprite direcional "frente + perfil (4 direções)" — e **sem rotação da arte** (giro lê como "deitado sobre a rota", verificado no aparelho); o bearing só escolhe a linha do sprite.
- **Arte:** o usuário gerou 3 pranchas novas no Gemini (`~/Downloads/gemini_{costas,frente,lado}.jpg`, 1584×672, 6 quadros cada, mesmo personagem, fundo branco sólido). Montagem com ImageMagick em `/tmp/opencode/sheetbuild`: floodfill 4 cantos (fuzz 8%) para tirar o fundo sem furar as solas, split dos 6 corredores pelos gaps de coluna transparente (o `lado` não segue grade de 264 px), janela comum 400×600 com pés em `FEET_AT=596` e âncora na **cabeça** (banda superior de 12%) — centralizar na bounding box fazia o corpo oscilar 5,5 px entre quadros porque a perna avança; recorte limitado à região entre gaps para nenhum vizinho vazar; perfil espelhado (`-flop`) na linha 3. Tira final 576×576 (`srgba`), `app/src/main/assets/story/runner_sheet.png`.
- **Loader/pintura:** `StoryRunnerSprites.load` aceita 1 linha (atual, tudo clampa para costas) ou 4; `rowFor(bearingDeg)`: `null`/não-finito → costas (CHASE voa atrás), `<45||≥315` costas, `<135` perfil-dir, `<225` frente, senão perfil-esq; `drawFrame(index, row, ...)` lê a linha escolhida. `StoryRoutePainter.drawRoute` volta a devolver `StoryRouteMarker?` com `screenBearing()` (tangente do `PathMeasure` mapeada pela câmera); `StoryFrameRenderer` liga `marker.position` + `marker.bearingDeg` no AERIAL e mantém `bearingDeg = null` no CHASE.
- **Testes:** `StoryRunnerSpritesTest` +5 (4 linhas carrega e reporta `rows`, altura que não é 1 nem 4 linhas rejeitada, `rowFor` com limites/negativos/não-finitos, folha de 1 linha clampa todas as direções, quadro desenhado por linha em folha de 4) e `bundled sheet` agora exige `rows == 4`; `StoryRoutePainterTest` +1 (snapshot estático reporta bearing ≈ 90° para rota a leste e mapeia para `ROW_PROFILE_RIGHT`, vivo mantém `null`).
- **Goldens:** 16 PNGs regravados com a nova arte (conferidos: perfil encara a direção da rota, pés no glow).
- **Tamanho:** a tira em RGBA cheio ficou com 614 KB; quantizada para 256 cores sem dithering (`-colors 256 -dither None`, alfa preservado) caiu para **236 KB** com diferença média de 0,5/255 sobre o fundo escuro do mapa (0,43% dos pixels acima de 8%) — invisível nos goldens regravados.
- **Gates:** 696 testes (story + activitydetail) verdes, `verifyRoborazziDebug`, `:app:detekt`, `spotlessCheck`, `:app:assembleDebug` verdes.

### Pendente

- ~~Validar no aparelho a arte nova (story AERIAL + CHASE com sprite direcional)~~ — validado pelo usuário 0 em 07/12/2026, tudo funcionando.

### Sprite feminino por sexo do perfil (07/12/2026, arte nova do usuário 0)

- **Arte:** 3 pranchas femininas do Gemini (`~/Downloads/gemini_fem_{costas,frente,lado}.jpg`, 1584×672, 6 quadros, rabo de cavalo, regata lima). Montagem com o mesmo pipeline em `/tmp/opencode/sheetbuild_fem`: floodfill 4 cantos (fuzz 8%), split pelos gaps — o `lado` feminino tem 2 pares que se tocam, cortados nos mínimos de densidade (x=284 e x=791, colunas com ~11–16 px opacos) — janela comum 400×600 com pés em `FEET_AT=596` e âncora na cabeça (spread 0–0,5 px; o rabo de cavalo não oscilou a âncora), 2 fragmentos vizinhos de 6–12 px removidos por componentes conectados (<40 px), perfil espelhado na linha 3. Tira final 576×576 quantizada para 256 cores: `app/src/main/assets/story/runner_sheet_female.png` (232 KB).
- **Seleção:** `StoryRunnerSprites.assetPathFor(sex)`: só `FEMALE` pega a tira feminina; `MALE`/`OTHER`/`UNSPECIFIED`/`null` mantêm a atual (dado ausente não muda a tela). `loadFromAssets(context, sex = null)` com default preserva todos os chamadores antigos.
- **Fiação:** `CanvasStoryVideoExporter` e `StoryReplayExporter` leem `profiles.getProfile()?.sex` (já injetavam o `ProfileRepository`) e passam para o loader — cobre vídeo, capa e CHASE. Preview do Studio: `sex` novo em `ActivityDetailUiState` (do perfil no `init` do ViewModel) → `StoryStudioSheet` → `StoryStudioContent` → `StoryPreviewCard` (`remember(context, sex)`).
- **Testes:** `StoryRunnerSpritesTest` +3 (`assetPathFor` para os 5 casos, tira feminina carrega com 4 linhas, quadro feminino difere do masculino na mesma linha com perna opaca). Goldens existentes intactos (default masculino): `verifyRoborazzi` verde sem regravar.
- **Gates:** story + activitydetail verdes, `verifyRoborazziDebug`, `:app:detekt`, `spotlessCheck`, `:app:assembleDebug` verdes.
- **Validado no aparelho (08/12/2026):** troca por sexo confirmada pelo usuário 0 — sem regressão no masculino.

### Próximo

1. ~~Validar no aparelho (`install.sh`, gerar story de uma corrida com GPS)~~ — feito (direcional em 07/12, troca por sexo em 08/12).
2. F2d: eval com token + validação do card no aparelho (frente paralela, intocada).

## Sessão 2026-12-06 — Emenda ADR 0081: fallback do “Como aplicar” no aparelho

## Sessão 2026-12-06 — Emenda ADR 0081: fallback do “Como aplicar” no aparelho

**Objetivo:** entender por que o CTA “Como aplicar” caía em “Não consegui validar a explicação” no S24 em dia de longão e corrigir sem enfraquecer a guarda médica.

### Achado (verificado no aparelho, sem crash)

- Tela do Coach: card “Como aplicar hoje” (longão 30 min) com o determinístico intacto (alvos, estrutura, motivo, referência) e a narrativa em erro com “Tentar de novo”.
- Logcat: `D/Coach: apply workout rejected: Resposta fora do escopo do Coach` — sem `FATAL EXCEPTION`, sem erro de rede.
- Causa: o `ifHard` do briefing (R-SAFE-01) vai no pack; o modelo fiel repetia “dor/tontura/falta de ar” no “Se apertar” e o validador barrava qualquer menção — toda resposta fiel era rejeitada.

### Concluído

- **Prompt (proxy):** `SYSTEM_APPLY_WORKOUT` proíbe nomear sintomas/dores/partes do corpo/doenças; o “Se apertar” vira “reduza/interrompa + avaliação profissional”. `ApplyWorkoutPromptTest` +1.
- **Validador (domínio):** `freeAnswerReason` tolera sintomas genéricos + “médico” quando há verbo de parada E encaminhamento (R-SAFE-01); diagnóstico/tratamento/cardiopatias nomeadas/liberação continuam barrados; sem a dupla, o fail-closed integral vale. `CoachApplyValidatorTest` +2 (R-SAFE-01 passa; encaminhamento sem parada barra; guarda passa a usar “tendinite”), `CoachFreeAnswerValidatorTest` atualizado na mesma linha.
- **Gates:** `:core:domain:test` (rerun), proxy `test` (rerun), `:app:testDebugUnitTest` (coach), `spotlessCheck` verdes. Sem schema, motor, ciência nova ou dependência.
- **Docs:** emenda §6 no ADR 0081, revisão 2.18 no `DECISIONS` e este registro.

### Pendente

- F2d parte 2: eval com token (10 APPLY + 20 gerais) + achados.
- Acessibilidade da F2c (200%/TalkBack/goldens), como antes.

### Validado no aparelho (S24, 06/12/2026, com token)

- Retry do “Como aplicar” após reinstall: narrativa válida, sem fallback. Emenda dada como encerrada pelo usuário 0.

### Próximo

1. Push + redeploy do proxy, reinstall no S24 e retry do “Como aplicar”.
2. F2d: eval com token; depois fechar a F1d.

## Sessão 2026-12-05 — Coach F2d parte 1: eval escrito (ADR 0081)

**Objetivo:** deixar o eval dos 30 cenários pronto para rodar, espelhando o padrão opt-in da F1d, sem gastar orçamento do proxy hoje.

### Concluído

- **`CoachF2dEvalTest`:** 10 cenários APPLY (A01–A10: fácil, longo, forte com estrutura, sem estrutura, sem alvo numérico, com/sem referência, descanso, dia ajustado, semana de prova) + 20 gerais G01–G20 (mesmos da F1d: semana, revisão, progresso, sessão, saúde, plano, recusa médica, small talk, follow-up). Cada APPLY monta `DailyPrescription` sintética → `SessionBriefingEngine` → pack `DAILY_PRESCRIPTION` → `free-answer(mode=APPLY)` → `validateWithFacts(mode=APPLY)` + checagem independente de números e `factsUsed`; rejeição vira fallback tolerado (teto 3), relatório em `build/coach-eval/f2d-results.md`.
- **Gates:** compila, pula sem token (`assumeTrue`, verificado: 1 skipped, 0 falhas) e `spotlessCheck` verde. Sem custo de proxy, sem dado real, sem rede nos gates normais.
- Contrato de execução: `COACH_EVAL_TOKEN_FILE=/tmp/opencode/coach-token ./gradlew :app:testDebugUnitTest --tests '*CoachF2dEvalTest*'` (com `COACH_EVAL_ONLY=A01,...` para fatias).

### Pendente

- Rodar o eval com token (amanhã, junto da validação do card no aparelho em dia de treino) e registrar `f2d-results.md` + achados (a F1d rendeu 2 correções; esperar o mesmo aqui).
- Acessibilidade da F2c, P2-07c e validação P2-07a/P2-07b no aparelho.

### Próximo

1. Amanhã (longão): validar o CTA + card no aparelho e rodar o eval com token.
2. F2d parte 2: resultados, correções e fechamento.

## Sessão 2026-12-05 — Coach F2c: card “Como aplicar” e CTA (ADR 0081)

**Objetivo:** renderizar o `CoachApplyWorkoutCard` e o CTA “Como aplicar” no card do próximo treino, com testes funcionais e sem desenvolver para 200%/TalkBack (acessibilidade adiada por decisão do usuário 0).

### Concluído

- **Card:** `CoachApplyWorkoutCard`/`CoachApplyWorkoutAttachment` no idioma visual da F1 — “Como aplicar hoje” + dia, resumo, três seções (IA ou fallback determinístico `howToRun`/motivo/`ifHard`), alvos com nota de precedência, estrutura ordenada, motivo/confiança, referência executada (ou ausência declarada) e “Dados usados” expansível; ações “Ver no Hoje” e “Analisar última corrida”; estados loading/ready/fallback/erro com “Tentar de novo”. `CoachApplyWorkoutLabels` formata resumo, alvos, referência e seções só com o briefing persistido. Sem `semantics` de acessibilidade nesta fatia.
- **CTA:** `CoachNextCard` ganha “Como aplicar” (primário sem check-in pendente, secundário com check-in) só em hoje com prescrição não-descanso e sessão aberta; descanso e dia futuro escondem o CTA. `CoachViewModel.requestApplyWorkout()` reaproveita o fluxo do pedido digitado; o card entra na thread com dedupe pelo `inputsHash` e a revogação continua limpando card/thread/cache.
- **Testes (16, sem 200%/TalkBack):** `CoachApplyWorkoutLabelsTest` (4), `CoachApplyWorkoutCardTest` (7: dados, ações, loading, fallback, erro, descanso, sem referência), `CoachApplyWorkoutScreenTest` (4: CTA visível/oculto em descanso e futuro, card sem duplicar persistido) e `CoachViewModelTest` (+1: CTA usa o mesmo fluxo `APPLY`).
- **Gates:** `:app:testDebugUnitTest` (pacote `ui.coach` + `CoachViewModelTest` 114 testes verdes), `:app:assembleDebug`, `spotlessCheck` e `:app:detekt` verdes. Sem schema, migração, motor, ciência, dependência ou dado real.
- **Docs:** plano da F2, handoff, roadmap e este registro; 200%/TalkBack/goldens (`coach-apply-workout-{dark,light,200-dark}.png`) registrados como pendência explícita da fatia de acessibilidade.

### Pendente

- **F2d:** eval dos cenários de aplicação e validação no S24 com token.
- **Acessibilidade da F2c:** 200%, TalkBack e goldens quando o app retomar acessibilidade.
- Validação interativa no aparelho (P2-07a/P2-07b) e P2-07c.

### Validação parcial no aparelho (S24, 05/12/2026, sem token)

- Build F2c instalado com `install -r` (dados preservados); Hoje abre normal
  (Descanso + card do clima) e o Coach renderiza sem crash nem erro no logcat.
- Sábado é descanso e o próximo assunto é amanhã: o CTA “Como aplicar”
  **não aparece** no card “Amanhã · Planejado” — comportamento esperado
  (CTA só em hoje com prescrição não-descanso).
- Caso positivo (CTA visível + card “Como aplicar hoje” em dia de treino)
  não foi executável hoje sem alterar dado real; fica para amanhã
  (longão planejado) pelo roteiro abaixo, com ou sem token (sem token a
  narrativa vira fallback e o determinístico continua visível).

### Próximo

1. F2d: eval + aparelho.
2. Validação no aparelho; depois P2-07c.

## Sessão 2026-12-05 — P2-07b: detalhar a proveniência do calor no “Por quê?”

**Objetivo:** mostrar no “Por quê?” os valores que justificaram o ajuste de calor, usando a proveniência persistida, sem inventar número e sem tocar no motor.

### Concluído

- **Explicação:** a linha de calor no `usedData` passou a ser gerada por `heatUsedData`. Forecast com valores mostra “Calor previsto (Open-Meteo) · 31 °C, orvalho 23 °C”; valor ausente é omitido; forecast sem valores mantém só a fonte; autorreporte continua “Calor informado no check-in” sem temperatura; linha legada sem proveniência mantém “Calor informado”.
- **Testes:** `TodayExplanationHeatTest` (5: forecast completo, parcial sem zero, sem valores, autorreporte e legado).
- **Docs:** questão aberta do plano decidida (card com T/sensação; detalhe com T/orvalho) e ADR 0080/TESTING atualizados.
- **Gates:** `./gradlew check`, `spotlessCheck` e `koverVerify` verdes; 1.547 em `core:domain`, 291 em `core:data`, 2.063 no `app` e 52 em `core:model` (3.953 no total), 0 falhas. Sem schema, migração, motor, dependência ou dado real.

### Pendente

- Validação interativa no aparelho (P2-07a/P2-07b) e P2-07c.

### Próximo

1. Validação no aparelho; depois P2-07c.


## Sessão 2026-12-05 — P2-07b B3+B4: proveniência persistida, forecast no Hoje e esteira

**Objetivo:** persistir a proveniência do calor realmente aplicado, ligar a previsão ao motor no Hoje e no refresh sem violar a precedência do `HeatPolicy`, mostrar a fonte no rationale/explicação e dar um override explícito de esteira.

### Concluído

- **Domínio:** `DailyPrescription.appliedHeat` (nullable) guarda o `HeatSignal` aplicado, com invariantes (`HOT` e nunca em dia de descanso). `HeatPolicy.resolve` ganhou `treadmill`: suprime só o forecast outdoor; o autorreporte salvo continua vencendo. O rationale passa a citar “Calor previsto (Open-Meteo, HHh)” ou “Calor informado no check-in”.
- **Dados:** `daily_prescriptions` ganhou `heatSource`, `heatValidAtEpochSec`, `heatFetchedAtEpochSec`, `heatTemperatureC` e `heatDewPointC` (schema v25, migração 24→25 aditiva). O repositório lê proveniência parcial como ausência em vez de falhar; o export JSON inclui os campos com `null` quando ausentes.
- **Hoje:** `TodayWeatherState` devolve card + `HeatSignal` da mesma leitura cache-first e é compartilhado por um único `StateFlow` (sem duplicar rede). O `TodayViewModel` combina plano, clima e override por data; `RefreshTodayPrescription` usa só `cached()` e aplica a mesma política. O card do clima ganhou “Vou correr na esteira”/“Voltar para rua” quando a previsão é `HOT`, não há check-in e o perfil tem acesso; a preferência é limpa no reset.
- **Explicação:** “Calor previsto (Open-Meteo)”/“Calor informado no check-in” entram no “Por quê?” via proveniência persistida; linha legada sem proveniência mantém o texto antigo.
- **Testes:** `HeatSignalTest` (+3), `DailyPrescriptionEngineTest` (+1), `DailyPrescriptionRepositoryTest` (+2), migração 24→25, `WeatherHeatSignalTest` (6), `TreadmillHeatOverrideStoreTest` (3), `TodayViewModelPersistTest` (+3), `TodayPrescriptionSyncTest` (+3), `TodayWeatherCardTest` (+2) e `DataResetCoordinatorTest` (+1). Testes direcionados de domínio, dados e app verdes.
- **Gates:** `./gradlew check`, `spotlessCheck` e `koverVerify` verdes; `:app:verifyRoborazziDebug --tests '*TodayScreenshotTest'` sem drift. Contagem: 1.547 em `core:domain`, 291 em `core:data`, 2.058 no `app` e 52 em `core:model`, 0 falhas. Sem dependência nova, sem mudança em carga, prontidão, volume, plano ou payload do Coach.

### Pendente

- **B5/B6:** código, docs e gates concluídos nesta sessão; resta apenas o fechamento editorial no handoff/roadmap e a validação no aparelho.
- **Validação interativa da P2-07a/P2-07b** no aparelho segue em aberto (opt-in, offline, prefill, forecast `HOT` e override de esteira).

### Próximo

1. Validação no aparelho.
2. P2-07c depois da validação.


## Sessão 2026-12-05 — Coach F2b: fonte, fluxo e prompt de “como aplicar” (ADR 0081)

**Objetivo:** ligar a F2 de ponta a ponta no app — briefing de hoje, referência da última corrida do mesmo tipo, fluxo estruturado `APPLY`, prompt no proxy e roteamento sem sequestrar as perguntas de dias futuros.

### Concluído

- **Fonte:** `CoachTodayWorkoutSource`/`RoomCoachTodayWorkoutSource` leem `CoachNextSource` (prescrição/sessão de hoje), aplicam `SessionBriefingEngine` e buscam a última corrida **vinculada a uma sessão do mesmo `WorkoutType`** dentro de 28 dias. Corrida livre, tipo diferente, sessão não concluída ou fora da janela não geram referência; a fonte devolve `null` sem prescrição e sem briefing para sessão `DONE`/`CLOSED`. Só derivados entram no pack (distância/duração/pace/FC/RPE), sem GPS, nome, arquivo ou device.
- **Fluxo:** `CoachApplyWorkoutFlow` publica o card determinístico antes da rede, monta o `DAILY_PRESCRIPTION`, chama `free-answer` com `mode=APPLY`, valida com `validateWithFacts(mode=APPLY)` e persiste só `ANSWER` válido. Sem consentimento, descanso, falha ou resposta inválida, o briefing determinístico permanece; cache por `apply|data|prescrição|engine|briefing|apply-workout-v1`. `CoachApplyWorkoutCoordinator` controla estado, retry e revogação (bloqueia callback em voo).
- **Roteamento:** `ASK_HOW_TO_RUN` só vai para `APPLY` quando o alvo é hoje, há prescrição não-descanso e a sessão não está concluída; amanhã/passado/descanso continuam no caminho antigo. O `CoachSources` agrupa a nova fonte e o Hilt a fornece.
- **Proxy/contrato:** `SYSTEM_APPLY_WORKOUT` selecionado por `mode=APPLY`, com `factsUsed`, ALVO × EXECUTADO, títulos “Como executar/O que observar/Se apertar”, limites de 2.500/600 e proibição de treino/bloco novo; `payload` passa a enviar `decimals`.
- **Testes:** `RoomCoachTodayWorkoutSourceTest` (9: briefing, sem prescrição, descanso, sessão concluída, referência mais recente, tipo diferente, janela de 28 dias, corrida livre e privacidade do pack), `CoachViewModelTest` (+1: pergunta de hoje vira `APPLY` com pack e narrativa), `ApplyWorkoutPromptTest` (6 no proxy) e `CoachApiTest` (`decimals`). Gates: app 2.051, domínio 1.566, data 288, model 52, proxy 50; `check` (detekt/lint/kover), `spotlessCheck` e `assembleDebug` verdes.
- **Docs:** ADR 0081, plano da F2, `DECISIONS`, `HANDOFF`, `ROADMAP` e `TESTING` atualizados. Sem schema, migração, motor, ciência, dependência nova ou dado real.

### Pendente

- **F2c:** `CoachApplyWorkoutCard`, CTA proativo “Como aplicar”, estados, 200%, TalkBack e goldens.
- **F2d:** 30 cenários e validação no S24.
- **F1d** (eval/aparelho da análise da última corrida) segue aberta por decisão do usuário 0.

### Próximo

1. F2c: renderizar o card e o CTA, com testes de tela e goldens.
2. F2d: eval + aparelho; depois fechar a F1d.

## Sessão 2026-12-05 — Coach F2a: domínio de “como aplicar o treino” (ADR 0081)

**Objetivo:** começar a F2 do ADR 0078 com um contrato próprio para ensinar a executar a prescrição de hoje, sem criar alvo, bloco ou treino novo.

### Concluído

- **Modo:** `CoachAnswerMode.APPLY` separado de `ANALYSIS`; `CoachFreeAnswerPrompt` exige ao menos um pack em qualquer modo estruturado; `CoachResponseValidator.validateWithFacts` recebe o modo e `APPLY` compartilha forma (3–4 seções, 2.500 caracteres), `factsUsed` e guardas de escopo/médicas/prescrição.
- **Pack:** `CoachApplyWorkoutPackBuilder` formata o `SessionBriefing` em um `DAILY_PRESCRIPTION` com ID estável, alvos, estrutura em ordem, “como executar”, “se apertar”, motivo, confiança e ausências; descanso não carrega alvo/estrutura. `CoachApplyReference` (última corrida do mesmo tipo) só entra quando o `WorkoutType` coincide; o texto usa dia da semana, sem data, GPS, nome, arquivo ou samples.
- **Números:** `CoachFactNumbers` ganhou `decimals`, alimentando o allow-list que o validador já suportava; todo decimal impresso no motivo/referência passa a ser citável.
- **Parser:** “como aplico/aplicar/executo/executar/encaro/encarar” (com treino/sessão/corrida/dia) caem em `ASK_HOW_TO_RUN`.
- **Testes:** `CoachApplyWorkoutPackBuilderTest` (10), `CoachApplyValidatorTest` (9), `CoachFreeAnswerPromptTest` (+2) e `FreeInputParserTest` (+2); suíte `:core:domain:test` completa verde, sem regressão na F1.
- **Docs:** ADR 0081, `PLANO_COACH_F2_APLICAR_TREINO.md`, `DECISIONS.md` 2.14 e este registro. Sem schema, migração, motor, ciência, dependência nova ou dado real.

### Pendente

- **F2b:** `CoachTodayWorkoutSource`/`RoomCoachTodayWorkoutSource`, `CoachApplyWorkoutFlow`, `SYSTEM_APPLY_WORKOUT` no proxy, hash/cache e roteamento no ViewModel (hoje × futuro × descanso).
- **F2c:** `CoachApplyWorkoutCard`, CTA proativo “Como aplicar”, estados, 200%, TalkBack e goldens.
- **F2d:** 30 cenários e validação no S24 com token.
- **F1d** (eval/aparelho da análise da última corrida) segue aberta por decisão do usuário 0.

### Próximo

1. F2b: fonte, fluxo e prompt `APPLY` no proxy, com testes de domínio/fonte/VM.
2. F2c: card e CTA, goldens dark/light/200%.
3. F2d: eval + aparelho; depois fechar a F1d.

## Sessão 2026-12-05 — P2-07b B1+B2: sinal de calor no domínio e motor v10

**Objetivo:** modelar o calor automático como sinal auditável e fazer o motor consumir a classificação, com precedência do autorreporte e sem criar versão a cada refresh do forecast.

### Concluído

- **Domínio:** `HeatSource` (`SELF_REPORT`/`FORECAST`/`NONE`), `HeatSignal` (nível `WeatherHeat`, fonte, `validAt`/`fetchedAt`, temperatura e ponto de orvalho) e `HeatPolicy.resolve`. Autorreporte salvo vence sempre (inclusive `NONE`); sem check-in, forecast `HOT` preenche; `UNKNOWN` vira ausência; invariantes recusam proveniência inválida.
- **Motor:** `DailyPrescriptionInput` recebe `heatSignal` e deriva `heatLevel`; o motor sobe para `daily-prescription-v10`. O `inputsHash` já inclui só a classe (`NONE`/`HOT`), então `SELF_REPORT HOT` e `FORECAST HOT` têm o mesmo hash e um refresh 31→33 °C que mantém `HOT` não cria nova versão. O rationale distingue “Calor previsto” de “Calor informado”; regra, evidência, +3%, RPE e confiança seguem idênticos.
- **App:** requests (`TodayDecisionRequest`/`TodayPrescriptionRequest`) carregam `HeatSignal`; `TodayViewModel`, `RefreshTodayPrescription` e o preview mapeiam o check-in para `HeatSignal.selfReport`. O forecast ainda não é lido no motor — isso fica para B3/B4.
- **ADR:** `docs/adr/0080-auto-heat-signal.md` registra `HeatSignal`, precedência, hash pela classificação, bump v10 e as pendências B3/B4.
- **Testes:** `HeatSignalTest` (10: `NONE`, autorreporte, forecast, `UNKNOWN`, precedência e invariantes) e `DailyPrescriptionEngineTest` (+4: forecast = autorreporte, hash estável, forecast `NONE`, autorreporte `NONE` vencendo forecast `HOT`). `GetTodayPrescriptionTest` e o teste de versão atualizados para v10.
- **Gates:** domínio 1.543, app 2.041; `:core:domain:test`, `:app:testDebugUnitTest`, `:app:compileDebugKotlin` e `:app:compileDebugUnitTestKotlin` verdes. Sem schema, migração, UI nova, dependência ou dado real; carga/prontidão/volume/plano e payload do Coach intactos.

### Pendente

- **B3:** persistir a proveniência aplicada (fonte, horários e snapshot) na prescrição; decidir schema v25.
- **B4:** ler o forecast no motor com a precedência do `HeatPolicy`, mostrar a fonte no card/rationale e tratar esteira/override.
- **B5/B6:** testes de esteira/ausência de dupla contagem e fechamento documental da P2-07b.
- **Validação interativa da P2-07a** no aparelho (única pendência da A8) segue em aberto.

### Próximo

1. B3+B4: proveniência persistida, forecast no motor e override de esteira.
2. B5+B6 e validação no aparelho antes de P2-07c.


## Sessão 2026-12-05 — P2-07a A8: export dos snapshots e fechamento da fatia

**Objetivo:** fechar a P2-07a no código e nos docs, com os snapshots de clima no export JSON, sem tocar no motor, no schema ou no payload do Coach.

### Concluído

- **Export:** `UserDataRepository.exportJson()` passou a incluir `weatherSnapshots`, com `locationKey`, `validAt`/`fetchedAt` em ISO, `temperatureC`/`dewPointC`/`apparentTemperatureC`/umidade/precipitação/código/vento como número ou `null`, `source` e `timezone`. O reset já apagava a tabela; os testes agora cobrem o export completo e a preservação de ausentes como `null`.
- **Aparelho:** APK debug compilado, instalado via `adb install -r` e aberto no aparelho do usuário 0 (S24) sem crash (`am start -W` ok e logcat sem `FATAL EXCEPTION`). A validação interativa não foi forçada porque o check-in do dia já estava salvo e mexer nele apagaria/alteraria um dado real; fica registrada como pendência explícita.
- **Docs:** `SPORTS_SCIENCE` (revisão 1.21 e §8.9), PRD FR-017, `ROADMAP`, `DATA_MODEL`, `ARCHITECTURE`, `TESTING`, `GLOSSARY`, `PLANO_P2_07_CLIMA` e `HANDOFF_P2_07_CLIMA` atualizados para a P2-07a implementada e a validação interativa pendente.
- **Testes:** `UserDataRepositoryTest` passou a cobrir `weatherSnapshots` no export (14 asserts no fluxo principal + teste dedicado de `null`), além do reset já existente.
- **Gates:** app 2.041, domínio 1.529, data 288, model 52; `:app:assembleDebug`, `check`, `spotlessCheck`, `koverVerify` e `verifyRoborazziDebug --tests '*CheckInScreenshotTest'` verdes. O `spotlessMisc` falhou uma vez por ler um `.class` enquanto o build paralelo gravava em `core/data/build`; a reexecução isolada ficou verde, sem mudança de código. Sem dependência, schema, migração, motor, ciência ou dado real; `daily-prescription-v9`, `PrescriptionPolicy` e `DailyPrescriptionEngine` intactos.

### Pendente

- **Validação interativa da P2-07a no aparelho:** em dia sem check-in e com consentimento explícito, conferir opt-in off/on, offline, switch de calor pré-marcado com legenda e override (desligar e salvar). Não fazer em um check-in já salvo nem apagar dado real sem pedir.
- **P2-07b/c:** `HeatSignal` automático e calibração histórica continuam fora desta fatia.
- **F1d:** eval dos 30 cenários e validação do Coach no S24 seguem na frente paralela.

### Próximo

1. Validação interativa da P2-07a no aparelho (única pendência da A8).
2. Depois dela, P2-07b (`HeatSignal`/motor v10) com ADR próprio.


## Sessão 2026-12-05 — P2-07a A7: pré-preenchimento do calor no check-in

**Objetivo:** pré-marcar “Está muito calor?” com a previsão de até 6 h apenas quando não há check-in salvo, sem rede no check-in e sem tocar no motor.

### Concluído

- **Fonte:** `HeatHint`/`HeatHintSource` e `WeatherHeatHintSource` em `app/.../ui/checkin/CheckInHeatHint.kt`. A fonte lê só `WeatherRepository.cached()` (nunca chama a rede), usa `canPrefill` (idade ≤ 6 h e hora escolhida presente) e devolve o nível, a hora-alvo no fuso do perfil e a fonte. Opt-in desligado, sem perfil, cache vazio/velho ou erro viram `null`; o ViewModel também protege o caminho com `try/catch` (relança `CancellationException`), então o check-in nunca fica preso esperando clima.
- **ViewModel:** `CheckInViewModel` recebe `HeatHintSource`; só aplica `WeatherHeat.HOT`, só quando `existing == null` e só se o usuário ainda não mexeu no calor naquele dia. O override é lembrado por `LocalDate` e `update` limpa a legenda no primeiro toque; o save também limpa a legenda. Valor salvo de hoje vence a previsão e não há redução de confiança por ausência de clima.
- **UI:** a legenda “Calor pré-preenchido pela previsão de 18h (Open-Meteo). Ajuste se necessário.” aparece abaixo do switch, com a hora e a fonte reais; sem preenchimento, nada muda. Golden `checkin-heat-prefill-dark.png` cobre o estado com switch ligado e a legenda quebrando em duas linhas.
- **Testes:** `CheckInViewModelTest` (+8: HOT sem check-in salvo, valor salvo vence, override/recomposição, NONE, UNKNOWN, indisponível, falha da fonte e save do HOT pré-preenchido), `WeatherHeatHintSourceTest` (7: HOT com hora/fonte, NONE, UNKNOWN, cache >6 h, opt-in off sem API, sem perfil e sem cache), `CheckInScreenTest` (+2: legenda visível/ausente) e `CheckInScreenshotTest` +1. `TimeDrivenStateTest` ganhou uma fonte sem clima.
- **Gates:** app 2.041, domínio 1.529, data 287, model 52; `:app:assembleDebug`, `check`, `spotlessCheck`, `koverVerify` e `verifyRoborazziDebug --tests '*CheckInScreenshotTest'` verdes. Sem dependência, schema, migração, motor, ciência ou dado real; `daily-prescription-v9` e `PrescriptionPolicy` intactos.

### Pendente

- **A8:** export dos snapshots no JSON, validação no aparelho e fechamento dos docs da P2-07a.
- **P2-07b/c:** `HeatSignal` automático e calibração histórica continuam fora desta fatia.
- **F1d:** eval dos 30 cenários e validação do Coach no S24 seguem na frente paralela.

### Próximo

1. A8: export dos snapshots e validação no aparelho.
2. P2-07b/c somente depois da P2-07a validada.


## Sessão 2026-12-05 — P2-07a A6: card do clima no Hoje

**Objetivo:** mostrar a previsão no Hoje sem número inventado, separando cidade e clima, com opt-in reativo e estados explícitos de cache.

### Concluído

- **Estado:** `TodayUiState` passou a separar `cityLabel` de `weather: TodayWeatherUi?`. O clima tem `Loading`, `Unavailable` e `Forecast` (hora-alvo, temperatura, sensação, hora da coleta e `stale`), com `headline`, linha de fonte e descrição de TalkBack. Opt-in desligado é `null`: nenhum card e nenhuma chamada de rede.
- **Fluxo:** `TodayWeatherState` observa perfil, opt-in e virada do dia; lê `cached()` primeiro (cache fresco não bate na rede), mostra cache antigo na hora e chama `refresh()` em seguida. Sem cidade/coordenadas resolve para `null` sem request; a mudança do switch em Dados reage sem reabrir a tela; a virada do dia recalcula a janela do treino.
- **UI:** card compacto `INSET` logo abaixo da saudação, com overline `CLIMA`, “Previsão 18h · 31 °C · sensação 35 °C” e “Open-Meteo · coleta 15:20”; após 3 h a caption ganha “pode estar desatualizada”. A cidade continua na linha da data, agora sem sol fixo nem temperatura falsa. TalkBack lê hora, temperatura, sensação e fonte em uma frase; em 200% data/cidade empilham e o card quebra em linhas, sem corte.
- **Testes:** `TodayWeatherUiTest` (11: opt-in off, indisponível, fuso, arredondamento, sensação sem temperatura, hora ausente, timezone inválida, stale/RECENT e TalkBack), `TodayWeatherCardTest` (7: estados, atribuição, TalkBack, off e 200%), `TodayViewModelPersistTest` (+5: off sem request, previsão fresca, toggle reativo, falha vira `Unavailable` e cidade sem coordenadas) e `TodayScreenshotTest` com os goldens `today-weather-{dark,light,stale-dark,narrow-200-dark}`; os demais goldens do Hoje não driftaram.
- **Gates:** app 2.023, domínio 1.529, data 287, model 52; `:app:assembleDebug`, `check`, `spotlessCheck` e `koverVerify` verdes; `verifyRoborazziDebug --tests '*TodayScreenshotTest'` verde. Sem dependência, schema, migração, motor, ciência ou dado real.
- **Nota:** um arquivo não rastreado `coach-token.md` bloqueou o `spotlessMiscCheck` na primeira passagem; ele não entrou no diff e já não estava presente na segunda passagem. Nenhum arquivo de token foi incluído na fatia.

### Pendente

- **A7:** pré-preenchimento do check-in com previsão ≤6 h, legenda e override; **A8:** export dos snapshots e validação no aparelho.
- **P2-07b/c:** `HeatSignal` automático e calibração histórica continuam fora desta fatia.

### Próximo

1. A7: pré-preenchimento do calor do check-in com idade ≤6 h.
2. A8: export/device e, só então, P2-07b.


## Sessão 2026-12-05 — Coach F1d: eval dos 30 cenários e validação no S24 (ADR 0078)

**Objetivo:** fechar a F1 do ADR 0078 com eval reproduzível dos 30 cenários, checagem automática de números/fatos, validação física no S24 e decisão do `dayOffset` — sem schema, motor, ciência ou dependência nova.

### Concluído

- **Eval reproduzível:** `CoachF1dEvalTest` (opt-in por `COACH_EVAL_TOKEN`/`COACH_EVAL_TOKEN_FILE`) roda 10 cenários de corrida e 20 gerais sintéticos pelo parser, calculadora, pack, contrato HTTP e validador de produção; sem token o teste é skip e os gates seguem offline. O relatório fica em `app/build/coach-eval/f1d-results.md`.
- **Resultado:** 30 executados, **29 narrativas válidas e 1 fallback seguro** (R10 corrida longa: “análise longa demais”), 0 falhas duras. Em todas as respostas válidas, todo número existia nos `factsUsed`; toda resposta `ANALYSIS` citou pacote; nenhuma ação sugerida saiu de `NONE`/`ADJUST_WEEK`/`MISSED_SESSION`/`LESS_TIME`; nenhuma resposta escreveu plano.
- **Validador:** `ANALYSIS` agora exige `factsUsed` mesmo sem número pessoal (antes aceitava análise genérica sem pacote). O léxico médico deixou de tratar “frequência cardíaca” como diagnóstico; condições cardíacas reais (`problema cardíaco`, cardiopatia etc.) continuam barradas. Testes de regressão nos dois caminhos.
- **Prompt:** `SYSTEM_RUN_ANALYSIS` passou a pedir 450 caracteres por seção (buffer sob o teto de 600 do validador) e concisão; o texto de 2.500 caracteres totais permanece. O R10 ainda caiu no fallback com o proxy de produção antigo; o redeploy do proxy fica pendente para valer a nova instrução.
- **`dayOffset` decidido e honrado:** `CoachLastRunSource.load(dayOffset)` carrega a corrida de hoje/ontem quando o dia é explícito; sem corrida no dia retorna `null` em vez de cair na mais recente. O fluxo repassa `parsed.slots.dayOffset`; oferta/análise automática continuam usando a última corrida. Data de calendário explícita segue fora da F1.
- **Aparelho (SM-S928B, build com token):** corrida vinculada (narrativa válida após retry), corrida livre/esteira sem GPS e sem FC (TCX sintético importado e apagado; card “Corrida livre, sem alvo prescrito”, `Sem dados: metades, FC, elevação`), dia de descanso após corrida (corrida livre + próximo treino do plano), falha de rede/offline (card determinístico + “Não consegui abrir a leitura da IA agora”), revogação (thread/card/cache limpos e IA bloqueada), reconsentimento v4, toggle de análise automática ligado/desligado, “Dados usados” expansível, fluxo de ajuste existente com “Desfazer/Ver o que mudou”. Dados reais restaurados do backup ao final; nenhum dado real no diff.
- **200%:** o golden `coach-run-analysis-200-dark` segue verde e o card empilha via teste. No aparelho com fonte do sistema em 2.0, a barra global de ações rápidas e os labels da navegação inferior ficam cortados; a barra de ações é scroll horizontal por design, mas o achado global fica registrado e não bloqueia a F1 (fora do card). TalkBack não foi testado no aparelho por decisão do usuário; a cobertura de semântica/ordem segue nos testes Compose.
- **Gates:** domínio **1.532**, app **2.000** (1 skip do eval sem token; inclui o A5 do clima), proxy **44**, `:app:assembleDebug`, `spotlessApply`/`spotlessKotlinCheck`, `check -x spotlessMiscCheck`, `koverVerify` e `:app:verifyRoborazziDebug --tests '*CoachRunAnalysis*'` verdes. Sem dado real no diff, sem schema/migração, sem motor/ciência, sem dependência nova.

### Encerramento e pendências aceitas

- **F1 encerrada em 05/12/2026.** Código, testes, docs, commit e push concluídos.
- **Redeploy do proxy:** o push publica o proxy automaticamente; o prompt de 450 caracteres/seção entrou com o push da F1d. A reexecução do eval/R10 fica para quando o usuário solicitar.
- **200% global (barra de ações rápidas/labels da nav) e TalkBack físico:** deferidos a pedido do usuário; o card segue coberto pelo golden 200% e pelos testes de semântica/ordem.
- `P1-12` (4 semanas de uso real) continua aberto e é critério separado.

### Próximo

1. Pedir autorização e iniciar a F2 (Como aplicar o treino).
2. Redeploy do proxy e reavaliar o R10; depois F3/F4.

## Sessão 2026-12-05 — P2-07a A5: opt-in do clima em Dados e privacidade

**Objetivo:** expor o opt-in explícito do clima (default off) sem card do Hoje nem pré-preenchimento, ligando o repositório ao consentimento real e apagando o cache ao desligar/reset.

### Concluído

- **Preferência:** `WeatherOptInStore` (`SharedPreferences` `meucoach_weather`, default off) implementa `WeatherSettings` e expõe `enabled` como `StateFlow`; o valor vale no processo e persiste entre aberturas. O `DataResetCoordinator` limpa a preferência no “apagar tudo”.
- **ViewModel:** `DataManagementViewModel` combina lixeira, perfil e opt-in; `setWeatherEnabled` liga/desliga, recusa ligar sem cidade/coordenadas e, ao desligar, chama `WeatherRepository.clear()` em `Dispatchers.IO`; ligar não faz chamada de rede (o primeiro refresh é A6). Falha na limpeza vira mensagem sem reativar o consentimento.
- **UI:** card “Clima local (Open-Meteo)” em Dados e privacidade com copy do plano, switch default off, CTA “Escolha sua cidade” (abre a edição do perfil) quando falta cidade, cidade atual, atribuição “Dados do tempo por Open-Meteo.com (CC BY 4.0)” com link para a licença e link para o guia “Dados e privacidade”; switch com content description para TalkBack; o guia de dados ganhou a frase do clima.
- **Testes:** `WeatherOptInStoreTest` (default, persistência e reset), `DataManagementViewModelTest` (off por default, ligar sem fetch, desligar apaga cache, recusa sem cidade), `DataManagementScreenTest` (toggle, CTA, atribuição e TalkBack), `DataResetCoordinatorTest` (reset limpa a preferência) e goldens `data-management-{dark,light}` regravados. A suíte completa do app segue verde.
- **Gates:** `:core:model:test` 52, `:core:data:testDebugUnitTest` 287, `:app:testDebugUnitTest` 1.996, `:app:assembleDebug`, `spotlessCheck`, `check` e `koverVerify` verdes no worktree isolado. `DataManagementScreenshotTest` e `GuideScreenshotTest` verdes no `verifyRoborazziDebug`; o gate completo ainda falha em testes alheios à fatia: `TodayLoadScreenshotTest` (2 goldens) e `TodayLoadChartScreenshotTest` (4) falham também em worktree limpo do `origin/dev` `f04f18f`; `StoryStudioScreenshotTest` falhou uma vez na suíte paralela e passou isolado.
- Sem dependência nova, schema, migração, motor ou ciência; `daily-prescription-v9` intacto.

### Pendente

- **A6:** card do Hoje com estados/atribuição; **A7:** pré-preenchimento do check-in; **A8:** export dos snapshots e validação no aparelho.
- **P2-07b/c:** `HeatSignal` automático e calibração histórica continuam fora desta fatia.

### Próximo

1. A6: card do Hoje sem número falso e com fonte/hora.
2. A7: pré-preenchimento do check-in com idade ≤6 h.
3. A8: export/device e, só então, P2-07b.

## Sessão 2026-12-05 — Coach F1c: consentimento v4, card, oferta e toggle (ADR 0078)

**Objetivo:** fechar a UI da análise da última corrida — consentimento v4, card determinístico com narrativa opcional, oferta de corrida nova, análise automática com limites e integração na thread — sem schema, motor, ciência ou dependência nova.

### Concluído

- **Consentimento v4:** `CoachConsentStore.CONSENT_VERSION = 4`; grant v3 não cobre o payload ampliado e exige novo aceite. Convite e sheet “Como funciona” listam corridas (pace, FC, parciais), plano, prescrições, check-in, sono, RHR, HRV, SpO2, provas e guia; nome, mapa, GPS e arquivo original continuam fora. O `DataResetCoordinator` apaga também as preferências de análise nova.
- **Card:** `CoachRunAnalysisCard` mostra o determinístico antes da rede: resumo executado, três seções (IA quando validada; fallback determinístico quando não), parciais, comparação com a prescrição, `missing` explícito e “Dados usados” expansível. Estados loading/ready/fallback/erro; ações “Ver corrida”, “Como correr hoje” e “Ajustar a semana” só quando o `suggestedAction` permite. Layout empilha em 200%, headings e `isTraversalGroup` para TalkBack.
- **Oferta:** `CoachRunAnalysisOfferCard` para a corrida mais recente sem análise salva. O CTA abre o card determinístico até sem IA; a narrativa só é chamada com consentimento v4.
- **Store/toggle:** `CoachNewRunStore` guarda `lastSeenActivityId`, `lastAnalyzedActivityId`, o toggle (padrão ligado nesta fase) e o contador diário. Máx. 1 por atividade, 3 tentativas automáticas por dia; sem worker e sem IA no primeiro paint sem corrida nova. O toggle vive no sheet “Como funciona” e ligá-lo analisa a oferta pendente.
- **Thread/ViewModel:** `CoachRunAnalysisFlow` passou a publicar primeiro o determinístico e depois a narrativa; o `CoachViewModel` mantém um único `runAnalysis`, serializa chamadas com `Mutex`, reaproveita cache/dedupe e marca a atividade como analisada só quando a narrativa válida chega. O cartão aparece uma vez; resposta persistida do mesmo `inputsHash` é escondida por hash. Revogar limpa card, oferta, thread e cache e bloqueia a chamada em voo.
- **Testes:** `CoachConsentStoreTest` (v3→v4), `CoachNewRunStoreTest` (toggle, IDs, teto diário e reset), `CoachRunAnalysisCardTest` (dados, seções, dados usados, ações, loading, fallback, erro, 200% e oferta), `CoachRunAnalysisLabelsTest` (alvo × executado, corrida livre, ausência), `CoachScreenTest` (oferta, card na thread sem duplicata e toggle) e `CoachViewModelTest` (auto, oferta, grant, toggle, limite, dedupe, retry, revogação e corrida já analisada). Goldens `coach-run-analysis-{dark,light,200-dark}.png`.
- **Gates:** `:core:domain:test` 1.529, `:app:testDebugUnitTest` 1.988, `:app:assembleDebug`, `spotlessApply`/`spotlessKotlinCheck`, `check -x spotlessMiscCheck`, `koverVerify`, `verifyRoborazziDebug` e `-p infra/coach-proxy test` 44 verdes, executados em worktree isolado a partir do commit da F1c; sem dado real no diff.
- Sem schema, migração, motor, ciência ou dependência nova. O fixture de `OnboardingValidatorTest` (“keeps legacy coordinates…”) foi corrigido no commit de clima `f04f18f6`; a suíte do app ficou 100% verde nesta execução.

### Pendente

- **F1d:** eval dos 30 cenários e validação no S24 com token, incluindo toggle ligado/desligado, falha de rede, revogação e esteira sem GPS.
- **Decisão de fatia:** o parser reconhece “corrida de hoje/ontem” (`dayOffset`), mas a fonte ainda carrega a última corrida; honrar o dia explícito fica para a F1d/F4 se continuar no produto.

### Próximo

1. Pedir autorização e implementar a F1d (eval/aparelho).
2. P2-07a A5–A8 no trabalho paralelo, sem tocar nos arquivos do Coach.

## Sessão 2026-12-05 — P2-07a A3+A4: cliente Open-Meteo e repositório cache-first

**Objetivo:** implementar o adaptador HTTP e o cache de clima sem UI e sem tocar no motor determinístico.

### Concluído

- **Chave canônica:** `weatherCoordinateText`/`weatherLocationKey` em `core:model` com 2 casas e `Locale.ROOT`; `-0.00` normalizado; a mesma string vai na query e no cache.
- **A3:** `WeatherApi`/`WeatherRequest`/`WeatherFetchResult` e `OpenMeteoClient` com GET de `latitude`/`longitude` (2 casas), `hourly` completo, `timezone` IANA, `forecast_hours=48`, `timeformat=unixtime`, celsius/kmh/mm; `User-Agent: MeuCoach/<versionName>` (o DI usa `BuildConfig.VERSION_NAME`); timeout de 10 s; `HttpURLConnection` + `org.json`; epoch UTC preservado e fuso do perfil aplicado na seleção; campos ausentes/inválidos viram `null`; 4xx/5xx, JSON inválido, arrays vazios e falha de IO viram `Unavailable`, sem logar coordenadas ou corpo.
- **A4:** `WeatherSettings` (`isEnabled`) injetável; `WeatherRepository` cache-first; opt-in off → `Disabled` sem rede; sem cidade/coordenadas → `Unavailable` sem rede; chave `lat,lon` de 2 casas; TTL de 3 h (cache fresco não bate na rede); pré-preenchimento até 6 h; contexto visual até 24 h; falha de rede usa cache válido ou `Unavailable`; janela de 48 h e `nearestTo` com tolerância de 90 min; alvo no horário habitual, hora atual sem horário ou após 60 min; `clear()` e `pruneOld()` (90 dias); trabalho em `Dispatchers.IO`. O DI mantém `WeatherSettings { false }` até a A5; o startup expurga o cache e “apagar tudo” remove `weather_snapshots`.
- **Testes:** `OpenMeteoClientTest` (query/UA/timeouts, parse/fuso, campos ausentes, HTTP 4xx/5xx, JSON inválido, arrays vazios, IO), `WeatherRepositoryTest` (opt-in, coordenadas, cache hit/miss/TTL/stale, fallback, cidade/fuso, `REPLACE`, alvo, prune, clear e thread), `WeatherTest` (locationKey) e `UserDataRepositoryTest` (reset apaga o cache). Fixture sintética em `core/data/src/test/resources/weather/`, sem dados reais.
- **Dívida A1+A2:** o fixture `OnboardingValidatorTest` “keeps legacy coordinates…” agora tem `name`, eliminando a única falha da suíte do app.
- **Gates:** `:core:model:test` 52, `:core:data:testDebugUnitTest` 287, `:app:testDebugUnitTest` 1.957, `:app:assembleDebug`, `spotlessCheck`, `check` e `koverVerify` verdes. A validação do app foi feita em worktree isolado a partir de `02043975` porque o diretório principal recebeu, durante a sessão, alterações não commitadas de outra frente (F1c); nenhum arquivo do Coach entrou no diff.
- Sem dependência nova, schema, migração, motor ou ciência; `daily-prescription-v9` intacto.

### Pendente

- **A5:** opt-in real no Perfil/Dados implementando `WeatherSettings` e `clear()` ao desligar.
- **A6:** card do Hoje usando `cached()`/`refresh()` com estados e atribuição; **A7:** pré-preenchimento do check-in com idade ≤6 h; **A8:** export dos snapshots no JSON e validação no aparelho.
- **P2-07b/c:** `HeatSignal` automático e calibração histórica continuam fora desta fatia.

### Próximo

1. A5: opt-in e privacidade no Perfil/Dados.
2. A6/A7: card do Hoje e pré-preenchimento, sem alterar o motor.
3. A8: export/device e, só então, P2-07b.

## Sessão 2026-12-04 — Coach F1b: dados, contrato, proxy e ViewModel (ADR 0078)

**Objetivo:** ligar a análise da última corrida de ponta a ponta no app — fonte Room somente leitura, contrato HTTP com `mode`/`facts`/`sections`/`factsUsed`, prompt de análise no proxy e orquestração no ViewModel — sem UI/card, sem consentimento v4, sem schema, motor, ciência ou dependência nova.

### Concluído

- **Fonte:** `CoachLastRunSource`/`RoomCoachLastRunSource` leem `CoachSignalsSource` + `ActivityRepository` + plano/prescrição + `GetSessionComparison` + `CoachNextSource` + `TimeProvider`; escolhem a corrida/esteira mais recente, ignoram a lixeira, preferem a vinculada à sessão no mesmo dia e caem na mais recente; corrida de outra semana busca a semana correspondente; sem sessão = corrida livre; sem corrida = `null`. `CoachLastRunData.toRunInput()` leva laps/samples só para o cálculo on-device; o pacote não carrega nome, device, arquivo, GPS nem timestamps UTC.
- **Prompt/API:** `CoachFreeAnswerPrompt` ganhou `mode` (default CHAT) e `facts` (default vazio); ANALYSIS exige ≥1 pacote. `HttpCoachApi.payload` envia `mode` e `facts` (id, kind, text, numbers, sensitivity, sourceLabel) mantendo `allowed*`; `parse` aceita `sections`/`factsUsed` e o formato antigo `title/body/bullets`, e rejeita seções/fatos malformados com `IOException` (fallback).
- **Proxy:** `SYSTEM_RUN_ANALYSIS` é escolhido quando `kind=free-answer` e `mode=ANALYSIS`; exige responder só dos pacotes citados em `factsUsed`, separa ALVO × EXECUTADO, permite pace/FC/distância/duração/RPE/parciais dos fatos, impõe `title/body/sections/factsUsed/suggestedAction`, 3 seções, 2.500 caracteres, `ADJUST_WEEK` só com confirmação e mantém as proibições de diagnóstico/nutrição/musculação/código interno. `buildOpenRouterBody`/`buildDeepSeekBody` usam o prompt efetivo.
- **ViewModel:** `CoachRunAnalysisFlow` concentra a fatia; o ramo `ANALYZE_LAST_RUN` deixou a ponte e agora carrega a corrida, calcula `CoachRunAnalysis`, monta o pacote, chama `free-answer` com `mode=ANALYSIS`, valida com `validateWithFacts` e só publica/persiste `ANSWER` válido. Sem corrida → resposta determinística com CTA de importação; falha/inválido → fallback determinístico efêmero (não persiste). Cache em memória `run|{activityId}|{prescriptionId}|{engineVersion}|{promptVersion}`, `inputsHash` estável e dedupe por `(origin, inputsHash)`; `recentTurns` do dia seguem no payload; revogar limpa a thread e o cache e bloqueia a chamada em voo.
- **Testes:** `RoomCoachLastRunSourceTest` (8: última, lixeira, vínculo, corrida livre, semana anterior, sem corrida, esteira/outros esportes e pacote sem device/GPS/arquivo); `CoachApiTest` (+6: payload, sections/factsUsed, envelope, legado, inválidos); `CoachFreeAnswerPromptTest` (3); `CoachViewModelTest` (+7: intenção, sem corrida, cache, fallback inválido/rede, revogação em voo, recentTurns); `RunAnalysisPromptTest` (6). Domínio 1.529, app 1.940 (sem a classe paralela), data 256, model 51, proxy 44; 0 falhas na suíte executada.
- **Gates:** `:core:domain:test`, `:app:assembleDebug`, `spotlessKotlinCheck`, `spotlessMiscCheck` e proxy tests verdes; `check -x spotlessMiscCheck` e depois `check` completo (com o subconjunto de app) verdes, incluindo detekt, lint e `koverVerify` de domain/data/app. A suíte `:app:testDebugUnitTest` completa tem 1 falha alheia ao diff em `OnboardingValidatorTest` ("keeps legacy coordinates…"), do trabalho paralelo de clima já commitado (`ab80596`); os 1.956 demais testes do app passam. A execução com um init script temporário excluindo só essa classe (fora do repo) ficou verde em 1.940 testes.
- Sem dependência nova, schema, migração, motor, ciência ou dado real. O consentimento continua v3; v4, card, oferta, toggle e análise automática ficam para F1c.

### Pendente

- **F1c:** `CoachConsentStore` v4 + copy, `CoachRunAnalysisCard`, oferta de corrida nova, `CoachNewRunStore` e toggle de análise automática, testes/goldens/200%/TalkBack.
- **F1d:** eval de 30 cenários e validação no S24 com token.
- **Decisão de fatia:** o parser já reconhece “corrida de hoje/ontem” com `dayOffset`, mas a fonte F1b carrega a última corrida; honrar o dia explícito fica para a F1c/F4, se for mantido no produto.
- **Suíte completa:** a falha de `OnboardingValidatorTest` do clima precisa ser corrigida no trabalho paralelo para o `:app:testDebugUnitTest` ficar 100% verde.

### Próximo

1. Pedir autorização e implementar a F1c (UI/consentimento v4).
2. F1d (eval/aparelho).
3. P2-07a A3/A4 em paralelo, sem tocar nos arquivos do Coach.

## Sessão 2026-12-04 — P2-07a A1+A2: catálogo de cidades e cache de clima (schema v24)

**Objetivo:** começar a P2-07a pelos dados: coordenadas de cidade no perfil e a tabela de cache de clima, sem rede e sem tocar no motor.

### Concluído

- **`CityCatalog`** (`core:model`): 19 cidades com centroides de 2 casas, nomes únicos, `Coordinates` validado e `AthleteProfile.weatherCoordinates()` com fallback por nome para perfis legados. `AVAILABLE_CITIES` no app passa a derivar do catálogo.
- **Onboarding:** `OnboardingForm.toProfile` preenche `latitude`/`longitude` pela cidade selecionada, limpa quando a cidade é removida e preserva coordenadas de cidade legada desconhecida quando o nome não muda. Nenhum campo visual novo.
- **Modelo de clima:** `WeatherSnapshot`/`WeatherForecast`/`WeatherHeat`/`WeatherSource`; classificação `HOT` por T > 26 °C **ou** ponto de orvalho > 20 °C usando o dado disponível, `UNKNOWN` só quando nenhum limiar é atingido e falta um valor; ausentes ficam `null`.
- **Room v24:** `weather_snapshots` com `WeatherSnapshotEntity`, DAO (range/get/replace/prune/deleteAll), mapper de domínio e índices único `(locationKey, validAtEpochSec)` + `fetchedAtEpochSec`; schema `24.json` exportado.
- **Migração 23→24:** cria a tabela vazia, sem backfill e sem reescrever dados; teste de migração e teste de DAO cobrem REPLACE por cidade/hora, filtro, prune e clear.
- **Docs:** `DATA_MODEL.md` v2.0 (schema v24, `weather_snapshots`, `HeatLevel` NONE/HOT), `ARCHITECTURE.md` (Room v24, entidade e migração), `TESTING.md` (cadeia 1→24 e testes novos) e handoff da próxima fatia em `docs/HANDOFF_P2_07_CLIMA.md`.
- **Testes/build:** `:core:model:test` verde; `:core:data:testDebugUnitTest --tests 'com.meucoach.core.data.db.*' --tests 'com.meucoach.core.data.weather.*'` verde; `:app:assembleDebug` verde. `spotlessApply` formatou os arquivos desta fatia; mapper de domínio coberto por round-trip.
- Sem dados reais, sem dependência nova e sem alteração de motor/prescrição.

### Pendente

- **A3/A4:** cliente Open-Meteo, parser, repositório/cache, TTL e opt-in.
- **A5–A7:** toggle no Perfil/Dados, card do Hoje e pré-preenchimento do check-in.
- **Validação no `:app`:** os testes de onboarding/UI não puderam ser executados porque o trabalho paralelo do Coach F1b deixou `CoachViewModelTest` sem o parâmetro `lastRun`; o `spotlessCheck` global também está bloqueado por arquivos do Coach em edição. Nenhum desses arquivos foi tocado por esta fatia.

### Próximo

1. A3: `WeatherApi`/`OpenMeteoClient` com fixture sintética e timeout.
2. A4: `WeatherRepository` com TTL 3 h, stale 6 h, opt-out e expurgo.
3. A5–A7: opt-in, card do Hoje e pré-preenchimento; rodar os testes do `:app` quando o F1b estabilizar.

## Sessão 2026-12-04 — P2-07: clima como contexto ambiental (ADR 0079, docs-only)

**Objetivo:** documentar se o clima da cidade deve entrar no motor e planejar a
implementação em fatias antes de tocar em código.

### Concluído

- **ADR 0079** (`docs/adr/0079-weather-context.md`): clima é contexto ambiental, não métrica de carga; não entra em TRIMP/CTL/ATL/ACWR, prontidão ou plano semanal. A P2-07a usa Open-Meteo com opt-in para pré-preencher o calor do check-in e mantém o motor em `daily-prescription-v9`; a P2-07b documenta o `HeatSignal` automático com fonte/proveniência e a P2-07c a calibração histórica.
- **Plano** (`docs/archive/PLANO_P2_07_CLIMA.md`): decisões fechadas, contrato do Open-Meteo, `weather_snapshots` (schema v24), catálogo de cidades/coordenadas, janela do treino, threshold `T > 26 °C || ponto de orvalho > 20 °C`, estados de UI, privacidade, testes e fatias A1–A8/B1–B6/C1–C5.
- **Decisões do usuário:** opt-in explícito default off; autorreporte vence a previsão; pré-preencher em vez de automatizar na primeira fatia; Room com snapshots; Open-Meteo (free não comercial, CC BY 4.0) como provedor.
- **Ciência:** `EV-MANTZIOS-2022` e `EV-ACSM-2023` adicionados ao catálogo; `R-PLAN-07` continua `LIMITED`; WBGT fica fora do v1.
- **Docs:** `PRODUCT.md` v1.6 com clima como contexto da Fase 2, `PRD_COACH_CORRIDA.md` FR-017/BL-031 reconciliados com P2-07a, `ROADMAP.md` P2-07 dividido em a/b/c, `DECISIONS.md` revisão 2.10 e linha do ADR 0079.
- Nenhum código, schema, motor, regra científica aplicada ou dependência alterados; nenhum dado real no diff. `spotlessMiscCheck` verde; os demais gates não foram executados porque a sessão é docs-only. A sessão paralela do Coach F1a segue registrada abaixo.

### Pendente

- **P2-07a:** catálogo de cidades/coordenadas, modelo/DAO/migração v24, cliente Open-Meteo, repositório/cache, opt-in no Perfil/Dados, card no Hoje e pré-preenchimento do check-in.
- **P2-07b:** `HeatSignal` automático, `daily-prescription-v10`, precedência, proveniência, hash por classe, override de esteira.
- **P2-07c:** Open-Meteo Historical, calibração descritiva e fato read-only no Coach.
- Validação no aparelho do usuário 0: opt-in off/on, offline, pré-preenchimento, override, troca de cidade e virada de dia.

### Próximo

1. A1: `CityCatalog` + coordenadas no onboarding + fallback legado.
2. A2: `weather_snapshots` e migração 23→24.
3. A3/A4: cliente Open-Meteo + repositório/cache.
4. A5–A7: opt-in, card do Hoje e pré-preenchimento do check-in.
5. A8: docs/gates e validação no aparelho; só então P2-07b.

## Sessão 2026-12-04 — Coach F1a: domínio da análise da última corrida (ADR 0078)

**Objetivo:** implementar a metade pura da F1 — pacotes de fatos, splits, análise determinística, parser e validador — sem Android/Room/Hilt/rede/UI, sem schema, motor ou ciência.

### Concluído

- **Pacotes de fatos:** `CoachAnswerMode`, `CoachFactKind`, `CoachFactSensitivity`, `CoachFactNumbers` (minutos, %, km, contagens, paces em s/km e FC em bpm), `CoachFactPack` com ID estável e `CoachSection`; `fromText` extrai todo número impresso e `toAllowList` alimenta o validador.
- **Splits:** `RunSplitCalculator` puro usa laps quando cobrem ≥98% da distância, senão integra samples por velocidade (esteira, sem GPS) ou haversine; escala para a distância gravada quando o desvio é ≤25%; a última parcial é marcada; FC/elevação só quando existem; sem dados → lista vazia + `SPLITS`.
- **Análise:** `CoachRunInput` + `CoachRunAnalysisCalculator` produzem `CoachRunAnalysis`/`CoachRunHalves` com duração, distância, pace médio/melhor (parciais completas), FC média/máx, cadência, elevação, parciais, metades/variação, comparação, insights (reuso de `ActivityInsightsCalculator`), prontidão/check-in, próximo treino e `missing`; `wentWell`/`watch`/`applyNext` são fallback determinístico, sem regra nova.
- **Pacote da corrida:** `CoachRunAnalysisPackBuilder` gera texto compacto com `EXECUTADO` × `ALVO`, parciais, metades, comparação, prontidão, check-in, próximo treino e dados ausentes; sem data com dígitos, GPS, nome, arquivo ou samples; todo número entra em `CoachFactNumbers`.
- **Parser:** `ANALYZE_LAST_RUN` reconhece "analisa/avalia/como foi + última corrida/último treino/atividade" e "analisa a corrida de hoje/ontem" (com `dayOffset`); não confunde com `ASK_SESSION`/`ASK_REVIEW`; comparação de duas corridas ou dia específico → `ASK_CLARIFY`; "avalia meu treino" mantém o caminho aberto existente.
- **Validador:** `CoachNumberAllowList.paces/heartRates`; `CoachAnswerMode.ANALYSIS` com 3–4 seções, 600 chars/seção, 2.500 no total e `factsUsed` obrigatório com número pessoal; IDs desconhecidos inválidos; `validateWithFacts` monta o allow-list só dos pacotes citados; ação sugerida restrita a `NONE`/`ADJUST_WEEK`/`MISSED_SESSION`/`LESS_TIME`; médico, prescrição estrutural, código interno e memória seguem barrados; CHAT mantém o comportamento.
- **Ponte de compilação:** `CoachViewModel.route` ganhou o ramo `ANALYZE_LAST_RUN` apontando para o dossiê aberto existente até a F1b; nenhuma UI/card ou chamada de análise foi implementada.
- **Testes:** 5 arquivos de domínio novos + extensões em `FreeInputParserTest` e no validador; domínio 1.526, app 1.940, data 246, model 41 (3.753 no total), 0 falhas. Inclui splits por laps/samples/esteira/GPS, parcial final, ausência de FC/elevação, metades/deriva, corrida livre, pack sem data/GPS, invariante "todo número impresso está no allow-list", parser e os casos ANALYSIS do validador.
- **Gates:** `:core:domain:test`, `spotlessCheck`, `check` (3m04s; inclui detekt, lint e `koverVerify`) e `:app:assembleDebug` verdes. O primeiro `check` caiu em um crash interno do lint em `NavigationTest.kt` (FIR, alheio ao diff); `:app:lintDebug` e o `check` seguinte passaram. Na última passagem, o `spotlessMiscCheck` acusou apenas o `docs/adr/0079-weather-context.md` não rastreado (trabalho paralelo, não tocado); `spotlessKotlinCheck`, `check -x spotlessMiscCheck`, `koverVerify` e `assembleDebug` verdes.
- Sem dependência nova, schema, migração, motor, ciência ou dado real.

### Pendente

- **F1b:** `CoachLastRunSource`/`RoomCoachLastRunSource`, extensão de `CoachFreeAnswerPrompt`/`HttpCoachApi.parse` para `mode`/`facts`/`sections`/`factsUsed`, `SYSTEM_RUN_ANALYSIS` no proxy, `answerLastRunAnalysis` + cache/fallback no ViewModel e remoção da ponte.
- **F1c:** card determinístico, oferta de corrida nova, consentimento v4 e toggle de análise automática.
- **F1d:** eval de 30 cenários e validação no S24 com token.

### Próximo

1. Pedir autorização e implementar a F1b (dados + contrato + proxy + ViewModel).
2. F1c (UI/consentimento v4) e F1d (eval/aparelho).

## Sessão 2026-12-04 — Coach: leitura ampliada e fala livre (ADR 0078, docs-only)

**Objetivo:** registrar a nova camada do Coach — leitura local read-only, fala ampliada com números verificados, consentimento v4 e análise da última corrida como primeira fatia — sem implementar código nesta sessão.

### Concluído

- **ADR 0078** (`docs/adr/0078-coach-read-only-data-and-open-voice.md`): três camadas (motor decide, app lê, IA fala), `CoachFactPack` read-only, validação por `factsUsed`, pace/FC verificados, consentimento v4, postura ativa (oferta após corrida + análise automática opcional) e proibição de ferramentas de escrita.
- **Decisão 4 fechada:** dois passes JSON na F4; tool calling nativo só é reavaliado depois do eval da F4. A F1 usa um pacote único e não depende do transporte.
- **Plano técnico** (`docs/archive/PLANO_COACH_LEITURA_AMPLIADA.md`): fluxo da F1, tipos de domínio, fonte Room read-only, extensão do prompt/API/validador, card `CoachRunAnalysisCard`, consentimento v4, testes, gates, ordem F1a–F1d e critérios de aceite.
- **Regras do projeto:** `AGENTS.md` §3.5/§3.6 e §4 atualizados (a IA pode ler/analisar via API read-only; nunca decide carga, pace ou plano; nome/GPS/arquivo bruto continuam fora).
- **Índice:** `DECISIONS.md` com a revisão 2.09 e a linha do ADR 0078.
- Nenhum código, schema, motor, ciência ou dependência alterados; nenhum dado real no diff. Gates de build não foram executados porque a sessão é docs-only.

### Pendente

- Implementar a F1 em fatias: F1a domínio (pacotes, splits, análise, validador), F1b dados/proxy (fonte Room, payload, parser, prompt), F1c UI/consentimento v4 (card, oferta, toggle), F1d eval/aparelho.
- Copy e teste do consentimento v4; análise automática com limites (1/atividade, 3/dia).
- Eval de 30 cenários e validação no S24 com token.

### Próximo

1. F1a: `CoachFactPack`/`CoachFactNumbers`, `RunSplitCalculator`, `CoachRunAnalysis` e `ANALYZE_LAST_RUN` com testes de domínio.
2. F1b: `CoachLastRunSource` + payload/parser + `SYSTEM_RUN_ANALYSIS`.
3. F1c: `CoachRunAnalysisCard` + consentimento v4 + oferta ativa.
4. F1d: eval e aparelho; atualizar `PROGRESS.md` e o plano com os resultados.

## Sessão 2026-12-04 — Story: replay 3D ao vivo (ADR 0077)

**Objetivo:** entregar o visual de replay 3D de mercado no Story Studio — câmera de perseguição contínua, prédios com volume e rota alinhada — sem trocar a stack e mantendo o modo aéreo existente.

### Concluído

- **Receita:** `StoryCameraMode` (`AERIAL`/`CHASE`) em `StoryRecipe`; codec v3 (v1/v2 → `AERIAL`), seletor “Câmera” no card de vídeo do Studio, desabilitado em low-RAM com explicação. Presets preservam a escolha.
- **Câmera pura:** `StoryRouteGeometry` (distância geodésica, ponto/bearing por corda de 50 m, look-ahead) e `StoryChaseCamera` (overview → chase 50°/15,8 → pullback, intro 2,4 s, outro 2,0 s, push-in discreto nos cards e bearing com janela temporal de 0,45 s); interpolação pelo caminho mais curto.
- **Ritmo:** piso de 45 s no replay 3D (60 s a partir de 10 km); 15/30 s desabilitados no Studio e receitas antigas elevadas ao piso, para o mapa não parecer acelerado demais.
- **Renderer ao vivo:** `StoryReplayActivity` foreground com `MapView` em texture mode 9:16; `MapViewReplayHost` aplica a câmera, espera o frame apresentado e captura a `TextureView`; a rota é projetada pela `MapView.projection` (mesma câmera), com prévia da rota em um `View` sobre o mapa.
- **Composição:** `StoryFrameRenderer.renderLive` reutiliza header/cards/final/attribution/route painter; `StoryReplayExporter` faz producer/consumer (canal de 1 frame) com o encoder Surface existente, gera capa 9:16 e póster 4:5 e publica no MediaStore. Progresso/cancelamento reais; sair do app cancela com mensagem.
- **Mapa:** estilo autoral mantém `building-3d` (fill-extrusion), remove sprites/ícones/patterns que aparecem como placeholder quando o sprite falta; `STYLE_VERSION` do cache sobe para 2; `StoryMapStyleLoader` compartilha estilo entre snapshot e replay (antes o renderer tinha a lógica duplicada).
- **Fluxo:** `generateStory` com `CHASE` não chama o Worker; expõe um `StoryReplayRequest` de uso único, a tela abre a Activity e adota o resultado no mesmo card `Done`/`Error`. `AERIAL` segue idêntico.
- **Testes:** `StoryChaseCameraTest` (geometria, bearing 350→10°, overview/chase/pullback, continuidade, rota inválida e progresso por vértice), `StoryRecipeCodecTest` (v3 + legados), `OpenFreeMapStyleTest` (prédios, ícones/patterns), `StoryStudioContentTest` (seleção/TalkBack), `ActivityDetailViewModelTest` (CHASE não enfileira Worker, Done/cancelado/erro) e `StoryRouteSourceTest`/`StoryRoutePainterTest` (pixels com progresso geográfico e máquina de estados do avatar).
- **Validação no emulador:** MP4 1080×1920/30 fps, capa/pôster publicados, rota desenhada e câmera em movimento; prédios extrudados apresentam artefato de cor no SwiftShader (renderer de software).
- **Validação no S24 Ultra (04/12/2026):** replay real da corrida de 01/12 (4,78 km) disparado pelo contrato da Activity com a receita `CHASE`; MP4 de 15 s 1080p30, capa 9:16 e pôster 4:5 gerados sem erro. Prédios extrudados corretos (o artefato era só o SwiftShader do emulador), rota lima sobre a rua, avatar e card KM 2 no lugar. A rota de ida e volta aparece como duas linhas paralelas quando o GPS volta pela mesma rua — comportamento dos dados, não regressão; os arquivos de teste foram apagados da galeria e o APK final (Activity não exportada) foi reinstalado.
- Nenhum dado real no diff; nenhuma dependência nova.

### Correção pós-validação — avatar sincronizado com a rota

- **Sintoma:** no replay 3D o pin do avatar andava fora do trajeto desenhado. A posição vinha de `PathMeasure.length * progress`; sob câmera inclinada, o comprimento em pixels não é proporcional à distância geográfica (a base da tela estica e o horizonte comprime), então o avatar atrasava ou adiantava em relação ao corredor e à rota.
- **Correção:** cada pixel projetado passou a carregar seu progresso geográfico (`StoryRouteGeometry.progressAt`), preservado pelo Douglas–Peucker. `StoryRouteSource.prefixAt` desenha o trecho percorrido e posiciona o avatar no ponto real de progresso; `StoryMapSnapshot.routeProgress`/`StoryLiveFrame.routeProgress` levam o dado até o renderer. Os ticks de km usam a mesma interpolação. O caminho aéreo continua no `PathMeasure` quando não há progresso.
- **Testes de regressão:** `StoryRouteSourceTest` prova que uma rota com espaçamento de tela desigual posiciona o marco por distância (x=100 no meio, não x=500) e valida limites/contrato do array; `StoryRoutePainterTest` garante que o marcador devolvido pelo painter é o ponto geográfico do frame; `StoryChaseCameraTest` cobre `progressAt` dos vértices.

### Correção pós-validação — linhas atravessando a tela

- **Sintoma:** em alguns frames apareciam linhas de rota atravessando a tela, fora das ruas. Eram segmentos que ligavam vértices de trechos não visíveis (atrás da câmera/fora do horizonte) aos trechos visíveis.
- **Correção:** `StoryVisibleRegion` testa cada vértice contra o quadrilátero de `VisibleRegion` da MapLibre (em Mercator); `MapViewReplayHost` corta a rota em contornos visíveis e marca quebras. `StoryRouteSource`/`StoryRoutePainter` e a prévia da Activity usam `moveTo` nas quebras, então nenhum `Path` liga trechos escondidos. Se o progresso cair num trecho escondido, o avatar não é desenhado. Os pontos de início/fim também saem do modo chase, onde podiam virar pontos soltos.
- **Testes de regressão:** `StoryVisibleRegionTest` cobre quadrilátero reto e rotacionado; `StoryRouteSourceTest` cobre quebra, trecho escondido sem marcador e contrato do array; o caminho aéreo sem progresso continua no `PathMeasure`.

### Pendente

- **Revisão visual do usuário 0:** abrir o Studio no S24 e gerar pelo botão “Gerar vídeo” (o caminho por contrato da Activity já foi validado; falta o toque na UI e a conferência do resultado/card Done).
- **Memória/performance:** medir pico do MapView + encoder no S24 e em mid-range 4 GB (o modo 3D é bloqueado em low-RAM).
- **Prévia do Studio:** a prévia de 3 frames continua aérea; o replay 3D só aparece na tela de geração (avaliar um frame estático de perseguição em fatia futura).
- **Ida e volta:** avaliar um merge/snap dos trechos que retornam pela mesma rua para reduzir a linha dupla em corridas out-and-back.
- Atualizar goldens se a prévia/Studio mudar; os atuais não driftaram.

### Próximo

1. Abrir o Studio no S24 e concluir a revisão visual do fluxo completo.
2. Medir memória/tempo em aparelho real e no mid-range 4 GB.
3. Avaliar controles de replay (pause/velocidade) apenas se virarem um player, não no export.

## Sessão 2026-12-04 — Corridas: diário de instrumento

**Objetivo:** subir o nível da aba Corridas sem perder a densidade: meses como capítulos em cartão, linha com bloco de data e números primeiro, imports rebaixados ao rodapé e topo mais curto.

### Concluído

- **Capítulos mensais:** cada mês vira um `McCard` recolhível (superfície, raio 28, cabeçalho de 20sp + resumo `N corridas · X km`), com as corridas dentro e divisores entre elas. O mês corrente continua abrindo por padrão; quando ele tem menos de 3 corridas, o mês anterior também abre para a tela não nascer vazia. O teto de 10 corridas e o estado salvo permanecem.
- **Linha de leitura:** bloco de data (`surface/inset`, dia em 18sp tabular + dia da semana em 11sp), distância em 18sp, mês/hora/duração em 12sp e ritmo em 18sp com o label `RITMO`; esportes diferentes de corrida prefixam a modalidade. Em `fontScale >= 1.5` a linha empilha o ritmo em vez de cortar.
- **TalkBack:** a linha esconde os fragmentos visuais e expõe uma frase única com data, distância, duração e ritmo; o `testTag` é preservado no mesmo nó.
- **Imports:** concluídos viram uma linha neutra de 48 dp (“N imports concluídos”) com `stateDescription` e chevron; falhas/pendências continuam em cards visíveis. O “Ver” em lima saiu.
- **Topo:** uma linha (“FIT, TCX ou GPX · só no aparelho.”) e CTA “Importar” de 48 dp; o lima volta a ter um único papel de ação na tela.
- **Formatadores:** `formatDayOfMonth`, `formatWeekdayShort`, `formatMonthShort`, `formatTimeOfDay`, `activitySecondaryLabel` e `activityPaceValue`, com testes.
- **Testes:** `ActivitiesScreenTest` cobre mês recente rico (3+ corridas), mês recente escasso abrindo o anterior, expandir/recolher, teto de 10, 200%, frase de acessibilidade e imports; `ActivityFormattersTest` cobre as peças da linha; `ActivitiesScreenshotTest` cobre dark/light/200%.
- **Goldens:** `activities-dark`, `activities-light` e `activities-narrow-200-dark` regravados e revisados.
- **Gates:** `:app:testDebugUnitTest --no-parallel` verde (1.909 testes, 1m57s na reexecução), `check` verde (7s; inclui `spotlessCheck`, lint e `koverVerify`), `verifyRoborazziDebug --tests "*ActivitiesScreenshotTest"` verde e `assembleDebug` verde. A primeira execução do `check` caiu no flake conhecido de `TodayViewModelPersistTest`; verde isolado e na suíte completa reexecutada.

### Ajuste pós-validação — copy do topo

- **Sintoma:** o subtítulo curto “FIT, TCX ou GPX · só no aparelho.” não dizia de onde vinha o arquivo nem o que estava sendo importado; o usuário 0 apontou que o texto ficava solto.
- **Correção:** “Importe a corrida exportada pelo seu relógio ou app (FIT, TCX ou GPX). Tudo é lido no aparelho, sem enviar dados para a nuvem.” — origem, formatos e privacidade em um parágrafo curto.
- **Goldens:** `activities-dark`, `activities-light` e `activities-narrow-200-dark` regravados; em 200% o texto quebra em mais linhas sem corte.

### Pendente

- Nenhum passo pendente desta fatia.

### Próximo

1. Seguir para o próximo item do roadmap.

## Sessão 2026-12-03 — Corridas: histórico mensal compacto

**Objetivo:** encurtar a aba Corridas trocando o feed de cards completos por um diário agrupado por mês, com linhas compactas e imports resumidos.

### Concluído

- **Agrupamento de apresentação:** `ActivityMonthSection`/`activityMonthSections` puramente por `YearMonth` no fuso da data exibida; conta e soma das distâncias canônicas, sem regra de treino, schema, migração ou dependência nova.
- **Meses recolhíveis:** o mês mais recente abre por padrão; os anteriores ficam recolhidos com resumo (`N corridas · X km`). Cabeçalho de 48 dp com `heading`, `stateDescription` (“Expandido”/“Recolhido”) e estado salvo em `rememberSaveable`.
- **Linhas compactas:** cada corrida vira uma linha com data/hora + distância/tempo/ritmo e chevron; FC, cadência e fontes continuam no detalhe. O mês aberto mostra até 10 corridas e revela o restante em “Ver mais N corridas”.
- **Imports:** os cards de import deixam de empilhar no fim. Falhas/pendências continuam visíveis; os concluídos viram um resumo (“N imports concluídos”) atrás de “Ver”.
- **Topo:** removidos o overline e o `McSectionHeader("Corridas")` duplicados; a lista começa direto no mês.
- **Testes:** `ActivityMonthSectionsTest` (agrupamento, fuso, ordem, totais e anos), `ActivityFormattersTest` (mês, linha compacta e contagem), `ActivitiesScreenTest` (mês recente aberto, expandir/recolher, teto de 10, 200% e imports) e `ActivitiesScreenshotTest` (dark/light/200%).
- **Goldens:** `activities-dark`, `activities-light` e `activities-narrow-200-dark` gerados e revisados; o `-200` substitui o card completo antigo.
- **Gates:** `check` + `spotlessCheck` verdes (2m27s; a primeira passagem teve 2 timeouts já conhecidos, `MetricsImportViewModelTest` e `TodayViewModelPersistTest`, ambos verdes isolados e na repetição) e `verifyRoborazziDebug --tests "*Activities*"` verde.
- **Aparelho (04/12/2026):** validação do usuário 0 concluída; comportamento aprovado no aparelho.
- Nenhum dado real no diff; commit/push desta fatia em 04/12/2026.

### Pendente

- Revisão visual dos três PNGs pelo usuário 0 (a tela real já foi validada no aparelho).

### Próximo

1. Nenhum passo pendente desta fatia; a aba Corridas está validada no aparelho.
2. Seguir para o próximo item do roadmap.

## Sessão 2026-12-03 — P1-20: horário com máscara, retorno ao tutorial e Disponibilidade

**Objetivo:** corrigir três achados do teste de onboarding/tutorial no aparelho e restaurar o backup real depois da validação.

### Concluído

- **Horário habitual:** novo `TimeMask`/`TimeVisualTransformation` (`HHmm` cru, `HH:mm` na tela). Digitar `0400` mostra `04:00`; o formulário continua guardando 4 dígitos e `parseTrainingTime` não mudou. `fromProfile` normaliza o valor salvo para dígitos. Teste de UI cobre a digitação e o valor interno.
- **Retorno ao tutorial:** as ações de check-in, importação e Health Connect não marcam mais a intro como vista nem fecham o tutorial. A intro só fecha em "Ver meu treino", "Pular/Depois" ou back. O overlay aparece apenas na rota Hoje; ao voltar da ação, reaparece no mesmo passo (`step` no `TutorialUiState`). Validado no S24: check-in salvo voltou ao passo 3 com "Feito" e CTA "Importar uma corrida".
- **Disponibilidade:** `SummaryRow` agora reserva o valor com peso, alinhamento à direita e gap de 16 dp; o rótulo não colide mais e o valor quebra alinhado. Goldens `profile-dark/light`, `profile-health-*` e `profile-race-*` regravados após revisão visual; onboarding/tutorial sem drift.
- **Testes:** `TimeMaskTest`, `OnboardingScreenTest` (máscara), `TutorialViewModelTest` (passo), `NavigationTest` (overlay só no Hoje), `OnboardingValidatorTest` ajustado. Gates completos verdes.
- **Aparelho/backup:** APK com as correções instalada por cima do perfil de teste; bugs reproduzidos e corrigidos. No fechamento, o app foi **desinstalado e reinstalado do zero** com a APK final e o backup real foi restaurado novamente via `run-as` (perfil Rafael, 18 corridas, check-ins, planos, histórico do Coach e saúde com 30 dias). Fonte do sistema restaurada para 1.0 e modo noturno `yes`. O backup permanece em `~/meucoach-backups/` para conferência.
- Nenhum dado real no diff.

### Pendente

- Importação via picker/share, negação do Health Connect, virada de dia real, TalkBack (pulado) e export/reset — itens gerais, fora do escopo estrito de boas-vindas.

### Próximo

1. Fechar a P1-20 com a validação relevante concluída.
2. Tratar os itens gerais em uma frente separada quando desejado.

## Sessão 2026-12-03 — P1-20: validação parcial em aparelho (S24 Ultra)

**Objetivo:** validar no aparelho físico o lote BV-08/BV-09/BV-10/BV-11 sem instalação limpa, com dados sintéticos já existentes.

### Validado

- **BV-09:** com `introVersion` 2, a linha "Versão nova do tutorial disponível." apareceu em Perfil → Ajuda. "Rever tutorial" abriu as 3 cenas completas; ao concluir, a versão 3 foi gravada e a linha desapareceu no retorno ao Perfil.
- **BV-11:** a cena 3 exibiu "Comece com um check-in rápido.", metadados "Prontidão/Histórico/Opcional" (ou "Feito/Conectado" quando concluídos) e nenhuma duração fixa.
- **BV-08:** "Abrir guia" abriu os capítulos; "Abrir Hoje" navegou para a tela real; back a partir do Guia voltou ao Perfil preservando o scroll.
- **BV-10:** a dica "Prontidão atualizada" apareceu no Hoje depois de um check-in salvo, com o checklist já concluído (sem o card). "Agora não" removeu a dica e gravou `first-win-checkin=true` sem pendente, preservando `first-import`.
- **BV-02 (replay):** "Rever passos iniciais" não abria o checklist em um perfil antigo sem `checklistStarted`. Bug encontrado no aparelho e corrigido: `reopenChecklist()` agora também marca o checklist como iniciado; o replay 2/2 apareceu e permaneceu visível até "Agora não". Nova APK instalada por cima, preservando os dados.
- Dark/light alternaram corretamente (sistema restaurado para dark). Fonte 200% empilhou os cards do Hoje/Perfil e o Guia sem corte; a barra inferior quebra "Corridas"/"Tendências" em duas linhas no meio da palavra, comportamento já coberto/aceito pelo `BottomBarScreenshotTest`.
- Para testar a BV-10, a preferência `first-win-checkin` foi removida por `run-as` (build debug) e o check-in existente foi re-salvo com os mesmos valores; nenhum dado real entrou no repo.

### Não validado

- Instalação limpa e onboarding com teclado real.
- Import via picker e share; Health Connect autorizar/negar.
- Virada de dia real, TalkBack, export/reset.
- Fontes: escala restaurada para 1.0 e modo noturno para "yes" ao final.

## Sessão 2026-12-03 — P1-20 BV-10: dica de primeiro check-in ligada ao sucesso

**Objetivo:** desacoplar "Prontidão atualizada" do card do checklist e ligá-la ao check-in realmente salvo, persistindo a entrega até a ação ou o dismiss.

### Concluído

- Confirmado que o tutorial já é reativo desde BV-01 (`TutorialViewModel` observa perfil, sinais, semana armazenada, prescrição persistida, provas e `HealthSyncGate`); nenhuma mudança de estado do tutorial nesta fatia.
- `FirstRunTipStore`: `markPending`/`isPending`/`isDue`; a dica só fica devida depois de um sucesso e `markShown` limpa o pendente. Dica já consumida não é rearmada; `reset()` limpa pendente e entregue.
- `CheckInViewModel`: injeta o store e arma `CHECK_IN` somente depois de `repository.save`; formulário incompleto/cancelado não arma. Métricas e dica continuam best effort.
- `FirstRunChecklistViewModel`: removido o estado diário `hasCheckedInToday`/`TimeProvider`; `showCheckInTip` vem de `tips.isDue` e não depende de `shouldShow`, conclusão ou dismiss. `refresh()` relê a dica no resume.
- `TodayScreen`: mostra a dica quando `showCheckInTip`, inclusive com checklist concluído/dispensado. A dica continua inline, única na tela e com dismiss persistido; nenhum modal novo. Strings centralizadas em `strings.xml`.
- **Testes:** `FirstRunTipStoreTest` (pendente/devida, consumo, reset), `CheckInViewModelTest` (salvo arma; incompleto não), `FirstRunChecklistViewModelTest` (dica sobrevive à conclusão do checklist; refresh relê) e `TodayPlanTest` (dica visível sem o card do checklist). `TimeDrivenStateTest` atualizado para a nova dependência.
- **Goldens:** `TodayScreenshotTest` verificado com `--rerun-tasks` sem drift; nenhum PNG regravado.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify`, `:app:assembleDebug` e `verifyRoborazziDebug --tests "*TodayScreenshotTest"` verdes.
- Nenhum dado real no diff; lote pronto para commit/push.

### Pendente

- Validação em aparelho (check-in real, checklist concluído/dispensado, retorno ao Hoje, fonte 200%, TalkBack).
- Validação física do restante da P1-20; implementação de BV-01 a BV-11 concluída.

### Próximo

1. Instalar e validar a jornada completa de primeiro uso no aparelho.
2. Revisar a matriz de goldens e os flows de permissão quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-09: versionamento do tutorial sem bloqueio

**Objetivo:** fazer a versão do tutorial governar apenas uma oferta não bloqueante em Perfil → Ajuda, sem reabrir a tela de primeira execução para quem já concluiu ou pulou.

### Concluído

- `TutorialStore`: `isIntroDone()` continua sendo o único gate bloqueante; `isIntroUpdateAvailable()` só retorna verdadeiro para intro concluída com versão vista anterior à atual. `CURRENT_INTRO_VERSION` subiu para 3 (conteúdo mudou em BV-04 a BV-11); `markIntroDone()`/`markSkipped()` gravam a versão atual e `reset()` volta ao estado inicial.
- Preferências legadas: v1 (chave ausente ou 1) e v2 concluídas continuam vistas, sem overlay; apenas ganham a oferta não bloqueante. Intro não concluída nunca mostra "versão nova".
- Perfil → Ajuda: linha "Versão nova do tutorial disponível." (`profile-tutorial-update`) no card do tutorial quando há versão anterior; "Rever tutorial" continua abrindo as 3 cenas completas. O flag é recarregado no resume (`refreshTutorial()`), então a linha some depois do replay.
- Sem modal, badge bloqueante, nova rota ou mudança de treino/dados. Nenhuma regra esportiva, schema ou dependência alterada.
- **Testes:** `TutorialStoreTest` (v1/v2 legadas, intro não vista, versão atual, reset), `TutorialViewModelTest` (intro antiga continua vista sem gravar a versão atual; replay grava), novo `ProfileViewModelTest` (oferta aparece e some após refresh) e `ProfileScreenTest` (linha + "Rever tutorial" abre o replay completo).
- **Goldens:** `ProfileScreenshotTest` verificado com `--rerun-tasks` sem drift; os goldens padrão usam o estado sem atualização, então nenhum PNG foi regravado.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify`, `:app:assembleDebug` e `verifyRoborazziDebug --tests "*ProfileScreenshotTest"` verdes.
- Nenhum dado real no diff; sem commit/push nesta sessão.

### Pendente

- Validação em aparelho (instalação limpa, replay completo, retorno ao Perfil e fonte 200%).
- BV-10 (dica de primeiro check-in) e o restante da validação física da P1-20.

### Próximo

1. BV-10: ligar "Prontidão atualizada" ao sucesso do check-in e persistir entrega/dismiss independentemente do checklist.
2. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-11: durações e cópias não medidas

**Objetivo:** remover do primeiro uso as estimativas fixas que o app não mede ("30 segundos", "1 min" e "2 min"), sem prometer tempo e sem mudar fluxo, regra ou schema.

### Concluído

- Cena 3 do tutorial: título "Comece com um check-in rápido." e corpo "Ele ajuda a ajustar o treino de hoje. Importar uma corrida e conectar o Health Connect deixam o coach mais preciso." — sem cronômetro e alinhado à copy do check-in da BV-06.
- Metadados das ações deixaram de ser duração: check-in "Prontidão", importar "Histórico" e Health Connect "Opcional"; os estados concluídos ("Feito"/"Conectado") continuam iguais.
- Nenhuma string nova fora de `strings.xml`; nenhum fluxo, regra esportiva, schema ou dependência alterado.
- Copy reconciliada: `COMMUNICATION.md` §6.16 registra o antes/depois e a proibição; `PRODUCT.md` §6.1 deixa explícito que a UI não promete duração; `GLOSSARY.md` não exigiu termo novo (a copy usa "check-in", "prontidão" e "opcional" no registro já adotado) e `ContentVocabularyUiTest` segue verde.
- **Testes:** `TutorialCopyTest` (2 novos) falhou no HEAD antigo (`30 segundos`/`30 s`) e passou depois; `TutorialScreenTest` atualizado no título da cena 3; `TutorialScreenshotTest` sem drift fora da cena 3.
- **Goldens:** `tutorial-3-dark` e `tutorial-3-light` regravados após revisão visual (metadados curtos, sem corte/sobreposição); os outros 8 goldens do tutorial sem drift.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes; `verifyRoborazziDebug --tests "*TutorialScreenshotTest"` verde com `--rerun-tasks` após a regravação.
- Nenhum dado real no diff; sem commit/push nesta sessão.

### Pendente

- Validação em aparelho (instalação limpa, teclado real, fonte 200%, TalkBack, dark/light, replay).
- BV-09 (versionamento do tutorial), BV-10 (dica de primeiro check-in) e o restante da validação física da P1-20.

### Próximo

1. BV-09: separar "já concluiu/pulou" de "versão vista", oferta não bloqueante na Ajuda e preferências legadas.
2. BV-10: ligar a dica "Prontidão atualizada" ao sucesso do check-in, independente do checklist.
3. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-08: Guia do MeuCoach na Ajuda

**Objetivo:** oferecer um guia opcional, curto e rolável em Perfil → Ajuda, com capítulos sobre as áreas reais e links para elas — sem nova aba, sem tocar em treino/dados e sem depender da IA.

### Concluído

- `ProfileScreen`: novo card "Guia do MeuCoach" na Ajuda, com "Abrir guia" (`profile-show-guide`); "Rever tutorial" e "Rever passos iniciais" continuam no mesmo agrupamento.
- Nova rota `profile/guide` (`GuideScreen`/`GuideContent`): 8 capítulos curtos — Como o Coach decide (com "Abrir Hoje" e "Abrir Coach"), Corridas, Saúde, Calibração, Tendências, Provas e lembretes, Dados e privacidade e Story e Arte. Cada capítulo tem um link para a tela real; Calibração abre a calibração, Dados abre o gerenciamento e Provas volta ao Perfil. Nenhuma ação altera treino, perfil ou dados.
- Copy alinhada ao guia §6: semana como intenção × decisão do dia; IA opcional que não escolhe carga/ritmo/sessão; Health Connect lê sono/FC/HRV/SpO₂ e não importa corridas nesta versão; calibração opcional com esforço percebido como fallback; Story/Arte visual e sem mudar treino; exportação não é restauração. 31 strings centralizadas em `strings.xml`, sem "pace"/"motor"/"MVP".
- **Testes:** `GuideScreenTest` (capítulos + 9 links + back + 200%), `GuideScreenshotTest` (2 goldens novos) e `ProfileScreenTest` (entrada "Abrir guia"); o teste de lembretes passou a rolar até a copy, porque o novo card empurrou o bloco para baixo.
- **Goldens:** `guide-dark` e `guide-light` revisados visualmente (dark/light, sem corte/sobreposição); `profile-*` e `onboarding-*` sem drift.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes; `verifyRoborazziDebug` focado em onboarding + guide verde com `--rerun-tasks`.
- Nenhum dado real no diff.

### Pendente

- Validação em aparelho (navegação do guia, TalkBack, fonte 200%, dark/light).
- BV-09–BV-11 (P2) e o restante da validação física.

### Próximo

1. Fechar P1-20 com a validação em aparelho.
2. Fatiar BV-09/BV-10/BV-11 (P2) conforme prioridade.

## Sessão 2026-12-03 — P1-20 BV-05: promessa antes do formulário e campos claros

**Objetivo:** explicar o valor e o que é opcional antes de pedir nome e nascimento, sem criar um novo carrossel, mudar validação/modelo ou tornar o nascimento opcional.

### Concluído

- No passo 1 de um perfil novo, um bloco `IntroPromise` (card `INSET`, `onboarding-promise`) aparece antes do cabeçalho: "Seu treino, com um porquê.", o resumo de que a semana usa a rotina e o treino do dia usa o que for registrado, "Você pode começar sem relógio, Health Connect ou IA." e "Nome e nascimento são obrigatórios; o resto é opcional." O bloco não aparece em "EDITAR PERFIL".
- Rótulos explícitos: "Seu nome (obrigatório)", "Data de nascimento (obrigatório)", "Sexo (opcional)", "Altura (opcional)" e "Peso (opcional)"; foto já era rotulada como opcional. A descrição do passo mantém "Esses dados ficam no seu aparelho…" (BV-03).
- 9 strings novas centralizadas em `strings.xml`; nenhuma regra esportiva, validação, schema ou dependência alterada. Nascimento segue obrigatório (decisão de modelo fora desta fatia, sem data fictícia).
- **Testes:** 4 novos/ajustados em `OnboardingScreenTest` — promessa e "começar sem…", rótulos obrigatório/opcional, ausência do bloco ao editar e rolagem até os campos; `PrivacyPromiseTest` passou a rolar até a linha de privacidade. `OnboardingValidatorTest`/`ViewModelTest` intactos.
- **Goldens:** `onboarding-dark` e `onboarding-light` regravados após revisão visual (bloco e rótulos novos, sem corte/sobreposição no topo; formulário segue rolável). `onboarding-goal-dark` e `onboarding-routine-dark` sem drift.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes; `verifyRoborazziDebug --tests "*OnboardingScreenshotTest"` verde com `--rerun-tasks`.
- Nenhum dado real no diff.

### Pendente

- Validação em aparelho (instalação limpa, teclado real, fonte 200%, TalkBack).
- BV-08 (Guia do MeuCoach na Ajuda), BV-09–BV-11 (P2) e o restante da validação física.

### Próximo

1. Seguir para BV-08 em fatia separada.
2. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-06: abertura do Coach sobre o check-in

**Objetivo:** a abertura não afirma mais que o check-in "libera o treino"; explica o ajuste e a possibilidade de o treino forte ficar mais leve, sem transformar o check-in em condição absoluta para correr.

### Concluído

- `CoachOpeningLabels.opening()`: a frase sem check-in virou "Falta seu check-in de hoje. Ele ajuda a ajustar o treino; sem ele, o treino forte pode ficar mais leve." (118 caracteres com "Bom dia, Rafael."), alinhada a `R-READY-06`/`SPORTS_SCIENCE.md` §7.3 e à copy proposta no guia §8.
- Removida a promessa de que o check-in "libera o treino"; o texto não bloqueia corrida fácil nem diz que a decisão inteira depende dele.
- **Testes:** `CoachOpeningLabelsTest` cobre "ajustar o treino", "treino forte pode ficar mais leve", ausência de "libera o treino" e de título de sessão; `CoachScreenTest` e `CoachNextLabelsTest` seguem verdes sem alteração.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes. `:app:verifyRoborazziDebug` mantém apenas os 4 flakes narrow-200 já conhecidos, todos verdes isolados; nenhum golden foi tocado.
- Nenhum dado real no diff.

### Pendente

- Validação em aparelho.
- BV-05 (formulário antes da promessa), BV-08 (Guia do MeuCoach na Ajuda), BV-09–BV-11 (P2).

### Próximo

1. Commit/push do lote BV-06 (feito nesta continuação).
2. Seguir para BV-05 ou BV-08 em fatia separada.
3. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-02 (fatia 2) / BV-07: primeira ação só no sucesso real

**Objetivo:** `firstActionAt`/`firstActionType` passam a registrar o primeiro marco concluído de verdade — check-in salvo, corrida importada ou Health Connect autorizado — cobrindo tutorial, checklist e entradas normais, sem analytics/remoto.

### Concluído

- `TutorialScreen`/`TutorialViewModel`: removida a gravação no clique dos três CTAs; tocar, abrir seletor/tela ou cancelar não conta mais.
- `CheckInViewModel.save()`: grava `CHECK_IN` somente depois de `repository.save(...)`; formulário incompleto (no-op) não grava. Cobre tutorial, checklist, Hoje e qualquer outra entrada que use a tela de check-in.
- `StagedImportProcessor`: grava `IMPORT` apenas em `ImportResult.Imported`; duplicata, falha e `Skipped` não contam. Picker e share intent passam pelo mesmo processor, então os dois caminhos estão cobertos.
- `HealthConnectViewModel`: grava `HEALTH` na transição real de "não autorizado" para "autorizado completo" durante um `refresh()` (resultado do diálogo ou resume); abrir a tela com permissões já completas e autorização parcial não contam.
- `FirstRunMetricsStore`: mantido idempotente (primeira ação nunca é sobrescrita), exportado em `firstRun` e limpo pelo reset existente; nenhuma chamada de rede.
- Correção exposta pelo gate completo: o replay "Rever passos iniciais" de um checklist 2/2 era concluído de novo na hora e não aparecia. `TutorialStore` ganhou a flag explícita `checklistReopened` (limpa ao concluir/dispensar), e o ViewModel só suprime a conclusão automática quando o replay já começa completo; replay com marco pendente ainda conclui no novo sucesso. O teste antigo passava isolado por ver a emissão intermediária antes da auto-conclusão.
- **Testes:** `FirstRunMetricsStoreTest` (timestamp além do tipo), `CheckInViewModelTest` (salvo grava; incompleto não; 9/9), `StagedImportProcessorTest` (importado grava; falha e duplicata não; 6/6), `HealthConnectViewModelTest` (completo grava; abrir já autorizado e permissão parcial não; 9/9), `TimeDrivenStateTest` atualizado para a nova dependência, `TutorialStoreTest` (flag de replay; 9/9) e `FirstRunChecklistViewModelTest` (replay estável + marco pendente; 10/10).
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes. `:app:verifyRoborazziDebug` falhou apenas nos 4 flakes narrow-200 já conhecidos (`TodayLoadChartScreenshotTest` dark/light e `TodayLoadScreenshotTest` dark/light), todos verdes isolados; nenhum golden foi tocado ou regravado.
- Nenhum dado real no diff; sem commit/push nesta sessão.

### Pendente

- Validação em aparelho: instalação limpa, check-in real, import via picker/share, autorizar/negar Health Connect, replay e virada de dia.
- Demais fatias do guia: BV-05 (formulário antes da promessa), BV-06 (copy do check-in no Coach) e BV-08 (Guia do MeuCoach na Ajuda).

### Próximo

1. Commit/push do lote BV-02 fatias 1–2 / BV-07, quando solicitado.
2. Seguir para BV-05, BV-06 ou BV-08 em fatia separada.
3. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-02 (fatia 1): checklist como ativação única estável

**Objetivo:** o checklist deixa de ressuscitar à meia-noite e de exigir Health Connect; só existe para perfil recém-criado. Métricas de sucesso real (BV-07) ficam para a próxima fatia.

### Concluído

- `TutorialStore`: `startChecklist`/`isChecklistStarted`, `markChecklistCompleted`/`isChecklistCompleted`, `reopenChecklist` (dispensa de 7 dias inalterada; tudo sob o mesmo `reset()`).
- `OnboardingViewModel.save()`: perfil novo (`existingProfile == null`) semeia; edição nunca.
- `FirstRunChecklistViewModel`: `shouldShow = started && !completed && !dismissed`; marcos fixos (check-in alguma vez via `observeAll` + atividade) com `total = 2`; HC informa sem bloquear; `refresh()` relê flags no resume (pós-replay); `hasCheckedInToday` vivo só para a dica (ajuste no `TodayScreen`).
- Card: "X de 2", barra de 2, linha "Fazer check-in" (marco), linha Saúde com selo "Opcional" (`checklist_health_optional`).
- Replay: `ProfileViewModel.reopenChecklist()` + "Rever passos iniciais" (`profile-show-checklist`) na Ajuda → aba Hoje.
- Resíduo BV-03: "Nada sai deste aparelho sem você." → "…sem uma ação sua." no card de dados.
- **Testes:** store (start/completion/reopen), seed fresh/edit, VM (gating, check-in de ontem conta sem ser hoje, HC não bloqueia, dismiss/reopen/completion estáveis em nova instância, `refresh` pós-reopen), card ("1 de 2", "Opcional", oculta sem seed/completo), replay, `TodayPlanTest`/`TodayScreenshotTest` semeados. Goldens `today-checklist-dark` e `profile-health-dark/light` regravados após revisão visual.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify`, `:app:assembleDebug` e goldens do lote verdes.
- Nenhum dado real no diff; sem commit/push ainda nesta sessão.

### Pendente (fatia 2)

- BV-07: `firstActionAt`/`firstActionType` no sucesso real (check-in salvo, corrida importada, HC autorizado), cobrindo tutorial/checklist/entradas normais; cancelamento/erro não conta.
- Validação em aparelho (instalação limpa, virada de dia, negar HC, replay).

### Próximo

1. Commit/push do lote BV-02 fatia 1, ou emendar a fatia 2 (métricas de sucesso).
2. Validação em aparelho quando o usuário liberar.

## Sessão 2026-12-03 — P1-20 BV-04: estados honestos da cena 1 com próxima ação

**Objetivo:** a cena "Sua semana está pronta." não afirma mais semana pronta em loading/erro/vazio/prova; o vazio oferece "Escolher dias" com navegação direta. Sem checklist, guia ou redesign.

### Concluído

- Título/corpo da cena 1 por estado real: montando (sem claim de pronto), erro (reusa título/corpo do erro), vazio (guia §8 + CTA), prova ("Hoje é dia de prova." + decisão do dia), pronto (inalterado).
- CTA "Escolher dias" no visual vazio (`tutorial-open-profile`, `McSecondaryButton` 56 dp) → novo `onOpenProfile` (marca visto + dispensa + navega ao Perfil; no replay via Perfil, volta à origem). Fiação nos dois pontos do `MainContent`.
- `TutorialUiState.isCompetitionDay` (VM: evento hoje + semana armazenada); 7 strings novas centralizadas em `strings.xml`.
- **Testes:** 2 existentes ajustados sem afrouxar (loading/erro agora afirmam título + fallback, `assertCountEquals(2)`), 2 novos (vazio com CTA; prova sem "semana pronta" e sem "PRÓXIMO TREINO"); VM com flag de prova; 4 goldens novos (`tutorial-empty/race-dark/light`) após revisão visual (só o conteúdo honesto, sem corte/sobreposição). Ready não derivou.
- **Gates:** tutorial/today/firstrun/content verdes; `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify`, `:app:assembleDebug` e `verifyRoborazzi --tests "*Tutorial*"` verdes.
- Nenhum dado real no diff; sem commit/push ainda nesta sessão.

### Próximo

1. Commit/push do lote BV-04, ou seguir para BV-02 (checklist).
2. Validação em aparelho quando o usuário liberar (instalação limpa + replay).

## Sessão 2026-12-03 — P1-20 BV-03: promessa de privacidade honesta sobre a IA opcional

**Objetivo:** fechar o outro P0 do guia — nenhuma superfície promete mais que "nada sai do aparelho", sem mexer em consentimento, payload, checklist ou redesign.

### Concluído

- Copy corrigida em 3 pontos, no vocabulário do `CoachHowItWorksSheet`/consentimento v3 e sem prometer anonimização, retenção ou região:
  - `tutorial_scene_1_trust` → "O plano é calculado no aparelho. A IA do Coach é opcional e recebe só pergunta e resumo, sem nome nem mapa."
  - Onboarding passo 0 → "Esses dados ficam no seu aparelho e ajustam seu treino." (nome/nascimento nunca entram no payload — verificado em `CoachFreeAnswerPrompt`: só intent/slots, pergunta sanitizada, `engineContext` e ≤4 `recentTurns`, sem nome, GPS ou timestamps).
  - Profile vazio → "…Os dados do perfil ficam no aparelho."
- **Testes (`PrivacyPromiseTest`, 4/4):** sweep de `strings.xml` (ausência de "Nada é enviado"/"Nada sai do aparelho" + presença do escopo honesto) + render dos 3 conteúdos. Detalhe: o trust vive em `LazyColumn` e só compõe após scroll — o teste rola até o texto (padrão do `OnboardingScreenTest`).
- **Goldens:** `tutorial-dark/light` e `onboarding-dark/light` regravados após revisão visual dos diffs (só a copy nova, sem corte/sobreposição); `verifyRoborazzi` do lote verde.
- **Gates:** `check`, `spotlessCheck`, `:app:detekt`, `:app:koverVerify` e `:app:assembleDebug` verdes.
- Fora da fatia (declarado como próximo): link "Como usamos seus dados", guia progressivo e revisão de `COMMUNICATION.md`/`GLOSSARY.md`.
- Nenhum dado real no diff; sem commit/push ainda nesta sessão (aguardando pedido).

### Próximo

1. Commit/push do lote BV-01 + BV-03, ou seguir para BV-02 (checklist) / BV-04 (estados vazios com CTA).

## Sessão 2026-12-03 — P1-20 BV-01: tutorial consome a decisão do Hoje, sem gerar nem persistir

**Objetivo:** primeira fatia do guia — eliminar a segunda autoridade de plano/prescrição do tutorial (BV-01). Sem checklist, redesign ou consentimento.

### Concluído

- `TutorialViewModel` reescrito como somente leitura e reativo: combina perfil + `TrainingSignalSource.observeSignals()` + `observeWeek` (armazenada) + `observeLatest` da prescrição + `observeAll` de provas + `HealthSyncGate`; resolve com `TodayDecisionResolver` puro e passa `decision` + `prescription` ao `todayState()`, o mesmo que o Hoje persiste. Removidos `WeeklyPlanGenerator.generate()` e `saveWeek()` do tutorial; nenhuma gravação de plano, prescrição, sessão ou perfil a partir do tutorial.
- Comportamento honesto: gate aberto (`Idle`/`Syncing`) + nada armazenado → `isLoading`; gate assentado + sem semana → vazio honesto (prontidão vem dos sinais, nenhuma sessão inventada); semana sem decisão ainda → `isLoading` com a semana visível; `Competition` → semana visível sem prévia de treino (`workoutPreview` nulo).
- Sem injetar ViewModel em outro (só repositórios, `TrainingSignalSource` e `HealthSyncCoordinator` via Hilt), sem duplicar o gerador, sem mudar regra esportiva, schema ou dependência. `@Suppress("LongParameterList")` segue o precedente de `ProfileViewModel`/`ActivityDetailViewModel`. O `combine` de 6 fluxos não resolveu o overload neste setup; aninhado em `combine` de 5 + `.combine(gate)`, mesmo padrão do `TodayViewModel`. Nenhum arquivo de produção do Hoje foi alterado.
- **Testes (`TutorialViewModelTest`, 8/8):** reescrito o que assumia escrita; novos — não gera nem persiste semana; mostra a semana armazenada e a prescrição persistida (mesmos títulos, sem segunda semana); dia de prova sem prévia de treino; gate aberto + nada armazenado segue em `isLoading`. `TutorialScreenTest`/`Screenshot`/`Store`/`SystemBack` intactos (a UI não mudou).
- **Gates:** `:app:testDebugUnitTest` (tutorial + today + firstrun) verde, incluindo passagem completa com `--rerun-tasks` sem falhas; `check` verde; `spotlessCheck` verde; `:app:detekt` verde; `:app:koverVerify` + `:app:assembleDebug` verdes; `verifyRoborazziDebug --tests "*Tutorial*"` verde.
- **Ressalvas honestas:** um `check` intermediário falhou sem log aproveitável e não reproduziu (verde antes e depois, incluindo a passagem completa com `--rerun-tasks`); o `verifyRoborazziDebug` completo esbarra em 3 flakes preexistentes e alheios à fatia (`TodayLoadChartScreenshotTest`/`TodayLoadScreenshotTest` narrow-200 e `TodayViewModelPersistTest` — "upgrades a stale stored week"), todos verdes isolados, mesmo padrão das sessões anteriores. Nenhum dado real no diff; sem commit (a pedido).

### Pendente

- BV-02/BV-03 e seguintes do guia (checklist, privacidade/consentimento, estados vazios com CTA, guia progressivo), em fatias.
- Validação em aparelho (instalação limpa, negar/aceitar Health Connect, replay do tutorial) — não feita.
- Atualizar o `Estado` do `GUIA_IMPLEMENTACAO_BOAS_VINDAS.md` (ainda diz "não iniciada").

### Próximo

1. `./install.sh` e validar a fatia BV-01 no aparelho.
2. Fatiar BV-02 (checklist) ou BV-03 (privacidade), conforme o usuário priorizar.

## Sessão 2026-12-03 — Auditoria de Boas-vindas e primeiro uso

**Objetivo:** inspecionar a experiência atual de primeira abertura após as evoluções
do app e preparar um guia preciso para implementação futura.

### Concluído (docs-only)

- Mapeado o caminho real: gate de perfil → formulário de 3 passos → tutorial de
  3 cenas → Hoje/checklist → dicas contextuais; também Coach, Saúde, Ajuda e
  permissões relacionadas.
- Criado `docs/GUIA_IMPLEMENTACAO_BOAS_VINDAS.md` com inventário de código/testes,
  achados priorizados, experiência-alvo, copy orientadora, fases técnicas, testes
  de regressão, matriz das funcionalidades pós-tutorial original e Definition of
  Done.
- Registrados como riscos/ajustes prioritários: tutorial gera/persiste plano fora
  da autoridade do Hoje; checklist pode reaparecer com a virada do dia e trata
  Health Connect como condição para 3/3; texto de privacidade não contempla IA
  opcional; primeira ação mede toque no CTA em vez de conclusão.
- Marcado `docs/archive/TUTORIAL_V2.md` como histórico e ligado ao guia vigente.
- Roadmap recebeu P1-20 em estado “auditoria/documentação concluídas; implementação
  pendente”; README ganhou link para o guia.
- Working tree estava limpo antes da documentação. Nenhum código, dado de saúde,
  plano, regra ou teste foi alterado nesta sessão.

### Pendente

- Implementação começa por BV-01–BV-03 do guia, em fatias independentes e com
  testes de regressão. Nenhuma validação física foi feita nesta sessão.

### Próximo

1. Confirmar/priorizar a sequência P1-20 com o usuário.
2. Corrigir a fonte de verdade do tutorial antes de polimento visual.

## Sessão 2026-12-02 — Merge: mover tudo + header que colapsa + foto viva 2c

**Objetivo:** juntar numa árvore só o preview animado da foto viva (outro agente, commit
4ce3bbc) com o pill "Tudo" e o cabeçalho que colapsa (worktree isolada), deixando tudo
pronto para instalar e validar no aparelho de uma vez.

**Concluído (não instalado — usuário instala):**
- Merge via patch 3-way da worktree sobre o `dev` (4ce3bbc): aplicou limpo nos 8 arquivos
  (regiões diferentes — FilmPreview × ArtPositionCard/chrome), sem commit, sem conflito.
- Feature 1 — pill **"Tudo"** (`art-block-all`) em "Posição dos blocos": flag de UI
  `artMoveAllBlocks` (domínio `ArtBlock` intacto); com "Tudo" ativo as setas movem os 5
  blocos juntos em passos de 2%, cada um com seu clamp; subtítulo + TalkBack atualizados.
- Feature 2 — **chrome colapsa ao rolar** (`chromeVisible`, antes só o segmento): título +
  fechar + segmento saem juntos nas duas abas ao rolar pra cima, preview fixo fica com a
  tela cheia; voltar ao topo restaura. Dismiss continua por drag/scrim/back do sheet.
- Detalhe do merge: `Spacer(96.dp)` no fim do scroll da arte (sem ele o snackbar cobre o
  retry quando o chrome colapsa) + 2 retries de teste migrados para ação semântica.
- **Testes:** VM (select-all/single, move 1 × move 5) + UI (pill, desseleção, nudge tudo,
  header some/volta nas duas abas) verdes; `:app:testDebugUnitTest` (suites das telas) +
  `assembleDebug` + `spotlessCheck` + `:app:detekt` verdes.
- **Goldens:** 9 `*story-studio*`/`art-studio-*` regravados (pill Tudo + subtítulo + 1º frame
  com header em animação) e `verifyRoborazziDebug` verde; inclui o novo
  `art-studio-tab-photo-film-dark` do 2c. Revisão visual dos PNGs pendente do usuário 0.

**Pendente:**
- Usuário 0 revisar os 9 PNGs regravados + validar no aparelho: pill Tudo (mover os 5),
  header que some/volta (Vídeo e Arte, 200%, TalkBack), preview da foto viva (play/scrub),
  gerar foto viva + regressão do vídeo com mapa.
- `resetArtRecipe()` não zera `artMoveAllBlocks` — alinhar se o esperado for reset total.

**Próximo:**
1. `./install.sh` e validar o lote no aparelho.
2. Commit/push só com pedido explícito.

## Sessão 2026-12-02 — Foto viva 2c: preview animado no Studio

**Objetivo:** ver a animação antes de gerar — play/pause + scrub + tempo no card da foto viva.

**Concluído (não instalado — usuário instala):**
- `FilmPreview` no card: preview 9:16 do frame real (`PhotoStoryFrameRenderer` a 540×960, foto via `onLoadPhoto`, pin com avatar), play/pause 48 dp, Slider com tempo `mm:ss/total`, `contentDescription` com KM + tempo para TalkBack, reset ao trocar receita/foto/plano.
- **Testes:** 3 novos (frame pronto + tempo inicial, play/pausa com avanço via relógio de teste, scrub via `SetProgress` absoluto). Aprendizados: `SetProgress` usa valor absoluto na faixa (não fração); `mainClock.advanceTimeBy` em vez de `waitUntil` para loops com delay; `assertExists` (não `assertIsDisplayed`) para imagem do preview.
- Golden novo `art-studio-tab-photo-film-dark.png` revisado (preview t=0 + HUD + controles).
- **Gates:** `:app:testDebugUnitTest` (story + detail), `:core:domain:test`, `verifyRoborazziDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:app:assembleDebug`, `:app:detekt` verdes.

**Pendente:**
- Validação no aparelho: preview (play/scrub/tempo) + gerar a foto viva + regressão do vídeo com mapa.
- Commit/push só com pedido explícito.

**Próximo:**
1. Instalar e validar 2c no aparelho.
2. Commit/push só com pedido explícito.

## Sessão 2026-12-02 — Foto viva 2b: export MP4 + fiação no Studio

**Objetivo:** exportar a foto viva (foto + rota animada + HUD + pin) como MP4 9:16 pelo mesmo loop MediaCodec do story com mapa, sem Worker (foreground, offline, sem tiles) e com CTA no Studio.

**Concluído (não instalado — usuário instala):**
- `StoryMp4Encoder` extraído verbatim do `CanvasStoryVideoExporter` (mesmo codec/YUV/muxer); mapa delega — comportamento idêntico, goldens intactos.
- `PhotoStoryExporter`/`CanvasPhotoStoryExporter` (foreground `Dispatchers.Default`, reuse por chave, stale check, cancel silencioso, capa PNG do frame final, prune `cache/films`, `publishVideo` no `GalleryImagePublisher`); `StoryFileNames.photoFilm/photoFilmCover`.
- VM: `PhotoFilmExportUiState` + `PhotoFilmExportController` e `ArtExportController` extraídos (LargeClass/complexidade de volta ao verde, sem mudar API pública); foto viva: compartilhar/salvar/retry/cancelar/consumir + progresso 1 pp.
- UI: card “Foto viva” na aba Arte (modo foto, `photo-film-*`, progresso/cancel/erro/retry, sem GPS → `photo-film-no-gps`, sem foto → `photo-film-no-photo`), share `video/mp4`.
- **Testes:** 8 VM (share/save/progresso/sem GPS/sem foto/erro+retry/stale/cancel/delete) + 7 UI (share/save/progresso+cancel/erro+retry/done/sem GPS/sem foto). Peguei 1 hang real no caminho (assert de estado transitório com fake sem gate) e corrigi o teste.
- **Gates:** `:app:testDebugUnitTest` (story + detail, 637 testes), `verifyRoborazziDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:app:assembleDebug`, `:app:detekt` verdes.

**Pendente:**
- ~~Validação no aparelho~~ **validado pelo usuário 0 em 02/12: vídeo correto, ~5 s para gerar** (regressão do vídeo preto corrigida via `renderInto` + teste). Falta: gerar um story com mapa (regressão do refactor do encoder).
- Fatia 2c (opcional): preview animado com play/scrub no Studio.
- Commit/push só com pedido explícito.

**Próximo:**
1. Instalar e validar 2b no aparelho (foto viva + regressão do vídeo com mapa).
2. 2c ou commit, conforme o usuário pedir.

## Sessão 2026-12-02 — Foto viva 2a: timeline + frame renderer (sem export ainda)

**Objetivo:** um frame da foto viva = arte estática de hoje + rota se desenhando + pin do avatar + HUD mínimo; frame final = arte + pin (sem card novo, sem HUD).

**Concluído (não instalado — usuário instala):**
- Domínio: `PhotoStoryTimeline` (1 s/km, 5–15 s + hold de 2 s, `progressAt`, `currentKmAt`) + testes.
- App: `PhotoStoryFrameRenderer` (foto 9:16 full-bleed + composição estática via helpers compartilhados + rota parcial FINE/SÓLIDA/etc. + pin + pill `KM k · mm:ss` ancorada ao slot da rota, some no final); pin extraído para `StoryAvatarPin` (vídeo delega, pixels intactos); helpers estáticos extraídos para `StoryArtDraw` (`StoryArtRenderer` só delega — goldens confirmam zero drift).
- **Testes:** `PhotoStoryTimelineTest`, `PhotoStoryFrameRendererTest` (nulo sem foto/sem rota, rota cresce, hold estável, sem avatar, FINE≠SOLID) + 3 goldens novos revisados (`photo-story-mid/final/fine.png`).
- **Gates:** `:core:domain:test`, `:app:testDebugUnitTest` (story + detail), `verifyRoborazziDebug`, `spotlessCheck`, `:core:domain:koverVerify`, `:app:assembleDebug`, `:app:detekt` verdes.
- Calibragem Fino pós-uso-real: voltas em área soldavam numa faixa única — virou hairline de verdade (vídeo 5/2.5, arte 6/3, pôster 5/3); teste trava `line ≤ 3`; golden `photo-story-fine.png` regravado e revisado.

**Pendente:**
- Fatia 2b: export MP4 (reuso do MediaCodec/WorkManager com fundo foto, sem mapa/tiles — offline) + cover.
- Fatia 2c: Studio (foto obrigatória, plano com GPS, formato 9:16, preview com play, extras 0..2 já existentes).
- Commit/push só com pedido explícito.

**Próximo:**
1. Fatia 2b (export) ou validação dos goldens no aparelho.
2. Commit/push só com pedido explícito.

## Sessão 2026-12-02 — Foto viva: traço Fino (Strava) + `elapsedSecAt` no domínio

**Objetivo:** preparar a foto viva (foto + rota animada, HUD só km atual + tempo, frame final = arte estática de hoje + pin do avatar) sem mudar pixels existentes.

**Decisões do usuário 0:** frame final sem card de encerramento novo (só o pin; o resto é a arte como hoje); `FINE` disponível em todos os outputs, não só na foto.

**Concluído (não instalado — usuário instala):**
- `StoryRouteStroke.FINE` (fino contínuo, sem dash/phase); `storyStrokeWidths(stroke, surface)` como única fonte de larguras (existentes intactos: vídeo 19/10/11, arte 30/14, pôster 20/12; fino ~metade com casca mínima); `StoryElapsedCalculator.elapsedSecAt` puro (splits + interpolação, fallback proporcional).
- Fiação: `StoryRoutePainter`/`StoryArtRenderer`/`StoryPosterRenderer` via tabela; labels “Fino” + hint; codecs sem bump (nome + fallback `SOLID`).
- **Testes:** `StoryStrokeWidthsTest` + `StoryElapsedCalculatorTest` novos; distinctness dos 5 estilos nos 3 renderers; round-trip `FINE` nos 2 codecs; `StoryRecipeTest` com 5 estilos. `story-studio-route-strokes-dark.png` regravado (só pill novo, revisado).
- **Gates:** `:core:domain:test` (story), `:app:testDebugUnitTest` (story + activitydetail), `verifyRoborazziDebug` (Art + StoryStudio), `spotlessCheck`, `:core:domain:koverVerify`, `:app:assembleDebug`, `:app:detekt` verdes.
- **Docs:** ADR 0062 com §2.1/§2.4/§2.6/§4 atualizados + §7 (adendo FINE/elapsed).

**Pendente:**
- Fatia 2: HUD mínimo + composição foto viva (fundo foto 9:16 + rota animada + pin) e export em vídeo via WorkManager; Studio (foto obrigatória, picker com Fino, extras 0..2, preview com play).
- Usuário instala e valida o Fino sobre fotos claras vs Sólido.
- Commit/push só com pedido explícito.

**Próximo:**
1. Especificar a composição da foto viva (reuso `StoryFrameRenderer` + `ArtPhotoLoader`, sem mapa/tiles).
2. Commit/push só com pedido explícito.

## Sessão 2026-12-02 — Fix: Studio indisponível em corrida sem GPS (4,10 km)

**Objetivo:** liberar o Story Studio/arte para corridas já cadastradas sem rota GPS.

**Diagnóstico (aparelho do usuário 0):** corrida `01a20fcf` (24/11, 4.100 m, 1.692 s, pace 413 s/km) com `sample_blobs` mask `0b1110001` (offset/speed/FC/cadência, sem lat/lon). `StoryPlanCalculator.calculateWithoutRoute` gera `artPlan` válido, mas `ActivityDetailScreen` só mostrava o `StoryCard` dentro do `if (samples.any lat/lon)`, junto ao mapa — sem GPS, sem card, sem como abrir o Studio.

**Concluído (não instalado — usuário instala):**
- `ActivityDetailScreen`: `ActivityRouteCard` segue route-gated; `StoryCard` aparece com `hasGps || artPlan != null`. Sem GPS vira `“Arte do treino”` + copy da arte + botão `“Arte Studio”` (mesmo `testTag story-studio-open`).
- `StoryStudioSheet`: sem `plan` e com `artPlan`, abre direto na aba `ART` (vídeo segue desabilitado com `“Esta atividade não tem rota GPS...”`).
- **Testes:** `ActivityDetailScreenTest` novo (2): card de arte sem GPS com `artPlan` (título/copy/CTA) e ausência do card sem GPS e sem `artPlan`. `activitydetail.*` + `spotlessCheck` + `assembleDebug` verdes.
- DB do aparelho inspecionado via `run-as` (somente leitura): 15 atividades ativas; 4,10 km confirmada sem coluna GPS.

**Pendente:**
- Usuário instala (`./install.sh` com/sem token) e valida na corrida de 4,10 km: card `“Arte do treino”`, Studio abrindo na arte, Compartilhar/Salvar PNG + ícone `directions_run` na cor do traçado, fundo transparente.
- Se a corrida tiver distância/tempo insuficientes, o card continua oculto (`artPlan == null`) — comportamento esperado.

**Próximo:**
1. Validação no aparelho do fluxo sem GPS.
2. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Arte sem GPS, modelo Empilhado, scrim opcional e Instagram Story

**Objetivo:** atender às referências do Strava em três frentes: arte sem GPS
com ícone de corrida, modelo empilhado compacto com marca móvel e métricas
diretas na foto; por fim, o share como figurinha no Instagram Stories
(ADR 0075/0076).

### Concluído

- **ADR 0075:** plano resumido sem rota (`StoryPlanCalculator.calculateWithoutRoute`),
  `artPlan` separado do plano do vídeo, `ArtTemplate.STACK`, `ArtScrimMode`
  (`ON`/`OFF`), `ArtBlock.BRAND`/`brandOffset` e constantes do modelo;
  vídeo/capa/pôster continuam route-gated.
- **Layout (`ArtLayoutEngine`):** `CENTER`; no `STACK`, coluna compacta de
  distância/ritmo/tempo/extras, rota/ícone logo abaixo (máx. 360) e marca
  imediatamente depois (gaps 6/12/20/20), sem espalhar até a base; a marca
  ficou móvel em todos os modelos, sem remoção; offsets e escala 80–130
  preservados; não sobreposição/clipping cobertos nos 3 formatos e 3 escalas.
- **Renderer (`StoryArtRenderer`):** remove o `null` sem rota e desenha o
  ícone `directions_run` (Material, Apache 2.0) na cor do traçado;
  `ArtTextAlign.CENTER`; scrim só com `ArtScrimMode.ON`.
- **Codec v5:** `scrim` e offset da marca persistidos; v1–v4 migram para os defaults;
  desconhecido cai em `ON` sem apagar o restante.
- **VM/UI:** `StoryStudioUiState.artPlan`; CTAs habilitados sem GPS com
  legenda “Sem rota GPS: a arte usa o ícone de corrida...”; preview e a11y
  descrevem “sem rota” e “métricas sem scrim”; toggle “Com scrim / Sem
  scrim” no modo Foto (só quando há foto); modelos Topo/Centro/Base/Empilhado.
- **Share Instagram (ADR 0076):** `InstagramStoryShare` com
  `com.instagram.share.ADD_TO_STORY`, `interactive_asset_uri`,
  `source_application` via `BuildConfig.INSTAGRAM_APP_ID`, cores `#08090B`,
  FileProvider `cache/art/`; botão só no transparente com App ID + Instagram
  instalado; `ArtShareTarget.INSTAGRAM` no VM, abertura única e fallback no
  chooser. `INSTAGRAM_APP_ID=... ./install.sh` habilita o build.
- **Testes:** domínio do plano resumido/codec/layout/renderer, VM sem GPS e
  alvo Instagram, intent/configuração, UI (Empilhado, scrim, sem GPS,
  descrições e botão IG). Goldens novos: `art-png-4x5-stack`,
  `art-png-1x1-stack`, `art-png-9x16-stack`, `art-png-4x5-no-gps`,
  `art-png-4x5-stack-no-gps`, `art-photo-4x5-stack-noscrim`,
  `art-studio-tab-stack-dark`, `art-studio-tab-photo-scrim-dark`.
- **Gates:** `check`, `spotlessCheck`, `koverVerify` e `assembleDebug`
  verdes; `verifyRoborazziDebug --tests "*Art*" --tests "*StoryStudio*"`
  verde.

### Pendente

- **Aparelho (usuário 0):** esteira/sem GPS no card, `Empilhado` em
  4:5/1:1/9:16 e 80/100/130%, scrim `OFF` em foto clara e dark/light/200%.
- **Instagram:** configurar um Facebook App ID para o botão direto; sem ele
  o botão fica oculto e o chooser genérico continua. Validar o FileProvider
  e o intent no S24; o Robolectric não é gate confiável para o FileProvider.
- **FileProvider:** conferir no aparelho que o PNG em `cache/art/` continua
  vivo no momento do toque e que o Instagram aceita o sticker.

### Próximo

1. Validação no aparelho dos quatro fluxos acima.
2. Se houver App ID, testar “Instagram Story”; senão manter o chooser.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Eval Flash full (30/30 coarse)

**Objetivo:** completar os 27 cenários restantes no aparelho com o usuário 0 e
consolidar Flash vs Pro/thinking para `ASK_COACHING`.

### Concluído (reporte coarse do usuário 0, sem dado real no diff)

- **Lotes:** locais 8/8 (10,11,20,21,22,26,27,29), conceitos 4/4 (18,19,23,28),
  dossiê 6/6 (12,13,14,15,24,25), replan 3/3 (16,17,30), aberturas 6/6 (01–06);
  somados a 07 parcial pré-prompt + 08–09 ok = 30/30 com 07 como único parcial.
- **Arquivo:** `results-flash-baseline.md` com 30 linhas + agregado (97% respondeu,
  100% treinador/recusa/sem-número por reporte; p95 pendente) e decisão Flash
  mantido confirmada pós-redeploy.
- **Efeito:** eval dado como completo em nível coarse; latências finas seguem
  pendentes sem bloquear. Motor decide, IA só reescreve; sem schema/dependência;
  sem nome/GPS; `recentTurns` só do dia.

### Pendente

- Anotar latências finas p95 (se quiser fechar o número). `P1-12` (4 semanas de uso real).
  Full `check`/`koverVerify` no fecho (s Pulado a pedido).

### Próximo

1. `P1-12` em background ou fechar docs finais.
2. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Redeploy + validação no aparelho (usuário 0)

**Objetivo:** marcar como concluídos o redeploy do proxy (prompt apertado) e a
validação no aparelho (turno 1 + chips/sheets), reportados pelo usuário 0.

### Concluído (reportado pelo usuário 0, sem dado real no diff)

- **Redeploy:** proxy no Dokploy com o `SYSTEM_FREE_ANSWER` apertado.
- **Validação:** turno 1 + roteiro Por quê? → Ajustar → Olhar pra trás ok no
  aparelho (dark/light, 200%, TalkBack, sem repetição Hoje/Tendências, por
  reporte do usuário 0; latências p95 detalhadas pendentes de anotação no eval).
- **Efeito:** Fase 3 code dada como validada no aparelho; pendente só o eval
  full (27/30), `P1-12` e o fecho `check`/`koverVerify`.

### Pendente

- Completar 27/30 do eval para confirmar o Flash. `P1-12` (4 semanas de uso real).
  Full `check`/`koverVerify` no fecho.

### Próximo

1. Eval full fatiado (sem pressa) ou fecho `check`/`koverVerify`.
2. `P1-12` em background.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Docs Fase 3 (PRD + ROADMAP)

**Objetivo:** fechar a Fase 3 code nos docs (PRD v0.4 + ROADMAP P1-18) sem mudar
código, schema, payload ou dependência.

### Concluído (commit b31d918 + push)

- **PRD:** `PRD_COACH_CHAT.md` v0.4 (travas sob demanda, chips ≤3 + sheets,
  Flash mantido + prompt turno 1, pendências de aparelho/eval explicitadas).
- **ROADMAP:** P1-18 com status ampliado (Fase 3 code + Flash mantido) e itens
  marcados (travas/chips/sheets + Flash preliminar 3/30); pendente redeploy,
  eval full e validação no aparelho.
- **Gates da fatia:** docs-only; `spotlessCheck` verde (sem código alterado).

### Pendente (atualizado: redeploy + validação concluídos acima)

- Redeploy do proxy no Dokploy (manual) + revalidar turno 1 no aparelho.
- Roteiro no aparelho (usuário 0): Por quê? → Ajustar → Olhar pra trás; dark/light,
  200%, TalkBack, sem repetição Hoje/Tendências. Anotar latências p95.
- Completar 27/30 do eval para confirmar o Flash. `P1-12`. Full `check`/`koverVerify` no fecho.

### Próximo

1. Validar sheets + turno 1 no aparelho com o usuário 0.
2. Partir para P1-12 quando o usuário 0 liberar.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Polish Fase 3 (sheets acessíveis)

**Objetivo:** fechar a Fase 3 code com sheets usáveis por TalkBack em dark/light e
200%: heading, alvo ≥48 dp, sem número do Hoje/Tendências no corpo.

### Concluído (commit f5282f7 + push)

- **Sheets:** `CoachAdjustSheet`/`CoachLookBackSheet` com título `heading()` +
  `coach-adjust-title`/`coach-lookback-title`; `Fechar` com `heightIn(min=48.dp)`
  (opções `McSecondaryButton` já têm 56 dp). Sem mudar fluxo, payload ou schema.
- **Sem repetição:** sheets só têm texto estático + ações; review/progresso seguem
  com números atrás de "Ver números" (cobertos por `CoachScreenTest` existente).
- **Testes:** `CoachChipsSheetsTest` novo (4 testes): 3 opções com click + ≥48 dp e
  callbacks; lookback com 3 opções + fechar ≥48 dp; claro + 200% nos dois sheets.
  `ui.coach.*`, `:core:domain:test`, proxy `test`, `assembleDebug`,
  `spotlessCheck`, `:app:detekt`, `:app:lintDebug` verdes.
- **Docs:** este `PROGRESS` + `TESTING.md`.

### Pendente

- Redeploy do proxy no Dokploy (manual) + revalidar turno 1 no aparelho.
- Roteiro no aparelho (usuário 0): Por quê? → Ajustar → Olhar pra trás; dark/light,
  200%, TalkBack, sem repetição Hoje/Tendências. Anotar latências p95.
- Completar 27/30 do eval para confirmar o Flash. `P1-12`. Full `check`/`koverVerify` no fecho.

### Próximo

1. Validar sheets + turno 1 no aparelho com o usuário 0.
2. Fechar docs/ADR se necessário ou partir para P1-12.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Flash mantido + prompt do turno 1 (fatia 1+2)

**Objetivo:** registrar a decisão do usuário 0 (manter `deepseek-flash`) e apertar
o prompt do `free-answer` para o turno 1 parcial (verboso, sem pergunta final).

### Concluído (commit febbb90 + push)

- **Decisão Flash:** `results-flash-baseline.md` com `[x] Flash mantido` (preliminar,
  3/30: turno 1 parcial por verbosidade/prompt, 2–3 ok; custo é desempate). Full 30
  segue pendente para confirmar, sem bloquear a Fase 3. Sem trocar modelo/thinking.
- **Prompt turno 1:** `SYSTEM_FREE_ANSWER` agora exige motivo em 1 frase + o que
  fazer hoje em 1 frase para "por que...", detalhe do como só se perguntarem
  "como", e fechar sempre com pergunta mesmo com cartão de referência. Sem mudar
  contrato, payload, schema ou dependência.
- **Testes:** `OpenRouterBodyTest` novo (porquê antes do como + fecha com pergunta);
  proxy `test` verde.
- **Gates da fatia:** proxy `test` verde. App inalterado nesta fatia.

### Pendente

- Redeploy do proxy no Dokploy (manual) + revalidar turno 1 no aparelho.
- Roteiro no aparelho: Por quê? → Ajustar → Olhar pra trás; dark/light, 200%,
  TalkBack, sem repetição Hoje/Tendências.
- Completar 27/30 do eval para confirmar o Flash. `P1-12`. Full `check`/`koverVerify` no fecho.

### Próximo

1. Validar turno 1 + chips/sheets no aparelho com o usuário 0.
2. Polish Fase 3 (TalkBack/48dp/dark-light/200% nos sheets) ou fechar docs.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Fase 3 (fatia 2: chips ≤3)

**Objetivo:** feed padrão com no máximo 3 chips (Por quê?/Ajustar/Olhar pra trás);
composer como ação principal; revisão/evolução/histórico e opções de ajuste
atrás de sheets, sem eco-órfão.

### Concluído (commit 6a18f32)

- **Chips:** `CoachQuickReplies` com 3 chips (`coach-quick-explain`="Por quê?",
  `coach-quick-adjust`="Ajustar", `coach-quick-lookback`="Olhar pra trás");
  `lookBackAvailable = review||progress||history`. Sem scroll horizontal longo.
- **Sheets:** `CoachChipsSheets.kt` novo — `CoachAdjustSheet`
  (`coach-adjust-missed/less-time/generic`, eco igual ao chip antigo, nada muda
  sem confirmar) e `CoachLookBackSheet` (`coach-lookback-review/progress/history`;
  review/progress revelam o card inline + bring-into-view, histórico abre o
  sheet existente). Tocar o chip não emite eco; só a escolha interna emite.
- **Testes:** `CoachScreenTest` migrado (review/progress via lookback, adjust via
  sheet, ≤3 chips, sem tags antigas, lookback sem bolha-pergunta + abre os dois
  cards) + `CoachHistoryTest` via lookback. `ui.coach.*`, `:core:domain:test`,
  proxy `test`, `assembleDebug`, `spotlessCheck`, `:app:detekt`, `:app:lintDebug`
  verdes. Sem schema, sem dependência, sem nome/GPS no payload,
  `recentTurns` só do dia. Sem "15 s"/"motor" na UI do Coach.
- **Docs:** este `PROGRESS` + `TESTING.md` (Fase 3 chips).

- **Chips:** `CoachQuickReplies` com 3 chips (`coach-quick-explain`="Por quê?",
  `coach-quick-adjust`="Ajustar", `coach-quick-lookback`="Olhar pra trás");
  `lookBackAvailable = review||progress||history`. Sem scroll horizontal longo.
- **Sheets:** `CoachChipsSheets.kt` novo — `CoachAdjustSheet`
  (`coach-adjust-missed/less-time/generic`, eco igual ao chip antigo, nada muda
  sem confirmar) e `CoachLookBackSheet` (`coach-lookback-review/progress/history`;
  review/progress revelam o card inline + bring-into-view, histórico abre o
  sheet existente). Tocar o chip não emite eco; só a escolha interna emite.
- **Testes:** `CoachScreenTest` migrado (review/progress via lookback, adjust via
  sheet, ≤3 chips, sem tags antigas, lookback sem bolha-pergunta + abre os dois
  cards) + `CoachHistoryTest` via lookback. `ui.coach.*`, `:core:domain:test`,
  proxy `test`, `assembleDebug`, `spotlessCheck`, `:app:detekt`, `:app:lintDebug`
  verdes. Sem schema, sem dependência, sem nome/GPS no payload,
  `recentTurns` só do dia. Sem "15 s"/"motor" na UI do Coach.
- **Docs:** este `PROGRESS` + `TESTING.md` (Fase 3 chips).

### Pendente

- Roteiro no aparelho (usuário 0): Por quê? → Ajustar → Olhar pra trás;
  checar dark/light, 200%, TalkBack, sem repetição Hoje/Tendências.
- Preencher `results-flash-baseline.md` (27/30 restantes) e decidir Flash vs
  Pro/thinking para `ASK_COACHING` (custo é desempate).
- Fase 3 restante: revisão/evolução/histórico sob demanda final (goldens
  dark/light/200%), sem repetição Hoje/Tendências.
- `P1-12` (4 semanas de uso real). Full `check`/`koverVerify` no fecho.

### Próximo

1. Validar chips + sheets no aparelho com o usuário 0.
2. Completar eval Flash ou fatiar revisão/evolução sob demanda final.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Validação Fase 2 + eval Flash + Fase 3 (travas)

**Objetivo:** deixar a Fase 2 validável no aparelho (build c9ca676 já instalado),
scaffoldar o eval de 30 cenários (Flash baseline) e iniciar a Fase 3 com uma
fatia pequena: travas só quando explicam o ajuste do dia.

### Concluído (não commitado — aguardando pedido do usuário 0)

- **Pré-validação:** working tree limpo em c9ca676; APK instalado em
  01/12 15:07 (1 min após o commit) = build Fase 2; proxy `/health` =
  `ok upstreams=deepseek,go,openrouter` (DeepSeek primeiro, com `recentTurns`).
  Sem necessidade de redeploy nem reinstall antes do teste.
- **Eval scaffold:** `fixtures/coach-eval/` com `README.md` (como rodar manual,
  barra §5.3, decisão Flash vs Pro), `scenarios.json` (30 cenários sintéticos,
  sem dado real) e `results-flash-baseline.md` (tabela + agregado). Baseline:
  `deepseek-flash` + thinking off. Run manual pendente com o usuário 0.
- **Fase 3 (fatia 1):** `shouldShowGuards(next, guards)` puro na tela —
  `Ready` não-vazio só aparece com `next Ready` + `motiveLine != null`
  (dia ajustado/bloqueado); semana mantida ou dia desconhecido não ocupa o
  feed. `Loading`/`Error` continuam visíveis (transientes). Testes: guardas
  com dia ajustado (2 atualizados) + dia mantido/sem dia (2 novos).
- **Gates da fatia:** `CoachScreenTest`, `ui.coach.*`, proxy `test`,
  `:core:domain:test`, `assembleDebug`, `spotlessCheck`, `:app:detekt`,
  `:app:lintDebug` verdes. Sem schema, sem dependência, sem nome/GPS no
  payload, `recentTurns` só do dia. Grep confirma sem "15 s"/"motor" na UI.

### Pendente

- Roteiro no aparelho (usuário 0, build atual): "por que hoje é fácil?" →
  "e amanhã?" → "valeu" + reabertura; checar sem "15 s"/"motor", dark/light,
  200%, TalkBack. Anotar latências para o eval.
- Preencher `results-flash-baseline.md` e decidir Flash vs Pro/thinking para
  `ASK_COACHING` (custo é desempate).
- Fase 3 restante: chips ≤3 (Por quê?/Ajustar/Olhar pra trás), revisão/evolução/
  histórico sob demanda, sem repetição Hoje/Tendências + goldens.
- `P1-12` (4 semanas de uso real). Full `check`/`koverVerify` no fecho.

### Próximo

1. Teste dos 3 turnos no aparelho + preencher eval Flash. **(01/12 15:36–15:41,
   com o usuário 0 digitando, eu analisando por screenshot): turno 1 parcial
   (fatos do dossiê ok, ~4 s, mas 4+ bolhas longas, foco no "como" em vez do
   "porquê", sem pergunta final); turno 2 passou (follow-up no contexto, 2
   bolhas curtas, fecha com pergunta); turno 3 passou (ACK local instantâneo).
   Reabertura com kill + relaunch: thread dos 3 turnos intacta. Falta: resto
   dos 30 cenários + decisão Flash vs Pro.**
2. Fatiar chips ≤3.
3. Commit/push só com pedido explícito.

## Sessão 2026-12-01 — Fase 2: conversa do dia + contexto do dia (2a + 2b + parser)

**Objetivo:** thread de hoje persistida e reidratada, histórico por dia, contexto do dia no prompt com consentimento v3 e porteira que não medicaliza "valeu".

### Concluído

- **Thread do dia (2a):** `ChatTurns.todayTurns/groupByDay/recentOfDay` puros (só `YOU`+`ANSWER` do dia, ascendente; dias recentes primeiro); `CoachViewModel.todayTurns` via `combine(consented, observeTurns, today, zoneId)` no fuso do perfil; abertura continua efêmera; `_exchanges` só em voo com `filterPersistedThread` sem duplicar; feed vira cabeçalho + anexo + timeline antes dos cards; "Conversas anteriores" agrupa por dia, exclui hoje, leitura + apagar, sem prometer memória do modelo.
- **Contexto + consentimento v3 (2b):** `CONSENT_VERSION = 3` com copy explícita (pergunta atual + últimas do dia + resumo treino/prontidão; sem nome/mapa); `CoachRecentTurn`/`CoachFreeAnswerPrompt.recentTurns` (máx. 4, só dia, ≤500 chars); `HttpCoachApi` envia `recentTurns`; proxy insere como `user`/`assistant` no DeepSeek/OpenRouter mantendo `{title, body, bullets[]}`; revogar apaga e bloqueia; TTL/export preservados.
- **Parser conversacional:** `SMALL_TALK` (bom dia/oi) e `ACK` (valeu/obrigado/ok) locais sem rede; "não entendi" → clarify; recusa médica só para tema médico/nutrição/plano novo; follow-up curto ("e amanhã?") → `ASK_SESSION` com o dia.
- **Testes:** parser (small talk/ack/clarify/follow-up), `todayTurns`/agrupamento/recent, `recentTurns` no payload (só dia, ≤4), proxy com histórico, VM (thread, reopen, recent, small talk, 3 turnos), tela (timeline, sem duplicata, histórico por dia) e consentimento v2→v3. ADR 0074 criado; `PRD_COACH_CHAT` v0.3, `PRD_IA_COACH` v0.4 e este handoff atualizados.
- **Gates:** `:core:domain:test`, `:core:data` coach, proxy `test`, `:app:testDebugUnitTest` (Coach), `assembleDebug`, `spotlessCheck`, `:app:detekt`, `:app:lintDebug` verdes; `koverVerify`/`check` completos no fecho.

### Pendente

- Reinstalar o APK com `./install.sh` (token) e validar no aparelho o teste dos 3 turnos + reabertura (conversa de hoje intacta, sem "15 s"/"motor", dark/light, 200%, TalkBack).
- Rodar o eval de 30 cenários da Fase 0/2 e decidir Flash vs Pro/thinking para `ASK_COACHING`.
- Fase 3 (hierarquia/chips) e `P1-12` (4 semanas de uso real).

### Próximo

1. Validar a Fase 2 no aparelho com o usuário 0.
2. Eval de qualidade + decisão de modelo.
3. Fase 3 (hierarquia/chips).

## Sessão 2026-12-01 — Fase 0: upstream DeepSeek no proxy

**Objetivo:** colocar o DeepSeek como upstream preferencial do Coach, com política de modelo/thinking por kind, telemetria de tokens/custo e alerta de orçamento, sem mudar o app.

### Concluído

- **Cadeia:** DeepSeek → Go → OpenRouter; cada alvo só entra com chave. `DEEPSEEK_API_KEY` é a chave preferencial; `DEEPSEEK_URL` default `https://api.deepseek.com/chat/completions` e `DEEPSEEK_MODELS` default `deepseek-flash`.
- **Corpo DeepSeek:** OpenAI-compatible com `response_format=json_object` e `thinking` explícito; thinking **desligado** por padrão e `reasoning_effort` quando habilitado. Sem headers de OpenRouter/Go no alvo DeepSeek.
- **Política por kind (`DeepSeekPolicy`):** rotina usa o modelo rotineiro com thinking off; `ASK_COACHING` pode ser promovido por `DEEPSEEK_OPEN_MODEL`/`DEEPSEEK_OPEN_THINKING` sem mudar código. A decisão final é do eval, não do preço.
- **Telemetria:** log de `upstream`, `model`, `status`, `thinking`, latência, `promptTokens`, `completionTokens` e `cacheHitTokens`, sem payload. Custo estimado por chamada e alerta mensal não bloqueante (`COACH_MONTHLY_BUDGET_USD`, default 10).
- **Operação:** `/health` mostra os upstreams configurados; startup loga a cadeia e a política (sem chaves). `docker-compose.yml`/`.env.example` atualizados; ADR 0073 criado.
- **Correção pós-aparelho (12:02):** o primeiro explain no DeepSeek voltou 200 (`877` prompt / `148` completion / `2,4 s`), mas o validador rejeitou com “número fora do contexto: 2” porque a allow-list do explain não cobria números impressos no próprio rationale (“Faltam 2 semanas”, “127 min”, “3/3”). `CoachPromptBuilder.allowedMinutes/Counts/Percents` agora derivam também do rationale; `answerWeek` usa as mesmas listas (fim do mismatch em ASK_WEEK). O fallback da explicação passou a mostrar 2 bolhas + “Ver detalhes” em vez do rationale inteiro.
- **Correção de resposta de sessão (12:22):** “qual a dica para o treino de hoje?” caía em “Quis falar de ritmo e me passei” quando o modelo citava pace. Agora uma resposta de sessão inválida usa a **dica determinística do motor** (`fallbackCopy` + referência), não o fallback genérico; o histórico grava como `ANSWER` com hash de fallback.
- **Testes:** body DeepSeek, thinking, cadeia, política, usage/custo, budget e integração com servidor HTTP falso; regressão de allow-list no `CoachPromptBuilderTest` e de fallback recolhido no `CoachScreenTest`. Suíte do proxy e suíte completa do app verdes.

### Gates

- `./gradlew -p infra/coach-proxy test` verde.
- Após a correção de allow-list/fallback: `:app:testDebugUnitTest --no-parallel`, `:app:assembleDebug`, `:app:lintDebug`, `:app:koverVerify`, `check -x :app:testDebugUnitTest`, `spotlessCheck` e `:app:detekt` verdes.
- Sem chave/payload/dado de saúde em log ou repo.

### Pendente

- Redeploy do proxy no Dokploy com `DEEPSEEK_API_KEY` (a chave já foi cadastrada pelo usuário 0).
- Verificar `/health` (`ok upstreams=deepseek,...`) e o primeiro log `coach upstream=deepseek model=deepseek-flash ... (served)` ao pedir uma explicação no Coach.
- Rodar o eval de 30 cenários da Fase 0; decidir `ASK_COACHING` Flash vs Pro/thinking.
- Validar a abertura v4 no aparelho.

### Próximo

1. Redeploy + smoke test do proxy.
2. Eval de qualidade.
3. Fase 2 (conversa do dia + histórico por dia + consentimento v3).

## Sessão 2026-12-01 — Coach v4: abertura mínima e IA sob demanda

**Objetivo:** tirar a aba Coach do modo relatório: abertura determinística (nome + check-in + plano do dia), IA só sob demanda, sem chamadas automáticas de explain/review e sem repetir Hoje/Tendências no primeiro paint.

### Concluído

- **Abertura determinística (`CoachOpeningLabels`):** saudação com nome (quando o perfil tem), estado do check-in e estado do dia (treino, descanso, prova ou concluído). Nenhuma chamada de IA no primeiro paint. O nome é local e não vai ao proxy.
- **Anexo compacto (`CoachNextCard`/`CoachNextLabels`):** título + duração + motivo (só quando o dia foi ajustado/bloqueado) + um CTA. Prontidão, score, planejado e original ficam no Hoje; o Coach deixa de repetir o card do Hoje.
- **CTA coerente:** check-in só em dia de treino; descanso, prova e dia concluído usam o link de navegação, sem pedir check-in sem motivo.
- **`CoachNarrativeLoader` novo:** explicação e revisão sob demanda, com request/retry separados, fallback determinístico e gravação validada em `chat_turns`. O `CoachViewModel` só delega; a classe deixou de crescer e o detekt voltou a passar.
- **Zero IA automática:** `api.explain` e `api.review` saíram do `init`; explicação só no chip/ação, revisão só ao abrir “Semana passada”. `grant()` não dispara chamada.
- **Feed sem system turns:** as linhas de check-in/treino/importação saíram do primeiro paint; o estado do dia vive na abertura/anexo.
- **Header honesto:** “IA ligada” só quando há consentimento **e** API configurada; caso contrário, “plano no aparelho”. O antigo “tudo certo” saiu.
- **Copy:** “15 s” saiu do Coach, do Hoje e do lembrete; “motor” saiu do sheet “Como funciona” e da referência determinística (“Referência do treino”); convite de IA ficou curto.
- **Testes:** zero chamadas de `explain`/`review` na abertura, estados de abertura (com/sem nome, check-in feito/pendente, treino/descanso/prova/concluído), anexo compacto, ausência de “15 s”/“motor”/“tudo certo” e ausência dos system turns.
- **Docs:** `PRD_COACH_CHAT` v4, `PRD_IA_COACH` v0.3, `ROADMAP`, `TESTING` e este `PROGRESS`.

### Gates

- `:app:testDebugUnitTest` verde com `--no-parallel` (suíte completa; Coach, conteúdo, Hoje e reminders inclusos). O `TodayViewModelPersistTest` (flake conhecido de ordem) e o `ArtStudioContentTest` (timeout uma vez na execução paralela) passaram isolados.
- `:app:assembleDebug`, `:app:lintDebug`, `:app:koverVerify`, `:core:domain:test`, `check -x :app:testDebugUnitTest`, `spotlessCheck`, `:app:detekt` verdes.
- Sem migração, proxy, dependência nova ou dado real no diff.

### Pendente

- Validar no aparelho a abertura e o anexo em dark/light, 200% e TalkBack.
- Fase 0 do plano (DeepSeek + eval), Fase 2 (conversa do dia, histórico por dia, contexto/consentimento v3) e Fase 3 (hierarquia/chips).

### Próximo

1. Validar a v4 no aparelho.
2. Iniciar a Fase 0 do plano `2026-12-01-coach-v2-deepseek.md` (upstream DeepSeek, política de modelo, telemetria e eval de 30 cenários).

---

## Histórico anterior a dezembro/2026

As sessões de 27/10/2026 a 30/11/2026 foram removidas deste arquivo para manter o
diário enxuto; continuam disponíveis no histórico do Git:

```bash
git log -p -- docs/PROGRESS.md
```
