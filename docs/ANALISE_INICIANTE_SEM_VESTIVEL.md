# ANÁLISE — Iniciante sem vestível no MeuCoach

- **Versão:** 1.2 (adendo §4.2: importação genérica de app de celular)
- **Data:** 14/12/2026 (v1.1 reconciliada pós-auditoria/re-auditoria; v1.0 em 13/12/2026)
- **Status:** proposta reconciliada; **nenhuma mudança de código foi feita**
- **Commit analisado:** `788d6344` (`feat(plano): UI e cancelamento da antecipação para hoje (ADR 0086 F3)`)
- **Árvore de trabalho:** `README.md` e `install.sh` tinham modificações não commitadas no momento da v1.0; elas **não** foram analisadas nem alteradas. Em 14/12/2026 essas modificações foram commitadas em `3b078636` (só `README.md`/`install.sh`/`docs/PROGRESS.md`; nenhum símbolo de F-01..F-12 muda). Ver DOC-02 reconciliado abaixo.
- **Reconciliação:** incorpora `docs/archive/AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md` com as correções de `docs/archive/REAUDITORIA_AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md` (F-04/F-05 reescritos, escada §8.2 recomputada, F-12 com fonte vigente, F-09 com 38 dp/âncora, split MODERATE/LIMITED substituído por exceção explícita proposta ao §3, formatura 25 min contínuos, semana 0 fora das 12). O que não mudou continua valendo; onde a reconciliação corrige, o bloco "Reconciliação 14/12/2026" diz o que era e o que passa a valer.
- **Nota 19/12/2026 (T-28/F-05):** o schema v29 foi consumido pela limpeza de sono legado (`MIGRATION_28_29`); as menções à proposta de schema v29 para a Fase B do Começo passam a valer para o próximo schema livre (v30). O restante da análise não muda.
- **Autor:** agente de análise (DeepSeek V4.1 Flash) em OpenCode.
- **Adendo 14/12/2026 (§4.2, E-14..E-16, R-15):** sub-perfil "corre com celular + app genérico" (ex. Strava). Achados F-13..F-15 auditáveis no mesmo padrão. Veredito: o arquivo genérico atual basta para o piloto; leitura de `ExerciseSession` fica para o F7/pós-piloto. **Nenhuma mudança na Fase A do ADR 0087.**
- **Escopo:** usuário sem relógio/vestível que está começando a correr; produto, motor, dados, UX, ciência e roadmap.
- **Fora de escopo:** implementação, teste em aparelho, dados reais de saúde, avaliação médica individual, promessa de resultado.

> **Como ler este documento.** Cada afirmação tem um tipo:
> - **F** = achado verificável no código/documentação deste repositório.
> - **E** = evidência científica externa, com limites declarados.
> - **R** = recomendação (julgamento de produto/engenharia, não fato).
> - **D** = decisão necessária.
> - **DOC** = achado documental menor (não é decisão).
> - **Q** = pergunta aberta para o auditor.
>
> Números de linha valem para o commit acima. Se o código mudar, use o símbolo citado (classe/função) e o comando de auditoria do Apêndice B.

---

## 1. Sumário executivo

O MeuCoach já foi desenhado para degradar com elegância: o check-in funciona sem wearable, o fácil sem LTHR é prescrito por RPE, o sRPE mantém a carga subjetiva viva e o motor nunca inventa pace/FC. **O que falta não é sensor; é uma fase de entrada e uma regra de progressão para quem só tem tempo e esforço.**

Os cinco fatos que sustentam a recomendação:

1. O plano atual **assume corrida contínua**: não existe template de caminhada-corrida, o mínimo por sessão é 20 min e o piso do longão é 45 min (`F-01`, `F-02`, `F-03`).
2. O caminho nativo de registro sem dispositivo — “fiz sem registro” (sem contar a importação de arquivo, que é fricção) — **conta adesão, mas não volume, carga ou zonas**; o próprio app avisa isso (`F-04`).
3. A progressão de volume e a qualidade exigem **carga objetiva** (`objectiveDataState == KNOWN`); sRPE “conserva, nunca libera aumento” (`F-05`). Sem FC/pace, o iniciante fica em manutenção eterna.
4. A evidência `GUIDED` existe no modelo, mas **`CompleteSession` a recusa** e não há `recordGuidedExecution`; o “Iniciar” é um cronômetro de prévia, sem intervalos e sem persistência (`F-06`).
5. O onboarding permite “começar sem relógio”, mas **não pergunta se a pessoa consegue correr 20 min seguidos** nem guarda um estágio de começo (`F-08`).

**Recomendação central:** criar uma fase **“Começo”** de 10–12 semanas, 3 sessões/semana, 15–35 min, de caminhada-corrida, com alvo por **tempo + conversa/RPE**, sem qualidade, sem longão e sem strides. O registro pode começar manual (adesão) e evoluir para uma **sessão guiada persistente** (`GUIDED`) que comprova tempo e permite progressão conservadora. GPS e cintas de FC ficam para depois do piloto. O detalhamento está em §8; o roadmap, em §9.

**O que este documento não prova:** que a fase “Começo” funciona no seu irmão. Ele propõe um desenho auditável e um piloto de 4 semanas para descobrir isso.

**Para o auditor — onde eu tenho mais e menos confiança:**
- **Mais forte (código):** F-04, F-05 e F-06. São invariantes/condições verificáveis; se estiverem errados, o documento precisa ser reescrito.
- **Mais frágil (julgamento):** a escada de 12 semanas, o valor de 15 min como mínimo, a estimativa de 5K em 16–20 semanas e o impacto quantitativo de F-09. São propostas, não fatos.
- **Mais consequente (decisão):** F-10 e §8.3. Se a progressão por tempo não puder ser classificada como `MODERATE` de forma honesta, a política `LIMITED` do §3 precisa de uma exceção explícita; não esconder isso.
- **Evidência mais sensível à generalização:** E-03 (C25K) e E-06 (Nielsen 2014). Ambas são observacionais/exploratórias e não devem ser lidas como lei.

### 1.1 Triagem por severidade

| Severidade | Achados | Por quê |
|---|---|---|
| **BLOCKER** | F-04, F-05 | Sem `GUIDED`/tempo, o volume não cresce; o manual não conta |
| **BLOCKER de produto** | F-01, F-02, F-03 | O plano prescrito é inexequível para um iniciante absoluto |
| **MAJOR** | F-06, F-07, F-08, F-10 | Sem captura, sem gate de calibração, sem estágio e sem política de força resolvida |
| **MINOR** | F-09, F-11, F-12, DOC-01, DOC-02 | Âncoras, interoperabilidade, UX e drift documental |
| **Oportunidade** | R-11, R-12 | GPS/Health Connect podem melhorar depois do piloto |

---

## 2. Método, fontes e limites

### 2.1 O que foi feito

- Leitura de `README.md`, `AGENTS.md`, `docs/PRODUCT.md`, `docs/ARCHITECTURE.md`, `docs/SPORTS_SCIENCE.md`, `docs/PROGRESS.md`, `docs/DECISIONS.md`, ADRs 0024/0026/0039/0045/0067/0085, `docs/GUIA_IMPLEMENTACAO_BOAS_VINDAS.md`, `docs/GLOSSARY.md` e `docs/ROADMAP.md`.
- Inspeção do código em `core:model`, `core:domain`, `core:data` e `app`, com `rg`/`sed` para confirmar símbolos e linhas.
- Pesquisa externa em bases e revisões (ACSM, C25K, Start to Run, GRONORUN, talk test, sRPE, GPS de celular, sono autorreportado), com DOIs/PMIDs no Apêndice A.
- Consulta à documentação Android via Context7 para tipos de foreground service e áudio.
- **Não** foi executado build, teste, emulador ou aparelho. **Não** foi usado dado real de saúde. **Não** foi feita avaliação médica.

### 2.2 Limites

| Limite | Consequência |
|---|---|
| Sem teste no aparelho | Não sei se o FGS, o áudio e a tela apagada funcionam no celular do seu irmão; o desenho precisa de validação |
| Sem teste com usuário | As estimativas de fadiga, compreensão e adesão são hipóteses |
| Sem build | Não confirmei se há regressões de compilação/testes nas propostas |
| Linhas mudam | Use os símbolos e comandos do Apêndice B, não só o número da linha |
| Evidência externa é indireta | Nenhum estudo testou exatamente esta fase no MeuCoach; a extrapolação é declarada |
| Um único usuário-alvo | O irmão é uma amostra de conveniência; o piloto não generaliza |

### 2.3 O que invalidaria a análise

- Existir um gerador de caminhada-corrida escondido em outro caminho de código (**F-01**).
- `VolumeReferenceProjection` ou outro consumidor contar `ActivitySource.MANUAL` como volume (**F-04**).
- `objectiveDataState` poder ficar `KNOWN` com sRPE (**F-05**).
- `CompleteSession` aceitar `GUIDED` por outro caminho ou existir `recordGuidedExecution` fora do arquivo lido (**F-06**).
- O onboarding já capturar um estágio de começo ou a pergunta funcional (**F-08**).
- A política de força `LIMITED` ter uma exceção documentada que autorize aumento de carga (**F-10**).

Cada achado traz seu próprio “como falsificar”.

---

## 3. Mapa do estado atual

### 3.1 Fluxo real do dia

```text
Perfil + disponibilidade + objetivo
        ↓
WeeklyPlanGenerator
        ↓
WeeklyPlan + PlannedSession (intenção)
        ↓
DailyPrescriptionEngine (prontidão, carga, calor, perfil)
        ↓
DailyPrescription (autoridade do dia, versionada)
        ↓
Hoje (um card)
        ↓
CompleteSession
   ├── ACTIVITY  → corrida importada vinculada (evidência forte)
   ├── MANUAL    → duração + RPE (adesão, sem volume/carga/zonas)
   ├── GUIDED    → recusado hoje
   └── LEGACY    → histórico somente leitura
        ↓
SessionExecution + completionEvidence
        ↓
TrainingLoadEngine (TRIMP/rTSS/sRPE) + VolumeProgression
        ↓
Tendências, revisão semanal, replanejamento, Coach
```

### 3.2 O que já funciona sem vestível

| Capacidade | Evidência no código/docs | Observação |
|---|---|---|
| Check-in de 15 s | `DailyCheckIn`, `ReadinessCalculator`, `SPORTS_SCIENCE.md` §7 | Pesos renormalizados; ausência não vira recuperação ruim |
| Fácil por RPE | `PrescriptionTargets.kt:87` (`EASY_RPE = 4`), `:148-171` | Sem LTHR, o alvo é esforço; não inventa pace/FC |
| Carga subjetiva | `TrainingLoadEngine`, `R-LOAD-04`, ADR 0039 | sRPE mantém ACWR/guardrails vivos |
| Adesão manual | `CompleteSession.completeManually` | Duração + RPE; confiança baixa |
| Estrutura de sessão | `WorkoutStructure` | Aquecimento, blocos, recuperação, desaquecimento |
| Briefing | `SessionBriefingEngine` | “Como correr”, passos, “se estiver difícil” |
| Plano em minutos | `VolumeProgression` | A unidade já é tempo |
| Local-first | arquitetura | Sem conta, sem backend, sem analytics |

### 3.3 O que bloqueia

| Bloqueio | Achado | Efeito no usuário sem vestível |
|---|---|---|
| Plano contínuo | F-01/F-02/F-03 | Não consegue executar a dose prescrita |
| Manual não vira volume | F-04 | O app diz que o treino dele “não conta” |
| Progressão exige carga objetiva | F-05 | Volume fica em manutenção eterna |
| `GUIDED` não existe | F-06 | Sem cues de intervalo e sem tempo comprovado |
| Calibração cedo | F-07 | Pode ser convidado a um TT máximo antes da hora |
| Onboarding não distingue | F-08 | Todos os iniciantes recebem o mesmo plano |
| Escala de esforço sem âncoras | F-09 | O instrumento principal é ambíguo |
| Política de força vs. progressão | F-10 | A solução científica esbarra na própria regra |
| Sem `ExerciseSession` | F-11 | Quem usa outro app ainda depende de arquivo |
| UX de “dados ausentes” | F-12 | Pode parecer que o app está quebrado |

---

## 4. Achados verificáveis

### F-01 — O plano não tem caminhada-corrida

**Afirmação.** O catálogo de sessões **prescritas** do iniciante oferece “Rodagem”, “Acelerações curtas” e, após 4 semanas consistentes, “Rodagem com estímulos”. Não há template de caminhada-corrida no plano; a estrutura executável só existe para strides/intro fartlek/qualidade. `Sport.WALKING` existe para atividades importadas, mas não é uma sessão prescrita.

**Evidência.**
- `core/domain/src/main/kotlin/com/meucoach/core/domain/prescription/SessionLibrary.kt:103-122` — `easyTemplates` retorna `easy(...)`, `stridesBase()` e, condicionalmente, `introFartlek()`.
- `SessionLibrary.kt:264-289` — `easy()` = “Rodagem”, `stridesBase()` = “Acelerações curtas”.
- `SessionLibrary.kt:291-315` — `introFartlek()` = 6×30 s, ainda `EASY`, não caminhada-corrida.
- `docs/SPORTS_SCIENCE.md:383` — o iniciante recebe strides desde a semana 1 e intro fartlek após 4 semanas.

**Impacto.** Um iniciante absoluto não corre 20 min contínuos. Ele vai caminhar no meio, achar que falhou ou correr forte demais para “cumprir”. O app não tem como prescrever a alternância.

**Confiança.** Alta (código).

