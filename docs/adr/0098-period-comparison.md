# ADR 0098 — Comparação de períodos (evolução entre meses)

**Status:** Aceito e implementado em 25/12/2026 (pedido do usuário 0: comparar a evolução entre meses, com gráficos e tela própria)
**Data:** 2026-12-25
**Escopo:** `core:domain/trends` (calculadora pura), `app/ui/trends` (tela, ViewModel e formatadores), rota secundária
`trends/compare`, entrada em Tendências, testes/goldens e docs. Sem schema, sem motor, sem Coach Livre,
sem dependência nova.
**Relacionados:** ADR 0004 (motor determinístico), ADR 0023 (prescrição diária), ADR 0033 (planejado × executado),
ADR 0034 (revisão semanal), ADR 0046 (cobertura de carga), ADR 0085 (`R-MOD-01`), ADR 0097 (Coach Livre).
**Regra de produto:** `R-TRENDS-01` (`SPORTS_SCIENCE.md` §14, `STRONG` como política de produto/copy, sem regra
fisiológica nova).

---

## 1. Contexto

O usuário 0 pediu uma funcionalidade em que o atleta que começou a treinar em fevereiro consiga entender, meses
depois, o que mudou no volume, na FC e em outros sinais. A tela Tendências existente responde “como está agora?”:
ela mostra janelas móveis fixas terminando hoje (PMC 42d, volume/hábito/economia em 6/12/26 semanas, intensidade
28d, conclusão 8 semanas, prontidão 14d) e não permite escolher dois meses arbitrários (ex.: fevereiro × maio),
ver deltas lado a lado com cobertura ou comparar a FC média como resumo. Corridas agrupa por mês, mas só mostra
contagem e km. O card “Minha evolução” do Coach Livre usa as últimas 4 semanas fechadas, não uma comparação livre.

Os dados necessários já existem localmente em `ActivitySummary` (data, modalidade, esporte, duração, distância,
FC média/máxima, pace médio, cadência) e são observados por `ActivityRepository.observeActivitySummaries()`.
Não é necessário coletar dado novo, usar rede, LLM ou migrar o Room.

## 2. Decisão

Uma tela secundária **“Comparar períodos”** (`trends/compare`), aberta pelo card “Compare seus períodos” em
Tendências (barra inferior oculta nessa rota, seta de voltar própria), comparando **dois meses do calendário**
em A e B. O padrão é “Desde o início” (primeiro mês com corrida × mês atual); o preset “Mês a mês” usa mês
anterior × atual. O usuário também escolhe qualquer mês disponível em bottom sheets.

