# Auditoria profunda de engenharia — MeuCoach

**Data:** 17/12/2026
**Commit auditado:** `f4e3c8a5fc891e021a85531a71bea47e7ac28e0f` (`dev`, 16/12/2026)
**Objeto:** aplicativo Android nativo MeuCoach — produto, documentação, arquitetura, domínio, ciência, dados, importação, UI/UX, acessibilidade, plataforma Android, IA remota e local, privacidade/segurança, testes, CI/CD, infraestrutura, operação e validação com usuários.
**Natureza:** auditoria técnica independente, baseada em leitura de código e documentos, contagem de artefatos e inspeção dos relatórios de build já presentes no workspace. Não houve alteração de código de produção.
**Público-alvo deste documento:** outra LLM ou revisor humano que fará uma reauditoria independente. Cada afirmação relevante traz caminho de arquivo, número ou comando de reprodução; a seção §7 separa explicitamente o que foi verificado do que não foi.

---

## 1. Sumário executivo

O MeuCoach está muito acima da média de projetos Android pessoais/MVP em **disciplina de produto, domínio determinístico, rastreabilidade de decisões, integridade de dados, segurança da IA e volume/qualidade de testes**. É um projeto com identidade técnica clara: o motor decide, a IA explica, o dado ausente não vira zero, o app funciona offline e cada recomendação carrega regra, evidência e confiança.

As principais lacunas **não estão no núcleo de engenharia**, e sim na transição de “MVP pessoal rigorosamente validado no aparelho do usuário 0” para “produto distribuível, operável e validado por usuários reais”:

1. **Prontidão de release Android incompleta:** release sem minificação (R8 revertido por crash JNI), sem signing config no Gradle, sem App Bundle, `versionCode = 1`, sem pipeline de release no CI, sem verificação de page size de 16 KB e sem evidências de prontidão para Play (política jurídica, Data Safety, listing).
2. **Token do proxy embutido no APK e proxy sem defesas de abuso:** o próprio ADR 0084/PRD reconhece que o token compartilhado via `BuildConfig` é extraível; o proxy não tem rate limit, limite de tamanho de corpo, autenticação por instalação nem budget persistente/alertável. O modo local mitiga, mas só em aparelhos com modelo instalado.
3. **Validação com usuários reais ainda é n=1:** P1-12 (4 semanas de uso real) aberto, piloto do Começo pendente, 26 menções de validação pendente em aparelho no `PROGRESS.md`, métricas de produto não instrumentadas por decisão explícita. A relevância para “usuários” ainda não foi medida fora do usuário 0.
4. **Flake recorrente e higiene de testes:** `TodayViewModelPersistTest > upgrades a stale stored week on opening` reaparece sob carga desde 13/12 e não foi corrigido na raiz; 83 arquivos de teste usam `runBlocking` contra apenas 1 com `runTest`; há `delay`/`Thread.sleep` em testes; não há testes instrumentados (`androidTest`) nem E2E automatizado.
5. **Dívida estrutural controlada por baseline, mas crescente:** `TodayScreen.kt` com 3.398 linhas, `WeeklyPlanGenerator.kt` com 2.362, `CoachViewModel.kt` com 1.480, `Main.kt` do proxy com 774; o detekt ignora `Composable` em `LongMethod` e as dívidas existentes estão no baseline, sem gatilho de refatoração.
6. **Drift documental pontual:** `ARCHITECTURE.md` ainda cita Room v25/v27 e `weekly-plan-v9`; `DATA_MODEL.md` mantém `COACH_MESSAGE`/`COACH_SUMMARY` no diagrama (removidas na v21); `SPORTS_SCIENCE.md` tem trechos antigos sobre esteira e clima automático; `TESTING.md` não consolida o total atual de testes; `ROADMAP.md` tem itens desmarcados já concluídos no texto.

### 1.1 Notas por lente

| Lente | Nota | Leitura |
|---|---|---|
| **Média simples das 17 categorias** | **3,97 / 5** | Projeto muito forte em concepção e execução; lacunas concentradas em distribuição, operação e validação externa |
| **Engenharia de produto e núcleo técnico** (categorias 1–9, 11–14) | **4,23 / 5** | Domínio, dados, parsers, IA segura, design e testes são ativos reais |
| **Distribuição, operação e validação externa** (categorias 10, 15, 16, 17) | **3,13 / 5** | É onde está o trabalho para o app sair do “excelente projeto pessoal” para “produto relevante e sustentável” |

### 1.2 Rubrica de notas

| Nota | Significado |
|---|---|
| 0 | Inexistente. |
| 1 | Inicial/ad hoc; risco alto, sem prática consistente. |
| 2 | Básico com lacunas relevantes; funciona, mas não sustenta o próximo estágio. |
| 3 | Sólido/adequado ao estágio atual; lacunas claras e endereçáveis. |
| 4 | Maduro/forte; prática consistente com lacunas pontuais ou dívida controlada. |
| 5 | Excelência sustentada; referência, evidência contínua e ausência de lacunas materiais. |

Notas fracionárias (0,5) indicam meio ponto entre dois níveis. A nota mede o **estado atual comprovado**, não a intenção futura.

### 1.3 Scorecard

| # | Categoria | Nota | Confiança | Evidência-chave | Lacuna principal |
|---|---|---|---|---|---|
| 1 | Visão de produto e escopo | 4,5 | Alta | `docs/PRODUCT.md`, princípios, fora de escopo explícito, job-to-be-done | Validação de mercado/usuários além do usuário 0 |
| 2 | Requisitos, ADRs e documentação | 4,5 | Alta | 85 arquivos em `docs/adr/`, `DECISIONS.md` v2.22, `PROGRESS.md` | Drift entre docs e código; sem verificação automática em CI |
| 3 | Arquitetura e modularidade | 4,0 | Alta | 6 módulos, domínio puro verificado, `TimeProvider`, use cases | Monólito `:app` (63 mil linhas), arquivos gigantes, sem enforcement automático de fronteiras |
| 4 | Modelo e domínio puro | 4,5 | Alta | `core:model`/`core:domain` sem imports Android; value classes; determinismo | 3 usos de `!!` em produção; cálculo de estado concentrado em `TodayViewModel` (20+ parâmetros) |
| 5 | Ciência do esporte, prescrição e explicabilidade | 4,5 | Alta | `SPORTS_SCIENCE.md` v1.30, catálogo R-/EV-, goldens, 96,27% linhas no domínio | Algumas regras são convenções `LIMITED`; validação externa/estatística ausente; doc com trechos obsoletos |
| 6 | Qualidade de código e estilo Kotlin | 4,0 | Alta | Spotless/ktlint, detekt `maxIssues=0`, zero TODO/FIXME, sem `fallbackToDestructiveMigration` | Hotspots grandes no baseline; 207 avisos de lint; copy inline em vez de recursos |
| 7 | Dados, persistência e integridade | 4,5 | Alta | Room v28, 27 migrações testadas 1→28, transações, época/mutex, lixeira, export | Sem criptografia em repouso/biometria (decisão MVP); export não inclui DataStore do Começo; sem restore |
| 8 | Importação, parsers e deduplicação | 4,5 | Alta | FIT próprio + CRC; TCX/GPX com `SecureXml`; dedup 2 camadas; fixtures sanitizadas; fuzz FIT | Fuzz/property tests só no FIT; GPX real ausente (só sintético) |
| 9 | UI/UX, design system e acessibilidade | 4,0 | Alta | Tokens DTCG + Kotlin, dark/light, 177 goldens, 93 arquivos de UI test, 45 de acessibilidade | TalkBack físico e 200% global pendentes; IA local sem acessibilidade; sem testes instrumentados |
| 10 | Plataforma Android, build, performance e release | 2,5 | Alta | Stack moderna, `minSdk 31`, edge-to-edge, Hilt/WorkManager | R8 desligado, sem signing/App Bundle/release CI, `versionCode 1`, APK debug 141 MB, sem macrobenchmark/baseline profile |
| 11 | Coach IA remoto e contrato | 4,0 | Alta | `core:coach-contract` VERSION 4, fatos read-only, `factsUsed`, validador, evals 29/30 e 30/30 | Token estático no APK, proxy sem rate limit/limite de corpo, testes do proxy fora do CI, evals sintéticos |
| 12 | Coach IA local (on-device) | 4,0 | Alta | LiteRT-LM, tiers, SHA-256, download retomável, `local→proxy→determinístico`, eval 20/20 estruturado | 1 aparelho testado, arm64-only, 1B não sustenta estruturado, acessibilidade adiada, R8 JNI |
| 13 | Privacidade, segurança e conformidade | 4,0 | Alta | Backup off, cleartext off, sem ads/analytics, consentimento v4, minimização, sem log de payload | Sem cifra em repouso/biometria; token no APK; sem verificação de dependências/secret scanning; política jurídica/Data Safety pendentes |
| 14 | Testes e garantia de qualidade | 4,0 | Alta | 4.576 `@Test`, goldens JSON, 177 screenshots, gates Kover/detekt, fuzz FIT | Flake recorrente não corrigido; `runBlocking`/sleeps; 0 `androidTest`/E2E; testes do proxy fora do CI |
| 15 | CI/CD, tooling e supply chain | 3,5 | Alta | Workflow único com check + Kover + Roborazzi + artefatos; version catalog; config cache | Sem release job, sem testes do proxy, sem dependency verification/lock, sem Dependabot/CodeQL, actions não fixadas por SHA |
| 16 | Infra/backend, operação e observabilidade | 3,0 | Média | Ktor stateless, Docker multi-stage, `/health`, timeout/cadeia, budget log | Sem métricas/alerta persistente, budget em memória, sem rate limit, sem health de upstream, app sem diagnóstico opt-in |
| 17 | Validação real, roadmap e evolução | 3,5 | Média | 621 commits, TDD, ADR-first, reauditorias independentes, ROADMAP/PROGRESS | P1-12 aberto, piloto do Começo pendente, 26 validações de aparelho pendentes, sem usuários externos |

---

## 2. Método e evidências coletadas

Foram inspecionados:

- **Documentação:** `README.md`, `AGENTS.md`, `docs/PRODUCT.md`, `docs/ARCHITECTURE.md`, `docs/SPORTS_SCIENCE.md`, `docs/DESIGN_SYSTEM.md`, `docs/DATA_MODEL.md`, `docs/TESTING.md`, `docs/PROGRESS.md`, `docs/ROADMAP.md`, `docs/DECISIONS.md`, `docs/PRIVACY.md`, `docs/RUNBOOK.md`, `docs/PRD_IA_LOCAL.md`, ADRs 0006, 0078, 0084, 0085, 0087 e trechos de vários outros.
- **Build e configuração:** `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, builds de `:app` e `:core:*`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/*`, `.github/workflows/ci.yml`, `install.sh`, `Makefile`, `.gitignore`, `.dockerignore`.
- **Código de produção:** contagem e inspeção por módulo; checagem de pureza do domínio; hotspots de tamanho; `MeuCoachDatabase` e migrações; parsers (`SecureXml`); `TimeProvider`; DI; `CoachApi`/`RoutingCoachApi`; `LiteRtCoachApi`; `CoachModelCatalog`; `CoachResponseValidator`; `CoachBudgetTracker`; proxy `Main.kt`; widgets de acessibilidade/test tags; tokens de design.
- **Testes e fixtures:** contagem de `@Test`, arquivos de teste, uso de `runBlocking`/`runTest`, `delay`/`Thread.sleep`, Robolectric, Compose UI Test, `ScreenshotTest`, goldens; inspeção de `MeuCoachDatabaseMigrationTest`; fixtures rastreadas pelo git.
- **Relatórios existentes no workspace:** `app/build/reports/lint-results-debug.txt`, `app/build/reports/detekt/detekt.txt`, `app/build/reports/detekt/detekt.xml`, `core/domain/build/reports/kover/report.xml`, resultados de testes em `app/build/test-results/testDebugUnitTest`, APK debug em `app/build/outputs/apk/debug/app-debug.apk`.

### 2.1 Métricas objetivas do snapshot auditado

