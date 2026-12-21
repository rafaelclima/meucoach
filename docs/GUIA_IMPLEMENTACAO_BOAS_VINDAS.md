# Guia de implementação — Boas-vindas e primeiro uso

**Auditoria:** 03/12/2026

**Estado:** implementação concluída — BV-01 a BV-11 e correções pós-aparelho (máscara de horário, retorno ao tutorial e Disponibilidade) em 03/12/2026; validação relevante de boas-vindas concluída. Import/permissões, TalkBack e virada de dia seguem como itens gerais fora do escopo estrito.

**Escopo:** primeira abertura, criação do perfil, tutorial, checklist, dicas contextuais,
descoberta do Coach e acesso posterior ao guia.

**Fonte operacional atual:** código em `app/src/main/`; este documento substitui
`docs/archive/TUTORIAL_V2.md` como guia vigente para a próxima evolução.

> **Superseded em 20/12/2026:** a fonte vigente do tour de primeiro acesso é
> `docs/PLANO_TOUR_PRIMEIRO_ACESSO.md` (Fases 0–4 implementadas; ADR 0094). As
> invariantes BV-01…BV-11 abaixo continuam valendo e foram incorporadas ao plano;
> em caso de divergência, vale o plano.

> Esta é uma especificação de produto e implementação, não um relato de funcionalidades
> já entregues. As recomendações abaixo não autorizam mudanças no motor de treino,
> coleta remota de dados, permissões automáticas ou novas dependências.

---

## 1. Objetivo

Quando uma pessoa instala e abre o MeuCoach pela primeira vez, ela deve entender:

1. **O que o app faz:** usa o perfil, as corridas e os sinais disponíveis para propor
   o treino do dia e explicar a recomendação.
2. **Como o Coach funciona:** o plano e a decisão de treino são determinísticos e locais;
   a IA é opcional e não escolhe carga, pace ou sessões.
3. **O que fazer primeiro:** escolher uma ação útil sem precisar conectar Health Connect,
   calibrar zonas ou importar um arquivo antes de conseguir explorar o app.
4. **O que acontece com os dados:** quais operações funcionam localmente, quais são
   opcionais e o que é enviado se a pessoa ativar a IA.
5. **Onde encontrar o restante:** as cinco áreas principais, calibração, provas, dados
   e ajuda, sem transformar as boas-vindas em um manual longo.

O momento de valor não é “terminar o tutorial”. É chegar a uma tela verdadeira do app,
entender uma recomendação real — ou entender com honestidade por que ainda não existe
um plano semanal — e ter uma próxima ação clara.

### Vocabulário deste documento

- **Boas-vindas:** experiência completa de primeiro contato. Não significa,
  necessariamente, criar uma nova rota ou um carrossel adicional.
- **Onboarding do perfil:** formulário que hoje coleta os dados usados para criar
  o perfil.
- **Tutorial:** as três cenas que hoje aparecem depois de salvar o perfil e podem ser
  revistas no Perfil.
- **Checklist de primeiro uso:** card com ações no Hoje; não deve ser confundido com
  as tarefas diárias do atleta.
- **Dica contextual:** mensagem pequena exibida perto do recurso que explica.
- **Coach determinístico:** cálculo local que tem autoridade sobre plano e prescrição.
- **IA do Coach:** recurso remoto, opcional e sob consentimento, que ajuda a expressar
  texto; não decide treino.

---

## 2. Estado atual em uma frase

O app tem um onboarding de perfil em três passos, um tutorial de três cenas com prévia
de plano, um checklist no Hoje e algumas dicas pontuais. **Não existe uma tela ou
mensagem de boas-vindas antes do formulário**, a descoberta do restante do produto é
fragmentada e há divergências entre a experiência de primeiro uso e a autoridade
atual da tela Hoje.

O conteúdo mais útil já existe — plano semanal, prescrição diária, explicação, abas,
Health Connect, calibração, Coach, dados e Story/Arte —, mas a experiência não os
conecta em um caminho único e seguro.

---

## 3. Fluxo real observado no código

### 3.1 Primeira abertura e perfil

1. `MeuCoachApp` observa `ProfileGateViewModel`.
2. Sem perfil, renderiza diretamente `OnboardingScreen`; não há uma apresentação
   prévia do produto.
3. O formulário tem três passos:
   - dados pessoais: nome e data de nascimento são obrigatórios; sexo tem valor
     inicial `UNSPECIFIED`; altura e peso são opcionais;
   - objetivo e disponibilidade: objetivo, data/tempo de prova opcionais e dias/
     minutos disponíveis;
   - rotina: FC de repouso, FC máxima observada e FC no limite são opcionais;
     horário habitual, cidade e esteira também são opcionais; fuso vem preenchido.
4. `OnboardingViewModel.save()` grava o perfil e, para o primeiro perfil, tenta
   avaliar o replanejamento. A emissão do perfil abre o `MainContent`.

**Importante:** deixar todos os dias desmarcados é permitido pelo formulário. O
`WeeklyPlanGenerator` devolve uma semana vazia, com `R-DATA-01`, em vez de inventar
dias. A pessoa pode continuar no app, mas precisa entender que ainda não há uma
semana planejada e como adicionar disponibilidade.

### 3.2 Tutorial de boas-vindas

`MainContent` inicia a navegação em Hoje e sobrepõe `TutorialScreen` quando
`TutorialStore.isIntroDone()` é falso. O tutorial tem três cenas:

1. **Seu plano:** exibe uma semana e um treino de prévia, com nome, objetivo e
   disponibilidade quando disponíveis.
2. **O porquê:** apresenta um fluxo de corrida → dados/recuperação → próxima
   recomendação.
3. **Próximo passo:** oferece check-in, importação e conexão com Health Connect.
   O CTA principal muda de acordo com o estado desses itens.

Há saída por “Pular” e pelo voltar do sistema; há progresso acessível, cenas
roláveis, dark/light, fonte ampliada, testes de UI e goldens. O tutorial também
pode ser aberto de novo em Perfil → Ajuda.

Ao tocar em uma ação da terceira cena, a implementação atual marca a ação como
primeira ação **antes de confirmar que ela foi concluída**, marca o tutorial como
visto e navega para o destino.

### 3.3 Hoje, checklist e dicas

`FirstRunChecklistViewModel` calcula três itens:

- check-in existente **para hoje**;
- pelo menos uma atividade ativa no banco;
- Health Connect disponível **e com todas as permissões requeridas**.

O card aparece enquanto o estado não está carregando, não foi dispensado e ainda
não está em 3/3. “Agora não” grava uma dispensa de sete dias. O card fica logo
abaixo da saudação no Hoje.

As dicas realmente ligadas a `FirstRunTipCard` são:

- Hoje: “Prontidão atualizada”, apenas enquanto o checklist ainda aparece e há
  check-in de hoje;
