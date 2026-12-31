# Reformulação da comunicação — MeuCoach

**Status:** implementado na Fase 1 — varredura concluída em 2026-11-03
**Data:** 2026-11-02 (atualizado em 2026-12-22)
**Responsável:** planejamento com Rafael (usuário 0)

---

## 1. Problema observado

O usuário 0 (Rafael, iniciante/intermediário, < 1 ano de corrida, 5k ≈ 31 min) não entende boa parte dos textos do app. Termos como:

- `TRIMP`, `rTSS`, `ACWR`, `TSB`, `CTL`, `ATL`, `monotonia`
- `Pace @ FC`, `eficiência (m/batimento)`, `distribuição 80/20`
- `R-ACT-01`, `EV-ABBISS-2008`, `EV-DANIELS-2014`
- `LTHR`, `VDOT`, `Tier A/B/C`, `Deload`, `Taper`
- `Heatmap de consistência`, `Recordes pessoais`

São técnicos demais para alguém que está começando. O app promete "explicar o porquê" (`PRODUCT.md` §1), mas a linguagem atual é de especialista para especialista.

---

## 2. Princípios da nova comunicação

1. **Uma pergunta por texto.** Cada texto deve responder a uma pergunta clara do usuário (ex.: "Como foi o treino?", "O que isso significa para mim?", "O que fazer agora?").
2. **Contexto antes do termo.** Nunca usar um termo técnico sem explicar, em uma frase simples, o que ele significa para o treino do usuário.
3. **Números com unidade e contexto.** Sempre explicar o que o número diz (ex.: "Sua carga subiu 20% — isso é um sinal de alerta, não uma meta").
4. **Sem jargão sem explicação.** Se o termo técnico for essencial (ex.: `ACWR`), citar a regra e a evidência em linguagem simples.
5. **Conservador por padrão.** A comunicação deve reforçar que "sem dados, não aumente carga" (`AGENTS.md` §5), e que números grandes sem contexto são ruído (`PRODUCT.md` §5).
6. **Acessível.** Contraste AA, fontes escaláveis, TalkBack (`DESIGN_SYSTEM.md` §10). Os textos devem ser curtos, claros e sem abreviações obscuras.

---

## 3. Mapeamento de textos críticos (prioridade alta)

### 3.1 Tela Hoje (`TodayScreen` / `TodayViewModel`)

| Texto atual | Problema | Proposta |
|---|---|---|
| `CTL / ATL / TSB` | Siglas sem contexto. | Manter os valores, mas adicionar legenda: `Carga de treino (7 dias)` / `Carga acumulada (42 dias)` / `Balanço de recuperação`. |
| `ACWR > 1,5` | Alerta técnico sem explicação. | `Carga aumentou rápido (7 dias vs 28 dias) — cuidado, não é dia de forçar.` |
| `Monotonia alta` | Termo técnico. | `Treinos repetidos demais — variedade baixa. Isso aumenta risco de lesão.` |
| `Prontidão 72 · Verde` | Sem contexto para o usuário. | `Você está bem para correr (sono, fadiga, FC de repouso).` |
| `Fácil Z2 · 40 min · 6,5 km` | `Z2` é técnico. | `Rodagem · 40 min · 6,5 km` — o nome do treino já é fala de corredor desde 21/11/2026 (decisão do usuário 0: vocabulário único no produto); `Z2` continua explicado no sheet. |

### 3.2 Tela Tendências (`TrendsScreen`)

| Texto atual | Problema | Proposta |
|---|---|---|
| `Distribuição 80/20` | Heurística sem explicação. | `Tempo fácil vs forte — você passou 65% do tempo em intensidade moderada/alta. O ideal é ~80% fácil.` |
| `Pace @ FC (eficiência)` | Termo técnico. | `Seu ritmo melhorou: você corre mais rápido com a mesma frequência cardíaca.` |
| `Consistência (heatmap)` | Sem contexto. | `Dias que você correu — veja se o hábito está firme.` |
| `Recordes pessoais` | Pode criar pressão. | `Seus melhores trechos — apenas para acompanhar evolução.` (sem streak, sem culpa). |

### 3.3 Detalhe da atividade (`ActivityDetailScreen`)

| Texto atual | Problema | Proposta |
|---|---|---|
| `O que aprendemos: "Ritmo de prova forte; sua média ficou 97% da LTHR."` | `LTHR` é técnico. | `O ritmo foi forte (97% do seu limite de esforço). Isso é bom para prova, mas não para treino leve.` |
| `Zonas empilhadas` | Sem explicação de zonas. | `Onde você passou o tempo: leve (Z1-Z2) / moderado (Z3) / forte (Z4-Z5).` |
| `R-ACT-01` / `EV-ABBISS-2008` | IDs de regra/evidência. | Manter no código (auditável), mas na UI mostrar apenas: `Regra: ritmo constante` + `Evidência: estudos mostram que queda > 3% na 2ª metade indica fadiga.` |

### 3.4 Story (`StoryFrameRenderer` / `P3-05`)

| Texto atual | Problema | Proposta |
|---|---|---|
| `MEUCOACH` (header) | Sem contexto. | Manter (`MEUCOACH` é a marca), mas no footer: `Seu treino, com contexto.` |
| `KM 1` / `PACE` / `FC` / `KCAL` | Sem explicação do que é `PACE`. | Manter, mas adicionar tooltip/descritivo na prévia: `Pace = ritmo por km.` |
| `Gerado no aparelho · MeuCoach` | Sem contexto de privacidade. | Manter, mas adicionar no `ADR-0015`: `Seu treino, gerado no aparelho. Nenhum dado enviado.` |

