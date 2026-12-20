# ADR 0090 — Dose inicial e ponte pós-Começo sem peso

**Status:** Aceito em 20/12/2026 pelo usuário 0 (T-36/P0-4, aceite explícito via ferramenta de decisão) — T-37 (dose inicial, `R-PLAN-15`, `weekly-plan-v18`) e T-38 (ponte pós-Começo + limpeza de `R-PLAN-14`, `weekly-plan-v19`) implementadas em 20/12/2026; nenhum código na sessão de aceite (T-36).
**Data:** 2026-12-20
**Escopo:** política de dose inicial para `NO_HISTORY`, ponte pós-Começo 25→30→35→40→45 e destino de `R-PLAN-14`, sem peso/altura/IMC/BSA. Nenhum código de produção nesta sessão; implementação em T-37/T-38.
**Relacionados:** ADR 0087 (fase Começo, Fase A/B e M-11 "IMC não é gate"), ADR 0045/0067 (piso e rampa do longão), ADR 0038/0050 (progressão por volume real e gates), ADR 0044/0046/0088 (qualidade, carga e semana da prova), ADR 0031/0028 (fingerprint e replanejamento), `SPORTS_SCIENCE.md` §3/§4.1/§8/§9.4/§14.
**Origem:** T-36 de `docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md` (P0-4, R-09); `docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md` (V-01, K-01..K-07, I-02/I-04, N-01/N-03..N-08, D-01..D-05); `docs/AUDITORIA_PESO_CORPORAL_2026-12-20.md`.

---

## 1. Contexto

- `core/domain/src/main` não lê `weightKg`, `heightCm`, IMC, massa corporal, gordura ou massa magra (grep vazio na reauditoria; `C-01`/`K-01`). Peso e altura são opcionais, descritivos no perfil/export e não entram em fingerprint, hash, zonas, carga, prontidão ou plano (`C-02..C-07`, `I-01`).
- O ADR 0087 está vigente e decide que **IMC não é gate** (M-11; §9.4). Qualquer diferenciação de dose/roteamento por massa corporal é uma decisão de produto nova, fora do P0 — depende de T-41, com ADR/emenda explícita, bump de fingerprint/hash, evidência `LIMITED`, revisão antiestigma e testes 60 vs 100 kg mostrando o que muda e o que não muda.
- Hoje, sem referência de volume utilizável (`NO_HISTORY`), `VolumeProgression.decide` devolve `availabilityCeilingMinutes` (`VolumeProgression.kt:88-102`). O gerador monta as sessões da agenda, com piso de longão 45/60 min, strides de 25 min e fácil de até 60 min, e `applyLongRunHonesty` trunca as demais sessões para a duração do longão. A reauditoria reproduziu por execução: iniciante sem histórico com 4×60 recebe **160 min/semana** (`25+45+45+45`) e com 6×60 recebe **250 min/semana** (`25+45×5`); o teste existente de 3 dias 40/40/90 = **110 min** (`25+40+45`) é o caso conservador a preservar.
- Após a formatura do Começo, a semana 12 tem **105 min totais** (3×35) e **75 min correndo** (3×25) (`StartToRun.kt:130`; `StartToRunWeekGenerator.kt:20`). Sessões `MANUAL` não são volume forte (`SessionExecution.kt:20`; `VolumeReferenceProjection.kt:42`): um formado **manual-only** sem atividades importadas cai em `NO_HISTORY` e pode saltar para o teto da agenda. A ponte 25→30→35→40→45 está documentada no ADR 0087 §2.2 e em `R-PLAN-03 v3`, mas não está no gerador padrão (`C-14`); `R-PLAN-14` só existe no `ExplanationCatalog` (`ExplanationCatalog.kt:150-153`), sem emissor.
- A reauditoria mostrou que a evidência externa sustenta começar conservador em novatos com IMC elevado (`E-02`, `E-03`, ambas limitadas) e não valida um limiar exato em minutos nem uma taxa universal de progressão (`E-11`, `E-12`). Não há fórmula validada de dose por kg; o peso não deve virar critério de dose no P0. Os tetos propostos abaixo são **convenção de produto `LIMITED`, calibrável no piloto**, sem alegação fisiológica.
- `R-START-02` (dor ≥3/10, alteração da passada ou piora no dia seguinte) está no catálogo documental e ausente do motor/`ExplanationCatalog` (`D-04`); fica para T-39/T-40 (ADR 0091), sem ser antecipada aqui.

## 2. Decisão

