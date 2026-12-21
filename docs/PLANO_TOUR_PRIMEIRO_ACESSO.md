# PLANO_TOUR_PRIMEIRO_ACESSO.md — Upgrade do tour de primeiro acesso

**Versão:** 1.0 · **Data:** 20/12/2026 · **Status:** **PROPOSTO** — guia de implementação
task a task. Nenhuma task deste documento está implementada; cada uma só começa
com a anterior verde (`./gradlew check` + `spotlessCheck`).

**Substitui como fonte de verdade:** `docs/GUIA_IMPLEMENTACAO_BOAS_VINDAS.md`
(BV-01…BV-11, auditoria de 03/12/2026 — histórico). As invariantes BV-01…BV-11
continuam valendo e são incorporadas abaixo; o que muda é o escopo: de
"corrigir o tutorial de 3 cenas" para "produto de primeira vez em 3 camadas".

**Roteiro-fonte:** a apresentação verbal do app (abertura → diferencial →
jornada → tour tela a tela → fechamento). Cada seção do roteiro vira uma cena
ou um momento do tour (§4). Nada do roteiro entra no app sem passar por
`docs/COMMUNICATION.md` (§6.5/§6.16) e `docs/GLOSSARY.md`.

---

## 1. Objetivo

Quem abre o MeuCoach pela primeira vez deve, em ≤ 2 minutos e sem se sentir
perdido:

1. Entender **o que o app faz**: monta a semana pela disponibilidade, ajusta o
   treino do dia com os dados registrados e explica o porquê.
2. Entender **como ele decide**: plano semanal é intenção, prescrição do dia é
   autoridade; dado ausente reduz confiança, nunca vira número inventado nem
   "recuperação ruim".
3. Saber **onde está cada coisa**: as 5 abas (Hoje · Corridas · Coach ·
   Tendências · Saúde) e o Perfil fora da barra.
4. Fazer a **primeira ação real** (check-in ou importação) sem precisar conectar
   Health Connect, calibrar ou ativar IA antes.
5. Entender os **limites honestos**: IA é opcional e não decide treino; Health
   Connect é opcional e só lê sono/FC de repouso/HRV/SpO₂; corridas entram por
   FIT/TCX/GPX (Health Connect não importa corridas nesta versão).

**Cara de app grande, sem virar app de brinquedo:** editorial e preciso como o
resto do produto (`docs/DESIGN_SYSTEM.md` §1: "precisão que orienta") — hero
com rota desenhada, tipografia grande, um CTA lima por tela, progresso
segmentado, transição entre cenas com pager, e a segunda camada **sobre a UI
real** (não sobre ilustrações inventadas). Sem confete, sem mascote, sem
streak, sem vídeo/Lottie e sem dependência nova.

## 2. Diagnóstico do estado atual (evidência no código)

| Peça hoje | Onde | Problema para o upgrade |
|---|---|---|
| Onboarding de 3 passos é a **primeira tela**; a promessa ("Seu treino, com um porquê") é um card dentro do passo 1 | `ui/onboarding/OnboardingScreen.kt` (`IntroPromise`), gate em `MeuCoachApp.kt:139` | Quem instala cai direto num formulário pedindo nome/nascimento. Nenhuma cena de valor antes do formulário. |
| Tutorial de **3 cenas** em `HorizontalPager`: plano → loop (corre/leio/recebo) → primeira ação | `ui/tutorial/TutorialScreen.kt` (`PlanScene`, `CoachScene`, `FirstActionScene`) | As 5 abas reais nunca aparecem. Corridas, Coach, Tendências e Saúde só são citadas de passagem; o usuário abre o Hoje pós-tour sem saber onde fica o resto. |
| Visuais das cenas 1–2 são cards genéricos + rota em `Canvas` decorativa | `TutorialVisualPanel`/`PlanVisual`/`LoopVisual` | Não ensina onde tocar. "Emagrecido" demais para o papel de tour. |
| Tour é **overlay** sobre o Hoje, montado em `MainContent` quando `currentRoute == today && !seen`; telas de ação são empilhadas por cima e o retorno volta ao passo lembrado no ViewModel | `MeuCoachApp.kt:145-151, 368-377`; `TutorialViewModel.onStepChanged` | Funciona, mas é frágil conceitualmente: a segunda camada (spotlight sobre UI real) não cabe nesse desenho sem um motor de âncoras. A rota `tutorial` de replay já existe e deve ser a dona do fluxo novo. |
| Versão do conteúdo: `CURRENT_INTRO_VERSION = 3`, update só via hint não-bloqueante no Perfil | `ui/tutorial/TutorialStore.kt:92` | O upgrade de conteúdo exige bump para **4** (nunca reabrir overlay para quem já viu — BV-09). |
| Checklist de ativação no Hoje: 2 marcos sticky (check-in, importação) + Health opcional, dispensa de 7 dias | `ui/today/FirstRunChecklist*`, `TutorialStore` | Bom e correto (BV-02). Falta: identidade visual de "primeiros passos" integrada ao tour e copy de fechamento ("você já pode usar sem o resto"). |
| Dicas contextuais: **só existe 1** (`CHECK_IN`) | `firstrun/FirstRunTipIds.kt`, `ui/firstrun/FirstRunTipCard.kt` | Primeira importação, primeiro detalhe de corrida, primeira abertura do Coach e Saúde conectada não têm nenhuma dica — exatamente os momentos em que a pessoa se perde. |
| Guia do MeuCoach já existe no Perfil (8 capítulos com deep links) | `ui/profile/GuideScreen.kt`, `strings.xml` (`guide_*`) | O tour novo **não duplica** o Guia: ele o alimenta (mesmos capítulos, mesma copy-mãe). Replay hoje abre o tutorial antigo. |
| Métricas locais de primeira vez (started/completed/skipped/step, firstAction no sucesso real) | `firstrun/FirstRunMetricsStore.kt` | Suficiente como base; o tour novo adiciona marcos por cena/spotlight, sempre local, exportável, sem telemetria remota (D10). |

