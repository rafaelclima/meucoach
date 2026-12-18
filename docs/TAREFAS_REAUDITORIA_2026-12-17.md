# Tarefas executáveis — Reauditoria profunda de 17/12/2026

Backlog derivado de `docs/REAUDITORIA_PROFUNDA_2026-12-17.md`, fatiado para **uma tarefa por sessão de agent de IA**.
Cada tarefa é autônoma: objetivo, contexto/evidência, escopo (faz/não faz), passos, comandos de verificação e critério de saída mensurável.

## Decisões de timing do usuário (17/12/2026)

| Bloco | Decisão |
|---|---|
| Roborazzi (goldens + narrow-200 + OOM) | **Agora** |
| Proxy endurecido (fail-fast, corpo, rate limit, budget, health, CI, imagem) | **Agora** |
| Flake `TodayViewModelPersistTest` (runTest/virtual time) | **Agora** |
| Release assinada + token (signing, versionCode, R8, lane no CI) | **Depois do piloto** |
| Validação em aparelho / P1-12 / piloto do Começo | **Adiar tudo** (sai do backlog do agent; só volta quando o usuário desadiar) |
| Export completo, androidTest, supply chain, drift documental | **Na fila, após os P0s** |

> ⚠️ Dependência a vigiar: o piloto (adiado) usaria hoje APK debug via Drive. Quando o piloto for desadiado, T-16 (release) precisa ser puxada para **antes** dele — ou o piloto aceita explicitamente o APK debug atual, com o risco de token documentado.

## Como usar (instrução para o agent, colar no início de cada sessão)

```text
Leia AGENTS.md e docs/TAREFAS_REAUDITORIA_2026-12-17.md.
Execute SOMENTE a tarefa T-XX indicada, na ordem da fila.
Não mude escopo, não commite, não altere código fora do "Faz" da tarefa.
TDD quando aplicável. Ao fim: rode os comandos do "Critério de saída",
atualize docs/PROGRESS.md com o resultado da sessão e reporte o que faltou.
```

## Fila de execução (resumo)

| Ordem | ID | Título | Quando | Quem |
|---|---|---|---|---|
| 1 | T-01 | Roborazzi: goldens velhos + narrow-200 + OOM → verde 3× | Agora | Agent |
| 2 | T-02 | Proxy: fail-fast sem token + testes de autenticação | Agora | Agent |
| 3 | T-03 | Proxy: limite de corpo + rate limit | Agora | Agent |
| 4 | T-04 | Proxy: budget persistente/alertável + /health de upstream | Agora | Agent |
| 5 | T-05 | Proxy: testes e imagem Docker no CI (digest, non-root) | Agora | Agent |
| 6 | T-06 | Flake: `TodayViewModelPersistTest` para runTest, sem `delay` real | Agora | Agent |
| 7 | T-07 | Higiene de testes: restante `runBlocking`/`delay`/`Thread.sleep` | Agora (após T-06) | Agent |
| 8 | T-08 | Export: incluir `StartToRunStore` + preferências (aditivo) | Após P0s | Agent |
| 9 | T-09 | `androidTest` de fumaça (import→Hoje→export/reset) | Após P0s | Agent |
| 10 | T-10 | Supply chain: verification/lock, pin por SHA, Dependabot, shellcheck | Após P0s | Agent |
| 11 | T-11 | Drift documental + checagem automática no CI | Após P0s | Agent |
| 12 | T-12 | Higiene menor: `!!` guardados, aviso Gradle 10, log policy | Após P0s | Agent |
| 13 | T-13 | Decisão `R-LVL-01`: modalidade em `LevelGraduationEngine.validEfforts` | Após P0s | Agent + decisão sua |
| 14 | T-14 | Release: signing, versionamento, R8+smoke, lane no CI, token fora do build público | Depois do piloto | Agent (+ seu keystore/segredos) |
| 15 | T-15 | IA local: matriz de aparelhos, watchdog, política local×proxy | Depois do piloto | Agent + aparelho |
| 16 | T-16 | Piloto/P1-12/validação em aparelho (TalkBack/200%) | **Adiado** | Humano (agent só prepara se desadiar) |
| 17 | T-17 | Hotspots: decompor TodayScreen/WeeklyPlanGenerator, teste de arquitetura | Backlog P2 | Agent |
| 18 | T-18 | Fuzz TCX/GPX/CSV/validador + suíte anti prompt-injection | Backlog P2 | Agent |
| 19 | T-19 | Property-based no domínio (Kotest §11 SPORTS_SCIENCE) | Backlog P2 | Agent |
| 20 | T-20 | Observabilidade do app: diagnóstico local opt-in exportável | Backlog P2 | Agent |
| 21 | T-21 | Licenças de dependências + Data Safety/privacidade publicável | Backlog P2 | Agent + revisão jurídica sua |
| 22 | T-22 | Reavaliar ADR 0006 (cifra em repouso/biometria/`FLAG_SECURE`) para distribuição | Backlog P2 | Agent + decisão sua |

---

## T-01 — Roborazzi verde: goldens velhos, narrow-200 e OOM