### 2.1 Princípio: P0 sem peso/altura/IMC/BSA e ADR 0087 vigente

T-37 e T-38 não leem nem introduzem `weightKg`, `heightCm`, IMC, BSA, `BodyMassContext` ou qualquer proxy de massa corporal em decisão de treino. O ADR 0087 permanece vigente, inclusive M-11 ("IMC não é gate"), até decisão explícita em T-41. Nenhum campo novo de peso/altura é criado e o `grep` de massa/altura em `core/domain/src/main` continua vazio.

### 2.2 Dose inicial para `NO_HISTORY` (`R-PLAN-15`, `LIMITED`)

Aplicada somente quando `VolumeProgression.decide` devolve `VolumeGrowthBlock.NO_HISTORY` (nenhuma referência de volume forte utilizável nas últimas 4 semanas). Semanas especiais (deload, taper, prova, recuperação) mantêm sua precedência e regras atuais; a disponibilidade continua teto rígido (`min` com a agenda). Quando houver referência forte utilizável, valem normalidade e gates de `R-PLAN-01 v2` (+6%), sem o teto inicial por cima.

Teto semanal inicial por experiência declarada e agenda (sem peso/IMC):

| Experiência | Teto semanal inicial (`NO_HISTORY`) |
|---|---|
| `BEGINNER` | **110 min/semana** |
| `INTERMEDIATE` | **160 min/semana** |
| `ADVANCED` | **200 min/semana** |

- **Âncora do iniciante:** 110 min preserva exatamente o teste existente `builds a conservative beginner week` (3 dias 40/40/90 → strides 25 + fácil 40 + longão 45 = 110). Os valores de intermediário/avançado são tetos arredondados da mesma convenção de produto, calibráveis no piloto; não são limiares fisiológicos nem derivam de IMC/peso.
- **Sem teto separado de número de dias:** os dias disponíveis continuam virando sessões. O teto de minutos é aplicado via `fitToVolume`, preservando os pisos executáveis: longão 45 min (`BEGINNER`/`INTERMEDIATE`) ou 60 min (`ADVANCED`), fácil 20 min, qualidade 25 min e **strides/estrutura fácil protegidos em 25 min** (`MICRO_DOSE_MIN`, para não quebrar a estrutura executável). Se a soma dos pisos já exceder o teto inicial, a semana fica como **"semana mínima" declarada acima do teto**, com rationale/copy nomeando o teto e a soma dos pisos — mesmo padrão de honestidade do taper/ADR 0045 §2.4. Exemplos: `BEGINNER` 4×60 → pisos 45+25+20+20 = **110** (não 160); `BEGINNER` 6×60 → pisos 45+25+4×20 = **150** (não 250), declarado como semana mínima; `BEGINNER` 5×60 → 45+25+3×20 = **130** declarado. Nenhum dia é descartado silenciosamente; se o piloto mostrar necessidade de um teto de dias (ex.: 4 dias), isso será decisão/ADR próprio.
- **Regra e confiança:** nova regra `R-PLAN-15` no catálogo de regras e no `ExplanationCatalog` (T-37), `LIMITED — convenção de produto, calibrável no piloto`, citando apenas evidências já existentes (`EV-ACSM-2018` — "start low and go slow"; `EV-INJURY-2015` — incidência em novatos; `EV-RELPH-2023` como contexto de programas de iniciante). Nenhuma evidência/DOI novo é inventado; a confiança do plano em `NO_HISTORY` continua `LOW`. Não se atribui aos tetos um limiar validado por `E-02`/`E-03`.
- **Sem alterar:** `fitToVolume` em semanas com histórico, piso/rampa do longão, `applyLongRunHonesty`, disponibilidade como teto rígido, gates de +6%, qualidade do iniciante (`R-PRESC-04`) e regras especiais de taper/prova/recuperação. A proteção de estrutura fácil em 25 min no fit inicial não muda o piso genérico de 20 min para fáceis sem estrutura.

### 2.3 Ponte pós-Começo 25→30→35→40→45

