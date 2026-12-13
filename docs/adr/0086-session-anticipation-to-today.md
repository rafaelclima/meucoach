# ADR 0086 — Antecipar treino para hoje

**Status:** Aceito em 13/12/2026. **F0 implementada no domínio puro** (`SessionMoveValidator`, `SessionRelocator`, `PlanReplanner`); persistência, app e UI ficam para F1–F3.
**Data:** 2026-12-13
**Escopo:** `core:domain` (`SessionMoveValidator`, `SessionRelocator`, `PlanReplanner`, `ReplanCause.DAY_MOVED`, `R-PLAN-13`); sem schema, sem UI e sem regra fisiológica nova nesta fatia.
**Relacionados:** ADR 0010 (disponibilidade como teto), ADR 0023 (plano × prescrição), ADR 0024 (evidência de conclusão), ADR 0028 (replanejamento versionado), ADR 0037 (recuperação pós-prova), ADR 0044 (qualidade e gate do dia), ADR 0050 (volume real), ADR 0083 (mover treino de dia).

---

## 1. Contexto

O usuário tem um treino planejado para sábado, mas decide fazê-lo na sexta à noite — um dia fora da disponibilidade/descanso. Hoje o app não consegue tratar isso como o treino planejado:

- `SessionMoveValidator` só aceita origem **e** destino estritamente futuros; hoje não entra.
- `PlanReplanner`/`applyReplan`/`undoReplan` protegem hoje e o passado; só o futuro é regenerado/gravado/restaurado.
- `CompleteSession` exige a mesma data local entre atividade e sessão; sessão futura é bloqueada.
- O prompt de importação só oferece a sessão de hoje; o vínculo é sempre do mesmo dia.

Sem uma saída, a corrida de sexta vira treino livre: conta volume/carga, mas não adesão nem comparação planejado × executado; sábado continua pendente. O produto já aceita mover uma sessão para outro dia futuro, inclusive fora da rotina com o mesmo tempo (ADR 0083). Falta apenas a fronteira de hoje.

## 2. Decisão

### 2.1 Mover a sessão, não vincular entre dias

A antecipação é um **movimento de plano**, não um vínculo cross-day:

- o conteúdo da sessão de sábado (tipo, título, duração, alvos, estrutura, rationale/regras) passa para hoje;
- o dia de origem vira descanso (sem linha);
- a atividade continua sendo de hoje e é vinculada normalmente à sessão de hoje;
- `CompleteSession` e `SessionMatcher` continuam exigindo a mesma data; nenhuma regra é afrouxada.

### 2.2 Reutilizar `SessionMove`/`R-PLAN-13`

Não há intent novo: `SessionMove(fromDate, today, targetMinutes?)` viaja no `ReplanIntent` existente e continua no `inputsHash`/`canonical`. O destino hoje:

- só é aceito quando a origem é estritamente futura, da mesma semana, `PLANNED`, não `REST` e com duração;
- exige o **mesmo tempo**; fora da rotina, `targetMinutes` precisa confirmar exatamente a duração de origem (mesma regra do ADR 0083);
- não altera `AthleteProfile` nem `availabilityHash`; é exceção de uma semana.

### 2.3 O que hoje pode receber

- **Sem sessão** ou **`REST` `PLANNED`**: permitido. A linha de descanso é substituída pela sessão movida (nunca duplicada).
- **Sessão treinável `PLANNED`** (fácil, forte ou longão): recusado na v1. O fluxo existente “Trocar” inverte os dois dias; a antecipação não troca conteúdo escondido.
- **`DONE`/`CLOSED`**: recusado. A antecipação não reabre um dia encerrado nem reescreve histórico.

### 2.4 Gates de segurança

- **Prontidão/doença:** com `ReadinessLevel.RED` ou `ILLNESS_OR_INJURY`, a antecipação para hoje é recusada. A prescrição diária continua sendo a autoridade: mesmo quando o movimento é aceito, ela pode rebaixar ou transformar o dia em descanso; a antecipação nunca a sobrepõe.
- **Prova/recuperação:** dia de prova, semana da prova (forte fora da micro-dose de taper) e janela de recuperação pós-prova continuam bloqueando.
- **Espaçamento/volume:** a semana inteira é revalidada (máximo de fortes, sem fortes consecutivos, forte nem no dia nem ao lado do longão, longão único) e o volume semanal não cresce — a sessão muda de dia, não duplica.
- **Sem auto-upgrade:** a semana passa a carregar `R-PLAN-13` e não é atualizada automaticamente na abertura, como qualquer movimento explícito (ADR 0083/0048).

