# DESIGN_SYSTEM.md — MeuCoach

**Versão:** 2.28 · **Data:** 30/12/2026 · **Status:** direção aprovada; **revisão 2.28 (estrelas no plano compacto):** no “Plano da semana” do Hoje, o dia DONE com nota de aderência já mostra as estrelas (`McStarRating` 16 dp abaixo do título) no estado compacto, sem exigir expandir “Ver semana”, e a nota entra na descrição falada do nó mesclado; somente dias DONE com estrelas exibem o chip; **revisão anterior 2.27 (snackbar no tema):** o mapeamento `inverseSurface`/`inverseOnSurface`/`inversePrimary` do `McTheme` passa a usar `surfaceElevated`/`textPrimary`/`accentText`, então o snackbar padrão do Material 3 respeita o dark-first (sem painel branco) e mantém a ação legível no claro; avisos com ação em Corridas têm duração finita (`SnackbarDuration.Long`); **revisão anterior 2.26 (onda de UI — Hoje, Aderência, Story e Tendências):** Hoje passa a exibir `ReadinessCard` como primeiro card (após saudação/erro) e o card Prova/Treino de hoje logo abaixo; o check-in pendente fica no topo da prontidão em `McCallout` ACCENT (`readiness-checkin-pending`/`readiness-checkin-action`) + pill “Check-in pendente”, e o Treino de hoje não menciona prontidão (sem linha-resumo/param de readiness), com rationale e briefing em disclosure (sheets), métricas agrupadas sem duplicar esforço, uma CTA primária “Iniciar” e avisos em `McCallout`; Aderência ao plano vira bloco de resultado com cabeçalho compacto (ícone + tipo + confiança), herói de estrelas 36 dp + banda como título + frase de apoio, evidências em `surfaceInset` (`CheckCircle`/`WarningAmber`) e nota de confiança discreta, preservando o contrato do ADR 0111 (nó único/TalkBack); Story da corrida usa sheet `backgroundSubtle` com cards `surfaceElevated`, controles aninhados em `surface`/`surfaceInset` via `studioControlSurface`, abas/quadros/predefinições em `McSegmentedControl`/`McChoiceChip` (seleção `accentSoft` + borda, lima só na CTA), preview transparente com checker suavizado no dark, avisos em `McCallout` e altura de prévia estável/responsiva em telas baixas e 200%; Tendências/Comparar troca os presets por `McSegmentedControl` (RadioButton, tags preservadas, nenhum selecionado em par customizado), mini cards A/B em `surfaceInset`+`borderSubtle` com faixa 14×3 dp lavanda/lima e chips de período/métrica em `McChoiceChip`; sem hex solto. **Revisão anterior 2.25 (ADR 0112 — fundação source-owned, botões e componentes):** sem dependência externa de UI (avaliação comparativa em ADR 0112); botões trocam a pill por `McActionShape` 16 dp com altura padrão 52 dp e piso 48 dp (`minHeight` preservado), primário lima/`onAccent` sem sombra, secundário superfície (`surfaceElevated` dark/`surface` light) + borda 1 dp `borderStrong` + `textPrimary`, texto sem container com 48 dp garantidos, perigo contorno `danger`, focus ring 2 dp e pressed discreto (reduced motion = snap); novos `McSegmentedControl` (2–4 opções, trilho `surfaceInset` + `borderSubtle` + `McShapes.small`, selecionado `accentSoft` + borda `accent` 45% + `textPrimary`, 48 dp por segmento, `selectableGroup`, empilha em `fontScale >= 1.5` ou container `< 300 dp`), `McChoiceChip` (substitui `FilterChip`/`StudioPill`, `McShapes.small`, 48 dp, selecionado `accentSoft` + borda `accent` 45% + check opcional, `Role.RadioButton` padrão/`Role.Checkbox` opcional) e `McCallout` (tons ACCENT/INFO/WARNING/SUCCESS/DANGER, `McShapes.medium` 20 dp, ACCENT `accentSoft`/demais `surfaceInset`, ícone 20 dp, ação opcional de 48 dp); `radius/action` 16 dp entra e pill fica reservada a chips/status/metadados. **Revisão anterior 2.24 (Pôster implementado, ADR 0110):** conferência das constantes finais do modelo `ArtTemplate.POSTER` — fatores 1,00/0,88/0,64 multiplicam tipografia/gaps/rota/rodapé; escala de texto 80–130% multiplica só textos/gaps e não escala logo/dispositivo/rota/ícone; rótulos 46/600/+0,10 em com `POSTER_LABEL_ALPHA=255`; distância 240/900/−0,01 em + unidade 88/700/gap 28; valores 92/700 em colunas (gap 48); extras 30/500; rota bare de 12 px (`POSTER_ROUTE_LINE_WIDTH`), sem casca/glow/marcadores; ícone sem casca 0,68/máx. 220; rodapé `safe.bottom` com logo 90×fator (aspecto 3,834) ou fallback wordmark “MEUCOACH” 72×fator/800, linha de dispositivo 30×fator/500 com `watch` 28×fator/gap 20×fator e gap logo–linha 32×fator (linha omitida sem `deviceName` real); `BRAND` móvel cobre logo+dispositivo; `artTextPaint` isola o Pôster sem alterar `storyTextPaint`; `ArtContrast(..., bareRoute)` compara a rota aos extremos claro/escuro do checkerboard; paridade da foto viva (pin/HUD como antes); goldens 3 novos + 1 regravado. **Revisão anterior 2.23 (modelo Pôster na Arte, ADR 0110):** novo modelo aditivo `ArtTemplate.POSTER` ("Pôster") em design px 1080 (9:16 primário, fatores 1,00/0,88/0,64): foto full-bleed sem scrim por preset (`WHITE`/`CORAL`/`GEIST`/`scrim OFF`, editável), rótulos caixa alta 46 px/600/tracking +0,10 em sem alpha 178, distância 240 px/900/−0,01 em com unidade 88 px e auto-fit, tempo/ritmo em duas colunas (valores 92 px/700 tabulares), extras 30 px/500, rota quadrada bare (teto 400/352/256, sem casca/marcadores, ~12–14 px, Cap/Join ROUND), rodapé em `safe.bottom` com `logo_mc` (altura 90×fator, aspecto 3,834, tingido pelo texto) e linha de dispositivo 30 px/500 com ícone `watch` 28 px e gap 20 px (omitida sem `deviceName`, nunca inventado); bloco `BRAND` move logo+dispositivo juntos; escala 80–130% não escala logo/dispositivo/rota/ícone; contraste da rota bare contra extremos claro/escuro (consultivo); codec v5 sem bump e sem campo novo em `ArtRecipe`/`ArtLayout` (`StoryPlan.deviceName` opcional). **Revisão anterior 2.22 (passos do treino em cards):** novo componente de app `WorkoutStepsCards` (`ui/common`, sobre `McCard` INSET) para o espaço dedicado do briefing: um card não clicável por etapa dos descritores do domínio, repetição agrupada em ciclo único `Na/Nb` com trilho vertical e nota de conclusão, número em pastilha neutra (coral só fisiologia, lima só ação), ícone decorativo `textSecondary` por tipo de etapa, duração tabular à direita e semantics mesclada `heading` por card com descrição falada completa; lista vazia não renderiza; goldens `workout-steps-{dark,light}`. **Revisão anterior 2.21 (destaque do check-in no Hoje):** o card de prontidão com o check-in do dia pendente ganha a pill “Check-in pendente” no cabeçalho (`readiness-checkin-status`, `McCompactPill` em `accentSoft` com texto `textPrimary`) e um bloco de ação em `accentSoft`/borda `accent` sutil com cantos 20 dp, ícone e título `heading` “Falta o check-in de hoje”, corpo “Responda 4 perguntas para ajustar o treino.” e `McSecondaryButton` de largura total “Fazer check-in” (48 dp, `readiness-checkin-action`), separado dos links neutros “Por que esta prontidão?”/“Ver recuperação” por `McDivider`; o estado sem dados usa o mesmo bloco com “Sem dados”, o texto de ausência e o botão `readiness-check-in`; o card pendente após o treino e o estado concluído permanecem como estavam e “Iniciar” segue a única CTA primária preenchida em lima. **Revisão anterior 2.20 (emenda ao ADR 0098):** Comparar períodos com A cronológico (base) × B recente (comparado), janela observável nas taxas semanais, hero sem percentual bruto em mês parcial, distância incompleta rotulada sem delta, piso de 3 corridas também nos pontos dos gráficos, FC em pontos/linha com eixo declarado, janela de 24 meses nomeando o mês fora dela, cores próprias de modalidade na economia (azul/ciano; lavanda/lima só para A/B), resumo determinístico no topo, seletor empilhado em fonte grande e picker com mês do outro slot desabilitado. **Revisão anterior 2.19 (Comparar períodos, ADR 0098):** nova rota secundária de Tendências (`trends/compare`, sem barra inferior, seta de voltar) compara dois meses do calendário em A×B com seletor de meses, presets “Desde o início” (padrão: primeiro mês com corrida × atual) e “Mês a mês”, hero de distância com delta neutro, gráfico de evolução mensal por métrica (Distância/Tempo/Corridas/FC média, barras de A em lavanda e B em lima, meses sem dado vazios, eixo de FC com piso declarado) e gráfico de economia por mês (rua × esteira em linha, escala ampliada declarada); cards de volume/rotina e ritmo-FC-economia usam linhas A×B com pill de delta neutro (`surfaceInset`/`textSecondary`), cobertura explícita e piso de 3 corridas para deltas de FC/ritmo/economia; dado ausente é “—”, nunca zero; sem nota, streak ou cor de julgamento; sheet “Como ler a comparação”; 200% empilha os valores de cada linha; entrada “Compare seus períodos” no topo de Tendências; **revisão 2.18 (CL-08 local: tela legado removida, plano v0.3 §7):** a aba Coach Livre vira a única tela (sem feed/composer de relatório atrás de flag; rollback pós-CL-08 é downgrade de APK, D-13); cards de análise/aplicar ficam somente determinísticos (sem bloco de narrativa legada, selo de proveniência ou lista de fatos — a prosa ao lado é a resposta do engine, com “Dados usados” D-11 do trace); `CoachBubbles.split` segue como divisor de apresentação usado pelos anexos/cards, sem o limite rígido como gate de validador; tokens, dark/light, 200% e TalkBack das revisões 2.16/2.17 preservados; **revisão 2.17 (anexos determinísticos do Coach Livre, plano v0.3 §7 CL-06):** atrás da flag, quick prompts fixos e perguntas livres equivalentes claras ganham um anexo determinístico sob a resposta (explicação da semana pela rationale do plano, revisão da semana fechada, análise da última corrida e briefing “como aplicar hoje” reusando os cards legados em modo somente-determinístico, progresso de 4 semanas), com estados carregando/vazio honesto/erro com retry de 48 dp; o anexo é adição paralela — nunca bloqueia, recusa ou substitui a pergunta, que sempre vai ao engine — e ambiguidade prefere não anexar; cancelado/erro não deixam anexo órfão e o anexo persiste só na sessão (reabrir não duplica nem ressuscita número velho); TalkBack lê o anexo como contexto da mensagem, tokens existentes, dark/light e 200% sem corte; flag desligada mantém a tela legada; **revisão 2.16 (Coach Livre chat-first, ADR 0097 §2.9):** atrás de `COACH_LOCAL_ROUTING` a aba Coach vira conversa contínua em `LazyColumn` (divisórias Hoje/Ontem/data no fuso do perfil, horários discretos, bolhas do usuário em lima e do Coach em `surfaceElevated` com markdown leve — parágrafos, negrito, títulos e listas, sem corte de 160 chars), composer multilinha 1–4 linhas com enviar/parar de 48 dp (sem parser nem teto de caracteres; branco desabilita o enviar), quick prompts naturais fixos opcionais (não são porteiras) + “Ajustar semana” abrindo os sheets determinísticos de replan existentes, “Dados usados nesta resposta” expansível e fechado por padrão (ferramenta amigável + contagem tabular + bucket `MM/yyyy` do trace D-11, nunca valores crus), estados Preparando/Planejando/“Consultando …”/streaming/Cancelado/erro tipado com copy pt-BR honesta e retry, resumo `CHAT_SUMMARY` como contexto quieto (nunca fala), “Apagar conversa” com confirmação pelo clear existente, saudação determinística com o nome do perfil (sem nome → “Oi!”) e atalhos Hoje/Tendências só no estado vazio (Corridas/Saúde/Dados seguem pela barra inferior e pelo Perfil); TalkBack anuncia ferramenta e conclusão via `liveRegion` polida (nunca cada token), auto-scroll só gruda no fim quando a leitura está no fim; flag desligada mantém a tela legada de relatório byte-a-byte nos testes/goldens existentes; novos goldens `coach-livre-{empty-dark,conversation-light,conversation-200-dark}`; **revisão 2.15 (bottom bar em vidro líquido, ADR 0096):** a `McBottomBar` vira pílula flutuante de vidro líquido (Haze 2.2.0: blur 18 dp, refração 0,6/28 dp, rim 1 dp, tint `surfaceElevated` 68%/72%, sem divisória/sombra), com margens de 12 dp, largura máxima 480 dp, 72 dp mínimos, labels e alvos 48 dp preservados, ícones/labels não selecionados em `textSecondary`; o conteúdo das abas rola atrás da pílula com `LocalBottomBarClearance` no rodapé de listas/snackbars/composer; `TourTabMap` espelha a pílula; vidro fica restrito à bottom bar; **revisão 2.14 (hierarquia do check-in no Hoje):** o card de prontidão com dados parciais e sem check-in mostra a nota “A prontidão ainda não inclui o check-in de hoje.” + link neutro “Fazer check-in →” (`readiness-checkin-pending`, 48 dp), e o sheet de explicação ganha o mesmo atalho (`explanation-checkin`); o card “Check-in de hoje” pendente sobe para logo depois do treino (antes do plano/carga) e o concluído “Revisar” permanece no rodapé antes da última atividade — “Iniciar” segue a única CTA primária preenchida; novos goldens `today-checkin-pending-{dark,light,narrow-200-dark}`; **revisão 2.13 (achados dos 3 prints):** modal de prova com “Salvar” primário preenchido e “Cancelar” neutro, campo de data com ícone de calendário/`DatePickerDialog` e conteúdo rolável; Hoje com uma única CTA primária preenchida (“Iniciar”), oferta de baixo impacto em botão secundário/terciário neutro e aviso inline com superfície própria; plano da semana com intervalo de datas, cabeçalho em `FlowRow` sem quebra de palavra, um único destaque âmbar (“Ajustado”), status de prova sem aparência de chip, 7 dias sempre visíveis (descanso discreto e sem “Descanso prescrito” redundante), datas legíveis em pt-BR no resumo e links de rodapé diferenciados; §11 registra o controle de esteira do Hoje (UX-HOJE-21: switch explícito “Correr na esteira hoje” no card “Treino de hoje”, depois do POR QUÊ, com hora da previsão, estado e consequência; o card de clima permanece só contexto e não hospeda o override) e documenta o fluxo explícito de replanejamento do Hoje (UX-REPLAN-01: seleção, carregamento e revisão da sugestão no mesmo sheet, erro inline e snackbar de continuidade; sem fechar o sheet para um card abaixo do plano) e mantém o sheet “Dias desta semana” (UX-DIAS-01/02/03: rodapé fixo, chips com dia + tempo livre e motivo visível, prevenção do confronto longão × forte, check de seleção, títulos como heading, erro em 14 sp com live region educada e prévia em delta); §11 registra o card de clima do Hoje (P2-07a A6: cidade separada da previsão, sem sol fixo, estados loading/available/stale/unavailable, fonte/hora e TalkBack); §5/§7 atualizam a bottom bar (UX-HOJE-06: 72 dp + `navigationBarsPadding`, folga de 12 dp, labels em até 2 linhas); §11 atualiza o card do treino (UX-HOJE-05/D1 A+B: Iniciar primária + Trocar secundária acima da rationale, Como executar/Já corri terciárias, POR QUÊ tocável) e o resumo do plano (UX-HOJE-11: `McDivider` + overline “RESUMO DA SEMANA”, preview truncado em fim de frase/palavra sem ellipsis no meio de palavra, “Ver mais/menos” 48 dp); §7.1 atualiza `McStat` (UX-HOJE-12: `unitBelowValue`, `labelMaxLines`/`hintMaxLines` sem mudar o default) e o bloco de carga (unidade “carga” em linha própria, hints curtos com espaço inquebrável, divisores entre colunas); §10 registra o empilhamento em 200%; §7.3 normatiza campos de data e duração (U-13 concluído) e a leitura read-only da referência da meta; §7.1 ganha `McCompactPill` com ícone opcional e `McStatusLabel` (P0-02/P0-03 do Hoje), `McTextButton` com política de links (UX-HOJE-10: navegação com seta + `textSecondary`, ação sem seta, 48 dp); §3.5 fixa o delta de carga como dado neutro (D4-C) e os pills de fase com texto `textPrimary` sobre `accentSoft` (UX-HOJE-13); §7.1 revisa a Lista de Corridas (P1-22: mês em `McCard`, linha com bloco de data e números tabulares, imports concluídos no rodapé, CTA de 48 dp e copy do topo com origem/privacidade).