| Decisão | Escolha |
|---|---|
| **Domínio** | `PeriodComparisonCalculator` puro em `core:domain/trends` (`PeriodComparison.kt` + `PeriodComparisonCalculator.kt`): `compare()` e `summarize()` recebem `ActivitySummary`, `ComparisonPeriod`, fuso e `today`. Nada de Android, Room, Compose ou LLM. |
| **Escopo de atividades** | Apenas `Sport.RUNNING` e `Sport.TREADMILL`. Caminhadas e outras atividades ficam fora; a copy diz isso. |
| **Janela** | `ComparisonPeriod.ofMonth(YearMonth)` cobre o mês civil do dia 1 ao último dia. Um mês em andamento entra só até `today`, marcado `isPartial`; os dias decorridos (`elapsedDays`) normalizam os volumes por semana. `trailingDays()` existe para janelas móveis futuras/testes. |
| **Volume** | Corridas, dias ativos, distância total, tempo total, maior corrida e distância por semana. Distância é `null` se nenhuma corrida registrou distância > 0; tempo é `null` sem corridas; ausência nunca vira zero. |
| **FC média** | Média aritmética das FC médias das corridas que registraram FC (mesma convenção de `ActivityTrendsCalculator`), acompanhada de `n de total` corridas com FC. FC máxima não é indicador de evolução. |
| **Ritmo e economia** | Ritmo médio e metros por batimento calculados **separadamente** para rua (`OUTDOOR`) e esteira (`TREADMILL`), conforme `R-MOD-01`/ADR 0085. `efficiencyMetersPerBeat = (60.000 / paceSegPorKm) / FC média` é o proxy já existente em `PaceHeartRatePoint`. Corridas com modalidade `UNKNOWN` ficam fora de rua/esteira; o número delas aparece em nota. |
| **Amostra** | FC, ritmo e economia só exibem delta com **≥ 3 corridas contribuintes em cada lado** (piso já usado na confiança de intensidade, `R-ZONE-02`); abaixo disso, valores e cobertura aparecem, mas a diferença é omitida com “Amostra pequena”. |
| **Deltas** | `MetricDelta(a, b)` com B como período comparado: `absolute = b - a`; `percent = (b-a)/a*100` apenas quando `a > 0`; qualquer lado ausente deixa ambos `null`. Deltas são sempre neutros (seta de direção + pill `surfaceInset`/`textSecondary`), sem “melhorou/piorou”, cor de sucesso/perigo, nota ou streak. |
| **Gráficos** | 1) **Evolução mensal** (`McBarChart`): uma métrica por vez escolhida por chips (Distância, Tempo, Corridas, FC média), todos os meses do intervalo visível (até 8, terminando no mês mais recente de A/B), barras de A em lavanda e B em lima (texto de acento no tema claro), demais em cinza; meses sem dado ficam vazios; eixo de FC começa num piso legível com aviso explícito (“Eixo de FC começa em X bpm…”). 2) **Economia por mês** (`McLineChart`): séries de rua e esteira com lacunas reais (`null`), pontos visíveis, legenda, escala ampliada declarada abaixo e aviso de proxy/condições. Todo gráfico tem `contentDescription` com todos os meses/valores (ou “sem dado”). |
| **Leitura e UI** | Header editorial “EVOLUÇÃO / Comparar períodos”; seletor A/B com status (“mês fechado · N dias” / “em andamento · até dd mmm”); hero com distância de B, delta percentual neutro e valor de A; cards de volume/rotina, ritmo-FC-economia (blocos internos de rua/esteira em `surfaceInset`), evolução e economia; sheet “Como ler a comparação”; rodapé “Números descritivos, não uma nota. Sem dados, a diferença não é calculada.” A tela alterna para linhas empilhadas com `fontScale >= 1.5` e tem alvos ≥ 48 dp (chips, cards, meses). |
| **Persistência e privacidade** | Nada é persistido; a comparação é derivada a cada leitura e recomposta quando o repositório emite nova atividade. Sem schema, sem export/reset novos, sem rede e sem permissão. A rota não toca no Coach Livre nem no soak D-05/D-13. |
| **ViewModel e UI** | `PeriodComparisonViewModel` combina `observeProfile`, `observeActivitySummaries`, `today` e a seleção; só orquestra e chama o domínio. O app formata (`PeriodComparisonFormat`), escolhe métrica do gráfico localmente e desenha com componentes/tokens existentes (`McCard`, `McCompactPill`, `McBarChart`, `McLineChart`, `ComparisonChoiceChip`). |

`PeriodComparisonCalculator.RULE_ID = "R-TRENDS-01"` registra a política; o ID não aparece na superfície comum.
A calculadora não altera plano, prescrição, carga, prontidão, confiança do motor nem qualquer gate.

## 3. Por que descritiva e sem LLM

Comparar meses não é uma decisão de treino. O app não transforma diferenças em nota, meta, diagnóstico ou
prescrição. Volume, ritmo, FC e economia são fatos derivados dos dados importados; calor, sono, duração, terreno
e mistura de modalidades confundem a leitura, e a própria UI explica isso. A IA do Coach Livre não é chamada;
uma futura leitura por ferramenta read-only exigiria ADR próprio e ficaria fora desta entrega.

## 4. Alternativas consideradas

| Alternativa | Por que não |
|---|---|
| Adicionar apenas mais um filtro de período em Tendências | Tendências já agrega 8 janelas fixas e um filtro 6/12/26 semanas; um comparador A×B ali dentro ficaria escondido e misturaria significados. A rota secundária mantém a tela principal e dá espaço a seletores, gráficos e tabelas. |
| Comparar médias de FC sem contexto | FC média sobe/desce com calor, sono, duração, terreno e esforço; exibir só “FC caiu” seria um veredito falso. A tela mostra cobertura, separa modalidade e usa m/batimento apenas como proxy sob condições parecidas. |
| Misturar rua e esteira em ritmo/economia | `R-MOD-01` proíbe tratar pace de esteira como pace de rua; o comparador separa as séries e deixa `UNKNOWN` fora com nota. |
| Usar LLM para escrever a leitura | Não reproduzível, não auditável e poderia inventar causa/veredito; a leitura é determinística. |
| Persistir um relatório mensal | Duplicaria dado derivado e criaria histórico para reset/export; a derivação sob demanda é suficiente e reage a importações/exclusões. |
| Calcular tudo na UI | Violaria a regra de domínio puro; a UI só seleciona, formata e desenha. |

## 5. Consequências

- **Domínio:** novos modelos `ComparisonPeriod`, `MetricDelta`, `VolumeSummary`, `HeartRateSummary`,
  `ModalitySummary`, `PeriodSummary` e `PeriodComparison`; calculadora pura e determinística; `RULE_ID`.
  `ExplanationCatalog` ganha `R-TRENDS-01`.
