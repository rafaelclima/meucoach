# Prompt de continuação — CP-05a (roteamento AUTO/LOCAL sem UI) — 26/12/2026

Use este texto como prompt inicial da próxima sessão no OpenCode.

---

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose, Hilt,
Room, proxy Ktor), no repositório `/home/rafaellima/Projects/meucoach`, branch `dev`. Continue o
plano do Coach Livre com DeepSeek **uma fatia por sessão**; você não é o auditor. Não atravesse
gate. Nesta sessão execute **somente CP-05a — roteamento AUTO/LOCAL com default LOCAL até o flip
nomeado pós-CP-08 + aceite (P0-2)** — roteador de motores atrás de `CoachLivreAnswerEngine`, store
de preferência nomeado **sem schema Room novo** (chave/default/migração), sonda de disponibilidade
local **sem disparar inferência condenada**, divisão explícita do deadline nuvem→local no fallback
(**só antes do primeiro delta visível**, P0-1), proveniência real (`proxy` + modelo retornado vs
`local`) persistida uma vez e disposição de `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled`
conforme ADR 0099 §4 — **sem CP-05b/UI**, sem mudar default para AUTO, sem tocar proxy/contrato
compartilhado/domínio/schema/motor determinístico/`SPORTS_SCIENCE.md`/`install.sh`/`app/src/debug`/
`testDebug`/dependência nova/goldens.

**Estado inicial a reconfirmar (não assuma):** rode `git rev-parse HEAD`, `git status --short` e
`git log --oneline -5`. O HEAD esperado é o commit que concluiu CP-04b
(`feat(coach): ... (CP-04b)`), branch `dev`, árvore limpa (este prompt pode estar não rastreado —
preserve-o sem commitar). Se houver WIP alheio novo, preserve-o e não o commite junto. Se o CP-04b
ainda estiver na árvore sem commit (a sessão anterior não commitou por instrução), leia o diff e
preserve-o; não refaça nem commite sem pedido explícito. CP-04b já entregue no app:
`app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekLivreClient.kt`
(`CoachLivreCloudClient.send(messages, remainingMs, onEvent = {})` com streaming NDJSON incremental
linha a linha em `Dispatchers.IO`, `HttpURLConnection` + `org.json`, eventos
`text_delta|tool_calls|done|error` entregues em ordem por callback, parser estrito sem
`reasoning_content`/campo
desconhecido, timeouts/deadline/cancelamento/erros tipados sem corpo/token/prompt/args) e
`DeepSeekCoachLivreEngine.kt` atrás de `CoachLivreAnswerEngine` (loop nativo de CP-04a2 preservado;
`text_delta` do turno final acumulado em memória sem `Generating`/`TextDelta`/`Done`, gate
`CoachLivreFinalTurnGate` chamado no `stop` com texto completo + `CloudGroundingFacts`, depois
`Generating` → `TextDelta`s locais determinísticos em fronteira de palavra (limite 12 chars,
surrogate-safe) → um `Done` com `provenance = TRANSPORT_PROXY` + `model` real do `done`; texto de
rodada de tool nunca vira `TextDelta`; erro/timeout/parse/finish_reason anormal/cancelamento no meio
do streaming vira `Error`/`Cancelled` sem `TextDelta`/`Done`/parcial; seam suprimindo para vazio vira
erro tipado). `DeepSeekCoachLivreEngine`/`DeepSeekLivreClient` continuam **fora** do
DI/controller/`CoachViewModel`/UI; `CoachModule.provideCoachLivreEngine` continua entregando o
`CoachLivreEngine` local como `CoachLivreAnswerEngine` `@Singleton`; default segue LOCAL. Testes
canônicos atuais: **4.758 `@Test`** (`app` 2.414; `core:domain` 1.736; `core:data` 387;
`core:model` 75; `core:coach-contract` 30; proxy 116; goldens 207 inalterados). `check` final da
CP-04b verde em 3m02s, `spotlessCheck`/`:app:detekt`/`assembleDebug`/`check_docs` verdes; sem
commit. Gate CP-01 já decidido pelo usuário 0 em 26/12/2026 (“pode avançar com os achados atuais”):
alvo **B — function calling nativo em loop único**, `deepseek-flash` **non-thinking explícito**,
schema completo das 15 tools **sem `strict`** (`additionalProperties:false`), digest e contexto 32k
calibrável. O protocolo completo pré-registrado do CP-01 (62 cenários + âncora ≥2 runs + rubrica
cega n=40) **não** foi executado e segue pendente para o CP-08; não declare os gates §9.2 completos
verdes.

