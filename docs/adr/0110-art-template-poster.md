# ADR 0110 — Modelo Pôster (`ArtTemplate.POSTER`) na Arte

**Status:** **Aceito e implementado em 28/12/2026 pelo usuário 0** — decisões de
produto congeladas; implementação concluída (D1–D6); validação visual/em aparelho
pendente.
**Data:** 2026-12-28
**Responsável:** usuário 0 (decisões de produto) e implementação
**Escopo:** novo modelo aditivo de arte/story `ArtTemplate.POSTER` ("Pôster"): preset de
estilo editável, layout/tipografia, rota bare, rodapé com logo + `deviceName` real,
contraste e paridade com a foto viva. Sem campo novo em `ArtRecipe`/`ArtLayout`, sem
mudança de codec (v5), schema Room, motor, ciência, rede ou dependência nova.
**Emenda explícita:** [ADR 0058](0058-art-png-route.md) §2.2/§2.4/§2.5,
[ADR 0060](0060-art-png-9x16-layout.md) §2.2, [ADR 0061](0061-art-photo-studio.md)
§2.4/§2.5/§2.6 e [ADR 0075](0075-art-no-gps-stacked-and-scrim.md) §2.2/§2.4
(linhas "Emendado pelo ADR 0110" nos cabeçalhos).
**Relacionado:** ADR 0062 (traçados), ADR 0040/`StoryPosterRenderer` (pôster automático
4:5 do Story V3, artefato distinto), ADR 0108/0109 (foto viva e lixeira), referência
visual `~/Pictures/Screenshots/screenshot-2026-12-28_22-22-05-zen.png`,
`docs/DESIGN_SYSTEM.md`, `docs/PRODUCT.md`.

---

## 1. Contexto

O Story Studio já oferece a Arte PNG/JPG com os modelos `TOP` (Topo), `CENTER`
(Centro), `BOTTOM` (Base) e `STACK` (Empilhado), nos formatos 4:5, 1:1 e 9:16,
transparente ou com foto (ADRs 0058/0060/0061/0075). O pôster automático 4:5 do Story
V3 (`StoryPosterRenderer`, ADR 0040) é outro artefato, gerado junto do vídeo e sem
personalização — não é este modelo.

O usuário 0 trouxe uma referência visual (captura de 28/12/2026) de um cartão 9:16 com
**foto full-bleed, sem scrim**: rótulos em caixa alta e espaçados, número de distância
gigante com unidade, tempo e pace em duas colunas, rota em coral sem casca escura nem
marcadores, e rodapé com logo + nome do dispositivo com ícone de relógio. O produto
deve oferecer essa composição como um **modelo aditivo**, sem copiar marca, ativos nem
nomenclatura de KALA/Garmin, sem trocar a paleta fechada de 8 swatches nem as 6
famílias de fonte (ADR 0058) e sem inventar dados quando o dispositivo não existir.

A captura usa "PACE"/"TEMPO" em inglês e branding/relógio de terceiros; no MeuCoach os
rótulos continuam os do domínio em pt-BR (`RITMO MÉDIO`/`TEMPO TOTAL`/`DISTÂNCIA`), a
marca é `logo_mc` tingida pela cor do texto e o dispositivo é o `deviceName` real
importado da atividade.

---

## 2. Decisão

### 2.1 Enum, persistência e escopo aditivo

- Novo valor aditivo no enum `ArtTemplate`, **na ordem** `TOP, CENTER, BOTTOM, STACK,
  POSTER`; o default continua `TOP` (`ArtLayout()` e fallback do codec).
- `ArtLayout`/`ArtRecipe` **não ganham campos novos**. O template continua persistido
  pelo nome (`"POSTER"`) no `ArtRecipeCodec` **v5** existente; valor desconhecido
  continua caindo em `TOP`, receitas antigas ficam intactas e não há bump de versão.
- `StoryPlan` ganha o campo opcional `deviceName: String? = null` (default `null`);
  é propagado de `ImportedActivity.deviceName` com `trim()`, e ausente/em branco vira
  `null`. Nunca inventar valor, placeholder ou "MeuCoach" quando faltar.
- O modelo é de **layout/estilo da Arte**; não altera vídeo, capa, pôster automático
  4:5 (`StoryPosterRenderer`/`StoryRouteSurface.POSTER`), motor ou dados de treino.