| Métrica | Valor |
|---|---|
| Commits no histórico | 621 |
| Arquivos rastreados | 1.546 |
| ADRs em `docs/adr/` | 85 arquivos |
| Documentos de topo em `docs/` | 19 arquivos + 37 em `docs/archive/` |
| Código Kotlin de produção (aprox.) | `:app` 316 arquivos/63.116 linhas; `:core:domain` 129/24.647; `:core:data` 67/9.021; `:core:designsystem` 15/2.085; `:core:model` 14/1.100; `:core:coach-contract` 2/390 |
| Código Kotlin de teste (aprox.) | `:app` 282 arquivos/66.209 linhas; `:core:domain` 174/41.285; `:core:data` 34/10.211; `:core:model` 12/1.080; `:core:coach-contract` 1/238 |
| Testes anotados `@Test` | **4.576** (app 2.379; domain 1.716; data 344; model 70; contract 14; proxy 53) |
| Testes do app no relatório de build | 2.379 executados, 0 falhas, 0 erros |
| Cobertura `core:domain` (Kover report) | Linhas **96,27%** (12.857/13.355); branches **78,66%** (8.729/11.097); instruções 94,94%; métodos 96,70% |
| Cobertura FIT (gate) | Linhas 99,8% no pacote; branches 93,01% (572/615) documentado; gate ≥ 90% |
| Gates de cobertura | domain ≥ 85%; data ≥ 85%; contract ≥ 85%; app ≥ 78%; FIT branches ≥ 90% |
| Migrações Room | 27 pares 1→2 … 27→28; teste encadeado cobre 1→28 |
| Testes de screenshot | 30 classes `*ScreenshotTest`; 177 PNGs em `app/src/test/screenshots` |
| Fixtures | 4 FIT + 3 TCX reais sanitizados; 2 GPX sintéticos; goldens JSON em `fixtures/golden` |
| APK debug presente | 141 MB |
| Lint debug | ~207 avisos, 0 erros bloqueantes; predominam `UseKtx` (76) e `LogNotTimber` |
| Detekt | `maxIssues=0`; baselines por módulo (`app`, `domain`, `data`) pequenos mas ativos; `core:model`, `core:designsystem`, `core:coach-contract` também aplicam detekt |
| Testes instrumentados | 0 arquivos em `androidTest` |
| Suíte JVM — uso de corrotinas | 83 arquivos de teste usam `runBlocking`; 1 arquivo usa `runTest` |
| Verificação de domínio puro | Nenhum `import android.*` em `core/domain`, `core/model`, `core/coach-contract` |
| Verificação de migração destrutiva | Nenhum `fallbackToDestructiveMigration` no código |
| `TODO`/`FIXME`/`HACK` em produção | 0 em `app/src/main`, `core/*/src/main`, `infra` |

---

## 3. Análise detalhada por categoria

### 3.1 Visão de produto e escopo — **4,5 / 5**

**O que existe e evidências**

- `docs/PRODUCT.md` v1.8 define promessa central, usuário 0 com dados concretos, jobs-to-be-done, escopo dentro/fora, princípios (“Explicar, não impressionar”, “Conservador por padrão”, “Sem culpa”, “Privacidade como padrão”) e decisões aprovadas do MVP.
- O escopo fora é explícito e coerente: sem musculação/nutrição/diagnóstico, sem social/ranking/streak, sem backend obrigatório, sem sync especulativo, sem LLM decidindo treino.
- `README.md`, `ROADMAP.md` e `PROGRESS.md` mantêm status, fases e critérios de saída visíveis; o produto tem posicionamento diferenciado (explicabilidade + ciência + dados do usuário + local-first + design premium).
- A evolução recente (Coach com leitura ampliada e `factsUsed`, Story/Arte, modalidade rua×esteira, fase Começo sem vestível) é coerente com os princípios, não é feature creep aleatório.

**Pontos fortes**

- Clareza rara sobre **quem decide o quê**: motor determinístico decide; IA lê e narra; usuário confirma qualquer mudança.
- Decisões de produto desconfortáveis são tomadas e registradas (ex.: sem streak, sem culpabilização, `GUIDED` fora do MVP, sem analytics no MVP, dados ausentes reduzindo confiança em vez de virar zero).
- O produto já resolve dores reais identificadas nos dados do usuário 0 (Z4 em treino leve, falta de Z2, sono curto, FC máxima inconsistente) e transforma isso em regras.

**Lacunas e riscos**

- A promessa é forte, mas a **relevância para usuários além do usuário 0** ainda é hipótese. Não há pesquisa com iniciantes/intermediários, teste de usabilidade formal, métricas de ativação/retenção ou análise competitiva registrada.
- Métricas de produto não são instrumentadas por decisão explícita (`PRODUCT.md` §6.2) — correto para privacidade, mas limita a capacidade de saber onde usuários abandonam ou se entendem a recomendação. Falta um plano de validação qualitativa/opt-in que substitua telemetria.
- Escopo é ambicioso para um mantenedor único (importação + motor + IA remota + IA local + Story/Arte 3D + clima + relatórios + fase Começo), aumentando custo de manutenção e risco de profundidade desigual.

**Como chegar a 5/5**

- Formalizar um protocolo leve de pesquisa com usuários reais (5–8 sessões moderadas por fase), com roteiro de compreensão da recomendação e métricas qualitativas.
- Definir métricas de sucesso opt-in e locais (não analytics de terceiros), ou um diário de uso estruturado no piloto, para fechar o loop produto→aprendizado sem trair o local-first.
- Registrar explicitamente critérios de “não fazer”/depreciação para manter o foco (ex.: revisar custo de Story/Arte vs. núcleo Coach).

---

### 3.2 Requisitos, ADRs e documentação — **4,5 / 5**

**O que existe e evidências**

- 85 arquivos de ADR em `docs/adr/`, com contexto, decisão, alternativas, consequências e status; `DECISIONS.md` mantém índice e histórico de revisões.
- `SPORTS_SCIENCE.md` é fonte de verdade com hierarquia de evidência A–E, catálogo de regras/evidências, versões de motor e goldens canônicos.
- `PROGRESS.md` registra sessões com objetivo, causa, concluído, verificação e pendências; `ROADMAP.md` organiza fases e critérios de aceite; `TESTING.md`, `DESIGN_SYSTEM.md`, `DATA_MODEL.md`, `PRIVACY.md`, `RUNBOOK.md` complementam.
- Existe prática comprovada de auditoria independente e reauditoria (ex.: auditoria da esteira, ADR 0087, PRD de IA local com ledger de alegações M/P/S/I).

**Pontos fortes**

- Rastreabilidade excelente: regra → evidência → teste → golden → documentação.
- Decisões de trade-off são explícitas (R8 revertido, Room sem SQLCipher, sem backup restore, `GUIDED` fora do MVP, token do proxy reconhecido como risco).
- Documentos são escritos para serem auditados: têm versão, data, status e “o que mudou”.

**Lacunas e riscos (drift concreto encontrado)**

1. `docs/ARCHITECTURE.md` (v1.22, 10/12): diagrama cita `Room v25 / SQLite` (linha 25); §6.6 cita “o motor atual grava `weekly-plan-v9`” (linha 293), embora o schema atual seja **v28** e o motor **weekly-plan-v15 / daily-prescription-v12** (a própria linha 195 diz v15/v12); §7 cita “`MeuCoachDatabase` v27” (linha 319) contra v28 real.
2. `docs/DATA_MODEL.md` (v2.7): o diagrama ER ainda lista `COACH_MESSAGE`/`COACH_SUMMARY` (linhas 34–47), tabelas removidas na migração 20→21 (ADR 0055); cita `weekly-plan-v9` em texto de `WeeklyPlan` apesar de v15.
3. `docs/SPORTS_SCIENCE.md` (v1.30): §6.2 ainda diz que a inclinação da esteira “ainda não é capturada” e que F1–F4 estão pendentes, apesar de F4 completa no ADR 0085 e `inclinePercent` em v28; §8.9 ainda diz “clima automático fica para a Fase 2 (P2-07)” e menciona o antigo texto “vou correr na esteira” antes de descrever P2-07/ADR 0079 implementado e o switch atual.
4. `docs/TESTING.md` (v1.51): os último totais explícitos são 3.953/3.957 testes (05/12); o snapshot atual tem 4.576 `@Test` e o bloco “Evidência atual” não foi consolidado.
5. `docs/ROADMAP.md` (v1.145): 15 caixas `[ ]` remanescentes, algumas conflitando com o próprio texto (ex.: P1-18 com eval F1d/F2d descritos como concluídos e item “Eval de 30 cenários” ainda desmarcado).
6. Não há verificação automática em CI de links Markdown, consistência de versão de schema/motor em docs, ou números de teste/cobertura contra o código.

**Como chegar a 5/5**

- Corrigir os trechos obsoletos acima e estabelecer uma regra de “single source of truth” para versões de schema/motor (ex.: gerar trechos de `ARCHITECTURE`/`DATA_MODEL` a partir de constantes ou validar por script em CI).
- Adicionar ao CI um job leve de documentação: links quebrados, referências a arquivos, número de schema/engine contra código, checagem de itens de roadmap concluídos.
- Publicar um bloco “Estado atual” consolidado em `TESTING.md` com contagem por módulo e data.

---

### 3.3 Arquitetura e modularidade — **4,0 / 5**

**O que existe e evidências**

- Módulos reais: `:app` (Android app), `:core:model` (Kotlin JVM), `:core:domain` (Kotlin JVM), `:core:coach-contract` (Kotlin JVM), `:core:data` (Android library), `:core:designsystem` (Android library). Grafo em `docs/ARCHITECTURE.md` §4 e `settings.gradle.kts`.
- Domínio e modelo são comprovadamente puros: nenhum `import android.*`, Room, Compose ou Hilt em `core/domain/src/main`, `core/model/src/main`, `core/coach-contract/src/main`.
- Princípios aplicados no código: adapters para toda entrada externa; `TimeProvider`/`Clock` injetados (ADR 0022); decisão única do dia persistida e versionada; motor determinístico com `inputsHash`; repositórios como fronteira; use cases explícitos em `app/application/` (25 arquivos); Hilt com módulos separados (`AppModule`, `DataModule`, `CoachModule`, `StoryModule`, `LevelModule`, `WorkManagerModule`).
- Ciclos de evoluição respeitam versionamento de motor (`weekly-plan-v15`, `daily-prescription-v12`, `macro-plan-v2`) e replay vivo (cache de prompts/schemas compartilhado em `core:coach-contract`).

**Pontos fortes**

- Fronteira domínio↔Android é limpa e verificável; permite testes JVM rápidos e reuso conceitual no proxy/backend.
- `TimeProvider`/`ProfileTimeProvider` com fuso do perfil e fallback explícito pré-onboarding; relógio único injetado.
- `core:coach-contract` é uma decisão arquitetural elegante: prompts, schemas e `VERSION` compartilhados entre app e proxy, com teste de fingerprint.
- Dependências de módulo são enxutas; `core:coach-contract` não depende de nada.

**Lacunas e riscos**

1. **Monólito `:app` grande:** 316 arquivos de produção e ~63 mil linhas, com 35 ViewModels e 15 `*Screen` principais; a própria arquitetura reconhece que módulos `feature:*` não existem. O critério declarado (build > 8 min, > 2 devs) é razoável, mas o custo de navegação e acoplamento já aparece.
2. **Hotspots de complexidade:** `TodayScreen.kt` 3.398 linhas; `WeeklyPlanGenerator.kt` 2.362; `CoachViewModel.kt` 1.480; `PlanReplanner.kt` 996; `MeuCoachDatabase.kt` 957 (27 migrações no mesmo arquivo); `ActivityDetailViewModel.kt` 952; `Main.kt` do proxy 774. `DataResetCoordinator` recebe ~26 dependências; `ActivityDetailViewModel` ~14; `todayState` tem ~20 parâmetros (todos no baseline do detekt).
3. **Sem enforcement automático de regras arquiteturais:** a pureza do domínio é verificada por inspeção/declaração, não por teste de arquitetura (Konsist/ArchUnit-like) no CI. `./gradlew -q projects` mostra o grafo, mas não impede uma importação proibida nova.
4. **Interfaces de repositório concretas:** os use cases dependem de classes concretas de `core:data`, o que empurra testes de ViewModel/use case para Robolectric/Room in-memory em vez de fakes puros (ver §3.14).
5. **DI centralizado:** `DataModule.kt` com 416 linhas concentra providers; aceitável no porte atual, mas sinal de acoplamento de composição.

**Como chegar a 5/5**