### 2.5 Persistência, auditoria e reversão (F1)

A gravação de hoje não pode ser um update direto silencioso. A fatia F1 deve:

- aplicar o movimento em transação, atualizando a sessão de hoje, removendo a origem futura e recalculando os agregados da semana;
- registrar uma revisão versionada com o conteúdo anterior de hoje e do dia de origem, sob `R-PLAN-13`/`DAY_MOVED`;
- oferecer **“Cancelar antecipação”** antes da conclusão, restaurando hoje e a origem; depois de `DONE`, o plano vira histórico e o desfazer não reescreve a sessão concluída;
- recomputar a prescrição diária depois do movimento e reoferecer o vínculo da corrida de hoje quando ela já tiver sido importada.

### 2.6 Fora de escopo da v1

- Vínculo de atividade de um dia a uma sessão de outro dia.
- Reabrir dia `DONE`/`CLOSED`.
- Trocar automaticamente duas sessões quando hoje já tem treino; para isso existe o “Trocar”.
- Alterar disponibilidade do perfil, cambiar a regra de conclusão futura ou permitir que a IA decida o movimento.

## 3. Alternativas rejeitadas

1. **Vincular a corrida de sexta à sessão de sábado (cross-day):** quebraria a premissa de mesma data em `CompleteSession`, `GetSessionComparison` e `SessionMatcher`, misturaria adesão/execução e exigiria um marcador de “antecipado” em todo o caminho. O movimento de plano mantém os dados verdadeiros.
2. **Deixar a corrida como treino livre e marcar sábado como “fiz sem registro”:** perde a evidência real e a comparação planejado × executado; é um remendo, não o comportamento desejado.
3. **Aceitar hoje com sessão treinável trocando o conteúdo automaticamente:** esconderia uma troca de dois dias e deixaria sábado com outro treino sem intenção explícita. A v1 recusa e aponta o “Trocar”.
4. **Reabrir um dia encerrado ou um `DONE`:** reescreveria histórico e poderia duplicar evidência.
5. **Mudar a disponibilidade da semana para criar o dia:** afetaria o perfil e as semanas seguintes; o movimento é exceção local e reversível.

## 4. Consequências

**Positivas**

- O treino feito na sexta conta como planejado, com adesão e comparação, sem inventar data.
- O volume semanal e a dose não mudam; só o dia.
- A decisão é explícita, auditável e reversível antes da conclusão.
- Nenhuma regra fisiológica nova; o motor e a prescrição continuam protegendo o dia.

**Custos/limites**

- A proteção de hoje no `PlanReplanner`/`applyReplan`/`undoReplan` é uma invariante central; F1 precisa de um caminho transacional e de revisão próprios. A F0 só habilita o domínio puro e não muda comportamento no app.
- A prescrição diária pode rebaixar ou transformar em descanso o treino antecipado; se a prontidão mudar depois do movimento, o dia ainda pode ficar bloqueado. O cancelamento antes da conclusão é a saída.
- Hoje com treino treinável exige o “Trocar”; a antecipação não substitui esse fluxo.
- A semana fica manual (`R-PLAN-13`) e não recebe auto-upgrade.
- A ordem importar × mover importa: mover antes é o caminho limpo; se a corrida já foi importada como livre, o app deve reoferecer o vínculo (F2).

## 5. Testes da F0

- `SessionRelocatorTest`: mover para um dia de descanso substitui a linha `REST` e não duplica.
- `PlanReplannerMoveTest`:
  - sábado → sexta fora da rotina mantém tipo, título, duração, `R-PLAN-13` e volume semanal;
  - fora da rotina exige os mesmos minutos;
  - dia de descanso planejado é substituído;
  - hoje com treino treinável, `DONE` ou `CLOSED` recusa;
  - prontidão vermelha e doença/lesão recusam;
  - dia de prova, forte na semana da prova e recuperação pós-prova recusam;
  - o hash do intent muda com o destino (comportamento existente preservado).

## 6. Rollout

- **F0 (esta):** ADR + regras puras + testes. Sem UI, sem schema, sem mudar o comportamento do app.
- **F1:** persistência transacional, revisão/undo/cancelar e agregados.
- **F2:** caso de uso no app, recomputação da prescrição e fluxo de vínculo/importação.
- **F3:** UI, copy e goldens.
- **F4:** docs, `check`, `spotless`, `kover` e `assembleDebug`.
