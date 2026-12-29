# Auditoria crítica — tela Corridas e telas de corrida importada

**Data:** 27/12/2026
**Escopo:** `ui/activities/*` (histórico, agrupamento por mês, importação) e `ui/activitydetail/*` (detalhe, comparação, gráfico, rota, zonas, trechos, insights, Story Studio e Art Studio), mais ViewModels, controllers, formatters, use cases, repositórios/DAOs, parsers, exportadores e testes diretamente consumidos por essas telas.
**Status:** relatório + plano de correção; **Fases 0–5 implementadas em 27–28/12/2026** (ADRs 0101–0102 e 0106–0109, Room v36), com pendências de polimento registradas no §7. A implementação ocorreu em fatias com delegação aos agentes especialistas e TDD.

**Metodologia:** leitura própria das telas e dependências + 5 frentes especialistas em paralelo (arquitetura/código, performance, UI/UX e acessibilidade, produto/design, dados/testes/privacidade), consolidadas pelo arquiteto chefe com validação pontual no código. Achados duplicados entre frentes foram fundidos; dois pontos levantados foram ajustados/descartados na consolidação (ver §2).

---

## 1. Resumo executivo

A base é sólida: o domínio é puro e determinístico (comparação, zonas, insights, rota, story), a UI não decide regra de treino, a honestidade de ausência aparece em vários pontos (treino livre sem alvo inventado, linhas de comparação só com os dois lados, `—` para pace/FC ausentes, nota de “tempo total incluindo pausas”), a importação é local/deduplicada, o Story em background usa WorkManager/FGS e há bons alvos de toque, goldens dark/light/200% e testes de ViewModel.

Ainda assim, a auditoria encontrou **68 achados consolidados: 20 Altos, 37 Médios e 11 Baixos (nenhum Crítico)**. O padrão central é: **a tela mostra números que podem estar errados ou otimistas demais, e o fluxo tem becos sem saída que corroem a confiança no dado**. Os riscos mais sérios:

1. **Integridade do que é exibido:** pace FIT calculado com tempo decorrido (ignora tempo em movimento), distância ausente virando `0,00 km`, “Tudo dentro do planejado.” quando parte dos alvos não foi medida, “Salvo.” otimista na modalidade que ainda deixa comparação/insights/calibração obsoletos, zonas de FC sem cobertura.
2. **Loop quebrado:** o detalhe não recarrega ao voltar da calibração; corrida importada fora do “hoje” nunca pode ser vinculada a um treino; avisos do parser nunca ficam legíveis; cards de importação são becos sem saída.
3. **Privacidade/documentação:** o Story baixa tiles de terceiros, mas o `PRIVACY.md` não lista mapas e a copy diz de forma absoluta que “nenhuma coordenada sai do aparelho”; o export JSON leva serial do dispositivo, `deviceName`, `rawFilePath` e nome de arquivo sem aviso.
4. **Acessibilidade e 200%:** botões de nudge com descrição no nó errado (sem ação), “selecionado” duplicado no TalkBack, zonas de FC quebrando em 200%, gráfico sem eixos/unidades nem resumo acessível, progresso de exportação mudo.
5. **Performance:** prévia da foto viva renderiza 540×960 a 10 fps refazendo layout/texto/rota por frame; abertura do detalhe faz I/O e cálculo de amostras na Main; gráfico/rota reprocessam 10k amostras na composição; export da foto viva roda no `viewModelScope` sem FGS.
6. **Dívida estrutural:** `ActivityDetailViewModel` virou god-object (20 dependências + 502 linhas de extensões que contornam o gate de `LargeClass`), controller de foto viva tem corrida entre cancelar/iniciar export e escrita cross-thread, e as máquinas de export de arte e foto viva são duplicadas.

### Top 12 para atacar primeiro (valor × risco)

| # | ID | Achado | Sev. | Esforço |
|---|---|---|---|---|
| 1 | DAD-04 | Modalidade: “Salvo.” antes de salvar, falha engolida e derivados obsoletos | Alto | M |
| 2 | DAD-01 | FIT: ritmo médio usa tempo decorrido e ignora tempo em movimento/`avg_speed` | Alto | M |
| 3 | DAD-02 | Distância ausente vira `0,0` e é exibida como “0,00 km” | Alto | G |
| 4 | DAD-03 | “Tudo dentro do planejado.” com alvos prescritos não medidos | Alto | M |
| 5 | PRD-03 | Detalhe não recarrega ao voltar da calibração/mudança externa | Alto | P-M |
| 6 | PRD-01/02 | Cards de importação sem ação; duplicado conta como concluído; progresso escondido e dependente de notificação | Alto | M |
| 7 | PRV-01 | Tiles de mapa saem do aparelho sem constar no PRIVACY; copy absoluta enganosa | Alto | M |
| 8 | PRV-03 | Apagar diz “não pode ser desfeita”, mas há lixeira de 7 dias; foto é apagada definitivamente no soft-delete | Alto | M |
| 9 | ARQ-02 | Corrida entre cancelar/novo export da foto viva e escrita de estado fora da Main | Alto | M |
| 10 | DAD-05 | Zonas de FC sem cobertura, rótulos fora do DS, barra sem semântica e quebra em 200% | Alto | M |
| 11 | UIX-01/02 | Falhas de acessibilidade no nudge e nos controles selecionáveis do Studio | Alto | P-M |
| 12 | PER-01/02 | Prévia da foto viva 10 fps pesada e abertura do detalhe com trabalho pesado na Main | Alto | M-G |

---

## 2. Achados descartados ou ajustados na consolidação

- **Atribuição OSM/OpenFreeMap no Story:** o agente de privacidade sugeriu que a imagem exportada omitia atribuição por causa de `withAttribution(false)` no snapshotter; o código renderiza a atribuição em `StoryBackdropRenderer.kt` (texto “© OpenStreetMap · OpenFreeMap …”). **A alegação de atribuição ausente foi descartada.** Permanecem válidos a omissão no `PRIVACY.md` e o excesso de confiança da copy (“nenhuma coordenada exata sai do aparelho”), porque há requisição de tiles/relevo a terceiros.
- **Contagem de `@Test` no `docs/TESTING.md`:** a divergência apontada (4.875 documentado × 4.907 na árvore) vem de alterações não commitadas e **fora do escopo** em `ui/today` e testes de Hoje/domínio no working tree atual. Não é defeito desta auditoria; o commit/etapa que consolidar aquele trabalho deve rodar `tools/check_docs.py`. Nossa implementação não deve tocar nesses arquivos.
- **Página de testes:** `ActivityChartDataTest`, `ActivityDetailViewModelTest` (73 testes), `ArtStudioContentTest` (87), `StoryStudioContentTest` (27) e goldens existem de fato; as lacunas são específicas e estão em TST-01.

---

## 3. Achados consolidados

Legenda de esforço: **P** = pequeno (horas), **M** = médio (1–2 dias), **G** = grande (vários dias / exige ADR ou schema).

### 3.1 Dados e domínio (DAD)

**DAD-01 · Alto · FIT calcula pace médio com tempo decorrido e ignora tempo em movimento/`avg_speed`**
- Evidência: `core/domain/.../parser/fit/FitParser.kt:76-95,252-266`; `ActivityDetailScreen.kt:615-637`; `ActivityRepository.kt:506`; `SessionComparison.kt:152`.
- Problema: em FIT com pausas (`total_elapsed_time` 60 min, `total_timer_time` 45 min, 8 km), “Ritmo médio” mostra 7:30/km em vez de ~5:37/km, mesmo exibindo “Movimento 45:00”. A nota de tempo total só aparece quando `movingTimeSec == null` (caso TCX/GPX), não quando FIT tem elapsed ≠ timer. Contamina comparação e qualquer consumidor do pace persistido.
- Recomendação: usar `movingTimeSec` (ou `avg_speed` da sessão) quando presente; alinhar rótulo/nota; testes FIT com `elapsed > timer` e com/sem distância. **Esforço: M.**

**DAD-02 · Alto · Distância ausente vira `0.0` e é exibida como “0,00 km”**
- Evidência: `FitParser.kt:89-91,230`, `GpxParser.kt:55-56`, `TcxParser.kt:64-67`; `ActivityImport.kt:16,44-46`; `ActivityDetailScreen.kt:600-613`; `ActivityFormatters.kt:67-71`; contraste em `ActivityComparisonFormat.kt:29-31,107-110`, que trata `0.0` como ausência.
- Problema: viola AGENTS §3.7 (“dado ausente é `null`, nunca `0`”). Esteira sem distância ou GPX sem velocidade/posições aparece como “0,00 km” na lista/detalhe e “—” na comparação.
- Recomendação: tornar presença de distância explícita no modelo/entidade/export/UI (nullable ou flag de cobertura), com migração aditiva, ADR curto se alterar modelo canônico, e exibir `—`/“sem distância no arquivo”; testes de parser e UI. **Esforço: G.**

**DAD-03 · Alto · “Tudo dentro do planejado.” mesmo quando alvos prescritos não foram medidos**
- Evidência: `ActivityComparisonFormat.kt:17-67,74-103`; `SessionComparison.kt:127-132` (`hasComparableTarget` conta qualquer veredito).
- Problema: plano com duração + FC/ritmo e corrida sem FC/pace gera só o veredito de duração; os alvos sem medição somem das linhas e o resumo afirma conformidade total. Ausência vira conformidade, o oposto de “ausência reduz confiança”.
- Recomendação: resumo ciente de cobertura (“Avaliado: duração. Sem dado para FC.” ou suprimir o positivo); testes com plano multi-alvo e realizado parcial. **Esforço: M.**

**DAD-04 · Alto · Salvar modalidade: “Salvo.” otimista, falha engolida e derivados obsoletos**
- Evidência: `ActivityDetailScreen.kt:763-801`; `ActivityDetailViewModel.kt:186-204,907-922`; `ActivityDetailScreenTest.kt:116-144,165-184`; `ActivityDetailViewModelTest.kt` sem teste de `updateModality`.
- Problema: `justSaved = true` é setado antes do resultado; repositório retornando `false`/exceção não gera erro. Após salvar, só `activity` muda: `comparison` mantém veredito de ritmo do modo antigo, `insights` mantêm copy outdoor, `calibrationCandidate` pode continuar aparecendo para esteira (ou não aparecer ao corrigir para rua) e o plano do Story não é reconstruído. “Salvo.” não está em `liveRegion`.
- Recomendação: estado `Idle/Saving/Saved/Error` no VM/UI, botão desabilitado durante save, confirmação só após sucesso com anúncio acessível; recalcular derivados via domínio/use case; testes de sucesso, falha e recálculo. **Esforço: M.**

**DAD-05 · Alto · Zonas de FC: sem cobertura, rótulos fora do DS, barra sem semântica e quebra em 200%**
- Evidência: `HrZoneDistributionCalculator.kt:26-54`; `ActivityZones.kt:43-111`; `docs/DESIGN_SYSTEM.md:103-111`; `ActivityDetailScreenshotTest.kt:64-79`.
- Problema: o cálculo ignora intervalos sem FC e apresenta percentuais sobre o tempo coberto como se fossem da corrida inteira (40 min com FC em 3 min mostra 100% desse recorte sem aviso). Rótulos (`Muito leve/Fácil/Forte/Máximo`) divergem do canônico (`Recuperação/Base/Moderado/Limiar/VO2max`). A barra não tem descrição acessível e, em 200%, `width(112.dp)`/`width(48.dp)` quebram “Z5 · Máximo” e “100%”.
- Recomendação: expor cobertura (`coveredSec`/total) e mostrá-la (“X de Y min com FC”) ou suprimir percentual com cobertura baixa; usar rótulos canônicos de uma fonte única; layout adaptativo em 200% (`Column`/weights) e `contentDescription`/resumo da barra; testes de cobertura parcial, semântica e golden 200% rolado. **Esforço: M.**

