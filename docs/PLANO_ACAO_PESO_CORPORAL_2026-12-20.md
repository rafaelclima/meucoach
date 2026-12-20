# Plano de ação — Peso corporal, dose inicial e dor/tolerância (20/12/2026)

**Base:** `docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md` (reauditoria adversarial da auditoria `docs/AUDITORIA_PESO_CORPORAL_2026-12-20.md`), commit `31ee0e1dfff1c7a5d6f7c7ffdadb2a786409ef02`.
**Natureza:** plano técnico executável; nenhum código foi alterado nesta etapa.
**Numeração:** continua a numeração global (`T-01…T-35`); usar `T-36…T-46`. Verificar antes de iniciar se outra sessão consumiu algum ID.

---

## 1. Decisão central desta fase

A reauditoria confirma `V-01` e `K-01..K-07` e deixa uma ordem segura:

> **Corrigir primeiro a dose inicial pelo que o usuário faz (experiência, histórico, dor/tolerância) — sem tocar em peso/IMC. Só depois, e se houver decisão de produto explícita, discutir contexto de massa corporal.**

Consequências para o plano:

- **P0 não usa peso, altura, IMC ou BSA.** Nada de `BodyMassContext` em P0.
- **P1-1 é um portão de decisão de produto/ADR**, não uma tarefa de código silenciosa: o ADR 0087 vigente diz “IMC não é gate” (M-11). Alterar isso exige ADR novo/emenda, bump de `PlanningFingerprint`/`DailyPrescriptionHash`, revisão antiestigma e testes do que muda e do que não muda.
- **Não recomendado agora:** gate por IMC, dose por kg, ajuste de pace/FC/zonas por peso, “carga articular por kg”, prescrição de emagrecimento/dieta/musculação, meta de kcal.
- **Decisões que dependem do usuário 0 (portões):**
  1. **T-36:** aceitar o ADR 0090 com a convenção inicial (teto de dose para `NO_HISTORY`, ponte 25→30→35→40→45 e destino de `R-PLAN-14`).
  2. **T-39:** aceitar o ADR 0091 (campos de dor/tolerância, reconciliação com `soreness` 1–5, schema v30 e condutas de `R-START-02`).
  3. **T-41 (P1-1):** manter o ADR 0087 sem diferenciação por IMC (**recomendado**) ou emendá-lo para permitir contexto de massa com limites escritos.

---

## 2. Fila de execução (resumo)

| Ordem | ID | Tarefa | Origem (reauditoria) | Quando | Depende de | Quem |
|---|---|---|---|---|---|---|
| 1 | **T-36** | ADR 0090 + errata da auditoria + docs fiéis ao estado atual | P0-4, R-09, N-01/N-03/N-04/N-05/N-06/N-07/N-08 | Agora | nada | Agent + aceite do usuário 0 |
| 2 | **T-37** | Dose inicial para `NO_HISTORY` sem peso | P0-1 | Após T-36 | T-36 | Agent |
| 3 | **T-38** | Ponte pós-Começo 25→30→35→40→45 + limpeza de `R-PLAN-14` | P0-2, I-04, D-03 | Após T-36/T-37 | T-36, T-37 | Agent |
| 4 | **T-39** | ADR 0091 e especificação de dor/tolerância (`R-START-02`) | P0-3 (parte docs) | Pode iniciar após T-36, em paralelo a T-37/T-38 | T-36 | Agent + aceite do usuário 0 |
| 5 | **T-40** | Implementar dor/tolerância + schema v30 + UI + regras | P0-3 (código) | Após T-39 | T-39 | Agent |
| 6 | **T-41** | Decisão de produto/ADR sobre IMC e contexto de massa | P1-1 (R-01/R-03) | Após P0 — **concluída em 20/12/2026: ADR 0087 mantido (M-11 reafirmado)** | T-40 (recomendado) | Usuário 0 + Agent (ADR) |
| 7 | **T-42** | Alternativa opcional de baixo impacto (caminhada inclinada/esteira; bike/água = fase posterior) | P1-2 (R-04; N-13) | Após P0; ADR 0092 — **liberada para começar após P0 (decisão T-41 não bloqueia; sem contexto de massa)** | T-36, T-40 | Agent |
| 8 | **T-43** | Calor: reforço de copy/medida em `HOT` (condicional a T-41) | P1-3 (R-05) | Após T-41 — **ramo decidido na T-41: manter = só copy/medida genérica, sem contexto de massa** | T-41 | Agent |
| 9 | **T-44** | Histórico de lesão prévia como contexto + copy de baixo peso (R-06) | P1-4 (R-06; E-06) | Após T-40/T-41 | T-40, T-41 | Agent |
| 10 | **T-45** | `BodyMeasurement`/Health Connect `WeightRecord` (condicional) | P2-1 (R-07) | Só com uso longitudinal comprovado | T-41 (se emendado) | Agent |
| 11 | **T-46** | Estimativa de kcal (condicional; preferir adiar) | P2-2 (R-08) | Só com caso de uso concreto | decisão de produto | Agent |

> **Regra de ouro:** `T-42` não depende de IMC (é opção por tolerância do usuário), mas só deve começar depois de P0 concluído para não misturar mudanças de motor. `T-43`/`T-45`/`T-46` dependem da decisão de T-41 — **decidida em 20/12/2026: manter o ADR 0087 (M-11)**, logo T-43 segue só no ramo genérico sem contexto de massa e T-45 (uso em decisão)/T-41b não se aplicam sem ADR novo/emenda aceita.

---

## 3. Rastreabilidade reauditoria → tarefas

