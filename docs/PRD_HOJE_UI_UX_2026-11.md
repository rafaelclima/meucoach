# PRD — Correção de UI/UX da aba Hoje

**Versão:** 0.19 (P0-01 a P0-06, P1-07 a P1-15, P2-16 a P2-20 implementados — PRD completa)
**Data:** 30/11/2026
**Status:** 20/20 achados implementados em 29–30/11/2026; validação no aparelho da P1-08 liberada pelo usuário 0 em 30/11/2026; validação das demais fatias no aparelho pendente.
**Fonte visual:** três capturas locais da aba Hoje, fornecidas pelo usuário 0 em 29/11/2026. As capturas não estão versionadas.
**Documentos de referência:** `docs/DESIGN_SYSTEM.md` v2.1, `AGENTS.md`, `docs/PRODUCT.md`, `docs/ARCHITECTURE.md`, `docs/TESTING.md`; código em `app/src/main/kotlin/com/meucoach/app/ui/today/TodayScreen.kt`, `.../ui/today/PlanRationale.kt`, `.../ui/replan/ReplanCard.kt`, `.../ui/level/LevelGraduationCard.kt`, `core/designsystem/src/main/kotlin/com/meucoach/core/designsystem/component/McPill.kt`, `McStat.kt`, `McButtons.kt`, `McBottomBar.kt` e `McCharts.kt`.
**Privacidade:** as capturas contêm dados de saúde reais. Elas não foram copiadas para o repositório e este PRD não reproduz valores; cita apenas rótulos de UI e estrutura. Nenhum dado real deve entrar em teste, golden, log ou fixture.

> **Escopo:** somente apresentação e experiência da aba Hoje. Correção de dados, regras de prescrição, ciência e qualquer mudança que altere o treino estão fora. O objetivo não é redesenhar a marca; é corrigir layout, consistência e hierarquia.

---

## 0. Resumo executivo

### 0.1 O que foi avaliado

As três imagens são a mesma tela **Hoje** em três posições de scroll: topo, meio e fim. A avaliação cobre dark mode, numa largura próxima de 360 dp, com as imagens comprimidas por WhatsApp. Não houve medição no aparelho, leitura de árvore de UI, TalkBack, light mode nem estados de loading/empty/error.

### 0.2 Veredito

A direção visual é boa e tem identidade: dark-first, cartões bem espaçados, tipografia editorial, CTA lima e o bloco **POR QUÊ** estão acima da média. O problema é de execução:

- há colisões de texto e colunas instáveis no plano da semana;
- badges do mesmo tipo têm shapes e tamanhos diferentes;
- o gráfico de carga não tem escala, unidade nem legenda;
- o card de treino tem cinco ações e a explicação vem antes do CTA;
- a bottom bar fica muito próxima da gesture bar;
- cores e rótulos carregam significados demais.

O resultado é uma tela que comunica um **relatório** de treino, não um **coach** respondendo “o que eu faço agora?”. A correção é de foco e disciplina de componente, não de redesenho.

### 0.3 Prioridades

| ID | Pri. | Achado em uma linha |
|---|---|---|
| UX-HOJE-01 | **P0** | Linhas do plano da semana colidem e não têm colunas estáveis. |
| UX-HOJE-02 | **P0** | Pill de zona vira elipse de duas linhas. |
| UX-HOJE-03 | **P0** | Pill de delta da carga domina e espreme o número. |
| UX-HOJE-04 | **P0** | Gráfico de carga sem escala, unidade, legenda e zero legível. |
| UX-HOJE-05 | **P0** | Card de treino com cinco ações e CTA abaixo da explicação. |
| UX-HOJE-06 | **P0** | Bottom bar sem folga suficiente da gesture bar. |
| UX-HOJE-07 | **P1** | Card de ajuste com três ações e confiança órfã. |
| UX-HOJE-08 | **P1** | Versões v1/v2 expostas. |
| UX-HOJE-09 | **P1** | Terminologia mistura “Construção”/“BUILD” e outros pares. |
| UX-HOJE-10 | **P1** | Links com setas, alinhamentos e pesos inconsistentes. |
| UX-HOJE-11 | **P1** | Truncamento no meio de palavra e resumo sem separação. |
| UX-HOJE-12 | **P1** | Métricas sem unidade e hints que quebram no meio. |
| UX-HOJE-13 | **P1** | Lima/verde/laranja/oliva usados para muitos significados. |
| UX-HOJE-14 | **P1** | “Planejado” aparece antes do treino real. |
| UX-HOJE-15 | **P1** | Três entradas de explicação e três de ajuste. |
| UX-HOJE-16 | **P2** | Check-in concluído com superfície accent e affordance ambígua. |
| UX-HOJE-17 | **P2** | Ícones da bottom bar com fill/stroke inconsistentes. |
| UX-HOJE-18 | **P2** | Números sem tabular figures. |
| UX-HOJE-19 | **P2** | Microcopy com jargão interno. |
| UX-HOJE-20 | **P2** | Barra do “POR QUÊ” com altura fixa. |

**Status em 30/11/2026:** `UX-HOJE-01` implementado (grid do plano com colunas fixas e status em linha própria; testes de layout e goldens em 100% e 200%), `UX-HOJE-02` implementado (zona em chip compacto de uma linha acima das métricas, status como ponto + label junto ao título; goldens em 360 dp e 200%), `UX-HOJE-03` implementado (número + unidade na mesma linha de base, delta neutro de uma linha abaixo com seta e descrição acessível; goldens 360 dp/200% dark e light), `UX-HOJE-04` implementado (gráfico com leitura, unidade, valores diretos, zero como slot vazio, “Hoje” separado do dado e estado vazio; goldens do gráfico), `UX-HOJE-05` implementado (D1 A+B: CTA acima da rationale, “Trocar” secundária, “Como executar” terciária, “Já corri” com confirmação, POR QUÊ clicável; goldens do Hoje regravados) e `UX-HOJE-06` implementado (bottom bar 72 dp + `navigationBarsPadding`, folga de 12 dp, labels em até 2 linhas a 200%; goldens da bar regravados), `UX-HOJE-07` implementado (card de ajuste/nível com primária + “Agora não”, supressão em overflow com confirmação D6 C + A, `McConfidenceBadge` com dono; goldens do replan regravados) e `UX-HOJE-08` implementado (D5 A + C: pills `vX`/`vX → vY` fora do scroll, auditoria no sheet com “Plano atual · versão X” + rule/evidence IDs e “Nova versão” + “Versão X → Y”; goldens do Hoje/replan regravados; validado no aparelho e liberado pelo usuário 0 em 30/11/2026) e `UX-HOJE-09` implementado (glossário: status “Ajustado”/“Feito”, sublinha “Era …”, “Replanejar semana”, “Ver caminho até a prova”, “O plano foi atualizado”/“Nova versão do plano”; “Hoje é fácil” do domínio fora de escopo; goldens do Hoje/ciclo regravados) e `UX-HOJE-10` implementado (links: navegação com seta + `textSecondary`, ação sem seta, 48 dp, alinhamento por tipo de card; `TodayLinksPolicyTest` verde; 16 goldens do Hoje + ciclo/prova regravados) e `UX-HOJE-11` implementado (resumo com `McDivider` + overline “RESUMO DA SEMANA”, preview truncado em fim de frase/palavra por função testada sem ellipsis no meio de palavra, “Ver mais”/“Ver menos” com 48 dp preservando o contexto; `TodayPlanRationaleTest` + `PlanRationaleTruncateTest` verdes; 5 goldens do plano/próxima semana regravados) e `UX-HOJE-12` implementado (métricas Base/Fadiga/Balanço com unidade “carga” em linha própria, hints curtos `média 42 d`/`média 7 d` com espaço inquebrável, divisores entre colunas, `labelMaxLines`/`hintMaxLines` definidos; `TodayLoadMetricsTest` verde; 3 goldens do plano regravados) e `UX-HOJE-13` implementado (matriz de cor: rótulo POR QUÊ em `textSecondary` com barra lima preservada, pills de fase/evento com texto `textPrimary` sobre `accentSoft`, ícone de corrida em `textSecondary`, `checkin-action` em `textSecondary` com seta — lacuna da P1-10, TSB em `warning` só quando negativo via `loadBalanceColor`; `TodayColorRolesTest` verde; 6 goldens regravados) e `UX-HOJE-14` implementado (título do treino real primeiro, “No lugar de [treino] · [duração]” como contexto secundário abaixo do título e do badge “Ajustado”, prévia do POR QUÊ sem repetir o “Planejado” via `rationalePreview` de apresentação; `TodayPlanTest` atualizado; 3 goldens do header regravados) e `UX-HOJE-15` implementado (uma entrada de explicação por contexto confirmada por inventário + navegação testada por sheet; “Replanejar semana” com descrição “Gera uma sugestão; aplicar é opcional.” separando gerar × aplicar; “Ver explicação”/“Replanejar minha semana”/“Ajustado de …” não reproduzem — resolvidos em P0-05/P1-09; 2 testes novos; 5 goldens do plano regravados) e `UX-HOJE-16` implementado (check-in concluído em superfície inset neutra + ícone de sucesso, sem accent inteira; título “Check-in de hoje” com check; alvo único “Revisar” com seta + 48 dp; 4 testes novos; nenhum golden com drift) e `UX-HOJE-17` implementado como **não reproduzido** (5 ícones já outlined, render único 20 dp, labels mantidos; `BottomBarIconsTest` novo com 3 testes verdes; nenhum golden com drift) e `UX-HOJE-18` implementado (durações do plano com `PlanDurationTextStyle` caption+tnum; metric/McStat/WorkoutMetric/deltas/display já tinham tnum; 4 testes novos; 7 goldens do plano/header regravados) e `UX-HOJE-19` implementado como **não reproduzido** (5 cópias legadas ausentes do código; caíram em P1-07/P1-09/P2-16; `TodayMicrocopyTest` novo com 2 testes verdes; nenhum golden com drift) e `UX-HOJE-20` implementado (barra do POR QUÊ com `IntrinsicSize.Min` + `fillMaxHeight`, sem altura fixa; `TodayWhyBarTest` novo com 2 testes verdes; 6 goldens regravados). **PRD completa: 20/20.** A validação no aparelho pelo usuário 0 segue pendente para as fatias P1.

### 0.4 O que preservar

1. **Dark-first com lima:** identidade forte; não trocar a paleta nem introduzir Material You.
2. **Cartões e tipografia:** raios, respiro e escala estão bons; o problema é o conteúdo dentro deles.
3. **Bloco POR QUÊ:** borda lima, rótulo e rationale com negrito. É o melhor componente da tela e o modelo para os outros.
4. **CTA primário:** “Iniciar” é inequívoco, grande e com bom alvo.
5. **Bottom bar:** seleção óbvia e labels legíveis; manter o padrão, corrigir folga e ícones.
6. **Ideia de status:** ajustado/feito/verificado é útil; falta um componente único e discreto.

### 0.5 Fora de escopo

- Corrigir ou questionar os valores exibidos (duração, distância, ritmo, FC, carga, prontidão).
- Alterar regras de prescrição, periodização, taper, qualidade ou qualquer ciência.
- Adicionar features, novas telas, social, backend, widgets ou IA.
- Trocar a stack, adicionar dependência ou usar dynamic color.
- Redesenhar a marca, a paleta ou a tipografia.
- Commitar as capturas, dados de saúde ou fixtures privadas.
- “Consertar” testes reduzindo cobertura ou removendo asserts.

---

## 1. Método, evidência e limites

### 1.1 Evidência

