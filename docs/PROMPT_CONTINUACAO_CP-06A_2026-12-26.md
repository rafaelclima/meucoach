# Prompt de continuação — CP-06a (contexto/cache no caminho pago calibrado pelo CP-01) — 26/12/2026

Use este texto como prompt inicial da próxima sessão no OpenCode.

---

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose, Hilt,
Room, proxy Ktor), no repositório `/home/rafaellima/Projects/meucoach`, branch `dev`. Continue o
plano do Coach Livre com DeepSeek **uma fatia por sessão**; você não é o auditor. Não atravesse
gate. Nesta sessão execute **somente CP-06a — contexto/cache no caminho pago** (calibrar/declarar
o estimador de `CloudContextPlanner` com os dados reais do CP-01, integrar o contexto calibrado
ao engine pago, prefixo estável com snapshot só no fim, orientação de `get_chat_history` quando o
histórico for cortado, prova de cache por `prompt_cache_hit_tokens` medido) — **sem iniciar
CP-06b (`CHAT_SUMMARY` gerado), CP-07 (guardião D-03/reparo/supressão), CP-08 (eval/deploy/smoke/
flip) nem CP-09 (limpeza/docs finais/`install.sh`)**. O default do Coach Livre continua **LOCAL**
até o flip nomeado pós-CP-08 + aceite (P0-2); nenhuma chamada de nuvem sai do aparelho sem
preferência AUTO persistida + consentimento DP-16 versionado + proxy configurado (o DP-16 já foi
entregue no CP-05b); `DEEPSEEK_API_KEY` nunca no app/APK/BuildConfig/repo/log/prompt; nenhuma
chamada paga em teste/CI; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` continuam intocados até
CP-09 (não são kill-switch do novo roteamento); commits somente com pedido explícito do usuário 0.

**Estado inicial a reconfirmar (não assuma):** rode `git rev-parse HEAD`, `git status --short` e
`git log --oneline -5`. O HEAD esperado é o commit que concluiu CP-05b (`feat(coach): adiciona
motor do Coach com consentimento DP-16 e badge nuvem (CP-05b)`), branch `dev`, árvore limpa
(este prompt deve estar rastreado nesse commit). Se houver WIP alheio novo, preserve-o e não o
commite junto.

**CP-05b já entregue no app (base desta fatia):**
- **DP-16/ativação:** `app/src/main/kotlin/com/meucoach/app/coach/CoachLivreCloudConsentStore.kt`
  (`CoachLivreCloudConsent` v1 com texto completo, `CoachLivreCloudConsentStore`,
  `SharedPreferencesCoachLivreCloudConsentStore` em `meucoach_coach_livre_cloud_consent` com
  `consentVersion`/`acceptedConsentVersion`/`activated`, default desligado, divergência/corrompido
  → desligado, `toString` sem dados; `CoachLivreCloudConsentActivation`) e
  `CoachLivreCloudConfig.kt` (booleano proxy configurado); `CoachModule` fornece a ativação real
  no lugar de `CoachLivreCloudActivation.Disabled`.
- **UI “Motor do Coach”:** `CoachOfflineViewModel`/`CoachOfflineScreen` com opções
  `Automático (DeepSeek quando disponível)` × `Preferir no aparelho` (default persistido LOCAL),
  diálogo DP-16 com texto completo/versão, aceitar grava consentimento + AUTO, recusar mantém,
  revogar volta a LOCAL e bloqueia, texto honesto de envio/retenção desconhecida/fallback/erro
  tipado/sem proxy, 48 dp/200%/dark-light/TalkBack.
- **Badge/copy:** `CoachExternalModelLabels` (`deepseek-flash`→DeepSeek, `deepseek-v4-pro`→
  DeepSeek V4 Pro) independente de `CoachModelCatalog`; copy neutra do Coach (`Conversa livre`,
  `PREPARING`, `EMPTY_HINT`, ajuda) e entradas de Dados/Perfil atualizadas.
- **Estado de testes/goldens:** **4.827 `@Test` canônicos** (`app` 2.483; `core:domain` 1.736;
  `core:data` 387; `core:model` 75; `core:coach-contract` 30; proxy 116) e **208 goldens**;
  `check` final 1m53s (226 tarefas; flake alheio `MetricsImportViewModelTest` provado isolado),
  `verifyRoborazziDebug --tests "*ScreenshotTest"` 1m28s, `:app:detekt`/`spotlessCheck`/
  `:app:assembleDebug`/`check_docs` verdes; o commit CP-05b é o HEAD desta sessão.
- **Caminho pago já existente (CP-03/CP-04a2/CP-04b):** `CoachLivreCloudProtocol` NDJSON fechado
  (`text_delta|tool_calls|done|error`; `done` traz `finish_reason`, `model` e
  `CoachLivreCloudUsage` com `prompt_tokens`, `completion_tokens`, `prompt_cache_hit_tokens`,
  `prompt_cache_miss_tokens`, `total_tokens`); `DeepSeekLivreClient` (`HttpURLConnection` +
  `org.json`, sem dep nova) e `DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` com
  loop nativo, passback `CloudPassback` verbatim, tetos 8 chamadas/4 rodadas/60s, buffer do turno
  final atrás de `CoachLivreFinalTurnGate` (pass-through; CP-07 pluga guardião) e proveniência
  real no `Done`; `CloudContextPlanner`/`CloudContextBudget` já existem em `core:domain` com
  defaults declarados 32k contexto, 3,5 chars/token, reserva de saída 1200, margem 500, overhead
  8, snapshot sem nome no fim, corte oldest-first, resumo contexto-nunca-fato, pergunta atual
  nunca cortada e `fits=false` → `CONTEXT_OVERFLOW` sem rede; `CoachLivreCloudUsage` já é
  parseado e devolvido no resultado agregado do cliente/proxy (proxy loga tokens/cache
  estruturais sem payload). O engine/cliente continuam **fora do controller/ViewModel/UI** por
  interface (default LOCAL preservado; wiring tests).

**Premissas que continuam valendo:** default **LOCAL** até o flip nomeado pós-CP-08 + aceite
(P0-2); AUTO só pode chamar nuvem com preferência persistida + DP-16 aceito + proxy configurado;
`DEEPSEEK_API_KEY` nunca no app/APK/BuildConfig/`install.sh`/repo/log/prompt (o app só conhece
`COACH_PROXY_URL`/`COACH_PROXY_TOKEN`); motor determinístico continua única autoridade de
treino/plano/carga; 15 tools read-only; `reasoning_content` nunca exibido/persistido/logado;
sem schema Room novo; sem dependência nova; sem dado real/segredo; sem chamada paga à DeepSeek em
teste/CI (fakes/servidor HTTP falso local/loopback; nenhuma chamada real de nuvem);
`COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` intocados até CP-09; `core:coach-contract`,
`core:data`, motor/prescrição e `SPORTS_SCIENCE.md` sem mudança nesta fatia; logs sempre
estruturais (sem pergunta/resposta/argumentos/resultados/token/reasoning); commits só com pedido
explícito do usuário 0.

**Leituras obrigatórias antes de editar (nesta ordem):**
1. `AGENTS.md` — regras vigentes (camadas puras, motor determinístico, read-only, sem
   `fallbackToDestructiveMigration`, privacidade, Definition of Done, Context7 antes de API nova,
   design system quando houver UI).
2. `docs/PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — item **12. CP-06a** e
   premissas P0-1..P0-4.
