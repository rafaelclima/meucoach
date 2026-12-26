# ADR 0073 — DeepSeek como upstream direto do Coach

**Status:** Aceito e implementado no proxy em 2026-12-01; deploy no Dokploy pendente.
**Retirado do novo Coach por:** ADR 0097 (23/12/2026) — histórico: o Coach Livre daquela decisão era local-only; proxy/DeepSeek ficavam fora do novo fluxo do app.
**Reativado em rota nova por:** ADR 0099 (aceito em 26/12/2026; rota `/api/v1/coach/livre/chat` a implementar no CP-03) — a DeepSeek volta como upstream de uma rota nova DeepSeek-only do Coach Livre (não ressuscita o contrato legado `{kind}`/JSON/validador); modelo inicial `deepseek-flash` non-thinking explícito, chave só no servidor, proxy stateless.
**Data:** 2026-12-01
**Escopo:** `infra/coach-proxy` (roteamento de modelo, corpo da chamada, telemetria e alerta de orçamento). O app não muda.
**Relacionados:** ADR 0051 (proxy stateless), ADR 0063 (conversa aberta), plano `2026-12-01-coach-v2-deepseek.md`, PRD_COACH_CHAT v0.2.

---

## 1. Contexto

- O proxy já fala com dois alvos: Go (assinatura) e OpenRouter free. O app só conhece o contrato `{title, body, bullets[]}` e o `X-Coach-Token`.
- A API DeepSeek é compatível com OpenAI, usa `https://api.deepseek.com/chat/completions`, e oferece `deepseek-flash` (V4.1-Flash-1017) e `deepseek-v4-pro`.
- Preços de 01/12/2026 (por 1M tokens, off-peak/peak):
  - Flash: input miss US$ 0,15/0,30; cache hit US$ 0,003/0,006; output US$ 0,60/1,20.
  - Pro: input miss US$ 0,66/1,32; cache hit US$ 0,022/0,044; output US$ 1,98/3,96.
- O thinking vem **ligado por padrão** no DeepSeek, com esforço `high`. Para reescrever rationale curto, isso adiciona custo e latência sem necessidade.
- O payload representativo do Coach tem ~1.400 tokens de entrada e ~120 de saída; US$ 2 compram milhares de perguntas. O custo não é o gargalo; a qualidade é.
- O system prompt atual tem "Rafael" fixo; o app não envia nome. O DeepSeek não muda essa decisão de privacidade nesta fatia.

## 2. Decisão

### 2.1 DeepSeek direto, primeiro na cadeia

- Adicionar `DEEPSEEK_API_KEY`, `DEEPSEEK_URL` (default `https://api.deepseek.com/chat/completions`) e `DEEPSEEK_MODELS` (default `deepseek-flash`).
- Ordem da cadeia: **DeepSeek → Go → OpenRouter**. Cada alvo só entra se tiver chave.
- O app continua batendo no proxy; a chave nunca vai ao APK.

### 2.2 Política por kind, qualidade primeiro

- `EXPLAIN`, `REVIEW`, `ASK_SESSION`, `ASK_WEEK`, `ASK_PROGRESS`, `ASK_REVIEW`: modelo rotineiro (`DEEPSEEK_MODELS` primeiro) com thinking **desligado**.
- `ASK_COACHING` (free-answer): começa no mesmo modelo rotineiro; `DEEPSEEK_OPEN_MODEL` e `DEEPSEEK_OPEN_THINKING` permitem promover **só esse kind** para `deepseek-v4-pro` e/ou thinking `low`/`high`, sem mudar código.
- A decisão é por eval de qualidade (§4), não por preço. O custo é critério de desempate; não se corta qualidade para economizar token.
- O corpo DeepSeek envia `response_format: {"type":"json_object"}` e `thinking: {"type":"disabled"}` por padrão; quando habilitado, envia `thinking: {"type":"enabled"}` + `reasoning_effort`.
- Sem paralelismo no DeepSeek nesta fatia: um modelo por tentativa, fallback sequencial. O `free-answer` do Go mantém o race MiMo/GLM existente.

### 2.3 Telemetria e orçamento

- Log estruturado por chamada: `upstream`, `model`, `status`, `thinking`, `elapsedMs`, `promptTokens`, `completionTokens`, `cacheHitTokens`.
- Custo estimado por chamada DeepSeek com preços de pico (conservador): `estimateDeepSeekCostUsd`.
- `COACH_MONTHLY_BUDGET_USD` (default 10) cria um alerta **não bloqueante** em 80% e 100% do mês UTC. O proxy é stateless; o tracker é visibilidade operacional, não billing.
- Nunca logar payload, pergunta, texto de resposta, nome, GPS ou dado de saúde.

## 3. Alternativas consideradas

| Alternativa | Por que não |
|---|---|
| Continuar só no Go/OpenRouter | O usuário quer DeepSeek e o eval precisa de controle direto de modelo/thinking/preço |
| DeepSeek via OpenRouter | Adiciona um intermediário, não expõe o `thinking`/`usage` com a mesma clareza e mistura política de preço |
| V4-Pro como default | ~4x o custo sem evidência de ganho; o eval decide se `ASK_COACHING` precisa dele |
| Thinking ligado em tudo | Custo/latência altos para reescrita curta; o default é desligado |
| Chamar DeepSeek direto do app | Vazaria a chave no APK e quebraria o contrato/privacidade do proxy |

## 4. Consequências

- **Deploy:** adicionar `DEEPSEEK_API_KEY` no Dokploy e redeployar o proxy. Sem a chave, a cadeia continua com Go/OpenRouter.
- **Eval:** rodar os 30 cenários do plano com Flash/off; se `ASK_COACHING` falhar na barra, configurar `DEEPSEEK_OPEN_MODEL=deepseek-v4-pro` e/ou `DEEPSEEK_OPEN_THINKING=low` e reavaliar.
- **Custo:** medir `promptTokens`/`completionTokens` reais; o alerta de orçamento não bloqueia.
- **Privacidade:** o payload continua sem nome/GPS/timestamps; a pergunta digitada e o dossiê já são cobertos pelo consentimento v2. O contexto do dia no prompt fica para o ADR 0074 (consentimento v3).
- **Testes:** body DeepSeek, thinking, cadeia, política, usage/custo, budget e integração local com servidor HTTP falso.
- **Fora do escopo:** streaming, memória no prompt, troca de schema, mudança no motor.