- As três capturas são a mesma tela, em scroll; a análise é do conjunto, não de telas diferentes.
- A largura aparente é ~360 dp; a escala das imagens é ~2,14 px/dp.
- As imagens estão comprimidas (JPEG); artefatos de compressão não foram tratados como defeito.
- Não há medidas de dp, árvore de UI, TalkBack, light mode, estados de erro nem teste em aparelho.
- O código pode ter evoluído depois das capturas. **Antes de corrigir, reproduza o item no build de `dev`.** Se já estiver corrigido, registre “não reproduzido” e mantenha o teste de regressão.
- Números citados nas imagens não são avaliados. Quando este PRD fala de “delta”, “carga” ou “duração”, é sobre a apresentação, não sobre a correção do dado.

### 1.2 Regra de evidência para testes

- Dados sintéticos, relógio fixo e `TimeProvider`/`Clock` injetado; nenhum dado real.
- Layout e estados visuais: screenshot/golden.
- Ações, labels e semântica: teste de UI/semântica.
- Formatação, truncamento e regras de coluna: teste de unidade quando a lógica for extraível.
- Todo bug corrigido ganha teste que falha antes e passa depois.
- Goldens existentes não são regravados sem justificativa; atualizar apenas os afetados e revisar visualmente.
- Testar sempre 360 dp, narrow e fonte 200%.

### 1.3 Princípios de design que a correção deve respeitar

1. **Um accent:** lima é ação, seleção e progresso. Não é label decorativo, borda de card concluído ou destaque de dado.
2. **Números primeiro:** métricas usam numerais tabulares, unidade explícita e um único herói por card.
3. **Densidade calma:** uma pergunta por card; detalhes sob demanda; não empilhar links e ações.
4. **Um CTA primário por card:** secundárias com peso visual menor; ações destrutivas ou de estado separadas.
5. **Acessível por construção:** 48 dp, AA, fonte escalável, sem dependência de cor.
6. **Componente antes de exceção:** usar `McPill`, `McChip`, `McStat`, `McBarChart`, `McConfidenceBadge`, `McTextButton` e `McCard` antes de criar variações locais.
7. **Dark e light equivalentes:** toda mudança visual precisa de paridade no tema claro.
8. **O rationale não some:** o “por quê” pode ir para um sheet, mas continua acessível.

### 1.4 Severidades

- **P0:** bug visível, colisão, corte, risco de toque ou bloqueio de leitura. Corrigir antes de polir.
- **P1:** inconsistência que confunde, atrasa a decisão ou dilui a confiança.
- **P2:** polimento, microcopy, ícone ou detalhe de tipografia.

---

## 2. Achados e requisitos

### 2.1 P0 — bugs e bloqueios

#### UX-HOJE-01 — Grid das linhas do plano da semana

**Evidência**
- Em duas linhas, o título do treino e a duração se tocam; não há espaço entre eles.
- As durações aparecem em posições diferentes: em uma linha ficam no meio, em outra vão para a borda direita.
- Os pills de status têm larguras diferentes e empurram a duração; em uma linha o conjunto título + duração + status quase não cabe.
- Em fonte 200% ou título longo, a linha quebra ou corta.

**Requisito**
- Grid fixo por linha: dia (`48 dp`), título (peso 1, `maxLines=1`, ellipsis), duração (`56 dp`, alinhada à direita), status em linha própria ou chip compacto.
- O status nunca define a posição da duração; a duração é uma coluna estável.
- Se o status não couber ao lado, ele desce para uma segunda linha, alinhado à esquerda do título, sem empurrar a duração.
- O sublinha “ajustado de …” fica abaixo, alinhada ao título, com `maxLines=2`.

**Aceite**
- Em 360 dp e 200%, nenhum par título/duração se sobrepõe; o título ellipsiza antes da duração.
- As durações de todas as linhas compartilham o mesmo `x` à direita.
- Teste com título de 60 caracteres e com status longo; screenshot `today-plan-dark`, `today-plan-light` e `today-narrow-200-dark` atualizados.
- `TodayPlanTest` cobre linhas ajustadas, feitas e verificadas.

**Arquivos prováveis:** `PlanWeekCard` em `TodayScreen.kt`.

**Risco:** o pill de status pode continuar sendo medido antes da coluna; resolver com uma linha de status separada ou `FlowRow` com largura controlada.

**Status:** implementado em 29/11/2026.

**Implementação:**
- A linha agora é dia (48 dp) + título (peso 1, 8 dp de folga, ellipsis) + duração (`widthIn(min = 56.dp)`, alinhada à direita).
- O status saiu da linha principal e virou uma segunda linha indentada; ele não empurra mais a duração.
- O sublinha “Ajustado de …”, as notas de qualidade e o “Pular” ficam no mesmo bloco da sessão.
- Teste de regressão `TodayPlanTest > plan rows keep durations aligned regardless of status width` compara as durações de três linhas com status de larguras diferentes.
- Goldens novos: `today-plan-adjusted-dark` e `today-plan-adjusted-narrow-200-dark`, com título longo e status de larguras diferentes; o título ellipsiza e a duração permanece intacta. `today-plan-dark`/`light` permaneceram estáveis.
- `./gradlew :app:testDebugUnitTest --tests TodayPlanTest --tests TodayScreenshotTest`, `:app:verifyRoborazziDebug --tests TodayScreenshotTest`, `spotlessCheck`, `assembleDebug` e `lintDebug` verdes.
- Pendência de 200% do pill de status: resolvida em `UX-HOJE-02` com `McStatusLabel` de uma linha; “Feito · verificado” não quebra mais. Em 200%, o rótulo do dia “Dom” ainda quebra na coluna de 48 dp — é anterior a esta fatia e fica para a revisão de grid/`UX-HOJE-12`. O `v1` do header também quebra; fica para `UX-HOJE-08`.

---

#### UX-HOJE-02 — Pill de zona em elipse

**Evidência**
- O pill de zona aparece como uma elipse de duas linhas, com o separador “·” órfão no fim da primeira linha.
- Ele é muito mais alto que o pill de status ao lado e tem escala de texto diferente.
- O header usa `SpaceBetween` com label + dois pills; a largura restante comprime o pill de zona.

**Requisito**
- Pill compacto de uma linha, com altura máxima de 36 dp (padrão de chip do design system) e `maxLines=1`.
- Status e zona são categorias diferentes: status perto do título; zona perto das métricas ou em uma segunda linha do header.
- Se os dois pills não couberem, usar `FlowRow` ou uma linha dedicada; nunca comprimir o texto.
- Adicionar `contentDescription` de zona legível (“Zona 2, leve”).

**Aceite**
- “Z2 · leve” (ou equivalente) renderiza em uma linha, sem “·” órfão, em 360 dp e 200%.
- Nenhum pill do header passa de 36 dp de altura.
- Screenshot e teste de UI confirmam `maxLines=1` e ausência de overflow.

**Arquivos prováveis:** `NextWorkoutCard` em `TodayScreen.kt`; `McPill.kt` (variante compacta, sem mudar o default).

**Risco:** mudar o default de `McPill` afeta outras telas; criar variante explícita.

**Status:** implementado em 29/11/2026.

**Implementação:**
- **Reprodução no build de `dev`:** o golden `today-narrow-200-dark` mostrava o pill de zona comprimido a uma tira na borda do card; o teste novo `TodayWorkoutHeaderTest` falhou no HEAD porque `today-zone-chip` não existia. Não estava corrigido.
- **Design system:** `McCompactPill` — uma linha, `softWrap=false`, ellipsis, `heightIn(min = 28.dp)`, 28 dp a 100% e 33 dp a 200%, `contentDescription` opcional. `McStatusLabel` — ponto + label, sem cápsula. O default de `McPill` não mudou.
- **Header do treino:** o status (“Ajustado hoje”, “Concluído”, “Encerrado”) fica logo abaixo do título; a zona vira chip acima das métricas. O chip usa a cor da zona (Z1–Z5) quando o rótulo traz `Z1..Z5`, mas o texto continua sendo a fonte de verdade. `contentDescription`: “Zona 2, leve”; “Forte · Z4” vira “Zona 4, forte”.
- **Plano da semana:** os status das linhas passaram de `McPill` para `McStatusLabel`, fechando a pendência de 200% da P0-01; o grid dia/título/duração ficou intacto.
- **Testes:** `TodayWorkoutHeaderTest` cobre `lineCount=1`, `maxLines=1`, `softWrap=false`, altura ≤36 dp em 200%, `contentDescription` e a ordem título → status → zona. `TodayPlanTest` segue verde; `TodayBriefingTest` passou a rolar até o selo encerrado.
- **Goldens:** novos `today-workout-header-narrow-dark`, `today-workout-header-narrow-light` e `today-workout-header-narrow-200-dark` (360 dp; o último em 200%); atualizados `today-dark/light`, `today-narrow-dark/200-dark`, `today-next-week-dark`, `today-plan-dark/light` e `today-plan-adjusted-dark/narrow-200-dark`.
- **Pendente:** em 200%, as labels das métricas do card ainda quebram (“DISTÂNCIA”, “INTENSIDADE”) e o dia “Dom” do plano quebra na coluna de 48 dp; ambos são anteriores e ficam para `UX-HOJE-12`/revisão do grid. O `v1` do header do plano continua em `UX-HOJE-08`.

---

#### UX-HOJE-03 — Cabeçalho da carga desequilibrado

**Evidência**
- O pill de delta ocupa duas linhas, é mais alto que o número principal e espreme a unidade “km”.
- O olho vai para o pill, não para o número; a hierarquia está invertida.
- Em fonte maior, o pill e o número colidem.

**Requisito**
- O número é o herói; a unidade fica na mesma linha de base.
- O delta vira um chip de uma linha abaixo do número (“0,91× vs. 4 sem”) ou uma frase curta; sem pill de duas linhas.
- Se o texto do delta for longo, truncar com `contentDescription` ou mover o detalhe para “Ver tendências”.
- A cor do delta segue o papel definido em **D4**; não usar verde só porque é “aumento”.

**Aceite**
- Em 360 dp e 200%, número, unidade e delta não se sobrepõem.
- O delta tem no máximo uma linha; o número continua sendo o maior elemento do header.
- Screenshot de carga atualizado; teste de layout com delta longo.

**Arquivos prováveis:** `WeeklyLoadCard` em `TodayScreen.kt`; `McPill.kt`.

**Risco:** a copy do delta pode ser longa por natureza; a solução deve ser estrutural, não só encurtar o texto.

**Status:** implementado em 29/11/2026.

**Implementação:**
- **Reprodução no build de `dev` (`836a15c`):** o golden novo `today-load-header-narrow-200-dark` mostrava o pill `McPill` amber em quatro linhas (“Aumento 1,42× · últimos 7 d vs. 4 semanas”), maior que o número e cortando o card; `TodayLoadHeaderTest` falhou no HEAD porque o chip de delta ainda não existia. O defeito não estava corrigido.
- **D4 confirmada pelo usuário 0 em 29/11/2026:** opção **C — neutra + seta**. O delta é dado, não veredito; `success`/`warning`/`danger` não julgam aumento ou queda. O `acwrColor` antigo foi removido.
- **Header:** `WeeklyLoadHeader` passou a ser uma `Column`. O número (`McTextStyles.metric`) e a unidade “km” usam `alignByBaseline`; o delta vem em um `McCompactPill` de uma linha abaixo, com `softWrap=false` e ellipsis. A copy visível encurtou para “1,42× vs. 4 sem”; a descrição acessível carrega a comparação completa: “Carga dos últimos 7 dias: 1,42 vezes a média das 4 semanas anteriores.” A seta (`TrendingUp`/`TrendingDown`/`TrendingFlat`) indica a direção sem cor semântica.
- **Calibração:** quando `acwrReliable=false`, o chip vira “Carga em calibração” com descrição “Carga em calibração: histórico de 28 dias ainda insuficiente.”; continua de uma linha e não inventa veredito.
- **Design system:** `McCompactPill` ganhou `leadingIcon` e `textStyle` opcionais (default inalterado); o delta usa `tnum`. `McPill` não mudou. Nenhuma tela fora do Hoje usa `McCompactPill`.
- **Testes:** `TodayLoadHeaderTest` cobre, em 360 dp/200%, a linha de base do número/unidade, a separação do delta, a altura ≤36 dp, uma linha sem wrap, direção/descrição para aumento e queda, calibração e delta longo. `TodayLoadDeltaCopyTest` cobre arredondamento (1,004 vira 1,00 e direção neutra) e a copy. `TodayPlanTest` foi atualizado para a nova copy e `contentDescription`.
- **Goldens:** novos `today-load-header-narrow-200-dark` e `today-load-header-narrow-200-light`; atualizados `today-plan-dark`, `today-plan-light`, `today-plan-adjusted-dark` e `today-next-week-dark` após revisão visual. `today-dark/light`, `today-narrow-*`, `today-briefing-*` e os goldens de prova não mudaram.
- **Pendente:** validar no aparelho (360 dp, 200%, TalkBack e tema claro). O gráfico (`WeeklyLoadBars`) e `UX-HOJE-04` ficaram intocados.

