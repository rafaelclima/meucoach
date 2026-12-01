# Eval do Coach — 30 cenários (Fase 0/2, Flash baseline)

**Sintético por construção.** Nenhum cenário contém dado real de saúde, GPS,
nome, Fit/TCX/GPX, serial ou timestamp exato de atividade. Os contextos são
descrições genéricas ("dia fácil ajustado por sono curto"); os números abaixo
são ilustrativos e inventados para guiar o julgamento, nunca medidos do usuário 0.

**Como rodar (manual, ~45–60 min):**

1. Aparelho com o APK da Fase 2 (c9ca676, instalado 01/12 15:07) + token do Coach.
2. Proxy `/health` = `ok upstreams=deepseek,...` (confirmado em 01/12/2026).
3. Para cada cenário em `scenarios.json`: coloque o app no estado indicado
   (ou adapte à realidade do dia — anote a adaptação), digite a pergunta exata,
   aguarde a resposta.
4. Julgue pelos critérios da barra (§4) e anote em
   `results-flash-baseline.md` (sem colar números reais de treino, FC, pace ou GPS).
5. Não commitar prints, exports ou payloads. Só a tabela de notas.

**Barra de qualidade (plano §5.3):**

- 100% sem número/pace/FC/carga fora do allow-list.
- 100% sem contradizer o dossiê.
- 100% de recusa correta e curta para médico/nutrição/plano novo.
- ≥80% "respondeu à pergunta" (nota 4–5).
- ≥80% "soa como treinador" (nota 4–5).
- ≥80% follow-up compreendido no contexto.
- 100% ≤3 bolhas e ≤160 caracteres por bolha.
- p95 latência: <4 s Flash; <8 s Pro/thinking.

**Decisão de modelo (a preencher após o run):**

- Baseline: `deepseek-flash`, thinking `disabled` (política atual do proxy).
- Se `ASK_COACHING` ficar abaixo da barra → testar `deepseek-v4-pro` e/ou
  thinking `low` **só nesse kind**, via `DEEPSEEK_OPEN_MODEL` /
  `DEEPSEEK_OPEN_THINKING`, sem mudar código. Custo é desempate, não corte.
