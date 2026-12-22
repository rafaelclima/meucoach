# ADR 0088 — Governança da semana da prova: sem `LONG`, micro-dose e shakeout

**Status:** Aceito e implementado em 2026-12-19 (decisão do usuário 0; T-23 documental + T-26 no motor e no replanejador, `weekly-plan-v17`). Emenda parcialmente o ADR 0030 (§2, §3.4, §6 e §8); sem schema ou migração. Em 2026-12-22 o ADR 0095 estende corte/micro-dose/janela a distâncias customizadas pela classe canônica conservadora (≤5K, ≤10K, ≤21,1 km, maratona).
**Data:** 2026-12-19
**Escopo:** Governança documental de `SPORTS_SCIENCE.md` (§8.6, §8.8 e §14 `R-PLAN-05 v2`/`R-PLAN-10`), ADR 0030 (emenda parcial), ADR 0043 §3.3 e ADR 0069 onde conflitarem.
**Relacionados:** ADR 0030 (evento de prova e taper; emendado parcialmente), ADR 0043 (periodização), ADR 0066 (baseline do taper), ADR 0069 (strides do iniciante), `R-PLAN-05 v2`, `R-PLAN-10`.
**Origem:** T-23 de `docs/TAREFAS_REAUDITORIA_CIENCIA_DADOS_2026-12-19.md` (achado F-02 da reauditoria de 19/12/2026).

---

## 1. Contexto

Havia duas fontes normativas em conflito sobre a semana da prova:

- `SPORTS_SCIENCE.md` §8.6/§8.8/`R-PLAN-10` diziam que, dentro do corte e na
  semana da prova, não há `QUALITY` longa nem `LONG`, mantendo 1 micro-dose
  ≤25 min.
- O ADR 0030 §2/§8 (emenda de 07/12/2026) seguia o código: o `LONG` era barrado
  apenas na véspera e no dia da prova; dias anteriores da semana da prova podiam
  receber `LONG` e `QUALITY` normal fora do corte. O `PlanReplanner` aceitava a
  micro-dose `STRIDES_ONLY` dentro do corte e da semana da prova.

No caso auditado de uma prova de 5K no domingo, o plano gerou `LONG` na quinta
(D-3), micro-dose `STRIDES_ONLY` na segunda (D-6) e `EASY` de 20 min na véspera
(D-1), todos executados. A reauditoria classificou F-02 como conflito de
governança documental — o código obedecia ao ADR 0030 §8 —, não como violação
de regra fisiológica. Em 19/12/2026 o usuário 0 decidiu que **`SPORTS_SCIENCE.md`
vence** e que a véspera pode ter um shakeout `EASY` curto de até 20 min.

## 2. Decisão

### 2.1 Sem `LONG` na semana civil da prova nem dentro do corte

- Nenhum `LONG` é planejado em **nenhum dia da semana civil local da prova**
  (segunda-feira a domingo no fuso do perfil, incluindo os dias depois da prova)
  nem em **qualquer dia do corte conservador** de 10 dias (5K/10K) ou 14 dias
  (meia/maratona) antes da prova (o mesmo corte de `R-PLAN-10`).
- A proibição vale para qualquer nível e qualquer agenda, inclusive agendas de
  4 dias. Onde o `LONG` cairia, o dia vira `EASY` (ou descanso, conforme a
  disponibilidade e o mínimo executável), sem inventar outra sessão forte.
- Fora da semana civil da prova e do corte, o `LONG` continua regido por
  `R-PLAN-03 v3` e `R-PLAN-05 v2` (inclusive o piso de 30 min em deload/taper).

### 2.2 Micro-dose ≤25 min como última sessão intensa

- Na semana civil da prova e dentro do corte, a única sessão intensa permitida
  é **1 micro-dose ≤25 min**:
  - intermediário/avançado: `QUALITY` `STRIDES_ONLY` (`8×20 s strides` ou
    `3×3 min T leve + trote`, dose pequena ≤25 min);
  - iniciante: 1 strides `EASY` ≤25 min, com estrutura executável,
    `qualityKind = null` e zero `QUALITY` (ADR 0069 preservado; `R-PRESC-04`
    intacta).
- Ela é a **última sessão intensa** da preparação, preferencialmente na janela
  **7–10 dias antes** (5K/10K) ou **10–14 dias antes** (meia/maratona). Se a
  janela preferencial não tiver dia seguro ou agenda, pode ocupar outro dia
  seguro antes da prova, com fallback nomeado em copy, mas **nunca** nas 48 h
  finais (D-2 e D-1, ver §2.3), na véspera, no dia da prova ou depois dele.
- `QUALITY` longa/normal continua proibida no corte e na semana civil da prova
  (`R-PLAN-10`). A micro-dose mantém estrutura executável e nunca vira zero
  estímulo silencioso; no iniciante sem dia seguro de 20–25 min, a omissão é
  honesta e explicada em copy (ADR 0069).
- O corte de 10/14 dias, a janela preferencial 7–10/10–14 dias e a dose máxima
  de 25 min são convenção conservadora de produto (`LIMITED`), não consenso
  científico; Bosquet e Mujika sustentam apenas o princípio geral de taper.

### 2.3 Definição explícita: ativação 24–48 h vs shakeout fácil

- **Ativação (proibida):** qualquer sessão nas 48 h finais antes da prova
  (dias `targetDate − 2` e `targetDate − 1` no fuso do perfil) que busque
  estímulo de intensidade ou neuromuscular para a prova — `QUALITY` de qualquer
  tipo (inclusive micro-dose `STRIDES_ONLY`), strides, subidas, pace de prova,
  tiros ou qualquer sessão estruturada/forte. Não há exceção nessa janela.