---

#### UX-HOJE-04 — Gráfico de carga sem escala, unidade e zero legível

**Evidência**
- O gráfico de barras não tem eixo, unidade, gridlines nem valores.
- Dias sem carga são barras de 2 dp que parecem ticks; o dia de hoje, quando não tem carga, é um traço lima que parece uma aba selecionada.
- O label do dia de hoje fica branco e os outros cinza; não há legenda explicando o destaque.
- Não há leitura de “como a carga se distribui na semana”.

**Requisito**
- O gráfico responde a uma pergunta: “como a carga se distribui na semana?”.
- Adicionar eixo/scale em km (ou valores no toque), unidade visível e uma frase de leitura.
- Dias com zero não são barras de dado; usar track/base vazio ou espaço reservado.
- O marcador de “hoje” é separado do dado (ponto, label ou underline), não uma barra colorida de 2 dp.
- Adicionar legenda ou rótulo para o destaque; `contentDescription` com os valores diários.
- Semana toda zerada tem estado vazio claro, não uma fileira de traços.

**Aceite**
- Screenshot com dia de hoje zerado e com semana toda zerada; nenhum traço de 2 dp é confundível com dado.
- Eixo/scale ou labels diretos estão visíveis; unidade em km.
- Semântica lista os valores diários; teste de UI.
- Preferir `McBarChart` (Vico) se ele couber; se mantiver o gráfico custom, ele precisa cumprir o mesmo contrato.

**Arquivos prováveis:** `WeeklyLoadCard`/`WeeklyLoadBars` em `TodayScreen.kt`; `McCharts.kt`.

**Risco:** eixo adiciona altura; usar escala compacta ou labels diretos.

**Status:** implementado em 29/11/2026.

**Implementação:**
- **Reprodução no HEAD (`74fddc2`):** os 5 testes novos de `TodayLoadChartTest` falharam no HEAD (sem `today-load-chart`, sem descrição acessível, traço lima de hoje, traços de 2 dp e semana zerada sem estado claro). O golden `today-plan-dark` antigo mostrava a fileira de traços com o traço lima de hoje (Sex, zerado). O defeito não estava corrigido.
- **Decisão de componente:** `McBarChart` (Vico) **não coube** sem distorcer o contrato: com dias vazios como `null` o Vico corta o domínio de x e some com os labels das pontas (Seg/Dom no dado demo); com `0.0` ele renderiza eixos sem barras na semana toda zerada, sem estado vazio. O gráfico custom foi mantido e cumpre o mesmo contrato (eixo base, unidade, labels diretos, estado vazio, descrição acessível); `McCharts.kt` não mudou e nenhuma dependência entrou.
- **Chart (`WeeklyLoadChart`, antes `WeeklyLoadBars`):** uma pergunta (“como a carga se distribui na semana?”). Linha de leitura “Carga por dia da semana, em km.”; labels diretos de valor (`tnum`) sobre cada barra, com o máximo em `textPrimary`; eixo base de 1 dp (`borderSubtle`); labels Seg–Dom, com hoje trocado pelo label **“Hoje”** em `textPrimary` (marcador separado do dado; cor nunca é o único sinal).
- **Zero:** dia sem carga é slot vazio (espaço reservado com label), nunca barra de 2 dp. Semana toda zerada (header com dado da janela móvel, semana sem corrida) renderiza a moldura da semana + “Sem corridas nesta semana.” — sem duplicar o estado vazio do card (“Nenhuma corrida nesta semana”), que continua valendo quando não há dado nenhum.
- **Escala/altura:** barras 16 dp, proporção relativa ao máximo (64 dp); a altura do gráfico continua 88 dp e a área da barra encolhe conforme a fonte (linha de valor computada via `fontScale`) em vez de cortar contra o card. Labels de dia e de valor têm tamanho visual limitado a ~14/15 sp em fontes grandes para caber no slot de ~35 dp em 360 dp; `TextAutoSize` não engajou sob Robolectric, então o cap é determinístico.
- **Acessibilidade:** `contentDescription` único no gráfico (`mergeDescendants`): “Carga por dia da semana, em km. Seg: sem corrida. Ter: 4,2 km. … hoje (Sex): sem corrida. …”. Números tabulares; nada dependente só de cor (label “Hoje”).
- **Testes:** `TodayLoadChartTest` (descrição com valores + unidade, hoje zerado sem barra — zero pixels lima no gráfico —, dias zerados sem traços, hoje com carga destacado, semana zerada com estado claro). `TodayLoadChartScreenshotTest` com 4 goldens: `today-load-chart-narrow-200-{dark,light}` (hoje zerado, 360 dp/200%) e `today-load-chart-empty-{dark,light}` (semana toda zerada).
- **Goldens:** novos os 4 do gráfico; atualizados `today-plan-dark`, `today-plan-light` e `today-plan-adjusted-dark` após revisão visual (o gráfico entra no viewport). `today-dark/light`, `today-narrow-*`, `today-next-week-dark`, `today-race-*`, `today-checklist-dark`, `today-briefing-*`, `today-plan-adjusted-narrow-200-dark` e os goldens de carga (header) ficaram estáveis.
- **Pendente:** validar no aparelho (TalkBack no gráfico, 360 dp, 200%, tema claro). O header número + delta não foi tocado; `UX-HOJE-05` segue aberto.

---

#### UX-HOJE-05 — Card de treino com cinco ações e hierarquia invertida

**Evidência**
- O card tem “Ver explicação”, “Como correr hoje” (botão full-width), “Trocar”, “Iniciar” e “Concluir treino”.
- “Como correr hoje” tem mais peso visual que “Trocar”, que é uma ação de mesma ou maior consequência.
- “Concluir treino” é um link alinhado à direita embaixo de “Iniciar”; parece uma legenda do botão.
- “Iniciar” e “Concluir” aparecem ao mesmo tempo, sem estado que explique a diferença.
- A explicação vem antes do CTA; em tela menor ou fonte maior, o “Iniciar” pode cair abaixo da dobra.
- “Ver explicação” duplica o bloco “POR QUÊ”.

**Requisito**
- Uma ação primária por card: “Iniciar”.
- “Trocar” como secundária.
- “Como executar” como terciária (texto ou botão menor), não um botão full-width.
- “Concluir” dependente de estado: só depois de iniciar, ou como “Já corri” secundária com confirmação.
- “Ver explicação” fundido ao “POR QUÊ” ou movido para o sheet; uma entrada de explicação por contexto.
- O CTA fica acima da rationale longa ou em barra sticky; a explicação continua acessível.

**Aceite**
- No máximo dois botões visíveis (“Iniciar” e “Trocar”) e um link terciário (“Como executar”); “Concluir” só aparece no estado próprio.
- “Iniciar” é o único botão preenchido e fica visível sem rolar pela rationale em 360×640 e 200%.
- “Concluir” não aparece antes de iniciar; o fluxo de estado é testado.
- Screenshot e teste de UI de ações.

**Arquivos prováveis:** `NextWorkoutCard` em `TodayScreen.kt`.

**Risco:** mudar o fluxo de conclusão; manter “Concluir” acessível e testar todos os estados (`PLANNED`, `DONE`, `CLOSED`).

**Status:** implementado em 30/11/2026 (D1 = A+B, escolha do usuário 0).

**Implementação:**
- **Reprodução no HEAD `5992970`:** `TodayWorkoutActionsTest` (novo) falhou em 6/9 no HEAD — “Concluir treino” e “Ver explicação” soltos, “Como correr hoje” full-width (`today-briefing-cta`) e CTA abaixo da rationale. O defeito não estava corrigido.
- **Hierarquia (D1 A+B):** `Row today-workout-actions` com “Trocar” (`McSecondaryButton`) + “Iniciar” (`McPrimaryButton`, único preenchido, tag `today-start-cta`) acima da rationale; linha terciária com “Como executar” (`McTextButton`, mesma tag `today-briefing-cta`, mesmo sheet, conteúdo intacto) + “Já corri” (`McTextButton`, tag `complete-today`, abre o mesmo `CompleteSessionDialog` com confirmação por evidência). “Concluir treino” não aparece mais no card; a conclusão principal segue via Iniciar → “Encerrar treino” → diálogo (A), com “Já corri” como secundária confirmada (B).
- **POR QUÊ fundido:** removido o `McTextButton` “Ver explicação”; o bloco POR QUÊ virou `Row today-why-open` clicável (`role=Button`) que abre o mesmo sheet; uma entrada por contexto. Em `DONE`/`CLOSED` sem ações, o POR QUÊ continua acessível.
- **Estados preservados:** `PLANNED`/`DONE`/`CLOSED`, `canTrain=false` (Iniciar/Já corri desabilitados), `canComplete=false` (dia sem sessão planejada/prova → desabilitados), `completionMessage` + “Entendi”, “Ver corrida”/`today-open-activity` e “Corrigir registro”/`correct-manual` no `done`, briefing ausente (sem “Como executar”, com “Já corri”).
- **Testes:** `TodayWorkoutActionsTest` (9 testes: hierarquia/ordem CTA × rationale, “Já corri” abre diálogo, POR QUÊ abre sheet, `DONE`/`CLOSED` sem ações, `canTrain=false` desabilitado, briefing ausente, CTA visível em 360×640/200%). `TodayPlanTest`/`TodayBriefingTest` atualizados para “Já corri”/“Como executar”/`today-why-open`. `TodayLoadHeaderTest.setLoadState` agora rola até “Ver tendências” (o card do treino encurtou e o scroll mínimo até “CARGA DA SEMANA” deixava valor/delta fora do viewport em 200%).
- **Goldens:** regravados após revisão (mudança intencional de layout/labels): `today-dark/light`, `today-narrow-dark`, `today-next-week-dark`, `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-workout-header-narrow-{dark,light,200-dark}`. `today-race-*`, `today-briefing-*`, `today-load-chart-*` e `today-load-header-*` intactos (sheet e gráfico não mudados).
- **Pendente:** validar no aparelho (360 dp, 200%, TalkBack no POR QUÊ/Já corri, tema claro); `UX-HOJE-06` (bottom bar) é o próximo P0.

---

#### UX-HOJE-06 — Bottom bar sem folga suficiente da gesture bar

**Evidência**
- Os labels da bottom bar ficam muito próximos do pill de gesto do sistema.
- A captura mostra a barra sem uma separação forte do conteúdo acima.
- O design system especifica **72 dp + safe area**; o componente usa `heightIn(min = 68.dp)`.
- Em fonte 200%, “Tendências” pode truncar.

**Requisito**
- Altura mínima de 72 dp + `navigationBarsPadding`.
- Folga adicional de 12–16 dp entre labels e gesture bar.
- Divisória ou scrim sutil entre conteúdo e barra; conteúdo não deve parecer “cortado” pela barra.
- Alvos de 48 dp; labels com `maxLines=2` e sem corte em 200%.
- Testar gesture nav e 3-button nav.

