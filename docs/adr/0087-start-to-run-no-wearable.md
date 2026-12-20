# ADR 0087 — Treino sem vestível: fase Começo, evidência por tempo e progressão de iniciante

**Status:** aceito em 14/12/2026 pelo usuário 0, com as decisões complementares do Passo 0: persistência em DataStore; triagem informativa (sem bloqueio do plano); calor extremo apenas por self-report `HOT`; distribuição por APK em Drive com assinatura estável; copy de elapsed incluída na Fase A.
**Data:** 2026-12-14
**Escopo:** fase Começo (plano walk-run + registro + progressão por tempo), sem GPS/BLE nesta fase.
**Relacionados:** ADR 0024 (evidência), ADR 0026 (cobertura), ADR 0028 (replanejamento), ADR 0031 (fingerprint), ADR 0038/0050 (progressão de volume), ADR 0039 (sRPE), ADR 0041 (mesociclo), ADR 0042 (graduação), ADR 0045/0067 (longão), ADR 0048 (upgrade), ADR 0072 (visão de ciclo), ADR 0085 (modalidade), `SPORTS_SCIENCE.md` §3/§4/§6/§7/§8/§14.
**Origem:** `docs/ANALISE_INICIANTE_SEM_VESTIVEL.md` v1.1 (reconciliada) + auditoria + re-auditoria (`docs/archive/REAUDITORIA_AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md`).

> **Nota (19/12/2026, T-28/F-05):** o schema v29 foi consumido pela limpeza de sono legado (`MIGRATION_28_29`, `daily_metrics.sleepDurationMin` fora de 180–840 min → `NULL`); a Fase B usará o próximo schema livre (v30). A decisão de Fase A/B e o restante deste ADR não mudam.
>
> **Nota (20/12/2026, T-36/ADR 0090):** a ponte pós-Começo 25→30→35→40→45 e a limpeza de `R-PLAN-14` são faseamento deliberado desta Fase A (não bug). O ADR 0090 fixa a dose inicial sem peso, a ponte derivada de `graduatedOn` (T-38) e remove `R-PLAN-14` do `ExplanationCatalog` ativo enquanto não houver emissor, mantendo-a documentada como Fase B; `R-START-02` segue especificada em T-39/T-40. O ADR 0087 permanece vigente, inclusive M-11 ("IMC não é gate"), até decisão explícita em T-41.
>
> **Nota de implementação (20/12/2026, T-38/ADR 0090):** a ponte do §2.2 está implementada no gerador padrão (`weekly-plan-v19`, `R-PLAN-03 v3`): `graduatedOn` persistido no `StartToRunStore` na formatura por 12 semanas (≥2/3) ou por 25 min contínuos, âncora na segunda-feira `nextOrSame`, base 25 na semana civil da formatura no meio da semana e longão 30/35/40/45 nas semanas 1..4 só para `BEGINNER` recém-formado em `NO_HISTORY` em semana não especial, com o teto inicial da T-37 por cima e retorno ao +10 normal após a semana 4; legado sem data não aplica ponte. `R-PLAN-14` (§2.3/§2.7) segue **Fase B sem emissor**: saiu do `ExplanationCatalog` ativo na T-38 e nenhum plano a emite, até T-39/T-40 reconciliar RPE/talk test/dor e uma tarefa própria a implementar. M-11 segue vigente até T-41.
>
> **Nota (20/12/2026, T-39/ADR 0091 aceito):** a reconciliação M-7 do §2.4 para a dor focal está especificada no ADR 0091 — campos opcionais nullable no check-in diário (`painLevel0to10`/`gaitAltered`/`painWorseNextDay`), `soreness` 1–5 só no Hooper, implementação (schema v30, UI e gates) na T-40. O restante do §2.4 (`painScale` em `session_executions`, `talkTest`, `runningSec`, `GUIDED`) segue **Fase B não implementada**; este ADR não muda além desta remissão.
>
> **Nota de implementação (20/12/2026, T-40/ADR 0091):** a reconciliação M-7 da dor focal está implementada no check-in diário (schema v30, UI opcional sempre visível, `PainTolerance` ortogonal à prontidão, Começo repete sem graduar com gatilho) conforme o ADR 0091. O restante do §2.4 segue **Fase B não implementada**; M-11 ("IMC não é gate") segue vigente até a T-41.
>
> **Nota de reafirmação (20/12/2026, T-41/P1-1, decisão explícita do usuário 0 via ferramenta de decisão):** o usuário 0 decidiu **manter este ADR sem diferenciação por IMC**. M-11 ("IMC não é gate", §2.6) segue vigente e reafirmado: **nenhum código usará IMC/BSA/peso em decisão** — nem em dose, roteamento, pace, FC, zonas ou calor. As correções de P0 já atacam o risco real sem massa corporal (dose inicial por experiência/histórico na T-37, ponte pós-Começo na T-38, dor/tolerância `R-START-02` na T-40) e a evidência disponível é observacional e específica por lesão, sem sustentar gate. Peso/altura seguem apenas descritivos no perfil/export, fora de prescrição/calibração. O baixo impacto opcional (T-42) e o calor genérico (T-43) podem seguir sem contexto de massa; cross-training de baixo impacto e progressão por IMC seguem **não implementados/planejados** nessas tarefas, sem nenhum uso de massa. Qualquer contexto de massa futuro só valeria com ADR novo/emenda aceita explicitamente, com limites escritos (§2.6 deste ADR e `SPORTS_SCIENCE.md` §9.4): `BodyMassContext` com `null` ausente (ausência nunca penaliza nem muda nada), escopo limitado por escrito (nunca pace/FC/zonas/carga por kg/BSA fino), bump avaliado de `PlanningFingerprint`/`DailyPrescriptionHash`, força `LIMITED` citando apenas evidências existentes (nenhum `EV-*`/DOI inventado), testes do que muda e do que não muda (60 vs 100 kg: zonas/pace/FC idênticos) e revisão antiestigma/UX e de privacidade; a implementação seria especificada em tarefa separada (T-41b, condicional) — nada disso foi implementado nesta sessão somente docs/ADR.

