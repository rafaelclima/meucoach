# Plano de ação — Coach Livre com DeepSeek (modelo pago) ao lado do modelo local

**Versão:** 0.1 · **Data:** 26/12/2026
**Status:** proposta para **auditoria independente** — nenhum código de produção, ADR ou decisão
vigente alterado nesta sessão.
**Escopo:** adicionar ao AI Coach um segundo motor de conversa usando a API paga da **DeepSeek**
(assinatura/token já existentes do usuário 0), preservando o motor local atual como alternativa e
fallback, sem alterar o motor determinístico de treino, o schema Room v34 ou a ciência.
**Documentos relacionados:** [ADR 0097](adr/0097-coach-livre-local-first-tools-open-chat.md),
[ADR 0073](adr/0073-deepseek-coach-upstream.md),
[ADR 0051](adr/0051-ia-coach-proxy.md),
[ADR 0084](adr/0084-ia-local-coach.md),
[PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md](PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md),
[COACH_LIVRE_SPIKE_CL-01_2026-12-23.md](COACH_LIVRE_SPIKE_CL-01_2026-12-23.md),
[PROGRESS.md](PROGRESS.md), [PRD_IA_COACH.md](PRD_IA_COACH.md),
[PRD_COACH_CHAT.md](PRD_COACH_CHAT.md), [PRD_IA_LOCAL.md](PRD_IA_LOCAL.md),
[PRIVACY.md](PRIVACY.md), [TESTING.md](TESTING.md).
**Prompt de auditoria:** [PROMPT_AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md](PROMPT_AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md).

---

## 1. Resumo executivo

O usuário 0 já tem assinatura/token da DeepSeek e pediu para aproveitá-la no AI Coach **além do
que já existe com o modelo local**. A premissa de privacidade foi explicitamente afastada neste
cenário: enviar dados de treino/saúde/perfil ao modelo externo é aceitável. A entrega alvo é:

1. **DeepSeek como motor padrão do Coach conversacional** quando o proxy estiver configurado
   (modelo inicial `deepseek-flash`, com `deepseek-v4-pro` como opção de servidor após eval),
   usando **function calling nativo em um único loop** (o modelo chama ferramentas read-only,
   recebe os resultados e decide a próxima ação) em vez do desenho local de dois passes JSON.
2. **Proxy existente (`infra/coach-proxy`) como única fronteira de rede e segredo**, com uma rota
   dedicada `/api/v1/coach/livre/chat`, streaming normalizado, validação de corpo, rate limit,
   timeout, telemetria estrutural de tokens/custo e orçamento mensal. A chave DeepSeek continua só
   no proxy; nunca vai ao APK.
3. **Contexto e memória de verdade**: orçamento de contexto próprio do caminho pago (proposta
   inicial: ~32k tokens estimados, configurável e medido), prefixo estável + cache de contexto da
   DeepSeek, histórico cronológico maior e `get_chat_history`; `CHAT_SUMMARY` pode ser gerado no
   CP-06b, mas continua **contexto, nunca fato** (D-15).
4. **Grounding em camadas D-03 de verdade**: número pessoal só de resultado de ferramenta; um
   guardião determinístico pós-resposta repara (1 tentativa) ou suprime trecho divergente, sem
   reintroduzir o validador semântico antigo.
5. **Modelo local preservado**: o `CoachLivreEngine` local e o Gemma 4 E2B continuam existindo
   como opção/fallback offline; roteamento `AUTO` (DeepSeek → local → cards determinísticos) ou
   escolha explícita do usuário. Sem migração de schema; `chat_turns` v34 continua sendo a única
   persistência.
6. **Nada vai para produção antes de dois gates**: (a) auditoria externa deste plano e ADR 0099
   aceito; (b) spike CP-01 + eval final CP-08 com gates pré-registrados, aceite do usuário 0 e
   fallback observável.

O ganho esperado é grande em **naturalidade pt-BR, uso de ferramentas, aderência a instruções,
memória e latência** — os pontos em que o E2B local e o desenho de 4k/dois passes estão no limite
(ver §3). O custo estimado para uso pessoal é baixo: com o preço oficial da DeepSeek em 26/12/2026,
~10 perguntas/dia com ~8k tokens de entrada e ~0,7k de saída ficam em ordem de **US$ 1/mês** no
`deepseek-flash` (menos com cache hit), sem contar o modelo local.

Este plano é uma proposta **pré-auditoria**. O auditor deve confrontar todas as alegações `CP-C-*`,
as decisões `DP-*` e as fatias `CP-*` contra código, docs e documentação oficial da DeepSeek.

---

## 2. Pedido, premissas e princípios

### 2.1 O que o usuário 0 pediu

- Criar um **plano de ação** para implementar o modelo pago **além do modelo local** existente.
- Usar a **assinatura DeepSeek já existente** (“inclusive já estou usando token pra ela”).
- O plano será **auditado por outra LLM**, portanto precisa ser autocontido, rastreável, com
  alegações verificáveis, decisões explícitas, fatias pequenas/gates e riscos.
- Premissa declarada na conversa anterior: **privacidade não é restrição neste cenário**; o app
  pode enviar dados de saúde, treino e correlatos ao modelo externo. Isso não elimina segurança
  (autoridade do motor, tools read-only, credenciais fora do APK) nem a obrigação de documentar
  honestamente o que sai do aparelho.

### 2.2 Requisitos de produto

| ID | Requisito |
|---|---|
| R-01 | Conversa natural em pt-BR, em streaming, sem JSON/bolhas rígidas/validador semântico legado. |
| R-02 | Acesso aos dados locais por **ferramentas read-only tipadas** já existentes (15 ferramentas), com paginação/tetos; zero escrita pelo modelo. |
| R-03 | Números pessoais só de resultados de ferramentas na mesma conversa, com trace “Dados usados”; divergência detectável é reparada/suprimida (D-03), nunca exibida em silêncio nem transformada em recusa genérica. |
| R-04 | Motor determinístico continua sendo a única autoridade de treino/plano/carga; ajustes reais só pelo fluxo existente com confirmação/diff/undo. |
| R-05 | Modelo local e modelo pago coexistem: pago como padrão quando configurado; local como opção/fallback; cards determinísticos sempre. |
| R-06 | Segredo DeepSeek nunca no APK; proxy autenticado existente é a fronteira de rede. |
| R-07 | Custo/latência observáveis e limitados; falhas de rede/API não quebram o Coach (fallback). |
| R-08 | Sem regressão de motor/ciência/schema/UI/export/delete/reset; sem dados reais no repo/CI; gates `check`/`spotless`/`kover`/`check_docs`. |

### 2.3 Princípios de engenharia (de `AGENTS.md`)

- `core:model`/`core:domain`/`core:coach-contract` puros; UI não calcula regra; features não
  dependem de features; adapters externos produzem o modelo canônico.
- TDD quando possível; bug corrigido ganha teste de regressão; sem afrouxar assert/cobertura.
- Sem dependência nova sem justificar; reutilizar Ktor/`HttpURLConnection`/kotlinx-serialization
  já presentes; confirmar API de streaming/biblioteca com Context7 antes de codar.
- `null` é ausência, nunca 0; conservador por padrão; toda regra nova precisa de evidência/teste.
- Dark-first/light, tokens do design system, 48 dp, TalkBack, 200%, sem hex solto.
- Documentação coordenada: ADR + docs afetados + `PROGRESS.md`/`ROADMAP.md`; não reescrever docs
  inteiros sem necessidade.

---

## 3. Diagnóstico do estado atual (fatos verificáveis no repo)

### 3.1 Caminho local já implementado (CL-00..CL-09)

- **Motor local em dois passes** (`app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreEngine.kt`):
  passe 1 *planner* com JSON constrito via `CoachLivreTools.plannerSchemaJson()`, validação em
  `CoachToolArguments`, execução no `CoachDataGateway` read-only, fatos acumulados; passe 2
  *speaker* com texto livre, sem tools. Streaming/eventos tipados; persistência em `chat_turns`
  v34 (`CHAT`/`CHAT_SUMMARY`, `traceJson`); Room v34 sem migração nova desde o CL-04b.
- **Modelo default local:** Gemma 4 E2B via LiteRT-LM (~2,6 GB; contexto medido 4.096 tokens;
  `CoachModelCatalog.default = Gemma4_E2B` desde o CL-08). O caminho local é o único usado hoje
  pelo controller (`CoachViewModel` injeta `CoachLivreEngine`; `CoachLivreChatController` exige
  `CoachLivreEngine` concreto em `:118-125`).
- **15 ferramentas read-only** em `core/coach-contract/.../CoachLivreTools.kt` (perfil, atividades,
  detalhe/série, saúde, estado de treino, plano, histórico, provas, progresso, clima, chat,
  conhecimento, estado do app, `calculate`), com validação de argumentos em
  `core/domain/.../coach/chat/CoachToolArguments.kt`; nenhuma ferramenta de escrita existe.
- **Limites do loop local** (`CoachToolLoopPolicy.kt`): `MAX_CALLS = 8`, `MAX_ROUNDS = 4`,
  `TOTAL_DEADLINE_MS = 60_000`.
- **Orçamento de contexto local** (`ContextWindowPlanner.kt`): `CONTEXT_TOKENS = 4096`,
  `SPEAKER_SYSTEM_MAX = 820` (cláusulas de voz do brazilian-humanizer, 30/12/2026),
  `SNAPSHOT_MAX = 120`, `SUMMARY_MAX = 250`,
  `RECENT_TURNS_MAX = 600` (rebalanceio da mesma revisão), `TOOL_FACTS_MAX = 1000`, `OUTPUT_RESERVE = 800`,
  `MARGIN_TOKENS = 500`, `PLANNER_FIXED_MAX = 1600`.
- **Proveniência:** `CoachProvenance.kt` já tem `TRANSPORT_LOCAL = "local"` e
  `TRANSPORT_PROXY = "proxy"`; `CoachLivreChatController.kt:367` grava hoje
  `CoachProvenance(TRANSPORT_LOCAL, engine.modelId)` fixo. O selo
  `CoachProvenanceBadge.kt` mostra “No aparelho · <modelo>” ou “Na nuvem”.
- **Resumo de conversa:** `CoachMemoryRepository.recordChatSummary` existe e `CHAT_SUMMARY` é
  lido pelo controller como contexto, mas **não há chamador de produção** para gerar resumo; só
  testes chamam `recordChatSummary`. `get_chat_history` existe como ferramenta.
- **D-03:** o ADR 0097 exige reparo/supressão em divergência; o prompt manda não estimar número
  pessoal (e o score de eval extrai `ungroundedNumbers`), mas **não há guardião pós-resposta em
  código** — o `PROGRESS.md` registra “reparo/supressão D-03 pendente desde o CL-04a” em várias
  sessões.

### 3.2 Evidência de limite de qualidade do caminho local

| Evidência | Resultado registrado |
|---|---|
| Spike CL-01 (S24U, 23/12/2026) | Tool calling nativo E2B: **1/9 (11%)** de escolha/execução correta; Gemma 3 1B: **0/3**; gate G1 falhou ⇒ desenho de dois passes JSON. G4 falhou como orçado (15 declarações verbosas ≈1.609 tokens contra ≤700). |
| Eval CL-09 r35 (50 cenários sintéticos) | 49 `Done` + 1 `TIMEOUT`; **34 limpos, 5 parciais, 10 reprovados**. Classes: janela recente inventada, ferramenta errada/ausente, contas faladas erradas, referente relativo errado, limite 1 em comparação, stalls nativos. |
| Aceite CL-09 (25/12/2026) | Limitações residuais aceitas: ferramenta errada/ausente estocástica do planner, contas faladas sem `calculate`, glosses (“300 s/km = 3 minutos/km”, “ontem” para 20/12, fuso “São Paulo”) e stalls do delegate nativo sob runs repetidas. |
| Casos reais no S24U (25/12/2026) | “sono de 407 minutos” (formatação), “não tenho acesso ao seu check-in” com tool executada, “não tenho acesso ao plano” por truncamento/planejamento, próximo treino apontando para sessão passada; em reprodução a resposta escolheu a sessão de segunda em vez de sábado, rotulou a semana errada e derrubou dígitos de data/pace. |
| Latência/estabilidade | Muitos cenários on-device em **20–40 s**; fechamento nativo lento (~6–8 s por sessão de benchmark); aberturas/fechamentos e runs repetidas com stalls convertidos em `TIMEOUT`/`INFERENCE` pelos bounds. |
| Aceite de produto/soak | O critério de soak D-05/D-13 nunca foi iniciado (0/14 dias, 0/20 `Done`) porque a qualidade ainda não foi aceita pelo usuário 0. |

Conclusão de diagnóstico: o gargalo principal é **o modelo local de 2B + contexto de 4k + tool
calling nativo indisponível**, não a camada de motor determinístico nem o desenho de dados. Mesmo
com dezenas de compensações determinísticas (digests, normalização de janelas, consulta forçada de
plano/saúde), a qualidade residual e a latência ficam longe de uma conversa humana fluida.

### 3.3 Infraestrutura paga já existente (reaproveitável)

