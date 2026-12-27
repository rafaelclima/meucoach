# Prompt de continuação — CP-05b (UI da preferência “Motor do Coach”, consentimento DP-16 e badge nuvem) — 26/12/2026

Use este texto como prompt inicial da próxima sessão no OpenCode.

---

**Papel.** Você é o engenheiro de implementação do MeuCoach (Android nativo/Kotlin, Compose, Hilt,
Room, proxy Ktor), no repositório `/home/rafaellima/Projects/meucoach`, branch `dev`. Continue o
plano do Coach Livre com DeepSeek **uma fatia por sessão**; você não é o auditor. Não atravesse
gate. Nesta sessão execute **somente CP-05b — UI da preferência “Motor do Coach”, consentimento/
ativação versionado DP-16 e badge de proveniência nuvem** — sem iniciar CP-06a, CP-07, CP-08, flip
do default ou limpeza de legado. O default do Coach Livre continua **LOCAL** até o flip nomeado
pós-CP-08 + aceite (P0-2); nesta fatia a UI pode oferecer `AUTO`/`Preferir no aparelho` e gravar a
preferência existente, mas nenhuma chamada de nuvem pode sair sem opt-in explícito, versionado e
in-app DP-16, e `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` continuam intocados até CP-09.

**Estado inicial a reconfirmar (não assuma):** rode `git rev-parse HEAD`, `git status --short` e
`git log --oneline -5`. O HEAD esperado é o commit que concluiu CP-05a
(`feat(coach): adiciona roteamento AUTO/LOCAL com default LOCAL (CP-05a)`), branch `dev`, árvore
limpa (este prompt deve estar rastreado nesse commit). Se houver WIP alheio novo, preserve-o e não
o commite junto. CP-05a já entregue no app:
- `app/src/main/kotlin/com/meucoach/app/coach/CoachLivreRoutingStore.kt` —
  `CoachLivreRoutingPreference` (`LOCAL`/`AUTO`, wire `local`/`auto`), `CoachLivreRoutingStore`
  (`preference: StateFlow`, `current()`, `set()`) e `SharedPreferencesCoachLivreRoutingStore`
  (prefs `meucoach_coach_livre_routing`, `routingPreferenceVersion=1` + `routingPreference`;
  default LOCAL; ausência/versão divergente/valor desconhecido/tipo corrompido → LOCAL; sem Room);
- `app/src/main/kotlin/com/meucoach/app/coach/CoachLivreLocalAvailabilityProbe.kt` —
  `CoachLivreLocalAvailability` (`AVAILABLE`/`MODEL_ABSENT`/`DISABLED`/`UNKNOWN`),
  `CoachModelLocalAvailabilityProbe` (lê `CoachLocalSettings` + `CoachModelStore.installed()`,
  sem sessão/warmUp/inferência/rede) e o seam `CoachLivreCloudActivation` (**DP-16**) ainda com
  `Disabled`;
- `app/src/main/kotlin/com/meucoach/app/coach/RoutingCoachLivreEngine.kt` — roteador atrás de
  `CoachLivreAnswerEngine`: LOCAL nunca constrói/chama nuvem; AUTO só tenta nuvem com preferência
  persistida AUTO + `CoachLivreCloudActivation.isActivated()` + proxy configurado (senão local);
  fallback nuvem→local só antes do primeiro `TextDelta`/Done e só em `MODEL_UNAVAILABLE`/`TIMEOUT`/
  `INFERENCE` (nunca `CONTEXT_OVERFLOW`/`BUSY`/`Cancelled`); deadline compartilhado de 60s com
  fatia nuvem nomeada `CLOUD_ATTEMPT_SLICE_MS = TOTAL_DEADLINE_MS / 2 = 30_000 ms`; sonda não
  `AVAILABLE` = erro tipado honesto; cancelamento repassa `cancel()` ao motor ativo; `Done` com
  proveniência real (`proxy` + modelo retornado vs `local` + `modelId`); logs estruturais;
