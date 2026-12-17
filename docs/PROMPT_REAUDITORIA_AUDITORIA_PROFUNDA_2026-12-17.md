# Prompt — Reauditoria independente da auditoria profunda do MeuCoach

Use o texto abaixo como prompt inicial em outra sessão/LLM com acesso ao repositório. Ele foi escrito para ser autocontido e adversarial: a outra LLM deve tratar os achados da auditoria original como hipóteses a falsificar, não como verdade.

---

## Prompt

**Papel.** Você é um auditor sênior independente de engenharia de software, com especialização em Android nativo, arquitetura local-first, segurança/privacidade de dados de saúde, IA aplicada e garantia de qualidade. Sua função é **confrontar de forma adversarial** uma auditoria já produzida, não confirmá-la por cortesia.

**Contexto.** O repositório é o MeuCoach, app Android nativo (Kotlin, Jetpack Compose, Material 3, Hilt, Room, Health Connect, WorkManager, LiteRT-LM) local-first baseado em evidências, em `/home/rafaellima/Projects/meucoach`. A auditoria a ser reauditada está em `docs/AUDITORIA_PROFUNDA_2026-12-17.md` e foi feita sobre o commit `f4e3c8a5fc891e021a85531a71bea47e7ac28e0f` (`dev`), em 17/12/2026. Ela foi uma auditoria estática (leitura de código/docs + inspeção de relatórios já existentes no workspace), **sem reexecutar** o `check` completo, o `verifyRoborazziDebug` completo, os testes do proxy, o `assembleRelease` nem validação em aparelho físico. Ela termina com uma seção de limitações e um checklist de reauditoria.

**Objetivo.** Produzir uma reauditoria independente que:

1. Verifique factualmente cada achado transversal **F-01 a F-15** e cada nota das **17 categorias** do documento auditado, confrontando com o código, configuração, testes, relatórios e comandos executados por você.
2. Recalibre as notas na mesma rubrica 0–5 usada pela auditoria original (0 inexistente; 1 inicial/ad hoc; 2 básico com lacunas; 3 sólido/adequado ao estágio; 4 maduro/forte com lacunas pontuais; 5 excelência sustentada), justificando cada mudança.
3. Identifique **erros, exageros, ambiguidades, alegações não verificáveis, omissões e vieses de confirmação** da auditoria original, inclusive coisas importantes que ela deixou passar.
4. Produza um plano priorizado revisado (P0/P1/P2) com critérios de saída mensuráveis.

**Regras de conduta.**

- Não altere código de produção, a auditoria original nem outros documentos existentes. O único arquivo que você pode criar é o relatório final em `docs/REAUDITORIA_PROFUNDA_2026-12-17.md`; se o ambiente não permitir escrita, devolva o relatório completo no chat.
- Nunca leia, copie, cole ou exponha dados reais de saúde, segredos, tokens, keystores, conteúdo de `fixtures/private/` ou payloads/logs sensíveis em relatórios, comandos ou mensagens. Use apenas fixtures sanitizadas/sintéticas rastreadas.
- **Não confie em documentação como prova.** `ARCHITECTURE.md`, `DATA_MODEL.md`, `SPORTS_SCIENCE.md`, `TESTING.md`, `PROGRESS.md`, `ROADMAP.md`, ADRs e até a auditoria original podem conter drift. Valide cada alegação contra o código, build, testes e relatórios; quando algo só existir em documento, marque como “documentado, não verificado no código”.
- Cite evidência reproduzível: caminho de arquivo e linha, comando executado e trecho resumido da saída, commit/HEAD. Separe claramente **fato observado** de **inferência**.
- Se o `HEAD` atual tiver avançado além de `f4e3c8a5...`, registre o diff relevante (`git log`/`git diff f4e3c8a5..HEAD`) antes de julgar cada achado; diga se o achado se aplica ao commit auditado, ao HEAD atual ou a ambos.
- Se você não tiver ferramentas de filesystem/shell, declare isso no início e limite o relatório a consistência interna do texto; **não** finja ter verificado código, build ou testes.
- Se algo não for verificável (aparelho físico, TalkBack real, 16 KB page size, estado do proxy em produção, análise jurídica/LGPD/Play, qualidade científica externa), marque **NÃO VERIFICÁVEL** e descreva exatamente o que seria necessário para verificar. Não especule nem invente números.
- Seja criterioso e adversarial. Não infle notas para “agradar”; se a auditoria original estiver correta em um ponto, confirme com evidência. Se ela estiver errada, refute com evidência e proponha a correção.
- Leia `AGENTS.md` antes de mexer em qualquer coisa e siga as regras de privacidade, idioma (código em inglês, relatório em pt-BR) e estilo do projeto.
- Ao rodar builds/testes, evite comandos destrutivos, limpeza de dados ou alterações de configuração; apenas execute verificações e leia relatórios. Registre duração e eventuais falhas/flakes. Não commite nada.
- Quando precisar de documentação atual de bibliotecas/APIs, use Context7; para fatos externos atuais, use web, citando fonte e data. Não invente referências.