**Invariantes que o upgrade NÃO quebra** (herdadas de BV-01…BV-11 e dos ADRs):
tutorial é **somente leitura** (nunca gera/persiste plano, prescrição ou perfil);
uma única autoridade de decisão (o caminho do Hoje); Health Connect e IA
**sempre opcionais** e nunca CTA primário; nenhuma duração fixa prometida
("15 s", "30 s", "2 min" proibidos — `COMMUNICATION.md` §6.16); nenhum número
inventado (sem plano → cena honesta de "sem dias escolhidos"; dia de prova →
cena de prova, sem treino de mentira); IA nunca é descrita como quem decide
(consentimento v4, ADR 0078); Começo (`START_TO_RUN`, ADR 0087) tem ramo
próprio sem pace/FC/longão; modo sem relógio valoriza tempo/sessões, nunca
"ginástica" de números.

## 3. Conceito alvo — três camadas

```
Camada 1  BOAS-VINDAS            (antes do formulário, 1 tela)
Camada 2  TOUR NARRATIVO         (após salvar o perfil, 5 cenas em pager)
          + TOUR GUIADO NA UI    (spotlights sobre o Hoje real)
Camada 3  ATIVAÇÃO               (checklist "Primeiros passos" no Hoje
          + dicas contextuais uma-por-sucesso, para sempre)
Replay    Perfil → Ajuda → Guia do MeuCoach (capítulos) + "Rever o tour"
```

Regras de composição (as mesmas do guia BV, agora explícitas):

- **Pular sempre existe** (exceto na Camada 1, onde "pular" não faz sentido:
  o que se pula ali é o tour, não o perfil — a Camada 1 é a própria porta do
  formulário, com um único CTA "Começar").
- **Uma dica/modal por tela e estado.** Nada empilha sobre o tour.
- **Versão nova nunca bloqueia:** quem já viu a v3 recebe só o hint no Perfil
  ("Versão nova do tour disponível") e pode rever quando quiser.
- **Terminar o tour ≠ terminar o setup.** Check-in/importação continuam como
  ações do Hoje, não como exigência do tour.
- **Offline total:** nenhuma camada depende de rede, permissão ou IA ligada.

## 4. Roteiro → cenas (a apresentação virando produto)

Copy final sai desta tabela para `strings.xml` (chaves `tour_*`), revisada
contra `COMMUNICATION.md`. Números entre `{}` são os únicos dados reais
permitidos (plano persistido, nome, objetivo) — sempre via `TutorialUiState`,
nunca de fixture hardcoded.

