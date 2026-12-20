# ADR 0093 — Problema recente de corrida relatado como contexto (`R-SAFE-04`) e copy de baixo peso honesta

**Status:** Aceito em 20/12/2026 pelo usuário 0 (T-44/P1-4, aceite explícito via ferramenta de decisão — pacote integral). Implementação na mesma sessão após o aceite, conforme a §2.

> **Nota de implementação (20/12/2026, T-44/P1-4):** implementado conforme este ADR — `AthleteProfile.recentRunningProblem` (nullable, default `null`) com coluna aditiva em `athlete_profile` (Room **v32**, `MIGRATION_31_32` sem backfill, `32.json`, cadeias 1→32 e dedicada 31→32, export com `null` explícito e reset pelo caminho existente), pergunta tri-estado opcional (48 dp, TalkBack) na rotina do onboarding/editar perfil, resumo no perfil só quando respondido e a linha estática de peso/altura descritos; emissor único no `DailyPrescriptionEngine.build()` (`previousProblemHint`, `R-SAFE-04` + `EV-LINDMAN-2025` no catálogo) para tipos não-descanso — fácil/longo com a menção à caminhada, qualidade sem ela; motores, `PlanningFingerprint` e hash diário intactos; Coach sem o campo bruto. Screenshots do perfil regravados após revisão visual do compare (único diff: a linha estática nova).
**Data:** 2026-12-20
**Escopo:** campo opcional nullable no perfil (`recentRunningProblem`, schema Room **v32** aditivo) sobre um problema/lesão ligado à corrida nos últimos 3 meses, usado somente como contexto/copy na prescrição diária planejada (`R-SAFE-04`, `LIMITED`, nova `EV-LINDMAN-2025`); copy estática de baixo peso no perfil/§9.4 sem detecção nem cálculo de IMC. Nenhum gate, nenhuma mudança de dose/pace/FC/zonas/qualidade, sem bump de motor (`weekly-plan-v20`/`daily-prescription-v14` ficam) e sem entrada no `PlanningFingerprint`.
**Relacionados:** ADR 0087/M-11 reafirmado na T-41 (nenhum uso de IMC/BSA/peso em decisão), ADR 0091/`R-START-02` (dor do dia no check-in, ortogonal e com gate — este ADR é o histórico relatado, sem gate), ADR 0092/`R-PLAN-16` (caminhada de baixo impacto opcional), ADR 0029 (copy educativa estática), `SPORTS_SCIENCE.md` §4.1/§9.2/§9.4/§13/§14 (`R-SAFE-01`–`03`).
**Origem:** T-44 de `docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md` (P1-4, R-06, E-06/Lindman 2025, I-06); `docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md` (R-06 e P1-4 confirmados).

---

## 1. Contexto (estado real inspecionado na T-44)

- Não existe histórico de lesão no app: `AthleteProfile` não tem campo de lesão/problema prévio (só consta como item desejado no §4.1), o onboarding não pergunta, e o perfil exibe apenas altura/peso descritivos. O que existe hoje é do **dia**: `illnessOrInjury` booleano do check-in (entra na prontidão/gates como doença/lesão atual) e a dor focal opcional da T-40 (`R-START-02`, que pode reduzir/descansar). Nenhum dos dois é o relato histórico “tive um problema de corrida nos últimos 3 meses”.
- A evidência que combina problema prévio com risco é observacional: Lindman et al. 2025 (coorte de 18 meses, 6.861 corredores) encontrou a maior incidência acumulada de nova lesão no subgrupo com IMC >30 **e** problema prévio nos últimos 3 meses (71%) contra 43% no subgrupo IMC 19–25 sem problema prévio. O braço de IMC **não pode** ser usado (ADR 0087/M-11 reafirmado na T-41: nenhum código usa IMC/BSA/peso em dose, roteamento, pace, FC, zonas ou calor); o que esta ADR aproveita é só a direção “problema prévio relatado → cautela combinada”, marcada `LIMITED`, sem prometer prevenção.
- `R-SAFE-02` (sem diagnóstico) e `R-SAFE-03` (sem prescrição de peso/nutrição) são `STRONG` de escopo e não estão no `ExplanationCatalog` ativo (só `R-SAFE-01` está). Baixo peso hoje não é detectado de forma alguma: o app não calcula IMC, não coleta composição e não lê peso do Health Connect (I-06 confirmado) — e não passará a calcular nesta tarefa (M-11).
- Precedentes reutilizáveis: campo opcional nullable tri-estado do check-in (T-40: `null` = não respondido, nunca `false`); contexto que só muda copy/proveniência sem entrar no hash (fonte do calor, ADR 0080); campo novo no perfil via `OnboardingForm` (mesmo formulário do “Editar perfil”, como `treadmillAccess`); coluna aditiva nullable em `athlete_profile` com migração sem backfill (v30 no check-in, v31 nas execuções).

## 2. Decisão

### 2.1 Dado: um campo opcional no perfil, sem diagnóstico

