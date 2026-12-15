# ADR 0085 — Modalidade rua × esteira: declaração, equivalência de dose e separação de pace

**Status:** Aceito em 11/12/2026 (decisões do usuário 0 Q1–Q6 + auditoria `docs/archive/AUDITORIA_ESTEIRA.md` v0.2 aprovada com ressalvas em `docs/archive/REVISAO_AUDITORIA_ESTEIRA.md`). **F1 implementada em 11/12/2026** (modelo, schema v28 com backfill, mappers, export, testes); **F2 implementada em 11/12/2026** (parsers derivam modalidade, `movingTimeSec` TCX/GPX `null` com parserVersion 1.1.0, dedup tolerante nas duas camadas); **F3 implementada em 11/12/2026** (seletor Rua/Esteira/Não sei no detalhe com proveniência e inclinação opcional, pergunta no prompt quando `UNKNOWN`, modalidade no registro manual pré-selecionada pelo override do dia, execuções registrando a modalidade); **F4.1 implementada em 11/12/2026** (catálogo: `R-MOD-01` `LIMITED` + `EV-JONES-1996`/`EV-MILLER-2019`/`EV-SHAHIDI-2026`/`EV-VANHOOREN-2020` em `SPORTS_SCIENCE.md` v1.27 §13/§14 e no `ExplanationCatalog`, com emendas a `R-CAL-02`/`R-RACE-01`/`R-PLAN-08` — só docs/catálogo, sem mudança de comportamento); **F4.2 implementada em 11/12/2026** (calibração só `OUTDOOR`: gate e candidato de Tier B no domínio só com esforços de rua, contagens de excluídos por modalidade no resultado, detector de pré-preenchimento exige `OUTDOOR` declarado, UI informa os excluídos e só oferece a estimativa com ≥3 esforços de rua; LTHR manual intacta; goldens de histórico misto no domínio/ViewModel/tela/screenshot); **F4.3 implementada em 11/12/2026** (`PersonalRecords` com ritmo recorde separado por modalidade — `outdoorBestPace*` headline só de rua, `treadmillBestPace*` próprio, `UNKNOWN` em nenhum; maior distância/duração e volume/consistência seguem somando as modalidades; card de Tendências mostra as duas marcas); **F4.4 implementada em 11/12/2026** (prova de esteira/`UNKNOWN` nunca auto-conclui: decisão `RequiresConfirmation` no domínio, `Offered` sem escrever no caso de uso, oferta explícita no card do Hoje com aceite `USER` e recusa durável compartilhada com o undo; Perfil segue pelo diálogo explícito); **F4.5 implementada em 11/12/2026** (hint de qualidade na esteira por `QualityKind` em `TreadmillQualityHint`: um regime por vez — velocidade de cinto da zona do bloco a 1% declarado ou RPE 8 com 5–10% sem km/h, subidas nomeando a inclinação, copy de rampa em intervalado/fartlek/strides, micro-dose sem dica; motor `weekly-plan-v14`); **F4.6 implementada em 11/12/2026** (comparação ciente de modalidade: esteira sob prescrição liderada por RPE não recebe veredito de ritmo contra a faixa outdoor — o esforço é lido por RPE/FC/duração/distância; prescrição por pace segue julgando o ritmo de cinto; insights de esteira sem hipótese de calor). **F4 completa.** Emenda de rota GPS implementada em 11/12/2026 (derivação nos parsers + cura no detalhe, ver §2.1).
**Data:** 2026-12-11
**Escopo:** decisão de produto/ciência para `core:model`, parsers, dedup, calibração, prescrição, Trends, prova e UI de declaração. Schema/motor só nas fatias F1–F4.
**Relacionados:** ADR 0003 (FIT canônico), ADR 0004 (motor determinístico), ADR 0024 (evidência de conclusão), ADR 0026 (cobertura de carga), ADR 0032 (auto-conclusão de prova), ADR 0035 (Tier B), ADR 0038 (volume do realizado), ADR 0079/0080 (clima e override de esteira), ADR 0027 (sessão guiada futura).
**Auditoria:** `docs/archive/AUDITORIA_ESTEIRA.md` (ledger C-01..C-40, tensões T1..T8) + `docs/archive/REVISAO_AUDITORIA_ESTEIRA.md` (vereditos).

---

## 1. Contexto

