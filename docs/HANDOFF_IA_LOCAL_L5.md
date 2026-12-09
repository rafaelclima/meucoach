# HANDOFF — IA local L5 (qualidade estruturada + privacidade)

**Estado:** L4 commitado e publicado (`615b7189` + `50c27fef`, branch `dev`).
**Aparelho:** S24U conectado; Gemma 3 1B (default) e Gemma 4 E2B genérico (eval) instalados.
**Próxima fatia:** subir a qualidade estruturada local antes de ligar a flag; depois L5.

---

## 1. O que está pronto (não refazer)

- **`core:coach-contract`** (JVM puro): `CoachSystemPrompts` (EXPLAIN, REVIEW, REPLAN,
  FREE_ANSWER, RUN_ANALYSIS, APPLY_WORKOUT, `LOCAL_ANALYSIS_FORMAT`), `VERSION = 1`,
  `CoachResponseSchemas.chat()/review()/analysis(mode, factIds)`. Proxy compila a mesma
  pasta; app depende do módulo; `VERSION` entra no `inputsHash`.
- **LiteRT/L4:** `ResponseFormat.json` com `factsUsed` enum + `sections` 3–4,
  payload compacto, temperature 0, seed 42, repetition/no-repeat, parada antecipada
  no JSON completo, `ThinkingConfig(enableThinking = false)`, modelo real no log,
  métricas TTFT/prefill/decode/contexto. Corrigido `Engine.close()` após
  `initialize()` falho.
- **Modelo:** Gemma 3 1B é o default; Gemma 4 E2B genérico
  (`gemma-4-E2B-it.litertlm`, 2.588.147.712 B, SHA-256 `181938…a63c`, Apache-2.0)
  é o único com `structuredAnalysis = true`. O arquivo `-gpu` do E2B falha no
  Adreno com `Cannot convert non-bitmap LogitMask to Bitmap`; use o genérico.
- **Roteamento:** ANALYSIS/APPLY locais exigem LARGE + `structuredAnalysis`;
  com 1B vão para o proxy. REVIEW no LARGE; REPLAN sempre remoto.
  Flag `-PcoachLocalRouting` continua **default off**.
- **Eval reutilizável:** `CoachF1dEvalSuite`/`CoachF2dEvalSuite` em `src/debug`
  com `CoachApi` injetado; testes JVM em `src/testDebug`; harness on-device
  `LiteRtEvalActivity` (opt-in por extra `run=true`). Relatórios em
  `filesDir/coach-eval/`.
- **Gate medido no S24U (3×, E2B genérico no GPU):** F1d 23/30 válidos, 4 fallback,
  3 inválidos; F2d 22/30, 0 fallback, 8 inválidos; **0 número inventado passando**;
  `l4-summary.json` com `gate: true`; máximos 19,5 s (análise) e 32,0 s (apply);
  sem OOM. **Ressalva:** estruturado puro 5/20 (ANALYSIS 3/10, APPLY 2/10).

## 2. O problema a resolver primeiro

As 11 falhas estruturadas são majoritariamente:
- seções com `heading`/`text` vazios (o parser do `HttpCoachApi` rejeita e cai no proxy);
- JSON malformado/duplicado no fim (APPLY);
- pace escrito como `6,15` em vez de `6:15/km` (o validador barra como decimal fora do pacote).

O validador e o motor **não podem ser alterados** (ADR 0078). A solução é no
transporte/prompt/schema e deve ser medida, não chutada.

Opções a avaliar, em ordem:
1. Schema local mais simples e determinístico (factsUsed primeiro; 3 seções;
   títulos fixos; sem chaves opcionais) e prompt com exemplo curto de formato.
2. Geração em dois passes: passe 1 escolhe `factsUsed`/`suggestedAction`;
   passe 2 gera título/corpo/seções com os fatos já citados; merge no
   `LiteRtCoachApi` e validação final no mesmo `CoachResponseValidator`.
3. Se o schema/serving não estabilizar, medir um modelo melhor no LARGE
   (benchmark S24U + ADR), sem tornar default antes do eval.

Meta sugerida antes de ligar a flag: **≥20/30 válidos no estruturado puro
(ANALYSIS+APPLY) e 0 número inventado passando**. O gate atual de 30 cenários
já foi cumprido; o próximo critério é a qualidade estruturada.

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
adb shell am start -n com.meucoach.app/com.meucoach.app.coach.probe.LiteRtEvalActivity \
  --ez run true