---

## 1. Contexto

Usuário sem relógio/vestível, iniciante absoluto (não corre 20 min seguidos). O app já degrada com elegância (check-in, fácil por RPE, sRPE, `WorkoutStructure`, briefing, plano em minutos), mas:

- o plano assume corrida contínua (F-01..F-03);
- `MANUAL` conta adesão + sRPE, nunca volume forte/carga objetiva/zonas (F-04 reconciliado);
- progressão/qualidade exigem carga objetiva + ACWR confiável (F-05 reconciliado);
- `GUIDED` é contrato recusado, sem `recordGuidedExecution` (F-06);
- onboarding não distingue quem nunca correu (F-08);
- a política `LIMITED` (§3) proíbe aumento de carga — e a solução exige aumentar tempo de corrida (F-10/B-3).

Sem este ADR, o irmão recebe plano inexequível e ouve que o treino "não conta".

## 2. Decisão

### 2.1 Exceção explícita à política §3 (resolve B-3)

`R-START-01` e `R-PLAN-14` são `LIMITED` + **exceção explícita e escopada** na política `SPORTS_SCIENCE.md` §3:

> Iniciantes em fase Começo podem aumentar **duração easy** até o teto da fase (35 min/sessão), **nunca qualidade**, sob os gates de R-PLAN-14 (§2.3). O split MODERATE(princípio)/LIMITED(escada) da análise v1.0 está **abandonado**.

Emenda correspondente no §14 (`R-START-01`, `R-PLAN-14`) e citação da exceção na copy de progressão. `R-LOAD-04` continua LIMITED e nunca libera qualidade.

### 2.2 Fase Começo (produto + motor, resolve F-01..F-03/F-08)

- `TrainingStage.START_TO_RUN` + `stageStartedOn` no perfil; pergunta funcional no onboarding ("consegue correr 20 min seguidos conversando?"); migração aditiva (Room v29 na Fase B; Fase A sem migração — §2.7). Na Fase A o estágio e a semana vivem em **DataStore Preferences** (`androidx.datastore`), com chave/default definidos no código, limpeza no reset e export declarado como pendência da Fase B; não há coluna nova no Room.
- `StartToRunLadder` + gerador dedicado: 3 sessões/semana, 15–35 min, caminhada-corrida, esforço conversável (talk test primário, RPE secundário com âncoras, alvo 48 dp), sem qualidade/longão/strides (`R-PER-02` emendada); repete semana se <2/3; escada §8.2 da análise v1.1 (correndo monotônico, total ≤35, transição declarada sem 8→9, semana 0 fora das 12, formatura aos 25 min contínuos).
- Formatura: 25 min contínuos conversáveis sem dor, ou 12 semanas; aceite do usuário; plano de iniciante assume. Transição: longo +5 min/semana × 4 (25→30→35→40→45, `R-PLAN-03` emendada).
- Calibração TT de 30 min só depois da formatura (`R-CAL-04`); gate na UI de calibração (R-08).

### 2.3 Progressão por tempo (`R-PLAN-14`)