**Como falsificar.**
```bash
rg -n "run.?walk|caminhada|WALK|walkSec" core/domain/src/main/kotlin/com/meucoach/core/domain/prescription
rg -n "easyTemplates|stridesBase|introFartlek" core/domain/src/main/kotlin/com/meucoach/core/domain/prescription/SessionLibrary.kt
```
Se existir um `WorkoutStructure` de caminhada-corrida no caminho padrão do iniciante, o achado cai.

---

### F-02 — O mínimo por sessão é 20 min; 15 min é descartado

**Afirmação.** Um dia com menos de 20 min de disponibilidade não recebe sessão. Isso exclui uma dose inicial legítima de 15 min para um sedentário.

**Evidência.**
- `core/model/src/main/kotlin/com/meucoach/core/model/SessionDayRules.kt:12` — `MIN_EASY_MINUTES = 20`.
- `core/domain/.../WeeklyPlanGenerator.kt:281-287` — dias abaixo do mínimo são filtrados; se todos ficam abaixo, a semana não é gerada.
- `WeeklyPlanGenerator.kt:1088-1090` — a copy diz que dias com menos de 20 min “ficam de fora”.

**Impacto.** Um iniciante com 3×15 min não recebe plano. A ciência de progressão inicial aceita 15–20 min; o produto fecha a porta.

**Confiança.** Alta (código).

**Como falsificar.** `rg -n "MIN_EASY_MINUTES|15" core/model/.../SessionDayRules.kt core/domain/.../WeeklyPlanGenerator.kt`. Se houver um caminho “começo” com mínimo menor, o achado cai.

---

### F-03 — O piso do longão é 45 min e o candidato exige 30 min

**Afirmação.** Para iniciante/intermediário, o piso do longão é 45 min; abaixo disso, a sessão vira “Corrida mais longa” e continua sendo uma corrida contínua. Um iniciante com 30 min de disponibilidade recebe 30 min contínuos, não uma alternância.

**Evidência.**
- `WeeklyPlanGenerator.kt:2328-2334` — `longRunFloorMinutes`: `BEGINNER`/`INTERMEDIATE` = 45; `ADVANCED` = 60.
- `WeeklyPlanGenerator.kt:320-335` — candidato a longão exige `MIN_LONG_MINUTES` (30) de disponibilidade.
- `WeeklyPlanGenerator.kt:1652`, `:1709-1743` — dimensionamento e títulos “Longão”/“Corrida mais longa”.
- `docs/SPORTS_SCIENCE.md:397`, `:451` — piso 45/60 e regra do longão.

**Impacto.** O iniciante absoluto pode receber uma sessão longa contínua cedo demais, ou uma “Corrida mais longa” de 30 min que ainda pressupõe correr 30 min sem parar.

**Confiança.** Alta (código).

**Como falsificar.** Se o gerador tiver um branch de “começo” que substitui o longão por caminhada-corrida, o achado cai.

---

### F-04 — O registro manual não vira volume (e o app avisa)

**Afirmação.** `MANUAL` conta adesão, mas não volume, carga ou zonas. O aviso é explícito na conclusão; a projeção de volume filtra `ActivitySource.MANUAL`; `StrongRun` proíbe `MANUAL` por invariante.

**Evidência.**
- `app/src/main/kotlin/com/meucoach/app/application/CompleteSession.kt:160-180` — `completeManually` e o aviso “não entra em volume, carga ou zonas”.
- `app/src/main/kotlin/com/meucoach/app/application/VolumeReferenceProjection.kt:39-52` — só `RUNNING`/`TREADMILL`, e `.filter { it.source != ActivitySource.MANUAL }`.
- `core/domain/.../VolumeReference.kt:1-30` — `StrongRun` exige `source != ActivitySource.MANUAL`.
- `core/model/.../SessionExecution.kt:8-20` — `MANUAL` não é `isStrong`.
- `core/domain/.../VolumeProgression.kt:192-203` — `strongCompletionRatio` só conta `isStrong`.

**Impacto.** O caminho nativo de quem não tem dispositivo é declarado “fraco” pelo próprio app (a importação de arquivo de outro app existe, mas é fricção). A adesão conta, mas a evolução de volume não.

> **Reconciliação 14/12/2026 (auditoria M-2, confirmada na re-auditoria).** O enunciado acima estava impreciso em "carga": `MANUAL` **alimenta sRPE** (ADR 0039 §3.2/D2: execuções com RPE viram `LoadExecution`/sRPE; `SPORTS_SCIENCE.md:191`), logo alimenta a **carga subjetiva** (que conserva, nunca libera aumento). O correto: `MANUAL` conta adesão e entra em sRPE, mas **não entra em volume forte, carga objetiva (TRIMP/rTSS) nem zonas**. A copy do app ("não entra em volume, carga ou zonas", `CompleteSession.kt:178-180`) está tecnicamente errada para carga subjetiva e deve ser corrigida junto (R-06): "conta para a sua sequência e para a carga estimada pelo esforço; não entra em volume, carga medida ou zonas".

**Confiança.** Alta (código).

**Como falsificar.** `rg -n "ActivitySource.MANUAL|CompletionEvidence.MANUAL|isStrong" ...` e verificar se algum consumidor de volume usa `MANUAL`. Hoje não usa.

---

### F-05 — Progressão e qualidade exigem carga objetiva

**Afirmação.** O gerador só considera a carga “confiável” com `objectiveDataState == KNOWN`; `VolumeProgression` bloqueia com `LOAD_UNKNOWN`/`ACWR_UNRELIABLE`; `QualityGate` exige o mesmo. sRPE sozinho nunca libera aumento. Sem FC/pace, o volume fica em manutenção.

**Evidência.**
- `core/domain/.../WeeklyPlanGenerator.kt:344-346` — `loadTrusted`, `permitsQuality`, `permitsProgression`.
- `core/domain/.../VolumeProgression.kt:106-132` — `!gates.loadKnown` → `LOAD_UNKNOWN`; `!gates.acwrReliable` → `ACWR_UNRELIABLE`; etc.
- `core/domain/.../load/TrainingLoadEngine.kt:186-192` — `objectiveDataState` exige dias objetivos; `:259-275` — `permitsQuality`/`permitsProgression`.
- `core/domain/.../QualityGate.kt:79` — `objectiveDataState != KNOWN` bloqueia.
- `docs/SPORTS_SCIENCE.md:191` — sRPE “conserva, nunca libera aumento de volume ou qualidade”.
- `docs/SPORTS_SCIENCE.md:339` — progressão exige carga objetiva conhecida.
- `docs/SPORTS_SCIENCE.md:694` — `R-LOAD-04` `LIMITED`.
- `docs/adr/0039-load-from-subjective-srpe.md:44-48`, `:91-106` — D5: subjetivo conserva, nunca acelera.

**Impacto.** Este é o bloqueio central. Quem só tem tempo e esforço pode treinar, mas não evolui de volume. A qualidade já está bloqueada para iniciante por `R-PRESC-04`; o problema imediato é o volume.

> **Reconciliação 14/12/2026 (auditoria M-1, confirmada na re-auditoria).** Dois reparos: (a) `objectiveDataState` **pode** ser `KNOWN` com dias subjetivos na janela, desde que haja ≥8 dias objetivos e fonte fresca (`TrainingLoadEngine.kt:186-192`); quem bloqueia de fato é `acwrReliable`, que exige `subjectiveDaysInWindow == 0` (`:233-238`) via `permitsProgression` (`:269-275`). O falsificador original ("se `objectiveDataState` ficar `KNOWN` com sRPE, o achado cai") era falso no caso misto. (b) "Manutenção eterna" estava errado para quem **não tem histórico forte**: `VolumeProgression.decide` sem referência devolve o **teto da disponibilidade** (`NO_HISTORY`), semana após semana — ou seja, sem base demonstrada o volume segue o teto da agenda, não uma manutenção de base. Com base forte importada, mantém a base.

**Confiança.** Alta (código + docs).

**Como falsificar.** Se `objectiveDataState` puder ficar `KNOWN` com `subjectiveDaysInWindow > 0`, ou se houver um caminho de progressão que ignore `loadKnown`, o achado cai. Hoje não há.

---

### F-06 — `GUIDED` é contrato, não caminho; o cronômetro é prévia

**Afirmação.** O modelo de `SessionExecution` já suporta `GUIDED` (início, fim, pausas, duração, RPE), mas `CompleteSession` recusa; não há `recordGuidedExecution`; o diálogo “Iniciar” é um cronômetro em memória, de tempo total, sem cues de intervalo e sem persistência.

**Evidência.**
- `app/src/main/kotlin/com/meucoach/app/application/CompleteSession.kt:104-108` — `CompletionEvidence.GUIDED -> Rejected(...)`.
- `core/model/.../SessionExecution.kt:44-58` — campos de execução.
- `core/data/.../SessionExecutionEntity.kt:24-36` — colunas `startedAt`, `endedAt`, `pausesJson`.
- `core/data/.../SessionExecutionRepository.kt:142-198` — só `recordManualExecution`; não há `recordGuidedExecution` (confirmar com `rg`).
- `app/src/main/kotlin/com/meucoach/app/ui/today/TodayScreen.kt:2853-2958` — `WorkoutSessionDialog`.
- `TodayScreen.kt:2887` — “O cronômetro é uma prévia e não fica salvo.”
- `docs/PRODUCT.md:80`, `:98` — `GUIDED` é futuro e `CompleteSession` recusa.
- `docs/ROADMAP.md:541` — etapa G “Sessão guiada” proposta, sem aprovação.

**Impacto.** O app tem o modelo pronto, mas não captura a sessão. O iniciante precisa controlar os intervalos em outro timer; a evidência de tempo fica só manual.

**Confiança.** Alta (código + docs).

**Como falsificar.** `rg -n "recordGuidedExecution" .` deve retornar vazio; se houver um caminho que grave `GUIDED` fora de `CompleteSession`, o achado cai.

---

### F-07 — A calibração Tier C é cedo demais para um iniciante absoluto

**Afirmação.** O documento define Tier C como “2 semanas de base + teste de 30 min guiado”. Para quem nunca correu, 2 semanas é pouco e um TT de 30 min é uma sessão máxima. O MVP não tem player guiado do TT; a promessa é só orientação + inserção manual.

**Evidência.**
- `docs/SPORTS_SCIENCE.md:81-89` — tabela dos tiers e o protocolo do TT de 30 min.
- `docs/PRODUCT.md:69` — “não há player guiado” no MVP.
- `docs/PRODUCT.md:98` — player guiado do Tier C fora do MVP.
- `docs/archive/AUDITORIA_GERAL_2026-11.md:720` — sugestão de implementar o TT guiado **ou** rebaixar a promessa no PRODUCT.md.

**Impacto.** O app pode convidar o irmão a um esforço máximo antes de ele ter base. O teste é opcional, mas a UI/rota de calibração precisa de um gate de estágio.

**Confiança.** Alta (docs).

**Como falsificar.** Se a UI de calibração já bloquear o TT para quem não corre 20–30 min, o achado cai. Não vi esse gate.

---

### F-08 — O onboarding não distingue “iniciante que corre” de “nunca correu”

**Afirmação.** O perfil só tem `Experience.BEGINNER/INTERMEDIATE/ADVANCED`; não há pergunta funcional (“consegue correr 20 min seguidos?”) nem estágio de começo. O onboarding promete “começar sem relógio”, mas o motor trata todos os iniciantes igual.

**Evidência.**
- `core/model/.../AthleteProfile.kt:14-18` — enum `Experience`.
- `AthleteProfile.kt:106` — `experience: Experience = Experience.BEGINNER`.
- `app/src/main/kotlin/com/meucoach/app/ui/onboarding/OnboardingForm.kt:50` — `experience: Experience = Experience.BEGINNER`.
- `app/src/main/kotlin/com/meucoach/app/ui/onboarding/OnboardingScreen.kt:411-413` — seletor de experiência.
- `docs/GUIA_IMPLEMENTACAO_BOAS_VINDAS.md:604-607` — “Você pode começar sem relógio conectado e sem ativar a IA.”

**Impacto.** O app não sabe quem precisa de caminhada-corrida. Todos recebem o mesmo plano; o irmão não tem um caminho próprio.

**Confiança.** Alta (código + docs).

**Como falsificar.** Se houver um campo `startToRun`/`stage` em outro lugar do perfil ou onboarding, o achado cai. Não há.

---

### F-09 — A escala de esforço não tem âncoras verbais; o sRPE usa a escala de Foster

**Afirmação.** A UI de RPE mostra chips de 1 a 10 sem âncoras; o glossário diz “1 é fácil, 10 é o máximo”. O motor usa `EASY_RPE = 4` e o sRPE é o de Foster (`RPE × minutos`), cuja CR10 tem âncoras próprias. Para quem não tem FC/pace, a escala vira o instrumento principal; a ambiguidade importa.

**Evidência.**
- `TodayScreen.kt:2823-2850` — `RpeChips` só com números.
- `docs/GLOSSARY.md:193` — “1 é fácil, 10 é o máximo que você aguenta”.
- `core/domain/.../PrescriptionTargets.kt:87` — `EASY_RPE = 4`.
- `docs/SPORTS_SCIENCE.md:183`, `:191` — sRPE = RPE × minutos, Foster.
- `docs/adr/0039-load-from-subjective-srpe.md:171` — risco de iniciante superestimar esforço fácil.

**Impacto.** O irmão pode achar que “4” é fácil e, ao mesmo tempo, o sRPE interpretar 4 próximo de "somewhat hard" na literatura de Borg. A comparação consigo mesmo ainda funciona, mas a carga subjetiva fica desalinhada da literatura. Mais importante: sem âncoras, ele não sabe o que é “conversa completa”.

