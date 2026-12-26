# ADR 0097 — Coach Livre local-first: leitura total por ferramentas e conversa aberta

**Status:** **Aceito em 23/12/2026 pelo usuário 0** (aceite explícito do pacote D-01..D-15
recomendado pela auditoria independente). **CL-00 concluído** (ADR + emendas de docs); **modo
local implementado em CL-01..CL-09** (15 ferramentas read-only, engine, Room v34, UI, eval com
aceite medido em 25/12/2026). **Superseded por seção pelo ADR 0099** (aceito em 26/12/2026):
§2.1 (camada Falar admite local ou DeepSeek via proxy), §2.2/D-05/D-13 (o soak D-05/D-13 foi
formalmente cessado em 26/12/2026 — ADR 0099 §3 — e `infra/coach-proxy` permanece produção), D-04
(o consentimento v4 de nuvem não retorna; nuvem exige DP-16), D-10 (o proxy continua compilando
`core:coach-contract` para a rota nova) e D-13/`COACH_LOCAL_ROUTING` (a flag não governa o novo
roteamento AUTO/LOCAL; fica intocada até CP-09, limpeza só com inventário/fatia próprios). O
histórico abaixo permanece como registro da decisão de 23/12/2026.
**Data:** 2026-12-23
**Escopo:** substitui o contrato do IA Coach em `core:coach-contract`, `core:domain/coach`,
`core:data/coach`, `core:data/db`, `app/coach`, `app/ui/coach`, `app/di`, `app/ui/data`,
`infra/coach-proxy` (retirada do caminho do app), docs e harness de avaliação. Não altera motor
determinístico, regras fisiológicas, carga, prescrição, plano, schema atual (v33) nem dependências
nesta decisão.
**Relacionados:** ADR 0002 (local-first), ADR 0004 (motor determinístico), ADR 0009 (força; emenda
parcial), ADR 0029 (hidratação/nutrição; emenda parcial), ADR 0051/0073 (proxy/DeepSeek; retirada),
ADR 0052–0055 (memória/TTL/tabela única; emenda de retenção), ADR 0056/0057/0063/0074 (parser,
validador, input livre e consentimento; substituídos no novo fluxo), ADR 0078/0081/0084 (leitura
ampliada, apply e IA local; contrato substituído, infraestrutura local reaproveitada).
**Plano técnico:** [PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md](../PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md)
**Auditoria independente:** [AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md](../AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md)
**Prompt da auditoria:** [PROMPT_AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md](../PROMPT_AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md)

---

## 1. Contexto

A auditoria independente confirmou no código que o Coach atual não é pequeno por falta de modelo:
ele é um **reescritor de copy determinística sob dossiê fixo**, com três portões reais — parser que
recusa tópicos antes do modelo (`FreeInputParser`), dossiê estreito montado por intenção
(`CoachOpenFlow`/`CoachOpenAnswer`), e validador que rejeita número/pace/FC/sigla/termo/tamanho fora
de allow-list (`CoachResponseValidator`). A isso se somam prompt com “Rafael” fixo, memória de 4
turnos do mesmo dia, JSON obrigatório, 3 bolhas de 160 caracteres, modelo 1B como default, roteamento
local restrito por tier/modo/`structuredAnalysis`, streaming descartado, consentimento v4 de nuvem
bloqueando resposta local e token de proxy potencialmente no APK.

O pedido do usuário 0 foi explícito: **reformular completamente o AI Coach, retirar as amarras,
começar só com o modelo local tendo acesso irrestrito aos dados do usuário e conversar de verdade
sobre tudo que cerca corrida** (rua, esteira, ritmo, pace, treino, provas e correlatos), deixando o
modelo poderoso para qualquer usuário. A auditoria aprovou a direção com ressalvas e aprovou o plano
v0.2 para começar por CL-00/CL-01, exigindo decisões explícitas sobre escopo, grounding de números,
privacidade/denylist, contexto, retenção e modelo default.

## 2. Decisão

### 2.1 Três camadas, uma autoridade (mantida)

