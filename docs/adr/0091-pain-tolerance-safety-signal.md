# ADR 0091 — Dor e tolerância como sinal de segurança (`R-START-02`)

**Status:** Aceito em 20/12/2026 pelo usuário 0 (T-39/P0-3a, aceite explícito via ferramenta de decisão — pacote integral: check-in diário opcional, `soreness=5` isolado só no Hooper, focal ≥3 isolada reduz/rebaixa, passada/piora descansam, score de prontidão intacto); nenhum código, schema, teste ou motor nesta sessão. A implementação é a T-40.

> **Nota de implementação (20/12/2026, T-40/P0-3b):** `R-START-02` implementada conforme este ADR — campos opcionais nullable no check-in diário (schema **v30**, `MIGRATION_29_30` sem backfill, export com `null` explícito), avaliador puro `PainTolerance`/`PainToleranceEvaluator` ortogonal à prontidão (ReadinessCalculator, pesos, renormalização, confiança e goldens intactos), `QualityBlockReason.PAIN_TOLERANCE` após doença/vermelho, condutas de prescrição/volume/Começo da §2.4, UI opcional sempre visível com tri-estado, catálogo com `R-START-02` (`EV-SAW-2016`, sem EV novo) e Coach sem valor bruto novo; bumps `daily-prescription-v13` e `weekly-plan-v20`, `PlanningFingerprint` (`planning-v1`) inalterado. `CompleteSession`/`SessionClosureReason` sem enum/campo novo; `painScale`/`GUIDED`/`runningSec` seguem Fase B do ADR 0087.
**Data:** 2026-12-20
**Escopo:** especificação do sinal de dor/tolerância (`R-START-02`) como campos opcionais do check-in diário, reconciliação com o `soreness` 1–5 do Hooper (M-7), condutas determinísticas e interações com prontidão, gates, prescrição diária, volume/plano semanal, Começo, conclusão/export/reset, Coach e hashes. Schema Room **v30 especificado, não implementado** (o vigente é v29).
**Relacionados:** ADR 0087 (fase Começo, Fase A/B, §2.4 `painScale`/`talkTest` e reconciliação M-7, M-11 "IMC não é gate"), ADR 0090 (dose inicial T-37, ponte T-38, `R-START-02` adiada para T-39/T-40), ADR 0049 (prontidão/check-in sem inversão), ADR 0044 (autoridade do dia/`QualityGate`), ADR 0038/0050 (progressão por volume), ADR 0024 (evidência de conclusão), ADR 0031 (fingerprint de planejamento), ADR 0078 (Coach read-only, `factsUsed`, consentimento v4), `SPORTS_SCIENCE.md` §3/§7.1/§7.3/§9.1/§9.2/§14.
**Origem:** T-39 de `docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md` (P0-3a); `docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md` (C-16, D-04, I-07, N-10).

---

## 1. Contexto (estado real inspecionado na T-39)