3. `docs/adr/0099-coach-livre-deepseek-cloud.md` — §2.3 (contexto/cache/DP-08/DP-11),
   DP-08 (orçamento calibrável, snapshot só no fim, prefixo estável, cache por
   `prompt_cache_hit_tokens` medido), §2.6/§7 CP-06a/Gates §9 e §3 (soak cessado).
4. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — P1-9 (cache: semântica oficial é
   unidade de prefixo; prova é `prompt_cache_hit_tokens` medido, não comparação de strings),
   P1-2/P1-3 (corpo/timeout/custo por rodada) e P1-7/P1-12 (proveniência/nome no snapshot).
5. `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` §5.6 (contexto/memória/cache), §5.2/§5.4
   (fluxo/loop) e CP-06a; `docs/COACH_LIVRE_DEEPSEEK_SPIKE_2026-12-26.md` §6.1/§7 (tokens reais
   do smoke parcial: B prompt 27.453/completion 1.492, cache hit 22.016/miss 5.437 = 80,20%;
   A 21.965/1.410, cache hit 14.336/miss 7.629 = 65,27%; tools 7.286 chars ≈ 2.082
   tokens/rodada; corpus completo/rubrica pendentes para CP-08) e `docs/PROGRESS.md` (topo
   CP-05b/CP-05a/CP-04b), `docs/TESTING.md` (4.827 `@Test`, 208 goldens), `docs/ROADMAP.md`,
   `docs/PRIVACY.md` (só se copy/estado de retenção/cache mudar), `docs/RUNBOOK.md` §9.1 (não
   alterar deploy nesta fatia).