| Item da reauditoria | Tarefa | Observação |
|---|---|---|
| P0-1 (separar teto de dose inicial) | T-36 (decisão/ADR), T-37 (código) | Sem peso; preserva teste 40/40/90 = 110. |
| P0-2 (ponte pós-Começo) | T-36 (decisão/ADR), T-38 (código/docs) | Persistir marco de formatura; `R-PLAN-14` sem estado silencioso. |
| P0-3 (`R-START-02` dor/tolerância) | T-39 (ADR 0091), T-40 (código/schema/UI) | Reconciliar `soreness` 1–5 (M-7); sem diagnóstico. |
| P0-4 (docs/errata) | T-36 | Aplicar N-01/N-04/N-06; alinhar §9.4/§4.1/DATA_MODEL. |
| P1-1 (IMC decisão) | T-41 | Portão; recomendação: manter ADR 0087. |
| P1-2 (baixo impacto) | T-42 | Caminhada inclinada/esteira; bike/água = ADR/Fase B. |
| P1-3 (calor contexto) | T-43 | Só copy/medida; nunca pace/BSA fino ou bloqueio. |
| P1-4 (lesão prévia) | T-44 | Contexto opcional; ausência não penaliza. |
| P2-1/P2-2 (histórico/kcal) | T-45/T-46 | Condicionais e adiáveis. |
| N-01..N-14 | T-36 (errata/docs), T-39/T-40 (dor), T-42 (N-13) | N-02 (cache) registrado em T-36/T-37 nos comandos; N-08 em T-41. |

---

## 4. Tarefas executáveis

### T-36 — ADR 0090, errata da auditoria e documentação fiel ao estado atual

**Status:** ☑ concluída em 20/12/2026 — ADR 0090 aceito explicitamente pelo usuário 0, errata aplicada e docs alinhados; somente docs/ADR, nenhum código
**Quando:** Agora · **Quem:** Agent + aceite explícito do usuário 0 · **Depende de:** nada
**Origem:** P0-4, R-09, N-01, N-03, N-04, N-05, N-06, N-07, N-08; D-01..D-05.

**Contexto/evidência:** a reauditoria confirmou o núcleo, mas qualificou:
- `E-18` tem N errado: 745 casos + 4.290 controles = **5.035** (não 7.650); efeito +3%/unidade permanece.
- `D-01` é PARCIAL: `SPORTS_SCIENCE §9.4` já contém a decisão do ADR 0087 (“IMC não é gate”); o drift real é a promessa de cross-training/progressão por IMC sem implementação no código.
- `I-04`/`K-03`: a condição **manual-only** precisa estar na manchete; semana 12 tem **105 min totais** (3×35) e **75 min correndo** (3×25) — não comparar 75 correndo com 160 totais sem rótulo.
- `C-01`: há outros `height` não corporais no domínio (imagem/layout), não só `ArtPhoto.kt:34`; o que importa é `heightCm`/`weightKg` = zero.
- `C-15`: no ramo não-`RUNS_20`, o opt-in do Começo é um checkbox alternável; “Sim, consigo” não vê o opt-in.
- `E-15`: os autores dizem que 74% “provavelmente superestima” (extrapolação a 0 g); direção intacta.
- `R-01`/`R-03`: qualquer uso de IMC para dosear/rotear é diferenciação com efeito de gate, em conflito com o ADR 0087 (M-11); exige decisão de produto/ADR antes de código.

**Faz (somente docs/ADR, sem código):**
1. Criar ADR **0090** (confirmar próximo número livre em `docs/adr/`; hoje o próximo é `0090`) — *Dose inicial e ponte pós-Começo sem peso*:
   - Reafirmar que **P0 não usa peso/altura/IMC** e que o ADR 0087 permanece vigente até decisão explícita em T-41.
   - Definir a política de dose inicial para `NO_HISTORY` por experiência/atividade observável, com parâmetros iniciais propostos (convenção de produto `LIMITED`, calibrável no piloto): para `BEGINNER`, teto inicial candidato de **110 min/semana** (preserva o teste existente 40/40/90 = 110) e decidir explicitamente se o teto também limita número de dias (ex.: 4 dias) ou se aceita “semana mínima” acima do teto quando pisos de 25/20/45 impedirem (ex.: 6×60); para `INTERMEDIATE`/`ADVANCED`, definir se mantém a agenda como teto ou teto próprio. **Não usar peso/IMC como critério.**
   - Definir a ponte pós-Começo `25→30→35→40→45` (+5 min/semana ×4) após formatura (12 semanas ou formatura antecipada por 25 min contínuos), derivada de um marco persistido (`graduatedOn` ou equivalente) e não de peso.
   - Definir o destino de `R-PLAN-14`: **recomendação** removê-la do catálogo ativo (`ExplanationCatalog`) enquanto não houver emissor e mantê-la documentada como Fase B; alternativa é implementá-la junto com T-38 (exige RPE/talk test e ausência de dor). Escolher explicitamente.
   - Critérios de aceite/testes/goldens esperados, bumps de `WeeklyPlanGenerator.ENGINE_VERSION` (hoje `weekly-plan-v17`) e docs a atualizar em T-37/T-38.
   - Pedir **aceite explícito do usuário 0** antes de T-37/T-38; registrar em `docs/DECISIONS.md`.
2. Aplicar errata datada em `docs/AUDITORIA_PESO_CORPORAL_2026-12-20.md` (ou seção “Errata da reauditoria em 20/12/2026”) cobrindo N-01/N-03/N-04/N-05/N-06/N-07/N-08 e a distinção plano semanal × gate diário (`K-02`).
3. Alinhar documentação ao estado **atual** do código (sem prometer o que ainda não existe):
   - `SPORTS_SCIENCE.md §9.4`: manter a decisão “IMC não é gate” e retirar/remarcar como planejado o incentivo a cross-training de baixo impacto e a progressão conservadora por IMC que o código não implementa; não deixar promessa solta.
   - `SPORTS_SCIENCE.md §4.1`: notar que altura/peso são opcionais/descritivos hoje e não entram na prescrição; §13/§14: registrar `R-START-02` como não implementada ainda e `R-PLAN-14` como Fase B (ou conforme decisão do ADR 0090).
   - `DATA_MODEL.md:60`: deixar claro que `BodyMeasurement` é planejado e o peso atual é só descritivo; não sugerir histórico existente.
   - `SPORTS_SCIENCE.md`/`ARCHITECTURE.md`/`ADR 0087`: registrar que ponte e `R-PLAN-14` são faseamento deliberado, não bug; apontar para T-38/T-39.
   - Corrigir `docs/AUDITORIA_PESO_CORPORAL_2026-12-20.md` onde a reauditoria pediu (N-01, N-04, N-06) sem reescrever o documento inteiro.

