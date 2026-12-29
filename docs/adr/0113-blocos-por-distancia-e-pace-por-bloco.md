# ADR 0113 — Blocos por distância e pace por bloco (V2 dos Passos do treino)

**Status:** Proposto em 29/12/2026 — decisões D1–D3 aprovadas pelo usuário 0 nesta
sessão (guiado por tempo estimado; distância só em race-pace/PEAK; primer/strides
fora do recorte). Implementação por fatias (§5) após o aceite formal deste texto;
nenhum código antes dele.
**Data:** 2026-12-29
**Escopo proposto (se aceito):** `WorkoutBlock` por distância **exclusivo** em
race-pace/PEAK, pace numérico por bloco no briefing derivado só do limiar
calibrado, e guiado por tempo estimado no planejamento. Sem GPS, sem primer, sem
novo `QualityKind`, sem mudança de volume semanal/`QualityGate`/taper.
**Emendas explícitas:**
- `docs/adr/0047-*.md` §2.1 — `WorkoutBlock` deixa de ser só-duração: passa a
  carregar **distância exclusiva ou duração**, com estimativa de segundos por
  repetição gravada no planejamento (`workEstSec`). O invariante "a estrutura
  não carrega pace" permanece para o alvo exibido (recalculado na prescrição do
  dia); a estimativa é snapshot de planejamento para caber no `totalMin`
- `docs/adr/0065-*.md` — o alvo de pace deixa de ser único por sessão no
  briefing: passa a existir pace **por bloco**, derivado pelos mesmos
  multiplicadores de zona e pelo mesmo mapa kind→zona do ADR 0065 (sem
  calibração = RPE, pace `null`, como hoje)
- `docs/adr/0100-sessao-guiada-persistente.md` §2.3/§2.4 — **sem emenda de
  comportamento**: o guiado continua sem GPS e com virada por tempo; bloco por
  distância entra pela duração estimada já calculada (`plannedSeconds`), com
  copy declarando a estimativa. `distanceM` medido segue `null`
**Relacionados:** ADR 0047 (estrutura executável), ADR 0065 (precedência de
alvos), ADR 0100 (guiado sem GPS), ADR 0101 (distância ausente ≠ 0),
`docs/SPORTS_SCIENCE.md` §5.2/§8.4 (zonas e matriz duração × distância).

---

## 1. Contexto

A V1 dos Passos do treino (Fatias 1–4) entregou os cards por etapa no briefing
sobre o modelo atual por **duração** (`workSec`), com intensidade verbal. O
usuário 0 aceitou o formato em 29/12/2026. A referência visual que motivou a V1
mostrava passos **por distância com faixa de pace por etapa** (800 m entre
4:07–4:17/km; aquecimento entre 4:57–5:27/km) — paces incompatíveis com o
perfil documentado do usuário 0 (5 km ≈ 31 min): são de um corredor de
5 km ≈ 21–23 min. Conclusão registrada na análise: o formato visual vale, os
números copiados não — todo pace da V2 nasce de
`PaceZoneCalculator × limiar calibrado` do próprio atleta.

Hoje o domínio não sustenta o formato:

- `WorkoutBlock` carrega só `workSec/recoverySec/recoveryKind/target/note`
  (`WorkoutStructure.kt`); a estrutura executável "não carrega pace" e o alvo
  numérico é **único por sessão** em `PrescriptionTargets`
- os templates PEAK já nasceram como distância na intenção do produto
  (5×1 km, 3×2 km, 2×3 km, 2×5 km), mas o código converte para segundos na
  geração (`PeakShape`/`peakShape` em `SessionLibrary.kt`, com o comentário
  explícito de que o bloco carrega segundos, não metros, e o teto de 45 min)
- a matriz vigente (`SPORTS_SCIENCE.md`) é duração-primária para intervalado
  (I = 3–5 min/rep), contínua (T) e fartlek/subidas/strides (RPE, ADR 0065);
  distância é primária em race-pace — e o guiado (ADR 0100) vira bloco por
  **tempo**, sem GPS, com `distanceM` medido sempre `null`

## 2. Decisão (proposta)

### 2.1 Modelo: distância exclusiva ou duração, com estimativa de planejamento

`WorkoutBlock` ganha:

- `workDistanceM: Int?` (metros > 0) — exatamente um de `workSec` /
  `workDistanceM` presente (nunca os dois, nunca nenhum);
- `workEstSec: Int?` — segundos estimados por repetição **no planejamento**
  (distância ÷ pace-alvo da zona, centro da faixa), obrigatório quando há
  distância e proibido sem ela. É snapshot: serve para `plannedSeconds`,
  `fittedTo` e para o guiado (§2.4), não é o alvo exibido ao atleta.

`plannedSeconds` de bloco por distância = `repetitions × (workEstSec +
recoverySec)`, contando a recuperação após cada repetição **inclusive a
última** (contrato atual, intocado). O invariante
`plannedSeconds ≤ totalMin` continua valendo na construção.

