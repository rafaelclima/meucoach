# ADR 0107 — RPE e nota do usuário em corrida importada (registro somente leitura)

**Status:** **Aceito em 28/12/2026 pelo usuário 0** — implementado na sessão de 28/12/2026 (Fases 4–5 da auditoria).
**Data:** 2026-12-28
**Escopo:** feedback subjetivo do usuário na atividade importada (RPE 1–10 e
nota curta), Room **v36** aditiva, leitura/escrita no repositório, export
JSON, comparação de leitura e preservação de RPE manual na correção
`MANUAL → ACTIVITY`. Sem carga/sRPE, sem motor e sem LLM.
**Relacionado:** `AGENTS.md` §3.5/§3.7/§4; ADR 0033 (comparação);
ADR 0039 (sRPE/carga); ADR 0085 (modalidade);
ADR 0101 (export redigido); ADR 0106 (vínculo histórico);
`docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md` (PRD-08);
`docs/DATA_MODEL.md` 2.22; `docs/PRIVACY.md` 1.8;
`docs/SPORTS_SCIENCE.md` 1.60.

---

## 1. Contexto

A auditoria de 27/12/2026 (PRD-08) apontou dois buracos no registro do
esforço:

- uma corrida importada não permitia registrar “como foi” (RPE e/ou nota
  curta) depois do fato; o detalhe só mostrava métricas do arquivo;
- ao corrigir um registro manual (`MANUAL`) com a corrida real
  (`replaceManualWithActivity`), o `rpe` declarado pelo atleta era zerado
  (`rpe = null`), apagando informação que o usuário já tinha fornecido.

Ao mesmo tempo, a carga subjetiva (`sRPE`) já tem fonte canônica e regras
próprias no ADR 0039: `session_executions.rpe` (1–10), terceiro nível
`TRIMP > rTSS > SRPE`, com `R-LOAD-04` (subjetivo conserva, nunca libera
aumento). Misturar o RPE da atividade nessa série mudaria carga/ACWR/guardrails
sem decisão científica nova, violando “não inventar regra” e o contrato do
motor determinístico.

## 2. Decisão

### 2.1 Persistência aditiva — Room v36

`ActivityEntity` (`activities`) ganha três colunas **nullable**, sem
reconstrução, sem backfill e sem `fallbackToDestructiveMigration`:

| Coluna | Tipo | Semântica |
|---|---|---|
| `userRpe` | `INTEGER` nullable | RPE declarado pelo usuário, 1–10 quando presente |
| `userNote` | `TEXT` nullable | nota curta do usuário, `trim`, máximo 200 caracteres, vazia → `NULL` |
| `userFeedbackAt` | `INTEGER` nullable | epoch ms do registro; presente só quando há `userRpe` ou `userNote` |

- `MIGRATION_35_36` faz somente
  `ALTER TABLE activities ADD COLUMN ...` nas três colunas; legado fica `NULL`
  (= nenhum feedback registrado). `MeuCoachDatabase.VERSION = 36`;
  schema `core/data/schemas/com.meucoach.core.data.db.MeuCoachDatabase/36.json`
  gerado pelo build e versionado no working tree.
- `StoredActivity` ganha `userRpe: Int? = null`, `userNote: String? = null`,
  `userFeedbackAt: Instant? = null`, com invariantes no modelo (RPE 1–10,
  nota ≤ 200, timestamp só com RPE ou nota). A leitura em
  `openActivity`/`decodeActivity` (e no heal de modalidade) mapeia os três
  campos.

### 2.2 Escrita validada em `ActivityRepository`

```kotlin
suspend fun updateUserFeedback(
    activityId: String,
    rpe: Int?,
    note: String?,
    recordedAt: Instant = clock.instant(),
): Boolean
```

- Valida `rpe` em 1..10 quando presente e `note` (após `trim`) com até 200
  caracteres; nota vazia/whitespace vira `NULL`.
- Ambos `null` limpam os três campos (`userRpe`, `userNote`, `userFeedbackAt`
  = `NULL`); caso contrário `userFeedbackAt = recordedAt`.
- Só atualiza atividade existente e não deletada (`findById` + `update`),
  preservando todos os demais campos; retorna `false` para id inexistente ou
  atividade na lixeira.

### 2.3 Registro do usuário, fora de carga (ADR 0039 intocado)

- RPE/nota da atividade é **registro somente leitura** do atleta (proveniência
  `USER` + data), **não** entra em sRPE/carga: sRPE continua exclusivamente
  vindo de `session_executions.rpe` (ADR 0039, `R-LOAD-01`/`R-LOAD-04`);
  `TrainingSignals`/motor/prescrição/hash não mudam.
