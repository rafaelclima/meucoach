# SPORTS_SCIENCE.md — MeuCoach

**Versão:** 1.63 · **Data:** 29/12/2026 · **Modelo:** `engine 1.0.0` · **Evidências:** `evidence 1.2.1`
> Revisão 1.63 (29/12/2026, emenda ao ADR 0111): execução guiada elegível à nota de aderência (`R-FEEDBACK-02`) — duração líquida cronometrada pelo app (pausas registradas) + RPE obrigatório medem volume/esforço; alvos prescritos não medidos (ex.: FC) seguem aplicando os tetos de honestidade. Evidência manual declarada ("fiz sem registro", minutos declarados + RPE) continua sem nota na v1. Nenhuma persistência nova, `engineVersion` (`workout-feedback-v1`) mantida e confiança inalterada (derivada da comparação).
> Revisão 1.62 (28/12/2026, ADR 0111): **nota de aderência em estrelas derivada em leitura** — `R-FEEDBACK-02` transforma a comparação do dia (`R-FEEDBACK-01`) em 1–5 estrelas de aderência à prescrição (nunca qualidade fisiológica/desempenho), com dimensões renormalizadas sobre o medido, tetos de honestidade e sem nota para treino livre ou evidência manual/guiada; nada é persistido (Room v36) e a nota nunca alimenta carga/plano. Convenção de produto `LIMITED` sobre as tolerâncias herdadas do ADR 0033; nenhum `EV-*` novo.
> Revisão 1.61 (28/12/2026, integração branch `feat/adr-0103-atletas-que-ja-treiam` + `dev`): **seed de volume do histórico importado** (`R-PLAN-17`, ADR 0103), **tetos por sessão escalados pela base demonstrada** (ADR 0103 fatia 3, `weekly-plan-v22`) e **dedup HC×arquivo alargado** (ADR 0105 emenda: km cheio/fragmentos do escritor Zepp) passam a conviver com a distância ausente (ADR 0101), os insights por amostras (ADR 0102) e o RPE/nota somente-leitura (ADR 0107) abaixo; §8.3 registra seed e caps.
> Revisão 1.60 (28/12/2026, ADR 0107/PRD-08): **RPE/nota de corrida importada é registro somente leitura do atleta** — `activities.userRpe` (1–10), `userNote` (≤ 200 chars) e `userFeedbackAt` (schema v36 aditivo, proveniência `USER`) não alteram sRPE/carga/motor: sRPE continua exclusivamente via `session_executions.rpe` (`R-LOAD-01`/`R-LOAD-04`, ADR 0039). A comparação usa fallback de leitura `execution?.rpe ?: activity.userRpe` sem criar carga; a correção `MANUAL → ACTIVITY` preserva o RPE manual. Nenhuma regra fisiológica, equação, evidência ou motor novo; schema apenas o aditivo v36.
> Revisão 1.59 (27/12/2026, ADR 0102/PRD-05): **insights por amostras para corridas sem voltas** — quando as voltas não produzem insight (GPX ou atividade sem ≥2 voltas/divisão honesta), o cálculo determinístico cai para meias por tempo a partir das amostras (`durationSec/2`, intervalo que cruza o meio dividido proporcionalmente), reusando estritamente `R-ACT-01`/`R-ACT-02`, as mesmas evidências (`EV-ABBISS-2008`/`EV-DANIELS-2014`, `EV-FRIEL-2018`), limiares, tons e copy por modalidade. O pace sai só de intervalos com `speedMps > 0` (distância = velocidade × tempo; nunca inventa km nem usa distância da rota) e a FC média é ponderada pelo tempo dos intervalos com FC; cada metade exige cobertura positiva e pelo menos 50% do seu tempo coberto por speed (para pace) e por FC (para drift). Cobertura insuficiente ou ausência de speed → nenhum insight (ausência honesta); sem FC suficiente em uma metade → sem drift. A confiança do pacing derivado de amostras cai para `LOW` por ser fallback sem voltas (drift já é `LOW`; laps válidos mantêm `MEDIUM`). Nenhuma regra fisiológica, equação, evidência ou motor novo.
> Revisão 1.58 (27/12/2026, ADR 0101/DAD-02): **ausência de distância é `null`, nunca zero** — meias de insights com alguma volta sem distância (todas ou lista mista) caem para o eixo de tempo usando todas as voltas e o pace declarado, sem inventar quilômetros; sem pace utilizável não há insight. Volume/recordes/cobertura/longest/calibração e confirmação de distância de treino/prova só usam atividades com `hasDistance=true`; corrida sem distância continua contando como corrida/duração, mas não soma km nem vira recorde de distância/pace. Nenhuma regra fisiológica, equação, evidência ou motor muda.
> Revisão 1.57 (25/12/2026, emenda ao ADR 0098 após revisão): **Comparação de períodos mais honesta** — A é sempre a base mais antiga e B o comparado mais recente; taxas por semana usam a janela observável (a partir da primeira corrida registrada quando ela cai dentro do período) e são suprimidas com menos de 14 dias observáveis em janela parcial/de estreia; com qualquer lado parcial o hero não exibe percentual de total bruto, só o da taxa semanal confiável; distância com cobertura incompleta é rotulada com `n de total` e não gera delta; FC, ritmo e economia só são comparáveis (tabelas **e** pontos dos gráficos) com ≥3 corridas contribuintes em cada lado (`R-ZONE-02`), com os valores mantidos nas tabelas/descrições; médias seguem simples por corrida, sem ponderação por duração, como em Tendências. Sem regra fisiológica nova, motor ou schema.
> Revisão 1.56 (25/12/2026, ADR 0098 implementado): **Comparação de períodos** — tela descritiva em Tendências para comparar dois meses do calendário (A×B): volume, FC média, ritmo e metros por batimento separados por modalidade (`R-MOD-01`), mês em andamento normalizado pelos dias decorridos e deltas neutros só com ≥ 3 corridas comparáveis em cada lado (`R-ZONE-02`). Dado ausente é `null`, nunca zero; sem nota, streak, prescrição, LLM, mudança de motor/schema ou regra fisiológica nova. Registra `R-TRENDS-01` no §14; nada muda em carga, prontidão, plano ou prescrição.
> Revisão 1.55 (23/12/2026, ADR 0097 aceito — docs-only, sem mudança de motor): **Coach Livre** local-first. A conversa local pode tratar de corrida de rua/esteira, treino, pace, provas e correlações, incluindo **educação genérica** sobre força, mobilidade, nutrição/hidratação, dor/lesão e recuperação, sem diagnóstico, tratamento, liberação médica ou prescrição personalizada (séries/kg/dieta/medicamento); dor/sintomas seguem `R-SAFE-01`/`R-START-02`. §1/§8.2/§9.4/§10/§14/§15 registram a fronteira; `R-SAFE-03`/`R-FUEL-01`/`R-FUEL-02` esclarecidas sem `EV-*` novo. O motor determinístico continua sendo a única autoridade de decisão/números de treino; no Coach Livre, números pessoais em conversa só vêm de resultados de ferramentas read-only (com reparo/supressão em divergência) e conhecimento geral/contas são livres. Nenhuma regra fisiológica, motor, schema ou código alterado nesta revisão.
> Revisão 1.54 (22/12/2026, ADR 0095 implementado): evento de prova aceita distância customizada de 1 a 42,2 km (metros exatos em `RaceDistance`), com rótulos numéricos (`21,1 km`, `42,2 km`) no lugar de “meia maratona”/“maratona”. As regras existentes não mudam de valor: passam a ser selecionadas pela classe canônica conservadora por arredondamento para cima (`≤5K` 5K; `>5–10 km` 10K; `>10–21,1 km` meia; `>21,1–42,2 km` maratona) — convenção de produto `LIMITED`, sem evidência nova; metragem exata continua em projeção de meta, previsão VDOT, auto-conclusão 90–110% e rótulos, com Riegel restrito a 5–21,1 km. Room **v33** (`MIGRATION_32_33`) troca `race_events.distance` TEXT por `distanceMeters` REAL com backfill dos quatro nomes legados; export aditivo; schema/migração testados. §8.1/§8.10/§14 registram a convenção; nenhum motor/prescrição/hash muda para as distâncias canônicas.
> Revisão 1.53 (20/12/2026, T-44/ADR 0093 implementado, P1-4): problema recente de corrida relatado entra como **contexto/copy** — campo opcional nullable no perfil (`recentRunningProblem`, schema **v32** aditivo, pergunta tri-estado sem local/data/diagnóstico) lido só pela prescrição diária planejada não-descanso: frase de cautela citando nova **`R-SAFE-04`** (`LIMITED`, nova **`EV-LINDMAN-2025`** só pela direção problema prévio → cautela; o braço de IMC da evidência nunca é usado, ADR 0087/M-11), com menção à caminhada de baixo impacto como opção somente em dia fácil/longo. Nenhum número muda (dose/pace/FC/zonas/qualidade/confiança/hash/fingerprint intactos; `null`/`false` = comportamento atual), sem bump de motor, sem gate e sem valor bruto no Coach. Baixo peso segue **não detectado** por desenho: nenhuma conta de IMC/composição, nenhuma celebração de perda de peso, só a linha estática descritiva no perfil (`R-SAFE-02`/`R-SAFE-03`, §9.4).
> Revisão 1.52 (20/12/2026, T-43/P1-3, ramo genérico da T-41): reforço **somente de copy/medida genérica em `HOT`** — a rationale nomeia, além do ajuste já vigente (`R-PLAN-07`: pace +3% ou RPE +1, FC/RPE como guia, esteira quando há acesso), sombra ou início do dia e beber água (copy educativa estática do ADR 0029, sem números); o briefing "Se estiver difícil" ganha a mesma frase genérica só quando a prescrição persistida carrega calor (`appliedHeat`/`R-PLAN-07`, nunca em descanso) e a caminhada de baixo impacto aceita em dia `HOT` declara "sem pace prescrito". Nenhum número de alvo muda (pace/FC/zonas/distância/duração além do `R-PLAN-07` vigente), sem bump de motor/schema (precedente T-34), sem WBGT/percentual novo e sem nenhum contexto de peso/IMC/BSA em decisão ou copy personalizada por massa (ADR 0087/M-11 reafirmado na T-41); precedência autorreporte > forecast e override de esteira intactos (§8.9/§9.4/§14 `R-PLAN-07`).
> Revisão 1.51 (20/12/2026, T-42/ADR 0092 implementado, P1-2): alternativa opcional de baixo impacto implementada — oferta por dia no Hoje (somente com aceite explícito, recusável sem penalidade, desfazer antes de concluir) para trocar sessão prescrita `EASY`/`LONG` fora do Começo por caminhada em ritmo leve na mesma duração prescrita; prescrição vira `EASY` com bloco único `WALK`, alvos só de esforço (RPE 3 conversável, sem pace/FC/distância nem % de inclinação prescrito), marcador `lowImpact` na estrutura e bump **`daily-prescription-v14`** (hash diário com o sinal; plano semanal e `PlanningFingerprint` intactos); execução registrada com o marcador (schema **v31** aditivo em `session_executions`, legado `false`), minutos fora de `StrongRun`/`strongMinutes` e nomeados separadamente na revisão semanal (`lowImpactMinutes`); nova `R-PLAN-16` (`LIMITED`, `EV-ACSM-2018`/`EV-VANHOOREN-2020` existentes, sem `EV-*`/DOI novo e sem alegação de prevenção). Esteira correndo continua corrida (`R-MOD-01`); bicicleta/água seguem Fase B de modalidade. Sem peso/IMC em nenhuma decisão (ADR 0087/M-11 reafirmado na T-41).
> Revisão 1.50 (20/12/2026, T-41/P1-1, decisão de produto somente docs/ADR): **ADR 0087 mantido sem diferenciação por IMC** — decisão explícita do usuário 0 via ferramenta de decisão. "IMC não é gate" (ADR 0087, M-11) segue vigente e reafirmado (§9.4): nenhum código usará IMC/BSA/peso em dose, roteamento, pace, FC, zonas ou calor; peso/altura seguem apenas descritivos (§4.1), fora de prescrição/calibração. As correções de P0 (dose inicial por experiência/histórico, ponte pós-Começo, dor/tolerância) atacam o risco real sem massa corporal; a evidência é observacional e específica por lesão, sem sustentar gate. Cross-training de baixo impacto e progressão por IMC seguem não implementados/planejados (T-42 baixo impacto opcional e T-43 calor genérico podem seguir sem contexto de massa). Qualquer contexto de massa futuro só com ADR novo/emenda aceita, com limites escritos, `null` ausente sem penalidade, bump avaliado de fingerprint/hash, `LIMITED` só com evidências existentes, testes 60 vs 100 kg e revisão antiestigma/privacidade, em tarefa separada (T-41b, condicional). Sem código, schema (Room v30), motor (`weekly-plan-v20`/`daily-prescription-v13`), teste ou fixture alterado.
> Revisão 1.49 (20/12/2026, T-40/ADR 0091 implementado, P0-3b): `R-START-02` implementada — campos opcionais nullable no check-in diário (`painLevel0to10` 0–10 com `require`, `gaitAltered`, `painWorseNextDay`; `null` = não respondido, nunca 0/`false`), schema **v30** aditivo (`MIGRATION_29_30`, sem backfill nem `fallbackToDestructiveMigration`; cadeia 1→30 e dedicada 29→30 testadas) e export com `null` explícito; avaliador puro `PainTolerance` (`CLEAR`/`REDUCED`/`REST`) ortogonal à prontidão (score/pesos/confiança/goldens intactos; `soreness=5` isolado segue só no Hooper, M-7), lido por `QualityGate` (`PAIN_TOLERANCE` após doença/vermelho), `DailyPrescriptionEngine` (focal ≥3 isolada reduz/rebaixa sem qualidade e sem aumento; passada/piora descansam; `KEEP` honesto no piso; REST planejado fica; sem plano nunca qualidade/longão; Começo reduzido e calor combinado; dia encerrado intocado), `VolumeProgression` (`PAIN_TOLERANCE` após prontidão, só sobre base demonstrada — `NO_HISTORY`/dose inicial/ponte intactos) e `StartToRunCoordinator` (repetir sem graduar, inclusive semana 12; formatura contínua barrada); `CompleteSession` sem enum/campo novo (`REST_PRESCRIBED` fecha o REST); bumps **`daily-prescription-v13`** e **`weekly-plan-v20`** (hash diário com nível + valores nullable; `PlanningFingerprint` `planning-v1` inalterado; canonical do replan com o gatilho recente); catálogo com `R-START-02` e Coach sem valor bruto novo (ADR 0078). Sem diagnóstico, sem tratamento e sem `EV-*` novo (`R-SAFE-01`/§9.2, `EV-SAW-2016`).
> Revisão 1.48 (20/12/2026, T-39/ADR 0091 aceito, P0-3a somente docs): `R-START-02` especificada, ainda não implementada — dor focal opcional no check-in diário (`painLevel0to10`, `gaitAltered`, `painWorseNextDay`, todos nullable; `null` = não respondido, nunca 0/`false`), schema v30 especificado para a T-40; reconciliação M-7: `soreness` 1–5 segue só no Hooper (score intacto) e `soreness=5` isolado não dispara a regra; condutas: focal ≥3/10 isolada reduz/rebaixa sem qualidade e sem aumento, passada alterada ou piora no dia seguinte descansa, combinações pelo nível mais restritivo, Começo repete a semana; sinal ortogonal à prontidão (sem entrar no score), sem diagnóstico e sem `EV-*` novo (`R-SAFE-01`/§9.2, `EV-SAW-2016` existente). Sem código, schema (v29), motor (`weekly-plan-v19`/`daily-prescription-v12`), peso/IMC ou qualquer mudança de comportamento nesta revisão.
> Revisão 1.47 (20/12/2026, T-38/ADR 0090, P0-2 implementado): ponte pós-Começo 25→30→35→40→45 implementada no gerador padrão (`R-PLAN-03 v3`) — derivada deterministicamente de `graduatedOn` persistido no `StartToRunStore` (DataStore, sem schema Room) e do `weekStart`, só para `BEGINNER` recém-formado em `NO_HISTORY` (manual-only ou sem referência forte utilizável), com o alvo da ponte como piso/limite efetivo do longão (exceção escopada ao piso normal 45), disponibilidade como teto rígido, copy honesta quando a agenda limita, teto inicial da T-37 valendo dentro da ponte e retorno ao +10 min/semana normal após a semana 4 (longões da ponte contam como referência planejada); legado `graduated=true` sem data não inventa ponte. `R-PLAN-14` removida do `ExplanationCatalog` ativo enquanto não houver emissor, mantida como Fase B documentada; motor `weekly-plan-v19`. Sem peso/altura/IMC/BSA em nenhuma decisão; schema v29 intacto.
> Revisão 1.46 (20/12/2026, T-37/ADR 0090, P0-1 implementado): dose inicial para `NO_HISTORY` sem peso — tetos `LIMITED` por experiência (110/160/200 min/semana, sempre `min` com a disponibilidade rígida), sem teto de dias, via `fitToVolume` com pisos preservados (longão 45/60, fácil 20, sessão forte 25, acelerações/estrutura fácil protegidas em 25 min) e "semana mínima" declarada acima do teto quando os pisos excederem (BEGINNER 4×60 → 110; 6×60 → 150); nova `R-PLAN-15` (`EV-ACSM-2018`, `EV-INJURY-2015`, `EV-RELPH-2023`), confiança `LOW`; motor `weekly-plan-v18`. Semanas especiais e gates de +6% com histórico intactos; sem schema/migração e sem peso/altura/IMC em nenhuma decisão (ADR 0087/M-11 vigente até T-41).
> Revisão 1.45 (20/12/2026, T-36/ADR 0090): documentação alinhada ao estado atual — §4.1 nota que altura/peso são opcionais/descritivos e não entram na prescrição; §9.4 mantém "IMC não é gate" (ADR 0087/M-11, vigente até T-41) e retira a promessa de cross-training de baixo impacto e progressão conservadora por IMC como regra ativa (não implementadas; planejamento em T-41/T-42); §13/§14 registram `R-START-02` ainda não implementada (T-39/T-40) e `R-PLAN-14` como Fase B sem emissor ativo (removida do catálogo na T-38); a ponte pós-Começo é faseamento deliberado do ADR 0087 (implementação em T-38). Sem mudança de regra ativa, motor (`weekly-plan-v17`), schema ou código.
> Revisão 1.44 (19/12/2026, T-29/F-06): contrato de `stages` do Health Connect 1.1.0 confirmado no AAR local (`SleepSessionRecord.stages` com 8 tipos, incluindo `AWAKE`, `AWAKE_IN_BED` e `OUT_OF_BED`; escrita opcional, estágios dentro de `start..end` e sem sobreposição). A semântica do provedor em uso não é observável no backup (só agregado diário), então o adaptador mantém o intervalo completo `start..end` e não subtrai estágios; a limitação (possível superestimação se houver sessão ampla de tempo na cama) fica documentada em `R-DATA-02`/§9.3/§15, ADR 0049 §13 e `DATA_MODEL` §6, travada por teste de regressão com estágio `AWAKE` fake. Sem mudança de regra, motor, schema ou dados.
> Revisão 1.43 (19/12/2026, T-35/F-11/N-01): perfil em sincronia com dados observados — importação/Health Connect nunca gravam o perfil sozinhos; pico de FC acima da FC máxima do perfil e FC de repouso divergente da média de 7 dias geram oferta com confirmação explícita na tela de perfil (`R-PROFILE-01`); edição manual de LTHR/ritmo divergente da estimativa Tier B pede confirmação e grava `vdotSource = MANUAL` + data, derivando o VDOT do ritmo a 88% quando presente (`R-CAL-05`); `MANUAL` não gera previsão de prova nem libera cold-start. Sem schema, migração ou bump de motores (`weekly-plan-v17`/`daily-prescription-v12`); ADR 0089.
> Revisão 1.42 (19/12/2026, T-34/F-09): copy honesta no piso do fácil — quando prontidão âmbar ou sono curto pedem redução, mas a sessão fácil planejada já está no piso de 20 min, o dia fica `KEEP` com o motivo (prontidão/sono) e a copy nomeia o piso ("já está no piso de 20 min, então a duração não diminui"); nunca persiste `REDUCE` sem redução efetiva. Piso de 20 min, fatores de redução, schema e goldens intactos; sem bump de motor (`daily-prescription-v12`); `R-READY-03`/`R-PRESC-02` esclarecidas no §14.
> Revisão 1.41 (19/12/2026, T-33/F-10): carga/zonas alinhadas ao doc — (1) rTSS sem NGP usa pace médio bruto e o dia fica marcado com confiança média (`DailyLoad.confidence = MEDIUM`, §6.2); NGP fica para feature futura própria; (2) TRIMP `OTHER`/`UNSPECIFIED` mantém o ponto médio neutro `0,75`/`1,80` (média dos coeficientes masculino/feminino, §6.1), declarado convenção de produto sem evidência específica; (3) §5.2 documenta que as pace zones são multiplicadores fixos sobre o pace de limiar (aproximação de Daniels, não inversão exata de `%VO2max`), com teste ligado ao VDOT sintético 30,82 (5K 30:00). Sem mudança de schema, motores, goldens, prontidão, calor ou dados de saúde; `R-ZONE-01 v2` esclarece a aproximação.
> Revisão 1.40 (19/12/2026, T-32/F-10): prontidão alinhada ao §7.1/§7.3 — sono >9 h deixa de cair para 90 e vale 100 como 7–9 h; a curva de RHR `50−10Δ` (clamp 0–100, saturação em +5 bpm) fica explícita no §7.1 e o override de +7 bpm por 2 dias (`R-READY-05`) segue separado; confiança Alta passa a exigir cobertura ≥80% além de 3 entradas objetivas + check-in, com cobertura definida como soma dos pesos presentes. Pesos 35/25/25/15, cortes 70/40, schema e motores inalterados; ADR 0049 §12.
> Revisão 1.39 (19/12/2026, T-31/F-08): catálogo §13 corrigido contra Crossref/PubMed — DOI de Impellizzeri (`10.1007/s40279-020-01378-6`; *Sports Med* 51(3):581–592, 2021 online 2020), Gabbett (`10.1136/bjsports-2015-095788`), Walsh (`10.1136/bjsports-2020-102025`) e ACSM 2007 (`10.1249/mss.0b013e31802ca597`); títulos completos/desenho de Relph (coorte observacional, mantendo 64,5% de desistência e 19% de lesão), Ooms (estudo controlado, não RCT), Bok, Gabbett, Plews, Saw, Watson, Schubert, Injury 2015 e NATA 2017. Metadados offline em `tools/evidence_metadata.json` conferidos por `tools/check_docs.py`, sem rede no CI. Nenhuma regra, motor, schema ou golden muda; `evidence 1.2.1` (mesmos IDs).
> Revisão 1.38 (19/12/2026, T-30/F-07): o ajuste de calor continua em +3% no pace e o alvo de distância (`distanceKm`) passa a ser recalculado a partir do pace já ajustado, com arredondamento de 0,1 km; sem pace (RPE) a distância segue `null`. Nenhum WBGT, percentual novo ou fator por distância; motor `daily-prescription-v12` inalterado.
> Revisão 1.37 (19/12/2026, T-28/F-05): sono ausente hoje = ausente (`null`), sem herdar a noite de ontem — o sono pertence à data de acordar e os pesos renormalizam (§7.1); prontidão e revisão semanal tratam duração fora de 180–840 min como ausente (`R-DATA-02`), nunca `SHORT_SLEEP`; migração v28→v29 limpa o `sleepDurationMin` legado implausível (`NULL`), sem tocar em valores plausíveis nem nas demais métricas. Faixa 180–840, `SleepNightValidator` e motor (`weekly-plan-v17`) inalterados; ADR 0049 §11.
> Revisão 1.36 (19/12/2026, T-27/F-03): calibração Tier B exclui esforços ligados a sessão planejada estruturada (`QUALITY`/`LONG`, `R-CAL-02`): o vínculo `planned_sessions.activityId` (tipo/`qualityKind`) viaja em `CalibrationPerformance`/`CalibrationCandidate`; esforços estruturados ficam fora do candidato sustentado e são contados na tela junto das exclusões por modalidade; sem candidato elegível, Tier B segue sem números. O pré-preenchimento sinaliza candidato ligado a `QUALITY`/`LONG` e mantém a confirmação explícita de TT contínuo; nada grava o perfil sem ação do usuário. Sem filtro por variabilidade de pace, sem mudança de equações, schema, migração ou motor (`weekly-plan-v17`); ADR 0035 §9 emendado.
> Revisão 1.35 (19/12/2026, T-26/F-02, implementação): o gerador e o replanejador aplicam a regra da revisão 1.33/ADR 0088 — semana civil da prova e corte sem `LONG`, micro-dose escolhida na janela preferencial 7–10 (5K/10K) ou 10–14 (meia/maratona) com fallback nomeado em copy, sem ativação nas 48 h finais, véspera só shakeout `EASY` ≤20 min sem estrutura/qualidade (ou descanso sem agenda) e strides do iniciante fora das 48 h finais; motor `weekly-plan-v17`, sem schema/migração.
> Revisão 1.34 (19/12/2026, T-25/F-01): taper sem inversão — quando os pisos por sessão (fácil 20 / qualidade 25 / longão 30) excedem o alvo semanal, o motor descarta dias opcionais de volume (`EASY` sem estrutura e `LONG`; nunca o micro-estímulo, a qualidade estrutural nem a recuperação pós-prova) até caber no alvo ou restar 1 estímulo; a copy “semana mínima” só aparece quando o piso do estímulo obrigatório ainda excede o alvo, nomeando esse piso. Fatores 0,55/0,45 e pisos por sessão intactos; ADR 0066 emendado (§7); motor `weekly-plan-v16`.
> Revisão 1.33 (19/12/2026, T-23/ADR 0088, docs-only): semana da prova com fonte única — sem `LONG` em nenhum dia da semana civil da prova nem dentro do corte (10 dias 5K/10K, 14 dias meia/maratona); 1 micro-dose ≤25 min como última sessão intensa, preferencialmente 7–10 dias (5K/10K) ou 10–14 dias (meia/maratona) antes; ativação 24–48 h proibida; na véspera só shakeout `EASY` de até 20 min, sem estrutura/qualidade (decisão do usuário 0 em 19/12/2026). Código do gerador fica para a T-26; ADR 0030 emendado parcialmente.
> Revisão 1.32 (18/12/2026, T-13): `R-LVL-01` explicita a modalidade nos 3 esforços sustentados — decisão do usuário: **não filtrar** (critério de dose duração+FC, conta igual rua/esteira/`UNKNOWN`, `R-MOD-01`, como o longão real); a restrição `OUTDOOR` permanece só na estimativa de pace/LTHR da calibração (`R-CAL-02`), critério separado da graduação. Sem mudança de comportamento ou motor; teste nomeado por regra em `LevelGraduationEngineTest`.