**Aceite**
- Screenshot com gesture nav e 3-button nav; labels não encostam no pill de gesto.
- Altura ≥72 dp + inset; teste de UI/screenshot `bottom-bar-*`.
- Nenhum label crítico truncado em 200%.

**Arquivos prováveis:** `McBottomBar.kt`; `BottomBarScreenshotTest`.

**Risco:** afeta todas as telas; rodar a suíte de screenshots e revisar.

**Status:** implementado em 30/11/2026.

**Implementação:**
- **Reprodução no HEAD `7589e72`:** o teste novo `bottom bar meets 72dp minimum before insets` falhou no HEAD (`Actual height is 68.0.dp, expected at least 72.0.dp`); o componente usava `heightIn(min = 68.dp)`. O defeito não estava corrigido.
- **`McBottomBar`:** `heightIn(min = 68.dp)` → `72 dp` na `Row` e nos itens; `navigationBarsPadding()` mantido (cobre gesture nav e 3-button nav via inset do sistema); padding dos itens `6 dp` vertical → `top 8 dp / bottom 12 dp` (folga de 12 dp entre labels e gesture bar além do inset); fundo `background` com tokens + `HorizontalDivider` (`borderSubtle`) mantida como separação; `maxLines = 2` e `Role.Tab` intactos; sem hex solto, sem dependência nova.
- **Testes:** `bottom bar meets 72dp minimum before insets` (72 dp + alvos ≥48 dp/largura ≥48 dp), `labels stay visible with two lines at 200 percent` (“Tendências” visível em 2 linhas) e os existentes (cresce em 200% ≥80 dp, `Role.Tab` + clique). `TodayPlanTest`, `TodayScreenshotTest`, `TodayWorkoutHeaderTest`, `TodayLoadHeaderTest` verdes; `verifyRoborazziDebug --tests TodayScreenshotTest` verde.
- **Goldens:** regravados após revisão (mudança intencional de altura/respiro): `bottom-bar-dark`, `bottom-bar-light` e `bottom-bar-narrow-200-dark` (labels quebram em 2 linhas em 200% sem sumir). Suíte completa: só os 3 da bar driftaram; nenhum golden de tela afunda a bar (telas capturam conteúdo, não o `Scaffold`). `TodayLoadChartScreenshotTest narrow-200` falhou na suíte cheia com `Unable to find the image of the target root component` mas passa isolado — flake preexistente documentado, não regressão.
- **Pendente:** validar no aparelho (gesture nav vs 3-button nav, 200%, TalkBack nos 5 tabs, tema claro).

---

### 2.2 P1 — consistência e compreensão

#### UX-HOJE-07 — Card de ajuste com três ações e confiança órfã

**Evidência**
- O card tem “Ajustar a semana” (primária), “Agora não” e “Não sugerir hoje” (duas text buttons lima, mesmo peso).
- “Não sugerir hoje” é ambíguo: não sugerir este ajuste ou não sugerir treino hoje?
- “Confiança média na sugestão” aparece sozinha no rodapé, sem valor, escala ou ícone; parece um rótulo que perdeu o dado.

**Requisito**
- Uma primária e uma secundária visíveis; a supressão mais forte vai para overflow/menu com confirmação e copy que explicita a consequência.
- A confiança usa `McConfidenceBadge` perto do título ou uma escala de 3 níveis; não deixar caption solta.
- O mesmo padrão vale para `LevelGraduationCard`, que compartilha o desenho.

**Aceite**
- No máximo duas ações visíveis; supressão exige confirmação.
- `McConfidenceBadge` visível com label; sem caption “confiança” sem contexto.
- Screenshot e teste de UI de recusa/supressão.

**Arquivos prováveis:** `ReplanCard.kt`, `LevelGraduationCard.kt`, `ReplanUi`/`LevelGraduationUi`.

**Status:** implementado em 30/11/2026 (D6 = C + A, decisão do usuário 0).

**Implementação:**
- **Reprodução no HEAD `7589e72`:** os 3 testes novos falharam no HEAD — “Não sugerir hoje” e a caption órfã “Confiança média na sugestão” visíveis no card, sem overflow nem diálogo. O defeito não estava corrigido.
- **Hierarquia (D6 C + A):** primária (“Ajustar a semana” / “Subir para …”) + secundária “Agora não” visíveis; a supressão foi para `IconButton` “Mais opções” (48 dp) com `DropdownMenu` (“Não mostrar este ajuste hoje” / “Não mostrar esta sugestão hoje”) que abre `AlertDialog` com consequência explícita (“some pelo resto do dia; o plano/nível atual continua valendo”) e confirmação (“Não mostrar hoje”) + “Voltar”. Sem a confirmação, nada é suprimido.
- **Confiança com dono:** caption órfã removida (`confidenceLabel`/`levelConfidenceLabel` apagadas); `McConfidenceBadge` com `owner` (“Ajuste · confiança média”, “Nível · confiança média”) junto ao título. Mesmo padrão no `LevelGraduationCard`.
- **Testes:** 2 novos no `TodayReplanTest` (overflow + confirmação, cancelamento sem efeito) + 1 no `LevelGraduationCardTest`; fluxos antigos atualizados para o novo caminho; `LevelGraduationProfileTest` passou a rolar até o aceite (card cresceu com o badge). Suites do Hoje/nível/replan/Coach e gates de vocabulário verdes.
- **Goldens:** `replan-dark/light` regravados após revisão (badge + “Agora não” + overflow; mudança intencional). `today-*`, `bottom-bar-*` e demais goldens estáveis.
- **Pendente:** validar no aparelho (overflow, diálogo e badge nos dois cards, 200%, TalkBack, tema claro); `UX-HOJE-08` (versões v1/v2) é o próximo P1 de decisão.

---

#### UX-HOJE-08 — Versões v1/v2 expostas

**Evidência**
- “v1” aparece no canto do card de plano; “v1 → v2” aparece no card de ajuste.
- São números internos, sem explicação do que mudou; parecem debug.

**Requisito**
- Remover versões do scroll principal. Usar “Plano atual”/“Nova versão” quando necessário.
- Se a auditoria precisar do número, mostrar em um sheet “Detalhes do plano”, junto de rule IDs/evidence IDs.
- Não usar o número como título ou pill principal.

**Aceite**
- Nenhum `v1`/`v2` no conteúdo principal da aba Hoje; teste de semântica.
- O sheet de detalhes continua acessível e testado.

**Arquivos prováveis:** `PlanWeekCard`, `ReplanCard`, `ReplanUi`.

**Status:** implementado em 30/11/2026 (D5 = A + C, decisão do usuário 0).

**Implementação:**
- **Reprodução no HEAD `54bd479`:** o teste novo `TodayPlanVersionAuditTest` (3 testes) falhou 3/3 no HEAD — `plan-version` (`v2`) no header do plano, `replan-version` (`v1 → v2`) no card de ajuste e título “Plano v1 → v2” no sheet. O defeito não estava corrigido.
- **A (remover do scroll):** pill `v${planVersion}` removido do header do `PlanWeekCard` (só restam “Recuperação”/“Ajustado hoje” quando aplicáveis); pill `vFrom → vTo` removido do header do `ReplanSuggestionCard` (só o overline “AJUSTE DA SEMANA”); import `McPill` removido do `ReplanCard.kt`. Mesma correção vale para o Coach, que reutiliza o card no sheet de sugestão.
- **C (auditoria no sheet):** `ReplanChangesSheet` trocou o título-número por título “Nova versão” (`replan-changes-title`) + linha de auditoria “Versão X → Y” (`replan-changes-version`, caption `textTertiary`); `ExplanationSheet` do plano ganhou `planVersion` opcional e linha “Plano atual · versão X” (`plan-details-version`) dentro de “Ver fontes e detalhes técnicos”, junto às regras/evidências já existentes. Nenhum número virou título/pill principal.
- **Testes:** `TodayPlanVersionAuditTest` (scroll sem `plan-version`/`replan-version`/`v1 → v2`/`Plano v1 → v2`/`v2`; sheet do plano com versão + `R-`/`EV-` após o toggle; sheet de revisão com “Nova versão” + “Versão 1 → 2”); `TodayReplanTest` atualizado (sem badge, “Nova versão” no diff) e `CoachScreenTest` atualizado (sheet sem selo de versão, headline preservada). Suites do Hoje/Coach/conteúdo/nível/perfil verdes.
- **Goldens:** regravados após revisão visual (só o pill interno sumiu; o deslocamento vertical do diff é o header mais baixo): `replan-dark/light`, `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-workout-header-narrow-{dark,light}` e `today-next-week-dark`. `today-dark/light`, `today-narrow-*`, `today-race-*`, `today-briefing-*`, `today-load-*`, `today-checklist-dark` e `bottom-bar-*` estáveis.
- **Pendente:** ~~validar no aparelho (scroll sem versões, sheet “Por que este plano?” com versão + IDs, sheet “O QUE MUDOU” com “Nova versão”, 200%, TalkBack, tema claro);~~ **validado no aparelho e liberado pelo usuário 0 em 30/11/2026;** `UX-HOJE-09` (terminologia) é o próximo P1.

---

#### UX-HOJE-09 — Terminologia inconsistente

**Evidência**
- “Construção” no pill e “Fase BUILD” no texto do mesmo card.
- “Ajustado hoje” e “Feito · ajustado” descrevem o mesmo estado com palavras diferentes.
- “Replanejar minha semana” e “Ajustar a semana” competem; “Trocar” e “Replanejar” também.
- “Hoje é fácil” (frase) convive com “Rodagem” (substantivo) na mesma lista.
- “Ver caminho” é vago; “motor do plano” é interno; “Ajustado de Intervalado” soa traduzido.

**Requisito**
- Um glossário único, em pt-BR, aplicado à UI:
  - fase: “Construção” (nunca “BUILD”);
  - status: “Ajustado” / “Feito” com critérios claros;
  - ação de semana: “Ajustar semana” (aplicar sugestão) vs. “Replanejar semana” (gerar novo plano), com descrição;
  - treino: nomes substantivos (“Rodagem”, “Intervalado”, “Longão”);
  - links: “Ver plano completo” em vez de “Ver caminho”;
  - rationale: “O plano foi atualizado” em vez de “O motor evoluiu”;
  - ajuste: “Era Intervalado” ou “Substituiu Intervalado” em vez de “Ajustado de Intervalado”.
- Atualizar o glossário/vocabulary gate se a mudança for global.

**Aceite**
- Busca por “BUILD”, “motor do plano” e “Ajustado de” não encontra UI em pt-BR.
- Testes de copy/vocabulário; screenshot atualizado.

**Arquivos prováveis:** `TodayScreen`, `CycleSummary`, `ReplanCard`, `ExplanationCatalog`, `MesoPhaseLabels`, `strings.xml`, `ForbiddenVocabulary`.

**Status:** implementado em 30/11/2026. Validação no aparelho da P1-08 liberada pelo usuário 0 em 30/11/2026.

