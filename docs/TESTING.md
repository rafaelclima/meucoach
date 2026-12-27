# TESTING.md — MeuCoach

**Versão:** 1.104 · **Data:** 26/12/2026 · CP-04a2: cliente HTTP do app `DeepSeekLivreClient` (`HttpURLConnection` + `org.json`, request `{"messages":[...]}` canônico, leitura NDJSON estrita, timeouts/deadline/cancelamento e falhas tipadas sem corpo/token) e `DeepSeekCoachLivreEngine` atrás de `CoachLivreAnswerEngine` com loop nativo de function calling (contexto `CloudContextPlanner`, validação `CoachToolArguments`, passback verbatim/`CloudPassback`, gateway read-only em ordem, tetos 8 chamadas/4 rodadas+resposta final/deadline compartilhado, trace D-11, `factsTruncated`, seam `CoachLivreFinalTurnGate` com buffer e um `TextDelta` final, `Done.provenance` proxy + model do `done`, erros mapeados sem estender `CoachLivreErrorKind`); `CoachLivreResultRenderer` extraído do engine local sem mudança de comportamento; engine/cliente fora do DI/controller/ViewModel/UI (default LOCAL preservado) — evidência atualizada para **4.746 `@Test`** no escopo canônico (+38 em `app` 2.364→2.402; `core:domain` 1.736, `core:data` 387, `core:model` 75, `core:coach-contract` 30 e proxy 116 inalterados) — novos `DeepSeekLivreClientTest` (11: request canônico/headers/corpo exato, NDJSON fragmentado/vazio com múltiplas tool calls e `arguments` verbatim, `done` usage/model/finish_reason, acúmulo de `tool_calls`, `error` tipado, malformados sem vazamento, HTTP 400/401/413/429/502/503/504 sem corpo/token em resultado/log, timeout/deadline, IO/conexão recusada, cancelamento fechando stream rápido, config vazia sem rede), `DeepSeekCoachLivreEngineTest` (25: sem tool/proveniência real, uma tool, texto de rodada de tool nunca emitido, tools encadeadas/paralelas em ordem, inválidos/desconhecidos/JSON inválido sem execução com erro estruturado contado no limite e correção, teto de 8 chamadas, 4 rodadas + resposta final e erro sem `Done` se insistir, deadline incluindo HTTP, timeout, cancelamento em request/tool, página truncada/corte de fatos, trace D-11, finish reasons anormais, falhas do cliente, `CONTEXT_OVERFLOW` sem rede, `BUSY`, buffer sem texto antes do fim, seam com `usableFacts` sem falhas, logs estruturais sem payload, `warmUp`/`cancel`, integração com servidor HTTP falso) e `DeepSeekLivreWiringTest` (2: engine/cliente fora de `CoachViewModel`/`CoachLivreChatController`; `BuildConfig` sem `DEEPSEEK_API_KEY`); teste focado (`--rerun-tasks`) verde em 1m15s, `:app:detekt` 2s, `spotlessCheck` 5s, `:app:assembleDebug` 19s, `check` 3m19s (226 tarefas, lint/Kover/FIT 93,01% verdes) e `check_docs` OK; sem proxy/contrato/domínio/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e goldens 207 inalterados. **Versão anterior:** 1.103 · **Data:** 26/12/2026 · CP-04a1: interface `CoachLivreAnswerEngine` com `Done` carregando `CoachProvenance` real do motor que respondeu, `CoachLivreEngine` local implementando-a sem mudar comportamento, controller/ViewModel/DI dependendo da interface e persistindo `event.provenance` (sem derivação fixa) — evidência atualizada para **4.708 `@Test`** no escopo canônico (+3 em `app` 2.361→2.364; `core:domain` 1.736, `core:data` 387, `core:model` 75, `core:coach-contract` 30 e proxy 116 inalterados) — `CoachLivreEngineTest` +1 (implementa a interface e `Done.provenance` local com `backend.modelId`), `CoachLivreChatViewModelTest` +1 (fake emite `Done` com `proxy`/`deepseek-flash` e o turno `CHAT` persistido/reaberto guarda exatamente essa proveniência) e `CoachLivreProvidersTest` +1 (provider entrega o engine local como `CoachLivreAnswerEngine`); `./gradlew :app:testDebugUnitTest` focado verde (flake pré-existente `explicar a semana e revisao anexam plano e semana fechada deterministicos` provado isolado, sem retoque de assert), `check` (2m19s), `spotlessCheck`, `:app:assembleDebug` e `check_docs` verdes; sem proxy/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência, sem chamada de nuvem e goldens 207 inalterados. **Versão anterior:** 1.102 · **Data:** 26/12/2026 · CP-03: rota `POST /api/v1/coach/livre/chat` no proxy `infra/coach-proxy` (streaming NDJSON, DeepSeek-only, auth `X-Coach-Token`, servidor fixa `model`/15 tools canônicas/`tool_choice:auto`/`thinking disabled`/`max_tokens`/`temperature`/`stream_options.include_usage`, validação estrita do app/denylist explícita/limites derivados do contexto 32k+tools+envelope, rate limit por rodada+`Retry-After`, timeouts de inatividade/total por request, parser SSE com `usage` no último chunk e 6 `finish_reason`, cancelamento propagado, teto de custo/tokens DP-20, budget/logs estruturais sem payload) — evidência atualizada para **4.705 `@Test`** no escopo canônico (+49 no proxy: 67→116; `app` 2.361, `core:domain` 1.736, `core:data` 387, `core:model` 75, `core:coach-contract` 30 inalterados; `CoachLivreCloudContractTest` ganhou assert do fechamento `}}` do `done` sem novo `@Test`) — novos `LivreChatConfigTest` (6), `LivreChatRequestTest` (9), `LivreUpstreamParserTest` (11) e `LivreChatRouteTest` (23) cobrem auth/401, rate limit 429+`Retry-After`, validação/denylist/limites de mensagens/tool calls/contexto/corpo, corpo upstream canônico sem `top_p`/`response_format`/extensões, NDJSON com primeiro evento antes do fim do upstream, SSE fragmentado/tool calls paralelas/`usage` último chunk/`reasoning_content` descartado, todos os `finish_reason`, erros/timeout sem vazar corpo/cabeçalho/chave, cancelamento por desconexão (inclusive upstream ocioso), custo/cache/budget/logs sem payload e health/rotas legadas intactos; `./gradlew -p infra/coach-proxy test --no-parallel` verde (116 testes; `--rerun-tasks` 7–10s), `:core:coach-contract:check` verde (30 testes, detekt/Kover), `spotlessCheck` e `check_docs`/`git diff --check` verdes; sem app/schema/motor/`SPORTS_SCIENCE`/`install.sh`/dependência e sem chamada paga; deploy/smoke seguem CP-08. **Versão anterior:** 1.101 · **Data:** 26/12/2026 · CP-02: contrato puro da nuvem (prompt/schema, planejador de contexto, passback, NDJSON e fatos) — evidência atualizada para 4.656 `@Test` no escopo canônico (+25: `core:coach-contract` 21→30 e `core:domain` 1.720→1.736; `app` 2.361, `core:data` 387, `core:model` 75, proxy 67 inalterados) — `CoachLivreCloudContractTest` (+9) e `CloudContextPlannerTest` (6), `CloudMessagesTest` (5), `CloudFactsTest` (2), `CloudContractDomainTest` (3) cobrem prompt de nuvem sem nome/local-only, `cloudToolsJson()` das 15 tools (`additionalProperties:false`, sem `strict`), anti-drift schema↔`CoachLivreToolSpec`↔`CoachToolArguments`, NDJSON `text_delta|tool_calls|done|error`, orçamento calibrável/snapshot no fim/corte oldest-first/pergunta nunca cortada/resumo contexto-nunca-fato, passback `tool_calls` verbatim e fatos de grounding; `CoachLivreContractTest` recalcula fingerprint. Gates `:core:coach-contract:check`, `:core:domain:check` (Kover ≥85%, detekt, FIT 93,01%), `spotlessCheck`, proxy 67 testes e `check spotlessCheck :app:assembleDebug` verdes; sem schema/motor/UI/rede/dados reais; goldens 207 inalterados. **Versão anterior:** 1.100 · **Data:** 26/12/2026 · Hoje: destaque do check-in na prontidão (UI): evidência atualizada para 4.631 `@Test` no escopo canônico (+3 em `app` 2.358→2.361; `core:domain` 1.720, `core:data` 387, `core:model` 75, `core:coach-contract` 21, proxy 67 inalterados) — `TodayCheckInEntryTest` (+2 líquidos, 6→8: pill “Check-in pendente” + bloco `accentSoft` com ícone, título “Falta o check-in de hoje” e corpo/cópia de consequência, `McSecondaryButton` de largura total “Fazer check-in” (48 dp) sem seta e callback; ausência da pill/bloco com check-in salvo; estado sem dados com o mesmo bloco “Sem dados” e botão `readiness-check-in`; alcançável e clicável em 200%) e `TodayColorRolesTest` +1 (título `textPrimary` e corpo `textSecondary` do bloco com AA sobre `accentSoft` nas duas marcas). Goldens `today-checkin-pending-{dark,light,narrow-200-dark}` regravados após revisão visual; total 207 goldens (os demais permanecem bytes-idênticos porque o estado base tem check-in salvo). Sem schema, motor, LLM, rede ou dados reais. **Versão anterior:** 1.99 · **Data:** 25/12/2026 · Tendências: Comparar períodos — emenda ao ADR 0098 (§6.1): evidência atualizada para 4.628 `@Test` no escopo canônico (+9 sobre os 4.619 da árvore mista: `app` 2.350→2.358, `core:domain` 1.719→1.720; demais inalterados) — `PeriodComparisonCalculatorTest` +1 (taxa semanal suprimida com janela observável curta) e asserts de exposição/comparabilidade; `PeriodComparisonFormatTest` +3 (resumo determinístico só com métricas comparáveis, cobertura de distância sem delta, direção pelo delta exibido); `PeriodComparisonViewModelTest` +1 (janela de 24 meses com mês selecionado fora dela) e seleção cronológica A≤B sem troca de slots; `PeriodComparisonScreenTest` +1 (mês único sem auto-comparação nas tabelas) e picker com mês do outro slot desabilitado e meses sem corridas marcados; `PeriodComparisonScreenshotTest` +3 goldens (`period-comparison-evolution-light`, `period-comparison-economy-light`, `period-comparison-narrow-200-top-dark`) e os 7 goldens de comparação regravados após revisão visual um a um; total 207 goldens. Sem schema, motor, LLM, rede ou dados reais. **Versão anterior:** 1.98 · **Data:** 25/12/2026 · Coach Livre — sono em horas e minutos: evidência atualizada para 4.619 `@Test` no escopo canônico (+1 em `app` 2.349→2.350; `core:data` 387, `core:domain` 1.719, `core:model` 75, `core:coach-contract` 21, proxy 67 inalterados) — +1 em `CoachLivreEngineTest` (digest de `get_health` formata sono em horas:minutos: 407 min→`6h47`, 420→`7h`, 45→`45 min`, sem minutos totais nos fatos), assert existente do digest atualizado para `sono 7h`, assert da regra de sono no prompt em `CoachLivreContractTest` com fingerprint recalculado e teto `SPEAKER_SYSTEM_MAX` 680→700 (medido 698 est. com nome; passe 2 em 4.070 ≤ 4.096). Goldens 204 mantidos, nenhum alterado. Sem schema, motor, UI, rede ou dados reais. **Versão anterior:** 1.97 · **Data:** 25/12/2026 · Coach Livre — check-in acessível (`get_health` em digest + ordem + consulta garantida): evidência atualizada para 4.618 `@Test` no escopo canônico (+6 em `app` 2.343→2.349; `core:data` 387, `core:domain` 1.719, `core:model` 75, `core:coach-contract` 21, proxy 67 inalterados) — +6 em `CoachLivreEngineTest` (fatos de `get_health` em linhas rotuladas com os campos do check-in, mais recente primeiro e sem JSON cru; pergunta de check-in força `get_health` de hoje quando o planner pula; pergunta de saúde sem dia força a janela dos últimos 7 dias; data citada alarga a janela e a página de saúde; pergunta sem intenção de saúde não força; consulta já feita não duplica), `RoomCoachDataGatewayTest` atualizado para `get_health` mais recente primeiro (página padrão traz o check-in de hoje, sem `@Test` novo) e asserts de descrição/fingerprint em `CoachLivreContractTest` (sem `@Test` novo). Goldens 204 mantidos, nenhum alterado. Sem schema, motor, UI, rede ou dados reais. **Versão anterior:** 1.96 · **Data:** 25/12/2026 · Tendências: Comparar períodos (ADR 0098): evidência atualizada para 4.612 `@Test` no escopo canônico (+45: `app` 2.312→2.343, `core:domain` 1.705→1.719; `core:data` 387, `core:model` 75, `core:coach-contract` 21, proxy 67 inalterados) — novos `PeriodComparisonCalculatorTest` (14), `PeriodComparisonFormatTest` (9), `PeriodComparisonViewModelTest` (5), `PeriodComparisonScreenTest` (9), `PeriodComparisonScreenshotTest` (7 goldens novos) e +1 em `TrendsScreenTest` (entrada); asserts de `R-TRENDS-01` em `ExplanationCatalogTest`; 6 goldens de Tendências regravados (`trends-{dark,light}`, `trends-{efficiency,readiness,volume}-dark`, `trends-weekly-review-narrow-dark`) após revisão visual; total 204 goldens. Sem schema, motor, LLM, rede ou dados reais. **Versão anterior:** 1.95 · **Data:** 25/12/2026 · Coach Livre (pace em min:seg/km nos digests e no prompt do falante): evidência atualizada para 4.567 `@Test` no escopo canônico (sem `@Test` novo — asserts atualizados; `app` 2.312, `core:coach-contract` 21, `core:domain` 1.705 inalterados) — digests de atividades e do plano apresentam o pace somente como relógio (ex.: `8:20/km`, via `PlanDigest.clockPace` compartilhado; equivalência em segundos removida dos fatos a pedido do usuário — inútil a corredor e desperdício de prompt); prompt do falante ganha a regra de formato `min:seg/km` com fingerprint do contrato Livre recalculado e teto `SPEAKER_SYSTEM_MAX` revisado de 650 para 680 (medido 669 estimados; adendo no plano §4.3). Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.95 · **Data:** 25/12/2026 · Bottom bar compacta (revisão do ADR 0096 §6): evidência atualizada para 4.567 `@Test` no escopo canônico (sem novo `@Test`; `app` 2.312 e demais módulos inalterados) — `BottomBarScreenshotTest` atualiza o piso de altura para 56 dp com guarda de faixa 56–60 dp antes do inset (falhou com os 72 dp antigos), margem inferior de 12 dp (8 dp encostava no handle de gestos do S24U; voltou a 12 dp em 25/12/2026) e mantém alvos ≥48 dp, labels visíveis e 200% sem sumir; 7 goldens regravados após revisão visual (`bottom-bar-{dark,light,narrow-200-dark}`, `tour-components-{dark,light}`, `tutorial-3-{dark,light}`; 197 no total); a revisão plena de acessibilidade (quebra de palavra/altura em 200%, TalkBack, validação manual) fica explicitamente em segundo plano para reavaliação futura a pedido do usuário 0. **Versão anterior:** 1.94 · **Data:** 25/12/2026 · Coach Livre (digest do plano com marcadores temporais + próxima sessão a partir de hoje): evidência atualizada para 4.567 `@Test` no escopo canônico (+1 em `app` 2.311→2.312; demais módulos inalterados) — `CoachLivreEngineTest`: asserts acrescidos no teste do digest do plano (sessões marcadas passado/futuro contra o snapshot e linha “a partir de hoje” com a primeira sessão não passada) e +1 teste novo (semana só com sessões passadas rende “nenhuma sessão restante nesta semana” em vez de deixar o speaker eleger uma sessão passada como próxima). Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.93 · **Data:** 25/12/2026 · Coach Livre (digest do plano + consulta garantida ao plano): evidência atualizada para 4.566 `@Test` no escopo canônico (+4 em `app` 2.307→2.311; demais módulos inalterados) — +4 em `CoachLivreEngineTest` (fatos de `get_plan` renderizam como linhas digest com todas as sessões alcançáveis, sem JSON cru cortado pelo cap; pergunta com intenção de plano cujo planner nunca chamou `get_plan` recebe uma consulta determinística antes da fala; pergunta sem intenção de plano não força a consulta; consulta já feita pelo planner não é duplicada). Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.92 · **Data:** 25/12/2026 · CL-09 (digest com pace formatado mm:ss): evidência atualizada para 4.562 `@Test` no escopo canônico (+1 em `app` 2.306→2.307; demais módulos inalterados) — +1 em `CoachLivreEngineTest` (digest de `search_activities` carrega o pace também formatado pelo engine, ex.: `pace 300 s/km (5:00/km)`, para remover a conversão que o speaker errava). Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.91 · **Data:** 25/12/2026 · CL-09 (digest com FC máxima + piso de limite para comparação com 2+ datas): evidência atualizada para 4.561 `@Test` no escopo canônico (+3 em `app` 2.303→2.306; demais módulos inalterados) — +3 em `CoachLivreEngineTest` (digest de `search_activities` carrega `FC máx` para a resposta não rotular a média como máxima; pergunta com 2+ datas citadas eleva o limite da busca ao dobro das datas distintas (teto `GatewayPagination.MAX_LIMIT`); pergunta com 1 data mantém o limite do planner). Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.90 · **Data:** 24/12/2026 · CL-09 (desbound determinístico de janela para perguntas de última corrida): evidência atualizada para 4.558 `@Test` no escopo canônico (+4 em `app` 2.299→2.303; demais módulos inalterados) — +4 em `CoachLivreEngineTest` (janela limitada do planner é desboundada em `search_activities`/`get_training_history` quando a pergunta pede a última corrida/treino sem citar datas; pergunta de ontem sem wording de última mantém a janela; datas citadas têm precedência sobre o desbound); a guarda “sem datas mantém a janela” foi repurposeada para pergunta sem datas nem última corrida (mesmas assertivas de janela, nome/pergunta ajustados — a expectativa anterior ficou obsoleta com a nova regra medida no r35, registrado no PROGRESS). Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.89 · **Data:** 24/12/2026 · CL-09 (alargamento determinístico de janela para datas citadas + harness expandido): evidência atualizada para 4.554 `@Test` no escopo canônico (+5 em `app` 2.294→2.299; demais módulos inalterados) — +5 em `CoachLivreEngineTest` (janela de um dia do planner é alargada para cobrir as datas citadas na pergunta em `search_activities` e `get_training_history`; janela que já cobre as datas fica intacta; pergunta sem datas citadas mantém a janela do planner; datas textuais "20 de dezembro" também alargam); harness debug expandido de 22 para 50 cenários sintéticos (T1–T20 ferramentas/dados + V1–V8 conversa) sem `@Test` JVM novo por ser debug-only/on-device. Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.88 · **Data:** 24/12/2026 · CL-09 (fatos só-digest e normalização de buscas do planner): evidência atualizada para 4.549 `@Test` no escopo canônico (+3 em `app` 2.291→2.294; demais módulos inalterados) — +3 em `CoachLivreEngineTest` (busca vazia alimenta hint de alargamento no round seguinte; modalidade não pedida é removida da query antes de executar; modalidade pedida na pergunta é mantida); o teste do hint de remoção de modalidade foi removido por ficar obsoleto com a remoção determinística (saldo +3 líquido sobre a 1.87). Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.87 · **Data:** 24/12/2026 · CL-09 (fatos do speaker com ordenação e item mais recente): evidência atualizada para 4.546 `@Test` no escopo canônico (+1 em `app` 2.290→2.291; demais módulos inalterados) — +1 em `CoachLivreEngineTest` (bloco de lista de atividades marca o item mais recente por data, calculado pelo app e não pela posição; o mesmo teste também trava a nota de ordenação por data no prompt do speaker). Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.86 · **Data:** 23/12/2026 · CL-09 (enums do planner na gramática): evidência atualizada para 4.545 `@Test` no escopo canônico (+1 em `core:domain` 1.704→1.705; demais módulos inalterados) — +1 em `ContextWindowPlannerTest` (os enums de `sport`/`modality`/`status`/`bucket`/`kind` no schema do passe 1 são exatamente os dos tipos validados `Sport`/`ActivityModality`/`RaceStatus`/`SeriesBucket`/`CalculateKind`, guardando a deriva entre contrato e domínio; teto `PLANNER_FIXED_MAX` revisado 1400→1500 com medição de 1465 estimados), asserts acrescidos em `CoachLivreContractTest` (sem `@Test` novo). Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.85 · **Data:** 23/12/2026 · CL-09 (1ª fatia: harness de fidelidade on-device + retry do planner): evidência atualizada para 4.544 `@Test` no escopo canônico (+1 em `app` 2.289→2.290; demais módulos inalterados) — +1 em `CoachLivreEngineTest` (chamada inválida do planner volta como hint field-named no round seguinte e executa a correção, em vez de falar sem fatos), asserts acrescidos em `ContextWindowPlannerTest` (âncoras ontem/segunda do snapshot, sem `@Test` novo); harness debug `LiteRtCl09EvalActivity` (gateway sintético + 8 cenários com scoring determinístico) sem `@Test` JVM por ser debug-only/on-device. Goldens: 197 mantidos, nenhum alterado. **Versão anterior:** 1.84 · **Data:** 23/12/2026 · Correção on-device do Coach Livre (diagnóstico via adb do passe 1 que falhava em toda pergunta): evidência atualizada para 4.543 `@Test` no escopo canônico (+2 em `app` 2.287→2.289; `core:domain` 1.704, `core:data` 387, `core:coach-contract` 21, `core:model` 75, proxy 67 inalterados) — +2 em `CoachLivreEngineTest` (o 2º round do planner envia só o delta de fatos na conversa persistente, sem reenviar schema/prompt inteiros; falha de inferência do planner depois de fatos coletados degrada para falar com esses fatos em vez de erro seco) e asserts estruturais acrescidos em `CoachLivreContractTest` (sem `@Test` novo: o `required` do item do schema fica fora de `properties` e `limit`/`weeks` carregam `minimum`/`maximum` 1–20 na gramática; fingerprint do contrato recalculado). Goldens: 197 mantidos, nenhum alterado (sem mudança de UI). **Versão anterior:** 1.83 · **Data:** 23/12/2026 · CL-08 do plano v0.3 §7 (fatia local; proxy/token mantidos até o soak de D-05/D-13): evidência atualizada para 4.541 `@Test` no escopo canônico (−566: `app` 2.606→2.287, `core:domain` 1.942→1.704, `core:data` 396→387; `core:coach-contract` 21, `core:model` 75, proxy 67 inalterados) — remoção das amarras legadas com inventário nominal no PROGRESS: suítes apagadas por testarem só as amarras (`FreeInputParserTest`, as 5 de validador/`CoachPromptBuilderTest`/`CoachReviewPromptBuilderTest`/`CoachOpenAnswerTest`/`CoachSessionAnswerTest`/`CoachProgressAnswerTest`/`CoachSessionReferenceTest`/`CoachRunAnalysisPackBuilderTest`/`CoachApplyWorkoutPackBuilderTest` no domínio; `CoachLocalAnalysisAdapterTest`/`CoachLocalPromptsTest`/`LiteRtCoachApiTest`/`CoachConsentStoreTest`/`CoachNewRunStoreTest`/`CoachReferencePolicyTest`/`CoachHistoryTest`/`CoachExplanationCardTest`/`CoachOpeningLabelsTest`/`CoachNextLabelsTest`/`CoachCheckInLabelsTest`/`CoachFallbackLabelsTest`/`CoachHeaderStatusTest`/`CoachCollapsibleAnswerTest`/`CoachApplyWorkoutScreenTest` no app), `CoachViewModelTest` reescrita (122→8: tip de primeira abertura, apagar conversa e a máquina de replan), `CoachScreenTest` reescrita (94→11: pickers/sugestão/diff/undo do replan, engrenagem e tip na tela livre), trechos legados removidos de `CoachLivreChatViewModelTest` (flag-off e “IA legada não chamada”, substituídos pelo gate observável de não-rede por reflexão dos construtores + envio livre longo sem recusa já coberto), `CoachMemoryRepositoryTest` (19→10: escritores legados removidos, semeadura via DAO, CHAT/D-06 intactos), `CoachRunAnalysisCardTest`/`CoachApplyWorkoutCardTest`/`CoachBubbleCardsTest` atualizados para cards determinísticos sem narrativa/facts, `ContentVocabularyUiTest` sem os sweeps dos labels removidos, `RoomCoachLastRunSourceTest`/`RoomCoachTodayWorkoutSourceTest` com a privacidade reancorada nas sections determinísticas, `DataManagementViewModelTest` sem o consentimento exportado e `CoachModelCatalogTest`/`FileCoachModelStoreTest` com o default E2B. Goldens: 197 mantidos (os 3 de `coach-run-analysis-*` regravados após revisão visual um a um — sai o bloco de narrativa legada, entram só as sections determinísticas). **Versão anterior:** 1.82 · **Data:** 23/12/2026 · CL-06 do plano v0.3 §7 (migração dos fluxos especiais/anexos determinísticos do Coach Livre): evidência atualizada para 5.107 `@Test` (+16 no escopo canônico, todos em `app` 2.606; `core:domain` 1.942, `core:data` 396, `core:coach-contract` 21, `core:model` 75, proxy 67) — novo `CoachLivreAttachmentMatcherTest` (4: quick prompts fixos e equivalentes livres claros casam com o anexo certo; outro tema, branco e pergunta ambígua de dois temas não ganham anexo), `CoachLivreChatViewModelTest` (+7: quick prompt/pergunta livre com anexo determinístico de última corrida, briefing de hoje, explicação da semana, revisão e progresso com paridade de números com o legado e sem chamar a IA legada; sem corrida vira ausência honesta com a resposta continuando; pergunta de outro tema sem anexo e sem recusa; erro do modelo limpa o anexo e o retry recarrega anexo+resposta sem novo `YOU`; retry do anexo carrega dado chegado depois do vazio) e `CoachLivreScreenTest` (+5: anexo uma vez sob a resposta persistida sem duplicar o `Done` ao vivo; carregando na linha ao vivo; vazio honesto sem fingir dado; erro com retry de 48 dp do anexo; cancelado sem anexo órfão). Sem golden novo (197 mantidos e verificados): os anexos reusam cards/rótulos já cobertos pelas suítes legadas e o estado sem anexo é idêntico ao anterior. Sem dados reais no CI. **Versão anterior:** 1.81 · **Data:** 23/12/2026 · UI chat-first do Coach Livre (ADR 0097 §2.9; plano v0.3 §7 CL-07, chamada CL-06 pelo ADR §6 — rótulo registrado no PROGRESS): evidência atualizada para 5.091 `@Test` (+23 no escopo canônico, todos em `app` 2.590; `core:domain` 1.942, `core:data` 396, `core:coach-contract` 21, `core:model` 75, proxy 67) — novo `CoachLivreScreenTest` (19, Compose/Robolectric com dados sintéticos e estado mutável no lugar do ViewModel: vazio com saudação do perfil (com/sem nome, sem placeholder) e atalhos Hoje/Tendências sem o feed legado; timeline contínua com divisórias Hoje/Ontem/data no fuso do perfil e horários rolando a `LazyColumn`; “Dados usados” fechado por padrão expandindo ferramenta amigável + contagem + bucket `yyyy-MM` sem id bruto; `Done` ao vivo com trace/truncamento cedendo à mensagem persistida sem duplicar; Preparing/Planning/ConsultingTool amigável sem payload/streaming parcial com Parar de 48 dp; Cancelled e os 5 erros tipados com copy honesta e retry; envio >500 chars e texto de saúde sem recusa nem teto; branco não envia e enviar vira parar durante a resposta; quick prompt natural fixo e “Ajustar semana” abrindo o sheet determinístico de replan; apagar conversa com confirmação; resumo `CHAT_SUMMARY` como contexto distinto; `livreState=null` mantendo a tela legada; auto-scroll inicial para a última mensagem; semântica/`liveRegion`/alvos de 48 dp; markdown leve (negrito/título/lista/código) e marcador não fechado literal; rótulos de ferramenta/dia/período/contagem/saudação), `CoachLivreScreenshotTest` (3 goldens novos `coach-livre-{empty-dark,conversation-light,conversation-200-dark}`, revisados visualmente; 197 no total) e `CoachLivreChatViewModelTest` (+1: `livreActive` só com flag + engine + profiles e nome do perfil no estado). Sem dados reais no CI. **Versão anterior:** 1.80 · **Data:** 23/12/2026 · CL-05 do Coach Livre (ADR 0097): evidência atualizada para 5.068 `@Test` (+19 no escopo canônico: `app` 2.567; `core:domain` 1.942, `core:data` 396, `core:coach-contract` 21, `core:model` 75, proxy 67) — novo `CoachLivreChatViewModelTest` (19, Room em memória + engine fake no padrão do `CoachLivreEngineTest` + dados sintéticos: envio livre longo com palavras-chave sem parser/teto de 500 e `YOU` persistido antes da inferência; `Done` persistido uma vez com trace D-11/provenance local e sem duplicar ao reabrir; `Preparing` visível; ferramenta em execução como “consultando <ferramenta>” sem payload; streaming parcial visível e cancelamento sem persistir parcial/COACH; retry como nova inferência/novo turno sem dedup por hash; `MODEL_UNAVAILABLE`/`CONTEXT_OVERFLOW`/`TIMEOUT`/`INFERENCE`/`BUSY` tipados sem crash; `BUSY` de engine concorrente e segunda mensagem na mesma sessão; histórico de dias anteriores + legado via repositório; `CHAT_SUMMARY` como contexto e nunca fato/trace; snapshot sem nome sem placeholder e com nome/estágio Começo; flag `COACH_LOCAL_ROUTING` desligada mantendo o caminho legado com engine presente; quick prompt/atalho de aplicar sem parser e texto livre não aciona replan; nenhum payload em log). Sem dados reais no CI. **Versão anterior:** 1.79 · **Data:** 23/12/2026 · CL-04b do Coach Livre (ADR 0097): evidência atualizada para 5.049 `@Test` (+10 no escopo canônico: `core:domain` 1.942, `core:data` 396; `app` 2.548, `core:coach-contract` 21, `core:model` 75, proxy 67) e schema Room **v34** aditiva (`chat_turns.traceJson`, `34.json`) — migração dedicada 33→34 com legado preservado e `traceJson` nulo + cadeias existentes estendidas a 1→34 em `MeuCoachDatabaseMigrationTest` (+1), round-trip de turno `CHAT` com trace D-11 (`period` nulo explícito), poda nunca removendo `CHAT`, dedup por hash nulo sem colisão no mesmo dia, resumo `CHAT_SUMMARY` único substituindo o anterior sem colidir com resumo semanal, turno `YOU` livre sem teto de 500 e sem expiração, origem desconhecida filtrada sem quebrar as conhecidas em `CoachMemoryRepositoryTest` (+5), sentinela D-06 e TTL legado em `CoachMemoryPolicyTest` (+1), `CHAT`/`CHAT_SUMMARY` nunca escondidos pelo arquivo em `ChatTurnTest` (+1), `get_chat_history` lendo turno `CHAT` persistido sem vazar o trace ao DTO em `RoomCoachDataGatewayTest` (+1) e export com `traceJson`/texto novo + `deleteAllData` apagando tudo em `UserDataRepositoryTest` (+1, legado com `traceJson` nulo explícito). Sem dados reais no CI. **Versão anterior:** 1.78 · **Data:** 23/12/2026 · CL-04a do Coach Livre (ADR 0097): evidência atualizada para 5.039 `@Test` (+21 no escopo canônico: `app` 2.548; `core:data` 388, `core:domain` 1.940, `core:coach-contract` 21, `core:model` 75, proxy 67) — `CoachLivreEngineTest` (18, engine fake de Conversation: sequência completa planner→validação→gateway→falante com streaming e trace, argumento inválido/desconhecido/tool desconhecida/plano malformado nunca executados, tetos de 8 chamadas/4 rodadas, deadline e cancelamento cooperativo simulados nas ferramentas e no streaming, página truncada e cap cumulativo de fatos sinalizados com corte do mais antigo, trace sem valores crus nem texto de busca, orçamento do planner aplicado sem cortar a pergunta atual, modelo ausente/erro de inferência/overflow/busy como eventos tipados sem crash) e `CoachLivreProvidersTest` (3, wiring CL-02b no DI do app sobre stores reais em Robolectric: snapshots de `get_app_state` mapeados, campos de data ausentes ficam `null` nunca `false`, provider de Começo lê o store). Sem dados reais no CI; o passe com constrained decoding não foi exercitado no aparelho nesta fatia (fake de backend + backend LiteRT compartilhando a criação de engine legada). **Versão anterior:** 1.77 · **Data:** 23/12/2026 · CL-03 do Coach Livre (ADR 0097): evidência atualizada para 5.018 `@Test` (+38 no escopo canônico: `core:domain` 1.940, `core:coach-contract` 21; `core:data` 388, `app` 2.527, `core:model` 75, proxy 67) — `CoachLivreContractTest` (7: prompt do falante sem nome fixo/placeholder e sem JSON, `VERSION` Livre independente da legada 4, fingerprint Livre novo, 15 ferramentas somente leitura com campos do gateway, schema do passe 1 JSON válido) e, em `core:domain/coach/chat` puro, `ContextWindowPlannerTest` (9: orçamento revisto cabe em 4.096 com margem, prompts/schema reais sob os tetos declarados, corte do histórico mais antigo, resumo condicional, pergunta atual nunca cortada, overflow reportado), `CoachToolLoopPolicyTest` (6: sequência de dois passes, tetos 8 chamadas/4 rodadas, deadline e cancelamento cooperativo simulados), `CoachToolArgumentsTest` (9: as 15 ferramentas validadas, ferramenta/campo desconhecidos, tipos/enums/datas ISO/limites do gateway, `kind` de `calculate`, `null` explícito) e `CoachTracePolicyTest` (7: trace fechado ferramenta+contagem+bucket `yyyy-MM`, sem texto de busca/ID/tópico, JSON com `period` nulo explícito). **Versão anterior:** 1.76 · **Data:** 23/12/2026 · CL-02b do Coach Livre (ADR 0097): evidência atualizada para 4.980 `@Test` (+14 no escopo canônico: `core:domain` 1.909, `core:data` 388; `app` 2.527, `core:model` 75, `core:coach-contract` 14, proxy 67) — `CoachGatewayContractsTest` (+4: validação de `SearchActivitiesQuery`/`ActivityQuery`/`ActivitySeriesQuery`/`ChatHistoryQuery` e dos snapshots de `get_app_state`; registro de cobertura sem deferral e `import_jobs.status` como `AGGREGATE_ONLY`) e, em `core:data` com Room em memória e dados sintéticos (rua/esteira/caminhada, laps, blob via `SampleBlobCodec`, alternates, atividade em lixeira, fuso do perfil na virada de dia), `RoomCoachDataGatewayTest` (+10: `search_activities` com filtros/paginação/fuso, `get_activity` com laps/splits/halves/insights/alternates sem segredos, lixeira excluída de busca/detalhe/série, `get_activity_series` por km e 5 min com `null` explícito, `get_chat_history` com busca textual/data/paginação e `get_app_state` com stores falsos injetáveis e agregados de importação sem nome/sha256/erro) e `CoachGatewayCompletenessTest` atualizado (15 métodos, DTOs novos na denylist, nenhuma disposição `DEFERRED_CL02B`). **Versão anterior:** 1.75 · **Data:** 23/12/2026 · CL-02a do Coach Livre (ADR 0097): evidência atualizada para 4.966 `@Test` (+31 no escopo canônico: `core:domain` 1.905, `core:data` 378) — `CoachGatewayContractsTest` (14: paginação/limites/cursor, datas ISO e segunda-feira, `calculate`, `get_knowledge` sobre o `ExplanationCatalog` e o registro de cobertura) e, em `core:data` com Room em memória e dados sintéticos, `RoomCoachDataGatewayTest` (14: uma suíte por ferramenta do núcleo, `null` ≠ 0, fuso do perfil, prova customizada, revisão sem snapshot bruto, lixeira suprimida) e `CoachGatewayCompletenessTest` (3: schema exportado × registro de colunas, campos denylist ausentes dos DTOs e interface somente leitura sem DAO/entidade). **Versão anterior:** 1.74 · **Data:** 22/12/2026 · ADR 0096 (bottom bar em vidro líquido): evidência atualizada para 4.935 `@Test` (+1: `app` 2.527) — `BottomBarScreenshotTest` ganha geometria flutuante (margens de 12 dp laterais/inferior) e captura com backdrop Haze real; goldens `bottom-bar-{dark,light,narrow-200-dark}`, `tour-components-{dark,light}` e `tutorial-3-{dark,light}` regravados após revisão visual (7 no total); mantidos 194 goldens (mesma contagem, 7 arquivos alterados) e 48 dp/72 dp/200% cobertos. **Versão anterior:** 1.73 · **Data:** 22/12/2026 · hierarquia do check-in no Hoje: evidência atualizada para 4.934 `@Test` (+9: `app` 2.526) — `TodayCheckInEntryTest` (6: atalho “Fazer check-in →” no card de prontidão com dados parciais e sem check-in, seta + 48 dp + callback; ausente com check-in feito e no estado sem dados; link `explanation-checkin` no sheet de prontidão que fecha o sheet e abre o check-in; o mesmo atalho no sheet “Por que este treino?” quando o bloqueio da qualidade é `SUBJECTIVE_MISSING`, e ausente no sheet do plano com o mesmo bloqueio; pendente logo após o treino e antes do plano; concluído depois da carga semanal e antes da última corrida) e 3 goldens novos `today-checkin-pending-{dark,light,narrow-200-dark}`; `TodayPlanTest` cobre a ausência do atalho no sheet com check-in salvo e no estado sem dados; os goldens existentes do Hoje permanecem bytes-idênticos porque o estado base tem check-in salvo. **Versão anterior:** 1.72 · **Data:** 22/12/2026 · revisão visual dos 3 prints (modal de prova, Hoje e plano da semana): evidência atualizada para 4.925 `@Test` (+20 no escopo canônico: `app` 2.517, `core:domain` 1.891, `core:data` 361, `core:model` 75; além de `core:coach-contract` 14 e proxy 67) — novos `ReplanRationaleFormatTest` (3: datas pt-BR, virada de ano e zero ISO), `DatePickerMillisTest` (2: round-trip UTC e independência de fuso), `RaceEventSectionTest` (+5: Salvar primário/Cancelar neutro em ordem, “Formato mm:ss/h:mm:ss” sem “Máscara”, DatePicker prefilled escolhe/salva, picker vazio usa hoje e diálogo rolável em 360 dp/200%), `PlanWeekHeaderTest` (+1: intervalo da semana e “Ajustado”/“Recuperação” em uma linha sem clipping/ellipsis em 360 dp/200%), `CycleOverviewTodayTest` (+1: “Prova atualizada” como status + contagem sem chip), `TodayWorkoutActionsTest` (+1: aviso inline com superfície própria e “Entendi” de 48 dp), `TodayPlanTest` (+3: intervalo + 7 dias com “Descanso” discreto e dias de descanso ocultos, semana com sessão em todos os dias, descanso sem “Descanso prescrito” nem duração “—”) e `TodayScreenshotTest` (+4 goldens: `today-plan-adjusted-narrow-200-light` e `today-low-impact-offer-{dark,light,narrow-200-dark}`); `PlanReplannerMoveTest` atualizado para datas legíveis; goldens reagravados após revisão visual: `calibration-{dark,light,mixed-modality-dark}`, `onboarding-{goal-dark,day-preferences-dark/light/error-dark}`, `today-cycle-summary-dark`, 14 de `TodayScreenshotTest` e os 2 de `TodayLoadScreenshotTest` narrow-200 (2 px de altura no card após a reorganização do Hoje em 200%; compare visual idêntico); o modal de prova e o DatePicker ficam cobertos por UI (sem golden). **Versão anterior:** 1.71 · **Data:** 22/12/2026 · ADR 0095 implementado (distância de prova customizada): evidência atualizada para 4.905 `@Test` (+25 no escopo canônico: `app` 2.500, `core:domain` 1.888, `core:data` 361, `core:model` 75) — novos `RaceEventTest` (custom 1–42,2 km, classe conservadora, rótulos pt-BR, chaves canônicas), `CustomRaceDistanceTest` (taper/corte/micro-dose, macro horizonte, recuperação, `PEAK` custom, projeção, previsão/Riegel, rationale), `PlanningGoalResolverTest` (classe + metros exatos), `RaceEventRepositoryTest` (custom round-trip), `MeuCoachDatabaseMigrationTest` (32→33 com backfill dos quatro nomes e cadeias 1→33), `RaceDistanceInputTest` (parse/sanitize/erros), `RaceEventSectionTest` (campo numérico + atalhos, 7 km, 15,5 km, presets exatos, erros inline, edição preservando 21.097,5, rótulos numéricos e 48 dp), `RaceEventLabelsTest`/`ProfileLabelsTest` atualizados. **Versão anterior:** 1.70 · **Data:** 20/12/2026 · Tour de primeiro acesso Fase 5 (T19–T20, replay/Guia): evidência atualizada para 4.880 `@Test` (+3 no módulo `app`) — replay reseta a cena para a primeira e não reabre o checklist (`TutorialViewModelTest`), copy-mãe do capítulo Como o Coach decide do Guia travada igual à cena 4 do tour (`TutorialCopyTest`); hint de versão e deep links já cobertos em `ProfileScreenTest`/`GuideScreenTest`. **Versão anterior:** 1.69 · **Data:** 20/12/2026 · Tour de primeiro acesso Fase 4 (T17–T18, dicas por sucesso): evidência atualizada para 4.877 `@Test` (+14 no módulo `app`) — novos IDs em `FirstRunTipIds` travados no `FirstRunTipStoreTest` (arma no sucesso, nunca rearma após exibida), armação real no `StagedImportProcessorTest` (import aceito arma `FIRST_IMPORT`; falha não), gate por `isDue` nos VMs de Corridas (`ActivitiesViewModelTest`), Saúde (`HealthConnectViewModelTest`: transição para autorizado arma `HEALTH_CONNECTED`), Detalhe (`ActivityDetailViewModelTest`: rota GPS arma `RUN_DETAIL_STORY`; sem rota não), Coach (`CoachViewModelTest`: primeira abertura arma `COACH_FIRST_OPEN` uma vez) e Perfil (`ProfileViewModelTest`: treino sustentado que o `CalibrationCandidateDetector` aceita arma `CALIBRATION_HINT`; sem amostras de FC não), com teste de UI do card por tela (`ActivitiesScreenTest`, `HealthScreenTest`, `ActivityDetailScreenTest`, `CoachScreenTest`, `ProfileScreenTest` com ação real de calibração) e títulos das dicas travados pelo `TutorialCopyTest`. **Versão anterior:** 1.68 · **Data:** 20/12/2026 · Tour de primeiro acesso Fase 3 (T14–T16, spotlights): evidência atualizada para 4.863 `@Test` (+22 no módulo `app`) — máquina dos spotlights no `TutorialViewModelTest` (ordem S1→S4, skip com métrica, retomada pós-processo, supressão sem plano/prova/gate aberto/decisão não assentada, ramo Começo), `TourSpotlightTest`/`TourSpotlightBackTest` (callout, toque fora não avança, âncora ausente avança, voltar dispensa, âncoras S1–S3 registradas no Hoje), `FirstRunChecklistCardTest` repaginado (título Primeiros passos, selo Opcional separado, linha de fechamento 2/2) e goldens `tour-spotlight-dark/light`; os 14 goldens do Hoje foram regravados absorvendo o drift pré-existente 71→73 (T-32) após revisão dos compares. **Versão anterior:** 1.67 · **Data:** 20/12/2026 · T-44/ADR 0093 implementado (P1-4): evidência atualizada para 4.841 `@Test` no escopo canônico (`app` 2.450, `core:domain` 1.880, `core:data` 359, `core:model` 71) e testes do problema recente relatado como contexto — `PreviousRunningProblemTest` (4: fácil relatado com `R-SAFE-04`/`EV-LINDMAN-2025` e alvos/duração/confiança/hash idênticos ao neutro; `null`/`false` idênticos ao atual; qualidade mantida não bloqueia e sem menção à caminhada; descanso inalterado), migração dedicada 31→32 + cadeias 1→32 (dedicado 30→31 encadeado até 32), round-trip no `ProfileRepositoryTest`, export com campo/`null` no `UserDataRepositoryTest`, round-trip tri-estado no `OnboardingFormTest`, linha/resumo no `ProfileScreenTest` (+ scroll robusto nas ofertas) e label tri-estado no `ProfileLabelsTest`; `ExplanationCatalogTest` com `R-SAFE-04`/`EV-LINDMAN-2025`; 6 screenshots do perfil regravados após revisão visual do compare (único diff: a linha estática de peso/altura). **Versão anterior:** 1.66 · **Data:** 20/12/2026 · T-43 (P1-3, ramo genérico da T-41): evidência atualizada para 4.814 `@Test` no escopo canônico (`app` 2.429, `core:domain` 1.876, `core:data` 357, `core:model` 71) e testes que travam o reforço somente de copy em `HOT` — `DailyPrescriptionEngineTest` (rationale `HOT` nomeia sombra/início do dia/água e o +3% vigente, com duração/FC-alvo/zona idênticos ao neutro e distância só pela derivação do pace ajustado; neutro sem a frase), `SessionBriefingEngineTest` (2: `ifHard` com as medidas genéricas e alvos copiados quando a prescrição carrega `R-PLAN-07`; neutro e descanso `HOT` mantêm o texto genérico), `LowImpactWalkTest` (+1: caminhada aceita em dia `HOT` sem pace/FC/distância, mesma duração do `HOT` corrido, com as medidas genéricas), asserts acrescidos em `WorkoutRecommenderTest` (sem plano `HOT`/neutro) e `StartToRunPrescriptionTest` (Começo com/sem plano: self-report `HOT` segue caminhada com as medidas; forecast sozinho nunca troca). Precedência autorreporte > forecast e override de esteira seguem travados por `HeatSignalTest`/engine existentes. **Versão anterior:** 1.65 · **Data:** 20/12/2026 · T-42/ADR 0092 implementado (P1-2): evidência atualizada para 4.810 `@Test` no escopo canônico (`app` 2.429, `core:domain` 1.872, `core:data` 357, `core:model` 71) e testes da alternativa opcional de baixo impacto — `LowImpactWalkTest` (aceite em fácil/longo na mesma duração, redução de dor não devolvida, ignorado em descanso/qualidade/sem plano/Começo/dia encerrado, hash e `lowImpactMinutes` do builder), `WeeklyReviewCalculatorTest` (minutos de baixo impacto fora do executado), migração dedicada 30→31 + cadeias 1→31, repositório/codec/export do marcador, `VolumeReferenceProjectionTest` (atividade de esteira aceita fora de `StrongRun`, manual separado, sem execuções = comportamento anterior), `WeeklyReviewAssemblerTest` (revisão separa os minutos), oferta aceitar/recusar/desfazer no `TodayViewModelPersistTest`, `TodayLowImpactOfferTest` (48 dp, TalkBack, estados) e `WeeklyReviewFormatTest`. **Versão anterior:** 1.64 · **Data:** 20/12/2026 · T-40/ADR 0091 implementado (P0-3b): evidência atualizada para 4.794 `@Test` no escopo canônico (`app` 2.423, `core:domain` 1.865, `core:data` 354, `core:model` 71) e testes de `R-START-02` — `PainToleranceTest` (tabela de gatilhos/null/legado/`soreness=5` isolado/janela 7 dias) e `PainTolerancePrescriptionTest` (gate `PAIN_TOLERANCE`, QUALITY/LONG/EASY com `KEEP` honesto no piso, REST por passada/piora, REST planejado, sem plano normal/Começo, calor combinado, dia encerrado intocado, hash, volume/plano e Começo), migração dedicada 29→30 + cadeia 1→30, repositório/export/reset, hash do replan pelo gatilho recente, catálogo/`CoachNextLabels`, `CheckInViewModelTest` (rascunho de 7 dias sem dor; salvo sem opcionais persiste `null`) e `CheckInScreenTest` (seção sempre visível, TalkBack "N de 10"/tri-estado, histórico só do respondido) + 3 screenshots do check-in regravados após revisão visual. **Versão anterior:** 1.63 · **Data:** 20/12/2026 · T-38/ADR 0090 (P0-2): evidência atualizada para 4.752 `@Test` no escopo canônico (`app` 2.412, `core:domain` 1.839, `core:data` 350) e testes da ponte pós-Começo. **Versão anterior:** 1.62 · **Data:** 20/12/2026 · T-37/ADR 0090 (P0-1): evidência atualizada para 4.732 `@Test` no escopo canônico (`app` 2.407, `core:domain` 1.825, `core:data` 349) e testes da dose inicial sem histórico (`InitialDosePolicyTest` 4 + 7 em `WeeklyPlanGeneratorTest`: BEGINNER 4×60 → 110 e 6×60 → semana mínima 150, tetos INTERMEDIATE/ADVANCED, disponibilidade como teto, peso/altura inalterando o plano, taper sem o teto e histórico sem o teto por cima); `R-PLAN-15`/`EV-INJURY-2015` catalogados (`ExplanationCatalogTest`). **Versão anterior:** 1.61 · **Data:** 19/12/2026 · T-29/F-06: evidência atualizada para 4.721 `@Test` no escopo canônico (`app` 2.407, `core:domain` 1.814, `core:data` 349) e teste de regressão do contrato de sono do Health Connect 1.1.0 (estágios `AWAKE` em `SleepSessionRecord` fake não são subtraídos; `start..end` conta o intervalo completo — limitação documentada em `SPORTS_SCIENCE`/`R-DATA-02` e ADR 0049 §13). **Versão anterior:** 1.60 · **Data:** 19/12/2026 · T-35/F-11/N-01: evidência atualizada para 4.720 `@Test` no escopo canônico (`app` 2.407, `core:domain` 1.814, `core:data` 348) e testes de sincronia do perfil (pico de FC > `maxHeartRateObserved` e RHR divergente geram oferta com confirmação, sem gravação automática; edição manual divergente de LTHR/ritmo pede confirmação e grava `VdotSource.MANUAL`/data). **Versão anterior:** 1.59 · **Data:** 19/12/2026 · T-34/F-09: evidência atualizada para 4.696 `@Test` no escopo canônico (`app` 2.390, `core:domain` 1.808, `core:data` 347) e teste de regressão da copy honesta no piso do fácil (`amber easy at floor does not claim reduction`). **Versão anterior:** 1.58 · **Data:** 19/12/2026 · T-33/F-10: evidência atualizada para 4.695 `@Test` no escopo canônico (`app` 2.390, `core:domain` 1.807, `core:data` 347) e testes de carga/zonas (rTSS sem NGP marca `DailyLoad.confidence = MEDIUM`, TRIMP `OTHER`/`UNSPECIFIED` no ponto médio neutro `0,75`/`1,80` documentado e pace zones por multiplicadores ligadas ao VDOT sintético 30,82). **Versão anterior:** 1.57 · **Data:** 19/12/2026 · T-32/F-10: evidência atualizada para 4.692 `@Test` no escopo canônico (`app` 2.390, `core:domain` 1.804, `core:data` 347) e testes de tabela da prontidão (sono ≥7 h = 100 incl. 560/600/840 min, curva de RHR `50−10Δ` de −7 a +7 bpm e confiança × cobertura ≥80%). **Versão anterior:** 1.56 · **Data:** 19/12/2026 · T-30/F-07: evidência atualizada para 4.690 `@Test` no escopo canônico (`app` 2.390, `core:domain` 1.802, `core:data` 347) e teste de regressão do calor (`withHeat` recalcula `distanceKm` do pace ajustado a 0,1 km; RPE sem distância). **Versão anterior:** 1.55 · **Data:** 19/12/2026 · T-28/F-05: evidência atualizada para 4.689 `@Test` no escopo canônico (`app` 2.390, `core:domain` 1.801, `core:data` 347) e testes de regressão do sono (ausente hoje = `null` sem herdar ontem, implausível fora de 180–840 ignorado por prontidão/revisão e limpo pela migração 28→29). **Versão anterior:** 1.54 · **Data:** 19/12/2026 · T-27/F-03: evidência atualizada para 4.682 `@Test` no escopo canônico (`app` 2.390, `core:domain` 1.795, `core:data` 346) e teste de regressão da calibração Tier B (sessões planejadas `QUALITY`/`LONG` ligadas ficam fora do esforço sustentado e são sinalizadas no pré-preenchimento). **Versão anterior:** 1.53 · **Data:** 19/12/2026 · T-26/F-02: evidência atualizada para 4.665 `@Test` no escopo canônico (`core:domain` 1.788) e validação da semana da prova (ADR 0088). **Versão anterior:** 1.52 · **Data:** 17/12/2026 · T-11: evidência consolidada refeita (4.590 `@Test` JVM no escopo canônico + 2 instrumentados) e checagem automática de versão/contagem/links em CI (`tools/check_docs.py`). **Versão anterior:** 1.51 · **Data:** 16/12/2026 · UX-HOJE-21 move o override de esteira do card de clima para um switch explícito no card “Treino de hoje”, com novos testes de UI e goldens; sem mudança de domínio, schema ou motor.