> **Reconciliação 14/12/2026 (auditoria M-10, confirmada).** Dois reparos: (a) a âncora "4 = somewhat hard na CR10 de Foster" é aproximada — CR10: 3 = moderado, 5 = duro; "somewhat hard" é vocabulário da escala Borg 6–20. O desalinhamento existe, a âncora citada não era exata. (b) Achado novo da auditoria: os `RpeChips` têm **38 dp** (`TodayScreen.kt:2823+`), abaixo do alvo de **48 dp** do design system (`AGENTS.md` §6) — entra em R-03 como requisito de alvo.

**Confiança.** Alta para a ausência de âncoras; média para o impacto quantitativo (depende da interpretação do usuário).

**Como falsificar.** Se a UI de RPE já mostrar descrições verbais em outro composable/rota, o achado cai. A `RpeChips` lida não mostra.

---

### F-10 — A política de força bloqueia a progressão que a solução exige

**Afirmação.** O `SPORTS_SCIENCE` §3 diz: “Regras com evidência `LIMITED` não podem gerar aumento de carga; só manutenção ou redução.” A fase “Começo” precisa aumentar tempo de corrida. Se a nova regra for `LIMITED`, ela viola a política; se for `MODERATE`, precisa de justificativa. Isso não é detalhe de código: é uma decisão científica/produto.

**Evidência.**
- `docs/SPORTS_SCIENCE.md:66` — a frase da política.
- `docs/SPORTS_SCIENCE.md:694` — `R-LOAD-04` `LIMITED` e “conserva, nunca libera aumento”.
- `docs/adr/0039-load-from-subjective-srpe.md:44-48` — D5.
- `docs/SPORTS_SCIENCE.md:701` — `R-PLAN-01 v2` é `MODERATE` e cresce +6%.

**Impacto.** A recomendação mais natural (progressão por tempo, sem carga objetiva) é exatamente o tipo de regra que a política atual quer impedir. É preciso separar “princípio” (MODERATE) de “escada” (LIMITED) ou emendar a política com uma exceção explícita.

**Confiança.** Alta (docs).

**Como falsificar.** Se houver uma exceção documentada para iniciantes que permita `LIMITED` aumentar tempo, o achado cai. Não vi.

---

### F-11 — Health Connect lê métricas diárias, mas não `ExerciseSession`

**Afirmação.** O app lê sono, RHR, HRV e SpO₂; não lê corridas do Health Connect. Quem registra com Strava/Nike/Samsung Health no celular ainda depende de arquivo FIT/TCX/GPX ou de “fiz sem registro”.

**Evidência.**
- `core/data/.../health/HealthConnectDailySource.kt:62-65` — permissões de sono, RHR, HRV, SpO₂.
- `docs/ARCHITECTURE.md:119` — `ExerciseSession` não é lido (FR-007, ciclo 2).
- `docs/GUIA_IMPLEMENTACAO_BOAS_VINDAS.md:422`, `:446` — o guia diz que o MVP não importa corridas pelo Health Connect.
- `docs/PRODUCT.md:74` — leitura de Health Connect de sono/RHR/HRV/SpO₂; `ExerciseSession` no ciclo 2.

**Impacto.** É uma alternativa de baixo atrito para quem usa outro app de celular, mas não é o bloqueio principal. Fica como fase 2/3.

**Confiança.** Alta (código + docs).

**Como falsificar.** `rg -n "ExerciseSessionRecord|READ_EXERCISE" core app` deve retornar vazio. Se houver, o achado cai.

---

### F-12 — A UX de “sem dados” pode parecer defeito

**Afirmação.** O app tem boa copy para sRPE (“carga estimada pelo esforço”), mas o tutorial ainda diz que importar corrida e conectar Health Connect “deixam o coach mais preciso”; Tendências/recordes/PMC/Health podem parecer vazios ou incompletos para quem não tem dispositivo. Falta um “modo começo” explícito que celebre tempo/consistência em vez de lamentar a ausência de pace/FC.

**Evidência.**
- `TodayScreen.kt:1265-1268` — “Hoje: carga estimada pelo esforço que você sentiu.”
- `app/src/main/res/values/strings.xml:96` (`tutorial_scene_3_body`) — tutorial vigente: "Importar uma corrida e conectar o Health Connect deixam o coach mais preciso."
- `docs/SPORTS_SCIENCE.md:273` — a UI mostra contribuintes e o que falta; “sem dados” não é “recuperação ruim”.
- `docs/PRODUCT.md:74`, `:83` — Saúde como destino, com fontes e avisos.
- `docs/GLOSSARY.md:193-198` — glossário de saída rápida.

> **Reconciliação 14/12/2026 (auditoria F-12, confirmada).** A v1.0 citava `docs/PROGRESS.md:1849` como fonte da copy do tutorial — errado: aquilo é **log de sessão**, não a copy vigente. A copy existe e está em `strings.xml:96` (acima). O achado de UX segue válido como julgamento de confiança média, não testado em aparelho.

**Impacto.** O irmão pode achar que o app está quebrado ou que precisa de um relógio para “funcionar”. A confiança do produto cai antes de ele começar.

**Confiança.** Média (depende da tela e do estado; não testei no aparelho).

**Como falsificar.** Se já existir um estado “sem relógio” em Tendências/Saúde/Coach que explique e celebre tempo/consistência, o achado cai. Não encontrei.

---

### 4.2 Adendo — importação pós-treino genérica de app de celular (sub-perfil do Começo)

> **Escopo deste adendo (14/12/2026).** Usuário que corre com o celular no bolso/braço e registra em app genérico (Strava como exemplo, sem integração por app). Só **pós-treino**: trazer o treino já registrado para o MeuCoach. Sem gravação ao vivo, sem GPS próprio, sem OAuth/backend por aplicativo. Pergunta: o caminho genérico atual cobre esse usuário, e o que falta?

### F-13 — Quem corre com celular + app genérico já tem caminho de arquivo, mas sem auto-sync e com fricção

**Afirmação.** O app importa FIT/TCX/GPX via share intent (`SEND`/`SEND_MULTIPLE`) e file picker (`OpenMultipleDocuments`), com pipeline WorkManager (`ImportStaging` → `ImportWorker` → `StagedImportProcessor` → `ImportService` → oferta de vínculo). Não há leitura de `ExerciseSessionRecord` do Health Connect (só sono/RHR/HRV/SpO₂) nem polling/OAuth por app. Exportar do Strava exige o site, não o app móvel — "Export Original" (em geral FIT), "Export GPX", truque `/export_tcx` ou bulk ZIP — fricção real para iniciante só-celular, contornável via navegador em modo desktop.

**Evidência.**
- `app/src/main/AndroidManifest.xml:66-88` — intents `SEND`/`SEND_MULTIPLE` para fit/tcx/gpx/xml/octet-stream; `:5-8` permissões só `READ_SLEEP`/`READ_RESTING_HEART_RATE`/`READ_HRV`/`READ_OXYGEN_SATURATION`, sem `READ_EXERCISE`; `:17-22` remove `ACCESS_FINE/COARSE_LOCATION`.
- `app/.../importer/ShareIntentReader.kt:8-31` (extrai `EXTRA_STREAM`/`ClipData`), `MainActivity.kt:60-67` (`handleShareIntent` → `ImportCoordinator.enqueue`), `ActivitiesScreen.kt:50-57,238` (picker `*/*`), `ImportCoordinator.kt:20-36`, `ImportStaging.kt:36-72` (limite 64 MB, anti path-traversal), `ImportWorker.kt:19-55`, `StagedImportProcessor.kt:24-73` (oferta de vínculo + auto-conclusão de prova).
- `core/data/.../health/HealthConnectDailySource.kt:61-66,81-144` — só `SleepSession`/`RestingHR`/`HrvRmssd`/`OxygenSaturation`; nenhum `ExerciseSessionRecord`, rota, distância, pace ou FC de treino.
- Strava Help Center (2026-09-14, E-15): export só no site; GPX vazio sem GPS; TCX só próprios com GPS.
- `docs/DATA_MODEL.md:439` — `ExerciseSessionRecord` → `Activity` planejado (FR-007, ciclo 2).

**Impacto.** O sub-perfil não está bloqueado: o arquivo entra e vira `Activity` com dedup (`ActivityDeduplicator`: tolerância de início/duração/distância, `RUNNING≈TREADMILL`, prioridade FIT>TCX>GPX>HC>MANUAL). Mas é manual por sessão, e o `OfferImportedRun` só sugere vínculo se a corrida for do dia local — importar com atraso exige vínculo manual no Hoje. Health Connect `ExerciseSession` segue como alternativa de baixo atrito (R-12/R-15), não pré-requisito do piloto.

**Confiança.** Alta (código + docs + doc oficial do Strava; sem teste fim a fim com arquivo real do Strava neste aparelho).

**Como falsificar.** `rg -n "ExerciseSessionRecord|READ_EXERCISE" core app --glob '*.kt'` deve retornar vazio (só docs); `rg -n "SEND_MULTIPLE|OpenMultipleDocuments" app/src/main` deve retornar os caminhos acima. Se o app já ler `ExerciseSession`, o achado cai.

---

### F-14 — Arquivo genérico de celular vira `OUTDOOR` ou `UNKNOWN`; `UNKNOWN` bloqueia Tier B e exige confirmação na prova

**Afirmação.** A modalidade do parser segue: esteira explícita vence → outdoor explícito → rota real → `UNKNOWN`. GPX de app genérico sem marca de esteira e sem rota indoor cai em `UNKNOWN`; TCX idem (sem sub-sport). `UNKNOWN` não calibra Tier B (excluído e contado), não pré-preenche calibração de rua e nunca auto-conclui prova (vira oferta com confirmação do usuário). Há cura automática: `healModalityFromRoute` promove `UNKNOWN→OUTDOOR` quando há rota real (≥10 pontos, bbox ≥100 m, path ≥500 m e ≥50% da distância) — corrida de rua com GPS registrado no celular se autoclassifica ao abrir o detalhe.

**Evidência.**
- `core/model/.../ActivityModality.kt:36-48` (precedência), `:59-85,96-99` (`hasRealRoute`), `:106-107` (fonte `null` se `UNKNOWN`).
- `core/domain/.../parser/gpx/GpxParser.kt:59,188-196` (default `RUNNING`; `type` decide; sem marca de esteira não afirma esteira), `core/domain/.../parser/tcx/TcxParser.kt:80` (sem sub-sport no TCX).
- `core/data/.../repository/ActivityRepository.kt:343-388` (`updateModality(USER)` + `healModalityFromRoute`, só `UNKNOWN→OUTDOOR`, nunca afirma esteira).
- `core/domain/.../calibration/CalibrationCalculator.kt:214-248` (só `OUTDOOR` conta no Tier B; excluídos de esteira/`UNKNOWN` contados), `CalibrationCandidateDetector.kt:51` (`!= OUTDOOR` → `null`).
- `core/domain/.../race/RaceAutoCompletionRule.kt:115-123` (`OUTDOOR` elegível; esteira/`UNKNOWN` exigem confirmação).

**Impacto.** Corrida de rua com GPS funciona sem toque manual. Esteira registrada no celular sem marca explícita, ou sessão sem GPS, pede declaração ("Rua/Esteira/Não sei") — fricção aceitável no Começo, onde calibração e prova estão bloqueadas de qualquer forma (R-08). Nenhum gate trata `UNKNOWN` como "ruim"; ausência é honesta.

**Confiança.** Alta (código + testes de modalidade da F4 do ADR 0085).

**Como falsificar.** Importar GPX de rua com rota e abrir o detalhe: deve mostrar rua curada; importar GPX curto sem rota: deve pedir modalidade no prompt e aparecer como excluído na calibração. Se `UNKNOWN` calibrar Tier B ou auto-concluir prova, o achado cai.

---

### F-15 — Duração de arquivo genérico é elapsed; em walk-run com pausas, isso infla a dose

**Afirmação.** GPX/TCX sobem `movingTimeSec = null` (decisão ADR 0085); só o FIT traz moving timer separado. O motor usa `durationSec` total para carga/pace, e a projeção de volume usa `durationMin = sec/60` — pausas de semáforo, hidratação ou caminhada extra entram na dose. No Começo isso é tolerável (progressão por adesão ≥2/3 e RPE/talk test, sem pace; teto +6%/+10 min), mas a copy deve declarar tempo total ("elapsed") e a projeção GUIDED da Fase B deve usar `runningSec`, nunca elapsed.

**Evidência.**
- `core/domain/.../parser/fit/FitParser.kt:92-95` (moving só FIT), `core/domain/.../parser/tcx/TcxParser.kt:129`, `core/domain/.../parser/gpx/GpxParser.kt:74` (`null`); `GpxParser.kt:160-168` (pace sobre duração total).
- `app/.../application/VolumeReferenceProjection.kt:27-59` (filtra `RUNNING`/`TREADMILL`, exclui `MANUAL`, `durationMin=sec/60`), `app/.../application/TrainingSignals.kt:40-81` (`LoadActivity` com `durationSec`).
- E-16: o erro de GPS de celular (1–4%) não muda esta conclusão — em walk-run urbano com pausas, o viés de elapsed domina o erro de GPS.

**Impacto.** Não bloqueia o piloto: a escada avança por sessões concluídas, não por minutos medidos. Vira requisito da Fase B: `runningSec` como base da projeção GUIDED (já previsto no ADR 0087 §2.4) e copy honesta no detalhe quando `movingTimeSec == null`.

**Confiança.** Alta no mecanismo; média no tamanho do viés em campo (sem medição com o irmão).

**Como falsificar.** Importar TCX/GPX com pausas longas e comparar `durationSec` vs soma dos laps em movimento: se `movingTimeSec` vier preenchido, ou se o motor passar a usar moving, o achado cai.

---

### Achados menores de documentação