# só estruturado (R01..R10 + A01..A10):
adb shell am start -n com.meucoach.app/com.meucoach.app.coach.probe.LiteRtEvalActivity \
  --ez run true --es only 'R01,R02,R03,R04,R05,R06,R07,R08,R09,R10,A01,A02,A03,A04,A05,A06,A07,A08,A09,A10'
adb exec-out run-as com.meucoach.app cat files/coach-eval/l4-summary.json
```

O E2B é selecionado pelo harness (`FileCoachModelStore.selectModel`); o app normal
continua no 1B. “Apagar modelo” na tela de Dados apaga `coach/models` inteiro
(inclui o E2B): não usar antes do próximo eval.

## 4. Regras duras

- `core:model`/`core:domain` puros; motor e validador inalterados (ADR 0078).
- Local só narra; nunca decide carga, pace ou plano. `factsUsed` é a porteira.
- Sem payload em log; só transporte/modelo/backend/latência/chars/validade/métricas.
- Sem dados reais de saúde em teste, log, eval ou relatório.
- Sem `fallbackToDestructiveMigration`; migrações aditivas e testadas.
- Modelo nunca no APK; download explícito e apagável; sem inferência em background.
- Flag default off até o estruturado puro subir; decisão de default é separada.
- **Não fazer nada de acessibilidade nesta fase** (pedido do usuário 0).
- Context7 antes de API nova do LiteRT-LM; S24U é a autoridade de benchmark.

## 5. Definition of Done da próxima sessão

- [ ] Diagnóstico das 11 falhas estruturadas com medição no S24U (não no chute).
- [ ] Uma mudança de transporte/prompt/schema (ou dois passes) implementada com testes.
- [ ] Eval estruturado repetido: ≥20/30 válidos e 0 número inventado passando.
- [ ] `assembleDebug`/`assembleRelease`, `check`, `spotlessCheck`, `koverVerify`,
      detekt e lint verdes; release sem dependência de debug.
- [ ] Docs atualizados (`PROGRESS.md`, `ROADMAP.md`, `PRD_IA_LOCAL.md` §10/L5,
      ADR 0084, `ARCHITECTURE.md`, este handoff).
- [ ] Nenhum dado real no diff; nenhum TODO crítico escondido.

## 6. Prompt para a próxima sessão

> Você é o engenheiro do MeuCoach (Android nativo, Kotlin, local-first). Continue a IA
> local depois do L4, commitado e publicado em `615b7189` + `50c27fef` (branch `dev`).
> Leia, nesta ordem: `AGENTS.md`, `docs/HANDOFF_IA_LOCAL_L5.md`, `docs/PROGRESS.md`
> (sessão L4), `docs/PRD_IA_LOCAL.md` §6.3/6.4/6.5/10/11, `docs/adr/0084-ia-local-coach.md`,
> `core/coach-contract/src/main/kotlin/.../CoachSystemPrompts.kt`,
> `.../CoachResponseSchemas.kt`, `app/.../coach/litert/{CoachLocalPrompts,LiteRtCoachApi,LiteRtLocalEngine}.kt`,
> `app/src/debug/.../ui/coach/eval/{CoachF1dEvalSuite,CoachF2dEvalSuite}.kt` e o
> `LiteRtEvalActivity`. O S24U está conectado; o Gemma 3 1B é o default e o Gemma 4 E2B
> genérico está instalado para o eval. O gate literal do L4 passou (F1d 23/30, F2d 22/30,
> 0 número inventado, `gate: true`), mas o estruturado puro ficou 5/20 (ANALYSIS 3/10,
> APPLY 2/10): seções vazias, JSON malformado e pace com vírgula. O validador e o motor
> não podem mudar (ADR 0078). A flag `-PcoachLocalRouting` continua default off.
> Tarefa: diagnosticar e corrigir a qualidade estruturada no transporte/prompt/schema
> (schema mais simples com títulos fixos, exemplo de formato, ou geração em dois passes),
> com medição no S24U; meta ≥20/30 válidos no estruturado puro e 0 número inventado
> passando. Rode o eval só de ANALYSIS+APPLY, atualize os docs e só então avalie ligar a
> flag em um APK de validação. Não mexa em acessibilidade, não use dados reais, não
> commite modelo/payload, não baixe a cobertura e não altere o validador. Feche com
> `check`, `spotlessCheck`, `assembleRelease`, eval registrado no aparelho e commits
> Conventional Commits.