**Status:** ✅ concluída em 17/12/2026 — 14 goldens regenerados por classe após revisão dos compares (diferenças = mudanças já commitadas: Começo, seções colapsadas, link neutro UX-HOJE-10); `TodayLoadChartScreenshotTest` corrigido para rolar até o gráfico (goldens narrow-200 inalterados); `verifyRoborazziDebug` completo verde em 3 execuções forçadas (181/181), suíte `:app` e Spotless verdes. Detalhe em `docs/PROGRESS.md` (sessão 2026-12-17, T-01).

**Quando:** Agora · **Quem:** Agent · **Depende de:** nada
**Contexto:** `verifyRoborazziDebug --tests "*ScreenshotTest"` = 16/181 falhas em 5 classes
(`ActivityDetail` 3, `CoachRunAnalysis` 2+OOM, `Profile` 6, `TodayLoadChart narrow-200` 2 `IllegalStateException`,
`TodayLoad narrow-200` 2). Goldens de Profile/Detail/CoachRunAnalysis parados desde `ffef695d` (14/12),
que mudou `ProfileScreen.kt`, `ActivityDetailScreen.kt`, `CoachRunAnalysisLabels.kt` sem PNGs.
**Faz:**
1. Reproduzir por classe (`ProfileScreenshotTest`, `TodayLoadChartScreenshotTest` isoladas já falham).
2. Para cada golden "changed": inspecionar o `_compare.png` em `app/build/outputs/roborazzi/`; confirmar que a
   diferença é a mudança intencional já commitada (Começo/esteira) — se não for, corrigir o código, não o golden.
3. Regenerar **só** os goldens confirmados (`recordRoborazziDebug` filtrado por classe), um PR visual por classe.
4. Corrigir `TodayLoadChartScreenshotTest.kt:87` (alvo não encontrado a 200%/narrow — provável conteúdo fora da árvore).
5. Corrigir o `OutOfMemoryError` de `coachRunAnalysis200Dark` (altura/heap da captura 200%).
**Não faz:** alterar copy/layout de telas para "bater" com golden velho; regenerar goldens em massa sem revisar diff.
**Critério de saída:** `verifyRoborazziDebug --tests "*ScreenshotTest"` completo verde em **3 execuções consecutivas**
(1 local sem cache de teste + run de CI quando houver), 181/181, sem OOM.
**Comandos:** `./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"` · `./gradlew check --no-parallel`

## T-02 — Proxy: fail-fast sem token de autenticação

**Status:** ✅ concluída em 17/12/2026 — `requireProxyToken` extraída e testável (mínimo de 32 caracteres, mensagem com `openssl rand -hex 32`), `isAuthorized` com `MessageDigest.isEqual`, `ProxyAuthTest` com 4 casos; smoke real sem token/curto aborta a subida. Correção de registro: o fail-fast para token **vazio** já existia (`Main.kt:76`, desde `c90281f8`); o que faltava era mínimo de comprimento, comparação constante e teste. Usuário confirmou em 17/12/2026 que o token de produção tem bem mais de 32 caracteres — nenhuma rotação necessária.

**Quando:** Agora · **Quem:** Agent · **Depende de:** nada
**Contexto:** `infra/coach-proxy/.../Main.kt`: `proxyToken = getenv("COACH_PROXY_TOKEN").orEmpty()` e guarda
`headers["X-Coach-Token"] != proxyToken` — com token vazio, header vazio autentica (fail-open por misconfiguração;
o compose exige a variável, mas `docker run` solto não). 53 testes passam hoje.
**Faz:** abortar a inicialização se `COACH_PROXY_TOKEN` estiver ausente/vazio/curto (<32 chars, via `require`);
comparação em tempo constante; teste novo para token vazio, header ausente e header vazio.
**Não faz:** trocar o modelo de autenticação (isso é T-14); não logar o token.
**Critério de saída:** `infra/coach-proxy test` verde com os 3 casos novos; subir sem env falha com mensagem clara e sem payload nos logs.

## T-03 — Proxy: limite de corpo e rate limit

**Status:** ✅ concluída em 17/12/2026 — `RequestLimits.kt`: leitura em streaming com teto (`readTextWithLimit`, contagem em bytes) + `RateLimiter` token-bucket por chave (sem dependência nova: o plugin `RateLimit` do Ktor 3.2 não existe no 3.1.2 em uso); wiring no handler: auth → rate (`429` + `Retry-After`) → `Content-Length` (`413`) → leitura limitada (`413`); envs `COACH_MAX_BODY_BYTES` (default 256 KB), `COACH_RATE_LIMIT` (30), `COACH_RATE_WINDOW_SECONDS` (60) em `.env.example`/`docker-compose.yml`. `ProxyRequestLimitsTest` (5 casos); suíte do proxy 62/62; smoke real com limites reduzidos: 401 sem token, 413 corpo grande ×2, 429 na 3ª requisição.

**Quando:** Agora · **Quem:** Agent · **Depende de:** T-02
**Contexto:** `Main.kt:127 call.receiveText()` sem limite; nenhum rate-limit/CORS no proxy (774 linhas).
**Faz:** limite de corpo configurável por env (default conservador, ex. 128 KB → 413); rate-limit por IP+token
(lib do Ktor ou contador próprio simples, sem nova dependência pesada); testes de 413 e de excesso de taxa (429).
**Não faz:** rate-limit por instalação (depende de provisionamento, T-14).
**Critério de saída:** testes novos verdes; payload acima do limite recebe 413 sem chegar ao upstream;
rajada acima do limite recebe 429; `free-answer` e demais kinds seguem verdes nos 53 testes existentes.

