# Prompt de continuação — CP-00b (emendas coordenadas de docs) — 26/12/2026

Use este texto como prompt inicial da próxima sessão no OpenCode.

---

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose, Hilt,
Room, proxy Ktor), no repositório `/home/rafaellima/Projects/meucoach`, branch `dev`. Continue o
plano do Coach Livre com DeepSeek **uma fatia por sessão**; você não é o auditor. Não atravesse
gate. Nesta sessão execute **somente CP-00b (emendas coordenadas de docs — nenhum `.kt`)**.

**Estado inicial a reconfirmar (não assuma):** rode `git rev-parse HEAD`,
`git status --short` e `git log --oneline -5`. A árvore deve estar limpa após os commits do CP-00a
(plano, auditoria, prompt de implementação, ADR 0099 aceito em 26/12/2026 e diário em
`docs/PROGRESS.md`). Se houver WIP alheio novo, preserve-o e não o commite junto. O ADR 0099 já
foi aceito explicitamente pelo usuário 0; o soak D-05/D-13 foi formalmente cessado em 26/12/2026
(ver ADR 0099 §3). Nenhum código de produção deve ser tocado nesta sessão.

**Leituras obrigatórias antes de editar (nesta ordem):**

1. `AGENTS.md` (regras vigentes: camadas puras, motor determinístico como única autoridade,
   read-only, sem `fallbackToDestructiveMigration`, sem dado real no repo/CI, Definition of Done).
2. `docs/PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — especialmente as **premissas
   não negociáveis** (P0-1 a P0-4, modelo `deepseek-flash`, non-thinking explícito, `max_tokens`
   explícito, sem `top_p` em flash, denylist, sem schema novo) e o item **2. CP-00b**.
3. `docs/adr/0099-coach-livre-deepseek-cloud.md` (aceito em 26/12/2026: DP-01..DP-20, §§2–4
   supersessão por seção do ADR 0097, cessação do soak, relação com 0073/0051/0084/0078/0074 e
   lista de docs a emendar).
4. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` e
   `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` (correções P0/P1/P2 e §12; em divergência
   vale a auditoria/ADR 0099).
5. `docs/adr/0097-coach-livre-local-first-tools-open-chat.md` e ADRs relacionados
   (`0073`, `0051`, `0084`, `0078`, `0074`), `docs/PROGRESS.md` (topo), `docs/ROADMAP.md`,
   `docs/DECISIONS.md`, `docs/PRIVACY.md`, `docs/ARCHITECTURE.md`, `docs/RUNBOOK.md`,
   `docs/TESTING.md`, `docs/SPORTS_SCIENCE.md` (só conferir limites; **não muda**), e os PRDs
   `docs/PRD_IA_COACH.md`, `docs/PRD_COACH_CHAT.md`, `docs/PRD_IA_LOCAL.md`.
6. `tools/check_docs.py` (gate de consistência: Room v34, weekly-plan-v20, total de `@Test`,
   links locais e evidências DOI).

**Tarefa desta sessão — somente CP-00b (docs-only, sem `.kt`):**

Emendar com precisão, **sem reescrever docs inteiros e sem apagar histórico**, os documentos
coordenados listados no ADR 0099 §4 / prompt item 2:

- `AGENTS.md` §3.5/§3.6/§4/§5/§12: registrar o modo nuvem (DeepSeek via proxy existente) ao lado
  do local, consentimento/ativação de nuvem (DP-16), retenção no provedor desconhecida (DP-18),
  escopo da waiver single-tenant (DP-17), ameaça/rotação do token (DP-19), teto de custo por
  resposta (DP-20), logs sem payload, remoção/fim do critério de retirada de proxy/token (soak
  cessado), mantendo intactos autoridade do motor determinístico, 15 tools read-only, proibição de
  escrita, D-01/D-02, D-03 e D-06.
- `docs/PRIVACY.md`: modo nuvem com dados enviados (conversa, snapshot sem nome, resultados das
  tools read-only), retenção no provedor **desconhecida**, escolha local sem envio, export/delete/
  reset locais, logs sem payload; **sanear os trechos stale “a implementar”** do Coach Livre local
  já entregue (CL-01..CL-09), sem transformar o doc em texto jurídico publicado; registrar que
  publicação/distribuição exigirá revisão (DP-17/DP-18).