- **Shakeout (permitido apenas na véspera):** no dia anterior à prova
  (`targetDate − 1`), é permitido **no máximo 1 `EASY` de até 20 min**, rodagem
  leve sem estrutura, sem alvo de pace/FC específico e sem caráter de qualidade,
  apenas para soltar as pernas (decisão do usuário 0 em 19/12/2026: teto de
  20 min). Se a disponibilidade não permitir o mínimo executável, o dia fica
  sem sessão. O shakeout não conta como `QUALITY`, não tem `qualityKind` nem
  estrutura e não altera `qualityCount`.
- **Dia da prova:** nenhuma sessão de treino; `TodayDecision` de competição
  (ADR 0030 §3.3).
- **Distinção:** ativação é estímulo forte/estruturado nas 48 h finais;
  shakeout é rodagem fácil curta ≤20 min na véspera, sem estrutura. A frase
  "sem sessão de ativação 24–48 h" (ADR 0030 §2) permanece verdadeira nessa
  definição — ela não proibia o shakeout fácil.

### 2.4 Governança e precedência

- `SPORTS_SCIENCE.md` é a fonte única das regras de treinamento. Este ADR e a
  emenda do ADR 0030 alinham a documentação a ela; onde ADR 0030 §2/§3.4/§6/§8,
  ADR 0043 §3.3 ou ADR 0069 conflitarem com este ADR, prevalece este ADR
  (interpretado por `SPORTS_SCIENCE.md`).
- O código do `WeeklyPlanGenerator` e do `PlanReplanner` não mudou na T-23
  (documental). A T-26 (19/12/2026) implementou este ADR no gerador
  (`weekly-plan-v17`: `longCandidateDays` sem `LONG` na semana civil/corte,
  micro-dose na janela 7–10/10–14 com fallback nomeado, véspera só shakeout
  `EASY` ≤20 min, strides do iniciante fora das 48 h finais) e no `PlanReplanner`
  (rejeita `LONG` no corte/semana, ativação nas 48 h e sessão que não seja
  shakeout na véspera), com testes e sem regenerar goldens.
- Sem migração de schema ou dependência nova.

## 3. Alternativas avaliadas

| Alternativa | Por que não |
|---|---|
| Manter o ADR 0030 §8 e rebaixar `SPORTS_SCIENCE.md` | Contraria a decisão do usuário 0 de que `SPORTS_SCIENCE.md` é a fonte única; o achado F-02 pedia hierarquizar as fontes, não inverter a verdade. |
| Permitir `LONG` curto na semana da prova | Mantém a inversão de taper observada (semana da prova maior que a semana anterior) e o risco de longão perto da prova sem base de evidência para um corte por distância. |
| Proibir qualquer sessão na véspera | Descarta o shakeout fácil de 20 min já executado no caso auditado; a decisão do usuário 0 foi permitir `EASY` ≤20 min, não descanso obrigatório. |
| Permitir micro-dose/ativação nas 48 h finais | Confunde micro-dose (última sessão intensa, preferencialmente 7–14 dias antes) com ativação proibida; a janela 24–48 h não tem evidência que sustente estímulo forte nesse prazo. |
| Fixar teto de shakeout em 25–30 min | Acima do escolhido pelo usuário 0 (20 min) e sem justificativa fisiológica; 20 min é o piso executável de `EASY` no produto. |

## 4. Evidência e força

- `EV-BOSQUET-2007` e `EV-MUJIKA-2003` sustentam o princípio geral de taper
  (reduzir volume, manter intensidade/frequência), não os cortes de 10/14 dias,
  a janela 7–10/10–14 nem o teto de 20 min do shakeout.
- Os números e a definição de ativação/shakeout são **convenção conservadora de
  produto (`LIMITED`)**, registrada em `R-PLAN-05 v2` e `R-PLAN-10`.
- Nenhum `evidenceId` novo é criado. O shakeout `EASY` ≤20 min é prática de
  produto de baixo custo fisiológico e foi aceito explicitamente pelo usuário 0.

## 5. Consequências

- `SPORTS_SCIENCE.md` §8.6, §8.8 e §14 (`R-PLAN-05 v2` e `R-PLAN-10`) passam a
  dizer a mesma coisa que este ADR: sem `LONG` na semana civil da prova nem no
  corte; micro-dose ≤25 min como última sessão intensa; ativação 24–48 h
  proibida; shakeout `EASY` ≤20 min somente na véspera.
- ADR 0030 fica marcado com revogação parcial: o filtro de `LONG` do §8
  (`date < race.targetDate.minusDays(1)`) é substituído pela proibição ampla, e
  §2/§3.4/§6 ganham a leitura da micro-dose como exceção expressa dentro do
  corte/semana, fora das 48 h finais.
- A T-26 implementou no gerador: exclusão de `LONG` na semana civil/corte,
  preferência de janela da micro-dose (7–10/10–14) com fallback nomeado em copy
  e véspera com shakeout `EASY` ≤20 min (ou descanso sem agenda), com testes
  nomeados; o `PlanReplanner` ganhou as mesmas guardas para movimentos/sessões
  futuras. Nenhum golden mudou de valor (`G-TAPER-01` mantém 65/45, 75, 220).
- Sem mudança de schema, migração ou dependência.

## 6. Critérios de verificação documental

- `grep` por `sem LONG`/`semana da prova` em `SPORTS_SCIENCE.md`, ADR 0030
  emendado e este ADR sem contradição entre as três fontes.
- `python3 tools/check_docs.py` verde (links e consistência global).
- Leitura manual de §8.6, §8.8 e §14 de `SPORTS_SCIENCE.md` e de §2/§3.4/§6/§8
  do ADR 0030 com as emendas.
