# Prompt para nova sessão — Implementação da Fase A (Começo, ADR 0087)

Cole o texto entre as linhas `---INÍCIO---` e `---FIM---` em uma nova sessão do OpenCode.

---INÍCIO---

Você é o engenheiro de implementação do **MeuCoach**. Sua tarefa é implementar a
**Fase A do ADR 0087** (piloto manual "Começo" para iniciante sem vestível, sem
migração Room), **depois** do Passo 0 de aceite. Trabalhe em português nas
respostas e textos de UI; código em inglês, conforme o `AGENTS.md`.

## 0. Estado de partida (declare antes de codar)

- Rode `git status`, `git log --oneline -5` e `git show --stat HEAD`. Declare:
  (a) HEAD real, (b) se há arquivos não commitados — em especial
  `docs/AUDITORIA_IMPORT_GENERICO_CELULAR.md`, que pode estar untracked —
  (c) que os commits recentes são docs-only e nenhum símbolo de treino mudou.
- O commit de referência da análise é `788d6344`; o adendo auditado é `a95ec8bf`.
  Não confie em "HEAD esperado" de prompts antigos: use o HEAD real declarado.
- Nenhum dado real de saúde (nada de `fixtures/private/`), nenhum comando
  destrutivo (`reset --hard`, `clean -fd`), proibido `fallbackToDestructiveMigration`.
- Use sempre `./gradlew` (nunca Gradle global). JDK 17.

## 1. Leitura obrigatória (nesta ordem)

1. `AGENTS.md` — stack, arquitetura, ciência, design, testes, DoD (§9).
2. `docs/PROGRESS.md` (topo) e `docs/adr/0087-start-to-run-no-wearable.md` — o contrato.
3. `docs/PROMPT_IMPLANTACAO_FASE_A_COMECO.md` — escopo A1–A6, fora de escopo, DoD.
   Atenção: ele cita a análise como "v1.1" e um HEAD antigo; vale a **v1.2 atual**.
4. `docs/ANALISE_INICIANTE_SEM_VESTIVEL.md` v1.2 — §8.2 (escada recomputada),
   §8.3 (regras), §8.7 (copy), §9 (fatias), §10 (piloto), §11 (riscos).
5. `docs/AUDITORIA_IMPORT_GENERICO_CELULAR.md` — correções A-01, A-06, A-09 abaixo.
6. `docs/SPORTS_SCIENCE.md` §3 (política `LIMITED`), §9.4, §14; ADRs relacionados
   no ADR 0087 (0024, 0026, 0028, 0031, 0038, 0039, 0041, 0042, 0045, 0048, 0050,
   0067, 0072, 0085).

## 2. Passo 0 — BLOQUEANTE: aceite antes de qualquer código

O ADR 0087 está **proposto, não aceito** ("nenhum código antes do aceite"). Antes
de tocar em código, apresente ao usuário e pergunte explicitamente (use a
ferramenta de perguntas) sobre:

1. **Aceite do ADR 0087** nos 5 pontos: (a) exceção explícita `LIMITED` à política
   §3 para duração easy no Começo, nunca qualidade; (b) formatura aos 25 min
   contínuos + ponte 25→45; (c) Fase A sem migração Room (opt-in em DataStore);
   (d) prova no Começo só como data-alvo, sem macro; (e) triagem + calor→caminhada
   + critério de parada do piloto (O-11).
2. **Copy de elapsed no detalhe (auditoria A-09):** recomendo incluir já na Fase A,
   só copy no A3 — quando `movingTimeSec == null`, o detalhe declara "tempo total"
   e não exibe pace elapsed de walk-run como pace de corrida. Se o usuário recusar,
   registre o risco como aceito no protocolo do piloto. Não deixe implícito.
3. **Canal de distribuição do piloto (A6):** mesmo debug keystore versionado fora
   do repo ou APK assinado com chave do projeto. Sem isso, não instale nada no
   aparelho do irmão.
4. **Texto da triagem:** só codifique a pergunta depois do texto aprovado pelo usuário;
   defina onde a resposta persiste e qual gate barra o Começo se positivo (O-8).

Só prossiga com aceite explícito. Se houver ajuste, edite **primeiro** ADR 0087,
`docs/DECISIONS.md` e o prompt da Fase A (incl. corrigir as referências stale de
HEAD/versão apontadas em A-06) e só então code.

## 3. Escopo (resumo — o detalhe é o prompt da Fase A, §3)

