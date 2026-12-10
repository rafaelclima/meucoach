# HANDOFF — IA local L5 (privacidade/polimento)

**Estado:** L4.1 fechado (20/20, 0 número inventado) e **L5 fechado em
10/12/2026 sem acessibilidade**. APK com `-PcoachLocalRouting=true` validado no
S24U com Gemma 4 E2B genérico + switch: APPLY 15,6 s, ANALYSIS 9,8 s e
FREE_ANSWER 5,5 s no GPU, selo “No aparelho · Gemma 4 E2B” e
`chat_turns.transport=local/model=gemma4-e2b-it`; FREE_ANSWER sem rede em 10,1 s.
O 1B continua o default e o E2B é escolha explícita. RNF-01 reavaliado (runtime
arm64 20,43 MB; CPU-only 17,01 MB; R8 reduziu o APK mas crashou no JNI do LiteRT
e foi revertido). **Acessibilidade adiada por decisão do usuário 0.** Na L5.1
(10/12/2026) a flag virou **default on**: modelo instalado + switch → local
primeiro; sem modelo → proxy/determinístico; `-PcoachLocalRouting=false` é kill
switch. Commits de referência: `ede68bf1`/`2a4cb4d3` (L4.1),
`c5a0d88a` (L5 parcial), `92ca74d6` (pós-L5) + os desta sessão (branch `dev`).
**Aparelho:** S24U; Gemma 3 1B (default) e Gemma 4 E2B genérico instalados.
**Próxima fatia:** acessibilidade (TalkBack/200% e goldens), que exige novo aval;
o roteamento local por padrão foi decidido e implementado na L5.1.

---

## 1. O que está pronto (não refazer)

- **`core:coach-contract`** (JVM puro): `CoachSystemPrompts` (EXPLAIN, REVIEW, REPLAN,
  FREE_ANSWER, RUN_ANALYSIS, APPLY_WORKOUT, `localAnalysisFormat(mode)`, `LOCAL_REPAIR`),
  `VERSION = 2`, `CoachResponseSchemas.chat()/review()/analysis(mode, factIds)` e
  `localAnalysis(mode, factIds)`. Proxy compila a mesma pasta; app depende do módulo;
  `VERSION` entra no `inputsHash`. Fingerprint cobre prompts/schemas locais.
- **L4.1 — projeção local plana:** o modelo on-device escreve `factUsed` (string única),
  `title`, `body`, três campos fixos (`oQueFoiBem`/`oQueObservar`/`comoAplicar` em
  ANALYSIS; `comoExecutar`/`oQueObservar`/`seApertar` em APPLY) e `suggestedAction`.
  `CoachLocalAnalysisAdapter` recoloca as `sections` canônicas e `factsUsed:[id]` antes
  de `HttpCoachApi.parse`; o array `factsUsed` legado ainda é aceito. O schema local
  não usa `sections`. Parser, validador e motor **inalterados** (ADR 0078).
- **Reparo e pace:** o transporte faz um segundo passe com `LOCAL_REPAIR` quando o
  primeiro vem com campo vazio, JSON inválido, pace fora de `allowedPaces` ou pace por
  extenso, no mesmo deadline de 120 s. Vírgula decimal de pace (`6,15`) e pace por
  extenso (`6 minutos`, `quilômetro`/`quilómetro`) são normalizados **só** quando o
  valor exato está nos fatos; nunca há invenção/arredondamento. Falha nativa do sampler
  ganha retry com seed 43 (primeira tentativa seed 42).
- **L5 parcial — escolha e procedência:** a tela “Dados e serviços → Coach offline”
  lista **Gemma 3 1B** (584 MB, Termos do Gemma; conversa/explicação/revisão) e
  **Gemma 4 E2B** (2,6 GB, Apache-2.0; análise estruturada/APPLY em aparelhos com
  10 GB+ de RAM), com tamanho, licença, status e apagar por modelo. O Perfil agora
  aponta “Dados, clima e Coach offline”/“Gerenciar dados e serviços”. `CoachProvenance`
  é carimbado pelo `RoutingCoachApi` (`local`/`proxy` + modelo local), propagado pelo
  validador e gravado em `chat_turns.transport/model`; os cards e o histórico mostram
  “No aparelho · <modelo>”/“Na nuvem”. `docs/PRIVACY.md` documenta os fluxos e o
  Data Safety. TalkBack/200% **não** foram tocados (decisão do usuário 0).