- Corridas: estado vazio e primeiro import (em estados separados);
- Tendências: estado sem dados.

Não há hoje uma dica de primeiro acesso equivalente nas telas Coach, Saúde, Perfil
ou detalhe da corrida. A lista e as chamadas reais prevalecem sobre as fases
descritas no documento histórico `TUTORIAL_V2.md`.

### 3.4 Coach, navegação e permissões

- A barra principal tem **Hoje · Corridas · Coach · Tendências · Saúde**. Perfil é
  acessado pelo avatar/engrenagem, não é uma sexta aba.
- O Coach abre com texto determinístico. A IA não é chamada automaticamente no
  primeiro paint; quando disponível, é ativada por opt-in. Sem IA configurada,
  o plano local continua.
- O Coach atual explica que a IA recebe a pergunta, mensagens recentes do dia e
  um resumo de treino/prontidão, sem nome ou mapa. O consentimento v3 limita as
  mensagens recentes a até quatro turnos do dia, sanitizados.
- A tela Saúde lê sono, FC de repouso, HRV e SpO₂ pelo Health Connect; não lê
  `ExerciseSession`/corridas no MVP. Arquivos FIT, TCX e GPX continuam sendo
  importados em Corridas.
- A permissão de notificações **não** é pedida no launch. A ativação é contextual
  no card de Lembretes do Perfil. Não regredir esse comportamento.

---

## 4. Inventário de implementação atual

| Área | Código principal | Situação observada |
|---|---|---|
| Gate e entrada | `app/src/main/kotlin/com/meucoach/app/MeuCoachApp.kt` | Sem perfil mostra o formulário diretamente; com perfil mostra Hoje e, quando aplicável, o tutorial sobreposto. |
| Formulário | `app/src/main/kotlin/com/meucoach/app/ui/onboarding/OnboardingScreen.kt`, `OnboardingViewModel.kt`, `OnboardingForm.kt` | Três passos; validação por passo; preserva calibração ao editar; contém informação sobre disponibilidade e nível. |
| Tutorial | `app/src/main/kotlin/com/meucoach/app/ui/tutorial/TutorialScreen.kt`, `TutorialViewModel.kt`, `TutorialStore.kt` | Três cenas, prévia personalizada, ações, replay. O ViewModel também gera e persiste plano, o que não deve ser papel da UI tutorial. |
| Checklist | `app/src/main/kotlin/com/meucoach/app/ui/today/FirstRunChecklistViewModel.kt`, `FirstRunChecklistCard.kt` | Estado derivado de check-in de hoje, atividades e permissão completa do Health Connect; dispensa temporária. |
| Dicas | `app/src/main/kotlin/com/meucoach/app/ui/firstrun/FirstRunTipCard.kt`, `app/src/main/kotlin/com/meucoach/app/firstrun/FirstRunTipStore.kt` | Dismiss persistido por dica; cópia fornecida pelos call sites. |
| Métricas locais | `app/src/main/kotlin/com/meucoach/app/firstrun/FirstRunMetricsStore.kt` | Timestamps/contadores locais; exportados como `firstRun` no JSON. Não existe telemetria remota. |
| Reset | `app/src/main/kotlin/com/meucoach/app/data/DataResetCoordinator.kt` | Limpa tutorial, métricas e dicas no reset local; qualquer novo store precisa entrar nesse fluxo. |
| Autoridade de Hoje | `app/src/main/kotlin/com/meucoach/app/ui/today/TodayViewModel.kt`, `app/src/main/kotlin/com/meucoach/app/application/GetTodayDecision.kt` | Plano condicionado ao `HealthSyncGate`; prova tem precedência; prescrição diária persistida é a autoridade do dia. |
| Coach | `app/src/main/kotlin/com/meucoach/app/ui/coach/CoachScreen.kt`, `CoachNextCard.kt`, `CoachOpeningLabels.kt`, `CoachChatComponents.kt` | Abertura local, IA sob demanda/consentimento, sem dependência da IA para decidir treino. |
| Ajuda | `app/src/main/kotlin/com/meucoach/app/ui/profile/ProfileScreen.kt` | Replay do tutorial e cartão de notificações; não há reabertura explícita do checklist nem um guia de recursos. |
| Texto | `app/src/main/res/values/strings.xml` e strings nos composables | Strings do tutorial/checklist em recursos; onboarding e dicas ainda têm cópia hardcoded. |

### Testes já existentes

`docs/TESTING.md` §5.3 e §5.5 descreve, entre outros:

- `OnboardingValidatorTest`, `OnboardingViewModelTest`, `OnboardingScreenTest`,
  `OnboardingScreenshotTest`;
- `TutorialScreenTest`, `TutorialSystemBackTest`, `TutorialViewModelTest`,
  `TutorialStoreTest`, `TutorialScreenshotTest`;
- `FirstRunChecklistViewModelTest`, `FirstRunChecklistCardTest`,
  `FirstRunTipCardTest`, `FirstRunMetricsStoreTest`;
- export de `firstRun` em `DataManagementViewModelTest` e limpeza em
  `DataResetCoordinatorTest`.

Estes testes validam partes isoladas do fluxo, mas ainda não demonstram uma jornada
fim a fim de instalação limpa → perfil → decisão verdadeira do dia → ação concluída
→ reabertura/checklist.

---

## 5. Achados confirmados e prioridade

Prioridade aqui é de produto/implementação, não uma afirmação de incidente em
produção. **P0** bloqueia declarar a nova jornada confiável; **P1** faz parte da
implementação completa; **P2** é polimento/decisão posterior. **Risco de corrida**
significa que o código permite o cenário; não foi medido em aparelho nesta auditoria.

### BV-01 — Tutorial é outro escritor de plano e não usa a decisão de Hoje — P0

**Evidência**

- `TutorialViewModel` contém `WeeklyPlanGenerator`; em `buildState()` lê ou gera a
  semana corrente e chama `planRepository.saveWeek(it)`.
- O mesmo ViewModel chama `todayState(...)` sem fornecer `TodayDecision`. Essa
  função cai em `buildPreviewPrescription(...)`; o próprio comentário diz que é
  um fallback de preview/test/tutorial.
- `TodayViewModel` aguarda `HealthSyncGate`, inclui prova, datas de evento,
  recuperação e `dataIncomplete`, persiste a semana e chama
  `GetTodayDecision`. Uma prova hoje vence a prescrição de treino.
- `MainContent` monta a tela Hoje e o tutorial na mesma abertura; o gerador do
  tutorial não observa o `HealthSyncGate`.

**Risco:** o tutorial pode gerar/gravar a semana antes de a sincronização assentar
e a tela Hoje encontrá-la como já existente. O conteúdo também pode diferir nos
casos de prova, recuperação pós-prova ou dados incompletos. Isso viola a regra de
uma autoridade e pode impedir que a lógica normal de `DATA_READY` reconheça a
origem incompleta do plano.