### 2.2 Preset de estilo editável ao selecionar Pôster

Selecionar o modelo **Pôster** na UI aplica um preset de estilo **editável**:

- `textColor = WHITE` (`#F4F6F7`, swatch `text/primary` dark);
- `routeColor = CORAL` (`#FF6B5E`, swatch `data/coral`; aproximação da cor rubi da
  referência, dentro da paleta fechada de 8 swatches do ADR 0058 — sem swatch novo);
- `font = GEIST`;
- `scrim = OFF`.

O preset muda **somente** esses campos + `layout.template = POSTER`. Fundo/foto,
formato, extras, escala de texto, offsets e traçado são preservados. O import de foto
já liga `PHOTO` como hoje; **sem foto o Pôster continua transparente** (não força
fundo opaco nem foto). Depois de aplicar, o usuário pode trocar cor de texto, cor de
rota, fonte, traçado e scrim livremente; a UI não trava o preset.

### 2.3 Geometria e composição

Unidades em **design px** de canvas 1080 de largura; **9:16 é o formato primário**
(1080×1920). Fatores de composição do modelo: **1,00 / 0,88 / 0,64** para 9:16 / 4:5 /
1:1; na implementação (`ArtLayoutEngine.posterTemplate`) eles multiplicam todos os
valores do modelo no formato (tipografia, gaps, rota e rodapé). A escala de texto
80–130% multiplica adicionalmente só textos e gaps internos das métricas/extras; não
escala logo, dispositivo, rota nem ícone.

- **Safe area:** a mesma dos ADRs 0060/0061 — 9:16 Foto: topo 250, base 340, laterais
  88; demais formatos: topo 88, base 150, laterais 88.
- **Margem lateral de conteúdo:** `POSTER_SIDE_MARGIN` 24 dentro da safe area → 88 + 24
  = **112**; largura útil **856** (1080 − 2×112).
- **Rótulo DISTÂNCIA:** `POSTER_LABEL_SIZE` 46 px, caixa alta, `POSTER_LABEL_WEIGHT`
  600, `POSTER_LABEL_TRACKING_EM` **+0,10 em**, na cor do texto **cheia**
  (`POSTER_LABEL_ALPHA = 255`; sem o alpha 178 dos modelos legados), centralizado.
- **Número da distância:** `POSTER_DISTANCE_SIZE` 240 px, `POSTER_DISTANCE_WEIGHT` 900,
  `POSTER_DISTANCE_TRACKING_EM` **−0,01 em**, **auto-fit** na largura útil (reservando
  unidade + gap); unidade `km` `POSTER_UNIT_SIZE` 88 px peso `POSTER_UNIT_WEIGHT` 700
  na mesma baseline, `POSTER_UNIT_GAP` 28 px; grupo número+unidade centralizado.
  Distância ausente segue a regra do domínio (`—`, nunca `0`).
- **Linha tempo/pace:** dois rótulos do domínio — `TEMPO TOTAL` e `RITMO MÉDIO` —
  com os mesmos 46 px / peso 600 / tracking +0,10 em / cor cheia, cada um centralizado
  sobre o seu valor; valores `POSTER_VALUE_SIZE` 92 px, peso `POSTER_VALUE_WEIGHT` 700,
  tabulares (`tnum`), em duas colunas: **TEMPO à esquerda** e **RITMO à direita**,
  largura máxima **404** por coluna (metade de 856 − gap 48) e `POSTER_COLUMN_GAP`
  mínimo **48**, com auto-fit. Nenhum rótulo novo em inglês é criado.
- **Extras opcionais:** linha centralizada, `POSTER_EXTRAS_SIZE` 30 px, peso
  `POSTER_EXTRAS_WEIGHT` 500; até 2 extras (regra do `ArtRecipe`), omitida quando
  vazia/indisponível.
- **Rota:** área quadrada com teto `POSTER_ROUTE_MAX_SIDE` **400 px** no 9:16
  (**352** em 4:5, **256** em 1:1, pelo fator do formato), `ROUTE_INSET` 24,
  centralizada na faixa livre entre o bloco de métricas/extras e o rodapé.