## 1. Princípios

1. **Teste no lugar certo.** Fórmula no domínio, parser no parser, comportamento na UI.
2. **Dado real é o melhor professor.** Usar os arquivos reais do usuário 0 **sanitizados** como fixtures de regressão.
3. **Teste que não falha não protege.** Todo bug corrigido ganha um teste que falharia antes.
4. **Determinismo.** Nada de teste dependente de relógio, rede ou ordem de execução.
5. **Rápido por padrão.** A suíte unitária roda em segundos; instrumentados ficam separados.
6. **Privacidade.** Nenhum dado de saúde real no git ou no CI.
7. **Cobertura é meio, não fim.** O alvo é confiança nas regras críticas, não 100% de linhas.

## 2. Pirâmide

| Camada | Ferramenta | O que cobre | Onde roda |
|---|---|---|---|
| Unitário | JUnit 4 + AssertJ | Fórmulas, zonas, parser, regras, validações | JVM, cada PR |
| Property-based | Kotest Property 6.3.0 (`io.kotest:kotest-property`, só o módulo de propriedades, seed fixa) | Invariantes (monotonicidade, limites) | `WeeklyPlanGeneratorPropertyTest`, `TrainingLoadPropertyTest`, `ReadinessPropertyTest` |
| Golden | JUnit + JSON | Cenários completos de carga/prontidão | JVM, cada PR |
| Parser de referência | Python `fitdecode` (script) | Validação cruzada do parser FIT | Local/CI opcional |
| Banco | Room `MigrationTestHelper` | Migrações e queries | JVM (Robolectric) |
| UI | Compose UI Test + Robolectric | Estados, acessibilidade básica | JVM, cada PR |
| Screenshot | Roborazzi | Regressão visual dark/light | JVM, cada PR |
| Gráficos | Roborazzi + Vico | Eixos, unidades, lacunas e cores de nível nas telas Tendências e Saúde | JVM, cada PR |
| Render de gráficos | Compose UI Test + pixels | Série realmente pintada após a composição (linha e barra), sem depender do producer assíncrono | JVM, cada PR |
| Instrumentado | Compose UI Test + AndroidX Test | Boot real do app e Room/SQLite de verdade em emulador | Smoke T-09 (2 testes, managed device Pixel 6/API 35, job `instrumented` no CI); fluxos longos seguem manuais até o piloto |
| E2E | Fluxo import → hoje | Aceitação do MVP | Manual (P1-12); sem suíte automatizada |