- `AthleteProfile.recentRunningProblem: Boolean? = null` e coluna aditiva nullable `recentRunningProblem INTEGER` em `athlete_profile` (Room **v31 → v32**, `MIGRATION_31_32` só com `ADD COLUMN`, sem backfill — legado é `NULL` = não respondido; cadeia 1→32 e dedicada 31→32 testadas; sem `fallbackToDestructiveMigration`). Export inclui o campo com `null` explícito; o reset apaga a linha do perfil pelo caminho existente.
- A pergunta (onboarding e “Editar perfil”, mesmo formulário) é tri-estado opcional, alvos de 48 dp e TalkBack no padrão da dor focal: **“Nos últimos 3 meses, um problema ou lesão ligado à corrida interrompeu ou reduziu seus treinos?”** — opções `Não respondi` / `Não` / `Sim`. Não há campo de local anatômico, data, diagnóstico nem tratamento; é autorrelato de contexto, não triagem clínica. Salvar o perfil nunca exige a resposta.
- Sem data de expiração nesta fatia: um “Sim” antigo continua contexto até o usuário editar para “Não”/“Não respondi” (limitação aceita e declarada; o campo nunca bloqueia nada, então o custo do envelhecimento é só copy de cautela). O resumo do perfil mostra o campo somente quando respondido (“relatado nos últimos 3 meses” / “não relatado nos últimos 3 meses”).
- O campo **não** entra no `PlanningFingerprint` (`planning-v1` intacto, como nome/avatar/cidade) nem no `inputsHash` diário: é contexto/proveniência de copy, no precedente da fonte do calor (ADR 0080 §2.4) — mudar o campo não cria nova versão de prescrição nem regenera o plano; a frase aparece na próxima prescrição calculada. Sem valor bruto novo no Coach (o campo não entra no fact pack; o Coach só pode repetir o motivo determinístico já presente na rationale, como na T-40).

### 2.2 Uso: contexto/cautela combinada na prescrição diária, nunca gate

- Nova regra `R-SAFE-04` (`LIMITED`, produto + `EV-LINDMAN-2025`): quando `recentRunningProblem == true`, a prescrição diária de sessão **planejada** que passa por `build()` (não-descanso) acrescenta à rationale uma frase de cautela genérica, sem números novos — espírito de “Contexto que você relatou: problema ou lesão de corrida nos últimos 3 meses — cautela hoje, sem aumentar além do prescrito” — e cita `R-SAFE-04`/`EV-LINDMAN-2025` em `ruleIds`/`evidenceIds`. Em dia fácil/longo, a frase menciona ainda que a caminhada de baixo impacto é uma opção na mesma duração se o usuário preferir (a oferta da T-42 mantém exatamente as condições do ADR 0092; esta frase não a cria nem a amplia).
- **Nunca** muda tipo, duração, pace, FC, zona, distância, qualidade nem confiança; nunca bloqueia qualidade/descanso sozinho (um dia `QUALITY` mantido continua mantido, um dia de descanso continua descanso pela regra própria); `null` e `false` produzem prescrição idêntica à atual (alvos, rationale, regras, hash e confiança) — travado por teste. A frase é contexto combinado com o dia (prontidão/dor/calor seguem nomeados pelos seus próprios caminhos); não soma com o score de prontidão nem com `R-START-02`.
- Fora desta fatia, documentado: sem plano (`WorkoutRecommender`/`noPlan*`), Começo planejado/sem plano (caminhos próprios de rationale) e gerador semanal não leem o campo — a dose inicial do `NO_HISTORY` e a ponte seguem exatamente como na T-37/T-38. Qualquer leitura numérica futura (dose, gates, fingerprint) exigiria ADR novo com bump avaliado e testes do que muda.
- Copy sem diagnóstico e sem promessa: a frase fala do que o usuário relatou, não nomeia lesão, não trata e não alega prevenção (`R-SAFE-02`); persistindo dor/sinal, vale o caminho existente (`R-START-02`/`R-SAFE-01`: registrar no check-in e procurar avaliação), que a copy pode lembrar sem transformar o histórico em sintoma atual.

### 2.3 Baixo peso: copy honesta sem detecção (R-06)

- O app **não** detecta baixo peso, não calcula IMC/BSA/composição e não celebra perda nem ganho de peso — e continua sem fazê-lo (M-11). A copy aplicável é estática e fica onde o peso aparece: no resumo do perfil, ao lado de altura/peso, uma linha educativa no espírito de “Peso e altura ficam só no perfil: o app não usa peso ou IMC para prescrever, não celebra perda de peso e não prescreve dieta.” Sem número, sem meta, sem deficitário.
- `SPORTS_SCIENCE.md` §9.4 registra a lacuna honestamente: baixo peso/risco ósseo não são detectados nem pontuados; nenhuma conduta nasce de peso; preocupação persistente com peso/energia é assunto para profissional de saúde, não copy do app (`R-SAFE-02`/`R-SAFE-03` intactas; a nutrição segue só o encaminhamento existente do briefing, ADR 0029). O vocabulário proibido do Coach (sem dieta/emagrecimento) não muda.

