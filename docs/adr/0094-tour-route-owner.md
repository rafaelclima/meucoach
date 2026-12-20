# ADR 0094 — Rota `tour` como dona do fluxo de primeiro acesso

**Status:** Aceito em 20/12/2026 pelo usuário 0 (aprovação do `PLANO_TOUR_PRIMEIRO_ACESSO.md` e instrução de seguir) e implementado na mesma sessão (T13).

> **Nota de implementação (20/12/2026):** a primeira vez deixou de ser um overlay montado em `MainContent` sobre o Hoje e passou a ser a rota `tutorial` disparada uma única vez pelo gate (`seen == false` + destino Hoje); telas de ação (check-in, importação, Saúde) são empilhadas por cima da rota e o retorno volta à cena salva em `tourLastScene`. O replay do Perfil usa a mesma rota. O overlay posicionado por rota (`shouldShowFirstRunTutorial`) foi removido.

**Data:** 2026-12-20
**Escopo:** apenas navegação/estado do tour de primeiro acesso. Sem schema Room, sem motor de treino, sem regra fisiológica — o tour continua **somente leitura** (BV-01): nunca gera ou persiste plano, prescrição, sessão ou perfil.
**Relacionados:** `docs/PLANO_TOUR_PRIMEIRO_ACESSO.md` (T07–T13), `docs/GUIA_IMPLEMENTACAO_BOAS_VINDAS.md` (BV-01…BV-11), ADR 0087 (ramo Começo), ADR 0078 (Coach read-only).

---

## 1. Contexto

O tutorial original era um overlay sobreposto ao Hoje em `MeuCoachApp` (`shouldShowFirstRunTutorial(seen, currentRoute)`), montado à parte da `NavHost`, enquanto o replay do Perfil abria a rota `tutorial`. Dois donos para o mesmo fluxo significavam: retorno de telas de ação dependente de uma flag no ViewModel compartilhado, impossibilidade de a segunda camada (spotlights sobre a UI real, Fase 3 do plano) saber se está "dentro" ou "sobre" o tour, e deep link de notificação disputando com o overlay.

## 2. Decisão

1. **A rota `tutorial` é a única dona** do tour — primeira vez e replay. `MainContent` só observa `seen` e, uma vez por instalação não concluída, navega para a rota a partir do Hoje.
2. **Telas de ação empilham por cima da rota** (check-in/import/Saúde/perfil) e `popBackStack` retorna à **cena salva** (`tourLastScene` em `TutorialStore`, restaurada pelo `TutorialViewModel`). Concluir ou pular grava `introDone` + versão 4 e limpa a posição, via caminhos existentes.
3. **Deep link de notificação** durante o tour empilha o destino real por cima normalmente; ao voltar, o tour retoma a cena salva. Nenhum destino novo é criado pelo tour.
4. **Versão nova nunca bloqueia:** quem concluiu v3 continua `seen == true`; o upgrade aparece só como hint no Perfil (comportamento BV-09 preservado).
5. **Spotlights (Fase 3)** serão um overlay dentro do Hoje disparado na conclusão do pager, não uma segunda rota — decisão registrada aqui para T14/T15 não reabrirem a navegação.

## 3. Alternativas rejeitadas

- **Manter o overlay e a rota em paralelo:** dois caminhos de retorno para testar para sempre; foi exatamente a fragilidade que motivou o upgrade.
- **Tour como destino inicial do grafo (`startDestination` condicional):** quebraria o `navigateToTab`/`popUpTo` das abas e o acesso ao Hoje para notificações antes do perfil assentado.
- **Spotlight como rota própria:** cada parada viraria uma entrada na back stack, com foco TalkBack e restauração de processo bem mais frágeis do que um overlay ancorado no Hoje.

## 4. Critério de aceite (T13)

| Caso | Esperado |
|---|---|
| Instalação limpa | Boas-vindas → perfil → tour abre uma vez a partir do Hoje; concluir volta ao Hoje |
| Ação no meio do tour | Check-in/import/Saúde abrem por cima e voltam à cena exata |
| Processo morto no meio | Reabrir restaura a última cena (uma vez); pós-conclusão, nunca mais abre sozinho |
| Pular / voltar do sistema na cena 1 | Grava `seen` + métrica de skip com a cena; não reaparece |
| Replay no Perfil | Mesma rota, cena 0; concluir mantém v4 e não reabre checklist |
| Deep link durante o tour | Destino abre por cima; retorno retoma o tour |

Validação em aparelho limpo faz parte do piloto T21 do plano; até lá, o aceite é coberto pelos testes de UI/ViewModel existentes acrescidos dos casos de cena (T07) e pela matriz de retorno acima revisada manualmente no emulador/aparelho quando o piloto rodar.