| # | Cena (fala do roteiro) | Título (texto de tela) | Corpo (≤ 30 palavras, §6.16/§7) | Visual | Saída |
|---|---|---|---|---|---|
| 0 | Abertura | **Seu treino, com um porquê.** | "O MeuCoach monta sua semana com os dias que cabem na sua rotina e ajusta o treino de hoje com o que você registra. Você pode começar sem relógio, Health Connect ou IA." | Hero: rota lima sendo desenhada (Canvas, 1 vez, respeita reduced motion) + marca. Sem número fictício. | `Começar` → onboarding · link "Como usamos seus dados" → Guia (cap. Dados) |
| 1 | O que é / diferencial | **{Nome}, sua semana está pronta.** *(ramo prova/semana vazia idêntico ao atual)* | "Montei sua semana com base no seu objetivo. Cada treino vem com o porquê — e muda se o seu descanso pedir." | **Plano real persistido** (até 3 sessões + total) dentro de moldura de celular mini; selo "calculado no aparelho" | Continuar |
| 2 | Como decide | **Você corre. Eu ajusto.** | "Sono, carga e recuperação mudam a recomendação. Sem dados suficientes, fico conservador — não invento." | Loop em 3 passos **com mini-mock do card de treino** (título real do dia + pill de prontidão real) | Continuar |
| 3 | Mapa das 5 abas | **Cinco lugares, um por pergunta.** | "Hoje: o que faço agora. Corridas: o que eu fiz. Coach: por que assim. Tendências: estou evoluindo? Saúde: como recupero?" | **Barra inferior real interativa**: tocar numa aba troca o título/mini-descrição abaixo (mock rotulado, sem números fictícios). Perfil aparece como "avatar/engrenagem". | Continuar |
| 4 | Confiança/privacidade | **Quem decide é o motor. A IA só explica.** | "O plano é calculado no aparelho. Se você ativar a IA no Coach, ela recebe só pergunta e resumo — sem nome nem mapa — e nunca escolhe carga, ritmo ou sessão." | Diagrama mínimo 2 nós: "Você pergunta → o Coach explica" sobre selo cadeado; ramo local/nuvem/off **não muda a cena** (copy não promete disponibilidade) | Continuar |
| 5 | Primeira ação | **Comece com um check-in rápido.** | "Ele ajuda a ajustar o treino de hoje. Importar uma corrida deixa o histórico mais preciso. Health Connect é opcional." | 3 `TutorialActionCard` (reuso) com estado real feito/pendente; Health com selo "Opcional" | CTA contextual (check-in → import → concluir) + "Agora não" |

**Depois do pager — Camada 2 guiada (spotlights no Hoje real), 4 paradas:**

| Parada | Âncora (Hoje real) | Callout (1 frase) | Ação |
|---|---|---|---|
| S1 | Card de prontidão | "Sua prontidão de hoje, com o que faltou — dado ausente não é recuperação ruim." | Entendi |
| S2 | Card do treino (POR QUÊ) | "Treino de hoje, com o porquê. Toque em Por quê para auditar a decisão." | Entendi |
| S3 | Plano da semana | "A semana é intenção; o dia é a autoridade. Aqui você ajusta dias sem reescrever o passado." | Entendi |
| S4 | Barra inferior | "Suas cinco áreas ficam aqui. O Perfil fica no avatar, lá em cima." | **Ver meu treino de hoje** (fecha) |

Spotlights só aparecem no ramo Padrão/Começo com Hoje assentado (gate aberto +
decisão persistida). Sem plano, em dia de prova ou com gate sincronizando, a
Camada 2 guiada é **pulada silenciosamente** e o tour fecha na cena 5 — o
checklist do Hoje assume a orientação. No Começo, S2 fala em
caminhada-corrida/tempo total e S1 não cita sono como gate.

**Camada 3 — dicas novas** (uma por sucesso, armadas no evento real, nunca no
clique — padrão já usado em `CheckInViewModel.markFirstAction`):

| ID novo | Arma em | Onde aparece | Diz |
|---|---|---|---|
| `FIRST_IMPORT` | 1º import aceito (hoje: `StagedImportProcessor`) | Topo de Corridas | "Corrida importada. Abra o detalhe para ver trechos, zonas e o planejado × executado." |
| `RUN_DETAIL_STORY` | 1ª abertura de detalhe com rota | Detalhe da atividade | "Aqui dá para gerar Story e Arte da corrida. A arte funciona offline." |
| `HEALTH_CONNECTED` | Health com permissões completas | Topo de Saúde | "Conectado. Sono e recuperação já entram na prontidão — sem você precisar abrir nada." |
| `COACH_FIRST_OPEN` | 1ª abertura da aba Coach | Abertura do Coach | "O Coach explica a semana com os fatos do motor. A IA é opcional e nunca decide o treino." |
| `CALIBRATION_HINT` | 1º treino com FC+ritmo elegível | Perfil (card de calibração) | "Com esse esforço dá para calibrar ritmo e zonas. É opcional — sem calibrar, uso o esforço percebido." |

## 5. Arquitetura proposta

### 5.1 Navegação e dono do fluxo

- Nova rota própria `tour` vira a **dona** do tour (hoje o overlay em
  `MainContent` é o caminho de primeira vez e a rota só serve ao replay).
  Decisão de implementação na task **T05** (ver §7): migrar primeira vez para
  a rota com `popUpTo(today)` no fim, ou manter overlay **apenas** como casca
  até a migração. O comportamento observável deve ser idêntico: ações reais
  (check-in/import/Saúde) abrem por cima e **retornam ao passo exato**.
- Camada 1 (boas-vindas) entra no gate: `profile == null && !welcomeSeen` →
  `WelcomeScreen`; CTA marca `welcomeSeen` e segue para o onboarding atual
  (sem tocar em `OnboardingForm`/validação). Edição de perfil nunca passa
  pela Camada 1.
- Spotlights são um overlay **dentro** do Hoje (não uma rota): estado no
  `TodayViewModel` ou em `TourGuideState` local da tela, âncoras por
  `Modifier.onGloballyPositioned` + `testTag`s estáveis nos 4 alvos. Se em
  qualquer momento uma âncora não estiver composta (scroll, 200%, teclado),
  o spotlight avança sozinho — nunca trava a tela.

