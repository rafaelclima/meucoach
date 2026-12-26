# RUNBOOK.md — MeuCoach

**Versão:** 1.1 · **Data:** 26/12/2026 · Coach Livre (ADR 0097/0099): proxy stateless permanece produção; rota nova `/api/v1/coach/livre/chat` e envs correspondentes são alvo do CP-03 (a implementar — nada abaixo afirma rota/deploy já feitos); soak D-05/D-13 cessado em 26/12/2026.

## 1. Pré-requisitos

| Ferramenta | Versão | Observação |
|---|---|---|
| JDK | 17+ | AGP 9.4 exige ≥ 17; Gradle 9.8 roda em 17–27 |
| Android SDK Platform | **37** (`android-37.0`) | `core-ktx 1.19.1` exige compileSdk 37 |
| Build Tools | **37.0.0** | |
| Android Studio | versão atual | opcional; o build é CLI-first |
| Dispositivo/emulador | API 31+ | Health Connect completo em Android 14+ |
| Docker | 24+ | apenas Fase 2 (backend) |

### 1.1 JDK

O repositório fixa a série 17 em `mise.toml` (`java = "17"`); cada máquina usa o patch 17.x que já tem instalado (ou o mise instala o mais recente). Com `mise`:

```bash
mise install
mise exec -- java -version   # 17.x
```

Sem `mise`, use um JDK 17 no `JAVA_HOME`:

```bash
export JAVA_HOME="/caminho/para/jdk-17"
java -version
```

Android Studio: `Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK = 17`.

### 1.2 Android SDK

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"

sdkmanager --install "platforms;android-37.0" "build-tools;37.0.0" "platform-tools"
```

Crie `local.properties` na raiz (ignorado pelo git):

```properties
sdk.dir=/home/SEU_USUARIO/Android/Sdk
```

Há um modelo em `local.properties.example`.

## 2. Primeiro clone

```bash
git clone https://github.com/rafaelclima/meucoach.git
cd meucoach
cp local.properties.example local.properties
# edite sdk.dir

./gradlew :app:assembleDebug
./gradlew check
```

O primeiro build baixa Gradle 9.8.2 e dependências; pode levar alguns minutos.

## 3. Comandos do dia a dia

```bash
./install.sh                         # APK + instala no device; pede o token do Coach
./gradlew :app:installDebug          # instala no device/emulador conectado (sem prompt)
./gradlew :app:assembleDebug         # APK debug
./gradlew test                       # testes unitários
./gradlew check                      # testes + lint + verificações
./gradlew spotlessApply              # formata Kotlin/Gradle
./gradlew spotlessCheck              # valida formatação
./gradlew koverHtmlReport            # relatório de cobertura
./gradlew koverVerify                # gate de cobertura
./gradlew clean                      # limpa builds
```

Atalhos com `make`:

```bash
make build
make test
make check
make fmt
make install
```

## 4. Emulador

```bash
sdkmanager --install "system-images;android-35;google_apis;x86_64"
avdmanager create avd -n meucoach_api35 -k "system-images;android-35;google_apis;x86_64"
emulator -avd meucoach_api35
```

- Health Connect: em Android 14+ já vem no sistema. Em API 26–33, instale o app **Health Connect** da Play Store e conceda permissões.
- Para testar sono/HRV no emulador, use o app Health Connect ou um fake no código (Fase 1).

### 4.1 Dispositivo físico (usuário 0)

1. Ative opções de desenvolvedor e depuração USB.
2. Conecte e autorize o computador.
3. `adb devices` deve listar o aparelho.
4. `./install.sh` (pede o token do Coach; Enter vazio instala sem IA).
5. No app, conceda permissões do Health Connect.
6. Sincronize o Zepp → Health Connect antes de abrir o MeuCoach.

### 4.2 Instalação com IA Coach (Coach Livre e proxy — ADR 0097/0099)

O script da raiz pergunta o token do proxy a cada reinstalação; ele não fica salvo no projeto nem no histórico do shell:

```bash
./install.sh
# Cole o token do Coach (Enter vazio = instalar sem nuvem):
```

- **Token preenchido:** o APK recebe `COACH_PROXY_TOKEN`/`COACH_PROXY_URL` para a fronteira de rede do Coach. Hoje o modo local do Coach Livre (ADR 0097) funciona no aparelho; o token habilita a nuvem DeepSeek somente depois da rota `/api/v1/coach/livre/chat` (CP-03), do flip nomeado pós-CP-08 + aceite e do consentimento DP-16 — implementação pendente.
- **Enter vazio:** instala o APK sem token (sem nuvem); o Coach Livre usa o modo local e os cards determinísticos.
- O `COACH_PROXY_TOKEN` é segredo compartilhado de portador embutido em `BuildConfig` e extraível do APK (risco aceito só no single-tenant; rotação em DP-19); nunca é salvo no projeto/histórico. `DEEPSEEK_API_KEY` nunca é pedida no APK/`install.sh`: fica só no servidor do proxy. O texto do script será atualizado no CP-09 (vazio = sem nuvem; presente = DeepSeek habilitado; nunca pedir chave DeepSeek no APK).
- O script usa `mise exec` quando disponível (JDK 17.x), encontra o `adb` em `ADB`/`ANDROID_HOME`/`ANDROID_SDK_ROOT`/`local.properties` e usa `adb install -r` para preservar os dados.
- Para trocar a URL: `COACH_PROXY_URL=https://... ./install.sh`.
- Para habilitar o botão direto “Instagram Story” (ADR 0076), use um Facebook App ID: `INSTAGRAM_APP_ID=<id> ./install.sh`. Sem ele, o botão fica oculto e o Compartilhar genérico continua.
- Com mais de um aparelho conectado: `ANDROID_SERIAL=<serial> ./install.sh`.

