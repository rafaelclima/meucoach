# MeuCoach

Coach de corrida pessoal, **local-first** e baseado em evidências.

> Importa treinos de vestíveis, cruza carga, prontidão e desempenho, e prescreve o próximo treino com um "por quê" auditável.

## Status

| Item | Estado |
|---|---|
| Planejamento de produto, ciência, dados e design | Concluído em 27/10/2026 |
| Fundação técnica | `check` verde; parsers FIT/TCX/GPX/CSV, dedup, Room v28, Health Connect, decisão única do dia, plano semanal e prescrição versionados, replanejamento com diff/undo, prova e recuperação, Coach IA (nuvem e local), Story/Arte e fase Começo (ADR 0087, Fase A). Detalhes no [ROADMAP](docs/ROADMAP.md) e no [PROGRESS](docs/PROGRESS.md). |
| Fase atual | **Fase 1 — Coach** (em andamento; ciclos 1–4 concluídos; piloto do Começo pendente) |
| App | Android nativo — Kotlin + Jetpack Compose + Material 3 |
| Backend | Fase 2 — Kotlin/Ktor + PostgreSQL + Dokploy |
| Dados diários | Health Connect (sono já validado) + check-in + CSV |
| Integração Zepp direta | Fase 3, experimental |

## Princípios

1. **Evidência antes de opinião.** Cada recomendação carrega regra, fonte e nível de confiança. O motor é determinístico; LLM, se existir, só explica — nunca inventa números.
2. **Dado ausente não é dado ruim.** O coach funciona em níveis de confiança e nunca bloqueia por falta de HRV ou sono.
3. **Local-first.** O app funciona 100% offline. A nuvem é conveniência, não dependência.
4. **Proveniência.** Todo dado importado sabe de onde veio, quando e em qual formato.
5. **Segurança conservadora.** Na dúvida, menos carga. Sem diagnóstico médico.
6. **Uma coisa bem feita.** Corrida. Musculação é rotina do usuário e fica fora do escopo do app.

## Stack verificada (out/2026)

- AGP 9.4.1 · Gradle 9.8.2 · Kotlin 2.4.21 · KSP 2.3.12 · JDK 17 (`mise.toml` fixa a série 17; cada máquina usa o patch instalado)
- compileSdk 37 · targetSdk 36 · minSdk 31 (Android 12+)
- Compose BOM 2026.09.00 · Material 3 · Activity 1.13.0 · Lifecycle 2.11.0
- Room 2.8.5 · Hilt 2.60.1 · DataStore 1.3.0 · WorkManager 2.12.0
- Health Connect 1.1.0 · Vico 3.3.1
- Testes: JUnit 4.13.2 · AssertJ 3.27.7 · Robolectric 4.17 · Roborazzi 1.77.0 · Compose UI Test
- Qualidade: Spotless 8.10.4 · Detekt 1.23.8 · Kover 0.9.9 (gate em `core:domain` + parser FIT)

Versões ficam em `gradle/libs.versions.toml`. Consulte a documentação oficial via Context7 antes de atualizar APIs.

## Quick start

Pré-requisitos: JDK 17+, Android SDK com **platform 37** e **build-tools 37.0.0**, e um dispositivo/emulador API 31+.

```bash
git clone https://github.com/rafaelclima/meucoach.git
cd meucoach
cp local.properties.example local.properties   # ajuste sdk.dir
./gradlew :app:assembleDebug
./gradlew check
./install.sh   # instala no aparelho e pede o token do Coach
```

No Android Studio: abra a raiz do repositório e rode a configuração `app`.

### Instalação no aparelho

`./install.sh` compila o APK debug e instala via `adb install -r` (preserva os dados). Ele **pede o token do Coach a cada execução**:

- cole o token e pressione Enter para instalar com IA;
- pressione Enter vazio para instalar sem IA (fallback determinístico).