**Direção obrigatória:** tornar o tutorial **somente leitura**. Ele deve apresentar
o plano e a decisão já resolvidos pelo caminho de produção. Reusar/refatorar uma
fonte/application use case compartilhada; **não** injetar um ViewModel em outro,
não copiar o gerador para a UI e não persistir plano/prescrição a partir do
tutorial. Enquanto o Hoje não tiver uma decisão assentada, mostrar carregamento
ou estado honesto, não montar uma segunda decisão.

### BV-02 — Checklist não é um marco estável de primeiro uso e Health Connect vira requisito implícito — P1

**Evidência**

- `shouldShow` depende de `completed < 3`, e `completed` depende de check-in de
  **hoje**, qualquer atividade e todas as permissões do Health Connect.
- `checklistCompletedAt` é apenas gravado na métrica; não controla a visibilidade.
- Ao mudar a data, o check-in de hoje deixa de contar. Com Health Connect não
  conectado, o card pode reaparecer em novos dias/processos.
- O ViewModel não exige que o tutorial tenha sido mostrado nem que o perfil seja
  recém-criado; um perfil preexistente pode receber o checklist após a atualização.
- Perfil → Ajuda não oferece reabrir o checklist, embora a especificação antiga
  diga que oferece.

**Direção obrigatória:** separar “primeiro uso” de estado diário. Definir e persistir
um estado de conclusão/dispensa que não volte a pendente à meia-noite. O checklist
deve ser iniciado só para um perfil recém-criado (ou por escolha explícita), e o
Health Connect deve ser rotulado **opcional** e poder ser ignorado sem impedir
conclusão. Check-in de amanhã continua sendo uma ação normal do Hoje, não motivo
para ressuscitar o checklist inicial. Expor “Rever passos iniciais” no Perfil →
Ajuda se a pessoa quiser abrir de novo.

**Decisão de UX recomendada:** dois passos que ajudam a começar (check-in e
importação de corrida) e um convite de saúde separado, explicitamente opcional.
Se mantiver 3 linhas no card, o item de Saúde não pode bloquear a conclusão nem
ser apresentado como obrigação.

### BV-03 — A promessa “Nada é enviado” não cobre a IA opcional — P0

**Evidência**

- `strings.xml` contém “Tudo calculado no seu aparelho. Nada é enviado.” na
  primeira cena do tutorial.
- O passo inicial do formulário também diz “Nada sai do aparelho”; auditar essa
  frase no contexto do consentimento, mesmo que os campos pessoais não sejam
  enviados como campos diretos do payload.
- O Coach atual pode enviar ao serviço a pergunta aprovada, o resumo do treino/
  prontidão e até quatro turnos recentes do dia após consentimento explícito.
  `CoachHowItWorksSheet` já explica que não envia nome nem mapa e que o plano
  não depende da IA.
- O primeiro contato acontece antes de a pessoa conhecer esse contexto.

**Direção obrigatória:** não usar “nada é enviado” como promessa global. Explicar,
em linguagem curta e progressiva, que o plano determinístico é local/offline; a IA
é opcional e, quando ativada, recebe somente o conteúdo descrito no consentimento;
nome e mapa ficam fora; a pessoa pode continuar sem IA e revogar. Reusar a mesma
fonte de verdade do `CoachHowItWorksSheet`/`PRD_IA_COACH.md`; não inventar
promessas de anonimização, retenção ou região. Se o escopo do payload mudar, rever
o consentimento v3 e sua versão conforme ADRs 0063/0074.

### BV-04 — Cena “sem plano” diz que a semana está pronta e não resolve a próxima ação — P1

**Evidência**

- O título de `PlanScene` sempre usa “Sua semana está pronta.”, inclusive durante
  loading, erro e disponibilidade vazia.
- O gerador do domínio retorna plano vazio quando não há disponibilidade; o
  formulário permite salvar sem dias para objetivo geral.
- O painel vazio explica para ajustar dias no Perfil, mas não oferece CTA direto.
- O tutorial não diferencia esse estado de uma falha técnica ou de uma semana
  ainda não carregada.

**Direção:** derivar título, explicação e ações do estado real:

- carregando: não afirmar que o plano está pronto;
- semana válida: mostrar apenas dados dessa semana;
- sem disponibilidade: explicar que não há semana montada e oferecer “Escolher
  dias”/“Ajustar perfil”;
- dia de prova ou recuperação: mostrar a decisão correspondente, sem sessão de
  treino falsa;
- erro: oferecer retry e seguir para Hoje sem bloquear.

Não criar sessões, duração, pace ou score de exemplo sem rótulo explícito
`EXEMPLO`; preferir não exibir número.

### BV-05 — Formulário começa antes de explicar o produto e pede dados pessoais — P1

**Evidência**

- A primeira tela após instalação é o passo “Vamos nos conhecer”, com nome e data
  de nascimento obrigatórios.
- A data de nascimento é não-nula em `AthleteProfile` e obrigatória em
  `OnboardingValidator`; altura/peso são opcionais. A tela explica parte do uso,
  mas não apresenta antes o resultado esperado, o funcionamento sem IA ou as
  opções de privacidade.
- Reduzir obrigatoriedade de nascimento exigiria mexer no modelo/persistência;
  não é uma alteração de copy isolada.

**Direção:** introduzir a promessa e a explicação de dados no próprio primeiro
passo (ou em um bloco leve, dispensável), em vez de adicionar outro carrossel
obrigatório. Tornar visualmente claros os campos obrigatórios e opcionais e dizer
por que cada campo é pedido. Antes de tornar nascimento opcional/removê-lo,
auditar usos reais no domínio e decidir explicitamente: não substituir ausência
por data falsa nem por idade presumida. Se a mudança alcançar o modelo, criar/
atualizar ADR e planejar migração.

### BV-06 — A mensagem de abertura do Coach exagera o papel do check-in — P1

**Evidência**

`CoachOpeningLabels.opening()` diz “Falta seu check-in de hoje. É ele que libera o
treino.” A regra `R-READY-06` permite prontidão parcial sem check-in, mas bloqueia
qualidade; uma sessão fácil ainda pode ser a decisão conservadora.

**Direção:** revisar a frase com `SPORTS_SCIENCE.md` §7.3 e o estado real da
prescrição. Não dizer que todo treino está bloqueado. Explicar que o check-in
ajuda a ajustar o treino e que, sem ele, o Coach não confirma intensidade forte.
O CTA continua podendo sugerir check-in sem fazer dele condição absoluta para
correr.

### BV-07 — Métrica de “primeira ação” mede navegação, não sucesso — P1

**Evidência**

- `markFirstAction()` só é chamado pelos três CTAs do tutorial.
- A gravação acontece antes da navegação para check-in/import/Health; cancelar,
  negar permissão ou falhar ainda pode contar como ação.
