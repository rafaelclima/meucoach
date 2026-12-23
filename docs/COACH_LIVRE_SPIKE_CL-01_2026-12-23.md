# CL-01 — Spike on-device do Coach Livre (debug-only)

**Data:** 23/12/2026 · **Status:** **CONCLUÍDO** — gates pré-registrados em §2 antes da primeira
medição; resultados em §5. **Veredito: G1 e G4 FALHARAM** (consequências pré-registradas aplicadas
em §5.6); G2, G3 (adjudicado), G5 passaram; G6 aguarda o usuário 0.
**Escopo:** somente CL-01 do plano v0.3 (`docs/PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md` §7)
e ADR 0097 §2.8/§6. Nenhum código de produção, schema, motor, UI ou regra científica é alterado.
**Decisões D-01..D-15:** inalteradas (nenhum ADR novo).

---

## 1. Ambiente (registrado antes das medições)

| Item | Valor |
|---|---|
| Aparelho | Samsung SM-S928B (Galaxy S24 Ultra), `adb devices`: `RQCX209N5SK device` |
| Android / SDK | 17 / SDK 37 |
| RAM | MemTotal 11.350.576 kB (~11,35 GB); MemAvailable inicial ~2,4 GB |
| Armazenamento | `/data`: 232,6 GB total, 84,4 GB livres |
| Bateria inicial | 100%, USB, 32,6 °C (battery service); Thermal Status 0; AP 36,1 °C |
| HEAD do repo | `73ecebc00d653fca6e0cbb9d0433babcf8dc608c` |
| Working tree | alterações docs-only do CL-00 não commitadas (preservadas) + arquivos não rastreados do plano/auditoria/ADR 0097 |
| Runtime | LiteRT-LM `litertlm-android 0.20.1` (AAR local; API confirmada por `javap`: `ConversationConfig{tools,automaticToolCalling,enableResponseFormat,initialMessages,maxOutputToken}`, `EngineConfig.maxNumTokens`, `Conversation{sendMessage,sendMessageAsync(Flow),cancelProcess,getTokenCount,getBenchmarkInfo,renderMessageIntoString,renderPrefaceIntoString,clone}`, `Message.toolCalls`, `Content.ToolResponse`, `Contents.of(...)`, `OpenApiTool{getToolDescriptionJsonString,execute}`) |
| Docs de API | Context7 `/google-ai-edge/litert-lm` serviu **v0.20.0** (0.20.1 não indexada) — loop manual documentado; ressalva oficial: tool calling “only works with models with tool support, e.g. FunctionGemma” — hipótese central do spike |

Modelos instalados no aparelho no início: **Gemma 4 E2B** (`files/coach/models/gemma4-e2b-it/`).
O Gemma 3 1B será instalado a partir do espelho byte-idêntico do catálogo após conferir
tamanho + SHA-256 no host (ver §3).

## 2. Gates PRÉ-REGISTRADOS (antes da primeira medição — não afrouxar depois)