> MockK e Turbine **não estão no version catalog**; a suíte usa JUnit 4, AssertJ, fakes próprios, Robolectric, Compose UI Test e Roborazzi. O Kotest entra **só** pelo `kotest-property` (T-19), rodando `checkAll` com seed fixa dentro dos `@Test` JUnit4 — sem o runner do Kotest e sem migrar a suíte. Instrumentados seguem no backlog técnico (T-04/TEST-01).

### Tempo, corrotinas e esperas nos testes (T-07, 17/12/2026)

A suíte é majoritariamente Robolectric + Room em memória, e o Room executa queries em threads reais de IO. Por isso:

- **`runBlocking` + `UnconfinedTestDispatcher` como `Main` seguem o padrão** para testes com Room/ViewModel: concluir via `first {}`/`join()` dentro de `withTimeout` **real**. Converter esses testes para `runTest` com tempo virtual adianta os `withTimeout` antes de o IO real emitir e **recria flakes** — foi a causa-raiz a evitar na T-06.
- **`runTest` fica para lógica de corrotina pura** (sem Room/Android IO), onde tempo virtual é determinístico.
- **Proibido `Thread.sleep` em lógica de teste.** As únicas exceções deliberadas: `ScreenshotStability` (a espera faz parte do mecanismo de captura estável) e os handlers dos servidores HTTP fake do proxy (a latência simulada **é** o objeto sob teste nos testes de corrida/budget).
- **Proibido polling de `StateFlow.value` com `delay(1)`**: esperar com `flow.first { ... }` (para estado final/`Ready`, `filterIsInstance<...>().first { ... }` quando o retorno precisa do subtipo; `filterNotNull().first()` para ofertas nullable).
- **Dispatcher fresco por teste/classe**: scheduler compartilhado vaza relógio virtual avançado e timeouts pendentes entre testes (flake da T-06).
- **Polls residuais aceitos, cada um com sinal não observável em Flow**: contadores de fake API (`api.calls`, `freeAnswerCalls`), `dao.getAll()` após revoke, arquivo em disco (`photoFile.exists()`), notificações no Robolectric shadow, `SharedPreferences.apply()` do `CoachNewRunStore` (a escrita em disco é assíncrona por desenho) e os helpers `awaitValue/awaitUntil` do `CoachSourceReactivityTest` (listas-snapshot, não flows). Ao adicionar um novo, comente o porquê no ponto de uso.
- Inventário na T-07: `delay(` em `app/src/test` caiu de 43 ocorrências para 13, todas nas categorias acima; `Thread.sleep` direto em telas caiu de 4 para 0 (a captura estável amostra quadros até a pintura parar, sem dormir antes).

- **Evidência anterior (20/12/2026, T-42):** 4.810 testes `@Test` no escopo canônico (`app/src/test` 2.429, `core:domain` 1.872, `core:data` 357, `core:model` 71, `core:coach-contract` 14, proxy 67) + 2 instrumentados em `app/src/androidTest`. (Era 4.590 na T-11; +2 da T-12, +1 da T-13, +2 do teste de arquitetura da T-17, +22 do fuzz de parsers, +24 do adversarial/GPX da T-18, +5 das properties da T-19, +2 da T-24, +2 da T-25, +15 da T-26, +17 da T-27, +7 da T-28, +1 da T-30, +2 da T-32, +3 da T-33, +1 da T-34, +24 da T-35, +1 da T-29, +11 da T-37, +20 da T-38, +42 da T-40 e +16 da T-42 — o gate `tools/check_docs.py` pega a defasagem.) Gates verdes à época: `check`, Roborazzi completo (181/181, 3×), proxy 67/67, managed device 2/2. Os totais de 05/12 acima (3.953/3.957) são históricos e não devem ser citados como atuais; `tools/check_docs.py` no CI exige que o total vigente esteja neste documento.

## 3. Estrutura de testes

```
core/model/src/test/          # value objects (pace, distância)
core/domain/src/test/
  zones/                      # FC, pace, distribuição
  load/                       # TRIMP, rTSS, CTL/ATL/TSB, ACWR, cobertura
  health/                     # séries diárias de sono, FC de repouso, HRV e SpO2
  readiness/                  # score, confiança, overrides
  prescription/               # plano, prescrição diária, evidência, conclusão
  parser/                     # FIT, TCX, GPX, CSV
  golden/                     # cenários JSON
core/data/src/test/           # Room, migrações, repositórios, export, época
app/src/test/                 # ViewModels, casos de uso, workers, formatadores, screenshots e render de gráficos
fixtures/
  fit/                        # fixtures sanitizadas/sintéticas
  tcx/
  gpx/
  csv/
  golden/                     # entradas e saídas esperadas
  private/                    # IGNORADO — dados reais
```

`app/src/androidTest/` existe desde a T-09 (17/12/2026) só com o smoke — boot em onboarding e round-trip save→export→delete no Room real (`./gradlew :app:pixel6api35DebugAndroidTest`). O restante da cobertura de fluxo real continua manual (`P1-12` e roteiro do §7.6 do plano do ciclo 1) até haver aparelho/piloto.

## 4. Fixtures e privacidade

- Dados reais ficam em `fixtures/private/` (gitignored) ou fora do repo.
- Fixtures commitadas são **sanitizadas**:
  - Posições FIT substituídas pelo sentinela inválido do protocolo; não há GPS real.
  - Serial e identificadores de aplicação/dispositivo removidos.
  - Nomes, notas, e-mails e URLs pessoais removidos.
  - Timestamps podem ser mantidos (não identificam sozinhos) ou deslocados.
  - CRCs recalculados para que o arquivo continue válido.
- Fixtures sintéticas devem cobrir casos que os arquivos reais não têm:
  - FIT com developer fields, big-endian, timestamps comprimidos, CRC inválido.
  - TCX sem laps, sem GPS, com pausas.
  - GPX com extensões de FC/cadência e sem elevação.
  - CSV com colunas faltantes, datas duplicadas, valores vazios.
- O CI usa apenas fixtures commitadas; nunca acessa `~/Documents`.
- Scripts (Fase 0):
  - `tools/sanitize_fit.py` opera no nível de bytes, invalida posições, limpa serial/IDs e `source`, recalcula CRC e valida com `fitdecode`.
  - `tools/sanitize_tcx.py` remove `Position`, `Creator`, `Notes` e `Author`, preserva timestamps/métricas e valida o XML.
- Estado atual: 4 FIT reais sanitizados em `fixtures/fit/`, 3 TCX reais sanitizados em `fixtures/tcx/` e 2 GPX sintéticos em `fixtures/gpx/`. Nenhum GPX real é commitado porque os originais têm nomes de eventos e coordenadas.

## 5. Testes de parser

Para cada formato:

1. **Smoke:** arquivo válido → atividade canônica com campos obrigatórios.
2. **Resumo:** distância, duração, FC média/máx, cadência, potência, elevação.
3. **Samples:** contagem, monotonicidade do tempo, limites físicos (FC 30–250, pace > 0).
4. **Laps:** quantidade, somas, boundary.
5. **Erros:** arquivo truncado, CRC inválido, XML malformado, encoding, campos ausentes.
6. **Determinismo:** parse duas vezes → mesmo resultado.
7. **Referência:** comparar resumo com `fitdecode`/biblioteca independente.
8. **Dedup:** FIT + TCX + GPX da mesma sessão → uma atividade, FIT vence.

O parser FIT deve ser testado contra um **vetor de bytes conhecido** e contra os 4 arquivos FIT reais sanitizados em `fixtures/fit/`. Os 3 TCX reais sanitizados em `fixtures/tcx/` cobrem laps, trackpoints, FC, cadência e resumo; posição, múltiplos laps e XML inválido são cobertos por fixtures sintéticas. Nenhum teste pode depender de rede.

**Fuzz leve (T-05, 13/11/2026):** `FitParserFuzzTest` muta os 4 fixtures reais (truncamento em qualquer ponto, flips de bit, substituição de bytes, inserção/duplicação de blocos, zeramento de trechos) com seeds determinísticas e alimenta 200 blocos de lixo aleatório. O contrato é: qualquer entrada retorna resultado ou lança `FitParseException` com código — nenhuma outra exceção pode escapar, e parse repetido é determinístico. Sem dependência externa; toda falha reproduz com o `repro` (fixture + seed) da mensagem.

Evidência atual (26/11/2026, após D3–D6, Fatias 1–7 e correção de 200%):

- **Evidência P2-07b B3–B6 (05/12/2026):** 3.953 testes no repositório (1.547 em `core:domain`, 2.063 em `:app`, 291 em `core:data`, 52 em `core:model`), 0 falhas; `check`, `spotlessCheck`, `koverVerify` e detekt verdes; `verifyRoborazziDebug --tests '*TodayScreenshotTest'` sem drift. Cobre proveniência do calor (schema v25), forecast no Hoje/refresh, precedência do check-in, override de esteira e detalhe de T/orvalho no “Por quê?”.
- **Evidência F2a/F2b (05/12/2026):** `CoachApplyWorkoutPackBuilderTest` (10), `CoachApplyValidatorTest` (9), `FreeInputParserTest` (+2), `CoachFreeAnswerPromptTest` (+2); `RoomCoachTodayWorkoutSourceTest` (9: briefing, sem prescrição, descanso, sessão concluída, referência do mesmo tipo, tipo diferente, janela de 28 dias, corrida livre e privacidade), `CoachViewModelTest` (+1: hoje vira `APPLY`), `ApplyWorkoutPromptTest` (6 no proxy) e `CoachApiTest` (`decimals`). Gates: 3.957 testes no total (app 2.051, domínio 1.566, data 288, model 52) + 50 no proxy; `check`, `spotlessCheck` e `assembleDebug` verdes. Sem schema, motor, ciência ou dependência.
- **Evidência F2c (05/12/2026):** `CoachApplyWorkoutLabelsTest` (4), `CoachApplyWorkoutCardTest` (7), `CoachApplyWorkoutScreenTest` (4) e `CoachViewModelTest` (+1 do CTA); pacote `ui.coach` e `CoachViewModelTest` (114 testes) verdes, com `assembleDebug`, `spotlessCheck` e `detekt` verdes. Sem 200%/TalkBack/goldens (adiados por decisão do usuário 0), sem schema, motor, ciência ou dependência.
- **3.265 testes** no repositório (1389 em `core:domain`, 1590 em `:app`, 245 em `core:data`, 41 em `core:model`), 0 falhas, 0 erros e 0 `@Ignore`/`@Disabled`.
- Comando executado: `./gradlew :core:model:test :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest --rerun-tasks --no-parallel` (3m39s, verde). O `--no-parallel` evita os flakes de carga do §10.1; a suíte do app também foi validada sem ele em sessões anteriores.
- 4 FIT + 3 TCX reais sanitizados; 2 GPX sintéticos.
- `parser.fit`: 93,01% de branches (572/615).
- `core:domain`: 97,56% de linhas, 81,13% de branches, 96,23% de instruções.
- Comando: `./gradlew :core:domain:verifyParserBranchCoverage`.
- A task falha o build se o pacote FIT ficar abaixo de 90% de branches; ela roda em `check` e `koverVerify`.
- `ActivityDeduplicatorTest` cobre prioridade, tolerância de ±1 s/±2 s/±1% e escolha por samples.
- Testes Robolectric usam `android.app.Application` (`app/src/test/resources/robolectric.properties`) para não iniciar os coletores do `MeuCoachApplication` real entre testes.