> Revisão 1.31 (17/12/2026, T-11): §6.2 e §8.9 alinhados ao implementado (inclinação declarada registrada na v28; clima automático P2-07b vigente). Sem mudança de regra ou motor.

> Revisão 1.26 (11/12/2026, ADR 0085 aceito, implementação F1–F4 pendente): §6.2 deixa de prometer inclinação capturada (hoje o código usa pace bruto também na esteira e não registra inclinação — divergência T1 da auditoria de esteira). Decidido: modalidade com proveniência, `R-MOD-01` (dose conta igual, pace não mistura, sem fator de conversão), calibração só outdoor e prova em esteira só com confirmação; catálogo §13/§14 atualizado nas fatias de implementação.

> Revisão 1.27 (11/12/2026, ADR 0085 F4.1 — só catálogo): §13 ganha `EV-JONES-1996`, `EV-MILLER-2019`, `EV-SHAHIDI-2026` e `EV-VANHOOREN-2020`; §14 ganha `R-MOD-01` (`LIMITED`: dose conta igual, pace não mistura, sem fator de conversão) e emendas a `R-CAL-02` (só esforços `OUTDOOR` calibram), `R-RACE-01` (esteira/`UNKNOWN` só com confirmação) e `R-PLAN-08` (um regime por vez). O comportamento entra nas fatias seguintes (F4.2 calibração, F4.4 prova, F4.5 dica por kind), que também alinham a prosa de §4.3/§8.9; nenhum código de domínio muda nesta revisão além das entradas do `ExplanationCatalog`.

> Revisão 1.28 (11/12/2026, ADR 0085 F4.2 implementada): §4.2/§4.3 alinhados a `R-CAL-02` — Tier B e o pré-preenchimento por corrida importada só aceitam esforços com modalidade `OUTDOOR` (esteira e `UNKNOWN` fora do pace de limiar e da LTHR estimada; a tela informa quantos ficaram fora por modalidade). LTHR informada manualmente no perfil permanece. Sem bump de motor: a calibração não tem versão de engine própria.

> Revisão 1.29 (11/12/2026, ADR 0085 F4.5 implementada): §8.9 alinhado a `R-PLAN-08` — a dica de esteira da qualidade usa um regime por vez por `QualityKind` (velocidade de cinto da zona do bloco a 1% declarado, ou RPE 8 com inclinação de 5–10% sem km/h; subidas nomeiam a inclinação; intervalado/fartlek/strides ganham a copy de troca de velocidade; micro-dose de taper sem dica de velocidade). Motor `weekly-plan-v14` (planos v13 são atualizados pela abertura).
> Revisão 1.30 (14/12/2026, ADR 0087 aceito): fase Começo com exceção explícita e escopada ao §3 (só duração easy até 35 min; nunca qualidade/longão/strides), escada de 12 semanas (correndo monotônico, total ≤35, formatura 25 min contínuos), `R-START-01..04`/`R-PLAN-14`, emendas a `R-PER-02`/`R-PLAN-03`/`R-CAL-04`/`R-RACE-05`; evidências `EV-ACSM-2018`, `EV-RELPH-2023`, `EV-OOMS-2013` e `EV-BOK-2022` no §13. Fase A manual, sem `GUIDED`/`runningSec` (Fase B) e sem migração Room; `weekly-plan-v15`. A escada avança só por adesão, nunca por `strongMinutes` ou elapsed importado.

> Revisão 1.2 (15/11/2026, Ciclo 2 fatia 3, ADR 0041 implementado): mesociclo por histórico real — `MesoPhase {BASE, BUILD, PEAK, TAPER, RECOVERY}` + descarga derivada de 3 semanas de carga demonstrada em `recentWeeks` (§8.1/§8.3, `R-PLAN-04 v2` implementado); taper/recuperação prevalecem, semana de prova nunca é descarga, `PEAK` com volume estável. Código em `daily-prescription-v5`/`weekly-plan-v6`; sem migração.
> Revisão 1.3 (15/11/2026, Ciclo 2 fatia 4a, ADR 0042 parcial-domínio): graduação de nível no domínio — `LevelGraduationEngine` puro e determinístico (`R-LVL-01/02` implementados, confiança máxima `MEDIUM`, downgrade nunca automático, golden `G-LVL-01`); card de aceite no app pendente (fatia 4b). Sem migração.
> Revisão 1.4 (16/11/2026, Ciclo 4/S3, ADR 0046 implementado no domínio): load gate v3 — ACWR 1,5 em todos os caminhos, `acwrReliable` com janela completa de 28 dias, pré-história como “sem dado”, `permitsQuality`/`permitsProgression` separados e strain confiável; versões de motor e UI ficam para C4-53/C4-26.
> Revisão 1.5 (16/11/2026, Ciclo 4/S5, ADR 0050 implementado no domínio): volume real — a base é `max(strongMinutes)` das corridas fortes importadas (planejadas ou não), a adesão continua planejada e o mesociclo/graduação usam `strongSessions`/`StrongRun` (longão real 60/90). Golden `G-VOL-02`, reparo `LEGACY` e docs de `R-LVL-03` ficam para C4-40..C4-43.
> Revisão 1.6 (17/11/2026, Ciclo 4/S13, C4-41/C4-42, ADR 0050): golden `G-VOL-02` congela o crédito do treino extra (3×38 concluídas + extra 28 → base real 142, alvo 151, adesão 3/3, copy "treino extra contou"); `LEGACY_UNVERIFIED` sem atividade não entra na base; `R-PLAN-01 v2` e `R-LVL-03` no §14 e §8.12. Resta o review "planejada/mantida/rebaixada" (C4-43).
> Revisão 1.7 (17/11/2026, Ciclo 4/S14, C4-26/C4-27, ADR 0046): golden `G-LOAD-03` congela o cold-start (8 dias de carga objetiva + 13 de pré-história → `acwrReliable=false` mesmo com `acwr=1,6`; qualidade mantida, volume mantido, copy "8 de 28 dias de histórico; ACWR em calibração"); a UI mostra pill/“Aumento” em calibração em vez do número instável (`R-LOAD-03 v3`); renumeração `G-LOAD-02` → `G-LOAD-03` registrada no ADR 0046 e no PRD.
> Revisão 1.8 (17/11/2026, Ciclo 4/S14, C4-32/C4-33, ADR 0049): golden `G-READY-05` congela a matriz do check-in (sem check-in: 76 verde parcial, qualidade bloqueada; 3/3/3/3: 67 âmbar, bloqueada; 4/2/2/2: 76 e 5/1/1/1: 84, verde, qualidade mantida); o "Por quê?" da prontidão cita `R-READY-06` e pede o check-in; renumeração `G-READY-03` → `G-READY-05` registrada no ADR 0049 e no PRD (o `G-READY-03` histórico de doença fica intacto).
> Revisão 1.9 (17/11/2026, Ciclo 4/S14, C4-37, ADR 0049): golden `G-DATA-02` congela o sono plausível (36 min → suspeita/`null`, qualidade mantida; 6 h + cochilo → 360 min válidos; 5h30 → 330 min `SHORT_SLEEP`; fragmentada → maior bloco 240 min `SHORT_SLEEP`); `R-DATA-02` no `SPORTS_SCIENCE` (§9.3/§14); ADR 0049 implementado por completo.
> Revisão 1.10 (17/11/2026, Ciclo 4/S15, C4-57, ADR 0047 §2.8/FR-410): precedência FC×pace explícita (`TargetKind` em `PrescriptionTargets`, `R-ZONE-01 v2` no §14) — fácil/longo liderado por FC/RPE com pace de referência (sem LTHR, RPE 4 + pace de referência), qualidade liderada pelo pace do bloco com FC como guarda-corpo; briefing e briefing sheet com destaque vs referência.
> Revisão 1.11 (17/11/2026, Ciclo 4/S15, C4-58, FR-411): horizonte de 5K em 12 semanas (`macro-plan-v2`) a partir de 9 semanas; entrada tardia mantém a tabela curta; prova distante fica no modo geral com qualidade. O `PEAK` usa o pace da previsão atual (VDOT), nunca a meta; gap explícito, meta >5% mais rápida é ambiciosa e não vira pace; sem previsão recente, RPE 8. Golden `G-PER-06`; `R-PER-01`/`R-PER-04` atualizadas no §14.
> Revisão 1.12 (17/11/2026, Ciclo 4/S16, C4-53, ADR 0048 §2.4): versões de motor `weekly-plan-v7`/`daily-prescription-v6`; nenhuma regra científica mudou. O plano v6 é atualizado pelo `PlanUpgrade` na abertura e a prescrição v5 é superseded por v6; `macro-plan-v2` permanece.
> Revisão 1.13 (25/11/2026, ADR 0065): o alvo objetivo do bloco passa a ser resolvido pelo `QualityKind` — contínuo T/Z3–Z4, intervalado I/Z5 (piso, sem teto), fartlek/subidas/strides RPE 8 e pace de prova pela previsão atual; sem calibração, RPE. O motor deixa de usar T para todo `QUALITY`; `weekly-plan-v8`/`daily-prescription-v7`. O card do plano também passa a mostrar a prescrição ajustada do dia.
> Revisão 1.14 (26/11/2026, Fatia 0, ADRs 0066–0069): decisões científicas registradas **sem código** — taper com baseline na média das 3 semanas pré-taper e fallback nomeado (ADR 0066), longão de iniciante com teto de +10 min/semana sobre o último longão normal real/planejado (ADR 0067), adjacência qualidade×longão estendida à virada de semana como convenção `LIMITED` (ADR 0068) e 1 strides `EASY` ≤25 min no taper do iniciante, sem `QUALITY` (ADR 0069).
> Revisão 1.15 (26/11/2026, Fatia 1, ADR 0066 implementado): o taper usa a média das 3 semanas elegíveis, o fallback nomeado para a maior semana forte recente e nenhum percentual sem histórico; o alvo semanal (`0,55`/`0,45`) é aplicado antes da distribuição e a “semana mínima” é declarada quando os pisos impedem a faixa. `weekly-plan-v9`; `daily-prescription-v7` permanece.
> Revisão 1.16 (26/11/2026, Fatia 2, ADR 0067 implementado): o longão do iniciante cresce no máximo +10 min/semana sobre o último longão normal real/planejado, com piso 45, teto do nível e agenda como limites; semanas especiais não são referência e a copy nomeia rampa, agenda, piso vencendo ou primeiro longão. Golden `G-LONG-RUN-RAMP-01`; `weekly-plan-v9`.
> Revisão 1.17 (26/11/2026, Fatia 3, ADR 0068 implementado): a qualidade não cai na segunda seguinte a um longão treinável de domingo; com outro dia seguro ela é movida e a copy nomeia o longão anterior, sem dia seguro a semana tem zero `QUALITY` com copy. Semana anterior ausente ou longão encerrado como não treinável não bloqueiam. Golden `G-QUALITY-ADJACENCY-01`; `weekly-plan-v9`.
> Revisão 1.18 (26/11/2026, Fatia 4, ADR 0069 implementado): o iniciante em taper/prova recebe no máximo 1 strides `EASY` ≤25 min com estrutura, `qualityKind = null` e `qualityCount` 0; a posição respeita a janela 7–10/10–14 (ou a semana da prova) e, sem dia seguro de 20–25 min, a sessão é omitida com copy. Nenhum `QUALITY`; `R-PRESC-04` preservada. Golden `G-BEGINNER-TAPER-01`; `weekly-plan-v9`.
> Revisão 1.19 (27/11/2026, ADR 0072): a visão de ciclo é uma leitura somente leitura da tabela macro e do mesociclo; não altera fases, volume, taper ou descarga. Minutos/paces futuros não são projetados; a descarga futura aparece como cenário condicional ("se completar N semanas de carga") e a confirmação continua vindo do plano persistido (`R-PLAN-04`). Nenhuma regra fisiológica nova; `weekly-plan-v12`/`daily-prescription-v9`/`macro-plan-v2` inalterados.
> Revisão 1.20 (04/12/2026, ADR 0079, docs-only): clima como contexto ambiental, não carga. A P2-07a usa Open-Meteo com opt-in para pré-preencher o calor do check-in, sem mudar o motor (`daily-prescription-v9`); P2-07b/c documentam o sinal automático com proveniência e a calibração histórica. `EV-MANTZIOS-2022` e `EV-ACSM-2023` entram no catálogo; `R-PLAN-07` continua `LIMITED` e a regra T > 26 °C ou ponto de orvalho > 20 °C continua sendo proxy conservador, sem WBGT calculado no v1. Nenhum código, schema ou bump de motor nesta revisão.
> Revisão 1.21 (05/12/2026, P2-07a A1–A7 implementadas): catálogo de cidades/coordenadas, schema v24, cliente Open-Meteo, cache cache-first, opt-in, card do Hoje e pré-preenchimento do calor no check-in estão no código. Na P2-07a, a previsão só pré-marca “Está muito calor?” com cache ≤ 6 h, sem check-in salvo e sem tocar no motor; o autorreporte e o override do usuário vencem. Ainda sem `HeatSignal` automático (P2-07b) nem calibração histórica (P2-07c); `R-PLAN-07` segue `LIMITED` e `daily-prescription-v9` inalterado.
> Revisão 1.22 (05/12/2026, P2-07b B1+B2): `HeatSignal`/`HeatPolicy` entram no domínio e o motor sobe para `daily-prescription-v10`. Check-in salvo (inclusive `NONE`) vence a previsão; sem check-in, forecast `HOT` aplica o mesmo `R-PLAN-07` (`+3%`, RPE, confiança) do autorreporte. Só a classe (`NONE`/`HOT`) entra no hash; valores/fonte do forecast são proveniência. Nenhuma regra fisiológica nova; carga/prontidão/volume/plano permanecem intocados.
> Revisão 1.23 (05/12/2026, P2-07b B3+B4): a proveniência do ajuste aplicado é persistida em `daily_prescriptions` (schema v25) e citada no rationale/card; o forecast entra no Hoje e no refresh com a precedência do `HeatPolicy`. O override explícito de esteira por data suprime só o ajuste outdoor da previsão, porque a temperatura da cidade não representa a esteira. Nenhuma regra fisiológica nova; `R-PLAN-07` segue `LIMITED`.
> Revisão 1.25 (08/12/2026, Opção A A5, ADR 0082 aceito e fechado): preferência de dias documentada de ponta a ponta — `SessionDayPreferences` no perfil (schema v26), `R-PLAN-12` no motor (`weekly-plan-v13`), `ReplanIntent.dayPreferences` + `DAY_PREFERENCE_CHANGED` no replan e UI de padrão/ajuste semanal. Nenhuma regra fisiológica nova; `R-PLAN-12` segue `LIMITED` e `R-PLAN-02`/`R-PLAN-03`/`R-PLAN-06` não mudam de força.
> Revisão 1.24 (08/12/2026, Opção A A2): preferência soft de dias (`SessionDayPreferences`, `R-PLAN-12` implementada no motor). O longão tenta o dia preferido primeiro (só se ele já for candidato) e o treino forte tenta os dias preferidos em ordem cronológica, mantendo todos os filtros de segurança; fallback usa o próximo dia seguro e explica com motivo. A preferência só escolhe a data — duração, dose, espaçamento, máximo de 2 fortes e piso/rampa não mudam; `weekly-plan-v13`. Nenhuma regra fisiológica nova; `R-PLAN-12` é `LIMITED` (convenção de produto).

> Este documento é a fonte de verdade das regras de treinamento. Se o código divergir daqui, o código está errado — ou este documento precisa de uma nova versão com justificativa.

## 1. Escopo e limites

O MeuCoach prescreve **corrida** para adultos saudáveis, com objetivo de performance geral ou provas de rua. Ele **não** diagnostica, não trata lesões, não prescreve nutrição ou emagrecimento e não substitui avaliação médica. No **Coach Livre** (ADR 0097, aceito em 23/12/2026), a conversa local pode trazer **educação genérica** sobre força, mobilidade, nutrição/hidratação, dor/lesão e recuperação relacionadas à corrida, sem diagnóstico, tratamento, liberação médica ou prescrição personalizada (séries/kg/dieta/medicamento); dor e sintomas seguem `R-SAFE-01`/`R-START-02`, e o app continua sem prescrever ou rastrear rotina de força/nutrição.

Toda recomendação é uma **hipótese informada por dados**, não uma ordem. O usuário pode ignorar, mover ou substituir um treino; o app registra a decisão e recalibra.

## 2. Princípios