- `DailyCheckIn` (`core/model/.../DailyCheckIn.kt:15-34`) tem só `sleepQuality`, `fatigue`, `soreness`, `stress` (1–5, Hooper), `illnessOrInjury: Boolean = false` e `heatLevel`. A entidade `DailyCheckInEntity` espelha esses campos; `CheckInRepository` mapeia modelo↔entidade nos dois sentidos. O formulário (`CheckInForm`, app) só salva com as quatro respostas do Hooper (`isComplete`) e pré-preenche rascunho de até 7 dias (`CheckInViewModel.load`).
- `CheckInReadiness.toSubjectiveCheckIn()`/`toReadinessSignals()` mapeiam só o Hooper e `illnessOrInjury`. O `ReadinessCalculator` usa pesos 35/25/25/15 renormalizados pela cobertura presente; o subjetivo é `((20 − hooperSum)/16×100)` (`:118-119`). Com os demais itens ótimos e `soreness=5` isolado, `hooperSum=8` → subjetivo **75 → GREEN** se for o único componente (N-10/I-07 confirmado): a pior dor muscular isolada, sozinha, nem rebaixa o nível. O override de segurança existente é só `illnessOrInjury` (vermelho, teto 29, flag `NO_QUALITY`).
- `QualityGate.evaluate` é a autoridade do dia para qualidade: primeiro gate que falha vence — doença/vermelho (`R-SAFE-01`), iniciante (`R-PRESC-04`), subjetivo ausente (`R-READY-06`), sono curto, prontidão não-verde, recuperação/prova/taper e carga. Não há gate de dor focal; `QualityEligibility` exige `ruleId` e `evidenceIds` não vazios em todo bloqueio.
- `DailyPrescriptionEngine` só conhece/prescreve/reduz/rebaixa o dia a partir de prontidão/carga/recuperação/calor: doença ou vermelho → `REST`; qualidade reprovada no gate → `DOWNGRADE` para fácil; longão com `safetyReduce`/ACWR/recuperação → rebaixa; fácil com `safetyReduce` → `REDUCE` (ou `KEEP` honesto no piso de 20 min, T-34). Dia encerrado nunca é reescrito. Não lê nenhum sinal de dor além de `illnessOrInjury` via prontidão.
- `VolumeProgression.decide` cresce +6% só com gates verdes (`VolumeGates`: bloco da semana-alvo, prontidão, carga, ACWR, monotonia, strain) e, sem referência utilizável, devolve `NO_HISTORY` com o teto da agenda **antes** de qualquer gate (§2.2 do ADR 0090/T-37 e a ponte T-38 tratam esse ramo; nada muda ali). O `WeeklyPlanGenerator` (`weekly-plan-v19`) monta `VolumeGates.readinessGreen` a partir dos flags de prontidão (`:959-980`). Não há gate de dor/tolerância no volume.
- `StartToRunCoordinator.refresh` avança/repete a semana do Começo **só por adesão** (`StartToRunProgress.evaluate(week, planned, completed)`: `DONE` da semana anterior); `graduateByContinuousRun` forma por 25 min contínuos. A formatura documentada exige "sem dor" (`R-START-04`), mas o coordenador não lê check-in nenhum.
- Concluir sessão: `CompleteSession` fecha o dia com `SessionClosureReason.ILLNESS_OR_INJURY` quando `illnessOrInjury`, ou `REST_PRESCRIBED` quando a prescrição é descanso; `GUIDED` é recusado (Fase B). Não há `painScale` em `session_executions` e nenhum motivo de encerramento por dor.
- Export/reset: `UserDataRepository` exporta cada check-in (`DailyCheckInEntity.toJson()`) e `deleteAllData()` apaga todas as linhas de `daily_check_ins`; `DataResetCoordinator` rotaciona a época antes de apagar Room/stores. Não há store separado de check-in para limpar.
- Hashes/versões atuais: `daily-prescription-v12` (`PrescriptionPolicy.ENGINE_VERSION`) e `weekly-plan-v19`; `DailyPrescriptionHash` canoniza prontidão (score/nível/confiança/flags/componentes), carga, calor (só a classe), recuperação/rampa e a sessão planejada. `PlanningFingerprint.VERSION = "planning-v1"` canoniza só o snapshot do perfil (experiência, pace de limiar, LTHR, esteira, objetivo) — peso/altura ficam de fora de propósito (ADR 0031).
- `ExplanationCatalog` ativo tem `R-SAFE-01` e `EV-SAW-2016`, mas **não** tem `R-START-02` (a regra vive só em `SPORTS_SCIENCE` §9.2/§14). O `ContentVocabularyTest` varre títulos do catálogo e textos do `QualityGate` pelo gate de vocabulário (ADR 0071).
- Coach (ADR 0078): os pacotes de fatos hoje só dizem "check-in feito/pendente" (`CoachRunAnalysisPackBuilder`), nunca valores do check-in; número ao usuário só sai de `factsUsed` validado.
- O ADR 0087 §2.4 prevê `painScale` 0–10 em `session_executions` na **Fase B** (com `runningSec`/`talkTest`/`GUIDED`), com reconciliação M-7 contra o `soreness` 1–5. `R-START-02` como regra nomeada não aparece no ADR 0087 (D-04): este ADR é a especificação que faltava, sem implementar a Fase B.

## 2. Decisão

### 2.1 Modelo de dados: campos opcionais no check-in diário

Novos campos **opcionais** em `DailyCheckIn` (e, na T-40, colunas nullable em `daily_check_ins`), todos com default `null`:

| Campo | Tipo | Validação | Significado |
|---|---|---|---|
| `painLevel0to10` | `Int?` | `null` ou 0–10 (`require` no modelo) | Dor **em um ponto específico** hoje (não a dor muscular geral do Hooper) |
| `gaitAltered` | `Boolean?` | — | "Você está mancando ou mudando a passada por causa da dor?" (`true`/`false`/`null`) |
| `painWorseNextDay` | `Boolean?` | — | "A dor piorou no dia seguinte ao último treino?" — vale para o episódio que antecede o check-in de hoje |

- **`null` = não respondido, nunca 0/false.** Ausência nunca vira sinal bom nem ruim (regra 7 do `AGENTS.md`): não respondido não dispara gate, não reduz confiança e não bloqueia salvar. Check-ins legados (linhas v29 sem as colunas) continuam válidos e leem como os três `null`.
- **Por que o check-in diário e não `session_executions`:** o gate é **pré-treino** — a prescrição do dia precisa do sinal antes da sessão, e a repetição de semana do Começo precisa dele ao longo da semana. Um campo pós-sessão só existe depois do treino e não serve ao gate do mesmo dia. `session_executions.painScale` continua sendo Fase B do ADR 0087 §2.4, com `GUIDED`/`runningSec`/`talkTest`, sem ser antecipado aqui.
- Sem campo de local/corpo, tipo ou diagnóstico: só intensidade focal, passada e piora. Localizar a dor convidaria diagnóstico, que está fora (§2.8).
- `illnessOrInjury` e o Hooper não mudam. `CheckInForm` ganha os três campos nullable; `isComplete` segue exigindo só as quatro perguntas atuais — nenhuma obrigatoriedade nova.

### 2.2 Reconciliação com `soreness` 1–5 (M-7) e o caso `soreness=5` isolado

`Soreness` é dor muscular **geral** (Hooper, difusa, pós-esforço); a dor focal é **em um ponto**. São construções diferentes: o novo sinal **não entra no score de prontidão** (nunca conta duas vezes) e o `soreness` continua valendo só no componente subjetivo. Tabela de comportamento decidida:

| Caso | Hooper/prontidão | `R-START-02` |
|---|---|---|
| `soreness` 1–4, focal não respondida ou sem gatilho | Só Hooper | Não dispara |
| **`soreness=5` isolado** (focal `null`, ou 0–2 com passada/piora não/`null`) | Só Hooper — pode seguir GREEN (75 com o resto ótimo), como hoje | **Não dispara**: permanece só no Hooper |
| `soreness=5` **com** focal ≥3 | Hooper (score) **e** gate de dor — o gatilho é a focal, não o `soreness` | Dispara (reduzir, §2.3) |
| `soreness` baixo **com** focal ≥3 | Hooper | Dispara igualmente — a focal não depende do `soreness` |
| Qualquer `soreness`/focal com passada alterada ou piora no dia seguinte | Hooper inalterado | Dispara no nível descanso (§2.3) |

A UI mantém o rótulo atual "Dor muscular" para o Hooper e uma seção opcional separada, sempre visível (independente do valor do `soreness`), para a dor focal — sem prompt condicional escondido atrás de um valor. O gap `soreness=5` isolado → GREEN fica **documentado e aceito** aqui (é dor muscular geral alta, diluída no Hooper), não corrigido em silêncio: se o usuário tem dor em um ponto, ele responde na seção focal.

### 2.3 Avaliador puro e condutas por gatilho

Novo avaliador determinístico puro na T-40 (`PainTolerance` em `core/domain/.../prescription`, ao lado do `QualityGate`): entrada = os três campos do check-in de hoje (ou ausência de check-in); saída = `CLEAR`, `REDUCED` ou `REST`, com os motivos nomeados. O nível mais restritivo vence; `null` nunca é gatilho.