### 2.4 Fora de escopo e critério de aceite desta tarefa

Fora: gate clínico ou numérico por histórico (dose menor, bloqueio de qualidade/descanso, fingerprint/hash), diagnóstico/local/data de lesão, expiração automática do relato, leitura no gerador semanal/sem plano/Começo, cálculo de IMC/BSA/composição/baixo peso, `BodyMeasurement`/`WeightRecord` (T-45), kcal (T-46), prescrição de emagrecimento/dieta/musculação e qualquer promessa de prevenção de lesão.

Aceite da T-44 (TDD, falha antes), após o aceite deste ADR pelo usuário 0:

| Área | Casos |
|---|---|
| Domínio | Relatado em dia fácil planejado: frase presente, `R-SAFE-04`/`EV-LINDMAN-2025` citados, frase da opção de caminhada presente, alvos/duração/hash/confiança idênticos ao neutro; `null` e `false` = prescrição atual idêntica (inclusive rationale); relatado em qualidade mantida não bloqueia e não menciona caminhada; relatado em descanso não ganha a frase nem muda o descanso |
| Dados | Migração 31→32 dedicada (legado `NULL`, perfil preservado) + cadeia 1→32; round-trip do campo no mapper/repositório do perfil; export com o campo (incl. `null` explícito) |
| UI/catálogo | Pergunta tri-estado opcional no onboarding/editar (48 dp, TalkBack, `null` preservado ao não responder), resumo só quando respondido, linha estática de peso/altura no perfil; catálogo com `R-SAFE-04`/`EV-LINDMAN-2025` + vocabulário verdes; nenhum cálculo de IMC no diff |

Verificação da T-44: `./gradlew check`, `spotlessCheck`, `koverVerify`, `python3 tools/check_docs.py` verdes; screenshots do perfil só regravados após revisão visual do compare (drift pré-existente do Hoje 71→73 não tocado); nenhum dado real.

## 3. Alternativas consideradas

1. **Campo no check-in diário (junto da dor focal).** Rejeitada: “últimos 3 meses” é histórico, não estado do dia; perguntar todo dia é fardo e o rascunho de 7 dias já exclui a dor focal justamente por ser do dia. O perfil é o lugar do dado estável (precedente `treadmillAccess`), editável quando mudar.
2. **Cautela numérica (reduzir dose inicial/bloquear qualidade quando relatado).** Rejeitada nesta fatia: seria diferenciação com efeito de gate sobre autorrelato sem data/local — exatamente o que o plano manda não fazer sem regra/ADR próprios, com bump de fingerprint/hash e calibração de limiar que a evidência observacional não fornece. O critério da tarefa é contexto/copy registrado, e a frase combinada não muda nenhum número.
3. **Ler o campo no gerador semanal (rationale do plano + dose inicial).** Adiada: sem entrar no fingerprint, o plano não regeneraria ao trocar o campo (copy velha na semana); entrando, exigiria bump de fingerprint/gerador e goldens — fora do menor escopo que cumpre o critério. A prescrição diária, recalculada no dia, é a superfície onde o contexto temporalmente faz sentido; semanal/sem-plano/Começo ficam como limitação declarada.
4. **Sem evidência nova (regra de produto declarada, como `R-SAFE-01`).** Preterida pelo pacote aceito: a direção “problema prévio → mais lesão” tem fonte nomeável e verificada (Lindman 2025, DOI conferido no Crossref); citá-la como `LIMITED` é mais honesto que regra sem lastro, desde que o braço de IMC nunca seja usado (M-11) — a ADR registra esse corte explicitamente.
5. **Detectar baixo peso (IMC calculado no perfil) com alerta educativo.** Rejeitada: calcular IMC para sinalizar inverteria a decisão da T-41 (nenhum código usa IMC em decisão; aqui seria decisão de copy por faixa de IMC) e criaria o gate clínico que o R-06 manda evitar. A copy estática junto ao peso diz a verdade sem computar nada.
6. **Data do relato + expiração em 3 meses.** Adiada: dois campos e uma regra de validade para um contexto que nunca bloqueia; o usuário edita a resposta no perfil, e a ADR declara a limitação. Se o piloto mostrar frase velha incomodando, vira fatia própria com ADR.

## 4. Consequências

- **Positivas:** quem relatou um problema recente vê o app reconhecer o contexto na prescrição do dia (com a opção de caminhada nomeada em dia fácil/longo), sem punição, sem bloqueio e sem reabrir dose/zonas; o dado é opcional, editável e exportável; a copy de peso deixa de ser muda onde o peso aparece, sem calcular nada.
- **Custos:** schema v32 só para a coluna do perfil (+ testes de migração/export e screenshots do perfil revistos); uma pergunta opcional a mais no onboarding; regra/evidência novas no catálogo com emissor único (diário planejado).
- **Limites:** o relato envelhece sem expiração automática; sem-plano/Começo/semanal não leem o campo nesta fatia; baixo peso segue não detectado por desenho (M-11) — nenhuma destas tarefas promete efeito clínico ou prevenção sem piloto.
