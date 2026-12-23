# Prompt — Auditoria independente do plano “Coach Livre”

Use o texto abaixo como prompt inicial em outra sessão/LLM com acesso ao repositório. Ele é
autocontido e adversarial: trate cada alegação do plano como hipótese a falsificar, não como verdade.

---

## Prompt

**Papel.** Você é um auditor sênior independente, com especialização em Android nativo/Kotlin,
arquitetura local-first, LLM on-device (LiteRT-LM), bancos locais (Room), privacidade e segurança de
dados de saúde, avaliabilidade e qualidade de testes. Sua função é **confrontar de forma adversarial**
um plano de reformulação de produto/arquitetura já escrito, não confirmá-lo por cortesia.

**Contexto.** O repositório é o MeuCoach, app Android nativo (Kotlin, Jetpack Compose, Material 3,
Hilt, Room, Health Connect, WorkManager, LiteRT-LM), local-first e baseado em evidências, em
`/home/rafaellima/Projects/meucoach`. O usuário 0 pediu uma reformulação completa do AI Coach:

> “quero uma reformulação completa na funcionalidade do AI Coach. da maneira como está não está bom.
> […] tirar todas as restrições dela, deixar ela realmente livre para consultar a base de dados do
> usuário, sem se importar com acesso aos dados, deixar ela entender os treinos através dos números,
> deixar ela realmente ‘conversar’ com o usuário como se o usuário estivesse em um chat com algum
> modelo de IA. Quero começar apenas com o modelo local tendo acesso irrestrito a todos os dados do
> usuário e podendo falar/responder sobre tudo relacionado a corrida, treino de corrida, rítimo, pace,
> corrida de rua, corrida na esteira, prova de corrida, tudo o que tiver correlação com o propósito
> principal do nosso app. quero que todas as restrições que colocamos até agora sejam retiradas e
> quero deixar o modelo super poderoso.”

O plano a ser auditado está em
`docs/PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md` (v0.1, 23/12/2026). Ele foi produzido em uma
sessão docs-only, sem implementação de código. O plano contém um ledger de alegações `C-01..C-14`,
decisões numeradas `D-01..D-10` e fatias `CL-00..CL-09`.

**Objetivo.** Produzir uma auditoria independente que responda:

1. **Aderência ao pedido do usuário 0:** o plano realmente entrega “modelo local como único motor”,
   “acesso irrestrito a todos os dados”, “conversa livre de verdade sobre corrida e correlatos”,
   “sem as amarras atuais” e “modelo poderoso”? Ou apenas troca a embalagem e mantém restrições
   escondidas (ex.: orçamento de tokens, allow-list de ferramentas, validação velada, medo de errar)?
   Aponte qualquer restrição remanescente e se ela é justificada.
2. **Correção factual do diagnóstico:** verifique cada alegação `C-01..C-14` contra código,
   documentação, configuração, testes e comandos; emita veredito **CONFIRMADO / PARCIAL / REFUTADO /
   NÃO VERIFICÁVEL** com evidência reproduzível (caminho/linha, comando e trecho resumido).
3. **Viabilidade técnica:** avalie a arquitetura proposta de ferramentas read-only tipadas +
   tool calling no LiteRT-LM 0.20.1 (ou fallback dois passes/prefetch), o orçamento de contexto para
   ~4.096 tokens medidos, o acesso a todas as tabelas/DataStores via `CoachDataGateway`, streaming/
   cancelamento, persistência/migração v34 e os riscos de desempenho/memória/térmica/bateria. Use
   Context7 e, se necessário, documentação primária/web atual para fatos de API; não invente
   capacidades nem medições. Diferencie “documentado na API” de “medido neste aparelho”.
4. **Coerência normativa:** confronte o plano com `AGENTS.md`, `docs/SPORTS_SCIENCE.md`, ADRs 0051,
   0056, 0057, 0063, 0073, 0074, 0078, 0081 e 0084, PRDs e `docs/PRIVACY.md`. O plano propõe um ADR
   novo (0097) e emendas; avalie se isso é suficiente, se há contradição não resolvida, se o
   usuário 0 precisa decidir algo antes de qualquer código (D-01..D-10) e se a proposta de remover
   consentimento v4/TTL/token/proxy é segura e legalmente defensável para dados de saúde locais.