### 5.2 Estado e persistência (sem migração Room)

Tudo em `TutorialStore`/`FirstRunMetricsStore` (SharedPreferences), como hoje:

- `CURRENT_INTRO_VERSION 3 → 4`. `isIntroDone()` continua governando o
  overlay/rota; `introVersion() < 4` alimenta só o hint do Perfil.
- Novos campos, todos aditivos e com default seguro para quem já instalou:
  `welcomeSeen: Boolean` (default `false` só vale para perfil novo — quem já
  tem perfil nunca vê a Camada 1 porque o gate exige `profile == null`),
  `tourLastScene: Int`, `spotlightStep: Int?`, `spotlightDone: Boolean`.
- `markIntroDone()` passa a gravar também a versão 4 e limpar
  `tourLastScene/spotlightStep`. Versões legadas (1–3) abrem o tour novo
  **só pelo replay manual**, nunca como overlay.
- Métricas novas (local, exportadas em `firstRun`, limpas no reset):
  `welcomeSeenAt`, `tourVersionReached`, `tourSkippedAtScene`,
  `spotlightCompletedAt`, `spotlightSkippedAt`. Nenhum conteúdo de saúde.
- Processo morto no meio: ao reabrir, o tour restaura `tourLastScene`
  (não volta à cena 1). Pular/back em qualquer cena grava `seen` na hora.

### 5.3 Ramos obrigatórios (nunca inventar)

| Ramo | Cena 1 | Cena 2 | Spotlights | Checklist |
|---|---|---|---|---|
| Padrão com plano | Plano real | Loop real | Sim (4) | Aparece se pendente |
| Sem disponibilidade | "Sem dias escolhidos, sem semana montada." + CTA ao perfil | Loop sem pill fictício | Não | Aparece |
| Dia de prova | "Hoje é dia de prova." + semana como contexto | Loop sem treino do dia | Não | Aparece |
| Loading (gate aberto) | "Montando sua semana…" (nunca "pronta") | Esqueleto honesto | Não | Não até assentar |
| Erro | Card de erro + "Tentar de novo" | — | Não | Não até assentar |
| Começo (`START_TO_RUN`) | Plano caminhada-corrida, sem pace/FC | "tempo total/esforço" | Sim, copy adaptada | Aparece |
| Sem calibração | Nunca exibir pace/zona | Esforço percebido | Sim | Aparece |

### 5.4 Componentes (designsystem primeiro — AGENTS §6)

Reuso obrigatório: `McPrimaryButton` (56 dp, único CTA lima por cena),
`McSecondaryButton`, `McTextButton` (política de links UX-HOJE-10),
`McCard`/`McPill`/`McDivider`, `TutorialProgress`, `TutorialActionCard`,
`FirstRunTipCard`.

Novos — só onde o reuso não alcança, todos em `core:designsystem/component`
com preview dark/light e teste de screenshot:

| Componente | Papel | Regras |
|---|---|---|
| `TourHeroRoute` | Rota lima da Camada 1 (e fundo sutil das cenas) | Canvas; draw-once 320 ms (`motion/slow`); reduced-motion = rota estática; glow ≤ 12% (`DESIGN_SYSTEM` §5); sem hex solto |
| `TourTabMap` | Cena 3: barra inferior mock interativa | 5 destinos reais (`AppDestination`), alvo ≥ 48 dp, seleção por cor+texto; TalkBack anuncia "aba X de 5" |
| `TourPhoneFrame` | Moldura que hospeda plano/mini-mocks nas cenas 1–2 | Raio `radius/xl`, borda 1 dp, fundo `surface/elevated`; conteúdo real ou rótulo "Exemplo" (§4) |
| `TourSpotlightOverlay` | Camada 2 guiada | Scrim `bg/base` 65%; cutout arredondado com anel lima 2 dp; `TourCalloutCard` ancorado acima/abaixo com clamp em margens de 20 dp; foco TalkBack no título do callout; voltar dispensa a parada |
| `TourCalloutCard` | Balão de texto + Entendi/Pular tudo | `McCard` elevated; título `headline` + corpo ≤ 30 palavras; máx. 1 primária |

Movimento: pager com `animateScrollToPage` (spring do tema), stagger de
entrada 40 ms entre blocos da cena, troca de aba no `TourTabMap` em
`motion/fast` (160 ms). Nada de animação infinita; pulso decorativo proibido.

## 6. Copy — regras e inventário

- Chaves novas `tour_*` em `strings.xml`; `tutorial_*` antigas migram com
  **os mesmos textos aprovados** onde o conteúdo é o mesmo (cenas 1, 2 e 5):
  nada de reescrever copy aprovada sem motivo registrado.