## 5.1 Testes de persistência

- `MeuCoachDatabaseTest` (Robolectric): CRUD do agregado, lista observável, soft delete, cascata de laps/samples, `SET NULL` em import jobs e unicidade de `sourceFileSha256`.
- `MeuCoachDatabaseMigrationTest` (Robolectric + `MigrationTestHelper`): migrações 1→2 até 28→29, incluindo backfill de `DONE → LEGACY_UNVERIFIED`, `SKIPPED → CLOSED/USER_SKIPPED`, hashes legados desconhecidos na 12→13, fingerprint/checkpoint `NULL` na 13→14, `race_events` vazia sem backfill na 14→15, `coach_messages`/`coach_summaries` vazias na 18→19, `chat_turns` com backfill na 19→20, `inputsHash` preenchido + tabelas v19 removidas na 20→21 e `daily_metrics.sleepDurationMin` fora de 180–840 min → `NULL` na 28→29 (plausíveis e demais métricas preservados).
- `SampleBlobCodecTest`: round-trip de todas as colunas e developer fields, compressão, timestamps reconstruídos, gzip inválido, truncamento, versão desconhecida, contagem absurda, bytes extras e ordem dos samples.
- `ActivityRepositoryTest`: salvar/listar/abrir, dedup por SHA-256, blob corrompido e encoding desconhecido com `sampleWarning`, soft delete, exclusão permanente e export JSON.
- `UuidV7Test`: versão 7, variante RFC e determinismo com clock/random fixos.
- Schemas exportados em `core/data/schemas/` são assets dos testes; sem `fallbackToDestructiveMigration`.
- Comando: `./gradlew :core:data:testDebugUnitTest`.

## 5.2 Testes de importação e detalhe

- `ImportServiceTest`: FIT/TCX/GPX, hash exato, substituição e alternates.
- `ImportWorkerTest` (BUG-11): arquivo staged ausente e caminho inválido terminam em `failure` com notificação, nunca em retry infinito; caminho feliz continua gravando `DONE`.
- `ImportFailurePolicyTest` (BUG-11): tabela de decisão entre retry transitório, orçamento de 3 tentativas e falha permanente (arquivo sumido, acesso negado, erro de programação).
- `ImportJobGuardTest` (BUG-11): erro inesperado fecha o job como `FAILED`; cancelamento preserva o job para o WorkManager; sucesso não altera o status.
- `ImportJobDao`/`ActivityRepositoryTest` (BUG-11): jobs `QUEUED`/`PARSING` com mais de 1 h são fechados ao observar a lista; job recente permanece intacto.
- `WeeklyPlanGeneratorTest` (BUG-08): meta de prova sem data emite `R-PLAN-11`, explica a ausência e não finge taper; meta com data ou “saúde geral” não emitem a regra.
- `TodayExplanationPlanTest` e `TodayPlanTest` (BUG-08): a explicação lista “Data da prova” como ausente e o plano mostra a linha própria só quando `R-PLAN-11` está presente. A baixa confiança distingue falta de histórico de volume, carga incompleta e recuperação parcial, e a nota do card usa o mesmo motivo.
- `ProfileScreenTest` (BUG-08): aviso “sem data” só com meta de prova sem data e sem prova planejada; nota do plano aparece quando há prova planejada.
- `RealFixturesDetailTest`: importa e abre os 4 FIT + 3 TCX reais sanitizados; valida resumo, laps, samples e ausência de `sampleWarning` (TCX confere distância, duração e cadência).
- `ActivityInsightsCalculatorTest`: `R-ACT-01` (negative split, ritmo constante, queda), `R-ACT-02` (drift e limites) e ausência de dados.
- `ActivityDetailViewModelTest`: carregamento, atividade ausente e id obrigatório.
- `ActivityChartDataTest`: pace derivado de velocidade, downsampling, faixas de FC e entradas inválidas.
- `RouteDataTest`: projeção normalizada, norte para cima, downsampling e ausência de GPS.
- `ActivityDetailScreenTest` (Robolectric + Compose UI): loading, não encontrado, seções com scroll e tema claro; valida descrição de acessibilidade do gráfico.
- `ActivityDetailFormattersTest`: distância, metas de lap, faixas do gráfico, confiança e fontes.

## 5.3 Testes de perfil e onboarding

- `AthleteProfileTest`: disponibilidade, objetivo, fuso, coordenadas e limites.
- `ProfileSyncCalculatorTest` (T-35/F-11/N-01): pico de FC em atividade importada acima de `maxHeartRateObserved` gera oferta sem alterar o perfil; divergência material de FC de repouso (janela de 7 dias, mínimo de 3 dias, ≥3 bpm) gera proposta com média arredondada; divergência manual de LTHR (≥5 bpm) ou ritmo (≥10 s/km) é sinalizada.
- `ProfileViewModelTest` (T-35, integração Room): atividade importada com pico 186 em perfil 185 e RHR 50 em perfil 55 ofertam atualização e só gravam após confirmação explícita; dispensar mantém o perfil; `StagedImportProcessorTest` e `HealthSyncServiceTest` provam que importar/sincronizar não alteram o perfil.
- `OnboardingViewModelTest` / `OnboardingValidatorTest` (T-35): edição manual divergente de LTHR/ritmo pede confirmação, cancelar não grava e confirmar grava `VdotSource.MANUAL` + data e VDOT coerente com o ritmo; edição não relacionada preserva a proveniência de calibração; parsing/validação do ritmo manual (2:30–15:00/km).
- `ProfileJsonTest`: round-trip de disponibilidade/objetivo, dias desconhecidos, JSON corrompido e metas ausentes.
- `ProfileRepositoryTest`: singleton, round-trip completo, preservação de `createdAt`, edição e exclusão.
- `MeuCoachDatabaseMigrationTest`: migrações 1→4, 2→4 e 3→4 criam `athlete_profile` sem perder atividades.
- `OnboardingValidatorTest`: validação por passo, datas estritas, tempos `mm:ss`/`h:mm:ss`, FC, fuso e arredondamentos.
- `OnboardingViewModelTest`: bloqueio de passo inválido, salvamento, edição preservando LTHR/VDOT e disponibilidade.
- `OnboardingScreenTest` e `ProfileScreenTest` (Compose UI): estados, erros, loading, tema claro e ação de edição; Perfil abre o Guia do MeuCoach pela Ajuda.
- `GuideScreenTest` (BV-08, 03/12/2026): 8 capítulos, links de cada capítulo para Hoje/Coach/Corridas/Saúde/Calibração/Tendências/Perfil/Dados/Story, back e leitura a 200%.
- `GuideScreenshotTest`: goldens `guide-dark` e `guide-light`.
- `OnboardingScreenTest` (BV-05, 03/12/2026): bloco de promessa antes do formulário ("Seu treino, com um porquê.", começar sem relógio/Health Connect/IA, nome e nascimento obrigatórios), rótulos de obrigatório/opcional, bloco ausente ao editar e rolagem até os campos; fonte e validação seguem cobertas. Também cobre a máscara do horário habitual: digitar `0400` mostra `04:00`.
- `TimeMaskTest`: formata `HHmm` como `HH:mm` só na tela, limita a quatro dígitos, mapeia o cursor e aceita valor colado com dois-pontos.
- `NavigationTest`: `shouldShowFirstRunTutorial` só sobrepõe a rota Hoje enquanto a intro não foi vista; rotas de check-in/atividades/saúde não são cobertas.
- Goldens de onboarding (BV-05, 03/12/2026): `onboarding-dark` e `onboarding-light` regravados após revisão visual (bloco e rótulos novos, sem corte); `onboarding-goal-dark` e `onboarding-routine-dark` intactos.
- `ProfileLabelsTest`: idade, meta, tempo alvo, disponibilidade e labels de enums.

## 5.4 Testes de calibração e zonas

