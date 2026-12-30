# ADR 0030 — Evento de prova e taper semanal

**Status:** Aceito em princípios de produto/autoridade diária em 2026-11-10; desenho técnico C3-G1 concluído e implementação C3-05 concluída em 2026-11-10. Revisto parcialmente pelo ADR 0032 em 2026-11-11 (auto-conclusão e referência aritmética da meta). Emendado parcialmente pelo ADR 0088 em 2026-12-19 (governança da semana da prova: sem `LONG` na semana civil/corte, micro-dose como última sessão intensa, shakeout `EASY` ≤20 min na véspera e definição de ativação 24–48 h), implementado na T-26 (`weekly-plan-v17`). Emendado pelo ADR 0095 em 2026-12-22: evento de prova aceita distância customizada de 1 a 42,2 km em metros, com regras pelas classes canônicas por arredondamento conservador.
**Data:** 2026-11-10
**Escopo:** C3-G1/F2 do `PRD_ADAPTACAO_E_BRIEFING_v0.2.md`
**Relacionados:** ADR 0022 (tempo/fuso), ADR 0023 (plano × prescrição), ADR 0024 (conclusão/evidência), ADR 0028 (replanejamento), ADR 0031 (fingerprint)
**Desenho técnico:** [PLANO_TECNICO_CICLO_3_EVENTO.md](../archive/PLANO_TECNICO_CICLO_3_EVENTO.md)

---

## 1. Contexto

O perfil persiste um `TrainingGoal` em JSON. O formulário oferece quatro distâncias
de prova (5 km, 10 km, meia maratona, maratona), mas não uma distância customizada.
O `WeeklyPlanGenerator` usa a data-alvo para taper calculado a partir de `weekStart`,
reduz EASY/LONG e mantém `QUALITY` inalterada. Não existe entidade de prova nem
estados de realização/cancelamento/não comparecimento.

`PlannedSession` é um treino com disponibilidade, conclusão e evidência. `RACE` não
deve ser adicionado como outro `WorkoutType`: uma competição tem ciclo de vida e
associação de atividade distintos. Porém, ADR 0023 torna `DailyPrescription` a
autoridade diária única, e sua forma atual é centrada numa sessão/`WorkoutType`.
Assim, separar o evento do enum não resolve sozinho qual decisão o Hoje apresenta no
dia da prova.

## 2. Restrições de produto aprovadas

- A prova é um evento, não uma sessão `QUALITY` nem um `WorkoutType`.
- Estados conceituais: `PLANNED`, `COMPLETED`, `CANCELLED`, `NO_SHOW`.
- É possível associar o evento a uma atividade registrada; associação não automática.
- Distâncias v1 são as quatro opções de prova existentes. `CUSTOM` não cria evento. *(Emendado pelo ADR 0095: o formulário aceita também distância customizada de 1 a 42,2 km, persistida em metros; as regras continuam nas quatro classes canônicas.)*
- `targetTimeSec` é meta declarada, nunca pace prescrito, faixa de ritmo ou previsão.
- Não planejar `QUALITY` na semana local da prova; sem sessão de ativação 24–48 h. *(Emendado pelo ADR 0088 §2.3: ativação 24–48 h é qualquer estímulo forte/estruturado, inclusive micro-dose/strides; o shakeout `EASY` de até 20 min na véspera é permitido, sem estrutura/qualidade; ver §9.)*
- Não automatizar recuperação pós-prova no Ciclo 3 v0.2.

## 3. Direção aceita; detalhes de persistência permanecem como gate

### 3.1 Agregado `RaceEvent`

Criar modelo de domínio independente de sessão e `WorkoutType`, com dados conceituais:

- `id`;
- distância enum fixa suportada;
- data local no fuso do perfil;
- `targetTimeSec?` como objetivo declarado;
- estado `PLANNED`, `COMPLETED`, `CANCELLED` ou `NO_SHOW`;
- `activityId?` opcional;
- `createdAt`/`updatedAt`.

Direção de persistência aprovada: tabela `race_events` em Room, não ampliar o JSON de
perfil para conter histórico de estado/vínculo. Manter no máximo um evento `PLANNED`
ativo, consistente com a decisão existente de um objetivo ativo; eventos encerrados
permanecem para histórico/export. A forma de migrar `TrainingGoal` atual para o novo
agregado é parte do gate de implementação.

Transições aprovadas, sempre explícitas pelo usuário:

```text
PLANNED → COMPLETED
PLANNED → CANCELLED
PLANNED → NO_SHOW
```

Um evento com data passada continua `PLANNED` até ação do usuário; não inferir que
foi realizado. `COMPLETED` requer confirmação explícita; atividade é opcional e pode
ser associada na confirmação ou depois. Importar atividade nunca marca o evento como
realizado automaticamente; pode oferecer vínculo explícito. **(Revogado parcialmente
pelo ADR 0032: a auto-conclusão conservadora é permitida com auditoria e undo; ver
§7.)** `CANCELLED`/`NO_SHOW` não iniciam recuperação.

### 3.2 Relação com `Activity`, adesão e disponibilidade

- Evento não é `PlannedSession`; não entra em volume/minutos/contagem de qualidade
  nem no denominador de adesão.
- Evento planejado pode existir em dia sem disponibilidade e não passa pelo
  validador de sessões do `PlanReplanner`.
- A atividade vinculada continua uma `Activity` normal e participa da carga pelos
  mecanismos existentes. O evento não inventa volume/carga adicional.
- O vínculo deve ser explícito e transacional. O ADR precisa decidir unicidade e a
  relação com `session_executions.activityId`/lixeira/exclusão permanente. Proposta:
  remover apenas o vínculo quando a atividade for eliminada; preservar o evento.
- `WeeklyPlanGenerator`/`PlanReplanner` não devem gerar uma sessão normal no dia do
  evento ativo. Um plano legado com sessão nesse dia exige tratamento event-aware;
  não apagar hoje/passado nem mudar `DONE`/`CLOSED`.

### 3.3 Autoridade do dia — decisão aprovada

Não criar UI em que o atleta receba uma sessão normal e um evento concorrente para a
mesma data. Duas opções de arquitetura:

**A. Decisão diária discriminada (aprovada).** Introduzir
um resultado canônico de Hoje (`Training(DailyPrescription)` ou `Competition(RaceEvent)`)
consumido por todas as telas. A prova não é `WorkoutType`; no dia do evento, o ramo
de competição suprime ações de iniciar/trocar/concluir sessão ordinária. A fonte do
ramo de competição é o `RaceEvent` persistido. Requer revisar o contrato ADR 0023,
`GetTodayPrescription`/Hoje, notificação, conclusão e cálculo de adesão.

**B. Evento paralelo sem decisão discriminada.** Manter a prescrição diária existente
e apresentar evento à parte. **Rejeitada:** pode exibir duas instruções e contraria a
regra vigente de uma decisão do dia.

O usuário aprovou A em 2026-11-10. O ADR 0030 complementa ADR 0023: todas as telas
consomem uma única `TodayDecision`, que retorna treino ou evento. Para novas semanas,
o gerador não cria `PlannedSession` no dia do evento; evento não entra no denominador
de adesão. Em planos legados com sessão na mesma data, `Competition` prevalece na
decisão do dia e a sessão sobreposta é excluída da adesão. Não introduzir `RACE` nem
um `REST` artificial para representar competição.

### 3.4 Taper 2A: janela e ações por sessão

O cálculo usa `daysToRace = targetDate - session.date` em datas locais do perfil.
As sessões de hoje/passadas e `DONE`/`CLOSED` continuam protegidas pelo ADR 0028.

| Distância suportada | Janela geral de taper documentada hoje | Cutoff aprovado da última `QUALITY` |
|---|---:|---:|
| 5K / 10K | 14 dias | no máximo até `targetDate - 10 dias` |
| Meia maratona | 14 dias | no máximo até `targetDate - 14 dias` |
| Maratona | 21 dias | no máximo até `targetDate - 14 dias` |

Regras da tabela:

1. Não gerar `QUALITY` na semana civil local que contém a prova; não criar ativação.
   *(Parcialmente revisto pelo ADR 0088 §2.2: a micro-dose ≤25 min é a única exceção de estímulo no corte/semana da prova, fora das 48 h finais e da véspera; ver §9.)*
2. O cutoff significa que nenhuma `QUALITY` planejada pode ocorrer dentro dos
   últimos 10/14 dias, inclusive na semana da prova. Para um empate exato, a última
   `QUALITY` pode estar em `targetDate - N`; isso precisa ficar fixo nos testes.