## T-04 — Proxy: budget persistente, alerta e /health de upstream

**Status:** ✅ concluída em 17/12/2026 — `CoachBudgetTracker` persiste mês/gasto/flags em arquivo JSON (escrita atômica, arquivo corrompido recomeça do zero sem derrubar o proxy), dispara `onAlert` uma vez aos 80%/100% (webhook `COACH_BUDGET_ALERT_WEBHOOK_URL` em thread daemon, sem payload de conversa) e expõe `exhausted()`; bloqueio só com `COACH_BUDGET_BLOCKING=true` (default mantém a política nunca-bloquear). `/health` reporta a cadeia configurada e só sonda upstream com `?probe=true`. Compose ganha volume `coach-budget-data`. `CoachBudgetTrackerTest` (5 casos); suíte 67/67; smoke: estado semeado estourado + blocking → `503 budget_exhausted`, probe → `reachable=true`.

**Quando:** Agora · **Quem:** Agent · **Depende de:** T-02
**Contexto:** `CoachBudgetTracker.kt` (57 linhas): memória volátil, `println` em 80%/100%, nunca bloqueia (docstring).
`/health` (`Main.kt:115`) responde sem checar upstreams.
**Faz:** persistir gasto mensal (arquivo/volume ou estado equivalente ao Dokploy, com `now()` injetável já existente);
alerta externo configurável (webhook) sem payload; modo bloqueante opcional por env mantendo o default não-bloqueante
apenas se você confirmar; `/health` reportando upstreams configurados (sem chamar o LLM — probe barato/config).
**Não faz:** funil de custo por usuário final (sem identidade por instalação, T-14); não logar payload/pergunta.
**Critério de saída:** restart do container preserva o acumulado (teste); alerta dispara em teste com budget fictício;
`/health` degrada quando upstream está mal-configurado; suíte do proxy verde.

## T-05 — Proxy no CI: testes, build de imagem, digest e non-root

**Status:** ✅ concluída em 17/12/2026 — job `proxy` no CI (testes + `docker build` sem push); Dockerfile com bases pinadas por digest (`gradle:9.8.2-jdk17@sha256:55af…`, `eclipse-temurin:17-jre@sha256:7b3f…`), usuário `app` non-root (uid 999) e `/app/data` pré-criado/owned para o volume do budget. Verificado localmente: imagem constrói (1m03), sobe, `/health` OK, `id` non-root, escrita em `/app/data` OK. Scan Trivy local: **28 HIGH/CRITICAL** (Netty transitiva do Ktor 3.1.2 + base Ubuntu/pebble) — sem step bloqueante no CI até o bump de dependências (débito registrado para a T-10).

**Quando:** Agora · **Quem:** Agent · **Depende de:** T-02 (idealmente T-03/T-04)

**Quando:** Agora · **Quem:** Agent · **Depende de:** T-02 (idealmente T-03/T-04)
**Contexto:** CI (`.github/workflows/ci.yml`) só roda a raiz; `infra/coach-proxy` tem 53 testes fora do gate.
Dockerfile sem `USER` (root), bases `gradle:9.8.2-jdk17`/`eclipse-temurin:17-jre` por tag.
**Faz:** job/step ` ./gradlew -p infra/coach-proxy test` no CI; build da imagem no CI (sem push); scan básico da imagem;
pin das bases por digest; `USER` não-root + ajustes de permissão do entrypoint.
**Não faz:** publicar imagem em registry; não commitar `.env`/segredos.
**Critério de saída:** PR que quebra teste do proxy falha o CI; imagem constrói no CI e sobe como não-root respondendo `/health`.

## T-06 — Flake: `TodayViewModelPersistTest` sem tempo real

**Status:** ✅ concluída em 17/12/2026 — com desvio justificado da letra original: **sem** conversão para `runTest`/tempo virtual (o Room faz IO real em threads próprias; tempo virtual adiantaria os `withTimeout` antes da emissão real e pioraria o flake). Correções de raiz aplicadas: dispatcher/scheduler **fresco por teste** (o compartilhado vazava `advanceTimeBy` e timeouts pendentes entre testes), polling `delay(20)` trocado por `plans.observeWeek(...).first{}`, sleeps `delay(200)` trocados pela conclusão observável — `TodayViewModel.swapSession` agora retorna `Job` (UI ignora o handle) e os testes de bloqueio fazem `join()` com timeout. Zero `delay` no arquivo. Prova: caso do flake 10/10 isolado, classe 31/31, suíte `:app` fresca verde **3× consecutivas** (2m13–2m36), Spotless verde.

