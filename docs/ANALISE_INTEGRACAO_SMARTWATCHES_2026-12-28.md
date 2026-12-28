# Análise — Integração dos treinos do MeuCoach com smartwatches

**Data:** 28/12/2026 · **Status:** análise técnica e de produto concluída; nenhuma decisão de arquitetura tomada, nenhum código/ADR alterado.

**Escopo:** investigar como levar o treino prescrito pelo motor determinístico do MeuCoach (Hoje → `DailyPrescription` → `WorkoutStructure`) para relógios esportivos e smartwatches, quais marcas permitem integração oficial, quais caminhos existem sem parceria, o que já é feito por apps concorrentes, bibliotecas envolvidas, riscos de privacidade/negócio e uma recomendação em fases.

**Método:** leitura do repositório (motor, modelo de prescrição, Health Connect, módulos, roadmap, ADRs e `AGENTS.md`), pesquisa na web em fontes oficiais dos fabricantes (Garmin, COROS, Zepp Health, Suunto, Polar, Wahoo, Android/Health Connect/Wear OS, Samsung, Apple), documentação de parceiros/agregadores (TrainingPeaks, Final Surge, Intervals.icu, Stridee, Terra, Huawei) e cases de apps de treino (Runna, Watchletic, Stryd, TrainingPeaks/Polar), além de consulta ao Context7 para APIs Android/Health Connect/Wear OS e apoio de subagentes de pesquisa em paralelo. Nenhum dado real de saúde foi acessado; nenhuma conta de fabricante foi conectada.

> **Aviso de volatilidade:** o mercado de APIs de vestíveis mudou bastante em 2026 (reabertura do programa Garmin em out/2026, MCP oficial da COROS, API oficial de treinos da Zepp, integração TrainingPeaks×Polar). Preços, requisitos de parceria e limites mudam sem aviso; os pontos marcados como “relato” ou “não oficial” precisam ser reconfirmados antes de contratar/implementar.

---

## 1. Resumo executivo

**Sim, é possível e é viável**, mas com uma conclusão importante: **não existe um caminho mágico, gratuito, offline e universal para empurrar treino estruturado para qualquer relógio**. O mercado se divide em três naturezas:

1. **APIs oficiais de nuvem do fabricante** (Garmin Training API, COROS Open API/MCP, Zepp Workout API, SuuntoPlus Guides, Wahoo Cloud API): o app envia o treino para a nuvem da marca; o app da marca sincroniza com o relógio. É o caminho que entrega a **experiência nativa** (passos, alvos, contagem, vibração) e o que Runna/TrainingPeaks usam. Exige OAuth 2.0, aprovação/parceria na maioria e, quase sempre, um **backend mínimo** para guardar o `client_secret` e trocar/renovar tokens.
2. **App próprio no relógio** (Wear OS/Samsung, Connect IQ no Garmin, Zepp OS, SuuntoPlus Sports Apps, Apple Watch): controle total da UX e nenhuma dependência de API de treino de terceiros, mas é um produto novo por plataforma (código, design, loja, QA, bateria/sensores) e o usuário precisa instalar o app no relógio.
3. **Agregador/plataforma intermediária** (Stridee, TrainingPeaks, Final Surge, Intervals.icu) ou **arquivo FIT** por USB: atalho ou fallback, com custo, dependência de terceiros e/ou UX manual.

**Ranking para o MeuCoach (app Android local-first, desenvolvedor independente):**

| Prioridade | Caminho | Por quê | Principal obstáculo |
|---|---|---|---|
| **P0 (piloto mais rápido)** | **COROS via MCP oficial** (OAuth 2.0 + PKCE/DCR, sem aprovação) | Único caminho oficial de escrita de treino que é self-service e pode ser app-direct (cliente público). Cria/agenda corrida, ciclismo e trail com passos e repetições; alvos de pace/FC/cadência a validar no schema `course` (sem RPE nativo). Runna já valida o fluxo na COROS. | MCP é voltado a agentes/IA; a própria COROS diz que não é API de dados de uso geral, o escopo `mcp.tools` mistura leitura e escrita, as ferramentas podem mudar e não há mover/remover treino. Para escala, migrar para a Partner API (exige empresa/plataforma estabelecida). |
| **P0 (maior cobertura)** | **Garmin Training API — Starter** | Maior base de corredores, experiência nativa completa e programa reaberto em 21/10/2026 com tier Starter que inclui Training API. Runna e TrainingPeaks usam esse caminho. | Requer aprovação como negócio/organização (Personal é somente leitura; elegibilidade de PF/MEI incerta), backend para OAuth, site/política de privacidade e permissão “Workout Import” do usuário. O FAQ fala em 1–4 semanas de integração após aprovação; o prazo de aprovação varia. Alternativa sem backend/parceiro: Connect IQ DataField `setWorkout()` (cobertura parcial de modelos). |
| **P0/P1 (estratégico para o usuário 0)** | **Zepp/Amazfit — Workout API oficial** | É a marca do usuário 0 (Amazfit Balance); a API oficial importa treinos estruturados em janela móvel de 7 dias e Runna/TP/Intervals/Final Surge usam o app Zepp para treino estruturado. | Onboarding exige verificação empresarial (company/enterprise) + registro de app + permissão de dados + backend/HTTPS callback. Lead time desconhecido; pode exigir CNPJ/organização. Runna afirma “todas as Amazfit”, mas anúncios oficiais citam modelos recentes (T-Rex 3 Pro/Balance 2/T-Rex 3) — **validar no Balance do usuário 0**. |
| **P1 (baixo custo, complementar)** | **Health Connect — leitura de `ExerciseSessionRecord`** (e `PlannedExerciseSessionRecord` só com consumidor) | Já usamos `androidx.health.connect:connect-client:1.1.0`; ler sessões de exercício melhora a importação de corridas concluídas. Escrever o plano só se houver consumidor real. | **Não entrega o treino ao relógio**: é um armazenamento local. Samsung afirma que Health Connect não roda em Wear OS, Google Health/Samsung não listam planned exercise e não há garantia de consumo pelo app nativo de treino. |
| **P2** | **SuuntoPlus Guides** | Cobertura relevante entre corredores; Runna/Final Surge/Intervals/TrainingPeaks já entregam guias; API oficial direta (OAuth + Guides). | Parceria (empresa; resposta até ~2 semanas) + backend; guia não entra no calendário (usuário sincroniza/seleciona no relógio); Run/Run 2 não garantidos; sem RPE nativo; cadência em Hz. |
| **P2/P3** | **App Wear OS/Samsung próprio** | Sem aprovação de marca; controle total; cobre Galaxy Watch/Pixel Watch. | Projeto novo de app de relógio (Health Services `ExerciseClient`, foreground service, Data Layer, Ongoing Activity/Live Updates, Play Store, QA em aparelhos) — estimativa de 8–12 semanas de dev + campo/revisão (2–4 meses para MVP robusto). |
| **P3 / fora do escopo** | **Polar** / **Apple Watch** | Polar não tem API pública de escrita de treino (AccessLink só leitura; treino chega via TrainingPeaks). Apple Watch exige app iOS + HealthKit/WorkoutKit; impossível a partir de Android-only. | Polar: integrar só via TrainingPeaks (API fechada a novos parceiros) ou não integrar. Apple: só com app iOS próprio ou agregador com app iOS. |
| **P3 (para corrida)** | **Wahoo Cloud API** | API tecnicamente excelente (RPE 1–10, repetições aninhadas, planos/workouts, update/delete), mas o relógio de corrida RIVAL foi descontinuado e só aceita TrainingPeaks; foco atual é ELEMNT (bike) e app Wahoo. | Só priorizar se o escopo incluir ciclocomputadores ELEMNT ou app Wahoo; aprovação de app + backend; janela de agendamento curta (até +6 dias no ELEMNT). |
| **Atalho opcional** | **Intervals.icu** (API key do usuário) / **Stridee** / **Terra** (agregadores) | Intervals: barato para usuário avançado/single-user; cria evento com FIT e sincroniza com Garmin/COROS/Suunto/Wahoo/Amazfit/Huawei/Zwift (não Polar). Stridee/Terra: B2B, cobrem várias marcas de uma vez. | Intervals exige conta/senha ou API key do usuário, é saída de dados e tem regras de API; para app multiusuário precisa OAuth aprovado. Stridee €39–€249+/mês (não cobre Zepp/Polar/Wear OS); Terra US$ 99/mês de add-on + plano base, backend B2B (cobre mais marcas, inclusive Zepp/Huawei). Atualizar a avaliação de custo/privacidade. |

**Recomendação de arquitetura:** começar pelo **núcleo canônico no domínio** (`DailyPrescription` → projeção de treino entregável com passos/repetições/alvos resolvidos, capability negotiation e hash estável) — incluindo o caso comum em que `structure == null` (fácil/longão/NO_PLAN), que precisa virar um passo contínuo com alvo da sessão. Depois **exportação local FIT/JSON via SAF** (baixo risco, sem nuvem, útil como vetor de teste e fallback), **ledger local de entregas + fila WorkManager**, **UI opt-in por provedor** e só então os adaptadores de nuvem. Fazer **COROS MCP** como primeiro piloto ponta a ponta (sem aprovação) e **solicitar Garmin Starter e Zepp Open Platform em paralelo** (o prazo de aprovação é o gargalo, não o código). **Health Connect** entra como complemento barato de leitura de exercícios concluídos (`ExerciseSessionRecord`); gravar `PlannedExerciseSessionRecord` só se houver consumidor real — não como promessa de “chegar no relógio”. Deixar o restante (Suunto/Wahoo/Wear OS) para depois de validar o fluxo com usuários reais. Como atalho opcional de cobertura para usuários avançados, avaliar **Intervals.icu** (API key do próprio usuário; calendário sincroniza com Garmin/COROS/Suunto/Wahoo/Amazfit/Huawei/Zwift etc.; sem aprovação para uso pessoal, mas exige conta e é saída de dados) e, se houver orçamento/backend, **Terra** ou **Stridee** como agregadores B2B.

**Decisão de produto inegociável:** o relógio é **destino de execução**, nunca fonte de decisão. O motor determinístico continua sendo a única autoridade; o treino enviado deriva da `DailyPrescription` (autoridade do dia) e o retorno do relógio entra como atividade/execução, com vínculo e dedup existentes. Nada de o relógio alterar carga, pace ou plano.

---

## 2. O que o MeuCoach já tem (e o que falta)

### 2.1 Modelo atual de treino

| Peça | Arquivo | O que carrega | Implicação para vestíveis |
|---|---|---|---|
| `DailyPrescription` | `core/domain/.../prescription/DailyPrescription.kt` | `date`, `plannedSessionId`, `title`, `prescribedType`, `prescribedDurationMin`, `targets: PrescriptionTargets`, `structure: WorkoutStructure?`, `inputsHash`, `engineVersion`, `ruleIds`, `evidenceIds`, `rationale` | É a **autoridade do dia** e deve ser a fonte do envio. `structure == null` ou `REST` não gera treino. `inputsHash` + `engineVersion` servem de base para idempotência/versionamento. |
| `PlannedSession` | `core/domain/.../prescription/WeeklyPlanGenerator.kt` | `date`, `type`, `title`, `durationMin`, `targets`, `qualityKind`, `structure`, status | Intenção semanal; para dias futuros ainda não passou pelo check-in/ajuste diário. Útil para janelas de 7/14 dias, mas pode ficar obsoleto após o check-in. |
| `WorkoutStructure` | `core/domain/.../prescription/WorkoutStructure.kt` | `warmupMin`, `blocks: List<WorkoutBlock>`, `cooldownMin`, `totalMin`, `startToRunWeek`, `lowImpact`, `plannedSeconds`, `timedSteps()` | Estrutura executável **baseada em tempo**. `timedSteps()` achata blocos em um passo por bloco (perde repetições) e serve à sessão guiada, não a um relógio estruturado. |
| `WorkoutBlock` | `WorkoutStructure.kt` | `kind` (`WORK`, `RECOVERY`, `STRIDES`, `RACE_PACE`, `WALK`), `repetitions?`, `workSec`, `recoverySec?`, `recoveryKind?`, `target: String?`, `note?` | Repetições e recuperação são explícitas, mas **não há alvo numérico por bloco**: `target` é um código textual (`"T"`, `"I"`, `"RPE 8"`, `"GOAL_5K"`). Tudo é tempo (sem distância). Recuperação é contada após **cada** repetição, inclusive a última. |
| `PrescriptionTargets` | `core/domain/.../prescription/PrescriptionTargets.kt` | `pace: PaceTarget?` (faixa rápida/lenta), `heartRate: HeartRateTarget?` (faixa bpm), `zone: String?`, `distanceKm?`, `rpe?`, `primary: TargetKind` (`HEART_RATE`, `PACE`, `RPE`, `MIXED`) | Os números reais de pace/FC existem **no nível da sessão**, não em cada bloco. Um adaptador ingênuo aplicaria o mesmo alvo a todos os passos ou perderia o alvo específico de `STRIDES`/`QUALITY`. |
| `WorkoutStep` | `core/domain/.../prescription/WorkoutStep.kt` | `label`, `durationSec` | Só para a sessão guiada; não é o modelo canônico de entrega. |
| FIT/TCX/GPX | `core/domain/.../parser/` | Parsers de atividades (FIT é leitura; sem writer) | Já existe base de CRC/leitura FIT para reutilizar, mas **não há encoder de workout FIT**. |

**Conclusão do modelo:** o MeuCoach tem dados suficientes para emitir um treino estruturado com aquecimento, blocos, repetições, recuperações e volta à calma, mas precisa de uma **projeção canônica de entrega** que:

- trate primeiro o caso majoritário `structure == null`: `EASY`/`LONG` comuns, `NO_PLAN` fácil (não-Começo), qualidade rebaixada para fácil e linhas legadas não têm `WorkoutStructure` — para esses, sintetizar um **passo contínuo** de `prescribedDurationMin * 60` com o alvo da sessão (`targets`), ou não entregar/remover quando `REST`. Sem isso, a maior parte dos treinos do dia não seria enviável;
- resolva o alvo numérico/textual de **cada passo** a partir de `PrescriptionTargets` + código do bloco + `TargetKind` (em vez de mandar `"RPE 8"` ou `"T"` cru para o fabricante). Atenção: aquecimento e volta à calma **não têm alvo próprio persistido**; em sessão de qualidade, `targets` é o alvo forte (T/I/Z5), não o alvo fácil. É preciso decidir em ADR/domínio se eles vão **sem alvo objetivo** (só texto/observação) ou se derivam E/Z2 do perfil com `PaceZoneCalculator`/`HeartRateZoneCalculator` — nunca usar o alvo forte no aquecimento;
- prefira `DailyPrescription.targets` a `block.target` para valores numéricos: o calor ajusta `targets`, mas não reescreve o rótulo do bloco; em `RACE_PACE` o rótulo pode ser um pace pontual (`"6:04/km"`) enquanto a faixa confiável é `targets.pace`; em `STRIDES`/`FARTLEK`/`HILLS` o bloco é `"RPE 8"`/`"RPE 7"` enquanto `targets` da sessão é fácil (Z2/E) — o alvo do bloco precisa de regra explícita (RPE/observação);
- preserve repetições como blocos `repeat` (não use `timedSteps()` para o relógio, pois ele achata um bloco `5 × 3 min + 2 min` em um único passo de 25 min); a recuperação é contada após **cada** repetição, inclusive a última; não há grupos aninhados hoje;
- trate o tempo restante (`totalMin - plannedMinutes`) como passo fácil final, como `steps()`/`timedSteps()` já fazem;
- trate `lowImpact`/`WALK`/`startToRunWeek` como caminhada/corrida-caminhada com alvos coerentes;
- carregue `qualityKind` da `PlannedSession` (por `plannedSessionId`) quando precisar diferenciar `INTERVALS`/`FARTLEK`/`HILLS`/`RACE_PACE`/`STRIDES_ONLY`, pois `DailyPrescription` não possui esse campo;
- receba do chamador o contexto que hoje vive só na tela Hoje (ex.: override de esteira via `TreadmillHeatOverrideStore`), pois `DailyPrescription` não persiste “hoje é esteira” nem velocidade/inclinação; `WorkoutStructure` só tem tempo (sem distância por passo);
- declare explicitamente o que o provedor **não** consegue representar (ex.: RPE nativo, alvo por zona, distância) e devolva `Unsupported`/degradação visível, nunca conversão silenciosa. Exemplos: RPE não é alvo nativo em vários provedores; PaceTarget vira `SpeedTarget` em m/s no Health Connect; zonas dependem dos limiares do relógio, não dos do MeuCoach.

### 2.2 Outras peças relevantes do repositório

- **Local-first:** o app funciona sem conta e sem rede; backend é Fase 2. Qualquer integração de nuvem precisa ser **opt-in explícito**, desligada por padrão, com o app local intacto sem ela.
- **Health Connect:** implementado read-only para sono, RHR, HRV e SpO2 (`HealthConnectDailySource`, `HealthSyncService`). `ExerciseSessionRecord` e `PlannedExerciseSessionRecord` **não** estão em uso; o manifest não declara permissões de exercício (`READ_EXERCISE`/`WRITE_PLANNED_EXERCISE` etc.). O `HealthConnectDailySource` lê só os quatro tipos diários; não há escrita nenhuma.
- **Rede existente:** o Coach Livre usa `HttpURLConnection` + `org.json` e um proxy próprio em `infra/coach-proxy` (DeepSeek-only por decisão registrada; o `AGENTS.md` proíbe transformá-lo em outra coisa sem inventário/ADR/fatia próprios). Um gateway de OAuth/entrega de treino deve ser **separado** ou passar por ADR específico, com segredos só no servidor.
- **Persistência/DI:** Room (schema atual v35 no working tree), DataStore, Hilt, WorkManager, export/delete/reset já estruturados. Uma integração de vestíveis adiciona tabelas/preferências locais e precisa entrar em export/delete/reset.
- **Roadmap:** Fase 3 já previa “Wear OS” e “conector Zepp” como experimentais; esta análise atualiza o desenho e antecipa que **treino para relógio** é mais viável do que “conector de dados Zepp” para leitura (a API oficial de escrita da Zepp existe; a de leitura é outra história).
- **Restrições do projeto:** sem dependência sem justificar; sem segredo em APK; sem LLM decidindo treino; sem dados reais no repo/CI; testes e documentação obrigatórios. Tudo isso vale para a integração.

