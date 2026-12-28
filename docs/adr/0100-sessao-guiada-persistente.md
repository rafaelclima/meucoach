# ADR 0100 — Sessão guiada persistente (player de execução do Hoje)

**Status:** **Aceito em 27/12/2026 pelo usuário 0** (decisão registrada na Onda 9 da auditoria
da tela Hoje). A implementação avança por fatias (fundação → player → serviço/cues); os gates
operacionais da §5 (aparelho, FGS, doença durante a sessão) viram critérios de cada fatia e de
validação em aparelho antes de uso real. Este ADR não supersede o “ADR 0027” citado em
`docs/DECISIONS.md:182`, `docs/ARCHITECTURE.md:201,562` e `docs/ROADMAP.md:558` —
**não existe arquivo `docs/adr/0027-*.md`** (`ls docs/adr`); a reconciliação do índice é
fatia de docs posterior, fora deste ADR.
**Data:** 2026-12-27
**Escopo proposto (se aceito):** player em tela cheia a partir de “Iniciar” no Hoje,
estado de sessão em andamento persistido localmente, cues temporais, encerramento pelo
fluxo existente de conclusão com evidência `GUIDED`. Sem GPS, sem rede, sem Coach Livre
durante a execução, sem regra fisiológica nova.
**Relacionados:** ADR 0024 (evidência de conclusão; `GUIDED` é contrato reservado),
ADR 0047 (`WorkoutStructure` executável), ADR 0085 (modalidade rua × esteira, `R-MOD-01`),
ADR 0087 (Fase A manual; `GUIDED`/`runningSec` são Fase B), ADRs 0097/0099 (Coach Livre
fora da execução).

---

## 1. Contexto

A tela Hoje prescreve e explica, mas **não acompanha a execução**. O botão primário
“Iniciar” abre `WorkoutSessionDialog`
(`app/src/main/kotlin/com/meucoach/app/ui/today/TodaySessionDialogs.kt:532-638`): um
`AlertDialog` com cronômetro em `remember`/`LaunchedEffect` (`:540-547`), perdido em
dismiss, rotação ou morte do processo. A própria copy declara (`:566-571`): “O cronômetro
é uma prévia e não fica salvo. Para concluir, vincule a corrida ou registre sem registro.”
“Encerrar treino” só chama `onFinish`, que cai no diálogo de conclusão existente
(`CompleteSessionDialog`, `:297-483`: vincular corrida importada ou “fiz sem registro”
com duração + RPE). Ou seja: o usuário sai do app para correr (relógio/esteira) e volta
para declarar — nada o guia passo a passo enquanto treina.

O modelo já reserva esse caminho, mas ele é **recusado**:

- `CompleteSession` rejeita `GUIDED` explicitamente
  (`app/src/main/kotlin/com/meucoach/app/application/CompleteSession.kt:133-136`:
  “A sessão guiada persistente ainda não está disponível…”); só `ACTIVITY` e `MANUAL`
  concluem (`:128-131`).
- `CompletionEvidence.GUIDED` já existe e é evidência forte
  (`core/model/.../SessionExecution.kt:13-21`), com invariante `activityId == null`
  (`:78-80`) e `ExecutionPause` modelado (`:30-35`); `SessionExecutionRepository` só
  grava `recordActivityExecution`/`recordManualExecution`
  (`core/data/.../SessionExecutionRepository.kt:89,165`) — não há `recordGuidedExecution`.
- `docs/PRODUCT.md:87` registra: “Execução guiada (`GUIDED`) é futuro, não contrato do
  MVP: `CompleteSession` continua recusando esse caminho até decisão/ADR próprio” — este
  é o ADR próprio, ainda **proposto**. `docs/PRODUCT.md:105` lista “Player guiado do
  Tier C, execução guiada (`GUIDED`)” entre decisões de escopo separadas que “exigem ADR
  antes de código”.