> §5/§7.1/§7.3/§9/§10 (29/12/2026, ADR 0112): o design system adota nativamente o modelo source-owned do affectUI (um arquivo por componente, tokens como fonte de verdade, dark-first/light, estados completos, a11y e motion discreto com reduced motion), sem dependência de UI de terceiros (affectUI é React; Stylebase, ai-elements-kotlin, Monarch, Stream Agents, Crow e A2UI foram avaliados e rejeitados no ADR 0112); `McActionShape = RoundedCornerShape(16.dp)` substitui `McPillShape` nos botões (pills seguem em chips/status/metadados), `McPrimaryButton`/`McSecondaryButton` têm altura padrão 52 dp e piso 48 dp, `McSecondaryButton` usa superfície + borda `borderStrong` em vez de transparente, `McTextButton` impõe 48 dp, `McDangerButton` é contorno `danger`; novos `McSegmentedControl`, `McChoiceChip` e `McCallout` em §7.1; coral nunca em botão e lima segue único accent de ação; `McMotion` interno centraliza reduced motion/focus ring.

> §8.2/§10/§11 (25/12/2026, ADR 0098 — Comparar períodos): a rota `trends/compare` usa os mesmos tokens e componentes (`McCard`, `McCompactPill`, `McBarChart`, `McLineChart`, `FilterChip` 48 dp); deltas sempre neutros (sem verde/vermelho de julgamento); A em lavanda e B em lima (no claro, `accentText` para contraste); ausência = `—`/lacuna, nunca zero; gráficos com `contentDescription` completo e nota de escala quando o eixo é ampliado; m/batimento é proxy e só aparece separado por rua/esteira; sheet de ajuda explica janela parcial, cobertura, piso de 3 corridas e ausência de veredito.

> §2/§5/§7.1/§11/§13/§14 (22/12/2026, ADR 0096): bottom bar em pílula flutuante de vidro líquido (Haze 2.2.0, Apache 2.0) com blur de 18 dp, refração 0,6/28 dp, rim/outline de 1 dp, tint `surfaceElevated` 68% dark / 72% light, sem divisória e sem sombra; margens de 12 dp, `navigationBarsPadding`, largura máxima 480 dp, 72 dp mínimos, 48 dp de alvo, labels em até 2 linhas e seleção lima preservada; não selecionados em `textSecondary` para AA sobre conteúdo desfocado; `LocalBottomBarClearance` reserva o rodapé das abas (listas, snackbars, composer) para o conteúdo rolar atrás da pílula sem cobrir o último item; `TourTabMap` usa a mesma pílula com fallback sólido local; vidro fosco segue proibido em cards/sheets/conteúdo.

> §2/§5/§7.1/§11/§13/§14 (25/12/2026, revisão do ADR 0096 §6): bottom bar compacta aprovada pelo usuário 0 — pílula de 56 dp de conteúdo mínimo (era 72), padding vertical do item 6/6 dp (era 8/12), respiro inferior externo mantido em 12 dp (o ajuste a 8 dp encostou no handle de gestos do S24U e voltou a 12 dp em 25/12/2026), margens laterais 12 dp, largura máxima 480 dp, cápsula 48×30 dp, ícone 20 dp, labels em até 2 linhas, alvos ≥48 dp e `LocalBottomBarClearance` preservados; `TourTabMap` espelhado. A revisão plena de acessibilidade (quebra de palavra/altura em 200%, TalkBack, validação manual em aparelho) fica em segundo plano, adiada para reavaliação futura quando o usuário 0 julgar viável.

> §7.3 (22/12/2026, ADR 0095): campo de distância da prova usa `OutlinedTextField` numérico com sufixo `km`, teclado decimal e erro inline; atalhos `FilterChip` compactos (`5`, `10`, `21,1`, `42,2`, 48 dp) apenas preenchem o campo; rótulos numéricos (`21,1 km`, `42,2 km`) substituem os nomes “meia maratona”/“maratona”.

> §7.3 / §11 (22/12/2026, revisão visual dos prints): o diálogo “Adicionar/Editar prova” tem `McPrimaryButton` (“Salvar”, tag `race-save`), `McTextButton` neutro (“Cancelar”, tag `race-cancel`), corpo com `verticalScroll`, `DialogProperties(usePlatformDefaultWidth = false)` e largura até 560 dp; a data ganha ícone de calendário (`race-date-picker-open`) que abre `DatePickerDialog` do Material 3 com conversão UTC-segura (`LocalDate` ↔ millis UTC do picker) e mantém digitação manual; o tempo mostra “Formato mm:ss”/“Formato h:mm:ss”. No Hoje, “Iniciar” é a única primária preenchida; “Já corri” é terciária neutra; a oferta de menor impacto usa “Caminhar hoje” (`McSecondaryButton`) e “Manter corrida” (`McTextButton` neutra) com o texto de autonomia preservado; o aviso de plano atualizado vira bloco `surfaceInset` com ícone e “Entendi” de 48 dp. No plano, o cabeçalho mostra o intervalo da semana (`CycleOverviewFormat.weekRange`), status em `FlowRow` com `McCompactPill` de uma linha (só “Ajustado” em âmbar; “Recuperação” neutra), a semana inteira em 7 linhas (dias sem sessão como “Descanso” discreto), o resumo usa datas pt-BR (`quinta-feira (24/12)`) e os links separam “Ver resumo completo”/“Ver o que mudou”/“Por que este plano?”/“Replanejar semana”/“Ajustar dias”.

## 1. Ideia de marca

**"Precisão que orienta."**

O MeuCoach não é um app de ginástica vibrante, nem um dashboard corporativo. É um instrumento pessoal de treino: escuro, silencioso, denso na medida certa, com um único gesto de cor que indica "faça isto". A estética combina:

- **Grafite profundo** e superfícies em camadas (referência Dribbble).
- **Lima ácida** como único accent de ação.
- **Coral** reservado à fisiologia (FC/esforço), nunca a CTA.
- **Cartões grandes**, cantos generosos, tipografia editorial e números gigantes.
- **Anéis e gauges** com brilho sutil (referência Pinterest), sem excesso de neon.

O resultado deve parecer um equipamento de precisão, não um brinquedo.

## 2. Princípios visuais

