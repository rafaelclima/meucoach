# ADR 0095 — Distância de prova customizada e rótulos numéricos

**Status:** Aceito e implementado em 2026-12-22 pelo usuário 0 (direção aprovada em conversa e instrução de seguir com os defaults propostos).
**Data:** 2026-12-22
**Escopo:** evento de prova (`Adicionar prova`/`Editar prova`), modelo/persistência da distância, classificação conservadora das regras de treino e rótulos numéricos em km.
**Relacionados:** ADR 0030 (evento de prova; emendado), ADR 0032 (referência aritmética da meta), ADR 0036 (previsão de prova; emendado), ADR 0037 (recuperação pós-prova; emendado), ADR 0088 (semana da prova; emendado), ADR 0072 (visão de ciclo), ADR 0031 (fingerprint), `SPORTS_SCIENCE.md` §8/§14.

---

## 1. Contexto

O formulário `Adicionar prova` oferecia quatro `FilterChip`s grandes com rótulos mistos (`5 km`, `10 km`, `Meia maratona`, `Maratona`), quebrando em duas linhas e parecendo um bloco de filtros em vez de um campo simples. Além disso, o modelo era um enum fechado (`RaceDistance`) com quatro valores, então o usuário não conseguia registrar provas comuns fora dessa lista, como 7 km ou 15 km. A exibição de “Meia maratona” e “Maratona” por extenso também impedia comparação numérica direta.

As regras do motor dependiam do enum em taper, corte de qualidade, janela de micro-dose, recuperação pós-prova, horizonte do macroplano, forma do `PEAK` e `RACE_PACE`, previsão e planejamento. Permitir distância customizada sem definir como essas regras a tratam criaria números sem base documental.

## 2. Decisão

1. **Distância como valor exato em metros.** `RaceDistance` vira value class sobre metros, aceitando **1,0 a 42,2 km**; a entrada da UI aceita vírgula ou ponto e até uma casa decimal (100 m). Os quatro valores canônicos preservam os metros oficiais: 5.000 m, 10.000 m, 21.097,5 m e 42.195 m. Os atalhos do formulário usam `5`, `10`, `21,1` e `42,2`; `21,1` e `42,2` digitados ou tocados normalizam para as distâncias oficiais exatas. Acima de 42,2 km (ultra) fica fora desta decisão.
2. **Classificação conservadora para as regras.** Novo enum `RaceDistanceClass` (`FIVE_K`, `TEN_K`, `HALF_MARATHON`, `MARATHON`) é derivado por arredondamento para a classe canônica imediatamente acima: `≤ 5 km` → 5K; `> 5` até 10 km (7 km) → 10K; `> 10` até 21,1 km (15 km) → meia maratona; acima de 21,1 km (30 km) → maratona. O limite de 21,1 km (21.100 m) aceita o arredondamento digitado da meia maratona oficial. Toda regra de treino existente passa a ler a classe; nunca encurta janela nem reduz cautela para uma distância custom.
3. **Metros exatos onde o número importa.** Pace médio, faixa, passagens por km, previsão VDOT, auto-conclusão por atividade (90–110%) e rótulos usam a distância exata; o Riegel continua limitado à checagem de faixa entre 5 km e 21,1 km (mesma política do ADR 0036, agora sem enum).
4. **Rótulos numéricos em todo o app.** “Meia maratona” e “Maratona” saem da UI e viram `21,1 km` e `42,2 km` (além de `5 km`, `10 km`, `7 km`, `15 km`, `7,5 km`…). O onboarding mantém as quatro opções canônicas de objetivo do perfil.
5. **UI do campo.** Um único `OutlinedTextField` numérico com sufixo `km`, placeholder `Ex.: 15`, teclado decimal e estado de erro inline; abaixo, uma linha de atalhos compactos com números (`5`, `10`, `21,1`, `42,2`), cada um com alvo de 48 dp. O atalho fica selecionado quando o texto atual corresponde à distância; digitar um valor custom não seleciona nenhum. Erros: fora da faixa (“Informe uma distância entre 1 e 42,2 km.”) ou mais de uma casa decimal (“Use até uma casa decimal (ex.: 15 ou 15,5).”).
6. **Persistência.** Room **v33** (`MIGRATION_32_33`) substitui `race_events.distance` (TEXT enum) por `distanceMeters` (REAL NOT NULL), com backfill dos quatro nomes legados (`FIVE_K` 5000, `TEN_K` 10000, `HALF_MARATHON` 21097.5, `MARATHON` 42195), preservando todas as demais colunas e índices; sem `fallbackToDestructiveMigration`. O export JSON ganha `distanceMeters` aditivo e mantém `distance` derivado para compatibilidade. O hash canônico do plano preserva `FIVE_K`/`TEN_K`/`HALF_MARATHON`/`MARATHON` para as distâncias existentes (goldens intactos); custom usa `CUSTOM_<metros>`.
7. **Projeção de planejamento.** `PlanningGoalResolver` projeta a classe conservadora em `GoalType` e mantém os metros exatos em `targetDistanceM`; fingerprint de perfis existentes não muda.

## 3. Alternativas rejeitadas

- **Manter o enum e adicionar “Outra”:** continuaria limitando 7 km/15 km ou esconderia um campo condicional extra; não resolve o excesso visual.
- **Aceitar metros livres sem classe:** exigiria inventar taper, corte, recuperação e horizonte por distância sem base em `SPORTS_SCIENCE.md`.
- **Criar regras específicas para cada distância custom:** fora do escopo e sem evidência; a classe conservadora reaproveita as regras aprovadas.

## 4. Consequências

- Provas custom passam a existir com regras previsíveis e conservadoras (7 km usa regras de 10K; 15 km, de meia; 30 km, de maratona); a documentação de §8/§14 de `SPORTS_SCIENCE.md` registra a convenção como política de produto `LIMITED`.
- A migração v33 reescreve apenas `race_events` e valida o schema exportado; o export mantém chave legada derivada.
- Ultra (> 42,2 km) e distância custom no objetivo do onboarding ficam para decisão futura.
- O campo de distância não depende de novo componente de design system; usa `OutlinedTextField` + `FilterChip` existentes.

## 5. Critério de aceite

- Adicionar/editar prova aceita 7 km, 15 km, 15,5 km e os atalhos 5/10/21,1/42,2 km com os metros oficiais exatos; rejeita 0, 43, 42,3 e mais de uma casa decimal sem fechar o formulário.
- Card da prova, histórico, Hoje, lembrete e visão de ciclo exibem rótulos numéricos (`21,1 km`, `42,2 km`) e nunca “Meia maratona”/“Maratona”.
- Regras de taper, corte, micro-dose, recuperação, horizonte, `PEAK`, `RACE_PACE` e planejamento seguem a classe conservadora; projeção/previsão usam metros exatos; goldens canônicos e hashes existentes permanecem verdes.
- `MIGRATION_32_33` preserva eventos legados e faz backfill dos quatro valores; cadeia 1→33 e teste dedicado 32→33 verdes.