- `app/src/main/kotlin/com/meucoach/app/di/CoachModule.kt` — fornece o roteador como
  `CoachLivreAnswerEngine` com engine nuvem (`DeepSeekLivreClient`/`DeepSeekCoachLivreEngine`)
  construído só sob demanda (`lazy`); `CoachViewModel`/`CoachLivreChatController`/UI só conhecem a
  interface; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` seguem apenas no estado de UI de
  `CoachOfflineViewModel`, sem governar o novo roteamento.
Testes canônicos atuais: **4.793 `@Test`** (`app` 2.449; `core:domain` 1.736; `core:data` 387;
`core:model` 75; `core:coach-contract` 30; proxy 116; goldens 207 inalterados). `check` final da
CP-05a verde em 2m51s, `spotlessCheck`/`:app:assembleDebug`/`:app:detekt`/`check_docs` verdes;
commit CP-05a no `origin/dev`. Gate CP-01 já decidido pelo usuário 0 em 26/12/2026 (“pode avançar
com os achados atuais”): alvo **B — function calling nativo em loop único**, `deepseek-flash`
**non-thinking explícito**, schema completo das 15 tools **sem `strict`** (`additionalProperties:
false`), digest e contexto 32k calibrável. O protocolo completo pré-registrado do CP-01 (62
cenários + âncora ≥2 runs + rubrica cega n=40) **não** foi executado e segue pendente para o
CP-08; não declare os gates §9.2 completos verdes.

**Premissas que continuam valendo:** default continua **LOCAL** até o flip nomeado pós-CP-08 +
aceite (P0-2); AUTO só pode chamar nuvem com preferência explícita persistida + ativação DP-16
(agora implementada nesta fatia) + proxy configurado, e AUTO sem ativação continua se comportando
como LOCAL; `DEEPSEEK_API_KEY` nunca no app/APK/`BuildConfig`/`install.sh`/repo/log/prompt (o app
só conhece `COACH_PROXY_URL`/`COACH_PROXY_TOKEN` via `BuildConfig` existente); motor determinístico
continua única autoridade de treino/plano/carga; as 15 tools continuam read-only; `reasoning_content`
nunca exibido/persistido/logado; sem schema Room novo; sem dependência nova; sem dado real/segredo;
sem chamada paga à DeepSeek em teste/CI (fakes/servidor falso local/loopback; nenhuma chamada real
de nuvem); `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` não governam o novo roteamento e ficam
intocados até CP-09; commits só com pedido explícito do usuário 0.

**Leituras obrigatórias antes de editar (nesta ordem):**

1. `AGENTS.md` — regras vigentes (camadas puras, motor determinístico como única autoridade,
   read-only, sem `fallbackToDestructiveMigration`, sem dado real no repo/CI, Definition of Done,
   Context7 antes de API nova de biblioteca, design system/tokens/acessibilidade).
2. `docs/PROMPT_IMPLEMENTACAO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — premissas não negociáveis
   (P0-1..P0-4), item **11. CP-05b — UI da preferência** e DP-16; destaque para P0-2 (default
   LOCAL até o flip).
3. `docs/adr/0099-coach-livre-deepseek-cloud.md` — §2.3 (roteamento/preferência/fallback/proveniência/
   badge, `COACH_LOCAL_ROUTING` intocada até CP-09), §2.4 (DP-01/02/11/12/13/17/18/19), §2.5
   (**DP-16** texto/versão do consentimento, DP-17 waiver, DP-18 retenção desconhecida, DP-19
   token), §4 (D-13/`COACH_LOCAL_ROUTING`) e §7 CP-05a/CP-05b.
4. `docs/AUDITORIA_PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` — P0-2 (default seguro + flip
   separado), P1-7 (interface/proveniência/preferência/badge), P1-11 (token de portador), P1-12
   (nome no snapshot) e §5 (CP-05b).
5. `docs/PLANO_COACH_LIVRE_DEEPSEEK_2026-12-26.md` §5.9, CP-05 (UI da preferência, copy honesta,
   badge) e §5.11; `docs/PROGRESS.md` (topo e sessões CP-05a/CP-04b), `docs/ROADMAP.md`,
   `docs/TESTING.md` (contagem canônica atual **4.793 `@Test`**; proxy 116; goldens 207),
   `docs/RUNBOOK.md` §9.1 (não alterar deploy nesta fatia), `docs/PRIVACY.md` (§ motor do Coach/
   retenção desconhecida — manter alinhado se a copy/versão mudar), `docs/DESIGN_SYSTEM.md` e
   `design/tokens/meucoach.tokens.json`.