- Completar a ação pelo checklist, pelo Hoje, por um share intent ou em Corridas
  não grava o evento.
- Não há um timestamp de perfil criado separado; `tutorialStartedAt` é usado como
  aproximação e não é telemetria de conclusão.
- Os alvos numéricos de ativação registrados no documento histórico
  `TUTORIAL_V2.md` §3.3 nunca foram métricas de produção: `PRODUCT.md` §6.2
  declara que não há analytics/funil instrumentado. Não declarar essas metas como
  resultado observado nem reintroduzir telemetria por inferência.

**Direção:** conservar a medição apenas local e sem conteúdo de saúde. Distinguir
“CTA tocado” (se ainda for útil) de “primeiro marco concluído”. `firstActionAt` e
`firstActionType` devem ser gravados no sucesso real:

- check-in depois de salvar;
- corrida depois de ser importada/aceita como atividade, não ao abrir o seletor;
- Health Connect depois de o estado autorizado ficar completo, não ao abrir a
  tela nem ao mostrar o diálogo do Android.

O caminho de sucesso deve cobrir tutorial, checklist e entradas normais. Cancelar,
erro e permissão negada não contam. Não adicionar analytics, SDK nem envio remoto.
Manter export em `firstRun` e reset local.

### BV-08 — Há recursos centrais que não são apresentados ou facilmente revistos — P1

O tutorial atual foca plano, racional e três ações. Não orienta com clareza a
diferença entre as cinco áreas, a calibração, o que o Health Connect lê, a ausência
de importação de corridas pelo Health Connect, o Coach determinístico/IA opcional
ou a existência do Perfil, exportação e exclusão. O card de ajuda só reabre as
três cenas.

**Direção:** não aumentar o tutorial principal para um catálogo extenso. Manter as
três cenas curtas e criar/organizar, em Perfil → Ajuda, um **Guia do MeuCoach**
opcional com capítulos curtos e links para as telas reais. Reaproveitar os
destinos atuais; não criar uma nova aba inferior. Ensinar Story/Arte no contexto
da primeira atividade, não antes de a pessoa importar uma corrida.

### BV-09 — Versionamento do tutorial é armazenado, mas não governa a experiência — P1

`TutorialStore` guarda `introVersion` e `CURRENT_INTRO_VERSION`, mas
`isIntroDone()` consulta apenas `introDone`. A versão gravada não determina se há
conteúdo novo, oferta de atualização ou política de replay.

**Direção:** separar “já concluiu/pulou a introdução” de “versão do guia vista”.
Uma versão nova não deve forçar usuários existentes a repetir uma tela bloqueante.
Oferecer atualização não bloqueante em Perfil → Ajuda; novos perfis veem a versão
atual; “Rever” sempre abre o conteúdo completo. Testar preferências legadas v1/v2
e reset.

### BV-10 — O plano contextual não é reativo e a dica de primeiro check-in tem gate estranho — P2

`TutorialViewModel.load()` lê o estado uma vez. O primeiro uso navega para fora ao
escolher uma ação, mas o replay pode abrir com informações antigas. A dica
“Prontidão atualizada” depende de o checklist ainda estar visível; dismiss do
checklist pode ocultar a dica sem ela ter sido apresentada.

**Direção:** o guia deve renderizar o estado compartilhado mais recente. Uma dica
de sucesso deve ser ligada ao evento de sucesso e persistir sua entrega/dismiss
independentemente do card de checklist. No máximo uma dica por contexto/tela; não
empilhar modais.

### BV-11 — Durações e cópias divergem ou parecem garantias — P2

- O tutorial promete “30 segundos” para check-in; `PRODUCT.md` descreve check-in
  de 15 s e define meta de UX de até 20 s avaliada manualmente.
- A conexão do Health Connect mostra “2 min”, sem medição local documentada.
- O texto e o escopo de várias dicas vivem direto nos call sites.

**Direção:** remover estimativas fixas não medidas ou validar e rotular
explicitamente como estimativas. Preferir “check-in rápido” e “conectar” sem
prometer duração. Centralizar strings novas em `strings.xml` e reconciliar a
copy com `COMMUNICATION.md`, `GLOSSARY.md` e testes de vocabulário.

---

## 6. Produto e conteúdo que a experiência deve explicar

Este mapa é para a ajuda progressiva, não para acrescentar uma página por item ao
tutorial.

| Área | O que o usuário precisa entender | Limite que não pode ser omitido |
|---|---|---|
| **Hoje** | Há uma decisão para o dia, seu motivo e uma ação; o check-in pode influenciar a prescrição. | A prescrição do dia é a autoridade; a semana é intenção. Sem dados, confiança diminui — ausência não significa recuperação ruim. |
| **Semana** | Disponibilidade limita os dias/minutos; sessões futuras podem mudar. | Não prometer semana quando não há disponibilidade. Mudança/replanejamento futuro pede confirmação e mostra diff; não reescreve treino passado. |
| **Corridas** | Importar FIT, TCX ou GPX permite ver resumo, trechos, zonas quando calibrado e comparação quando houver vínculo. | No MVP não há conexão direta Zepp nem import de corrida via `ExerciseSession` do Health Connect. |
| **Coach** | Pode explicar semana, analisar corridas, responder dentro dos fatos disponíveis e ajudar a rever ajustes. | Motor local decide carga, pace e plano; a IA lê fatos read-only e cita números verificados (`factsUsed`), mas não decide. É opcional, sob consentimento v4. Não prometer diagnóstico ou plano novo via IA. |
| **Tendências** | Carga, consistência, prontidão e revisão ficam mais úteis com histórico. | Não exibir ausência como zero ou fazer promessa de evolução após um prazo fixo sem regra documentada. |
| **Saúde** | Sono, FC de repouso, HRV e SpO₂ podem vir do Health Connect; CSV é alternativa. | Leitura é opcional/read-only; não é necessária para usar o app; fonte sem dados não significa sinal ruim. |
| **Perfil e calibração** | Objetivo, disponibilidade, rotina e calibração ajustam as referências. | Calibração não é pré-requisito: sem referência, o app usa esforço percebido e não inventa pace/zona. O app não inicia um teste máximo guiado no MVP. |
| **Prova** | A prova é um evento separado e o app mostra o que vale para aquele dia. | Meta declarada é referência, não garantia nem pace de treino; não criar treino concorrente no dia da prova. |
| **Story e Arte** | Depois de abrir uma corrida, há compartilhamento visual do treino. | Arte estática pode ser gerada offline; story com mapa precisa de rede. É visual, não altera treino. |
| **Dados e privacidade** | Perfil, corridas, métricas, exportação e exclusão ficam sob controle do usuário. | Export JSON não é restauração/backup round-trip. Não dizer “nada sai do aparelho” sem explicar a exceção opcional da IA. |

