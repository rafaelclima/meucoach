# ADR 0106 — Vincular corrida importada fora do “hoje” a treino do plano

**Status:** **Aceito em 28/12/2026 pelo usuário 0** — implementado na sessão de 28/12/2026 (Fases 4–5 da auditoria).
**Data:** 2026-12-28
**Escopo:** vínculo histórico same-day entre atividade importada e sessão
`PLANNED` do plano, use case de aplicação, undo transacional no repositório e
queries de DAO. Sem schema novo, sem motor/prescrição e sem LLM.
**Relacionado:** `AGENTS.md` §3.3/§3.6/§3.7; ADR 0024 (evidência de conclusão,
1:1); ADR 0025 (lixeira); ADR 0033 (comparação planejado × executado);
ADR 0085 (modalidade); ADR 0107 (RPE/nota da corrida importada);
`docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md` (PRD-04);
`docs/DATA_MODEL.md` 2.22.

---

## 1. Contexto

O vínculo corrida → treino do plano só era oferecido no fluxo do “hoje”
(`ImportedRunPromptViewModel`/`CompleteSession`): uma corrida importada com
data fora da semana atual, ou sem sessão `PLANNED` no dia de hoje, caía para
sempre como “Treino livre” no detalhe, sem comparação planejado × executado,
mesmo quando o plano tem uma sessão do mesmo dia naquela semana histórica
(FR-010; PRD-04 da auditoria de 27/12/2026). O acervo que o app exporta a
importar ficava sem caminho de vínculo retroativo.

A regra de vínculo já existe e é transacional (ADR 0024: uma atividade e uma
sessão são 1:1; a lixeira suspende a evidência; o descanso e o dia de prova têm
fluxo próprio). Falta apenas uma ação explícita para o histórico, sem
automatizar decisões que o usuário não pediu.

## 2. Decisão

### 2.1 Escopo: mesmo dia local, qualquer semana histórica existente

- O vínculo só pode ligar uma atividade a uma sessão do **mesmo dia local**:
  `activity.startTime.atZone(zoneId).toLocalDate() == session.date`, usando o
  fuso do perfil (`LinkActivityToSessionRequest.zoneId`).
- Qualquer semana histórica **existente no plano** (`date <= today`) é elegível.
- **Fora de escopo:** vincular um dia a outro (cross-day), inclusive automático
  por proximidade de data; qualquer ampliação futura exige ADR próprio.
- A ação é sempre explícita do usuário, via preview + confirmação + undo.

### 2.2 Autoridade: use case determinístico `LinkImportedActivityToSession`

Novo use case em `app/application/LinkImportedActivityToSession.kt`
(`@Inject constructor` com `TrainingPlanRepository`, `ActivityRepository`,
`SessionExecutionRepository`, `DailyPrescriptionRepository`,
`RaceEventRepository`). A UI não decide regra nem busca candidatos: só mostra
o preview e chama o use case.

| Contrato | Conteúdo |
|---|---|
| `LinkActivityToSessionRequest` | `activityId`, `today`, `zoneId` |
| `SessionLinkTarget` | `sessionDate`, `title`, `durationMin`, `type` |
| `SessionLinkEvidence` | `activityId`, `startTime`, `durationSec`, `hasDistance`, `distanceM`, `averagePaceSecPerKm`, `modality` |
| `SessionLinkPreview` | `target`, `evidence`, `otherSameDayRuns` |
| `SessionLinkReceipt` | `plannedSessionId`, `executionId`, `activityId`, `sessionDate`, `sessionTitle` |
| `LinkActivityToSessionResult` | `Linked(receipt, preview, execution)` ou `Rejected(message)` |
| `UndoActivityLinkResult` | `Undone(sessionDate, sessionTitle, activityId)` ou `Rejected(message)` |

- `preview(request): SessionLinkPreview?` devolve `null` quando não há sessão
  elegível para a atividade e nunca lança para candidato ausente. Quando há
  múltiplas corridas no mesmo dia local, `otherSameDayRuns` (corridas
  `RUNNING`/`TREADMILL` não deletadas, exceto a própria; consulta
  `listActivitySummariesBetween` nos limites do dia no `zoneId`) deixa
  explícito qual corrida é a evidência.
- `link(request)` revalida tudo e devolve `Linked` ou `Rejected(message)`;
  `undo(receipt)` devolve `Undone` ou `Rejected(message)`.

### 2.3 Elegibilidade (preview e link revalidam)

1. Atividade existe e não está na lixeira (`getActivitySummary`).
2. `sport` é `RUNNING` ou `TREADMILL`.
3. Data local da atividade no `zoneId` == data da sessão (`date`), e
   `!date.isAfter(today)` (sem futuro).
4. Existe semana (`weekStart` = segunda-feira da data) e plano nessa semana, e
   existe sessão na data (`plan.sessions.firstOrNull { it.date == date }`).
5. Sessão `PLANNED`.
6. Sessão sem atividade (`session.activityId == null`) e sem execução
   (`executions.getForSession(plannedSessionId) == null`).
7. Atividade sem vínculo (`executions.getForActivity(activityId) == null` e
   `plans.getLinkedSessionsByActivityId(listOf(activityId)).isEmpty()`).