---

## 3. Como o mercado sincroniza treino para o relógio

### 3.1 Cinco métodos

```mermaid
flowchart LR
    subgraph Metodo1["1. Nuvem da marca (nativo)"]
        A1[MeuCoach] -->|OAuth + API de treino| B1[Nuvem Garmin/COROS/Zepp/Suunto/Wahoo]
        B1 -->|app da marca + Bluetooth| C1[Relógio: treino nativo guiado]
        C1 -->|atividade FIT| B1 -->|API/webhook| A1
    end
    subgraph Metodo2["2. App próprio no relógio"]
        A2[MeuCoach] -->|Data Layer/BLE/Connect IQ Mobile SDK| B2[App no relógio]
        B2 -->|sessão/atividade| A2
    end
    subgraph Metodo3["3. Arquivo"]
        A3[MeuCoach] -->|.fit workout via USB/plataforma| B3[Relógio/plataforma]
    end
    subgraph Metodo4["4. Agregador"]
        A4[MeuCoach] -->|API do agregador| B4[Stridee/TrainingPeaks/...]
        B4 --> B1
    end
    subgraph Metodo5["5. Health Connect"]
        A5[MeuCoach] -->|PlannedExerciseSessionRecord| B5[(Health Connect local)]
        B5 -.->|se algum app consumidor ler| C5[App de treino/relógio]
    end
```

### 3.2 Comparação dos métodos

| Método | Como funciona | Prós | Contras | Quando usar |
|---|---|---|---|---|
| **Nuvem da marca** | OAuth do usuário no fabricante; `POST` do treino (passos/alvos/data) na API de treino; o app da marca baixa no relógio quando sincroniza; a atividade volta depois | Experiência nativa; vibração/contagem/alvos no relógio; sem app de relógio próprio; atividade de volta pelo mesmo ecossistema | Aprovação/parceria na maioria; OAuth e segredo de cliente → backend; limites/janelas por marca; latência de sync do app da marca; termos de uso/privacidade | **Caminho principal** para Garmin, COROS, Zepp, Suunto, Wahoo |
| **App próprio no relógio** | App Android Wear/Connect IQ/Zepp OS/SuuntoPlus/Apple Watch; comunicação por Data Layer, BLE ou bridge do app da marca; implementa player de intervalos e gravação | Controle total da UX; funciona sem API de treino do fabricante; pode ter áudio/vibração/ões próprios; dados sob nosso controle | Custo alto por plataforma; loja/revisão; bateria/sensores; usuário precisa instalar; Garmin Connect IQ é programa separado; Apple exige iOS | Wear OS/Samsung (sem API nativa), fallback quando não há aprovação, ou diferenciação de UX |
| **Arquivo (.fit workout)** | Gerar arquivo FIT de workout e o usuário copia via USB para o relógio ou importa em plataforma que aceite | Offline, sem backend, sem OAuth, sem aprovação; útil para testes e power users | Garmin Connect **não** importa workout FIT (só atividade/curso); exige cabo/computador em muitos casos; outros apps também variam; sem update/remoção fácil; atividade de volta é manual | Fallback para power users, golden/testes, ou exportação para plataformas que aceitem |
| **Agregador** | O app integra uma plataforma (Stridee, TrainingPeaks, Final Surge, Intervals.icu) que já tem os acordos e traduz para cada marca | Broad coverage rápido; um só contrato; tratamento de diferenças pronto | Custo mensal/por usuário; dependência e risco de descontinuação; mais um processador de dados; cobertura parcial; conta adicional para o usuário; nem todos expõem API pública | Validar mercado rápido ou cobrir marcas que não justificam integração direta |
| **Health Connect** | Grava `PlannedExerciseSessionRecord` localmente (sem consumidor garantido) e lê `ExerciseSessionRecord` de Samsung Health/Google Health etc. | Já temos a lib; barato; padrão Android; **bom para ler atividades concluídas** | **Não é canal de entrega**: o relógio não é notificado; Samsung diz que Health Connect não roda em Wear OS; Google Health/Samsung não listam planned exercise; nenhum app nativo de treino tem obrigação de consumir o plano; RPE/alvos podem não ser interpretados por nenhum consumidor | Complemento: **ler corridas concluídas**; escrever plano só se existir consumidor; nunca vender como “sincroniza com o relógio” |

### 3.3 O ciclo real de sincronização (lições de Runna/TrainingPeaks)

1. **Vincular conta** (OAuth 2.0; consentimento específico): o usuário autoriza o app a **importar treinos** (Garmin chama de *Workout Import*; Wahoo tem escopo de planos). Sem essa permissão, o restante funciona (leitura) mas o push falha.
2. **Criar o treino** na biblioteca/agenda do fabricante (às vezes “template” + “schedule” são duas operações e dois IDs, como no Garmin).
3. **O app da marca sincroniza com o relógio** — isso é assíncrono e fora do nosso controle; um status “aceito pela nuvem” **não** significa “já está no relógio”. Runna orienta abrir o app Garmin/Zepp/COROS e sincronizar manualmente quando necessário; a COROS só sincroniza o treino no relógio quando o app abre/perto.
4. **Usuário inicia o treino agendado no relógio** (não uma corrida livre), para que a atividade vincule automaticamente à sessão planejada no app da marca. Se iniciar como “livre”, o vínculo falha e precisa ser manual.
5. **Atividade concluída volta** pelo ecossistema (FIT/API) e pode ser importada e vinculada à sessão do MeuCoach — mas só se o fluxo de leitura existir e o usuário tiver começado o treino certo. No MeuCoach isso já tem dedup/`SessionMatcher`, mas a importação de volta precisa ser construída.
6. **Ajustes e remoções:** quando o plano muda, o app de origem atualiza os treinos na nuvem; ao concluir/pular, remove da agenda quando a API permite. Existem limites: COROS não remove treino já executado/passado; Garmin separa template e calendar; a API da Zepp exige reenviar a janela inteira de 7 dias; o usuário também pode apagar o treino no app da marca sem avisar nosso app (o status local fica “fantasma”).
7. **Configurações que mudam o resultado:** unidades (km/mi) do app da marca precisam bater com o plano; auto lap e auto pause atrapalham intervalos (Runna recomenda desligar); áudio/vibração depende do modelo e das configurações do relógio; alvos por zona dependem dos limiares configurados no relógio.

Essas lições aparecem explicitamente nos artigos de suporte da Runna para Garmin, COROS, Suunto e Amazfit (links na seção 10) e nas respostas de status do Stridee (que separa `synced`, `pending`, `unsupported`, `failed` e diz que `status` é o que aconteceu no push, não uma visão ao vivo do relógio).

---

## 4. Marcas e produtos: o que é oficialmente possível

### 4.1 Garmin

**O que existe:** o **Garmin Connect Developer Program** foi reaberto e reestruturado em 21/10/2026 (DC Rainmaker, 21/10/2026). A página oficial separa:

- **Personal:** chave pessoal no Garmin Connect Web; 28 endpoints **somente leitura** (atividades, saúde, saúde da mulher; JSON e FIT). Não inclui Training/Courses; não escreve treino.
- **Business → Starter:** inclui **Activity API, Courses API, Health API, Training API, Women's Health API**; entrega **push only**; sem dados históricos; teto de **1.000 usuários conectados** (Start Guide 2.0); OAuth 2.0. A Garmin não publica preço; relatos (DC Rainmaker/Garmin Rumors) dizem que Starter é gratuito até 1.000 usuários. O formulário de solicitação exige **nome legal da empresa, site público e URL de política de privacidade** e se destina a “businesses, organizations and other commercial entities”; o FAQ fala em “individual developers and startups”, então **elegibilidade de pessoa física/MEI sem empresa constituída é incerta** — confirmar com `connect-support@developer.garmin.com`. O FAQ diz que a integração típica leva **1–4 semanas após aprovação**; relatos de out/2026 mostram aprovação Starter rápida em alguns casos e espera em outros. Apps Starter podem aparecer como “unverified” na tela de consentimento e a Garmin pode revisar/limitar conexões até a verificação.
- **Business → Enterprise:** mesmas APIs + Golf, backfill histórico, ping/pull, suporte, usuários ilimitados; texto do portal (segundo relatos) fala em taxa de onboarding de **US$ 1.000** e taxa mensal por usuário ativo negociada, com cobrança a partir de **1º/04/2027**; os valores não estão em tabela pública.