1. **Dark-first, light completo.** O tema escuro é o padrão; o claro é equivalente, não um remendo.
2. **Um accent.** Lima é a única cor de ação. Coral/lavanda/ciano são dados.
3. **Números primeiro.** Métricas usam numerais tabulares e escala grande.
4. **Densidade calma.** Muita informação, mas com respiro e hierarquia clara.
5. **Bordas, não sombras.** Profundidade por superfícies e contraste; sombras só em sheets. Exceção de material: a bottom bar flutuante em vidro líquido (ADR 0096) pode usar blur/refração e rim de 1 dp, sem sombra; vidro fosco continua vedado em cards, sheets e conteúdo.
6. **Movimento com propósito.** Nada de animação decorativa; feedback e transição.
7. **Acessível por construção.** Contraste AA, alvos de 48 dp, TalkBack, fonte escalável.
8. **Sem gamificação agressiva.** Sem chamas, streaks punitivas ou vermelho de culpa.

## 3. Cores

### 3.1 Tokens escuros (padrão)

| Token | Hex | Uso |
|---|---|---|
| `bg/base` | `#08090B` | Fundo do app |
| `bg/subtle` | `#0E1013` | Fundo de seções |
| `surface/default` | `#121418` | Cards |
| `surface/elevated` | `#191C21` | Cards em destaque, sheets |
| `surface/inset` | `#0B0D10` | Campos, áreas recessadas |
| `border/subtle` | `#23272D` | Bordas de 1 dp |
| `border/strong` | `#343A42` | Divisores e foco |
| `text/primary` | `#F4F6F7` | Títulos e números |
| `text/secondary` | `#A2A9B0` | Texto de apoio |
| `text/tertiary` | `#7F8895` | Labels, metadados; ajustado para AA em `surface/elevated` |
| `text/inverse` | `#0A0B0D` | Texto sobre lima |
| `accent/lime` | `#D8FF3E` | CTA, seleção, progresso |
| `accent/lime-pressed` | `#C2E82F` | Estado pressionado |
| `accent/lime-soft` | `#2A3310` | Fundo sutil de destaque |
| `data/coral` | `#FF6B5E` | FC, esforço, alerta fisiológico |
| `data/lavender` | `#B9A6FF` | Categoria secundária |
| `data/cyan` | `#5BD0E0` | Categoria terciária |
| `data/amber` | `#FFB454` | Atenção em dados |
| `data/blue` | `#6C9CFF` | Categoria |
| `data/green` | `#56D68B` | Sucesso em dados |

### 3.2 Tokens claros

| Token | Hex | Uso |
|---|---|---|
| `bg/base` | `#F6F7F8` | Fundo |
| `bg/subtle` | `#EEF1F3` | Seções |
| `surface/default` | `#FFFFFF` | Cards |
| `surface/elevated` | `#FFFFFF` | Sheets (com borda) |
| `surface/inset` | `#F1F3F5` | Campos |
| `border/subtle` | `#E3E6E9` | Bordas |
| `border/strong` | `#C9CFD5` | Divisores |
| `text/primary` | `#0A0B0D` | Texto |
| `text/secondary` | `#5C646D` | Apoio |
| `text/tertiary` | `#626C5A` | Labels; ajustado para AA no claro |
| `text/inverse` | `#0A0B0D` | Sobre lima |
| `accent/lime` | `#D8FF3E` | Preenchimento de CTA |
| `accent/lime-text` | `#4F6600` | Lima como **texto** no claro |
| `accent/lime-soft` | `#F1FBCB` | Fundo sutil |
| `data/coral` | `#B33A32` | FC; ajustado para AA no claro |
| `data/lavender` | `#6E54C8` | Categoria |
| `data/cyan` | `#0E7C8C` | Categoria |
| `data/amber` | `#8A5200` | Atenção; ajustado para AA no claro |
| `data/blue` | `#2E5BCC` | Categoria |
| `data/green` | `#1F7A4D` | Sucesso |

### 3.3 Semântica

| Token | Escuro | Claro | Uso |
|---|---|---|---|
| `semantic/success` | `#4ADE80` | `#1F7A4D` | Concluído, verde |
| `semantic/warning` | `#FFB454` | `#8A5200` | Âmbar |
| `semantic/danger` | `#FF5A5F` | `#C62828` | Erro, sinal vermelho |
| `semantic/info` | `#6C9CFF` | `#2E5BCC` | Informação |

### 3.4 Zonas de FC

| Zona | Cor escura | Cor clara | Label |
|---|---|---|---|
| Z1 | `#6C9CFF` | `#2E5BCC` | Recuperação |
| Z2 | `#56D68B` | `#1F7A4D` | Base |
| Z3 | `#FFD166` | `#8A5A00` | Moderado |
| Z4 | `#FF9F43` | `#A35A00` | Limiar |
| Z5 | `#FF5A5F` | `#C62828` | VO2max |

**Regra:** nunca codificar zona apenas por cor. Sempre usar rótulo (Z1, Z2…), posição na barra e descrição acessível.

**Prontidão:** o texto é sempre **Alta / Moderada / Baixa**; verde, âmbar e vermelho são só o canal visual. Não usar o nome da cor como título.

### 3.5 Contraste e uso do lima

- Lima `#D8FF3E` sobre `#08090B`: contraste alto — ok para texto grande, ícones e CTA.
- Lima como **texto** no tema claro é proibido; usar `#4F6600`.
- Texto sobre lima é sempre `#0A0B0D`.
- Para cumprir 4.5:1, `text/tertiary` foi ajustado para `#7F8895` no escuro e `#626C5A` no claro; `data/coral` claro para `#B33A32`; `data/amber`/`semantic/warning` claro para `#8A5200`. Os tokens refletem esses valores.
- Pills com cor de zona/data usam fundo em 10% de opacidade no tema claro para preservar 4.5:1 no texto.
- Coral não é usado em botões; apenas em dados, ícones fisiológicos e gráficos.
- Vermelho de perigo é distinto do coral de FC; não misturar contextos.
- **Delta de carga (D4-C, UX-HOJE-03):** é dado, não veredito. Usar `McCompactPill` neutro (`surface/inset` + `text/secondary`) com ícone de direção (`TrendingUp`/`TrendingDown`/`TrendingFlat`) e descrição acessível completa. Não usar `success`, `warning` ou `danger` para dizer que aumentar é bom ou ruim.
- **Pills de fase/evento (UX-HOJE-13):** fundo `accentSoft` permitido; texto sempre `textPrimary` (nunca lima/`accentText`), com AA nas duas marcas. O mesmo vale para rótulos de seção (ex.: POR QUÊ em `textSecondary`, com a barra lima preservada como identidade) e ícones decorativos (`textSecondary`).

## 4. Tipografia

### 4.1 Famílias

| Papel | Fonte | Licença | Fallback |
|---|---|---|---|
| Display / números | **Geist** | OFL | `sans-serif` |
| Texto / UI | **Inter** | OFL | `sans-serif` |
| Dados monoespaçados (opcional) | **Geist Mono** | OFL | `monospace` |

Ambas são embarcadas como fontes variáveis. Sem fontes proprietárias (Satoshi/General Sans) para evitar risco de licença no APK.

**Famílias da Arte PNG** (ADR 0058 §2.5; exclusivas do card, não usadas na UI do app):
**Bebas Neue**, **Anton**, **Oswald** (500 + 700, arquivos estáticos) e **Archivo Black**, todas OFL 1.1, com NOTICE em `core/designsystem/src/main/res/raw/notice_art_fonts.txt`. O picker mostra os nomes em Inter + preview único da família selecionada; o card usa a receita (`ArtRecipe.font`).

**Arte com foto** (ADR 0061/0075; valores em unidades de design de 1080 px, não em dp de tela):

- **Scrim `art/photo-scrim`:** preto `#000000` a **58% (alpha 148)**, raio 48, padding 36. Só no modo Foto e com `ArtScrimMode.ON` (default), atrás da marca e dos blocos de texto; a rota mantém a casca a 70%. `OFF` deixa texto/rota diretos na foto e usa o aviso dos dois extremos claro/escuro; a escolha é persistida no estilo.
- **Safe area:** 4:5/1:1 e 9:16 transparente usam margem 88 nas laterais/topo e 150 na base; 9:16 Foto usa topo 250, base 340 e laterais 88 (UI do story). A rota é sempre quadrada, com lado máximo de 640. No `Pôster`, o rodapé ancora em `safe.bottom` e a margem lateral de conteúdo é 112 (88 + 24), com largura útil 856.
- **Modelos (ADR 0061/0075/0110):** `Topo`, `Centro`, `Base`, `Empilhado` e `Pôster`. O `Empilhado` centraliza distância/ritmo/tempo e extras em uma coluna compacta, coloca a rota/ícone logo abaixo (lado máximo 360) e a marca imediatamente depois; valores 72/56/32 e gaps 6/12/20/20. A marca é **móvel** em todos os modelos (bloco “Logo”, offset 2%, clamp), mas **não removível**.
- **Pôster — geometria e tipografia (ADR 0110, design px 1080):** base 9:16; os fatores 1,00/0,88/0,64 para 9:16/4:5/1:1 multiplicam tipografia, gaps, rota e rodapé, e a escala de texto (80–130%) multiplica adicionalmente só textos/gaps das métricas/extras. Rótulo `DISTÂNCIA` 46 px, caixa alta, peso 600, tracking +0,10 em, cor do texto cheia (`POSTER_LABEL_ALPHA=255`; sem alpha 178), centralizado. Número da distância 240 px, peso 900, tracking −0,01 em, auto-fit na largura útil; unidade `km` 88 px/700 na mesma baseline, gap 28 px; grupo centralizado. Linha tempo/pace com rótulos do domínio (`TEMPO TOTAL`/`RITMO MÉDIO`, mesmos 46 px/600/tracking) centralizados sobre os valores; valores 92 px/700 tabulares, colunas com largura máx. 404 e gap mín. 48, auto-fit, tempo à esquerda e ritmo à direita. Extras opcionais em linha centralizada 30 px/500. Rota quadrada com teto 400 px (352 em 4:5, 256 em 1:1), `ROUTE_INSET` 24, centralizada entre métricas/extras e rodapé.
- **Pôster — rodapé e dispositivo:** ancorado em `safe.bottom`; logo `logo_mc` (tingido pela cor do texto) com altura 90 px × fator do formato e largura pelo aspecto 3,834; sem bitmap, fallback wordmark `MEUCOACH` centralizado 72 px × fator / peso 800 dentro do slot. Abaixo (gap logo–linha 32 px × fator), linha de dispositivo 30 px × fator peso 500 com ícone Material Symbols `watch` (Apache 2.0) 28 px × fator e gap 20 px × fator. Sem `deviceName` válido (trim; ausente/em branco), a linha é omitida e fica só o logo — nunca inventar valor. Logo + linha formam o bloco móvel `BRAND` (o offset move os dois juntos, não removível).
- **Pôster — rota bare, contraste e preset:** traço sem casca escura, sem glow neon e sem marcadores, largura mínima/constante de 12 px (`POSTER_ROUTE_LINE_WIDTH`; `StoryRouteSurface.POSTER`), Cap/Join ROUND; sem GPS, ícone `directions_run` sem casing com 0,68 do lado da rota e máximo 220 px. `ArtContrast` (flag `bareRoute`) compara a rota bare diretamente com os extremos claro/escuro do checkerboard (`DARK_CHECKER_WORST`/`LIGHT_CHECKER_WORST`; aviso consultivo, ≥3:1); texto segue o scrim efetivo (`OFF` nos extremos; `ON` sobre o scrim composto). Selecionar `Pôster` aplica preset editável `textColor=WHITE`, `routeColor=CORAL`, `font=GEIST`, `scrim=OFF`, preservando fundo/foto, formato, extras, escala, offsets e traçado; sem foto permanece transparente e o usuário pode mudar cor/fonte/scrim depois. Codec v5 pelo nome; `StoryPlan.deviceName` é opcional.
- **Sem GPS (ADR 0075/0110):** `StoryPlanCalculator.calculateWithoutRoute` alimenta só a arte; rota/splits/timeline ficam vazios e o vídeo/capa/pôster continuam route-gated. Sem 2 pontos, o card desenha o ícone `directions_run` (Material, Apache 2.0) na cor do traçado, no lugar da rota, com lado máximo 240 design px; no `Pôster`, 0,68/máx. 220 e sem casing. A UI explica e mantém Compartilhar/Salvar habilitados.
- **Escala de texto:** 80–130% em passos de 5%; multiplica tamanho, altura de linha e padding internos dos blocos; não escala marca/logo, rota, marcadores ou casca. No `Empilhado`, os gaps de rota/marca ficam fixos para a rota não colapsar em 1:1/130%. No `Pôster`, também não escalam a linha de dispositivo nem o ícone de relógio.
- **Crop:** foco normalizado + zoom (1–4), com setas, `−/+`, `Centralizar` e `Enquadrar` em 48 dp; o gesto pan/zoom é acelerador, não o único caminho.
- **Copy:** aba “Arte”; “Salvar JPG”/“Salvar PNG” e confirmações por modo; checker só no transparente; “Salvar como padrão” salva apenas o estilo, a foto fica na atividade. Em Foto, o controle “Com scrim / Sem scrim” fica em “MÉTRICAS SOBRE A FOTO”.
- **Traçado da rota (ADR 0062):** quatro estilos fechados — **sólido** (default), **neon** (halo mais largo atrás da casca), **tracejado** e **pontilhado** (casca + linha com o mesmo `PathEffect`). A cor do traçado é escolhida à parte; a casca `#08090B` a 70% não muda. No vídeo, a cor continua fixa à marca/zonas e o neon ilumina só o trecho percorrido. No modelo `Pôster` (ADR 0110), o traçado é **bare**: sem casca escura, sem glow neon e sem marcadores, com a largura mínima/constante de 12 px (`POSTER_ROUTE_LINE_WIDTH`), Cap/Join ROUND.
- **Imagem:** JPG q92 1080 no modo Foto; PNG transparente preservado no modo Transparente.
- **Share (ADR 0076):** “Compartilhar” é o chooser Android; “Instagram Story” é uma ação opcional, só no transparente, com App ID configurado e Instagram instalado. O PNG vai como figurinha (`interactive_asset_uri` via FileProvider, cores `#08090B`) e o fallback é o chooser. Sem App ID, o botão não aparece.

