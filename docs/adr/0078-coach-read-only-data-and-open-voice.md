# ADR 0078 — Coach com leitura ampliada e fala livre

**Status:** Aceito em 04/12/2026; **F1 encerrada em 05/12/2026** com F1a–F1d implementadas. O eval dos 30 cenários fechou em 29 válidos + 1 fallback seguro e a validação no S24 foi feita; o push publica o proxy automaticamente. Reexecução do eval/R10, 200% global e TalkBack físico ficam deferidos a pedido do usuário; próxima fatia é a F2 (Como aplicar o treino).
**Substituído no novo fluxo por:** ADR 0097 (23/12/2026) — fact packs/allow-list/validador/consentimento v4 são substituídos por ferramentas read-only + conversa livre; permanecem a autoridade do motor, a leitura read-only e os cards determinísticos. **Nota (ADR 0099, 26/12/2026):** já superseded pelo ADR 0097; nada é reaberto além da menção — fact packs/allow-list/validador semântico/consent v4 legados não retornam ao caminho novo.
**Data:** 2026-12-04
**Escopo:** `core:domain/coach` (pacotes de fatos, análise, validador),
`core:data/coach` (payload/API), `app/coach` (fontes somente leitura),
`app/ui/coach` (card, oferta ativa e consentimento v4),
`infra/coach-proxy` (contrato e prompt). Sem schema na F1, sem motor, sem
ciência e sem dependência nova.
**Relacionados:** ADR 0004 (motor determinístico), ADR 0023/0024/0033
(plano, prescrição, evidência e comparação), ADR 0029 (nutrição),
ADR 0051 (proxy stateless), ADR 0056/0057/0063/0074 (input livre,
respostas de sessão, conversa aberta e contexto), ADR 0073 (DeepSeek).
**Plano técnico:** `docs/archive/PLANO_COACH_LEITURA_AMPLIADA.md`.

---

## 1. Contexto

O Coach atual tem três limites que o usuário 0 sente na prática:

1. **Dossiê fixo.** `CoachOpenFlow.answerOpenContent` + `CoachOpenAnswer`
   entregam ao modelo a semana, a prescrição do dia, o último executado, a
   prontidão, o sono, o check-in, o rollup de 4 semanas e a última revisão.
   Não entregam a corrida completa (parciais, laps, pace/FC reais, elevação,
   cadência, deriva), outras corridas, provas, ciclo, calibração, o guia do
   app ou a explicação das regras.
2. **Fala curta e conservadora.** `CoachResponseValidator` proíbe pace e bpm
   na prosa, barra qualquer número fora do allow-list e limita a resposta a
   três bolhas de 160 caracteres. O modelo consegue dizer “ritmo acima do
   alvo”, mas não consegue explicar *o que* ficou acima, *quanto* e *por que*.
3. **Um único turno de rede.** `HttpCoachApi` faz um POST e o proxy é
   one-shot. O modelo não tem como pedir “me manda os splits da terça” ou
   “compara com a semana anterior”.

O pedido do usuário 0 é deliberado: o Coach deve poder analisar a última
corrida, avaliar os treinos prescritos, dar dicas de aplicação e responder
qualquer pergunta sobre o app, com menos amarras. A restrição que permanece
é a que sustenta o produto: **o motor decide treino, carga, pace e plano; a
IA não decide.**

A conclusão é que o gargalo principal não é o validador — é o dado. O
validador está rígido porque o modelo recebe pouco fato e responde no escuro.
Se o Coach recebe fatos completos, citáveis e auditáveis, a fala pode abrir
sem abrir mão da confiança.

---

## 2. Decisão

### 2.1 Três camadas, uma autoridade

| Camada | Quem | Pode | Não pode |
|---|---|---|---|
| **Decidir** | motor determinístico | plano, prescrição, alvos, ajustes, carga, descanso, conclusão | ser sobrescrito por LLM |
| **Ler** | app, por uma API de leitura local | atividades, laps, splits, plano, prescrições, execuções, check-ins, sono, RHR, HRV, SpO2, provas, revisões, calibração, guia e regras | SQL livre, escrita, GPS bruto, arquivo bruto, nome |
| **Falar** | LLM | explicar, analisar, avaliar a prescrição, ensinar, dar dicas de execução, perguntar e sugerir ação segura | decidir, prescrever, diagnosticar, prometer memória, alterar plano |

A IA pode **discordar** do motor em prosa (“para a sua prontidão, o volume
subiu rápido; vale observar”), mas não pode **substituí-lo**. Se a leitura
indicar que o plano deve mudar, ela oferece o fluxo existente de
replanejamento: o motor recalcula, o atleta vê o diff, confirma e pode
desfazer. Nenhuma ferramenta de escrita entra nesta fase.