- Proibido (regressão travada por `TutorialCopyTest`): duração fixa
  ("30 segundos", "15 s", "2 min"), jargão sem explicação (TRIMP, ACWR, VDOT,
  LTHR, pace solto — usar ritmo/FC no limite/esforço percebido), "qualidade"
  como tipo de sessão ("treino forte"), "taper", IDs `R-`/`EV-`, culpa/streak,
  promessa ("nada é enviado" sem a exceção da IA; "previsão de prova" como
  garantia).
- Headings: toda cena tem `paneTitle` + título com `heading()`; progresso
  anuncia "Passo X de 6" via `TutorialProgress` (nó único).
- Acessibilidade (gate de aceite de toda task de UI): 360/393/412 dp,
  fonte 100% e 200%, dark/light, TalkBack (ordem de foco = ordem de leitura),
  alvos ≥ 48 dp, `contentDescription` em todo visual informativo, contraste AA.

## 7. Plano de entrega — tasks

Estimativas: **P** ≈ meio dia, **M** ≈ 1–2 dias, **G** ≈ 3+ dias (com testes).
Ordem é obrigatória dentro de cada fase; fases podem ir à `main` separadas
(cada uma é mergeável sozinha — o app nunca fica com tour quebrado no meio).

### Fase 0 — Fundações (sem mudar o que o usuário vê)

**Status:** concluída em 20/12/2026 (T01–T04; ver `PROGRESS.md`). T05/T06 também
concluídas na mesma sessão — o link de dados da boas-vindas expande inline o
capítulo de dados do Guia, porque as abas do Guia exigem perfil existente.

**T01 · Congelar copy e strings do tour novo** `[P]`
- Criar chaves `tour_*` (cenas 0–5 + spotlights S1–S4 + dicas da Camada 3) em
  `strings.xml`; `TutorialCopyTest` ganha casos: sem duração fixa, sem jargão
  proibido, corpo ≤ 30 palavras por cena.
- Aceite: copy reviewada contra `COMMUNICATION.md` §6.5/§6.16; nenhuma string
  antiga removida ainda.

**T02 · Bump de versão de conteúdo preparatório** `[P]`
- `CURRENT_INTRO_VERSION → 4` **sem** trocar as telas: upgrade continua
  não-bloqueante; `TutorialStoreTest` cobre legado v3 → hint.
- Aceite: quem está na v3 não vê overlay novo; replay continua abrindo o tour
  atual. (Esta task existe para o bump não se misturar com a troca visual.)

**T03 · Métricas locais estendidas** `[P]`
- `FirstRunMetricsStore`: novos campos do §5.2 + `toJson()`; export/reset
  cobertos em `FirstRunMetricsStoreTest` e `DataManagementViewModelTest`.
- Aceite: `python3 tools/check_docs.py` verde; nenhum dado de saúde no JSON.

**T04 · Componentes base no designsystem** `[M]`
- `TourHeroRoute`, `TourPhoneFrame`, `TourTabMap` em
  `core/designsystem/component/` com previews; regra de reduced-motion lida
  de `Settings.Global.ANIMATOR_DURATION_SCALE`.
- Aceite: screenshot tests dark/light dos 3 componentes; nenhum hex solto
  (`grep` de `#` fora dos tokens).

### Fase 1 — Camada 1: boas-vindas antes do formulário

**T05 · `WelcomeScreen` no gate de primeiro uso** `[M]` — depende de T01, T04
- Gate em `MeuCoachApp`: `profile == null && !store.isWelcomeSeen()` →
  boas-vindas (§4 cena 0); CTA grava `welcomeSeen` e abre `OnboardingScreen`
  intacto. Link "Como usamos seus dados" abre o Guia (capítulo Dados).
- Aceite: perfil existente/editar perfil nunca veem a cena 0; voltar do
  sistema sai do app sem gravar perfil; golden dark/light + 200%.

**T06 · Retomar métrica de ativação no sucesso real** `[P]`
- Revisar os 3 pontos que já chamam `markFirstAction` (check-in salvo, import
  aceito, Health conectado) — nenhum clique conta. Remover qualquer chamada
  residual por clique no tour antigo, se existir pós-T13.
- Aceite: teste de integração por sucesso (salvar check-in marca; cancelar
  import não marca).

### Fase 2 — Camada 2 narrativa: pager de 5 cenas sobre o plano real

**Status:** concluída em 20/12/2026 (T07–T13, ADR 0094). Pager de 5 cenas (plano real, loop, mapa das 5 abas, quem decide, primeira ação) sobre `tourLastScene`; primeira vez e replay pela rota `tutorial`.

**T07 · Máquina de estado do tour v4** `[M]` — depende de T02, T03
- `TutorialUiState` ganha `scene` (0–5), `isStartToRun`, `spotlightState`
  (`NOT_SHOWN/RUNNING/DONE/SKIPPED`); `onStepChanged` vira
  `onSceneChanged` com clamp e persistência de `tourLastScene`.