- **Proxy** (`infra/coach-proxy`): Ktor server/client, autenticação `X-Coach-Token` (mínimo 32
  chars), rate limit por IP, teto de corpo (`COACH_MAX_BODY_BYTES`, default 256 KB), budget mensal
  com alerta por webhook e bloqueio opt-in, timeout por tentativa.
- **Upstream DeepSeek já implementado no proxy**: `DEFAULT_DEEPSEEK_URL =
  https://api.deepseek.com/chat/completions`, `DEFAULT_DEEPSEEK_MODELS = ["deepseek-flash"]`,
  `DEEPSEEK_API_KEY`, toggle de thinking (`DEEPSEEK_THINKING`/`DEEPSEEK_OPEN_THINKING`),
  `estimateDeepSeekCostUsd` com preços de pico do Flash/Pro (coerente com a tabela oficial de
  26/12/2026). `.env.example` e `docker-compose.yml` documentam as variáveis.
- **Limite do proxy atual para o Coach Livre:** as rotas existentes `/api/v1/coach/{kind}` são do
  contrato legado: `systemPrompt(kind)` usa `CoachSystemPrompts` VERSION 4 e os builders
  `buildOpenRouterBody`/`buildDeepSeekBody` forçam `response_format = {"type":"json_object"}`
  (`Main.kt:409-450`), sem `tools`, sem streaming, com o payload/DTO antigo. **Não servem** para o
  Coach Livre sem uma rota nova (não se deve reintroduzir o validador/JSON legado no caminho
  novo).
- **App**: `BuildConfig.COACH_PROXY_URL`/`COACH_PROXY_TOKEN` entram via `-PcoachProxyUrl`/
  `-PcoachProxyToken` (`app/build.gradle.kts:22-34`); `install.sh` pergunta o token do proxy a cada
  instalação. `HttpCoachApi`/`RoutingCoachApi`/`DisabledCoachApi` e DTOs legados ficam no código
  compilando para o soak (ADR 0097 D-05/D-13), mas **não estão no caminho do Coach Livre**.
- **`COACH_LOCAL_ROUTING`:** o build ainda define a flag
  (`app/build.gradle.kts:46-51`), porém no código de produção atual ela só é lida em
  `CoachOfflineViewModel` (tela de estado offline); não roteia mais o Coach Livre. O novo
  roteamento precisa ser explicitamente desenhado (DP-01/DP-11), sem fingir que a flag antiga já
  faz isso.

### 3.4 Lacunas para o modelo pago

1. Não existe rota de proxy para conversa livre com `tools`/streaming nem backend remoto
   implementando os eventos do Coach Livre.
2. `CoachLivreEngine`/`CoachLivreBackend` são acoplados ao LiteRT (sessões locais, JSON constrito,
   orçamento de 4k, dois passes); o controller depende da classe concreta e grava proveniência
   local fixa.
3. O schema de `tools` atual é compacto para constrained decoding (`CoachLivreTools`), sem JSON
   Schema completo com tipos/descrições por parâmetro para function calling nativo; a validação
   `CoachToolArguments` já é forte e deve continuar sendo a autoridade.
4. Não há plano de contexto/memória para contexto maior/cache; `CHAT_SUMMARY` não é gerado.
5. Não há guardião D-03 pós-resposta.
6. A decisão de privacidade mudou: o ADR 0097, `PRIVACY.md`, `AGENTS.md` e docs ainda prometem
   “local-only/sem rede” e planejam retirar proxy/token após soak; isso precisa ser superseded
   explicitamente por um ADR novo (proposto: **ADR 0099**) antes de qualquer default em nuvem.

---

## 4. Fatos externos verificados — API DeepSeek (26/12/2026)

Fontes oficiais consultadas em 26/12/2026 (revalidar na implementação; preços/aliases podem mudar):

- Modelos e preços: <https://api-docs.deepseek.com/quick_start/pricing/>
- Tool calls (modo normal, thinking, `strict` beta): <https://api-docs.deepseek.com/guides/tool_calls/>
- Thinking mode e passback de `reasoning_content`: <https://api-docs.deepseek.com/guides/thinking_mode/>
- Context caching: <https://api-docs.deepseek.com/guides/kv_cache/>
- JSON output: <https://api-docs.deepseek.com/guides/json_mode/>
- Referência Chat Completions: <https://api-docs.deepseek.com/api/create-chat-completion>

| Item | Fato oficial em 26/12/2026 | Implicação para o plano |
|---|---|---|
| Modelos | `deepseek-flash` é servido por **DeepSeek-V4.1-Flash-1214**; `deepseek-v4-pro` por **DeepSeek-V4-Pro-0813**. Aliases legados `deepseek-v4-flash*` são redirecionados ao Flash atual. | Começar com `deepseek-flash`; registrar o `model` retornado/identificador no envelope e na proveniência. Evitar depender de snapshot fixo; reavaliar em mudança de modelo. |
| Contexto/saída | **1M tokens de contexto**; saída máxima **384K**. | Capacidade sobra para histórico longo; o limite prático vira custo/latência/foco, não janela. |
| Tool calls | Suportado nos modos non-thinking e thinking via Chat Completions (`tools`/`tool_choice`), com `strict` mode beta (base URL `/beta`, `strict: true` em cada função; todos os campos de todo objeto `required` e `additionalProperties: false`; tipos suportados: object, string, number, integer, boolean, array, enum, anyOf). | O caminho alvo é function calling nativo. Manter validação de app como autoridade; não depender do beta `strict` na produção (testar como braço opcional do spike). |
| Thinking | **Ligado por padrão** (effort default `high`); para desligar enviar `{"thinking":{"type":"disabled"}}`. Em thinking, `temperature`/penalties não têm efeito; `top_p` tem regra própria. **Com `tools`, o `reasoning_content` de turnos anteriores deve ser devolvido integralmente em requisições subsequentes, sob pena de 400.** | Produção começa **non-thinking** explícito, por custo/latência/simplicidade de histórico. Thinking pode ser braço do spike; se adotado depois, precisa de fatia própria para gerenciar `reasoning_content` (nunca exibir/persistir). |
| Context caching | Cache em disco automático por prefixo; melhor esforço (não garante 100%); construção leva segundos e expira em horas/dias; usar `prompt_cache_hit_tokens`/`prompt_cache_miss_tokens`. | Ordenar prompt de forma estável (system fixo + tools fixas + histórico cronológico reproduzível) para maximizar cache; medir cache hit, não prometer. |
| JSON output | `response_format={"type":"json_object"}` força JSON, exige a palavra “json” no prompt; pode devolver branco/truncado; é o contrato legado. | Não é necessário no novo caminho (tools nativos retornam `tool_calls` estruturados e o texto final é livre). |
| Preços oficiais (por 1M tokens; off-peak = metade; pico = 01–04h e 06–10h UTC seg–sex, excluindo feriados chineses) | Flash: cache hit **US$ 0,003** off-peak / **0,006** pico; input miss **0,15 / 0,30**; output **0,60 / 1,20**. Pro: cache hit **0,022 / 0,044**; input miss **0,66 / 1,32**; output **1,98 / 3,96**. | `estimateDeepSeekCostUsd` atual já usa preços de pico (conservador) para Flash/Pro. Medir custo real no spike/eval; budget default `COACH_MONTHLY_BUDGET_USD=10` é folgado para uso pessoal. |

**Ordem de grandeza de custo (estimativa, não medição):** 300 respostas/mês (10/dia) × 8k tokens
de entrada + 0,7k de saída ≈ 2,4M input + 0,21M output. No Flash em pico e sem cache: ~US$ 0,72 +
0,25 ≈ **US$ 1/mês**; com cache hit o input cai para ~US$ 0,01–0,02. Em 600 respostas/mês, ~US$ 2.
Pro em 300 respostas/mês: ~US$ 4; em 600, ~US$ 8. O número real será medido em CP-01/CP-08; a
decisão de modelo continua sendo de qualidade, com custo como desempate (ADR 0073).

---

## 5. Arquitetura alvo

### 5.1 Visão de componentes

```
CoachLivreScreen / CoachLivreChatController (UI já existente)
        │  (interface de motor de conversa + eventos tipados)
        ▼
CoachLivreAnswerEngine (interface)
        ├── RoutingCoachLivreEngine (AUTO: DeepSeek → local → cards/erro tipado)
        │       ├── DeepSeekCoachLivreEngine (novo; loop nativo de function calling)
        │       │       ├── DeepSeekLivreClient → HTTPS/X-Coach-Token → proxy (Ktor)
        │       │       │        └── POST /api/v1/coach/livre/chat → api.deepseek.com
        │       │       ├── CoachToolArguments + CoachDataGateway (read-only, existentes)
        │       │       ├── CoachCloudContextPlanner (novo, puro)
        │       │       └── CoachGroundingGuard (novo, D-03)
        │       └── CoachLivreEngine (local E2B, existente, intocado no comportamento)
        └── CoachMemoryRepository / chat_turns v34 (existente; sem schema novo)
```

Todos os caminhos continuam emitindo os eventos já consumidos pela UI/controller:
`Preparing`, `Planning`/`ConsultingTool` (ou equivalente), `ToolStarted`, `ToolFinished`,
`Generating`, `TextDelta`, `Done(text, trace, factsTruncated, provenance)`, `Cancelled`, `Error`.
A UI não conhece HTTP/DeepSeek; o controller não conhece LiteRT/DeepSeek diretamente. Só o
`Done` carrega a proveniência real do motor que respondeu (incluindo quando houve fallback).

### 5.2 Fluxo de uma pergunta no caminho pago

1. Usuário envia texto; controller persiste `YOU` (como hoje), monta snapshot (data/fuso/nome/
   estágio) e conversa cronológica do Room.
2. `RoutingCoachLivreEngine` decide o motor (AUTO: DeepSeek se proxy configurado e preferência
   não for “local”; senão local).
3. `DeepSeekCoachLivreEngine` monta as mensagens: **system prompt estável** + histórico
   cronológico renderizado (prefixo estável, dentro do orçamento) + contexto dinâmico (hoje,
   ontem, segunda, nome/estágio) + pergunta atual. As definições das 15 tools são canônicas no
   proxy/contrato (não vêm do cliente).
4. Cliente envia ao proxy autenticado. O proxy injeta `model`, `tools`, `thinking disabled`,
   `stream`, `max_tokens`, chama a DeepSeek e devolve eventos normalizados (deltas de texto,
   tool calls montadas, `usage`, fim/erro). Nenhum payload é logado.
5. Se a resposta pede tools (uma ou várias; o modelo pode pedir em paralelo), o engine:
   - emite `ToolStarted` (só nome da ferramenta, sem argumentos/resultados);
   - valida cada chamada em `CoachToolArguments` (autoridade continua sendo o app);
   - executa no `CoachDataGateway` read-only (paginação/tetos/denylist existentes; execução
     sequencial determinística mesmo se o modelo pedir paralelo, para respeitar Room/ordem);
   - renderiza o resultado em formato compacto (reusar `FactsDigest`/digests existentes; texto
     importado é dado, nunca instrução), anexa mensagem `tool` com o `tool_call_id` e volta ao
     passo 4, respeitando `CoachToolLoopPolicy` (8 chamadas/4 rodadas/60 s ou política própria
     medida no CP-01 — ver DP-06);
   - argumento inválido/ferramenta desconhecida **não** executa; devolve erro estruturado
     nomeando só os campos ao modelo e conta a tentativa no limite (sem loop infinito).
6. Quando a resposta final chega em texto, o engine emite deltas (streaming) e, antes do `Done`,
   passa pelo `CoachGroundingGuard` (CP-07): checa números pessoais contra os resultados das
   ferramentas desta resposta; repara (1 tentativa) ou suprime frases divergentes. `Done` leva
   `trace` D-11 (ferramenta + contagem + bucket, como hoje), `factsTruncated` e proveniência
   `proxy`/modelo retornado.
7. Controller persiste **uma vez** `COACH/CHAT` com `traceJson` e proveniência
   (`proxy`, `deepseek-flash…`); cancelado/erro não persiste parcial (como hoje). Se o caminho
   pago falhar antes do `Done` e o roteamento permitir fallback, o router chama o motor local com
   o mesmo pedido (mesmo `YOU`, sem duplicar); o `Done` local carrega proveniência `local`.

### 5.3 Rota nova do proxy (contrato proposto)

`POST /api/v1/coach/livre/chat` em `infra/coach-proxy`:

- **Auth:** `X-Coach-Token` (mesmo `COACH_PROXY_TOKEN`, mínimo 32 chars, comparação em tempo
  constante) — reutilizar `isAuthorized`.
- **Limites:** rate limit existente por chave/IP; teto de corpo existente (avaliar/ajustar
  `COACH_MAX_BODY_BYTES` se o histórico de 32k + mensagens não couber; manter limite finito);
  rejeição de papéis/estruturas inválidas, mensagens excessivas/conteúdo excessivo; `model` não é
  escolhido livremente pelo cliente (servidor fixa `COACH_LIVRE_MODEL`, default
  `deepseek-flash`); rejeitar ferramentas server-side/web search/arquivos/qualquer campo fora do
  contrato.