### 2.2 API de leitura local: pacotes de fatos

O modelo não recebe acesso ao Room nem SQL. O app expõe um contrato tipado,
somente leitura, chamado `CoachFactPack`:

```text
CoachFactPack(
  id: "activity:2026-12-01",
  kind: ACTIVITY_DETAIL,
  text: "...",                  // representação compacta para o prompt
  facts: {...},                 // campos estruturados
  numbers: CoachFactNumbers,    // minutos, %, km, contagens, paces, bpm, RPE
  sensitivity: TRAINING,        // TRAINING | HEALTH | APP
  sourceLabel: "Corrida de 01/12"
)
```

Catálogo inicial:

- `ACTIVITY_DETAIL` — corrida completa: duração, distância, pace médio/melhor,
  FC média/máx, cadência, elevação, parciais, laps, deriva, comparação e
  insights;
- `ACTIVITY_LIST` — últimas N corridas, para perguntas de histórico;
- `WEEK_PLAN` — semana, sessões, rationale e regras;
- `DAILY_PRESCRIPTION` — prescrição do dia, alvos, ajuste e motivo;
- `EXECUTION` — o que foi feito, RPE, evidência e veredictos;
- `READINESS` / `CHECK_IN` — prontidão, sono, componentes e flags;
- `PROGRESS` / `WEEKLY_REVIEW` — 4 semanas, adesão, volume e intensidade;
- `RACE` / `CYCLE` — provas e fase;
- `RULE_EXPLANATION` — texto legível das regras/evidências já emitidas;
- `APP_GUIDE` — guia curado do app (importar, Health Connect, prontidão,
  tendências, provas, exportar, apagar, Story).

Regras do contrato:

- o app executa a leitura; o modelo apenas pede pacotes;
- o pacote é determinístico, versionado e testável;
- nada de GPS, nome, timestamps UTC exatos, nome de dispositivo, arquivo
  original ou série bruta de samples;
- dados ausentes são `null` e reduzem a confiança; nunca viram zero;
- o pacote declara a sensibilidade para o consentimento e para a UI.

### 2.3 Dois modos de recuperação

**Intenção conhecida.** O parser local resolve o pedido e o app escolhe o
pacote deterministicamente. Exemplo: “analise minha última corrida” →
`ANALYZE_LAST_RUN` → `ACTIVITY_DETAIL` + `DAILY_PRESCRIPTION` + `READINESS`.
Uma chamada ao modelo, menor latência.

**Pergunta aberta.** Dois passes:

1. o modelo recebe a pergunta e o catálogo de pacotes disponíveis e responde
   `{ "needs": ["activity:...", "week:...", "readiness:..."] }`;
2. o app valida o pedido (allow-list, consentimento, limite de 6 pacotes),
   busca somente o que foi pedido e envia os fatos;
3. o modelo responde com `factsUsed`.

Limites: no máximo 2 rodadas de recuperação e 6 pacotes por resposta. Se o
primeiro passe falhar, o app usa o pacote baseline do dia e responde em um
passe. O proxy continua stateless e a orquestração é do app.

**Transporte da recuperação (decisão 4, 04/12/2026): dois passes JSON.**
As duas formas avaliadas foram:

- **Dois passes JSON (escolhido):** o modelo responde um JSON com os pacotes
  desejados; o app busca e manda os fatos no segundo passe. Funciona com
  qualquer provedor que aceite JSON mode, mantém o proxy simples e é fácil de
  testar; em troca, são duas chamadas ao modelo e uma recuperação por vez.
- **Tool calling nativo (adiado):** o modelo chama ferramentas durante a
  conversa e recebe o resultado de cada uma. É mais flexível para
  investigações encadeadas (“compara as três últimas qualidades”), mas exige
  suporte do provedor, passagem de `tools`/`tool_calls` pelo proxy e mais
  rodadas; também é mais difícil de testar e de fazer fallback.

A F1 **não depende dessa escolha**: ela usa um único pacote determinístico
(“última corrida”), um passe e nenhuma recuperação em cadeia. A decisão vale
para a F4 (perguntas abertas). Tool calling será reavaliado **depois do eval da
F4**, com dados de uso real; se as perguntas encadeadas justificarem a troca, a
camada de pacotes permanece e só o transporte muda.

### 2.4 Espinha determinística + narrativa

Toda análise tem duas partes:

1. **Card determinístico** — calculado no app, com os números exatos
   (parciais, pace/FC, elevação, comparação, prontidão, insights). É a fonte
   da verdade e aparece mesmo sem IA.