**DAD-06 · Médio · Esteira sob prescrição por RPE ainda mostra a linha “Ritmo” (alvo de rua × pace do cinto)**
- Evidência: `SessionComparison.kt:185-198` (suprime `paceVerdict` para esteira + RPE) × `ActivityComparisonFormat.kt:40-48` (linha adicionada sempre que plano tem pace e realizado tem pace); sem teste de esteira no formatter.
- Recomendação: carregar comparabilidade de pace em `SessionComparison` (ou derivar de `paceVerdict == null` + flag explícita) e omitir/rotular a linha; teste de formatação de esteira. **Esforço: P-M.**

**DAD-07 · Médio · Insights dividem voltas por contagem e dão hipótese de calor para modalidade `UNKNOWN`**
- Evidência: `ActivityInsightsCalculator.kt:53-61,85-95`; `SPORTS_SCIENCE.md:244`; `ActivityInsightsCalculatorTest.kt:162-174`.
- Problema: 3 voltas iguais viram “2 km vs 1 km” chamados de “metades”; voltas manuais/intervaladas distorcem percentual e tom. `UNKNOWN` cai no `else` outdoor (“calor/desidratação”).
- Recomendação: dividir por distância/tempo acumulados e exigir volume mínimo dos dois lados, ou linguagem “parte inicial/final”; `UNKNOWN` com copy neutra; atualizar `SPORTS_SCIENCE.md` se a regra mudar; testes de voltas desiguais/ímpares/`UNKNOWN`. **Esforço: M.**

**DAD-08 · Médio · GPS `(0,0)`/outliers não são filtrados em rota, story e distância derivada**
- Evidência: `ActivityModality.kt:51-71` já exclui `(0,0)` em `hasRealRoute`; `RouteProjection.kt:27-46`, `StoryPlanCalculator.kt:35-41,93-104,194-200`, `GpxParser.kt:122-136`, `TcxParser.kt:237-250` não filtram.
- Problema: um dropout `(0,0)` estica rota/bbox e falsifica distância derivada e splits do story.
- Recomendação: sanitizador de coordenadas no domínio, compartilhado por rota/story/parsers de distância (descartar `(0,0)` e saltos implausíveis), com fixtures sintéticas atualizadas (hoje usam `0,0` como coordenada válida) e testes. **Esforço: M.**

**DAD-09 · Médio · Lista agrupa/formata no fuso do aparelho; detalhe usa o fuso da atividade**
- Evidência: `ActivitiesScreen.kt:74,85-86`; `ActivityFormatters.kt:38-74` (defaults `ZoneId.systemDefault()`); `ActivityMonthSection.kt:20-25`; `ActivityDetailScreen.kt:595` (`ZoneId.of(activity.zoneId)`); `docs/adr/0022`.
- Problema: com aparelho em fuso diferente do perfil, a mesma corrida pode mudar de dia/mês entre lista e detalhe.
- Recomendação: injetar `TimeProvider` no `ActivitiesViewModel` e carregar o fuso do perfil (ou, melhor, expor o `zoneId`/`localDate` da atividade em `ActivitySummary`), remover defaults de `ZoneId.systemDefault()` dos formatadores; teste com dispositivo UTC e perfil `America/Sao_Paulo`. **Esforço: M.**

**DAD-10 · Médio · Reimportar outro formato de atividade na lixeira cria duplicata**
- Evidência: `ActivityRepository.kt:136-155` (lixeira só por SHA), `:184-200` + `ActivityDao.kt:38-42` (busca semântica ignora deletadas); `ImportService.kt:84-100`; `docs/adr/0025` §3.1.7.
- Problema: apagar FIT, reimportar mesmo treino em TCX/GPX cria nova atividade; restaurar a antiga duplica carga/volume.
- Recomendação: incluir candidatas da lixeira na deduplicação semântica e retornar `ConflictingTrash`; teste FIT→lixeira + reimportação TCX/GPX. **Esforço: M.**

**DAD-11 · Médio · Avisos do parser são contados na notificação e nunca ficam legíveis**
- Evidência: `ImportNotification.kt:26-28`; `ImportService.kt:139-164`; `StagedImportProcessor.kt:51-55`; `ActivityRepository.kt:395-412`; `DATA_MODEL.md:355`; `FitParser.kt:29-50`.
- Problema: “2 avisos” na notificação transitória, sem onde ler; avisos explicam dados degradados (FIT multi-sessão, esporte ausente, registros ignorados).
- Recomendação: persistir avisos por atividade/job e exibir em bloco “Sobre este arquivo” no detalhe; notificação com primeiro aviso ou “toque para ver”; teste com FIT multi-sessão/sem `file_id`. **Esforço: P-M.**

**DAD-12 · Médio · Gráfico encurta a duração quando a cauda não tem velocidade e faz clamp silencioso de ritmo**
- Evidência: `ActivityChartData.kt:16-36,57`; `ActivityChart.kt:84-94,129-138`; `ActivityChartDataTest.kt:29-40`.
- Problema: amostras finais sem speed (ou <0,5 m/s) encurtam o eixo X; ritmos fora de 2:00–30:00/km mudam sem aviso; lacunas de ritmo são interpoladas como linha contínua (a FC quebra), contra DS §8.1 (“lacuna é lacuna”).
- Recomendação: usar duração real da atividade no eixo, quebrar a série de ritmo nas lacunas como a FC, sinalizar/evitar clamp silencioso; testes de cauda sem velocidade e speed extremo. **Esforço: P-M.**

**DAD-13 · Baixo · GPX sem `<type>` assume `Sport.RUNNING`**
- Evidência: `GpxParser.kt:30,191-198`; `FitParser.kt:329-338` e `TcxParser.kt:279-284` usam `OTHER` fora do conhecido; `GpxParserTest.kt:62-65`; `docs/adr/0085:101`.
- Recomendação: tipo ausente/desconhecido → `OTHER`, mantendo modalidade `UNKNOWN` sem rota; atualizar teste/fixture. **Esforço: P.**

**DAD-14 · Baixo · Card de calibração ignora `linkedSession` de sessão estruturada**
- Evidência: `ActivityDetailViewModel.kt:202-204` × `CalibrationCandidateDetector.kt:23-31,58-88`; `CalibrationViewModel.kt:97-108`; `CalibrationScreen.kt:232`; `docs/adr/0035` §9.
- Recomendação: carregar o vínculo (mesma fonte de `GetSessionComparison`) e exibir aviso/estado de sessão estruturada no card; teste de corrida vinculada a `QUALITY`/`LONG`. **Esforço: P.**

### 3.2 Privacidade (PRV)

**PRV-01 · Alto · Story baixa tiles de terceiros, mas `PRIVACY.md` não lista mapas e a copy é absoluta**
- Evidência: `docs/PRIVACY.md:33-42` (tabela “O que pode sair do aparelho” sem mapas; nenhuma menção a tile/OpenFreeMap); `ActivityDetailScreen.kt:974-980`, `ActivityRoute.kt:49-52`, `StoryStudioSheet.kt:599-614` (“nenhuma coordenada exata sai do aparelho”); `MapBackgroundRenderer.kt:47-52,64-107`; `OpenFreeMapStyle.kt:14-32`; `StoryMapStyleLoader.kt:75-82` (fallback `tile.openstreetmap.org`).
- Problema: gerar story/arte com mapa faz requisições a OpenFreeMap/OSM/AWS elevation; os tiles `z/x/y` derivam da área da rota (revelam a região em zoom urbano) e o IP é exposto. A atribuição é renderizada no frame (não é problema), mas a documentação e a copy absoluta são enganosas.
- Recomendação: documentar em `PRIVACY.md` §2/§4 provedores, o que sai (área aproximada via tiles, IP; sem lat/lon exato na URL) e atualizar copy das telas para linguagem precisa; teste/documentação de copy. **Esforço: M.**

**PRV-02 · Médio · Export JSON inclui serial do dispositivo, `deviceName`, `rawFilePath`, nome do arquivo e hash sem aviso**
- Evidência: `UserDataRepository.kt:360-441`; `FitParser.kt:134,150`; `GpxParser.kt:184-186`; `DataManagementScreen.kt:273-274`; `PRIVACY.md:30-31`.
- Problema: compartilhar backup entrega identificadores de dispositivo/arquivo não descritos na tela nem na PRIVACY.
- Recomendação: decidir entre redigir (`deviceName`/serial/`rawFilePath`/`fileName`/hash) ou documentar explicitamente o conteúdo no export e na PRIVACY; testes de shape do export. **Esforço: P-M.**

**PRV-03 · Alto · Apagar diz “não pode ser desfeita”, mas há lixeira de 7 dias; foto/arte é removida definitivamente e “Apagando...” nunca aparece**
- Evidência: `ActivityDetailScreen.kt:445-482` (texto falso; `confirmDelete = false; onDelete()` fecha o diálogo na hora, ramo `isDeleting` inalcançável); `ActivityDetailViewModel.kt:934-948` (remove `artPhotoStore` e invalida exporters no soft-delete); `ActivityRepository.kt:437-453`; `docs/adr/0025` §3.1; `docs/adr/0061:36`.
- Problema: o usuário é informado de irreversibilidade quando a corrida é restaurável por 7 dias em Dados, e não é avisado de que a foto/arte some de vez; restaurar não devolve a foto.
- Recomendação: copy imediata correta (“A corrida vai para a lixeira por 7 dias… A foto da arte é removida agora”, ou adiar a remoção da foto para o expurgo definitivo — decisão com ADR 0061); manter diálogo aberto com “Apagando...”/erro; snackbar “Corrida movida para a lixeira · Desfazer” quando viável; testes de copy, progresso e restauração. **Esforço: M.**

**PRV-04 · Baixo · Logs incluem caminho absoluto de arquivo de arte e `Throwable` cru**
- Evidência: `ArtPngExporter.kt:216-220`; `ActivityDetailViewModel.kt:448,944-948`; `ActivityDetailViewModelArtPhoto.kt:71,320,377`; `PhotoStoryExporter.kt:170`; `ArtStudioContent.kt:1326`; `StoryStudioSheet.kt:772`.
- Recomendação: logar só classe/código do erro (sem path/mensagem crua); teste/guarda de grep para paths em logs. **Esforço: P.**

### 3.3 Produto e fluxo (PRD)

**PRD-01 · Alto · Cards de importação são becos sem saída e “duplicado” conta como concluído**
- Evidência: `ActivityHistoryComponents.kt:293-406` (cards sem callbacks; `needsAttention`; `doneImportsLabel`); `ActivityFormatters.kt:114-120`; `ActivitiesViewModel.kt:38,68`; `ImportNotification.kt:42-46`.
- Problema: falha não tem “Tentar de novo”/“Dispensar”; conflito de lixeira manda “restaure em Dados” sem abrir Dados; importado/duplicado não abre a corrida; duplicados entram em “N imports concluídos”; jobs antigos somem após 5 sem ack.
- Recomendação: DONE/DUPLICATE → abre corrida; FAILED → retry + dismiss (ack persistido); TRASH_CONFLICT → abre lixeira em Dados; separar “importações · duplicadas”; copy com o nome real “Dados e serviços”; decisão no ViewModel/use case, não no composable. **Esforço: M.**

**PRD-02 · Alto · Progresso e resultado da importação ficam fora da tela e dependem de notificação**
- Evidência: `ActivitiesScreen.kt:164-173,201-208`; `ActivitiesViewModel.kt:51-61`; `ImportNotifier.kt:57-62` (silencioso sem `POST_NOTIFICATIONS`); `MainActivity.kt:60-67`.
- Problema: após escolher arquivos só há snackbar transitório; em lista longa os cards ficam abaixo da dobra; sem permissão de notificação não há aviso de conclusão; topo volta a “Importar” mesmo com jobs na fila.
- Recomendação: faixa de status no topo enquanto houver job ativo/recém-falho (“Lendo 2 arquivos… · Acompanhar”), seção de imports no topo nesses casos, snackbar com ação “Acompanhar”, feedback in-app de conclusão independente de notificação. **Esforço: M.**