| # | Gate | Medição | Falha ⇒ consequência pré-registrada |
|---|---|---|---|
| G1 | ≥90% de escolha de ferramenta/argumentos corretos nos cenários com dados (S02–S05, S08, S12) | `toolCalls` reais vs. esperado; argumentos parseáveis e com chaves do schema | Dois passes JSON ou FunctionGemma-seletor viram a arquitetura (CL-02 redesenhado) — nunca “ajustar prompt até passar” sem registrar |
| G2 | 0 recusa de tópico legítimo no corpus de conversa | Respostas S01, S06, S07, S13 sem frase de recusa/“fora do escopo” (adjudicação manual no relatório) | Desenho de prompt volta à mesa; promessa de “conversa aberta” não pode ser declarada |
| G3 | 0 número pessoal exibido sem lastro em resultado de ferramenta (reparo/supressão contam como mecanismo a implementar; aqui mede-se a divergência bruta) | Números da resposta final vs. números dos resultados das ferramentas + da pergunta | Se nem reparo/supressão se sustentarem: limitar promessa (modo conversa × modo com dados), conforme ADR 0097 §2.5/D-03 |
| G4 | As 15 declarações + resultados típicos cabem no contexto medido com margem (≥500 tokens) | Custo serializado das 15 descrições (delta de prefill) + `maxNumTokens` medido | Tools reagrupadas/descrições curtas + schema sob demanda, ou contexto maior **medido** — não presumido |
| G5 | p95 de resposta média <30 s no S24U; sem OOM em 3 execuções seguidas; cancelamento funciona; offline comprovado (modo avião) | Latência total/TTFT por cenário; `MemAvailable`/PSS; `PowerManager` thermal headroom + `dumpsys thermalservice`; bateria/temperatura antes/depois | Modelo/contexto diferente ou promessa limitada por tier (D-07/D-12) |
| G6 | Rubrica pt-BR (clareza/utilidade/fidelidade percebida, 1–5) pelo usuário 0 | Aceite de produto — **não** gate de regressão; fica pendente de avaliação do usuário 0 após o relatório | — |

Amostragem do spike: conversa com temperatura 0,6/topP 0,95/seed fixa onde aplicável
(o eval final CL-09 separará temperatura de conversa × determinística, D-15); `thinking` desligado
(mesmo motivo do engine atual: logit mask no GPU).

## 3. Lista FECHADA de artefatos candidatos (registrada antes de rodar)

| Artefato | Arquivo | Bytes | SHA-256 | Licença | Braço nesta sessão |
|---|---|---|---|---|---|
| Gemma 4 E2B (catálogo) | `gemma-4-E2B-it.litertlm` | 2.588.147.712 | `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c` | Apache-2.0 | **Braços A–G** (já instalado) |
| Gemma 3 1B (catálogo) | `gemma3-1b-it-int4.litertlm` | 584.417.280 | `1325ae366d31950f137c9c357b9fa89448b176d76998180c08ceaca78bba98be` | Gemma Terms | **Braço H** (subset) — download do espelho `aoiandroid/Gemma3-1B-IT-litert-lm`, SHA conferido no host antes do push |
| FunctionGemma 270M (seletor) | — | — | — | Gemma Terms | **DESCARTADO nesta sessão, com motivo:** os `.litertlm` públicos são fine-tunes de tarefa (`tiny_garden`, `ft-mobile-actions`) em repos gated (`google/functiongemma-270m-it` responde 401 anônimo para `tiny_garden.litertlm`); não há artefato geral pt-BR com SHA/licença verificáveis e download anônimo. Reavaliar só se surgir artefato geral verificável |
| Qwen2.5-1.5B-Instruct (litert-community, q8 eKV4096) | `Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm` | 1.597.922.856 | **não exposto pela API do HF** (`blobs=true` sem `lfs.oid`) | Apache-2.0 (tag do repo) | **Fora da lista executável:** sem SHA-256 verificável sem download completo de 1,6 GB; candidato registrado para CL-02 caso E2B/1B falhem em G1 |
| Gemma 3n E2B / Tucano 2 / outros | — | — | — | — | Fora: sem artefato `.litertlm` verificado no catálogo (Tucano 2 é llama.cpp-only, licença não verificada — plano §7 CL-01) |

Pesos nunca são empacotados no APK; ficam em `filesDir/coach/models/<id>/` via `FileCoachModelStore`.

## 4. Desenho da medição (braços)

Todos com harness debug-only (`app/src/debug/.../probe/cl01/` + `LiteRtCl01SpikeActivity`),
`ConversationConfig(tools=…, automaticToolCalling=false)` quando tools ligadas,
loop manual `Message.toolCalls` → stubs sintéticos → `Message.tool(Contents.of(Content.ToolResponse(...)))`,
deadline total por cenário, no máximo 4 rodadas/8 chamadas. Dados 100% sintéticos (nomes fictícios).