O usuário 0 treina majoritariamente em esteira de academia (Matrix T600X; contexto multi-academia — Smart Fit, Selfit etc.), com relógio em modo esteira: guia-se pela velocidade do cinto, mas o arquivo final guarda a velocidade do relógio (a distância total é corrigível no relógio; o histórico por amostra, não). O Zepp **não tem campo para declarar inclinação**. Intervalados são feitos com troca de velocidade em movimento, auto-pause desligado, sem lap manual. Nem todo usuário tem pista de atletismo — a esteira é, para muitos, a única pista precisa disponível para qualidade (acelerações, pausas, ritmo forte).

A auditoria encontrou um sistema majoritariamente **cego à modalidade**: esteira é esporte distinto na importação, mas o sport é descartado antes do motor de carga; não há campo de inclinação nem NGP; calibração (Tier B e prefill) aceita esforços de esteira para calibrar pace de rua; PRs e a revisão semanal somam as modalidades; a auto-conclusão de prova aceita esteira como prova de rua; e ninguém pode declarar ou corrigir "foi esteira" depois do import — só o parser declara, e o parser de GPX sem `<type>` afirma "rua" por default.

A ciência sustenta a separação **dose × medição de pace**, não equivalência de pace:

- biomecânica de esteira motorizada × rua é largamente comparável (Van Hooren 2020, 33 estudos, GRADE baixo/muito baixo nas diferenças sagitais);
- a "regra do 1%" de Jones & Doust (1996) valeu para 9 homens treinados a **10,5–18,0 km/h** (≈5:43–3:20/km) — na borda inferior dessa faixa, 0% já bastava;
- Miller et al. (2019, **34 estudos**, n=468) e Shahidi et al. (2026, n=12 treinados, pista × esteira a 1%) contestam a universalidade do 1%: a rua segue mais cara perto do VT2 mesmo a 1%.

Nenhuma fonte primária sustenta fator único de conversão de pace entre modalidades. Inventar um número violaria o princípio nº 1 do projeto (evidência antes de opinião).

## 2. Decisão

### 2.1 Modalidade canônica, separada do esporte, com proveniência

Toda atividade passa a ter modalidade própria, independente de `Sport`:

- `ActivityModality { OUTDOOR, TREADMILL, UNKNOWN }` + `modalitySource { PARSER, USER }` (`null` quando `UNKNOWN`).
- Derivação na importação (proveniência `PARSER`): FIT `sub_sport ∈ {treadmill, indoor_running}` ou TCX/GPX `Treadmill` → `TREADMILL`; FIT `sub_sport ∈ {street, track, trail}` ou GPX `<type>` equivalente → `OUTDOOR`; qualquer outro caso (RUNNING sem sub-esporte, GPX sem `<type>`) → **`UNKNOWN`** — o app não afirma rua sem evidência.
- **Emenda (11/12/2026, decisão do usuário 0): evidência de rota.** Uma corrida com rota GPS real não pergunta “onde foi”: os parsers derivam `OUTDOOR/PARSER` quando `hasRealRoute` (≥10 pontos válidos fora o par `(0,0)`, caixa ≥100 m, caminho haversine ≥500 m e ≥50% da distância — deriva indoor e ponto constante não passam). Declaração explícita de esteira vence a rota. Atividades legadas `UNKNOWN` com rota curam para `OUTDOOR/PARSER` ao abrir o detalhe, uma única vez. Parser versions: FIT 1.1.0, TCX/GPX 1.2.0.
- Correção do usuário (`modalitySource = USER`) **vence** a do parser e não é sobrescrita por reimportação.
- Backfill de legado: `Sport.TREADMILL` → `TREADMILL/PARSER`; `RUNNING` com `subSport ∈ {street, track, trail}` → `OUTDOOR/PARSER`; demais → `UNKNOWN`.
- `inclinePercent: Double?` em nível de atividade: inclinação média declarada, `null` = desconhecida (nunca 0). Para Zepp só pode nascer de declaração **no MeuCoach** (proveniência `USER`); promoção de dev field (`PARSER`) só entra quando algum ecossistema comprovar emitir grade — nenhum confirmado hoje.
- `SessionExecution` ganha modalidade: vem da intenção do dia (override "vou correr na esteira", ADR 0080) quando houver, senão da escolha no ato de concluir (§2.7). O override continua preferência prospectiva de UI; ao concluir, a intenção vira registro.

### 2.2 Regra de equivalência — `R-MOD-01` (`LIMITED`)

Nova regra no catálogo (`SPORTS_SCIENCE.md` §14, aplicadas nas fatias):