- **L5 final — roteamento local medido (10/12/2026):** APK debug com
  `-PcoachLocalRouting=true` e token, instalado por cima do app (dados/modelos
  preservados); E2B genérico + switch. APPLY 15,6 s, ANALYSIS 9,8 s e
  FREE_ANSWER 5,5 s no GPU, com `transport=local`, `model=gemma4-e2b-it` e selo
  “No aparelho · Gemma 4 E2B”; nenhum fallback para o proxy. FREE_ANSWER com
  Wi-Fi/dados off respondeu em 10,1 s. Bateria 100→100% (USB), 26,8→29,5 °C,
  `MemAvailable` 3,39→3,13 GB, sem OOM. O 1B continua default; o E2B é escolha
  explícita (`CoachModelCatalogTest`). RNF-01: runtime arm64 20,43 MB;
  CPU-only 17,01 MB; R8 reduziu o APK total mas crashou no JNI do LiteRT
  (`nativeCreateConversation`, `mid == null`) e foi revertido.
- **Pós-L5 — allow-list do `ASK_SESSION`:** `CoachSessionAnswer` agora deriva
  `allowedMinutes`/`allowedPercents`/`allowedCounts`/`allowedDistancesKm` dos
  valores tipados da sessão/prescrição, de `WorkoutStructure` (aquecimento,
  repetições, recuperação, soltura, total/restante) e do texto de
  título/rationale/estrutura que o motor renderiza. Datas não entram. O
  `CoachViewModel` passa essa allow-list ao mesmo validador; o validador e o
  motor/prescrição não mudaram. Regressão coberta em `CoachSessionAnswerTest`,
  `CoachFreeAnswerValidatorTest` e `CoachViewModelTest` (duas perguntas
  equivalentes, sem hash `|fallback|`).
  Com a flag de roteamento off, o `AppModule` usa `HttpCoachApi` direto (sem
  `RoutingCoachApi`); ele agora carimba `proxy` e lê o `model` do envelope
  upstream, para `chat_turns.transport/model` não ficarem vazios no caminho
  remoto. O badge e o desenho do L5 não mudaram.
- **LiteRT/L4:** `ResponseFormat.json`, payload compacto, temperature 0, repetition/
  no-repeat, `ThinkingConfig(enableThinking = false)`, modelo real no log, métricas
  TTFT/prefill/decode/contexto. A análise plana não usa parada antecipada: no S24U o
  cancelamento nativo corria com a conversa seguinte. `cancelProcess`/`close` após JSON
  completo não derrubam mais a resposta. Corrigido `Engine.close()` após `initialize()`
  falho.
- **Modelo:** Gemma 3 1B é o default; Gemma 4 E2B genérico
  (`gemma-4-E2B-it.litertlm`, 2.588.147.712 B, SHA-256 `181938…a63c`, Apache-2.0)
  é o único com `structuredAnalysis = true`. O arquivo `-gpu` do E2B falha no
  Adreno com `Cannot convert non-bitmap LogitMask to Bitmap`; use o genérico.
- **Roteamento:** ANALYSIS/APPLY locais exigem LARGE + `structuredAnalysis`;
  com 1B vão para o proxy. REVIEW no LARGE; REPLAN sempre remoto.
  Flag `-PcoachLocalRouting` **default on** desde a L5.1; `false` é kill switch.
- **Eval reutilizável:** `CoachF1dEvalSuite`/`CoachF2dEvalSuite` em `src/debug`
  com `CoachApi` injetado; testes JVM em `src/testDebug`; harness on-device
  `LiteRtEvalActivity` (opt-in por extra `run=true`). Relatórios em
  `filesDir/coach-eval/`. O resumo ganhou `structured` (20 cenários) e `gateScope`;
  o raw de fallback é capturado só em debug.
- **Gate medido no S24U (09/12/2026, E2B genérico no GPU, só R01–R10 + A01–A10):**
  F1d 10/10, F2d 10/10, **20/20 válidos, 0 fallback, 0 falha, 0 número inventado**;
  `structured.gate: true`; F1d 8,4–31,0 s (R08 com reparo), F2d 10,7–16,0 s; warmup
  4,6 s; `totalMs` 285,0 s; bateria 75→75%; 34,2→34,9 °C; 4,58→3,76 GB livres;
  sem OOM. As suítes sozinhas mostram `gate: false` porque cada recorte tem 10 linhas
  e o limiar histórico é 20 por suíte; o gate combinado é o critério.