**Não faz:** alterar código de produção/testes/schema; implementar T-37/T-38/T-40; mudar a decisão “IMC não é gate” (isso é T-41); mexer em `fixtures/private`; inventar evidência.

**Critério de saída:**
- ADR 0090 criado e aceito explicitamente; `DECISIONS.md` atualizado.
- `python3 tools/check_docs.py` verde.
- Nenhuma promessa de cross-training/IMC dosing restante em §9.4 sem marcação de planejado; errata aplicada à auditoria.
- `git diff --stat` mostra só docs/ADR/DECISIONS/auditoria; nenhum `.kt` alterado.

**Comandos:** `python3 tools/check_docs.py` · revisão manual dos trechos citados · `git status --short`.

---

### T-37 — P0-1: dose inicial para `NO_HISTORY` sem peso

**Status:** ☑ concluída em 20/12/2026 — `InitialDosePolicy` puro + `R-PLAN-15` no gerador/catálogo, tetos 110/160/200 min/semana para `NO_HISTORY` via `fitToVolume` com pisos preservados (acelerações/estrutura em 25 min), "semana mínima" declarada acima do teto (BEGINNER 4×60 → 110; 6×60 → 150), confiança `LOW`; motor `weekly-plan-v18`; sem peso/altura/IMC, sem schema/migração; goldens revisados sem necessidade de regeneração (suíte verde)
**Quando:** Após T-36 · **Quem:** Agent · **Depende de:** T-36
**Origem:** P0-1; C-10/C-11/I-02; E-02/E-03/E-11/E-12.

**Contexto/evidência:** hoje `VolumeProgression.decide` devolve `availabilityCeilingMinutes` quando não há referência utilizável (`VolumeProgression.kt:88-102`), e `WeeklyPlanGenerator` usa esse valor como alvo (`:920-966`) antes de `applyLongRunHonesty` (`:985-997`). Reprodução executada na reauditoria: iniciante `GREEN`, sem histórico, 4×60 → `[25,45,45,45]` = **160**; 6×60 → `[25,45,45,45,45,45]` = **250**; 3 dias 40/40/90 → **110** (teste existente). A evidência externa sustenta começar conservador em novatos obesos (E-02, E-03), mas **não** fornece um limiar fisiológico exato; o teto é convenção de produto `LIMITED`.

**Faz (TDD primeiro):**
1. Testes que falham (em `WeeklyPlanGeneratorTest`/novo teste de política):
   - `BEGINNER`, `GREEN`, sem histórico/estado especial, 4×60 **não** entrega 160 min (esperar valor definido no ADR 0090 — candidato 110);
   - `BEGINNER`, 6×60 **não** entrega 250 min (esperar valor/regra de dias definida no ADR; se sem cap de dias, declarar “semana mínima” quando pisos impedirem chegar ao teto);
   - teste existente `builds a conservative beginner week` (3 dias 40/40/90 → 110, strides 25 + easy 40 + long 45) continua verde;
   - `weightKg`/`heightCm` nulos vs preenchidos não mudam nada (mesmo plano) e `grep` de peso no domínio continua vazio;
   - `INTERMEDIATE`/`ADVANCED` conforme ADR 0090;
   - disponibilidade continua teto rígido; gate de +6% continua exigindo histórico/gates verdes.
2. Implementar política pura em `core/domain/.../prescription` (ex.: `InitialDosePolicy`/parâmetro em `VolumeProgression`/`WeeklyPlanGenerator`) usando apenas experiência/atividade observável/agenda; **nenhum** campo de peso/altura/IMC/BSA. Aplicar somente a `NO_HISTORY` (não a semanas com histórico forte). Preservar `fitToVolume`, pisos, rampa do longão e gates.
   - Atenção: verificar se `fitToVolume` reduz a sessão de strides abaixo de `MICRO_DOSE_MIN=25` (hoje `scaleToVolume` usa piso genérico de 20 para `EASY`); se a política reduzir a semana, decidir no ADR/teste se a estrutura de strides mantém 25 min ou é protegida/removida — não deixar regressão silenciosa de estrutura.
3. Se necessário, criar regra nova no catálogo (ex.: `R-PLAN-15` — próximo ID livre a confirmar no `SPORTS_SCIENCE §14`/`ExplanationCatalog`) com evidência já existente (`EV-ACSM-2018`, `EV-RELPH-2023`, `EV-INJURY-2015` ou a que o ADR justificar; não inventar EV). Explicação no `ExplanationCatalog`, testes de vocabulário/conteúdo.
4. Subir `WeeklyPlanGenerator.ENGINE_VERSION` (de `weekly-plan-v17` para o próximo), atualizar goldens afetados após revisão do diff (não em massa), e registrar rationale/confidence (`LOW` quando `NO_HISTORY`).
5. Atualizar `SPORTS_SCIENCE.md` (§8.3, §8.8, §14), `TESTING.md`, `PROGRESS.md` e `ROADMAP.md` se aplicável.

**Não faz:** usar peso/altura/IMC/BSA; alterar o teto de +6% ou os gates de progressão; mexer em qualidade/iniciante além do necessário para o teto inicial; alterar schema/migração; implementar a ponte pós-Começo (é T-38).

**Critério de saída:**
- Testes novos e existentes verdes; `./gradlew :core:domain:test`, `./gradlew check`, `./gradlew spotlessCheck`, `./gradlew koverVerify` verdes.
- `grep` de `weightKg|heightCm|bmi|imc|bodyMass` em `core/domain/src/main` continua sem saída.
- Goldens atualizados e justificados; `check_docs.py` verde; sem dados reais.

**Comandos:** `./gradlew :core:domain:test --tests "*WeeklyPlanGeneratorTest" --tests "*VolumeProgressionTest" --console=plain` · `./gradlew check` · `./gradlew spotlessCheck` · `./gradlew koverVerify` · `python3 tools/check_docs.py`.

---

### T-38 — P0-2: ponte pós-Começo 25→30→35→40→45 e limpeza de `R-PLAN-14`

