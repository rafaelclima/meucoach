# ADR 0084 — IA local no aparelho (Coach offline)

**Status:** Aceito em 09/12/2026 (decisão arquitetural; ativação por tier só após gates L0–L5).
**Data:** 2026-12-09
**Escopo:** `core:domain/coach`, `core:data/coach`, `app/coach`, `app/ui/coach`, `app/ui/data`,
`infra/coach-proxy` (somente leitura de prompts) e módulo novo `core:coach-contract`. Sem schema novo
nesta decisão (migração 26→27 só no L3, aditiva e testada).
**Relacionados:** ADR 0002 (local-first), ADR 0004 (motor determinístico), ADR 0051 (proxy stateless),
ADR 0073 (DeepSeek/upstream), ADR 0078 (leitura ampliada + `factsUsed`), ADR 0081 (aplicar treino),
`docs/PRD_IA_LOCAL.md` v0.2, `docs/AUDITORIA_IA_LOCAL.md` (veredito: aprovado com ressalvas).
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
| D10 | Prompts e JSON Schema em `core:coach-contract` (JVM puro) | manter |
| D11 | `factsUsed` como enum dinâmico dos IDs do turno | manter com ressalva (provar `ResponseFormat` no L4; fallback no validador) |
| D12 | Validador e motor **inalterados** (ADR 0078) | manter |
| D13 | Cache/auditoria com `transport+model+version` | manter |
| D14 | Sem IA local para `REPLAN_SUGGEST` | manter |
| D15 | Badge "Respondido no aparelho (sem envio nesta resposta — verificado no L3)" | ajustar (condição) |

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
- Em 09/12/2026 o aparelho não estava conectado (`adb devices` vazio): M1–M5 seguem como
  snapshot de 08/12 até o L0.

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
- **L4 — Análise local:** `ResponseFormat.json` + `factsUsed` enum; `core:coach-contract` no proxy
  e no app; eval ≥20/30 válidos, 0 número inventado, timeout 120 s com streaming.
- **L5 — Privacidade/polimento:** consentimento/licença, Data Safety, TalkBack/200%, export/delete.

Cada fatia: `assembleDebug` + `check` + `spotlessCheck` + `koverVerify` verdes; release sem
dependência de debug; nenhum dado real no diff; fallback determinístico validado no aparelho.

## 6. Registro

- PRD: `docs/PRD_IA_LOCAL.md` v0.4 (L3 implementado; Anexo A preenchido em 09/12/2026).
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
- Auditoria: `docs/AUDITORIA_IA_LOCAL.md` — C-01..C-45 com fonte/data de acesso; T1–T10 mitigadas;
  S-claims sem fonte primária removidas da decisão.
- Fontes primárias (acesso 09/12/2026): ML Kit GenAI + Prompt get-started + Structured Output;
  LiteRT-LM Android + overview (benchmarks S24U/S25U/S26U) + releases; `gallery`, `PocketPal`,
  `llama.cpp android.md` (Arm AI Chat); Gemma Terms + HF `gemma-4-E2B` (Apache-2.0);
  HF `Qwen2.5-1.5B` (Apache-2.0) + blog Tucano 2; código (`AppModule`, `CoachApi`,
  `CoachResponseValidator`, `MeuCoachDatabase` v26, `Main.kt` proxy).