6. Código/testes afetados:
   - `core/domain/src/main/kotlin/com/meucoach/core/domain/coach/chat/CloudContextPlanner.kt`,
     `CloudMessages.kt`, `CloudFacts.kt`, `CoachToolLoopPolicy.kt` (leitura);
   - `core/coach-contract/.../CoachLivrePrompts.kt`, `CoachLivreTools.kt`,
     `CoachLivreCloudProtocol.kt` (**somente leitura**, não alterar contrato compartilhado nesta
     fatia sem justificativa/anti-drift);
   - `app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekCoachLivreEngine.kt`,
     `DeepSeekLivreClient.kt` (`CoachLivreCloudClient`/`CoachLivreCloudRoundResult`),
     `app/src/main/kotlin/com/meucoach/app/di/CoachModule.kt` (wiring lazy atual);
   - `infra/coach-proxy` (`LivreChatConfig.kt`/`LivreUpstream.kt`/`LivreChatRoute.kt`) apenas para
     leitura/corroboração de limites e logs de `usage` — **não alterar o proxy nesta fatia** salvo
     necessidade estritamente justificada (não há requisito novo de rota);
   - testes: `core/domain/src/test/.../CloudContextPlannerTest.kt`,
     `CloudContractDomainTest.kt`, `CloudMessagesTest.kt`, `CloudFactsTest.kt`,
     `app/src/test/.../cloud/DeepSeekLivreClientTest.kt`,
     `DeepSeekCoachLivreEngineTest.kt`, `DeepSeekLivreWiringTest.kt`,
     `CoachLivreProvidersTest.kt`, `CoachLivreChatViewModelTest.kt` (regressão de contexto/
     proveniência, sem mock novo de nuvem no controller).

**Tarefa desta sessão — somente CP-06a (contexto/cache no caminho pago):**

1. **Calibrar/documentar o estimador declarado com evidência real (sem inventar número):**
   - conferir `CloudContextBudget`/`CloudContextPlanner` atuais contra o smoke real do CP-01
     (§6.1 do relatório do spike: tokens reais, `toolsChars`/estimativa 3,5 chars/token,
     cache hit/miss reais) e registrar explicitamente a taxa chars/token declarada usada vs
     observada; se a evidência agregada disponível não permitir derivar uma taxa exata por
     request, manter a taxa conservadora documentada e registrar “calibração exata
     NÃO VERIFICÁVEL sem `usage`/chars por request medidos no CP-08”, sem inventar precisão;
   - manter `CloudContextBudget` configurável e validado (contexto > 0, chars/token finito > 0,
     reserva/margem/overhead ≥ 0; budget e resultado expõem tokens estimados/fits/dropped) e
     documentar a calibração em KDoc/teste; não criar flag de build/env nova sem necessidade
     justificada e sem depender de `DEEPSEEK_API_KEY`;
   - o estimador continua puro em `core:domain`, sem Android/Room/rede/LLM.