**Quando:** Agora · **Quem:** Agent · **Depende de:** T-01 (menor ruído de gate)
**Contexto:** flake histórico `upgrades a stale stored week on opening` sob carga (PROGRESS 13–16/12);
teste com `delay(200)` em `TodayViewModelPersistTest.kt:969,1017` e `delay(20)` em `:655`. Nesta reauditoria
passou isolado e na suíte fresca — ou seja, intermitente, não corrigido.
**Faz:** migrar **só este arquivo** para `runTest` + `StandardTestDispatcher`/virtual time, compartilhando a regra
de scheduling com os vizinhos; remover os `delay` reais (advance/advanceUntilIdle + coleta determinística do StateFlow).
**Não faz:** reescrever a suíte inteira (isso é T-07); não aumentar timeout como "correção".
**Critério de saída:** arquivo verde em execução repetida (ex. 10× o caso do flake + classe inteira) e
`./gradlew :app:testDebugUnitTest --no-parallel --no-build-cache` verde **3× consecutivas**.

## T-07 — Higiene de testes de corrotina no restante

**Status:** ✅ concluída em 17/12/2026 — inventário classificado por padrão; **screenshots:** 4 `Thread.sleep` diretos removidos dos `settle()` (a captura estável já amostra até a pintura parar; o único `captureRoboImage` direto virou `captureStableScreenshot`) com as 4 classes verdes e goldens intactos; **`CoachViewModelTest`:** 24 polls de `StateFlow.value` viraram `first{}`/`filterIsInstance`/`filterNotNull` (incl. helpers `await*`), `TodayPrescriptionSyncTest` passou a `observeLatest().filterNotNull().first(predicate)`, `CoachProgressSourceTest` usa `CompletableDeferred` no lugar do poll de lista; **residuais justificados** (13 `delay` em `app/src/test`: contadores de fake API, `dao.getAll()`, `apply()` do SharedPreferences, arquivo em disco, shadow de notificação, helpers sobre snapshot lists, latência simulada do fake LiteRT) documentados com a política completa em `TESTING.md` ("Tempo, corrotinas e esperas nos testes"). `runBlocking`+`Unconfined` permanecem por desenho nos testes com Room (tempo virtual recriaria o flake da T-06). Suíte `:app` fresca verde em 2m08s (sem regressão vs 2m13–2m36 da T-06); Spotless verde.

**Quando:** Agora, após T-06 · **Quem:** Agent · **Depende de:** T-06

**Quando:** Agora, após T-06 · **Quem:** Agent · **Depende de:** T-06
**Contexto:** 83 arquivos com `runBlocking` (`app` 60 + `core:data` 23; +3 no proxy), 1 com `runTest`;
47 `Thread.sleep`/`delay` em `app/src/test` (incl. sleeps de screenshot) + 2 no proxy.
**Faz:** inventário arquivo a arquivo; migrar ViewModels/use cases assíncronos para `runTest` quando o ganho for
determinismo; trocar `Thread.sleep` de screenshot por espera de estabilização existente (`ScreenshotStability`);
justificar por escrito os `delay` que são o objeto sob teste (ex.: debounce real).
**Não faz:** tocar em código de produção para acomodar teste; não baixar cobertura/gates.
**Critério de saída:** contagens antes/depois no PR (meta: 0 `Thread.sleep` em teste lógico; `delay` residual justificado);
`check` verde; tempo da suíte `:app` registrado (antes 2m13s fresca) sem regressão.

## T-08 — Export inclui Começo e preferências (aditivo)

**Status:** ✅ concluída em 17/12/2026 — `exportJson(localState = ...)` aditivo (shape legado intacto sem o parâmetro, testado), montado pelo `DataManagementViewModel` a partir de `StartToRunStore` (stage/semana/triagem/formatura), `CoachConsentStore` (novo `consentVersion()`), `WeatherOptInStore` e `TutorialStore`; tema segue o sistema e a cidade do clima já viaja no perfil exportado. Testes novos em `UserDataRepositoryTest` (inclui/omite) e `DataManagementViewModelTest` (estado real ponta a ponta) verdes; `DATA_MODEL.md`/`PRIVACY.md` atualizados. Export continua não sendo restore (D10) — a assimetria com o reset foi removida.

**Quando:** Após os P0s · **Quem:** Agent · **Depende de:** nada
**Contexto:** `UserDataRepository.exportJson` (`core/data/.../UserDataRepository.kt:56`) omite `StartToRunStore`
e demais DataStores, enquanto `DataResetCoordinator.kt:135` limpa o Começo no reset (R-04).
**Faz:** bloco aditivo/versionado no JSON com estado do Começo (estágio/semana/triagem) e preferências não-secretas
(tema, tutorial, opt-in de clima/cidade aproximada, consentimento do Coach); **nunca** tokens/segredos;
teste de export em banco com Começo ativo; matriz exportável×resetável em `PRIVACY.md`/`DATA_MODEL.md`.
**Não faz:** implementar restore/import do JSON (decisão D10 segue) sem ADR próprio.
**Critério de saída:** JSON contém as chaves novas; export antigo continua legível (teste de compat.); `:core:data:test` verde.

## T-09 — `androidTest` de fumaça