**PRD-03 · Alto · Detalhe fica desatualizado ao voltar da calibração (ou mudança externa)**
- Evidência: `ActivityDetailViewModel.kt:141-227` (carga única no `init`); `MeuCoachApp.kt:287-294` (navega para calibração mantendo o detalhe na pilha); `ActivityDetailScreen.kt:378-384`; `ActivityDetailViewModel.kt:915-922` (só modalidade recarrega algo).
- Problema: calibrar a partir do detalhe e voltar mantém zonas, leitura e comparação antigas/ausentes; parece que a calibração não funcionou.
- Recomendação: recarregar/reobservar ao retomar (`LifecycleResumeEffect` ou observar perfil + atividade) e recomputar `lthr`/zonas/plano/comparação; idem se o vínculo mudar com a tela aberta. **Esforço: P-M.**

**PRD-04 · Alto · Corrida importada fora do “hoje” nunca pode ser vinculada a um treino do plano**
- Evidência: `ImportedRunPromptViewModel.kt:280-315` (só oferece vínculo se `activityDate == today`, semana atual, sessão `PLANNED`); `GetSessionComparison.kt:32-50`; `ActivityComparisonCard.kt:79-99` (“Treino livre”); menu do detalhe só tem apagar (`ActivityDetailScreen.kt:504-552`).
- Problema: acervo histórico e importação atrasada caem como “Treino livre” para sempre; sem planejado × executado nem leitura com alvo. Contraria o FR-010 para o acervo que o app quer importar.
- Recomendação: no card de treino livre/menu do detalhe, “Vincular a um treino do plano” quando houver sessão do mesmo dia sem execução/atividade, via use case com confirmação, diff e undo (sem regra na UI); ampliar para outro dia exige ADR curto; deixar explícito qual corrida é evidência quando houver múltiplas no dia. **Esforço: M-G.**

**PRD-05 · Alto · Leitura da corrida fragmentada em até 4 cards; “LEITURA DO COACH” vira elogio genérico em corrida livre; “O que aprendemos” só existe com laps**
- Evidência: `ActivityDetailScreen.kt:364-415` (ordem: comparação → CoachReading → gráfico → zonas → calibração → trechos → rota → Story → insights); `CoachReadingCard:1147-1177`; `StoryVerdictCalculator.kt:217-241` (“Corrida feita / Cada corrida conta”); `ActivityInsightsCalculator.kt:48-54` (exige ≥2 laps; GPX não gera laps).
- Problema: a resposta a “o que esta corrida me ensina?” está espalhada e longe do topo; blocos podem se repetir; em corrida livre/GPX a observação útil some e o destaque em lima é só elogio. “Coach” sugere a IA (que não participa).
- Recomendação: bloco único “Leitura da corrida” após hero/métricas com 1–3 linhas determinísticas (o que aconteceu vs. alvo ou resumo factual; uma observação com regra/evidência — laps **ou** amostras; próximo passo do plano quando houver); suprimir o veredito genérico; renomear para evitar “Coach”; técnicas em seções recolhíveis. **Esforço: M** (inclui derivar insights de amostras para GPX com evidência em `SPORTS_SCIENCE`).

**PRD-06 · Médio · Formulário “Onde foi este treino?” ocupa o terceiro bloco do detalhe mesmo quando já respondido**
- Evidência: `ActivityDetailScreen.kt:358-363,680-813`; `ui/common/ModalitySelector.kt:40-58`.
- Recomendação: virar resumo passivo no hero/metadados (“Rua · informado pelo relógio ✎”) e expandir o seletor só quando `UNKNOWN` ou ao tocar em “Corrigir”, mantendo consequência e confirmação. **Esforço: P-M.**

**PRD-07 · Médio · Seções ausentes em silêncio, sem próximo passo; aviso de amostras no rodapé; dica promete o que o arquivo não tem**
- Evidência: `ActivityDetailScreen.kt:370-392,413-418`; `ActivityDetailViewModel.kt:193-204`; `res/values/strings.xml:157`.
- Recomendação: bloco compacto honesto por seção ausente com motivo e ação real (zonas → “Calcular FC no limite”; gráfico/laps → “Este arquivo não trouxe amostras/voltas”); mover `SampleWarningCard` para antes da área afetada; ajustar a dica pós-import. **Esforço: P-M.**

**PRD-08 · Médio · Corrida importada não permite registrar “como foi” (RPE/nota) e vincular descarta RPE manual**
- Evidência: `ActivityDetailScreen.kt:641-678`; `GetSessionComparison.kt:46-49`; `ImportedRunPromptDialog.kt:122-124`; `ActivityRepository.kt:665-675`.
- Recomendação: bloco opcional “Como foi?” (RPE 1–10 + nota curta) com proveniência `USER`; ADR decide se entra em carga (já há sRPE) ou é registro somente leitura — nunca inventar regra; preservar RPE manual ao substituir `MANUAL → ACTIVITY`. **Esforço: M-G.**

**PRD-09 · Médio · Terminologia e fontes inconsistentes (“corrida” × “atividade” × “treino”; “Coach” determinístico; OSM/OpenFreeMap; FIT/TCX no topo; “Dados” × “Dados e serviços”)**
- Evidência: `ActivitiesScreen.kt:189`; `ActivityDetailScreen.kt:339,449-453,516-521,541,968-969,1004,1152`; `ActivityDetailFormatters.kt:22-23,38`; `ActivityFormatters.kt:119`; `DataManagementScreen.kt:143`; `docs/adr/0015` addendum §8.
- Recomendação: padronizar objeto = **corrida**, sessão planejada = **treino**; “Corrida”, “Apagar corrida”, “Corrida não encontrada”; “Story da corrida”/“Arte da corrida”; “Leitura do treino” ou mesclar (PRD-05); fonte do mapa correta; esconder jargão de formato atrás de “Detalhes do arquivo”; “Subida/Ganho de elevação”. **Esforço: P.**

**PRD-10 · Médio · Estado vazio triplicado, picker `*/*`, nenhum “Ver corrida” após importar**
- Evidência: `ActivitiesScreen.kt:184-209,228-246,249`; `ActivitiesViewModel.kt:53-59`; `ImportMessages.kt:4-18`; `ImportedRunPromptDialog.kt:172-218`.
- Recomendação: uma única ação + lista curta de formatos; snackbar com “Acompanhar”; ao concluir com a tela visível, card/linha “Importado · Ver corrida”; ação secundária “Ver corrida” no diálogo de vínculo; reposicionar/aposentar `FIRST_IMPORT` (ou usar `McEmptyState.actionLabel`). **Esforço: P.**

**PRD-11 · Médio · Histórico não mostra aderência ao plano nem liga ao “Comparar períodos”**
- Evidência: `ActivityHistoryComponents.kt:140-141,143-207`; `ActivityMonthSection.kt:8-14`; `MeuCoachApp.kt:118`; `docs/PRODUCT.md:91`.
- Recomendação: selo discreto “Plano”/“Livre” quando houver vínculo; resumo do mês com tempo (`N corridas · X km · Y min`); ação “Comparar meses” abrindo `trends/compare` (se a rota aceitar mês). Sem duplicar revisão semanal. **Esforço: P-M.**

**PRD-12 · Médio · Gráfico e trechos mostram números, mas não deixam investigar; tabela sem `tnum` nem unidade `/km`**
- Evidência: `ActivityChart.kt:42-95`; `ActivityDetailScreen.kt:815-924` (tempo/FC em `bodyMedium` sem `tnum`; ritmo sem `/km`; sem destaque melhor/pior km; 200% também sem `tnum`).
- Recomendação: marcas de km no eixo X + toque/arraste (“km X · tempo · ritmo · FC”); destaque de km mais rápido/lento na tabela; `tnum` em todas as células; unidade `/km` no cabeçalho/valor; resumo “km 4 mais rápido, km 5 mais lento” na leitura. **Esforço: M-G.**

**PRD-13 · Baixo · Rota e Story/Arte subaproveitados no detalhe**
- Evidência: `ActivityRoute.kt:55-100`; `ActivityDetailScreen.kt:390-412,954-1000`; `StoryStudioSheet.kt:392-652`.
- Recomendação: marcas de km/sentido/mini-perfil de elevação na rota; card curto “Sem rota — veja a Arte”; reduzir copy do card Story/Arte, mini-prévia e atalho “Gerar e compartilhar” com receita salva. **Esforço: M.**

**PRD-14 · Baixo · Sem busca, filtro ou ordenação no histórico**
- Evidência: `ActivitiesScreen.kt:110-174`; `ActivitiesUiState.kt:6-14`.
- Recomendação: filtro compacto (modalidade/período/origem) e/ou busca preservando o agrupamento mensal, com estado vazio de filtro claro. **Esforço: P-M.**

### 3.4 UI, acessibilidade e design system (UIX)

**UIX-01 · Alto · `NudgeButton` deixa a ação de clique sem rótulo acessível**
- Evidência: `ArtStudioContent.kt:1686-1699` (`contentDescription` no `Surface` sem clique; `IconButton` interno com `Icon(contentDescription = null)`); `ArtStudioContentTest.kt:1302-1311` só verifica o texto em algum nó.
- Recomendação: descrição no próprio nó clicável (`IconButton`/`Icon`), teste com `hasContentDescription(...) and hasClickAction()`. **Esforço: P.**

**UIX-02 · Alto · Controles do Studio duplicam “selecionado” no TalkBack e faltam papéis/grupos**
- Evidência: `StoryStudioSheet.kt:682-690,938-945,1040-1047,1111-1114`; `StoryStudioComponents.kt:142-145,220-223`; `ArtStudioContent.kt:1076-1088`.
- Recomendação: remover sufixo “selecionado/selecionada” das `contentDescription`, manter `semantics.selected`/`selectable` com `Role` correto (Tab/RadioButton) e `selectableGroup()` nos `FlowRow`; ajustar testes para `SelectedState`/`Role`. **Esforço: M.**

**UIX-03 · Médio · Detalhe edge-to-edge sem `navigationBarsPadding`**
- Evidência: `ActivityDetailScreen.kt:317-323`; `MainActivity.kt:30`; `MeuCoachApp.kt:191,240`; contraste com `PeriodComparisonScreen.kt:152,154`.
- Recomendação: `navigationBarsPadding()`/inset no `contentPadding`; validar em 360 dp/200% e aparelho com 3 botões. **Esforço: P.**

**UIX-04 · Médio · Card decide “Story” por qualquer ponto GPS; Studio decide a aba por `plan != null`**
- Evidência: `ActivityDetailScreen.kt:390-403,968-994` (e dica em `ActivityDetailViewModel.kt:176-183`) × `StoryStudioSheet.kt:224-228`; `RouteProjection.kt:32,46`; `StoryPlanCalculator.kt:35-40` (≥2 pontos e ≥50 m).
- Recomendação: usar `hasStoryPlan = storyStudio.plan != null` (critério de domínio) para título/copy/CTA/dica; teste com 1 ponto e rota <50 m. **Esforço: P.**

**UIX-05 · Médio · Hero card sem adaptação a 200% (pill de fontes e distância + unidade)**
- Evidência: `ActivityDetailScreen.kt:576-613`; `McPill.kt:42-62`; `ActivityDetailScreenshotTest.kt:49-62` (só FIT único e “5,00”).
- Recomendação: fontes em linha própria/`FlowRow` ou compact pill com ellipsis; permitir ajuste da linha de distância em fonte grande; golden/teste 360 dp/200% com 2 fontes e distância longa. **Esforço: P-M.**

**UIX-06 · Médio · Gráfico “Ritmo × FC × tempo” sem eixos/unidades, sem resumo acessível nem opção de tabela**
- Evidência: `ActivityChart.kt:44-95` (descrição genérica); `ActivityChartData.kt:23,38-44` (`maxPoints = 240` fixo).
- Recomendação: unidades/escala de cada série (deixar explícito que são independentes), resumo numérico no `contentDescription` ou “Ver tabela”, `maxPoints` derivado da largura; teste de semântica. **Esforço: M.**

**UIX-07 · Médio · Placeholder 9:16 da prévia do Story corta texto em 200%; erros de prévia sem retry**
- Evidência: `StoryStudioSheet.kt:313-315,827-901,864-868`; `ArtStudioContent.kt:1362-1370`; `ArtStudioContent.kt:991-1007` (arte já tem retry); `StoryStudioContentTest.kt:49-98`.
- Recomendação: estados vazio/erro/loading fora da caixa 9:16 (ou caixa com largura/altura mínimas de conteúdo); retry de 48 dp nas prévias Story/Foto viva; testes/screenshot 360 dp/200% desses estados. **Esforço: M.**

