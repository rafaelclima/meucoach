# AUDITORIA INDEPENDENTE — Adendo importação genérica de celular (§4.2, v1.2)

- **Documento auditado:** `docs/ANALISE_INICIANTE_SEM_VESTIVEL.md` v1.2, §4.2 (F-13..F-15),
  E-14..E-16, R-15, D-11, Q-11 e ajustes (§4.1, §6, §9-F7, §10.2, §11, §12, §13, changelog)
- **Commit auditado:** `a95ec8bf` ("docs: adendo import genérico de celular ao Começo")
- **Verificação:** início em árvore limpa, branch `dev` 2 commits à frente de `origin/dev`
  (`93bea329` prompt desta auditoria sobre `a95ec8bf`); código idêntico entre os dois
  (docs-only). Linhas citadas foram conferidas em `a95ec8bf` via `git show`.
- **Método:** leitura integral do §4.2 e dos trechos alterados; conferência símbolo a
  símbolo no código; Context7 (`/websites/developer_android_health-and-fitness`) +
  referência oficial `ExerciseSessionRecord` (connect-client 1.1.0, a versão do repo em
  `gradle/libs.versions.toml:22`); fetch direto do Strava Help Center (export e
  Health Connect) e do Sensors 2023 (PMC10007219); testes-alvo
  `:core:model:test :core:domain:test --tests "*ActivityModalityTest*" "*GpxParserTest*"
  "*TcxParserSyntheticTest*" "*CalibrationCalculatorTest*" "*RaceAutoCompletionRuleTest*"`
  — `BUILD SUCCESSFUL` (sem dados reais).
- **Não verificado:** import fim a fim de arquivo real do Strava neste aparelho (o
  próprio adendo declara); payload real que o Strava escreve no Health Connect;
  comportamento do Android para o rationale de permissões; formato/contêiner do bulk
  export além do texto da página. Nenhum dado real de saúde foi usado.

---

## Veredito executivo: APROVADO COM MUDANÇAS

Vale **só para o adendo v1.2** (a v1.1 reconciliada não está em julgamento).