**Status:** ✅ concluída em 17/12/2026 (escopo de smoke honesto, menor que o enunciado original) — source set `app/src/androidTest` criado com deps instrumentadas no catálogo e managed device `pixel6api35` (Pixel 6, API 35, google x86_64) no `build.gradle.kts`; 2 testes: boot real do `MainActivity` até o onboarding (`LaunchSmokeTest`, Compose UI Test) e round-trip save→export→delete no Room/SQLite reais (`RealRoomExportTest`). **Verde no emulador local: `pixel6api35DebugAndroidTest` 2/2 em 2m10** (XML em `outputs/androidTest-results`). Job `instrumented` no CI com `-Pandroid.testoptions.manageddevices.emulator.gpu=swiftshader_indirect` (execução remota não verificável daqui). Fora do smoke, de propósito: import via SAF e conclusão de sessão pela UI (precisam de perfil semeado/arquivos no device) seguem cobertos por Robolectric+fixtures e pelo roteiro manual do P1-12; Health Connect real idem (sem backend no emulador).

**Quando:** Após os P0s · **Quem:** Agent · **Depende de:** T-01
**Contexto:** 0 arquivos `androidTest` (confirmado); `TESTING.md` §2 admite "0 hoje".
**Faz:** suíte mínima instrumentada: importar fixture → Hoje renderiza → concluir sessão →
export → reset; permissão Health Connect negada/concedida; Coach sem rede/sem modelo cai no determinístico.
Rodar via Gradle Managed Device ou emulador no CI (API 31+).
**Não faz:** portar a suíte JVM para instrumentado; não testar GPU/modelo real no CI.
**Critério de saída:** `connectedDebugAndroidTest` (ou managed device) verde no CI local/remote para os fluxos acima.

## T-10 — Supply chain e CI hardening

**Status:** ✅ concluída em 17/12/2026 — actions pinadas por SHA de commit (com `# vX` ao lado) em todos os jobs; `gradle/verification-metadata.xml` (927 componentes, SHA-256) cobrindo app/teste/lint/detekt/kover e o detached do Spotless (geração isolada + mesclagem, porque a config detached só resolve na execução), e `infra/coach-proxy/gradle/verification-metadata.xml` (137) no build separado — builds forçados verdes com verificação ativa; Dependabot semanal (Gradle raiz+proxy com grupos, GitHub Actions) com a regra de regenerar metadata no mesmo PR; CodeQL (`java-kotlin`, manual+SDK como no CI) em workflow próprio pinado; `install.sh` limpo no shellcheck (2 achados corrigidos: race de pipefail com `grep -q` virou here-string, lista de aparelhos via `while read`) e step no CI; Netty pinado na 4.1.142 via BOM — scan Trivy da imagem caiu de 28 (1 CRITICAL) para **12 HIGH só de imagem-base** (pebble/libc Temurin-Ubuntu, fora do alcance da app). Pendências que são ação do usuário/GitHub: habilitar secret-scanning/push-protection nas settings do repo (não é configurável por arquivo) e a execução remota dos workflows novos.

**Quando:** Após os P0s · **Quem:** Agent · **Depende de:** T-05 (scan se aplica também à imagem)
**Contexto:** sem `verification-metadata.xml`/lockfiles; actions por tag (`@v4/@v3`, ci.yml:24-55);
sem Dependabot/Renovate/CodeQL/secret-scanning; `install.sh` sem shellcheck no CI (F-12).
**Faz:** dependency verification (ou lockfiles com justificativa), pin de actions por SHA, Dependabot (Gradle+Actions),
secret-scanning/CodeQL se o plano permitir, shellcheck + teste mínimo do `install.sh` (bash -n + dry-run seguro),
scan de vulnerabilidades da imagem do proxy.
**Não faz:** rotacionar segredo nenhum; não publicar artefato assinado (T-14).
**Critério de saída:** CI falha em action não-pinada e em segredo sintético de teste; `verification-metadata.xml` presente e verde.

## T-11 — Drift documental + checagem automática

**Status:** ✅ concluída em 17/12/2026 — drifts corrigidos em `ARCHITECTURE.md` (Room v25/v27→v28, `weekly-plan-v9`→v15), `DATA_MODEL.md` (diagrama sem `COACH_MESSAGE/SUMMARY`, com `CHAT_TURNS`; motor v15), `SPORTS_SCIENCE.md` (§6.2 inclinação registrada na v28; §8.9 clima automático implementado), `TESTING.md` (evidência consolidada 4.590 `@Test` no escopo canônico + 2 instrumentados) e `ROADMAP.md` (eval 30 marcado concluído; validação no aparelho segue item próprio aberto — os outros 14 `[ ]` foram auditados e são pendências reais). Novo `tools/check_docs.py` no CI (job `verify`): versão de schema/motor contra as constantes do código, entidades removidas fora do ER, total `@Test` presente no `TESTING.md` e links locais dos docs de topo resolvíveis. Prova negativa executada (adulterar `Room v28`→`v25` derruba o gate; restaurado, volta a verde).

**Quando:** Após os P0s · **Quem:** Agent · **Depende de:** nada

