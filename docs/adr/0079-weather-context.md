# ADR 0079 — Clima como contexto ambiental do dia

**Status:** Aceito em 04/12/2026; P2-07a implementada no código/docs em 05/12/2026 (A1–A8), com a validação interativa no aparelho pendente. P2-07b B1–B6 implementadas em 05/12/2026 (ADR 0080: `HeatSignal`/`HeatPolicy`, `daily-prescription-v10`, schema v25, forecast no Hoje/refresh, override de esteira, testes e docs), restando a validação interativa. P2-07c pendente.
**Data:** 2026-12-04
**Escopo:** `core:model` (cidade/coordenadas/clima), `core:data` (Open-Meteo,
repositório, DAO), `app` (Hoje, check-in, Perfil/Dados), schema v24. Na P2-07a
o motor determinístico **não** muda.
**Relacionados:** ADR 0004 (motor determinístico), ADR 0023 (plano × prescrição),
ADR 0030 (autoridade do dia), ADR 0048 (schema/upgrade), ADR 0064 (lembrete fiel),
ADR 0070 (horário habitual), ADR 0071 (vocabulário), ADR 0078 (Coach read-only),
ADR 0029 (hidratação), ADR 0074 (consentimento).
**Plano técnico:** `docs/archive/PLANO_P2_07_CLIMA.md`.

---

## 1. Contexto

### 1.1 O problema real

O usuário 0 corre em Natal/RN, onde calor e umidade são altos quase o ano
inteiro. O app já trata calor, mas a entrada é manual: o check-in pergunta
"está muito calor?" e o motor aplica `R-PLAN-07` (`+3%` no pace, `+1` RPE sem
pace, alternativa de esteira e redução de confiança).

O item já existe no produto há ciclos:

- `PRD_COACH_CORRIDA.md` FR-017 / BL-031 — "clima automático";
- `ROADMAP.md` P2-07 — "Open-Meteo (clima) com cache e fallback";
- `SPORTS_SCIENCE.md` §8.9 — calor autorreportado no MVP, clima automático na
  Fase 2;
- `SPORTS_SCIENCE.md` §16.4 — calibrar o modelo de calor com dados locais de
  Natal (temperatura, umidade, pace/FC).

O pedido do usuário 0 foi avaliar se vale a pena acompanhar o clima da cidade e
passar esse valor ao motor como métrica. A conclusão é que **vale como contexto
ambiental**, não como nova métrica de carga.

### 1.2 O que a ciência sustenta

| Evidência | Achado | Implicação |
|---|---|---|
| `EV-ELY-2007` (Ely et al., 2007) | Em maratonas, os melhores homens ficaram 1,7% atrás do recorde do percurso na faixa mais fria (WBGT 5–10 °C) e 4,5% na mais quente (20–25 °C). Corredores mais lentos foram mais afetados. | Calor piora desempenho de forma progressiva. O efeito é populacional, não uma fórmula individual. |
| `EV-MANTZIOS-2022` (Mantzios et al., 2022) | 1.258 provas e 7.867 atletas: faixa ótima de 7,5–15 °C de WBGT; cada grau fora dela custa ~0,3–0,4% de performance. Temperatura isolada explica menos que WBGT. | Umidade, sol e vento importam. WBGT é melhor que "temperatura do dia". |
| `EV-ACSM-2023` (ACSM, 2023) | Consenso de doença por calor: aclimatação leva ~1–2 semanas; calor extremo exige reconhecimento precoce e manejo médico. | Serve para segurança e copy; não prescreve pace. |

A direção é robusta; a magnitude é de grupo. Aclimatação, composição corporal,
hidratação, roupa, vento e sombra mudam a resposta individual. Por isso a regra
existente continua `LIMITED`: ajuste conservador, com FC/RPE como guia principal.

**O que a ciência não sustenta:**

- clima como métrica de carga (TRIMP/CTL/ATAC/ACWR);
- mudança automática de volume ou qualidade;
- pace individual "preciso" por temperatura;
- conselho médico a partir do forecast.

WBGT é o índice mais adequado para exercício, mas o Open-Meteo não entrega WBGT.
Calcular WBGT exigiria modelo validado (globo/solar/vento). A P2-07 usa a regra
documentada — **temperatura > 26 °C ou ponto de orvalho > 20 °C** — como proxy
conservador, sem inventar uma fórmula nova.

### 1.3 Estado atual do código e da UX

- `HeatLevel` no código é `NONE`/`HOT`; `DATA_MODEL.md` ainda descreve
  `NONE/MILD/MODERATE/SEVERE` (drift documental a corrigir na implementação).