**Status:** ☑ concluída em 20/12/2026 — `graduatedOn` no `StartToRunStore` (formatura 12 semanas ≥2/3 ou 25 min contínuos; opt-out/`start()` sem data), ponte derivada de `graduatedOn`+`weekStart` no gerador (`PostStartBridgePolicy`, só `BEGINNER` em `NO_HISTORY`: base 25 na semana civil da formatura no meio da semana, 30→35→40→45 nas semanas 1..4, teto inicial da T-37 por cima, copy honesta quando a agenda limita, retorno ao +10 normal após a semana 4), propagação Hoje/preview e replan (`WeeklyPlanInput`/`ReplanInput` + canonical/hash), golden `G-START-BRIDGE-01`; `R-PLAN-14` removida do `ExplanationCatalog` ativo (Fase B sem emissor, nenhum plano a emite); motor `weekly-plan-v19`; sem peso/altura/IMC, sem schema/migração (Room v29)
**Quando:** Após T-36/T-37 · **Quem:** Agent · **Depende de:** T-36, T-37
**Origem:** P0-2; C-13/C-14; I-04; D-03; ADR 0087:40/73; `R-PLAN-03 v3`; `ARCHITECTURE.md:305`.

**Contexto/evidência:** a semana 12 do Começo tem `continuousRunMin=25`, `totalMin=35`, 3 sessões (`StartToRun.kt:130`); conclusões `MANUAL` não são fortes (`SessionExecution.kt:20`; `VolumeReferenceProjection.kt:42`), então um formado manual-only sem atividades importadas cai em `NO_HISTORY` e pode receber o teto da agenda. A ponte 25→30→35→40→45 está em ADR 0087/`SPORTS_SCIENCE R-PLAN-03 v3` mas não no gerador padrão; `R-PLAN-14` só existe no `ExplanationCatalog.kt:150-152`. Formatura pode ocorrer por 12 semanas com ≥2/3 ou por 25 min contínuos (`StartToRunCoordinator`).

**Faz (TDD primeiro):**
1. Persistir o marco de formatura no `StartToRunStore` (DataStore Preferences): ex. `graduatedOn: LocalDate?` (ou `postStartBridgeWeek`), gravado em `graduate()`/`graduateByContinuousRun()`; incluir no export/reset conforme `DataModel`/ADR 0090 se aplicável. Testes do store/coordinator (formatura por semana 12 e por 25 min).
2. Propagar o contexto pós-Começo para `WeeklyPlanInput`/wiring (`TodayViewModel`, `TodayPreviewGenerator`, `ReplanContextBuilder`, `PlanReplanner` — ver onde `WeeklyPlanInput` é construído) sem quebrar replanejamento/preview.
3. Implementar a ponte no `WeeklyPlanGenerator` para `BEGINNER` recém-formado: limite de longão `25 + 5 × semana` por 4 semanas (30, 35, 40, 45), respeitando disponibilidade, pisos e `applyLongRunHonesty`; depois disso, volta ao +10 min/semana sobre o último longão normal. Combinar com o teto inicial de T-37 (a primeira semana não deve partir do teto da agenda). Testes: formado manual-only com 4×60 não parte de 160; sequência de longão 30→35→40→45; caso com atividades importadas fortes consegue referência normal sem ponte indevida; `weightKg`/`heightCm` não alteram nada.
4. Resolver `R-PLAN-14` conforme ADR 0090: **recomendação** remover do `ExplanationCatalog` ativo e marcar em `SPORTS_SCIENCE` como Fase B até haver emissor; se o ADR decidir implementar, emitir a regra com RPE/talk test/ausência de dor e testes próprios. Não deixar entrada de catálogo sem emissor.
5. Atualizar `R-PLAN-03 v3` (ponte agora implementada), `ADR 0087` (nota de fase/emenda), `SPORTS_SCIENCE`, `TESTING`, `PROGRESS`; bump de `WeeklyPlanGenerator.ENGINE_VERSION` e goldens afetados.

**Não faz:** usar peso/IMC; alterar +10 min/semana normal do iniciante fora da ponte; implementar `R-PLAN-14` completa se o ADR optar por remover; mudar schema Room (é DataStore); alterar o dia (prescrição diária) além de gates já existentes.

**Critério de saída:**
- Golden de transição: formado manual-only com agenda 4×60 não parte do teto; longão da ponte 30→35→40→45; `R-PLAN-14` emitida **ou** removida do catálogo (uma das duas, registrada); docs alinhados.
- `./gradlew :core:domain:test`, `:app:testDebugUnitTest` (classes tocadas/replan), `./gradlew check`, `spotlessCheck`, `koverVerify`, `check_docs.py` verdes.
- Sem peso/altura no código de decisão; sem dados reais.

**Comandos:** `./gradlew :core:domain:test --tests "*WeeklyPlanGeneratorTest" --tests "*LongRun*" --tests "*StartToRun*" --console=plain` · `./gradlew :app:testDebugUnitTest --tests "*TodayPreview*" --tests "*Replan*"` · `./gradlew check` · `./gradlew spotlessCheck` · `python3 tools/check_docs.py`.

---

### T-39 — P0-3a: ADR 0091 e especificação de dor/tolerância (`R-START-02`)

**Status:** ☑ concluída em 20/12/2026 — ADR 0091 criado e aceito explicitamente pelo usuário 0 (pacote integral via ferramenta de decisão: check-in diário opcional nullable, `soreness=5` isolado só no Hooper/score intacto, focal ≥3 isolada reduz/rebaixa, passada/piora descansam, Começo repete, sem diagnóstico e sem `EV-*` novo); schema v30 especificado (não implementado); somente docs/ADR, nenhum código. Implementação na T-40.
**Quando:** Pode iniciar após T-36, em paralelo a T-37/T-38 · **Quem:** Agent + aceite do usuário 0 · **Depende de:** T-36 (para docs/ADR) e revisão de produto
**Origem:** P0-3 (parte docs); C-16; D-04; I-07; N-10; ADR 0087 §2.4 (reconciliação M-7/Fase B); `SPORTS_SCIENCE §9.2/§14 R-START-02`.

