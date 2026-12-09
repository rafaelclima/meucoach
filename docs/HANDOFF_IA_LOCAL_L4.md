# HANDOFF — IA local L4 (análise estruturada no aparelho)

**Estado:** **L4 implementado e medido em 09/12/2026.** `core:coach-contract` compartilhado,
schema com `factsUsed` enum, E2B genérico no GPU, eval 30+30 no S24U (F1d 23/30, F2d 22/30,
0 número inventado, sem timeout/OOM). **Ressalva:** estruturado puro 5/20; a flag continua
default off e só o E2B (`structuredAnalysis`) pode tentar ANALYSIS/APPLY local.
**Próxima fatia:** L5 — privacidade, badge, consentimento/licença, export/delete e polimento;
antes dele, repetir o eval só de ANALYSIS+APPLY e melhorar a taxa estruturada.
**Data:** 09/12/2026.

---

## 1. O que já está pronto (não refazer)

- **L1:** `CoachRuntimeTier`, `CoachDeviceCapability`, `CoachTierPolicy` (puro, `core:data`),
  `RoutingCoachApi` (`local → proxy → determinístico`; REPLAN sempre remoto; REVIEW/ANALYSIS/APPLY
  só no LARGE), `DeviceCoachCapabilitySource` no app.
- **L3:**
  - `litertlm-android 0.20.1` + `uses-native-library` opcional; `LiteRtLocalEngine` (GPU→CPU,
    uma conversa por vez, `Flow<Message>`) e `LiteRtCoachApi` (mesmo JSON do proxy,
    `ResponseFormat.json`, timeout 30 s/120 s, falha nativa → `IOException`).
  - `CoachModelStore`/`FileCoachModelStore`, download `WorkManager` foreground (Wi-Fi, `Range`,
    SHA-256, espaço ×1,5, `filesDir`), tela Dados → Coach offline, apagar, switch.
  - Room v27 aditiva: `transport`/`model` nullable em `chat_turns`.
  - `RoutingCoachApi` ligado ao LiteRT; flag `-PcoachLocalRouting` **default off**.
- **Gate S24U:** GPU; warmup 6,85–7,32 s; chat 3,32–5,30 s (3/3 válido); explicação 3,87–6,15 s
  (2/3 válida; uma inventou “20 min” e o validador barrou → fallback); sem OOM; download/SHA/delete
  e fallback determinístico validados.
- **Probe debug-only:** `app/src/debug/.../LiteRtProbeActivity.kt`; JSON em
  `filesDir/coach-local-probe.json`; usar como molde para medir o L4.

## 2. Limites conhecidos que o L4 precisa resolver

1. **Contexto do modelo:** o `gemma3-1b-it-int4.litertlm` tem contexto curto (família 1.280 KV).
   A análise de ~1.500 tokens de entrada + 1.200 de saída pode não couber. Medir `tokenCount` e
   decidir: reduzir pacotes, limitar saída ou trocar para um `.litertlm` de 4k no LARGE (com
   benchmark S24U e ADR).
2. **Prompt de análise ainda mora no app** (`CoachLocalPrompts`). O L4 deve criar o módulo JVM
   puro `core:coach-contract` com prompts + `VERSION` + schemas, e fazer o proxy e o app usarem
   a mesma fonte (sem drift).
3. **Qualidade:** no probe, uma explicação citou “20 min” fora do pacote e foi barrada. O eval dos
   30 cenários deve medir válidos, fallbacks e números fora dos fatos; o critério é **0 número
   inventado** passando.
4. **APK/RNF-01:** delta arm64 de 20,4 MB (runtime oficial exige `libLiteRt.so` + GPU). Reavaliar
   release/R8 ou CPU-only; não baixar o gate sem decisão registrada.
5. **Flag:** continua default off até o eval. O APK de validação no S24U foi buildado com
   `-PcoachLocalRouting=true`; o modelo está instalado no aparelho.

## 3. Entregáveis do L4

- [x] `core:coach-contract` (Kotlin/JVM puro): `CoachSystemPrompts` (EXPLAIN, REVIEW, REPLAN,
  FREE_ANSWER, RUN_ANALYSIS, APPLY_WORKOUT), `VERSION`, `CoachResponseSchemas.chat()`,
  `.analysis(mode, factIds)`, `.review()`; teste de hash/versão estável.
- [x] Proxy (`infra/coach-proxy`) passa a depender do módulo, sem mudar comportamento.
- [x] App usa os mesmos prompts/schemas e inclui `VERSION` no `inputsHash` quando aplicável.
- [x] `LiteRtCoachApi`/`CoachLocalPrompts` usam `ResponseFormat.json` com `sections` 3–4 e
  `factsUsed` enum dos IDs do turno; `APPLY`/`ANALYSIS` no LARGE.