- Aceite: `TutorialViewModelTest` — restaura cena após recriação; ramos do
  §5.3 (loading/erro/sem plano/prova/Começo) sem número inventado; **nenhum
  teste de escrita** (tour continua read-only — BV-01 travado por teste).

**T08 · Cenas 1–2 refeitas na moldura de celular** `[M]` — depende de T04, T07
- `PlanScene`/`CoachScene` atuais viram conteúdo dentro de `TourPhoneFrame`;
  preservar os títulos honestos por estado (loading/erro/vazia/prova).
- Aceite: goldens das 4 variantes da cena 1 (ready/loading/empty/race) em
  dark/light; TalkBack lê título → corpo → card.

**T09 · Cena 3 — mapa das 5 abas** `[M]` — depende de T04, T07
- `TourTabMap` interativo: aba selecionada troca descrição curta; Perfil é
  citado como destino do avatar/engrenagem (fora da barra).
- Aceite: teste de UI — tocar em cada aba anuncia e mostra a pergunta da
  aba; fonte 200% sem corte; nenhuma aba promete função fora do escopo
  (ex.: Saúde não promete importar corrida).

**T10 · Cena 4 — quem decide / privacidade** `[P]` — depende de T01, T07
- Diagrama mínimo + copy do §4; variante automática para IA desligada é a
  mesma cena (o texto não afirma disponibilidade do serviço).
- Aceite: `TutorialCopyTest` trava a frase de exceção da IA; TalkBack ok.

**T11 · Cena 5 — primeira ação (reuso do atual)** `[P]` — depende de T07
- `FirstActionScene` atual entra como cena 5 sem mudança de copy/comportamento
  (CTA contextual check-in → import → Health → concluir; "Agora não" dispensa).
- Aceite: testes atuais de prioridade de ação verdes sem reduzir asserts.

**T12 · Pager, progresso e navegação do tour v4** `[M]` — depende de T08–T11
- `HorizontalPager` de 6 páginas (0–5), `TutorialProgress` com total dinâmico,
  voltar do sistema = cena anterior → dispensa na primeira; swipe livre
  exceto durante spotlight (Fase 3).
- Aceite: `TutorialScreenTest` reescrito para 6 cenas (avançar/voltar/pular/
  back do sistema/restauração de cena); 200% com CTA visível.

**T13 · Migrar a primeira vez para a rota `tour`** `[G]` — depende de T12 · **ADR antes**
- Criar/atualizar ADR (próximo número livre) registrando: rota dona do fluxo,
  overlay removido de `MainContent`, retorno de telas de ação por
  `popBackStack` para a cena salva, deep link de notificação durante o tour
  (notificação abre o destino real; tour resume ao voltar).
- Aceite: E2E manual — instalar limpo, salvar perfil, tour, abrir check-in
  pelo tour, voltar à cena 5, concluir; matar processo no meio e reabrir na
  mesma cena; replay do Perfil abre a mesma rota.

### Fase 3 — Camada 2 guiada: spotlights sobre o Hoje real

**Status:** concluída em 20/12/2026 (T14–T16; ver `PROGRESS.md`). Overlay + callout no designsystem, âncoras S1–S3 no Hoje e S4 na barra real (host na raiz do app), máquina S1→S4 no `TutorialViewModel` com retomada pós-processo e supressão nos ramos proibidos, checklist "Primeiros passos" repaginado. Goldens do Hoje regravados absorvendo o drift 71→73 da T-32.

**T14 · Âncoras e overlay de spotlight** `[G]` — depende de T13 · **ADR junto de T13**
- `TourSpotlightOverlay` + `TourCalloutCard` (§5.4); âncoras S1–S4 no
  `TodayScreen` via `onGloballyPositioned` (sem mudar layout em 100% de
  fonte; em 200% os alvos empilham e o spotlight usa o card inteiro como
  alvo único, se necessário).
- Aceite: TalkBack — foco vai ao título do callout, "Entendi" avança,
  voltar dispensa a parada; scrim não responde a toque fora; nenhum frame
  jank perceptível no S24 (validar no aparelho).

**T15 · Máquina dos spotlights (sequência, skip, retomada)** `[M]` — depende de T14
- Estado `spotlightStep` persistido; pular tudo grava `seen` + métrica;
  ramo sem plano/prova/loading pula a camada inteira (§5.3); Começo usa copy
  própria em S1/S2.
- Aceite: testes de VM — ordem S1→S4, skip no meio, retomada após processo
  morto, supressão total nos ramos proibidos.

**T16 · Checklist "Primeiros passos" repaginado** `[M]` — depende de T15
- Mesmo comportamento/stickiness (§2), nova identidade: título, barra de
  progresso existente, Health visualmente separado com selo "Opcional",
  estado 2/2 vira linha de fechamento "Setup pronto — o resto você liga
  quando quiser." Sem confete.
- Aceite: `FirstRunChecklist*Test` verdes; dispensa de 7 dias e replay do
  Perfil intactos; goldens dark/light/200%.