- `docs/ROADMAP.md:563` (etapa **G — Sessão guiada**) está “Proposto”, não iniciada, com
  gate próprio: “Fechar tipo de FGS/distribuição e comportamento diante de doença durante
  execução; validar em aparelho”. O plano de origem é
  `docs/archive/PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md` (A3/A4/A7 abertos; `G-03`
  bloqueado por eles). As contagens daquele plano estão datadas: a migração “13→14” de
  `docs/ROADMAP.md:565` **não vale mais** — o Room atual é **v34**
  (`core/data/.../db/MeuCoachDatabase.kt:95`); qualquer tabela nova seria migração
  aditiva **34→35**, especificada na fatia de aceite.

O briefing já copia a prescrição vigente (“Como correr hoje”, `docs/PRODUCT.md:84`) a
partir da estrutura executável: `WorkoutStructure.steps()` é a fonte única do passo a
passo (`core/domain/.../prescription/WorkoutStructure.kt:205-219`), persistida em
`structureJson` (linhas antigas decodificam como `null`, nunca parcial —
`docs/DATA_MODEL.md:217`). Este ADR propõe **executar esses mesmos passos**, sem inventar
blocos novos: o player é leitor da prescrição, não autor.

## 2. Decisão (aceita em 27/12/2026)

Se aceito, “Iniciar” deixa de ser prévia e passa a abrir um **player de sessão guiada**:

1. **Tela cheia e persistente.** Estado da sessão em andamento sobrevive à morte do
   processo: persistência local transacional (proposta: tabela aditiva própria, ex.
   `guided_sessions` com PK na sessão planejada, `startedAt`, pausas acumuladas/intervalos,
   passo/bloco corrente, `updatedAt`, modalidade declarada), gravada a cada pausa/retomada/
   virada de bloco. Reabrir o app retoma de onde parou; cancelar não cria `SessionExecution`
   nem conclui nada (a sessão segue `PLANNED`, como no plano de origem).
2. **Passos copiados, nunca inventados.** A sequência (aquecimento, blocos, recuperações,
   volta à calma) vem de `PlannedSession.structure`/`DailyPrescription.structure` via
   `WorkoutStructure.steps()`. Sem `structure` (`null` legado), o guiado **não** fabrica
   blocos: degrada honestamente para timer total da duração prescrita ou nem abre, caindo
   no fluxo manual atual — a escolher no gate de aceite.
3. **Cues apenas temporais.** Virada de bloco, pausa e fim podem emitir cue háptico e/ou
   sonoro curto, **configurável e desligado por padrão** na proposta. Nenhum cue de
   pace/FC/distância ao vivo, nenhum GPS, nenhum TTS neste recorte (estreita o “TTS
   opcional” da etapa G em `docs/ROADMAP.md:563`; TTS seria fatia posterior com ADR próprio).
4. **Operável correndo.** Alvos grandes (≥ 48 dp, tokens do design system), pausar/retomar
   com um toque, tempo decorrido e tempo restante do passo atual. Funciona **em esteira
   sem GPS**: modalidade vem da intenção do dia/declaração (`R-MOD-01`, ADR 0085), sem
   pedir permissão de localização. `distanceM` permanece `null` — o player não finge
   registrar distância que não mediu.
5. **Encerramento pelo fluxo existente, com evidência `GUIDED`.** Ao encerrar, o player
   entrega duração líquida (descontadas as pausas), início/fim e pausas ao fluxo atual de
   conclusão (`CompleteSessionDialog`/`RpeChips`, `TodaySessionDialogs.kt:486-530`), que
   pede **RPE 1–10 no fim, como hoje no `MANUAL`**, e persiste via um novo
   `recordGuidedExecution` transacional 1:1 (espelhando os dois caminhos atuais em
   `SessionExecutionRepository`), marcando a sessão `DONE`/`GUIDED`. Isso exige mudar:
   - a recusa em `CompleteSession.kt:133-136` (novo ramo `GUIDED`);
   - a regra de domínio correspondente em
     `core/domain/.../prescription/SessionCompletionRules.kt` — novo `checkGuided`
     análogo a `checkManual` (`:85-93`: duração > 0 computada das pausas; RPE conforme
     gate A4), **reutilizando** `checkDate`/`checkSessionState` (`:43-82`) sem afrouxar
     descanso/doença/data;
   - nada em `core:model`: `GUIDED`, `ExecutionPause` e a invariante `activityId == null`
     já estão prontos (`SessionExecution.kt:13-80`).
   RPE é persistido em `SessionExecution.rpe`, mas **não** vira carga sRPE nova nesta
   etapa (`docs/ROADMAP.md:563`: “RPE sem carga sRPE nesta etapa”) — integrar sRPE é
   decisão própria posterior. Se o gate A4 decidir RPE opcional, a conclusão registra
   `rpe = null` honestamente, sem inventar esforço.
