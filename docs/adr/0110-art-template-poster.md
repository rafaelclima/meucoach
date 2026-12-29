# ADR 0110 — Modelo Pôster (`ArtTemplate.POSTER`) na Arte

**Status:** **Aceito para implementação em 28/12/2026 pelo usuário 0** — decisões de
produto congeladas; implementação pendente.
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
1:1 (aplicados aos componentes dimensionais do modelo, como rota e logo; os tamanhos
tipográficos abaixo são os valores-base e o auto-fit garante a largura útil nos três
formatos).

- **Safe area:** a mesma dos ADRs 0060/0061 — 9:16 Foto: topo 250, base 340, laterais
  88; demais formatos: topo 88, base 150, laterais 88.
- **Margem lateral de conteúdo:** 88 + 24 = **112**; largura útil **856**
  (1080 − 2×112).
- **Rótulo DISTÂNCIA:** 46 px, caixa alta, peso 600, tracking **+0,10 em**, na cor do
  texto **cheia** (sem o alpha 178 dos modelos legados), centralizado.
- **Número da distância:** 240 px, peso 900, tracking **−0,01 em**, **auto-fit** na
  largura útil (reservando unidade + gap); unidade `km` 88 px peso 700 na mesma
  baseline, gap 28 px; grupo número+unidade centralizado. Distância ausente segue a
  regra do domínio (`—`, nunca `0`).
- **Linha tempo/pace:** dois rótulos do domínio — `TEMPO TOTAL` e `RITMO MÉDIO` —
  com os mesmos 46 px / peso 600 / tracking +0,10 em / cor cheia, cada um centralizado
  sobre o seu valor; valores 92 px, peso 700, tabulares (`tnum`), em duas colunas:
  **TEMPO à esquerda** e **RITMO à direita**, largura máxima **404** por coluna e gap
  mínimo **48**, com auto-fit. Nenhum rótulo novo em inglês é criado.
- **Extras opcionais:** linha centralizada, 30 px, peso 500; até 2 extras (regra do
  `ArtRecipe`), omitida quando vazia/indisponível.
- **Rota:** área quadrada com teto **400 px** no 9:16 (**352** em 4:5, **256** em 1:1),
  `ROUTE_INSET` 24, centralizada na faixa livre entre o bloco de métricas/extras e o
  rodapé.
- **Rodapé (âncora em `safe.bottom`):** logo MeuCoach (`logo_mc`, bitmap tingido pela
  cor do texto; largura pelo aspecto **3,834** — 533×139) com altura **90 px** no 9:16
  multiplicada pelo fator do formato (90 / 79,2 / 57,6); abaixo, linha de dispositivo
  **30 px peso 500** com ícone de relógio genérico **Material Symbols `watch`**
  (Apache 2.0) de **28 px** e gap **20 px**. Sem `deviceName` válido, a linha some e
  fica só o logo. Logo + linha formam o bloco móvel **`BRAND`**: o offset da marca
  move os dois juntos; a marca continua não removível (ADRs 0061/0075).
- **Escala de texto 80–130%** (passos de 5%) multiplica os textos e gaps internos dos
  blocos de métricas/extras. **Logo, linha de dispositivo, rota e ícone não escalam**
  (mantém ADR 0061; o dispositivo é explicitamente excluído da escala).
- **Responsividade:** o layout precisa caber sem sobreposição nem clipping nos 3
  formatos (9:16/4:5/1:1) × 80/100/130%, nos dois fundos (transparente e foto), com e
  sem extras, com e sem rota e com e sem dispositivo. Offsets seguem a regra de clamp
  box-aware existente.

### 2.4 Tipografia e renderização compartilhada

- `ArtTextLayout` hoje só carrega `bold: Boolean`; passa a carregar **peso** (ex.:
  500/600/700/900) e **tracking** (em; 0 por default) — ou equivalente que preserve o
  contrato legado. Medição (`ArtLayoutEngine`) e desenho (`drawArtText` e
  `PhotoStoryFrameRenderer.preparedText`) precisam aplicar **a mesma configuração**
  (tamanho, peso, tracking, alinhamento, `tnum`), para prévia, export estático e foto
  viva não divergirem.
- `storyTextPaint` é compartilhado com vídeo e pôster automático; a extensão para
  peso/tracking **não pode mudar o comportamento default** desses caminhos (chamadas
  existentes com `bold`/sem tracking seguem idênticas).
- No Pôster os rótulos são desenhados com a cor do texto **cheia**; a constante
  `LABEL_ALPHA = 178` de `StoryArtRenderer`/`PhotoStoryFrameRenderer` **não se aplica**
  ao `POSTER` (os modelos legados mantêm o alpha atual).
- Respeitar a disponibilidade de pesos das 6 famílias (ADR 0058 §2.5; sem negrito
  sintético onde já proibido). O preset usa `GEIST`; fontes display de peso único
  continuam selecionáveis e o auto-fit/layout não pode quebrar.

### 2.5 Rota bare, ícone sem casca e contraste