2. **Narrativa da IA** — a leitura de treinador em cima do card: o que foi
   bem, o que observar e como aplicar no próximo treino.

O card nunca depende da resposta do modelo. Se o proxy falhar, o atleta
continua vendo a análise determinística. O texto da IA é validado e só é
persistido se passar; o card não é persistido porque é derivado dos dados.

O mesmo padrão já existe em `CoachReviewCard` e `CoachExplanationCard`; esta
decisão o estende para corrida e briefing.

### 2.5 Validação por fatos usados

A resposta passa a declarar `factsUsed` (IDs dos pacotes citados). O
validador:

- rejeita número pessoal sem `factsUsed`;
- rejeita ID desconhecido ou não enviado no turno;
- monta os conjuntos permitidos somente dos pacotes usados;
- passa a permitir pace e FC quando o valor existe no pacote citado;
- exige rótulo de **alvo** vs. **executado** no prompt e no card;
- mantém as proibições de código interno, diagnóstico, prescrição
  estrutural nova, nutrição/musculação e promessa de memória;
- aceita dois modos de resposta: `CHAT` (bolhas curtas) e `ANALYSIS`
  (estruturado, com seções e limite maior).

Resposta inválida → fallback determinístico, sem persistir. O risco residual
é de **atribuição** (usar um pace alvo como se fosse executado), não de
invenção pura; o card determinístico ao lado corrige a leitura.

### 2.6 Consentimento v4 e privacidade

O consentimento sobe para a versão 4. A copy passa a dizer que a IA pode
consultar, sob demanda:

- corridas (incluindo parciais, pace, FC, elevação e cadência);
- plano, prescrições e execuções;
- check-in, sono, RHR, HRV, SpO2 e prontidão;
- provas, revisões, progresso, calibração e o guia do app.

Continuam fora do payload: nome, GPS, arquivo original, timestamps UTC
exatos, nome do dispositivo e séries brutas de samples. O proxy continua
stateless e sem log de payload; revogar bloqueia chamadas e apaga
`chat_turns`; export/delete continuam incluindo os turnos. Um grant v3 não
cobre o payload novo: exige novo aceite.

### 2.7 Postura ativa

“Mais ativa do que passiva” significa três coisas:

1. **Recuperação ativa:** o modelo pede os dados de que precisa; o app não
   manda um dossiê fixo e torce para servir.
2. **Oferta após a corrida:** quando uma corrida nova é importada ou um
   treino é concluído, o Coach mostra o card determinístico de análise e
   oferece a narrativa. Não é preciso o atleta adivinhar o que perguntar.
3. **Análise automática opcional:** com consentimento v4, a narrativa pode
   ser gerada automaticamente para a corrida nova (padrão ligado nesta fase
   pessoal), com limite de 1 análise por atividade, 3 por dia e um toggle
   claro em “Como funciona”. Sem corrida nova, o primeiro paint continua sem
   chamada de IA.

Sinais proativos de sono/carga/adesão com narrativa ficam para uma fase
posterior e sempre com o mesmo desenho: fato determinístico primeiro, IA
opcional depois.

### 2.8 Sem ferramentas de escrita

Não há `apply_plan`, `complete_session`, `edit_checkin` ou `update_profile`.
Ações sugeridas são mapeadas para navegação segura ou para o fluxo existente
de replanejamento (`ReplanController`), que exige confirmação e permite
undo. Um futuro `propose_replan` pode criar uma sugestão pelo `PlanReplanner`,
mas nunca aplicá-la sozinho.

---

## 3. Alternativas avaliadas

| Alternativa | Por que não |
|---|---|
| Manter o dossiê fixo e só aumentar o texto | Não resolve “analise minha última corrida”: os splits, pace e FC não estão no dossiê; qualquer pergunta fora do dia continua sem fato |
| Dar ao modelo acesso livre ao SQLite | O modelo remoto não executa código local; expor SQL amplia a superfície, dificulta auditoria e permite leitura além do necessário |
| Mandar o banco inteiro no prompt | Payload grande, custo alto, exposição desnecessária e mais alucinação por excesso de contexto |
| Tool calling nativo já na F1 | A F1 não precisa de recuperação: ela sabe qual pacote mandar. Para a F4 inicial, o dois passes JSON é a opção mais simples; tool calling exige suporte de cada provedor, mais rodadas e mais complexidade de teste/fallback |
| Tool calling nativo já na F4 | Mais flexível para investigações encadeadas, mas o dois passes cobre a primeira versão; o eval da F4 decide se vale trocar o transporte |
| Remover o validador para “soltar a fala” | Números inventados em saúde/treino destroem a confiança; a liberdade vem dos fatos, não da ausência de checagem |
| Sync com backend e consulta no servidor | Contraria o local-first e amplia o escopo de conta/privacidade; o app já tem todos os dados no aparelho |
| Modelo local | Fora do escopo atual (tamanho, bateria e qualidade em pt-BR) |

