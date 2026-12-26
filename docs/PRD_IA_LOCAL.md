# PRD — IA Local no Aparelho (Coach offline)

**Versão:** 0.9 · **Data:** 26/12/2026 · **Status:** **L0 executado — Nano indisponível no S24U; LiteRT é o caminho.** L1, L3, L4 e L4.1 implementados
(roteamento/capability, LiteRT-LM, download + tela + Room v27, `core:coach-contract`, análise
estruturada, projeção plana e eval 30+30/20 no S24U). O estruturado puro (ANALYSIS+APPLY)
fechou **20/20, 0 número inventado**. O L5 parcial entregou escolha de modelo, “Dados e
serviços”, badge de procedência e privacidade; acessibilidade segue adiada por decisão do
usuário 0. **L5.1 (10/12/2026):** a flag virou default on — modelo instalado +
switch → local primeiro; sem modelo → proxy/determinístico. `-PcoachLocalRouting=false`
fica como kill switch e o token continua opcional para o fallback de nuvem. **ADR 0097 aceito
em 23/12/2026** — Coach Livre local-first com ferramentas read-only, default capaz condicionado
ao CL-01 e eval CL-09 encerrado em 25/12/2026; **modo local entregue em CL-00..CL-09**. **ADR 0099
aceito em 26/12/2026** — o local volta a ser opção/fallback ao lado do modo nuvem DeepSeek via
proxy existente (a implementar; default LOCAL até o flip nomeado pós-CP-08 + aceite; soak
D-05/D-13 cessado); ver §22.
**Auditoria:** `docs/archive/AUDITORIA_IA_LOCAL.md` — ledger de alegações (M/P/S/I), tensões,
experimentos de falsificação e critérios de veredito.
**Escopo:** `core:model`, `core:domain`, `core:data`, `core:coach-contract`, `app/coach`,
`app/ui/coach`, `app/ui/data`, `infra/coach-proxy` (prompts compartilhados) e o harness de eval.
**Relacionados:** ADR 0002 (local-first), ADR 0004 (motor determinístico),
ADR 0051 (proxy stateless), ADR 0073 (DeepSeek), ADR 0078 (leitura ampliada + `factsUsed`),
ADR 0081 (aplicar treino) e `docs/PRD_IA_COACH.md`.
**Decisão do usuário 0 (08/12/2026):** alvo é **qualquer Android moderno**; o objetivo é
oferecer IA local para não pagar token por usuário (e testar se é utilizável), começando
pelo **probe do Gemini Nano/AICore no S24 Ultra**.

---

## 0. TL;DR

Existem três caminhos de IA local, e eles não são intercambiáveis:

| Caminho | O que é | Download | Portabilidade | Papel no produto |
|---|---|---|---|---|
| **A. ML Kit GenAI / Gemini Nano** | Modelo do sistema via AICore | **0 GB** | baixa (lista de aparelhos) | **Tier 1 grátis**, se o probe aprovar |
| **B. LiteRT-LM + `.litertlm`** | Runtime oficial do Google, Kotlin/Maven | 1–3 GB | alta | **Tier 2/3 portátil** (caminho principal) |
| **C. llama.cpp + GGUF** | Runtime MIT, qualquer GGUF | 0,5–2 GB | máxima | Condicional: só para modelo pt-BR nativo |

**Correção arquitetural:** IA local **não entra** na lista `UpstreamProvider` do proxy. Ela
roda dentro do app e vira um **transporte** de `CoachApi`, com roteamento
`local → proxy → determinístico`.

**Ordem de execução:** L0 (probe Nano) → L1 (roteamento + capability) → L2 (Nano para chat)
→ L3 (LiteRT-LM + download de modelo) → L4 (análise estruturada local) → L4.1 (qualidade
estruturada) → L5 (UX/privacidade).

---

## 1. Contexto e problema

### 1.1 Por que agora

1. **Custo por usuário.** Hoje toda resposta do Coach passa pelo proxy e consome cota
   DeepSeek/Go. Para um app de usuário único isso é aceitável; para distribuição, não.
2. **O token do proxy não escala.** `COACH_PROXY_TOKEN` vai no APK via `BuildConfig`. Quem
   descompilar o APK extrai o token e queima a cota. Local elimina esse vetor para quem tem
   aparelho compatível.
3. **Privacidade real.** No modo local, dados de treino e saúde não saem do aparelho — o que
   simplifica Data Safety, consentimento e narrativa de produto.
4. **Offline.** Corrida sem sinal (comum em provas e parques) deixa de ser um caso degradado.
5. **Maturidade do ecossistema.** LiteRT-LM tem API Kotlin estável, benchmark oficial no
   S24 Ultra e decoding restrito por JSON Schema; MediaPipe LLM Inference foi deprecado.
   O mercado já shippa apps assim (Google AI Edge Gallery, Arm AI Chat, PocketPal).

### 1.2 Restrições que não mudam

- O motor continua a autoridade: a IA lê fatos read-only e narra; nunca decide carga, pace,
  plano ou treino (ADR 0078).
- Dado ausente é `null`; nunca vira zero.
- Resposta inválida ou falha → fallback determinístico; a aba nunca quebra.
- Sem analytics, sem log de payload, sem dado real no repositório.
- Nenhuma migração destrutiva.

---

## 2. Evidências medidas (08/12/2026)

```
Aparelho        SM-S928B (Galaxy S24 Ultra)
SoC             Snapdragon 8 Gen 3 (SM8650)
Android         17 / SDK 37
RAM             11,35 GB total · ~3,3 GB disponível no momento da medição
ABI             arm64-v8a
GPU             Adreno (Vulkan/OpenCL; libOpenCL.so presente)
NPU/DSP         libSNPE/libQnn presentes
AICore          com.google.android.aicore 26.11.12.4 (build QC, atualizado 08/12)
Features        com.google.android.feature.AICORE_QC
                com.google.android.feature.AICORE_QC_SM8650
```

**Leituras:**

1. A flag `AICORE_QC_SM8650` indica suporte de plataforma a AICore no SoC, apesar de a
   tabela pública do ML Kit listar apenas S25/S26. **Só um probe em runtime decide.**
2. Com ~3,3 GB livres, modelos de 4B estão fora (Gemma 3n E4B 4,2 GB, Phi-4-mini 3,9 GB) e
   2,9 GB fica no limite. **Começar em ~1 GB é o caminho seguro.**
3. `compileSdk 37` do projeto já coincide com o aparelho; sem atrito de versão.

---

## 3. Pesquisa consolidada

> Nota: o ecossistema muda mês a mês. As versões e números abaixo foram coletados em
> 08/12/2026 e estão classificados em `docs/archive/AUDITORIA_IA_LOCAL.md` por nível de evidência:
> **M** = medido neste aparelho, **P** = documentação primária do fornecedor, **S** =
> fonte secundária (blog/agregador) que **exige reconfirmação**, **I** = inferência/estimativa.
> Nenhum número **S** sustenta decisão sozinho.

### 3.1 Runtimes

| Runtime | Status | Kotlin/Android | Prós | Contras | Veredito |
|---|---|---|---|---|---|
| **ML Kit GenAI (Gemini Nano)** | GA (core) + experimental (structured output, function calling) | `com.google.mlkit:genai-prompt` | 0 GB, NPU do sistema, `@Generable`/`@Guide`, streaming, `seed` | Lista fechada, contexto ~4k, cota por app, só foreground, bootloader destravado não suporta | **Probe L0** |
| **LiteRT-LM** | Estável, Maven ≥0.15.0 (recurso `ResponseFormat` desde 0.15.0; exigir ≥0.15 no L3) | `com.google.ai.edge.litertlm:litertlm-android` | Benchmark oficial S24 Ultra, GPU/NPU, `ResponseFormat.json/regex`, tool use, Apache-2.0 | < 1.0, modelo 1–3 GB, NPU depende de driver | **Principal** |
| **llama.cpp** | Maduro, produção | `examples/llama.android` (JNI) | Qualquer GGUF, MIT, ecossistema de apps | NDK/JNI, GPU Adreno irregular (relatos secundários; validar no L3) | Condicional |
| **ExecuTorch** | Estável | demo oficial Llama | QNN/Vulkan/XNNPACK, 1B quantizado ~45–50 tok/s | conversão por modelo, ecossistema menor | Não agora |
| **ONNX Runtime GenAI** | Estável | sim | QNN EP, um binário iOS/Android | conversão pesada | Não agora |
| **MLC LLM** | Maduro | SDK Android | Vulkan/OpenCL, cross-platform | compile por modelo | Não agora |
| **MNN** | Produção (Alibaba) | Java API | cobertura ampla | fora do radar do projeto | Não agora |
| **MediaPipe LLM Inference** | **Em modo manutenção** (Android/iOS) | `tasks-genai` | — | sem features novas; migrar para LiteRT-LM | **Proibido** |
| **Qualcomm Genie/QNN** | OEM | binários fechados | NPU máxima | Snapdragon-only, toolchain fechado | Research |