1. **Individualização.** Nenhuma zona ou plano é copiado de outra pessoa.
2. **Consistência > intensidade.** Para iniciantes, o maior ganho vem de volume fácil sustentado.
3. **80/20 é heurística, não dogma.** A distribuição alvo é predominantemente fácil, com estímulos de qualidade doseados.
4. **Carga é contexto, não culpa.** ACWR e TSB são sinais; nenhum decide sozinho.
5. **Prontidão subjetiva é dado de primeira classe.** Sono, fadiga, dor e stress importam tanto quanto HRV.
6. **Quando faltam dados, seja conservador e transparente.** Confiança baixa nunca vira recomendação agressiva.
7. **Explique.** Toda sessão tem regras e evidências rastreáveis.
8. **Segurança primeiro.** Sinais de alerta interrompem a prescrição.

## 3. Hierarquia de evidência

| Nível | Tipo | Uso |
|---|---|---|
| A | Revisão sistemática / meta-análise / consenso | Base de regras estruturais |
| B | Ensaio controlado / estudo prospectivo | Ajustes e parâmetros |
| C | Estudo observacional / série de casos | Hipóteses e heurísticas |
| D | Prática de treinadores / livro técnico | Defaults, quando não há A/B |
| E | Inferência do produto | Só com confiança baixa e monitoramento |

Cada regra declara `strength` (`STRONG`, `MODERATE`, `LIMITED`) e as evidências que a sustentam. Regras com evidência LIMITED não podem gerar aumento de carga; só manutenção ou redução.

**Exceção escopada da fase Começo (ADR 0087).** `R-START-01` e `R-PLAN-14` são `LIMITED` e abrem uma exceção explícita e restrita a esta política: iniciantes em fase Começo podem aumentar **duração easy** até o teto de 35 min por sessão, sob os gates de adesão (≥2/3 para repetir/avançar), RPE ≤6/talk test e ausência de dor. A exceção **nunca** libera qualidade, longão, strides ou introdução de fartlek; não se aplica a nenhuma outra regra `LIMITED` e não transfere força a `R-PLAN-01`/`R-LOAD-04`. A escada avança **só por adesão** (sessões concluídas), nunca por minutos de volume ou duração elapsed de arquivo importado. O `R-PLAN-14` (progressão por tempo) está previsto para a Fase B, não tem emissor no código e foi removido do `ExplanationCatalog` ativo na T-38 (ADR 0090); a exceção descreve o escopo planejado para ele, enquanto `R-START-01` permanece ativa na escada.

## 4. Perfil e calibração

### 4.1 Dados de entrada

- Idade, sexo biológico, altura e peso (altura/peso são opcionais e apenas descritivos hoje; não entram na prescrição, na calibração, em zonas/carga, em fingerprint/hash nem em qualquer decisão — §9.4, ADR 0087 M-11 reafirmado na T-41; qualquer uso futuro de contexto de massa exigiria ADR novo/emenda aceita, nunca implementação silenciosa).
- FC de repouso (medida ou média de 7 dias); o perfil pode ser conferido a partir da média recente, só com confirmação (§4.5).
- FC máxima **observada** (nunca 220 − idade); pico importado acima do perfil gera oferta, nunca atualização silenciosa (§4.5).
- LTHR e pace de limiar (se conhecidos; ambos podem ser informados manualmente no perfil, com confirmação e proveniência próprias, §4.5).
- Melhor performance recente (5 km, 10 km, meia, maratona) com data.
- Volume e frequência atuais.
- Disponibilidade semanal e duração máxima por sessão.
- Objetivo, prova-alvo, terreno, clima, sono, histórico de lesões (problema/lesão de corrida recente relatado: campo opcional do perfil, só contexto/copy na prescrição do dia — §9.2, ADR 0093).

### 4.2 Tiers de calibração

| Tier | Condição | Método | Confiança |
|---|---|---|---|
| **A** | Prova ou TT ≤ 8 semanas | VDOT pela performance; LTHR pela FC média do esforço de 30 min | Alta |
| **B** | ≥ 3 treinos **na rua** (`OUTDOOR`) com FC + pace, sem prova recente | Pace de limiar pelo melhor esforço sustentado de 20–35 min com FC, excluindo esforços ligados a sessão planejada estruturada (`QUALITY`/`LONG`); VDOT derivado (a 88%); LTHR só na janela 25–35 min | Média; confirmação com teste de 30 min |
| **C** | Iniciante ou < 3 treinos | 2 semanas de base + teste de 30 min guiado | Baixa → Alta após teste |

**TT de 30 min (protocolo):** 10 min de aquecimento fácil + 30 min em esforço forte e constante (não sprint) + 10 min de desaquecimento. LTHR = FC média do esforço (ou dos últimos 20 min). Pace de limiar = pace médio do esforço (ou dos últimos 20 min). Não fazer se doente, lesionado ou com sono < 6 h.

### 4.3 VDOT e paces

- VDOT é derivado da performance (Daniels) e atualiza as paces E/M/T/I/R.
- Fórmula usada: `VO2 = -4,60 + 0,182258·v + 0,000104·v²` (v em m/min) e
  `%VO2max = 0,8 + 0,1894393·e^(−0,012778·t) + 0,2989558·e^(−0,1932605·t)` (t em min).
  `VDOT = VO2 / %VO2max`.
- Pace de limiar = velocidade a 88% do VDOT, obtida invertendo a equação do VO2.
- **Tier B (ADR 0035):** sem prova recente, o melhor esforço sustentado de
  20–35 min com FC (o mais rápido; empate → mais recente) estima o pace de
  limiar (pace médio do treino, que subestima o limiar real — direção
  conservadora). O VDOT é derivado assumindo o esforço como limiar
  (`VDOT = VO2(v) / 0,88`), com os limites 10–90. A LTHR vem da FC média desse
  esforço **apenas** na janela 25–35 min; fora dela não há LTHR. Confiança
  média e confirmação explícita no salvamento. Só esforços com modalidade
  `OUTDOOR` contam (`R-MOD-01`/`R-CAL-02`, ADR 0085 F4.2): esteira e
  `UNKNOWN` não estimam pace de limiar nem LTHR na v1, e a tela de calibração
  informa quantos esforços ficaram fora por modalidade. Esforços ligados a
  sessão planejada estruturada (`QUALITY` ou `LONG`, via
  `planned_sessions.activityId`) também ficam fora do candidato sustentado
  (T-27/F-03): a média de uma sessão intervalada ou de um longão não é esforço
  contínuo validado; a tela informa quantos ficaram fora por esse motivo. O
  filtro é pelo vínculo, nunca por variabilidade de pace como critério único.
  A regressão pace×FC com remoção de outliers fica para uma evolução com
  seleção de treinos por tipo.
- LTHR = FC média de um esforço de 25–35 min (TT de 30 min ou prova curta); fora
  dessa janela não há LTHR estimada.
- O LTHR pode ser informado manualmente no perfil (100–230 bpm, acima da FC de
  repouso e sem passar da FC máxima observada). É o caminho honesto para quem já
  fez o teste e não quer depender de uma prova importada.
- Uma corrida importada só pode **pré-preencher** o formulário de calibração
  quando: tem modalidade `OUTDOOR` declarada (do arquivo ou corrigida pelo
  usuário), tem até 8 semanas, dura 25–35 min, tem ≥ 1 km, FC média presente,
  ≥ 10 amostras de FC cobrindo ≥ 60% dos samples, variação p10–p90 ≤ 30 bpm e
  nenhuma pausa > 2 min.
  Mesmo assim o app exige confirmação explícita de que foi um esforço máximo e
  contínuo; nada é salvo automaticamente. Longões, treinos leves, intervalados e
  arquivos com perda de sinal continuam sendo apenas atividades. Se a corrida
  pré-preenchida estiver ligada a uma sessão planejada estruturada
  (`QUALITY`/`LONG`), a tela sinaliza o vínculo ao lado da mesma confirmação de
  TT contínuo (T-27/F-03); o salvamento continua exigindo ação explícita do
  usuário.
- Se não houver performance válida, o motor não inventa VDOT: usa zonas de FC e RPE até o teste.
- Performance é "recente" por 8 semanas (56 dias). Depois disso, voltar para Tier B/C.
- Recalibrar a cada 6–8 semanas, após prova ou mudança relevante de volume.

### 4.4 FC máxima

- Usar **maxHrObserved** de arquivos reais (pico sustentado, não artefato).
- Se a média de um esforço de 30 min for > 95% da maxHr informada, a maxHr informada é inconsistente: priorizar LTHR e marcar a maxHr como suspeita.
- Zonas de treino são por **LTHR**, não por maxHR.

### 4.5 Sincronia do perfil com dados observados (ADR 0089)

- **Nada automático:** importação de atividade e sincronização do Health
  Connect nunca gravam `maxHeartRateObserved`, `restingHeartRate`, LTHR ou
  ritmo no perfil. Toda mudança passa por confirmação explícita do usuário.
- **FC máxima (`R-PROFILE-01`):** quando o perfil já tem
  `maxHeartRateObserved` e uma atividade importada tem `maxHeartRate` (100–250
  bpm) maior que ele, a tela de perfil oferece atualizar para o maior pico
  observado. Confirmar troca só a FC máxima vista; manter preserva o valor e
  cala a oferta até surgir pico maior. Sem valor no perfil ou sem pico maior,
  não há oferta.
- **FC de repouso (`R-PROFILE-01`):** a oferta usa a média dos últimos 7 dias
  (até hoje), exige pelo menos 3 dias válidos (30–120 bpm) e divergência
  material de pelo menos 3 bpm do valor do perfil; a proposta é a média
  arredondada. Confirmar atualiza o perfil; manter não grava. A prontidão
  continua lendo as médias diárias; a oferta só alinha o valor do perfil.
  Os limiares (3 dias, 3 bpm) são convenção de produto (`LIMITED`), não
  alegação fisiológica.
- **Edição manual de LTHR/ritmo (`R-CAL-05`):** o perfil aceita ritmo no limite
  manual (2:30–15:00/km). Se LTHR ou ritmo mudarem em relação ao perfil, o
  salvamento grava `vdotSource = MANUAL` e `vdotCalibratedAt = hoje`, limpa a
  referência Tier A e, com ritmo presente, deriva o VDOT pela mesma equação a
  88% do Tier B (`vdotForThresholdPace`); sem mudança manual, a proveniência
  existente é preservada. Se a edição divergir da estimativa Tier B calculada
  pelos treinos recentes por ≥ 5 bpm na LTHR ou ≥ 10 s/km no ritmo, o
  salvamento pede confirmação explícita antes de gravar; cancelar não altera o
  perfil. `MANUAL` não é calibração validada: não gera previsão de prova, não
  libera rampa cold-start (`R-COLD-01`) e não conta como Tier A/B na graduação
  de nível.

## 5. Zonas

### 5.1 FC — 5 zonas por LTHR (Friel)

| Zona | % LTHR | Uso |
|---|---|---|
| Z1 | < 81% | Recuperação, aquecimento, caminhada |
| Z2 | 81–89% | Base aeróbica, fácil/conversável |
| Z3 | 90–93% | Marathon pace / tempo leve |
| Z4 | 94–99% | Limiar, tempo forte |
| Z5 | ≥ 100% | VO2max, intervalados curtos, prova |

### 5.2 Pace — 5 zonas (Daniels)

| Zona | Pace | Uso |
|---|---|---|
| E | Easy | 65–78% VO2max; maioria do volume |
| M | Marathon | ritmo de maratona |
| T | Threshold | 20–40 min contínuos ou intervalos |
| I | Interval | 3–5 min por repetição, VO2max |
| R | Repetition | 200–400 m, velocidade/economia |

**Implementação (aproximação):** o app não faz a inversão exata de `%VO2max` por zona; calcula as cinco faixas com multiplicadores fixos sobre o pace de limiar (T), arredondados ao segundo: E 1,25–1,40×; M 1,10–1,15×; T 1,00–1,03×; I 0,92–0,95×; R 0,85–0,90× (o primeiro valor é o pace mais rápido da faixa). É uma aproximação inspirada em Daniels (`EV-DANIELS-2014`), não uma tabela exata: para o VDOT sintético 30,82 (5K em 30:00; pace de limiar 376 s/km) resulta em E 7:50–8:46/km, M 6:54–7:12/km, T 6:16–6:27/km, I 5:46–5:57/km, R 5:20–5:38/km, travado por `PaceZoneCalculatorTest`. Trocar os multiplicadores por tabela nova ou inversão exata exige evidência própria. O rTSS também usa aproximação sem NGP (§6.2).

### 5.3 Classificação polarizada (3 zonas)

- **Fácil:** Z1–Z2 (FC) / E–M (pace).
- **Moderado:** Z3 / T.
- **Forte:** Z4–Z5 / I–R.

O app exibe 5 zonas, mas mede a distribuição em 3 para o alvo 80/20.

### 5.4 Cadência

- Cadência é **individual**; não existe alvo universal de 180 spm.
- Usar como tendência e indicador de fadiga/terreno, não como correção forçada.
- Aumento gradual de cadência só se houver overstriding evidente e sem dor.

### 5.5 Pacing e deriva cardíaca

- Comparar a primeira e a segunda metade da corrida por distância/tempo, não por sensação. A divisão usa a metade da distância acumulada das voltas (ou do tempo acumulado quando não há distância — inclusive quando alguma volta tem distância `null`, caindo todas para o eixo de tempo; ADR 0101) e exige volume positivo dos dois lados; sem divisão honesta, não há insight. Distância ausente nunca vira 0 km.
- Ritmo constante ou **negative split** é sinal positivo de controle; queda > 3% na segunda metade sugere fadiga, calor ou largada forte. Na esteira, troca de velocidade do cinto entra no lugar de calor; em modalidade desconhecida a copy não cita hipótese de ambiente (fadiga ou largada forte).
- **Deriva cardíaca:** FC sobe ≥ 5% com pace estável (±3%). Pode refletir calor, desidratação ou fadiga no outdoor; na esteira ou em modalidade desconhecida, só fadiga (sem calor/desidratação). É observação, não diagnóstico.
- **Sem voltas utilizáveis (GPX ou atividade sem ≥ 2 voltas/divisão honesta):** as meias são derivadas por **tempo** das amostras — intervalos consecutivos ordenados por `offsetSec`, divididos em `durationSec / 2` com o intervalo que cruza o meio repartido proporcionalmente — e reutilizam exatamente `R-ACT-01`/`R-ACT-02` (mesmas evidências, limiares, tons e copy por modalidade; ADR 0102). O pace usa só intervalos com `speedMps > 0` (distância = velocidade × tempo; pace = tempo/distância em s/km), sem inventar quilômetros nem usar a distância da rota; a FC média é ponderada pelo tempo dos intervalos com FC. Cada metade precisa de cobertura positiva e de pelo menos **50% do seu tempo** coberto por speed (para pace) e por FC (para drift); sem pace honesto nas duas metades não há insight algum, e sem FC suficiente em uma metade não há drift. Como é fallback sem voltas, o pacing sai com confiança **LOW** (o drift já é LOW); voltas válidas mantêm o comportamento e a confiança MEDIUM do pacing.
- Sem voltas válidas e sem amostras/cobertura suficientes, não há insight: dado ausente não vira elogio nem alerta.

## 6. Carga de treino

### 6.1 Métricas

| Métrica | Fórmula | Uso |
|---|---|---|
| **TRIMP** (Banister) | `dur(min) × ΔHR × 0,64·e^(1,92·x)` (homens) / `0,86·e^(1,67·x)` (mulheres), `x=(HRavg−HRrest)/(HRmax−HRrest)` | Carga fisiológica por FC |
| **rTSS** | `(seg × NGP / paceLimiar)² × 100 / 3600` | Carga por pace normalizado |
| **sRPE** | `RPE × minutos` | Carga subjetiva; valida FC duvidosa |
| **CTL** | EMA de 42 dias | Fitness/carga crônica |
| **ATL** | EMA de 7 dias | Fadiga/carga aguda |
| **TSB** | `CTL − ATL` | Balanço/frescor |
| **ACWR** | `carga 7d / média 28d` | Sinal de risco; **não** é meta |
| **Monotonia** | `média diária / desvio-padrão` | Semana monótona = risco |
| **Strain** | `carga semanal × monotonia` | Combinação de volume e monotonia |

**TRIMP por sexo:** Banister (1991) publica os coeficientes masculino (`0,64`/`1,92`) e feminino (`0,86`/`1,67`). Para `Sex.OTHER`/`UNSPECIFIED` o app usa o ponto médio neutro `0,75`/`1,80` (média dos dois conjuntos: `(0,64+0,86)/2 = 0,75`; `(1,92+1,67)/2 = 1,795`, arredondado a `1,80`) — convenção de produto declarada, sem evidência específica para essas categorias; mantém a carga por FC em vez de descartá-la (decisão do usuário 0 em 19/12/2026, T-33).

**Importante:** TRIMP e rTSS medem coisas diferentes e não são somados. O app mostra os dois e usa TRIMP como principal quando a FC é confiável; rTSS quando só o pace é confiável. Na série diária do PMC, cada dia recebe um único métrico: TRIMP se houver FC válida; caso contrário, rTSS; caso contrário, **sRPE de Foster (`RPE × minutos`, `R-LOAD-04`, `EV-FOSTER-2001`, ADR 0039)** quando houver execução com RPE registrada e nenhuma métrica objetiva no dia; sem nenhum, o dia fica sem carga (não vira zero silencioso). A carga sRPE é **subjetiva**: conserva (alimenta ACWR e guardrails de redução), mas nunca libera aumento de volume ou qualidade — essas decisões exigem carga objetiva (`objectiveDataState`), e a fração subjetiva da janela de 28 dias é declarada (`subjectiveDaysInWindow`).

Ambos são expressos em **pontos de carga** na mesma ordem de grandeza: 100 pontos ≈ 1 hora no limiar para o rTSS; no TRIMP, uma hora fácil rende menos e uma hora forte rende mais. O número serve para comparar o atleta com ele mesmo ao longo do tempo, nunca entre pessoas diferentes.

**Inicialização do PMC:** CTL e ATL são médias exponenciais e dependem da carga anterior à janela exibida. O app alimenta até 180 dias de histórico antes dos 42 dias mostrados, para não reiniciar a CTL em zero quando existem atividades mais antigas (BUG-03). Sem histórico anterior, a série começa honestamente em zero; nada é inventado. ACWR e monotonia continuam calculados somente sobre a janela de decisão (7 e 28 dias), sem usar o aquecimento.

### 6.2 Normalização de NGP

- Sem elevação confiável: pace bruto, **com confiança média no dia** (`DailyLoad.confidence = MEDIUM`).
- Com elevação: o ajuste por grade (grade-adjusted pace/NGP) fica para feature futura própria; no MVP o motor não calcula NGP e usa o pace médio bruto em qualquer terreno, marcando todo dia rTSS com confiança média (`MEDIUM`).
- Treadmill: pace da esteira **bruto** (sem fator de conversão rua×esteira). A inclinação **declarada pelo usuário** é registrada (`inclinePercent`, schema v28, ADR 0085 F1 — detalhe da atividade e registro manual); parsers de arquivo não capturam inclinação. Modalidade tem proveniência (`R-MOD-01`: dose conta igual, pace não mistura), calibração de pace é só outdoor e prova em esteira exige confirmação (F2–F4 implementadas).

### 6.3 ACWR com ressalvas (flag soft + monotonia/strain como permissão)

- Calcular 7/28, mas **não** usar como lei nem como bloqueio duro de semana.
- A literatura recente questiona a validade teórica e estatística do ACWR (Impellizzeri et al., 2020).
- Uso no app: **flag soft de redução no dia**. ACWR > 1,5 ⇒ dia fácil/reduzido (`REDUCE`/`DOWNGRADE`), nunca veto semanal permanente. ACWR < 0,8 ⇒ mantém, nunca acelera.
- **Confiabilidade (28 dias):** o ACWR só decide quando `acwrReliable == true` — fonte fresca ≤ 14 dias, janela de 28 dias inteiramente coberta por histórico, todos os dias classificáveis como “com carga” ou “descanso observado”, pelo menos 8 dias com carga objetiva e nenhum dia só com sRPE. Dias antes da primeira atividade são “sem dado”, nunca descanso (ADR 0046).
- **Qualidade** exige carga **objetiva** `KNOWN` (TRIMP/rTSS, nunca só sRPE), monotonia 7d < 2,0, strain sem spike confiável > 2× a média de 4 semanas e ACWR confiável ≤ 1,5 (`EV-FOSTER-2001`). ACWR não confiável não veta qualidade: o app mostra “em calibração” e decide com prontidão, monotonia e strain confiável (`R-LOAD-03 v3`, ADR 0046).
- **Progressão de volume (+6%)** exige adicionalmente ACWR confiável dentro de 0,8–1,3; fora dessa faixa ou sem baseline completo, o volume é mantido, nunca acelerado.
- ACWR só é exposto quando a fonte de atividades está fresca (última importação
  em até 14 dias) e há pelo menos 8 dias com carga nos últimos 28. Caso
  contrário, o valor é `null` e o estado é `INSUFFICIENT` ou `STALE`; `null`
  nunca significa “sem restrição” (`R-DATA-01`, ADR 0026).
- Dia sem atividade só conta como descanso quando a fonte está fresca **e** o
  dia já pertence ao histórico conhecido. Com fonte desatualizada ou antes do
  primeiro import, o dia é “sem dado”, não um zero fisiológico.
- **Caso canônico (`G-LOAD-03`, `fixtures/golden/load-calibration/`):** 8 dias
  de carga objetiva (rTSS) com 13 dias de pré-história → `acwrReliable=false`
  mesmo com `acwr=1,6` (acima do limite, e mesmo assim `acwrHigh=false`);
  qualidade mantida (`R-PER-03`), volume mantido (`ACWR_UNRELIABLE`) e a copy
  "8 de 28 dias de histórico; ACWR em calibração". A UI nunca exibe o número
  instável como veredito: o pill do Hoje e o "Aumento" de Tendências mostram
  "em calibração" com o progresso da base objetiva.

### 6.4 Distribuição semanal

