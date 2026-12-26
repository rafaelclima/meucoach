# ADR 0084 — IA local no aparelho (Coach offline)

**Status:** Aceito em 09/12/2026; L4/L4.1 fechados e L5 fechado em 10/12/2026
sem acessibilidade (estruturado 20/20, roteamento local com E2B medido, default
do E2B decidido, RNF-01 reavaliado). **L5.1 (10/12/2026):** roteamento local
por padrão — modelo instalado + switch → aparelho; sem modelo → proxy/determinístico;
`-PcoachLocalRouting=false` é kill switch.
**Substituído no novo fluxo por:** ADR 0097 (23/12/2026) — histórico: o local virou o único motor
de IA do Coach Livre; default capaz condicionado ao CL-01; infraestrutura local, download,
checksum e proveniência reaproveitados (implementado em CL-01..CL-09).
**Emendado por:** ADR 0099 (aceito em 26/12/2026) — o local **volta a ser opção/fallback** ao lado
do modo nuvem DeepSeek (D1/D2 revistos): o roteamento novo é preferência de runtime AUTO/LOCAL +
sonda de disponibilidade local, com **default LOCAL** até o flip nomeado pós-CP-08 + aceite;
`COACH_LOCAL_ROUTING` não governa o novo roteamento e fica intocada até CP-09.
**Data:** 2026-12-09
**Escopo:** `core:domain/coach`, `core:data/coach`, `core:coach-contract`, `app/coach`, `app/ui/coach`,
`app/ui/data`, `infra/coach-proxy` (prompts compartilhados) e o harness de eval. Sem schema novo
nesta decisão (migração 26→27 só no L3, aditiva e testada).
**Relacionados:** ADR 0002 (local-first), ADR 0004 (motor determinístico), ADR 0051 (proxy stateless),
ADR 0073 (DeepSeek/upstream), ADR 0078 (leitura ampliada + `factsUsed`), ADR 0081 (aplicar treino),
`docs/PRD_IA_LOCAL.md` v0.2, `docs/archive/AUDITORIA_IA_LOCAL.md` (veredito: aprovado com ressalvas).
**Decisão do usuário 0 (08/12/2026):** alvo é **qualquer Android moderno**; objetivo é IA local para
não pagar token por usuário, começando pelo **probe do Gemini Nano/AICore no S24 Ultra**.

---

## 1. Contexto

1. O token do proxy (`COACH_PROXY_TOKEN` via `BuildConfig`, `AppModule.provideCoachApi`) não escala
   para distribuição: quem descompilar o APK extrai o token e queima a cota.
2. A tabela oficial do ML Kit lista S25/S26 e **não** lista o S24 — a flag
   `AICORE_QC_SM8650` não prova suporte a `genai-prompt`. Só o probe L0 decide (T1).
3. Benchmarks oficiais LiteRT-LM são por aparelho: linhas S25/S26 são **estimativa** para S24U (T2).
4. Shortlist verificada em fonte primária (09/12/2026): Gemma 3 1B (Gemma Terms), Qwen2.5-1.5B
   (Apache-2.0), Gemma 4 E2B (Apache-2.0, só se benchmark S24U confirmar). Qwen3/Qwen3.5,
   LFM3, S5-nano, Guará, leaderboard 77,3% e relatos Adreno/Q4_K_M estão **fora da decisão**.
5. O S24U medido reporta ~11,35 GB úteis — o piso LARGE de 12 GB o excluiria. Piso corrigido para 10 GB.

## 2. Decisão

