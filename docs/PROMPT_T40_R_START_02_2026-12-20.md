# Prompt para a próxima sessão — T-40 (implementar `R-START-02`, schema v30)

Cole o bloco abaixo no início da próxima sessão.

```text
Leia AGENTS.md, docs/PROGRESS.md (sessões T-39 e T-38),
docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md (T-40),
docs/adr/0091-pain-tolerance-safety-signal.md (ACEITO em 20/12/2026 — fonte normativa desta tarefa, integral),
docs/adr/0087-start-to-run-no-wearable.md (§2.4/§2.7 e reconciliação M-7),
docs/adr/0090-initial-dose-and-post-start-bridge-without-weight.md (§1, R-START-02 adiada para T-39/T-40)
e docs/SPORTS_SCIENCE.md (§3, §7.1/§7.3, §9.1/§9.2, §14 R-START-02).

Repositório: /home/rafaellima/Projects/meucoach, branch dev, HEAD = commit da T-39
(ADR 0091 aceito; confira com `git log --oneline -3`). Room v29, motores
weekly-plan-v19 / daily-prescription-v12, 4752 @Test.

Execute SOMENTE a tarefa T-40 — "Implementar R-START-02 (dor/tolerância), schema v30, UI e regras"
(P0-3b, código), conforme docs/PLANO_ACAO_PESO_CORPORAL_2026-12-20.md (T-40)
e o ADR 0091 aceito. NÃO reabrir as decisões do ADR 0091.

Decidido (ADR 0091, aceite explícito do usuário 0 em 20/12/2026):
- Campos opcionais no check-in diário: painLevel0to10: Int? (0–10),
  gaitAltered: Boolean?, painWorseNextDay: Boolean? — null = não respondido,
  nunca 0/false; check-ins legados continuam válidos.
- M-7: soreness 1–5 segue só no Hooper; soreness=5 isolado NÃO dispara
  R-START-02 e pode seguir GREEN. Seção focal opcional sempre visível na UI.
- Condutas: focal >=3/10 isolada reduz/rebaixa (sem qualidade, sem aumento,
  Começo repete); passada alterada ou piora no dia seguinte = descanso;
  combinações pelo nível mais restritivo; persistindo, orientar avaliação.
  Sem diagnóstico, sem prescrever tratamento, sem campo de local anatômico.
- Prontidão intacta: ReadinessCalculator, pesos, renormalização, confiança
  e goldens NÃO mudam. PainTolerance puro é sinal ortogonal (como o calor),
  lido por QualityGate, DailyPrescriptionEngine,
  VolumeProgression/WeeklyPlanGenerator e StartToRunCoordinator.
- Sem EV-* novo: R-START-02 + R-SAFE-01/§9.2, evidência EV-SAW-2016 existente.
- Schema v30 aditivo nullable em daily_check_ins; export/reset incluídos.
- Bumps decididos: daily-prescription-v12 -> v13, weekly-plan-v19 -> v20;
  DailyPrescriptionHash inclui nível + valores nullable;
  PlanningFingerprint (planning-v1) NÃO muda; canonical do replan inclui
  o sinal de dor recente. Coach sem valor bruto novo (ADR 0078).
- P0 não usa peso/altura/IMC/BSA; ADR 0087 vigente, inclusive M-11
  ("IMC não é gate"), até a T-41. T-37/T-38 não mudam (o gate de dor só
  bloqueia aumento sobre base demonstrada; NO_HISTORY/ponte intactos).

Faz (TDD primeiro — teste que falha antes do código):
1. Modelo/dados: DailyCheckIn (+3 campos nullable com require 0–10),
   DailyCheckInEntity, CheckInRepository (dois sentidos), UserDataRepository
   (export com null explícito; reset já apaga daily_check_ins),
   MeuCoachDatabase VERSION 30 + MIGRATION_29_30 aditiva (sem
   fallbackToDestructiveMigration) + schema 30.json.
   Migração testada: dedicada 29->30 (legado NULL, valores preservados) e
   cadeia 1->30.
2. Domínio puro: PainTolerance (CLEAR/REDUCED/REST) com testes de tabela —
   cada gatilho isolado, combinações, null total/parcial, legado,
   soreness=5 isolado com focal null -> CLEAR; nenhum diagnóstico na copy.
3. Integração: QualityGate (novo QualityBlockReason.PAIN_TOLERANCE,
   ruleId R-START-02, após doença/vermelho; braços exaustivos em
   cardTitle()/CoachNextLabels); DailyPrescriptionEngine (REST por
   passada/piora; REDUCED: QUALITY/LONG rebaixam, EASY reduz ou KEEP
   honesto no piso, REST planejado fica, no-plan nunca qualidade/longão,
   Começo reduzido e calor combinado; dia encerrado nunca reescrito);
   VolumeProgression (novo VolumeGrowthBlock.PAIN_TOLERANCE após o gate
   de prontidão; VolumeGates.painToleranceClear default true) +
   WeeklyPlanGenerator (WeeklyPlanInput.recentPainToleranceTriggered
   default false, janela 7 dias derivada na borda) + PlanReplanner
   (canonical/inputsHash); StartToRunCoordinator/StartToRunProgress
   (repetir sem graduar com gatilho na semana anterior, inclusive semana
   12; formatura contínua barrada com gatilho; sem check-ins = adesão atual);
   CompleteSession/SessionClosureReason SEM enum/campo novo (REST fecha
   REST_PRESCRIBED; REDUCED conclui normalmente com evidência).
   Bumps: daily-prescription-v13, weekly-plan-v20. Revisar goldens afetados
   um a um (nada de regeneração em massa); G-START-01/02 e G-START-BRIDGE-01
   devem seguir válidos ou ser justificados.
4. UI: CheckInScreen/CheckInViewModel — seção opcional sempre visível
   ("Dor em um ponto (opcional)"), alvos >=48 dp, TalkBack (dor anunciada
   como "N de 10"; passada/piora em tri-estado Não respondi/Não/Sim);
   salvar segue exigindo só as 4 perguntas atuais; rascunho de 7 dias NÃO
   carrega os campos de dor (só o check-in do mesmo dia); histórico só
   exibe o respondido (nunca null como 0); linguagem não culpabilizadora.
   Testes de UI/Compose/TalkBack; screenshots só após revisão visual.
5. Catálogo/copy: ExplanationCatalog com R-START-02 (só com o emissor da
   T-40); ContentVocabularyTest/ForbiddenVocabulary verdes; Coach sem
   valor bruto novo em fato/prompt/factsUsed (só cita R-START-02 já
   presente na prescrição determinística).
6. Docs na mesma tarefa: SPORTS_SCIENCE (§7.1/§9.2/§13/§14, virar
   "implementada", nova revisão), DATA_MODEL (§3.6 v30 implementado),
   ARCHITECTURE (v30/versões de motor), ADR 0091 (nota de implementação),
   ADR 0087 só se a nota de remissão precisar de ajuste, TESTING.md
   (total @Test), DECISIONS.md, PLANO_ACAO (status T-40), PROGRESS.md
   (sessão T-40). ROADMAP só se necessário.

Não faz:
- Não diagnosticar, não prescrever tratamento/exercício corretivo, não
  adicionar campo de local anatômico nem contador de persistência.
- Não implementar talkTest/runningSec/GUIDED/painScale em
  session_executions (Fase B do ADR 0087), nem R-PLAN-14 completa.
- Não usar peso/altura/IMC/BSA; não mudar "IMC não é gate" (T-41);
  não alterar dose inicial T-37 nem a ponte T-38.
- Não tornar nenhum campo obrigatório; não mexer no score/cobertura/
  confiança de prontidão nem nos pesos do Hooper.
- Não mexer em fixtures/private, docs/private ou _audit_backup;
  não commitar dados reais de saúde; não commitar (faça só se eu pedir
  explicitamente na sessão).

Verificação obrigatória:
- Testes novos falham antes e passam depois (registrar na PROGRESS)
- ./gradlew check (incl. koverVerify) e ./gradlew spotlessCheck verdes
- python3 tools/check_docs.py verde (Room v30, weekly-plan-v20)
- grep de weightKg|heightCm|bmi|BMI|imc|IMC|bodyMass|bodyFat|leanMass
  (com fronteira de palavra) em core/domain/src/main continua vazio
- grep de R-START-02 no código de produção só nos pontos especificados
  (emissor + catálogo), nunca sem emissor
- revisão manual do diff (sem goldens regerados em massa, sem dado real)

Ao final: atualizar docs/PROGRESS.md (e PLANO_ACAO/ROADMAP se aplicável),
resumir o que mudou, verificações e próximo passo (T-41 — decisão de
produto/ADR sobre IMC e contexto de massa; portão, não código).
```