- Alvo: ~80% do **tempo** em fácil (Z1–Z2), ~20% em moderado/forte.
- Iniciantes: pirâmide (mais fácil, pouco limiar, quase nada de VO2max).
- Intermediários: polarizado/pirâmide conforme objetivo.
- Máximo de 2 sessões de qualidade/semana; nunca em dias consecutivos.
- Longão: 25–30% do volume semanal; iniciantes ≤ 150 min.

## 7. Prontidão

### 7.1 Entradas e pesos

| Entrada | Peso (completo) | Normalização |
|---|---|---|
| Check-in subjetivo (Hooper: sono, fadiga, dor, stress) | 35% | soma invertida, 4–20 → 0–100 |
| Sono (duração + qualidade) | 25% | ≥ 7 h = 100 (sem penalidade acima de 9 h); 6 h ≈ 40; < 5 h = 0 |
| HRV (ln rMSSD, média 7d vs baseline 60d prévia) | 25% | z-score −2..+2 → 0..100; SWC = 0,5 × SD |
| FC de repouso (7d vs baseline 30d prévia) | 15% | score = 50 − 10×Δ (Δ = média 7d − baseline 30d), limitado a 0–100: −5 bpm = melhor (100); +7 bpm = pior (0); a curva satura em +5 (0) e o override de 2 dias a +7 é âmbar (`R-READY-05`) |

Quando falta uma entrada, os pesos são **renormalizados** e a confiança cai. Nunca preencher ausência com valor neutro silencioso. O sono utilizado é o da **data de acordar**: sem sono de hoje (`null`), a entrada é ausente — nunca herda o sono de ontem — e os pesos renormalizam; duração fora de 180–840 min também é ausente (`R-DATA-02`), nunca noite curta.

**Pisos e baselines prévias (auditoria Saúde, 29/12/2026):** as baselines são construídas **só com observações fora dos últimos 7 dias avaliados** — HRV em `[hoje−67, hoje−7]` (mínimo de 7 noites fora; ver §7.4) e FC de repouso em `[hoje−37, hoje−7]` (mínimo de 3 dias fora). A média de 7 dias exige ≥ 4 noites válidas (HRV) ou ≥ 3 dias (FC de repouso). Abaixo de qualquer piso a entrada é **ausente** (`null`) e os pesos renormalizam: uma semana nunca é a própria baseline (nada de z = 0 ou Δ = 0 por construção) e uma observação isolada nunca é tendência.

**Dor/tolerância fora do score (ADR 0091, implementado na T-40):** o `soreness` do Hooper continua sendo só o componente subjetivo acima. A dor focal opcional do check-in (`painLevel0to10`, alteração da passada, piora no dia seguinte) **não entra** neste score, na renormalização nem na confiança (§7.3): é um sinal ortogonal de segurança (`R-START-02`, §9.2) lido pelos gates de prescrição/volume/Começo. `soreness=5` isolado, com a focal não respondida ou sem gatilho, permanece só no Hooper — pode seguir verde (75 com o resto ótimo) — e não dispara `R-START-02` sozinho.

### 7.2 Níveis

| Nível | Score | Ação |
|---|---|---|
| **Verde** (UI: **Alta**) | ≥ 70 | Executar o plano; pode progredir se as outras regras permitirem |
| **Âmbar** (UI: **Moderada**) | 40–69 | Reduzir volume/intensidade em 10–20% quando houver espaço; trocar qualidade por fácil; no piso de 20 min do fácil, manter `KEEP` com motivo e nomear o piso |
| **Vermelho** (UI: **Baixa**) | < 40 | Qualidade suspensa; fácil curto ou descanso; checar sinais |

No app, o texto visível é **Alta / Moderada / Baixa**; a cor acompanha o mesmo estado, mas o rótulo nunca depende dela (leitura para daltonismo, TalkBack e telas em preto e branco).

No piso executável do fácil (20 min), a prontidão âmbar não reduz a duração abaixo do piso e o dia não declara redução que não ocorreu: a prescrição fica `KEEP` com o motivo (prontidão/sono) e a copy nomeia o piso de 20 min; `REDUCE` só é emitido quando a duração prescrita efetivamente diminui (`R-READY-03`, `R-PRESC-02`).

**Overrides de segurança** (independente do score):

- Doença febril, dor aguda, lesão ou tontura ⇒ vermelho.
- RHR +7 bpm por 2 dias consecutivos ⇒ no mínimo âmbar.
- Sono < 6 h na noite anterior ⇒ sem qualidade.
- ACWR confiável > 1,5 ⇒ flag de redução no dia (fácil/reduzido); não veta a semana sozinho. ACWR em calibração (janela incompleta) não reduz nem veta (`R-LOAD-03` v3, ADR 0046). A calibração é um estado da carga, ortogonal ao nível de prontidão: um dia verde pode exibir "em calibração" sem deixar de ser verde; o veto de qualidade vem do gate do dia, nunca do rótulo.
- HRV abaixo do SWC por 3+ dias + RHR elevada ⇒ âmbar/vermelho.

### 7.3 Confiança

| Confiança | Critério |
|---|---|
| **Alta** | ≥ 3 entradas objetivas + check-in, cobertura ≥ 80% |
| **Média** | 2 entradas ou cobertura 40–80% |
| **Baixa** | 1 entrada ou apenas subjetivo; sem HRV/RHR |

A cobertura é a soma dos pesos das entradas presentes (§7.1, 0–100%): as quatro entradas = 100%; faltar qualquer uma impede a confiança Alta (na prática, Alta exige sono + HRV + RHR + check-in). A UI mostra os contribuintes e o que falta. "Sem dados" não é "recuperação ruim".

**Check-in sem inversão (`R-READY-06`, SAW/BUCHHEIT, LIMITED):** sem check-in, a prontidão pode ser exibida como verde "com dados parciais" (pesos renormalizados), mas `qualityEligibleByReadiness=false` e o `QualityGate` rebaixa com `SUBJECTIVE_MISSING`; o "Por quê?" da prontidão cita a regra e pede o check-in. 3/3/3/3 não é default: o formulário abre sem seleção (ou com o último check-in ≤7 dias como rascunho a confirmar) e o salvar exige as quatro respostas. Um check-in tardio, antes do `DONE`, pode restaurar a qualidade planejada em nova versão da prescrição (`R-PRESC-02` emendada).

**Caso canônico (`G-READY-05`, `fixtures/golden/readiness-checkin/`):** mesma base objetiva verde (sono 7h30, HRV, FC de repouso) com quatro check-ins — sem check-in: 76 verde com dados parciais, qualidade bloqueada (`R-READY-06`); 3/3/3/3: 67 âmbar, qualidade bloqueada (`R-READY-03`); 4/2/2/2: 76 verde e 5/1/1/1: 84 verde, qualidade mantida (`R-PER-03`).

### 7.4 HRV — regras técnicas

- Usar **ln rMSSD**, não RMSSD bruto.
- Baseline móvel de 60 dias construída **só com noites fora dos últimos 7 dias** (`[hoje−67, hoje−7]`); comparar com a média de 7 dias. A baseline em ln rMSSD é só da prontidão — as tendências exibem médias em valores crus.
- z-score = (média de ln rMSSD em 7 dias − média de ln rMSSD na baseline prévia) ÷ desvio-padrão de ln rMSSD na baseline. A média bruta fica só para exibição; misturar média aritmética bruta com desvio log desloca o score (BUG-04).
- Só calcular se houver ≥ 4 noites válidas na semana **e** ≥ 7 noites na baseline prévia; abaixo de qualquer piso o componente HRV é **ausente** (`null`), nunca z = 0 por construção (a semana não é a própria baseline). Baseline sem dispersão (SD = 0 em ln) também é ausente.
- SWC = 0,5 × desvio-padrão do baseline.
- Tendência importa mais que valor absoluto.
- Não comparar HRV entre pessoas.

## 8. Prescrição

### 8.1 Estrutura de ciclo

| Bloco | Duração | Foco |
|---|---|---|
| **Base** | 4–8 semanas | Volume fácil, consistência, economia de corrida |
| **Build** | 4–6 semanas | Limiar, VO2max, pace específico |
| **Peak** | 2–3 semanas | Qualidade específica, volume estável |
| **Taper** | 2 semanas (5k–meia) / 3 (maratona) | Reduzir volume −45 a −55%, manter intensidade em micro-dose; custom segue a classe canônica conservadora (ADR 0095) |
| **Recuperação** | 3–16 dias pela classe de distância (`R-RACE-04`; custom arredonda para cima — ADR 0095) | Volume baixo, sem qualidade/longão, retorno só com check-in verde |

Deload a cada 4ª semana de carga demonstrada (−20 a −30% de volume), derivado de
`recentWeeks` reais (3 cargas seguidas + descarga; buraco zera a contagem, fase
preservada). Taper/recuperação prevalecem; semana de prova nunca é descarga
(`R-PLAN-04 v2`, ADR 0041). Sem progressão após semana de prova.

### 8.2 Semana padrão (iniciante/intermediário)

| Dia | Sessão |
|---|---|
| Seg | Descanso ou caminhada leve |
| Ter | Fácil Z2 + 6×20 s strides |
| Qua | Força (rotina do usuário) / descanso |
| Qui | Qualidade (tempo ou intervalos) — se verde |
| Sex | Fácil Z1–Z2 curto |
| Sáb | Longão Z2 |
| Dom | Descanso |

A musculação é rotina do usuário e **não é prescrita** pelo app; o check-in captura fadiga global. Evitar qualidade no dia seguinte a perna pesada. No Coach Livre (ADR 0097), força pode ser tema de conversa educativa genérica; o app continua sem prescrever ou rastrear a rotina de força.

### 8.3 Progressão

O volume cresce no máximo **6%** — o meio da faixa de 5–8% — sobre uma base que o
atleta já demonstrou (`R-PLAN-01 v2`, ADR 0038/0050). A base é o maior volume **real
forte** (`strongMinutes`) nas últimas 4 semanas completas, planejado ou não;
treino extra conta para volume, nunca para adesão. Exclui plano criado no meio da
semana, deload, taper e recuperação pós-prova. O golden `G-VOL-02` congela o caso
canônico: 3 planejadas de 38 min concluídas (114, adesão 3/3) + 1 extra de 28 min
→ base 142 e alvo 151 (+6%); o plano declara o crédito — "Seu treino extra contou
para o volume (+28 min além do plano), mas a adesão considera só o plano (3/3)".
Uma sessão `LEGACY_UNVERIFIED` de 33 min, sem atividade vinculada, não gera
`StrongRun` e não entra na base: só `ACTIVITY`/`GUIDED` provam volume.

Crescer exige **todas** as condições:

- a base é a semana imediatamente anterior e ela foi concluída ≥ 80% com
  evidência forte **planejada** (um clique não conta, `ADR 0024`; treino extra não
  infla a adesão);
- prontidão verde, sem doença/lesão, sono curto ou `NO_QUALITY`;
- carga **objetiva** conhecida (TRIMP/rTSS), monotonia 7d < 2,0, strain sem spike confiável > 2× e ACWR confiável dentro de 0,8–1,3 (`R-LOAD-03` v3, ADR 0046); carga estimada por sRPE conserva, nunca libera aumento (`R-LOAD-04`, ADR 0039); sem janela completa de 28 dias, o volume é mantido (“em calibração”; o golden `G-LOAD-03` congela o caso com `acwr=1,6` não confiável e volume mantido);
- a semana de destino não é deload, taper, semana de prova ou recuperação.

Fora disso o alvo é **mantido**; uma semana fraca nunca reduz o plano por conta
própria (a prescrição do dia já reduz a dose quando necessário). A disponibilidade
continua sendo teto rígido: se o alvo não couber na agenda, vale o que cabe, e
quando os mínimos por sessão não couberem a semana usa menos dias. Sem referência
forte utilizável (`NO_HISTORY`), a dose inicial é limitada pelo teto por experiência
do ADR 0090 (`R-PLAN-15`, implementada na T-37, `weekly-plan-v18`): 110 min/semana
(`BEGINNER`), 160 (`INTERMEDIATE`) e 200 (`ADVANCED`), sempre `min` com a
disponibilidade. O teto é aplicado via `fitToVolume` preservando os pisos
executáveis (longão 45/60, fácil 20, sessão forte 25 e acelerações/estrutura fácil
protegidas em 25 min); se a soma dos pisos exceder o teto, a semana fica como
"semana mínima" declarada acima do teto, nomeando teto e pisos, sem descartar dias
(`BEGINNER` 4×60 → 110; `BEGINNER` 6×60 → 150). Semanas especiais
(deload/taper/prova/recuperação) mantêm a precedência e ficam fora do teto inicial;
com histórico forte, valem a base demonstrada e os gates de +6% sem o teto por cima.
A confiança em `NO_HISTORY` continua baixa.

**Seed do histórico importado (`R-PLAN-17`, ADR 0103, `weekly-plan-v21`):** sem
referência planejada utilizável e fora de semana especial, semanas conhecidas só
por atividades importadas fortes podem semear a primeira base — apenas
**mantida**, nunca crescida — quando há ≥2 semanas elegíveis nas últimas 4 (cada
uma com ≥2 sessões fortes e ≥60 min) e a elegível mais recente está a ≤14 dias
da semana-alvo. A base é o maior `strongMinutes` elegível, capada pela
disponibilidade; confiança `LOW`. Sem elegibilidade, vale a dose inicial acima;
com plano utilizável, o caminho normal (`R-PLAN-01`) tem precedência e o seed é
ignorado. Semana importada não conta como semana forte de mesociclo/deload, não
alimenta o taper (ADR 0066) nem a adesão da graduação — esses seguem lendo só
planos; `BEGINNER` semeado recebe os minutos demonstrados, mas continua sem
`QUALITY` (`R-PRESC-04`).

**Tetos por sessão escalados (ADR 0103 fatia 3, `weekly-plan-v22`):** com
`ADVANCED` **e** base demonstrada ≥300 min/semana (maior semana utilizável
planejada ou semeada, mesma janela de 4 semanas de `R-PLAN-01`/`R-PLAN-17`), os
tetos por sessão sobem para fácil 75 min, qualidade 60 min e longão 210 min —
convenção `LIMITED` calibrável no piloto, sem alegação fisiológica nova. Fora
do gate (outro nível ou base menor), valem os tetos atuais (fácil 60, qualidade
45, longão 150/180, máx. 2 qualidades/semana). Os tetos são tetos, não alvos: o
volume semanal continua governado pela base demonstrada e pelos gates de
+6%/manutenção, e `fitToVolume` só escala para baixo. A dose de trabalho dos
templates de qualidade não muda — minutos acima do template aparecem como
filler honesto na copy da sessão (“Complete os N min restantes em ritmo
leve”). Pisos (fácil 20, qualidade 25, longão 45/60), share de 28% do longão,
rampa do iniciante (+10 min/sem), taper e deload ficam intactos; o fallback sem
plano (`WorkoutRecommender`, fácil ≤60) não escala.

**Deload:** a cada 4ª semana de carga demonstrada em `recentWeeks` reais
(3 semanas com ao menos 1 conclusão forte + descarga), reduzir o volume em
**20–30%** (o motor usa −25%) mantendo o tipo/intensidade das sessões
(`R-PLAN-04 v2`, `EV-ISSURIN-2010`, ADR 0041). Taper (`R-PLAN-05/10`) e
recuperação (`R-RACE-04`) prevalecem sobre o deload; semana de prova nunca é
descarga.

Com prova, a tabela macro distribui `BASE`/`BUILD`/`PEAK`/`TAPER` por distância
(`macro-plan-v2`): 5K 12 semanas quando a prova está a 9+ semanas (BASE 5, BUILD
4, PEAK 1, TAPER 2), 10K 8 semanas, meia 12 e maratona 16. Uma entrada tardia de
5K (8 semanas ou menos) mantém a tabela curta de 8 semanas e ainda entrega uma
`BASE` curta antes de `BUILD`/`PEAK`, sem prometer milagre. Prova além do
horizonte continua no modo geral (`BASE`/`BUILD`, com a oportunidade estrutural
de qualidade) até a tabela específica começar; o golden `G-PER-06` congela o 5K
a 26 semanas. Sem prova, o motor alterna `BASE`/`BUILD` em blocos de 4, sem
`PEAK`/taper.

A visão de ciclo (ADR 0072) expõe essa tabela como intenção, não como plano:
6 semanas ou até a prova, com marcos e direção de volume. Ela não deriva
minutos/paces futuros nem substitui a prescrição; a descarga futura só aparece
como cenário condicional baseado nas semanas de carga já concluídas. A
confirmação continua sendo o `R-PLAN-04` do plano persistido.

### 8.4 Sessões de qualidade

| Tipo (`QualityKind`) | Exemplo | Alvo | Quem recebe |
|---|---|---|---|
| **Strides** (`STRIDES_ONLY`, micro-dose) | 6×20 s rápido controlado, 60 s trote | Neuromuscular, economia | Todos como `EASY`; micro-dose ≤25 min em taper/prova |
| **Contínuo** (`CONTINUOUS`) | 20–25 min em T | Limiar | Intermediário/avançado em `BUILD` |
| **Intervalos VO2max** (`INTERVALS`) | 5×3 min em I, 2 min trote | VO2max | Intermediário/avançado em `BUILD` |
| **Fartlek** (`FARTLEK`) | 8×(1 min forte/1 min fácil), por RPE | Variação por esforço | Intermediário/avançado (2ª metade da `BASE` em dose baixa; `BUILD`) |
| **Colinas** (`HILLS`) | 6×45 s subida forte, caminhada desce | Força específica | Intermediário/avançado em `BUILD` |
| **Pace de prova** (`RACE_PACE`) | Blocos no pace atual da distância | Especificidade | `PEAK` por distância (5K/10K/meia/maratona) |
| **Intro fartlek** (sem kind, `EASY`) | 6–8×30 s “confortavelmente forte”/1–2 min fácil, RPE 7 | Transição segura | Iniciante após 4 semanas consistentes |

O alvo objetivo do bloco segue o tipo: contínuo em T, intervalado em I, fartlek/subidas/strides por RPE 8 e pace de prova pela previsão atual. O intervalado usa Z5 apenas como piso de FC (uma repetição de 3 min pode não estabilizar a FC); o contínuo mantém Z3–Z4. Sem calibração, o alvo é RPE, sem pace/FC inventados. O pace de prova usa a previsão atual (VDOT), nunca a meta; a meta é referência com gap explícito. Se a meta for >5% mais rápida que a previsão, o app diz que ela é ambiciosa e mantém o pace previsto; se estiver dentro de 5%, ela é referência alinhada; se for mais lenta, não desacelera a prescrição. Sem previsão recente (sem VDOT, calibração vencida ou origem não confiável), o `PEAK` usa RPE 8 e diz que não prescreve um pace não demonstrado. O golden `G-PER-06` congela o caso: 5K a 26 semanas no modo geral BUILD com "Intervalos"; bloco específico de 12 semanas; e `PEAK` a 2 semanas com "Pace de prova 5K" a 6:12/km (previsão 30:59) diante de uma meta de 29:00 (6% mais rápida, ambiciosa). A seleção rotaciona por `weekInPhase` e não repete o kind em semanas seguidas; `PEAK` nunca é cópia do `BUILD` (`R-PER-04`). O iniciante nunca recebe `QUALITY` estruturada (`R-PRESC-04`): strides desde a semana 1 e intro fartlek `EASY` após 4 semanas ≥80% — a dose é convenção de produto (`LIMITED`), sustentada por base majoritariamente fácil (`EV-TID-2021`, `EV-SEILER-2010`), maior incidência de lesão em novatos (17,8 vs 7,7/1000 h; `EV-INJURY-2015`) e literatura de HIIT majoritariamente recreacional, sem base para intervalado estruturado em novatos (`EV-HIIT-2016`, `EV-HIIT-2024`). Com acesso à esteira, a qualidade ganha dica de inclinação/velocidade sem virar um tipo separado (`R-PLAN-08`).

Aquecimento de 10 min + mobilidade nas sessões de qualidade. A tabela mostra o estímulo canônico; no plano, a duração total da qualidade é 25–45 min e o texto deriva o bloco dessa duração: 10 min de aquecimento; no contínuo, o bloco principal é o restante menos 5 min de desaquecimento (mínimo 10 min); nos intervalos, 3 min fortes com 2 min leves, de 3 a 5 repetições; no fartlek, 1 min forte/1 min fácil por RPE; nas colinas, 45 s de subida; no bloco de prova, o pace atual da distância — e o restante sempre em ritmo leve. A estrutura é ajustada à duração real (`fittedTo`) e nenhum texto promete mais trabalho do que cabe. Sessões curtas usam a dose menor. Qualidade nunca em dia de sono < 6 h.

No iniciante, a micro-dose de taper é **1 strides `EASY` ≤25 min**, com estrutura e sem `QUALITY`; se a agenda não tiver um dia seguro de 20–25 min, a sessão é omitida e a copy explica, em vez de inventar estímulo (ADR 0069). `R-PRESC-04` continua valendo.

### 8.5 Longão

- 25–30% do volume semanal é um **alvo de distribuição**, não um teto: em semanas pequenas o piso vence.
- Piso: 45 min para iniciante/intermediário e 60 min para avançado, sempre limitado pela disponibilidade do dia. Em deload/taper o piso cai para 30.
- O longão é a sessão mais longa (ou empatada com a mais longa) da semana; nunca fica abaixo do fácil mais longo.
- Abaixo do piso, a sessão é a mais longa que a agenda permite e recebe o título **“Corrida mais longa”**, com o limite explicado e sugestão de ajuste de disponibilidade.
- Iniciantes: 45–90 min quando a agenda permite; aumentar 5–10 min/semana. No plano, o
  teto é **+10 min/semana** sobre o último longão normal real/planejado, com piso de 45
  min e disponibilidade como teto rígido (`R-PLAN-03 v3`, ADR 0067). Semanas de
  deload/taper/recuperação não são referência de rampa; quando a agenda impede o
  aumento, o longão fica no teto disponível e a copy explica; quando o piso impede o
  corte, o piso vence e a copy nomeia a exceção.
