# AUDITORIA — PRD de IA Local no Aparelho

**Versão:** 0.1 · **Data:** 08/12/2026 · **Objeto auditado:** `docs/PRD_IA_LOCAL.md`
**Status:** aguardando auditoria independente. **Nenhum ADR foi criado e nada foi implementado.**
**Regra de ouro:** o auditor não confia neste documento; ele reproduz, confronta e derruba o
que não se sustentar. O produto é o **veredito por alegação**, não a concordância.

---

## 1. Objetivo da auditoria

Verificar se as conclusões do PRD resistem a escrutínio independente antes de virarem ADR e
código. Em especial:

1. O PRD afirma que **Gemini Nano pode ser o caminho mais barato** no S24 Ultra. A tabela
   oficial do ML Kit não lista o S24. **Essa contradição precisa ser resolvida ou explicitada
   como desconhecida.**
2. O PRD afirma que **LiteRT-LM + Gemma 1B/3n** é o caminho portátil viável. Os números de
   benchmark são oficiais, mas parte deles é de **outro aparelho** (S25/S26). A extrapolação
   para o S24 Ultra precisa ser marcada como estimativa ou refeita.
3. O PRD cita modelos e versões de 2026 (`Gemma 4 E2B`, `Qwen 2.5/3.5`, `LFM3-1.7B-BR`,
   `Tucano 2`, `S5-nano`, `Guará 0.8B`). Parte veio de **fonte secundária**. Nenhum deles pode
   sustentar decisão sem confirmação em fonte primária.
4. O PRD propõe que IA local seja **transporte de `CoachApi`**, não `UpstreamProvider`.
   Verificar se essa leitura do código está correta.
5. O PRD afirma que o token do proxy no APK **não escala para distribuição**. Verificar no
   código e no processo de build.

---

## 2. Escopo

### Dentro

- Conferir cada alegação do ledger (§5) e classificar o veredito.
- Reproduzir os fatos do aparelho (Anexo B).
- Abrir as fontes primárias citadas e confirmar número, versão, data e licença.
- Apontar extrapolações indevidas, números sem fonte e decisões que dependem de alegação fraca.
- Propor correções textuais no PRD (sem editar código).

### Fora

- Implementar probe, dependência, módulo, migração ou UI.
- Criar ADR.
- Rodar eval de modelo ou baixar pesos.
- Alterar o PRD, `PROGRESS.md` ou qualquer arquivo do app. **A auditoria produz um relatório;
  quem aplica as correções é a sessão seguinte.**

Se o auditor quiser rodar o probe do Nano (L0), isso é uma **fatia de implementação** e deve ser
pedida separadamente; não faz parte do veredito documental.

---

## 3. Níveis de evidência

| Nível | Significado | Regra |
|---|---|---|
| **M** | Medido neste aparelho via `adb`/leitura direta | Reproduzível pelo Anexo B; ponto no tempo |
| **P** | Documentação primária do fornecedor (Google, PyTorch, GitHub oficial, HF oficial) | Confiável, mas sujeita a versão |
| **S** | Secundária: blog, agregador, leaderboard, discussão, mídia | **Não sustenta decisão**; exige reconfirmação |
| **I** | Inferência, estimativa ou conta feita por mim | Deve declarar premissas e sensibilidade |

Vereditos possíveis por alegação:

- `CONFIRMADO` — fonte primária confirma o texto exato.
- `PARCIAL` — confirma em parte, ou confirma em outro aparelho/versão.
- `REFUTADO` — a fonte contradiz.
- `NÃO VERIFICÁVEL` — não há fonte primária acessível; deve virar "desconhecido" no PRD.
- `DESATUALIZADO` — era verdade em outra versão.

---

## 4. Fatos do aparelho (M) — reproduzíveis

Coletados em 08/12/2026, com o aparelho conectado:

| ID | Fato | Saída observada |
|---|---|---|
| M1 | Modelo | `SM-S928B` (Galaxy S24 Ultra) |
| M2 | SoC | `SM8650` (Snapdragon 8 Gen 3) |
| M3 | Android/SDK | `17` / `37` |
| M4 | ABI | `arm64-v8a` |
| M5 | RAM | `MemTotal 11350576 kB` · `MemAvailable 3371124 kB` · `MemFree 255416 kB` |
| M6 | AICore Google | `26.11.12.4.release.qc.prod_aicore_20261112.00_RC04` |
| M7 | AICore Samsung | `2.1.09.57` |
| M8 | Feature de plataforma | `com.google.android.feature.AICORE_QC` e `AICORE_QC_SM8650` |
| M9 | GPU/libs | `ro.hardware.vulkan=adreno`, `libOpenCL.so`, `libOpenCL_adreno.so`, `libSNPE.so`, `libSnpeHtpV75Stub.so` |
| M10 | Espaço | `/data` 222 GB, 53 GB livres |
| M11 | Serviço `ai` | `cmd ai` → `Can't find service: ai`; `dumpsys ai` → idem |

**Limites desses fatos:**

- M5 é uma foto instantânea; `MemAvailable` varia com o uso do sistema.
- M8 **não prova** que a API `genai-prompt` está liberada para terceiros; só que o aparelho se
  declara compatível no nível de plataforma.
- M11 indica que o serviço `android.ai.inference` (Android 17) **não está disponível** neste
  build; não prova que a API não exista em outro build/região.

---

## 5. Ledger de alegações

> Formato: `ID · alegação · nível · onde está no PRD · como verificar · o que derrubaria`.
> O auditor deve preencher a coluna de veredito no §9.

### 5.1 Aparelho e plataforma

| ID | Alegação | Nível | Como verificar | O que derrubaria |
|---|---|---|---|---|
| C-01 | Aparelho é S24 Ultra/SM8650/Android 17/arm64 | M | Anexo B, comandos 1–4 | Qualquer getprop divergente |
| C-02 | ~3,3 GB de RAM disponível no momento | M | Anexo B, comando 5 | Amostra repetida com valor muito diferente não refuta; só qualifica |
| C-03 | AICore instalado e atualizado, com flags `AICORE_QC*` | M | Anexo B, comandos 6–8 | Flag ausente ou pacote não instalado |
| C-04 | OpenCL/SNPE presentes | M | Anexo B, comando 9 | Libs ausentes |
| C-05 | Serviço `ai` do Android 17 ausente neste build | M | Anexo B, comando 10 | Serviço presente |
| C-06 | `AICORE_QC_SM8650` implica suporte a `genai-prompt` | **I** | **Só probe L0 resolve** | `checkStatus() == UNAVAILABLE` |
| C-07 | ML Kit `genai-prompt` 1.0.0, minSdk 26, Kotlin 2.0+ | P | Doc oficial do Prompt API | Coordenada/versão diferente na doc atual |
| C-08 | Structured output via `@Generable`/`@Guide`, experimental, KSP ≥ 2.3.6 | P | Doc oficial de Structured Output | API removida/alterada |
| C-09 | Contexto ~4k, cota por app, só foreground, bootloader destravado não suporta | P | Doc oficial do ML Kit | Números diferentes na doc |
| C-10 | Lista oficial de aparelhos do ML Kit inclui S25/S26 e **não** S24 | P | Tabela "Device support" | S24 aparecer na lista (aí C-06 sobe de nível) |
| C-11 | Suporte de pt-BR do Nano não está documentado | P/S | Doc de idiomas + teste real | Doc listar pt-BR |
| C-12 | `getBaseModelName`/`getTokenLimit`/`getAvailableFeatures` existem | P | Referência da API | Método inexistente |

### 5.2 LiteRT-LM

