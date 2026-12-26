# ADR 0074 — Contexto do dia no Coach e consentimento v3

**Status:** Aceito e implementado em 01/12/2026 (Fase 2: thread do dia + contexto + parser conversacional).
**Emendado parcialmente por:** ADR 0078 (04/12/2026) — consentimento v4 cobre
pacotes de fatos read-only (corrida completa, plano, prescrições, saúde e guia);
o contexto do dia e o histórico continuam válidos.
**Substituído no novo fluxo por:** ADR 0097 (23/12/2026) — conversa contínua local entre dias;
consentimento v4 de nuvem fica só no legado durante a migração. **Nota (ADR 0099, 26/12/2026):** já
superseded pelo ADR 0097; nada é reaberto além da menção — o consentimento v4 legado não retorna
e o modo nuvem novo exige DP-16.
**Data:** 2026-12-01
**Escopo:** `core:domain/coach` (parser + `ChatTurns` + `CoachFreeAnswerPrompt`/`CoachRecentTurn`),
`core:data/coach` (payload), `infra/coach-proxy` (histórico como mensagens),
`app/ui/coach` (thread do dia, histórico por dia, consentimento v3). Sem schema,
sem motor, sem ciência, sem dependência nova.
**Relacionados:** ADR 0051 (proxy stateless), ADR 0056 (input livre), ADR 0057
(respostas de sessão), ADR 0063 (conversa aberta), ADR 0073 (DeepSeek),
plano `2026-12-01-coach-v2-deepseek.md` Fase 2, `PRD_COACH_CHAT` v0.3.

---

## 1. Contexto

A aba Coach tinha conversa sem continuidade:

- as trocas digitadas viviam só em `_exchanges` (memória do `ViewModel`) e o
  que persistia em `chat_turns` aparecia só no sheet "Nossa conversa",
  newest-first, como arquivo — não como thread;
- fechar e reabrir o app perdia a conversa de hoje do feed;
- o modelo recebia só a pergunta atual + dossiê do motor, sem as últimas
  mensagens do dia — "e amanhã?" depois de "por que hoje é fácil?" não tinha
  assunto;
- "valeu", "obrigado", "bom dia", "ok" e "não entendi" caíam em
  `OUT_OF_SCOPE` e recebiam o parágrafo de recusa médica/nutrição, que é
  para tema médico/nutrição/pedido de plano novo;
- o consentimento v2 cobria resumo + pergunta digitada + dossiê, mas não o
  histórico do dia como contexto.

O plano Fase 2 pede: thread do dia persistida e reidratada, histórico por dia,
contexto do dia no prompt com consentimento explícito e porteira
conversacional que não medicaliza "valeu".

## 2. Decisão

### 2.1 Thread do dia (2a)

- `ChatTurns.todayTurns(turns, today, zone)` (domínio puro): só `YOU` + `ANSWER`
  do dia no fuso do perfil, em ordem ascendente. Explicação, revisão e resumo
  mantêm seus cards/sheets e nunca entram na thread.
- `ChatTurns.groupByDay(turns, zone)`: dias recentes primeiro, turnos de cada
  dia em ordem — base do sheet "Conversas anteriores".
- `ChatTurns.recentOfDay(turns, today, zone, max=4)`: últimos 4 da thread de
  hoje para o prompt, nunca cruzando dias.
- `CoachViewModel.todayTurns`: `combine(consented, observeTurns, today, zoneId)`;
  sem consentimento, vazio. Revogar limpa via `clearAll`; a thread some junto.
- `_exchanges` fica só para o que está em voo. A tela mostra a thread
  persistida (excluindo o que já está em `_exchanges` via
  `filterPersistedThread`) + os exchanges em ordem, logo após o anexo do dia
  e antes dos cards. A abertura do dia continua cabeçalho efêmero, nunca
  mensagem persistida.
- "Conversas anteriores": sheet agrupado por data, somente leitura + apagar
  (bloco e item). Exclui o dia atual (que está no feed). A copy diz que é
  arquivo local e que o Coach não promete lembrar de tudo — sem prometer
  memória do modelo.

### 2.2 Contexto do dia no prompt e consentimento v3