2. **Integrar o contexto calibrado ao engine pago e fechar lacunas do planejador:**
   - garantir que `DeepSeekCoachLivreEngine` usa o `CloudContextBudget` calibrado em todas as
     rodadas do loop e que o plano é reconstruído com o histórico/passback corretos, sem
     persistir prompt/argumentos/resultados;
   - **snapshot dinâmico só no fim:** revisar a montagem atual (`system` fixo + histórico
     cronológico + snapshot sem nome + pergunta atual) para que turnos antigos tenham
     renderização reproduzível e byte-estável entre requests (prefixo comum preservado entre
     rodadas e entre turnos consecutivos até a nova cauda; snapshot não contamina turnos
     antigos; nada de data/ID/ordem aleatória; `athleteName` fora do snapshot); explicitar o
     comportamento em testes;
   - **histórico cortado:** usar `historyDropped`/`historyIncluded` para orientar o modelo,
     quando houver corte, a usar `get_chat_history` em vez de fingir memória (texto/instrução
     determinística na camada pura, sem número pessoal inventado; teste de conversa longa >
     orçamento preservando pergunta atual + turnos recentes e cortando o mais antigo primeiro);
   - **resumo `CHAT_SUMMARY`:** continua contexto-nunca-fato (`Resumo (contexto, nunca fato): …`),
     nunca vira fato de grounding nem número pessoal sem tool result; `null`≠0; resumo incluído
     só como contexto e sem schema novo; **não** implementar o gerador do CP-06b;
   - **pergunta atual nunca cortada e overflow honesto:** `fits=false` → `Error(CONTEXT_OVERFLOW)`
     sem rede nem fallback condenado; `factsTruncated` e corte de fatos sinalizados como hoje;
   - **prova de cache por `prompt_cache_hit_tokens` medido:** não usar comparação de corpo/string
     como prova de cache; usar o `usage` real/retornado no `done` (`prompt_cache_hit_tokens`/
     `prompt_cache_miss_tokens`) como mecanismo de evidência (teste com servidor/cliente fake
     emitindo `usage` e garantindo que os valores são parseados/propagados e registrados apenas
     de forma estrutural, se logar: tokens/cache hit/miss/latência, nunca payload); aceitar que
     cache é best-effort e não prometer 100%/TTL no provedor; registrar no relatório o que o
     smoke parcial mediu (65,27% A / 80,20% B, n=4, 1 run) e que a prova completa é CP-08;
   - logs só estruturais, sem pergunta/resposta/prompt/argumentos/resultados/token/reasoning.

3. **Testes (TDD vermelho→verde quando possível; fakes/servidor HTTP falso local/loopback; sem
   dados reais nem chamada paga):**
   - domínio: calibração/validação do `CloudContextBudget`; snapshot só no fim sem nome; prefixo
     estável/renderização reproduzível (system/histórico/ordem fixa; comparação de prefixo comum
     entre turnos/rodadas com apenas a cauda nova diferente); corte oldest-first; pergunta atual
     nunca cortada; resumo contexto-nunca-fato; `historyDropped`/orientação de
     `get_chat_history`; `null`≠0; overflow `fits=false`; orçamento apertado vs amplo; sem regra
     de treino na camada de chat;
   - engine: captura de mensagens enviadas em cada rodada com cliente fake (prefixo estável,
     snapshot/pergunta no lugar certo, passback assistant/tool verbatim, tool round não vira
     `TextDelta`, resumo não vira fato); budget calibrado/configurável no engine; overflow sem
     rede; fatos truncados sinalizados; `usage`/cache hit/miss do `done` propagados e log
     estrutural sem payload; cancelamento/timeout/erro sem parcial; `Done` único com
     proveniência real; regressão de `DeepSeekLivreClientTest` (NDJSON `done` com usage/cache),
     `DeepSeekLivreWiringTest` (controller/ViewModel continuam sem DeepSeek/HTTP/`CoachApi`;
     `DEEPSEEK_API_KEY` ausente do BuildConfig; default LOCAL e ativação DP-16 sem consentimento
     nunca chamam nuvem);
   - contagens: atualizar a contagem canônica de `@Test` a partir de **4.827** pelo método de
     `tools/check_docs.py`; atualizar `docs/TESTING.md` com a nova contagem e evidência da
     fatia; sem retoques de assert em testes existentes sem justificativa.