| # | Decisão | Estado |
|---|---|---|
| D1 | Local é **transporte de `CoachApi`**, não `UpstreamProvider` | manter |
| D2 | Roteamento `local → proxy → determinístico` | manter |
| D3 | **Tiers por aparelho** (OFF/NANO/SMALL/LARGE; LARGE ≥10 GB + ≥4 GB livres; SMALL ≥6 GB + ≥2 GB) | ajustar (piso) |
| D4 | **L0 = probe Nano primeiro**; sem `AVAILABLE` não há Tier Nano | manter |
| D5 | LiteRT-LM (Maven ≥0.15.0) é o caminho portátil | manter |
| D6 | llama.cpp só se pt-BR nativo exigir GGUF verificado | manter |
| D7 | **Nunca** empacotar modelo no APK | manter |
| D8 | Modelo é download explícito (Wi-Fi, checksum, licença, apagar) | manter |
| D9 | Inferência local **só em foreground**, sob ação do usuário | manter |
| D10 | Prompts e JSON Schema em `core:coach-contract` (JVM puro) | **implementado no L4; projeção local plana no L4.1** |
| D11 | `factsUsed` como enum dinâmico dos IDs do turno | **provado com E2B no L4**; o 1B não sustenta o contrato e segue no proxy |
| D12 | Validador e motor **inalterados** (ADR 0078) | manter |
| D13 | Cache/auditoria com `transport+model+version` | **implementado e validado no L5** (`transport`/`model` gravados e selo na UI) |
| D14 | Sem IA local para `REPLAN_SUGGEST` | manter |
| D15 | Badge "Respondido no aparelho (sem envio nesta resposta — verificado no L3)" | **implementado e validado no L5** (No aparelho/Na nuvem); acessibilidade adiada |

Regras de roteamento (§6.3 do PRD v0.2): `NANO` faz análise só se `countTokens ≤ limit`;
`RUN_ANALYSIS`/`APPLY` no Nano só se couber; `REVIEW`/`REPLAN_SUGGEST` seguem no proxy;
falha local não consome tentativa do proxy; uma inferência por vez; cancela ao sair da tela.

## 3. Alternativas avaliadas

| Alternativa | Por que não |
|---|---|
| "Local" como `UpstreamProvider` do proxy | O modelo roda no app; o proxy é remoto por definição |
| Chave OpenRouter/BYOK no APK | Segredo distribuído; troca exige release; atrito de UX |
| Modelo local já no MVP (sem probe/eval) | Tamanho, bateria e pt-BR não validados; risco de alucinação |
| MediaPipe `tasks-genai` | Em modo manutenção; sem features novas — migrar para LiteRT-LM |
| Empacotar pesos no APK | Tamanho, Play, atualização independente |
| ExecuTorch/ONNX/MLC/MNN agora | Ecossistema menor ou conversão pesada; reavaliar se LiteRT falhar (D5) |
| NPU como default | Driver/OEM instável; GPU default, NPU atrás de flag |
| Inferência em background | Bloqueada pelo AICore (C-34) + bateria |

## 4. Consequências

### 4.1 Positivas

- Coach funcional sem token em aparelhos compatíveis; custo marginal local ≈ zero.
- Privacidade real no modo local (sem rede nesta resposta — a verificar no L3 com Wi-Fi desligado).
- Paridade de contrato: mesmo validador, mesmo fallback, mesma autoridade do motor.
- Distribuição desacoplada do token compartilhado (sem loja com token no APK).

### 4.2 Negativas / limites

- S24 fora da lista oficial do Nano: Tier 1 pode cair no L0 → LiteRT vira o caminho.
- Download 1–3 GB, bateria/thermal, contexto Nano ~4k e cota por app limitam o uso.
- Gemma 1–3n exige aceite dos Gemma Terms + Notice; preferir Apache-2.0 quando houver paridade.
- Duas rotas para manter (uma interface, um validador, um eval).
- O 1B não sustenta o contrato estruturado (seções vazias/loops); o E2B é o único
  candidato a ANALYSIS/APPLY local. No L4 ele ficou em 5/20 no estruturado puro;
  o L4.1 trocou o array de seções por campos planos e mediu de novo.
- O formato local plano exige um adaptador de transporte: o modelo escreve
  campos fixos, não `sections`. O contrato canônico continua no parser e no
  validador, mas há uma tradução explícita entre os dois.

### 4.3 Resultado L4 (09/12/2026)
- **Contexto real:** Gemma 3 1B `maxContextTokens = 4096`, análise medida em
  1.031–1.196 tokens de prefill; o 1B gira/repete no schema estruturado.
  Gemma 4 E2B genérico: 4.096 tokens de metadata (dynamic), prefill 768–1.196,
  decode 59–348, contexto 843–1.517. O arquivo `-gpu` do E2B falha no GPU do
  S24U (`Cannot convert non-bitmap LogitMask to Bitmap`); o genérico funciona
  com `ResponseFormat.json`, a 16,7–33,9 tok/s e 10–19 s por análise.