**DOC-01 — Drift de versão do Room.** `README.md:12` diz “Room v17”; `core/data/.../MeuCoachDatabase.kt:95` diz `VERSION = 28`; `docs/ARCHITECTURE.md:297` diz “versão atual 28” e, na linha seguinte, “implementa `MeuCoachDatabase` v27”. É documentação, não código; o auditor deve tratar o código como fonte de verdade e atualizar a doc.

**DOC-02 — `install.sh` e `README.md` não commitados.** A análise foi feita no commit `788d6344`; esses dois arquivos tinham alterações locais não analisadas. O auditor deve rodar `git status` e não atribuir a esta análise o conteúdo não commitado.

> **Reconciliação 14/12/2026 (auditoria DOC-02, confirmada).** Vencido: as alterações foram commitadas em `3b078636` (só `README.md`/`install.sh`/`docs/PROGRESS.md`; nenhum símbolo de F-01..F-12 muda). O commit analisado continua `788d6344`.

### 4.1 Matriz de rastreabilidade

| Achado | Evidência principal | Recomendação | Decisão |
|---|---|---|---|
| F-01 | E-01, E-02, E-03, E-04 | R-02, R-03 | D-01, D-07 |
| F-02 | E-01, E-02 | R-02 | D-01 |
| F-03 | E-01, E-06 | R-02, R-05 | D-01 |
| F-04 | ADR 0024, ADR 0039 | R-05, R-06 | D-04 |
| F-05 | E-09, ADR 0039 | R-05, R-10 | D-08 |
| F-06 | ADR 0024 | R-04 | D-01 |
| F-07 | E-01, E-03 | R-08 | D-02 |
| F-08 | E-03, E-04 | R-01 | D-07 |
| F-09 | E-08, E-09, E-10 | R-03 | — |
| F-10 | E-01, E-05, E-06 | R-10 | D-08 |
| F-11 | — | R-12 | D-03 |
| F-12 | E-03, E-04 | R-07 | — |
| F-13 | E-15, DATA_MODEL FR-007 | R-15 | D-11 |
| F-14 | E-11, E-16, ADR 0085 | R-15, R-08 | D-11 |
| F-15 | E-16, ADR 0085 | R-15 | — |

---

## 5. Evidência científica

> **Regra de leitura:** a tabela separa o que a fonte mostra do que o produto conclui. Nenhuma fonte testou a fase “Começo” do MeuCoach; a extrapolação é declarada.

| ID | Fonte | O que mostra | Limites | Uso nesta análise |
|---|---|---|---|---|
| **E-01** | ACSM's Guidelines for Exercise Testing and Prescription, 10th ed., 2018 | Adultos: 3–5 dias/semana, 20–60 min, intensidade moderada; progressão inicial de **5–10 min por sessão a cada 1–2 semanas** nas primeiras 4–6 semanas; aumentar duração antes de intensidade; “start low and go slow” | Diretriz geral de exercício, não um RCT de corrida; não define uma escada de 12 semanas | Sustenta a progressão por tempo e a fase inicial |
| **E-02** | ACE IFT Model, Fase 1 (prática profissional) | Quem não faz 30 min contínuos treina em zona 1 (RPE 3–4), abaixo do limiar da conversa; progride duração/frequência em ≤10%/semana; forma quando faz 30 min contínuos | Modelo de prática (nível D), não revisão sistemática | Corrobora a ideia de “fase 1” e o talk test; não é a base principal |
| **E-03** | Relph et al., 2023, *Int J Environ Res Public Health* 20(17):6682. doi:10.3390/ijerph20176682 | C25K modificado de 9 semanas: 64,5% de desistência, 19% de lesão, 27,3% de conclusão; lesão prévia OR 7,56; relatos de progressão rápida demais | Observacional, 110 participantes, 82% mulheres, 64% com experiência prévia de corrida, alto SES; não é o NHS C25K puro | Sustenta flexibilidade, repetição e educação de lesão; não prova que “C25K é ruim” |
| **E-04** | Ooms et al., 2013, *BMC Public Health* 13:697. doi:10.1186/1471-2458-13-697 | Start to Run de 6 semanas, com caminhada-corrida; 69% ainda corriam 6 meses depois; aumento de atividade vigorosa | Estudo controlado, 70% mulheres, programa de 6 semanas, não é RCT de performance | Sustenta caminhada-corrida como formato viável e aderente |
| **E-05** | Buist et al., 2008, *Am J Sports Med* 36(1):33–39. doi:10.1177/0363546507307505 | GRONORUN: programa de 13 semanas com regra dos 10% vs. programa padrão de 8 semanas; lesões 20,8% vs. 20,3% (sem diferença) | RCT em novatos para uma prova de 4 milhas; não prova que progressão rápida é segura, só que a regra dos 10% não é mágica | Impede prometer “prevenção de lesão” com 10%; apoia cautela sem dogma |
| **E-06** | Nielsen et al., 2014, *J Orthop Sports Phys Ther* 44(10):739–747. doi:10.2519/jospt.2014.5164 | Novatos que progrediram >30% na distância semanal tiveram mais lesões relacionadas à distância (HR 1,59; IC 0,96–2,66; p=0,07) | Coorte exploratória, IC amplo, sem limiar seguro claro; não é causal | Sustenta um teto conservador; não sustenta um número exato |
| **E-07** | NLstart2run, 2015, *J Sci Med Sport* (PMID 26452583) | Maior intensidade na semana anterior associada a mais lesão; menor volume associado a mais lesão (provável confundimento) | Observacional, programa de 6 semanas, 1.696 participantes; achados contraintuitivos | Reforça “fácil, não rápido” e “não superinterpretar volume” |
| **E-08** | Bok, Rakovac & Foster, 2022, *Sports Med* 52(9):2085–2109. doi:10.1007/s40279-022-01690-3 | Talk test é válido para o limiar ventilatório, mas grosseiro; “conversa confortável” fica abaixo do limiar; RPE 10–11 na escala Borg 6–20 e “conversa” delimitam o VT | Não é uma zona precisa; melhor para moderado do que para alta intensidade | Sustenta “conversa completa” como âncora do fácil |
| **E-09** | Haddad et al., 2017, *Front Neurosci* 11:612. doi:10.3389/fnins.2017.00612 | sRPE é válido e confiável em diversos esportes; há desalinhamento individual entre RPE e FC; melhor em baixa intensidade | Revisão de estudos majoritariamente em atletas; não é permissão para progressão | Sustenta sRPE como carga subjetiva, não como liberação de qualidade |
| **E-10** | Nguyen et al., 2025/2026, *J Strength Cond Res* 40(2):e125–e130. doi:10.1519/JSC.0000000000005293 | RPE 3/10 e 8/10 produziram velocidades autosselecionadas com confiabilidade excelente (ICC 0,93–0,97) em esteira e pista | 55 corredores recreacionais; não iniciantes; ambiente controlado | Sustenta RPE como ferramenta de prescrição; não substitui o talk test |
| **E-11** | Estudos de GPS de celular: *J Sports Sci* 2015 (doi:10.1080/02640414.2014.994659); *Sensors* 2023 (PMC10007219) | Erro de distância de celular ~1–4%; aceitável para monitoramento, pior que relógio | Não é necessário para as primeiras 12 semanas; ambiente aberto | Sustenta GPS como fase 2, com confiança média |
| **E-12** | Sono autorreportado: *Sleep Breath* 2021 (doi:10.1007/s11325-021-02542-6); CARDIA 2009 (PMC2785092) | Autorreporte superestima ~0,8–0,9 h e correlaciona pouco com actigrafia (r ~0,14–0,45) | Populações epidemiológicas; não é uma noite específica | Impede substituir sono objetivo por “horas dormidas” e fingir precisão; o check-in de qualidade é o dado honesto |
| **E-13** | WHO/ACSM: ≥150 min/semana de atividade moderada | Meta de saúde de longo prazo; 3×30 min de caminhada-corrida é um começo, não a meta final | Diretriz populacional | Evita prometer que 90 min/semana já é “tudo” |
| **E-14** | Android Developers — Health Connect workouts: `ExerciseSessionRecord` + `ExerciseRoute` (guias vigentes 2026; `connect-client` 1.1.0) | Sessão é o registro central (início/fim/tipo); rota GPS é campo da sessão, lida separadamente via `getExerciseRoute`; leitura de rota de terceiros exige interação do usuário (background retorna `ConsentRequired`); permissões `READ_EXERCISE` + `READ_EXERCISE_ROUTES` | API de leitura, não validação de precisão; escrita exige `WRITE_EXERCISE_ROUTE`; sem tipo "esteira" distinto (inferir por tipo/rota/título) | Sustenta R-12/R-15: ler treinos de outros apps sem GPS próprio, com consentimento explícito e sem FGS de localização |
| **E-15** | Strava Help Center — export de dados (2026-09-14) | Export só no site, não no app: Original (em geral FIT), GPX, `/export_tcx` (só próprios com GPS), bulk ZIP; GPX vazio sem GPS | Doc de produto, rótulos podem mudar; fricção medida em passos, não em estudo | Sustenta F-13: arquivo genérico funciona mas exige navegador; reforça share intent + Health Connect como caminhos de menor atrito |
| **E-16** | GNSS de celular em corrida: *Sensors* 2023 (PMC10007219); *J Sports Sci* 2015 (Motion X, ~2% distância); *JMTM* 2017 (Runkeeper +3,3% vs Garmin +0,3%); 2022 (MAPE GPS 2,3–9,7% distância) | Celulares erram distância ~1–4%, pior que relógio; viés pequeno em área aberta, maior em urbano; suficiente para monitoramento, insuficiente para pace preciso/Tier B/recordes | Amostras pequenas, protocolos heterogêneos, aparelhos variados; nenhum testou walk-run de iniciante | Estende E-11 e sustenta F-14/F-15: GPS de celular basta para o Começo tempo-only; não autoriza calibrar/provar por pace de celular |

### 5.1 O que a evidência **não** autoriza

- Dizer que a regra dos 10% previne lesão (E-05).
- Dizer que 30% é um limiar seguro universal (E-06).
- Dizer que o talk test substitui FC/pace em alta intensidade (E-08).
- Dizer que sRPE é objective load (E-09).
- Dizer que um app de C25K de 9 semanas é seguro para todos (E-03).
- Dizer que o GPS de celular é preciso o suficiente para recordes (E-11).
- Dizer que pace de celular autoriza calibração Tier B ou prova (E-16).
- Dizer que duração elapsed de GPX/TCX equivale a tempo correndo em walk-run com pausas (F-15).
- Dizer que ler `ExerciseSession` de terceiros dispensa permissão/consentimento explícito (E-14).
- Dizer que sono autorreportado é sono medido (E-12).

### 5.2 Julgamentos de produto (não são evidência)

- “10–12 semanas” é uma escolha conservadora, não um achado científico.
- “Primeiro 5K em 16–20 semanas” é uma estimativa de produto para um iniciante absoluto, não uma lei.
- “3 sessões/semana” é uma convenção inicial; 2 é aceitável com progressão mais lenta.
- “15 min” como mínimo é uma escolha de produto alinhada à fase inicial do ACSM/ACE, não um número sagrado.

---

## 6. Análise de lacunas por camada

| Camada | Lacuna | Consequência | Onde |
|---|---|---|---|
| Produto | Não há segmento “nunca correu”; o onboarding promete “sem relógio”, mas o plano não muda | O irmão não tem um caminho próprio | `PRODUCT.md`, `GUIA...:604-607`, `AthleteProfile` |
| Motor | Sem estágio de começo; sem escada de caminhada-corrida; mínimos de 20/45 min | O plano é inexequível | `SessionLibrary`, `WeeklyPlanGenerator`, `SessionDayRules` |
| Evidência | `MANUAL` não é volume; `GUIDED` não é aceito; sem `runningSec` | Sem tempo comprovado, sem progressão | `CompleteSession`, `VolumeReference`, `SessionExecution` |
| Progressão | `objectiveDataState == KNOWN` é pré-requisito; `LIMITED` não pode crescer | Estagnação eterna | `VolumeProgression`, `WeeklyPlanGenerator`, `SPORTS_SCIENCE` §3 |
| Dados | Sem `trainingStage`; sem `startToRunWeek`; sem `talkTest`/`painScale` | Sem estado de fase, sem auditoria da progressão | `AthleteProfile`, `WeeklyPlan`, `session_executions` |
| UX | Card/ briefing não têm estrutura de caminhada-corrida; RPE sem âncoras; Tendências/PMC sem modo “sem relógio” | O app parece quebrado ou incompleto | `TodayScreen`, `Trends`, `Health`, `Coach` |
| Calibração | Tier C em 2 semanas + TT de 30 min | Risco de teste máximo precoce | `SPORTS_SCIENCE` §4.2, `PRODUCT.md:69` |
| Interop | Arquivo genérico funciona mas é manual; sem `ExerciseSession` (F-13..F-15) | Atrito para quem usa app de celular; modalidade `UNKNOWN` e duração elapsed exigem declaração e copy honesta | `HealthConnectDailySource`, `ShareIntentReader`, FR-007 |
| Segurança | Sem triagem inicial; dor só no check-in; calor é copy | Iniciante pode correr por cima de dor | `SPORTS_SCIENCE` §9, `CompleteSession` |
| Operação | Sem analytics/crash reporting; teste depende de relato | Difícil medir adesão/fricção em escala | `PRODUCT.md` §6.2 |

---

## 7. Recomendações

> **Prioridade:** P0 = antes do piloto; P1 = durante/logo após o piloto; P2 = depois de validar.
> **Esforço:** S = pequeno; M = médio; L = grande.
> **Natureza:** F = fato; J = julgamento de produto/engenharia.