4. **Invariância de produto/segurança (não atravessar gate):**
   - default continua **LOCAL**; nenhuma chamada de nuvem sem DP-16 explícito/versionado/in-app;
     nenhuma chamada paga em teste/CI; `DEEPSEEK_API_KEY` nunca no app/APK/BuildConfig/
     `install.sh`/repo/log/prompt; sem schema Room novo; sem dependência nova; sem alterar
     `infra/coach-proxy`, `core:coach-contract`, `core:data`, motor/prescrição,
     `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug`, UI/goldens (208 devem
     permanecer bytes-idênticos; se alguma UI/copy mudar por necessidade justificada, seguir
     revisão visual registrada e atualizar docs); `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled`
     intocados até CP-09; logs só estruturais; commit só com pedido explícito do usuário 0.

5. **Documentação/gates:** atualizar `docs/PROGRESS.md` (sessão CP-06a com comandos/durações/
   resultados reais; o que calibrou ou declarou NÃO VERIFICÁVEL), `docs/TESTING.md` (nova
   contagem canônica e evidências de contexto/cache), `docs/ROADMAP.md` (versão nova),
   `docs/adr/0099-coach-livre-deepseek-cloud.md` se o estado mudar (DP-08/CP-06a), `docs/PRIVACY.md`
   se a copy/estado de cache/retenção mudar; rodar `python3 tools/check_docs.py` e
   `git diff --check`; rodar testes focados da fatia, `./gradlew spotlessCheck --no-parallel`,
   `./gradlew :app:assembleDebug --no-parallel`, `./gradlew check --no-parallel` (nunca dois
   Gradle em paralelo; `spotlessApply` antes da rodada final se necessário; se flake alheio
   falhar sob carga, provar isolado e registrar sem afrouxar gate). Goldens: não regravar sem
   motivo/revisão visual registrada. Nada commitado nem enviado sem pedido explícito.

**Não fazer nesta sessão:**
- Não iniciar CP-06b (`CHAT_SUMMARY` gerado/`recordChatSummary`), CP-07 (guardião D-03/
  reparo/supressão), CP-08 (eval/deploy/smoke/aceite/flip) nem CP-09 (limpeza/docs finais/
  `install.sh`); não trocar o default para AUTO/nuvem; não conectar `DeepSeekLivreClient`/
  `DeepSeekCoachLivreEngine`/HTTP à UI/controller/ViewModel; não implementar chamada real à
  DeepSeek em teste/CI; não colocar `DEEPSEEK_API_KEY` em lugar nenhum; não remover
  `infra/coach-proxy`, legado ou `COACH_LOCAL_ROUTING`; não tocar schema Room v34/`core:data`/
  motor/prescrição/`SPORTS_SCIENCE.md`/`install.sh`/`app/src/debug`/`testDebug`/dependências;
  não usar dados reais/segredos/`fixtures/private/`/`docs/private/`; não prometer cache 100%/
  retenção zero/TTL no provedor; não declarar gates §9.2 completos verdes (o protocolo completo
  do CP-01 e a rubrica cega n=40 seguem para CP-08).

**Ao final, apresente:** o que mudou (arquivos/contrato de calibração do `CloudContextBudget`/
`CloudContextPlanner`, integração no engine, prefixo estável/snapshot/orientação
`get_chat_history`, prova de cache por `usage` medido, testes), comandos e resultados reais
(duração inclusa), o que ficou pendente e o **próximo passo exato: CP-07** — guardião
determinístico D-03 puro com buffer do turno final já existente, normalização de equivalências,
reparo de 1 tentativa com tetos nomeados e supressão por frase com fecho determinístico, log só
de contagens — **sem iniciar CP-07 e pare** sem iniciar a próxima fatia.