- Extrair seções de `TodayScreen` em componentes/composable files coesos por responsabilidade e reduzir `WeeklyPlanGenerator`/`PlanReplanner` em unidades nomeadas (fases de cálculo, agenda, qualidade, taper, longão), sem mudar comportamento, com goldens como rede.
- Adicionar um teste de arquitetura no CI que falhe se `core:model`/`core:domain`/`core:coach-contract` importarem Android/Room/Compose/Hilt, e que documente dependências permitidas.
- Introduzir interfaces de porta para os repositórios mais consumidos por ViewModels (ou fakes compartilhados em `:core:testing`) para reduzir dependência de Robolectric.
- Dividir `MeuCoachDatabase.kt` em arquivos de migração por faixa/versão mantendo o registro central.

---

### 3.4 Modelo e domínio puro — **4,5 / 5**

**O que existe e evidências**

- `core:model` com 14 arquivos/1.100 linhas: tipos e unidades (`Pace`, `Distance`, atividades, enums, `ActivityModality`, `ModalitySource`, `WeatherHeat`, etc.).
- `core:domain` com 129 arquivos/24.647 linhas cobrindo zonas, carga, prontidão, prescrição, plano, reajuste, prova, recuperação, histórico, graduação, Coach, parsers, story, clima (política de calor), etc.
- Regras de tempo: `TimeProvider` em `:app/time/TimeProvider.kt`; relógio único `provideClock()`; a grande maioria dos usos de `System.currentTimeMillis` está em Story/artefatos (nomes de arquivo/sweepers) e não em regra de negócio de treino; repositórios recebem `Clock` injetado.
- Determinismo: `inputsHash`/canonical, motores versionados, `supersedesId` em prescrições, revisões auditáveis de plano, goldens de regressão.

**Pontos fortes**

- Dado ausente como `null` é prática consistente no modelo e nos goldens.
- Cadeia de decisão do dia bem separada: plano (intenção) → prescrição (autoridade do dia) → execução/evidência (`ACTIVITY`, `MANUAL`, `LEGACY_UNVERIFIED` preservado).
- Regras fisiológicas não ficam na UI; a UI renderiza estado e copia rationale.
- 96,27% de linhas e 78,66% de branches no domínio, com gates e goldens.

**Lacunas e riscos**

- 3 `!!` em código de produção (`WeekDayPreferenceSheet`, `ActivityTrendsCalculator` linhas 117–118); o guia pede evitar `!!`.
- `TodayViewModel.kt` concentra muito cálculo/estado (1.480 linhas; `todayState` com ~20 parâmetros e `buildSignals` complexo no baseline) — parte do que poderia ser domínio puro ou mapeadores menores vive no ViewModel.
- `LevelGraduationEngine.validEfforts` ainda conta esforços de 20–35 min com FC independentemente da modalidade para a `R-LVL-01` (pendência registrada no próprio `PROGRESS.md`, não é calibração de pace). Decidir em fatia própria.
- `ActivityTrendsCalculator` faz dois `!!` em campos opcionais; trocar por tratamento explícito reduz risco de crash em dados importados anômalos.

**Como chegar a 5/5**

- Eliminar `!!` de produção e transformar `todayState` em funções puras/mappers nomeados no domínio ou em um arquivo de apresentação com testes diretos.
- Resolver a decisão de modalidade na `R-LVL-01` com teste e emenda de doc.
- Adicionar testes de invariantes (property-based) para monotonicidade, limites, ausência de NaN/negativos, planos que respeitam restrições (previsto em `SPORTS_SCIENCE.md` §11 e ainda não configurado).

---

### 3.5 Ciência do esporte, prescrição e explicabilidade — **4,5 / 5**

**O que existe e evidências**

- `docs/SPORTS_SCIENCE.md` v1.30 com hierarquia A–E, regras `R-*`/evidências `EV-*`, fórmulas (TRIMP, rTSS, sRPE, CTL/ATL/TSB, ACWR, HRV em ln rMSSD, VDOT, paces), protocolos de calibração Tier A/B/C, guardrails de segurança, prescrição, taper, recuperação pós-prova, calor, esteira e Começo.
- Catálogo de regras/evidências espelhado em `ExplanationCatalog.kt`; UI mostra rationale, regra, evidência, confiança, dados usados e ausentes.
- Goldens de cenários completos (LOAD, READY, PER, VOL, UPGRADE, TAPER, LONG-RUN-RAMP, QUALITY-ADJACENCY, BEGINNER-TAPER, START, etc.) e fixtures em `fixtures/golden/`.
- Auditorias científicas independentes registradas, com correções de mecanismo (ex.: HRV log, viés PMC, esteira, ACWR confiável, sRPE “conserva mas não acelera”, Começo com exceção escopada `LIMITED`).
- Regra de modalidade (ADR 0085): dose conta igual, pace não mistura, sem fator de conversão inventado; calibração só outdoor; prova em esteira só com confirmação; comparação ciente de modalidade.

**Pontos fortes**

- Explicabilidade não é cosmética: `ruleId`/`evidenceId`/`confidence` acompanham a recomendação, e testes verificam vocabulário/ausência de IDs internos na UI.
- Conservadorismo é codificado em guardrails e goldens (doença/vermelho, sono curto, ACWR, iniciante sem qualidade estruturada, sem dados não aumenta carga).
- Regras `LIMITED` têm política explícita; exceção do Começo é estreita e documentada.
- Testes de domínio cobrem fórmulas, bordas e cenários; evolução de regras sempre bumpa versão de motor e gera golden.

**Lacunas e riscos**

- Muitas decisões são **convenções de produto** (`LIMITED`) e não evidência forte; o documento é honesto sobre isso, mas o risco de “falsa precisão” permanece para usuários finais que leem números.
- Validação fisiológica/estatística com dados reais além do usuário 0 não existe; P1-12 e piloto do Começo são exatamente os critérios para ajustar pesos/paces.
- Trechos obsoletos em `SPORTS_SCIENCE.md` (§6.2 e início do §8.9) contradizem o estado implementado e podem confundir auditoria/reuso.
- Property-based tests e comparação com implementações independentes (previstas no §11) ainda não estão no build; o fuzz cobre só FIT.

**Como chegar a 5/5**

- Corrigir os trechos obsoletos e adicionar ao documento um resumo “implementado vs. decisão” por regra (ou coluna), reduzindo ambiguidade.
- Executar P1-12/piloto com protocolo pré-registrado e registrar desvios/ajustes com ADR e versão de motor.
- Implementar testes de propriedades no domínio para as invariantes listadas no próprio `SPORTS_SCIENCE.md` §11.

---

### 3.6 Qualidade de código e estilo Kotlin — **4,0 / 5**

**O que existe e evidências**

- Spotless + ktlint (`.editorconfig`, override para `@Composable`/`@Preview`), Detekt `maxIssues=0` com config compartilhada (`config/detekt/detekt.yml`), baselines por módulo.
- Código sem `TODO`/`FIXME`/`HACK` em produção; sem `fallbackToDestructiveMigration`; nomes de código em inglês, copy em pt-BR.
- Kotlin moderno (value classes, data classes imutáveis, sealed interfaces, flows), DI com Hilt, estrutura de testes consistente, uso de `runCatching` em bordas.
- Configuração de build consciente: version catalog, configuration cache, cache de build, parallel, `nonTransitiveRClass`, três ABIs excluídas para reduzir peso.

**Pontos fortes**

- Disciplina de formatação e análise estática integrada ao `check` em todos os módulos relevantes.
- Detekt focado em bugs/risco (SwallowedException, TooGenericExceptionCaught, complexidade, MaxLineLength 120, ReturnCount) sem brigar com Compose.
- Baseline de dívida é pequeno e explícito; código novo não pode piorar.

**Lacunas e riscos**

- **Arquivos e métodos gigantes:** `TodayScreen.kt` (3.398 linhas), `WeeklyPlanGenerator.kt` (2.362), `CoachViewModel.kt` (1.480), `PlanReplanner.kt` (996), `MeuCoachDatabase.kt` (957), `ActivityDetailViewModel.kt` (952), `ArtStudioContent.kt` (2.025), `StoryStudioSheet.kt` (1.256), `OnboardingScreen.kt` (1.094), `Main.kt` do proxy (774). O baseline do detekt registra `LargeClass`, `LongMethod`, `CyclomaticComplexMethod` em pontos críticos (gerador, replanner, prescrição), e `@Composable` é isento de `LongMethod`, deixando telas crescerem sem alarme.
- **Relatório de lint com ~207 avisos:** muitos `UseKtx` (76), `LogNotTimber` (dezenas), `ModifierParameter` em Composables, `PluralCandidate`, `UsableSpace`, `ApplySharedPref` (2 `commit()`), `OldTargetApi` (targetSdk 36 vs compileSdk 37). Nenhum bloqueia o build, mas são dívida visível e parte é trivial.
- **`!!` em produção:** 3 ocorrências, incluindo duas em `ActivityTrendsCalculator` sobre campos opcionais de atividade — risco desnecessário com dados importados.
- **Copy inline:** a maior parte dos textos pt-BR está em literais Kotlin/Compose; `strings.xml` tem apenas 120 strings. Isso é coerente com app pt-BR único e testes de vocabulário, mas dificulta localização futura e revisão centralizada de copy.
- **Baseline do detekt pode mascarar crescimento:** não há teste/limite para o tamanho dos arquivos ou número de achados por baseline.

**Como chegar a 5/5**

- Criar um plano de redução de hotspots (extração de seções de `TodayScreen`, decomposição de `WeeklyPlanGenerator`/`PlanReplanner`, extração de migrações, providers do proxy) com metas por arquivo e proteção por goldens/testes.
- Eliminar `!!`, tratar `UseKtx`/`ModifierParameter`/`ApplySharedPref` e revisar `LogNotTimber` (ou documentar a política de logs).
- Adicionar limite de complexidade/tamanho para arquivos novos e impedir novos itens no baseline sem justificativa no PR.
- Decidir explicitamente sobre recursos de string (continuar inline com gate de vocabulário ou migrar telas-chave para `strings.xml`).

---

### 3.7 Dados, persistência e integridade — **4,5 / 5**

**O que existe e evidências**

- Room v28 (`MeuCoachDatabase.VERSION = 28`), 15 entidades, 15 DAOs, repositórios fronteiriços, 27 migrações explícitas 1→2 … 27→28 registradas em `MeuCoachDatabase.kt` e testadas em `MeuCoachDatabaseMigrationTest` (24 métodos cobrindo cadeias 1→28, 2→28, …, 27→28 com `MigrationTestHelper` em Robolectric).
- Sem `fallbackToDestructiveMigration`; schemas exportados em `core/data/schemas/`; migrações são aditivas/backfill conservador (não inventam histórico; `NULL` = desconhecido).
- Escritas transacionais importantes: importação de atividade + laps + blob; `TrainingPlanRepository.applyReplan`/`applyUpgrade`/undo/antecipação; `SessionAnticipationWriter`; reset de dados com `DataEpochStore` + `DataWriteMutex`.
- Lixeira de 7 dias, `TrashPurgeWorker`, export JSON explícito com `includeTrash` opt-in, exclusão total de modelo do Coach offline e cache de clima; backup Android desativado (`allowBackup="false"`, `dataExtractionRules`, `fullBackupContent="false"`).
- `SampleBlobCodec` `gzip-columnar-v1` para séries temporais; UUID v7 gerado no cliente; datas UTC + `zoneId` + `localDate`.
- Isolamento de dados de saúde: `fixtures/private/` ignorado, scripts de sanitização em `tools/`, nenhum dado privado rastreado (verificado com `git ls-files`).

**Pontos fortes**

- Cadeia de migração 1→28 exaustivamente testada é um diferencial forte de maturidade Android.
- Preocupação explícita com histórico: `LEGACY_UNVERIFIED` não vira verdade, snapshots de revisão preservam o passado, `supersedesId` mantém prescrições antigas.
- Reset coerente com época e mutex evita corridas entre importação/saúde/lembretes/limpeza.
- Política “ausente é `null`” aplicada no banco, export e domínio.

**Lacunas e riscos**

