# ADR 0112 — Modelo source-owned do affectUI no design system nativo, sem dependência externa de UI

**Status:** Aceito em 29/12/2026 pelo usuário 0 (fundação de design system desta onda;
implementação entregue nesta data).
**Data:** 2026-12-29
**Escopo:** avaliação de bibliotecas de UI para agentes/Android inspiradas no
affectUI e decisão de adotar nativamente, em `core:designsystem`, o modelo
source-owned e os padrões visuais do affectUI; refresh dos botões (`McActionShape`
16 dp) e novos `McSegmentedControl`, `McChoiceChip` e `McCallout`. Sem dependência
nova de runtime, sem mudança de stack, motor, dados ou rede.
**Relacionado:** AGENTS §3.8 (dependências justificadas, preferir AndroidX/Kotlin
estáveis), AGENTS §6 (design system e tokens), AGENTS §12 (não trocar a stack sem
ADR), `docs/DESIGN_SYSTEM.md` §5/§7, ADR 0097/0099 (Coach Livre).

---

## 1. Contexto

O usuário 0 pediu que o app passe a usar uma biblioteca de UI para agentes de IA
inspirada no [affectUI](https://github.com/flohoeller/affectui) (React, componentes
source-owned, MIT, dark-first, acessibilidade, motion, variedade de componentes),
adaptada ao cenário Android/Jetpack Compose, e que se pesquise se existe algo
Android equivalente e tão bom. Na mesma onda, o usuário reclamou que os botões
atuais (pills grandes, alguns preenchidos de lima e outros com contorno) destoam
de um design elegante e profissional em várias telas. As telas seguintes desta
onda (Hoje, Corridas/Aderência, Story da corrida, Tendências/Comparar) devem usar
os novos componentes sempre que possível.

O projeto já tem um design system próprio em `core:designsystem` (tokens
`McColors`/`McShapes`/`McTypography`, `McTheme`, cards, botões, pills, gráficos,
estados e componentes de tour), com marca dark-first/light, lima como único accent
de ação, coral reservado à fisiologia, alvos ≥ 48 dp e foco visível de 2 dp. A
stack é AGP 9.4.1, Kotlin 2.4.21, Compose BOM 2026.09.00 (Material3 1.4.0
resolvido), Hilt 2.60.1, Room 2.8.5, minSdk 31.

## 2. Pesquisa comparativa