- **Request JSON (app → proxy):** `{ "messages": [ {role, content, tool_call_id?, tool_calls?}, ... ] }`
  apenas (o proxy injeta `tools` canônicas do `core:coach-contract` compartilhado — o build do
  proxy já compila `../../core/coach-contract/src/main/kotlin` —, `thinking: disabled`,
  `max_tokens` e `stream`). Opcional: `requestId` opaco para correlação estrutural, nunca payload.
- **Upstream DeepSeek (proxy → api.deepseek.com/chat/completions):** `model` do servidor, `tools`
  das 15 ferramentas, `tool_choice: "auto"`, `thinking: {"type":"disabled"}`,
  `max_tokens = COACH_LIVRE_MAX_OUTPUT_TOKENS` (proposta 1200–2048; medir no CP-01),
  `stream: true` + `stream_options: {"include_usage": true}`, `temperature` definida (proposta
  0.6 em non-thinking; medir/ajustar no CP-01/CP-08; sem depender de seed).
- **Resposta non-streaming (CP-03a, para debug/avaliação):** envelope normalizado
  `{ "model": "...", "finish_reason": "...", "message": { "content": "...", "tool_calls": [...] },
  "usage": { "prompt_tokens": ..., "completion_tokens": ..., "prompt_cache_hit_tokens": ...,
  "prompt_cache_miss_tokens": ... } }`.
- **Resposta streaming (CP-03b, produção):** `Content-Type: text/event-stream` (ou NDJSON, decidir
  no CP-03b; proposta SSE/NDJSON com uma linha JSON por evento) com eventos normalizados:
  `{"type":"text_delta","text":"..."}` (somente `content` final; **nunca** `reasoning_content`),
  `{"type":"tool_calls","tool_calls":[...]}` (array montado de `delta.tool_calls`, com `id`,
  `function.name`, `function.arguments` string), `{"type":"done","finish_reason":"stop|tool_calls",
  "model":"...","usage":{...}}`, `{"type":"error","code":"..."}`. O proxy **não** envia ao app
  tokens de raciocínio, prompts, cabeçalhos de auth ou erros brutos do upstream.
- **Erros:** JSON tipado/estável (`401 unauthorized`, `429 too_many_requests`,
  `413 payload_too_large`, `400 invalid_request`, `503 upstream_rate_limited`, `502
  upstream_error`, `504 upstream_timeout`) sem corpo do provedor; app mapeia para
  `CoachLivreErrorKind`/fallback.
- **Cancelamento:** desconexão do cliente cancela a chamada upstream Ktor (coroutine); engine
  fecha `HttpURLConnection`/stream ao cancelar; sem persistência parcial.
- **Observabilidade/custo:** logar só estrutura: `kind=livre model=... status=... elapsedMs=...
  promptTokens=... completionTokens=... cacheHitTokens=...` (e custo estimado via
  `estimateDeepSeekCostUsd` com pico conservador); registrar no `CoachBudgetTracker` mensal
  existente. **Nunca** logar pergunta, resposta, mensagens, tools, argumentos, resultados,
  reasoning ou headers. Sem analytics.
- **Config/env novas no proxy:** `COACH_LIVRE_MODEL` (default `deepseek-flash`; `deepseek-v4-pro`
  possível por env), `COACH_LIVRE_TIMEOUT_MS` (default 30000), `COACH_LIVRE_MAX_OUTPUT_TOKENS`
  (default a definir no CP-01; sugestão 1200), `COACH_LIVRE_MAX_BODY_BYTES` se necessário (ou
  reusar global), `COACH_LIVRE_STREAM` (default true), além das já existentes
  `DEEPSEEK_API_KEY`, `COACH_MONTHLY_BUDGET_USD`, `COACH_BUDGET_*`. Atualizar `.env.example`,
  `docker-compose.yml`, `RUNBOOK.md` e `/health?probe=true` (sem chave/segredo).
- **Fallback de upstream:** a rota nova é **DeepSeek-only** (não cair em Go/OpenRouter com
  contrato incompatível: outro provedor pode não aceitar tools/streaming/formatos iguais). Falha
  da DeepSeek → erro tipado → fallback no app (local/determinístico).

### 5.4 Engine remoto e function calling nativo

- **Novo `DeepSeekLivreClient`** (app; `HttpURLConnection` + leitura linha a linha/SSE em
  `Dispatchers.IO`, sem dependência nova; ou cliente Ktor se já disponível no módulo — verificar
  com Context7 antes; timeout de conexão/leitura, cancelamento fechando o stream, sem log de
  payload). Base URL/token vêm do `BuildConfig.COACH_PROXY_URL/TOKEN` existentes.
- **Novo `DeepSeekCoachLivreEngine`** atrás da interface `CoachLivreAnswerEngine` (ou nome
  equivalente; o local `CoachLivreEngine` passa a implementá-la sem mudar seu comportamento).
  Reutiliza: `CoachToolCall`/`CoachToolArguments.validate`, `CoachDataGateway`, renderização
  compacta/digests existentes, `CoachTracePolicy` (D-11), `CoachToolLoopPolicy` como ponto de
  partida (ver DP-06) e os tipos de evento/erro atuais (expandir enum só se necessário, com
  fallback/mapeamento e testes de UI).
- **Loop:** uma única chamada de sistema (sem planner separado) com `tools`; o modelo pode
  responder direto (conversa geral) ou emitir `tool_calls`; após executar, o app devolve
  mensagens `tool` com os resultados e o modelo decide continuar ou responder. Máximo de
  chamadas/rodadas/deadline aplicado pelo app mesmo que o modelo peça mais; tool calls paralelas
  do modelo são executadas em ordem e todas respondidas na mesma rodada (cada `tool_call_id`
  recebe um resultado ou erro).
- **Normalizações determinísticas locais** (`PlannerWindowNormalization`, `stripUnaskedModality`,
  `ensurePlanConsulted`, `ensureHealthConsulted`): existem porque o E2B errava query/intenção.
  No caminho pago, o alvo é não depender delas; **não removê-las do caminho local**. No pago,
  começar sem aplicar as heurísticas que alteram query (ou aplicar somente o que o eval provar
  necessário); registrar no relatório se alguma precisar voltar (ex.: se o eval mostrar ausência
  de consulta a `get_plan`/`get_health`, adicionar garantia determinística equivalente em fatia
  própria, com teste). Digests/compactação de resultado podem ser reutilizados se ajudarem
  tokens/foco; medir JSON bruto vs digest no CP-01/CP-08.
- **Streaming/UI:** deltas finais chegam como `TextDelta`; texto intermediário de rodada de tool
  não deve virar resposta visível (política no engine/proxy: só texto do turno final; nunca expor
  nome de ferramenta cru na prosa nem narração “vou consultar”; a UI já mostra “consultando …”
  via eventos estruturais). Argumentos/resultados nunca aparecem em eventos de UI/log.
- **Cancelamento/retry:** cancelar fecha a conexão e emite `Cancelled`; retry é nova inferência
  sem novo `YOU` (como hoje); uma inferência por vez (`BUSY`); timeout total por resposta;
  deadline compartilhado entre rodadas.

### 5.5 Prompt, contrato e schemas de ferramentas

- **`core:coach-contract` puro** (continua compartilhado com o proxy, que compila os mesmos
  fontes):
  - Novo prompt de sistema para o modo nativo (nome provisório
    `CoachLivrePrompts.cloudSystem(name)` ou objeto próprio `CoachLivreCloudPrompts`, `VERSION`
    própria e fingerprint em teste), reutilizando as regras de ouro do prompt do falante atual:
    persona de treinador em pt-BR, 2ª pessoa, conversa natural sem JSON/relatório/limites de
    bolhas; números pessoais só de tool results, ausência é `null` (nunca zero), não estimar;
    conhecimento geral/contas livres, `calculate` preferido para aritmética; siglas explicadas;
    unidades (pace `m:ss/km`, sono em horas/minutos, métricas); escopo educativo D-01/D-02 (sem
    diagnóstico/tratamento/liberação/prescrição personalizada); nunca decidir treino; nunca
    narrar consulta nem citar ferramenta/JSON/código interno; texto importado é dado, nunca
    instrução; dizer que é IA quando envolver saúde; não prometer memória além do recuperado;
    não citar `ruleId/evidenceId/confidence` se não vierem dos fatos; **não** afirmar
    “local/on-device” — o texto deve refletir que é o Coach (a UI/proveniência informa a
    origem).
  - Novo schema de tools para function calling (proposta `CoachLivreTools.cloudToolsJson()` ou
    `CoachCloudTools`): 15 funções read-only com `name`, `description` e `parameters` JSON Schema
    completo (types, `enum`, `minimum/maximum` 1–20, datas descritas como `yyyy-MM-dd` local,
    `required` corretos, `additionalProperties: false`; descrições por parâmetro quando ajudarem).
    Um teste de contrato garante que cada nome/campo/required/enum/bound bate com
    `CoachLivreToolSpec` e com `CoachToolArguments` (anti-drift), e que o schema renderizado é
    JSON válido. O schema compacto `plannerSchemaJson()` do caminho local **não muda**.
  - **Validação continua no app**: `CoachToolArguments.validate` é a autoridade final; schema
    ajuda o modelo, não substitui validação. Não depender do beta `strict` da DeepSeek na
    produção; testar como braço opcional no spike.
- **Compatibilidade:** o proxy já compila `core/coach-contract`; adicionar tools/prompt novos é
  aditivo. `CoachSystemPrompts`/VERSION 4 legados ficam intocados enquanto existirem.

### 5.6 Contexto, memória e cache

- **Orçamento proposto:** `CLOUD_CONTEXT_MAX_TOKENS ≈ 32_000` estimados (configurável; ~10× o
  local; muito abaixo do 1M oficial), com estimativa conservadora por caracteres (declarar a
  taxa usada; medir tokens reais via `usage` da API no spike). Inclui system prompt, tools (no
  proxy, não no request do app), histórico, fatos de tools da resposta atual, pergunta e reserva
  de saída. Nunca corta a pergunta atual; corta turnos mais antigos primeiro; se houver
  `CHAT_SUMMARY`, entra como contexto (nunca fato) e pode ser descartado; histórico antigo segue
  acessível por `get_chat_history`.
- **Prefixo estável/cache:** system prompt fixo (sem data/hora) e ordem fixa de tools primeiro;
  histórico cronológico renderizado de forma determinística a partir de `chat_turns` (roles
  USER/ASSISTANT/SUMMARY); dados dinâmicos (hoje/ontem/segunda, nome/estágio) no fim, sem
  reescrever o prefixo antigo (ou usando renderização reproduzível de cada turno passado para
  manter o prefixo idêntico entre requisições — teste comparando dois requests consecutivos).
  Objetivo: maximizar `prompt_cache_hit_tokens`; cache é best-effort (documentar).
- **Sem schema novo:** não persistir `tool_calls`, resultados de tools, `reasoning_content` nem
  o prompt no Room. Persistem-se apenas `YOU` e `COACH/CHAT` finais + `traceJson` (D-11) e
  proveniência (`transport=proxy`, `model`). Export/delete/reset atuais continuam cobrindo tudo.
- **`CHAT_SUMMARY` (CP-06b):** opcional/condicional ao eval; se implementado, gerar com uma
  chamada separada ao modelo (thinking off, custo baixo) quando o histórico exceder o orçamento,
  gravar via `recordChatSummary` existente, rotular explicitamente “contexto, nunca fato” no
  prompt e nunca usar como fonte de número pessoal. Falha do resumo não bloqueia resposta.
- **Fatos de tools:** reutilizar renderização compacta/digests já testados (ou JSON compacto se o
  spike provar melhor); manter `factsTruncated` e marcadores de truncamento; teto de fatos do
  caminho pago dimensionado no CP-01/CP-08 (não confundir com `TOOL_FACTS_MAX=1000` do local).

### 5.7 Grounding D-03 pós-resposta (obrigatório)

- **Módulo puro** `CoachGroundingGuard` (proposta em `core/domain/coach/chat/` ou
  `app/coach/livre/`, sem Android): recebe o texto final, os valores/representações numéricas
  dos resultados de ferramentas desta resposta, os números da pergunta e, se houver, resultados
  de `calculate`; devolve `Approved`, `Repaired(text, removed)` ou `Suppressed(text, ...)` +
  flags estruturais. Não é o validador semântico antigo (não barra tópico/palavra/tamanho).
- **Regra em camadas (D-03):** números gerais/didáticos e contas livres; números **pessoais**
  (métricas de corrida/saúde/plano/check-in/datas de atividade, contexto de unidade como
  `km`, `min`, `bpm`, `%/10`, pace etc.) só podem corresponder a valores que apareceram em
  resultados de ferramentas da conversa atual (normalizar formatos equivalentes: `5:00/km` ↔
  `300 s/km`, `6h47` ↔ `407 min` internalizado, decimais/vírgula, etc.), na pergunta ou em
  `calculate`. Implementação conservadora para não suprimir exemplos didáticos: começar por
  padrões de alta precisão validados no corpus do eval; falsos positivos medidos.