- [x] `CoachF1dEvalTest`/`CoachF2dEvalTest` (30 cenários) com injeção do `CoachApi` local,
  opt-in por env/arquivo, nunca no CI.
- [x] Medir: válidos, fallbacks, inválidos, números fora dos fatos, TTFT, total, tok/s, memória,
  bateria. Tabela DeepSeek × Gemma 3 1B (× E2B só se benchmark S24U confirmar).
- [x] Gate L4 literal (30 cenários): **23/30 e 22/30 válidos, 0 número inventado**, timeout 120 s, sem OOM. Estruturado puro: 5/20; flag default off.
- [x] Docs: `PROGRESS.md`, `ROADMAP.md`, `PRD_IA_LOCAL.md` §10/L4, ADR 0084, `ARCHITECTURE.md`.

## 4. Arquivos-chave

- `core/data/src/main/kotlin/com/meucoach/core/data/coach/RoutingCoachApi.kt`
- `app/src/main/kotlin/com/meucoach/app/coach/litert/LiteRtCoachApi.kt`
- `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLocalPrompts.kt`
- `app/src/main/kotlin/com/meucoach/app/coach/litert/LiteRtLocalEngine.kt`
- `core/domain/src/main/kotlin/com/meucoach/core/domain/coach/CoachResponseValidator.kt`
- `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachRunAnalysisFlow.kt`
- `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachApplyWorkoutFlow.kt`
- `infra/coach-proxy/src/main/kotlin/.../Main.kt` (prompts atuais)
- `docs/PRD_IA_LOCAL.md` §6.4/§10 L4; `docs/adr/0084-ia-local-coach.md`
- Testes de eval existentes: `CoachF1dEvalTest`, `CoachF2dEvalTest`

## 5. Comandos

```bash
./gradlew :core:coach-contract:test
./gradlew :app:testDebugUnitTest --tests '*CoachRunAnalysis*'
./gradlew check --no-parallel
./gradlew spotlessCheck
./gradlew :app:assembleDebug -PcoachLocalRouting=true
./gradlew :app:assembleRelease
```

Aparelho (S24U conectado): `adb devices -l`; instalar com
`./gradlew :app:assembleDebug -PcoachLocalRouting=true` + `adb install -r ...`.
Modelo instalado: `files/coach/models/gemma3-1b-it-int4/` (584.417.280 B, SHA-256
`1325ae…98be`). Probe: `adb shell am start -n
com.meucoach.app/com.meucoach.app.coach.probe.LiteRtProbeActivity`.

## 6. Regras que não mudam

- `core:model`/`core:domain` puros; motor e validador inalterados (ADR 0078).
- Local só narra; nunca decide carga/pace/plano. `factsUsed` é a porteira.
- Sem payload em log; só transporte/modelo/latência/chars/validade.
- Sem dados reais de saúde no repo/teste/eval/CI.
- Sem `fallbackToDestructiveMigration`; migrações aditivas e testadas.
- Modelo nunca no APK; download explícito e apagável.
- Sem inferência em background; uma por vez; cancelar ao sair.
- Flag default off até o eval; decisão de ligar por padrão é separada.
- APK/RNF-01: qualquer mudança de dependência/runtime exige justificativa e medição no S24U.

## 7. Prompt curto para a próxima sessão

> Você é o engenheiro do MeuCoach. Continue a IA local na fatia **L4** (análise estruturada no
> aparelho). Leia `AGENTS.md`, `docs/HANDOFF_IA_LOCAL_L4.md`, `docs/PRD_IA_LOCAL.md` §6.4/§10 L4,
> `docs/adr/0084-ia-local-coach.md` e os arquivos-chave listados no handoff. Entregue
> `core:coach-contract` (prompts/schemas/VERSION), faça proxy e app usarem a mesma fonte,
> implemente `ResponseFormat.json` com `sections`/`factsUsed` no `LiteRtCoachApi`, rode o eval
> dos 30 cenários com injeção do `CoachApi` local e prove o gate: ≥20/30 válidos, **0 número
> inventado**, timeout 120 s, sem OOM. Não mexa no motor/validador, não commite dados reais, não
> ligue a flag por padrão. Feche com `check`, `spotlessCheck`, `assembleRelease` e medição no
> S24U; atualize `PROGRESS.md`/`ROADMAP.md`/PRD/ADR.
