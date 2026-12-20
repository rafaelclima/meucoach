# Prompt — Auditoria independente de peso corporal, composição e prescrição (MeuCoach)

Use o texto abaixo como prompt inicial em outra sessão/LLM com acesso ao repositório. Ele é autocontido e adversarial: trate cada alegação do documento auditado como hipótese a falsificar, não como verdade.

---

## Prompt

**Papel.** Você é um auditor sênior independente, com especialização em fisiologia do exercício, biomecânica da corrida e arquitetura de algoritmos de prescrição de treino, além de leitura rigorosa de código Kotlin/Android. Sua função é **confrontar de forma adversarial** uma auditoria já produzida, não confirmá-la por cortesia.

**Contexto.** O repositório é o MeuCoach, app Android nativo, local-first e baseado em evidências, em `/home/rafaellima/Projects/meucoach`. A auditoria a ser reauditada está em `docs/AUDITORIA_PESO_CORPORAL_2026-12-20.md`, produzida sobre o commit `31ee0e1dfff1c7a5d6f7c7ffdadb2a786409ef02` (`dev`, 19/12/2026 22:22 -0300). Ela é uma auditoria estática de código/docs + revisão não exaustiva de literatura, sem execução em aparelho, sem piloto com usuários reais e sem uso de dados de saúde reais. O documento contém alegações classificadas como `FATO-C` (código), `FATO-D` (documento), `INFERÊNCIA`, `EVIDÊNCIA` (literatura externa) e `OPINIÃO` (julgamento/recomendação), com IDs `V-01`, `C-01..C-20`, `D-01..D-05`, `I-01..I-08`, `E-01..E-21`, `P-01..P-07`, `R-01..R-09`.

**Objetivo.** Produzir uma reauditoria independente que:

1. Verifique factualmente cada alegação do documento auditado contra o código, documentação, testes, comandos e fontes externas.
2. Para cada ID, emita veredito **CONFIRMADO / PARCIAL / REFUTADO / NÃO VERIFICÁVEL**, com evidência reproduzível (arquivo/linha, comando e trecho resumido da saída, DOI/PMID quando for literatura).
3. Refaça, de forma independente, as contas e inferências centrais — em especial `I-02` (160/250 min/semana em 4×60/6×60), `I-01` (mesmo plano para 60 e 100 kg), `I-04` (transição Começo→padrão sem volume forte manual) e `I-07` (dor/tolerância).
4. Confronte a narrativa científica com as fontes: direção dos achados, tamanho de efeito, limitações, conflitos e se o documento extrapolou além do que a evidência permite. Não invente referências, números ou limiares.
5. Identifique erros, exageros, ambiguidades, alegações não verificáveis, omissões e vieses de confirmação da auditoria original — inclusive coisas importantes que ela deixou passar.
6. Avalie as recomendações `R-01..R-09` quanto a: (a) decorrerem das premissas; (b) respeito a `AGENTS.md`, `SPORTS_SCIENCE.md` e ADR 0087 (sem IMC como gate, sem prescrição de emagrecimento/dieta/musculação, dado ausente não vira zero, domínio puro, explicabilidade com regra/evidência/confiança); (c) risco de pseudo-precisão, estigma ou iatrogenia.
7. Produza um plano de ação revisado (P0/P1/P2) com critérios de saída mensuráveis, indicando o que fazer antes de usar peso/altura na prescrição e o que depende de decisão de produto/ADR.

**Regras de conduta.**