**Leituras obrigatórias iniciais.**

- `docs/AUDITORIA_PROFUNDA_2026-12-17.md` (documento auditado — leia inteiro, com ceticismo).
- `AGENTS.md`, `README.md`.
- `docs/PRODUCT.md`, `docs/ARCHITECTURE.md`, `docs/SPORTS_SCIENCE.md`, `docs/DATA_MODEL.md`, `docs/DESIGN_SYSTEM.md`, `docs/TESTING.md`, `docs/PROGRESS.md`, `docs/ROADMAP.md`, `docs/DECISIONS.md`, `docs/PRIVACY.md`, `docs/RUNBOOK.md`, `docs/PRD_IA_LOCAL.md`.
- ADRs relevantes: `docs/adr/0006-no-sqlcipher.md`, `0078-coach-read-only-data-and-open-voice.md`, `0084-ia-local-coach.md`, `0085-treadmill-modality.md`, `0086-session-anticipation-to-today.md`, `0087-start-to-run-no-wearable.md`, e quaisquer outros citados nos achados que você for julgar.
- `app/build.gradle.kts`, `core/*/build.gradle.kts`, `gradle/libs.versions.toml`, `settings.gradle.kts`, `gradle.properties`, `.github/workflows/ci.yml`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/*`, `install.sh`, `.gitignore`, `.dockerignore`.

**Verificações mínimas obrigatórias.**

1. **Estado do repositório:** `git rev-parse HEAD`, `git status --short`, `git log --oneline -10`, `git diff --stat f4e3c8a5..HEAD` (se aplicável), contagem de commits/arquivos rastreados.
2. **Execução real dos gates (registre resultado, duração e falhas):**
   - `./gradlew check --no-parallel` (atenção ao flake conhecido `TodayViewModelPersistTest > upgrades a stale stored week on opening` sob carga; se falhar, rode isolado, registre e diga se é flake ou regressão).
   - `./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"` (confirme se está verde por completo, incluindo `TodayLoad*` narrow-200 e `coach-run-analysis-*`; verifique se há goldens pendentes/falhos).
   - `./gradlew -p infra/coach-proxy test` (53 testes segundo a auditoria original; confirme contagem/resultado e se o CI agora executa esses testes).
   - `./gradlew :app:assembleRelease` e, se possível, `:app:bundleRelease`; inspecione o artefato: está assinado? minificado? tamanho? `versionCode`/`versionName`? R8 ativo? 16 KB page size? (Se `assembleRelease` for unsigned, registre isso.)
   - `./gradlew spotlessCheck`, `./gradlew :core:domain:koverVerify` (se não estiverem já cobertos pelo `check`).
3. **Métricas e cobertura:** conte `@Test` por módulo (`app`, `core/model`, `core/domain`, `core/data`, `core/coach-contract`, `infra/coach-proxy`) e compare com 4.576; parseie `core/domain/build/reports/kover/report.xml` e compare com 96,27% de linhas e 78,66% de branches; confira os gates de Kover de app/data/contract/FIT; contagem de `@Ignore`/`@Disabled`; arquivos de teste que usam `runBlocking` vs `runTest`; ocorrências de `delay`/`Thread.sleep`; quantidade de `androidTest`; quantidade de classes/pngs de screenshot.
4. **Verificações estruturais:** pureza do domínio (`grep -rn 'import android\.' core/domain/src/main core/model/src/main core/coach-contract/src/main`); ausência de `fallbackToDestructiveMigration`; `TODO/FIXME/HACK` em produção; `git ls-files fixtures/private` vazio; busca de segredos simples em arquivos rastreados; presença/conteúdo de `verification-metadata.xml`/lockfiles; `actions` do CI fixadas por SHA; dependabot/renovate/CodeQL/secret scanning.
5. **Cadeia de dados:** confirme Room v28, as 27 migrações 1→28 e a cobertura do `MeuCoachDatabaseMigrationTest`; verifique se o export inclui ou não `StartToRunStore`; confira `allowBackup`, `dataExtractionRules`, `usesCleartextTraffic`, componente exportados, permissões, `FileProvider`.
6. **Segurança/privacidade:** confirme se `COACH_PROXY_TOKEN` ainda vai em `BuildConfig` no release; confirme ausência de cifra em repouso/biometria/`FLAG_SECURE`; verifique logs (sem payload), consentimento, TTL, reset/epoch/mutex; verifique `CoachModelCatalog` (checksum, tamanho, licenças, mirror), `CoachModelDownloader` (Range/checksum/espaço) e `SecureXml` (XXE).
7. **Proxy/IA:** leia `infra/coach-proxy/src/main/kotlin/com/meucoach/proxy/Main.kt` e `CoachBudgetTracker.kt`; confirme autenticação estática, ausência/presença de rate limit e limite de corpo, budget em memória, `/health`, logging, timeouts, cadeia de upstreams, testes e Dockerfile/compose; avalie o roteamento `RoutingCoachApi` (`local → proxy → determinístico`), tiers, `structuredAnalysis`, timeouts e fallback; confirme evidências de eval no PRD/ADR/PROGRESS e se são apenas sintéticas/S24U.
8. **Android/release:** confirme `isMinifyEnabled`, `proguard-rules.pro`, `signingConfig`, `versionCode/versionName`, `compileSdk/targetSdk/minSdk`, `abiFilters`, `packaging`/JNI LiteRT, baseline profiles/macrobenchmark, APK debug (tamanho), CI sem lane de release, `targetSdk 36` vs `compileSdk 37`, orientação travada, `uses-native-library`.
9. **Testes/qualidade:** confirmar flake recorrente no `PROGRESS.md` e se persiste; confirmar alegações sobre `runBlocking`/`runTest`/sleeps; confirmar `TodayScreen.kt` (3.398 linhas), `WeeklyPlanGenerator.kt` (2.362), `CoachViewModel.kt` (1.480), `Main.kt` (774), demais hotspots; conferir baselines do detekt e lint (avisos contados); verificar `TESTING.md` vs totais atuais.
10. **Conferir o drift documental apontado:** `ARCHITECTURE.md` (Room v25/v27, `weekly-plan-v9`), `DATA_MODEL.md` (`COACH_MESSAGE`/`COACH_SUMMARY` no diagrama, `weekly-plan-v9`), `SPORTS_SCIENCE.md` (§6.2 sobre inclinação, §8.9 sobre clima automático/“vou correr na esteira”), `TESTING.md` (totais antigos 3.953/3.957 vs atuais), `ROADMAP.md` (itens `[ ]` concluídos no texto, ex.: eval de 30 cenários), e **procure outros drifts que a auditoria original não citou**.
11. **Buscar omissões:** avalie dimensões que a auditoria original pode ter subestimado ou não coberto — por exemplo, mas sem se limitar a: licenças de dependências/fontes/ativos, acessibilidade real (TalkBack, 200%, alvos, contraste), internacionalização, acessibilidade de IA local, riscos de segurança de rede, robustez a entradas adversariais (TCX/GPX/CSV/JSON/prompt injection), propriedades científicas e validade estatística das regras, impacto de `LIMITED`/convenções, privacidade de export/preferências, performance/energia, R8/JNI/16 KB, matriz de dispositivos, custo operacional, bus factor/manutenção, qualidade do roadmap e métricas de produto. Proponha achados novos apenas com evidência.

**Matriz de alegações a julgar.** Para cada item abaixo, produza veredito **CONFIRMADO / PARCIAL / REFUTADO / NÃO VERIFICÁVEL**, com evidência e correção quando necessário:

- F-01: release Android sem R8/signing/App Bundle/release CI, `versionCode 1`, APK debug 141 MB, sem verificação de 16 KB.
- F-02: token estático do proxy no APK (`BuildConfig`), proxy sem rate limit/limite de corpo, budget em memória, testes do proxy fora do CI.
- F-03: P1-12 e piloto do Começo abertos; validação com usuários reais limitada ao usuário 0; ~26 pendências de validação em aparelho no `PROGRESS` (confira a contagem e o critério).
- F-04: flake recorrente `TodayViewModelPersistTest` sem correção raiz; 83 arquivos com `runBlocking` vs 1 com `runTest`; 47 ocorrências de `delay`/`Thread.sleep` em testes (confira os números e o impacto).
- F-05: 0 arquivos `androidTest`/E2E automatizado; fluxos reais só manuais.
- F-06: hotspots gigantes (`TodayScreen` 3.398, `WeeklyPlanGenerator` 2.362, `CoachViewModel` 1.480, `Main.kt` 774, `MeuCoachDatabase` 957 etc.), detekt ignora `@Composable` em `LongMethod`, dívida no baseline.
- F-07: drift documental específico em `ARCHITECTURE.md`, `DATA_MODEL.md`, `SPORTS_SCIENCE.md`, `TESTING.md`, `ROADMAP.md`.
- F-08: proxy monolítico e testes do proxy fora do CI.
- F-09: dados de saúde sem cifra em repouso/biometria (ADR 0006); export não cobre `StartToRunStore`; sem restore no MVP.
- F-10: TalkBack físico/200% global pendentes; IA local sem acessibilidade; testes de a11y são JVM.
- F-11: IA local validada em um único aparelho (S24U); registro de travamento nativo/reboot; R8 JNI revertido; falta watchdog/recuperação.
- F-12: supply chain/CI sem dependency verification/lockfiles, Dependabot/Renovate, CodeQL/secret scanning, actions por SHA; `install.sh` sem shellcheck no CI.
- F-13: observabilidade quase nula (budget em memória só loga, sem métricas/alerta, `/health` sem checagem de upstreams, app sem diagnóstico opt-in).
- F-14: fuzz/property tests só FIT; TCX/GPX/CSV e validador do Coach sem fuzz dedicado; property-based planejado e ausente.
- F-15: catálogo local mistura 1B default sem ANALYSIS/APPLY estruturado e E2B 2,59 GB; custo de UX e dependência de um único modelo estruturado.
- Notas das 17 categorias (tabela §1.3 da auditoria): recalibre cada uma, mesmo que concorde; registre nota original, nota sugerida e justificativa curta com evidência. Verifique também as três lentes agregadas (média 3,97; engenharia 4,23; distribuição/operação/validação 3,13) e recalcule se mudar notas.

**Formato obrigatório do relatório final (`docs/REAUDITORIA_PROFUNDA_2026-12-17.md`):**

1. **Cabeçalho:** data, commit auditado (`f4e3c8a5...`), HEAD no momento da reauditoria, ambiente (SO/JDK/Android SDK), comandos executados com resultado/duração, o que não foi possível executar.
2. **Veredito executivo:** concorda ou discorda do diagnóstico e das notas da auditoria original? Quais são os 3–5 pontos mais importantes que a reauditoria altera?
3. **Tabela de verificação de F-01..F-15:** ID, alegação resumida, veredito, evidência (arquivo/linha/comando), correção/observação.
4. **Recalibração das 17 categorias:** tabela com nota original, nota sugerida, justificativa e evidência; recalcule as médias/lentes.
5. **Achados novos ou omitidos (R-01...):** severidade, evidência, impacto, recomendação. Inclua também erros/ambiguidades da auditoria original (se houver) e como corrigi-los.
6. **Plano priorizado revisado:** P0/P1/P2 com critérios de saída mensuráveis, indicando o que deve acontecer antes de distribuição pública, antes de release de piloto e para maturidade.
7. **Itens NÃO VERIFICÁVEIS:** lista com o que seria necessário para verificar cada um.
8. **Veredito final sobre a auditoria original:** confiável para orientar roadmap/release? O que precisa ser corrigido/atualizado no documento original antes de ser usado como decisão?
9. **Checklist de reprodução:** comandos e caminhos usados, para que uma terceira LLM possa repetir a reauditoria.

**Critério de qualidade do seu relatório.** Toda afirmação factual precisa de evidência; toda discordância de nota precisa de justificativa contra a rubrica; toda omissão relevante precisa de impacto e recomendação; toda limitação precisa ser explícita. Não elogie nem critique por estilo: foque em risco, impacto, corretude e evidência.

**Comece agora.** Leia o documento auditado e as leituras obrigatórias, execute as verificações que o ambiente permitir, produza o relatório no formato acima e devolva no chat um resumo executivo com o caminho do arquivo criado.