- **Marco persistido:** `StartToRunState`/`StartToRunStore` (DataStore Preferences) ganham `graduatedOn: LocalDate?` (chave `graduatedOn`, ISO `yyyy-MM-dd`), gravado apenas na formatura: `StartToRunCoordinator.refresh` ao graduar na semana 12 com ≥2/3 (`StartToRunProgress.evaluate`) e `graduateByContinuousRun` na formatura antecipada por 25 min contínuos. `start()` limpa a data ao iniciar nova fase; `stopStart()` (opt-out explícito) não é formatura e mantém `graduated=false`/`graduatedOn=null`; `reset()` continua limpando o DataStore. O export local (T-38) passa a incluir `graduatedOn` (nullable); sem mudança de schema Room (continua v29; v30 fica reservado para T-40).
- **Derivação determinística:** a ponte é derivada apenas de `graduatedOn` e do `weekStart` planejado, nunca de peso/IMC. A âncora é a segunda-feira `nextOrSame(MONDAY)` de `graduatedOn`: semanas de ponte 1..4 = âncora + 0..3 semanas, com alvo/limite de longão **30, 35, 40, 45 min** (+5 min/semana ×4; 25 é a corrida contínua de 25 min já atingida na formatura). Se a formatura ocorrer no meio da semana, os dias restantes daquela semana civil usam a base 25 min (sem salto para 45) até a âncora. Depois da semana 4, volta à regra normal do iniciante (piso 45 + +10 min/semana sobre o último longão normal real/planejado, ADR 0067/`R-PLAN-03 v3`); os longões da ponte contam como referência planejada no `LongRunReferenceResolver` (não marcar as semanas de ponte como especiais).
- **Condição de aplicação:** a ponte vale para `BEGINNER` recém-formado em `NO_HISTORY` (manual-only ou sem referência forte utilizável). Se atividades importadas já fornecerem referência forte utilizável, vale a referência normal, sem ponte indevida. A ponte não usa `weightKg`/`heightCm`/IMC/BSA.
- **Interação com pisos e disponibilidade:** nas semanas de ponte, o piso efetivo do longão é o próprio alvo da ponte (30/35/40/45), exceção escopada ao piso normal 45 do iniciante (ADR 0087 §2.2); a disponibilidade continua teto rígido e o restante dos pisos (fácil 20, strides/estrutura 25) e `applyLongRunHonesty` são respeitados. Se a agenda não comportar o alvo da ponte, o longão fica limitado pela agenda com copy honesta (sem prometer 45 ou "Longão" de piso normal). Nas semanas de ponte sem histórico forte, o teto inicial de T-37 continua valendo para o volume semanal (a primeira semana pós-formatura não parte do teto da agenda; ex.: 4×60 manual-only entrega 110 min, com longão 30/35/40/45 evoluindo dentro do teto).
- **Propagação:** `graduatedOn`/semana da ponte viajam via `StartToRunStore` → `TodayViewModel`/`TodayPreviewGenerator` → `WeeklyPlanInput` e `ReplanContextBuilder` → `ReplanInput`; entram no canonical/`inputsHash` do replan (como `startToRunWeek`) para invalidar sugestão quando a semana da ponte avança. Sem schema Room e sem mudar `PlanningFingerprint.VERSION` (o perfil não muda).
- **Legado:** estado com `graduated=true` e `graduatedOn=null` (formatura anterior a esta implementação) não inventa data nem aplica ponte; segue a regra normal. A data só é gravada em novas formaturas. O campo `startToRunWeek` do plano não é afetado.

### 2.4 `R-PLAN-14`: remover do catálogo ativo enquanto não houver emissor; Fase B

**Decisão:** `R-PLAN-14` é removida do `ExplanationCatalog` ativo na T-38 enquanto não houver emissor no motor; não existe estado intermediário de regra catalogada sem quem a emita. Ela permanece documentada em `SPORTS_SCIENCE.md` §14 e no ADR 0087 §2.3/§2.7 como **Fase B — não implementada/sem emissor ativo**, até que existam os sinais de gate (RPE ≤6, talk test e ausência de dor) reconciliados com o check-in (T-39/T-40) e uma tarefa/ADR própria decida implementá-la com emissor e testes. Não implementar `R-PLAN-14` junto com T-38 nesta fase.

**Alternativa rejeitada:** implementar `R-PLAN-14` em T-38 exigiria talk test/`runningSec`/dor operacionais que hoje não existem (captura de dor é grosseira, `C-16`; `GUIDED`/`runningSec` é Fase B do ADR 0087) e misturaria escopo com T-39/T-40; a decisão de Fase A/B do ADR 0087 já colocava `R-PLAN-14` na Fase B, e manter a entrada sem emissor é drift silencioso.

### 2.5 Critérios de aceite, testes/goldens e docs por tarefa