**Contexto/evidência:** `R-START-02` (“Dor ≥3/10, alteração da passada ou piora no dia seguinte: parar/reduzir; não correr por cima”, `SPORTS_SCIENCE.md:766`) está no catálogo documental e não no código/`ExplanationCatalog`. Hoje `DailyCheckIn` tem só `soreness` 1–5 (Hooper) + `illnessOrInjury` booleano; com os demais itens ótimos, `soreness=5` isolado ainda dá subjetivo 75 → GREEN (N-10). O ADR 0087 §2.4 prevê `painScale`/`talkTest` na Fase B com reconciliação M-7; o próximo schema livre é v30.

**Faz (docs/ADR, sem código):**
1. Criar ADR **0091** (próximo número livre após T-36) — *Dor e tolerância como sinal de segurança (`R-START-02`)*:
   - Modelo de dados recomendado (decidir e justificar): campos **opcionais** no check-in diário, ex. `painLevel0to10: Int?`, `gaitAltered: Boolean?`, `painWorseNextDay: Boolean?` (ou, se escolher `session_executions`, justificar por que serve ao gate pré-treino); `null` quando não respondido, nunca `0`; check-ins legados continuam válidos.
   - Reconciliação explícita com `soreness` 1–5 (M-7): não duplicar em silêncio; definir se `soreness=5` isolado permanece só no Hooper ou se a UI pergunta dor focal; documentar a decisão em tabela de comportamento e teste.
   - Condutas determinísticas: dor focal ≥3/10 ou alteração da passada ou piora no dia seguinte ⇒ não aumentar carga; reduzir/rebaixar sessão; no Começo repetir semana em vez de avançar; cópia de segurança sem diagnóstico, sem prescrever tratamento; se persistir, orientar avaliação (`R-SAFE-01`/§9.2). Não usar dor para diagnosticar lesão.
   - Interações: readiness (`soreness` Hooper continua; novo sinal não entra duas vezes no score), `QualityGate`, `DailyPrescriptionEngine`, `VolumeProgression` (bloquear aumento), `StartToRunCoordinator` (avanço/repetição), `SessionClosureReason`/`CompleteSession` (se aplicável), export/reset.
   - UI/UX: campos opcionais, alvos de 48 dp, TalkBack, linguagem não culpabilizadora; impacto em draft/check-in salvo; nenhuma obrigatoriedade de responder além das quatro perguntas atuais.
   - `ruleId`/`evidenceId`/`confidence`: `R-START-02` + `R-SAFE-01`/§9.2; definir se há `EV-*` novo (não inventar evidência; se for consenso/regra de segurança, declarar como já feito para `R-SAFE-01`). Entrada no `ExplanationCatalog` e `ContentVocabularyTest`.
   - Schema v30 aditivo, migração testada 1→30, sem `fallbackToDestructiveMigration`; export/reset; `DATA_MODEL.md`/`PRIVACY` se aplicável.
2. Atualizar `SPORTS_SCIENCE.md` (§9.2, §14 `R-START-02`, versão), `DATA_MODEL.md`, `DECISIONS.md`; pedir aceite explícito do usuário 0 antes de T-40.
3. `python3 tools/check_docs.py` verde.

**Não faz:** implementar código/UI/migração (T-40); criar diagnóstico ou prescrição de tratamento; substituir o Hooper; adicionar `talkTest`/`runningSec` sem decisão própria (podem ficar para Fase B).

**Critério de saída:** ADR 0091 aceito; tabela de gatilhos e comportamento definida; decisão sobre `soreness=5` isolado documentada; schema v30 especificado; `check_docs.py` verde.

---

### T-40 — P0-3b: implementar `R-START-02` (dor/tolerância), schema v30, UI e regras

**Status:** ☑ concluída em 20/12/2026 — `R-START-02` implementada conforme o ADR 0091 aceito: campos opcionais nullable no check-in diário + schema Room **v30** (`MIGRATION_29_30`, cadeia 1→30, export/reset), `PainTolerance` ortogonal à prontidão lido por gate/prescrição/volume/Começo, UI opcional sempre visível (rascunho de 7 dias sem dor; histórico só do respondido), catálogo com `R-START-02` e Coach sem valor bruto novo; bumps `daily-prescription-v13`/`weekly-plan-v20`; prontidão e `PlanningFingerprint` intactos; sem peso/altura/IMC (M-11 até a T-41)
**Quando:** Após T-39 · **Quem:** Agent · **Depende de:** T-39
**Origem:** P0-3; C-16; D-04; I-07; N-10.

**Faz (TDD primeiro):**
1. Modelo: atualizar `DailyCheckIn` (ou modelo definido no ADR), `DailyCheckInEntity` (Room v30, colunas nullable com default), `CheckInRepository` mapping, `UserDataRepository` export/reset, `MeuCoachDatabase` + `DatabaseMigrationsV30` + migração 1→30 testada.
2. Domínio puro: `PainTolerance`/avaliador de `R-START-02` (entrada: dor focal 0–10, passada, piora no dia seguinte; saída: permitido/manter/reduzir/descansar/repetir semana) com testes de tabela: cada gatilho isolado, combinações, `null`/legado, `soreness=5` isolado conforme ADR, sem diagnóstico.
3. Integração: `DailyPrescriptionEngine` (não aumenta; reduz/rebaixa para fácil/descanso quando indicado; cita `R-START-02`/`R-SAFE-01`; rationale/confiança), `QualityGate` (sem qualidade em dor relevante), `VolumeProgression`/`WeeklyPlanGenerator` (bloqueia aumento de volume), `StartToRunCoordinator` (repete semana em vez de avançar quando o gatilho ocorrer na semana, conforme ADR), `SessionClosureReason`/`CompleteSession` se o ADR exigir. Bumps de `ENGINE_VERSION` (`daily-prescription-v12` → v13; `weekly-plan` se mudar plano semanal).
4. UI: `CheckInScreen`/`CheckInViewModel` campos opcionais com alvos 48 dp/TalkBack; `CheckInForm.toCheckIn`; histórico; copy; testes de UI/Compose e TalkBack; atualizar goldens de screenshot só após revisão visual.
5. Catálogo/copy: `ExplanationCatalog` com `R-START-02`; `ContentVocabularyTest`/`ForbiddenVocabularyTest` verdes; revisar `CoachFactPack`/Coach para não vazar/duplicar dado sensível sem consentimento; `WeeklyReview` diário se aplicável.
6. Docs: `SPORTS_SCIENCE.md` (§9.2/§14, versão), `DATA_MODEL.md`, `TESTING.md`, `PROGRESS.md`; `check_docs.py`.