- `CalibrationCalculatorTest`: VDOT, pace de limiar e VDOT a partir do ritmo (88%, T-35), tier A/B/C, LTHR, performance antiga/inválida, aviso de maxHR; Tier B exclui esforço ligado a sessão planejada `QUALITY`/`LONG` (T-27/F-03), mantém o contínuo outdoor e as exclusões por modalidade, sem filtrar por variabilidade de pace; `VdotSource.MANUAL` não gera previsão de prova (`RaceTimePredictionTest`) nem libera cold-start (`ColdStartAllowanceTest`).
- `CalibrationFormTest`: distância, tempos `mm:ss`/`h:mm:ss`, data estrita, FC e contagem de esforços recentes; mapeia o vínculo da sessão planejada para o esforço e formata copy de exclusão/alerta de sessão estruturada.
- `CalibrationViewModelTest`: carregamento, cálculo, invalidação ao editar e salvamento no perfil; integração Room do vínculo (sessões `QUALITY`/`LONG` fora da estimativa, contagem visível, histórico só estruturado sem números), corrida contínua aceita e gravação só após confirmação explícita, pré-preenchimento estruturado sinalizado sem salvar.
- `CalibrationScreenTest`: formulário, resultado, ausência de métricas, erros e ação de salvar; alerta de candidato estruturado com a confirmação de TT contínuo e contagens de exclusão por modalidade e por sessão estruturada.
- `HrZoneDistributionCalculatorTest`: alocação por zona, ordenação, intervalos sem FC e LTHR inválido.
- `PaceZoneCalculatorTest`: faixas de pace como multiplicadores fixos sobre o pace de limiar ligadas ao VDOT sintético 30,82 (5K 30:00; pace de limiar 376 s/km → E 470–526, M 414–432, T 376–387, I 346–357, R 320–338 s/km), classificação por proximidade, clamps e limites.
- `TrainingLoadEngineTest`: TRIMP vs rTSS, CTL/ATL/TSB, ACWR, monotonia, janela, dias ausentes e burn-in de 180 dias (histórico anterior à janela alimenta as EMAs; sem histórico, a série começa em zero; aquecimento não entra em cobertura nem em `lastActivityAt`); rTSS sem NGP usa o pace bruto e marca `DailyLoad.confidence = MEDIUM` (T-33/F-10).
- `LoadEngineGoldenTest`: cenário `G-LOAD-02` de 28 dias.
- `LoadCalibrationGoldenTest`: cenário `G-LOAD-03` de cold start (8 dias de carga + 13 de pré-história; sem veto de qualidade, volume mantido, copy "em calibração").
- `TrendsViewModelTest` e `TrendsScreenTest`: carga a partir das atividades, estados vazios e PMC.
- `DailyCheckInTest`: validação 1–5 e Hooper sum.
- `CheckInRepositoryTest`: round-trip por data, upsert, exclusão e `createdAt`.
- `CheckInReadinessTest`: mapeamento e prontidão só com check-in.
- `CheckInViewModelTest` e `CheckInScreenTest`: prefill, salvamento, escalas e loading; a primeira ação local só é gravada depois de um check-in completo salvo (formulário incompleto não conta); o sucesso também arma a dica de prontidão (incompleto não arma). P2-07a A7: `HOT` com cache ≤ 6 h pré-marca o switch sem check-in salvo; valor salvo do dia e override do usuário vencem; `NONE`/`UNKNOWN`/indisponível/falha da fonte não preenchem nem bloqueiam; a legenda com hora/fonte aparece e some no toque/save; salvar o `HOT` pré-marcado grava `HeatLevel.HOT`.
- `WeatherHeatHintSourceTest` (P2-07a A7, Room in-memory + fakes): hora/fonte/legenda do `HOT`, nível `NONE`/`UNKNOWN` devolvido sem decisão, cache > 6 h ignorado, opt-in off sem chamada de API, sem perfil e sem cache como `null`.
- `HeatSignalTest` (P2-07b B1): `NONE` sem dados, autorreporte `HOT`/`NONE`, forecast com hora/valores, `UNKNOWN` sem ajuste, invariantes (fonte/valores inválidos recusados) e precedência (`SELF_REPORT` sempre vence; forecast só sem check-in; `UNKNOWN` vira ausência).
- `DailyPrescriptionEngineTest` (P2-07b B2): forecast `HOT` gera os mesmos alvos/confiança do autorreporte, cita `R-PLAN-07`/`EV-ELY-2007`, rationale “Calor previsto” e o mesmo `inputsHash`; refresh que mantém `HOT` não muda o hash; forecast `NONE` fica neutro e autorreporte `NONE` vence forecast `HOT`; versão `daily-prescription-v10`.
- `DailyMetricsCsvParserTest`: template, datas ISO/BR, aliases, erros por linha e duplicatas.
- `DailyMetricsRepositoryTest`: lote, atualização por data, `createdAt` e exclusão.
- `DailyMetricsReadinessBuilderTest`: janelas 7/30/60, HRV mínimo, sono recente (só o de hoje; ausente não herda ontem), sono implausível fora de 180–840 ignorado (limites 180/840 mantidos), RHR elevada 2 dias, estatísticas em log e rejeição de valores não finitos.
- `ReadinessCalculatorTest`: pesos renormalizados, níveis/limites, clamp de HRV/RHR, z-score em log, sono implausível tratado como ausente, tabela de sono (≥7 h = 100 incl. 560/600/840 min), tabela da curva de RHR (`50−10Δ`, −7 a +7 bpm) e tabela de confiança × cobertura (Alta só com cobertura ≥80%) e validação de entradas.
- `MetricsImportViewModelTest` e `MetricsImportScreenTest`: importação, erros, duplicatas e template.
- `HealthMetricsAggregatorTest`: sono por data local, sobreposição, médias diárias e fuso.
- `HealthConnectSleepStagesTest` (T-29/F-06): `SleepSessionRecord` fake 1.1.0 com estágio `AWAKE` de 60 min dentro de 8 h trava o contrato atual — `start..end` completo conta 480 min (sem subtração de estágios; limitação em `R-DATA-02`/ADR 0049 §13).
- `HealthConnectViewModelTest`: status, permissões faltantes, sync, indisponibilidade, erro e primeira ação só quando a autorização fica completa (abrir já autorizado ou autorização parcial não conta).
- `HealthConnectContentTest`: estados do card, autorização e sincronização.
- `WorkoutRecommenderTest`: guardrails, fácil Z2 calibrado, RPE, ACWR e duração.
- `WeeklyPlanGeneratorTest`: disponibilidade, longão 25–30%, qualidade única/dupla, progressão, taper, ACWR e semana vazia; recuperação pós-prova bloqueia qualidade/longão, aplica tetos por fase e volta ao normal depois da janela; a oportunidade estrutural sobrevive a prontidão/carga do dia e delega o rebaixamento; volume parte do concluído (base 120 → 128), mantém abaixo de 80%, não cresce em deload/taper/prova/recuperação, respeita o teto da agenda e limita a distância ao alvo depois da escala.
- `StructuralQualityTest`: primeira oportunidade sem check-in/carga, com âmbar/vermelho/doença, ACWR alto e monotonia alta; segunda só com progressão (≥80%, ACWR confiável 0,8–1,3, 4+ dias); micro-dose estrutural no taper/race week; recovery/iniciante sem qualidade.
- `QualityPlanPropertiesTest`: ≤2 oportunidades, nunca adjacentes ao longão ou consecutivas, taper/race só `STRIDES_ONLY` ≤25 min, estrutura cabe na duração e determinismo em matriz de nível/fase/agenda.
- `PlanGoldenTest`: cenário `G-PER-03` (oportunidade estrutural, longão honesto e fácil de sexta).
- `PlanQualityGoldenTest`: cenário `G-PER-05` (semana 5K do catálogo em BUILD com matriz completa da semana; PEAK vira `RACE_PACE` e nunca copia o BUILD; iniciante com a mesma agenda recebe strides `EASY` com estrutura e zero `QUALITY`).
- `PlanHorizonGoldenTest`: cenário `G-PER-06` (5K a 26 semanas no modo geral BUILD com qualidade; bloco específico de 12 semanas com BASE curta e 1 PEAK; PEAK usa a previsão `6:12/km` e nomeia a meta ambiciosa; meta mais lenta só muda o gap; sem prova, sem PEAK/taper).
- `RacePaceTest`: previsão atual vira pace do bloco, meta >5% mais rápida é ambiciosa e nunca prescrita, meta dentro de 5% é referência, meta mais lenta não desacelera, fronteira dos 5%, sem VDOT/calibração vencida degrada para RPE 8 e nova calibração muda o pace.
- `RacePaceIntegrationTest`: PEAK gerado usa o pace previsto e a meta ambiciosa no rationale; nova calibração muda o alvo; sem previsão o PEAK cai para RPE.
- `RaceHorizonTest`: 5K distante mantém a rotação geral com qualidade; 5K a 6 semanas entra na tabela curta com 1 PEAK.
- `PlanVolumeGoldenTest`: cenário `G-VOL-02` (3×38 concluídas + extra 28 → base real 142, alvo 151, adesão 3/3, copy "treino extra contou"; `LEGACY` 33 não entra na base).
- `VolumeProgressionTest`: sem histórico → teto; +6% sobre a semana anterior; semana < 80% mantém; base antiga não cresce; deload/taper/prova/recuperação; prontidão/carga/ACWR; teto da agenda; plano parcial e janela de 4 semanas; empate pela mais recente; só evidência forte conta.
- `TodayViewModelTest`: recomendação no card, prontidão e sinais objetivos.
- `RecoveryWindowTest`: janela 2/3/5/10, borda inclusiva, dia da prova fora, tetos por distância, `blocks`, `dayOfWindow`, `intersects`, escolha da prova mais recente e invariantes.
- `DailyPrescriptionEngineTest`: dentro da janela, `QUALITY`/`LONG` viram fácil com teto, fácil acima do teto é reduzido, dia `DONE` não é reescrito e fora da janela nada muda.
- `PlanReplannerTest`: `RACE_COMPLETED` sugere revisão quando a semana persistida viola a janela, `NoChange` quando já está compatível e depois da janela; hash muda com o histórico de volume e a candidata respeita a base concluída; a nota do `DATA_READY` usa “dados disponíveis”, nunca “dados completos”.
- `PlanReplannerTest`/`ReplanViewModelTest` (congelamento R-PLAN-13, 15/12/2026): avaliação automática de semana movida com `weekly-plan-v*` antigo (ou `R-DATA-01`) retorna `NoChange` e não mostra card automático; `replanNow()` explícito ainda oferece `ENGINE_UPGRADE`/`DATA_READY`.
- `PlanReplannerTest`/`EvaluateReplanTest` (preservação de `R-PLAN-13` em T4, 15/12/2026): semana com sessão movida para fora da rotina e mudança de perfil/calibração mantém a sessão na data de destino com alvos recalculados para o perfil atual, preserva `R-PLAN-13` em candidato/sugestão, não repovoa a origem esvaziada quando a disponibilidade não mudou e o diff da calibração mantém o dia movido como “Muda” (não “Sai”).
- `TodayPlanTest`: card do plano semanal na tela Hoje; revisão visual cobre intervalo “2–8 nov”, semana completa (7 dias com `Descanso` discreto), semana com sessão em todos os dias e descanso prescrito sem “Descanso prescrito”/duração “—”, mantendo “Era Recuperação: fácil e curto · 20 min”.
- `TodayWorkoutActionsTest` (P0-05, D1 A+B): hierarquia do card — Iniciar primária acima da rationale, Trocar secundária, Como executar/Já corri terciárias, POR QUÊ tocável sem “Ver explicação” solto; `DONE`/`CLOSED` sem ações, `canTrain=false` desabilitado, briefing ausente e CTA em 360×640/200%.
- `TodayLoadHeaderTest` (P0-03): em 360 dp/200%, número e unidade na mesma linha de base, delta abaixo e de uma linha com `tnum`, altura do chip ≤36 dp, direções/descrições de aumento/queda/estável, calibração e delta longo; `TodayLoadDeltaCopyTest` cobre a copy e o arredondamento.
- `TodayLoadScreenshotTest`: goldens focados do header da carga em 360 dp/200% dark e light.
- `TodayLoadChartTest` (P0-04): contrato do gráfico de carga — `contentDescription` único com os valores diários e a unidade, hoje zerado marcado pelo label “Hoje” e sem barra (zero pixels lima no gráfico), dias zerados como slot vazio (nenhuma barra <8 dp, contagem de barras = dias com carga), hoje com carga destacado e descrito, e semana toda zerada com estado claro “Sem corridas nesta semana.” em vez de traços.
- `TodayLoadChartScreenshotTest`: goldens focados do gráfico — `today-load-chart-narrow-200-{dark,light}` (360 dp/200%, hoje zerado) e `today-load-chart-empty-{dark,light}` (semana toda zerada).
- `TodayReplanTest` (P1-07, D6 C + A; P1-08, D5 A + C): supressão exige overflow “Mais opções” + diálogo com consequência explícita (confirma chama `onSuppress`, “Voltar” não chama); “Não sugerir hoje” não existe mais como ação; badge “Ajuste · confiança média” junto ao título; scroll sem `plan-version`/`replan-version`; sheet de revisão com “Nova versão” + “Versão 1 → 2” (`replan-changes-version`) em vez do título-número. `LevelGraduationCardTest` cobre o mesmo fluxo no card de nível (“Nível · confiança média”, overflow 48 dp) e `LevelGraduationProfileTest` rola até o aceite.
- `TodayPlanVersionAuditTest` (P1-08, D5 A + C): scroll sem versões internas (`plan-version`/`replan-version` ausentes, sem `v1 → v2`/`Plano v1 → v2`/`v2`); sheet do plano com “Plano atual · versão X” (`plan-details-version`) + `R-`/`EV-` após “Ver fontes e detalhes técnicos”; revisão com “Nova versão” + “Versão 1 → 2”. Falha 3/3 no HEAD `54bd479` (reprodução do defeito).
- `TodayGlossaryTest` (P1-09): linha `DONE` + ajustada lê “Feito” com sublinha “Era …” (sem “Ajustado de”/“Feito · ajustado”); status ajustado lê “Ajustado” sem “hoje” (pill + status, 2 nós exatos); links “Replanejar semana” (sem “minha”) e “Ver caminho até a prova” (exato); sweep sem “BUILD”/“motor”; sugestão `ENGINE_UPGRADE` fim-a-fim via `toUi` com “O plano foi atualizado” e sem “motor”. Falha 4/4 antes da correção (reprodução do defeito).
- `ReplanCopyTest` (P1-09): `ENGINE_UPGRADE` com headline “Nova versão do treino disponível” e body começando em “O plano foi atualizado” (sem “motor”); causas combinadas com “nova versão do plano” (sem “motor”). Falha 2/2 antes da correção.
- `TodayLinksPolicyTest` (P1-10, UX-HOJE-10): navegação com seta + 48 dp (`plan-explanation-link`, `plan-changes`, `cycle-summary-open`, `today-trends-link`, `readiness-health-link`, `replan-show-changes`, `race-open-activity`); ação sem seta + 48 dp (`complete-today`, `plan-replan`, `plan-skip-*`, `replan-undo`, `replan-decline`); rodapé do plano à esquerda e `Pular` à direita; `textSecondary` sobre surface com AA nas duas marcas. Falha no HEAD `67752ce` (`complete-today` 40 dp) antes da correção.
- `PlanRationaleTruncateTest` (P1-11, UX-HOJE-11): `truncatePlanRationalePreview` — curto íntegro, orçamento exato, longo em fim de frase, preferência pela última frase, primeira frase minúscula sem preview minúsculo, fronteira de palavra sem frase, nunca mid-word e trim.
- `TodayPlanRationaleTest` (P1-11, UX-HOJE-11): divisória `plan-rationale-divider` + overline “RESUMO DA SEMANA”; preview colapsado `plan-rationale` em fronteira de palavra/frase (longo some do layout); “Ver resumo completo” expande para o texto completo sem perder as linhas e “Ver menos” volta ao preview; curto mostra tudo sem toggle mas com separação.
- `TodayLoadMetricsTest` (P1-12, UX-HOJE-12): unidade “carga” em linha própria por coluna (3 nós exatos), hints curtos com NBSP (`média 42 d`/`média 7 d`) + ausência dos longos, 2 divisores `load-metrics-divider` na linha, hints visíveis a 200% e `tnum` em metric/overline. Falha 2/2 no HEAD `13e3f4c` antes da correção (reprovisório removido).
- `TodayColorRolesTest` (P1-13, UX-HOJE-13): `loadBalanceColor` (neg → alerta; zero/pos/ausente → neutro), AA de `textPrimary` sobre `accentSoft` nas duas marcas, AA do bloco de check-in (`textPrimary`/`textSecondary` sobre `accentSoft` dark/light), pill de fase como texto, `checkin-action` com seta + 48 dp, POR QUÊ como texto. Falha no HEAD `ecee73c` antes da correção (provisório TDD removido).
- `TodayPlanTest` (P1-14, UX-HOJE-14): `shows the real title first…` (título acima de `planned-intent` + copy `No lugar de Tempo · 40 min` + badge/botões), `planned context appears once…` (zero “Planejado:” no card, prévia do POR QUÊ visível via `today-why-preview` unmerged) e `rationale preview strips…` (4 casos de `rationalePreview`: omite a 1ª frase quando ajustado, frase única/formato desconhecido/sem ajuste íntegros). Falha 2/2 no HEAD `da0c152` antes da correção (provisório `TodayPlannedContextReproTest` removido).
- `TodayReplanTest` (P1-15, UX-HOJE-15): `replan link states that nothing changes…` (`plan-replan-note` + clique gera o pedido; falhou no HEAD `cb0c0b7` sem a tag; provisório `TodayEntryFlowReproTest` removido).
- `TodayCheckInDoneTest` (P2-16, UX-HOJE-16): concluído com título “Check-in de hoje” + `checkin-done-icon`, superfície neutra (`checkin-card-done`, sem `checkin-card-accent`), alvo único `checkin-action` (“Revisar”, 48 dp, sem click no card) e pendente em `checkin-card-pending`. Falha 4/4 no HEAD `c371edb` antes da correção. `TodayColorRolesTest` atualizado para o título novo (seta/48 dp intactos). Nenhum golden com drift (`TodayScreenshotTest` verde sem regravar; card fora do viewport).
- `TodayCheckInEntryTest` (hierarquia do check-in, revisão 26/12/2026): pendente e com dados parciais mostra a pill “Check-in pendente” (`readiness-checkin-status`, texto `textPrimary` sobre `accentSoft`), o bloco `readiness-checkin-pending` com título “Falta o check-in de hoje”, corpo “Responda 4 perguntas para ajustar o treino.” e `McSecondaryButton` de largura total “Fazer check-in” (`readiness-checkin-action`, 48 dp, sem seta, callback); com check-in feito pill e bloco somem; o estado sem dados usa o mesmo bloco (`readiness-no-data`, “Sem dados”, texto de ausência) e o botão `readiness-check-in` (48 dp + callback), sem duplicar o bloco pendente; em 200% (360 dp) a ação continua alcançável e clicável; os sheets “Por que esta prontidão?” e “Por que este treino?” (bloqueio `SUBJECTIVE_MISSING`) expõem `explanation-checkin` (seta + 48 dp) que fecha o sheet e abre o check-in; o sheet do plano com o mesmo bloqueio não mostra o atalho; com plano, `checkin-card-pending` fica entre `today-workout-card` e `plan-week-range`; concluído fica entre `today-load-card` e “ÚLTIMA CORRIDA”. `TodayPlanTest` trava ausência do atalho novo no sheet com check-in salvo e no estado sem dados (que mantém `readiness-check-in`). Goldens `today-checkin-pending-{dark,light,narrow-200-dark}` regravados em 26/12/2026.
- `BottomBarIconsTest` (P2-17, UX-HOJE-17): os 5 destinos com ícone da família outlined, labels visíveis por tab (incl. “Saúde”) e rotas únicas. Passa 3/3 no HEAD `95672ee` sem mudança de produção — defeito **não reproduzido** (§1.1). Nenhum golden com drift (`BottomBarScreenshotTest` verde sem regravar).
- `TodayTabularFiguresTest` (P2-18, UX-HOJE-18): durações com `PlanDurationTextStyle` (caption + tnum); família metric/display com tnum e `letterSpacing` negativo travados; `caption` global segue proporcional. Falha no HEAD `95672ee` (`UNRESOLVED_REFERENCE`) antes da correção. 7 goldens regravados após revisão visual dos diffs (só dígitos): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-next-week-dark`, `today-workout-header-narrow-dark/light`.
- `TodayMicrocopyTest` (P2-19, UX-HOJE-19): sweep da aba Hoje (sugestão + sessão DONE ajustada + check-in feito) — canônicos ("Era Intervalado · 40 min", "Ajuste · confiança média", "Check-in de hoje") presentes; jargão ("motor", "Ajustado de", "Feito · ajustado", "Não sugerir hoje", "Confiança média na sugestão", "Replanejar minha semana", "Check-in feito hoje") ausente; badge com dono sem caption órfã. Passa 2/2 no HEAD `95672ee` sem mudança de produção — defeito **não reproduzido** (§1.1). Nenhum golden com drift.
- `TodayWhyBarTest` (P2-20, UX-HOJE-20): barra `today-why-bar` com a mesma altura do bloco `today-why-open` em rationale curta (1 linha) e longa (2+ linhas, > 42 dp). Falha 2/2 no HEAD `85290ca` antes da correção. 6 goldens regravados após revisão visual dos diffs (só a barra): `today-dark/light`, `today-workout-header-narrow-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`.
- `TodayPlanTest` (P1-15, UX-HOJE-15): `opens the readiness explanation…` (sheet “Por que esta prontidão?” a partir da própria entrada; cobertura de navegação, sem defeito prévio).
- `SessionBriefingEngineTest`: fidelidade de cada campo à prescrição, determinismo, RPE sem calibração, ausência de blocos/intervalos/alternativas, `DONE`/`CLOSED` sem briefing, downgrade `QUALITY → EASY` e IDs preservados.
- `RaceEventTest`: distâncias suportadas, estados, `resolvedAt`, vínculo só em `COMPLETED` e data passada ainda `PLANNED`.
- `TodayDecisionResolverTest`: treino × competição, evento terminal no dia, ausência de decisão e data divergente.
- `PlanningGoalResolverTest`: precedência do evento `PLANNED`, equivalência com a meta legada, meta fora do fingerprint e fim do fallback após o primeiro evento.
- `RacePlanTest`: janelas 14/21, cutoff 10/14 inclusivo, semana da prova sem qualidade, prova passada e fator profundo.
- `WeeklyPlanGeneratorTest`: sem sessão no dia/depois da prova, qualidade removida no cutoff, taper por data da sessão, janela de maratona e data de evento sem taper.
- `PlanReplannerTest`: nenhuma sessão em data de evento, sessão passada em evento não conta como perdida, qualidade legada na semana da prova e hash sensível a corrida/datas.
- `PlanReplannerMoveTest` (ADR 0086): mover sábado para hoje fora da rotina mantém tipo/duração/volume e `R-PLAN-13`, exige os mesmos minutos, substitui a linha de descanso, recusa treino treinável/`DONE`/`CLOSED`, prontidão vermelha/doença, prova/semana de prova/recuperação e permite prontidão amarela (o gate diário ainda pode rebaixar); `SessionRelocatorTest` cobre a substituição da linha `REST`; a rationale usa `ReplanRationaleFormat` (pt-BR, nunca ISO) e `ReplanRationaleFormatTest` cobre a virada de ano.
- `PlanCompletionCalculatorTest`: datas de evento fora do numerador e denominador.
- `SessionSwapperTest`: troca envolvendo data de evento é rejeitada.
- `RaceEventRepositoryTest`: evento ativo único, edição, conclusão/cancelamento/não comparecimento, vínculo único e cruzado com execução, lixeira/expurgo e janela de datas.
- `RaceTargetProjectionTest`: pace de 5K/10K/meia/maratona, faixa ±3% arredondada, passagens por km, chegada fracionária, `null` sem meta e monotonicidade.
- `RaceAutoCompletionRuleTest`: mesma data, 90%/110% inclusivos, fora da banda, esporte, vínculo com treino/prova, recusa, evento terminal, múltiplas candidatas e fuso do perfil.
- `AutoCompleteRaceFromActivityTest`: conclusão com corrida compatível sem `SessionExecution`, rejeições, idempotência, treadmill, undo com recusa persistida e conclusão explícita intocada.
- `RaceEventRepositoryTest` (C3-06): `USER` × `AUTO_IMPORT`, reopen automático, undo com outra prova planejada, undo de evento planejado e vínculo cruzado reverso.
- `MeuCoachDatabaseMigrationTest` (14→16 e 15→16): `race_events` vazia e `completionSource` nullable preservando o histórico.
- `RaceEventSectionTest` e `TodayRaceTest`: referência da meta, sheet de passagens, ausência de projeção sem meta, confirmação de auto-conclusão e “Não era a prova”.
- `StagedImportProcessorTest` (C3-06): importação compatível auto-conclui a prova sem criar treino concorrente; só `ImportResult.Imported` grava a primeira ação local (duplicata e falha não contam).
- `UserDataRepositoryTest` (C3-06): export inclui `completionSource`; reset remove eventos e recusas.
- `RacePlanTest` (C3-06): `targetTimeSec` não altera a projeção de planejamento.
- `MeuCoachDatabaseMigrationTest` (14→15): `race_events` vazia, dados legados preservados e schema validado.
- `MeuCoachDatabaseMigrationTest` (16→17): perfil legado recebe proveniência de calibração `NULL`; Room 17 e export a preservam.
- `SessionComparisonCalculatorTest`: tolerância inclusiva de 10%, direções de duração/distância/pace/FC/RPE, FC sem teto, ausência de um dos lados, pace derivado, treino livre, plano a partir de prescrição/sessão e `REST`.
- `GetSessionComparisonTest`: prescrição preferida à sessão, fallback da semana, vínculo por execução, corrida não vinculada em dia com plano e corrida sem plano.
- `ActivityComparisonFormatTest`: linhas, omissão de dado ausente, notas factuais, resumo “tudo dentro” e treino livre com “—”.
- `ActivityDetailScreenTest` (FR-010): card no detalhe, ausência de IDs técnicos e treino livre sem alvo.
- `WeeklyReviewCalculatorTest`: semana completa/parcial, semana sem plano, semana sem dados, doença primeiro, sono/prontidão repetidos (sono fora de 180–840 ignorado; noites só implausíveis não criam seção), volume, qualidade/extra repassados, intensidade, `NO_ALERTS`, determinismo, filtro de datas, deduplicação e invariantes.
- `QualityWeekSummaryTest`: qualidade mantida/rebaixada com motivo do dia, sem decisão do dia, sem oportunidade, duas oportunidades em ordem e invariantes.
- `WeeklyReviewTest`: invariantes de adesão, volume, prontidão, sono, janela, intensidade, limite de 3 observações e estado vazio.
- `WeeklyReviewFormatTest`: data, adesão, minutos, volume, qualidade ("planejada/mantida/rebaixada" + motivo, plural), crédito do treino extra, prontidão/sono, cada observação, singular/plural e ausência de `R-`/`EV-`.
- `TrendsViewModelTest` (FR-011): última semana fechada, consolidação com plano/corridas/métricas, semana sem plano, qualidade do dia (mantida/rebaixada) e treino extra fora do plano.
- `TrendsScreenTest` (FR-011): card com adesão/qualidade/volume/zonas/observações, crédito do treino extra, estados vazios, ausência de IDs e fonte 200%.
- `WeeklyReviewScreenshotTest`: goldens dark/light/estreito do card de revisão.
- `TodayBriefingTest`: CTA só em sessão não concluída, abertura do sheet, ordem de leitura, estados loading/vazio/erro, sessão concluída sem briefing, RPE sem calibração e fonte 200% em tela estreita.
- `EvaluateReplanTest` e `ApplyReplanTest`: gatilhos T1/T2/T3, baseline, doença, inputs alterados, versão obsoleta, semana removida, proteção de hoje/passado/`DONE` e prescrição do dia intacta.
- `TrainingPlanRepositoryTest` (ADR 0086 F1): antecipação aplica/cancela em transação, substitui descanso ou cria a linha de hoje, recalcula agregados, guarda o snapshot anterior/origem na revisão `SESSION_ANTICIPATED`/`UNDO`, recusa versão/inputs obsoletos, hoje treinável, `DONE`/`CLOSED` e candidato divergente, e o undo genérico não reescreve a antecipação.
- `ApplyReplanTest`/`ReplanViewModelTest` (ADR 0086 F2): aceite de sábado → hoje pelo replan, prescrição do dia recomputada, mensagem de antecipação, `canUndo` falso e `cancelAnticipation` restaurando o dia de origem.
- `MoveSessionSheetTest`/`ReplanCopyTest`/`TodayReplanTest` (ADR 0086 F3): Hoje no sheet (disponível/recusado com treino), prévia e submissão, headline/body/request note de antecipação, cancelamento no card do plano e na mensagem; golden `move-session-dark/light` regravado e verificado.
- `TodayReplanFlowTest`/`MoveSessionSheetTest`/`WeekDayPreferenceSheetTest`/`ReplanViewModelTest` (UX-REPLAN-01, 15/12/2026): “Mudar treino de dia”, “Dias desta semana” e “Replanejar semana” mantêm o mesmo sheet em seleção → loading → revisão “Sugestão pronta” → aceite/recusa/“Escolher outro dia”; falha/`NoChange` inline preserva a seleção; aceite fecha com snackbar; fechar durante o loading mostra “Sugestão pronta.” + “Ver”; `explicitResultId` só avança em pedidos explícitos; copy de antecipação usa a nota correta; inclui `move-session-review-{dark,light}` novos goldens.
- `TrainingPlanRepositoryTest` (undo 3.3-A): restaura o futuro substituído como nova revisão `UNDO`, recalcula agregados, recusa versão obsoleta, não reescreve sem revisão anterior e aborta diante de sessão futura `DONE`.
- `ReplanViewModelTest`: sugestão automática, supressão do dia, recusa por proposta, aceite, stale, undo (restaura o futuro e limpa a oferta) e ausência de semana.
- `ReplanSuggestionStoreTest`: recusa por semana/versão/hash, supressão por dia, clear e reset.
- `CoachViewModelTest`/`CoachScreenTest` (3.3-A; P1-08 sem selo): ação rápida avalia T3, aceite/undo na aba Coach, ausência de semana, sheet de diff sem selo de versão (headline preservada) e “Desfazer” após aplicar.
- `CoachNextLabelsTest`/`CoachOpeningLabelsTest`/`CoachScreenTest` (voz única): títulos canônicos do motor já em fala de corredor (`Rodagem`, `Intervalado`, `Subidas`, `Acelerações curtas`); headline/abertura sem camada de tradução.
- `CoachViewModelTest`/`CoachScreenTest`/`CoachOpeningLabelsTest` (v4, 01/12/2026): abertura determinística com nome/check-in/plano, anexo compacto (título + duração + motivo + CTA), zero chamadas de `explain`/`review` na abertura, explicação/revisão só sob demanda, header “IA ligada” só com API configurada, sem “15 s”/“motor”/“tudo certo”, sem system turns de check-in/treino/importação, fonte 200% e descrições de TalkBack do header/composer.
- `CoachOpeningLabelsTest` (BV-06, 03/12/2026): sem check-in, a abertura explica que ele ajuda a ajustar o treino e que o treino forte pode ficar mais leve; não afirma que o check-in libera o treino nem repete o título da sessão.
- `infra/coach-proxy` (DeepSeek, 01/12/2026): corpo DeepSeek com thinking desligado/ligado, cadeia DeepSeek → Go → OpenRouter, política `ASK_COACHING`, parse de `usage`, estimativa de custo/budget e integração com servidor HTTP falso; rodar com `./gradlew -p infra/coach-proxy test`.
- `infra/coach-proxy` + `CoachApiTest` (Fase 2, ADR 0074, 01/12/2026): `recentTurns` do dia como mensagens `user`/`assistant` no DeepSeek/OpenRouter mantendo `{title, body, bullets[]}`; payload com `recentTurns` sanitizados; malformado ignorado sem quebrar.
- `FreeInputParserTest` + `ChatTurnTest` + `CoachRecentTurnTest` (Fase 2, 01/12/2026): `SMALL_TALK` (bom dia) e `ACK` (valeu/obrigado/ok) locais sem rede; "não entendi" → clarify; follow-up curto ("e amanhã?") → `ASK_SESSION`; `todayTurns` (só `YOU`+`ANSWER`, ascendente), `groupByDay` (dias recentes primeiro) e `recentOfDay` (máx. 4, sem cruzar dias); `CoachRecentTurn.fromTurn` e teto de 4 no prompt.
- `CoachViewModelTest`/`CoachScreenTest`/`CoachHistoryTest`/`CoachConsentStoreTest` (Fase 2, 01/12/2026): thread reidratada do `chat_turns` sem duplicar o voo (`filterPersistedThread`), reabrir preserva a conversa de hoje, histórico por dia excluindo hoje, `recentTurns` só do dia (≤4) no payload, small talk/ack sem rede ("valeu" sem recusa médica), teste dos 3 turnos + reabertura e consentimento v2→v3 exigindo novo aceite.
- `CoachScreenTest`/`CoachHistoryTest` (Fase 3 chips, 01/12/2026): feed com ≤3 chips (Por quê?/Ajustar/Olhar pra trás); `CoachAdjustSheet` (perdi/menos-tempo/genérico com o mesmo eco) e `CoachLookBackSheet` (semana passada/evolução/conversas anteriores sem eco-órfão); revisão/progresso revelam o card inline, histórico abre o sheet existente.
- `CoachF1dEvalTest` (F1d, 05/12/2026): eval opt-in dos 30 cenários sintéticos (10 corridas + 20 gerais) pelo parser, calculadora, pack, `HttpCoachApi` e validador de produção; roda só com `COACH_EVAL_TOKEN`/`COACH_EVAL_TOKEN_FILE` e fica skip nos gates normais. Verifica `factsUsed` em toda `ANALYSIS`, todo número dentro do pacote/dossiê citado, ações seguras e nenhuma escrita de plano; relatório em `app/build/coach-eval/f1d-results.md`. Resultado de referência: 29 válidos + 1 fallback seguro (R10), 0 falhas duras.
- `LiteRtEvalActivity`/`CoachLocalAnalysisAdapterTest`/`LiteRtCoachApiTest` (L4.1, 09/12/2026): harness on-device do Coach local com recorte estruturado de 20 cenários (R01–R10 + A01–A10), `structured`/`gateScope` no `l4-summary.json` e captura de raw em fallback (debug-only); testes do adapter (campos planos, `factUsed`, pace `m:ss`/por extenso, `quilómetro`, safety) e do transporte (reparo `LOCAL_REPAIR`, seed 43, timeout). Resultado S24U: 20/20 válidos, 0 número inventado; o eval não roda no CI.
- `CoachOfflineViewModelTest`/`CoachOfflineScreenTest`/`FileCoachModelStoreTest` (L5 parcial, 09/12/2026): escolha entre 1B e E2B, licença por modelo, bloqueio de troca durante download, status instalado por modelo, `delete(model)` preservando o outro, reset removendo todos, e o picker acessível por test tag; `ProfileScreenTest` cobre a entrada “Dados e serviços”.
- `CoachProvenanceBadgeTest`/`RoutingCoachApiTest`/`CoachMemoryRepositoryTest` (L5 parcial, 09/12/2026): `RoutingCoachApi` carimba `local`/`proxy` e o modelo local, falha local cai no remoto com selo de nuvem, `CoachProvenance` sobrevive ao validador e ao round-trip em `chat_turns`, e o selo mostra “No aparelho · <modelo>”/“Na nuvem” ou nada em turno legado.
- `CoachModelCatalogTest` (L5 final, 10/12/2026): fixa o Gemma 3 1B como default baixável e o E2B como escolha explícita/ordem do catálogo; a validação de roteamento local (APPLY/ANALYSIS/FREE_ANSWER + Wi-Fi/dados off) é manual no S24U e não roda no CI.
- `CoachLastRunSourceTest`/`CoachViewModelTest` (F1d, 05/12/2026): `load(dayOffset)` honra ontem mesmo com corrida mais nova hoje, devolve `null` quando o dia pedido não tem corrida e o fluxo repassa `parsed.slots.dayOffset`.
- `CoachAnalysisValidatorTest`/`CoachFreeAnswerValidatorTest` (F1d, 05/12/2026): `ANALYSIS` sempre exige `factsUsed`; “frequência cardíaca” é vocabulário de treino e não cai no léxico médico; “problema cardíaco”/cardiopatia continuam barrados.
- `OpenRouterBodyTest` (Flash mantido, 01/12/2026): `free-answer` lidera com o motivo ("Para 'por que...'") e fecha sempre com pergunta mesmo com cartão — regressão do turno 1 parcial sem trocar o modelo.
- `CoachChipsSheetsTest` (Polish Fase 3, 01/12/2026): adjust/lookback com títulos `heading()`, opções + Fechar com click e ≥48 dp, claro + fonte 200% nos dois sheets.
- `CoachPromptBuilderTest`/`CoachScreenTest` (pós-aparelho, 01/12/2026): números impressos no rationale (ex.: “2 semanas”, “127 min”, “75%”) entram nas allow-lists do explain e validam; `answerWeek` usa as mesmas listas; fallback longo começa com 2 bolhas e expande em “Ver detalhes”.
- `CoachViewModelTest` (pós-aparelho, 01/12/2026): resposta de sessão rejeitada por pace cai na dica determinística do motor (`fallbackCopy` + referência) e grava `ANSWER`; o fallback genérico fica só para perguntas sem copy determinística.
- `SessionTitleUpgradesTest` + `TrainingPlanRepositoryTest` (reparo): legado mapeia 1:1, atual passa direto, `retitleLegacySessions` só toca `PLANNED`, histórico intacto e idempotente.
- `CoachViewModelTest` (ADR 0056): mensagem digitada roteia por intent (determinísticas sem rede; semana/revisão via `free-answer` validado e gravado como `ANSWER`; ajuste via replan existente), fora-escopo cai em fallback honesto, sem consentimento ignora e retry não duplica a pergunta.
- `CoachScreenTest` (ADR 0056): composer habilitado com opt-in (envia como eco + callback, descrições de TalkBack), dica sem opt-in, bolhas da resposta livre e fallback com tentar de novo.
- `CoachHistoryTest` (ADR 0056): turno `YOU` aparece na timeline com apagar individual passando o próprio turn.
- `CoachMemoryPolicyTest` (Room v21): mensagens 90 dias e resumos 180, com corte inclusivo; `turnExpiresAt` segue a origem.
- `CoachMemoryRepositoryTest` (Room v24, tabela herdada da v22): escrita só em `chat_turns` com `inputsHash` e TTL por origem, `recordYouTurn` (trim + teto 500, branco não grava, TTL 90 d, `origin` nulo), dedupe por `(origin, inputsHash)`, um resumo por semana com o último texto validado, prune por `expiresAt` com boundary, prune na escrita e clear; Flow newest-first com linha ilegível (role/origem, body JSON legado, branco, `YOU` com origin) ignorada e `NULL` de hash preservado; apagar um turn (inclusive `YOU`) preserva o resto.
- `MeuCoachDatabaseMigrationTest` (cadeia 1→25): 19→20 preserva as tabelas v19 com backfill dourado; 20→21 preenche `inputsHash` das tabelas v19 e as remove, com TTL intacto; 21→22 reconstrói `chat_turns` com `origin` nullable, preserva linhas/TTL e aceita `YOU` com `NULL` mantendo o índice único; 22→23 adiciona `preferredTrainingTimeMinutes` nulo a `athlete_profile` sem tocar no restante; 23→24 cria `weather_snapshots` vazia, aceita `REPLACE` por `(locationKey, validAtEpochSec)` e não inventa histórico; 24→25 adiciona as cinco colunas nullable de proveniência do calor em `daily_prescriptions`, preserva a linha legada como `NULL` e permite gravar/ler a proveniência.
- `UserDataRepositoryTest` (Room v25): export só com `coachTurns` (inclui `inputsHash`; `YOU` leva `origin` nulo); delete conta e remove só os turns sem tocar no resto.
- `CityCatalogTest` / `WeatherTest` (model): 19 cidades únicas com centroides válidos, fallback de coordenadas por nome, heat `HOT`/`NONE`/`UNKNOWN` nos limites 26 °C/20 °C, ausência preservada como `NULL` e `nearestTo` com tolerância.
- `WeatherSnapshotDaoTest` (Room v25): filtro por cidade/janela, `get` por hora, prune por `fetchedAtEpochSec`, `deleteAll` e isolamento entre cidades.
- `OpenMeteoClientTest` (P2-07a A3): query documentada com coordenadas de 2 casas, fuso IANA, `forecast_hours=48` e unidades; `User-Agent: MeuCoach/<versionName>`; timeouts de 10 s; fixture sintética em `core/data/src/test/resources/weather/`; época UTC convertida para o fuso do perfil; campos/arrays ausentes como `null`; HTTP 4xx/5xx, JSON inválido, corpo vazio e falha de rede como `WeatherFetchResult.Unavailable`; fuso inválido recusado antes da requisição. Sem rede real no CI.
- `WeatherRepositoryTest` (P2-07a A4, Room in-memory + `WeatherApi` fake): opt-in off não chama a API; cidade sem coordenadas não chama a API; fallback por catálogo; cache fresco não bate na rede; TTL de 3 h no boundary; stale de 4–10 h; cache >24 h indisponível; falha de rede usa cache ou `Unavailable`; API que lança não propaga; troca de cidade/fuso invalida a chave; `REPLACE` por cidade/hora sem duplicar; alvo no horário habitual (ou agora após 60 min) com tolerância de 90 min; `cached()` só lê cache; prune de 90 dias, `clear()` e trabalho fora da thread chamadora.
- `UserDataRepositoryTest` (Room v25): exporta as tabelas incluindo `weatherSnapshots` (ISO para `validAt`/`fetchedAt`, fonte/fuso e campos ausentes como `null`) e “apagar tudo” também remove `weather_snapshots`, contando o cache apagado.
- `WeatherHeatSignalTest` (P2-07b B4): `HOT`/`NONE` preservam hora e valores; cache visual (>6 h), `UNKNOWN` e hora ausente não entram no motor; `TreadmillHeatOverrideStoreTest` cobre default, data e reset.
- `TodayViewModelPersistTest` (P2-07b B4): forecast `HOT` sem check-in vira `appliedHeat` `FORECAST` no Hoje, check-in `NONE` vence a previsão e o override de esteira remove/restaura o ajuste; `TodayPrescriptionSyncTest` cobre a mesma precedência no refresh em background.
- `TodayExplanationHeatTest` (P2-07b B3/B6): o “Por quê?” mostra a temperatura e o ponto de orvalho aplicados no forecast, omite valor ausente sem inventar zero, mantém só a fonte sem valores e não mostra `°C` no autorreporte; linha legada sem proveniência conserva “Calor informado”.
- `TodayWeatherCardTest` (P2-07b B4, UX-HOJE-21): o card de clima continua só contexto e nunca hospeda o switch de esteira mesmo com a previsão quente e o override disponível.
- `TodayTreadmillHeatToggleTest` (UX-HOJE-21): switch “Correr na esteira hoje” dentro de `today-workout-card`, depois de `today-why-open`, alvo ≥ 48 dp e semântica de toggle (desligado/ligado); legenda desligada cita a hora da previsão e a consequência, legenda ligada diz que o ajuste da previsão não foi aplicado e que o check-in continua valendo; callbacks ligam/desligam; dia concluído/encerrado oculta o controle; fallback sem hora da previsão.
- `WeatherOptInStoreTest` (P2-07a A5): default desligado, `enabled` reativo, persistência entre instâncias e `reset()` voltando ao padrão.
- `DataManagementViewModelTest` (P2-07a A5): opt-in desligado por default; ligar persiste sem chamar a API (fake conta chamadas); desligar limpa o cache e mantém `WeatherSettings` falso; sem cidade o opt-in é recusado.
- `DataManagementScreenTest` (P2-07a A5): toggle com content description de TalkBack, CTA “Escolha sua cidade” quando falta cidade, atribuição CC BY 4.0 e link para o guia; scroll da lixeira endurecido para a nova posição do card.
- `DataResetCoordinatorTest` (P2-07a A5): “apagar tudo” também limpa a preferência `meucoach_weather`.
- `DataManagementScreenshotTest`: goldens `data-management-{dark,light}` regravados com o card de clima ligado/cidade Natal; `GuideScreenshotTest` permanece estável.
- `CoachViewModelTest` (Room v21): explicação válida grava, fallback não grava, revisão grava review + resumo e revogar apaga a memória preservando o plano.
- `CoachViewModelTest` (histórico): oculto sem opt-in, vazio, lista resumos/conversa com consentimento, apagar histórico e apagar turn individual (mensagem/resumo) preservando o restante.
- `CoachHistoryTest` (histórico): timeline única intercalada, resumo substituindo o review do mesmo hash, confirmação/cancelamento do apagar em bloco e por item, tema claro e fonte 200%.
- `ChatTurnTest` (domínio, v22): `visibleTurns` esconde review coberto pelo resumo do mesmo hash, explicação corrente e semana em revisão; empate mostra o resumo antes; hash ausente nunca esconde; turno `YOU` nunca é escondido e ordena por `createdAt`.
- `PlanReplannerTest` (3.3-C): remover um dia (`0`) e reduzir outro no mesmo pedido, `canonical` independente da ordem, datas duplicadas recusadas e canonical vazio legado preservado; o hash de um único dia não muda.
- `CoachViewModelTest`/`CoachScreenTest` (3.3-C): picker multi-seleção envia dois `LessTimeChange`, `0` remove os dias e o aceite mantém `AthleteProfile`/`availabilityHash` intactos.
- `CoachApiTest` (auditoria): parser rejeita body objeto, title/body vazios e JSON inválido em vez de exibir/gravar texto cru.
- `CoachHistoryTest` (auditoria): resumo substitui o turno `REVIEW`, review sem resumo permanece, payload diferente não é ocultado e explicação/revisão correntes não se repetem no arquivo.
- `CoachExplanationCardTest` (auditoria): explicação longa começa recolhida, expande bullets e explicação curta sem bullets não mostra o toggle.
- `DataManagementViewModelTest` (Room v21): a mensagem de exclusão cita os turnos do Coach.
- `TodayScreenshotTest`: golden dark/light da Hoje com prontidão, treino, CTA do briefing e plano (P1-08: header do plano sem pill de versão).
- `SessionBriefingScreenshotTest`: golden dark/light do conteúdo do briefing (foco, alvo, rationale, como correr e se estiver difícil).
- `ReplanScreenshotTest`: golden dark/light do card de sugestão de replanejamento (P1-08: header sem pill de versão).
- `CoachNextResolverTest` (Bloco A): prova vence hoje/amanhã mesmo sem sessão na data; prova no domingo com plano encerrado no sábado aparece antes de “semana concluída”; treino antes de uma prova distante continua sendo o próximo.
- `CoachNextSourceTest` (Bloco A): prova hoje/amanhã sem sessão e sem prescrição, prontidão/score/sono derivados do check-in e métricas, ausência de check-in como dados insuficientes (nunca “moderada 50”).
- `CoachNextLabelsTest`/`CoachScreenTest` (Bloco A): headline segue a prescrição (DOWNGRADE/REST), planejado só como linha secundária, descanso sem duração, semáforo com rótulo+score, amanhã sem semáforo inventado, `unlockHint`/ACWR fora do card, fallback sem código interno e onboarding único com CTAs.
- `CoachViewModelTest` (Bloco A): F1/F2/F4 locais aparecem sem consentimento de IA; `Onboarding` sem plano, `Empty` só com plano e nada pendente; CTA “Ativar IA” persiste depois de “Depois”.
- `CoachResponseValidatorTest` (Bloco A): “atleta” e “controle” passam; “atl” isolado continua barrado.
- `CoachSourceReactivityTest` (Bloco B): segunda emissão em Room in-memory após importar corrida (F2/F4/revisão), check-in (F2/F4), concluir treino (adesão/volume) e atualizar a semana (plano/F2/F4/revisão); prova na semana fechada reemite a revisão. Tudo com dados sintéticos.
- `CoachPlanSourceTest` (Bloco B): `observeWeekRecord` cobre conteúdo, `inputsHash` e versão; aceite de replanejamento emite v2 com o conteúdo novo, sem estado intermediário.
- `CoachViewModelTest` (Bloco B): replanejamento com o mesmo `inputsHash` invalida o cache e recalcula a explicação.
- `TrainingPlanRepositoryTest`: `observeWeekRecord` devolve a semana ou `null` com a mesma semântica de `observeWeek`.
- `BottomBarScreenshotTest`: goldens dark/light/narrow-200 da barra (`bottom-bar-*`) com os cinco tabs e o Coach selecionado; cobre altura compacta 56 dp (faixa 56–60 dp antes do inset), margem inferior de 12 dp (8 dp encostava no handle de gestos do S24U; voltou a 12 dp em 25/12/2026), alvos ≥48 dp, labels em até 2 linhas a 200% (`Tendências` visível), seleção (`Role.Tab`) e clique; revisão plena de acessibilidade adiada para reavaliação futura.
- `TrainingPlanRepositoryTest`: round-trip da semana, substituição de sessões, status/motivo, exclusão e semana vazia.
- `MeuCoachDatabaseMigrationTest`: 7→8 adiciona status da sessão sem perder o plano.
- `ReadinessHistoryCalculatorTest`: replay por data, doença, confiança e lacunas.
- `ReadinessHistoryViewModelTest` e `TrendsScreenTest`: histórico real e card de 14 dias.
- `ReminderContentTest`: check-in, treino, status e delay diário.
- `NotificationNavigationTest`: deep links e fila de navegação.
- `ReminderNotifierTest`: canal e notificação postada.
- `ReminderSchedulerTest`: dois trabalhos periódicos únicos com tag.
- `ActivityTrendsCalculatorTest`: volume semanal, consistência, pace×FC e janelas inválidas.
- `TrendsScreenTest`: cards de volume, consistência e pace×FC.

## 5.5 Testes de tutorial e primeiro uso

- `TutorialScreenTest`: 3 cenas, progresso, back, CTAs dinâmicos, títulos honestos por estado (montando/erro/vazio/prova), CTA "Escolher dias" no vazio, fallback de carregamento/erro, fonte 200% e fonte escalável.
- `TutorialCopyTest` (BV-11, 03/12/2026): a cena 3 e os metadados não têm duração fixa; o título começa pelo check-in e os metadados usam "Prontidão", "Histórico" e "Opcional".
- `TutorialScreenshotTest`: 3 cenas + vazio + prova, dark/light. Goldens `tutorial-3-dark/light` regravados em BV-11 após revisão visual (metadados sem duração); as demais cenas sem drift.
- `TutorialSystemBackTest`: back do sistema na primeira cena marca como visto.
- `TutorialViewModelTest`: somente leitura — não gera/não persiste semana, mostra a semana armazenada e a prescrição persistida, dia de prova sem prévia de treino, gate aberto segue em loading; perfil, prontidão, Health Connect, `markSeen` e nenhuma gravação de primeira ação pelo ViewModel. BV-09: intro antiga continua vista sem gravar a versão atual; replay grava a versão corrente. Pós-aparelho: `onStepChanged` guarda o passo para o retorno das ações.
- `ProfileScreenshotTest`: goldens de perfil revisados após o ajuste de `SummaryRow` (valor com peso, alinhamento à direita e gap); Disponibilidade não colide mais com o rótulo.
- `TutorialStoreTest`: flag de intro, dismiss do checklist por 7 dias e flag de replay (`reopen`), limpa ao concluir ou dispensar. BV-09: v1/v2 concluídas continuam vistas e só oferecem atualização; intro não vista não oferece; reset volta ao estado inicial; versão atual limpa a oferta. Replay manual inicia checklist nunca semeado (perfil antigo).
- `ProfileViewModelTest` (BV-09, 03/12/2026): intro concluída em versão anterior expõe `tutorialUpdateAvailable`; `refreshTutorial()` limpa a oferta depois que a versão atual é vista.
- `ProfileScreenTest` (BV-09, 03/12/2026): linha "Versão nova do tutorial disponível." no card de Ajuda e "Rever tutorial" abrindo o replay completo; estado padrão sem a linha.
- `FirstRunChecklistViewModelTest`: gating por seed, marcos fixos (check-in de ontem conta como marco), HC nunca bloqueia, conclusão/dispensa/reopen estáveis, `refresh` pós-reopen (inclusive replay 2/2 que continua visível) e replay que não se auto-conclui; marco pendente ainda conclui no novo sucesso. BV-10: `showCheckInTip` vem do check-in salvo, sobrevive à conclusão do checklist e é relido no `refresh`. Replay manual também abre checklist de perfil antigo que nunca foi semeado.
- `FirstRunChecklistCardTest` e `TodayPlanTest`: card no Hoje ("X de 2", selo "Opcional"), ações e dismiss; oculta sem seed, dispensado ou concluído. BV-10: a dica "Prontidão atualizada" aparece sem o card do checklist.
- `OnboardingViewModelTest`: perfil novo semeia o checklist; edição não.
- `FirstRunMetricsStoreTest`: timeline do tutorial, maior passo, primeira ação idempotente (tipo + timestamp) e eventos do checklist.
- Primeira ação local (BV-07): CTA do tutorial não grava; check-in salvo, import novo e HC autorizado completo gravam `firstActionAt`/`firstActionType` no mesmo store, uma única vez; export em `firstRun` e reset já cobertos.
- `FirstRunTipStoreTest` e `FirstRunTipCardTest`: dica única, ação e dismiss. BV-10: armada só pelo sucesso (`markPending`/`isDue`), dica consumida não rearma e reset limpa pendente/entregue. `TodayScreenshotTest` sem drift.
- `PrivacyPromiseTest`: nenhuma superfície promete "nada sai do aparelho" (sweep de `strings.xml` + render do tutorial, onboarding e perfil vazio); o trust declara plano local e IA opcional sem nome/mapa.
- `DataManagementViewModelTest`: export inclui o objeto `firstRun`.
- Goldens: 3 cenas × dark/light + `today-checklist-dark`.

### 5.6 Testes do ciclo 1

- `TimeProviderTest` / `TimeDrivenStateTest`: relógio fixo, 23:59→00:01, domingo→segunda, fuso, DST e plano semanal.
- `TrainingLoadEngineTest`: `LoadCoverage`, `LoadDataState`, frescor, 7/8 dias e limites 0,79/0,8/1,3/1,31.
- `DailyPrescriptionEngineTest`, `DailyPrescriptionRepositoryTest` e `GetTodayPrescriptionTest`: `KEEP`/`REDUCE`/`DOWNGRADE`/`REST`/`NO_PLAN`, N-01/N-02, calor, sem calibração, versão e hash; reavaliação antes do `DONE` restaura a qualidade planejada com check-in/carga novos em uma versão que supersede a anterior, enquanto `DONE`/`CLOSED` ficam intactos.
- `SessionMatcherTest`, `SessionCompletionRulesTest`, `SessionExecutionRepositoryTest`, `CompleteSessionTest` e `RepairLegacyCompletionTest`: vínculo 1:1, manual válido/inválido, futuro, ontem, descanso/doença, legado do mesmo dia com confirmação e histórico migrado intocado.
- `TrashPolicyTest`, `DataEpochStoreTest`, `DataResetCoordinatorTest`, `HealthSyncServiceTest` e `ImportServiceTest`: lixeira de 7 dias, expurgo por clock, reset sem ressurreição e época.
- `MeuCoachDatabaseMigrationTest`: 10→11, 11→12 e 12→13 com banco antigo, backfill e preservação de status/planos.
- `Cycle1RegressionTest`: gates de disponibilidade, espaçamento, prontidão vermelha, ACWR desconhecido, cobertura insuficiente, plano no meio da semana, `DONE` sem evidência e progressão bloqueada por legado.

### 5.7 Testes da Fase A do Começo (ADR 0087)

- `StartToRunLadderTest`: escada monotônica, totais 15–35, semana 1/6/12, encaixe na disponibilidade (repetições), piso de 15 min, semana 0 walk-only, proibição de qualidade/longão/strides e progressão 2/3.
- `StartToRunGoldenTest`: golden **G-START-01** congela as semanas 1/6/12, a transição para 25 min contínuos e o fit de 35 min.
- `StartToRunStoreTest` (Robolectric/DataStore): default `STANDARD`, opt-in, triagem positiva informativa, avanço/formatura/reset; nenhuma migração Room.
- `StartToRunPrescriptionTest`: calor self-report `HOT` → caminhada, previsão isolada não troca a sessão, `NO_PLAN` no Começo → walk-run, sem pace/FC.
- `StartToRunGuardsTest`: `PlanReplanner` não sobrescreve semana do Começo, opt-in explícito pode trocar o futuro, `PlanUpgrade` não cruza estágio e `CycleOverview` não inventa prova/macro.
- UI: onboarding (pergunta funcional + opt-in + triagem), card do Começo no Perfil, RPE com âncoras e alvo 48 dp, detalhe com “tempo total” quando `movingTimeSec == null`, Tendências/revisão sem relógio, dark/light e TalkBack.
- Regressão: usuário 0 (intermediário com dados) não muda; `R-PRESC-04` preservada.

### 5.8 Testes do Coach Começo (ADR 0087)

- `CoachStageContextTest`/`CoachStagePackBuilderTest`: estágio, semana, linha de prompt e números da allow-list; a triagem nunca entra no contexto.
- `CoachSessionAnswerTest`, `CoachProgressAnswerTest`, `CoachGuardsTest`, `CoachApplyWorkoutPackBuilderTest`, `CoachRunAnalysisPackBuilderTest`, `CoachOpenAnswerTest`: Começo fala em caminhada-corrida/adesão/tempo/esforço, esconde longão/qualidade/calibração/80-20 e não usa pace/FC de referência; guards de carga somem.
- `CoachViewModelTest`: o `START_TO_RUN` chega ao `CoachFreeAnswerPrompt` e ao `engineContext`; `CoachNextSourceTest` propaga o estágio; `RoomCoachTodayWorkoutSourceTest` não devolve referência de pace/FC no Começo.
- `CoachLocalPromptsTest`/proxy `SystemPromptTest`: apêndice de fase e `trainingStage` no payload; contrato versionado em 4.
- UI: `CoachNextLabelsTest`, `CoachBubbleCardsTest` e `CoachRunAnalysisCardTest` cobrem calor→caminhada, “Começo, sem plano”, evolução sem 80/20/VDOT e “tempo total” sem pace.

## 6. Testes de domínio

### 6.1 Zonas

- Limites exatos: 80,9% / 81% / 89,9% / 90% / 94% / 100%.
- LTHR inválida → erro claro.
- Pace de limiar → 5 zonas sem sobreposição nos alvos.
- Usuário 0: 170 bpm com LTHR 180 ⇒ Z4; 150 ⇒ Z2; 181 ⇒ Z5.

### 6.2 Carga

- TRIMP calculado à mão para 30 min, FC 150, repouso 58, máx 187 ⇒ 53,85 pontos (fórmula em minutos, não segundos).
- TRIMP `OTHER`/`UNSPECIFIED`: ponto médio neutro documentado `0,75`/`1,80` (média dos coeficientes masculino/feminino; §6.1).
- rTSS: 60 min no limiar = 100; 30 min = 50; pace 10% mais lento ⇒ ~82,6; sem NGP o dia usa pace bruto com `DailyLoad.confidence = MEDIUM` (§6.2).
- CTL/ATL: série constante → converge; TSB = CTL − ATL.
- ACWR: crônico 0 → `null`; 7d/28d conhecido.
- Monotonia: desvio 0 → `null` (não infinito).
- Nenhum resultado pode ser NaN/Infinity/negativo.

### 6.3 Prontidão

- Todos os inputs bons → verde, confiança alta.
- Sem HRV/RHR → confiança média, sem penalizar como recuperação ruim.
- Sono curto → no máximo âmbar + flag `SHORT_SLEEP`.
- Doença/lesão → vermelho + `ILLNESS_OR_INJURY`.
- RHR +7 por 2 dias → no máximo âmbar.
- Nenhum dado → âmbar neutro (50) + `INSUFFICIENT_DATA`, confiança baixa.
- Pesos renormalizados: remover componente não muda a escala dos demais.
- Limites 39/40/69/70.

### 6.4 Prescrição

- Semana de base respeita 80/20, 2 qualidades máximo, longão 25–30%.
- Progressão bloqueada se vermelho, ACWR > 1,5, sono < 6,5 h ou dor.
- Deload a cada 4ª semana.
- Taper reduz volume 40–60% e mantém intensidade.
- Nenhum plano coloca qualidade em dias consecutivos.
- Calor ajusta pace dentro da banda e nunca abaixo do limite seguro.
- Toda sessão tem ≥ 1 regra e ≥ 1 evidência.

## 7. Golden scenarios

Arquivos em `fixtures/golden/<cenario>/`:

```
input.json       # perfil, atividades, métricas, check-ins, data
expected.json    # saída do motor (com tolerância para doubles)
README.md        # o que o cenário prova
```

Cenários implementados hoje:

| ID | Prova |
|---|---|
| `G-LOAD-01` | TRIMP, rTSS, sRPE, CTL/ATL/TSB, ACWR e monotonia |
| `G-LOAD-02` | Série diária e PMC de 28 dias |
| `G-LOAD-03` | Cold start: 8 dias de carga + 13 de pré-história; `acwrReliable=false`, sem veto, volume mantido, copy "em calibração" |
| `G-PER-03` | Oportunidade de qualidade estrutural, longão honesto de 40 min e fácil de sexta |
| `G-PER-05` | Semana 5K do catálogo em BUILD (contínuo estruturado, strides EASY com estrutura, longão 45); PEAK específico; iniciante sem `QUALITY` |
| `G-PER-06` | 5K a 26 semanas: general BUILD com qualidade, bloco específico de 12 semanas (1 PEAK) e PEAK no pace previsto, com gap da meta ambiciosa |
| `G-UPGRADE-01` | Upgrade v6→v7: terça `DONE` preservada, sexta vira oportunidade, volume intacto |
| `G-VOL-02` | Treino extra de 28 min entra na base real (142 → alvo 151), adesão 3/3, copy "treino extra contou"; `LEGACY` 33 não infla a base |
| `G-TAPER-01` | Taper pela média de 3 semanas (120 → alvo 66/54; dias opcionais cabem em 65/45), fallback nomeado (140 → 75) e sem histórico sem percentual; semana mínima só quando o piso do estímulo excede o alvo |
| `G-LONG-RUN-RAMP-01` | Longão do iniciante 45 → 55 (+10), agenda 50, sem referência → 45 e piso vencendo um último longão de 30 |
| `G-QUALITY-ADJACENCY-01` | Longão de domingo bloqueia qualidade na segunda; qualidade movida, omitida sem dia seguro ou mantida sem plano anterior |
| `G-BEGINNER-TAPER-01` | Iniciante em taper/prova com 1 strides `EASY` ≤25 min e estrutura, zero `QUALITY`; sem dia seguro, omissão com copy |

Os quatro goldens de D3–D6 (`G-TAPER-01`, `G-LONG-RUN-RAMP-01`,
`G-QUALITY-ADJACENCY-01` e `G-BEGINNER-TAPER-01`) foram adicionados pelos ADRs
0066–0069 e rodam em `:core:domain:test` junto dos testes de contrato
(`TaperGoldenTest`, `LongRunRampGoldenTest`, `QualityAdjacencyGoldenTest` e
`BeginnerTaperStridesGoldenTest`).
| `G-READY-01` | Dia verde com dados completos |
| `G-READY-02` | Dados ausentes totais → não quebra, confiança baixa |
| `G-READY-03` | Sinal de doença/lesão suspende qualidade |
| `G-READY-04` | Sono curto bloqueia qualidade |
| `G-READY-05` | Matriz do check-in sem check-in/3-3-3-3/4-2-2-2/5-1-1-1 + gate (`R-READY-06`/`R-READY-03`/`R-PER-03`) |
| `G-DATA-02` | Sono plausível: 36 min suspeita, 6 h + cochilo válido, 5h30 e fragmentada curtas + gate |

Os cenários `G-001`…`G-006` continuam não existindo. O plano já tem os goldens
`G-PER-03`, `G-PER-05`, `G-PER-06`, `G-UPGRADE-01` e `G-VOL-02`; prescrição diária entra quando o
fluxo correspondente fechar. Plano e prescrição também são cobertos por testes
unitários determinísticos (`WeeklyPlanGeneratorTest`, `DailyPrescriptionEngineTest`,
`Cycle1RegressionTest`, `StructuralQualityTest`, `QualityPlanPropertiesTest`,
`PlanUpgradeTest`); um
golden novo só entra se o cenário provar algo que os testes de contrato não provam.

Doubles comparados com tolerância `1e-6`; inteiros exatos. `engineVersion` entra
no expected quando o cenário for auditado.

### 7.1 Regressões preparadas para o ciclo 1

A estratégia completa de C1-01 a C1-06 está em
[`docs/archive/PLANO_TECNICO_CICLO_1.md`](archive/PLANO_TECNICO_CICLO_1.md) §7, com matriz por
tipo (unitário, integração, migração, concorrência, WorkManager, data/fuso,
exclusão, decisão diária, vínculo e indicadores).

`core/domain/src/test/kotlin/com/meucoach/core/domain/prescription/Cycle1RegressionTest.kt`
contém 9 cenários executáveis e verdes:

- Disponibilidade configurada, espaçamento de qualidade, prontidão vermelha,
  adesão ignorando futuro/REST, ACWR desconhecido, cobertura insuficiente,
  plano no meio da semana começando em hoje, `DONE` sem evidência e progressão
  bloqueada por legado.

Regra: nenhum cenário do ciclo 1 permanece `@Ignore`. Quando uma correção entra,
o teste é habilitado no mesmo commit e passa a ser gate. Cenários que dependem
de classes inexistentes ficam documentados na matriz, não em estruturas
artificiais.

## 8. Testes de UI

- **Estados:** loading, empty, error, stale, success.
- **Acessibilidade:** `contentDescription` de gráficos, labels de botões, ordem de foco.
- **Formatação:** pace `7:40`, distância `5,11 km`, data pt-BR, unidade.
- **Interação:** trocar treino, concluir check-in, abrir "por quê".
- **Temas:** dark e light, fonte 100% e 200%.
- **Data e duração:** seguir `DESIGN_SYSTEM.md` §7.3. Testar dígitos crus, máscara visual, edição no meio, troca de unidade (`Minutos` × `Horas`), segmentos inválidos (minutos/segundos > 59), vazio opcional, zero inválido e fonte 200%.
- **Referência da meta:** pace/faixa sempre com unidade, passagens em diálogo rolável, `null` sem tempo-alvo, números tabulares, TalkBack e fonte 200% em tela estreita.
- **Screenshot:** tamanhos reais usados — 393×852 (principal), 360×760/800 (estreito) e capturas focadas de altura variável (ex.: 393×760, 393×1500) × 2 temas, apenas telas-chave.

Ferramentas: Compose UI Test, Robolectric (JVM), Roborazzi (screenshot), AndroidX Test (instrumentado). Sem Espresso puro; Compose-first.

**Regressão de fonte 200% (26/11/2026; bar em 72 dp em 30/11/2026):** a validação no S24 Ultra encontrou cortes na barra inferior, na lista de corridas, no detalhe da atividade e no card de prontidão do Hoje. A correção usa layouts empilhados quando `fontScale >= 1.5` (detalhe, trechos, comparativo e prontidão) e a barra com 72 dp + `navigationBarsPadding`, folga de 12 dp e labels de até 2 linhas. A lista de corridas passou a usar meses em cartão e linhas com bloco de data em 04/12/2026; em 200% o ritmo desce para uma linha própria e as métricas não cortam. Cobertura: `ActivitiesScreenTest`, `ActivitiesScreenshotTest`, `ActivityDetailScreenTest`, `ActivityDetailScreenshotTest`, `ActivityComparisonScreenshotTest`, `TodayPlanTest`, `TodayScreenshotTest` e `BottomBarScreenshotTest`; goldens `activities-narrow-200-dark`, `activity-detail-narrow-200-dark`, `activity-detail-splits-narrow-200-dark`, `activity-comparison-narrow-200-dark`, `today-narrow-200-dark` e `bottom-bar-narrow-200-dark`.

**Histórico de Corridas (04/12/2026):** `ActivityMonthSectionsTest` cobre agrupamento por mês no fuso exibido, ordem, totais e o mesmo mês em anos diferentes; `ActivityFormattersTest` cobre rótulo do mês, distância total, contagem, peças do bloco de data (dia/dia da semana/mês/hora), linha secundária e ritmo; `ActivitiesScreenTest` cobre mês recente rico (3+ corridas), mês recente escasso abrindo o anterior, expandir/recolher, teto de 10 com “Ver mais”, 200%, frase única de TalkBack e imports (falha visível + resumo neutro expansível); `ActivitiesScreenshotTest` cobre `activities-dark`, `activities-light` e `activities-narrow-200-dark`.

**Replay 3D ao vivo (04/12/2026, ADR 0077):** `StoryChaseCameraTest` cobre geometria geodésica, bearing por corda (350→10° sem salto), overview/chase/pullback, continuidade, rota inválida e progresso por vértice; `StoryRouteSourceTest` cobre a interpolação por progresso geográfico (o avatar não pode seguir o comprimento em pixels sob perspectiva), quebras entre contornos visíveis e trecho escondido sem marcador; `StoryRoutePainterTest` garante que o marcador devolvido é esse ponto; `StoryVisibleRegionTest` cobre o quadrilátero visível reto/rotacionado; `StoryRecipeCodecTest` cobre receita v3 e v1/v2→`AERIAL`; `OpenFreeMapStyleTest` cobre `building-3d` preservado e remoção de ícones/patterns; `StoryStudioContentTest` cobre seleção/TalkBack da câmera (e low-RAM desabilitado); `ActivityDetailViewModelTest` cobre `CHASE` sem Worker e Done/cancelado/erro. O caminho de captura (`MapView` texture mode/PixelCopy via `TextureView.getBitmap`) e o encoder Surface dependem de aparelho: checklist manual abaixo.

**Checklist manual do replay 3D (S24 Ultra; contrato da Activity validado em 04/12/2026 — itens 1 e 3–5 ainda pela UI):**
1. Corrida com GPS → Story Studio → Vídeo → Câmera → “Perseguição 3D” → Gerar vídeo (duração mínima de 45 s; 15/30 s desabilitados).
2. Durante a tela: mapa 3D com prédios, rota lima sobre as ruas, intro aérea → perseguição, cards com push-in, pullback no final; o avatar fica sobre o ponto do corredor, no fim do trecho já desenhado, sem atrasar nem adiantar; nenhuma linha atravessa a tela fora da rota quando o trecho anterior sai da câmera; progresso avança; Cancelar para limpo.
3. Ao terminar: MP4 em `Movies/MeuCoach` (1080×1920, 30 fps), capa 9:16 e pôster 4:5 em `Pictures/MeuCoach`; share individual e chooser.
4. Voltar ao detalhe: card Done com os três arquivos; gerar novamente sem duplicar.
5. Home/back durante o render: cancela com mensagem clara; nenhum MP4 parcial.
6. Aparelho low-RAM/emulador: “Perseguição 3D” desabilitada no Studio e a Activity recusa com mensagem para usar Aérea.

Screenshots atuais (197 goldens em `app/src/test/screenshots/`, Roborazzi + Robolectric Native Graphics):

| Grupo | Arquivos |
|---|---|
| Atividade | `activity-detail-dark`, `activity-detail-light`, `activity-detail-narrow-200-dark`, `activity-detail-splits-narrow-200-dark`, `activity-comparison-dark`, `activity-comparison-light`, `activity-comparison-narrow-200-dark`, `activity-comparison-free-dark` |
| Atividades | `activities-dark`, `activities-light`, `activities-narrow-200-dark` |
| Barra inferior | `bottom-bar-dark`, `bottom-bar-light`, `bottom-bar-narrow-200-dark` |
| Calibração | `calibration-dark`, `calibration-light`, `calibration-tier-b-dark`, `calibration-tier-b-light` |
| Check-in | `checkin-dark`, `checkin-light`, `checkin-heat-prefill-dark` |
| Coach Livre | `coach-livre-empty-dark`, `coach-livre-conversation-light`, `coach-livre-conversation-200-dark` (conversa chat-first atrás da flag; `coach-run-analysis-*` seguem os determinísticos legados) |
| Dados | `data-management-dark`, `data-management-light` (lixeira e opção de backup) |
| Guia | `guide-dark`, `guide-light` |
| Saúde | `health-dark`, `health-light`, `health-narrow-dark`, `health-charts-dark`, `health-recovery-dark`, `health-sources-dark`, `health-today-hint-dark` |
| Onboarding | `onboarding-dark`, `onboarding-light`, `onboarding-goal-dark`, `onboarding-routine-dark` |
| Perfil | `profile-dark`, `profile-light`, `profile-health-dark`, `profile-health-light`, `profile-race-dark`, `profile-race-light` |
| Story | `story-frame-dark`, `story-frame-logo-dark`, `story-final-dark`, `story-map-dark`, `story-final-map-dark`, `story-card-verdict-dark`, `story-final-verdict-dark`, `story-avatar-dark` |
| Hoje | `today-dark`, `today-light`, `today-narrow-dark`, `today-narrow-200-dark`, `today-checkin-pending-dark`, `today-checkin-pending-light`, `today-checkin-pending-narrow-200-dark`, `today-checklist-dark`, `today-plan-dark`, `today-plan-light`, `today-next-week-dark`, `today-briefing-dark`, `today-briefing-light`, `today-race-dark`, `today-race-light`, `today-race-narrow-dark`, `today-weather-dark`, `today-weather-light`, `today-weather-stale-dark`, `today-weather-narrow-200-dark`, `today-treadmill-heat-off-dark`, `today-treadmill-heat-on-light`, `today-treadmill-heat-off-narrow-200-dark`, `today-load-header-narrow-200-dark`, `today-load-header-narrow-200-light`, `today-load-chart-narrow-200-dark`, `today-load-chart-narrow-200-light`, `today-load-chart-empty-dark`, `today-load-chart-empty-light` |
| Replanejamento | `replan-dark`, `replan-light` |
| Tendências | `trends-dark`, `trends-light`, `trends-charts-dark`, `trends-volume-dark`, `trends-efficiency-dark`, `trends-readiness-dark` |
| Revisão semanal | `trends-weekly-review-dark`, `trends-weekly-review-light`, `trends-weekly-review-narrow-dark` |
| Tutorial | `tutorial-dark`, `tutorial-light`, `tutorial-2-dark`, `tutorial-2-light`, `tutorial-3-dark`, `tutorial-3-light` |

Goldens de P0-03 (29/11/2026): `today-load-header-narrow-200-{dark,light}` focam o card de carga em 360 dp/200% (número + unidade na mesma linha de base e delta neutro de uma linha); `today-plan-{dark,light}`, `today-plan-adjusted-dark` e `today-next-week-dark` foram regravados após revisão visual porque mostram o mesmo card. `today-{dark,light}`, `today-narrow-*`, `today-briefing-*` e os goldens de prova permaneceram estáveis.

Goldens de P0-04 (29/11/2026): `today-load-chart-narrow-200-{dark,light}` (360 dp/200%, dia de hoje zerado) e `today-load-chart-empty-{dark,light}` (semana toda zerada) capturam o nó do gráfico; `today-plan-{dark,light}` e `today-plan-adjusted-dark` foram regravados após revisão visual porque o gráfico entrou no viewport. Os demais goldens do Hoje e os de carga (header) permaneceram estáveis. O golden 200% também documenta o cap de tamanho dos rótulos do gráfico (um dia inteiro com labels cortados virou regressão durante a implementação).

Goldens de P0-05 (30/11/2026, D1 A+B): hierarquia nova do card (CTA acima da rationale, “Como executar”/“Já corri” terciárias, POR QUÊ tocável) regravou `today-dark/light`, `today-narrow-dark`, `today-next-week-dark`, `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark` e `today-workout-header-narrow-{dark,light,200-dark}` após revisão (mudança intencional de layout/labels). `today-race-*`, `today-briefing-*`, `today-load-header-*`, `today-load-chart-*` e `today-narrow-200-dark` ficaram estáveis (sheet, gráfico e header não mudados). `TodayLoadHeaderTest.setLoadState` agora rola até “Ver tendências” porque o card encurtado deixava valor/delta fora do viewport em 200% com scroll mínimo.

Goldens de P0-06 (30/11/2026, UX-HOJE-06): `bottom-bar-dark/light/narrow-200-dark` regravados após revisão (altura 68→72 dp, respiro top 8/bottom 12 dp; 200% quebra `Tendências` em 2 linhas sem sumir). Nenhum golden de tela driftou (as telas capturam conteúdo, não o `Scaffold` com a bar).

Goldens da revisão compacta da bottom bar (25/12/2026, ADR 0096 §6): `bottom-bar-dark/light/narrow-200-dark`, `tour-components-dark/light` e `tutorial-3-dark/light` regravados após revisão visual (altura 72→56 dp, padding vertical 8/12→6/6 dp, respiro inferior mantido em 12 dp (o ajuste a 8 dp encostou no handle de gestos do S24U e voltou a 12 dp no mesmo dia; 3 goldens bottom-bar-* regravados no ajuste, tour-components/tutorial-3 estáveis); cápsula 48×30 dp, ícone 20 dp e labels preservados; 200% segue quebrando `Tendências` em 2 linhas — revisão plena de acessibilidade adiada). Nenhum outro golden driftou.

Goldens de P1-07 (30/11/2026, D6 C + A): `replan-dark/light` regravados após revisão (badge “Ajuste · confiança média” junto ao título, primária + “Agora não” + overflow “⋮”; caption órfã e “Não sugerir hoje” removidos). Nenhum outro golden driftou além do flake preexistente do gráfico.

Goldens de P1-08 (30/11/2026, D5 A + C; validação no aparelho liberada pelo usuário 0 em 30/11/2026): `replan-dark/light`, `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-workout-header-narrow-{dark,light}` e `today-next-week-dark` regravados após revisão visual (só o pill interno `vX`/`vX → vY` sumiu do scroll; o deslocamento no diff é o header mais baixo, sem colisão, corte ou mudança de copy). Demais goldens do Hoje/Coach/nível/perfil/conteúdo estáveis.

Goldens de P1-09 (30/11/2026): `today-plan-dark/light` (“Replanejar semana”), `today-plan-adjusted-dark/narrow-200-dark` (“Feito” + “Era …”), `today-workout-header-narrow-{dark,light,200-dark}` (status “Ajustado”), `today-next-week-dark` (“Replanejar semana”) e `today-cycle-summary-dark` (“Ver caminho até a prova” em uma linha, sem corte) regravados após revisão visual (só copy do glossário). `replan-dark/light` intactos nesta fatia — o verify passou com os bytes da P1-08 antes de regravar (o card `MISSED_SESSIONS` não tem copy de motor).

Goldens de P1-10 (30/11/2026, UX-HOJE-10): 16 do `TodayScreenshotTest` (`today-dark/light/narrow-dark/narrow-200-dark`, `today-plan-dark/light/adjusted-dark/adjusted-narrow-200-dark`, `today-workout-header-narrow-{dark,light,200-dark}`, `today-next-week-dark`, `today-race-dark/light/narrow-dark`, `today-checklist-dark`) regravados após revisão visual (seta em navegação + `textSecondary` em secundários + 48 dp; sem colisão/corte; 200% mantém o wrap pré-existente de `Por que esta prontidão?`, pendente da UX-HOJE-12); `today-cycle-summary-dark` (seta + cinza no caminho) e `profile-race-dark/light` (seta + cinza + 48 dp em `Ver passagens por km`, bloco comum) regravados. `replan-dark/light` intactos (altura já contida pelo overflow de 48 dp).

Goldens de P1-11 (30/11/2026, UX-HOJE-11): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark` e `today-next-week-dark` (só o plano acima) regravados após revisão visual (divisor + overline “RESUMO DA SEMANA”; rationale curto por inteiro, sem colisão/corte; 200% termina em palavra completa). `replan-dark/light`, `today-dark/light`, `today-narrow-*`, `today-race-*`, `today-briefing-*`, `today-load-*`, `today-workout-header-*` e `today-cycle-summary-dark` intactos.