**T-36 (esta sessão, somente docs/ADR):**
- ADR 0090 aceito explicitamente pelo usuário 0 e registrado em `DECISIONS.md`.
- Errata datada na auditoria cobrindo N-01/N-03..N-08 e K-02.
- `SPORTS_SCIENCE` §4.1/§9.4/§13/§14, `DATA_MODEL`, `ARCHITECTURE`, ADR 0087 e `PROGRESS` fiéis ao estado atual (sem prometer código inexistente).
- `python3 tools/check_docs.py` verde; nenhum `.kt`, teste, schema ou fixture alterado.

**T-37 (P0-1, dose inicial):**
- Testes TDD novos/atualizados em `WeeklyPlanGeneratorTest`/teste puro da política (`InitialDosePolicy` ou equivalente): `BEGINNER` 4×60 sem histórico → **110 min** (não 160; strides 25 + 2×20 + longão 45); `BEGINNER` 6×60 → **150 min** em semana mínima declarada (não 250), com rationale nomeando teto/pisos; teste existente 3 dias 40/40/90 = **110** permanece verde; `INTERMEDIATE` 4×60/6×60 limitados a **160** e `ADVANCED` 4×60/6×60 limitados a **200** (com pisos/agenda aplicáveis); `weightKg`/`heightCm` nulos vs preenchidos produzem o mesmo plano; disponibilidade continua teto; strides mantém 25 min e estrutura executável; semanas especiais e gates de +6% intactos; `R-PLAN-15` catalogada, emitida com evidências existentes e confiança `LOW`.
- `WeeklyPlanGenerator.ENGINE_VERSION`: `weekly-plan-v17` → **`weekly-plan-v18`**.
- Atualizar goldens afetados somente após revisão do diff (não regenerar em massa); provável impacto em cenários `NO_HISTORY` de iniciante/intermediário/avançado, a conferir.
- Docs a atualizar: `SPORTS_SCIENCE.md` (§8.3/§8.5/§8.8/§14 `R-PLAN-15`, versão), `ARCHITECTURE.md`/`DATA_MODEL.md` (versão do motor), `TESTING.md` (total `@Test`), `PROGRESS.md`; sem schema/migração.

**T-38 (P0-2, ponte e limpeza de `R-PLAN-14`):**
- Testes TDD: `StartToRunStore`/`StartToRunCoordinator` gravam `graduatedOn` na formatura por 12 semanas (≥2/3) e por 25 min contínuos; `stopStart` não grava; legado `graduated=true` sem data não aplica ponte; export inclui `graduatedOn` nullable; `BEGINNER` manual-only formado com 4×60 não parte do teto da agenda; sequência de longão **30→35→40→45** nas semanas 1..4; disponibilidade menor limita com copy honesta; atividades importadas fortes geram referência normal sem ponte indevida; peso/altura nulos vs preenchidos não mudam nada; preview/replan carregam a semana da ponte e invalidam quando ela avança; `R-PLAN-14` ausente do `ExplanationCatalog` ativo e nenhum plano a emite; `ContentVocabularyTest`/testes de catálogo verdes.
- Golden novo de transição (ex.: `G-START-BRIDGE-01`) congela formado manual-only 4×60 sem teto da agenda e a sequência 30/35/40/45; `G-START-01/02` permanecem; demais goldens afetados revisados antes de regenerar.
- `WeeklyPlanGenerator.ENGINE_VERSION`: `weekly-plan-v18` → **`weekly-plan-v19`** (após T-37; se T-37 não estiver aplicada, o número deve ser confirmado contra o código no início da T-38).
- Docs a atualizar: `SPORTS_SCIENCE.md` (§8.5/§8.8/§14 `R-PLAN-03 v3` e `R-PLAN-14` como Fase B, versão), ADR 0087 (nota de implementação/estado), `ARCHITECTURE.md` (§6.7: `graduatedOn` e ponte implementada; fora da Fase A só o que resta), `DATA_MODEL.md` (estado local/export; sem schema), `TESTING.md`, `PROGRESS.md`; sem schema Room (v29 permanece; v30 reservado para T-40).

### 2.6 Alternativas consideradas

