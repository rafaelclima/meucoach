# ADR 0075 — Arte sem GPS, modelo empilhado e scrim opcional

**Status:** Aceito e implementado em 01/12/2026 — decisão do usuário 0; validação no aparelho pendente. A composição empilhada foi compactada e a marca passou a ser móvel após revisão do usuário 0. **Emendado pelo [ADR 0110](0110-art-template-poster.md)** em 28/12/2026: novo template `POSTER` reutiliza o fallback de ícone sem GPS (ícone sem casca) e o scrim opcional (preset `OFF`), com rota bare e rodapé de dispositivo; `STACK` e demais regras seguem intactos.
**Data:** 2026-12-01
**Responsável:** usuário 0 (decisão de produto) e implementação
**Documentos de origem:** [`ADR 0058`](0058-art-png-route.md), [`ADR 0060`](0060-art-png-9x16-layout.md), [`ADR 0061`](0061-art-photo-studio.md), [`PRD_ARTE_PNG_ROTA.md`](../archive/PRD_ARTE_PNG_ROTA.md), [`PRD_ARTE_FOTO_EDITOR.md`](../archive/PRD_ARTE_FOTO_EDITOR.md), `docs/DESIGN_SYSTEM.md`

---

## 1. Contexto

O ADR 0058 fechou a arte como card transparente **da rota**; o ADR 0060
adicionou o 9:16; o ADR 0061 adicionou foto, templates TOP/CENTER/BOTTOM e
scrim 58%. A arte hoje exige pelo menos 2 pontos de GPS (`StoryArtRenderer`
retorna `null`) e o Studio desabilita os CTAs sem rota.

Duas referências do Strava mostraram o que falta:

1. Uma atividade **sem GPS** continua gerando um card com distância, ritmo e
   tempo; no lugar da rota aparece um ícone de corrida.
2. O card é um **bloco compacto de métricas empilhadas e centralizadas**,
   com a marca logo após a rota, pensado para ser usado como figurinha sobre uma
   foto. As métricas ficam **sem scrim**, diretamente sobre a foto.

O usuário 0 pediu os dois comportamentos e, além disso, um terceiro modelo
além de Topo/Centro/Base: métricas empilhadas com a marca no fim, podendo
usar fundo transparente. Pediu também a opção de deixar as métricas do modo
Foto sem os retângulos escuros (sem scrim).

O vídeo, a capa e o pôster continuam sendo artefatos de rota: mapa, timeline
e splits não fazem sentido sem GPS. A mudança é restrita à arte.

---

## 2. Decisão

### 2.1 Plano resumido sem GPS

- `StoryPlanCalculator.calculateWithoutRoute(activity)` cria um
  `StoryPlan` **resumido**: rota vazia, sem splits, sem timeline, sem
  veredito, sem mapa; apenas os campos de resumo (`distanceKm`,
  `durationTotalSec`, `averagePace`, FC, elevação, calorias, cadência).
- Esse plano só alimenta a arte. O vídeo/capa/pôster continuam usando
  `calculate()` e continuam `null` sem rota.
- O `StoryStudioUiState` ganha `artPlan` separado de `plan`. Quando existe
  rota, `artPlan == plan`; quando não existe, `artPlan` é o resumo.
- A arte passa a usar `artPlan` na prévia, no clamp, nos extras e no export.
  O vídeo continua usando `plan`.

### 2.2 Fallback de ícone

- `StoryArtRenderer` não retorna mais `null` só por falta de rota. Se
  `route.points.size < 2`, desenha um **ícone de corrida** no lugar da rota.
- O ícone é o `directions_run` do Material Symbols (Apache 2.0), o mesmo
  vocabulário visual que o app já usa. É desenhado como `Path` na cor do
  traçado (`recipe.routeColor`), centralizado na área da rota, com lado
  máximo de 240 design px (55% da área da rota, o menor dos dois).