### Fase 4 — Camada 3: dicas contextuais por sucesso

**Status:** concluída em 20/12/2026 (T17–T18; ver `PROGRESS.md`). Cinco IDs novos armados só no sucesso real (import aceito, detalhe com rota, Health autorizado, primeira abertura do Coach, treino elegível à calibração conferido pelo detector canônico no Perfil), cards exibidos uma única vez nas telas reais com gate por `isDue`.

**T17 · Novos IDs e armação das dicas** `[M]`
- `FirstRunTipIds` ganha os 5 IDs do §4; armação só no sucesso real:
  import aceito (`StagedImportProcessor`), detalhe aberto com rota, Health
  com permissões completas, 1ª abertura do Coach, treino elegível a
  calibração visto no Perfil.
- Aceite: cancelar import / negar permissão / reabrir telas **não** arma
  dica; dica armada aparece uma vez e nunca mais (`FirstRunTipStoreTest`).

**T18 · Cards das dicas nas telas reais** `[M]` — depende de T17
- Inserir `FirstRunTipCard` existente em Corridas (topo), Detalhe, Saúde,
  Coach e Perfil — máximo uma por tela, com ação quando houver destino real.
- Aceite: teste de UI por tela (aparece armada, some ao agir/dispensar,
  sobrevive a restart como "já vista"); nenhuma dica sobre o tour aberto.

### Fase 5 — Replay, Guia e fechamento

**Status:** T19/T20/T22 concluídas em 20/12/2026 (ver `PROGRESS.md`); T21 (piloto em aparelho limpo) **pendente de execução no S24** — roteiro e estado no §11.

**T19 · Perfil → Ajuda atualizado** `[P]` — depende de T13
- "Rever o tour" abre a rota `tour` na cena certa; hint de versão nova só
  aparece para quem viu < v4; card do Guia continua dono dos capítulos.
- Aceite: `ProfileScreenTest` — hint some após rever; replay não marca
  checklist como pendente de novo.

**T20 · Guia consome a copy-mãe do tour** `[P]` — depende de T01, T13
- Capítulos do Guia (Coach decide, Corridas, Saúde, Calibração, Tendências,
  Dados, Story) passam a referenciar as mesmas strings `tour_*` quando o
  texto for o mesmo; deep links atuais preservados.
- Aceite: nenhuma divergência de texto entre tour e Guia (`grep` cruzado
  nos testes de copy).

**T21 · Piloto de primeiro acesso** `[M]` — depende de T19, T20
- Roteiro manual em aparelho limpo (S24): instalar → boas-vindas → perfil
  mínimo (sem dias) → ramos; perfil Começo; dia de prova; negar Health;
  modo avião; fonte 200%; TalkBack; matar processo; religar e concluir.
  Registrar resultado em `docs/PILOTO_COMECO.md`-style ou seção nova deste
  doc (append datado, sem reescrever o plano).
- Aceite: nenhum crash, nenhum número fictício, nenhuma tela sem saída;
  pendências viram tasks novas com ID, nunca TODO escondido.

**T22 · Docs e Definition of Done** `[P]` — depende de T21
- Atualizar `PRODUCT.md` (escopo do tour), `GUIA_IMPLEMENTACAO_BOAS_VINDAS.md`
  (marcar superseded por este plano), `TESTING.md`, `DESIGN_SYSTEM.md` §7.1
  (componentes novos) e `PROGRESS.md`/`ROADMAP.md` conforme o protocolo.
- Aceite: `./gradlew check`, `spotlessCheck`, `koverVerify`,
  `verifyRoborazziDebug` verdes; `python3 tools/check_docs.py` OK.

### Fora de escopo (explícito)

- Vídeo, Lottie, ilustrações sob encomenda e qualquer dependência nova.
- Spotlights nas abas Corridas/Coach/Tendências/Saúde (cobertos pela cena 3 +
  Camada 3; motor multi-tela é decisão futura com ADR próprio).
- Player guiado de execução (`GUIDED`), integração Zepp, social, backend —
  fases próprias já definidas, inalteradas por este plano.
- Analytics remoto de funil (D10): tudo continua local e exportável.
- Restauração de backup (export é só exportação, como hoje).

### Riscos e rollback

| Risco | Mitigação |
|---|---|
| Spotlight quebra scroll/foco no Hoje em telas pequenas | Âncora com fallback "card inteiro" em 200%; spotlights desligam sozinhos se a âncora sumir; goldens 360 dp |
| Rota `tour` conflitar com ações reais empilhadas | T13 com ADR + matriz de retorno testada (check-in/import/Saúde/perfil) antes de remover o overlay |
| Usuário antigo preso em estado parcial (v3 seen, v4 não) | Defaults aditivos (§5.2); overlay de primeira vez só para perfil novo ou `!isIntroDone()` legado |
| Copy prometer o que o build não tem (IA/clima) | Cenas escritas sem afirmar disponibilidade; `TutorialCopyTest` trava as frases |
| Fadiga de primeira vez (6 cenas + 4 spotlights + checklist) | Pular global sempre visível; spotlights só no Hoje assentado; checklist dispensável — orçamento total ≤ 2 min (§1) |