1. **Manter o teto da agenda para `NO_HISTORY`.** Rejeitada: reproduz 160/250 min no iniciante sem histórico; o problema central da auditoria/P0 é a dose inicial, não a taxa de progressão.
2. **Aplicar o teto inicial também quando há histórico forte.** Rejeitada: descartaria dose demonstrada e gates de +6% (`R-PLAN-01 v2`, ADR 0050); o teto é só para ausência de referência.
3. **Limitar também o número de dias (ex.: 4 dias) no `NO_HISTORY`.** Rejeitada por ora: descartar dias disponíveis muda a semântica da agenda e a UI sem necessidade comprovada; a "semana mínima" declarada segue o padrão já existente do taper e mantém o teto explícito. Reavaliar no piloto; se necessário, decisão/ADR próprio.
4. **Usar peso/altura/IMC/BSA ou `BodyMassContext` na dose/roteamento.** Rejeitada no P0: conflita com o ADR 0087 M-11 ("IMC não é gate"), depende de T-41, teria pseudo-precisão de IMC autorreportado e risco de estigma/iatrogenia; a evidência é observacional e não define limiar de dose.
5. **Implementar `R-PLAN-14` agora.** Rejeitada: faltam talk test/`runningSec`/dor reconciliados; era Fase B no ADR 0087; fica documentada sem emissor ativo.
6. **Derivar a ponte do peso ou de apenas `graduated` booleano.** Rejeitada: peso é proibido no P0; booleano sem data inventaria início de ponte para legado. A data persistida `graduatedOn` é observável e auditável.
7. **Tirar a âncora da semana civil da formatura.** Rejeitada: formatura no fim da semana pularia a semana 1 da ponte; a âncora na segunda-feira `nextOrSame(MONDAY)` garante 4 semanas civis completas e base 25 nos dias restantes da semana da formatura.

## 3. Evidência e confiança

- Classificação: **`LIMITED` — convenção de produto calibrável no piloto**. Os tetos 110/160/200 min e a ponte +5 min/semana ×4 não são limiares fisiológicos validados; são política conservadora de produto, revisável com dados do piloto (ADR 0087).
- A reauditoria registrou que `E-02`/`E-03` (fora do catálogo `EV-*`, não adicionadas aqui) sustentam começar conservador em novatos obesos, com desenhos limitados; `E-11`/`E-12` não validam 6%/10%/30%; `E-01` é observacional e não sustenta gate por IMC. O catálogo `§13` não ganha DOI nem `EV-*` inventado.
- Regras/evidências citadas no código: `R-PLAN-15` com evidências existentes (`EV-ACSM-2018`, `EV-INJURY-2015`, `EV-RELPH-2023`) e confiança `LOW`; ponte cita `R-PLAN-03 v3` (ADR 0067/0087). Sem diagnóstico, sem prescrição de emagrecimento/dieta/musculação.

## 4. Consequências

- **Positivas:** o iniciante sem histórico deixa de receber 160/250 min no plano semanal; a dose inicial passa a depender do que o usuário faz/declara (experiência e agenda), não do que pesa; o formado manual-only tem transição gradual e auditável (30→35→40→45) derivada de um marco persistido; `R-PLAN-14` deixa de existir no catálogo sem emissor; docs/auditoria ficam fiéis ao código atual.
- **Negativas/custos:** tetos e ponte são política de produto a calibrar no piloto; semana mínima de 6 dias no iniciante pode ficar acima de 110 (ex.: 150) por causa dos pisos — visível na copy, não silenciosa; o `NO_HISTORY` manual-only continua sem progressão de volume por tempo até a Fase B (`R-PLAN-14`), limitado ao teto inicial; `graduatedOn` exige atualização de export/testes do store na T-38; dois bumps de motor (v18 na T-37, v19 na T-38).
- **Limites:** nenhum uso de peso/altura/IMC/BSA em decisão (grep do domínio continua vazio); sem schema Room novo; sem promessa de prevenção de lesão ou efeito clínico (não verificável sem piloto, ADR 0087 §5).
- **Fora:** qualquer diferenciação por massa corporal (T-41), dor/tolerância (`R-START-02`, T-39/T-40), baixo impacto (T-42), histórico de peso/Health Connect `WeightRecord` (T-45), estimativa de kcal (T-46), `R-PLAN-14` completa (Fase B).

## 5. Critérios de aceite do ADR

- Usuário 0 aceitou explicitamente as decisões das seções 2.2, 2.3 e 2.4 em 20/12/2026; aceite registrado em `docs/DECISIONS.md` — **cumprido** (se não houvesse aceite, este ADR permaneceria Proposto e nenhum código seria alterado).
- T-37 e T-38 atendem aos testes/goldens/docs da §2.5 e aos critérios de saída globais do plano de ação (P0 sem peso; `python3 tools/check_docs.py`, `./gradlew check`, `spotlessCheck`, `koverVerify` verdes quando aplicável).
- Nenhum arquivo `.kt`, teste, schema ou fixture é alterado na T-36.