| Camada | Quem | Pode | Não pode |
|---|---|---|---|
| **Decidir** | motor determinístico (inalterado) | plano, prescrição, alvos, ajustes, carga, descanso, conclusão | ser sobrescrito por LLM |
| **Ler** | app, por ferramentas read-only tipadas | todos os dados locais do usuário, com paginação, tetos e denylist | SQL livre; escrita; devolver campos da denylist |
| **Falar** | modelo local (LiteRT-LM) | conversar, explicar, ensinar, analisar, calcular, propor ajustes e ações seguras | decidir, prescrever, diagnosticar, liberar clinicamente, alterar plano/dados, usar rede |

A “linha vermelha” que permanece é a autoridade do motor e a ausência de escrita pelo modelo: toda
mudança real de treino/perfil/check-in/conclusão continua passando pelos fluxos determinísticos
existentes (`ReplanController`/`ApplyReplan`, `CompleteSession`, etc.) com diff, confirmação
explícita e undo. Ferramentas de escrita são proibidas; o modelo pode propor um ajuste em texto ou
gerar ação que abre o fluxo existente (D-08, D-02).

### 2.2 Modelo local como único motor de IA do Coach

- O novo Coach usa **exclusivamente o modelo local** (LiteRT-LM 0.20.1, `filesDir/coach/models`),
  sem proxy, sem DeepSeek/OpenRouter e sem chamadas de rede no fluxo do Coach. Sem modelo instalado
  ou em falha, o app continua com os cards determinísticos e oferece instalar/tentar de novo.
- `COACH_LOCAL_ROUTING` (`-PcoachLocalRouting`, hoje kill-switch default on) passa a ser a flag de
  migração do Coach Livre em vez de criar flag paralela (D-13). **Antes do CL-08**, desligar a flag
  retorna ao Coach legado/determinístico; **depois do CL-08** (legado removido), rollback é
  downgrade de APK — schema v34 aditivo tolera. A remoção do proxy/token do APK (`HttpCoachApi`,
  `RoutingCoachApi`, `BuildConfig.COACH_PROXY_*`, `install.sh`) ocorre só após soak com critério
  escrito **e cumprido** e decisão operacional separada para `infra/coach-proxy` (D-05).
  **Critério de soak registrado em 23/12/2026**, por decisão explícita do usuário 0 que
  operacionaliza D-05/D-13 sem alterar as decisões D-01..D-15: (i) marco inicial = primeiro dia
  em que a build pós-CL-08 está instalada como único caminho no aparelho de uso diário do
  usuário 0, declarado e datado no `PROGRESS.md` (antes disso a contagem é 0); (ii) ≥14 dias
  corridos desde o marco inicial, com ≥10 dias-calendário distintos (fuso do perfil) de uso
  real do Coach Livre — ≥1 pergunta real enviada por dia, excluídos eval/spike/debug (o CL-09
  não conta); (iii) ≥20 respostas `Done` persistidas em uso real no período; (iv) 0 fallback
  legado no período — sem downgrade de APK pré-CL-08 para restaurar a IA legada, sem reativar
  `CoachApi`/proxy no caminho do Coach e sem abandonar o Livre como único caminho de IA por
  defeito bloqueante (cards determinísticos sem modelo e erro/cancelamento/retry do próprio
  Livre não são fallback); (v) aceite explícito final do usuário 0, registrado no `PROGRESS.md`
  com o consolidado agregado (data do marco inicial, dias distintos contados, total de `Done`,
  fallbacks = 0) — sem texto de conversa nem dado de saúde, sem telemetria/analytics (o app não
  conta sessões para fora do aparelho). Cumpridos (i)–(v), a fatia de remoção do proxy/token
  ainda exige a decisão operacional separada sobre `infra/coach-proxy` (D-05); registrado o
  critério, nenhum item de proxy/token é removido antes do cumprimento.
- O modelo default mínimo do Coach Livre é **condicionado ao gate do CL-01** (D-07): o spike deve
  provar tool calling/pt-BR/qualidade; o candidato atual medido é Gemma 4 E2B (ou candidato melhor
  com artefato `.litertlm`, SHA-256 e licença verificados). `Gemma 3 1B` deixa de ser default
  silencioso e fica, no máximo, como modo leve explícito. Requisito mínimo de aparelho e texto de
  indisponibilidade são declarados na UX (D-12): tiers OFF/SMALL podem ficar sem chat de IA.

### 2.3 Acesso total aos dados locais (ferramentas read-only tipadas)