- **Dados de saúde sem criptografia em repouso nem biometria** — decisão explícita do ADR 0006 para MVP pessoal; é um risco residual relevante se o app for distribuído com dados sensíveis (dispositivo desbloqueado/acesso físico).
- **Export não é restore** (decisão D10 do MVP) e **não inclui o estado DataStore do Começo** (`StartToRunStore`: estágio, semana, triagem/data/versão) — o próprio ADR 0087 registra export como pendência da Fase B. Um usuário que exporta e perde o aparelho não reconstrói a fase Começo nem preferências locais.
- `MeuCoachDatabase.kt` concentra todas as 27 migrações em 957 linhas; funcional, mas aumenta risco de conflito/erro em edição e dificulta revisão.
- Não há teste de corrupção/recuperação de banco em nível de arquivo ou de upgrade a partir de um banco real grande (os testes usam schemas sintéticos).
- Cache de clima e preferências têm TTL/reset bem definidos, mas a lista de preferências fora do export (tutorial, tema, opt-ins, override de esteira por data, `StartToRunStore`) merece uma matriz explícita “exportável / resetável / esperado” para auditoria.

**Como chegar a 5/5**

- Definir e documentar uma matriz de dados exportáveis vs. resetáveis, incluindo `StartToRunStore` no export (mesmo que restore completo fique fora do MVP, exportar o estado é barato).
- Planejar backup/restore criptografado opcional (ou reavaliar ADR 0006) antes de distribuição ampla com dados de saúde.
- Separar migrações por arquivo e adicionar testes de upgrade com bancos maiores/fixtures de dados de migração representativos.

---

### 3.8 Importação, parsers e deduplicação — **4,5 / 5**

**O que existe e evidências**

- FIT próprio (`FitParser`, `FitReader`, `FitCursor`, `FitCrc`) cobrindo headers 12/14 bytes, little/big endian, CRC, compressed timestamps, tipos base, developer fields, fallbacks e exceções tipadas; versão de parser 1.1.0.
- TCX e GPX com `SecureXml` (desabilita DOCTYPE, entidades externas, DTD externa, XInclude, acesso externo a DTD/schema, entity resolver vazio, error handler), versões 1.2.0, `movingTimeSec = null`, derivacão de modalidade com evidência de rota real.
- Deduplicação em duas camadas: SHA-256 exato + chave de atividade com tolerâncias (±1 s, ±2 s, ±1%), preferência FIT > TCX > GPX, `alternates`, `TRASH_CONFLICT`.
- Fila persistente WorkManager (`ImportWorker` com `HiltWorkerFactory`), staging privado com SHA-256, `ImportFailurePolicy` (retry só transitório, orçamento de tentativas, falha permanente), reconciliação de jobs antigos, notificação de import concluído, oferta reativa para vincular corrida do dia.
- Fixtures: 4 FIT reais sanitizados, 3 TCX reais sanitizados, 2 GPX sintéticos, golden JSON; `FitParserFuzzTest` com truncamentos/flips/inserções/lixo e repro determinístico; gate de branches do pacote FIT ≥ 90% (93,01% documentado, 99,8% linhas no relatório).
- Testes de importação, staging, coordinator, share intent reader, dedup e detalhe com fixtures reais sanitizadas (`RealFixturesDetailTest`).

**Pontos fortes**

- O parser de maior risco (FIT) tem estratégia de validação séria: fixtures reais + referência `fitdecode` documentada + fuzz + gate de cobertura de branches.
- TCX/GPX tratam XML não confiável com hardening explícito; erros não vazam exceções não tratadas.
- Proveniência e modalidade são modeladas no dado importado (`parserVersion`, `modalitySource`), não inferidas depois sem rastro.
- Deduplicação e substituição são idempotentes e testadas em múltiplos formatos.

**Lacunas e riscos**

- **Fuzz/property tests só para FIT.** TCX/GPX/CSV e o JSON de export/payload do Coach não têm fuzzing dedicado; `SecureXml` é defesa importante, mas parsers XML e CSV ainda podem ter casos de entradas adversariais não cobertos (encoding, namespaces, números enormes, XML deeply nested).
- **GPX real não está no repositório** (apenas sintético), o que é correto por privacidade, mas reduz a fidelidade de fixtures para variações reais de extensões/encoding.
- Importação de dados diários por CSV é mais simples (cabeçalho validado), sem fuzz/limites de tamanho documentados.
- Não há teste de desempenho/memória de importação de arquivos grandes (séries longas, múltiplos formatos) nem de import concorrente em lote.

**Como chegar a 5/5**

- Adicionar fuzz determinístico para TCX/GPX/CSV (mutação de bytes/XML, entidades, profundidade, encoding, números extremos) com contrato “resultado ou exceção tipada, nunca exceção inesperada”.
- Criar fixtures sintéticas adicionais para GPX/TCX com casos de borda (pausas, elevação ausente, potência, cadência, múltiplos laps, timestamps duplicados).
- Medir tempo/memória de importação em arquivos grandes e definir limites/streaming se necessário.

---

### 3.9 UI/UX, design system e acessibilidade — **4,0 / 5**

**O que existe e evidências**

- Design system em `core:designsystem`: tokens DTCG em `design/tokens/meucoach.tokens.json` e Kotlin (`McColors`, `McTypography`, `McShapes`, `McTheme`), componentes (`McCard`, `McButtons`, `McStat`, `McCharts`, `McPill`, `McGauge`, `McBottomBar`, `McEmptyState`, `McConfidenceBadge`, etc.), fontes com licenças (Geist/Inter em `third_party/fonts`, fontes de arte com `notice_art_fonts.txt`).
- `docs/DESIGN_SYSTEM.md` v2.11 documenta marca, princípios, tokens, componentes, conteúdo, acessibilidade e decisões de UX por fatia (Hoje, sheets, 200%, contraste, política de links, etc.).
- 30 classes `*ScreenshotTest` e 177 imagens golden em `app/src/test/screenshots`; 93 arquivos de teste usam Compose UI Test; ~45 arquivos de teste tocam acessibilidade/48 dp/`fontScale`/`contentDescription`.
- Testes funcionais cobrem estados loading/empty/error, dark/light, telas estreitas 360 dp, fonte 200%, semântica de switch/toggle, heading, live region, política de links (seta + 48 dp), vocabulário canônico (`ContentVocabularyUiTest`, `TodayMicrocopyTest`), etc.
- Tema dark-first e light completo; único hex fora do design system em produção (1 ocorrência).

**Pontos fortes**

- Consistência de linguagem e voz é tratada como requisito de produto com testes (`COMMUNICATION.md`, `GLOSSARY.md`, gates de vocabulário, “sem IDs técnicos na superfície comum”).
- Testes de acessibilidade e 200% são parte da suíte, não só checklist manual (ainda que a validação física esteja pendente).
- Design system tem componentes reutilizados e documentação de decisões; telas evitam hex solto.
- Regressão visual é automatizada via Roborazzi no CI (separado do teste lógico).

**Lacunas e riscos**

- **Validação em aparelho pendente:** TalkBack físico, 200% global e diversos fluxos recentes (switch “Correr na esteira hoje”, fluxo de replanejamento no sheet, antecipação para hoje, etc.) ainda não foram conferidos no aparelho conforme `PROGRESS.md` (26 menções de pendência de validação no arquivo).
- **IA local com acessibilidade adiada** por decisão do usuário 0 (L5) — a tela “Dados e serviços → Coach offline” e o fluxo de download/switch/modelos não têm validação TalkBack/200% registrada.
- **Sem testes instrumentados** (`androidTest` = 0): toda a cobertura de UI é Robolectric/Compose UI Test em JVM; comportamento real de IME, back gesture, lifecycle, fontes do sistema, gestos e animações não é exercitado automaticamente.
- **Roborazzi tem histórico de goldens problemáticos:** os 4 `TodayLoad*` narrow-200 e `coach-run-analysis-*` apareceram como falhas/drift em sessões anteriores; o `PROGRESS.md` registra execuções focadas verdes recentes, mas não há confirmação consolidada no snapshot desta auditoria.
- `TodayScreen.kt` com 3.398 linhas mistura layout, estado local de sheets/diálogos, regras de apresentação e copy; alto custo de manutenção e risco de regressão cruzada.
- Ausência de adaptação explícita para tablets/dobráveis/paisagem além do essencial; `StoryReplayActivity` é portrait-locked (justificado pelo vídeo 9:16, mas é um trade-off de acessibilidade/uso).
- Muitos textos inline (ver §3.6), sem recursos para localização; contraste AA é documentado/testado nos casos-chave, mas não há gate automático de contraste para todo par de tokens.

**Como chegar a 5/5**

- Executar e registrar a validação física de TalkBack/200% em todas as telas e fluxos recentes, incluindo IA local; corrigir achados e transformar roteiros em testes instrumentados (`androidTest`) para os fluxos críticos.
- Zerar a dívida de goldens problemáticos e estabelecer política de atualização com revisão visual registrada.
- Quebrar `TodayScreen` em componentes coesos e extrair o estado de diálogos/sheets para um `TodayUiState`/controller testável.
- Adicionar gate de acessibilidade no CI (ex.: testes de semântica/alvo mínimos em componentes-chave, lint a11y) e revisar adaptação para telas grandes.

---

### 3.10 Plataforma Android, build, performance e release — **2,5 / 5**

**O que existe e evidências**

- Stack atual e coerente: AGP 9.4.1, Gradle 9.8.2, Kotlin 2.4.21, KSP 2.3.12, JDK 17, Compose BOM 2026.09.00, Material 3, Hilt 2.60.1, Room 2.8.5, WorkManager 2.12.0, Health Connect 1.1.0, Vico 3.3.1, MapLibre 13.7.1, LiteRT-LM 0.20.1, DataStore 1.3.0 (version catalog).
- `compileSdk 37`, `targetSdk 36`, `minSdk 31`; edge-to-edge (`enableEdgeToEdge()`); `ndk.abiFilters` arm64-v8a/x86_64; exclusão de JNI LiteRT x86_64 para reduzir APK universal; `java.time` nativo (minSdk 31); sem dynamic color (marca manda).
- Manifesto cuidadoso: permissions mínimas de Health Connect + `POST_NOTIFICATIONS`; FGS `data-sync` para Story; `INTERNET`; localização removida via `tools:node="remove"`; `usesCleartextTraffic="false"`; `allowBackup="false"` + data extraction rules; `FileProvider` não exportado; WorkManager com `HiltWorkerFactory` e remoção do initializer; `uses-native-library` opcionais para GPU LiteRT.
- Build configurado com version catalog, configuration cache, build cache, parallel, `nonTransitiveRClass`, `mise.toml` fixando Java 17; `install.sh` robusto para instalar debug com token, export/import de keystore, backup/restore via `run-as` excluindo modelos locais; CI instala SDK 37/build-tools 37.0.0.
- Performance pontual medida manualmente (ex.: abertura a frio 367 ms no S24U em sessão anterior; eval local com latências).

**Pontos fortes**

- Escolhas de plataforma são atuais e bem fundamentadas (minSdk 31, sem legacy support, FGS correto para API 34+, native libs opcionais, ABIs limitadas).
- Cuidado real com manifesto/backup/segurança/Worker, raro em projetos pessoais.
- `install.sh` resolve problemas reais de desenvolvimento em duas máquinas/debug keystore com backup sem modelos.

**Lacunas e riscos (o maior bloco de dívida para avançar)**

1. **Release não é release:** `release { isMinifyEnabled = false }`; `proguard-rules.pro` vazio; sem `signingConfig` no Gradle; `versionCode = 1`, `versionName = "0.1.0"`; sem `bundle` configurado; CI só compila `assembleDebug`. O R8 foi tentado e revertido porque quebrou o JNI do LiteRT (registrado no `PROGRESS`/ADR 0084), mas não há plano/regressão automatizada para habilitá-lo com regras de keep corretas.
2. **Tamanho e performance não são monitorados:** APK debug 141 MB; modelo E2B 2,59 GB é download separado (correto), mas libs nativas MapLibre/LiteRT pesam; não há baseline profiles, macrobenchmark, testes de startup/scroll/energia, nem orçamento de tamanho por ABI no CI.
3. **Compatibilidade de publicação:** targetSdk 36 com compileSdk 37 gera aviso `OldTargetApi`; não há verificação de suporte a páginas de 16 KB (exigência relevante para Play em apps com libs nativas que targetam Android 15+), nem de edge-to-edge/gestos/back preditivo em dispositivos reais; `StoryReplayActivity` é `screenOrientation="portrait"` (lint `LockedOrientationActivity`).
4. **Sem testes instrumentados nem matriz de dispositivos:** API 31–36, OEMs, low-RAM, tablets/dobráveis, GPU Adreno/Mali/CPU fallback do LiteRT não são exercitados automaticamente; o único aparelho de validação real citado é o S24 Ultra do usuário 0.
5. **Sinal de risco no runtime nativo:** o eval local registrou travamento de callback nativo após repetidos `LiteRtLmJniException`, exigindo reinício do aparelho; isso é risco de estabilidade em produção caso a IA local seja distribuída amplamente sem watchdog/isolamento por processo.
6. **`install.sh` é ferramenta de dev, não pipeline de distribuição:** URL de produção e convenções pessoais (ex.: `~/meucoach-*`) estão no script; distribuição para piloto depende de APK manual via Drive.