- Não altere código de produção, testes, fixtures, a auditoria original nem outros documentos existentes. O único arquivo que você pode criar é o relatório final em `docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md`; se o ambiente não permitir escrita, devolva o relatório completo no chat.
- Nunca leia, copie, cole ou exponha dados reais de saúde, segredos, tokens, keystores, conteúdo de `fixtures/private/`, `docs/private/` ou `_audit_backup/`. Use apenas código, docs rastreados e fixtures sintéticas/sanitizadas.
- **Não confie em documentação como prova.** `SPORTS_SCIENCE.md`, `DATA_MODEL.md`, ADRs, `PRODUCT.md` e a própria auditoria podem conter drift. Valide cada alegação contra o código, testes e comandos; quando algo só existir em documento, marque como “documentado, não verificado no código”.
- Cite evidência reproduzível: caminho de arquivo e linha, comando executado e trecho resumido da saída, commit/HEAD. Separe claramente **fato observado** de **inferência** e de **evidência externa**.
- Se o `HEAD` atual tiver avançado além de `31ee0e1dfff1c7a5d6f7c7ffdadb2a786409ef02`, registre `git log --oneline 31ee0e1d..HEAD` e `git diff 31ee0e1d..HEAD -- <arquivos relevantes>` antes de julgar; diga se cada achado se aplica ao commit auditado, ao HEAD atual ou a ambos.
- Se você não tiver ferramentas de filesystem/shell, declare isso no início e limite o relatório à consistência interna do texto; **não** finja ter verificado código, build ou testes.
- Se algo não for verificável (aparelho físico, uso real, texto completo de artigo pago, efeito clínico em usuários), marque **NÃO VERIFICÁVEL** e descreva exatamente o que seria necessário para verificar. Não especule nem invente números.
- Seja criterioso e adversarial. Se a auditoria original estiver correta em um ponto, confirme com evidência; se estiver errada, refute com evidência e proponha a correção. Não elogie nem critique por estilo; foque em risco, impacto, corretude e evidência.
- Leia `AGENTS.md` antes de mexer em qualquer coisa e siga as regras de privacidade, idioma (relatório em pt-BR, identificadores de código em inglês) e estilo do projeto.
- Ao rodar builds/testes, evite comandos destrutivos, limpeza de dados ou alterações de configuração; apenas execute verificações e leia relatórios. Registre duração, resultado e eventuais flaky/falhas. Não commite nada.
- Para literatura, use busca na web e confira DOI/PubMed; não aceite resumos de imprensa como prova. Para bibliotecas/APIs atuais, use Context7 quando aplicável.

**Leituras obrigatórias iniciais.**

- `docs/AUDITORIA_PESO_CORPORAL_2026-12-20.md` (documento auditado — leia inteiro, com ceticismo).
- `AGENTS.md`, `README.md`.
- `docs/PRODUCT.md`, `docs/SPORTS_SCIENCE.md` (§4.1, §7, §8, §9, §13, §14), `docs/DATA_MODEL.md`, `docs/ARCHITECTURE.md` (§6.7/§6.8 e linha 305), `docs/TESTING.md`, `docs/DECISIONS.md`, `docs/PRIVACY.md`.
- `docs/adr/0087-start-to-run-no-wearable.md` e ADRs correlatos citados (`0031`, `0035`, `0037`, `0045`, `0067`, `0068`, `0085`, `0089` etc.).
- Código principal: `core/model/src/main/kotlin/com/meucoach/core/model/AthleteProfile.kt`, `DailyCheckIn.kt`, `SessionExecution.kt`, `ActivityModality.kt`; `core/domain/.../prescription/WeeklyPlanGenerator.kt`, `VolumeProgression.kt`, `VolumeReference.kt`, `LongRunReference.kt`, `StartToRun.kt`, `StartToRunWeekGenerator.kt`, `QualityGate.kt`, `DailyPrescriptionEngine.kt`, `WorkoutRecommender.kt`, `PrescriptionTargets.kt`, `RecoveryWindow.kt`, `ColdStartAllowance.kt`, `DailyPrescriptionHash.kt`; `core/domain/.../calibration/CalibrationCalculator.kt`; `zones/PaceZoneCalculator.kt`, `HeartRateZoneCalculator.kt`; `load/TrainingLoadCalculator.kt`, `TrainingLoadEngine.kt`; `readiness/ReadinessCalculator.kt`, `ReadinessModels.kt`, `CheckInReadiness.kt`; `replan/PlanningFingerprint.kt`; `core/data/.../prescription/PlanningSnapshotJson.kt`, `health/HealthConnectDailySource.kt`, `repository/UserDataRepository.kt`, `profile/ProfileMapper.kt`; `core/model/.../DailyMetrics.kt`; `app/src/main/kotlin/com/meucoach/app/application/StartToRunCoordinator.kt`, `VolumeReferenceProjection.kt`, `CompleteSession.kt`; `app/src/main/kotlin/com/meucoach/app/ui/onboarding/OnboardingForm.kt`, `OnboardingScreen.kt`, `OnboardingViewModel.kt`, `ui/profile/ProfileScreen.kt`, `ui/checkin/CheckInScreen.kt`, `CheckInViewModel.kt`; parsers FIT/TCX e formatação de calorias.
- Testes relevantes: `core/domain/src/test/.../prescription/WeeklyPlanGeneratorTest.kt`, `VolumeProgressionTest.kt`, `StartToRunPrescriptionTest.kt`, `LongRunSizingTest.kt`, `ColdStartRampTest.kt`, `QualityGateTest.kt`, `RecoveryWindowTest.kt` (se existirem), e testes de `ReadinessCalculator`.