| ID | Alegação | Nível | Como verificar | O que derrubaria |
|---|---|---|---|---|
| C-13 | Artefato Maven `com.google.ai.edge.litertlm:litertlm-android` + API `Engine`/`Conversation`/`Flow` | P | Doc Android do LiteRT-LM | Coordenada/API diferente |
| C-14 | Decoding restrito em Kotlin (`enableResponseFormat`, `ResponseFormat.json/regex`) a partir de 0.16 | P (recurso) / **S** (versão) | Release notes + issue #1662 | Recurso só em C++/versão diferente |
| C-15 | Benchmarks S24 Ultra: Gemma3-1B 1.191/24 GPU e 177/33 CPU; 3n-E2B 816/16; E4B 548/9; phi-4-mini 314/10; Qwen2.5-0.5B 251/30 CPU | P | Tabela "Supported Models" | Números diferentes na tabela atual |
| C-16 | Tamanhos: 1.005 MB, 2.965 MB, 4.235 MB, 3.906 MB, 521 MB | P | Mesma tabela | Tamanhos diferentes |
| C-17 | Qwen2.5-1.5B 1.668/31 GPU é medido no **S25 Ultra** | P | Mesma tabela (coluna Device) | Se for S24U, melhora |
| C-18 | Gemma4-E2B 2.583 MB, S26 Ultra 3.808/52 GPU | P (tabela) / **S** (licença Apache) | Tabela + página oficial do modelo | Modelo inexistente ou licença diferente |
| C-19 | Inicialização do engine pode levar ~10 s | P | Doc Android | Tempo muito diferente |
| C-20 | GPU exige `uses-native-library` no manifesto | P | Doc Android | Desnecessário |

### 5.3 Modelos, qualidade e licenças

| ID | Alegação | Nível | Como verificar | O que derrubaria |
|---|---|---|---|---|
| C-21 | Gemma 1–3n usa Gemma Terms (comercial ok, passar termos, política de uso proibido) | P/S | `ai.google.dev/gemma/terms` | Termos diferentes |
| C-22 | Gemma 4 é Apache-2.0 | **S** | Página oficial do Gemma 4 | Licença custom |
| C-23 | Qwen2.5/Qwen3 são Apache-2.0 | S/P | Model card de cada modelo | Licença diferente por tamanho |
| C-24 | Tucano 2 tem 0.5–3.7B, Apache-2.0, treinado em GigaVerbo-v2 | P/S | Blog HF + arXiv 2603.03543 | Família/tamanho/licença diferentes |
| C-25 | LFM3-1.7B-BR é fine-tune comunitário sob LFM license | **S** | Model card no HF | Não existe ou licença diferente |
| C-26 | S5-nano (4B) e Guará 0.8B existem | **S** | HF/arXiv | Não existem — **não são usados na decisão** |
| C-27 | Gemma 3n E2B ≈ 77,3% no Open Portuguese LLM Leaderboard | **S** | Leaderboard | Número diferente; ainda assim é só um sinal |
| C-28 | Nenhum modelo local de 1–2B iguala DeepSeek em prosa pt-BR | **I** | Comparação qualitativa + eval | Um eval local mostrar paridade |

### 5.4 Mercado e armadilhas

| ID | Alegação | Nível | Como verificar | O que derrubaria |
|---|---|---|---|---|
| C-29 | Google AI Edge Gallery usa LiteRT-LM e baixa modelo | P | Repositório + Play | App não usa LiteRT-LM |
| C-30 | PocketPal é MIT, usa llama.cpp e GGUF | P | Repositório | Licença/engine diferentes |
| C-31 | Arm AI Chat está na Play e usa llama.cpp | P/S | Play + doc do llama.cpp | Não usa llama.cpp |
| C-32 | MediaPipe LLM Inference está deprecado para Android/iOS | P | Página oficial | Aviso removido |
| C-33 | llama.cpp no Adreno pode ser mais lento que CPU; Q4_K_M não roda no HTP | S/P | Discussion + comentário de mantenedor | Benchmarks atuais refutam |
| C-34 | AICore impõe cota e bloqueia background | P | Doc do ML Kit | Sem cota/bloqueio |

### 5.5 Projeto (verificação no código)

| ID | Alegação | Nível | Como verificar | O que derrubaria |
|---|---|---|---|---|
| C-35 | Token do proxy vai no APK via `BuildConfig` | P (código) | `app/build.gradle.kts`, `AppModule`, `install.sh` | Token não embarcado |
| C-36 | Prompts de sistema existem só no proxy | P (código) | `grep SYSTEM_ infra/coach-proxy` | Prompts também no app |
| C-37 | `CoachApi` tem `explain`/`review`/`freeAnswer` e timeout de 25 s no free-answer | P (código) | `core/data/.../CoachApi.kt` | Contrato diferente |
| C-38 | Validador exige `factsUsed` e barra número fora dos fatos | P (código) | `core/domain/.../Coach*Validator.kt` | Regra diferente |
| C-39 | `minSdk 31`, Room v22, sem `fallbackToDestructiveMigration` | P | `build.gradle.kts`, ADR 0059, `MeuCoachDatabase` | Divergência |
| C-40 | App é 100% funcional sem IA (fallback determinístico) | P | Fluxos do Coach + ADR 0051/0078 | Dependência dura de IA |