6. **Autoridade intacta.** O motor determinístico continua decidindo plano, alvos e
   conclusão; o player não altera prescrição em execução, não recalcula pace/zona e não
   sugere ajuste. O Coach Livre (ADRs 0097/0099) fica **fora** da execução: nenhuma
   chamada, nenhuma tool, nenhum texto gerado enquanto o player roda.

### Adendo (28/12/2026) — GUIDED alimenta o tier subjetivo de carga

Decisão do chefe em 28/12/2026: a execução `GUIDED` entra no tier **subjetivo**
(sRPE) da carga **exatamente como `MANUAL`** — duração real medida pelo timer
(líquida de pausas) × RPE colhido no encerramento — em
`TrainingSignals.buildLoadSnapshot`, inclusive para o frescor da fonte
(`subjectiveLoggedAt`). Isso **supersede**, neste ponto, o item 5 desta §2
(“RPE persistido, mas **não** vira carga sRPE nova nesta etapa”); o restante do
item 5 permanece (encerramento pelo fluxo existente, RPE no fim, `rpe = null`
honesto quando opcional).

Exclusões mantidas: `GUIDED` **não** entra no tier objetivo nem no
fallback/projeção por minutos planejados (`VolumeReference.fromPlans`, §4) —
lá a exclusão de minutos planejados de `GUIDED` fica, e a duração executada
só conta pelo `durationSec` real.

## 3. Alternativas consideradas

| Alternativa | Por que não (ou fica para gate) |
|---|---|
| Manter a prévia atual | Custo zero, mas é exatamente o problema: o copy admite que não salva (`TodaySessionDialogs.kt:567-568`) e o Hoje continua sem acompanhar a execução. Aceitável apenas se o aceite deste ADR for recusado. |
| Guiado só com GPS | **Rejeitada.** Esteira é modalidade válida (`R-MOD-01`, ADR 0085; `docs/PRODUCT.md:84-87`), o usuário 0 treina em esteira de academia, e exigir location só para cronômetro violaria minimização de permissão. GPS também criaria falso senso de pace/distância medidos. |
| Auto-concluir pelo timer | **Rejeitada.** `DONE` exige evidência confirmada, nunca clique/timer (ADR 0024 §3.1); tempo decorrido ≠ treino feito, e auto-concluir dispensaria RPE e o registro fiel de doença/dor no meio da sessão. |
| Serviço em primeiro plano (FGS) | Hipótese preferida a fechar no gate A3: mantém timer, pausas e cues com a tela apagada, com notificação de controle. Custo: bateria visível, restrições de início em background (Android 12+) e, no Android 14+, **tipo de FGS obrigatório e declarado** com sua permissão (`health`, `mediaPlayback`, `specialUse`… — qual cabe a um cronômetro de treino é decisão A3, a confirmar em Context7/docs atuais na fatia, não presumida aqui). `POST_NOTIFICATIONS` já existe (`app/src/main/AndroidManifest.xml:9`) e `FOREGROUND_SERVICE` também (`:11`), mas o único tipo declarado hoje é `dataSync` para Story/WorkManager (`:12,138-141`) — reaproveitá-lo para o guiado sem fechar A3 seria declarar tipo errado. |
| Tela ligada / `WakeLock` sem FGS | Mais simples e sem tipo de serviço, mas drena bateria de tela ligada por 30–90 min e exige o usuário mantendo o aparelho acordado; se o sistema matar o processo, só a persistência salva o estado (o timer de tela morre). Só é aceitável como MVP degradado se o teste em aparelho (§5) provar que o FGS é desproporcional — decisão A3, não deste texto. |
| Reusar só `session_executions` + DataStore para o estado | Evitaría migração, mas mistura estado efêmero (pausa corrente, passo) com execução concluída e enfraquece a atomicidade 1:1; a tabela aditiva isolada (padrão do plano de origem, agora 34→35) mantém “em andamento” e “concluído” separados e simplifica export/reset. Fica como desenho a especificar no aceite. |