### 6.1 Funcionalidades adicionadas/evoluídas depois do tutorial original

O `TUTORIAL_V2.md` foi escrito em **05/11/2026**. A matriz abaixo faz o confronto
explícito com funcionalidades que chegaram ou mudaram depois dessa data. Ela existe
para evitar que a próxima implementação descreva o app antigo ou transforme todo
lançamento em uma lista de telas. Situação de produto em 03/12/2026; confirmar no
código antes de implementar cada linha.

| Funcionalidade atual | O que existe agora | O que a experiência de boas-vindas deve fazer |
|---|---|---|
| **Coach: conversa, IA e histórico** | Aba Coach com abertura determinística, perguntas abertas sob consentimento, explicação/revisão sob demanda e histórico local. A IA não decide carga, pace ou plano; disponibilidade depende da configuração do build/serviço. Até quatro turnos recentes do dia podem entrar no contexto do `free-answer`. | Dizer que a aba existe e que o plano funciona sem IA. Antes do opt-in, descrever pergunta/contexto enviados, exclusões de nome/mapa e como desativar/apagar. Não prometer que a IA estará disponível em todo build. Deixar detalhes de conversa/histórico no capítulo opcional do Guia e na própria tela Coach. |
| **Ajustar a semana pelo Coach/Hoje** | Sugestões de replanejamento versionadas, com diff antes/depois, confirmação do usuário, recusa e undo; preserva hoje, passado e sessões concluídas. | Explicar somente que ajustes de dias futuros são propostas revisáveis e nada muda sem confirmação. Ensinar o diff e o undo no próprio contexto de Ajustar/Coach; não incluir todos os gatilhos no tutorial inicial. |
| **Revisão semanal e Tendências** | Tendências inclui uma revisão determinística da última semana fechada, com até três observações; gráficos de carga, consistência, prontidão e outros históricos. | Apresentar Tendências como leitura de evolução que fica mais útil com dados ao longo do tempo. Mostrar a revisão quando houver semana encerrada; sem histórico, explicar o vazio sem sugerir que o usuário falhou nem prometer um prazo fixo. |
| **Janela semanal, prévia de domingo e horário habitual** | A prévia da semana seguinte pode ser persistida no domingo; treinos fortes futuros ficam condicionados ao check-in. O horário habitual no Perfil ancora lembretes de check-in/treino; sem ele, o app usa horários padrão. | Explicar no Guia que “prévia” é intenção, pode mudar até a semana começar e o dia continua sendo a autoridade. O horário é opcional; não pedir permissão de notificação no launch. A descoberta principal é no card do plano/revisão, não numa cena extra. |
| **Prova, ciclo e recuperação pós-prova** | Prova é evento próprio; no dia de prova não há prescrição comum. Há taper por data, visão de ciclo de até seis semanas e janela conservadora de recuperação depois de prova concluída. | No Guia, explicar que prova é cadastrada no Perfil e que a orientação do dia respeita o evento. Mostrar caminho até a prova/recuperação apenas para quem tem evento relevante; meta de tempo nunca é promessa nem alvo automático de treino. |
| **Saúde como destino principal e sincronização** | Saúde é uma das cinco abas; Health Connect sincroniza métricas permitidas e a atualização pode acontecer no resume/worker. O MVP lê sono, FC de repouso, variabilidade cardíaca (HRV) e SpO₂, não corridas. | A primeira apresentação diz “opcional” e “leitura”, explica tipos de dado e alternativa CSV. A aba Saúde, depois do toque do usuário, ensina status/permissões/fonte. Não agrupar essa autorização com IA nem tratar ausência como recuperação ruim. |
| **Importação, comparação e detalhe da corrida** | FIT/TCX/GPX são importados manualmente/por share, deduplicados; o detalhe inclui trechos, amostras e comparação planejado × executado quando há vínculo. Treino livre não recebe alvo inventado. | Em Corridas, explicar o primeiro import e, no detalhe, apresentar comparação/zonas/trechos. Dizer que Health Connect não importa as corridas no MVP e não sugerir integração direta com Zepp. |
| **Story e Arte** | O detalhe da atividade oferece Story Studio/Arte; há arte PNG offline (inclusive sem GPS) e opções de vídeo com percurso/mapa que precisam de rede. | Descobrir após existir uma atividade, por dica contextual no detalhe. Diferenciar Arte de Story com mapa; não ocupar o tutorial de primeira abertura com opções de formato/edição. |
| **Calibração e referências** | O Perfil permite calibrar por desempenho/treinos elegíveis ou inserir dados compatíveis. Sem calibração recente, o Coach usa esforço percebido e não cria pace/zona. O player guiado de teste não faz parte do MVP. | Dizer no tutorial que calibrar é opcional e pode ser feito mais tarde. Mostrar os caminhos e avisos na tela de Calibração; não incentivar teste máximo durante a instalação. |
| **Dados, exportação, exclusão e lembretes** | Perfil concentra lembretes, exportação JSON e exclusão/reset; lixeira de atividades tem retenção definida. O JSON é exportação, não restauração prometida. | Colocar controle de dados e lembretes no Guia/Perfil. Não confundir backup com export e não pedir permissão de notificação até a pessoa escolher ativar lembretes. |

**Regra de composição:** o tutorial inicial cobre apenas a promessa, a autoridade
determinística/explicabilidade e a primeira ação. O Guia dá o mapa dos recursos;
as dicas e telas explicam detalhes quando a pessoa chega a eles. Isso inclui
explicitamente as funcionalidades pós-tutorial acima sem criar uma sequência longa.

---

## 7. Experiência-alvo recomendada

### 7.1 Primeira tela: promessa, depois formulário

Não inserir um novo carrossel obrigatório antes do formulário. Atualizar o primeiro
passo existente para iniciar com:

- uma frase de benefício: “Seu treino, com um porquê”;
- um resumo de uma frase do produto: monta uma semana pela disponibilidade e ajusta
  o treino do dia com os dados existentes;
- uma explicação curta de local-first e da IA opcional, com link “Como usamos seus
  dados”;
- CTA claro para personalizar o perfil.

O formulário vem em seguida, com campos obrigatórios/opcionais visíveis. A pessoa
não deve achar que precisa fornecer FC, peso, Health Connect, prova ou calibração
para começar. A necessidade de nascimento obrigatório é uma decisão a auditar
(BV-05), não uma permissão para preencher idade fictícia.

### 7.2 Onboarding do perfil

Manter validação por etapa, edição preservando calibração e salvamento local. Melhorar
a explicação de cada grupo:

- **Objetivo:** geral ou prova; data/tempo são referências informadas, não garantia.
- **Disponibilidade:** minutos por dia são teto, não meta; zero dias pode ser salvo,
  mas não produz semana com sessões. Oferecer “definir depois” sem dizer que a semana
  já existe.