- Z2, com opção de acelerar os últimos 10–20 min em Z3 no build.
- Não fazer longão no dia seguinte a qualidade.
- **Ponte pós-Começo (ADR 0087 §2.2/ADR 0090, implementada na T-38):** após a formatura, o longão sobe +5 min/semana por 4 semanas (30→35→40→45, partindo dos 25 min contínuos da semana 12/formatura antecipada), derivado deterministicamente de `graduatedOn` persistido no `StartToRunStore` e do `weekStart`: âncora na segunda-feira `nextOrSame` da formatura, base de 25 min nos dias restantes da semana civil da formatura no meio da semana e semanas 1..4 da ponte nas quatro segundas seguintes. Vale só para `BEGINNER` recém-formado em `NO_HISTORY` (manual-only ou sem referência forte utilizável) em semana não especial; com atividades importadas fortes utilizáveis vale a referência normal, sem ponte indevida, e legado `graduated=true` sem data não inventa ponte. O alvo da ponte é o piso/limite efetivo do longão (exceção escopada ao piso normal 45, ADR 0087 §2.2), a disponibilidade continua teto rígido, fácil 20 e strides/estrutura 25 são respeitados e, quando a agenda não comporta o alvo, a copy honesta nomeia o limite sem prometer 45 nem “Longão” de piso normal. Nas semanas de ponte em `NO_HISTORY` o teto inicial da T-37 continua valendo (ex.: 4×60 manual-only entrega 110 min com o longão da ponte evoluindo dentro do teto). Depois da semana 4 volta a regra normal do iniciante (piso 45 + +10 min/semana sobre o último longão normal real/planejado, ADR 0067); os longões da ponte contam como referência planejada no `LongRunReferenceResolver`.
- **Dose inicial (`R-PLAN-15`, ADR 0090/T-37):** sem histórico utilizável e fora de semana especial, o piso do longão segue 45/60 min, mas o volume semanal é limitado pelo teto inicial por experiência (110/160/200 min); em "semana mínima" declarada o piso pode fazer o longão passar de 30% do total — o piso vence a meta de distribuição, como já ocorre em semanas pequenas.

### 8.6 Taper

- Volume −45 a −55% sobre a média das **3 semanas completas elegíveis pré-taper**, com a mesma elegibilidade da base de volume do §8.3 (plano desde a segunda, semana normal, volume forte >0; deload/taper/recuperação ficam fora). Com menos de 3 semanas, o fallback é a **maior semana forte recente** e a copy nomeia o fallback; sem nenhuma semana, não há corte percentual inventado e o volume segue a agenda, com confiança reduzida (ADR 0066, `R-PLAN-05 v2`). A média do taper é uma referência própria: não substitui a base de progressão semanal do §8.3, que continua o maior volume forte recente.
- Última sessão intensa é 1 micro-dose ≤25 min, **preferencialmente** 7–10 dias antes da prova (5k/10k) ou 10–14 dias (meia/maratona), fora das 48 h finais e da véspera; sem dia seguro na janela preferencial, o fallback em outro dia seguro antes das 48 h finais é nomeado em copy (ADR 0088).
- No plano, a qualidade fora do corte de 10 dias (5k/10k) ou 14 dias (meia/maratona) é encurtada pelo fator de taper (`0,55`; `0,45` nos últimos 7 dias), com piso de 25 min; tipo e esforço mantidos. Dentro do corte e na semana civil da prova **não há `LONG` em nenhum dia** nem `QUALITY` longa/normal; a única sessão intensa é 1 micro-dose ≤25 min (`8×20s strides` ou `3×3min T leve + trote`), como última sessão intensa, preferencialmente 7–10 dias (5k/10k) ou 10–14 dias (meia/maratona) antes, nunca nas 48 h finais (dias `targetDate − 2` e `targetDate − 1`) nem na véspera/dia da prova. Nunca zero estímulo quando há agenda para o mínimo executável (`R-PLAN-05 v2`, `R-PLAN-10`, ADR 0088).
- Quando os pisos executáveis (fácil 20, qualidade/micro-dose 25, longão 30) somam mais que o alvo semanal de taper, o motor descarta dias opcionais de volume (`EASY` sem estrutura e `LONG`; nunca o micro-estímulo, a qualidade estrutural nem a recuperação pós-prova) até o total caber no alvo ou restar 1 estímulo. A copy “semana mínima” só é declarada quando o piso do estímulo obrigatório ainda excede o alvo, nomeando esse piso real; os fatores 0,55/0,45 e os pisos por sessão não mudam (ADR 0066 §2.2, emendado no §7; golden `G-TAPER-01` revisado).
- **Ativação 24–48 h vs shakeout (ADR 0088; decisão do usuário 0 em 19/12/2026):** ativação é qualquer estímulo forte/estruturado (`QUALITY` de qualquer tipo, inclusive micro-dose/`STRIDES_ONLY`, strides, subidas, pace de prova ou tiros) e é proibida nas 48 h finais antes da prova (dias `targetDate − 2` e `targetDate − 1`). O único treino permitido na véspera (`targetDate − 1`) é **no máximo 1 shakeout `EASY` de até 20 min**, rodagem leve sem estrutura, sem alvo de intensidade e sem contar como `QUALITY`; se a agenda não comportar o mínimo executável, o dia fica sem sessão.
- No iniciante, a micro-dose de taper é **1 strides `EASY` ≤25 min**, com estrutura e sem `QUALITY`; `R-PRESC-04` permanece. Se a agenda não tiver um dia seguro de 20–25 min na janela, a sessão é omitida e a copy explica a ausência, em vez de inventar estímulo (ADR 0069), respeitadas as 48 h finais e a véspera (ADR 0088). A omissão é a exceção `LIMITED` ao “nunca zero estímulo” quando o mínimo executável não cabe.
- Sem treino novo, sem tênis novo, sem dieta nova na semana da prova.

### 8.7 Recomendação diária conservadora

Antes da precedência abaixo, um dia **sem sessão planejada dentro da janela de
taper/semana da prova** é **descanso** (`R-PLAN-05`, `R-PLAN-10`, `R-PRESC-03`),
mesmo com disponibilidade: o plano semanal já carrega o volume reduzido. A copy
pode mencionar uma corrida leve curta como opção, mas o motor não a prescreve.

Precedência determinística do `WorkoutRecommender`:

1. Doença/lesão ou prontidão vermelha ⇒ **descanso** (`R-SAFE-01`, `R-READY-03`).
2. Dia sem disponibilidade explícita ⇒ **descanso** (`R-DATA-01`).
3. Sono < 6 h, prontidão âmbar ou `NO_QUALITY` ⇒ **fácil**, sem qualidade (`R-READY-03`, `R-READY-04`). Com sessão fácil planejada, a redução de duração no âmbar segue §7.2/§8.11: no piso de 20 min o dia fica `KEEP` com motivo e a copy nomeia o piso.
4. ACWR confiável > 1,5 ⇒ **fácil/reduzido no dia**, sem vetar a semana sozinho (`R-LOAD-03` v3, ADR 0046). ACWR em calibração não reduz nem veta.
5. Dia verde ⇒ **fácil em Z2**, com pace E e FC Z2 quando houver calibração (`R-ZONE-01`).
6. Sem LTHR/pace de limiar ⇒ fácil por RPE, confiança baixa (`R-CAL-02`).
7. Carga desconhecida (`INSUFFICIENT`) ou desatualizada (`STALE`) ⇒ **fácil**,
   sem aumento e com confiança reduzida (`R-DATA-01`, `EV-IMPELLIZZERI-2020`).
   O texto explica “dados de carga insuficientes/desatualizados”; nunca diz que
   o atleta descansou.

Sem disponibilidade configurada, usar 30 min como base e reduzir a confiança
(`R-DATA-01`). Nenhuma recomendação aumenta volume sem os guardrails do P1-05.

### 8.8 Plano semanal conservador

O `WeeklyPlanGenerator` distribui a disponibilidade do perfil em uma semana
segunda→domingo:

- Dias disponíveis viram sessões; sem disponibilidade, não há plano inventado.
- No máximo **2 qualidades** por semana; a segunda só com progressão e nunca consecutiva/adjacente ao longão.
- Adjacência entre semanas (`R-PLAN-02 v2`, ADR 0068): não há `QUALITY` no dia seguinte a um `LONG`, inclusive quando o longão é o domingo da semana anterior. Se a agenda não oferecer dia seguro, a semana fica sem qualidade e a copy explica, nomeando o longão anterior; é convenção `LIMITED` de produto, não uma violação científica já estabelecida. A direção inversa (longão no dia seguinte à qualidade) continua proibida dentro da semana; a extensão inversa entre semanas fica registrada como limitação.
- Oportunidade de qualidade estrutural: a semana agenda 1 qualidade quando o nível (não iniciante), a fase (sem taper/recovery/race) e a agenda (3+ dias com um dia seguro) permitem, sem olhar a prontidão ou a carga da segunda; a micro-dose de taper/race week (≤25 min) também é estrutural (`R-PER-03`, ADR 0044); no iniciante, a micro-dose é `EASY` e não conta como qualidade (ADR 0069).
- Rampa de entrada (ADR 0053, `R-COLD-01`): intermediário/avançado com VDOT recente com proveniência (≤56 dias, `PERFORMANCE` ou `TRAINING_ESTIMATE`) pode manter 1 qualidade curta (≤30 min) mesmo sem 8 dias de carga. Exige dia verde, check-in, sono ≥6h e sem recovery/taper/race; iniciante continua bloqueado (`R-PRESC-04`); volume segue mantido, sem +6%; confiança máxima `LOW`.
- O dia confirma a qualidade planejada via `QualityGate`: doença/lesão, prontidão vermelha, iniciante (`R-PRESC-04`), check-in ausente (`R-READY-06`), sono válido < 6 h, prontidão âmbar, recovery/taper/race, carga desatualizada ou insuficiente, monotonia 7d ≥ 2,0, strain em spike confiável ou ACWR confiável > 1,5 rebaixam para fácil, com motivo, valor que falhou e dica de desbloqueio (`R-PER-03`, `R-LOAD-03` v3, ADR 0044/0046). ACWR desconhecido, em calibração ou fora de faixa sozinho não veta; apenas mantém.
- A qualidade exige `LoadDataState.KNOWN`: pelo menos 8 dias com carga nos
  últimos 28 e última importação de atividades em até 14 dias. Sem cobertura
  ou com fonte velha, o plano não oferece treino forte, reduz a confiança e
  explica “dados de carga insuficientes” ou “desatualizados” (`R-DATA-01`,
  ADR 0026).
- Longão é o dia de maior disponibilidade (empate: sábado/domingo > sexta > o dia mais tarde na semana), com piso de 45/60 min (30 em deload/taper) e alvo de 25–30% como referência, não como teto. O piso vence em semanas pequenas; a disponibilidade continua sendo o teto rígido e o longão nunca fica abaixo do fácil mais longo. Abaixo do piso, o plano usa “Corrida mais longa” e explica o limite (`R-PLAN-03 v3`, ADR 0045/0067). No iniciante, o aumento é limitado a +10 min/semana sobre o último longão normal real/planejado; agenda e piso têm precedência declarada (ADR 0067).
- Preferência de dia (Opção A, `R-PLAN-12`): o atleta pode preferir 1 dia de longão e até 2 de treino forte entre os dias disponíveis. O motor tenta o dia preferido primeiro, mas só usa se ele já satisfizer disponibilidade, mínimo executável (30/25 min), piso/rampa do longão, máximo de 2 fortes, espaçamento e fases; senão usa o próximo dia seguro e explica (dia fora da agenda, minutos abaixo do mínimo, prova/véspera, recuperação, ao lado do longão ou dia já passado). A preferência não cria sessão, não muda a dose e não relaxa nenhum guarda; no iniciante, a trava `R-PRESC-04` prevalece e a preferência de forte fica guardada. A copy diz "como você escolheu" quando honra e nomeia o motivo + o dia real no fallback; dia já passado vale a partir da próxima.
- Fácil entre 20–60 min; qualidade entre 25–45 min ("Ritmo forte", "Intervalos", "Fartlek", "Colinas" ou "Pace de prova" conforme fase/nível/distância e rotação; `R-PER-04`). O iniciante recebe "Strides curtos" ou "Fácil com surtos" como `EASY` com estrutura, nunca `QUALITY` (`R-PER-02`, `R-PRESC-04`). O texto deriva aquecimento/bloco/desaquecimento da duração real e nunca descreve mais trabalho do que cabe.
- Taper encurta a qualidade fora do corte (10 dias para 5k/10k, 14 para meia/maratona) com piso de 25 min; dentro do corte e na semana civil da prova não há `LONG` em nenhum dia nem `QUALITY` longa/normal, e a única sessão intensa é 1 micro-dose ≤25 min como última sessão, preferencialmente 7–10 dias (5k/10k) ou 10–14 dias (meia/maratona) antes, nunca nas 48 h finais, com fallback nomeado em copy se a janela preferencial não tiver dia seguro; nunca zero estímulo quando há agenda para o mínimo executável (`R-PLAN-05 v2`, `R-PLAN-10`, ADR 0088). Na véspera, no máximo 1 shakeout `EASY` de até 20 min sem estrutura/qualidade; ativação 24–48 h proibida. No iniciante, a micro-dose é 1 strides `EASY` ≤25 min, sem `QUALITY`; sem dia seguro de 20–25 min, a sessão é omitida com copy (ADR 0069).
- Taper: 2 semanas antes (5k–meia) ou 3 (maratona), volume −45–55% sobre a média das 3 semanas pré-taper, com fallback nomeado quando o histórico é incompleto, e intensidade mantida em micro-dose (`R-PLAN-05 v2`, `EV-BOSQUET-2007`, `EV-MUJIKA-2003`, ADR 0066).
- Sem data de prova, não há taper: a meta de prova sem data não define quando reduzir o volume. O plano mantém o volume normal e diz isso explicitamente, sem inventar uma data (`R-PLAN-11`, BUG-08).
- Dose inicial sem histórico (`R-PLAN-15`, ADR 0090/T-37): quando não há referência forte utilizável nas últimas 4 semanas e a semana não é especial, o volume semanal é limitado ao teto inicial por experiência (110/160/200 min), via `fitToVolume` com pisos preservados e acelerações/estrutura protegidas em 25 min; pisos acima do teto viram "semana mínima" declarada nomeando teto e pisos, sem descartar dias. Com histórico forte, base demonstrada e gates de +6% mandam, sem o teto inicial por cima; a disponibilidade continua teto rígido nos dois casos.
- Ponte pós-Começo (`R-PLAN-03 v3`, ADR 0090/T-38): para `BEGINNER` recém-formado em `NO_HISTORY` em semana não especial, o longão segue a ponte derivada de `graduatedOn` (base 25 na semana civil da formatura no meio da semana; 30/35/40/45 nas semanas 1..4 após a âncora de segunda-feira), com o alvo da ponte como piso/limite efetivo, teto inicial da T-37 valendo por cima do volume semanal e copy honesta quando a agenda limita; `graduatedOn`/semana da ponte viajam `StartToRunStore` → Hoje/preview e contexto de replan (`WeeklyPlanInput`/`ReplanInput`, canonical/`inputsHash` do replan, sem mudar `PlanningFingerprint.VERSION`). Com referência forte utilizável não há ponte; após a semana 4 volta o +10 min/semana normal sobre o último longão normal real/planejado (os longões da ponte contam como planejados).
- Progressão: semana anterior ≥80% concluída + guardrails verdes libera a segunda qualidade; volume nunca ultrapassa a disponibilidade (ADR 0010).
- Deload a cada 4ª semana consecutiva de plano (−25% no volume, intensidade mantida; ADR 0011).
- Troca manual: só entre sessões planejadas futuras da mesma semana, trocando o conteúdo (tipo, título, duração, alvos, rationale, `qualityKind`, `planDecision` e estrutura executável) e mantendo data/status; a semana resultante não pode ter duas qualidades consecutivas nem qualidade no dia ou ao lado do longão, inclusive o longão de domingo da semana anterior (ADR 0013, `R-PLAN-02 v2`, `R-PLAN-03`).
- Replanejamento da semana vigente ([ADR 0028](adr/0028-versioned-plan-replanning.md), R-01): regenera apenas os dias estritamente futuros com o mesmo gerador, preserva hoje/passado e sessões `DONE`/`CLOSED` e valida a semana mesclada (máximo de 2 qualidades, um longão, espaçamento e disponibilidade). Sessões passadas `PLANNED` elegíveis são contadas como perdidas sem serem fechadas; o limiar de 2 é heurística de produto (A6), não limiar científico. A revisão não repõe carga nem adiciona treino forte além da intenção futura vigente e não cria `ruleId`/`evidenceId`: apenas reaplica o que o gerador emitiu.
- Confiança do plano é capturada quando a semana é montada e fica no máximo média; ela não muda durante a semana. Novos dados entram no plano seguinte. A UI explica isso em “Por que este plano?” e lista os dados usados e ausentes (`R-DATA-01`).

### 8.9 Calor e umidade

- Natal/RN: calor úmido quase o ano todo.
- A entrada original do MVP é **autorreportada** no check-in ("está muito calor?"); o clima automático via opt-in (P2-07/ADR 0079, implementado abaixo) só pré-preenche/entra sem check-in salvo — o autorreporte continua a autoridade.
- Ajuste de pace conservador (+3 a +8%) quando temperatura > 26 °C ou ponto de orvalho > 20 °C; usar FC e RPE como guia principal.
- O autorreporte usa o extremo conservador da faixa (**+3%**) e reduz a confiança em um nível. É uma **estimativa**, não uma lei (`R-PLAN-07`, `EV-ELY-2007`).
- O alvo de distância da sessão deriva do pace já ajustado pelo calor (arredondado a 0,1 km); sem pace, o treino fica em RPE e não ganha distância estimada (`R-PLAN-07`).
- **P2-07/ADR 0079 (P2-07a implementada; P2-07b B1–B4):** clima é contexto, não carga. Com opt-in, a previsão na janela do treino pode pré-preencher o autorreporte (P2-07a): só `HOT`, só com cache ≤ 6 h e só sem check-in salvo; a legenda nomeia a hora e a fonte, e o valor salvo/override do usuário vence. No motor (P2-07b), o `HeatSignal` resolve a precedência — autorreporte salvo vence, forecast `HOT` só entra sem check-in — e aplica o mesmo `R-PLAN-07`; `daily-prescription-v10` e hash só pela classe (`NONE`/`HOT`). A proveniência aplicada (fonte, hora, temperatura e ponto de orvalho) fica na prescrição; o override “vou correr na esteira” suprime só o ajuste outdoor da previsão, porque o clima da cidade não representa a esteira. Open-Meteo, cidade em centroide, sem GPS; sem WBGT calculado no v1. `EV-MANTZIOS-2022` reforça a direção/magnitude, mas a regra segue `LIMITED`.
- Preferir início da manhã; esteira é válida para qualidade no calor (`R-PLAN-08`).
- **Reforço genérico em `HOT` (T-43/P1-3, ramo decidido na T-41; somente copy/medida):** quando o calor efetivo é `HOT`, a rationale passa a nomear também medidas genéricas já existentes — "Prefira sombra ou o início do dia e beba água" (frase do Começo com calor, reusada no plano, no sem-plano e na caminhada do Começo sem plano) ao lado do ajuste vigente (**+3%** de pace sem mudar a FC ou RPE pelo esforço, FC/RPE como guia e esteira quando há acesso); o briefing "Se estiver difícil" ganha a mesma frase genérica somente quando a prescrição persistida carrega calor (`appliedHeat`/`R-PLAN-07`, nunca em descanso), e a caminhada de baixo impacto aceita em dia `HOT` (`R-PLAN-16`) declara "Caminhada sem ritmo prescrito: guie pelo esforço conversável", mantendo alvos só de esforço. A água segue a copy educativa estática do ADR 0029 (sem quantidade, eletrólito ou horário). Nenhum alvo muda além do `R-PLAN-07` vigente (pace/FC/zonas/distância/duração idênticos ao pré-reforço), sem percentual/WBGT novo, sem bump de motor/schema e sem nenhum contexto de peso/IMC/BSA (ADR 0087/M-11 reafirmado na T-41); precedência autorreporte > forecast, override de esteira (só suprime o forecast), pré-preenchimento do check-in e a caminhada do Começo por self-report `HOT` permanecem como estavam.
- Com acesso a esteira, a qualidade prescreve **um regime por vez** (`R-PLAN-08`, ADR 0085): com pace de limiar calibrado, velocidade de cinto da zona do bloco a inclinação declarada de 1% (zona T no contínuo, zona I no intervalado, ritmo da previsão no pace de prova); sem calibração — e nos blocos guiados por esforço (fartlek, subidas, strides) — RPE 8 com inclinação de 5–10%, sem km/h inventado. As subidas na esteira nomeiam a inclinação. Intervalado, fartlek e strides ganham a instrução de antecipar a troca de velocidade do cinto na recuperação; a micro-dose de strides do taper (≤25 min) fica em RPE, sem dica de velocidade (`R-PLAN-08`, `EV-DANIELS-2014`, `EV-JONES-1996`, `EV-MILLER-2019`, `EV-SHAHIDI-2026`, `EV-VANHOOREN-2020`).
- Hidratação e sinais de calor: orientação geral, não prescrição médica.

### 8.10 Prova

- Referência aritmética da meta (ADR 0032): pace médio, faixa ±3% e passagens por
  km derivados de `targetTimeSec`. É referência de leitura, não prescrição de
  treino nem garantia de resultado; a faixa é convenção de produto.