### 3.5 Perfil / Onboarding (`OnboardingForm` / `OnboardingScreen`)

| Texto atual | Problema | Proposta |
|---|---|---|
| `FC máxima é a maior observada em treino ou prova, nunca 220 − idade.` | Já está bom, mas pode ser mais direto. | `A maior FC que você já viu em treino ou prova. Não use a fórmula 220 − idade.` |
| `Tempo alvo (opcional)` | Já está bom (`ADR-0015` atualizou). | Manter (`opcional`). |
| `Fuso horário` / `Cidade` | Agora é seleção (`ChoiceChips`). | Manter (`ChoiceChips` com `AVAILABLE_TIMEZONES` e `AVAILABLE_CITIES`). |

---

## 4. Reformulação imediata (mudanças no código)

Vou implementar as mudanças nos arquivos críticos, começando com:

1. Atualizar os textos no `OnboardingScreen` (já feito: `ChoiceChips` para fuso e cidade, `keyboardType.Number` para datas).
2. Atualizar textos no `StoryFrameRenderer`.
3. Atualizar textos no `OnboardingForm` (validação).
4. Criar uma função de formatação de data (`applyDateMask`) — já feito.

Mas para a reformulação da comunicação, vou criar um arquivo de referência (`docs/COMMUNICATION.md`) e fazer algumas mudanças imediatas nos textos mais críticos.

---

## 5. Escopo original da proposta

> Itens 1, 2, 3 e 5 concluídos na varredura de 2026-11-03 (§6). O item 4 segue como validação com o usuário 0.

1. **Revisar todos os textos do app** (`app/src/main/kotlin/`) contra os princípios acima.
2. **Criar um catálogo de termos** (`docs/GLOSSARY.md`) com definições simples para cada termo técnico (`TRIMP`, `ACWR`, `LTHR`, etc.).
3. **Atualizar `docs/DESIGN_SYSTEM.md`** com regras de conteúdo (não só visual).
4. **Testar com o usuário 0** (`Rafael`) se os novos textos são compreensíveis (`TESTING.md` §7: "Usuário consegue explicar a recomendação ≥ 80%").
5. **Manter IDs auditáveis** (`ruleId`, `evidenceId`) para o motor determinístico, mas traduzir para linguagem simples na UI.

---

## 6. Varredura de 2026-11-03 (implementado)

### 6.1 Princípio adotado

**A referência não compete com a decisão.** O usuário vê primeiro o que fazer e por quê, em linguagem de treinador. Fonte, ID de regra e ID de evidência são auditoria: ficam no código, nos dados persistidos e em uma divulgação progressiva opcional — nunca no fluxo principal.

### 6.2 O que saiu da UI comum

| Onde | Antes | Depois |
|---|---|---|
| Hoje — sheet "Por que este treino?" | Listas `Regras` e `Evidências` com `R-...`/`EV-...` | `Como decidi` só com títulos legíveis + `Ver fontes e detalhes técnicos` (colapsado) |
| Detalhe da atividade — "O que aprendemos" | `R-ACT-01 · EV-... · confiança média` | Apenas a observação em linguagem simples |
| Calibração — resultado | `R-CAL-01 · EV-DANIELS-2014, EV-FRIEL-2018` | Removido; ficam os números, a confiança e a recomendação |
| Hoje — Plano da semana | Badge “Confiança baixa” sem contexto no cabeçalho | Confiança movida para “Por que este plano?”, com dados usados/ausentes e aviso de que o valor é da criação da semana |
| Tendências — economia | “Eixo de X a Y para mostrar a variação.” | “Escala ampliada (X a Y m/batimento) para destacar diferenças pequenas entre corridas.”, logo abaixo do gráfico |
| Tendências — 80/20 | `Heurística R-ZONE-02 · EV-SEILER-2010` | `O ideal é passar cerca de 80% do tempo em ritmo fácil.` |

### 6.3 Termos traduzidos na varredura

| Termo técnico | Texto de usuário |
|---|---|
| `ACWR` / "Proporção" | `Aumento` / `vs. mês` / "sua carga subiu rápido" |
| `CTL` / `ATL` / `TSB` | `Acumulada` / `Recente` / `Balanço` (com os dias ao lado) |
| `LTHR` / `Pace de limiar` | `FC no limite` / `Ritmo no limite` / `limite de esforço` |
| `VDOT` | `Aptidão` / `Índice de aptidão` |
| `RPE` | `esforço percebido` / `esforço 8 de 10` |
| `Taper` / `Deload` | `semana de prova` / `semana de descarga` |
| Meta de prova sem data | “Sua meta é uma prova, mas está sem data. Sem a data, o app não sabe quando reduzir o volume antes da prova — adicione a prova abaixo.” Nunca usar “taper” na UI. |
| `TT de 30 min` | `teste de 30 min` |
| `Qualidade` | `treino forte` |
| `Tempo` (nome do treino) | `Ritmo forte` |
| `Pace` / `Split` | `ritmo` / `trecho` |
| `Z3–Z4` sozinho | `Forte · Z3–Z4` na pill; `esforço moderado a forte` no texto corrido |
| `Hooper` | `Recuperação` |
| `SWC` / `baseline` | `acima`/`abaixo da média` / `comparada à sua média` |
| `Z2` sozinho | `Z2 · leve` na pill; `Fácil · Z1–Z2` nas legendas; rótulos por zona no detalhe |
| `HRV` / `SpO2` | `variabilidade cardíaca (HRV)` / `oxigenação (SpO₂)` na primeira menção |
| Fuso compartilhado por cidades | duas cidades-âncora da mesma zona, ex.: `Natal · Fortaleza`; nunca atribuir ao usuário a cidade que ele não escolheu |