| ID | Recomendação | Prioridade | Esforço | Natureza | Depende de | Critério de aceite |
|---|---|---|---|---|---|---|
| **R-01** | Criar `TrainingStage.START_TO_RUN` + pergunta funcional no onboarding (“consegue correr 20 min seguidos conversando?”) | P0 | M | J | — | Perfil persiste estágio/data; migração aditiva; teste de onboarding |
| **R-02** | Criar `StartToRunLadder` e `StartToRunWeekGenerator`: 3 sessões/semana, 15–35 min, caminhada-corrida, sem qualidade/longão/strides | P0 | M | J | R-01 | Golden `G-START-01`; 3 sessões; duração encaixa na disponibilidade; sem `QUALITY`/`LONG`; repete semana se <2/3 |
| **R-03** | Alvo por tempo + conversa/RPE; sem pace/FC; “conversa completa” como âncora | P0 | S/M | J | R-02 | `PrescriptionTargets`/briefing/card sem pace/FC inventados; teste de copy |
| **R-04** | Implementar sessão guiada `GUIDED` persistente: timeline, FGS, cues, RPE/talk test, `runningSec` | P1 | L | J | R-02 | `CompleteSession` aceita `GUIDED` com execução; FGS sobrevive a tela apagada; teste de timeline; golden da tela |
| **R-05** | Adicionar progressão por tempo para iniciante (`R-PLAN-14`): +6%, teto +10 min/semana, ≥80% adesão, RPE ≤6/talk test, sem dor; **nunca** libera qualidade | P1 | M | J | R-04 | Golden `G-START-02`; volume cresce; qualidade continua bloqueada; copy cita `R-LOAD-04` |
| **R-06** | Manter `MANUAL` como adesão e ajustar a copy da fase Começo (“conta para a sequência; não entra em carga/zonas”) | P0 | S | F/J | R-02 | Texto não desmotiva; teste de UI |
| **R-07** | Criar modo “sem relógio” em Tendências/Revisão/Saúde/Coach: tempo, sessões, maior tempo contínuo, esforço, dor; empty states honestos | P1 | M | J | R-02 | Nenhuma tela mostra pace/FC/PMC como “falha”; teste de estados |
| **R-08** | Gate de calibração: sem TT de 30 min antes da formatura; calibração é opcional e posterior | P0 | S | J | R-01 | Card/botão de calibração bloqueado/explicado no estágio Começo |
| **R-09** | Triagem curta de segurança + regras de dor/calor no Começo | P0 | S | J | — | Pergunta de triagem; copy de dor/calor; encaminhamento profissional |
| **R-10** | Resolver a tensão `LIMITED` × aumento: separar princípio `MODERATE` (progressão de duração) da escada `LIMITED` (convenção) | P0 | S | J | — | ADR 0087 + emenda no `SPORTS_SCIENCE` §3/§14; auditor consegue explicar por que não viola a política |
| **R-11** | GPS nativo como fase 2/3: amostras, permissão, FGS `location`, privacidade, filtragem | P2 | L | J | R-04 | Só depois do piloto; ADR próprio |
| **R-12** | Health Connect `ExerciseSession` como alternativa de baixo atrito | P2 | M | J | — | Lê corridas de outros apps; permissão `READ_EXERCISE`; sem GPS obrigatório |
| **R-13** | Piloto de 4 semanas com o irmão | P0 | S | J | R-01–R-03, R-06 | ≥8/12 sessões, sem lesão, entende o plano, quer continuar |
| **R-14** | ADR 0087 + atualização de docs/regras/testes | P0 | S | J | R-10 | Docs consistentes; regras/evidências catalogadas; nenhum código antes da aprovação |
| **R-15** | Import genérico de app de celular como caminho secundário do Começo, sem mudar a Fase A | P1/P2 | M | J | R-12 | Arquivo segue valendo (share/picker); `ExerciseSession` entra no F7/pós-piloto com permissão explícita, mapeamento para `Activity` (fonte `HEALTH_CONNECT`, modalidade por tipo+rota+título) e dedup existente; copy declara elapsed quando `movingTimeSec == null`; sem OAuth/backend por app; nada antes do piloto decidir |

### 7.1 O que cada recomendação **não** resolve

- **R-01/R-02/R-03** sozinhas: o irmão começa, mas depende do timer do celular; não há volume comprovado.
- **R-04** sozinha: melhora a execução, mas sem R-05 o volume pós-Começo ainda pode estagnar.
- **R-05** sozinha: sem R-04, o tempo é manual/autodeclarado; a evidência é fraca.
- **R-07** sozinha: melhora a percepção, mas não muda o motor.
- **R-11/R-12** sozinhas: resolvem medição, não a fase de entrada; não são pré-requisito.
- **R-15** sozinha: não cria volume comprovado no Começo — arquivo de outro app pode ser elapsed e `UNKNOWN`; depende de R-04/R-05 para virar progressão.

### 7.2 Alternativas consideradas

| Alternativa | Por que foi rejeitada | Quando reconsiderar |
|---|---|---|
| **A. Só baixar o mínimo para 15 min e manter o plano contínuo** | Não resolve a inexequibilidade de correr 20–30 min contínuos; o iniciante caminha no meio e o app não prescreve a alternância | Se o piloto mostrar que ele já corre 15 min contínuos |
| **B. Deixar o manual contar volume** | Contraria “conclusão não é clique” e a invariante `StrongRun`; abriria precedente para inflar volume | Se houver um registro com duração validada por timer/geolocalização |
| **C. Usar sRPE para liberar progressão em todos** | `R-LOAD-04`/ADR 0039 rejeitam; iniciantes superestimam fácil; risco de acelerar demais | Nunca sem uma regra específica e conservadora |
| **D. Implementar GPS nativo primeiro** | Não resolve o plano; adiciona permissão, bateria e privacidade antes de validar a fase | Depois do piloto, se pace/distância forem a fricção principal |
| **E. Exigir cinta de FC** | Adiciona hardware e BLE; o iniciante não tem; o talk test/RPE bastam na fase inicial | Se ele quiser precisão objetiva e já tiver o hardware |
| **F. Copiar um C25K de 8–9 semanas sem repetição** | E-03 mostra desistência/lesão e progressão percebida como rápida; E-05 mostra que 10% não é mágica | Nunca sem flexibilidade/repetição |
| **G. Não fazer nada e usar o app como está** | O irmão recebe um plano inexequível e ouve que o treino não conta | Não recomendado |

---

## 8. Desenho proposto

### 8.1 Fluxo do usuário

1. **Onboarding:** nome, nascimento, experiência; pergunta funcional “consegue correr 20 min seguidos conversando?”; disponibilidade (ideal 3 dias, 20–30 min); objetivo (consistência/25 min ou primeiro 5K).
2. **Hoje:** “Começo · semana 1 de 12 — 28 min · 6×(1 min corre + 2 min caminha) — esforço: conversa completa.”
3. **Como correr hoje:** aquecimento, blocos, recuperação, desaquecimento; “se não conseguir conversar, caminhe mais”.
4. **Execução:** timer do celular (fase B) ou sessão guiada (fase C); pausar/retomar; RPE/talk test no fim.
5. **Conclusão:** manual (duração + RPE) ou `GUIDED` (tempo + RPE + runningSec + talk test + dor).
6. **Revisão semanal:** semanas concluídas, tempo total, maior tempo contínuo, esforço médio, dor; “na próxima, +2 min correndo”.
7. **Repetição/formatura:** <2/3 repete; 25 min contínuos conversáveis ou 12 semanas sugerem formatura; usuário aceita; plano de iniciante assume.
8. **Transição:** +5 min/semana no longo por 4 semanas (25 → 30 → 35 → 40 → 45, `R-PLAN-03` emendada); depois regra normal; calibração opcional quando houver FC/pace.

> **Reconciliação 14/12/2026 (auditoria B-2, confirmada).** A v1.0 dizia "semana 3 = 28 min 6×(1+2)" — errado: 28 min 6×(1+2) é a **semana 1** da escada recomputada; e a formatura era "30 min contínuos" com semana 12 de 40 min, violando o teto `R-START-01` (15–35). Passa a valer: formatura aos **25 min contínuos** (semana 12 = 5 + 25 + 5 = 35 min) e ponte 25 → 45.

### 8.2 Escada de 12 semanas (recomputada 14/12/2026 — validar com profissional antes de virar regra)

| Semana | Estrutura | Total | Tempo correndo | Δ correndo |
|---|---|---|---|---|
| 0* (opcional, fora das 12) | Caminhada rápida 20–30 min | 20–30 min | 0 | — |
| 1 | 5 + 6×(1 corre / 2 caminha) + 5 | 28 min | 6 min | — |
| 2 | 5 + 4×(2 / 3) + 5 | 30 min | 8 min | +33% (+2 min) ⚠️ |
| 3 | 5 + 5×(2 / 2) + 5 | 30 min | 10 min | +25% (+2 min) |
| 4 | 5 + 4×(3 / 2) + 5 | 30 min | 12 min | +20% (+2 min) |
| 5 | 5 + 3×(5 / 2) + 5 | 31 min | 15 min | +25% (+3 min) |
| 6 | 5 + 4×(4 / 2) + 5 | 34 min | 16 min | +7% (+1 min) |
| 7 | 5 + 2×(8 / 4) + 5 | 34 min | 16 min | 0 (consolida) |
| 8 | 5 + 2×(10 / 2) + 5 | 34 min | 20 min | +25% (+4 min) |
| 9 | 5 + 20 min contínuos + 5 | 30 min | 20 min | 0 (transição: sai a caminhada) |
| 10 | 5 + 22 min contínuos + 5 | 32 min | 22 min | +10% (+2 min) |
| 11 | 5 + 24 min contínuos + 5 | 34 min | 24 min | +9% (+2 min) |
| 12 | 5 + 25 min contínuos + 5 | 35 min | 25 min | +4% (+1 min) |

**Cuidados:**
- A tabela era **ilustrativa com erros aritméticos na v1.0** (semanas 6 e 9 regrediam, semana 12 = 40 min violava o teto 15–35 de `R-START-01`, exemplo §8.1 contradizia a tabela — auditoria B-2, confirmada). A versão acima **recomputa**: tempo correndo **monotônico não-decrescente** (patamares nas semanas 7 e 9 são repetição/consolidação deliberadas, não regressão), total **limitado a 35 min** em todas as semanas, formatura aos **25 min contínuos**.
- **Monotonicidade de total vs. de corrida (reparo à auditoria):** o total inclui caminhada; exigir total estritamente monotônico através da remoção da caminhada seria fisiologicamente errado. O invariante é: **correndo monotônico + total dentro de [15, 35]**. A única queda de total (semana 8 → 9, 34 → 30) é a **transição declarada**: a caminhada intervalada sai, a dose corrida é mantida (20 min). Semanas 9–12 são a transição para 25 min contínuos; se o usuário não estiver confortável, repete.
- Saltos de tempo correndo: o primeiro salto (+33%, +2 min absolutos) e os de +25% excedem em % o sinal exploratório de E-06 (>30%/2 sem, HR 1,59, p=0,07, só lesões relacionadas à distância). Justificativa declarada: em base minúscula, **minutos absolutos mandam** — +2–4 min de caminhada-corrida cabem no teto de E-01 (+5–10 min/sessão a cada 1–2 semanas) e cada salto é gated por ≥80% adesão + RPE ≤6/talk test + sem dor, com repetição sem culpa. **Validação por profissional de educação física continua gate bloqueante antes de virar regra** (a v1.0 já pedia; mantém-se).
- O total deve encaixar na disponibilidade; uma sessão de 20 min usa menos repetições, não uma sessão de 28 min (o `WorkoutStructure.fittedTo` existe e encolhe repetições/tempo — auditoria M-4 parcial: o algoritmo genérico existe, mas a semântica WALK e o fit da escada walk-run ainda precisam de desenho + testes).
- A semana 0 existe para quem não consegue nem 1 min de corrida; caminhar é a dose. Ela conta adesão, não volume de corrida; o volume de corrida só começa quando `runningSec > 0`. **Ela está fora das 12** (12 semanas + semana 0 opcional, não 13 semanas de fase).
- Não há “longão”, “qualidade” nem “strides” na fase.

### 8.3 Regras propostas