- `DailyPrescriptionEngine` aplica `HEAT_PACE_FACTOR = 1.03`,
  `HEAT_RPE_STEP = 1` e reduz a confiança quando `heatLevel == HOT`.
- `AthleteProfile` já tem `city`, `latitude`, `longitude` e
  `preferredTrainingTimeMinutes`; o onboarding salva a cidade, mas **não
  preenche as coordenadas** (`latitude = existing?.latitude`).
- `TodayUiState.weather` recebe `profile.city` e a tela mostra um ícone de sol
  ao lado do nome da cidade. É um placeholder que parece clima, mas não é.
- `INTERNET` já existe; o app usa `HttpURLConnection` no Coach e WorkManager
  para importação, lembretes, Health Connect, export e expurgo. Não é preciso
  dependência nova.
- O app é local-first e sem analytics/ads. O clima adiciona uma chamada de rede
  de terceiro, mas não envia dado de treino ou saúde.

### 1.4 Alternativas avaliadas

| Alternativa | Veredito |
|---|---|
| Não fazer nada | Mantém o autorreporte e perde timing/contexto; o item já está no roadmap e o custo é baixo. |
| Clima como métrica de carga | Rejeitado: dupla contagem (calor já eleva a FC e o TRIMP), clima não é estado do atleta. |
| Aplicar automaticamente no motor na primeira fatia | Adiado: o app não sabe se a sessão será na rua ou na esteira; pré-preencher preserva a agência e evita alvo errado. |
| Open-Meteo | **Escolhido**: sem chave, horário, ponto de orvalho e histórico; free apenas não comercial. |
| MET Norway | Alternativa forte (comercial grátis, sem chave, ECMWF global), mas não tem histórico global e exige `User-Agent`/cache mais rígidos. Fica como plano B se o app monetizar. |
| Visual Crossing | Sem chave e com histórico, mas app distribuído exige aprovação escrita antes de publicar. |
| WeatherAPI / OpenWeather | Exigem chave; embutir chave em app open-source é inseguro e um proxy quebra o local-first. |
| INMET/CPTEC | Sem API horária global estável; cobertura e variáveis insuficientes para o dia. |

---

## 2. Decisão

### 2.1 Clima é contexto, não carga

O clima **não** entra em `TrainingLoadEngine`, `ReadinessCalculator` ou
`WeeklyPlanGenerator`. Ele informa a prescrição do dia apenas pelo caminho que
já existe (`HeatLevel` + `R-PLAN-07`), e futuramente por um `HeatSignal` com
fonte/proveniência. A decisão continua determinística, auditável e centrada no
atleta.

Consequências diretas:

- não há soma de clima em TRIMP/rTSS/CTL/ATL/ACWR;
- clima não muda prontidão, volume, qualidade, taper ou recuperação;
- clima não reescreve o plano semanal; o dia continua sendo a autoridade;
- o Coach pode **explicar** o clima (fato read-only, ADR 0078), mas não decide.

### 2.2 P2-07a — contexto + pré-preenchimento (primeira fatia)

Escopo aprovado:

1. **Opt-in explícito, default off.** O usuário ativa "Clima local" em
   Perfil → Dados e privacidade. Sem opt-in, nenhuma chamada de rede é feita.
2. **Cidade → coordenadas.** A lista fixa de cidades ganha centroides. O
   onboarding passa a persistir `latitude`/`longitude`; perfis legados com
   cidade e sem coordenadas são resolvidos pelo catálogo, sem geocoding.
3. **Open-Meteo** como provedor, sem chave, HTTPS, com atribuição CC BY 4.0.
4. **Previsão na janela do treino**, não "clima do dia": usa
   `preferredTrainingTimeMinutes`; sem horário, usa a hora atual. Se o horário
   já passou, usa a hora atual.
5. **Pré-preencher o calor do check-in.** Se não houver check-in salvo para
   hoje, a previsão fresca e `HOT` pré-marca "Está muito calor?". O usuário
   confirma, desmarca ou ignora; a escolha dele é a autoridade.
6. **Motor inalterado na P2-07a.** O check-in salvo continua sendo `HeatLevel`;
   o motor segue em `daily-prescription-v9`, com `+3%`, RPE e confiança atuais.
   Na P2-07b B1–B6 o motor passa a `daily-prescription-v10` com `HeatSignal`
   (ADR 0080).
7. **Hoje mostra contexto**, não número falso: card compacto com hora,
   temperatura e sensação térmica, rótulo "previsão" e fonte. Sem clima, nada
   é inventado.