> **Dose conta igual; medição de pace não mistura.** Volume (minutos/distância), adesão, cobertura de carga e TRIMP (baseado em FC) somam rua e esteira. Pace de esteira **não** calibra pace de rua, não disputa recorde de pace de rua e não é julgado contra faixa de pace outdoor sem a modalidade declarada. Nenhum fator de conversão (nem "1% = rua", nem offset em s/km) é aplicado em lugar nenhum.

Evidências novas no catálogo: `EV-JONES-1996`, `EV-MILLER-2019`, `EV-SHAHIDI-2026`, `EV-VANHOOREN-2020`. Força `LIMITED`: esta regra só **restringe** (nunca libera aumento de carga), coerente com a hierarquia do projeto.

O rTSS continua calculado a partir do pace bruto quando não há FC (é estimativa de dose, não medição), mas a modalidade entra nos fatos/rationale onde o número for exibido — nunca silenciosamente somado a pace de rua para fins de calibração.

### 2.3 Calibração separada por modalidade (Q3 = c)

Emenda a `R-CAL-02` e ao `CalibrationCandidateDetector`:

- Esforços de **esteira não alimentam** VDOT/pace de limiar derivados de treino (Tier B) nem pré-preenchem calibração a partir de TT. Esforços `UNKNOWN` também ficam fora — sem evidência de modalidade, não se afirma pace de rua (conservador por padrão).
- LTHR estimada por esforço segue a mesma separação na v1: só esforços `OUTDOOR`. O caminho manual de informar LTHR no perfil permanece. (Custo aceito e registrado: descarta-se FC válida de esteira para LTHR; revisitar com dados, não por impulso.)
- Performance de prova/TT informada no perfil continua presumidamente outdoor (prova é evento de rua) — inalterada.
- A tela de calibração informa quantos esforços foram excluídos por serem de esteira/desconhecidos, quando houver.

### 2.4 Prescrição de qualidade na esteira — um regime por vez (corrige T2)

A dica atual (`WeeklyPlanGenerator.treadmillQualityHint`, C-24) mistura dois regimes na mesma frase e só converte a zona T. Fica substituída por:

- Com pace de limiar calibrado: **velocidade de cinto da zona do bloco** a **inclinação declarada de 1%** — `CONTINUOUS` → zona T; `INTERVALS` → zona I; `RACE_PACE` → pace da previsão. Uma inclinação, uma velocidade.
- Sem pace calibrado: **RPE 8 com inclinação 5–10%**, sem km/h inventado.
- Nunca os dois regimes na mesma instrução. `HILLS` na esteira nomeia a inclinação (não soma estímulo abstrato + inclinação).
- Intervalado/fartlek/strides em esteira ganham **copy de rampa**: antecipar a troca de velocidade nos últimos segundos da recuperação (o cinto não troca instantaneamente; Q2 do usuário 0 confirma troca em movimento).
- Micro-dose de taper (strides ≤25 min) **sem** dica de velocidade — repetições de 20 s na rampa do cinto não sustentam prescrição em km/h; fica RPE.

`R-PLAN-08` é reescrito nesses termos (hoje: "prescrever por velocidade/inclinação", `LIMITED`, evidências ELY/DANIELS + as novas de §2.2 quando aplicável).

### 2.5 Prova em esteira só com confirmação (Q4 = b)

Emenda a `R-RACE-01`:

- Candidata **outdoor**: auto-conclusão como hoje (ADR 0032: mesma data, 90–110%, única), com undo/recusa.
- Candidata de **esteira**: nunca auto-conclui. O app **oferece** concluir a prova com a corrida de esteira, com copy explícita ("foi na esteira — concluir a prova com ela?"); concluir grava `completionSource = USER`; recusar grava a recusa como hoje.
- Candidata `UNKNOWN`: trata-se como esteira para este fim (exige confirmação) — sem evidência, não se conclui prova de rua sozinho.

### 2.6 Dedup tolerante à modalidade; moving time honesto

- O casamento de dedup trata `RUNNING ≈ TREADMILL` como equivalentes **nas duas camadas** — DAO (`findCandidates`) e comparador (`ActivityDeduplicator`) — sem apagar a modalidade do preferido (FIT continua vencendo pelo conteúdo; a modalidade exibida é a do preferido, corrigível em §2.7). Alternates registram a própria modalidade.
- `movingTimeSec` de TCX/GPX passa a ser **`null`** (hoje é cópia de `duration`, número fictício): parserVersion nova nos dois parsers; só o FIT declara moving time medido.

### 2.7 Declarar e corrigir na UI (resposta direta a Q6)