### 4.2 Escala

| Token | Tamanho / linha | Peso | Uso |
|---|---|---|---|
| `display/xl` | 56/56 | 600 | Métrica hero (pace, distância) |
| `display/lg` | 44/48 | 600 | Número de destaque |
| `display/md` | 36/40 | 600 | Métrica de card |
| `headline/lg` | 28/32 | 600 | Título de tela |
| `headline/md` | 22/28 | 600 | Título de seção |
| `title/lg` | 18/24 | 600 | Título de card |
| `body/lg` | 16/24 | 400 | Texto principal |
| `body/md` | 14/20 | 400 | Texto secundário |
| `label/lg` | 13/18 | 500 | Labels |
| `label/sm` | 11/14 | 500 | Metadados, uppercase, tracking 0.08em |
| `metric/hero` | 64/64 | 600 | Número gigante (readiness) |

Regras:

- Números de métricas usam `fontFeatureSettings = "tnum"` (tabular) e `letterSpacing = -0.02em`.
- Display usa `-0.03em`; labels uppercase usam `0.08em`.
- Na arte, o `Pôster` (ADR 0110) tem regras próprias em design px, não tokens de UI: rótulos 600/tracking +0,10 em; distância 900/−0,01 em; valores 700 `tnum`; unidade 700; extras/dispositivo 500.
- Nunca usar mais de 2 famílias na mesma tela.
- No tema claro, reduzir peso de display em um passo se necessário para conforto.

## 5. Espaçamento, raios e layout

- Grid base: **4 dp**.
- Escala: 4, 8, 12, 16, 20, 24, 32, 40, 48, 64.
- Margem lateral: **20 dp** (compacto) / 24 dp (médio) / 32 dp (tablet).
- Largura máxima de conteúdo: 640 dp.
- Altura mínima de toque: **48 dp**.
- Bottom bar (ADR 0096, revisão de 25/12/2026): pílula flutuante de vidro líquido com 56 dp de conteúdo mínimo (padding vertical do item 6/6 dp) + `navigationBarsPadding`, margem horizontal de 12 dp, respiro inferior de 12 dp acima do inset (8 dp encostava no handle de gestos do S24U; validado em aparelho em 25/12/2026), largura máxima 480 dp, raio de pílula (`RoundedCornerShape(percent = 50)`), sem divisória e sem sombra, labels em até 2 linhas; o conteúdo das abas rola atrás da pílula com `LocalBottomBarClearance` no padding inferior. A revisão plena de acessibilidade (200%, TalkBack, validação manual) está adiada para reavaliação futura a pedido do usuário 0.

| Token | Valor | Uso |
|---|---|---|
| `radius/sm` | 12 dp | Chips, inputs |
| `radius/md` | 20 dp | Cards internos |
| `radius/lg` | 28 dp | Cards principais |
| `radius/xl` | 36 dp | Hero cards |
| `radius/action` | 16 dp | Botões (`McActionShape`) |
| `radius/pill` | 999 dp | Pills, chips, status |

**Elevação:** superfícies em camadas + borda 1 dp. Sombra apenas em bottom sheets/dialogs (`8 dp`, 24% de opacidade). Glow de lima: apenas em gauge/CTA ativo, opacidade ≤ 12%.

## 6. Iconografia

- Estilo: linha, 1.5–2 dp, cantos arredondados, grade 24 dp.
- Tamanhos: 16, 20, 24, 32.
- Ícones nunca substituem labels em ações críticas.
- Ícones de zona/FC podem ser preenchidos para reforço.
- Usar Material Symbols (outlined) no MVP; ícones customizados só com necessidade.

### 6.1 App icon

- **Conceito:** um cronômetro grande é a moldura; dentro do mostrador, o M vira uma rota de GPS e o corredor corre sobre o topo do M. Leitura: tempo (aro) → percurso (M) → ação (corredor).
- **Cores:** fundo `#08090B`; aro, rota, botão lateral e pontilhado direito em `#F4F6F7`; aro esquerdo, coroa, pontilhado esquerdo e corredor em `#D8FF3E`. Um único accent.
- **Master:** `design/icon/icon_meucoach_gemini-color.svg`; previews em `design/icon/meucoach-icon-color-1024.png` e `meucoach-icon-playstore-512.png`.
- **Adaptive icon:** foreground transparente em `design/icon/meucoach-icon-adaptive-foreground.svg` (escalado a 65% para caber no safe zone); background `@color/ic_launcher_background` (`#08090B`); monochrome separado em `design/icon/meucoach-icon-monochrome.svg`.
- **Regras:** sem cantos arredondados no asset (o launcher aplica a máscara); sem sombra, gradiente, 3D ou texto; o foreground nunca inclui o fundo; o monochrome não é uma cópia colorida do foreground.
- **Testes:** 24, 48, 192 e 512 px; máscaras circular, squircle, quadrado arredondado e teardrop; silhueta em uma cor e escala de cinza.

## 7. Componentes

### 7.1 Estrutura

| Componente | Especificação |
|---|---|
| `McScaffold` | edge-to-edge, fundo `bg/base`, conteúdo com padding 20 dp, bottom bar opcional |
| `McTopBar` | saudação + data + avatar/ação; título 28/32 |
| `McSectionHeader` | título 22/28 + ação textual opcional |
| `McCard` | superfície, raio 28, borda 1 dp, padding 20; variantes `default`, `accent`, `inset` |
| `WorkoutStepsCards` | componente de app em `ui/common` (não é primitiva `Mc*`): um `McCard` INSET não clicável por etapa dos descritores do domínio; repetição = 1 card com ciclo `Na/Nb` sob trilho vertical + nota de conclusão do ciclo; número em pastilha neutra (coral só fisiologia, lima só ação), ícone decorativo `textSecondary` por tipo, duração tabular à direita, semantics mesclada `heading` por card com descrição falada completa; lista vazia não renderiza |
| `McHeroCard` | raio 36, gradiente sutil, número display/xl |
| `McPrimaryButton` | altura mínima 52 dp (piso 48 dp; parâmetro `minHeight` preservado), raio 16 dp (`McActionShape`), lima, texto onAccent, sem sombra, ícone/spinner 18 dp opcional; pressed anima para `lime-pressed` em `motion/fast` (reduced motion = snap); `loading` troca o ícone por spinner 18 dp |
| `McSecondaryButton` | altura mínima 52 dp (piso 48 dp), raio 16 dp, superfície (`surfaceElevated` dark/`surface` light) + borda 1 dp `borderStrong`, texto `textPrimary`; pressed vai para `surface`/`surfaceInset`; `loading` troca o ícone por spinner 18 dp |
| `McDangerButton` | contorno 1 dp `danger`, texto `danger`, fundo transparente, raio 16 dp, altura 52 dp, só para ação destrutiva confirmada |
| `McTextButton` | terciária textual (UX-HOJE-10): navegação com seta (`trailingArrow=true`) em `textSecondary`; ação no lugar sem seta (afirmativa em lima, dispensa neutra em `textSecondary`); `heightIn(min = 48.dp)` garantido pelo componente; rodapé único à direita, múltiplo à esquerda, pares em `SpaceBetween`, por-linha à direita; máx. 1–2 por card |
| `McSegmentedControl` | 2–4 opções mutuamente exclusivas; trilho `surfaceInset` + borda `borderSubtle` + `McShapes.small` (14 dp), padding 4 dp; segmento `McShapes.extraSmall` (10 dp) com alvo ≥48 dp; selecionado `accentSoft` + borda `accent` 45% + `textPrimary` (não preenche de lima), não selecionado `textSecondary`, desabilitado `textTertiary`; `selectableGroup` + `role` (default `Role.Tab`), `enabled`/`optionModifier` por opção; animação de cor 160 ms (reduced motion = snap); `fontScale >= 1.5` ou container `< 300 dp` empilha e nunca trunca label |
| `McChoiceChip` | substitui `FilterChip`/`StudioPill`; `McShapes.small` (14 dp), alvo ≥48 dp; selecionado `accentSoft` + borda `accent` 45% + `textPrimary` + Check 16 dp opcional (`showCheck`), não selecionado `surfaceInset` + `borderSubtle` + `textSecondary`, desabilitado `textTertiary` + borda sutil; semantics `selected` + `Role.RadioButton` padrão (`Role.Checkbox` para múltipla seleção); ripple e focus ring 2 dp |
| `McCallout` | `McCalloutTone` ACCENT/INFO/WARNING/SUCCESS/DANGER; `McShapes.medium` (20 dp), borda 1 dp tonalizada; ACCENT `accentSoft` + `accent` 45%/ícone `accentText`, INFO neutro (`borderSubtle`/`textSecondary`), WARNING/SUCCESS/DANGER `surfaceInset` + token semântico na borda/ícone; ícone 20 dp opcional; título `titleMedium` `textPrimary`, corpo `bodyMedium` `textSecondary`, slot `action` opcional de 48 dp no rodapé; sem `liveRegion` forçado; sem coral |
| `McChip` | pill, 36 dp, selecionado lima/ink |
| `McCompactPill` | variante não interativa e compacta para metadado inline (ex.: zona): uma linha, `softWrap=false`, ellipsis, 28 dp a 100% e ≤36 dp até 200%; `contentDescription`, `leadingIcon` e `textStyle` opcionais (use `tnum` em deltas numéricos). Não altera o default de `McPill` |
| `McStatusLabel` | ponto + label para status de sessão (concluído/ajustado/encerrado); a cor reforça, o texto carrega o significado; uma linha com ellipsis |
| `McStat` | label/sm + valor display/md + unidade body/md ou `unitBelowValue` (linha própria em caption, ex.: “carga” nas métricas de CTL/ATL/TSB) + delta opcional; `labelMaxLines`/`hintMaxLines` definidos onde há risco de quebra (hints de carga: máx. 2, com espaço inquebrável entre número e unidade) |
| `McMetricRow` | 3–4 métricas com divisores |
| `McGauge` | anel de 220° com score, nível e confiança; espessura 10 dp |
| `McConfidenceBadge` | HIGH/MEDIUM/LOW com ponto + label; nunca só cor. `owner` opcional quando a confiança não é óbvia na tela (ex.: `Plano · confiança baixa`) |
| `McSparkline` | linha 2 dp, área 12% opacidade, sem eixos |
| `McLineChart` | Vico 3.3.1; eixos com unidade, tooltip, legenda, `contentDescription`; lacunas quebram a linha |
| `McBarChart` | Vico 3.3.1; barras com raio 6, gaps 8, destaque da semana atual ou cor por nível |
| `McZoneBar` | barra empilhada 5 zonas + legenda com tempo/% |
| `McCalendarHeatmap` | 7×N, 12 dp, escala de 5 níveis, tooltip |
| `McSplitTable` | splits por km, pace, FC, elevação, destaque do melhor |
| `McWhySheet` | bottom sheet com rationale, regras, evidências, confiança |
| `McEmptyState` | ícone, título, descrição, CTA opcional |
| `McErrorState` | causa, ação, detalhes técnicos colapsáveis |
| `McSkeleton` | shimmer sutil, respeita reduced motion |
| `TutorialProgress` | barra segmentada 4 dp com `progressBarRangeInfo` e “Passo X de Y” |
| `TutorialActionCard` | ação de primeiro uso: ícone, título, meta, descrição e chevron; alvo 48 dp |
| `TourHeroRoute` | rota lima desenhada uma vez (320 ms) na boas-vindas; reduced-motion = rota estática; sem glow infinito |
| `TourPhoneFrame` | moldura de celular (raio xl, borda 1 dp) que hospeda plano/mini-mocks reais das cenas do tour |
| `TourTabMap` | Mock interativo da barra inferior real em pílula de vidro (fallback sólido local, mesma geometria/cápsula lima, 5 destinos, alvo ≥48 dp, seleção por cor+texto, TalkBack "aba X de 5") |
| `TourSpotlightOverlay` | camada guiada sobre a UI real: scrim `bg/base` 65%, cutout arredondado com anel lima 2 dp, toque fora consumido sem avançar; callout ancorado com clamp de 20 dp |
| `TourCalloutCard` | balão do spotlight: título `heading` com foco inicial, corpo ≤30 palavras, máx. 1 primária ≥48 dp + "Pular tudo" opcional |
| `FirstRunChecklistCard` | "Primeiros passos" no Hoje: 2 marcos com progresso e dismiss; Health Connect separado por divisor com selo "Opcional" (nunca fecha o setup); 2/2 vira linha de fechamento |
| `FirstRunTipCard` | dica contextual única armada por sucesso real, dismissível, com ação opcional; nunca sobre o tour aberto |
| `McBottomBar` | Pílula flutuante de vidro líquido (ADR 0096, revisão de 25/12/2026): 5 destinos, margem 12 dp lateral e inferior + `navigationBarsPadding`, largura máx. 480 dp, 56 dp mínimos (padding vertical 6/6 dp), raio pílula, blur 18 dp/refração 0,6/rim 1 dp/tint `surfaceElevated` 68% dark ou 72% light, sem divisória/sombra, alvos ≥48 dp, labels `maxLines=2` em `textSecondary` (selecionado `textPrimary`, ícone `onAccent` em cápsula lima 48×30); cresce em 200%; expõe `LocalBottomBarClearance`; revisão plena de acessibilidade adiada para reavaliação futura |

