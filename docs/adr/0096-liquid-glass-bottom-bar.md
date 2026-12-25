# ADR 0096 — Bottom bar flutuante em vidro líquido

**Status:** Aceito e implementado em 2026-12-22 pelo usuário 0 (pedido explícito de tentar primeiro o efeito liquid glass combinado com o design system); geometria compacta aprovada em 2026-12-25 (56 dp de conteúdo e respiro inferior de 12 dp; ver §6 — acessibilidade plena adiada por decisão do usuário 0).
**Data:** 2026-12-22
**Escopo:** `McBottomBar`, `TourTabMap`, layout do `MainContent` (overlay + clearance de conteúdo), receita de material em `core:designsystem` e dependência Haze.
**Relacionados:** `docs/DESIGN_SYSTEM.md` §2/§5/§7.1/§11/§13/§14/§16, `docs/PROGRESS.md`, `docs/TESTING.md`, `docs/ROADMAP.md`.

---

## 1. Contexto

Em dez/2026 o Instagram passou a distribuir no Android uma barra inferior flutuante em pílula, com conteúdo rolando atrás e uma cápsula interna para a aba ativa; no Android ela é sólida, enquanto no iOS usa vidro fosco. Na mesma direção, o Material 3 Expressive (2025) desaconselha a barra alta de largura total.

A `McBottomBar` do MeuCoach ainda era uma faixa fixa de ponta a ponta, com divisória superior, fundo `bg/base`, 72 dp + `navigationBarsPadding` e cápsula lima atrás do ícone selecionado. O usuário 0 pediu para tentar primeiro o efeito **liquid glass** combinado com o design system, em vez da pílula sólida inicialmente sugerida.

Restrições mantidas: dark-first/light completo, lima como único accent de seleção, bordas em vez de sombras, 48 dp, AA, 200%, labels de reconhecimento, nenhum hex solto e nenhuma regra de treino/dados alterada.

## 2. Decisão

1. **Pílula flutuante de vidro líquido na bottom bar.** `McBottomBar` vira um `Box` externo transparente com `navigationBarsPadding()`, margem horizontal de 12 dp e respiro inferior de 12 dp; dentro, uma superfície em pílula (`RoundedCornerShape(percent = 50)`), largura máxima 480 dp, altura mínima 72 dp, sem divisória e sem sombra. O conteúdo das abas rola atrás dela.
2. **Material em `McLiquidGlassSurface` (Haze 2.2.0).** Usamos `haze` + `haze-glass` (Apache 2.0, Compose-first) com `HazeInput.Backdrop(hazeState)` e `Modifier.hazeGlass`, porque o Android 12+ já exige captura de backdrop + blur/refração que o Compose puro não oferece de forma estável. A receita fica concentrada no design system e usa só tokens:
   - tint `surfaceElevated` com alpha **0,68 (dark) / 0,72 (light)**;
   - `GlassOptics.regular` com blur **18 dp**, `refractionStrength` **0,6** e deslocamento **28 dp**;
   - rim highlight de **1 dp** (0,36 dark / 0,52 light), outline `borderStrong` de **1 dp** (alpha 0,55 dark / 0,45 light), `edgeShadow` transparente e `chromaticAberrationStrength` **0,12**;
   - `fallbackColor` `surfaceElevated` (alpha 0,86 dark / 0,88 light) para renderizadores limitados e previews sem fonte;
   - Haze **2.2.0** e não 2.3.0: a 2.3.0 exige `compileSdk 37.1`, acima do pin do projeto (37 / plataforma 37.0).
3. **Contraste e seleção.** A cápsula interna lima (48×30, ícone `onAccent`) continua sendo a seleção de marca; label selecionado `textPrimary`; ícones e labels não selecionados sobem para `textSecondary` (em vez de `textTertiary`) para manter AA sobre o conteúdo desfocado em qualquer tema.
4. **Conteúdo atrás sem cobrir o último item.** A barra sai do `Scaffold.bottomBar` e vira irmã sobreposta no `Box` raiz; o conteúdo é marcado com `hazeSource(hazeState)`. `LocalBottomBarClearance` (altura medida da barra) é somado ao padding inferior das listas de Hoje, Corridas, Tendências e Saúde, ao composer do Coach e aos snackbars; vale 0 quando a barra está oculta (detalhe, check-in, perfil, tutorial, teclado). O wrapper da âncora S4 do tour passa a envolver a pílula, não a faixa transparente.
5. **Tour espelhado.** `TourTabMap` usa a mesma pílula/raio/cápsula e um fallback local de vidro (sem Haze) para a cena 3 continuar reconhecível e determinística.
6. **Vidro só na bottom bar.** Cards, sheets e demais superfícies seguem planos com borda de 1 dp; o Don't de “vidro fosco” do design system passa a ter a exceção explícita da bottom bar (ADR 0096).

## 3. Alternativas rejeitadas