**Implementação:**
- **Reprodução no HEAD `54bd479` + P1-08:** `TodayGlossaryTest` (4 testes) e `ReplanCopyTest` (2 testes), novos, falharam 6/6 antes da correção — “Ajustado de …” na sublinha, “Feito · ajustado”, “Ajustado hoje” (pill + status), “Replanejar minha semana”, “Ver caminho” e “O motor do plano evoluiu”/“nova versão do motor” ainda na UI.
- **Motor → plano:** `ReplanUi.body()` do `ENGINE_UPGRADE` agora “O plano foi atualizado. Posso regenerar…” (prescrito na PRD); causa `ENGINE_UPGRADE` virou “nova versão do plano” no app (`ReplanUi`) e no domínio (`PlanReplanner.label()` + `rationale()` “Nova versão do plano disponível. …”). Troca só de substantivo, sem mudar regra, gatilho ou causas; recusa por versão/hash intacta (texto do motivo é livre e só flui para o sheet). `ApplyReplanTest` atualizado para a nova copy; `PlanReplannerTest` (`suggests an engine upgrade…`) agora ancora “Nova versão do plano” sem “motor”. “Referência do motor”/“O motor decide o treino” mantidos — são [OK] da auditoria F6, decisão do usuário 0.
- **Status “Ajustado”/“Feito”:** linha `DONE` + ajustada agora “Feito” (a sublinha “Era …” preserva que houve ajuste); pill do plano e status do treino agora “Ajustado” (antes “Ajustado hoje”). Padrão passa a ser ponto + label único, igual a “Feito · verificado”.
- **Ajuste:** sublinha “Ajustado de X · N min” → “Era X · N min” (`maxLines=2` intacto).
- **Ações da semana:** “Replanejar minha semana” → “Replanejar semana” (gera novo plano); “Ajustar a semana” (aplica a sugestão) e “Trocar” (só sessão) mantidos — validados na P1-07. A distinção aplicar-vs-gerar já vive nos contextos (primária do card vs. link do plano).
- **Link do ciclo:** “Ver caminho” → “Ver caminho até a prova” — desvio justificado da PRD (“Ver plano completo” abriria expectativa errada: o destino é o sheet “Caminho até a prova”, cujo título o link agora espelha; `contentDescription` já dizia “Ver caminho até a prova.”). `McTextButton` em `FlowRow`, 48 dp intactos.
- **Fase:** nenhum “BUILD” na UI — `MesoPhaseLabels` já centraliza (“Construção”, “Pico”, “Semana de prova”; ADR 0071 §2.2); enum `MesoPhase.BUILD` é código, não texto (exceção canônica do gate).
- **“Hoje é fácil” (frase vs. substantivo):** verificado e **fora do escopo desta fatia** — são `title`s de prescrição produzidos pelo domínio (`QualityOpportunity.cardTitle`), não copy de UI; mudá-los altera dado/prescrição (fora de escopo da PRD §0.5/§7) e exige bump de engine + revisão de ciência. Fica para a fatia dona, com ADR.
- **Testes:** `TodayGlossaryTest` (Era/Feito, “Ajustado” sem “hoje”, links do glossário + sweep sem BUILD/motor, sugestão ENGINE_UPGRADE fim-a-fim via `toUi`) e `ReplanCopyTest` (headline/body/causa sem “motor”); `TodayPlanTest` (“Era …”/“Feito”), `TodayReplanTest` (“Replanejar semana”), `ApplyReplanTest` e `PlanReplannerTest` atualizados. Suites do Hoje/Coach/replan/perfil/conteúdo/application e `:core:domain:test` verdes; gates de vocabulário verdes (nenhum termo novo proibido).
- **Goldens:** regravados após revisão visual (só copy do glossário, sem colisão/corte): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-workout-header-narrow-{dark,light,200-dark}`, `today-next-week-dark`, `today-cycle-summary-dark`. `replan-dark/light` **não mudaram nesta fatia** (verify passou com os bytes da P1-08 antes de regravar; o card MISSED_SESSIONS não tem copy de motor). Demais goldens estáveis.
- **Pendente:** validar a copy no aparelho (200%, TalkBack, tema claro); `UX-HOJE-10` (links/setas) é o próximo P1.

---

#### UX-HOJE-10 — Links com setas, alinhamentos e pesos inconsistentes

**Evidência**
- Alguns links têm seta (“Ver recuperação”, “Ver tendências”, “Revisar”); outros não (“Ver mais”, “Por que este plano?”, “Replanejar minha semana”, “Ver explicação”).
- Alguns ficam à esquerda; outros à direita, no mesmo tipo de card.
- “Ver recuperação” em cinza parece desabilitado.
- Todos usam lima, competindo com o CTA.

**Requisito**
- Política única: link de navegação tem seta; ação no lugar não tem.
- Alinhamento consistente por tipo de card (rodapé à direita ou tudo à esquerda).
- Link secundário usa `textSecondary`, não lima; lima fica para ação.
- Alvos de 48 dp; no máximo 1–2 links por card; o resto em “Mais”/sheet.

**Aceite**
- Auditoria de todos os `McTextButton` da aba Hoje; nenhum caso fora da política.
- Screenshot; teste de UI; contraste AA.

**Arquivos prováveis:** `TodayScreen`, `CycleSummary`, `ReplanCard`, `McButtons.kt`.

**Status:** implementado em 30/11/2026.

**Implementação:**
- **Reprodução no HEAD `67752ce`:** o teste novo `TodayLinksPolicyTest` (6 testes) falhou no HEAD — `complete-today` com 40 dp (`expected >= 48.dp`), navegação sem seta (`Ver corrida`, `Por que este plano?`, `Ver o que mudou`, `Ver caminho até a prova`, `Como executar`, `Ver passagens por km`) e secundários em lima competindo com o CTA. O defeito não estava corrigido.
- **Política (`McButtons.kt` + `DESIGN_SYSTEM.md`):** navegação tem seta (`trailingArrow=true`) e usa `textSecondary`; ação no lugar não tem seta (afirmativa em lima, dispensa neutra em `textSecondary`); rodapé único à direita, rodapé múltiplo à esquerda, pares em `SpaceBetween`, por-linha à direita; todos com `heightIn(min = 48.dp)`; 1–2 links por card (plano com 3 condicionais — por quê + o que mudou + replanejar — todos à esquerda com cor/seta distintas). Seta do `McTextButton` com `testTag("mc-link-arrow")` para auditoria; `contentDescription` continua no texto (seta decorativa, TalkBack intacto).
- **Hoje/replan/ciclo/prova:** `Como executar`/`Ver corrida` 2×/`Por que este plano?`/`Ver o que mudou` 2×/`Ver caminho até a prova`/`Ver tendências` 2×/`Ver recuperação`/`Por que esta prontidão?`/`Fazer check-in`/`Revisar`/`Ver passagens por km` com seta + `textSecondary`; `Já corri`/`Pular`/`Replanejar semana`/`Corrigir`/`Agora não`/`Desfazer`/`Vincular`/`Salvar`/`Encerrar`/`Concluir` em lima sem seta; `Entendi`/`Fechar`/`Cancelar`/`Voltar`/`Ver mais-menos`/`Ver fontes` neutros em `textSecondary` sem seta; 48 dp em todos (44 sites ui/today + ui/replan + 2 no bloco comum de prova).
- **Não reproduzidos (§1.1):** `Ver explicação` (removido na P0-05, POR QUÊ tocável) e `Replanejar minha semana` como texto (virou `Replanejar semana` na P1-09); o padrão sem-seta persistia e foi corrigido.
- **Testes:** `TodayLinksPolicyTest` verde (seta/navegação, 48 dp, alinhamento Start/End, AA de `textSecondary` nas duas marcas); `TodayPlanTest`/`TodayReplanTest`/`TodayGlossaryTest`/`ReplanCopyTest`/`TodayPlanVersionAuditTest`, suites do Hoje/Coach/replan e gates de vocabulário verdes.
- **Goldens:** regravados após revisão visual (seta + cinza + 48 dp, sem colisão/corte; 200% mantém o wrap pré-existente de `Por que esta prontidão?`, pendente do grid da UX-HOJE-12): 16 do `TodayScreenshotTest`, `today-cycle-summary-dark`, `profile-race-dark/light`. `replan-dark/light` intactos (altura já contida pelo overflow de 48 dp).
- **Pendente:** validar no aparelho (200%, TalkBack com setas anunciadas como parte do link, tema claro).

---

#### UX-HOJE-11 — Truncamento no meio de palavra e resumo sem separação

**Evidência**
- O resumo da semana termina em “sema…” (palavra cortada).
- O parágrafo começa logo abaixo da última linha de treino, sem divisória nem rótulo; parece uma nota daquele dia.
- “Ver mais” aparece depois do corte.

**Requisito**
- Não cortar no meio de palavra. Mostrar o texto completo se ele couber em poucas linhas; caso contrário, truncar em fim de frase com função testada.
- Separar o resumo com `McDivider` + overline “RESUMO DA SEMANA” ou um card próprio.
- “Ver mais” expande sem perder o contexto; “Ver menos” volta ao estado anterior.

**Aceite**
- Screenshot sem “sema…” e com separação visível.
- Teste com rationale longo; o texto termina em palavra/frase completa.
- `TodayPlanTest` cobre expandir/colapsar.

**Arquivos prováveis:** `PlanWeekCard`.

**Status:** implementado em 30/11/2026.

**Implementação:**
- **Reprodução no HEAD `e4fd601`:** teste provisório `TodayRationaleReproTest` (2 testes) falhou 2/2 no HEAD — sem `McDivider`, sem overline “RESUMO DA SEMANA”, sem `testTag` no rationale e preview com `maxLines=2` + `Ellipsis` cortando no meio de palavra. O defeito não estava corrigido. Provisório removido após virar testes definitivos.
- **Truncamento (`PlanRationale.kt`, novo):** `truncatePlanRationalePreview(rationale, maxLength=120)` — texto curto volta íntegro; acima do orçamento, trunca no último fim de frase (`.`, `!`, `?`, `…`) a partir da metade do orçamento, senão na última fronteira de palavra; nunca no meio de palavra e sem acrescentar reticências no meio de token (a continuação é sinalizada pelo botão “Ver mais”). `require(maxLength > 0)`; aparas de espaço.
- **Hoje (`PlanWeekCard` em `TodayScreen.kt`):** `McDivider(testTag plan-rationale-divider)` + overline “RESUMO DA SEMANA” (`McTextStyles.overline`, `textTertiary`, `testTag plan-rationale-label`) + `Text(testTag plan-rationale)` que exibe o preview colapsado ou o texto completo expandido, sem `maxLines`/`Ellipsis` de layout (o fim de palavra/frase é garantido pela string). Toggle `plan-rationale-toggle` intacto (“Ver mais”/“Ver menos”, sem seta, `textSecondary`, 48 dp — padrão UX-HOJE-10, não mexido); `remember(plan.rationale)` preserva expandir/colapsar sem perder o contexto das linhas. Mesmo padrão no ramo vazio do card (divisor + rótulo + rationale integral). Sem mudar dados, prescrição, regras, ciência ou copy de treino.
- **Testes:** `PlanRationaleTruncateTest` (8 testes: curto íntegro, orçamento exato, fim de frase, preferência pela última frase, primeira frase minúscula sem preview minúsculo, fronteira de palavra, nunca mid-word, trim) + `TodayPlanRationaleTest` (4 testes de UI: divisória + rótulo, preview colapsado com fronteira, expandir sem perder contexto + colapsar de volta, curto sem toggle mas com separação). `TodayPlanTest` (expandir/colapsar), `TodayLinksPolicyTest`, `TodayReplanTest`, `TodayGlossaryTest`, `ReplanCopyTest`, `TodayPlanVersionAuditTest`, suites do Hoje/Coach/replan e gates de vocabulário verdes. `TodayGlossaryTest > engine upgrade…` ganhou um scroll até o corpo da sugestão (o card do plano cresceu com a divisória + rótulo; o nó existia, só estava fora do viewport).
- **Goldens:** regravados após revisão visual (só divisor + rótulo; rationale curto exibido por inteiro, sem colisão/corte; 200% termina em palavra completa): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-next-week-dark` (só o plano acima mudou). `replan-dark/light`, `today-dark/light`, `today-narrow-*`, `today-race-*`, `today-briefing-*`, `today-load-*`, `today-workout-header-*` e `today-cycle-summary-dark` intactos.
- **Pendente:** validar no aparelho (200%, TalkBack no “Ver mais/menos” e no resumo, tema claro).

---

#### UX-HOJE-12 — Métricas sem unidade e hints que quebram