**Training API V2 2.0 (doc de 15/10/2026, no Developer Portal):**
- **Server-to-server:** `client_secret` obrigatório na troca/refresh; o Start Guide diz que as APIs não são para dispositivos do usuário final. OAuth 2.0 com PKCE no authorization (`connect.garmin.com/oauth2Confirm`), token em `diauth.garmin.com`; access token curto (exemplo 1 dia; o texto do PDF tem contradição citando 3 meses — tratar como curto) + refresh (~90 dias, rotativo). O usuário precisa autorizar **WORKOUT_IMPORT**; checar `GET https://apis.garmin.com/wellness-api/rest/user/permissions` (lista `["WORKOUT_IMPORT"]`) antes de enviar; 412 se não concedida. `ownerId` do Training API é o ID numérico do Garmin Connect, não o UUID da API de saúde.
- **Endpoints:** `POST https://apis.garmin.com/workoutportal/workout/v2` cria workout; `GET/PUT/DELETE https://apis.garmin.com/training-api/workout/v2/{workoutId}`; `POST /training-api/schedule/` agenda (`{workoutId, date}`), `GET/PUT/DELETE /training-api/schedule/{scheduleId}`, `GET /training-api/schedule?startDate&endDate`. **Não há endpoint para listar workouts nem para consultar se o relógio baixou o treino**; não há sandbox documentado (testes com contas reais). O corpo do `POST /schedule` pode retornar ID escalar/objeto ou 204 (comportamento observado, não documentado); persistir ID e consultar `GET /schedule/{id}`.
- **Estrutura:** `workoutName`, `description` (≤1024), `sport` (`RUNNING`, `CYCLING`, `LAP_SWIMMING`, `STRENGTH_TRAINING`, `CARDIO_TRAINING`, `GENERIC`, `YOGA`, `PILATES`, `MULTI_SPORT`), `segments[]` com `steps[]`; `WorkoutStep` (`intensity` REST/WARMUP/COOLDOWN/RECOVERY/ACTIVE/INTERVAL/MAIN, `durationType` TIME/DISTANCE/OPEN/CALORIES/HR_*/POWER_*/REPS/…, `targetType` PACE/**m/s**, SPEED, HEART_RATE (zona 1–5 ou faixa bpm), CADENCE, POWER, GRADE, RESISTANCE, …) e `WorkoutRepeatStep` (`repeatType`, `repeatValue`, `skipLastRestStep`, `steps[]`); `stepOrder` é global na hierarquia. **Não há alvo RPE**; RPE precisa ir em `description`/alvo aberto ou ser convertido (documentar). Alvo secundário só é garantido para ciclismo/natação, não para corrida. **PACE** em m/s com `targetValueLow` = mais lento e `high` = mais rápido; faixa de FC customizada provavelmente em bpm (validar em relógio); zona de FC depende das zonas configuradas no Garmin do usuário.
- **Limites:** 100 passos por workout de esporte único / 250 em multiesporte na spec, mas Garmin/TrainingPeaks alertam que dispositivos suportam **≤50 passos** em muitos casos — manter ≤50 por segurança. **Rate limit Starter:** 100 chamadas/min por app e **200/dia por usuário** (excluindo OAuth); Enterprise 3.000/min e 1.000/dia/usuário; 429 ao exceder. Um push típico (permissão + create workout + schedule) consome ~3 chamadas; sync semanal automático + replanejamentos consome rápido. Sem lista de workouts e sem confirmação de download pelo relógio: persistir IDs, não repetir `POST` com resposta incerta, reconciliar por schedules do dia e ser honesto na UI (“enviado ao Garmin Connect; sincronize o app/relógio”).

**Alternativa oficial sem Training API — Connect IQ DataField + `setWorkout()` (grande achado de 2026):**
- O Connect IQ é um programa separado e gratuito (SDK 9.3.1 em 08/12/2026), com revisão na Connect IQ Store. O **Connect IQ Mobile SDK Android** (`com.garmin.connectiq:ciq-companion-app-sdk:2.4.0`, Maven Central) permite o app Android enviar mensagens a um app Connect IQ no relógio via Garmin Connect Mobile (não é BLE direto). Mensagens ficam na caixa de entrada do app no relógio se ele não estiver rodando.
- Descoberto em 2026: `WatchUi.DataField.setWorkout()` (API 5.2.0, SDK 9.1, permissão `ActivityControl`) permite que um **DataField** — dentro da atividade **Run nativa** do Garmin — carregue um treino (`Activity.WorkoutStepInfo[]` ou `PersistedContent.Workout`) no **player nativo**; o Garmin executa passos, alertas, repetições e grava a atividade nativamente. Não cria entrada no calendário nem na biblioteca nativa “Workouts” do Garmin Connect; o usuário precisa abrir a atividade Run com o campo de dados do MeuCoach e iniciar. `WorkoutStep` nessa via aceita só `TIME`/`DISTANCE`; `WorkoutIntervalStep` tem `repetitionNumber`/`activeStep`/`restStep`; unidades de `targetValueLow/High` (pace/FC) exigem validação em relógio real. Dispositivos listados incluem Forerunner 165/170/265/570/965/970, fēnix 7/8/9, Venu 3/4/X1, vivoactive 5/6, Edge 840/1040/1050/1060, epix 2, Enduro 3/4, Approach S72, D2 Mach; **não inclui FR255/955**. O app “Workout Field” (Connect IQ Store, set/2026) prova a rota em produção.
- Existe também `PersistedContent.Workout` + `System.exitTo(intent)` (app baixa FIT e o player nativo inicia; API 2.2+) e `Application.DynamicResource` (importa FIT/GPX de bytes; API 6.0.3, modelos mais novos). São alternativas para modelos sem `setWorkout()`.
- **Riscos do Connect IQ:** fragmentação de modelos/API level; manutenção de Monkey C e lista de produtos; **bugs de mensageria no Android reportados entre ago–dez/2026** no Garmin Connect Mobile 5.27.3–5.31.1 (mensagens do app companion não chegam, inclusive no sample oficial), com workaround de reinicializar o SDK; revisão da loja sem prazo público; unidades de alvo incertas. Mitigar enviando o treino com antecedência, cache no relógio, teste na versão atual do Garmin Connect e fallback FIT/USB.
- **Sem parceiro/backend**, o Connect IQ DataField é a única rota que dá experiência de treino guiado no player nativo do Garmin; cobre uma lista relevante de modelos, mas não todos. Estimativa: **3–6 semanas** (primeira vez em Monkey C) + revisão + validação em dispositivos.

**Outras alternativas:**
- **FIT workout por USB:** o Garmin Connect **não** importa arquivo FIT de workout (importa atividades e cursos); respostas de funcionários Garmin confirmam. É possível gerar FIT de workout (tipo 5: File Id + Workout + Workout Step; repetição via `workout_step` com `duration_type = repeat_until_steps_cmplt`, não existe mensagem `workout_interval`; HR absoluto = bpm + 100; potência = W + 1000) e copiar para `GARMIN/NewFiles` ou `GARMIN/Workouts` via USB; o relógio guarda tipicamente até 25 treinos não agendados. Fallback técnico/power user.
- **Endpoints privados do Garmin Connect** (login com usuário/senha, bibliotecas não oficiais como `garminconnect`, `garth`, `garminconnect-js`, MCPs): funcionam na comunidade, mas violam os Termos de Uso (proibição de scraping/acesso não disponibilizado; developer agreement proíbe pedir credenciais do usuário final), expõem credenciais, podem bloquear a conta e quebram sem aviso; **não usar em produto**.
- **FIT SDK oficial Java** (`com.garmin:fit` no Maven Central; `garmin/fit-java-sdk`; FIT Protocol License própria, não OSS) é o caminho seguro para gerar FIT; checar licença antes de embarcar e alinhar com ADR 0003 (parser próprio, sem SDK Garmin).

**Veredito:** melhor cobertura e melhor experiência nativa; **P0 via Training API Starter** se houver aprovação como organização + backend mínimo; **P0/P1 alternativo via Connect IQ DataField** se não houver backend/empresa (3–6 semanas, cobertura média). FIT/USB é fallback obrigatório, não equivalente de produto.

### 4.2 COROS

A COROS hoje tem **dois caminhos oficiais** com níveis de acesso diferentes:

**a) COROS Open API / Partner API (V2.1.1, doc atualizada em 30/11/2026):**
- OAuth 2.0; requisitos: **plataforma estabelecida com base de usuários demonstrada**, **empresa registrada com representante técnico**, compliance de segurança/privacidade e aceite dos termos; aplicar por `api@coros.com` + formulário.
- Recursos: OAuth multi-usuário, webhooks de treino (resumo em ~5 min), sincronização bidirecional de atividades, **structured workout e training plan sync**, rotas GPX/KML, dados diários de saúde, download de FIT, limite de 1.000 chamadas/minuto.
- Detalhes da API de treino (doc Open API): `POST /coros/tp/list/push` envia plano/agenda dos próximos 365 dias (máx. 30 treinos por vez), `POST /coros/tp/workout/push` cria/atualiza um treino, `POST /coros/tp/workout/deleteById` remove treinos não executados de hoje em diante; `Structure` tem `Step`/`Repetition`, duração em metros/segundos/repetições/“EndManually”, recuperação em segundos, BPM ou manual, alvos `PercentOfThresholdHr`, `PercentOfThresholdSpeed`, `PercentOfFtp`, faixas (`RangeOf...`), cadência; `WorkoutDay`, `StartTime`, `TotalTime`, `LastModifiedDate`. Token de acesso padrão 30 dias + refresh.
- **Limitações:** só remove treinos não executados de hoje/futuro; parceiro precisa ser empresa/plataforma; aprovação e contrato.
- **Runna** usa conexão de “Connected Apps” para sincronizar as próximas 2 semanas, atualizar mudanças e remover treinos concluídos; o usuário ainda precisa abrir o app COROS → Training Calendar → “Sync with your device” para levar ao relógio; a COROS não permite à Runna remover plano inteiro depois de enviado. Isso é a prova de conceito do modelo.

**b) COROS MCP oficial (self-service, sem aprovação):**
- Endpoint `https://mcp.coros.com/mcp`; OAuth 2.0 com **Dynamic Client Registration** e **PKCE**; cliente público sem `client_secret` é suportado; access token 30 dias, refresh token 180 dias; `offline_access`.
- Ferramentas de treino (escrita desde 21/09/2026): `createSingleWorkout`, `createScheduledWorkout`, `scheduleWorkout`, `updateWorkoutDetails`, `updateScheduledWorkout`, `queryTrainingSchedule`, `queryWorkoutLibrary`, etc. Criação/edição para **running, cycling, trail running**; agendamento de treino avulso de hoje até **+90 dias**; planos de 4–16 semanas com início de hoje até +14 dias; o schema completo de `course`/alvos deve ser obtido via `tools/list` e validado (claim de pace/FC/cadência por ferramenta). **Não há alvo RPE estruturado** para corrida (só Hybrid Fitness no app); usar descrição/texto. O MCP **não move nem remove treino** do calendário (só o app COROS); não há webhooks até MCP Events (jan/2027).
- **Importante:** a própria COROS escreve que **não recomenda o MCP como API de dados de uso geral**; definições de ferramentas podem mudar; sem webhooks, sem sync bidirecional, sem GPX (isso é Partner API); escopo `mcp.tools` **não tem separação read-only** (inclui leitura e escrita; o app precisa filtrar as ferramentas que chama); para sincronização automática recomenda no mínimo 1 h entre polls.
- O MCP é voltado a clientes de IA/agentes, mas o protocolo é aberto: um app Android pode implementar OAuth + JSON-RPC/MCP mínimo e chamar só as ferramentas de escrita. É a rota mais rápida para um piloto sem backend (cliente público) — com a ressalva de escopo amplo e volatilidade.

**Manual/alternativas:** Training Hub importa **atividades** `.fit`/`.tcx`, não treinos estruturados; não há importação de workout FIT no app. O builder nativo do app/Training Hub e integrações de terceiros são o caminho. O COROS Open API permite alvos percentuais de limiar (FC/pace/FTP), faixas e cadência, sem RPE; a API oficial cobre **todos os relógios COROS** (exceção de recursos em Kiprun 500/900) e o app sincroniza as próximas 2 semanas de um plano por vez. Evitar misturar alvos de pace e FC no mesmo passo via Intervals.icu (bug conhecido de passos “Not set”).

**Veredito:** **P0 via MCP** para o piloto app-direct; **Partner API** quando houver empresa/usuários para escala e para webhooks/remoção mais limpos.

### 4.3 Zepp Health / Amazfit

**API oficial de treinos (Zepp Open Platform):**
- `POST https://api-open.zepp.com/users/-/workouts?version=2.0.0`, Bearer token OAuth 2.0; documentação pública em `devopen.zepp.com`.
- **Janela móvel de 7 dias:** a cada requisição envia-se `startDate`, `endDate` (= start + 6 dias) e **todos** os treinos do período; atualização é sempre da janela inteira; para limpar, enviar `workouts: []` (o servidor remove o que estiver nos próximos 7 dias a partir do processamento); revogar autorização remove os treinos sincronizados.
- **Workout V2:** `workoutId`, `workoutDate` (ISO 8601), `sport` (`RUNNING`, `CYCLING`, `LAP_SWIMMING`, `OPEN_WATER_SWIMMING`, ...), `workoutName`, `description`, `steps`; `Steps` aceita `WorkoutStep` e `WorkoutRepeatStep`, `intensity` (`INTERVAL`, `REST`, `WARMUP`, `COOLDOWN`, `RECOVERY`, `ACTIVE`), `durationType` (`TIME`, `DISTANCE`), `durationValue`, `targetType` (`POWER_LAP`, `HEART_RATE_LAP`, `PACE_LAP`), `targetValueLow/High`, `secondaryTargetType` (`CADENCE`), `repeatValue`, sub-steps.
- **Onboarding:** criar conta de desenvolvedor, **verificação empresarial** (Enterprise Full Name/Business Address/contato) com aprovação, registrar app com callback HTTPS, pedir permissões de dados, obter Client ID/Secret. OAuth code troca em `https://auth.zepp.com/v2/oauth2/access_token` com `client_secret`; access token `expires_in: 3600` + refresh token. É cloud-to-cloud, com backend e segredo de cliente; não há caminho “individual” público documentado. O suporte é `open-api-support@zepp.com`.
- **Prova de mercado:** Runna suporta “todas as Amazfit” via app Zepp: sincroniza as próximas 2 semanas, atualiza ao mudar o plano e remove ao concluir; o usuário pode precisar puxar manualmente no app Zepp; treinos concluídos voltam ao Runna pelo Zepp. TrainingPeaks (via Terra), Intervals.icu, Final Surge e Nolio também enviam treinos estruturados para o Zepp. Isso confirma que a API de treino da Zepp funciona para o caso de uso.
- **Detalhes práticos medidos por parceiros** (não são contrato oficial; validar no aparelho): apenas V2 funciona (V1 quebra no app); `sport` aceita na prática só `RUNNING`, `CYCLING`, `LAP_SWIMMING`, `OPEN_WATER_SWIMMING` — esportes fora disso podem ser **silenciosamente descartados com resposta de sucesso** (trail/MTB viram variantes de running/cycling; força não é suportada); `durationValue` é segundos para `TIME` e **metros** para `DISTANCE`, `PACE_LAP` em **m/s** (o doc diz “segundos” para durationValue; há ambiguidade); não há GET dos planos publicados (o ledger local é a fonte); no relógio o treino aparece no tipo principal e pede subtipo; textos por etapa podem não aparecer no relógio (só no app Zepp); alvos em percentual não são aceitos por alguns parceiros (usar valores absolutos; parceiros como Terra/Good Coach convertem % para absolutos); cadência só como alvo secundário ou não enviada; RPE não é campo nativo (parceiros convertem para faixa de FC ou texto). **Validar especialmente no Amazfit Balance do usuário 0:** anúncios oficiais citam T-Rex 3 Pro/Balance 2/T-Rex 3 como primeiros modelos com planos de terceiros, enquanto a Runna afirma “todas as Amazfit”; o suporte varia por modelo/firmware e pode não cobrir o Balance original.
- **Watch-side:** Zepp OS tem **Workout Extension** (plugin dentro do app nativo Workout; API_LEVEL 3.6+; dispositivos como T-Rex 3, Cheetah Pro/Round/Square, T-Rex Ultra, Falcon; requer app próprio publicado na loja, revisão de 1–5 dias). É uma extensão de UI/dados no treino nativo, **não** cria passos nem insere treino no calendário; o `Workout` sensor de mini programs é somente leitura. Para entrega de treino, a Workout API oficial é o caminho.
- **Não oficial:** o `amazfit-mcp` e outros clientes fazem login no fluxo web da Zepp e criam treinos na agenda por API reversa; funciona para uso pessoal, mas não é sancionado, pode quebrar e expõe credenciais — não usar no produto.

**Veredito:** **P0/P1 estratégico** (marca do usuário 0; Runna/TP/Intervals/FS validam); depende de verificação empresarial + backend. Se a aprovação empresarial for barrada, não há alternativa oficial para entrega nativa; restaria app Zepp OS (limitado a certos modelos) ou FIT/USB (não é fluxo do app Zepp). Validar compatibilidade no Balance antes de prometer.

### 4.4 Suunto

- **Suunto Cloud API / Partner Program** (OAuth 2.0; JWT 24 h + refresh; headers `Authorization: Bearer` e `Ocp-Apim-Subscription-Key`; troca de token com Basic `client_id:client_secret`). Exige aprovação no programa de parceiros: **empresas/organizações** (comercial ou não), acordo de API, resposta em até ~2 semanas, assinatura Production para aparecer no app; não é para uso pessoal. Não há SDK móvel; `client_secret` exige backend. Endpoints de guias: `POST /v2/guides/files` (ZIP), `GET /v2/guides/items`, `PUT /v2/guides/files/{id}`, `DELETE`, `GET` do ZIP; `externalId` duplicado retorna 409; `owner` deve bater com o app.
- **SuuntoPlus Guides Cloud API:** permite criar/atualizar/listar/remover **guides** (não “workouts” no calendário nativo). O guide é um ZIP com `guide.json` + `icon.png` (300×300); `guide.json` suporta `type: sequence`, `name`, `description`, `richText`, `shortDescription`, `owner`, `url`, `activities`, `usage: workout`, `localDate`, `externalId`, `steps` (até 1000), `FieldsStep` e `RepeatStep` (até 100 repetições, sem repeat aninhado), campos (texto, FC, pace, velocidade, potência, cadência, distância, duração, etc.), `targetHeartRate` (bpm/faixa), `targetPace`/`targetSpeed` (m/s ou faixa), `targetPower`, `targetCadence` (**Hz**; 90 rpm = 1.5), notificações, `transitions`/`conditions` (`manualLap`, `stepDistance`, `stepDuration`, `distance`, `duration`, `or`/`and`, localização, rota). Não há alvo RPE. O guide aparece no app Suunto e o usuário o seleciona no relógio (SuuntoPlus → Guides); o guia pode avançar por tempo/distância/botão e mostrar alvo/contagem/notificação.
- **Limitações:** o usuário precisa sincronizar/selecionar o guide no relógio; `localDate` gera lembrete, mas não entra no calendário do app; não pode ser usado junto com um SuuntoPlus Guide/sports app na mesma atividade; armazenamento do relógio remove guias antigos não usados. Nem todo modelo suporta: página oficial lista Race 3S, Vertical 2, Race 2, Race S, Race, Ocean, Vertical, 9/9 Baro/Peak/Peak Pro, 5/5 Peak, 3; **Suunto Run/Run 2 não são compatíveis/garantidos** (Runna e RunMotion excluem Run; fórum relata rejeição por IDs de esporte). `Suunto Workout Upload API` sobe **atividade** FIT concluída, não plano. O app Suunto tem builder nativo de treino estruturado e sincroniza como guide; o app **não importa arquivo de treino** (só rotas GPX).
- **Runna** entrega treinos como guides agendados (próximas 2 semanas), com outdoor/treadmill; em esteira os alvos de pace não aparecem no relógio; o usuário recebe notificação de guide no dia e pode selecionar; concluir em outro dia ainda vincula à sessão original.
- **TrainingPeaks/Final Surge/Intervals.icu** sincronizam treinos como SuuntoPlus Guides (Final Surge ~4 dias; Intervals ~1 semana; TP conforme integração).

**Veredito:** viável e comprovado por Runna/TrainingPeaks/Final Surge/Intervals, mas com UX “guide” (não agenda nativa de treino), aprovação de empresa e restrições de modelo. **P2**, atrás de Garmin/COROS/Zepp; útil se o público Suunto aparecer.

### 4.5 Polar

- **Polar AccessLink API v3 e Dynamic API v4:** OAuth 2.0; qualquer usuário Polar Flow registrado pode criar um cliente em `admin.polaraccesslink.com`; endpoints de exercícios (FIT/TCX/GPX), atividade diária, HR contínuo, sono, Nightly Recharge, cardio load, dados físicos, **training targets (leitura)**; webhooks de exercício/sono/cardio etc. Rate limits v4: 3.000/15 min e 100.000/24 h por client ID; v3 dinâmico por usuários.
- **Não há endpoint público de escrita/criação de training target/workout** na AccessLink: v3 é leitura; v4 aceita `GET /training-target/calendar-targets` e `GET /training-target/favorites`, escopos só `:read` (`training_targets:read`, `calendar:read`). Relatos de fóruns e o `polar-flow-mcp` confirmam que criam alvos via API web privada do Flow, não sancionada. O Polar BLE SDK é para sensores/relógios (HR/ECG etc.), não escreve training targets.
- **Caminho oficial para treino estruturado:** integração **TrainingPeaks × Polar Flow** anunciada em 18/03/2025: planos e treinos estruturados do TrainingPeaks sincronizam automaticamente para o diário do Polar Flow (sync diário + botão Refresh; atualização de treinos concluídos de volta), com limite de **20 fases** por alvo; zonas do TrainingPeaks são mapeadas para as 5 zonas do Polar; o Polar importa treinos do dia atual + 30 dias, e relógios recentes mostram até ~14 dias; título 45 caracteres/notas 500; só treinos criados no Workout Builder do TP; sem RPE nativo. A API do TrainingPeaks está **fechada a novos parceiros** (página de acesso em 28/12/2026) e exige parceria.
- **Consequência para o MeuCoach:** não há integração direta oficial de escrita para Polar. Opções: (a) não integrar; (b) depender de o usuário ter TrainingPeaks e nosso app exportar/importar via TrainingPeaks (mas a API do TrainingPeaks é de parceiro e fechada); (c) usar API privada do Flow (não recomendado). **P3**; no máximo oferecer tutorial de criação manual no Flow ou exportação de arquivo/descrição.

### 4.6 Wahoo

- **Wahoo Cloud API** (`developers.wahooligan.com/cloud`): OAuth 2.0 com PKCE/cliente público suportado; escopos `workouts_read/write`, `plans_read/write`, `routes_read/write`, `user_*`, `power_zones_*`, `offline_data`; aprovação de aplicação (sandbox e produção são apps separados; documentação completa em `cloud-api.wahooligan.com` após aprovação). Access token 2 h; máximo 10 tokens não revogados por usuário; rate limits sandbox 25/5 min, 100/h, 250/dia; produção 200/5 min, 1.000/h, 5.000/dia.
- **Planos/workouts:** `POST /v1/plans` recebe `plan.json` v1.0.0 + `external_id`; `plan.json` tem `header` + `intervals`, gatilhos `time`/`distance`/`kj2`/`repeat`, `intensity_type`, `targets` com tipos `rpm`, **`rpe` 1–10**, `watts`, `hr` (bpm), `speed` (m/s), `ftp`/`map`/`ac`/`nm`, `threshold_hr`/`max_hr`/`threshold_speed`, e repetições aninhadas; `POST/PUT/DELETE /v1/workouts` agenda no calendário. No ELEMNT, só o primeiro tipo de alvo é usado. É a API mais expressiva das quatro, inclusive **RPE estruturado**; não tem gatilho de volta manual.
- **Limitações:** aprovação; plano só aparece no ELEMNT/app se agendado **de hoje até +6 dias**; o app Wahoo mostra hoje/amanhã; **ELEMNT RIVAL foi descontinuado** e, segundo a página de ajuda, só aceita planos via TrainingPeaks; o foco atual é ciclocomputador ELEMNT e player no celular, não relógio de corrida novo. Import de `.fit` de treino só via USB em ACE/BOLT 3/ROAM 3 (pasta `plans`); app importa só rotas FIT/GPX/TCX; SYSTM não importa treino próprio. Há conflito documental sobre planos de terceiros no RIVAL — tratar como não garantido.
- **Prova:** TrainingPeaks, Intervals.icu, TrainerRoad, Xert, SYSTM etc. usam o Cloud API/ELEMNT; Runna não suporta Wahoo; Final Surge só envia atividades do Wahoo para o FS.
- **Veredito:** API excelente, produto errado para corrida de relógio em 2026. **P3 para corrida**; só priorizar se o MeuCoach incluir ELEMNT/ciclismo ou o app Wahoo no celular.

### 4.7 Wear OS, Galaxy Watch/Samsung Health e Pixel Watch

- **Não existe** um “calendário/treino nativo” do Wear OS que um app Android de celular possa preencher por API. O Health Services (`ExerciseClient`) é uma API **do app que está rodando no relógio**; ele gerencia a sessão de exercício, sensores, metas, atualizações e gravação — **não** existe motor nativo de passos/intervalos; o app implementa a máquina de estados. O **Wear OS 7** anunciou um **Wear Workout Tracker** (parceria ASICS Runkeeper) como experiência padrão de rastreio, mas em 28/12/2026 **não há API pública documentada** dele e ele não é um “inbox de planos”; monitorar, não depender.
- Para o MeuCoach entregar um treino estruturado ao relógio, é preciso um **app Wear OS próprio** (módulo `:wear` novo, mesmo `applicationId` e assinatura, instalável no relógio), que:
  - recebe o treino do celular (Data Layer API `DataClient` para plano/resultado e `MessageClient` para comandos, com `CapabilityClient` para descobrir dispositivo; assumir que o Data Layer pode rotear pela nuvem do Google quando Bluetooth não estiver disponível — decisão de privacidade/ADR);
  - implementa o player de passos/repetições com contagem, vibração, tela e, se quiser, áudio;
  - usa `ExerciseClient` em foreground service (`foregroundServiceType="health|location"`, permissões de saúde/localização, `ONGOING_ACTIVITY`/Live Updates) para sensores/gravação; **um único exercício ativo entre todos os apps** (iniciar o MeuCoach encerra o do Samsung Health, e vice-versa: checar `getCurrentExerciseInfoAsync()` e confirmar); se o callback ficar 5 min sem listener, o Health Services encerra; usar `getCapabilitiesAsync()` e `ActiveDurationCheckpoint`;
  - pode gravar a sessão concluída no Health Connect (`ExerciseSessionRecord`, via telefone) e/ou enviar de volta ao celular. **Health Connect não roda no relógio**; o telefone faz a escrita.
  - Requisitos atuais: `health-services-client` 1.1.0 (estável em 23/09/2026), `play-services-wearable` 20.0.1, Compose for Wear OS 1.7.2, `wear-ongoing` 1.1.1, Horologist 0.7.15 (opcional); alvo Wear OS 6+/targetSdk 36 usa `android.permission.health.READ_HEART_RATE` (+ `READ_HEALTH_DATA_IN_BACKGROUND`), enquanto `BODY_SENSORS` fica limitado a Wear OS ≤5.1; GPS no relógio; `minSdk` do módulo a decidir (30 cobre Wear OS 3; 31 alinha ao app).
- **Samsung Health:** o app Galaxy Watch envia dados para o Samsung Health no celular e o Samsung Health sincroniza com o Health Connect; o **Samsung Health Data SDK v1.1.0** (sucessor do SDK antigo descontinuado em 31/07/2025) permite ler e **inserir sessões de exercício concluídas** (`ExerciseSession`, com logs de FC/distância etc.), mediante **parceria + access code** para escrever em produção (e registro de pacote/assinatura). A tabela oficial Samsung Health × Health Connect (15/12/2026) **não lista `PlannedExerciseSessionRecord`**. Não há API pública de “treino planejado/programa” que faça o treino aparecer no player nativo do Galaxy Watch; Running Coach, programas, iFIT e Strava Routes são produtos/parcerias de negócio. O FAQ da Samsung afirma que **o Health Connect não é suportado em Wear OS**. Portanto, para Galaxy Watch, o caminho realista é app Wear OS próprio (ou app Samsung parceiro, se existir contrato específico).
- **Health Connect `PlannedExerciseSessionRecord`:** disponível em `androidx.health.connect:connect-client:1.1.0` (feature `FEATURE_PLANNED_EXERCISE`, API 35/Android 15 ou U Extensions 13; permissões `READ_PLANNED_EXERCISE`/`WRITE_PLANNED_EXERCISE`); estrutura: sessão com `startTime/endTime` (podem ser futuros), `LocalDate + duração` (construtor alternativo), `exerciseType`, `blocks` (`PlannedExerciseBlock`: `repetitions`, `steps`, descrição), `steps` (`PlannedExerciseStep`: tipo de exercício, fase, `completionGoal`, `performanceTargets`, descrição); metas de conclusão incluem duração, distância, repetições, passos, calorias, manual; alvos incluem FC (bpm), **velocidade** (não existe PaceTarget; converter pace para m/s), cadência, potência, **RPE**, peso, AMRAP. Isso é um **depósito** para apps de treino lerem e escreverem; a documentação do Google diz “training apps write, workout apps read”, mas **não** promete que o app nativo do relógio vá ler. O Google Health não lista planned exercise entre os tipos lidos; relatos independentes (Runsei, out/2026) dizem que “planned sessions não viajam pelo Health Connect” e usam app Wear OS próprio. **Não construir entrega sobre esse record.**
- **Leitura de `ExerciseSessionRecord`:** útil e barata para importar corridas concluídas de Samsung Health/Google Health/COROS/Zepp etc. (quando esses apps gravam no Health Connect) — complementa, mas não substitui, o FIT manual nem a leitura via API da marca. Permissão `READ_EXERCISE` (API 34/U Ext 7); **sem `READ_EXERCISE_ROUTES` no MVP**; `dataOrigin`/`device` distinguem a origem; sem permissão de histórico só 30 dias antes da primeira concessão; sem push (sync ao abrir + ChangeLogs/worker); exige declaração de Health apps + Data Safety + justificativa no Play Console. Escrever `PlannedExerciseSessionRecord` só faz sentido se existir consumidor real.

**Veredito:** para Galaxy Watch/Pixel Watch, **app Wear OS próprio** é o caminho real (P2/P3, estimativa 8–12 semanas de dev + 2–4 semanas de campo/revisão; MVP robusto ~2–4 meses). Health Connect é complemento de leitura (P1 barato), não entrega. Não prometer “treino no relógio” via Health Connect.

### 4.8 Apple Watch

- Não há API de servidor da Apple para escrever treino no Apple Health/Watch; o acesso é via **app iOS** com HealthKit e, para treinos estruturados no app Workout nativo, **WorkoutKit** (iOS 17+/watchOS 10+; `WorkoutScheduler.schedule(_:at:)`; até 15 treinos, visíveis nos 7 dias anteriores/seguintes; segundo Runna, requer iOS 18.3+ para o fluxo deles), ou app Apple Watch próprio (HealthKit `HKWorkoutSession`/`HKLiveWorkoutBuilder` + WatchConnectivity/Workout Mirroring).
- O Runna usa exatamente isso: app Apple Watch próprio + integração WorkoutKit para o app Workouts nativo; sincroniza 2 semanas; requer iPhone/Apple Watch Series 4+ e watchOS compatíveis.
- Configurar Apple Watch exige iPhone; um app Android-only **não consegue** entregar treino ao Apple Watch. Só com app iOS próprio, ou via agregador que tenha app iOS (Stridee/TrainingPeaks/Final Surge/Terra etc.), ou exportando para plataforma intermediária.
- **Fora do escopo** do MeuCoach Android atual; registrar como decisão de produto (não prometer suporte a Apple Watch).

### 4.9 Matriz-resumo

| Marca/plataforma | API oficial de escrita de treino? | Autenticação/onboarding | Experiência no relógio | Atividade de volta | Manual/alternativa | Esforço | Recomendação |
|---|---|---|---|---|---|---|---|
| **Garmin** | Sim — Training API V2 (Starter/Enterprise) | OAuth 2.0; aprovação business (empresa/site/privacidade); backend; `WORKOUT_IMPORT`; Starter ≤1.000 usuários, 100/min app, 200/dia/usuário | Nativa (Workouts/Calendar) | Activity API/webhooks (Starter push only; Enterprise histórico) | **Connect IQ DataField `setWorkout()`** (sem backend/parceiro; lista de modelos API 5.2+); FIT/USB (Connect não importa workout) | Training API: médio-alto; DataField: alto (3–6 sem.) | **P0 Training API**; **P0/P1 DataField** como alternativa sem backend |
| **COROS** | Sim — Partner API e MCP oficial | Partner: empresa/aprovação; MCP: OAuth2 DCR/PKCE self-service (cliente público) | Nativa (Training Calendar/Workout) | Partner: webhooks/bidirecional; MCP: polling (sem webhook até 2027) | Builder nativo; sem import de workout FIT | MCP 1–3 sem.; Partner 2–4 sem. após credenciais | **P0 MCP**; Partner depois |
| **Zepp/Amazfit** | Sim — Workout API (janela 7 dias, V2) | OAuth2 Bearer (access 1 h + refresh); verificação empresarial; backend; callback HTTPS | Nativa no app Zepp/relógio (modelos recentes; validar Balance) | API de atividades/webhooks (outro produto) | Sem import de workout FIT; Workout Extension é plugin de app próprio | Médio-alto | **P0/P1** (usuário 0) |
| **Suunto** | Sim — SuuntoPlus Guides Cloud API | OAuth2 + subscription key; Partner Program (empresa, ~2 sem. resposta); backend; Production | Guide (usuário seleciona/sincroniza no relógio) | API de atividades | Builder nativo; sem import de workout FIT (só rota GPX) | Médio-alto (2–4 sem.) | **P2** |
| **Polar** | Não (AccessLink v3/v4 só leitura; TrainingPeaks é a ponte) | AccessLink OAuth2 (cliente criável por usuário), mas sem escrita de alvo | Nativo via TrainingPeaks | AccessLink leitura | Só via TrainingPeaks (API fechada a novos parceiros) ou API privada, não recomendada | Bloqueado direto | **P3** |
| **Wahoo** | Sim — Cloud API (plans/workouts write; RPE 1–10) | OAuth2/PKCE; aprovação de app; sandbox+produção; access 2 h; 10 tokens/usuário | Planned Workouts no app/ELEMNT (RIVAL descontinuado; só TP) | API de atividades/webhooks | `.fit` via USB só ACE/BOLT3/ROAM3; app importa só rotas | Médio (2–3 sem.) | **P3 para corrida**; só bike/app Wahoo |
| **Wear OS / Galaxy Watch** | Não há push de sistema; app Wear OS próprio | Sem aprovação de marca; Play Store; permissões de saúde/Wear; Health apps declaration | Player próprio (nosso app) | Health Connect (via telefone); Samsung Health Data SDK exige parceria | Health Connect não roda no relógio; Samsung SDK só sessão concluída | Alto (8–12 sem. dev + campo) | **P2/P3** |
| **Apple Watch** | Não para Android; exige app iOS | App iOS + HealthKit/WorkoutKit | Nativa só com app iOS | HealthKit | Agregador com app iOS | Muito alto | **Fora de escopo** |
| **Health Connect** | Não é entrega; armazena `PlannedExerciseSessionRecord` | Permissões READ/WRITE_PLANNED_EXERCISE; feature flag; API 35/U Ext 13 | Nenhuma garantia de consumo (Google Health/Samsung não listam) | Lê `ExerciseSessionRecord` (READ_EXERCISE) | — | Baixo (1–2 sem.) | **P1 leitura de exercício**; escrita só com consumidor |
| **Huawei Health Service Kit** | Sim — Running course import (só corrida) | OAuth escopo `healthplan.write`; aprovação Health Service Kit; PF limitado/básico; empresa com capital mínimo na maioria; revisão ~10 dias úteis | Curso de corrida no app/relógio Huawei | Health Kit API | Sem import de arquivo pelo usuário | Alto | **P3** (alto custo regulatório) |
| **Intervals.icu** | Sim (calendário) — `POST /athlete/{id}/events` com descrição ou FIT/ZWO; sync para Garmin/COROS/Suunto/Wahoo/Amazfit/Huawei/Zwift; **não Polar** | API key pessoal (single-user) ou OAuth público+PKCE para app multiusuário (requer aprovação do app); termos de API (31/12/2026) | Nativa nos destinos (depende do sync de cada marca) | Integrações próprias | — | Baixo-médio | **Opcional para power users/single-user**; não é UX de massa |
| **TrainingPeaks / Final Surge** | Sim, mas fechados | TP: só parceiros aprovados (página atual não aceita novos); Final Surge: API interna não documentada | Nativa/Garmin/Suunto/Polar/Wahoo/Amazfit/COROS | Sim | — | Parceria comercial | **Não contar** no curto prazo |
| **Stridee / Terra (agregadores)** | Sim | API key/contrato + backend B2B | Stridee: Garmin/COROS/Wahoo/Suunto/Apple; Terra: + Zepp/Huawei/TrainingPeaks etc. | Status/pushes | — | Baixo-médio + custo | **Opcional** (Stridee €39–249+/mês; Terra US$ 99/mês add-on + base) |

---

## 5. Cases de sucesso e o que aprender com eles

### 5.1 Runna (referência mais próxima do MeuCoach)

Runna é um app de planos de corrida personalizados que entrega treino guiado em Garmin, COROS, Suunto, Amazfit/Zepp e Apple Watch (e menciona Fitbit em artigos de suporte). O que a documentação de suporte mostra:

- **Garmin:** conecta OAuth; envia **as próximas 2 semanas** toda segunda; atualiza os treinos quando o plano muda; remove concluídos/pulados; o Garmin Connect recebe e repassa ao relógio, mas o usuário pode precisar sincronizar manualmente (botão de sync do app); o treino aparece em Run/Workouts/Training Calendar; iniciar o treino agendado (não corrida livre) é o que garante o vínculo da atividade de volta; só corrida sincroniza (força/ioga não); áudio depende do relógio; auto lap/auto pause atrapalham intervalos; unidades precisam bater; versões antigas do relógio podem não suportar todos os recursos.
- **COROS:** conecta via “Connected Apps & Watches”; sincroniza próximas 2 semanas (atualiza toda segunda para Premium; trial só a semana); muda o plano → atualiza; concluiu → remove; o usuário precisa **abrir o app COROS e “Sync with your device”**; a COROS não permite à Runna remover o plano inteiro depois; iniciar pela agenda do relógio garante o vínculo; alvos de pace aparecem; unidades idem; auto lap/auto pause idem; só corrida.
- **Suunto:** entrega como **SuuntoPlus Guides** agendados; suporta modelos específicos (não Suunto Run); outdoor/treadmill; em treadmill os alvos de pace não aparecem; guia pode ser selecionado no dia; concluir em outro dia ainda vincula à sessão original; mudanças só no Runna (não no calendário Suunto).
- **Amazfit/Zepp:** sincroniza **próximas 2 semanas** para o app Zepp; atualiza ao mudar plano, remove ao concluir; “todas as Amazfit” compatíveis; usuário pode precisar puxar atualização no app Zepp; atividade volta pelo Zepp e vincula; só corrida; auto lap/pause e áudio idem; FAQ confirma que dá para correr sem o celular e sincronizar depois.
- **Apple Watch:** app Apple Watch próprio + integração com app Workouts via **WorkoutKit** (iOS 18.3+/watchOS 10+); 2 semanas; áudio próprio só no app Runna; WorkoutKit não tem os áudios customizados; HealthKit para volta.
- **Wear OS:** Runna **não tem app Wear OS nativo** em dez/2026; usuários de Galaxy Watch/Pixel Watch usam pontes como **Watchletic** (app Wear OS 5+ que importa planos do calendário Runna/TrainingPeaks/Final Surge/Intervals e executa intervalos com Health Services) ou reclamam da ausência. Watchletic e Stryd Wear OS (lançado em 22/12/2025) são as provas de que o modelo “plano no telefone → app Wear próprio → Health Connect no telefone” funciona, mas exige app de relógio.
- **Padrão:** Runna tem **backend, aprovações de parceiro e um time**; não é um app local-first. A experiência “mágica” depende de um conjunto de concessões: janela de 2 semanas, sync manual do app da marca, iniciar pelo treino agendado, limitações de áudio/alvos por modelo, degradação em esteira e só corrida.

### 5.2 TrainingPeaks, Polar e outros agregadores

- TrainingPeaks é o agregador clássico de treino estruturado; empurra treinos para Garmin (Training API; próximos 15 dias; RPE não suportado; 50 passos), Wahoo, Suunto, COROS (7 dias) e, desde 18/03/2025, **Polar Flow** (anúncio oficial da Polar). A integração Polar importa treinos do dia + 30 dias, mapeia zonas para 5 zonas, limita 20 fases por alvo, sync diário + Refresh, e devolve atividades concluídas. Ensina:
  - **zonas do dispositivo vs zonas do app** precisam ser mapeadas com cuidado (o TrainingPeaks tem mais de 5 zonas; Polar força 5);
  - **limite de fases/passos** e estruturas mais ricas podem ser rejeitadas;
  - **sync não é instantâneo** (uma vez ao dia por padrão no Polar).
- **A API do TrainingPeaks não está aceitando novos parceiros** em 28/12/2026 (`api.trainingpeaks.com/request-access`) e não atende uso pessoal; os termos também restringem concorrência. A aquisição do TrainingPeaks pela Garmin (citada em comparação de 2026 do Apps for Strava) mostra risco de concentração. Portanto, TrainingPeaks é referência de produto, **não rota de integração** para o MeuCoach no curto prazo.
- **Final Surge** sincroniza com Garmin/COROS/Suunto/Polar/Wahoo/Apple/Amazfit/Stryd/Zwift, mas **não tem API pública documentada** (integrações de terceiros usam API interna não documentada; risco alto). Também não é rota direta.
- **Intervals.icu** é a plataforma intermediária aberta mais interessante: API REST gratuita, API key pessoal ou OAuth 2.0 (com PKCE para clientes públicos; app OAuth precisa de aprovação), `CALENDAR:WRITE`; cria eventos `WORKOUT` com `external_id`, descrição nativa ou **FIT/ZWO/MRC/ERG em base64**; sincroniza com Garmin, COROS, Suunto, Wahoo, Amazfit, Huawei, Zwift, MyWhoosh, Hammerhead, iGPSPORT, Magene etc. (não Polar). Termos de API atualizados em 31/12/2026 exigem respeito a rate limits, não embutir credenciais em app distribuído, dados Strava excluídos e atribuição Garmin. Para o usuário 0/single-user, “API key do usuário” é um atalho de baixo esforço; para distribuição, precisa de OAuth aprovado e consentimento explícito. Há bugs conhecidos de mapeamento (COROS com passos mistos pace/FC; Suunto Run) e depende de o usuário ter conta e conectar o relógio.
- **Terra** é um agregador B2B de planned workouts (Garmin, COROS, Wahoo, Suunto, TrainingPeaks, Huawei, Zepp, Apple, Hevy) com add-on de **US$ 99/mês** + plano base e backend próprio; normaliza alvos (converte % para absolutos etc.), mas adiciona custo/processador e não é local-first. Stridee (abaixo) é o outro agregador.

### 5.3 Stridee (agregador de 2026)

- Plataforma nova que oferece `POST /v1/workouts` com um único payload para Garmin, COROS, Wahoo, Suunto e Apple Watch (não cobre Zepp/Polar/Wear OS); faz o encoders, approvals e OAuth; devolve `pushes` por provedor com status `synced`/`pending`/`unsupported`/`failed` e códigos de razão (`not_permitted`, `not_connected`, `unsupported`, `provider_error`, `schedule_failed`); 60 pushes de dispositivo/minuto por conta; documenta explicitamente as capacidades de cada provedor (Garmin leva tudo; COROS/Wahoo/Suunto levam tempo/distância/repetições/aberto + pace/FC/potência/cadência + repeat simples, sem zonas/percentuais/`repeat_until`/multi-esporte/força; Suunto Run/Run 2 sem SuuntoPlus; Wahoo só dentro de 6 dias; etc.).
- Preço (página de 2026): Hacker €39/mês (até 100 usuários conectados), Startup €99/mês (até 500), Scale €249/mês (até 1.500 + €0,15/usuário conectado extra), Enterprise sob contrato; 14 dias de teste; cobrança anual dá 2 meses grátis.
- **Leitura para o MeuCoach:** o Stridee é uma referência de **capability matrix** e de semântica de status; como produto, é um atalho se houver orçamento e aceitação de dependência de terceiros. Não resolve Zepp/Polar/Wear OS, que são justamente relevantes para o usuário 0/Brasil.

### 5.4 Outros sinais

- **Garmin Personal API (out/2026)** é somente leitura; não serve para treino. A abertura do Starter é o que mudou o jogo para apps pequenos; o **Connect IQ DataField `setWorkout()`** (2026) criou uma rota oficial sem backend/parceiro para parte dos relógios — caso real “Workout Field” na Connect IQ Store.
- **Coros MCP** é usado por clientes de IA (ChatGPT, Claude) e tem integração de treino; a própria COROS diz que apps de treino/analytics são um caso de uso, mas para produção recomenda Open API.
- **Zepp Open Platform** tem exemplos de parceiros (ex.: “Nolio Test Bike”) na documentação de Workout; Runna, TrainingPeaks (via Terra), Intervals.icu, Final Surge e Nolio enviam treinos estruturados; há pedidos públicos de plataformas brasileiras (RunKing/Chronomax) por acesso em nov/2026, ainda sem resposta pública — sinal de que o onboarding empresarial pode ser lento/opaco.
- **Fóruns/agregadores**: vários apps de 2026 (Runsei, Watchletic, Stryd Wear OS) construíram app Wear OS próprio porque Health Connect não leva plano ao relógio; isso reforça a conclusão da seção 4.7.
- **Outros ecossistemas**: Google Fit APIs estão fechadas/em depreciação; a Google Health API (sucessora do Fitbit Web API) não tem tipo de planned workout; Withings/Oura/WHOOP são somente leitura (WHOOP tem pedido público de write API em 2026); Huawei Health Service Kit tem running course import oficial, mas com elegibilidade/capital alto; Strava não tem treino estruturado. Não são caminhos para o MeuCoach agora.

---

## 6. Bibliotecas, SDKs e ferramentas

### 6.1 O que já temos no projeto

- **Android/Kotlin:** AGP 9.4.1, Kotlin 2.4.21, Compose, Hilt, Room 2.8.5, DataStore 1.3.0, WorkManager 2.12.0, Health Connect 1.1.0, `HttpURLConnection` + `org.json` (sem Ktor/OkHttp/Retrofit no app).
- **Testes:** JUnit 4, AssertJ, Robolectric, Roborazzi, Kotest Property, Compose UI Test, WorkManager testing.
- **Fit:** parser próprio em `core:domain` (FIT/TCX/GPX), sem writer.

### 6.2 Bibliotecas/serviços recomendados (a avaliar antes de adicionar)

| Necessidade | Opção | Observação |
|---|---|---|
| OAuth 2.0/OIDC nativo (PKCE, Custom Tabs) | **AppAuth-Android** (`net.openid:appauth` ou fork atual) | Padrão de mercado para fluxo de autorização em Android; evita WebView e facilita PKCE/refresh; verificar versão/manutenção atual antes de adicionar (o projeto exige justificar dependência). |
| Armazenamento de tokens | **Android Keystore + AES-GCM** com DataStore/SharedPreferences cifrado; alternativa Tink | Nunca token em texto claro/log/export. Evitar `EncryptedSharedPreferences` como escolha automática sem checar status de manutenção/depreciação do AndroidX Security. Preferir chave no Keystore e token cifrado localmente; em arquitetura com backend, avaliar guardar refresh token só no servidor e access token curto no aparelho. |
| HTTP/JSON | `HttpURLConnection` + `org.json` (padrão atual) ou Ktor/OkHttp | Só adicionar Ktor/OkHttp se o custo de código/erros/interceptors justificar; para 2–4 endpoints REST + MCP, `HttpURLConnection` pode bastar. Testes com `MockWebServer` (OkHttp) ou `com.sun.net.httpserver.HttpServer` (JDK) sem dependência de produção. |
| Fila/agendamento | **WorkManager** (já existe) | Trabalho único por entrega (`provider + data + hash`), constraint de rede, backoff exponencial, sem retry cego em operação ambígua; `HiltWorkerFactory` já configurado. |
| Persistência local | **Room** (já existe) + DataStore para preferências | Tabelas aditivas para conexões (metadados, nunca token em claro), entregas (hash, IDs externos, status, erro, timestamps). Entrar em export/delete/reset e migração sem `fallbackToDestructiveMigration`. |
| Health Connect | `androidx.health.connect:connect-client:1.1.0` (já existe) | `PlannedExerciseSessionRecord`, `PlannedExerciseBlock`, `PlannedExerciseStep`, `ExerciseCompletionGoal`, `ExercisePerformanceTarget` (FC, velocidade, cadência, potência, RPE; **sem PaceTarget** — converter para m/s); permissões `READ/WRITE_PLANNED_EXERCISE` e `READ_EXERCISE`; checar `FEATURE_PLANNED_EXERCISE` em runtime (API 35/U Ext 13); não pedir `READ_EXERCISE_ROUTES` no MVP. |
| Wear OS (se fizer app próprio) | `androidx.health:health-services-client:1.1.0` (ExerciseClient; estável em 23/09/2026), `com.google.android.gms:play-services-wearable:20.0.1` (Data Layer), Compose for Wear OS 1.7.2, `androidx.wear:wear-ongoing:1.1.1` (Ongoing Activity; Live Updates no Wear OS 7+), Horologist 0.7.15 (opcional) | Módulo `:wear` separado, mesmo `applicationId`/assinatura, `android.hardware.type.watch`, `standalone=false`, foreground service `health|location`, permissões de saúde/atividade/localização (Wear OS 6+/target 36: `health.READ_HEART_RATE` + `BODY_SENSORS` maxSdk 35; `READ_HEALTH_DATA_IN_BACKGROUND`); `minSdk` 30 ou 31 a decidir; testar em Galaxy Watch/Pixel Watch reais; um exercício ativo por vez; Health Connect só no telefone. |
| FIT workout | **Garmin FIT SDK oficial Java** (`com.garmin:fit`, Maven Central; `garmin/fit-java-sdk`; licença FIT Protocol própria) como referência/encoder, ou writer próprio em `core:domain` reutilizando CRC/tipos do parser | Formato: `file_id` tipo 5 (Workout) + `workout` + `workout_step`; repetição via `workout_step` com `duration_type=repeat_until_steps_cmplt` (não existe `workout_interval`); HR absoluto = bpm+100; potência = W+1000; distância em m; TCX não serve para workout no Garmin (Garmin usa FIT). Checar licença e ADR 0003 (parser próprio/sem SDK Garmin) antes de embarcar; SDK pode ficar só em testes/seu script se o writer próprio for preferível. |
| Garmin Connect IQ (alternativa) | `Connect IQ SDK 9.3.1` (Monkey C) + `com.garmin.connectiq:ciq-companion-app-sdk:2.4.0` (Android) | DataField com `DataField.setWorkout()` (API 5.2.0, permissão `ActivityControl`) no player nativo; Android envia treino via Garmin Connect Mobile; revisão na Connect IQ Store; modelos API 5.2+ (sem FR255/955); bug de mensageria Android 2026 a monitorar; unidades de alvo a validar. |
| COROS MCP (alternativa self-service) | Cliente MCP mínimo com `HttpURLConnection`/JSON-RPC ou SDK MCP Kotlin (se maduro) + OAuth DCR/PKCE | Para 4–6 ferramentas, cliente mínimo reduz dependência; validar `WWW-Authenticate`/well-known, DCR, PKCE S256, refresh 180 d, revogação e mudanças de ferramentas; usar só ferramentas de escrita e nunca pollar <1 h. |
| Intervals.icu (opcional) | REST via `HttpURLConnection`/JSON; API key do usuário (single-user) ou OAuth público+PKCE aprovado | `POST /api/v1/athlete/0/events/bulk?upsert=true` com `external_id`, `start_date_local`, `type=Run`, `description` nativa e/ou `file_contents_base64` (FIT); respeitar API Terms (sem proxy/mirror, rate limits, atribuição Garmin, dados Strava excluídos); chave em Keystore. |
| Testes de contrato | `HttpServer`/MockWebServer + fixtures JSON sanitizadas; Robolectric; WorkManager TestDriver; fake OAuth/MCP server | Golden JSON por provedor; testes de capability (RPE, zonas, repeat aninhado, passos), idempotência, atualização/remoção, erros 401/403/412/429/5xx/timeout e “resposta perdida”; testes de migração/repositório/reset. |

### 6.3 O que **não** usar como base de produto

- **Endpoints privados/login por senha** do Garmin Connect (bibliotecas `garminconnect`, `garth`, `garminconnect-js`, MCPs comunitários), da Zepp (web login reverso/“Advanced data”), do Polar Flow web API (não oficial) ou do Suunto mobile. Funcionam em projetos pessoais, mas: quebram sem aviso, exigem senha do usuário, não têm consentimento revogável, violam termos (Garmin ToS proíbe scraping/acesso não disponibilizado; developer agreement proíbe pedir credenciais do usuário final) e criam risco de segurança/legal/bloqueio de conta.
- **`client_secret` no APK/BuildConfig**: qualquer segredo de cliente OAuth de Garmin/Zepp/Suunto/Wahoo/agregador precisa ficar no servidor. Só COROS MCP, Wahoo e Intervals.icu aceitam cliente público com PKCE; ainda assim, o refresh token precisa de proteção no Keystore. Suunto e COROS Open API exigem Basic/secret no backend.
- **Health Connect como “sync de relógio”**: não rodar no relógio, não há consumidor nativo documentado; não prometer o que a plataforma não garante. Não pedir `WRITE_PLANNED_EXERCISE` sem consumidor real.
- **Agregador como única estratégia**: dependência de preço/termos/continuidade e processamento adicional de dados; útil como opção, não como fundação. TrainingPeaks está fechado a novos parceiros; Final Surge não tem API pública; Intervals.icu exige conta/termos e não cobre Polar; Terra/Stridee custam e não cobrem tudo.
- **App Wear OS sem resolver a origem dos dados no relógio:** o Data Layer pode usar nuvem do Google quando Bluetooth não está disponível (sem opção documentada de forçar só Bluetooth); se “nunca sair do dispositivo” for requisito absoluto, isso precisa de decisão/ADR (ex.: sync local por Wi‑Fi ou entrada manual no relógio).
- **Usar `BODY_SENSORS` sozinho em Wear OS 6+:** para HR é necessário `health.READ_HEART_RATE` no target 36+ (e `BODY_SENSORS` com maxSdk 35 para versões antigas).

---

## 7. Arquitetura proposta para o MeuCoach

### 7.1 Princípios

1. **Motor determinístico é a única autoridade.** O relógio recebe uma projeção da `DailyPrescription` (ou de sessões futuras do `WeeklyPlan` apenas se o produto decidir); nenhum dado do relógio altera carga/pace/plano.
2. **Opt-in e mínimo privilégio.** Integração desligada por padrão; cada provedor tem consentimento próprio com texto do que sai (título, esporte, data, passos, durações e alvos; sem GPS, peso, idade, HRV, sono, check-in, rationale com números pessoais, IDs internos ou regras). Escopo mínimo (ex.: Garmin só Workout Import; evitar Health/Activity se não houver leitura de volta na fase).
3. **Local-first preservado.** O app continua funcionando 100% sem conta/rede/relógio. O ledger de entregas e conexões é local; export/delete/reset cobrem conexões, metadados e tokens (tokens nunca saem no export). Se houver backend, ele é opcional e só participa do OAuth/entrega; o núcleo local não depende dele.
4. **Sem perda silenciosa.** Cada adaptador declara `ProviderCapabilities`; se um treino tem RPE/zona/repetição aninhada que o provedor não representa, retorna `Unsupported(reason)` ou um mapeamento declarado e visível (ex.: “RPE vai como observação”), nunca converte para outro alvo em silêncio. Validação por esporte/alvo antes de chamar a API (lição do Garmin HR target aceito como passo aberto).
5. **Idempotência e reconciliação.** IDs externos (template + schedule no Garmin; `idInPlan`/agenda na COROS; janela semanal na Zepp; `externalId` no guide Suunto) ficam no ledger. Retry só quando a operação é segura; após timeout/5xx ambíguo, reconciliar antes de repetir (evitar duplicar treino na biblioteca/calendário). Hash de conteúdo inclui data, prescrição/`inputsHash`, `engineVersion`, estrutura e alvos resolvidos.
6. **Honestidade de status.** “Aceito na nuvem” ≠ “no relógio”. UI mostra estados como `Conectado`, `Enviado ao Garmin Connect (sincronize o app para baixar no relógio)`, `Pendente`, `Não suportado neste relógio`, `Falhou` com ação; quando o provedor não avisa exclusão manual, o status é o último push conhecido, não uma garantia.
7. **Um dia por vez como padrão.** Como o check-in pode rebaixar/encurtar o treino, o MVP deve enviar **o treino de hoje confirmado** (após check-in/confirmação). Se o produto quiser janelas futuras (7/14 dias, como Runna), deve tratar como **previsão** e atualizar/remover quando a prescrição diária mudar; a Zepp exige janela de 7 dias inteira, então o adaptador precisa de um `DeliveryWindow` que monte o plano futuro a partir do `WeeklyPlan` e o reenvie por inteiro a cada mudança.

### 7.2 Camadas e fluxo

```mermaid
flowchart TB
    DP[DailyPrescription<br/>autoridade do dia] --> PROJ[WorkoutDeliveryProjector<br/>core:domain puro]
    WP[WeeklyPlan / PlannedSession<br/>opcional: janela futura] --> PROJ
    CTX[Contexto da tela Hoje<br/>ex.: esteira] --> PROJ
    PROJ --> DW[DeliverableWorkout<br/>passos/repetições/alvos/hash]
    DW --> CAP{Capability negotiation<br/>por provedor}
    CAP -->|suportado| QUEUE[DeliveryQueue / WorkManager]
    CAP -->|não suportado| UIUNSUP[UI: não suportado / observação]
    QUEUE --> PORT[WorkoutDeliveryPort]
    PORT --> GARM[GarminTrainingAdapter]
    PORT --> CIQ[GarminConnectIqAdapter<br/>DataField setWorkout]
    PORT --> COROS[CorosMcpAdapter / CorosPartnerAdapter]
    PORT --> ZEPP[ZeppWorkoutAdapter]
    PORT --> SUN[SuuntoGuidesAdapter]
    PORT --> WAHOO[WahooCloudAdapter]
    PORT --> INTV[IntervalsIcuAdapter<br/>opcional]
    PORT --> HC[HealthConnectExerciseReader<br/>+ PlannedExercise opcional]
    PORT --> WEAR[WearOsCompanionAdapter]
    PORT --> FIT[FitWorkoutExporter<br/>local/FIT SDK]
    GARM --> LEDGER[(DeliveryLedger Room)]
    CIQ --> LEDGER
    COROS --> LEDGER
    ZEPP --> LEDGER
    SUN --> LEDGER
    WAHOO --> LEDGER
    INTV --> LEDGER
    HC --> LEDGER
    LEDGER --> UI[Hoje / Dados e serviços]
    AUTH[OAuthConnectionStore<br/>Keystore + DataStore] --> GARM & CIQ & COROS & ZEPP & SUN & WAHOO & INTV
    BFF[Device Sync Gateway opcional<br/>segredos/refresh/webhooks] --> GARM & ZEPP & SUN & WAHOO
```

### 7.3 Modelo canônico no domínio (sugestão)

Novo pacote puro em `core:domain` (sem Android/Room/rede):

- `DeliverableWorkout(schemaVersion, sourceDate, sourcePrescriptionId?, sourceHash, engineVersion, title, sport, steps, totalDurationSec, notes?)`
  - `sport`: `RUNNING`, `TREADMILL_RUNNING`, `WALKING` (ou enum próprio mapeado por adaptador; não vazar enum de fabricante no domínio).
  - `steps`: `Warmup`, `Work`, `Recovery`, `Rest`, `Cooldown`, `Repeat(count, steps)`; cada passo com `duration: Time(sec) | Distance(m) | Open` (mesmo que o modelo atual só produza `Time`, deixar o tipo pronto para o futuro) e `target: PaceRange(fastSecPerKm, slowSecPerKm) | HeartRateRange(minBpm, maxBpm) | HeartRateZone(zone) | Rpe(value) | CadenceRange? | None` + `label/notes`.
  - `DeliveryWindow`: `SingleDate` (Garmin/COROS/Suunto/Wahoo/Connect IQ) ou `RollingDays(7)` (Zepp) — o adaptador declara o que precisa; o orquestrador monta o lote. Para Suunto/Guides e Connect IQ, o “window” é uma lista de treinos/guias com data; para Health Connect, é uma sessão com `start/end`.
- `WorkoutDeliveryProjector` (puro, determinístico):
  - valida `DailyPrescription` (`REST` → não entregar/remover; `prescribedDurationMin == null` → não entregar);
  - **caso `structure == null` (maioria de EASY/LONG/NO_PLAN e qualidade rebaixada):** sintetiza um passo contínuo de `prescribedDurationMin * 60` com `target` derivado de `DailyPrescription.targets` (pace/FC/RPE conforme `primary`; se dados ausentes, sem alvo objetivo — não inventar); para `EASY`/`LONG` com `structure != null` (ex.: strides/intro fartlek), usa a estrutura e mantém o alvo fácil da sessão para aquecimento/volta à calma/recuperação, e o alvo do bloco (`RPE 8`/`7`) como `Rpe` ou observação;
  - resolve alvo por bloco: para o(s) bloco(s) principal(is) de qualidade, usa `DailyPrescription.targets` (já ajustado por calor) conforme `TargetKind`/`block.target`; para `RACE_PACE`, prefere `targets.pace` (faixa) ao rótulo textual do bloco; para `STRIDES`/`FARTLEK`/`HILLS`, `block.target` é RPE (`"RPE 8"`/`"RPE 7"`/faixa `"RPE 2-3"`) — parsear para `Rpe`/faixa ou texto; aquecimento/volta à calma em sessão de qualidade **não têm alvo próprio persistido**: decidir em ADR/domínio entre (a) sem alvo objetivo (só texto) ou (b) derivar E/Z2 do perfil via `PaceZoneCalculator`/`HeartRateZoneCalculator` (nunca aplicar o alvo forte);
  - expande `WorkoutBlock` em `Repeat(repetitions, [Work(workSec, alvo), Recovery(recoverySec, fácil)])` quando `repetitions != null`; recuperação após a última repetição é preservada (coerente com `plannedSeconds`); se `recoveryKind == WALK`, o passo de recuperação é caminhada;
  - adiciona aquecimento/volta à calma e o tempo restante (`totalMin - plannedMinutes`) como passo fácil final, como `steps()`/`timedSteps()`;
  - carrega `qualityKind` via `PlannedSession` (quando `plannedSessionId` existir) apenas como contexto de projeção; não persistir no relógio;
  - gera `contentHash` estável (ex.: SHA-256 de uma serialização canônica) para idempotência.
- `ProviderCapabilities` (domínio ou app): esporte suportado, alvos suportados (pace/FC/faixa/zona/RPE/cadência), repetições (nível único? aninhado?), duração (tempo/distância/aberto), limite de passos (Garmin ≤50 por segurança; Suunto 1000/100; COROS/Zepp conforme API), janela de agendamento (Garmin/COROS/Connect IQ por data; Zepp janela 7 dias indivisível; Wahoo até +6 dias; Suunto guia sem calendário), update/delete, comportamento de “iniciar pelo agendado”, limitações conhecidas (ex.: RPE não nativo em Garmin/COROS/Suunto/Polar/Zepp; Suunto Run sem guide; Suunto treadmill sem pace; Wahoo só primeiro alvo no ELEMNT; Connect IQ setWorkout só TIME/DISTANCE e unidades a validar).
- `WorkoutDeliveryPort`:
  - `capabilities(provider): ProviderCapabilities`
  - `connect/disconnect` (fora do domínio, no app/data)
  - `push(workout, window, mode=CREATE|UPDATE|REPLACE): DeliveryResult`
  - `remove(externalRefs): DeliveryResult`
  - `status` não é polling contínuo; quando existir, é leitura sob demanda.

### 7.4 Ledger local e fila

- **Room (migração aditiva; próxima versão livre após a v35 atual, sem `fallbackToDestructiveMigration`):** `watch_connections` (provider, account label, scopes, connectedAt, status, lastError, tokenRef; **sem token em claro**), `workout_deliveries` (id, provider, date, contentHash, externalTemplateId, externalScheduleId, externalWorkoutId, externalRefsJson?, status, lastAttemptAt, lastErrorClass, pushedAt, removedAt, appVersion/engineVersion), `delivery_attempts` opcional (metadados estruturais; sem payload). Índice único `(provider, date, contentHash)` ou `(provider, date)` conforme política; guardar IDs separados para Garmin (template `workoutId` + `scheduleId`), COROS (`idInPlan`/workoutId), Zepp (`workoutId`), Suunto (`externalId`/guide id), Connect IQ (hash do treino enviado). O `DailyPrescription` pode ter `id` UuidV7 novo a cada versão; usar `plannedSessionId`/data + `inputsHash` + `engineVersion` + hash do payload para correlacionar, não o `id` sozinho.
- **Tokens:** nunca em Room/export/log. `ConnectionStore` em DataStore/SharedPreferences cifrado com chave Android Keystore ou, se houver BFF, refresh token só no servidor com referência opaca local. `disconnect` revoga token no provedor quando houver endpoint e apaga referências locais; `reset` idem. Incluir explicitamente o novo store/worker em `DataResetCoordinator` (hoje os stores novos do Coach Livre nem sempre são limpos; não repetir o padrão) e no export/delete.
- **WorkManager:** trabalho único `delivery-<provider>-<date>` com `ExistingWorkPolicy.REPLACE` para atualização; `NetworkType.CONNECTED` para nuvem; backoff exponencial com limite; para 401 → renovar token ou pedir reconexão sem loop; 403/412 de permissão → `NotPermitted` e UI de reconexão (Garmin Workout Import); 429 → `Retry-After`/backoff (Garmin Starter 200/dia/usuário; COROS 1.000/min; Wahoo 200/5 min produção); 5xx/timeout → marcar `unknown` e reconciliar antes de reenviar; **não repetir upload ambíguo automaticamente** (Garmin não lista workouts e não confirma sync; COROS pode duplicar; Zepp reenvia janela inteira); capturar `DataEpochStore` antes e rechecar antes de gravar; `DataWriteMutex` se concorrer com reset/check-in.
- **Ciclo de vida:** ao mudar `DailyPrescription` (novo `inputsHash`), se havia entrega para a data, agendar `UPDATE`/`REPLACE` (ou remover+recriar segundo capacidade); se virou `REST`, remover o treino previamente enviado (se suportado) e informar; ao concluir a sessão no app (manual ou por atividade importada), remover/atualizar a entrega pendente; ao trocar de dia/fuso, usar `TimeProvider`/`ProfileTimeProvider` e não o fuso do celular; no Garmin, atualizar data = `PUT /schedule/{id}` e estrutura = `PUT /workout/{id}`, excluir schedule e workout separadamente; na Zepp, qualquer mudança reenvia a janela de 7 dias inteira; na COROS MCP não há mover/remover (só app COROS; Partner API remove hoje/futuro não executado); em Suunto, `PUT` do guide ou novo `externalId` (duplicado dá 409); no Connect IQ, reenviar snapshot ao relógio e sobrescrever o último treino em cache.
- **Export/delete/reset:** export inclui conexões (provedor, conta mascarada, status) e entregas (metadados/hash/IDs; nunca tokens); “apagar tudo” limpa tabelas e preferências, revoga quando possível e remove agendamentos suportados; documentar que cópia no provedor é regida pelos termos dele (retenção desconhecida). Se houver `PlannedExerciseSessionRecord` no Health Connect, o reset deve decidir se apaga os records escritos pelo app (hoje o reset não toca Health Connect) — nova decisão de privacidade.

### 7.5 Backend: onde ele é inevitável

| Provedor | Pode ser app-direct (cliente público)? | Precisa backend? | Observação |
|---|---|---|---|
| COROS MCP | **Sim** (DCR + PKCE, cliente público) | Não para OAuth/push; sim se quiser webhooks/leitura em escala (Partner API) | Ótimo piloto. Escopo amplo `mcp.tools`; aplicação deve restringir ferramentas; sem webhooks até 2027 e sem mover/remover treino. |
| Garmin Training API | Não (cliente confidencial/portal; server-to-server) | **Sim** (troca/refresh com `client_secret`, OAuth callback HTTPS; webhooks de atividade se quiser leitura) | Gateway mínimo; pode ser um serviço novo ou extensão do `infra/coach-proxy` somente após ADR/inventário, com rotas/segredos separados e logs sem payload. |
| Garmin Connect IQ DataField | N/A (app Connect IQ + Mobile SDK) | **Não** (revisão na Connect IQ Store; mensageria via Garmin Connect Mobile) | Alternativa sem backend/parceiro; requer app Monkey C, cobertura de modelos API 5.2+ e atenção a bug de mensageria Android 2026. |
| Zepp Workout API | Não (Client ID/Secret; callback HTTPS) | **Sim** | Verificação empresarial; guardar segredo no servidor; access token 1 h + refresh. |
| Suunto Guides | Não (OAuth Basic + subscription key) | **Sim** | Partner Program; API de guias/atividades; JWT 24 h. |
| Wahoo Cloud API | Sim (PKCE/cliente público suportado) | Depende da aprovação de app/API key; provavelmente backend para segredo/chave | Sandbox/produção separados; access 2 h; 10 tokens/usuário; validar com o portal. |
| Intervals.icu | Sim para API key pessoal (single-user); OAuth público+PKCE para app multiusuário (requer aprovação) | Depende: API key pode ficar no Keystore do usuário; OAuth de app precisa de backend/registro | Ótimo atalho para usuário avançado/single-user; termos de API e consentimento explícito. |
| Health Connect | N/A | Não | Local no aparelho; leitura de `ExerciseSessionRecord`; escrita de plano só com consumidor. |
| Wear OS app próprio | N/A | Não | Comunicação celular↔relógio (Data Layer; pode usar nuvem do Google se Bluetooth cair) ou rede; sem backend obrigatório. |
| Stridee / Terra | N/A (API key/contrato) | Sim (chave/segredo; Terra é B2B) | Depende do contrato do agregador; custo recorrente. |

**Desenho do gateway (se necessário):** endpoint `/oauth/{provider}/start` e `/callback` (HTTPS, App Link de retorno para o app), troca de código, armazenamento cifrado do refresh token (ou devolução de access token curto), renovação, revogação, webhooks de atividade (se fase 2), logs apenas estruturais (`provider`, `event`, `status`, latência, contagem; nunca payload/token). O app continua local-first; o gateway só existe para quem optou por conectar um relógio. Requer ADR, revisão de privacidade e provavelmente um item próprio no plano da Fase 2; **não** misturar com o proxy DeepSeek sem decisão explícita.

### 7.6 UI/UX sugerida (respeitando o design system)

- **Hoje:** ação secundária/terciária “Enviar para o relógio” no card do treino ou no sheet de execução (não competir com a CTA primária “Iniciar” em lima). Quando conectado e já enviado, mostrar chip/linha discreta “No Garmin Connect · sincronize o app para baixar no relógio” com ação “Atualizar”/“Remover”. Quando não suportado: explicar o motivo no sheet (ex.: “Seu relógio não aceita alvo por esforço (RPE); o passo aparece como observação”).
- **Dados e serviços → “Relógios e dispositivos”:** lista de provedores com ícone/nome, estado (conectado/desconectado/erro), botão “Conectar”, consentimento em diálogo com o que será enviado e link para privacidade do provedor; “Desconectar” com opção de remover treinos agendados (quando suportado); “Enviar automaticamente treino de hoje ao conectar” opt-in.
- **Estados:** desligado (padrão), carregando, conectado sem treino, enviando, aceito na nuvem (sync pendente), sincronizado (quando observável), não suportado, permissão negada (reconectar com Workout Import), erro transitório (tentar de novo), removido. Dark/light, 200%, TalkBack, alvos 48 dp, `liveRegion`, texto honesto (nunca “sincronizado no relógio” quando só a nuvem aceitou).
- **Privacidade no diálogo:** dizer explicitamente “Enviaremos o título, a data, os passos e os alvos deste treino para a Garmin/COROS/Zepp/Suunto/Wahoo. Não enviamos GPS, peso, sono, HRV, check-in nem seu histórico. A retenção no provedor segue a política dele.” Revogar remove o acesso no app; remover treinos agendados conforme suporte.

### 7.7 Superfície de código estimada (para a fatia futura)

- **`core:domain` (puro, sem Android):** novo pacote `delivery` com `DeliverableWorkout`, `DeliveryStep`/`Repeat`, `DeliveryTarget`, `ProviderCapabilities`, `DeliveryWindow`, `DeliveryIntent/Result`, `WorkoutDeliveryProjector`, hash canônico e testes; eventual `FitWorkoutEncoder` se o writer ficar em domínio (reutilizando CRC/tipos existentes do parser ou não).
- **`core:data`:** entidades/DAO/migração aditiva do ledger e conexões, repositórios, store cifrado de tokens (Keystore), leitura de `ExerciseSessionRecord` no Health Connect (estender `HealthConnectDailySource` ou novo adapter de exercício), export/redação/reset no `UserDataRepository`/`DataResetCoordinator`; se o writer FIT ficar aqui, usar `org.json`/bytes sem Android no domínio. `WorkoutStructureJson`/`PrescriptionJson` são `internal` hoje — o projector deve depender do modelo de domínio, não desses codecs.
- **`:app`:** `WorkoutDeliveryWorker`/`Scheduler` (`@HiltWorker`, tags incluídas em `DataResetCoordinator.cancelWork()`), casos de uso/coordinator no padrão `WorkoutReminderSync`/`HealthSyncCoordinator`, UI em `ui/data/watch` (ou similar) + rota em `MeuCoachApp.kt`, ação no `NextWorkoutCard`/`TodayScreen`/`SessionBriefingSheet` (sem competir com “Iniciar”), DI em `WorkManagerModule`/`DataModule`/novo `DeliveryModule`, consentimento versionado no padrão `CoachLivreCloudConsentStore`; `AndroidManifest` para `READ_EXERCISE` (e permissões só se `WRITE_PLANNED_EXERCISE` for aprovado).
- **`infra`:** se houver backend, novo serviço/rotas em ADR separada (OAuth callback/refresh, webhooks, logs estruturais sem payload); **não** acoplar ao `infra/coach-proxy` DeepSeek-only sem inventário/decisão. Integrações app-direct (COROS MCP, Connect IQ, Intervals API key) não precisam de infra.
- **Módulo `:wear` (fase 2):** novo `com.android.application` com mesmo `applicationId`/assinatura, `android.hardware.type.watch`, Data Layer, `ExerciseClient`, foreground service, UI Compose Wear; `settings.gradle.kts` e pipeline de build/CI próprios.
- **Testes:** domínio puro (`WorkoutDeliveryProjectorTest`, capability/limites, hash determinístico, cobertura Kover ≥85%), adapters com fake HTTP/MCP/OAuth e fixtures sanitizadas, migração/repositório/reset, WorkManager/worker, UI states/dark-light/200%/TalkBack/Roborazzi; nenhum dado real de conta em CI.

---

## 8. Plano recomendado em fases

> Estimativas grosseiras para um desenvolvedor + agente, sem contar o tempo de aprovação de parceiros (que corre em paralelo). Ajustar após decisão de produto.

### Fase 0 — Fundação + saída local (2–3 semanas)

- ADR: “Entrega de treino a vestíveis” (porta de saída, modelo canônico, opt-in/privacidade, fonte de verdade, que provedores entram no MVP, se haverá gateway, política para `structure == null`, alvos de aquecimento/volta à calma, RPE e janelas futuras).
- Implementar em `core:domain` puro: `DeliverableWorkout`, `WorkoutDeliveryProjector`, `ProviderCapabilities`, resolução de alvos por bloco, hash canônico, testes de todos os tipos de estrutura (EASY/LONG com `structure == null`, QUALITY/FARTLEK/INTERVALS/STRIDES/RACE_PACE/Start/WALK/lowImpact/REST) e de incompatibilidades (RPE, sem calibração, repetição vs. capacidade, calor).
- Testes de projeção: passo contínuo sintetizado quando `structure == null`, aquecimento/volta à calma, recuperação após última repetição, tempo restante, alvos por `TargetKind`, nada de `timedSteps()` achatando intervalos.
- **Exportação local FIT/JSON** (SAF `CreateDocument`/FileProvider + `ACTION_SEND`, como o export JSON/Story já fazem): encoder FIT workout (writer próprio em `core:domain`/`:core:data` reutilizando CRC/tipos, ou Garmin FIT SDK oficial se a licença/ADR 0003 permitirem) + testes de CRC/header/round-trip; tela “Exportar treino” separada de “Exportar backup” com instruções (Garmin USB `NewFiles`, Intervals.icu). Sem rede, sem segredo, sem permissão nova; serve de fallback e vetor de teste para os adaptadores.
- Especificar UX/copy/consentimento e tabela de capability matrix (com base na seção 4).

### Fase 1 — MVP de entrega (4–6 semanas de engenharia + aprovações em paralelo)

1. **Ledger + conexões + WorkManager + UI** (2–3 semanas): tabelas/DataStore, máquina de estados, tela “Relógios e dispositivos”, ação no Hoje, consentimento, export/delete/reset, testes e goldens. Incluir o novo worker/store em `DataResetCoordinator`.
2. **COROS via MCP** (1–3 semanas): OAuth DCR/PKCE (cliente público), cliente MCP mínimo, ferramentas `createScheduledWorkout`/`updateScheduledWorkout`/`queryTrainingSchedule` (ou `createSingleWorkout`+`scheduleWorkout`), obter `course` via `tools/list`, mapear passos/repetições/alvos suportados (sem RPE nativo), idempotência, data +90 dias, ausência de remoção no MCP. Piloto com usuário 0/um dispositivo COROS se disponível. **Ressalva:** escopo `mcp.tools` amplo; usar só ferramentas de escrita; documentar que a COROS pode mudar o MCP; plano B = Partner API.
3. **Health Connect — leitura primeiro** (1–2 semanas): ler `ExerciseSessionRecord` para importar corridas concluídas (permissão `READ_EXERCISE`, `dataOrigin`/`device`, sem rotas no MVP, 30 dias iniciais, ChangeLogs/sync ao abrir, integração ao pipeline de import/dedup existente). **Escrita de `PlannedExerciseSessionRecord` só se houver consumidor real**; não prometer “relógio”. Não pedir `WRITE_PLANNED_EXERCISE` no MVP sem isso.
4. **Solicitar em paralelo (gargalo de calendário):** Garmin Connect Developer Program **Starter** (marcar só Training API; exige empresa/site/privacidade) e Zepp Open Platform (verificação empresarial + Workout API). Se não houver empresa/CNPJ, resolver antes ou escolher rota sem parceiro para Garmin (Connect IQ DataField). Solicitar Suunto Partner Program só se a marca entrar no escopo.
5. **Garmin — escolher UMA rota principal no MVP:**
   - **5a. Training API Starter** (2–4 semanas após acesso + gateway): gateway OAuth/refresh, `WORKOUT_IMPORT` check, create workout + schedule, update/delete, PACE em m/s, FC em faixa/zona, ≤50 passos, RPE em descrição, tratamento de 429/200 por dia/usuário, persistir template+schedule IDs, nunca repetir POST incerto. Melhor cobertura/UX; exige backend e aprovação.
   - **5b. Connect IQ DataField `setWorkout()`** (3–6 semanas): app Monkey C + `ciq-companion-app-sdk` no Android, envio do próximo treino (ou janela) via Garmin Connect Mobile, cache no relógio, `ActivityControl`; sem backend/parceiro, cobre modelos API 5.2+ (não FR255/955), sujeito a revisão da Store e ao bug de mensageria Android 2026; validar unidades em relógio real. Fallback FIT/USB para modelos não suportados.
6. **Zepp Workout API** (1–2 semanas após credenciais): adaptador com janela de 7 dias inteira, reenvio completo a cada mudança, clear no opt-out/revogação; V2, 4 esportes, valores absolutos, sem GET; testar no Amazfit Balance do usuário 0 antes de prometer (suporte a modelos varia).
7. **Opcional avançado (1 semana): Intervals.icu** com API key do usuário (Keystore), criando evento `WORKOUT` com `external_id` e FIT em base64; cobre Garmin/COROS/Suunto/Wahoo/Amazfit/Huawei/Zwift na conta de quem já usa Intervals; consentimento explícito, termos de API e aviso de que os dados saem do aparelho. Não é UX de massa nem substitui as integrações diretas.

**Critérios de saída da Fase 1:** usuário conecta COROS (e depois Garmin/Zepp, conforme rota), envia o treino de hoje (inclusive EASY/LONG com `structure == null`), vê status honesto, muda o check-in e o treino é atualizado/removido, conclui no relógio (quando houver leitura/importação) e o app vincula a atividade; consentimento/export/delete/reset cobrem tudo; nenhum token/secret em APK/log/export; testes verdes; documentação/privacidade atualizadas.

### Fase 2 — Expansão (depois de validar com uso real)

- **Zepp Workout API** se não entrou na Fase 1 (1–2 semanas após credenciais): mesma janela de 7 dias; validar modelo/alvos; atenção ao `workoutId` único, esportes não suportados (descarte silencioso) e ausência de GET.
- **Leitura de volta:** Garmin Activity API (webhooks no gateway; Starter push only), COROS `querySportRecords`/detalhes (MCP ou Partner), Zepp webhooks/Activity API, Health Connect; importar como atividade via pipeline existente e propor vínculo (nunca automático sem regra), com dedup. Lembrete Runna: só vincula automaticamente se o usuário iniciar o treino agendado no relógio.
- **Suunto** (guias, 2–4 semanas + ≥2 semanas de partner) e **Wahoo** (Cloud API, 2–3 semanas; só se incluir ELEMNT/bike/app Wahoo) somente se houver demanda/parceiro; reutilizar capability matrix/ledger.
- **Wear OS companion app** (8–12 semanas de dev + 2–4 semanas de campo/revisão; MVP robusto ~2–4 meses): módulo `:wear` mesmo app id/assinatura, Data Layer, `ExerciseClient`, foreground service `health|location`, Ongoing Activity/Live Updates, tela de passos/alvos, vibração, AOD, resultado via telefone para Health Connect; Play Store (Wear OS) e Health apps declaration; testar em Galaxy Watch/Pixel Watch. Fazer só se o público Android/Wear OS justificar o esforço; decidir a questão do Data Layer poder usar nuvem do Google.
- **Janelas futuras** (7/14 dias) opcional: gerar a partir do `WeeklyPlan` como previsão, com aviso “sujeito ao check-in” e atualização/remoção; na Zepp é obrigatório montar janela de 7 dias; em Garmin/COROS dá para enviar só o dia atual no MVP (mais seguro) e evoluir.

### Fase 3 — Além do MVP

- Apple Watch (exigiria app iOS + HealthKit/WorkoutKit) ou via agregador com app iOS — decisão de negócio, fora do MeuCoach Android.
- Polar: não integrar diretamente; no máximo tutorial de Flow/TrainingPeaks (API do TP fechada a novos parceiros).
- Huawei: só via agregador (Terra/Intervals) ou parceria de alto custo; não priorizar.
- Avaliar Stridee/Terra se o custo de approvals/backends travar o roadmap; lembrar cobertura parcial (Stridee sem Zepp/Polar/Wear OS; Terra cobre mais, mais caro).
- Áudio/avisos: depender do relógio; não prometer áudio próprio no MVP (Garmin/COROS/Zepp/Suunto têm alertas nativos; áudio varia por modelo/firmware).

---

## 9. Riscos e mitigação

| Risco | Impacto | Mitigação |
|---|---|---|
| Aprovação negada/atrasada ou elegibilidade de empresa (Garmin Starter, Zepp empresa, Suunto/Wahoo) | Roadmap trava | Aplicar cedo; confirmar elegibilidade de pessoa física/MEI; começar por COROS MCP + Health Connect (leitura) + export FIT; para Garmin sem aprovação, avaliar Connect IQ DataField; avaliar agregador; não prometer marca antes de aprovação |
| Garmin Training API sem sandbox/lista de workouts/sync status; POST incerto | Duplicação/treino fantasma | Persistir IDs imediatamente; nunca repetir criação incerta; reconciliar schedules por data; UI honesta; manter ≤50 passos; RPE em descrição |
| Connect IQ: bug de mensageria Android (Garmin Connect 5.27.3–5.31.1, 2026) e fragmentação de modelos/unidades | Treino não chega ou chega errado | Enviar treino com antecedência, cache no relógio, testar versão atual do Garmin Connect, validar unidades em relógio real, lista de modelos suportados e fallback FIT/USB; acompanhar bug reports |
| Data Layer do Wear OS pode rotear pela nuvem do Google | Privacidade/local-first | Decisão/ADR explícita; minimizar payload; se zero nuvem for requisito, sync local por Wi‑Fi/LAN ou entrada manual; não prometer “nunca sai do aparelho” sem verificar |
| Health Connect `PlannedExerciseSessionRecord` sem consumidor | Feature inútil/revisão de política | Ler `ExerciseSessionRecord` primeiro; só pedir `WRITE_PLANNED_EXERCISE` com consumidor real; nunca prometer entrega ao relógio |
| Unidades/limites divergentes (Garmin PACE m/s; Suunto cadência Hz; Zepp DISTANCE m/PACE_LAP m/s; COROS percentuais de limiar; Garmin 50 vs 100 passos; Suunto 1000/100; Wahoo repeat “depois da primeira”) | Erro de treino | Capability matrix + testes de conversão/golden por provedor; validar em aparelho/conta real; manter payload canônico em s/km, bpm, s, m; converter só no adaptador |
| Sem RPE nativo em Garmin/COROS/Suunto/Polar/Zepp | Treino sem alvo ou alvo inventado | Capability negotiation; RPE vai como descrição/alvo aberto; não converter para FC/pace sem regra/ADR explícita; UI avisa; calibrar para ter alvo objetivo |
| `client_secret`/tokens vazarem do APK | Segurança/legal grave | OAuth com backend/BFF ou PKCE público onde permitido; Keystore; sem segredo em BuildConfig/repo/logs; teste de regressão que procura segredo no APK/export |
| Escopo amplo do COROS MCP (`mcp.tools` lê e escreve) | Privacidade/confiança | Chamar somente ferramentas de escrita; consentimento explícito; migrar para Partner API quando possível; avaliar se o usuário aceita |
| MCP/API muda sem aviso | Quebra de integração | Capability/contract tests, feature flags, telemetria estrutural (sem payload), fallback desligar provedor, acompanhar changelog; COROS Partner para estabilidade |
| Mapeamento de alvos errado (zona do relógio ≠ zona do app; RPE sem suporte; HR aceito como aberto) | Treino executado errado | Preferir faixas absolutas (pace s/km, FC bpm) quando o provedor aceitar; validar por esporte; capability negotiation; nunca converter RPE em número inventado; mostrar observação |
| Estrutura não representável (repeat aninhado, distância, >limite de passos, 20 fases) | Perda de fidelidade | Validar na projeção; bloquear/`Unsupported` com motivo; manter estrutura atual simples (tempo, repetição de 1 nível); não achatar silenciosamente |
| Status “fantasma” (usuário apaga no app da marca, sync não chegou ao relógio) | Confusão | Copy honesta (“enviado ao Garmin Connect; sincronize o app”); botão reenviar/reconciliar; status é último push conhecido; não pollar calendários sem necessidade |
| Treino desatualizado após check-in/replan | Usuário treina versão errada | Enviar somente após confirmação; detectar mudança de `inputsHash`; atualizar/remover; se provedor não permitir update/delete, avisar e deixar remover manualmente; para janelas futuras, usar previsão explícita |
| Relógio não vincula atividade porque iniciou “livre” | Duplicidade/perda de vínculo | Instruir “inicie pelo treino agendado”; ao importar atividade, usar `SessionMatcher` e oferecer vínculo; não confiar em vínculo automático |
| Privacidade/retenção no provedor | Compliance | Consentimento versionado por provedor; minimização (sem health metrics/GPS/rationale); PRIVACY/Data Safety; retenção do provedor desconhecida; export/delete/reset locais; revisão legal antes de distribuir |
| Backend vira dependência do app | Quebra do local-first | Núcleo local independente; integração desligada por padrão; gateway só para OAuth/entrega; se gateway cair, app continua local e mostra erro do provedor |
| Custo de agregador/limites | Financeiro/produto | Começar direto nos 2–3 provedores prioritários; comparar custo Stridee vs. esforço; lembrar cobertura parcial |
| Bateria/uso em Wear OS | UX | Só entrar com app próprio bem testado; Health Services/foreground service correto; Ongoing Activity; medição em aparelhos reais |
| Testes dependentes de dispositivo/conta | Regressão | Fixtures JSON sanitizadas, fake server, fake clock, contas de teste/sandbox; testes de contrato; sem dados reais no CI |

---

## 10. Decisões abertas (precisam do usuário 0)

1. **Marcas prioritárias do MVP:** Garmin + COROS + Zepp (recomendado), ou começar só por COROS (rápido) / só Garmin (cobertura)? Lembrar que o usuário 0 usa Amazfit Balance e que a compatibilidade oficial de treinos de terceiros no Balance (vs. Balance 2/T-Rex 3) precisa ser validada.
2. **Backend:** aceitar um gateway mínimo de dispositivos (novo serviço/rota em ADR própria) ou manter 100% sem backend e limitar a COROS MCP + Connect IQ DataField + Health Connect (leitura) + export FIT/Intervals? Garmin/Zepp/Suunto exigem backend OAuth; Garmin sem backend só via Connect IQ DataField (3–6 semanas, cobertura parcial).
3. **Garmin:** Training API Starter (melhor UX/cobertura, exige empresa/backend/aprovação) ou Connect IQ DataField `setWorkout()` (sem backend/parceiro, 3–6 semanas, modelos API 5.2+, risco de bug de mensageria) — ou ambos (Training API como principal, DataField como fallback)?
4. **Janela de envio:** enviar só o treino de hoje confirmado (mais seguro e simples) ou próximos 7/14 dias como previsão (como Runna; obrigatório para a janela de 7 dias da Zepp)? Se futura, como atualizar/remover quando o check-in mudar? Para Garmin/COROS, enviar 2 semanas só faz sentido se houver atualização/remoção confiável.
5. **RPE sem calibração e aquecimento/volta à calma:** aceitar treino com passos sem alvo numérico e “RPE X” como observação (texto) ou bloquear até calibrar? Recomendação: permitir com aviso, nunca inventar pace/FC; decidir se aquecimento/volta à calma derivam E/Z2 do perfil ou ficam sem alvo.
6. **Auto-envio x explícito:** o usuário aperta “Enviar para o relógio” a cada treino ou ativa “enviar automaticamente o treino de hoje ao conectar”? Recomendação: explícito no MVP; automático como opt-in depois.
7. **Dados que podem sair:** confirmar que só vão título, data, passos, durações e alvos; rationale/regras/IDs internos ficam locais. (Recomendação forte: sim, mínimo.)
8. **Orçamento/agregador:** existe verba para Stridee (€39–€249+/mês), Terra (US$ 99/mês add-on + base) ou Intervals.icu (grátis para usuário/single-user)? Se sim, validar Garmin/COROS/Wahoo/Suunto/Apple rapidamente; mesmo assim Zepp/Wear OS precisam de caminho próprio.
9. **Empresa/CNPJ para parcerias:** Garmin Starter, Zepp Enterprise e Suunto Partner pedem organização/empresa (Garmin também site público/política); quem assina/representa? Sem isso, os caminhos oficiais de Garmin/Zepp/Suunto podem ser inviáveis no curto prazo; Garmin Connect IQ não exige empresa, mas exige app Monkey C e revisão.
10. **Wear OS app próprio:** investir 8–12 semanas de dev + campo (MVP robusto ~2–4 meses) em app de relógio ou deixar para depois de validar Garmin/COROS/Zepp? A integração via Health Connect não substitui.
11. **Leitura de volta:** faz parte do MVP ou fase 2? (Recomendação: fase 2 para APIs de marca; Health Connect `ExerciseSessionRecord` pode entrar já na Fase 1 por ser barato.)
12. **Health Connect:** confirmar que `PlannedExerciseSessionRecord` fica de fora até existir consumidor (recomendado) e que o reset não apaga Health Connect (ou decidir apagar records escritos pelo app).

---

## 11. O que não fazer

- Não usar login/senha do Garmin/Zepp/Polar/Suunto nem APIs privadas/reversas em produção.
- Não colocar `client_secret` de qualquer provedor no APK, `BuildConfig`, repo, log ou prompt.
- Não transformar o `infra/coach-proxy` (DeepSeek-only) em gateway de vestíveis sem ADR/fatia/inventário próprios.
- Não prometer “sincronizado no relógio” quando o provedor só aceitou na nuvem; nem “Health Connect = relógio”.
- Não enviar treino antes do check-in/confirmação quando o dia ainda pode ser rebaixado; não deixar treino antigo no relógio sem atualizar/remover.
- Não achatar repetições/intervalos em um bloco único (`timedSteps()`) para caber no provedor; não descartar alvo em silêncio.
- Não adicionar suporte a força/musculação/nutrição via relógio: o escopo do MeuCoach continua corrida; o Coach Livre é conversa, não prescrição. (Wahoo/Zepp têm RPE/força em outras APIs, mas não é escopo.)
- Não depender de um agregador como única via sem plano de saída e sem avaliar custo/privacidade.
- Não commitar fixtures/dados reais de contas de fabricante; usar contas de teste/sandbox e fixtures sanitizadas.
- Não usar Health Connect `PlannedExerciseSessionRecord` como argumento de venda de “treino no relógio”; não rodar Health Connect no Wear OS; não gravar `ExerciseSessionRecord` sem consentimento.
- Não ignorar os Termos de Uso/Developer Agreement: nada de scraping/login por senha, nada de compartilhar dados de usuário Garmin com terceiros não aprovados, nada de credenciais embutidas no app.
- Não tratar RPE como alvo nativo onde não existe; não converter aquecimento de qualidade para o pace forte; não aplicar `block.target` textual sem resolver o alvo real.

---

## 12. Fontes consultadas (acesso em 28/12/2026)

**Garmin**
- Garmin Connect Developer Program — Overview: <https://developer.garmin.com/gc-developer-program/overview/>
- Garmin Connect Developer Program — Training API: <https://developer.garmin.com/gc-developer-program/enterprise/training-api/>
- Garmin Connect Developer Program — FAQ: <https://developer.garmin.com/gc-developer-program/enterprise/program-faq/>
- Garmin Connect Personal API: <https://developer.garmin.com/gc-developer-program/personal/personal-api/>
- Garmin FIT SDK — Workout File: <https://developer.garmin.com/fit/articles/file-types/workout.html>
- Garmin FIT SDK — Encoding Workout Files: <https://developer.garmin.com/fit/cookbook/encoding-workout-files/>
- DC Rainmaker — Garmin Revamps and Opens Up Connect Developer API Program (21/10/2026): <https://www.dcrainmaker.com/2026/10/garmin-connect-api-revamps-connect-developer.html>
- Apps for Strava — Garmin’s personal API key (out/2026, atualizado 27/12/2026): <https://appsforstrava.com/blog/garmin-connect-developer-program-personal-api-key>
- Running Workout — Writing a training session to a Garmin watch via API (24/08/2026): <https://www.runningworkout.fr/api-garmin?lang=en>
- Praxys — Garmin workout delivery feasibility (02/08/2026): <https://github.com/praxys-run/praxys/blob/main/docs/studies/garmin-workout-delivery-feasibility.md>
- Garmin Forums — importar workout FIT no Connect: <https://forums.garmin.com/apps-software/mobile-apps-web/f/garmin-connect-web/389325/can-i-upload-custom-workouts-to-my-garmin-without-using-the-workout-creator-built-into-garmin-connect>
- Garmin Forums — resposta oficial “não é possível importar plano/treino no Connect”: <https://forums.garmin.com/apps-software/mobile-apps-web/f/garmin-connect-web/444188/plan-uploads>
- Garmin Support — enviar workouts: <https://support.garmin.com/en-US?faq=Oyqt6jUjOF8L1Rnuc9Sms8>
- Garmin Start Guide 2.0 (15/10/2026): <https://developerportal.garmin.com/sites/default/files/Garmin%20Developer%20Program_Start_Guide_2.0.pdf>
- Garmin Training API V2 2.0 (15/10/2026): <https://developerportal.garmin.com/sites/default/files/Training%20API%20V2%202.0.zip>
- Garmin Developer Portal — Connect Developer API: <https://developerportal.garmin.com/developer-programs/connect-developer-api>
- Garmin Starter access request form: <https://www.garmin.com/en-US/forms/StarterGarminConnectDeveloperAccess/>
- Garmin Connect IQ — Mobile SDK Android: <https://developer.garmin.com/connect-iq/core-topics/mobile-sdk-for-android/>
- Garmin Connect IQ — DataField API (`setWorkout`): <https://developer.garmin.com/connect-iq/api-docs/Toybox/WatchUi/DataField.html>
- Garmin Connect IQ — Activity Control: <https://developer.garmin.com/connect-iq/core-topics/activity-control/>
- Garmin Connect IQ — PersistedContent: <https://developer.garmin.com/connect-iq/core-topics/downloading-content/>
- Garmin FIT SDK Java: <https://github.com/garmin/fit-java-sdk>
- Garmin Forums — bug de mensageria Android GCM 5.27.3+: <https://forums.garmin.com/developer/connect-iq/i/bug-reports/gcm-5-27-3-android-accepts-communications-transmit-messages-from-watch-app-but-never-delivers-them-to-the-companion-app>
- Garmin Terms of Use: <https://www.garmin.com/en-US/legal/terms-of-use/>
- Workout Field (Connect IQ Store, exemplo real de DataField setWorkout): <https://apps.garmin.com/en-US/apps/49a36ced-50b0-4654-9455-0ca101b7aa1e>

**COROS**
- COROS Partner API Access (03/09/2026): <https://support.coros.com/hc/en-us/articles/53181766856724-Partner-API-Access>
- COROS Submit an API Application (04/09/2026): <https://support.coros.com/hc/en-us/articles/17085887816340-Submit-an-API-Application>
- COROS Build on COROS MCP (02/09/2026): <https://support.coros.com/hc/en-us/articles/53181619102996-Build-on-COROS-MCP>
- COROS Open API Reference V2.1.1 (30/11/2026): <https://github.com/coroslab/coros-open-api/blob/main/api-reference.md>
- COROS MCP — README: <https://github.com/coroslab/COROS-MCP>
- COROS MCP — Tool Guide: <https://github.com/coroslab/COROS-MCP/blob/main/docs/en/tools.md>
- COROS MCP — Developer Guide: <https://github.com/coroslab/COROS-MCP/blob/main/docs/en/developers.md>
- COROS Help — Syncing Runna Training Plans to COROS (17/12/2026): <https://support.coros.com/hc/en-us/articles/7909668497940-Syncing-Runna-Training-Plans-to-COROS>
- COROS Help — Structured Workouts on COROS Watches: <https://support.coros.com/hc/en-us/articles/360044426251-How-to-Follow-Structured-Workouts-on-COROS-Watches>
- COROS Help — Creating and Using Training Plans: <https://support.coros.com/hc/en-us/articles/360048955151-Creating-and-Using-Training-Plans>
- COROS Help — Create Custom Workouts: <https://support.coros.com/hc/en-us/articles/47285577958932-Create-Custom-Workouts-in-Your-COROS-App>
- COROS MCP changelog: <https://github.com/coroslab/COROS-MCP/blob/main/changelog/CHANGELOG.md>

**Zepp / Amazfit**
- Zepp Open Platform — Introduction: <https://devopen.zepp.com/docs/getting-started/introduction>
- Zepp Open Platform — Partner Onboarding: <https://devopen.zepp.com/docs/getting-started/partner-onboarding>
- Zepp Open Platform — Workout API: <https://devopen.zepp.com/docs/data-apis/workout-api>
- Zepp Open Platform — Workout V2 Schema: <https://devopen.zepp.com/docs/data-apis/workout-v2-schema>
- Zepp OS — Workout Extension Quick Start: <https://docs.zepp.com/docs/guides/workout-extension/quick-start>
- Zepp OS — Workout Extension Intro: <https://docs.zepp.com/docs/guides/workout-extension/intro>
- Runna — How to Use Your Amazfit Watch with Runna (05/11/2026): <https://support.runna.com/en/articles/13176839-how-to-use-your-amazfit-watch-with-runna>
- Zepp Health GitHub Discussion #494 (treinos estruturados via REST): <https://github.com/orgs/zepp-health/discussions/494>
- Zepp Health GitHub Discussion #596 (RunKing/Chronomax, acesso parceiro): <https://github.com/orgs/zepp-health/discussions/596>
- Zepp Open Platform — Authorization Flow: <https://devopen.zepp.com/docs/authentication/authorization-flow>
- Zepp Open Platform — Token Exchange/Refresh: <https://devopen.zepp.com/docs/authentication/token-exchange>
- Zepp OS — Device list/API_LEVEL: <https://docs.zepp.com/docs/reference/related-resources/device-list/>
- TrainingPeaks Help — Amazfit/Zepp Sync (via Terra): <https://help.trainingpeaks.com/hc/en-us/articles/36978259417101-Amazfit-Zepp-Sync>
- Final Surge — Amazfit x Final Surge Sync (03/08/2026): <https://blog.finalsurge.com/amazfit-x-final-surge-sync-is-here/>
- Intervals.icu Forum — Amazfit (Zepp) support: <https://forum.intervals.icu/t/amazfit-zepp-support-available/107652>
- ZeppBridge — official API facts/measurements (out/2026): <https://github.com/lingcang728/ZeppBridge/blob/main/docs/reference/official-api-facts.md>
- Good Coach — Exporting workouts to Amazfit (Zepp): <https://docs.goodcoach.app/integrations/exporting-to-zepp/>

**Suunto**
- Suunto API Zone — APIs: <https://apizone.suunto.com/apis>
- Suunto API Zone — SuuntoPlus: <https://apizone.suunto.com/suuntoplus>
- Suunto API Zone — SuuntoPlus Guide description: <https://apizone.suunto.com/suuntoplus-guide-description>
- Suunto API Zone — How to use SuuntoPlus Guides API: <https://apizone.suunto.com/how-to-use-suuntoplus-guides-api>
- Suunto API Zone — How to start / OAuth: <https://apizone.suunto.com/how-to-start>
- Suunto API Zone — Partner FAQ: <https://apizone.suunto.com/faq>
- Suunto API Zone — Workout Upload: <https://apizone.suunto.com/how-to-workout-upload>
- Suunto — SuuntoPlus compatible watches: <https://us.suunto.com/pages/suunto-plus>
- Suunto Support — Structured workouts with Suunto app: <https://www.suunto.com/Support/faq-articles/suunto-app/how-can-i-create-structured-workouts-with-suunto-app/>
- Suunto Support — What files can I import: <https://www.suunto.com/Support/faq-articles/suunto-app/what-files-can-i-import-to-the-suunto-app>
- Runna — How to Use Your Suunto Watch with Runna (07/09/2026): <https://support.runna.com/en/articles/8699553-how-to-use-your-suunto-watch-with-runna>
- Final Surge — Sync planned workouts to Suunto: <https://blog.finalsurge.com/sync-planned-structured-workouts-to-suunto/>
- Intervals.icu Forum — Upload workouts to Suunto: <https://forum.intervals.icu/t/upload-workouts-to-suunto-watches/9560>

**Polar**
- Polar AccessLink API v3: <https://polar.com/accesslink-api>
- Polar AccessLink Dynamic API v4: <https://www.polar.com/polar-api-v4>
- Polar — TrainingPeaks integration announcement (18/03/2025): <https://www.polar.com/en/media-room/polar-brings-automatic-trainingpeaks-training-plan-and-structured-workout-integration>
- TrainingPeaks Help — Polar Flow Sync: <https://help.trainingpeaks.com/hc/en-us/articles/221307448-Polar-Flow-Sync>
- Polar Support — Syncing TrainingPeaks targets to Polar Flow: <https://support.polar.com/en/support/how_can_i_automatically_sync_my_data_from_polar_flow_to_trainingpeaks>
- Polar Support — Create training target in Flow: <https://support.polar.com/en/support/how_do_i_create_a_training_target_in_polar_flow>
- Polar Support — Import route: <https://support.polar.com/en/how-to-import-route>
- Polar BLE SDK: <https://github.com/polarofficial/polar-ble-sdk>
- DC Rainmaker — Polar TrainingPeaks integration (18/03/2025): <https://www.dcrainmaker.com/2025/03/polars-trainingpeaks-structured-workout-integration-goes-live-heres-how-it-works.html>

**Wahoo**
- Wahoo Developer — Cloud API: <https://developers.wahooligan.com/cloud>
- Wahoo Cloud API docs: <https://cloud-api.wahooligan.com>
- Wahoo Cloud API — plan.json format: <https://cloud-api.wahooligan.com/docs/plan-json-format.pdf>
- Wahoo Support — Planned workouts in the Wahoo app (24/10/2026): <https://support.wahoofitness.com/hc/en-us/articles/20935304770322-Planned-workouts-in-the-Wahoo-app>
- Wahoo Support — Planned Workouts on ELEMNT RIVAL: <https://support.wahoofitness.com/hc/en-us/articles/360021974640-Planned-Workouts-on-ELEMNT-RIVAL>
- Wahoo Support — Product support status (RIVAL descontinuado): <https://support.wahoofitness.com/hc/en-us/articles/15262432192530-Wahoo-product-support-definitions-intervals-and-status>
- Wahoo Support — App partners: <https://support.wahoofitness.com/hc/en-us/articles/23022859474962-Wahoo-App-Partners>

**Android / Health Connect / Wear OS / Samsung**
- Android Developers — Training plans (Health Connect, 1.1.0): <https://developer.android.com/health-and-fitness/guides/health-connect/develop/training-plans>
- Android Developers — `PlannedExerciseSessionRecord`: <https://developer.android.com/reference/androidx/health/connect/client/records/PlannedExerciseSessionRecord>
- Android Developers — `ExercisePerformanceTarget`: <https://developer.android.com/reference/androidx/health/connect/client/records/ExercisePerformanceTarget>
- Android Developers — `ExerciseCompletionGoal`: <https://developer.android.com/reference/androidx/health/connect/client/records/ExerciseCompletionGoal>
- Android Developers — Health Services on Wear OS: <https://developer.android.com/health-and-fitness/health-services>
- Android Developers — Record an exercise with ExerciseClient: <https://developer.android.com/training/wearables/health-services/active>
- Android Health Samples — ExerciseSampleCompose: <https://github.com/android/health-samples/blob/main/health-services/ExerciseSampleCompose/README.md>
- Samsung Developer — Health Connect FAQ: <https://developer.samsung.com/health/health-connect-faq.html>
- Samsung Developer — Accessing Samsung Health Data through Health Connect (15/12/2026): <https://developer.samsung.com/health/blog/en/accessing-samsung-health-data-through-health-connect>
- Samsung Developer — Health Data SDK overview: <https://developer.samsung.com/health/data/overview.html>
- Samsung Developer — Write exercise data to Samsung Health (Data SDK): <https://developer.samsung.com/codelab/health/write-exercise-data.html>
- Samsung Developer — ExerciseSession API reference: <https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-exercise-session/index.html>
- Runsei — Health Connect (out/2026; relato de que planned sessions não viajam pelo Health Connect): <https://runsei.com/integrations/health-connect>
- Android Developers — Health Connect releases (1.1.0): <https://developer.android.com/jetpack/androidx/releases/health-connect>
- Android Developers — Feature availability (`FEATURE_PLANNED_EXERCISE`): <https://developer.android.com/health-and-fitness/health-connect/features/availability>
- Android Developers — Read data/ChangeLogs: <https://developer.android.com/health-and-fitness/health-connect/read-data>
- Android Developers — Publish/declare access (Health apps): <https://developer.android.com/health-and-fitness/health-connect/publish/declare-access>
- Play Console — Health apps declaration: <https://support.google.com/googleplay/android-developer/answer/14738291>
- Android Developers — Health Services releases (`health-services-client 1.1.0`): <https://developer.android.com/jetpack/androidx/releases/health>
- Android Developers — Wear OS Data Layer: <https://developer.android.com/training/wearables/data/overview>
- Android Developers — Wear OS ongoing activity: <https://developer.android.com/training/wearables/notifications/ongoing-activity>
- Android Developers — Wear OS Live Updates: <https://developer.android.com/training/wearables/notifications/live-updates>
- Android Developers — Wear OS permissions: <https://developer.android.com/training/wearables/apps/permissions>
- Android Developers — Package/distribute Wear OS (same app id/signing): <https://developer.android.com/training/wearables/packaging>
- Android Developers — Wear OS app quality: <https://developer.android.com/docs/quality-guidelines/wear-app-quality>
- Android Developers — Compose for Wear OS releases: <https://developer.android.com/jetpack/androidx/releases/wear-compose>
- Android Developers — What's new in Wear OS 7: <https://developer.android.com/blog/posts/what-s-new-in-wear-os-7>
- Google Health API: <https://developers.google.com/health/about>
- Google Fit migration guide: <https://developer.android.com/health-and-fitness/health-connect/migration/fit>
- Apple — WorkoutKit: <https://developer.apple.com/documentation/workoutkit>
- Apple — Set up Apple Watch: <https://support.apple.com/en-us/109015>

**Runna / Apple / agregadores**
- Runna — Using Your Smart Watch With Runna (atualizado em 09/12/2026): <https://support.runna.com/en/articles/14302433-using-your-smart-watch-with-runna>
- Runna — Using Your Garmin Watch With Runna (09/12/2026): <https://support.runna.com/en/articles/6169639-using-your-garmin-watch-with-runna>
- Runna — How to Use Your COROS Watch with Runna (30/11/2026): <https://support.runna.com/en/articles/6368244-how-to-use-your-coros-watch-with-runna>
- Runna — How to Use Your Apple Watch With Runna: <https://support.runna.com/en/articles/18489776-how-to-use-your-apple-watch-with-runna>
- Runna — How to Use Your Amazfit Watch: <https://support.runna.com/en/articles/13176839-how-to-use-your-amazfit-watch-with-runna>
- Watchletic — Wear OS app: <https://www.watchletic.com/wear-os>
- Stryd — Wear OS app (22/12/2025): <https://blog.stryd.com/2025/12/22/stryd-app-is-now-available-for-wear-os>
- Stridee — Workouts docs: <https://platform.stridee.com/docs/workouts>
- Stridee — Pricing: <https://platform.stridee.com/pricing>
- Stridee — How to send structured workouts to a Garmin watch (02/10/2026): <https://stridee.com/stridee/post/push-workouts-to-garmin-watch>
- TrainingPeaks Help — Structured Workout Sync and Manual Export (17/12/2026): <https://help.trainingpeaks.com/hc/en-us/articles/115000325647-Structured-Workout-Sync-and-Manual-Export>
- TrainingPeaks — Request API access (fechado a novos parceiros em 28/12/2026): <https://api.trainingpeaks.com/request-access>
- Final Surge — Connected Apps: <https://finalsurge.com/connected-apps>
- Intervals.icu — Open API: <https://www.intervals.icu/features/open-api>
- Intervals.icu — API Terms (31/12/2026): <https://www.intervals.icu/api-terms/>
- Intervals.icu Forum — OAuth support/PKCE: <https://forum.intervals.icu/t/intervals-icu-oauth-support/2759>
- Intervals.icu Forum — Upload planned workouts: <https://forum.intervals.icu/t/uploading-planned-workouts-to-intervals-icu/63624>
- Terra — Planned Workouts provider compatibility: <https://docs.tryterra.co/planned-workouts-api/provider-compatibility>
- Terra — Planned Workouts pricing: <https://docs.tryterra.co/planned-workouts-api/pricing>
- Huawei Health Service Kit — Running course import: <https://developer.huawei.com/consumer/en/doc/hmscore-guides/running-course-import-0000001416016218>
- Huawei Health Service Kit — Qualification requirements: <https://developer.huawei.com/consumer/en/doc/HMSCore-Guides/application-qualification-description-0000001425636570>

**Context7 (consultado via MCP)**
- `/websites/developer_android_health-and-fitness` — Health Connect training plans/PlannedExerciseSessionRecord e Wear OS Health Services/ExerciseClient.
- `/android/health-samples` — amostras de ExerciseClient e ExerciseSessionRecord.
- `/openid/appauth-android` — OAuth 2.0/OIDC com PKCE e Custom Tabs para Android.

---

## 13. Conclusão

O MeuCoach já tem o ativo mais difícil — um motor determinístico que produz sessões estruturadas com regras e evidências — e precisa agora de uma **camada de entrega fina, desacoplada e honesta**. O caminho de maior valor é: **projetar o treino para um modelo canônico no domínio** (incluindo `structure == null` e alvos por passo), **exportar FIT/JSON localmente** como fallback/teste, **entregar via API oficial da marca** (Garmin Training API ou Connect IQ DataField; COROS MCP/Open API; Zepp Workout API; Suunto Guides; Wahoo Cloud se fizer sentido) e **tratar Health Connect/Wear OS como complementos**, não como atalhos mágicos. O piloto mais rápido e de menor risco técnico é **COROS via MCP** (self-service, app-direct), enquanto **Garmin Starter** e **Zepp** devem ser solicitados imediatamente para destravar a maior cobertura e a marca do usuário 0; se a empresa/backend não viabilizarem Garmin Training API, o **Connect IQ DataField** é a alternativa oficial sem parceiro. **Intervals.icu** (API key do usuário) é um atalho opcional para usuários avançados, não a UX principal. O modo local-first permanece intacto: quem não conectar um relógio continua com o app completo, e quem conectar dá consentimento explícito para o mínimo necessário. Antes de qualquer código de integração, é obrigatório um ADR definindo fonte de verdade, política de atualização/remoção, alvos (RPE/aquecimento), backend e privacidade; o MeuCoach já tem o modelo e a infraestrutura local para isso.
