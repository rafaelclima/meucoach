# ADR 0102 — Leitura unificada da corrida e insights por amostras

**Status:** **Aceito em 27/12/2026 pelo usuário 0** (Fase 2 da auditoria
`docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md`, itens PRD-05/PRD-07).
**Data:** 2026-12-27
**Escopo:** leitura determinística da corrida no detalhe (composição na UI) e
fallback de insights por amostras em `core:domain`. Sem regra fisiológica nova,
sem LLM, sem schema/migração, sem mudança de motor/prescrição.
**Relacionado:** `AGENTS.md` §3.2/§3.5/§3.7/§5; `docs/SPORTS_SCIENCE.md` §5.5
(revisão 1.59), `R-ACT-01`, `R-ACT-02`; ADR 0085 (modalidade/copy);
ADR 0101 (distância ausente); `docs/AUDITORIA_CORRIDAS_DETALHE_2026-12-27.md`
(PRD-05/PRD-07).

---

## 1. Contexto

A auditoria de 27/12/2026 encontrou a resposta a “o que esta corrida me ensina?”
fragmentada e, em parte, genérica:

- **PRD-05:** o detalhe espalha a leitura em até quatro cards (comparação,
  “LEITURA DO COACH”, gráfico, zonas, calibração, trechos, rota, Story e
  insights). Em corrida livre, o destaque em lima vira elogio genérico
  (“Corrida feita”/“Cada corrida conta”), sugere participação de IA no que é
  determinístico e não diz nada verificável. “O que aprendemos” só existe com
  ≥ 2 voltas; GPX não gera voltas e nunca recebe observação útil.
- **PRD-07:** seções ausentes ficam em silêncio, sem motivo nem próximo passo;
  o aviso de amostras aparece no rodapé; a dica pós-import promete o que o
  arquivo não trouxe.

O domain já tinha `ActivityInsightsCalculator.calculate(laps, modality)` com
`R-ACT-01` (pacing) e `R-ACT-02` (deriva cardíaca), mas só aceitava voltas.
Atividades GPX (e FIT/TCX sem voltas utilizáveis) carregam séries temporais
(`ActivitySample`: `offsetSec`, `speedMps`, `heartRate`) que permitem a mesma
leitura sem inventar uma regra nova.

## 2. Decisão

### 2.1 Leitura unificada e determinística no detalhe (PRD-05/PRD-07)

- A tela de detalhe apresenta um **bloco único “Leitura da corrida”** logo após
  o hero/métricas, com 1–3 linhas determinísticas: (a) o que aconteceu frente
  ao alvo quando há treino vinculado, ou resumo factual do que foi registrado;
  (b) no máximo uma observação com regra e evidência (`R-ACT-01`/`R-ACT-02`,
  via voltas **ou** amostras); (c) próximo passo do plano quando existir.
- O veredito genérico “Corrida feita”/“Cada corrida conta” é suprimido como
  leitura; “Coach” deixa de nomear o bloco (não há IA envolvida). Técnicas
  (gráfico, zonas, calibração, trechos, rota, Story/Arte) ficam em seções
  recolhíveis/secundárias.
- Se uma seção não tiver dados, a UI informa o motivo e a ação real disponível
  (ex.: sem amostras/voltas; sem FC → calcular FC no limite); o aviso de
  amostras fica junto da área afetada, não no rodapé. O domain continua sem
  copy de tela: a apresentação apenas consome os modelos já calculados.

### 2.2 Insights por amostras quando não há voltas utilizáveis (PRD-05)

- Nova API pura e determinística
  `ActivityInsightsCalculator.calculateForActivity(activity: ImportedActivity): List<ActivityInsight>`.
  `calculate(laps, modality)` permanece intacto e testado.