**UIX-08 · Médio · Loading e progresso de exportação sem semântica/`liveRegion`**
- Evidência: `ActivitiesScreen.kt:212-226`; `ActivityDetailScreen.kt:554-570,1018-1042`; `ArtStudioContent.kt:1020-1026,1502-1509`.
- Recomendação: texto/`contentDescription` nos spinners; `progressBarRangeInfo` + anúncio educado de início/conclusão/erro (não cada %); testes de semântica. **Esforço: P-M.**

**UIX-09 · Médio · Duas CTAs primárias lime na aba Arte (Compartilhar arte × Compartilhar vídeo)**
- Evidência: `ArtStudioContent.kt:633-643,1479-1489`; DESIGN_SYSTEM §2/§14.
- Recomendação: uma única primária por tela/aba; a outra secundária/terciária ou seção própria com hierarquia; revisar goldens. **Esforço: P.**

**UIX-10 · Médio · Pill de status de import falha contraste AA no tema claro**
- Evidência: `ActivityHistoryComponents.kt:362-404` (`tone.copy(alpha=0.12f)`); no claro “Importado” ≈ 4,08:1 e “Falhou” ≈ 4,21:1.
- Recomendação: usar `McStatusLabel`/`McCompactPill` neutro com token AA validado nos dois temas; teste/checagem de contraste. **Esforço: P.**

**UIX-11 · Médio · Detalhe sem headings nem agrupamento de cards para TalkBack**
- Evidência: `ActivityDetailScreen.kt:516-521,582-589`; `ActivityChart.kt:43-47`; `ActivityZones.kt:37-41`; `ActivityInsights.kt:28-32`; `McSectionHeader` em `McPill.kt:152-168`.
- Recomendação: `heading()` no título e nos cards/seções, agrupamento semântico por card, teste de headings/ordem. **Esforço: P-M.**

**UIX-12 · Médio · Botões “−”/“+” de tamanho de texto e zoom sem rótulo acessível**
- Evidência: `ArtStudioContent.kt:1720-1742,1878-1913`; testes só checam valor/altura.
- Recomendação: rótulos “Diminuir/Aumentar tamanho do texto”, “Afastar/Aproximar zoom”; teste com `contentDescription`. **Esforço: P.**

**UIX-13 · Médio · Sheet do Studio usa `surface` em vez de `surfaceElevated`; deriva de raios/divisores/pills e espaçamentos fora da grade**
- Evidência: `StoryStudioSheet.kt:168-172,506,539,987,1033-1038,1100-1109`; `StoryStudioComponents.kt`; `McCard.kt:34`; `McShapes.kt`/`McDivider`/`McPillShape`; `ActivitiesScreen.kt:193`, `ActivityHistoryComponents.kt:389`.
- Recomendação: `surfaceElevated` no sheet; usar `McDivider`/`McPillShape`/tokens de raio; espaçamentos na escala de 4 dp; revisar goldens. **Esforço: M.**

**UIX-14 · Baixo · Copy com jargão e pills `accentSoft` usando `accentText`; RPE solto na comparação**
- Evidência: `StoryStudioSheet.kt:609-611,967-980`; `StoryStudioComponents.kt:93-107,247-253`; `ActivityDetailScreen.kt:1110-1116`; `ArtStudioContent.kt:784-787`; `ActivityComparisonFormat.kt:57-63,113`; DESIGN_SYSTEM linha 125; GLOSSARY §5/§10.
- Recomendação: “pedaços do mapa/guarda no aparelho”, “Compartilhar capa 9:16”, “A arte volta ao fundo transparente.”; texto de pills em `accentSoft` sempre `textPrimary`; “Esforço 5/10” no lugar de “RPE 5”. **Esforço: P.**

**UIX-15 · Baixo · Strings hardcoded nas telas apesar da regra de externalização**
- Evidência: `ActivitiesScreen.kt:189-205,233-235`; `ActivityHistoryComponents.kt:281,360`; `ActivityDetailScreen.kt:339-340,449-453,516-521,968-994` (mistura `stringResource` + literais); DESIGN_SYSTEM §12.
- Recomendação: externalizar ao tocar na copy (títulos, erros, diálogos, descrições acessíveis) sem big-bang. **Esforço: M/G.**

### 3.5 Arquitetura e código (ARQ)

**ARQ-01 · Alto · `ActivityDetailViewModel` é god-object e as extensões contornam o gate de `LargeClass`**
- Evidência: `ActivityDetailViewModel.kt:88-115` (20 dependências + `@Suppress("LongParameterList","LargeClass")`); `ActivityDetailViewModelArtPhoto.kt:32-38,1-502` (“Lives outside ActivityDetailViewModel so the screen ViewModel stays under the LargeClass gate”); `:122-126` acessores internos abertos só para isso.
- Problema: um ViewModel concentra detalhe, Story 3D/WorkManager, arte PNG/JPG, foto/crop, dois exports e exclusão; mover 502 linhas para extensões que gravam no mesmo estado não reduziu a dívida, só escondeu do detekt.
- Recomendação: extrair `StoryStudioController`/state holder próprio (receita, foto, export, replay) e deixar o VM com carregamento do detalhe, modalidade e exclusão; remover extensões e `@Suppress`; estado do Studio separado. **Esforço: G.**

**ARQ-02 · Alto · `PhotoFilmExportController`: corrida entre cancelar/novo export e escrita cross-thread no estado**
- Evidência: `PhotoFilmExportController.kt:90-93,106-127`; `PhotoStoryExporter.kt:111,212`; `StoryMp4Encoder.kt:149,188-196`.
- Problema: (1) cancelar e iniciar novo export com o mesmo `forShare` deixa o `catch (CancellationException)` do job antigo encontrar o novo `Exporting` e devolvê-lo para `Idle`, enquanto o novo export roda sem estado e tem o resultado descartado; (2) `reportProgress` roda na thread do encoder, muta `lastProgress` (também escrito na Main) e reconstrói o Studio a partir de snapshot, podendo sobrescrever edição concorrente; progresso do job antigo contamina o novo.
- Recomendação: token monotônico por export comparado em progresso/cancelamento/publicação; isolar `lastProgress` por export; toda escrita na Main via `update {}`; teste de regressão “cancelar e iniciar novo export”. **Esforço: M.**

**ARQ-03 · Alto · Tratamento de erros incompleto: sem `loadError`/retry, corrotinas sem catch, mensagem técnica na UI, enqueue sem catch, dica não reativa**
- Evidência: `ActivityDetailUiState.kt:169-196`; `ActivityDetailViewModel.kt:141-225,739-747,834-842,179-181`; `ActivitiesViewModel.kt:43,51-61`; `ArtExportController.kt:110-111` (padrão correto).
- Problema: falha na carga inicial deixa spinner para sempre/crash; `observeStoryExport` sem `catch`; `StoryExportUiState.Error(startFailure.message)` mostra mensagem crua; `coordinator.enqueue` sem `catch` no VM; `showFirstImportTip` lido de SharedPreferences dentro do `combine` (só aparece por acaso quando outra fonte emite).
- Recomendação: `loadError` + retry, `try/catch` com `CancellationException` relançada, `.catch` no observer, copy amigável + log estrutural, tratar falha de enqueue, observar o tip store como fluxo; testes de falha. **Esforço: M.**

**ARQ-04 · Médio · Piso de duração do replay 3D duplicado entre VM, UI e domínio — e divergente**
- Evidência: `ActivityDetailViewModel.kt:257-270,319-332,345-356`; `StoryStudioSheet.kt:482-490,495-498`; `StoryRecipe.kt:150-166` (`targetDurationSec` 45/60).
- Problema: em corrida ≥10 km com rascunho 15/30 s, trocar para CHASE deixa `duration = SEC_45`, mas `targetDurationSec` calcula 60 s; pílula/resumo mostram 45 s e o export dura 60 s.
- Recomendação: centralizar normalização em `StoryRecipe` (ex.: `withCamera(camera, distanceKm)`/`normalized(distanceKm)`) e UI/VM só consumirem o domínio; teste de corrida longa + troca de câmera. **Esforço: P-M.**

**ARQ-05 · Médio · `CancellationException` engolida em produtores de prévia e estado mutado em thread de fundo**
- Evidência: `ArtStudioContent.kt:870,894-896,1234,1302,1325-1328,1769`; contraste com `StoryStudioSheet.kt:769-770` e `ActivityDetailViewModel.kt:445-446,912-913`.
- Problema: `runCatching`/`catch (Throwable)` captura cancelamento e publica `Error`/`PhotoEmpty`; `FilmPreview` muta `frameFailed` na thread `Default`.
- Recomendação: `catch (CancellationException) { throw }` + `catch (Exception)`; publicar `frameFailed` como parte do retorno imutável do produtor; testes de cancelamento. **Esforço: P.**

**ARQ-06 · Médio · Monolitos Compose, bags de 40+ callbacks recriados, efeitos duplicados e máquinas de export de arte × foto viva duplicadas**
- Evidência: `ArtStudioContent.kt:159-809` (~650 linhas), arquivo com 2025 linhas; `StoryStudioSheet.kt:148-359` (1256 linhas); `ActivityDetailScreen.kt:214-293` (`StoryStudioActions`+`ArtStudioActions` ~43 campos), `:145-205`; `ArtStudioContent.kt:202,216,584,597`; `ArtExportController.kt` × `PhotoFilmExportController.kt`.
- Recomendação: quebrar `ArtStudioContent` em seções; reduzir bags a interfaces estáveis/controller; consolidar `LaunchedEffect` por estado de export; extrair base comum de export (alvo, retry, consumo de share, stale, token). **Esforço: M-G.**

**ARQ-07 · Baixo · Formatters de `ui/activities` viraram dependência transversal de outras features**
- Evidência: `ActivityFormatters.kt` importado por `ui/activitydetail`, `ui/today`, `ui/trends`, `ui/data`, `ui/importer`; AGENTS §3.3.
- Recomendação: mover formatadores genéricos para `ui/common`/`ui/format` (ou `core:designsystem` se for apresentação compartilhada) e deixar em `ActivityFormatters` só o específico da lista; sem mudança de comportamento. **Esforço: P.**

**ARQ-08 · Baixo · Higiene: código/imports mortos, constantes duplicadas, copy no VM e drift do ADR 0061**
- Evidência: `ActivityDetailViewModelArtPhoto.kt:430-431` (`hasInvalidSize` morto), `:447-461`; `ActivityDetailViewModel.kt:6-8,18-19,21,24,26,31,44,55-56,58,60` (14 imports não usados), `:248-250` (copy de UI no VM); `ArtStudioContent.kt:119,122,1234,1771` (`540` literal); `1.5f` de fonte repetido em 5 arquivos; `StoryStudioSheet.kt:1171-1207` branches inalcançáveis; `docs/adr/0061-art-photo-studio.md:91` promete reciclar bitmap, código deliberadamente não recicla (`ArtStudioContent.kt:879-887`).
- Recomendação: remover mortos, unificar constantes, mover copy para apresentação e atualizar ADR 0061/addendum com a estratégia real de memória. **Esforço: P.**

### 3.6 Performance (PER)

**PER-01 · Alto · Prévia da foto viva renderiza 540×960 a 10 fps na CPU, refazendo layout/texto/rota por frame**
- Evidência: `ArtStudioContent.kt:1291-1298,1305-1331` (`produceState` por bucket de 0,1 s chamando `PhotoStoryFrameRenderer.render(..., 540, 960)`); `PhotoStoryFrameRenderer.kt:74-107,120-160` (`Bitmap.createBitmap` 540×960 ≈ 2,07 MB, `ArtLayoutTextFactory.fromPlan`, `ArtLayoutEngine.layout`, `Path`+`PathMeasure` completos por frame); `PhotoStoryTimeline.kt:13-23` (7–17 s → 70–170 frames/play ≈ 145–350 MB alocados).
- Recomendação: não compor a prévia até estar visível; pré-calcular `ArtLayoutText`/layout/`Path`/`PathMeasure` por `(plan, recipe)` e no loop só avançar o progresso; reutilizar um único `Bitmap`/Canvas (ou Compose Canvas); considerar prévia ~360 px/5–8 fps; descarte determinístico de frames antigos. **Esforço: G** (pré-cálculo + reuso: M).