- **Iterações preservadas no aparelho:** `l4-summary-flat-v1.json` (14/20, JNI antes do
  `factUsed` único), `l4-summary-flat-v2.json` (13/20, ainda JNI), e
  `l4-summary-structured-19of20.json` (R03 com `quilómetro`). A execução que travou no
  callback nativo exigiu reboot do S24U; dados do app e modelo foram preservados.

## 2. O que resta

1. **Acessibilidade:** TalkBack/200% e goldens de acessibilidade só com novo aval do
   usuário 0. O restante do L5 (privacidade, badge, export/delete, escolha de modelo,
   roteamento local com E2B) está entregue e medido.
2. **Default da flag (resolvido na L5.1):** `-PcoachLocalRouting` default on;
   modelo instalado + switch → local primeiro, sem modelo → proxy/determinístico.
   `false` é kill switch e o token continua opcional para o fallback de nuvem.
3. **RNF-01 (monitorar):** o desvio foi reavaliado e mantido: runtime arm64 20,43 MB,
   CPU-only 17,01 MB; R8 reduz o APK total mas exige keep rules e validação no aparelho.
   Reavaliar apenas com R8 validado, dynamic feature ou runtime menor.

## 3. Comandos

```bash
# host
./gradlew :core:coach-contract:test
./gradlew :app:testDebugUnitTest --tests '*LiteRtCoachApiTest*'
./gradlew check --no-parallel
./gradlew spotlessCheck
./gradlew :app:assembleDebug -PcoachLocalRouting=true   # APK de validação
./gradlew :app:assembleRelease

# aparelho (S24U conectado)
adb install -r app/build/outputs/apk/debug/app-debug.apk
# app normal (validação L5): Dados → Coach offline → Gemma 4 E2B + switch;
# conferir o selo “No aparelho · Gemma 4 E2B” e chat_turns.transport/model.
adb shell am start -W -n com.meucoach.app/com.meucoach.app.coach.probe.LiteRtEvalActivity \
  --ez run true
# só estruturado (R01..R10 + A01..A10):
adb shell am start -W -n com.meucoach.app/com.meucoach.app.coach.probe.LiteRtEvalActivity \
  --ez run true --es only 'R01,R02,R03,R04,R05,R06,R07,R08,R09,R10,A01,A02,A03,A04,A05,A06,A07,A08,A09,A10'
adb exec-out run-as com.meucoach.app cat files/coach-eval/l4-summary.json
```

O E2B é selecionado pelo harness (`FileCoachModelStore.selectModel`); o app normal
continua no 1B. “Apagar modelo” remove só o modelo escolhido; “Apagar tudo” remove
todos os modelos. O harness restaura o default ao final do eval. O eval estruturado leva ~4 min no
GPU; se o app travar no warmup nativo após muitos erros, force-stop costuma resolver;
reboot só com autorização do usuário 0.

## 4. Regras duras

- `core:model`/`core:domain` puros; motor e validador inalterados (ADR 0078).
- Local só narra; nunca decide carga, pace ou plano. `factUsed`/`factsUsed` é a porteira.
- Sem payload em log; só transporte/modelo/backend/latência/chars/validade/métricas.
- Sem dados reais de saúde em teste, log, eval ou relatório.
- Sem `fallbackToDestructiveMigration`; migrações aditivas e testadas.
- Modelo nunca no APK; download explícito e apagável; sem inferência em background.
- Flag default on desde a L5.1 (modelo + switch → local); `-PcoachLocalRouting=false`
  é o kill switch e o token continua opcional para o fallback de nuvem.
- **Não fazer nada de acessibilidade sem novo aval do usuário 0**; o L5 de
  privacidade/polimento segue o PRD e o aval da sessão.
- RNF-01: desvio reavaliado e mantido; não comprimir libs nativas nem ligar R8 sem
  keep rules e validação no aparelho.
- Context7 antes de API nova do LiteRT-LM; S24U é a autoridade de benchmark.

## 5. Definition of Done da próxima sessão (L5)

- [x] L5 parcial: escolha de modelo (1B/E2B), “Dados e serviços”, badge de
      procedência, `docs/PRIVACY.md` e export/delete por modelo.