- **Eval 30+30 (S24U, E2B no GPU):** F1d 23 válidos / 4 fallback / 3 inválidos;
  F2d 22 / 0 / 8; **0 número inventado passando**; máximos 19,5 s (análise) e
  32,0 s (apply) < 120 s; sem OOM. Reproduzido três vezes (12:32, 15:08 e 15:20);
  o `l4-summary.json` final registra `gate: true` e `inventedNumbers: 0`.
  Estruturado puro: ANALYSIS 3/10 + APPLY 2/10.
- **Decisão:** o gate literal de 30 cenários foi cumprido, mas a qualidade
  estruturada ainda não justifica ligar a flag. `structuredAnalysis` só libera
  o E2B no LARGE; o 1B continua o default baixável e ANALYSIS/APPLY com ele
  seguem no proxy. A flag `-PcoachLocalRouting` continua default off.

### 4.4 Resultado L4.1 — qualidade estruturada

- **Diagnóstico (raw do L4):** 11 das 15 falhas estruturadas eram uma seção
  vazia/placeholder no array `sections` (o parser rejeita e cai no proxy); as
  outras 4 eram pace (`6,15` com vírgula decimal ou pace calculado/arredondado
  fora do pacote). O formato de array de objetos induzia o modelo a preencher
  três slots com um placeholder vazio.
- **Correção (transporte/prompt/schema, sem tocar validador/motor):** projeção
  local plana (`CoachResponseSchemas.localAnalysis`) com `factUsed` único
  (string, não array), `title`, `body`, três campos fixos e `suggestedAction`;
  títulos canônicos recolocados por `CoachLocalAnalysisAdapter` antes do parser.
  O array enum `factsUsed` fazia o LLGuidance falhar no S24U com
  `token "<pad>" doesn't satisfy the grammar` ao tentar um segundo ID; a string
  única elimina o caminho. Prompt com exemplo curto, `allowedPaces` tipado no
  payload e proibição de calcular, arredondar ou escrever pace por extenso.
  Um segundo passe com `LOCAL_REPAIR` quando o primeiro vem com campo vazio,
  JSON inválido, pace fora dos fatos ou pace por extenso; retry nativo com seed
  43 quando o sampler falha. `VERSION` 2.
- **Medição no S24U (09/12/2026, E2B no GPU):** eval só com os 20 cenários
  ANALYSIS+APPLY: F1d 10/10 (R01–R10), F2d 10/10 (A01–A10), 0 fallback,
  0 falha, **0 número inventado passando**, `structured.gate: true`.
  F1d 8,4–31,0 s (R08 com reparo de pace), F2d 10,7–16,0 s; warmup 4,6 s;
  `totalMs` 285,0 s; bateria 75→75%, 34,2→34,9 °C, 4,58→3,76 GB livres;
  sem OOM. Uma execução intermediária travou no callback nativo após
  `LiteRtLmJniException` e exigiu reboot do S24U (dados/modelo preservados);
  o eval final rodou limpo. Registro em `filesDir/coach-eval/l4-summary.json`
  (`structured`), `f1d-results.md` e `f2d-results.md`.
- **Decisão:** o gate estruturado foi cumprido (20/20, 0 número inventado);
  a flag `-PcoachLocalRouting` continua **default off** até a validação do
  APK com a flag e a decisão de default no L5. O E2B segue como candidato
  LARGE explícito; o 1B continua o default baixável.

### 4.5 Resultado L5 — roteamento local com E2B (10/12/2026)

- **APK de validação:** `:app:assembleDebug -PcoachLocalRouting=true` com token,
  instalado por cima do app (dados e modelos preservados). Gemma 4 E2B genérico
  (2.588.147.712 B) selecionado no picker + switch ligado; o 1B segue instalado.
- **Medição no S24U (GPU):** APPLY 15,6 s, ANALYSIS 9,8 s e FREE_ANSWER (CHAT)
  5,5 s; `transport=local`, `model=gemma4-e2b-it` e selo “No aparelho · Gemma 4
  E2B” nos três; nenhum fallback para o proxy. `chat_turns` gravou
  `transport=local`/`model=gemma4-e2b-it`.