**Não faz:** diagnóstico; obrigar preenchimento extra; substituir `soreness`/Hooper; usar peso/IMC; adicionar `talkTest`/`runningSec` sem escopo próprio.

**Critério de saída:**
- Testes de tabela verdes para ≥3/10, alteração da passada, piora no dia seguinte, `null`/legado, `soreness=5` isolado; nenhum diagnóstico na copy; regra citada nos planos/prescrições afetados; migração 1→30 verde.
- `./gradlew check`, `spotlessCheck`, `koverVerify`, `check_docs.py` verdes; goldens revisados; nenhum dado real.

**Comandos:** `./gradlew :core:model:test :core:domain:test :core:data:test` (classes afetadas) · `./gradlew :app:testDebugUnitTest --tests "*CheckIn*" --tests "*Today*"` · `./gradlew check` · `./gradlew spotlessCheck` · `./gradlew koverVerify` · `python3 tools/check_docs.py`.

---

### T-41 — P1-1: decisão de produto/ADR sobre IMC e contexto de massa

**Status:** ☑ concluída em 20/12/2026 — **decisão explícita do usuário 0 via ferramenta de decisão: manter o ADR 0087 sem diferenciação por IMC (M-11 "IMC não é gate" segue vigente e reafirmado)**; registrado em `DECISIONS.md` 2.35 + decisão menor, nota de reafirmação no ADR 0087, `SPORTS_SCIENCE.md` 1.50 (§4.1/§9.4) e `DATA_MODEL.md` 2.17; nenhum código usará IMC/BSA/peso em dose, roteamento, pace, FC, zonas ou calor; T-41b não se aplica (só existiria se emendado) e nenhum código foi implementado nesta sessão somente docs/ADR. T-42 liberada para começar após P0; T-43 no ramo genérico.
**Quando:** Após P0 (recomendado após T-40) · **Quem:** Usuário 0 + Agent · **Depende de:** T-40 (recomendado)
**Origem:** P1-1; R-01 (metade IMC)/R-03; N-08; ADR 0087 M-11; E-01/E-02/E-06/E-18..E-20.

**Decisão:** manter o ADR 0087 (IMC nunca diferencia dose/roteamento) **ou** emendá-lo para permitir “contexto suave” com limites escritos.

**Recomendação desta auditoria:** **manter o ADR 0087** por enquanto. As correções de P0 já atacam o risco real (dose inicial, dor/tolerância, baixo impacto opcional) sem usar IMC; a evidência é observacional, específica por lesão e não sustenta gate. Se o usuário quiser contexto de massa, registrar ADR novo/emenda com: `BodyMassContext` com `null` ausente; escopo limitado (ex.: apenas sugestão de dose inicial em novato com IMC≥30 + calor), nunca pace/FC/zonas; bump de `PlanningFingerprint.Version`/`DailyPrescriptionHash`; regra/evidência `LIMITED`; testes 60 vs 100 kg mostrando zonas idênticas e diferença só onde o ADR permite; revisão antiestigma/UX; `SPORTS_SCIENCE`/`DATA_MODEL`/`PRIVACY`.

**Faz:**
- Registrar a decisão em `DECISIONS.md` e ADR 0087 (nota de reafirmação) ou criar ADR 0093/0094 (próximo livre) se emendar; atualizar `SPORTS_SCIENCE §9.4`/§4.1 e docs.
- Se emendar: especificar em tarefa separada (T-41b, condicional) os arquivos/testes de implementação; **não** implementar no mesmo PR sem spec.
- Se manter: registrar explicitamente que nenhum código usará IMC/BSA/peso em decisão; P1-2/P1-3 genéricos podem seguir.

**Não faz:** implementar `BodyMassContext`/IMC no motor sem ADR aceito; gate rígido; prescrição de emagrecimento.

**Critério de saída:** decisão registrada e aceita; docs alinhados; `check_docs.py` verde; nenhum código tocado.

---

### T-42 — P1-2: alternativa opcional de baixo impacto

**Status:** ☑ concluída em 20/12/2026 — ADR 0092 aceito explicitamente pelo usuário 0 (pacote integral via ferramenta de decisão) e implementado: oferta por dia no Hoje somente com aceite (recusável sem penalidade, desfazer antes de concluir) para sessão prescrita fácil/longa fora do Começo, mesma duração, bloco `WALK` só com RPE 3, marcador `lowImpact` na execução (schema v31), minutos fora de `StrongRun`/`strongMinutes` e nomeados separadamente na revisão semanal (`lowImpactMinutes`); bump `daily-prescription-v14`, nova `R-PLAN-16` (`LIMITED`, só evidências existentes); sem peso/IMC, sem bicicleta/água (Fase B); `StrongRun`/gates intactos; goldens sem regeneração em massa (drift pré-existente do Hoje 71→73 não tocado)
**Quando:** Após P0; ADR 0092 · **Quem:** Agent · **Depende de:** T-36, T-40
**Origem:** P1-2; R-04; C-17; N-13; E-21; ADR 0024/0050.

**Contexto/evidência:** não há sessão/modalidade/copy de baixo impacto; esteira existe só como dica de qualidade/calor; `ActivityModality` só tem `OUTDOOR/TREADMILL/UNKNOWN`; corrida em esteira não é “baixo impacto” (N-13). Evidência de prevenção por exercício é equívoca (E-21); biomecânica de descarga é plausível, mas não é prova de prevenção.