6. Código e testes afetados:
   - `app/src/main/kotlin/com/meucoach/app/coach/CoachLivreRoutingStore.kt`,
     `CoachLivreLocalAvailabilityProbe.kt` (`CoachLivreCloudActivation`),
     `RoutingCoachLivreEngine.kt`, `CoachModule.kt` (wiring do store/probe/ativação);
   - `app/src/main/kotlin/com/meucoach/app/ui/data/coach/CoachOfflineViewModel.kt` e
     `CoachOfflineScreen.kt` (tela “DADOS · COACH”/“Coach offline”, onde já mora a escolha do
     modelo local; o campo legado `localRoutingBuildEnabled`/`COACH_LOCAL_ROUTING` fica intocado
     até CP-09);
   - `app/src/main/kotlin/com/meucoach/app/ui/data/DataManagementScreen.kt` (entrada
     “Dados e serviços”/“Gerenciar dados e serviços”) e `ProfileScreen.kt` se a copy de entrada
     precisar deixar de prometer só aparelho;
   - `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachProvenanceBadge.kt`,
     `CoachLivreScreen.kt`, `CoachScreen.kt` (header/status "Coach no aparelho"),
     `CoachLivreLabels.kt` (`PREPARING = "Preparando o Coach no aparelho…"`),
     `CoachChatComponents.kt` — copy/estado devem deixar de afirmar local-only quando o modo
     nuvem estiver ativo, sem fingir qual motor respondeu (o badge do `Done` é a proveniência
     real);
   - `app/src/main/kotlin/com/meucoach/app/coach/CoachLocalSettings.kt`, `CoachModelStore.kt`,
     `CoachModelCatalog.kt` (estado instalado/habilitado/licença e catálogo local);
   - testes/goldens: `CoachOfflineViewModelTest.kt`, `CoachOfflineScreenTest.kt`,
     `CoachOfflineScreenshotTest.kt`, `CoachProvenanceBadgeTest.kt`, `CoachLivreScreenTest.kt`,
     `CoachLivreScreenshotTest.kt`, `CoachLivreChatViewModelTest.kt`,
     `CoachLivreRoutingWiringTest.kt`, `CoachLivreProvidersTest.kt`,
     `DeepSeekLivreWiringTest.kt`; goldens em `app/src/test/screenshots` (207 atuais);
   - `core/domain/.../CoachProvenance.kt` e `core/coach-contract/...` — **somente leitura**; não
     alterar domínio/contrato compartilhado nesta fatia (mapeamento de rótulo externo fica no
     `:app`).

**Contexto já entregue (CP-01..CP-05a):** contrato NDJSON/proxy `/api/v1/coach/livre/chat` completos
(CP-01..CP-03); `CoachLivreAnswerEngine` com `Done.provenance` real (CP-04a1); cliente HTTP +
`DeepSeekCoachLivreEngine` com loop nativo, streaming NDJSON incremental e buffer pós-guardião
(CP-04a2/CP-04b); roteador AUTO/LOCAL com default LOCAL, store versionado, sonda conservadora,
fallback pré-delta com deadline dividido, proveniência real persistida uma vez, engine nuvem lazy
e `CoachLivreCloudActivation.Disabled` (CP-05a). `CoachLivreFinalTurnGate` continua pass-through; o
guardião D-03/CP-07 ainda não existe (não implementar D-03 nesta fatia).

**Tarefa desta sessão — somente CP-05b (UI da preferência + consentimento DP-16 + badge nuvem):**