- **Rodapé (âncora em `safe.bottom`):** logo MeuCoach (`logo_mc`, bitmap tingido pela
  cor do texto; largura pelo aspecto **3,834** — 533×139) com altura
  `POSTER_BRAND_HEIGHT` **90 px** no 9:16 multiplicada pelo fator do formato
  (90 / 79,2 / 57,6). Sem bitmap de logo disponível, o fallback é o wordmark
  **`MEUCOACH`** centralizado, `POSTER_BRAND_WORDMARK_SIZE` 72 px × fator e
  `POSTER_BRAND_WORDMARK_WEIGHT` 800, dentro do mesmo slot de 90 px. Abaixo (gap
  vertical `POSTER_DEVICE_GAP` 32 px × fator), linha de dispositivo
  `POSTER_DEVICE_TEXT_SIZE` **30 px** peso `POSTER_DEVICE_TEXT_WEIGHT` **500** com
  ícone de relógio genérico **Material Symbols `watch`** (Apache 2.0) de
  `POSTER_DEVICE_ICON_SIZE` **28 px** × fator e gap `POSTER_DEVICE_ICON_GAP`
  **20 px** × fator. Sem `deviceName` válido, a linha some e fica só o logo (slot até
  `safe.bottom`). Logo + linha formam o bloco móvel **`BRAND`** (`ArtBrandLayout.device`
  / `ArtDeviceLayout`): o offset da marca move os dois juntos; a marca continua não
  removível (ADRs 0061/0075).
- **Escala de texto 80–130%** (passos de 5%) multiplica os textos e gaps internos dos
  blocos de métricas/extras (em conjunto com o fator do formato). **Logo, linha de
  dispositivo, rota e ícone não escalam com a escala de texto** (mantém ADR 0061; o
  dispositivo é explicitamente excluído da escala e segue apenas o fator do formato).
- **Responsividade:** o layout precisa caber sem sobreposição nem clipping nos 3
  formatos (9:16/4:5/1:1) × 80/100/130%, nos dois fundos (transparente e foto), com e
  sem extras, com e sem rota e com e sem dispositivo. Offsets seguem a regra de clamp
  box-aware existente.

### 2.4 Tipografia e renderização compartilhada

- `ArtTextLayout` ganhou `weight: Int?` (null preserva o caminho legado de
  `bold`/`typeface`) e `letterSpacingEm: Float`; `ArtCardLayout` ganhou
  `labelAlpha` (178 nos modelos legados, `POSTER_LABEL_ALPHA = 255` no Pôster) e
  `ArtLayoutText`/`ArtBrandLayout` carregam `deviceName`/`device` (`ArtDeviceLayout`).
  Medição (`ArtLayoutEngine`) e desenho (`drawArtText` e
  `PhotoStoryFrameRenderer.preparedText`) usam o mesmo `artTextPaint` — peso/tracking,
  alinhamento e `tnum` — para prévia, export estático e foto viva não divergirem.
- `artTextPaint` é específico da arte: com `weight == null` delega ao
  `storyTextPaint` existente; com peso explícito monta o `Typeface` no peso pedido
  (`Typeface.create(typeface, weight, false)`) e aplica `letterSpacing`. O
  `storyTextPaint` compartilhado com vídeo e pôster automático **não foi alterado**
  (comportamento default intacto).
- No Pôster os rótulos são desenhados com a cor do texto **cheia**; a constante
  `LABEL_ALPHA = 178` de `StoryArtRenderer`/`PhotoStoryFrameRenderer` **não se aplica**
  ao `POSTER` (os modelos legados mantêm o alpha atual).
- Respeitar a disponibilidade de pesos das 6 famílias (ADR 0058 §2.5; sem negrito
  sintético onde já proibido). O preset usa `GEIST`; fontes display de peso único
  continuam selecionáveis e o auto-fit/layout não pode quebrar.

### 2.5 Rota bare, ícone sem casca e contraste

- No `POSTER`, o traçado é **bare**, derivado do template: **sem casca escura, sem
  glow neon e sem marcadores** de início/fim, linha na cor `routeColor` com largura
  mínima `POSTER_ROUTE_LINE_WIDTH` **12 px** (resolvida em `StoryRouteSurface.POSTER`,
  com piso de 12 px para qualquer traço), `Cap = ROUND`, `Join = ROUND` e o
  `PathEffect` do traçado escolhido quando houver. O `routeStroke` continua o da
  receita (não é sobrescrito pelo preset).