### 6.4 Onde a auditoria continua

- `ruleId`, `evidenceIds` e `confidence` continuam em `core:domain`, no `WeeklyPlan`/`WorkoutRecommendation` e no Room (`ADR-0004`).
- No sheet "Por que este treino?", `Ver fontes e detalhes técnicos` mostra as fontes em linguagem simples e, no fim, os IDs brutos para conferência.
- Nenhuma tela comum (Hoje, Atividade, Calibração, Tendências) exibe `R-` ou `EV-`; há teste de regressão para isso.

### 6.5 Regra para novos textos

1. Se o texto precisa de um artigo científico para fazer sentido, ele ainda não está pronto para a UI.
2. Toda sigla aparece com o nome simples antes (`FC no limite (LTHR)` só em contexto técnico; na UI, `FC no limite`).
3. Confiança pode aparecer; ID de regra/evidência, não.
4. Fonte é opcional e sob demanda, no máximo em um lugar por recomendação.
5. Números sempre com unidade e consequência ("carga subiu rápido: não aumente").

### 6.6 Health Connect e dados (03/11/2026)

O usuário 0 não sabia o que era o Health Connect e não entendia que a seção “Dados” do perfil alimentava o coach. A comunicação passou a seguir esta ordem:

1. **Benefício primeiro:** “Alimente o coach com seu descanso” — sono e recuperação mudam a prontidão e o treino do dia.
2. **Definição curta:** “Health Connect é o app de saúde do Android: ele reúne o que seu relógio e outros apps registram.”
3. **Limite explícito:** “O MeuCoach só lê o que você autorizar — nunca escreve.”
4. **Prova, não promessa:** um pill mostra `Conectado · N dias` ou `Última leitura hoje`; sem dados, o texto diz “sem dados ainda”, nunca `0`.
5. **Alternativa visível:** “Sem Health Connect? Use um CSV”, com o formato sob demanda.
6. **Backup separado:** exportar/apagar ganha card próprio (“Seus dados, sob seu controle”), porque não é a mesma intenção de importar métricas.

Termos padronizados: `variabilidade cardíaca (HRV)` e `oxigenação (SpO₂)` por extenso na primeira menção; “FC de repouso” em vez de RHR.

### 6.7 Replanejamento da semana (08/11/2026)

A revisão é um convite, não uma correção do usuário. O texto informa o que muda no futuro e promete explicitamente que hoje e o passado ficam intactos; não usa “falhou”, “perdeu” ou “atrasado”.

| Onde | Texto | Intenção |
|---|---|---|
| Card do plano | `Replanejar minha semana` | Ação explícita (T3), sempre disponível quando há dias futuros. |
| Tela Perfil | card `AJUSTE DA SEMANA` | Resultado da avaliação após salvar perfil ou calibrar; mesmas ações e limites do Hoje. |
| Tela Perfil | `Seu plano já está no limite seguro.` | Explica upgrade sem carga extra; aparece uma vez após o salvamento. |
| Card do plano | `Ver o que mudou` | Diff persistido da última revisão aceita. |
| Selo | `v1`, `v2`… | Versão vigente, sem prometer que a revisão é melhor. |
| Título (T1) | `Dá para ajustar o resto da semana` | Convite, não cobrança. |
| Corpo (T1) | `2 treinos desta semana não aconteceram. Posso reorganizar só os próximos dias, sem repor carga e sem mexer no que já passou.` | Fato + limite conservador + proteção do passado. |
| Título (T2) | `Sua disponibilidade mudou` | Mudança de rotina não é falha. |
| Título (T4) | `Seu perfil mudou` | Mudança de nível/objetivo não é cobrança nem promessa de ganho. |
| Título (T4, só fuso) | `Seu fuso mudou` | Explica a mudança de data local sem tratar como alteração de desempenho. |
| Título (causas múltiplas) | `Vale ajustar o resto da semana?` | Evita atribuir a revisão a um único fator. |
| Corpo (T4) | `Seu perfil de planejamento mudou. Posso reorganizar só os próximos dias, sem aumentar a carga e sem mexer no que já passou.` | Mudança de input vira convite; hoje/passado protegidos. |
| Título (T3) | `Reorganizar o resto da semana?` | Devolve a intenção ao usuário. |
| Nota fixa | `O treino de hoje não muda. Sessões já feitas também ficam intactas.` | Preserva a autoridade do dia e a evidência já registrada. Na antecipação para hoje (ADR 0086) vira `O dia de origem vira descanso. Sessões já feitas ficam intactas.` |
| Fluxo explícito | `Gerando sugestão…` → `Sugestão pronta` → `Escolher outro dia` / `Agora não` | O pedido feito em “Mudar de dia”, “Ajustar dias” ou “Replanejar semana” termina no próprio sheet, sem rolar o Hoje atrás do resultado. |
| Continuidade | `Sugestão pronta.` + ação `Ver` | Se o usuário fechar o sheet durante a avaliação, o resultado reaparece como snackbar visível e reabre a revisão sob demanda. |
| Ação primária | `Ajustar a semana` | Só o futuro muda. |
| Ação secundária | `Agora não` | Recusa só esta proposta; uma nova versão/inputs pode reaparecer. |
| Ação terciária | `Não sugerir hoje` | Silencia sugestões automáticas até amanhã; o botão explícito continua. |
| Sucesso | `Semana ajustada. O que já passou e o treino de hoje não mudaram.` | Confirma o limite aplicado. |
| Obsolescência | `Os dados mudaram enquanto você decidia. Atualizei a sugestão; confira o que mudou.` | Explica por que o plano mostrado não foi aplicado. |
| `NoChange` | `O resto da semana já está como deveria; nada a sugerir.` | Evita revisão cosmética. |