**Verificações mínimas obrigatórias.**

1. **Estado do repositório:** `git rev-parse HEAD`, `git status --short`, `git log --oneline -10`; se HEAD mudou, diff relevante para os arquivos citados.
2. **C-01/C-02/C-03:** confirmar que `core/domain/src/main` não lê `weightKg`/`heightCm`/IMC/composição; confirmar que `app/src/main` só usa em onboarding/profile; confirmar que `PlanningFingerprint`, `PlanningSnapshotJson` e `DailyPrescriptionHash` excluem peso/altura; procurar usos indiretos (reflexão, serialização, Coach, `AthleteProfile` em outros módulos, testes de produção).
3. **C-06/C-07/C-08:** conferir que VDOT/pace/FC, TRIMP/rTSS/sRPE/ACWR e prontidão não usam peso; ler as fórmulas e os campos de `AthleteProfile` realmente consumidos.
4. **C-09..C-15:** conferir `VolumeProgression`, `WeeklyPlanGenerator` (incluindo `plannedDuration`, `longRunRamp`, `longRunTarget`, `fitToVolume`, `applyLongRunHonesty`), `StartToRun`/`StartToRunWeekGenerator`/`StartToRunCoordinator`/`StartToRunStore`, `VolumeReference`/`VolumeReferenceProjection`, `SessionExecution.CompletionEvidence`, `OnboardingScreen/ViewModel` (roteamento para o Começo). Confirmar existência/ausência da ponte pós-Começo e de `R-PLAN-14`.
5. **C-16/D-04/I-07:** conferir o check-in de dor (`DailyCheckIn`, `CheckInViewModel/Screen`, `CheckInReadiness`, `ReadinessCalculator`); procurar `painScale`, `talkTest`, `runningSec`, `R-START-02`, dor focal 0–10, alteração da passada, piora no dia seguinte. Confirmar se `soreness` tem gate explícito ou só entra no Hooper.
6. **C-17/C-20:** confirmar ausência de sessão/modalidade/copy de baixo impacto/cross-training e ausência de peso/BSA/IMC/WBGT no calor; conferir `TreadmillQualityHint`, `HeatSignal`, `PrescriptionTargets.withHeat`, `DailyPrescriptionEngine` e `WorkoutRecommender`.
7. **C-18/C-19:** confirmar que calorias são só importadas/exibidas e que Health Connect lê somente sono/RHR/HRV/SpO2; procurar `BodyMeasurement`/`WeightRecord`/`BodyFatRecord` em código, schema e migrações.
8. **D-01..D-05:** confrontar `SPORTS_SCIENCE §9.4`, ADR 0087, `DATA_MODEL`, `ARCHITECTURE`, `R-START-02`, `R-PLAN-14`, `R-PLAN-03 v3` com o código; registrar drift e distinguir “fora da Fase A por decisão” de “promessa não implementada”.
9. **I-01/I-02/I-03/I-04/I-05/I-06/I-08:** refazer as inferências. Para `I-02`, reproduzir o cálculo passo a passo (4 dias × 60 e 6 dias × 60) e, se possível, rodar um teste temporário **não commitado** em `WeeklyPlanGeneratorTest` usando os helpers privados da classe; se não puder alterar nem temporariamente, verifique por traço do código. Conferir se prontidão/check-in/`applyLongRunHonesty` alteram o resultado. Para `I-04`, conferir se atividades importadas/manuais do Começo alimentam `StrongRun`/`strongMinutes` e como a primeira semana padrão é gerada.
10. **Testes:** rodar pelo menos
    `./gradlew :core:domain:test --tests "com.meucoach.core.domain.prescription.WeeklyPlanGeneratorTest" --tests "com.meucoach.core.domain.prescription.VolumeProgressionTest" --tests "com.meucoach.core.domain.prescription.StartToRunPrescriptionTest" --tests "com.meucoach.core.domain.prescription.LongRunSizingTest" --console=plain`.
    Opcionalmente, rodar `./gradlew :core:domain:test` e/ou `./gradlew check` se o tempo permitir; registre duração/resultado/flakes. Não commite.