### 3.2 Modelos candidatos

Benchmarks oficiais do LiteRT-LM por aparelho (prefill/decode, tokens/s). Linhas sem marcação de aparelho são S24 Ultra; linhas marcadas são estimativa para S24 Ultra até benchmark no L3:

| Modelo | Tamanho | Prefill GPU | Decode GPU | Decode CPU | Licença | pt-BR | Papel |
|---|---|---|---|---|---|---|---|
| **Gemma 3 1B** | 1,0 GB | 1.191 | 24 | 33 | Gemma Terms | bom p/ curto | **Tier 2 (primeiro)** |
| **Gemma 3n E2B** | 2,97 GB | 816 | 16 | 16 | Gemma Terms | a avaliar no eval | **Tier 3 (se medido no L3)** |
| **Qwen2.5-1.5B** | 1,6 GB | 1.668* | 31* | 34* | Apache-2.0 | bom | Alternativa Apache |
| Qwen2.5-0.5B | 0,52 GB | — | — | 30 | Apache-2.0 | fraco | classificação |
| **Gemma 4 E2B** | 2,58 GB | 3.808** | 52** | 47** | **Apache-2.0** | provável | Só se benchmark S24U no L3 confirmar |
| Gemma 3n E4B | 4,23 GB | 548 | 9 | 9 | Gemma Terms | melhor | **Fora** (RAM/latência) |
| Phi-4-mini | 3,91 GB | 314 | 10 | 7 | MIT | ok | Fora |
| FunctionGemma 270M | 0,29 GB | —* | 154* | — | Gemma Terms | não-fala | tool/roteamento |
| **Tucano 2 1.7B** | ~1,1 GB GGUF | — | — | ~15–25 (S) | Apache-2.0 (a confirmar artefato) | **nativo pt-BR** | Só llama.cpp, e somente se GGUF quantizado + licença verificados (hoje não verificados) |

\* S25 Ultra — estimativa para S24U. \*\* S26 Ultra — exige benchmark no S24 Ultra.
LFM3-1.7B-BR, S5-nano e Guará 0.8B: não verificáveis em fonte primária — fora da decisão até model card/HF.

### 3.3 Conta de latência (decide o desenho)

Cenário `RUN_ANALYSIS`: ~1.500 tokens de entrada + ~400 de saída (3 seções × 450 chars).
Faixa, não número único: se 2.500 tokens in ou 2,0 chars/token, +30–60%. Linhas S25/S26 são estimativa.

| Modelo | Prefill | Decode | Total | Cabe em 25 s? |
|---|---|---|---|---|
| Gemma 3 1B (GPU, S24U) | 1,3 s | 16,7 s | ~18 s | sim, apertado |
| Qwen2.5-1.5B (GPU, S25U*) | 0,9 s | 12,9 s | ~14 s | sim (confirmar no S24U) |
| Gemma 3n E2B (GPU, S24U) | 1,8 s | 25 s | ~27 s | não (precisa 60 s) |
| Gemma 3n E2B (CPU, S24U) | 13,5 s | 25 s | ~39 s | não |
| Gemma 4 E2B (S26U**) | ~0,5 s | ~10 s | ~11 s | só se benchmark S24U confirmar |

Somam-se ~10 s de carga do engine na primeira chamada → `warmup()` obrigatório.

### 3.4 Mercado (o que já roda em produção)

- **Google AI Edge Gallery** — LiteRT-LM, download de modelo, benchmark, chat offline.
- **Arm AI Chat** (Play Store) — llama.cpp com system prompt e métricas.
- **PocketPal AI** (MIT, ~8k stars) — llama.cpp + GGUF do Hugging Face + benchmark.
- **AnythingLLM Mobile**, **ChatterUI**, **MLC Chat**, **Termux + llama.cpp**.
- **AICore/Gemini Nano** — Gboard, Recorder, Messages; API de terceiros GA desde 2025.

### 3.5 Armadilhas conhecidas

- MediaPipe `tasks-genai` está em modo manutenção; migrar para LiteRT-LM.
- NPU de terceiros quebra por driver/firmware; GPU é o backend estável de release.
- llama.cpp no Adreno: relatos secundários de GPU mais lenta que CPU e de Q4_K_M sem HTP — não verificados; validar no L3.
- `Gemma 1–3n` usa **Gemma Terms** (comercial ok, exige passar os termos e Notice); `Gemma 4` é **Apache-2.0** (HF litert-community); Qwen2.5-1.5B é **Apache-2.0**; Qwen3/Qwen3.5, Tucano 2 (artefato/licença) e LFM3 não verificados — fora da decisão.
- AICore bloqueia uso em background e impõe cota por app; bootloader destravado não suporta.

---

## 4. Decisões travadas

| # | Decisão | Justificativa |
|---|---|---|
| D1 | Local é **transporte de `CoachApi`**, não `UpstreamProvider` | O modelo roda no app; o proxy é remoto por definição |
| D2 | Roteamento `local → proxy → determinístico` | Preserva a rede de segurança e a portabilidade |
| D3 | **Tiers por aparelho** (T0–T3) | Requisito “qualquer Android moderno” |
| D4 | **L0 = probe Nano primeiro** | Decide com dado do aparelho antes de qualquer dependência |
| D5 | LiteRT-LM é o caminho portátil | Kotlin/Maven, benchmark S24U, Apache-2.0, decoding restrito |
| D6 | llama.cpp só se pt-BR nativo for bloqueio (L4) | Custo de NDK/JNI e GPU irregular |
| D7 | **Nunca** empacotar modelo no APK | Tamanho, Play, atualização independente |
| D8 | Modelo é download explícito (Wi-Fi, checksum, apagar) | 1–3 GB e licença |
| D9 | Inferência local **só em foreground**, sob ação do usuário | Bateria, cota, cota do AICore |
| D10 | Prompts e JSON Schema em módulo compartilhado | Evita drift entre proxy e app |
| D11 | `factsUsed` como **enum dinâmico** dos IDs do turno | Impede pacote inexistente por construção |
| D12 | Validador e motor **inalterados** | A linha vermelha do ADR 0078 continua |
| D13 | Cache/auditoria inclui `transport+model+version` | Evita reutilizar resposta de outro modelo |
| D14 | Sem IA local para `REPLAN_SUGGEST` | Sugestão de slots é semântica de motor |
| D15 | Mostrar procedência (“Respondido no aparelho”) | Transparência de custo/privacidade |

---

## 5. Objetivos e não objetivos

### Objetivos

1. Oferecer Coach funcional **sem token de LLM** em aparelhos compatíveis.
2. Manter paridade de contrato: mesma saída validada, mesmo fallback, mesma autoridade.
3. Medir qualidade e latência com o eval existente antes de ligar por padrão.
4. Permitir apagar o modelo e voltar ao modo remoto/determinístico a qualquer momento.
5. Não aumentar o APK base com pesos de modelo.

### Não objetivos (nesta fase)

- Treinar ou fine-tunar modelo.
- Substituir o proxy para todos os casos.
- Embeddings/busca semântica local (fica para L5 opcional).
- IA local em background, análise automática ou widget.
- Autenticação/multi-usuário do proxy (decisão de distribuição separada).
- Qualquer decisão de treino, carga, pace ou plano pelo modelo.

---

## 6. Arquitetura alvo

### 6.1 Diagrama