- Quando há rota, o desenho atual (casca + traçado + marcadores) não muda.
- A arte sem GPS é renderizável e exportável; a UI mostra uma legenda
  educativa ("Sem rota GPS: a arte usa o ícone de corrida no lugar do
  traçado"). Sem distância/tempo válidos (`distanceM <= 0`), o plano
  resumido é `null` e a arte continua indisponível.

### 2.3 Modelo `STACK` (Empilhado)

- Novo valor `ArtTemplate.STACK` persistido pelo nome, aditivo aos três
  atuais. Receita antiga desconhecida continua caindo em `TOP` no codec.
- Composição compacta, como um bloco único:
  - distância (rótulo + número + unidade), ritmo médio (rótulo + valor) e
    tempo total (rótulo + valor) empilhados e centralizados;
  - extras (até 2) em uma linha centralizada abaixo do tempo;
  - rota (ou ícone sem GPS) imediatamente abaixo das métricas, com lado
    máximo de **360** design px; o ícone ocupa ~72% desse lado (máx. 240);
  - marca centralizada **logo após a rota**, com gap fixo de 20; o grupo
    inteiro fica no topo da safe area e não se espalha até a base.
- Tamanhos comuns do modelo: rótulo 22, valor 56, distância 72, unidade 32
  (design px), com gaps internos de 6/12 e 20 entre texto, rota e marca. A
  escala de texto 80–130% continua multiplicando os textos e gaps internos;
  a marca, a rota e o ícone não escalam.
- O modelo funciona nos três formatos, nos dois fundos (transparente/foto),
  com e sem extras. A safe area e a regra de não sobreposição do ADR 0061
  continuam sendo o gate.
- A marca é o logo bitmap atual (tintado), ou o wordmark textual quando o
  bitmap não estiver disponível. Não há rodapé de tagline.

### 2.4 Scrim opcional no modo Foto

- Novo `ArtScrimMode { ON, OFF }` no `ArtRecipe`, default `ON`.
- `ON` mantém o scrim 58% do ADR 0061. `OFF` não desenha retângulos atrás
  das métricas: texto e rota ficam diretamente sobre a foto, como na
  referência. O JPG continua sendo o formato do modo Foto.
- `OFF` é uma escolha de estilo persistida (codec v5, migração v3/v4 → ON, offset de marca 0).
  No modo Transparente o valor é ignorado (já não existe scrim) e o export
  normaliza a chave para `ON`, para não invalidar PNGs idênticos.
- O aviso de contraste acompanha: `ON` usa a comparação contra o scrim
  composto; `OFF` usa a comparação contra os extremos claro/escuro
  (a mesma do transparente). O aviso é consultivo, nunca bloqueia.
- A UI mostra o controle apenas em Foto: "Com scrim" | "Sem scrim", com
  legenda curta e 48 dp/TalkBack.

### 2.5 Marca móvel, nunca removível

- `ArtBlock.BRAND` entra na lista de blocos e `ArtLayout.brandOffset` é um
  offset como os outros; o controle acessível mostra “Logo” e usa os mesmos
  passos de 2% e clamp box-aware.
- O usuário pode mover a marca em qualquer modelo, inclusive no `STACK`.
  Não existe controle de remoção; a marca continua obrigatória no card.
- O template calcula a posição base da marca; o offset é aplicado depois e
  não reflui a rota nem os textos (liberdade de editor, como os outros
  blocos).
- O codec v5 persiste o offset da marca; receitas v1–v4 recebem `0,0`.

---

## 3. Alternativas rejeitadas

| Alternativa | Motivo |
|---|---|
| Liberar vídeo/capa/pôster sem GPS | O mapa, a timeline e os splits não existem; quebraria a promessa do vídeo e os gates atuais. |
| Ícone genérico de troféu/raio | O produto é de corrida; o ícone de corrida comunica a modalidade e dialoga com o resto do app. |
| Cobrir a ausência de rota com um placeholder textual | Menos legível em story e não é o que a referência faz. |
| Fazer o `STACK` só no transparente | O modelo é de layout, não de fundo; deve funcionar também com foto e scrim. |
| Trocar TOP pelo STACK | Perde o layout editorial atual e os goldens do ADR 0060; a mudança é aditiva. |
| Scrim obrigatório no Foto | Não atende à referência; a legibilidade fica protegida pelo aviso e pela escolha explícita. |
| Scrim off como padrão | O scrim resolve o caso “céu claro”; o default seguro continua ON. |
| PNG flattened no modo Foto sem scrim | Continua JPG q92; alpha não se aplica à foto full-bleed. |
| Mover a marca do STACK para o topo | A referência e o pedido do usuário 0 colocam a marca no fim; o modelo é a exceção explícita. |

---

## 4. Consequências

### Boas

- Atividade de esteira/indoor deixa de ser um beco sem saída na arte.
- O `STACK` aproxima o card do formato de figurinha do Strava sem remover
  os modelos atuais.
- O scrim opcional dá o visual “texto direto na foto” com uma escolha
  consciente; o default continua seguro.
- O vídeo e o pôster permanecem intocados e route-gated.

### Ruins / riscos

- **Renderização sem rota:** novos goldens e testes de pixel do ícone;
  o fallback não pode vazar para vídeo/pôster.
- **STACK em 1:1/130%:** é o caso mais apertado; o gate de não
  sobreposição/clipping e o tamanho mínimo da rota precisam passar.
- **Scrim off:** texto claro sobre foto clara pode falhar; o aviso é a
  única proteção. A validação no aparelho é necessária.
- **Codec v5:** receitas v1–v4 recebem `scrim`/offset de marca defaults; um downgrade cai em
  `ArtRecipe()` (regra já existente).
- **Mais UI:** o Studio cresce; 200% e 360 dp continuam gates.

---

## 5. Implementação e aceite

Ordem:

1. **D1** — domínio: `ArtTemplate.STACK`, `ArtScrimMode`, `ArtRecipe.scrim`,
   constantes do STACK e `StoryPlanCalculator.calculateWithoutRoute` + testes.
2. **D2** — codec v5 + store + migração + testes.
3. **D3** — `ArtLayoutEngine`: `CENTER`, bloco compacto e marca móvel, `stackTemplate`,
   `scrim` + testes de não sobreposição em 3 formatos/80-100-130%.
4. **D4** — `StoryArtRenderer`: ícone sem rota, `CENTER`, scrim off + testes
   de alpha/ícone.
5. **D5** — `ArtPngExporter`/VM/`ArtStudioContent`: `artPlan`, CTAs sem GPS,
   modelo Empilhado, controle de scrim, copy e a11y + testes.
6. **D6** — goldens novos e atualizados, docs/DoD.

Aceite:

- `assembleDebug`, `check`, `spotlessCheck`, `koverVerify`, lint/detekt
  verdes.
- `verifyRoborazziDebug --tests "*Art*"` e `"*StoryStudio*"` verdes:
  transparentes/TOP atuais intactos + STACK 4:5/9:16 + sem GPS + foto sem
  scrim.
- Sem rota: arte renderiza e exporta; vídeo/capa/pôster continuam
  desabilitados com a copy atual.
- STACK: bloco compacto (métricas, rota/ícone e marca próximos);
  marca centralizada e móvel, mas nunca removível; sem
  sobreposição/clipping nos 3 formatos e 80/100/130%; rota/ícone dentro da
  safe area.
- Scrim OFF: nenhum retângulo de scrim no JPG; aviso de contraste; toggle
  persistido; modo Transparente ignora e mantém alpha.
- 360 dp/200%, TalkBack, 48 dp; nenhum dado real no diff.

## 6. Referências

- `app/src/main/kotlin/com/meucoach/app/story/ArtLayoutEngine.kt`
- `app/src/main/kotlin/com/meucoach/app/story/StoryArtRenderer.kt`
- `app/src/main/kotlin/com/meucoach/app/story/ArtPngExporter.kt`
- `app/src/main/kotlin/com/meucoach/app/ui/activitydetail/ArtStudioContent.kt`
- `core/domain/src/main/kotlin/com/meucoach/core/domain/story/StoryPlanCalculator.kt`
- Material Symbols `directions_run` (Apache 2.0)