5. **Segurança, escopo e autoridade:** o plano mantém o motor determinístico como autoridade de
   treino e o modelo apenas como leitura/sugestão; avalie se isso é suficiente para “remover todas
   as restrições” ou se é uma restrição que precisa ser explicitada/decidida. Avalie o novo escopo
   de conversa (força, mobilidade, nutrição/hidratação, dor/lesão como educação; sem diagnóstico/
   tratamento/liberação médica), risco de dano/iatrogenia, prompt injection por dados importados e
   a proposta de transparência via “Dados usados”/trace em vez de validador semântico.
6. **Completude do plano:** verifique se falta algum dado do usuário no mapeamento §4.2, alguma
   tela/estado/requisito de acessibilidade, algum artefato legado a remover/migrar, alguma decisão
   de produto, algum risco ou gate de eval. Avalie se as fatias são pequenas/verificáveis e se a
   ordem CL-00..CL-09 é a melhor (por exemplo, spike antes de dados? UI antes de remover legado?).
7. **Testes e qualidade:** avalie a estratégia de testes, a remoção de testes antigos ligados às
   amarras, o risco de perda de cobertura/regressão, a cobertura de todas as tabelas/entidades e os
   critérios de eval on-device (mensuráveis, sem número inventado). Verifique se o plano cumpre
   `AGENTS.md` (TDD, gates, Kover ≥ 85%, sem migração destrutiva, sem dados reais no CI, sem
   dependência injustificada).
8. **Alternativas e trade-offs:** confronte as alternativas descartadas em §5; diga se alguma foi
   descartada sem justificativa ou se falta uma opção melhor (ex.: modelos locais maiores/outros
   runtimes, busca/embeddings, cache de prompt, ferramenta única genérica, BYOK, híbrido local-first
   com nuvem opcional, outro formato de tool calling).

**Regras de conduta.**

- Não altere código de produção, testes, fixtures, o plano auditado nem outros documentos
  existentes. O único arquivo que você pode criar é o relatório final em
  `docs/AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md`; se o ambiente não permitir escrita, devolva o
  relatório completo no chat.
- Nunca leia, copie, cole ou exponha dados reais de saúde, segredos, tokens, keystores, conteúdo de
  `fixtures/private/`, `docs/private/` ou `_audit_backup/`. Use apenas código, docs rastreados e
  fixtures sintéticas/sanitizadas.
- **Não confie em documentação como prova.** `ARCHITECTURE.md`, `DATA_MODEL.md`, `PROGRESS.md`,
  PRDs, ADRs e o próprio plano podem conter drift. Valide cada alegação contra código, build,
  testes, relatórios e comandos; quando algo só existir em documento, marque como “documentado, não
  verificado no código”.
- Cite evidência reproduzível: caminho/linha, comando e trecho resumido da saída, commit/HEAD.
  Separe **fato observado**, **inferência** e **evidência externa** (API/doc).
- Se você não tiver ferramentas de filesystem/shell, declare isso no início e limite o relatório à
  consistência interna do texto; **não** finja ter verificado código, build ou testes.
- Se algo não for verificável no ambiente (aparelho S24U, TalkBack real, qualidade de modelo local,
  status do proxy em produção, análise jurídica/LGPD/Play), marque **NÃO VERIFICÁVEL** e diga o que
  seria necessário para verificar. Não especule nem invente números.
- Seja criterioso e adversarial. Se o plano estiver correto em um ponto, confirme com evidência. Se
  estiver errado, refute com evidência e proponha a correção. Não elogie nem critique por estilo.
- Leia `AGENTS.md` antes de qualquer coisa. Respeite idioma (relatório em pt-BR; identificadores de
  código em inglês) e regras de privacidade.
- Ao rodar builds/testes, use apenas verificações; evite comandos destrutivos ou alteração de
  configuração/dados. Registre duração, resultado, falhas/flakes. Não commite nada.

**Leituras obrigatórias iniciais.**