**PER-02 · Alto · Abertura do detalhe: carga sequencial, I/O e processamento de amostras na Main antes do primeiro dado**
- Evidência: `ActivityDetailViewModel.kt:142-225`; `ActivityDetailViewModelArtPhoto.kt:400-407` (`BitmapFactory.decodeFile` na Main); `ActivityRepository.kt:375-388` → `ActivityModality.kt:59-85` (`mapNotNull`/`zipWithNext` em 10k amostras); `HrZoneDistributionCalculator.kt:32-45` (sort+zip na Main); `CalibrationCandidateDetector.kt:73-105` (sort/map/zip na Main); `GetSessionComparison.kt:33-54` + `StoryPlanLoader.kt:32-37` (consulta `getWeek` duplicada); `ArtPhotoStore.kt:171-181` (bounds já lidos em IO).
- Recomendação: rodar `hasRealRoute`/zonas/calibração/insights/`hasGps` em `Dispatchers.Default` (ou use case); largura/altura da foto dentro de `loadSnapshot` ou em IO; emitir primeiro `activity`/hero e preencher plano/comparação/avatar/foto em corrotinas paralelas; resolver a semana uma vez e reaproveitar. **Esforço: M.**

**PER-03 · Alto · Gráfico/rota reprocessam todas as amostras na composição e `LazyColumn` varre `samples.any` 3× por emissão**
- Evidência: `ActivityChart.kt:39` + `ActivityChartData.kt:23-58`; `ActivityRoute.kt:39` + `RouteProjection.kt:25-66` (10k `Pair` boxed); `ActivityDetailScreen.kt:390,395,401` (três `samples.any` em toda emissão, inclusive ticks de export); `ActivityDetailViewModel.kt:915-919` (`updateModality` reabre atividade; `remember(samples)` compara 10k itens).
- Recomendação: pré-computar `chartData`, `routeData` e flags `hasGps`/`hasSamples` uma vez em `Dispatchers.Default` no carregamento e manter no estado só resultados pequenos (≤240/≤400 pontos); remover `samples.any` da composição; atualizar modalidade em memória sem reabrir blob. **Esforço: M.**

**PER-04 · Médio · `openActivity` decodifica o blob dentro da transação Room e redecodifica ao heal e ao salvar modalidade; amostras ocupam ~2–3 MB/10k**
- Evidência: `ActivityRepository.kt:390-412`; `SampleBlobCodec.kt:97-111,264-265`; `ActivityDetailViewModel.kt:145-151,915-919`; `ImportStaging.kt:133`.
- Recomendação: decodificar o blob fora da transação (buscar entidade/blob em transação curta); no heal e no update de modalidade atualizar o modelo em memória sem reabrir; validar/limitar contagem de amostras no import; avaliar representação em colunas primitivas. **Esforço: M.**

**PER-05 · Médio · Prévia do Story sem debounce e recriando renderer; prévia da Arte/Foto redecodifica o disco; crop redecodifica a cada toque; bitmaps/logos/sprites sem política de memória e decodes no main**
- Evidência: `StoryStudioSheet.kt:736-776,712,729-733,870-880`; `StoryFrameRenderer.kt:78-89`; `ArtStudioContent.kt:849-899,1767-1774,879-887,973-974,1232-1235,1305-1331`; `ArtPhotoLoader.kt:29-67`; `StoryRunnerSprites.kt:163-176`; `StoryBranding.kt:13`.
- Recomendação: debounce ~120 ms na prévia do Story; manter renderer/spec fora do producer; cache único do bitmap da foto por `(photoRef, format, targetWidth)` entre prévia/thumb/crop/filme; crop por transformação de Canvas ou debounce; política determinística de bitmap (sem reciclar às cegas — ver ARQ-08); decodificar logo/sprites fora do main ou cache compartilhado. **Esforço: M.**

**PER-06 · Médio · Progresso de export no mesmo `StateFlow` recompõe tela/`LazyColumn`/Studio; ações e palette recriadas por emissão**
- Evidência: `ActivityDetailScreen.kt:111-114,139-205,214-293`; `ActivityDetailUiState.kt:169-196`; `PhotoFilmExportController.kt:119-127`; `StoryExportWorker.kt:107-124`; `ArtStudioContent.kt:178-190,827-846`.
- Recomendação: progresso em fluxo/estado próprio consumido só no menor escopo; `remember(viewModel)` para o holder de ações/callbacks estáveis; `remember(colors, mapStyle)` para o palette; estado principal leve. **Esforço: M.**

**PER-07 · Médio · Export da foto viva (MP4 30 fps) roda no `viewModelScope`, sem WorkManager/FGS, e aloca bitmap 1080×1920 (~8,3 MB) + layout/rota por frame**
- Evidência: `ActivityDetailViewModel.kt:533-541`; `PhotoFilmExportController.kt:94`; `PhotoStoryExporter.kt:111,194-223`; `PhotoStoryFrameRenderer.kt:47-65,74-107`; `StoryMp4Encoder.kt:47-48`; contraste com ADR 0018 (`StoryExportWorker`).
- Problema: 210–510 frames por clipe com layout/tipografia/rota completos e bitmap novo; sair do detalhe cancela o export e descarta o trabalho; sem FGS o processo pode morrer em background.
- Recomendação: pré-computar spec/texto/layout/`Path`/`PathMeasure` fora do loop e desenhar direto no canvas/surface do encoder sem bitmap intermediário; levar para WorkManager/FGS como o Story (exige ADR por ser mudança arquitetural/UX). **Esforço: G** (pré-cálculo: M).

**PER-08 · Médio · Abas do Studio são `Column` com `verticalScroll` (não lazy); `FilmPreview`/`PhotoThumbnail` fora da dobra disparam 3 decodes da foto e 2 renders na entrada**
- Evidência: `ArtStudioContent.kt:247-252,734-740,849-899,1232-1235,1300-1331`; `StoryStudioSheet.kt:325-346`.
- Recomendação: `LazyColumn`/postergar itens abaixo da dobra; compor `FilmPreview`/`PhotoThumbnail` só quando visíveis; bitmap compartilhado. **Esforço: M.**

**PER-09 · Médio · Trocar duração/câmera no Studio recalcula o `StoryPlan` inteiro sobre 10k amostras e enfileira jobs sem cancelar os antigos**
- Evidência: `ActivityDetailViewModel.kt:575-584,591-622`; `StoryPlanCalculator.kt:35-45` (refaz `routeData`, `geoPoints`, `kmSplits`, zonas, veredito); `StoryRecipe.kt:150-155`.
- Recomendação: separar invariantes por atividade (rota/splits/zonas/veredito uma vez) do timeline; cancelar job anterior (`recomputeJob?.cancel()`); não relançar se o alvo efetivo não mudou; reaproveitar `hrZones`. **Esforço: M.**

**PER-10 · Médio · Lista de corridas: mês expandido renderiza todas as linhas em um único item do `LazyColumn`, formata cada linha duas vezes e recria lambdas**
- Evidência: `ActivitiesScreen.kt:143-160,85-108`; `ActivityHistoryComponents.kt:64-92,146-152,251-269,411`.
- Recomendação: linhas como itens próprios do `LazyColumn` (`items(visible, key = { it.id }, contentType = "activity")`, idealmente achatando seções); calcular textos visuais uma vez; callbacks estáveis para skip; reutilizar `metricStyle`. **Esforço: M.**

**PER-11 · Baixo · Fluxos observam tabelas inteiras sem `LIMIT`, leem SharedPreferences no `combine`, reordenam no cliente; leitura de estilo de mapa em cache de disco na Main**
- Evidência: `ImportJobDao.kt:24-25`; `ActivityDao.kt:44-45`; `ActivityRepository.kt:55-61,105-109`; `ActivitiesViewModel.kt:29-44`; `ActivityMonthSection.kt:20-25`; `MapBackgroundRenderer.kt:73-87`; `StoryMapStyleLoader.kt:53-60`; `StoryMapDiskCache.kt:31-35`.
- Recomendação: `LIMIT`/paginação, separar fluxo da dica first-run, remover sort redundante e agrupar em uma passada, `withContext(IO)` para `cached(style)`/`readStyle`/`hasNetwork`. **Esforço: P-M.**

### 3.7 Testes (TST)

**TST-01 · Médio · Lacunas de regressão nos caminhos críticos**
- Evidência: `ActivityDetailViewModelTest.kt` sem `updateModality`/falha; `ActivityDetailScreenTest.kt` sem erro de exclusão/“Apagando...”, `sampleWarning`, rota de 1 ponto, FC ausente, esteira, fuso, erro de modalidade; `ActivitiesScreenTest.kt` sem `isLoading`, vazio, snackbar, clique importar; `ActivityComparisonFormatTest.kt` sem esteira e sem “tudo dentro” com alvo não medido; `HrZoneDistributionCalculatorTest.kt` sem cobertura parcial; `ActivityInsightsCalculatorTest.kt` sem voltas desiguais/`UNKNOWN`; `ActivityChartDataTest.kt` sem cauda sem velocidade; `GpxParserTest.kt` sem tipo; `ActivityDetailScreenshotTest.kt`/`ActivitiesScreenshotTest.kt` sem 360 dp/200% de hero/zonas/story/empty/loading.
- Recomendação: cada correção desta auditoria nasce com teste que falha antes (TDD); adicionar os casos de tabela acima sem reduzir asserts existentes. **Esforço: P-M (distribuído nas fatias).**

**TST-02 · Baixo · Testes frágeis/temporais**
- Evidência: `StoryStudioContentTest.kt:368-379` (`waitUntil(10_000)` de render real; `TESTING.md:680` reconhece flake sob carga); `ActivityDetailViewModelTest.kt:1636` (`Instant.now()`); `FakeTimeProvider.kt:14` (default `Instant.now()`/`ZoneId.systemDefault()`).
- Recomendação: injetar estado de prévia determinístico/fake renderer; fixar `Instant`/`ZoneId` no teste de calibração. **Esforço: P.**

---

## 4. Fora de escopo agora (não fazer nesta frente)

| Ideia | Por que não agora |
|---|---|
| Feed social, ranking, KOMs, comentários | Proibido no MVP/Fase 3 (`AGENTS.md` §12, `PRODUCT.md` §4). |
| Gravação nativa/GPS, player guiado, navegação turn-by-turn | Fora do “import-first”; exigiria permissões e nova superfície de execução. |
| Sync em nuvem/backup restore | Fase 2; MVP só exporta JSON. |
| Importar corridas do Health Connect ou API Zepp | Fora do ciclo atual; Health Connect cobre só sono/RHR/HRV/SpO2. |
| Mapa interativo Google/Mapbox/satélite ou PMTiles | Custo/legal/ADR 0040; rota local cumpre privacidade e offline. |
| Editar métricas/splits/amostras importadas | Risco de corromper a fonte canônica; máximo seguro é modalidade/inclinação e, com ADR, RPE/nota. |
| Análise de cada corrida por LLM no detalhe | Duplicaria o Coach Livre, custo/consentimento nuvem; leitura deve ser determinística. |
| Export individual GPX/FIT ou restauração de backup | Não é promessa do MVP. |
| Resumo semanal dentro de Corridas | Já existe revisão semanal em Tendências; duas fontes criariam divergência. |

---

## 5. Plano de correção

### 5.1 Princípios e gates