Goldens de P1-12 (30/11/2026, UX-HOJE-12): `today-plan-dark/light` e `today-plan-adjusted-dark` regravados após revisão visual (só métricas: rótulos curtos, unidade “carga” em linha própria, hints de 1 linha, divisores; baselines alinhados, sem colisão/corte). `today-plan-adjusted-narrow-200-dark` (métricas fora do viewport), `today-next-week-dark`, `replan-*`, `today-dark/light`, `today-narrow-*`, `today-race-*`, `today-briefing-*`, `today-load-*`, `today-workout-header-*` e `today-cycle-summary-dark` intactos.

Goldens de P1-13 (30/11/2026, UX-HOJE-13): `today-dark/light`, `today-narrow-dark`, `today-next-week-dark` (Prévia) e `today-workout-header-narrow-dark/light` (POR QUÊ) regravados após revisão visual contra a matriz (só cor de texto/ícone; sem colisão/corte). `replan-*`, `today-plan-*`, `today-race-*`, `today-briefing-*`, `today-load-*` e `today-cycle-summary-dark` intactos.

Goldens de P1-14 (30/11/2026, UX-HOJE-14): `today-workout-header-narrow-dark/light` e `today-workout-header-narrow-200-dark` regravados após revisão visual (título real primeiro, “No lugar de …” abaixo do badge, POR QUÊ sem a frase repetida; 200% quebra o contexto em 2 linhas em fronteira de palavra, sem colisão/corte). `replan-*`, `today-plan-*`, `today-dark/light`, `today-narrow-*`, `today-race-*`, `today-briefing-*`, `today-load-*` e `today-cycle-summary-dark` intactos.