`fittedTo` para bloco por distância reduz **repetições** pelo ciclo estimado;
nunca corta metros de uma repetição em silêncio. Se nem uma repetição inteira
cabe no orçamento, o comportamento é o mesmo dos casos hoje impossíveis:
exceção determinística (`require`), e o chamador degrada a sessão pelo fluxo
existente — nunca entrega 1 km virando 600 m sem registro.

Persistência: `WorkoutStructureJson` sobe para **v2** com as duas chaves novas;
JSON v1 (só `workSec`) decodifica idêntico; v2 com distância sem estimativa
decodifica como estrutura `null` (nunca parcial — padrão honesto já vigente).

### 2.2 Matriz distância × duração (o que ganha distância)

| Template/kind | Primário | Pace por bloco |
|---|---|---|
| `INTERVALS` (target `I`) | duração 3–5 min/rep (como hoje) | faixa I quando calibrado |
| `CONTINUOUS` (target `T`) | duração (como hoje) | faixa T quando calibrado |
| `RACE_PACE`/PEAK (target `GOAL_*`) | **distância** (5×1000, 3×2000, 2×3000, 2×5000 por `ruleClass`) | pace previsto da prova (valor único, rotulado "previsão") |
| `FARTLEK`/`HILLS`/`STRIDES_ONLY` | duração/RPE (ADR 0065) | nenhum (verbal/RPE) |
| `STRIDES` (bloco em sessão fácil) | duração (como hoje) | nenhum |
| Aquecimento/Desaquecimento | duração (como hoje) | faixa E quando calibrado |
| `RECOVERY` (bloco fácil) | duração (como hoje) | faixa E quando calibrado |
| `WALK` | duração (como hoje) | nenhum |

Templates por distância **só são emitidos com limiar presente** no
planejamento (`profile.thresholdPace != null`, a mesma condição que hoje
liga o pace nos alvos). Sem limiar, PEAK permanece no formato atual por
duração (`PeakShape`) — sem estimativa inventada, sem regressão.

Recuperação: mecanismo atual intocado (`recoveryKind` explícito; trote leve
por omissão, caminhada só com `WALK` explícito — nunca inferida da `note`).

### 2.3 Pace por bloco: um único lugar de cálculo, na prescrição do dia

`PrescriptionTargets` ganha a resolução por bloco, calculada **na prescrição do
dia** a partir do `thresholdPace` daquele dia (snapshot persistido nos alvos,
como o pace único de hoje):

- `blockPaces` alinhado aos `blocks` da estrutura (`PaceTarget?` por índice;
  `null` = sem pace, RPE/verbal): `WORK` pela zona do seu `target`
  (`I`→I, `T`→T, `E`→E via `PaceZoneCalculator`), `RACE_PACE` pelo pace
  previsto (faixa degenerada `fast = slow = previsão`, exibida como valor
  único rotulado), demais kinds `null`;
- `warmupPace`/`cooldownPace`: faixa E quando calibrado (a mesma dos alvos
  easy de hoje);
- multiplicadores fixos de `PaceZoneCalculator.kt:33-49` (E 1,25–1,40×,
  M 1,10–1,15×, T 1,00–1,03×, I 0,92–0,95×, R 0,85–0,90×) — trocar
  multiplicador exige evidência própria, como hoje;
- calor: o ajuste de +3% continua aplicado **uma vez** na resolução dos alvos
  (`withHeat` propaga o mesmo fator para os paces por bloco), nunca de novo
  por bloco;
- esteira: nenhum fator de conversão rua↔esteira novo (`R-PLAN-08` segue
  mandando); o pace exibido é o mesmo dos alvos de hoje;
- sem limiar: todos `null` e a sessão degrada para RPE/verbal, exatamente
  como o pace único degrada hoje. Meta de prova mais rápida que a previsão
  em >5% continua sem virar alvo (`G-PER-06` intacto).

O domínio do briefing traduz isso para texto: o descritor ganha a linha de
metadado pronta (`"1 km · ritmo 5:30/km (previsão)"`, `"3 min · 5:35–5:46/km"`)
— a UI nunca formata pace nem escolhe zona.

### 2.4 Guiado: tempo estimado declarado, sem GPS (ADR 0100 intacto)

Bloco por distância no player vira pelo tempo: `timedSteps()` já usa
`plannedSeconds` (= estimativa pelo `workEstSec`), então a máquina de estados
não muda. O rótulo do passo por distância declara a estimativa
(`"Faça 5 × 1 km no ritmo atual de 5 km (tempo estimado)"` no guiado;
`"guie-se pela distância do relógio/esteira"` na copy do player). Nenhum cue
de distância/pace ao vivo, nenhum GPS, `distanceM` medido segue `null` —
o ADR 0100 não é emendado, só exercitado por um tipo novo de passo.