**Lista de Corridas.** Padrão de tela, não um componente compartilhado: cada mês é um `McCard` recolhível (alvo de 48 dp, `heading` + `stateDescription`) com resumo `N corridas · X km` e linhas compactas dentro do cartão. A linha tem bloco de data (dia + dia da semana), distância, hora/duração e ritmo tabular; FC, cadência e fontes ficam no detalhe. O mês mais recente abre por padrão; quando ele tem menos de 3 corridas, o mês anterior também abre. O mês aberto mostra até 10 corridas antes de “Ver mais N corridas” (ação neutra em `textSecondary`). Imports concluídos ficam numa linha neutra de 48 dp no rodapé; falhas/pendências continuam visíveis em card. O topo explica a origem do arquivo e a privacidade (“Importe a corrida exportada pelo seu relógio ou app (FIT, TCX ou GPX). Tudo é lido no aparelho, sem enviar dados para a nuvem.”) e mantém CTA de 48 dp.

### 7.2 Estados

Todo componente interativo define: default, pressed, focused, disabled, loading, error. Todo dado remoto define: loading, empty, error, success, stale (com timestamp).

### 7.3 Campos de data e duração

**Distância de prova (ADR 0095).** O campo usa `OutlinedTextField` numérico com sufixo `km`, teclado decimal, placeholder `Ex.: 15` e erro inline (“Informe uma distância entre 1 e 42,2 km.” / “Use até uma casa decimal (ex.: 15 ou 15,5).”). Atalhos `FilterChip` compactos (`5`, `10`, `21,1`, `42,2`, alvo mínimo 48 dp) preenchem o campo e ficam selecionados só quando o valor corresponde; digitar um valor custom não seleciona nenhum. Rótulos de exibição são sempre numéricos em km (`21,1 km`, `42,2 km`), com vírgula decimal pt-BR.

**Diálogo de prova (revisão 2.13).** “Salvar” é `McPrimaryButton` (preenchido em lima, raio 16 dp, `race-save`) e “Cancelar” é `McTextButton` neutro (`race-cancel`), ambos ≥ 48 dp e nesta ordem; o conteúdo fica em coluna com `verticalScroll` para continuar alcançável com teclado ou fonte 200% em 360 dp. O campo de data mantém `DateMask`/`DateVisualTransformation` e ganha ícone de calendário (`race-date-picker-open`) que abre `DatePickerDialog` (Material 3, sem dependência nova), pré-preenchido com a data do campo ou com hoje; ao confirmar, grava os dígitos `ddMMaaaa` no campo e limpa o erro. A conversão usa `LocalDate` ↔ millis UTC do picker (`DatePickerMillis.kt`), nunca o fuso do aparelho. O aviso de tempo é “Formato mm:ss”/“Formato h:mm:ss”, mantendo a tag `*-mask`.

Regra normativa para **todo** campo de data, hora ou duração do app
(onboarding, perfil, prova, calibração e qualquer tela futura).

**Princípios**

1. **O estado guarda o dado, não a máscara.** Data persiste como `LocalDate`/ISO
   `uuuu-MM-dd`; o campo guarda apenas os dígitos crus. Hora/duração persiste como
   segundos inteiros; o campo guarda os segmentos numéricos. Nunca armazenar
   `dd/mm/aaaa` ou `mm:ss` como valor de domínio.
2. **A máscara é visual.** Barras e dois-pontos são desenhados por
   `VisualTransformation`/segmentos estáticos e mapeados com `OffsetMapping`.
   Digitar, apagar ou editar no meio não pode reordenar dígitos nem prender o cursor.
3. **Nunca exigir separador digitado.** O usuário digita só números; a interface
   insere `/` e `:`.
4. **Unidade explícita em duração.** Se o campo aceita minutos ou horas, o usuário
   escolhe primeiro (`Minutos` × `Horas`), vê a máscara vigente (`mm:ss` ×
   `h:mm:ss`) e a troca de unidade converte o valor atual. Não usar placeholder
   ambíguo como “mm:ss ou h:mm:ss”.
5. **Opcional é vazio, não zero.** Campo opcional vazio produz `null`; zero não é
   um alvo válido. Ausência não vira `00:00`.
6. **Validação antes de salvar.** Data precisa existir no calendário (rejeitar
   `31/02`), minutos/segundos ficam em `0..59` quando a unidade é hora, e um alvo
   de tempo precisa ser `> 0`. Mensagem de erro diz o formato esperado e o limite.
7. **Acessibilidade.** Label visível, `contentDescription`/TalkBack por segmento,
   alvo ≥ 48 dp, fonte a 200% sem corte, teclado numérico e ordem de foco natural
   (dia → mês → ano; horas → minutos → segundos).

**Data (`dd/mm/aaaa`)**

- Estado: `TextFieldValue` com até 8 dígitos crus e seleção preservada; a
  transformação visual insere as barras.
- Placeholder: `dd/mm/aaaa`; label inclui a unidade (`Data de nascimento`,
  `Data da prova`).
- Mínimo/máximo: data de nascimento no passado e compatível com a idade; data de
  prova pode ser futura ou passada conforme a regra da tela; calibração não aceita
  futuro.
- Teste obrigatório: digitar `14032027` mostra `14/03/2027`; editar no meio,
  apagar sobre a barra e colar com barras não reordena os dígitos.

**Duração/tempo alvo (`mm:ss` × `h:mm:ss`)**

- Estado: `TargetTimeParts` (horas, minutos, segundos) + `TargetTimeUnit`;
  conversão pura para segundos no save.
- `Minutos`: minutos de 1 a 3 dígitos e segundos de 2 dígitos; aceita mais de 59
  minutos (`60:00`, `90:30`).
- `Horas`: horas de 1 a 2 dígitos, minutos e segundos de 2 dígitos (`1:00:00`,
  `1:02:03`).
- Trocar a unidade converte o valor (`90:30` ↔ `1:30:30`); valor inválido é
  limpo, não convertido pela metade.
- O campo é opcional quando a regra permitir; `0:00` continua inválido.
- Teste obrigatório: digitar segmento a segmento, trocar unidade, rejeitar
  `segundos = 60`, testar vazio e 200% de fonte.

**Inventário atual**

| Superfície | Campo | Estado |
|---|---|---|
| Onboarding | Data de nascimento | Conforme (`DateMask` + `DateVisualTransformation` em `ui/common`) |
| Onboarding | Data da prova (meta legada) | Conforme (`DateMask` + `DateVisualTransformation` em `ui/common`) |
| Onboarding | Tempo alvo (meta legada) | Conforme (`TargetTimeField` + `TargetTimeParts`) |
| Perfil | Card Prova — data | Conforme (`DateMask` + `DateVisualTransformation` + ícone/`DatePickerDialog` em `ui/common`) |
| Perfil | Card Prova — tempo alvo | Conforme (`TargetTimeField` + `TargetTimeParts`) |
| Calibração | Data da prova/teste | Conforme (`DateMask` + `DateVisualTransformation` em `ui/common`) |
| Calibração | Tempo do esforço | Conforme (`TargetTimeField` + `TargetTimeParts`) |
| Qualquer campo novo | Data/hora/duração | Obrigatório seguir esta seção antes do merge |

**Leitura read-only da referência da prova (ADR 0032)**

- O card da prova pode exibir pace médio, faixa ±3% e passagens por km derivados de
  `targetTimeSec`. **Não é campo de entrada** e não usa máscara.
- Números tabulares, unidade em cada valor (`5:00/km`, `4:51–5:09/km`), TalkBack e
  contraste AA; o CTA “Ver passagens por km” tem alvo ≥ 48 dp e o diálogo é rolável.