**Como chegar a 5/5**

- Criar lane de release: signing config via variáveis/keystore fora do repo, `bundleRelease`, R8 com regras de keep para LiteRT/MapLibre/reflexão e teste de fumaça em aparelho, versionamento semântico/versionCode automático, `assembleRelease`/`bundleRelease` no CI.
- Adicionar baseline profile/macrobenchmark (startup, navegação Hoje, import, gráficos) e orçamento de tamanho por ABI no CI; verificar alinhamento 16 KB de libs nativas e `targetSdk` atual.
- Criar matriz mínima de dispositivos/emuladores (API 31, 34/35, 36; arm64; low-RAM) e testes instrumentados de fumaça para import→Hoje→export/reset, permissões, notificações e IA local (fallback seguro).
- Tratar o risco nativo do LiteRT com isolamento/watchdog, limites de memória/térmicos e fallback garantido para proxy/determinístico; validar R8 com o harness de eval.

---

### 3.11 Coach IA remoto e contrato — **4,0 / 5**

**O que existe e evidências**

- Arquitetura em três camadas (ADR 0078): motor decide; app expõe leitura tipada via `CoachFactPack` (atividade, plano, prescrição, execução, prontidão, progresso, prova, guia, regras) sem SQL livre; LLM narra com `factsUsed`.
- `CoachResponseValidator` no domínio: allow-list de números por pacote/dossiê, padrões de pace/bpm, bloqueio de tokens internos (`vdot`, `acwr`, `tss`, `trim`, `ctl`, `atl`, `tsb`, `lthr`, `vo2`), léxico médico/escopo, tamanho de bolhas (3 × 160 no chat), seções de análise (3–4 × 600), `suggestedAction` restrito a `NONE`/`ADJUST_WEEK`/`MISSED_SESSION`/`LESS_TIME`; versão de contrato em `core:coach-contract` (`VERSION = 4`), compartilhado com o proxy via `kotlin.srcDir` e protegido por teste de fingerprint.
- Proxy Ktor stateless (`infra/coach-proxy`), autenticação por `X-Coach-Token`, cadeia DeepSeek → Go → OpenRouter com timeouts e orçamento por kind (`free-answer` 18 s/20 s), thinking configurável, sem log de payload (só status/latência/tokens/custo), alerta mensal não bloqueante (`CoachBudgetTracker`).
- Fluxos de consentimento v4, memória local com TTL (90/180 dias) só de texto validado, procedência `local`/`proxy` persistida em `chat_turns`, fallback determinístico em qualquer falha, evals sintéticos no JVM (F1d 29 válidos + 1 fallback seguro; F2d 30/30) e harness on-device.

**Pontos fortes**

- A separação “IA lê e fala; motor decide” é implementada ponta a ponta, não só documentada.
- Validador e allow-list numérica são fortes contra alucinação de números e prescrição; `factsUsed` é contrato de auditoria.
- Prompts/schemas compartilhados evitam drift app↔proxy e têm teste de fingerprint.
- Privacidade do payload é tratada com minimização (sem nome, GPS, arquivo bruto, timestamps UTC exatos), consentimento explícito e sem log de conteúdo.

**Lacunas e riscos**

- **Token estático compartilhado no APK** (`COACH_PROXY_TOKEN` via `BuildConfig`): qualquer APK distribuído com fallback de nuvem permite extrair o token e consumir cota. O PRD/ADR reconhecem o risco e a IA local mitiga parcialmente, mas o caminho remoto continua exposto se o build for público. Não há autenticação por instalação, atestação do Play Integrity, rotação de token nem limite de taxa por cliente.
- **Proxy sem defesas básicas de abuso:** `call.receiveText()` sem limite de tamanho de corpo; sem rate limiting/CORS/introspecção; `/health` sempre responde `ok` sem checar upstreams; budget tracker em memória (some no restart, só faz `println`, não bloqueia nem alerta para canal externo); `Main.kt` monolítico de 774 linhas com lógica de cadeia/modelos/timeout misturada à rota.
- **Evals são sintéticos e limitados:** 30 cenários F1/F2 no S24U/JVM; não há suíte adversarial sistemática de prompt injection/obfuscação Unicode/tentativas de prescrição indireta nem monitoramento de qualidade/deriva em produção. O `eval` não roda no CI (por depender de token/rede), o que é razoável, mas deveria haver um “golden offline” do parser/validador sempre no CI.
- **Testes do proxy fora do CI:** `infra/coach-proxy` é um build Gradle separado com 53 testes que não são executados pelo workflow principal.
- `free-answer` e prompts mudam por deploy do proxy sem versionamento de release acoplado ao app; o contrato tem `VERSION`, mas não há compatibilidade explícita entre versões de app/proxy documentada em tabela/teste de contrato.

**Como chegar a 5/5**

- Resolver o modelo de autenticação para distribuição: token por instalação via provisionamento, proxy com emissão/rotação, ou remover fallback de nuvem do APK público e oferecer proxy separado; adicionar rate limit, limite de corpo, quota e alerta persistente.
- Modularizar o proxy (rotas, cadeia de upstreams, budget, prompts), adicionar testes ao CI e `/health` com checagem de dependências essenciais.
- Criar suíte adversarial de prompts/validator e um conjunto de evals reproduzíveis offline no CI para parser/validador/allow-list (sem rede).
- Documentar matriz de compatibilidade contrato `VERSION` × app × proxy e estratégia de rollout/rollback.

---

### 3.12 Coach IA local (on-device) — **4,0 / 5**

**O que existe e evidências**

- ADR 0084: IA local como **transporte de `CoachApi`** (não `UpstreamProvider`), roteamento `local → proxy → determinístico` em `RoutingCoachApi`; tiers `OFF/NANO/SMALL/LARGE` por RAM/ABI/storage e switch; `REPLAN_SUGGEST` sempre remoto; `REVIEW`/`ANALYSIS`/`APPLY` apenas no tier LARGE com `structuredAnalysis` (hoje só Gemma 4 E2B).
- Runtime LiteRT-LM (`litertlm-android 0.20.1`), GPU com fallback CPU, thinking desligado por default, uma inferência por vez via `Mutex`, timeouts 30 s (chat) / 120 s (análise), conversão de falha nativa em `IOException` para fallback, logs apenas de transporte/modelo/backend/latência/chars/métricas (nunca payload).
- Catálogo `CoachModelCatalog` com bytes e SHA-256 fixados: Gemma 3 1B (584 MB, Termos do Gemma) default e Gemma 4 E2B (2,59 GB, Apache-2.0) explícito; download em `CoachModelDownloader` retomável (`Range`), verificação de tamanho+SHA-256, espaço ×1,5, Wi-Fi, WorkManager, `.part`, licença exibida, apagável por modelo, espelhamento de URL oficial + mirror com checksum (mitiga espelho).
- Projeção local plana (`CoachLocalAnalysisAdapter`) para contornar limitações do modelo no schema estruturado, reparo/retry dentro do mesmo deadline, mesmo parser e mesmo `CoachResponseValidator` do proxy; `core:coach-contract` compartilha prompts/schemas/`VERSION`; `CoachProvenance` persiste `transport`/`model` em `chat_turns` e a UI mostra “No aparelho · <modelo>”/“Na nuvem”.
- Evidências medidas: L0 Nano indisponível no S24U; L3/L4/L4.1/L5; estruturado local 20/20 válidos, 0 número inventado, máximo 31 s; chat sem rede validado no S24U em 10,1 s; RNF-01 reavaliado (runtime arm64 ~20,43 MB; CPU-only ~17,01 MB; R8 revertido por crash JNI); kill switch `-PcoachLocalRouting=false` com default on desde L5.1.

**Pontos fortes**

- Design de fallback em camadas robusto: qualquer falha local cai no proxy; se ambos falham, cai no determinístico; o usuário nunca fica sem resposta.
- Segurança de supply chain do modelo: checksum, tamanho, licença, download explícito, nunca asset no APK, remoção por modelo e no reset.
- Mesmo contrato/validador do remoto, com adaptação explícita e testada para a projeção plana.
- Privacidade real: resposta local não sai do aparelho; procedência auditável na UI e no banco.
- Decisão baseada em medição (probe, eval, latência, contexto, memória) e documento de auditoria com alegações classificadas M/P/S/I.

**Lacunas e riscos**

- **Um único aparelho de referência (S24 Ultra):** sem matriz de GPUs/OEMs/RAM, o tier LARGE (≥10 GB + 4 GB livres) e o runtime LiteRT podem ter comportamento diferente em outros aparelhos; não há telemetria (por privacidade) nem protocolo de campo para capturar falhas nativas sem dados sensíveis.
- **Estabilidade nativa:** o próprio histórico registra travamento de callback nativo após `LiteRtLmJniException` que exigiu reboot; GPU freeze/crash em produção é risco sério para leigos. Faltam watchdog, limite de tentativas, isolamento e mensagem de recuperação amigável.
- **Custo/UX do download:** 584 MB/2,59 GB, Wi-Fi, espaço ×1,5, apagar por modelo; não há teste de download em redes instáveis/alteração de Wi-Fi ou verificação de integridade em uso (re-hash no startup) documentado? (o store valida arquivo/length; confirmar política).
- **Qualidade do 1B:** não sustenta ANALYSIS/APPLY estruturado; chat/explain/review podem ter fallback frequente (eval F1d 23/30 e F2d 22/30 no E2B; 1B sem paridade estruturada). A UX precisa deixar claro o que cada modelo faz (hoje o catálogo tem descrição, mas a promessa “análise local” só vale para E2B).
- **Acessibilidade do fluxo local adiada** (decisão do usuário 0) e `-PcoachLocalRouting` default on significa que usuários com modelo instalado podem cair em timeout de 30/120 s antes do fallback remoto; o `RoutingCoachApi` deveria limitar a espera local quando o proxy está disponível/qualidade importa, ou explicitar trade-off.
- **R8/JNI:** release minificado quebra o LiteRT; enquanto R8 não for resolvido, o APK de distribuição fica grande e a IA local é um bloqueio para minificação.

**Como chegar a 5/5**

- Matriz de dispositivos/GPUs/RAM com protocolo de eval local repetível (fora do CI), watchdog/limite de tentativas e recuperação segura de engine; medir bateria/térmica/latência em sessões longas.
- Definir política de espera local vs. proxy (timeout curto/condicional quando há rede) e medir UX de fallback.
- Completar acessibilidade TalkBack/200% e fluxos de download/erro/retomada; testes de falha de storage, corrupção, perda de rede.
- Resolver R8 com regras de keep e smoke nativo; verificar 16 KB/ABI.

---

### 3.13 Privacidade, segurança e conformidade — **4,0 / 5**

**O que existe e evidências**

- Local-first: perfil, treinos, check-ins, métricas, planos, prescrições, execuções, histórico do Coach e cache de clima ficam no aparelho; sem conta, ads, analytics ou SDK de rastreamento.
- Backup Android desativado (`allowBackup=false`, `fullBackupContent=false`, `dataExtractionRules` excluindo todos os domínios); `usesCleartextTraffic=false`; `FileProvider` não exportado; permissões de localização removidas do manifesto; `Health Connect` read-only com permissões mínimas; `MainActivity` exportado apenas para launcher + rationale Health Connect; `StoryReplayActivity` não exportado.
- Consentimento explícito do Coach (v4) e de clima (opt-in em `WeatherOptInStore`, default off, desligar apaga cache); minimização de payload remoto (sem nome, GPS, arquivo bruto, timestamps UTC exatos, amostras cruas); memória do Coach TTL e apagável; export/delete/reset transacionais; `DataEpochStore` + `DataWriteMutex`.
- Modelo local com download verificado (SHA-256/tamanho), licença exibida, nunca no APK, apagável por modelo; nenhuma resposta local sai do aparelho.
- `docs/PRIVACY.md` documenta o que fica no aparelho, o que pode sair por destino (proxy, Open-Meteo, Hugging Face, Health Connect), Data Safety (pontos a confirmar), regras de engenharia (nunca logar prompt/resposta/nome/GPS/timestamp exato).
- Fixtures sanitizadas (`tools/sanitize_fit.py`, `tools/sanitize_tcx.py`), `fixtures/private/` ignorado, sem segredos rastreados; `SecureXml` contra XXE; sem logs de payload no proxy e no app para Coach (logs só de transporte/modelo/backend/métricas).