```
CoachViewModel
   │
   ├─ CoachOpenFlow / CoachRunAnalysisFlow / CoachApplyWorkoutFlow  (inalterados)
   │
   ▼
RoutingCoachApi  ──►  CoachDeviceCapability  (tier, status, storage, bateria)
   │
   ├─ MlKitCoachApi      (Tier 1 · Gemini Nano · 0 GB)
   ├─ LiteRtCoachApi     (Tier 2/3 · .litertlm baixado)
   ├─ HttpCoachApi       (proxy atual · DeepSeek/Go/OpenRouter)
   └─ DisabledCoachApi   (fallback determinístico)
```

### 6.2 Camada de capability

```kotlin
enum class CoachRuntimeTier { OFF, NANO, SMALL_MODEL, LARGE_MODEL }

data class CoachDeviceCapability(
    val tier: CoachRuntimeTier,
    val totalRamBytes: Long,
    val freeStorageBytes: Long,
    val isArm64: Boolean,
    val isLowRamDevice: Boolean,
    val nanoStatus: NanoStatus?,        // null quando ML Kit não está no build
    val nanoTokenLimit: Int?,
    val modelId: String?,
    val modelBytes: Long?,
)

interface CoachCapabilitySource {
    suspend fun evaluate(): CoachDeviceCapability
}
```

Regras (ordem de avaliação):

1. Usuário desligou IA local / sem consentimento de recurso → `OFF`.
2. `nanoStatus == AVAILABLE` → `NANO` (independente de RAM; análise só se `countTokens(system+fatos) <= limit`, senão roteia proxy).
3. `arm64` + `totalRam >= 10 GB` + `freeStorage >= 4 GB` → `LARGE_MODEL` (piso 10 GB porque o S24U medido reporta ~11,35 GB úteis; 12 GB excluiria o flagship).
4. `arm64` + `totalRam >= 6 GB` + `freeStorage >= 2 GB` → `SMALL_MODEL`.
5. Caso contrário → `OFF`.
6. `isLowRamDevice == true` → sempre `OFF`.

### 6.3 Política de roteamento por tarefa

| Kind / modo | NANO | LARGE | SMALL | Fallback |
|---|---|---|---|---|
| `SMALL_TALK` / `ACK` | parser local (sem modelo) | idem | idem | copy local |
| `EXPLAIN` | nano | local | local | proxy → determinístico |
| `FREE_ANSWER` (`CHAT`) | nano | local | local | proxy → determinístico |
| `SELECT_FACTS` (F4 passe 1) | nano | local | local | proxy |
| `RUN_ANALYSIS` | nano se `countTokens <= limit` | local | proxy | determinístico |
| `APPLY` | nano se couber | local | proxy | determinístico |
| `REVIEW` | proxy | local | proxy | determinístico |
| `REPLAN_SUGGEST` | proxy | proxy | proxy | determinístico |

Regras transversais:

- Timeout local: chat 30 s; análise 120 s; Nano chat 15 s; Nano análise 60 s.
- **ANALYSIS/APPLY no LARGE exigem `structuredAnalysis`** (modelo que passou o
  eval L4, hoje Gemma 4 E2B). Com o Gemma 3 1B instalado, os dois seguem no
  proxy; REVIEW continua no LARGE e REPLAN nunca é local. No APK de validação
  de 10/12/2026 (E2B + switch), APPLY, ANALYSIS e FREE_ANSWER responderam com
  `transport=local`; ver §11.
- Uma inferência por vez (mutex); chamadas concorrentes → `BUSY` → espera/fallback.
- Cancelar ao sair da tela (`viewModelScope` + `Engine.close()`/`Conversation.close()`).
- Falha local **não** consome tentativa do proxy; próxima ação tenta o próximo transporte.

### 6.4 Contrato de prompts e schema (implementado no L4)

Problema: os prompts viviam só em `infra/coach-proxy/src/main/kotlin/.../Main.kt`.
Rodar local exige o mesmo texto no app.

Implementado: módulo JVM puro **`core:coach-contract`** (sem Android, sem Room, sem rede):

```kotlin
object CoachSystemPrompts {
    const val EXPLAIN: String
    const val REVIEW: String
    const val REPLAN: String
    const val FREE_ANSWER: String
    const val RUN_ANALYSIS: String
    const val APPLY_WORKOUT: String
    fun localAnalysisFormat(mode: CoachAnalysisMode): String // forma só do modelo local
    const val LOCAL_REPAIR: String                            // segundo passe de forma
    const val VERSION: Int = 2                                // entra no inputsHash
}

enum class CoachAnalysisMode { ANALYSIS, APPLY }

object CoachResponseSchemas {
    fun chat(): String            // {title, body, bullets[]}
    fun analysis(mode: CoachAnalysisMode, factIds: List<String>): String
    fun localAnalysis(mode: CoachAnalysisMode, factIds: List<String>): String // projeção plana
    fun review(): String
}
```

- O proxy standalone compila a mesma pasta (`kotlin.srcDir`) e o app depende do
  módulo; não há cópia de prompt em dois lugares.
- `VERSION` entra no `inputsHash` de free-answer, run-analysis, apply e review.
  Um teste de fingerprint SHA-256 falha se um prompt/schema mudar sem bump.
- O schema canônico de análise enumera `factsUsed` com os IDs enviados no turno e
  o coloca como primeira propriedade (o gate é decidido antes da prosa).
  `sections` 3–4 (APPLY 3), `suggestedAction` NONE/ADJUST_WEEK.
- O LiteRT 0.20.1 só aceita o subconjunto `type/properties/required/items/
  minItems/maxItems/enum`; `maxLength` e `additionalProperties` quebraram o
  parser no probe do L4 e ficaram fora. O limite de saída é o prompt + 1.200
  tokens; a análise plana **não** usa parada antecipada (o cancelamento nativo
  corria com a conversa seguinte no S24U).
- **Projeção local plana (L4.1):** o modelo on-device não gera o array
  `sections`. Ele preenche campos fixos de primeiro nível (`oQueFoiBem`,
  `oQueObservar`, `comoAplicar` em ANALYSIS; `comoExecutar`, `oQueObservar`,
  `seApertar` em APPLY) definidos por `CoachResponseSchemas.localAnalysis()`.
  O transporte (`CoachLocalAnalysisAdapter`) recoloca os títulos canônicos e
  entrega ao mesmo `HttpCoachApi.parse`/`CoachResponseValidator`; o schema
  canônico acima continua sendo o contrato do proxy.
- **`factUsed` único:** o schema local usa uma string `factUsed` (enum dos IDs
  do turno), não o array `factsUsed`. O array enum fazia o LLGuidance falhar no
  S24U com `token "<pad>" doesn't satisfy the grammar` quando o modelo tentava
  um segundo ID; o campo único elimina esse caminho e o adaptador reconstrói
  `factsUsed: [id]`.
- O formato local inclui um exemplo curto, proíbe `sections`/títulos gerados e
  manda copiar o pace de `allowedPaces` no formato `m:ss` (nunca calcular,
  arredondar ou usar vírgula). O payload local acrescenta `allowedPaces` com os
  valores tipados dos fatos citáveis; o validador continua a autoridade.
- Se o primeiro passe local vier com campo vazio, JSON inválido, pace fora dos
  fatos ou pace por extenso, o transporte faz **um** segundo passe com
  `LOCAL_REPAIR`, dentro do mesmo deadline de 120 s; o resultado final continua
  passando pelo mesmo validador. Falha nativa do sampler ganha uma tentativa
  com seed 43; a primeira tentativa continua seed 42.
- O modelo local recebe um payload JSON compacto (fatos com id/kind/text;
  arrays de números redundantes ficam fora).

### 6.5 Modelo e download

```kotlin
interface CoachModelStore {
    val state: StateFlow<CoachModelState>       // Checking/Downloading/Installed/…
    fun selectedModel(): CoachModel
    fun chooseModel(model: CoachModel)
    suspend fun installed(): CoachModelInfo?
    suspend fun installed(model: CoachModel): CoachModelInfo?
    suspend fun refresh()                       // disco + WorkManager
    suspend fun download(model: CoachModel = CoachModelCatalog.default): Boolean
    suspend fun delete()                        // reset: todos os modelos
    suspend fun delete(model: CoachModel)       // só o escolhido
    fun cancelDownload()
    fun freeBytes(): Long
}

data class CoachModelInfo(
    val id: String,          // ex.: gemma3-1b-it-int4
    val version: String,
    val sha256: String,
    val bytes: Long,
    val path: String,
    val license: CoachModelLicense,
)
```

