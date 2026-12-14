# PROMPT — Implantação Fase A: Começo sem vestível (ADR 0087)

Você é o engenheiro de implantação do MeuCoach, com acesso total ao projeto em `/home/rafaellima/Projects/meucoach`.
Sua tarefa é implementar a **Fase A do ADR 0087** (piloto manual, sem migração Room). Leia este prompt inteiro antes de tocar em qualquer arquivo.

## 0. Contexto e estado de partida

- Commit de referência da análise: `788d6344`; o adendo auditado é `a95ec8bf`. **Não há HEAD esperado fixo**: rode `git status`, `git log --oneline -5` e `git show --stat HEAD` primeiro e declare o HEAD real. No início desta sessão o HEAD era `93bea329`, com `docs/AUDITORIA_IMPORT_GENERICO_CELULAR.md` e `docs/PROMPT_NOVA_SESSAO_FASE_A.md` ainda untracked; commits após `788d6344` eram docs-only + tooling de dev, sem símbolo de treino.
- Nenhum dado real de saúde no repo, nos prompts ou nos logs. Não rode comandos destrutivos (`reset --hard`, `clean -fd`, `fallbackToDestructiveMigration` é proibido no código).
- Regras do projeto: `AGENTS.md` (stack, arquitetura, ciência, design, testes, estilo). Em especial: `core:model`/`core:domain` são Kotlin/JVM puro; UI não calcula regra; toda recomendação cita regra/evidência/confiança; TDD; `./gradlew check` + `spotlessCheck` verdes antes de concluir.

## 1. Leitura obrigatória (nesta ordem)

1. `docs/adr/0087-start-to-run-no-wearable.md` — o contrato (exceção §3, Começo, `R-PLAN-14`, guards, fatiamento Fase A→B).
2. `docs/ANALISE_INICIANTE_SEM_VESTIVEL.md` v1.2 — desenho reconciliado (§8.2 escada recomputada, §8.3 regras, §8.7 copy, §9 fatias, §10 piloto, §11 riscos, §4.2 adendo de import genérico).
3. `docs/REAUDITORIA_AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md` — onde a auditoria errou (M-9 refutado, M-5/M-7 rebaixados, B-1 com 3 correções) e o que ninguém viu (§6: `R-COLD-01`, `TaperBaselineResolver` sob `strongMinutes=0`, `QualityGate` cold-start, export/reset, `ExerciseSession`).
4. `docs/SPORTS_SCIENCE.md` §3 (política `LIMITED`), §9.4 (IMC só copy), §14 (`R-START-01`, `R-PLAN-14`, `R-PLAN-03`, `R-EVID-01` — ainda **não** emendados: emendar faz parte da Fase A).
5. ADRs 0024/0028/0031/0038/0039/0041/0042/0048/0072/0085 + `docs/AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md` (só se precisar do detalhe de um achado).

## 2. Passo 0 — Aceite do ADR (não pule)

O ADR 0087 está **proposto, não aceito**. Antes de qualquer código:

1. Apresente ao usuário (Rafael, usuário 0) os 5 pontos de aceite: (a) exceção explícita `LIMITED` ao §3; (b) formatura aos 25 min contínuos + ponte 25→45; (c) Fase A sem migração Room (opt-in Começo em DataStore); (d) prova no Começo só como data-alvo; (e) triagem + calor→caminhada + critério de parada do piloto.
2. Pergunte explicitamente: aceitar, ajustar ou recusar — e o canal de distribuição do piloto (mesmo debug keystore versionado fora do repo vs APK assinado com chave do projeto).
3. Só prossiga para o código com aceite explícito. Se houver ajuste, edite o ADR + `docs/DECISIONS.md` primeiro.

### 2.1 Decisões fechadas no Passo 0 (14/12/2026)

- **Persistência:** `androidx.datastore:datastore-preferences` para o opt-in/estágio/semana/triagem; sem Room v29.
- **Triagem:** texto PAR-Q+ adaptado de 4 perguntas aprovado; positivo **informa e recomenda avaliação, sem bloquear** o opt-in; resposta/acknowledgment persistem com data e versão; reset limpa; pode ser refeita.
- **Calor:** só **self-report `HOT`** no check-in troca corrida por caminhada no Começo; previsão apenas pré-preenche.
- **Distribuição:** APK debug/release publicado em Google Drive, sempre com o **mesmo keystore** guardado fora do repo; instalar por cima preserva dados.
- **Copy de elapsed (A-09):** incluída na Fase A no detalhe da atividade (`movingTimeSec == null` ⇒ "tempo total"; pace elapsed não é rotulado como pace de corrida).
- **Piloto:** objetivo 25 min contínuos; parada = lesão que impeça treinar ≥7 dias ou exija avaliação, dor no peito/tontura/falta de ar anormal, ou zero sessões na semana 2; sucesso ≥8/12.

## 3. Escopo da Fase A (e só ela)