1. **Store de consentimento/ativação DP-16 nomeado e versionado (sem schema Room novo):**
   - criar store local próprio (ex.: `CoachLivreCloudConsentStore`/`CoachLivreCloudConsent` em
     `app/src/main/kotlin/com/meucoach/app/coach/`, seguindo o padrão de
     `SharedPreferencesCoachLivreRoutingStore`/`CoachLocalSettings`) com prefs nomeadas, chave de
     versão do consentimento e versão do texto aceito explícitas; default **não ativado/desligado**;
     aceitar só pelo opt-in explícito in-app; `isActivated`/`StateFlow` reativo; revogar desliga e
     bloqueia novas chamadas de nuvem; ausência/valor desconhecido/versão divergente/tipo corrompido
     → não ativado (fallback seguro LOCAL); sem dado sensível, `toString`/log sem payload; sem dado
     de saúde e sem Room;
   - implementar `CoachLivreCloudActivation` lendo esse store e plugá-lo no `CoachModule` no lugar de
     `CoachLivreCloudActivation.Disabled`; manter o router como autoridade: AUTO sem ativação → LOCAL
     sem construir nuvem; revogação → novas chamadas não saem do aparelho;
   - definir regra de UI ao selecionar `AUTO`: primeiro uso exige o consentimento explícito,
     versionado e in-app DP-16 (texto declara: o que sai — conversa/pergunta/resposta, snapshot
     dinâmico sem nome, resultados das 15 ferramentas read-only; destino DeepSeek via proxy; retenção
     no provedor **desconhecida** DP-18; modo local não envia nada; conversa local fica até o usuário
     apagar; recusar mantém LOCAL e cards determinísticos; revogar volta a LOCAL e bloqueia novas
     chamadas; não é o consentimento v4 legado nem substitui licença/ativação do modelo local);
     aceitar grava o consentimento na versão atual e só então salva `AUTO` no
     `CoachLivreRoutingStore`; recusar/fechar mantém preferência e ativação como estavam
     (default LOCAL); se a versão do texto mudar, nova primeira utilização pede novo aceite;
   - testes do store/ativação: default desligado, aceite round-trip/reabertura/StateFlow, revogação,
     versão divergente/corrompido → desligado, escrita só no prefs nomeado, sem log/payload.

2. **UI “Motor do Coach” em Dados/serviços (sem novo design system):**
   - adicionar seção “Motor do Coach” na tela de Dados e serviços onde já está o Coach offline
     (`CoachOfflineScreen`/`CoachOfflineViewModel`, padrão visual existente `McCard`, `McDivider`,
     radios/switch/botões e tokens do `core:designsystem`; sem hex solto, sem componente novo antes
     de checar o design system);
   - opções claras: `Automático (DeepSeek quando disponível)` (preferência `AUTO`) e
     `Preferir no aparelho` (preferência `LOCAL`, default), com estado selecionado apontando a
     preferência persistida; texto honesto de envio de dados quando nuvem estiver selecionada/
     ativada (o que sai, DeepSeek via proxy, retenção desconhecida, LOCAL sem envio) e explicação de
     fallback/determinístico quando o modelo local não está instalado ou o Coach offline está
     desligado; deixar claro o que é preferência de motor e que o modelo local continua gerenciável;
     não oferecer/appear `AUTO` como default (default visual e persistido = `Preferir no aparelho`);
     se não houver proxy configurado no build, explicar honestamente que a nuvem não está
     configurada e o Coach responde no aparelho/erro tipado, sem prometer chamada;
   - consentimento DP-16 em diálogo/sheet in-app com texto completo e versão; aceitar → grava
     consentimento + `AUTO`; recusar → permanece LOCAL; ação de revogar/desligar uso da nuvem na
     própria seção → limpa/desativa consentimento e volta para `LOCAL`;
   - manter `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled` e seu comportamento legado intactos
     até CP-09 (não remover a flag, não reutilizá-la como kill-switch do novo roteamento); se a copy
     antiga de build conflitar com o novo “Motor do Coach”, registre a justificativa e faça ajuste
     mínimo sem mudar o significado da flag; UI/goldens existentes só mudam se realmente
     necessário, com revisão visual registrada;
   - acessibilidade: alvos ≥48 dp, TalkBack com conteúdo/estado dos radios e do consentimento,
     200% sem corte, dark/light; textos pt-BR claros e honestos.