- `docs/PLANO_REFORMULACAO_COACH_LIVRE_2026-12-23.md` (plano auditado — leia inteiro).
- `AGENTS.md`, `README.md`.
- `docs/PRD_IA_COACH.md`, `docs/PRD_COACH_CHAT.md`, `docs/PRD_IA_LOCAL.md`.
- ADRs: `0051`, `0056`, `0057`, `0063`, `0073`, `0074`, `0078`, `0081`, `0084` e correlatos
  (`0002`, `0004`, `0023`, `0024`, `0029`, `0030`, `0034`, `0039`, `0049`, `0085`, `0087`, `0091`,
  `0095` etc. conforme necessidade).
- `docs/ARCHITECTURE.md`, `docs/DATA_MODEL.md`, `docs/PRIVACY.md`, `docs/SPORTS_SCIENCE.md` (§7, §8,
  §9, §13, §14 e regras de segurança citadas), `docs/PRODUCT.md`, `docs/COMMUNICATION.md`,
  `docs/DESIGN_SYSTEM.md`, `docs/TESTING.md`, `docs/PROGRESS.md` (topo e últimas sessões),
  `docs/ROADMAP.md`, `docs/DECISIONS.md`.
- Código principal: `core/domain/.../coach/*` (em especial `FreeInputParser.kt`,
  `CoachResponseValidator.kt`, `CoachOpenAnswer.kt`, `CoachChatBubbles.kt`, `CoachFactPack.kt`,
  `CoachFreeAnswerPrompt.kt`, `CoachRunAnalysisPackBuilder.kt`, `CoachApplyWorkoutPackBuilder.kt`,
  `CoachRunAnalysis.kt`, `RunSplitCalculator.kt`, `CoachStagePackBuilder.kt`),
  `core/coach-contract/.../*`, `core/data/.../coach/*`, `core/data/.../db/*` (entidades, DAOs,
  `MeuCoachDatabase` v33, migrações), `core/data/.../repository/*`, `app/src/main/kotlin/com/meucoach/
  app/coach/*` e `app/coach/litert/*`, `app/ui/coach/*` (`CoachViewModel.kt`, `CoachOpenFlow.kt`,
  `CoachScreen.kt`, `CoachChatComponents.kt`, `CoachFeedWindow.kt`, `CoachRunAnalysis*`,
  `CoachApplyWorkout*`, `CoachNarrativeLoader.kt`, `CoachHistoryCard.kt`, etc.),
  `app/src/main/kotlin/com/meucoach/app/di/*`, `app/build.gradle.kts`, `gradle/libs.versions.toml`,
  `install.sh`, `infra/coach-proxy/**`.
- Testes: `core/domain/src/test/.../coach/*`, `core/data/src/test/...`, `app/src/test/.../coach/*`,
  `app/src/debug/.../coach/eval/*`, `core/coach-contract/src/test/**`, `infra/coach-proxy/src/test/**`.

**Verificações mínimas obrigatórias.**

1. **Estado do repositório:** `git rev-parse HEAD`, `git status --short`, `git log --oneline -10`.
   Registre os arquivos novos/não rastreados relevantes (o plano e este prompt).
2. **C-01..C-14:** confira cada alegação diretamente no código/docs; para cada uma produza veredito +
   evidência (arquivo/linha/comando). Não aceite números do plano sem conferir (ex.: 4.096 tokens está
   no PRD/ADR 0084, não em medição sua; 6.096? etc.).
3. **Contrato atual x novo:** compare `CoachSystemPrompts.kt` (incluindo o hardcode “Rafael” e
   `VERSION = 4`), `CoachResponseSchemas.kt`, `CoachFreeAnswerPrompt.kt`, `CoachResponseValidator.kt`,
   `FreeInputParser.kt`, `CoachOpenFlow.kt`, `CoachViewModel.kt`, `RoutingCoachApi.kt`,
   `HttpCoachApi.kt`, `LiteRtCoachApi.kt`, `LiteRtCoachEngine.kt`, `CoachConsentStore.kt` e
   `AppModule.kt` com o que o plano propõe. Procure restrições/dependências que o plano deixou passar
   (ex.: `CoachChatBubbles`, `CoachReferencePolicy`, `CoachNarrativeLoader`, `CoachRunAnalysis*`,
   `CoachApplyWorkout*`, `CoachNextSource`, `CoachReviewSource`, `CoachProgressSource`, `CoachGuardsSource`,
   `CoachIntentSheets`, `CoachChipsSheets`, `CoachQuickReplies`, `CoachRecentTurn`, TTL, exports).