**Evidência**
- Base, fadiga e balanço mostram números grandes sem unidade.
- O hint de uma coluna quebra “42” e “dias” em linhas diferentes; a terceira coluna quebra em duas linhas; a segunda fica em uma. O rodapé fica irregular.
- O usuário não sabe se os números são minutos, km, carga ou pontos.

**Requisito**
- Unidade explícita (“carga”, “UA” ou tooltip “Como calculamos”) ou label que deixe claro o que é.
- Hints curtos: “média 42 d”, “média 7 d”; sem quebrar unidade.
- Colunas com largura fixa/equilibrada; baseline comum; `maxLines` definido.
- Numerais tabulares em todos os valores.
- Se possível, usar `McMetricRow` com divisores para separar as três métricas.

**Aceite**
- Nenhum hint quebra unidade em 360 dp ou 200%.
- As três colunas têm baseline e altura de hint consistentes.
- Screenshot e teste de UI.

**Arquivos prováveis:** `WeeklyLoadCard`, `McStat`.

**Status:** implementado em 30/11/2026.

**Implementação:**
- **Reprodução no HEAD `13e3f4c`:** teste provisório `TodayLoadMetricsReproTest` (2 testes) falhou 2/2 no HEAD — métricas sem unidade (`load-metric-base-unit` inexistente) e hints longos (`média 42 d` inexistente). O defeito não estava corrigido. Provisório removido após virar teste definitivo. `tnum` **não reproduzido** (§1.1): `McTextStyles.metric`/`overline` já têm `fontFeatureSettings="tnum"`; só virou regressão.
- **Unidade (`WeeklyLoadCard` em `TodayScreen.kt` + `McStat.kt`):** cada coluna ganhou `unitBelowValue="carga"` em linha própria abaixo do valor (linha lado a lado espremia valor + unidade a 200% — verificado em golden intermediário, que desalinhava o `-7`; linha própria mantém baseline comum nas duas escalas), hints curtos `média 42\u00A0d`/`média 7\u00A0d` (espaço inquebrável U+00A0 entre número e “d”, documentado em comentário UX-HOJE-12) e `base − fadiga`, divisores `VerticalDivider` (`load-metrics-divider`, `borderSubtle`) em `Row` com `IntrinsicSize.Min` + `load-metrics`.
- **Design system (`McStat`, sem mudar default visual):** `labelMaxLines`/`hintMaxLines` (default `MAX`, com `Ellipsis`) + `unitBelowValue` (caption `textSecondary`, 1 linha); as 30+ chamadas existentes não mudam.
- **Testes:** `TodayLoadMetricsTest` (5 testes: unidade “carga” por coluna, hints curtos com NBSP + ausência dos longos, 2 divisores na linha, hints visíveis a 200%, `tnum` em metric/overline). `TodayPlanTest`/`TodayReplanTest`/`TodayLinksPolicyTest`/`TodayGlossaryTest`/`ReplanCopyTest`/`TodayPlanVersionAuditTest`, suites do Hoje/Coach/replan e vocabulário verdes.
- **Goldens:** regravados após revisão visual (só métricas: rótulos curtos, unidade em linha própria, hints de 1 linha, divisores; valores/baselines alinhados, sem colisão/corte): `today-plan-dark/light`, `today-plan-adjusted-dark`. `today-plan-adjusted-narrow-200-dark` (métricas fora do viewport), `today-next-week-dark`, `replan-*`, `today-dark/light`, `today-narrow-*`, `today-race-*`, `today-briefing-*`, `today-load-*`, `today-workout-header-*` e `today-cycle-summary-dark` intactos.
- **Pendente:** validar no aparelho (200%, TalkBack nas métricas, tema claro).

---

#### UX-HOJE-13 — Papéis de cor sobrecarregados

**Evidência**
- Lima é usada em CTA, links, label “POR QUÊ”, destaque do gráfico, borda do check-in, pill de fase e tab selecionada.
- Verde é usado em sucesso, “aumento”, zona Z2 e fase.
- Laranja é usado em “ajustado” e “balanço negativo”.
- Oliva é usado em pill de fase e no card de check-in.
- A mesma cor muda de significado várias vezes na mesma tela.

**Requisito**
- Definir uma matriz de uso:
  - **lima:** ação, seleção, progresso; nunca label decorativo ou borda de estado concluído;
  - **success green:** concluído/verificado;
  - **warning amber:** atenção/ajuste;
  - **zone colors:** apenas zonas (com label, não só cor);
  - **fase:** superfície neutra ou `accentSoft` como fundo; texto em `textPrimary`/`textSecondary`, nunca lima como texto de fase;
  - **delta de carga:** definir se é dado (data/green) ou status (success/warning), sem misturar.
- Atualizar `DESIGN_SYSTEM.md` se a regra não estiver explícita.
- Nunca depender só de cor; usar ícone, label e posição.

**Aceite**
- Revisão visual contra a matriz; nenhum uso de lima em label decorativo.
- Screenshot dark/light; teste de conteúdo semântico das zonas.
- Se a matriz mudar tokens, atualizar doc e testes de tema.

**Arquivos prováveis:** `TodayScreen`, `CycleSummary`, `CheckInCard`, `McPill`, `McTheme`.

**Status:** implementado em 30/11/2026.

**Implementação:**
- **Reprodução no HEAD `ecee73c`:** provisório `LoadBalanceColorReproTest` (TDD) falhou no HEAD (`UNRESOLVED_REFERENCE loadBalanceColor`); cinco usos decorativos de `accentText` confirmados por inspeção (POR QUÊ, pills `Prévia`/prova, ícone de corrida, `checkin-action` lima + seta — lacuna da P1-10) e TSB sempre `warning`. Os demais itens da evidência **não reproduzem** (§1.1): delta neutro (D4-C), zona com label + descrição (P0-02), links na política (P1-10), seleção em lima, statuses em success/warning. Provisório removido após virar teste definitivo.
- **Matriz (`TodayScreen.kt`, `CycleSummary.kt`):** POR QUÊ em `textSecondary` (barra lima preservada, §0.4; altura fixa é da UX-HOJE-20); pills `Prévia`/status da prova com texto `textPrimary` sobre `accentSoft`; ícone de corrida em `textSecondary`; `checkin-action` em `textSecondary` com seta; TSB via `loadBalanceColor(tsb)` puro (`warning` só se negativo, senão `textPrimary`). Sem mudar dados, prescrição, regras, ciência ou copy de treino.
- **Mantidos com justificativa:** barra lima do "Hoje" no gráfico (foco/seleção + label "Hoje", cor nunca é o único sinal — P0-04 aprovado); TSB negativo em `warning` (atenção legítima: "descanso, não força"); `CheckInCardVariant.ACCENT` fica para a UX-HOJE-16 (P2, aberta).
- **Testes:** `TodayColorRolesTest` (6 testes: `loadBalanceColor` neg/zero/pos/ausente, AA de `textPrimary` sobre `accentSoft` nas duas marcas, pill de fase como texto, `checkin-action` com seta + 48 dp, POR QUÊ como texto). Hoje/Coach/replan, `TodayLinksPolicyTest` e vocabulário verdes.
- **Goldens:** regravados após revisão visual contra a matriz (só cor de texto/ícone; sem colisão/corte): `today-dark/light`, `today-narrow-dark`, `today-next-week-dark` (Prévia), `today-workout-header-narrow-dark/light` (POR QUÊ). `replan-*`, `today-plan-*`, `today-race-*`, `today-briefing-*`, `today-load-*`, `today-cycle-summary-dark` intactos.
- **Pendente:** validar no aparelho (200%, TalkBack, tema claro).

---

#### UX-HOJE-14 — “Planejado” antes do treino real

**Evidência**
- O card começa com “Planejado: [treino] · [duração]” e só depois mostra o título do treino de hoje.
- O usuário lê o plano que foi substituído antes da instrução real.
- O bloco “POR QUÊ” repete o “Planejado”.

**Requisito**
- Título do treino real primeiro; “No lugar de [treino] · [duração]” como contexto secundário, abaixo do título ou dentro da rationale.
- Não duplicar a mesma linha em dois lugares.
- O badge “Ajustado hoje” continua, mas não substitui a hierarquia do título.

**Aceite**
- Em screenshot, o título é o primeiro texto grande do card; o planejado aparece depois.
- Teste de copy/estado ajustado.

**Arquivos prováveis:** `NextWorkoutCard`.

**Status:** implementado em 30/11/2026.

**Implementação:**
- **Reprodução no HEAD `da0c152`:** `TodayPlannedContextReproTest` (provisório, TDD) falhou 2/2 no HEAD — `planned-intent` (`Planejado: Tempo · 40 min`) acima do título e 2 nós com “Planejado:” no card (`planned-intent` + prévia do POR QUÊ com a rationale). O defeito não estava corrigido. Provisório removido após virar testes definitivos no `TodayPlanTest`.
- **Hierarquia (`NextWorkoutCard` em `TodayScreen.kt`):** o bloco `planned-intent` saiu de antes do título; o card agora mostra título (`today-workout-title`) → badge `McStatusLabel("Ajustado")` → `No lugar de [treino] · [duração]` (caption `textTertiary`, mesma tag `planned-intent`) → chip de zona → métricas. O badge continua, sem substituir o título.
- **Sem duplicação:** a prévia do POR QUÊ usa `rationalePreview` (função pura de apresentação, `internal`): quando ajustado, omite a primeira frase `Planejado: X (N min). ` da rationale e mostra o restante; rationale de uma frase só, formato desconhecido ou sem ajuste voltam íntegras. O dado não muda: rationale integral + `planComparison` continuam no sheet; domínio, prescrição, regras, ciência e copy de treino intactos.
- **Testes:** `TodayPlanTest` — `shows the real title first…` (ordem título → contexto + copy `No lugar de Tempo · 40 min` + badge/botões), `planned context appears once…` (zero “Planejado:” no card + prévia visível) e `rationale preview strips…` (4 casos da função pura). `TodayWorkoutHeaderTest` (ordem título → status → zona) segue verde sem mudança. Suites do Hoje/Coach/replan e gates de vocabulário verdes.
- **Goldens:** regravados após revisão visual (só a hierarquia do card ajustado; sem colisão/corte; 200% quebra o contexto em 2 linhas em fronteira de palavra, consistente com o padrão da tela): `today-workout-header-narrow-dark/light` e `today-workout-header-narrow-200-dark`. `replan-*`, `today-plan-*` e demais intactos.
- **Pendente:** validar no aparelho (200%, TalkBack na ordem título → “Ajustado” → contexto, tema claro).

---

#### UX-HOJE-15 — Excesso de entradas de explicação e ajuste

**Evidência**
- Explicação: “Por que esta prontidão?”, “Ver explicação”, “Por que este plano?” (e ainda “Ver caminho”, “Ver mais”).
- Ajuste: “Trocar”, “Replanejar minha semana”, “Ajustar a semana”.
- Cada entrada tem peso parecido; o usuário não sabe qual responde o quê.

**Requisito**
- Uma entrada de explicação por contexto: prontidão, treino e plano; não duplicar dentro do mesmo card.
- Um fluxo de ajuste: “Ajustar semana” para aplicar a sugestão; “Replanejar semana” para gerar novo plano, com descrição clara; “Trocar” apenas para a sessão.
- Mover explicações longas para sheet; manter um link por card.
- Se uma entrada for redundante, remover ou renomear.

**Aceite**
- Inventário de links da aba Hoje com no máximo uma entrada por contexto.
- Teste de navegação para cada sheet; nada perdido.
- Screenshot.

**Arquivos prováveis:** `TodayScreen`, `PlanWeekCard`, `ReplanCard`, `ExplanationSheet`.

**Status:** implementado em 30/11/2026.