- [x] Correção pós-L5 da allow-list do `ASK_SESSION` (estrutura/rationale no
      domínio; validador e motor intactos; testes de domínio, validador e fluxo).
- [x] Repetir as duas perguntas do `ASK_SESSION` no S24U com o APK novo:
      8/1/9 min e 6 × 20 s aceitos, `transport=proxy`, `model=deepseek-flash`.
- [x] Decisão registrada sobre o default do E2B (1B continua o default; E2B é
      escolha explícita no picker; `CoachModelCatalogTest` fixa).
- [x] APK de validação com `-PcoachLocalRouting=true` medido no S24U (E2B + switch);
      a L5.1 (10/12/2026) tornou o default on (modelo + switch → local;
      `-PcoachLocalRouting=false` é kill switch).
- [ ] Acessibilidade (TalkBack/200%) só com novo aval do usuário 0.
- [x] RNF-01: release/R8 e CPU-only avaliados; delta arm64 20,43 MB (CPU-only 17,01 MB),
      desvio reavaliado e mantido; R8 revertido após crash no JNI do LiteRT.
- [x] `check`, `spotlessCheck`, `koverVerify`, `assembleDebug`/`assembleRelease` verdes;
      release sem dependência de debug.
- [x] Docs atualizados (`PROGRESS.md`, `ROADMAP.md`, `PRD_IA_LOCAL.md` §10/L5,
      ADR 0084, `ARCHITECTURE.md`, `TESTING.md`, este handoff).
- [x] Nenhum dado real no diff; nenhum TODO crítico escondido.

## 6. Prompt para a próxima sessão

> Você é o engenheiro do MeuCoach (Android nativo, Kotlin, local-first). Continue a IA
> local depois do L5 final (branch `dev`; handoff em `docs/HANDOFF_IA_LOCAL_L5.md`).
> Leia, nesta ordem: `AGENTS.md`, `docs/HANDOFF_IA_LOCAL_L5.md`, `docs/PROGRESS.md`
> (sessão L5 final de 10/12/2026), `docs/PRD_IA_LOCAL.md` §6.3/6.4/6.5/8/10/11,
> `docs/adr/0084-ia-local-coach.md` e `docs/adr/0078-coach-read-only-data-and-open-voice.md`,
> `app/.../ui/data/coach/{CoachOfflineScreen,CoachOfflineViewModel}.kt`,
> `app/.../coach/{CoachModelCatalog,FileCoachModelStore}.kt`,
> `app/.../ui/coach/CoachProvenanceBadge.kt`, `docs/PRIVACY.md` e o harness
> `LiteRtEvalActivity`.
>
> Estado: L4.1 fechou 20/20 com 0 número inventado; o L5 final validou no S24U o
> APK com `-PcoachLocalRouting=true` e Gemma 4 E2B genérico + switch (APPLY 15,6 s,
> ANALYSIS 9,8 s, FREE_ANSWER 5,5 s no GPU; selo “No aparelho · Gemma 4 E2B”;
> `chat_turns.transport=local/model=gemma4-e2b-it`; FREE_ANSWER sem rede em 10,1 s).
> O 1B continua o default e o E2B é escolha explícita; RNF-01 foi reavaliado
> (runtime arm64 20,43 MB; CPU-only 17,01 MB; R8 crashou no JNI e foi revertido).
> A flag é default on desde a L5.1 (modelo + switch → local; `false` é kill
> switch). **Não trate acessibilidade (TalkBack/200%) sem novo aval do usuário 0.**
>
> Tarefa: só acessibilidade quando o usuário 0 autorizar (TalkBack/200% e goldens da
> tela Coach offline, dos estados de download e do selo). O roteamento local por
> padrão já foi decidido e implementado na L5.1. Não refaça picker, badge, eval
> estruturado nem a allow-list; não use dados reais, não commite modelo/payload,
> não baixe a cobertura e não altere o validador/motor. Feche com
> `check --no-parallel`, `spotlessCheck`, `koverVerify`,
> `assembleDebug`/`assembleRelease`, validação registrada no aparelho e commits
> Conventional Commits. Atualize `PROGRESS.md`, `ROADMAP.md`, `PRD_IA_LOCAL.md`,
> ADR 0084 e este handoff.