**O que se sustenta, com evidência:** o caminho de arquivo existe e está corretamente
descrito no essencial (manifest, share intent, picker, WorkManager, parsers,
`movingTimeSec = null` em GPX/TCX, precedência de modalidade, Tier B só `OUTDOOR`,
`RaceAutoCompletionRule`, projeção elapsed, vínculo só no dia local). A decisão central
— **arquivo basta no piloto; `ExerciseSession` pós-piloto (F7); sem OAuth/backend** —
é o desenho mais simples e coerente com o ADR 0087 §2.7 ("Não implementar agora:
GPS/BLE/`ExerciseSession`"). Nenhum código da Fase A precisa mudar por causa de
F-13..F-15 **no motor/dados**.

**O que não se sustenta como escrito:**

1. **BLOCKER (A-01):** §7.1 afirma que arquivo de outro app "não cria volume
   comprovado no Começo". Falso no motor atual: `RUNNING`/`TREADMILL` importado —
   inclusive `UNKNOWN`, elapsed — vira `StrongRun` com `durationMin = durationSec/60`.
   Pior: na escada, a mesma sessão vale **28 min** via arquivo elapsed (semana 1) e
   **6 min** via `GUIDED`/`runningSec` da Fase B. Misturar as duas unidades na mesma
   base (`strongMinutes`) é o defeito que o adendo devia ter especificado, não
   tolerado em silêncio.
2. **E-14 tem um erro factual:** existe `EXERCISE_TYPE_RUNNING_TREADMILL = 57` no
   connect-client 1.1.0. E o exemplo escolhido se volta contra a proposta: o Strava
   escreve no Health Connect **sem rota** (só tempo/distância/calorias de atividades
   GPS) — logo, para o sub-perfil-exemplo, o F7 via Health Connect seria `UNKNOWN`
   sempre, pior que o GPX atual. O adendo nunca verificou o que cada app escritor
   realmente deposita.
3. **"Fase A inalterada" é verdade de escopo, não de arquivo:** o próprio commit
   `a95ec8bf` alterou o prompt da Fase A (§0 + "Notas ao executor"), e o prompt
   ficou internamente stale no nascimento (HEAD esperado `252582a3`, análise ainda
   citada como v1.1).
4. **F-15 superestima a tolerância:** "a escada avança por adesão" protege a Fase A,
   mas não protege a base de volume pós-Começo nem o pace elapsed exibido; a copy de
   elapsed que mitigaria isso hoje **não existe** no detalhe.

Correções A-01..A-06 são pré-condição para tratar o §4.2 como especificação do F7.
Não invalidam o adiamento do `ExerciseSession` nem a Fase A — invalidam trechos do
texto e exigem uma guarda explícita na Fase B (ver A-01).

---

## Tabela de achados

| ID | Claim | Sev. | Evidência (arquivo:linha / fonte) | Problema | Correção sugerida | Conf. |
|---|---|---|---|---|---|---|
| A-01 | F-15 impacto; §7.1 R-15; R-15 critério | **BLOCKER** | `VolumeReferenceProjection.kt:39-52` (filtra só `sport`+`source != MANUAL`); `VolumeReference.kt:15-27` (`StrongRun`); `SPORTS_SCIENCE.md:701` (`R-PLAN-01` sobre `strongMinutes`); ADR 0087 §2.4 (`runningSec`, nunca elapsed); escada §8.2 semana 1 = 28 total / 6 correndo | §7.1 diz que arquivo "não cria volume comprovado"; o código cria `StrongRun` elapsed inclusive com modalidade `UNKNOWN`. E mistura unidades: arquivo=elapsed (28) vs GUIDED=`runningSec` (6) na mesma base de progressão/mesociclo/graduação | Reescrever §7.1/F-15; adicionar ao critério do F7/Fase B: atividade importada de sessão Começo ou é excluída de `strongMinutes`, ou entra normalizada por regra declarada — nunca somar elapsed com `runningSec`. Golden com sessão walk-run importada | Alta |
| A-02 | E-14 uso; R-15 "baixo atrito" p/ Strava | MAJOR | Strava Help "Health Connect and Strava" (2026-09-18, fetch direto): envia "time, distance, and calorie data from GPS-based activities"; rota/FC não listados; Android Developers workouts: distância/HR/calorias são registros separados, ligados por intervalo | O exemplo do adendo é o pior caso p/ HC: Strava-exemplo deposita sessão **sem rota** ⇒ `hasRealRoute=false` ⇒ `UNKNOWN`; e exige ainda ligar Strava→Health Connect nas configs do Strava (passo por app que o adendo omite). "Sem integração por app" vale p/ arquivo, não p/ ativação do escritor HC | Matriz escritor→payload verificada em aparelho antes do F7; declarar que HC-Strava ≠ rota/modalidade; correção no texto de E-14/R-15 | Alta (doc); média (payload exato) |
| A-03 | E-14 limites: "sem tipo esteira" | MAJOR | Referência oficial `ExerciseSessionRecord` (connect-client 1.1.0): `EXERCISE_TYPE_RUNNING_TREADMILL = 57`; `EXERCISE_TYPE_RUNNING = 56` | Afirmação falsa. Há tipo esteira distinto; o que falta é garantia de que escritores o emitam | Trocar por: "tipo esteira existe (57); uso pelos escritores é heterogêneo e não verificado" | Alta |
| A-04 | R-15 mapeamento futuro | MAJOR | `ActivityImport.kt:11-40` (campos canônicos) e `:124-136` (samples); guia Android: `DistanceRecord`/`HeartRateRecord`/etc. são tipos separados; repositório `ActivityRepository.kt:136-156` (chave sha) | "Tipo+rota+título" esconde o desenho: juntar distância/FC/velocidade por intervalo **e** `dataOrigin`, decidir distância (soma de `DistanceRecord` vs haversine da rota), laps/segments, `sourceId` (`metadata.id`), idempotência de releitura, `parserVersion`, e o conflito de `distanceM ≥ 0` não-nulo com "ausência é null" (AGENTS §3.7) | Tabela campo-a-campo no F7 (fonte, fallback null, proveniência); título/notes nunca como autoridade de modalidade | Alta |
| A-05 | F-13 impacto / R-15 "dedup existente" | MAJOR | `ActivityDeduplicator.kt:64-70` (±1 s início, ±2 s duração, ±1% distância); `ActivityRepository.kt:184-201`; E-16 (erro 2–9,7% em estudos citados) | A tolerância foi feita p/ mesmo arquivo em formatos distintos. HC (distância somada) × GPX (haversine) divergem >1% ⇒ duplicata e volume dobrado; e releitura HC não tem sha, cai na mesma tolerância. O adendo cita a tolerância como virtude sem testar o caso cruzado | Critério F7: dedup por identidade HC (`metadata.id`+`dataOrigin`) + teste cruzado FIT/GPX×HC com distâncias divergindo 3%; avaliar alargamento com risco de fusão falsa no mesmo dia | Alta (mecanismo); média (frequência) |
| A-06 | "Nenhuma mudança na Fase A" (cabeçalho, R-15, §13, changelog); PROGRESS topo | MAJOR | `git show a95ec8bf`: `PROMPT_IMPLANTACAO_FASE_A_COMECO.md` alterado (§0 HEAD + seção "Notas ao executor" linhas 46+); prompt atual: `:8` HEAD esperado `252582a3`, `:15` "análise v1.1"; ADR 0087 **não** foi tocado no commit | Literalmente falso p/ o arquivo do prompt; verdade para o ADR e para o escopo A1–A6. E o prompt nasceu stale: em qualquer HEAD ≥ `a95ec8bf` o "HEAD esperado" já está errado, e o executor é mandado a ler a v1.1 | Reescrever a frase ("ADR 0087 e escopo A1–A6 inalterados; prompt recebeu correções editoriais"); corrigir `:8` e `:15` do prompt (ou datar a expectativa) | Alta |
| A-07 | F-14/PROGRESS: "cura automática ao abrir o detalhe" | MAJOR | `GpxParser.kt:59` e `TcxParser.kt:80` já chamam `deriveModality(..., hasRealRoute(...))` na importação; `ActivityDetailViewModel.kt:140-144` ("Legacy UNKNOWN imports … heal on open"); `ActivityModality.kt:59-99` (limiares) | Importação nova com rota já nasce `OUTDOOR`; a cura é só para legado pré-ADR 0085. O mecanismo descrito está errado (o desfecho coincide). Os limiares (≥10 pts, bbox ≥100 m, path ≥500 m e ≥50%) não foram validados p/ walk-run curto/esparsa — GPS esparso subestima o path | Descrever as duas vias (nasce curado; legado cura ao abrir); tratar os limiares como hipótese a testar no piloto com GPX sintético esparso | Alta |
| A-08 | F-13/E-15: "bulk ZIP"; picker `*/*` | MAJOR | `ActivitiesScreen.kt:238` (`IMPORT_MIME_TYPES = arrayOf("*/*")`); `ImportService.kt:295-321` (só FIT/TCX/GPX); `ImportStaging.kt:133` (64 MiB); Strava Help export (fetch): bulk = "Request download", link por e-mail "may take a few hours" | Bulk ZIP não é caminho viável: o app rejeita ZIP como formato não suportado (e o teto de 64 MiB barra arquivos grandes antes de qualquer unzip). O adendo lista a opção sem avisar. O picker `*/*` mostra tudo (inclusive fotos/ZIP) a um iniciante | Remover bulk da lista de caminhos ou declarar "exige descompactar fora do app"; no F7, avaliar restringir MIME e/ou ZIP de atividade única | Alta (app); bulk-ZIP não verificado na página |
| A-09 | F-15 tolerância; §11 risco; R-15 copy | MAJOR | `ActivityDetailFormatters.kt:43-45` (sem `movingTimeSec`, omite "Movimento" — sem aviso de elapsed); `GpxParser.kt:160-168` (pace sobre duração total); `CoachRunAnalysisLabels.kt:48` (só exibe se presente) | A mitigação "copy declara elapsed" não existe hoje; está deferida ao F7 no critério do R-15, mas §11 a lista como mitigação presente e o piloto (§10.2) pergunta se "pausas inflaram" sem dar ao usuário o rótulo. Pace elapsed de walk-run é exibido como pace comum | Decidir explicitamente: (a) incluir aviso "tempo total" no detalhe já na Fase A (copy apenas, emenda consciente ao A3), ou (b) registrar risco aceito no piloto. Não deixar implícito | Alta |
| A-10 | F-13 impacto: vínculo com atraso | MINOR | `OfferImportedRun.kt:31-36` (só `today`); `CompleteSession.kt:133-135` (data local igual à da sessão); `VolumeReference.kt:11-13` (não vinculada conta volume, não adesão) | "Vínculo manual no Hoje" é vago: importar no dia seguinte não gera oferta; sem vínculo, a sessão **não conta adesão** (escada repete) mas **conta volume elapsed** — divergência que o adendo não traça | Descrever o caminho real de vínculo tardio e a divergência adesão×volume; protocolo do piloto: instruir importação no mesmo dia ou aceitar pelo manual |
| A-11 | E-16 síntese "~1–4%"; frase do elapsed | MINOR | Sensors 2023 Tabela 1 (telefones: 0,63%/1,03%/1,70% a 5/10/20 km; 1 participante, mesma rota, corrida contínua); JMTM 2017 (Runkeeper MAPE 3,28% correndo / 4,43% caminhando; 1 participante); estudo 2022 (MAPE 2,27–9,73% — citado na mesma célula do E-16) | A faixa 1–4% é costurada de estudos heterogêneos e contradiz o 9,73% da própria célula. "O viés de elapsed domina o erro de GPS" é julgamento plausível, não medição — aparece como bullet de evidência | Substituir a faixa por valores por estudo; rebaixar a frase a julgamento declarado; notar que % cresce em trajetos curtos/lentos de iniciante | Alta |
| A-12 | F-15 afirmação: gates da progressão | MINOR | R-05/ADR §2.3: ≥80% adesão; R-START-01: repete se <2/3 | F-15 funde os dois critérios ("adesão ≥2/3 … teto +6%/+10 min") como se fossem um gate só | Separar: repetição da escada (<2/3) × liberação de progressão (≥80%, RPE ≤6, talk test) | Alta |
| A-13 | R-15 permissão/privacidade subestimadas | MINOR | Context7/guia: rota de terceiros em background ⇒ `ConsentRequired` mesmo com "Always allow" — leitura exige interação deliberada; `AndroidManifest.xml:61-64` (rationale declarado; nenhum handler localizado — não verificado); `PRIVACY.md:29`; `PRODUCT.md:191` (reset não apaga HC) | O desenho F7 não pode ser WorkManager/auto-sync de rota; `READ_EXERCISE_ROUTES` expõe rota precisa de todos os apps/tipos no intervalo consultado (minimizar janela/tipo); releitura pós-reset pode ressuscitar; título/notes são texto livre pessoal | Fluxo foreground-only no critério do F7; atualização de `PRIVACY.md`; teste do rationale; regra de minimização (janela, só corrida) | Alta (requisitos); média (Play/rationale) |
| A-14 | Consistência editorial | MINOR | §4.2 (linha 396) **antes** de §4.1 (linha 463); §1.1 e §3.3 sem F-13..F-15; Apêndice A sem refs de E-14..E-16; Apêndice B sem linhas F-13..F-15; §9.1 sem testes HC; `ROADMAP.md:685-688` já prevê F5/`ExerciseSession` (ADR 0085, FR-007) sem reconciliação com o "F7" da análise; R-12 (`:566`) ainda diz "sem GPS obrigatório" sem a interação de rota | Numeração invertida, rastreabilidade incompleta e dois nomes (F7 × F5-ciclo 2) para a mesma entrega | Checklist editorial na errata: reordenar ou renumerar, completar apêndices, reconciliar F7≡F5/FR-007, atualizar R-12 | Alta |
| A-15 | F-13 confiança "Alta" p/ arquivo Strava | MINOR | Strava Help: Original = "in many cases … FIT" e formato do upload original; repositório só tem GPX sintético (`ARCHITECTURE.md:125`); nenhum fixture Strava | Para atividade gravada **no app do celular**, o formato do "Original" não é verificado; "em geral FIT" é frase da página p/ uploads em geral. Confiança alta não se sustenta p/ o dialeto específico | Baixar confiança p/ a parte Strava-específica; item do piloto: registrar formato/tamanho reais do arquivo exportado |
| A-16 | F-14 falsificador / Tier B | NIT | `CalibrationCalculator.kt:216-219` (fallback legado conta esforços sem modalidade quando `efforts` vazio) | "UNKNOWN nunca calibra Tier B" vale no wiring atual (efforts sempre passados em `CalibrationViewModel.kt:82`), mas o fallback legado existe e não é mencionado | Nota de rodapé com a ressalva do fallback legado |

### O que foi verificado e está certo

- **Manifest** (`AndroidManifest.xml:5-8,17-22,66-88`): só permissões de sono/RHR/HRV/
  SpO₂; remoção de `ACCESS_FINE/COARSE_LOCATION`; `SEND`/`SEND_MULTIPLE` com os MIME
  citados. ✔
- **Pipeline** (`ShareIntentReader.kt:8-31` → `MainActivity.kt:60-67` →
  `ImportCoordinator.kt:20-36` → `ImportStaging.kt:36-72` → `ImportWorker.kt:19-55` →
  `StagedImportProcessor.kt:24-73` → oferta/auto-conclusão): existe e corresponde ao
  descrito; picker `OpenMultipleDocuments` com `*/*` (`ActivitiesScreen.kt:50-57,238`). ✔
  (Ressalva de linha: o teto de 64 MiB está em `ImportStaging.kt:133`, não em 36–72.)
- **Health Connect hoje** (`HealthConnectDailySource.kt:61-66,81-144`): só
  sono/RHR/HRV/SpO₂; nenhum `ExerciseSessionRecord` em `*.kt`. ✔
- **Modalidade** (`ActivityModality.kt:36-48,59-107`): precedência esteira > outdoor
  explícito > rota real > `UNKNOWN`; fonte `null` se `UNKNOWN`; `GpxParser.kt:59,188-196`
  e `TcxParser.kt:80` conforme descrito. ✔ (mecanismo da cura: ver A-07)
- **Tier B / prova** (`CalibrationCalculator.kt:214-248`, `CalibrationCandidateDetector.kt:51`,
  `RaceAutoCompletionRule.kt:115-123`): só `OUTDOOR` conta e pré-preenche; esteira/
  `UNKNOWN` exigem confirmação. ✔ (ressalva A-16)
- **Elapsed** (`FitParser.kt:92-95` só FIT com moving; `TcxParser.kt:129`,
  `GpxParser.kt:74` `null`; pace sobre total `GpxParser.kt:160-168`;
  `VolumeReferenceProjection.kt:44` `durationMin = sec/60`;
  `TrainingSignals.kt:62-69` `LoadActivity(durationSec)`): mecanismo correto. ✔
  (interpretação: ver A-01/A-09)
- **Dedup prioridades** (`ActivityDeduplicator.kt:80-86`: FIT 5 > TCX 4 > GPX 3 >
  HC 2 > MANUAL 1; `RUNNING≈TREADMILL`: `:77-78`): valores corretos. ✔ (tolerância: A-05)
- **FR-007** (`DATA_MODEL.md:439`, `ARCHITECTURE.md:119`, `PRODUCT.md:74`): planejado,
  não lido. ✔

---

## Tabela de evidência (E-14..E-16)

| Citação | Claim do documento | Veredito | Correção |
|---|---|---|---|
| E-14 — Android Health Connect workouts (guias 2026, connect-client 1.1.0) | Sessão central; rota lida separadamente via `getExerciseRoute`; rota de terceiros em background ⇒ `ConsentRequired`; `READ_EXERCISE` + `READ_EXERCISE_ROUTES`; escrita exige `WRITE_EXERCISE_ROUTE`; sem tipo esteira | **PARCIAL** — núcleo confirmado via Context7 e guia oficial (incl. background ⇒ `ConsentRequired` mesmo com Always allow); **falso** no "sem tipo esteira" (`RUNNING_TREADMILL=57`); omite que distância/FC/calorias são registros separados a juntar por intervalo+origem, e que o fluxo tem de ser foreground | Corrigir o tipo; acrescentar junção de métricas e fluxo por interação deliberada (A-02/A-03/A-04/A-13) |
| E-15 — Strava Help Center, export (2026-09-14) | Só no site; Original (em geral FIT); GPX vazio sem GPS; `/export_tcx` só próprios com GPS; bulk ZIP | **CONFIRMADO com ressalva** — fetch direto da página (escrita 2026-09-14) confirma site-only, Original/FIT "em muitos casos", GPX ilegível/vazio sem GPS, TCX só próprios com GPS. "Bulk ZIP": a página diz "Request download" com link por e-mail em horas; o contêiner ZIP não foi verificado no texto — e o app rejeita ZIP (A-08) | Manter, trocando "bulk ZIP" por "bulk sob solicitação" e avisando o rejeito de ZIP |
| E-16 — Sensors 2023; J Sports Sci 2015; JMTM 2017; 2022 | Celular erra ~1–4%; suficiente p/ monitoramento, insuficiente p/ pace/Tier B | **PARCIAL / overreach de síntese** — as fontes existem e os números pontuais conferem (Sensors: 0,63–1,70% em telefones; Motion X ≤3% variação/2,4 km; Runkeeper 3,28%/4,43% MAPE; 2022: 2,27–9,73%), mas "1–4%" costura amostras de 1 participante, corrida contínua e rotas longas em adultos treinados. Walk-run de iniciante (curto, lento, com paradas/curvas) está fora do envelope; os limites declarados não cobrem essa extrapolação | Valores por estudo; declarar a extrapolação como hipótese (A-11) |
| F-15 frase via E-16 | "o viés de elapsed domina o erro de GPS no walk-run urbano" | **Julgamento, não medição** — nenhuma fonte citada mediu elapsed×GPS em walk-run; a frase entra como bullet de evidência | Mover para julgamento explícito ou remover; ligar ao A-01 (a unidade errada é o problema, não o % do GPS) |
| E-11 (reusada na matriz p/ F-14) | GPS de celular como fase 2, confiança média | **Duplicação** — E-16 já estende E-11; a matriz citar os dois sugere corroboração independente | Citar só E-16 em F-14, ou declarar E-11 ⊂ E-16 |

---

## Omissões e riscos não cobertos

1. **Matriz de escritores HC não existe.** Quem deposita `ExerciseSessionRecord`
   (Samsung Health? Google Fit? Zepp? Strava?) e com quê (rota, distância, FC,
   tipo esteira) é desconhecido; sem isso o F7 é chute. O `ROADMAP.md:696` já
   mandava validar o Zepp neste contexto.
2. **Share direto do app do Strava** não oferece o MeuCoach (filtros MIME do
   manifest são de arquivo); o caminho real é navegador → download → picker/share
   de arquivo. Não testado em aparelho (declarado).
3. **Pausa no app gravador:** se o usuário pausar nas caminhadas, timestamps/duração
   do GPX/TCX mudam de semântica; não discutido.
4. **Outros consumidores de `Activity`:** records/PRs e comparação usam pace elapsed;
   `LevelGraduationEngine` consome `strongRuns` (mitigado por exigir carga objetiva/
   calibração — verificado em `LevelGraduationContextBuilder.kt:67-85`), mas a base
   hidrata igual (A-01). Coach trata `movingTimeSec=null` honestamente
   (`CoachRunAnalysis.kt:165`, `CoachMissingFact.MOVING_TIME`).✔
5. **Duas sessões no mesmo dia** (ex.: manhã/tarde) com tolerância ±1 s/±2 s: risco de
   fusão falsa se a tolerância for alargada p/ HC — não avaliado.
6. **Races no Começo:** `RaceAutoCompletionRule` auto-conclui `OUTDOOR` elegível;
   a guarda do ADR 0087 §2.5 é na criação da prova, não na conclusão — interação
   com import de celular não auditada (não verificado no fluxo completo).
7. **Fuso/viagem:** vínculo exige data local igual (`CompleteSession.kt:133-135`);
   importar após viajar cruza o dia — fricção maior que o admitido.
8. **Acessibilidade/erros do picker `*/*`:** arquivo errado (foto/ZIP) gera rejeito
   genérico; para iniciante absoluto o custo aparece no piloto, não no texto.
9. **Reset/export do F7:** fonte HC não é apagada pelo reset (`PRODUCT.md:191`);
   sem regra de época/identidade, reimportar ressuscita a sessão.
10. **Amostras grossas/esparsas:** escritores podem depositar rota com poucos pontos
    ou só resumo; `hasRealRoute` ignora `horizontalAccuracy` (presente em
    `ExerciseRoute.Location` e ausente no GPX) — cura falsa por wander urbano é
    possível e não discutida.

---

## Recomendação de próximo passo

**Decisão mantida:** R-15 como adiamento está certo. O que muda é o texto e a
especificação antes de qualquer código do F7.

### Correções ao adendo (v1.3, docs-only, antes de usar §4.2 como spec)

1. §7.1/F-15: corrigir o volume (A-01) e criar a regra de unidade única
   (elapsed ≠ `runningSec` na mesma base).
2. E-14: corrigir o tipo esteira (A-03); E-16: valores por estudo + frase do
   elapsed como julgamento (A-11); F-14: duas vias de cura (A-07).
3. Cabeçalho/R-15/§13/changelog: trocar "nenhuma mudança na Fase A" por
   "ADR 0087 e escopo A1–A6 inalterados; prompt com correções editoriais" e
   corrigir o prompt (`:8` HEAD, `:15` versão) (A-06).
4. Bulk ZIP fora dos caminhos viáveis ou com o passo de descompactação externa (A-08).

### Decisão consciente sobre a Fase A (única mudança que recomendo)

Adicionar ao **A3** do prompt apenas a copy do detalhe ("tempo total" quando
`movingTimeSec == null`), sem motor, sem schema: é o menor custo para não exibir
pace elapsed de walk-run como se fosse pace de corrida durante o piloto. Se for
recusado, registrar o risco como aceito no protocolo — em vez de §11 fingir a
mitigação (A-09). Com isso, a frase honesta passa a ser "Fase A + 1 item de copy".

### O que vai para o F7 (pós-piloto, com ADR próprio se necessário)

- Matriz escritor→payload testada em aparelho (Strava-HC sem rota incluso), com
  sessões sintéticas/de teste do aparelho — nunca dados reais no repo.
- Mapeamento campo-a-campo p/ `Activity` (junção por intervalo+`dataOrigin`,
  decisão de distância, laps/segments, proveniência e fallback `null`).
- Fluxo foreground por interação (rota de terceiros ⇒ `ConsentRequired` em
  background), rationale de permissão testado, `PRIVACY.md` atualizado,
  minimização por janela/tipo.
- Dedup por identidade HC + teste cruzado de tolerância (A-05) e guarda de unidade
  elapsed×`runningSec` (A-01), com goldens.

### O que não vai para o F7

- OAuth/backend por app; auto-sync em background de rotas; GPS nativo/BLE
  (continuam com ADR próprio); pace/Tier B a partir de sessão HC esparsa;
  modalidade inferida de título/notes como autoridade; bulk ZIP como caminho do
  piloto; promessa de que HC resolve o caso Strava (resolve outros escritores).

### Alternativa mais barata a avaliar antes do código do F7

Se o piloto mostrar que a fricção é só "achar o arquivo", um cartão de instruções
(modo desktop do navegador → Export Original/GPX → importar) + restrição dos MIME
do picker pode entregar a maior parte do valor sem o adapter HC. O HC só se paga
se houver escritor com rota/distância fiável no aparelho-alvo — evidência que
hoje não existe.