3. Os valores 10/14 foram aprovados pelo usuário como extremo distante dos intervalos
   em `SPORTS_SCIENCE.md` §8.6, classificados aqui como **LIMITED / convenção
   conservadora de produto**.
   Bosquet 2007 e Wang et al. 2023 apoiam princípios gerais de taper (reduzir volume,
   manter estímulos/frequência em estudos), mas não demonstram os cutoffs por
   distância nem a regra “sem QUALITY na semana”. Não citar essas fontes como prova
   direta do cutoff.
4. Reduzir progressivamente o volume durante a janela e também a duração de
   `QUALITY` que ainda seja elegível antes do cutoff; não criar sessões/intensidade.
   O algoritmo e a tabela de fatores devem ser definidos após avaliar o piso atual
   de 25 min para QUALITY: aplicar `0,55`/`0,45` pode não reduzir todas as sessões.
5. O total semanal no plano rolling deve ser testado contra a redução aprovada; não
   alegar uma preparação multissemanal prospectiva.
6. Os números 10/14 estão aprovados como política `LIMITED`, não como resultado
   científico. A documentação deve preservar essa classificação; qualquer mudança
   dos valores exige nova aprovação. Não substituí-los por números novos.

Fontes consultadas:

- Bosquet et al. 2007, meta-análise: taper médio de duas semanas e redução de volume
  de 41–60%, com intensidade/frequência mantidas em média. [PubMed](https://pubmed.ncbi.nlm.nih.gov/17762369/)
- Wang et al. 2023, revisão sistemática/meta-análise de 14 estudos (174 atletas):
  taper de até 21 dias com redução de volume de 41–60% e manutenção de intensidade/
  frequência teve benefício agregado; não determina o último treino por distância.
  [PMC](https://pmc.ncbi.nlm.nih.gov/articles/PMC10171681/)

### 3.5 Limites temporais e metas

- Data no passado: sem taper retroativo e sem estado automático; pedir que o usuário
  resolva o evento conforme os estados aceitos. Criar/editar no repositório exige data
  igual ou posterior ao dia local do perfil (piso defensivo); um evento já criado pode
  envelhecer no passado sem mudar status/leitura.
- Prova a menos de 10 dias: evento permanece visível, mas não há promessa de
  preparação completa. A regra diária conservadora atual continua valendo.
- Distância não customizada; apenas quatro tipos do formulário.
- Tempo-alvo pode ser mostrado como “meta informada”, sem conversão em pace,
  intervalo, previsão ou promessa. **(Revogado parcialmente pelo ADR 0032: a meta
  pode gerar referência aritmética de pace/faixa/passagens, nunca prescrição; ver
  §7.)**
- FR-206 (limitar longão por fração da prova) removido; FR-207 (recuperação)
  adiado.

## 4. Alternativas consideradas

1. **`RACE` dentro de `WorkoutType`.** Rejeitada: mistura competição e treino, afeta
   `DailyPrescription`, troca, matcher, conclusão, adesão e alvos.
2. **Prova em `TrainingGoal` JSON apenas.** Menos migração, mas não representa com
   clareza estado, atividade associada e histórico de eventos.
3. **`RaceEvent` separado + ramo de decisão diária.** Escolhida: mantém o evento
   fora da semântica de sessão e preserva uma única decisão visível no Hoje, ao custo
   de ampliar ADR 0023 e vários consumidores.
4. **Evento como cartão paralelo à prescrição.** Rejeitada na proposta por poder
   produzir instruções concorrentes.
5. **Recuperação calculada só pela data planejada.** Rejeitada: pode iniciar sem prova
   realizada; recuperação fica fora do C3 v0.2.

## 5. Impactos e gates

**Camadas:** `core:model`/`core:domain` para `RaceEvent` e regras; `core:data` para
`race_events`, FK, migração, export/reset; `:app` para edição, TodayDecision, UI,
notificação e associação explícita com atividade.

**Consumidores a revisar:** `WeeklyPlanGenerator`, `PlanReplanner`,
`PlanCompletionCalculator`, `SessionSwapper`, `SessionMatcher`, `GetTodayPrescription`,
`CompleteSession`, `ReminderContent` e superfícies Today/Plano. `WorkoutType` continua
sem `RACE`.

**Gates antes de código:**

- implementar `TodayDecision` com o ramo de competição aprovado e adicionar a
  compatibilidade necessária ao contrato ADR 0023;
- `COMPLETED` exige ação explícita; vínculo a atividade é opcional e nunca inferido;
- manter uma única prova `PLANNED` ativa; preservar eventos encerrados;
- cutoff 10/14 permanece classificado como `LIMITED`; revisão de fonte não pode
  apresentá-lo como consenso nem como conclusão direta das meta-análises;
- definir migração/backfill de `TrainingGoal`, política de FK/unicidade de atividade
  e sequência de migrações Room;
- manter compatibilidade com ADR 0031 e a projeção canônica de objetivo.

**Testes previstos:** eventos em cada dia/fuso, dia indisponível, evento hoje/amanhã/
passado/iminente; quatro distâncias; transições de estado; cancelamento/não
comparecimento sem recuperação; vínculo/atividade duplicada e exclusão; semana sem
QUALITY, cutoff inclusivo, taper por sessão, sessão protegida, agregados, export/reset
e regressões de adesão/notificação.

## 6. Decisões do usuário e pendências de implementação

Em 2026-11-10, o usuário aprovou: `TodayDecision` discriminada (opção A),
`COMPLETED` por confirmação explícita com vínculo opcional, uma prova planejada ativa
com histórico preservado e cutoff de 10/14 dias como política `LIMITED`.

O desenho técnico do C3-G1 foi concluído em 2026-11-10 e resolve os detalhes que
estavam em aberto, sem implementar código:

- **Backfill:** a migração `14→15` cria `race_events` vazia; nenhum evento é inferido
  de `TrainingGoal`. A projeção de planejamento usa evento `PLANNED` quando existir,
  senão a meta legada; depois do primeiro evento, a meta não volta a planejar.
- **Room:** `race_events` com `activeKey` único (`"ACTIVE"` só em `PLANNED`),
  `activityId` único com FK `ON DELETE SET NULL`, índices por data e estado.
- **Vínculo:** atividade na lixeira suspende a exibição e restaurar devolve; expurgo
  zera o vínculo. Unicidade cruzada com `session_executions` é transacional.
- **Adesão:** sessões em datas de evento (qualquer estado) saem do denominador.
- **Taper:** por `targetDate - session.date`, sem `QUALITY` na semana da prova,
  cutoff inclusivo 10/14 e nova regra `R-PLAN-10` classificada `LIMITED`
  *(parcialmente revisto pelo ADR 0088: 1 micro-dose ≤25 min é a única exceção,
  fora das 48 h finais, e não há `LONG` na semana civil nem no corte; ver §9)*.
- **Sequência:** model/domínio → Room 15 → casos de uso → gerador/replanejamento/
  notificação → UI/goldens → documentação.

A implementação foi concluída em C3-05 conforme a ordem do plano técnico: modelo,
domínio, Room 15, casos de uso, gerador/replanejamento/notificação, UI de
Perfil/Hoje/Plano e documentação. Recuperação pós-prova (FR-207) e limite de longão
por fração da prova (FR-206) permanecem fora do escopo.

## 7. Revisão C3-06 (2026-11-11)

O [ADR 0032](0032-race-autocompletion-and-target-projection.md) complementa este
ADR e **revoga parcialmente** dois pontos, por decisão do usuário 0:

- §3.1: importar uma corrida pode concluir automaticamente um evento `PLANNED`
  quando a atividade está na mesma data local, é `RUNNING`/`TREADMILL`, não está
  vinculada, a distância fica entre 90% e 110% e há uma única candidata. A
  conclusão é auditada por `completionSource` (`AUTO_IMPORT`) e pode ser desfeita.
- §3.5: `targetTimeSec` pode gerar **referência aritmética** de pace, faixa ±3% e
  passagens por km. Continua proibido virar pace prescrito, alvo de treino,
  previsão de desempenho ou promessa.

Permanecem válidos: `TodayDecision`, `COMPLETED` sem atividade, uma única prova
`PLANNED`, F4/F404 e FR-206. O FR-207 (recuperação pós-prova) foi implementado pelo
[ADR 0037](0037-post-race-recovery.md) em 2026-11-12; a restrição do §2 de não
automatizar recuperação fica limitada ao Ciclo 3 v0.2 e a recuperação passa a ser
determinística, sem LLM e com sugestão explícita de revisão.

## 8. Emenda 2026-12-07 — longão na semana da prova e micro-dose no replanejamento

Dois defeitos de implementação encontrados no S24 com prova de 5K em 20/12/2026 e
disponibilidade nova com sábado:

- `WeeklyPlanGenerator` escolhia o longão pelo maior slot disponível e podia colocá-lo
  no sábado, véspera da prova, quando sábado tinha a maior disponibilidade. Correção:
  o longão não pode cair no dia anterior à prova (nem no dia da prova); o candidato é
  filtrado por `date < race.targetDate.minusDays(1)`. Dias anteriores da semana da prova
  seguem o plano reduzido (ADR 0043 §3.3). Teste de regressão com prova no domingo e
  sábado disponível. **(Revogado parcialmente pelo ADR 0088 em 2026-12-19: o filtro
  `date < race.targetDate.minusDays(1)` é substituído — não há `LONG` em nenhum dia da
  semana civil da prova nem dentro do corte; ver §9.)**
- `PlanReplanner` rejeitava qualquer `QUALITY` dentro do corte, inclusive a micro-dose
  `STRIDES_ONLY` que o próprio gerador cria (ADR 0069/R-PLAN-10). Isso fazia o T2 de
  disponibilidade terminar em `NoChange` e o card de ajuste não aparecer. Correção: a
  validação aceita a micro-dose de taper (marcador `qualityKind == STRIDES_ONLY`) e
  continua vetando qualidade longa/normal no corte e na semana da prova. Teste de
  regressão do T2 em semana de taper.
- O fallback `NO_PLAN` também respeita o taper: dia sem sessão planejada dentro da
  janela de prova vira **descanso** (`R-PLAN-05`/`R-PLAN-10`/`R-PRESC-03`), não uma
  rodagem cheia de até 60 min. O motor diário recebe a corrida ativa, inclui a corrida
  no `inputsHash` e sobe para `daily-prescription-v11`; a copy permite uma corrida
  leve curta sem prescrevê-la.

## 9. Emenda 2026-12-19 — governança da semana da prova (ADR 0088)

Por decisão do usuário 0 em 19/12/2026 (T-23), `SPORTS_SCIENCE.md` v1.33 é a fonte
única e o [ADR 0088](0088-race-week-governance.md) registra a decisão. Este ADR fica
parcialmente emendado nos pontos que conflitavam com a fonte:

- **§2/§3.4/§6 (sem `QUALITY`/ativação na semana da prova):** continua proibida
  `QUALITY` longa/normal na semana civil e no corte, e proibida qualquer ativação ou
  estímulo forte nas 48 h finais (dias `targetDate − 2` e `targetDate − 1`, inclusive
  micro-dose/strides). A exceção expressa é **1 micro-dose ≤25 min** como última sessão
  intensa, preferencialmente 7–10 dias (5K/10K) ou 10–14 dias (meia/maratona) antes,
  fora das 48 h finais. Na véspera (`targetDate − 1`) é permitido somente **1 shakeout
  `EASY` ≤20 min**, sem estrutura e sem `QUALITY`. Ver ADR 0088 §2.2–2.3.
- **§8 (longão na semana da prova):** o filtro `date < race.targetDate.minusDays(1)` é
  **revogado** por `R-PLAN-10`/ADR 0088: não há `LONG` em nenhum dia da semana civil da
  prova nem dentro do corte de 10 dias (5K/10K) ou 14 dias (meia/maratona). O restante
  do §8 (aceite da micro-dose `STRIDES_ONLY` no replanejamento e fallback `NO_PLAN` como
  descanso) permanece válido.
- Os números 10/14, a janela 7–10/10–14 e o teto de 20 min do shakeout são convenção
  conservadora de produto (`LIMITED`), não consenso científico. Sem código, schema ou
  motor na T-23; a implementação no gerador e no replanejador foi feita na T-26
  (`weekly-plan-v17`), sem schema ou migração.

## 10. Emenda 2026-12-30 — prova alterada dispara reavaliação

Criar, editar (data, distância ou meta), cancelar, marcar não comparecimento, concluir
(inclusive auto-conclusão) ou desfazer auto-conclusão de prova altera o contexto de prova.
Esse contexto passa a ter checkpoint próprio (`raceContextHash`, coluna nullable
`weekly_plans.lastEvaluatedRaceContextHash`, migração 36→37) e gera a causa/trigger
`RACE_CHANGED` na avaliação automática, como descrito na emenda do ADR 0031 §7. A prova
continua sendo evento, não `WorkoutType`; `PlanReplanner`/`WeeklyPlanGenerator` seguem
sendo a autoridade do plano e a recuperação (`RACE_COMPLETED`) mantém precedência quando a
conclusão abre janela pós-prova.