4. **Dados:** liste todas as entidades de `MeuCoachDatabase` (v33) e DataStores/preferências e
   compare com a tabela §4.2 do plano. Aponte qualquer dado ausente ou ferramenta que, do jeito
   descrito, não cobre filtros/paginação/`null`/raw samples/GPS/arquivo bruto. Avalie a garantia de
   read-only e o teste de cobertura de tabelas proposto. Verifique se há dados fora do Room
   (`StartToRunStore`, `CoachLocalSettings`, `CoachConsentStore`, `CoachNewRunStore`,
   `WeatherOptInStore`, `FirstRunTipStore`, `ProfilePhotoStore`, etc.) que precisam entrar.
5. **LiteRT-LM/Context7:** confirme via Context7/documentação primária a existência e a forma de
   `ConversationConfig(tools=…, automaticToolCalling=…)`, `Tool`/`OpenApiTool`/`@ToolParam`,
   `Message.tool`, streaming, `EngineConfig.maxNumTokens`, `Conversation.getTokenCount`/`BenchmarkInfo`
   na linha 0.20.0/0.20.1 (o projeto pina 0.20.1). Diferencie o que é documentado do que só existe em
   versão mais nova. Avalie se o plano mede o suficiente antes de prometer tool calling/contexto.
6. **Viabilidade de tool calling local:** critique o desenho de 6–10 ferramentas em ~700 tokens de
   system+tools, orçamento de 4k, loop de ferramentas, latência, cancelamento, possível conflito
   entre constrained decoding e tools, qualidade do modelo local (1B × E2B × candidatos), fallback
   dois passes/prefetch. Verifique se o gate proposto é mensurável e não apenas retórica. Aponte
   se o plano deveria incluir um benchmark de modelos/modelos candidatos com fontes/licenças atuais.
7. **Segurança/privacidade/normas:** confronte D-01..D-10 com `AGENTS.md` §3.4/§5, ADR 0029
   (hidratação), ADR 0078/0084, `SPORTS_SCIENCE.md` e `PRIVACY.md`. Avalie:
   - remover o consentimento v4/TTL/token/proxy é aceitável para dados de saúde locais? Quais
     salvaguardas mínimas (export/delete/reset, logs, acesso ao modelo, anúncio de IA, Play Data
     Safety, LGPD) o plano deveria manter ou acrescentar?
   - a nova política de escopo (conversar sobre força/nutrição/dor/lesão como educação, sem
     diagnóstico/tratamento/liberação) é segura? O que deve ser explicitamente proibido para não
     virar prescrição médica/nutricional ou incentivo a risco? O plano é honesto sobre os trade-offs?
   - o plano mantém autoridade do motor e escrita via confirmação; isso é coerente com o pedido e
     com os riscos? O que falta para “propor ajustes” (ex.: abrir fluxo existente a partir da fala)
     sem criar escrita pelo modelo?
   - modelo default só local: o que acontece em aparelho sem modelo/almacenamento/RAM, outro usuário,
     modelo 1B? Falta decisão/UX?
8. **Testes e remoção de legado:** verifique a estratégia de testes por fatia, critérios de eval,
   risco de apagar dezenas de testes/contratos (Kover, TESTING/PROGRESS), cobertura de regressões de
   Hoje/Tendências/Corridas/Story, acessibilidade/200%/TalkBack, migração v34 aditiva + cadeia 1→34,
   export/delete/reset, ausência de rede no novo fluxo, logs sem payload. Aponte qualquer gate
   ausente ou inobservável.
9. **Sequência e economia de fatias:** critique CL-00..CL-09: dependências, o que poderia ser
   paralelo, o que está grande demais para uma sessão, o que deveria ser spike/gate antes de UI,
   qual a ordem de remoção do legado (evitar manter duas rotas por muito tempo), como validar
   `CoachModelCatalog`/default e como fazer rollback. Proponha uma ordem revisada se necessário.