---

## 4. Consequências

### 4.1 Positivas

- O Coach responde de verdade a “analise minha última corrida”, com os
  números reais e uma leitura de treinador.
- Perguntas sobre o app e sobre o histórico passam a ter dado citável, não
  memória do modelo.
- A fala pode ser mais longa e mais humana sem perder a auditabilidade:
  `factsUsed` + card determinístico + validador.
- O atleta vê de onde veio a resposta (“dados usados”) e pode abrir a
  corrida/plano original.
- A IA pode avaliar a prescrição e ensinar a aplicação sem virar uma segunda
  autoridade de treino.

### 4.2 Negativas / trade-offs

- Mais dados de saúde saem do aparelho; o consentimento v4 e a minimização
  por pacote são obrigatórios.
- Mais tokens, latência e custo; a F1 usa um passe e cache, e a F4 terá dois
  passes com limite.
- A validação por atribuição é menos simples que o allow-list fixo; exige
  testes e um card determinístico forte.
- Qualquer recuperação em cadeia (dois passes ou tool calling) aumenta a
  complexidade do ViewModel e do contrato; por isso ela entra depois da F1, e
  o transporte só é fechado antes da F4.
- A “análise automática” muda a decisão v4 de “IA só sob demanda”; ela fica
  atrás de um toggle e de limites, e pode ser desligada.

### 4.3 Sem mudanças nesta fase

- Nenhuma regra fisiológica, de volume, qualidade ou prescrição.
- Nenhum schema novo na F1; `chat_turns` continua guardando texto validado.
- Nenhuma dependência nova.
- Nenhuma ferramenta de escrita.

---

## 5. Rollout

1. **F1 — Análise da última corrida.** Pacotes + card determinístico +
   narrativa + consentimento v4 + `factsUsed` + pace/FC verificados +
   oferta após a corrida. É a fatia que prova o contrato.
2. **F2 — Como aplicar o treino.** Briefing + prescrição + alvos +
   comparação + dicas de execução dentro da estrutura prescrita.
3. **F3 — Guia do app.** Pacote `APP_GUIDE` + respostas de “onde/como” +
   links seguros; o modelo não inventa funcionalidade.
4. **F4 — Perguntas abertas de dados.** Recuperação por dois passes JSON,
   lista/comparação de corridas, histórico, provas e progresso. Tool calling
   só é reavaliado depois do eval da F4.
5. **F5 — Sugerir ajuste.** A IA propõe o intent e abre o fluxo de
   replanejamento existente; o motor avalia, o atleta confirma.
6. **Opcional — Ferramentas nativas.** Só se o longo prazo mostrar que o
   dois passes não cobre; a camada de pacotes permanece.

Cada fatia termina com testes, gates do AGENTS.md e atualização de
`PROGRESS.md`.

---

## 6. Decisões do usuário 0 (04/12/2026)

- A linha vermelha continua: a IA nunca altera treino, carga, pace ou plano
  sem o motor e a confirmação explícita.
- Podem ser enviados todos os dados de saúde cobertos pelo consentimento v4;
  a função deve ser mais ativa do que passiva.
- Números são permitidos na fala, desde que verificados e rotulados.
- O transporte da recuperação será **dois passes JSON** na F4 (decisão A);
  tool calling nativo fica para uma reavaliação depois do eval da F4. A F1
  não depende da escolha.
- A primeira fatia é a análise da última corrida.
- ADR e plano técnico aprovados para registro.

---

## 7. Referências

- `docs/archive/PLANO_COACH_LEITURA_AMPLIADA.md` — plano da F1.
- `docs/PRD_IA_COACH.md` — contrato e decisões do Coach.
- `docs/PRD_COACH_CHAT.md` — UX da conversa.
- `docs/SPORTS_SCIENCE.md` — regras e evidências que o motor emite.
- `core/domain/.../coach/CoachOpenAnswer.kt`, `CoachResponseValidator.kt`,
  `CoachFreeAnswerPrompt.kt`.
- `app/coach/CoachSources.kt`, `app/ui/coach/CoachViewModel.kt`,
  `app/ui/coach/CoachOpenFlow.kt`.
- `core/data/.../coach/CoachApi.kt`.
- `infra/coach-proxy/src/main/kotlin/com/meucoach/proxy/Main.kt`.