- Previsão por VDOT/Riegel (`R-RACE-03`, ADR 0036): com o VDOT calibrado
  (Tier A ou B), o app inverte a equação de Daniels para a distância-alvo (inclusive customizada de 1 a 42,2 km, ADR 0095). A faixa
  é ±3% para prova/TT e ±5% para estimativa por treinos. Riegel
  (`T2 = T1 · (D2/D1)^1,06`) entra apenas como checagem de faixa para 5 km–21,1 km e
  com performance de referência Tier A; maratona não é extrapolada de referência
  curta. Sem VDOT, calibração vencida (> 56 dias) ou origem desconhecida, não há
  número — o card diz por quê. É referência, nunca promessa, prescrição ou
  garantia; não entra em plano, taper, prescrição ou briefing.
- Plano de prova: negative split conservador ou even pace; nunca largar acima do pace alvo.
- Recuperação após prova concluída (`R-RACE-04`, [ADR 0037](adr/0037-post-race-recovery.md), revisto Ciclo 2 proposto):
  a janela é ancorada na data da prova e vale para 5k (3 dias), 10k (5), meia (10)
  e maratona (16). Dentro dela não há `QUALITY` nem longão; as sessões viram fácil
  curto com teto de 30 min (45 min nos dias 6–10 da meia; 60 min nos dias 8–16 da
  maratona). A frequência é mantida e a adesão conta normalmente. Sem progressão
  na primeira semana pós-janela. `CANCELLED`/`NO_SHOW` não iniciam janela.
  Retorno à carga exige check-in sem `ILLNESS_OR_INJURY`, sem dor ≥ 3/10 e sem
  prontidão vermelha; caso contrário estende +7d via sugestão `RACE_COMPLETED`.
  É heurística de produto (`LIMITED`); não é prescrição médica nem consenso
  científico.

### 8.11 Prescrição do dia e evidência de conclusão

O plano decide a **intenção** da semana; a `DailyPrescription` decide o **dia**. A
prescrição parte da sessão planejada e só pode manter ou reduzir:

- `KEEP` quando o dia está verde e a sessão planejada cabe nos guardrails, ou quando a redução pedida pela prontidão/sono/recuperação não tem efeito porque a sessão fácil já está no piso de 20 min — nesse caso a copy nomeia o piso e o motivo;
- `REDUCE` quando prontidão/carga/recuperação pedem menos duração e a duração prescrita efetivamente diminui (nunca no piso);
- `DOWNGRADE` quando qualidade/longão precisa virar fácil;
- `REST` em doença/lesão ou prontidão vermelha;
- `NO_PLAN` quando não há semana, com fácil conservador e confiança baixa.

Nenhuma decisão aumenta tipo, duração ou intensidade. Sem calibração, pace/FC ficam
`null` e o alvo é RPE. Calor desacelera o pace ou sobe o RPE, sem alongar a sessão.
As regras são `R-PRESC-01` (mantém o plano), `R-PRESC-02` (reduz, nunca aumenta),
`R-PRESC-03` (uma decisão por dia, a mesma em todas as telas) e `R-PRESC-04`
(iniciante não recebe qualidade no dia); a decisão é persistida e versionada
(`ADR 0023`).

`R-PRESC-04` é uma política conservadora de produto (D-6 v0.1), não uma alegação
fisiológica específica: quando o perfil vigente é `BEGINNER` e a sessão de hoje está
`PLANNED` com `QUALITY`, a prescrição faz `DOWNGRADE` para `EASY`. A guarda não cria
sessão, não altera o plano semanal persistido e não pede aceite. Ela não se aplica a
`DONE`/`CLOSED`: esses dias preservam a prescrição, a execução e o histórico já
persistidos, sem recálculo retrospectivo.

Conclusão não é clique (`ADR 0024`):

- `ACTIVITY` — corrida importada e vinculada; conta adesão e execução comprovada.
- `GUIDED` — contrato para a sessão guiada persistente (ciclo 3).
- `MANUAL` — “fiz sem registro”, exige duração > 0 e RPE 1–10; conta adesão com
  confiança baixa, mas **não** cria volume, carga, zonas, distância ou pace.
- `LEGACY_UNVERIFIED` — histórico anterior ao vínculo, preservado sem promoção a
  verdade; não libera progressão.

Descanso, doença e plano substituído encerram a sessão como `CLOSED` com motivo;
não contam como falha de adesão. Doença não impede registrar uma corrida real — ela
fica como treino livre, sem estímulo e sem crédito de progressão.

### 8.12 Graduação e treino extra

O nível controla volume, frequência e complexidade — nunca o direito ao estímulo
(`R-LVL-03`, ADR 0050; FR-404): o intermediário recebe intervalado, fartlek e
colinas sem precisar virar avançado. A graduação continua exigente e com aceite,
sem downgrade automático. O critério de longão usa a **duração real** de corridas
fortes (`StrongRun`), planejadas ou não: 60 min para `BEGINNER → INTERMEDIATE`,
90 min para `INTERMEDIATE → ADVANCED`. Os 3 esforços sustentados de 20–35 min
com FC da `R-LVL-01` contam como **dose em qualquer modalidade** (rua, esteira
ou sem modalidade declarada, decisão T-13): o filtro não lê pace, e a
restrição `OUTDOOR` é da estimativa de pace da calibração (`R-CAL-02`), não
deste critério — mesma lógica do longão real, que também conta qualquer
modalidade. A duração apenas planejada não basta, e
`LEGACY_UNVERIFIED` sem atividade não conta. As semanas fortes da graduação
continuam medidas pela adesão planejada (`strongCompletionRatio`): treino extra
não infla adesão. A rampa do longão planejado do iniciante (ADR 0067) não altera
o critério de longão real de 60/90 min da graduação.

## 9. Segurança e guardrails

### 9.1 Sinais de parada

- Dor no peito, palpitações, desmaio, falta de ar desproporcional.
- Dor óssea focal, dor que piora ao correr, inchaço, claudicação.
- Febre, infecção, tontura, náusea persistente.
- Em qualquer um: interromper, orientar avaliação médica, registrar no app.

### 9.2 Lesão

- Dor 3/10 ou mais, que altera a passada ou piora durante o treino ⇒ reduzir/cancelar.
- Dor matinal > 30 min ou que piora no dia seguinte ⇒ descanso e avaliação.
- O app não diagnostica; apenas ajusta carga e recomenda procurar profissional.

**`R-START-02` implementada (ADR 0091, T-40):** campos opcionais do check-in diário — `painLevel0to10: Int?` (dor em um ponto específico, distinta da dor muscular geral do Hooper), `gaitAltered: Boolean?` (passada alterada por causa da dor) e `painWorseNextDay: Boolean?` (piora no dia seguinte ao último treino) — todos `null` quando não respondidos, nunca 0/`false`; check-ins legados seguem válidos (schema v30 aditivo, `MIGRATION_29_30` sem backfill). Avaliador puro `PainTolerance` (`CLEAR`/`REDUCED`/`REST`) ortogonal à prontidão. Condutas determinísticas: focal ≥3/10 **isolada** ⇒ reduzir/rebaixar (sem qualidade, sem aumento de carga, Começo repete a semana; no piso do fácil, `KEEP` honesto nomeando o piso); **passada alterada ou piora no dia seguinte** (isoladas ou combinadas com a focal) ⇒ descanso no dia; combinações pelo nível mais restritivo; persistindo, orientar avaliação (`R-SAFE-01`). O novo sinal não entra no score de prontidão (§7.1) e o `soreness=5` isolado permanece só no Hooper. Sem diagnóstico, sem prescrever tratamento e sem campo de local anatômico. Integrações: `QualityGate` (`PAIN_TOLERANCE` após doença/vermelho), prescrição diária (`daily-prescription-v13`), bloqueio de crescimento sobre base demonstrada (`weekly-plan-v20`; `NO_HISTORY`, dose inicial e ponte intactos) e repetição no Começo.

**Problema recente relatado (`R-SAFE-04`, ADR 0093/T-44):** campo opcional do perfil (`recentRunningProblem: Boolean?`, schema v32; `null` = não respondido, nunca “sem problema”), perguntado como autorrelato dos últimos 3 meses (“interrompeu ou reduziu seus treinos?”), sem local, data, diagnóstico ou tratamento. É **ortogonal e sem gate**: quando relatado, apenas acrescenta uma frase de cautela à rationale da prescrição diária planejada não-descanso (em dia fácil/longo nomeando a caminhada de baixo impacto como opção, sem mudar a oferta de `R-PLAN-16`), citando `R-SAFE-04`/`EV-LINDMAN-2025` (`LIMITED`); dose, pace, FC, zonas, qualidade, confiança, hash diário e fingerprint ficam idênticos, e `null`/`false` reproduzem o comportamento anterior. Não soma ao score de prontidão nem à dor do dia (`R-START-02` segue a dona do sinal atual, com condutas próprias). Sem-plano, Começo e gerador semanal não leem o campo nesta fatia; leitura numérica futura exigiria ADR novo. Sem valor bruto no Coach.

### 9.3 Sono

- Adultos: 7–9 h (AASM/SRS).
- Média < 6,5 h por 3 noites ⇒ não aumentar volume; < 6 h ⇒ sem qualidade.
- Sono é tratado como **limitador de treino**, não como métrica de culpa.

**Sono plausível (`R-DATA-02`, HALSON/WALSH/WATSON, MODERATE):** cada sessão é atribuída à **data de acordar** cuja janela noturna local `[D−1 18:00, D 12:00]` ela sobrepõe e é **clipada a essa janela** antes da união — tempo fora dela não conta, e blocos pré/pós-meia-noite da mesma noite são uma noite só, não dois dias de calendário; sessão sem sobreposição com nenhuma janela (ex.: cochilo diurno no intervalo 12:00–18:00) é ignorada sem marcar suspeita. Só o tempo dentro da janela conta para a noite; sessões com gap ≤ 120 min são unidas sem contar o intervalo; blocos separados usam só o maior (noite fragmentada, sem soma); fora de 180–840 min a noite é `SUSPECT` e vira `null` (ausente), nunca `SHORT_SLEEP`. O diagnóstico de sync conta noites suspeitas/fragmentadas ("1 noite ignorada por dados implausíveis de sono"), sem valor bruto. As leituras de prontidão e da revisão semanal aplicam a mesma faixa (fora de 180–840 min = ausente) e a migração v28→v29 limpa o `sleepDurationMin` legado implausível para `NULL`. O adaptador do Health Connect 1.1.0 mapeia `SleepSessionRecord` por `start..end` e ignora `stages` (campo opcional com `AWAKE`/`AWAKE_IN_BED`/`OUT_OF_BED`): sem evidência da semântica do provedor em uso, o app não subtrai estágios acordado; se o provedor gravar uma sessão ampla de tempo na cama, o tempo acordado pode ser contado como sono — limitação documentada no §15 e no ADR 0049 §13 (T-29/F-06), não uma regra de subtração.

**Caso canônico (`G-DATA-02`, `fixtures/golden/sleep-nights/`):** 36 min → suspeita/`null`, prontidão 75 verde só com o subjetivo e qualidade mantida (`R-PER-03`); 6 h + cochilo 30 min → 360 min válidos (cochilo fora da janela), prontidão 60 âmbar e gate `LOW_READINESS`/`R-READY-03`; 5h30 → 330 min, `SHORT_SLEEP`, qualidade bloqueada (`R-READY-04`); fragmentada (4 h + gap 3 h) → maior bloco 240 min, `SHORT_SLEEP`, qualidade bloqueada.

### 9.4 Peso e impacto

- O app não prescreve emagrecimento nem dieta, nem prescreve ou rastreia força; no Coach Livre (ADR 0097) pode haver educação genérica relacionada à corrida, nunca prescrição personalizada ou diagnóstico.
- **Estado atual (20/12/2026, ADR 0090 + T-41 + T-42):** peso, altura, IMC e BSA não entram em nenhuma decisão de treino (`core/domain/src/main` não lê esses campos). O app **não implementa** progressão de volume diferenciada por IMC (não planejada) nem bicicleta/água como modalidade (Fase B com ADR próprio). A **caminhada de baixo impacto opcional está implementada** (`R-PLAN-16`, ADR 0092/T-42): oferta por dia no Hoje (sem contexto de massa, sem substituição automática, recusável sem penalidade) para trocar uma sessão prescrita fácil/longa fora do Começo por caminhada em ritmo leve na mesma duração — esteira inclinada se o usuário preferir, ou caminhada ao ar livre; esteira **correndo** continua sendo corrida (`R-MOD-01`, N-13). Os minutos aceitos não contam como corrida no volume de corrida (`StrongRun`/`strongMinutes` intactos) e são nomeados separadamente na revisão semanal, sem alegação de prevenção de lesão. **Baixo peso não é detectado (T-44):** o app não calcula IMC/BSA/composição nem pontua risco ósseo ou energético a partir de peso/altura; nenhuma conduta, alerta ou tom nasce de peso, e a perda de peso nunca é celebrada — a única copy é a linha estática junto de altura/peso no perfil (“ficam só no perfil… não celebra perda de peso e não prescreve dieta”), sem números nem metas. Preocupação persistente com peso ou energia é assunto para profissional de saúde, não diagnóstico do app (`R-SAFE-02`/`R-SAFE-03`); a nutrição segue só o encaminhamento já existente do briefing (ADR 0029).
- **Decisão do ADR 0087 (vigente e reafirmada na T-41 em 20/12/2026, M-11):** o IMC não é gate e não diferencia dose, roteamento, pace, FC, zonas ou calor; nenhum código usará IMC/BSA/peso em decisão. A conduta usa experiência/histórico (dose inicial T-37), ponte pós-Começo (T-38), dor/tolerância (T-40) e a fase Começo; a copy educativa vale para qualquer IMC e não libera nem bloqueia treino. O reforço de calor em `HOT` segue o mesmo ramo genérico (T-43, §8.9): copy/medida em `HOT` sem nenhum contexto de massa, sem mudar pace/FC/zonas. A evidência disponível é observacional e específica por lesão e não sustenta gate. Qualquer contexto de massa futuro só valeria com ADR novo/emenda aceita explicitamente, com limites escritos: `BodyMassContext` com `null` ausente (ausência nunca penaliza nem muda nada); escopo limitado por escrito (nunca pace/FC/zonas/carga por kg/BSA fino); bump avaliado de `PlanningFingerprint`/`DailyPrescriptionHash`; força `LIMITED` citando apenas evidências existentes (nenhum `EV-*`/DOI inventado); testes do que muda e do que não muda (60 vs 100 kg: zonas/pace/FC idênticos, diferença só onde o ADR permitir); revisão antiestigma/UX e de privacidade; implementação especificada em tarefa separada (T-41b, condicional) — nada implementado nesta sessão.

## 10. Explicabilidade

Toda recomendação contém:

```json
{
  "sessionType": "EASY",
  "reason": "Prontidão âmbar: sono 5h40 e HRV 0,6 SWC abaixo da baseline.",
  "rules": ["R-READY-03", "R-PLAN-03"],
  "evidence": ["EV-SAW-2016", "EV-PLEWS-2013"],
  "confidence": "MEDIUM",
  "dataUsed": ["sleep", "hrv", "load"],
  "missing": ["restingHr"]
}
```

A UI mostra um resumo no card e o detalhe em "Por que este treino?". O bottom sheet lista o rationale, as regras e evidências catalogadas (mantendo o ID bruto), a confiança e os dados usados/ausentes. **Motor determinístico é a única fonte de números/decisões de treino:** nenhum texto gerado por LLM altera carga, pace, plano ou prescrição. No **Coach Livre** (ADR 0097), o LLM local pode conversar, usar conhecimento geral e contas; **números pessoais** só podem vir de resultados de ferramentas read-only da mesma conversa, rastreados no “Dados usados”, com divergência reparada/suprimida — nunca exibida silenciosamente —, e os cards determinísticos continuam sendo a fonte de verdade. A conversa não é recomendação de treino nem substitui os cards/regras; escrita só pelos fluxos existentes com confirmação.

## 11. Validação

1. **Testes unitários** de fórmulas com casos calculados à mão.
2. **Testes de referência** contra implementações independentes (Python/R) para TRIMP, rTSS, CTL/ATL.
3. **Property-based tests**: monotonicidade, limites, ausência de NaN/negativos, planos que respeitam restrições.
4. **Golden scenarios**: perfil + atividades + métricas → saída esperada versionada.
5. **Regressão com dados reais sanitizados**: 4 FIT + 3 TCX do usuário 0; resumo, zonas e carga batem com o esperado.
6. **Auditoria de regras**: toda recomendação cita regra existente e evidência existente.
7. **Teste de confiança**: remover entradas e verificar que a confiança cai e a agressividade não aumenta.

## 12. Avaliação inicial do usuário 0 (dados reais)

**Dados:** 38 anos, 97 kg, 174 cm, FC repouso 58, 5 km em 30:59 (24/10/2026), FC média 181 / pico 187 na prova, LTHR estimada 180, VDOT ≈ 31.

**Leitura:**

- Zonas de FC: Z1 < 145; Z2 145–160; Z3 161–168; Z4 169–179; Z5 ≥ 180.
- As corridas de rua (6:32–6:53/km, FC média 168–171) estão em **Z4**, não em fácil.
- A prova (6:04/km, FC 181) foi o único esforço realmente forte.
- As sessões de esteira (9:35–9:54/km, FC 106–122) são Z1 — caminhada/slow jog, úteis como volume de baixo impacto.
- Pace fácil provisório: **7:40–8:30/km** (VDOT 31; confirmar com RPE e FC).
- Sono médio de 6 h é um limitador relevante.
- FC máxima informada (185) é incompatível com 31 min a 181 de média; usar LTHR e tratar maxHR como subestimada.

**Plano inicial (2 semanas de baseline):**

- 4 corridas/semana, 20–24 km, 80% em Z1–Z2.
- 2× fáceis de 4–5 km + 6×20 s strides.
- 1 longão de 6–8 km em Z2.
- 1 sessão opcional de esteira em Z1–Z2 (aproveitando a rotina de academia).
- **Sem intervalado estruturado** até completar o baseline e ter sono ≥ 6,5 h.
- Depois: 1 qualidade/semana (ex.: 5×3 min Z4 na esteira, 2 min trote), se verde.
- Recalibrar com TT de 30 min em 6–8 semanas ou nova prova.

**Por que não seguir o padrão atual?** Porque ele concentra quase todo o estímulo em Z4, sem base fácil, com sono curto e pouco tempo de corrida. O caminho de maior retorno é aumentar a base aeróbica em Z2, manter consistência e dosar qualidade — não correr mais forte todos os dias.

## 13. Registro de evidências