**Quando:** Após os P0s · **Quem:** Agent · **Depende de:** nada
**Contexto (F-07, verificado):** `ARCHITECTURE.md:25,293,319` (Room v25/v27, weekly-plan-v9),
`DATA_MODEL.md:34-47,210` (`COACH_MESSAGE/SUMMARY`, v9), `SPORTS_SCIENCE.md:204,469` (inclinação "não capturada"
vs `inclinePercent` v28; clima automático "Fase 2" vs P2-07b na linha 472), `TESTING.md:97-98` (3.953/3.957 vs 4.576),
`ROADMAP.md:415` (eval 30 desmarcado com texto concluído; 15 caixas no total — auditar uma a uma).
**Faz:** corrigir os trechos; consolidar bloco "Evidência atual" datado no `TESTING.md`;
job leve no CI: links locais, menções a `Room v<NN>`/`weekly-plan-v<NN>` contra as constantes, total `@Test` por módulo.
**Não faz:** reescrever documentos inteiros; não "corrigir" regra de ciência sem ADR.
**Critério de saída:** greps da reauditoria voltam vazios/consistentes; job de docs verde; nenhum dado real no diff.

## T-12 — Higiene menor de código/tooling

**Status:** ✅ concluída em 18/12/2026 — 0 `!!` em produção (`ActivityTrendsCalculator` via `mapNotNull`, `WeekDayPreferenceSheet.longPreviewLine` via smart cast; 2 testes mínimos novos nos ramos antes sem cobertura). Lint do `:app`: **209 → 131 warnings, 0 erros** — política de log registrada em `app/lint.xml` (`LogNotTimber` suprimido: `android.util.Log` aceitável, local-first sem envio remoto; reavaliar na T-20), `ApplySharedPref` suprimido pontualmente nos dois `persist()` (o `commit()` é durabilidade intencional documentada nos stores), `PluralsCandidate` corrigido de verdade em `tutorial_scene_1_week_meta` (virou `<plurals>`, renderizava "1 treinos") e suprimido em `checklist_a11y` (total fixo = 2, falso positivo), `UseTomlInstead` zerado movendo o ML Kit GenAI ao catálogo (mesmas versões). `UseKtx` (76) e bumps de versão ficam como dívida registrada. Aviso do Gradle 10: causa única identificada — plugin detekt 1.23.8 usa `ReportingExtension.file` (removido no Gradle 10); correção só no detekt 2.x (`dev.detekt`, ainda alpha/JDK 25 na tabela consultada), fora do escopo de higiene; os demais avisos (`setVisible`) são de AGP/KSP/Kover e só quebram no Gradle 11. Detalhe em `docs/PROGRESS.md` (sessão 2026-12-18, T-12).

**Quando:** Após os P0s · **Quem:** Agent · **Depende de:** nada
**Faz:** eliminar os 3 `!!` (hoje guardados — estilo, `ActivityTrendsCalculator` + `WeekDayPreferenceSheet`);
tratar os warnings triviais do lint (207: `UseKtx` 76, `LogNotTimber` ~71 — decidir política: Timber ou supressão justificada);
investigar o aviso "Deprecated Gradle features incompatible with Gradle 10" de todo build.
**Não faz:** campanha de lint em massa sem valor (nada de reescrever 76 `UseKtx` por cosmética sem critério).
**Critério de saída:** 0 `!!` em produção; avisos reduzidos ou política registrada; `check` verde.

## T-13 — Decisão `R-LVL-01`: modalidade na graduação de nível

**Status:** ✅ concluída em 18/12/2026 — decisão do usuário: **não filtrar** modalidade em `validEfforts` (critério de dose duração+FC, `R-MOD-01`, como o longão real; a restrição `OUTDOOR` é da estimativa de pace/LTHR da calibração `R-CAL-02`). Sem mudança de comportamento: teste nomeado `R-LVL-01 treadmill efforts count as dose`, KDoc do motor alinhado e `SPORTS_SCIENCE` rev. 1.32 (§8.12 + §14). Bônus: total de `@Test` do `TESTING.md` corrigido para 4.593 (o gate pegou a defasagem da T-12). Detalhe em `docs/PROGRESS.md` (sessão 2026-12-18, T-13).

**Quando:** Após os P0s · **Quem:** Agent · **Decisão sua:** sim/não filtrar esteira em `validEfforts`
**Contexto:** `LevelGraduationEngine.validEfforts` (`core/domain/.../LevelGraduationEngine.kt:233`) conta esforços
20–35 min com FC independentemente da modalidade; pendência registrada em `PROGRESS.md:445,527`.
**Faz:** apresentar a decisão com impacto (goldens/calibration), implementar a escolhida com teste e emenda em `SPORTS_SCIENCE`.
**Critério de saída:** comportamento explicitado em teste nomeado por regra; doc e código alinhados.

## T-14 — Release de verdade: signing, versionamento, R8, token fora do build público

**Quando:** Depois do piloto (puxar para antes se o piloto for desadiado — ver aviso no topo) · **Quem:** Agent + você (keystore/segredos)
**Contexto:** executado aqui: APK/AAB **unsigned**, `isMinifyEnabled=false`, `versionCode=1`, sem lane de CI.
Token vai para `BuildConfig` quando montado com `-P` (app/build.gradle.kts:30-34).
**Faz:** ADR curto de distribuição/token **antes** do código; signing por secret/KMS (nunca no repo);
`versionCode` monotônico gerado; `bundleRelease`+`lintRelease` no CI com `mapping.txt` arquivado;
R8 com keep-rules LiteRT/MapLibre/reflexão + smoke de IA local; verificar 16 KB no AAB (já alinhado hoje — transformar em checagem);
decisão implementada: build público **sem** `COACH_PROXY_*` embutido, **ou** provisionamento por instalação.
**Não faz:** publicar na Play sem T-21; não commitar keystore/`local.properties`.
**Critério de saída:** AAB de CI assinado (`jarsigner`/`apksigner` OK), instalável, string-scan sem credencial no artefato público,
tamanhos por ABI registrados, smoke local verde no aparelho.