- **A1 — Entrada:** pergunta funcional no onboarding ("consegue correr 20 min seguidos conversando?") + opt-in Começo persistido em **DataStore Preferences (sem migração Room)**; triagem curta com instrumento nomeado e texto aprovado, conduta informativa e resposta persistida (texto aprovado pelo usuário).
- **A2 — Plano:** templates walk-run na `SessionLibrary` (escada v1.1 §8.2) + gerador/caminho Começo dedicado; exceção de mínimo 15 min **só** no caminho Começo; `BlockKind.WALK` (ou semântica equivalente) + briefing + fit escada→disponibilidade com testes; `R-PER-02` emendada (Começo sem strides/intro).
- **A3 — Dia e conclusão:** prescrição/briefing/card do Começo sem pace/FC inventados; conclusão manual com copy corrigida ("conta para a sequência e para a carga estimada pelo esforço; não entra em volume, carga medida ou zonas"); `RpeChips` com âncoras verbais + alvo 48 dp; gate de calibração (sem TT antes da formatura); modo "sem relógio" em Tendências/revisão (empty states honestos); regra calor extremo → trocar corrida por caminhada no Começo **só com self-report `HOT`**; copy de "tempo total" no detalhe quando `movingTimeSec == null`.
- **A4 — Guards:** `trainingStage`/opt-in Começo em `PlanUpgrade`/`UpgradeWeekOnOpening`, `PlanReplanner` (inclui caminho `NO_PLAN` → `WorkoutRecommender`, que hoje devolveria corrida contínua), `CycleOverview`; bump `weekly-plan-v15` (+ `daily-prescription` se briefing/alvos mudarem); `trainingStage` no fingerprint `planning-v1`/canonical (ADR 0031); regressão dedicada do usuário 0 (perfil intermediário com dados não muda).
- **A5 — Ciência/docs:** emendar `SPORTS_SCIENCE.md` §3 (exceção) + §14 (regras) com justificativa; atualizar `PRODUCT.md`, `ARCHITECTURE.md`, `TESTING.md`, `ROADMAP.md`, `PROGRESS.md`, `DECISIONS.md` (0087 aceito).
- **A6 — Distribuição do piloto:** definir e documentar o canal (keystore/APK) + protocolo de 4 semanas com critério de parada (O-11) antes de instalar no aparelho do irmão.

**Fora da Fase A (não implemente):** `GUIDED`/FGS/TTS/`runningSec`/Room v29/projeção GUIDED (Fase B), GPS/BLE/`ExerciseSession`, `painScale`/`talkTest` como campos novos, qualquer promessa de prevenção de lesão ou prazo de 5K, social/ranking/streaks, musculação/nutrição.

## 4. Como implementar (TDD, fatias pequenas)

- Uma fatia por vez (A1→A6), cada uma: teste que falha → código → teste verde → `assembleDebug` → `check`/`spotlessCheck` → atualizar `PROGRESS.md`.
- Testes exigidos: domínio (escada, encaixe na disponibilidade, repetição/avanço/formatura, proibição qualidade/longão/strides, tempo-only, guards das 3 superfícies + `NO_PLAN`, calor→caminhada); UI (onboarding, card, briefing, conclusão, revisão, Tendências vazias, TalkBack, dark/light, 48 dp); goldens `G-START-01`; regressão user 0.
- `core:domain` ≥ 85% de linhas (Kover); sem dado real no CI; sem TODO crítico escondido.
- Conflitos conhecidos para tratar no desenho (não ignorar): `R-COLD-01` × Começo, `QualityGate` cold-start elegível, `TaperBaselineResolver`/`MesoCycle` sob `strongMinutes=0`, `session_executions` em voo no reset/`DataEpochStore`, `CoachFactPack`/`ForbiddenVocabulary` na revisão semanal.

## Notas ao executor (reforços, sem mudar o escopo)

1. `BlockKind.WALK` não existe (`WORK`/`RECOVERY`/`STRIDES`/`RACE_PACE` em `WorkoutStructure.kt:4-9`). Criar o kind ou a semântica equivalente mexe em `WorkoutStructureJson`, briefing/steps e goldens; cobrir `fittedTo` walk-run com testes.
2. `trainingStage` não existe (grep vazio, F-08). Definir chave DataStore, default e export/delete/reset; decidir onde mora a invalidação (`DataEpochStore`? `session_executions` em voo?) em A1/A4.
3. Precedências: fixar a ordem do gate de qualidade do Começo vs `R-COLD-01`, `TaperBaselineResolver`/`MesoCycle` sob `strongMinutes=0` e `CoachFactPack`/`ForbiddenVocabulary` antes de codar os guards.
4. Triagem: colar o texto aprovado no ADR antes de codar; definir onde a resposta persiste e qual gate barra o Começo se positivo (O-8).
5. Calor→caminhada: definir o threshold operacional (qual classe de `HeatSignal`? só sessões Começo?) sem inventar número; hoje `HeatPolicy` é +3% pace/override esteira (ADR 0080).
6. Distribuição: vale o aviso do ADR §2.7 (assinatura diferente impede update com dados); proibido instalar no aparelho do irmão antes do protocolo de 4 semanas + critério O-11 assinados.
7. Testes/docs: manter `core:domain` ≥85% (parser FIT fora da Fase A); definir a morada de `G-START-01`; ao aceitar o 0087 bumpar versão/data de `docs/DECISIONS.md`, não só a linha; leitura inclui os ADRs citados em 0087 §Relacionados (`0026`/`0050`/`0045`/`0067` além dos listados no §1).

## 5. Entregas e DoD

- Código Fase A + testes verdes + `spotlessCheck`/`check` verdes + `koverVerify` onde aplicável + lint sem erros + docs atualizadas + `PROGRESS.md`/`ROADMAP.md` atualizados + nenhum dado real no diff.
- Ao final: resuma o que mudou, o que ficou pendente (Fase B) e o próximo passo (piloto). Não inicie a Fase B sem o aprendizado do piloto.