8. **Room `weather_snapshots` (schema v24)** para cache e proveniência, sem
   backfill e sem migração destrutiva.
9. **Fallback offline:** cache fresco por 3 h; pré-preenchimento só com idade
   ≤ 6 h; contexto visual pode usar cache de até 24 h, sempre rotulado. Sem
   cache válido, o autorreporte segue normal e nenhuma confiança é reduzida por
   ausência de clima.
10. **Privacidade:** apenas o centroide da cidade com 2 casas decimais
    (~1 km) é enviado; sem GPS, sem nome, sem dados de treino/saúde.
11. **Sem dependência nova:** `HttpURLConnection`, `org.json`, Room e
    WorkManager existentes.

### 2.3 P2-07b — sinal automático com proveniência (B1–B4 implementadas; B5/B6 pendentes)

Quando a P2-07a estiver validada, o motor pode receber um `HeatSignal` com:

- `level` (`NONE`/`HOT`/`UNKNOWN`);
- `source` (`SELF_REPORT`, `FORECAST`, `NONE`);
- `validAt` e `fetchedAt`;
- snapshot aplicado (temperatura, ponto de orvalho, sensação).

Regras:

- **Precedência:** autorreporte HOT vence; forecast HOT preenche quando não há
  autorreporte; autorreporte NONE vence forecast HOT (o usuário está no local).
- **Sem dupla contagem:** o sinal só afeta pace/RPE/rationale/esteira; não entra
  em carga, prontidão, volume ou qualidade.
- **Hash na classificação:** `inputsHash` inclui `level`, não os valores brutos
  nem a fonte; a fonte fica como proveniência. Atualização de previsão ou
  confirmação do usuário que não muda a classificação não cria nova
  `DailyPrescription`.
- **Reavaliação só na mudança de classe** (`NONE ↔ HOT`), não a cada refresh.
- **Esteira:** se a modalidade for conhecida e for esteira, não aplicar ajuste
  outdoor; se não for conhecida, oferecer override explícito. A B4 usa
  `TreadmillHeatOverrideStore` por data quando o perfil tem acesso e a previsão
  é `HOT` sem check-in; o autorreporte continua vencendo.
- **Proveniência:** persistir o snapshot aplicado em `daily_prescriptions`
  (schema v25: `heatSource`, `heatValidAtEpochSec`, `heatFetchedAtEpochSec`,
  `heatTemperatureC`, `heatDewPointC`) e citar fonte/hora no rationale. Linhas
  antigas ficam `NULL`, sem backfill.
- **Motor:** `daily-prescription-v10`; evidências `EV-ELY-2007` e
  `EV-MANTZIOS-2022`; confiança continua `LIMITED`.

### 2.4 P2-07c — calibração histórica (futuro)

O uso mais científico de clima como métrica é retrospectivo:

- cruzar clima histórico (Open-Meteo Historical) com atividades reais;
- estimar a resposta individual de pace/FC ao calor;
- exibir uma leitura descritiva com confiança, nunca um fator automático sem
  evidência;
- permitir que o Coach cite o fato (ADR 0078), sem decidir treino.

Isso atende `SPORTS_SCIENCE.md` §16.4, mas exige dados suficientes e não bloqueia
a P2-07a.

### 2.5 Provedor e termos

- **Open-Meteo** (`https://api.open-meteo.com/v1/forecast`), sem chave.
- Free para uso **não comercial**: até 10.000 chamadas/dia, 5.000/hora e
  600/minuto; atribuição CC BY 4.0.
- **Gate de release:** se o app ganhar assinatura, anúncio ou uso comercial,
  migrar para plano pago do Open-Meteo ou reavaliar MET Norway. Isso precisa
  estar no checklist de release.
- **Rate limit na prática:** uma chamada por cidade a cada 3 h (máximo ~8/dia);
  sem polling em background, sem chamada por tela.
- **Atribuição:** "Dados do tempo por Open-Meteo.com (CC BY 4.0)" visível no
  card de clima ou em Dados/Privacidade.

### 2.6 Contrato de dados do Open-Meteo

Requisição:

```text
GET https://api.open-meteo.com/v1/forecast
  ?latitude=<centroide com 2 casas>
  &longitude=<centroide com 2 casas>
  &hourly=temperature_2m,dew_point_2m,relative_humidity_2m,
          apparent_temperature,precipitation_probability,weather_code,wind_speed_10m
  &timezone=<IANA do perfil>
  &forecast_hours=48
  &timeformat=unixtime
  &temperature_unit=celsius
  &wind_speed_unit=kmh
  &precipitation_unit=mm
```