- **Rotina:** FCs são opcionais; não estimar FC máxima por idade. Explicar que, sem
  calibração, o app usa esforço percebido.
- **Horário:** opcional; só ajusta lembretes locais.
- **Cidade:** opcional; não exigir localização/permissão para selecionar uma cidade.

Não alterar regras/validações para reduzir atrito sem verificar uso de cada campo,
modelo, persistência e ciência. Toda alteração de dado obrigatório no modelo pode
exigir ADR e migração explícita.

### 7.3 Tutorial de três cenas, curto e baseado em estado real

Preservar a duração curta e a saída sempre disponível. Reescrever/ajustar as cenas
para cobrir:

1. **O que já foi montado?** Prévia apenas da semana persistida/autoridade de Hoje.
   Nome e objetivo são opcionais na copy; dados ausentes não produzem números falsos.
2. **Como o Coach decide?** Plano semanal como intenção; prescrição diária como
   decisão do dia; check-in/descanso/carga podem reduzir ou manter; falta de dados
   reduz confiança, não culpa o atleta. IA é opcional e não decide.
3. **Qual é o próximo passo?** Oferecer check-in ou importação como escolhas
   alternativas. Health Connect aparece separado, com “opcional” explícito.
   Calibração pode ser descoberta mais tarde; não exigir teste ou conexão para
   continuar.

#### Estados obrigatórios da primeira cena

- `Loading`: skeleton/spinner e texto de montagem; nenhum título afirmando “pronto”.
- `Ready`: semana real com data/intervalo e sessões reais; sem exibir pace/Zona não
  calibrados.
- `NoAvailability`: explicar que ainda não existe semana e incluir navegação direta
  para editar dias; não tratar como erro nem gerar dia default.
- `Competition`: respeitar `TodayDecision.Competition`; nunca mostrar treino no dia
  da prova.
- `Recovery`/dia ajustado: mostrar a decisão vigente e o motivo, não um exemplo do
  plano original como se fosse a prescrição.
- `Error`: retry e saída para Hoje; falha não bloqueia o app.

O texto da cena deve variar com esses estados. Hoje pode não ter sessão por ser
descanso, prova ou dado indisponível; não transformar todos os casos em “sem plano”.

#### Ações e navegação

- Não marcar uma ação como concluída ao abrir o seletor ou a tela de destino.
- Não exigir “Conectar Health Connect” como CTA primário.
- Não oferecer check-in como se fosse requisito absoluto de toda corrida: ele melhora
  a decisão e pode liberar qualidade; a regra efetiva continua sendo a prescrição.
- “Pular”, voltar, fechar e o botão de sistema devem levar à tela já existente sem
  reabrir o tutorial automaticamente.
- Uma ação escolhida deve voltar a uma superfície útil do app e preservar a pilha
  de navegação; testar o fluxo real, não somente callbacks isolados.

### 7.4 Checklist de primeiro uso

Definir primeiro se o checklist é **ativação única** (recomendado) ou uma lista
permanente de tarefas. Para boas-vindas, implementar como ativação única:

- começa após criar um perfil novo; não aparece automaticamente para perfis antigos
  após atualização;
- separa o estado persistido de “já completei este marco” do valor diário “fiz o
  check-in hoje?”;
- marca conclusão no sucesso do evento, com estado estável à meia-noite e após
  reiniciar o app;
- Health Connect é convite opcional/ignorado, não condição de 3/3;
- “Agora não” tem consequência previsível e não volta por causa de um novo dia;
- Perfil → Ajuda permite reabrir os passos sem alterar histórico ou treino;
- sem barra de progresso enganosa se um passo foi explicitamente ignorado.

Implementação pode usar as preferências locais já existentes, desde que os estados
de produto não dependam só das métricas analíticas. Se um novo store for criado,
incluir em `DataResetCoordinator`, exportação `firstRun` quando apropriado e testes
de reset.

### 7.5 Guia e dicas contextuais

Adicionar em Perfil → Ajuda uma entrada **“Guia do MeuCoach”** que permita abrir:

- Como o Coach decide e como ler “Por quê?”;
- Corridas: importar arquivo, abrir detalhe e entender trechos/zonas;
- Saúde: o que o Health Connect lê e como usar CSV;
- Calibração: por que é opcional e como abrir quando houver esforço/prova adequado;
- Tendências: o que depende de histórico;
- Perfil, provas, lembretes e controle de dados;
- Story/Arte no detalhe de corrida, com aviso de rede somente para mapa.

O guia deve ser curto, rolável, com links para destinos existentes, não uma nova
aba. O tutorial de 3 cenas pode ser revisto dentro do mesmo agrupamento.

Expandir dicas somente onde respondem uma pergunta contextual que ainda não esteja
respondida pela tela:

1. primeira importação/detalhe: onde estão os trechos, zonas, comparação e Story/Arte;
2. primeiro acesso ao Coach: motor local versus IA opcional e consentimento;
3. primeira conexão de Saúde: tipos de dados, read-only, alternativa CSV;
4. primeira prescrição sem calibração: esforço percebido e como calibrar depois.

Mostrar no máximo uma dica contextual por tela/estado. O dismiss de uma dica não
pode bloquear o recurso nem ser repetido a cada sessão. Não adicionar spotlight,
confete, streak, ranking ou notificação de cobrança.

### 7.6 IA, Health Connect e notificações

- Não pedir `POST_NOTIFICATIONS` no launch. Manter o pedido ligado ao card de
  lembretes e a ação explícita.
- Não solicitar permissões do Health Connect junto ao consentimento de IA.
- Explicar Saúde como opcional e read-only antes de abrir o fluxo do sistema.
- Explicar a IA somente no contexto do Coach/guia, antes do opt-in. O plano local
  funciona igual sem ela; se a IA falhar, o fallback permanece.
- Não habilitar opt-in automaticamente, não enviar pergunta/nome/GPS como efeito
  colateral do tutorial e não mudar `CoachConsentStore` sem rever o contrato v3.

---

## 8. Copy: diretrizes e exemplos para revisar

Os textos abaixo são **propostas**, não strings aprovadas. Validar com
`COMMUNICATION.md`, `GLOSSARY.md`, `ContentVocabularyUiTest` e uso qualitativo.

### Abertura antes do formulário

> “O MeuCoach monta sua semana com os dias que cabem na sua rotina e explica o
> treino de hoje. Você pode começar sem relógio conectado e sem ativar a IA.”

Complemento de privacidade, curto e consistente:

> “O plano é calculado no aparelho. Se você ativar a IA no Coach, ela recebe sua
> pergunta e o resumo descrito no consentimento; seu nome e mapa ficam de fora.”

Não dizer “seus dados nunca saem do aparelho” nem “100% privado” como afirmação
absoluta.

### Disponibilidade vazia