| Gatilho | Nível | Conduta |
|---|---|---|
| Focal `null`/0–2, passada ≠ `true`, piora ≠ `true` (inclui tudo `null`/legado) | `CLEAR` | Comportamento atual, sem mudança |
| **Focal ≥3/10 isolada** (passada ≠ `true`, piora ≠ `true`) | `REDUCED` | Não aumentar; sem qualidade; longão rebaixa para fácil reduzido; fácil reduz (piso honesto); Começo repete a semana |
| **Passada alterada** (`true`) — isolada ou combinada | `REST` | Descanso hoje; Começo repete a semana |
| **Piora no dia seguinte** (`true`) — isolada ou combinada | `REST` | Descanso hoje (§9.2: "descanso e avaliação") |
| Combinações focal ≥3 + passada e/ou piora | `REST` | O mais restritivo vence |
| Qualquer gatilho, qualquer dia | — | Nunca aumentar carga; persistindo, a copy orienta procurar avaliação (`R-SAFE-01`/§9.2) |

Copy de segurança (a refinar na T-40 pelo gate de vocabulário): nomeia o motivo sem culpa ("dor em um ponto", "passada alterada", "a dor piorou no dia seguinte"), manda não correr por cima e, no descanso, "se persistir, procure avaliação". Nunca nomeia lesão, nunca prescreve tratamento/exercício corretivo, nunca transforma o sinal em diagnóstico. A avaliação é **por dia** (check-in de hoje para a prescrição diária); persistência entre dias entra só nas janelas §2.4, sem contador novo na T-40.

### 2.4 Interações especificadas (tudo na T-40)

- **Prontidão: sem mudança.** `ReadinessCalculator`, pesos 35/25/25/15, renormalização, cobertura/confiança, níveis e goldens ficam intactos; `soreness` segue só no Hooper e `qualityEligibleByReadiness` não muda. `PainTolerance` é entrada **ortogonal** da prescrição diária (como o `HeatSignal`), carregada em `DailyPrescriptionInput.painTolerance` (default `CLEAR` para chamadores legados/testes). Um dia pode exibir prontidão verde com a sessão reduzida por dor — a rationale nomeia os dois fatos sem contradição.
- **`QualityGate`:** novo parâmetro `painTolerance = CLEAR`; `REDUCED`/`REST` bloqueiam a qualidade logo após o bloco de doença/vermelho (segurança primeiro), com novo `QualityBlockReason.PAIN_TOLERANCE`, `ruleId = "R-START-02"`, detalhe com o valor que falhou e `unlockHint` ("Quando a dor em um ponto passar e a passada voltar ao normal, o treino forte pode voltar."). Novo braço em `cardTitle()` e nos rótulos do Coach (`CoachNextLabels`), que são `when` exaustivos sobre o enum.
- **`DailyPrescriptionEngine`:**
  - `REST` (passada/piora): descanso no mesmo caminho do ramo de doença (`REST`, ajuste `REST`, rationale com a nota do planejado + motivo de dor + orientação de avaliação se persistir), citando `R-START-02` + `R-SAFE-01`. Vale para sessão planejada, sem plano e Começo (sem caminhada-corrida). Dia já encerrado continua histórico intocado.
  - `REDUCED`: qualidade → `DOWNGRADE` para fácil reduzido pelo gate; longão → rebaixa para fácil reduzido; fácil → `REDUCE` pelo fator existente ou `KEEP` honesto no piso nomeando a dor (padrão T-34, nunca `REDUCE` sem reduzir); sessão `REST` planejada fica `REST`; sem plano → nunca qualidade/longão (fallback fácil reduzido; no Começo, caminhada-corrida reduzida pela escada).
  - Calor não é suprimido: no fácil reduzido, o ajuste de calor segue onde já se aplica; `REST` vence qualquer ajuste. No Começo com `REDUCED` + calor autorreportado, a caminhada substitui a corrida na duração já reduzida (nunca os dois empilhados para cima).
  - Citações: `REDUCED`/`REST` incluem `R-START-02` e `R-SAFE-01` nas regras e a evidência existente §2.6; a confiança segue o ramo existente (descanso pelo caminho de doença; redução pela confiança base), sem mapa novo.