## 4. Consequências (se aceito)

- **Componentes novos:** tela/ViewModel do player, use case de iniciar/pausar/retomar/
  encerrar, store do estado em andamento, serviço/notificação conforme A3, entrada no
  `AndroidManifest` (tipo de FGS + permissão correspondente; nenhuma permissão de
  localização). `CompleteSession` ganha o ramo `GUIDED`; `SessionCompletionRules` ganha
  `checkGuided`; `SessionExecutionRepository` ganha `recordGuidedExecution`.
- **Dados:** migração Room aditiva 34→35 (sem `fallbackToDestructiveMigration`), tabela de
  estado em andamento fora de `session_executions`; export/reset/delete cobrem a tabela
  nova, e reset com sessão ativa precisa parar o serviço e respeitar a barreira de época
  existente antes de limpar (senão escrita tardia ressuscita dado apagado). Sessão órfã de
  dia anterior fica visível/recuperável ou descartável explicitamente — nunca concluída
  em silêncio no dia errado (`checkDate` continua mandando).
- **Contagem/progressão — auditar antes de liberar.** `GUIDED` já é `isStrong`
  (`SessionExecution.kt:20`) e, pelo ADR 0024 §3.3, conta para adesão **e** para execução
  comprovada/progressão, com confiança média-alta para duração e baixa para distância.
  Liberar o ramo sem auditar os consumidores faria `GUIDED` alimentar volume com duração
  **planejada** em fallbacks legados (achado B-1 da reauditoria do Começo: projeção
  `fromPlans` contava `GUIDED` com minutos planejados). Gate: `GUIDED` só conta a
  `durationSec` real executada (líquida de pausas), `distanceM = null`, e nenhum
  consumidor o lava como `ACTIVITY`/`FIT`. Sem auto-conclusão: só conta após
  encerramento confirmado pelo usuário.
- **Riscos:** bateria (FGS/tela), falso senso de “GPS/pace registrados” (copy deve dizer
  “sem GPS; distância não medida”), interrupções (chamada, alarme, sistema matando o
  serviço — o estado persistido é a rede de segurança, não a memória), drift de relógio
  (comparar instantes persistidos, nunca acumular ticks de UI como verdade), duplicidade
  (PK/transação 1:1 por sessão planejada), e expectativa de TTS/voz que este recorte não
  entrega.
- **Privacidade:** nenhum dado novo sai do aparelho — sem rede, sem localização, sem
  Coach Livre; estado em andamento é dado local apagável por reset/export existentes.
  Backup Android continua desativado (`AndroidManifest.xml:32-34`).

## 5. Gates para aceitar e fatiar

Aceite exige fechar, por escrito, os três itens herdados do plano de origem (A3/A4/A7)
mais a contagem:

1. **A3 — mecanismo de execução:** tipo de FGS (ou tela ligada/`WakeLock`), permissões,
   comportamento com `POST_NOTIFICATIONS` negada e canal de distribuição, confirmados
   nas docs Android atuais (Context7) na fatia — não presumidos neste ADR.
2. **A4 — RPE:** obrigatório (espelhando `MANUAL`) ou opcional ao encerrar; em qualquer
   caso **sem** carga sRPE nova nesta etapa.
3. **A7 — doença/dor durante a sessão:** proposta deste texto — sinalizar doença/REST
   com o player ativo **não** contorna `checkSessionState` (`SessionCompletionRules.kt:70-79`)
   nem vira `DONE/GUIDED` com crédito: encerra a execução como registro fiel do que
   ocorreu, sem contagem para progressão/adesão ao plano, sem estimular continuar; o
   tratamento exato (pausar e perguntar vs. encerrar) é o que o gate fecha, testado.