O modelo não recebe SQL nem o banco bruto. O app expõe `CoachDataGateway` somente leitura cobrindo
todas as tabelas Room e os stores/arquivos relevantes. “Irrestrito” significa **sem allow-list de
payload remoto e sem gate de consentimento por pacote dentro do aparelho**; o contrato tipado,
paginação, tetos de tokens e a denylist abaixo são a superfície de acesso declarada, não uma
restrição velada.

Ferramentas (15; descrições reais e custo em tokens medidos no CL-01):

- `get_profile` — perfil, meta, experiência, disponibilidade/preferências, cidade/fuso, limiares,
  zonas, VDOT/proveniência, peso/altura como valor cadastrado, problema recente, estágio Começo;
- `search_activities`, `get_activity`, `get_activity_series` — buscas paginadas, detalhe com
  laps/splits/comparação/insights e séries agregadas por km/tempo;
- `get_health` — métricas diárias, check-ins, sono/RHR/HRV/SpO2, dor 0–10/passada/piora/calor em
  faixa, com `null` explícito;
- `get_training_state` — prontidão, carga, zonas e previsões pelas calculadoras puras existentes;
- `get_plan`, `get_training_history` — semanas, sessões, estruturas, alvos, prescrições, execuções,
  revisões/diffs, regras e evidências;
- `get_races` — provas planejadas/concluídas/canceladas, metros, meta, projeção/previsão;
- `get_progress` — revisões semanais e progresso com os mesmos números de Tendências/Coach;
- `get_weather` — cache local de clima sem chave de localização precisa;
- `get_chat_history` — turnos/resumos antigos da conversa;
- `get_knowledge` — catálogo `ExplanationCatalog` e guia do app (sem duplicar texto);
- `get_app_state` — estado resumido de importação/preferências relevantes;
- `calculate` — pace ↔ tempo ↔ distância, parciais, metades e previsão de prova por funções puras.

**Denylist de campos (D-14) — o gateway nunca devolve:**

| Campo/origem | Regra |
|---|---|
| `lat/lon` do perfil e por ponto em `sample_blobs`; `locationKey` (`"lat,lon"`) de clima | séries agregadas por km/tempo sem lat/lon; cidade/fuso do perfil apenas |
| `sourceId` (serial FIT), `deviceName`, `rawFilePath`, nome/sha256/`errorMessage` de `import_jobs` | nunca; apenas “importado via arquivo/Health Connect” |
| `avatarPath`, bytes de `ProfilePhotoStore`/`ArtPhotoStore` | apenas `hasAvatar`/`hasPhoto` booleano |
| peso/altura como base de cálculo/conselho | nunca; só valor cadastrado se o usuário perguntar (M-11 mantido) |
| atividades na lixeira (`deletedAt`) | excluídas de busca/detalhe/série |
| `DataEpochStore`, cursores internos, snapshots JSON de revisão com perfil embutido | nunca; `get_app_state` devolve estado resumido e revisões devolvem diffs |

Mapa de stores fora do Room (D-14/auditoria N-08): 1 DataStore (`StartToRunStore`) e os
SharedPreferences/arquivos que afetam o chat (`HealthSyncStore`, `TreadmillHeatOverrideStore`,
`LowImpactWalkStore`, `CoachLocalSettings`, `FileCoachModelStore`) são mapeados nominalmente no
CL-02; demais stores (tour, story, tips) são declarados excluídos. Teste de completude varre
tabelas, stores e colunas novas, com allowlist de campos por ferramenta travada em teste.

Contrato de ferramentas: argumentos validados por schema (datas ISO locais no fuso do perfil,
enums, IDs, limites); resultado JSON compacto `{data, meta}` com contagem/faixa/`truncated`/cursor;
uma inferência por vez; máximo de 8 chamadas / 4 rodadas e deadline total por resposta; nenhum
argumento/resultado em log (só nome, status, duração, nº de chars). O trace de “Dados usados”
(`traceJson`) guarda apenas nome da ferramenta + contagem + bucket de período, nunca valores crus,
resultados ou texto livre de busca; entra no export e não em log (D-11).

### 2.4 Conversa contínua, memória e retenção

- O Coach passa a ter **uma conversa contínua** persistida em `chat_turns` (divisórias por dia), com
  envio de texto livre sem parser-porteira/limite de 500, streaming visível, cancelar, retry e
  “Dados usados nesta resposta”.