- **`VolumeProgression`/`WeeklyPlanGenerator` (bloquear aumento):** `WeeklyPlanInput` ganha `recentPainToleranceTriggered: Boolean = false` (derivado na borda do app: qualquer check-in dos últimos 7 dias até o dia da geração com `PainTolerance != CLEAR`); `VolumeGates` ganha `painToleranceClear: Boolean = true` (default legado) e novo `VolumeGrowthBlock.PAIN_TOLERANCE`, avaliado após o gate de prontidão: volume **mantido** (crescimento 0), com a rationale nomeando `R-START-02`. O ramo `NO_HISTORY` retorna antes dos gates — deliberadamente **sem mudança**: a dose inicial (`R-PLAN-15`, tetos 110/160/200), a ponte 25→30→35→40→45 e as semanas especiais da T-37/T-38 não são tocadas; o gate de dor só bloqueia **aumento sobre base demonstrada**. O gerador passa a `weekly-plan-v20`.
- **`StartToRunCoordinator` (repetir vs avançar):** `refresh` lê os check-ins da semana civil anterior; se qualquer um tiver `PainTolerance != CLEAR`, a semana **repete** (mesmo número, âncora na segunda atual), sem graduar — inclusive na semana 12 com ≥2/3. Sem gatilho (inclui semana sem check-ins), vale a adesão atual. Domínio: `StartToRunProgress.evaluate` ganha `painToleranceTriggered: Boolean = false` (default preserva chamadores/testes) devolvendo repetir sem graduar. A formatura antecipada por 25 min contínuos (`graduateByContinuousRun`) só ocorre sem gatilho no dia/semana, alinhada ao "sem dor" de `R-START-04`.
- **`CompleteSession`/`SessionClosureReason`: sem enum novo e sem campo novo.** No nível `REST`, a prescrição é descanso e tentar concluir fecha com o motivo existente `REST_PRESCRIBED` (a rationale visível nomeia a dor). No nível `REDUCED`, a sessão reduzida pode ser concluída normalmente com evidência (`ACTIVITY`/`MANUAL`). `illnessOrInjury` segue seu caminho próprio. `GUIDED` continua recusado (Fase B).
- **Export/reset:** o export inclui os três campos nullable por check-in (`null` explícito quando não respondido); reset apaga as linhas de `daily_check_ins` pelo caminho existente (`deleteAllData` + época do `DataResetCoordinator`), sem store novo. Nada muda no formato de backup além dos campos aditivos.
- **Coach:** nenhum valor bruto novo (0–10, passada, piora) em `CoachFactPack`, prompt ou `factsUsed` na T-40 — o Coach continua vendo "check-in feito/pendente". A rationale determinística da prescrição já cita `R-START-02`; cards do Coach podem repetir essa citação porque ela vem do motor, não do campo bruto. Expor o número ao LLM exigiria decisão própria sob o consentimento v4 (ADR 0078) com allowlist no validador.
- **Hashes/bumps (decidido aqui, executado na T-40):** `DailyPrescriptionHash` inclui o nível (`CLEAR`/`REDUCED`/`REST`) e os três valores canônicos nullable (edição da dor gera nova versão da prescrição); `PrescriptionPolicy.ENGINE_VERSION` `daily-prescription-v12` → **`daily-prescription-v13`**. O plano semanal e o replanejamento incluem `recentPainToleranceTriggered` no canonical/`inputsHash` (sugestão invalida quando o sinal aparece/some, como `graduatedOn` na T-38) e o gerador vai a **`weekly-plan-v20`**. `PlanningFingerprint.VERSION` (`planning-v1`) **não muda**: dor é estado do dia, não identidade de perfil/plano.

### 2.5 UI/UX especificada

- Seção opcional sempre visível no check-in, depois do card do Hooper: título "Dor em um ponto (opcional)" e ajuda curta distinguindo da dor muscular geral ("Diferente da dor muscular acima. Se não tiver dor em um ponto, pode deixar vazio."). Linguagem não culpabilizadora, sem diagnóstico.
- Controles com alvos ≥48 dp e TalkBack: seletor 0–10 nullable da dor focal (estado selecionado anunciado como "Dor em um ponto: N de 10"; não responder = nenhum selecionado, com como limpar a seleção); passada e piora como tri-estado explícito "Não respondi / Não / Sim" (`null`/`false`/`true`), nunca switch binário que confunda não-resposta com "não".
- Salvar continua exigindo só as quatro respostas atuais; campos vazios salvam `null`. Editar o check-in do mesmo dia recarrega as respostas; o **rascunho de 7 dias não carrega** os campos de dor (são do dia, não sugestão copiável) — regra testada na T-40.
- Histórico: só exibe o que foi respondido (ex.: "Dor em um ponto 4/10", "Passada alterada", "Piorou no dia seguinte") como texto/pill; `null` nunca aparece como 0. Sem nova obrigatoriedade, sem cor de culpa, sem hex solto (tokens do design system).