- Preferência: se `calculate(laps, modality)` produzir insights, eles são
  devolvidos sem alteração (pacing `MEDIUM`, drift `LOW`). Caso contrário —
  sem voltas, menos de 2 voltas ou divisão honesta impossível — deriva meias
  por **tempo** a partir de `activity.samples` e `activity.durationSec`:
  - amostras ordenadas por `offsetSec`; intervalos consecutivos
    `[atual, próxima]` (a última amostra não abre intervalo; intervalos além de
    `durationSec` são cortados no fim da atividade; timestamps duplicados são
    ignorados);
  - eixo temporal `[0, durationSec]` dividido em duas metades iguais em
    `durationSec / 2`; o intervalo que cruza o meio é repartido
    proporcionalmente (mesma ideia do split por distância das voltas);
  - **pace** só de intervalos com `speedMps != null && speedMps > 0`:
    distância = velocidade × tempo; pace da metade = soma(tempo com speed) /
    soma(distância), convertido para s/km. Distância da atividade/rota nunca é
    usada para preencher lacuna — nada de quilômetros inventados;
  - **FC** média da metade ponderada pelo tempo dos intervalos com
    `heartRate != null` (só intervalos com FC);
  - **cobertura mínima:** exige `durationSec > 0`, cobertura positiva dos dois
    lados e pelo menos **50% do tempo de cada metade** coberto por intervalos
    com speed positiva (para emitir pace) e por intervalos com FC (para emitir
    drift). Cobertura insuficiente, ausência de speed ou ausência de um lado ⇒
    nenhum insight; sem pace nas duas metades não há base para “ritmo estável”
    e nada é emitido; sem FC suficiente em uma metade há pace, mas não drift.
- Mensagens, tons, regras e evidências são exatamente os já existentes:
  `R-ACT-01` (`PACING`, `EV-ABBISS-2008`/`EV-DANIELS-2014`; > 3% de queda na
  segunda metade vira alerta, ±3% estável e negative split positivo) e
  `R-ACT-02` (`HEART_RATE_DRIFT`, `EV-FRIEL-2018`; ≥ 5% de subida de FC com
  pace estável), com copy por modalidade `TREADMILL`/`OUTDOOR`/`UNKNOWN`.
- **Confiança:** como o caminho por amostras é fallback sem voltas, o insight de
  pacing sai com `DataConfidence.LOW` em vez de `MEDIUM`; drift continua
  `LOW`. Voltas válidas mantêm `MEDIUM` no pacing.

### 2.3 Ausência honesta (PRD-07)

- Sem voltas utilizáveis **e** sem amostras/cobertura suficientes, o resultado
  é lista vazia: ausência de dado não vira elogio (“ritmo constante”) nem
  alerta. A UI explica a ausência e oferece o próximo passo real.
- Dado ausente continua `null`, nunca `0`; nenhuma regra fisiológica, equação,
  evidência, `ruleId` novo, motor ou schema muda.

## 3. Alternativas consideradas

| Alternativa | Decisão |
|---|---|
| Criar `R-ACT-03`/evidência nova para amostras | Rejeitada: a comparação de metades e a deriva cardíaca são as mesmas de `R-ACT-01`/`R-ACT-02`; só muda a fonte (tempo das amostras) e a confiança cai. |
| Usar a distância total da atividade para inferir pace das amostras sem speed | Rejeitada: inventaria distribuição de quilômetros e violaria “dado ausente não vira número”; sem speed por cobertura suficiente não há insight. |
| Emitir pacing mesmo com cobertura baixa/parcial | Rejeitada: ruído de GPS/FC esparsa viraria elogio ou alerta com aparência de medição completa. |
| Manter `calculate(laps, modality)` e exigir voltas sintéticas para GPX | Rejeitada: sintetizar voltas distorce a fonte e mistura regra de UI com domínio. |
| Manter o card “LEITURA DO COACH” como está e só adicionar insights | Rejeitada: perpetua elogio genérico, fragmentação e atribuição indevida de IA (PRD-05). |

## 4. Consequências

- **APIs novas:** `ActivityInsightsCalculator.calculateForActivity(ImportedActivity)`
  em `core:domain`; `calculate(laps, modality)` preservado. A confiança do
  pacing por amostras é `LOW`.
- **UI (outro agente):** montar o bloco único “Leitura da corrida” após o
  hero/métricas, suprimir “Corrida feita”/“Cada corrida conta”, renomear
  “Coach”, consumir `calculateForActivity` e mover avisos/ausências para junto
  da seção afetada (PRD-05/PRD-07), sem regra de treino na UI.
- **Ciência/docs:** `docs/SPORTS_SCIENCE.md` §5.5 (revisão 1.59) documenta o
  fallback, a cobertura mínima de 50% por metade e a confiança `LOW`; nenhuma
  regra/evidência nova.
- **Testes:** `ActivityInsightsCalculatorTest` cobre fade/negative/constante
  por amostras, drift estável, copy por modalidade, ausência de speed/FC,
  cobertura baixa, intervalo cruzando o meio, laps preferidos, laps
  insuficientes caindo para amostras e ausência de km inventado.
- **Sem schema, migração, rede ou LLM.** Nenhum dado de saúde real usado nos
  testes.