**Premissas que continuam valendo:** default do Coach Livre continua **LOCAL** até o flip nomeado
pós-CP-08 + aceite (P0-2); nesta fatia o app **não** deve passar a usar a nuvem por default no
caminho real — AUTO só pode escolher nuvem se houver preferência explícita persistida pelo usuário
e consentimento/ativação DP-16 (que é CP-05b/UI; na ausência dele, default LOCAL/nuvem desligada);
`DEEPSEEK_API_KEY` nunca no app/APK/`BuildConfig`/`install.sh`/repo/log/prompt (o app só conhece
`COACH_PROXY_URL`/`COACH_PROXY_TOKEN` via `BuildConfig` existente); o motor determinístico continua
a única autoridade de treino/plano/carga; as 15 tools continuam read-only; `reasoning_content`
nunca é exibido/persistido/logado; sem schema Room novo; sem dependência nova; sem dado
real/segredo; sem chamada paga à DeepSeek em teste/CI (usar fake engine/servidor HTTP falso
local/loopback); commits só com pedido explícito do usuário 0.

**Leituras obrigatórias antes de editar (nesta ordem):**

1. `AGENTS.md` — regras vigentes (camadas puras, motor determinístico como única autoridade,
   read-only, sem `fallbackToDestructiveMigration`, sem dado real no repo/CI, Definition of Done,
   Context7 antes de API nova de biblioteca).