- Cabeçalhos/status/relação dos ADRs: `0097` (apontar as seções superseded pelo ADR 0099:
  §2.1, §2.2/D-05/D-13, D-04, D-10, D-13/`COACH_LOCAL_ROUTING`, sem apagar o histórico), `0073`
  (DeepSeek reativado em rota nova, não o contrato legado), `0051` (proxy stateless/produção,
  opt-in v4 substituído por DP-16, retenção desconhecida), `0084` (local volta a ser opção/
  fallback), `0078`/`0074` (já superseded pelo 0097; só menção).
- `docs/PRD_IA_COACH.md`, `docs/PRD_COACH_CHAT.md`, `docs/PRD_IA_LOCAL.md`: atualizar seções que
  afirmem local-only/sem rede/default local/remoção de proxy após soak; registrar modo nuvem
  opcional/AUTO somente após flip nomeado pós-CP-08 + aceite, consentimento DP-16, fallback local,
  flag e retenção desconhecida, sem inventar features já entregues.
- `docs/ARCHITECTURE.md`: arquitetura alvo da rota `/api/v1/coach/livre/chat` (NDJSON, proxy
  DeepSeek-only, modelo/tools/thinking/max_tokens pinados no servidor, interface
  `CoachLivreAnswerEngine`/proveniência real no `Done`, `CloudContextPlanner`, guardião D-03 com
  buffer, fallback pré-delta, sem schema novo); **sanear headers/trechos stale “a implementar”** do
  Coach Livre local; manter Room v34 e `weekly-plan-v20` que o `check_docs.py` verifica.
- `docs/DECISIONS.md`: nova revisão registrando o ADR 0099 aceito (DP-01..DP-20) e as emendas
  coordenadas, no formato/revisão histórica do arquivo.
- `docs/ROADMAP.md`: nova versão registrando auditoria recebida, ADR 0099 aceito (CP-00a),
  CP-00b concluído e próximos passos (CP-03-pre → CP-01), atualizando o item do plano Coach Livre
  que hoje diz “aguarda auditoria + ADR 0099”; registrar a cessação do soak onde aplicável.
- `docs/PROGRESS.md`: registrar a sessão CP-00b (objetivo, entregue, verificação com comandos e
  resultados, próximo passo exato), atualizar o header; preservar as sessões anteriores e a
  divergência de contagem de vereditos já registrada no CP-00a.
- `docs/RUNBOOK.md`: refletir o proxy como produção/rota nova planejada (envs, smoke
  `/health?probe=true`, deploy Dokploy como pré-condição do CP-08), deixando claro o que ainda é
  **a implementar no CP-03** (não afirmar rota/deploy já feitos) e sem valores secretos.
- `docs/TESTING.md` apenas se necessário; a contagem canônica atual é 4.631 `@Test` — não mudar
  sem testes; se editar, manter versão/data e `check_docs` verde.

**Não fazer nesta sessão:**

- Não tocar em `.kt`, testes, goldens, Gradle/build, schema/Room, motor, `SPORTS_SCIENCE.md`,
  dependências, `install.sh`, `docker-compose.yml`/`.env.example` do proxy (esses ficam para
  CP-03/CP-09 quando couber), nem chamar API paga/DeepSeek.
- Não iniciar CP-03-pre (correção de `verification-metadata.xml`/testes do proxy) nem CP-01
  (spike) nem qualquer código de produção; uma fatia por sessão.
- Não commitar sem pedido explícito do usuário 0; não ler/imprimir segredos, `.env` real,
  `fixtures/private/`, `docs/private/` ou dados reais de saúde.

**Higiene e relato:** números só de medição/comando real (se não mediu, diga **NÃO VERIFICÁVEL**);
logs sem payload; preservar histórico por seção; `python3 tools/check_docs.py` verde e
`git diff --check` limpo ao final; registrar comandos/resultados no `PROGRESS.md`. Ao final,
apresente o que mudou, o que ficou pendente e o próximo passo exato (CP-03-pre), e **pare** sem
iniciar a próxima fatia. Nenhum dado real no diff.