- Nota fixa: `Referência da meta, não prescrição nem garantia.` Nunca chamar de
  “pace prescrito”, “alvo de treino” ou “previsão”.
- Sem `targetTimeSec`, o bloco não aparece; nada é inventado.

**Checklist de migração (U-13, concluído em 11/11/2026)**

- [x] Extrair a máscara de data para `ui/common` e reutilizar no onboarding,
      Perfil e Calibração (uma única implementação em `ui/common/DateMask.kt`).
- [x] Migrar o tempo alvo do onboarding para o mesmo seletor de unidade.
- [x] Migrar data e tempo da Calibração.
- [x] Adicionar testes unitários de máscara/parse/conversão e Compose de digitação,
      edição no meio, erro, vazio, 200% e tema claro/escuro.
- [x] Atualizar goldens das telas afetadas (`calibration-*` e novo `onboarding-goal-dark`).

## 8. Data visualization

### 8.1 Regras

1. **Uma pergunta por gráfico.** Cada chart responde a uma pergunta clara.
2. **Eixos com unidade.** Pace invertido (mais rápido para cima), tempo em mm:ss, distância em km.
3. **Nada de pizza.** Distribuição = barra empilhada, anel ou barras.
4. **Downsampling.** No máximo 1 ponto por 2 dp de largura; nunca renderizar 10 mil pontos.
5. **Tooltip** com data, valor, zona e fonte.
6. **Cores com significado fixo.** Lima = ação; coral = FC; zonas = escala fixa.
7. **Nunca cor sozinha.** Rótulo, forma ou padrão.
8. **Acessibilidade.** Cada gráfico tem `contentDescription` com resumo e opção "ver tabela".
9. **Contexto.** Linha de referência (limiar, média 30d, meta) quando ajudam.
10. **Sem 3D, sem gradientes enganosos, sem eixos truncados sem aviso.**
11. **Lacuna é lacuna.** Dia sem medição não vira zero nem linha reta entre pontos; a série quebra.
12. **Eixo dinâmico pede aviso.** Quando o eixo começa perto dos dados para mostrar a variação
    (FC de repouso, HRV, economia), uma nota **logo abaixo do gráfico** diz “Escala ampliada (X a Y
    unidade) para destacar diferenças pequenas”; o eixo carrega a unidade. Sono e SpO₂ usam faixas
    fixas com alvo.
13. **Zero não é dado em barras.** Um dia/período sem carga usa slot vazio (espaço reservado com
    rótulo), nunca barra ou traço de 2 dp; um marcador de “hoje/atual” é label, ponto ou underline,
    separado do dado — nunca uma barra colorida mínima que pareça aba selecionada. Toda barra de
    dado tem valor direto ou está no `contentDescription`; a unidade aparece na leitura do gráfico.

### 8.2 Gráficos por tela

| Tela | Gráfico | Pergunta |
|---|---|---|
| Hoje | Gauge de prontidão | "Como estou hoje?" |
| Hoje | Carga por dia da semana (barras 7 dias) | "Como a carga se distribui na semana?" |
| Hoje | Iniciar/Trocar treino | "O que faço agora?" |
| Hoje | Explicação do treino | "Por que este treino?" |
| Check-in | Histórico Hooper | "Como estive?" |
| Hoje | Mini PMC (7d) | "Estou acumulando carga?" |
| Atividade | Pace × FC × tempo | "Como foi o esforço?" |
| Atividade | Story do treino | "Quero compartilhar?" |
| Atividade | Zonas empilhadas | "Onde passei o tempo?" |
| Atividade | Splits | "Onde quebrou?" |
| Tendências | PMC (CTL/ATL/TSB) | "Estou evoluindo sem estourar?" |
| Tendências | Volume semanal | "Minha consistência?" |
| Tendências | Conclusão do plano | "Estou seguindo o plano?" |
| Tendências | Distribuição 80/20 | "Estou no equilíbrio?" |
| Tendências | Pace @ FC (eficiência) | "Fiquei mais eficiente?" |
| Tendências | Recordes | "Qual foi meu melhor esforço?" |
| Tendências | Heatmap de consistência | "Mantive o hábito?" |
| Tendências → Comparar períodos | Evolução mensal (barras por métrica; A/B destacados) | "O que mudou entre A e B?" |
| Tendências → Comparar períodos | Economia por mês (linha rua × esteira, escala ampliada) | "Como a economia se moveu?" |
| Saúde | Sono, FC de repouso, HRV e SpO₂ | "Como estou recuperando?" |
| Saúde | Histórico de prontidão | "Como evoluí nos últimos dias?" |

Gráfico de carga por dia (Hoje): componente custom (`WeeklyLoadChart`), não `McBarChart` — com
dias vazios o Vico corta o domínio de x e some com os rótulos das pontas. Contrato: linha de
leitura com a unidade (“em km”), valor direto sobre cada barra com `tnum`, slot vazio para dia sem
carga, label “Hoje” como marcador, estado vazio para a semana toda zerada e um único
`contentDescription` com os valores diários. Em fontes grandes, os rótulos do gráfico têm tamanho
visual limitado (~14–15 sp) para caber no slot; os valores completos ficam na descrição.

### 8.3 Paleta de séries

Ordem para séries categóricas: lima (destaque), coral, lavanda, ciano, azul, âmbar. Em gráficos com mais de 4 séries, usar linha + label direto; não confiar na cor.

## 9. Movimento e háptica

| Token | Duração | Uso |
|---|---|---|
| `motion/fast` | 160 ms | Chips, toggles |
| `motion/base` | 220 ms | Transições de card, sheets |
| `motion/slow` | 320 ms | Entrada de tela, gauge |
| `motion/spring` | — | Cards e bottom sheets (damping 0.85, stiffness 380) |

- Respeitar `Settings.Global.ANIMATOR_DURATION_SCALE` e redução de movimento.
- Haptics: leve em seleção, médio em concluir check-in, nenhum em scroll.
- Sem animação de números que impeça leitura; contar de forma suave só no primeiro carregamento.

## 10. Acessibilidade

- Contraste mínimo **4.5:1** para texto e **3:1** para ícones/linhas.
- Suporte a fonte do sistema até 200%; layouts não podem cortar métricas. Com `fontScale >= 1.5`, grades de 3–4 métricas (detalhe da corrida), a tabela de trechos, o comparativo planejado × executado e o card de prontidão (medidor + sinais) empilham em linhas; a lista de corridas usa linhas compactas e quebra as métricas em mais de uma linha quando necessário; a barra inferior cresce e usa labels de até 2 linhas. Em Comparar períodos, cada linha A×B empilha A e B em linhas separadas e os chips quebram em `FlowRow` sem corte.
- TalkBack: cada gráfico tem descrição; cada card tem `contentDescription` agrupado.
- Alvos de toque ≥ 48×48 dp.
- Não usar apenas cor para status; incluir ícone/texto.
- Foco visível com anel de 2 dp `accent/lime`.
- Na bottom bar de vidro, ícones/labels não selecionados usam `textSecondary` sobre tint ≥68% para manter contraste AA sobre o conteúdo desfocado; alvos de 48 dp e labels de até 2 linhas são preservados.
- Textos em pt-BR claros, sem jargão não explicado.

## 11. Blueprints de tela

Barra inferior: **Hoje · Corridas · Coach · Tendências · Saúde**. Os cinco
destinos são de conteúdo e ficam numa pílula flutuante de vidro líquido que
sobrepõe o conteúdo (que rola atrás com `LocalBottomBarClearance`); o Perfil
fica fora da barra, acessível pelo avatar no Hoje e pela engrenagem global, e
concentra identidade, calibração, exportação e ajuda.

### Hoje

```
[ Bom dia, Rafael ]                     [avatar]
[ Ter, 27 de outubro · Natal ]

[ Clima: Previsão 18h · 31 °C · sensação 35 °C ]
[ Open-Meteo · coleta 15:20 ]

[ HeroCard: Prontidão 72 · Alta · confiança média ]
[ Gauge 220° ]  Sono 9h13 / Variabilidade média · 7 noites / FC estável
[ (check-in pendente) pill "Check-in pendente" no cabeçalho + bloco accent: "Falta o check-in de hoje" / "Responda 4 perguntas para ajustar o treino." / botão secundário "Fazer check-in" ]
[ (sem dados) bloco accent: "Sem dados" / "Ainda não há check-in ou métricas de recuperação hoje." / botão secundário "Fazer check-in" ]
[ "Por que esta prontidão?" ]
[ "Ver recuperação" → aba Saúde ]

[ Próximo treino ]
[ Fácil Z2 · 40 min · 6,5 km ]
[ Pace 7:40–8:20/km · FC 145–160 ]
[ Iniciar (primária) + Trocar (secundária) ]
[ Como executar · Já corri (terciárias neutras; Já corri abre o diálogo com confirmação) ]
[ Por quê (tocável; abre a explicação) ]

[ Check-in pendente · "Fazer" ]       ← só enquanto pendente: logo após o treino, antes do contexto semanal

[ Plano da semana · próxima semana · carga da semana ]

[ Check-in concluído · "Revisar" ]    ← só depois de feito: revisão secundária no rodapé

[ Última atividade: 5,11 km · 30:59 · Z5 ]
```

**Hierarquia do check-in no Hoje (revisão 26/12/2026).** Com o check-in do dia pendente, o card de prontidão mostra no cabeçalho a pill “Check-in pendente” (`readiness-checkin-status`, `McCompactPill` em `accentSoft` com texto `textPrimary`) e um bloco de ação em `accentSoft` com borda `accent` sutil e cantos 20 dp (`readiness-checkin-pending`): ícone de prancheta, título “Falta o check-in de hoje” (`heading`), corpo “Responda 4 perguntas para ajustar o treino.” e `McSecondaryButton` de largura total “Fazer check-in” (`readiness-checkin-action`, 48 dp); um `McDivider` separa o bloco dos links neutros “Por que esta prontidão?”/“Ver recuperação” (seta + `textSecondary`, 48 dp). O estado sem nenhum dado usa o mesmo bloco com título “Sem dados”, o texto “Ainda não há check-in ou métricas de recuperação hoje.” e o botão `readiness-check-in`; a pill marca o estado no cabeçalho e o bloco concentra a ação. Com check-in salvo, pill e bloco somem e o card volta ao layout anterior (gauge/sinais + links). O `ExplanationSheet` (“Por que esta prontidão?” e o bloqueio de qualidade por check-in ausente no “Por quê?” do treino) continua com o link neutro “Fazer check-in →” (`explanation-checkin`), que fecha o sheet e abre o check-in. O card “Check-in de hoje” pendente (`ACCENT`, “Fazer”) permanece logo depois do treino (ou do dia de prova) e antes de “Plano da semana”; o concluído (`INSET` neutro, ícone de sucesso, “Revisar”) permanece no rodapé, depois da carga semanal e antes da última atividade. “Iniciar” continua sendo a única CTA primária preenchida em lima; o bloco novo usa botão secundário contornado, nunca uma segunda primária. Goldens `today-checkin-pending-{dark,light,narrow-200-dark}` (revisados visualmente em 26/12/2026).

O card de clima só existe com o opt-in ligado. Ele mostra a hora-alvo da previsão, temperatura e sensação disponíveis, coleta e atribuição “Open-Meteo”; sem temperatura/sensação vira “Sem previsão agora.” e nunca mostra `0`. Cache com mais de 3 h continua visível com “pode estar desatualizada”. A fonte não usa ícone de sol fixo ao lado da cidade: cidade e previsão são textos separados, e o TalkBack lê a frase inteira. Em 200% a linha data/cidade empilha e o card quebra em linhas, sem corte.

