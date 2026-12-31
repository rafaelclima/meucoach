# AGENTS.md — Instruções para agentes de IA

Este arquivo é a memória operacional do projeto. Leia antes de alterar código.

## 1. Contexto

**MeuCoach** é um app Android nativo de coach de corrida, local-first e baseado em evidências. O usuário 0 é o Rafael (iniciante/intermediário, 5k ≈ 31 min, Natal/RN). O produto importa FIT/TCX/GPX, calcula carga e prontidão, e prescreve o próximo treino com rationale auditável.

Leia primeiro:

1. `README.md`
2. `docs/PRODUCT.md`
3. `docs/ARCHITECTURE.md`
4. `docs/SPORTS_SCIENCE.md`
5. `docs/TESTING.md`
6. `docs/PROGRESS.md` (estado atual), `docs/ROADMAP.md` e os ADRs relevantes à tarefa.

## 2. Stack e comandos

- AGP 9.4.1, Gradle 9.8.2, Kotlin 2.4.21, KSP 2.3.12, JDK 17.
- compileSdk 37, targetSdk 36, minSdk 31 (Android 12+).
- Compose BOM 2026.09.00, Material 3, Hilt 2.60.1, Room 2.8.5.
- Sempre use o wrapper: `./gradlew`, nunca um Gradle global.
- Comandos:
  - `./gradlew :app:assembleDebug`
  - `./gradlew check`
  - `./gradlew spotlessApply`
  - `./gradlew koverVerify`
  - `./gradlew :core:domain:test`
  - `./install.sh` (instala no aparelho; pede o token do proxy do Coach a cada execução, vazio = sem nuvem; o proxy permanece como produção da rota DeepSeek do Coach Livre — ADR 0099 §3/§4; o texto do script será atualizado no CP-09; nunca pede chave DeepSeek)
  - `./install.sh --export-key/--import-key` (mesmo debug keystore entre as duas máquinas; `--keystore-info` confere o SHA-256)
- SDK local: `local.properties` (ignorado). Platform 37 e build-tools 37.0.0.

## 3. Regras de arquitetura

1. `core:model` e `core:domain` são **Kotlin/JVM puro**. Não importar `android.*`, Compose, Room, Hilt ou rede.
2. A UI não calcula regra de treino. Cálculo fica em use case/domain.
3. Features não dependem de features; dependem de `core`.
4. Toda entrada externa (FIT, TCX, GPX, CSV, Health Connect, Zepp futuro) é um **adapter** que produz o modelo canônico.
5. Toda recomendação de treino cita `ruleId`, `evidenceId` e `confidence`. Nada de números inventados. O **Coach Livre** (ADR 0097, aceito em 23/12/2026, modo local entregue em CL-00..CL-09; ADR 0099, aceito em 26/12/2026, modo nuvem a implementar) é conversa com o modelo local (LiteRT-LM) ou com a DeepSeek via proxy existente: conhecimento geral e contas são livres; número **pessoal** em prosa só pode vir de resultado de ferramenta na mesma conversa (trace “Dados usados”); divergência é reparada/suprimida, nunca exibida em silêncio. O motor determinístico continua sendo a única fonte de decisão/números de treino; o contrato antigo de `factsUsed`/allow-list (ADR 0078) vale só para o caminho legado (fora do Coach Livre; limpeza só com inventário e fatia próprios, CP-09 ou posterior).
6. O motor é **determinístico**. O LLM pode ser o modelo local (LiteRT-LM) ou a DeepSeek via proxy existente (ADR 0099; modo nuvem a implementar) e pode ler/analisar os dados locais por **15 ferramentas read-only** tipadas, com paginação/tetos e denylist (GPS/lat-lon, serial FIT/`deviceName`/`rawFilePath`, foto/path, peso/altura como base de cálculo, lixeira, snapshots internos); nunca decide carga, pace ou plano e não tem ferramenta de escrita. No modo nuvem, o proxy é DeepSeek-only, a chave fica só no servidor, modelo/tools/thinking/`max_tokens` são pinados no servidor, `reasoning_content` nunca é exibido/persistido/logado, há teto de custo por resposta (DP-20) e logs sempre estruturais sem payload. O modo LOCAL não envia nada do aparelho; o modo nuvem só sai do aparelho após opt-in explícito e versionado da primeira utilização (DP-16), com escolha/revogação voltando a LOCAL. Toda mudança de treino/perfil/check-in/conclusão passa pelo motor e por confirmação explícita, com diff e undo.
7. Dado ausente é `null`, nunca `0`. Ausência reduz confiança; não vira recuperação ruim.
8. Não adicionar dependência sem justificar (peso, licença, manutenção). Preferir bibliotecas AndroidX/Kotlin estáveis.
9. Não usar `fallbackToDestructiveMigration`.
10. Não usar dynamic color do Material You; a marca manda.

## 4. Privacidade e dados