- **Sem rede:** com Wi-Fi/dados desligados (`ping` sem rota), um FREE_ANSWER
  local respondeu em 10,1 s com o mesmo selo.
- **Recursos:** bateria 100→100% (USB), 26,8→29,5 °C, `MemAvailable`
  3,39→3,13 GB, PSS 2,62 GB; sem OOM.
- **Default:** o 1B continua o download padrão; o E2B é escolha explícita no
  picker. `CoachModelCatalogTest` fixa a decisão. À época, a flag ainda era
  default off; a L5.1 a tornou default on (ver 4.7).

### 4.6 RNF-01 — reavaliação

- **Delta nativo arm64:** 20.429.992 B (19,48 MiB): `liblitertlm_jni` 10,86 MB
  + `libLiteRt` 5,94 MB + acelerador GPU 3,42 MB + `liblitert_jni` 0,22 MB.
- **CPU-only:** sem `libLiteRtClGlAccelerator.so`, o runtime cai para
  17.014.584 B; ainda acima de 15 MB e com latência pior. Não adotado.
- **R8:** o trial com `isMinifyEnabled=true`/`isShrinkResources=true` gerou um
  APK de 52.054.642 B (vs 110.742.312 B), mas o release crashou no JNI do
  LiteRT (`nativeCreateConversation`, `mid == null`); revertido. Habilitar R8
  exige keep rules e nova validação no aparelho.
- **Decisão:** manter o runtime oficial/GPU e o desvio de RNF-01 registrado;
  reavaliar com R8 validado, dynamic feature ou runtime menor.

### 4.7 Decisão de produto — roteamento local por padrão (10/12/2026)

- **Regra:** modelo instalado + switch ligado → tenta o aparelho primeiro;
  sem modelo → proxy/determinístico. O token continua opcional e só habilita
  o fallback de nuvem.
- **Build:** `COACH_LOCAL_ROUTING` default `true`; `-PcoachLocalRouting=false`
  é o kill switch de emergência. `install.sh` passa `-PcoachLocalRouting` com
  default `true`, aceita `COACH_LOCAL_ROUTING=false` e valida o valor.
- **Runtime:** `AppModule` cria o `RoutingCoachApi` no default; o
  `CoachTierPolicy`/`DeviceCoachCapabilitySource` decide `OFF` (sem modelo,
  sem switch ou aparelho incompatível) e o roteamento cai no proxy.
  `REPLAN_SUGGEST` continua sempre remoto; ANALYSIS/APPLY locais continuam
  exigindo LARGE + `structuredAnalysis` (E2B).
- **Validação:** `:app:assembleDebug` verde; `RoutingCoachApiTest` e
  `CoachTierPolicyTest` verdes; APK debug com a flag `true` instalado no S24U.

## 5. Rollout (gates)

- **L0 — Probe Nano:** `genai-prompt:1.0.0` só em `debugImplementation`; `checkStatus`,
  `getBaseModelName/getTokenLimit/getAvailableFeatures`, `warmup`, `countTokens`, chat pt-BR,
  3× análise `@Generable` validada, 3 runs bateria/thermal, Wi-Fi desligado, RAM em 3 momentos.
  Go: `AVAILABLE`, `tokenLimit ≥ 2048`, chat < 8 s, análise ≥ 2/3 válidas, 0 número inventado.
- **L1 — Roteamento + capability:** `RoutingCoachApi`, tiers, Hilt, feature flag (default remoto).
- **L2 — Nano para chat:** `MlKitCoachApi` em `EXPLAIN`/`FREE_ANSWER`; badge; eval 30 cenários
  (≥25/30 válidos).
- **L3 — LiteRT-LM + download:** `litertlm-android ≥0.15.0`, `Engine/Conversation/Flow`, GPU→CPU,
  `CoachModelStore` (WorkManager, Range, SHA-256), migração aditiva 26→27, teste sem rede.
- **L4 — Análise local · implementado em 09/12/2026:** `ResponseFormat.json` + `factsUsed` enum;
  `core:coach-contract` no proxy e no app; eval ≥20/30 válidos (F1d 23/30, F2d 22/30),
  0 número inventado, timeout 120 s com streaming. Ressalva: estruturado puro 5/20;
  a flag segue off e o E2B é o único modelo com `structuredAnalysis`.