Rollback: cada fase é um conjunto de commits revertível isolado; o bump de
versão (T02) é inócuo sem as fases seguintes, e `CURRENT_INTRO_VERSION`
volta para 3 com um revert de uma linha se algo crítico aparecer no piloto.

## 8. Matriz mínima de testes (por camada)

| Camada | Testes obrigatórios |
|---|---|
| Store/métricas | `TutorialStoreTest`: legado v1–v3, bump v4, `welcomeSeen`, cena/spotlight persistidos, reset limpa tudo. `FirstRunMetricsStoreTest`: campos novos no JSON, put-once preservado. |
| ViewModels | `TutorialViewModelTest`: restauração de cena, read-only (zero escrita), ramos do §5.3, Começo sem pace/FC. Spotlight VM: ordem, skip, supressão por ramo. |
| Telas Compose | `TutorialScreenTest`: 6 cenas, CTA contextual da cena 5, voltar/pular/back, 200% com CTA visível. `TourTabMapTest` (novo): seleção por aba + TalkBack. Spotlight: foco, ordem, dispensa. |
| Screenshots (Roborazzi) | Boas-vindas, cenas 1 (4 variantes), 3, 4, spotlight S2 — dark/light, 360 dp; 200% em boas-vindas e cena 5. |
| Checklist/dicas | Sucesso real arma, clique não; stickiness entre dias; replay não reabre overlay; push de dica nunca empilha com tour. |
| Regressão | Onboarding (perfil novo/editar), Guia (deep links), Perfil→Ajuda (hint/replay), import/detalhe/Saúde/Coach sem tour por cima. |

## 9. Critérios de aceite do upgrade inteiro

- [ ] Instalação limpa: boas-vindas → formulário → tour de 5 cenas → faço um
      check-in real → volto à cena certa.
- [ ] Nenhuma cena, callout ou dica exibe número que não exista no banco
      (plano persistido, decisão do dia, contagens reais).
- [ ] Os 7 ramos do §5.3 têm copy honesta e saída clara; Começo nunca vê
      pace/FC/longão no tour.
- [ ] Pular, voltar e matar o processo nunca prendem o usuário nem repetem
      o tour para quem já viu a v4.
- [ ] Health Connect e IA aparecem como opcionais em toda menção; nenhum
      pedido de permissão acontece dentro do tour.
- [ ] Dark/light, 360–412 dp, fonte 200%, TalkBack e reduced-motion validados
      em aparelho (T21), não só em golden.
- [ ] `./gradlew check`, `spotlessCheck`, `koverVerify` e
      `verifyRoborazziDebug` verdes; nenhum dado real em testes/fixtures.

## 10. Referências

- `docs/GUIA_IMPLEMENTACAO_BOAS_VINDAS.md` (BV-01…BV-11 — histórico que este
  plano sucede sem revogar as invariantes)
- `docs/PRODUCT.md` §1/§4/§5 · `docs/DESIGN_SYSTEM.md` §1/§5/§7/§9/§10
- `docs/COMMUNICATION.md` §6.5/§6.16 · `docs/GLOSSARY.md`
- ADRs: 0078 (Coach read-only/`factsUsed`), 0087 (Começo), 0029 (hidratação —
  não entra no tour), 0082 (dias preferidos — citado na cena 3 se aplicável)
- Código: `ui/tutorial/`, `ui/onboarding/`, `ui/today/FirstRunChecklist*`,
  `ui/firstrun/`, `firstrun/`, `ui/profile/GuideScreen.kt`, `MeuCoachApp.kt`

## 11. Piloto T21 — roteiro e estado (append datado, sem reescrever o plano)

**20/12/2026 — não executado:** nenhum aparelho/emulador conectado no ambiente
(`adb devices` vazio); piloto manual no S24 segue pendente com o usuário 0.
Roteiro ao executar:

1. Instalar limpo → boas-vindas → perfil mínimo (sem dias) → ramos: sem plano,
   dia de prova, Começo, negar Health Connect, modo avião.
2. Fonte 200% e TalkBack durante pager e spotlights (foco no título do
   callout, "Entendi" avança, voltar dispensa, toque fora não avança).
3. Matar o processo no meio do pager e no meio dos spotlights; religar e
   conferir a retomada na mesma cena/parada; concluir sem repetir o tour.
4. Check-in real pelo tour (volta à cena), primeira importação (dica em
   Corridas), detalhe com rota (dica Story), conectar Health (dica em Saúde),
   abrir o Coach (dica de primeira abertura), Perfil com treino elegível
   (dica de calibração).
5. Aceite: nenhum crash, nenhum número fictício, nenhuma tela sem saída;
   pendências viram tasks novas com ID, nunca TODO escondido.