- Contexto montado por `ContextWindowPlanner` com orçamento cumulativo (declarações de ferramentas
  + histórico recente + resultados + saída) medido no CL-01. Histórico antigo fica acessível por
  `get_chat_history`; resumo opcional `CHAT_SUMMARY` é contexto de conversa, nunca fato (D-15).
- Persistência: Room **v34** aditiva para `chat_turns.traceJson TEXT`; novos origins `CHAT` e
  `CHAT_SUMMARY` remapeiam todos os `when`/filtros (o filtro atual descarta origin desconhecido em
  silêncio). Turnos `CHAT` nascem com `inputsHash = NULL` (sem dedup por hash; temperatura de
  conversa ≠ eval com seed fixa). `expiresAt NOT NULL` e a poda por escrita precisam de sentinela/fim
  da poda para turnos novos. Migração 33→34 e cadeia 1→34 testadas; export/delete/reset incluem o
  campo e o texto novo; legado continua legível. Sem `fallbackToDestructiveMigration`.
- **Retenção (D-06):** com aceite explícito na ativação do Coach Livre, a conversa nova fica local
  **até o usuário apagar** (“Apagar conversa”/“Apagar tudo”); legado mantém o TTL 90/180. A copy de
  ativação e `PRIVACY.md` declaram que texto livre de saúde + trace podem ficar armazenados
  localmente até a exclusão. Nada de permanência silenciosa.

### 2.5 Resposta livre e grounding em camadas (D-03)

- A resposta final é texto natural em pt-BR (Markdown leve), sem JSON obrigatório, sem schema
  fechado, sem limite de 3 bolhas de 160 caracteres e sem validador semântico de tópico/número/
  léxico/tamanho decidindo se a resposta aparece.
- **Conhecimento geral e contas livres:** o modelo pode explicar conceitos, ensinar, dar exemplos
  numéricos e fazer contas; `calculate` é a ferramenta recomendada para aritmética.
- **Número pessoal em camadas:** (1) só pode vir de resultado de ferramenta na mesma conversa,
  rastreável no trace; (2) divergência detectável entre prosa e resultado de ferramenta é
  reparada/suprimida — nunca exibida em silêncio nem transformada em fallback genérico; (3) os
  cards determinísticos continuam fonte de verdade e a UI oferece “Dados usados”.
- Se o eval do CL-01 mostrar que nem reparo/supressão se sustentam no modelo local, a consequência
  pré-registrada é limitar a promessa (modo conversa × modo com dados), não afrouxar o gate.

### 2.6 Escopo de conversa e segurança (D-01, D-02)

Pode conversar, sem recusa por palavra-chave: corrida de rua/esteira/trilha/caminhada e Começo;
treino, periodização, volume, intensidade, carga, recuperação, sono, estresse, calor; ritmo, pace,
FC, zonas, RPE, VDOT, ACWR, TRIMP/rTSS/sRPE, CTL/ATL/TSB e conceitos (inclusive explicar as
siglas); provas/distâncias customizadas, estratégia, taper, pós-prova; força, mobilidade,
alongamento, core, prevenção de lesões, dor/desconforto, nutrição, hidratação e recuperação como
**educação genérica de corrida**; análise/comparação de qualquer atividade; uso do app, dados,
privacidade, importação, Health Connect, exportar/apagar; histórico de conversa.

**Limites mantidos (aceitos explicitamente):**
- sem diagnóstico de doença/lesão, sem prescrever tratamento/medicamento, sem prometer liberação
  médica/segurança; em sinais de alerta, orientar interromper e procurar avaliação profissional
  com empatia (sem recusa genérica de conversa);
- **sem prescrição personalizada** de força (séries/kg/exercício individual), nutrição/dieta
  (kcal/macros/refeição) ou hidratação individual (ml/eletrólitos); dor/sintomas seguem
  `R-SAFE-01`/`R-START-02` e o gate de segurança fail-closed do motor;
- o modelo pode argumentar, analisar e propor ajustes em texto (inclusive discordar do motor);
  quando derivado de regra, cita `ruleId`/`evidenceId`/`confidence`; nunca passa por cima de gate
  de dor/sintoma; ajuste real só pelo fluxo existente com confirmação/diff/undo;
- aviso de que o Coach é uma IA local, pode errar e não substitui profissional de saúde.