Goldens de P1-15 (30/11/2026, UX-HOJE-15): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark` e `today-next-week-dark` regravados após revisão visual (só a caption “Gera uma sugestão; aplicar é opcional.” + deslocamento do card abaixo; sem colisão/corte; 200% em 2 linhas em fronteira). `replan-*`, `today-workout-header-*`, `today-dark/light`, `today-narrow-*`, `today-race-*`, `today-briefing-*`, `today-load-*` e `today-cycle-summary-dark` intactos.

Goldens de P2-07a A6 (05/12/2026): `today-weather-{dark,light,stale-dark,narrow-200-dark}` capturam o card compacto com previsão fresca, tema claro, cache >3 h e 360 dp/200%. Os demais goldens do Hoje não driftaram porque o estado de teste não liga o opt-in; a linha da data perdeu apenas o sol/temperatura falsos quando havia cidade.

Goldens de P2-07a A7 (05/12/2026): `checkin-heat-prefill-dark` captura o switch ligado e a legenda de hora/fonte quebrando em duas linhas; a captura rola até “Está muito calor?” para o card entrar no viewport. `checkin-dark` e `checkin-light` permaneceram idênticos porque o estado base não tem preenchimento de clima.

Goldens de UX-REPLAN-01 (15/12/2026): novos `move-session-review-{dark,light}` capturam a revisão “Sugestão pronta” dentro do sheet de “Mudar treino de dia” (card de sugestão sem supressão automática + “Escolher outro dia”); os goldens existentes de `MoveSessionScreenshotTest`, `WeekDayPreferenceScreenshotTest`, `TodayScreenshotTest` e `ReplanScreenshotTest` permaneceram bytes-idênticos.

Goldens de UX-HOJE-21 (16/12/2026): novos `today-treadmill-heat-off-dark`, `today-treadmill-heat-on-light` e `today-treadmill-heat-off-narrow-200-dark` capturam o switch “Correr na esteira hoje” no fim do card “Treino de hoje”, desligado no dark, ligado no light e desligado em 360 dp/200%; os goldens de clima existentes permanecem idênticos porque o card de clima não mudou e o estado base dos testes não liga o override.

Goldens de 22/12/2026 (hierarquia do check-in no Hoje): novos `today-checkin-pending-dark`, `today-checkin-pending-light` e `today-checkin-pending-narrow-200-dark` capturam o card de prontidão com dados parciais e sem check-in (nota “A prontidão ainda não inclui o check-in de hoje.” + link “Fazer check-in →” antes de “Por que esta prontidão?”/“Ver recuperação”) em 393 dp dark/light e 360 dp/200% dark, sem colisão/corte; o card “Check-in de hoje” pendente vai para depois do treino (posição travada por `TodayCheckInEntryTest`) e os goldens existentes do Hoje permanecem bytes-idênticos porque o estado base tem check-in salvo.

Goldens de 26/12/2026 (destaque do check-in na prontidão): os 3 goldens `today-checkin-pending-{dark,light,narrow-200-dark}` foram regravados após revisão visual e agora capturam a pill “Check-in pendente” no cabeçalho, o bloco `accentSoft` com ícone/título “Falta o check-in de hoje”/corpo de consequência e o `McSecondaryButton` “Fazer check-in”, separado dos links neutros por `McDivider`; em 200% (360 dp) a pill e o bloco quebram em linhas sem corte e a ação continua alcançável; os demais goldens do Hoje permanecem bytes-idênticos porque o estado base tem check-in salvo.

`./gradlew :app:recordRoborazziDebug` atualiza os goldens;
`./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"` falha se a tela mudar.
`check` **não** verifica goldens: o gate visual é explícito e roda em invocação própria,
para não disputar frames com a suíte lógica. O CI roda a verificação e publica o diff em
artifacts. Não há dados de saúde nas imagens (fixture sintética).