- Sem GPS (`route.points.size < 2`), o fallback é o ícone de corrida
  `directions_run` (Material Symbols, Apache 2.0) na cor do traçado, centralizado na
  área da rota, com tamanho `POSTER_ICON_RATIO` 0,68 do lado da rota limitado a
  `POSTER_ICON_MAX_SIZE` 220 px, **sem casing** (o fallback dos modelos legados mantém
  o casing).
- `ArtContrast.warning`, `photoWarning` e `routeWarning` ganharam
  `bareRoute: Boolean = false` (default legado). No Pôster (`bareRoute = true`), a cor
  da rota é comparada diretamente com os extremos claro/escuro já usados no
  transparente (`DARK_CHECKER_WORST`/`LIGHT_CHECKER_WORST`), e não com o composto da
  casca 70%. O texto segue o fundo efetivo: `scrim=OFF` compara com os extremos
  claro/escuro; `scrim=ON` mantém a comparação sobre o scrim composto (ADR 0061/0075).
  O aviso é **consultivo** (nunca bloqueia export/share; limiares 4,5:1 texto e 3:1
  rota); os modelos legados mantêm a checagem por casca.

### 2.6 Dispositivo (`deviceName`) e privacidade

- `StoryPlan.deviceName` é derivado de `ImportedActivity.deviceName` (já persistido em
  `activities`), com `trim()`; `null`/em branco → `null` (`deviceNameOrNull` também
  normaliza na borda do renderer/factory). Propagação em
  `StoryPlanCalculator.calculate`, `calculateWithoutRoute`, `StoryPlanInvariants` e
  `ArtLayoutTextFactory`, incluindo o caminho de invariantes usado pela foto viva. Não
  há campo novo em `ArtRecipe`/`ArtLayout` nem migração.
- O renderer usa o valor apenas para desenhar a linha de dispositivo no Pôster; nunca
  inventa nome, não usa logo/marca de terceiros e não usa o `deviceName` em prompt,
  Coach Livre, nuvem ou export JSON (a redação/denylist existentes continuam válidas:
  `deviceName` é dado local de exibição visual). O usuário só o torna público se
  compartilhar a imagem exportada.

### 2.7 UI, codec e paridade

- A UI continua listando `ArtTemplate.entries`; o 5º chip recebe o rótulo **"Pôster"**
  (`templateLabel`, test tag `art-template-poster`), 48 dp/200%/TalkBack e descrição
  da prévia atualizada. `ArtPhotoController.selectTemplate` aplica o preset do §2.2
  atomicamente (`GEIST`/`WHITE`/`CORAL`/`scrim OFF`) quando `template == POSTER` e os
  demais modelos só trocam `layout.template` (sem reverter estilo). `ArtStudioContent`
  passa `bareRoute = template == POSTER` ao `ArtContrast`.
- `ArtRecipeCodec` **permanece v5**; `"POSTER"` já faz round-trip por nome e um valor
  desconhecido continua caindo em `TOP`. Não há alteração em `ArtRecipeStore`,
  `ArtPhotoCodec`, `ArtExportKey`/cache ou schema Room.
- `PhotoStoryFrameRenderer` (foto viva, sempre 9:16) mantém **paridade com a arte
  estática** quando a receita for `POSTER`: `ArtLayoutTextFactory` leva `deviceName`,
  o frame prepara/dispara `ArtDeviceLayout` (watch + nome), usa `artTextPaint` para
  peso/tracking, aplica `layout.labelAlpha` (255 no Pôster) e desenha rota bare (sem
  casca/glow/marcadores). Pin do corredor e HUD `KM · tempo` continuam **como antes**;
  no caminho legado nada muda. `ArtLayoutTextFactory`/`ArtLayoutText` e o layout
  carregam o `deviceName` e o layout do rodapé para que prévia, clamp, export e foto
  viva compartilhem a mesma fonte de coordenadas.

---

## 3. Alternativas rejeitadas