Esta decisão emenda parcialmente o ADR 0009 (força deixa de ser assunto proibido em conversa
educativa, mas continua sem prescrição/avaliação/rastreamento de rotina) e o ADR 0029 (educação
genérica de hidratação/nutrição pode aparecer na conversa sem números personalizados; o briefing
mantém a copy estática gateada). `SPORTS_SCIENCE.md` foi atualizado para registrar a fronteira.

### 2.7 Privacidade e consentimento no modo local (D-04, D-05, D-11, D-14)

- O Coach Livre **não faz chamadas de rede**. Sem payload remoto, o consentimento v4 de nuvem não é
  pré-requisito para conversar no aparelho; o portão passa a ser ativar o Coach local + aceite de
  licença do modelo (já existente no download), com opt-in explícito de retenção D-06. Enquanto
  houver fallback remoto durante a migração, o consentimento v4 continua cobrindo esse caminho
  legado.
- Logs seguem sem prompt, resposta, argumentos/resultados de ferramentas ou dados de saúde; apenas
  metadados estruturais (transporte, modelo, latência, tokens, nome de ferramenta, status).
- Export/delete/reset cobrem `chat_turns` novo, `traceJson` e o modelo; `PRIVACY.md`/Data Safety
  declaram processamento on-device, download do modelo sem dados de saúde e remoção do proxy/token
  após soak.
- Exportar/apagar/resetar permanecem explícitos; não há analytics/ads. A assimetria pré-existente
  de export de alguns stores é declarada (não é promessa nova de paridade total neste ADR).

### 2.8 Modelo, contexto e desempenho (D-07, D-12)

CL-01 (debug-only) deve produzir números no S24U antes de qualquer produção:
- medir as **15 descrições finais serializadas** e o custo cumulativo por rodada;
- testar artefatos do catálogo (Gemma 3 1B, Gemma 4 E2B) e candidatos com artefato+SHA-256+licença
  fechados; incluir FunctionGemma 270M como seletor de tools ou descarte fundamentado;
- matriz `ConversationConfig.enableResponseFormat` on/off × tools on/off × GPU/CPU; stateless
  (rebuild por turno) × `Conversation` persistente; `sendMessageAsync` streaming × rodada de tool
  síncrona; contagem de tokens **antes** do envio (`renderMessageIntoString`/`getTokenCount`
  verificados); `EngineConfig.maxNumTokens` e memória/térmico; cancelamento; offline; prompt
  injection em campo importado;
- gates pré-registrados com consequência escrita: ≥90% de escolha/argumentos corretos; 0 recusa de
  tópico legítimo; 0 número pessoal exibido sem lastro (reparo/supressão contam como mecanismo);
  orçamento cabe no contexto medido com margem; p95 de resposta média <30 s no S24U (ou meta medida
  e aprovada antes), sem OOM em 3 execuções seguidas; rubrica curta de pt-BR do usuário 0 como
  aceite de produto.
- Se tool calling nativo não passar, a arquitetura de fallback é dois passes JSON ou
  FunctionGemma-seletor, decidida no relatório do spike — nunca “ajustar prompt até passar”.

### 2.9 UI chat-first

A aba Coach vira conversa de verdade: timeline com streaming, parágrafos/Markdown leve, composer
multilinha com enviar/parar, divisórias por dia, quick prompts opcionais (não porteiras), “Dados
usados nesta resposta” expansível, anexos determinísticos expansíveis (análise, briefing, revisão),
estados de modelo ausente/preparando/gerando/erro, “apagar conversa”, dark/light, 200% sem corte,
TalkBack com anúncio de ferramenta/conclusão (não de cada token), auto-scroll que não rouba leitura
de mensagem antiga. A pilha atual de relatório sai da tela principal; Hoje/Corridas/Tendências/
Saúde continuam com suas telas e links.

## 3. Decisões aceitas (D-01..D-15)