Apenas para volume **fácil** do Começo/pós-Começo imediato: +6% (teto +10 min/semana), ≥80% adesão, RPE ≤6 **e** talk test, sem dor; **nunca libera qualidade**; sem `objectiveDataState` como pré-requisito, sob a exceção §2.1. Copy cita `R-LOAD-04` e declara a base (tempo, não carga objetiva).

### 2.4 `GUIDED` persistente como evidência de tempo (resolve B-1, Fase B)

- `session_executions`: `runningSec` (tempo correndo, ≠ elapsed), `talkTest` (`PASS`/`FAIL`/`UNKNOWN`), `painScale` 0–10 — com reconciliação M-7: `painScale` mapeado contra `soreness` 1–5 do check-in (justificar campo novo com mapeamento, não duplicar em silêncio); um critério só no gate (talk test **ou** RPE — o outro vira observabilidade).
- `CompleteSession` aceita `GUIDED`; `recordGuidedExecution`; estado em DataStore com retomada; `GUIDED` = evidência **média-alta de sessão realizada, baixa para `runningSec` não observado**, nunca pace/FC (M-5).
- Projeção GUIDED (o que faltava): nova fonte em `StrongRun` (ou tipo de evidência próprio — **não** reusar `FIT`), minutos = `runningSec` (nunca elapsed), tratamento em dedup/mesociclo/`LongRunReferenceResolver`/graduação (`LevelGraduationEngine` consome `strongRuns`). `fromPlans` (legado, fonte `FIT` fixa) continua fallback de teste, nunca caminho de produção.
- Sessão guiada (FGS/TTS): tipo **`health`** + `ACTIVITY_RECOGNITION` (Context7: válido, API 34+), com **branch API 31–33** (tipo não existe antes da 34), fallback beeps+vibração (declarar `VIBRATE`), permissão negada ⇒ sem FGS (tela ligada não cobre tela apagada), TTS pt-BR não garantida, OEM killers. **Teste em aparelho Android 12/13 e 14+ antes do piloto guiado** (M-6). `specialUse` só para build pessoal, com justificativa Play se distribuir. Sem GPS/BLE nesta fase.
- Semântica WALK: `BlockKind.WALK` (ou semântica equivalente) + briefing + função pura de fit escada→disponibilidade com testes (M-4; `fittedTo` genérico existe, mas não cobre walk-run).

### 2.5 Guards (resolve M-3/O-1/O-4)

- Guard por `trainingStage` nas três superfícies: `PlanUpgrade`/`UpgradeWeekOnOpening`, `PlanReplanner` (inclui `NO_PLAN`), `CycleOverview` — semanas de Começo nunca são sobrescritas por revisão de não-Começo e vice-versa.
- `DailyPrescriptionEngine.noPlan`/`WorkoutRecommender` gateado por estágio (O-1): sem plano no Começo ⇒ fácil walk-run do estágio, nunca corrida contínua default; `REDUCE`/`DOWNGRADE`+calor sobre sessões Começo não alteram `runningSec` alvo sem regra.
- Bump: `weekly-plan-v15` (e `daily-prescription` se briefing/alvos mudarem); `trainingStage`/`startToRunWeek` no fingerprint `planning-v1`/canonical (ADR 0031); idempotência `PlanUpgrade` para Começo. Regressão dedicada do usuário 0.
- Prova/macro durante o Começo (M-8): **criar prova é só data-alvo sem macro** (sem taper agressivo, `R-RACE-05`); macro/taper/recuperação passam a valer na transição Começo→macro ao graduar. Piloto permite 5K ≥16 sem como hipótese, não estimativa.

### 2.6 Segurança, calor, copy (resolve O-8/O-9/F-12/F-09)

- Triagem curta pré-Começo com instrumento nomeado (PAR-Q+ adaptado, 4 perguntas aprovadas), resposta persistida em DataStore (resultado, data e versão) e **conduta informativa**: qualquer "sim" mostra o aviso "Procure um profissional de saúde antes de começar; o app não faz diagnóstico e não bloqueia seu plano" e recomenda avaliação, **sem bloquear** o opt-in. O usuário 0 é adulto e decide; a triagem pode ser refeita após avaliação (O-8).
- Calor (Natal/RN): previsão pré-preenche check-in; no Começo, **somente self-report `HOT`** (confirmado pelo atleta no check-in) **troca corrida por caminhada** (regra nova, não só +3% pace). Previsão isolada nunca troca a sessão sozinha; início do dia/sombra como copy (O-9).
- Modo "sem relógio" (R-07): Tendências/revisão/Saúde/Coach celebram tempo/sessões/maior contínuo/esforço/dor; empty states honestos; tutorial vigente (`strings.xml:96`); copy `MANUAL` corrigida (§2.2/R-06); RPE com âncoras + alvo 48 dp.
- Detalhe de atividade: quando `movingTimeSec == null`, a tela declara "tempo total" e não apresenta o pace elapsed de walk-run como pace de corrida (auditoria A-09); é copy, sem motor nem schema, e entra na Fase A.
- IMC: `SPORTS_SCIENCE.md` §9.4 vira copy/conduta, **sem gate por IMC** (divergência doc×código registrada, M-11).