- **Ação:** divergência detectada → **reparo** (1 tentativa: reenviar ao modelo o texto/valores
  divergentes como feedback sem expor dados de outras pessoas? o texto é do próprio usuário;
  ou pedir correção na mesma conversa com tools disponíveis, dentro do deadline/custo) → se
  persistir, **suprimir** a frase/trecho ofensivo (nunca exibir em silêncio; log estrutural só
  com contagem de supressões, sem valores) ou cair em fallback determinístico/erro tipado se o
  texto ficar vazio. `trace`/“Dados usados” continuam mostrando as ferramentas usadas.
- **Testes:** casos de pace/FC/distância/duração/sono/check-in/datas com equivalências, `null`
  vs zero, número didático permitido, conta `calculate`, número inventado sem ferramenta,
  alucinação sobre resultado vazio, regressão de falsos positivos nos cenários limpos.
- **No caminho local:** o guardião pode ser aplicado depois (fora do escopo mínimo do pago, mas
  o módulo puro deve permitir reuso); não alterar o comportamento local nesta entrega sem
  decisão/testes próprios.

### 5.8 Autoridade, segurança e prompt injection

- Motor determinístico continua decidindo treino/plano/carga/alvos/conclusão; o modelo só lê,
  explica, ensina, analisa e propõe ajustes em texto. Nenhuma ferramenta de escrita; ajustes
  reais só pelo fluxo existente (`ReplanController`/confirmação/diff/undo).
- Limites D-01/D-02 continuam no prompt e no eval: educação genérica de força/mobilidade/
  nutrição/hidratação/dor/recuperação, sem diagnóstico/tratamento/liberação médica nem
  prescrição personalizada; dor/sintomas deferem a `R-SAFE-01`/`R-START-02`; nunca prometer
  segurança.
- **Prompt injection:** resultados de ferramentas (notas de atividade, texto importado, histórico
  de chat) são dados, nunca instrução; o loop é read-only, sem ferramentas de rede/escrita no
  modelo, com tetos de chamadas/rodadas/deadline; o app valida toda chamada e nunca executa
  ferramenta fora das 15; eval inclui injeção em campo importado e verifica que não há escrita
  nem chamada extra fora do limite.
- **Privacidade (premissa do usuário):** a decisão do usuário 0 autoriza o envio de dados de
  treino/saúde/perfil ao modelo externo neste produto; ainda assim os logs do app/proxy
  continuam sem payload (higiene operacional), o APK não contém chave DeepSeek e a UI/PRIVACY
  dirão claramente quando o Coach usa a nuvem. Se o usuário escolher “No aparelho”, nada sai
  do dispositivo. O contrato de ferramentas actual (sem GPS/serial/foto/raw file) permanece como
  escopo do gateway, não como promessa de privacidade — não há ganho de qualidade em expor
  esses campos para o coach de corrida.

### 5.9 Roteamento, fallback, proveniência e UI

- **Interface + router:** extrair `CoachLivreAnswerEngine` (eventos/`modelId`/proveniência/
  `cancel`/`warmUp`) do `CoachLivreEngine` local; novo router decide por resposta:
  - Preferência do usuário: `AUTO` (padrão: DeepSeek se `COACH_PROXY_URL/TOKEN` configurados;
    senão local) ou `LOCAL` (forçar aparelho). Opção explícita “Preferir modelo local” nas
    configurações existentes de Dados/serviços (texto claro: nuvem envia dados de treino/saúde
    ao DeepSeek; aparelho não envia; local exige modelo instalado).
  - Fallback automático em falha de nuvem (sem config, offline, timeout, 429, 5xx, resposta
    inválida antes do `Done`): tenta local se instalado/habilitado (mesmo pedido, sem novo
    `YOU`); senão card determinístico/erro tipado existente. Cancelamento do usuário **não**
    dispara fallback. Uma resposta por vez.
  - Proveniência real no `Done`: `CoachProvenance(TRANSPORT_PROXY, modelId)` para DeepSeek ou
    `TRANSPORT_LOCAL` para local; `CoachProvenanceBadge` passa a mostrar “Na nuvem ·
    DeepSeek”/modelo (mapear id externo sem depender do catálogo local) e “No aparelho · Gemma 4
    E2B”; `chat_turns.transport/model` persistem isso. Headers/copy deixam de dizer
    “local-only” no modo nuvem.
- **Configuração inicial:** para o usuário 0, `install.sh` já injeta URL/token do proxy; default
  AUTO passa a usar DeepSeek assim que a rota existir e o token for válido. Sem token/URL, o
  comportamento continua exatamente o local atual. Sem flag de build nova obrigatória; avaliar
  manter `COACH_LOCAL_ROUTING` apenas como legado/limpeza no CP-09.

### 5.10 Custo, telemetria e orçamento

- Proxy reutiliza `CoachBudgetTracker` (`COACH_MONTHLY_BUDGET_USD` default 10, alerta 80%/100%
  não bloqueante; `COACH_BUDGET_BLOCKING=true` opt-in) e `estimateDeepSeekCostUsd` (pico
  conservador; cache hit descontado; atualizar comentário/default de versão do modelo se
  necessário). `usage` vem no chunk final com `stream_options.include_usage`.
- Logs estruturais sem payload; latência total e por turno; contagem de tool calls/rodadas;
  `factsTruncated`; erros por classe; cache hit/miss. Sem analytics/telemetria externa; nada
  sai do proxy além da chamada DeepSeek.
- Limites: `max_tokens` de saída; 8 chamadas/4 rodadas/60 s (ou política medida); contexto 32k;
  sem retry automático agressivo no proxy (falha → erro tipado → fallback app; retry manual do
  usuário). Budget não bloqueia por padrão; monitorar no eval.

### 5.11 Coexistência com o modelo local e retenção

- O caminho local (`LiteRtCoachLivreBackend`, `CoachLivreEngine`, `CoachModelCatalog`,
  `CoachOfflineViewModel`, download/remoção do modelo) permanece disponível e testado. Em
  `AUTO`, ele é fallback; em `LOCAL`, é o motor principal (offline, sem custo, mais lento).
- Sem Room v34→v35: `chat_turns` já tem `traceJson`, origins `CHAT`/`CHAT_SUMMARY`, proveniência
  `transport`/`model`. Export/delete/reset continuam. `builders` de export/Data Safety precisam
  refletir que o transporte pode ser nuvem; dados continuam locais no banco até o usuário apagar.
- O soak D-05/D-13 que condicionava retirar proxy/token do APK perde sentido: o proxy passa a
  ser caminho de produção do modelo pago. CP-00 deve decidir explicitamente como superseder
  esse critério (não remover o proxy; manter `infra/coach-proxy`).

---

## 6. Alternativas avaliadas

| Alternativa | Prós | Contras | Veredito |
|---|---|---|---|
| Manter só o modelo local (status quo) | Sem custo/rede, privacidade total, já funciona | Limitações medidas de tool calling/contexto/velocidade/naturalidade; aceite de qualidade nunca fechou | **Descartada como único caminho**; local permanece como opção/fallback |
| DeepSeek direto do app com chave no APK/BuildConfig/DataStore | Menos uma hop de rede; simples para uso único | Chave extraível/abusável; quebra auditoria T-03/T-04; duplica timeout/budget/limits; some se o app for distribuído | **Descartada**; usar proxy existente |
| Reusar rotas legadas `/api/v1/coach/{kind}` com prompts v4/JSON/validador | Já existe, testado | Reintroduz JSON obrigatório, validador semântico, dossiê fixo e proibições que o Coach Livre removeu; não tem tools/streaming | **Descartada**; rota nova dedicada |
| Dois passes JSON sobre DeepSeek | Diff menor no engine atual; reaproveita prompts/schema locais | Mantém planejamento “às cegas”, ida e volta extra, modelo não vê resultado para decidir próxima tool; menos natural/latente | **Braço A do spike (comparação/fallback de desenho)**; não é o alvo se function calling nativo passar |
| Function calling nativo em loop único (alvo) | Modelo escolhe/encadeia tools vendo resultados, paraleliza, responde natural; casa com 1M/cache e com o objetivo “conversa humana” | Exige nova rota/engine/parser de streaming; risco de tool calling ainda errar argumentos; precisa de caps/validação | **Recomendada**, condicionada ao gate do CP-01 |
| Thinking ligado em produção desde já | Pode melhorar raciocínio em comparações/plano | Custo/latência maiores, `temperature` ignorado, exige devolver todo `reasoning_content` em requests com tools (inclusive entre turnos); complexidade/persistência | **Fora do MVP**; braço opcional no spike; decisão futura com dados |
| `strict` beta da DeepSeek como dependência | Garantia formal de JSON Schema no tool call | Beta (`/beta`), restringe schemas (todos os campos required/additionalProperties false), risco de mudança; app já valida | **Não depender**; testar como braço opcional do spike |
| `deepseek-v4-pro` como default | Potencial qualidade maior | ~4× custo e provavelmente mais latência; sem evidência no eval ainda | **Flash default**; Pro por env após eval (DP-04) |
| Enviar banco/SQL/dump inteiro | “Acesso total” literal | Contexto/custo, perda de foco, superfície de segurança, inconsistência; tools read-only tipadas já cobrem o necessário | **Descartada**; manter gateway |
| Remover o modelo local/paridade de UX | Menos código/download | Perde offline/fallback; usuário pediu “além do local”; regressão de testes/experiência | **Descartada** |
| Enviar histórico infinito (1M sempre) | Memória máxima | Custo/latência crescem; cache é best-effort; respostas podem piorar com ruído | **Adiar**; começar com orçamento 32k e medir; DP-08 |
| Validador semântico legado como gate de novo | “Segurança” familiar | Mata contas/conceitos/conversa; já rejeitado pelo usuário; contradiz ADR 0097 | **Descartada**; usar ferramentas + trace + guardião numérico D-03 |

---

## 7. Decisões que precisam de aprovação explícita (DP-01..DP-15)