| ID | Decisão aceita em 23/12/2026 |
|---|---|
| D-01 | Educação genérica sobre força/mobilidade/nutrição/hidratação/dor/recuperação no contexto de corrida; sem diagnóstico/tratamento/liberação médica nem prescrição personalizada; dor/sintomas deferem a `R-SAFE-01`/`R-START-02`. Emenda parcial de ADR 0009/0029 e `SPORTS_SCIENCE.md`. |
| D-02 | Modelo pode argumentar/propor ajustes em texto, citando regra/evidência/confiança quando derivado de regra; nunca substitui o motor nem passa por gate de segurança; ajuste real só via fluxo existente com confirmação/diff/undo. |
| D-03 | Números em camadas: gerais/didáticos/contas livres; pessoais só de resultado de ferramenta na mesma conversa (trace); divergência → reparo/supressão, nunca exibição silenciosa nem rejeição da resposta inteira. |
| D-04 | Remover consentimento v4 de nuvem do caminho local; ativar Coach local + aceite de licença do modelo; manter v4 só no fallback legado durante a migração. |
| D-05 | Retirar proxy/token/rotas de nuvem do novo Coach após soak com critério escrito; critério operacional registrado em 23/12/2026 (§2.2: marco inicial declarado no `PROGRESS.md` + ≥14 dias corridos, ≥10 dias distintos de uso real, ≥20 `Done`, 0 fallback e aceite explícito), cumprimento pendente; `infra/coach-proxy` fica fora do caminho do app; OFF/SMALL sem chat de IA (limitação declarada). |
| D-06 | Retenção local até o usuário apagar, com opt-in explícito na ativação (não silenciosa); legado mantém TTL 90/180; sentinela/fim de poda para turnos novos; `traceJson` mínimo. |
| D-07 | Default capaz condicionado ao gate do CL-01 (E2B ou melhor); 1B só modo leve explícito; requisito mínimo de aparelho declarado na UX. |
| D-08 | Nunca escrita pelo modelo; apenas ferramentas read-only e ações propostas; confirmação/diff/undo do motor. |
| D-09 | Sem allow-list de payload remoto localmente; permanecem contrato tipado, paginação/tetos e denylist de campos (§2.3). |
| D-10 | Manter `core:coach-contract` puro com prompt novo/descrições/versão e fingerprint; proxy deixa de compilar contra ele quando sair do app. |
| D-11 | `traceJson` mínimo e fechado: nome da ferramenta + contagem + bucket de período; nunca valores crus/resultados/texto livre; incluído no export; nunca em log. |
| D-12 | Declarar requisito mínimo (RAM/armazenamento/modelo), texto exato de indisponibilidade, destino do 1B instalado (modo leve explícito ou oferta de troca) e que OFF/SMALL ficam sem chat de IA. |
| D-13 | Reusar `COACH_LOCAL_ROUTING` como flag de migração; antes do CL-08 desligar volta ao legado/determinístico, depois rollback é downgrade de APK (v34 aditiva); remoção do proxy após soak com critério escrito e cumprido (critério operacionalizado em §2.2 em 23/12/2026; cumprimento pendente). |
| D-14 | GPS/séries: agregados sem lat/lon; operações em `sample_blobs` sem coordenadas; peso/altura só valor cadastrado se perguntado, nunca base de cálculo/conselho (M-11); foto = `hasPhoto` booleano; lixeira excluída; stores/arquivos mapeados e testados. |
| D-15 | `CHAT_SUMMARY` é contexto de conversa, nunca fato; turnos `CHAT` nascem com `inputsHash = NULL` (sem dedup por hash); temperatura de conversa ≠ eval (seed fixa só no eval). |

## 4. Alternativas avaliadas

| Alternativa | Por que não |
|---|---|
| Ajustar prompts/allow-list mantendo parser, dossiê e validador | Mantém as amarras e o fallback constante; não entrega conversa aberta nem acesso total |
| Despejar banco/DTOs inteiros no prompt | 4k tokens não cabem; histórico cresce; custo/latência e perda de precisão |
| SQL livre no modelo | Superfície de segurança/auditoria pobre; escrita e injeção; contrato tipado read-only é mais seguro e verificável |
| Manter proxy/nuvem como principal | Contraria “apenas modelo local”, mantém token/custo/rede e não resolve as amarras |
| Validador duro de todo número/fala | Inviabiliza conceitos, contas e conversa natural; substituído por ferramentas + trace + reparo/supressão + cards |
| Reescrever motor/planejamento | Fora de escopo; risco científico desnecessário |

## 5. Consequências