| Biblioteca | O que é | Licença / versão | Por que não entra como dependência |
|---|---|---|---|
| [affectUI](https://github.com/flohoeller/affectui) · [site](https://www.affectui.com) | React 19; cada item é um `.tsx` com estilos inline (sem Tailwind/CSS/animation lib), instalável via shadcn/MCP; 75 itens grátis (Button, Card, Segmented Control, Toggle Group, Tool Call Card, Empty State, Smart Recommendation, Badge, Skeleton etc.) + 266 itens Pro; dark mode, a11y e `prefers-reduced-motion` | MIT | É React/web, não Compose/Android. Serve como **referência de modelo e padrões**, não como runtime. |
| [Stylebase for Android](https://android.stylebase.dev/) · [instalação](https://android.stylebase.dev/docs/installation) · [Tool Call Card](https://android.stylebase.dev/docs/components/tool-call-card) | Clone Compose do affectUI em Maven Central (`dev.stylebase:stylebase`, 0.1.0); ~58 itens/35 componentes (inclui Tool Call Card, botões, combobox), construído sobre Compose foundation/ui **sem Material3**, com Inter próprio | Licença não evidenciada na documentação pública consultada; versão 0.1.x inicial | Substituiria nossos tokens e tema Material3 por um tema/fonte alheios; linha inicial 0.1.x e licença a auditar; escopo de agente/chat não cobre a UI de treino. |
| [AI Elements for Kotlin](https://github.com/JuneLeGency/ai-elements-kotlin) · [instalação](https://junelegency.github.io/ai-elements-kotlin/getting-started/installation) | `io.github.junelegency:ai-elements-bom:0.7.0` / `ai-elements-ui` no Maven Central; 68 componentes de chat/agente, `ChatController`, protocolos AI SDK/AG-UI/A2A/ACP/MCP/A2UI e harness com runtime/scheduler | Apache-2.0 | Exige Compose 1.13.1 + Material3 1.5.0 e foi certificado com JDK 21/Gradle 9.9.4/AGP 9.5.3/Kotlin 2.5.0 — acima da nossa stack (AGP 9.4.1/Kotlin 2.4.21/BOM 2026.09.00); traz modelo de chat e runtime/harness (peso) para um escopo que não é a UI de treino; o Coach Livre já tem UI e backend próprios (ADRs 0097/0099). |
| [Monarch for Android](https://monarchui.dev/android/) | `dev.monarchui:monarch-compose` 0.14.15; 517 componentes (69 de IA) sobre Material 3, com tema próprio e quatro temas | Versão 0.x; licença a confirmar | É um design system completo concorrente (outro tema, outros tokens, API ampla), não um complemento; adotá-lo duplicaria `core:designsystem` e brigaria com a marca MeuCoach. |
| [Stream Agents SDK for Android](https://github.com/GetStream/stream-agents-android) · [docs](https://getstream.io/agents/docs/kotlin) | UI Compose e estado para agentes de texto/voz/vídeo, com `AgentSessionScreen`, composer, razão, tool calls e chamadas WebRTC | SDK proprietário/open-source da Stream | Pesado e acoplado à infraestrutura Stream (Chat/Video/WebRTC, microfone); não é biblioteca geral de UI e não cobre treino. |
| [Crow](https://github.com/crow-build/crow) · [site](https://crow.build) | Framework de UI Android próprio em Kotlin compilado direto para HWUI RenderNode, com hot reload e componentes de agent UI | Open-source | Não é Compose; adotá-lo trocaria a stack de UI inteira (AGENTS §12) e exigiria migração massiva sem ganho de marca. |
| [Google A2UI para Compose](https://developer.android.com/develop/ui/compose/agentic) · [releases](https://developer.android.com/jetpack/androidx/releases/a2ui) | Renderer do protocolo A2UI (JSON gerado por agente) para Compose, com `androidx.compose.material3:material3-a2ui` | AndroidX, ainda em alpha (linha 1.x alpha) | É protocolo de UI generativa/agente, não catálogo de componentes de treino; o Coach Livre não usa A2UI e tem UI própria; alpha não entra como base de UI. |

## 3. Decisão

### 3.1 Sem dependência externa de UI

Não adicionar `stylebase`, `ai-elements-*`, `monarch-compose`, `stream-agents-*`
nem A2UI. O modelo do affectUI que interessa — **source-owned**, um arquivo por
componente, tokens como fonte de verdade, dark-first com paridade light, estados
completos, acessibilidade por construção, motion discreto com respeito a reduced
motion e componentes compostos reutilizáveis — já é exatamente o que o
`core:designsystem` faz. A fonte de verdade continua sendo
`theme/McColors.kt`, `theme/McShapes.kt` e `theme/McTypography.kt`; nenhuma tela
introduz hex solto.

### 3.2 Refresh dos botões (`McButtons.kt` + `McActionShape`)

- Novo `McActionShape = RoundedCornerShape(16.dp)` em `theme/McShapes.kt`,
  substituindo `McPillShape` nos botões (mais editorial/menos brinquedo). Pills
  continuam para chips, status e metadados (`McPill`, `McCompactPill`, bottom bar).
- Geometria: altura mínima padrão **52 dp** em `McPrimaryButton`,
  `McSecondaryButton` e `McDangerButton`, preservado o parâmetro `minHeight`
  existente e com piso de 48 dp (`maxOf(minHeight, 48.dp)`); `McTextButton` passa
  a impor `heightIn(min = 48.dp)`. Tipografia `labelLarge` (Inter 14/20 semibold)
  e espaçamento interno existente preservado.
- Hierarquia:
  - **Primário**: preenchimento lima (`accent` → `accentPressed` no pressed),
    texto `onAccent`, sem sombra, ícone/spinner 18 dp herdando o content color.
  - **Secundário**: superfície (`surfaceElevated` no dark, `surface` no light,
    `surfaceInset` no pressed) + borda 1 dp `borderStrong` + texto `textPrimary`;
    desabilitado em `surfaceInset`/`borderSubtle`/`textTertiary`. Mais calmo que
    outlined transparente e com contraste AA.
  - **Texto/terciário**: sem container, 48 dp, seta opcional, política de cor
    existente (`textSecondary` para navegação; `accentText` afirmativo; neutro para
    dispensa).
  - **Perigo**: contorno 1 dp `danger` + texto `danger`, fundo transparente,
    apenas para ação destrutiva confirmada.
- Focus ring de 2 dp preservado (`borderStrong` no dark, `accentText` no light) e
  agora no shape de ação; disabled/loading preservados; pressed discreto animado
  com `motion/fast` (160 ms) e zero duração quando `ANIMATOR_DURATION_SCALE == 0`.
- Coral nunca em botão; lima segue o único accent de ação. Todas as assinaturas
  públicas e parâmetros existentes foram preservados (apenas o default de
  `minHeight` de 56 → 52 dp, permitido explicitamente).

### 3.3 Novos componentes

- **`McSegmentedControl<T>`** (`component/McSegmentedControl.kt`): 2–4 opções
  mutuamente exclusivas; trilho `surfaceInset` + borda `borderSubtle` +
  `McShapes.small` (14 dp) com padding 4 dp; segmento `McShapes.extraSmall`
  (10 dp) com alvo mínimo 48 dp. Selecionado = `accentSoft` + borda `accent`
  45% + texto `textPrimary` (não preenche de lima inteiro); não selecionado =
  transparente + `textSecondary`; desabilitado = `textTertiary` e borda sutil.
  `selectableGroup()` + `selectable` com `role` (default `Role.Tab`), `enabled`
  por opção, `optionModifier` por opção. Animação de cor discreta de 160 ms
  respeitando reduced motion. Em `fontScale >= 1.5` ou container `< 300 dp`
  empilha verticalmente; labels quebram e nunca são truncados.
- **`McChoiceChip`** (`component/McChoiceChip.kt`): substitui `FilterChip` do
  Material nas telas e o `StudioPill` do Story/Arte. `McShapes.small` (14 dp) e
  alvo mínimo 48 dp; selecionado = `accentSoft` + borda `accent` 45% +
  `textPrimary`; não selecionado = `surfaceInset` + `borderSubtle` +
  `textSecondary`; `showCheck` adiciona Check 16 dp (não depende só de cor);
  desabilitado = `textTertiary` + borda sutil. Semântica `selected` + `role`
  (default `Role.RadioButton` para seleção única; `Role.Checkbox` disponível para
  múltipla seleção), focus ring e ripple. Assinatura pedida preservada com
  `role` opcional no fim.
- **`McCallout`** (`component/McCallout.kt`): `McCalloutTone { ACCENT, INFO,
  WARNING, SUCCESS, DANGER }`; `McShapes.medium` (20 dp), borda 1 dp tonalizada,
  fundo `accentSoft` no ACCENT e `surfaceInset` nos demais; ícone opcional 20 dp
  (`accentText`/`textSecondary`/`warning`/`success`/`danger`); título
  `titleMedium` `textPrimary`; corpo opcional `bodyMedium` `textSecondary`;
  slot `action` opcional no rodapé (o caller passa controle de 48 dp). Sem
  `liveRegion` forçado; AA nos dois temas; sem hex.
- **`McMotion.kt`** (interno): centraliza `rememberReducedMotion()` (lê
  `Settings.Global.ANIMATOR_DURATION_SCALE`), a constante `motion/fast` de 160 ms
  e a cor do focus ring, no mesmo padrão de `TourHeroRoute`/`McGauge`/`McStarRating`.

## 4. Alternativas rejeitadas

| Alternativa | Por que não |
|---|---|
| Adicionar `dev.stylebase:stylebase` como dependência | Compose foundation sem Material3, tema/Inter próprios, versão 0.1.x e licença não evidente na doc pública; conflita com tokens e tipografia da marca e não cobre UI de treino. |
| Adicionar `ai-elements-bom` / `Monarch UI` / `Stream Agents` | Trazem stack/versões acima da nossa (ai-elements exige Compose 1.13.1/Material3 1.5.0 e runtime de agente), ou design system/infra de chat completos; peso, manutenção e conflito de tema sem ganho para as telas de corrida. |
| Portar os `.tsx` do affectUI para Compose | A implementação é web (CSS inline/React), não traduzível 1:1 para Material3/Compose; o valor é o modelo (arquivo único, tokens, estados, a11y, motion), que já adotamos nativamente. |
| Adotar Crow como framework de UI | Troca a stack Compose por framework HWUI próprio, violando AGENTS §12 e exigindo migração total sem benefício. |
| Copiar/forkar arquivos de terceiros para `core:designsystem` | Introduz código de licença/versão e manutenção de terceiros sem necessidade; os componentes novos são pequenos, testáveis e seguem os tokens existentes. |

## 5. Consequências

- **Design system:** `theme/McShapes.kt` ganha `McActionShape`; `component/McButtons.kt`
  é atualizado mantendo 100% das assinaturas; novos `McSegmentedControl.kt`,
  `McChoiceChip.kt`, `McCallout.kt` e interno `McMotion.kt`; nenhum hex novo solto.
- **Telas da onda:** Hoje, Corridas/Aderência, Story da corrida e
  Tendências/Comparar passam a usar `McActionShape` via botões atualizados,
  `McSegmentedControl`, `McChoiceChip` e `McCallout` nas próximas tasks; os goldens
  afetados serão regravados por essas tasks (não nesta fundação).
- **Build/APK:** nenhuma dependência Gradle nova, nenhum impacto em tamanho,
  rede, permissões, Room/schema, motor, carga, plano ou Coach Livre.
- **Docs:** `docs/DESIGN_SYSTEM.md` sobe para 2.25 com a nota de revisão, a
  geometria dos botões, `radius/action` e os novos componentes em §7.1.

## 6. Validação

- `./gradlew :core:designsystem:compileDebugKotlin` verde.
- `./gradlew :core:designsystem:detekt` verde (sem achados novos).
- `./gradlew spotlessApply` e `spotlessCheck` verdes nos arquivos alterados.
- Sem suíte completa nem regravação de goldens nesta fundação.

## 7. Referências

- https://github.com/flohoeller/affectui · https://www.affectui.com
- https://android.stylebase.dev/ · https://android.stylebase.dev/docs/installation
- https://github.com/JuneLeGency/ai-elements-kotlin · https://junelegency.github.io/ai-elements-kotlin/getting-started/installation
- https://monarchui.dev/android/
- https://github.com/GetStream/stream-agents-android · https://getstream.io/agents/docs/kotlin
- https://github.com/crow-build/crow · https://crow.build
- https://developer.android.com/develop/ui/compose/agentic · https://developer.android.com/jetpack/androidx/releases/a2ui
- `docs/DESIGN_SYSTEM.md` §5, §7, §7.1, §7.3, §9, §10
- `core/designsystem/src/main/kotlin/com/meucoach/core/designsystem/component/McButtons.kt`,
  `McSegmentedControl.kt`, `McChoiceChip.kt`, `McCallout.kt`, `McMotion.kt`
