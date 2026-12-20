# Prompt para a próxima sessão — T-41 (decisão de produto/ADR sobre IMC e contexto de massa)

Cole o bloco abaixo no início da próxima sessão.

---

Leia `AGENTS.md`, `docs/PROGRESS.md` (sessões T-40, T-39, T-38 e T-37),
`docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md` (T-41),
`docs/adr/0087-start-to-run-no-wearable.md` (M-11 "IMC não é gate", §2.6/§2.7 e notas T-36/T-38/T-40),
`docs/adr/0090-initial-dose-and-post-start-bridge-without-weight.md` (§1/§2.1),
`docs/adr/0091-pain-tolerance-safety-signal.md` (§2.8 — fora de escopo de peso/IMC)
e `docs/SPORTS_SCIENCE.md` (§3, §4.1, §9.4, §13, §14).

Repositório: `/home/rafaellima/Projects/meucoach`, branch `dev`, HEAD = commit da T-40
(confira com `git log --oneline -3`). Room v30, motores
`weekly-plan-v20` / `daily-prescription-v13`, 4794 `@Test`.
A T-40 implementou `R-START-02` (dor/tolerância) conforme o ADR 0091 aceito;
as tarefas de código do P0 (T-37 dose inicial, T-38 ponte, T-40 dor) estão concluídas.

Execute SOMENTE a tarefa T-41 — "Decisão de produto/ADR sobre IMC e contexto de massa"
(P1-1, portão de decisão — **não é tarefa de código**), conforme
`docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md` (T-41).

Decisão em aberto (portão do usuário 0 — apresente as opções via ferramenta de decisão antes de registrar):
- **Manter o ADR 0087 sem diferenciação por IMC (recomendado):** "IMC não é gate" (M-11) segue
  vigente; nenhum código passa a usar IMC/BSA/peso em dose, roteamento, pace, FC, zonas ou calor.
  As correções de P0 já atacam o risco real (dose inicial por experiência/histórico, dor/tolerância,
  e futuramente baixo impacto opcional em T-42) sem usar massa corporal; a evidência é observacional,
  específica por lesão e não sustenta gate. Registrar explicitamente que nenhum código usará
  IMC/BSA/peso em decisão; P1-2 (baixo impacto, T-42) e P1-3 genéricos (calor, T-43) podem seguir
  sem contexto de massa.
- **Emendar o ADR 0087 para permitir contexto de massa com limites escritos:** só vale com ADR
  próprio/nova emenda aceita explicitamente, especificando no mínimo: `BodyMassContext` com `null`
  ausente (ausência nunca penaliza nem muda nada); escopo limitado por escrito (ex.: apenas sugestão
  de dose inicial em novato com IMC ≥30 + calor — nunca pace/FC/zonas/carga por kg/BSA fino);
  bump avaliado de `PlanningFingerprint`/`DailyPrescriptionHash`; força `LIMITED` citando apenas
  evidências existentes (nenhum `EV-*`/DOI inventado); testes do que muda e do que não muda
  (60 vs 100 kg: zonas/pace/FC idênticos, diferença só onde o ADR permitir); revisão antiestigma/UX e
  privacidade. Mesmo emendando, **não implementar código nesta sessão**: especificar a implementação
  numa tarefa separada (T-41b, condicional).

Faz (somente decisão/docs/ADR — nenhum `.kt`, teste, schema, fixture ou motor):
1. Apresentar a decisão ao usuário 0 via ferramenta de decisão (manter vs emendar,
   com a recomendação de manter), aguardar o aceite explícito e registrar a decisão em
   `docs/DECISIONS.md` (revisão nova + linha/decisão menor correspondente).
2. Se **manter**: nota de reafirmação no ADR 0087 (M-11 segue vigente) e alinhamento de
   `SPORTS_SCIENCE.md` (§9.4 e §4.1: IMC não é gate; peso/altura apenas descritivos, fora de
   prescrição/calibração; cross-training de baixo impacto e progressão por IMC seguem não
   implementados/planejados em T-42/T-43), `DATA_MODEL.md` se aplicável, `PLANO_ACAO`
   (status T-41 concluída; T-42 liberada para começar após P0) e `PROGRESS.md` (sessão T-41).
3. Se **emendar**: criar ADR novo (próximo número livre em `docs/adr/` — confirmar no início da
   sessão) ou emenda datada ao ADR 0087 com os limites da §2 acima, atualizar
   `SPORTS_SCIENCE.md` (§9.4/§4.1), `DATA_MODEL.md`/`PRIVACY` se aplicável, `DECISIONS.md`,
   `PLANO_ACAO` (T-41 concluída como decisão; T-41b de implementação especificada e pendente)
   e `PROGRESS.md` (sessão T-41) — sem escrever código de produção ou testes de comportamento.
4. Atualizar o cabeçalho/versão dos docs tocados seguindo o padrão das sessões anteriores
   (nova revisão no topo, anterior como "Versão anterior"); `ROADMAP.md` só se a decisão alterar o roadmap.

Não faz:
- Não tocar em nenhum `.kt` de produção ou teste, schema/migração (Room v30 vigente), fixtures,
  goldens ou versões de motor (`weekly-plan-v20`/`daily-prescription-v13` intactos).
- Não implementar `BodyMassContext`, gate por IMC, dose por kg, ajuste de pace/FC/zonas por peso,
  "carga articular por kg", prescrição de emagrecimento/dieta/musculação ou meta de kcal.
- Não antecipar T-42 (baixo impacto), T-43 (calor), T-44 (lesão prévia), T-45 (`BodyMeasurement`/
  `WeightRecord`) nem T-46 (kcal) — nem mesmo parcialmente.
- Não mexer no drift pré-existente dos screenshots do Hoje (71→73, T-32) nem regenerar screenshots/goldens.
- Não mexer em `fixtures/private`, `docs/private` ou `_audit_backup`; não commitar dados reais de
  saúde; não commitar (faça só se o usuário pedir explicitamente na sessão).

Verificação obrigatória:
- `python3 tools/check_docs.py` verde (Room v30, weekly-plan-v20, 4794 `@Test` — total inalterado,
  pois é sessão somente docs/ADR).
- `git diff --stat` mostra somente docs/ADR (`DECISIONS`, `SPORTS_SCIENCE`, ADR 0087 e/ou ADR novo,
  `PLANO_ACAO`, `PROGRESS`, e `DATA_MODEL` só se a decisão o exigir); nenhum `.kt`/teste/schema/fixture.
- `grep -w` de `weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass` em
  `core/domain/src/main` continua vazio.
- `./gradlew` não executado por ser sessão docs-only (nenhuma classe/teste/schema alterado);
  revisão manual dos trechos alterados.

Ao final: atualizar `docs/PROGRESS.md` (e `PLANO_ACAO`/`ROADMAP` se aplicável), resumir a decisão
registrada, as verificações e o próximo passo (T-42 — alternativa opcional de baixo impacto,
ADR 0092, somente após a decisão da T-41; ou T-41b se a emenda for aceita).