### 2.6 `ruleId`/`evidenceId`/`confidence`

- Regra: **`R-START-02`** (catálogo §14, força `STRONG` de segurança) com **`R-SAFE-01`**/§9.2 como regra irmã citada nas prescrições afetadas. Entrada no `ExplanationCatalog` e cobertura no `ContentVocabularyTest`/`ForbiddenVocabularyTest` ficam para a **T-40**, junto com o emissor (nada de regra catalogada sem emissor, lição da `R-PLAN-14`).
- Evidência: **nenhum `EV-*` novo e nenhum DOI inventado.** É consenso de segurança (§9.1/§9.2, `R-SAFE-01`): o código cita a evidência já catalogada mais próxima do monitoramento subjetivo, `EV-SAW-2016` (mesma citada pelo bloco de doença do `QualityGate` e pelo descanso). O §13 não ganha referência nova na T-40.
- Confiança: segue o ramo existente de cada conduta (sem mapa novo); ausência dos campos opcionais não reduz confiança de nada.

### 2.7 Schema v30 especificado (implementação na T-40)

- `MeuCoachDatabase.VERSION` 29 → **30** (schema `30.json` gerado na T-40), três colunas aditivas em `daily_check_ins`: `painLevel0to10 INTEGER NULL`, `gaitAltered INTEGER NULL`, `painWorseNextDay INTEGER NULL` (defaults `NULL`, sem backfill — legado é não respondido, nunca 0/`false`).
- `MIGRATION_29_30`: `ALTER TABLE ... ADD COLUMN` das três; cadeia 1→30 e migração dedicada 29→30 testadas (linhas e valores existentes preservados; colunas novas `NULL`); **sem** `fallbackToDestructiveMigration`.
- Na T-40 entram juntos: entidade, modelo, mapeamento do `CheckInRepository`, `CheckInForm`, export/reset (§2.4) e `DATA_MODEL.md` (§3.6) promovido de "especificado" para implementado, com `ARCHITECTURE.md`/`check_docs.py` conferindo v30. Nesta T-39 o schema vigente continua **v29**.

### 2.8 Fora de escopo (explícito)

- Diagnóstico (de lesão ou qualquer condição) e prescrição de tratamento, exercício corretivo ou retorno clínico.
- `painScale`/`talkTest`/`runningSec`/`GUIDED` em `session_executions` (Fase B do ADR 0087 §2.4/§2.7) e a própria `R-PLAN-14` completa (que depende de RPE/talk test/dor reconciliados; tarefa própria).
- Qualquer uso de peso/altura/IMC/BSA; "IMC não é gate" (ADR 0087 M-11) segue até a T-41.
- Contador de dias persistindo, campo de local anatômico, pergunta obrigatória nova, score de prontidão novo.

## 3. Evidência e confiança

Classificação: **consenso de segurança** (`R-SAFE-01`/§9.2, nível A de consenso na hierarquia do §3 por ser regra de parada, não parâmetro fisiológico). O limiar 3/10 e os dois booleanos são os gatilhos já documentados em §9.2/`R-START-02`; a gradação `REDUCED` vs `REST` (§2.3) é convenção de produto conservadora derivada de §9.2 ("reduzir/cancelar"; piora no dia seguinte = descanso e avaliação), calibrável no piloto. Nenhuma alegação de prevenção de lesão ou efeito clínico (não verificável sem piloto, ADR 0087 §5). Nenhum `EV-*`/DOI novo (§2.6).

## 4. Alternativas consideradas