| Alternativa | Motivo |
|---|---|
| Copiar KALA/Garmin (logo, wordmark, dispositivo fixo ou "PACE") | Marcas/ativos de terceiros e dados inventados; o produto usa `logo_mc` e rótulos do domínio. |
| Criar swatch rubi ou trocar a paleta | A paleta é fechada em 8 swatches (ADR 0058); CORAL (`#FF6B5E`) é a aproximação aprovada. |
| Novo codec/versão ou campo no `ArtRecipe`/`ArtLayout` | O template já persiste por nome no v5; campo novo quebraria receitas/downgrade sem ganho. |
| Guardar `deviceName` na receita | A receita é estilo global; o dispositivo pertence à atividade/plano e deve seguir o `StoryPlan`. |
| Preset fixo e não editável (ou trocar de modelo e perder foto/offsets) | O usuário pode querer outra cor/fonte/scrim depois; fundo/foto, formato, extras, escala e offsets são escolhas independentes. |
| Forçar modo Foto ao escolher Pôster | Sem foto o modelo continua transparente; o import de foto é que liga `PHOTO` (ADR 0061). |
| Reutilizar o `StoryPosterRenderer` 4:5 automático | Artefato distinto, opaco, 4:5 e sem personalização; compartilhar constantes fixas criaria drift. |
| Renderizador separado só para o Pôster | Duplicaria medidas/prévia/clamp/foto viva; o layout medido único (ADR 0061) evita divergência. |
| Manter casca escura e marcadores na rota do Pôster | A referência e a decisão pedem traço bare; o contraste passa a ser verificado contra os extremos. |
| Aplicar `LABEL_ALPHA = 178` aos rótulos do Pôster | A referência usa rótulos cheios; alpha reduzido reduz legibilidade sobre foto. |
| Escalar logo, dispositivo, rota e ícone com a escala 80–130% | Mantém ADR 0061: marca/rota não escalam; o dispositivo acompanha o bloco de marca. |
| Inventar dispositivo ("Relógio", "MeuCoach") quando ausente | Dado ausente é omitido; a linha some e fica apenas o logo. |
| Escolher Pôster já com scrim ON | O preset aprovado é `OFF` (foto direta); o usuário pode religar o scrim depois. |

---

## 4. Consequências

### Boas

- Novo visual 9:16 alinhado à referência sem sair da paleta/fontes nem copiar marcas.
- Aditivo ao enum/codec v5: receitas existentes, Topo/Centro/Base/Empilhado, vídeo e
  pôster automático ficam intactos; reversível por downgrade (valor desconhecido → TOP).
- Sem schema/migração/rede/dependência: `deviceName` já existe na atividade e é
  apenas desenhado localmente; `watch` é um path Material Symbols (Apache 2.0).
- Compartilhar o layout medido mantém prévia, export PNG/JPG, clamp e foto viva em
  paridade, com contraste consultivo adequado à rota sem casca.

### Ruins / riscos

- **Tipografia:** peso/tracking novos atravessam `ArtTextLayout`, medição, desenho e
  `PhotoStoryFrameRenderer`; `storyTextPaint` compartilhado permaneceu intacto
  (`artTextPaint` isolou o Pôster). Coberto nas 6 fontes (pesos disponíveis, `tnum`,
  acentos) nos testes de tipografia/layout/renderer.
- **Densidade:** 1:1 com 64% dos componentes, 80–130% e colunas de até 404 exige
  auto-fit e testes de não sobreposição/clipping; é o caso mais apertado.
- **Sem casca:** rota coral e rótulos brancos podem sumir sobre foto clara/colorida;
  o aviso é consultivo por decisão. A validação visual no aparelho continua necessária.
- **Logo/rodapé:** largura depende do aspecto 3,834 do `logo_mc`; o fallback de
  wordmark `MEUCOACH` (72 px/800) e a ausência de bitmap são cobertos. A linha de
  dispositivo depende do `deviceName` real (arquivos GPX/FIT/TCX podem não trazê-lo).
- **Privacidade:** o nome do dispositivo aparece na imagem compartilhada (escolha
  explícita do usuário); export JSON/Coach/nuvem continuam sem ele.
- **Goldens:** 3 goldens novos (`art-photo-9x16-poster`, `art-photo-9x16-poster-nodevice`,
  `art-png-4x5-poster`) e 1 regravado (`art-studio-tab-stack-dark` pelo pill “Pôster”);
  demais goldens de arte/foto viva byte-idênticos no recorte verificado.

---

## 5. Implementação e critérios de aceite

**Status:** D1–D6 concluídas em 28/12/2026; validação visual/em aparelho pendente.