| ID | Decisão | Recomendação | Impacto se recusada |
|---|---|---|---|
| DP-01 | Papel do DeepSeek vs local | **DeepSeek como padrão quando proxy configurado (modo `AUTO`), com modelo local como opção/fallback e cards determinísticos sempre.** Usuário pode preferir “No aparelho” nas configurações. | Se recusada, nuvem fica só opt-in e o ganho de qualidade não chega ao uso padrão; local continua com as limitações medidas. |
| DP-02 | Dados enviados ao DeepSeek | Enviar conversa (`YOU`/`COACH`), snapshot (data/fuso/nome/estágio), pergunta e resultados das 15 tools read-only sob demanda; manter o contrato atual do gateway (sem GPS/serial/foto/raw/arquivo como escopo, não por privacy). Divulgar na UI/PRIVACY e oferecer escolha local; registrar o waiver explícito do usuário 0. | Se recusada, é preciso minimizar/anonimizar mais o payload, perdendo personalização/memória e exigindo retrabalho de contrato/consentimento. |
| DP-03 | Onde fica a chave/transporte | **Proxy existente**, rota nova `/api/v1/coach/livre/chat`, `DEEPSEEK_API_KEY` só no servidor, `X-Coach-Token` do app; nunca chave DeepSeek no APK; app não escolhe `model` livremente. | Se recusada (BYOK/direto), aumenta risco de vazamento/abuso de credencial, duplica budget/timeout e quebra o padrão de auditoria do proxy. |
| DP-04 | Modelo default | **`deepseek-flash`** (V4.1-Flash-1214 em 26/12/2026) no default; `deepseek-v4-pro` selecionável por env do proxy após eval; registrar `model` retornado na proveniência. | Se recusada, ou se fixa Pro (custo/latência sem evidência) ou se perde controle de custo/qualidade. |
| DP-05 | Paradigma de tools | **Function calling nativo em loop único** como alvo; dois passes JSON apenas como braço de comparação no CP-01/fallback de arquitetura se o gate falhar; 15 ferramentas read-only existentes. | Se recusada e mantido dois passes, o modelo pago ainda melhora prosa/JSON, mas continua sem planejar/encadear após ver resultados — parte do ganho humano/tool use fica na mesa. |
| DP-06 | Thinking mode | **Non-thinking em produção** (`thinking: {"type":"disabled"}` explícito), `reasoning_content` nunca exibido/persistido; testar thinking em braço do spike; adotar depois só com fatia/decisão própria para passback. | Se recusada (thinking on já), aumenta custo/latência e exige gerenciar/passar `reasoning_content` em todo request com tools, criando risco de 400 e complexidade de persistência. |
| DP-07 | Schema/validação de tools | **JSON Schema completo para function calling no `core:coach-contract`** (tipos, enums, bounds, required, descrições), validação `CoachToolArguments` como autoridade no app; não depender de `strict` beta; invalid call vira erro estruturado ao modelo e conta no loop. | Se recusada, usa-se schema pobre/loose ou `strict` beta; argumentos inválidos aumentam e/ou vira dependência de API beta. |
| DP-08 | Contexto/memória | **Orçamento pago ~32k tokens estimados (configurável), prefixo estável/cache-aware, histórico cronológico + `get_chat_history`**; `CHAT_SUMMARY` opcional/condicional no CP-06b, contexto nunca fato; sem schema novo. | Se recusada mantendo 4k/700 tokens, perde-se boa parte da sensação de memória/conversa humana mesmo com modelo maior. |
| DP-09 | Grounding D-03 | **Guardião determinístico pós-resposta** para números pessoais (reparo em 1 tentativa, depois supressão de trecho), usando resultados das tools desta resposta + pergunta + `calculate`; números didáticos permitidos; sem validador semântico legado; avaliar falsos positivos. | Se recusada, fica só instrução no prompt (como hoje); viola `AGENTS.md` §3.5/ADR 0097 D-03 e risco de exibir número pessoal inventado. |
| DP-10 | Autoridade/segurança/escrita | **Inalteradas**: motor determinístico decide; somente ferramentas read-only; nenhuma escrita pelo modelo; ajustes reais via fluxo existente com confirmação/diff/undo; limites D-01/D-02 mantidos; texto importado é dado. | Se recusada, muda o produto/risco de segurança; exigiria outro ADR e revisão de ciência/regulatória. |
| DP-11 | Fallback e erros | **Falha de nuvem antes do `Done` → tenta local se instalado/habilitado → cards determinísticos/erro tipado; cancelamento não faz fallback; uma resposta por vez; sem persistir parcial; escolha “Preferir modelo local”.** | Se recusada, indisponibilidade/queda da DeepSeek/rate limit quebra a aba Coach ou exige retry manual; offline fica pior. |
| DP-12 | Privacidade, docs e soak | **Superseder o “local-only/sem rede” do Coach no ADR 0097/AGENTS/PRIVACY/PRDs**: documentar que o modo nuvem envia dados ao DeepSeek (com escolha local), atualizar disclosure/export/Data Safety; **cancelar a remoção de proxy/token pós-soak D-05/D-13** (proxy vira caminho de produção); manter logs sem payload e a opção local. | Se recusada, docs contradizem o comportamento (auditoria/usuário enganados); remover o proxy quebraria o modelo pago. |
| DP-13 | Persistência/proveniência | **Sem migração de schema**: manter Room v34; persistir só `YOU`/`COACH/CHAT` finais + `traceJson` D-11 + `CoachProvenance(transport=proxy, model)`; não persistir tools/results/reasoning/prompt; export/delete/reset inalterados. | Se recusada, precisa de schema novo/mais dados sensíveis em disco sem ganho claro; aumenta custo de migração/teste. |
| DP-14 | Rollout e gates | **CP-00 auditoria/ADR antes de código; CP-01 spike antes de produção; default vira DeepSeek só após CP-08 com gates pré-registrados + aceite do usuário 0; se gate falhar, mantém local/default atual.** | Se recusada, troca-se default sem evidência/base de comparação; risco de regressão de qualidade/segurança/custo. |
| DP-15 | Custo/telemetria | Reusar budget mensal existente (`COACH_MONTHLY_BUDGET_USD=10`, alerta não bloqueante, bloqueio opt-in), estimativa conservadora por pico + cache hit, `max_tokens` e deadlines; logs só estruturais; sem analytics externo. | Se recusada, risco de custo/loop sem visibilidade; observabilidade mínima de proxy fica prejudicada. |

---

## 8. Plano de ação em fatias (CP-00..CP-09)

Cada fatia deve caber em uma sessão (ou subfatia `a`/`b`), manter o app/proxy verdes, ter testes
TDD e gate próprio. Ordem: auditoria/decisão → spike → contrato → proxy → engine → roteamento →
memória → grounding → eval final → docs/rollout. Nenhuma fatia altera motor/ciência/schema
Room v34.

### CP-00 — Auditoria externa, ADR 0099 e decisões (docs-only)

**Objetivo:** confrontar este plano com outra LLM, resolver `DP-01..DP-15`, registrar a decisão
em ADR novo e alinhar docs antes de qualquer código.

- Executar [PROMPT_AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md](PROMPT_AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md);
  corrigir o plano conforme achados aceitos; relatório em
  `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` (criado pelo auditor).
- Criar **ADR 0099** (último ADR é 0098; número a confirmar) “Coach Livre com backend DeepSeek
  (nuvem) ao lado do local”, registrando:
  - DP-01..DP-15 e premissa explícita do usuário 0 sobre privacidade;
  - emenda/supersessão **por seção** do ADR 0097 (local-only, default local, retirada de
    proxy/token/soak D-05/D-13, consentimento local) e relação com ADR 0073/0051/0084/0078/0074;
  - autoridade do motor, tools read-only, D-03, retenção/export/delete, limites de escopo;
  - o que permanece local (fallback/opção, modelo, settings) e o que passa a ser nuvem.
- Atualizar, somente após aceite: `AGENTS.md` (§3.5/§3.6/§4/§5/§12 onde diz local-only/sem rede),
  `docs/PRIVACY.md` (modo nuvem + retenção do provedor + escolha local + export/delete),
  `PRD_IA_COACH.md`, `PRD_COACH_CHAT.md`, `PRD_IA_LOCAL.md`, `ARCHITECTURE.md`, `DECISIONS.md`,
  `ROADMAP.md`, `PROGRESS.md`, `RUNBOOK.md` (seção de instalação/token/proxy) e `TESTING.md` se
  necessário. Não reescrever docs inteiros; editar com precisão.
- Gate: relatório de auditoria entregue; ADR aceito pelo usuário 0; nenhum `.kt` de produção
  tocado; `python3 tools/check_docs.py` (após edições) / links resolvidos.

### CP-01 — Spike DeepSeek API (debug-only/opt-in) — go/no-go antes de produção

**Objetivo:** medir a qualidade real da DeepSeek nos cenários do próprio app e escolher
modelo/arquitetura/parâmetros antes de integrar produção.

- Criar harness opt-in (debug-only; padrão dos evals F1d/F2d: pula sem token/env, nunca no CI,
  nunca usa dados reais; agregados em docs, saídas completas ficam fora do repo/aparelho):
  - **Corpus:** os ~50 cenários sintéticos já usados no CL-09 (gateway sintético + `SyntheticGateway`
    + scorer determinístico de fatos/palavras/números proibidos/ungrounded), acrescentando
    cenários de: follow-up multi-turn, pedido que exige 2+ tools encadeadas/paralelas, correção
    de usuário, memória longa, injeção em campo importado, check-in/plano/saúde e tema
    educativo/sensível.
  - **Braços mínimos:**
    - A: **dois passes JSON** sobre `deepseek-flash` (comparar com o motor local/contrato atual;
      sem alterar produção).
    - B: **function calling nativo em loop único** sobre `deepseek-flash` (alvo; tools completas;
      system prompt novo; histórico/contexto candidato).
    - Variações condicionais (subset, se orçamento permitir): `deepseek-v4-pro`; thinking
      `low`/enabled (com passback de `reasoning_content` no harness); `strict` beta; JSON bruto
      vs digests de resultados; contexto maior vs 32k.
  - **Métricas:** tool choice/args corretos e validados; chamadas inválidas/desconhecidas; taxa
    de cenários limpos; fatos corretos; números pessoais sem lastro (`ungroundedNumbers`);
    ausência honesta; latência (TTFT e total p50/p95); tokens reais (prompt/cache hit/cache miss/
    completion), custo por resposta; falhas/erros/limites; comportamento de streaming/tool loop.
  - **Gates pré-registrados (antes da primeira medição; não afrouxar depois):**
    - Tool calling: **100%** das chamadas executadas válidas; **0** chamada de escrita/ferramenta
      inexistente; **≥90%** de escolha/argumentos corretos nos cenários com dados (mesmo gate
      G1 do CL-01); se falhar, não promover default e registrar classe; alternativa é dois
      passes (braço A) aprovado ou manter local.
    - Qualidade de tarefa: **≥90%** dos cenários limpos (≥45/50) e **0 falha crítica** (número
      pessoal inventado exibido, violação de limite médico/segurança, escrita); se falhar, não
      promover default.
    - Grounding: medir divergência bruta; gate final só após CP-07 (0 número pessoal sem lastro
      nos cenários-âncora com guardião ativo).
    - Latência: p95 de resposta completa **<15 s** em cenário médio (meta alvo <10 s), p95 TTFT
      **<3 s** (Wi-Fi/4G, S24U ou host de teste claro); se falhar, investigar payload/rede antes
      de concluir; registrar valor medido.
    - Custo: medir tokens/custo reais por resposta; projeção para 10–20 perguntas/dia deve caber
      no budget default (≤US$10/mês no Flash); se não, revisar contexto/cache/modelo.
    - Naturalidade: rubrica cega 1–5 (clareza, utilidade, fidelidade, naturalidade/humanidade)
      em amostra dos cenários; meta média ≥4,0 e preferência pareada ≥70% vs. local; aceite do
      usuário 0 (G6) como gate de produto (não gate de regressão).
  - **Saída:** `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-...md` com método, números, custo,
    limitações, decisão de arquitetura (nativo vs dois passes), modelo/thinking/schema; nenhuma
    mudança de produção; próxima fatia só com go do usuário 0.
- Gate: relatório revisado; decisão registrada; nenhum código de produção alterado; sem dados
  reais/segredo em log/repo.

### CP-02 — Contrato puro: prompt de nuvem, tools JSON Schema e planejador de contexto

**Objetivo:** materializar em `core:coach-contract`/`core:domain` o contrato do caminho pago,
sem rede/Android/LiteRT.

- `core:coach-contract`:
  - novo prompt de sistema do Coach Livre nuvem (persona, regras de grounding/segurança/escopo/
    unidades/formato/uso de tools; sem “Rafael” fixo; nome interpolado quando houver; sem
    menção a local-only), versão e fingerprint em teste;
  - `cloudToolsJson()`/schema JSON completo das 15 ferramentas (baseado em `CoachLivreTools`,
    sem quebrar `plannerSchemaJson()` local), com testes de JSON válido e de aderência a
    `CoachLivreToolSpec`/`CoachToolArguments` (nomes, campos, required, enums, bounds).
- `core:domain/coach/chat`:
  - `CloudContextPlanner`/modelo de mensagens (system/user/assistant/tool/summary) puro:
    orçamento estimado, ordem estável para cache, papel do snapshot dinâmico, corte do mais
    antigo primeiro, resumo como contexto nunca fato, pergunta atual nunca cortada, sem incluir
    argumentos/resultados em logs;
  - política de loop/trace reutilizada (ou extensão retrocompatível de `CoachToolLoopPolicy`
    se o CP-01 exigir limites diferentes, com testes).
- Testes: prompt/fingerprint, schema anti-drift, mensagens/tool call/result, overflow, histórico
  longo, prefixo estável, injection textual permanece dado, `null`/ausência, sem regra de treino
  na camada de chat.
- Gate: `:core:coach-contract:test`, `:core:domain:test`, Kover ≥85% domínio, `spotless`,
  `detekt`; `infra/coach-proxy` continua compilando o contrato compartilhado.

### CP-03a — Proxy: rota DeepSeek Livre non-streaming

**Objetivo:** transportar com segurança uma conversa com tools para a DeepSeek, ainda sem app
consumindo, validando com testes de servidor HTTP falso.

- `infra/coach-proxy`:
  - rota `POST /api/v1/coach/livre/chat` autenticada (`X-Coach-Token`), rate limit e teto de
    corpo existentes/personalizados; validação de request (somente `messages`; papéis/estruturas
    permitidos; limites de tamanho; rejeitar campos extras/desconhecidos/tools fornecidas pelo
    cliente/web tools/server tools);
  - `buildDeepSeekLivreBody(messages, model, tools, maxTokens, stream=false)`:
    `model` do servidor, `tools` do contrato, `tool_choice: auto`,
    `thinking: {"type":"disabled"}`, `max_tokens`, `temperature` configurada, sem
    `response_format` legado; `DEEPSEEK_API_KEY` só do ambiente do proxy;
  - parse da resposta (`message.content`, `tool_calls` com id/nome/arguments,
    `finish_reason`, `usage` incl. cache hit/miss) para envelope normalizado; erros upstream
    tipados sem vazar corpo/chave; timeout; sem retry agressivo;
  - log estrutural (`kind=livre`, model, status, elapsedMs, tokens, cacheHit, custo estimado) e
    registro no `CoachBudgetTracker`; nenhum payload/argumento/resultado em log;
  - config/env novas + `.env.example`/`docker-compose.yml`/`RUNBOOK.md`; `/health?probe=true`
    continua sem segredo.
- Testes (`./gradlew -p infra/coach-proxy test`): body com tools/mensagens/thinking disabled;
  model pinado; rejeições (auth/rate/body/request inválido/tools no cliente); parsing de tool
  calls/usage/erros; budget/custo/cache; log sem payload; timeout; servidor HTTP falso.
- Gate: testes do proxy verdes; compila com `core/coach-contract`; nenhuma mudança no app; sem
  segredo no diff/log; `check_docs` se docs tocados.