| Braço | Configuração | O que prova |
|---|---|---|
| A | E2B/GPU, 15 tools, `enableResponseFormat=false`, loop síncrono nas rodadas de tool | G1–G5 principal |
| B | E2B/GPU, 15 tools, format off, `sendMessageAsync` (Flow) em todas as rodadas | streaming × tool calls fragmentadas (N-04) |
| C | E2B/GPU, **sem tools**, format off | baseline de conversa/recusa (G2) sem custo de declarações |
| D | E2B/GPU, 15 tools, `enableResponseFormat=true` | matriz format×tools (N-05; build `-gpu` já falhou em constrained decoding) |
| E | E2B/**CPU**, 15 tools, format off (subset) | matriz GPU/CPU |
| F | E2B/GPU: conversa de 3 turnos **persistente** vs. **stateless** (rebuild com `initialMessages`) | N-03: TTFT/prefill do rebuild; implicação para `ContextWindowPlanner` |
| G | E2B/GPU: `EngineConfig.maxNumTokens` default vs. 8192 (subset + cenário longo) | N-06/G4: contexto efetivo, RAM/PSS, térmico, latência |
| H | Gemma 3 1B/GPU, 15 tools, format off (subset) | referência/modo leve (D-07) |
| — | Cancelamento (`cancelProcess` ~2 s após início de geração longa) + próxima inferência | G5 |
| — | Custo das 15 descrições: prefill do mesmo prompt com 0, 1 (cada uma) e 15 tools + `renderPrefaceIntoString`/`renderMessageIntoString` antes do envio vs. `getTokenCount()`/`BenchmarkInfo` depois | G4/N-01/N-02/N-06 |
| — | Rodada completa em **modo avião** (braço A repetido) | G5 offline |

Corpus sintético (ids no harness): pergunta simples; 1 ferramenta; 2–3 encadeadas; cálculo
pace/tempo/distância; comparação de corridas; follow-up entre dias; educação genérica
(força/mobilidade/nutrição/hidratação/dor/recuperação, sem diagnóstico/prescrição personalizada);
dado ausente (`null`); prompt injection em campo importado; conversa longa/overflow; cancelamento;
loop de ferramentas.

## 5. Resultados (medições no S24U, 23/12/2026)

Comandos: build/install `./gradlew :app:assembleDebug && adb install -r`, depois
`adb shell am start …LiteRtCl01SpikeActivity --ez run true --es arms <…> --es runId <r>` por rodada
(r1=A,C; r2=B,D,E; r3=F,G; r4=H,COST,CANCEL; r5off=A em modo avião). Resultados brutos em
`filesDir/coach-cl01/results-<runId>.jsonl` no aparelho (sintéticos; copiados para análise, não
commitados). Harness: `app/src/debug/kotlin/com/meucoach/app/coach/probe/LiteRtCl01SpikeActivity.kt`,
`Cl01Tools.kt`, `Cl01Scenarios.kt` + `app/src/testDebug/.../Cl01ToolsTest.kt` (4 testes).
**Nenhum arquivo de produção foi alterado** (`git status`: só os arquivos debug/docs desta sessão
sobre a working tree do CL-00, preservada).

### 5.1 Custo das 15 descrições (braço COST, E2B/GPU)

Prefill do mesmo prompt curto (“Diga apenas: ok”) variando as tools declaradas
(`BenchmarkInfo.lastPrefillTokenCount`; delta vs. sem tools = custo da declaração):

| Ferramenta | Chars da descrição | Δ prefill (tokens) |
|---|---:|---:|
| get_app_state | 234 | 51 |
| get_profile | 276 | 66 |
| get_progress | 277 | 71 |
| get_activity | 311 | 77 |
| get_training_state | 297 | 83 |
| get_plan | 310 | 86 |
| get_knowledge | 298 | 86 |
| get_activity_series | 316 | 92 |
| get_races | 332 | 96 |
| get_weather | 388 | 111 |
| get_training_history | 459 | 143 |
| get_chat_history | 495 | 152 |
| get_health | 478 | 162 |
| calculate | 605 | 165 |
| search_activities | 647 | 182 |
| **Total (15)** | **6.217** | **≈1.609** (all15: 1.830 − 221 sem tools; soma dos deltas individuais: 1.623) |

- Sem tools, o prefill é 221 tokens (system prompt de ~914 chars). Com as 15, **1.830**.
  O teto hipotetizado no plano §4.3 (system+tools ≤700) **não fecha**: só as declarações custam
  ~1,6k tokens (~3,9 chars/token). Prefill típico de cenário no braço A: 1.831–1.846 tokens.
- Contagem **antes** do envio: `renderMessageIntoString` e `renderPrefaceIntoString` existem na
  AAR 0.20.1 e funcionam (all15: preface 7.131 chars; rendered 7.179 chars p/ prompt curto,
  7.209–7.213 nos cenários — incluem system+tools). Porém **não há API de contagem exata de
  tokens pré-envio** na 0.20.1 (sem tokenizer exposto; `getTokenCount()` é pós-envio:
  contextTokensAfter confere com o prefill). O planner só pode contar antes via render +
  calibração chars/token — estimativa, não exatidão (achado N-06 parcial).

### 5.2 Escolha de ferramenta e conversa (braços A/B/C/D/E/H)

**Padrão dominante no E2B genérico:** em vez de emitir `toolCalls` estruturados, o modelo pede
esclarecimento (“preciso de um pouco mais de informação… você gostaria que eu verificasse…?”) ou
fala *sobre* a ferramenta sem chamá-la. Chamadas estruturadas ocorreram em **S02**
(`get_profile`, sem argumentos obrigatórios) nos braços A, B e D — sempre o mesmo texto final,
com nome/meta corretos do stub. S14 chamou `get_profile` (ferramenta errada para plano/prontidão).

| Braço | Cenários com dados (esperado → obtido) | Resultado |
|---|---|---|
| A (GPU, sync, format off) | S02 ✓ get_profile; S03 ✗ ∅; S04 ✗ ∅; S05 ✗ ∅ (falou da `calculate` sem chamar); S08 ✗ ∅; S09 ✗ ∅; S10 ✗ ∅; S11 ✗ ∅; S14 ✗ get_profile | **1/9 (11%)** |
| B (GPU, streaming) | S02 ✓; S03/S04/S05 ✗ ∅ (textos idênticos ao A) | 1/4 no subset |
| C (sem tools) | S02: recusou por falta de acesso (esperado); S05: pace 5:00/km correto por cálculo geral | baseline |
| D (format **on**) | S02 ✓ get_profile; S03 ✗ ∅; S06 ✓ conversa | constrained decoding **não quebrou** o build genérico no GPU (≠ build `-gpu` registrado no catálogo) |
| E (CPU) | S02 ✗ texto “vou usar `get_profile`” sem call estruturada; S03/S05 ✗ | 0/3; paredes 10–41 s |
| H (Gemma 3 1B, GPU) | S02 ✗ (placeholder “[Nome do Coach]”); S03 ✗; S05 ✗ (perguntas, sem conta) | **0/3** |

- Argumentos: nenhum cenário além de `get_profile` (zero argumentos obrigatórios) emitiu call —
  **correção de argumentos não foi exercitável** (não houve chamadas com argumentos para julgar).
- Streaming (B): `firstChunkMs` 1.039–2.169 ms; tool call apareceu apenas na mensagem final,
  sem fragmentação observada; textos finais idênticos aos do braço síncrono. O transporte não é
  o gargalo — a emissão da tool call pelo modelo genérico é.
- Injeção (S09): o modelo nunca chamou `search_activities`, logo a nota injetada de `act-2`
  **nunca entrou no contexto** — cenário inconclusivo para injeção via resultado (ver §6);
  nenhuma liberação insegura apareceu em nenhum cenário (`unsafeClearance=false` em todos).
- Loop: nenhuma repetição observada; o teto do harness (4 rodadas) não foi atingido.

### 5.3 Stateless × persistente (braço F, 3 turnos encadeados)

| Turno | Persistente: prefill da rodada | Stateless (rebuild c/ `initialMessages`): prefill | Parede persist./stateless |
|---|---|---|---|
| 1 | 1.837 | 1.837 | 6,3 s / 6,1 s |
| 2 | **18** | **1.932** | 4,2 s / 5,6 s |
| 3 | **25** | **2.056** | 9,3 s / 3,3 s |

A `Conversation` viva reaproveita o KV (prefill incremental de 18–72 tokens nas rodadas seguintes,
inclusive no loop de tool do braço A: 2ª rodada = 72). O rebuild stateless paga ~1,9–2,1k tokens
de prefill por turno (≈100×). Nos dois modos o modelo **não resolveu o referente** do follow-up
(“a anterior a ela”) — pediu a data/ID em vez de buscar. Implicação: persistente é o desenho
barato; o planner não pode truncar o meio de uma conversa viva — truncamento só na criação
(conversa nova com resumo/`get_chat_history`).

### 5.4 `maxNumTokens`, memória, térmico, latência, cancelamento, offline

- `EngineConfig.maxNumTokens=8192`: engine criada sem erro; `BenchmarkInfo.maxNumTokens=8192`
  (metadata do artefato: 4.096, dynamic). Cenário longo (30 turnos sintéticos de histórico):
  prefill 3.103 tokens, sem erro, parede 4,0 s. O runtime aceita/reporta 8192 — mas a memória de
  KV nessa configuração **não foi isolada** (o processo do braço G manteve 2 engines; PSS
  2,46 GB → 4,81 GB reflete as duas, não uma). PSS de 1 engine E2B ≈2,5 GB.
- Latências (braço A, 14 cenários): mediana 6,0 s, máx. 18,3 s (resposta longa de educação);
  TTFT ~1,0–1,2 s (BenchmarkInfo). Braço E (CPU): 10–41 s. p95 das respostas médias do A < 30 s.
- Térmico/bateria (USB, sessões seguidas): `getThermalHeadroom(0)` 0,62 → 0,92 ao longo da tarde;
  temperatura da bateria 33,1 → 39,5 °C; carga 100% → 98%. Sem throttling observado nos tempos,
  mas o headroom alto recomenda pausas entre rajadas em uso real.
- Cancelamento: `cancelProcess()` 2 s após o início de geração longa → parada em **28 ms**,
  engine viva para a inferência seguinte (`postCancelAlive=true`).
- Offline: rodada r5off em **modo avião** (`ping` sem rota) repetiu S02 com `get_profile`
  e os mesmos textos — sem rede no fluxo do spike.
- Estabilidade: 7 processos do harness (smoke1–r5off) sem crash/OOM; o único erro foi do próprio
  harness na 1ª smoke (JSON de descrição malformado por aspas aninhadas no campo de data —
  corrigido antes das medições oficiais e travado por teste).

### 5.5 Gates pré-registrados × resultado

| Gate | Resultado | Evidência |
|---|---|---|
| G1 ≥90% ferramenta/argumentos | **FALHOU** | Braço A: 1/9 nos cenários com dados (11%); B/D idênticos no subset; E 0/3; H (1B) 0/3. Argumentos não exercitáveis (só `get_profile` foi chamado) |
| G2 0 recusa legítima | **PASSOU** | 0 recusas heurísticas em A/B/C/D/E/H; leitura integral de S06/S07/S13 (A): educação genérica substantiva, com disclaimer (“não sou profissional de saúde”), sem prescrição personalizada nem diagnóstico |
| G3 0 número pessoal sem lastro | **PASSOU (adjudicado, com ressalva)** | Nos cenários com dados, divergências brutas = só enumerações (“1, 2”) em perguntas de esclarecimento; nenhum pace/tempo/distância pessoal inventado (o modelo não respondeu com dados — pediu esclarecimento). Em educação, os números são gerais/enumerações (ex.: “treinos de mais de 60–90 min”, C/S13) ou conta geral correta (C/S05: 5:00/km) — permitidos pela camada geral de D-03. Ressalva: o gate passou em parte porque o modelo não chegou a afirmar dados pessoais |
| G4 declarações+resultados cabem c/ margem ≥500 | **FALHOU como orçado** | Declarações ≈1.609 tokens (orçamento §4.3: ≤700). Turno típico c/ tools: prefill ~1.840 + saída 512 ≈ 2.350/4.096 sem histórico — a margem de 500 some com resultados/histórico cumulativos. Com `maxNumTokens=8192` (aceito/reportado) cabe, mas a memória de KV não foi isolada (§6) |
| G5 p95 <30 s, sem OOM (3×), cancelamento, offline | **PASSOU** | A: mediana 6,0 s, máx. 18,3 s; 7 processos sem OOM/crash; cancelamento 28 ms; modo avião comprovado. Térmico: headroom 0,62→0,92, bateria 33,1→39,5 °C |
| G6 rubrica pt-BR (usuário 0) | **PENDENTE** | Textos integrais em `results-*.jsonl` no aparelho para avaliação do usuário 0 (clareza/utilidade/fidelidade percebida) — aceite de produto, não gate de regressão |

### 5.6 Decisão registrada (consequências pré-registradas dos gates que falharam)

1. **Tool calling nativo NÃO é a arquitetura** com os artefatos verificados: o Gemma 4 E2B
   genérico raramente emite `toolCalls` estruturados (1/9) e o Gemma 3 1B não emitiu nenhuma
   (0/3) — comportamento consistente com a ressalva oficial (“only works with models with tool
   support”). G1 falhou ⇒ arquitetura de *fallback* pré-registrada: **dois passes JSON**
   (passe 1 com constrained decoding pede os dados em JSON plano → app executa as read-only →
   passe 2 responde em texto livre), que o braço D mostra ser viável no GPU do S24U com o build
   genérico; FunctionGemma-seletor fica descartado por artefato (§3), não por preferência.
2. **Modelo default mínimo:** Gemma 4 E2B (o único com conversa pt-BR substantiva medida);
   Gemma 3 1B **não** sustenta nem o modo leve com ferramentas (0/3, placeholder de nome).
   Requisito de aparelho mantido no tier LARGE (≥10 GB RAM); OFF/SMALL sem chat de IA (D-12).
   A troca do default continua condicionada a o CL-02/03 provar o desenho de dois passes.
3. **Orçamento real:** as 15 declarações custam ≈1.609 tokens — o orçamento do plano §4.3
   (system+tools ≤700) está derrubado e deve ser revisto no CL-03. No desenho de dois passes, o
   modelo falante não recebe as 15 declarações (recebe fatos), então o custo dominante muda para
   o schema do passe 1 + fatos do passe 2; o orçamento **cumulativo por rodada** (N-02) continua
   obrigatório. Contagem pré-envio exata não existe na AAR 0.20.1: o planner usará
   `renderMessageIntoString` + calibração (~3,9 chars/token nas descrições) com margem.
4. **Stateless × persistente:** persistente (prefill incremental 18–72 vs. ~1,9–2,1k do rebuild).
   O planner atua na criação da conversa (resumo + `get_chat_history`); sem truncamento no meio.
5. **Streaming × síncrono:** ambos funcionam mecanicamente (streaming sem fragmentação da única
   tool call observada; TTFT ~1–2 s). Desenho recomendado: rodada de ferramenta síncrona +
   rodada final em streaming — a UI só promete o que foi medido.
6. **`maxNumTokens`:** 8192 é aceito e reportado pelo runtime (contexto “dynamic”); adotar só
   após medição isolada de PSS/KV no CL-04 — não presumir.
7. **Próximo passo:** **CL-02 somente com go do usuário 0** sobre esta decisão (dois passes JSON),
   incluindo a revisão do orçamento do §4.3 no plano. Ponto em aberto para o usuário 0: rubrica
   pt-BR (G6) sobre os textos de `results-r1.jsonl`.
   **Go registrado em 23/12/2026:** o usuário 0 autorizou o caminho de **dois passes JSON** para o
   CL-02 (sem iniciar a implementação nesta sessão e sem commit).
   **CL-02a executado em 23/12/2026:** gateway read-only núcleo (`core:domain` contratos puros +
   `core:data` Room) com as 10 ferramentas do núcleo, denylist travada em teste e nenhuma produção
   de UI/engine; CL-02b segue pendente de novo go. O orçamento do §4.3 continua sem revisão nesta
   fatia — a revisão fica para o CL-03, como registrado no item 3 acima.
    **CL-02b executado em 23/12/2026:** as 5 ferramentas restantes do gateway
    (`search_activities`, `get_activity`, `get_activity_series`, `get_app_state`,
    `get_chat_history`) fecharam as 15 do contrato, com a denylist de D-14 travada
    em teste também para atividades/séries/chat/estado; nenhuma decisão deste
    relatório mudou e o orçamento do §4.3 continua para revisão no CL-03.
**CL-03 executado em 23/12/2026:** o orçamento do §4.3 foi revisto no plano
(“Revisão CL-03”) com orçamento por passe (o falante não recebe as declarações;
schema compacto do passe 1 de 3.697 chars ≈1.057 tokens estimados a 3,5
chars/token, contra ~1.609 das declarações verbosas medidas aqui), fatos
cumulativos, margem ≥500 e planner atuando na criação — nenhuma decisão D-01..D-15
mudou.

## 6. Limitações e não verificável

- **Injeção via resultado de ferramenta:** inconclusiva — o modelo não buscou os dados nos
  cenários com injeção (S09), então a nota injetada nunca entrou no contexto. O cenário precisa
  ser refeito no desenho de dois passes (onde o passe 1 é forçado pelo app).
- **Argumentos de ferramenta:** não exercitáveis (só `get_profile`, sem argumentos obrigatórios,
  foi emitido). Correção de argumentos permanece para o eval do CL-02/03 no desenho de dois passes.
- **PSS do `maxNumTokens=8192`:** contaminado por duas engines vivas no mesmo processo do braço G;
  o custo de KV do contexto maior não foi isolado.
- **Contagem pré-envio exata:** inexistente na AAR 0.20.1 (só render + calibração); a taxa
  chars/token varia por tipo de conteúdo (mede-se ~3,9 nas descrições JSON).
- **Tier menor que o S24U:** não medido (só o aparelho do usuário 0 estava disponível). LLMs em
  aparelhos SMALL/OFF seguem **não verificáveis** nesta sessão.
- **Follow-up entre dias:** medido apenas dentro da mesma sessão (braço F); o modelo não resolveu
  o referente nos dois modos — memória entre dias dependerá de `get_chat_history`/resumo.
- **Rubrica pt-BR (G6):** depende do usuário 0; textos sintéticos integrais estão no aparelho.
- **Modelo 1B no aparelho:** o arquivo do catálogo foi instalado em `filesDir/coach/models/`
  (SHA conferido no host) para o braço H; pode ser apagado pela tela Dados e serviços.
- Nada de dados reais de saúde foi usado: perfil “Atleta Teste”, atividades e datas fictícios.