**Positivas:** conversa livre de verdade; acesso a todos os dados úteis sob demanda; privacidade
local sem nuvem/token; números pessoais rastreáveis em vez de allow-list que matava respostas boas;
cálculos e educação amplos; preservação da autoridade e explicabilidade do motor; infraestrutura
local reaproveitada; mais segurança de APK sem token.

**Negativas/trade-offs:** orçamento de 4k tokens exige ferramentas + contexto cumulativo medido;
tool calling local ainda não é prova e pode exigir dois passes/FunctionGemma; modelo default tende
a exigir aparelho LARGE (≥10 GB RAM) e mais armazenamento/bateria; resposta livre tem risco de erro
que precisa de reparo/supressão, eval e transparência; remover validador/testes antigos exige
inventário e novos testes; local-only deixa aparelhos fracos sem chat de IA; retenção D-06 precisa
de opt-in explícito e tratamento de `expiresAt`; código legado permanece até CL-08 por segurança de
rollback.

## 6. Rollout (fatias e gates)

Ordem revisada após auditoria (detalhe em §7 do plano):

- **CL-00 (concluído):** este ADR + emendas coordenadas de `SPORTS_SCIENCE.md`, `AGENTS.md`, PRDs,
  `PRIVACY.md`, `DECISIONS.md`, plano/inventário de amarras e `PROGRESS.md`; sem código.
- **CL-01 (próximo, debug-only):** spike on-device com 15 ferramentas reais, matriz de formato/
  modelo/contexto/streaming/stateless×persistente, gates pré-registrados e relatório; sem produção.
- **CL-02a/02b:** gateway read-only núcleo e atividades/estado, com denylist, cobertura de
  tabelas+stores+colunas e testes.
- **CL-03:** prompt novo (sem “Rafael”, sem JSON de resposta), planner de contexto com contagem real,
  política de tool loop cumulativa, trace fechado e resumo; `core:coach-contract`/domínio puros.
- **CL-04a/04b:** engine local (tools/streaming/cancelamento/deadline, modelo escolhido no spike) e
  persistência v34 completa (traceJson, origin, TTL, dedup, export, cadeia 1→34, migração aditiva).
- **CL-05:** ViewModel de conversa + migração dos fluxos especiais para pergunta natural/anexos,
  preservando `ReplanController`/confirmação/undo.
- **CL-06:** UI chat-first/estados/acessibilidade/goldens, atrás de `COACH_LOCAL_ROUTING`.
- **CL-07:** limpeza do legado por inventário (parser/validador/prompts/fact packs/proxy/consent v4/
  hardcode), token/URL fora do APK após soak, contagem de `@Test` antes/depois por módulo e gates de
  cobertura (domínio/data ≥85%, app ≥78%).
  *(Nota 23/12/2026, sem renumerar: a fatia local do CL-08 do plano §7 foi executada —
  legado/UI antiga removidos, proxy/token mantidos fora do caminho. Critério de soak de
  D-05/D-13 registrado em 23/12/2026 (§2.2: marco inicial declarado no `PROGRESS.md` +
  ≥14 dias corridos, ≥10 dias distintos de uso real, ≥20 `Done`, 0 fallback e aceite
  explícito); cumprimento pendente, com a contagem em 0 até o marco inicial ser declarado.
  Ver plano §7 e PROGRESS.)*
- **CL-09:** eval final on-device 30+ conversa/20+ ferramentas, performance/offline/200%/TalkBack e
  fechamento de docs.

Cada fatia roda `./gradlew check`, `spotlessCheck`, `koverVerify`, `detekt`, `lint`, `assembleDebug`
(quando houver código) e `python3 tools/check_docs.py`; sem dados reais no CI; migração sempre
aditiva e testada.

## 7. Referências

- Plano v0.3: `docs/PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md` (§4.2 denylist/ferramentas,
  §4.3 orçamento, §7 fatias, §8 testes/eval).
- Auditoria: `docs/AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md`.
- Regras científicas e escopo: `docs/SPORTS_SCIENCE.md` (revisão 1.55), `docs/PRD_IA_COACH.md`,
  `docs/PRD_COACH_CHAT.md`, `docs/PRD_IA_LOCAL.md`, `docs/PRIVACY.md`.
- Código atual do Coach e memória: `core/domain/.../coach`, `core/coach-contract`, `core/data/.../coach`,
  `app/src/main/kotlin/com/meucoach/app/coach`, `app/ui/coach`.