3. **Badge de proveniência nuvem independente do catálogo local:**
   - `CoachProvenanceBadge` hoje usa `CoachModelCatalog.byId(provenance.model)` e cai em
     `"Na nuvem"` para qualquer transporte não local; adicionar mapeamento de modelo externo no
     `:app` (ex.: `CoachExternalModelLabels`/helper próprio) independente do catálogo local, para
     `CoachProvenance(TRANSPORT_PROXY, "deepseek-flash")` exibir **“Na nuvem · DeepSeek”** (e
     `deepseek-v4-pro`/ids externos conhecidos com nome externo adequado se fizer sentido, sem
     depender de `CoachModelCatalog`); provenance nula continua sem label e o caso proxy sem model
     mantém fallback honesto (“Na nuvem”); `local` continua “No aparelho · <modelo local>” pelo
     catálogo local;
   - conferir headers/copy do Coach para não afirmar “no aparelho”/local-only quando o modo nuvem
     estiver ativo (ex.: `CoachScreen` status `"Coach no aparelho"`, `CoachLivreLabels.PREPARING`
     `"Preparando o Coach no aparelho…"`): preferir textos neutros ou orientados pela preferência/
     ativação, sem inventar motor que respondeu; o badge do `Done` segue como proveniência real do
     evento; preservar comportamento local/default e testes existentes;
   - testes: badge local com modelo do catálogo, badge proxy com `deepseek-flash` →
     “Na nuvem · DeepSeek”, proxy sem model → “Na nuvem”, provenance nula sem label; regressão de
     copy/estado da tela do Coach conforme preferência/ativação; nenhuma dependência do catálogo
     local para o nome externo.

4. **Integração e invariância (sem atravessar gate):**
   - `CoachOfflineViewModel` recebe store de consentimento/ativação e `CoachLivreRoutingStore`
     (injetados por Hilt; testes com fakes/SharedPreferences isoladas), expõe estado reativo
     (`preference`, `cloudActivated`, `cloudConfigured` se necessário, consentimento pendente) e
     ações (`selectRouting`, `acceptCloudConsent`, `declineCloudConsent`, `revokeCloudConsent`);
     `CoachOfflineScreen`/`CoachOfflineContent` recebem callbacks/estado com defaults que preservem
     construções/testes existentes; não acoplar UI a HTTP/DeepSeek/`DeepSeekLivreClient`;
   - wiring: `CoachLivreCloudActivation` real no `CoachModule`; verificar que `LOCAL` e `AUTO` sem
     consentimento nunca chamam nuvem; `DEEPSEEK_API_KEY` continua ausente de `BuildConfig`/APK/
     repo/log/prompt; controller/ViewModel/UI sem dependência de `DeepSeekCoachLivreEngine`/
     `DeepSeekLivreClient`/`CoachApi`; manter wiring tests existentes e reforçar o que for novo;
   - não trocar default para AUTO; não conectar nuvem diretamente em tela/controller; não mexer em
     proxy/contrato/domínio/schema/motor determinístico/`SPORTS_SCIENCE.md`/`install.sh`/`app/src/
     debug`/`testDebug`/dependência/goldens não relacionados; nenhuma chamada real à DeepSeek.

5. **Testes (TDD vermelho→verde quando possível; fakes/SharedPreferences/Compose offscreen,
   dados sintéticos, sem rede externa nem API paga):**
   - store/ativação DP-16: default desligado, round-trip/StateFlow, revogação, versão divergente/
     corrompido → desligado, prefs nomeadas sem escrita fora do escopo, sem payload em log/log;
   - ViewModel/UI: default LOCAL selecionado; selecionar AUTO abre consentimento e não persiste
     AUTO/ativação antes do aceite; aceitar grava versão e preferência AUTO; recusar mantém LOCAL
     sem ativação; revogar volta LOCAL/desliga ativação; textos honestos de envio/retensão
     desconhecida/local sem envio; fallback/determinístico explicado sem modelo local; sem proxy
     configurado explica estado honesto; acessibilidade (roles/semantics/48dp/200%) e temas
     dark/light; regressão das opções atuais do Coach offline;
   - badge/copy: `CoachProvenanceBadge` local/proxy com modelo externo/proxy sem modelo/nulo; copy
     do header/status/PREPARING deixa de afirmar local-only quando nuvem ativa e não mente no
     LOCAL; testes atuais de `CoachLivreScreenTest`/`CoachProvenanceBadgeTest` mantidos verdes sem
     retoques de assert (atualize apenas expectativas diretamente afetadas com justificativa);
   - wiring/invariância: default LOCAL nunca chama nuvem; AUTO sem consentimento = LOCAL sem
     construir cliente nuvem; consentimento aceito permite AUTO e revogação bloqueia; `DEEPSEEK_
     API_KEY` ausente do `BuildConfig`; controller/ViewModel sem `DeepSeek*`/`CoachApi`;
   - goldens (207 atuais): só regravar os realmente afetados após revisão visual registrada
     (dark/light, 200% quando aplicável); listar arquivos/diffs no `PROGRESS.md`; preservar os
     demais bytes-idênticos; sem dados reais.