O par `Agora não` × `Não sugerir hoje` foi escolhido com o usuário 0: mantém a distinção temporal (esta proposta × o resto do dia) e evita “mostrar”, que poderia ser lido como esconder o plano. O diff usa rótulos `Novo`, `Sai` e `Muda`, com dia, título e duração. IDs de regra/evidência continuam fora da UI comum e ficam no snapshot auditável.

### 6.8 Briefing do treino (10/11/2026)

O briefing responde “o que a prescrição de hoje me pede”, não “o que o app acha melhor
agora”. A copy repete somente o que já está na `DailyPrescription`: nenhum alvo,
bloco, intervalo ou alternativa nova.

| Onde | Texto | Intenção |
|---|---|---|
| Card do treino (não concluído) | `Como correr hoje` | CTA do briefing; “Ver explicação” continua secundário. |
| Sheet — cabeçalho | `COMO CORRER HOJE` + título da prescrição | Deixa claro que o conteúdo é do dia, não um novo plano. |
| Seção | `FOCO` | Tipo e duração da prescrição vigente. |
| Seção | `ALVO` | Só os alvos existentes (ritmo, FC, distância, zona, esforço), copiados sem arredondar a decisão. |
| Nota do alvo | `Números copiados da prescrição de hoje.` | Reforça fidelidade e ausência de recálculo. |
| Seção | `POR QUE HOJE` | Rationale e confiança já persistidos. |
| Seção | `COMO CORRER` | Orientação genérica de esforço compatível com o tipo/alvo; sem aquecimento, blocos ou séries inventados. |
| Seção | `SE ESTIVER DIFÍCIL` | Reduzir/interromper e procurar avaliação diante de sinal de alerta; sem número nem treino alternativo. |
| Sem calibração | `Use o esforço percebido 4/10 como guia.` | Mostra o RPE existente; nunca calcula pace/FC. |
| Sessão concluída | Sem CTA e sem sheet | O card mostra execução/atividade/motivo já persistidos; nada é reinterpretado com o perfil atual. |
| Vazio | `Ainda não há prescrição para hoje` | Ausência é ausência, não um treino inventado. |
| Erro | `Não foi possível mostrar o briefing` + motivo | Falha explícita, sem fallback para uma decisão nova. |

Nenhum `R-`/`EV-` aparece no sheet comum; os IDs continuam no contrato `SessionBriefing`
e na prescrição persistida para auditoria. A notificação segue abrindo o Hoje; a
prescrição vigente é revalidada antes de o CTA aparecer.

### 6.9 Evento de prova (10/11/2026)

A prova é um evento, não um treino. A copy nunca oferece “iniciar”, “trocar” ou
“concluir treino” no dia; mostra o evento e as ações do ciclo de vida.

| Onde | Texto | Intenção |
|---|---|---|
| Perfil — card | `PROVA` + `Adicionar prova` | Superfície explícita; não compete com o formulário de objetivo. |
| Perfil/Hoje — distância | `5 km`, `10 km`, `21,1 km`, `42,2 km`, `7 km`, `15 km` | Sempre numeral em km; atalhos `5/10/21,1/42,2` guardam os metros oficiais exatos; custom de 1 a 42,2 km (ADR 0095). |
| Meta declarada | `META INFORMADA` + `50:00 (meta sua, não é pace prescrito)` | A meta é declarada; não vira prescrição. |
| Referência da meta | `REFERÊNCIA DA META` + `Ritmo médio necessário 5:00/km` + `Faixa de referência 4:51–5:09/km` + `Referência da meta, não prescrição nem garantia.` | Referência aritmética da meta; nunca alvo de treino. |
| Auto-conclusão | `Prova concluída com a corrida importada. Se não foi a prova, você pode desfazer.` / `Não era a prova` | Inferência conservadora, auditável e corrigível. |
| Estado | `Planejada`, `Concluída`, `Cancelada`, `Não compareceu` | Ciclo explícito; nada é inferido pelo calendário. |
| Ações (planejada) | `Concluir prova`, `Não compareceu`, `Cancelar prova` | Conclusão exige ação; corrida vinculada é opcional. |
| Hoje — competição | `Hoje é dia de prova. Não há treino prescrito para hoje; o app não cria uma segunda instrução.` | Uma decisão só; treino/briefing ocultos. |
| Hoje — cancelada/não compareceu | `O app não inicia recuperação nem libera treino automático para hoje.` | Ausência de recuperação automática (FR-207 fora de escopo). |
| Plano da semana | `Prova · {distância}` + `Sem treino neste dia` | Marca o dia e oculta sessão legada sobreposta. |
| Notificação | `Prova hoje: {distância}` / `Seu dia de prova chegou...` | Abre o Hoje por `meucoach://today`; sem copy de treino. |