- **L4.1 — Qualidade estruturada · implementado em 09/12/2026:** projeção plana
  (`factUsed` único + 3 campos fixos), `allowedPaces`, reparo e retry de seed;
  eval estruturado 20/20, 0 número inventado; parser/validador/motor intactos.
  Flag default off; decisão de default no L5.
- **L5 — Privacidade/polimento · fechado em 10/12/2026 (sem acessibilidade):**
  escolha entre Gemma 3 1B e Gemma 4 E2B, “Dados e serviços”, badge de
  procedência (`local`/`proxy`) nos cards e histórico, `docs/PRIVACY.md`,
  export/delete por modelo. APK com `-PcoachLocalRouting=true` validado no
  S24U com E2B + switch: APPLY/ANALYSIS/FREE_ANSWER locais (15,6/9,8/5,5 s),
  selo e `chat_turns` locais, FREE_ANSWER sem rede. O 1B continua o default e
  o E2B é escolha explícita. RNF-01 reavaliado (R8/CPU-only não fecham o delta
  nativo). **Acessibilidade (TalkBack/200%) adiada por decisão do usuário 0.**

Cada fatia: `assembleDebug` + `check` + `spotlessCheck` + `koverVerify` verdes; release sem
dependência de debug; nenhum dado real no diff; fallback determinístico validado no aparelho.

## 6. Registro

- PRD: `docs/PRD_IA_LOCAL.md` v0.5 (L4 implementado; Anexo A preenchido em 09/12/2026).
- **Resultado L0 (09/12/2026, SM-S928B, AICore 26.11.12.4, Wi-Fi ligado): `checkStatus == UNAVAILABLE`.**
  T1 resolvida por medição: a flag `AICORE_QC_SM8650` não libera a `genai-prompt` no S24U.
  Caminho Nano cai neste aparelho; L2 (Nano para chat) **pulado**; LiteRT-LM é o caminho local
  (Tier SMALL primeiro). Ramo `NANO` do roteamento mantido só para portabilidade (S25+).
- **L3 (09/12/2026):** `litertlm-android 0.20.1` + `uses-native-library` opcional;
  `LiteRtLocalEngine` (GPU→CPU, uma inferência, `Flow`) e `LiteRtCoachApi` (mesmo JSON do proxy,
  `ResponseFormat.json`, timeout 30/120 s, falha vira `IOException`); `CoachModelStore` +
  `CoachModelDownloadWorker` (WorkManager foreground, Wi-Fi, `Range`, SHA-256, espaço ×1,5,
  `filesDir`, apagar); tela Dados → Coach offline; migração 26→27 aditiva e testada; roteamento
  ligado ao LiteRT pela flag. **Gate no S24U:** warmup 6,9–7,3 s; explicação 3,9–6,1 s
  (2/3 válida; uma barrada pelo validador e caiu no fallback); chat 3,3–5,3 s (3/3 válido);
  GPU; sem OOM; download real com progresso/SHA/delete; fallback determinístico sem
  modelo. Delta arm64 20,4 MB (desvio de RNF-01 registrado; RNF-02 exclui LiteRT de x86_64).
  A flag continua default off até o eval do L4.
- **L4 (09/12/2026):** `core:coach-contract` (prompts/schemas/VERSION, fingerprint);
  proxy compila a mesma pasta; app injeta o contrato em `CoachLocalPrompts` e
  inclui `VERSION` no `inputsHash`; schema local com `factsUsed` primeiro/enum,
  `sections` 3–4, `suggestedAction`; payload compacto, temperature 0, seed 42,
  repetition/no-repeat, parada antecipada e `ThinkingConfig` desligado; modelo
  real no log; correção do `close()` após `initialize()` falho. **Contexto medido:**
  1B 4.096 tokens; E2B genérico 4.096 (dynamic), GPU, 2.588.147.712 B (Apache-2.0);
  arquivo `-gpu` falha no Adreno. **Eval 30+30:** F1d 23/4/3, F2d 22/0/8; 0 número
  inventado; máximos 19,5 s/32,0 s; sem OOM; estruturado puro 5/20. `structuredAnalysis`
  só libera E2B no LARGE; flag default off.