| ID | Regra | Força | Evidência | Observação |
|---|---|---|---|---|
| `R-START-01` | Fase Começo: 3×/semana, 15–35 min, caminhada-corrida, esforço conversável; sem qualidade/longão/strides; 10–12 semanas (+ semana 0 opcional fora da conta); repete se <2/3 | `LIMITED` + **exceção explícita** proposta à política `SPORTS_SCIENCE.md` §3 (iniciantes em fase Começo podem aumentar *duração easy* até o teto, nunca qualidade) | E-01, E-03, E-04, E-08 | Substitui o split MODERATE/LIMITED da v1.0 (auditoria B-3, confirmada): invocar `R-PLAN-01 v2` como "princípio" não transfere força a regra que dispensa suas condições |
| `R-START-02` | Dor ≥3/10, alteração da passada ou piora no dia seguinte: parar/reduzir; não correr por cima | `STRONG` (segurança) | Consenso; `R-SAFE-01`/§9.2 | Não é diagnóstico |
| `R-START-03` | Fácil = “consigo conversar em frases completas”; se não, caminhar/desacelerar; RPE é secundário | `MODERATE` | E-08, E-10 | Talk test é grosseiro, mas melhor que número solto |
| `R-START-04` | Formatura após 25 min contínuos conversáveis, sem dor, ou 12 semanas; calibração só depois | `LIMITED` | E-01, E-02 | Evita TT precoce. Reconciliação 14/12/2026: era 30 min; 30 estourava o teto 35 com aquecimento/desAquecimento e não cabia na escada recomputada |
| `R-PLAN-14` | Progressão por tempo para iniciante sem carga objetiva: +6%, teto +10 min/semana, ≥80% adesão, RPE ≤6/talk test, sem dor; nunca libera qualidade | `LIMITED` + **exceção explícita** proposta à política §3 (mesma de `R-START-01`) | E-01, E-09 | Substitui a dependência de `objectiveDataState` apenas para volume fácil; a força MODERATE da v1.0 foi abandonada (B-3) |
| `R-CAL-04` | Sem TT de 30 min antes da formatura; sem FC/pace, RPE/tempo continuam válidos | `LIMITED` | E-01, E-02 | Protege o iniciante |
| `R-EVID-01` | `GUIDED` = evidência média-alta de sessão realizada (início/fim/pausas + `runningSec` quando houver); baixa para `runningSec` não observado e para pace/FC; RPE é autorreportado | `STRONG` (política) | ADR 0024 | Reconciliação 14/12/2026 (M-5 parcial): a v1.0 dizia "forte para tempo"; ADR 0024 diz "média-alta para duração, baixa para distância". Não inventa dados |
| `R-PER-02` (emenda) | Começo não recebe strides/intro fartlek; após formatura, volta a regra atual | `MODERATE` | E-03, E-05 | Evita estímulo neuromuscular precoce |
| `R-PLAN-03` (emenda) | Após a formatura, o “longo” cresce +5 min/semana por 4 semanas (25 → 30 → 35 → 40 → 45) antes de voltar ao +10 | `LIMITED` | E-06 | Suaviza 25 → 45 min. Reconciliação 14/12/2026: a ponte partia de 30; com formatura aos 25, são 4 degraus até o piso 45 |
| `R-RACE-05` | Prova durante o Começo é meta de conclusão, sem previsão de tempo/pace; sem taper agressivo. **Guard a definir no ADR 0087**: criar prova durante o Começo é bloqueado, ou é só data-alvo sem macro, com transição Começo→macro ao graduar | `LIMITED` | E-03, E-04 | Se ele marcar um 5K. Omissão M-8 reconhecida: a v1.0 não dizia onde o guard mora |

**Ponto de auditoria (resolvido na reconciliação):** a classificação `MODERATE` do princípio foi **abandonada**. `R-START-01` e `R-PLAN-14` passam a `LIMITED` com **exceção explícita e escopada na política §3** ("iniciantes em fase Começo podem aumentar *duração easy* até o teto, nunca qualidade") — exatamente o plano B que a v1.0 já previa no Ap. D §4. O ADR 0087 leva a emenda do `SPORTS_SCIENCE.md` §3/§14.

### 8.4 Modelo de evidência e progressão

| Evidência | O que prova | O que não prova | Uso |
|---|---|---|---|
| `ACTIVITY` (FIT/TCX/GPX/Health Connect) | Corrida real com tempo/distância/FC | Nada, se o arquivo for de outro dia/modalidade | Volume/carga/zonas; qualidade quando os gates permitirem |
| `GUIDED` | Tempo de sessão medido pelo app, com pausas e `runningSec` | Pace/FC/distância; o usuário pode iniciar e não correr | Volume por tempo; sRPE; adesão; não libera qualidade |
| `MANUAL` | Declaração de duração + RPE | Tempo real, distância, intensidade objetiva | Adesão; escada do Começo; **não** volume pós-Começo |
| `LEGACY_UNVERIFIED` | Histórico antigo | Qualquer promoção a verdade | Somente leitura |

**Regra de ouro:** `GUIDED` é forte para **tempo**, não para **pace**. O app não deve exibir pace/FC de uma sessão guiada sem GPS/FC.

### 8.5 Modelo de dados (proposta mínima)

Room v29, migração aditiva, sem `fallbackToDestructiveMigration`:

| Tabela | Campo | Tipo | Default | Uso |
|---|---|---|---|---|
| `athlete_profile` | `trainingStage` | TEXT | `STANDARD` | `START_TO_RUN`/`STANDARD` |
| `athlete_profile` | `stageStartedOn` | INTEGER (epoch day) | NULL | Data de início do Começo |
| `weekly_plans` | `startToRunWeek` | INTEGER | NULL | Semana 1..12; permite repetir/avançar |
| `session_executions` | `runningSec` | INTEGER | NULL | Tempo correndo na sessão guiada |
| `session_executions` | `talkTest` | TEXT | NULL | `PASS`/`FAIL`/`UNKNOWN` |
| `session_executions` | `painScale` | INTEGER | NULL | 0–10; segurança e progressão |

**Por que não criar tabela nova:** `session_executions` já tem `startedAt`, `endedAt`, `pausesJson`, `durationSec`, `rpe`, `source`. O `GUIDED` cabe. O `runningSec` é a única informação que falta para separar tempo correndo de tempo caminhando.

**Impactos:** export/reset incluem os campos; `DATA_MODEL.md`/`ARCHITECTURE.md`/testes de migração; nenhum dado real no repo.

### 8.6 Sessão guiada — arquitetura

- **Domínio puro:** `GuidedTimeline` achata `WorkoutStructure` em segmentos (aquecimento, work/recovery, cool-down, restante fácil), com segundos, rótulos e cues. Testável sem Android.
- **Serviço:** foreground service com tipo **`health`** (`FOREGROUND_SERVICE_HEALTH`) e uma permissão de runtime que satisfaça o prerequisito. A mais independente é `ACTIVITY_RECOGNITION`; as permissões de Health Connect podem não estar concedidas. Alternativa para build pessoal: `specialUse`.
- **Notificação:** pausar/retomar/encerrar; sem dados de saúde no texto.
- **Áudio:** `ToneGenerator`/`SoundPool` + `Vibrator`; TTS opcional (`TextToSpeech`) com `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` para baixar a música. Sem dependência nova.
- **Persistência:** estado em DataStore (sessão, início, pausas, segmento) para sobreviver a morte do processo; a linha `GUIDED` é gravada ao final. Se o app morrer, oferecer “retomar treino”.
- **Permissões:** `POST_NOTIFICATIONS` já declarada; pedir no primeiro “Começar”; se negada, manter a tela ligada como fallback e explicar.
- **Android 14+:** declarar `foregroundServiceType="health"` e `FOREGROUND_SERVICE_HEALTH`; a doc do Android exige uma das permissões de saúde/atividade. Validar no aparelho do irmão.
- **Sem GPS nesta fase.** Sem BLE. Sem novas dependências.

### 8.7 UI e copy (propostas)

**Onboarding**
> “Você consegue correr 20 minutos seguidos, mesmo devagar, mantendo uma conversa?”
> - Não, estou começando do zero.
> - Consigo com pausas.
> - Sim, consigo.

**Hoje**
> “Começo · semana 1 de 12”
> “28 min · 6 × (1 min corre + 2 min caminha)”
> “Esforço: conversa completa”
> “Como correr hoje”

**Briefing**
> “Hoje é dia de alternar. Aqueça 5 min caminhando. Depois, 6 vezes: 1 min correndo devagar + 2 min caminhando. Termine com 5 min de caminhada. Se não conseguir conversar, diminua a corrida.”

**Conclusão**
> “Conseguiu conversar durante a corrida?” [Sim / Não / Não sei]
> “Como foi o esforço?” [1–10 com âncoras verbais, alvo 48 dp]
> “Sentiu dor?” [Não / Leve / Forte]
> “No começo, o registro sem corrida conta para a sua sequência e para a carga estimada pelo esforço; não entra em volume, carga medida ou zonas.”

**Revisão semanal**
> “Semana 1 de 12 concluída: 3 de 3, 84 min, esforço médio 4/10, sem dor. Na próxima, 4×(2 corre + 3 caminha).”

**Semana perdida**
> “Você fez 1 de 3. A próxima repete a mesma dose — o corpo precisa de repetição, não de pressa.”

**Formatura**
> “Você completou 25 min correndo sem parar e conversando. Quer começar o plano de iniciante? A partir daqui, o app pode aumentar o volume aos poucos e, quando você tiver FC/ritmo, liberar mais precisão.”

**Calibração**
> “A calibração vem depois do começo. Por enquanto, o esforço e o tempo são o seu alvo; não há pace/FC inventados.”

**Tendências**
> “Sem relógio, o que conta: tempo por semana, sessões concluídas, maior tempo contínuo, esforço e como você se sentiu. Pace/FC aparecem quando você tiver uma fonte.”

### 8.8 Prontidão, calor e segurança

- **Prontidão:** só check-in; pesos renormalizados; confiança baixa; não bloquear o fácil. A copy deve dizer “com dados parciais” e não “recuperação ruim”.
- **Calor:** previsão pode pré-preencher o check-in; no Começo, “mais caminhada, início do dia, sombra”; não compensar pace. `R-PLAN-07` continua `LIMITED`.
- **Dor:** `R-START-02`; dor ≥3/10 ou que altera a passada → parar/reduzir; dor matinal >30 min ou piora no dia seguinte → descanso e considerar avaliação.
- **Triagem:** uma tela curta antes do Começo (coração, dor no peito, tontura, orientação médica). Se positivo, encaminhar; o app não diagnostica. É uma recomendação de produto/segurança, não uma alegação científica.
- **IMC elevado:** a fase Começo já é conservadora; se houver desconforto, mais caminhada e cross-training de baixo impacto (esteira/bicicleta), sem prescrever emagrecimento. O app não usa IMC para liberar ou bloquear; usa dor e tolerância. `SPORTS_SCIENCE` §9.4 continua valendo.
  > **Reconciliação 14/12/2026 (auditoria M-11, confirmada):** divergência doc×código pré-existente registrada — `SPORTS_SCIENCE.md:578-580` diz "com IMC elevado, progressão conservadora…", mas o código não usa IMC (grep vazio). A frase acima resolveu em silêncio a favor do código. Decisão levada ao ADR 0087: manter §9.4 só como copy/conduta (mais caminhada, cross-training), **sem gate por IMC**.

### 8.9 O que não construir agora

- GPS nativo, mapas, story com rota, recordes de pace. Leitura de `ExerciseSession` de terceiros também fica para o F7 (§4.2/R-15).
- BLE/cinta de FC.
- `ExerciseSession` do Health Connect (pode vir depois; é útil, mas não é o bloqueio).
- Social, ranking, desafios, streaks.
- Musculação, nutrição, emagrecimento.
- Player guiado do TT de 30 min (só depois da formatura).
- Novas dependências de áudio/gráfico.
- **Melhorar o file picker como prioridade:** o arquivo não é o gargalo do Começo puro. Para o sub-perfil com celular (§4.2), o share intent/picker atual basta; o ganho maior pós-piloto é ler `ExerciseSession` (R-15), não ensinar exportação.

A fase Começo é uma **porta de entrada**, não um produto paralelo: quando o usuário tiver FC/pace (celular, relógio ou cinta), o mesmo motor volta a usar os dados objetivos e a liberar mais precisão, sem reescrever o histórico.

---

## 9. Roadmap e critérios de aceite

| Fatia | Entrega | Critério de aceite | Testes | Docs |
|---|---|---|---|---|
| **F0** | ADR 0087 + regras/evidências + decisão da escada | Regras/evidências revisadas; tensão `LIMITED` resolvida; nenhum código de treino | — | `SPORTS_SCIENCE`, `DECISIONS`, `PRODUCT`, `ARCHITECTURE` |
| **F1** | `TrainingStage`, `stageStartedOn`, schema v29, onboarding, Perfil | Perfil Começo persiste; migração aditiva; pergunta funcional; testes | Migração, onboarding, perfil | `DATA_MODEL`, `ARCHITECTURE` |
| **F2** | `StartToRunLadder` + `StartToRunWeekGenerator` | 3 sessões; 15–35 min; sem qualidade/longão/strides; repete se <2/3; encaixa na disponibilidade | `StartToRunLadderTest`, `StartToRunWeekGeneratorTest`, golden `G-START-01` | `SPORTS_SCIENCE`, `TESTING` |
| **F3** | Prescrição, briefing, card, conclusão manual, revisão/Tendências | Usuário entende e registra; semana avança; sem pace/FC inventados; copy não desmotiva | Domínio, UI, goldens, TalkBack | `PRODUCT`, `COMMUNICATION` |
| **F4** | Sessão guiada `GUIDED` | Timeline; FGS; cues; pausa; tela apagada; RPE/talk test; `runningSec`; retomada | Domínio timeline, Robolectric, goldens | `ARCHITECTURE`, `DATA_MODEL`, `PRIVACY` |
| **F5** | Progressão por tempo + projeção de `GUIDED` | +6% com teto; sem qualidade; copy; testes de no-growth | `VolumeProgressionTest`, `WeeklyPlanGeneratorTest`, golden `G-START-02` | `SPORTS_SCIENCE`, `TESTING` |
| **F6** | Piloto de 4 semanas | ≥8/12 sessões; sem lesão; entende; quer continuar; feedback | Protocolo manual | `PROGRESS` |
| **F7** | Pós-piloto: ler `ExerciseSession` de terceiros (R-15); avaliar fricção do arquivo com o irmão; GPS nativo/BLE só com ADR próprio | ≥1 import de app genérico testado fim a fim; modalidade curada ou declarada; sem OAuth/backend | Testes de mapeamento + dedup | `ROADMAP` |

**Mínimo antes do irmão começar:** F0–F3. O F4 melhora a experiência; o F5 evita a estagnação pós-Começo. O F7 não é pré-requisito.

### 9.1 Matriz de testes mínima