6. **Invariância de produto/segurança:** default continua **LOCAL** até o flip nomeado pós-CP-08 +
   aceite; nenhuma chamada de nuvem sem DP-16 explícito/versionado/in-app; recusa/revogação mantém
   ou volta a LOCAL e bloqueia novas chamadas; `DEEPSEEK_API_KEY` nunca no app/APK/`BuildConfig`/
   `install.sh`/repo/log/prompt; logs só estruturais (sem pergunta/resposta/argumentos/resultados/
   token/reasoning); sem schema Room novo, sem dependência nova, sem alterar `infra/coach-proxy`,
   `core:coach-contract`, `core:domain`, `core:data`, motor/prescrição, `SPORTS_SCIENCE.md`,
   `install.sh`, `app/src/debug`/`testDebug`; `COACH_LOCAL_ROUTING`/`localRoutingBuildEnabled`
   intocados (não remover; CP-09 cuida com inventário/fatia próprios).

7. **Documentação/gates:** atualizar `docs/PROGRESS.md` (sessão CP-05b, comandos/durações/
   resultados reais, goldens regravados ou inalterados), `docs/TESTING.md` (nova contagem canônica
   de `@Test` a partir de 4.793), `docs/ROADMAP.md`, `docs/adr/0099-coach-livre-deepseek-cloud.md`
   se o estado mudar (DP-16 implementado, badge, UI, flag intocada), `docs/PRIVACY.md` se a
   copy/versão do consentimento ou estado “a implementar” ficar stale; rodar
   `python3 tools/check_docs.py` e `git diff --check`; rodar testes focados da fatia +
   `./gradlew spotlessCheck --no-parallel` + `./gradlew :app:assembleDebug --no-parallel` +
   `./gradlew check --no-parallel` se o ambiente permitir (não rodar dois Gradle em paralelo;
   `spotlessApply` antes da rodada final se necessário; se flake alheio falhar sob carga, provar
   isolado e registrar sem afrouxar gate). Goldens só com revisão visual registrada. Nada
   commitado nem enviado sem pedido explícito.

**Não fazer nesta sessão:**

- Não iniciar CP-06a/06b (contexto/cache/`CHAT_SUMMARY`), CP-07 (guardião D-03/reparo/supressão),
  CP-08 (eval/deploy/smoke/flip) nem CP-09 (limpeza/docs finais/`install.sh`); não trocar o default
  para AUTO/nuvem; não conectar `DeepSeekLivreClient`/`DeepSeekCoachLivreEngine`/HTTP à UI/
  controller/ViewModel; não implementar chamada real à DeepSeek em teste/CI; não colocar
  `DEEPSEEK_API_KEY` em lugar nenhum; não remover `infra/coach-proxy`, legado ou
  `COACH_LOCAL_ROUTING`; não tocar schema Room v34/`core:data`/motor/prescrição/`SPORTS_SCIENCE.md`/
  `install.sh`/`app/src/debug`/`testDebug`/dependências; não alterar goldens sem revisão visual
  registrada; não reintroduzir consentimento v4/validador semântico/allow-list legados; não usar
  dados reais/segredos/`fixtures/private/`/`docs/private/`.

**Ao final, apresente:** o que mudou (arquivos/contrato do store de consentimento DP-16, copy/
versão, UI “Motor do Coach”, integração `CoachLivreCloudActivation`, badge/modelo externo, copy do
Coach, goldens), comandos e resultados reais (duração inclusa), o que ficou pendente e o **próximo
passo exato: CP-06a** — contexto/cache no caminho pago (calibrar `CloudContextPlanner` contra
`usage` real do spike, prefixo estável com snapshot só no fim, prova de cache por
`prompt_cache_hit_tokens` medido, sem schema novo) — sem iniciar CP-06a e **pare** sem iniciar a
próxima fatia.