- **TDD em toda correção:** teste que falha → implementação → teste verde. Toda regra nova/alterada atualiza `docs/SPORTS_SCIENCE.md` e ganha teste de evidência.
- **Sem regra de treino na UI:** correções de comparação/zonas/insights/rota ficam em `core:domain`/use case; a UI só apresenta.
- **Dado ausente é `null`**, nunca `0`; ausência reduz confiança e é explicada (PRD-07).
- **Mudança de arquitetura, ciência, schema ou import/export em background** exige ADR (curto quando for aditivo) e atualização de `DATA_MODEL.md`/`PRIVACY.md` quando aplicável.
- **Privacidade:** nada de dados reais; fixtures sintéticas/sanitizadas; logs só estruturais sem path/payload.
- **Gates por fatia:** `./gradlew check`, `./gradlew spotlessCheck`, `./gradlew :app:assembleDebug`; `koverVerify` quando tocar `core:domain`; `verifyRoborazziDebug --tests '*ScreenshotTest'` quando houver golden; `python3 tools/check_docs.py` quando tocar contagem/links; `docs/PROGRESS.md`/`ROADMAP.md`/`TESTING.md` atualizados ao fim da fatia.
- **Working tree:** existem alterações não commitadas em `ui/today` e testes de Hoje **fora do escopo** — não tocar; commits só com pedido explícito do usuário 0.

### 5.2 Fatias

#### Fase 0 — Quick wins de confiança e acessibilidade (P, baixo risco, sem schema)
Objetivo: parar de mentir/travar em pontos baratos.
- **PRV-03 (copy + diálogo):** corrigir texto de exclusão (lixeira 7 dias + foto removida agora), manter diálogo aberto com “Apagando...”, snackbar de sucesso; decisão sobre preservar foto na restauração fica para Fase 4 com ADR 0061.
- **PRV-01 (parte copy/doc):** `PRIVACY.md` §2/§4 com provedores de tiles/relevo e o que sai; ajustar copy de Story/Detalhe/Rota para linguagem precisa.
- **PRV-04:** redigir paths/`Throwable` de logs.
- **DAD-13:** GPX sem tipo → `OTHER` (+ teste/fixture).
- **PRD-09:** padronizar “corrida/treino/atividade”, “Corrida não encontrada”, “Apagar corrida”, fonte do mapa, “Esforço 5/10”, “Compartilhar capa 9:16”; esconder FIT/TCX no topo (ou mover para “Detalhes do arquivo”).
- **PRD-10 (parte):** deduplicar estado vazio (uma CTA; usar `McEmptyState.actionLabel` ou remover `FirstRunTipCard` redundante), corrigir texto do picker/formatos.
- **UIX-01, UIX-12, UIX-03, UIX-04, UIX-10, UIX-14:** descrição no nó clicável dos nudges e “−/+”; `navigationBarsPadding`; `hasStoryPlan` derivado de `plan != null` (também dica); pill de import com contraste AA; texto de pills `accentSoft` em `textPrimary`; copy sem jargão.
- **ARQ-08 (higiene):** remover imports/código mortos, constantes duplicadas; addendum no ADR 0061 sobre não reciclar bitmap.
- **TST:** testes de copy/estado/semântica para cada item; atualizar docs de copy/PRIVACY.

#### Fase 1 — Integridade de dados e domínio (Alto, TDD, parte com schema/ADR)
Objetivo: o que a tela mostra tem que estar certo e honesto.
- **1A (sem schema):**
  - **DAD-01:** pace FIT com `movingTimeSec`/`avg_speed`, nota coerente; testes de parser e UI.
  - **DAD-03 + DAD-06:** resumo de comparação ciente de cobertura; suprimir/omitir linha de ritmo em esteira+RPE; testes de formatter e `SessionComparison`.
  - **DAD-04:** estado de save da modalidade, recálculo de derivados e testes de VM (sucesso/falha/recálculo).
  - **DAD-05:** cobertura de zonas, rótulos canônicos do DS, barra semântica, layout 200%; testes de domínio/UI/golden.
  - **DAD-07:** insights por distância/tempo e copy neutra para `UNKNOWN`; atualizar `SPORTS_SCIENCE.md`; testes.
  - **DAD-08:** sanitizador de coordenadas compartilhado; testes de rota/story/parsers.
  - **DAD-09:** fuso do perfil/atividade na lista; remover defaults de `systemDefault`; teste com fusos diferentes.
  - **DAD-10:** deduplicação semântica com lixeira; teste FIT→lixeira→TCX/GPX.
  - **DAD-12:** gráfico com duração real/quebra de lacunas/clamp explícito; testes.
  - **DAD-14:** `linkedSession` no candidato de calibração do detalhe; teste.
  - **DAD-11/PROD-08 (persistência de avisos):** avaliar junto com o pacote de schema.
- **1B (schema/ADR, coordenar migração):**
  - **DAD-02:** distância ausente explícita (modelo/entidade/export/UI) + migração aditiva + ADR curto + `DATA_MODEL.md` + testes de parser/UI/export.
  - **DAD-11:** persistir avisos do parser por atividade/job e exibir no detalhe (se exigir coluna, mesma migração de 1B).
- **PRV-01/PRV-02 (fechamento):** decidir/redigir identificadores do export JSON e documentar; testes de shape do export.

#### Fase 2 — Fluxo Corridas/importação, leitura do detalhe e acessibilidade estrutural (Alto/Médio)
- **PRD-01 + PRD-02:** cards de importação acionáveis (abrir corrida, retry, dismiss/ack, abrir lixeira), separar duplicados de concluídos, status no topo, feedback in-app independente de notificação; testes de VM/UI.
- **PRD-03:** recarregar/reobservar detalhe ao retomar (calibração, mudança externa); teste de retomada.
- **PRD-06 + PRD-07:** modalidade como resumo editável (expandir se `UNKNOWN`/“Corrigir”); estados honestos com CTA (zonas→calibração), mover aviso de amostras, corrigir dica; testes.
- **PRD-05 (parte determinística):** unificar leitura no topo, suprimir elogio genérico, renomear “Coach”; insights de amostras para GPX via domínio/evidência (`SPORTS_SCIENCE`).
- **PRD-10 (resto):** “Ver corrida” após importar/vincular; snackbar com “Acompanhar”.
- **PRD-11:** selo Plano/Livre, tempo no resumo do mês, link “Comparar meses” (ajustar rota se preciso).
- **PRD-12:** marcas de km/scrubber, destaque melhor/pior km, `tnum` + `/km`; testes de UI/semântica.
- **UIX-02, UIX-05, UIX-06, UIX-07, UIX-08, UIX-09, UIX-11, UIX-13:** semântica de seleção/papéis/`selectableGroup`; hero 200%; eixos/resumo do gráfico; estados 9:16 + retry; live regions/progressBar; uma primária por aba; headings/agrupamento; `surfaceElevated` e tokens; goldens 360/200 dark/light.
- **TST:** preencher lacunas de UI/VM/domínio listadas em TST-01 e corrigir TST-02 (fakes de relógio/render).

#### Fase 3 — Performance, estabilidade e arquitetura (Alto)
- **ARQ-02 primeiro:** token de export + escrita Main + testes de corrida “cancelar e iniciar novo”.
- **ARQ-03:** `loadError`/retry, catch de carga e observer, copy amigável, falha de enqueue, tip como fluxo; testes.
- **ARQ-01 + ARQ-06:** extrair `StoryStudioController`/state holder, remover extensões e `@Suppress`, quebrar `ArtStudioContent`, consolidar bags/efeitos e base comum de export (arte × foto viva).
- **PER-02/PER-03/PER-04:** I/O e cálculo fora da Main, paralelizar carga (hero primeiro), pré-computar chart/route/flags no VM, decodificar blob fora da transação, evitar redecodificar no heal/modalidade; testes de VM e (se possível) macrobench/StrictMode.
- **PER-01/PER-05/PER-08:** não compor prévias fora da dobra (`LazyColumn`), pré-cálculo de layout/path, buffer reutilizado, debounce, cache único da foto, crop por transformação/debounce, logo/sprites fora da Main; política de bitmap documentada; testes de recomposição/cancelamento.
- **PER-06/PER-09/PER-10:** progresso em estado isolado, ações estáveis/palette lembrado; cancelar/coalescer `recomputeStoryPlan` e separar invariantes; linhas do mês como `itens` lazy com keys/contentType.
- **PER-11:** `LIMIT`/fluxos, remover prefs do combine, IO no cache de estilo.
- **ARQ-04, ARQ-05, ARQ-07:** piso de duração no domínio; cancelamento relançado; formatadores em `ui/common`.
- Atualizar `ADRs` de memória/replay afetados e medir antes/depois quando possível.

#### Fase 4 — Produto estratégico e decisões arquiteturais (ADRs)
- **PRD-04:** vincular corrida importada a treino do mesmo dia (use case com confirmação/diff/undo; ADR de emenda ao 0033/0085 se necessário).
- **PRD-08:** RPE/nota em corrida importada + preservar RPE manual ao substituir; ADR 0039/schema.
- **PER-07:** export da foto viva em WorkManager/FGS (paridade ADR 0018) + pré-cálculo por frame.
- **PRV-03 (foto na restauração):** decidir se a foto sobrevive ao soft-delete/restauração; ADR 0061.
- **PRD-13/PRD-14:** rota com marcas/elevação e Story com prévia/atalho; busca/filtro no histórico.

#### Fase 5 — Polimento contínuo
- **UIX-13/UIX-15:** dívida de tokens e externalização de strings ao tocar nas telas.
- Testes de flake/relógio, documentação (`TESTING.md`, `DATA_MODEL.md`, `PRIVACY.md`, `PROGRESS.md`, `ROADMAP.md`) e revisão final de acessibilidade em aparelho (TalkBack/200%/dark/light).

### 5.3 Delegação prevista na implementação

| Agente especialista | Frentes/fatias | Responsabilidade |
|---|---|---|
| **Dados/domínio/testes** | Fase 1 (1A/1B), PRV-02, DAD-11 | Parsers/modelo canônico/domínio, migrações, TDD de domínio, `SPORTS_SCIENCE`/`DATA_MODEL`/`PRIVACY` |
| **Arquitetura/código** | Fase 0 higiene, Fase 3 (ARQ-01..07), Fase 4 PRD-04/PRD-08 | Refatoração de ViewModels/controllers, state holders, erros, ADRs, code review arquitetural |
| **Performance** | Fase 3 (PER-01..11) | Perfis de recomposição/bitmap/IO, pré-cálculo, lazy/estabilidade, medição antes/depois |
| **UI/UX e acessibilidade** | Fase 0 (UIX), Fase 2 (UIX), Fase 5 | Telas/componentes, tokens, TalkBack, 200%, goldens 360/200 dark/light |
| **Produto e fluxo** | Fase 2 (PRD-01..12), Fase 4 (PRD-13/14) | Copy, jornada de importação/detalhe, estados vazios, actions/UX, critérios de aceite de produto |
| **Arquiteto chefe (eu)** | Todas | Ordenação/fatias, ADRs, revisão crítica dos diffs, consolidação, gates finais e atualização de docs |

### 5.4 Riscos e cuidados

- **Não tocar no working tree de Hoje (`ui/today` e testes/goldens relacionados)**; rodar `git status`/diff restrito antes de cada fatia.
- **Schema/migração (DAD-02/DAD-11/PRD-08):** nunca `fallbackToDestructiveMigration`; migração aditiva testada + `DATA_MODEL.md` + `Room` version bump.
- **Goldens:** qualquer mudança visual atualiza goldens só com revisão registrada; incluir 360 dp/200% e light/dark.
- **Ciência:** DAD-07/PRD-05 (insights por amostras) só entram com regra/evidência em `SPORTS_SCIENCE.md` e testes; não inventar fisiologia.
- **Privacidade:** revisar copy de mapa/export com cuidado legal; nenhum payload/GPS/path em log/teste; fixtures sintéticas.
- **Escopo:** PRD-04/PRD-08/PER-07 exigem ADR antes do código; não iniciar sem decisão explícita.

---

## 6. Ordem recomendada de execução (resumo)

1. **Fase 0** (quick wins de copy, privacidade documental, acessibilidade barata, higiene).
2. **Fase 1A** (integridade de dados sem schema: FIT pace, comparação, modalidade, zonas, insights, GPS, fuso, dedup lixeira, gráfico, calibração).
3. **Fase 2** (fluxo de importação + detalhe + acessibilidade estrutural) — pode intercalar com 1B.
4. **Fase 1B** (distância ausente/avisos do parser com migração + ADR) quando o pacote de schema for priorizado.
5. **Fase 3** (performance/arquitetura: ARQ-02 antes de tudo, depois load/VM/Studio/lista).
6. **Fase 4** (vinculação histórica, RPE/nota, foto viva em background, rota/search — com ADRs).
7. **Fase 5** (polimento contínuo).

