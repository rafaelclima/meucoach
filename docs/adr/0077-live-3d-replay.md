# ADR 0077 — Replay 3D ao vivo no Story Studio

**Status:** aceito e implementado em 04/12/2026
**Substitui parcialmente:** o limite de câmera estática do ADR 0019 §4 para o modo `CHASE`
**Relacionado:** ADR 0015 (mapa), ADR 0018 (export em background), ADR 0040 (receita), ADR 0062 (traços)

---

## 1. Contexto

O story atual usa snapshots do MapLibre com pitch fixo (30/42/35°) e uma câmera
2D que dá zoom/pan sobre um bitmap. A rota é desenhada com os pixels exatos do
snapshot, então o alinhamento nunca sai das ruas — mas o ponto de vista não
muda, não há parallax de prédios e a troca de ângulo só existe em cortes
escondidos nos cards.

Replays como o da captura de referência entregam:

- câmera de perseguição contínua, com o rumo da rota;
- prédios com volume (fill-extrusion);
- zoom e pitch acompanhando o corredor;
- um vídeo que o usuário reconhece como “o meu trajeto”, não um mapa estático.

O `MapSnapshotter` renderiza **uma** imagem por câmera e não é um pipeline de
vídeo. Para obter movimento contínuo de verdade, o mapa precisa ser desenhado
por frame. O MapLibre Android já expõe `MapView` em **texture mode**, cuja
`TextureView` pode ser lida com `getBitmap` depois de cada frame apresentado.
O S24 Ultra confirmou a captura e a mudança de câmera (probe de 04/12/2026).

---

## 2. Decisão

### 2.1 Receita

`StoryRecipe` ganhou `camera: StoryCameraMode`:

- `AERIAL` — caminho atual, offline, Worker, três keyframes;
- `CHASE` — novo replay 3D ao vivo.

O codec sobe para v3; v1/v2 decodificam como `AERIAL`, então defaults salvos e
jobs antigos continuam idênticos. O seletor de câmera fica no card “VÍDEO” do
Studio, com “Aérea” e “Perseguição 3D”.

### 2.2 Renderer ao vivo

O modo `CHASE` roda em uma `StoryReplayActivity` em primeiro plano:

1. carrega o plano de forma determinística pelo `StoryPlanLoader` (mesmo do
   Worker), a receita e a paleta;
2. carrega o estilo autoral (`StoryMapStyleLoader`, cache em disco v2);
3. hospeda um `MapView` em texture mode, 9:16, com prédios extrudados;
4. para cada frame, aplica uma `CameraPosition` calculada por
   `StoryChaseCamera`, espera o MapLibre apresentar o frame e lê a `TextureView`;
5. projeta a rota com `MapView.projection` (mesma câmera do frame) e entrega
   bitmap + pixels + progresso geográfico de cada vértice ao
   `StoryReplayExporter`;
6. o exporter compõe a rota, o HUD e os cards com o **mesmo**
   `StoryFrameRenderer`/`StoryRoutePainter` do story aéreo, codifica H.264 pelo
   pipeline de Surface já existente e publica vídeo, capa e pôster.

O produtor (Main/MapView) e o consumidor (thread do encoder/MediaCodec) se
comunicam por um canal de capacidade 1. Um aparelho lento exporta mais devagar,
mas o MP4 mantém 30 fps e timestamps exatos: nunca duplica nem inverte frames.

A rota projetada carrega o progresso geográfico de cada vértice (fração da
distância total). O trecho percorrido e o avatar usam esse progresso, não a
fração do comprimento da `Path` em pixels: numa câmera inclinada a base da tela
estica e o horizonte comprime o mesmo metro de rua, então `PathMeasure` faria o
avatar atrasar ou adiantar do corredor. O Douglas–Peucker preserva o progresso
dos vértices mantidos, e o caminho aéreo sem progresso continua no
`PathMeasure`.

Antes de virar `Path`, a rota é testada contra o quadrilátero de
`Projection.visibleRegion`. Vértices atrás da câmera ou além do horizonte são
descartados e a rota vira vários contornos: sem essa quebra, dois vértices
escondidos ligados pelos visíveis pintam uma linha atravessando o frame, fora
das ruas. Se o progresso do corredor cair num trecho escondido, o avatar não é
desenhado naquele frame; os pontos de início/fim também ficam fora do chase,
onde podiam aparecer soltos.

### 2.3 Câmera

`StoryChaseCamera` é pura e determinística:

- overview no início e no fechamento (mesmo enquadramento do story aéreo);
- corpo em pitch de 50°, zoom 15,8, bearing do rumo médio da rota (corda de
  50 m + janela temporal de 0,45 s) e alvo ligeiramente à frente do corredor
  (150 m);
- entrada de 2,4 s e saída de 2,0 s (mais lentas que o story aéreo), então o
  voo não corta nem "mergulha" rápido;