### 2.7 Fatiamento decidido (resolve M-9/O-12)

**Fase A primeiro (piloto manual, sem migração Room):** template walk-run na `SessionLibrary` + exceção de mínimo 15 min no caminho Começo + escada por adesão (contagem de `MANUAL`/`GUIDED` concluídos, sem base de volume) + copy "sem relógio" + gate de calibração + triagem informativa + guards §2.5 + canal de distribuição (O-5: APK publicado em Google Drive, sempre assinado com o **mesmo** keystore guardado fora do repo; assinatura diferente impede update com dados — declarar antes do F6). Opt-in Começo em DataStore Preferences (sem Room v29). Critérios de parada do piloto (O-11): lesão = dor que impede treinar por ≥7 dias ou exige avaliação; abortar/encaminhar se ocorrer essa lesão, dor no peito/tontura/falta de ar anormal, ou zero sessões na semana 2. Sucesso: ≥8/12 sessões, sem lesão que interrompa, entende o plano e quer continuar.
**Depois do piloto (Fase B, informada pelo piloto):** `GUIDED` + `runningSec` (Room v29) + projeção GUIDED + `R-PLAN-14`. **Não implementar agora:** GPS/BLE/`ExerciseSession`, `painScale`/`talkTest` sem reconciliação, promessas de prevenção de lesão (E-05) ou prazo de 5K (hipótese, não estimativa).

## 3. Alternativas consideradas (da análise v1.1 §7.2 + O-12)

- Só baixar o mínimo para 15 min mantendo contínuo (rejeitada: inexequível).
- Manual contar volume (rejeitada: "conclusão não é clique", ADR 0024).
- sRPE liberar progressão em todos (rejeitada: `R-LOAD-04`/ADR 0039).
- GPS nativo primeiro (rejeitado: não resolve o plano; depois do piloto).
- C25K fixo 8–9 sem repetição (rejeitado: E-03/E-05).
- Fase completa F0–F5 antes do piloto (preteri-la: a Fase A aprende aceitação com 1/3 do custo; a Fase B usa o aprendizado. Re-auditoria M-9: ordens equivalentes em lógica, Fase A vence em custo/risco).

## 4. Consequências

- Fase A: sem migração Room; `TrainingStage` em DataStore ou coluna? — **decisão**: opt-in Começo em DataStore na Fase A (sem Room v29); Room v29 (`trainingStage`, `stageStartedOn`, `startToRunWeek`, `runningSec`, `talkTest`, `painScale`) só na Fase B. Export/reset/`DATA_MODEL`/`ARCHITECTURE`/testes de migração na Fase B. `session_executions` em voo invalidados por `DataEpochStore`/reset (O-7 a checar na implementação).
- Fase B: `CompleteSession` aceita `GUIDED`; `recordGuidedExecution`; projeção GUIDED; `PlanUpgrade`/`Replanner`/`CycleOverview` com guards; bump `v15`; fingerprint `planning-v1` com estágio.
- `PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md` (tabela `guided_sessions`) é **substituído** por este ADR (decisão O-2): vale `session_executions` + colunas, sem tabela nova.
- Coach com consentimento v4: `GUIDED`/`runningSec`/`painScale` entram no `CoachFactPack` sob `ForbiddenVocabulary` e sem vazar número não-factual (O-10, checklist).
- Docs: `SPORTS_SCIENCE` §3/§14 (exceção + regras), `PRODUCT`, `ARCHITECTURE`, `DATA_MODEL`, `TESTING`, `ROADMAP`, `PROGRESS`.
- Acessibilidade (O-6): sessão guiada precisa alternativa não-áudio (tela always-on texto grande, padrão vibratório distinguível, testes TalkBack) — requisito da Fase B.

## 5. Critérios de aceite

- ADR aceito pelo usuário 0 antes de qualquer código — **cumprido em 14/12/2026**.
- Fase A: piloto 4 semanas (≥8/12 sessões, sem lesão que interrompa, entende o plano, quer continuar) + guards + distribuição + triagem informativa + calor self-report→caminhada + copy de elapsed.
- Fase B: timeline GUIDED, FGS tela apagada, pausa/retomada, RPE/talk test, `runningSec`, retomada pós-morte; progressão +6% com teto sem qualidade; goldens `G-START-01/02`; regressão user 0 verde.