- **Domínio:** escada, encaixe na disponibilidade, repetição/avanço, formatura, proibição de qualidade/longão/strides, tempo-only, sRPE, `GUIDED` timeline.
- **Dados:** migração v28→v29; `recordGuidedExecution`; 1:1; pausas; export/reset; `runningSec`/`talkTest`/`pain`.
- **UI:** onboarding; card do Começo; briefing; conclusão manual; revisão; Tendências; estados vazios; TalkBack; dark/light.
- **Goldens:** `G-START-01` (semana 1/6/12; 20/30 min; repetição/formatura), `G-START-02` (tempo-only), telas do Começo.
- **Regressão:** perfil user 0 (intermediário, com dados) não muda; `R-PRESC-04` preservada; `PlanUpgrade`/`PlanReplanner`/`CycleOverview` não tocam semanas de Começo.

---

## 10. Piloto com o irmão

### 10.1 Protocolo

- **Semana 0:** onboarding; pergunta funcional; disponibilidade 3×30 min; objetivo “correr 30 min seguidos” (ou 5K com data ≥16 semanas); sem Health Connect; sem IA.
- **Semanas 1–4:** 3 sessões/semana; check-in antes; registro manual (ou guiado, se F4 estiver pronto); repetir semana se <2/3.
- **Feedback semanal (5 perguntas):**
  1. Quantas sessões você fez? Conseguiu seguir os intervalos?
  2. O esforço estava conversável? O que te fez correr mais forte?
  3. Sentiu alguma dor? Onde e quando?
  4. O app deixou claro o que fazer hoje? O que confundiu?
  5. Você quer continuar na próxima semana? Por quê?
- **Critérios de sucesso:** ≥8/12 sessões; sem lesão que interrompa; ele explica o plano com as próprias palavras; quer continuar. Não medir peso, pace ou distância.
- **Segurança:** dor ≥3/10, dor que altera a passada, dor no peito, tontura ou falta de ar anormal → parar e procurar avaliação. O app não diagnostica.

### 10.2 O que observar

- Ele entende “conversa completa” ou acha que é “correr devagar”?
- Ele usa o timer do celular ou se perde nos intervalos?
- Ele registra “fiz sem registro” ou desiste de registrar?
- Ele acha que o app está “quebrado” por não ter FC/pace?
- Ele repete a semana sem se sentir culpado?
- Ele sente que evolui mesmo sem pace?
- Ele registra em outro app de celular? Tentou trazer o treino (arquivo ou Health Connect)? A modalidade veio certa?
- O tempo importado bate com o tempo corrido (pausas inflaram a duração)?

### 10.3 Distribuição

- Celular Android 12+ (minSdk 31); confirmar modelo/versão.
- APK debug via `./gradlew :app:assembleDebug`; ou `./install.sh` com o aparelho conectado.
- Instalar **sem token de IA** (Enter vazio); o determinístico funciona.
- Mesmo debug keystore para atualizações com `adb install -r`; se mudar, os dados podem ser perdidos.
- Dados ficam no celular; sem conta/analytics; não pedir arquivos de saúde; prints sanitizados.
- Se usar o timer guiado: desativar otimização de bateria para o MeuCoach; testar tela apagada/fone.
- Sem crash reporting; pedir descrição e, se necessário, `adb logcat` sem dados de saúde.

---

## 11. Riscos

| Risco | Prob. | Impacto | Mitigação |
|---|---|---|---|
| Lesão em novato | Média | Alto | Caminhada-corrida, 3×/semana, progressão lenta, repetição, dor como sinal, sem qualidade, sem tênis/pace novos |
| IMC elevado/impacto | Média | Médio | Caminhada-corrida, cross-training de baixo impacto, sem prescrição de emagrecimento; usar dor/tolerância |
| Desistência | Alta | Alto | Sem culpa, semanas repetíveis, sessões curtas, marcos de tempo contínuo, voz de apoio, parceiro humano |
| Dado subjetivo inflado | Média | Médio | Timer para volume; manual só adesão; RPE ≤6/talk test; teto +6%; qualidade bloqueada; check-in |
| App parecer vazio/quebrado | Alta | Médio | Modo Começo explícito; Tendências por tempo/consistência; empty states honestos; tutorial |
| Import genérico com modalidade/duração erradas | Média | Baixo | Cura por rota + declaração manual + copy de elapsed; `UNKNOWN` nunca calibra nem auto-conclui prova |
| Conflito com macro/taper/prova/replan | Média | Médio | Gerador separado; guards em `PlanUpgrade`/`PlanReplanner`/`CycleOverview`; prova = conclusão |
| Transição 30→45 min | Média | Médio | Ponte +5 min/semana por 4 semanas; “Corrida mais longa” |
| Calor de Natal | Alta | Médio | Check-in + previsão; mais caminhada; início do dia; não compensar pace |
| FGS/áudio falharem | Média | Médio | Testar tela apagada, fone, bateria; fallback tela ligada/beeps; permissão negada não impede manual |
| Privacidade | Baixa | Alto | Sem GPS na fase Começo; notificação sem dados de saúde; export/delete; sem analytics |
| Escopo virar “outro C25K” | Média | Médio | Diferencial: explicabilidade, adaptação, transição para o motor completo; não prometer 5K em 8 semanas |
| Regra `LIMITED` mal resolvida | Média | Alto | ADR 0087 separa princípio/escada; auditoria independente |
| Migration/export/reset quebrados | Média | Alto | Migração aditiva testada; round-trip; `DATA_MODEL`/export; reset |
| Regressão no user 0 | Baixa | Alto | Testes de perfil intermediário; nenhum caminho novo para quem tem dados; flags de estágio |

---

## 12. Decisões abertas

| ID | Decisão | Opções | Recomendação | Consequência |
|---|---|---|---|---|
| **D-01** | Escopo da primeira entrega | A: só plano; B: plano + manual; C: plano + guiado | **B** primeiro, C em seguida | B permite começar em dias; C melhora a execução |
| **D-02** | Objetivo do irmão | Consistência/25 min; primeiro 5K | **Consistência/25 min** primeiro | 5K exige data ≥16 semanas e gestão de expectativa |
| **D-03** | GPS agora? | Sim; não | **Não** nas primeiras 12 semanas | GPS adiciona permissão/bateria/privacidade sem resolver o plano |
| **D-04** | Manual vira volume? | Sim; não | **Não**; `GUIDED` para volume | Preserva “conclusão não é clique”; a escada avança por adesão |
| **D-05** | FGS | `health` + `ACTIVITY_RECOGNITION`; `specialUse` | **`health`** se distribuir; `specialUse` se build pessoal | `health` é correto para fitness; exige permissão |
| **D-06** | Triagem de segurança | Sim; não | **Sim**, curta | Reduz risco; adiciona 1 tela |
| **D-07** | Modelo de estágio | `TrainingStage` separado; booleano | **`TrainingStage`** | Melhor para gerador/formatura/upgrade |
| **D-08** | Força da progressão por tempo | `MODERATE` (princípio) + `LIMITED` (escada); ou exceção na política | **Exceção explícita na política §3** (`LIMITED` + escopo Começo) | Reconciliação 14/12/2026 (B-3): split abandonado; exceção resolve de verdade, não troca o nome |
| **D-09** | Duração do piloto | 2; 4; 8 semanas | **4 semanas** | 2 é pouco para ver repetição/adesão; 8 atrasa o aprendizado |
| **D-10** | 5K | Meta de conclusão; meta de tempo | **Conclusão** | Sem previsão de pace; sem promessa |
| **D-11** | Ler `ExerciseSession` agora? | Agora; pós-piloto (F7) | **Pós-piloto** | Sem OAuth/backend por app; só leitura com permissão explícita; arquivo cobre o piloto |

### 12.1 Perguntas abertas para o auditor (Q)

| ID | Pergunta | Por que importa |
|---|---|---|
| **Q-01** | O código realmente bloqueia progressão sem carga objetiva, ou há um caminho não lido? | Se houver, o problema central desaparece |
| **Q-02** | O `MANUAL` é mesmo adesão pura, ou algum consumidor o trata como volume? | Muda a necessidade de `GUIDED`/schema |
| **Q-03** | O `GUIDED` cabe em `session_executions` sem tabela nova? | Define o tamanho da fatia |
| **Q-04** | A progressão por tempo sem carga objetiva é cientificamente defensável? | Muda a regra, a força e a copy |
| **Q-05** | A classificação `MODERATE` do princípio é honesta ou racionalização? | Muda a política §3 e o ADR |
| **Q-06** | A escada de 12 semanas é conservadora, agressiva ou arbitrária? | Muda o produto e o piloto |
| **Q-07** | O mínimo de 15 min é seguro e compatível com `R-PER-02`/`R-PLAN-03`? | Muda a acessibilidade e os testes |
| **Q-08** | O FGS `health` + `ACTIVITY_RECOGNITION` é viável no Android 12–16? | Muda a arquitetura da sessão guiada |
| **Q-09** | O modo “sem relógio” cria um produto de segunda classe? | Muda a UX e a estratégia |
| **Q-10** | Há uma solução mais barata que entregue 80% do valor? | Pode evitar o escopo F1–F7 |
| **Q-11** | O import genérico (arquivo + futuro `ExerciseSession`) cobre o corredor com celular sem criar um segundo caminho de verdade? | Se não, o F7 precisa redesenhar a entrada de treinos de terceiros |

---

## 13. Conclusão

O MeuCoach não precisa de um novo sensor para servir quem está começando; precisa de uma **fase de entrada** e de uma **regra de progressão por tempo** que respeite a hierarquia de evidência. A arquitetura atual já tem check-in, RPE, sRPE, `WorkoutStructure`, briefing e o contrato `GUIDED`; o que falta é ligar esses pontos e remover a dependência exclusiva de carga objetiva para o volume fácil de um iniciante.

A recomendação é conservadora de propósito: **primeiro o plano e o registro manual; depois o cronômetro guiado; GPS/BLE só se o piloto mostrar necessidade.** Para o sub-perfil que corre com celular e app genérico (§4.2), o arquivo atual basta para o piloto; a leitura de `ExerciseSession` fica para o F7, sem mudar a Fase A. O maior risco não é tecnológico, é científico: transformar “progressão por tempo” em uma regra `LIMITED` que finge ser forte. O ADR 0087 e a auditoria independente existem para impedir isso.

---

## Apêndice A — Referências

1. American College of Sports Medicine. *ACSM's Guidelines for Exercise Testing and Prescription*. 10th ed. Philadelphia: Wolters Kluwer, 2018.
2. Relph N, Taylor SL, Christian DL, Dey P, Owen MB. “Couch-to-5k or Couch to Ouch to Couch!?” Who Takes Part in Beginner Runner Programmes in the UK and Is Non-Completion Linked to Musculoskeletal Injury? *Int J Environ Res Public Health*. 2023;20(17):6682. doi:10.3390/ijerph20176682. PMID 37681822.
3. Ooms L, Veenhof C, de Bakker DH. Effectiveness of Start to Run, a 6-week training program for novice runners, on increasing health-enhancing physical activity: a controlled study. *BMC Public Health*. 2013;13:697. doi:10.1186/1471-2458-13-697. PMID 23898920.
4. Buist I, Bredeweg SW, van Mechelen W, et al. No effect of a graded training program on the number of running-related injuries in novice runners: a randomized controlled trial. *Am J Sports Med*. 2008;36(1):33–39. doi:10.1177/0363546507307505. PMID 17940147.
5. Nielsen RO, Parner ET, Nohr EA, Sørensen H, Lind M, Rasmussen S. Excessive progression in weekly running distance and risk of running-related injuries: an association which varies according to type of injury. *J Orthop Sports Phys Ther*. 2014;44(10):739–747. doi:10.2519/jospt.2014.5164. PMID 25155475.
6. The NLstart2run study: Training-related factors associated with running-related injuries in novice runners. *J Sci Med Sport*. 2015. PMID 26452583.
7. Reasons and predictors of discontinuation of running after a running program for novice runners. *J Sci Med Sport*. 2018. doi:10.1016/j.jsams.2018.06.003.
8. Bok D, Rakovac M, Foster C. An Examination and Critique of Subjective Methods to Determine Exercise Intensity: The Talk Test, Feeling Scale, and Rating of Perceived Exertion. *Sports Med*. 2022;52(9):2085–2109. doi:10.1007/s40279-022-01690-3. PMID 35507232.
9. Reed JL, Pipe AL. The talk test: a useful tool for prescribing and monitoring exercise intensity. *Curr Opin Cardiol*. 2014;29(5):475–480. doi:10.1097/HCO.0000000000000097. PMID 25010379.
10. Haddad M, Stylianides G, Djaoui L, Dellal A, Chamari K. Session-RPE Method for Training Load Monitoring: Validity, Ecological Usefulness, and Influencing Factors. *Front Neurosci*. 2017;11:612. doi:10.3389/fnins.2017.00612. PMID 29163016.
11. Nguyen AP, Kisita V, Van Cant J, Monnet T, Bosquet L. Reproducibility of Rate of Perceived Exertion–Based Self-Selected Running Speeds on Indoor Track and Treadmill Conditions in Recreational Runners. *J Strength Cond Res*. 2025/2026;40(2):e125–e130. doi:10.1519/JSC.0000000000005293.
12. Validity of a GPS-enabled iPhone “app” to measure physical activity. *J Sports Sci*. 2015. doi:10.1080/02640414.2014.994659.
13. Software Correction of Speed Measurement Determined by Phone GNSS Modules in Applications for Runners. *Sensors*. 2023. PMC10007219.
14. Validation of the National Health and Nutritional Survey (NHANES) single-item self-reported sleep duration against wrist-worn accelerometer. *Sleep Breath*. 2021. doi:10.1007/s11325-021-02542-6. PMC9663342.
15. Sleep duration: how well do self-reports reflect objective measures? The CARDIA Sleep Study. 2009. PMC2785092.
16. ACE IFT Model for Cardiorespiratory Training, Fase 1 (prática profissional; usado apenas como corroboração, nível D).
17. World Health Organization. *WHO Guidelines on Physical Activity and Sedentary Behaviour*. Geneva: WHO, 2020.