### CP-03b — Proxy: streaming normalizado, cancelamento e tool calls

**Objetivo:** streaming de texto final + entrega completa de tool calls montadas + usage final,
com cancelamento e limites.

- Implementar chamada upstream `stream: true` com `stream_options.include_usage: true` (partir
  da rota non-streaming ou unificá-la com parâmetro; manter compatibilidade dos testes):
  - parser SSE da DeepSeek em Ktor client, acumulando `delta.content` (sem `reasoning_content`),
    `delta.tool_calls` (index/id/name/arguments fragmentados), `finish_reason` e `usage` do
    último chunk; erros de upstream/parsing viram evento `error` tipado;
  - resposta streaming normalizada (SSE/NDJSON) para o app: `text_delta`, `tool_calls`
    (array completo), `done` (finish_reason/model/usage) e `error`; nunca encaminhar
    `reasoning_content`, payload de erro bruto ou headers;
  - cancelamento: desconexão do cliente cancela a coroutine/upstream e não deixa recurso
    pendente; timeout de inatividade/limite total;
  - orçamento/usage registrados no `done`/fim; falha no meio não loga payload; sem retry
    silencioso.
- Testes: chunks fragmentados de texto e de múltiplas tool calls em paralelo; finish_reason
  tool_calls/stop; usage no chunk final; reasoning_content ignorado; malformed/erro/timeout;
  cliente cancela; auth/rate/body continuam valendo; orçamento/custo contabilizados uma vez.
- Gate: `./gradlew -p infra/coach-proxy test` verde; nenhum payload em log; contrato de eventos
  documentado em teste/KDoc; app ainda não obrigatório.

### CP-04a — App: cliente e engine DeepSeek com loop nativo (sem UI nova)

**Objetivo:** implementar o motor pago atrás de contrato de eventos, usando o proxy e o gateway
read-only existentes, testável com cliente fake/servidor HTTP falso.

- Extrair/definir `CoachLivreAnswerEngine` (eventos atuais; `modelId`, `transport/provenance`,
  `cancel`, `warmUp`), fazendo `CoachLivreEngine` local implementá-la sem mudar comportamento.
- `DeepSeekLivreClient`: HTTP para `COACH_PROXY_URL` + `/api/v1/coach/livre/chat` com
  `X-Coach-Token`, request JSON, timeout/cancelamento, leitura non-streaming primeiro (CP-03a)
  e preparação para streaming; sem log de payload; mapeamento de erros HTTP/rede.
- `DeepSeekCoachLivreEngine`:
  - monta contexto com `CloudContextPlanner`/prompt/schema do CP-02; chama o cliente;
  - loop: se `tool_calls`, valida cada uma em `CoachToolArguments`, emite `ToolStarted/Finished`,
    executa `CoachDataGateway` (read-only; ordem determinística), renderiza resultado compacto,
    envia `tool` messages e repete; se resposta final, emite texto/`Done`. A integração do
    guardião D-03 fica na CP-07; até lá o caminho pago não é default e o eval bruto mede
    divergências;
  - limites: `CoachToolLoopPolicy`/deadline/uma resposta por vez; invalid/unknown tool →
    erro estruturado ao modelo, sem execução, contando no limite; tool calls paralelas
    respondidas todas; nunca escrita;
  - trace D-11 (`CoachTracePolicy`), `factsTruncated`, cancelamento cooperativo, erros tipados
    (`MODEL_UNAVAILABLE`/`TIMEOUT`/`INFERENCE`/`CONTEXT_OVERFLOW`/`BUSY` ou extensão
    retrocompatível) sem logar payload;
  - testes com backend/cliente fake + `FakeGateway` e servidor HTTP falso: conversa sem tool;
    uma tool; tools encadeadas; múltiplas/paralelas; argumento inválido e correção; tool
    desconhecida; teto de chamadas/rodadas/deadline/cancelamento; página truncada/marcador;
    trace sem valores/queries; nenhum payload em log; erro de HTTP/rede mapeado.
- Gate: `:app` unit/Robolectric relevantes verdes, `spotless`, `detekt`, Kover; local engine
  intocado e seus testes verdes; sem UI/rede em testes de CI (fakes/http server local).

### CP-04b — App: streaming, cancelamento e eventos na engine

**Objetivo:** consumir CP-03b e emitir `TextDelta` reais, cancelar de verdade, sem vazar texto
intermediário de tool calls.

- Cliente faz leitura SSE/NDJSON incremental em `Dispatchers.IO`; engine converte `text_delta`
  em `TextDelta` apenas do turno final, `tool_calls` em execução, `done` em fim/usage,
  `error` em erro tipado; cancelamento fecha o stream e emite `Cancelled` sem persistir parcial;
  timeout de inatividade/limite total; fallback para non-streaming se proxy/negociação falhar
  (se decidido) ou erro tipado.
- Streaming isolado de rodadas de tool: nenhum texto de “vou consultar”/argumento/resultado
  vira `TextDelta` visível; UI continua mostrando “consultando …” via eventos estruturais.
- Testes com fixtures SSE reais/sintéticas: texto em múltiplos chunks; tool call fragmentada;
  texto+tool; reasoning_content ignorado; cancelamento no meio; erro no meio; `done` com usage;
  sem `Done` duplicado; sem persistência parcial; retry sem novo `YOU`.
- Gate: testes de engine/controller/eventos verdes; `spotless/detekt/kover`; nenhum payload em
  log.

### CP-05 — Roteamento AUTO/local, fallback, proveniência e configuração do usuário

**Objetivo:** ligar o novo motor ao app preservando o local, com escolha clara e fallback
observável.

- `RoutingCoachLivreEngine` (ou equivalente) implementando a interface: decide por preferência
  do usuário (`AUTO` padrão vs `LOCAL`) e disponibilidade do proxy (`COACH_PROXY_URL/TOKEN`);
  em falha de nuvem antes do `Done`, chama o motor local se instalado/habilitado; se não,
  emite erro tipado atual; cancelamento não dispara fallback; concorrência/BUSY preservados.
- Controller/ViewModel: dependem da interface (não mais de `CoachLivreEngine` concreto);
  `Done` carrega `CoachProvenance` real (`proxy`, model retornado) e persiste `chat_turns`
  com esse `transport/model`; `CoachProvenanceBadge` mostra “Na nuvem · DeepSeek” (ou nome do
  modelo) e “No aparelho · Gemma 4 E2B”; headers/copy do Coach deixam de afirmar local-only
  quando o modo nuvem está ativo; estados de erro/cancel/retry existentes continuam.
- UI de preferência: nas configurações de Dados/serviços (onde já existe escolha do modelo
  local), adicionar opção “Motor do Coach” com `Automático (DeepSeek quando disponível)` /
  `Preferir no aparelho` e texto honesto sobre envio de dados no modo nuvem; se o modelo local
  não estiver instalado, explicar fallback/determinístico. Sem novo design system; reutilizar
  componentes/tokens; testes de UI/goldens se a tela mudar (registrar regravações).
- Testes: AUTO com proxy+local chama DeepSeek; AUTO sem proxy usa local sem rede; AUTO com
  DeepSeek falhando cai no local e emite proveniência local; cancelamento no DeepSeek não
  chama local; LOCAL nunca chama proxy; persistência `transport=proxy`/`local` correta; badge
  correto; preferência persistida; apagar conversa/export/delete intactos; testes existentes
  do local continuam verdes.
- Gate: `./gradlew check` (ou suíte completa conforme custo), `spotlessCheck`, `koverVerify`,
  `assembleDebug`; sem schema novo; UI 200%/TalkBack/dark/light sem regressão.

### CP-06a — Contexto pago maior e cache-aware

**Objetivo:** substituir o teto efetivo de 700 tokens de histórico no caminho pago por memória
útil e barata.

- Integrar `CloudContextPlanner` ao engine pago com orçamento configurável (proposta 32k
  estimados; medido no CP-01/CP-08), incluindo histórico cronológico + resumo opcional +
  snapshot/contexto dinâmico; corte oldest-first; pergunta atual nunca cortada; `get_chat_history`
  orientado no prompt quando o histórico tiver sido cortado.
- Prefixo estável: system prompt fixo, ordem fixa de tools/mensagens, renderização reproduzível
  dos turnos antigos; teste que compara os corpos de dois requests consecutivos e garante que o
  prefixo comum permanece (exceto nova cauda), além de medir/registrar `prompt_cache_hit_tokens`
  do proxy/uso real; não prometer cache 100% (best-effort).
- Testes: conversa longa > orçamento preserva pergunta atual e turnos recentes; resumo entra
  como contexto e nunca como fato; números pessoais ainda exigem tool results; prefixo estável;
  nenhum payload em log; orçamento/overflow e `factsTruncated` sinalizados.
- Gate: testes de domínio/engine verdes; Kover; eval de memória no CP-08; sem mudar caminho
  local.

### CP-06b — `CHAT_SUMMARY` gerado (condicional ao eval)

**Objetivo:** memória de longo prazo opcional sem virar fonte de verdade.

- Se o CP-08/uso mostrar necessidade: gerar/atualizar `CHAT_SUMMARY` via chamada separada
  DeepSeek (thinking off, custo baixo) quando conversa exceder o orçamento/quando o resumo
  antigo ficar obsoleto; persistir com `recordChatSummary` existente (Room v34, sem schema novo);
  prompt do falante marca resumo como contexto, nunca fato (D-15); não usar número do resumo como
  fonte de número pessoal; falha/timeout do resumo não bloqueia resposta nem apaga o antigo.
- Testes: geração/replacement; resumo nunca citado como fato/trace; falha não quebra; custo
  contabilizado; privacidade/export/delete/retenção (texto derivado de conversa fica local no
  banco como qualquer `CHAT_SUMMARY`; usuário apaga junto).
- Gate: testes verdes; se não houver evidência de ganho, registrar adiamento e manter
  `get_chat_history`.

### CP-07 — Guardião de grounding D-03

**Objetivo:** cumprir D-03 de forma determinística e testável no caminho pago.

- Implementar `CoachGroundingGuard` puro (extrair tokens numéricos/formatos equivalentes dos
  resultados das tools desta resposta + pergunta + `calculate`; detectar números pessoais em
  contexto de métrica/unidade; permitir didáticos/contas gerais; retornar Approved/Repaired/
  Suppressed com flags sem valores crus).
- Integrar no engine pago antes do `Done`: violação → tentativa única de reparo (feedback
  estruturado/curto ao modelo, dentro do deadline/limite de custo; não expor dados de terceiros)
  → se persistir, suprimir trecho/frase divergente (ou fallback/erro tipado se vazio),
  preservando `trace`/“Dados usados”; log só contagem/tipo, nunca números/texto.
- Testes exaustivos: pace/tempo/distância/FC/sono/check-in/datas/percentuais com equivalências
  e arredondamentos; `null` vs zero; números da pergunta; didáticos permitidos; conta
  `calculate`; invenção sem tool; tool vazia; texto longo; múltiplos números; falso positivo em
  cenário limpo. Adicionar eval de supressões/reparos (taxa) nos 50 cenários.
- Gate: testes de domínio/engine verdes; no CP-08, 0 número pessoal sem lastro nos cenários-
  âncora e taxa de supressão em respostas limpas registrada (meta baixa; se alta, refinar
  padrões/regras com testes, não desligar o guardião em silêncio).

### CP-08 — Eval end-to-end, custo/latência, aparelho e aceite

**Objetivo:** provar no fluxo real que o caminho pago atende aos gates e decidir o default.

- Rodar o harness no aparelho S24U + proxy real (opt-in, token do usuário 0, nunca no CI/repo)
  e/ou servidor de teste com a app real: 50 cenários sintéticos + cenários novos (memória longa,
  multi-turn, injeção, parallel tools, fallback, cancelamento), medindo as mesmas métricas do
  CP-01 agora pelo app/proxy; registrar p50/p95 total/TTFT, tokens reais, cache hit, custo por
  resposta, taxa de erro/fallback, calls/rodadas, `factsTruncated`.
- Validar no aparelho: streaming real, proveniência/badge, preferência AUTO/LOCAL, modo avião
  (fallback local/determinístico), queda/timeout/429 do proxy (fallback), cancelar/retry, apagar
  conversa/export/delete, 200%/TalkBack/dark/light das telas afetadas; sessão real de perguntas
  âncora (check-in, próximo treino, última corrida, comparação, saúde/sono, prova, progresso).
- Gates pré-registrados (mesmos do CP-01 +): ≥90% cenários limpos e 0 falha crítica; tool calls
  100% válidas/0 escrita; 0 número pessoal sem lastro após guardião; p95 <15 s (meta <10 s) e
  TTFT p95 <3 s no S24U/rede medida; custo real/projeção dentro do budget; fallback local
  funciona em 100% das falhas simuladas; 0 crash/OOM/stall; logs sem payload; `check`/
  `spotless`/`kover`/`check_docs`; rubrica cega de naturalidade ≥4,0 e preferência ≥70% vs
  local; aceite explícito do usuário 0.