### 5.6 Inferências (declaradas)

| ID | Alegação | Nível | Premissas | Sensibilidade |
|---|---|---|---|---|
| C-41 | Análise em Gemma3-1B ≈ 18 s; 3n-E2B ≈ 27 s | I | 1.500 tokens in, 400 out, 1,6 chars/token, tabela C-15 | Se 2.500 tokens in ou 2,0 chars/token, +30–60% |
| C-42 | Modelos de 4B são inviáveis com 3,3 GB livres | I | M5 + tabela C-16 | Se `MemAvailable` for maior no uso real, muda |
| C-43 | Token no APK é extraível e permite abuso de cota | I | C-35 | Se houver attestation/rate-limit por dispositivo |
| C-44 | Local reduz custo marginal a zero e melhora privacidade | I | Nenhuma chamada de rede no modo local | Se o runtime telefonar para casa |
| C-45 | "Qualquer Android moderno" exige tiers + fallback | I | Fragmentação de RAM/GPU/AICore | Se houver um runtime universal leve |

---

## 6. Tensões e pontos frágeis (o que o auditor deve atacar primeiro)

| # | Tensão | Por que importa | O que fazer |
|---|---|---|---|
| T1 | **AICore no S24 vs lista oficial do ML Kit** (C-03/M8 × C-10) | Se Nano não funcionar, o caminho barato cai e o PRD muda de ordem | Provar por probe ou rebaixar C-06 para "desconhecido" |
| T2 | **Benchmark de outro aparelho** (C-15/C-17/C-18) | A conta de latência é a base do desenho | Marcar como estimativa e exigir benchmark no S24U no L0/L3 |
| T3 | **Modelos de fonte secundária** (C-22, C-25, C-26, C-27) | Nome/versão errados invalidam a shortlist | Confirmar em fonte primária ou remover da decisão |
| T4 | **Contexto de 4k do Nano** (C-09) vs payload do Coach (C-41) | 1.500 in + 400 out + schema pode estourar | Medir `countTokens()` antes de prometer análise no Nano |
| T5 | **Amostra única de RAM** (M5) | 3,3 GB pode ser pessimista ou otimista | Repetir em 3 momentos e registrar faixa |
| T6 | **Licenças via agregador** (C-21/C-22/C-23) | Erro de licença é risco jurídico | Abrir a página oficial de cada modelo |
| T7 | **Qualidade pt-BR sem eval** (C-27/C-28) | O número de leaderboard não mede o prompt do Coach | Só o eval dos 30 cenários decide |
| T8 | **NPU/driver por OEM** (C-20/C-33) | Release quebra em aparelho de terceiro | GPU como default; NPU atrás de flag |
| T9 | **Token no APK** (C-35/C-43) | Muda a estratégia de distribuição | Confirmar no build e propor mitigação |
| T10 | **"Qualquer Android" vs download de 1–3 GB** (C-45) | Pode inviabilizar aparelho de 32 GB | Definir piso de storage e tier OFF |

---

## 7. Experimentos de falsificação

| ID | Experimento | Precisa de código? | Resultado esperado |
|---|---|---|---|
| E-1 | Repetir o Anexo B e comparar com M1–M11 | Não | Igual ou diferença explicada |
| E-2 | Abrir a tabela de aparelhos do ML Kit e procurar S24 | Não | Ausência confirma C-10 |
| E-3 | Abrir a página oficial de licença de cada modelo citado | Não | Confirmar/refutar C-21..C-25 |
| E-4 | Abrir release notes do LiteRT-LM e confirmar `ResponseFormat` em Kotlin | Não | Confirmar C-14 |
| E-5 | Abrir a página de deprecação do MediaPipe | Não | Confirmar C-32 |
| E-6 | Recalcular C-41 com 2.500 tokens in e 2,0 chars/token | Não | Mostrar faixa, não número único |
| E-7 | `grep` no repo por `SYSTEM_`, `X-Coach-Token`, `BuildConfig` | Não | Confirmar C-35/C-36 |
| E-8 | Probe `checkStatus()`/`getBaseModelName()`/`getTokenLimit()` | **Sim (L0)** | Fora do escopo documental; pedir separado |