- **Nunca** commitar dados de saúde reais (.fit/.tcx/.gpx/.csv pessoais, prints, exports).
- Dados reais ficam em `fixtures/private/` (gitignored) ou fora do repo.
- Fixtures commitadas: sanitizadas (posições inválidas, serial/IDs e nomes removidos) ou sintéticas.
- Não colar dados de saúde em issues, PRs, logs ou prompts.
- Backup Android desativado; export/delete explícitos.
- O Coach Livre (ADRs 0097/0099) tem dois modos: **LOCAL** (no aparelho, sem rede) e **NUVEM** (DeepSeek via `POST /api/v1/coach/livre/chat` no proxy existente, rota a implementar no CP-03; uso somente após o flip nomeado pós-CP-08 + aceite, com preferência default LOCAL até lá). Ambos leem os dados locais por ferramentas read-only tipadas com paginação/tetos e denylist (GPS/lat-lon, serial FIT/`deviceName`/`rawFilePath`, foto/path, peso/altura como base de cálculo, lixeira, snapshots internos). No modo nuvem saem do aparelho apenas conversa (`YOU`/`COACH`), a pergunta, o snapshot dinâmico **sem nome** (data/fuso/estágio; nome só via `get_profile` quando relevante) e resultados das 15 ferramentas read-only, depois de consentimento/ativação de nuvem explícito, versionado e in-app (DP-16; recusar/revogar mantém ou volta a LOCAL). A retenção no provedor é **desconhecida** (DP-18): o proxy é stateless e export/delete/reset removem só a cópia local; a premissa do usuário 0 cobre uso pessoal/single-tenant (DP-17) e qualquer distribuição exige reabrir a revisão legal/PRIVACY/Data Safety e autenticação real. O `COACH_PROXY_TOKEN` é segredo compartilhado de portador extraível do APK (risco aceito só no single-tenant; `DEEPSEEK_API_KEY` só no servidor; rotação = trocar env no Dokploy + rebuild/reinstalar o app com o token novo ou vazio = sem nuvem — DP-19), com teto de custo por resposta no proxy (DP-20) e logs sempre sem payload. O consentimento v4 legado não retorna; o critério de retirada de proxy/token por soak foi formalmente cessado em 26/12/2026 e `infra/coach-proxy` permanece produção (ADR 0099 §3); `COACH_LOCAL_ROUTING` não governa o novo roteamento e fica intocada até CP-09 (limpeza só com inventário/fatia próprios).
- Retenção local do Coach Livre (D-06): conversa nova fica local até o usuário apagar, com opt-in explícito na ativação; legado mantém TTL 90/180; `traceJson` guarda só ferramenta + contagem + bucket de período, nunca valores crus; export/delete/reset cobrem a cópia local (incluindo `CHAT`/`CHAT_SUMMARY`/proveniência); a cópia eventualmente retida/processada pela DeepSeek está fora do controle do app (DP-18).
- Sem analytics/ads no MVP.

## 5. Ciência e produto

- Fonte de verdade: `docs/SPORTS_SCIENCE.md`. Se o código divergir, atualize o doc **e** o código com justificativa.
- Não prescrever musculação, nutrição, emagrecimento ou diagnóstico. Exceção aprovada: o **Coach Livre** (ADRs 0097/0099, modo local ou nuvem) pode dar **educação genérica** sobre força, mobilidade, nutrição/hidratação, dor/lesão e recuperação ligadas à corrida, sem diagnóstico/tratamento/liberação médica nem prescrição personalizada (séries/kg/dieta/medicamento) — limites D-01/D-02 literais no prompt e no eval dos dois modos; no briefing, a copy educativa de hidratação estática e sem números do ADR 0029 continua.
- Força é rotina do usuário; o app só captura fadiga global no check-in e continua sem prescrever/avaliar/rastrear rotina de força (conversa educativa genérica pelo Coach Livre não é feature de musculação).
- Esteira é modalidade válida para qualidade/calor.
- Toda regra nova precisa de evidência e teste.
- Conservador por padrão: sem dados, não aumentar carga.

## 6. Design

- Fonte de verdade: `docs/DESIGN_SYSTEM.md` + `design/tokens/meucoach.tokens.json`.
- Dark-first, light completo. Lima `#D8FF3E` é o único accent de ação. Coral é fisiologia.
- Sem hex solto em telas; usar tokens do `core:designsystem`.
- Números tabulares, contraste AA, alvos de 48 dp, TalkBack.
- Não criar novos componentes sem antes verificar se existe no design system.
- Gráficos: uma pergunta por gráfico, eixos com unidade, sem pizza.

## 7. Testes

- TDD quando possível: escreva o teste que falha, depois o código.
- Todo bug corrigido ganha teste de regressão.
- `core:domain` ≥ 85% de linhas (Kover).
- Parser FIT ≥ 90% de branches + golden com fixtures reais sanitizadas.
- Rode `./gradlew check` e `./gradlew spotlessCheck` antes de concluir.
- Não usar dados reais no CI.
- Testes de UI: estados loading/empty/error, acessibilidade e temas.
- Se um teste for flaky, conserte ou remova com justificativa; não ignore.

## 8. Estilo de código