Resposta esperada: `hourly.time` em epoch UTC e arrays paralelos. O app converte
para o fuso do perfil com `Instant`/`ZonedDateTime` (não confia em offset fixo).
Campos ausentes viram `null`, nunca `0`.

Classificação de calor no horário-alvo:

```text
HOT     se temperatureC > 26.0 OU dewPointC > 20.0 (usando o dado disponível)
UNKNOWN se nenhum limiar for atingido e temperatureC ou dewPointC for null
NONE    caso contrário
```

A regra espelha `R-PLAN-07` e é uma convenção conservadora de produto; não é
WBGT nem prescrição fisiológica individual.

### 2.7 Cache, retenção e offline

- Tabela `weather_snapshots` (schema v24), sem FK e sem backfill.
- Chave lógica: `locationKey` (latitude/longitude arredondadas) + `validAt`.
- TTL de 3 h; pré-preenchimento só com `fetchedAt` ≤ 6 h; contexto visual até
  24 h, com rótulo "previsão de HH:mm".
- Sem cache válido: nenhum preenchimento, nenhuma redução de confiança, nenhum
  erro bloqueante.
- Retenção: 90 dias para snapshots; expurgo no startup/reset. Desligar o opt-in
  para as chamadas e apaga o cache local; "apagar tudo" também apaga.
- Export/delete incluem os snapshots (não são saúde, mas são dados do usuário).

### 2.8 Cidade e coordenadas

- Catálogo fixo de 19 cidades com centroides (2 casas decimais).
- Onboarding grava `city`, `latitude` e `longitude` a partir do catálogo.
- Perfil legado com `city` e coordenadas nulas: o repositório resolve pelo nome
  no catálogo; cidade desconhecida fica sem clima e sem erro.
- Sem geocoding online, sem permissão de localização, sem GPS.

### 2.9 UI e copy

- **Hoje:** separar `cityLabel` de `weather`. O ícone de sol só aparece se o
  clima existir e o código do tempo justificar; não usar sol fixo ao lado da
  cidade. Card compacto: "Previsão 18h · 31 °C · sensação 35 °C" + atribuição.
- **Check-in:** se a previsão pré-preencher, mostrar legenda curta: "Pré-
  preenchido pela previsão de 18h (Open-Meteo). Ajuste se necessário."
- **Perfil/Dados:** toggle "Clima local (Open-Meteo)" com explicação do que é
  enviado; link para a atribuição; estado desligado por padrão.
- **Estados:** desligado, carregando, disponível, cache antigo, indisponível.
  Nenhum estado mostra temperatura inventada ou `0`.
- **Acessibilidade:** content description com hora, temperatura, sensação e
  fonte; alvos de 48 dp; contraste AA; textos em pt-BR.

### 2.10 O que fica explicitamente fora da P2-07a

- WBGT calculado;
- qualidade do ar, chuva/vento como ajuste de treino, raio;
- clima no plano semanal ou na prontidão;
- mudança automática de alvo sem confirmação;
- geocoding, GPS ou localização exata;
- background polling frequente;
- qualquer recomendação médica.

---

## 3. Consequências

### 3.1 Positivas

- Remove o trabalho manual de lembrar "está muito calor?".
- Dá contexto objetivo para o dia e permite conselho de horário/esteira.
- Mantém o motor determinístico e sem dupla contagem.
- Cria a base de dados para a calibração histórica e para o Coach explicar o
  ajuste com fonte.
- Baixo custo: sem chave, sem backend, sem dependência nova.
- Privacidade preservada: opt-in, centroide, sem GPS, sem saúde.

### 3.2 Negativas / riscos

- Dependência de terceiro e de rede; forecast pode falhar ou errar.
- Free do Open-Meteo é não comercial; exige gate se o app monetizar.
- O app não sabe a modalidade da sessão; por isso a primeira fatia pré-preenche
  em vez de aplicar automaticamente.
- Migração v24 e mais estados de UI/testes.
- Perfis legados sem coordenadas precisam do catálogo; cidade desconhecida fica
  sem clima.
- Previsão de cidade não representa microclima/esteira; o autorreporte continua
  sendo a autoridade.

### 3.3 Neutras

- Nenhuma regra fisiológica nova na P2-07a; `R-PLAN-07` continua `LIMITED`.
- Nenhum bump de motor na P2-07a; `daily-prescription-v9` permanece.
- O `HeatLevel` não ganha novos graus sem evidência.

---

## 4. Critérios de aceite

### P2-07a

- [ ] Com opt-in desligado, nenhuma chamada ao Open-Meteo e nenhum dado de
      cidade sai do aparelho.