- Diretório: `filesDir/coach/models/<id>/`.
- Download: WorkManager + `HttpURLConnection` com `Range` (retomável), Wi-Fi por padrão,
  espaço livre ≥ `bytes × 1,5`, verificação SHA-256, progresso notificável.
- Licença: aceite explícito antes do download; texto da licença acessível depois.
- `delete(model)` libera o modelo escolhido e preserva o outro, se instalado;
  `delete()` (reset) remove todos. O tier volta a `NANO`/`OFF`/proxy quando
  não sobra modelo.
- **Escolha no L5 (09/12/2026):** a tela Dados e serviços → Coach offline lista
  **Gemma 3 1B** (584 MB, Termos do Gemma; conversa/explicação/revisão) e
  **Gemma 4 E2B** (2,59 GB, Apache-2.0; também análise estruturada/APPLY), com
  tamanho, licença, status de instalação e aviso de que o E2B usa mais espaço,
  bateria e memória. A seleção é persistida; baixar um modelo não apaga o outro.
- **Default do E2B (10/12/2026):** o Gemma 3 1B continua o download padrão; o
  E2B é uma escolha explícita no picker, não um download automático. A medição
  com a flag ligada (APPLY 15,6 s, ANALYSIS 9,8 s, FREE_ANSWER 5,5 s, 2,59 GB)
  não justificou inverter o default. `CoachModelCatalogTest` fixa a decisão.
- Nunca incluir pesos no APK; nunca usar `fallbackToDestructiveMigration`.

#### Modelo escolhido no L3 (09/12/2026)

O primeiro modelo do catálogo é o `.litertlm` int4 oficial do Gemma 3 1B
(`gemma3-1b-it-int4.litertlm`, 584.417.280 bytes, SHA-256
`1325ae366d31950f137c9c357b9fa89448b176d76998180c08ceaca78bba98be`, Gemma Terms),
não o `.task` do MediaPipe. A URL primária é o repositório oficial
`litert-community/Gemma3-1B-IT` no commit `42d538a…`; como ele exige login/aceite, o
catálogo lista em seguida um espelho público byte-idêntico. O download aceita os dois e
só instala após conferir tamanho + SHA-256; a licença é aceita antes do botão de
download e o arquivo fica em `filesDir/coach/models/<id>/`, fora do backup.

O runtime `litertlm-android 0.20.1` (Apache-2.0) adiciona ~10,9 MB de `.so` arm64
(menos comprimido no APK) e pede `libvndksupport.so`/`libOpenCL.so` opcionais no
manifesto para o backend GPU. O `LiteRtLocalEngine` tenta GPU e cai para CPU; a
inferência é serializada e a falha vira `IOException` para o fallback do roteamento.

#### Candidato LARGE medido no L4 (09/12/2026)

O **Gemma 4 E2B genérico** (`gemma-4-E2B-it.litertlm`, 2.588.147.712 bytes,
SHA-256 `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`,
Apache-2.0, repositório `litert-community/gemma-4-E2B-it-litert-lm`, commit
`2e12bfd…`) roda no GPU do S24U com `ResponseFormat.json`: leitura de contexto
4.096 tokens, prefill 768–1.196, decode 59–348, TTFT 0,5–2,0 s e 16,7–33,9
tok/s. O arquivo `-gpu` (2.340.870.772 B, SHA `d3cfec…`) falha no GPU desta
máquina com `Cannot convert non-bitmap LogitMask to Bitmap`; o genérico é o
arquivo que funciona. O E2B entra no catálogo como candidato de análise
(`structuredAnalysis = true`), mas **não** é o default: o Gemma 3 1B continua o
download padrão (menor/mais rápido) e só o E2B pode tentar ANALYSIS/APPLY
local. O 1B não sustenta o contrato estruturado (seções vazias/loops no L4).

### 6.6 Timeouts, cache e auditoria

- Chaves de cache passam a prefixar o transporte:
  `local:<modelId>@<version>|<kind>|<inputsHash>` e `nano:<baseModel>|<kind>|<inputsHash>`.
- `chat_turns` (Room v26): avaliar em L3 a adição **aditiva** de
  `transport TEXT NULL` e `model TEXT NULL` (migração 26→27) para auditoria na UI.
- Log permitido: `transport`, `model`, `status`, `latencyMs`, `chars`, `valid`.
  **Nunca** payload, texto do atleta, nome, GPS ou timestamps exatos.
- Badge de procedência implementado no L5: `CoachProvenance` (`local`/`proxy` + modelo local)
  é gravado em `chat_turns.transport/model` e exibido como “No aparelho · <modelo>”/“Na nuvem”;
  turno legado sem proveniência não mostra selo.

---

## 7. Requisitos funcionais

| ID | Requisito |
|---|---|
| RF-01 | Detectar tier do aparelho na abertura da aba Coach sem bloquear o primeiro paint |
| RF-02 | Usar Nano quando `AVAILABLE`; oferecer download quando `DOWNLOADABLE` |
| RF-03 | Baixar modelo com progresso, retomada, checksum e Wi-Fi |
| RF-04 | Apagar modelo e liberar espaço, voltando ao tier anterior |
| RF-05 | Rotear cada kind/modo conforme §6.3 |
| RF-06 | Manter fallback determinístico em qualquer falha local |
| RF-07 | Validar resposta local com o mesmo `CoachResponseValidator` |
| RF-08 | Mostrar procedência da resposta |
| RF-09 | Exibir estados loading/empty/error/offline no modo local |
| RF-10 | Serializar inferências e cancelar ao sair da tela |
| RF-11 | Proibir inferência local em background |
| RF-12 | Informar custo/benefício antes do download (tamanho, RAM, bateria) |
| RF-13 | Permitir desligar IA local sem perder o Coach remoto/determinístico |
| RF-14 | Incluir o modelo em “apagar dados” (espaço) e no texto de privacidade |
| RF-15 | Registrar transporte/modelo no log sem payload |

## 8. Requisitos não funcionais

| ID | Requisito |
|---|---|
| RNF-01 | APK base sem pesos de modelo; delta de runtime ≤ 15 MB por ABI |
| RNF-02 | Runtime local só `arm64-v8a` (app hoje tem `abiFilters [arm64-v8a, x86_64]`; sem mudar o filtro do app nesta fase) |
| RNF-03 | Chat local p95 < 8 s no S24 Ultra; análise p95 < 60 s |
| RNF-04 | Sem OOM em 8 GB (tier SMALL) e 12 GB (tier LARGE) |
| RNF-05 | ≤ 3% de bateria por análise; sem throttling em 3 execuções seguidas |
| RNF-06 | Nenhuma regressão nos gates (`check`, `koverVerify`, `spotlessCheck`, `lint`) |
| RNF-07 | Cobertura `core:domain` ≥ 85% mantida |
| RNF-08 | Nenhum dado real no CI; eval local só manual no aparelho |
| RNF-09 | Sem `fallbackToDestructiveMigration`; migração aditiva e testada |
| RNF-10 | Tempo de primeira inferência comunicado (“preparando o Coach local”) |

- **RNF-01 reavaliado (10/12/2026):** o runtime LiteRT arm64 soma
  **20.429.992 B** (19,48 MiB) no APK. Sem o acelerador GPU (CPU-only) ainda
  são **17.014.584 B**, acima de 15 MB e mais lento. O trial com R8 +
  `shrinkResources` reduziu o APK total de 110,7 MB para 52,1 MB, mas o
  release crashou no JNI do LiteRT (`nativeCreateConversation`,
  `mid == null`) e foi revertido; habilitar R8 exige keep rules e nova
  validação no aparelho. Desvio mantido: o runtime oficial exige
  `libLiteRt.so` + acelerador GPU, o modelo é download separado e o APK é
  distribuído fora da Play. Reavaliar com keep rules/R8 validado, dynamic
  feature ou runtime menor.