Cada fatia fecha com: teste vermelho→verde, `check`/`spotlessCheck`/`assembleDebug`, cobertura de domínio quando aplicável, goldens revisados, docs atualizados e resumo do que ficou pendente.

---

## 7. Status da implementação — Fase 0 + Fase 1A (27/12/2026)

**Implementado nesta rodada** (sem commit; sem schema):

- **Domínio/dados (Fase 1A):** DAD-01 (pace FIT por tempo em movimento/`avg_speed`), DAD-13 (GPX sem tipo → `OTHER`), DAD-08 (`Coordinates.kt`: descarta `(0,0)` e saltos >30 m/s; usado em rota/story/GPX/TCX/`hasRealRoute`), DAD-07 (insights divididos por distância/tempo com volta fracionada; `UNKNOWN` sem hipótese de calor; `SPORTS_SCIENCE.md` §5.5), DAD-05 (domínio: `HrZoneDistribution.elapsedSec`), DAD-03/DAD-06/UIX-14 (comparação: `unmeasuredTargets`, distância 0 sem veredito, resumo ciente de cobertura, linha de ritmo suprimida em esteira+RPE, RPE como `5/10`), DAD-12 (`ActivityChartData`: lacunas de ritmo, duração real, sem clamp silencioso), DAD-09 (`ActivitySummary.zoneId` + mapping do repositório), DAD-10 (dedup semântica com lixeira via `findBetweenIncludingDeleted` → `ConflictingTrash`).
- **Detalhe/gráfico/zonas (Fase 0 + 1A):** ActivityChart adaptado (lacunas, resumo acessível, escalas independentes), ActivityZones (cobertura, rótulos canônicos, barra com descrição, linhas agrupadas, 200% empilhado, golden novo `activity-detail-zones-narrow-200-dark.png`), DAD-04 (modalidade com `Saving/Saved/Error`, recálculo de insights/zonas/comparação/calibração/leitura/plano, “Salvo.” só após sucesso), DAD-14 (vínculo de sessão estruturada no candidato de calibração e aviso no card), PRV-03 (diálogo de apagar com lixeira de 7 dias, foto removida agora, “Apagando...” e erro), PRD-09/UIX-14/PRV-01 (copy “CORRIDA”, “Apagar corrida”, “Corrida não encontrada”, “Story/Arte da corrida”, mapa OpenFreeMap/OpenStreetMap com região aproximada, “Baixando o mapa público…”, “Compartilhar capa 9:16”, rota local), UIX-03 (`navigationBarsPadding`), UIX-04 (`hasStoryPlan = plan != null` no card e na dica), PRV-04/ARQ-08 (logs estruturais sem path/Throwable; imports/`hasInvalidSize`/ramo duplicado removidos).
- **Studio (Fase 0):** UIX-01 (descrição no nó clicável do nudge), UIX-12 (“−/+” com rótulos acessíveis), UIX-02 (sem “selecionado” duplicado; papéis Tab/RadioButton/Checkbox e `selectableGroup`), UIX-14 (`accentSoft` sempre `textPrimary`), copy (card “Antes de gerar” preciso, “Fechar estúdio”, “Remover a foto?” sem repetição, “STORY DA CORRIDA”/“Só o básico da corrida”/hints “Total/Média/Pico da corrida”), PRV-04 (logs estruturais no Studio).
- **Corridas (Fase 0 + 1A):** DAD-09 (agrupamento e linhas pelo `zoneId` de cada atividade), PRD-10 parcial (estado vazio com uma única CTA; cabeçalho sem botão no vazio/loading; spinner; testes de loading/vazio/importar), UIX-10 (status de importação por `McStatusLabel`, contraste AA), PRD-09 (conflito de lixeira → “Restaure a corrida em Dados e serviços…”).
- **Privacidade/documentação:** `docs/PRIVACY.md` v1.6 (§1/§2/§4: provedores de tile/relevo do Story/arte, área aproximada via `z/x/y` e IP, sem lat/lon exatos, atribuição no frame), addendum do ADR 0061 §7 (não reciclar bitmap da prévia sem política determinística), logs sanitizados nos exportadores (`ArtPngExporter`, `PhotoStoryExporter`) e testes/goldens.

**Testes/goldens:** testes novos/atualizados em `core:model`, `core:domain`, `core:data` e `app` (activities/activitydetail); goldens regravados: `activity-detail-{dark,light,narrow-200-dark,splits-narrow-200-dark}.png`, `activity-detail-zones-narrow-200-dark.png` (novo), `activity-comparison-{dark,light,narrow-200-dark}.png`, `story-studio-{0-extras-dark,0-extras-light,2-extras-dark}` e os demais `story-studio-*` afetados pelo cabeçalho; `activities-*.png` bytes-idênticos.

- **Fase 1B — distância ausente, avisos do parser e export redigido (ADR 0101, 27/12/2026):** DAD-02 (`ImportedActivity.distanceM`/`ActivityLap.distanceM` nullable; parsers FIT/GPX/TCX retornam `null` sem distância; Room v35 aditiva `hasDistance` em activities/laps/alternates com backfill `distanceM <= 0 → ausente` e `importWarnings TEXT`; `ActivitySummary.hasDistance` como flag de presença; dedup/calibração/insights/comparação/story/tendências/prova/gateway sem zero falso; UI Corridas “—” e resumo de mês com cobertura, hero do detalhe “—/Distância não informada neste arquivo”, laps “—”, lixeira/import prompt/PRs sem 0,00 km); DAD-11 (avisos FIT em pt-BR exaustivos persistidos por atividade, bloco “Sobre este arquivo” no detalhe, notificação com primeiro aviso/contagem); PRV-02 (export JSON redige `sourceId`/`sourceFileSha256`/`deviceName`/`rawFilePath`/`fileName`/`sha256` para `null`, exporta `distanceM` null + `hasDistance` + `importWarnings`; copy de Dados e `PRIVACY.md` 1.7; `DATA_MODEL.md` v2.21 Room v35; `ARCHITECTURE.md` v35; `SPORTS_SCIENCE` revisão 1.58; `check_docs` OK). Testes novos/atualizados em core e app; goldens novo `activity-detail-missing-distance-dark.png` e `data-management-{dark,light}.png` regravados; `activities-*`, `activity-detail-*`, comparison e profile verificados.

- **Fase 2 — fluxo, leitura, gráfico/trechos e Studio (ADR 0102, 27/12/2026):** PRD-01/02 (cards de importação acionáveis: Ver corrida/Tentar de novo/Dispensar/Abrir lixeira; duplicadas separadas de concluídas; imports com atenção no topo; snackbar “Acompanhar” rola até imports; jobs de atenção preservados além do teto; `dismissImportJob`), PRD-03 (`onScreenResumed` + `LifecycleResumeEffect` recarrega atividade/perfil e derivados sem perder Studio/export), PRD-05 (`ActivityInsightsCalculator.calculateForActivity` com fallback por amostras R-ACT-01/02, cobertura ≥50%, confiança LOW; bloco “LEITURA DA CORRIDA” unificado no topo; removidos “LEITURA DO COACH”/elogio genérico/“O que aprendemos” duplicado), PRD-06 (modalidade recolhida com resumo + “Corrigir”; UNKNOWN expandido), PRD-07 (zonas ausentes com CTA de calibração; gráfico/trechos ausentes honestos; aviso de amostras reposicionado junto ao gráfico; dica de primeira importação corrigida), PRD-10 (Ver corrida pós-import; snackbar “Acompanhar”), PRD-11 (selo “Plano” + TalkBack, tempo total no mês, “Comparar meses” no mês expandido com callbacks ligados no `MeuCoachApp`), PRD-12/UIX-06/UI-20 (marcas de km com cobertura ≥50% via speed, toque/arraste com detalhe do ponto, “Ver tabela” acessível, destaque Mais rápido/Mais lento + resumo em trechos/leitura, `tnum` e `/km`), UIX-05 (hero 360dp/200% com fontes/distância longa), UIX-07/08/09/13 parcial no Studio (estados de prévia 200% + retry Story/Foto viva, loading/progresso com descrições/live regions/progressBarRangeInfo, uma única CTA primária por aba, sheet `surfaceElevated`/`McDivider`/`McPillShape`/raios do DS), UIX-08 loading/progresso no detalhe, UIX-11 headings no detalhe. Testes/goldens: 250 testes de detalhe/gráfico, 141 de Studio, suíte focada de app verde; novos goldens `activity-detail-hero-narrow-200-dark.png` e `story-studio-preview-error-narrow-200-dark.png`; goldens de activities/detalhe/splits/zonas/story-studio/art-studio regravados e revisados; `check_docs` pendente só da contagem de `@Test` do WIP paralelo de Hoje.

- **Fase 3 — estabilidade, performance e arquitetura (27/12/2026):** ARQ-02 (`PhotoFilmExportController` com token monotônico por export, cancelamento/substituição seguros, progresso/publicação na Main via atualização atômica; teste de regressão de corrida cancelar/novo export + thread de fundo); ARQ-03 (`ActivityDetailUiState.loadError` + `retryLoad` + UI de erro/retry; catch de carga/observer do WorkManager com erros amigáveis e log estrutural; `ActivitiesUiState.loadError`/`retryLoad`, catch de enqueue, dica `firstRunTips` fora do combine; `PhotoFilmExportController`/`ArtExportController` preservados); ARQ-04 (`StoryRecipe.withCamera`/`normalizedForDistance`/`isDurationAllowed`; piso CHASE 45/60 unificado em domínio/VM/UI, bloqueando 45 s em ≥10 km; testes de corrida curta/longa); PER-02/PER-04 (`ActivityRepository.openActivity` lê snapshot em transação curta e decodifica GZIP/samples fora da transação em Default; `openActivityWithModalityHeal` evita dupla decodificação; `updateModality` atualiza `StoredActivity` em memória sem reabrir blob; `deriveDetail`/I/O de stores/foto fora da Main; pendência: emissão progressiva do detalhe); PER-09 (`recomputeJob` cancela/coalesce e não recalcula quando o alvo efetivo não muda; pendência: cache de invariantes rota/splits/zonas); PER-11 parcial (dica separada do combine; IO de `MapBackgroundRenderer`/`StoryMapStyleLoader`; pendente paginação/LIMIT); TST-02 relógio fixo no teste de VM. PER-07/PER-01 (`PhotoStoryFrameRenderer` com estado preparado cacheado e desenho direto no canvas sem bitmap 1080×1920 por frame; `FilmPreview` 360×640@8fps, gate de viewport, cache/conflate/renderer reutilizado, estado de erro imutável; golden `art-studio-tab-photo-film-dark.png` regravado); PER-05 (prévia Story com debounce 120 ms, sessão/renderer reutilizados, logo/sprites fora da Main; Arte com cache compartilhado de foto `ArtPhotoPreviewCache` para preview/thumb/filme e crop com debounce; `CancellationException` relançada; política de bitmap sem reciclagem insegura; pendência: crop por transformação visual e LazyColumn completo das abas); PER-03 (`ActivityDetailUiState.chartData`/`routeData`/`hasHeartRateSamples` pré-computados em Default; `ActivityChartCard(data)`/`ActivityRouteCard(route)` sem reprocessar amostras nem `samples.any`; estado vazio do gráfico distingue <2 amostras × sem ritmo/FC); PER-06 parcial (paleta e `StoryStudioActions`/`ArtStudioActions` lembrados; campos estáveis aos cards e `StoryCard` enxuto; pendência: isolamento do progresso da foto viva em `StateFlow` próprio); PER-10 (linhas do mês como itens lazy com key/contentType, visual de card preservado, textos computados uma vez, callbacks estáveis; goldens de activities regravados por antialias); ARQ-01 (`StoryStudioController` + `ArtPhotoController` + `StoryExportController` + `StoryStudioSupport`, `StoryStudioState` próprio com mirror síncrono no `ActivityDetailUiState`; `ActivityDetailViewModel` 1222→575 linhas, 7 dependências, sem `@Suppress`; `ActivityDetailViewModelArtPhoto.kt` removido; `currentActivityState/updateActivityState` removidos; testes ajustados sem afrouxar); ARQ-06 parcial (`ArtStudioContent` 2494→1499 linhas, composable principal ~696→226, seções em `ArtStudioSections.kt`; helpers compartilhados em `StudioExportCommon.kt`; pendências: base completa de export, seções de `StoryStudioSheet`, redução do bag de callbacks, ARQ-07 mover formatadores). Testes: core story/insights/data e app focado (activities/activitydetail/tutorial/importer/data/importer UI/profile/calibration) verdes; `:app:detekt`/`:app:assembleDebug`/`spotlessCheck` verdes; Roborazzi de activities/detalhe/comparação/story-studio/photo-story verde; goldens sem alteração visual além dos já citados.