2. `docs/PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — premissas não negociáveis
   (P0-1..P0-4) e o item **10. CP-05a — Roteamento sem UI**; destaque para **P0-1** (fallback só
   antes do primeiro delta visível; TTFT = tempo até o primeiro texto final pós-guarda) e **P0-2**
   (default LOCAL até o flip pós-CP-08 + aceite).
3. `docs/adr/0099-coach-livre-deepseek-cloud.md` — §2.3 (interface de engine, `DeepSeekCoachLivreEngine`,
   buffer do turno final P0-1, proveniência real), §2.4 (DP-05/06/07/09/11/13/14), §2.6, §4
   (disposição de `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled`) e §7 CP-05a/CP-05b.
4. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — P0-1 (buffer/fallback pré-delta),
   P0-2 (default seguro + flip separado), P1-7 (interface/proveniência/preferência/sonda local/
   divisão de deadline subespecificadas), P1-11 (token de portador), P1-12 (nome no snapshot) e §5.
5. `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` §5.1/§5.2/§5.9/§5.10 e CP-05a; `docs/PROGRESS.md`
   (topo e sessões CP-04b/CP-04a2/CP-04a1), `docs/ROADMAP.md`, `docs/TESTING.md` (contagem canônica
   atual **4.758 `@Test`**; proxy 116; goldens 207) e `docs/RUNBOOK.md` §9.1 (não alterar deploy
   nesta fatia).
6. Código e testes afetados:
   - `app/src/main/kotlin/com/meucoach/app/coach/litert/CoachLivreAnswerEngine.kt` (contrato
     `modelId`/`warmUp`/`cancel`/`answer`), `CoachLivreEngine.kt` (engine local; `Done.provenance`
     local), `CoachLivreResultRenderer.kt`;
   - `app/src/main/kotlin/com/meucoach/app/coach/cloud/DeepSeekLivreClient.kt` e
     `DeepSeekCoachLivreEngine.kt` (engine/cliente de nuvem já prontos; não reescrever streaming/
     buffer; integrar via roteador sem acoplar UI a HTTP);
   - `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachLivreChatController.kt` e
     `CoachViewModel.kt` (consomem `CoachLivreAnswerEngine`; persistir `event.provenance` real;
     cancelar/erro sem persistir parcial; retry sem novo `YOU`; não acoplar a DeepSeek/HTTP);
   - `app/src/main/kotlin/com/meucoach/app/di/CoachModule.kt`, `app/src/main/kotlin/com/meucoach/app/di/AppModule.kt`
     e `app/build.gradle.kts` (wiring atual do engine local, `COACH_PROXY_URL`/`COACH_PROXY_TOKEN`/
     `COACH_LOCAL_ROUTING`); store de preferência nomeado pode seguir o padrão de
     `CoachModelStore`/`FileCoachModelStore`/`CoachLocalSettings` em `app/src/main/kotlin/com/meucoach/app/coach/`;
   - `app/src/main/kotlin/com/meucoach/app/ui/data/coach/CoachOfflineViewModel.kt` e
     `CoachOfflineScreen.kt` (único uso atual de `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled`;
     disposição conforme ADR 0099 §4, sem UI nova — CP-05b é a UI da preferência);
   - `app/src/test/kotlin/com/meucoach/app/coach/cloud/DeepSeekLivreClientTest.kt`,
     `DeepSeekCoachLivreEngineTest.kt`, `DeepSeekLivreWiringTest.kt`,
     `app/src/test/kotlin/com/meucoach/app/ui/coach/CoachLivreChatViewModelTest.kt`,
     `CoachLivreScreenTest.kt`, `CoachLivreProvidersTest` e testes de `CoachOfflineViewModel` como
     regressão (sem mudar UI/goldens nesta fatia);
   - `core/coach-contract/.../CoachLivreCloudProtocol.kt` e `core/domain/coach/chat/Cloud*` —
     **somente leitura**; não alterar contrato compartilhado/domínio nesta fatia.

**Contexto já entregue (CP-01 + CP-02 + CP-03 + CP-04a1 + CP-04a2 + CP-04b):**

- Contrato NDJSON fechado, plano de contexto/passback/fatos e proxy `/api/v1/coach/livre/chat`
  completos (CP-01..CP-03).
- `CoachLivreAnswerEngine` (`modelId`, `warmUp`, `cancel`, `answer` em `Flow<CoachLivreEvent>`) com
  `Done(text, trace, factsTruncated, provenance)`; engine local `CoachLivreEngine` implementa a
  interface e emite `CoachProvenance(TRANSPORT_LOCAL, modelId)`; controller persiste
  `event.provenance` sem derivação fixa (CP-04a1).
- `DeepSeekLivreClient` + `DeepSeekCoachLivreEngine` com loop nativo, streaming NDJSON incremental
  e buffer do turno final pós-guardião (CP-04a2/CP-04b), fora de DI/controller/UI; default LOCAL.
- `CoachLivreFinalTurnGate` é seam pass-through; o guardião D-03/CP-07 ainda não existe (não
  implementar D-03 nesta fatia).

**Tarefa desta sessão — somente CP-05a (roteamento AUTO/LOCAL sem UI):**

1. **Store de preferência nomeado (sem schema Room novo):**
   - criar store local nomeado (ex.: `CoachLivreRoutingPreference`/`CoachLivreRoutingStore` em
     `app/src/main/kotlin/com/meucoach/app/coach/` ou padrão equivalente do repo, justificando
     escolha) com chave/versão explícitas, default **LOCAL** (nuvem desligada) até o flip nomeado
     pós-CP-08 + aceite; persistência em `SharedPreferences`/arquivo do app (não Room, sem
     `fallbackToDestructiveMigration`, sem dado sensível); migração/valores desconhecidos →
     fallback seguro LOCAL; exposição reativa (`StateFlow`/observável) ou leitura injetável para
     testes determinísticos; `toString`/log sem payload sensível;
   - mapear `LOCAL`/`AUTO` (preferência de runtime) sem confundir com `COACH_LOCAL_ROUTING` de
     build; default LOCAL de fábrica e em store ausente/corrompido; teste de round-trip, default,
     migração e ausência de escrita em disco fora do escopo.
2. **Sonda de disponibilidade local sem inferência condenada:**
   - definir sonda nomeada que responde se o engine local está disponível para responder
     (modelo instalado/habilitado via `CoachModelStore`/`CoachLocalSettings`, sem abrir sessão,
     sem `warmUp`, sem inferência condenada e sem chamar nuvem), com estados tipados e conservadores
     (desconhecido/ausente = indisponível para fallback); nunca logar path/hash/segredo;
   - testes da sonda (instalado/habilitado, ausente, leitura falha, não dispara backend/warmUp).
3. **Roteador AUTO/LOCAL atrás de `CoachLivreAnswerEngine` (sem UI):**
   - implementar componente/roteador que seleciona o motor a partir da preferência persistida:
     - **LOCAL**: sempre engine local (não constrói/chama cliente nuvem; nenhum request HTTP);
     - **AUTO** (quando habilitado por preferência explícita futura): tenta nuvem seguindo o
       fallback apenas **antes de qualquer `TextDelta` visível** (P0-1). Em erro/timeout/parse/
       `MODEL_UNAVAILABLE`/`CONTEXT_OVERFLOW`? (definir e documentar quais falhas fazem fallback
       conservador sem violar P0-1/D-03) antes do primeiro delta visível, faz fallback para o
       local **se a sonda local disser disponível**, com **divisão explícita do deadline total**
       (ex.: reservar fatia nomeada para a tentativa nuvem e o restante para o local; nunca
       estourar `CoachToolLoopPolicy`/deadline total; testar com relógio fake);
     - **depois do primeiro `TextDelta` visível** (ou de `Done`), falha/cancelamento **não** troca
       de motor nem emite parcial de outro motor: erro tipado/cancelado, sem retry silencioso;
     - cancelamento cooperativo repassa `cancel()` ao motor ativo e interrompe fallback;
     - `Done` sempre carrega a proveniência real do motor que respondeu (`proxy` + `model`
       retornado do `done` vs `local` + `modelId` local), persistida uma vez pelo controller;
     - AUTO com local indisponível e nuvem falhando antes de delta deve terminar em erro tipado
       honesto (não fingir sucesso nem usar motor não disponível); AUTO sem consentimento/ativação
       de nuvem continua se comportando como LOCAL (default seguro; DP-16 é CP-05b);
     - manter `Mutex`/BUSY, tetos/rodadas/deadline/cancelamento existentes; logs só estruturais
       (motor escolhido, fallback, motivo tipado, latência, status; nunca pergunta/resposta/
       argumentos/resultados/token/reasoning);
   - wiring: `CoachModule` passa a fornecer o roteador como `CoachLivreAnswerEngine`; `CoachViewModel`/
     `CoachLivreChatController` continuam dependendo só da interface e não conhecem HTTP/DeepSeek;
     engine local e engine nuvem continuam isolados; UI/goldens inalterados nesta fatia.
4. **Disposição de `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` (ADR 0099 §4):**
   - documentar e implementar a disposição conforme ADR 0099 §4/§7: a flag de build não governa
     o novo roteamento (hoje só alimenta estado de UI em `CoachOfflineViewModel`); decidir com
     justificativa se permanece intocada até CP-09 (preferido pelo ADR) ou se é reutilizada como
     kill-switch nomeado, sem remover `infra/coach-proxy`/legado/`COACH_LOCAL_ROUTING`; se tocar
     `CoachOfflineViewModel`/goldens, só com justificativa e sem mudar UI/goldens nesta fatia
     (preferir manter UI intacta e registrar disposição nos docs/testes);
   - testes de wiring/invariância: default LOCAL nunca chama nuvem; `DEEPSEEK_API_KEY` ausente de
     `BuildConfig`/APK/repo; controller/ViewModel sem dependência de `DeepSeekLivreClient`/
     `DeepSeekCoachLivreEngine`/`CoachApi` (preservar wiring tests existentes).
5. **Testes (TDD vermelho→verde quando possível; fakes/servidor HTTP falso local/loopback, dados
   sintéticos, sem rede externa nem API paga):**
   - store: default LOCAL, round-trip, valor desconhecido/corrompido → LOCAL, sem Room/schema novo;
   - sonda local: instalado/habilitado, ausente/desconhecido, falha de leitura, sem `warmUp`/
     inferência/rede;
   - roteador: LOCAL usa local e nunca chama nuvem; AUTO usa nuvem quando disponível e persiste
     proveniência proxy+model; AUTO com nuvem falhando **antes** do primeiro delta faz fallback
     local com deadline dividido e proveniência local; falha **após** primeiro `TextDelta` não
     troca de motor, não emite texto de outro motor, termina em `Error`/`Cancelled` sem `Done`
     parcial; cancelamento durante nuvem/local propaga e não cai em fallback; sonda indisponível
     não executa inferência condenada; `CONTEXT_OVERFLOW`/`BUSY`/timeout/erros tipados mapeados;
     `Done` uma vez com proveniência real; logs estruturais sem payload/token;
   - controller/ViewModel: regressão de persistência de proveniência real (`proxy` vs `local`),
     cancelamento/erro sem persistir `COACH`/trace parcial, retry sem novo `YOU`, `partialText`
     pós-buffer; sem mudar goldens (207) nem telas;
   - manter todos os testes existentes verdes sem retoques de assert; se flake pré-existente
     falhar sob carga, prove isolado e registre sem afrouxar gate; sem chamada de nuvem real.
6. **Invariância de produto/segurança:** default do Coach Livre continua **LOCAL** (nuvem não é
   default; AUTO só com preferência explícita futura e sem consentimento/ativação DP-16 nesta
   fatia); nenhuma UI nova/CP-05b; `DEEPSEEK_API_KEY` nunca no app/APK/`BuildConfig`/`install.sh`/
   repo/log/prompt; nenhum payload em log (só estrutura); sem schema Room, sem dependência nova,
   sem alterar `infra/coach-proxy`, `core:coach-contract`, `core:domain`, `core:data`, motor/
   prescrição, `SPORTS_SCIENCE.md`, `install.sh`, `app/src/debug`/`testDebug`; goldens 207
   inalterados.
7. **Documentação/gates:** atualizar `docs/PROGRESS.md` (sessão CP-05a, comandos/durações/
   resultados reais), `docs/TESTING.md` (nova contagem canônica de `@Test` a partir do baseline
   **4.758**), `docs/ROADMAP.md` e ADR 0099 se o estado mudar; rodar
   `python3 tools/check_docs.py` e `git diff --check`; rodar os testes focados da fatia +
   `./gradlew spotlessCheck --no-parallel` + `./gradlew :app:assembleDebug --no-parallel` e
   `./gradlew check --no-parallel` se o ambiente permitir (não rodar dois Gradle em paralelo; se um
   teste alheio flaky falhar sob carga, provar isolado e registrar sem afrouxar gate).
   `spotlessApply` antes da rodada final se necessário. Nada commitado sem pedido explícito.

**Não fazer nesta sessão:**

- Não implementar CP-05b (UI da preferência em Dados/serviços, consentimento DP-16 de primeira
  utilização, badge “Na nuvem · DeepSeek”, textos de envio, goldens/TalkBack), CP-06a/06b
  (calibração de contexto/cache/`CHAT_SUMMARY`), CP-07 (guardião D-03/reparo/supressão) nem CP-08
  (eval/deploy/smoke/flip). Não alterar `infra/coach-proxy`, `core:coach-contract`,
  `core:domain/coach/chat/Cloud*`, `install.sh`, `app/src/debug`/`testDebug` ou dependências.
- Não trocar o default para nuvem/AUTO; não conectar diretamente `DeepSeekLivreClient`/
  `DeepSeekCoachLivreEngine` ao `CoachViewModel`/`CoachLivreChatController`/UI; não colocar
  `DEEPSEEK_API_KEY` no app/APK/`BuildConfig`/`install.sh`/repo/log/prompt; não remover
  `infra/coach-proxy`, legado ou `COACH_LOCAL_ROUTING`; não tocar `core:data`/schema Room v34/
  motor determinístico/prescrição/`SPORTS_SCIENCE.md`; não alterar goldens/UI.
- Não usar dados reais de saúde, não ler/imprimir `.env` real/segredos/`fixtures/private/`/
  `docs/private/`, não chamar API paga/DeepSeek em CI ou teste; não logar payload/token/
  `reasoning_content`; não reintroduzir validador semântico/allow-list legados.
- Não atravessar o gate CP-05a/CP-05b: pare ao final desta fatia sem iniciar CP-05b.

**Ao final, apresente:** o que mudou (arquivos e contrato do roteador/store/sonda/fallback
pré-delta/deadline/proveniência/disposição da flag), comandos e resultados reais (duração
inclusa), o que ficou pendente e o **próximo passo exato: CP-05b** — UI da preferência em
Dados/serviços (“Motor do Coach”), consentimento/ativação versionado DP-16 de nuvem, texto honesto
de envio de dados, badge “Na nuvem · DeepSeek”/modelo externo independente do catálogo local,
goldens só com revisão visual registrada, dark/light, 200%, TalkBack — sem iniciar CP-06a e
**pare** sem iniciar a próxima fatia.