1. **D1 — Domínio (concluída):** `ArtTemplate.POSTER` na ordem definida (default
   `TOP`); `StoryPlan.deviceName`/`StoryPlanInvariants.deviceName` opcionais
   propagados/trimados em `calculate`, `calculateWithoutRoute` e invariantes
   (`deviceNameOrNull`); codec v5 round-trip/desconhecido→`TOP`; sem schema.
2. **D2 — Layout/tipografia (concluída):** constantes `POSTER_*` em `ArtLayoutSpec`
   (fatores 1,00/0,88/0,64, margem lateral 24, tipografia 46/600/+0,10 em e
   240/900/−0,01 em, unidade 88/700/gap 28, valor 92/700, gap de coluna 48, extras
   30/500, rota 400/12, ícone 0,68/máx. 220, logo 90, wordmark 72/800, device 28/gap
   20/30/500 + gap logo–device 32, `POSTER_LABEL_ALPHA=255`); `ArtTextLayout` com
   `weight: Int?`/`letterSpacingEm`; `ArtCardLayout.labelAlpha`;
   `ArtBrandLayout.device`/`ArtDeviceLayout`; `ArtLayoutText.deviceName`;
   `PosterArtLayout.kt`/`ArtLayoutEngine.posterTemplate` (layout do Pôster extraído
   para `PosterArtLayout.kt` para passar no detekt; `PreparedFrame` sem parâmetro
   `device` extra, pixels/comportamento idênticos) mede/posiciona os blocos (safe area, margem 112,
   auto-fit, colunas, extras, rota 400/352/256, rodapé logo/wordmark + dispositivo,
   bloco `BRAND` móvel) sem sobreposição nos 3 formatos × 80/100/130%.
3. **D3 — Renderer/contraste (concluída):** `StoryArtRenderer`/`StoryArtDraw` desenham
   o Pôster (rótulos com `labelAlpha` 255, rota bare sem casca/glow/marcadores de
   12 px, ícone sem casca, rodapé/logo/dispositivo com `watch`); `artTextPaint` novo
   preserva o default de `storyTextPaint`; `ArtContrast.warning`/`photoWarning`/
   `routeWarning(..., bareRoute)` comparam a rota bare com os extremos
   `DARK_CHECKER_WORST`/`LIGHT_CHECKER_WORST`.
4. **D4 — Foto viva (concluída):** `PhotoStoryFrameRenderer` acompanha device, peso/
   tracking, `labelAlpha` e rota bare no Pôster, mantendo pin do corredor e HUD
   `KM · tempo` como antes; caminho legado intacto.
5. **D5 — UI (concluída):** chip/rótulo "Pôster" (tag `art-template-poster`), preset
   editável aplicado atomicamente em `ArtPhotoController.selectTemplate`
   (`GEIST`/`WHITE`/`CORAL`/`scrim OFF`, preservando fundo/foto, formato, extras,
   escala, offsets e traçado), `bareRoute` no aviso de contraste, acessibilidade e
   prévia; os demais modelos só trocam o template.
6. **D6 — Testes/goldens/docs (concluída):** testes de domínio/layout/renderer/
   contraste/foto viva/UI; goldens Pôster e regressões; `TESTING.md` e `PROGRESS.md`
   atualizados após a implementação.

**Verificação executada em 28/12/2026 (pelo lead, após refatoração final):**

- `:core:domain:test` focado (`ArtLayoutTest`, `ArtLayoutSpecTest`, `ArtRecipeTest`,
  `StoryPlanCalculatorTest`) verde.
- `:app:testDebugUnitTest` focado em 9 classes de story (131 testes) verde;
  `ArtStudioContentTest` + `ActivityDetailViewModelArtPhotoTest` verdes.
- `verifyRoborazziDebug` de `ArtPngScreenshotTest` + `StoryStudioScreenshotTest` +
  `PhotoStoryScreenshotTest` verde (40 testes): **3 goldens novos**
  (`art-photo-9x16-poster.png`, `art-photo-9x16-poster-nodevice.png`,
  `art-png-4x5-poster.png`) e **1 regravado** (`art-studio-tab-stack-dark.png`, único
  diff = novo pill “Pôster” ao lado de Empilhado); demais goldens de arte/foto viva
  byte-idênticos.
- Refatoração final para passar no detekt: layout do Pôster extraído para
  `PosterArtLayout.kt` e `PreparedFrame` sem parâmetro `device` extra; comportamento e
  pixels idênticos (focados/Roborazzi acima verdes após a refatoração).