---

## 9. UX

### 9.1 Entrada de configuração

Em **Dados → Coach** (ou seção “Coach offline (beta)”):

```
Coach offline (beta)
Roda no seu aparelho, sem enviar seus treinos.
[status]  Gemini Nano disponível · 0 GB          → ativar
[status]  Baixar modelo Gemma 3 1B · 1,0 GB      → baixar (Wi-Fi)
[status]  Modelo instalado · 1,0 GB              → apagar
Aviso: usa mais bateria e pode esquentar durante a resposta.
```

### 9.2 Estados

- `Off` — sem IA local; comportamento atual.
- `Probing` — verificando aparelho.
- `Downloadable` / `Downloading(progress)` / `Installed`.
- `WarmingUp` — carregando engine.
- `Ready` — responde local.
- `Unavailable(reason)` — RAM/espaço/status; explica e oferece remoto.
- `Error(message)` — retry.

### 9.3 Copy (pt-BR, voz do produto)

- “Respondido no aparelho (sem envio nesta resposta — verificado no L3)” / “Respondido na nuvem”.
- “Baixar modelo (1,0 GB) — precisa de Wi-Fi e ~2 GB livres.”
- “Apagar modelo (libera 1,0 GB) — o Coach volta a usar a nuvem.”
- “Seu aparelho não comporta o Coach offline; ele continua funcionando na nuvem.”

### 9.4 Acessibilidade

Alvos de 48 dp, TalkBack nos estados e no progresso, dark/light, fonte 200% sem corte.

---

## 10. Fatias de implementação

### L0 — Probe Nano (1 sessão) · **próxima**

**Objetivo:** decidir com dados se o Gemini Nano é utilizável no S24 Ultra.

Entregáveis:

- `debugImplementation("com.google.mlkit:genai-prompt:1.0.0")` (fora do release).
- `app/src/debug/kotlin/com/meucoach/app/coach/probe/NanoProbeActivity.kt`.
- Logs `adb logcat -s NanoProbe` + `filesDir/nano-probe.json`.
- Tabela de resultados preenchida em `docs/` (Anexo A) + recomendação.

Medições obrigatórias:

1. `checkStatus()`.
2. `getBaseModelName()`, `getTokenLimit()`, `getAvailableFeatures()`.
3. `warmup()` cronometrado.
4. `countTokens()` do `SYSTEM_RUN_ANALYSIS` + um `facts` real sanitizado.
5. Prompt chat pt-BR: TTFT, total, tok/s, texto.
6. Prompt análise estruturada `@Generable`: 3 execuções, validar com
   `CoachResponseValidator`, contar válidas.
7. 3 execuções seguidas: bateria (`BatteryManager`) e aquecimento.
8. Rodar com Wi-Fi desligado e tela ligada.
9. RAM em 3 momentos (boot, pós-uso, pós-carga) com faixa `MemAvailable`.

Go/no-go:

| Métrica | Aprova | Reprova |
|---|---|---|
| `checkStatus` | `AVAILABLE`/`DOWNLOADABLE` | `UNAVAILABLE` |
| `getTokenLimit` | ≥ 2.048 | < 1.500 |
| pt-BR | compreensível, sem inglês | mistura/truncamento |
| Chat p95 | < 8 s | > 15 s |
| Análise | ≥ 2/3 válidas | ≤ 1/3 |
| Estabilidade | 3 runs sem `BUSY` | erro recorrente |
| Bateria | ≤ 3% em 3 runs | aquecimento agressivo |

Critérios de aceite: `assembleDebug` verde; release sem a dependência; nenhuma alteração de
produção, schema, motor ou ciência.

### L1 — Roteamento e capability (1 sessão)

- `CoachRuntimeTier`, `CoachDeviceCapability`, `CoachCapabilitySource`.
- `RoutingCoachApi(local, remote)` com a política §6.3.
- Injeção Hilt; default continua `HttpCoachApi` (feature flag).
- Testes: local ok; local falha → remoto; ambos falham → `IOException`;
  sem local → remoto; tier por RAM/espaço/status.
- Gate: `check`, `koverVerify`, proxy intocado.

### L2 — Nano para chat (1 sessão)

- `MlKitCoachApi` para `EXPLAIN` e `FREE_ANSWER` (CHAT).
- `checkStatus`/`download` na UI; `warmup` antes da primeira chamada.
- Tratamento de `BUSY`, `PER_APP_BATTERY_USE_QUOTA_EXCEEDED`,
  `BACKGROUND_USE_BLOCKED`.
- Eval dos 30 cenários de chat; badge de procedência.
- Gate: p95 < 8 s; ≥ 25/30 válidos; 0 número inventado.

### L3 — LiteRT-LM + download (2 sessões) · **implementado em 09/12/2026**

- `litertlm-android` (≥0.15.0) + `uses-native-library` no manifesto.
- `LiteRtCoachApi` (Engine/Conversation, GPU com fallback CPU, `Flow` de streaming).
- `CoachModelStore`/download (WorkManager, Range, SHA-256, espaço, Wi-Fi).
- Tela “Coach offline (beta)” com estados e apagar.
- Gate: Gemma 3 1B < 20 s; sem OOM; APK delta aceitável; delete funciona.

**Entregue:** `litertlm-android 0.20.1`; `LiteRtLocalEngine`/`LiteRtCoachApi`
(GPU→CPU, `ResponseFormat.json`, mutex, timeout chat 30 s/análise 120 s, mesma
validação/fallback); `CoachModelStore` + `CoachModelDownloadWorker` (Wi-Fi,
foreground, `Range` retomável, `filesDir`, SHA-256, espaço ≥ bytes×1,5, apagar);
tela em Dados → Coach offline (estados, licença, switch, apagar); migração aditiva
26→27 (`transport`/`model` em `chat_turns`) com teste; `RoutingCoachApi` ligado ao
LiteRT quando `-PcoachLocalRouting=true`. Gate medido no S24U registrado em
`PROGRESS.md`; a flag continua default off até o eval do L4.

**Gate medido (09/12/2026, S24U):** warmup 6,9–7,3 s; explicação 3,9–6,1 s (válida em 2/3;
a terceira foi barrada pelo validador por uma duração não planejada e caiu no fallback);
chat 3,3–5,3 s, válido em 3/3; GPU, sem OOM (2,7–3,1 GB livres depois); download real
com progresso ao vivo, SHA-256 e delete; fallback determinístico confirmado sem
modelo. **Desvio de RNF:** o delta arm64 é 20,4 MB (não ≤15 MB) porque o runtime
oficial exige `libLiteRt.so` + acelerador GPU; as libs LiteRT de x86_64 foram
excluídas (RNF-02). Reavaliar em release/R8 ou CPU-only no L4.

### L4 — Análise estruturada local (1–2 sessões) · **implementado em 09/12/2026**

- `ResponseFormat.json` + schema com `factsUsed` enum e `sections` 3–4;
  `factsUsed` é a primeira propriedade.
- Prompts compartilhados (`core:coach-contract`) no proxy e no app, com
  `VERSION` no `inputsHash` e fingerprint de contrato.
- `RUN_ANALYSIS`/`APPLY` no LARGE, condicionados a `structuredAnalysis`
  (E2B); o 1B segue no proxy.
- Eval dos 30 cenários com `CoachApi` injetado: `CoachF1dEvalSuite`/
  `CoachF2dEvalSuite` em `src/debug`, testes JVM em `src/testDebug` e
  `LiteRtEvalActivity` on-device (opt-in por extra `run=true`).
- Gate: ≥ 20/30 válidos; 0 número inventado; timeout 120 s com streaming.

**Entregue:** contrato sem dependências, proxy compilando a mesma pasta,
schema local com `factsUsed`/`sections`/`suggestedAction`, payload compacto,
temperature 0/seed 42, repetition penalty, parada antecipada no JSON completo,
`ThinkingConfig(enableThinking = false)`, modelo real no log e correção do
`Engine.close()` após `initialize()` falho. `structuredAnalysis` separa o E2B
do 1B no roteamento. Docs de avaliação e harness reutilizável.