- Detalhe da atividade: seletor **Rua / Esteira / Não sei** (pré-preenchido pela modalidade atual, com a proveniência visível: "do arquivo" × "corrigido por você"); ao escolher Esteira, campo opcional de inclinação %.
- Prompt de importação: pergunta a modalidade **só quando `UNKNOWN`**.
- "Fiz sem registro": seletor de modalidade (sem distância/pace — não inventar atividade, ADR 0024 intacto).
- Onde a modalidade muda algo, a tela diz; onde não muda (volume, carga por FC), também pode dizer. Transparência do efeito é requisito de produto, não enfeite: é a fricção nº 1 relatada pelo usuário 0.

## 3. Consequências

- Calibração de quem só treina em esteira passa a depender de prova/TT **informados manualmente** no perfil (outdoor) ou de ao menos 3 esforços outdoor recentes — o app explica isso em vez de importar silenciosamente um pace de cinto como pace de rua.
- `LoadActivity` e consumidores de pace passam a carregar modalidade (F4); `ActivitySummary` expõe modalidade+fonte para UI/Tendências sem abrir samples.
- PRs de pace passam a ser **por modalidade** (o recorde de rua não é batido por esteira plana); volume/consistência seguem somados.
- A comparação planejado × executado ganha veredito ciente de modalidade: execução em esteira inclinada por RPE não é punida como pace `BELOW` outdoor; intervalado continua julgado pelo bloco, não pela média diluída (dívida pré-existente, registrada na auditoria C-26).
- Preço: migração aditiva de schema (modalidade/fonte/inclinação em `activities`, modalidade em `session_executions` e alternates), bump de versão do motor onde a calibração mudar de comportamento, e goldens novos (§4).

## 4. Fatias de implementação e aceite

1. **F1 — Modelo/persistência:** `ActivityModality` + `modalitySource` + `inclinePercent` em `core:model`/`core:data` (migração aditiva, backfill §2.1, export), modalidade em `SessionExecution` e `ActivityAlternate`. Aceite: round-trip e migração testados; legado sem modalidade vira `UNKNOWN`, nunca rua afirmada.
2. **F2 — Parsers/dedup:** GPX sem tipo → `UNKNOWN`; TCX/GPX `movingTimeSec = null` (parserVersion+1); dedup equivalente nas duas camadas; teste FIT-TREADMILL × GPX-UNKNOWN da mesma sessão vira um registro só. Aceite: suíte de parsers verde + casos novos.
3. **F3 — UI de declaração:** seletor no detalhe (+inclinação opcional), pergunta no prompt quando `UNKNOWN`, modalidade no "fiz sem registro", intenção do dia persistida ao concluir. Aceite: correção sobrevive a reimportação; TalkBack rotula proveniência.
4. **F4 — Domínio:** filtro de modalidade na calibração (Tier B + detector) com copy de excluídos; `R-MOD-01`/`R-CAL-02`/`R-RACE-01`/`R-PLAN-08` no catálogo e no `ExplanationCatalog`; comparação e insights cientes de modalidade; PRs por modalidade; auto-prova de esteira como oferta; hint por `QualityKind` com um regime + copy de rampa (bump `weekly-plan` se o rationale mudar). Aceite: goldens — calibração mista rua+esteira (só rua calibra), intervalado executado em esteira inclinada (sem `BELOW` espúrio), prova com candidata de esteira (oferta, não auto-conclusão).

Fora deste ADR (não-objetivos): fator de conversão de pace (recusado em §2.2), NGP (só com inclinação confiável, algum dia), Health Connect `ExerciseSession` (FR-007/F5, backlog próprio), streaming de velocidade de cinto/FTMS e execução guiada (ADR 0027, futuro).

## 5. Documentação afetada nas fatias

- `SPORTS_SCIENCE.md`: nova `R-MOD-01` e evidências `EV-JONES-1996`/`EV-MILLER-2019`/`EV-SHAHIDI-2026`/`EV-VANHOOREN-2020` no §13/§14; emendas a `R-CAL-02` (só outdoor), `R-RACE-01` (esteira exige confirmação) e `R-PLAN-08` (um regime); §6.2 corrigido (hoje promete inclinação que o código não captura — T1 da auditoria) já nesta decisão, com a marca de implementação pendente.
- `DATA_MODEL.md` (campos novos §3.2/3.2.1 e execução), `ARCHITECTURE.md` (parsers/dedup), `GLOSSARY.md` (modalidade/proveniência), `PRODUCT.md` (escopo: declarar modalidade), `ROADMAP.md` N-06.