- `:app:assembleDebug` verde; `:core:domain:check` verde (Kover/detekt/FIT **90,91%
  590/649**).
- `:app:detekt` sem achados nos arquivos da fatia; a tarefa ainda falha por 3 achados
  de código concorrente/pré-existente fora da fatia (`PeriodComparisonFormat.kt`
  `LongParameterList`, `TrendsPresentation.kt` `CyclomaticComplexMethod`,
  `WeeklyReviewAssembler.kt` `LongParameterList`), não tocados.
- `spotlessCheck` verde nos arquivos da fatia (inclusive `PosterArtLayout.kt`); a
  verificação global `spotlessKotlinCheck` ainda acusa apenas `TrendsViewModelTest.kt`
  (WIP concorrente não tocado).
- Total real do working tree pelo `tools/check_docs.py` (`count_tests`) =
  **5.670 `@Test`** (inclui mudanças concorrentes no working tree fora desta fatia).
- **Não executados nesta rodada:** `check` completo, `verifyRoborazziDebug` completo
  (todos os goldens do app), `koverVerify` do app e validação visual/em aparelho com o
  usuário 0 — pendências (concorrência/memória/WIP externo).

**Critérios de aceite (cobertos no escopo focado; itens completos pendentes):**

- Domínio: ordem/default do enum; round-trip `"POSTER"` no codec v5; valor desconhecido
  cai em `TOP`; `deviceName` com trim, `null`/blank → omitido; receitas v1–v5 intactas.
- Layout: sem sobreposição/clipping em 9:16/4:5/1:1 × 80/100/130%, transparente e
  foto, com/sem extras, com/sem rota e com/sem dispositivo; offsets/clamp preservados;
  logo/dispositivo/rota/ícone não escalam com a escala de texto; `BRAND` move
  logo+linha juntos; rota encolhe na faixa livre quando extras+dispositivo apertam
  (1:1/130%).
- Renderer: rótulo DISTÂNCIA/TEMPO TOTAL/RITMO MÉDIO em 46 px/600/tracking +0,10 em
  sem alpha 178; número 240 px/900/−0,01 em auto-fit + unidade 88 px/700 baseline
  comum/gap 28; valores 92 px/700 tabulares em 2 colunas (máx. 404, gap mín. 48, caso
  longo ex. `11:45:02` limitado à coluna); rota bare sem casca/glow/marcadores e
  ícone sem casca; fallback sem GPS exporta; PNG/JPG corretos; tela transparente e
  foto sem scrim.
- Rodapé: logo `logo_mc` 90×fator px, aspecto 3,834, tingido pela cor do texto;
  fallback wordmark `MEUCOACH` 72×fator/800; linha de dispositivo 30×fator/500 com
  `watch` 28×fator e gap 20×fator; sem dispositivo, só logo; presença na prévia, no
  PNG/JPG e na foto viva; `StoryPlan` sem dispositivo omite a linha; nunca inventa.
- Contraste: rota sem casca comparada aos extremos claro/escuro (checkerboard);
  texto por modo de scrim; aviso consultivo nunca bloqueia; modelos legados mantêm
  casca 70%.
- UI: 5 modelos com "Pôster"; aplica o preset uma vez e permite editar depois;
  sem foto continua transparente; 48 dp/200%/TalkBack; test tag do chip; prévia
  descreve o layout Pôster.
- Regressões: Topo/Centro/Base/Empilhado, vídeo, capa, pôster automático 4:5 e foto
  viva sem mudança visual; sem dados reais no diff; `watch` com atribuição Apache 2.0
  junto das licenças existentes.
- Pendentes desta rodada: `check` completo, `verifyRoborazziDebug` completo (todos os
  goldens do app), `koverVerify` do app e validação no aparelho com o usuário 0
  (visual em foto real, transparente e 9:16).

---

## 6. Referências

- Referência visual: `~/Pictures/Screenshots/screenshot-2026-12-28_22-22-05-zen.png`
  (captura do usuário 0; não versionar dados/imagem no repo).
- `docs/adr/0058-art-png-route.md`, `0060-art-png-9x16-layout.md`,
  `0061-art-photo-studio.md`, `0062-story-route-strokes.md`,
  `0075-art-no-gps-stacked-and-scrim.md`, `0040-story-v3-recipe-and-map.md`.