- Kotlin oficial, 4 espaços, max line 120, trailing comma.
- Nomes claros em inglês para código; textos de UI em pt-BR.
- Value classes para unidades (`Pace`, `Distance`).
- `data class` imutável; sem setters públicos.
- Funções puras no domínio; efeitos colaterais nas bordas.
- Evitar `!!`; usar `require`/`check` com mensagens claras.
- Sem comentários óbvios; comentar decisões e fórmulas.
- Sem KDoc em parâmetro individual dentro dos parênteses de função coberta pelo baseline do detekt (o ID da supressão inclui o texto; documente a função, não o param).
- Commits: Conventional Commits (`feat:`, `fix:`, `test:`, `docs:`, `chore:`).

## 9. Definition of Done

- [ ] Compila (`assembleDebug`).
- [ ] Testes novos e existentes verdes.
- [ ] `spotlessCheck` verde.
- [ ] `koverVerify` verde quando aplicável.
- [ ] Lint sem erros.
- [ ] Documentação atualizada (regra/dado/UX).
- [ ] `docs/PROGRESS.md` atualizado.
- [ ] Nenhum dado real no diff.
- [ ] Nenhum TODO crítico escondido.

## 10. Protocolo de sessão

1. Leia `docs/PROGRESS.md` e o roadmap.
2. Escolha **uma** tarefa pequena e verificável.
3. Se a tarefa mudar arquitetura/ciência, crie/atualize um ADR.
4. Implemente com testes.
5. Rode build/check.
6. Atualize `PROGRESS.md` e `ROADMAP.md`.
7. Resuma o que mudou, o que ficou pendente e o próximo passo.

## 11. Context7

Use o MCP **Context7** para documentação atual de bibliotecas (Compose, Room, Hilt, Health Connect, Ktor, Vico) antes de usar APIs novas. Não confie só na memória do modelo. Para versões, confira Google Maven/Maven Central.

## 11A. Escrita PT-BR (brazilian-humanizer)

A skill do projeto em `.opencode/skills/brazilian-humanizer/` (upstream MIT, commit `3621c28`) é a referência de estilo para auditar/reescrever textos PT-BR com cara de IA: resíduos de chatbot, calques do inglês, gerúndios vazios, vocabulário clichê, aquecimento e moral da história. Vale para copy de usuário, prompts do Coach e docs de produto — sempre subordinada ao ADR 0071 (voz sem culpa, um nome por conceito, lista negra de jargão) e à preservação de fatos/números/citações. O travessão (`—`) é convenção editorial e voz oral da casa: não purgar por esta skill.

## 11B. Skills Android/Compose adotadas

Vendorizadas em `.opencode/skills/` por sub-skill pinada (proveniência em `UPSTREAM.md` de cada uma, Apache-2.0): `litert-lm`, `edge-to-edge`, `testing-setup` (google/android/skills), `roborazzi` (takahirom/roborazzi, autor da lib), `kotlin-concurrency-and-flow`, `compose-performance` (+ dep `compose-state-and-effects`) (chrisbanes/skills). A dep `gradle-run` dessa coleção **não** é vendorizada: ela manda rodar Gradle só por um wrapper Python, em conflito com a guarda de memória abaixo — o entrypoint é sempre o `./gradlew` do projeto. São referência de implementação/revisão (LiteRT-LM do Coach Livre, insets, estratégia de testes/Roborazzi, concorrência/Flow e diagnóstico de recomposição/estabilidade), sempre subordinadas às regras deste arquivo: em conflito, prevalecem a guarda de memória (um build pesado por vez), os ADRs 0097/0099 (contrato pinado do Coach Livre) e os gates existentes (`check`, Kover, goldens).

## 12. O que NÃO fazer

- Não implementar social, backend, widgets ou Zepp antes da fase definida.
- Não trocar a stack sem ADR.
- Não usar LLM para decidir treino/carga/pace/plano nem criar ferramenta de escrita; o motor determinístico é a única autoridade, com confirmação/diff/undo.
- Não colocar `DEEPSEEK_API_KEY` no APK/`BuildConfig`/`install.sh`/build/repo/log/prompt; o app só conhece `COACH_PROXY_URL`/`COACH_PROXY_TOKEN`; nunca logar payload, token ou `reasoning_content`.
- Não tornar a nuvem default antes do flip nomeado posterior ao CP-08 + aceite explícito; o default é LOCAL até lá, e nenhuma chamada de nuvem sai do aparelho sem o consentimento DP-16.
- Não tratar a retenção no provedor como zero/TTL nem estender a waiver single-tenant para distribuição; publicar/distribuir exige revisão legal/PRIVACY/Data Safety e autenticação real (DP-17/DP-18).
- Não remover `infra/coach-proxy`, o legado ou `COACH_LOCAL_ROUTING` sem inventário e fatia próprios; o soak D-05/D-13 foi cessado em 26/12/2026 (ADR 0099 §3).
- Não "consertar" teste reduzindo cobertura ou removendo assert.
- Não commitar keystore, `.env`, `local.properties` ou dados de saúde.
- Não reescrever documentos inteiros sem necessidade; edite com precisão.
- Não adicionar features de musculação/nutrição/rastreamento de força ou dieta; a conversa educativa genérica do Coach Livre (ADR 0097) e a copy estática de hidratação do ADR 0029 não são features de prescrição/rastreamento.