> “Sem dias escolhidos, ainda não há uma semana planejada. Marque os dias que cabem
> na sua rotina agora ou ajuste depois no Perfil.”

Não afirmar que a semana está pronta nem preencher dias/minutos automaticamente.

### Check-in

> “O check-in ajuda o Coach a ajustar o treino de hoje. Sem ele, o treino forte pode
> ser ajustado para uma opção mais leve.”

Não dizer que todo treino fica bloqueado sem check-in.

### Health Connect

> “Opcional. Lê sono, FC de repouso, variabilidade cardíaca e oxigenação se você
> autorizar. Você também pode seguir sem conectar.”

Complementar em ajuda: isso não importa as corridas do relógio no MVP; corridas
entram por FIT, TCX ou GPX.

### Tempo estimado

Preferir CTA descritivo sem “30 s”/“2 min”. Só reintroduzir duração fixa após
avaliação com pessoas/dispositivo real e consistência com `PRODUCT.md` §6.1.

---

## 9. Plano técnico de implementação

Executar em fatias verificáveis; não juntar refatoração do motor, tutorial,
calibração, consentimento e redesign geral em um único lote.

### Fase A — Corrigir fonte de verdade e estados do tutorial (bloqueadora)

**Arquivos-base:** `TutorialViewModel.kt`, `TutorialScreen.kt`,
`TodayViewModel.kt`, `GetTodayDecision.kt`, fonte/use case compartilhado no pacote
`app/application/`, testes `TutorialViewModelTest` e `TodayViewModelPersistTest`.

1. Remover `WeeklyPlanGenerator.generate()` e `saveWeek()` de `TutorialViewModel`.
2. Criar/reusar uma fonte de estado compartilhada da aplicação para o Hoje e
   tutorial. Não usar dependência ViewModel→ViewModel.
3. O snapshot compartilhado precisa respeitar `HealthSyncGate`, plano persistido,
   `TodayDecision`, evento de prova, recuperação e prescrição vigente.
4. Tutorial só renderiza; não grava plano, prescrição, sessão ou perfil.
5. Tornar estados `Loading`, `Ready`, `NoAvailability`, `Competition`, `Recovery`
   e `Error` explícitos. Evitar transformar ausência de sessões em falha.
6. Variar título/CTA e renderização; mostrar caminho direto para disponibilidade
   quando realmente não há semana.
7. Testar que o tutorial nunca é escritor e que o que ele mostra não diverge do
   Hoje em dados completos/incompletos, prova, recuperação, descanso e sessão
   ajustada.

**Invariante de aceite:** abrir, pular ou rever o tutorial não altera nenhum dado
de treinamento e não cria uma decisão diferente da tela Hoje.

### Fase B — Corrigir checklist, replay e eventos de ativação

**Arquivos-base:** `FirstRunChecklistViewModel.kt`, `FirstRunChecklistCard.kt`,
`TutorialStore.kt`, `FirstRunMetricsStore.kt`, `OnboardingViewModel.kt`,
ViewModel/casos de uso de check-in e import, conexão Health Connect,
`DataResetCoordinator.kt`, `DataManagementViewModel.kt`.

1. Definir estado inicial apenas no sucesso de criação do perfil novo.
2. Modelar separadamente:
   - status ao vivo do check-in/dados;
   - marco inicial concluído;
   - convite opcional ignorado;
   - checklist dispensado/concluído/reaberto.
3. Gravar primeira ação depois do sucesso real, não no `onClick`.
4. Garantir que o evento cubra import via picker e share intent; duplicata/falha/
   cancelamento não deve ser contada como nova importação bem-sucedida.
5. A conclusão/dispensa tem de permanecer estável entre dias, reinicialização e
   reentrada em Hoje.
6. Não mostrar o checklist automaticamente a perfis existentes com atividades.
7. Reabrir manualmente em Perfil → Ajuda; não reabrir automaticamente à meia-noite
   ou por causa de permissão opcional.
8. Atualizar reset e export sem incluir métricas de saúde, nomes de arquivos ou
   perguntas do usuário além do que o produto já exporta.

**Decisão antes de código:** definir quais marcos fecham o checklist se a pessoa
optar por não importar treino nem conectar Health Connect. A recomendação deste
guia é permitir “Concluir por agora” e não forçar integração.

### Fase C — Guia acessível e conteúdo progressivo

**Arquivos-base:** `MeuCoachApp.kt`, `ProfileScreen.kt`, tutorial e telas de
contexto necessárias, `strings.xml`, `FirstRunTipCard.kt`, testes de UI,
`ContentVocabularyUiTest`.

1. Inserir promessa e privacidade no começo do primeiro passo sem nova sequência
   obrigatória.
2. Revisar as três cenas e o texto de consentimento, sem jargão não explicado.
3. Criar entrada “Guia do MeuCoach” em Ajuda no Perfil, com acesso às três cenas,
   checklist opcional e capítulos curtos com deep links existentes.
4. Corrigir o texto do Coach sobre check-in e a copy de estados vazios.
5. Adicionar dicas só para lacunas confirmadas, ligadas a sucesso/estado real e
   nunca a um clique que pode falhar.
6. Centralizar as strings novas em recursos Android. Não reescrever indiscriminadamente
   toda a copy do app.
7. Manter a versão do tutorial informativa; atualização de conteúdo não deve forçar
   usuários existentes a um gate novo.

### Fase D — Polimento visual, acessibilidade e validação física

1. Reaproveitar `TutorialProgress`, `TutorialActionCard`, `McCard`,
   `McPrimaryButton` e componentes do design system. Não criar variantes em hex.
2. Um CTA primário por cena; Health Connect claramente secundário/opcional.
3. Testar 360/393/412 dp, fonte 200%, tablet, dark/light e rolagem; respeitar
   TalkBack, foco, alvo mínimo 48 dp e movimento reduzido.
4. Revisar goldens visualmente; não regravar screenshots apenas para fazê-los passar.
5. Rodar fluxo em aparelho limpo e testar negar/aceitar Health Connect, voltar do
   check-in, cancelamento de import, permissão de notificação e funcionamento offline.

---

## 10. Matriz mínima de testes de regressão

### Domínio/aplicação e ViewModels

- Tutorial observa a mesma semana e decisão do Hoje; não chama gerador nem grava.
- `HealthSyncGate` aberto não permite que o tutorial finalize uma decisão alternativa.
- `Competition` não exibe recomendação de treino no dia da prova.
- Recuperação pós-prova e `DailyPrescription` ajustada são representadas sem
  restaurar a sessão planejada como se fosse a vigente.
- Disponibilidade vazia, perfil sem calibração, check-in ausente, atividade ausente,
  Health Connect ausente, timeout e erro têm estado e copy honestos.
- Check-in ausente não é descrito como recuperação ruim nem bloqueio absoluto de
  qualquer corrida.