IDs de regra/evidência continuam fora da superfície comum. O cutoff de 10/14 dias
permanece `LIMITED`: a copy não o apresenta como consenso científico.

### 6.10 Dicas de hidratação — F4 (10/11/2026)

O gate C3-G2 aprovou conteúdo educativo estático de hidratação (ADR 0029). A copy
não sai do motor, não altera prescrição e não traz número, produto ou eletrólito;
alimentação vira encaminhamento, nunca dica.

| Onde | Texto | Intenção |
|---|---|---|
| Sheet — "Antes de correr" | `Comece o treino já hidratado. Nos minutos antes, beba água com calma.` | Princípio de iniciar eu-hidratado (NATA 2017 nº 7; ACSM 2007), sem dose. |
| Sheet — "Durante" | `Em corridas curtas, beba quando sentir sede. Em treinos longos ou no calor, planeje pausas para beber.` | Sede guia em sessões curtas; planejamento em longas/calor, sem quantidade. |
| Sheet — "Depois" | `Nas horas depois do treino, reponha líquidos junto com a alimentação de sempre.` | Recomposição junto à rotina (NATA 2017 nº 15), sem fórmula. |
| Nota fixa | `O quanto beber varia de pessoa para pessoa — suor, clima, duração. O MeuCoach não calcula quanto você deve beber.` | Declara o limite do app com honestidade; evita leitura de conselho universal. |
| Alimentação | `O MeuCoach não prescreve dietas nem suplementos. Para um plano alimentar individual, procure um nutricionista.` | Encaminhamento em vez de prescrição (`PRODUCT.md` §4; `R-SAFE-03`). |

Implementado em 10/11/2026 no sheet "Como correr hoje" (`SessionBriefingSheet`),
após as seções derivadas da prescrição; copy estática em `BriefingFuelContent` com
teste de regressão (`BriefingFuelContentTest`) e goldens regravados.

Proibições permanentes da copy: ml, g, kcal, macros, dose, % de peso, horário
rígido, produto, eletrólito, "água à vontade", jejum e emagrecimento. O ramo de
prova não recebe essas seções até copy de prova própria ser aprovada (FR-404).
Os IDs (`R-FUEL-01/02`, `EV-ACSM-2007`, `EV-NATA-2017`, `EV-THOMAS-2016`) ficam
fora da superfície comum, conforme §6.5.

### 6.11 Auto-conclusão e referência da meta (11/11/2026)

A prova continua um evento, não um treino. A auto-conclusão (ADR 0032) só aparece
quando a corrida importada é compatível; a copy informa a inferência e oferece a
correção. A referência da meta é aritmética e sempre rotulada como referência.

| Onde | Texto | Intenção |
|---|---|---|
| Hoje/Perfil — auto-conclusão | `Prova concluída com a corrida importada. Se não foi a prova, você pode desfazer.` | Explicita a origem inferida sem culpa. |
| Ação de correção | `Não era a prova` | Volta a prova para planejada, desvincula e evita reconcluir o mesmo arquivo. |
| Card da prova — referência | `REFERÊNCIA DA META` · `Ritmo médio necessário` · `Faixa de referência` | Separa meta declarada de prescrição. |
| Card da prova — nota | `Referência da meta, não prescrição nem garantia.` | Limita a leitura a uma referência aritmética. |
| Passagens | `Passagens por km` · `1 km · 5:00` … `Chegada · 1:45:00` | Mostra a projeção com unidade; chegada fracionária não vira “km 22”. |

Proibições: chamar a referência de “pace prescrito”, “alvo de treino”, “previsão de
resultado” ou “garantia”; exibir a projeção em cards de treino, plano, briefing ou
notificação de treino. A meta declarada continua sendo do atleta.

### 6.12 Comparação planejado × executado (11/11/2026)

O detalhe da atividade ganhou o card “Planejado × executado” (FR-010, ADR 0033).
A copy descreve a direção da diferença, nunca a qualidade, e só cita o que ficou
fora do alvo; o resto é resumido em uma linha.

| Onde | Texto | Intenção |
|---|---|---|
| Card — título | `PLANEJADO × EXECUTADO` | Nomeia a leitura sem jargão. |
| Card — subtítulo | `O alvo do dia e o que a corrida entregou.` | Deixa claro que o alvo veio do dia da corrida. |
| Linha de métrica | `Duração 30 min → 30 min` · `Ritmo 5:50–6:30/km → 6:00/km` | Compara alvo e realizado com unidade e números tabulares. |
| Notas de diferença | `Ritmo mais rápido que o alvo` · `FC média acima da faixa-alvo` · `Duração abaixo do planejado (75%)` | Direção factual, sem elogio nem alerta. |
| Sem diferença | `Tudo dentro do planejado.` | Fecha sem ruído quando nada saiu do alvo. |
| Sem dados | `Sem alvos suficientes para comparar.` | Estado honesto em vez de zero. |
| Treino livre | `Treino livre` · `Sem plano vinculado a esta corrida.` | Não inventa alvo para corrida sem vínculo. |