---

## 8. Critérios de aceite da auditoria

A auditoria é aceita quando entrega:

- [ ] Veredito para **todas** as alegações C-01..C-45 (nenhuma em branco).
- [ ] Toda alegação **S** foi promovida a **P**, rebaixada a "desconhecida" ou removida da decisão.
- [ ] Tensões T1–T10 respondidas com "resolvida", "mitigada" ou "risco aceito".
- [ ] Lista de correções concretas no PRD (arquivo + seção + texto sugerido).
- [ ] Parecer sobre as decisões D1–D15: manter, ajustar ou remover, com justificativa.
- [ ] Parecer final: **aprovado para ADR**, **aprovado com ressalvas** ou **reprovado**.
- [ ] Nenhum arquivo de código, schema ou teste alterado.

---

## 9. Formato de saída

```markdown
# Relatório de auditoria — PRD_IA_LOCAL v0.1

## Veredito final
[aprovado para ADR | aprovado com ressalvas | reprovado]

## Tabela de vereditos
| ID | Veredito | Fonte/reprodução | Observação |
|---|---|---|---|
| C-01 | CONFIRMADO | adb getprop ... | ... |
| ... | ... | ... | ... |

## Alegações rebaixadas
- C-xx: de S para desconhecida porque ...

## Tensões
| # | Situação | Ação recomendada |
|---|---|---|

## Correções no PRD
1. §x.y — trocar "..." por "..."

## Parecer por decisão
| Decisão | Parecer | Motivo |
|---|---|---|
| D1 | manter | ... |

## Bloqueadores para o ADR
- ...

## O que não foi possível verificar
- ...
```

---

## 10. Regras para o auditor (anti-viés)

1. **Fonte primária ou nada.** Blog, agregador e leaderboard são pistas, não prova.
2. **Data de acesso obrigatória** em toda confirmação.
3. **Número sem aparelho não é número.** Benchmark de S25/S26 não é benchmark de S24.
4. **Não "consertar" o PRD na cabeça.** Aponte a linha e o texto sugerido.
5. **Não herdar a conclusão.** Se a conclusão geral não se sustentar, diga.
6. **Não implementar.** Auditoria não é fatia de código.
7. **Não usar dado real de saúde** em nenhum teste, log ou relatório.
8. **Declarar o que não conseguiu verificar** — "não verificável" é resposta válida e útil.

---

## 11. Anexo A — Dependência entre decisões e alegações

Se a alegação cair, a decisão correspondente precisa ser revista.

| Decisão do PRD | Depende de | Se falhar |
|---|---|---|
| D1 (transporte, não upstream) | C-35, C-36, C-37 | Revisar arquitetura |
| D3 (tiers) | C-45, M5 | Rever piso de aparelho |
| D4 (probe Nano primeiro) | C-03, C-06, C-10, C-12 | Se C-06 for falso, pular para LiteRT |
| D5 (LiteRT como portátil) | C-13, C-15, C-19, C-20 | Reavaliar ExecuTorch/ONNX |
| D6 (llama.cpp condicional) | C-25, C-33 | Se pt-BR nativo for necessário, sobe de prioridade |
| D7 (sem modelo no APK) | C-16, C-45 | Se tier mínimo não couber, rever oferta |
| D8 (download explícito) | C-21..C-25 | Se licença impedir redistribuição, trocar modelo |
| D9 (só foreground) | C-09, C-34 | Se cota não existir, avaliar background |
| D11 (`factsUsed` enum) | C-14 | Se decoding restrito não existir em Kotlin, validar só no app |
| D15 (badge de procedência) | C-44 | Se local telefonar para casa, badge muda de sentido |

---

## 12. Anexo B — Comandos reproduzíveis (somente leitura)