- **A1 Entrada:** pergunta funcional no onboarding + opt-in Começo em DataStore
  (sem Room v29) + triagem com texto aprovado.
- **A2 Plano:** templates walk-run na `SessionLibrary` (escada v1.2 §8.2) + caminho
  Começo dedicado; exceção de mínimo 15 min só no Começo; `BlockKind.WALK` ou
  semântica equivalente + briefing + fit à disponibilidade com testes; `R-PER-02`
  emendada (sem strides/intro no Começo).
- **A3 Dia/conclusão:** prescrição/briefing/card sem pace/FC inventados; conclusão
  manual com copy corrigida; `RpeChips` com âncoras + alvo 48 dp; gate de
  calibração (sem TT antes da formatura); modo "sem relógio"; calor extremo →
  caminhada no Começo; copy de elapsed conforme decisão do Passo 0.
- **A4 Guards:** `trainingStage`/opt-in em `PlanUpgrade`, `PlanReplanner`
  (incl. `NO_PLAN`), `CycleOverview`; bumps de fingerprint conforme ADR §2.5;
  regressão do usuário 0 (intermediário com dados não muda).
- **A5 Ciência/docs:** emendar `SPORTS_SCIENCE` §3/§14; atualizar `PRODUCT`,
  `ARCHITECTURE`, `TESTING`, `ROADMAP`, `PROGRESS`, `DECISIONS` (0087 aceito).
- **A6 Distribuição/piloto:** canal + protocolo de 4 semanas com critério de
  parada assinados **antes** de instalar no aparelho.

**Correção A-01 (obrigatória no desenho):** a escada do Começo avança **só por
adesão** (sessões concluídas), nunca por minutos de volume. Arquivo importado
walk-run é elapsed (`durationMin = durationSec/60` em `strongMinutes`) e **não**
pode alimentar a progressão do Começo disfarçado de base forte; a mistura
elapsed × `runningSec` na mesma base é problema da Fase B e deve ficar registrada
como guarda/teste a especificar lá — não introduza na Fase A nenhum caminho que
some as duas unidades.

**Fora da Fase A (não implemente):** `GUIDED`/FGS/TTS/`runningSec`/Room v29/
projeção GUIDED e `R-PLAN-14` completa (Fase B, só após o piloto); GPS nativo,
BLE, leitura de `ExerciseSession` do Health Connect (F7/pós-piloto, R-15);
OAuth/backend por app; bulk ZIP; social, musculação, nutrição; qualquer promessa
de prevenção de lesão ou prazo de 5K.

## 4. Como implementar

- Fatias pequenas A1→A6, TDD: teste que falha → código mínimo → verde →
  `./gradlew :app:assembleDebug` da fatia → `./gradlew check` e
  `./gradlew spotlessCheck` → atualizar `docs/PROGRESS.md` na mesma fatia.
- Testes exigidos: domínio (escada, encaixe, repetição/avanço/formatura,
  proibição qualidade/longão/strides, guards das 3 superfícies + `NO_PLAN`),
  migração nenhuma na Fase A, UI (onboarding, card, briefing, conclusão,
  revisão/Tendências, vazios, TalkBack, dark/light, 48 dp), golden `G-START-01`,
  regressão usuário 0. `core:domain` ≥ 85% (Kover) onde aplicável.
- Conflitos a tratar no desenho, sem inventar número: precedência
  `R-COLD-01` × Começo, `QualityGate` cold-start, `TaperBaselineResolver`/
  `MesoCycle` sob `strongMinutes=0`, `session_executions` em voo no reset/
  `DataEpochStore`, limiar operacional de calor→caminhada (qual `HeatSignal`?),
  morada de `G-START-01`, chave/default/export/reset do opt-in em DataStore.
- Se qualquer decisão acima não estiver fechada no Passo 0, **pare e pergunte**
  ao usuário. Não invente threshold, regra ou copy científica.

## 5. DoD e relatório final

- Compila (`assembleDebug`), testes novos/existentes verdes, `spotlessCheck` e
  `check` verdes, `koverVerify` onde aplicável, lint sem erros, docs e
  `PROGRESS.md`/`ROADMAP.md` atualizados, nenhum dado real no diff, nenhum TODO
  crítico escondido.
- Ao final, resuma: o que mudou (por fatia A1–A6), testes rodados e resultados,
  o que ficou para a Fase B/piloto, e o próximo passo. **Não inicie a Fase B**
  nem o F7 sem o aprendizado do piloto e nova decisão explícita.

---FIM---