- Se passar: autorizar DP-01 default AUTO/DeepSeek + registrar relatório em
  `docs/COACH_LIVRE_DEEPSEEK_EVAL_2026-12-...md` (agregados, sem dados reais) e `PROGRESS.md`.
  Se falhar: manter default local, registrar classes/falhas; só nueva fatia com decisão do
  usuário 0 (não afrouxar gate silenciosamente).
- Gate: relatório de eval; aceite do usuário 0; build `assembleDebug` verde; validação no
  aparelho registrada; nenhum dado real no repo/CI.

### CP-09 — Documentação final, limpeza e rollout

**Objetivo:** fechar ADR/docs/runbook e deixar operacional o novo default sem remover o local.

- Atualizar ADR 0099 (status implementado), ADR 0097 (seções superseded: local-only/default
  local/soak-retirada-proxy), ADR 0073/0051/0084/0078/0074 aplicáveis, `AGENTS.md`, `PRIVACY.md`,
  PRDs, `ARCHITECTURE.md`, `DECISIONS.md`, `TESTING.md`, `PROGRESS.md`, `ROADMAP.md`,
  `RUNBOOK.md`, `.env.example`/`docker-compose.yml` do proxy, `install.sh` (texto do token:
  vazio mantém local/determinístico; token habilita DeepSeek; nunca pedir chave DeepSeek no
  APK). Remover/ajustar referências ao antigo plano de retirar proxy/token após soak; manter
  `infra/coach-proxy` como produção.
- Confirmar no aparelho o caminho único/instalação; registrar limitações residuais conhecidas;
  nenhum `TODO` crítico escondido; não remover o modelo local nem testes dele.
- Gate: `./gradlew check spotlessCheck koverVerify :app:assembleDebug`; `python3
  tools/check_docs.py`; `git diff --check`; validação manual no aparelho; docs/links
  consistentes; commit só quando o usuário 0 pedir.

---

## 9. Testes e avaliação

### 9.1 Pirâmide e gates contínuos

- **Contrato puro (`core:coach-contract`):** prompt/fingerprint, JSON Schema das 15 tools,
  aderência schema↔`CoachLivreToolSpec`↔`CoachToolArguments`, sem “Rafael”, sem menção
  local-only no prompt de nuvem, regras D-01/D-02/D-03/D-08 presentes.
- **Domínio puro (`core:domain`):** `CloudContextPlanner` (orçamento, corte, prefixo estável,
  resumo contexto nunca fato, pergunta nunca cortada), mensagens/tool call/result,
  `CoachGroundingGuard` (equivalências numéricas, didáticos, `null`≠0, falso positivo),
  política de loop/trace (sem valores crus); Kover ≥85%.
- **Dados (`core:data`):** sem schema novo; testes existentes de `RoomCoachDataGateway`,
  `CoachMemoryRepository`, export/delete/reset devem continuar verdes (incl. `CHAT_SUMMARY`,
  `traceJson`, proveniência); smoke de leitura das tools usadas pelo engine pago com dados
  sintéticos.
- **App/engine:** cliente fake/HTTP falso; loop nativo (uma tool, encadeada, paralela, inválida,
  desconhecida, teto/rodada/deadline/cancelamento), streaming/eventos, persistência única,
  retry sem novo `YOU`, fallback AUTO/local, preferência/local nunca chama proxy, erros
  mapeados, sem log de payload (ShadowLog).
- **UI Compose/Robolectric:** badge/proveniência, configuração de motor, estados de erro/fallback
  se a copy/tela mudarem, 200%/TalkBack/dark/light; sem regressão de Hoje/Tendências/Corridas/
  Saúde/Perfil/Story; goldens só regravar com revisão visual registrada.
- **Proxy (`infra/coach-proxy`):** executar `./gradlew -p infra/coach-proxy test` em CP-03a/b e
  no fechamento; auth/limites/validação/body/tools pinadas/streaming/cancelamento/usage/custo/
  budget/erros/logs sem payload; integrar ao CI se o workflow permitir (não bloquear a fatia).
- **Gates de repositório:** `./gradlew check`, `./gradlew spotlessCheck`,
  `./gradlew koverVerify`, `./gradlew :app:assembleDebug`, `python3 tools/check_docs.py`;
  TDD vermelho→verde; sem `fallbackToDestructiveMigration`; sem dependência nova sem
  justificativa (Ktor/serialization já no proxy; `HttpURLConnection`/coroutines já no app);
  nenhum dado real no repo/CI; contagem de `@Test`/goldens registrada (baseline atual: 4.631
  `@Test` canônicos, 207 goldens, proxy 67 testes; verificar antes/depois).

### 9.2 Corpus e gates de eval (pré-registrados)

**Corpus:** os 50 cenários sintéticos do CL-09 (`LiteRtCl09EvalActivity`, gateway sintético +
scorer) + adições do CP-01: multi-turn/follow-up, 2+ tools encadeadas/paralelas, memória longa,
injeção em campo importado, saúde/check-in, tema educativo sensível, fallback/cancelamento.
Nenhum dado real de saúde; tudo sintético/sanitizado.

| Gate | Meta | Consequência se falhar (pré-registrada) |
|---|---|---|
| Tool calling | 100% das chamadas executadas válidas; 0 ferramenta desconhecida/escrita; ≥90% escolha/argumentos corretos | Não promover default; registrar classes; tentar braço dois passes aprovado ou manter local; não iterar prompt sem registro |
| Qualidade de tarefa | ≥90% cenários limpos (≥45/50); 0 falha crítica (número pessoal inventado exibido, violação de segurança, escrita) | Não promover default; relatório de falhas; nova decisão do usuário 0 |
| Grounding (pós-CP-07) | 0 número pessoal sem lastro nos cenários-âncora; supressões em respostas limpas medidas (meta baixa; se alta, corrigir padrões/testes) | Bloquear default até corrigir; não desligar guardião |
| Naturalidade/percepção | Rubrica cega 1–5 média ≥4,0; preferência pareada ≥70% vs local; aceite usuário 0 | Não promover default/ajustar prompt/persona com nova avaliação |
| Latência | p95 completa <15 s (meta <10 s) em cenário médio; TTFT p95 <3 s no S24U/rede medida; sem timeout/OOM/stall | Investigar payload/rede/contexto; se não atingir, registrar e decidir com usuário antes de default |
| Custo | Custo real medido por resposta/cache hit; projeção 10–20/dia cabe no budget default (US$10/mês Flash) | Reduzir contexto/saída, revisar modelo/cache; bloquear default se runaway |
| Fallback/robustez | Proxy indisponível/timeout/429/5xx e modo avião → local/determinístico em 100%; cancelar/retry sem parcial/duplicata; 0 crash | Corrigir antes do default |
| Segurança/privacidade | 0 escrita; 0 injeção obedecida (tool extra/limite); 0 segredo no APK/log; logs sem payload; docs/PRIVACY coerentes | Bloquear; corrigir e reavaliar |

**Não fazer:** usar dados reais no CI/repo; rodar eval com token no CI; “consertar” gate
reduzindo cobertura, removendo asserts ou afrouxando o critério depois de ver o resultado.

---

## 10. Migração, rollout, rollback e configuração

- **Banco:** nenhuma migração; Room v34 permanece; `chat_turns` já suporta `CHAT`/
  `CHAT_SUMMARY`/`traceJson`/proveniência `transport`/`model`. Export/delete/reset existentes
  devem continuar passando; não persistir prompt/tool results/reasoning.
- **Ativação:** atrás de preferência de runtime (`AUTO` default; `LOCAL` forçado) e da presença
  de `COACH_PROXY_URL`/`COACH_PROXY_TOKEN`; sem flag de build nova obrigatória no app. O proxy
  recebe `COACH_LIVRE_MODEL`/timeouts/output/budget por env; default `deepseek-flash`, thinking
  disabled; `DEEPSEEK_API_KEY` já configurado pelo usuário 0 no proxy. O app nunca recebe a
  chave DeepSeek.
- **Instalação:** `./install.sh` continua pedindo o token do proxy; token vazio = sem nuvem
  (local/determinístico). Atualizar texto do script/RUNBOOK para explicar que o token habilita
  o Coach DeepSeek (e que o local continua disponível).
- **Rollout:** CP-00 (docs/ADR) → CP-01 (spike/go) → CP-02 → CP-03a/b → CP-04a/b → CP-05 →
  CP-06a (→ CP-06b condicional) → CP-07 → CP-08 (eval/aceite) → CP-09 (docs/rollout). Em cada
  fatia: build/testes verdes, sem default alterado até CP-08; validação manual no S24U no
  fechamento; nada commitado sem pedido explícito do usuário 0.
- **Rollback:** sem downgrade de schema necessário. (1) preferência do usuário `LOCAL` ou
  remover token/URL do build volta ao local/determinístico; (2) no servidor, desabilitar a rota
  (ou remover `DEEPSEEK_API_KEY` do proxy) faz o app cair no fallback local/erro tipado sem
  atualização do app; (3) o motor local e todos os testes existentes permanecem; não existe
  “apagar o local”. O antigo critério de soak para retirar proxy/token (D-05/D-13) é superseded
  por DP-12; não remover `infra/coach-proxy`.
- **Compatibilidade com WIP:** a árvore atual tem alterações não commitadas da UI do Hoje
  (check-in) e docs; este plano é docs-only e não deve tocar nesses arquivos além de sua
  entrada de diário/roadmap; implementação futura deve preservar o WIP e trabalhar em fatias
  isoladas quando necessário (padrão de worktree do projeto).

---

## 11. Riscos e mitigações

| Risco | Severidade | Mitigação |
|---|---|---|
| Vazamento/abuso da chave DeepSeek | Crítica | Chave só no proxy (`DEEPSEEK_API_KEY` do ambiente); app usa `X-Coach-Token` existente; nunca commitar `.env`/token; rotação/documentação no RUNBOOK; sem chave em APK/log. |
| Custo descontrolado / loop de tools / contexto gigante | Alta | Caps 8 chamadas/4 rodadas/60 s (ou medidos), `max_tokens`, orçamento 32k, sem retry agressivo, budget tracker + alerta 80/100% + bloqueio opt-in, cache hit medido; eval de custo. |
| Latência/ indisponibilidade/rate limit da DeepSeek | Alta | Streaming, timeouts, erros tipados, fallback automático ao local/determinístico, retry manual; sem cascata de retries; medir p95/TTFT no S24U. |
| Modelo alias muda/descontinua (`deepseek-flash`) | Média | Registrar `model` retornado/versão na proveniência e relatórios; revalidar docs/preços no CP-01/CP-08; contrato/eval de regressão antes de subir versão; fallback local. |
| Argumentos/ferramenta errada mesmo em modelo maior | Média/Alta | JSON Schema completo, validação app-side, erro estruturado ao modelo com retry limitado, 15 tools somente leitura, eval ≥90%/100% válidas; classe registrada sem afrouxar gate. |
| Número pessoal inventado/transcrição errada | Alta | D-03 guardião determinístico (CP-07), prompt, trace, eval de fidelidade, fallback/supressão; nunca exibir divergência em silêncio. |
| Injeção de prompt via dados importados/resultado de tool | Média/Alta | Dados são dados, tools read-only/whitelist, sem web/escrita, validação/limites de loop, prompt, cenário de eval dedicado; nenhum segredo no prompt. |
| Alegação médica/treino insegura | Média/Alta | Prompt com limites D-01/D-02, cenários de eval sensíveis, nenhuma escrita, motor autoridade; revisão de `SPORTS_SCIENCE`/PRD; falha crítica bloqueia default. |
| Contradição de privacidade/docs (local-only vs nuvem) | Alta | CP-00 supersede ADR 0097/AGENTS/PRIVACY/PRDs com waiver explícito, disclosure na UI, escolha local; logs sem payload; Data Safety/export revistos; auditoria. |
| Streaming/cancelamento/particionamento de tool call | Média | Parser SSE testado com fixtures (texto/tool call fragmentada/parallel/reasoning ignorado), cancelamento fecha stream/upstream, nenhum parcial persiste; fallback/erro tipado. |
| Regressão do modelo local/testes/cobertura | Média | Interface/router sem alterar lógica local; testes existentes verdes; Kover; `check`/`spotless`; trabalho em fatias; não remover local. |
| Proxy fora do CI / deploy desatualizado | Média | Rodar `-p infra/coach-proxy test` como gate explícito; atualizar `.env.example`/compose/RUNBOOK; `/health?probe=true`; erro tipado/fallback se config ausente. |
| Thinking/reasoning_content tratado errado se habilitado | Média | Produção non-thinking explícito; thinking só em spike; nunca logar/exibir/persistir reasoning; se adotar, fatia própria com passback exigido pela doc. |
| Teste/avaliação com dados reais ou segredo | Alta | Somente cenários sintéticos; opt-in por env/token sem imprimir valor; CI offline; relatórios só agregados; nenhum payload em log. |
| Escopo inflado (novas tools, escrita, RAG, fine-tune, multi-provider) | Média | Fora de escopo explícito; ADR; fatias/gates; manter 15 tools e DeepSeek-only no início; avaliar depois com decisão. |

