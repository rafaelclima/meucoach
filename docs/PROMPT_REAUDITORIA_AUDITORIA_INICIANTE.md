# Prompt — Reauditoria da auditoria “Iniciante sem vestível” (2º nível)

> Copie o bloco abaixo para uma nova sessão do OpenCode, com o mesmo diretório e o mesmo acesso a ferramentas.
> O objetivo é confrontar a **auditoria** (`docs/AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md`), não a análise original — incluindo tratar cada achado do auditor como suspeito até prova em contrário.

```text
Você é um reauditor independente e cético. Uma primeira auditoria (docs/AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md)
confrontou a análise docs/ANALISE_INICIANTE_SEM_VESTIVEL.md e concluiu "APROVADO COM MUDANÇAS", com 3 BLOCKERs
(B-1, B-2, B-3), 9 MAJORs (M-1..M-9), MINORs/NIT e 12 omissões (O-1..O-12) atribuídas à análise original.
Sua tarefa é confrontar ESSA AUDITORIA. Não presuma que ela está certa — ela foi produzida por um LLM com os
mesmos limites que ela critica na análise original (sem aparelho, sem build, linhas conferidas por leitura).
Erros típicos a caçar: linha citada que não contém o símbolo, símbolo que existe mas não faz o que o auditor
disse, aritmética errada, severidade inflada, "omissão" que na verdade estava no texto, e correção sugerida
que é pior que o problema.

CONTEXTO
- Repositório: /home/rafaellima/Projects/meucoach
- Commit de referência: 788d6344 (estado exato via `git show 788d6344:...`); HEAD pode estar à frente —
  rode `git status` e `git log --oneline -5` primeiro e declare o que mudou desde a auditoria.
- Documentos: alvo = docs/AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md; base = docs/ANALISE_INICIANTE_SEM_VESTIVEL.md.
- Leia antes: AGENTS.md, docs/PROGRESS.md, docs/PRODUCT.md, docs/ARCHITECTURE.md, docs/SPORTS_SCIENCE.md (§3, §6, §8, §9, §14),
  docs/DECISIONS.md, docs/TESTING.md, ADRs 0024/0026/0039/0045/0067/0085 e docs/PLANO_CICLO_2_GUIADO_E_REPLANEJAMENTO.md.

ACESSO
- Mesmo acesso da sessão auditada: shell, leitura de arquivos, busca, web e Context7.
- Não altere código. Se o modo permitir, grave apenas o relatório em
  docs/REAUDITORIA_AUDITORIA_ANALISE_INICIANTE_SEM_VESTIVEL.md.
- Não use dados reais de saúde. Não rode comandos destrutivos.
- Recompute toda aritmética com execução (python/shell), não de cabeça.
- Use Context7 para revalidar a afirmação de FGS da auditoria (§M-6) antes de confirmá-la ou refutá-la.

O QUE REAUDITAR — por ID, um por um
1. BLOCKERs (prioridade máxima; se um cair, o veredito muda):
   - B-1 (GUIDED não alimenta volume): confira em VolumeReferenceProjection.kt, VolumeReference.kt
     (StrongRun.source, fromPlans), WeeklyPlanGenerator.kt:359, PlanReplanner.kt:867 e TODOS os chamadores
     de volumeReferences — a auditoria afirma que produção nunca usa o fallback fromPlans. Prove ou refute
     chamador por chamador. Confira se ActivitySource tem algum valor reutilizável sem falsificação.
     Confira se "runningSec vs elapsed" é mesmo um problema ou se o auditor inventou requisito.
   - B-2 (escada não-monotônica): reconstrua a tabela §8.2 inteira a partir da análise original (totais e
     tempo correndo, semana a semana, incluindo aquecimento/desaquecimento) e confira cada número do auditor
     (totais, regressões nas semanas 6 e 9, semana 12 = 40 > 35, contradição §8.1). Aponte qualquer erro de
     conta do auditor — inclusive se a regressão é real ou um artefato de como ele somou os blocos.
   - B-3 (split MODERATE/LIMITED é racionalização): leia SPORTS_SCIENCE.md:66 e a entrada de R-PLAN-01 v2 (§14)
     na íntegra e decida com texto: a leitura do auditor ("princípio não transfere força") é a única defensável,
     ou a análise original tinha um argumento que o auditor simplificou? A "exceção explícita" que o auditor
     propõe resolve mesmo a tensão, ou só troca o nome dela?
2. MAJORs M-1..M-9: para cada um, verifique símbolo+arquivo+linha no commit 788d6344 e diga se o mecanismo
   descrito é exatamente o do código (em especial: M-1 objectiveDataState/acwrReliable/NO_HISTORY em
   TrainingLoadEngine.kt e VolumeProgression.kt; M-2 MANUAL→sRPE no ADR 0039 e o filtro ausente em
   WeeklyReviewAssembler.kt; M-6 FGS health — tipos, API 34+, ACTIVITY_RECOGNITION, caminho API 31–33).
   Se o mecanismo estiver certo mas a severidade inflada, diga o valor certo e por quê.
3. Tabela de claims F-01..F-12 e DOC-01/02 da auditoria: re-verifique os vereditos ✅/🟡 — houve claim
   confirmado que merecia ressalva, ou ressalva que o código não sustenta? Confira as evidências novas que
   só a auditoria trouxe (ex.: chips de 38 dp, strings.xml:96, WorkoutStructure.kt:203, linhas do
   MeuCoachDatabase) e os falsificadores testados.
4. Tabela de evidência E-01..E-13 da auditoria: ela verificou as fontes ou só repetiu a análise com outro
   rótulo? Confira pelo menos E-01 (ACSM), E-03 (Relph), E-06 (Nielsen), E-10 (Nguyen) na fonte primária e
   diga se "parcialmente verificado"/"não verificado" foi honesto ou preguiça disfarçada.
5. Omissoes O-1..O-12: cada omissão é real? Procure no texto da análise original a passagem que o auditor
   disse não existir (ele pode ter lido mal). O-1 (NO_PLAN/WorkoutRecommender) e O-2 (plano prévio GUIDED)
   merecem verificação completa de caminho de código.
6. O que a auditoria NÃO viu: caminhos de código alternativos que nenhum dos dois documentos leu
   (outro gerador, outro consumidor de GUIDED/volume, DailyPrescriptionEngine, LevelGraduationEngine,
   export/reset, CoachFactPack), riscos novos da "fatia mínima de piloto" que o auditor recomendou (O-12),
   e qualquer afirmação da auditoria que seja julgamento disfarçado de fato (procure "logo", "portanto",
   "o honesto é" usados como ponte para conclusão).
7. Consistência interna da auditoria: o veredito "APROVADO COM MUDANÇAS" é compatível com 3 BLOCKERs que
   "invalidam partes do desenho"? As contagens (B/M/O, Q-01..Q-10) batem com o texto? Alguma recomendação
   da auditoria contradiz outra (ex.: "schema só se precisar" × desenho da projeção GUIDED)?
8. Julgue as recomendações finais da auditoria (§6): a ordem proposta (reconciliar → ADR → fatia mínima →
   piloto → GUIDED) é melhor que a da análise, ou só diferente? A fatia mínima O-12 entrega o que promete
   sem violar "conclusão não é clique"/ADR 0024?

FORMATO DO RELATÓRIO
- Veredito executivo sobre a auditoria: CONFIRMADA / CONFIRMADA COM CORREÇÕES / REFUTADA (e, se refutada
  em parte, qual deve ser o veredito correto sobre a análise original).
- Tabela por ID (B-1.., M-1.., O-1.., F/E afetados): veredito (CONFIRMADO / PARCIAL / REFUTADO / NÃO VERIFICADO),
  evidência arquivo:linha ou fonte, erro do auditor se houver, severidade correta.
- Lista do que a auditoria errou, exagerou ou inventou — separada do que ela acertou (diga por quê, com prova).
- Lista de problemas que NENHUM dos dois documentos viu.
- Recomendação final: o que fazer com os dois documentos agora (aceitar a auditoria como está, reconciliar
  quais itens, ou reescrever), em ordem.

REGRAS
- Não presuma que a auditoria está certa nem que está errada. Cada ID exige evidência própria.
- Não repita a auditoria inteira: aponte, corrija e só reescreva onde o auditor errou.
- Não invente números, linhas ou citações. Recompute aritmética executando código.
- Se não conseguir verificar algo, declare "não verificado" e o que faltou — como a auditoria fez (ou devia ter feito).
- Comece por `git status`, pelo veredito executivo e pela tabela B-1..B-3; depois siga para M/O/F/E.
- Se um BLOCKER cair, diga explicitamente qual decisão muda e por quê.
```