Proibições: “bom/ruim”, “falhou”, “treino perdido”, “forte demais”, “você deveria”,
streak, culpa ou recomendação de treino. “Acima do planejado” é direção, não
julgamento. Os IDs (`R-FEEDBACK-01`, `EV-DANIELS-2014`, `EV-FRIEL-2018`) ficam fora
da superfície comum, conforme §6.5.

### 6.13 Recuperação pós-prova (12/11/2026)

Depois de uma prova concluída, o app encurta os próximos dias sem tirar a rotina
(ADR 0037, `R-RACE-04`). A copy é descritiva, sem prometer recuperação fisiológica,
sem culpa e sem transformar a janela em nota.

| Onde | Texto | Intenção |
|---|---|---|
| Hoje — linha no card | `Recuperação após a prova · dia 2 de 5 · até 14/11` | Situa o dia dentro da janela e mostra quando ela termina. |
| Hoje — título da sessão | `Recuperação: fácil e curto` | Deixa claro o formato sem jargão. |
| Plano da semana | `Recuperação` (pill) | Marca a semana sem alterar as sessões já concluídas. |
| Perfil — histórico da prova | `Recuperação até 14/11` | Fecha a leitura do evento concluído. |
| Sugestão de revisão | `Ajustar o resto da semana após a prova?` | Pede aceite; não reescreve a semana sozinho. |

Proibições: “você precisa descansar”, “o corpo exige”, percentuais de recuperação,
diagnóstico, prazo médico ou “volte aos treinos fortes em X dias”. A janela é uma
convenção de produto `LIMITED`, não uma prescrição clínica.

### 6.14 Qualidade no taper e na duração (12/11/2026)

O nome e a descrição do treino forte passaram a ser derivados da duração real e a
dizer, sem jargão, o que fazer. O texto nunca promete mais tempo de trabalho do que
a sessão tem, e a nota de redução só aparece quando a duração realmente caiu.

| Onde | Texto | Intenção |
|---|---|---|
| Título (intermediário) | `Ritmo forte` | Substitui “Tempo”, que exige conhecer o termo de corrida. |
| Título (avançado) | `Intervalado` | Mantém o nome conhecido; a descrição explica as repetições. |
| 25 min | `Aqueça 10 min em ritmo leve, corra 10 min em esforço moderado a forte e termine com 5 min em ritmo leve.` | Aquecimento + bloco + desaquecimento somam exatamente a duração. |
| 45 min | `Aqueça 10 min em ritmo leve, corra 30 min em esforço moderado a forte e termine com 5 min em ritmo leve.` | O bloco cresce com o tempo disponível. |
| Intervalos | `Aqueça 10 min em ritmo leve, faça 4 repetições de 3 min fortes com 2 min leves entre elas e complete o restante em ritmo leve.` | Repetições calculadas pela duração (3–5), sem “trote” nem “VO2max”. |
| Taper | `Semana de prova: trecho mais curto, mesmo esforço.` / `menos repetições, mesmo esforço.` | Explica a redução; só aparece quando a duração realmente caiu. |
| Descarga | `Semana de descarga: trecho mais curto, mesmo esforço.` | Mesma honestidade no deload. |
| Esteira | `Na esteira, se preferir: use inclinação de 5% a 10% em esforço 8 de 10 ou a velocidade da sua faixa de limiar com inclinação de 1%.` | Opção clara; a velocidade vem do limiar calibrado, sem “Z3–Z4” no texto corrido. |
| Pill do treino | `Forte · Z3–Z4` | Rótulo simples antes do código de zona. |

Proibições: “Tempo” no nome do treino, “trote”, “VO2max”, “Z3–Z4” no texto corrido,
“taper”, IDs de regra/evidência e blocos que não caibam na duração. A nota de
taper/descarga não aparece quando o piso de 25 min impediu a redução.

### 6.15 Varredura de UX Writing (27/11/2026)

A varredura completa de todo texto visível (UI, motor, `strings.xml`,
notificações) está em `docs/archive/AUDITORIA_UX_WRITING_2026-11.md`: 45 itens críticos e
57 melhorias, com arquivo e linha. As decisões estão no ADR 0071
(`docs/adr/0071-content-vocabulary-and-voice.md`) e o catálogo canônico em
`docs/GLOSSARY.md`.

O achado principal é que **o jargão não nasce na UI: ele nasce no motor.** A
camada de apresentação foi limpa em 03/11/2026, mas `rationale`, `detail` e
`unlockHint` continuam sendo produced pelo motor e são exibidos no card do dia e
no sheet “Por que este treino?”. Por isso a correção **precisa** mexer em
`core:domain` e na UI juntos — mexer só na UI deixa o texto incoerente entre as
duas superfícies.

| Onde | Antes | Depois |
|---|---|---|
| Motivo do plano | `Fase TAPER.` | `Etapa: Semana de prova.` |
| Motivo do treino forte bloqueado | `ACWR 1,62 > 1,50` | `carga dos últimos 7 dias 1,62×, acima de 1,50×` |
| Regra do catálogo | `Prova ou teste recente define VDOT e LTHR` | `Prova ou teste recente define seu índice de aptidão e sua FC no limite` |
| Bloqueio por nível iniciante | `semana de prova/taper tem 1 estímulo` | `a semana da prova tem 1 estímulo` |
| Veredito do story | `Forte demais hoje` | `Ritmo acima do planejado` |
| Prontidão (3 nomes) | `vermelha` / `dia em vermelho` / `Alta` | `Baixa` (único nome) |
| Zona no briefing | `Zona: Z3–Z4` | `Intensidade: Forte (Z4–Z5)` |