Goldens de C3-06: `profile-race-{dark,light}` e `today-race-{dark,light,narrow-dark}` foram regravados com o bloco “Referência da meta” e os mesmos fixtures sintéticos.

Goldens de D6-B (ADR 0036): os mesmos `profile-race-{dark,light}` e `today-race-{dark,light,narrow-dark}` foram regravados com o bloco “Previsão de referência” (tempo, faixa, confiança, fonte e aviso de não garantia), ainda com fixtures sintéticos.

Correção visual da previsão (30/11/2026): `profile-race-{dark,light}` e `today-race-{dark,light}` regravados com a linha “Meta × previsão” sem colisão (gap mínimo de 12 dp, valor à direita) e confiança via `McConfidenceBadge`; `today-race-narrow-dark` intacto (bloco fora do viewport). Regressão: `RaceEventSectionTest` compara os bounds de `race-prediction-gap-label` e `race-prediction-gap` (≥11 dp) e exige `race-prediction-confidence`.

Goldens de FR-010: `activity-comparison-{dark,light}` e `activity-comparison-free-dark` capturam o card isolado (tema escuro/claro e treino livre).

Goldens de FR-011: `trends-weekly-review-{dark,light,narrow-dark}` capturam o card isolado com adesão, volume, zonas, prontidão, sono e observações. `PeriodComparisonScreenshotTest` (ADR 0098) cobre os 7 goldens novos `period-comparison-{dark,light,evolution-dark,volume-dark,intensity-dark,economy-dark,narrow-200-dark}`: seletor A×B, hero, gráfico mensal por métrica (A lavanda/B lima), volume/rotina, ritmo-FC-economia por modalidade, gráfico de economia e 200% empilhado; os goldens de Tendências (`trends-{dark,light,efficiency-dark,readiness-dark,volume-dark,weekly-review-narrow-dark}`) foram regravados após revisão visual por causa do card de entrada e da posição de scroll (conteúdo dos cards inalterado). `HealthMetricsScreenshotTest`, `TrendsFullScreenshotTest` e `WeeklyReviewScreenshotTest` usam `captureStableScreenshot`, que espera 8 quadros idênticos (~700 ms) e, nos gráficos, 1 s real inicial; o helper não faz nada quando nenhum modo do Roborazzi está ativo. É uma proteção geral de captura; o flake de gráficos foi eliminado na raiz pelo modelo síncrono (abaixo).

Goldens de ADR 0070: `today-next-week-dark` cobre o card da prévia da próxima semana com o selo “Prévia” e o treino forte condicionado; `onboarding-routine-dark`, `profile-health-{dark,light}` e `trends-weekly-review-{dark,light,narrow-dark}` foram regravados com o horário habitual, a linha “Horário habitual” e o bloco “Próxima semana”.

Goldens e testes do ADR 0072: `cycle-overview-{dark,light}`, `cycle-overview-narrow-200-dark`, `cycle-overview-no-race-dark` e `today-cycle-summary-dark`; `CycleOverviewCalculatorTest` (6 semanas, prova além do horizonte, prova no meio da semana, parcial, sem prova, descarga confirmada/condicional/sem histórico, taper/peak sem descarga, prova alterada, recuperação, determinismo), `FutureWeekIsolationTest` (prévia futura não muda volume/meso/taper), `CycleOverviewFormatTest`, `CycleOverviewSheetTest` (loading/empty/failed/ready e TalkBack) e `CycleOverviewTodayTest`/`RaceEventSectionTest` (entrada e sheet). O bloco “Próxima semana” da revisão ganhou o intervalo de datas; o golden de revisão foi regravado.

Goldens de C3-07: **nenhum golden novo**. A recuperação só aparece quando existe prova `COMPLETED` com janela ativa e o estado de demo não tem janela; `TodayRecoveryTest` cobre a linha “Recuperação após a prova · dia N de M · até dd/mm” no card e o downgrade da prescrição.

Gráficos síncronos (12/11/2026): `McLineChart`/`McBarChart` montam um `CartesianChartModel` com `LineCartesianLayerModel.build`/`ColumnCartesianLayerModel.build` e passam `model` ao `CartesianChartHost`. O Vico renderiza esse caminho de forma síncrona; o antigo `CartesianChartModelProducer` aplicava o modelo em outro dispatcher e o Roborazzi podia capturar eixos sem série (`health-charts-dark`, `health-recovery-dark`). O componente não expõe mais `mc-chart-loading`: `mc-chart-ready` está presente desde a primeira composição. `ChartRenderTest` compõe linha e barra com uma cor exclusiva e exige pixels dessa cor após `waitForIdle`, travando a regressão.

Goldens de calibração: `calibration-{dark,light}` cobrem a tela com a ação “Estimar pelos meus treinos” e o resultado Tier A; `calibration-tier-b-{dark,light}` rolam até o resultado Tier B e capturam o rótulo de estimativa, a copy honesta, VDOT/LTHR/ritmo e o salvamento explícito. T-27/F-03: o alerta de candidato estruturado e a contagem de exclusão só aparecem quando há vínculo/sessão estruturada, então esses goldens não mudam; os ramos novos são cobertos por `CalibrationScreenTest`.

`McLineChart`/`McBarChart` expõem `mc-chart-ready` desde a primeira composição; testes de
screenshot podem esperar pela tag para garantir que o gráfico entrou na árvore. O gate visual
roda em invocação própria (`verifyRoborazziDebug --tests "*ScreenshotTest"`), porque a suíte
inteira pode disputar frames com o Compose/Roborazzi.

### 8.1 Relógio virtual nos testes de ViewModel

- O padrão da suíte é `runBlocking` + `UnconfinedTestDispatcher` (via `setMain`) + `withTimeout` real.
- `UnconfinedTestDispatcher` executa ansioso, mas virtualiza `delay` sem `runTest`: um `delay` no código nunca dispara sozinho. Avance manualmente com `dispatcher.scheduler.advanceTimeBy(...)` antes de esperar o efeito.
- `runTest` + `StandardTestDispatcher` é a alternativa para controlar o tempo, mas exige bombear emissões assíncronas (Room/invalidação) com `advanceUntilIdle`; prefira o padrão da suíte quando houver Room no caminho.

## 9. Health Connect

- Interface `HealthConnectSource` + fake para testes.
- Testar: permissões negadas, app ausente, dados vazios, dados parciais, registro duplicado, fuso.
- Nunca usar dados reais no CI.
- Teste manual documentado no `RUNBOOK.md` com o dispositivo do usuário.

## 10. CI

```yaml
- ./gradlew spotlessCheck check :core:domain:koverVerify :app:assembleDebug
- ./gradlew :app:verifyRoborazziDebug --tests "*ScreenshotTest"
```

- JDK 17, SDK 37, build-tools 37.
- Cache Gradle.
- `check` cobre a lógica; o gate de goldens é a invocação própria de `verifyRoborazziDebug`
  com os testes de screenshot, para não disputar frames com a suíte lógica.
- Relatórios de teste, Kover e lint como artifacts em toda execução (`if: always()`); o diff do Roborazzi também é publicado.
- **Não há** nightly de emulador nem `connectedDebugAndroidTest`; instrumentados dependem de decisão de distribuição (TEST-01).
- Branch protection: CI verde obrigatório.

### 10.1 Flakes conhecidos (C4-56, 18/11/2026; Story ampliado em 26/11/2026)

Testes que caem de forma intermitente sob paralelismo/carga e passam isolados; nenhum é da área alterada quando aparece. A suíte completa é validada com `--rerun-tasks --no-parallel`. Nenhum flake é `@Ignore`.

| Teste | Sintoma | Contexto | Comando que fica verde |
|---|---|---|---|
| `MetricsImportViewModelTest` | Timeout de 30 s (`withTimeout`) na suíte cheia | Arquivo não tocado pela task; verde isolado e na reexecução | `./gradlew :app:testDebugUnitTest --tests "*MetricsImportViewModelTest"` |
| `TutorialSystemBackTest` | Cascata `UncaughtExceptionsBeforeTest` ("Database is closed", invalidation tracker Room vazado entre testes) | Vítima de vazamento de transação de outro teste sob carga; verde isolado. Em 3.3-B a origem foi corrigida: `TodayViewModelPersistTest` cancela os `viewModelScope` antes de fechar o banco; 2 execuções completas verdes depois disso (com e sem `--no-parallel`). | `./gradlew :app:testDebugUnitTest --tests "*TutorialSystemBackTest"` |
| `TodayViewModelPersistTest` | `TimeoutCancellationException` de 5 s (`withTimeout`) na suíte cheia | Caso “upgrades a stale stored week on opening”; verde 5× isolado e na reexecução da suíte completa | `./gradlew :app:testDebugUnitTest --tests "*TodayViewModelPersistTest"` |
| `ReplanViewModelTest` (“a suppressed suggestion stays hidden but the explicit request still works”) | `TimeoutCancellationException` na suíte cheia | Caso não tocado pelo ADR 0070; verde isolado e na reexecução completa (27/11/2026) | `./gradlew :app:testDebugUnitTest --tests "*ReplanViewModelTest"` |
| `StoryStudioContentTest` (“describes the preview”) | `waitUntil` de 10 s esperando a prévia sair de `Loading` | Render de frames fora da main (`Dispatchers.Default`) sob carga; desde a Fatia 6 os estados `Loading`/`Empty`/`Error` têm testes próprios sem depender do renderer, mas o caso antigo continua sensível à carga. | `./gradlew :app:testDebugUnitTest --tests "*StoryStudioContentTest"` (ou a suíte com `--no-parallel`) |
| `StoryStudioScreenshotTest` | Timeout/verify da captura quando roda junto da suíte lógica | Frames Robolectric pesados; inclui o golden `story-studio-video-narrow-200-dark` (360 dp/fonte 200%). O gate visual é explícito e roda isolado. | `./gradlew :app:verifyRoborazziDebug --tests "*StoryStudioScreenshotTest"` |
| `ArtStudioContentTest` (“a saved png confirms the gallery path in a snackbar”) | `ComposeTimeoutException` de 10 s na suíte cheia | Render/export de Arte sob carga, não tocado pelo ADR 0072; verde isolado | `./gradlew :app:testDebugUnitTest --tests "*ArtStudioContentTest"` |
| `ArtPngExportTest` (FileProvider/`shareUri`) | URI nulo/inconsistente entre classes Robolectric | O `FileProvider` cacheia o root por autoridade; o diretório de cache muda a cada sandbox. O contrato do intent é coberto por `InstagramStoryShareTest`; a validação do URI fica no aparelho (ADR 0076). | `./gradlew :app:testDebugUnitTest --tests "*InstagramStoryShareTest"` + teste manual no S24 |

- **18/11/2026 (apagar individual):** `TodayViewModelPersistTest`
  (“upgrades a stale stored week on opening”) falhou uma vez na suíte cheia por
  uma corrida do próprio teste: esperava `plan != null` e assertava
  `completionMessage`, que é emitido depois. Passou a esperar também a mensagem;
  nenhum assert foi reduzido e não era flake de infraestrutura.
- **18/11/2026 (goldens da bar):** `CoachViewModelTest` falhou uma vez com
  “Dispatchers.Main is used concurrently with setting it” no `tearDown`: o novo
  coletor do histórico ainda usava o Main ao resetar o dispatcher. O teste agora
  cancela os `viewModelScope` e drena o looper antes de fechar o banco/resetar o
  `Main` (mesmo padrão do `TodayViewModelPersistTest`), sem reduzir assert.
- **23/11/2026 (timeout pós-pull):** `TodayViewModelPersistTest`
  (“upgrades a stale stored week on opening”) estourou o `withTimeout(5_000)`
  na primeira execução após atualizar 75 commits, com `assembleDebug` + `check`
  e compilação dos módulos em paralelo (`org.gradle.parallel=true`, 8m59s).
  Verde 5× isolado e na suíte completa reexecutada (1.304 testes, 1m18s); o gate
  final (`assembleDebug check spotlessCheck koverVerify`) passou.
- **26/11/2026 (Fatia 6 Story):** a prévia ganhou estados explícitos
  `Loading`/`Empty`/`Error`; `StoryStudioContentTest` cobre os três sem depender
  do renderer. O golden `story-studio-video-narrow-200-dark` foi criado com
  360 dp e fonte 200%; o segmento de frames usa largura intrínseca nesse
  tamanho para não cortar “Abertura”. Os flakes de Story continuam valendo sob
  carga e ficam listados acima.

Política: flake não se ignora (`@Ignore` proibido) nem se "conserta" reduzindo assert; registra-se aqui com sintoma, contexto e o comando que fica verde.

## 11. Cobertura

| Módulo | Meta | Verificação |
|---|---|---|
| `core:domain` | ≥ 85% linhas (atual 97,55%) | Kover `:core:domain:koverVerify` |
| Pacote `parser.fit` | ≥ 90% branches (atual 93,01%) | `verifyParserBranchCoverage` (XML do Kover) |
| `core:data` | ≥ 85% linhas (atual 85,15%) | Kover `:core:data:koverVerify` em `check` (T-03, 13/11/2026) |
| `app` | ≥ 78% linhas (atual 78,44%) | Kover `:app:koverVerify` em `check` (T-03, 13/11/2026) |
| `core:model` | sem gate | — |
| `core:designsystem` | sem gate | — |

`core:domain`, o pacote FIT, `core:data` e `:app` têm gate bloqueante hoje. Os gates
Android foram introduzidos em 13/11/2026 no valor medido então; a política é subir a
meta conforme a cobertura melhora e nunca baixá-la. Exclusões permitidas: código
gerado, `data class` triviais, `MainActivity`, previews. Toda exclusão é
justificada no build.

## 11.2 Detekt (T-02, 13/11/2026)

Análise estática bloqueante em `check` para os 5 módulos (`detekt.yml` compartilhado
em `config/detekt/`). Política: `maxIssues: 0`; a dívida pré-existente vive no
baseline por módulo (`config/detekt/baseline.xml` de cada módulo) e código novo
não pode adicionar achados. O gate cobre só fontes de produção (`src/main`); testes
ficam fora. Configuração ajustada para Compose: `FunctionNaming` e limites de
assinatura ignoram `@Composable`, `MagicNumber` e `MatchingDeclarationName`
desligados (convenções do projeto), `TooGenericExceptionCaught` permite os nomes de
catch `e`/`error`/`expected`/`_` (convenção de borda do import — a falha é
registrada, não engolida; `SwallowedException` segue ativa). Justificativa de
dependência (regra 8): ferramenta de build, zero impacto no APK, Apache-2.0.

Exceção conhecida: os 7 achados de `core:domain` em `MacroPlan`, `MesoCycle` e
`WeeklyPlanGenerator` (ADR 0043) entraram no baseline em 16/11/2026 porque o
código já estava commitado e o `check` estava vermelho. São dívida **rastreada**
em `ROADMAP.md` (REF-01), não perdão: o item só fecha quando as entradas saírem
do baseline sem mudança de comportamento. **Em 26/11/2026 o baseline ainda
contém as 7 entradas e REF-01 continua aberto**; a Fatia 7 não removeu baseline
nem “fechou” dívida por documentação.

## 11.1 Teste manual de notificações

Em aparelho/emulador API 33+:

1. Instalar o APK e aceitar a permissão de notificações.
2. Abrir o app e confirmar o canal "Lembretes de treino" em Configurações → Apps → MeuCoach → Notificações.
3. Com check-in pendente e um treino `PLANNED` para hoje, disparar os workers:
   `adb shell cmd jobscheduler run -f com.meucoach.app <job-id>` ou aguardar 7h/18h.
4. Tocar na notificação de treino: deve abrir Hoje.
5. Tocar na notificação de check-in: deve abrir o check-in.
6. Fazer o check-in e confirmar que o lembrete seguinte não aparece.

## 12. Definition of Done

Uma tarefa só termina quando:

- [ ] Código compila (`assembleDebug`).
- [ ] Testes novos cobrem o comportamento e falham sem a correção.
- [ ] `./gradlew check` verde.
- [ ] `./gradlew spotlessCheck` verde.
- [ ] `koverVerify` verde (quando aplicável).
- [ ] Lint sem erros.
- [ ] Documentação atualizada (se mudou regra, dado ou UX).
- [ ] `docs/PROGRESS.md` atualizado.
- [ ] Nenhum dado real de saúde no diff.

## 13. Comandos

```bash
./gradlew test
./gradlew :core:domain:test --tests "*Readiness*"
./gradlew check
./gradlew spotlessApply
./gradlew koverHtmlReport
./gradlew :app:assembleDebug
./gradlew :app:connectedDebugAndroidTest   # device/emulador
```

## 14. Riscos de teste

| Risco | Mitigação |
|---|---|
| Fixtures reais vazarem | `.gitignore`, revisão manual, script de sanitização |
| Parser FIT frágil | Golden + referência + fuzz leve |
| Fórmulas com erro sutil | Casos à mão + referência independente |
| Screenshot flaky | Robolectric NATIVE, versão fixa, tolerância e espera por frame estável (`captureStableScreenshot`) |
| Testes lentos | Separar unit/instrumentado; cache |
| Cobertura performática | Focar em branches críticos, não em getters |