#### Duas máquinas de desenvolvimento

O `adb install -r` só preserva os dados quando o APK tem a mesma assinatura. Use o mesmo debug keystore nas duas máquinas:

```bash
# na máquina que fez a última instalação
./install.sh --export-key ~/meucoach-debug.keystore
# na outra máquina (transfira por scp/pendrive; nunca commite)
./install.sh --import-key ~/meucoach-debug.keystore
./install.sh --keystore-info   # confere caminho + SHA-256
```

O caminho do keystore pode variar (`~/.config/.android`, `~/.android` ou `ANDROID_USER_HOME`); o script pergunta ao Gradle qual é o ativo em cada máquina. Se a assinatura ainda diferir, o install oferece backup via `run-as`, desinstalação e restauração; `--backup`/`--restore` fazem o mesmo manualmente.

## 5. Dados privados e fixtures

- **Nunca** commite arquivos de saúde reais.
- Exportações do Zepp: `~/Documents/Rafa/Zepp/` (fora do repo).
- Os 3 TCX antigos ficam em `~/Documents/Rafa/` (fora do repo); as versões sanitizadas estão em `fixtures/tcx/`.
- Cópia privada para testes locais: `fixtures/private/` (ignorado).
- Fixtures commitadas: sanitizadas ou sintéticas.
- Antes de commitar, rode:

```bash
git status --short
git diff --stat
# procure por .fit/.tcx/.gpx/.csv e nomes pessoais
```

Scripts de sanitização (Fase 0): `tools/sanitize_fit.py` invalida posições FIT, limpa serial/IDs e `source`, recalcula CRC e valida que o arquivo abre com `fitdecode`; `tools/sanitize_tcx.py` remove `Position`, `Creator`, `Notes` e `Author` do TCX e valida o XML.

## 6. Health Connect — checklist manual

- [ ] App Health Connect instalado/atualizado (Android < 14).
- [ ] Permissões: Sleep, Resting heart rate, HRV, SpO2, Exercise, Steps.
- [ ] Zepp autorizado a escrever no Health Connect.
- [ ] Sono aparece no Health Connect (testar com o app oficial).
- [ ] Abrir MeuCoach → Diagnóstico → ver último registro por tipo.
- [ ] Se um tipo não sincronizar, o app mostra "sem dados" e não bloqueia.

## 7. Release (Fase 2)

1. Criar keystore fora do repo:

```bash
keytool -genkeypair -v -keystore ~/.android/meucoach-release.jks \
  -alias meucoach -keyalg RSA -keysize 4096 -validity 10000
```

2. Configurar `~/.gradle/gradle.properties` (nunca no repo):