**Gate medido (09/12/2026, S24U, E2B genérico no GPU):** F1d 23/30 válidos
(4 fallbacks do validador, 3 JSON inválido); F2d 22/30 válidos (0 fallback,
8 JSON inválido); **0 número inventado passando**; máximos de 19,5 s
(análise) e 32,0 s (apply), abaixo dos 120 s; sem OOM. Reproduzido três vezes
(12:32, 15:08 e 15:20); o `l4-summary.json` final registra `gate: true`,
`inventedNumbers: 0` e 23/22. **Ressalva:** no estruturado puro
(ANALYSIS+APPLY) só 5/20 passaram; os 11 restantes falham fechado (proxy em
produção). O L4.1 tratou essa taxa; a flag continua default off até a
validação do APK e a decisão de default no L5. O E2B é o candidato LARGE,
não o default.

### L4.1 — Qualidade estruturada (1 sessão) · **implementado em 09/12/2026**

- Projeção local plana (`factUsed` único + 3 campos fixos) e mapeamento para
  `sections` canônicas no transporte; parser/validador/motor intactos.
- Exemplo de formato no prompt, `allowedPaces` tipado, reparo de campo
  vazio/JSON inválido/pace e retry nativo com seed 43.
- Eval só de ANALYSIS+APPLY (20 cenários) no S24U.

**Gate medido (09/12/2026, S24U, E2B no GPU):** F1d 10/10, F2d 10/10,
20/20 válidos, 0 fallback, 0 falha, **0 número inventado passando**,
`structured.gate: true`; F1d 8,4–31,0 s (R08 com reparo), F2d 10,7–16,0 s;
warmup 4,6 s; `totalMs` 285,0 s; bateria 75→75%, 34,2→34,9 °C,
4,58→3,76 GB livres; sem OOM. O `l4-summary.json` registra `structured`
e `gateScope: structured`. A flag continua **default off**; o próximo
passo é o APK de validação com E2B + switch e a decisão de default no L5.

### L5 — Privacidade e polimento · **fechado em 10/12/2026 (sem acessibilidade)**

- **Entregue:** escolha de modelo (Gemma 3 1B × Gemma 4 E2B) com tamanho,
  licença, capacidade e status; apagar por modelo; entrada “Dados e serviços”
  no Perfil; badge real de procedência (`local`/`proxy`) nos cards e no
  histórico; `docs/PRIVACY.md`; copy de export/delete/reset incluindo o modelo;
  licença por modelo.
- **Correção pós-L5 (09/12/2026):** a allow-list do `ASK_SESSION` passou a
  incluir a estrutura real da sessão (`WorkoutStructure`/`WorkoutBlock`) e os
  números que o motor renderiza no título/rationale (aquecimento, repetições,
  recuperação, soltura, total semanal). O validador e o motor não foram
  alterados; uma resposta que repete “8 min”/“1 min”/“6 × 20 s” do plano deixa
  de cair no fallback, e um número fora da estrutura continua barrado. O
  `HttpCoachApi` também passou a carimbar `proxy` + `model` do envelope
  upstream, cobrindo o caminho direto com a flag de roteamento off. Medido no
  S24U em 10/12/2026: as perguntas equivalentes do dia aceitaram 8/1/9 min e
  6 × 20 s, com `transport=proxy` e `model=deepseek-flash`.
- **Validação final (10/12/2026):** APK com `-PcoachLocalRouting=true`, Gemma 4
  E2B genérico + switch no S24U: APPLY 15,6 s, ANALYSIS 9,8 s e FREE_ANSWER
  5,5 s no GPU, com selo “No aparelho · Gemma 4 E2B” e
  `chat_turns.transport=local/model=gemma4-e2b-it`; sem fallback para o proxy.
  Com Wi-Fi/dados desligados, um FREE_ANSWER local respondeu em 10,1 s, sem
  rede. Bateria 100→100% (USB), temperatura 26,8→29,5 °C, `MemAvailable`
  3,39→3,13 GB e sem OOM.
- **Default:** o Gemma 3 1B continua o download padrão; o E2B é escolha
  explícita no picker. `CoachModelCatalogTest` fixa a decisão.
- **RNF-01:** R8/CPU-only avaliados (ver §8); o delta nativo arm64 continua
  acima de 15 MB, então o desvio foi reavaliado e mantido.
- **Pendente (acessibilidade, por decisão do usuário 0):** TalkBack/200% e
  goldens de acessibilidade; só com novo aval.
- `PROGRESS.md`, `ROADMAP.md`, `ARCHITECTURE.md`, ADR 0084.

---

## 11. Plano de avaliação

- Reutilizar `CoachF1dEvalTest` (30 cenários) e `CoachF2dEvalTest` (aplicação) com injeção de
  `CoachApi` local; opt-in por env/arquivo, nunca no CI.
- Métricas por execução: válidos, fallbacks, inválidos, números fora dos fatos, TTFT, total,
  tok/s, memória, bateria.
- Tabela comparativa obrigatória: **DeepSeek (proxy) × Nano × Gemma 3 1B × Gemma 3n E2B**.
- Determinismo do eval: `temperature = 0`, `seed` fixo quando a API permitir.
- Critério de produto: local pode ser **pior em prosa**, mas não pode ser **menos seguro**
  (nenhum número inventado pode passar).

### Resultado L4 (09/12/2026, S24U, E2B genérico no GPU)

| Suite | Executados | Válidos | Fallback | Inválidos | Estruturado puro |
|---|---|---|---|---|---|
| F1d | 30 | 23 | 4 | 3 | ANALYSIS 3/10 |
| F2d | 30 | 22 | 0 | 8 | APPLY 2/10 |

- Referência remota das mesmas suítes (DeepSeek, medições anteriores): F1d 29
  válidos + 1 fallback; F2d 30/30. O eval L4 **não** repetiu o proxy; a coluna
  compara a qualidade, não a infraestrutura.
- Nano: indisponível no S24U (L0), sem linha.
- Gemma 3 1B: não sustenta o contrato estruturado (seções vazias/loops); não é
  candidato a ANALYSIS/APPLY local.
- Conclusão: o gate literal de 30 cenários foi cumprido (23/30 e 22/30, 0
  número inventado, sem timeout/OOM), mas o estruturado puro (5/20) ainda não
  justifica ligar a flag. Próximo passo: melhorar o passe estruturado e repetir
  só ANALYSIS+APPLY antes de qualquer default.

### Resultado L4.1 — estruturado puro (09/12/2026, S24U, E2B no GPU)

| Suite | Executados | Válidos | Fallback | Falha | Números inventados |
|---|---|---|---|---|---|
| F1d (R01–R10) | 10 | **10** | 0 | 0 | 0 |
| F2d (A01–A10) | 10 | **10** | 0 | 0 | 0 |
| **ANALYSIS+APPLY** | **20** | **20** | **0** | **0** | **0** |

- **Gate:** `structured.gate: true`, `gateScope: structured`, 0 número inventado
  passando. As suítes F1d/F2d sozinhas marcam `gate: false` porque cada recorte
  tem 10 linhas e o limiar histórico é 20 por suíte; o critério desta medição é
  o conjunto.
- **Latência:** F1d 8,4–31,0 s (R08 com reparo de pace), F2d 10,7–16,0 s;
  máximo 31,0 s << 120 s; warmup 4,6 s; `totalMs` 285,0 s.
- **Bateria/temperatura/RAM:** 75→75%; 34,2→34,9 °C; 4,58→3,76 GB livres;
  sem OOM. O eval só de ANALYSIS+APPLY foi repetido após a correção do
  `quilómetro`; a iteração anterior (19/20) ficou registrada no aparelho.
- **Conclusão:** a projeção plana + `factUsed` único + reparo resolveu as seções
  vazias, o JSON nativo e o pace; a flag continua default off até o APK de
  validação e a decisão de default no L5.

### Resultado L5 — roteamento local com E2B (10/12/2026, S24U)