- Abertura de perfil existente/atualização não cria checklist de primeira instalação.
- Checklist não reaparece no dia seguinte após conclusão/dispensa; Health Connect
  ignorado não bloqueia a conclusão.
- `firstActionAt` só é preenchido por sucesso real; callbacks repetidos são
  idempotentes; falha/cancelamento não conta.
- Eventos locais continuam em `firstRun`, são apagados no reset e não geram chamadas
  de rede.
- Tutorial v1/v2 existente não volta a bloquear a pessoa após atualização; replay
  manual continua disponível.

### UI, navegação e acessibilidade

- Formulário: obrigatório/opcional visível, erros por passo, cancelar edição,
  salvar perfil e retorno ao ponto esperado.
- Tutorial: todos os estados, CTA conforme o contexto, pular/back, navegação para
  check-in/import/Saúde e retorno.
- Ajuda: reabrir guia e checklist, sem nova aba inferior nem duplicar a ação de Hoje.
- Tema claro/escuro, fonte 200%, telas estreitas/tablet, foco TalkBack, títulos
  heading, progresso anunciado e botões com alvo de 48 dp.
- Nomes longos, copy em duas linhas e ausência de sessões não causam corte.
- Permissões de Health Connect/notificações só abrem após ação deliberada.

### Screenshot/goldens

Cobrir pelo menos: onboarding inicial, cena “plano pronto”, cena “sem
disponibilidade”, competição/erro, cena de ação com Health opcional, checklist
incompleto e guia do Perfil, em dark/light. Usar dados sintéticos e sem nome ou
atividade real do usuário.

---

## 11. Definition of Done da funcionalidade

- [ ] A primeira abertura explica o valor e os limites antes de pedir dados pessoais.
- [ ] O formulário mostra o que é obrigatório/opcional e o motivo; não usa dados
  inventados para reduzir atrito.
- [ ] A tela tutorial é somente leitura e usa a mesma decisão persistida/atual do Hoje.
- [ ] Estados sem plano, sem disponibilidade, prova, recuperação, loading e erro são
  distintos e oferecem próximo passo apropriado.
- [ ] O motor determinístico continua sendo autoridade; IA é opcional, explicitamente
  consentida e incapaz de criar/alterar treino.
- [ ] Nenhuma frase promete que nada é enviado se a IA opcional estiver habilitada.
- [ ] Health Connect é opcional; é possível começar e concluir o fluxo sem ele.
- [ ] Checklist não reaparece por virada de dia, não surpreende perfis existentes e
  pode ser revisto pelo Perfil.
- [ ] Métrica local registra sucesso real, não toque em CTA; nenhuma telemetria remota.
- [ ] Guia contextualiza Hoje, Corridas, Coach, Tendências, Saúde, Perfil/calibração,
  prova e Story/Arte sem sobrecarregar as três cenas.
- [ ] Permissões continuam contextuais, copy segue `COMMUNICATION.md`/`GLOSSARY.md`,
  nenhum dado real em testes/goldens e nenhum hex de marca solto.
- [ ] Testes novos cobrem as regressões desta especificação; não reduzir asserts,
  cobertura ou remover teste flaky sem justificativa.
- [ ] `./gradlew check`, `./gradlew spotlessCheck`, `./gradlew koverVerify`,
  `./gradlew :app:assembleDebug` e `./gradlew :app:verifyRoborazziDebug` verdes,
  observando flakes conhecidos em `docs/TESTING.md`.
- [ ] Validação manual em aparelho concluída e anotada separadamente; Robolectric/
  screenshot não contam como prova de permissão real, Health Connect ou instalação limpa.
- [ ] `docs/PRODUCT.md`, `docs/ARCHITECTURE.md`, `docs/TESTING.md`,
  `docs/PROGRESS.md` e `docs/ROADMAP.md` atualizados conforme as decisões
  efetivamente implementadas.

---

## 12. Guardrails para o modelo que implementar

1. Leia `AGENTS.md` e os documentos da seção seguinte antes de editar.
2. Confirme `git status`; preserve trabalho existente e implemente em fatias.
3. Comece por BV-01 a BV-03: autoridade do plano, estado do checklist e privacidade.
   Não comece por animação, imagens ou novo carrossel.
4. Não introduza regras fisiológicas, paces, carga, idade calculada, status padrão
   ou disponibilidade inventada.
5. Não faça o tutorial salvar semana, prescrição, check-in ou sessão.
6. `core:model` e `core:domain` continuam puros; regra fica no domínio/use case,
   apresentação fica na UI e entrada externa continua por adapter.
7. Não adicione backend, analytics, ads ou dependência para onboarding. Métricas de
   primeiro uso permanecem locais e exportáveis.
8. Não pedir autorização de Health Connect/notificação no launch. O usuário pode
   usar o app sem essas integrações.
9. Não alterar retenção, consentimento ou campos enviados à IA sem revisar
   `PRD_IA_COACH.md`, ADRs 0063/0074 e versão do consentimento.
10. Se retirar obrigatoriedade de campo de `AthleteProfile`, verificar todos os usos,
    JSON/Room/migrações/export/reset e criar ADR quando mudar contrato.
11. Atualizar `docs/PROGRESS.md` e `docs/ROADMAP.md` depois de cada fatia; não afirmar
    validação em aparelho sem realizá-la.

---

## 13. Fontes de verdade a consultar durante a implementação

1. `AGENTS.md` — limites de arquitetura, privacidade, ciência, design e Definition of Done.
2. `docs/PRODUCT.md` — promessa local-first, escopo do Coach, Health Connect e dados.
3. `docs/ARCHITECTURE.md` — `TodayDecision`, plano/prescrição, sincronização e armazenamento.
4. `docs/SPORTS_SCIENCE.md` — prontidão, ausência de dados, check-in e guardrails.
5. `docs/COMMUNICATION.md` e `docs/GLOSSARY.md` — voz e vocabulário.
6. `docs/DESIGN_SYSTEM.md` — componentes, cores, tamanhos e acessibilidade.
7. `docs/PRD_IA_COACH.md` e ADRs 0051, 0052, 0063 e 0074 — consentimento/payload.
8. `docs/TESTING.md` — testes, screenshots e flakes conhecidos.
9. `docs/PROGRESS.md` e `docs/ROADMAP.md` — estado e ordem de trabalho.
10. Código indicado nas seções 3, 4 e 9 — a implementação corrente vence documentos
    históricos se houver divergência; documentar e reconciliar a divergência.

### Documento histórico

`docs/archive/TUTORIAL_V2.md` registra a proposta e implementação de novembro de 2026. Ele
é útil como histórico visual, mas possui status/fases e algumas descrições que já
não refletem o código atual. Use este guia como especificação vigente e consulte
`docs/ROADMAP.md` para o que estiver efetivamente implementado.