```properties
MEUCOACH_STORE_FILE=/home/SEU_USUARIO/.android/meucoach-release.jks
MEUCOACH_STORE_PASSWORD=...
MEUCOACH_KEY_ALIAS=meucoach
MEUCOACH_KEY_PASSWORD=...
```

3. `./gradlew :app:assembleRelease` (configuração de signing entra na Fase 2).
4. Publicar APK em GitHub Releases; instalar via sideload.
5. Guardar keystore e senhas em local seguro (não no git).

## 8. Backend local (Fase 2)

```bash
cd infra
cp .env.example .env
docker compose up -d
docker compose logs -f api
```

Serviços previstos:

| Serviço | Porta | Uso |
|---|---|---|
| `api` | 8080 | Ktor |
| `postgres` | 5432 | Banco |
| `minio` | 9000/9001 | Arquivos FIT/TCX/GPX |
| `traefik` | 80/443 | Proxy local (opcional) |

Migrações: `./gradlew :backend:flywayMigrate` ou entrypoint do container.

## 9. Deploy no Dokploy (Fase 2)

- Servidor: IONOS VPS (EUA), Docker + Dokploy.
- Domínio de exemplo: `dokploy.hojeafestaenossa.site`.
- App: `api.meucoach.<dominio>` (definir).
- Passos:
  1. Criar projeto no Dokploy.
  2. Conectar repositório GitHub.
  3. Configurar variáveis: `DATABASE_URL`, `JWT_SECRET`, `S3_*`, `SENTRY_DSN` (opcional).
  4. Build: Dockerfile multi-stage (JDK 17 → JRE 17).
  5. Healthcheck: `GET /health` → 200.
  6. TLS automático via Traefik/Let's Encrypt.
  7. Backup diário do Postgres para storage externo.
  8. Monitorar disco e logs.
- **Nunca** subir o backend sem TLS e sem backup.

### 9.1 Proxy do Coach (produção — ADR 0051/0073/0099)

O proxy Ktor em `infra/coach-proxy` é a única fronteira de rede/segredo do Coach e **permanece
como produção** (o soak D-05/D-13 foi formalmente cessado em 26/12/2026; ADR 0099 §3). A rota nova
do Coach Livre **`POST /api/v1/coach/livre/chat`** — DeepSeek-only, NDJSON, auth `X-Coach-Token`,
modelo/tools/thinking disabled/`max_tokens` pinados no servidor, denylist explícita, timeouts de
inatividade e total separados, rate limit por rodada, teto de custo por resposta DP-20 e logs
estruturais sem payload — **ainda não existe e será implementada no CP-03**; esta seção registra o
alvo operacional, sem afirmar rota/deploy feitos. Antes disso, o próximo passo é **CP-03-pre**
(deixar o proxy verde).

- **Env existentes (somente nomes; nenhum valor secreto no repo):** `COACH_PROXY_TOKEN`
  (mínimo 32 chars, comparação em tempo constante), `DEEPSEEK_API_KEY` (só no ambiente do
  servidor; nunca no APK/`build.gradle`/`install.sh`/log), `COACH_MONTHLY_BUDGET_USD` (default
  10), `COACH_BUDGET_*` (alerta 80/100%; `COACH_BUDGET_BLOCKING` opt-in, avaliar escopo na rota
  livre) e as envs legadas de upstream.
- **Env novas planejadas (nomes propostos; defaults finais fechados no CP-03 a partir da
  calibração do CP-01 — nenhum valor é inventado aqui):** `COACH_LIVRE_MODEL` (default
  `deepseek-flash`; `deepseek-v4-pro` só por env após eval), `COACH_LIVRE_MAX_OUTPUT_TOKENS`
  (sempre explícito), `COACH_LIVRE_TIMEOUT_MS`/timeouts separados de inatividade e total
  (compatíveis com o deadline de 8 chamadas/4 rodadas/60 s ou política medida),
  `COACH_LIVRE_MAX_BODY_BYTES`/limites de mensagens e contexto calculados do teto calibrado,
  temperatura fixa (proposta 0.6, nunca `top_p` junto em flash), rate limit da rota contado por
  rodada com `Retry-After` e teto de custo por resposta DP-20. `.env.example` e
  `docker-compose.yml` entram no CP-03.