Avanco manual por toque e degradação para timer total ficam fora: se a
validação em aparelho mostrar que a estimativa atrasa/adianta demais os
turnos, é fatia própria com decisão própria.

### 2.5 Primer/strides: fora do recorte (decisão aprovada)

Nenhum bloco primer dentro da qualidade nesta ADR. Strides seguem como
template próprio (fácil/micro-dose), como hoje. Aquecimento continua
10 min (qualidade) em zona E — nunca mais rápido que o bloco principal
pelos próprios multiplicadores (E ≥ 1,25× limiar > I ≤ 0,95×).

## 3. Gates

1. **V1 compreendida — ✓ cumprido:** Fatias 1–4 entregues e aceitas pelo
   usuário 0 em 29/12/2026 (validação registrada em `docs/PROGRESS.md`).
2. **Calibração — condição de código + confirmação pessoal:** a implementação
   só emite distância/pace com `thresholdPace` presente (tiers do
   `CalibrationCalculator`, frescor de 56 dias). A fatia de templates (§5-F3)
   só começa com a confirmação do usuário 0 de que o perfil está calibrado
   no app (Saúde); sem isso, PEAK permanece por duração, sem prejuízo.
3. **Guiado — ✓ decidido nesta ADR (§2.4):** tempo estimado declarado,
   validação em esteira sem GPS na fatia do player (§5-F5).

## 4. Anti-escopo

- Novo `QualityKind`; converter fartlek/subidas/strides para pace (seguem
  RPE 8, ADR 0065); primer dentro da qualidade (§2.5)
- GPS, pace/FC/distância ao vivo no guiado; fator de conversão esteira
- Mudar volume semanal, `QualityGate`, taper ou distribuição 80/20
- Usar meta de prova como alvo quando >5% mais rápida que a previsão
  (`G-PER-06`); `BEGINNER` continua sem `QUALITY` estruturada (`R-PRESC-04`)

## 5. Fatias de implementação (após aceite formal)

- **F1 — schema/domínio:** `workDistanceM`/`workEstSec` exclusivos,
  `plannedSeconds`/`fittedTo` por estimativa, JSON v2 + compat v1,
  `describeBlock`/`stepDescriptors` por distância. Testes de invariante e codec.
- **F2 — pace por bloco nos alvos:** `blockPaces`/`warmupPace`/`cooldownPace`
  em `PrescriptionTargets` (+ codec dos alvos), propagação no `withHeat`,
  goldens de zona/pace para perfil lento (5 km ≈ 31 min) e rápido.
- **F3 — templates PEAK por distância:** `peakShape` por distância só com
  limiar (fallback time-based sem ele), estimativa pelo pace previsto no
  planejamento; integração com `fittedTo` do plano semanal e do dia.
- **F4 — briefing/UI:** descritor com distância + linha de metadado de pace,
  TalkBack estendida ("…1 quilômetro, ritmo 5:30 por quilômetro…"), total de
  distância no resumo só quando computável de todos os blocos de corrida;
  goldens PEAK dark/light/200%.
- **F5 — guiado:** rótulo de tempo estimado nos passos por distância, copy do
  player, teste de sessão PEAK guiada e validação em aparelho (esteira, sem GPS).

**Aceite/testes exigidos em todas:** goldens `PaceZoneCalculator` por perfil;
invariantes `plannedSeconds ≤ totalMin` com estimativa, aquecimento/desq. em E
e mais lentos que o bloco principal, JSON v1 idêntico e v2 sem estimativa →
`null`; `fittedTo` nunca corta metros de uma repetição; sem limiar → RPE +
templates por duração; `BEGINNER` sem `QUALITY` inalterado.

## 6. Consequências e riscos

- A estimativa do planejamento pode envelhecer se a calibração mudar até o
  dia: o pace **exibido** é recalculado na prescrição do dia (§2.3); só a
  virada do guiado usa a estimativa antiga — por isso a copy a declara.
- Falsa precisão: pace de zona é faixa; o único valor único é o pace previsto
  de prova, sempre rotulado como previsão.
- Esteira é a modalidade majoritária do usuário 0: sem fator novo, a leitura
  da distância é do equipamento do usuário; o app nunca afirma ter medido.

## 7. Referências

- `core/domain/.../prescription/WorkoutStructure.kt` (`WorkoutBlock`,
  `plannedSeconds`, `fittedTo`, `steps`/`timedSteps`/`stepDescriptors`)
- `core/domain/.../prescription/PrescriptionTargets.kt` (resolução por kind);
  `core/domain/.../zones/PaceZoneCalculator.kt:17-61`
- `core/domain/.../prescription/SessionLibrary.kt` (`PeakShape`/`peakShape`)
- `docs/adr/0047-*.md` §2.1; `docs/adr/0065-*.md`; `docs/adr/0100-sessao-guiada-persistente.md`
- `docs/SPORTS_SCIENCE.md` §5.2 (multiplicadores), §8.4 (matriz duração × distância)