**Pontos fortes**

- Privacidade é arquitetura, não texto: minimização, consentimento, procedência, retenção, exclusão e ausência de analytics são verificáveis no código.
- A IA remota é opcional e read-only; a IA local é o caminho de privacidade máxima.
- Tratamento de XML não confiável e uploads/downloads com checksum são cuidados acima da média.

**Lacunas e riscos**

- **Em repouso:** sem SQLCipher/biometria (ADR 0006, decisão MVP), dados de saúde e export JSON ficam legíveis em storage privado se o dispositivo estiver desbloqueado/comprometido; não há `FLAG_SECURE` nas telas com dados de saúde.
- **Token do proxy no APK** (ver §3.11): segredo distribuído; sem autenticação por instalação, extraível por descompilação.
- **Governança de segredos/supply chain:** sem verificação de dependências (`verification-metadata.xml`/lockfiles), sem Dependabot/Renovate, sem secret scanning/SAST (CodeQL) no CI; `actions` não fixadas por SHA; dependência debug `com.google.mlkit:genai-*` só debug (bom), mas o processo de revisão de dependências é manual.
- **Conformidade Play/LGPD:** `PRIVACY.md` diz explicitamente que não é texto jurídico publicado e que Data Safety precisa ser confirmado; não há política de privacidade pública/URL, formulário Data Safety finalizado, contrato de tratamento com provedor (proxy usa VPS nos EUA), nem análise de transferência internacional para o caminho remoto (o próprio PRODUCT menciona EUA, mas falta artefato legal).
- **Telemetria de crash/qualidade ausente por design:** privacidade preservada, mas suporte a usuários reais fica cego; precisa de decisão explícita (opt-in diagnóstico local/exportável ou protocolo manual).
- **Superfície de debug:** `install.sh` usa `run-as` em builds debug (correto), mas builds debug com token embutido e `debug` manifest precisam ficar claramente fora de distribuição; não há checagem de que artefatos debug nunca sejam publicados.

**Como chegar a 5/5**

- Reavaliar ADR 0006 para distribuição: criptografia em repouso (SQLCipher/SQLDelight ou envelope), biometria/`FLAG_SECURE` opcional, proteção de export; ou registrar aceitação formal de risco no contexto legal.
- Publicar política de privacidade revisada e Data Safety; documentar subprocessadores, retenção e transferência internacional; provisionar autenticação não-secreta no APK.
- Adicionar ao CI dependency verification/lockfiles, Dependabot/Renovate, secret scanning, SAST e fixação de actions por SHA.
- Definir diagnóstico opt-in privacy-preserving (ex.: contadores locais exportáveis manualmente, sem payload) e protocolo de suporte.

---

### 3.14 Testes e garantia de qualidade — **4,0 / 5**

**O que existe e evidências**

- 4.576 métodos `@Test`: `:app` 2.379 (relatório de build: 0 falhas/0 erros), `:core:domain` 1.716, `:core:data` 344, `:core:model` 70, `:core:coach-contract` 14, proxy 53.
- Estratégia em camadas documentada (`docs/TESTING.md`): unitários JVM, goldens JSON, migrações Robolectric, Compose UI Test, Roborazzi screenshots, render de gráficos, evals on-device (debug), fuzz FIT; 0 `@Ignore`/`@Disabled` no código auditado; zero TODO em produção.
- Gates de cobertura: `core:domain` ≥85% linhas (real 96,27%), `core:data` ≥85%, `core:coach-contract` ≥85%, `:app` ≥78%, FIT branches ≥90%; Spotless, Detekt, Lint e Roborazzi no `check`/CI (screenshots em step separado).
- 30 classes de screenshot e 177 goldens; testes de acessibilidade/200% em telas-chave; testes de vocabulário/conteúdo; goldens de regras de domínio; testes de importação com fixtures reais sanitizadas; testes de migração 1→28; fuzz FIT com repro determinístico.
- Documentação registra flakes e achados com honestidade (ex.: `TodayViewModelPersistTest` sob carga, `TodayLoad*` narrow-200, `coach-run-analysis-*`).

**Pontos fortes**

- Volume e profundidade excepcionais para um app pessoal; cobertura de domínio excelente com gates e goldens que protegem regressão de regra.
- Testes de regressão nomeados por bug/achado e TDD praticado nas sessões documentadas.
- Validador/contrato/eval do Coach têm testes em domínio, app, proxy e harness local.

**Lacunas e riscos**

1. **Flake recorrente sem correção raiz:** `TodayViewModelPersistTest > upgrades a stale stored week on opening` (timeout de StateFlow sob carga, 30 s) foi registrado em 13/12, 15/12 e 16/12 (`PROGRESS.md` linhas 21, 101, 441, 602, 942, 984). O `AGENTS.md` §7 diz “se um teste for flaky, conserte ou remova com justificativa; não ignore” — a regra não está sendo cumprida. A causa provável está em testes de ViewModel com `runBlocking`, `Dispatchers.Main`/Robolectric e `delay` reais.
2. **Higiene de testes de corrotinas:** 83 arquivos usam `runBlocking` e só 1 usa `runTest`; há dezenas de `delay`/`Thread.sleep` em testes (47 ocorrências, incluindo `Thread.sleep(300/500)` em screenshots). Isso encarece a suíte (relato de 3m39s no `TESTING.md`) e favorece flakes sob paralelismo/carga.
3. **Zero testes instrumentados (`androidTest`) e zero E2E automatizado:** fluxos reais (SAF/share, permissões Health Connect, WorkManager/foreground, notificações, IME, back gesture, GPU/Runtime local) são validados manualmente. `TESTING.md` reconhece 0; P1-12 é manual.
4. **Testes do proxy fora do gate:** 53 testes existem em `infra/coach-proxy`, mas o workflow CI não os roda; regressão de prompt/contrato pode passar despercebida até deploy.
5. **Goldens com histórico de drift/falha:** `coach-run-analysis-*` e `TodayLoad*` narrow-200 tiveram falhas registradas; a execução completa do `verifyRoborazziDebug` não foi reconfirmada neste snapshot (apenas execuções focadas verdes recentes). É necessário estado verde consolidado.
6. **Cobertura de propriedades/fuzz limitada a FIT:** TCX/GPX/CSV e payloads JSON não têm fuzz; property-based planejado (Kotest) não configurado; faltam testes de contrato de migração de app↔proxy e de resiliência a entradas adversariais no Coach.
7. **Métricas de teste desatualizadas na doc:** `TESTING.md` último total explícito 3.957 vs 4.576 agora.

**Como chegar a 5/5**

- Corrigir o flake na raiz: migrar testes de ViewModel para `runTest`, `StandardTestDispatcher`/virtual time, eliminar `delay`/`Thread.sleep` e compartilhar regra de scheduling; repetir a suíte completa várias vezes (`--rerun-tasks`/loop) para provar estabilidade.
- Adicionar job de CI para `./gradlew -p infra/coach-proxy test` e um smoke instrumentado (Gradle Managed Devices ou aparelho/emulador) para os fluxos críticos.
- Consolidar goldens verdes e criar rotina de verificação de screenshots sem flake; atualizar `TESTING.md` com números atuais e política de flakes.
- Implementar property-based/fuzz para TCX/GPX/CSV e validador do Coach; criar testes de compatibilidade contrato app↔proxy.

---

### 3.15 CI/CD, tooling e supply chain — **3,5 / 5**

**O que existe e evidências**

- `.github/workflows/ci.yml`: em push/PR para `dev`/`main` e `workflow_dispatch`, com `concurrency` cancelando runs antigos, `permissions: contents: read`, timeout 45 min; instala JDK 17, Gradle actions, Android SDK 37/build-tools 37.0.0; roda `./gradlew --no-daemon spotlessCheck check :core:domain:koverVerify :app:assembleDebug` e depois `./gradlew --no-daemon :app:verifyRoborazziDebug --tests "*ScreenshotTest"`; publica relatórios/test-results/lint/roborazzi como artefato por 7 dias.
- Tooling local: Gradle wrapper 9.8.2, version catalog, configuration cache, build cache, parallel, `mise.toml` Java 17, `Makefile`, `.editorconfig`, Spotless/ktlint, Detekt com baseline, Kover com gates, scripts de sanitização Python, `install.sh` com `bash -n` testável.
- Qualidade de build: AGP 9.4.1, `nonTransitiveRClass`, `Check` integra Kover/Detekt/Lint; baseline de detekt pequeno; separação debug-only para harness de IA (evita leakage no release).

**Pontos fortes**

- Para um projeto pessoal, o CI é sólido: gates reais de formatação, testes, cobertura, detekt e screenshots; cache do Gradle; artefatos úteis para diagnóstico.
- Build reproduzível e moderno, com versões centralizadas e JDK fixado.
- Separação de código de eval/probe em `src/debug` com exclusão de cobertura é boa prática.

**Lacunas e riscos**

1. **Sem lane de release:** CI não roda `assembleRelease`/`bundleRelease`, não assina, não minifica, não publica artefato versionado, não valida R8; `apk` debug de 141 MB é o artefato real de distribuição via Drive.
2. **Proxy fora do CI:** `infra/coach-proxy` é um Gradle build separado; seus 53 testes não rodam em nenhum workflow; Docker build do proxy só foi validado manualmente (registrado em `PROGRESS`).
3. **Supply chain incompleta:** sem `verification-metadata.xml`/lockfiles, sem Dependabot/Renovate, sem SAST/secret scanning (CodeQL), sem análise de licenças de dependências (AGP/Play exige revisão), `actions` não fixadas por SHA; sem checagem de vulnerabilidades em imagens Docker (`trivy`/`grype` etc.).
4. **Sem bash lint/test para `install.sh`:** apenas `bash -n` manual documentado; comportamento de backup/restore é crítico e roda no aparelho do usuário.
5. **Sem `assembleRelease`/`lintRelease` e sem matriz de API:** só debug; problemas de R8/nativo/16 KB não aparecem até a release.
6. **Sem automação de documentação:** links, drift de versão de schema/motor e contagens (ver §3.2) não são verificados.
7. **CI não publica cobertura trends/relatório consolidado** (sobe relatórios de teste/Kover como artefato, mas sem gate de regressão comparativo entre PRs).

**Como chegar a 5/5**

- Adicionar jobs: release build/bundle com signing em segredo, R8 smoke em aparelho/emulador; proxy tests; dependency verification/lock; Dependabot/Renovate; CodeQL/secret scanning; shellcheck/bats para `install.sh`; verificação de docs/links; matrix Android API.
- Fixar actions por commit SHA e revisar permissões por job (princípio do menor privilégio).
- Publicar cobertura e tamanho de APK/AAB como métricas de PR com limites de regressão.

---

### 3.16 Infra/backend, operação e observabilidade — **3,0 / 5**

**O que existe e evidências**

- `infra/coach-proxy`: Ktor 3.1.2 + Netty, kotlinx.serialization, client CIO; Dockerfile multi-stage (Gradle JDK17 → Temurin JRE17), `docker-compose.yml` com variáveis de ambiente obrigatórias/opcionais, healthcheck `wget /health`, Dokploy/Traefik com TLS, `.env.example` documentado, `.dockerignore` excluindo segredos/dados/fixtures.
- Proxy stateless com autenticação `X-Coach-Token`, cadeia de upstreams configurável (DeepSeek direto, Go, OpenRouter), timeouts por tentativa/budget, `CoachBudgetTracker` com alerta 80%/100% via `println`, telemetria de tokens/custo por modelo, sem log de payload; `/health` retorna `ok upstreams=...`.
- App: WorkManager para importação/saúde/expurgo/lembretes/download do modelo/story; notificações locais; sem backend/sync no MVP; runbook de desenvolvimento e comandos; `install.sh` com backup/restore verificado no S24U (documentado).

**Pontos fortes**

- Infra mínima, barata e proporcional ao estágio: um container stateless, sem banco/serviço persistente no caminho crítico; segredo fora do repo; TLS no proxy via plataforma.
- Postura de privacidade nos logs do proxy (sem payload) e documentação de variáveis.
- O app é operável offline; nenhuma dependência de backend para treino.