- **Deploy Dokploy (produção):** TLS/Traefik e segredos somente nas variáveis do Dokploy; o
  redeploy do proxy com as envs novas + smoke **é pré-condição operável do CP-08** (sem deploy o
  eval mede fallback, não DeepSeek). Smoke previsto depois do CP-03/deploy:
  - `GET /health` e `GET /health?probe=true` sem autenticação/segredo, apenas estruturais,
    devem responder 200; o `?probe=true` só checa a prontidão da rota nova após o CP-03.
  - 1 pergunta sintética real pelo app/proxy com o token do usuário 0 (opt-in, fora do CI), com
    dono e rollback registrados no relatório/`PROGRESS.md` do CP-08; nenhum payload/dado real em log.
- **Rotação/rollback (DP-19):** `DEEPSEEK_API_KEY` rotaciona só no servidor; `COACH_PROXY_TOKEN`
  rotaciona trocando a env no Dokploy e reconstruindo/reinstalando o app com o token novo (ou
  vazio = sem nuvem). Token nunca logado; 401 tipado → fallback local/erro. Rollback: preferência
  LOCAL no app, token/URL vazio, ou rota/budget desligados no servidor; `infra/coach-proxy` não é
  removido e não há downgrade de schema. Retenção no provedor é desconhecida (DP-18); uso atual é
  single-tenant (DP-17); nunca logar payload, pergunta, resposta, argumentos/resultados, reasoning
  ou segredo.
- **Comandos do proxy (gates CP-03-pre/CP-03):** `./gradlew -p infra/coach-proxy test --no-parallel`
  a partir da raiz (build standalone do proxy).

## 10. Troubleshooting

| Sintoma | Causa provável | Ação |
|---|---|---|
| `SDK location not found` | `local.properties` ausente | criar com `sdk.dir` |
| `compileSdk 37 required` | platform 37 não instalada | `sdkmanager "platforms;android-37.0"` |
| `Unsupported class file major version` | JDK incompatível | usar JDK 17 |
| Build lento/daemon travado | cache | `./gradlew --stop && ./gradlew clean` |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | assinatura diferente entre máquinas | `./install.sh --export-key`/`--import-key`; se ainda falhar, backup + desinstalar |
| Health Connect sem dados | Zepp não sincronizou | abrir Zepp → sincronizar → Health Connect |
| FIT não importa | arquivo corrompido/CRC | validar com `fitdecode`; ver detalhe do erro |
| Cobertura abaixo de 85% | branches sem teste | `koverHtmlReport` e cobrir casos |
| Screenshot test falha no CI | ambiente gráfico | fixar Robolectric/qualifiers; revisar baseline |

## 11. Backup e restauração

- O banco de saúde **não** entra no backup automático do Android (`allowBackup=false`).
- Backup explícito: exportar JSON + arquivos originais.
- Restauração: importar o ZIP exportado (Fase 1).
- Antes de atualizar o app: exportar se houver mudança de schema relevante.

## 12. Comandos úteis

```bash
adb logcat -s MeuCoach
adb shell dumpsys package com.meucoach.app | grep version
./gradlew :core:domain:test --tests "*TrainingLoad*"
./gradlew :app:lintDebug
./gradlew --scan
```

## 13. Segurança operacional

- Não colar chaves, tokens ou dados de saúde em issues/PRs.
- Não usar dados reais em screenshots.
- Não desativar TLS ou backup para "resolver rápido".
- Revisar dependências novas antes de adicionar.
- `DEEPSEEK_API_KEY` só no ambiente do servidor do proxy; nunca no APK/`build.gradle`/`install.sh`/repo/log. `COACH_PROXY_TOKEN` é segredo compartilhado extraível (single-tenant; rotação DP-19) e nunca é logado.
- Logs do app/proxy só estruturais (tokens, cache hit/miss, latência, status, contagens): nunca payload, pergunta, resposta, argumentos/resultados de ferramentas, `reasoning_content`, headers ou token. Retenção no provedor é desconhecida (DP-18); publicar/distribuir exige revisão legal/PRIVACY/Data Safety (DP-17).
- Rodar `./gradlew check` antes de qualquer commit.