- O vínculo histórico (ADR 0106) grava a execução com `rpe = null`; nunca copia
  `userRpe` para a execução/carga.
- **Leitura/comparação:** `GetSessionComparison.forActivity` usa
  `rpe = execution?.rpe ?: activity.userRpe` (precedência da execução; fallback
  do registro da atividade), somente para a leitura da comparação de uma
  corrida vinculada, sem alterar carga.
- **Preservar RPE manual em `MANUAL → ACTIVITY`:**
  `SessionExecutionRepository.replaceManualWithActivity` mantém
  `rpe = execution.rpe` (o esforço declarado pelo usuário sobrevive à correção
  com a corrida importada). `repairLegacyWithActivity` continua com
  `rpe = null` (legado não tem RPE).

### 2.4 Export e privacidade

Cada atividade no export JSON (`UserDataRepository`) ganha quatro chaves
aditivas:

- `userRpe`: número ou `null`;
- `userNote`: texto livre do usuário ou `null`;
- `userFeedbackAt`: ISO-8601 UTC ou `null`;
- `userFeedbackProvenance`: `"USER"` quando há `userRpe` ou `userNote`, senão
  `null`.

O feedback é local, só sai no export JSON por ação explícita do usuário e
**nunca** vai ao Coach Livre/LLM/rede (nem local nem nuvem). `PRIVACY.md` 1.8
e `DATA_MODEL.md` 2.22 documentam o campo e o aditivo; `SPORTS_SCIENCE.md`
sobe para 1.60 com a nota de que nenhuma regra fisiológica nova foi criada.

## 3. Alternativas consideradas

| Alternativa | Decisão |
|---|---|
| Alimentar sRPE/carga com o RPE da atividade | Rejeitada: alteraria o ADR 0039, a série `TRIMP > rTSS > SRPE`, ACWR e guardrails sem evidência/ADR de regra; RPE de atividade é registro, não medição de carga. |
| Sobrescrever/zerar o RPE manual ao vincular a corrida | Rejeitada: o usuário declarou o esforço; apagar na correção destrói dado do atleta. |
| Guardar RPE/nota em `SharedPreferences` ou tabela separada | Rejeitada: fragmentaria o agregado da atividade, complicaria export/reset/lixeira e criaria mais schema; três colunas aditivas cobrem o caso. |
| Tabela `SessionFeedback` já planejada | Rejeitada nesta fatia: o ADR 0039 §7 mantém a tabela fora de escopo e o feedback é por atividade, sem FK separada; evitar schema novo além das colunas. |
| Colunas `NOT NULL` com default | Rejeitada: “sem feedback” é ausência (`NULL`), não zero/false (regra geral do projeto). |
| Redigir `userNote` no export | Rejeitada: é texto do próprio usuário e faz parte do backup explícito; a PRIVACY avisa que o export contém texto livre e deve ser compartilhado com cuidado. |

## 4. Consequências

- **Schema:** Room **v36** (`MIGRATION_35_36`), schema `36.json`, cadeias do
  `MeuCoachDatabaseMigrationTest` estendidas até 36 e teste dedicado 35→36
  (colunas nullable, dados preservados, defaults `NULL`).
- **APIs:** `ActivityRepository.updateUserFeedback`,
  `StoredActivity.userRpe/userNote/userFeedbackAt`,
  `SessionExecutionRepository.replaceManualWithActivity` preservando RPE,
  `GetSessionComparison` com fallback de leitura.
- **Export:** quatro chaves aditivas por atividade; `schemaVersion` 36.
- **Fora de escopo:** UI do bloco “Como foi?” (agente de UI seguinte),
  entrada em carga/sRPE, notas no Coach, edição por LLM ou ferramenta de
  escrita, mudança de motor/prescrição.
- **Testes:** `MeuCoachDatabaseMigrationTest` 35→36 e cadeias;
  `ActivityRepositoryTest` (gravar/limpar/validar/inexistente/lixeira/leitura);
  `UserDataRepositoryTest` (export com campos/proveniência e sem feedback
  `null`); `SessionExecutionRepositoryTest` (preserva RPE manual 6→6);
  `GetSessionComparisonTest` (fallback `userRpe` e precedência
  `execution.rpe`); `LinkImportedActivityToSessionTest` (vínculo não copia
  `userRpe`); `ReplaceManualCompletionTest` (RPE manual preservado).