1. **Campos em `session_executions`.** Rejeitada: pós-sessão, não serve ao gate pré-treino do dia nem à repetição semanal simples; `painScale` lá é Fase B com `GUIDED`.
2. **`soreness=5` isolado como gate.** Rejeitada: confunde dor muscular geral com dor focal e usaria o mesmo sinal duas vezes (score + gate); a seção focal sempre visível dá o caminho honesto sem punir quem só tem dor muscular.
3. **Prompt focal só com `soreness` alto.** Rejeitada: dor focal com `soreness` baixo é real (o usuário pode marcar soreness 2 e dor em um ponto 8) e sumiria da tela.
4. **Descanso para qualquer gatilho (inclusive focal ≥3 isolada).** Rejeitada por ora: §9.2 diz "reduzir/cancelar" — reduzir mantém o hábito sem correr por cima, e passada/piora (sinais de compensação/falha de tolerância) já escalam para descanso. Reavaliável no piloto.
5. **Override de prontidão (teto de score/nível, como doença).** Rejeitado: mudaria nível exibido, confiança e goldens, e contaria a dor junto do Hooper; o sinal ortogonal preserva o contrato §7.1/§7.3.
6. **`EV-*` novo para a regra.** Rejeitado: não há fonte nova verificada; inventar DOI é proibido. Consenso declarado como `R-SAFE-01` + `EV-SAW-2016` existente.

## 5. Consequências

- **Positivas:** `R-START-02` sai do papel com emissor, gate e copy auditáveis; a lacuna N-10 fica delimitada (focal perguntada sempre, `soreness=5` difuso documentado); o Começo deixa de avançar sobre dor; legado e não-resposta nunca penalizam.
- **Custos:** schema v30 + dois bumps de motor (`daily-prescription-v13`, `weekly-plan-v20`) e goldens revistos na T-40; uma seção opcional a mais no check-in (fricção pequena, sem obrigatoriedade).
- **Limites:** o sinal é autorrelato do dia — quem não responde os opcionais segue o comportamento atual; nada aqui detecta dor não relatada nem substitui avaliação profissional.

## 6. Critérios de aceite e testes esperados da T-40

O usuário 0 aceitou explicitamente este ADR em 20/12/2026 (pacote integral, §2), com aceite registrado em `DECISIONS.md` — pré-condição da T-40 cumprida (sem aceite, ele permaneceria **Proposto** e nenhum código mudaria). Testes esperados (TDD, falha antes):

| Área | Casos |
|---|---|
| `PainTolerance` (domínio) | Cada gatilho isolado (focal 3 e 10; passada; piora); combinações (o mais restritivo vence); `null` total e parcial; focal 0–2 sem gatilho; `soreness=5` isolado com focal `null` → `CLEAR` |
| Prontidão | Goldens existentes intactos; `soreness=5` + resto ótimo segue 75/GREEN com focal não respondida (trava N-10) |
| `QualityGate` | `REDUCED`/`REST` bloqueiam com `PAIN_TOLERANCE`/`R-START-02`; precedência após doença; `CLEAR` não altera nenhum caso atual |
| `DailyPrescriptionEngine` | QUALITY rebaixada, LONG rebaixado, EASY `REDUCE` e `KEEP` honesto no piso, planejado `REST`, sem plano (normal e Começo), `REST` por passada/piora, calor combinado, dia encerrado não reescrito; `R-START-02` citada, nenhum diagnóstico na copy |
| Volume/plano | Base demonstrada + gatilho recente → mantido (sem +6%) com `R-START-02`; `NO_HISTORY` e ponte inalterados; golden novo do bloqueio revisado |
| Começo | Semana com gatilho repete (mesmo com ≥2/3), semana 12 não gradua com gatilho, formatura contínua barrada com gatilho, semana sem check-ins avança como hoje |
| Conclusão | `REST` por passada/piora fecha com `REST_PRESCRIBED`; sessão `REDUCED` conclui com evidência; nenhum motivo/campo novo |
| Dados | Migração 29→30 dedicada + cadeia 1→30 (legado `NULL`, valores preservados); export com `null` explícito; reset apaga os campos com os check-ins |
| UI/catálogo/Coach/hash | Salvar sem os opcionais; rascunho de 7 dias não carrega dor; histórico só mostra respondido; TalkBack/48 dp; catálogo + vocabulário verdes; Coach sem valor bruto novo; hash muda ao editar a dor e `PlanningFingerprint` segue `planning-v1` |

Verificação da T-40: `./gradlew check`, `spotlessCheck`, `koverVerify`, `python3 tools/check_docs.py` verdes; goldens só regerados após revisão; nenhum dado real.