**Lacunas e riscos**

- **Sem rate limiting/limite de corpo/timeouts de servidor configurados na rota**; token único compartilhado (ver §3.11) torna abuso trivial para quem extrai o token.
- **Budget tracker frágil:** em memória, reseta em restart/deploy, só loga (não bloqueia nem envia alerta real); estimativas de preço fixas/manuais; sem métrica persistente de custo por usuário/dia.
- **Observabilidade mínima:** logs em texto via `println` (sem nível estruturado/correlação/request id), `/health` não testa upstreams nem orçamento, sem métricas de latência/erro/fallback por kind, sem alertas (nem simples webhook/e-mail), sem tracing; logs de import/health do app não são agregados.
- **Sem estratégia de incidentes/rollback do proxy documentada no runbook** (runbook é focado em dev local); `docker-compose.yml` sem limites de CPU/memória/restart health-aware; imagem base não pinada por digest.
- **App sem diagnóstico de campo:** por decisão de privacidade não há crash reporting/analytics; mas também não há mecanismo opt-in de exportar diagnóstico local sem dados sensíveis ou protocolo formal para suporte a usuários externos (logs via adb só servem com aparelho em mãos).
- **Dependência de região/VPS pessoal:** domínio de produção em `install.sh`; sem documentação operacional de backup de segredos/rotação de chaves/renovação TLS (parte delegada ao Dokploy).

**Como chegar a 5/5**

- Endurecer o proxy: rate limit por IP/token/instalação, limite de corpo, logging estruturado sem payload, métricas de latência/erro/fallback, health checks de upstreams, budget persistente com alerta externo e bloqueio configurável.
- Adicionar ao CI build/test da imagem e scan de vulnerabilidades; pinar imagens base por digest; documentar runbook operacional (deploy, rollback, rotação de segredo, incidente, privacidade).
- Definir diagnóstico opt-in privacy-preserving no app (contadores locais/export manual) e roteiro de suporte para usuários do piloto.

---

### 3.17 Validação real, roadmap e evolução — **3,5 / 5**

**O que existe e evidências**

- 621 commits com forte disciplina de sessão: objetivo → causa → fatias F0–F3 → testes → docs (`PROGRESS.md`, `ROADMAP.md`, ADRs); TDD praticado; reauditorias independentes documentadas (esteira, IA local, análise do iniciante sem vestível).
- Roadmap por fases com critérios de aceite, itens concluídos e pendências explícitas; itens de ciência/engenharia rastreáveis.
- Validação manual consistente no S24 Ultra do usuário 0 (incluindo medições de IA local, cold start, eval on-device, backup/restore, correções de UX pós-aparelho).
- Critérios de saída de fase definidos (`P1-12` 4 semanas de uso real; piloto do Começo com critério de parada O-11; Fase B após piloto).

**Pontos fortes**

- Cycling de aprendizado real: achados no aparelho viram testes de regressão, ADRs e copy.
- Honestidade sobre o que está aberto e sobre decisões adiadas (acessibilidade, R8, goldens, validação F2d, etc.).
- Roadmap é vivo e reconciliado com código, ainda que com drift pontual.

**Lacunas e riscos**

- **P1-12 aberto:** nenhuma validação formal de 4 semanas de uso real, ajuste de pesos/paces ou decisão baseada em dados além do uso do usuário 0. O próprio ROADMAP diz que P1-12 “não pode ser marcado por teste JVM”.
- **Piloto do Começo pendente:** APK no Google Drive, protocolo de 4 semanas e keystore estável fora do repo ainda não executados; Fase B (`GUIDED`, Room v29) bloqueada pelo piloto.
- **26 pendências de validação em aparelho** no `PROGRESS.md` recente (switch de esteira, fluxo de replanejamento, antecipação, calibração mista, etc.), concentradas nas fatias de dezembro; risco de regressões visuais/UX acumuladas.
- **Sem usuários externos/metas de produto medidas:** sem telemetria (decisão), sem pesquisa de usabilidade formal, sem métricas de retenção/entendimento; a relevância para “usuários” é inferida, não evidenciada.
- **Risco de bus factor 1** (documentado na arquitetura): muito conhecimento tácito em docs longas; `PROGRESS.md` tem ~473+ linhas só de dezembro e histórico arquivado; onboarding de outro dev/LLM depende de documentação impecável (que tem drift pontual).
- Dependências de roadmap adiadas (R8, acessibilidade global, goldens, validação F2d, Fase B) podem se acumular e virar bloqueio de release.

**Como chegar a 5/5**

- Executar P1-12 e o piloto do Começo com protocolo pré-registrado, critérios de parada e registro de decisões (ADR) — isso é o maior salto de nota possível.
- Fechar as pendências de validação em aparelho em lotes, registrando aparelho/data/cenário/resultado no `PROGRESS`.
- Definir um plano mínimo de aprendizado de usuário sem analytics de terceiros (entrevistas moderadas, diário de uso, telemetria local opt-in exportável) e métricas de sucesso explícitas.
- Criar um “mapa de onboarding técnico” curto (estado atual, comandos, onde ler cada coisa, decisões abertas) para reduzir bus factor e drift.

---

## 4. Achados transversais priorizados

| ID | Severidade | Achado | Evidência | Recomendação |
|---|---|---|---|---|
| F-01 | **P0** | Release Android não distribuível: R8 off, sem signing/App Bundle/release CI, `versionCode 1`, APK debug 141 MB | `app/build.gradle.kts` linhas 19–20, 65–72; `PROGRESS` L4 (R8 revertido); ausência de job release em `ci.yml` | Lane de release com signing fora do repo, R8+keep rules+smoke, baseline profile, versionamento e `bundleRelease` no CI |
| F-02 | **P0** | Token estático de proxy no APK + proxy sem rate limit/limite de corpo | `AppModule.provideCoachApi` lê `BuildConfig.COACH_PROXY_TOKEN`; `Main.kt` 774 linhas; ADR 0084 §1 reconhece risco | Autenticação por instalação/provisionamento ou remover nuvem do APK público; rate limit, limite de corpo, quota e alerta persistente |
| F-03 | **P0** | Validação com usuários reais inexistente além do usuário 0; P1-12 e piloto Começo abertos | `ROADMAP.md` linhas 324–328, 1129, 1161; `PROGRESS.md` 26 pendências de aparelho | Executar P1-12 e piloto com protocolo, registrar decisões e ajustar pesos/paces; definir métricas de sucesso opt-in |
| F-04 | **P0/P1** | Flake recorrente `TodayViewModelPersistTest` sob carga, sem correção raiz; suíte usa `runBlocking` e sleeps | `PROGRESS.md` linhas 21, 101, 441, 602, 942, 984; 83 arquivos `runBlocking` vs 1 `runTest`; 47 `delay`/`Thread.sleep` em testes | Migrar para `runTest`/dispatchers de teste/virtual time; eliminar sleeps; provar estabilidade com repetições da suíte; gate fail-fast |
| F-05 | **P1** | Sem testes instrumentados/E2E; fluxos reais só manuais | 0 arquivos `androidTest`; `TESTING.md` §2; P1-12 manual | Adicionar smoke instrumentado (import→Hoje→concluir→export/reset, permissões, notificação, IA fallback) em matriz API 31/35/36 |
| F-06 | **P1** | Hotspots gigantes e dívida no baseline do detekt (`TodayScreen` 3.398, `WeeklyPlanGenerator` 2.362, `CoachViewModel` 1.480, `Main.kt` 774, `MeuCoachDatabase` 957) | `wc -l`; `config/detekt/detekt.yml` ignora `@Composable` em LongMethod; baselines | Plano de extração por fatias com goldens; limites de tamanho/complexidade para código novo; decompor proxy e migrações |
| F-07 | **P1** | Drift documental em ARCHITECTURE/DATA_MODEL/SPORTS_SCIENCE/TESTING/ROADMAP | `ARCHITECTURE.md` linhas 25, 293, 319; `DATA_MODEL.md` linhas 34–47; `SPORTS_SCIENCE.md` §6.2/§8.9; totais de teste 3.957 vs 4.576; `ROADMAP` 15 `[ ]` | Corrigir e automatizar checagens de links/versões/contagens em CI |
| F-08 | **P1** | Testes do proxy (53) fora do CI e proxy monolítico | `infra/coach-proxy` build separado; `ci.yml` só raiz | Job de CI para proxy tests/Docker build; modularizar `Main.kt`; adicionar health de upstreams e métricas |
| F-09 | **P1** | Dados de saúde sem cifra em repouso/biometria; export não cobre DataStore do Começo; sem restore | ADR 0006; `ARCHITECTURE` §6.7 (export pendência Fase B); PRODUCT D10 | Reavaliar ADR 0006 para distribuição; incluir `StartToRunStore` no export; planejar backup/restore criptografado opcional |
| F-10 | **P1** | Acessibilidade física e 200% global pendentes; fluxo de IA local sem acessibilidade | `PROGRESS.md` (pendências de aparelho); ADR 0084 L5 acessibilidade adiada; 45 testes de a11y são JVM | Auditoria TalkBack/200% em aparelho com registro; corrigir e cobrir com `androidTest`; gate de a11y no CI |
| F-11 | **P1** | Estabilidade nativa da IA local em um único aparelho; R8 JNI; ausência de watchdog | ADR 0084 L4.1 (travamento nativo exigiu reboot); L5 (R8 revertido); só S24U medido | Matriz de dispositivos, watchdog/limite de tentativas/recuperação de engine, R8 keep rules+smoke, política de timeout local vs proxy |
| F-12 | **P1** | Supply chain/CI sem verification/lock/Dependabot/CodeQL/secret scanning/actions por SHA | ausência de `verification-metadata.xml`/lockfiles; `.github` só `ci.yml`; actions `@v4`/`@v3` | Hardening de supply chain e permissões por job; shellcheck para `install.sh`; scan de imagem Docker |
| F-13 | **P2** | Observabilidade quase nula: budget em memória só loga; sem métricas/alerta; app sem diagnóstico opt-in | `CoachBudgetTracker.kt`; `Main.kt` `println`; `/health` sem checagem | Métricas estruturadas + alerta + budget persistente/bloqueio configurável; diagnóstico local opt-in exportável |
| F-14 | **P2** | Fuzz/property tests só FIT; TCX/GPX/CSV e validador do Coach sem fuzz dedicado | `FitParserFuzzTest` existe; `SPORTS_SCIENCE` §11 property-based planejado | Fuzz determinístico TCX/GPX/CSV; property-based no domínio; suíte adversarial do validador |
| F-15 | **P2** | Nota inconsistente de modelo local (1B default não faz ANALYSIS/APPLY; E2B 2,59 GB) e custo de UX | `CoachModelCatalog.kt`; ADR 0084 L4/L4.1 | Deixar explícito na UI o que cada modelo faz; medir fallback/espera; considerar timeout local condicional quando proxy disponível |

---

## 5. Plano de evolução priorizado (como avançar com relevância para usuários)

### 5.1 Fase 0 — Antes de qualquer distribuição pública com IA/nuvem (1–2 semanas)

**Objetivo:** transformar o excelente build debug em um artefato liberável e reduzir os riscos P0.

1. **Lane de release Android (F-01):** signing config por variável/keystore fora do repo; `versionCode`/`versionName` geridos; `bundleRelease`; R8 com regras de keep para LiteRT/MapLibre/JSON/reflexão e smoke em aparelho; verificar 16 KB page size das libs nativas; `assembleRelease`/`bundleRelease` e `lintRelease` no CI; baseline profile inicial/macrobenchmark de startup e Hoje.
2. **Autenticação e defesa do proxy (F-02):** decidir antes de publicar APK com fallback de nuvem: token por instalação/provisionamento ou remover nuvem do APK público; adicionar rate limit, limite de corpo, quota, budget persistente com alerta/alerta externo; `/health` com checagem de upstream; testes do proxy no CI.
3. **Estabilizar a suíte (F-04):** reproduzir e corrigir a raiz do flake; migrar testes de ViewModel para `runTest`/dispatchers de teste; eliminar `delay`/`Thread.sleep`; rodar `check --no-parallel` repetidas vezes e documentar resultado; garantir `verifyRoborazziDebug` completo verde.
4. **Higiene documental + CI (F-07):** corrigir os trechos obsoletos; script de checagem de links/versões/contagens; atualizar `TESTING.md` com o snapshot atual.