4. **Contagem:** auditoria dos consumidores de `GUIDED`/`isStrong` (§4) verde antes do
   ramo ser liberado; adesão e execução comprovada seguem separadas na UI (ADR 0024 §3.3).
5. **Aparelho real, sem GPS:** esteira em modo avião/sem permissão de localização, tela
   desligada por sessão longa, morte de processo e reabertura, chamada recebida no meio,
   fonte 200% e rotação — estado e pausas íntegros ao fim de cada cenário. TalkBack
   durante a execução (anúncios passo a passo) fica **fora do MVP do guiado**, devendo
   constar como limitação visível até fatia própria; entrada/encerramento seguem navegáveis
   e rotulados como o restante do Hoje.
6. **Fatias sugeridas após aceite:** (i) domínio/dados — `checkGuided` +
   `recordGuidedExecution` + tabela 34→35 com migração/export/reset testados, ainda sem
   UI; (ii) player com tela ligada, persistência e recuperação, cues temporais off por
   padrão; (iii) mecanismo A3 (FGS/notificação) + teste em aparelho; (iv) copy/ajuste fino
   e goldens. Nenhuma fatia começa com a anterior vermelha.

**Nota de implementação do gate A3 (Onda 9b, 27/12/2026):** o serviço em primeiro plano
da sessão guiada usa o tipo **`specialUse`** (`FOREGROUND_SERVICE_SPECIAL_USE` +
`<property>` `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` no manifest), porque o cronômetro
**não lê sensor, GPS nem dado de saúde algum** — apenas mantém o processo vivo com a
tela apagada para o ticker e os cues dispararem. O tipo `health` foi descartado por
exigir `FOREGROUND_SERVICE_HEALTH` e pré-requisitos de runtime de saúde/exercício que
este timer não tem nem deve pedir. O serviço (`START_NOT_STICKY`, canal próprio de
baixa importância) só inicia com a UI do player em primeiro plano, atualiza a
notificação a cada virada de passo e para ao concluir/cancelar/sair do player; a
fonte da verdade continua sendo o estado persistido + ViewModel (morte de processo é
coberta pelo restore). Nesta fatia os cues são **apenas hápticos** (um pulso curto na
virada de passo e no encerramento, desligados por padrão); sem som/TTS.

## 6. Fora de escopo explícito

- Navegação turn-by-turn e qualquer mapa/rota durante a execução.
- Diagnóstico ou recomendação clínica em tempo real (inclusive “continue/pare por
  sintomas” como orientação médica); doença/dor só encerram/registram (§5, A7).
- Carga automática nova a partir do guiado (sRPE entra na carga, volume por `GUIDED`
  além do já decidido no ADR 0024 §3.3): exigem decisão própria.
- Coach Livre durante a corrida (local ou nuvem), TTS/voz neste recorte, GPS/distância/
  pace/FC ao vivo, `runningSec` retrospectivo da Fase B (ADR 0087) e Health Connect
  `ExerciseSession` — cada um com ADR/fatia própria se um dia entrar.

## 7. Referências

- `app/src/main/kotlin/com/meucoach/app/ui/today/TodaySessionDialogs.kt:297-483,532-638`
  (conclusão atual e prévia volátil)
- `app/src/main/kotlin/com/meucoach/app/application/CompleteSession.kt:128-141` (recusa de `GUIDED`)
- `core/model/.../SessionExecution.kt:13-90`; `core/data/.../SessionExecutionRepository.kt:89,165`
- `core/domain/.../prescription/SessionCompletionRules.kt:42-93`;
  `core/domain/.../prescription/WorkoutStructure.kt:205-219` (`steps()`)
- `docs/PRODUCT.md:84,87,105`; `docs/ROADMAP.md:563,565`
- `docs/adr/0024-completion-evidence.md` §3.1/§3.3/§3.4; `docs/adr/0047-*.md`;
  `docs/adr/0085-treadmill-modality.md`; `docs/adr/0087-start-to-run-no-wearable.md`
- `docs/archive/PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md` (origem da etapa G; A3/A4/A7,
  migração então 13→14 — hoje 34→35)