**“Longão” não muda** (decisão do usuário 0 em 27/11/2026): é gíria de corrida
amplamente conhecida e de fácil compreensão. “Corrida leve” continua valendo
para o título em lista compacta, ao lado de “Rodagem”.

Proibições confirmadas nesta varredura (além das de §6.5): “taper”,
“micro-dose”, “monótona”, “Strides”, “Colinas”, “Fácil*”, “qualidade” como tipo
de sessão, `VDOT`, `LTHR`, `ACWR`, `CTL`, `Tier A/B`, `TT`, “Riegel”, “blob”,
“analytics”, “tiles”, “splits”, “especificidade” e a violação de §6.12
(“forte demais”, “leve demais”).

O gate que existia (`fixtures/golden/per-horizon/expected.json` com
`forbiddenRationale: ["Fase PEAK", "Fase TAPER"]`) **não pegava o vazamento
real**: ele só é aplicado ao cenário `noRace`, cuja fase é `BASE`/`BUILD`, então
“Fase BASE.” passava sem ser notado. A fatia F1 do ADR 0071 corrige a cobertura
antes de mexer no texto.

### 6.16 Durações no primeiro uso (03/12/2026)

A cena 3 do tutorial deixou de prometer duração fixa. `PRODUCT.md` §6.1 trata o
check-in curto como meta de UX avaliada manualmente (≤ 20 s) e não há medição
local do tempo de conexão do Health Connect, então a UI não repete esses números.

| Onde | Antes | Depois |
|---|---|---|
| Cena 3 — título | `Comece com 30 segundos.` | `Comece com um check-in rápido.` |
| Check-in — meta | `30 s` | `Prontidão` |
| Importar — meta | `1 min` | `Histórico` |
| Health Connect — meta | `2 min` | `Opcional` |

Proibições: reintroduzir `30 s`, `1 min`, `2 min` ou qualquer duração fixa sem
medição no aparelho e sem reconciliar com `PRODUCT.md` §6.1. As metas descrevem
o efeito ou o status, não um cronômetro.

### 6.17 Revisão visual dos prints (22/12/2026)

A revisão dos 3 prints ajustou hierarquia visual e copy sem mudar regras de treino,
números, prescrição ou schema. O tom continua o mesmo: direto, de corredor, sem
culpa e com a autonomia explícita.

| Onde | Texto | Intenção |
|---|---|---|
| Adicionar/Editar prova — tempo | `Formato mm:ss` / `Formato h:mm:ss` | Linguagem de usuário; “Máscara” é termo técnico. O comportamento da máscara não muda. |
| Adicionar/Editar prova — data | `Escolher data no calendário` (ícone) / `Confirmar` / `Cancelar` | Deixa claro que o campo aceita digitação e seletor; o diálogo confirma em pt-BR. |
| Hoje — oferta de baixo impacto | `Caminhar hoje` (secundária) / `Manter corrida` (ação neutra) | “Manter corrida” explicita que a recusa mantém a corrida prescrita; o corpo ainda diz `Correr como prescrito continua valendo.` e preserva a autonomia. |
| Hoje — aviso | `Entendi` | Ação neutra dentro de um bloco de aviso com superfície própria; não compete com `Iniciar`. |
| Plano da semana — resumo | `Você moveu o treino de quinta-feira (24/12) para quarta-feira (23/12), com a mesma duração.` | Datas em pt-BR; quando o intervalo cruza o ano, as duas datas levam o ano (`31/12/2026`, `01/01/2027`). Nunca expor ISO cru ao usuário. |
| Plano da semana — disponibilidade | `Você indicou 20 min em sexta-feira (06/11).` / `Você indicou o treino de sexta-feira (06/11) como perdido.` | Mesmo formato de data legível nas demais explicações do plano. |
| Plano da semana — dias sem sessão | `Descanso` (discreto) | A semana inteira (7 dias) aparece; dias sem sessão não somem em silêncio. |
| Plano da semana — descanso prescrito | Título `Descanso`, sem repetir `Descanso prescrito`, mantendo `Era Recuperação: fácil e curto · 20 min` | Remove redundância sem perder o que mudou. |
| Plano da semana — resumo/links | `Ver resumo completo` / `Ver menos`; `Ver o que mudou` (diff); `Por que este plano?` (explicação); `Replanejar semana` (ação principal em lima); `Ajustar dias` | Nomes distintos para propósitos distintos; `Ver o que mudou` fica reservado ao diff persistido. |
| Plano da semana — status | `Recuperação` (contexto neutro); `Ajustado` (único destaque âmbar); `Prova atualizada` + `Prova em 2 semanas` (contexto, não chip) | Separa fase, ajuste e prova; o selo deixa de parecer filtro selecionável e não quebra no meio da palavra. |

Proibições mantidas: “Máscara:”, datas ISO cruas em copy, “Descanso prescrito”
repetido quando o título já diz “Descanso”, e “Correr como prescrito” como rótulo
de botão concorrente (a frase de autonomia permanece no corpo). O modal mantém
a mensagem estrita de data inválida e os erros inline existentes.

### 6.18 Comparar períodos (25/12/2026, ADR 0098)

A tela descreve o que mudou entre dois meses, sem veredito. A copy fixa do
domínio e dos formatadores é a fonte de verdade; números ausentes viram `—` e a
diferença não é calculada, nunca “0” inventado.