**Faz (TDD primeiro):**
1. ADR 0092 — opção de baixo impacto: escopo MVP recomendado = **caminhada inclinada/esteira em caminhada** como alternativa opcional a parte do volume fácil/longo, com contagem separada de “minutos de corrida” vs “minutos aeróbios/baixo impacto”; bicicleta/água profunda ficam para ADR/Fase B de modalidade (não adicionar `ActivityModality` sem decisão). Não contar como `StrongRun`/`strongMinutes`; não desbloquear qualidade; usuário pode recusar sem penalidade; não prescrever musculação.
2. Domínio/estrutura: `SessionRole`/`WorkoutTemplate`/`WorkoutStructure`/`BlockKind`/targets e/ou `ActivityModality` mínimos; `WeeklyPlanGenerator`/`DailyPrescriptionEngine`/`WorkoutRecommender`; UI de escolha/registro; export se necessário.
3. Copy: sem julgamento, sem diagnóstico; explicar que é opção de menor impacto, não superior para performance; cita regra/evidência/confiança; `ExplanationCatalog`, testes de vocabulário.
4. Testes: substituição só quando usuário opta; minutos separados em relatórios/volume; `StrongRun`/progressão de volume de corrida intactos; ausência de escolha mantém comportamento atual; `null`/sem peso não penaliza.
5. Docs: `SPORTS_SCIENCE` (§8/§9.4/§14, versão), `DATA_MODEL` se houver campo, `TESTING`, `PROGRESS`, `ROADMAP`; `check_docs.py`; bump de engines se plano/prescrição mudarem; goldens após revisão visual.

**Não faz:** bicicleta/água sem ADR de modalidade; prescrever musculação; contar baixo impacto como volume forte de corrida; substituição automática; usar IMC/peso.

**Critério de saída:** opção funciona e é recusável; minutos de corrida separados; `StrongRun`/gates intactos; testes/check/spotless/kover/docs verdes.

---

### T-43 — P1-3: calor — reforço de copy/medida em `HOT` (condicional a T-41)

**Status:** ☑ concluída em 20/12/2026 — ramo genérico da T-41 (ADR 0087 mantido, M-11 reafirmado): somente copy/medida genérica em `HOT` (sombra/início do dia/água estática do ADR 0029 nomeando o `R-PLAN-07` vigente — pace +3%/RPE, FC/RPE como guia, esteira quando há acesso — na rationale do plano/sem-plano/Começo, no "Se estiver difícil" do briefing quando a prescrição carrega calor e "sem pace prescrito" na caminhada de baixo impacto aceita em dia `HOT`); nenhum número de alvo mudou além do `R-PLAN-07` vigente, sem bump de motor/schema, sem WBGT/percentual novo e sem contexto de peso/IMC/BSA; precedência autorreporte > forecast, override de esteira, pré-preenchimento do check-in e Começo com self-report `HOT` = caminhada intactos; goldens/screenshots sem regeneração (compare do Hoje/briefing conferido: só o drift pré-existente 71→73)
**Quando:** Após T-41 · **Quem:** Agent · **Depende de:** T-41
**Origem:** P1-3; R-05; C-20; E-18..E-20.

**Faz (conforme decisão de T-41):**
- Se ADR 0087 mantido: apenas melhorar copy/medida genérica em `HOT` (caminhada, sombra, início do dia, esteira como opção, FC/RPE como guia); **nenhum** contexto de peso/IMC/BSA muda decisão.
- Se T-41 emendar para contexto suave: usar contexto de tamanho corporal apenas para **reforçar copy/medida** (não bloquear, não ajustar fino de pace/BSA, não escolher fórmula de BSA como número prescritivo); evidência marcada `LIMITED`; `null` mantém comportamento atual; testes com/sem contexto provando que pace/FC/zonas não mudam.
- Atualizar `SPORTS_SCIENCE`, `TESTING`, `PROGRESS`; `check_docs.py`; sem schema novo salvo decisão explícita.

**Não faz:** bloqueio por IMC; ajuste fino de pace por BSA; prescrição de perda de peso; migração.

**Critério de saída:** testes com `null`/sem contexto = comportamento atual; com contexto (se permitido) só copy/medida; `HOT` nunca altera zonas/pace por massa; docs verdes.

---

### T-44 — P1-4: histórico de lesão prévia como contexto + copy de baixo peso (R-06)

**Status:** ☑ concluída em 20/12/2026 — ADR 0093 aceito explicitamente pelo usuário 0 (pacote integral via ferramenta de decisão) e implementado: campo opcional nullable no perfil `recentRunningProblem` (schema **v32** aditivo `MIGRATION_31_32`, export/reset, pergunta tri-estado no onboarding/editar perfil sem local/data/diagnóstico) usado **só como contexto/copy** na prescrição diária planejada não-descanso (`R-SAFE-04` `LIMITED`, nova `EV-LINDMAN-2025` só pela direção problema prévio — braço IMC nunca usado, M-11; menção à caminhada de baixo impacto só em dia fácil/longo, sem mudar a oferta da T-42); nenhum número/gate/hash/fingerprint mudou (`null`/`false` = comportamento atual, testado), sem bump de motor e sem valor bruto no Coach; baixo peso segue não detectado (sem cálculo de IMC) com só a linha estática descritiva no perfil + §9.4 honesto (`R-SAFE-02/03`); sem-plano/Começo/semanal fora desta fatia (limitação documentada no ADR)
**Quando:** Após T-40/T-41 · **Quem:** Agent · **Depende de:** T-40, T-41
**Origem:** P1-4; R-06; E-06; I-06; AGENTS.md regra 7 / R-SAFE-02/03.

**Faz (TDD primeiro):**
1. ADR/decisão de dados: campo opcional de lesão prévia/recorrente (perfil ou check-in, a definir; não usar como diagnóstico nem gate clínico; ausência = `null`, sem penalidade). Se schema mudar, usar próximo Room livre (v30 se T-40 já usou; senão verificar) com migração aditiva testada/export/reset.
2. Usar apenas como contexto combinado (ex.: cautela de dose inicial/baixo impacto/copy quando houver relato), nunca como gate automático de qualidade/descanso sem regra e ADR; citar regra/evidência/confiança (`E-06` não está no catálogo `EV-*`; se citar, adicionar evidência ao catálogo com metadados/DOI e `check_docs`/`evidence_metadata`, ou usar regra de produto declarada).
3. Copy de baixo peso (R-06): não celebrar perda de peso, não prescrever déficit/dieta; copy educativa não diagnóstica se aplicável, respeitando `R-SAFE-02/03`.
4. Testes: ausência não penaliza; campo não bloqueia sozinho; sem diagnóstico; `check`/`spotless`/`kover`/`check_docs`.