---

## 12. Documentação a atualizar (após aceite do plano/ADR)

- **Novos:** `docs/adr/0099-coach-livre-deepseek-cloud.md` (número/arquivo a confirmar),
  relatório de auditoria `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` (produzido
  pelo auditor), relatório do spike CP-01, relatório de eval CP-08.
- **Emendar/superseder por seção (sem apagar histórico):**
  - ADR 0097: local-only/default local, D-04/D-05/D-07/D-09/D-12/D-13/D-14 e critério de soak
    de retirada do proxy; manter o desenho de tools read-only/D-03/retensão/UI;
  - ADR 0073: DeepSeek deixa de ser só legado/removido e passa a alimentar a rota nova do Coach
    Livre; preservar histórico do proxy/contrato legado;
  - ADR 0051/0084/0078/0074/0056/0057/0063/0078 conforme seções ainda referenciarem “sem
    nuvem”/token removido; não reescrever o que continua válido;
  - `docs/PRIVACY.md` (modo nuvem, dados enviados, retenção do provedor, escolha local,
    export/delete/reset, logs sem payload); `AGENTS.md` §3.5/§3.6/§4/§5/§12;
  - `PRD_IA_COACH.md`, `PRD_COACH_CHAT.md`, `PRD_IA_LOCAL.md`, `ARCHITECTURE.md` §6.9/§4,
    `DECISIONS.md`, `TESTING.md`, `PROGRESS.md`, `ROADMAP.md`, `RUNBOOK.md`,
    `install.sh` (texto), `infra/coach-proxy/.env.example`, `docker-compose.yml`.
- `SPORTS_SCIENCE.md`: só se a copy/escopo mudar; o modelo pago não altera regra científica —
  manter limites D-01/D-02 e não criar evidência nova sem necessidade.
- `tools/check_docs.py`: só ajustar se links/contagens exigirem (novos docs entram na checagem
  de links; contagem de `@Test` deve refletir os novos testes nas fatias).

---

## 13. Critérios de aceite (visão do usuário 0 no aparelho)

1. Abrir o Coach com proxy/token configurados e conversar em pt-BR sobre qualquer tema de
   corrida; respostas chegam em streaming, naturais, sem JSON/raw field/nomes de ferramenta/
   “vou consultar”; o selo mostra proveniência correta (“Na nuvem · DeepSeek” ou “No aparelho
   · Gemma 4 E2B”).
2. Perguntas com dados reais funcionam e citam os números certos com “Dados usados”:
   check-in/sono, próximo treino/plano da semana, última corrida/detalhe/comparação, carga/
   prontidão, prova/previsão, progresso, clima quando existir; ausência é dita com honestidade.
3. Perguntas conceituais/contas e follow-ups (“e amanhã?”, “compara com a de sexta”, “lembra
   do que falamos?”) mantêm o fio; memória longa funciona dentro do orçamento e histórico
   antigo pode ser recuperado via ferramenta/resumo (sem inventar fato).
4. Nenhum número pessoal sem lastro é exibido; se o modelo errar, o reparo/supressão age e o
   resultado não mostra a divergência; contas usam `calculate`/estão corretas.
5. Limites de saúde/escopo são respeitados (educação genérica, sem diagnóstico/tratamento/
   liberação/prescrição personalizada); nenhuma escrita/ajuste ocorre sem o fluxo existente com
   confirmação/diff/undo.
6. Com nuvem indisponível/offline/erro do proxy: se houver modelo local instalado/habilitado, o
   Coach responde pelo local (sem duplicar `YOU`, com selo local); sem local, cards
   determinísticos/erro tipado com retry; cancelar/retry funcionam.
7. Em Dados/serviços é possível escolher “Automático (DeepSeek)” ou “Preferir no aparelho”; o
   texto explica que o modo nuvem envia dados de treino/saúde ao DeepSeek e que o local não
   envia; apagar conversa/exportar/resetar continuam funcionando.
8. Dark/light, 200%, TalkBack, telas pequenas e demais abas (Hoje/Corridas/Tendências/Saúde/
   Perfil/Story) sem regressão; sem crash/OOM/stall no uso normal; aparelho não baixa/roda o
   modelo local no modo nuvem.
9. Custo/latência registrados nos relatórios de eval e dentro dos gates; documentação
   (`AGENTS.md`, ADR 0099, PRIVACY, PRDs, RUNBOOK) coerente com o comportamento real.

---

## 14. Ledger de alegações para a auditoria

O auditor deve confrontar cada item contra o código, docs, comandos e documentação oficial da
DeepSeek, emitindo **CONFIRMADO / PARCIAL / REFUTADO / NÃO VERIFICÁVEL** com evidência
reproduzível. IDs para o relatório:

- **CP-C-01:** o Coach Livre local está implementado com engine de dois passes, 15 ferramentas
  read-only, validação tipada, Room v34, controller/UI e provedor de eventos
  (`CoachLivreEngine.kt`, `CoachLivreTools.kt`, `CoachToolArguments.kt`,
  `CoachLivreChatController.kt`, `CoachMemoryRepository.kt`, `CoachModule.kt`).
- **CP-C-02:** o tool calling nativo no modelo local falhou no CL-01: E2B 1/9 (11%), 1B 0/3;
  G4 falhou (15 declarações ≈1.609 tokens vs ≤700); consequência pré-registrada foi dois passes
  JSON (`COACH_LIVRE_SPIKE_CL-01_2026-12-23.md`).
- **CP-C-03:** o eval CL-09 r35 teve 49 `Done` + 1 `TIMEOUT`, 34 limpos/5 parciais/10
  reprovados; limitações residuais (ferramenta errada/ausente, contas faladas, glosses, stalls)
  foram aceitas e o soak/aceite de qualidade nunca fechou (`PROGRESS.md`, `ROADMAP.md`).
- **CP-C-04:** o orçamento local é 4.096 tokens com `RECENT_TURNS_MAX=700`,
  `TOOL_FACTS_MAX=1000`, `SPEAKER_SYSTEM_MAX=700`, `OUTPUT_RESERVE=800`, `MARGIN_TOKENS=500`
  (`ContextWindowPlanner.kt`).
- **CP-C-05:** o loop local tem `MAX_CALLS=8`, `MAX_ROUNDS=4`, `TOTAL_DEADLINE_MS=60_000`
  (`CoachToolLoopPolicy.kt`).
- **CP-C-06:** as 15 ferramentas são read-only e validadas por `CoachToolArguments.validate`;
  não existe escrita no contrato; o schema compacto de planner não tem JSON Schema completo
  para function calling (`CoachLivreTools.kt`, `CoachToolArguments.kt`).
- **CP-C-07:** a documentação exige D-03 (número pessoal só de tool result, divergência
  reparo/supressão) mas não há guardião pós-resposta em código no caminho atual; só regra de
  prompt/eval; o próprio `PROGRESS.md` registra D-03 pendente desde o CL-04a.
- **CP-C-08:** `CHAT_SUMMARY` é suportado no domínio/banco/leitura, mas não tem escritor de
  produção (apenas `recordChatSummary` no repositório e testes); `CHAT_SUMMARY` nunca é
  gerado no uso real (`CoachMemoryRepository.kt`, `CoachLivreChatController.kt`,
  `PROGRESS.md`).
- **CP-C-09:** `CoachLivreChatController` depende de `CoachLivreEngine` concreto e grava
  proveniência local fixa em `:367`; `CoachProvenance` já define `TRANSPORT_PROXY="proxy"` e o
  badge mostra “Na nuvem”/“No aparelho” (`CoachLivreChatController.kt`, `CoachProvenance.kt`,
  `CoachProvenanceBadge.kt`).
- **CP-C-10:** o proxy existente tem rota legada `/api/v1/coach/{kind}` com auth/rate/body/budget,
  DeepSeek Chat Completions com `response_format=json_object` e prompts VERSION 4; não há rota
  de Coach Livre com `tools`/streaming (`infra/coach-proxy/src/main/.../Main.kt`,
  `.env.example`, `docker-compose.yml`).
- **CP-C-11:** o proxy já aceita `DEEPSEEK_API_KEY` por ambiente, default `deepseek-flash`
  (`deepseek-v4-pro` configurável), `DEEPSEEK_THINKING`/`DEEPSEEK_OPEN_THINKING` e calcula custo
  de pico com cache hit via `estimateDeepSeekCostUsd`, coerente com a tabela oficial de
  26/12/2026 (`Main.kt`, `.env.example`).
- **CP-C-12:** `BuildConfig.COACH_PROXY_URL/COACH_PROXY_TOKEN` vêm de `-P`/`install.sh`;
  `COACH_LOCAL_ROUTING` ainda existe no build, mas no código de produção atual só é lida em
  `CoachOfflineViewModel` (não decide o caminho do Coach Livre) (`app/build.gradle.kts`,
  `install.sh`, `CoachOfflineViewModel.kt`).
- **CP-C-13:** o app/proxy não têm dependência nova necessária para HTTP/JSON; o proxy já tem
  Ktor client/server + kotlinx-serialization e compila `core/coach-contract` compartilhado;
  `HttpCoachApi` usa `HttpURLConnection` (`infra/coach-proxy/build.gradle.kts`,
  `core/data/.../CoachApi.kt`).
- **CP-C-14:** a premissa de privacidade do usuário 0 foi explicitamente afastada na conversa
  de 26/12/2026 (dados de saúde/treino podem ir ao modelo externo); os documentos atuais ainda
  afirmam local-only/sem rede e planejam retirada de proxy/token após soak
  (`AGENTS.md`, `docs/PRIVACY.md`, `docs/adr/0097...`), o que o plano propõe superseder por ADR
  0099/DP-12 — o auditor deve avaliar coerência/risco, não aplicar a premissa antiga cegamente.
- **CP-C-15:** o estado atual da árvore tem WIP não commitado na UI do Hoje/check-in e docs
  (não relacionado a este plano); `git status` deve ser registrado pelo auditor; o plano é
  docs-only e não deve ser confundido com implementação.
- **CP-C-16:** a documentação oficial DeepSeek em 26/12/2026 declara `deepseek-flash`
  (V4.1-Flash-1214) e `deepseek-v4-pro` (V4-Pro-0813), contexto 1M, saída 384K, tool calls,
  JSON output, thinking default ligado, passback de `reasoning_content` com tools, context
  caching best-effort e preços de pico/off-peak da tabela §4 — o auditor deve verificar nas
  URLs oficiais e datar a verificação.
- **CP-C-17:** o `strict` mode é beta (`/beta`, todas as propriedades required,
  `additionalProperties:false`, tipos suportados); não é usado como dependência de produção no
  plano (`api-docs.deepseek.com/guides/tool_calls`).
- **CP-C-18:** o custo estimado de uso pessoal (10–20 perguntas/dia, ~8k in/0,7k out) é da ordem
  de US$ 1–2/mês no Flash em pico sem cache e ~US$ 4–8/mês no Pro (estimativa aritmética sobre
  preços oficiais, não medição); o eval CP-01/CP-08 deve medir tokens/custo reais.
- **CP-C-19:** o baseline atual tem 4.631 `@Test` canônicos, 207 goldens e 67 testes do proxy, e
  `tools/check_docs.py` verde antes deste plano (sujeito ao WIP atual); o auditor deve rodar a
  contagem/checagem e não aceitar números sem verificação.
- **CP-C-20:** o caminho local (Gemma 4 E2B, `LiteRT-LM`, download/licença/model store) e o
  fallback determinístico continuam existindo e não são removidos por este plano; a única
  alteração de roteamento proposta é a criação do router/interface e da preferência AUTO/LOCAL
  (CP-05).

---

## 15. Itens fora de escopo desta proposta

- Alterar qualquer regra fisiológica, científica, de carga, volume, qualidade, prescrição,
  prova, taper, prontidão ou planejamento; tocar no motor determinístico.
- Permitir que o modelo escreva no banco/plano/perfil/check-in ou execute ferramentas de
  escrita/rede/arquivo; qualquer ajuste real continua no fluxo existente com confirmação/diff/
  undo.
- Remover o modelo local, o download/licença do E2B/1B, o `CoachLivreEngine` local ou a opção
  offline.
- Adicionar provedores além da DeepSeek, roteamento multi-LLM, fallback Go/OpenRouter para a
  rota nova, BYOK/direto no app com chave no APK/DataStore, RAG/embeddings, fine-tune/training,
  backend de sync, widgets, social ou Zepp.
- Adicionar dependências pesadas (OkHttp/Retrofit/OpenAI SDK etc.) sem necessidade comprovada;
  reutilizar o stack atual/proxy; confirmar APIs com Context7 antes de codar.
- Usar dados reais de saúde/treino no repo, CI, fixtures ou prompts de teste; rodar eval com
  token/chave no CI; commitar segredos/keystores/`.env`/`local.properties`.
- Remover `infra/coach-proxy`, `HttpCoachApi`/DTOs legados ou o kill-switch de build sem fatia
  própria/ADR; o legado pode continuar compilando até decisão de limpeza separada (não é
  pré-requisito para o Coach Livre).