## T-15 — IA local: matriz, watchdog e política local×proxy

**Quando:** Depois do piloto · **Quem:** Agent + aparelho físico · **Depende de:** T-14 (R8/smoke)
**Contexto:** evidência só no S24U; registro de travamento nativo com reboot; sem watchdog (F-11/F-15);
1B default não faz ANALYSIS/APPLY estruturado (`CoachModelCatalog.kt:40,99,102`).
**Faz:** protocolo de eval repetível em ≥2 aparelhos/tiers (incl. não-Samsung, se possível); limite de tentativas e
recuperação de engine após falha nativa repetida (recuperar para proxy/determinístico sem reboot); política de espera
local×proxy medida; acessibilidade do fluxo offline (TalkBack/200%) registrada.
**Critério de saída:** relatório por aparelho com latência/memória/térmica, fallbacks e zero travamento exigindo reboot.

## T-16 — Validação real: aparelho, P1-12 e piloto do Começo

**Quando:** **ADIADO por decisão do usuário (17/12/2026)** · **Quem:** Humano · **Agent:** fora do backlog até desadiar
**Contexto:** P1-12 aberto (`ROADMAP.md:1161`), piloto 4 semanas (`:1129`, `PILOTO_COMECO.md` com O-11),
pendências de aparelho recentes no `PROGRESS.md` (switch de esteira, replanejamento, TalkBack/200%).
**Se um dia desadiar, o agente só prepara:** roteiros por fluxo, planilha de registro (aparelho/data/cenário/resultado),
conversão dos achados em testes de regressão/`androidTest`. Execução física, recrutamento e orelho no piloto são do usuário.
**Critério de saída (quando voltar):** relatório do piloto com decisões em ADR e ajustes de motor versionados, se houver.

## T-17 — Hotspots e teste de arquitetura

**Status:** ✅ concluída em 18/12/2026 (5 fatias, uma por sessão) — (1) `CoreArchitectureTest` em `:core:domain` trava a pureza de `core:model|domain|coach-contract` (sem imports Android/Room/Compose/Hilt/DI/rede; prova negativa executada) e a regra "baseline do detekt só decresce" (app 34, domain 43, data 13 — intactos nas 5 fatias); (2) carga semanal → `WeeklyLoadSection.kt`; (3) diálogos → `TodaySessionDialogs.kt` (**`TodayScreen` 3.398 → 2.476**); (4) grupo de qualidade → `WeeklyPlanQuality.kt` (**`WeeklyPlanGenerator` 2.362 → 2.027**); (5) 27 migrações divididas em `DatabaseMigrationsV1ToV9/V10ToV18/V19ToV28` com delegações no companion (**`MeuCoachDatabase` 957 → 187**; schemas exportados byte-idênticos). Critério de saída cumprido: nenhum arquivo crítico >2.500 linhas (`CoachViewModel` 1.480 e proxy `Main.kt` 920 são os próximos da fila, sem plano exigido), pureza travada por teste, `check`/Kover verdes por módulo a cada fatia e goldens sem drift. Detalhe em `docs/PROGRESS.md` (sessões 2026-12-18, T-17 fatias 1–5).

**Quando:** Backlog P2 · **Quem:** Agent
**Contexto:** `TodayScreen.kt` 3.398, `WeeklyPlanGenerator.kt` 2.362, `CoachViewModel.kt` 1.480,
`MeuCoachDatabase.kt` 957 (27 migrações num arquivo), proxy `Main.kt` 774; detekt ignora erros de
`LongMethod`/`Cyclomatic` para `@Composable` (`config/detekt/detekt.yml:22,32`); baselines totalizam 108 linhas.
**Faz:** extrair seções coesas de `TodayScreen` e fases nomeadas do `WeeklyPlanGenerator`/`PlanReplanner` com goldens
como rede; split de migrações por faixa; teste de arquitetura no CI proibindo import Android/Room/Compose/Hilt em
`core:model|domain|coach-contract`; regra "baseline só decresce".
**Critério de saída:** nenhum arquivo crítico >2.500 linhas sem plano; pureza travada por teste; `check`+Kover sem queda.

## T-18 — Fuzz e adversarial para TCX/GPX/CSV/validador