**Override de esteira do dia (UX-HOJE-21, 16/12/2026).** O card de clima é só contexto e não contém controle de treino. Quando a previsão é `HOT` sem check-in salvo, o perfil tem acesso a esteira e o dia não é descanso nem está concluído/encerrado, o card “Treino de hoje” mostra, após o bloco POR QUÊ e separado por `McDivider`, o switch “Correr na esteira hoje” (`Role.Switch`, alvo ≥ 48 dp, estado ligado/desligado anunciado pelo TalkBack, textos mesclados no nó acessível). Desligado, a legenda diz a hora da previsão e a consequência (“Calor previsto às 18h: o ajuste de calor será aplicado ao treino de hoje. Ative se for correr na esteira.”); ligado, os alvos do card refletem a supressão do ajuste da previsão e a legenda diz “Ajuste de calor da previsão não aplicado ao treino de hoje. Seu check-in continua valendo.” O controle nunca aparece como botão-texto solto no topo da Hoje, nunca muda o check-in e some em dia concluído/encerrado.

Na prontidão, cada sinal ocupa duas linhas (rótulo e valor + hint curto). O rótulo usa `maxLines = 1` com ellipsis e nunca quebra no meio da palavra; o hint só aparece quando acrescenta contexto (ex.: “abaixo de 6 h”, “7 noites”, “média mensal”).

No plano da semana, o cabeçalho mostra “PLANO DA SEMANA” e o intervalo de datas da semana (`CycleOverviewFormat.weekRange`, ex.: “22–28 dez”); fase/contexto (“Recuperação”) e status de ajuste (“Ajustado”) ficam numa segunda linha em `FlowRow` com `McCompactPill` de uma linha e `softWrap=false` (nunca “Ajus”/“tado”): só “Ajustado” usa o preenchimento âmbar principal, enquanto “Recuperação” é discreto/neutro. A projeção do ciclo é contexto, não chip selecionável: ponto/status + contagem neutra (“Prova atualizada”, “Prova em 2 semanas”) e o link “Ver caminho até a prova →”. A semana inteira aparece em 7 linhas (segunda a domingo): cada sessão ocupa uma linha (dia · título · duração), dia sem sessão mostra “Descanso” discreto em `textTertiary`, e um dia de descanso prescrito não repete “Descanso prescrito” nem mostra duração “—”; a linha de mudança (“Era Recuperação: fácil e curto · 20 min”) permanece. No estado compacto, um dia DONE com nota de aderência (ADR 0111) já mostra as estrelas (`McStarRating` 16 dp abaixo do título) e a nota no nó mesclado, sem exigir expandir “Ver semana”; somente dias DONE com estrelas as exibem. O resumo vem separado por `McDivider` + overline “RESUMO DA SEMANA”, com datas em pt-BR (nunca ISO) e preview truncado em fim de frase/palavra (função testada), com “Ver resumo completo”/“Ver menos” de 48 dp. No rodapé, navegação usa seta + `textSecondary` (“Por que este plano?”, “Ver o que mudou”), ações no lugar não têm seta (`Ver resumo completo`, `Replanejar semana` em lima, `Ajustar dias` neutro), todas com 48 dp; “Ver o que mudou” é o diff persistido e não se confunde com o resumo. Sem corrida na semana, o card de carga mostra a mensagem e o atalho, sem 0/0/0.

**Oferta de menor impacto e aviso no Hoje (revisão 2.13).** “Iniciar” é a única CTA primária preenchida em lima da tela/área de decisão; “Trocar” é secundária e “Como executar”/“Já corri” são terciárias neutras (`textSecondary`). A oferta opcional fica após a rationale, separada por `McDivider`: “Caminhar hoje” é `McSecondaryButton` (outline, sem lima) e “Manter corrida” é `McTextButton` neutra sem seta, mantendo a copy “Correr como prescrito continua valendo.”; os dois textos da oferta ficam em dois parágrafos curtos. O aviso de conclusão/atualização (“Plano atualizado: nova versão do coach.”) vira bloco inline com `surfaceInset`, borda sutil, ícone de informação, `liveRegion` educada e “Entendi” neutro de 48 dp — nunca texto solto parecendo legenda dos botões. Com `fontScale >= 1.5`, as métricas do treino e a dupla de ações empilham em largura total para nenhuma palavra/CTA quebrar no meio.

O sheet **“Dias desta semana”** (“Ajustar dias”, UX-DIAS-01) mantém as ações fora da área rolável: um `McDivider` separa o corpo (título, introdução, dias do longão e do forte, prévia) do rodapé fixo com “Ver sugestão” (`McPrimaryButton`, 56 dp, largura total) e “Cancelar” (`McTextButton` de 48 dp, à direita). Quando a semana já está assim, o aviso “A semana já está assim.” fica no rodapé, acima da primária desabilitada — nunca abaixo da dobra. A introdução diz que a mudança vale só para esta semana, como alterar o padrão no perfil e que só aparecem os dias da disponibilidade; um caption lembra que os minutos são o tempo livre do dia e que a sessão pode ser mais curta. Cada chip mostra **dia + tempo livre** (“Sáb · 60 min livres”); quando o dia não pode receber a sessão, o próprio chip mostra o motivo (“é hoje”, “já passou”, “dia do longão”, “ao lado do longão”, “dia do forte”, “ao lado do forte”, “máx. 2 dias”) e o TalkBack lê a frase completa. O confronto longão × forte é bloqueado nos dois sentidos já na seleção; a validação do replanner continua como rede de segurança. A seleção ganha um check (não só cor), o título do sheet e os títulos dos grupos são `heading`, o erro usa 14 sp com `liveRegion` educada e a prévia mostra o delta (“+ sábado” / “sem sexta-feira”) em vez de repetir o dia atual; os grupos respiram 12 dp antes do título e o rodapé fecha com “Nada é aplicado antes de você confirmar.”.

**Fluxo explícito de replanejamento (UX-REPLAN-01, 15/12/2026):** “Mudar treino de dia”, “Dias desta semana” e “Replanejar semana” nunca fecham o sheet para revelar um card escondido abaixo do plano. O sheet permanece aberto e muda de etapa no lugar: seleção → “Gerando sugestão…” (primária com `loading`, seleção travada, `liveRegion` educada) → revisão “Sugestão pronta” com `ReplanSuggestionCard` (sem o menu de supressão automática), ações “Ajustar a semana”, “Agora não” e, nos sheets de seleção, “Escolher outro dia” para voltar preservando a escolha. Recusa ou `NoChange` ficam como erro inline no próprio sheet (14 sp, `danger`, `liveRegion`), com a seleção preservada para corrigir e tentar de novo; o eixo `explicitResultId` do `ReplanUiState` liga o resultado ao pedido que abriu o fluxo, sem confundir com sugestão automática antiga. O aceite fecha o sheet e confirma com snackbar visível na posição de rolagem em que o usuário está (mantendo o card de mensagem e “Cancelar antecipação” no plano); se o usuário fechar o sheet durante a avaliação, o resultado vira snackbar “Sugestão pronta.” com ação “Ver” (ou a mensagem de recusa). A prévia de antecipação (ADR 0086) troca a nota fixa “O treino de hoje não muda…” por “O dia de origem vira descanso. Sessões já feitas ficam intactas.” e o card mantém confiança, diff e ações no próprio `ReplanSuggestionCard`. Títulos de estado são `heading` + `liveRegion`, “Ver sugestão” mantém 48 dp e `McPrimaryButton` de 56 dp; os goldens `move-session-review-{dark,light}` cobrem a revisão.

### Atividade

```
[ Voltar ] [ Corrida do empreendedor ] [ ... ]
[ 5,11 km ] [ 30:59 ] [ 6:04/km ]
[ FC 181/187 ] [ Cadência 188 ] [ Potência 322 W ]

[ Gráfico pace × FC × tempo ]
[ Zonas empilhadas ]
[ Splits por km ]
[ Mapa / elevação ]
[ O que aprendemos: "Ritmo de prova forte; sua média ficou 97% da LTHR." ]
```

### Tendências

```
[ PMC: CTL, ATL, TSB ]
[ Filtro: 6 / 12 / 26 semanas ]
[ Volume semanal ]
[ Conclusão do plano ]
[ Distribuição 80/20 ]
[ Pace @ FC (eficiência) ]
[ Consistência (heatmap) ]
[ Recordes ]
[ Compare seus períodos → ]  ← card de entrada no topo, acima da carga
```

### Comparar períodos (rota secundária de Tendências, ADR 0098)

```
[ ← Tendências ]
[ EVOLUÇÃO · Comparar períodos ]
[ Período A (base) | Período B (comparado) ]  ← cards de mês, 2 colunas (empilham com fonte ≥1,5), toque abre sheet; mês do outro slot desabilitado e meses sem corridas marcados
[ Desde o início ] [ Mês a mês ]  ← presets, chips 48 dp (“Mês a mês” desabilitado quando duplicaria o par)
[ aviso de mês em andamento / estreia, quando houver ]
[ Hero: distância de B · pill neutro (sem % bruto em mês parcial; semanal quando confiável) ]
[ Resumo: até 3 frases factuais só com métricas comparáveis ]
[ Evolução mensal: chips Distância/Tempo/Corridas/FC média
  barras desde zero (FC em pontos/linha com eixo declarado) · legenda A/B nas barras · janela de até 24 meses ]
[ Quanto você correu: distância, tempo, corridas, dias ativos,
  distância/semana, maior corrida · linhas A×B + delta neutro ]
[ Como foi o esforço: FC média; blocos RUA e ESTEIRA
  com ritmo médio e economia (m/batimento), cobertura e piso de 3 corridas ]
[ Economia por mês: linhas Rua × Esteira, lacunas reais, escala ampliada ]
[ Como ler estes números ]  ← sheet de ajuda
[ rodapé: números descritivos, diferença não calculada sem dado ]
```

Sem barra inferior; a navegação é a seta “Voltar”. Sem gráfico de pizza, sem dois eixos
no mesmo gráfico e sem julgamento de cor: A é lavanda, B é lima no escuro e `accentText`
no claro — essas cores são só dos períodos; na economia, rua é azul e esteira é ciano.
Cada gráfico responde uma pergunta e traz descrição completa no TalkBack; os
valores de cada linha A×B são lidos como uma frase única. A rota não toca no motor nem no
Coach Livre.

### Saúde

```
[ SAÚDE ]
[ Seus dados de saúde ]
[ feedback único · erro do HC / corridas / CSV, quando houver ]
[ frescor: “Os dados de hoje ainda não chegaram” (WARNING, ação “Atualizar
  agora”) / “Sincronizando...” (INFO) / só a caption de última leitura
  quando o dado de hoje já chegou ]
[ cabeçalho enxuto: “Como seu corpo chegou” · pill “N dias com dados” ]
[ Período 7 / 30 / 60 dias ← McSegmentedControl, role RadioButton ]
[ Sono ] [ FC de repouso ] [ HRV ] [ SpO₂ ] ← 4 cards sempre, nesta ordem;
  sem pontos no período: cabeçalho + “Sem medição neste período” (sem
  gráfico/tabela); delta zero vira caption “sem mudança”, senão pill
  “vs. base ±x” quando houver baseline
[ Fontes de dados: Health Connect (pill só “Conectado”/“Ainda não
  conectado” + checklist Sono/FC de repouso/HRV/SpO₂ concedida-pendente) /
  Corridas (passos ① ligar ② autorizar ③ histórico opcional ④ sincronizar,
  rodapé de última sincronização) / CSV (erros como contagem expansível
  dentro do card) ]
[ linha única do que já está salvo ]
```