8. Sem prova no dia (`raceEvents.getForDate(date) != null` rejeita com a mesma
   mensagem do `CompleteSession`: “Este dia tem uma prova. Conclua, cancele ou
   registre que não compareceu no card da prova.”).
9. Sem descanso (`prescriptions.getLatest(date)?.isRest == true` ou
   `session.type == WorkoutType.REST` rejeita “Este dia é de descanso.”).
10. Dia sem prescrição **não** é rejeitado: a comparação usa o fallback da
    sessão (ADR 0033).

`plannedSessionId(weekStart, date)` é o id determinístico de
`core.data.db.entity`.

### 2.4 Vínculo e undo

- `link` chama `executions.recordActivityExecution(plannedSessionId,
  activityId, activity.startTime, activity.durationSec,
  distanceM = activity.distance.meters.takeIf { activity.hasDistance && it > 0.0 },
  rpe = null, modality = activity.modality,
  lowImpact = prescriptions.getLatest(date)?.structure?.lowImpact == true)`.
  Usa as mesmas moléculas 1:1 do `CompleteSession`; nunca copia o `userRpe` da
  atividade para a execução/carga (ADR 0107) e nunca inventa `0.0` de distância.
  `CompletionOutcome.Recorded` vira `Linked`; os demais viram
  `Rejected(reason)` com as mensagens do repositório (pt-BR).
- `undo` usa novo método transacional
  `SessionExecutionRepository.undoActivityLink(plannedSessionId, executionId,
  activityId): UndoActivityLinkOutcome`: verifica execução existente,
  `source == ACTIVITY`, `plannedSessionId`/`activityId` batendo; sessão
  existente, `status == DONE`, `completionEvidence == ACTIVITY`,
  `activityId`/`executionId` batendo; apaga a linha de execução
  (`SessionExecutionDao.deleteById`) e volta a sessão para `PLANNED` limpando
  `completionEvidence`/`executionId`/`activityId`/`completedAt`
  (`TrainingPlanDao.undoActivityCompletion`). Não altera versão nem revisões do
  plano. Estado divergiu (ex.: atividade na lixeira suspendeu a evidência,
  execução manual, ids errados) ⇒ rejeita sem alterar nada: “Não foi possível
  desfazer: o vínculo mudou depois.”.

### 2.5 Emendas explícitas

- **ADR 0033:** o vínculo histórico same-day passa a ser possível por ação
  explícita; corrida livre continua sem alvo inventado e o fallback da sessão
  para dia vinculado sem prescrição permanece.
- **ADR 0085:** a modalidade registrada na execução vem da própria atividade
  (`activity.modality`), sem conversão nem fator de pace.
- **ADR 0024/0025:** as garantias 1:1 (índices únicos e checagens na transação)
  e a lixeira ficam intactas; apagar a atividade suspende a evidência
  (`LEGACY_UNVERIFIED`) e o undo passa a rejeitar por divergência.

## 3. Alternativas consideradas

| Alternativa | Decisão |
|---|---|
| Vincular automaticamente por proximidade de data (cross-day) | Rejeitada: inventaria correspondência entre treino e corrida; exige ADR próprio se um dia for desejado. |
| Regra na UI/ViewModel | Rejeitada: `AGENTS.md` §3.2/§3.3; a autoridade é o use case determinístico testável. |
| Auto-vínculo no import/histórico | Rejeitada: vincula decisão de treino sem confirmação e sem undo explícito; mantém a regra do acervo como treino livre até ação do usuário. |
| Alterar prescrição/plano ao vincular | Rejeitada: o vínculo só registra evidência e execução; prescrição, versão e revisões do plano ficam intocadas. |
| Permitir dia de prova ou descanso | Rejeitada: esses dias têm fluxo próprio (ADR 0030/0024); o vínculo genérico não os substitui. |
| Copiar `userRpe` da atividade para a execução | Rejeitada: RPE/nota da atividade é registro somente leitura (ADR 0107), não sRPE/carga (ADR 0039). |

## 4. Consequências

- **App:** novo use case `LinkImportedActivityToSession`; a UI (outro agente)
  ganha ação no card de treino livre/menu do detalhe com preview, confirmação,
  diff/undo e declaração de `otherSameDayRuns`.
- **Dados:** um método transacional de undo no `SessionExecutionRepository` e
  duas queries novas (`SessionExecutionDao.deleteById`,
  `TrainingPlanDao.undoActivityCompletion`); **sem migração/schema** (continua
  v36) e sem mudar versão/revisões do plano.
- **Motor/carga:** intactos; a execução criada é `ACTIVITY` com `rpe = null` e
  alimenta volume/comparação como qualquer vínculo existente, sem regra nova.
- **Testes:** `LinkImportedActivityToSessionTest` (vínculo histórico, hoje,
  `otherSameDayRuns`, fuso local, rejeições de dia/sessão/atividade/prova/
  descanso/esporte/lixeira, undo e rejeição de undo após mudança) e
  `SessionExecutionRepositoryTest` (undo restaura `PLANNED`, apaga execução,
  rejeita divergências, preserva versão/revisões).