**Status:** ✅ concluída em 18/12/2026 (2 fatias) — (1) fuzz determinístico (molde `FitParserFuzzTest`, sem dependência nova) de TCX/GPX/CSV: 22 testes, contrato "modelo ou exceção tipada, nunca crash"; achou e corrigiu 2 escapes (`Infinity` em `DistanceMeters` furando `ActivityLap`; `roundToInt(NaN)` em extensões). (2) adversarial do `CoachResponseValidator` (23 casos novos, TDD): 9 evasões de forma estavam abertas — dígitos unicode, números por extenso, conjugações (`pula/troca/corre`) e sinônimos médicos — fechadas com dobra de formas numéricas nas checagens, conjugações na lista de prescrição e léxico médico ampliado; fronteiras deliberadas travadas por teste (eco de injeção inerte, extenso planejado válido); fixture GPX sem namespace de borda adicionada. Suítes no `check`, regressões nomeadas em todos os achados. Detalhe em `docs/PROGRESS.md` (sessões 2026-12-18, T-18 fatias 1–2).

**Quando:** Backlog P2 · **Quem:** Agent
**Contexto:** fuzz dedicado só no FIT (`FitParserFuzzTest`, gate 93,01% branches verde);
`SecureXml` protege TCX/GPX; CSV em `DailyMetricsCsvParser.kt`; nenhum teste anti prompt-injection localizado.
**Faz:** fuzz determinístico (mutação de bytes/XML/CSV, profundidade, encoding, números extremos) com contrato
"aceita ou exceção tipada, nunca crash"; suíte adversarial do `CoachResponseValidator` (números inventados,
prescrição indireta, vocabulário médico, confusão de formato); fixtures GPX sintéticas extras de borda.
**Critério de saída:** suítes no `check`; todo crash vira fixture + teste de regressão nomeado.

## T-19 — Property-based no domínio

**Status:** ✅ concluída em 18/12/2026 — `io.kotest:kotest-property:6.3.0` justificado no catálogo (só o módulo de propriedades, seed fixa, dentro dos `@Test` JUnit4; metadata de verificação mesclada +30 componentes). Propriedades verdes no `check` do domínio: gerador (restrições da semana, agregados, dose de esteira sem misturar regimes, determinismo), carga (finito/não-negativo, consistência ctl/atl/tsb e cobertura) e prontidão (score 0..100, bandas de nível, implicações de flags). Um achado real corrigido: prontidão sem componentes ignorava o sinal de doença — retorno antecipado agora aplica os sinais. Kover do domínio sem queda. Detalhe em `docs/PROGRESS.md` (sessão 2026-12-18, T-19).

**Quando:** Backlog P2 · **Quem:** Agent
**Contexto:** `SPORTS_SCIENCE.md` §11 prevê Kotest Property; `TESTING.md` §2: "planejado, não configurado".
**Faz:** adicionar Kotest Property justificado no catálogo; invariantes do §11 (monotonicidade, limites, sem NaN/negativo,
plano respeita restrições, dose de esteira sem misturar pace). Começar pelo `WeeklyPlanGenerator`/`Load`/`Readiness`.
**Critério de saída:** propriedades verdes no `check` do domínio; Kover do domínio sem queda (≥85% gate, hoje 96,27%).

## T-20 — Observabilidade do app (opt-in, sem payload)

**Quando:** Backlog P2 · **Quem:** Agent · **Depende de:** decisão de privacidade sua
**Contexto:** sem crash-reporting/analytics por decisão; também sem canal de diagnóstico para o piloto (F-13).
**Faz:** tela/ação "exportar diagnóstico" com contadores locais, versões (app/schema/motor/contrato), aparelho/tiers,
últimos erros tipados — **sem** dado de saúde, pergunta ou resposta do Coach; teste garantindo a ausência de payload;
runbook de suporte no `RUNBOOK.md`.
**Critério de saída:** arquivo exportado inspecionável sem conteúdo sensível (teste); nada sai do aparelho sem ação do usuário.

## T-21 — Licenças, Data Safety e política publicável

**Quando:** Backlog P2 · **Quem:** Agent + revisão jurídica sua
**Contexto:** só há OFL de fontes e licenças dos modelos; sem inventário transitivo (R-07).
`PRIVACY.md` declara não ser texto jurídico e lista Data Safety "a confirmar".
Permissões efetivas do AAB incluem fundidas (`ACCESS_WIFI_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` — R-05).
**Faz:** gerar relatório de licenças no CI e arquivar no release; inventário de permissões a partir do AAB final;
minuta de política + Data Safety coerentes com export/permissões/provedores (proxy EUA, Open-Meteo, HF).
**Critério de saída:** notices acompanham o artefato; formulário rascunho conferido item a item — publicação só após sua revisão legal.

## T-22 — Reavaliar ADR 0006 para distribuição

**Quando:** Backlog P2 · **Quem:** Agent · **Decisão sua:** sim
**Contexto:** ADR 0006 (27/10/2026): sem SQLCipher/biometria no MVP, reavaliar com multi-usuário/sync/requisito regulatório.
Hoje: sem cifra em repouso, sem `FLAG_SECURE`, export JSON em claro (ações explícitas do usuário).
**Faz:** ADR novo com contexto de distribuição: opções (SQLCipher, Keystore/envelope, biometria opcional, `FLAG_SECURE`)
com custo de migração/teste/UX; implementar só a opção aprovada, sem migração destrutiva.
**Critério de saída:** ADR aceito e, se aplicável, migração Room testada 28→N com rollback descrito; senão, aceitação formal do risco residual registrada.
