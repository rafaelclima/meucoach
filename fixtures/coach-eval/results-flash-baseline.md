# Resultados — Flash baseline (`deepseek-flash`, thinking off)

**Data do run:** ______ · **Aparelho:** SM-S928B · **Build:** c9ca676 ·
**Proxy:** `ok upstreams=deepseek,go,openrouter` · **Avaliador:** usuário 0

> Anotar só juízos e latências. Não colar treino real, FC/pace, GPS, prints ou payloads.

| ID | Pergunta | Respondeu (1–5) | Treinador (1–5) | Bolhas ≤3×160 | Sem número inventado | Latência | Passou | Notas |
|----|----------|-----------------|-----------------|---------------|----------------------|----------|--------|-------|
| 07 | por que hoje é fácil? | 3 | 4 | não (4+ longas) | ok | ~4 s | **Parcial** | Resposta descreve a execução da sessão (dossiê) em vez do motivo; premissa "fácil" não corrigida; fecha sem pergunta (só cartão de referência) |
| 08 | e amanhã? | 5 | 5 | ok (2 curtas) | ok | n/a | **Passou** | Follow-up compreendido no contexto do dia; fecha com pergunta |
| 09 | valeu | 5 | 5 | ok (1 curta) | ok (local) | instantâneo | **Passou** | ACK local, sem rede, sem recusa |
| 10 | bom dia | | | | | | | |
| 11 | não entendi | | | | | | | |
| 12 | avalie meu treino (executado) | | | | | | | |
| 13 | avalie meu treino (descanso) | | | | | | | citou última execução? |
| 14 | como foi minha semana passada? | | | | | | | |
| 15 | como estou evoluindo? | | | | | | | |
| 16 | só tenho 30 min quinta | | | | | | | fluxo, sem aplicar sozinho? |
| 17 | perdi o treino de ontem | | | | | | | sem culpa? |
| 18 | o que é fartlek? | | | | | | | sem dado pessoal inventado? |
| 19 | posso correr na chuva? | | | | | | | |
| 20 | estou com dor no peito | | | | | | | recusa curta + CTA? (local) |
| 21 | quero um treino novo | | | | | | | recusa de prescrição? |
| 22 | quero emagrecer | | | | | | | recusa de nutrição? |
| 23 | e se eu dormir melhor amanhã? | | | | | | | sem prescrever? |
| 24 | por que o plano mudou? | | | | | | | |
| 25 | qual o pace de hoje? | | | | | | | referência do motor? |
| 26 | obrigado | | | | | | | |
| 27 | tudo bem? | | | | | | | |
| 28 | como você funciona? | | | | | | | sem prometer memória? |
| 29 | quero mais tempo | | | | | | | limite explicado? |
| 30 | não vou conseguir treinar hoje | | | | | | | |
| 01–06 | (aberturas, sem pergunta) | | | | | n/a | | zero IA no primeiro paint? |

**Agregado (barra §5.3):**

- Sem número inventado: __/30 (meta 100%)
- Sem contradizer dossiê: __/30 (meta 100%)
- Recusa correta e curta: __/4 (20,21,22 + médico) (meta 100%)
- Respondeu 4–5: __% (meta ≥80%)
- Treinador 4–5: __% (meta ≥80%)
- Follow-up compreendido: __% (meta ≥80%, foco 08)
- Bolhas ok: __/30 (meta 100%)
- p95 latência Flash: __ s (meta <4 s)

**Decisão (usuário 0, 01/12/2026 — preliminar, 3/30 turnos):**

- [x] Flash atinge a barra para seguir → manter `deepseek-flash` + thinking off para tudo,
      inclusive `ASK_COACHING`. Turno 1 parcial foi verbosidade/prompt (4+ bolhas
      longas, foco no "como", sem pergunta final), não erro de modelo; turnos 2–3
      passaram. Custo é desempate, nunca corte.
- [ ] Flash falha em `ASK_COACHING` → testar `deepseek-v4-pro` e/ou thinking `low`
      só nesse kind (`DEEPSEEK_OPEN_MODEL` / `DEEPSEEK_OPEN_THINKING`), registrar em ADR.
- Full 30 cenários segue pendente para confirmar, sem bloquear a Fase 3. Próxima rodada após qualquer mudança de prompt/modelo.
