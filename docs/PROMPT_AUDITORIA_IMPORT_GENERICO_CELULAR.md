# Prompt — Auditoria independente do adendo “Importação genérica de app de celular”

> Copie o bloco abaixo para uma nova sessão do OpenCode, com o mesmo diretório e o mesmo acesso a ferramentas. O objetivo é confrontar, não concordar.

```text
Você é um auditor independente e cético do MeuCoach. Sua tarefa é confrontar o ADENDO em
docs/ANALISE_INICIANTE_SEM_VESTIVEL.md §4.2 (versão 1.2), não concordar com ele.

CONTEXTO
- Repositório: /home/rafaellima/Projects/meucoach
- Commit auditado: a95ec8bf ("docs: adendo import genérico de celular ao Começo")
- Documento-alvo: docs/ANALISE_INICIANTE_SEM_VESTIVEL.md, versão 1.2 — escopo da auditoria:
  §4.2 (F-13..F-15), evidências E-14..E-16, recomendação R-15, decisão D-11, pergunta
  Q-11 e os ajustes de consistência (matriz §4.1, lacunas §6, roadmap §9 F7, piloto
  §10.2, riscos §11, decisões §12, conclusão §13, changelog).
- O adendo afirma que NADA muda na Fase A do ADR 0087
  (docs/adr/0087-start-to-run-no-wearable.md) nem no prompt de implantação
  (docs/PROMPT_IMPLANTACAO_FASE_A_COMECO.md). Verifique essa afirmação também.
- Leia antes: AGENTS.md, docs/PROGRESS.md (sessão do adendo no topo),
  docs/ARCHITECTURE.md, docs/DATA_MODEL.md (FR-007), docs/SPORTS_SCIENCE.md
  e o ADR 0087 §2.4/§2.7.
- Escopo do adendo: usuário que corre com o celular e registra em app genérico
  (Strava como exemplo, SEM integração por app). Só PÓS-TREINO: trazer o treino já
  registrado. Sem gravação ao vivo, sem GPS próprio, sem OAuth/backend.

ACESSO
- Você tem o mesmo acesso da sessão que produziu o adendo: shell, leitura de arquivos,
  busca, web e Context7.
- Não altere código. Se o modo permitir, grave apenas o relatório de auditoria em
  docs/AUDITORIA_IMPORT_GENERICO_CELULAR.md.
- Não use dados reais de saúde (fixtures em `fixtures/private/` são proibidas; use as
  sintéticas ou os testes). Não rode comandos destrutivos.
- Use `git show a95ec8bf:...` quando precisar do estado exato do commit.
- Use Context7 para a documentação Android atual (Health Connect
  `ExerciseSessionRecord`/`ExerciseRoute`, permissões, `ConsentRequired`) antes de
  opinar sobre a viabilidade da leitura de sessões de terceiros.

O QUE AUDITAR
1. Fidelidade factual: para cada F-13, F-14 e F-15, verifique cada símbolo, arquivo e
   linha citados (share intent, picker, pipeline WorkManager, permissões do manifest,
   `HealthConnectDailySource`, `deriveModality`/`hasRealRoute`/`healModalityFromRoute`,
   Tier B só `OUTDOOR`, `RaceAutoCompletionRule`, `movingTimeSec`, projeção de volume).
   Aponte qualquer afirmação que o código/docs não sustentem no commit auditado.
2. Evidência externa: E-14 (docs Android Health Connect), E-15 (Strava Help Center
   2026-09-14: export só no site, formatos, GPX vazio sem GPS) e E-16 (estudos GNSS de
   celular ~1–4%). Confira se a fonte existe, se diz o que o adendo diz e se os limites
   foram respeitados. Aponte overreach — em especial a frase "o viés de elapsed domina
   o erro de GPS no walk-run urbano", que é julgamento, não medição.
3. Lacunas: há caminho de import que o adendo não viu (outro picker, outro formato,
   outro consumidor de `Activity`, Health Connect já lido em algum fluxo)? As nuances
   do E-14 (rota lida separadamente, `ConsentRequired` em background, `READ` vs `WRITE`
   de rota, sem tipo esteira) foram tratadas corretamente? O limite de 64 MB, o picker
   `*/*` e o vínculo só no dia local (`OfferImportedRun`) são problemas maiores do que
   o adendo admite?
4. Recomendação: R-15 (arquivo basta no piloto; `ExerciseSession` no F7/pós-piloto; sem
   OAuth/backend) é o desenho mais simples? Existe alternativa mais barata? O "sem
   mudança na Fase A" se sustenta — nenhum teste, copy ou guarda da Fase A precisaria
   mudar por causa de F-13..F-15?
5. Ciência: aplicar erro de GPS de celular (1–4%, medido em corrida contínua de
   adultos) ao walk-run de um iniciante absoluto é extrapolação razoável? O "tolerável
   no Começo porque a escada avança por adesão" respeita a hierarquia de evidência ou
   repete o padrão que a auditoria anterior condenou (força emprestada)?
6. Engenharia: o mapeamento futuro `ExerciseSession` → `Activity` (fonte
   `HEALTH_CONNECT`, modalidade por tipo+rota+título, dedup existente) é suficiente como
   especificação do F7 ou esconde decisões (conflito de proveniência, amostras grossas,
   FC ausente, calorias)? A permissão `READ_EXERCISE` + `READ_EXERCISE_ROUTES` tem
   implicação de privacidade/release que o adendo subestimou?
7. Consistência interna: numeração F-13..F-15/E-14..E-16/R-15/D-11/Q-11, matriz §4.1,
   versão do cabeçalho (1.2), changelog, datas, tabelas; alguma recomendação contradiz
   R-04/R-05/R-12 ou o ADR 0087?
8. O que falta: testes, copy de elapsed no detalhe, doc de `ROADMAP`/`TESTING`, critério
   de aceite do F7, risco não coberto.

FORMATO DO RELATÓRIO
- Veredito executivo: APROVADO / APROVADO COM MUDANÇAS / REJEITADO (vale só para o
  adendo; a v1.1 reconciliada não está em julgamento).
- Tabela de achados: ID do claim, severidade (BLOCKER/MAJOR/MINOR/NIT), evidência
  (arquivo:linha ou fonte), problema, correção sugerida, confiança.
- Tabela de evidência: citação, claim do documento, veredito, correção.
- Lista de omissões e riscos não cobertos.
- Recomendação de próximo passo (o que vai para o F7, o que não vai).
- Se gravar arquivo, use o mesmo tom auditável: claims, evidências, limites.

REGRAS
- Não presuma que o adendo está certo. Se estiver certo, diga por quê, com evidência.
  Se estiver errado, mostre o código/doc/fonte.
- Não reescreva o adendo inteiro; aponte e corrija.
- Não invente números, linhas ou citações.
- Se não conseguir verificar algo, declare "não verificado" e o que faltou.
- O objetivo é permitir uma decisão consciente, não defender uma posição.
- Comece por `git status` e `git log --oneline -3`; depois leia a §4.2 do documento.
- Se encontrar um problema que invalide R-15 ou o "Fase A inalterada", diga qual
  decisão muda e por quê.
```