- No `POSTER`, o traçado é **bare**, derivado do template: **sem casca escura e sem
  marcadores** de início/fim, linha na cor `routeColor` com largura derivada do traço
  escolhido (**~12–14 px**; `FINE` mantém a espessura fina da tabela do domínio),
  `Cap = ROUND`, `Join = ROUND` e o `PathEffect` do traçado escolhido quando houver.
  O `routeStroke` continua o da receita (não é sobrescrito pelo preset).
- Sem GPS (`route.points.size < 2`), o fallback é o ícone de corrida
  `directions_run` (Material Symbols, Apache 2.0) na cor do traçado, centralizado na
  área da rota, **sem casing** (o fallback dos modelos legados mantém o casing).
- `ArtContrast` ganha a verificação de **rota sem casca**: para o Pôster, a cor da
  rota é comparada diretamente com os extremos claro/escuro (preto/branco), e não com
  o composto da casca 70%. O texto segue o fundo efetivo: `scrim=OFF` compara com os
  extremos claro/escuro; `scrim=ON` mantém a comparação sobre o scrim composto
  (ADR 0061/0075). O aviso é **consultivo** (nunca bloqueia export/share); os modelos
  legados mantêm a checagem por casca.

### 2.6 Dispositivo (`deviceName`) e privacidade

- `StoryPlan.deviceName` é derivado de `ImportedActivity.deviceName` (já persistido em
  `activities`), com `trim()`; `null`/em branco → `null`. Propagação em
  `StoryPlanCalculator.calculate`, `calculateWithoutRoute` e no caminho de invariantes
  usado pela foto viva. Não há campo novo em `ArtRecipe`/`ArtLayout` nem migração.
- O renderer usa o valor apenas para desenhar a linha de dispositivo no Pôster; nunca
  inventa nome, não usa logo/marca de terceiros e não usa o `deviceName` em prompt,
  Coach Livre, nuvem ou export JSON (a redação/denylist existentes continuam válidas:
  `deviceName` é dado local de exibição visual). O usuário só o torna público se
  compartilhar a imagem exportada.

### 2.7 UI, codec e paridade

- A UI continua listando `ArtTemplate.entries`; o 5º chip recebe o rótulo **"Pôster"**
  (`templateLabel`, test tag `art-template-poster`), 48 dp/200%/TalkBack e descrição
  da prévia atualizada. Selecionar o chip aplica o preset do §2.2 de forma editável;
  os demais modelos não mudam de comportamento nem de preset.
- `ArtRecipeCodec` **permanece v5**; `"POSTER"` já faz round-trip por nome e um valor
  desconhecido continua caindo em `TOP`. Não há alteração em `ArtRecipeStore`,
  `ArtPhotoCodec`, `ArtExportKey`/cache ou schema Room.
- `PhotoStoryFrameRenderer` (foto viva) deve manter **paridade com a arte estática**
  quando a receita for `POSTER`: mesma tipografia (peso/tracking), rótulos sem alpha
  178, rodapé/dispositivo e rota bare/ícone sem casca; no caminho legado nada muda.
  `ArtLayoutTextFactory`/`ArtLayoutText` e o layout precisam carregar o `deviceName`
  (e o layout do rodapé) para que prévia, clamp, export e foto viva compartilhem a
  mesma fonte de coordenadas.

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
  `PhotoStoryFrameRenderer`; `storyTextPaint` é compartilhado e não pode regredir
  vídeo/pôster. Testar as 6 fontes (pesos disponíveis, `tnum`, acentos).
- **Densidade:** 1:1 com 64% dos componentes, 80–130% e colunas de até 404 exige
  auto-fit e testes de não sobreposição/clipping; pode ser o caso mais apertado.
- **Sem casca:** rota coral e rótulos brancos podem sumir sobre foto clara/colorida;
  o aviso é consultivo por decisão. A validação visual no aparelho é necessária.
- **Logo/rodapé:** largura depende do aspecto 3,834 do `logo_mc`; fallback de wordmark
  e ausência de bitmap precisam ser cobertos. A linha de dispositivo depende do
  `deviceName` real (arquivos GPX/FIT/TCX podem não trazê-lo).
- **Privacidade:** o nome do dispositivo aparece na imagem compartilhada (escolha
  explícita do usuário); export JSON/Coach/nuvem continuam sem ele.
- **Goldens:** novos casos Pôster (3 formatos × 80/100/130%, transparente/foto, com/sem
  dispositivo, sem GPS, extras) e regressão de vídeo/pôster/foto viva.

---

## 5. Implementação e critérios de aceite

Fatias sugeridas (todas **pendentes** nesta decisão docs-only):

1. **D1 — Domínio:** `ArtTemplate.POSTER` na ordem definida; `StoryPlan.deviceName`
   opcional propagado/trimado em `calculate`, `calculateWithoutRoute` e invariantes;
   codec v5 round-trip/desconhecido→TOP; sem schema.
2. **D2 — Layout/tipografia:** constantes do Pôster em `ArtLayoutSpec`; `ArtTextLayout`
   com peso/tracking; `ArtLayoutEngine` mede e posiciona os blocos do Pôster (safe area,
   margem 112, auto-fit, colunas, extras, rota 400/352/256, rodapé logo+dispositivo,
   bloco BRAND móvel); sem sobreposição nos 3 formatos × 80/100/130%.
