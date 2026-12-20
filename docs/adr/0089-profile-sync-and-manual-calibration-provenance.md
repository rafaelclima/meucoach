# ADR 0089 — Sincronia do perfil com dados observados e proveniência de edição manual

**Status:** Aceito e implementado em 2026-12-19 (T-35/F-11/N-01, reauditoria de ciência e dados). Emenda o ADR 0036 (§11: novo `VdotSource.MANUAL`) e registra `R-PROFILE-01`/`R-CAL-05`; sem schema ou migração.
**Data:** 2026-12-19
**Escopo:** `ProfileSyncCalculator`, `CalibrationManualCheck`, `VdotSource`, `OnboardingForm`/`OnboardingViewModel`/`OnboardingScreen`, `ProfileViewModel`/`ProfileScreen`.
**Relacionados:** ADR 0035 (Tier B), ADR 0036 (proveniência de VDOT/previsão), ADR 0049 (dados de saúde), ADR 0004 (motor determinístico), `SPORTS_SCIENCE.md` §4/§7/§14.
**Origem:** T-35 de `docs/TAREFAS_REAUDITORIA_CIENCIA_DADOS_2026-12-19.md` (F-11 e N-01 da reauditoria de 19/12/2026).

---

## 1. Contexto

No caso auditado (dados sintéticos equivalentes):

- o perfil tinha `maxHeartRateObserved = 185` e já havia atividade importada com
  pico de 186 bpm;
- a FC de repouso do perfil (55 bpm) estava dessincronizada das médias recentes
  do Health Connect (7 dias = 50,2 bpm em 6 dias; 30 dias = 48,7 bpm em 29 dias
  em 19/12/2026);
- o par LTHR × pace oscilou (164/376 → 185/376 → 164/376) sem que a edição
  manual de LTHR no perfil registrasse origem/data, e o formulário de edição
  de perfil descartava os campos de proveniência de calibração
  (`vdotSource`/`vdotCalibratedAt`/referência) ao salvar um campo não
  relacionado.

O efeito numérico de cada desvio era pequeno, mas o perfil podia virar uma
fonte silenciosa de erro: um número manual ou observado ficava diferente do
dado que o alimentou sem aviso nem rastro.

## 2. Decisão

### 2.1 Nunca gravar o perfil automaticamente

Importação de atividade e sincronização do Health Connect **nunca** alteram o
perfil. Toda atualização de `maxHeartRateObserved`, `restingHeartRate`,
`lactateThresholdHeartRate` ou `thresholdPace` continua exigindo ação explícita
do usuário (onboarding/edição, calibração ou aceite de uma oferta).

### 2.2 Oferta de FC máxima observada

`ProfileSyncCalculator.maxHeartRateUpdate` compara o maior `maxHeartRate`
(100–250 bpm) das atividades não apagadas com `maxHeartRateObserved` do perfil.
Quando o perfil já tem um valor e o pico importado é maior, a tela de perfil
mostra uma oferta com o maior pico observado, com ações explícitas "Atualizar
para N bpm" e "Manter M bpm". Confirmar atualiza somente a FC máxima vista;
manter esconde a oferta até aparecer um pico maior. Sem valor no perfil ou sem
pico maior, não há oferta. A FC máxima é sempre confirmada por atividade real;
o app não estima FC máxima por idade (`R-CAL-03`).

### 2.3 Oferta de FC de repouso

`ProfileSyncCalculator.restingHeartRateUpdate` usa a janela dos últimos 7 dias
até hoje (SPORTS_SCIENCE §4.1: "medida ou média de 7 dias"), exige pelo menos
3 dias válidos (30–120 bpm) e divergência material de pelo menos 3 bpm em
relação ao valor do perfil. A proposta é a média arredondada. A tela de perfil
mostra a média, o número de dias e as ações explícitas de atualizar ou manter;
nada é gravado sem confirmação. O Health Connect continua fornecendo as médias
usadas pela prontidão; a oferta só alinha o valor do perfil (usado, por
exemplo, no TRIMP). Os limiares (3 dias, 3 bpm) são convenção de produto para
evitar ruído, não alegação fisiológica.

### 2.4 Edição manual de LTHR/ritmo no limite

- O formulário de edição de perfil ganha o campo opcional "Ritmo no limite"
  (2:30–15:00/km; entrada `mm:ss`), ao lado da FC no limite já existente.
- Se o valor manual de LTHR ou ritmo mudar em relação ao perfil, o salvamento
  grava proveniência própria: `vdotSource = VdotSource.MANUAL`,
  `vdotCalibratedAt = hoje` (data local do salvamento) e referência Tier A
  limpa. Quando o ritmo está presente, o VDOT é derivado pelo mesmo inverso a
  88% usado no Tier B (`CalibrationCalculator.vdotForThresholdPace`); sem
  ritmo, o VDOT existente é preservado se apenas a LTHR mudou (e fica nulo se
  o ritmo for removido). Em salvamento sem mudança manual de LTHR/ritmo, a
  proveniência existente é preservada integralmente (corrige a perda de
  `vdotSource`/data/referência em edições de outros campos).