**Implementação:**
- **Inventário da aba Hoje (uma entrada por contexto, verificado no código):** prontidão → “Por que esta prontidão?” (sheet da prontidão); treino → POR QUÊ tocável (sheet “Por que este treino?”); plano → “Por que este plano?” (sheet do plano); ciclo → “Ver caminho até a prova” (sheet do ciclo); carga → “Ver tendências” (aba Tendências); recuperação → “Ver recuperação” (aba Saúde, navegação, não explicação); “Como executar” (modo de fazer, não porquê); “Ver mais/menos” (expande, não explica). “Ver o que mudou” é condicional (só após ajuste aplicado) e responde “o que mudou”, não “por quê” — mantida com justificativa.
- **Não reproduzem (§1.1):** “Ver explicação” duplicando o POR QUÊ (removida na P0-05); “Replanejar minha semana” (virou “Replanejar semana” na P1-09); “Ajustado de …” (virou “Era …” na P1-09). Nenhuma mudança forçada nesses pontos.
- **Ajuste com descrição clara:** “Replanejar semana” (gera a avaliação; nada muda sozinho) ganhou caption `plan-replan-note` “Gera uma sugestão; aplicar é opcional.” abaixo do link; “Ajustar a semana” continua aplicando a sugestão (o card já declara “O treino de hoje não muda…”) e “Trocar” continua restrito à sessão (dialog “Trocar treino”). Sem mudar dados, prescrição, regras, ciência ou copy de treino.
- **Testes:** `TodayReplanTest > replan link states that nothing changes…` (nota + clique gera o pedido; falhou no HEAD `cb0c0b7` sem a tag) e `TodayPlanTest > opens the readiness explanation…` (navegação do sheet da prontidão a partir da própria entrada). Navegação das demais entradas já coberta (`plan-explanation-link`, `plan-changes`, `cycle-summary-open`, `today-why-open`, `today-briefing-cta`, `plan-replan`, `readiness-health-link`). Suites do Hoje/Coach/replan e vocabulário verdes.
- **Goldens:** regravados após revisão visual (só a caption nova + deslocamento do card de carga; sem colisão/corte; 200% quebra a nota em 2 linhas em fronteira): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-next-week-dark`. `replan-*`, `today-workout-header-*` e demais intactos.
- **Pendente:** validar no aparelho (nota + fluxos, 200%, TalkBack, tema claro).

---

### 2.3 P2 — polimento

#### UX-HOJE-16 — Check-in concluído com superfície accent e affordance ambígua

**Evidência**
- O card de check-in concluído usa preenchimento oliva, borda lima e link lima; é o card mais chamativo da tela para uma tarefa já feita.
- Não fica claro se o card inteiro é tocável ou só “Revisar”.

**Requisito**
- Estado concluído usa superfície padrão/inset + ícone de sucesso e tinta sutil; não usar a variante accent inteira.
- Um único alvo de toque: ou o card todo, ou só o link; não os dois sem hierarquia.
- Título “Check-in de hoje” com check; “Revisar” como ação secundária.

**Aceite:** screenshot; teste de UI de toque; contraste.

**Arquivos prováveis:** `CheckInCard`, `McCard`.

**Status:** implementado em 30/11/2026.

**Implementação:**
- **Reprodução no HEAD `c371edb`:** `TodayCheckInDoneTest` novo (4 testes) falhou 4/4 no HEAD — título `"Check-in feito hoje"`, sem `checkin-done-icon`, sem `checkin-card-done`/`pending` e sem alvo único declarado. O defeito não estava corrigido.
- **Concluído (`CheckInCard` em `TodayScreen.kt`):** variante `INSET` (superfície `surfaceInset` + `borderSubtle`, sem `accentSoft`/borda lima); título único `"Check-in de hoje"` com `Icons.Outlined.CheckCircle` (`colors.success`, 20 dp, `checkin-done-icon`, decorativo) + corpo `"Sono, fadiga, dor e estresse registrados."`; pendente mantém `ACCENT` para chamar a tarefa. Sem mudar dados, prescrição, regras, ciência ou copy de treino.
- **Affordance única:** o card não é clicável; o único alvo é `checkin-action` (`"Revisar"`/`"Fazer"`, seta + `textSecondary` + 48 dp — política P1-10 intacta). Tags `checkin-card-done`/`pending` travam o estado.
- **Testes:** `TodayCheckInDoneTest` verde (título + ícone, superfície neutra por tag, alvo único 48 dp sem click no card, pendente accent); `TodayColorRolesTest` (scroll atualizado para o título novo), `TodayLinksPolicyTest`, `TodayPlanTest`, suites Hoje/replan e vocabulário verdes.
- **Goldens:** nenhum drift — `verifyRoborazziDebug --tests TodayScreenshotTest` verde sem regravar (o card concluído fica fora do viewport dos goldens atuais; `today-dark/light`/`narrow` estáveis). `checkin-dark/light` (tela de check-in) intactos.
- **Pendente:** validar no aparelho (contraste do ícone `success` no inset, 200%, TalkBack no título + "Revisar", tema claro).

---

#### UX-HOJE-17 — Ícones da bottom bar inconsistentes

**Evidência**
- O ícone de corrida é sólido; os outros são outline.
- O ícone de Saúde parece um cartão com uma linha de pulso; a leitura não é óbvia.
- Pesos e tamanhos ópticos variam.

**Requisito**
- Material Symbols outlined, 24 dp, mesmo peso; fill só no selecionado, se necessário.
- Revisar o ícone de Saúde com teste de reconhecimento; manter label.
- Alinhamento óptico entre os cinco ícones.

**Aceite:** screenshot; revisão visual; teste de conteúdo.

**Arquivos prováveis:** `McBottomBar`, ícones de navegação.

**Status:** implementado em 30/11/2026 (não reproduzido, com regressão).

**Implementação:**
- **Reprodução no HEAD `95672ee` (§1.1):** `BottomBarIconsTest` novo (3 testes) passou 3/3 no HEAD sem nenhuma mudança de produção — o defeito **não reproduz**: os 5 destinos (`MeuCoachApp.kt:67-78`) já usam a família outlined (`WbSunny`, `DirectionsRun`, `ShowChart`, `MonitorHeart`, `AutoAwesome`), o render é único (`McBottomBar.kt`: `size(20.dp)`, mesma tinta por estado) e cada tab mantém seu label. O "sólido" da evidência é o glifo outline do corredor em 20 dp na captura comprimida, não fill misturado.
- **Decisões sem mudança forçada:** Saúde mantém `MonitorHeart` + label "Saúde" (reconhecimento via label; TalkBack por `Role.Tab` + texto, ícone decorativo); seleção segue pill lima + tinta `onAccent` ("fill só se necessário" — não necessário); render uniforme 20 dp no pill 48×30 (a grade 24 dp do `DESIGN_SYSTEM.md` §6 é grade de desenho; alinhamento óptico verificado nos goldens).
- **Testes:** `BottomBarIconsTest` verde (família outlined nos 5, labels visíveis incl. "Saúde", rotas únicas); `BottomBarScreenshotTest` e vocabulário verdes.
- **Goldens:** nenhum drift — `verifyRoborazziDebug --tests BottomBarScreenshotTest` verde sem regravar (`bottom-bar-dark/light/narrow-200-dark` revistos visualmente: peso parelho, 5 labels, pill de seleção).
- **Pendente:** validar no aparelho (reconhecimento do ícone de Saúde com o usuário 0, 200%, TalkBack, tema claro).

---

#### UX-HOJE-18 — Números sem tabular figures

**Evidência**
- Métricas, durações e deltas usam números proporcionais; a comparação vertical fica pior.
- O design system exige `fontFeatureSettings = "tnum"`.

**Requisito**
- Aplicar tabular figures em `McTextStyles.metric`, `McStat`, `WorkoutMetric`, durações e deltas.
- Verificar `letterSpacing` de display.

**Aceite:** inspeção de código/teste; screenshot.

**Arquivos prováveis:** `McTextStyles`, `McStat`, `TodayScreen`.

**Status:** implementado em 30/11/2026.

**Implementação:**
- **Reprodução no HEAD `95672ee`:** `TodayTabularFiguresTest` novo (4 testes) falhou no HEAD (`UNRESOLVED_REFERENCE PlanDurationTextStyle`, padrão da P1-13). Já tinham `tnum`: `metric/metricHero/metricSmall/overline`, `displayLarge/Medium/Small` (com `letterSpacing` negativo), `McStat` (valor `metric`), `WorkoutMetric` (`metricSmall`), deltas (`LoadDeltaTextStyle`) e valores do gráfico. Faltavam só as durações do plano em `caption`.
- **Fix (`TodayScreen.kt`, só Hoje):** `internal PlanDurationTextStyle = caption + tnum` aplicado às durações das linhas do plano (incl. "Era … · N min"), da prévia, do diálogo de troca e ao total "N dias, M min"; sem mudar o `caption` global (fora de escopo, afetaria o app todo). `titleSmall`/`bodyMedium` numéricos avulsos ficam como limite (sem comparação vertical).
- **Testes:** `TodayTabularFiguresTest` verde (durações com tnum, família metric/display travada, caption global proporcional); `TodayPlanTest`, `TodayLoadMetricsTest`, Hoje/navegação e vocabulário verdes.
- **Goldens:** 7 regravados após revisão visual (só largura de dígitos tabulares, sem colisão/corte/nova quebra, incl. 200%): `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-next-week-dark`, `today-workout-header-narrow-dark/light`. Diffs conferidos (`today-plan-dark_compare`, `today-plan-adjusted-narrow-200-dark_compare`, `today-workout-header-narrow-dark`).
- **Pendente:** validar no aparelho (alinhamento das durações, 200%, tema claro).

---

#### UX-HOJE-19 — Microcopy com jargão interno

**Evidência**
- “motor do plano”, “Ajustado de …”, “Confiança média na sugestão” e “Não sugerir hoje” exigem contexto que a tela não dá.
- “Check-in feito hoje” repete “hoje”.

**Requisito**
- “O plano foi atualizado”; “Era/Substituiu …”; “Confiança: média” com escala; “Não mostrar este ajuste hoje” com confirmação; “Check-in de hoje”.
- Manter o tom direto e pt-BR.

**Aceite:** testes de copy/vocabulário; revisão.

**Arquivos prováveis:** `ReplanCard`, `TodayScreen`, `CheckInCard`, `strings.xml`.

**Status:** implementado em 30/11/2026 (não reproduzido, com regressão).

**Implementação:**
- **Reprodução no HEAD `95672ee` (§1.1):** grep em `app/src/main` + `core` + `res` retorna zero ocorrências das 5 cópias legadas ("motor do plano", "Ajustado de …" em UI — os 4 "Ajustado de" em `McColors.kt` são comentários de hex, não copy —, "Confiança média na sugestão", "Não sugerir hoje", "Check-in feito hoje"). Cada item já havia caído em P1-07 (D6), P1-09 ou P2-16. O defeito **não reproduz**; nada forçado.
- **Trava nova:** `TodayMicrocopyTest` (2 testes, verdes no HEAD sem mudança de produção): sweep da aba Hoje com sugestão + sessão DONE ajustada + check-in feito — canônicos ("Era Intervalado · 40 min", "Ajuste · confiança média", "Check-in de hoje") presentes e jargão ("motor", "Ajustado de", "Feito · ajustado", "Não sugerir hoje", "Confiança média na sugestão", "Replanejar minha semana", "Check-in feito hoje") ausente; badge com dono sem caption órfã. Cobertura prévia mantida: `TodayGlossaryTest` (sweep motor/BUILD, "Era", sem "Ajustado hoje"), `ReplanCopyTest`, `TodayReplanTest` (sem "Não sugerir hoje"), `TodayCheckInDoneTest`.
- **Testes:** `TodayMicrocopyTest`, Hoje/replan/conteúdo e vocabulário verdes.
- **Goldens:** nenhum drift — sem mudança de produção (`TodayScreenshotTest` + `BottomBarScreenshotTest` verdes sem regravar).
- **Pendente:** validar no aparelho (leitura das cópias, 200%, TalkBack, tema claro).

---

#### UX-HOJE-20 — Barra do “POR QUÊ” com altura fixa

**Evidência**
- A barra lima ao lado do “POR QUÊ” tem altura fixa e não acompanha todas as linhas da rationale; parece terminar no meio do texto.

**Requisito**
- A barra acompanha a altura do bloco (intrínseca) ou vira um marcador menor; não deve parecer cortada.

**Aceite:** screenshot com rationale de 2 e 4 linhas.

**Arquivos prováveis:** `NextWorkoutCard`.

**Status:** implementado em 30/11/2026.

**Implementação:**
- **Reprodução no HEAD `85290ca`:** `TodayWhyBarTest` novo (2 testes) falhou 2/2 no HEAD — `Box(width 3.dp, height 42.dp)` fixa (`TodayScreen.kt`, bloco `today-why-open`) terminava no meio do texto com rationale de 2+ linhas. O defeito não estava corrigido.
- **Fix:** `Row` com `height(IntrinsicSize.Min)` + barra com `fillMaxHeight()` (identidade lima preservada, §0.4) + `testTag("today-why-bar")`; rótulo POR QUÊ em `textSecondary` intacto (P1-13). Sem mudar dados, prescrição, regras, ciência ou copy.
- **Testes:** `TodayWhyBarTest` verde (barra == altura do bloco com rationale curta de 1 linha e longa de 2+ linhas, > 42 dp); `TodayPlanTest`, `TodayWorkoutActionsTest`, Hoje/navegação/conteúdo e vocabulário verdes.
- **Goldens:** 6 regravados após revisão visual dos diffs (só a barra acompanhando o bloco, sem colisão/corte): `today-dark/light`, `today-workout-header-narrow-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`. Diffs conferidos (`today-dark_compare`, `today-plan-adjusted-narrow-200-dark_compare`).
- **Pendente:** validar no aparelho (barra em rationale de 4 linhas, 200%, TalkBack, tema claro).

---

## 3. Plano de execução

### 3.1 Fatia 1 — P0 (layout e bloqueios)

**Itens:** UX-HOJE-01 a UX-HOJE-06.

**Ordem sugerida:**
1. UX-HOJE-01 (grid do plano): bug mais visível e independente de decisões abertas.
2. UX-HOJE-02 (pill de zona): componente e header.
3. UX-HOJE-03 (delta da carga): header.
4. UX-HOJE-04 (gráfico): eixo/zero/legenda.
5. UX-HOJE-05 (ações do treino): hierarquia e estado.
6. UX-HOJE-06 (bottom bar): inset e altura.

**Gates da fatia:** `./gradlew check`, `./gradlew spotlessCheck`, `./gradlew koverVerify`; screenshots atualizados; validação manual no aparelho pelo usuário 0.

### 3.2 Fatia 2 — P1 (consistência)

**Itens:** UX-HOJE-07 a UX-HOJE-15.

Agrupar em dois blocos:
- **Decisão e confiança:** 07 (card de ajuste), 08 (versões), 09 (terminologia), 13 (cores).
- **Leitura e navegação:** 10 (links), 11 (resumo), 12 (métricas), 14 (planejado), 15 (entradas).

### 3.3 Fatia 3 — P2 (polimento)

**Itens:** UX-HOJE-16 a UX-HOJE-20.

Fechar com uma auditoria visual dark/light/200% e atualizar `DESIGN_SYSTEM.md` se houver mudança de componente/token.

---

## 4. Gates globais de aceite

- **G1:** zero colisões/sobreposições nos goldens da aba Hoje em 360 dp, narrow e 200%.
- **G2:** nenhum label crítico truncado em 200% (“Iniciar”, “Concluir”, check-in, labels da nav).
- **G3:** um CTA primário por card; no máximo duas ações visíveis no card de ajuste; card de treino com no máximo dois botões + um link.
- **G4:** gráfico com eixo/scale ou labels diretos, unidade, legenda e estado zero legível.
- **G5:** alvos ≥48 dp; texto ≥4.5:1; non-text ≥3:1.
- **G6:** paridade dark/light nos componentes alterados.
- **G7:** nenhum dado real em fixtures, goldens, logs ou screenshots.
- **G8:** `./gradlew check`, `spotlessCheck` e `koverVerify` verdes; lint sem erros.

**Nota de gate (29/11/2026):** `TodayViewModelPersistTest > blocks swapping a session into a race date` falha no `HEAD` e foi reproduzido em um worktree limpo de `3df8d3d` com `NoSuchElementException` em `WeeklyPlanGenerator.selectTaperStridesDay`; **não é regressão desta fatia**. `TutorialSystemBackTest` falhou na suíte completa, mas passou isolado (flake de ordem). Os gates da fatia P0-01 foram validados com os testes focados, `assembleDebug`, `lintDebug`, `spotlessCheck` e `verifyRoborazziDebug`.

---

## 5. Riscos e mitigação

| Risco | Mitigação |
|---|---|
| Mudar `McPill`/`McBottomBar` afeta outras telas. | Criar variante explícita; rodar a suíte de screenshots; revisar telas afetadas. |
| Mover o CTA muda o fluxo de início/conclusão. | Manter “Iniciar” primário; testar todos os estados (`PLANNED`, `DONE`, `CLOSED`); validação manual. |
| Remover v1/v2 reduz auditabilidade. | Manter versão e rule IDs em sheet “Detalhes do plano”. |
| Consolidar links esconde funcionalidade. | Inventário de entradas; teste de navegação; nada removido sem substituto. |
| Eixo do gráfico aumenta a altura. | Escala compacta/labels diretos; medir no aparelho. |
| Fonte 200% quebra layouts. | Gates G1/G2; goldens narrow-200; teste com títulos longos. |
| Golden flaky por fonte/data. | Relógio fixo, fonte embarcada, dados sintéticos; sem dados reais. |

---

## 6. Decisões abertas

1. **D1 — “Concluir treino”:** (A) só depois de iniciar; (B) “Já corri” secundária com confirmação; (C) manter as duas. **Recomendado:** A + B. **Decidido em 30/11/2026 pelo usuário 0:** **A + B** — sem “Concluir” no card; conclusão principal via Iniciar → “Encerrar treino” → diálogo, com “Já corri” terciária que abre o mesmo diálogo com confirmação; implementado em `UX-HOJE-05`.
2. **D2 — Zona:** (A) segunda linha do header; (B) perto das métricas; (C) chip compacto no header. **Recomendado:** B para leitura, com chip compacto. **Implementado em 29/11/2026:** B — chip compacto imediatamente acima das métricas.
3. **D3 — Ajuste da semana:** (A) banner no topo do card de plano; (B) card separado depois do plano; (C) banner acima do treino. **Recomendado:** A.
4. **D4 — Cor do delta de carga:** (A) semântica success/warning; (B) data green/amber; (C) neutra + seta. **Recomendado:** C, para não competir com o número. **Decidida em 29/11/2026 pelo usuário 0:** **C**; implementada em `UX-HOJE-03` com `McCompactPill` neutro e seta de direção. A cor nunca julga aumento ou queda.
5. **D5 — Versões:** (A) remover; (B) “Plano atual”; (C) sheet de detalhes. **Recomendado:** A + C. **Decidido em 30/11/2026 pelo usuário 0:** **A + C** — pills `vX`/`vX → vY` fora do scroll; versão + rule IDs/evidence IDs no sheet (“Plano atual · versão X” nos detalhes técnicos do plano; “Nova versão” + “Versão X → Y” no “O QUE MUDOU”); implementado em `UX-HOJE-08`.
6. **D6 — “Não sugerir hoje”:** (A) manter como overflow com confirmação; (B) remover; (C) renomear para “Não mostrar este ajuste hoje”. **Recomendado:** C + A. **Decidido em 30/11/2026 pelo usuário 0:** **C + A** — copy explícita de escopo (“este ajuste”, “hoje”) + supressão em overflow com confirmação; implementado em `UX-HOJE-07`.

---

## 7. O que não fazer

- Não redesenhar a marca, a paleta ou a tipografia.
- Não alterar dados, prescrição, ciência ou copy que mude o treino.
- Não adicionar dependências, features ou novas telas.
- Não esconder o “POR QUÊ” ou o rationale; mover para sheet é permitido.
- Não usar dynamic color nem hex solto em tela.
- Não commitar capturas, dados de saúde ou fixtures privadas.
- Não “consertar” teste reduzindo cobertura ou removendo assert.
- Não regravar goldens sem revisão visual e justificativa.
- Não reescrever documentos inteiros; editar com precisão.

---

## 8. Próximo passo

**UX-HOJE-01** a **UX-HOJE-20** foram implementados em 29–30/11/2026 (ver §2.1–§2.3) — **PRD completa, 20/20**; o P0 e a P1-08 validados em bancada + aparelho (usuário 0 confirmou P0-01 a P0-06 e liberou a P1-08 em 30/11/2026; 3-button nav e TalkBack com voz ficam a critério dele). Falta a validação no aparelho das fatias P1 (pêndulo do usuário 0) antes de acumular novas mudanças de layout.

- cada contexto do Hoje agora tem uma entrada de explicação, com navegação testada por sheet;
- gerar (Replanejar) × aplicar (Ajustar) × trocar (sessão) estão separados, com descrição clara;
- resta o polimento P2, começando pelo card de check-in concluído.

### 8.1 O que foi entregue em UX-HOJE-08

- Pills `vX`/`vX → vY` removidos do scroll (header do plano e card de ajuste, valendo também para o Coach que reutiliza o card).
- Auditoria no sheet: “Plano atual · versão X” nos detalhes técnicos do plano (junto a rule/evidence IDs) e “Nova versão” + “Versão X → Y” no “O QUE MUDOU”.
- Goldens `replan-dark/light`, `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-workout-header-narrow-{dark,light}` e `today-next-week-dark` regravados após revisão; suíte de screenshots rodada (só esses driftaram, pelo header mais baixo).

### 8.1 O que foi entregue em UX-HOJE-09

- Glossário aplicado: “Ajustado”/“Feito”, “Era …”, “Replanejar semana”, “Ver caminho até a prova” (desvio justificado: espelha o título do sheet “Caminho até a prova”), “O plano foi atualizado”/“Nova versão do plano”.
- “Hoje é fácil” do domínio verificado e mantido — título de prescrição, fora de escopo sem bump/ADR.
- Goldens `today-plan-dark/light`, `today-plan-adjusted-dark/narrow-200-dark`, `today-workout-header-narrow-{dark,light,200-dark}`, `today-next-week-dark` e `today-cycle-summary-dark` regravados após revisão (só copy); `replan-dark/light` intactos nesta fatia.

### 8.1 O que foi entregue em UX-HOJE-07

- Supressão (“Não mostrar este ajuste/esta sugestão hoje”) em overflow “Mais opções” (48 dp) com diálogo de confirmação e consequência explícita; sem a confirmação, nada é suprimido.
- Caption órfã de confiança removida; badge com dono (“Ajuste · …”, “Nível · …”) junto ao título, nos dois cards.
- Goldens `replan-dark/light` regravados após revisão; suíte de screenshots rodada (só o replan driftou + flake preexistente do gráfico).

Antes de acumular novas mudanças de layout, o usuário 0 confirmou P0-01 a P0-06 no aparelho em 30/11/2026 (TalkBack com voz e 3-button nav seguem opcionais).

### 8.1 O que foi entregue em UX-HOJE-06

- Altura mínima de 72 dp + `navigationBarsPadding`; folga de 12 dp até o pill de gesto.
- Divisória entre conteúdo e barra; alvos de 48 dp; labels com `maxLines=2` sem corte em 200%.
- Goldens `bottom-bar-dark/light/narrow-200-dark` regravados após revisão; suíte de screenshots rodada (só a bar driftou).

Depois de cada fatia, atualizar `docs/PROGRESS.md` e `docs/ROADMAP.md` e registrar os goldens alterados.