- `docs/DESIGN_SYSTEM.md` §4.1; `docs/PRODUCT.md`; `docs/DECISIONS.md`; `docs/ROADMAP.md`.
- Código relacionado: `core/domain/story/ArtLayout.kt`, `ArtRecipe.kt`,
  `StoryPlan.kt`, `StoryPlanCalculator.kt`, `StoryStrokeWidths.kt`;
  `app/story/ArtRecipeCodec.kt`, `ArtLayoutEngine.kt`, `ArtLayoutTextFactory.kt`,
  `StoryArtRenderer.kt`, `StoryArtDraw.kt`, `PhotoStoryFrameRenderer.kt`,
  `ArtContrast.kt`; `app/ui/activitydetail/ArtStudioContent.kt`,
  `ArtStudioSections.kt`, `ArtPhotoController.kt`.
- Material Symbols `directions_run` e `watch` (Apache 2.0); `logo_mc` em
  `core/designsystem/src/main/res/drawable-nodpi/logo_mc.png` (533×139).

---

## 7. Desvios, notas de implementação e divergências (28/12/2026)

- **Rótulos da referência (desvio mantido):** a captura mostra "TEMPO" e "PACE"; o
  produto mantém os rótulos do domínio em pt-BR `TEMPO TOTAL` e `RITMO MÉDIO`
  (`StoryMetrics.kt`), usados também pelos modelos legados; nenhum texto em inglês foi
  criado.
- **Aproximação de cor:** a referência usa um vermelho rubi; o preset usa `CORAL`
  (`#FF6B5E`, token `data/coral`) dentro da paleta fechada de 8 swatches (ADR 0058),
  sem token novo. O usuário pode trocar a cor da rota depois.
- **Fallback do logo:** sem bitmap de `logo_mc`, o Pôster desenha o wordmark
  `MEUCOACH` centralizado em 72 px × fator / peso 800 dentro do mesmo slot de 90 px ×
  fator (não há imagem nova nem marca de terceiros); com bitmap, usa o logo tingido
  pela cor do texto.
- **Foto viva:** o Pôster tem paridade de tipografia (peso/tracking), `labelAlpha`
  255, rodapé/dispositivo e rota bare no `PhotoStoryFrameRenderer`; o pin do corredor
  e o HUD `KM · tempo` durante a animação seguem exatamente como antes.
- **Dimensão:** os fatores de formato (1,00/0,88/0,64) multiplicam tipografia, gaps,
  rota e rodapé; a escala de texto 80–130% multiplica apenas textos/gaps das métricas
  e extras. `POSTER_ROUTE_LINE_WIDTH=12` é piso da linha bare; neon não desenha glow
  no Pôster e `FINE` não fica abaixo de 12 px.
- **Contraste bare:** a verificação da rota sem casca usa os extremos claro/escuro do
  checkerboard (`DARK_CHECKER_WORST`/`LIGHT_CHECKER_WORST`), não preto/branco puros;
  continua consultiva e default `bareRoute=false` preserva os modelos legados.
- **Ícone `watch`:** path Material Symbols (Apache 2.0) adicionado em
  `StoryArtDraw.kt`; `directions_run` e `watch` são desenhados como path, sem recurso
  novo nem dependência.
- **`DECISIONS.md`:** o índice não tinha linhas para os ADRs 0100–0109 na árvore
  atual; esta revisão mantém apenas a linha do ADR 0110, sem inventar histórico.
- **Verificação limitada:** os focados de domínio/app, `ArtStudioContentTest` +
  `ActivityDetailViewModelArtPhotoTest`, o recorte Roborazzi de arte/foto viva,
  `:app:assembleDebug` e `:core:domain:check` foram verdes; `:app:detekt` e
  `spotlessCheck` ficam limpos nos arquivos da fatia (achados residuais são de WIP
  concorrente/pré-existente fora da fatia: `PeriodComparisonFormat.kt`,
  `TrendsPresentation.kt`, `WeeklyReviewAssembler.kt` e `TrendsViewModelTest.kt`, não
  tocados); `check` completo, `verifyRoborazziDebug` completo, `koverVerify` do app e a
  validação visual/em aparelho seguem pendentes (não declarados verdes).
