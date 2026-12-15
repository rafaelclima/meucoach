# ADR 0083 — Mover treino de dia (exceção semanal)

**Status:** Aceito em 08/12/2026; domínio + replan + guardas + UI do Hoje implementados e verdes. Sem validação no aparelho ainda. **Emenda:** ADR 0086 (13/12/2026) permite **hoje** como destino da mesma sessão futura; F0 (domínio) e F1 (persistência/cancelamento) implementadas, com app/UI em F2–F3.
**Data:** 2026-12-08
**Escopo:** `core:domain` (`SessionMove`, `SessionRelocator`, `SessionMoveValidator`, `ReplanIntent.sessionMove`, `DAY_MOVED`, `R-PLAN-13`), `app` (`ReplanController.replanSessionMove`, `ReplanViewModel`, copy, trava de auto-upgrade, `MoveSessionSheet`, “Mudar de dia” no card semanal, `R-PLAN-13` no “Por que este plano?”).
**Relacionados:** ADR 0004 (motor determinístico), ADR 0010 (disponibilidade como teto), ADR 0013 (troca manual), ADR 0023 (plano × prescrição), ADR 0028 (replanejamento versionado), ADR 0031 (fingerprint), ADR 0037 (recuperação pós-prova), ADR 0082 (preferência de dias), ADR 0086 (antecipar para hoje), ADR 0048 (upgrade automático).

---

## 1. Contexto

O usuário tem rotina seg/qua/sex e não pode treinar quarta. Quer fazer na terça, fora da rotina, o mesmo treino de quarta — não um treino novo sorteado, não uma troca informal. O que existe não resolve:

- `SessionDayPreferences` (ADR 0082) só escolhe dia de longão/forte entre dias disponíveis.
- `TemporaryAvailability` só reduz/remove dia futuro.
- `SessionSwapper` troca duas sessões que já existem, sem disponibilidade, sem semana anterior, sem rationale e sem versão.

Faltava mover uma sessão específica para outro dia da mesma semana, com o mesmo tempo, dentro do plano versionado.

## 2. Decisão

Mover treino de dia como exceção semanal, versionada:

- Um intent explícito `SessionMove(fromDate, toDate, targetMinutes?)` viaja no `ReplanIntent`, entra no `canonical`/`inputsHash` e volta na sugestão. Mudar dia/minutos entre avaliar e aceitar vira `Stale`.
- O conteúdo viaja inteiro: tipo, título, duração, alvos, `qualityKind`, `planDecision` e estrutura. A duração nunca muda. A origem vira descanso (sem linha); o destino fora da rotina entra com os mesmos minutos confirmados.
- Regra de produto nova `R-PLAN-13` (`LIMITED`, convenção de produto, sem alegação fisiológica).
- Causa `DAY_MOVED` → `USER_REQUEST`, copy própria (“Mover o treino de dia?”, “mesmo tempo, sem aumentar a carga”).
- Validação com duração exata:
  - só futuros da mesma semana, só `PLANNED`, fora de prova/recuperação;
  - dentro da rotina: destino precisa ter pelo menos a mesma duração;
  - fora da rotina: `targetMinutes` precisa ser igual à duração de origem;
  - troca com sessão no destino só se couber na origem com o mesmo tempo;
  - sem combinar com outro intent;
  - segunda não recebe forte após longão de domingo; longão não entra em véspera/prova;
  - semana inteira revalidada (máximo 2 fortes, longão único, espaçamento, prova/recovery, disponibilidade com exceção do destino fora da rotina) + teto de volume/qualidade.
- Persistência pelo `applyReplan` existente, sem schema novo na v1. Revisão, diff, aceite e undo valem. `inputsHash`, `availabilityHash`, fingerprint e contexto temporal revalidados.
- Semana com `R-PLAN-13` nunca auto-atualiza (`openingUpgradeDue` + `UpgradeWeekOnOpening` retornam “nada a fazer”). O usuário decide em replanejamento explícito. A avaliação automática (`PlanReplanner` com `USER_REQUEST` ausente e intent vazio) também não ressurge `ENGINE_UPGRADE`/`DATA_READY` numa semana movida: o congelamento vale para a abertura e para o card automático do Hoje/Perfil/Coach; só um pedido explícito pode oferecer o upgrade.
- **Movimento preservado nos replanejamentos seguintes:** o dia escolhido é uma necessidade do usuário, não um detalhe descartável. Em replanejamentos que não são outro `SessionMove` (perfil/calibração T4, sessões perdidas T1, disponibilidade T2, recuperação T5, pedido explícito e upgrade explícito), sessões futuras `PLANNED` com `R-PLAN-13` são preservadas na data de destino, com tipo, título, duração, estrutura e rationale; os alvos são recalculados com o perfil vigente (ex.: nova FC após calibração) e `R-PLAN-13` permanece em `suggestion.ruleIds`/`candidate.ruleIds`. O destino fora da rotina continua permitido na validação. Quando a disponibilidade não mudou, a origem esvaziada pelo movimento não é repovoada pelo gerador — ela segue descanso, sem acrescentar volume. Se o usuário mudar a disponibilidade (T2), o gerador ainda pode usar os dias da nova rotina; a sessão movida continua preservada no destino.
- Perfil e disponibilidade intactos. Prescrição do dia, adesão, revisão semanal e lembrete enxergam a terça normalmente, porque ela vira `PlannedSession` real.

## 3. Alternativas rejeitadas

- **Regenerar a semana via disponibilidade temporária:** pode escolher outra sessão para terça e mexer em outros dias. Perde a intenção “mover este treino”.
- **Editar disponibilidade no perfil:** vira mudança permanente para um caso de uma semana.
- **Editor livre/arrastar:** permite combinações que o motor vetaria.
- **Manter `SessionSwapper`:** sem disponibilidade, sem semana anterior, sem rationale, sem versão e sem destino fora da rotina.

## 4. Consequências

- Boas: terça vira treino real com prescrição, adesão e auditoria; quarta não conta como perdida; volume nunca cresce; tudo reversível.
- Custos/limites: v1 só move futuros; hoje/passado não mexem; destino com menos tempo bloqueia (sem versão leve no v1); sem UI do Hoje nesta fatia (controller + copy prontos); `SessionSwapper` antigo mantido até a UI nova aposentar o “Trocar”.
- Sem regra fisiológica nova; `R-PLAN-02`/`R-PLAN-03` continuam guardas.

## 5. Testes

- `SessionRelocatorTest`: move para dia vazio, troca, mesmo dia, origem ausente, destino protegido.
- `PlanReplannerMoveTest`: canonical/isEmpty, move quarta→terça fora da rotina, fit exato dentro/fora, sem minutos, passado/hoje, combinação, forte ao lado do longão, hash muda com destino.
- `PlanReplannerTest`/`EvaluateReplanTest`: mudança de perfil/calibração preserva sessão movida fora da rotina no destino com alvos recalculados pelo perfil atual, mantém `R-PLAN-13`, não repovoa a origem esvaziada e o diff mostra “Muda” (não “Sai”) no dia movido.
- `ReplanViewModelTest`: move avalia com causa/headline, inválido recusa antes de avaliar.
- `ReplanCopyTest`: headline/body/requestNote do `DAY_MOVED`.
- Gates: `:core:domain:test`, `:core:domain:koverVerify`, `spotlessCheck` verdes nesta fatia.