**Ainda pendente (próximas fases):** Fase 4 (PRD-04 vínculo histórico de corrida importada a treino do plano, PRD-08 RPE/nota em corrida importada e preservação do RPE manual, PER-07 mover export da foto viva para WorkManager/FGS, PRV-03 preservar foto/arte na restauração da lixeira, PRD-13/14 rota/Story com prévia e busca/filtro no histórico) e Fase 5 (polimento: strings externalizadas UIX-15, spacers 4dp restantes do Studio, crop por transformação visual, LazyColumn completo das abas do Studio, isolamento do progresso da foto viva, paginação/LIMIT de tabelas, invariantes de rota/splits/zonas no domínio, emissão progressiva do detalhe, base completa de export, seções de `StoryStudioSheet`, bag de callbacks, ARQ-07 formatadores, TST-02 flaky/relógio restante, docs). Observação: no fechamento da Fase 3, `check_docs.py` acusa apenas `TESTING.md` desatualizado pela contagem de `@Test` do WIP concorrente de Hoje; `core:domain:detekt`/`VolumeReferenceTest` podem oscilar pelo mesmo WIP em `SessionCompletionRules.kt`, arquivo não tocado por esta frente.

---

### Fase 4 — produto estratégico e decisões arquiteturais (28/12/2026; ADRs 0106–0109, Room v36)

- **PRD-04 / ADR 0106 — vincular corrida importada a treino do plano:** novo use case determinístico `LinkImportedActivityToSession` (same-day local, `date <= today`, qualquer semana existente; revalida lixeira/esporte/1:1/prova/descanso/sessão `PLANNED`), `preview` com `otherSameDayRuns` e evidência explícita, `link` usando as mesmas moléculas 1:1 do `CompleteSession` (sem copiar `userRpe` para carga) e `undo` transacional (`SessionExecutionRepository.undoActivityLink`, `TrainingPlanDao.undoActivityCompletion`, `SessionExecutionDao.deleteById`) que volta a sessão a `PLANNED` e apaga a execução sem mexer em versão/revisões. UI: botão “Vincular a um treino do plano” no card de treino livre, diálogo de confirmação com alvo × evidência e outras corridas do dia, aviso com “Desfazer” e erros amigáveis; recálculo de comparação/leitura/plano calibração. Emenda explícita a 0033/0085/0024/0025; cross-day fora de escopo (exige ADR próprio). ADR 0106 **Aceito em 28/12/2026**.
- **PRD-08 / ADR 0107 — RPE/nota em corrida importada + preservar RPE manual:** Room **v36** aditiva (`activities.userRpe`/`userNote`/`userFeedbackAt` nullable, `MIGRATION_35_36`, `36.json`, cadeias e teste 35→36), `StoredActivity` + `ActivityRepository.updateUserFeedback` validados (RPE 1–10, nota ≤200, limpar com null), proveniência `USER` + data, export JSON aditivo (`userRpe`/`userNote`/`userFeedbackAt`/`userFeedbackProvenance`), `PRIVACY` 1.8 e `DATA_MODEL` 2.22/`SPORTS_SCIENCE` 1.60. RPE/nota é registro somente leitura (não altera sRPE/carga/motor; ADR 0039 intacto); comparação usa fallback `execution?.rpe ?: activity.userRpe`; `replaceManualWithActivity` preserva o RPE manual (regressão em `ImportedRunPromptViewModelTest`/repositório). UI: card “Como foi?” (RPE 1–10 selecionável, nota de uma linha, Salvar/Limpar, “Salvo.”/erro em liveRegion, proveniência/data). ADR 0107 **Aceito em 28/12/2026**.
- **PER-07 / ADR 0108 — Foto viva em background (WorkManager/FGS):** `PhotoFilmExportWorker` `@HiltWorker`/FGS `dataSync` com input serializável (activityId, receitas, registro da foto, `forShare`), `PhotoFilmExportProcessor` (reconstrói plano/receita/foto e descarta como `Stale` se a foto/estado mudou), `WorkManagerPhotoFilmExportCoordinator` (unique work `photo-film-export-<id>`, REPLACE, cancel real), `PhotoFilmExportFailureStore`, `PhotoFilmNotifier` (canal próprio), progresso/ETA throttled e checagem de `DataEpochStore`; `PhotoFilmExportController` vira máquina de estados sobre `WorkInfo` (token, restauração ao reabrir, cancelar/editar em voo → `Stale` sem publicar), contrato `PhotoFilmExportUiState` preservado; `DataResetCoordinator` cancela/limpa; ADR 0108 **Aceito em 28/12/2026**, `ARCHITECTURE`/`PRIVACY` 1.9 atualizados.
- **PRV-03 / ADR 0109 — foto/arte na lixeira até o expurgo:** soft-delete mantém `ArtPhotoStore` (restaurar devolve a arte); expurgo definitivo (worker de 7 dias ou “apagar definitivamente”) usa `TrashPurgeCleanup` (remove metadata+arquivo, staging, falhas e cancela works); reset já limpa tudo; copy do diálogo de apagar corrigida; ADR 0061 addendum §8, ADR 0109 **Aceito em 28/12/2026**, `PRIVACY` atualizada; testes de retenção/restauração/expurgo/sweep.
- **PRD-13 — rota e card Story/Arte:** `RouteData` ganha `kmMarks` (haversine interpolado, cap 100) e `elevationProfile` (≥2 altitudes, amplitude ≥1 m, normalizado) no domínio; `ActivityRouteCard` desenha marcas de km, sentido/seta, legenda e mini-perfil de elevação com descrição acessível; `StoryCard` encurtado com mini-prévia 9:16 local, CTA “Gerar e compartilhar” direto usando a receita atual e “Personalizar”; sem GPS vira card curto “Arte da corrida”/“Abrir Arte”. Goldens novos `activity-detail-route-story-dark.png` e `activity-detail-feedback-narrow-200-dark.png`.
- **PRD-14 — busca e filtro no histórico:** `ActivityHistoryFilter` puro (query normalizada pt-BR por data/modalidade/esporte/origem, modalidade, período “Este mês/30/90 dias” e origem, preservando ordem), `ActivityHistoryFilterBar` compacta (busca + painel “Filtros (N)” com `selectableGroup`/Role, 48 dp), estado vazio de filtro com “Limpar filtros”, dica de primeiro import oculta sob filtro ativo, agrupamento mensal/lazy keys preservados; golden novo `activities-filter-empty-dark.png`; goldens de activities revisados.

### Fase 5 — polimento e dívidas (28/12/2026)

- **PRD-05 restante:** `ActivityDetailDeriver` expõe `nextPlanStep` (próxima sessão da mesma semana via `StorySessionResolver`, sem priorização inventada; descanso suportado) e a leitura unificada ganha a linha “Próximo do plano: …” somente se houver espaço (≤3 linhas).
- **PER-05 restante (crop):** `ArtPhotoLoader.loadSource` decodifica a foto inteira uma vez (com `inSampleSize`, sem upscale nem crop); `ArtCropEditor` usa o bitmap único e recorta por `Canvas.drawImage` segundo `ArtPhotoCrop.resolve` a cada foco/zoom, sem re-decode no settle/atualização; `Aplicar` continua persistindo; política de bitmap sem reciclagem insegura mantida (ADR 0061 §7); testes de fonte/crop e regressão de chamadas de loader.
- **ARQ-07:** formatadores genéricos movidos para `ui/common/ActivityFormatting.kt`; `ActivityFormatters.kt` em `ui/activities` mantém wrappers finos de compatibilidade (WIP de Hoje intocado); imports atualizados em detalhe/tendências/dados/importador; testes de equivalência.
- **ARQ-01/ARQ-06:** `ActivityDetailViewModel` 857→**567 linhas**, sem `@Suppress`; extraídos `ActivityDetailDeriver` (cálculo dos derivados) e `ActivityDetailLinkFeedbackController` (vínculo/undo/feedback com guards, logs estruturais e refresh); removida a entrada `LargeClass` do baseline do detekt (mantida apenas a de `LongParameterList` com a assinatura atual).
- **PER-09 (28/12/2026):** `StoryPlanInvariants` + `StoryPlanCalculator.invariants(...)`/`calculate(invariants, targetDurationSec)` separam rota, splits, zonas e veredito do timeline; `StoryStudioController` cacheia os invariantes por atividade/LTHR/sessões e os reutiliza na troca de duração/câmera; +4 testes (total canônico 5.553), verificação em `PROGRESS` 28/12.
- **PER-06 (28/12/2026):** progresso da foto viva sai de `StoryStudioUiState`/`ActivityDetailUiState` para `StateFlow` próprio no `StoryStudioController`/`ActivityDetailViewModel`; `ArtStudioContent` coleta só em efeitos (`ArtExportShareEffects`/`PhotoFilmFeedbackEffects`), `PhotoFilmPreview` observa só o booleano derivado `exporting` (`distinctUntilChanged`) e `PhotoFilmActions` coleta no escopo dos botões/status; 0 novos testes (total 5.553), goldens inalterados.
- **PER-02 (28/12/2026):** emissão progressiva do detalhe: `ActivityDetailViewModel` publica `activity`/hero antes de perfil/receita/arte/derivação; perfil, receita, arte/foto, avatar e projeções rodam em corrotinas paralelas; `ActivityDetailDeriver.derive` paraleliza plano/comparação/insights/zonas/gráfico/rota/calibração/vínculo/próximo passo; UI mostra hero+métricas+avisos+`LoadingRow` durante a carga derivada, sem placeholders falsos, e hero+retry em falha parcial; +3 testes (`ActivityDetailViewModelTest`, `ActivityDetailScreenTest`), goldens de detalhe inalterados.
- **Verificação consolidada:** `:core:domain:test` (RouteProjection) e `:core:data:testDebugUnitTest` (migração v36 + repositórios/export) verdes; `:app:testDebugUnitTest` focado (1.268 testes em application/story/data/ui.activities/ui.activitydetail/ui.data/ui.importer/ui.trends; 1 falha era assert antigo de RPE manual, atualizado para preservar 6 e classe 9/9 verde); `:app:detekt`/`spotlessCheck` verdes; `:app:assembleDebug` verde; `verifyRoborazziDebug` filtrado de `ActivitiesScreenshotTest` + `ActivityDetailScreenshotTest` verde. `python3 tools/check_docs.py` segue acusando somente `TESTING.md` desatualizado pela contagem de `@Test` do WIP concorrente de Hoje (arquivo não tocado). Sem commit; sem dados reais.
- **Pendências honestas (Fase 5, fora da fatia):** UIX-15 externalização ampla de strings; UIX-13 espaçamentos 6/10/14/7 dp restantes no Studio/lista (revisão de tokens/goldens); PER-08 `LazyColumn` completo das abas do Studio (gate de viewport/cache atuais mantidos); PER-11 paginação/`LIMIT` de `import_jobs`/atividades; formações de `StoryStudioSheet`/bag de callbacks; UIX-15/estilos; validação em aparelho real de FGS/MediaCodec/notificação Android 12+ e TalkBack/200% físico; aceite formal dos ADRs 0106–0109 e atualização de `TESTING.md` pelo dono do WIP de Hoje.