- Se a edição manual divergir da estimativa Tier B calculada a partir dos
  treinos recentes por pelo menos 5 bpm na LTHR ou 10 s/km no ritmo, o
  salvamento para e pede confirmação explícita ("Salvar manual" / "Voltar e
  revisar"). Cancelar não grava nada. A estimativa é carregada somente para
  leitura (`ProfileCalibrationCandidateLoader`); ela não altera o perfil.
- `VdotSource.MANUAL` é proveniência de edição manual, não calibração
  validada: não gera previsão de prova (o `RaceTimePredictor` a trata como
  confiança baixa), não libera rampa cold-start (`R-COLD-01`) e não conta como
  Tier A/B na graduação de nível. Na linha de progresso do Coach aparece como
  "edição manual". O valor de enum é persistido como texto no mesmo campo
  existente; sem schema, coluna ou migração novos.

## 3. Alternativas consideradas

1. **Atualizar o perfil automaticamente ao importar/sincronizar.**
   Rejeitada: viola o princípio de confirmação explícita e o risco de pico de
   FC artefato ou média ruidosa sem consentimento.
2. **Só avisar sem ação na tela.**
   Rejeitada: transforma o aviso em ruído sem caminho de correção; a oferta
   com atualizar/manter mantém a decisão no usuário.
3. **Gravar edição manual sem proveniência ou com a fonte anterior.**
   Rejeitada: foi a causa do par LTHR×pace oscilar sem trilha; manter
   `PERFORMANCE`/`TRAINING_ESTIMATE` após edição manual seria mentira sobre a
   origem.
4. **Rejeitar edição manual divergente.**
   Rejeitada: o usuário pode ter um teste externo válido; o caminho honesto é
   confirmar e registrar a origem manual, sem apresentá-la como calibração
   validada.
5. **Novo campo/tabela de histórico de edições.**
   Rejeitada nesta tarefa: `vdotSource`/`vdotCalibratedAt` já existem; um
   histórico dedicado exige schema/migração próprio e fica para quando houver
   necessidade de auditoria mais fina.

## 4. Consequências

- **Positivas:** o perfil deixa de divergir em silêncio de atividade/Health
  Connect; edição manual fica rastreável e divergente não passa sem
  confirmação; edições não relacionadas deixam de apagar a proveniência de
  calibração.
- **Negativas/custos:** mais um campo no formulário de perfil e uma oferta a
  mais na tela de perfil quando há divergência; `VdotSource.MANUAL` precisa ser
  tratado em previsão de prova, cold-start, graduação e linha de progresso.
- **Limites:** os limiares de divergência (3 bpm de FC de repouso em 7 dias,
  5 bpm de LTHR e 10 s/km de ritmo) são convenções de produto `LIMITED` para
  reduzir ruído; dispensar uma oferta é só de sessão (se o dado continuar
  divergente, a oferta volta ao abrir o perfil de novo). Nenhum dado de saúde
  é reescrito: Health Connect continua sendo a fonte das médias diárias.
- **Fora:** schema/Room, motores de plano/prescrição (`weekly-plan-v17`,
  `daily-prescription-v12`), prontidão/carga/calor, sincronização com Zepp e
  alteração automática de perfil.

## 5. Testes de regressão

- `ProfileSyncCalculatorTest` (ofertas de FC máxima/RHR e divergência manual;
  3 testes) e `CalibrationCalculatorTest` (VDOT a partir do ritmo; +1).
- `RaceTimePredictionTest` (+1: `MANUAL` sem previsão) e `ColdStartAllowanceTest`
  (+1: `MANUAL` não libera cold-start).
- `ProfileViewModelTest` (+4: pico importado oferta sem alterar e só salva com
  confirmação, dispensar mantém; RHR divergente oferta e só salva com
  confirmação, dispensar mantém).
- `ProfileScreenTest` (+2: ofertas de FC máxima e FC de repouso com copy e
  ações explícitas).
- `OnboardingViewModelTest` (+3: LTHR divergente pede confirmação, cancelar não
  grava, ritmo divergente pede confirmação e grava `MANUAL`/data) e
  `OnboardingValidatorTest` (+4: proveniência preservada em edição não
  relacionada, proveniência manual por LTHR/ritmo, parsing/validação do ritmo).
- `OnboardingScreenTest` (+2: campo de ritmo manual e diálogo de confirmação),
  `CoachProgressLabelsTest` (+1: origem manual).
- `StagedImportProcessorTest` (+1: importar pico acima da FC máxima não altera
  o perfil) e `HealthSyncServiceTest` (+1: sincronizar RHR menor não altera o
  perfil).