O token é lido sem eco e não é gravado no repositório. O script usa o `mise.toml` (JDK 17.x), encontra o `adb` por `ADB`, `ANDROID_HOME`, `ANDROID_SDK_ROOT` ou `local.properties`, e respeita `ANDROID_SERIAL` quando há mais de um aparelho. Requer depuração USB autorizada.

Para habilitar o botão direto **Instagram Story** (ADR 0076), informe um Facebook App ID: `INSTAGRAM_APP_ID=<id> ./install.sh`. Sem ele, o botão fica oculto e o Compartilhar genérico continua funcionando.

Com duas máquinas de desenvolvimento, use o **mesmo debug keystore** nas duas para o `adb install -r` preservar os dados:

```bash
# na máquina que fez a última instalação
./install.sh --export-key ~/meucoach-debug.keystore
# na outra máquina (o arquivo vai por scp/pendrive; nunca commite)
./install.sh --import-key ~/meucoach-debug.keystore
```

`./install.sh --keystore-info` mostra caminho e SHA-256 para conferir. Se as assinaturas ainda diferirem (primeira execução antes da sincronização), o script oferece backup via `run-as` + desinstalação + restauração; `--backup`/`--restore` fazem esses passos manualmente. O backup exclui os modelos locais do Coach (`files/coach/models`, até 2,5 GB cada, baixáveis de novo); num `--restore` eles são preservados, mas o fluxo de desinstalação os remove e será preciso baixá-los de novo.

## Estrutura

```
.
├── app/                     # entry point, navegação, DI, ViewModels, casos de uso e telas
├── core/
│   ├── model/               # tipos puros (distância, pace, FC, atividade, execução)
│   ├── domain/              # motores: zonas, carga, prontidão, prescrição, parsers
│   ├── data/                # Room v28, repositórios, import, Health Connect, época
│   └── designsystem/        # tokens, tema, componentes, gráficos
├── docs/                    # produto, arquitetura, ciência, design, testes, roadmap
├── design/tokens/           # tokens DTCG
├── fixtures/                # fixtures sanitizadas (nunca dados reais)
├── infra/                   # Docker Compose e Dokploy (Fase 2)
└── .github/workflows/       # CI
```

`core:testing` e módulos `feature:*` são planejados; hoje a UI vive em `:app`.

## Documentação

- [Produto](docs/PRODUCT.md)
- [Arquitetura](docs/ARCHITECTURE.md)
- [Modelo de dados](docs/DATA_MODEL.md)
- [Ciência do esporte](docs/SPORTS_SCIENCE.md)
- [Boas-vindas e primeiro uso](docs/GUIA_IMPLEMENTACAO_BOAS_VINDAS.md)
- [Plano do tour de primeiro acesso](docs/PLANO_TOUR_PRIMEIRO_ACESSO.md)
- [Design system](docs/DESIGN_SYSTEM.md)
- [Glossário canônico](docs/GLOSSARY.md)
- [Comunicação e histórico de copy](docs/COMMUNICATION.md)
- [Testes](docs/TESTING.md)
- [Roadmap](docs/ROADMAP.md)
- [Runbook](docs/RUNBOOK.md)
- [Privacidade](docs/PRIVACY.md)
- [Piloto do Começo](docs/PILOTO_COMECO.md)
- [Decisões (ADRs)](docs/DECISIONS.md)
- [Instruções para agentes](AGENTS.md)
- [Diário de progresso](docs/PROGRESS.md)
- [Arquivo histórico](docs/archive/README.md)

## Dados privados

Nunca commite arquivos de saúde reais. Exportações do Zepp, FIT/TCX/GPX pessoais e CSV diários devem ficar em `fixtures/private/` (ignorado pelo git) ou fora do repositório. Fixtures de teste são **sanitizadas** (posições inválidas, serial/IDs e nomes removidos) ou sintéticas. Nunca commite os originais.

## Aviso

MeuCoach é uma ferramenta de apoio ao treinamento e não substitui avaliação médica. Se houver dor, doença ou sinal de alerta, interrompa o treino e procure um profissional.