Sem dados carregados o lugar dos gráficos é um `CircularProgressIndicator`
de 24 dp em accent, centrado (não há `McSkeleton`); carregado e vazio, um
`McCallout` INFO sem ação — nunca ação primária lima concorrendo com a
seção. Quando desconectado ou sem dados, Fontes sobe antes dos gráficos.
Uma primária por seção: só o card do Health Connect tem `McPrimaryButton`
(“Atualizar agora”/“Conectar”, com `loading=` ao sincronizar); corridas e
CSV usam `McSecondaryButton`. Mapa de cores por métrica, série e
referência: Sono `lavender`, FC de repouso `coral`, HRV `cyan`, SpO₂
`blue` (as referências de sono ficam em `success`). A aba Saúde continua
destino principal, sem seta de voltar aqui; o status resumido e a última
leitura no Perfil não mudam. A ausência de um dia continua sendo lacuna,
nunca zero. O aviso de frescor é informativo e desaparece sozinho quando
o dado do dia chega; “Abrir Health Connect” é secundário e não compete
com “Atualizar agora”.

### Coach — Coach Livre chat-first (atrás de `COACH_LOCAL_ROUTING`)

```
[ C Coach · Coach no aparelho ]              [i] [gear]
[ Apagar conversa ]                                  (fim, com confirmação)
[ Hoje | Ontem | dd/MM/uuuu ]
[ bolha do usuário (lima, à direita) + hora discreta ]
[ bolha do Coach (surfaceElevated, markdown leve) + hora ]
[ Dados usados nesta resposta ▸  (fechado por padrão) ]
[ Resumo da conversa (contexto quieto, nunca fala) ]
[ linha ao vivo: Preparando… / Consultando <ferramenta amigável>… /
  streaming / Cancelado + Tentar de novo / erro tipado + Tentar de novo ]
[ chips: Minha semana · Semana passada · Última corrida ·
  Treino de hoje · Minha evolução · Ajustar semana ]
[ Digite sua mensagem… (1–4 linhas) ]        [enviar 48 dp | parar 48 dp]
```

Revisão 2.17 (ADR 0097 §2.9; plano v0.3 §7 CL-06): a resposta livre pode vir
acompanhada de um anexo determinístico sob a bolha (última corrida, briefing
de hoje, explicação/revisão da semana, progresso), reusando os cards e
rótulos legados em modo somente-determinístico — sem narrativa do card, sem
segundo “Dados usados” e sem o modelo gerar número do anexo. O matcher é
conservador e só anexa (nunca porteira): quick prompts fixos casam sempre,
equivalentes livres claros casam, outro tema ou ambiguidade não anexam nada.
Estados carregando/vazio/erro são quietos e honestos (retry de 48 dp só
recarrega o anexo); cancelar ou errar a resposta limpa o anexo.

Revisão 2.16 (ADR 0097 §2.9; plano v0.3 §7 CL-07): com a flag ligada, a pilha
de cards de relatório sai da tela principal e a conversa contínua ocupa a
aba; a flag desligada renderiza a tela legada intacta. Resposta longa nunca
é fatiada em bolhas de 160 caracteres; “Dados usados” lista só o trace
fechado (ferramenta amigável + contagem tabular + bucket `MM/yyyy`), com
nota de truncamento quando houve. Quick prompts apenas enviam texto natural
fixo; “Ajustar semana” abre os sheets determinísticos existentes
(`ReplanController`, confirmação/diff/undo) — nenhuma escrita pelo modelo.
Vazio mostra a saudação determinística com o nome do perfil (ausente →
“Oi!”, nunca placeholder) e atalhos Hoje/Tendências; Corridas/Saúde/Dados
seguem pela barra inferior e pelo Perfil. TalkBack: semântica de mensagem
mesclada, `liveRegion` polida só em ferramenta/conclusão/erro (nunca por
token), alvos de 48 dp, 200% sem corte (golden dedicado).

### Importar

```
[ Arraste ou selecione FIT, TCX, GPX ]
[ Últimos imports + status ]
[ Deduplicação: "1 substituída (FIT > GPX)" ]
[ Erros com detalhes ]
```

### Perfil (revisão 30/12/2026)

- **Cabeçalho:** “Editar perfil” é `McTextButton` neutro com seta (`textSecondary`, 48 dp) ao lado do overline “PERFIL”, não mais uma primária no rodapé; a tela mantém uma única CTA primária preenchida em lima, “Concluir prova” no card Prova.
- **Objetivo × Prova:** o card Objetivo usa “Tipo de meta”, “Data da meta” (ou “Data da meta (registro)” quando há prova planejada) e “Tempo alvo”; o card Prova usa “Tempo alvo” e o histórico “Tempo alvo: …”. Meta legada sem prova planejada é explicitada no card Prova (“Nenhuma prova planejada ainda…”) sem contradizer o objetivo. Calibração mostra “Última calibração” e origem quando existirem (`null` omite a linha).
- **Prova:** ações terminais (cancelar, não compareceu) só disparam após diálogo de confirmação com `McDangerButton` + “Voltar” neutro; `isApplying` desabilita ações e confirmações. O formulário valida data (obrigatória e futura em relação a `today`, sem `LocalDate.now()`) e tempo em erros inline por campo (`colors.danger`); “Salvar” é primário e o diálogo permanece aberto em erro até `raceSuccessTick` confirmar o salvamento, mostrando o erro dentro do diálogo. O diálogo “Concluir prova” usa seleção com `accentSoft`/borda `accent`/check e confirmação em `McPrimaryButton`.
- **Tokens:** pills em `accentSoft` usam texto `textPrimary` (nunca `accentText`); status do histórico vira `McStatusLabel` neutro; presets de distância usam `McChoiceChip` (tags preservadas); dispensas e navegação neutras usam `McTextButton` em `textSecondary` (seta só em navegação).
- **Lembretes:** seção própria “Lembretes” antes de “Ajuda”, copy dinâmica com horários derivados de `preferredTrainingTimeMinutes` (check-in 30 min antes, treino 15 min antes; legado 18:00/07:00), estado ativo em `McPill` (`accentSoft` + `textPrimary`) e “Abrir configurações” sempre disponível.
- **Insets:** Perfil e Guia aplicam `navigationBarsPadding()`; o Guia soma `LocalBottomBarClearance` ao rodapé da lista. “Abrir Perfil” no Guia navega pela aba Perfil (`navigateToTab`), sem voltar para a tela que abriu o Guia.

## 12. Conteúdo e tom

- **Direto, caloroso, sem julgamento.** "Hoje é dia de fácil" em vez de "Você não deve forçar".
- Explicar termos na primeira aparição.
- Nunca culpar o usuário por treino perdido.
- Números sempre com unidade e contexto.
- Evitar emojis em excesso; no máximo um em saudações.
- pt-BR como idioma inicial; strings externalizadas para i18n futura.

## 13. Implementação

- Tokens em `design/tokens/meucoach.tokens.json` (formato DTCG simplificado).
- Tema Compose em `core/designsystem`: `McTheme` com `darkColorScheme`/`lightColorScheme`, tipografia e shapes.
- Sem dynamic color do Material You; a marca manda.
- Fontes em `core/designsystem/src/main/res/font/` (Geist, Inter, Geist Mono).
- Vico 3.3.1 para line/bar; Canvas para gauge, zone bar e heatmap.
- Cada gráfico tem `contentDescription`; as telas de Tendências e Saúde oferecem tabela ou resumo
  textual quando o gráfico é a única leitura (Saúde tem “Ver tabela” por métrica).
- Componentes têm previews e testes de screenshot (Fase 1).
- Toda tela usa `McScaffold` e tokens; nenhum hexadecimal solto no código.
- `McLiquidGlassSurface` (Haze 2.2.0 — `haze` + `haze-glass`, Apache 2.0) desenha o único vidro do app, a bottom bar: blur 18 dp, refração 0,6/28 dp, rim/outline 1 dp, tint `surfaceElevated` 68% dark ou 72% light, `fallbackColor` `surfaceElevated` 86%/88% e `GlassStyle` derivado de `GlassOptics.regular`; sem `hazeState` (previews/tour) usa fallback sólido translúcido com borda.

## 14. Do / Don't

| Do | Don't |
|---|---|
| Um CTA lima por tela | Vários botões coloridos competindo |
| Números tabulares grandes | Números proporcionais que "dançam" |
| Cards com borda e camadas | Sombras pesadas e cores fora dos tokens |
| Vidro líquido só na bottom bar (ADR 0096) | Vidro fosco em cards, sheets ou conteúdo |
| Gráficos com pergunta clara | Dashboard com 12 gráficos sem hierarquia |
| Coral para FC | Coral em botão de ação |
| Zonas com rótulo | Zonas só por cor |
| Texto claro e curto | Jargão fisiológico sem explicação |
| Movimento funcional | Animação decorativa infinita |

---

## 15. Princípios de conteúdo e comunicação

> Baseado em `docs/COMMUNICATION.md` (§2) e nos princípios do produto (`AGENTS.md` §5, `PRODUCT.md` §5).

1. **Uma pergunta por texto.** Cada texto na UI responde a uma pergunta clara do usuário (`Hoje`: "Como estou?" / `Trends`: "Estou evoluindo sem estourar?" / `Story`: "Quero compartilhar?").
2. **Contexto antes do termo.** Todo termo técnico (`TRIMP`, `ACWR`, `LTHR`, `Z2`) deve ser acompanhado de uma definição simples (`docs/GLOSSARY.md`). Se não há contexto, não aparece sozinho.
3. **Números com unidade e contexto.** Sempre explicar o que o número diz (`Carga crônica (42 dias)`, `Balanço (recuperação)`, `Proporção carga (ACWR)`).
4. **Sem jargão sem explicação.** `TRIMP` → `Carga de treino (baseada em FC)`; `Monotonia` → `Variedade de treino`; `Recorde` → `Seus melhores trechos`; `Qualidade` → `treino forte`; `Pace` → `ritmo`.
5. **Conservador por padrão.** A comunicação reforça que `ACWR > 1,5` é alerta (`nunca meta`), que `TSB < 0` é descanso (`não força`), e que `Pace de limiar` é um limite (`não um alvo diário`).
6. **Acessível.** Contraste AA, fontes escaláveis (`Geist`/`Inter`), alvos de 48 dp, TalkBack (`DESIGN_SYSTEM.md` §10). Os textos devem ser curtos (`≤ 2 linhas` para legendas), claros e sem abreviações obscuras (`FC` é aceito porque é explicado; `TRIMP` não aparece sem contexto).
7. **Auditável.** Os `ruleId` (`R-ACT-01`, `R-PLAN-01`) e `evidenceId` (`EV-...`) continuam no código (`core:domain`) para rastreabilidade (`ADR-0004`), mas a UI traduz para linguagem simples (`docs/COMMUNICATION.md` §3).
8. **Referência sob demanda.** Fonte e ID não competem com a decisão: aparecem no máximo uma vez, colapsados, atrás de `Ver fontes e detalhes técnicos`. Nenhuma tela comum exibe `R-` ou `EV-`.

---

## 16. Acessibilidade e testes

- Contraste mínimo **4.5:1** para texto e **3:1** para linhas (`DESIGN_SYSTEM.md` §3.5, §10).
- Alvos de toque ≥ **48×48 dp** (`DESIGN_SYSTEM.md` §5).
- Todo gráfico tem `contentDescription` (`DESIGN_SYSTEM.md` §8.2).
- Screenshots (`Roborazzi`) atualizados após mudanças visuais (`docs/TESTING.md` §4).
- Cobertura mínima `core:domain`: **≥ 85%** (`docs/TESTING.md` §7).

---

## 17. Referências

- `docs/PRODUCT.md` (visão, usuário 0, métricas)
- `docs/ARCHITECTURE.md` (módulos, dependências, privacidade)
- `docs/SPORTS_SCIENCE.md` (ciência do esporte, evidências)
- `docs/COMMUNICATION.md` (reformulação de textos, princípios de conteúdo)
- `docs/GLOSSARY.md` (definições simples de termos técnicos)
- `docs/adr/0012-story-video.md` (story de treino)
- `docs/adr/0015-story-video-map.md` (mapa real no story)