| Fluxo | Transporte/modelo | Latência | Prova |
|---|---|---|---|
| APPLY | local / gemma4-e2b-it | 15,6 s | selo “No aparelho · Gemma 4 E2B”; `chat_turns.transport=local` |
| ANALYSIS | local / gemma4-e2b-it | 9,8 s | idem |
| FREE_ANSWER (CHAT) | local / gemma4-e2b-it | 5,5 s | idem |
| FREE_ANSWER sem rede | local / gemma4-e2b-it | 10,1 s | Wi-Fi/dados off; `ping` sem rota |

- **Modelo/backend:** Gemma 4 E2B genérico no GPU; TTFT 0,8–2,8 s; decode
  28–33 tok/s; contexto 1.486–1.786/4.096; nenhum fallback para o proxy.
- **Bateria/temperatura/RAM:** 100→100% (USB); 26,8→29,5 °C;
  `MemAvailable` 3,39→3,13 GB; PSS 2,62 GB; sem OOM.
- **Conclusão:** o roteamento local está validado no aparelho para
  ANALYSIS/APPLY e FREE_ANSWER; a flag continua **default off** no
  código/release, e o 1B continua o default baixável.

---

## 12. Privacidade e LGPD

- Modo local **não envia dados** para fora; o consentimento v4 continua valendo para o modo
  remoto.
- O modelo é dado baixável, não dado do atleta: fica em `filesDir`, fora do backup, e é
  apagável em Dados.
- Rotular procedência evita a falsa impressão de que a resposta veio da nuvem (ou vice-versa).
- Nenhum log de payload; apenas transporte/modelo/latência.
- Texto validado continua sendo o único persistido (`chat_turns`), com TTL atual.
- Distribuição futura: decidir entre **BYOK** e proxy autenticado para aparelhos sem IA local
  (ADR separado). O token compartilhado no APK não deve ir para loja.

---

## 13. Riscos e mitigação

| Risco | Gravidade | Mitigação |
|---|---|---|
| Qualidade pt-BR abaixo do DeepSeek | Alta | Local como tier; eval antes de ligar; proxy para análise |
| Nano indisponível ou sem pt-BR no S24 | Alta | L0 decide; LiteRT como plano B |
| Contexto 4k do Nano | Média | `countTokens`, pacote reduzido, recusa → proxy |
| Cota por app / background bloqueado | Média | Serializar; só foreground; tratar `BUSY`/quota |
| RAM (~3,3 GB livres) e OOM | Alta | Tier SMALL 1 GB; checar RAM; nunca 4B |
| Bateria/thermal | Média | Ação explícita, bateria > 20%, cancelar, sem auto-análise |
| Download 1–3 GB | Média | Wi-Fi, progresso, retomada, checksum, apagar |
| Licença (Gemma Terms) | Média | Preferir Apache-2.0; se Gemma, passar termos e política |
| Drift de prompt proxy/app | Média | Módulo `core:coach-contract` + teste de hash |
| Duas rotas para manter | Média | Uma interface, um validador, um eval |
| Modelo atualiza e muda saída | Baixa | `model+version` no cache e na auditoria |
| NPU instável por driver | Média | GPU como default; NPU atrás de flag |

---

## 14. Anti-escopo

- Colocar “local” como `UpstreamProvider` do proxy.
- Empacotar modelo no APK.
- Usar MediaPipe LLM Inference.
- Ligar local por padrão antes do eval.
- Habilitar Nano sem `checkStatus()==AVAILABLE` no L0.
- Fixar Tier LARGE sem benchmark S24U no L3.
- Ligar local por padrão antes do eval.
- Rodar inferência local em background/análise automática.
- Adicionar llama.cpp **e** LiteRT-LM “por garantia”.
- Deixar a IA local decidir carga, pace, plano ou treino.
- Treinar/fine-tunar modelo nesta fase.
- Adicionar embeddings/busca semântica antes de L5.
- Commitar pesos, token, `.env`, `local.properties` ou dado de saúde.

---

## 15. Definition of Done (por fatia)

- [ ] Compila (`assembleDebug`) e release sem a dependência de debug.
- [ ] Testes novos e existentes verdes; `koverVerify` quando aplicável.
- [ ] `spotlessCheck`, `detekt` e `lint` sem erros.
- [ ] Eval da fatia executado e registrado.
- [ ] Docs atualizados (`PROGRESS.md`, `ROADMAP.md`, `ARCHITECTURE.md` e ADR 0084).
- [ ] Nenhum dado real no diff; nenhum payload em log.
- [ ] Nenhuma regra de treino, ciência ou schema existente alterada sem ADR.
- [ ] Fallback determinístico validado no aparelho.

---

## 16. Referências

- LiteRT-LM Android — https://developers.google.com/edge/litert-lm/android
- LiteRT-LM overview/benchmarks — https://developers.google.com/edge/litert-lm/overview
- LiteRT-LM repo — https://github.com/google-ai-edge/LiteRT-LM
- ML Kit GenAI — https://developers.google.com/ml-kit/genai
- ML Kit Prompt API — https://developers.google.com/ml-kit/genai/prompt/android/get-started
- ML Kit Structured Output — https://developers.google.com/ml-kit/genai/prompt/android/structured-output
- MediaPipe LLM (em modo manutenção) — https://ai.google.dev/edge/mediapipe/solutions/genai/llm_inference
- Google AI Edge Gallery — https://github.com/google-ai-edge/gallery
- llama.cpp Android — https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- ExecuTorch LlamaDemo — https://github.com/meta-pytorch/executorch-examples/tree/main/llm/android/LlamaDemo
- PocketPal AI — https://github.com/a-ghorbani/pocketpal-ai
- Tucano 2 — https://huggingface.co/blog/Polygl0t/tucano2
- Gemma Terms — https://ai.google.dev/gemma/terms

---

## 17. Anexo A — Checklist do L0 (para preencher na sessão)

```
[x] checkStatus: UNAVAILABLE  (09/12/2026, SM-S928B, AICore 26.11.12.4, Wi-Fi ligado)
[ ] baseModelName: ...............  (não alcançado — gate parou no checkStatus)
[ ] tokenLimit: ..................  (não alcançado)
[ ] features: ....................  (não alcançado)
[ ] warmupMs: ....................  (não alcançado)
[ ] countTokens(system+fatos): ...  (não alcançado)
[ ] RAM 3 amostras: 3.561.604 kB (run único; faixa 3,37–3,56 GB em 08–09/12)
[ ] chat: n/a — Nano indisponível
[ ] chat pt-BR: n/a
[ ] análise: 0/3 — Nano indisponível
[ ] 3 runs: n/a (run único: bateria 98%, 29,0°C)
[ ] Wi-Fi desligado: n/a (rodou COM Wi-Fi; UNAVAILABLE com rede descarta config defasada)
Decisão: [ ] Nano aprovado  [ ] Nano só chat  [x] Nano indisponível → LiteRT
```

## 18. Decisões em aberto (não bloqueiam L0)

1. Distribuição pública: BYOK, proxy autenticado ou híbrido?
2. O modo local exige um novo consentimento (v5) ou apenas aceite de licença/storage?
3. Tamanho máximo de modelo oferecido ao usuário (1 GB, 3 GB ou escolha)?
4. Seletor de modelo na UI ou modelo fixo por tier?
5. Local entra no `inputsHash` global ou apenas no cache do Coach?

---

## 19. Trilha de evidências e limites deste documento

**Versão:** 0.2 · **Data:** 09/12/2026 · correções da auditoria independente aplicadas
(C-01..C-45, T1–T10, D1–D15; veredito: aprovado com ressalvas).

Este documento é **pesquisa para auditoria**, não decisão. Para permitir que outro modelo
confronte os achados:

- Toda alegação tem um ID (`C-xx`) e um nível de evidência em `docs/archive/AUDITORIA_IA_LOCAL.md`.
- Números medidos no aparelho são reproduzíveis pelos comandos do Anexo B daquele documento.
  Em 09/12/2026 o aparelho não estava conectado (`adb devices` vazio); M1–M5 seguem como
  snapshot de 08/12 até o L0.
- Números de benchmark de modelo vêm de tabela oficial, com aparelho explícito (`*` S25 Ultra,
  `**` S26 Ultra) — extrapolação para o S24 Ultra é **estimativa (PARCIAL)** até o L3.