- **App:** `PeriodComparisonViewModel` + `PeriodComparisonScreen` + `PeriodComparisonCards`/
  `PeriodComparisonChartCards`/`PeriodComparisonSheets`/`PeriodComparisonFormat`/`PeriodComparisonCharts`/
  `PeriodComparisonChips`; `TrendsScreen` ganha o card de entrada; `MeuCoachApp` registra a rota e oculta a
  barra inferior nela.
- **Dados:** nenhuma migração; export/reset inalterados; tudo local.
- **Limitações conhecidas:** FC/ritmo/economia continuam confundidos por calor, sono e terreno; a média simples
  de corridas não pondera duração; a distância usa o pace/FC médios por corrida (não splits); zonas/80-20 por
  período, carga por período e adesão ao plano ficam para uma evolução própria, que precisaria generalizar as
  calculadoras de janela e decodificar amostras com custo controlado.

## 6. Testes

- `PeriodComparisonCalculatorTest` (14): mês fechado, fuso na virada do mês, mês em andamento normalizado,
  janela móvel, filtro de esporte, distância/tempo ausentes, FC só com amostra, separação rua/esteira,
  `Treadmill` sem modalidade declarada, deltas A→B, ausência de um lado, percentual com base zero, validações
  e ano bissexto/virada de ano.
- `PeriodComparisonFormatTest` (9) e `PeriodComparisonScreenTest` (9): rótulos pt-BR, linhas e deltas, piso de
  3 corridas, m/batimento, modalidade desconhecida, descrições acessíveis, gráficos e descrições, estados
  loading/vazios, seleção de mês, presets, sheet de ajuda e 200%.
- `PeriodComparisonViewModelTest` (5): padrão primeiro mês × atual, vazio sem perfil/corridas, presets, seleção
  com troca de slots e mês sem corrida, reação a importação e mês único.
- `TrendsScreenTest` (+1): card de entrada abre a comparação.
- Goldens: 7 novos (`period-comparison-{dark,light,evolution-dark,volume-dark,intensity-dark,economy-dark,narrow-200-dark}`);
  6 existentes regravados por causa do novo card/scroll (`trends-{dark,light}`, `trends-{efficiency,readiness,volume}-dark`,
  `trends-weekly-review-narrow-dark`); total 204.

## 6.1 Emenda pós-revisão (25/12/2026)

Revisão independente apontou leituras enganosas para o iniciante. Decisões incorporadas, sem mudar o escopo (sem schema/motor/LLM):

- **Ordem:** A é sempre a base mais antiga e B o comparado mais recente; a seleção é reordenada no ViewModel e o picker desabilita o mês do outro slot (com rótulo), mostrando meses sem corridas.
- **Janela observável:** `PeriodSummary.exposureDays`/`startedOn` — a taxa semanal conta a partir da primeira corrida registrada quando ela cai dentro do período; com menos de 14 dias observáveis em janela parcial ou de estreia, a taxa semanal é `null` (sem extrapolação).
- **Parcial no hero:** sem percentual de total bruto quando qualquer lado é parcial — só o percentual da taxa semanal, com cobertura completa e janela confiável; abaixo disso, nenhum pill.
- **Cobertura de distância:** `runsWithDistance < runs` em qualquer lado rotula a linha ("Distância registrada em n de total…") e suprime delta de distância total/semana/maior corrida.
- **Piso no domínio:** `MIN_COMPARABLE_RUNS = 3` e flags `*Comparable` em `PeriodComparison`; gráficos omitem pontos/barras abaixo do piso (lacuna), mantendo valor e `n` nas descrições.
- **FC fora das barras:** série de pontos/linha com eixo truncado declarado; barras desde zero ficam para medidas de razão (distância/tempo/corridas).
- **Janela dos gráficos:** até 24 meses terminando no mês mais recente; acima disso, o mês A fora da janela é nomeado na copy em vez de prometido em destaque.
- **Cores:** lavanda/lima ficam só com períodos A/B; a economia usa azul (rua) e ciano (esteira), ambos sólidos — o tracejado foi descartado porque pontos isolados pelo piso não renderizam nesse estilo.
- **Resumo:** card determinístico no topo com no máximo três frases factuais, só de métricas comparáveis, sem veredito.
- **Preset duplicado:** com dois meses de calendário, "Mês a mês" fica desabilitado (selecionaria o mesmo par que "Desde o início").

## 7. Referências

- `docs/PRODUCT.md` (Tendências — comparação de períodos)
- `docs/DESIGN_SYSTEM.md` §8.2/§10/§11 (revisão 2.19)
- `docs/SPORTS_SCIENCE.md` §14 (`R-TRENDS-01`), §14 `R-MOD-01`/`R-ZONE-02`
- `docs/DECISIONS.md`, `docs/ROADMAP.md` (P1-07), `docs/PROGRESS.md`, `docs/TESTING.md`
- ADR 0033, ADR 0034, ADR 0085