- **L4.1 (09/12/2026):** `localAnalysis` plano com `factUsed` único (string), três
  campos fixos e `suggestedAction`; adapter recoloca `sections`/`factsUsed` antes
  do parser; `LOCAL_REPAIR` + retry nativo com seed 43; `VERSION` 2. O array enum
  `factsUsed` falhava no LLGuidance (`token "<pad>" doesn't satisfy the grammar`)
  ao tentar um segundo ID. **Eval estruturado (S24U, E2B no GPU):** 20/20 válidos
  (F1d 10/10, F2d 10/10), 0 fallback/0 falha, 0 número inventado,
  `structured.gate: true`; máximos 31,0 s/16,0 s; sem OOM. Flag continua default off.
- **L5 parcial (09/12/2026):** escolha de modelo (1B × E2B) com tamanho/licença/
  capacidade, apagar por modelo; Perfil → “Dados e serviços”; `CoachProvenance`
  carimbado pelo `RoutingCoachApi`, propagado pelo validador e gravado em
  `chat_turns.transport/model`; selo “No aparelho · <modelo>”/“Na nuvem” nos
  cards e no histórico; `docs/PRIVACY.md` e copy de export/delete/reset.
  Acessibilidade adiada por decisão do usuário 0.
- **Correção pós-L5 (09/12/2026):** `CoachSessionAnswer` passou a derivar a
  allow-list do `ASK_SESSION` dos valores tipados e da `WorkoutStructure`
  (aquecimento, blocos, recuperação, soltura) e dos números que o motor
  renderiza no rationale, fechando o falso positivo “duração não planejada”
  em 1/8/9 min. `CoachResponseValidator`, motor e prescrição intactos
  (D12); a resposta da IA continua rejeitada se citar número fora da sessão.
  No caminho remoto direto (flag off), `HttpCoachApi` passou a carimbar
  `proxy` + `model` do envelope upstream; o selo do L5 não foi redesenhado.
  **Medição no S24U (10/12/2026):** “próximo treino” e “treino de hoje”
  aceitaram 8/1/9 min e 6 × 20 s, com `transport=proxy`,
  `model=deepseek-flash`, zero `free answer rejected`; “treino de amanhã”
  caiu no copy local de descanso (sexta sem sessão), não em fallback.
- **L5 final (10/12/2026):** APK com `-PcoachLocalRouting=true` e token,
  instalado por cima do app; E2B genérico + switch. APPLY 15,6 s, ANALYSIS
  9,8 s e FREE_ANSWER 5,5 s no GPU; `transport=local`, `model=gemma4-e2b-it`
  e selo “No aparelho · Gemma 4 E2B” nos três, sem fallback para o proxy.
  FREE_ANSWER com Wi-Fi/dados off e `ping` sem rota respondeu em 10,1 s.
  Bateria 100→100% (USB), 26,8→29,5 °C, `MemAvailable` 3,39→3,13 GB, sem OOM.
  Default mantido no 1B; E2B explícito no picker (`CoachModelCatalogTest`).
  RNF-01 reavaliado: runtime arm64 20.429.992 B; CPU-only 17.014.584 B; R8
  reduziu o APK total mas crashou no JNI do LiteRT e foi revertido. A flag
  continua default off; acessibilidade segue adiada.
- Auditoria: `docs/archive/AUDITORIA_IA_LOCAL.md` — C-01..C-45 com fonte/data de acesso; T1–T10 mitigadas;
  S-claims sem fonte primária removidas da decisão.
- Fontes primárias (acesso 09/12/2026): ML Kit GenAI + Prompt get-started + Structured Output;
  LiteRT-LM Android + overview (benchmarks S24U/S25U/S26U) + releases 0.20.1; `gallery`,
  `PocketPal`, `llama.cpp android.md` (Arm AI Chat); Gemma Terms + HF
  `litert-community/gemma-4-E2B-it-litert-lm` commit `2e12bfd…` (Apache-2.0) e
  `litert-community/Gemma3-1B-IT`; HF `Qwen2.5-1.5B` (Apache-2.0) + blog Tucano 2;
  código (`AppModule`, `CoachApi`, `CoachResponseValidator`, `MeuCoachDatabase` v27,
  `Main.kt` proxy, `LiteRtLocalEngine`/`LiteRtCoachApi` 0.20.1).