---

## Apêndice B — Checklist de auditoria

> Rode a partir da raiz do repositório. Se o commit mudou, use os símbolos; os números de linha podem ter deslocado.

| Claim | Comando | Esperado | O que falsifica |
|---|---|---|---|
| F-01 | `rg -n "easyTemplates|stridesBase|introFartlek|run.?walk|caminhada" core/domain/src/main/kotlin/com/meucoach/core/domain/prescription` | Só Rodagem/strides/intro; nenhum run/walk no caminho padrão | Existir template de caminhada-corrida no caminho do iniciante |
| F-02 | `rg -n "MIN_EASY_MINUTES|MIN_LONG_MINUTES|MIN_QUALITY_MINUTES" core/model/src/main/kotlin/com/meucoach/core/model/SessionDayRules.kt` | 20/30/25 | Haver mínimo menor para começo |
| F-03 | `rg -n "longRunFloorMinutes|LONG_RUN_RAMP_MIN|LONG_RUN_TITLE|LONG_RUN_HONEST_TITLE" core/domain/src/main/kotlin/com/meucoach/core/domain/prescription/WeeklyPlanGenerator.kt` | 45/60; +10 min; títulos | Haver branch de começo que substitui o longão |
| F-04 | `rg -n "ActivitySource.MANUAL|isStrong|strongCompletionRatio|não entra em volume" app/src/main/kotlin/com/meucoach/app/application core/domain/src/main/kotlin/com/meucoach/core/domain/prescription core/model/src/main/kotlin/com/meucoach/core/model/SessionExecution.kt` | MANUAL excluído; aviso; não strong | Algum consumidor de volume contar MANUAL |
| F-05 | `rg -n "objectiveDataState|permitsProgression|loadKnown|LOAD_UNKNOWN|ACWR_UNRELIABLE" core/domain/src/main/kotlin/com/meucoach/core/domain` | KNOWN exigido; bloqueios | `objectiveDataState` ficar KNOWN com sRPE |
| F-06 | `rg -n "recordGuidedExecution" .` e `rg -n "CompletionEvidence.GUIDED|GUIDED ->" app/src/main/kotlin/com/meucoach/app/application/CompleteSession.kt core/data/src/main/kotlin/com/meucoach/core/data/repository/SessionExecutionRepository.kt` | Sem `recordGuidedExecution`; GUIDED recusado | Existir caminho de gravação de GUIDED |
| F-07 | `rg -n "Tier C|2 semanas|30 min|player guiado|teste de 30" docs/SPORTS_SCIENCE.md docs/PRODUCT.md` | Tier C 2 semanas; sem player | UI já bloquear TT por estágio |
| F-08 | `rg -n "Experience|BEGINNER|startToRun|trainingStage|stageStartedOn" core/model/src/main/kotlin/com/meucoach/core/model/AthleteProfile.kt app/src/main/kotlin/com/meucoach/app/ui/onboarding` | Só Experience; sem estágio | Existir campo de estágio/pergunta funcional |
| F-09 | `rg -n "RpeChips|EASY_RPE|Esforço percebido|1 a 10" app/src/main/kotlin/com/meucoach/app/ui/today core/domain/src/main/kotlin/com/meucoach/core/domain/prescription docs/GLOSSARY.md` | Chips numéricos; EASY_RPE 4 | Haver âncoras verbais na UI |
| F-10 | `rg -n "LIMITED|aumento de carga|conserva, nunca" docs/SPORTS_SCIENCE.md docs/adr/0039-load-from-subjective-srpe.md` | Política explícita | Haver exceção documentada |
| F-11 | `rg -n "ExerciseSessionRecord|READ_EXERCISE|ExerciseSession" core/data/src/main app/src/main docs/ARCHITECTURE.md` | Sem leitura de ExerciseSession | Haver leitura |
| F-12 | `rg -n "Importar uma corrida|Health Connect deixam|carga estimada|sem dados" docs/PROGRESS.md app/src/main/kotlin/com/meucoach/app/ui` | Tutorial e copy | Haver modo “sem relógio” completo |
| DOC-01 | `rg -n "Room v17|VERSION = 28|v27" README.md core/data/src/main/kotlin/com/meucoach/core/data/db/MeuCoachDatabase.kt docs/ARCHITECTURE.md` | Drift | Docs atualizados |
| DOC-02 | `git status --short` | README/install modificados | Mudanças commitadas/analisadas |

### B.1 Testes que o auditor pode rodar (sem alterar código)

```bash
./gradlew :core:domain:test
./gradlew :core:data:testDebugUnitTest
./gradlew :app:testDebugUnitTest
./gradlew spotlessCheck
```

Se o auditor for implementar algo, os gates completos do `AGENTS.md` se aplicam: `assembleDebug`, `check`, `spotlessCheck`, `koverVerify` quando aplicável, lint sem erros, docs e `PROGRESS`.

---

## Apêndice C — Prompt para auditoria independente

O prompt completo usado na auditoria está preservado no histórico do Git (`docs/PROMPT_AUDITORIA_INICIANTE_SEM_VESTIVEL.md` até a limpeza de 15/12/2026); abaixo está a versão resumida, para referência rápida.

```text
Você é um auditor independente e cético do MeuCoach. Sua tarefa é confrontar a análise em
docs/ANALISE_INICIANTE_SEM_VESTIVEL.md, não concordar com ela.

CONTEXTO
- Repositório: /home/rafaellima/Projects/meucoach
- Commit analisado: 788d6344
- A árvore pode ter mudanças não commitadas (README.md/install.sh no momento da análise).
  Rode `git status` e não atribua a esta análise o que não está no commit.
- Documento-alvo: docs/ANALISE_INICIANTE_SEM_VESTIVEL.md
- Leia antes: AGENTS.md, docs/PROGRESS.md, docs/PRODUCT.md, docs/ARCHITECTURE.md,
  docs/SPORTS_SCIENCE.md, docs/DECISIONS.md, docs/TESTING.md e os ADRs citados.

ACESSO
- Você tem o mesmo acesso da sessão que produziu a análise: shell, leitura de arquivos,
  busca, web e Context7.
- Não altere código. Se o modo permitir, grave apenas o relatório de auditoria em
  docs/archive/AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md.
- Não use dados reais de saúde. Não rode comandos destrutivos.
- Use `git show 788d6344:...` quando precisar do estado exato do commit.

O QUE AUDITAR
1. Fidelidade factual: para cada F-01..F-12, verifique o símbolo, o arquivo e a linha.
   Aponte qualquer afirmação que o código/docs não sustentem.
2. Evidência externa: para cada E-01..E-13, confira se a citação existe, se o achado é
   realmente o que o documento diz e se os limites foram respeitados. Aponte overreach.
3. Lacunas: procure caminhos alternativos que o documento não viu (outro gerador,
   outro consumidor de volume, outro caminho GUIDED, outro gate de calibração).
4. Recomendação: a fase Começo é o desenho mais simples? Há alternativa mais barata?
   A escada de 12 semanas é defensável? O tempo-only progression viola a política
   `LIMITED`? A solução de força (MODERATE/LIMITED) é honesta ou racionalização?
5. Ciência: a extrapolação de ACSM/C25K/Start2Run para um único iniciante adulto é
   razoável? O talk test/RPE é suficiente? O sRPE continua no lugar certo? O 5K em
   16–20 semanas é promessa ou estimativa?
6. Engenharia: a proposta de schema v29 é mínima? O `GUIDED` cabe em
   `session_executions`? O FGS `health` + `ACTIVITY_RECOGNITION` é viável? O áudio/TTS
   é necessário? O GPS está corretamente adiado? Há risco de regressão no usuário 0?
7. Segurança/privacidade: triagem, dor, calor, notificação, export/reset, dados
   locais, permissões, Android 12–16, bateria.
8. UX/copy: a copy do Começo é clara para um iniciante? O app parece quebrado sem
   FC/pace? O RPE tem âncoras? O “sem culpa” é preservado?
9. Consistência interna: IDs, contagens, versões, regras, datas, tabelas; alguma
   recomendação contradiz outra? Algum “fato” é na verdade julgamento?
10. O que falta: testes, migração, documentação, roadmap, critérios de aceite,
    alternativa de distribuição, plano de piloto, riscos.

FORMATO DO RELATÓRIO
- Veredito executivo: APROVADO / APROVADO COM MUDANÇAS / REJEITADO.
- Tabela de achados: ID do claim, severidade (BLOCKER/MAJOR/MINOR/NIT), evidência
  (arquivo:linha ou fonte), problema, correção sugerida, confiança.
- Tabela de evidência: citação, claim do documento, veredito, correção.
- Lista de omissões e riscos não cobertos.
- Recomendação de próximo passo (o que implementar primeiro, o que não implementar).
- Se gravar arquivo, use o mesmo tom auditável: claims, evidências, limites.

REGRAS
- Não presuma que a análise está certa. Se ela estiver certa, diga por quê, com
  evidência. Se estiver errada, mostre o código/doc/fonte.
- Não reescreva a análise inteira; aponte e corrija.
- Não invente números, linhas ou citações.
- Se não conseguir verificar algo, declare “não verificado” e o que faltou.
- O objetivo é permitir uma decisão consciente, não defender uma posição.
```

---

## Apêndice D — Esqueleto do ADR 0087 (não aceito; só proposta)

> Não criar o ADR como “aceito” antes da auditoria/decisão. Este esqueleto serve para a próxima sessão.

```text
# ADR 0087 — Treino sem vestível: fase Começo, evidência por tempo e progressão de iniciante

Status: proposto
Data: 13/12/2026
Relacionados: ADR 0024 (evidência), ADR 0026 (cobertura), ADR 0039 (sRPE),
ADR 0045/0067 (longão), ADR 0085 (modalidade), SPORTS_SCIENCE §3/§4/§6/§7/§8/§14.

## 1. Contexto
- Usuário sem relógio/vestível, iniciante absoluto.
- O app já funciona para check-in, RPE e sRPE, mas o plano assume corrida contínua
  e a progressão exige carga objetiva.
- `MANUAL` é adesão; `GUIDED` é contrato não implementado.

## 2. Decisão
- `TrainingStage.START_TO_RUN` + pergunta funcional no onboarding.
- Fase Começo: 3×/semana, 15–35 min, caminhada-corrida, esforço conversável,
  sem qualidade/longão/strides, 10–12 semanas, repete se <2/3.
- `GUIDED` persistente como evidência de tempo; `runningSec` separa correr de caminhar.
- Progressão por tempo pós-Começo (`R-PLAN-14`): +6%, teto +10 min/semana,
  ≥80% adesão, RPE ≤6/talk test, sem dor; nunca libera qualidade.
- Calibração TT só depois da formatura (`R-CAL-04`).
- GPS/BLE fora desta fase.

## 3. Alternativas
- Baixar o mínimo para 15 min mantendo corrida contínua (rejeitada: inexequível).
- Manual contar volume (rejeitada: “conclusão não é clique”).
- sRPE liberar progressão em todos (rejeitada: R-LOAD-04/ADR 0039).
- GPS nativo primeiro (rejeitada: não resolve o plano).
- C25K fixo de 8–9 semanas (rejeitada: evidência de desistência/lesão).

## 4. Força das regras (reconciliado 14/12/2026 — auditoria B-3)
- `R-START-01` e `R-PLAN-14`: `LIMITED` + **exceção explícita e escopada na política `SPORTS_SCIENCE.md` §3** ("iniciantes em fase Começo podem aumentar *duração easy* até o teto, nunca qualidade"). O split MODERATE/LIMITED da v1.0 foi abandonado: invocar `R-PLAN-01 v2` como "princípio" não transferia força a regra que dispensa suas condições.
- `R-LOAD-04` continua LIMITED e nunca libera qualidade.
- Emenda do §3/§14 vai no ADR 0087 junto com a catalogação das regras.

## 5. Consequências
- Room v29 aditivo; `TrainingStage`, `stageStartedOn`, `startToRunWeek`,
  `runningSec`, `talkTest`, `painScale`.
- `CompleteSession` aceita `GUIDED`; `recordGuidedExecution`.
- `PlanUpgrade`/`PlanReplanner`/`CycleOverview` ignoram semanas de Começo.
- UI: card/briefing/revisão/Tendências com modo “sem relógio”.
- Docs: PRODUCT, SPORTS_SCIENCE, ARCHITECTURE, DATA_MODEL, TESTING, ROADMAP,
  COMMUNICATION, GLOSSARY, PRIVACY, PROGRESS.

## 6. Fora de escopo
GPS nativo, BLE, social, nutrição, musculação, player do TT, restauração de backup.

## 7. Validação
Piloto de 4 semanas com o irmão; ≥8/12 sessões; sem lesão; entende o plano;
quer continuar. Sem analytics; feedback qualitativo.
```

## Apêndice E — Changelog

| Versão | Data | Mudança |
|---|---|---|
| 1.0 | 13/12/2026 | Análise inicial: achados F-01..F-12, evidência E-01..E-13, recomendações R-01..R-14, desenho, roadmap, piloto, riscos, decisões e prompt de auditoria. |
| 1.1 | 14/12/2026 | Reconciliação pós-auditoria/re-auditoria: F-04/F-05 reescritos, escada §8.2 recomputada, formatura 25 min, split MODERATE/LIMITED substituído por exceção explícita ao §3, semana 0 fora das 12. |
| 1.2 | 14/12/2026 | Adendo sub-perfil celular + app genérico (§4.2): achados F-13..F-15, evidências E-14..E-16, recomendação R-15, D-11, Q-11; sem mudança na Fase A do ADR 0087; nenhum código. |