- **Pílula sólida opaca (plano anterior):** é o que o Instagram faz no Android e evita blur, mas o usuário pediu explicitamente o efeito liquid glass primeiro.
- **`ShortNavigationBar` do Material 3:** traz altura/indicador padrão e menos controle de marca, do tour e dos testes; perderíamos a cápsula lima e o raio/recorte próprios.
- **RenderEffect/blur caseiro sem biblioteca:** captura de backdrop, refração, rim e fallback em Compose são custosos e frágeis; Haze é Apache 2.0, mantido e já usado no ecossistema Compose.
- **Haze 2.3.0:** exigiria subir `compileSdk` para 37.1 e a plataforma local; fora do pin do projeto nesta tarefa.
- **Sobrepor sem clearance (como o Instagram):** cobre curtidas/cards/CTAs e é a principal crítica ao rollout; aqui as listas reservam `LocalBottomBarClearance` para o último item rolar limpo acima da pílula.

## 4. Consequências

- Nova dependência de runtime `dev.chrisbanes.haze:haze` + `haze-glass` 2.2.0 (Apache 2.0) em `core:designsystem` e `haze` no `app` para `rememberHazeState`/`hazeSource`; a metadata de verificação SHA-256 foi atualizada. Haze 2.2.0 puxa Compose **1.12.2** (patch sobre o 1.12.1 do BOM 2026.09.00), ainda compatível com `compileSdk 37`.
- Em Android 12/12L (nosso `minSdk 31`) o renderizador de fallback do Haze mantém blur aproximado e tons; refração/chromatic aberration podem ser omitidas em renderizadores limitados. O fallback local (sem `hazeState`) fica sólido translúcido com borda.
- O efeito tem custo de captura de camada a cada frame com scroll; o modo padrão do Haze é `Balanced`. Medir em aparelho real é pendência manual.
- Nenhuma mudança em `core:model`, `core:domain`, `core:data`, Room, motores, privacidade ou fixtures.
- Goldens atualizados/revisados: `bottom-bar-{dark,light,narrow-200-dark}`, `tour-components-{dark,light}` e `tutorial-3-{dark,light}`; novo teste de geometria flutuante (12 dp laterais/inferior).

## 5. Critério de aceite

- Barra inferior aparece como pílula de vidro flutuante, com blur/refração/rim visíveis em dark e light, seleção lima preservada, labels em até 2 linhas (200% sem corte), alvos ≥48 dp e 56 dp mínimos (§6, revisão de 25/12/2026 — antes 72 dp). A revisão plena de acessibilidade (quebra de palavra/altura em 200%, TalkBack, validação manual) fica adiada para reavaliação futura, conforme §6.
- Conteúdo rola atrás da pílula nas abas; último item e snackbars ficam acessíveis acima dela; composer do Coach não é coberto; barra some em rota de detalhe/IME.
- Âncora S4 do tour contorna a pílula; `TourTabMap` mantém a mesma leitura visual.
- `check`, `spotlessCheck`, `koverVerify`, `verifyRoborazziDebug` e `tools/check_docs.py` verdes; validação manual em aparelho (gestos × 3 botões, dark/light, 200%, TalkBack) registrada como pendência.

## 6. Revisão 2026-12-25 — geometria compacta (acessibilidade adiada)

**Contexto e decisão do usuário 0:** a pílula de 72 dp + 12 dp de respiro inferior (84 dp acima do inset; 64 dp de conteúdo natural) ficou visualmente alta demais na vertical. O usuário 0 aprovou a spec compacta: conteúdo mínimo de **56 dp**, padding vertical do item **6 dp topo / 6 dp base** (em vez de 8/12), respiro inferior externo **mantido em 12 dp** (o ajuste a 8 dp encostou no handle de gestos do S24U em validação on-device e foi revertido em 25/12/2026); margens laterais de 12 dp, largura máxima 480 dp, cápsula de seleção 48×30 dp, ícone de 20 dp, labels `labelSmall` em até 2 linhas e `LocalBottomBarClearance` (altura medida) permanecem como no §2. `TourTabMap` espelha a nova geometria. Resultado: 68 dp acima do inset (−16 dp), sem tocar motor, schema, dados ou telas.

**Acessibilidade em segundo plano (decisão explícita do usuário 0 em 25/12/2026):** a revisão plena de acessibilidade fica deliberadamente adiada para quando o usuário 0 julgar viável retomá-la. Isso inclui investigar a quebra de palavra dos labels a 200% (“Corrid/ as”, “Tendê/ ncias”) e a altura resultante nessa escala, auditar TalkBack e fazer a validação manual em aparelho (gestos × 3 botões, dark/light, 200%). O que permanece como piso de regressão nesta fatia são os testes existentes de alvo ≥48 dp, labels visíveis e 200% sem sumir; nenhum polimento novo de acessibilidade foi feito.

**Verificação:** `BottomBarScreenshotTest` atualizado (faixa compacta 56–60 dp antes do inset, margem inferior 12 dp; falhou com os 72/12 dp antigos e passou depois); goldens `bottom-bar-{dark,light,narrow-200-dark}`, `tour-components-{dark,light}` e `tutorial-3-{dark,light}` regravados após revisão visual (7 arquivos; 197 no total); gates e `check_docs.py` verdes em worktree isolado (a árvore principal tinha WIP alheio). Nada commitado.

**Ajuste pós-validação em aparelho (25/12/2026):** no S24U com navegação por gestos o sistema reporta `navigationBars` com inset 0, e o respiro de 8 dp deixava o handle do gesto encostar na borda inferior da pílula; o respiro voltou a 12 dp mantendo 56 dp (68 dp acima da base), com 3 goldens `bottom-bar-*` regravados e `BottomBarScreenshotTest` de margem atualizado para 12 dp.