```bash
adb devices
adb shell getprop ro.product.model          # SM-S928B
adb shell getprop ro.soc.model              # SM8650
adb shell getprop ro.build.version.release  # 17
adb shell getprop ro.build.version.sdk      # 37
adb shell getprop ro.product.cpu.abilist    # arm64-v8a
adb shell cat /proc/meminfo | head -3
adb shell pm list packages | grep -i aicore
adb shell dumpsys package com.google.android.aicore | grep versionName
adb shell pm list features | grep -i aicore
adb shell getprop ro.hardware.vulkan        # adreno
adb shell ls /vendor/lib64 | grep -iE "opencl|snpe|qnn"
adb shell df -h /data
adb shell cmd ai                            # esperado: Can't find service: ai
adb shell dumpsys ai                        # esperado: idem
```

Saída de referência (08/12/2026):

```
MemTotal:       11350576 kB
MemFree:          255416 kB
MemAvailable:    3371124 kB

package:com.samsung.android.aicore
package:com.google.android.aicore
package:com.google.android.overlay.aicoreconfig

versionName=26.11.12.4.release.qc.prod_aicore_20261112.00_RC04
versionName=2.1.09.57

feature:com.google.android.feature.AICORE_QC
feature:com.google.android.feature.AICORE_QC_SM8650
```

---

## 13. Anexo C — Glossário mínimo

- **AICore**: serviço de sistema do Android que hospeda e serve o Gemini Nano.
- **Gemini Nano**: modelo pequeno do Google, executado pelo AICore, sem download pelo app.
- **LiteRT-LM**: runtime do Google para LLMs em edge, sucessor do MediaPipe LLM Inference.
- **`.litertlm`**: formato de bundle de modelo do LiteRT-LM.
- **GGUF**: formato de modelo quantizado usado pelo llama.cpp.
- **Prefill / decode**: leitura do prompt / geração token a token (tk/s).
- **TTFT**: tempo até o primeiro token.
- **Decoding restrito**: gramática/JSON Schema que força a saída a casar com o contrato.
- **`factsUsed`**: lista de pacotes de fatos que a resposta cita (ADR 0078).

---

## 14. Prompt para a sessão de auditoria

Copie o bloco abaixo na nova sessão:

```text
Você é o auditor independente do MeuCoach. Estamos em modo de análise/documentação, não de implementação.

## Objeto
Auditar `docs/PRD_IA_LOCAL.md` (v0.1) usando o protocolo `docs/archive/AUDITORIA_IA_LOCAL.md`.
O PRD é uma proposta de IA local no aparelho; NÃO há ADR e NÃO há implementação.

## Regras
- Leia, nesta ordem: `AGENTS.md`, `docs/PRD_IA_LOCAL.md`, `docs/archive/AUDITORIA_IA_LOCAL.md`,
  `docs/adr/0078-coach-read-only-data-and-open-voice.md`, `docs/adr/0051-ia-coach-proxy.md`.
- Não altere código, schema, teste, PRD ou `PROGRESS.md`. Sua saída é um relatório.
- Fonte primária ou nada. Toda confirmação precisa de URL + data de acesso.
- Benchmark de S25/S26 não é benchmark de S24 Ultra: marque como PARCIAL.
- Alegação nível S sem fonte primária vira NÃO VERIFICÁVEL ou é removida da decisão.
- Declare explicitamente o que não conseguiu verificar.
- Não use dado real de saúde em nenhum teste, log ou relatório.

## Tarefa
1. Preencha o veredito de TODAS as alegações C-01..C-45 do ledger (§5 do protocolo),
   com fonte/reprodução e observação.
2. Reproduza o Anexo B no aparelho conectado e confirme M1–M11.
3. Responda as tensões T1–T10: resolvida, mitigada ou risco aceito.
4. Dê parecer sobre D1–D15: manter, ajustar ou remover.
5. Liste correções concretas no PRD (seção + texto atual → texto sugerido).
6. Emita o veredito final: aprovado para ADR / aprovado com ressalvas / reprovado.
7. Use exatamente o formato de saída do §9 do protocolo.

## Prioridade
T1 (Gemini Nano no S24 vs lista oficial do ML Kit) e T2 (benchmarks de outro aparelho)
são os pontos que mais podem mudar o PRD. Comece por eles.
```