| ID | Referência | Força | Usado em |
|---|---|---|---|
| `EV-DANIELS-2014` | Daniels, J. *Daniels' Running Formula* (3rd ed.). Human Kinetics, 2014. | D | VDOT, paces E/M/T/I/R |
| `EV-ACSM-2018` | American College of Sports Medicine. *ACSM's Guidelines for Exercise Testing and Prescription* (10th ed.). Wolters Kluwer, 2018. | A | Fase Começo: 3–5 dias/semana, 20–60 min moderados, progressão inicial de +5–10 min/sessão a cada 1–2 semanas; "start low and go slow" (`R-START-01`; `R-PLAN-14` prevista para a Fase B, sem emissor ativo — ADR 0090) |
| `EV-RELPH-2023` | Relph, N. et al. “Couch-to-5k or Couch to Ouch to Couch!?” Who Takes Part in Beginner Runner Programmes in the UK and Is Non-Completion Linked to Musculoskeletal Injury? *Int J Environ Res Public Health* 20(17):6682, 2023. doi:10.3390/ijerph20176682 | C | Flexibilidade/repetição e educação de lesão na escada do Começo (`R-START-01`, `R-PER-02`); coorte observacional, 64,5% de desistência e 19% de lesão no programa modificado |
| `EV-OOMS-2013` | Ooms, L. et al. Effectiveness of Start to Run, a 6-week training program for novice runners, on increasing health-enhancing physical activity: a controlled study. *BMC Public Health* 13:697, 2013. doi:10.1186/1471-2458-13-697 | C | Estudo controlado de caminhada-corrida como formato viável e aderente no Começo (`R-START-01`) |
| `EV-BOK-2022` | Bok, D., Rakovac, M., Foster, C. An Examination and Critique of Subjective Methods to Determine Exercise Intensity: The Talk Test, Feeling Scale, and Rating of Perceived Exertion. *Sports Med* 52(9):2085–2109, 2022. doi:10.1007/s40279-022-01690-3 | B | Talk test como âncora primária do esforço conversável (`R-START-03`) |
| `EV-ABBISS-2008` | Abbiss, C. R., Laursen, P. B. Describing and understanding pacing strategies during athletic competition. *Sports Med* 38(3):239–252, 2008. doi:10.2165/00007256-200838030-00004 | B | Pacing, negative split, distribuição de esforço |
| `EV-PFITZINGER-2008` | Pfitzinger, P., Douglas, S. *Advanced Marathoning* (2nd ed.). Human Kinetics, 2008. | D | Longão, volume e progressão |
| `EV-FRIEL-2018` | Friel, J. *The Triathlete's Training Bible* (5th ed.). VeloPress, 2018. | D | Zonas por LTHR, teste de 30 min |
| `EV-SEILER-2010` | Seiler, S. What is best practice for training intensity and duration distribution in endurance athletes? *IJSPP* 5(3):276–291, 2010. doi:10.1123/ijspp.5.3.276 | A/B | Distribuição 80/20 |
| `EV-BANISTER-1991` | Banister, E. W. Modeling elite athletic performance. In *Physiological Testing of the High-Performance Athlete*, 1991. | D | TRIMP |
| `EV-MORTON-1990` | Morton, R. H., Fitz-Clarke, J. R., Banister, E. W. Modeling human performance in running. *J Appl Physiol* 69(3):1171–1177, 1990. doi:10.1152/jappl.1990.69.3.1171 | B | CTL/ATL/TSB |
| `EV-COGGAN-2010` | Coggan, A. R., Allen, H. *Training and Racing with a Power Meter* (2nd ed.). VeloPress, 2010. | D | TSS/rTSS, PMC |
| `EV-FOSTER-2001` | Foster, C. et al. A new approach to monitoring exercise training. *J Strength Cond Res* 15(1):109–115, 2001. doi:10.1519/00124278-200102000-00019 | B | sRPE, monotonia, strain |
| `EV-GABBETT-2016` | Gabbett, T. J. The training—injury prevention paradox: should athletes be training smarter and harder? *Br J Sports Med* 50(5):273–280, 2016. doi:10.1136/bjsports-2015-095788 | B | ACWR (com ressalvas) |
| `EV-IMPELLIZZERI-2020` | Impellizzeri, F. M. et al. What role do chronic workloads play in the acute to chronic workload ratio? Time to dismiss ACWR and its underlying theory. *Sports Med* 51(3):581–592, 2021 (online 2020). doi:10.1007/s40279-020-01378-6 | A | Limitações do ACWR |
| `EV-PLEWS-2013` | Plews, D. J. et al. Training adaptation and heart rate variability in elite endurance athletes: opening the door to effective monitoring. *Sports Med* 43(9):773–781, 2013. doi:10.1007/s40279-013-0071-8 | B | HRV, ln rMSSD, baseline |
| `EV-BUCHHEIT-2014` | Buchheit, M. Monitoring training status with HR measures: do all roads lead to Rome? *Front Physiol* 5:73, 2014. doi:10.3389/fphys.2014.00073 | A | HRV/RHR, interpretação |
| `EV-SAW-2016` | Saw, A. E., Main, L. C., Gastin, P. B. Monitoring the athlete training response: subjective self-reported measures trump commonly used objective measures: a systematic review. *Br J Sports Med* 50(5):281–291, 2016. doi:10.1136/bjsports-2015-094758 | A | Check-in subjetivo |
| `EV-HOOPER-1995` | Hooper, S. L., Mackinnon, L. T. Monitoring overtraining in athletes. *Sports Med* 20(5):321–327, 1995. | D | Hooper index |
| `EV-BOSQUET-2007` | Bosquet, L. et al. Effects of tapering on performance: a meta-analysis. *Med Sci Sports Exerc* 39(8):1358–1365, 2007. doi:10.1249/mss.0b013e31806010e0 | A | Taper |
| `EV-MUJIKA-2003` | Mujika, I., Padilla, S. Scientific bases for precompetition tapering strategies. *Med Sci Sports Exerc* 35(7):1182–1187, 2003. | A | Taper |
| `EV-RIEGEL-1981` | Riegel, P. S. Athletic records and human endurance. *American Scientist* 69(3):285–290, 1981. | C | Predição de prova |
| `EV-ELY-2007` | Ely, M. R. et al. Impact of weather on marathon-running performance. *Med Sci Sports Exerc* 39(3):487–493, 2007. | B | Ajuste por calor |
| `EV-MANTZIOS-2022` | Mantzios, K. et al. Effects of Weather Parameters on Endurance Running Performance: Discipline-specific Analysis of 1258 Races. *Med Sci Sports Exerc* 54(1):153–161, 2022. doi:10.1249/MSS.0000000000002769 | B | Direção/magnitude do calor; WBGT melhor que temperatura isolada |
| `EV-ACSM-2023` | Roberts, W. O. et al. ACSM Expert Consensus Statement on Exertional Heat Illness: Recognition, Management, and Return to Activity. *Curr Sports Med Rep* 22(4):134–149, 2023. doi:10.1249/JSR.0000000000001058 | A | Segurança/aclimatação ao calor; não prescreve pace |
| `EV-HALSON-2014` | Halson, S. L. Sleep in elite athletes and nutritional interventions to enhance sleep. *Sports Med* 44(Suppl 1):S13–S23, 2014. doi:10.1007/s40279-014-0147-0 | A | Sono e recuperação |
| `EV-WALSH-2021` | Walsh, N. P. et al. Sleep and the athlete: narrative review and 2021 expert consensus recommendations. *Br J Sports Med* 55(7):356–368, 2021. doi:10.1136/bjsports-2020-102025 | A | Sono |
| `EV-WATSON-2015` | Watson, N. F. et al. Recommended amount of sleep for a healthy adult: a joint consensus statement of the American Academy of Sleep Medicine and Sleep Research Society. *Sleep* 38(6):843–844, 2015. doi:10.5665/sleep.4716 | A | 7–9 h |
| `EV-SCHUBERT-2014` | Schubert, A. G., Kempf, J., Heiderscheit, B. C. Influence of stride frequency and length on running mechanics: a systematic review. *Sports Health* 6(3):210–217, 2014. doi:10.1177/1941738113508544 | A | Cadência individual |
| `EV-ISSURIN-2010` | Issurin, V. B. New horizons for the methodology and physiology of training periodization. *Sports Med* 40(3):189–206, 2010. | A | Periodização em blocos |
| `EV-TID-2021` | Síntese da literatura de distribuição de intensidade (polarizado/piramidal): maioria do volume (≥70%) em baixa intensidade; âncora em `EV-SEILER-2010` | B | Base fácil do catálogo (`R-PER-02`, `R-PER-04`) |
| `EV-INJURY-2015` | Videbæk, S. et al. Incidence of running-related injuries per 1000 h of running in different types of runners: a systematic review and meta-analysis. *Sports Med* 45(7):1017–1026, 2015. doi:10.1007/s40279-015-0333-8 | A | Trava de iniciante: 17,8 lesões/1000 h em novatos vs 7,7 em recreacionais (`R-PER-02`) |
| `EV-HIIT-2016` | Literatura de HIIT em corredores recreacionais: eficácia aeróbia demonstrada em amostras recreacionais; dados de lesão em novatos escassos | C | Intro fartlek por RPE no iniciante; sem intervalado estruturado (`R-PER-02`) |
| `EV-HIIT-2024` | Atualização da literatura de HIIT/TID com amostras recreacionais e competitivas: efeitos dependem do nível; sem base nova para prescrever intervalado estruturado a novatos | C | Trava de intervalado estruturado no iniciante (`R-PER-02`, `R-PRESC-04`) |
| `EV-BEATTIE-2014` | Beattie, K. et al. The effect of strength training on performance in endurance athletes. *Sports Med* 44(6):845–865, 2014. | A | Contexto de força (fora do escopo de prescrição) |
| `EV-ACSM-2007` | Sawka, M. N. et al. ACSM position stand: Exercise and fluid replacement. *Med Sci Sports Exerc* 39(2):377–390, 2007. doi:10.1249/mss.0b013e31802ca597 | A | Individualização da hidratação; risco de hiperhidratação (ADR 0029) |
| `EV-NATA-2017` | McDermott, B. P. et al. National Athletic Trainers' Association Position Statement: Fluid Replacement for the Physically Active. *J Athl Train* 52(9):877–895, 2017. doi:10.4085/1062-6050-52.9.02 | A | Hidratação individualizada (SOR A); não ganhar massa durante o exercício (ADR 0029) |
| `EV-THOMAS-2016` | Thomas, D. T., Erdman, K. A., Burke, L. M. Nutrition and Athletic Performance. *Med Sci Sports Exerc* 48(3):543–568, 2016. doi:10.1249/MSS.0000000000000852 | A | Sustenta apenas a recusa de prescrição alimentar; nenhuma dica deriva dela (ADR 0029) |
| `EV-JONES-1996` | Jones, A. M., Doust, J. H. A 1% treadmill grade most accurately reflects the energetic cost of outdoor running. *J Sports Sci* 14(4):321–327, 1996. PMID 8887211 | C | Origem da "regra do 1%": 9 homens treinados a 10,5–18,0 km/h; na borda lenta, 0% já bastava. Sustenta só a recusa de tratar 1% como identidade (`R-MOD-01`, `R-PLAN-08`) |
| `EV-MILLER-2019` | Miller, J. R. et al. Systematic review/meta-analysis: treadmill versus overground running. *Sports Med* 49:763–782, 2019. PMID 30847825 | A | 34 estudos, n=468: VO₂ submáximo comparável com ressalvas por velocidade; não sustenta fator único de conversão (`R-MOD-01`, `R-PLAN-08`) |
| `EV-SHAHIDI-2026` | Shahidi, S. H. et al. Overground running incurs a higher energetic cost than treadmill running at a 1% grade. *PLoS ONE* 21(8):e0355988, 2026. PMID 42607059 | C | n=12 treinados, pista de 400 m × esteira a 1% (8–15 km/h): rua mais cara mesmo a 1%, divergência crescendo perto do VT2 (`R-MOD-01`, `R-PLAN-08`) |
| `EV-VANHOOREN-2020` | Van Hooren, B. et al. Is motorized treadmill running biomechanically comparable to overground running? *Sports Med* 50:785–813, 2020. PMCID PMC7069922 | B | Revisão de 33 estudos (n=494): biomecânica largamente comparável; diferenças sagitais com GRADE baixo/muito baixo. Sustenta dose equivalente, não equivalência de pace (`R-MOD-01`) |
| `EV-LINDMAN-2025` | Lindman, I. et al. Runners with a high body mass index and previous running-related problems is a high-risk population for sustaining a new running-related injury: A 18-month cohort study. *Eur J Sport Sci* 25(1), 2025. doi:10.1002/ejsc.12206 | C | Coorte observacional de 18 meses (6.861 corredores): maior incidência acumulada de nova lesão no subgrupo com IMC >30 e problema prévio nos últimos 3 meses (71%) vs IMC 19–25 sem problema (43%). Usada em `R-SAFE-04` **só** pela direção “problema prévio relatado → cautela”; o braço de IMC e qualquer diferença entre subgrupos nunca são usados (ADR 0087/M-11) |

`EV-MANTZIOS-2022` e `EV-ACSM-2023` entram no catálogo para a P2-07 (ADR 0079). O motor só passa a citar `EV-MANTZIOS-2022` na P2-07b; a P2-07a não muda `evidenceIds` nem `ExplanationCatalog`.

**Estado de implementação (20/12/2026, T-40/ADR 0091):** `R-START-02` usa consenso clínico/§9.2 (sem `EV-*` próprio) e **está implementada** no motor e no `ExplanationCatalog` (schema v30, UI opcional no check-in, gates/volume/Começo), citando `EV-SAW-2016` existente. `R-PLAN-14` está prevista para a **Fase B**, sem emissor ativo, e foi **removida do `ExplanationCatalog` ativo na T-38** até existir emissor com RPE/talk test/ausência de dor reconciliados (T-39/T-40); nenhum plano a emite. Nenhuma evidência nova foi adicionada a este registro na T-36/T-38/T-39. Na T-42 (ADR 0092) também nenhuma: `R-PLAN-16` cita apenas `EV-ACSM-2018` e `EV-VANHOOREN-2020` existentes. Na T-44 (ADR 0093) entra `EV-LINDMAN-2025` (metadados conferidos no Crossref na sessão e registrados em `tools/evidence_metadata.json`), citada por `R-SAFE-04` só pela direção problema prévio → cautela, nunca pelo braço de IMC (M-11).

## 14. Catálogo de regras