3. **D3 — Renderer/contraste:** `StoryArtRenderer` desenha Pôster (rótulos sem alpha
   178, rota bare sem casca/marcadores, ícone sem casca, rodapé/logo/dispositivo);
   `ArtContrast` com rota sem casca contra extremos; `storyTextPaint` default intacto.
4. **D4 — Foto viva:** `PhotoStoryFrameRenderer` com paridade (tipografia, rodapé/
   dispositivo, rota bare) no Pôster; caminho legado intacto.
5. **D5 — UI:** chip/rótulo "Pôster", preset editável ao selecionar
   (WHITE/CORAL/GEIST/scrim OFF, preservando fundo/foto, formato, extras, escala,
   offsets e traçado), acessibilidade e prévia.
6. **D6 — Testes/goldens/docs:** goldens Pôster e regressões; atualizar `TESTING.md` e
   `PROGRESS.md` **somente após a implementação** (contagens de `@Test`/goldens não
   são inventadas nesta fatia documental).

**Critérios de aceite a verificar na implementação:**

- `assembleDebug`, `check`, `spotlessCheck`, `koverVerify`, lint/detekt verdes.
- Domínio: ordem/default do enum; round-trip `"POSTER"` no codec v5; valor desconhecido
  cai em `TOP`; `deviceName` com trim, `null`/blank → omitido; receitas v1–v5 intactas.
- Layout: sem sobreposição/clipping em 9:16/4:5/1:1 × 80/100/130%, transparente e
  foto, com/sem extras, com/sem rota e com/sem dispositivo; offsets/clamp preservados;
  logo/dispositivo/rota/ícone não escalam; `BRAND` move logo+linha juntos.
- Renderer: rótulo DISTÂNCIA/TEMPO TOTAL/RITMO MÉDIO em 46 px/600/tracking +0,10 em
  sem alpha 178; número 240 px/900/−0,01 em auto-fit + unidade 88 px/700 baseline
  comum/gap 28; valores 92 px/700 tabulares em 2 colunas (máx. 404, gap mín. 48);
  rota bare sem casca/marcadores e ícone sem casca; fallback sem GPS exporta; PNG/JPG
  corretos.
- Rodapé: logo `logo_mc` 90×fator px, aspecto 3,834, tingido pela cor do texto; linha
  de dispositivo 30 px/500 com `watch` 28 px e gap 20; sem dispositivo, só logo;
  presença na prévia, no PNG/JPG e na foto viva.
- Contraste: rota sem casca comparada aos extremos claro/escuro; texto por modo de
  scrim; aviso consultivo nunca bloqueia.
- UI: 5 modelos com "Pôster"; aplica o preset uma vez e permite editar depois;
  sem foto continua transparente; 48 dp/200%/TalkBack; test tag do chip.
- Regressões: Topo/Centro/Base/Empilhado, vídeo, capa, pôster automático 4:5 e foto
  viva sem mudança visual; sem dados reais no diff; `watch` com atribuição Apache 2.0
  junto das licenças existentes.
- Validação no aparelho com o usuário 0 (visual em foto real, transparente e 9:16).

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

## 7. Divergências observadas no repositório na redação (28/12/2026)

- **Implementação parcial já presente no working tree:** `ArtTemplate.POSTER` já foi
  adicionado em `ArtLayout.kt` e `StoryPlan.deviceName` + propagação/trim já existem em
  `StoryPlan.kt`/`StoryPlanCalculator.kt` com testes. Ainda **não** existem o branch do
  Pôster em `ArtLayoutEngine`, `StoryArtRenderer`/`ArtDraw`, `PhotoStoryFrameRenderer`,
  as constantes do Pôster em `ArtLayoutSpec`, `templateLabel`/preset na UI nem a
  checagem de rota bare em `ArtContrast` (os `when` exaustivos de template precisam ser
  atualizados na implementação).
- **Rótulos da referência:** a captura mostra "TEMPO" e "PACE"; o repositório já define
  no domínio `TEMPO TOTAL` e `RITMO MÉDIO` (`StoryMetrics.kt`), usados também nos
  modelos legados. Este ADR mantém os rótulos do domínio; não cria os textos em inglês.
- **`PhotoStoryFrameRenderer`:** hoje fixa o formato em `PORTRAIT_9_16`, usa
  `LABEL_ALPHA = 178` e `preparedText` só com `bold`; a paridade do Pôster exige levar
  peso/tracking e o rodapé/dispositivo ao caminho da foto viva, sem alterar o legado.
- **`DECISIONS.md`:** o índice não tinha linhas para os ADRs 0100–0109 na árvore
  atual; esta revisão adiciona apenas a linha do ADR 0110, sem inventar histórico.
- **`watch`:** ainda não existe path/asset do ícone `watch` no repositório; a
  implementação deve adicioná-lo com o mesmo cuidado de licença Apache 2.0 já usado
  para `directions_run`.