**Critério de saída:** `./gradlew check --no-parallel`, `verifyRoborazziDebug` completo e `bundleRelease` verdes em CI; APK/AAB de release instalável com R8; proxy com rate limit/limite de corpo/budget persistente e 53 testes no CI; 3 execuções consecutivas da suíte sem flakes.

### 5.2 Fase 1 — Fechar os loops de validação e confiança (2–6 semanas)

**Objetivo:** provar relevância e segurança para usuários reais.

5. **P1-12 e piloto do Começo (F-03):** executar o protocolo de 4 semanas, critérios de parada O-11, registro de sessões/feedback/dores/entendimento da recomendação; transformar achados em ADR/ajustes de pesos/paces com versão de motor; decidir Fase B com dados.
6. **Validação em aparelho em lote (F-10):** fechar as 26 pendências do `PROGRESS` (switch de esteira, replanejamento no sheet, antecipação, calibração mista, etc.), com TalkBack/200% em cada fluxo; registrar aparelho/data/resultado; transformar os roteiros críticos em `androidTest` (F-05).
7. **Privacidade/segurança para distribuição (F-09/F-12):** reavaliar ADR 0006 (cifra em repouso/biometria/`FLAG_SECURE`); incluir `StartToRunStore` no export; definir política de backup/restore (mesmo que opt-in criptografado); publicar política de privacidade revisada e Data Safety; adicionar verification/lock/Dependabot/CodeQL/secret scanning/actions por SHA ao CI.
8. **IA local em matriz mínima (F-11):** testar ao menos 2–3 aparelhos/RAM tiers (incluindo um não-Samsung/Adreno se possível); medir bateria/térmica/latência; implementar watchdog/limite de tentativas/recuperação de engine; resolver R8 JNI com regras+smoke; revisar UX de espera local vs. proxy; completar acessibilidade do fluxo offline.

**Critério de saída:** relatório do piloto com decisão registrada; checklist de acessibilidade física concluído; política de privacidade/Data Safety e controles de segurança implementados; eval local em ≥2 dispositivos com métricas e fallback comprovados; `androidTest` de fumaça verde em emulador/CI.

### 5.3 Fase 2 — Maturidade avançada e sustentabilidade (6–12+ semanas)

9. **Refatoração estrutural guiada (F-06):** extrair seções de `TodayScreen`, decompor `WeeklyPlanGenerator`/`PlanReplanner`, separar migrações, modularizar proxy; adicionar teste de arquitetura (pureza do domínio/fronteiras) no CI; introduzir `:core:testing` se houver duplicação real.
10. **Qualidade de teste avançada (F-14/F-05):** property-based no domínio; fuzz TCX/GPX/CSV; testes de contrato app↔proxy; macrobenchmark contínuo; estratégia de golden estável; medir tempo da suíte e reduzir Robolectric desnecessário via fakes/interfaces.
11. **Observabilidade privacy-preserving (F-13):** diagnósticos locais opt-in exportáveis (sem payload), métricas de proxy estruturadas com alertas, budget persistente/bloqueio configurável, runbook de incidentes/rollback/rotação de segredos.
12. **Evolução de produto orientada a evidência:** guiado/Fase B conforme piloto; `ExerciseSession`/importação genérica do adendo do Começo quando decidido; backup/restore se aprovado; pesquisa com usuários; eventuais melhorias de acessibilidade/telas grandes/localização decididas por ADR, sem inflar escopo.

**Critério de saída:** dívida estrutural reduzida com limites no CI; suíte rápida e determinística; propriedades/fuzz cobrindo formatos e validador; operação com métricas/alertas/runbook; roadmap guiado por evidências de usuários reais.

---

## 6. Guia de avanço para maior relevância ao usuário (síntese estratégica)

1. **Confiabilidade percebida é a feature mais importante agora.** O usuário precisa confiar que o app não perde dados, não atrasa/erra no aparelho e não quebra em atualizações. Priorize backup/export robusto, estabilidade de release, acessibilidade e desempenho antes de novas superfícies visuais.
2. **Prove o “porquê” com usuários reais, não só com goldens.** O diferencial do MeuCoach é explicabilidade + ciência + privacidade. O piloto P1-12/Começo e entrevistas moderadas devem medir se o usuário entende a recomendação, muda comportamento com segurança e permanece usando — sem trair o local-first.
3. **Segurança de IA é vantagem competitiva, mas o modelo de distribuição precisa acompanhar.** A arquitetura motor→fatos→LLM com `factsUsed`/validador é excelente; o próximo salto é autenticação por instalação/proxy endurecido, política clara de fallback local/remoto e governança de custo. Não distribua um APK público com token compartilhado.
4. **IA local é diferenciada, mas hoje é um recurso “de nicho de aparelho topo de linha”.** Seja explícito sobre requisitos (RAM, arm64, armazenamento 1–3 GB, o que cada modelo faz), invista em recuperação segura de engine/R8 e meça em matriz de aparelhos. Para a maioria, o caminho determinístico + proxy seguro precisa ser excelente por si só.
5. **Reduza o custo de manutenção antes que ele reduza a velocidade.** Hotspots de 2–3 mil linhas, 85 ADRs e docs longas são ativos hoje; com drift documental e flake recorrente, viram passivo amanhã. Automatize consistência, decomponha arquivos críticos e preserve os goldens como rede de segurança.
6. **Trate release, operação e suporte como produto.** Assinatura, R8, Play, política de privacidade/Data Safety, rate limit, métricas/alerta e diagnóstico opt-in são o que transforma um ótimo repositório em um app que usuários podem instalar, confiar e recomendar.
7. **Mantenha as linhas vermelhas.** Não deixe o LLM decidir treino, não use analytics de terceiros sem ADR, não reduza cobertura/gates, não adicione dependência sem justificativa, não use migração destrutiva, não transforme o app em rede social/nutrição/diagnóstico. O projeto já tem disciplina exemplar nisso — proteja-a.

---

## 7. Limitações desta auditoria e roteiro para a próxima LLM

### 7.1 O que foi verificado diretamente

- Leitura de código/documentos e contagens no snapshot `f4e3c8a5...`.
- Inspeção dos relatórios existentes: `app/build/reports/lint-results-debug.txt` (207 avisos), `app/build/reports/detekt/detekt.txt` (vazio/limpo no relatório atual; baselines presentes), `core/domain/build/reports/kover/report.xml` (96,27% linhas, 78,66% branches), `app/build/test-results/testDebugUnitTest` (2.379 testes, 0 falhas/0 erros), APK debug 141 MB.
- Verificação de pureza do domínio (`grep` por `import android.` em `core/domain/src/main`, `core/model/src/main`, `core/coach-contract/src/main` → vazio).
- Verificação de ausência de `fallbackToDestructiveMigration`, `TODO/FIXME/HACK`, dados privados rastreados e segredos simples em arquivos rastreados.
- Conferência de trechos específicos de docs contra código (drift listado em §3.2).

### 7.2 O que não foi executado/verificado nesta auditoria

- **Não foi rodado** `./gradlew check` completo, `spotlessCheck`, `koverVerify`, `detekt` de todos os módulos, `verifyRoborazziDebug` completo, `assembleRelease`, nem `./gradlew -p infra/coach-proxy test` nesta sessão. Os resultados citados de testes/cobertura vêm de relatórios/artefatos já presentes no workspace e da contagem de `@Test`; a próxima auditoria deve executar novamente, especialmente porque há histórico de flakes e goldens narrow-200/coach-run-analysis.
- **Não foi verificado** o estado atual do deploy do proxy, variáveis de ambiente em produção, domínio/TLS, nem comportamento real do upstream DeepSeek/Go/OpenRouter.
- **Não foram feitos** testes em aparelho físico, TalkBack real, 200% global, 16 KB page alignment, análise de binários AAB/APK, benchmark de startup/energia, nem pentest/auditoria jurídica de privacidade/LGPD/Play.
- **Não foram avaliados** licenciamento de todas as dependências/transitives, vulnerabilidades CVE, qualidade estatística dos modelos/evidências científicas além do que os documentos registram, nem feedback de usuários reais fora do usuário 0.
- As contagens de linhas/arquivos são aproximadas via `find`/`wc` e podem variar com geração de código/configuração; as notas pressupõem o commit auditado.

### 7.3 Comandos de reprodução sugeridos para a reauditoria

```bash
git rev-parse HEAD                     # esperado: f4e3c8a5fc891e021a85531a71bea47e7ac28e0f (ou descendente)
git status --short                     # esperado: limpo antes de rodar
./gradlew check --no-parallel          # spotless, testes, lint, detekt, kover, FIT branch gate
./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"
./gradlew -p infra/coach-proxy test    # 53 testes; confirmar se entrou no CI
./gradlew :app:assembleRelease         # inspecionar signing/minify/tamanho; depois bundleRelease
git ls-files fixtures/private          # esperado: vazio
git grep -n 'fallbackToDestructiveMigration'   # esperado: vazio
grep -rn 'import android\.' core/domain/src/main core/model/src/main core/coach-contract/src/main  # esperado: vazio
grep -r '@Test' app/src core/*/src infra/coach-proxy/src | wc -l   # base: 4576
python3 - <<'PY'  # cobertura do domínio a partir do XML do Kover
import xml.etree.ElementTree as ET
r=ET.parse('core/domain/build/reports/kover/report.xml').getroot()
for c in r.findall('counter'):
    t=int(c.get('covered')); m=int(c.get('missed')); print(c.get('type'), round(t*100/(t+m),2))
PY
```

### 7.4 Checklist de reauditoria (falsificável)

- [ ] Confirmar commit/estado limpo e executar `check --no-parallel` **sem flake**; se `TodayViewModelPersistTest` falhar, registrar como F-04 ainda aberto.
- [ ] Confirmar `verifyRoborazziDebug` completo verde (incluindo `TodayLoad*` narrow-200 e `coach-run-analysis-*`).
- [ ] Executar `infra/coach-proxy test` e verificar se o workflow CI agora o executa.
- [ ] Inspecionar `app/build/outputs` de release: assinado? minificado? tamanho? 16 KB? smoke em aparelho?
- [ ] Verificar se `COACH_PROXY_TOKEN` ainda está em `BuildConfig` de release e se o proxy tem rate limit/limite de corpo/budget persistente.
- [ ] Recontar `@Test` e cobertura (`core:domain`) e comparar com `docs/TESTING.md`; verificar se o bloco de evidência foi consolidado.
- [ ] Verificar se os drifts de `ARCHITECTURE.md` (Room v25/v27, `weekly-plan-v9`), `DATA_MODEL.md` (`COACH_MESSAGE`/`COACH_SUMMARY`), `SPORTS_SCIENCE.md` §6.2/§8.9 e `ROADMAP.md` foram corrigidos.
- [ ] Verificar se `StartToRunStore` entrou no export JSON e se há decisão registrada sobre cifra em repouso/biometria/backup.
- [ ] Verificar se há testes `androidTest` e validação física de TalkBack/200% registrada; executar smoke em API 31/35/36 se possível.
- [ ] Verificar se o R8/LiteRT tem keep rules, smoke e que o crash JNI/travamento nativo tem watchdog/recuperação.
- [ ] Verificar CI: dependency verification/lock, Renovate/Dependabot, CodeQL/secret scanning, actions por SHA, shellcheck, scan de imagem Docker.
- [ ] Verificar evidências do P1-12/piloto do Começo (datas, protocolo, decisões, ajustes de pesos/paces registrados em ADR/versão de motor).
- [ ] Confirmar que nenhum dado de saúde real, segredo ou keystore entrou no diff desde o commit auditado.

### 7.5 Veredito

O MeuCoach é, no snapshot auditado, um dos projetos Android pessoais mais bem arquitetados e testados que se pode esperar: **núcleo de engenharia e produto de nível 4,2–4,5/5**, com domínio determinístico puro, ciência rastreável, dados íntegros, importação robusta, IA segura por contrato e disciplina de testes/documentação muito acima da média. O que separa o projeto de um **5/5 sustentado e de um produto relevante para muitos usuários** não é reescrever o núcleo: é **fechar a lane de release Android, endurecer a distribuição/autenticação do proxy, eliminar flakes e dívida estrutural crescente, concluir as validações de aparelho/acessibilidade e provar valor com usuários reais além do usuário 0**. A boa notícia é que essas lacunas estão majoritariamente documentadas, localizadas e endereçáveis sem trair os princípios que tornam o projeto forte.