| ID | Regra | Evidências | Força |
|---|---|---|---|
| `R-CAL-01` | Prova/TT ≤ 8 semanas define VDOT e LTHR (Tier A) | DANIELS, FRIEL | STRONG |
| `R-CAL-02` | Sem prova, ≥ 3 treinos com FC+pace permitem Tier B; senão Tier C. Tier B estima pace de limiar pelo melhor esforço sustentado de 20–35 min (VDOT derivado a 88%; LTHR só na janela 25–35 min), com confiança média e confirmação explícita. Só esforços com modalidade **OUTDOOR** contam: esteira e `UNKNOWN` ficam fora da calibração de pace de rua e da LTHR estimada na v1 (`R-MOD-01`); a tela informa quantos esforços foram excluídos por modalidade. Esforços ligados a sessão planejada estruturada (`QUALITY`/`LONG`, `planned_sessions.activityId`) também ficam fora do candidato sustentado e são contados na tela; pré-preenchimento de corrida ligada a `QUALITY`/`LONG` é sinalizado e exige a confirmação explícita de TT contínuo (T-27/F-03). Sem candidato elegível, Tier B segue sem números. LTHR informado manualmente no perfil permanece | DANIELS, FRIEL; ADR 0085 (`R-MOD-01`); ADR 0035 §9 | LIMITED |
| `R-CAL-03` | Nunca estimar FC máxima por 220−idade | FRIEL, BUCHHEIT | STRONG |
| `R-START-01` | Fase Começo: 3×/semana, 15–35 min, caminhada-corrida, esforço conversável; sem qualidade/longão/strides; 10–12 semanas (+ semana 0 opcional fora da conta); repete se <2/3; avança só por adesão, nunca por volume/elapsed | ACSM-2018, RELPH-2023, OOMS-2013, BOK-2022; ADR 0087 (exceção escopada ao §3) | LIMITED — exceção explícita só para duração easy |
| `R-START-02` | Dor ≥3/10, alteração da passada ou piora no dia seguinte: parar/reduzir; não correr por cima. **Implementada na T-40 (ADR 0091)** no motor/`ExplanationCatalog` (schema v30). Campos opcionais do check-in (`painLevel0to10`/`gaitAltered`/`painWorseNextDay` nullable; `soreness=5` isolado segue só no Hooper, reconciliação M-7); focal ≥3 isolada reduz/rebaixa (sem qualidade/aumento; `KEEP` honesto no piso), passada/piora descansam, Começo repete a semana; sinal ortogonal ao score de prontidão, lido por `QualityGate`, prescrição diária, volume semanal e Começo | Consenso; `R-SAFE-01`/§9.2 (`EV-SAW-2016` existente no código; sem `EV-*` novo) | STRONG (segurança) — implementada (`daily-prescription-v13`, `weekly-plan-v20`) |
| `R-START-03` | Fácil = “consigo conversar em frases completas”; se não, caminhar/desacelerar; RPE é secundário | BOK-2022 | MODERATE |
| `R-START-04` | Formatura após 25 min contínuos conversáveis, sem dor, ou 12 semanas; calibração/TT só depois | ACSM-2018, BOK-2022; ADR 0087 | LIMITED |
| `R-CAL-04` | Sem TT de 30 min antes da formatura do Começo; sem FC/pace, RPE/tempo continuam válidos | ACSM-2018, BOK-2022; ADR 0087 | LIMITED |
| `R-CAL-05` | Edição manual de LTHR/ritmo no perfil diverge da estimativa Tier B calculada por ≥ 5 bpm ou ≥ 10 s/km → confirmação explícita antes de salvar; salvar edição manual grava `vdotSource = MANUAL` + data local e limpa a referência Tier A; com ritmo presente, VDOT deriva da equação a 88%. `MANUAL` não gera previsão de prova nem conta como calibração Tier A/B/cold-start | DANIELS, FRIEL; ADR 0036 §11; ADR 0089 | LIMITED — tolerâncias e proveniência são convenção de produto |
| `R-PROFILE-01` | Ofertas de sincronia do perfil nunca gravam sozinhas: pico de FC em atividade importada acima de `maxHeartRateObserved` do perfil e média de FC de repouso dos últimos 7 dias (≥ 3 dias válidos) divergente ≥ 3 bpm do perfil geram proposta na tela de perfil; só confirmação explícita atualiza. Importação e Health Connect não alteram o perfil | `R-DATA-01`; FRIEL, BUCHHEIT; ADR 0089 | LIMITED — limiares de ruído são convenção de produto |
| `R-RACE-05` | Prova durante o Começo é meta de conclusão, sem previsão de tempo/pace e sem taper agressivo; criar prova é só data-alvo sem macro, e macro/taper/recuperação passam a valer na transição Começo→macro ao graduar | ADR 0087; convenção de produto | LIMITED |
| `R-PLAN-14` | **Fase B — não implementada/sem emissor ativo** (fora do `ExplanationCatalog` ativo desde a T-38; nenhum plano a emite; ADR 0090). Progressão por tempo no Começo/pós-Começo imediato: +6%, teto +10 min/semana, ≥80% adesão, RPE ≤6/talk test, sem dor; nunca libera qualidade; sem `objectiveDataState` como pré-requisito. Só volta ao catálogo com emissor implementado e testado numa tarefa/ADR própria (após T-39/T-40) | ACSM-2018, BOK-2022; ADR 0087 (mesma exceção escopada); ADR 0090 | LIMITED — Fase B, pendente de T-39/T-40 |
| `R-ZONE-01 v2` | Zonas de FC por LTHR; paces por VDOT (faixas calculadas como multiplicadores fixos sobre o pace de limiar — aproximação de Daniels, §5.2); no fácil/longo, FC/RPE é principal e pace é referência; na qualidade, pace do bloco é principal e FC é guarda-corpo | FRIEL, DANIELS | STRONG |
| `R-ZONE-02` | Distribuição medida em 3 zonas; alvo ~80/20 por tempo | SEILER | MODERATE |
| `R-ACT-01` | Comparar metades: ritmo constante/negative split é positivo; queda > 3% é sinal de fadiga | ABBISS, DANIELS | MODERATE |
| `R-ACT-02` | Deriva cardíaca: FC ≥ +5% com pace estável sugere fadiga/calor; não é diagnóstico | FRIEL | LIMITED |
| `R-LOAD-01` | Calcular TRIMP e rTSS separadamente; não somar | BANISTER, COGGAN | STRONG |
| `R-LOAD-02` | CTL 42d / ATL 7d / TSB; exibir tendência, não rótulo | MORTON, COGGAN | MODERATE |
| `R-LOAD-03` | ACWR é flag soft, nunca meta nem veto semanal: confiável >1,5 reduz o dia; qualidade exige carga objetiva + monotonia 7d <2,0 + strain sem spike confiável + ACWR confiável ≤1,5; progressão exige adicionalmente ACWR confiável em 0,8–1,3; janela incompleta é “em calibração” e não decide (golden `G-LOAD-03`) | GABBETT, IMPELLIZZERI, FOSTER; ADR 0046 | LIMITED |
| `R-LOAD-04` | sRPE (`RPE × min`) preenche o dia sem FC/pace; subjetiva: conserva, nunca libera aumento | FOSTER | LIMITED |
| `R-READY-01` | Prontidão combina subjetivo, sono, HRV e RHR com pesos renormalizados | SAW, PLEWS, BUCHHEIT | MODERATE |
| `R-READY-02` | Sem HRV/RHR, confiança cai; ausência não é recuperação ruim | BUCHHEIT, SAW | STRONG |
| `R-READY-03` | Vermelho suspende qualidade; âmbar reduz 10–20% quando há espaço acima do piso; no piso de 20 min do fácil a duração é mantida (`KEEP` com motivo e copy nomeia o piso, nunca `REDUCE` sem redução efetiva) | SAW, HALSON | MODERATE |
| `R-READY-04` | Sono <6 h ⇒ sem qualidade; <6,5 h por 3 dias ⇒ sem aumento de volume | WALSH, WATSON | STRONG |
| `R-READY-05` | RHR +7 bpm por 2 dias ⇒ no mínimo âmbar | BUCHHEIT | MODERATE |
| `R-READY-06` | Sem check-in subjetivo, o treino forte não é liberado (verde parcial não basta); 3/3/3/3 não é default; check-in tardio antes do `DONE` pode restaurar a qualidade planejada em nova versão (golden `G-READY-05`) | SAW, BUCHHEIT | LIMITED — convenção de produto |
| `R-PLAN-01 v2` | Volume semanal cresce no máximo 6% (faixa 5–8%) sobre o maior volume real forte (`strongMinutes`, planejado ou extra) nas últimas 4 semanas, e só com a semana anterior ≥ 80% de adesão planejada, prontidão verde, carga objetiva conhecida + monotonia <2,0 + strain sem spike confiável + ACWR confiável em 0,8–1,3; ACWR em calibração ou fora de faixa apenas mantém. A disponibilidade é o teto. Semana fraca mantém, não reduz. O plano declara o crédito do extra (`G-VOL-02`); `LEGACY_UNVERIFIED` sem atividade não entra na base | SEILER, GABBETT, FOSTER; ADR 0038; ADR 0046; ADR 0050; `R-LOAD-03` v3 | MODERATE |
| `R-PLAN-02 v2` | Máx. 2 qualidades/semana; nunca consecutivas; nunca no dia seguinte a um longão, inclusive o longão de domingo da semana anterior; sem dia seguro, a qualidade é omitida com copy | SEILER, DANIELS; ADR 0068 | MODERATE (adjacência entre semanas: LIMITED — convenção de produto) |
| `R-PLAN-03 v3` | Longão é a sessão mais longa; piso 45/60 (30 em deload/taper), alvo 25–30% sem virar teto, disponibilidade como teto rígido; iniciante sobe no máximo +10 min/semana sobre o último longão normal real/planejado; após a formatura do Começo, a ponte sobe +5 min/semana por 4 semanas (25→30→35→40→45) antes de voltar ao +10 — **ponte implementada no gerador na T-38 (ADR 0090)**: derivada de `graduatedOn` + `weekStart` (âncora na segunda-feira `nextOrSame`; base 25 na semana civil da formatura no meio da semana), só para `BEGINNER` recém-formado em `NO_HISTORY` em semana não especial, com o alvo da ponte como piso/limite efetivo (exceção escopada ao piso 45), agenda como teto rígido com copy honesta quando limita, teto inicial da T-37 por cima do volume, legado sem data sem ponte e longões da ponte como referência planejada após a semana 4; abaixo do piso efetivo, “Corrida mais longa” e ajuste de agenda | PFITZINGER, DANIELS; ADR 0045/0067/0087/0090 | MODERATE (piso/rampa/ponte: LIMITED — convenção de produto) |
| `R-PLAN-04` | Deload a cada 4ª semana (−20 a −30%) | ISSURIN | MODERATE |
| `R-PLAN-04 v2` | Deload a cada 4ª semana de carga demonstrada, derivado de `recentWeeks` reais; taper/recuperação prevalecem | ISSURIN; ADR 0041 | MODERATE |
| `R-PLAN-05 v2` | Taper 2 semanas (5k–meia) / 3 (maratona), volume −45–55% sobre a média das 3 semanas completas pré-taper, com fallback nomeado para a maior semana forte recente e sem percentual inventado sem histórico; quando os pisos excedem o alvo semanal, descarta dias opcionais de volume (`EASY` sem estrutura/`LONG`) até caber no alvo ou restar 1 estímulo, declarando semana mínima só se o piso do estímulo exceder o alvo; intensidade mantida em 1 micro-dose ≤25 min como última sessão intensa, preferencialmente 7–10 dias (5k/10k) ou 10–14 dias (meia/maratona) antes, nunca nas 48 h finais, com fallback nomeado em copy se a janela preferencial não tiver dia seguro; sem `LONG` na semana civil da prova nem dentro do corte; na véspera só shakeout `EASY` de até 20 min sem estrutura/qualidade, ativação 24–48 h proibida; no iniciante, 1 strides `EASY` ≤25 min, sem `QUALITY`, ou omissão honesta se a agenda não couber; qualidade fora do corte encurtada com piso 25 min | BOSQUET, MUJIKA; ADR 0066/0069/0088 | STRONG (baseline/fallback, janela e strides do iniciante: LIMITED — convenção de produto) |
| `R-PLAN-06` | 80% do tempo em Z1–Z2; qualidade doseada | SEILER | MODERATE |
| `R-PLAN-07` | Ajuste por calor +3–8%, subordinado a FC/RPE; na P2-07a a previsão só pré-preenche o autorreporte; na P2-07b B1–B6 o `HeatSignal` entra com fonte/proveniência, `daily-prescription-v10`, precedência do autorreporte e override de esteira; `distanceKm` derivada do pace ajustado (0,1 km) e `null` sem pace (RPE); na T-43 a copy em `HOT` foi reforçada com medidas genéricas (sombra/início do dia/água estática do ADR 0029) nomeando o ajuste vigente, sem número novo, sem contexto de massa e sem bump de motor/schema | ELY (MANTZIOS como reforço na P2-07b) | LIMITED |
| `R-PLAN-08` | Esteira é modalidade válida para qualidade, inclusive no calor. Um regime por vez: com pace de limiar calibrado, velocidade de cinto da zona do bloco (T no contínuo, I no intervalado, pace da previsão no race-pace) a inclinação declarada de 1%; sem calibração, RPE 8 com inclinação de 5–10%, sem km/h. Nunca misturar os dois regimes; `HILLS` nomeia a inclinação; micro-dose de strides ≤25 min fica em RPE, sem km/h. Sem fator de conversão (`R-MOD-01`) | ELY, DANIELS, JONES, MILLER, SHAHIDI, VANHOOREN | LIMITED |
| `R-MOD-01` | Dose conta igual; medição de pace não mistura. Volume (minutos/distância), adesão, cobertura de carga e TRIMP por FC somam rua e esteira; pace de esteira não calibra pace de rua, não disputa recorde de pace de rua e não é julgado contra faixa de pace outdoor sem modalidade declarada. Nenhum fator de conversão (nem "1% = rua", nem offset em s/km) é aplicado. Só restringe; nunca libera aumento de carga | JONES, MILLER, SHAHIDI, VANHOOREN; ADR 0085 | LIMITED |
| `R-PLAN-09` | Mudança de inputs de plano (perfil/fuso/objetivo) gera revisão **sugerida** do futuro, nunca automática; proveniência e checkpoint separados | ADR 0031; ADR 0028 | STRONG como regra de produto/arquitetura |
| `R-PLAN-10` | Corte conservador de 10 dias (classe 5K/10K) ou 14 dias (classe meia/maratona; custom arredonda para cima, ADR 0095) + semana civil da prova sem `LONG` em nenhum dia e sem `QUALITY` longa/normal; dentro do corte/semana só 1 micro-dose ≤25 min como última sessão intensa, preferencialmente 7–10 dias (5K/10K) ou 10–14 dias (meia/maratona) antes, nunca nas 48 h finais, com fallback nomeado em copy se a janela preferencial não tiver dia seguro; nunca zero estímulo; na véspera só shakeout `EASY` de até 20 min sem estrutura/qualidade; ativação 24–48 h proibida | ADR 0030 (emendado), ADR 0088; BOSQUET/MUJIKA só como princípio geral de taper | LIMITED — convenção conservadora de produto, não consenso científico |
| `R-PLAN-11` | Meta de prova sem data não agenda redução de volume: o plano mantém o volume normal e declara a ausência da data na UI, sem inventar uma data | BUG-08; `R-DATA-01` (dado ausente é ausente) | LIMITED — regra de transparência de produto, sem alegação fisiológica |
| `R-PLAN-12` | Preferência de dia é soft: longão tenta o dia preferido e forte tenta até 2 dias preferidos, só entre dias que já satisfazem disponibilidade, mínimos (30/25 min), piso/rampa, máximo de 2 fortes, espaçamento e fases; fallback usa o próximo dia seguro e explica; nunca cria sessão, muda dose ou relaxa guarda | ADR 0082; `R-PLAN-02`/`R-PLAN-03` como guardas | LIMITED — convenção de produto, sem alegação fisiológica |
| `R-PLAN-16` | Alternativa opcional de baixo impacto por dia: com aceite explícito do usuário no Hoje, uma sessão prescrita fácil/longa `PLANNED` fora do Começo vira caminhada em ritmo leve (`EASY`, bloco único `WALK`, alvos só RPE 3 conversável) na **mesma duração já prescrita** — reduções de prontidão/dor/calor valem antes e não são devolvidas; nunca em descanso/qualidade/sem plano/Começo/dia encerrado, nunca automática e recusável sem penalidade (desfazer antes de concluir volta ao prescrito). Os minutos executados ficam fora de `StrongRun`/`strongMinutes` (marcador `lowImpact` na execução, schema v31) e são nomeados separadamente na revisão semanal; esteira correndo continua corrida (`R-MOD-01`). Sem alegação de prevenção de lesão; sem peso/IMC | ACSM-2018 (`EV-ACSM-2018`), VANHOOREN-2020 (`EV-VANHOOREN-2020`); ADR 0092 | LIMITED — convenção de produto, calibrável no piloto |
| `R-PLAN-15` | Dose inicial sem histórico: com `NO_HISTORY` (sem referência forte utilizável) e semana não especial (deload/taper/prova/recuperação mantêm precedência), o volume semanal é limitado ao teto por experiência (BEGINNER 110, INTERMEDIATE 160, ADVANCED 200 min/semana), sempre `min` com a disponibilidade rígida, via `fitToVolume` preservando os pisos (longão 45/60, fácil 20, sessão forte 25, acelerações/estrutura fácil 25); se os pisos excederem o teto, semana mínima declarada acima do teto nomeando teto e pisos, sem descartar dias; com histórico forte valem base demonstrada e gates de +6% sem o teto por cima; confiança `LOW` em `NO_HISTORY`; sem peso/altura/IMC em nenhuma decisão | ACSM-2018 (`EV-ACSM-2018`), INJURY-2015 (`EV-INJURY-2015`), RELPH-2023 (`EV-RELPH-2023`); ADR 0090 | LIMITED — convenção de produto, calibrável no piloto |
| `R-PLAN-17` | Seed do histórico importado (ADR 0103): sem referência planejada utilizável e fora de semana especial, ≥2 semanas importadas elegíveis nas últimas 4 (≥2 sessões fortes e ≥60 min cada; a mais recente a ≤14 dias) mantêm a maior semana elegível como base semanal, capada pela disponibilidade, sem crescimento e com confiança `LOW`; sem elegibilidade vale a dose inicial `R-PLAN-15`; plano utilizável tem precedência; semana importada não é semana de mesociclo/taper/adesão e `BEGINNER` segue sem `QUALITY` | GABBETT-2016 (`EV-GABBETT-2016`), SEILER-2010 (`EV-SEILER-2010`); ADR 0038/0050/0090 | LIMITED — convenção de produto, calibrável no piloto |
| `R-PER-01` | Blocos de preparação pela classe de distância (ADR 0095): com prova, blocos até o `PEAK` (5K 12 semanas a partir de 9 semanas; 10K 8; meia 12; maratona 16; custom arredonda para cima); entrada tardia de 5K mantém a tabela curta com `BASE` curta; sem prova ou prova distante, modo geral com oportunidade semanal de qualidade | ISSURIN | MODERATE |
| `R-PER-02` | Sessões por fase e nível, com trava de iniciante: intermediário/avançado recebem os estímulos do catálogo; iniciante recebe strides + intro fartlek `EASY`, sem `QUALITY` estruturada; **na fase Começo não recebe strides nem intro fartlek** (ADR 0087); após a formatura, volta à regra atual | DANIELS, SEILER, TID-2021, INJURY-2015, HIIT-2016, HIIT-2024; ADR 0087 | MODERATE (trava e dose do iniciante: LIMITED — convenção de produto) |
| `R-PER-03` | Oportunidade de qualidade é estrutural; o dia confirma com prontidão/carga; a primeira oportunidade não depende da prontidão da segunda | DANIELS, SEILER; ADR 0023/0044 | LIMITED — convenção de produto |
| `R-COLD-01` | Rampa de entrada: intermediário/avançado com VDOT recente com proveniência (≤56d) mantém 1 qualidade ≤30min sem 8 dias de carga; exige verde + check-in + sono ≥6h, sem recovery/taper/race; iniciante bloqueado; sem progressão; confiança LOW | DANIELS, SEILER; ADR 0053 | LIMITED — convenção de produto |
| `R-PER-04` | Catálogo de qualidade por fase, nível e distância, com `PEAK` específico da prova (pace da previsão atual, nunca a meta; gap explícito; meta >5% mais rápida é ambiciosa e não vira pace; sem previsão recente, RPE 8) e rotação determinística que não repete o estímulo em semanas seguidas | DANIELS, SEILER, FOSTER, TID-2021 | MODERATE |
| `R-RACE-01` | Corrida importada não vinculada na mesma data, evento `PLANNED` e distância entre 90% e 110%: candidata **outdoor** conclui a prova sozinha (ADR 0032, com undo/recusa); candidata de **esteira ou `UNKNOWN`** nunca auto-conclui — vira oferta explícita e só conclui com aceite do usuário (`completionSource = USER`), registrando a recusa como hoje; múltiplas candidatas exigem escolha | ADR 0032; ADR 0085; convenção de produto | LIMITED — não é alegação fisiológica |
| `R-RACE-02` | Pace médio, faixa ±3% e passagens por km derivados aritmeticamente de `targetTimeSec`; sem meta, nada é inventado | ADR 0032; aritmética declarada | LIMITED — referência, não prescrição |
| `R-RACE-03` | Tempo de prova previsto pelo VDOT calibrado (inversão de Daniels) para 1–42,2 km (ADR 0095), com faixa ±3% (prova/TT) ou ±5% (treinos) e Riegel apenas como checagem 5 km–21,1 km; sem VDOT/calibração recente, sem número | DANIELS, RIEGEL; ADR 0036 | LIMITED — referência, nunca promessa |
| `R-RACE-04` | Após prova concluída, janela pela classe de distância (5k 3, 10k 5, meia 10, maratona 16 dias; custom arredonda para cima, ADR 0095) sem treino forte e sem longão, com sessões fáceis de até 30 min (45 nos dias 6–10 da meia; 60 nos dias 8–16 da maratona); retorno exige check-in sem dor e sem prontidão vermelha; sem progressão na semana seguinte; `CANCELLED`/`NO_SHOW` não iniciam | ADR 0037 revisto Ciclo 2 proposto; heurística de produto derivada de `SPORTS_SCIENCE` §8.10 | LIMITED — convenção conservadora de produto, sem alegação fisiológica |
| `R-LVL-01` | `BEGINNER → INTERMEDIATE` só com 4/6 semanas ≥80% forte + 3 esforços 20–35 min + calibração válida + sem doença + longão **real** 60 min (planejado ou não; duração planejada não basta); sugestão com aceite, nunca automática. Esforços contam como dose em qualquer modalidade (rua, esteira, `UNKNOWN` — `R-MOD-01`, decisão T-13); só a estimativa de pace/LTHR da calibração é `OUTDOOR` (`R-CAL-02`, critério separado) | DANIELS, FRIEL, SEILER; ADR 0042 (domínio); ADR 0050; `R-MOD-01` | LIMITED — convenção de produto |
| `R-LVL-02` | `INTERMEDIATE → ADVANCED` exige `R-LVL-01` + CTL estável 4 sem + longão **real** 90 min + prova/TT + monotonia <2,0; sugestão com aceite | DANIELS, SEILER, FOSTER; ADR 0042 (domínio); ADR 0050 | LIMITED — convenção de produto |
| `R-LVL-03` | Nível controla volume/frequência/complexidade, não o direito ao estímulo; longão real conta para a graduação (60/90 via `StrongRun`, planejado ou não; duração planejada não basta; `LEGACY` sem atividade não conta); semanas fortes continuam medidas pela adesão planejada | DANIELS, FRIEL, SEILER; ADR 0042 (graduação); ADR 0050 | LIMITED — convenção de produto |
| `R-FEEDBACK-01` | Comparação planejado × executado é descritiva: usa o alvo prescrito do dia, tolera 10% em duração/distância e 1 ponto de RPE, mostra dado ausente como ausente e não julga qualidade nem prescreve; treino livre não inventa alvo | ADR 0033; DANIELS, FRIEL | STRONG como política de produto/copy |
| `R-FEEDBACK-02` | Nota de aderência em estrelas (1–5) derivada em leitura da comparação do dia: dimensões volume/intensidade-alvo/esforço percebido/estabilidade de ritmo com pesos renormalizados sobre o medido (ausente = não medido, nunca 0), bandas de volume de 90–110%/75–120% e tetos de honestidade (alvo prescrito não medido ou intervalado por agregado máx. 4★; intensidade acima do alvo em fácil/longo máx. 3★; volume >120% com intensidade acima máx. 2★); sem nota em treino livre, evidência manual declarada (execução guiada é elegível — só duração/RPE medidos, com os tetos de honestidade aplicados), execução não concluída ou menos de 2 dimensões; nunca qualidade fisiológica/desempenho, sem culpa/streak, nunca alimenta carga/plano e nada é persistido | ADR 0111; ADR 0033; DANIELS, FRIEL (faixas herdadas de `R-FEEDBACK-01`); ABBISS só quando entra a estabilidade de ritmo (`R-ACT-01`) | LIMITED — convenção de produto sobre as tolerâncias do ADR 0033, sem alegação fisiológica nova |
| `R-REVIEW-01` | A revisão semanal consolida adesão, volume, intensidade, prontidão e sono a partir de valores já calculados; reporta no máximo 3 observações determinísticas que citam regra/evidência, com dado ausente como ausente, sem LLM, sem nota, streak ou prescrição | ADR 0034; política de produto | STRONG como política de produto/copy |
| `R-TRENDS-01` | Comparação de períodos é descritiva: dois meses do calendário com A como base mais antiga e B como comparado mais recente; mês em andamento só até hoje, taxas por semana pela janela observável (desde a primeira corrida registrada quando dentro do período) e suprimidas com <14 dias observáveis em janela parcial/de estreia; sem percentual de total bruto quando qualquer lado é parcial; distância com cobertura incompleta é rotulada `n de total` e não gera delta; corridas de rua e esteira contam no volume, ritmo/FC/economia por modalidade (`R-MOD-01`), e FC/ritmo/economia só são comparáveis — nas tabelas e nos pontos dos gráficos, com os valores preservados nas tabelas/descrições — com ≥3 corridas contribuintes em cada lado (`R-ZONE-02`); médias simples por corrida, sem ponderação por duração; `UNKNOWN` fora de rua/esteira com nota; dado ausente é `null`, nunca zero; sem nota, streak, prescrição ou LLM | ADR 0098 (emenda 25/12/2026); `R-MOD-01`; `R-ZONE-02`; política de produto | STRONG como política de produto/copy |
| `R-SAFE-01` | Sinais de alerta interrompem o treino e recomendam avaliação | Consenso clínico | STRONG |
| `R-SAFE-02` | Sem diagnóstico; app não é dispositivo médico | Regulatório | STRONG |
| `R-SAFE-03` | Sem prescrição personalizada de peso/nutrição; no briefing, a única exceção é a copy educativa estática de hidratação do ADR 0029 (sem números). No Coach Livre (ADR 0097), é permitida educação genérica de hidratação/nutrição ligada à corrida, sem quantidade/eletrólito/suplemento/horário individual, sem diagnóstico e sem alterar decisão do motor | Escopo; ADR 0029; ADR 0097 | STRONG |
| `R-SAFE-04` | Problema/lesão de corrida relatado nos últimos 3 meses (`recentRunningProblem`, perfil opcional nullable, schema v32): só contexto/copy de cautela na prescrição diária planejada não-descanso — sem mudar dose, pace, FC, zonas, qualidade, confiança, hash diário ou fingerprint, sem gate e sem somar ao score (`null`/`false` = comportamento atual idêntico); em dia fácil/longo, nomeia a caminhada de baixo impacto como opção sem mudar a oferta de `R-PLAN-16`. Sem-plano/Começo/semanal fora desta fatia; sem diagnóstico/local/data e sem valor bruto no Coach | LINDMAN-2025 (só a direção problema prévio; braço IMC nunca usado — ADR 0087/M-11) | LIMITED |
| `R-EXPL-01` | Toda recomendação cita regra + evidência + confiança | Produto | STRONG |
| `R-DATA-01` | Dado ausente não preenche valor neutro silencioso; cobertura/frescor de carga são declaradas | Produto | STRONG |
| `R-DATA-02` | Sono implausível (<3 h ou sessão parcial) é ausente (`null`), não curto; noite válida <6 h bloqueia qualidade (golden `G-DATA-02`); leituras de prontidão/revisão e migração v29 tratam fora de 180–840 min como ausente; o adaptador Health Connect 1.1.0 conta `start..end` e não subtrai `stages` (campo opcional; semântica do provedor não confirmada no backup — limitação documentada, T-29/F-06) | HALSON, WALSH, WATSON | MODERATE |
| `R-PRESC-01` | A prescrição do dia parte da sessão planejada e a mantém quando os guardrails permitem | ADR 0023; R-PLAN/R-READY | MODERATE |
| `R-PRESC-02` | Ajuste do dia só reduz (duração/tipo/intensidade) com os mesmos inputs; `REDUCE` exige duração efetivamente menor (no piso de 20 min do fácil o dia fica `KEEP` com motivo e copy nomeia o piso); com inputs novos (check-in, sono, carga) antes do `DONE`, a qualidade planejada pode ser restaurada em nova versão, sem reescrever o histórico | ADR 0023/0044; R-READY/R-DATA | STRONG |
| `R-PRESC-03` | Uma decisão por dia, versionada e a mesma em todas as telas | ADR 0023; Produto | STRONG |
| `R-PRESC-04` | Iniciante com sessão de hoje `PLANNED` em `QUALITY` recebe `DOWNGRADE` para `EASY`; `DONE`/`CLOSED` preservam prescrição e histórico | D-6 v0.1; ADR 0023 | LIMITED — política conservadora de produto, sem alegação fisiológica específica |
| `R-FUEL-01` | Dicas de hidratação são conteúdo educativo fixo aprovado por fonte; não derivam de prescrição nem alteram decisão do motor. No Coach Livre (ADR 0097), educação genérica relacionada à corrida é admitida, nunca personalizada nem com números individuais | ADR 0029; ADR 0097; ACSM, NATA | STRONG como política de produto/copy |
| `R-FUEL-02` | Sem recomendação individual de quantidade, eletrólito, suplemento ou horário; no Coach Livre (ADR 0097), a conversa educativa genérica não vira prescrição/nutrição personalizada | ADR 0029; ADR 0097; ACSM 2007; NATA 2017 (SOR A) | STRONG |

## 15. Limitações conhecidas

- Sem teste de lactato, LTHR é estimada; confiança máxima "média" até um TT válido.
- Sem running dynamics, economia de corrida é inferida por pace/FC/cadência; o gráfico de m/batimento é um proxy e só deve ser comparado sob condições semelhantes.
- Potência de corrida do Zepp é proprietária; usar apenas tendência relativa.
- Ajuste de calor é empírico e conservador; não é prescrição fisiológica individual.
- HRV noturno de wearable de pulso tem ruído; usar tendência, não noite isolada.
- Health Connect: `SleepSessionRecord.stages` (inclui `AWAKE`, `AWAKE_IN_BED`, `OUT_OF_BED`) é opcional e o adaptador 1.1.0 ignora o campo, usando a união de `start..end`. Se o provedor escrever sessão de tempo na cama com estágios acordado, o tempo acordado pode ser contado como sono; a semântica do provedor não é observável no backup (hipótese, não achado confirmado; T-29/F-06, ADR 0049 §13).
- ACWR tem limitações teóricas; é flag soft de redução do dia quando confiável, nunca veto semanal nem única justificativa (`R-LOAD-03` v3, ADR 0046).
- O modelo de prontidão não substitui sintomas subjetivos ou avaliação médica.
- O Coach Livre é uma IA local: pode errar e não substitui profissional de saúde; educação genérica sobre força/nutrição/hidratação/dor não é prescrição, diagnóstico ou liberação médica, e dados pessoais citados na conversa dependem das ferramentas read-only/trace (ADR 0097).

## 16. Próximas calibrações

1. Comparar o motor com o export diário real quando disponível.
2. Validar TRIMP/rTSS contra implementações Python/R com os 4 FIT + 3 TCX.
3. Recalibrar paces após o TT de 30 min.
4. Ajustar o modelo de calor com dados locais de Natal (temperatura, umidade, pace/FC), previsto na P2-07c/ADR 0079.
5. Revisar pesos de prontidão após 8 semanas de dados do usuário 0.