| Onde | Texto | Intenção |
|---|---|---|
| Entrada em Tendências | `Compare seus períodos` / `Veja o que mudou entre meses em volume, ritmo e FC.` | Convite neutro; não promete nota nem meta. |
| Cabeçalho | `EVOLUÇÃO` / `Comparar períodos` / `O que mudou no seu treino entre dois meses. Números descritivos, sem nota.` | Explica o escopo descritivo. |
| Seletor | `PERÍODO A` / `PERÍODO B`; `mês fechado · N dias`; `em andamento · até dd mmm`; `Desde o início`; `Mês a mês`; `Toque em um período para escolher outro mês.` | A e B nomeados; status do mês sem ambigüidade. |
| Mês parcial | `Maio está em andamento: entram só os dias até 25/05; os volumes por semana normalizam pelos dias decorridos.` | Explica a normalização sem esconder o corte. |
| Hero | `DISTÂNCIA NO PERÍODO` (ou `DISTÂNCIA ATÉ HOJE` com mês parcial); com mês parcial, só a variação semanal confiável (`Fevereiro: 19,0 km · Maio até dia 25: 36,0 km · diferença de +5,0 km por semana`); `Sem distância registrada em … para comparar.` | Delta factual, não “você evoluiu”; sem percentual bruto entre janelas de tamanhos diferentes. |
| Resumo | `RESUMO` / `O que mudou`; frases factuais só de métricas comparáveis (`Volume por semana: …`, `FC média: …`, `Rua: ritmo … → …`) | Síntese determinística sem veredito; métrica não comparável fica fora da frase. |
| Volume | `Quanto você correu`; `Corridas importadas de rua e esteira; caminhadas e outras atividades ficam fora.`; `Sem dado nos dois períodos.` / `Fevereiro sem dado; diferença não calculada.` | Escopo explícito e ausência honesta. |
| FC e economia | `Como foi o esforço`; `FC média de todas as corridas; ritmo e economia separados por modalidade. Calor, sono e duração mudam a FC.`; `Amostra pequena (menos de 3 corridas em um período): diferença não exibida.`; `Metros por batimento` / `É um proxy: compare condições parecidas.` | Evita ler FC baixa como “melhorou” e m/batimento como medida direta. |
| Gráficos | `EVOLUÇÃO MENSAL` com título pelos meses (`Fev → Mai`); chips `Distância`, `Tempo`, `Corridas`, `FC média`; `Meses sem corrida registrada ficam sem barra.`; FC em pontos/linha com `Eixo de FC começa em X bpm…`; `Escala ampliada (…) para destacar diferenças pequenas; não é uma nota de condicionamento.`; mês fora da janela de 24 meses é nomeado (`… ficou fora desta janela…`) | Uma pergunta por gráfico, lacuna é lacuna, eixo ampliado avisado. |
| Ajuda e rodapé | `Como ler estes números` (sheet) e `Números descritivos, não uma nota. Sem dados, a diferença não é calculada.` | Fecha a leitura sem culpa. |

Proibições: “melhorou/piorou” para volume/FC, cor de sucesso/perigo em delta,
streak, meta, diagnóstico, jargão `R-`/`EV-` na superfície, `0` para dado
ausente, gráfico com dois eixos y, pizza ou comparação entre pessoas.

## 7. Voz do produto (27/11/2026)

**Um só grau de informalidade em todo o produto** — a fala de corredor. Não
existe “tela formal” e “Coach informal”: o app fala do mesmo jeito em todas as
superfícies, sem camada de tradução entre elas (decisão de 21/11/2026,
`DECISIONS.md` §Decisões de produto). O que muda é **quem está falando**, não o
nível de linguagem.

| Contexto | Quem fala | Registro | Exemplo |
|---|---|---|---|
| Motor, explicação, telas, dados | o app | “você”, fala de corredor | `Carga dos últimos 7 dias 1,62× — acima de 1,50×.` |
| Coach (chat) | o treinador | 1ª pessoa, fala de corredor | `Me enrolei na explicação. Me pergunta de novo.` |
| Notificação | o app | 1 frase, com o próximo passo | `Treino de hoje: Longão · 40 min. Toque para ver o porquê.` |

**A gíria é intencional** (decisão do usuário 0): o treinador usa um pouco de
gíria para se aproximar mais da realidade do dia a dia. `Opa`, `bora`, `pra`,
`tá`, `me enrolei` e `Ih` são permitidos — **no Coach e nas telas**, porque o
produto fala do mesmo jeito em todo lugar. Uniformidade de registro não é o
objetivo; proximidade é.

O que se corrige é só o defeito **dentro** do registro: a palavra “motor”
(nome interno de artefato) não aparece em tela, nenhuma frase fica sem
sujeito, e a mesma tela não abre com duas saudações diferentes.

**Regra de consistência:** a mesma palavra não pode aparecer traduzida em um
lugar e crua em outro. Se o card do dia diz “Longão”, o rationale diz
“Longão” — e “VDOT” não aparece em lugar nenhum.

O texto **não comenta o próprio comportamento** (“não inventei”, “não
inflamos”, “o app não prescreve…”). Ele afirma o fato e, quando é preciso
limitar, diz o limite em uma frase de usuário.

Nenhum parágrafo visível passa de 30 palavras. Acima disso, quebrar em dois
blocos ou mover para “Ver mais”.