- cards dão um push-in discreto de 0,03 de zoom e 0,8° de pitch.
- A duração do replay tem piso próprio: 45 s em corridas normais e 60 s a
  partir de 10 km; 15/30 s ficam desabilitados no Studio e receitas antigas
  são elevadas ao piso. Sem isso, um percurso de 5 km em 15 s pana o mapa a
  uma velocidade que o olho lê como estranha.

A câmera usa distância geodésica e bearing por corda (35 m) para não tremer com
GPS ruidoso. Não há decisão de treino nesse cálculo.

### 2.4 Mapa

O estilo autoral mantém `building-3d` com extrusão grafite e remove sprites,
ícones e patterns que, sem o sprite carregado, aparecem como o placeholder
magenta/verde do MapLibre. O snapshot aéreo também ganha os prédios; a rota
continua desenhada com os pixels nativos do snapshot.

O cache de estilo foi versionado (`STYLE_VERSION = 2`) porque o documento
mudou; caches v1 são ignorados.

### 2.5 Limites de produto

- O replay 3D exige a tela visível: o MapView precisa de uma janela e de uma
  superfície. Sair do app cancela com mensagem clara; não há export em
  background nesse modo. O modo `AERIAL` continua no Worker e sobrevive ao app
  fechado.
- Low-RAM: o seletor “Perseguição 3D” fica desabilitado e a Activity recusa
  com mensagem para usar “Aérea”.
- Controles interativos do replay (pause, velocidade, 2D/3D, satélite) não
  entram nesta fatia: o produto continua gerando um MP4 de receita fixa.
- Terreno 3D real e satélite continuam fora (ADR 0040 §2.4); prédios extrudados
  não são terreno.
- O export depende dos tiles; a prévia e o vídeo exigem rede/cache.

---

## 3. Alternativas consideradas

| Alternativa | Por que não |
|---|---|
| Mais keyframes de snapshot | Continua sendo corte/dissolve entre câmeras; prédios não têm parallax e o custo de render cresce com o número de keyframes. |
| Homografia contínua sobre um snapshot top-down | Câmera suave e barata, mas prédios ficam planos e o resultado lê como “mapa esticado”; não reproduz o visual de referência. |
| `MapSnapshotter` por frame | Assíncrono, cria contexto/estilo por chamada e não sustenta 900 frames de um vídeo de 30 s. |
| Render no Worker | Sem janela/superfície; o MapView não renderiza. |
| Gravar a tela (MediaProjection) | Inclui a UI, depende de consentimento e não é determinístico. |

---

## 4. Consequências

**Positivas**

- Visual de replay de mercado com câmera contínua, rumo, pitch e prédios.
- Rota alinhada por construção: os pixels vêm da mesma câmera que gerou o frame.
- Reuso integral do HUD/cards/attribution, sem duplicar tipografia ou regra.
- Nenhuma dependência nova: MapLibre e o encoder Surface já estavam no app.
- Modo `AERIAL` intacto para quem quer export em segundo plano.

**Custos e riscos**

- O modo 3D é foreground e consome mais bateria/GPU; a tela mostra progresso.
- O tempo de export depende do aparelho (o emulador SwiftShader é lento e
  pode exibir artefatos de cor nos prédios extrudados; a validação final é em
  aparelho real).
- O `MapView` exige ciclo de vida e uma Activity dedicada; falhas de superfície
  viram erro inline, não crash.
- O estilo agora depende de `render_height` do OpenMapTiles; tiles sem altura
  mostram prédios planos, sem quebrar o vídeo.

---

## 5. Validação

- `StoryChaseCameraTest`: geometria, bearing, interpolação sem salto em 350→10°,
  overview inicial, chase no corpo, pullback no final e progresso por vértice.
- `StoryRouteSourceTest`/`StoryRoutePainterTest`: progresso geográfico
  preservado na simplificação; avatar no ponto real mesmo quando o espaçamento
  em pixels é desigual (perspectiva); trecho escondido não emenda contornos.
- `StoryVisibleRegionTest`: quadrilátero visível reto e rotacionado; ponto
  fora do frustum não entra na rota.
- `StoryRecipeCodecTest`: v3 round-trip, v1/v2 → `AERIAL`, payload no limite.
- `OpenFreeMapStyleTest`: `building-3d` preservado, ícones/patterns removidos.
- `StoryStudioContentTest`: seleção e TalkBack da câmera; câmera 3D desabilitada
  em low-RAM.
- `ActivityDetailViewModelTest`: `CHASE` abre o replay e não enfileira Worker;
  resultado/cancelamento/erro chegam ao card Done/Error.
- Validação no S24 Ultra em 04/12/2026 pelo contrato da Activity: corrida
  real de 4,78 km, MP4 15 s 1080p30, capa/pôster, prédios corretos e rota sobre
  a rua. A revisão do fluxo tocando o Studio e o cancelamento pela UI ficam no
  checklist do `docs/PROGRESS.md`.