**Não faz:** gate clínico, diagnóstico, prescrição nutricional, promessa de prevenção de lesão.

**Critério de saída:** campo opcional não penalizante; uso apenas como contexto/copy registrado; testes e docs verdes.

---

### T-45 — P2-1: `BodyMeasurement` / Health Connect `WeightRecord` (condicional)

**Status:** ☐ pendente (só com uso longitudinal comprovado)
**Quando:** Após T-41 se o ADR permitir uso longitudinal de peso · **Quem:** Agent · **Depende de:** T-41 (decisão que permita)
**Origem:** P2-1; R-07; C-04/C-19; DATA_MODEL:60/440-442.

**Faz:** ADR/schema (próximo livre; provavelmente v31), `BodyMeasurement`/`WeightRecord`/`BodyFatRecord` opcional com consentimento Health Connect, migração testada sem `fallbackToDestructiveMigration`, export/delete, média móvel para tendência, `null` não penaliza; privacidade/`DATA_MODEL`/`TESTING`/`PRIVACY`; testes. Só se houver caso de uso longitudinal claro; não é pré-requisito de P0/P1.

**Não faz:** sincronizar peso sem consentimento; usar peso para prescrição sem ADR; criar meta de peso/perda.

**Critério de saída:** migração 1→N testada; export/delete/consentimento testados; `null`/ausência sem penalidade; docs verdes.

---

### T-46 — P2-2: estimativa de kcal (condicional; preferir adiar)

**Status:** ☐ pendente (adiar)
**Quando:** Só com caso de uso concreto aprovado · **Quem:** Agent + decisão de produto
**Origem:** P2-2; R-08; C-18; E-15..E-17.

**Faz:** se aprovado, equação validada citada com fonte, cálculo puro testado, rótulo “estimativa”, nenhuma meta nutricional/déficit em UI/Coach; atualizar docs/testes. Preferência: manter apenas kcal importada dos arquivos e não estimar nada neste ciclo.

**Não faz:** prescrição alimentar, meta de kcal, usar estimativa em decisão de treino.

**Critério de saída:** se adiado, registrar decisão; se implementado, teste da fórmula, rótulo de estimativa e ausência de meta nutricional.

---

## 5. Critérios de saída globais

### P0 concluído quando

- [ ] `BEGINNER` com 4×60 sem histórico **não** entrega 160 min; com 6×60 **não** entrega 250 min (valores definidos no ADR 0090); 3 dias 40/40/90 = 110 continua verde.
- [ ] Formado do Começo (inclusive manual-only) não parte do teto da agenda; ponte de longão 30→35→40→45 implementada e testada.
- [ ] `R-START-02` operacionalizado com dor focal/ passada/ piora no dia seguinte, reconciliado com `soreness` 1–5, sem diagnóstico, com testes de tabela e `ExplanationCatalog`.
- [ ] Nenhum uso de peso/altura/IMC/BSA em decisão de treino (`grep` em `core/domain/src/main` vazio); `weightKg`/`heightCm` nulos ou preenchidos não alteram o plano.
- [ ] `R-PLAN-14` emitida ou removida do catálogo ativo (sem estado silencioso).
- [ ] Auditoria original corrigida (N-01/N-04/N-06) e `SPORTS_SCIENCE §9.4`/`§4.1`, `DATA_MODEL`, `ADR 0087/0090/0091`, `TESTING`, `PROGRESS`/`ROADMAP` alinhados.
- [ ] `./gradlew check`, `./gradlew spotlessCheck`, `./gradlew koverVerify`, `python3 tools/check_docs.py` verdes; nenhum dado real no diff.

### P1/P2 concluídos quando

- [ ] Decisão de T-41 registrada; se ADR 0087 mantido, nenhum código de IMC/BSA em decisão; se emendado, ADR + bump de fingerprints/hashes + testes 60 vs 100 kg + revisão antiestigma.
- [ ] Baixo impacto opcional (T-42) com minutos separados e sem alimentar `StrongRun`; `T-43`/`T-44`/`T-45`/`T-46` com escopo/decisão registrados e testes próprios; nada de prescrição de emagrecimento/dieta/musculação.
- [ ] Efeito clínico/uso real permanece **NÃO VERIFICÁVEL** sem piloto (ADR 0087), registrado como tal.

---

## 6. O que NÃO fazer neste ciclo

- Não criar gate rígido por IMC; não usar IMC/BSA/peso para dose ou roteamento sem ADR/aceite explícito (T-41).
- Não ajustar pace, FC ou zonas por kg; não criar “carga articular por kg” ou fórmula de risco individual.
- Não prescrever perda de peso, déficit calórico, dieta ou musculação (força é rotina do usuário; única copy educativa de hidratação segue ADR 0029).
- Não duplicar `painScale` e `soreness` sem reconciliação M-7; não transformar dor em diagnóstico.
- Não implementar `R-PLAN-14`/ponte “pela metade” silenciosamente; não deixar catálogo com regra sem emissor.
- Não usar `fallbackToDestructiveMigration`; não commitar dados reais de saúde, `fixtures/private/`, `docs/private/` ou `_audit_backup/`.
- Não declarar prevenção de lesão ou efeito clínico sem piloto; não citar `E-18` com N errado (usar 5.035 ou explicitar a população-fonte).

---

## 7. Como usar (instrução para o agent, colar no início de cada sessão)

```text
Leia AGENTS.md, docs/PROGRESS.md, docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md e docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md.
Execute SOMENTE a tarefa T-XX indicada, na ordem/dependências da fila.
Não mude escopo, não commite, não altere código fora do "Faz" da tarefa.
TDD quando aplicável: escreva o teste que falha antes do código.
Não use peso/altura/IMC/BSA em decisão sem ADR aceito (T-41).
Não commite dados reais de saúde; use cenários sintéticos.
Ao fim: rode os comandos do "Critério de saída", atualize docs/PROGRESS.md
(e ROADMAP.md se a tarefa mexer nele) e reporte o que faltou.
```