- `CoachConsentStore.CONSENT_VERSION = 3`. A copy diz que a IA recebe a
  pergunta atual, as últimas mensagens do dia e um resumo do treino e da
  prontidão; sem nome e sem mapa. Um grant v2 não cobre o novo payload.
- `CoachRecentTurn(Speaker YOU|COACH, text)`: texto sanitizado, ≤500 chars
  (`FreeInputParser.MAX_CHARS`); `fromTurn` mapeia `YOU` → pergunta e `ANSWER`
  → título + corpo, ignorando o resto. `CoachFreeAnswerPrompt.recentTurns`:
  no máximo 4, só do dia, oldest-first.
- `HttpCoachApi.payload` envia `recentTurns: [{role: "you"|"coach", text}]`.
- Proxy: `recentTurnMessages(payload)` converte para `user`/`assistant` e
  insere entre o system e o payload atual, em DeepSeek e OpenRouter,
  mantendo `{title, body, bullets[]}` e os guardrails. Malformado é ignorado,
  nunca quebra a chamada; nada é logado.
- `SYSTEM_FREE_ANSWER` cita o histórico para follow-ups ("e amanhã?").
- Revogar continua apagando `chat_turns` e bloqueando chamadas; TTL 90/180 e
  export/delete preservados. Sem nome, GPS ou timestamps exatos no payload.

### 2.3 Porteira conversacional

- Novos intents locais, sem rede: `SMALL_TALK` (bom dia/boa tarde/oi) →
  "Opa! Bora ver o treino de hoje?"; `ACK` (valeu/obrigado/ok/fechado) →
  "Valeu! Bom treino.". "Valeu" nunca recebe a recusa médica.
- "Não entendi" (e "não sei", "como assim", "repete") → `ASK_CLARIFY`, com
  uma pergunta de volta. A recusa médica (`OUT_OF_SCOPE`) fica só para tema
  médico/nutrição/pedido de plano novo.
- Follow-up curto só com dia ("e amanhã?") → `ASK_SESSION` com o dia
  resolvido, usando o contexto da sessão do dia em vez do dossiê aberto.
  Com `recentTurns`, "e amanhã?" após "por que hoje é fácil?" entende o
  assunto sem número novo.

## 3. Alternativas avaliadas

| Alternativa | Por que não |
|---|---|
| Manter `_exchanges` como fonte do feed | Reabrir perde a conversa; o arquivo newest-first não é thread |
| Incluir `EXPLAIN`/`REVIEW`/`SUMMARY` na thread de hoje | Duplica os cards que já estão na tela; a thread é conversa (`YOU`+`ANSWER`) |
| Enviar o dia inteiro ou dias anteriores no prompt | Expõe mais texto de saúde e quebra o "só do dia"; 4 turnos cobrem o follow-up |
| Enviar nome/GPS/timestamps para personalizar | Viola a privacidade minimizada; o nome vive só no cabeçalho local |
| Tratar "valeu" como `OUT_OF_SCOPE` genérico | Medicaliza agradecimento; a recusa longa é para tema médico/nutrição/plano |
| Novo schema para thread/contexto | `chat_turns` v22 já tem tudo; consentimento v3 é preferência local, sem migração |

## 4. Consequências

- Fechar e reabrir preserva a conversa de hoje; o dia anterior vai para
  "Conversas anteriores". Nenhum relatório automático no primeiro paint.
- "Valeu" recebe resposta curta e humana; recusa médica só para tema médico.
- "E amanhã?" funciona no contexto do dia/dossiê + `recentTurns`.
- Eval de 30 cenários e teste dos 3 turnos ("por que hoje é fácil?" → "e
  amanhã?" → "valeu") passam a exigir o contexto; sem ele, o follow-up falha.
- Testes: parser (small talk/ack/clarify/follow-up), `todayTurns`/agrupamento/
  `recentOfDay`, payload com `recentTurns`, proxy com histórico, VM (thread,
  reopen, recent, 3 turnos), tela (timeline, sem duplicata, histórico por dia).
- Fora do escopo: Fase 3 (chips/hierarquia), streaming, Pro/thinking para
  `ASK_COACHING` (decide o eval), memória longitudinal além do dia.