10. **Buracos e omissões:** procure o que o plano não menciona e deveria: ex.: `CoachReferencePolicy`,
    privacidade de `traceJson` (que dados ficam no banco), tamanho de mensagens/persistência,
    cancelamento/back, teclado/IME/rolagem, notificações/reminders, importação em paralelo, múltiplos
    usuários/perfil, export/import de histórico, backup Android, acessibilidade, i18n, limites de
    armazenamento, licença do modelo, homologação de aparelhos, medição de custo/energia, política de
    resposta a prompt injection, comportamento quando o modelo inventa mesmo com ferramentas.

**Perguntas específicas que o relatório deve responder explicitamente:**

- O plano realmente remove as amarras ou há “amarras novas” (ex.: orçamento de contexto rígido,
  ferramentas limitadas, prompt que ainda manda “usar só fatos”, falta de memória, remoção de
  números gerais)? Quais?
- “Acesso irrestrito a todos os dados” está suficientemente definido? O mapeamento §4.2 está
  completo? Dados brutos/GPS/arquivos e dados fora do Room foram tratados? O desenho de ferramentas
  é a melhor opção para 4k tokens ou há algo mais adequado?
- Tool calling no LiteRT-LM 0.20.1 é viável/confiável com o modelo atual? O plano precisa de outro
  modelo/runtime/fallback? O que deve ser medido no spike para go/no-go?
- As decisões D-01..D-10 são todas necessárias, coerentes e suficientemente justificadas? Alguma
  deveria ser rejeitada ou reformulada? Alguma decisão importante falta?
- O plano cumpre `AGENTS.md` e o processo do projeto (ADR, fatias, TDD, TTL/export/delete, sem
  destructive migration, sem dependência injustificada, sem dados reais)? Se não, o que precisa
  mudar antes do aceite?
- O plano pode ser aprovado para começar por CL-00/CL-01? Quais são os P0 bloqueantes antes de
  escrever código?

**Formato obrigatório do relatório final (`docs/AUDITORIA_PLANO_COACH_LIVRE_2026-12-23.md`):**

1. **Cabeçalho:** data, commit/HEAD auditado, ambiente (SO/JDK/Android SDK), comandos executados
   com resultado/duração, o que não foi possível executar/verificar.
2. **Veredito executivo:** o plano é aprovado, aprovado com ressalvas ou rejeitado? Quais são os 3–5
   pontos mais importantes que a auditoria altera?
3. **Tabela de verificação de C-01..C-14:** ID, alegação resumida, veredito
   CONFIRMADO/PARCIAL/REFUTADO/NÃO VERIFICÁVEL, evidência (arquivo/linha/comando/URL) e correção.
4. **Avaliação do plano por seção:** §1..§14; aderência ao pedido, viabilidade, completude,
   coerência normativa, riscos; aponte erros, exageros, ambiguidades e omissões com evidência.
5. **Avaliação das decisões D-01..D-10:** para cada uma, aceitar/ajustar/rejeitar com justificativa
   (produto, engenharia, segurança, privacidade, ciência, AGENTS/ADR).
6. **Avaliação técnica específica:** LiteRT/tool calling/contexto, cobertura de dados, validação/
   grounding, memória/persistência/v34, UI/acessibilidade, testes/eval, remoção de legado.
7. **Achados novos e riscos não cobertos (`N-01...`):** severidade, evidência, impacto, recomendação.
8. **Respostas diretas às perguntas específicas** acima.
9. **Plano priorizado revisado (P0/P1/P2 ou ajustes a CL-00..CL-09):** com critérios de saída
   mensuráveis e o que depende de decisão do usuário 0 antes de codar.
10. **Itens NÃO VERIFICÁVEIS:** lista e o que seria necessário para verificar cada um.
11. **Checklist de reprodução:** comandos e caminhos usados, para uma terceira LLM repetir.
12. **Veredito final:** o plano está confiável para orientar a implementação? O que precisa ser
    corrigido/atualizado antes de criar o ADR 0097 e iniciar CL-01?

**Critério de qualidade do seu relatório.** Toda afirmação factual precisa de evidência; todo
veredito precisa de justificativa; toda discordância precisa de evidência contrária; toda omissão
relevante precisa de impacto e recomendação; toda limitação precisa ser explícita. Não invente
testes, medições, referências ou APIs.

**Comece agora.** Leia o plano auditado e as leituras obrigatórias, execute as verificações que o
ambiente permitir, produza o relatório no formato acima e devolva no chat um resumo executivo com o
caminho do arquivo criado.