- `ResponseFormat` Kotlin existe desde **0.15.0** (exigir ≥0.15 no L3); MediaPipe LLM está em
  **modo manutenção** (não "deprecado").
- Shortlist verificada: Gemma 3 1B (Gemma Terms), Qwen2.5-1.5B (Apache-2.0),
  Gemma 4 E2B (Apache-2.0, só se benchmark S24U confirmar). Qwen3/Qwen3.5, LFM3-1.7B-BR,
  `S5-nano`, `Guará 0.8B`, 77,3% leaderboard e relatos Adreno/Q4_K_M são **não verificáveis**
  e estão fora da decisão. Tucano 2 só condicional (GGUF + licença a verificar).
- Room atual é **v27** (migração L3: 26→27, aditiva), não v22.
- A existência de `com.google.android.feature.AICORE_QC_SM8650` **não prova** que a API
  `genai-prompt` funciona no S24 Ultra: a tabela oficial do ML Kit lista S25/S26. Essa é a
  tensão número 1 da auditoria.
- A conta de latência (§3.3) é **faixa (I)**, derivada de prefill/decode oficiais com premissas
  explícitas (≈1.500 tokens de entrada, ≈400 de saída, ≈1,6 chars/token em pt-BR; +30–60%
  se 2.500 in ou 2,0 chars/token).
- Nada aqui altera motor, ciência, schema ou o contrato do Coach.

## 20. Registro de pesquisa (08/12/2026)

Consultas feitas e fontes efetivamente abertas (para o auditor refazer o caminho):

| Tema | Fonte aberta | Nível |
|---|---|---|
| LiteRT-LM Android/Kotlin | `developers.google.com/edge/litert-lm/android` | P |
| Benchmarks por aparelho | `developers.google.com/edge/litert-lm/overview` | P |
| LiteRT-LM repo/versões | `github.com/google-ai-edge/LiteRT-LM` | P |
| ML Kit GenAI (aparelhos, cota, contexto) | `developers.google.com/ml-kit/genai` | P |
| Prompt API (status, download, warmup) | `developers.google.com/ml-kit/genai/prompt/android/get-started` | P |
| Structured output (`@Generable`) | `developers.google.com/ml-kit/genai/prompt/android/structured-output` | P |
| Deprecação do MediaPipe LLM | `ai.google.dev/edge/mediapipe/solutions/genai/llm_inference` | P |
| llama.cpp Android | `github.com/ggml-org/llama.cpp/blob/master/docs/android.md` | P |
| ExecuTorch LlamaDemo | `github.com/meta-pytorch/executorch-examples` | P |
| Gallery / PocketPal / Arm AI Chat | Play Store + repositórios | P/S |
| Tucano 2 | `huggingface.co/blog/Polygl0t/tucano2` + arXiv 2603.03543 | P/S |
| Licenças Gemma | `ai.google.dev/gemma/terms` + agregadores | P/S |
| Benchmarks de terceiros (llama.cpp/Adreno, tok/s) | blogs, discussions, leaderboards | **S** |
| Gemini Nano no S24 / Android 17 `android.ai.inference` | blogs e agregadores | **S** |
| Estado do aparelho | `adb` (ver Anexo B da auditoria) | **M** |

## 21. Próximo passo

1. **L5 fechado em 10/12/2026** (sem acessibilidade): roteamento local com E2B
   validado no S24U, default do E2B decidido (1B) e RNF-01 reavaliado.
2. **Acessibilidade:** TalkBack/200% e goldens só com novo aval do usuário 0.
3. **Default da flag (decidido em 10/12/2026):** `-PcoachLocalRouting` passa a
   default on; modelo instalado + switch → local primeiro, sem modelo →
   proxy/determinístico. `-PcoachLocalRouting=false` é o kill switch e o token
   continua opcional para o fallback de nuvem.

O PRD não autoriza dependência nova, módulo novo, migração ou mudança de
contrato sem ADR.

## 22. Emenda ADR 0097 — Coach Livre local-first (aceito em 23/12/2026; modo local entregue; nuvem ADR 0099 a implementar)

O [ADR 0097](adr/0097-coach-livre-local-first-tools-open-chat.md) e o
[plano de reformulação](PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md) substituem o papel do
modo local descrito acima no novo fluxo do Coach:

- **Modo local (entregue) e modo nuvem (ADR 0099):** no modo LOCAL o modelo local responde
  toda a conversa no aparelho, com ferramentas read-only tipadas sobre todos os dados locais
  (15 ferramentas, paginação/tetos e denylist: sem GPS/lat-lon, serial FIT/`deviceName`/arquivo
  bruto, foto/path, peso como base de cálculo, lixeira, stores internos), sem proxy/DeepSeek e
  sem rede no fluxo; sem modelo instalado/falha, ficam o determinístico + instalar modelo. O
  [ADR 0099](adr/0099-coach-livre-deepseek-cloud.md) (aceito em 26/12/2026) adiciona o modo
  NUVEM opcional com a DeepSeek via proxy existente (`POST /api/v1/coach/livre/chat`, rota a
  implementar no CP-03; function calling nativo, modelo `deepseek-flash` non-thinking explícito
  pinado no servidor); o local volta a ser opção/fallback, o default de preferência é LOCAL até o
  flip nomeado pós-CP-08 + aceite, e o soak D-05/D-13 foi cessado em 26/12/2026
  (`infra/coach-proxy` permanece produção).
- **Default e requisitos:** default capaz condicionado ao spike CL-01 (Gemma 4 E2B ou
  candidato melhor com artefato/SHA/licença fechados; 1B só modo leve explícito); requisito
  mínimo de aparelho e texto de indisponibilidade declarados (tiers OFF/SMALL podem ficar
  sem chat de IA). O spike mede as 15 descrições reais, tool calling, matriz
  `enableResponseFormat`×tools×GPU/CPU, stateless×persistente, streaming, contagem de tokens
  pré-envio, latência/RAM/térmico/offline, com gates pré-registrados e consequência escrita.
- **Privacidade/consentimento:** o modo local dispensa consentimento v4 de nuvem (ativação
  local + licença do modelo); retenção local até apagar com opt-in explícito (D-06; legado
  mantém TTL 90/180); logs sem payload; `traceJson` mínimo (ferramenta + contagem + bucket
  de período); export/delete/reset cobrem a cópia local. O modo nuvem exige
  consentimento/ativação explícito e versionado DP-16 (recusar/revogar volta a LOCAL); a
  retenção no provedor é desconhecida (DP-18); waiver single-tenant (DP-17); `COACH_PROXY_TOKEN`
  é segredo compartilhado extraível com rotação (DP-19); teto de custo por resposta (DP-20); o
  consentimento v4 legado não retorna.
- **Contrato/arquitetura:** `core:coach-contract` mantém prompt novo + descrições/versão; o
  proxy continua compilando o contrato compartilhado para a rota nova (D-10 superseded pelo
  ADR 0099); persistência Room v34 aditiva (`traceJson`, origins `CHAT`/`CHAT_SUMMARY`), turnos
  `CHAT` com `inputsHash = NULL` e sem dedup por hash; retenção/privacy em D-06/D-11/D-15; sem
  schema novo para a nuvem.
- **Roteiro:** CL-00..CL-09 executados no modo local (documentação, spike, gateway, contrato
  puro, engine + persistência, VM + fluxos, UI chat-first, fatia local/remoção da UI legada e
  eval final on-device). **Nuvem (ADR 0099):** CP-00b (docs), CP-03-pre (proxy verde), CP-01
  (spike DeepSeek go/no-go), CP-02 (contrato puro), CP-03 (rota NDJSON), CP-04a1/a2/b
  (interface/engine/streaming), CP-05a/b (roteamento/UI; default LOCAL), CP-06a (contexto/cache),
  CP-07 (guardião D-03 com buffer), CP-08 (eval/deploy/smoke/aceite), flip do default e CP-09
  (fechamento). O soak de retirada de proxy/token foi cessado; limpeza de legado/
  `COACH_LOCAL_ROUTING` só com inventário e fatia próprios (CP-09 ou posterior). O restante
  deste PRD permanece como registro histórico do modo local legado; onde conflitar com os ADRs
  0097/0099, prevalecem os ADRs.