- [ ] Com opt-in ligado e cidade válida, a requisição usa coordenadas com 2
      casas decimais, fuso do perfil e os campos do §2.6.
- [ ] A previsão é escolhida na janela do treino (ou hora atual) e rotulada com
      hora/fonte.
- [ ] Sem check-in salvo, previsão fresca `HOT` pré-marca o calor; o usuário
      pode desmarcar e a escolha persiste.
- [ ] Com check-in salvo, a previsão nunca sobrescreve o valor do usuário.
- [ ] Sem rede/cache válido, o check-in funciona igual e nenhuma confiança cai.
- [ ] Nenhuma temperatura/`0` inventada em estado vazio/erro.
- [ ] O motor e a prescrição permanecem idênticos (`daily-prescription-v9`).
- [ ] Migração 23→24 cria `weather_snapshots` sem backfill e sem perda.
- [ ] Testes de parser, cache, ViewModel, UI, migração, privacidade e
      acessibilidade verdes; nenhum dado real no CI.
- [ ] Docs atualizados (`SPORTS_SCIENCE`, `PRD`, `ROADMAP`, `DATA_MODEL`,
      `ARCHITECTURE`, `TESTING`, `PROGRESS`).

### P2-07b

- [x] `HeatSignal` com fonte/proveniência e precedência do autorreporte.
- [x] `inputsHash` estável para mudanças que não alteram a classificação.
- [x] Nenhuma alteração em carga, prontidão, volume ou qualidade.
- [x] Snapshot aplicado persistido e citado no rationale.
- [x] Testes de precedência, esteira, hash, versão e reprodutibilidade.

### P2-07c

- [ ] Clima histórico cruzado com atividades reais, com fonte e confiança.
- [ ] Análise descritiva, sem fator automático sem evidência.
- [ ] Coach pode citar o fato sem decidir treino.
- [ ] Nenhum dado de saúde/GPS bruto no payload.

---

## 5. Alternativas rejeitadas em detalhe

1. **Clima como carga:** calor eleva a FC no mesmo pace; o TRIMP já captura a
   carga interna. Somar clima no CTL/ATL/ACWR duplicaria o estímulo e tornaria a
   série dependente de um forecast.
2. **Clima na prontidão:** prontidão é a resposta individual (sono, HRV, RHR,
   check-in); clima é contexto. Usar forecast para mudar o score misturaria
   medida e ambiente.
3. **Clima no plano semanal:** forecast além de 3–7 dias é incerto; o plano é
   intenção e o dia é autoridade. Replanejar por clima criaria churn e falsa
   precisão.
4. **Automação total na primeira fatia:** o app não conhece a modalidade
   (rua/esteira); um alvo mais lento na esteira seria errado. Pré-preencher
   mantém o usuário no controle e ainda remove o trabalho manual.
5. **WBGT calculado:** exigiria modelo validado e mais variáveis; a regra
   T/ponto de orvalho já é conservadora para Natal e está documentada.
6. **Provedor com chave embutida:** chave em app open-source é extraível; um
   proxy quebraria o local-first e adicionaria custo.

---

## 6. Referências

- Ely MR, Cheuvront SN, Roberts WO, Montain SJ. Impact of weather on
  marathon-running performance. *Med Sci Sports Exerc.* 2007;39(3):487–493.
  doi:10.1249/mss.0b013e31802d3aba.
- Mantzios K, Ioannou LG, Panagiotaki Z, Ziaka S, Périard JD, Racinais S,
  Nybo L, Flouris AD. Effects of Weather Parameters on Endurance Running
  Performance: Discipline-specific Analysis of 1258 Races. *Med Sci Sports
  Exerc.* 2022;54(1):153–161. doi:10.1249/MSS.0000000000002769.
- Roberts WO, Armstrong LE, Sawka MN, Yeargin SW, Heled Y, O'Connor FG. ACSM
  Expert Consensus Statement on Exertional Heat Illness: Recognition,
  Management, and Return to Activity. *Curr Sports Med Rep.*
  2023;22(4):134–149. doi:10.1249/JSR.0000000000001058.
- Open-Meteo. Weather Forecast API. https://open-meteo.com/en/docs
- Open-Meteo. Terms & Privacy. https://open-meteo.com/en/terms
- `docs/SPORTS_SCIENCE.md` §8.9, §13, §16.4.
- `docs/archive/PRD_COACH_CORRIDA.md` FR-017 / BL-031.
- `docs/ROADMAP.md` P2-07.
- `docs/archive/PLANO_P2_07_CLIMA.md`.