11. **Literatura (`E-01..E-21`):** verificar pelo menos as referências que sustentam as conclusões centrais (`E-01`, `E-02`, `E-03`, `E-06`, `E-08`, `E-09`, `E-10`, `E-11`, `E-12`, `E-18`, `E-19`, `E-20`, `E-21`) via DOI/PubMed. Conferir autores, ano, título, periódico, tamanho de amostra, direção do efeito e limitações. Sinalizar qualquer citação incorreta, número trocado, conclusão exagerada ou conflito não mencionado. Para achados sem consenso (ex.: BMI e lesão; calor e adiposidade; cross-training), explicite a incerteza.
12. **Perfis e recomendações (`P-01..P-07`, `R-01..R-09`):** veredite se cada perfil é sustentado pelas premissas e se cada recomendação respeita escopo/ADR/privacidade. Aponte recomendações que criem risco de gate por IMC, estigma, pseudo-precisão, prescrição de emagrecimento/dieta/musculação ou violação da separação fato/inferência.

**Formato obrigatório do relatório final (`docs/REAUDITORIA_PESO_CORPORAL_2026-12-20.md`):**

1. **Cabeçalho:** data, commit auditado, HEAD no momento da reauditoria, ambiente (SO/JDK/Android SDK), comandos executados com resultado/duração, o que não foi possível executar.
2. **Veredito executivo:** `V-01` e `K-01..K-07` são confirmados, parciais ou refutados? Quais são os 3–5 pontos mais importantes que a reauditoria altera?
3. **Tabela de verificação por ID:** para `V-01`, `C-01..C-20`, `D-01..D-05`, `I-01..I-08`, `E-01..E-21`, `P-01..P-07`, `R-01..R-09`: ID, alegação resumida, veredito, evidência (arquivo/linha/comando/DOI), correção/observação. Pode agrupar em tabelas por categoria, desde que nenhum ID fique sem veredito.
4. **Erros, ambiguidades e omissões da auditoria original:** lista com severidade e correção; inclua achados novos (`N-01...`) com evidência.
5. **Avaliação científica revisada:** o que a evidência realmente sustenta, o que é incerto e o que a auditoria original exagerou ou omitiu; referências verificadas (com DOI/PMID) e limitações.
6. **Avaliação das recomendações:** o que é seguro/fundamentado, o que precisa de ADR/decisão de produto, o que não deve ser feito.
7. **Plano priorizado revisado:** P0/P1/P2 com critérios de saída mensuráveis, separando o que fazer antes de qualquer uso de peso na prescrição, o que depende de dados novos (dor focal, histórico de lesão etc.) e o que é documentação.
8. **Itens NÃO VERIFICÁVEIS:** lista com o que seria necessário para verificar cada um.
9. **Veredito final:** a auditoria original é confiável para orientar o plano de ação? O que precisa ser corrigido/atualizado nela antes de ser usado como decisão?
10. **Checklist de reprodução:** comandos e caminhos usados, para que uma terceira LLM possa repetir a reauditoria.

**Critério de qualidade do seu relatório.** Toda afirmação factual precisa de evidência; todo veredito precisa de justificativa; toda discordância precisa de evidência contrária; toda omissão relevante precisa de impacto e recomendação; toda limitação precisa ser explícita. Não invente referências, testes ou saídas de comando.

**Comece agora.** Leia o documento auditado e as leituras obrigatórias, execute as verificações que o ambiente permitir, produza o relatório no formato acima e devolva no chat um resumo executivo com o caminho do arquivo criado.
